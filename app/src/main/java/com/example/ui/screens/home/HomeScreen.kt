package com.example.ui.screens.home

import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.MovieCreation
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.designsystem.CategoryFilterPill
import com.example.core.designsystem.ContinueWatchingCard
import com.example.core.designsystem.DramaArtworkImage
import com.example.core.designsystem.DramaMaghrebLogo
import com.example.core.designsystem.DramaPosterCard
import com.example.core.designsystem.HonestNoticeCard
import com.example.core.designsystem.OriginFormatBadge
import com.example.core.designsystem.RecentEpisodeCard
import com.example.core.designsystem.SectionHeader
import com.example.core.i18n.AppLanguage
import com.example.core.i18n.LocalAppStrings
import com.example.domain.model.Drama
import com.example.domain.model.DramaCategory
import com.example.ui.theme.BurgundyDeep
import com.example.ui.theme.BurgundyPrimary
import com.example.ui.theme.ChampagneGold
import com.example.ui.theme.EmeraldContainer
import com.example.ui.theme.EmeraldFree
import com.example.ui.theme.IvoryText
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.RoyalGold
import com.example.ui.theme.SubtleOutline
import com.example.ui.theme.VelvetSurface
import com.example.ui.theme.VelvetSurfaceHigh
import com.example.ui.theme.WarmMutedText

@Composable
fun HomeScreen(
  viewModel: HomeViewModel,
  language: AppLanguage,
  onDramaClick: (String) -> Unit,
  onNavigateToDiscover: () -> Unit,
  onNavigateToProfile: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val uiState by viewModel.uiState.collectAsStateWithLifecycle()
  val strings = LocalAppStrings.current

  if (uiState.isLoading && !uiState.hasPublishedDramas) {
    Box(
      modifier = modifier
        .fillMaxSize()
        .background(ObsidianBlack),
      contentAlignment = Alignment.Center,
    ) {
      Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        CircularProgressIndicator(color = RoyalGold)
        Text(
          text = strings.firestoreLoadingLabel,
          style = MaterialTheme.typography.bodyMedium,
          color = WarmMutedText,
        )
      }
    }
    return
  }

  LazyColumn(
    modifier = modifier
      .fillMaxSize()
      .background(ObsidianBlack)
      .testTag("home_screen_list"),
    contentPadding = PaddingValues(bottom = 28.dp),
    verticalArrangement = Arrangement.spacedBy(24.dp),
  ) {
    // 1. Featured Cinematic Banner + Brand Header
    item {
      if (uiState.featuredDramas.isNotEmpty()) {
        Box(modifier = Modifier.fillMaxWidth()) {
          FeaturedDramaCarousel(
            featuredDramas = uiState.featuredDramas,
            language = language,
            favoriteIds = uiState.favoriteIds,
            onWatchClick = onDramaClick,
            onFavoriteToggle = viewModel::toggleFavorite,
          )

          HomeTopBrandBar(
            language = language,
            onSearchClick = onNavigateToDiscover,
            onLanguageClick = onNavigateToProfile,
            modifier = Modifier
              .align(Alignment.TopCenter)
              .windowInsetsPadding(WindowInsets.statusBars),
          )
        }
      } else {
        HomeTopBrandBar(
          language = language,
          onSearchClick = onNavigateToDiscover,
          onLanguageClick = onNavigateToProfile,
          modifier = Modifier.windowInsetsPadding(WindowInsets.statusBars),
        )
      }
    }

    if (uiState.errorMessage != null) {
      item {
        Column(
          modifier = Modifier.padding(horizontal = 16.dp),
        ) {
          HonestNoticeCard(
            title = strings.firestoreErrorTitle,
            body = uiState.errorMessage!!,
          )
          TextButton(onClick = viewModel::retry) {
            Text(strings.retryLabel, color = ChampagneGold)
          }
        }
      }
    }

    // 100% Free Ad-Supported Notice Pill
    item {
      Surface(
        shape = RoundedCornerShape(12.dp),
        color = EmeraldContainer.copy(alpha = 0.65f),
        border = BorderStroke(1.dp, EmeraldFree.copy(alpha = 0.45f)),
        modifier = Modifier
          .fillMaxWidth()
          .padding(horizontal = 16.dp)
          .testTag("home_free_access_banner"),
      ) {
        Text(
          text = strings.freeAccessSupportedByAdsBadge,
          style = MaterialTheme.typography.labelMedium,
          color = EmeraldFree,
          fontWeight = FontWeight.SemiBold,
          textAlign = TextAlign.Center,
          modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
        )
      }
    }

    if (!uiState.hasPublishedDramas && uiState.errorMessage == null) {
      item {
        Surface(
          shape = RoundedCornerShape(20.dp),
          color = VelvetSurface,
          border = BorderStroke(1.dp, RoyalGold.copy(alpha = 0.45f)),
          modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .testTag("home_empty_catalog_state"),
        ) {
          Column(
            modifier = Modifier
              .background(
                Brush.verticalGradient(
                  listOf(BurgundyDeep.copy(alpha = 0.35f), VelvetSurface),
                )
              )
              .padding(horizontal = 24.dp, vertical = 36.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
          ) {
            Surface(
              shape = CircleShape,
              color = VelvetSurfaceHigh,
              border = BorderStroke(1.dp, RoyalGold.copy(alpha = 0.5f)),
              modifier = Modifier.size(64.dp),
            ) {
              Icon(
                imageVector = Icons.Rounded.MovieCreation,
                contentDescription = null,
                tint = ChampagneGold,
                modifier = Modifier
                  .padding(16.dp)
                  .fillMaxSize(),
              )
            }
            Text(
              text = strings.emptyCatalogTitle,
              style = MaterialTheme.typography.titleLarge,
              color = ChampagneGold,
              fontWeight = FontWeight.Bold,
              textAlign = TextAlign.Center,
            )
            Text(
              text = strings.emptyCatalogSubtitle,
              style = MaterialTheme.typography.bodyMedium,
              color = IvoryText.copy(alpha = 0.85f),
              textAlign = TextAlign.Center,
            )
          }
        }
      }
    }

    // 2. Continue Watching
    if (uiState.continueWatching.isNotEmpty()) {
      item {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
          SectionHeader(title = strings.sectionContinueWatching)
          LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
          ) {
            items(uiState.continueWatching, key = { it.drama.id }) { entry ->
              ContinueWatchingCard(
                drama = entry.drama,
                progress = entry.progress,
                language = language,
                strings = strings,
                onClick = { onDramaClick(entry.drama.id) },
              )
            }
          }
        }
      }
    }

    // 3. Trending Short Dramas
    if (uiState.trendingDramas.isNotEmpty()) {
      item {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
          SectionHeader(
            title = strings.sectionTrending,
            actionLabel = strings.seeAll,
            onActionClick = onNavigateToDiscover,
          )
          LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
          ) {
            items(uiState.trendingDramas, key = { it.id }) { drama ->
              DramaPosterCard(
                drama = drama,
                language = language,
                strings = strings,
                isFavorite = drama.id in uiState.favoriteIds,
                rankNumber = drama.trendingRank,
                onClick = { onDramaClick(drama.id) },
                onFavoriteToggle = { viewModel.toggleFavorite(drama.id) },
              )
            }
          }
        }
      }
    }

    // 4. Moroccan Exclusive Dramas
    if (uiState.moroccanExclusives.isNotEmpty()) {
      item {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
          SectionHeader(
            title = strings.sectionMoroccanExclusives,
            actionLabel = strings.seeAll,
            onActionClick = onNavigateToDiscover,
          )
          LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
          ) {
            items(uiState.moroccanExclusives, key = { it.id }) { drama ->
              DramaPosterCard(
                drama = drama,
                language = language,
                strings = strings,
                isFavorite = drama.id in uiState.favoriteIds,
                onClick = { onDramaClick(drama.id) },
                onFavoriteToggle = { viewModel.toggleFavorite(drama.id) },
              )
            }
          }
        }
      }
    }

    // 5. International Dramas dubbed or subtitled in Moroccan Darija
    if (uiState.internationalDarija.isNotEmpty()) {
      item {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
          SectionHeader(
            title = strings.sectionInternationalDarija,
            actionLabel = strings.seeAll,
            onActionClick = onNavigateToDiscover,
          )
          LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
          ) {
            items(uiState.internationalDarija, key = { it.id }) { drama ->
              DramaPosterCard(
                drama = drama,
                language = language,
                strings = strings,
                isFavorite = drama.id in uiState.favoriteIds,
                onClick = { onDramaClick(drama.id) },
                onFavoriteToggle = { viewModel.toggleFavorite(drama.id) },
              )
            }
          }
        }
      }
    }

    // 6. Categories: Romance, Action, Comedy, Thriller, Horror
    if (uiState.hasPublishedDramas) {
      item {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
          SectionHeader(
            title = strings.sectionCategories,
            actionLabel = strings.seeAll,
            onActionClick = onNavigateToDiscover,
          )
          LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            items(DramaCategory.entries) { category ->
              CategoryFilterPill(
                label = strings.categoryName(category),
                selected = uiState.selectedCategory == category,
                onClick = { viewModel.selectCategory(category) },
                modifier = Modifier.testTag("home_category_${category.name.lowercase()}"),
              )
            }
          }
          AnimatedContent(
            targetState = uiState.categoryDramas,
            label = "homeCategoryContent",
          ) { dramas ->
            LazyRow(
              contentPadding = PaddingValues(horizontal = 16.dp),
              horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
              items(dramas, key = { it.id }) { drama ->
                DramaPosterCard(
                  drama = drama,
                  language = language,
                  strings = strings,
                  isFavorite = drama.id in uiState.favoriteIds,
                  onClick = { onDramaClick(drama.id) },
                  onFavoriteToggle = { viewModel.toggleFavorite(drama.id) },
                )
              }
            }
          }
        }
      }
    }

    // 7. Recently Added Episodes
    if (uiState.recentEpisodes.isNotEmpty()) {
      item {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
          SectionHeader(title = strings.sectionRecentEpisodes)
          LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
          ) {
            items(uiState.recentEpisodes, key = { "${it.drama.id}:${it.episode.id}:${it.episode.number}" }) { item ->
              RecentEpisodeCard(
                item = item,
                language = language,
                strings = strings,
                onClick = { onDramaClick(item.drama.id) },
              )
            }
          }
        }
      }
    }

    // 8. Most Popular Dramas
    if (uiState.mostPopular.isNotEmpty()) {
      item {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
          SectionHeader(
            title = strings.sectionMostPopular,
            actionLabel = strings.seeAll,
            onActionClick = onNavigateToDiscover,
          )
          LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
          ) {
            items(uiState.mostPopular, key = { it.id }) { drama ->
              DramaPosterCard(
                drama = drama,
                language = language,
                strings = strings,
                isFavorite = drama.id in uiState.favoriteIds,
                onClick = { onDramaClick(drama.id) },
                onFavoriteToggle = { viewModel.toggleFavorite(drama.id) },
              )
            }
          }
        }
      }
    }
  }
}

@Composable
private fun HomeTopBrandBar(
  language: AppLanguage,
  onSearchClick: () -> Unit,
  onLanguageClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val strings = LocalAppStrings.current
  Row(
    modifier = modifier
      .fillMaxWidth()
      .background(
        Brush.verticalGradient(
          colors = listOf(
            ObsidianBlack.copy(alpha = 0.88f),
            ObsidianBlack.copy(alpha = 0.4f),
            Color.Transparent,
          )
        )
      )
      .padding(horizontal = 16.dp, vertical = 10.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.SpaceBetween,
  ) {
    DramaMaghrebLogo(emblemSize = 30.dp)

    Row(
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
      Surface(
        shape = RoundedCornerShape(20.dp),
        color = ObsidianBlack.copy(alpha = 0.65f),
        border = BorderStroke(1.dp, RoyalGold.copy(alpha = 0.45f)),
        modifier = Modifier
          .minimumInteractiveComponentSize()
          .clip(RoundedCornerShape(20.dp))
          .clickable(onClick = onLanguageClick)
          .testTag("home_language_pill"),
      ) {
        Row(
          modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
          Icon(
            imageVector = Icons.Rounded.Language,
            contentDescription = strings.languageSettingTitle,
            tint = ChampagneGold,
            modifier = Modifier.size(16.dp),
          )
          Text(
            text = language.code.uppercase(),
            style = MaterialTheme.typography.labelMedium,
            color = IvoryText,
          )
        }
      }

      IconButton(
        onClick = onSearchClick,
        modifier = Modifier
          .size(48.dp)
          .clip(CircleShape)
          .background(ObsidianBlack.copy(alpha = 0.65f))
          .border(1.dp, SubtleOutline, CircleShape)
          .testTag("home_search_button"),
      ) {
        Icon(
          imageVector = Icons.Rounded.Search,
          contentDescription = strings.navDiscover,
          tint = IvoryText,
        )
      }
    }
  }
}

@Composable
private fun FeaturedDramaCarousel(
  featuredDramas: List<Drama>,
  language: AppLanguage,
  favoriteIds: Set<String>,
  onWatchClick: (String) -> Unit,
  onFavoriteToggle: (String) -> Unit,
) {
  if (featuredDramas.isEmpty()) return
  val strings = LocalAppStrings.current
  val pagerState = rememberPagerState(pageCount = { featuredDramas.size })

  Box(
    modifier = Modifier
      .fillMaxWidth()
      .height(456.dp),
  ) {
    HorizontalPager(
      state = pagerState,
      modifier = Modifier.fillMaxSize(),
    ) { page ->
      val drama = featuredDramas[page]
      val isFav = drama.id in favoriteIds

      Box(
        modifier = Modifier
          .fillMaxSize()
          .clickable { onWatchClick(drama.id) }
          .testTag("featured_banner_${drama.id}"),
      ) {
        DramaArtworkImage(
          imageUrl = drama.bannerUrl,
          fallbackRes = drama.bannerRes,
          contentDescription = drama.title.resolve(language),
          contentScale = ContentScale.Crop,
          modifier = Modifier.fillMaxSize(),
        )

        Box(
          modifier = Modifier
            .fillMaxSize()
            .background(
              Brush.verticalGradient(
                colorStops = arrayOf(
                  0.0f to ObsidianBlack.copy(alpha = 0.65f),
                  0.35f to Color.Transparent,
                  0.62f to BurgundyDeep.copy(alpha = 0.55f),
                  1.0f to ObsidianBlack,
                )
              )
            ),
        )

        Column(
          modifier = Modifier
            .align(Alignment.BottomStart)
            .fillMaxWidth()
            .padding(start = 16.dp, end = 16.dp, bottom = 32.dp),
          verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Surface(
              shape = RoundedCornerShape(6.dp),
              color = BurgundyPrimary,
              border = BorderStroke(1.dp, RoyalGold),
            ) {
              Text(
                text = strings.featuredBadge,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = ChampagneGold,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
              )
            }
            OriginFormatBadge(format = drama.originFormat, strings = strings)
          }

          Text(
            text = drama.title.resolve(language),
            style = MaterialTheme.typography.displaySmall,
            color = IvoryText,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
          )

          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(3.dp),
            ) {
              Icon(
                imageVector = Icons.Rounded.Star,
                contentDescription = null,
                tint = ChampagneGold,
                modifier = Modifier.size(16.dp),
              )
              Text(
                text = drama.rating.toString(),
                style = MaterialTheme.typography.labelLarge,
                color = ChampagneGold,
              )
            }
            Text(text = "•", color = WarmMutedText)
            Text(
              text = strings.categoryName(drama.category),
              style = MaterialTheme.typography.bodyMedium,
              color = IvoryText.copy(alpha = 0.9f),
            )
            Text(text = "•", color = WarmMutedText)
            Text(
              text = strings.episodesShort(drama.episodeCount),
              style = MaterialTheme.typography.bodyMedium,
              color = IvoryText.copy(alpha = 0.9f),
            )
          }

          Text(
            text = drama.synopsis.resolve(language),
            style = MaterialTheme.typography.bodyMedium,
            color = IvoryText.copy(alpha = 0.85f),
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
          )

          Row(
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Button(
              onClick = { onWatchClick(drama.id) },
              colors = ButtonDefaults.buttonColors(
                containerColor = RoyalGold,
                contentColor = ObsidianBlack,
              ),
              shape = RoundedCornerShape(12.dp),
              contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
              modifier = Modifier
                .weight(1f)
                .minimumInteractiveComponentSize()
                .testTag("featured_watch_button"),
            ) {
              Icon(
                imageVector = Icons.Rounded.PlayArrow,
                contentDescription = null,
                modifier = Modifier.size(20.dp),
              )
              Spacer(modifier = Modifier.width(6.dp))
              Text(
                text = strings.watchNow,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
              )
            }

            OutlinedButton(
              onClick = { onFavoriteToggle(drama.id) },
              shape = RoundedCornerShape(12.dp),
              border = BorderStroke(1.dp, if (isFav) ChampagneGold else SubtleOutline),
              colors = ButtonDefaults.outlinedButtonColors(
                containerColor = VelvetSurfaceHigh.copy(alpha = 0.85f),
                contentColor = if (isFav) ChampagneGold else IvoryText,
              ),
              contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
              modifier = Modifier
                .minimumInteractiveComponentSize()
                .testTag("featured_favorite_button"),
            ) {
              Icon(
                imageVector = if (isFav) Icons.Rounded.Bookmark else Icons.Rounded.BookmarkBorder,
                contentDescription = if (isFav) strings.removeFavorite else strings.addFavorite,
                modifier = Modifier.size(20.dp),
              )
            }
          }
        }
      }
    }

    // Pager dots at bottom center
    if (featuredDramas.size > 1) {
      Row(
        modifier = Modifier
          .align(Alignment.BottomCenter)
          .padding(bottom = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        repeat(featuredDramas.size) { index ->
          val active = pagerState.currentPage == index
          Box(
            modifier = Modifier
              .width(if (active) 22.dp else 7.dp)
              .height(6.dp)
              .clip(CircleShape)
              .background(if (active) RoyalGold else WarmMutedText.copy(alpha = 0.45f)),
          )
        }
      }
    }
  }
}
