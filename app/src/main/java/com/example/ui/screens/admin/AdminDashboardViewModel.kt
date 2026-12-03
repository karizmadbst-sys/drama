package com.example.ui.screens.admin

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.R
import com.example.data.media.BackendNotConfiguredException
import com.example.domain.model.AdminMonetizationOverview
import com.example.domain.model.AdsConfig
import com.example.domain.model.CoinPackage
import com.example.domain.model.PaymentProvider
import com.example.domain.model.SubscriptionPlanConfig
import com.example.domain.model.SubscriptionTier
import com.example.domain.model.AdminAnalytics
import com.example.domain.model.AdminRewardsOverview
import com.example.domain.model.AdminUserActivity
import com.example.domain.model.AdminUserSummary
import com.example.domain.model.AudioTrackSource
import com.example.domain.model.Drama
import com.example.domain.model.DramaCategory
import com.example.domain.model.DramaOriginFormat
import com.example.domain.model.DramaPublishStatus
import com.example.domain.model.Episode
import com.example.domain.model.LocalizedText
import com.example.domain.model.MediaUploadState
import com.example.domain.model.PromoCampaign
import com.example.domain.model.RewardConfig
import com.example.domain.model.SubtitleFileValidator
import com.example.domain.model.SubtitleTrackSource
import com.example.domain.model.SubtitleValidationResult
import com.example.domain.model.VideoProcessingStatus
import com.example.domain.repository.AdminRepository
import java.util.Locale
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class AdminTab {
  ANALYTICS,
  DRAMAS,
  EPISODES_MEDIA,
  MONETIZATION,
  USERS,
}

enum class AdminDramaSort {
  TITLE,
  NEWEST,
  RATING,
}

data class AdminDashboardUiState(
  val isCheckingClaim: Boolean = true,
  val isAdminAuthorized: Boolean = false,
  val activeTab: AdminTab = AdminTab.ANALYTICS,
  val isLoading: Boolean = false,
  val isSaving: Boolean = false,
  val errorMessage: String? = null,
  val statusMessage: String? = null,
  val requiresBackendNotice: Boolean = false,
  // Analytics
  val analytics: AdminAnalytics = AdminAnalytics(),
  // Dramas
  val dramas: List<Drama> = emptyList(),
  val dramaSearchQuery: String = "",
  val dramaStatusFilter: DramaPublishStatus? = null,
  val dramaSort: AdminDramaSort = AdminDramaSort.NEWEST,
  val dramaPage: Int = 1,
  val dramaPageSize: Int = 6,
  // Episodes & Media
  val selectedDramaId: String? = null,
  val uploadState: MediaUploadState = MediaUploadState.Idle,
  val uploadTargetTag: String? = null,
  val subtitleValidation: SubtitleValidationResult? = null,
  val subtitlePreviewContent: String? = null,
  // Rewards
  val rewardsOverview: AdminRewardsOverview = AdminRewardsOverview(),
  // Monetization
  val monetizationOverview: AdminMonetizationOverview = AdminMonetizationOverview(),
  // Users
  val users: List<AdminUserSummary> = emptyList(),
  val userSearchQuery: String = "",
  val userStatusFilter: String? = null,
  val userPage: Int = 1,
  val userPageSize: Int = 8,
  val selectedUserActivity: AdminUserActivity? = null,
) {
  val filteredDramas: List<Drama>
    get() {
      val q = dramaSearchQuery.trim().lowercase(Locale.US)
      val filtered = dramas.filter { drama ->
        val matchesStatus = dramaStatusFilter == null || drama.publishStatus == dramaStatusFilter
        val matchesQuery = q.isEmpty() ||
          drama.id.lowercase(Locale.US).contains(q) ||
          drama.title.darija.lowercase(Locale.US).contains(q) ||
          drama.title.arabic.lowercase(Locale.US).contains(q) ||
          drama.title.french.lowercase(Locale.US).contains(q) ||
          drama.countryOfOrigin.lowercase(Locale.US).contains(q)
        matchesStatus && matchesQuery
      }
      return when (dramaSort) {
        AdminDramaSort.TITLE -> filtered.sortedBy { it.title.french.lowercase(Locale.US) }
        AdminDramaSort.NEWEST -> filtered.sortedByDescending { it.releaseYear }
        AdminDramaSort.RATING -> filtered.sortedByDescending { it.rating }
      }
    }

  val totalDramaPages: Int
    get() = ((filteredDramas.size - 1).coerceAtLeast(0) / dramaPageSize) + 1

  val pagedDramas: List<Drama>
    get() {
      val pageIdx = (dramaPage - 1).coerceIn(0, (totalDramaPages - 1).coerceAtLeast(0))
      val from = pageIdx * dramaPageSize
      val to = (from + dramaPageSize).coerceAtMost(filteredDramas.size)
      return if (from < to) filteredDramas.subList(from, to) else emptyList()
    }

  val selectedDramaForEpisodes: Drama?
    get() = dramas.firstOrNull { it.id == selectedDramaId } ?: dramas.firstOrNull()

  val filteredUsers: List<AdminUserSummary>
    get() {
      val q = userSearchQuery.trim().lowercase(Locale.US)
      return users.filter { u ->
        val matchesStatus = userStatusFilter == null || u.accountStatus.equals(userStatusFilter, ignoreCase = true)
        val matchesQuery = q.isEmpty() ||
          u.displayName.lowercase(Locale.US).contains(q) ||
          (u.email?.lowercase(Locale.US)?.contains(q) == true) ||
          u.userId.lowercase(Locale.US).contains(q)
        matchesStatus && matchesQuery
      }.sortedByDescending { it.updatedAtEpochMs }
    }

  val totalUserPages: Int
    get() = ((filteredUsers.size - 1).coerceAtLeast(0) / userPageSize) + 1

  val pagedUsers: List<AdminUserSummary>
    get() {
      val pageIdx = (userPage - 1).coerceIn(0, (totalUserPages - 1).coerceAtLeast(0))
      val from = pageIdx * userPageSize
      val to = (from + userPageSize).coerceAtMost(filteredUsers.size)
      return if (from < to) filteredUsers.subList(from, to) else emptyList()
    }
}

class AdminDashboardViewModel(
  private val adminRepository: AdminRepository,
) : ViewModel() {

  private data class PendingUploadRequest(
    val storagePath: String,
    val fileUri: Uri,
    val contentType: String?,
    val targetTag: String,
    val fileName: String?,
    val formatLabel: String?,
    val onCompleted: (downloadUrl: String, storagePath: String) -> Unit,
  )

  private val _uiState = MutableStateFlow(AdminDashboardUiState())
  val uiState: StateFlow<AdminDashboardUiState> = _uiState.asStateFlow()

  private var activeUploadJob: Job? = null
  private var pendingUploadRequest: PendingUploadRequest? = null

  init {
    verifyClaimAndLoad(forceRefresh = true)
  }

  fun verifyClaimAndLoad(forceRefresh: Boolean) {
    viewModelScope.launch {
      _uiState.update { it.copy(isCheckingClaim = true, errorMessage = null) }
      val isAdmin = adminRepository.verifyAdminClaim(forceRefresh)
      _uiState.update {
        it.copy(
          isCheckingClaim = false,
          isAdminAuthorized = isAdmin,
        )
      }
      if (isAdmin) {
        loadAllAdminData()
      }
    }
  }

  fun selectTab(tab: AdminTab) {
    _uiState.update { it.copy(activeTab = tab, errorMessage = null, statusMessage = null) }
  }

  fun clearBanners() {
    _uiState.update { it.copy(errorMessage = null, statusMessage = null, requiresBackendNotice = false) }
  }

  fun loadAllAdminData() {
    if (!_uiState.value.isAdminAuthorized) return
    viewModelScope.launch {
      _uiState.update { it.copy(isLoading = true, errorMessage = null) }
      val analyticsRes = adminRepository.fetchAnalytics()
      val dramasRes = adminRepository.listAllDramas()
      val rewardsRes = adminRepository.getRewardsOverview()
      val monetizationRes = adminRepository.getMonetizationOverview()
      val usersRes = adminRepository.listUsers()

      val firstError = analyticsRes.exceptionOrNull()
        ?: dramasRes.exceptionOrNull()
        ?: rewardsRes.exceptionOrNull()
        ?: monetizationRes.exceptionOrNull()
        ?: usersRes.exceptionOrNull()

      _uiState.update { state ->
        val loadedDramas = dramasRes.getOrDefault(state.dramas)
        state.copy(
          isLoading = false,
          analytics = analyticsRes.getOrDefault(state.analytics),
          dramas = loadedDramas,
          selectedDramaId = state.selectedDramaId?.takeIf { id -> loadedDramas.any { it.id == id } }
            ?: loadedDramas.firstOrNull()?.id,
          rewardsOverview = rewardsRes.getOrDefault(state.rewardsOverview),
          monetizationOverview = monetizationRes.getOrDefault(state.monetizationOverview),
          users = usersRes.getOrDefault(state.users),
          errorMessage = firstError?.localizedMessage,
        )
      }
    }
  }

  // --- Drama Filters & Pagination ---
  fun updateDramaSearch(query: String) {
    _uiState.update { it.copy(dramaSearchQuery = query, dramaPage = 1) }
  }

  fun updateDramaStatusFilter(status: DramaPublishStatus?) {
    _uiState.update { it.copy(dramaStatusFilter = status, dramaPage = 1) }
  }

  fun updateDramaSort(sort: AdminDramaSort) {
    _uiState.update { it.copy(dramaSort = sort, dramaPage = 1) }
  }

  fun setDramaPage(page: Int) {
    _uiState.update { it.copy(dramaPage = page.coerceIn(1, it.totalDramaPages)) }
  }

  fun selectDramaForEpisodes(dramaId: String) {
    _uiState.update { it.copy(selectedDramaId = dramaId) }
  }

  // --- Drama CRUD ---
  fun saveDrama(
    existingId: String?,
    slugId: String,
    titleDarija: String,
    titleArabic: String,
    titleFrench: String,
    synopsisDarija: String,
    synopsisArabic: String,
    synopsisFrench: String,
    countryOfOrigin: String,
    category: DramaCategory,
    originFormat: DramaOriginFormat,
    releaseYear: Int,
    freeEpisodeCount: Int,
    publishStatus: DramaPublishStatus,
    featured: Boolean,
    trending: Boolean,
    popular: Boolean,
    posterUrl: String?,
    bannerUrl: String?,
  ) {
    viewModelScope.launch {
      _uiState.update { it.copy(isSaving = true, errorMessage = null, statusMessage = null) }
      val cleanId = (existingId ?: slugId)
        .trim()
        .lowercase(Locale.US)
        .replace(Regex("[^a-z0-9_-]"), "_")
        .ifBlank { "drama_${System.currentTimeMillis()}" }

      val existingDrama = _uiState.value.dramas.firstOrNull { it.id == cleanId }
      val drama = Drama(
        id = cleanId,
        title = LocalizedText(titleDarija.trim(), titleArabic.trim(), titleFrench.trim()),
        synopsis = LocalizedText(synopsisDarija.trim(), synopsisArabic.trim(), synopsisFrench.trim()),
        category = category,
        originFormat = originFormat,
        audioLanguage = existingDrama?.audioLanguage ?: when (originFormat) {
          DramaOriginFormat.MOROCCAN_EXCLUSIVE -> LocalizedText("الدارجة المغربية", "الدارجة المغربية", "Darija Marocaine")
          DramaOriginFormat.INTERNATIONAL_DUBBED_DARIJA -> LocalizedText("مدبلج بالدارجة", "مدبلج بالدارجة", "Doublé en Darija")
          DramaOriginFormat.INTERNATIONAL_SUBTITLED_DARIJA -> LocalizedText("أصلي + ترجمة دارجة", "أصلي + ترجمة دارجة", "VOST Darija")
        },
        releaseYear = releaseYear.coerceIn(2020, 2035),
        rating = existingDrama?.rating ?: 4.8,
        viewsLabel = existingDrama?.viewsLabel ?: "0",
        isFeatured = featured,
        isTrending = trending,
        trendingRank = existingDrama?.trendingRank,
        isPopular = popular,
        posterRes = existingDrama?.posterRes ?: R.drawable.img_poster_riad_secrets,
        bannerRes = existingDrama?.bannerRes ?: R.drawable.img_hero_casablanca_nights,
        accentTintHex = existingDrama?.accentTintHex ?: 0xFF8F1532,
        episodes = existingDrama?.episodes ?: emptyList(),
        countryOfOrigin = countryOfOrigin.trim().ifBlank { "Morocco" },
        publishStatus = publishStatus,
        posterUrl = posterUrl?.takeIf { it.isNotBlank() },
        bannerUrl = bannerUrl?.takeIf { it.isNotBlank() },
      )

      adminRepository.upsertDrama(drama).fold(
        onSuccess = {
          _uiState.update { it.copy(isSaving = false, statusMessage = "SAVED", selectedDramaId = cleanId) }
          loadAllAdminData()
        },
        onFailure = { handleActionFailure(it) },
      )
    }
  }

  fun setDramaStatus(dramaId: String, status: DramaPublishStatus, featured: Boolean? = null) {
    viewModelScope.launch {
      _uiState.update { it.copy(isSaving = true, errorMessage = null, statusMessage = null) }
      adminRepository.setDramaPublishStatus(dramaId, status, featured).fold(
        onSuccess = {
          _uiState.update { it.copy(isSaving = false, statusMessage = "UPDATED") }
          loadAllAdminData()
        },
        onFailure = { handleActionFailure(it) },
      )
    }
  }

  fun deleteDrama(dramaId: String) {
    viewModelScope.launch {
      _uiState.update { it.copy(isSaving = true, errorMessage = null, statusMessage = null) }
      adminRepository.deleteDrama(dramaId).fold(
        onSuccess = {
          _uiState.update { it.copy(isSaving = false, statusMessage = "DELETED") }
          loadAllAdminData()
        },
        onFailure = { handleActionFailure(it) },
      )
    }
  }

  // --- Episode, Video, Subtitles & Audio Management ---
  fun saveEpisode(
    dramaId: String,
    episode: Episode,
    onSuccess: () -> Unit = {},
  ) {
    if (_uiState.value.isSaving) return
    val currentUpload = _uiState.value.uploadState
    if (episode.isPublished && currentUpload is MediaUploadState.Uploading) {
      _uiState.update { it.copy(errorMessage = "Please wait for the media upload to finish before publishing.") }
      return
    }
    val hasValidStorage = episode.storagePathPlaceholder.isNotBlank() &&
      !episode.storagePathPlaceholder.startsWith("gs://drama-maghreb-media/")
    val hasValidUrl = !episode.streamUrl.isNullOrBlank()
    if (episode.isPublished && !hasValidStorage && !hasValidUrl) {
      _uiState.update { it.copy(errorMessage = "Please upload a video from Gallery before publishing this episode.") }
      return
    }

    viewModelScope.launch {
      _uiState.update { it.copy(isSaving = true, errorMessage = null, statusMessage = null) }
      adminRepository.upsertEpisode(dramaId, episode).fold(
        onSuccess = {
          _uiState.update {
            it.copy(
              isSaving = false,
              statusMessage = "EPISODE_SAVED",
              selectedDramaId = dramaId,
            )
          }
          onSuccess()
          loadAllAdminData()
        },
        onFailure = { handleActionFailure(it) },
      )
    }
  }

  fun toggleEpisodePublished(dramaId: String, episode: Episode) {
    val updated = episode.copy(isPublished = !episode.isPublished)
    saveEpisode(dramaId, updated)
  }

  fun deleteEpisode(dramaId: String, episodeId: String) {
    viewModelScope.launch {
      _uiState.update { it.copy(isSaving = true, errorMessage = null, statusMessage = null) }
      adminRepository.deleteEpisode(dramaId, episodeId).fold(
        onSuccess = {
          _uiState.update { it.copy(isSaving = false, statusMessage = "DELETED") }
          loadAllAdminData()
        },
        onFailure = { handleActionFailure(it) },
      )
    }
  }

  fun moveEpisode(dramaId: String, index: Int, direction: Int) {
    val drama = _uiState.value.dramas.firstOrNull { it.id == dramaId } ?: return
    val target = index + direction
    if (index !in drama.episodes.indices || target !in drama.episodes.indices) return
    val reordered = drama.episodes.toMutableList()
    val item = reordered.removeAt(index)
    reordered.add(target, item)
    val orderedIds = reordered.map { it.id }

    viewModelScope.launch {
      _uiState.update { it.copy(isSaving = true, errorMessage = null) }
      adminRepository.reorderEpisodes(dramaId, orderedIds).fold(
        onSuccess = {
          _uiState.update { it.copy(isSaving = false, statusMessage = "REORDERED") }
          loadAllAdminData()
        },
        onFailure = { handleActionFailure(it) },
      )
    }
  }

  fun verifyEpisodeVideo(
    dramaId: String,
    episodeNumber: Int,
    streamUrl: String?,
    storagePath: String?,
  ) {
    viewModelScope.launch {
      _uiState.update { it.copy(isSaving = true, errorMessage = null, statusMessage = null) }
      adminRepository.verifyVideoSource(dramaId, episodeNumber, streamUrl, storagePath).fold(
        onSuccess = { detail ->
          _uiState.update { it.copy(isSaving = false, statusMessage = detail) }
          loadAllAdminData()
        },
        onFailure = { err ->
          handleActionFailure(err)
          loadAllAdminData()
        },
      )
    }
  }

  fun uploadAsset(
    storagePath: String,
    fileUri: Uri,
    contentType: String?,
    targetTag: String,
    fileName: String? = null,
    formatLabel: String? = null,
    onCompleted: (downloadUrl: String, storagePath: String) -> Unit,
  ) {
    // Duplicate upload prevention: ignore if another upload is actively running
    if (_uiState.value.uploadState is MediaUploadState.Uploading && activeUploadJob?.isActive == true) {
      return
    }
    pendingUploadRequest = PendingUploadRequest(
      storagePath = storagePath,
      fileUri = fileUri,
      contentType = contentType,
      targetTag = targetTag,
      fileName = fileName,
      formatLabel = formatLabel,
      onCompleted = onCompleted,
    )
    activeUploadJob?.cancel()
    activeUploadJob = viewModelScope.launch {
      _uiState.update {
        it.copy(
          uploadTargetTag = targetTag,
          errorMessage = null,
          uploadState = MediaUploadState.Uploading(
            bytesTransferred = 0L,
            totalBytes = 1L,
            progressFraction = 0f,
            fileName = fileName,
            formatLabel = formatLabel,
          ),
        )
      }
      try {
        adminRepository.uploadMediaAsset(storagePath, fileUri, contentType).collect { state ->
          val enrichedState = when (state) {
            is MediaUploadState.Uploading -> state.copy(
              fileName = state.fileName ?: fileName,
              formatLabel = state.formatLabel ?: formatLabel,
            )
            is MediaUploadState.Completed -> state.copy(
              mimeType = state.mimeType ?: contentType,
              fileName = state.fileName ?: fileName,
            )
            is MediaUploadState.Failed -> state.copy(
              fileName = state.fileName ?: fileName,
            )
            is MediaUploadState.Cancelled -> state.copy(
              fileName = state.fileName ?: fileName,
            )
            MediaUploadState.Idle -> MediaUploadState.Idle
          }
          _uiState.update { it.copy(uploadState = enrichedState) }
          when (enrichedState) {
            is MediaUploadState.Completed -> {
              pendingUploadRequest = null
              onCompleted(enrichedState.downloadUrl, enrichedState.storagePath)
            }
            is MediaUploadState.Failed -> {
              _uiState.update { it.copy(errorMessage = enrichedState.message) }
            }
            is MediaUploadState.Cancelled,
            is MediaUploadState.Uploading,
            MediaUploadState.Idle -> Unit
          }
        }
      } catch (_: CancellationException) {
        _uiState.update { it.copy(uploadState = MediaUploadState.Cancelled(fileName)) }
      }
    }
  }

  fun cancelUpload() {
    val activeFileName = pendingUploadRequest?.fileName
    activeUploadJob?.cancel()
    activeUploadJob = null
    _uiState.update {
      it.copy(
        uploadState = MediaUploadState.Cancelled(activeFileName),
        errorMessage = null,
      )
    }
  }

  fun retryLastUpload() {
    val req = pendingUploadRequest ?: return
    if (_uiState.value.uploadState is MediaUploadState.Uploading && activeUploadJob?.isActive == true) {
      return
    }
    uploadAsset(
      storagePath = req.storagePath,
      fileUri = req.fileUri,
      contentType = req.contentType,
      targetTag = req.targetTag,
      fileName = req.fileName,
      formatLabel = req.formatLabel,
      onCompleted = req.onCompleted,
    )
  }

  fun reportUploadError(
    message: String,
    targetTag: String = "video",
    fileName: String? = null,
  ) {
    _uiState.update {
      it.copy(
        uploadTargetTag = targetTag,
        uploadState = MediaUploadState.Failed(message = message, fileName = fileName, canRetry = false),
        errorMessage = message,
      )
    }
  }

  fun resetUploadState() {
    activeUploadJob?.cancel()
    activeUploadJob = null
    pendingUploadRequest = null
    _uiState.update {
      it.copy(
        uploadState = MediaUploadState.Idle,
        uploadTargetTag = null,
        subtitleValidation = null,
        subtitlePreviewContent = null,
        errorMessage = null,
      )
    }
  }

  fun inspectAndPreviewSubtitleUri(fileUri: Uri, fileName: String?, onValidated: (SubtitleValidationResult) -> Unit) {
    viewModelScope.launch {
      adminRepository.readTextPreviewFromUri(fileUri).fold(
        onSuccess = { content ->
          val validation = SubtitleFileValidator.inspect(content, fileName)
          _uiState.update {
            it.copy(
              subtitleValidation = validation,
              subtitlePreviewContent = content,
            )
          }
          onValidated(validation)
        },
        onFailure = { err ->
          _uiState.update { it.copy(errorMessage = err.localizedMessage) }
        },
      )
    }
  }

  fun previewRemoteSubtitle(url: String) {
    viewModelScope.launch {
      _uiState.update { it.copy(isLoading = true, errorMessage = null) }
      adminRepository.readTextPreviewFromUrl(url).fold(
        onSuccess = { content ->
          _uiState.update {
            it.copy(
              isLoading = false,
              subtitleValidation = SubtitleFileValidator.inspect(content, url),
              subtitlePreviewContent = content,
            )
          }
        },
        onFailure = { err ->
          _uiState.update { it.copy(isLoading = false, errorMessage = err.localizedMessage) }
        },
      )
    }
  }

  fun dismissSubtitlePreview() {
    _uiState.update { it.copy(subtitlePreviewContent = null, subtitleValidation = null) }
  }

  // --- Rewards & Campaigns ---
  fun saveRewardConfig(dailyRewardCoins: Long, defaultUnlockCostCoins: Long) {
    viewModelScope.launch {
      _uiState.update { it.copy(isSaving = true, errorMessage = null, statusMessage = null) }
      adminRepository.updateRewardConfig(
        RewardConfig(
          dailyCheckInRewardCoins = dailyRewardCoins.coerceIn(1L, 1000L),
          defaultUnlockCostCoins = defaultUnlockCostCoins.coerceIn(1L, 10000L),
        )
      ).fold(
        onSuccess = {
          _uiState.update { it.copy(isSaving = false, statusMessage = "REWARD_CONFIG_SAVED") }
          loadAllAdminData()
        },
        onFailure = { handleActionFailure(it) },
      )
    }
  }

  fun savePromoCampaign(campaign: PromoCampaign) {
    viewModelScope.launch {
      _uiState.update { it.copy(isSaving = true, errorMessage = null, statusMessage = null) }
      adminRepository.upsertPromoCampaign(campaign).fold(
        onSuccess = {
          _uiState.update { it.copy(isSaving = false, statusMessage = "CAMPAIGN_SAVED") }
          loadAllAdminData()
        },
        onFailure = { handleActionFailure(it) },
      )
    }
  }

  fun adjustUserCoins(targetUserId: String, deltaCoins: Long, reason: String) {
    viewModelScope.launch {
      _uiState.update { it.copy(isSaving = true, errorMessage = null, statusMessage = null) }
      adminRepository.adjustUserCoins(targetUserId, deltaCoins, reason).fold(
        onSuccess = {
          _uiState.update { it.copy(isSaving = false, statusMessage = "COINS_UPDATED") }
          loadAllAdminData()
        },
        onFailure = { handleActionFailure(it) },
      )
    }
  }

  // --- Monetization Management ---
  fun saveSubscriptionPlans(
    plans: SubscriptionPlanConfig,
    activeProvider: PaymentProvider,
    sandboxModeEnabled: Boolean,
  ) {
    viewModelScope.launch {
      _uiState.update { it.copy(isSaving = true, errorMessage = null, statusMessage = null) }
      adminRepository.updateSubscriptionPlans(plans, activeProvider, sandboxModeEnabled).fold(
        onSuccess = {
          _uiState.update { it.copy(isSaving = false, statusMessage = "SAVED") }
          loadAllAdminData()
        },
        onFailure = { handleActionFailure(it) },
      )
    }
  }

  fun saveCoinPackage(coinPackage: CoinPackage) {
    viewModelScope.launch {
      _uiState.update { it.copy(isSaving = true, errorMessage = null, statusMessage = null) }
      adminRepository.upsertCoinPackage(coinPackage).fold(
        onSuccess = {
          _uiState.update { it.copy(isSaving = false, statusMessage = "SAVED") }
          loadAllAdminData()
        },
        onFailure = { handleActionFailure(it) },
      )
    }
  }

  fun saveAdsConfig(adsConfig: AdsConfig) {
    viewModelScope.launch {
      _uiState.update { it.copy(isSaving = true, errorMessage = null, statusMessage = null) }
      adminRepository.updateAdsConfig(adsConfig).fold(
        onSuccess = {
          _uiState.update { it.copy(isSaving = false, statusMessage = "SAVED") }
          loadAllAdminData()
        },
        onFailure = { handleActionFailure(it) },
      )
    }
  }

  fun manageSubscriberSubscription(
    targetUserId: String,
    action: String,
    tier: SubscriptionTier = SubscriptionTier.MONTHLY,
    durationDays: Int = 30,
  ) {
    viewModelScope.launch {
      _uiState.update { it.copy(isSaving = true, errorMessage = null, statusMessage = null) }
      adminRepository.manageUserSubscription(targetUserId, action, tier, durationDays).fold(
        onSuccess = {
          _uiState.update { it.copy(isSaving = false, statusMessage = "UPDATED") }
          loadAllAdminData()
        },
        onFailure = { handleActionFailure(it) },
      )
    }
  }

  fun refundPaymentSession(sessionId: String, reason: String) {
    viewModelScope.launch {
      _uiState.update { it.copy(isSaving = true, errorMessage = null, statusMessage = null) }
      adminRepository.processPaymentRefund(sessionId, reason).fold(
        onSuccess = {
          _uiState.update { it.copy(isSaving = false, statusMessage = "UPDATED") }
          loadAllAdminData()
        },
        onFailure = { handleActionFailure(it) },
      )
    }
  }

  // --- Users & Moderation ---
  fun updateUserSearch(query: String) {
    _uiState.update { it.copy(userSearchQuery = query, userPage = 1) }
  }

  fun updateUserStatusFilter(status: String?) {
    _uiState.update { it.copy(userStatusFilter = status, userPage = 1) }
  }

  fun setUserPage(page: Int) {
    _uiState.update { it.copy(userPage = page.coerceIn(1, it.totalUserPages)) }
  }

  fun loadUserActivity(targetUserId: String) {
    viewModelScope.launch {
      _uiState.update { it.copy(isLoading = true, errorMessage = null) }
      adminRepository.getUserActivity(targetUserId).fold(
        onSuccess = { activity ->
          _uiState.update { it.copy(isLoading = false, selectedUserActivity = activity) }
        },
        onFailure = { handleActionFailure(it) },
      )
    }
  }

  fun dismissUserActivity() {
    _uiState.update { it.copy(selectedUserActivity = null) }
  }

  fun moderateUser(targetUserId: String, accountStatus: String) {
    viewModelScope.launch {
      _uiState.update { it.copy(isSaving = true, errorMessage = null, statusMessage = null) }
      adminRepository.setUserAccountStatus(targetUserId, accountStatus).fold(
        onSuccess = {
          _uiState.update { it.copy(isSaving = false, statusMessage = "USER_UPDATED") }
          loadAllAdminData()
        },
        onFailure = { handleActionFailure(it) },
      )
    }
  }

  private fun handleActionFailure(error: Throwable) {
    _uiState.update {
      it.copy(
        isSaving = false,
        isLoading = false,
        requiresBackendNotice = error is BackendNotConfiguredException,
        errorMessage = if (error is BackendNotConfiguredException) null else (error.localizedMessage ?: "Admin operation failed"),
      )
    }
  }

  class Factory(
    private val adminRepository: AdminRepository,
  ) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T =
      AdminDashboardViewModel(adminRepository) as T
  }
}
