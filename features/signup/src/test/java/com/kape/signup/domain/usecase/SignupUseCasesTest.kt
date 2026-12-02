package com.kape.signup.domain.usecase

import com.kape.data.ComposeDestination
import com.kape.data.Subscribe
import com.kape.data.TvWelcome
import com.kape.data.TvWelcomeBack
import com.kape.data.WelcomeBack
import com.kape.signup.FakeConsent
import com.kape.signup.FakeStore
import com.kape.signup.domain.Credentials
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.Arguments
import org.junit.jupiter.params.provider.MethodSource

internal class SignupUseCasesTest {
    private val consent = FakeConsent()

    @ParameterizedTest(name = "tv={0} subscribed={1} -> {2}")
    @MethodSource("firstLaunchCases")
    fun `on first launch, consent leads on to the right screen`(
        isTv: Boolean,
        isSubscribed: Boolean,
        expected: ComposeDestination,
    ) = runTest {
        val destination =
            SubmitConsentUseCase(consent, FakeStore(isSubscribed = isSubscribed))(allowSharing = true, isFirstScreen = true, isTv = isTv)

        assertEquals(expected, destination)
        assertEquals(true, consent.allowSharing)
    }

    @Test
    fun `consent asked during signup continues in place`() =
        runTest {
            assertNull(
                SubmitConsentUseCase(consent, FakeStore(isSubscribed = false))(allowSharing = false, isFirstScreen = false, isTv = false),
            )
            assertEquals(false, consent.allowSharing)
        }

    @Test
    fun `after a purchase, asks for consent only if it was never answered`() =
        runTest {
            val step = GetPostPurchaseStepUseCase(consent)
            assertEquals(PostPurchaseStep.Consent, step())

            consent.decided = true
            assertEquals(PostPurchaseStep.Email, step())
        }

    @Test
    fun `signup needs an email`() =
        runTest {
            assertEquals(SignupResult.InvalidEmail, CompleteSignupUseCase { error("not called") }(" "))
        }

    @Test
    fun `signup returns the new account, or fails`() =
        runTest {
            val credentials = Credentials("active", "p1234567", "secret")

            assertEquals(SignupResult.SignedUp(credentials), CompleteSignupUseCase { credentials }("a@b.c"))
            assertEquals(SignupResult.Failed, CompleteSignupUseCase { null }("a@b.c"))
        }

    companion object {
        @JvmStatic
        fun firstLaunchCases() =
            listOf(
                Arguments.of(false, false, Subscribe),
                Arguments.of(false, true, WelcomeBack),
                Arguments.of(true, false, TvWelcome),
                Arguments.of(true, true, TvWelcomeBack),
            )
    }
}