package com.example

import androidx.media3.common.MimeTypes
import com.example.data.media.FirebaseStorageMediaResolver
import com.example.data.media.StreamFailureReason
import com.example.data.media.StreamResolutionException
import com.example.domain.model.AuthorizedStreamSource
import com.example.domain.model.Episode
import com.example.domain.model.LocalizedText
import com.example.domain.model.StreamSourceOrigin
import com.example.domain.model.SubtitleTrackSource
import com.example.player.Media3PlaybackHelper
import com.example.player.PlayerErrorType
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class Phase3StreamingAndSyncTest {

  @Test
  fun `hls detection handles signed m3u8 urls and explicit mime types`() {
    assertTrue(
      FirebaseStorageMediaResolver.isHlsUrl(
        url = "https://cdn.dramamaghreb.example/anfa_nights/ep01/master.m3u8?token=abc123",
        explicitMimeType = null,
      )
    )
    assertFalse(
      FirebaseStorageMediaResolver.isHlsUrl(
        url = "https://cdn.dramamaghreb.example/anfa_nights/ep01.mp4?token=abc123",
        explicitMimeType = null,
      )
    )
    assertTrue(
      FirebaseStorageMediaResolver.isHlsUrl(
        url = "https://cdn.dramamaghreb.example/stream/42",
        explicitMimeType = "application/x-mpegURL",
      )
    )
  }

  @Test
  fun `buildMediaItem preserves HLS mimeType and Darija Arabic French external subtitles`() {
    val streamSource = AuthorizedStreamSource(
      streamUrl = "https://cdn.dramamaghreb.example/series/anfa_nights/ep01/master.m3u8",
      mimeType = MimeTypes.APPLICATION_M3U8,
      isHls = true,
      subtitles = listOf(
        SubtitleTrackSource("ary", "الدارجة المغربية", "https://cdn.example.com/sub_ary.vtt", "text/vtt"),
        SubtitleTrackSource("ar", "العربية", "https://cdn.example.com/sub_ar.srt", "application/x-subrip"),
        SubtitleTrackSource("fr", "Français", "https://cdn.example.com/sub_fr.vtt", "text/vtt"),
      ),
      sourceOrigin = StreamSourceOrigin.AUTHORIZED_BACKEND,
    )

    val item = Media3PlaybackHelper.buildMediaItem(
      dramaId = "anfa_nights",
      episodeNumber = 1,
      dramaTitle = "ليالي أنفا",
      episodeTitle = "رجعة بلا موعد",
      streamSource = streamSource,
    )

    val localConfig = item.localConfiguration!!
    assertEquals(MimeTypes.APPLICATION_M3U8, localConfig.mimeType)
    assertEquals(3, localConfig.subtitleConfigurations.size)
    assertEquals("ary", localConfig.subtitleConfigurations[0].language)
    assertEquals(MimeTypes.TEXT_VTT, localConfig.subtitleConfigurations[0].mimeType)
    assertEquals("ar", localConfig.subtitleConfigurations[1].language)
    assertEquals(MimeTypes.APPLICATION_SUBRIP, localConfig.subtitleConfigurations[1].mimeType)
    assertEquals("fr", localConfig.subtitleConfigurations[2].language)
  }

  @Test
  fun `formatPlaybackTime formats mmss and hhmmss cleanly`() {
    assertEquals("00:00", Media3PlaybackHelper.formatPlaybackTime(0L))
    assertEquals("01:25", Media3PlaybackHelper.formatPlaybackTime(85_000L))
    assertEquals("1:02:03", Media3PlaybackHelper.formatPlaybackTime(3_723_000L))
  }

  @Test
  fun `episodes resolve real stream URL freely regardless of legacy lock flags`() = runTest {
    val episode = Episode(
      id = "anfa_nights_ep_8",
      dramaId = "anfa_nights",
      number = 8,
      title = LocalizedText("الحلقة 8", "الحلقة 8", "Épisode 8"),
      durationLabel = "2:10",
      isFree = false,
      storagePathPlaceholder = "",
      streamUrl = "https://cdn.example.com/ep08.m3u8",
    )

    val resolver = FirebaseStorageMediaResolver(streamBackendBaseUrl = "")
    val result = resolver.resolveEpisodeStream(
      dramaId = "anfa_nights",
      episode = episode,
      isUnlocked = false,
    )

    assertTrue(result.isSuccess)
    val source = result.getOrThrow()
    assertEquals("https://cdn.example.com/ep08.m3u8", source.streamUrl)
    assertTrue(source.isHls)
  }

  @Test
  fun `unlocked episode resolves real https HLS URL and external subtitles when present`() = runTest {
    val unlockedEpisode = Episode(
      id = "anfa_nights_ep_8",
      dramaId = "anfa_nights",
      number = 8,
      title = LocalizedText("الحلقة 8", "الحلقة 8", "Épisode 8"),
      durationLabel = "2:10",
      isFree = false,
      storagePathPlaceholder = "",
      streamUrl = "https://cdn.example.com/anfa_nights/ep08/master.m3u8",
      subtitles = listOf(
        SubtitleTrackSource("ary", "الدارجة", "https://cdn.example.com/ep08_ary.vtt", "text/vtt"),
      ),
    )

    val resolver = FirebaseStorageMediaResolver(streamBackendBaseUrl = "")
    val result = resolver.resolveEpisodeStream(
      dramaId = "anfa_nights",
      episode = unlockedEpisode,
      isUnlocked = true,
    )

    assertTrue(result.isSuccess)
    val source = result.getOrThrow()
    assertTrue(source.isHls)
    assertEquals(MimeTypes.APPLICATION_M3U8, source.mimeType)
    assertEquals(1, source.subtitles.size)
    assertEquals(StreamSourceOrigin.REMOTE_CATALOG, source.sourceOrigin)
  }

  @Test
  fun `episode without stream URL or storage path fails honestly with NO_STREAM_CONFIGURED`() = runTest {
    val emptyEpisode = Episode(
      id = "anfa_nights_ep_1",
      dramaId = "anfa_nights",
      number = 1,
      title = LocalizedText("الحلقة 1", "الحلقة 1", "Épisode 1"),
      durationLabel = "2:10",
      isFree = true,
      storagePathPlaceholder = "",
      streamUrl = null,
    )

    val resolver = FirebaseStorageMediaResolver(streamBackendBaseUrl = "")
    val result = resolver.resolveEpisodeStream(
      dramaId = "anfa_nights",
      episode = emptyEpisode,
      isUnlocked = true,
    )

    assertTrue(result.isFailure)
    val ex = result.exceptionOrNull() as StreamResolutionException
    assertEquals(StreamFailureReason.NO_STREAM_CONFIGURED, ex.reason)
    assertEquals(PlayerErrorType.STREAM_UNCONFIGURED, Media3PlaybackHelper.mapResolutionFailure(ex))
  }
}
