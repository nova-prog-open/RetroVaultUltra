package com.superretro.ultra.billing

import com.superretro.ultra.BuildConfig

data class DonationTier(
    val sku: String,
    val emoji: String,
    val label: String,
    val fallbackPrice: String,
    val formattedPrice: String? = null
) {
    val displayPrice: String get() = formattedPrice ?: fallbackPrice
}

data class DonationStatus(
    val tiers: List<DonationTier> = emptyList(),
    val isBillingReady: Boolean = false,
    val donationCount: Int = 0,
    val externalDonationUrl: String = BuildConfig.DONATION_URL,
    val lastMessage: String? = null
) {
    val isSupporter: Boolean get() = donationCount > 0
    val hasExternalLink: Boolean get() = externalDonationUrl.isNotBlank()
}
