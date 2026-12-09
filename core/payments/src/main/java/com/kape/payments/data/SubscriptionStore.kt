package com.kape.payments.data

import com.kape.data.model.DipPurchaseData
import com.kape.data.model.PurchaseData
import com.kape.data.model.Subscription
import com.kape.payments.domain.SubscriptionPlan

internal interface SubscriptionStore {
    suspend fun subscriptions(): List<Subscription>

    suspend fun storeSubscriptions(subscriptions: List<Subscription>)

    suspend fun storePlans(plans: List<SubscriptionPlan>)

    suspend fun purchase(): PurchaseData?

    suspend fun storePurchase(purchase: PurchaseData)

    suspend fun removePurchase()

    suspend fun dipPurchase(): DipPurchaseData?

    suspend fun storeDipPurchase(purchase: DipPurchaseData)

    suspend fun removeDipPurchase()

    suspend fun clear()
}