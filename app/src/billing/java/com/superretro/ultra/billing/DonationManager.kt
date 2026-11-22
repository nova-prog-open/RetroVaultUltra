package com.superretro.ultra.billing

import android.app.Activity
import android.content.Context
import com.android.billingclient.api.BillingClient
import com.android.billingclient.api.BillingClientStateListener
import com.android.billingclient.api.BillingFlowParams
import com.android.billingclient.api.BillingResult
import com.android.billingclient.api.ConsumeParams
import com.android.billingclient.api.PendingPurchasesParams
import com.android.billingclient.api.ProductDetails
import com.android.billingclient.api.Purchase
import com.android.billingclient.api.PurchasesUpdatedListener
import com.android.billingclient.api.QueryProductDetailsParams
import com.android.billingclient.api.QueryPurchasesParams
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Variante con Google Play Billing (usada en los flavors store y sideload).
 * Todas las funciones de la app son gratuitas; las donaciones son consumibles
 * 100% voluntarias que no desbloquean contenido.
 */
class DonationManager(context: Context) : PurchasesUpdatedListener {

    private val prefs = context.applicationContext
        .getSharedPreferences("superretro_donations", Context.MODE_PRIVATE)

    private val _status = MutableStateFlow(
        DonationStatus(
            tiers = DEFAULT_TIERS,
            donationCount = prefs.getInt(KEY_COUNT, 0)
        )
    )
    val status: StateFlow<DonationStatus> = _status.asStateFlow()

    private val productDetails = mutableMapOf<String, ProductDetails>()

    private val billingClient: BillingClient = BillingClient.newBuilder(context.applicationContext)
        .setListener(this)
        .enablePendingPurchases(
            PendingPurchasesParams.newBuilder()
                .enableOneTimeProducts()
                .build()
        )
        .enableAutoServiceReconnection()
        .build()

    fun startConnection() {
        if (billingClient.isReady) {
            queryProducts()
            return
        }
        runCatching {
            billingClient.startConnection(object : BillingClientStateListener {
                override fun onBillingSetupFinished(result: BillingResult) {
                    if (result.responseCode == BillingClient.BillingResponseCode.OK) {
                        _status.value = _status.value.copy(isBillingReady = true)
                        queryProducts()
                    } else {
                        _status.value = _status.value.copy(isBillingReady = false)
                    }
                }

                override fun onBillingServiceDisconnected() {
                    _status.value = _status.value.copy(isBillingReady = false)
                }
            })
        }
    }

    fun launchDonation(activity: Activity, sku: String) {
        val details = productDetails[sku]
        if (!billingClient.isReady || details == null) {
            _status.value = _status.value.copy(
                lastMessage = if (_status.value.hasExternalLink) {
                    "Donaciones de Google Play aún no disponibles. Puedes usar el enlace externo. ¡Gracias!"
                } else {
                    "Las donaciones de Google Play se activarán al publicar la app. ¡Gracias por tu intención!"
                }
            )
            return
        }
        val productParams = BillingFlowParams.ProductDetailsParams.newBuilder()
            .setProductDetails(details)
            .build()
        val flowParams = BillingFlowParams.newBuilder()
            .setProductDetailsParamsList(listOf(productParams))
            .build()
        billingClient.launchBillingFlow(activity, flowParams)
    }

    fun clearMessage() {
        _status.value = _status.value.copy(lastMessage = null)
    }

    override fun onPurchasesUpdated(result: BillingResult, purchases: MutableList<Purchase>?) {
        when (result.responseCode) {
            BillingClient.BillingResponseCode.OK -> purchases?.forEach { handlePurchase(it) }
            BillingClient.BillingResponseCode.USER_CANCELED -> Unit
            else -> _status.value = _status.value.copy(
                lastMessage = "No se pudo completar la donación: ${result.debugMessage}"
            )
        }
    }

    private fun queryProducts() {
        val productList = DEFAULT_TIERS.map {
            QueryProductDetailsParams.Product.newBuilder()
                .setProductId(it.sku)
                .setProductType(BillingClient.ProductType.INAPP)
                .build()
        }
        val params = QueryProductDetailsParams.newBuilder()
            .setProductList(productList)
            .build()

        billingClient.queryProductDetailsAsync(params) { billingResult, queryResult ->
            if (billingResult.responseCode == BillingClient.BillingResponseCode.OK) {
                queryResult.productDetailsList.forEach { productDetails[it.productId] = it }
                _status.value = _status.value.copy(
                    tiers = _status.value.tiers.map { tier ->
                        val price = productDetails[tier.sku]?.oneTimePurchaseOfferDetails?.formattedPrice
                        tier.copy(formattedPrice = price)
                    }
                )
            }
        }
        val purchasesParams = QueryPurchasesParams.newBuilder()
            .setProductType(BillingClient.ProductType.INAPP)
            .build()
        billingClient.queryPurchasesAsync(purchasesParams) { res, purchases ->
            if (res.responseCode == BillingClient.BillingResponseCode.OK) {
                purchases.forEach { handlePurchase(it) }
            }
        }
    }

    private fun handlePurchase(purchase: Purchase) {
        if (purchase.products.none { sku -> DEFAULT_TIERS.any { it.sku == sku } }) return
        if (purchase.purchaseState != Purchase.PurchaseState.PURCHASED) {
            if (purchase.purchaseState == Purchase.PurchaseState.PENDING) {
                _status.value = _status.value.copy(lastMessage = "Donación pendiente de confirmación. ¡Gracias!")
            }
            return
        }
        val consumeParams = ConsumeParams.newBuilder()
            .setPurchaseToken(purchase.purchaseToken)
            .build()
        billingClient.consumeAsync(consumeParams) { result, _ ->
            if (result.responseCode == BillingClient.BillingResponseCode.OK) {
                val newCount = prefs.getInt(KEY_COUNT, 0) + 1
                prefs.edit().putInt(KEY_COUNT, newCount).apply()
                _status.value = _status.value.copy(
                    donationCount = newCount,
                    lastMessage = "¡Muchas gracias por apoyar RetroVault Ultra! ♥"
                )
            }
        }
    }

    fun endConnection() {
        runCatching { billingClient.endConnection() }
    }

    companion object {
        private const val KEY_COUNT = "donation_count"

        val DEFAULT_TIERS = listOf(
            DonationTier("retrovault_donation_coffee", "☕", "Un café", "$1.99 USD"),
            DonationTier("retrovault_donation_cartridge", "🎮", "Un cartucho", "$4.99 USD"),
            DonationTier("retrovault_donation_console", "🕹️", "Una consola", "$9.99 USD"),
            DonationTier("retrovault_donation_arcade", "👾", "Una arcade", "$24.99 USD")
        )
    }
}
