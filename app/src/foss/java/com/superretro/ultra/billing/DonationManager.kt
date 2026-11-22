package com.superretro.ultra.billing

import android.app.Activity
import android.content.Context
import com.superretro.ultra.BuildConfig
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Variante 100% libre de dependencias propietarias de Google Play Billing
 * para F-Droid, IzzyOnDroid y GitHub Releases.
 */
class DonationManager(context: Context) {

    @Suppress("UNUSED_PARAMETER")
    private val appContext = context.applicationContext

    private val _status = MutableStateFlow(
        DonationStatus(
            tiers = DEFAULT_TIERS,
            isBillingReady = false,
            donationCount = 0,
            externalDonationUrl = BuildConfig.DONATION_URL.ifBlank { DEFAULT_FOSS_DONATE_URL }
        )
    )
    val status: StateFlow<DonationStatus> = _status.asStateFlow()

    fun startConnection() = Unit

    @Suppress("UNUSED_PARAMETER")
    fun launchDonation(activity: Activity, sku: String) = Unit

    fun clearMessage() {
        _status.value = _status.value.copy(lastMessage = null)
    }

    fun endConnection() = Unit

    companion object {
        const val DEFAULT_FOSS_DONATE_URL =
            "https://github.com/nova-prog-open/RetroVaultUltra#apoyar-el-proyecto"

        val DEFAULT_TIERS: List<DonationTier> = emptyList()
    }
}
