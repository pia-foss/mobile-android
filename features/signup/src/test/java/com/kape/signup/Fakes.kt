package com.kape.signup

import android.app.Activity
import com.kape.signup.domain.SharingConsentRepository
import com.kape.signup.domain.StoreOffer
import com.kape.signup.domain.SubscriptionStore
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf

internal class FakeConsent : SharingConsentRepository {
    var allowSharing: Boolean? = null
    var decided = false

    override suspend fun setAllowSharing(allow: Boolean) {
        allowSharing = allow
        decided = true
    }

    override suspend fun hasMadeDecision() = decided
}

internal class FakeStore(
    private val isSubscribed: Boolean = false,
    var resumablePurchase: Boolean = false,
) : SubscriptionStore {
    override val offer = MutableStateFlow<StoreOffer>(StoreOffer.None)
    override val purchaseCompleted = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
    val calls = mutableListOf<String>()

    override fun hasActiveSubscription() = flowOf(isSubscribed)

    override suspend fun hasResumablePurchase() = resumablePurchase

    override fun register(activity: Activity) {
        calls += "register"
    }

    override fun loadPlans(activity: Activity) {
        calls += "loadPlans"
    }

    override fun purchase(
        planId: String,
        activity: Activity,
    ) {
        calls += "purchase($planId)"
    }

    override fun reset() {
        calls += "reset"
    }
}