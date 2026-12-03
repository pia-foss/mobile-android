package com.kape.signup.ui.vm

import android.app.Activity
import com.kape.account.domain.usecase.GetPostLoginDestinationUseCase
import com.kape.contracts.NetworkStatus
import com.kape.contracts.PermissionStatus
import com.kape.contracts.Router
import com.kape.data.ComposeDestination
import com.kape.data.Connection
import com.kape.data.LoginWithCredentials
import com.kape.data.Subscribe
import com.kape.signup.FakeConsent
import com.kape.signup.FakeStore
import com.kape.signup.domain.Credentials
import com.kape.signup.domain.Plan
import com.kape.signup.domain.StoreOffer
import com.kape.signup.domain.usecase.CompleteSignupUseCase
import com.kape.signup.domain.usecase.GetPostPurchaseStepUseCase
import com.kape.signup.domain.usecase.SubmitConsentUseCase
import com.kape.signup.ui.AMAZON_LOGIN
import com.kape.signup.ui.CONSENT
import com.kape.signup.ui.EMAIL
import com.kape.signup.ui.ERROR_EMAIL_INVALID
import com.kape.signup.ui.ERROR_REGISTRATION
import com.kape.signup.ui.LOADING
import com.kape.signup.ui.NO_IN_APP_SUBSCRIPTIONS
import com.kape.signup.ui.SUBSCRIPTIONS_FAILED_TO_LOAD
import com.kape.signup.ui.SignupStep
import com.kape.signup.ui.signedUp
import com.kape.utils.PlatformUtils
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
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test

@OptIn(ExperimentalCoroutinesApi::class)
internal class SignupViewModelTest {
    private val store = FakeStore()
    private val consent = FakeConsent()
    private val activity = mockk<Activity>()
    private val credentials = Credentials("active", "p1234567", "secret")
    private var signupResult: Credentials? = credentials
    private val destinations = mutableListOf<ComposeDestination>()
    private val router =
        mockk<Router> {
            every { updateDestination(any()) } answers {
                destinations += firstArg<ComposeDestination>()
                store.calls += "navigate"
            }
        }

    private lateinit var viewModel: SignupViewModel

    @BeforeEach
    fun setUp() {
        Dispatchers.setMain(StandardTestDispatcher())
        viewModel =
            SignupViewModel(
                router = router,
                store = store,
                submitConsent = SubmitConsentUseCase(consent, store),
                getPostPurchaseStep = GetPostPurchaseStepUseCase(consent),
                completeSignup = CompleteSignupUseCase { signupResult },
                getPostLoginDestination =
                    GetPostLoginDestinationUseCase(
                        mockk<PermissionStatus> {
                            every { isVpnProfileInstalled() } returns true
                            every { areNotificationsAllowed() } returns true
                        },
                    ),
                platformUtils = mockk<PlatformUtils> { every { isTv() } returns false },
                networkStatus = mockk<NetworkStatus> { every { isOnline } returns MutableStateFlow(true) },
            )
    }

    @AfterEach
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `the screen follows what the store offers`() =
        runTest {
            listOf(
                StoreOffer.Loading to LOADING,
                StoreOffer.PlansUnavailable to SUBSCRIPTIONS_FAILED_TO_LOAD,
                StoreOffer.WebsiteOnly to NO_IN_APP_SUBSCRIPTIONS,
                StoreOffer.StoreLoginOnly to AMAZON_LOGIN,
            ).forEach { (offer, expected) ->
                store.offer.value = offer
                runCurrent()
                assertEquals(expected, viewModel.state.value)
            }
        }

    @Test
    fun `plans are shown with the yearly one preselected`() =
        runTest {
            store.offer.value = StoreOffer.Plans(yearly = YEARLY, monthly = MONTHLY)
            runCurrent()

            assertEquals(SignupStep.Subscriptions(true), viewModel.state.value.step)
            assertEquals(
                YEARLY,
                viewModel.state.value.subscriptionData
                    ?.selected
                    ?.value,
            )
            assertEquals(
                MONTHLY,
                viewModel.state.value.subscriptionData
                    ?.monthly,
            )
        }

    @Test
    fun `after a purchase, consent is asked only if never answered`() =
        runTest {
            // purchaseCompleted doesn't replay, so the ViewModel must be collecting before it emits.
            runCurrent()

            store.purchaseCompleted.tryEmit(Unit)
            runCurrent()
            assertEquals(CONSENT, viewModel.state.value)

            consent.decided = true
            store.purchaseCompleted.tryEmit(Unit)
            runCurrent()
            assertEquals(EMAIL, viewModel.state.value)
        }

    @Test
    fun `a purchase left unfinished resumes at the email step instead of loading plans`() =
        runTest {
            store.resumablePurchase = true

            viewModel.loadPrices(activity)
            runCurrent()

            assertEquals(EMAIL, viewModel.state.value)
            assertEquals(emptyList<String>(), store.calls)
        }

    @Test
    fun `without an unfinished purchase, plans are loaded`() =
        runTest {
            viewModel.loadPrices(activity)
            runCurrent()

            assertEquals(listOf("loadPlans"), store.calls)
        }

    @Test
    fun `consent on the first screen moves on, consent during signup continues to the email step`() =
        runTest {
            viewModel.allowEventSharing(allow = true, isFirstScreen = true)
            runCurrent()
            assertEquals(listOf<ComposeDestination>(Subscribe), destinations)

            viewModel.allowEventSharing(allow = false, isFirstScreen = false)
            runCurrent()
            assertEquals(EMAIL, viewModel.state.value)
            assertEquals(false, consent.allowSharing)
        }

    @Test
    fun `registering shows the new account, or the matching error`() =
        runTest {
            viewModel.register("a@b.c")
            runCurrent()
            assertEquals(signedUp(credentials), viewModel.state.value)

            viewModel.register(" ")
            runCurrent()
            assertEquals(ERROR_EMAIL_INVALID, viewModel.state.value)

            signupResult = null
            viewModel.register("a@b.c")
            runCurrent()
            assertEquals(ERROR_REGISTRATION, viewModel.state.value)
        }

    @Test
    fun `leaving for login or finishing signup navigates, then resets the store`() {
        viewModel.navigateToLogin()
        viewModel.completeSubscription()

        assertEquals(listOf(LoginWithCredentials, Connection), destinations)
        assertEquals(listOf("navigate", "reset", "navigate", "reset"), store.calls)
    }

    private companion object {
        val YEARLY = Plan("yearly", "P1Y", hasFreeTrial = true, mainPrice = "$39.99", freeTrialDuration = "P7D")
        val MONTHLY = Plan("monthly", "P1M", hasFreeTrial = false, mainPrice = "$11.99", freeTrialDuration = null)
    }
}