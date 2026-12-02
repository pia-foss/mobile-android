package com.kape.login.domain.usecase

import com.kape.account.domain.LoginResult
import com.kape.login.FakeAppInfo
import com.kape.login.FakeDevice
import com.kape.login.FakeFlags
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.net.URLDecoder

internal class LoginSupportUseCasesTest {
    @Test
    fun `the support dialog follows its feature flag`() =
        runTest {
            assertTrue(IsLoginSupportEnabledUseCase(FakeFlags("other", "login-support-dialog"))())
            assertFalse(IsLoginSupportEnabledUseCase(FakeFlags("other"))())
        }

    @Test
    fun `the support ticket describes the failure, app and device with a masked account`() {
        val url =
            BuildLoginSupportTicketUrlUseCase(FakeAppInfo(), FakeDevice)(
                LoginResult.ServiceUnavailable(503, "Service down"),
                username = "p1234567",
            )

        val description = URLDecoder.decode(url.substringAfter("tf_description="), "UTF-8")
        listOf(
            "Error code: 503",
            "Error message: Service down",
            "App version: 4.0.0 (400)",
            "Android OS version: 15",
            "Device: Google Pixel 9",
            "Account: p12****67",
        ).forEach { line -> assertTrue(line in description, "missing \"$line\" in:\n$description") }
        assertFalse("p1234567" in description)
    }
}