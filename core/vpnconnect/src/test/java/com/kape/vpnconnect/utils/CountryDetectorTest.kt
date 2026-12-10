package com.kape.vpnconnect.utils

import android.content.Context
import android.telephony.TelephonyManager
import com.privateinternetaccess.account.AccountRequestError
import com.privateinternetaccess.account.AndroidAccountAPI
import com.privateinternetaccess.account.model.response.LocationInfo
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test

class CountryDetectorTest {
    private val telephonyManager: TelephonyManager = mockk()
    private val context: Context = mockk { every { getSystemService(Context.TELEPHONY_SERVICE) } returns telephonyManager }
    private val accountAPI: AndroidAccountAPI = mockk()
    private val detector = CountryDetector(context, accountAPI)

    @Test
    fun `uses the network country when the phone has one`() =
        runTest {
            every { telephonyManager.networkCountryIso } returns "ir"

            assertEquals("IR", detector.detectCountry())
            verify(exactly = 0) { accountAPI.locationInfo(any()) }
        }

    @Test
    fun `no network country - asks the account api`() =
        runTest {
            every { telephonyManager.networkCountryIso } returns ""
            answerLocation(LocationInfo("cn"))

            assertEquals("CN", detector.detectCountry())
        }

    @Test
    fun `no telephony service - asks the account api`() =
        runTest {
            every { context.getSystemService(Context.TELEPHONY_SERVICE) } returns null
            answerLocation(LocationInfo("ru"))

            assertEquals("RU", detector.detectCountry())
        }

    @Test
    fun `account api fails - unknown country`() =
        runTest {
            every { telephonyManager.networkCountryIso } returns null
            answerLocation(null)

            assertNull(detector.detectCountry())
        }

    @Test
    fun `account api never answers - unknown country`() =
        runTest {
            every { telephonyManager.networkCountryIso } returns ""
            every { accountAPI.locationInfo(any()) } returns Unit

            assertNull(detector.detectCountry())
        }

    private fun answerLocation(locationInfo: LocationInfo?) {
        every { accountAPI.locationInfo(any()) } answers {
            firstArg<(LocationInfo?, List<AccountRequestError>) -> Unit>()(locationInfo, emptyList())
        }
    }
}