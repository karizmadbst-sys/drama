package com.example

import android.net.Uri
import com.example.data.firebase.DramaCatalogMapper
import com.example.data.firebase.FirestoreCatalogDrama
import com.example.data.firebase.FirestoreCatalogEpisode
import com.example.data.firebase.FirestoreEpisodeAudioTrack
import com.example.data.media.FirebaseStorageMediaResolver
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
import com.example.domain.model.VideoProcessingStatus
import com.example.domain.repository.AdminRepository
import com.example.ui.screens.admin.AdminDashboardUiState
import com.example.ui.screens.admin.AdminDashboardViewModel
import com.example.ui.screens.admin.AdminDramaSort
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class Phase4AdminSecurityAndDataTest {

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
  fun `DramaCatalogMapper hides draft and archived dramas and unpublished episodes from regular users`() {
    val draftDto = FirestoreCatalogDrama(
      id = "secret_draft",
      titleDarija = "مشروع",
      titleArabic = "مشروع",
      titleFrench = "Projet Secret",
      publishStatus = "draft",
      episodes = listOf(
        FirestoreCatalogEpisode(id = "ep1", number = 1, isPublished = true),
        FirestoreCatalogEpisode(id = "ep2", number = 2, isPublished = false),
      ),
    )
    val archivedDto = draftDto.copy(id = "old_archive", publishStatus = "archived")
    val publishedDto = draftDto.copy(id = "live_drama", publishStatus = "published")

    // Regular user view (includeUnpublished = false)
    assertNull(DramaCatalogMapper.toDomainOrNull(draftDto, includeUnpublished = false))
    assertNull(DramaCatalogMapper.toDomainOrNull(archivedDto, includeUnpublished = false))
    val userPublished = DramaCatalogMapper.toDomainOrNull(publishedDto, includeUnpublished = false)
    assertNotNull(userPublished)
    assertEquals(1, userPublished!!.episodes.size)
    assertEquals(1, userPublished.episodes.first().number)

    // Admin view (includeUnpublished = true)
    val adminDraft = DramaCatalogMapper.toDomainOrNull(draftDto, includeUnpublished = true)
    val adminArchived = DramaCatalogMapper.toDomainOrNull(archivedDto, includeUnpublished = true)
    assertEquals(DramaPublishStatus.DRAFT, adminDraft!!.publishStatus)
    assertEquals(DramaPublishStatus.ARCHIVED, adminArchived!!.publishStatus)
    assertEquals(2, adminDraft.episodes.size)
  }

  @Test
  fun `SubtitleFileValidator inspects WEBVTT and SRT cue files accurately`() {
    val validVtt = """
      WEBVTT

      00:00:01.000 --> 00:00:04.200
      مرحبا بكم في دراما المغرب

      00:00:05.000 --> 00:00:08.000
      الحلقة الأولى
    """.trimIndent()
    val vttResult = SubtitleFileValidator.inspect(validVtt, "ep1_ary.vtt")
    assertTrue(vttResult.isValid)
    assertEquals("WEBVTT", vttResult.format)
    assertEquals(2, vttResult.cueCount)

    val validSrt = """
      1
      00:00:01,000 --> 00:00:03,500
      Bienvenue sur Drama Maghreb
    """.trimIndent()
    val srtResult = SubtitleFileValidator.inspect(validSrt, "ep1_fr.srt")
    assertTrue(srtResult.isValid)
    assertEquals("SRT", srtResult.format)
    assertEquals(1, srtResult.cueCount)

    val invalidEmpty = SubtitleFileValidator.inspect("   ", "empty.vtt")
    assertFalse(invalidEmpty.isValid)
    assertEquals("EMPTY_FILE", invalidEmpty.errorReason)

    val invalidPlainText = SubtitleFileValidator.inspect("Just plain random text without timecodes", "bad.srt")
    assertFalse(invalidPlainText.isValid)
    assertEquals("MISSING_TIMECODES", invalidPlainText.errorReason)
  }

  @Test
  fun `AdminDashboardUiState filters sorts and paginates dramas deterministically`() {
    val dramas = (1..8).map { i ->
      Drama(
        id = "drama_$i",
        title = LocalizedText("دراما $i", "دراما $i", "Drama Title ${(9 - i)}"),
        synopsis = LocalizedText("وصف", "وصف", "Synopsis"),
        category = DramaCategory.ROMANCE,
        originFormat = DramaOriginFormat.MOROCCAN_EXCLUSIVE,
        audioLanguage = LocalizedText("الدارجة", "الدارجة", "Darija"),
        releaseYear = 2020 + i,
        rating = 3.5 + (i * 0.1),
        viewsLabel = "10K",
        posterRes = R.drawable.img_poster_riad_secrets,
        bannerRes = R.drawable.img_hero_casablanca_nights,
        accentTintHex = 0xFF8F1532,
        episodes = emptyList(),
        countryOfOrigin = if (i % 2 == 0) "Morocco" else "Turkey",
        publishStatus = if (i <= 5) DramaPublishStatus.PUBLISHED else DramaPublishStatus.DRAFT,
      )
    }

    val state = AdminDashboardUiState(
      dramas = dramas,
      dramaSearchQuery = "morocco",
      dramaStatusFilter = DramaPublishStatus.PUBLISHED,
      dramaSort = AdminDramaSort.RATING,
      dramaPage = 1,
      dramaPageSize = 2,
    )

    assertEquals(2, state.filteredDramas.size)
    assertEquals("drama_4", state.filteredDramas[0].id)
    assertEquals("drama_2", state.filteredDramas[1].id)
    assertEquals(1, state.totalDramaPages)

    val pagedAll = AdminDashboardUiState(
      dramas = dramas,
      dramaSort = AdminDramaSort.TITLE,
      dramaPage = 2,
      dramaPageSize = 3,
    )
    assertEquals(3, pagedAll.totalDramaPages)
    assertEquals(3, pagedAll.pagedDramas.size)
  }

  @Test
  fun `AdminDashboardViewModel blocks admin loading when verifyAdminClaim returns false and loads when true`() = runTest {
    val nonAdminRepo = FakeAdminRepository(claimGranted = false)
    val lockedVm = AdminDashboardViewModel(nonAdminRepo)

    assertFalse(lockedVm.uiState.value.isCheckingClaim)
    assertFalse(lockedVm.uiState.value.isAdminAuthorized)
    assertEquals(listOf(true), nonAdminRepo.forceRefreshFlags)
    assertEquals(0, nonAdminRepo.analyticsFetchCount)
    assertEquals(0, nonAdminRepo.dramasFetchCount)

    // Calling loadAllAdminData directly while unauthorized remains a no-op
    lockedVm.loadAllAdminData()
    assertEquals(0, nonAdminRepo.analyticsFetchCount)

    val adminRepo = FakeAdminRepository(claimGranted = true)
    val authorizedVm = AdminDashboardViewModel(adminRepo)

    assertFalse(authorizedVm.uiState.value.isCheckingClaim)
    assertTrue(authorizedVm.uiState.value.isAdminAuthorized)
    assertEquals(listOf(true), adminRepo.forceRefreshFlags)
    assertEquals(1, adminRepo.analyticsFetchCount)
    assertEquals(1, adminRepo.dramasFetchCount)
    assertEquals(42, authorizedVm.uiState.value.analytics.totalUsers)
    assertEquals(1, authorizedVm.uiState.value.dramas.size)
  }

  @Test
  fun `audio track metadata maps from Firestore DTO to AuthorizedStreamSource`() = runTest {
    val dto = FirestoreCatalogDrama(
      id = "atlas_echo",
      titleDarija = "صدى الأطلس",
      titleArabic = "صدى الأطلس",
      titleFrench = "Écho de l'Atlas",
      publishStatus = "published",
      episodes = listOf(
        FirestoreCatalogEpisode(
          id = "atlas_echo_ep_1",
          seasonNumber = 1L,
          number = 1L,
          titleDarija = "البداية",
          isFree = true,
          isPublished = true,
          streamUrl = "https://cdn.example.com/atlas/ep01/master.m3u8",
          videoStatus = "verified_ready",
          audioTracks = listOf(
            FirestoreEpisodeAudioTrack(
              id = "aud_ary",
              languageCode = "ary",
              label = "الدارجة المغربية",
              codec = "aac",
              url = "https://cdn.example.com/atlas/ep01/aud_ary.m4a",
              defaultTrack = true,
            ),
            FirestoreEpisodeAudioTrack(
              id = "aud_fr",
              languageCode = "fr",
              label = "Français",
              codec = "aac",
              defaultTrack = false,
            ),
          ),
        ),
      ),
    )

    val drama = DramaCatalogMapper.toDomainOrNull(dto, includeUnpublished = false)!!
    val ep = drama.episodes.first()
    assertEquals(VideoProcessingStatus.VERIFIED_READY, ep.videoStatus)
    assertEquals(2, ep.audioTracks.size)
    assertEquals("ary", ep.audioTracks[0].languageCode)
    assertTrue(ep.audioTracks[0].isDefault)

    val resolver = FirebaseStorageMediaResolver(streamBackendBaseUrl = "")
    val stream = resolver.resolveEpisodeStream("atlas_echo", ep, isUnlocked = true).getOrThrow()
    assertEquals(2, stream.catalogAudioTracks.size)
    assertEquals("الدارجة المغربية", stream.catalogAudioTracks[0].label)
  }

  private class FakeAdminRepository(
    private val claimGranted: Boolean,
  ) : AdminRepository {
    val forceRefreshFlags = mutableListOf<Boolean>()
    var analyticsFetchCount = 0
    var dramasFetchCount = 0

    override suspend fun verifyAdminClaim(forceRefresh: Boolean): Boolean {
      forceRefreshFlags += forceRefresh
      return claimGranted
    }

    override suspend fun fetchAnalytics(): Result<AdminAnalytics> {
      analyticsFetchCount++
      return Result.success(AdminAnalytics(totalUsers = 42, publishedDramas = 1))
    }

    override suspend fun listAllDramas(): Result<List<Drama>> {
      dramasFetchCount++
      return Result.success(
        listOf(
          Drama(
            id = "demo_drama",
            title = LocalizedText("عنوان", "عنوان", "Titre"),
            synopsis = LocalizedText("ملخص", "ملخص", "Synopsis"),
            category = DramaCategory.THRILLER,
            originFormat = DramaOriginFormat.MOROCCAN_EXCLUSIVE,
            audioLanguage = LocalizedText("الدارجة", "الدارجة", "Darija"),
            releaseYear = 2026,
            rating = 4.9,
            viewsLabel = "1K",
            posterRes = R.drawable.img_poster_riad_secrets,
            bannerRes = R.drawable.img_hero_casablanca_nights,
            accentTintHex = 0xFF8F1532,
            episodes = emptyList(),
          )
        )
      )
    }

    override suspend fun upsertDrama(drama: Drama): Result<Unit> = Result.success(Unit)
    override suspend fun setDramaPublishStatus(dramaId: String, status: DramaPublishStatus, featured: Boolean?): Result<Unit> = Result.success(Unit)
    override suspend fun deleteDrama(dramaId: String): Result<Unit> = Result.success(Unit)
    override suspend fun upsertEpisode(dramaId: String, episode: Episode): Result<Unit> = Result.success(Unit)
    override suspend fun deleteEpisode(dramaId: String, episodeId: String): Result<Unit> = Result.success(Unit)
    override suspend fun reorderEpisodes(dramaId: String, orderedEpisodeIds: List<String>): Result<Unit> = Result.success(Unit)
    override suspend fun verifyVideoSource(dramaId: String, episodeNumber: Int, streamUrl: String?, storagePath: String?): Result<String> = Result.success("OK")
    override fun uploadMediaAsset(storagePath: String, fileUri: Uri, contentType: String?): Flow<MediaUploadState> = emptyFlow()
    override suspend fun readTextPreviewFromUri(fileUri: Uri): Result<String> = Result.success("")
    override suspend fun readTextPreviewFromUrl(url: String): Result<String> = Result.success("")
    override suspend fun listUsers(): Result<List<AdminUserSummary>> = Result.success(emptyList())
    override suspend fun getUserActivity(targetUserId: String): Result<AdminUserActivity> =
      Result.success(AdminUserActivity(targetUserId, 0, 0, 0, emptyList(), emptyList()))
    override suspend fun setUserAccountStatus(targetUserId: String, accountStatus: String): Result<Unit> = Result.success(Unit)
    override suspend fun getRewardsOverview(): Result<AdminRewardsOverview> = Result.success(AdminRewardsOverview(RewardConfig(), emptyList(), emptyList()))
    override suspend fun updateRewardConfig(config: RewardConfig): Result<Unit> = Result.success(Unit)
    override suspend fun upsertPromoCampaign(campaign: PromoCampaign): Result<Unit> = Result.success(Unit)
    override suspend fun adjustUserCoins(targetUserId: String, deltaCoins: Long, reason: String): Result<Long> = Result.success(100L)

    override suspend fun getMonetizationOverview(): Result<com.example.domain.model.AdminMonetizationOverview> =
      Result.success(com.example.domain.model.AdminMonetizationOverview())
    override suspend fun updateSubscriptionPlans(
      plans: com.example.domain.model.SubscriptionPlanConfig,
      activeProvider: com.example.domain.model.PaymentProvider,
      sandboxModeEnabled: Boolean,
    ): Result<Unit> = Result.success(Unit)
    override suspend fun upsertCoinPackage(coinPackage: com.example.domain.model.CoinPackage): Result<Unit> =
      Result.success(Unit)
    override suspend fun updateAdsConfig(adsConfig: com.example.domain.model.AdsConfig): Result<Unit> =
      Result.success(Unit)
    override suspend fun manageUserSubscription(
      targetUserId: String,
      action: String,
      tier: com.example.domain.model.SubscriptionTier,
      durationDays: Int,
    ): Result<Unit> = Result.success(Unit)
    override suspend fun processPaymentRefund(sessionId: String, reason: String): Result<Unit> =
      Result.success(Unit)
  }
}
