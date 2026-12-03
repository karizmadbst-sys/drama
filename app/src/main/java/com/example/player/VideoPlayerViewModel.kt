package com.example.player

import android.content.ComponentName
import android.content.Context
import android.util.Log
import androidx.annotation.OptIn
import androidx.core.content.ContextCompat
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.media3.common.C
import androidx.media3.common.PlaybackException
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.common.TrackSelectionOverride
import androidx.media3.common.Tracks
import androidx.media3.common.text.CueGroup
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.example.core.i18n.AppLanguage
import com.example.data.media.BackendNotConfiguredException
import com.example.data.media.InsufficientCoinsException
import com.example.domain.model.AdsConfig
import com.example.domain.model.Drama
import com.example.domain.model.Episode
import com.example.domain.model.EpisodeProgress
import com.example.domain.model.MonetizationConfig
import com.example.domain.model.StreamSourceOrigin
import com.example.domain.model.UserPreferences
import com.example.domain.model.UserProfile
import com.example.domain.repository.DramaRepository
import com.example.domain.repository.MediaAuthorizationRepository
import com.example.domain.repository.MonetizationRepository
import com.example.domain.repository.RewardsAndUnlockRepository
import com.example.domain.repository.UserLibraryRepository
import com.example.domain.repository.UserPreferencesRepository
import com.example.domain.repository.UserProfileRepository
import com.google.common.util.concurrent.ListenableFuture
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

data class TimedCueSnapshot(
  val positionMs: Long,
  val lines: List<String>,
)

data class PlayerUiState(
  val isLoadingCatalog: Boolean = true,
  val isResolvingStream: Boolean = false,
  val isWaitingForPreEpisodeAd: Boolean = true,
  val isBuffering: Boolean = false,
  val isPlaying: Boolean = false,
  val drama: Drama? = null,
  val episode: Episode? = null,
  val episodes: List<Episode> = emptyList(),
  val unlockedEpisodeIds: Set<String> = emptySet(),
  val isEpisodeUnlocked: Boolean = false,
  val watchedEpisodeNumbers: Set<Int> = emptySet(),
  val nextEpisode: Episode? = null,
  val previousEpisode: Episode? = null,
  val streamSourceOrigin: StreamSourceOrigin? = null,
  val isHlsStream: Boolean = false,
  val currentPositionMs: Long = 0L,
  val durationMs: Long = 0L,
  val bufferedPositionMs: Long = 0L,
  val playbackSpeed: Float = 1.0f,
  val isFullscreen: Boolean = false,
  val resizeFill: Boolean = false,
  val backgroundPlaybackEnabled: Boolean = false,
  val autoPlayNextEnabled: Boolean = true,
  val subtitlesEnabled: Boolean = true,
  val subtitleSyncOffsetMs: Long = 0L,
  val audioTracks: List<AudioTrackOption> = emptyList(),
  val subtitleTracks: List<SubtitleTrackOption> = emptyList(),
  val activeVideoQuality: VideoQualityInfo? = null,
  val activeCueLines: List<String> = emptyList(),
  val autoPlayCountdownSeconds: Int? = null,
  val playerError: PlayerErrorType? = null,
  val playerErrorDetail: String? = null,
  val rewardCoins: Long = 0L,
  val isPremiumActive: Boolean = false,
  val adsConfig: AdsConfig = AdsConfig(),
  val unlockInProgress: Boolean = false,
  val unlockErrorType: UnlockFailureKind? = null,
)

enum class UnlockFailureKind {
  BACKEND_REQUIRED,
  INSUFFICIENT_COINS,
  GENERIC,
}

@OptIn(UnstableApi::class)
class VideoPlayerViewModel(
  appContext: Context,
  private val dramaId: String,
  initialEpisodeNumber: Int,
  private val language: AppLanguage,
  private val dramaRepository: DramaRepository,
  private val libraryRepository: UserLibraryRepository,
  private val userProfileRepository: UserProfileRepository,
  private val userPreferencesRepository: UserPreferencesRepository,
  private val mediaAuthorizationRepository: MediaAuthorizationRepository,
  private val rewardsAndUnlockRepository: RewardsAndUnlockRepository,
  private val monetizationRepository: MonetizationRepository? = null,
) : ViewModel() {

  private val applicationContext = appContext.applicationContext
  private val persistenceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

  private val _uiState = MutableStateFlow(PlayerUiState())
  val uiState: StateFlow<PlayerUiState> = _uiState.asStateFlow()

  private val _playerFlow = MutableStateFlow<Player?>(null)
  val playerFlow: StateFlow<Player?> = _playerFlow.asStateFlow()

  private val currentEpisodeNumberFlow = MutableStateFlow(initialEpisodeNumber.coerceAtLeast(1))
  private val latestProgressMap = mutableMapOf<Int, EpisodeProgress>()
  private val cueTimeline = ArrayDeque<TimedCueSnapshot>()
  private var liveRawCues: List<String> = emptyList()

  private var controllerFuture: ListenableFuture<MediaController>? = null
  private var fallbackExoPlayer: ExoPlayer? = null
  private var activePlayer: Player? = null

  private var loadedEpisodeKey: String? = null
  private var clearedAdEpisodeKey: String? = null
  private var loadJob: Job? = null
  private var countdownJob: Job? = null
  private var lastPersistedPositionMs: Long = -1L
  private var lastPersistedEpisodeNumber: Int = -1
  private var ticksSinceLastSave: Int = 0
  private var preferredSubtitlesAppliedFromPrefs = false

  private val playerListener = object : Player.Listener {
    override fun onPlaybackStateChanged(playbackState: Int) {
      val player = activePlayer ?: return
      val buffering = playbackState == Player.STATE_BUFFERING
      val duration = player.duration.takeIf { it > 0L && it != C.TIME_UNSET } ?: _uiState.value.durationMs
      _uiState.update {
        it.copy(
          isBuffering = buffering,
          durationMs = duration,
        )
      }
      if (playbackState == Player.STATE_ENDED) {
        persistPlaybackProgress(completed = true)
        maybeStartAutoPlayCountdown()
      }
    }

    override fun onIsPlayingChanged(isPlaying: Boolean) {
      _uiState.update { it.copy(isPlaying = isPlaying) }
      if (!isPlaying) {
        persistPlaybackProgress(completed = false)
      }
    }

    override fun onTracksChanged(tracks: Tracks) {
      val audioOptions = Media3PlaybackHelper.extractAudioTracks(tracks)
      val subOptions = Media3PlaybackHelper.extractSubtitleTracks(tracks)
      val quality = Media3PlaybackHelper.extractActiveVideoQuality(tracks, _uiState.value.isHlsStream)
      _uiState.update {
        it.copy(
          audioTracks = audioOptions,
          subtitleTracks = subOptions,
          activeVideoQuality = quality,
        )
      }
    }

    override fun onCues(cueGroup: CueGroup) {
      val lines = cueGroup.cues.mapNotNull { cue ->
        cue.text?.toString()?.trim()?.takeIf { it.isNotEmpty() }
      }
      liveRawCues = lines
      val pos = activePlayer?.currentPosition?.coerceAtLeast(0L) ?: 0L
      if (cueTimeline.size >= 120) {
        cueTimeline.removeFirst()
      }
      cueTimeline.addLast(TimedCueSnapshot(positionMs = pos, lines = lines))
      updateDisplayedCues(pos)
    }

    override fun onPlayerError(error: PlaybackException) {
      Log.w("VideoPlayerVM", "ExoPlayer playback error", error)
      persistPlaybackProgress(completed = false)
      _uiState.update {
        it.copy(
          isBuffering = false,
          isPlaying = false,
          playerError = Media3PlaybackHelper.mapPlaybackException(error),
          playerErrorDetail = error.localizedMessage,
        )
      }
    }
  }

  init {
    connectMediaController()
    observeDomainData()
    startPositionPollingLoop()
  }

  private fun connectMediaController() {
    val sessionToken = SessionToken(
      applicationContext,
      ComponentName(applicationContext, DramaPlaybackService::class.java),
    )
    val future = MediaController.Builder(applicationContext, sessionToken).buildAsync()
    controllerFuture = future
    future.addListener(
      {
        try {
          val controller = future.get()
          attachPlayer(controller)
        } catch (t: Throwable) {
          Log.w("VideoPlayerVM", "Falling back to in-process ExoPlayer", t)
          val fallback = ExoPlayer.Builder(applicationContext).build()
          fallbackExoPlayer = fallback
          attachPlayer(fallback)
        }
      },
      ContextCompat.getMainExecutor(applicationContext),
    )
  }

  private fun attachPlayer(player: Player) {
    activePlayer?.removeListener(playerListener)
    activePlayer = player
    player.addListener(playerListener)
    _playerFlow.value = player

    val currentEp = _uiState.value.episode
    if (currentEp != null) {
      resolveAndPlayEpisode(
        drama = _uiState.value.drama,
        episode = currentEp,
        isUnlocked = _uiState.value.isEpisodeUnlocked,
        forceReload = false,
      )
    }
  }

  private fun observeDomainData() {
    viewModelScope.launch {
      combine(
        dramaRepository.observeDramaById(dramaId),
        libraryRepository.observeUnlockedEpisodeIds(),
        libraryRepository.observeEpisodeProgress(dramaId),
        userProfileRepository.observeUserProfile(),
        userPreferencesRepository.observePreferences(),
        currentEpisodeNumberFlow,
        monetizationRepository?.observeMonetizationConfig() ?: flowOf(MonetizationConfig()),
      ) { values ->
        val profile = values[3] as? UserProfile
        @Suppress("UNCHECKED_CAST")
        ObservedPlayerBundle(
          drama = values[0] as Drama?,
          unlockedIds = values[1] as Set<String>,
          epProgress = values[2] as List<EpisodeProgress>,
          rewardCoins = profile?.rewardCoins ?: 0L,
          isPremiumActive = profile?.isPremiumActive == true,
          prefs = values[4] as UserPreferences,
          requestedEpisodeNumber = values[5] as Int,
          adsConfig = (values[6] as? MonetizationConfig)?.ads ?: AdsConfig(),
        )
      }.collect { bundle ->
        latestProgressMap.clear()
        bundle.epProgress.forEach { latestProgressMap[it.episodeNumber] = it }

        val drama = bundle.drama
        val episodes = drama?.episodes.orEmpty()
        val activeEp = episodes.firstOrNull { it.number == bundle.requestedEpisodeNumber }
          ?: episodes.firstOrNull()
        val isUnlocked = activeEp != null
        val idx = if (activeEp != null) episodes.indexOfFirst { it.id == activeEp.id } else -1
        val prevEp = if (idx > 0) episodes[idx - 1] else null
        val nextEp = if (idx >= 0 && idx + 1 < episodes.size) episodes[idx + 1] else null

        if (!preferredSubtitlesAppliedFromPrefs) {
          preferredSubtitlesAppliedFromPrefs = true
          _uiState.update { it.copy(subtitlesEnabled = bundle.prefs.defaultDarijaSubtitles) }
        }

        _uiState.update { state ->
          state.copy(
            isLoadingCatalog = false,
            drama = drama,
            episode = activeEp,
            episodes = episodes,
            unlockedEpisodeIds = bundle.unlockedIds,
            isEpisodeUnlocked = isUnlocked,
            watchedEpisodeNumbers = bundle.epProgress
              .filter { it.completed || it.progressFraction > 0f }
              .map { it.episodeNumber }
              .toSet(),
            previousEpisode = prevEp,
            nextEpisode = nextEp,
            autoPlayNextEnabled = bundle.prefs.autoPlayNext,
            rewardCoins = bundle.rewardCoins,
            isPremiumActive = bundle.isPremiumActive,
            adsConfig = bundle.adsConfig,
          )
        }

        if (drama != null && activeEp != null && activePlayer != null) {
          resolveAndPlayEpisode(
            drama = drama,
            episode = activeEp,
            isUnlocked = isUnlocked,
            forceReload = false,
          )
        }
      }
    }
  }

  private fun resolveAndPlayEpisode(
    drama: Drama?,
    episode: Episode,
    isUnlocked: Boolean,
    forceReload: Boolean,
  ) {
    val player = activePlayer ?: return
    val key = "${episode.id}:$isUnlocked:${episode.streamUrl.orEmpty()}:${episode.storagePathPlaceholder}"
    if (!forceReload && loadedEpisodeKey == key) return
    loadedEpisodeKey = key

    val adCleared = clearedAdEpisodeKey == episode.id
    countdownJob?.cancel()
    cueTimeline.clear()
    liveRawCues = emptyList()
    _uiState.update {
      it.copy(
        isWaitingForPreEpisodeAd = !adCleared,
        autoPlayCountdownSeconds = null,
        activeCueLines = emptyList(),
        unlockErrorType = null,
      )
    }

    loadJob?.cancel()
    loadJob = viewModelScope.launch {
      _uiState.update {
        it.copy(
          isResolvingStream = true,
          playerError = null,
          playerErrorDetail = null,
        )
      }

      val result = mediaAuthorizationRepository.resolveEpisodeStream(
        dramaId = dramaId,
        episode = episode,
        isUnlocked = isUnlocked,
      )

      result.fold(
        onSuccess = { streamSource ->
          val mediaItem = Media3PlaybackHelper.buildMediaItem(
            dramaId = dramaId,
            episodeNumber = episode.number,
            dramaTitle = drama?.title?.resolve(language).orEmpty(),
            episodeTitle = episode.title.resolve(language),
            streamSource = streamSource,
          )
          val savedProgress = latestProgressMap[episode.number]
          val resumeMs = if (savedProgress != null &&
            !savedProgress.completed &&
            savedProgress.positionMs > 1_500L &&
            (savedProgress.durationMs <= 0L || savedProgress.positionMs < savedProgress.durationMs - 3_000L)
          ) {
            savedProgress.positionMs
          } else {
            0L
          }

          val shouldPlayNow = clearedAdEpisodeKey == episode.id
          applySubtitleEnabledToPlayer(player, _uiState.value.subtitlesEnabled)
          player.setMediaItem(mediaItem, resumeMs)
          player.playbackParameters = PlaybackParameters(_uiState.value.playbackSpeed)
          player.prepare()
          player.playWhenReady = shouldPlayNow

          _uiState.update {
            it.copy(
              isResolvingStream = false,
              isWaitingForPreEpisodeAd = !shouldPlayNow,
              streamSourceOrigin = streamSource.sourceOrigin,
              isHlsStream = streamSource.isHls,
              currentPositionMs = resumeMs,
              durationMs = savedProgress?.durationMs ?: 0L,
              playerError = null,
            )
          }
        },
        onFailure = { error ->
          player.stop()
          _uiState.update {
            it.copy(
              isResolvingStream = false,
              isWaitingForPreEpisodeAd = false,
              isBuffering = false,
              isPlaying = false,
              playerError = Media3PlaybackHelper.mapResolutionFailure(error),
              playerErrorDetail = error.localizedMessage,
            )
          }
        },
      )
    }
  }

  fun onPreEpisodeAdCompleted(episodeId: String) {
    clearedAdEpisodeKey = episodeId
    _uiState.update { it.copy(isWaitingForPreEpisodeAd = false) }
    val state = _uiState.value
    if (state.episode?.id == episodeId && state.playerError == null) {
      activePlayer?.let { player ->
        player.playWhenReady = true
        if (!player.isPlaying) {
          player.play()
        }
      }
    }
  }

  private fun startPositionPollingLoop() {
    viewModelScope.launch {
      while (isActive) {
        val player = activePlayer
        if (player != null) {
          val pos = player.currentPosition.coerceAtLeast(0L)
          val dur = player.duration.takeIf { it > 0L && it != C.TIME_UNSET } ?: _uiState.value.durationMs
          val buf = player.bufferedPosition.coerceAtLeast(0L)
          _uiState.update {
            it.copy(
              currentPositionMs = pos,
              durationMs = dur,
              bufferedPositionMs = buf,
            )
          }
          updateDisplayedCues(pos)

          if (player.isPlaying) {
            ticksSinceLastSave++
            if (ticksSinceLastSave >= 20) { // ~10 seconds
              ticksSinceLastSave = 0
              persistPlaybackProgress(completed = false)
            }
          }
        }
        delay(500L)
      }
    }
  }

  private fun updateDisplayedCues(positionMs: Long) {
    if (!_uiState.value.subtitlesEnabled) {
      if (_uiState.value.activeCueLines.isNotEmpty()) {
        _uiState.update { it.copy(activeCueLines = emptyList()) }
      }
      return
    }
    val offset = _uiState.value.subtitleSyncOffsetMs
    val resolvedLines = if (offset == 0L || cueTimeline.isEmpty()) {
      liveRawCues
    } else {
      val targetTime = (positionMs - offset).coerceAtLeast(0L)
      cueTimeline.lastOrNull { it.positionMs <= targetTime }?.lines ?: liveRawCues
    }
    if (resolvedLines != _uiState.value.activeCueLines) {
      _uiState.update { it.copy(activeCueLines = resolvedLines) }
    }
  }

  private fun maybeStartAutoPlayCountdown() {
    val state = _uiState.value
    val next = state.nextEpisode ?: return
    if (!state.autoPlayNextEnabled) return

    countdownJob?.cancel()
    countdownJob = viewModelScope.launch {
      for (sec in 5 downTo 1) {
        _uiState.update { it.copy(autoPlayCountdownSeconds = sec) }
        delay(1000L)
      }
      _uiState.update { it.copy(autoPlayCountdownSeconds = null) }
      selectEpisode(next.number)
    }
  }

  fun cancelAutoPlayCountdown() {
    countdownJob?.cancel()
    _uiState.update { it.copy(autoPlayCountdownSeconds = null) }
  }

  fun togglePlayPause() {
    val player = activePlayer ?: return
    if (player.isPlaying) {
      player.pause()
    } else {
      if (player.playbackState == Player.STATE_ENDED) {
        player.seekTo(0L)
      }
      player.play()
    }
  }

  fun seekTo(positionMs: Long) {
    val player = activePlayer ?: return
    val clamped = positionMs.coerceIn(0L, _uiState.value.durationMs.coerceAtLeast(0L))
    cueTimeline.clear()
    player.seekTo(clamped)
    _uiState.update { it.copy(currentPositionMs = clamped) }
  }

  fun seekBy(deltaMs: Long) {
    val player = activePlayer ?: return
    val target = (player.currentPosition + deltaMs).coerceIn(0L, _uiState.value.durationMs.coerceAtLeast(0L))
    cueTimeline.clear()
    player.seekTo(target)
    _uiState.update { it.copy(currentPositionMs = target) }
  }

  fun setPlaybackSpeed(speed: Float) {
    val clamped = speed.coerceIn(0.5f, 2.0f)
    activePlayer?.playbackParameters = PlaybackParameters(clamped)
    _uiState.update { it.copy(playbackSpeed = clamped) }
  }

  fun toggleFullscreen() {
    _uiState.update { it.copy(isFullscreen = !it.isFullscreen) }
  }

  fun setFullscreen(fullscreen: Boolean) {
    _uiState.update { it.copy(isFullscreen = fullscreen) }
  }

  fun toggleResizeMode() {
    _uiState.update { it.copy(resizeFill = !it.resizeFill) }
  }

  fun toggleBackgroundPlayback() {
    _uiState.update { it.copy(backgroundPlaybackEnabled = !it.backgroundPlaybackEnabled) }
  }

  fun selectEpisode(episodeNumber: Int) {
    if (episodeNumber == currentEpisodeNumberFlow.value) return
    persistPlaybackProgress(completed = false)
    activePlayer?.let { player ->
      player.playWhenReady = false
      if (player.isPlaying) {
        player.pause()
      }
    }
    clearedAdEpisodeKey = null
    loadedEpisodeKey = null
    _uiState.update { it.copy(isWaitingForPreEpisodeAd = true) }
    currentEpisodeNumberFlow.value = episodeNumber
  }

  fun retryPlayback() {
    val state = _uiState.value
    val episode = state.episode ?: return
    loadedEpisodeKey = null
    resolveAndPlayEpisode(
      drama = state.drama,
      episode = episode,
      isUnlocked = state.isEpisodeUnlocked,
      forceReload = true,
    )
  }

  fun selectAudioTrack(option: AudioTrackOption) {
    val player = activePlayer ?: return
    val groups = player.currentTracks.groups
    val group = groups.getOrNull(option.groupIndex) ?: return
    val newParams = player.trackSelectionParameters
      .buildUpon()
      .setOverrideForType(TrackSelectionOverride(group.mediaTrackGroup, option.trackIndex))
      .build()
    player.trackSelectionParameters = newParams
  }

  fun selectSubtitleTrack(option: SubtitleTrackOption?) {
    val player = activePlayer ?: return
    if (option == null) {
      applySubtitleEnabledToPlayer(player, false)
      _uiState.update { it.copy(subtitlesEnabled = false, activeCueLines = emptyList()) }
      return
    }
    val group = player.currentTracks.groups.getOrNull(option.groupIndex) ?: return
    val newParams = player.trackSelectionParameters
      .buildUpon()
      .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, false)
      .setOverrideForType(TrackSelectionOverride(group.mediaTrackGroup, option.trackIndex))
      .build()
    player.trackSelectionParameters = newParams
    _uiState.update { it.copy(subtitlesEnabled = true) }
  }

  fun adjustSubtitleSyncOffset(deltaMs: Long) {
    _uiState.update { state ->
      val next = (state.subtitleSyncOffsetMs + deltaMs).coerceIn(-2000L, 2000L)
      state.copy(subtitleSyncOffsetMs = next)
    }
    updateDisplayedCues(_uiState.value.currentPositionMs)
  }

  fun resetSubtitleSyncOffset() {
    _uiState.update { it.copy(subtitleSyncOffsetMs = 0L) }
    updateDisplayedCues(_uiState.value.currentPositionMs)
  }

  private fun applySubtitleEnabledToPlayer(player: Player, enabled: Boolean) {
    val builder = player.trackSelectionParameters
      .buildUpon()
      .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, !enabled)
    if (enabled) {
      builder.setPreferredTextLanguages("ary", "ar", "fr")
    }
    player.trackSelectionParameters = builder.build()
  }

  fun unlockEpisodeWithCoins(episodeNumber: Int) {
    viewModelScope.launch {
      _uiState.update { it.copy(unlockInProgress = true, unlockErrorType = null) }
      val result = rewardsAndUnlockRepository.unlockEpisodeWithCoins(dramaId, episodeNumber)
      result.fold(
        onSuccess = { unlocked ->
          val updatedUnlocked = _uiState.value.unlockedEpisodeIds + unlocked.episodeId
          _uiState.update {
            it.copy(
              unlockInProgress = false,
              unlockErrorType = null,
              unlockedEpisodeIds = updatedUnlocked,
              isEpisodeUnlocked = if (it.episode?.number == episodeNumber) true else it.isEpisodeUnlocked,
            )
          }
          if (_uiState.value.episode?.number == episodeNumber) {
            loadedEpisodeKey = null
            _uiState.value.episode?.let { ep ->
              resolveAndPlayEpisode(_uiState.value.drama, ep, isUnlocked = true, forceReload = true)
            }
          }
        },
        onFailure = { error ->
          val kind = when (error) {
            is BackendNotConfiguredException -> UnlockFailureKind.BACKEND_REQUIRED
            is InsufficientCoinsException -> UnlockFailureKind.INSUFFICIENT_COINS
            else -> UnlockFailureKind.GENERIC
          }
          _uiState.update {
            it.copy(
              unlockInProgress = false,
              unlockErrorType = kind,
            )
          }
        },
      )
    }
  }

  fun onHostStop() {
    persistPlaybackProgress(completed = false)
    val player = activePlayer ?: return
    if (!_uiState.value.backgroundPlaybackEnabled && player.isPlaying) {
      player.pause()
    }
  }

  fun persistPlaybackProgress(completed: Boolean) {
    val state = _uiState.value
    val episode = state.episode ?: return
    if (!state.isEpisodeUnlocked || state.playerError != null) return
    val player = activePlayer
    val pos = player?.currentPosition?.coerceAtLeast(0L) ?: state.currentPositionMs
    val dur = player?.duration?.takeIf { it > 0L && it != C.TIME_UNSET } ?: state.durationMs
    if (!completed && pos == lastPersistedPositionMs && episode.number == lastPersistedEpisodeNumber) {
      return
    }
    lastPersistedPositionMs = pos
    lastPersistedEpisodeNumber = episode.number
    val isNowCompleted = completed || (dur > 0L && pos >= (dur * 0.92).toLong())

    persistenceScope.launch {
      libraryRepository.savePlaybackPosition(
        dramaId = dramaId,
        episodeNumber = episode.number,
        positionMs = pos,
        durationMs = dur,
        completed = isNowCompleted,
      )
    }
  }

  override fun onCleared() {
    persistPlaybackProgress(completed = false)
    loadJob?.cancel()
    countdownJob?.cancel()
    activePlayer?.removeListener(playerListener)
    activePlayer?.let { player ->
      if (!_uiState.value.backgroundPlaybackEnabled) {
        player.pause()
      }
    }
    controllerFuture?.let { MediaController.releaseFuture(it) }
    fallbackExoPlayer?.release()
    fallbackExoPlayer = null
    activePlayer = null
    super.onCleared()
  }

  private data class ObservedPlayerBundle(
    val drama: Drama?,
    val unlockedIds: Set<String>,
    val epProgress: List<EpisodeProgress>,
    val rewardCoins: Long,
    val isPremiumActive: Boolean,
    val prefs: UserPreferences,
    val requestedEpisodeNumber: Int,
    val adsConfig: AdsConfig,
  )

  class Factory(
    private val appContext: Context,
    private val dramaId: String,
    private val initialEpisodeNumber: Int,
    private val language: AppLanguage,
    private val dramaRepository: DramaRepository,
    private val libraryRepository: UserLibraryRepository,
    private val userProfileRepository: UserProfileRepository,
    private val userPreferencesRepository: UserPreferencesRepository,
    private val mediaAuthorizationRepository: MediaAuthorizationRepository,
    private val rewardsAndUnlockRepository: RewardsAndUnlockRepository,
    private val monetizationRepository: MonetizationRepository? = null,
  ) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T = VideoPlayerViewModel(
      appContext = appContext,
      dramaId = dramaId,
      initialEpisodeNumber = initialEpisodeNumber,
      language = language,
      dramaRepository = dramaRepository,
      libraryRepository = libraryRepository,
      userProfileRepository = userProfileRepository,
      userPreferencesRepository = userPreferencesRepository,
      mediaAuthorizationRepository = mediaAuthorizationRepository,
      rewardsAndUnlockRepository = rewardsAndUnlockRepository,
      monetizationRepository = monetizationRepository,
    ) as T
  }
}
