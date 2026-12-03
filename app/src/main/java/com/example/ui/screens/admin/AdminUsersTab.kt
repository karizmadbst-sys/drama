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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Search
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
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.i18n.LocalAppStrings
import com.example.domain.model.AdminUserSummary
import com.example.ui.theme.BurgundyDeep
import com.example.ui.theme.BurgundyPrimary
import com.example.ui.theme.ChampagneGold
import com.example.ui.theme.EmeraldFree
import com.example.ui.theme.IvoryText
import com.example.ui.theme.RoseError
import com.example.ui.theme.RoyalGold
import com.example.ui.theme.SubtleOutline
import com.example.ui.theme.SubtleOutlineVariant
import com.example.ui.theme.VelvetSurface
import com.example.ui.theme.VelvetSurfaceHigh
import com.example.ui.theme.WarmMutedText

@Composable
internal fun AdminUsersTab(
  uiState: AdminDashboardUiState,
  isWide: Boolean,
  viewModel: AdminDashboardViewModel,
  modifier: Modifier = Modifier,
) {
  val strings = LocalAppStrings.current
  val users = uiState.pagedUsers

  LazyColumn(
    modifier = modifier
      .fillMaxSize()
      .testTag("admin_users_tab"),
    contentPadding = PaddingValues(16.dp),
    verticalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    item {
      Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        OutlinedTextField(
          value = uiState.userSearchQuery,
          onValueChange = viewModel::updateUserSearch,
          placeholder = { Text(strings.adminUsersSearchHint, color = WarmMutedText) },
          leadingIcon = {
            Icon(imageVector = Icons.Rounded.Search, contentDescription = null, tint = ChampagneGold)
          },
          singleLine = true,
          colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = RoyalGold,
            unfocusedBorderColor = SubtleOutline,
            focusedTextColor = IvoryText,
            unfocusedTextColor = IvoryText,
            focusedContainerColor = VelvetSurface,
            unfocusedContainerColor = VelvetSurface,
          ),
          shape = RoundedCornerShape(12.dp),
          modifier = Modifier
            .fillMaxWidth()
            .testTag("admin_users_search_input"),
        )

        Row(
          modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          val filters = listOf(
            null to strings.adminFilterAllStatuses,
            "active" to strings.adminUserStatusActive,
            "suspended" to strings.adminUserStatusSuspended,
          )
          filters.forEach { (statusValue, label) ->
            val selected = uiState.userStatusFilter == statusValue
            FilterChip(
              selected = selected,
              onClick = { viewModel.updateUserStatusFilter(statusValue) },
              label = { Text(label) },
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
    }

    if (users.isEmpty()) {
      item {
        Surface(
          shape = RoundedCornerShape(14.dp),
          color = VelvetSurface,
          border = BorderStroke(1.dp, SubtleOutline),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Text(
            text = strings.adminNoAnalyticsData,
            style = MaterialTheme.typography.bodyMedium,
            color = WarmMutedText,
            modifier = Modifier.padding(18.dp),
          )
        }
      }
    } else if (isWide) {
      items(users.chunked(2)) { pair ->
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          pair.forEach { user ->
            AdminUserCard(
              user = user,
              isSaving = uiState.isSaving,
              onViewActivity = { viewModel.loadUserActivity(user.userId) },
              onToggleStatus = { nextStatus -> viewModel.moderateUser(user.userId, nextStatus) },
              modifier = Modifier.weight(1f),
            )
          }
          if (pair.size == 1) Spacer(modifier = Modifier.weight(1f))
        }
      }
    } else {
      items(users, key = { it.userId }) { user ->
        AdminUserCard(
          user = user,
          isSaving = uiState.isSaving,
          onViewActivity = { viewModel.loadUserActivity(user.userId) },
          onToggleStatus = { nextStatus -> viewModel.moderateUser(user.userId, nextStatus) },
          modifier = Modifier.fillMaxWidth(),
        )
      }
    }

    item {
      AdminPaginationBar(
        currentPage = uiState.userPage,
        totalPages = uiState.totalUserPages,
        onPrev = { viewModel.setUserPage(uiState.userPage - 1) },
        onNext = { viewModel.setUserPage(uiState.userPage + 1) },
      )
    }
  }

  uiState.selectedUserActivity?.let { activity ->
    AlertDialog(
      onDismissRequest = viewModel::dismissUserActivity,
      containerColor = VelvetSurface,
      title = {
        Text(
          text = strings.adminUserActivityTitle,
          color = ChampagneGold,
          fontWeight = FontWeight.Bold,
        )
      },
      text = {
        Column(
          modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState()),
          verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          Text(
            text = "UID: ${activity.targetUserId}",
            style = MaterialTheme.typography.labelSmall,
            color = WarmMutedText,
          )
          Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            AdminStatusBadge(text = "${activity.favoritesCount} fav", isGold = true)
            AdminStatusBadge(text = "${activity.completedEpisodesCount} done", isPositive = true)
          }
          HorizontalDivider(color = SubtleOutlineVariant)
          if (activity.recentWatchProgress.isEmpty()) {
            Text(
              text = strings.adminNoAnalyticsData,
              style = MaterialTheme.typography.bodySmall,
              color = WarmMutedText,
            )
          }
          activity.recentWatchProgress.take(8).forEach { wp ->
            Surface(
              shape = RoundedCornerShape(8.dp),
              color = VelvetSurfaceHigh,
              modifier = Modifier.fillMaxWidth(),
            ) {
              Row(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
              ) {
                Text(
                  text = "${wp.dramaId} • ${strings.episodeShortPrefix(wp.episodeNumber)}",
                  style = MaterialTheme.typography.bodySmall,
                  color = IvoryText,
                  modifier = Modifier.weight(1f),
                )
                Text(
                  text = "${(wp.progressFraction * 100).toInt()}%",
                  style = MaterialTheme.typography.labelSmall,
                  color = ChampagneGold,
                )
              }
            }
          }
        }
      },
      confirmButton = {
        TextButton(onClick = viewModel::dismissUserActivity) {
          Text(strings.closeLabel, color = ChampagneGold)
        }
      },
    )
  }
}

@Composable
private fun AdminUserCard(
  user: AdminUserSummary,
  isSaving: Boolean,
  onViewActivity: () -> Unit,
  onToggleStatus: (String) -> Unit,
  modifier: Modifier = Modifier,
) {
  val strings = LocalAppStrings.current
  val isSuspended = user.accountStatus.equals("suspended", ignoreCase = true)

  Surface(
    shape = RoundedCornerShape(16.dp),
    color = VelvetSurface,
    border = BorderStroke(1.dp, if (isSuspended) RoseError.copy(alpha = 0.6f) else SubtleOutline),
    modifier = modifier,
  ) {
    Column(
      modifier = Modifier.padding(14.dp),
      verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = user.displayName.ifBlank { user.userId },
            style = MaterialTheme.typography.titleSmall,
            color = IvoryText,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
          if (!user.email.isNullOrBlank()) {
            Text(
              text = user.email,
              style = MaterialTheme.typography.bodySmall,
              color = WarmMutedText,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          }
        }
        AdminStatusBadge(
          text = if (isSuspended) strings.adminUserStatusSuspended else strings.adminUserStatusActive,
          isPositive = !isSuspended,
          isError = isSuspended,
        )
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        AdminStatusBadge(text = user.preferredLanguage.uppercase())
        Text(
          text = "UID: ${user.userId.take(10)}",
          style = MaterialTheme.typography.labelSmall,
          color = WarmMutedText,
          maxLines = 1,
        )
      }

      Spacer(modifier = Modifier.height(2.dp))

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        OutlinedButton(
          onClick = onViewActivity,
          border = BorderStroke(1.dp, RoyalGold.copy(alpha = 0.7f)),
          modifier = Modifier
            .weight(1f)
            .minimumInteractiveComponentSize(),
        ) {
          Text(
            text = strings.adminViewActivityCta,
            color = ChampagneGold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }
        Button(
          onClick = { onToggleStatus(if (isSuspended) "active" else "suspended") },
          enabled = !isSaving,
          colors = ButtonDefaults.buttonColors(
            containerColor = if (isSuspended) EmeraldFree.copy(alpha = 0.2f) else BurgundyDeep,
            contentColor = if (isSuspended) EmeraldFree else RoseError,
          ),
          border = BorderStroke(1.dp, if (isSuspended) EmeraldFree else RoseError),
          modifier = Modifier
            .weight(1f)
            .minimumInteractiveComponentSize()
            .testTag("admin_user_moderate_${user.userId}"),
        ) {
          Text(
            text = if (isSuspended) strings.adminReactivateUserCta else strings.adminSuspendUserCta,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }
      }
    }
  }
}
