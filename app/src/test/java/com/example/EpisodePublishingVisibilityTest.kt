package com.example

import android.net.Uri
import com.example.core.i18n.AppLanguage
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
import com.example.domain.model.CoinPackage
import com.example.domain.model.Drama
import com.example.domain.model.DramaCategory
import com.example.domain.model.DramaOriginFormat
import com.example.domain.model.DramaPublishStatus
import com.example.domain.model.Episode
import com.example.domain.model.LocalizedText
import com.example.domain.model.MediaUploadState
import com.example.domain.model.PaymentProvider
import com.example.domain.model.PromoCampaign
import com.example.domain.model.RecentEpisodeItem
import com.example.domain.model.RewardConfig
import com.example.domain.model.RewardTransaction
import com.example.domain.model.SubscriptionPlanConfig
import com.example.domain.model.SubscriptionTier
import com.example.domain.model.UnlockedEpisode
import com.example.domain.model.UserProfile
import com.example.domain.model.VideoProcessingStatus
import com.example.domain.model.WatchProgress
import com.example.domain.repository.AdminRepository
import com.example.domain.repository.DramaRepository
import com.example.domain.repository.RewardsAndUnlockRepository
import com.example.domain.repository.UserLibraryRepository
import com.example.domain.repository.UserProfileRepository
import com.example.ui.screens.admin.AdminDashboardViewModel
import com.example.ui.screens.detail.DramaDetailUiState
import com.example.ui.screens.detail.DramaDetailViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class EpisodePublishingVisibilityTest {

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
  fun `DramaCatalogMapper orders published episodes from 1 onward, preserves paid flags, and applies poster fallback thumbnail`() {
    val dto = FirestoreCatalogDrama(
      id = "marrakech_dawn",
      titleDarija = "فجر مراكش",
      titleArabic = "",
      titleFrench = "",
      publishStatus = "published",
      posterUrl = "https://cdn.example.com/marrakech/poster.jpg",
      freeEpisodeCount = 3L,
      episodes = listOf(
        FirestoreCatalogEpisode(
          id = "marrakech_dawn_ep_3",
          dramaId = "",
          seasonNumber = 1L,
          number = 3L,
          titleDarija = "الحلقة الثالثة",
          isFree = false,
          isPremiumOnly = true,
          isPublished = true,
          streamUrl = "https://cdn.example.com/marrakech/ep3.m3u8",
        ),
        FirestoreCatalogEpisode(
          id = "marrakech_dawn_ep_2",
          dramaId = "marrakech_dawn",
          seasonNumber = 1L,
          number = 2L,
          titleDarija = "مسودة",
          isFree = true,
          isPublished = false, // draft: hidden from regular users
        ),
        FirestoreCatalogEpisode(
          id = "marrakech_dawn_ep_1",
          dramaId = "marrakech_dawn",
          seasonNumber = 1L,
          number = 1L,
          titleFrench = "Chapitre 1",
          isFree = false, // explicitly paid despite drama.freeEpisodeCount == 3
          isPremiumOnly = false,
          isPublished = true,
          streamUrl = "https://cdn.example.com/marrakech/ep1.mp4",
        ),
      ),
    )

    val userDrama = DramaCatalogMapper.toDomainOrNull(dto, includeUnpublished = false)
    assertNotNull(userDrama)
    val episodes = userDrama!!.episodes
    assertEquals(2, episodes.size)
    assertEquals(listOf(1, 3), episodes.map { it.number })
    assertEquals("marrakech_dawn", episodes[0].dramaId)
    assertEquals("marrakech_dawn", episodes[1].dramaId)
    assertTrue(episodes[0].isFree)
    assertFalse(episodes[1].isPremiumOnly)
    assertTrue(episodes[1].isFree)
    assertEquals(0L, episodes[0].unlockCostCoins)
    assertEquals("https://cdn.example.com/marrakech/poster.jpg", episodes[0].thumbnailUrl)
    assertEquals("Chapitre 1", episodes[0].title.darija)
    assertEquals("Chapitre 1", episodes[0].title.arabic)
    assertEquals("فجر مراكش", userDrama.title.arabic)

    val adminDrama = DramaCatalogMapper.toDomainOrNull(dto, includeUnpublished = true)!!
    assertEquals(listOf(1, 2, 3), adminDrama.episodes.map { it.number })
  }

  @Test
  fun `DramaCatalogMapper handles published drama with only draft episodes without falling back to demo data`() {
    val dto = FirestoreCatalogDrama(
      id = "casa_noir",
      titleDarija = "كازا نوار",
      titleArabic = "كازا نوار",
      titleFrench = "Casa Noir",
      publishStatus = "published",
      episodes = listOf(
        FirestoreCatalogEpisode(
          id = "casa_noir_ep_1",
          dramaId = "casa_noir",
          number = 1L,
          isPublished = false,
          streamUrl = "https://cdn.example.com/casa/ep1.mp4",
        )
      ),
    )

    val userDrama = DramaCatalogMapper.toDomainOrNull(dto, includeUnpublished = false)!!
    assertTrue(userDrama.episodes.isEmpty())
    assertEquals(0, userDrama.episodeCount)
  }

  @Test
  fun `DramaDetailViewModel updates reactively when admin publishes an episode and unlocks resolve correctly`() = runTest {
    val catalogFlow = MutableStateFlow(
      listOf(
        FirestoreCatalogDrama(
          id = "fes_chronicles",
          titleDarija = "حكايات فاس",
          titleArabic = "حكايات فاس",
          titleFrench = "Chroniques de Fès",
          publishStatus = "published",
          episodes = listOf(
            FirestoreCatalogEpisode(
              id = "fes_chronicles_ep_1",
              dramaId = "fes_chronicles",
              number = 1L,
              isFree = true,
              isPublished = false,
              streamUrl = "https://cdn.example.com/fes/ep1.m3u8",
              videoStatus = "verified_ready",
            )
          ),
        )
      )
    )

    val unlockedFlow = MutableStateFlow(emptySet<String>())
    val fakeDramaRepo = object : DramaRepository {
      override fun observeAllDramas(): Flow<List<Drama>> = catalogFlow.map { list ->
        list.mapNotNull { DramaCatalogMapper.toDomainOrNull(it, includeUnpublished = false) }
      }
      override fun observeDramaById(dramaId: String): Flow<Drama?> =
        observeAllDramas().map { dramas -> dramas.firstOrNull { it.id == dramaId } }
      override fun observeFeaturedDramas(): Flow<List<Drama>> = flowOf(emptyList())
      override fun observeTrendingDramas(): Flow<List<Drama>> = flowOf(emptyList())
      override fun observeMoroccanExclusives(): Flow<List<Drama>> = flowOf(emptyList())
      override fun observeInternationalDarijaDramas(): Flow<List<Drama>> = flowOf(emptyList())
      override fun observeMostPopularDramas(): Flow<List<Drama>> = flowOf(emptyList())
      override fun observeRecentEpisodes(): Flow<List<RecentEpisodeItem>> = flowOf(emptyList())
      override fun observeDramasByCategory(category: DramaCategory): Flow<List<Drama>> = flowOf(emptyList())
    }

    val fakeLibraryRepo = object : UserLibraryRepository {
      override fun observeFavoriteIds(): Flow<Set<String>> = flowOf(emptySet())
      override fun observeWatchProgress(): Flow<List<WatchProgress>> = flowOf(emptyList())
      override fun observeUnlockedEpisodeIds(): Flow<Set<String>> = unlockedFlow
      override suspend fun toggleFavorite(dramaId: String): Result<Unit> = Result.success(Unit)
      override suspend fun recordPreviewProgress(dramaId: String, episodeNumber: Int): Result<Unit> = Result.success(Unit)
    }

    val fakeProfileRepo = object : UserProfileRepository {
      override fun observeUserProfile(): Flow<UserProfile?> = flowOf(
        UserProfile(
          userId = "u1",
          displayName = "Test",
          email = "test@dramamaghreb.ma",
          photoUrl = null,
          preferredLanguage = AppLanguage.DARIJA,
          autoPlayNext = true,
          defaultDarijaSubtitles = true,
          rewardCoins = 100L,
        )
      )
      override suspend fun ensureProfileInitialized(defaultLanguage: AppLanguage): Result<Unit> = Result.success(Unit)
    }

    val fakeRewardsRepo = object : RewardsAndUnlockRepository {
      override fun observeRewardTransactions(): Flow<List<RewardTransaction>> = flowOf(emptyList())
      override suspend fun unlockEpisodeWithCoins(dramaId: String, episodeNumber: Int): Result<UnlockedEpisode> =
        Result.success(UnlockedEpisode("${dramaId}_ep_$episodeNumber", dramaId, episodeNumber, "reward_coins", 25L, 1L))
      override suspend fun claimDailyCheckIn(): Result<Long> = Result.success(15L)
    }

    val vm = DramaDetailViewModel(
      dramaId = "fes_chronicles",
      dramaRepository = fakeDramaRepo,
      libraryRepository = fakeLibraryRepo,
      userProfileRepository = fakeProfileRepo,
      rewardsAndUnlockRepository = fakeRewardsRepo,
    )

    val collected = mutableListOf<DramaDetailUiState>()
    val job = backgroundScope.launch(testDispatcher) {
      vm.uiState.collect { collected.add(it) }
    }

    val initialReady = collected.last() as DramaDetailUiState.Ready
    assertEquals(0, initialReady.drama.episodes.size)

    // Admin publishes episode 1 and adds episode 2 (paid)
    catalogFlow.value = listOf(
      catalogFlow.value.first().copy(
        episodes = listOf(
          FirestoreCatalogEpisode(
            id = "fes_chronicles_ep_1",
            dramaId = "fes_chronicles",
            number = 1L,
            isFree = true,
            isPublished = true,
            streamUrl = "https://cdn.example.com/fes/ep1.m3u8",
            videoStatus = "verified_ready",
          ),
          FirestoreCatalogEpisode(
            id = "fes_chronicles_s2_ep_2",
            dramaId = "fes_chronicles",
            seasonNumber = 2L,
            number = 2L,
            isFree = false,
            isPublished = true,
            streamUrl = "https://cdn.example.com/fes/s2_ep2.mp4",
            videoStatus = "verified_ready",
          ),
        )
      )
    )

    val updatedReady = collected.last() as DramaDetailUiState.Ready
    assertEquals(2, updatedReady.drama.episodes.size)
    assertEquals(listOf(1, 2), updatedReady.drama.episodes.map { it.number })

    // All published episodes are 100% free for every viewer
    val secondEp = updatedReady.drama.episodes[1]
    assertTrue(secondEp.isUnlockedBy(unlockedIds = emptySet(), isPremiumActive = false))
    assertTrue(secondEp.isFree)
    assertFalse(secondEp.isPremiumOnly)

    // Verify Media3 stream resolver resolves the newly published episode
    val resolver = FirebaseStorageMediaResolver(streamBackendBaseUrl = "")
    val stream = resolver.resolveEpisodeStream("fes_chronicles", updatedReady.drama.episodes[0], isUnlocked = true).getOrThrow()
    assertEquals("https://cdn.example.com/fes/ep1.m3u8", stream.streamUrl)
    assertTrue(stream.isHls)

    job.cancel()
  }

  @Test
  fun `AdminDashboardViewModel draft, publish, unpublish, and delete episode workflow updates viewer catalog immediately`() = runTest {
    val store = MutableStateFlow(
      listOf(
        FirestoreCatalogDrama(
          id = "tangier_nights",
          titleDarija = "ليالي طنجة",
          titleArabic = "ليالي طنجة",
          titleFrench = "Nuits de Tanger",
          publishStatus = "published",
          episodes = emptyList(),
        )
      )
    )

    val adminRepo = object : AdminRepository {
      override suspend fun verifyAdminClaim(forceRefresh: Boolean): Boolean = true
      override suspend fun fetchAnalytics(): Result<AdminAnalytics> = Result.success(AdminAnalytics())
      override suspend fun listAllDramas(): Result<List<Drama>> = Result.success(
        store.value.mapNotNull { DramaCatalogMapper.toDomainOrNull(it, includeUnpublished = true) }
      )
      override suspend fun upsertDrama(drama: Drama): Result<Unit> = Result.success(Unit)
      override suspend fun setDramaPublishStatus(dramaId: String, status: DramaPublishStatus, featured: Boolean?): Result<Unit> = Result.success(Unit)
      override suspend fun deleteDrama(dramaId: String): Result<Unit> = Result.success(Unit)

      override suspend fun upsertEpisode(dramaId: String, episode: Episode): Result<Unit> {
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
              videoStatus = episode.videoStatus.wireValue,
              isPremiumOnly = episode.isPremiumOnly,
            )
            val next = (d.episodes.filterNot { it.id == episode.id } + dtoEp).sortedBy { it.number }
            d.copy(episodes = next)
          }
        }
        return Result.success(Unit)
      }

      override suspend fun deleteEpisode(dramaId: String, episodeId: String): Result<Unit> {
        store.value = store.value.map { d ->
          if (d.id != dramaId) d else d.copy(episodes = d.episodes.filterNot { it.id == episodeId })
        }
        return Result.success(Unit)
      }

      override suspend fun reorderEpisodes(dramaId: String, orderedEpisodeIds: List<String>): Result<Unit> = Result.success(Unit)
      override suspend fun verifyVideoSource(dramaId: String, episodeNumber: Int, streamUrl: String?, storagePath: String?): Result<String> = Result.success("OK")
      override fun uploadMediaAsset(storagePath: String, fileUri: Uri, contentType: String?): Flow<MediaUploadState> = kotlinx.coroutines.flow.emptyFlow()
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

    val adminVm = AdminDashboardViewModel(adminRepo)
    assertEquals("tangier_nights", adminVm.uiState.value.selectedDramaForEpisodes?.id)

    val draftEpisode = Episode(
      id = "tangier_nights_ep_1",
      dramaId = "tangier_nights",
      number = 1,
      title = LocalizedText("البداية", "البداية", "Ouverture"),
      durationLabel = "2:20",
      isFree = true,
      storagePathPlaceholder = "videos/tangier_nights/ep_1.mp4",
      thumbnailUrl = "https://cdn.example.com/tangier/ep1.jpg",
      streamUrl = "https://cdn.example.com/tangier/ep1.m3u8",
      isPublished = false,
      videoStatus = VideoProcessingStatus.PENDING_VERIFICATION,
    )

    // 1. Save as draft -> visible in admin, hidden from viewer
    adminVm.saveEpisode("tangier_nights", draftEpisode)
    assertEquals(1, adminVm.uiState.value.selectedDramaForEpisodes?.episodes?.size)
    assertEquals(false, adminVm.uiState.value.selectedDramaForEpisodes?.episodes?.first()?.isPublished)
    assertEquals(0, DramaCatalogMapper.toDomainOrNull(store.value.first(), includeUnpublished = false)!!.episodes.size)

    // 2. Toggle publish -> immediately visible in viewer catalog
    adminVm.toggleEpisodePublished("tangier_nights", adminVm.uiState.value.selectedDramaForEpisodes!!.episodes.first())
    assertEquals(true, adminVm.uiState.value.selectedDramaForEpisodes?.episodes?.first()?.isPublished)
    val viewerPublished = DramaCatalogMapper.toDomainOrNull(store.value.first(), includeUnpublished = false)!!
    assertEquals(1, viewerPublished.episodes.size)
    assertEquals("tangier_nights_ep_1", viewerPublished.episodes.first().id)

    // 3. Toggle unpublish -> hidden from viewer again while staying in admin
    adminVm.toggleEpisodePublished("tangier_nights", adminVm.uiState.value.selectedDramaForEpisodes!!.episodes.first())
    assertEquals(false, adminVm.uiState.value.selectedDramaForEpisodes?.episodes?.first()?.isPublished)
    assertEquals(0, DramaCatalogMapper.toDomainOrNull(store.value.first(), includeUnpublished = false)!!.episodes.size)

    // 4. Delete episode -> removed from both admin and store
    adminVm.deleteEpisode("tangier_nights", "tangier_nights_ep_1")
    assertEquals(0, adminVm.uiState.value.selectedDramaForEpisodes?.episodes?.size)
    assertEquals(0, store.value.first().episodes.size)
  }
}
