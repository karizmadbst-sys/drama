package com.example.ui.screens.admin

import android.net.Uri
import android.provider.OpenableColumns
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Audiotrack
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Subtitles
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.ui.layout.ContentScale
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.compose.ContentFrame
import androidx.media3.ui.compose.SURFACE_TYPE_TEXTURE_VIEW
import com.google.firebase.Firebase
import com.google.firebase.storage.storage
import com.example.R
import com.example.core.designsystem.DramaArtworkImage
import com.example.core.i18n.AppLanguage
import com.example.core.i18n.LocalAppStrings
import com.example.data.media.FirebaseStorageMediaResolver
import com.example.domain.model.AudioTrackSource
import com.example.domain.model.Drama
import com.example.domain.model.DramaPublishStatus
import com.example.domain.model.Episode
import com.example.domain.model.LocalizedText
import com.example.domain.model.MediaUploadState
import com.example.domain.model.SubtitleTrackSource
import com.example.domain.model.VideoProcessingStatus
import com.example.domain.model.VideoUploadValidator
import com.example.ui.theme.BurgundyDeep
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
import kotlinx.coroutines.tasks.await

@Composable
internal fun AdminEpisodesMediaTab(
  uiState: AdminDashboardUiState,
  language: AppLanguage,
  isWide: Boolean,
  viewModel: AdminDashboardViewModel,
  modifier: Modifier = Modifier,
) {
  val strings = LocalAppStrings.current
  val selectedDrama = uiState.selectedDramaForEpisodes
  var editingEpisode by remember { mutableStateOf<Episode?>(null) }
  var showEpisodeDialog by remember { mutableStateOf(false) }
  var episodePendingDelete by remember { mutableStateOf<Episode?>(null) }

  LazyColumn(
    modifier = modifier
      .fillMaxSize()
      .testTag("admin_episodes_tab"),
    contentPadding = PaddingValues(16.dp),
    verticalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    item {
      Surface(
        shape = RoundedCornerShape(16.dp),
        color = VelvetSurface,
        border = BorderStroke(1.dp, RoyalGold.copy(alpha = 0.55f)),
        modifier = Modifier
          .fillMaxWidth()
          .testTag("admin_episodes_management_header"),
      ) {
        Column(
          modifier = Modifier.padding(14.dp),
          verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
          Text(
            text = strings.adminEpisodesManagementTitle,
            style = MaterialTheme.typography.titleMedium,
            color = ChampagneGold,
            fontWeight = FontWeight.Bold,
          )
          Text(
            text = strings.adminEpisodesManagementSubtitle,
            style = MaterialTheme.typography.bodySmall,
            color = WarmMutedText,
          )
        }
      }
    }

    item {
      Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
          text = strings.adminSelectDramaPrompt,
          style = MaterialTheme.typography.titleSmall,
          color = ChampagneGold,
          fontWeight = FontWeight.Bold,
        )
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          uiState.dramas.forEach { drama ->
            val selected = selectedDrama?.id == drama.id
            FilterChip(
              selected = selected,
              onClick = { viewModel.selectDramaForEpisodes(drama.id) },
              label = { Text(drama.title.resolve(language), maxLines = 1) },
              colors = FilterChipDefaults.filterChipColors(
                selectedContainerColor = BurgundyPrimary,
                selectedLabelColor = ChampagneGold,
                containerColor = VelvetSurfaceHigh,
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

        if (selectedDrama != null) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            AdminStatusBadge(
              text = strings.publishStatusLabel(selectedDrama.publishStatus),
              isPositive = selectedDrama.publishStatus == DramaPublishStatus.PUBLISHED,
              isGold = selectedDrama.publishStatus == DramaPublishStatus.DRAFT,
              isError = selectedDrama.publishStatus == DramaPublishStatus.ARCHIVED,
            )
            if (selectedDrama.publishStatus != DramaPublishStatus.PUBLISHED) {
              OutlinedButton(
                onClick = { viewModel.setDramaStatus(selectedDrama.id, DramaPublishStatus.PUBLISHED) },
                enabled = !uiState.isSaving,
                border = BorderStroke(1.dp, EmeraldFree.copy(alpha = 0.8f)),
                modifier = Modifier.minimumInteractiveComponentSize(),
              ) {
                Text(strings.adminPublishCta, color = EmeraldFree, maxLines = 1)
              }
            }
          }

          Button(
            onClick = {
              editingEpisode = null
              viewModel.resetUploadState()
              showEpisodeDialog = true
            },
            colors = ButtonDefaults.buttonColors(
              containerColor = RoyalGold,
              contentColor = ObsidianBlack,
            ),
            modifier = Modifier
              .fillMaxWidth()
              .minimumInteractiveComponentSize()
              .testTag("admin_create_episode_button"),
          ) {
            Icon(imageVector = Icons.Rounded.Add, contentDescription = null)
            Spacer(modifier = Modifier.width(6.dp))
            Text(strings.adminCreateEpisodeCta, fontWeight = FontWeight.Bold)
          }
        }
      }
    }

    if (selectedDrama == null) {
      item {
        Text(
          text = strings.adminNoAnalyticsData,
          style = MaterialTheme.typography.bodyMedium,
          color = WarmMutedText,
        )
      }
    } else if (selectedDrama.episodes.isEmpty()) {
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
    } else {
      itemsIndexed(
        selectedDrama.episodes,
        key = { index, ep -> "${ep.id}_${ep.seasonNumber}_${ep.number}_$index" },
      ) { index, ep ->
        AdminEpisodeCard(
          drama = selectedDrama,
          episode = ep,
          language = language,
          canMoveUp = index > 0,
          canMoveDown = index < selectedDrama.episodes.lastIndex,
          isSaving = uiState.isSaving,
          onMoveUp = { viewModel.moveEpisode(selectedDrama.id, index, -1) },
          onMoveDown = { viewModel.moveEpisode(selectedDrama.id, index, 1) },
          onEdit = {
            editingEpisode = ep
            viewModel.resetUploadState()
            showEpisodeDialog = true
          },
          onTogglePublish = {
            viewModel.toggleEpisodePublished(selectedDrama.id, ep)
          },
          onDelete = {
            episodePendingDelete = ep
          },
          onVerify = {
            viewModel.verifyEpisodeVideo(
              dramaId = selectedDrama.id,
              episodeNumber = ep.number,
              streamUrl = ep.streamUrl,
              storagePath = ep.storagePathPlaceholder.takeIf { it.isNotBlank() && !it.startsWith("gs://drama-maghreb-media/") },
            )
          },
        )
      }
    }
  }

  if (showEpisodeDialog && selectedDrama != null) {
    EpisodeMediaEditorDialog(
      drama = selectedDrama,
      initial = editingEpisode,
      uiState = uiState,
      viewModel = viewModel,
      onDismiss = { showEpisodeDialog = false },
      onSaved = { showEpisodeDialog = false },
    )
  }

  val targetToDelete = episodePendingDelete
  if (targetToDelete != null && selectedDrama != null) {
    AlertDialog(
      onDismissRequest = { episodePendingDelete = null },
      containerColor = VelvetSurface,
      title = {
        Text(
          text = strings.adminConfirmDeleteTitle,
          color = ChampagneGold,
          fontWeight = FontWeight.Bold,
        )
      },
      text = {
        Text(
          text = "${strings.adminConfirmDeleteEpisodeBody}\n\n${strings.episodeLabel(targetToDelete.number)}: ${targetToDelete.title.resolve(language)}",
          color = IvoryText,
        )
      },
      confirmButton = {
        Button(
          onClick = {
            viewModel.deleteEpisode(selectedDrama.id, targetToDelete.id)
            episodePendingDelete = null
          },
          colors = ButtonDefaults.buttonColors(containerColor = RoseError, contentColor = IvoryText),
          modifier = Modifier.testTag("admin_confirm_delete_episode_button"),
        ) {
          Text(strings.adminDeleteCta, fontWeight = FontWeight.Bold)
        }
      },
      dismissButton = {
        TextButton(onClick = { episodePendingDelete = null }) {
          Text(strings.closeLabel, color = ChampagneGold)
        }
      },
    )
  }

  uiState.subtitlePreviewContent?.let { previewText ->
    val validation = uiState.subtitleValidation
    AlertDialog(
      onDismissRequest = viewModel::dismissSubtitlePreview,
      containerColor = VelvetSurface,
      title = {
        Text(
          text = strings.adminSubtitlesManagerTitle,
          color = ChampagneGold,
          fontWeight = FontWeight.Bold,
        )
      },
      text = {
        Column(
          modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState()),
          verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          if (validation != null) {
            AdminStatusBadge(
              text = if (validation.isValid) {
                strings.adminSubtitleValidBadge(validation.format, validation.cueCount)
              } else {
                strings.adminSubtitleInvalidError
              },
              isPositive = validation.isValid,
              isError = !validation.isValid,
            )
          }
          Surface(
            shape = RoundedCornerShape(10.dp),
            color = VelvetSurfaceHigh,
            modifier = Modifier.fillMaxWidth(),
          ) {
            Text(
              text = previewText.take(2000),
              style = MaterialTheme.typography.bodySmall,
              color = IvoryText,
              modifier = Modifier.padding(10.dp),
            )
          }
        }
      },
      confirmButton = {
        TextButton(onClick = viewModel::dismissSubtitlePreview) {
          Text(strings.closeLabel, color = ChampagneGold)
        }
      },
    )
  }
}

@Composable
private fun AdminEpisodeCard(
  drama: Drama,
  episode: Episode,
  language: AppLanguage,
  canMoveUp: Boolean,
  canMoveDown: Boolean,
  isSaving: Boolean,
  onMoveUp: () -> Unit,
  onMoveDown: () -> Unit,
  onEdit: () -> Unit,
  onTogglePublish: () -> Unit,
  onDelete: () -> Unit,
  onVerify: () -> Unit,
) {
  val strings = LocalAppStrings.current
  val isVerifiedReady = episode.videoStatus == VideoProcessingStatus.VERIFIED_READY
  val isVerifyFailed = episode.videoStatus == VideoProcessingStatus.VERIFICATION_FAILED

  Surface(
    shape = RoundedCornerShape(16.dp),
    color = VelvetSurface,
    border = BorderStroke(1.dp, SubtleOutline),
    modifier = Modifier.fillMaxWidth(),
  ) {
    Column(
      modifier = Modifier.padding(12.dp),
      verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        DramaArtworkImage(
          imageUrl = episode.thumbnailUrl ?: drama.posterUrl,
          fallbackRes = drama.posterRes,
          contentDescription = episode.title.resolve(language),
          modifier = Modifier
            .size(width = 88.dp, height = 56.dp)
            .clip(RoundedCornerShape(8.dp)),
        )
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
          Text(
            text = "S${episode.seasonNumber} • ${strings.episodeLabel(episode.number)}: ${episode.title.resolve(language)}",
            style = MaterialTheme.typography.titleSmall,
            color = IvoryText,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
          Text(
            text = "${episode.durationLabel} • ${episode.subtitles.size} sub • ${episode.audioTracks.size} audio",
            style = MaterialTheme.typography.labelSmall,
            color = WarmMutedText,
          )
          Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            AdminStatusBadge(
              text = strings.badgeFree,
              isPositive = true,
            )
            AdminStatusBadge(
              text = if (episode.isPublished) strings.adminStatusPublished else strings.adminStatusDraft,
              isPositive = episode.isPublished,
            )
            AdminStatusBadge(
              text = strings.videoStatusLabel(episode.videoStatus),
              isPositive = isVerifiedReady,
              isError = isVerifyFailed,
              isGold = episode.videoStatus == VideoProcessingStatus.PENDING_VERIFICATION,
            )
          }
        }
      }

      if (!episode.videoVerificationDetail.isNullOrBlank()) {
        Text(
          text = episode.videoVerificationDetail,
          style = MaterialTheme.typography.labelSmall,
          color = if (isVerifyFailed) RoseError else WarmMutedText,
        )
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        IconButton(
          onClick = onMoveUp,
          enabled = canMoveUp && !isSaving,
          modifier = Modifier.size(48.dp),
        ) {
          Icon(
            imageVector = Icons.Rounded.ArrowUpward,
            contentDescription = strings.adminMoveUpCta,
            tint = if (canMoveUp) ChampagneGold else WarmMutedText.copy(alpha = 0.4f),
          )
        }
        IconButton(
          onClick = onMoveDown,
          enabled = canMoveDown && !isSaving,
          modifier = Modifier.size(48.dp),
        ) {
          Icon(
            imageVector = Icons.Rounded.ArrowDownward,
            contentDescription = strings.adminMoveDownCta,
            tint = if (canMoveDown) ChampagneGold else WarmMutedText.copy(alpha = 0.4f),
          )
        }
        OutlinedButton(
          onClick = onEdit,
          border = BorderStroke(1.dp, RoyalGold.copy(alpha = 0.7f)),
          modifier = Modifier
            .weight(1f)
            .minimumInteractiveComponentSize()
            .testTag("admin_edit_episode_${episode.number}"),
        ) {
          Icon(imageVector = Icons.Rounded.Edit, contentDescription = null, tint = ChampagneGold, modifier = Modifier.size(16.dp))
          Spacer(modifier = Modifier.width(4.dp))
          Text(strings.adminEditEpisodeTitle, color = ChampagneGold, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        IconButton(
          onClick = onDelete,
          enabled = !isSaving,
          modifier = Modifier
            .size(48.dp)
            .testTag("admin_delete_episode_${episode.number}"),
        ) {
          Icon(
            imageVector = Icons.Rounded.Delete,
            contentDescription = strings.adminDeleteCta,
            tint = RoseError,
          )
        }
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        OutlinedButton(
          onClick = onTogglePublish,
          enabled = !isSaving,
          border = BorderStroke(
            width = 1.dp,
            color = if (episode.isPublished) RoyalGold.copy(alpha = 0.75f) else EmeraldFree.copy(alpha = 0.85f),
          ),
          modifier = Modifier
            .weight(1f)
            .minimumInteractiveComponentSize()
            .testTag("admin_toggle_publish_episode_${episode.number}"),
        ) {
          Text(
            text = if (episode.isPublished) strings.adminUnpublishCta else strings.adminPublishCta,
            color = if (episode.isPublished) ChampagneGold else EmeraldFree,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
          )
        }
        OutlinedButton(
          onClick = onVerify,
          enabled = !isSaving && (!episode.streamUrl.isNullOrBlank() || episode.storagePathPlaceholder.isNotBlank()),
          border = BorderStroke(1.dp, EmeraldFree.copy(alpha = 0.7f)),
          modifier = Modifier
            .weight(1f)
            .minimumInteractiveComponentSize()
            .testTag("admin_verify_episode_${episode.number}"),
        ) {
          Icon(imageVector = Icons.Rounded.Verified, contentDescription = null, tint = EmeraldFree, modifier = Modifier.size(16.dp))
          Spacer(modifier = Modifier.width(4.dp))
          Text(strings.adminVerifyVideoCta, color = EmeraldFree, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
      }
    }
  }
}

@Composable
private fun EpisodeMediaEditorDialog(
  drama: Drama,
  initial: Episode?,
  uiState: AdminDashboardUiState,
  viewModel: AdminDashboardViewModel,
  onDismiss: () -> Unit,
  onSaved: () -> Unit,
) {
  val strings = LocalAppStrings.current
  val context = LocalContext.current

  var selectedDramaId by remember(drama.id) { mutableStateOf(drama.id) }
  val activeDrama = uiState.dramas.firstOrNull { it.id == selectedDramaId } ?: drama
  val nextNum = remember(activeDrama.id, activeDrama.episodes.size) {
    (activeDrama.episodes.maxOfOrNull { it.number } ?: 0) + 1
  }

  var seasonText by remember { mutableStateOf((initial?.seasonNumber ?: 1).toString()) }
  var numberText by remember { mutableStateOf((initial?.number ?: nextNum).toString()) }
  var titleDarija by remember { mutableStateOf(initial?.title?.darija ?: "") }
  var titleArabic by remember { mutableStateOf(initial?.title?.arabic ?: "") }
  var titleFrench by remember { mutableStateOf(initial?.title?.french ?: "") }
  var descDarija by remember { mutableStateOf(initial?.description?.darija ?: "") }
  var descArabic by remember { mutableStateOf(initial?.description?.arabic ?: "") }
  var descFrench by remember { mutableStateOf(initial?.description?.french ?: "") }
  var durationLabel by remember { mutableStateOf(initial?.durationLabel ?: "2:10") }
  var isPublished by remember { mutableStateOf(initial?.isPublished ?: true) }
  var pickedVideoUri by remember { mutableStateOf<Uri?>(null) }
  var showVideoPreviewDialog by remember { mutableStateOf(false) }
  var thumbnailUrl by remember { mutableStateOf(initial?.thumbnailUrl ?: "") }
  var streamUrl by remember { mutableStateOf(initial?.streamUrl ?: "") }
  var storagePath by remember {
    mutableStateOf(
      initial?.storagePathPlaceholder?.takeIf { !it.startsWith("gs://drama-maghreb-media/") } ?: ""
    )
  }
  var selectedVideoMimeType by remember { mutableStateOf(initial?.streamMimeType) }
  var selectedVideoFileName by remember { mutableStateOf<String?>(null) }
  var videoStatus by remember { mutableStateOf(initial?.videoStatus ?: VideoProcessingStatus.NONE) }
  var subtitles by remember { mutableStateOf(initial?.subtitles ?: emptyList()) }
  var audioTracks by remember { mutableStateOf(initial?.audioTracks ?: emptyList()) }
  var primaryLanguage by remember {
    mutableStateOf(
      initial?.audioTracks?.firstOrNull { it.isDefault }?.languageCode
        ?: initial?.audioTracks?.firstOrNull()?.languageCode
        ?: "ary"
    )
  }
  var showAdvancedStreamUrl by remember {
    val initialUrl = initial?.streamUrl.orEmpty()
    mutableStateOf(
      initialUrl.isNotBlank() && !FirebaseStorageMediaResolver.isFirebaseStorageDownloadUrl(initialUrl)
    )
  }
  var localValidationError by remember { mutableStateOf<String?>(null) }

  // Subtitle upload helpers
  var selectedSubLang by remember { mutableStateOf("ary") }
  // Audio add helpers
  var newAudioLang by remember { mutableStateOf("ary") }
  var newAudioLabel by remember { mutableStateOf("الدارجة المغربية (مدبلج)") }
  var newAudioCodec by remember { mutableStateOf("aac") }

  val seasonResolved = seasonText.toIntOrNull()?.coerceAtLeast(1) ?: 1
  val epNumberResolved = numberText.toIntOrNull()?.coerceAtLeast(1) ?: nextNum
  val storageEpisodeSlug = if (seasonResolved > 1) "s${seasonResolved}_ep_$epNumberResolved" else "ep_$epNumberResolved"
  val hasDuplicateEpisode = initial == null && activeDrama.episodes.any {
    it.seasonNumber == seasonResolved && it.number == epNumberResolved
  }

  val isUploading = uiState.uploadState is MediaUploadState.Uploading
  val hasValidStorage = storagePath.isNotBlank() && !storagePath.startsWith("gs://drama-maghreb-media/")
  val hasVideoSource = hasValidStorage || streamUrl.isNotBlank()
  val isVideoFailedOrCancelledBlocking = !hasVideoSource &&
    (uiState.uploadState is MediaUploadState.Failed || uiState.uploadState is MediaUploadState.Cancelled)

  val thumbPicker = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.PickVisualMedia(),
  ) { uri ->
    if (uri != null) {
      localValidationError = null
      viewModel.uploadAsset(
        storagePath = "thumbnails/${activeDrama.id}/${storageEpisodeSlug}_${System.currentTimeMillis()}.jpg",
        fileUri = uri,
        contentType = "image/jpeg",
        targetTag = "thumbnail",
        fileName = queryDisplayName(context, uri),
        onCompleted = { downloadUrl, _ -> thumbnailUrl = downloadUrl },
      )
    }
  }

  val videoGalleryPicker = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.PickVisualMedia(),
  ) { uri ->
    if (uri != null) {
      localValidationError = null
      val displayName = queryDisplayName(context, uri)
      val detectedMime = context.contentResolver.getType(uri)
      val fileSize = queryFileSize(context, uri)
      val validation = VideoUploadValidator.inspect(
        fileName = displayName,
        mimeType = detectedMime,
        fileSizeBytes = fileSize,
      )
      if (!validation.isValid) {
        val errMsg = if (validation.errorReason == "FILE_TOO_LARGE") {
          strings.admin.adminVideoTooLargeError
        } else {
          strings.admin.adminUnsupportedVideoFormatError
        }
        localValidationError = errMsg
        viewModel.reportUploadError(errMsg, targetTag = "video", fileName = validation.fileName)
        return@rememberLauncherForActivityResult
      }

      val dest = VideoUploadValidator.buildStoragePath(
        dramaId = activeDrama.id,
        seasonNumber = seasonResolved,
        episodeNumber = epNumberResolved,
        extension = validation.extension,
      )
      pickedVideoUri = uri
      selectedVideoFileName = validation.fileName
      selectedVideoMimeType = validation.mimeType
      videoStatus = VideoProcessingStatus.UPLOADING

      viewModel.uploadAsset(
        storagePath = dest,
        fileUri = uri,
        contentType = validation.mimeType,
        targetTag = "video",
        fileName = validation.fileName,
        formatLabel = validation.formatLabel,
        onCompleted = { downloadUrl, savedPath ->
          streamUrl = downloadUrl
          storagePath = savedPath
          selectedVideoMimeType = validation.mimeType
          videoStatus = VideoProcessingStatus.PENDING_VERIFICATION
        },
      )
    }
  }

  val subtitlePicker = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.OpenDocument(),
  ) { uri ->
    if (uri != null) {
      val fileName = queryDisplayName(context, uri)
      viewModel.inspectAndPreviewSubtitleUri(uri, fileName) { validation ->
        if (validation.isValid) {
          val ext = if (validation.format == "WEBVTT") "vtt" else "srt"
          val mime = if (ext == "vtt") "text/vtt" else "application/x-subrip"
          val label = when (selectedSubLang) {
            "ary" -> "الدارجة المغربية"
            "ar" -> "العربية"
            else -> "Français"
          }
          viewModel.uploadAsset(
            storagePath = "subtitles/${activeDrama.id}/${storageEpisodeSlug}_$selectedSubLang.$ext",
            fileUri = uri,
            contentType = mime,
            targetTag = "subtitle",
            fileName = fileName,
            onCompleted = { downloadUrl, _ ->
              val updated = subtitles.filterNot { it.languageCode == selectedSubLang } +
                SubtitleTrackSource(
                  languageCode = selectedSubLang,
                  label = label,
                  url = downloadUrl,
                  mimeType = mime,
                )
              subtitles = updated
            },
          )
        }
      }
    }
  }

  val audioPicker = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.OpenDocument(),
  ) { uri ->
    if (uri != null) {
      val trackId = "audio_${storageEpisodeSlug}_${newAudioLang}_${System.currentTimeMillis()}"
      val mime = context.contentResolver.getType(uri) ?: "audio/mp4"
      viewModel.uploadAsset(
        storagePath = "audio/${activeDrama.id}/${storageEpisodeSlug}_$trackId",
        fileUri = uri,
        contentType = mime,
        targetTag = "audio",
        fileName = queryDisplayName(context, uri),
        onCompleted = { downloadUrl, savedPath ->
          audioTracks = audioTracks + AudioTrackSource(
            id = trackId,
            languageCode = newAudioLang.trim().ifBlank { "ary" },
            label = newAudioLabel.trim().ifBlank { newAudioLang.uppercase(Locale.US) },
            codec = newAudioCodec.trim().ifBlank { "aac" },
            url = downloadUrl,
            storagePath = savedPath,
            isDefault = audioTracks.isEmpty(),
          )
        },
      )
    }
  }

  AlertDialog(
    onDismissRequest = {
      if (!isUploading && !uiState.isSaving) onDismiss()
    },
    containerColor = VelvetSurface,
    title = {
      Text(
        text = if (initial == null) strings.adminCreateEpisodeCta else strings.adminEditEpisodeTitle,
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
        // 1. Native Phone Gallery Video Upload Card
        Surface(
          shape = RoundedCornerShape(14.dp),
          color = VelvetSurfaceHigh,
          border = BorderStroke(1.dp, RoyalGold.copy(alpha = 0.65f)),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Button(
              onClick = {
                videoGalleryPicker.launch(
                  PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)
                )
              },
              enabled = !isUploading && !uiState.isSaving,
              colors = ButtonDefaults.buttonColors(
                containerColor = RoyalGold,
                contentColor = ObsidianBlack,
              ),
              modifier = Modifier
                .fillMaxWidth()
                .minimumInteractiveComponentSize()
                .testTag("admin_upload_episode_video_button"),
            ) {
              Icon(
                imageVector = Icons.Rounded.VideoLibrary,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
              )
              Spacer(modifier = Modifier.width(8.dp))
              Text(
                text = strings.admin.adminSelectVideoGalleryCta,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
            }

            Text(
              text = strings.admin.adminSupportedVideoFormatsHint,
              style = MaterialTheme.typography.labelSmall,
              color = WarmMutedText,
            )

            when (val uploadState = uiState.uploadState) {
              is MediaUploadState.Uploading -> {
                val pct = (uploadState.progressFraction * 100).toInt().coerceIn(0, 100)
                val sizeProgress = if (uploadState.totalBytes > 1L) {
                  "${VideoUploadValidator.formatFileSize(uploadState.bytesTransferred)} / ${VideoUploadValidator.formatFileSize(uploadState.totalBytes)}"
                } else {
                  ""
                }
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                  Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                  ) {
                    Text(
                      text = listOfNotNull(uploadState.fileName, uploadState.formatLabel)
                        .joinToString(" • ")
                        .ifBlank { strings.adminUploadingProgress(pct) },
                      style = MaterialTheme.typography.labelMedium,
                      color = IvoryText,
                      maxLines = 1,
                      overflow = TextOverflow.Ellipsis,
                      modifier = Modifier.weight(1f),
                    )
                    Text(
                      text = "$pct%",
                      style = MaterialTheme.typography.labelMedium,
                      color = ChampagneGold,
                      fontWeight = FontWeight.Bold,
                    )
                  }
                  if (sizeProgress.isNotBlank()) {
                    Text(
                      text = sizeProgress,
                      style = MaterialTheme.typography.labelSmall,
                      color = WarmMutedText,
                    )
                  }
                  LinearProgressIndicator(
                    progress = { uploadState.progressFraction },
                    color = RoyalGold,
                    trackColor = ObsidianBlack,
                    modifier = Modifier.fillMaxWidth(),
                  )
                  OutlinedButton(
                    onClick = viewModel::cancelUpload,
                    border = BorderStroke(1.dp, RoseError.copy(alpha = 0.85f)),
                    modifier = Modifier
                      .fillMaxWidth()
                      .minimumInteractiveComponentSize()
                      .testTag("admin_cancel_upload_button"),
                  ) {
                    Icon(
                      imageVector = Icons.Rounded.Close,
                      contentDescription = null,
                      tint = RoseError,
                      modifier = Modifier.size(16.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(strings.admin.adminCancelUploadCta, color = RoseError)
                  }
                }
              }

              is MediaUploadState.Completed -> {
                AdminStatusBadge(
                  text = "${strings.adminUploadCompleteLabel}: ${uploadState.fileName ?: uploadState.storagePath}",
                  isPositive = true,
                )
              }

              is MediaUploadState.Failed -> {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                  AdminStatusBadge(
                    text = "${strings.adminUploadFailedLabel}: ${uploadState.message}",
                    isError = true,
                  )
                  if (uploadState.canRetry) {
                    OutlinedButton(
                      onClick = viewModel::retryLastUpload,
                      border = BorderStroke(1.dp, RoyalGold),
                      modifier = Modifier
                        .fillMaxWidth()
                        .minimumInteractiveComponentSize()
                        .testTag("admin_retry_upload_button"),
                    ) {
                      Icon(
                        imageVector = Icons.Rounded.Refresh,
                        contentDescription = null,
                        tint = ChampagneGold,
                        modifier = Modifier.size(16.dp),
                      )
                      Spacer(modifier = Modifier.width(6.dp))
                      Text(strings.admin.adminRetryUploadCta, color = ChampagneGold)
                    }
                  }
                }
              }

              is MediaUploadState.Cancelled -> {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                  AdminStatusBadge(
                    text = strings.admin.adminUploadCancelledLabel +
                      (uploadState.fileName?.let { " • $it" } ?: ""),
                    isGold = true,
                  )
                  OutlinedButton(
                    onClick = viewModel::retryLastUpload,
                    border = BorderStroke(1.dp, RoyalGold),
                    modifier = Modifier
                      .fillMaxWidth()
                      .minimumInteractiveComponentSize()
                      .testTag("admin_retry_upload_button"),
                  ) {
                    Icon(
                      imageVector = Icons.Rounded.Refresh,
                      contentDescription = null,
                      tint = ChampagneGold,
                      modifier = Modifier.size(16.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(strings.admin.adminRetryUploadCta, color = ChampagneGold)
                  }
                }
              }

              MediaUploadState.Idle -> Unit
            }

            if (hasValidStorage) {
              Text(
                text = "${strings.admin.adminStoragePathSavedLabel}: $storagePath" +
                  (selectedVideoFileName?.let { " ($it)" } ?: ""),
                style = MaterialTheme.typography.labelSmall,
                color = EmeraldFree,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
              )
            }

            if (pickedVideoUri != null || hasVideoSource) {
              OutlinedButton(
                onClick = { showVideoPreviewDialog = true },
                enabled = !uiState.isSaving,
                border = BorderStroke(1.dp, RoyalGold.copy(alpha = 0.85f)),
                modifier = Modifier
                  .fillMaxWidth()
                  .minimumInteractiveComponentSize()
                  .testTag("admin_preview_episode_video_button"),
              ) {
                Icon(
                  imageVector = Icons.Rounded.PlayArrow,
                  contentDescription = null,
                  tint = ChampagneGold,
                  modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                  text = strings.adminPreviewVideoCta,
                  color = ChampagneGold,
                  fontWeight = FontWeight.SemiBold,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
              }
            }
          }
        }

        // Inline error notice (validation, upload failure, or Firestore error)
        val bannerError = localValidationError ?: uiState.errorMessage
        if (!bannerError.isNullOrBlank()) {
          Surface(
            shape = RoundedCornerShape(10.dp),
            color = RoseError.copy(alpha = 0.14f),
            border = BorderStroke(1.dp, RoseError.copy(alpha = 0.7f)),
            modifier = Modifier.fillMaxWidth(),
          ) {
            Text(
              text = bannerError,
              style = MaterialTheme.typography.bodySmall,
              color = RoseError,
              modifier = Modifier.padding(10.dp),
            )
          }
        }

        // 2. Target Drama Selector (allows picking/confirming target drama after upload too)
        if (uiState.dramas.isNotEmpty()) {
          Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
              text = strings.admin.adminTargetDramaLabel,
              style = MaterialTheme.typography.labelMedium,
              color = ChampagneGold,
              fontWeight = FontWeight.SemiBold,
            )
            Row(
              modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
              horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
              uiState.dramas.forEach { d ->
                val isSelected = activeDrama.id == d.id
                FilterChip(
                  selected = isSelected,
                  onClick = {
                    selectedDramaId = d.id
                    viewModel.selectDramaForEpisodes(d.id)
                  },
                  label = { Text(d.title.darija.ifBlank { d.title.french }, maxLines = 1) },
                  colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = BurgundyPrimary,
                    selectedLabelColor = ChampagneGold,
                    containerColor = VelvetSurfaceHigh,
                    labelColor = WarmMutedText,
                  ),
                )
              }
            }
          }
        }

        // 3. Season & Episode Number + Duplicate Warning
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          OutlinedTextField(
            value = seasonText,
            onValueChange = { seasonText = it },
            label = { Text(strings.adminFieldSeasonNumber) },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            singleLine = true,
            colors = adminFieldColors(),
            modifier = Modifier.weight(1f),
          )
          OutlinedTextField(
            value = numberText,
            onValueChange = { numberText = it },
            label = { Text(strings.adminFieldEpisodeNumber) },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            singleLine = true,
            colors = adminFieldColors(),
            modifier = Modifier.weight(1f),
          )
        }

        if (hasDuplicateEpisode) {
          AdminStatusBadge(
            text = strings.admin.adminDuplicateEpisodeWarning,
            isGold = true,
          )
        }

        // 4. Episode Metadata (Titles, Descriptions, Language, Duration, Price, Flags)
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
          value = descDarija,
          onValueChange = { descDarija = it },
          label = { Text(strings.adminFieldSynopsisDarija) },
          singleLine = true,
          colors = adminFieldColors(),
          modifier = Modifier.fillMaxWidth(),
        )
        OutlinedTextField(
          value = descArabic,
          onValueChange = { descArabic = it },
          label = { Text(strings.adminFieldSynopsisArabic) },
          singleLine = true,
          colors = adminFieldColors(),
          modifier = Modifier.fillMaxWidth(),
        )
        OutlinedTextField(
          value = descFrench,
          onValueChange = { descFrench = it },
          label = { Text(strings.adminFieldSynopsisFrench) },
          singleLine = true,
          colors = adminFieldColors(),
          modifier = Modifier.fillMaxWidth(),
        )

        // Primary Episode Audio Language Selector
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
          Text(
            text = strings.admin.adminEpisodeLanguageLabel,
            style = MaterialTheme.typography.labelMedium,
            color = ChampagneGold,
            fontWeight = FontWeight.SemiBold,
          )
          Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf("ary" to "الدارجة", "ar" to "العربية", "fr" to "Français").forEach { (code, label) ->
              FilterChip(
                selected = primaryLanguage == code,
                onClick = { primaryLanguage = code },
                label = { Text(label) },
                colors = FilterChipDefaults.filterChipColors(
                  selectedContainerColor = BurgundyPrimary,
                  selectedLabelColor = ChampagneGold,
                  containerColor = VelvetSurfaceHigh,
                  labelColor = WarmMutedText,
                ),
                modifier = Modifier.testTag("admin_episode_language_$code"),
              )
            }
          }
        }

        OutlinedTextField(
          value = durationLabel,
          onValueChange = { durationLabel = it },
          label = { Text(strings.adminFieldDuration) },
          singleLine = true,
          colors = adminFieldColors(),
          modifier = Modifier.fillMaxWidth(),
        )
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Text(strings.adminFieldIsPublishedToggle, color = IvoryText)
          Switch(
            checked = isPublished,
            onCheckedChange = { isPublished = it },
            colors = SwitchDefaults.colors(checkedThumbColor = ObsidianBlack, checkedTrackColor = RoyalGold),
          )
        }

        HorizontalDivider(color = SubtleOutlineVariant)

        // 5. Thumbnail Upload & Preview
        if (thumbnailUrl.isNotBlank()) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            DramaArtworkImage(
              imageUrl = thumbnailUrl,
              fallbackRes = activeDrama.posterRes,
              contentDescription = strings.adminUploadThumbnailCta,
              modifier = Modifier
                .size(width = 76.dp, height = 48.dp)
                .clip(RoundedCornerShape(8.dp)),
            )
            Text(
              text = thumbnailUrl,
              style = MaterialTheme.typography.labelSmall,
              color = WarmMutedText,
              maxLines = 2,
              overflow = TextOverflow.Ellipsis,
              modifier = Modifier.weight(1f),
            )
          }
        }

        OutlinedButton(
          onClick = {
            thumbPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
          },
          enabled = !isUploading && !uiState.isSaving,
          border = BorderStroke(1.dp, RoyalGold),
          modifier = Modifier
            .fillMaxWidth()
            .minimumInteractiveComponentSize()
            .testTag("admin_upload_episode_thumb_button"),
        ) {
          Icon(imageVector = Icons.Rounded.Image, contentDescription = null, tint = ChampagneGold, modifier = Modifier.size(16.dp))
          Spacer(modifier = Modifier.width(6.dp))
          Text(strings.adminUploadThumbnailCta, color = ChampagneGold, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }

        // Optional collapsed external stream URL (never required)
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Text(
            text = strings.admin.adminOptionalExternalUrlToggle,
            style = MaterialTheme.typography.labelSmall,
            color = WarmMutedText,
            modifier = Modifier.weight(1f),
          )
          Switch(
            checked = showAdvancedStreamUrl,
            onCheckedChange = { showAdvancedStreamUrl = it },
            colors = SwitchDefaults.colors(checkedThumbColor = ObsidianBlack, checkedTrackColor = RoyalGold),
          )
        }

        if (showAdvancedStreamUrl) {
          OutlinedTextField(
            value = streamUrl,
            onValueChange = {
              streamUrl = it
              videoStatus = if (it.isBlank() && !hasValidStorage) {
                VideoProcessingStatus.NONE
              } else {
                VideoProcessingStatus.PENDING_VERIFICATION
              }
            },
            label = { Text(strings.adminFieldStreamUrl) },
            singleLine = true,
            colors = adminFieldColors(),
            modifier = Modifier.fillMaxWidth(),
          )
        }

        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          AdminStatusBadge(
            text = "${strings.adminVideoStatusLabel}: ${strings.videoStatusLabel(videoStatus)}",
            isPositive = videoStatus == VideoProcessingStatus.VERIFIED_READY,
            isError = videoStatus == VideoProcessingStatus.VERIFICATION_FAILED,
            isGold = videoStatus == VideoProcessingStatus.PENDING_VERIFICATION,
          )
          if (initial != null && (streamUrl.isNotBlank() || hasValidStorage)) {
            OutlinedButton(
              onClick = {
                viewModel.verifyEpisodeVideo(
                  dramaId = activeDrama.id,
                  episodeNumber = epNumberResolved,
                  streamUrl = streamUrl.ifBlank { null },
                  storagePath = storagePath.ifBlank { null },
                )
              },
              border = BorderStroke(1.dp, EmeraldFree),
            ) {
              Text(strings.adminVerifyVideoCta, color = EmeraldFree)
            }
          }
        }

        HorizontalDivider(color = SubtleOutlineVariant)

        // 6. Subtitles Manager
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
          Icon(imageVector = Icons.Rounded.Subtitles, contentDescription = null, tint = ChampagneGold, modifier = Modifier.size(18.dp))
          Text(strings.adminSubtitlesManagerTitle, style = MaterialTheme.typography.titleSmall, color = ChampagneGold, fontWeight = FontWeight.Bold)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
          listOf("ary" to "Darija", "ar" to "العربية", "fr" to "Français").forEach { (code, label) ->
            FilterChip(
              selected = selectedSubLang == code,
              onClick = { selectedSubLang = code },
              label = { Text(label) },
              colors = FilterChipDefaults.filterChipColors(
                selectedContainerColor = BurgundyPrimary,
                selectedLabelColor = ChampagneGold,
                containerColor = VelvetSurfaceHigh,
                labelColor = WarmMutedText,
              ),
            )
          }
        }
        OutlinedButton(
          onClick = { subtitlePicker.launch(arrayOf("text/vtt", "application/x-subrip", "text/plain", "*/*")) },
          enabled = !isUploading && !uiState.isSaving,
          border = BorderStroke(1.dp, RoyalGold),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Text(strings.adminUploadSubtitleCta, color = ChampagneGold)
        }
        uiState.subtitleValidation?.let { valRes ->
          AdminStatusBadge(
            text = if (valRes.isValid) strings.adminSubtitleValidBadge(valRes.format, valRes.cueCount) else strings.adminSubtitleInvalidError,
            isPositive = valRes.isValid,
            isError = !valRes.isValid,
          )
        }
        subtitles.forEach { sub ->
          Surface(
            shape = RoundedCornerShape(10.dp),
            color = VelvetSurfaceHigh,
            modifier = Modifier.fillMaxWidth(),
          ) {
            Row(
              modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.SpaceBetween,
            ) {
              Column(modifier = Modifier.weight(1f)) {
                Text("${sub.label} (${sub.languageCode})", style = MaterialTheme.typography.bodySmall, color = IvoryText)
                Text(sub.mimeType, style = MaterialTheme.typography.labelSmall, color = WarmMutedText)
              }
              TextButton(onClick = { viewModel.previewRemoteSubtitle(sub.url) }) {
                Text(strings.adminPreviewSubtitleCta, color = ChampagneGold)
              }
              IconButton(
                onClick = { subtitles = subtitles.filterNot { it.languageCode == sub.languageCode } },
              ) {
                Icon(imageVector = Icons.Rounded.Delete, contentDescription = strings.adminDeleteTrackCta, tint = RoseError, modifier = Modifier.size(18.dp))
              }
            }
          }
        }

        HorizontalDivider(color = SubtleOutlineVariant)

        // 7. Audio & Dubbing Track Manager
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
          Icon(imageVector = Icons.Rounded.Audiotrack, contentDescription = null, tint = ChampagneGold, modifier = Modifier.size(18.dp))
          Text(strings.adminAudioManagerTitle, style = MaterialTheme.typography.titleSmall, color = ChampagneGold, fontWeight = FontWeight.Bold)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          OutlinedTextField(
            value = newAudioLang,
            onValueChange = { newAudioLang = it },
            label = { Text("Lang (ary/ar/fr)") },
            singleLine = true,
            colors = adminFieldColors(),
            modifier = Modifier.weight(0.8f),
          )
          OutlinedTextField(
            value = newAudioCodec,
            onValueChange = { newAudioCodec = it },
            label = { Text("Codec") },
            singleLine = true,
            colors = adminFieldColors(),
            modifier = Modifier.weight(0.7f),
          )
        }
        OutlinedTextField(
          value = newAudioLabel,
          onValueChange = { newAudioLabel = it },
          label = { Text("Track label") },
          singleLine = true,
          colors = adminFieldColors(),
          modifier = Modifier.fillMaxWidth(),
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          OutlinedButton(
            onClick = { audioPicker.launch(arrayOf("audio/*", "*/*")) },
            enabled = !isUploading && !uiState.isSaving,
            border = BorderStroke(1.dp, RoyalGold),
            modifier = Modifier.weight(1f),
          ) {
            Text(strings.adminAddAudioTrackCta, color = ChampagneGold, maxLines = 1, overflow = TextOverflow.Ellipsis)
          }
          OutlinedButton(
            onClick = {
              val trackId = "hls_${epNumberResolved}_${newAudioLang}_${audioTracks.size + 1}"
              audioTracks = audioTracks + AudioTrackSource(
                id = trackId,
                languageCode = newAudioLang.trim().ifBlank { "ary" },
                label = newAudioLabel.trim().ifBlank { newAudioLang.uppercase(Locale.US) },
                codec = newAudioCodec.trim().ifBlank { "aac" },
                url = null,
                storagePath = null,
                isDefault = audioTracks.isEmpty(),
              )
            },
            border = BorderStroke(1.dp, SubtleOutline),
            modifier = Modifier.weight(1f),
          ) {
            Text("+ HLS", color = IvoryText)
          }
        }
        audioTracks.forEach { track ->
          Surface(
            shape = RoundedCornerShape(10.dp),
            color = VelvetSurfaceHigh,
            modifier = Modifier.fillMaxWidth(),
          ) {
            Row(
              modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.SpaceBetween,
            ) {
              Column(modifier = Modifier.weight(1f)) {
                Text("${track.label} (${track.languageCode})", style = MaterialTheme.typography.bodySmall, color = IvoryText)
                Text(track.codec, style = MaterialTheme.typography.labelSmall, color = WarmMutedText)
              }
              IconButton(
                onClick = { audioTracks = audioTracks.filterNot { it.id == track.id } },
              ) {
                Icon(imageVector = Icons.Rounded.Delete, contentDescription = strings.adminDeleteTrackCta, tint = RoseError, modifier = Modifier.size(18.dp))
              }
            }
          }
        }
      }
    },
    confirmButton = {
      fun buildAndSaveEpisode(publishImmediately: Boolean) {
        if (publishImmediately && (isUploading || !hasVideoSource || isVideoFailedOrCancelledBlocking)) {
          localValidationError = strings.admin.adminVideoRequiredToPublishError
          return
        }
        localValidationError = null

        val resolvedMime = selectedVideoMimeType?.takeIf { it.isNotBlank() }
          ?: if (hasVideoSource) {
            FirebaseStorageMediaResolver.resolveMimeType(
              url = streamUrl,
              storagePath = storagePath,
              explicitMimeType = initial?.streamMimeType,
            )
          } else {
            initial?.streamMimeType
          }

        val resolvedDesc = if (descDarija.isNotBlank() || descArabic.isNotBlank() || descFrench.isNotBlank()) {
          val d = descDarija.trim().ifBlank { descArabic.trim().ifBlank { descFrench.trim() } }
          LocalizedText(
            d,
            descArabic.trim().ifBlank { d },
            descFrench.trim().ifBlank { d },
          )
        } else {
          null
        }
        val resolvedEpisodeId = if (initial != null && activeDrama.id == initial.dramaId) {
          initial.id
        } else if (seasonResolved > 1) {
          "${activeDrama.id}_s${seasonResolved}_ep_$epNumberResolved"
        } else {
          "${activeDrama.id}_ep_$epNumberResolved"
        }
        val resolvedTitleDarija = titleDarija.trim().ifBlank {
          titleArabic.trim().ifBlank { titleFrench.trim().ifBlank { "الحلقة $epNumberResolved" } }
        }
        val resolvedTitleArabic = titleArabic.trim().ifBlank {
          titleDarija.trim().ifBlank { titleFrench.trim().ifBlank { "الحلقة $epNumberResolved" } }
        }
        val resolvedTitleFrench = titleFrench.trim().ifBlank {
          titleDarija.trim().ifBlank { titleArabic.trim().ifBlank { "Épisode $epNumberResolved" } }
        }
        val resolvedThumbnailUrl = thumbnailUrl.trim().ifBlank {
          activeDrama.posterUrl?.takeIf { it.isNotBlank() } ?: activeDrama.bannerUrl?.takeIf { it.isNotBlank() } ?: ""
        }.ifBlank { null }

        val effectiveAudioTracks = if (audioTracks.isEmpty()) {
          val langLabel = when (primaryLanguage) {
            "ary" -> "الدارجة المغربية"
            "ar" -> "العربية"
            else -> "Français"
          }
          listOf(
            AudioTrackSource(
              id = "${resolvedEpisodeId}_primary_$primaryLanguage",
              languageCode = primaryLanguage,
              label = langLabel,
              codec = "aac",
              url = null,
              storagePath = storagePath.takeIf { it.isNotBlank() },
              isDefault = true,
            )
          )
        } else {
          audioTracks
        }

        val episode = Episode(
          id = resolvedEpisodeId,
          dramaId = activeDrama.id,
          number = epNumberResolved,
          title = LocalizedText(
            darija = resolvedTitleDarija,
            arabic = resolvedTitleArabic,
            french = resolvedTitleFrench,
          ),
          durationLabel = durationLabel.ifBlank { "2:10" },
          isFree = true,
          isNew = initial?.isNew ?: true,
          storagePathPlaceholder = storagePath,
          description = resolvedDesc,
          thumbnailUrl = resolvedThumbnailUrl,
          streamUrl = streamUrl.trim().ifBlank { null },
          streamMimeType = resolvedMime,
          subtitles = subtitles,
          unlockCostCoins = 0L,
          seasonNumber = seasonResolved,
          isPublished = publishImmediately,
          videoStatus = videoStatus,
          videoVerificationDetail = initial?.videoVerificationDetail,
          audioTracks = effectiveAudioTracks,
          isPremiumOnly = false,
        )
        viewModel.saveEpisode(
          dramaId = activeDrama.id,
          episode = episode,
          onSuccess = onSaved,
        )
      }

      Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedButton(
          onClick = { buildAndSaveEpisode(publishImmediately = false) },
          enabled = !uiState.isSaving && !isUploading,
          border = BorderStroke(1.dp, RoyalGold),
          modifier = Modifier
            .minimumInteractiveComponentSize()
            .testTag("admin_save_episode_draft_button"),
        ) {
          Text(strings.adminSaveAsDraftCta, color = ChampagneGold, maxLines = 1)
        }
        Button(
          onClick = { buildAndSaveEpisode(publishImmediately = isPublished) },
          enabled = !uiState.isSaving && !isUploading && (!isPublished || (hasVideoSource && !isVideoFailedOrCancelledBlocking)),
          colors = ButtonDefaults.buttonColors(containerColor = RoyalGold, contentColor = ObsidianBlack),
          modifier = Modifier
            .minimumInteractiveComponentSize()
            .testTag("admin_publish_episode_button"),
        ) {
          Text(
            text = if (isPublished) strings.adminPublishEpisodeCta else strings.adminSaveEpisodeCta,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
          )
        }
      }
    },
    dismissButton = {
      TextButton(
        onClick = {
          if (isUploading) viewModel.cancelUpload()
          onDismiss()
        },
        enabled = !uiState.isSaving,
        modifier = Modifier.testTag("admin_episode_cancel_button"),
      ) {
        Text(strings.closeLabel, color = ChampagneGold)
      }
    },
  )

  if (showVideoPreviewDialog) {
    EpisodeVideoPreviewDialog(
      localUri = pickedVideoUri,
      streamUrl = streamUrl.trim().ifBlank { null },
      storagePath = storagePath.trim().ifBlank { null },
      onDismiss = { showVideoPreviewDialog = false },
    )
  }
}

@androidx.annotation.OptIn(UnstableApi::class)
@Composable
private fun EpisodeVideoPreviewDialog(
  localUri: Uri?,
  streamUrl: String?,
  storagePath: String?,
  onDismiss: () -> Unit,
) {
  val strings = LocalAppStrings.current
  val context = LocalContext.current
  var isLoadingUrl by remember { mutableStateOf(true) }
  var isPlaying by remember { mutableStateOf(false) }
  var previewError by remember { mutableStateOf<String?>(null) }

  val previewPlayer = remember(context) {
    ExoPlayer.Builder(context).build()
  }

  DisposableEffect(previewPlayer) {
    val listener = object : Player.Listener {
      override fun onIsPlayingChanged(playing: Boolean) {
        isPlaying = playing
      }

      override fun onPlayerError(error: PlaybackException) {
        previewError = error.localizedMessage ?: strings.playerErrorGeneric
      }
    }
    previewPlayer.addListener(listener)
    onDispose {
      previewPlayer.removeListener(listener)
      previewPlayer.release()
    }
  }

  LaunchedEffect(localUri, streamUrl, storagePath) {
    isLoadingUrl = true
    previewError = null
    val resolvedPlayUrl: String? = when {
      localUri != null -> localUri.toString()
      !storagePath.isNullOrBlank() && (streamUrl.isNullOrBlank() || FirebaseStorageMediaResolver.isFirebaseStorageDownloadUrl(streamUrl)) -> {
        runCatching {
          val ref = if (storagePath.startsWith("gs://", ignoreCase = true)) {
            Firebase.storage.getReferenceFromUrl(storagePath)
          } else {
            Firebase.storage.reference.child(storagePath.trimStart('/'))
          }
          ref.downloadUrl.await().toString()
        }.getOrElse { streamUrl }
      }
      !streamUrl.isNullOrBlank() -> streamUrl
      !storagePath.isNullOrBlank() -> runCatching {
        val ref = if (storagePath.startsWith("gs://", ignoreCase = true)) {
          Firebase.storage.getReferenceFromUrl(storagePath)
        } else {
          Firebase.storage.reference.child(storagePath.trimStart('/'))
        }
        ref.downloadUrl.await().toString()
      }.getOrNull()
      else -> null
    }
    isLoadingUrl = false
    if (resolvedPlayUrl.isNullOrBlank()) {
      previewError = strings.playerErrorNoStreamConfigured
    } else {
      previewPlayer.setMediaItem(MediaItem.fromUri(resolvedPlayUrl))
      previewPlayer.prepare()
      previewPlayer.playWhenReady = true
    }
  }

  AlertDialog(
    onDismissRequest = onDismiss,
    containerColor = VelvetSurface,
    title = {
      Text(
        text = strings.adminVideoPreviewTitle,
        color = ChampagneGold,
        fontWeight = FontWeight.Bold,
      )
    },
    text = {
      Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        Box(
          modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(16f / 9f)
            .clip(RoundedCornerShape(12.dp))
            .background(ObsidianBlack),
          contentAlignment = Alignment.Center,
        ) {
          ContentFrame(
            player = previewPlayer,
            modifier = Modifier.fillMaxSize(),
            surfaceType = SURFACE_TYPE_TEXTURE_VIEW,
            contentScale = ContentScale.Fit,
            keepContentOnReset = false,
            shutter = {
              Box(modifier = Modifier.fillMaxSize().background(ObsidianBlack))
            },
          )
          if (isLoadingUrl) {
            CircularProgressIndicator(color = RoyalGold)
          }
          previewError?.let { err ->
            Surface(
              shape = RoundedCornerShape(8.dp),
              color = BurgundyDeep.copy(alpha = 0.9f),
              modifier = Modifier.padding(12.dp),
            ) {
              Text(
                text = err,
                style = MaterialTheme.typography.bodySmall,
                color = IvoryText,
                modifier = Modifier.padding(10.dp),
              )
            }
          }
        }
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          OutlinedButton(
            onClick = {
              if (previewPlayer.isPlaying) {
                previewPlayer.pause()
              } else {
                if (previewPlayer.playbackState == Player.STATE_ENDED) {
                  previewPlayer.seekTo(0L)
                }
                previewPlayer.play()
              }
            },
            enabled = previewError == null && !isLoadingUrl,
            border = BorderStroke(1.dp, RoyalGold),
            modifier = Modifier
              .weight(1f)
              .minimumInteractiveComponentSize()
              .testTag("admin_preview_video_play_pause_button"),
          ) {
            Icon(
              imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
              contentDescription = null,
              tint = ChampagneGold,
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
              text = if (isPlaying) "Pause" else "Play",
              color = ChampagneGold,
              fontWeight = FontWeight.SemiBold,
            )
          }
        }
      }
    },
    confirmButton = {
      Button(
        onClick = onDismiss,
        colors = ButtonDefaults.buttonColors(containerColor = RoyalGold, contentColor = ObsidianBlack),
        modifier = Modifier.testTag("admin_preview_video_close_button"),
      ) {
        Text(strings.closeLabel, fontWeight = FontWeight.Bold)
      }
    },
  )
}

private fun queryDisplayName(context: android.content.Context, uri: Uri): String? =
  runCatching {
    context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
      if (cursor.moveToFirst()) {
        val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
        if (idx >= 0) cursor.getString(idx) else null
      } else {
        null
      }
    }
  }.getOrNull() ?: uri.lastPathSegment

private fun queryFileSize(context: android.content.Context, uri: Uri): Long? =
  runCatching {
    context.contentResolver.query(uri, arrayOf(OpenableColumns.SIZE), null, null, null)?.use { cursor ->
      if (cursor.moveToFirst()) {
        val idx = cursor.getColumnIndex(OpenableColumns.SIZE)
        if (idx >= 0 && !cursor.isNull(idx)) cursor.getLong(idx) else null
      } else {
        null
      }
    }
  }.getOrNull() ?: runCatching {
    context.contentResolver.openAssetFileDescriptor(uri, "r")?.use { afd ->
      afd.length.takeIf { it > 0L }
    }
  }.getOrNull()
