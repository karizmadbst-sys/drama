package com.example.domain.model

import androidx.annotation.DrawableRes
import com.example.core.i18n.AppLanguage

enum class DramaCategory {
  ROMANCE,
  ACTION,
  COMEDY,
  THRILLER,
  HORROR,
}

enum class DramaOriginFormat {
  MOROCCAN_EXCLUSIVE,
  INTERNATIONAL_DUBBED_DARIJA,
  INTERNATIONAL_SUBTITLED_DARIJA,
}

enum class DramaPublishStatus(val wireValue: String) {
  DRAFT("draft"),
  PUBLISHED("published"),
  ARCHIVED("archived");

  companion object {
    fun fromWire(value: String?): DramaPublishStatus = when (value?.lowercase()) {
      "draft" -> DRAFT
      "archived" -> ARCHIVED
      else -> PUBLISHED
    }
  }
}

enum class VideoProcessingStatus(val wireValue: String) {
  NONE("none"),
  UPLOADING("uploading"),
  PENDING_VERIFICATION("pending_verification"),
  VERIFIED_READY("verified_ready"),
  VERIFICATION_FAILED("verification_failed");

  companion object {
    fun fromWire(value: String?): VideoProcessingStatus = when (value?.lowercase()) {
      "uploading" -> UPLOADING
      "pending_verification" -> PENDING_VERIFICATION
      "verified_ready" -> VERIFIED_READY
      "verification_failed" -> VERIFICATION_FAILED
      else -> NONE
    }
  }
}

data class LocalizedText(
  val darija: String,
  val arabic: String,
  val french: String,
) {
  fun resolve(language: AppLanguage): String = when (language) {
    AppLanguage.DARIJA -> darija
    AppLanguage.ARABIC -> arabic
    AppLanguage.FRENCH -> french
  }
}

data class SubtitleTrackSource(
  val languageCode: String,
  val label: String,
  val url: String,
  val mimeType: String = "text/vtt",
)

data class AudioTrackSource(
  val id: String,
  val languageCode: String,
  val label: String,
  val codec: String = "aac",
  val url: String? = null,
  val storagePath: String? = null,
  val isDefault: Boolean = false,
)

enum class StreamSourceOrigin {
  AUTHORIZED_BACKEND,
  FIREBASE_STORAGE,
  REMOTE_CATALOG,
}

enum class SubscriptionTier(val wireValue: String) {
  FREE("free"),
  MONTHLY("monthly"),
  ANNUAL("annual");

  companion object {
    fun fromWire(value: String?): SubscriptionTier = when (value?.lowercase()) {
      "monthly" -> MONTHLY
      "annual" -> ANNUAL
      else -> FREE
    }
  }
}

enum class SubscriptionStatus(val wireValue: String) {
  NONE("none"),
  ACTIVE("active"),
  CANCELLED("cancelled"),
  EXPIRED("expired"),
  REFUNDED("refunded");

  companion object {
    fun fromWire(value: String?): SubscriptionStatus = when (value?.lowercase()) {
      "active" -> ACTIVE
      "cancelled" -> CANCELLED
      "expired" -> EXPIRED
      "refunded" -> REFUNDED
      else -> NONE
    }
  }
}

data class AuthorizedStreamSource(
  val streamUrl: String,
  val mimeType: String,
  val isHls: Boolean,
  val subtitles: List<SubtitleTrackSource> = emptyList(),
  val catalogAudioTracks: List<AudioTrackSource> = emptyList(),
  val authHeaders: Map<String, String> = emptyMap(),
  val sourceOrigin: StreamSourceOrigin = StreamSourceOrigin.REMOTE_CATALOG,
  val adFree: Boolean = false,
)

data class Episode(
  val id: String,
  val dramaId: String,
  val number: Int,
  val title: LocalizedText,
  val durationLabel: String,
  val isFree: Boolean = true,
  val isNew: Boolean = false,
  val storagePathPlaceholder: String,
  val description: LocalizedText? = null,
  val thumbnailUrl: String? = null,
  val streamUrl: String? = null,
  val streamMimeType: String? = null,
  val subtitles: List<SubtitleTrackSource> = emptyList(),
  val unlockCostCoins: Long = 0L,
  val seasonNumber: Int = 1,
  val isPublished: Boolean = true,
  val videoStatus: VideoProcessingStatus = VideoProcessingStatus.NONE,
  val videoVerificationDetail: String? = null,
  val audioTracks: List<AudioTrackSource> = emptyList(),
  val isPremiumOnly: Boolean = false,
) {
  fun isUnlockedBy(unlockedIds: Set<String>, isPremiumActive: Boolean): Boolean = true
}

data class Drama(
  val id: String,
  val title: LocalizedText,
  val synopsis: LocalizedText,
  val category: DramaCategory,
  val originFormat: DramaOriginFormat,
  val audioLanguage: LocalizedText,
  val releaseYear: Int,
  val rating: Double,
  val viewsLabel: String,
  val isFeatured: Boolean = false,
  val isTrending: Boolean = false,
  val trendingRank: Int? = null,
  val isPopular: Boolean = false,
  @DrawableRes val posterRes: Int,
  @DrawableRes val bannerRes: Int,
  val accentTintHex: Long,
  val episodes: List<Episode>,
  val countryOfOrigin: String = "Morocco",
  val publishStatus: DramaPublishStatus = DramaPublishStatus.PUBLISHED,
  val posterUrl: String? = null,
  val bannerUrl: String? = null,
) {
  val episodeCount: Int get() = episodes.size
  val freeEpisodeCount: Int get() = episodes.size
}

data class WatchProgress(
  val dramaId: String,
  val episodeNumber: Int,
  val progressFraction: Float,
  val remainingLabel: String,
  val updatedAtEpochMs: Long,
  val positionMs: Long = 0L,
  val durationMs: Long = 0L,
)

data class EpisodeProgress(
  val id: String,
  val dramaId: String,
  val episodeNumber: Int,
  val progressFraction: Float,
  val completed: Boolean,
  val updatedAtEpochMs: Long,
  val positionMs: Long = 0L,
  val durationMs: Long = 0L,
)

data class UnlockedEpisode(
  val episodeId: String,
  val dramaId: String,
  val episodeNumber: Int,
  val unlockMethod: String,
  val coinsSpent: Long,
  val unlockedAtEpochMs: Long,
)

data class RewardTransaction(
  val id: String,
  val amount: Long,
  val type: String,
  val reason: String,
  val createdAtEpochMs: Long,
)

data class RecentEpisodeItem(
  val drama: Drama,
  val episode: Episode,
)

data class UserPreferences(
  val language: AppLanguage = AppLanguage.DARIJA,
  val autoPlayNext: Boolean = true,
  val defaultDarijaSubtitles: Boolean = true,
)

data class UserProfile(
  val userId: String,
  val displayName: String,
  val email: String?,
  val photoUrl: String?,
  val preferredLanguage: AppLanguage,
  val autoPlayNext: Boolean,
  val defaultDarijaSubtitles: Boolean,
  val rewardCoins: Long,
  val accountStatus: String = "active",
  val subscriptionTier: SubscriptionTier = SubscriptionTier.FREE,
  val subscriptionStatus: SubscriptionStatus = SubscriptionStatus.NONE,
  val subscriptionExpiresAtMs: Long = 0L,
  val subscriptionAutoRenew: Boolean = false,
  val subscriptionProvider: String? = null,
  val subscriptionPlanId: String? = null,
) {
  fun isPremiumActiveAt(nowMs: Long = System.currentTimeMillis()): Boolean {
    val paidTier = subscriptionTier == SubscriptionTier.MONTHLY || subscriptionTier == SubscriptionTier.ANNUAL
    val entitledStatus = subscriptionStatus == SubscriptionStatus.ACTIVE || subscriptionStatus == SubscriptionStatus.CANCELLED
    return paidTier && entitledStatus && subscriptionExpiresAtMs > nowMs
  }

  val isPremiumActive: Boolean
    get() = isPremiumActiveAt()
}

sealed interface AuthState {
  data object GuestPreview : AuthState
  data class Authenticated(
    val uid: String,
    val displayName: String,
    val email: String?,
    val photoUrl: String? = null,
  ) : AuthState
}

enum class IntegrationStage {
  CONNECTED,
  READY_FOR_INTEGRATION,
  PENDING_CONSOLE_SETUP,
  LOCAL_DEMO_ACTIVE,
}

data class BackendReadinessItem(
  val serviceKey: String,
  val stage: IntegrationStage,
)

sealed interface DataSyncState<out T> {
  data object Loading : DataSyncState<Nothing>
  data class Success<T>(val data: T, val isRemote: Boolean = true) : DataSyncState<T>
  data class Error(val message: String) : DataSyncState<Nothing>
}
