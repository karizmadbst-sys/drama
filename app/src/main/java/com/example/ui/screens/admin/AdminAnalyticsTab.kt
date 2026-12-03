package com.example.ui.screens.admin

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.i18n.LocalAppStrings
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

private data class MetricTile(
  val label: String,
  val value: String,
  val accentGold: Boolean = false,
  val accentPositive: Boolean = false,
  val accentError: Boolean = false,
)

@Composable
internal fun AdminAnalyticsTab(
  uiState: AdminDashboardUiState,
  isWide: Boolean,
  modifier: Modifier = Modifier,
) {
  val strings = LocalAppStrings.current
  val a = uiState.analytics

  val metrics = listOf(
    MetricTile(strings.adminMetricTotalUsers, a.totalUsers.toString(), accentGold = true),
    MetricTile(strings.adminMetricActiveUsers, a.activeUsers30d.toString(), accentPositive = true),
    MetricTile(strings.adminMetricSuspendedUsers, a.suspendedUsers.toString(), accentError = a.suspendedUsers > 0),
    MetricTile(strings.adminMetricTotalDramas, a.totalDramas.toString()),
    MetricTile(strings.adminMetricPublishedDramas, a.publishedDramas.toString(), accentPositive = true),
    MetricTile(strings.adminMetricTotalEpisodes, a.totalEpisodes.toString()),
    MetricTile(strings.adminMetricWatchEvents, a.totalWatchEvents.toString(), accentGold = true),
    MetricTile(strings.adminMetricCompletedEpisodes, a.completedEpisodesCount.toString(), accentPositive = true),
  )

  val columns = if (isWide) 4 else 2
  val metricRows = metrics.chunked(columns)

  LazyColumn(
    modifier = modifier
      .fillMaxSize()
      .testTag("admin_analytics_tab"),
    contentPadding = PaddingValues(16.dp),
    verticalArrangement = Arrangement.spacedBy(14.dp),
  ) {
    items(metricRows) { rowItems ->
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        rowItems.forEach { metric ->
          Surface(
            shape = RoundedCornerShape(14.dp),
            color = VelvetSurface,
            border = BorderStroke(
              1.dp,
              when {
                metric.accentGold -> RoyalGold.copy(alpha = 0.55f)
                metric.accentError -> RoseError.copy(alpha = 0.55f)
                metric.accentPositive -> EmeraldFree.copy(alpha = 0.45f)
                else -> SubtleOutline
              },
            ),
            modifier = Modifier.weight(1f),
          ) {
            Column(
              modifier = Modifier.padding(14.dp),
              verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
              Text(
                text = metric.label,
                style = MaterialTheme.typography.labelMedium,
                color = WarmMutedText,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
              )
              Text(
                text = metric.value,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = when {
                  metric.accentGold -> ChampagneGold
                  metric.accentError -> RoseError
                  metric.accentPositive -> EmeraldFree
                  else -> IvoryText
                },
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
            }
          }
        }
        repeat(columns - rowItems.size) {
          Spacer(modifier = Modifier.weight(1f))
        }
      }
    }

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
          Text(
            text = strings.adminTopDramasTitle,
            style = MaterialTheme.typography.titleMedium,
            color = ChampagneGold,
            fontWeight = FontWeight.Bold,
          )
          if (a.topDramas.isEmpty()) {
            Text(
              text = strings.adminNoAnalyticsData,
              style = MaterialTheme.typography.bodySmall,
              color = WarmMutedText,
            )
          } else {
            a.topDramas.forEachIndexed { idx, item ->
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
                    text = "${idx + 1}. ${item.title}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = IvoryText,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                  )
                  Text(
                    text = item.dramaId,
                    style = MaterialTheme.typography.labelSmall,
                    color = WarmMutedText,
                  )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                  AdminStatusBadge(text = "${item.watchCount} views", isGold = true)
                  AdminStatusBadge(text = "${item.completionCount} done", isPositive = true)
                }
              }
            }
          }
        }
      }
    }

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
          Text(
            text = strings.adminTopEpisodesTitle,
            style = MaterialTheme.typography.titleMedium,
            color = ChampagneGold,
            fontWeight = FontWeight.Bold,
          )
          if (a.topEpisodes.isEmpty()) {
            Text(
              text = strings.adminNoAnalyticsData,
              style = MaterialTheme.typography.bodySmall,
              color = WarmMutedText,
            )
          } else {
            a.topEpisodes.forEachIndexed { idx, item ->
              if (idx > 0) HorizontalDivider(color = SubtleOutlineVariant)
              Surface(
                shape = RoundedCornerShape(10.dp),
                color = VelvetSurfaceHigh,
                modifier = Modifier.fillMaxWidth(),
              ) {
                Row(
                  modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                  Column(modifier = Modifier.weight(1f)) {
                    Text(
                      text = "${item.dramaTitle} • ${strings.episodeShortPrefix(item.episodeNumber)}",
                      style = MaterialTheme.typography.bodyMedium,
                      color = IvoryText,
                      fontWeight = FontWeight.SemiBold,
                      maxLines = 1,
                      overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                      text = item.dramaId,
                      style = MaterialTheme.typography.labelSmall,
                      color = WarmMutedText,
                    )
                  }
                  Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    AdminStatusBadge(text = "${item.watchCount} views", isGold = true)
                    AdminStatusBadge(text = "${item.completionCount} done", isPositive = true)
                  }
                }
              }
            }
          }
        }
      }
      Spacer(modifier = Modifier.height(12.dp))
    }
  }
}
