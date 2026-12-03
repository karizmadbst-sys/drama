package com.example

import android.net.Uri
import com.example.core.i18n.AppLanguage
import com.example.domain.model.AdFrequencyController
import com.example.domain.model.AdRewardClaimResult
import com.example.domain.model.AdminAnalytics
import com.example.domain.model.AdminMonetizationAnalytics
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
import com.example.domain.model.MonetizationConfig
import com.example.domain.model.MonetizationMapper
import com.example.domain.model.PaymentCheckoutLaunchResult
import com.example.domain.model.PaymentProvider
import com.example.domain.model.PaymentReturnDeepLink
import com.example.domain.model.PaymentSession
import com.example.domain.model.PaymentSessionKind
import com.example.domain.model.PaymentSessionStatus
import com.example.domain.model.PaymentVerificationResult
import com.example.domain.model.PromoCampaign
import com.example.domain.model.PromoClaimResult
import com.example.domain.model.RewardConfig
import com.example.domain.model.RewardTransaction
import com.example.domain.model.SubscriptionPlanConfig
import com.example.domain.model.SubscriptionStatus
import com.example.domain.model.SubscriptionTier
import com.example.domain.model.UnlockedEpisode
import com.example.domain.model.UserProfile
import com.example.domain.model.UserSubscriptionRecord
import com.example.domain.model.WatchProgress
import com.example.domain.repository.AdminRepository
import com.example.domain.repository.DramaRepository
import com.example.domain.repository.MonetizationRepository
import com.example.domain.repository.RewardsAndUnlockRepository
import com.example.domain.repository.UserLibraryRepository
import com.example.domain.repository.UserProfileRepository
import com.example.ui.screens.admin.AdminDashboardViewModel
import com.example.ui.screens.detail.DramaDetailUiState
import com.example.ui.screens.detail.DramaDetailViewModel
import com.example.ui.screens.rewards.RewardsUiState
import com.example.ui.screens.rewards.RewardsViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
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
class Phase5MonetizationAndAdsTest {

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
  fun `UserProfile isPremiumActiveAt validates tier, status, and expiration timestamp`() {
    val now = 1_750_000_000_000L
    val base = UserProfile(
      userId = "u1",
      displayName = "Salma",
      email = "salma@example.ma",
      photoUrl = null,
      preferredLanguage = AppLanguage.DARIJA,
      autoPlayNext = true,
      defaultDarijaSubtitles = true,
      rewardCoins = 50L,
    )

    assertFalse(base.isPremiumActiveAt(now))

    val activeMonthly = base.copy(
      subscriptionTier = SubscriptionTier.MONTHLY,
      subscriptionStatus = SubscriptionStatus.ACTIVE,
      subscriptionExpiresAtMs = now + 86_400_000L,
    )
    assertTrue(activeMonthly.isPremiumActiveAt(now))

    val cancelledStillValid = activeMonthly.copy(subscriptionStatus = SubscriptionStatus.CANCELLED)
    assertTrue(cancelledStillValid.isPremiumActiveAt(now))

    val expiredMonthly = activeMonthly.copy(subscriptionExpiresAtMs = now - 1_000L)
    assertFalse(expiredMonthly.isPremiumActiveAt(now))

    val refundedAnnual = activeMonthly.copy(
      subscriptionTier = SubscriptionTier.ANNUAL,
      subscriptionStatus = SubscriptionStatus.REFUNDED,
    )
    assertFalse(refundedAnnual.isPremiumActiveAt(now))
  }

  @Test
  fun `AdFrequencyController strictly bypasses all ads for Premium users and applies caps for Free users`() {
    val controller = AdFrequencyController()
    val config = AdsConfig(
      adsEnabled = true,
      preRollEnabled = true,
      interstitialEnabled = true,
      preRollFrequency = 2,
      interstitialFrequency = 3,
    )

    // Premium users NEVER see pre-roll or interstitial ads
    repeat(10) {
      assertFalse(controller.shouldShowPreRoll(isPremiumActive = true, adsConfig = config))
      assertFalse(controller.shouldShowInterstitial(isPremiumActive = true, adsConfig = config))
    }

    // Free users see pre-roll every 2 plays (1st, 3rd, ...) and interstitial every 3 switches (3rd, 6th, ...)
    assertTrue(controller.shouldShowPreRoll(isPremiumActive = false, adsConfig = config))
    assertFalse(controller.shouldShowPreRoll(isPremiumActive = false, adsConfig = config))
    assertTrue(controller.shouldShowPreRoll(isPremiumActive = false, adsConfig = config))

    assertFalse(controller.shouldShowInterstitial(isPremiumActive = false, adsConfig = config))
    assertFalse(controller.shouldShowInterstitial(isPremiumActive = false, adsConfig = config))
    assertTrue(controller.shouldShowInterstitial(isPremiumActive = false, adsConfig = config))
  }

  @Test
  fun `MonetizationMapper parsePaymentReturnUri extracts sessionId status and provider safely`() {
    val valid = MonetizationMapper.parsePaymentReturnUri(
      "dramamaghreb://payment-return?sessionId=ps_12345&status=paid&provider=cmi"
    )
    assertNotNull(valid)
    assertEquals("ps_12345", valid!!.sessionId)
    assertEquals(PaymentSessionStatus.PAID, valid.status)
    assertEquals(PaymentProvider.CMI, valid.provider)

    assertNull(MonetizationMapper.parsePaymentReturnUri("https://evil.example.com/steal?sessionId=1"))
    assertNull(MonetizationMapper.parsePaymentReturnUri("dramamaghreb://payment-return?status=paid"))
  }

  @Test
  fun `RewardsViewModel handles checkout, deep-link auto verification, promo claim, and rewarded ad claim`() = runTest {
    val profileFlow = MutableStateFlow(
      UserProfile(
        userId = "u_mon",
        displayName = "Youssef",
        email = "youssef@example.ma",
        photoUrl = null,
        preferredLanguage = AppLanguage.DARIJA,
        autoPlayNext = true,
        defaultDarijaSubtitles = true,
        rewardCoins = 20L,
      )
    )
    val monetizationRepo = FakeMonetizationRepository(profileFlow)
    val deepLinks = MutableSharedFlow<PaymentReturnDeepLink>(extraBufferCapacity = 2)

    val vm = RewardsViewModel(
      userProfileRepository = FakeProfileRepo(profileFlow),
      rewardsAndUnlockRepository = FakeRewardsRepo(),
      monetizationRepository = monetizationRepo,
      paymentReturnEvents = deepLinks,
      userId = "u_mon",
    )

    val collectJob = backgroundScope.launch { vm.uiState.collect { } }
    vm.uiState.first { it is RewardsUiState.Ready }

    var launchedUrl: String? = null
    val starterPack = MonetizationMapper.defaultCoinPackages.first()
    vm.startCoinPackageCheckout(starterPack) { launchedUrl = it }
    assertEquals("https://checkout.dramamaghreb.example/pay/ps_demo", launchedUrl)

    // Simulate returning from Chrome Custom Tabs via deep link
    deepLinks.emit(PaymentReturnDeepLink("ps_demo", PaymentSessionStatus.PAID, PaymentProvider.PAYZONE))
    assertTrue(monetizationRepo.verifiedSessionIds.contains("ps_demo"))
    val afterPay = vm.uiState.first { it is RewardsUiState.Ready && it.rewardCoins == 130L } as RewardsUiState.Ready
    assertEquals("PAYMENT_VERIFIED", afterPay.monetizationStatusTag)

    vm.claimPromoCode("RAMADAN2026")
    val afterPromo = vm.uiState.first { it is RewardsUiState.Ready && it.rewardCoins == 180L } as RewardsUiState.Ready
    assertEquals(50L, afterPromo.lastPromoBonusAmount)

    vm.claimRewardedAdBonus("ad_nonce_1", "ca-app-pub-3940256099942544/5224354917")
    val afterAd = vm.uiState.first { it is RewardsUiState.Ready && it.rewardCoins == 195L } as RewardsUiState.Ready
    assertEquals(15L, afterAd.lastAdRewardAmount)

    collectJob.cancel()
  }

  @Test
  fun `AdminDashboardViewModel loads monetization overview and executes plan updates and refunds`() = runTest {
    val adminRepo = FakePhase5AdminRepository()
    val vm = AdminDashboardViewModel(adminRepo)

    assertEquals(1250.0, vm.uiState.value.monetizationOverview.analytics.grossMad, 0.01)
    assertEquals(1100.0, vm.uiState.value.monetizationOverview.analytics.netMad, 0.01)

    vm.saveSubscriptionPlans(
      plans = SubscriptionPlanConfig(monthlyPriceMad = 45.0, annualPriceMad = 399.0),
      activeProvider = PaymentProvider.CMI,
      sandboxModeEnabled = false,
    )
    assertEquals(PaymentProvider.CMI, adminRepo.lastUpdatedProvider)

    vm.refundPaymentSession("ps_paid_1", "Customer request")
    assertEquals("ps_paid_1", adminRepo.lastRefundedSessionId)
  }

  @Test
  fun `DramaDetailViewModel surfaces isPremiumActive from UserProfile`() = runTest {
    val profileFlow = MutableStateFlow(
      UserProfile(
        userId = "u_detail",
        displayName = "Kenza",
        email = "kenza@example.ma",
        photoUrl = null,
        preferredLanguage = AppLanguage.FRENCH,
        autoPlayNext = true,
        defaultDarijaSubtitles = true,
        rewardCoins = 10L,
        subscriptionTier = SubscriptionTier.ANNUAL,
        subscriptionStatus = SubscriptionStatus.ACTIVE,
        subscriptionExpiresAtMs = System.currentTimeMillis() + 100_000_000L,
      )
    )
    val vm = DramaDetailViewModel(
      dramaId = "riad_secrets",
      dramaRepository = FakeSingleDramaRepo(),
      libraryRepository = FakeEmptyLibraryRepo(),
      userProfileRepository = FakeProfileRepo(profileFlow),
      rewardsAndUnlockRepository = FakeRewardsRepo(),
    )

    val state = vm.uiState.first { it is DramaDetailUiState.Ready } as DramaDetailUiState.Ready
    assertTrue(state.isPremiumActive)
    assertTrue(state.drama.episodes.first().isPremiumOnly)
  }

  @Test
  fun `AdminDashboardViewModel saves AdMob interstitial settings and excludes REWARDS tab`() = runTest {
    val adminRepo = FakePhase5AdminRepository()
    val vm = AdminDashboardViewModel(adminRepo)

    assertFalse(com.example.ui.screens.admin.AdminTab.entries.any { it.name == "REWARDS" })

    val updatedAds = AdsConfig(
      adsEnabled = true,
      preRollEnabled = true,
      interstitialEnabled = true,
      rewardedEnabled = false,
      preRollFrequency = 1,
      interstitialFrequency = 1,
      adMobInterstitialUnitId = "ca-app-pub-3940256099942544/1033173712",
    )
    vm.saveAdsConfig(updatedAds)
    assertEquals(updatedAds, adminRepo.lastSavedAdsConfig)
  }

  @Test
  fun `VideoPlayerViewModel holds playback behind pre-episode ad gate until onPreEpisodeAdCompleted fires`() = runTest {
    val context = androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>()
    val profileFlow = MutableStateFlow(
      UserProfile(
        userId = "u_free",
        displayName = "Amine",
        email = "amine@example.ma",
        photoUrl = null,
        preferredLanguage = AppLanguage.DARIJA,
        autoPlayNext = true,
        defaultDarijaSubtitles = true,
        rewardCoins = 0L,
      )
    )
    val prefsRepo = object : com.example.domain.repository.UserPreferencesRepository {
      override fun observePreferences() = flowOf(com.example.domain.model.UserPreferences())
      override suspend fun setLanguage(language: AppLanguage) {}
      override suspend fun setAutoPlayNext(enabled: Boolean) {}
      override suspend fun setDefaultDarijaSubtitles(enabled: Boolean) {}
    }
    val mediaRepo = object : com.example.domain.repository.MediaAuthorizationRepository {
      override suspend fun resolveEpisodeStream(dramaId: String, episode: Episode, isUnlocked: Boolean) =
        Result.success(
          com.example.domain.model.AuthorizedStreamSource(
            streamUrl = "https://cdn.example.com/free_ep_1.mp4",
            mimeType = "video/mp4",
            isHls = false,
            subtitles = emptyList(),
            sourceOrigin = com.example.domain.model.StreamSourceOrigin.REMOTE_CATALOG,
          )
        )
    }

    val store = androidx.lifecycle.ViewModelStore()
    try {
      val factory = com.example.player.VideoPlayerViewModel.Factory(
        appContext = context,
        dramaId = "riad_secrets",
        initialEpisodeNumber = 1,
        language = AppLanguage.DARIJA,
        dramaRepository = FakeSingleDramaRepo(),
        libraryRepository = FakeEmptyLibraryRepo(),
        userProfileRepository = FakeProfileRepo(profileFlow),
        userPreferencesRepository = prefsRepo,
        mediaAuthorizationRepository = mediaRepo,
        rewardsAndUnlockRepository = FakeRewardsRepo(),
      )
      val vm = androidx.lifecycle.ViewModelProvider(store, factory)[com.example.player.VideoPlayerViewModel::class.java]

      assertTrue(vm.uiState.value.isWaitingForPreEpisodeAd)
      vm.onPreEpisodeAdCompleted("riad_secrets_ep_1")
      assertFalse(vm.uiState.value.isWaitingForPreEpisodeAd)
    } finally {
      store.clear()
    }
  }

  @Test
  fun `DramaMaghrebAdsManager invokes onComplete safely when ads disabled or activity unavailable`() {
    val context = androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>()
    val adsManager = com.example.ads.DramaMaghrebAdsManager(context)
    var completed = false
    var shown = true
    adsManager.maybeShowEpisodeAd(
      activity = null,
      adsConfig = AdsConfig(adsEnabled = true, preRollEnabled = true, preRollFrequency = 1),
    ) { adDisplayed ->
      completed = true
      shown = adDisplayed
    }
    assertTrue(completed)
    assertFalse(shown)
  }

  private class FakeProfileRepo(
    private val flow: MutableStateFlow<UserProfile>,
  ) : UserProfileRepository {
    override fun observeUserProfile(): Flow<UserProfile?> = flow
    override suspend fun ensureProfileInitialized(defaultLanguage: AppLanguage): Result<Unit> = Result.success(Unit)
  }

  private class FakeRewardsRepo : RewardsAndUnlockRepository {
    override fun observeRewardTransactions(): Flow<List<RewardTransaction>> = flowOf(emptyList())
    override suspend fun unlockEpisodeWithCoins(dramaId: String, episodeNumber: Int): Result<UnlockedEpisode> =
      Result.success(UnlockedEpisode("${dramaId}_ep_$episodeNumber", dramaId, episodeNumber, "coins", 25L, 1L))
    override suspend fun claimDailyCheckIn(): Result<Long> = Result.success(15L)
  }

  private class FakeMonetizationRepository(
    private val profileFlow: MutableStateFlow<UserProfile>,
  ) : MonetizationRepository {
    val verifiedSessionIds = mutableListOf<String>()

    override fun observeMonetizationConfig(): Flow<MonetizationConfig> = flowOf(MonetizationConfig())
    override fun observeCoinPackages(): Flow<List<CoinPackage>> = flowOf(MonetizationMapper.defaultCoinPackages)
    override fun observeSubscriptionHistory(): Flow<List<UserSubscriptionRecord>> = flowOf(emptyList())
    override fun observePaymentSessions(): Flow<List<PaymentSession>> = flowOf(emptyList())

    override suspend fun createCheckoutSession(
      kind: PaymentSessionKind,
      itemId: String,
      provider: PaymentProvider,
      idempotencyKey: String,
    ): Result<PaymentCheckoutLaunchResult> = Result.success(
      PaymentCheckoutLaunchResult(
        sessionId = "ps_demo",
        provider = provider,
        status = PaymentSessionStatus.PENDING,
        amountMad = 19.0,
        currency = "MAD",
        checkoutUrl = "https://checkout.dramamaghreb.example/pay/ps_demo",
        returnDeepLink = "dramamaghreb://payment-return?sessionId=ps_demo&status=paid&provider=${provider.wireValue}",
        isSandbox = true,
      )
    )

    override suspend fun verifyPaymentSession(sessionId: String): Result<PaymentVerificationResult> {
      verifiedSessionIds.add(sessionId)
      val nextCoins = profileFlow.value.rewardCoins + 110L
      profileFlow.value = profileFlow.value.copy(rewardCoins = nextCoins)
      return Result.success(
        PaymentVerificationResult(
          sessionId = sessionId,
          alreadyProcessed = false,
          status = PaymentSessionStatus.PAID,
          rewardCoins = nextCoins,
          subscriptionTier = profileFlow.value.subscriptionTier,
          subscriptionStatus = profileFlow.value.subscriptionStatus,
          subscriptionExpiresAtMs = profileFlow.value.subscriptionExpiresAtMs,
        )
      )
    }

    override suspend fun refreshSubscriptionStatus(): Result<Unit> = Result.success(Unit)
    override suspend fun manageSubscription(action: String): Result<Unit> = Result.success(Unit)

    override suspend fun claimPromoCode(code: String): Result<PromoClaimResult> {
      val nextCoins = profileFlow.value.rewardCoins + 50L
      profileFlow.value = profileFlow.value.copy(rewardCoins = nextCoins)
      return Result.success(PromoClaimResult(code = code, bonusCoins = 50L, rewardCoins = nextCoins))
    }

    override suspend fun claimRewardedAdBonus(claimNonce: String, adUnitId: String): Result<AdRewardClaimResult> {
      val nextCoins = profileFlow.value.rewardCoins + 15L
      profileFlow.value = profileFlow.value.copy(rewardCoins = nextCoins)
      return Result.success(AdRewardClaimResult(rewardCoins = 15L, newBalance = nextCoins, remainingToday = 4))
    }
  }

  private class FakeSingleDramaRepo : DramaRepository {
    private val drama = Drama(
      id = "riad_secrets",
      title = LocalizedText("أسرار الرياض", "أسرار الرياض", "Secrets du Riad"),
      synopsis = LocalizedText("ملخص", "ملخص", "Synopsis"),
      category = DramaCategory.ROMANCE,
      originFormat = DramaOriginFormat.MOROCCAN_EXCLUSIVE,
      audioLanguage = LocalizedText("الدارجة", "الدارجة", "Darija"),
      releaseYear = 2026,
      rating = 4.9,
      viewsLabel = "100K",
      posterRes = R.drawable.img_poster_riad_secrets,
      bannerRes = R.drawable.img_hero_casablanca_nights,
      accentTintHex = 0xFF8F1532,
      episodes = listOf(
        Episode(
          id = "riad_secrets_ep_1",
          dramaId = "riad_secrets",
          number = 1,
          title = LocalizedText("الحلقة 1", "الحلقة 1", "Épisode 1"),
          durationLabel = "2:00",
          isFree = false,
          storagePathPlaceholder = "",
          isPremiumOnly = true,
        )
      ),
    )

    override fun observeAllDramas(): Flow<List<Drama>> = flowOf(listOf(drama))
    override fun observeDramaById(dramaId: String): Flow<Drama?> = flowOf(drama)
    override fun observeFeaturedDramas(): Flow<List<Drama>> = flowOf(emptyList())
    override fun observeTrendingDramas(): Flow<List<Drama>> = flowOf(emptyList())
    override fun observeMoroccanExclusives(): Flow<List<Drama>> = flowOf(emptyList())
    override fun observeInternationalDarijaDramas(): Flow<List<Drama>> = flowOf(emptyList())
    override fun observeMostPopularDramas(): Flow<List<Drama>> = flowOf(emptyList())
    override fun observeRecentEpisodes() = flowOf(emptyList<com.example.domain.model.RecentEpisodeItem>())
    override fun observeDramasByCategory(category: DramaCategory): Flow<List<Drama>> = flowOf(emptyList())
  }

  private class FakeEmptyLibraryRepo : UserLibraryRepository {
    override fun observeFavoriteIds(): Flow<Set<String>> = flowOf(emptySet())
    override fun observeWatchProgress(): Flow<List<WatchProgress>> = flowOf(emptyList())
    override suspend fun toggleFavorite(dramaId: String): Result<Unit> = Result.success(Unit)
    override suspend fun recordPreviewProgress(dramaId: String, episodeNumber: Int): Result<Unit> = Result.success(Unit)
  }

  private class FakePhase5AdminRepository : AdminRepository {
    var lastUpdatedProvider: PaymentProvider? = null
    var lastRefundedSessionId: String? = null
    var lastSavedAdsConfig: AdsConfig? = null

    override suspend fun verifyAdminClaim(forceRefresh: Boolean): Boolean = true
    override suspend fun fetchAnalytics(): Result<AdminAnalytics> = Result.success(AdminAnalytics())
    override suspend fun listAllDramas(): Result<List<Drama>> = Result.success(emptyList())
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

    override suspend fun getMonetizationOverview(): Result<AdminMonetizationOverview> = Result.success(
      AdminMonetizationOverview(
        analytics = AdminMonetizationAnalytics(
          grossMad = 1250.0,
          refundedMad = 150.0,
          netMad = 1100.0,
          activeMonthlySubscribers = 8,
          activeAnnualSubscribers = 2,
        )
      )
    )

    override suspend fun updateSubscriptionPlans(
      plans: SubscriptionPlanConfig,
      activeProvider: PaymentProvider,
      sandboxModeEnabled: Boolean,
    ): Result<Unit> {
      lastUpdatedProvider = activeProvider
      return Result.success(Unit)
    }

    override suspend fun upsertCoinPackage(coinPackage: CoinPackage): Result<Unit> = Result.success(Unit)
    override suspend fun updateAdsConfig(adsConfig: AdsConfig): Result<Unit> {
      lastSavedAdsConfig = adsConfig
      return Result.success(Unit)
    }
    override suspend fun manageUserSubscription(targetUserId: String, action: String, tier: SubscriptionTier, durationDays: Int): Result<Unit> = Result.success(Unit)
    override suspend fun processPaymentRefund(sessionId: String, reason: String): Result<Unit> {
      lastRefundedSessionId = sessionId
      return Result.success(Unit)
    }
  }
}
