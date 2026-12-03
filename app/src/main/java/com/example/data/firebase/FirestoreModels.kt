package com.example.data.firebase

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

@Keep
@IgnoreExtraProperties
data class FirestoreUserProfile(
  @DocumentId val id: String = "",
  val userId: String = "",
  val displayName: String = "",
  val email: String? = null,
  val photoUrl: String? = null,
  val preferredLanguage: String = "ary",
  val autoPlayNext: Boolean = true,
  val defaultDarijaSubtitles: Boolean = true,
  val rewardCoins: Long = 0L,
  val accountStatus: String = "active",
  val subscriptionTier: String = "free",
  val subscriptionStatus: String = "none",
  val subscriptionExpiresAtMs: Long = 0L,
  val subscriptionAutoRenew: Boolean = false,
  val subscriptionProvider: String? = null,
  val subscriptionPlanId: String? = null,
  @ServerTimestamp val createdAt: Timestamp? = null,
  @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class FirestoreFavorite(
  @DocumentId val id: String = "",
  val userId: String = "",
  val dramaId: String = "",
  @ServerTimestamp val createdAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class FirestoreWatchProgress(
  @DocumentId val id: String = "",
  val userId: String = "",
  val dramaId: String = "",
  val episodeNumber: Long = 1L,
  val progressFraction: Double = 0.0,
  val positionMs: Long = 0L,
  val durationMs: Long = 0L,
  val remainingLabel: String = "1:30",
  @ServerTimestamp val createdAt: Timestamp? = null,
  @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class FirestoreEpisodeProgress(
  @DocumentId val id: String = "",
  val userId: String = "",
  val dramaId: String = "",
  val episodeNumber: Long = 1L,
  val progressFraction: Double = 0.0,
  val positionMs: Long = 0L,
  val durationMs: Long = 0L,
  val completed: Boolean = false,
  @ServerTimestamp val createdAt: Timestamp? = null,
  @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class FirestoreUnlockedEpisode(
  @DocumentId val id: String = "",
  val userId: String = "",
  val dramaId: String = "",
  val episodeNumber: Long = 1L,
  val unlockMethod: String = "reward_coins",
  val coinsSpent: Long = 0L,
  @ServerTimestamp val unlockedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class FirestoreRewardTransaction(
  @DocumentId val id: String = "",
  val userId: String = "",
  val amount: Long = 0L,
  val type: String = "",
  val reason: String = "",
  @ServerTimestamp val createdAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class FirestoreEpisodeSubtitle(
  val languageCode: String = "ary",
  val label: String = "",
  val url: String = "",
  val mimeType: String = "text/vtt",
)

@Keep
@IgnoreExtraProperties
data class FirestoreEpisodeAudioTrack(
  val id: String = "",
  val languageCode: String = "ary",
  val label: String = "",
  val codec: String = "aac",
  val url: String? = null,
  val storagePath: String? = null,
  val defaultTrack: Boolean = false,
)

@Keep
@IgnoreExtraProperties
data class FirestoreCatalogEpisode(
  val id: String = "",
  val dramaId: String = "",
  val seasonNumber: Long = 1L,
  val number: Long = 1L,
  val titleDarija: String = "",
  val titleArabic: String = "",
  val titleFrench: String = "",
  val descriptionDarija: String = "",
  val descriptionArabic: String = "",
  val descriptionFrench: String = "",
  val durationLabel: String = "2:00",
  val isFree: Boolean = false,
  val isNew: Boolean = false,
  val isPublished: Boolean = true,
  val isPremiumOnly: Boolean = false,
  val thumbnailUrl: String? = null,
  val streamUrl: String? = null,
  val storagePath: String? = null,
  val mimeType: String? = null,
  val videoStatus: String = "none",
  val videoVerificationDetail: String? = null,
  val unlockCostCoins: Long = 25L,
  val subtitles: List<FirestoreEpisodeSubtitle> = emptyList(),
  val audioTracks: List<FirestoreEpisodeAudioTrack> = emptyList(),
)

@Keep
@IgnoreExtraProperties
data class FirestoreCatalogDrama(
  @DocumentId val id: String = "",
  val titleDarija: String = "",
  val titleArabic: String = "",
  val titleFrench: String = "",
  val synopsisDarija: String = "",
  val synopsisArabic: String = "",
  val synopsisFrench: String = "",
  val countryOfOrigin: String = "Morocco",
  val category: String = "ROMANCE",
  val originFormat: String = "MOROCCAN_EXCLUSIVE",
  val publishStatus: String = "published",
  val audioLanguageDarija: String = "الدارجة المغربية",
  val audioLanguageArabic: String = "الدارجة المغربية",
  val audioLanguageFrench: String = "Darija Marocaine",
  val releaseYear: Long = 2026L,
  val rating: Double = 4.8,
  val viewsLabel: String = "1.0M",
  val featured: Boolean = false,
  val trending: Boolean = false,
  val trendingRank: Long? = null,
  val popular: Boolean = false,
  val posterKey: String = "img_poster_riad_secrets",
  val posterUrl: String? = null,
  val bannerKey: String = "img_hero_casablanca_nights",
  val bannerUrl: String? = null,
  val accentTintHex: Long = 0xFF8F1532,
  val episodeCount: Long = 12L,
  val freeEpisodeCount: Long = 3L,
  val episodes: List<FirestoreCatalogEpisode> = emptyList(),
)

@Keep
@IgnoreExtraProperties
data class FirestoreRewardConfig(
  @DocumentId val id: String = "default",
  val dailyCheckInRewardCoins: Long = 15L,
  val defaultUnlockCostCoins: Long = 25L,
)

@Keep
@IgnoreExtraProperties
data class FirestorePromoCampaign(
  @DocumentId val id: String = "",
  val titleDarija: String = "",
  val titleArabic: String = "",
  val titleFrench: String = "",
  val code: String = "",
  val bonusCoins: Long = 25L,
  val active: Boolean = true,
)

@Keep
@IgnoreExtraProperties
data class FirestoreMonetizationConfig(
  @DocumentId val id: String = "default",
  val currency: String = "MAD",
  val activePaymentProvider: String = "payzone",
  val sandboxModeEnabled: Boolean = true,
  val monthlyPriceMad: Double = 39.0,
  val monthlyDurationDays: Long = 30L,
  val monthlyActive: Boolean = true,
  val annualPriceMad: Double = 349.0,
  val annualDurationDays: Long = 365L,
  val annualActive: Boolean = true,
  val adsEnabled: Boolean = true,
  val preRollEnabled: Boolean = true,
  val interstitialEnabled: Boolean = true,
  val rewardedEnabled: Boolean = true,
  val preRollFrequency: Long = 1L,
  val interstitialFrequency: Long = 3L,
  val rewardedCoinsAmount: Long = 15L,
  val rewardedDailyLimit: Long = 5L,
  val rewardedCooldownSeconds: Long = 60L,
  val adMobRewardedUnitId: String = "ca-app-pub-3940256099942544/5224354917",
  val adMobInterstitialUnitId: String = "ca-app-pub-3940256099942544/1033173712",
)

@Keep
@IgnoreExtraProperties
data class FirestoreCoinPackage(
  @DocumentId val id: String = "",
  val titleDarija: String = "",
  val titleArabic: String = "",
  val titleFrench: String = "",
  val coins: Long = 100L,
  val bonusCoins: Long = 0L,
  val priceMad: Double = 19.0,
  val badge: String = "",
  val active: Boolean = true,
  val sortOrder: Long = 10L,
)

@Keep
@IgnoreExtraProperties
data class FirestoreUserSubscription(
  @DocumentId val id: String = "",
  val userId: String = "",
  val planId: String = "",
  val tier: String = "monthly",
  val status: String = "active",
  val provider: String = "payzone",
  val amountMad: Double = 0.0,
  val startedAtMs: Long = 0L,
  val expiresAtMs: Long = 0L,
  val autoRenew: Boolean = false,
)

@Keep
@IgnoreExtraProperties
data class FirestorePaymentSession(
  @DocumentId val id: String = "",
  val userId: String = "",
  val kind: String = "coins",
  val itemId: String = "",
  val title: String = "",
  val provider: String = "payzone",
  val isSandbox: Boolean = false,
  val amountMad: Double = 0.0,
  val currency: String = "MAD",
  val coinsToCredit: Long = 0L,
  val status: String = "pending",
  val providerReference: String = "",
  val checkoutUrl: String = "",
  @ServerTimestamp val createdAt: Timestamp? = null,
)
