package com.kape.regions.shadowsocks.data

import com.kape.data.shadowsocksserver.ShadowsocksServer
import com.kape.regions.common.data.Clock
import com.kape.regions.common.data.RegionDetails
import com.kape.regions.common.data.RegionDetailsDataSource
import com.kape.regions.shadowsocks.data.bundled.BundledShadowsocksRegionDataSource
import com.kape.regions.shadowsocks.data.local.ShadowsocksRegionLocalDataSource
import com.kape.regions.shadowsocks.data.remote.ShadowsocksRegionRemoteDataSource
import com.kape.regions.shadowsocks.server
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.yield
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertSame
import org.junit.jupiter.api.Test

internal class ImmediateShadowsocksRegionRepositoryImplTest : ShadowsocksRegionRepositoryImplTest(suspends = false)

// Runs every case again with dependencies that suspend, so the resumed paths of each suspend call are exercised too.
internal class SuspendingShadowsocksRegionRepositoryImplTest : ShadowsocksRegionRepositoryImplTest(suspends = true)

internal abstract class ShadowsocksRegionRepositoryImplTest(
    private val suspends: Boolean,
) {
    private val failure = IllegalStateException("failed")
    private var detailsError: Exception? = null
    private val remote = FakeRemote(suspends)
    private val local = FakeLocal(suspends)
    private val bundled = FakeBundled(suspends)
    private val regionDetails =
        object : RegionDetailsDataSource {
            override suspend fun getRegionDetails(): Map<String, RegionDetails> {
                if (suspends) yield()
                detailsError?.let { throw it }
                return mapOf("uk_manchester" to RegionDetails(name = "UK Manchester", iso = "GB"))
            }
        }
    private val clock = FakeClock()
    private val repository = ShadowsocksRegionRepositoryImpl(remote, local, bundled, regionDetails, clock)

    @Test
    fun `falls back to the bundled servers, with region names, while none are stored`() =
        runTest {
            bundled.servers = listOf(server(host = "1.1.1.1", region = "uk_manchester"))

            assertEquals(
                listOf(server(host = "1.1.1.1", region = "UK Manchester", iso = "GB")),
                repository.observeServers().first(),
            )
        }

    @Test
    fun `serves the bundled servers to a collector that suspends`() =
        runTest {
            bundled.servers = listOf(server(host = "1.1.1.1", region = "mars_base"))

            assertEquals(bundled.servers, repository.observeServers().onEach { yield() }.first())
        }

    @Test
    fun `keeps a server unchanged when its region is unknown`() =
        runTest {
            bundled.servers = listOf(server(host = "1.1.1.1", region = "mars_base"))

            assertEquals(bundled.servers, repository.observeServers().first())
        }

    @Test
    fun `stores refreshed servers, with region names, and serves them instead of the bundled ones`() =
        runTest {
            bundled.servers = listOf(server(host = "bundled"))
            remote.servers = listOf(server(host = "1.1.1.1", region = "uk_manchester"))

            repository.refreshServers("en")

            assertEquals(
                listOf(server(host = "1.1.1.1", region = "UK Manchester", iso = "GB")),
                repository.observeServers().first(),
            )
        }

    @Test
    fun `keeps the stored servers when the refresh fails`() =
        runTest {
            val stored = listOf(server(host = "stored"))
            local.servers.value = stored
            remote.servers = emptyList()

            repository.refreshServers("en")

            assertEquals(stored, repository.observeServers().first())
        }

    @Test
    fun `skips refreshes within 30 seconds of the last one`() =
        runTest {
            repository.refreshServers("en")
            clock.now += 29_999
            repository.refreshServers("en")
            assertEquals(1, remote.calls)

            clock.now += 1
            repository.refreshServers("en")
            assertEquals(2, remote.calls)
        }

    @Test
    fun `saves and serves the selected server`() =
        runTest {
            val selected = server(host = "1.1.1.1")

            repository.selectServer(selected)

            assertEquals(selected, repository.observeSelectedServer().first())
        }

    @Test
    fun `propagates a failed fetch`() =
        runTest {
            remote.error = failure

            assertSame(failure, runCatching { repository.refreshServers("en") }.exceptionOrNull())
        }

    @Test
    fun `propagates a failure to read the region details`() =
        runTest {
            remote.servers = listOf(server(host = "1.1.1.1"))
            detailsError = failure

            assertSame(failure, runCatching { repository.refreshServers("en") }.exceptionOrNull())
        }

    @Test
    fun `propagates a failure to save the servers`() =
        runTest {
            remote.servers = listOf(server(host = "1.1.1.1"))
            local.error = failure

            assertSame(failure, runCatching { repository.refreshServers("en") }.exceptionOrNull())
        }
}

private class FakeRemote(
    private val suspends: Boolean,
) : ShadowsocksRegionRemoteDataSource {
    var error: Exception? = null
    var servers: List<ShadowsocksServer> = emptyList()
    var calls = 0

    override suspend fun fetchServers(locale: String): List<ShadowsocksServer> {
        calls++
        if (suspends) yield()
        error?.let { throw it }
        return servers
    }
}

private class FakeLocal(
    private val suspends: Boolean,
) : ShadowsocksRegionLocalDataSource {
    var error: Exception? = null
    val servers = MutableStateFlow<List<ShadowsocksServer>>(emptyList())
    private val selected = MutableStateFlow<ShadowsocksServer?>(null)

    override fun observeServers(): Flow<List<ShadowsocksServer>> = servers

    override suspend fun saveServers(servers: List<ShadowsocksServer>) {
        if (suspends) yield()
        error?.let { throw it }
        this.servers.value = servers
    }

    override fun observeSelectedServer(): Flow<ShadowsocksServer?> = selected

    override suspend fun saveSelectedServer(server: ShadowsocksServer) {
        if (suspends) yield()
        selected.value = server
    }
}

private class FakeBundled(
    private val suspends: Boolean,
) : BundledShadowsocksRegionDataSource {
    var servers: List<ShadowsocksServer> = emptyList()

    override suspend fun getServers(): List<ShadowsocksServer> {
        if (suspends) yield()
        return servers
    }
}

private class FakeClock : Clock {
    var now = 1_000_000L

    override fun nowMillis(): Long = now
}