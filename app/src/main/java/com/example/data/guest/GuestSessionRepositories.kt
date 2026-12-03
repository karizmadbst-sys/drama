package com.example.data.guest

import com.example.core.i18n.AppLanguage
import com.example.domain.model.RewardTransaction
import com.example.domain.model.UnlockedEpisode
import com.example.domain.model.UserProfile
import com.example.domain.repository.RewardsAndUnlockRepository
import com.example.domain.repository.UserProfileRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf

class GuestUserProfileRepository : UserProfileRepository {
  override fun observeUserProfile(): Flow<UserProfile?> = flowOf(null)

  override suspend fun ensureProfileInitialized(defaultLanguage: AppLanguage): Result<Unit> =
    Result.success(Unit)
}

class GuestRewardsRepository : RewardsAndUnlockRepository {
  override fun observeRewardTransactions(): Flow<List<RewardTransaction>> = flowOf(emptyList())

  override suspend fun unlockEpisodeWithCoins(
    dramaId: String,
    episodeNumber: Int,
  ): Result<UnlockedEpisode> =
    Result.failure(IllegalStateException("SIGN_IN_OPTIONAL"))

  override suspend fun claimDailyCheckIn(): Result<Long> =
    Result.failure(IllegalStateException("SIGN_IN_OPTIONAL"))
}
