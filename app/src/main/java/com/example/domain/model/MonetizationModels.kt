package com.example.domain.model

import java.net.URLDecoder
import java.nio.charset.StandardCharsets

enum class PaymentProvider(val wireValue: String, val displayLabel: String) {
  PAYZONE("payzone", "Payzone Morocco"),
  CMI("cmi", "CMI (3D Secure)"),
  SANDBOX("sandbox", "Sandbox Test");

  companion object {
    fun fromWire(value: String?): PaymentProvider = when (value?.lowercase()) {
      "cmi" -> CMI
      "sandbox" -> SANDBOX
      else -> PAYZONE
    }
  }
}

enum class PaymentSessionKind(val wireValue: String) {
  COINS("coins"),
  SUBSCRIPTION("subscription");

  companion object {
    fun fromWire(value: String?): PaymentSessionKind =
      if (value.equals("subscription", ignoreCase = true)) SUBSCRIPTION else COINS
  }
}

enum class PaymentSessionStatus(val wireValue: String) {
  PENDING("pending"),
  PAID("paid"),
  FAILED("failed"),
  CANCELLED("cancelled"),
  REFUNDED("refunded");

  companion object {
    fun fromWire(value: String?): PaymentSessionStatus = when (value?.lowercase()) {
      "paid" -> PAID
      "failed" -> FAILED
      "cancelled" -> CANCELLED
      "refunded" -> REFUNDED
      else -> PENDING
    }
  }
}

data class CoinPackage(
  val id: String,
  val title: LocalizedText,
  val coins: Long,
  val bonusCoins: Long,
  val priceMad: Double,
  val badge: String = "",
  val active: Boolean = true,
  val sortOrder: Int = 0,
) {
  val totalCoins: Long get() = coins + bonusCoins
}

data class SubscriptionPlanConfig(
  val monthlyPriceMad: Double = 39.0,
  val monthlyDurationDays: Int = 30,
  val monthlyActive: Boolean = true,
  val annualPriceMad: Double = 349.0,
  val annualDurationDays: Int = 365,
  val annualActive: Boolean = true,
)

data class AdsConfig(
  val adsEnabled: Boolean = true,
  val preRollEnabled: Boolean = true,
  val interstitialEnabled: Boolean = true,
  val rewardedEnabled: Boolean = true,
  val preRollFrequency: Int = 1,
  val interstitialFrequency: Int = 3,
  val rewardedCoinsAmount: Long = 15L,
  val rewardedDailyLimit: Int = 5,
  val rewardedCooldownSeconds: Int = 60,
  // Official Google Mobile Ads sample test unit IDs by default; configurable from Admin Dashboard
  val adMobRewardedUnitId: String = "ca-app-pub-3940256099942544/5224354917",
  val adMobInterstitialUnitId: String = "ca-app-pub-3940256099942544/1033173712",
)

data class MonetizationConfig(
  val currency: String = "MAD",
  val activePaymentProvider: PaymentProvider = PaymentProvider.PAYZONE,
  val sandboxModeEnabled: Boolean = true,
  val plans: SubscriptionPlanConfig = SubscriptionPlanConfig(),
  val ads: AdsConfig = AdsConfig(),
)

data class PaymentSession(
  val id: String,
  val userId: String,
  val kind: PaymentSessionKind,
  val itemId: String,
  val title: String,
  val provider: PaymentProvider,
  val isSandbox: Boolean,
  val amountMad: Double,
  val currency: String = "MAD",
  val coinsToCredit: Long = 0L,
  val status: PaymentSessionStatus = PaymentSessionStatus.PENDING,
  val providerReference: String = "",
  val checkoutUrl: String = "",
  val createdAtEpochMs: Long = 0L,
)

data class PaymentCheckoutLaunchResult(
  val sessionId: String,
  val provider: PaymentProvider,
  val status: PaymentSessionStatus,
  val amountMad: Double,
  val currency: String,
  val checkoutUrl: String,
  val returnDeepLink: String,
  val isSandbox: Boolean,
)

data class PaymentVerificationResult(
  val sessionId: String,
  val alreadyProcessed: Boolean,
  val status: PaymentSessionStatus,
  val rewardCoins: Long,
  val subscriptionTier: SubscriptionTier,
  val subscriptionStatus: SubscriptionStatus,
  val subscriptionExpiresAtMs: Long,
)

data class UserSubscriptionRecord(
  val id: String,
  val planId: String,
  val tier: SubscriptionTier,
  val status: SubscriptionStatus,
  val provider: String,
  val amountMad: Double,
  val startedAtMs: Long,
  val expiresAtMs: Long,
  val autoRenew: Boolean,
)

data class AdRewardClaimResult(
  val rewardCoins: Long,
  val newBalance: Long,
  val remainingToday: Int,
)

data class PromoClaimResult(
  val code: String,
  val bonusCoins: Long,
  val rewardCoins: Long,
)

data class AdminSubscriberSummary(
  val userId: String,
  val displayName: String,
  val email: String?,
  val tier: SubscriptionTier,
  val status: SubscriptionStatus,
  val expiresAtMs: Long,
  val autoRenew: Boolean,
  val provider: String,
)

data class AdminMonetizationAnalytics(
  val grossMad: Double = 0.0,
  val refundedMad: Double = 0.0,
  val netMad: Double = 0.0,
  val subscriptionMad: Double = 0.0,
  val coinsMad: Double = 0.0,
  val paidTransactions: Int = 0,
  val failedTransactions: Int = 0,
  val pendingTransactions: Int = 0,
  val refundedTransactions: Int = 0,
  val activeMonthlySubscribers: Int = 0,
  val activeAnnualSubscribers: Int = 0,
)

data class AdminMonetizationOverview(
  val config: MonetizationConfig = MonetizationConfig(),
  val coinPackages: List<CoinPackage> = emptyList(),
  val sessions: List<PaymentSession> = emptyList(),
  val subscribers: List<AdminSubscriberSummary> = emptyList(),
  val analytics: AdminMonetizationAnalytics = AdminMonetizationAnalytics(),
)

data class PaymentReturnDeepLink(
  val sessionId: String,
  val status: PaymentSessionStatus,
  val provider: PaymentProvider,
)

object MonetizationMapper {
  val defaultCoinPackages: List<CoinPackage> = listOf(
    CoinPackage(
      id = "nx_pack_100",
      title = LocalizedText("باقة البداية", "حزمة البداية", "Pack Découverte"),
      coins = 100L,
      bonusCoins = 10L,
      priceMad = 19.0,
      badge = "",
      sortOrder = 1,
    ),
    CoinPackage(
      id = "nx_pack_300",
      title = LocalizedText("باقة دراما", "حزمة دراما", "Pack Cinéma"),
      coins = 300L,
      bonusCoins = 45L,
      priceMad = 49.0,
      badge = "POPULAR",
      sortOrder = 2,
    ),
    CoinPackage(
      id = "nx_pack_800",
      title = LocalizedText("باقة النخبة", "حزمة النخبة", "Pack Royal"),
      coins = 800L,
      bonusCoins = 160L,
      priceMad = 99.0,
      badge = "BEST VALUE",
      sortOrder = 3,
    ),
  )

  fun parsePaymentReturnUri(rawUri: String): PaymentReturnDeepLink? {
    val trimmed = rawUri.trim()
    if (!trimmed.startsWith("dramamaghreb://payment-return", ignoreCase = true)) {
      return null
    }
    val queryIndex = trimmed.indexOf('?')
    if (queryIndex < 0 || queryIndex >= trimmed.lastIndex) return null
    val query = trimmed.substring(queryIndex + 1)
    val params = query.split("&").mapNotNull { part ->
      val idx = part.indexOf('=')
      if (idx <= 0) null
      else {
        val k = URLDecoder.decode(part.substring(0, idx), StandardCharsets.UTF_8.name())
        val v = URLDecoder.decode(part.substring(idx + 1), StandardCharsets.UTF_8.name())
        k to v
      }
    }.toMap()
    val sessionId = params["sessionId"].orEmpty().trim()
    if (sessionId.isBlank()) return null
    return PaymentReturnDeepLink(
      sessionId = sessionId,
      status = PaymentSessionStatus.fromWire(params["status"]),
      provider = PaymentProvider.fromWire(params["provider"]),
    )
  }
}

/**
 * Pure frequency gate enforcing Ad-Free Premium and configurable Pre-Roll / Interstitial frequency caps.
 */
class AdFrequencyController {
  private var episodePlaysCount: Int = 0
  private var episodeSwitchesCount: Int = 0

  fun shouldShowPreRoll(isPremiumActive: Boolean, adsConfig: AdsConfig): Boolean {
    if (isPremiumActive || !adsConfig.adsEnabled || !adsConfig.preRollEnabled) {
      return false
    }
    episodePlaysCount++
    val freq = adsConfig.preRollFrequency.coerceAtLeast(1)
    return ((episodePlaysCount - 1) % freq) == 0
  }

  fun shouldShowInterstitial(isPremiumActive: Boolean, adsConfig: AdsConfig): Boolean {
    if (isPremiumActive || !adsConfig.adsEnabled || !adsConfig.interstitialEnabled) {
      return false
    }
    episodeSwitchesCount++
    val freq = adsConfig.interstitialFrequency.coerceAtLeast(1)
    return (episodeSwitchesCount % freq) == 0
  }

  fun resetCounters() {
    episodePlaysCount = 0
    episodeSwitchesCount = 0
  }
}
