package com.example.player

import android.net.Uri
import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.MimeTypes
import androidx.media3.common.PlaybackException
import androidx.media3.common.Tracks
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.HttpDataSource
import com.example.data.media.StreamFailureReason
import com.example.data.media.StreamResolutionException
import com.example.domain.model.AuthorizedStreamSource
import com.example.domain.model.SubtitleTrackSource
import java.io.IOException
import java.util.Locale

data class AudioTrackOption(
  val groupIndex: Int,
  val trackIndex: Int,
  val id: String,
  val label: String,
  val languageCode: String?,
  val bitrateKbps: Int?,
  val isSelected: Boolean,
)

data class SubtitleTrackOption(
  val groupIndex: Int,
  val trackIndex: Int,
  val id: String,
  val label: String,
  val languageCode: String?,
  val isSelected: Boolean,
)

data class VideoQualityInfo(
  val width: Int,
  val height: Int,
  val bitrateBps: Int,
  val isAdaptive: Boolean,
) {
  val resolutionLabel: String
    get() = when {
      height > 0 -> "${height}p"
      width > 0 -> "${width}w"
      else -> "HD"
    }
}

enum class PlayerErrorType {
  EPISODE_LOCKED,
  STREAM_UNCONFIGURED,
  STORAGE_NOT_UPLOADED,
  NETWORK_ERROR,
  UNAUTHORIZED,
  PLAYBACK_FAILED,
}

object Media3PlaybackHelper {

  fun buildMediaItem(
    dramaId: String,
    episodeNumber: Int,
    dramaTitle: String,
    episodeTitle: String,
    streamSource: AuthorizedStreamSource,
  ): MediaItem {
    val mimeType = when {
      streamSource.isHls -> MimeTypes.APPLICATION_M3U8
      streamSource.mimeType.equals(MimeTypes.APPLICATION_M3U8, ignoreCase = true) -> MimeTypes.APPLICATION_M3U8
      streamSource.mimeType.isNotBlank() -> streamSource.mimeType
      else -> MimeTypes.VIDEO_MP4
    }

    val subtitleConfigs = streamSource.subtitles.mapIndexed { index, sub ->
      val subMime = resolveSubtitleMimeType(sub)
      MediaItem.SubtitleConfiguration.Builder(Uri.parse(sub.url))
        .setMimeType(subMime)
        .setLanguage(sub.languageCode)
        .setLabel(sub.label)
        .setId("sub_${index}_${sub.languageCode}")
        .setSelectionFlags(if (sub.languageCode == "ary") C.SELECTION_FLAG_DEFAULT else 0)
        .build()
    }

    val metadata = MediaMetadata.Builder()
      .setTitle(episodeTitle)
      .setAlbumTitle(dramaTitle)
      .setDisplayTitle("$dramaTitle • $episodeTitle")
      .build()

    return MediaItem.Builder()
      .setMediaId("${dramaId}_ep_${episodeNumber}")
      .setUri(streamSource.streamUrl)
      .setMimeType(mimeType)
      .setMediaMetadata(metadata)
      .setSubtitleConfigurations(subtitleConfigs)
      .build()
  }

  fun resolveSubtitleMimeType(sub: SubtitleTrackSource): String {
    val explicit = sub.mimeType.trim().lowercase(Locale.US)
    if (explicit == MimeTypes.TEXT_VTT ||
      explicit == MimeTypes.APPLICATION_SUBRIP ||
      explicit == MimeTypes.TEXT_SSA ||
      explicit == MimeTypes.APPLICATION_TTML
    ) {
      return explicit
    }
    val cleanUrl = sub.url.substringBefore('?').lowercase(Locale.US)
    return when {
      cleanUrl.endsWith(".srt") -> MimeTypes.APPLICATION_SUBRIP
      cleanUrl.endsWith(".ass") || cleanUrl.endsWith(".ssa") -> MimeTypes.TEXT_SSA
      cleanUrl.endsWith(".ttml") || cleanUrl.endsWith(".xml") -> MimeTypes.APPLICATION_TTML
      else -> MimeTypes.TEXT_VTT
    }
  }

  @OptIn(UnstableApi::class)
  fun extractAudioTracks(tracks: Tracks): List<AudioTrackOption> {
    val options = mutableListOf<AudioTrackOption>()
    tracks.groups.forEachIndexed { groupIndex, group ->
      if (group.type == C.TRACK_TYPE_AUDIO) {
        for (trackIndex in 0 until group.length) {
          if (!group.isTrackSupported(trackIndex)) continue
          val format = group.getTrackFormat(trackIndex)
          val lang = format.language?.takeIf { it.isNotBlank() && it != C.LANGUAGE_UNDETERMINED }
          val bitrateKbps = if (format.bitrate > 0) format.bitrate / 1000 else null
          val baseLabel = format.label?.takeIf { it.isNotBlank() }
            ?: languageDisplayName(lang)
            ?: "Audio ${options.size + 1}"
          val fullLabel = if (bitrateKbps != null && bitrateKbps > 0) {
            "$baseLabel (${bitrateKbps} kbps)"
          } else {
            baseLabel
          }
          options += AudioTrackOption(
            groupIndex = groupIndex,
            trackIndex = trackIndex,
            id = format.id ?: "audio_${groupIndex}_$trackIndex",
            label = fullLabel,
            languageCode = lang,
            bitrateKbps = bitrateKbps,
            isSelected = group.isTrackSelected(trackIndex),
          )
        }
      }
    }
    return options
  }

  @OptIn(UnstableApi::class)
  fun extractSubtitleTracks(tracks: Tracks): List<SubtitleTrackOption> {
    val options = mutableListOf<SubtitleTrackOption>()
    tracks.groups.forEachIndexed { groupIndex, group ->
      if (group.type == C.TRACK_TYPE_TEXT) {
        for (trackIndex in 0 until group.length) {
          if (!group.isTrackSupported(trackIndex)) continue
          val format = group.getTrackFormat(trackIndex)
          val lang = format.language?.takeIf { it.isNotBlank() && it != C.LANGUAGE_UNDETERMINED }
          val label = format.label?.takeIf { it.isNotBlank() }
            ?: languageDisplayName(lang)
            ?: "Subtitles ${options.size + 1}"
          options += SubtitleTrackOption(
            groupIndex = groupIndex,
            trackIndex = trackIndex,
            id = format.id ?: "text_${groupIndex}_$trackIndex",
            label = label,
            languageCode = lang,
            isSelected = group.isTrackSelected(trackIndex),
          )
        }
      }
    }
    return options
  }

  @OptIn(UnstableApi::class)
  fun extractActiveVideoQuality(tracks: Tracks, isHlsStream: Boolean): VideoQualityInfo? {
    tracks.groups.forEach { group ->
      if (group.type == C.TRACK_TYPE_VIDEO && group.isSelected) {
        for (trackIndex in 0 until group.length) {
          if (group.isTrackSelected(trackIndex)) {
            val format = group.getTrackFormat(trackIndex)
            return VideoQualityInfo(
              width = format.width.coerceAtLeast(0),
              height = format.height.coerceAtLeast(0),
              bitrateBps = format.bitrate.coerceAtLeast(0),
              isAdaptive = isHlsStream && group.isAdaptiveSupported,
            )
          }
        }
      }
    }
    return null
  }

  fun languageDisplayName(code: String?): String? {
    return when (code?.lowercase(Locale.US)) {
      "ary" -> "الدارجة المغربية (Darija)"
      "ar" -> "العربية الفصحى (Arabic)"
      "fr" -> "Français"
      "en" -> "English"
      "tr" -> "Türkçe"
      "ko" -> "한국어"
      "es" -> "Español"
      else -> code?.uppercase(Locale.US)
    }
  }

  fun formatPlaybackTime(positionMs: Long): String {
    val totalSeconds = (positionMs.coerceAtLeast(0L) / 1000L).toInt()
    val hours = totalSeconds / 3600
    val minutes = (totalSeconds % 3600) / 60
    val seconds = totalSeconds % 60
    return if (hours > 0) {
      String.format(Locale.US, "%d:%02d:%02d", hours, minutes, seconds)
    } else {
      String.format(Locale.US, "%02d:%02d", minutes, seconds)
    }
  }

  fun mapResolutionFailure(error: Throwable?): PlayerErrorType {
    if (error is StreamResolutionException) {
      return when (error.reason) {
        StreamFailureReason.EPISODE_LOCKED -> PlayerErrorType.EPISODE_LOCKED
        StreamFailureReason.BACKEND_UNCONFIGURED,
        StreamFailureReason.NO_STREAM_CONFIGURED -> PlayerErrorType.STREAM_UNCONFIGURED
        StreamFailureReason.STORAGE_ASSET_MISSING -> PlayerErrorType.STORAGE_NOT_UPLOADED
        StreamFailureReason.UNAUTHORIZED -> PlayerErrorType.UNAUTHORIZED
        StreamFailureReason.NETWORK_ERROR -> PlayerErrorType.NETWORK_ERROR
        StreamFailureReason.UNKNOWN -> PlayerErrorType.PLAYBACK_FAILED
      }
    }
    return PlayerErrorType.PLAYBACK_FAILED
  }

  @OptIn(UnstableApi::class)
  fun mapPlaybackException(error: PlaybackException): PlayerErrorType {
    val cause = error.cause
    if (cause is HttpDataSource.InvalidResponseCodeException) {
      return when (cause.responseCode) {
        401, 403 -> PlayerErrorType.UNAUTHORIZED
        404 -> PlayerErrorType.STORAGE_NOT_UPLOADED
        else -> PlayerErrorType.NETWORK_ERROR
      }
    }
    if (cause is HttpDataSource.HttpDataSourceException || cause is IOException) {
      return PlayerErrorType.NETWORK_ERROR
    }
    return when (error.errorCode) {
      PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_FAILED,
      PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_TIMEOUT,
      PlaybackException.ERROR_CODE_IO_UNSPECIFIED -> PlayerErrorType.NETWORK_ERROR
      PlaybackException.ERROR_CODE_IO_FILE_NOT_FOUND,
      PlaybackException.ERROR_CODE_IO_BAD_HTTP_STATUS -> PlayerErrorType.STORAGE_NOT_UPLOADED
      PlaybackException.ERROR_CODE_DRM_LICENSE_ACQUISITION_FAILED -> PlayerErrorType.UNAUTHORIZED
      else -> PlayerErrorType.PLAYBACK_FAILED
    }
  }
}
