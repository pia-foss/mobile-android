package com.kape.vpnconnect.utils

import android.content.Context
import android.telephony.TelephonyManager
import com.privateinternetaccess.account.AndroidAccountAPI
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import org.koin.core.annotation.Singleton
import kotlin.coroutines.resume
import kotlin.time.Duration.Companion.seconds

val COUNTRY_LIST =
    listOf(
        "CN",
        "IR",
        "RU",
        "AE",
        "AZ",
        "EG",
        "JO",
        "KZ",
        "MG",
        "MM",
        "NP",
        "OM",
        "PK",
        "QA",
        "SA",
        "TM",
        "TR",
        "UZ",
        "YE",
    )

@Singleton
class CountryDetector(
    private val context: Context,
    private val accountAPI: AndroidAccountAPI,
) {
    // Right after an app update (or with the kill switch up) the lookup has no route out and could
    // hang the Automatic connect, so give up and fall back to the default protocol order.
    suspend fun detectCountry(): String? = getNetworkCountryFromTelephony() ?: withTimeoutOrNull(LOOKUP_TIMEOUT) { getCountry() }

    private suspend fun getCountry(): String? =
        suspendCancellableCoroutine { cont ->
            accountAPI.locationInfo { locationInfo, error ->
                if (locationInfo != null) {
                    cont.resume(locationInfo.country.uppercase())
                } else {
                    cont.resume(null)
                }
            }
        }

    private fun getNetworkCountryFromTelephony(): String? {
        val tm = context.getSystemService(Context.TELEPHONY_SERVICE) as? TelephonyManager
        val iso = tm?.networkCountryIso
        return if (!iso.isNullOrEmpty()) iso.uppercase() else null
    }
}

private val LOOKUP_TIMEOUT = 10.seconds