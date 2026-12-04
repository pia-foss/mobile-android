package com.kape.account.domain.usecase

import com.kape.account.domain.AccountDetails
import com.kape.account.domain.AccountDetailsRepository
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.yield
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test

@OptIn(ExperimentalCoroutinesApi::class)
internal class GetAccountDetailsUseCaseTest {
    private val account = AccountDetails("p1234567", isExpired = false, daysRemaining = 30, showExpiryWarning = false)

    // Answers immediately, then after a suspension, alternately, so the use case handles both.
    private fun repository(failures: Int) =
        mockk<AccountDetailsRepository> {
            var calls = 0
            coEvery { getAccountDetails() } coAnswers {
                val call = calls++
                if (call % 2 == 1) yield()
                account.takeIf { call >= failures }
            }
        }

    @Test
    fun `returns the account from the first attempt without waiting`() =
        runTest {
            val repository = repository(failures = 0)

            assertEquals(account, GetAccountDetailsUseCase(repository)())
            coVerify(exactly = 1) { repository.getAccountDetails() }
            assertEquals(0L, currentTime)
        }

    @Test
    fun `retries until the account is fetched`() =
        runTest {
            val repository = repository(failures = 3)

            assertEquals(account, GetAccountDetailsUseCase(repository)())
            coVerify(exactly = 4) { repository.getAccountDetails() }
            assertEquals(3 * 300L, currentTime)
        }

    @Test
    fun `returns the account from the last attempt`() =
        runTest {
            val repository = repository(failures = 4)

            assertEquals(account, GetAccountDetailsUseCase(repository)())
            coVerify(exactly = 5) { repository.getAccountDetails() }
        }

    @Test
    fun `gives up after five attempts`() =
        runTest {
            val repository = repository(failures = Int.MAX_VALUE)

            assertNull(GetAccountDetailsUseCase(repository)())
            coVerify(exactly = 5) { repository.getAccountDetails() }
            assertEquals(4 * 300L, currentTime)
        }

    @Test
    fun `stops retrying when cancelled`() =
        runTest {
            val repository = repository(failures = Int.MAX_VALUE)
            val details = async { GetAccountDetailsUseCase(repository)() }
            advanceTimeBy(450)

            details.cancel()
            advanceUntilIdle()

            coVerify(exactly = 2) { repository.getAccountDetails() }
        }

    @Test
    fun `the subscription ends the remaining days from now`() {
        assertEquals(1_000L + 30 * 86_400_000L, account.expiresAtMillis(nowMillis = 1_000L))
    }
}