package com.example

import android.net.Uri
import com.example.data.firebase.DramaCatalogMapper
import com.example.data.firebase.FirestoreCatalogDrama
import com.example.data.firebase.FirestoreCatalogEpisode
import com.example.data.media.FirebaseStorageMediaResolver
import com.example.domain.model.AdminAnalytics
import com.example.domain.model.AdminMonetizationOverview
import com.example.domain.model.AdminRewardsOverview
import com.example.domain.model.AdminUserActivity
import com.example.domain.model.AdminUserSummary
import com.example.domain.model.AdsConfig
import com.example.domain.model.AuthorizedStreamSource
import com.example.domain.model.CoinPackage
import com.example.domain.model.Drama
import com.example.domain.model.DramaPublishStatus
import com.example.domain.model.Episode
import com.example.domain.model.LocalizedText
import com.example.domain.model.MediaUploadState
import com.example.domain.model.PaymentProvider
import com.example.domain.model.PromoCampaign
import com.example.domain.model.RewardConfig
import com.example.domain.model.StreamSourceOrigin
import com.example.domain.model.SubscriptionPlanConfig
import com.example.domain.model.SubscriptionTier
import com.example.domain.model.VideoProcessingStatus
import com.example.domain.model.VideoUploadValidator
import com.example.domain.repository.AdminRepository
import com.example.player.Media3PlaybackHelper
import com.example.ui.screens.admin.AdminDashboardViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class AdminGalleryVideoUploadTest {

  private val testDispatcher = UnconfinedTestDispatcher()

  @Before
  fun setUp() {
    Dispatchers.setMain(testDispatcher)
  }

  @After
  fun tearDown() {
    Dispatchers.resetMain()
  }

  @Test
  fun `VideoUploadValidator accepts MP4 and MOV formats, rejects invalid formats and oversize files, and builds Storage paths`() {
    val mp4Result = VideoUploadValidator.inspect("scene_01.mp4", "video/mp4", 24_000_000L)
    assertTrue(mp4Result.isValid)
    assertEquals("mp4", mp4Result.extension)
    assertEquals("video/mp4", mp4Result.mimeType)
    assertEquals("MP4", mp4Result.formatLabel)

    val movResult = VideoUploadValidator.inspect("IMG_4021.MOV", "video/quicktime", 85_000_000L)
    assertTrue(movResult.isValid)
    assertEquals("mov", movResult.extension)
    assertEquals("video/quicktime", movResult.mimeType)
    assertEquals("MOV", movResult.formatLabel)

    val mimeOnlyMov = VideoUploadValidator.inspect("media_1234", "video/quicktime", 10_000_000L)
    assertTrue(mimeOnlyMov.isValid)
    assertEquals("mov", mimeOnlyMov.extension)
    assertEquals("video/quicktime", mimeOnlyMov.mimeType)

    val invalidImage = VideoUploadValidator.inspect("poster.jpg", "image/jpeg", 2_000_000L)
    assertFalse(invalidImage.isValid)
    assertEquals("UNSUPPORTED_VIDEO_FORMAT", invalidImage.errorReason)

    val tooLarge = VideoUploadValidator.inspect(
      fileName = "ep1_4k.mov",
      mimeType = "video/quicktime",
      fileSizeBytes = VideoUploadValidator.MAX_VIDEO_BYTES + 1L,
    )
    assertFalse(tooLarge.isValid)
    assertEquals("FILE_TOO_LARGE", tooLarge.errorReason)

    val path = VideoUploadValidator.buildStoragePath(
      dramaId = "Casablanca Nights",
      seasonNumber = 2,
      episodeNumber = 5,
      extension = "mov",
      timestampMs = 1733223344L,
    )
    assertEquals("videos/casablanca_nights/s2_ep_5_1733223344.mov", path)
  }

  @Test
  fun `FirebaseStorageMediaResolver and Media3PlaybackHelper preserve MOV QuickTime and MP4 MIME types`() = runTest {
    assertEquals(
      "video/quicktime",
      FirebaseStorageMediaResolver.resolveMimeType(
        url = "https://cdn.example.com/videos/casablanca/ep1.mov?token=abc",
        storagePath = "videos/casablanca/ep1.mov",
        explicitMimeType = null,
      ),
    )

    val movEpisode = Episode(
      id = "casa_ep_1",
      dramaId = "casa",
      number = 1,
      title = LocalizedText("الحلقة 1", "الحلقة 1", "Épisode 1"),
      durationLabel = "2:30",
      isFree = true,
      storagePathPlaceholder = "videos/casa/ep_1_123.mov",
      streamUrl = "https://cdn.example.com/casa/ep_1_123.mov",
      streamMimeType = "video/quicktime",
      isPublished = true,
    )
    val resolver = FirebaseStorageMediaResolver(streamBackendBaseUrl = "")
    val resolved = resolver.resolveEpisodeStream("casa", movEpisode, isUnlocked = true).getOrThrow()
    assertEquals("video/quicktime", resolved.mimeType)
    assertFalse(resolved.isHls)

    val mediaItem = Media3PlaybackHelper.buildMediaItem(
      dramaId = "casa",
      episodeNumber = 1,
      dramaTitle = "كازابلانكا",
      episodeTitle = "الحلقة 1",
      streamSource = AuthorizedStreamSource(
        streamUrl = resolved.streamUrl,
        mimeType = resolved.mimeType,
        isHls = false,
        sourceOrigin = StreamSourceOrigin.FIREBASE_STORAGE,
      ),
    )
    assertEquals("video/quicktime", mediaItem.localConfiguration?.mimeType)
  }

  @Test
  fun `AdminDashboardViewModel supports gallery upload progress, cancel, retry, duplicate guard, and publish guard`() = runTest {
    val store = MutableStateFlow(
      listOf(
        FirestoreCatalogDrama(
          id = "atlas_secrets",
          titleDarija = "أسرار الأطلس",
          titleArabic = "أسرار الأطلس",
          titleFrench = "Secrets de l'Atlas",
          publishStatus = "published",
          episodes = emptyList(),
        )
      )
    )
    var uploadAttempts = 0
    var activeUploadCancelled = false
    var keepUploadHanging = true
    var failFirstUpload = false
    var upsertCalls = 0

    val repo = object : AdminRepository {
      override suspend fun verifyAdminClaim(forceRefresh: Boolean): Boolean = true
      override suspend fun fetchAnalytics(): Result<AdminAnalytics> = Result.success(AdminAnalytics())
      override suspend fun listAllDramas(): Result<List<Drama>> =
        Result.success(store.value.mapNotNull { DramaCatalogMapper.toDomainOrNull(it, includeUnpublished = true) })

      override suspend fun upsertDrama(drama: Drama): Result<Unit> = Result.success(Unit)
      override suspend fun setDramaPublishStatus(dramaId: String, status: DramaPublishStatus, featured: Boolean?): Result<Unit> = Result.success(Unit)
      override suspend fun deleteDrama(dramaId: String): Result<Unit> = Result.success(Unit)

      override suspend fun upsertEpisode(dramaId: String, episode: Episode): Result<Unit> {
        upsertCalls++
        store.value = store.value.map { d ->
          if (d.id != dramaId) d else {
            val dtoEp = FirestoreCatalogEpisode(
              id = episode.id,
              dramaId = dramaId,
              seasonNumber = episode.seasonNumber.toLong(),
              number = episode.number.toLong(),
              titleDarija = episode.title.darija,
              titleArabic = episode.title.arabic,
              titleFrench = episode.title.french,
              isFree = episode.isFree,
              isPublished = episode.isPublished,
              thumbnailUrl = episode.thumbnailUrl,
              streamUrl = episode.streamUrl,
              storagePath = episode.storagePathPlaceholder,
              mimeType = episode.streamMimeType,
              videoStatus = episode.videoStatus.wireValue,
              isPremiumOnly = episode.isPremiumOnly,
            )
            d.copy(episodes = (d.episodes.filterNot { it.id == episode.id } + dtoEp).sortedBy { it.number })
          }
        }
        return Result.success(Unit)
      }

      override suspend fun deleteEpisode(dramaId: String, episodeId: String): Result<Unit> = Result.success(Unit)
      override suspend fun reorderEpisodes(dramaId: String, orderedEpisodeIds: List<String>): Result<Unit> = Result.success(Unit)
      override suspend fun verifyVideoSource(dramaId: String, episodeNumber: Int, streamUrl: String?, storagePath: String?): Result<String> = Result.success("OK")

      override fun uploadMediaAsset(
        storagePath: String,
        fileUri: Uri,
        contentType: String?,
      ): Flow<MediaUploadState> {
        uploadAttempts++
        if (keepUploadHanging) {
          return callbackFlow {
            trySend(
              MediaUploadState.Uploading(
                bytesTransferred = 250_000L,
                totalBytes = 1_000_000L,
                progressFraction = 0.25f,
                fileName = "ep1.mov",
                formatLabel = "MOV",
              )
            )
            awaitClose { activeUploadCancelled = true }
          }
        }
        if (failFirstUpload) {
          failFirstUpload = false
          return flow {
            emit(MediaUploadState.Uploading(100_000L, 1_000_000L, 0.1f, "ep1.mov", "MOV"))
            emit(MediaUploadState.Failed("Network drop", fileName = "ep1.mov", canRetry = true))
          }
        }
        return flow {
          emit(MediaUploadState.Uploading(500_000L, 1_000_000L, 0.5f, "ep1.mov", "MOV"))
          emit(
            MediaUploadState.Completed(
              downloadUrl = "https://firebasestorage.googleapis.com/v0/b/drama-maghreb.appspot.com/o/ep1.mov?alt=media",
              storagePath = storagePath,
              mimeType = contentType,
              fileName = "ep1.mov",
              totalBytes = 1_000_000L,
            )
          )
        }
      }

      override suspend fun readTextPreviewFromUri(fileUri: Uri): Result<String> = Result.success("")
      override suspend fun readTextPreviewFromUrl(url: String): Result<String> = Result.success("")
      override suspend fun listUsers(): Result<List<AdminUserSummary>> = Result.success(emptyList())
      override suspend fun getUserActivity(targetUserId: String): Result<AdminUserActivity> =
        Result.success(AdminUserActivity(targetUserId, 0, 0, 0, emptyList(), emptyList()))

      override suspend fun setUserAccountStatus(targetUserId: String, accountStatus: String): Result<Unit> = Result.success(Unit)
      override suspend fun getRewardsOverview(): Result<AdminRewardsOverview> = Result.success(AdminRewardsOverview(RewardConfig(), emptyList(), emptyList()))
      override suspend fun updateRewardConfig(config: RewardConfig): Result<Unit> = Result.success(Unit)
      override suspend fun upsertPromoCampaign(campaign: PromoCampaign): Result<Unit> = Result.success(Unit)
      override suspend fun adjustUserCoins(targetUserId: String, deltaCoins: Long, reason: String): Result<Long> = Result.success(0L)
      override suspend fun getMonetizationOverview(): Result<AdminMonetizationOverview> = Result.success(AdminMonetizationOverview())
      override suspend fun updateSubscriptionPlans(plans: SubscriptionPlanConfig, activeProvider: PaymentProvider, sandboxModeEnabled: Boolean): Result<Unit> = Result.success(Unit)
      override suspend fun upsertCoinPackage(coinPackage: CoinPackage): Result<Unit> = Result.success(Unit)
      override suspend fun updateAdsConfig(adsConfig: AdsConfig): Result<Unit> = Result.success(Unit)
      override suspend fun manageUserSubscription(targetUserId: String, action: String, tier: SubscriptionTier, durationDays: Int): Result<Unit> = Result.success(Unit)
      override suspend fun processPaymentRefund(sessionId: String, reason: String): Result<Unit> = Result.success(Unit)
    }

    val vm = AdminDashboardViewModel(repo)
    val dummyUri = Uri.parse("content://media/external/video/media/42")
    var savedDownloadUrl = ""
    var savedStoragePath = ""

    // 1. Start upload -> remains Uploading; duplicate call is ignored; publish is blocked while uploading
    vm.uploadAsset(
      storagePath = "videos/atlas_secrets/ep_1_1.mov",
      fileUri = dummyUri,
      contentType = "video/quicktime",
      targetTag = "video",
      fileName = "ep1.mov",
      formatLabel = "MOV",
      onCompleted = { url, path ->
        savedDownloadUrl = url
        savedStoragePath = path
      },
    )
    assertTrue(vm.uiState.value.uploadState is MediaUploadState.Uploading)
    assertEquals(1, uploadAttempts)

    // Duplicate concurrent upload must be ignored
    vm.uploadAsset(
      storagePath = "videos/atlas_secrets/ep_1_2.mov",
      fileUri = dummyUri,
      contentType = "video/quicktime",
      targetTag = "video",
      onCompleted = { _, _ -> },
    )
    assertEquals(1, uploadAttempts)

    // Attempting to publish while upload is active or without video is blocked
    var dialogClosed = false
    vm.saveEpisode(
      dramaId = "atlas_secrets",
      episode = Episode(
        id = "atlas_secrets_ep_1",
        dramaId = "atlas_secrets",
        number = 1,
        title = LocalizedText("الحلقة 1", "الحلقة 1", "Épisode 1"),
        durationLabel = "3:00",
        isFree = true,
        storagePathPlaceholder = "",
        streamUrl = null,
        isPublished = true,
      ),
      onSuccess = { dialogClosed = true },
    )
    assertEquals(0, upsertCalls)
    assertFalse(dialogClosed)

    // 2. Cancel upload cleanly
    vm.cancelUpload()
    assertTrue(activeUploadCancelled)
    assertTrue(vm.uiState.value.uploadState is MediaUploadState.Cancelled)

    // 3. Failure followed by retry succeeds
    keepUploadHanging = false
    failFirstUpload = true
    vm.retryLastUpload()
    assertTrue(vm.uiState.value.uploadState is MediaUploadState.Failed)
    assertEquals(2, uploadAttempts)

    vm.retryLastUpload()
    assertEquals(3, uploadAttempts)
    assertTrue(vm.uiState.value.uploadState is MediaUploadState.Completed)
    assertEquals("videos/atlas_secrets/ep_1_1.mov", savedStoragePath)

    // 4. Publish once upload succeeded -> saves storagePath + streamMimeType and shows up for regular viewers
    vm.saveEpisode(
      dramaId = "atlas_secrets",
      episode = Episode(
        id = "atlas_secrets_ep_1",
        dramaId = "atlas_secrets",
        number = 1,
        title = LocalizedText("البداية", "البداية", "Ouverture"),
        durationLabel = "3:00",
        isFree = true,
        storagePathPlaceholder = savedStoragePath,
        streamUrl = savedDownloadUrl,
        streamMimeType = "video/quicktime",
        isPublished = true,
        videoStatus = VideoProcessingStatus.PENDING_VERIFICATION,
      ),
      onSuccess = { dialogClosed = true },
    )
    assertEquals(1, upsertCalls)
    assertTrue(dialogClosed)

    val viewerDrama = DramaCatalogMapper.toDomainOrNull(store.value.first(), includeUnpublished = false)!!
    assertEquals(1, viewerDrama.episodes.size)
    assertEquals("videos/atlas_secrets/ep_1_1.mov", viewerDrama.episodes.first().storagePathPlaceholder)
    assertEquals("video/quicktime", viewerDrama.episodes.first().streamMimeType)
  }
}
