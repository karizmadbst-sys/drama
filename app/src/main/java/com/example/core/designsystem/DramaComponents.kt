package com.example.core.designsystem

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.annotation.DrawableRes
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.core.i18n.AppLanguage
import com.example.core.i18n.AppStrings
import com.example.domain.model.Drama
import com.example.domain.model.DramaOriginFormat
import com.example.domain.model.RecentEpisodeItem
import com.example.domain.model.WatchProgress
import com.example.ui.theme.BurgundyDeep
import com.example.ui.theme.BurgundyPrimary
import com.example.ui.theme.ChampagneGold
import com.example.ui.theme.GoldContainer
import com.example.ui.theme.IvoryText
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.RoyalGold
import com.example.ui.theme.SubtleOutline
import com.example.ui.theme.VelvetSurface
import com.example.ui.theme.VelvetSurfaceHigh
import com.example.ui.theme.WarmMutedText

@Composable
fun DramaArtworkImage(
  imageUrl: String?,
  @DrawableRes fallbackRes: Int,
  contentDescription: String?,
  contentScale: ContentScale = ContentScale.Crop,
  modifier: Modifier = Modifier,
) {
  val context = LocalContext.current
  val resolvedModel = remember(context, imageUrl, fallbackRes) {
    val targetData: Any = imageUrl?.takeIf { it.isNotBlank() } ?: fallbackRes
    ImageRequest.Builder(context)
      .data(targetData)
      .fallback(fallbackRes)
      .error(fallbackRes)
      .crossfade(true)
      .build()
  }
  AsyncImage(
    model = resolvedModel,
    contentDescription = contentDescription,
    contentScale = contentScale,
    modifier = modifier.background(VelvetSurfaceHigh),
  )
}

@Composable
fun SectionHeader(
  title: String,
  modifier: Modifier = Modifier,
  actionLabel: String? = null,
  onActionClick: (() -> Unit)? = null,
) {
  Row(
    modifier = modifier
      .fillMaxWidth()
      .padding(horizontal = 16.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.SpaceBetween,
  ) {
    Row(
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(10.dp),
      modifier = Modifier.weight(1f),
    ) {
      Box(
        modifier = Modifier
          .width(3.dp)
          .height(18.dp)
          .clip(RoundedCornerShape(2.dp))
          .background(
            Brush.verticalGradient(listOf(ChampagneGold, BurgundyPrimary))
          )
      )
      Text(
        text = title,
        style = MaterialTheme.typography.titleLarge,
        color = IvoryText,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
    }

    if (actionLabel != null && onActionClick != null) {
      TextButton(
        onClick = onActionClick,
        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
        modifier = Modifier.minimumInteractiveComponentSize(),
      ) {
        Text(
          text = actionLabel,
          style = MaterialTheme.typography.labelLarge,
          color = ChampagneGold,
        )
        Spacer(modifier = Modifier.width(2.dp))
        Icon(
          imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
          contentDescription = null,
          tint = ChampagneGold,
          modifier = Modifier.size(18.dp),
        )
      }
    }
  }
}

@Composable
fun DramaPosterCard(
  drama: Drama,
  language: AppLanguage,
  strings: AppStrings,
  isFavorite: Boolean,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
  cardWidth: Dp? = 148.dp,
  rankNumber: Int? = null,
  onFavoriteToggle: (() -> Unit)? = null,
) {
  val interactionSource = remember { MutableInteractionSource() }
  val isPressed by interactionSource.collectIsPressedAsState()
  val scale by animateFloatAsState(
    targetValue = if (isPressed) 0.96f else 1f,
    animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
    label = "posterScale",
  )

  val widthModifier = if (cardWidth != null) Modifier.width(cardWidth) else Modifier.fillMaxWidth()

  Column(
    modifier = modifier
      .then(widthModifier)
      .scale(scale)
      .clip(RoundedCornerShape(14.dp))
      .clickable(
        interactionSource = interactionSource,
        indication = androidx.compose.material3.ripple(),
        onClick = onClick,
      )
      .testTag("drama_card_${drama.id}"),
  ) {
    Box(
      modifier = Modifier
        .fillMaxWidth()
        .aspectRatio(0.72f)
        .clip(RoundedCornerShape(14.dp))
        .border(1.dp, SubtleOutline, RoundedCornerShape(14.dp)),
    ) {
      DramaArtworkImage(
        imageUrl = drama.posterUrl,
        fallbackRes = drama.posterRes,
        contentDescription = drama.title.resolve(language),
        contentScale = ContentScale.Crop,
        modifier = Modifier.fillMaxSize(),
      )

      // Subtle atmospheric tint + bottom scrim for crisp typography
      Box(
        modifier = Modifier
          .fillMaxSize()
          .background(
            Brush.verticalGradient(
              colors = listOf(
                Color(drama.accentTintHex).copy(alpha = 0.22f),
                Color.Transparent,
                ObsidianBlack.copy(alpha = 0.88f),
              ),
            )
          ),
      )

      // Origin / Darija Dub Badge
      OriginFormatBadge(
        format = drama.originFormat,
        strings = strings,
        modifier = Modifier
          .align(Alignment.TopStart)
          .padding(8.dp),
      )

      if (onFavoriteToggle != null) {
        IconButton(
          onClick = onFavoriteToggle,
          modifier = Modifier
            .align(Alignment.TopEnd)
            .padding(2.dp)
            .size(48.dp),
        ) {
          Surface(
            shape = CircleShape,
            color = ObsidianBlack.copy(alpha = 0.65f),
            border = BorderStroke(0.5.dp, RoyalGold.copy(alpha = 0.4f)),
          ) {
            Icon(
              imageVector = if (isFavorite) Icons.Rounded.Bookmark else Icons.Rounded.BookmarkBorder,
              contentDescription = if (isFavorite) strings.removeFavorite else strings.addFavorite,
              tint = if (isFavorite) ChampagneGold else IvoryText,
              modifier = Modifier
                .padding(6.dp)
                .size(16.dp),
            )
          }
        }
      }

      if (rankNumber != null) {
        Surface(
          shape = RoundedCornerShape(topEnd = 12.dp, bottomStart = 4.dp),
          color = BurgundyPrimary,
          border = BorderStroke(1.dp, RoyalGold.copy(alpha = 0.65f)),
          modifier = Modifier
            .align(Alignment.BottomStart)
            .padding(8.dp),
        ) {
          Text(
            text = "#$rankNumber",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.ExtraBold,
            color = ChampagneGold,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
          )
        }
      } else {
        Row(
          modifier = Modifier
            .align(Alignment.BottomStart)
            .fillMaxWidth()
            .padding(horizontal = 8.dp, vertical = 8.dp),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(3.dp),
          ) {
            Icon(
              imageVector = Icons.Rounded.Star,
              contentDescription = null,
              tint = ChampagneGold,
              modifier = Modifier.size(13.dp),
            )
            Text(
              text = drama.rating.toString(),
              style = MaterialTheme.typography.labelMedium,
              color = ChampagneGold,
            )
          }
          Surface(
            shape = RoundedCornerShape(6.dp),
            color = ObsidianBlack.copy(alpha = 0.75f),
          ) {
            Text(
              text = strings.episodesShort(drama.episodeCount),
              style = MaterialTheme.typography.labelSmall,
              color = IvoryText,
              modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
            )
          }
        }
      }
    }

    Spacer(modifier = Modifier.height(8.dp))

    Text(
      text = drama.title.resolve(language),
      style = MaterialTheme.typography.titleSmall,
      color = IvoryText,
      maxLines = 1,
      overflow = TextOverflow.Ellipsis,
    )
    Spacer(modifier = Modifier.height(2.dp))
    Text(
      text = "${strings.categoryName(drama.category)} • ${drama.viewsLabel}",
      style = MaterialTheme.typography.bodySmall,
      color = WarmMutedText,
      maxLines = 1,
      overflow = TextOverflow.Ellipsis,
    )
  }
}

@Composable
fun OriginFormatBadge(
  format: DramaOriginFormat,
  strings: AppStrings,
  modifier: Modifier = Modifier,
) {
  val bgColor = when (format) {
    DramaOriginFormat.MOROCCAN_EXCLUSIVE -> BurgundyPrimary.copy(alpha = 0.92f)
    DramaOriginFormat.INTERNATIONAL_DUBBED_DARIJA -> GoldContainer.copy(alpha = 0.94f)
    DramaOriginFormat.INTERNATIONAL_SUBTITLED_DARIJA -> VelvetSurfaceHigh.copy(alpha = 0.92f)
  }
  val textColor = when (format) {
    DramaOriginFormat.MOROCCAN_EXCLUSIVE -> IvoryText
    DramaOriginFormat.INTERNATIONAL_DUBBED_DARIJA -> ChampagneGold
    DramaOriginFormat.INTERNATIONAL_SUBTITLED_DARIJA -> IvoryText
  }
  val borderColor = when (format) {
    DramaOriginFormat.MOROCCAN_EXCLUSIVE -> RoyalGold.copy(alpha = 0.55f)
    DramaOriginFormat.INTERNATIONAL_DUBBED_DARIJA -> RoyalGold.copy(alpha = 0.7f)
    DramaOriginFormat.INTERNATIONAL_SUBTITLED_DARIJA -> SubtleOutline
  }

  Surface(
    modifier = modifier,
    shape = RoundedCornerShape(6.dp),
    color = bgColor,
    border = BorderStroke(0.8.dp, borderColor),
  ) {
    Text(
      text = strings.originLabel(format),
      style = MaterialTheme.typography.labelSmall,
      fontWeight = FontWeight.SemiBold,
      color = textColor,
      maxLines = 1,
      overflow = TextOverflow.Ellipsis,
      modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
    )
  }
}

@Composable
fun ContinueWatchingCard(
  drama: Drama,
  progress: WatchProgress,
  language: AppLanguage,
  strings: AppStrings,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  Surface(
    modifier = modifier
      .width(238.dp)
      .clip(RoundedCornerShape(14.dp))
      .clickable(onClick = onClick)
      .testTag("continue_watching_${drama.id}"),
    shape = RoundedCornerShape(14.dp),
    color = VelvetSurface,
    border = BorderStroke(1.dp, SubtleOutline),
  ) {
    Column {
      Box(
        modifier = Modifier
          .fillMaxWidth()
          .height(118.dp),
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
                colors = listOf(Color.Transparent, ObsidianBlack.copy(alpha = 0.85f))
              )
            ),
        )
        Surface(
          shape = CircleShape,
          color = BurgundyPrimary.copy(alpha = 0.92f),
          border = BorderStroke(1.dp, ChampagneGold),
          modifier = Modifier
            .align(Alignment.Center)
            .size(42.dp),
        ) {
          Icon(
            imageVector = Icons.Rounded.PlayArrow,
            contentDescription = strings.watchNow,
            tint = ChampagneGold,
            modifier = Modifier
              .padding(8.dp)
              .fillMaxSize(),
          )
        }
        Surface(
          shape = RoundedCornerShape(6.dp),
          color = ObsidianBlack.copy(alpha = 0.8f),
          modifier = Modifier
            .align(Alignment.BottomStart)
            .padding(8.dp),
        ) {
          Text(
            text = "${strings.episodeLabel(progress.episodeNumber)} • ${progress.remainingLabel}",
            style = MaterialTheme.typography.labelSmall,
            color = IvoryText,
            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
          )
        }
      }
      LinearProgressIndicator(
        progress = { progress.progressFraction },
        color = RoyalGold,
        trackColor = VelvetSurfaceHigh,
        modifier = Modifier
          .fillMaxWidth()
          .height(3.dp),
      )
      Column(modifier = Modifier.padding(10.dp)) {
        Text(
          text = drama.title.resolve(language),
          style = MaterialTheme.typography.titleSmall,
          color = IvoryText,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
          text = strings.categoryName(drama.category),
          style = MaterialTheme.typography.bodySmall,
          color = WarmMutedText,
          maxLines = 1,
        )
      }
    }
  }
}

@Composable
fun RecentEpisodeCard(
  item: RecentEpisodeItem,
  language: AppLanguage,
  strings: AppStrings,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  Surface(
    modifier = modifier
      .width(216.dp)
      .clip(RoundedCornerShape(14.dp))
      .clickable(onClick = onClick)
      .testTag("recent_ep_${item.episode.id}"),
    shape = RoundedCornerShape(14.dp),
    color = VelvetSurface,
    border = BorderStroke(1.dp, SubtleOutline),
  ) {
    Row(
      modifier = Modifier.padding(10.dp),
      horizontalArrangement = Arrangement.spacedBy(10.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Box(
        modifier = Modifier
          .width(64.dp)
          .height(84.dp)
          .clip(RoundedCornerShape(10.dp)),
      ) {
        DramaArtworkImage(
          imageUrl = item.drama.posterUrl,
          fallbackRes = item.drama.posterRes,
          contentDescription = item.drama.title.resolve(language),
          contentScale = ContentScale.Crop,
          modifier = Modifier.fillMaxSize(),
        )
        Surface(
          shape = RoundedCornerShape(4.dp),
          color = BurgundyPrimary,
          modifier = Modifier
            .align(Alignment.TopStart)
            .padding(4.dp),
        ) {
          Text(
            text = strings.newEpisodeBadge,
            fontSize = 9.sp,
            fontWeight = FontWeight.Bold,
            color = ChampagneGold,
            modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp),
          )
        }
      }

      Column(modifier = Modifier.weight(1f)) {
        Text(
          text = strings.episodeLabel(item.episode.number),
          style = MaterialTheme.typography.labelMedium,
          color = ChampagneGold,
          maxLines = 1,
        )
        Spacer(modifier = Modifier.height(3.dp))
        Text(
          text = item.drama.title.resolve(language),
          style = MaterialTheme.typography.titleSmall,
          color = IvoryText,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
          text = item.episode.title.resolve(language),
          style = MaterialTheme.typography.bodySmall,
          color = WarmMutedText,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
          text = item.episode.durationLabel,
          style = MaterialTheme.typography.labelSmall,
          color = RoyalGold.copy(alpha = 0.85f),
        )
      }
    }
  }
}

@Composable
fun CategoryFilterPill(
  label: String,
  selected: Boolean,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val bgColor by animateColorAsState(
    targetValue = if (selected) BurgundyPrimary else VelvetSurfaceHigh,
    label = "chipBg",
  )
  val borderColor by animateColorAsState(
    targetValue = if (selected) RoyalGold else SubtleOutline,
    label = "chipBorder",
  )
  val contentColor by animateColorAsState(
    targetValue = if (selected) ChampagneGold else IvoryText,
    label = "chipText",
  )

  Surface(
    modifier = modifier
      .minimumInteractiveComponentSize()
      .clip(RoundedCornerShape(24.dp))
      .clickable(onClick = onClick),
    shape = RoundedCornerShape(24.dp),
    color = bgColor,
    border = BorderStroke(1.dp, borderColor),
  ) {
    Text(
      text = label,
      style = MaterialTheme.typography.labelLarge,
      color = contentColor,
      maxLines = 1,
      modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
    )
  }
}

@Composable
fun HonestNoticeCard(
  title: String,
  body: String,
  modifier: Modifier = Modifier,
) {
  Surface(
    modifier = modifier.fillMaxWidth(),
    shape = RoundedCornerShape(16.dp),
    color = VelvetSurfaceHigh,
    border = BorderStroke(1.dp, RoyalGold.copy(alpha = 0.45f)),
  ) {
    Column(
      modifier = Modifier
        .background(
          Brush.horizontalGradient(
            listOf(BurgundyDeep.copy(alpha = 0.35f), Color.Transparent)
          )
        )
        .padding(16.dp),
      verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
      Text(
        text = title,
        style = MaterialTheme.typography.titleSmall,
        color = ChampagneGold,
      )
      Text(
        text = body,
        style = MaterialTheme.typography.bodyMedium,
        color = IvoryText.copy(alpha = 0.9f),
      )
    }
  }
}
