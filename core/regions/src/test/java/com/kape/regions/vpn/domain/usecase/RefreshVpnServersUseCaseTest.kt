package com.kape.regions.vpn.domain.usecase

import com.kape.data.vpnserver.VpnServer
import com.kape.data.vpnserver.VpnServerInfo
import com.kape.regions.vpn.domain.VpnRegionRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.yield
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

internal class ImmediateRefreshVpnServersUseCaseTest : RefreshVpnServersUseCaseTest(suspends = false)

// Runs every case again with a repository that suspends, so the resumed paths of each suspend call are exercised too.
internal class SuspendingRefreshVpnServersUseCaseTest : RefreshVpnServersUseCaseTest(suspends = true)

internal abstract class RefreshVpnServersUseCaseTest(
    suspends: Boolean,
) {
    private val repository = RecordingRepository(suspends)
    private val useCase = RefreshVpnServersUseCase(repository)

    @Test
    fun `fetches servers and pings when no latencies are known`() =
        runTest {
            useCase(locale = "en", isConnected = false)

            assertEquals(listOf("refreshServers(en)", "refreshLatencies"), repository.calls)
        }

    @Test
    fun `does nothing when latencies are known and the refresh isn't forced`() =
        runTest {
            repository.latenciesKnown = true

            useCase(locale = "en", isConnected = false)

            assertEquals(emptyList<String>(), repository.calls)
        }

    @Test
    fun `refreshes anyway when forced`() =
        runTest {
            repository.latenciesKnown = true

            useCase(locale = "en", isConnected = false, force = true)

            assertEquals(listOf("refreshServers(en)", "refreshLatencies"), repository.calls)
        }

    @Test
    fun `clears latencies instead of pinging while connected`() =
        runTest {
            repository.latenciesKnown = true

            useCase(locale = "en", isConnected = true)

            assertEquals(listOf("refreshServers(en)", "clearLatencies"), repository.calls)
        }
}

private class RecordingRepository(
    private val suspends: Boolean,
) : VpnRegionRepository {
    val calls = mutableListOf<String>()
    var latenciesKnown = false

    override fun observeServers(): Flow<List<VpnServer>> = emptyFlow()

    override fun observeIsDefaultList(): Flow<Boolean> = emptyFlow()

    override suspend fun refreshServers(locale: String) {
        if (suspends) yield()
        calls += "refreshServers($locale)"
    }

    override suspend fun refreshLatencies() {
        if (suspends) yield()
        calls += "refreshLatencies"
    }

    override fun clearLatencies() {
        calls += "clearLatencies"
    }

    override fun hasLatencies(): Boolean = latenciesKnown

    override suspend fun getServerInfo(): VpnServerInfo = VpnServerInfo()
}