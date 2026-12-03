package com.example.domain.repository

import android.net.Uri
import com.example.domain.model.AdminAnalytics
import com.example.domain.model.AdminRewardsOverview
import com.example.domain.model.AdminUserActivity
import com.example.domain.model.AdminUserSummary
import com.example.domain.model.Drama
import com.example.domain.model.DramaPublishStatus
import com.example.domain.model.Episode
import com.example.domain.model.MediaUploadState
import com.example.domain.model.PromoCampaign
import com.example.domain.model.RewardConfig
import kotlinx.coroutines.flow.Flow

interface AdminRepository {
  suspend fun verifyAdminClaim(forceRefresh: Boolean = false): Boolean

  // Analytics
  suspend fun fetchAnalytics(): Result<AdminAnalytics>

  // Drama Management (includes draft / published / archived)
  suspend fun listAllDramas(): Result<List<Drama>>
  suspend fun upsertDrama(drama: Drama): Result<Unit>
  suspend fun setDramaPublishStatus(
    dramaId: String,
    status: DramaPublishStatus,
    featured: Boolean? = null,
  ): Result<Unit>
  suspend fun deleteDrama(dramaId: String): Result<Unit>

  // Episode, Video, Subtitle & Audio Management
  suspend fun upsertEpisode(dramaId: String, episode: Episode): Result<Unit>
  suspend fun deleteEpisode(dramaId: String, episodeId: String): Result<Unit>
  suspend fun reorderEpisodes(dramaId: String, orderedEpisodeIds: List<String>): Result<Unit>
  suspend fun verifyVideoSource(
    dramaId: String,
    episodeNumber: Int,
    streamUrl: String?,
    storagePath: String?,
  ): Result<String>

  // Firebase Storage Upload with live progress
  fun uploadMediaAsset(
    storagePath: String,
    fileUri: Uri,
    contentType: String?,
  ): Flow<MediaUploadState>

  suspend fun readTextPreviewFromUri(fileUri: Uri): Result<String>
  suspend fun readTextPreviewFromUrl(url: String): Result<String>

  // Users & Moderation
  suspend fun listUsers(): Result<List<AdminUserSummary>>
  suspend fun getUserActivity(targetUserId: String): Result<AdminUserActivity>
  suspend fun setUserAccountStatus(targetUserId: String, accountStatus: String): Result<Unit>

  // Rewards & Campaigns
  suspend fun getRewardsOverview(): Result<AdminRewardsOverview>
  suspend fun updateRewardConfig(config: RewardConfig): Result<Unit>
  suspend fun upsertPromoCampaign(campaign: PromoCampaign): Result<Unit>
  suspend fun adjustUserCoins(
    targetUserId: String,
    deltaCoins: Long,
    reason: String,
  ): Result<Long>

  // Phase 5: APK-Only Monetization Management
  suspend fun getMonetizationOverview(): Result<com.example.domain.model.AdminMonetizationOverview>
  suspend fun updateSubscriptionPlans(
    plans: com.example.domain.model.SubscriptionPlanConfig,
    activeProvider: com.example.domain.model.PaymentProvider,
    sandboxModeEnabled: Boolean,
  ): Result<Unit>

  suspend fun upsertCoinPackage(coinPackage: com.example.domain.model.CoinPackage): Result<Unit>
  suspend fun updateAdsConfig(adsConfig: com.example.domain.model.AdsConfig): Result<Unit>
  suspend fun manageUserSubscription(
    targetUserId: String,
    action: String,
    tier: com.example.domain.model.SubscriptionTier = com.example.domain.model.SubscriptionTier.MONTHLY,
    durationDays: Int = 30,
  ): Result<Unit>

  suspend fun processPaymentRefund(sessionId: String, reason: String): Result<Unit>
}
