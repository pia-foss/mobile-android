package com.kape.account.data

import com.kape.account.domain.LoginResult
import com.privateinternetaccess.account.AccountRequestError
import com.privateinternetaccess.account.AndroidAccountAPI
import io.mockk.MockKStubScope
import io.mockk.every
import io.mockk.justRun
import io.mockk.mockk
import io.mockk.slot
import io.mockk.verify
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test

private typealias ErrorsCallback = (List<AccountRequestError>) -> Unit

@OptIn(ExperimentalCoroutinesApi::class)
internal class AccountAuthenticationRepositoryTest {
    private val api = mockk<AndroidAccountAPI>()
    private val repository = AccountAuthenticationRepository(api)
    private var apiToken: String? = null
    private var vpnToken: String? = null

    @BeforeEach
    fun setUp() {
        every { api.apiToken() } answers { apiToken }
        every { api.vpnToken() } answers { vpnToken }
    }

    private fun loadsTokens(
        api: String?,
        vpn: String?,
    ) {
        every { this@AccountAuthenticationRepositoryTest.api.loadPersistedTokens(any()) } answers {
            apiToken = api
            vpnToken = vpn
            firstArg<() -> Unit>()()
        }
    }

    private fun MockKStubScope<Unit, Unit>.repliesWith(vararg errors: AccountRequestError) =
        answers { lastArg<ErrorsCallback>()(errors.toList()) }

    @Test
    fun `is logged in from cached tokens without loading them`() =
        runTest {
            apiToken = "api"
            vpnToken = "vpn"

            assertTrue(repository.isLoggedIn())
            verify(exactly = 0) { api.loadPersistedTokens(any()) }
        }

    @Test
    fun `loads the stored tokens after a cold start`() =
        runTest {
            loadsTokens(api = "api", vpn = "vpn")

            assertTrue(repository.isLoggedIn())
            verify(exactly = 1) { api.loadPersistedTokens(any()) }
        }

    @Test
    fun `waits for the stored tokens to finish loading`() =
        runTest {
            val loaded = slot<() -> Unit>()
            justRun { api.loadPersistedTokens(capture(loaded)) }
            val loggedIn = async { repository.isLoggedIn() }
            runCurrent()

            apiToken = "api"
            vpnToken = "vpn"
            loaded.captured()

            assertTrue(loggedIn.await())
        }

    @Test
    fun `stops checking the tokens when cancelled while loading them`() =
        runTest {
            val loaded = slot<() -> Unit>()
            justRun { api.loadPersistedTokens(capture(loaded)) }
            val loggedIn = async { repository.isLoggedIn() }
            runCurrent()

            loggedIn.cancel()
            runCurrent()

            assertTrue(loggedIn.isCompleted)
            loaded.captured()
            verify(exactly = 1) { api.apiToken() }
        }

    @Test
    fun `waits for the account server to answer`() =
        runTest {
            val callback = slot<ErrorsCallback>()
            justRun { api.loginWithCredentials("user", "secret", capture(callback)) }
            val result = async { repository.loginWithCredentials("user", "secret") }
            runCurrent()

            assertFalse(result.isCompleted)
            callback.captured(listOf(AccountRequestError(503, "down")))

            val unavailable = result.await() as LoginResult.ServiceUnavailable
            assertEquals(503, unavailable.code)
            assertEquals("down", unavailable.message)
        }

    @Test
    fun `a cancelled request stops waiting for the account server`() =
        runTest {
            justRun { api.logout(any()) }
            val result = async { repository.logout() }
            runCurrent()

            result.cancel()
            runCurrent()

            assertTrue(result.isCompleted)
        }

    @Test
    fun `is not logged in when a token is still missing after loading`() =
        runTest {
            loadsTokens(api = "api", vpn = null)

            assertFalse(repository.isLoggedIn())
        }

    @Test
    fun `is not logged in with an empty token`() =
        runTest {
            loadsTokens(api = "", vpn = "vpn")

            assertFalse(repository.isLoggedIn())
        }

    @Test
    fun `is not logged in with an empty vpn token`() =
        runTest {
            loadsTokens(api = "api", vpn = "")

            assertFalse(repository.isLoggedIn())
        }

    @Test
    fun `loads the stored tokens when only one is cached`() =
        runTest {
            apiToken = "api"
            loadsTokens(api = "api", vpn = "vpn")

            assertTrue(repository.isLoggedIn())
            verify(exactly = 1) { api.loadPersistedTokens(any()) }
        }

    @Test
    fun `logs in with credentials`() =
        runTest {
            every { api.loginWithCredentials("user", "secret", any()) }.repliesWith()

            assertEquals(LoginResult.Success, repository.loginWithCredentials("user", "secret"))
        }

    @Test
    fun `logs in with credentials and maps the account errors`() =
        runTest {
            every { api.loginWithCredentials("user", "secret", any()) }.repliesWith(AccountRequestError(401, "unauthorized"))

            assertEquals(LoginResult.Failed, repository.loginWithCredentials("user", "secret"))
        }

    @Test
    fun `requests a login link`() =
        runTest {
            every { api.loginLink("me@example.com", any()) }.repliesWith()

            assertEquals(LoginResult.Success, repository.requestLoginLink("me@example.com"))
        }

    @Test
    fun `requesting a login link maps the account errors`() =
        runTest {
            every { api.loginLink("me@example.com", any()) }.repliesWith(AccountRequestError(429, "throttled"))

            assertEquals(LoginResult.Throttled, repository.requestLoginLink("me@example.com"))
        }

    @Test
    fun `logs in with a Google Play receipt`() =
        runTest {
            every { api.loginWithReceipt("google_play", "token", "yearly", "com.kape.vpn", any()) }
                .repliesWith(AccountRequestError(402, "expired"))

            assertEquals(LoginResult.Expired, repository.loginWithReceipt("token", "yearly", "com.kape.vpn"))
        }

    @Test
    fun `logs in with a login link token by migrating it`() =
        runTest {
            every { api.migrateApiToken("abc", any()) }.repliesWith(AccountRequestError(503, "down"))

            assertEquals(LoginResult.ServiceUnavailable(503, "down"), repository.loginWithToken("abc"))
        }

    @Test
    fun `logout succeeds only without errors`() =
        runTest {
            every { api.logout(any()) }.repliesWith()
            assertTrue(repository.logout())

            every { api.logout(any()) }.repliesWith(AccountRequestError(500, "error"))
            assertFalse(repository.logout())
        }
}