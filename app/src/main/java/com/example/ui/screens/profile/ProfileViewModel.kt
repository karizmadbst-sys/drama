package com.example.ui.screens.profile

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.core.i18n.AppLanguage
import com.example.data.firebase.unwrapFirestoreError
import com.example.data.guest.LocalGuestLibraryRepository
import com.example.domain.model.AuthState
import com.example.domain.model.BackendReadinessItem
import com.example.domain.model.GuestDataSummary
import com.example.domain.model.UserPreferences
import com.example.domain.model.UserProfile
import com.example.domain.repository.AuthRepository
import com.example.domain.repository.DramaRepository
import com.example.domain.repository.UserLibraryRepository
import com.example.domain.repository.UserPreferencesRepository
import com.example.domain.repository.UserProfileRepository
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class GuestMergeStatus {
  NONE,
  MERGED,
  ERROR,
}

data class ProfileUiState(
  val isLoading: Boolean = true,
  val errorMessage: String? = null,
  val preferences: UserPreferences = UserPreferences(),
  val userProfile: UserProfile? = null,
  val authState: AuthState = AuthState.GuestPreview,
  val backendReadiness: List<BackendReadinessItem> = emptyList(),
  val isRemoteCatalogActive: Boolean = false,
  val isAdmin: Boolean = false,
  val guestDataSummary: GuestDataSummary = GuestDataSummary(),
  val shouldOfferMerge: Boolean = false,
  val isMergingGuestData: Boolean = false,
  val mergeStatus: GuestMergeStatus = GuestMergeStatus.NONE,
)

private data class ProfileBaseState(
  val preferences: UserPreferences,
  val userProfile: UserProfile?,
  val authState: AuthState,
  val backendReadiness: List<BackendReadinessItem>,
  val isRemoteCatalogActive: Boolean,
)

private data class MergeTransientState(
  val isMerging: Boolean = false,
  val status: GuestMergeStatus = GuestMergeStatus.NONE,
)

@OptIn(ExperimentalCoroutinesApi::class)
class ProfileViewModel(
  private val preferencesRepository: UserPreferencesRepository,
  userProfileRepository: UserProfileRepository,
  private val userLibraryRepository: UserLibraryRepository,
  private val guestLibraryRepository: LocalGuestLibraryRepository,
  private val authRepository: AuthRepository,
  dramaRepository: DramaRepository,
) : ViewModel() {

  private val mergeTransientFlow = MutableStateFlow(MergeTransientState())

  private val shouldOfferMergeFlow = authRepository.observeAuthState()
    .flatMapLatest { auth ->
      when (auth) {
        is AuthState.Authenticated -> guestLibraryRepository.observeShouldOfferMergeForUser(auth.uid)
        AuthState.GuestPreview -> flowOf(false)
      }
    }

  val uiState: StateFlow<ProfileUiState> = combine(
    combine(
      preferencesRepository.observePreferences(),
      userProfileRepository.observeUserProfile(),
      authRepository.observeAuthState(),
      authRepository.observeBackendReadiness(),
      dramaRepository.observeIsRemoteCatalogActive(),
    ) { prefs, profile, auth, readiness, isRemoteCatalog ->
      ProfileBaseState(
        preferences = prefs,
        userProfile = profile,
        authState = auth,
        backendReadiness = readiness,
        isRemoteCatalogActive = isRemoteCatalog,
      )
    },
    authRepository.observeIsAdmin(),
    guestLibraryRepository.observeGuestDataSummary(),
    shouldOfferMergeFlow,
    mergeTransientFlow,
  ) { base, isAdmin, guestSummary, shouldOfferMerge, mergeTransient ->
    ProfileUiState(
      isLoading = false,
      errorMessage = null,
      preferences = base.preferences,
      userProfile = base.userProfile,
      authState = base.authState,
      backendReadiness = base.backendReadiness,
      isRemoteCatalogActive = base.isRemoteCatalogActive,
      isAdmin = isAdmin,
      guestDataSummary = guestSummary,
      shouldOfferMerge = shouldOfferMerge && guestSummary.hasAnyData,
      isMergingGuestData = mergeTransient.isMerging,
      mergeStatus = mergeTransient.status,
    )
  }.catch { error ->
    val root = unwrapFirestoreError(error)
    Log.w("ProfileViewModel", "Error observing profile", root)
    emit(ProfileUiState(isLoading = false, errorMessage = root.localizedMessage))
  }.stateIn(
    scope = viewModelScope,
    started = SharingStarted.WhileSubscribed(5_000),
    initialValue = ProfileUiState(isLoading = true),
  )

  fun setLanguage(language: AppLanguage) {
    viewModelScope.launch {
      preferencesRepository.setLanguage(language)
    }
  }

  fun setAutoPlayNext(enabled: Boolean) {
    viewModelScope.launch {
      preferencesRepository.setAutoPlayNext(enabled)
    }
  }

  fun setDefaultDarijaSubtitles(enabled: Boolean) {
    viewModelScope.launch {
      preferencesRepository.setDefaultDarijaSubtitles(enabled)
    }
  }

  fun refreshAdminClaim() {
    viewModelScope.launch {
      authRepository.refreshAdminClaim()
    }
  }

  fun confirmMergeGuestData() {
    val auth = uiState.value.authState as? AuthState.Authenticated ?: return
    if (mergeTransientFlow.value.isMerging) return

    viewModelScope.launch {
      mergeTransientFlow.update { it.copy(isMerging = true, status = GuestMergeStatus.NONE) }
      val snapshot = guestLibraryRepository.getGuestSnapshot()
      val mergeResult = userLibraryRepository.mergeGuestData(snapshot)
      mergeResult.fold(
        onSuccess = {
          guestLibraryRepository.markGuestDataHandledForUser(auth.uid)
          mergeTransientFlow.value = MergeTransientState(
            isMerging = false,
            status = GuestMergeStatus.MERGED,
          )
        },
        onFailure = {
          mergeTransientFlow.value = MergeTransientState(
            isMerging = false,
            status = GuestMergeStatus.ERROR,
          )
        },
      )
    }
  }

  fun skipMergeGuestData() {
    val auth = uiState.value.authState as? AuthState.Authenticated ?: return
    viewModelScope.launch {
      guestLibraryRepository.markGuestDataHandledForUser(auth.uid)
      mergeTransientFlow.update { it.copy(isMerging = false) }
    }
  }

  fun clearMergeStatus() {
    mergeTransientFlow.update { it.copy(status = GuestMergeStatus.NONE) }
  }

  class Factory(
    private val preferencesRepository: UserPreferencesRepository,
    private val userProfileRepository: UserProfileRepository,
    private val userLibraryRepository: UserLibraryRepository,
    private val guestLibraryRepository: LocalGuestLibraryRepository,
    private val authRepository: AuthRepository,
    private val dramaRepository: DramaRepository,
  ) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T =
      ProfileViewModel(
        preferencesRepository = preferencesRepository,
        userProfileRepository = userProfileRepository,
        userLibraryRepository = userLibraryRepository,
        guestLibraryRepository = guestLibraryRepository,
        authRepository = authRepository,
        dramaRepository = dramaRepository,
      ) as T
  }
}
