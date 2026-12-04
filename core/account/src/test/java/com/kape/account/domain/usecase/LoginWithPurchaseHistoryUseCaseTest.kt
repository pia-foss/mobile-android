package com.kape.account.domain.usecase

import com.kape.account.domain.AuthenticationRepository
import com.kape.account.domain.LoginResult
import com.kape.contracts.PermissionStatus
import com.kape.contracts.PurchaseHistoryState
import com.kape.contracts.StorePurchaseHistory
import com.kape.data.Connection
import com.kape.data.VpnPermission
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.justRun
import io.mockk.mockk
import io.mockk.verify
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.Channel.Factory.RENDEZVOUS
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.buffer
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.yield
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

@OptIn(ExperimentalCoroutinesApi::class)
internal class LoginWithPurchaseHistoryUseCaseTest {
    private val state = MutableStateFlow<PurchaseHistoryState>(PurchaseHistoryState.Default)
    private var loginResult = CompletableDeferred<LoginResult>(LoginResult.Success)
    private var vpnProfileInstalled = true
    private val history =
        mockk<StorePurchaseHistory> {
            every { state } returns this@LoginWithPurchaseHistoryUseCaseTest.state
            justRun { request() }
            coEvery { onReceiptLoginSucceeded() } coAnswers { yield() }
        }
    private val repository =
        mockk<AuthenticationRepository> {
            coEvery { loginWithReceipt(any(), any(), PACKAGE) } coAnswers { loginResult.await() }
        }
    private val permissions =
        mockk<PermissionStatus> {
            every { isVpnProfileInstalled() } answers { vpnProfileInstalled }
            every { areNotificationsAllowed() } returns true
        }
    private val useCase =
        LoginWithPurchaseHistoryUseCase(history, LoginWithReceiptUseCase(repository), GetPostLoginDestinationUseCase(permissions))

    private fun TestScope.collect(): List<ReceiptLoginProgress> {
        val progress = mutableListOf<ReceiptLoginProgress>()
        // No buffer and a suspending collector, so every emit also resumes from a suspension.
        backgroundScope.launch {
            useCase(PACKAGE).buffer(RENDEZVOUS).collect {
                progress += it
                yield()
            }
        }
        runCurrent()
        return progress
    }

    private fun TestScope.publish(history: PurchaseHistoryState) {
        state.value = history
        runCurrent()
    }

    @Test
    fun `requests the purchase history and is idle until it arrives`() =
        runTest {
            val progress = collect()

            verify(exactly = 1) { history.request() }
            assertEquals(listOf(ReceiptLoginProgress.Idle), progress)
        }

    @Test
    fun `reports no purchase when the history request fails`() =
        runTest {
            val progress = collect()
            publish(PurchaseHistoryState.Failed)

            assertEquals(listOf(ReceiptLoginProgress.Idle, ReceiptLoginProgress.NoPurchase), progress)
        }

    @Test
    fun `logs in with the receipt, then goes to the post login destination`() =
        runTest {
            vpnProfileInstalled = false
            val progress = collect()
            publish(PurchaseHistoryState.Success("token", "yearly"))

            coVerify(exactly = 1) { repository.loginWithReceipt("token", "yearly", PACKAGE) }
            coVerify(exactly = 1) { history.onReceiptLoginSucceeded() }
            assertEquals(
                listOf(ReceiptLoginProgress.Idle, ReceiptLoginProgress.Loading, ReceiptLoginProgress.Succeeded(VpnPermission)),
                progress,
            )
        }

    @Test
    fun `reports the login failure without marking the receipt as used`() =
        runTest {
            loginResult = CompletableDeferred(LoginResult.Expired)
            val progress = collect()
            publish(PurchaseHistoryState.Success("token", "yearly"))

            coVerify(exactly = 0) { history.onReceiptLoginSucceeded() }
            assertEquals(
                listOf(ReceiptLoginProgress.Idle, ReceiptLoginProgress.Loading, ReceiptLoginProgress.Failed(LoginResult.Expired)),
                progress,
            )
        }

    @Test
    fun `a new purchase history cancels the login in progress`() =
        runTest {
            loginResult = CompletableDeferred()
            val progress = collect()
            publish(PurchaseHistoryState.Success("old", "monthly"))
            publish(PurchaseHistoryState.Failed)
            loginResult.complete(LoginResult.Success)
            runCurrent()

            coVerify(exactly = 0) { history.onReceiptLoginSucceeded() }
            assertEquals(
                listOf(ReceiptLoginProgress.Idle, ReceiptLoginProgress.Loading, ReceiptLoginProgress.NoPurchase),
                progress,
            )
        }

    @Test
    fun `waits for the receipt login to finish`() =
        runTest {
            loginResult = CompletableDeferred()
            val progress = collect()
            publish(PurchaseHistoryState.Success("token", "yearly"))
            assertEquals(ReceiptLoginProgress.Loading, progress.last())

            loginResult.complete(LoginResult.Success)
            runCurrent()

            assertEquals(ReceiptLoginProgress.Succeeded(Connection), progress.last())
        }

    @Test
    fun `stops when the collector is cancelled during the login`() =
        runTest {
            loginResult = CompletableDeferred()
            val progress = mutableListOf<ReceiptLoginProgress>()
            val job = launch { useCase(PACKAGE).toList(progress) }
            runCurrent()
            publish(PurchaseHistoryState.Success("token", "yearly"))

            job.cancel()
            loginResult.complete(LoginResult.Success)
            runCurrent()

            coVerify(exactly = 0) { history.onReceiptLoginSucceeded() }
            assertEquals(ReceiptLoginProgress.Loading, progress.last())
        }

    @Test
    fun `goes to the connection screen when permissions are granted`() =
        runTest {
            val progress = collect()
            publish(PurchaseHistoryState.Success("token", "yearly"))

            assertEquals(ReceiptLoginProgress.Succeeded(Connection), progress.last())
        }
}

private const val PACKAGE = "com.kape.vpn"