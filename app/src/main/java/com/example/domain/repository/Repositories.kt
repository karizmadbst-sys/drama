package com.example.domain.repository

import com.example.core.i18n.AppLanguage
import com.example.domain.model.AuthState
import com.example.domain.model.AuthorizedStreamSource
import com.example.domain.model.BackendReadinessItem
import com.example.domain.model.Drama
import com.example.domain.model.DramaCategory
import com.example.domain.model.Episode
import com.example.domain.model.EpisodeProgress
import com.example.domain.model.RecentEpisodeItem
import com.example.domain.model.RewardTransaction
import com.example.domain.model.UnlockedEpisode
import com.example.domain.model.UserPreferences
import com.example.domain.model.UserProfile
import com.example.domain.model.WatchProgress
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf

/**
 * Contract for catalog data. Backed by [com.example.data.firebase.FirestoreDramaRepository]
 * when Firebase is connected, with local catalog fallback if `/dramas` has not yet been seeded.
 */
interface DramaRepository {
  fun observeAllDramas(): Flow<List<Drama>>
  fun observeDramaById(dramaId: String): Flow<Drama?>
  fun observeFeaturedDramas(): Flow<List<Drama>>
  fun observeTrendingDramas(): Flow<List<Drama>>
  fun observeMoroccanExclusives(): Flow<List<Drama>>
  fun observeInternationalDarijaDramas(): Flow<List<Drama>>
  fun observeMostPopularDramas(): Flow<List<Drama>>
  fun observeRecentEpisodes(): Flow<List<RecentEpisodeItem>>
  fun observeDramasByCategory(category: DramaCategory): Flow<List<Drama>>
  fun observeIsRemoteCatalogActive(): Flow<Boolean> = flowOf(false)
}

/**
 * Contract for user favorites, watch history, unlocked episodes, and per-episode playback progress.
 * Backed by Cloud Firestore under `/users/{uid}/...`.
 */
interface UserLibraryRepository {
  fun observeFavoriteIds(): Flow<Set<String>>
  fun observeWatchProgress(): Flow<List<WatchProgress>>
  fun observeEpisodeProgress(dramaId: String): Flow<List<EpisodeProgress>> = flowOf(emptyList())
  fun observeUnlockedEpisodeIds(): Flow<Set<String>> = flowOf(emptySet())
  suspend fun toggleFavorite(dramaId: String): Result<Unit>
  suspend fun recordPreviewProgress(dramaId: String, episodeNumber: Int): Result<Unit>
  suspend fun savePlaybackPosition(
    dramaId: String,
    episodeNumber: Int,
    positionMs: Long,
    durationMs: Long,
    completed: Boolean,
  ): Result<Unit> = recordPreviewProgress(dramaId, episodeNumber)
  suspend fun mergeGuestData(
    snapshot: com.example.domain.model.GuestLibrarySnapshot,
  ): Result<Unit> = Result.success(Unit)
}

/**
 * Resolves authorized HLS (.m3u8) / MP4 streams and subtitles via backend signing or Firebase Storage.
 */
interface MediaAuthorizationRepository {
  suspend fun resolveEpisodeStream(
    dramaId: String,
    episode: Episode,
    isUnlocked: Boolean,
  ): Result<AuthorizedStreamSource>
}

/**
 * Server-verified reward coin ledger and Cloud Function transactions for episode unlocks and check-ins.
 */
interface RewardsAndUnlockRepository {
  fun observeRewardTransactions(): Flow<List<RewardTransaction>> = flowOf(emptyList())
  suspend fun unlockEpisodeWithCoins(dramaId: String, episodeNumber: Int): Result<UnlockedEpisode>
  suspend fun claimDailyCheckIn(): Result<Long>
}

/**
 * Contract for persistent user settings (Language, RTL, playback toggles).
 */
interface UserPreferencesRepository {
  fun observePreferences(): Flow<UserPreferences>
  suspend fun setLanguage(language: AppLanguage)
  suspend fun setAutoPlayNext(enabled: Boolean)
  suspend fun setDefaultDarijaSubtitles(enabled: Boolean)
}

/**
 * Contract for authenticated user profile and reward balance synced with Firestore `/users/{uid}`.
 */
interface UserProfileRepository {
  fun observeUserProfile(): Flow<UserProfile?>
  suspend fun ensureProfileInitialized(defaultLanguage: AppLanguage): Result<Unit>
}

/**
 * Contract for authentication, custom-claim admin status, and backend integration status.
 */
interface AuthRepository {
  fun observeAuthState(): Flow<AuthState>
  fun observeBackendReadiness(): Flow<List<BackendReadinessItem>>
  fun observeIsAdmin(): Flow<Boolean> = flowOf(false)
  suspend fun refreshAdminClaim(): Boolean = false
}

/**
 * APK-only monetization repository backed by Cloud Functions (Payzone / CMI / Sandbox) and Firestore.
 */
interface MonetizationRepository {
  fun observeMonetizationConfig(): Flow<com.example.domain.model.MonetizationConfig>
  fun observeCoinPackages(): Flow<List<com.example.domain.model.CoinPackage>>
  fun observeSubscriptionHistory(): Flow<List<com.example.domain.model.UserSubscriptionRecord>>
  fun observePaymentSessions(): Flow<List<com.example.domain.model.PaymentSession>>

  suspend fun createCheckoutSession(
    kind: com.example.domain.model.PaymentSessionKind,
    itemId: String,
    provider: com.example.domain.model.PaymentProvider,
    idempotencyKey: String,
  ): Result<com.example.domain.model.PaymentCheckoutLaunchResult>

  suspend fun verifyPaymentSession(sessionId: String): Result<com.example.domain.model.PaymentVerificationResult>
  suspend fun refreshSubscriptionStatus(): Result<Unit>
  suspend fun manageSubscription(action: String): Result<Unit>
  suspend fun claimPromoCode(code: String): Result<com.example.domain.model.PromoClaimResult>
  suspend fun claimRewardedAdBonus(
    claimNonce: String,
    adUnitId: String,
  ): Result<com.example.domain.model.AdRewardClaimResult>
}
