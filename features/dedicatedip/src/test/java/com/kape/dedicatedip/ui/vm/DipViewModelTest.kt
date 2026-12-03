package com.kape.dedicatedip.ui.vm

import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.text.input.TextFieldValue
import com.kape.contracts.AppInfo
import com.kape.contracts.ConnectionManager
import com.kape.contracts.Router
import com.kape.data.ComposeDestination
import com.kape.data.DedicatedIpLocationSelection
import com.kape.dedicatedip.FakeRepository
import com.kape.dedicatedip.FakeSelection
import com.kape.dedicatedip.FakeSignupState
import com.kape.dedicatedip.FakeStore
import com.kape.dedicatedip.domain.DipActivationResult
import com.kape.dedicatedip.domain.DipCountry
import com.kape.dedicatedip.domain.DipMonthlyPlan
import com.kape.dedicatedip.domain.DipYearlyPlan
import com.kape.dedicatedip.domain.usecase.ActivateDedicatedIpUseCase
import com.kape.dedicatedip.domain.usecase.FetchPurchasedDipTokenUseCase
import com.kape.dedicatedip.domain.usecase.IsDipSignupAvailableUseCase
import com.kape.dedicatedip.domain.usecase.ObserveDedicatedIpServersUseCase
import com.kape.dedicatedip.domain.usecase.RemoveDedicatedIpUseCase
import com.kape.dedicatedip.ui.DedicatedIpStep
import com.kape.dip.data.DedicatedIpSelectedCountry
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test

@OptIn(ExperimentalCoroutinesApi::class)
internal class DipViewModelTest {
    private val events = mutableListOf<String>()
    private val repository = FakeRepository(events)
    private val signupState = FakeSignupState()
    private val store = FakeStore()
    private val destinations = mutableListOf<ComposeDestination>()

    private lateinit var viewModel: DipViewModel

    @BeforeEach
    fun setUp() {
        Dispatchers.setMain(StandardTestDispatcher())
        viewModel =
            DipViewModel(
                router = mockk<Router> { every { updateDestination(any()) } answers { destinations += firstArg<ComposeDestination>() } },
                activateDedicatedIp = ActivateDedicatedIpUseCase(repository, signupState),
                removeDedicatedIp = RemoveDedicatedIpUseCase(repository, FakeSelection(events), mockk<ConnectionManager>()),
                isDipSignupAvailable = IsDipSignupAvailableUseCase(mockk<AppInfo>(), signupState),
                fetchPurchasedDipToken = FetchPurchasedDipTokenUseCase(store, signupState),
                store = store,
                signupState = signupState,
                observeDedicatedIpServers = mockk<ObserveDedicatedIpServersUseCase> { every { this@mockk() } returns flowOf(emptyList()) },
            )
    }

    @AfterEach
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `an active or expired token clears the field, an invalid one stays for correcting`() =
        runTest {
            listOf(
                DipActivationResult.Active to "",
                DipActivationResult.Expired to "",
                DipActivationResult.Invalid to "typo",
            ).forEach { (result, expectedText) ->
                repository.activation = result
                val field = mutableStateOf(TextFieldValue("typo"))

                viewModel.activateDedicatedIp(field)
                advanceUntilIdle()

                assertEquals(result, viewModel.activationState.value)
                assertEquals(expectedText, field.value.text)
            }
        }

    @Test
    fun `no supported countries shows the fetch error instead of the country dialog`() =
        runTest {
            viewModel.showSupportedCountriesDialog.value = true

            viewModel.getDipSupportedCountries()
            advanceUntilIdle()

            assertTrue(viewModel.showFetchingNeededInformationError.value)
            assertFalse(viewModel.showSupportedCountriesDialog.value)
        }

    @Test
    fun `without a saved choice, the first region of the first country that has one is selected`() =
        runTest {
            store.countries = listOf(country("XX", regions = emptyList()), country("DE", regions = listOf("Berlin", "Frankfurt")))

            viewModel.getDipSupportedCountries()
            advanceUntilIdle()

            assertEquals(DedicatedIpSelectedCountry("DE", "DE country", "Berlin"), signupState.country)
            assertEquals(store.countries, viewModel.supportedDipCountriesList.value)
        }

    @Test
    fun `countries that all lack regions show the fetch error instead of crashing`() =
        runTest {
            store.countries = listOf(country("XX", regions = emptyList()))

            viewModel.getDipSupportedCountries()
            advanceUntilIdle()

            assertTrue(viewModel.showFetchingNeededInformationError.value)
            assertNull(signupState.country)
        }

    @Test
    fun `a saved country choice is kept`() =
        runTest {
            val saved = DedicatedIpSelectedCountry("US", "United States", "Chicago")
            signupState.country = saved
            store.countries = listOf(country("DE", regions = listOf("Berlin")))

            viewModel.getDipSupportedCountries()
            advanceUntilIdle()

            assertEquals(saved, signupState.country)
        }

    @Test
    fun `the yearly plan is preselected, unless the user already picked one`() =
        runTest {
            store.yearly = YEARLY

            viewModel.getDipYearlyPlan()
            advanceUntilIdle()
            assertEquals("yearly", signupState.selectedProductId.value)

            signupState.selectedProductId.value = "monthly"
            viewModel.getDipYearlyPlan()
            advanceUntilIdle()
            assertEquals("monthly", signupState.selectedProductId.value)
            assertFalse(viewModel.showFetchingPlansSpinner.value)
        }

    @Test
    fun `no plans at all shows the fetch error`() =
        runTest {
            viewModel.getDipMonthlyPlan()
            viewModel.getDipYearlyPlan()
            advanceUntilIdle()

            assertTrue(viewModel.showFetchingNeededInformationError.value)
            assertTrue(viewModel.showFetchingPlansSpinner.value)
        }

    @Test
    fun `a plan already bought but not registered goes straight to location selection`() =
        runTest {
            store.monthly = MONTHLY
            store.unregistered = listOf("monthly")

            viewModel.getDipMonthlyPlan()
            advanceUntilIdle()

            assertEquals(listOf<ComposeDestination>(DedicatedIpLocationSelection), destinations)
            assertFalse(viewModel.showSupportedCountriesDialog.value)
        }

    @Test
    fun `a plan with nothing pending shows the supported countries`() =
        runTest {
            store.monthly = MONTHLY
            store.unregistered = emptyList()

            viewModel.getDipMonthlyPlan()
            advanceUntilIdle()

            assertTrue(viewModel.showSupportedCountriesDialog.value)
            assertTrue(destinations.isEmpty())
        }

    @Test
    fun `a registered purchase fetches the token and finishes signup`() =
        runTest {
            signupState.country = DedicatedIpSelectedCountry("DE", "Germany", "Berlin")
            store.token = Result.success("dip-token")

            viewModel.validateSubscriptionPurchase()
            advanceUntilIdle()

            assertEquals(DedicatedIpStep.SignupSuccess, viewModel.state.value)
            assertEquals("dip-token", signupState.purchasedToken.value)
            assertFalse(viewModel.showSpinner.value)
        }

    @Test
    fun `a purchase that fails to register shows the validation error and fetches no token`() =
        runTest {
            signupState.country = DedicatedIpSelectedCountry("DE", "Germany", "Berlin")
            store.token = Result.success("dip-token")
            store.registerSucceeds = false

            viewModel.validateSubscriptionPurchase()
            advanceUntilIdle()

            assertTrue(viewModel.showPurchaseValidationError.value)
            assertNull(store.fetchedFor)
            assertNull(viewModel.state.value)
        }

    @Test
    fun `a token that can't be fetched shows the token error`() =
        runTest {
            signupState.country = DedicatedIpSelectedCountry("DE", "Germany", "Berlin")

            viewModel.fetchPurchasedDedicatedIpToken()
            advanceUntilIdle()

            assertTrue(viewModel.showTokenRetrievalError.value)
            assertNull(viewModel.state.value)
        }

    @Test
    fun `unacknowledged purchases are registered on resume, and nothing happens without them`() =
        runTest {
            store.monthly = MONTHLY
            store.unregistered = emptyList()
            viewModel.resumePossibleUnacknowledgedDipPurchases()
            advanceUntilIdle()
            assertEquals(0, store.registrations)

            store.unregistered = listOf("monthly")
            viewModel.resumePossibleUnacknowledgedDipPurchases()
            advanceUntilIdle()
            assertEquals(1, store.registrations)
        }

    private fun country(
        code: String,
        regions: List<String>,
    ) = DipCountry(code, "$code country", regions, emptyList())

    private companion object {
        val MONTHLY = DipMonthlyPlan("monthly", "$5")
        val YEARLY = DipYearlyPlan("yearly", "$50", "$4.17")
    }
}