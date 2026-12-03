package com.example.player

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.pm.ActivityInfo
import android.media.AudioManager
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.List
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.AspectRatio
import androidx.compose.material.icons.rounded.Audiotrack
import androidx.compose.material.icons.rounded.BrightnessMedium
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Forward10
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.FullscreenExit
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.List
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Replay10
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Subtitles
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.ui.compose.ContentFrame
import androidx.media3.ui.compose.SURFACE_TYPE_TEXTURE_VIEW
import coil.compose.AsyncImage
import com.example.ads.DramaMaghrebAdsManager
import com.example.core.designsystem.DramaArtworkImage
import com.example.core.i18n.AppLanguage
import com.example.core.i18n.LocalAppStrings
import com.example.domain.model.Drama
import com.example.domain.model.Episode
import com.example.ui.theme.BurgundyDeep
import com.example.ui.theme.BurgundyPrimary
import com.example.ui.theme.ChampagneGold
import com.example.ui.theme.EmeraldContainer
import com.example.ui.theme.EmeraldFree
import com.example.ui.theme.GoldContainer
import com.example.ui.theme.IvoryText
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.RoyalGold
import com.example.ui.theme.SubtleOutline
import com.example.ui.theme.SubtleOutlineVariant
import com.example.ui.theme.VelvetSurface
import com.example.ui.theme.VelvetSurfaceHigh
import com.example.ui.theme.WarmMutedText
import kotlin.math.roundToInt
import kotlinx.coroutines.delay

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VideoPlayerScreen(
  viewModel: VideoPlayerViewModel,
  language: AppLanguage,
  onBackClick: () -> Unit,
  adsManager: DramaMaghrebAdsManager? = null,
  onNavigateToRewards: () -> Unit = {},
  modifier: Modifier = Modifier,
) {
  val uiState by viewModel.uiState.collectAsStateWithLifecycle()
  val player by viewModel.playerFlow.collectAsStateWithLifecycle()
  val strings = LocalAppStrings.current
  val context = LocalContext.current
  val view = LocalView.current
  val lifecycleOwner = LocalLifecycleOwner.current
  val layoutDirection = LocalLayoutDirection.current
  val activity = remember(context) { context.findActivity() }
  val audioManager = remember(context) {
    context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
  }

  var controlsVisible by remember { mutableStateOf(true) }
  var showTrackSheet by remember { mutableStateOf(false) }
  var showEpisodesSheet by remember { mutableStateOf(false) }
  var showSpeedMenu by remember { mutableStateOf(false) }
  var seekFeedbackText by remember { mutableStateOf<String?>(null) }
  var gestureHudIndicator by remember { mutableStateOf<Pair<String, Float>?>(null) }
  var adCheckedEpisodeId by remember { mutableStateOf<String?>(null) }

  var isScrubbing by remember { mutableStateOf(false) }
  var scrubPositionMs by remember { mutableFloatStateOf(0f) }

  val maxVolume = remember(audioManager) {
    audioManager?.getStreamMaxVolume(AudioManager.STREAM_MUSIC)?.coerceAtLeast(1) ?: 15
  }
  var volumeFraction by remember {
    mutableFloatStateOf(
      audioManager?.let {
        it.getStreamVolume(AudioManager.STREAM_MUSIC).toFloat() / maxVolume.toFloat()
      } ?: 0.7f
    )
  }
  var brightnessFraction by remember {
    mutableFloatStateOf(
      activity?.window?.attributes?.screenBrightness?.takeIf { it in 0f..1f } ?: 0.65f
    )
  }

  fun applyBrightness(fraction: Float) {
    val clamped = fraction.coerceIn(0.05f, 1f)
    brightnessFraction = clamped
    activity?.window?.let { win ->
      val lp = win.attributes
      lp.screenBrightness = clamped
      win.attributes = lp
    }
  }

  fun applyVolume(fraction: Float) {
    val clamped = fraction.coerceIn(0f, 1f)
    volumeFraction = clamped
    audioManager?.let { am ->
      val target = (clamped * maxVolume).roundToInt().coerceIn(0, maxVolume)
      am.setStreamVolume(AudioManager.STREAM_MUSIC, target, 0)
    }
  }

  // Host lifecycle observer for pause/background playback & saving position
  DisposableEffect(lifecycleOwner) {
    val observer = LifecycleEventObserver { _, event ->
      if (event == Lifecycle.Event.ON_STOP) {
        viewModel.onHostStop()
      }
    }
    lifecycleOwner.lifecycle.addObserver(observer)
    onDispose {
      lifecycleOwner.lifecycle.removeObserver(observer)
    }
  }

  // Fullscreen & orientation + system bar management
  DisposableEffect(uiState.isFullscreen, activity) {
    if (activity != null) {
      val window = activity.window
      val controller = WindowCompat.getInsetsController(window, view)
      if (uiState.isFullscreen) {
        activity.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        controller.systemBarsBehavior =
          WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        controller.hide(WindowInsetsCompat.Type.systemBars())
      } else {
        activity.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        controller.show(WindowInsetsCompat.Type.systemBars())
      }
    }
    onDispose { }
  }

  // Always restore orientation, window brightness, and system bars when leaving player
  DisposableEffect(Unit) {
    onDispose {
      viewModel.persistPlaybackProgress(completed = false)
      activity?.let { act ->
        act.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        val lp = act.window.attributes
        lp.screenBrightness = -1f
        act.window.attributes = lp
        WindowCompat.getInsetsController(act.window, view)
          .show(WindowInsetsCompat.Type.systemBars())
      }
    }
  }

  // Pre-episode AdMob interstitial gate: runs once per episode before playback starts.
  LaunchedEffect(uiState.episode?.id, uiState.adsConfig) {
    val ep = uiState.episode ?: return@LaunchedEffect
    if (adCheckedEpisodeId == ep.id) return@LaunchedEffect
    adCheckedEpisodeId = ep.id
    val mgr = adsManager
    if (mgr == null || !uiState.adsConfig.adsEnabled || !uiState.adsConfig.preRollEnabled) {
      viewModel.onPreEpisodeAdCompleted(ep.id)
      return@LaunchedEffect
    }
    mgr.maybeShowEpisodeAd(
      activity = activity,
      adsConfig = uiState.adsConfig,
      isPremiumActive = false,
      isTransitionBetweenEpisodes = false,
    ) { _ ->
      viewModel.onPreEpisodeAdCompleted(ep.id)
    }
  }

  // Auto-hide HUD controls while actively playing
  LaunchedEffect(controlsVisible, uiState.isPlaying, showTrackSheet, showEpisodesSheet, uiState.playerError) {
    if (controlsVisible && uiState.isPlaying && !showTrackSheet && !showEpisodesSheet && uiState.playerError == null) {
      delay(3_500L)
      controlsVisible = false
    }
  }

  // Clear transient double-tap / drag HUD indicator
  LaunchedEffect(seekFeedbackText) {
    if (seekFeedbackText != null) {
      delay(900L)
      seekFeedbackText = null
    }
  }
  LaunchedEffect(gestureHudIndicator) {
    if (gestureHudIndicator != null) {
      delay(1_100L)
      gestureHudIndicator = null
    }
  }

  BackHandler {
    if (uiState.isFullscreen) {
      viewModel.setFullscreen(false)
    } else {
      viewModel.persistPlaybackProgress(completed = false)
      onBackClick()
    }
  }

  var containerWidthPx by remember { mutableFloatStateOf(1f) }
  var containerHeightPx by remember { mutableFloatStateOf(1f) }

  Box(
    modifier = modifier
      .fillMaxSize()
      .background(ObsidianBlack)
      .onSizeChanged { size ->
        containerWidthPx = size.width.toFloat().coerceAtLeast(1f)
        containerHeightPx = size.height.toFloat().coerceAtLeast(1f)
      }
      .pointerInput(layoutDirection, uiState.playerError) {
        detectTapGestures(
          onTap = {
            controlsVisible = !controlsVisible
          },
          onDoubleTap = { offset ->
            if (uiState.playerError != null) return@detectTapGestures
            val isRightHalf = offset.x > containerWidthPx / 2f
            val seekForward = if (layoutDirection == LayoutDirection.Ltr) isRightHalf else !isRightHalf
            if (seekForward) {
              viewModel.seekBy(10_000L)
              seekFeedbackText = "+10s"
            } else {
              viewModel.seekBy(-10_000L)
              seekFeedbackText = "-10s"
            }
          },
        )
      }
      .pointerInput(Unit) {
        var dragLeftSide = true
        detectVerticalDragGestures(
          onDragStart = { startOffset ->
            dragLeftSide = startOffset.x < containerWidthPx / 2f
          },
          onVerticalDrag = { _, dragAmount ->
            val deltaFraction = -dragAmount / (containerHeightPx * 0.65f)
            if (dragLeftSide) {
              applyBrightness(brightnessFraction + deltaFraction)
              gestureHudIndicator = strings.playerBrightnessLabel to brightnessFraction
            } else {
              applyVolume(volumeFraction + deltaFraction)
              gestureHudIndicator = strings.playerVolumeLabel to volumeFraction
            }
          },
        )
      }
      .testTag("video_player_screen"),
  ) {
    // 1. Always keep Media3 ContentFrame / PlayerSurface in the tree when player != null
    val activePlayer = player
    if (activePlayer != null) {
      ContentFrame(
        player = activePlayer,
        modifier = Modifier.fillMaxSize(),
        surfaceType = SURFACE_TYPE_TEXTURE_VIEW,
        contentScale = if (uiState.resizeFill) ContentScale.Crop else ContentScale.Fit,
        keepContentOnReset = false,
        shutter = {
          Box(
            modifier = Modifier
              .fillMaxSize()
              .background(ObsidianBlack),
          )
        },
      )
    }

    // 2. Cinema Subtitle Cue Overlay (supports RTL Darija/Arabic & LTR French + sync offset)
    if (!uiState.isWaitingForPreEpisodeAd && uiState.subtitlesEnabled && uiState.activeCueLines.isNotEmpty() && uiState.playerError == null) {
      Surface(
        shape = RoundedCornerShape(10.dp),
        color = ObsidianBlack.copy(alpha = 0.78f),
        border = BorderStroke(0.8.dp, RoyalGold.copy(alpha = 0.35f)),
        modifier = Modifier
          .align(Alignment.BottomCenter)
          .padding(
            horizontal = 24.dp,
            vertical = if (controlsVisible) 136.dp else 36.dp,
          )
          .widthIn(max = 580.dp)
          .testTag("player_subtitle_overlay"),
      ) {
        Column(
          modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
          horizontalAlignment = Alignment.CenterHorizontally,
        ) {
          uiState.activeCueLines.forEach { line ->
            Text(
              text = line,
              style = MaterialTheme.typography.bodyLarge,
              color = IvoryText,
              fontWeight = FontWeight.Medium,
              textAlign = TextAlign.Center,
            )
          }
        }
      }
    }

    // 3. Buffering / Resolving Indicator
    if (!uiState.isWaitingForPreEpisodeAd && (uiState.isResolvingStream || uiState.isBuffering) && uiState.playerError == null) {
      Surface(
        shape = RoundedCornerShape(16.dp),
        color = ObsidianBlack.copy(alpha = 0.82f),
        border = BorderStroke(1.dp, RoyalGold.copy(alpha = 0.45f)),
        modifier = Modifier.align(Alignment.Center),
      ) {
        Row(
          modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          CircularProgressIndicator(
            color = ChampagneGold,
            strokeWidth = 2.5.dp,
            modifier = Modifier.size(22.dp),
          )
          Text(
            text = if (uiState.isResolvingStream) {
              strings.playerResolvingStreamLabel
            } else {
              strings.playerBufferingLabel
            },
            style = MaterialTheme.typography.labelLarge,
            color = IvoryText,
          )
        }
      }
    }

    // 4. Double-Tap Seek or Gesture Volume/Brightness Pill
    seekFeedbackText?.let { feedback ->
      Surface(
        shape = RoundedCornerShape(999.dp),
        color = BurgundyPrimary.copy(alpha = 0.88f),
        border = BorderStroke(1.dp, ChampagneGold),
        modifier = Modifier
          .align(Alignment.TopCenter)
          .padding(top = 84.dp),
      ) {
        Text(
          text = feedback,
          style = MaterialTheme.typography.titleMedium,
          color = ChampagneGold,
          fontWeight = FontWeight.Bold,
          modifier = Modifier.padding(horizontal = 18.dp, vertical = 8.dp),
        )
      }
    }

    gestureHudIndicator?.let { (label, fraction) ->
      Surface(
        shape = RoundedCornerShape(14.dp),
        color = ObsidianBlack.copy(alpha = 0.85f),
        border = BorderStroke(1.dp, RoyalGold.copy(alpha = 0.65f)),
        modifier = Modifier
          .align(Alignment.TopCenter)
          .padding(top = 84.dp),
      ) {
        Text(
          text = "$label ${(fraction * 100).roundToInt()}%",
          style = MaterialTheme.typography.labelLarge,
          color = ChampagneGold,
          modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
        )
      }
    }

    // 5. Player HUD Overlay (Top Bar, Center Transport, Bottom Seek & Track Actions)
    AnimatedVisibility(
      visible = controlsVisible && !uiState.isWaitingForPreEpisodeAd && uiState.playerError == null,
      enter = fadeIn(),
      exit = fadeOut(),
      modifier = Modifier.fillMaxSize(),
    ) {
      Box(
        modifier = Modifier
          .fillMaxSize()
          .background(
            Brush.verticalGradient(
              colors = listOf(
                ObsidianBlack.copy(alpha = 0.78f),
                ObsidianBlack.copy(alpha = 0.20f),
                ObsidianBlack.copy(alpha = 0.86f),
              )
            )
          )
          .let { base ->
            if (uiState.isFullscreen) {
              base.padding(horizontal = 16.dp, vertical = 10.dp)
            } else {
              base
                .windowInsetsPadding(WindowInsets.statusBars)
                .windowInsetsPadding(WindowInsets.navigationBars)
            }
          },
      ) {
        // Top HUD Bar
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .align(Alignment.TopCenter)
            .padding(horizontal = 12.dp, vertical = 10.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          IconButton(
            onClick = {
              if (uiState.isFullscreen) {
                viewModel.setFullscreen(false)
              } else {
                viewModel.persistPlaybackProgress(completed = false)
                onBackClick()
              }
            },
            modifier = Modifier
              .size(48.dp)
              .clip(CircleShape)
              .background(ObsidianBlack.copy(alpha = 0.6f))
              .testTag("player_back_button"),
          ) {
            Icon(
              imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
              contentDescription = strings.backContentDescription,
              tint = IvoryText,
            )
          }

          Column(modifier = Modifier.weight(1f)) {
            Text(
              text = uiState.drama?.title?.resolve(language).orEmpty(),
              style = MaterialTheme.typography.titleMedium,
              color = IvoryText,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
            val ep = uiState.episode
            if (ep != null) {
              Text(
                text = "${strings.episodeLabel(ep.number)} • ${ep.title.resolve(language)}",
                style = MaterialTheme.typography.bodySmall,
                color = ChampagneGold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
            }
          }

          uiState.activeVideoQuality?.let { quality ->
            Surface(
              shape = RoundedCornerShape(8.dp),
              color = GoldContainer,
              border = BorderStroke(0.8.dp, RoyalGold.copy(alpha = 0.6f)),
            ) {
              Text(
                text = if (quality.isAdaptive) {
                  "${quality.resolutionLabel} • ABR"
                } else {
                  quality.resolutionLabel
                },
                style = MaterialTheme.typography.labelSmall,
                color = ChampagneGold,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
              )
            }
          }

          IconButton(
            onClick = viewModel::toggleBackgroundPlayback,
            modifier = Modifier
              .size(48.dp)
              .clip(CircleShape)
              .background(
                if (uiState.backgroundPlaybackEnabled) {
                  BurgundyPrimary.copy(alpha = 0.85f)
                } else {
                  ObsidianBlack.copy(alpha = 0.55f)
                }
              )
              .testTag("player_background_toggle"),
          ) {
            Icon(
              imageVector = Icons.Rounded.Headphones,
              contentDescription = strings.playerBackgroundPlaybackLabel,
              tint = if (uiState.backgroundPlaybackEnabled) ChampagneGold else IvoryText,
            )
          }

          IconButton(
            onClick = { showEpisodesSheet = true },
            modifier = Modifier
              .size(48.dp)
              .clip(CircleShape)
              .background(ObsidianBlack.copy(alpha = 0.55f))
              .testTag("player_episodes_button"),
          ) {
            Icon(
              imageVector = Icons.AutoMirrored.Rounded.List,
              contentDescription = strings.playerEpisodesTitle,
              tint = IvoryText,
            )
          }
        }

        // Center Transport Row
        if (!uiState.isResolvingStream && !uiState.isBuffering) {
          Row(
            modifier = Modifier.align(Alignment.Center),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
          ) {
            IconButton(
              onClick = { uiState.previousEpisode?.let { viewModel.selectEpisode(it.number) } },
              enabled = uiState.previousEpisode != null,
              modifier = Modifier
                .size(48.dp)
                .testTag("player_prev_episode_button"),
            ) {
              Icon(
                imageVector = Icons.Rounded.SkipPrevious,
                contentDescription = strings.playerPreviousEpisodeLabel,
                tint = if (uiState.previousEpisode != null) IvoryText else WarmMutedText.copy(alpha = 0.4f),
                modifier = Modifier.size(30.dp),
              )
            }

            IconButton(
              onClick = { viewModel.seekBy(-10_000L) },
              modifier = Modifier
                .size(52.dp)
                .clip(CircleShape)
                .background(ObsidianBlack.copy(alpha = 0.55f))
                .testTag("player_rewind_button"),
            ) {
              Icon(
                imageVector = Icons.Rounded.Replay10,
                contentDescription = "-10s",
                tint = IvoryText,
                modifier = Modifier.size(28.dp),
              )
            }

            Surface(
              shape = CircleShape,
              color = BurgundyPrimary.copy(alpha = 0.9f),
              border = BorderStroke(1.5.dp, ChampagneGold),
              modifier = Modifier
                .size(68.dp)
                .clip(CircleShape)
                .clickable(onClick = viewModel::togglePlayPause)
                .testTag("player_play_pause_button"),
            ) {
              Icon(
                imageVector = if (uiState.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                contentDescription = if (uiState.isPlaying) "Pause" else "Play",
                tint = ChampagneGold,
                modifier = Modifier
                  .padding(16.dp)
                  .fillMaxSize(),
              )
            }

            IconButton(
              onClick = { viewModel.seekBy(10_000L) },
              modifier = Modifier
                .size(52.dp)
                .clip(CircleShape)
                .background(ObsidianBlack.copy(alpha = 0.55f))
                .testTag("player_forward_button"),
            ) {
              Icon(
                imageVector = Icons.Rounded.Forward10,
                contentDescription = "+10s",
                tint = IvoryText,
                modifier = Modifier.size(28.dp),
              )
            }

            IconButton(
              onClick = { uiState.nextEpisode?.let { viewModel.selectEpisode(it.number) } },
              enabled = uiState.nextEpisode != null,
              modifier = Modifier
                .size(48.dp)
                .testTag("player_next_episode_button"),
            ) {
              Icon(
                imageVector = Icons.Rounded.SkipNext,
                contentDescription = strings.playerNextEpisodeLabel,
                tint = if (uiState.nextEpisode != null) IvoryText else WarmMutedText.copy(alpha = 0.4f),
                modifier = Modifier.size(30.dp),
              )
            }
          }
        }

        // Bottom Seekbar & Feature Controls
        Column(
          modifier = Modifier
            .fillMaxWidth()
            .align(Alignment.BottomCenter)
            .padding(horizontal = 16.dp, vertical = 12.dp),
          verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
          val duration = uiState.durationMs.coerceAtLeast(0L)
          val displayPos = if (isScrubbing) scrubPositionMs.toLong() else uiState.currentPositionMs
          val sliderMax = duration.coerceAtLeast(1L).toFloat()

          Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
          ) {
            Text(
              text = Media3PlaybackHelper.formatPlaybackTime(displayPos),
              style = MaterialTheme.typography.labelMedium,
              color = ChampagneGold,
            )
            Text(
              text = Media3PlaybackHelper.formatPlaybackTime(duration),
              style = MaterialTheme.typography.labelMedium,
              color = IvoryText.copy(alpha = 0.85f),
            )
          }

          Slider(
            value = displayPos.toFloat().coerceIn(0f, sliderMax),
            onValueChange = { nextVal ->
              isScrubbing = true
              scrubPositionMs = nextVal
            },
            onValueChangeFinished = {
              isScrubbing = false
              viewModel.seekTo(scrubPositionMs.toLong())
            },
            valueRange = 0f..sliderMax,
            enabled = duration > 0L,
            colors = SliderDefaults.colors(
              thumbColor = ChampagneGold,
              activeTrackColor = RoyalGold,
              inactiveTrackColor = BurgundyDeep.copy(alpha = 0.7f),
            ),
            modifier = Modifier
              .fillMaxWidth()
              .testTag("player_seek_slider"),
          )

          Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
          ) {
            // Playback Speed Menu
            Box {
              TextButton(
                onClick = { showSpeedMenu = true },
                modifier = Modifier
                  .minimumInteractiveComponentSize()
                  .testTag("player_speed_button"),
              ) {
                Icon(
                  imageVector = Icons.Rounded.Speed,
                  contentDescription = strings.playerSpeedLabel,
                  tint = ChampagneGold,
                  modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                  text = "${uiState.playbackSpeed}x",
                  style = MaterialTheme.typography.labelLarge,
                  color = IvoryText,
                )
              }
              DropdownMenu(
                expanded = showSpeedMenu,
                onDismissRequest = { showSpeedMenu = false },
                containerColor = VelvetSurface,
              ) {
                listOf(0.75f, 1.0f, 1.25f, 1.5f, 2.0f).forEach { speed ->
                  DropdownMenuItem(
                    text = {
                      Text(
                        text = "${speed}x",
                        color = if (uiState.playbackSpeed == speed) ChampagneGold else IvoryText,
                        fontWeight = if (uiState.playbackSpeed == speed) FontWeight.Bold else FontWeight.Normal,
                      )
                    },
                    onClick = {
                      viewModel.setPlaybackSpeed(speed)
                      showSpeedMenu = false
                    },
                  )
                }
              }
            }

            // Audio & Subtitles Sheet Button
            TextButton(
              onClick = { showTrackSheet = true },
              modifier = Modifier
                .minimumInteractiveComponentSize()
                .testTag("player_audio_subtitles_button"),
            ) {
              Icon(
                imageVector = Icons.Rounded.Subtitles,
                contentDescription = strings.playerAudioAndSubtitlesTitle,
                tint = if (uiState.subtitlesEnabled) ChampagneGold else IvoryText,
                modifier = Modifier.size(18.dp),
              )
              Spacer(modifier = Modifier.width(4.dp))
              Text(
                text = strings.playerAudioAndSubtitlesTitle,
                style = MaterialTheme.typography.labelMedium,
                color = IvoryText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
            }

            // Resize Fit / Fill Toggle
            IconButton(
              onClick = viewModel::toggleResizeMode,
              modifier = Modifier
                .size(48.dp)
                .testTag("player_resize_button"),
            ) {
              Icon(
                imageVector = Icons.Rounded.AspectRatio,
                contentDescription = if (uiState.resizeFill) strings.playerResizeFit else strings.playerResizeFill,
                tint = if (uiState.resizeFill) ChampagneGold else IvoryText,
              )
            }

            // Fullscreen / Landscape Toggle
            IconButton(
              onClick = viewModel::toggleFullscreen,
              modifier = Modifier
                .size(48.dp)
                .testTag("player_fullscreen_button"),
            ) {
              Icon(
                imageVector = if (uiState.isFullscreen) {
                  Icons.Rounded.FullscreenExit
                } else {
                  Icons.Rounded.Fullscreen
                },
                contentDescription = if (uiState.isFullscreen) {
                  strings.playerFullscreenExit
                } else {
                  strings.playerFullscreenEnter
                },
                tint = ChampagneGold,
              )
            }
          }
        }
      }
    }

    // 6. Auto-Play Next Episode Countdown Card
    val countdown = uiState.autoPlayCountdownSeconds
    val nextEp = uiState.nextEpisode
    if (countdown != null && nextEp != null && uiState.playerError == null) {
      Surface(
        shape = RoundedCornerShape(18.dp),
        color = VelvetSurface.copy(alpha = 0.96f),
        border = BorderStroke(1.dp, ChampagneGold),
        modifier = Modifier
          .align(Alignment.BottomEnd)
          .padding(20.dp)
          .widthIn(max = 320.dp)
          .testTag("player_autoplay_card"),
      ) {
        Column(
          modifier = Modifier.padding(16.dp),
          verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          Text(
            text = strings.playerNextEpisodeCountdown(nextEp.number, countdown),
            style = MaterialTheme.typography.titleSmall,
            color = ChampagneGold,
            fontWeight = FontWeight.Bold,
          )
          Text(
            text = nextEp.title.resolve(language),
            style = MaterialTheme.typography.bodySmall,
            color = IvoryText,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
          Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(
              onClick = { viewModel.selectEpisode(nextEp.number) },
              colors = ButtonDefaults.buttonColors(
                containerColor = RoyalGold,
                contentColor = ObsidianBlack,
              ),
              modifier = Modifier.weight(1f),
            ) {
              Text(strings.playerPlayNow, fontWeight = FontWeight.Bold)
            }
            OutlinedButton(
              onClick = viewModel::cancelAutoPlayCountdown,
              border = BorderStroke(1.dp, SubtleOutline),
            ) {
              Text(strings.playerCancelAutoPlay, color = IvoryText)
            }
          }
        }
      }
    }

    // 7. Pre-Episode Interstitial Ad Curtain Overlay
    if (uiState.isWaitingForPreEpisodeAd && uiState.playerError == null) {
      Box(
        modifier = Modifier
          .fillMaxSize()
          .background(ObsidianBlack)
          .pointerInput(Unit) {
            detectTapGestures { }
          }
          .testTag("player_pre_episode_ad_overlay"),
        contentAlignment = Alignment.Center,
      ) {
        IconButton(
          onClick = onBackClick,
          modifier = Modifier
            .align(Alignment.TopStart)
            .windowInsetsPadding(WindowInsets.statusBars)
            .padding(12.dp)
            .size(48.dp)
            .clip(CircleShape)
            .background(VelvetSurfaceHigh)
            .testTag("player_ad_wait_back_button"),
        ) {
          Icon(
            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
            contentDescription = strings.backContentDescription,
            tint = IvoryText,
          )
        }
        CircularProgressIndicator(
          color = RoyalGold,
          modifier = Modifier.size(36.dp),
        )
      }
    }

    // 8. Playback Error Fullscreen Overlay
    uiState.playerError?.let { errorType ->
      PlayerErrorOverlay(
        errorType = errorType,
        onRetryClick = viewModel::retryPlayback,
        onBackClick = onBackClick,
        onOpenEpisodes = { showEpisodesSheet = true },
        modifier = Modifier
          .fillMaxSize()
          .windowInsetsPadding(WindowInsets.statusBars)
          .windowInsetsPadding(WindowInsets.navigationBars),
      )
    }

    // 8. Audio, Subtitles & Brightness/Volume Bottom Sheet
    if (showTrackSheet) {
      val trackSheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
      ModalBottomSheet(
        onDismissRequest = { showTrackSheet = false },
        sheetState = trackSheetState,
        containerColor = VelvetSurface,
        contentColor = IvoryText,
      ) {
        AudioSubtitleAndDisplaySheetContent(
          audioTracks = uiState.audioTracks,
          subtitleTracks = uiState.subtitleTracks,
          subtitlesEnabled = uiState.subtitlesEnabled,
          subtitleSyncOffsetMs = uiState.subtitleSyncOffsetMs,
          brightnessFraction = brightnessFraction,
          volumeFraction = volumeFraction,
          onSelectAudio = viewModel::selectAudioTrack,
          onSelectSubtitle = viewModel::selectSubtitleTrack,
          onAdjustSync = viewModel::adjustSubtitleSyncOffset,
          onResetSync = viewModel::resetSubtitleSyncOffset,
          onBrightnessChange = ::applyBrightness,
          onVolumeChange = ::applyVolume,
          onClose = { showTrackSheet = false },
        )
      }
    }

    // 9. Episodes Switcher Bottom Sheet
    if (showEpisodesSheet) {
      val episodesSheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
      ModalBottomSheet(
        onDismissRequest = { showEpisodesSheet = false },
        sheetState = episodesSheetState,
        containerColor = VelvetSurface,
        contentColor = IvoryText,
      ) {
        EpisodesSwitcherSheetContent(
          drama = uiState.drama,
          episodes = uiState.episodes,
          currentEpisodeNumber = uiState.episode?.number ?: 1,
          unlockedEpisodeIds = uiState.unlockedEpisodeIds,
          isPremiumActive = uiState.isPremiumActive,
          watchedEpisodeNumbers = uiState.watchedEpisodeNumbers,
          language = language,
          onEpisodeSelected = { ep ->
            showEpisodesSheet = false
            viewModel.selectEpisode(ep.number)
          },
        )
      }
    }
  }
}

@Composable
private fun PlayerErrorOverlay(
  errorType: PlayerErrorType,
  onRetryClick: () -> Unit,
  onBackClick: () -> Unit,
  onOpenEpisodes: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val strings = LocalAppStrings.current
  Box(
    modifier = modifier
      .background(ObsidianBlack.copy(alpha = 0.94f))
      .padding(24.dp),
  ) {
    IconButton(
      onClick = onBackClick,
      modifier = Modifier
        .align(Alignment.TopStart)
        .size(48.dp)
        .clip(CircleShape)
        .background(VelvetSurfaceHigh)
        .testTag("player_error_back_button"),
    ) {
      Icon(
        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
        contentDescription = strings.backContentDescription,
        tint = IvoryText,
      )
    }

    Surface(
      shape = RoundedCornerShape(22.dp),
      color = VelvetSurface,
      border = BorderStroke(1.dp, RoyalGold.copy(alpha = 0.6f)),
      modifier = Modifier
        .align(Alignment.Center)
        .widthIn(max = 460.dp)
        .fillMaxWidth(),
    ) {
      Column(
        modifier = Modifier.padding(22.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        Surface(
          shape = CircleShape,
          color = BurgundyPrimary.copy(alpha = 0.45f),
          border = BorderStroke(1.dp, ChampagneGold),
          modifier = Modifier.size(60.dp),
        ) {
          Icon(
            imageVector = Icons.Rounded.ErrorOutline,
            contentDescription = null,
            tint = ChampagneGold,
            modifier = Modifier.padding(14.dp),
          )
        }

        Text(
          text = strings.playerErrorTitle,
          style = MaterialTheme.typography.titleLarge,
          color = ChampagneGold,
          textAlign = TextAlign.Center,
        )

        val message = when (errorType) {
          PlayerErrorType.STREAM_UNCONFIGURED -> strings.playerErrorNoStreamConfigured
          PlayerErrorType.STORAGE_NOT_UPLOADED -> strings.playerErrorStorageNotUploaded
          PlayerErrorType.NETWORK_ERROR -> strings.playerErrorNetwork
          PlayerErrorType.UNAUTHORIZED -> strings.playerErrorUnauthorized
          PlayerErrorType.EPISODE_LOCKED,
          PlayerErrorType.PLAYBACK_FAILED -> strings.playerErrorGeneric
        }
        Text(
          text = message,
          style = MaterialTheme.typography.bodyMedium,
          color = IvoryText.copy(alpha = 0.9f),
          textAlign = TextAlign.Center,
        )

        Button(
          onClick = onRetryClick,
          colors = ButtonDefaults.buttonColors(
            containerColor = RoyalGold,
            contentColor = ObsidianBlack,
          ),
          modifier = Modifier
            .fillMaxWidth()
            .minimumInteractiveComponentSize()
            .testTag("player_retry_button"),
        ) {
          Icon(
            imageVector = Icons.Rounded.Refresh,
            contentDescription = null,
            modifier = Modifier.size(18.dp),
          )
          Spacer(modifier = Modifier.width(6.dp))
          Text(strings.retryLabel, fontWeight = FontWeight.Bold)
        }

        OutlinedButton(
          onClick = onOpenEpisodes,
          border = BorderStroke(1.dp, SubtleOutline),
          modifier = Modifier
            .fillMaxWidth()
            .minimumInteractiveComponentSize(),
        ) {
          Text(strings.playerEpisodesTitle, color = IvoryText)
        }
      }
    }
  }
}

@Composable
private fun AudioSubtitleAndDisplaySheetContent(
  audioTracks: List<AudioTrackOption>,
  subtitleTracks: List<SubtitleTrackOption>,
  subtitlesEnabled: Boolean,
  subtitleSyncOffsetMs: Long,
  brightnessFraction: Float,
  volumeFraction: Float,
  onSelectAudio: (AudioTrackOption) -> Unit,
  onSelectSubtitle: (SubtitleTrackOption?) -> Unit,
  onAdjustSync: (Long) -> Unit,
  onResetSync: () -> Unit,
  onBrightnessChange: (Float) -> Unit,
  onVolumeChange: (Float) -> Unit,
  onClose: () -> Unit,
) {
  val strings = LocalAppStrings.current
  Column(
    modifier = Modifier
      .fillMaxWidth()
      .padding(horizontal = 20.dp)
      .padding(bottom = 28.dp),
    verticalArrangement = Arrangement.spacedBy(14.dp),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.SpaceBetween,
    ) {
      Text(
        text = strings.playerAudioAndSubtitlesTitle,
        style = MaterialTheme.typography.titleLarge,
        color = ChampagneGold,
      )
      TextButton(onClick = onClose) {
        Text(strings.closeLabel, color = IvoryText)
      }
    }

    // Audio Tracks
    Row(
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      Icon(Icons.Rounded.Audiotrack, contentDescription = null, tint = RoyalGold)
      Text(
        text = strings.playerAudioTracksSection,
        style = MaterialTheme.typography.titleSmall,
        color = IvoryText,
      )
    }

    if (audioTracks.isEmpty()) {
      Text(
        text = strings.playerNoAudioTracksAvailable,
        style = MaterialTheme.typography.bodySmall,
        color = WarmMutedText,
      )
    } else {
      Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        audioTracks.forEach { track ->
          TrackSelectionRow(
            label = track.label,
            selected = track.isSelected,
            onClick = { onSelectAudio(track) },
          )
        }
      }
    }

    HorizontalDivider(color = SubtleOutlineVariant)

    // Subtitle Tracks
    Row(
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      Icon(Icons.Rounded.Subtitles, contentDescription = null, tint = RoyalGold)
      Text(
        text = strings.playerSubtitlesSection,
        style = MaterialTheme.typography.titleSmall,
        color = IvoryText,
      )
    }

    TrackSelectionRow(
      label = strings.playerSubtitlesOff,
      selected = !subtitlesEnabled,
      onClick = { onSelectSubtitle(null) },
    )

    if (subtitleTracks.isEmpty()) {
      Text(
        text = strings.playerNoSubtitlesAvailable,
        style = MaterialTheme.typography.bodySmall,
        color = WarmMutedText,
      )
    } else {
      Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        subtitleTracks.forEach { sub ->
          TrackSelectionRow(
            label = sub.label,
            selected = subtitlesEnabled && sub.isSelected,
            onClick = { onSelectSubtitle(sub) },
          )
        }
      }

      // Subtitle Sync Timing Adjustment
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Text(
          text = "${strings.playerSubtitleSyncLabel}: ${subtitleSyncOffsetMs} ms",
          style = MaterialTheme.typography.bodySmall,
          color = IvoryText,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
          OutlinedButton(
            onClick = { onAdjustSync(-250L) },
            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
          ) {
            Text("-0.25s", color = ChampagneGold)
          }
          OutlinedButton(
            onClick = onResetSync,
            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
          ) {
            Text("0s", color = IvoryText)
          }
          OutlinedButton(
            onClick = { onAdjustSync(250L) },
            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
          ) {
            Text("+0.25s", color = ChampagneGold)
          }
        }
      }
    }

    HorizontalDivider(color = SubtleOutlineVariant)

    // Accessible Brightness & Volume Sliders
    Row(
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Icon(Icons.Rounded.BrightnessMedium, contentDescription = strings.playerBrightnessLabel, tint = ChampagneGold)
      Slider(
        value = brightnessFraction,
        onValueChange = onBrightnessChange,
        valueRange = 0.05f..1f,
        colors = SliderDefaults.colors(
          thumbColor = ChampagneGold,
          activeTrackColor = RoyalGold,
          inactiveTrackColor = VelvetSurfaceHigh,
        ),
        modifier = Modifier.weight(1f),
      )
    }

    Row(
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Icon(Icons.AutoMirrored.Rounded.VolumeUp, contentDescription = strings.playerVolumeLabel, tint = ChampagneGold)
      Slider(
        value = volumeFraction,
        onValueChange = onVolumeChange,
        valueRange = 0f..1f,
        colors = SliderDefaults.colors(
          thumbColor = ChampagneGold,
          activeTrackColor = RoyalGold,
          inactiveTrackColor = VelvetSurfaceHigh,
        ),
        modifier = Modifier.weight(1f),
      )
    }
  }
}

@Composable
private fun TrackSelectionRow(
  label: String,
  selected: Boolean,
  onClick: () -> Unit,
) {
  Surface(
    shape = RoundedCornerShape(12.dp),
    color = if (selected) BurgundyPrimary.copy(alpha = 0.45f) else VelvetSurfaceHigh,
    border = BorderStroke(1.dp, if (selected) RoyalGold else SubtleOutline),
    modifier = Modifier
      .fillMaxWidth()
      .minimumInteractiveComponentSize()
      .clip(RoundedCornerShape(12.dp))
      .clickable(onClick = onClick),
  ) {
    Row(
      modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.SpaceBetween,
    ) {
      Text(
        text = label,
        style = MaterialTheme.typography.bodyMedium,
        color = if (selected) ChampagneGold else IvoryText,
        modifier = Modifier.weight(1f),
      )
      if (selected) {
        Icon(
          imageVector = Icons.Rounded.CheckCircle,
          contentDescription = null,
          tint = ChampagneGold,
          modifier = Modifier.size(18.dp),
        )
      }
    }
  }
}

@Composable
private fun EpisodesSwitcherSheetContent(
  drama: Drama?,
  episodes: List<Episode>,
  currentEpisodeNumber: Int,
  unlockedEpisodeIds: Set<String>,
  isPremiumActive: Boolean,
  watchedEpisodeNumbers: Set<Int>,
  language: AppLanguage,
  onEpisodeSelected: (Episode) -> Unit,
) {
  val strings = LocalAppStrings.current
  Column(
    modifier = Modifier
      .fillMaxWidth()
      .padding(horizontal = 16.dp)
      .padding(bottom = 24.dp),
    verticalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    Text(
      text = "${strings.playerEpisodesTitle} (${episodes.size})",
      style = MaterialTheme.typography.titleLarge,
      color = ChampagneGold,
    )

    LazyColumn(
      modifier = Modifier
        .fillMaxWidth()
        .height(360.dp),
      verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      items(episodes, key = { "${it.id}_${it.seasonNumber}_${it.number}" }) { ep ->
        val isCurrent = ep.number == currentEpisodeNumber
        val isUnlocked = ep.isUnlockedBy(unlockedEpisodeIds, isPremiumActive)
        val isWatched = ep.number in watchedEpisodeNumbers
        Surface(
          shape = RoundedCornerShape(14.dp),
          color = if (isCurrent) BurgundyPrimary.copy(alpha = 0.42f) else VelvetSurfaceHigh,
          border = BorderStroke(1.dp, if (isCurrent) RoyalGold else SubtleOutline),
          modifier = Modifier
            .fillMaxWidth()
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(14.dp))
            .clickable { onEpisodeSelected(ep) },
        ) {
          Row(
            modifier = Modifier.padding(10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
          ) {
            Box(
              modifier = Modifier
                .width(86.dp)
                .height(52.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(ObsidianBlack),
            ) {
              if (!ep.thumbnailUrl.isNullOrBlank()) {
                AsyncImage(
                  model = ep.thumbnailUrl,
                  contentDescription = ep.title.resolve(language),
                  contentScale = ContentScale.Crop,
                  modifier = Modifier.fillMaxSize(),
                )
              } else if (drama != null) {
                DramaArtworkImage(
                  imageUrl = drama.posterUrl,
                  fallbackRes = drama.posterRes,
                  contentDescription = ep.title.resolve(language),
                  contentScale = ContentScale.Crop,
                  modifier = Modifier.fillMaxSize(),
                )
              }
            }

            Column(modifier = Modifier.weight(1f)) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
              ) {
                Text(
                  text = strings.episodeLabel(ep.number),
                  style = MaterialTheme.typography.titleSmall,
                  color = if (isCurrent) ChampagneGold else IvoryText,
                )
                if (isWatched) {
                  Text(
                    text = "• ${strings.watchedBadge}",
                    style = MaterialTheme.typography.labelSmall,
                    color = ChampagneGold,
                  )
                }
              }
              Text(
                text = "${ep.title.resolve(language)} • ${ep.durationLabel}",
                style = MaterialTheme.typography.bodySmall,
                color = WarmMutedText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
              ep.description?.resolve(language)?.takeIf { it.isNotBlank() }?.let { desc ->
                Text(
                  text = desc,
                  style = MaterialTheme.typography.labelSmall,
                  color = IvoryText.copy(alpha = 0.7f),
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
              }
            }

            Surface(
              shape = RoundedCornerShape(8.dp),
              color = EmeraldContainer,
            ) {
              Text(
                text = strings.badgeFree,
                style = MaterialTheme.typography.labelSmall,
                color = EmeraldFree,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
              )
            }
          }
        }
      }
    }
  }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
  is Activity -> this
  is ContextWrapper -> baseContext.findActivity()
  else -> null
}
