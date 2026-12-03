package com.example.ui.screens.library

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.designsystem.DramaArtworkImage
import com.example.core.designsystem.DramaPosterCard
import com.example.core.designsystem.HonestNoticeCard
import com.example.core.i18n.AppLanguage
import com.example.core.i18n.LocalAppStrings
import com.example.ui.theme.BurgundyPrimary
import com.example.ui.theme.ChampagneGold
import com.example.ui.theme.IvoryText
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.RoyalGold
import com.example.ui.theme.SubtleOutline
import com.example.ui.theme.VelvetSurface
import com.example.ui.theme.VelvetSurfaceHigh
import com.example.ui.theme.WarmMutedText

@Composable
fun LibraryScreen(
  viewModel: LibraryViewModel,
  language: AppLanguage,
  onDramaClick: (String) -> Unit,
  onExploreCatalog: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val uiState by viewModel.uiState.collectAsStateWithLifecycle()
  val strings = LocalAppStrings.current
  var selectedTab by rememberSaveable { mutableIntStateOf(0) }

  Column(
    modifier = modifier
      .fillMaxSize()
      .background(ObsidianBlack)
      .windowInsetsPadding(WindowInsets.statusBars)
      .testTag("library_screen"),
  ) {
    Column(
      modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
      verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
      Text(
        text = strings.libraryTitle,
        style = MaterialTheme.typography.headlineMedium,
        color = IvoryText,
      )

      // Segmented switch
      Surface(
        shape = RoundedCornerShape(14.dp),
        color = VelvetSurfaceHigh,
        border = BorderStroke(1.dp, SubtleOutline),
        modifier = Modifier.fillMaxWidth(),
      ) {
        Row(
          modifier = Modifier.padding(4.dp),
          horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
          LibrarySegmentTab(
            label = strings.libraryTabFavorites,
            selected = selectedTab == 0,
            onClick = { selectedTab = 0 },
            modifier = Modifier
              .weight(1f)
              .testTag("library_tab_favorites"),
          )
          LibrarySegmentTab(
            label = strings.libraryTabHistory,
            selected = selectedTab == 1,
            onClick = { selectedTab = 1 },
            modifier = Modifier
              .weight(1f)
              .testTag("library_tab_history"),
          )
        }
      }
    }

    if (uiState.isLoading) {
      Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center,
      ) {
        CircularProgressIndicator(color = RoyalGold)
      }
    } else if (uiState.errorMessage != null) {
      Column(modifier = Modifier.padding(16.dp)) {
        HonestNoticeCard(
          title = strings.firestoreErrorTitle,
          body = uiState.errorMessage!!,
        )
      }
    } else if (selectedTab == 0) {
      if (uiState.favoriteDramas.isEmpty()) {
        LibraryEmptyState(
          icon = Icons.Rounded.BookmarkBorder,
          title = strings.emptyFavoritesTitle,
          subtitle = strings.emptyFavoritesSubtitle,
          ctaLabel = strings.exploreCatalogCta,
          onCtaClick = onExploreCatalog,
        )
      } else {
        LazyVerticalGrid(
          columns = GridCells.Adaptive(minSize = 152.dp),
          contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 28.dp),
          horizontalArrangement = Arrangement.spacedBy(12.dp),
          verticalArrangement = Arrangement.spacedBy(18.dp),
          modifier = Modifier.fillMaxSize(),
        ) {
          items(uiState.favoriteDramas, key = { it.id }) { drama ->
            DramaPosterCard(
              drama = drama,
              language = language,
              strings = strings,
              isFavorite = true,
              cardWidth = null,
              onClick = { onDramaClick(drama.id) },
              onFavoriteToggle = { viewModel.toggleFavorite(drama.id) },
            )
          }
        }
      }
    } else {
      if (uiState.watchHistory.isEmpty()) {
        LibraryEmptyState(
          icon = Icons.Rounded.History,
          title = strings.emptyHistoryTitle,
          subtitle = strings.emptyHistorySubtitle,
          ctaLabel = strings.exploreCatalogCta,
          onCtaClick = onExploreCatalog,
        )
      } else {
        LazyColumn(
          contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 28.dp),
          verticalArrangement = Arrangement.spacedBy(12.dp),
          modifier = Modifier.fillMaxSize(),
        ) {
          items(uiState.watchHistory, key = { it.drama.id }) { entry ->
            Surface(
              shape = RoundedCornerShape(14.dp),
              color = VelvetSurface,
              border = BorderStroke(1.dp, SubtleOutline),
              modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .clickable { onDramaClick(entry.drama.id) },
            ) {
              Row(
                modifier = Modifier.padding(10.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Box(
                  modifier = Modifier
                    .width(96.dp)
                    .height(68.dp)
                    .clip(RoundedCornerShape(10.dp)),
                ) {
                  DramaArtworkImage(
                    imageUrl = entry.drama.bannerUrl,
                    fallbackRes = entry.drama.bannerRes,
                    contentDescription = entry.drama.title.resolve(language),
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                  )
                  Icon(
                    imageVector = Icons.Rounded.PlayArrow,
                    contentDescription = null,
                    tint = ChampagneGold,
                    modifier = Modifier
                      .align(Alignment.Center)
                      .size(28.dp),
                  )
                }

                Column(
                  modifier = Modifier.weight(1f),
                  verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                  Text(
                    text = entry.drama.title.resolve(language),
                    style = MaterialTheme.typography.titleSmall,
                    color = IvoryText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                  )
                  Text(
                    text = "${strings.episodeLabel(entry.progress.episodeNumber)} • ${entry.progress.remainingLabel}",
                    style = MaterialTheme.typography.bodySmall,
                    color = ChampagneGold,
                  )
                  LinearProgressIndicator(
                    progress = { entry.progress.progressFraction },
                    color = RoyalGold,
                    trackColor = VelvetSurfaceHigh,
                    modifier = Modifier
                      .fillMaxWidth()
                      .height(4.dp)
                      .clip(RoundedCornerShape(2.dp)),
                  )
                }
              }
            }
          }
        }
      }
    }
  }
}

@Composable
private fun LibrarySegmentTab(
  label: String,
  selected: Boolean,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  Surface(
    modifier = modifier
      .minimumInteractiveComponentSize()
      .clip(RoundedCornerShape(10.dp))
      .clickable(onClick = onClick),
    shape = RoundedCornerShape(10.dp),
    color = if (selected) BurgundyPrimary else VelvetSurfaceHigh,
    border = if (selected) BorderStroke(1.dp, RoyalGold.copy(alpha = 0.6f)) else null,
  ) {
    Box(
      contentAlignment = Alignment.Center,
      modifier = Modifier.padding(vertical = 10.dp, horizontal = 12.dp),
    ) {
      Text(
        text = label,
        style = MaterialTheme.typography.labelLarge,
        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
        color = if (selected) ChampagneGold else WarmMutedText,
        maxLines = 1,
      )
    }
  }
}

@Composable
private fun LibraryEmptyState(
  icon: ImageVector,
  title: String,
  subtitle: String,
  ctaLabel: String,
  onCtaClick: () -> Unit,
) {
  Column(
    modifier = Modifier
      .fillMaxSize()
      .padding(32.dp),
    verticalArrangement = Arrangement.Center,
    horizontalAlignment = Alignment.CenterHorizontally,
  ) {
    Icon(
      imageVector = icon,
      contentDescription = null,
      tint = ChampagneGold.copy(alpha = 0.75f),
      modifier = Modifier.size(56.dp),
    )
    Spacer(modifier = Modifier.height(14.dp))
    Text(
      text = title,
      style = MaterialTheme.typography.titleLarge,
      color = IvoryText,
      textAlign = TextAlign.Center,
    )
    Spacer(modifier = Modifier.height(6.dp))
    Text(
      text = subtitle,
      style = MaterialTheme.typography.bodyMedium,
      color = WarmMutedText,
      textAlign = TextAlign.Center,
    )
    Spacer(modifier = Modifier.height(20.dp))
    Button(
      onClick = onCtaClick,
      colors = ButtonDefaults.buttonColors(
        containerColor = RoyalGold,
        contentColor = ObsidianBlack,
      ),
      shape = RoundedCornerShape(12.dp),
      modifier = Modifier.minimumInteractiveComponentSize(),
    ) {
      Text(
        text = ctaLabel,
        style = MaterialTheme.typography.labelLarge,
        fontWeight = FontWeight.Bold,
      )
    }
  }
}
