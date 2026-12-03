package com.example.ui.screens.discover

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material.icons.rounded.MovieFilter
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.designsystem.CategoryFilterPill
import com.example.core.designsystem.DramaPosterCard
import com.example.core.designsystem.HonestNoticeCard
import com.example.core.i18n.AppLanguage
import com.example.core.i18n.LocalAppStrings
import com.example.domain.model.DramaCategory
import com.example.domain.model.DramaOriginFormat
import com.example.ui.theme.ChampagneGold
import com.example.ui.theme.IvoryText
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.RoyalGold
import com.example.ui.theme.SubtleOutline
import com.example.ui.theme.VelvetSurfaceHigh
import com.example.ui.theme.WarmMutedText

@Composable
fun DiscoverScreen(
  viewModel: DiscoverViewModel,
  language: AppLanguage,
  onDramaClick: (String) -> Unit,
  modifier: Modifier = Modifier,
) {
  val uiState by viewModel.uiState.collectAsStateWithLifecycle()
  val strings = LocalAppStrings.current

  Column(
    modifier = modifier
      .fillMaxSize()
      .background(ObsidianBlack)
      .windowInsetsPadding(WindowInsets.statusBars)
      .testTag("discover_screen"),
  ) {
    Column(
      modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Text(
        text = strings.discoverTitle,
        style = MaterialTheme.typography.headlineMedium,
        color = IvoryText,
      )

      OutlinedTextField(
        value = uiState.query,
        onValueChange = viewModel::onQueryChange,
        singleLine = true,
        placeholder = {
          Text(
            text = strings.searchHint,
            color = WarmMutedText,
          )
        },
        leadingIcon = {
          Icon(
            imageVector = Icons.Rounded.Search,
            contentDescription = null,
            tint = ChampagneGold,
          )
        },
        trailingIcon = {
          if (uiState.query.isNotEmpty()) {
            IconButton(onClick = { viewModel.onQueryChange("") }) {
              Icon(
                imageVector = Icons.Rounded.Clear,
                contentDescription = strings.closeLabel,
                tint = IvoryText,
              )
            }
          }
        },
        shape = RoundedCornerShape(14.dp),
        colors = OutlinedTextFieldDefaults.colors(
          focusedContainerColor = VelvetSurfaceHigh,
          unfocusedContainerColor = VelvetSurfaceHigh,
          focusedBorderColor = RoyalGold,
          unfocusedBorderColor = SubtleOutline,
          focusedTextColor = IvoryText,
          unfocusedTextColor = IvoryText,
          cursorColor = ChampagneGold,
        ),
        modifier = Modifier
          .fillMaxWidth()
          .testTag("discover_search_input"),
      )
    }

    // Category filter row
    LazyRow(
      contentPadding = PaddingValues(horizontal = 16.dp),
      horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      item {
        CategoryFilterPill(
          label = strings.allCategories,
          selected = uiState.selectedCategory == null,
          onClick = { viewModel.onCategorySelected(null) },
        )
      }
      items(DramaCategory.entries) { category ->
        CategoryFilterPill(
          label = strings.categoryName(category),
          selected = uiState.selectedCategory == category,
          onClick = { viewModel.onCategorySelected(category) },
        )
      }
    }

    Spacer(modifier = Modifier.height(8.dp))

    // Origin / Dubbing filter row
    LazyRow(
      contentPadding = PaddingValues(horizontal = 16.dp),
      horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      item {
        CategoryFilterPill(
          label = strings.filterAllFormats,
          selected = uiState.selectedOrigin == null,
          onClick = { viewModel.onOriginSelected(null) },
        )
      }
      items(DramaOriginFormat.entries) { format ->
        CategoryFilterPill(
          label = strings.originLabel(format),
          selected = uiState.selectedOrigin == format,
          onClick = { viewModel.onOriginSelected(format) },
        )
      }
    }

    Spacer(modifier = Modifier.height(14.dp))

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
    } else if (uiState.filteredDramas.isEmpty()) {
      val emptyCatalog = !uiState.hasPublishedDramas
      Column(
        modifier = Modifier
          .fillMaxSize()
          .padding(32.dp)
          .testTag(if (emptyCatalog) "discover_empty_catalog_state" else "discover_empty_search_state"),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
      ) {
        Icon(
          imageVector = Icons.Rounded.MovieFilter,
          contentDescription = null,
          tint = ChampagneGold.copy(alpha = 0.7f),
          modifier = Modifier.size(56.dp),
        )
        Spacer(modifier = Modifier.height(12.dp))
        Text(
          text = if (emptyCatalog) strings.emptyCatalogTitle else strings.noSearchResultsTitle,
          style = MaterialTheme.typography.titleLarge,
          color = IvoryText,
          textAlign = TextAlign.Center,
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
          text = if (emptyCatalog) strings.emptyCatalogSubtitle else strings.noSearchResultsSubtitle,
          style = MaterialTheme.typography.bodyMedium,
          color = WarmMutedText,
          textAlign = TextAlign.Center,
        )
      }
    } else {
      LazyVerticalGrid(
        columns = GridCells.Adaptive(minSize = 152.dp),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 28.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp),
        modifier = Modifier.fillMaxSize(),
      ) {
        items(uiState.filteredDramas, key = { it.id }) { drama ->
          DramaPosterCard(
            drama = drama,
            language = language,
            strings = strings,
            isFavorite = drama.id in uiState.favoriteIds,
            cardWidth = null,
            onClick = { onDramaClick(drama.id) },
            onFavoriteToggle = { viewModel.toggleFavorite(drama.id) },
          )
        }
      }
    }
  }
}
