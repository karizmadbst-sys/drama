package com.example.domain.model

data class AdminDramaWatchStat(
  val dramaId: String,
  val title: String,
  val watchCount: Int,
  val completionCount: Int,
)

data class AdminEpisodeWatchStat(
  val dramaId: String,
  val dramaTitle: String,
  val episodeNumber: Int,
  val watchCount: Int,
  val completionCount: Int,
)

data class AdminAnalytics(
  val totalUsers: Int = 0,
  val activeUsers30d: Int = 0,
  val suspendedUsers: Int = 0,
  val totalDramas: Int = 0,
  val publishedDramas: Int = 0,
  val draftDramas: Int = 0,
  val archivedDramas: Int = 0,
  val totalEpisodes: Int = 0,
  val totalWatchEvents: Int = 0,
  val completedEpisodesCount: Int = 0,
  val totalRewardsEarned: Long = 0L,
  val totalRewardsSpent: Long = 0L,
  val totalTransactions: Int = 0,
  val topDramas: List<AdminDramaWatchStat> = emptyList(),
  val topEpisodes: List<AdminEpisodeWatchStat> = emptyList(),
)

data class AdminUserSummary(
  val userId: String,
  val displayName: String,
  val email: String?,
  val preferredLanguage: String,
  val rewardCoins: Long,
  val accountStatus: String,
  val subscriptionTier: String = "free",
  val subscriptionStatus: String = "none",
  val subscriptionExpiresAtMs: Long = 0L,
  val createdAtEpochMs: Long,
  val updatedAtEpochMs: Long,
)

data class AdminUserWatchActivityItem(
  val dramaId: String,
  val episodeNumber: Int,
  val progressFraction: Float,
  val updatedAtEpochMs: Long,
)

data class AdminUserActivity(
  val targetUserId: String,
  val favoritesCount: Int,
  val unlockedCount: Int,
  val completedEpisodesCount: Int,
  val recentWatchProgress: List<AdminUserWatchActivityItem>,
  val recentTransactions: List<RewardTransaction>,
)

data class RewardConfig(
  val dailyCheckInRewardCoins: Long = 15L,
  val defaultUnlockCostCoins: Long = 25L,
)

data class PromoCampaign(
  val id: String,
  val title: LocalizedText,
  val code: String,
  val bonusCoins: Long,
  val active: Boolean,
)

data class AdminRewardTransactionItem(
  val id: String,
  val userId: String,
  val amount: Long,
  val type: String,
  val reason: String,
  val createdAtEpochMs: Long,
)

data class AdminRewardsOverview(
  val config: RewardConfig = RewardConfig(),
  val campaigns: List<PromoCampaign> = emptyList(),
  val transactions: List<AdminRewardTransactionItem> = emptyList(),
)

sealed interface MediaUploadState {
  data object Idle : MediaUploadState
  data class Uploading(
    val bytesTransferred: Long,
    val totalBytes: Long,
    val progressFraction: Float,
    val fileName: String? = null,
    val formatLabel: String? = null,
  ) : MediaUploadState

  data class Completed(
    val downloadUrl: String,
    val storagePath: String,
    val mimeType: String? = null,
    val fileName: String? = null,
    val totalBytes: Long = 0L,
  ) : MediaUploadState

  data class Failed(
    val message: String,
    val fileName: String? = null,
    val canRetry: Boolean = true,
  ) : MediaUploadState

  data class Cancelled(
    val fileName: String? = null,
  ) : MediaUploadState
}

data class VideoUploadValidationResult(
  val isValid: Boolean,
  val extension: String,
  val mimeType: String,
  val formatLabel: String,
  val fileName: String,
  val fileSizeBytes: Long? = null,
  val errorReason: String? = null,
)

object VideoUploadValidator {
  const val MAX_VIDEO_BYTES: Long = 500L * 1024L * 1024L

  fun inspect(
    fileName: String?,
    mimeType: String?,
    fileSizeBytes: Long? = null,
  ): VideoUploadValidationResult {
    val cleanName = fileName?.trim()?.takeIf { it.isNotBlank() } ?: "episode_video.mp4"
    val normalizedExt = cleanName.substringAfterLast('.', missingDelimiterValue = "")
      .trim()
      .lowercase(java.util.Locale.US)
    val normalizedMime = mimeType?.trim()?.lowercase(java.util.Locale.US).orEmpty()

    val resolvedSpec: Triple<String, String, String>? = when {
      normalizedExt == "mp4" || normalizedExt == "m4v" -> Triple("mp4", "video/mp4", if (normalizedExt == "m4v") "M4V" else "MP4")
      normalizedExt == "mov" -> Triple("mov", "video/quicktime", "MOV")
      normalizedExt == "webm" -> Triple("webm", "video/webm", "WEBM")
      normalizedExt == "mkv" -> Triple("mkv", "video/x-matroska", "MKV")
      normalizedExt == "3gp" -> Triple("3gp", "video/3gpp", "3GP")
      normalizedExt == "m3u8" -> Triple("m3u8", "application/x-mpegURL", "HLS")
      normalizedExt.isNotEmpty() -> {
        // Explicit unknown extension: only allow if MIME explicitly declares a supported video type
        resolveByMime(normalizedMime)
      }
      else -> resolveByMime(normalizedMime)
    }

    if (resolvedSpec == null) {
      return VideoUploadValidationResult(
        isValid = false,
        extension = "",
        mimeType = normalizedMime,
        formatLabel = "UNKNOWN",
        fileName = cleanName,
        fileSizeBytes = fileSizeBytes,
        errorReason = "UNSUPPORTED_VIDEO_FORMAT",
      )
    }

    if (fileSizeBytes != null && fileSizeBytes > MAX_VIDEO_BYTES) {
      return VideoUploadValidationResult(
        isValid = false,
        extension = resolvedSpec.first,
        mimeType = resolvedSpec.second,
        formatLabel = resolvedSpec.third,
        fileName = cleanName,
        fileSizeBytes = fileSizeBytes,
        errorReason = "FILE_TOO_LARGE",
      )
    }

    return VideoUploadValidationResult(
      isValid = true,
      extension = resolvedSpec.first,
      mimeType = resolvedSpec.second,
      formatLabel = resolvedSpec.third,
      fileName = cleanName,
      fileSizeBytes = fileSizeBytes,
    )
  }

  private fun resolveByMime(normalizedMime: String): Triple<String, String, String>? = when {
    normalizedMime == "video/mp4" || normalizedMime == "video/mpeg4" -> Triple("mp4", "video/mp4", "MP4")
    normalizedMime == "video/quicktime" -> Triple("mov", "video/quicktime", "MOV")
    normalizedMime == "video/x-m4v" -> Triple("mp4", "video/mp4", "M4V")
    normalizedMime == "video/webm" -> Triple("webm", "video/webm", "WEBM")
    normalizedMime == "video/x-matroska" -> Triple("mkv", "video/x-matroska", "MKV")
    normalizedMime == "video/3gpp" -> Triple("3gp", "video/3gpp", "3GP")
    normalizedMime == "application/vnd.apple.mpegurl" || normalizedMime == "application/x-mpegurl" ->
      Triple("m3u8", "application/x-mpegURL", "HLS")
    normalizedMime.startsWith("video/") -> Triple("mp4", normalizedMime, "VIDEO")
    else -> null
  }

  fun buildStoragePath(
    dramaId: String,
    seasonNumber: Int,
    episodeNumber: Int,
    extension: String,
    timestampMs: Long = System.currentTimeMillis(),
  ): String {
    val cleanDrama = dramaId.trim().lowercase(java.util.Locale.US)
      .replace(Regex("[^a-z0-9_-]"), "_")
      .ifBlank { "drama" }
    val safeSeason = seasonNumber.coerceAtLeast(1)
    val safeEpisode = episodeNumber.coerceAtLeast(1)
    val slug = if (safeSeason > 1) "s${safeSeason}_ep_$safeEpisode" else "ep_$safeEpisode"
    val cleanExt = extension.trim().lowercase(java.util.Locale.US).ifBlank { "mp4" }
    return "videos/$cleanDrama/${slug}_$timestampMs.$cleanExt"
  }

  fun formatFileSize(bytes: Long): String {
    if (bytes <= 0L) return "0 KB"
    val kb = bytes / 1024.0
    val mb = kb / 1024.0
    return if (mb >= 1.0) {
      String.format(java.util.Locale.US, "%.1f MB", mb)
    } else {
      String.format(java.util.Locale.US, "%.0f KB", kb.coerceAtLeast(1.0))
    }
  }
}

data class SubtitleValidationResult(
  val isValid: Boolean,
  val format: String,
  val cueCount: Int,
  val previewLines: List<String>,
  val errorReason: String? = null,
)

object SubtitleFileValidator {
  fun inspect(content: String, fileName: String? = null): SubtitleValidationResult {
    val normalized = content.replace("\r\n", "\n").trim()
    if (normalized.isBlank()) {
      return SubtitleValidationResult(
        isValid = false,
        format = "UNKNOWN",
        cueCount = 0,
        previewLines = emptyList(),
        errorReason = "EMPTY_FILE",
      )
    }
    val lines = normalized.lines()
    val preview = lines.take(14)
    val isWebVtt = normalized.startsWith("WEBVTT", ignoreCase = true) ||
      fileName?.endsWith(".vtt", ignoreCase = true) == true
    val vttCueCount = Regex("""\d{2}:\d{2}(:\d{2})?\.\d{3}\s*-->\s*\d{2}:\d{2}(:\d{2})?\.\d{3}""")
      .findAll(normalized)
      .count()
    val srtCueCount = Regex("""\d{2}:\d{2}:\d{2},\d{3}\s*-->\s*\d{2}:\d{2}:\d{2},\d{3}""")
      .findAll(normalized)
      .count()

    return when {
      isWebVtt && (normalized.startsWith("WEBVTT", ignoreCase = true) || vttCueCount > 0) -> {
        SubtitleValidationResult(
          isValid = true,
          format = "WEBVTT",
          cueCount = vttCueCount,
          previewLines = preview,
        )
      }
      srtCueCount > 0 -> {
        SubtitleValidationResult(
          isValid = true,
          format = "SRT",
          cueCount = srtCueCount,
          previewLines = preview,
        )
      }
      else -> {
        SubtitleValidationResult(
          isValid = false,
          format = if (isWebVtt) "WEBVTT" else "SRT",
          cueCount = 0,
          previewLines = preview,
          errorReason = "MISSING_TIMECODES",
        )
      }
    }
  }
}
