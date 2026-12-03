package com.example.ui.screens.discover

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.firebase.unwrapFirestoreError
import com.example.domain.model.Drama
import com.example.domain.model.DramaCategory
import com.example.domain.model.DramaOriginFormat
import com.example.domain.repository.DramaRepository
import com.example.domain.repository.UserLibraryRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class DiscoverUiState(
  val isLoading: Boolean = true,
  val errorMessage: String? = null,
  val hasPublishedDramas: Boolean = false,
  val query: String = "",
  val selectedCategory: DramaCategory? = null,
  val selectedOrigin: DramaOriginFormat? = null,
  val filteredDramas: List<Drama> = emptyList(),
  val favoriteIds: Set<String> = emptySet(),
)

class DiscoverViewModel(
  dramaRepository: DramaRepository,
  private val libraryRepository: UserLibraryRepository,
) : ViewModel() {

  private val queryFlow = MutableStateFlow("")
  private val categoryFlow = MutableStateFlow<DramaCategory?>(null)
  private val originFlow = MutableStateFlow<DramaOriginFormat?>(null)

  val uiState: StateFlow<DiscoverUiState> = combine(
    dramaRepository.observeAllDramas(),
    libraryRepository.observeFavoriteIds(),
    queryFlow,
    categoryFlow,
    originFlow,
  ) { allDramas, favorites, query, category, origin ->
    val trimmed = query.trim().lowercase()
    val filtered = allDramas.filter { drama ->
      val matchesCategory = category == null || drama.category == category
      val matchesOrigin = origin == null || drama.originFormat == origin
      val matchesQuery = if (trimmed.isEmpty()) {
        true
      } else {
        drama.title.darija.lowercase().contains(trimmed) ||
          drama.title.arabic.lowercase().contains(trimmed) ||
          drama.title.french.lowercase().contains(trimmed) ||
          drama.synopsis.darija.lowercase().contains(trimmed) ||
          drama.synopsis.french.lowercase().contains(trimmed)
      }
      matchesCategory && matchesOrigin && matchesQuery
    }

    DiscoverUiState(
      isLoading = false,
      errorMessage = null,
      hasPublishedDramas = allDramas.isNotEmpty(),
      query = query,
      selectedCategory = category,
      selectedOrigin = origin,
      filteredDramas = filtered,
      favoriteIds = favorites,
    )
  }.catch { error ->
    val root = unwrapFirestoreError(error)
    Log.w("DiscoverViewModel", "Error observing discover streams", root)
    emit(DiscoverUiState(isLoading = false, errorMessage = root.localizedMessage ?: "Failed to load catalog"))
  }.stateIn(
    scope = viewModelScope,
    started = SharingStarted.WhileSubscribed(5_000),
    initialValue = DiscoverUiState(isLoading = true),
  )

  fun onQueryChange(newQuery: String) {
    queryFlow.value = newQuery
  }

  fun onCategorySelected(category: DramaCategory?) {
    categoryFlow.value = category
  }

  fun onOriginSelected(origin: DramaOriginFormat?) {
    originFlow.value = origin
  }

  fun toggleFavorite(dramaId: String) {
    viewModelScope.launch {
      libraryRepository.toggleFavorite(dramaId)
    }
  }

  class Factory(
    private val dramaRepository: DramaRepository,
    private val libraryRepository: UserLibraryRepository,
  ) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T =
      DiscoverViewModel(dramaRepository, libraryRepository) as T
  }
}
