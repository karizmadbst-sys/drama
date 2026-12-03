package com.example.ui.screens.admin

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.Analytics
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.People
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Subscriptions
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.designsystem.HonestNoticeCard
import com.example.core.i18n.AppLanguage
import com.example.core.i18n.LocalAppStrings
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

@Composable
fun AdminDashboardScreen(
  viewModel: AdminDashboardViewModel,
  language: AppLanguage,
  onBackClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val uiState by viewModel.uiState.collectAsStateWithLifecycle()
  val strings = LocalAppStrings.current

  Column(
    modifier = modifier
      .fillMaxSize()
      .background(ObsidianBlack)
      .windowInsetsPadding(WindowInsets.statusBars)
      .windowInsetsPadding(WindowInsets.navigationBars)
      .testTag("admin_dashboard_screen"),
  ) {
    // Top Header Bar
    Surface(
      color = VelvetSurface,
      border = BorderStroke(1.dp, SubtleOutlineVariant),
      modifier = Modifier.fillMaxWidth(),
    ) {
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .background(
            Brush.horizontalGradient(
              listOf(BurgundyDeep.copy(alpha = 0.65f), VelvetSurface)
            )
          )
          .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        IconButton(
          onClick = onBackClick,
          modifier = Modifier
            .size(48.dp)
            .testTag("admin_back_button"),
        ) {
          Icon(
            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
            contentDescription = strings.backContentDescription,
            tint = ChampagneGold,
          )
        }

        Icon(
          imageVector = Icons.Rounded.AdminPanelSettings,
          contentDescription = null,
          tint = RoyalGold,
          modifier = Modifier.size(24.dp),
        )

        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = strings.adminEntryTitle,
            style = MaterialTheme.typography.titleMedium,
            color = IvoryText,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
          Text(
            text = strings.brandName,
            style = MaterialTheme.typography.labelSmall,
            color = ChampagneGold,
            maxLines = 1,
          )
        }

        if (uiState.isAdminAuthorized) {
          IconButton(
            onClick = { viewModel.loadAllAdminData() },
            enabled = !uiState.isLoading,
            modifier = Modifier
              .size(48.dp)
              .testTag("admin_refresh_button"),
          ) {
            if (uiState.isLoading || uiState.isSaving) {
              CircularProgressIndicator(
                color = ChampagneGold,
                strokeWidth = 2.dp,
                modifier = Modifier.size(20.dp),
              )
            } else {
              Icon(
                imageVector = Icons.Rounded.Refresh,
                contentDescription = strings.retryLabel,
                tint = ChampagneGold,
              )
            }
          }
        }
      }
    }

    when {
      uiState.isCheckingClaim -> {
        Box(
          modifier = Modifier.fillMaxSize(),
          contentAlignment = Alignment.Center,
        ) {
          CircularProgressIndicator(color = RoyalGold)
        }
      }

      !uiState.isAdminAuthorized -> {
        Box(
          modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
          contentAlignment = Alignment.Center,
        ) {
          Surface(
            shape = RoundedCornerShape(20.dp),
            color = VelvetSurface,
            border = BorderStroke(1.dp, RoseError.copy(alpha = 0.6f)),
            modifier = Modifier.fillMaxWidth(),
          ) {
            Column(
              modifier = Modifier.padding(24.dp),
              verticalArrangement = Arrangement.spacedBy(12.dp),
              horizontalAlignment = Alignment.CenterHorizontally,
            ) {
              Icon(
                imageVector = Icons.Rounded.Block,
                contentDescription = null,
                tint = RoseError,
                modifier = Modifier.size(48.dp),
              )
              Text(
                text = strings.adminAccessDeniedTitle,
                style = MaterialTheme.typography.titleLarge,
                color = IvoryText,
                fontWeight = FontWeight.Bold,
              )
              Text(
                text = strings.adminAccessDeniedBody,
                style = MaterialTheme.typography.bodyMedium,
                color = WarmMutedText,
              )
              Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedButton(
                  onClick = { viewModel.verifyClaimAndLoad(forceRefresh = true) },
                  border = BorderStroke(1.dp, RoyalGold),
                  modifier = Modifier.minimumInteractiveComponentSize(),
                ) {
                  Text(strings.adminRefreshClaimsCta, color = ChampagneGold)
                }
                Button(
                  onClick = onBackClick,
                  colors = ButtonDefaults.buttonColors(
                    containerColor = BurgundyPrimary,
                    contentColor = IvoryText,
                  ),
                  modifier = Modifier.minimumInteractiveComponentSize(),
                ) {
                  Text(strings.backContentDescription)
                }
              }
            }
          }
        }
      }

      else -> {
        // Admin Section Tabs
        AdminTabRow(
          activeTab = uiState.activeTab,
          onSelectTab = viewModel::selectTab,
        )
        HorizontalDivider(color = SubtleOutlineVariant)

        // Feedback Banners
        if (uiState.requiresBackendNotice) {
          Box(modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
            HonestNoticeCard(
              title = strings.adminEntryTitle,
              body = strings.adminBackendRequiredWarning,
            )
          }
        }

        uiState.errorMessage?.let { err ->
          Surface(
            color = BurgundyDeep,
            border = BorderStroke(1.dp, RoseError),
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
              .fillMaxWidth()
              .padding(horizontal = 16.dp, vertical = 6.dp),
          ) {
            Row(
              modifier = Modifier.padding(12.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.SpaceBetween,
            ) {
              Text(
                text = err,
                style = MaterialTheme.typography.bodySmall,
                color = IvoryText,
                modifier = Modifier.weight(1f),
              )
              OutlinedButton(
                onClick = viewModel::clearBanners,
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
              ) {
                Text(strings.closeLabel, color = ChampagneGold)
              }
            }
          }
        }

        uiState.statusMessage?.let { msg ->
          Surface(
            color = EmeraldContainer,
            border = BorderStroke(1.dp, EmeraldFree.copy(alpha = 0.7f)),
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
              .fillMaxWidth()
              .padding(horizontal = 16.dp, vertical = 6.dp),
          ) {
            Row(
              modifier = Modifier.padding(12.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              Icon(
                imageVector = Icons.Rounded.CheckCircle,
                contentDescription = null,
                tint = EmeraldFree,
                modifier = Modifier.size(18.dp),
              )
              Text(
                text = if (msg in setOf("SAVED", "UPDATED", "DELETED", "EPISODE_SAVED", "REORDERED", "REWARD_CONFIG_SAVED", "CAMPAIGN_SAVED", "COINS_UPDATED", "USER_UPDATED")) {
                  strings.adminActionSuccessMessage
                } else {
                  msg
                },
                style = MaterialTheme.typography.bodySmall,
                color = IvoryText,
                modifier = Modifier.weight(1f),
              )
              OutlinedButton(
                onClick = viewModel::clearBanners,
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
              ) {
                Text(strings.closeLabel, color = EmeraldFree)
              }
            }
          }
        }

        BoxWithConstraints(
          modifier = Modifier
            .weight(1f)
            .fillMaxWidth(),
        ) {
          val isWide = maxWidth >= 700.dp
          when (uiState.activeTab) {
            AdminTab.ANALYTICS -> AdminAnalyticsTab(
              uiState = uiState,
              isWide = isWide,
            )
            AdminTab.DRAMAS -> AdminDramasTab(
              uiState = uiState,
              language = language,
              isWide = isWide,
              viewModel = viewModel,
            )
            AdminTab.EPISODES_MEDIA -> AdminEpisodesMediaTab(
              uiState = uiState,
              language = language,
              isWide = isWide,
              viewModel = viewModel,
            )
            AdminTab.MONETIZATION -> AdminMonetizationTab(
              uiState = uiState,
              language = language,
              isWide = isWide,
              viewModel = viewModel,
            )
            AdminTab.USERS -> AdminUsersTab(
              uiState = uiState,
              isWide = isWide,
              viewModel = viewModel,
            )
          }
        }
      }
    }
  }
}

@Composable
private fun AdminTabRow(
  activeTab: AdminTab,
  onSelectTab: (AdminTab) -> Unit,
) {
  val strings = LocalAppStrings.current
  val items: List<Triple<AdminTab, String, ImageVector>> = listOf(
    Triple(AdminTab.ANALYTICS, strings.adminTabAnalytics, Icons.Rounded.Analytics),
    Triple(AdminTab.DRAMAS, strings.adminTabDramas, Icons.Rounded.Movie),
    Triple(AdminTab.EPISODES_MEDIA, strings.adminTabEpisodes, Icons.Rounded.Subscriptions),
    Triple(AdminTab.MONETIZATION, strings.monetization.adminTabMonetization, Icons.Rounded.Payments),
    Triple(AdminTab.USERS, strings.adminTabUsers, Icons.Rounded.People),
  )

  Row(
    modifier = Modifier
      .fillMaxWidth()
      .background(VelvetSurface)
      .horizontalScroll(rememberScrollState())
      .padding(horizontal = 12.dp, vertical = 8.dp),
    horizontalArrangement = Arrangement.spacedBy(8.dp),
  ) {
    items.forEach { (tab, label, icon) ->
      val selected = tab == activeTab
      FilterChip(
        selected = selected,
        onClick = { onSelectTab(tab) },
        leadingIcon = {
          Icon(
            imageVector = icon,
            contentDescription = null,
            modifier = Modifier.size(18.dp),
          )
        },
        label = {
          Text(
            text = label,
            maxLines = 1,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
          )
        },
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
          .testTag("admin_tab_${tab.name.lowercase()}"),
      )
    }
  }
}

@Composable
internal fun AdminPaginationBar(
  currentPage: Int,
  totalPages: Int,
  onPrev: () -> Unit,
  onNext: () -> Unit,
) {
  val strings = LocalAppStrings.current
  if (totalPages <= 1) return
  Row(
    modifier = Modifier
      .fillMaxWidth()
      .padding(vertical = 8.dp),
    horizontalArrangement = Arrangement.SpaceBetween,
    verticalAlignment = Alignment.CenterVertically,
  ) {
    OutlinedButton(
      onClick = onPrev,
      enabled = currentPage > 1,
      border = BorderStroke(1.dp, SubtleOutline),
      modifier = Modifier.minimumInteractiveComponentSize(),
    ) {
      Text(strings.adminPrevPageCta, color = if (currentPage > 1) ChampagneGold else WarmMutedText)
    }
    Text(
      text = strings.adminPaginationLabel(currentPage, totalPages),
      style = MaterialTheme.typography.labelLarge,
      color = IvoryText,
    )
    OutlinedButton(
      onClick = onNext,
      enabled = currentPage < totalPages,
      border = BorderStroke(1.dp, SubtleOutline),
      modifier = Modifier.minimumInteractiveComponentSize(),
    ) {
      Text(strings.adminNextPageCta, color = if (currentPage < totalPages) ChampagneGold else WarmMutedText)
    }
  }
}

@Composable
internal fun AdminStatusBadge(
  text: String,
  isPositive: Boolean = false,
  isError: Boolean = false,
  isGold: Boolean = false,
) {
  val bg = when {
    isPositive -> EmeraldContainer
    isError -> BurgundyDeep
    isGold -> GoldContainer
    else -> VelvetSurfaceHigh
  }
  val border = when {
    isPositive -> EmeraldFree.copy(alpha = 0.7f)
    isError -> RoseError.copy(alpha = 0.7f)
    isGold -> RoyalGold.copy(alpha = 0.7f)
    else -> SubtleOutline
  }
  val fg = when {
    isPositive -> EmeraldFree
    isError -> RoseError
    isGold -> ChampagneGold
    else -> WarmMutedText
  }
  Surface(
    shape = RoundedCornerShape(6.dp),
    color = bg,
    border = BorderStroke(0.8.dp, border),
  ) {
    Text(
      text = text,
      style = MaterialTheme.typography.labelSmall,
      color = fg,
      maxLines = 1,
      overflow = TextOverflow.Ellipsis,
      modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
    )
  }
}
