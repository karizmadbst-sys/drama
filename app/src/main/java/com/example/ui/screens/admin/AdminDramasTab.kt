package com.example.ui.screens.admin

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.designsystem.DramaArtworkImage
import com.example.core.i18n.AppLanguage
import com.example.core.i18n.LocalAppStrings
import com.example.domain.model.Drama
import com.example.domain.model.DramaCategory
import com.example.domain.model.DramaOriginFormat
import com.example.domain.model.DramaPublishStatus
import com.example.domain.model.MediaUploadState
import com.example.ui.theme.BurgundyDeep
import com.example.ui.theme.BurgundyPrimary
import com.example.ui.theme.ChampagneGold
import com.example.ui.theme.EmeraldFree
import com.example.ui.theme.IvoryText
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.RoseError
import com.example.ui.theme.RoyalGold
import com.example.ui.theme.SubtleOutline
import com.example.ui.theme.VelvetSurface
import com.example.ui.theme.VelvetSurfaceHigh
import com.example.ui.theme.WarmMutedText

@Composable
internal fun AdminDramasTab(
  uiState: AdminDashboardUiState,
  language: AppLanguage,
  isWide: Boolean,
  viewModel: AdminDashboardViewModel,
  modifier: Modifier = Modifier,
) {
  val strings = LocalAppStrings.current
  var editingDrama by remember { mutableStateOf<Drama?>(null) }
  var showEditorDialog by remember { mutableStateOf(false) }
  var dramaPendingDelete by remember { mutableStateOf<Drama?>(null) }

  val dramas = uiState.pagedDramas

  LazyColumn(
    modifier = modifier
      .fillMaxSize()
      .testTag("admin_dramas_tab"),
    contentPadding = PaddingValues(16.dp),
    verticalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    item {
      Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          OutlinedTextField(
            value = uiState.dramaSearchQuery,
            onValueChange = viewModel::updateDramaSearch,
            placeholder = { Text(strings.adminSearchHint, color = WarmMutedText) },
            leadingIcon = {
              Icon(imageVector = Icons.Rounded.Search, contentDescription = null, tint = ChampagneGold)
            },
            singleLine = true,
            colors = adminFieldColors(),
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
              .weight(1f)
              .testTag("admin_drama_search_input"),
          )
          Button(
            onClick = {
              editingDrama = null
              viewModel.resetUploadState()
              showEditorDialog = true
            },
            colors = ButtonDefaults.buttonColors(
              containerColor = RoyalGold,
              contentColor = ObsidianBlack,
            ),
            modifier = Modifier
              .minimumInteractiveComponentSize()
              .testTag("admin_create_drama_button"),
          ) {
            Icon(imageVector = Icons.Rounded.Add, contentDescription = null)
            Spacer(modifier = Modifier.width(4.dp))
            Text(strings.adminCreateDramaCta, fontWeight = FontWeight.Bold)
          }
        }

        // Status filter chips
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          val statusOptions = listOf(
            null to strings.adminFilterAllStatuses,
            DramaPublishStatus.PUBLISHED to strings.adminStatusPublished,
            DramaPublishStatus.DRAFT to strings.adminStatusDraft,
            DramaPublishStatus.ARCHIVED to strings.adminStatusArchived,
          )
          statusOptions.forEach { (status, label) ->
            val selected = uiState.dramaStatusFilter == status
            FilterChip(
              selected = selected,
              onClick = { viewModel.updateDramaStatusFilter(status) },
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

        // Sort chips
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          val sortOptions = listOf(
            AdminDramaSort.NEWEST to strings.adminSortNewest,
            AdminDramaSort.TITLE to strings.adminSortTitle,
            AdminDramaSort.RATING to strings.adminSortRating,
          )
          sortOptions.forEach { (sort, label) ->
            val selected = uiState.dramaSort == sort
            FilterChip(
              selected = selected,
              onClick = { viewModel.updateDramaSort(sort) },
              label = { Text(label) },
              colors = FilterChipDefaults.filterChipColors(
                selectedContainerColor = VelvetSurfaceHigh,
                selectedLabelColor = ChampagneGold,
                containerColor = VelvetSurface,
                labelColor = WarmMutedText,
              ),
              border = FilterChipDefaults.filterChipBorder(
                enabled = true,
                selected = selected,
                selectedBorderColor = RoyalGold,
                borderColor = SubtleOutline,
              ),
              modifier = Modifier.minimumInteractiveComponentSize(),
            )
          }
        }
      }
    }

    if (dramas.isEmpty()) {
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
      items(dramas.chunked(2)) { pair ->
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          pair.forEach { drama ->
            AdminDramaCard(
              drama = drama,
              language = language,
              isSaving = uiState.isSaving,
              onEdit = {
                editingDrama = drama
                viewModel.resetUploadState()
                showEditorDialog = true
              },
              onSetStatus = { status -> viewModel.setDramaStatus(drama.id, status) },
              onToggleFeatured = { featured ->
                viewModel.setDramaStatus(drama.id, drama.publishStatus, featured)
              },
              onDelete = { dramaPendingDelete = drama },
              modifier = Modifier.weight(1f),
            )
          }
          if (pair.size == 1) Spacer(modifier = Modifier.weight(1f))
        }
      }
    } else {
      items(dramas, key = { it.id }) { drama ->
        AdminDramaCard(
          drama = drama,
          language = language,
          isSaving = uiState.isSaving,
          onEdit = {
            editingDrama = drama
            viewModel.resetUploadState()
            showEditorDialog = true
          },
          onSetStatus = { status -> viewModel.setDramaStatus(drama.id, status) },
          onToggleFeatured = { featured ->
            viewModel.setDramaStatus(drama.id, drama.publishStatus, featured)
          },
          onDelete = { dramaPendingDelete = drama },
          modifier = Modifier.fillMaxWidth(),
        )
      }
    }

    item {
      AdminPaginationBar(
        currentPage = uiState.dramaPage,
        totalPages = uiState.totalDramaPages,
        onPrev = { viewModel.setDramaPage(uiState.dramaPage - 1) },
        onNext = { viewModel.setDramaPage(uiState.dramaPage + 1) },
      )
    }
  }

  if (showEditorDialog) {
    DramaEditorDialog(
      initial = editingDrama,
      uiState = uiState,
      viewModel = viewModel,
      onDismiss = { showEditorDialog = false },
      onSaved = { showEditorDialog = false },
    )
  }

  dramaPendingDelete?.let { target ->
    AlertDialog(
      onDismissRequest = { dramaPendingDelete = null },
      containerColor = VelvetSurface,
      title = { Text(strings.adminConfirmDeleteTitle, color = RoseError, fontWeight = FontWeight.Bold) },
      text = {
        Text(
          text = "${strings.adminConfirmDeleteBody}\n\n${target.title.resolve(language)} (${target.id})",
          color = IvoryText,
        )
      },
      confirmButton = {
        Button(
          onClick = {
            viewModel.deleteDrama(target.id)
            dramaPendingDelete = null
          },
          colors = ButtonDefaults.buttonColors(containerColor = BurgundyDeep, contentColor = RoseError),
        ) {
          Text(strings.adminDeleteCta, fontWeight = FontWeight.Bold)
        }
      },
      dismissButton = {
        TextButton(onClick = { dramaPendingDelete = null }) {
          Text(strings.closeLabel, color = ChampagneGold)
        }
      },
    )
  }
}

@Composable
private fun AdminDramaCard(
  drama: Drama,
  language: AppLanguage,
  isSaving: Boolean,
  onEdit: () -> Unit,
  onSetStatus: (DramaPublishStatus) -> Unit,
  onToggleFeatured: (Boolean) -> Unit,
  onDelete: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val strings = LocalAppStrings.current
  val isPublished = drama.publishStatus == DramaPublishStatus.PUBLISHED
  val isArchived = drama.publishStatus == DramaPublishStatus.ARCHIVED

  Surface(
    shape = RoundedCornerShape(16.dp),
    color = VelvetSurface,
    border = BorderStroke(
      1.dp,
      if (drama.isFeatured) RoyalGold.copy(alpha = 0.65f) else SubtleOutline,
    ),
    modifier = modifier,
  ) {
    Column(
      modifier = Modifier.padding(12.dp),
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.Top,
      ) {
        DramaArtworkImage(
          imageUrl = drama.posterUrl,
          fallbackRes = drama.posterRes,
          contentDescription = drama.title.resolve(language),
          contentScale = ContentScale.Crop,
          modifier = Modifier
            .size(width = 74.dp, height = 104.dp)
            .clip(RoundedCornerShape(10.dp)),
        )

        Column(
          modifier = Modifier.weight(1f),
          verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
          Text(
            text = drama.title.resolve(language),
            style = MaterialTheme.typography.titleMedium,
            color = IvoryText,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
          Text(
            text = "${drama.id} • ${drama.countryOfOrigin} • ${drama.releaseYear}",
            style = MaterialTheme.typography.labelSmall,
            color = WarmMutedText,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
          Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            AdminStatusBadge(
              text = strings.publishStatusLabel(drama.publishStatus),
              isPositive = isPublished,
              isError = isArchived,
              isGold = !isPublished && !isArchived,
            )
            AdminStatusBadge(text = strings.categoryName(drama.category))
            AdminStatusBadge(text = strings.episodesShort(drama.episodeCount))
            if (drama.isFeatured) {
              AdminStatusBadge(text = strings.featuredBadge, isGold = true)
            }
          }
          Text(
            text = drama.synopsis.resolve(language),
            style = MaterialTheme.typography.bodySmall,
            color = WarmMutedText,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
          )
        }
      }

      Row(
        modifier = Modifier
          .fillMaxWidth()
          .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        OutlinedButton(
          onClick = onEdit,
          border = BorderStroke(1.dp, RoyalGold.copy(alpha = 0.7f)),
          modifier = Modifier
            .minimumInteractiveComponentSize()
            .testTag("admin_edit_drama_${drama.id}"),
        ) {
          Icon(imageVector = Icons.Rounded.Edit, contentDescription = null, modifier = Modifier.size(16.dp), tint = ChampagneGold)
          Spacer(modifier = Modifier.width(4.dp))
          Text(strings.adminEditDramaTitle, color = ChampagneGold)
        }

        if (!isPublished) {
          Button(
            onClick = { onSetStatus(DramaPublishStatus.PUBLISHED) },
            enabled = !isSaving,
            colors = ButtonDefaults.buttonColors(
              containerColor = EmeraldFree.copy(alpha = 0.2f),
              contentColor = EmeraldFree,
            ),
            border = BorderStroke(1.dp, EmeraldFree),
            modifier = Modifier.minimumInteractiveComponentSize(),
          ) {
            Text(strings.adminPublishCta)
          }
        } else {
          OutlinedButton(
            onClick = { onSetStatus(DramaPublishStatus.DRAFT) },
            enabled = !isSaving,
            border = BorderStroke(1.dp, SubtleOutline),
            modifier = Modifier.minimumInteractiveComponentSize(),
          ) {
            Text(strings.adminUnpublishCta, color = WarmMutedText)
          }
        }

        OutlinedButton(
          onClick = { onToggleFeatured(!drama.isFeatured) },
          enabled = !isSaving,
          border = BorderStroke(1.dp, if (drama.isFeatured) RoyalGold else SubtleOutline),
          modifier = Modifier.minimumInteractiveComponentSize(),
        ) {
          Icon(
            imageVector = Icons.Rounded.Star,
            contentDescription = null,
            tint = if (drama.isFeatured) RoyalGold else WarmMutedText,
            modifier = Modifier.size(16.dp),
          )
          Spacer(modifier = Modifier.width(4.dp))
          Text(
            text = strings.featuredBadge,
            color = if (drama.isFeatured) ChampagneGold else WarmMutedText,
          )
        }

        if (!isArchived) {
          OutlinedButton(
            onClick = { onSetStatus(DramaPublishStatus.ARCHIVED) },
            enabled = !isSaving,
            border = BorderStroke(1.dp, SubtleOutline),
            modifier = Modifier.minimumInteractiveComponentSize(),
          ) {
            Text(strings.adminArchiveCta, color = WarmMutedText)
          }
        }

        OutlinedButton(
          onClick = onDelete,
          enabled = !isSaving,
          border = BorderStroke(1.dp, RoseError.copy(alpha = 0.7f)),
          modifier = Modifier.minimumInteractiveComponentSize(),
        ) {
          Icon(imageVector = Icons.Rounded.Delete, contentDescription = strings.adminDeleteCta, tint = RoseError, modifier = Modifier.size(18.dp))
        }
      }
    }
  }
}

@Composable
private fun DramaEditorDialog(
  initial: Drama?,
  uiState: AdminDashboardUiState,
  viewModel: AdminDashboardViewModel,
  onDismiss: () -> Unit,
  onSaved: () -> Unit,
) {
  val strings = LocalAppStrings.current
  var slugId by remember { mutableStateOf(initial?.id ?: "") }
  var titleDarija by remember { mutableStateOf(initial?.title?.darija ?: "") }
  var titleArabic by remember { mutableStateOf(initial?.title?.arabic ?: "") }
  var titleFrench by remember { mutableStateOf(initial?.title?.french ?: "") }
  var synopsisDarija by remember { mutableStateOf(initial?.synopsis?.darija ?: "") }
  var synopsisArabic by remember { mutableStateOf(initial?.synopsis?.arabic ?: "") }
  var synopsisFrench by remember { mutableStateOf(initial?.synopsis?.french ?: "") }
  var countryOfOrigin by remember { mutableStateOf(initial?.countryOfOrigin ?: "Morocco") }
  var category by remember { mutableStateOf(initial?.category ?: DramaCategory.ROMANCE) }
  var originFormat by remember { mutableStateOf(initial?.originFormat ?: DramaOriginFormat.MOROCCAN_EXCLUSIVE) }
  var publishStatus by remember { mutableStateOf(initial?.publishStatus ?: DramaPublishStatus.DRAFT) }
  var releaseYearText by remember { mutableStateOf((initial?.releaseYear ?: 2026).toString()) }
  var featured by remember { mutableStateOf(initial?.isFeatured ?: false) }
  var trending by remember { mutableStateOf(initial?.isTrending ?: false) }
  var popular by remember { mutableStateOf(initial?.isPopular ?: false) }
  var posterUrl by remember { mutableStateOf(initial?.posterUrl ?: "") }
  var bannerUrl by remember { mutableStateOf(initial?.bannerUrl ?: "") }

  val resolvedAssetId = (initial?.id ?: slugId.ifBlank { "drama_${System.currentTimeMillis()}" })
    .trim().lowercase().replace(Regex("[^a-z0-9_-]"), "_")

  val posterPicker = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.PickVisualMedia(),
  ) { uri ->
    if (uri != null) {
      viewModel.uploadAsset(
        storagePath = "posters/$resolvedAssetId/poster.jpg",
        fileUri = uri,
        contentType = "image/jpeg",
        targetTag = "poster",
        onCompleted = { downloadUrl, _ -> posterUrl = downloadUrl },
      )
    }
  }

  val bannerPicker = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.PickVisualMedia(),
  ) { uri ->
    if (uri != null) {
      viewModel.uploadAsset(
        storagePath = "banners/$resolvedAssetId/banner.jpg",
        fileUri = uri,
        contentType = "image/jpeg",
        targetTag = "banner",
        onCompleted = { downloadUrl, _ -> bannerUrl = downloadUrl },
      )
    }
  }

  AlertDialog(
    onDismissRequest = onDismiss,
    containerColor = VelvetSurface,
    title = {
      Text(
        text = if (initial == null) strings.adminNewDramaTitle else strings.adminEditDramaTitle,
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
        if (initial == null) {
          OutlinedTextField(
            value = slugId,
            onValueChange = { slugId = it },
            label = { Text(strings.adminFieldIdSlug) },
            singleLine = true,
            colors = adminFieldColors(),
            modifier = Modifier.fillMaxWidth(),
          )
        }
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
        OutlinedTextField(
          value = synopsisDarija,
          onValueChange = { synopsisDarija = it },
          label = { Text(strings.adminFieldSynopsisDarija) },
          minLines = 2,
          colors = adminFieldColors(),
          modifier = Modifier.fillMaxWidth(),
        )
        OutlinedTextField(
          value = synopsisArabic,
          onValueChange = { synopsisArabic = it },
          label = { Text(strings.adminFieldSynopsisArabic) },
          minLines = 2,
          colors = adminFieldColors(),
          modifier = Modifier.fillMaxWidth(),
        )
        OutlinedTextField(
          value = synopsisFrench,
          onValueChange = { synopsisFrench = it },
          label = { Text(strings.adminFieldSynopsisFrench) },
          minLines = 2,
          colors = adminFieldColors(),
          modifier = Modifier.fillMaxWidth(),
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          OutlinedTextField(
            value = countryOfOrigin,
            onValueChange = { countryOfOrigin = it },
            label = { Text(strings.adminFieldCountryOrigin) },
            singleLine = true,
            colors = adminFieldColors(),
            modifier = Modifier.weight(1.2f),
          )
          OutlinedTextField(
            value = releaseYearText,
            onValueChange = { releaseYearText = it },
            label = { Text(strings.adminFieldReleaseYear) },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            singleLine = true,
            colors = adminFieldColors(),
            modifier = Modifier.weight(0.8f),
          )
        }

        Text(strings.adminFieldCategory, style = MaterialTheme.typography.labelLarge, color = ChampagneGold)
        Row(
          modifier = Modifier.horizontalScroll(rememberScrollState()),
          horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          DramaCategory.entries.forEach { cat ->
            FilterChip(
              selected = category == cat,
              onClick = { category = cat },
              label = { Text(strings.categoryName(cat)) },
              colors = FilterChipDefaults.filterChipColors(
                selectedContainerColor = BurgundyPrimary,
                selectedLabelColor = ChampagneGold,
                containerColor = VelvetSurfaceHigh,
                labelColor = WarmMutedText,
              ),
            )
          }
        }

        Text(strings.adminFieldOriginFormat, style = MaterialTheme.typography.labelLarge, color = ChampagneGold)
        Row(
          modifier = Modifier.horizontalScroll(rememberScrollState()),
          horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          DramaOriginFormat.entries.forEach { fmt ->
            FilterChip(
              selected = originFormat == fmt,
              onClick = { originFormat = fmt },
              label = { Text(strings.originLabel(fmt)) },
              colors = FilterChipDefaults.filterChipColors(
                selectedContainerColor = BurgundyPrimary,
                selectedLabelColor = ChampagneGold,
                containerColor = VelvetSurfaceHigh,
                labelColor = WarmMutedText,
              ),
            )
          }
        }

        Row(
          modifier = Modifier.horizontalScroll(rememberScrollState()),
          horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          DramaPublishStatus.entries.forEach { st ->
            FilterChip(
              selected = publishStatus == st,
              onClick = { publishStatus = st },
              label = { Text(strings.publishStatusLabel(st)) },
              colors = FilterChipDefaults.filterChipColors(
                selectedContainerColor = BurgundyPrimary,
                selectedLabelColor = ChampagneGold,
                containerColor = VelvetSurfaceHigh,
                labelColor = WarmMutedText,
              ),
            )
          }
        }

        // Artwork Uploads (Zero-permission PickVisualMedia)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          OutlinedButton(
            onClick = {
              posterPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
            },
            border = BorderStroke(1.dp, RoyalGold),
            modifier = Modifier.weight(1f),
          ) {
            Icon(imageVector = Icons.Rounded.Image, contentDescription = null, tint = ChampagneGold, modifier = Modifier.size(16.dp))
            Spacer(modifier = Modifier.width(4.dp))
            Text(strings.adminUploadPosterCta, color = ChampagneGold, maxLines = 1, overflow = TextOverflow.Ellipsis)
          }
          OutlinedButton(
            onClick = {
              bannerPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
            },
            border = BorderStroke(1.dp, RoyalGold),
            modifier = Modifier.weight(1f),
          ) {
            Icon(imageVector = Icons.Rounded.Image, contentDescription = null, tint = ChampagneGold, modifier = Modifier.size(16.dp))
            Spacer(modifier = Modifier.width(4.dp))
            Text(strings.adminUploadBannerCta, color = ChampagneGold, maxLines = 1, overflow = TextOverflow.Ellipsis)
          }
        }

        val uploadState = uiState.uploadState
        if (uploadState is MediaUploadState.Uploading && (uiState.uploadTargetTag == "poster" || uiState.uploadTargetTag == "banner")) {
          val pct = (uploadState.progressFraction * 100).toInt().coerceIn(0, 100)
          Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(strings.adminUploadingProgress(pct), style = MaterialTheme.typography.labelSmall, color = ChampagneGold)
            LinearProgressIndicator(
              progress = { uploadState.progressFraction },
              color = RoyalGold,
              trackColor = VelvetSurfaceHigh,
              modifier = Modifier.fillMaxWidth(),
            )
          }
        }

        if (posterUrl.isNotBlank() || bannerUrl.isNotBlank()) {
          Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            if (posterUrl.isNotBlank()) {
              DramaArtworkImage(
                imageUrl = posterUrl,
                fallbackRes = initial?.posterRes ?: R.drawable.img_poster_riad_secrets,
                contentDescription = null,
                modifier = Modifier
                  .size(width = 48.dp, height = 68.dp)
                  .clip(RoundedCornerShape(8.dp)),
              )
            }
            if (bannerUrl.isNotBlank()) {
              DramaArtworkImage(
                imageUrl = bannerUrl,
                fallbackRes = initial?.bannerRes ?: R.drawable.img_hero_casablanca_nights,
                contentDescription = null,
                modifier = Modifier
                  .height(68.dp)
                  .weight(1f)
                  .clip(RoundedCornerShape(8.dp)),
              )
            }
          }
        }

        AdminSwitchLine(strings.adminFieldFeaturedToggle, featured) { featured = it }
        AdminSwitchLine(strings.adminFieldTrendingToggle, trending) { trending = it }
        AdminSwitchLine(strings.adminFieldPopularToggle, popular) { popular = it }
      }
    },
    confirmButton = {
      Button(
        onClick = {
          val resolvedTitleDarija = titleDarija.trim().ifBlank {
            titleArabic.trim().ifBlank { titleFrench.trim() }
          }
          val resolvedTitleArabic = titleArabic.trim().ifBlank { resolvedTitleDarija }
          val resolvedTitleFrench = titleFrench.trim().ifBlank { resolvedTitleDarija }
          val resolvedSynopsisDarija = synopsisDarija.trim().ifBlank {
            synopsisArabic.trim().ifBlank { synopsisFrench.trim() }
          }
          val resolvedSynopsisArabic = synopsisArabic.trim().ifBlank { resolvedSynopsisDarija }
          val resolvedSynopsisFrench = synopsisFrench.trim().ifBlank { resolvedSynopsisDarija }
          viewModel.saveDrama(
            existingId = initial?.id,
            slugId = slugId,
            titleDarija = resolvedTitleDarija,
            titleArabic = resolvedTitleArabic,
            titleFrench = resolvedTitleFrench,
            synopsisDarija = resolvedSynopsisDarija,
            synopsisArabic = resolvedSynopsisArabic,
            synopsisFrench = resolvedSynopsisFrench,
            countryOfOrigin = countryOfOrigin,
            category = category,
            originFormat = originFormat,
            releaseYear = releaseYearText.toIntOrNull() ?: 2026,
            freeEpisodeCount = initial?.freeEpisodeCount ?: 999,
            publishStatus = publishStatus,
            featured = featured,
            trending = trending,
            popular = popular,
            posterUrl = posterUrl.ifBlank { null },
            bannerUrl = bannerUrl.ifBlank { null },
          )
          onSaved()
        },
        enabled = !uiState.isSaving &&
          uiState.uploadState !is MediaUploadState.Uploading &&
          (titleDarija.isNotBlank() || titleArabic.isNotBlank() || titleFrench.isNotBlank()),
        colors = ButtonDefaults.buttonColors(containerColor = RoyalGold, contentColor = ObsidianBlack),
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
private fun AdminSwitchLine(
  label: String,
  checked: Boolean,
  onCheckedChange: (Boolean) -> Unit,
) {
  Row(
    modifier = Modifier.fillMaxWidth(),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.SpaceBetween,
  ) {
    Text(label, style = MaterialTheme.typography.bodyMedium, color = IvoryText)
    Switch(
      checked = checked,
      onCheckedChange = onCheckedChange,
      colors = SwitchDefaults.colors(
        checkedThumbColor = ObsidianBlack,
        checkedTrackColor = RoyalGold,
      ),
    )
  }
}
