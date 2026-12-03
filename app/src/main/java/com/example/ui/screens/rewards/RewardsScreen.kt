package com.example.ui.screens.rewards

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircleOutline
import androidx.compose.material.icons.rounded.CreditCard
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.PlayCircleOutline
import androidx.compose.material.icons.rounded.Redeem
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material.icons.rounded.WorkspacePremium
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ads.DramaMaghrebAdsManager
import com.example.core.designsystem.HonestNoticeCard
import com.example.core.i18n.LocalAppStrings
import com.example.data.firebase.FirestoreMonetizationRepository
import com.example.domain.model.CoinPackage
import com.example.domain.model.PaymentProvider
import com.example.domain.model.PaymentSessionStatus
import com.example.domain.model.SubscriptionStatus
import com.example.domain.model.SubscriptionTier
import com.example.ui.theme.BurgundyDeep
import com.example.ui.theme.BurgundyPrimary
import com.example.ui.theme.ChampagneGold
import com.example.ui.theme.EmeraldContainer
import com.example.ui.theme.EmeraldFree
import com.example.ui.theme.GoldContainer
import com.example.ui.theme.IvoryText
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.RoseError
import com.example.ui.theme.RoyalGold
import com.example.ui.theme.SubtleOutline
import com.example.ui.theme.SubtleOutlineVariant
import com.example.ui.theme.VelvetSurface
import com.example.ui.theme.VelvetSurfaceHigh
import com.example.ui.theme.WarmMutedText
import java.text.DateFormat
import java.util.Date
import java.util.Locale

@Composable
fun RewardsScreen(
  viewModel: RewardsViewModel,
  adsManager: DramaMaghrebAdsManager? = null,
  language: com.example.core.i18n.AppLanguage = com.example.core.i18n.AppLanguage.DARIJA,
  modifier: Modifier = Modifier,
) {
  val uiState by viewModel.uiState.collectAsStateWithLifecycle()
  val strings = LocalAppStrings.current
  val mStrings = strings.monetization
  val context = LocalContext.current
  val activity = remember(context) { context.findActivity() }
  val previewCoinMilestones = listOf(10, 15, 20, 25, 30, 40, 60)
  var promoInput by remember { mutableStateOf("") }

  LazyColumn(
    modifier = modifier
      .fillMaxSize()
      .background(ObsidianBlack)
      .windowInsetsPadding(WindowInsets.statusBars)
      .testTag("rewards_screen"),
    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 28.dp),
    verticalArrangement = Arrangement.spacedBy(18.dp),
  ) {
    item {
      Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
          text = strings.rewardsTitle,
          style = MaterialTheme.typography.headlineMedium,
          color = IvoryText,
        )
        Text(
          text = strings.rewardsSubtitle,
          style = MaterialTheme.typography.bodyMedium,
          color = WarmMutedText,
        )
      }
    }

    if (uiState is RewardsUiState.Error) {
      val errState = uiState as RewardsUiState.Error
      item {
        HonestNoticeCard(
          title = strings.firestoreErrorTitle,
          body = errState.message,
        )
      }
    }

    val readyState = uiState as? RewardsUiState.Ready

    // Luxury Burgundy-Gold Hero Card with live synced Firestore balance & Membership tier
    item {
      Surface(
        shape = RoundedCornerShape(20.dp),
        color = VelvetSurface,
        border = BorderStroke(1.dp, RoyalGold.copy(alpha = 0.55f)),
        modifier = Modifier.fillMaxWidth(),
      ) {
        Box(
          modifier = Modifier
            .background(
              Brush.linearGradient(
                colors = listOf(BurgundyPrimary.copy(alpha = 0.85f), BurgundyDeep, VelvetSurface)
              )
            )
            .padding(20.dp),
        ) {
          Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Surface(
              shape = RoundedCornerShape(14.dp),
              color = ObsidianBlack.copy(alpha = 0.55f),
              border = BorderStroke(1.dp, RoyalGold.copy(alpha = 0.45f)),
              modifier = Modifier.fillMaxWidth(),
            ) {
              Row(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
              ) {
                Text(
                  text = strings.rewardBalanceLabel,
                  style = MaterialTheme.typography.labelLarge,
                  color = IvoryText,
                )
                when (val state = uiState) {
                  RewardsUiState.Loading -> {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                      CircularProgressIndicator(
                        color = RoyalGold,
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(16.dp),
                      )
                      Spacer(modifier = Modifier.width(8.dp))
                      Text(
                        text = strings.firestoreLoadingLabel,
                        style = MaterialTheme.typography.labelMedium,
                        color = WarmMutedText,
                      )
                    }
                  }
                  is RewardsUiState.Ready -> {
                    Surface(
                      shape = RoundedCornerShape(10.dp),
                      color = GoldContainer,
                      border = BorderStroke(1.dp, ChampagneGold.copy(alpha = 0.65f)),
                    ) {
                      Text(
                        text = "${state.rewardCoins} ${strings.rewardCoinsUnit}",
                        style = MaterialTheme.typography.titleMedium,
                        color = ChampagneGold,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier
                          .padding(horizontal = 12.dp, vertical = 5.dp)
                          .testTag("rewards_balance_value"),
                      )
                    }
                  }
                  is RewardsUiState.Error -> {
                    Surface(
                      shape = RoundedCornerShape(10.dp),
                      color = EmeraldContainer,
                    ) {
                      Text(
                        text = "0 ${strings.rewardCoinsUnit}",
                        style = MaterialTheme.typography.labelLarge,
                        color = EmeraldFree,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                      )
                    }
                  }
                }
              }
            }

            if (readyState != null) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.horizontalScroll(rememberScrollState()),
              ) {
                val tierText = when (readyState.subscriptionTier) {
                  SubscriptionTier.MONTHLY -> mStrings.tierMonthlyLabel
                  SubscriptionTier.ANNUAL -> mStrings.tierAnnualLabel
                  SubscriptionTier.FREE -> mStrings.tierFreeLabel
                }
                val statusText = when (readyState.subscriptionStatus) {
                  SubscriptionStatus.ACTIVE -> mStrings.statusActiveLabel
                  SubscriptionStatus.CANCELLED -> mStrings.statusCancelledLabel
                  SubscriptionStatus.EXPIRED -> mStrings.statusExpiredLabel
                  SubscriptionStatus.REFUNDED -> mStrings.statusRefundedLabel
                  SubscriptionStatus.NONE -> mStrings.statusNoneLabel
                }
                Surface(
                  shape = RoundedCornerShape(8.dp),
                  color = if (readyState.isPremiumActive) GoldContainer else ObsidianBlack.copy(alpha = 0.5f),
                  border = BorderStroke(1.dp, if (readyState.isPremiumActive) ChampagneGold else SubtleOutline),
                ) {
                  Text(
                    text = "$tierText • $statusText",
                    style = MaterialTheme.typography.labelMedium,
                    color = if (readyState.isPremiumActive) ChampagneGold else IvoryText,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                  )
                }
                if (readyState.isPremiumActive) {
                  Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = EmeraldContainer,
                    border = BorderStroke(1.dp, EmeraldFree.copy(alpha = 0.7f)),
                  ) {
                    Text(
                      text = mStrings.premiumActiveBadge,
                      style = MaterialTheme.typography.labelMedium,
                      color = EmeraldFree,
                      fontWeight = FontWeight.Bold,
                      modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                    )
                  }
                }
              }
            }

            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
              Surface(
                shape = CircleShape,
                color = GoldContainer,
                border = BorderStroke(1.5.dp, ChampagneGold),
                modifier = Modifier.size(56.dp),
              ) {
                Icon(
                  imageVector = Icons.Rounded.WorkspacePremium,
                  contentDescription = null,
                  tint = ChampagneGold,
                  modifier = Modifier
                    .padding(12.dp)
                    .fillMaxSize(),
                )
              }
              Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp),
              ) {
                Text(
                  text = strings.rewardsPreviewBannerTitle,
                  style = MaterialTheme.typography.titleMedium,
                  color = ChampagneGold,
                  fontWeight = FontWeight.Bold,
                )
                Text(
                  text = strings.rewardsPreviewBannerBody,
                  style = MaterialTheme.typography.bodyMedium,
                  color = IvoryText.copy(alpha = 0.92f),
                )
              }
            }
          }
        }
      }
    }

    // Monetization Feedback Banner (verified / pending / error)
    if (readyState != null && (!readyState.monetizationStatusTag.isNullOrBlank() || !readyState.monetizationError.isNullOrBlank())) {
      item {
        val statusMsg = when (readyState.monetizationStatusTag) {
          "CHECKOUT_LAUNCHED" -> mStrings.checkoutOpeningLabel
          "PAYMENT_VERIFIED" -> mStrings.paymentVerifiedSuccess
          "PAYMENT_PENDING" -> mStrings.paymentPendingNotice
          "PAYMENT_FAILED" -> mStrings.paymentFailedNotice
          "SUBSCRIPTION_UPDATED" -> strings.adminActionSuccessMessage
          "PROMO_CLAIMED" -> mStrings.promoClaimedSuccess(readyState.lastPromoBonusAmount ?: 0L)
          "AD_REWARD_CLAIMED" -> mStrings.rewardedAdEarned(readyState.lastAdRewardAmount ?: 0L)
          else -> null
        }
        val errText = when (readyState.monetizationError) {
          "BACKEND_REQUIRED" -> strings.unlockBackendRequiredNotice
          null -> null
          else -> readyState.monetizationError
        }
        val displayBody = errText ?: statusMsg ?: return@item
        val isErr = errText != null || readyState.monetizationStatusTag == "PAYMENT_FAILED"
        Surface(
          shape = RoundedCornerShape(14.dp),
          color = if (isErr) BurgundyDeep else EmeraldContainer,
          border = BorderStroke(1.dp, if (isErr) RoseError else EmeraldFree.copy(alpha = 0.7f)),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
          ) {
            Text(
              text = displayBody,
              style = MaterialTheme.typography.bodySmall,
              color = IvoryText,
              modifier = Modifier.weight(1f),
            )
            OutlinedButton(
              onClick = viewModel::clearMonetizationFeedback,
              contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
            ) {
              Text(strings.closeLabel, color = ChampagneGold)
            }
          }
        }
      }
    }

    // Pending Checkout Verification Card
    if (readyState?.pendingCheckout != null) {
      val pending = readyState.pendingCheckout
      item {
        Surface(
          shape = RoundedCornerShape(18.dp),
          color = VelvetSurface,
          border = BorderStroke(1.dp, ChampagneGold.copy(alpha = 0.75f)),
          modifier = Modifier
            .fillMaxWidth()
            .testTag("pending_checkout_card"),
        ) {
          Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Text(
                text = mStrings.pendingCheckoutTitle,
                style = MaterialTheme.typography.titleMedium,
                color = ChampagneGold,
                fontWeight = FontWeight.Bold,
              )
              if (pending.isSandbox) {
                Surface(shape = RoundedCornerShape(6.dp), color = GoldContainer) {
                  Text(
                    text = mStrings.sandboxBadgeLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = ChampagneGold,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                  )
                }
              }
            }
            Text(
              text = "${pending.provider.displayLabel} • ${formatMad(pending.amountMad)} ${pending.currency}",
              style = MaterialTheme.typography.bodySmall,
              color = IvoryText,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              Button(
                onClick = { viewModel.verifyPaymentSession(pending.sessionId) },
                enabled = !readyState.isProcessingPayment,
                colors = ButtonDefaults.buttonColors(containerColor = RoyalGold, contentColor = ObsidianBlack),
                modifier = Modifier
                  .weight(1f)
                  .minimumInteractiveComponentSize()
                  .testTag("verify_pending_payment_button"),
              ) {
                Icon(imageVector = Icons.Rounded.Verified, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(mStrings.verifyPaymentCta, fontWeight = FontWeight.Bold, maxLines = 1)
              }
              OutlinedButton(
                onClick = {
                  if (pending.checkoutUrl.isNotBlank()) {
                    FirestoreMonetizationRepository.launchExternalCheckout(context, pending.checkoutUrl)
                  }
                },
                border = BorderStroke(1.dp, RoyalGold),
                modifier = Modifier.minimumInteractiveComponentSize(),
              ) {
                Text(mStrings.reopenCheckoutCta, color = ChampagneGold, maxLines = 1)
              }
            }
          }
        }
      }
    }

    // Premium Subscriptions + Moroccan Payment Provider Selector
    if (readyState != null) {
      val config = readyState.monetizationConfig
      item {
        Surface(
          shape = RoundedCornerShape(18.dp),
          color = VelvetSurface,
          border = BorderStroke(1.dp, RoyalGold.copy(alpha = 0.45f)),
          modifier = Modifier
            .fillMaxWidth()
            .testTag("premium_membership_card"),
        ) {
          Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
          ) {
            Text(
              text = mStrings.membershipTitle,
              style = MaterialTheme.typography.titleMedium,
              color = ChampagneGold,
              fontWeight = FontWeight.Bold,
            )

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
              RewardRuleRow(icon = Icons.Rounded.Shield, text = mStrings.adFreeBenefitLabel)
              RewardRuleRow(icon = Icons.Rounded.LockOpen, text = mStrings.unlimitedAccessBenefitLabel)
            }

            if (readyState.isPremiumActive && readyState.subscriptionExpiresAtMs > 0L) {
              val formattedDate = remember(readyState.subscriptionExpiresAtMs) {
                DateFormat.getDateInstance(DateFormat.MEDIUM, Locale.getDefault())
                  .format(Date(readyState.subscriptionExpiresAtMs))
              }
              Text(
                text = mStrings.expiresOnLabel(formattedDate),
                style = MaterialTheme.typography.bodySmall,
                color = EmeraldFree,
                fontWeight = FontWeight.SemiBold,
              )

              OutlinedButton(
                onClick = {
                  val action = if (readyState.subscriptionAutoRenew) "cancel_auto_renew" else "enable_auto_renew"
                  viewModel.manageSubscription(action)
                },
                enabled = !readyState.isProcessingPayment,
                border = BorderStroke(1.dp, RoyalGold.copy(alpha = 0.7f)),
                modifier = Modifier
                  .fillMaxWidth()
                  .minimumInteractiveComponentSize(),
              ) {
                Text(
                  text = if (readyState.subscriptionAutoRenew) {
                    mStrings.cancelAutoRenewCta
                  } else {
                    mStrings.enableAutoRenewCta
                  },
                  color = ChampagneGold,
                )
              }
            }

            HorizontalDivider(color = SubtleOutlineVariant)

            // Moroccan Payment Provider Selector
            Text(
              text = mStrings.paymentProviderTitle,
              style = MaterialTheme.typography.labelLarge,
              color = IvoryText,
            )
            Row(
              modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
              horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              val availableProviders = buildList {
                add(PaymentProvider.PAYZONE to mStrings.providerPayzoneLabel)
                add(PaymentProvider.CMI to mStrings.providerCmiLabel)
                if (config.sandboxModeEnabled) {
                  add(PaymentProvider.SANDBOX to mStrings.providerSandboxLabel)
                }
              }
              availableProviders.forEach { (provider, label) ->
                val selected = readyState.selectedProvider == provider
                FilterChip(
                  selected = selected,
                  onClick = { viewModel.selectProvider(provider) },
                  leadingIcon = {
                    Icon(
                      imageVector = Icons.Rounded.CreditCard,
                      contentDescription = null,
                      modifier = Modifier.size(16.dp),
                    )
                  },
                  label = { Text(label, maxLines = 1) },
                  colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = BurgundyPrimary,
                    selectedLabelColor = ChampagneGold,
                    selectedLeadingIconColor = ChampagneGold,
                    containerColor = VelvetSurfaceHigh,
                    labelColor = WarmMutedText,
                    iconColor = WarmMutedText,
                  ),
                  border = FilterChipDefaults.filterChipBorder(
                    enabled = true,
                    selected = selected,
                    selectedBorderColor = RoyalGold,
                    borderColor = SubtleOutline,
                  ),
                  modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("provider_chip_${provider.wireValue}"),
                )
              }
            }

            if (config.plans.monthlyActive) {
              Button(
                onClick = {
                  viewModel.startSubscriptionCheckout(SubscriptionTier.MONTHLY) { url ->
                    FirestoreMonetizationRepository.launchExternalCheckout(context, url)
                  }
                },
                enabled = !readyState.isProcessingPayment,
                colors = ButtonDefaults.buttonColors(containerColor = BurgundyPrimary, contentColor = ChampagneGold),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                  .fillMaxWidth()
                  .minimumInteractiveComponentSize()
                  .testTag("subscribe_monthly_button"),
              ) {
                Text(
                  text = mStrings.subscribeMonthlyCta(formatMad(config.plans.monthlyPriceMad)),
                  fontWeight = FontWeight.Bold,
                )
              }
            }

            if (config.plans.annualActive) {
              Button(
                onClick = {
                  viewModel.startSubscriptionCheckout(SubscriptionTier.ANNUAL) { url ->
                    FirestoreMonetizationRepository.launchExternalCheckout(context, url)
                  }
                },
                enabled = !readyState.isProcessingPayment,
                colors = ButtonDefaults.buttonColors(containerColor = RoyalGold, contentColor = ObsidianBlack),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                  .fillMaxWidth()
                  .minimumInteractiveComponentSize()
                  .testTag("subscribe_annual_button"),
              ) {
                Text(
                  text = "${mStrings.subscribeAnnualCta(formatMad(config.plans.annualPriceMad))} • ${mStrings.annualSavingsBadge}",
                  fontWeight = FontWeight.Bold,
                )
              }
            }
          }
        }
      }

      // NX Coins Packages Section
      item {
        Surface(
          shape = RoundedCornerShape(18.dp),
          color = VelvetSurface,
          border = BorderStroke(1.dp, SubtleOutline),
          modifier = Modifier
            .fillMaxWidth()
            .testTag("coin_packages_section"),
        ) {
          Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
          ) {
            Text(
              text = mStrings.coinPackagesTitle,
              style = MaterialTheme.typography.titleMedium,
              color = ChampagneGold,
              fontWeight = FontWeight.Bold,
            )
            readyState.coinPackages.forEach { pkg ->
              CoinPackageRow(
                coinPackage = pkg,
                bonusLabel = mStrings.coinPackageBonusLabel(pkg.bonusCoins),
                buyCtaLabel = mStrings.buyCoinsCta(formatMad(pkg.priceMad)),
                coinsUnit = strings.rewardCoinsUnit,
                language = language,
                enabled = !readyState.isProcessingPayment,
                onBuyClick = {
                  viewModel.startCoinPackageCheckout(pkg) { url ->
                    FirestoreMonetizationRepository.launchExternalCheckout(context, url)
                  }
                },
              )
            }
          }
        }
      }

      // Rewarded Ad Bonus Section
      if (config.ads.adsEnabled && config.ads.rewardedEnabled) {
        item {
          Surface(
            shape = RoundedCornerShape(18.dp),
            color = VelvetSurface,
            border = BorderStroke(1.dp, SubtleOutline),
            modifier = Modifier
              .fillMaxWidth()
              .testTag("rewarded_ad_card"),
          ) {
            Column(
              modifier = Modifier.padding(16.dp),
              verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
              ) {
                Icon(
                  imageVector = Icons.Rounded.PlayCircleOutline,
                  contentDescription = null,
                  tint = ChampagneGold,
                  modifier = Modifier.size(24.dp),
                )
                Column(modifier = Modifier.weight(1f)) {
                  Text(
                    text = mStrings.rewardedAdTitle,
                    style = MaterialTheme.typography.titleMedium,
                    color = IvoryText,
                    fontWeight = FontWeight.Bold,
                  )
                  Text(
                    text = mStrings.rewardedAdSubtitle(config.ads.rewardedCoinsAmount),
                    style = MaterialTheme.typography.bodySmall,
                    color = WarmMutedText,
                  )
                }
              }

              Button(
                onClick = {
                  val mgr = adsManager
                  if (mgr == null) {
                    viewModel.reportAdFailure(mStrings.rewardedAdLoadingOrFailed)
                  } else {
                    mgr.showRewardedAd(
                      activity = activity,
                      userId = readyState.userId,
                      adsConfig = config.ads,
                      onRewardEarned = { claimNonce, adUnitId ->
                        viewModel.claimRewardedAdBonus(claimNonce, adUnitId)
                      },
                      onDismissedWithoutReward = {
                        viewModel.reportAdFailure(mStrings.rewardedAdLoadingOrFailed)
                      },
                      onLoadOrShowFailed = { detail ->
                        viewModel.reportAdFailure("${mStrings.rewardedAdLoadingOrFailed} ($detail)")
                      },
                    )
                  }
                },
                enabled = !readyState.isClaimingAdReward,
                colors = ButtonDefaults.buttonColors(containerColor = RoyalGold, contentColor = ObsidianBlack),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                  .fillMaxWidth()
                  .minimumInteractiveComponentSize()
                  .testTag("watch_rewarded_ad_button"),
              ) {
                Text(
                  text = if (readyState.isClaimingAdReward) {
                    strings.unlockingInProgress
                  } else {
                    mStrings.watchRewardedAdCta
                  },
                  fontWeight = FontWeight.Bold,
                )
              }
            }
          }
        }
      }

      // Promo Code Redemption Card
      item {
        Surface(
          shape = RoundedCornerShape(18.dp),
          color = VelvetSurface,
          border = BorderStroke(1.dp, SubtleOutline),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              Icon(imageVector = Icons.Rounded.Redeem, contentDescription = null, tint = ChampagneGold)
              Text(
                text = mStrings.promoCodeTitle,
                style = MaterialTheme.typography.titleMedium,
                color = IvoryText,
                fontWeight = FontWeight.Bold,
              )
            }
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              OutlinedTextField(
                value = promoInput,
                onValueChange = { promoInput = it.uppercase(Locale.US) },
                placeholder = { Text(mStrings.promoCodeHint, color = WarmMutedText) },
                singleLine = true,
                colors = OutlinedTextFieldDefaults.colors(
                  focusedBorderColor = RoyalGold,
                  unfocusedBorderColor = SubtleOutline,
                  focusedTextColor = IvoryText,
                  unfocusedTextColor = IvoryText,
                ),
                modifier = Modifier
                  .weight(1f)
                  .testTag("promo_code_input"),
              )
              Button(
                onClick = { viewModel.claimPromoCode(promoInput) },
                enabled = promoInput.isNotBlank() && !readyState.isClaimingPromo,
                colors = ButtonDefaults.buttonColors(containerColor = BurgundyPrimary, contentColor = ChampagneGold),
                modifier = Modifier
                  .minimumInteractiveComponentSize()
                  .testTag("redeem_promo_button"),
              ) {
                Text(mStrings.redeemPromoCta, fontWeight = FontWeight.Bold)
              }
            }
          }
        }
      }
    }

    // 7-Day Daily Check-In Matrix
    item {
      Surface(
        shape = RoundedCornerShape(18.dp),
        color = VelvetSurface,
        border = BorderStroke(1.dp, SubtleOutline),
        modifier = Modifier.fillMaxWidth(),
      ) {
        Column(
          modifier = Modifier.padding(16.dp),
          verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          Text(
            text = strings.rewardsDailyCheckInTitle,
            style = MaterialTheme.typography.titleMedium,
            color = IvoryText,
          )
          Text(
            text = strings.rewardsDailyCheckInSubtitle,
            style = MaterialTheme.typography.bodySmall,
            color = WarmMutedText,
          )

          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            previewCoinMilestones.take(4).forEachIndexed { index, coins ->
              RewardDayPreviewTile(
                dayLabel = strings.rewardsDayLabel(index + 1),
                pointsLabel = "+$coins",
                modifier = Modifier.weight(1f),
              )
            }
          }
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            previewCoinMilestones.drop(4).forEachIndexed { index, coins ->
              RewardDayPreviewTile(
                dayLabel = strings.rewardsDayLabel(index + 5),
                pointsLabel = "+$coins",
                modifier = Modifier.weight(1f),
              )
            }
            Spacer(modifier = Modifier.weight(1f))
          }

          val actionState = readyState?.actionState ?: RewardsActionState()

          Button(
            onClick = viewModel::claimDailyCheckIn,
            enabled = !actionState.isClaiming,
            colors = ButtonDefaults.buttonColors(
              containerColor = RoyalGold,
              contentColor = ObsidianBlack,
            ),
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
              .fillMaxWidth()
              .minimumInteractiveComponentSize()
              .testTag("rewards_claim_checkin_button"),
          ) {
            Text(
              text = if (actionState.isClaiming) {
                strings.unlockingInProgress
              } else {
                strings.claimDailyCheckInCta
              },
              fontWeight = FontWeight.Bold,
            )
          }

          when (actionState.status) {
            DailyClaimStatus.NONE -> Unit
            DailyClaimStatus.CLAIMED_SUCCESS -> Text(
              text = "+15 ${strings.rewardCoinsUnit}",
              style = MaterialTheme.typography.bodySmall,
              color = EmeraldFree,
            )
            DailyClaimStatus.ALREADY_CLAIMED -> Text(
              text = strings.claimDailyAlreadyClaimed,
              style = MaterialTheme.typography.bodySmall,
              color = ChampagneGold,
            )
            DailyClaimStatus.BACKEND_REQUIRED -> Text(
              text = strings.unlockBackendRequiredNotice,
              style = MaterialTheme.typography.bodySmall,
              color = ChampagneGold,
            )
            DailyClaimStatus.ERROR -> Text(
              text = strings.firestoreErrorTitle,
              style = MaterialTheme.typography.bodySmall,
              color = ChampagneGold,
            )
          }
        }
      }
    }

    // Subscription History
    val subscriptions = readyState?.subscriptionHistory.orEmpty()
    if (subscriptions.isNotEmpty()) {
      item {
        Surface(
          shape = RoundedCornerShape(18.dp),
          color = VelvetSurface,
          border = BorderStroke(1.dp, SubtleOutline),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            Text(
              text = mStrings.subscriptionHistoryTitle,
              style = MaterialTheme.typography.titleMedium,
              color = ChampagneGold,
            )
            subscriptions.take(8).forEachIndexed { idx, sub ->
              if (idx > 0) HorizontalDivider(color = SubtleOutlineVariant)
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Column(modifier = Modifier.weight(1f)) {
                  Text(
                    text = "${sub.tier.wireValue.uppercase(Locale.US)} • ${sub.provider.uppercase(Locale.US)}",
                    style = MaterialTheme.typography.labelLarge,
                    color = IvoryText,
                  )
                  val exp = DateFormat.getDateInstance(DateFormat.SHORT, Locale.getDefault())
                    .format(Date(sub.expiresAtMs))
                  Text(
                    text = "${sub.status.wireValue.uppercase(Locale.US)} • ${mStrings.expiresOnLabel(exp)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = WarmMutedText,
                  )
                }
                Text(
                  text = "${formatMad(sub.amountMad)} MAD",
                  style = MaterialTheme.typography.titleSmall,
                  color = ChampagneGold,
                  fontWeight = FontWeight.Bold,
                )
              }
            }
          }
        }
      }
    }

    // Payment Sessions History
    val paymentSessions = readyState?.paymentSessions.orEmpty()
    if (paymentSessions.isNotEmpty()) {
      item {
        Surface(
          shape = RoundedCornerShape(18.dp),
          color = VelvetSurface,
          border = BorderStroke(1.dp, SubtleOutline),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            Text(
              text = mStrings.paymentHistoryTitle,
              style = MaterialTheme.typography.titleMedium,
              color = ChampagneGold,
            )
            paymentSessions.take(8).forEachIndexed { idx, session ->
              if (idx > 0) HorizontalDivider(color = SubtleOutlineVariant)
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Column(modifier = Modifier.weight(1f)) {
                  Text(
                    text = "${session.title} (${session.provider.displayLabel})",
                    style = MaterialTheme.typography.labelLarge,
                    color = IvoryText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                  )
                  Text(
                    text = "${session.status.wireValue.uppercase(Locale.US)} • ${formatMad(session.amountMad)} ${session.currency}",
                    style = MaterialTheme.typography.bodySmall,
                    color = when (session.status) {
                      PaymentSessionStatus.PAID -> EmeraldFree
                      PaymentSessionStatus.REFUNDED, PaymentSessionStatus.FAILED -> RoseError
                      else -> WarmMutedText
                    },
                  )
                }
                if (session.status == PaymentSessionStatus.PENDING) {
                  OutlinedButton(
                    onClick = { viewModel.verifyPaymentSession(session.id) },
                    border = BorderStroke(1.dp, RoyalGold),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                  ) {
                    Icon(imageVector = Icons.Rounded.Refresh, contentDescription = null, tint = ChampagneGold, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(mStrings.verifyPaymentCta, color = ChampagneGold, style = MaterialTheme.typography.labelSmall)
                  }
                }
              }
            }
          }
        }
      }
    }

    val transactions = readyState?.transactions.orEmpty()
    if (transactions.isNotEmpty()) {
      item {
        Surface(
          shape = RoundedCornerShape(18.dp),
          color = VelvetSurface,
          border = BorderStroke(1.dp, SubtleOutline),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            Text(
              text = strings.rewardTransactionsTitle,
              style = MaterialTheme.typography.titleMedium,
              color = ChampagneGold,
            )
            transactions.take(10).forEachIndexed { idx, tx ->
              if (idx > 0) {
                HorizontalDivider(color = SubtleOutlineVariant)
              }
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Column(modifier = Modifier.weight(1f)) {
                  Text(
                    text = tx.type,
                    style = MaterialTheme.typography.labelLarge,
                    color = IvoryText,
                  )
                  Text(
                    text = tx.reason,
                    style = MaterialTheme.typography.bodySmall,
                    color = WarmMutedText,
                  )
                }
                Text(
                  text = if (tx.amount >= 0) "+${tx.amount}" else "${tx.amount}",
                  style = MaterialTheme.typography.titleSmall,
                  color = if (tx.amount >= 0) EmeraldFree else ChampagneGold,
                  fontWeight = FontWeight.Bold,
                )
              }
            }
          }
        }
      }
    }

    // How it works (APK-only monetization rules)
    item {
      Surface(
        shape = RoundedCornerShape(18.dp),
        color = VelvetSurface,
        border = BorderStroke(1.dp, SubtleOutline),
        modifier = Modifier.fillMaxWidth(),
      ) {
        Column(
          modifier = Modifier.padding(16.dp),
          verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
          Text(
            text = strings.rewardsHowItWorksTitle,
            style = MaterialTheme.typography.titleMedium,
            color = ChampagneGold,
          )
          RewardRuleRow(icon = Icons.Rounded.LockOpen, text = strings.rewardsRule1)
          RewardRuleRow(icon = Icons.Rounded.AutoAwesome, text = strings.rewardsRule2)
          RewardRuleRow(icon = Icons.Rounded.Shield, text = strings.rewardsRule3)
        }
      }
    }

    item {
      HonestNoticeCard(
        title = mStrings.apkDistributionNoticeTitle,
        body = mStrings.apkDistributionNoticeBody,
      )
    }
  }
}

@Composable
private fun CoinPackageRow(
  coinPackage: CoinPackage,
  bonusLabel: String,
  buyCtaLabel: String,
  coinsUnit: String,
  language: com.example.core.i18n.AppLanguage,
  enabled: Boolean,
  onBuyClick: () -> Unit,
) {
  val lang = coinPackage.title.resolve(language)
  Surface(
    shape = RoundedCornerShape(14.dp),
    color = VelvetSurfaceHigh,
    border = BorderStroke(1.dp, if (coinPackage.badge.isNotBlank()) RoyalGold.copy(alpha = 0.7f) else SubtleOutline),
    modifier = Modifier
      .fillMaxWidth()
      .testTag("coin_package_${coinPackage.id}"),
  ) {
    Row(
      modifier = Modifier.padding(14.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.SpaceBetween,
    ) {
      Column(
        modifier = Modifier.weight(1f),
        verticalArrangement = Arrangement.spacedBy(4.dp),
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          Text(
            text = "${coinPackage.coins} $coinsUnit",
            style = MaterialTheme.typography.titleSmall,
            color = ChampagneGold,
            fontWeight = FontWeight.Bold,
          )
          if (coinPackage.badge.isNotBlank()) {
            Surface(shape = RoundedCornerShape(6.dp), color = BurgundyPrimary) {
              Text(
                text = coinPackage.badge,
                style = MaterialTheme.typography.labelSmall,
                color = ChampagneGold,
                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
              )
            }
          }
        }
        Text(
          text = lang,
          style = MaterialTheme.typography.bodySmall,
          color = IvoryText,
        )
        if (coinPackage.bonusCoins > 0L) {
          Text(
            text = bonusLabel,
            style = MaterialTheme.typography.labelSmall,
            color = EmeraldFree,
            fontWeight = FontWeight.SemiBold,
          )
        }
      }
      Spacer(modifier = Modifier.width(8.dp))
      Button(
        onClick = onBuyClick,
        enabled = enabled,
        colors = ButtonDefaults.buttonColors(containerColor = RoyalGold, contentColor = ObsidianBlack),
        shape = RoundedCornerShape(10.dp),
        modifier = Modifier.minimumInteractiveComponentSize(),
      ) {
        Text(text = buyCtaLabel, fontWeight = FontWeight.Bold, maxLines = 1)
      }
    }
  }
}

@Composable
private fun RewardDayPreviewTile(
  dayLabel: String,
  pointsLabel: String,
  modifier: Modifier = Modifier,
) {
  Surface(
    modifier = modifier,
    shape = RoundedCornerShape(12.dp),
    color = VelvetSurfaceHigh,
    border = BorderStroke(1.dp, SubtleOutline),
  ) {
    Column(
      modifier = Modifier.padding(vertical = 10.dp, horizontal = 6.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
      Text(
        text = dayLabel,
        style = MaterialTheme.typography.labelSmall,
        color = WarmMutedText,
        maxLines = 1,
        textAlign = TextAlign.Center,
      )
      Icon(
        imageVector = Icons.Rounded.CheckCircleOutline,
        contentDescription = null,
        tint = RoyalGold.copy(alpha = 0.7f),
        modifier = Modifier.size(18.dp),
      )
      Text(
        text = pointsLabel,
        style = MaterialTheme.typography.labelLarge,
        color = ChampagneGold,
        fontWeight = FontWeight.Bold,
      )
    }
  }
}

@Composable
private fun RewardRuleRow(
  icon: ImageVector,
  text: String,
) {
  Row(
    verticalAlignment = Alignment.Top,
    horizontalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    Icon(
      imageVector = icon,
      contentDescription = null,
      tint = ChampagneGold,
      modifier = Modifier
        .padding(top = 2.dp)
        .size(20.dp),
    )
    Text(
      text = text,
      style = MaterialTheme.typography.bodyMedium,
      color = IvoryText.copy(alpha = 0.9f),
    )
  }
}

private fun formatMad(amount: Double): String {
  return if (amount % 1.0 == 0.0) amount.toLong().toString() else String.format(Locale.US, "%.2f", amount)
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
  is Activity -> this
  is ContextWrapper -> baseContext.findActivity()
  else -> null
}
