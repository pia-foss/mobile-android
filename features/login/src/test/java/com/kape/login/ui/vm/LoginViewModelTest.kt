package com.kape.login.ui.vm

import com.kape.account.domain.LoginResult
import com.kape.account.domain.usecase.GetPostLoginDestinationUseCase
import com.kape.account.domain.usecase.LoginWithPurchaseHistoryUseCase
import com.kape.account.domain.usecase.LoginWithReceiptUseCase
import com.kape.contracts.NetworkStatus
import com.kape.contracts.PurchaseHistoryState
import com.kape.contracts.Router
import com.kape.data.ComposeDestination
import com.kape.data.Connection
import com.kape.data.VpnPermission
import com.kape.login.FakeAppInfo
import com.kape.login.FakeAuthentication
import com.kape.login.FakeDevice
import com.kape.login.FakeFlags
import com.kape.login.FakePermissions
import com.kape.login.FakePurchaseHistory
import com.kape.login.domain.LoginFailureTracker
import com.kape.login.domain.usecase.BuildLoginSupportTicketUrlUseCase
import com.kape.login.domain.usecase.IsLoginSupportEnabledUseCase
import com.kape.login.domain.usecase.LoginWithCredentialsUseCase
import com.kape.login.ui.EXPIRED
import com.kape.login.ui.RECEIPT_FAILED
import com.kape.login.ui.SERVICE_UNAVAILABLE
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test

@OptIn(ExperimentalCoroutinesApi::class)
internal class LoginViewModelTest {
    private val authentication = FakeAuthentication()
    private val permissions = FakePermissions()
    private val purchaseHistory = FakePurchaseHistory()
    private val destinations = mutableListOf<ComposeDestination>()
    private val router = mockk<Router> { every { updateDestination(any()) } answers { destinations += firstArg<ComposeDestination>() } }
    private val serviceDown = LoginResult.ServiceUnavailable(503, "down")

    @BeforeEach
    fun setUp() {
        Dispatchers.setMain(StandardTestDispatcher())
    }

    @AfterEach
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun viewModel(
        supportEnabled: Boolean = true,
        flavor: String = "google",
    ): LoginViewModel {
        val postLogin = GetPostLoginDestinationUseCase(permissions)
        return LoginViewModel(
            router = router,
            loginWithCredentials = LoginWithCredentialsUseCase(authentication),
            loginWithPurchaseHistory = LoginWithPurchaseHistoryUseCase(purchaseHistory, LoginWithReceiptUseCase(authentication), postLogin),
            getPostLoginDestination = postLogin,
            failureTracker = LoginFailureTracker(),
            isLoginSupportEnabled = IsLoginSupportEnabledUseCase(if (supportEnabled) FakeFlags("login-support-dialog") else FakeFlags()),
            buildSupportTicketUrl = BuildLoginSupportTicketUrlUseCase(FakeAppInfo(), FakeDevice),
            appInfo = FakeAppInfo(flavor),
            networkStatus = mockk<NetworkStatus> { every { isOnline } returns MutableStateFlow(true) },
        )
    }

    @Test
    fun `a successful login goes to the next post-login screen`() =
        runTest {
            permissions.vpnAllowed = false

            viewModel().login("user", "secret")
            runCurrent()

            assertEquals(listOf<ComposeDestination>(VpnPermission), destinations)
        }

    @Test
    fun `a failed login shows its error and stays`() =
        runTest {
            authentication.result = LoginResult.Expired
            val viewModel = viewModel()

            viewModel.login("user", "secret")
            runCurrent()

            assertEquals(EXPIRED, viewModel.state.value)
            assertTrue(destinations.isEmpty())
        }

    @Test
    fun `the support dialog appears on the second service failure in a row, with a ticket url`() =
        runTest {
            authentication.result = serviceDown
            val viewModel = viewModel()

            viewModel.login("user", "secret")
            runCurrent()
            assertEquals(SERVICE_UNAVAILABLE, viewModel.state.value)
            assertFalse(viewModel.showSupportDialog.value)

            viewModel.login("user", "secret")
            runCurrent()
            assertTrue(viewModel.showSupportDialog.value)
            assertNotNull(viewModel.getSupportTicketUrl())

            viewModel.onSupportDialogDismissed()
            assertFalse(viewModel.showSupportDialog.value)
        }

    @Test
    fun `another kind of failure in between starts the count again`() =
        runTest {
            val viewModel = viewModel()

            listOf(serviceDown, LoginResult.Failed, serviceDown).forEach {
                authentication.result = it
                viewModel.login("user", "secret")
                runCurrent()
            }

            assertFalse(viewModel.showSupportDialog.value)
        }

    @Test
    fun `with the support flag off, service failures never show the dialog`() =
        runTest {
            authentication.result = serviceDown
            val viewModel = viewModel(supportEnabled = false)

            repeat(3) {
                viewModel.login("user", "secret")
                runCurrent()
            }

            assertFalse(viewModel.showSupportDialog.value)
            assertNull(viewModel.getSupportTicketUrl())
        }

    @Test
    fun `logging in with a store purchase goes to the post-login screen`() =
        runTest {
            purchaseHistory.onRequest = { PurchaseHistoryState.Success("token", "yearly") }

            viewModel().loginWithReceipt("com.pia")
            runCurrent()

            assertEquals(listOf<ComposeDestination>(Connection), destinations)
            assertEquals(1, purchaseHistory.successesReported)
        }

    @Test
    fun `a purchase the server rejects, or no purchase at all, shows the receipt error`() =
        runTest {
            purchaseHistory.onRequest = { PurchaseHistoryState.Success("token", "yearly") }
            authentication.result = LoginResult.Failed
            val rejected = viewModel()
            rejected.loginWithReceipt("com.pia")
            runCurrent()

            purchaseHistory.onRequest = { PurchaseHistoryState.Failed }
            val noPurchase = viewModel()
            noPurchase.loginWithReceipt("com.pia")
            runCurrent()

            assertEquals(RECEIPT_FAILED, rejected.state.value)
            assertEquals(RECEIPT_FAILED, noPurchase.state.value)
            assertTrue(destinations.isEmpty())
        }

    @Test
    fun `the store login button is only on Google Play builds`() {
        assertTrue(viewModel(flavor = "google").shouldShowLoginWithReceiptButton)
        assertFalse(viewModel(flavor = "amazon").shouldShowLoginWithReceiptButton)
    }
}