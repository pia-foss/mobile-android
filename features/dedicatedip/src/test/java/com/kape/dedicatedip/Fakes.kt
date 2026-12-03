package com.kape.dedicatedip

import android.app.Activity
import com.kape.data.model.DipPurchaseData
import com.kape.dedicatedip.domain.DedicatedIpRepository
import com.kape.dedicatedip.domain.DipActivationResult
import com.kape.dedicatedip.domain.DipCountry
import com.kape.dedicatedip.domain.DipMonthlyPlan
import com.kape.dedicatedip.domain.DipPurchaseStore
import com.kape.dedicatedip.domain.DipSignupStateRepository
import com.kape.dedicatedip.domain.DipYearlyPlan
import com.kape.dedicatedip.domain.ServerSelectionRepository
import com.kape.dip.data.DedicatedIpSelectedCountry
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf

internal class FakeRepository(
    private val events: MutableList<String>,
) : DedicatedIpRepository {
    var activation: DipActivationResult = DipActivationResult.Active
    var has = true

    override suspend fun activate(token: String) = activation

    override suspend fun remove(dipToken: String): Boolean {
        events += "remove $dipToken"
        return has
    }
}

internal class FakeSelection(
    private val events: MutableList<String>,
) : ServerSelectionRepository {
    var selected: String? = null

    override suspend fun selectedServerKey() = selected

    override suspend fun clearSelectedServer() {
        events += "clear selection"
    }

    override suspend fun removeFromQuickConnect(serverKey: String) {
        events += "unquick $serverKey"
    }
}

internal class FakeSignupState : DipSignupStateRepository {
    var country: DedicatedIpSelectedCountry? = null
    override val selectedCountry = MutableStateFlow<DedicatedIpSelectedCountry?>(null)

    override suspend fun selectedCountryNow() = country

    override suspend fun selectCountry(country: DedicatedIpSelectedCountry) {
        this.country = country
        selectedCountry.value = country
    }

    override val selectedProductId = MutableStateFlow("")

    override suspend fun selectProduct(productId: String) {
        selectedProductId.value = productId
    }

    override val purchasedToken = MutableStateFlow("")

    override suspend fun setPurchasedToken(token: String) {
        purchasedToken.value = token
    }

    override suspend fun clearPurchasedToken() {
        purchasedToken.value = ""
    }

    override fun isSignupEnabled(isGooglePlayBuild: Boolean) = flowOf(isGooglePlayBuild)
}

internal class FakeStore(
    var token: Result<String> = Result.failure(IllegalStateException()),
) : DipPurchaseStore {
    var fetchedFor: String? = null
    var countries: List<DipCountry>? = null
    var monthly: DipMonthlyPlan? = null
    var yearly: DipYearlyPlan? = null
    var unregistered: List<String>? = null
    var registerSucceeds = true
    var registrations = 0

    override suspend fun supportedCountries(): List<DipCountry>? = countries

    override suspend fun monthlyPlan(): DipMonthlyPlan? = monthly

    override suspend fun yearlyPlan(): DipYearlyPlan? = yearly

    override suspend fun purchase(
        activity: Activity,
        productId: String,
    ): Result<DipPurchaseData> = Result.failure(IllegalStateException())

    override suspend fun unregisteredPurchases(productIds: List<String>): List<String>? = unregistered

    override suspend fun registerPurchase(purchase: DipPurchaseData?): Result<Unit> {
        registrations++
        return if (registerSucceeds) Result.success(Unit) else Result.failure(IllegalStateException())
    }

    override suspend fun fetchToken(
        countryCode: String,
        regionName: String,
    ): Result<String> {
        fetchedFor = "$countryCode/$regionName"
        return token
    }

    override fun hasActiveVpnSubscription() = flowOf(false)

    override suspend fun renew(dipToken: String) = false
}