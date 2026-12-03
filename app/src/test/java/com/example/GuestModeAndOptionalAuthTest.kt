package com.example

import android.content.Context
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.lifecycle.ViewModelStore
import androidx.test.core.app.ApplicationProvider
import com.example.core.i18n.AppLanguage
import com.example.core.i18n.FrenchStrings
import com.example.core.i18n.LocalAppStrings
import com.example.data.guest.GuestUserProfileRepository
import com.example.data.guest.LocalGuestLibraryRepository
import com.example.data.media.FirebaseStorageMediaResolver
import com.example.di.AppContainer
import com.example.domain.model.AuthState
import com.example.domain.model.BackendReadinessItem
import com.example.domain.model.Drama
import com.example.domain.model.DramaCategory
import com.example.domain.model.DramaOriginFormat
import com.example.domain.model.Episode
import com.example.domain.model.EpisodeProgress
import com.example.domain.model.GuestLibrarySnapshot
import com.example.domain.model.IntegrationStage
import com.example.domain.model.LocalizedText
import com.example.domain.model.StreamSourceOrigin
import com.example.domain.model.UserPreferences
import com.example.domain.model.UserProfile
import com.example.domain.model.WatchProgress
import com.example.domain.repository.AuthRepository
import com.example.domain.repository.DramaRepository
import com.example.domain.repository.UserLibraryRepository
import com.example.domain.repository.UserPreferencesRepository
import com.example.domain.repository.UserProfileRepository
import com.example.ui.screens.profile.GuestMergeStatus
import com.example.ui.screens.profile.ProfileScreen
import com.example.ui.screens.profile.ProfileViewModel
import com.example.ui.theme.DramaMaghrebTheme
import com.google.firebase.Firebase
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseOptions
import com.google.firebase.auth.auth
import java.io.File
import java.util.UUID
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class GuestModeAndOptionalAuthTest {

  @get:Rule
  val composeTestRule = createComposeRule()

  private val testDispatcher = UnconfinedTestDispatcher()
  private val tempDirs = mutableListOf<File>()

  @Before
  fun setUp() {
    Dispatchers.setMain(testDispatcher)
    val context = ApplicationProvider.getApplicationContext<Context>()
    if (FirebaseApp.getApps(context).isEmpty()) {
      FirebaseApp.initializeApp(
        context,
        FirebaseOptions.Builder()
          .setApplicationId("1:123456789012:android:abcdef123456")
          .setApiKey("AIzaSyTestApiKeyForRobolectric000000")
          .setProjectId("drama-maghreb-test")
          .build(),
      )
    }
    Firebase.auth.signOut()
  }

  @After
  fun tearDown() {
    Dispatchers.resetMain()
    tempDirs.forEach { it.deleteRecursively() }
    tempDirs.clear()
  }

  private fun newTempDataStoreFile(): File {
    val dir = File(System.getProperty("java.io.tmpdir"), "dm_guest_${UUID.randomUUID()}")
    dir.mkdirs()
    tempDirs += dir
    return File(dir, "guest_library.preferences_pb")
  }

  @Test
  fun `AppContainer creates Guest session by default without requiring login`() = runTest {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val container = AppContainer(context)

    val guestSession = container.createSessionContainer(userId = null)
    assertTrue(guestSession.isGuest)
    assertNull(guestSession.userId)
    assertTrue(guestSession.userLibraryRepository is LocalGuestLibraryRepository)
    assertTrue(guestSession.userProfileRepository is GuestUserProfileRepository)
    assertNull(guestSession.userProfileRepository.observeUserProfile().first())
    assertTrue(guestSession.userProfileRepository.ensureProfileInitialized(AppLanguage.DARIJA).isSuccess)
    assertFalse(container.authRepository.refreshAdminClaim())
  }

  @Test
  fun `LocalGuestLibraryRepository persists guest favorites watch history and playback progress locally`() = runTest {
    val storeScope = CoroutineScope(testDispatcher + SupervisorJob())
    try {
      val dataStore = PreferenceDataStoreFactory.create(
        scope = storeScope,
        produceFile = { newTempDataStoreFile() },
      )
      val guestRepo = LocalGuestLibraryRepository(dataStore)

      // Initially empty
      assertTrue(guestRepo.observeFavoriteIds().first().isEmpty())
      assertTrue(guestRepo.observeWatchProgress().first().isEmpty())
      assertFalse(guestRepo.observeShouldOfferMergeForUser("user_abc").first())

      // Guest bookmarks a drama and watches an episode without logging in
      guestRepo.toggleFavorite("casablanca_nights").getOrThrow()
      guestRepo.savePlaybackPosition(
        dramaId = "casablanca_nights",
        episodeNumber = 2,
        positionMs = 45_000L,
        durationMs = 120_000L,
        completed = false,
      ).getOrThrow()
      guestRepo.savePlaybackPosition(
        dramaId = "riad_secrets",
        episodeNumber = 1,
        positionMs = 120_000L,
        durationMs = 120_000L,
        completed = true,
      ).getOrThrow()

      assertEquals(setOf("casablanca_nights"), guestRepo.observeFavoriteIds().first())
      val watchHistory = guestRepo.observeWatchProgress().first()
      assertEquals(2, watchHistory.size)
      assertEquals("riad_secrets", watchHistory[0].dramaId)
      assertEquals(45_000L, guestRepo.observeEpisodeProgress("casablanca_nights").first().single().positionMs)
      assertTrue(guestRepo.observeEpisodeProgress("riad_secrets").first().single().completed)

      val summary = guestRepo.observeGuestDataSummary().first()
      assertTrue(summary.hasAnyData)
      assertEquals(1, summary.favoriteCount)
      assertEquals(2, summary.watchHistoryCount)
      assertEquals(2, summary.episodeProgressCount)

      // Merge prompt is offered when a Google account connects
      assertTrue(guestRepo.observeShouldOfferMergeForUser("user_abc").first())
      guestRepo.markGuestDataHandledForUser("user_abc")
      assertFalse(guestRepo.observeShouldOfferMergeForUser("user_abc").first())
      // Independent per-account tracking
      assertTrue(guestRepo.observeShouldOfferMergeForUser("user_xyz").first())
    } finally {
      storeScope.cancel()
    }
  }

  @Test
  fun `connecting Google merges guest data non-destructively while keeping existing cloud and guest data intact`() = runTest {
    val storeScope = CoroutineScope(testDispatcher + SupervisorJob())
    val store = ViewModelStore()
    try {
      val dataStore = PreferenceDataStoreFactory.create(
        scope = storeScope,
        produceFile = { newTempDataStoreFile() },
      )
      val guestRepo = LocalGuestLibraryRepository(dataStore)
      guestRepo.toggleFavorite("guest_drama_1")
      guestRepo.savePlaybackPosition(
        dramaId = "guest_drama_2",
        episodeNumber = 1,
        positionMs = 30_000L,
        durationMs = 120_000L,
        completed = false,
      )

      val cloudRepo = InMemoryCloudLibraryRepository(
        initialFavorites = setOf("cloud_drama_existing"),
        initialWatch = listOf(
          WatchProgress(
            dramaId = "cloud_drama_watched",
            episodeNumber = 3,
            progressFraction = 1.0f,
            remainingLabel = "0:00",
            updatedAtEpochMs = 100L,
            positionMs = 90_000L,
            durationMs = 90_000L,
          )
        ),
      )

      val authRepo = FakeSwitchableAuthRepository(
        initialAuth = AuthState.GuestPreview,
        adminGranted = false,
      )
      val vm = ProfileViewModel(
        preferencesRepository = FakeUserPreferencesRepository(),
        userProfileRepository = FakeUserProfileRepository(),
        userLibraryRepository = cloudRepo,
        guestLibraryRepository = guestRepo,
        authRepository = authRepo,
        dramaRepository = EmptyDramaRepository(),
      )
      store.put("profile", vm)

      val collectJob = backgroundScope.launch(testDispatcher) {
        vm.uiState.collect { }
      }

      // 1. Guest mode initially: not admin, has local data, merge dialog hidden
      assertEquals(AuthState.GuestPreview, vm.uiState.value.authState)
      assertFalse(vm.uiState.value.isAdmin)
      assertFalse(vm.uiState.value.shouldOfferMerge)
      assertEquals(1, vm.uiState.value.guestDataSummary.favoriteCount)

      // 2. User connects a regular Google account -> merge prompt offered, never granted admin
      authRepo.setAuthState(
        AuthState.Authenticated(
          uid = "google_user_1",
          displayName = "Salma",
          email = "salma@example.com",
        ),
        isAdmin = false,
      )
      assertTrue(vm.uiState.value.shouldOfferMerge)
      assertFalse(vm.uiState.value.isAdmin)

      // 3. User accepts merge -> both cloud & guest data survive together
      vm.confirmMergeGuestData()
      assertEquals(GuestMergeStatus.MERGED, vm.uiState.value.mergeStatus)
      assertFalse(vm.uiState.value.shouldOfferMerge)

      val mergedFavs = cloudRepo.observeFavoriteIds().first()
      assertTrue("cloud_drama_existing" in mergedFavs)
      assertTrue("guest_drama_1" in mergedFavs)

      val mergedWatchIds = cloudRepo.observeWatchProgress().first().map { it.dramaId }.toSet()
      assertTrue("cloud_drama_watched" in mergedWatchIds)
      assertTrue("guest_drama_2" in mergedWatchIds)

      // 4. Switching back to Guest Mode preserves local guest data on device
      authRepo.setAuthState(AuthState.GuestPreview, isAdmin = false)
      assertEquals(AuthState.GuestPreview, vm.uiState.value.authState)
      assertFalse(vm.uiState.value.isAdmin)
      assertEquals(setOf("guest_drama_1"), guestRepo.observeFavoriteIds().first())
      assertEquals(1, guestRepo.observeWatchProgress().first().size)

      collectJob.cancel()
    } finally {
      store.clear()
      storeScope.cancel()
    }
  }

  @Test
  fun `guests can resolve published episode video streams even when backend URL is configured`() = runTest {
    Firebase.auth.signOut()
    assertNull(Firebase.auth.currentUser)

    val episode = Episode(
      id = "atlas_ep_1",
      dramaId = "atlas",
      number = 1,
      title = LocalizedText("الحلقة 1", "الحلقة 1", "Épisode 1"),
      durationLabel = "3:00",
      isFree = true,
      isPublished = true,
      storagePathPlaceholder = "dramas/atlas/episodes/ep_1.mp4",
      streamUrl = "https://firebasestorage.googleapis.com/v0/b/drama-maghreb.appspot.com/o/ep1.mp4?alt=media&token=guest-ok",
    )

    val resolver = FirebaseStorageMediaResolver(
      streamBackendBaseUrl = "https://us-central1-drama-maghreb.cloudfunctions.net",
    )
    val result = resolver.resolveEpisodeStream("atlas", episode, isUnlocked = true)
    assertTrue(result.isSuccess)
    val source = result.getOrThrow()
    assertEquals(StreamSourceOrigin.REMOTE_CATALOG, source.sourceOrigin)
    assertEquals(episode.streamUrl, source.streamUrl)
  }

  @Test
  fun `ProfileScreen displays optional Google Connect in Guest Mode and Disconnect plus Merge dialog when signed in`() = runTest {
    val storeScope = CoroutineScope(testDispatcher + SupervisorJob())
    val store = ViewModelStore()
    try {
      val dataStore = PreferenceDataStoreFactory.create(
        scope = storeScope,
        produceFile = { newTempDataStoreFile() },
      )
      val guestRepo = LocalGuestLibraryRepository(dataStore)
      guestRepo.toggleFavorite("marrakech_story")

      val authRepo = FakeSwitchableAuthRepository(
        initialAuth = AuthState.GuestPreview,
        adminGranted = false,
      )
      val vm = ProfileViewModel(
        preferencesRepository = FakeUserPreferencesRepository(),
        userProfileRepository = FakeUserProfileRepository(),
        userLibraryRepository = guestRepo,
        guestLibraryRepository = guestRepo,
        authRepository = authRepo,
        dramaRepository = EmptyDramaRepository(),
      )
      store.put("profile_ui", vm)

      composeTestRule.setContent {
        DramaMaghrebTheme {
          CompositionLocalProvider(LocalAppStrings provides FrenchStrings) {
            ProfileScreen(viewModel = vm)
          }
        }
      }

      // Guest state shows Connect Google Account + local saved badge, hides Admin & Sign Out
      composeTestRule.onNodeWithTag("profile_connect_google_button").assertIsDisplayed()
      composeTestRule.onNodeWithTag("profile_guest_local_summary").assertIsDisplayed()
      composeTestRule.onNodeWithTag("sign_out_button").assertDoesNotExist()
      composeTestRule.onNodeWithTag("open_admin_dashboard_button").assertDoesNotExist()

      // Connecting ordinary Google account switches UI to Disconnect + Merge prompt (and still no Admin access)
      authRepo.setAuthState(
        AuthState.Authenticated(
          uid = "google_guest_1",
          displayName = "Karim",
          email = "karim@example.com",
        ),
        isAdmin = false,
      )
      composeTestRule.waitForIdle()

      composeTestRule.onNodeWithTag("sign_out_button").assertIsDisplayed()
      composeTestRule.onNodeWithTag("profile_merge_guest_data_dialog").assertIsDisplayed()
      composeTestRule.onNodeWithTag("profile_confirm_merge_button").assertIsDisplayed()
      composeTestRule.onNodeWithTag("profile_skip_merge_button").assertIsDisplayed()
      composeTestRule.onNodeWithTag("open_admin_dashboard_button").assertDoesNotExist()

      // Admin claim true unlocks admin entry exclusively for authorized admin
      authRepo.setAuthState(
        AuthState.Authenticated(
          uid = "SuT1NKFNTqQpT2rXt0tPbKcrRI83",
          displayName = "Admin",
          email = "admin@dramamaghreb.ma",
        ),
        isAdmin = true,
      )
      composeTestRule.waitForIdle()
      composeTestRule.onNodeWithTag("open_admin_dashboard_button").assertIsDisplayed()
    } finally {
      store.clear()
      storeScope.cancel()
    }
  }

  private class FakeSwitchableAuthRepository(
    initialAuth: AuthState,
    adminGranted: Boolean,
  ) : AuthRepository {
    private val authStateFlow = MutableStateFlow(initialAuth)
    private val adminFlow = MutableStateFlow(adminGranted)

    fun setAuthState(state: AuthState, isAdmin: Boolean) {
      authStateFlow.value = state
      adminFlow.value = isAdmin
    }

    override fun observeAuthState(): Flow<AuthState> = authStateFlow
    override fun observeIsAdmin(): Flow<Boolean> = adminFlow
    override fun observeBackendReadiness(): Flow<List<BackendReadinessItem>> =
      flowOf(
        listOf(
          BackendReadinessItem("firebase_auth", IntegrationStage.CONNECTED),
          BackendReadinessItem("firestore", IntegrationStage.CONNECTED),
          BackendReadinessItem("video_storage", IntegrationStage.CONNECTED),
        )
      )
  }

  private class InMemoryCloudLibraryRepository(
    initialFavorites: Set<String> = emptySet(),
    initialWatch: List<WatchProgress> = emptyList(),
  ) : UserLibraryRepository {
    private val favs = MutableStateFlow(initialFavorites)
    private val watch = MutableStateFlow(initialWatch)
    private val eps = MutableStateFlow<List<EpisodeProgress>>(emptyList())

    override fun observeFavoriteIds(): Flow<Set<String>> = favs
    override fun observeWatchProgress(): Flow<List<WatchProgress>> = watch
    override fun observeEpisodeProgress(dramaId: String): Flow<List<EpisodeProgress>> = eps

    override suspend fun toggleFavorite(dramaId: String): Result<Unit> {
      favs.update { if (dramaId in it) it - dramaId else it + dramaId }
      return Result.success(Unit)
    }

    override suspend fun recordPreviewProgress(dramaId: String, episodeNumber: Int): Result<Unit> =
      Result.success(Unit)

    override suspend fun mergeGuestData(snapshot: GuestLibrarySnapshot): Result<Unit> {
      favs.update { it + snapshot.favoriteIds }
      watch.update { existing ->
        val byDrama = existing.associateBy { it.dramaId }.toMutableMap()
        snapshot.watchProgress.forEach { incoming ->
          val prev = byDrama[incoming.dramaId]
          if (prev == null || incoming.updatedAtEpochMs >= prev.updatedAtEpochMs) {
            byDrama[incoming.dramaId] = incoming
          }
        }
        byDrama.values.toList()
      }
      eps.update { existing ->
        val byKey = existing.associateBy { "${it.dramaId}_ep_${it.episodeNumber}" }.toMutableMap()
        snapshot.episodeProgress.forEach { incoming ->
          val key = "${incoming.dramaId}_ep_${incoming.episodeNumber}"
          byKey[key] = LocalGuestLibraryRepository.mergeEpisodeProgress(byKey[key], incoming)
        }
        byKey.values.toList()
      }
      return Result.success(Unit)
    }
  }

  private class FakeUserPreferencesRepository : UserPreferencesRepository {
    private val prefs = MutableStateFlow(UserPreferences(language = AppLanguage.FRENCH))
    override fun observePreferences(): Flow<UserPreferences> = prefs
    override suspend fun setLanguage(language: AppLanguage) {
      prefs.update { it.copy(language = language) }
    }
    override suspend fun setAutoPlayNext(enabled: Boolean) {
      prefs.update { it.copy(autoPlayNext = enabled) }
    }
    override suspend fun setDefaultDarijaSubtitles(enabled: Boolean) {
      prefs.update { it.copy(defaultDarijaSubtitles = enabled) }
    }
  }

  private class FakeUserProfileRepository : UserProfileRepository {
    override fun observeUserProfile(): Flow<UserProfile?> = flowOf(null)
    override suspend fun ensureProfileInitialized(defaultLanguage: AppLanguage): Result<Unit> =
      Result.success(Unit)
  }

  private class EmptyDramaRepository : DramaRepository {
    override fun observeAllDramas(): Flow<List<Drama>> = flowOf(emptyList())
    override fun observeDramaById(dramaId: String): Flow<Drama?> = flowOf(null)
    override fun observeFeaturedDramas(): Flow<List<Drama>> = flowOf(emptyList())
    override fun observeTrendingDramas(): Flow<List<Drama>> = flowOf(emptyList())
    override fun observeMoroccanExclusives(): Flow<List<Drama>> = flowOf(emptyList())
    override fun observeInternationalDarijaDramas(): Flow<List<Drama>> = flowOf(emptyList())
    override fun observeMostPopularDramas(): Flow<List<Drama>> = flowOf(emptyList())
    override fun observeRecentEpisodes(): Flow<List<com.example.domain.model.RecentEpisodeItem>> = flowOf(emptyList())
    override fun observeDramasByCategory(category: DramaCategory): Flow<List<Drama>> = flowOf(emptyList())
  }
}
