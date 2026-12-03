package com.example.ui.screens.home

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.firebase.unwrapFirestoreError
import com.example.domain.model.Drama
import com.example.domain.model.DramaCategory
import com.example.domain.model.RecentEpisodeItem
import com.example.domain.model.WatchProgress
import com.example.domain.repository.DramaRepository
import com.example.domain.repository.UserLibraryRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class ContinueWatchingEntry(
  val drama: Drama,
  val progress: WatchProgress,
)

data class HomeUiState(
  val isLoading: Boolean = true,
  val errorMessage: String? = null,
  val isRemoteCatalogActive: Boolean = false,
  val hasPublishedDramas: Boolean = false,
  val featuredDramas: List<Drama> = emptyList(),
  val continueWatching: List<ContinueWatchingEntry> = emptyList(),
  val trendingDramas: List<Drama> = emptyList(),
  val moroccanExclusives: List<Drama> = emptyList(),
  val internationalDarija: List<Drama> = emptyList(),
  val recentEpisodes: List<RecentEpisodeItem> = emptyList(),
  val mostPopular: List<Drama> = emptyList(),
  val selectedCategory: DramaCategory = DramaCategory.ROMANCE,
  val categoryDramas: List<Drama> = emptyList(),
  val favoriteIds: Set<String> = emptySet(),
)

class HomeViewModel(
  private val dramaRepository: DramaRepository,
  private val libraryRepository: UserLibraryRepository,
) : ViewModel() {

  private val selectedCategoryFlow = MutableStateFlow(DramaCategory.ROMANCE)
  private val retryTriggerFlow = MutableStateFlow(0)
  private val mutationErrorFlow = MutableStateFlow<String?>(null)

  val uiState: StateFlow<HomeUiState> = combine(
    dramaRepository.observeAllDramas(),
    dramaRepository.observeFeaturedDramas(),
    dramaRepository.observeTrendingDramas(),
    dramaRepository.observeMoroccanExclusives(),
    dramaRepository.observeInternationalDarijaDramas(),
    dramaRepository.observeRecentEpisodes(),
    dramaRepository.observeMostPopularDramas(),
    libraryRepository.observeWatchProgress(),
    libraryRepository.observeFavoriteIds(),
    dramaRepository.observeIsRemoteCatalogActive(),
    selectedCategoryFlow,
    mutationErrorFlow,
    retryTriggerFlow,
  ) { values ->
    @Suppress("UNCHECKED_CAST")
    val allDramas = values[0] as List<Drama>
    @Suppress("UNCHECKED_CAST")
    val featured = values[1] as List<Drama>
    @Suppress("UNCHECKED_CAST")
    val trending = values[2] as List<Drama>
    @Suppress("UNCHECKED_CAST")
    val exclusives = values[3] as List<Drama>
    @Suppress("UNCHECKED_CAST")
    val international = values[4] as List<Drama>
    @Suppress("UNCHECKED_CAST")
    val recentEpisodes = values[5] as List<RecentEpisodeItem>
    @Suppress("UNCHECKED_CAST")
    val popular = values[6] as List<Drama>
    @Suppress("UNCHECKED_CAST")
    val progressList = values[7] as List<WatchProgress>
    @Suppress("UNCHECKED_CAST")
    val favorites = values[8] as Set<String>
    val isRemoteCatalog = values[9] as Boolean
    val category = values[10] as DramaCategory
    val mutationErr = values[11] as String?

    val dramaMap = allDramas.associateBy { it.id }
    val continueEntries = progressList.mapNotNull { prog ->
      dramaMap[prog.dramaId]?.let { drama -> ContinueWatchingEntry(drama, prog) }
    }

    HomeUiState(
      isLoading = false,
      errorMessage = mutationErr,
      isRemoteCatalogActive = isRemoteCatalog,
      hasPublishedDramas = allDramas.isNotEmpty(),
      featuredDramas = featured,
      continueWatching = continueEntries,
      trendingDramas = trending,
      moroccanExclusives = exclusives,
      internationalDarija = international,
      recentEpisodes = recentEpisodes,
      mostPopular = popular,
      selectedCategory = category,
      categoryDramas = allDramas.filter { it.category == category },
      favoriteIds = favorites,
    )
  }.catch { error ->
    val root = unwrapFirestoreError(error)
    Log.w("HomeViewModel", "Error observing home streams", root)
    emit(HomeUiState(isLoading = false, errorMessage = root.localizedMessage ?: "Failed to load data"))
  }.stateIn(
    scope = viewModelScope,
    started = SharingStarted.WhileSubscribed(5_000),
    initialValue = HomeUiState(isLoading = true),
  )

  fun selectCategory(category: DramaCategory) {
    selectedCategoryFlow.value = category
  }

  fun toggleFavorite(dramaId: String) {
    viewModelScope.launch {
      mutationErrorFlow.value = null
      libraryRepository.toggleFavorite(dramaId).onFailure { err ->
        mutationErrorFlow.value = err.localizedMessage
      }
    }
  }

  fun clearError() {
    mutationErrorFlow.value = null
  }

  fun retry() {
    mutationErrorFlow.value = null
    retryTriggerFlow.value += 1
  }

  class Factory(
    private val dramaRepository: DramaRepository,
    private val libraryRepository: UserLibraryRepository,
  ) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T =
      HomeViewModel(dramaRepository, libraryRepository) as T
  }
}
