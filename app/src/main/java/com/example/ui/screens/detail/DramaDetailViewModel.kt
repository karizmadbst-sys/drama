package com.example.ui.screens.detail

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.firebase.unwrapFirestoreError
import com.example.data.media.BackendNotConfiguredException
import com.example.data.media.InsufficientCoinsException
import com.example.domain.model.Drama
import com.example.domain.model.EpisodeProgress
import com.example.domain.model.WatchProgress
import com.example.domain.repository.DramaRepository
import com.example.domain.repository.RewardsAndUnlockRepository
import com.example.domain.repository.UserLibraryRepository
import com.example.domain.repository.UserProfileRepository
import com.example.player.UnlockFailureKind
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class DetailUnlockUiState(
  val inProgress: Boolean = false,
  val errorKind: UnlockFailureKind? = null,
)

sealed interface DramaDetailUiState {
  data object Loading : DramaDetailUiState
  data object NotFound : DramaDetailUiState
  data class Error(val message: String) : DramaDetailUiState
  data class Ready(
    val drama: Drama,
    val isFavorite: Boolean,
    val watchProgress: WatchProgress?,
    val watchedEpisodeNumbers: Set<Int> = emptySet(),
    val unlockedEpisodeIds: Set<String> = emptySet(),
    val rewardCoins: Long = 0L,
    val isPremiumActive: Boolean = false,
    val unlockState: DetailUnlockUiState = DetailUnlockUiState(),
  ) : DramaDetailUiState
}

class DramaDetailViewModel(
  private val dramaId: String,
  dramaRepository: DramaRepository,
  private val libraryRepository: UserLibraryRepository,
  userProfileRepository: UserProfileRepository,
  private val rewardsAndUnlockRepository: RewardsAndUnlockRepository,
) : ViewModel() {

  private val unlockStateFlow = MutableStateFlow(DetailUnlockUiState())

  val uiState: StateFlow<DramaDetailUiState> = combine(
    dramaRepository.observeDramaById(dramaId),
    libraryRepository.observeFavoriteIds(),
    libraryRepository.observeWatchProgress(),
    libraryRepository.observeEpisodeProgress(dramaId),
    libraryRepository.observeUnlockedEpisodeIds(),
    userProfileRepository.observeUserProfile(),
    unlockStateFlow,
  ) { values ->
    val drama = values[0] as Drama?
    @Suppress("UNCHECKED_CAST")
    val favorites = values[1] as Set<String>
    @Suppress("UNCHECKED_CAST")
    val progressList = values[2] as List<WatchProgress>
    @Suppress("UNCHECKED_CAST")
    val episodeProgressList = values[3] as List<EpisodeProgress>
    @Suppress("UNCHECKED_CAST")
    val unlockedEpisodeIds = values[4] as Set<String>
    val profile = values[5] as? com.example.domain.model.UserProfile
    val unlockState = values[6] as DetailUnlockUiState

    if (drama == null) {
      DramaDetailUiState.NotFound
    } else {
      DramaDetailUiState.Ready(
        drama = drama,
        isFavorite = drama.id in favorites,
        watchProgress = progressList.firstOrNull { it.dramaId == drama.id },
        watchedEpisodeNumbers = episodeProgressList
          .filter { it.completed || it.progressFraction > 0f }
          .map { it.episodeNumber }
          .toSet(),
        unlockedEpisodeIds = unlockedEpisodeIds,
        rewardCoins = profile?.rewardCoins ?: 0L,
        isPremiumActive = profile?.isPremiumActive == true,
        unlockState = unlockState,
      )
    }
  }.catch { error ->
    val root = unwrapFirestoreError(error)
    Log.w("DramaDetailVM", "Error observing drama detail", root)
    emit(DramaDetailUiState.Error(root.localizedMessage ?: "Failed to load drama"))
  }.stateIn(
    scope = viewModelScope,
    started = SharingStarted.WhileSubscribed(5_000),
    initialValue = DramaDetailUiState.Loading,
  )

  fun toggleFavorite() {
    viewModelScope.launch {
      libraryRepository.toggleFavorite(dramaId)
    }
  }

  fun clearUnlockError() {
    unlockStateFlow.update { it.copy(errorKind = null) }
  }

  fun unlockEpisodeWithCoins(
    episodeNumber: Int,
    onUnlocked: () -> Unit,
  ) {
    viewModelScope.launch {
      unlockStateFlow.value = DetailUnlockUiState(inProgress = true, errorKind = null)
      val result = rewardsAndUnlockRepository.unlockEpisodeWithCoins(dramaId, episodeNumber)
      result.fold(
        onSuccess = {
          unlockStateFlow.value = DetailUnlockUiState(inProgress = false, errorKind = null)
          onUnlocked()
        },
        onFailure = { error ->
          val kind = when (error) {
            is BackendNotConfiguredException -> UnlockFailureKind.BACKEND_REQUIRED
            is InsufficientCoinsException -> UnlockFailureKind.INSUFFICIENT_COINS
            else -> UnlockFailureKind.GENERIC
          }
          unlockStateFlow.value = DetailUnlockUiState(inProgress = false, errorKind = kind)
        },
      )
    }
  }

  class Factory(
    private val dramaId: String,
    private val dramaRepository: DramaRepository,
    private val libraryRepository: UserLibraryRepository,
    private val userProfileRepository: UserProfileRepository,
    private val rewardsAndUnlockRepository: RewardsAndUnlockRepository,
  ) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T = DramaDetailViewModel(
      dramaId = dramaId,
      dramaRepository = dramaRepository,
      libraryRepository = libraryRepository,
      userProfileRepository = userProfileRepository,
      rewardsAndUnlockRepository = rewardsAndUnlockRepository,
    ) as T
  }
}
