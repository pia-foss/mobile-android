package com.kape.account.data

import com.kape.account.domain.AccountDetails
import com.privateinternetaccess.account.AccountRequestError
import com.privateinternetaccess.account.AndroidAccountAPI
import com.privateinternetaccess.account.model.response.AccountInformation
import io.mockk.every
import io.mockk.justRun
import io.mockk.mockk
import io.mockk.slot
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

private typealias DetailsCallback = (AccountInformation?, List<AccountRequestError>) -> Unit

@OptIn(ExperimentalCoroutinesApi::class)
internal class ApiAccountDetailsRepositoryTest {
    private val api = mockk<AndroidAccountAPI>()
    private val repository = ApiAccountDetailsRepository(api)

    private fun replies(
        details: AccountInformation?,
        vararg errors: AccountRequestError,
    ) {
        every { api.accountDetails(any()) } answers { firstArg<DetailsCallback>()(details, errors.toList()) }
    }

    @Test
    fun `maps the account information to account details`() =
        runTest {
            replies(accountInformation(username = "p1234567", expired = true, daysRemaining = 3, expireAlert = true))

            assertEquals(
                AccountDetails(username = "p1234567", isExpired = true, daysRemaining = 3, showExpiryWarning = true),
                repository.getAccountDetails(),
            )
        }

    @Test
    fun `waits for the account server to answer`() =
        runTest {
            val callback = slot<DetailsCallback>()
            justRun { api.accountDetails(capture(callback)) }
            val details = async { repository.getAccountDetails() }
            runCurrent()

            assertFalse(details.isCompleted)
            callback.captured(
                accountInformation(username = "p7654321", expired = false, daysRemaining = 12, expireAlert = true),
                emptyList(),
            )

            with(checkNotNull(details.await())) {
                assertEquals("p7654321", username)
                assertFalse(isExpired)
                assertEquals(12, daysRemaining)
                assertTrue(showExpiryWarning)
            }
        }

    @Test
    fun `maps an expired account without an expiry warning`() =
        runTest {
            replies(accountInformation(username = "p1234567", expired = true, daysRemaining = 0, expireAlert = false))

            with(checkNotNull(repository.getAccountDetails())) {
                assertTrue(isExpired)
                assertFalse(showExpiryWarning)
            }
        }

    @Test
    fun `a cancelled request stops waiting for the account server`() =
        runTest {
            justRun { api.accountDetails(any()) }
            val details = async { repository.getAccountDetails() }
            runCurrent()

            details.cancel()
            runCurrent()

            assertTrue(details.isCompleted)
        }

    @Test
    fun `returns null when the request returns no account`() =
        runTest {
            replies(null, AccountRequestError(500, "error"))

            assertNull(repository.getAccountDetails())
        }

    @Test
    fun `returns null when there is no account and no error`() =
        runTest {
            replies(null)

            assertNull(repository.getAccountDetails())
        }

    @Test
    fun `maps the account even when the request also reports errors`() =
        runTest {
            replies(
                accountInformation(username = "p1234567", expired = false, daysRemaining = 30, expireAlert = false),
                AccountRequestError(500, "error"),
            )

            assertEquals(
                AccountDetails(username = "p1234567", isExpired = false, daysRemaining = 30, showExpiryWarning = false),
                repository.getAccountDetails(),
            )
        }

    private fun accountInformation(
        username: String,
        expired: Boolean,
        daysRemaining: Int,
        expireAlert: Boolean,
    ) = AccountInformation(
        active = !expired,
        canInvite = false,
        canceled = false,
        daysRemaining = daysRemaining,
        email = "user@example.com",
        expirationTime = 0,
        expireAlert = expireAlert,
        expired = expired,
        needsPayment = false,
        plan = "monthly",
        productId = "product",
        recurring = true,
        renewUrl = "https://example.com",
        renewable = true,
        username = username,
    )
}