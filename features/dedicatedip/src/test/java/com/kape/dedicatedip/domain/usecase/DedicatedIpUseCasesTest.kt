package com.kape.dedicatedip.domain.usecase

import com.kape.contracts.AppInfo
import com.kape.contracts.ConnectionManager
import com.kape.data.vpnserver.VpnServer
import com.kape.dedicatedip.FakeRepository
import com.kape.dedicatedip.FakeSelection
import com.kape.dedicatedip.FakeSignupState
import com.kape.dedicatedip.FakeStore
import com.kape.dedicatedip.domain.DipActivationResult
import com.kape.dip.data.DedicatedIpSelectedCountry
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

internal class DedicatedIpUseCasesTest {
    private val events = mutableListOf<String>()
    private val repository = FakeRepository(events)
    private val selection = FakeSelection(events)
    private val signupState = FakeSignupState()
    private val vpn =
        object : ConnectionManager {
            override fun isConnected() = true

            override suspend fun connect(
                server: VpnServer,
                isManual: Boolean,
                stopCallback: () -> Unit,
                showDialog: () -> Unit,
            ) = Unit

            override suspend fun connectToLastKnownOrOptimalServer() = Unit

            override suspend fun reconnect(
                server: VpnServer,
                stopCallback: () -> Unit,
            ) = Unit

            override fun isConnectionInProgress() = false

            override suspend fun disconnect() {
                events += "disconnect"
            }
        }

    @Test
    fun `activating forgets a bought token once it's active`() =
        runTest {
            signupState.purchasedToken.value = "bought"
            repository.activation = DipActivationResult.Active

            assertEquals(DipActivationResult.Active, ActivateDedicatedIpUseCase(repository, signupState)("bought"))
            assertEquals("", signupState.purchasedToken.value)
        }

    @Test
    fun `a failed activation keeps the bought token`() =
        runTest {
            signupState.purchasedToken.value = "bought"
            repository.activation = DipActivationResult.Invalid

            ActivateDedicatedIpUseCase(repository, signupState)("bought")

            assertEquals("bought", signupState.purchasedToken.value)
        }

    @Test
    fun `removing the selected Dedicated IP clears the selection and disconnects`() =
        runTest {
            selection.selected = "dip-region"

            RemoveDedicatedIpUseCase(repository, selection, vpn)("dip-region", "token")

            assertEquals(listOf("remove token", "unquick dip-region", "clear selection", "disconnect"), events)
        }

    @Test
    fun `removing another Dedicated IP leaves the connection alone`() =
        runTest {
            selection.selected = "other-region"

            RemoveDedicatedIpUseCase(repository, selection, vpn)("dip-region", "token")

            assertEquals(listOf("remove token", "unquick dip-region"), events)
        }

    @Test
    fun `removing a Dedicated IP the user doesn't have does nothing more`() =
        runTest {
            repository.has = false

            RemoveDedicatedIpUseCase(repository, selection, vpn)("dip-region", "token")

            assertEquals(listOf("remove token"), events)
        }

    @Test
    fun `fetches the token for the chosen country and keeps it`() =
        runTest {
            signupState.country = DedicatedIpSelectedCountry(countryCode = "DE", countryName = "Germany", regionName = "Berlin")
            val store = FakeStore(token = Result.success("new-token"))

            assertEquals(TokenFetchResult.Fetched, FetchPurchasedDipTokenUseCase(store, signupState)())
            assertEquals("DE/Berlin", store.fetchedFor)
            assertEquals("new-token", signupState.purchasedToken.value)
        }

    @Test
    fun `can't fetch a token without a chosen country`() =
        runTest {
            assertEquals(TokenFetchResult.NoCountrySelected, FetchPurchasedDipTokenUseCase(FakeStore(), signupState)())
        }

    @Test
    fun `signup is only offered on Google Play builds`() =
        runTest {
            assertEquals(true, IsDipSignupAvailableUseCase(appInfo("google"), signupState)().first())
            assertEquals(false, IsDipSignupAvailableUseCase(appInfo("fdroid"), signupState)().first())
        }

    private fun appInfo(flavor: String) =
        object : AppInfo {
            override val buildFlavor = flavor
            override val buildType = "debug"
            override val versionName = "1.0"
            override val versionCode = 1
            override val isFreshInstall = false
        }
}