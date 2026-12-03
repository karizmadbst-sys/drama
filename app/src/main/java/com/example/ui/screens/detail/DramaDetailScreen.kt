package com.example.ui.screens.detail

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
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PlayCircleOutline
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
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.core.designsystem.DramaArtworkImage
import com.example.core.designsystem.OriginFormatBadge
import com.example.core.designsystem.SectionHeader
import com.example.core.i18n.AppLanguage
import com.example.core.i18n.LocalAppStrings
import com.example.domain.model.Drama
import com.example.domain.model.Episode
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
fun DramaDetailScreen(
  viewModel: DramaDetailViewModel,
  language: AppLanguage,
  onBackClick: () -> Unit,
  onPlayEpisode: (String, Int) -> Unit,
  onNavigateToRewards: () -> Unit = {},
  modifier: Modifier = Modifier,
) {
  val uiState by viewModel.uiState.collectAsStateWithLifecycle()
  val strings = LocalAppStrings.current

  Box(
    modifier = modifier
      .fillMaxSize()
      .background(ObsidianBlack)
      .testTag("drama_detail_screen"),
  ) {
    when (val state = uiState) {
      DramaDetailUiState.Loading -> {
        CircularProgressIndicator(
          color = RoyalGold,
          modifier = Modifier.align(Alignment.Center),
        )
      }

      DramaDetailUiState.NotFound -> {
        Column(
          modifier = Modifier
            .align(Alignment.Center)
            .padding(24.dp),
          horizontalAlignment = Alignment.CenterHorizontally,
        ) {
          Text(
            text = strings.noSearchResultsTitle,
            style = MaterialTheme.typography.titleLarge,
            color = IvoryText,
          )
          Spacer(modifier = Modifier.height(12.dp))
          Button(onClick = onBackClick) {
            Text(strings.backContentDescription)
          }
        }
      }

      is DramaDetailUiState.Error -> {
        Column(
          modifier = Modifier
            .align(Alignment.Center)
            .padding(24.dp),
          horizontalAlignment = Alignment.CenterHorizontally,
          verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          Text(
            text = strings.firestoreErrorTitle,
            style = MaterialTheme.typography.titleLarge,
            color = ChampagneGold,
          )
          Text(
            text = state.message,
            style = MaterialTheme.typography.bodyMedium,
            color = WarmMutedText,
          )
          Button(onClick = onBackClick) {
            Text(strings.backContentDescription)
          }
        }
      }

      is DramaDetailUiState.Ready -> {
        val drama = state.drama
        val resumeEpisodeNumber = state.watchProgress?.episodeNumber ?: 1
        val targetEpisode = drama.episodes.firstOrNull { it.number == resumeEpisodeNumber }
          ?: drama.episodes.firstOrNull()

        LazyColumn(
          modifier = Modifier.fillMaxSize(),
          contentPadding = PaddingValues(bottom = 32.dp),
        ) {
          // Cinematic Cover Banner + Overlapping Framed Poster
          item {
            DramaDetailHeroHeader(
              drama = drama,
              language = language,
              onBackClick = onBackClick,
            )
          }

          // Metadata, Synopsis, Play & Favorite Actions
          item {
            Column(
              modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
              verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
              Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
              ) {
                OriginFormatBadge(format = drama.originFormat, strings = strings)
                Surface(
                  shape = RoundedCornerShape(6.dp),
                  color = VelvetSurfaceHigh,
                  border = BorderStroke(0.8.dp, SubtleOutline),
                ) {
                  Text(
                    text = strings.categoryName(drama.category),
                    style = MaterialTheme.typography.labelSmall,
                    color = ChampagneGold,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                  )
                }
              }

              Text(
                text = drama.title.resolve(language),
                style = MaterialTheme.typography.displaySmall,
                color = IvoryText,
              )

              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
              ) {
                Row(
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(4.dp),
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
                Text("•", color = WarmMutedText)
                Text(
                  text = drama.releaseYear.toString(),
                  style = MaterialTheme.typography.bodyMedium,
                  color = WarmMutedText,
                )
                Text("•", color = WarmMutedText)
                Text(
                  text = strings.episodesShort(drama.episodeCount),
                  style = MaterialTheme.typography.bodyMedium,
                  color = IvoryText,
                )
                Text("•", color = WarmMutedText)
                Text(
                  text = drama.audioLanguage.resolve(language),
                  style = MaterialTheme.typography.bodySmall,
                  color = ChampagneGold.copy(alpha = 0.9f),
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
              }

              Text(
                text = drama.synopsis.resolve(language),
                style = MaterialTheme.typography.bodyLarge,
                color = IvoryText.copy(alpha = 0.88f),
              )

              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
              ) {
                if (targetEpisode != null) {
                  Button(
                    onClick = { onPlayEpisode(drama.id, targetEpisode.number) },
                    colors = ButtonDefaults.buttonColors(
                      containerColor = RoyalGold,
                      contentColor = ObsidianBlack,
                    ),
                    shape = RoundedCornerShape(14.dp),
                    contentPadding = PaddingValues(horizontal = 20.dp, vertical = 14.dp),
                    modifier = Modifier
                      .weight(1f)
                      .minimumInteractiveComponentSize()
                      .testTag("detail_play_button"),
                  ) {
                    Icon(
                      imageVector = Icons.Rounded.PlayArrow,
                      contentDescription = null,
                      modifier = Modifier.size(22.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                      text = if (state.watchProgress != null) {
                        strings.resumeEpisodeCta(targetEpisode.number)
                      } else {
                        strings.playEpisodeCta(targetEpisode.number)
                      },
                      style = MaterialTheme.typography.labelLarge,
                      fontWeight = FontWeight.Bold,
                    )
                  }
                }

                OutlinedButton(
                  onClick = viewModel::toggleFavorite,
                  shape = RoundedCornerShape(14.dp),
                  border = BorderStroke(
                    width = 1.dp,
                    color = if (state.isFavorite) ChampagneGold else SubtleOutline,
                  ),
                  colors = ButtonDefaults.outlinedButtonColors(
                    containerColor = if (state.isFavorite) BurgundyPrimary.copy(alpha = 0.35f) else VelvetSurfaceHigh,
                    contentColor = if (state.isFavorite) ChampagneGold else IvoryText,
                  ),
                  contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
                  modifier = Modifier
                    .then(if (targetEpisode == null) Modifier.fillMaxWidth() else Modifier)
                    .minimumInteractiveComponentSize()
                    .testTag("detail_favorite_button"),
                ) {
                  Icon(
                    imageVector = if (state.isFavorite) Icons.Rounded.Bookmark else Icons.Rounded.BookmarkBorder,
                    contentDescription = if (state.isFavorite) strings.removeFavorite else strings.addFavorite,
                    modifier = Modifier.size(20.dp),
                  )
                  Spacer(modifier = Modifier.width(6.dp))
                  Text(
                    text = if (state.isFavorite) strings.removeFavorite else strings.addFavorite,
                    style = MaterialTheme.typography.labelLarge,
                    maxLines = 1,
                  )
                }
              }

              Spacer(modifier = Modifier.height(8.dp))
            }
          }

          // Episode List Header
          item {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
              SectionHeader(title = strings.episodesHeader)
              Text(
                text = strings.freeEpisodesSummary(drama.freeEpisodeCount, drama.episodeCount),
                style = MaterialTheme.typography.bodySmall,
                color = WarmMutedText,
                modifier = Modifier.padding(horizontal = 16.dp),
              )
              Spacer(modifier = Modifier.height(8.dp))
            }
          }

          if (drama.episodes.isEmpty()) {
            item {
              Surface(
                shape = RoundedCornerShape(14.dp),
                color = VelvetSurface,
                border = BorderStroke(1.dp, SubtleOutline),
                modifier = Modifier
                  .fillMaxWidth()
                  .padding(horizontal = 16.dp)
                  .testTag("empty_episodes_notice"),
              ) {
                Text(
                  text = strings.emptyEpisodesNotice,
                  style = MaterialTheme.typography.bodyMedium,
                  color = WarmMutedText,
                  modifier = Modifier.padding(18.dp),
                )
              }
            }
          } else {
            // All published episodes are 100% free (supported by pre-episode AdMob ads)
            items(
              items = drama.episodes,
              key = { "${it.id}_${it.seasonNumber}_${it.number}" },
            ) { episode ->
              EpisodeRowCard(
                episode = episode,
                language = language,
                isCurrentProgress = state.watchProgress?.episodeNumber == episode.number,
                isWatched = episode.number in state.watchedEpisodeNumbers,
                onClick = { onPlayEpisode(drama.id, episode.number) },
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 5.dp),
              )
            }
          }
          item {
            Spacer(modifier = Modifier.windowInsetsPadding(WindowInsets.navigationBars))
          }
        }
      }
    }
  }
}

@Composable
private fun DramaDetailHeroHeader(
  drama: Drama,
  language: AppLanguage,
  onBackClick: () -> Unit,
) {
  val strings = LocalAppStrings.current
  Box(
    modifier = Modifier
      .fillMaxWidth()
      .height(310.dp),
  ) {
    // Wide atmospheric cover
    DramaArtworkImage(
      imageUrl = drama.bannerUrl,
      fallbackRes = drama.bannerRes,
      contentDescription = drama.title.resolve(language),
      contentScale = ContentScale.Crop,
      modifier = Modifier
        .fillMaxWidth()
        .height(250.dp),
    )

    Box(
      modifier = Modifier
        .fillMaxWidth()
        .height(250.dp)
        .background(
          Brush.verticalGradient(
            colors = listOf(
              ObsidianBlack.copy(alpha = 0.55f),
              BurgundyDeep.copy(alpha = 0.45f),
              ObsidianBlack,
            )
          )
        ),
    )

    // Back button inside statusBar safe area
    IconButton(
      onClick = onBackClick,
      modifier = Modifier
        .windowInsetsPadding(WindowInsets.statusBars)
        .padding(12.dp)
        .size(48.dp)
        .clip(CircleShape)
        .background(ObsidianBlack.copy(alpha = 0.7f))
        .border(1.dp, RoyalGold.copy(alpha = 0.45f), CircleShape)
        .align(Alignment.TopStart)
        .testTag("detail_back_button"),
    ) {
      Icon(
        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
        contentDescription = strings.backContentDescription,
        tint = IvoryText,
      )
    }

    // Framed cinematic portrait poster overlapping the cover seam
    Box(
      modifier = Modifier
        .align(Alignment.BottomStart)
        .padding(start = 16.dp, bottom = 12.dp)
        .width(108.dp)
        .height(148.dp)
        .clip(RoundedCornerShape(14.dp))
        .border(1.5.dp, RoyalGold.copy(alpha = 0.75f), RoundedCornerShape(14.dp)),
    ) {
      DramaArtworkImage(
        imageUrl = drama.posterUrl,
        fallbackRes = drama.posterRes,
        contentDescription = drama.title.resolve(language),
        contentScale = ContentScale.Crop,
        modifier = Modifier.fillMaxSize(),
      )
    }
  }
}

@Composable
private fun EpisodeRowCard(
  episode: Episode,
  language: AppLanguage,
  isCurrentProgress: Boolean,
  isWatched: Boolean,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val strings = LocalAppStrings.current

  Surface(
    shape = RoundedCornerShape(14.dp),
    color = if (isCurrentProgress) BurgundyPrimary.copy(alpha = 0.35f) else VelvetSurface,
    border = BorderStroke(
      width = 1.dp,
      color = if (isCurrentProgress) RoyalGold else SubtleOutline,
    ),
    modifier = modifier
      .fillMaxWidth()
      .minimumInteractiveComponentSize()
      .clip(RoundedCornerShape(14.dp))
      .clickable(onClick = onClick)
      .testTag("episode_row_${episode.number}"),
  ) {
    Row(
      modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      if (!episode.thumbnailUrl.isNullOrBlank()) {
        Box(
          modifier = Modifier
            .width(68.dp)
            .height(44.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(ObsidianBlack),
          contentAlignment = Alignment.Center,
        ) {
          AsyncImage(
            model = episode.thumbnailUrl,
            contentDescription = episode.title.resolve(language),
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize(),
          )
          Box(
            modifier = Modifier
              .fillMaxSize()
              .background(ObsidianBlack.copy(alpha = 0.35f)),
            contentAlignment = Alignment.Center,
          ) {
            Icon(
              imageVector = Icons.Rounded.PlayCircleOutline,
              contentDescription = null,
              tint = ChampagneGold,
              modifier = Modifier.size(20.dp),
            )
          }
        }
      } else {
        Surface(
          shape = CircleShape,
          color = VelvetSurfaceHigh,
          border = BorderStroke(
            width = 1.dp,
            color = RoyalGold.copy(alpha = 0.6f),
          ),
          modifier = Modifier.size(40.dp),
        ) {
          Icon(
            imageVector = Icons.Rounded.PlayCircleOutline,
            contentDescription = null,
            tint = ChampagneGold,
            modifier = Modifier.padding(8.dp),
          )
        }
      }

      Column(modifier = Modifier.weight(1f)) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          Text(
            text = strings.episodeLabel(episode.number),
            style = MaterialTheme.typography.titleSmall,
            color = IvoryText,
          )
          if (episode.isNew) {
            Surface(
              shape = RoundedCornerShape(4.dp),
              color = BurgundyPrimary,
            ) {
              Text(
                text = strings.newEpisodeBadge,
                style = MaterialTheme.typography.labelSmall,
                color = ChampagneGold,
                modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp),
              )
            }
          }
          if (isWatched) {
            Surface(
              shape = RoundedCornerShape(4.dp),
              color = VelvetSurfaceHigh,
              border = BorderStroke(0.5.dp, RoyalGold.copy(alpha = 0.5f)),
            ) {
              Text(
                text = strings.watchedBadge,
                style = MaterialTheme.typography.labelSmall,
                color = ChampagneGold,
                modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp),
              )
            }
          }
        }
        Spacer(modifier = Modifier.height(2.dp))
        Text(
          text = "${episode.title.resolve(language)} • ${episode.durationLabel}",
          style = MaterialTheme.typography.bodySmall,
          color = WarmMutedText,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
        episode.description?.resolve(language)?.takeIf { it.isNotBlank() }?.let { desc ->
          Text(
            text = desc,
            style = MaterialTheme.typography.labelSmall,
            color = IvoryText.copy(alpha = 0.72f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }
      }

      // 100% Free badge
      Surface(
        shape = RoundedCornerShape(8.dp),
        color = EmeraldContainer,
        border = BorderStroke(0.8.dp, EmeraldFree.copy(alpha = 0.65f)),
      ) {
        Text(
          text = strings.badgeFree,
          style = MaterialTheme.typography.labelSmall,
          fontWeight = FontWeight.Bold,
          color = EmeraldFree,
          modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
        )
      }
    }
  }
}
