package com.example.ui.screens.library

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.firebase.unwrapFirestoreError
import com.example.domain.model.Drama
import com.example.domain.repository.DramaRepository
import com.example.domain.repository.UserLibraryRepository
import com.example.ui.screens.home.ContinueWatchingEntry
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class LibraryUiState(
  val isLoading: Boolean = true,
  val errorMessage: String? = null,
  val favoriteDramas: List<Drama> = emptyList(),
  val watchHistory: List<ContinueWatchingEntry> = emptyList(),
  val favoriteIds: Set<String> = emptySet(),
)

class LibraryViewModel(
  dramaRepository: DramaRepository,
  private val libraryRepository: UserLibraryRepository,
) : ViewModel() {

  val uiState: StateFlow<LibraryUiState> = combine(
    dramaRepository.observeAllDramas(),
    libraryRepository.observeFavoriteIds(),
    libraryRepository.observeWatchProgress(),
  ) { allDramas, favorites, progressList ->
    val dramaMap = allDramas.associateBy { it.id }
    val favDramas = allDramas.filter { it.id in favorites }
    val history = progressList.mapNotNull { prog ->
      dramaMap[prog.dramaId]?.let { drama -> ContinueWatchingEntry(drama, prog) }
    }
    LibraryUiState(
      isLoading = false,
      errorMessage = null,
      favoriteDramas = favDramas,
      watchHistory = history,
      favoriteIds = favorites,
    )
  }.catch { error ->
    val root = unwrapFirestoreError(error)
    Log.w("LibraryViewModel", "Error observing library streams", root)
    emit(LibraryUiState(isLoading = false, errorMessage = root.localizedMessage ?: "Failed to load library"))
  }.stateIn(
    scope = viewModelScope,
    started = SharingStarted.WhileSubscribed(5_000),
    initialValue = LibraryUiState(isLoading = true),
  )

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
      LibraryViewModel(dramaRepository, libraryRepository) as T
  }
}
