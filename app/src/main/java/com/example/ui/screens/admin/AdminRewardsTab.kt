package com.example.ui.screens.admin

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.i18n.AppLanguage
import com.example.core.i18n.LocalAppStrings
import com.example.domain.model.LocalizedText
import com.example.domain.model.PromoCampaign
import com.example.ui.theme.BurgundyPrimary
import com.example.ui.theme.ChampagneGold
import com.example.ui.theme.EmeraldFree
import com.example.ui.theme.IvoryText
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.RoseError
import com.example.ui.theme.RoyalGold
import com.example.ui.theme.SubtleOutline
import com.example.ui.theme.SubtleOutlineVariant
import com.example.ui.theme.VelvetSurface
import com.example.ui.theme.VelvetSurfaceHigh
import com.example.ui.theme.WarmMutedText
import java.util.Locale

@Composable
internal fun AdminRewardsTab(
  uiState: AdminDashboardUiState,
  language: AppLanguage,
  isWide: Boolean,
  viewModel: AdminDashboardViewModel,
  modifier: Modifier = Modifier,
) {
  val strings = LocalAppStrings.current
  val overview = uiState.rewardsOverview

  var dailyCoinsText by remember(overview.config.dailyCheckInRewardCoins) {
    mutableStateOf(overview.config.dailyCheckInRewardCoins.toString())
  }
  var unlockCostText by remember(overview.config.defaultUnlockCostCoins) {
    mutableStateOf(overview.config.defaultUnlockCostCoins.toString())
  }

  var targetUid by remember(uiState.users) {
    mutableStateOf(uiState.users.firstOrNull()?.userId ?: "")
  }
  var coinDeltaText by remember { mutableStateOf("50") }
  var coinReason by remember { mutableStateOf("Admin bonus") }

  var editingCampaign by remember { mutableStateOf<PromoCampaign?>(null) }
  var showCampaignDialog by remember { mutableStateOf(false) }

  LazyColumn(
    modifier = modifier
      .fillMaxSize()
      .testTag("admin_rewards_tab"),
    contentPadding = PaddingValues(16.dp),
    verticalArrangement = Arrangement.spacedBy(16.dp),
  ) {
    // 1. Reward Economics Config + Manual Coin Grant
    item {
      if (isWide) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          RewardConfigCard(
            dailyCoinsText = dailyCoinsText,
            onDailyCoinsChange = { dailyCoinsText = it },
            unlockCostText = unlockCostText,
            onUnlockCostChange = { unlockCostText = it },
            isSaving = uiState.isSaving,
            onSave = {
              viewModel.saveRewardConfig(
                dailyRewardCoins = dailyCoinsText.toLongOrNull() ?: 15L,
                defaultUnlockCostCoins = unlockCostText.toLongOrNull() ?: 25L,
              )
            },
            modifier = Modifier.weight(1f),
          )
          GrantCoinsCard(
            uiState = uiState,
            targetUid = targetUid,
            onTargetUidChange = { targetUid = it },
            coinDeltaText = coinDeltaText,
            onCoinDeltaChange = { coinDeltaText = it },
            coinReason = coinReason,
            onCoinReasonChange = { coinReason = it },
            onGrant = {
              val delta = coinDeltaText.trim().toLongOrNull() ?: 0L
              if (targetUid.isNotBlank() && delta != 0L) {
                viewModel.adjustUserCoins(targetUid.trim(), delta, coinReason.trim())
              }
            },
            modifier = Modifier.weight(1f),
          )
        }
      } else {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
          RewardConfigCard(
            dailyCoinsText = dailyCoinsText,
            onDailyCoinsChange = { dailyCoinsText = it },
            unlockCostText = unlockCostText,
            onUnlockCostChange = { unlockCostText = it },
            isSaving = uiState.isSaving,
            onSave = {
              viewModel.saveRewardConfig(
                dailyRewardCoins = dailyCoinsText.toLongOrNull() ?: 15L,
                defaultUnlockCostCoins = unlockCostText.toLongOrNull() ?: 25L,
              )
            },
            modifier = Modifier.fillMaxWidth(),
          )
          GrantCoinsCard(
            uiState = uiState,
            targetUid = targetUid,
            onTargetUidChange = { targetUid = it },
            coinDeltaText = coinDeltaText,
            onCoinDeltaChange = { coinDeltaText = it },
            coinReason = coinReason,
            onCoinReasonChange = { coinReason = it },
            onGrant = {
              val delta = coinDeltaText.trim().toLongOrNull() ?: 0L
              if (targetUid.isNotBlank() && delta != 0L) {
                viewModel.adjustUserCoins(targetUid.trim(), delta, coinReason.trim())
              }
            },
            modifier = Modifier.fillMaxWidth(),
          )
        }
      }
    }

    // 2. Promo Campaigns
    item {
      Surface(
        shape = RoundedCornerShape(16.dp),
        color = VelvetSurface,
        border = BorderStroke(1.dp, SubtleOutline),
        modifier = Modifier.fillMaxWidth(),
      ) {
        Column(
          modifier = Modifier.padding(16.dp),
          verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
          ) {
            Text(
              text = strings.adminCampaignsTitle,
              style = MaterialTheme.typography.titleMedium,
              color = ChampagneGold,
              fontWeight = FontWeight.Bold,
            )
            Button(
              onClick = {
                editingCampaign = null
                showCampaignDialog = true
              },
              colors = ButtonDefaults.buttonColors(
                containerColor = BurgundyPrimary,
                contentColor = ChampagneGold,
              ),
              modifier = Modifier
                .minimumInteractiveComponentSize()
                .testTag("admin_add_campaign_button"),
            ) {
              Icon(imageVector = Icons.Rounded.Add, contentDescription = null)
              Spacer(modifier = Modifier.padding(horizontal = 2.dp))
              Text(strings.adminAddCampaignCta)
            }
          }

          if (overview.campaigns.isEmpty()) {
            Text(
              text = strings.adminNoAnalyticsData,
              style = MaterialTheme.typography.bodySmall,
              color = WarmMutedText,
            )
          } else {
            overview.campaigns.forEachIndexed { idx, campaign ->
              if (idx > 0) HorizontalDivider(color = SubtleOutlineVariant)
              Row(
                modifier = Modifier
                  .fillMaxWidth()
                  .padding(vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
              ) {
                Column(modifier = Modifier.weight(1f)) {
                  Text(
                    text = campaign.title.resolve(language).ifBlank { campaign.code },
                    style = MaterialTheme.typography.titleSmall,
                    color = IvoryText,
                    fontWeight = FontWeight.SemiBold,
                  )
                  Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    AdminStatusBadge(text = campaign.code, isGold = true)
                    AdminStatusBadge(text = "+${campaign.bonusCoins} ${strings.rewardCoinsUnit}", isPositive = true)
                    AdminStatusBadge(
                      text = if (campaign.active) strings.adminUserStatusActive else strings.adminStatusDraft,
                      isPositive = campaign.active,
                    )
                  }
                }
                OutlinedButton(
                  onClick = {
                    editingCampaign = campaign
                    showCampaignDialog = true
                  },
                  border = BorderStroke(1.dp, SubtleOutline),
                  modifier = Modifier.minimumInteractiveComponentSize(),
                ) {
                  Text(strings.detailsLabel, color = ChampagneGold)
                }
              }
            }
          }
        }
      }
    }

    // 3. Recent Reward Transactions Ledger
    item {
      Text(
        text = strings.adminRecentTransactionsTitle,
        style = MaterialTheme.typography.titleMedium,
        color = ChampagneGold,
        fontWeight = FontWeight.Bold,
      )
    }

    if (overview.transactions.isEmpty()) {
      item {
        Text(
          text = strings.adminNoAnalyticsData,
          style = MaterialTheme.typography.bodySmall,
          color = WarmMutedText,
        )
      }
    } else {
      items(overview.transactions.take(30), key = { it.id }) { tx ->
        Surface(
          shape = RoundedCornerShape(12.dp),
          color = VelvetSurface,
          border = BorderStroke(1.dp, SubtleOutlineVariant),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
          ) {
            Column(modifier = Modifier.weight(1f)) {
              Text(
                text = tx.reason.ifBlank { tx.type },
                style = MaterialTheme.typography.bodyMedium,
                color = IvoryText,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
              Text(
                text = "${tx.userId.take(12)} • ${tx.type}",
                style = MaterialTheme.typography.labelSmall,
                color = WarmMutedText,
                maxLines = 1,
              )
            }
            val sign = if (tx.amount >= 0) "+" else ""
            Text(
              text = "$sign${tx.amount} ${strings.rewardCoinsUnit}",
              style = MaterialTheme.typography.labelLarge,
              fontWeight = FontWeight.Bold,
              color = if (tx.amount >= 0) EmeraldFree else RoseError,
            )
          }
        }
      }
    }
  }

  if (showCampaignDialog) {
    PromoCampaignDialog(
      initial = editingCampaign,
      isSaving = uiState.isSaving,
      onDismiss = { showCampaignDialog = false },
      onSave = { campaign ->
        viewModel.savePromoCampaign(campaign)
        showCampaignDialog = false
      },
    )
  }
}

@Composable
private fun RewardConfigCard(
  dailyCoinsText: String,
  onDailyCoinsChange: (String) -> Unit,
  unlockCostText: String,
  onUnlockCostChange: (String) -> Unit,
  isSaving: Boolean,
  onSave: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val strings = LocalAppStrings.current
  Surface(
    shape = RoundedCornerShape(16.dp),
    color = VelvetSurface,
    border = BorderStroke(1.dp, RoyalGold.copy(alpha = 0.45f)),
    modifier = modifier,
  ) {
    Column(
      modifier = Modifier.padding(16.dp),
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      OutlinedTextField(
        value = dailyCoinsText,
        onValueChange = onDailyCoinsChange,
        label = { Text(strings.adminDailyRewardAmountLabel) },
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        singleLine = true,
        colors = adminFieldColors(),
        modifier = Modifier.fillMaxWidth(),
      )
      OutlinedTextField(
        value = unlockCostText,
        onValueChange = onUnlockCostChange,
        label = { Text(strings.adminDefaultUnlockCostLabel) },
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        singleLine = true,
        colors = adminFieldColors(),
        modifier = Modifier.fillMaxWidth(),
      )
      Button(
        onClick = onSave,
        enabled = !isSaving,
        colors = ButtonDefaults.buttonColors(
          containerColor = RoyalGold,
          contentColor = ObsidianBlack,
        ),
        modifier = Modifier
          .fillMaxWidth()
          .minimumInteractiveComponentSize()
          .testTag("admin_save_reward_config_button"),
      ) {
        Text(strings.adminSaveRewardConfigCta, fontWeight = FontWeight.Bold)
      }
    }
  }
}

@Composable
private fun GrantCoinsCard(
  uiState: AdminDashboardUiState,
  targetUid: String,
  onTargetUidChange: (String) -> Unit,
  coinDeltaText: String,
  onCoinDeltaChange: (String) -> Unit,
  coinReason: String,
  onCoinReasonChange: (String) -> Unit,
  onGrant: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val strings = LocalAppStrings.current
  Surface(
    shape = RoundedCornerShape(16.dp),
    color = VelvetSurface,
    border = BorderStroke(1.dp, SubtleOutline),
    modifier = modifier,
  ) {
    Column(
      modifier = Modifier.padding(16.dp),
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Text(
        text = strings.adminGrantCoinsTitle,
        style = MaterialTheme.typography.titleMedium,
        color = ChampagneGold,
        fontWeight = FontWeight.Bold,
      )
      if (uiState.users.isNotEmpty()) {
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
          horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          uiState.users.take(8).forEach { user ->
            val selected = targetUid == user.userId
            FilterChip(
              selected = selected,
              onClick = { onTargetUidChange(user.userId) },
              label = { Text(user.displayName.ifBlank { user.userId.take(8) }) },
              colors = FilterChipDefaults.filterChipColors(
                selectedContainerColor = BurgundyPrimary,
                selectedLabelColor = ChampagneGold,
                containerColor = VelvetSurfaceHigh,
                labelColor = WarmMutedText,
              ),
              modifier = Modifier.minimumInteractiveComponentSize(),
            )
          }
        }
      }
      OutlinedTextField(
        value = targetUid,
        onValueChange = onTargetUidChange,
        label = { Text("UID") },
        singleLine = true,
        colors = adminFieldColors(),
        modifier = Modifier.fillMaxWidth(),
      )
      Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedTextField(
          value = coinDeltaText,
          onValueChange = onCoinDeltaChange,
          label = { Text(strings.adminGrantCoinsDeltaLabel) },
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
          singleLine = true,
          colors = adminFieldColors(),
          modifier = Modifier.weight(1f),
        )
        OutlinedTextField(
          value = coinReason,
          onValueChange = onCoinReasonChange,
          label = { Text(strings.adminGrantCoinsReasonLabel) },
          singleLine = true,
          colors = adminFieldColors(),
          modifier = Modifier.weight(1.4f),
        )
      }
      Button(
        onClick = onGrant,
        enabled = !uiState.isSaving && targetUid.isNotBlank(),
        colors = ButtonDefaults.buttonColors(
          containerColor = BurgundyPrimary,
          contentColor = ChampagneGold,
        ),
        modifier = Modifier
          .fillMaxWidth()
          .minimumInteractiveComponentSize()
          .testTag("admin_grant_coins_button"),
      ) {
        Text(strings.adminGrantCoinsCta, fontWeight = FontWeight.Bold)
      }
    }
  }
}

@Composable
private fun PromoCampaignDialog(
  initial: PromoCampaign?,
  isSaving: Boolean,
  onDismiss: () -> Unit,
  onSave: (PromoCampaign) -> Unit,
) {
  val strings = LocalAppStrings.current
  var code by remember { mutableStateOf(initial?.code ?: "MAGHREB2026") }
  var bonusText by remember { mutableStateOf((initial?.bonusCoins ?: 50L).toString()) }
  var titleDarija by remember { mutableStateOf(initial?.title?.darija ?: "عرض خاص") }
  var titleArabic by remember { mutableStateOf(initial?.title?.arabic ?: "عرض خاص") }
  var titleFrench by remember { mutableStateOf(initial?.title?.french ?: "Offre Spéciale") }
  var active by remember { mutableStateOf(initial?.active ?: true) }

  AlertDialog(
    onDismissRequest = onDismiss,
    containerColor = VelvetSurface,
    title = {
      Text(strings.adminAddCampaignCta, color = ChampagneGold, fontWeight = FontWeight.Bold)
    },
    text = {
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        OutlinedTextField(
          value = code,
          onValueChange = { code = it },
          label = { Text(strings.adminCampaignCodeLabel) },
          singleLine = true,
          colors = adminFieldColors(),
          modifier = Modifier.fillMaxWidth(),
        )
        OutlinedTextField(
          value = bonusText,
          onValueChange = { bonusText = it },
          label = { Text(strings.adminCampaignBonusLabel) },
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
          singleLine = true,
          colors = adminFieldColors(),
          modifier = Modifier.fillMaxWidth(),
        )
        OutlinedTextField(
          value = titleDarija,
          onValueChange = { titleDarija = it },
          label = { Text(strings.adminFieldTitleDarija) },
          singleLine = true,
          colors = adminFieldColors(),
          modifier = Modifier.fillMaxWidth(),
        )
        OutlinedTextField(
          value = titleArabic,
          onValueChange = { titleArabic = it },
          label = { Text(strings.adminFieldTitleArabic) },
          singleLine = true,
          colors = adminFieldColors(),
          modifier = Modifier.fillMaxWidth(),
        )
        OutlinedTextField(
          value = titleFrench,
          onValueChange = { titleFrench = it },
          label = { Text(strings.adminFieldTitleFrench) },
          singleLine = true,
          colors = adminFieldColors(),
          modifier = Modifier.fillMaxWidth(),
        )
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          Text(strings.adminCampaignActiveToggle, color = IvoryText)
          Switch(
            checked = active,
            onCheckedChange = { active = it },
            colors = SwitchDefaults.colors(
              checkedThumbColor = ObsidianBlack,
              checkedTrackColor = RoyalGold,
            ),
          )
        }
      }
    },
    confirmButton = {
      Button(
        onClick = {
          val cleanCode = code.trim().uppercase(Locale.US).ifBlank { "PROMO" }
          val id = initial?.id ?: cleanCode.lowercase(Locale.US).replace(Regex("[^a-z0-9_-]"), "_")
          onSave(
            PromoCampaign(
              id = id,
              title = LocalizedText(titleDarija.trim(), titleArabic.trim(), titleFrench.trim()),
              code = cleanCode,
              bonusCoins = bonusText.toLongOrNull()?.coerceAtLeast(1L) ?: 25L,
              active = active,
            )
          )
        },
        enabled = !isSaving && code.isNotBlank(),
        colors = ButtonDefaults.buttonColors(
          containerColor = RoyalGold,
          contentColor = ObsidianBlack,
        ),
      ) {
        Text(strings.adminSaveDramaCta, fontWeight = FontWeight.Bold)
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) {
        Text(strings.closeLabel, color = ChampagneGold)
      }
    },
  )
}

@Composable
internal fun adminFieldColors() = OutlinedTextFieldDefaults.colors(
  focusedBorderColor = RoyalGold,
  unfocusedBorderColor = SubtleOutline,
  focusedTextColor = IvoryText,
  unfocusedTextColor = IvoryText,
  focusedLabelColor = ChampagneGold,
  unfocusedLabelColor = WarmMutedText,
  focusedContainerColor = VelvetSurfaceHigh,
  unfocusedContainerColor = VelvetSurfaceHigh,
)
