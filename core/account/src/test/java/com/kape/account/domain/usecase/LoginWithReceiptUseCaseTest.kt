package com.kape.account.domain.usecase

import com.kape.account.domain.AuthenticationRepository
import com.kape.account.domain.LoginResult
import io.mockk.coEvery
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

internal class LoginWithReceiptUseCaseTest {
    private val repository =
        mockk<AuthenticationRepository> {
            coEvery { loginWithReceipt("token", "yearly", "com.kape.vpn") } returns LoginResult.Throttled
        }

    @Test
    fun `logs in with the receipt and returns the result`() =
        runTest {
            assertEquals(LoginResult.Throttled, LoginWithReceiptUseCase(repository)("token", "yearly", "com.kape.vpn"))
        }
}