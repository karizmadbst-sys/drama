package com.example.ui.screens.rewards

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.firebase.unwrapFirestoreError
import com.example.data.media.BackendNotConfiguredException
import com.example.data.media.DailyRewardAlreadyClaimedException
import com.example.domain.model.CoinPackage
import com.example.domain.model.MonetizationConfig
import com.example.domain.model.MonetizationMapper
import com.example.domain.model.PaymentCheckoutLaunchResult
import com.example.domain.model.PaymentProvider
import com.example.domain.model.PaymentReturnDeepLink
import com.example.domain.model.PaymentSession
import com.example.domain.model.PaymentSessionKind
import com.example.domain.model.PaymentSessionStatus
import com.example.domain.model.PaymentVerificationResult
import com.example.domain.model.RewardTransaction
import com.example.domain.model.SubscriptionStatus
import com.example.domain.model.SubscriptionTier
import com.example.domain.model.UserProfile
import com.example.domain.model.UserSubscriptionRecord
import com.example.domain.repository.MonetizationRepository
import com.example.domain.repository.RewardsAndUnlockRepository
import com.example.domain.repository.UserProfileRepository
import java.util.UUID
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class DailyClaimStatus {
  NONE,
  CLAIMED_SUCCESS,
  ALREADY_CLAIMED,
  BACKEND_REQUIRED,
  ERROR,
}

data class RewardsActionState(
  val isClaiming: Boolean = false,
  val status: DailyClaimStatus = DailyClaimStatus.NONE,
)

private data class MonetizationControlState(
  val selectedProvider: PaymentProvider? = null,
  val pendingCheckout: PaymentCheckoutLaunchResult? = null,
  val isProcessingPayment: Boolean = false,
  val isClaimingAdReward: Boolean = false,
  val isClaimingPromo: Boolean = false,
  val statusTag: String? = null,
  val errorMessage: String? = null,
  val lastVerifiedResult: PaymentVerificationResult? = null,
  val lastAdRewardAmount: Long? = null,
  val lastPromoBonusAmount: Long? = null,
)

sealed interface RewardsUiState {
  data object Loading : RewardsUiState
  data class Ready(
    val userId: String = "",
    val rewardCoins: Long,
    val transactions: List<RewardTransaction> = emptyList(),
    val actionState: RewardsActionState = RewardsActionState(),
    val subscriptionTier: SubscriptionTier = SubscriptionTier.FREE,
    val subscriptionStatus: SubscriptionStatus = SubscriptionStatus.NONE,
    val subscriptionExpiresAtMs: Long = 0L,
    val subscriptionAutoRenew: Boolean = false,
    val subscriptionProvider: String? = null,
    val isPremiumActive: Boolean = false,
    val monetizationConfig: MonetizationConfig = MonetizationConfig(),
    val coinPackages: List<CoinPackage> = MonetizationMapper.defaultCoinPackages,
    val subscriptionHistory: List<UserSubscriptionRecord> = emptyList(),
    val paymentSessions: List<PaymentSession> = emptyList(),
    val selectedProvider: PaymentProvider = PaymentProvider.PAYZONE,
    val pendingCheckout: PaymentCheckoutLaunchResult? = null,
    val isProcessingPayment: Boolean = false,
    val isClaimingAdReward: Boolean = false,
    val isClaimingPromo: Boolean = false,
    val monetizationStatusTag: String? = null,
    val monetizationError: String? = null,
    val lastVerifiedResult: PaymentVerificationResult? = null,
    val lastAdRewardAmount: Long? = null,
    val lastPromoBonusAmount: Long? = null,
  ) : RewardsUiState
  data class Error(val message: String) : RewardsUiState
}

class RewardsViewModel(
  userProfileRepository: UserProfileRepository,
  private val rewardsAndUnlockRepository: RewardsAndUnlockRepository,
  private val monetizationRepository: MonetizationRepository,
  private val paymentReturnEvents: Flow<PaymentReturnDeepLink> = emptyFlow(),
  private val userId: String = "",
) : ViewModel() {

  private val actionStateFlow = MutableStateFlow(RewardsActionState())
  private val controlStateFlow = MutableStateFlow(MonetizationControlState())

  init {
    viewModelScope.launch {
      monetizationRepository.refreshSubscriptionStatus()
    }
    viewModelScope.launch {
      paymentReturnEvents.collect { deepLink ->
        verifyPaymentSession(deepLink.sessionId)
      }
    }
  }

  val uiState: StateFlow<RewardsUiState> = combine(
    userProfileRepository.observeUserProfile(),
    rewardsAndUnlockRepository.observeRewardTransactions(),
    actionStateFlow,
    monetizationRepository.observeMonetizationConfig(),
    monetizationRepository.observeCoinPackages(),
    monetizationRepository.observeSubscriptionHistory(),
    monetizationRepository.observePaymentSessions(),
    controlStateFlow,
  ) { values ->
    val profile = values[0] as UserProfile?
    @Suppress("UNCHECKED_CAST")
    val transactions = values[1] as List<RewardTransaction>
    val actionState = values[2] as RewardsActionState
    val config = values[3] as MonetizationConfig
    @Suppress("UNCHECKED_CAST")
    val packages = values[4] as List<CoinPackage>
    @Suppress("UNCHECKED_CAST")
    val subscriptions = values[5] as List<UserSubscriptionRecord>
    @Suppress("UNCHECKED_CAST")
    val sessions = values[6] as List<PaymentSession>
    val ctrl = values[7] as MonetizationControlState

    val resolvedProvider = ctrl.selectedProvider ?: config.activePaymentProvider
    val effectiveProvider = if (!config.sandboxModeEnabled && resolvedProvider == PaymentProvider.SANDBOX) {
      config.activePaymentProvider
    } else {
      resolvedProvider
    }

    RewardsUiState.Ready(
      userId = profile?.userId?.takeIf { it.isNotBlank() } ?: userId,
      rewardCoins = profile?.rewardCoins ?: 0L,
      transactions = transactions,
      actionState = actionState,
      subscriptionTier = profile?.subscriptionTier ?: SubscriptionTier.FREE,
      subscriptionStatus = profile?.subscriptionStatus ?: SubscriptionStatus.NONE,
      subscriptionExpiresAtMs = profile?.subscriptionExpiresAtMs ?: 0L,
      subscriptionAutoRenew = profile?.subscriptionAutoRenew ?: false,
      subscriptionProvider = profile?.subscriptionProvider,
      isPremiumActive = profile?.isPremiumActive == true,
      monetizationConfig = config,
      coinPackages = packages,
      subscriptionHistory = subscriptions,
      paymentSessions = sessions,
      selectedProvider = effectiveProvider,
      pendingCheckout = ctrl.pendingCheckout,
      isProcessingPayment = ctrl.isProcessingPayment,
      isClaimingAdReward = ctrl.isClaimingAdReward,
      isClaimingPromo = ctrl.isClaimingPromo,
      monetizationStatusTag = ctrl.statusTag,
      monetizationError = ctrl.errorMessage,
      lastVerifiedResult = ctrl.lastVerifiedResult,
      lastAdRewardAmount = ctrl.lastAdRewardAmount,
      lastPromoBonusAmount = ctrl.lastPromoBonusAmount,
    ) as RewardsUiState
  }
    .catch { error ->
      val root = unwrapFirestoreError(error)
      Log.w("RewardsViewModel", "Error observing reward balance", root)
      emit(RewardsUiState.Error(root.localizedMessage ?: "Failed to load rewards"))
    }
    .stateIn(
      scope = viewModelScope,
      started = SharingStarted.WhileSubscribed(5_000),
      initialValue = RewardsUiState.Loading,
    )

  fun claimDailyCheckIn() {
    viewModelScope.launch {
      actionStateFlow.value = RewardsActionState(isClaiming = true, status = DailyClaimStatus.NONE)
      val result = rewardsAndUnlockRepository.claimDailyCheckIn()
      result.fold(
        onSuccess = {
          actionStateFlow.value = RewardsActionState(
            isClaiming = false,
            status = DailyClaimStatus.CLAIMED_SUCCESS,
          )
        },
        onFailure = { error ->
          val status = when (error) {
            is DailyRewardAlreadyClaimedException -> DailyClaimStatus.ALREADY_CLAIMED
            is BackendNotConfiguredException -> DailyClaimStatus.BACKEND_REQUIRED
            else -> DailyClaimStatus.ERROR
          }
          actionStateFlow.value = RewardsActionState(isClaiming = false, status = status)
        },
      )
    }
  }

  fun selectProvider(provider: PaymentProvider) {
    controlStateFlow.update { it.copy(selectedProvider = provider, errorMessage = null) }
  }

  fun startSubscriptionCheckout(tier: SubscriptionTier, onLaunchUrl: (String) -> Unit) {
    val itemId = if (tier == SubscriptionTier.ANNUAL) "annual" else "monthly"
    launchCheckout(PaymentSessionKind.SUBSCRIPTION, itemId, onLaunchUrl)
  }

  fun startCoinPackageCheckout(coinPackage: CoinPackage, onLaunchUrl: (String) -> Unit) {
    launchCheckout(PaymentSessionKind.COINS, coinPackage.id, onLaunchUrl)
  }

  private fun launchCheckout(
    kind: PaymentSessionKind,
    itemId: String,
    onLaunchUrl: (String) -> Unit,
  ) {
    val provider = (uiState.value as? RewardsUiState.Ready)?.selectedProvider
      ?: controlStateFlow.value.selectedProvider
      ?: PaymentProvider.PAYZONE
    val idempotencyKey = "dm_${UUID.randomUUID().toString().replace("-", "").take(24)}"
    viewModelScope.launch {
      controlStateFlow.update {
        it.copy(
          isProcessingPayment = true,
          statusTag = null,
          errorMessage = null,
        )
      }
      monetizationRepository.createCheckoutSession(
        kind = kind,
        itemId = itemId,
        provider = provider,
        idempotencyKey = idempotencyKey,
      ).fold(
        onSuccess = { launch ->
          controlStateFlow.update {
            it.copy(
              isProcessingPayment = false,
              pendingCheckout = launch,
              statusTag = "CHECKOUT_LAUNCHED",
              errorMessage = null,
            )
          }
          if (launch.checkoutUrl.isNotBlank()) {
            onLaunchUrl(launch.checkoutUrl)
          }
        },
        onFailure = { error ->
          controlStateFlow.update {
            it.copy(
              isProcessingPayment = false,
              errorMessage = mapMonetizationError(error),
            )
          }
        },
      )
    }
  }

  fun verifyPaymentSession(sessionId: String) {
    if (sessionId.isBlank()) return
    viewModelScope.launch {
      controlStateFlow.update {
        it.copy(isProcessingPayment = true, statusTag = null, errorMessage = null)
      }
      monetizationRepository.verifyPaymentSession(sessionId).fold(
        onSuccess = { result ->
          val tag = when (result.status) {
            PaymentSessionStatus.PAID -> "PAYMENT_VERIFIED"
            PaymentSessionStatus.PENDING -> "PAYMENT_PENDING"
            else -> "PAYMENT_FAILED"
          }
          controlStateFlow.update {
            it.copy(
              isProcessingPayment = false,
              pendingCheckout = if (result.status == PaymentSessionStatus.PENDING) it.pendingCheckout else null,
              lastVerifiedResult = result,
              statusTag = tag,
              errorMessage = null,
            )
          }
        },
        onFailure = { error ->
          controlStateFlow.update {
            it.copy(
              isProcessingPayment = false,
              errorMessage = mapMonetizationError(error),
            )
          }
        },
      )
    }
  }

  fun manageSubscription(action: String) {
    viewModelScope.launch {
      controlStateFlow.update { it.copy(isProcessingPayment = true, statusTag = null, errorMessage = null) }
      monetizationRepository.manageSubscription(action).fold(
        onSuccess = {
          controlStateFlow.update {
            it.copy(isProcessingPayment = false, statusTag = "SUBSCRIPTION_UPDATED", errorMessage = null)
          }
        },
        onFailure = { error ->
          controlStateFlow.update {
            it.copy(isProcessingPayment = false, errorMessage = mapMonetizationError(error))
          }
        },
      )
    }
  }

  fun claimPromoCode(code: String) {
    val normalized = code.trim()
    if (normalized.isEmpty()) return
    viewModelScope.launch {
      controlStateFlow.update {
        it.copy(isClaimingPromo = true, statusTag = null, errorMessage = null, lastPromoBonusAmount = null)
      }
      monetizationRepository.claimPromoCode(normalized).fold(
        onSuccess = { res ->
          controlStateFlow.update {
            it.copy(
              isClaimingPromo = false,
              statusTag = "PROMO_CLAIMED",
              lastPromoBonusAmount = res.bonusCoins,
              errorMessage = null,
            )
          }
        },
        onFailure = { error ->
          controlStateFlow.update {
            it.copy(
              isClaimingPromo = false,
              statusTag = "PROMO_ERROR",
              errorMessage = mapMonetizationError(error),
            )
          }
        },
      )
    }
  }

  fun claimRewardedAdBonus(claimNonce: String, adUnitId: String) {
    viewModelScope.launch {
      controlStateFlow.update {
        it.copy(isClaimingAdReward = true, statusTag = null, errorMessage = null, lastAdRewardAmount = null)
      }
      monetizationRepository.claimRewardedAdBonus(claimNonce, adUnitId).fold(
        onSuccess = { res ->
          controlStateFlow.update {
            it.copy(
              isClaimingAdReward = false,
              statusTag = "AD_REWARD_CLAIMED",
              lastAdRewardAmount = res.rewardCoins,
              errorMessage = null,
            )
          }
        },
        onFailure = { error ->
          controlStateFlow.update {
            it.copy(
              isClaimingAdReward = false,
              errorMessage = mapMonetizationError(error),
            )
          }
        },
      )
    }
  }

  fun reportAdFailure(detail: String) {
    controlStateFlow.update {
      it.copy(
        isClaimingAdReward = false,
        statusTag = "AD_FAILED",
        errorMessage = detail,
      )
    }
  }

  fun clearMonetizationFeedback() {
    controlStateFlow.update { it.copy(statusTag = null, errorMessage = null) }
  }

  private fun mapMonetizationError(error: Throwable): String {
    return if (error is BackendNotConfiguredException) {
      "BACKEND_REQUIRED"
    } else {
      error.localizedMessage ?: "OPERATION_FAILED"
    }
  }

  class Factory(
    private val userProfileRepository: UserProfileRepository,
    private val rewardsAndUnlockRepository: RewardsAndUnlockRepository,
    private val monetizationRepository: MonetizationRepository,
    private val paymentReturnEvents: Flow<PaymentReturnDeepLink> = emptyFlow(),
    private val userId: String = "",
  ) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T = RewardsViewModel(
      userProfileRepository = userProfileRepository,
      rewardsAndUnlockRepository = rewardsAndUnlockRepository,
      monetizationRepository = monetizationRepository,
      paymentReturnEvents = paymentReturnEvents,
      userId = userId,
    ) as T
  }
}
