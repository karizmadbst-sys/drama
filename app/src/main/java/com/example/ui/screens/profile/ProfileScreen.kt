package com.example.ui.screens.profile

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.CloudQueue
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.PersonOutline
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.designsystem.HonestNoticeCard
import com.example.core.i18n.AppLanguage
import com.example.core.i18n.LocalAppStrings
import com.example.domain.model.AuthState
import com.example.domain.model.BackendReadinessItem
import com.example.domain.model.IntegrationStage
import com.example.ui.screens.auth.onGoogleSignInClicked
import com.example.ui.screens.auth.signOut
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
fun ProfileScreen(
  viewModel: ProfileViewModel,
  onOpenAdminDashboard: () -> Unit = {},
  modifier: Modifier = Modifier,
) {
  val uiState by viewModel.uiState.collectAsStateWithLifecycle()
  val strings = LocalAppStrings.current
  val currentLanguage = uiState.preferences.language
  val context = LocalContext.current
  val scope = rememberCoroutineScope()
  val credentialManager = remember(context) { CredentialManager.create(context) }
  var isSigningOut by remember { mutableStateOf(false) }
  var isConnectingGoogle by remember { mutableStateOf(false) }
  var connectErrorMessage by remember { mutableStateOf<String?>(null) }

  LaunchedEffect(uiState.authState) {
    if (uiState.authState is AuthState.Authenticated) {
      isConnectingGoogle = false
      connectErrorMessage = null
    }
    viewModel.refreshAdminClaim()
  }

  LazyColumn(
    modifier = modifier
      .fillMaxSize()
      .background(ObsidianBlack)
      .windowInsetsPadding(WindowInsets.statusBars)
      .testTag("profile_screen"),
    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 28.dp),
    verticalArrangement = Arrangement.spacedBy(20.dp),
  ) {
    item {
      Text(
        text = strings.profileTitle,
        style = MaterialTheme.typography.headlineMedium,
        color = IvoryText,
      )
    }

    if (uiState.errorMessage != null) {
      item {
        HonestNoticeCard(
          title = strings.firestoreErrorTitle,
          body = uiState.errorMessage!!,
        )
      }
    }

    // Authenticated Firebase User / Guest Preview Card
    item {
      Surface(
        shape = RoundedCornerShape(20.dp),
        color = VelvetSurface,
        border = BorderStroke(1.dp, RoyalGold.copy(alpha = 0.45f)),
        modifier = Modifier.fillMaxWidth(),
      ) {
        Column(
          modifier = Modifier
            .background(
              Brush.verticalGradient(
                listOf(BurgundyDeep.copy(alpha = 0.5f), VelvetSurface)
              )
            )
            .padding(18.dp),
          verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          when (val auth = uiState.authState) {
            is AuthState.Authenticated -> {
              val profile = uiState.userProfile
              val displayName = profile?.displayName?.takeIf { it.isNotBlank() } ?: auth.displayName
              val email = profile?.email ?: auth.email
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp),
              ) {
                Surface(
                  shape = CircleShape,
                  color = GoldContainer,
                  border = BorderStroke(1.5.dp, ChampagneGold),
                  modifier = Modifier.size(56.dp),
                ) {
                  Icon(
                    imageVector = Icons.Rounded.PersonOutline,
                    contentDescription = null,
                    tint = ChampagneGold,
                    modifier = Modifier
                      .padding(12.dp)
                      .fillMaxSize(),
                  )
                }
                Column(
                  modifier = Modifier.weight(1f),
                  verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                  Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                  ) {
                    Surface(
                      shape = RoundedCornerShape(6.dp),
                      color = EmeraldContainer,
                      border = BorderStroke(0.8.dp, EmeraldFree.copy(alpha = 0.65f)),
                    ) {
                      Text(
                        text = strings.signedInBadge,
                        style = MaterialTheme.typography.labelSmall,
                        color = EmeraldFree,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                      )
                    }
                    Surface(
                      shape = RoundedCornerShape(6.dp),
                      color = GoldContainer,
                      border = BorderStroke(0.8.dp, RoyalGold.copy(alpha = 0.55f)),
                    ) {
                      Text(
                        text = strings.monetization.tierFreeLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = ChampagneGold,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                      )
                    }
                  }
                  Text(
                    text = displayName,
                    style = MaterialTheme.typography.titleLarge,
                    color = IvoryText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                  )
                  if (!email.isNullOrBlank()) {
                    Text(
                      text = email,
                      style = MaterialTheme.typography.bodySmall,
                      color = WarmMutedText,
                      maxLines = 1,
                      overflow = TextOverflow.Ellipsis,
                    )
                  }
                }
              }

              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
              ) {
                if (uiState.isLoading) {
                  CircularProgressIndicator(
                    color = RoyalGold,
                    strokeWidth = 2.dp,
                    modifier = Modifier.size(16.dp),
                  )
                } else {
                  Icon(
                    imageVector = Icons.Rounded.CloudDone,
                    contentDescription = null,
                    tint = EmeraldFree,
                    modifier = Modifier.size(18.dp),
                  )
                }
                Text(
                  text = if (uiState.isLoading) strings.firestoreLoadingLabel else strings.cloudSyncActiveLabel,
                  style = MaterialTheme.typography.bodySmall,
                  color = IvoryText.copy(alpha = 0.9f),
                )
              }

              if (uiState.mergeStatus != GuestMergeStatus.NONE) {
                val isSuccess = uiState.mergeStatus == GuestMergeStatus.MERGED
                Surface(
                  shape = RoundedCornerShape(12.dp),
                  color = if (isSuccess) EmeraldContainer else RoseError.copy(alpha = 0.14f),
                  border = BorderStroke(
                    1.dp,
                    if (isSuccess) EmeraldFree.copy(alpha = 0.65f) else RoseError.copy(alpha = 0.6f),
                  ),
                  modifier = Modifier
                    .fillMaxWidth()
                    .testTag(
                      if (isSuccess) "profile_merge_success_banner" else "profile_merge_error_banner"
                    ),
                ) {
                  Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                  ) {
                    Icon(
                      imageVector = if (isSuccess) Icons.Rounded.CheckCircle else Icons.Rounded.ErrorOutline,
                      contentDescription = null,
                      tint = if (isSuccess) EmeraldFree else RoseError,
                      modifier = Modifier.size(18.dp),
                    )
                    Text(
                      text = if (isSuccess) {
                        strings.guestAuth.guestMergeSuccessMessage
                      } else {
                        strings.guestAuth.guestMergeErrorMessage
                      },
                      style = MaterialTheme.typography.bodySmall,
                      color = IvoryText,
                      modifier = Modifier.weight(1f),
                    )
                    IconButton(
                      onClick = { viewModel.clearMergeStatus() },
                      modifier = Modifier.minimumInteractiveComponentSize(),
                    ) {
                      Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = strings.closeLabel,
                        tint = WarmMutedText,
                        modifier = Modifier.size(16.dp),
                      )
                    }
                  }
                }
              }

              OutlinedButton(
                onClick = {
                  isSigningOut = true
                  signOut(
                    credentialManager = credentialManager,
                    scope = scope,
                    onSignOutComplete = { isSigningOut = false },
                  )
                },
                enabled = !isSigningOut,
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, RoseError.copy(alpha = 0.65f)),
                colors = ButtonDefaults.outlinedButtonColors(
                  containerColor = VelvetSurfaceHigh,
                  contentColor = RoseError,
                ),
                modifier = Modifier
                  .fillMaxWidth()
                  .minimumInteractiveComponentSize()
                  .testTag("sign_out_button"),
              ) {
                Icon(
                  imageVector = Icons.AutoMirrored.Rounded.Logout,
                  contentDescription = null,
                  modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                  text = strings.guestAuth.disconnectAccountButton,
                  style = MaterialTheme.typography.labelLarge,
                  fontWeight = FontWeight.SemiBold,
                )
              }
            }

            AuthState.GuestPreview -> {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp),
              ) {
                Surface(
                  shape = CircleShape,
                  color = GoldContainer,
                  border = BorderStroke(1.5.dp, ChampagneGold),
                  modifier = Modifier.size(56.dp),
                ) {
                  Icon(
                    imageVector = Icons.Rounded.PersonOutline,
                    contentDescription = null,
                    tint = ChampagneGold,
                    modifier = Modifier
                      .padding(12.dp)
                      .fillMaxSize(),
                  )
                }
                Column(
                  modifier = Modifier.weight(1f),
                  verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                  Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = BurgundyPrimary,
                    border = BorderStroke(0.8.dp, RoyalGold.copy(alpha = 0.6f)),
                  ) {
                    Text(
                      text = strings.guestModeBadge,
                      style = MaterialTheme.typography.labelSmall,
                      color = ChampagneGold,
                      modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                    )
                  }
                  Text(
                    text = strings.guestProfileTitle,
                    style = MaterialTheme.typography.titleLarge,
                    color = IvoryText,
                  )
                }
              }
              Text(
                text = strings.guestProfileSubtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = IvoryText.copy(alpha = 0.9f),
              )
              Text(
                text = strings.authReadyHint,
                style = MaterialTheme.typography.bodySmall,
                color = WarmMutedText,
              )

              if (uiState.guestDataSummary.hasAnyData) {
                val historyCount = maxOf(
                  uiState.guestDataSummary.watchHistoryCount,
                  uiState.guestDataSummary.episodeProgressCount,
                )
                Surface(
                  shape = RoundedCornerShape(12.dp),
                  color = VelvetSurfaceHigh,
                  border = BorderStroke(1.dp, RoyalGold.copy(alpha = 0.45f)),
                  modifier = Modifier
                    .fillMaxWidth()
                    .testTag("profile_guest_local_summary"),
                ) {
                  Column(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                  ) {
                    Text(
                      text = strings.guestAuth.guestLocalSavedSummary(
                        uiState.guestDataSummary.favoriteCount,
                        historyCount,
                      ),
                      style = MaterialTheme.typography.labelLarge,
                      color = ChampagneGold,
                    )
                    Text(
                      text = strings.guestAuth.guestLocalSyncLabel,
                      style = MaterialTheme.typography.bodySmall,
                      color = WarmMutedText,
                    )
                  }
                }
              }

              if (connectErrorMessage != null) {
                Surface(
                  shape = RoundedCornerShape(12.dp),
                  color = RoseError.copy(alpha = 0.14f),
                  border = BorderStroke(1.dp, RoseError.copy(alpha = 0.6f)),
                  modifier = Modifier
                    .fillMaxWidth()
                    .testTag("profile_connect_google_error"),
                ) {
                  Row(
                    modifier = Modifier.padding(12.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                  ) {
                    Icon(
                      imageVector = Icons.Rounded.ErrorOutline,
                      contentDescription = null,
                      tint = RoseError,
                      modifier = Modifier.size(20.dp),
                    )
                    Text(
                      text = connectErrorMessage!!,
                      style = MaterialTheme.typography.bodySmall,
                      color = IvoryText,
                      modifier = Modifier.weight(1f),
                    )
                  }
                }
              }

              Button(
                onClick = {
                  connectErrorMessage = null
                  isConnectingGoogle = true
                  onGoogleSignInClicked(
                    context = context,
                    credentialManager = credentialManager,
                    strings = strings,
                    onAuthSuccess = {
                      isConnectingGoogle = false
                      viewModel.refreshAdminClaim()
                    },
                    onAuthError = { msg ->
                      isConnectingGoogle = false
                      connectErrorMessage = msg
                    },
                    scope = scope,
                    onAuthCancelled = {
                      isConnectingGoogle = false
                      connectErrorMessage = strings.authErrorCancelled
                    },
                  )
                },
                enabled = !isConnectingGoogle,
                colors = ButtonDefaults.buttonColors(
                  containerColor = RoyalGold,
                  contentColor = ObsidianBlack,
                ),
                shape = RoundedCornerShape(14.dp),
                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 14.dp),
                modifier = Modifier
                  .fillMaxWidth()
                  .minimumInteractiveComponentSize()
                  .testTag("profile_connect_google_button"),
              ) {
                if (isConnectingGoogle) {
                  CircularProgressIndicator(
                    modifier = Modifier.size(20.dp),
                    color = ObsidianBlack,
                    strokeWidth = 2.dp,
                  )
                  Spacer(modifier = Modifier.width(10.dp))
                  Text(
                    text = strings.signingInProgress,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                  )
                } else {
                  Icon(
                    imageVector = Icons.Rounded.AccountCircle,
                    contentDescription = null,
                    modifier = Modifier.size(22.dp),
                  )
                  Spacer(modifier = Modifier.width(8.dp))
                  Text(
                    text = strings.guestAuth.connectGoogleAccountCta,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                  )
                }
              }

              Text(
                text = strings.guestAuth.guestContinueWithoutAccountHint,
                style = MaterialTheme.typography.bodySmall,
                color = WarmMutedText,
              )
            }
          }
        }
      }
    }

    // Developer Admin Dashboard (exclusively shown when Firebase ID token carries admin=true custom claim)
    if (uiState.isAdmin) {
      item {
        Surface(
          shape = RoundedCornerShape(18.dp),
          color = VelvetSurface,
          border = BorderStroke(1.2.dp, RoyalGold.copy(alpha = 0.75f)),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Column(
            modifier = Modifier
              .background(
                Brush.horizontalGradient(
                  listOf(BurgundyDeep.copy(alpha = 0.55f), VelvetSurface)
                )
              )
              .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
              Icon(
                imageVector = Icons.Rounded.AdminPanelSettings,
                contentDescription = null,
                tint = RoyalGold,
                modifier = Modifier.size(26.dp),
              )
              Column(modifier = Modifier.weight(1f)) {
                Text(
                  text = strings.adminEntryTitle,
                  style = MaterialTheme.typography.titleMedium,
                  color = ChampagneGold,
                  fontWeight = FontWeight.Bold,
                )
                Text(
                  text = strings.adminEntrySubtitle,
                  style = MaterialTheme.typography.bodySmall,
                  color = WarmMutedText,
                )
              }
            }
            Button(
              onClick = onOpenAdminDashboard,
              colors = ButtonDefaults.buttonColors(
                containerColor = RoyalGold,
                contentColor = ObsidianBlack,
              ),
              shape = RoundedCornerShape(12.dp),
              modifier = Modifier
                .fillMaxWidth()
                .minimumInteractiveComponentSize()
                .testTag("open_admin_dashboard_button"),
            ) {
              Text(
                text = strings.adminOpenDashboardCta,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
              )
            }
          }
        }
      }
    }

    // Language Selector (Moroccan Darija, Standard Arabic, French)
    item {
      Surface(
        shape = RoundedCornerShape(18.dp),
        color = VelvetSurface,
        border = BorderStroke(1.dp, SubtleOutline),
        modifier = Modifier.fillMaxWidth(),
      ) {
        Column(
          modifier = Modifier.padding(16.dp),
          verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            Icon(
              imageVector = Icons.Rounded.Language,
              contentDescription = null,
              tint = ChampagneGold,
            )
            Column {
              Text(
                text = strings.languageSettingTitle,
                style = MaterialTheme.typography.titleMedium,
                color = IvoryText,
              )
              Text(
                text = strings.languageSettingSubtitle,
                style = MaterialTheme.typography.bodySmall,
                color = WarmMutedText,
              )
            }
          }

          Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            AppLanguage.entries.forEach { lang ->
              val selected = lang == currentLanguage
              LanguageOptionCard(
                language = lang,
                selected = selected,
                onClick = { viewModel.setLanguage(lang) },
              )
            }
          }
        }
      }
    }

    // Playback Settings
    item {
      Surface(
        shape = RoundedCornerShape(18.dp),
        color = VelvetSurface,
        border = BorderStroke(1.dp, SubtleOutline),
        modifier = Modifier.fillMaxWidth(),
      ) {
        Column(modifier = Modifier.padding(16.dp)) {
          Text(
            text = strings.settingsSectionTitle,
            style = MaterialTheme.typography.titleMedium,
            color = ChampagneGold,
          )
          Spacer(modifier = Modifier.height(12.dp))

          SettingsToggleRow(
            title = strings.autoPlaySettingTitle,
            subtitle = strings.autoPlaySettingSubtitle,
            checked = uiState.preferences.autoPlayNext,
            onCheckedChange = viewModel::setAutoPlayNext,
            testTag = "setting_autoplay_switch",
          )

          HorizontalDivider(
            color = SubtleOutlineVariant,
            modifier = Modifier.padding(vertical = 10.dp),
          )

          SettingsToggleRow(
            title = strings.subtitlesSettingTitle,
            subtitle = strings.subtitlesSettingSubtitle,
            checked = uiState.preferences.defaultDarijaSubtitles,
            onCheckedChange = viewModel::setDefaultDarijaSubtitles,
            testTag = "setting_subtitles_switch",
          )
        }
      }
    }

    // Firebase / Cloud Integration Status
    item {
      Surface(
        shape = RoundedCornerShape(18.dp),
        color = VelvetSurface,
        border = BorderStroke(1.dp, SubtleOutline),
        modifier = Modifier.fillMaxWidth(),
      ) {
        Column(
          modifier = Modifier.padding(16.dp),
          verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Icon(
              imageVector = Icons.Rounded.CloudQueue,
              contentDescription = null,
              tint = ChampagneGold,
            )
            Text(
              text = strings.integrationSectionTitle,
              style = MaterialTheme.typography.titleMedium,
              color = IvoryText,
            )
          }

          uiState.backendReadiness.forEach { item ->
            BackendServiceRow(
              item = item,
              label = when (item.serviceKey) {
                "firebase_auth" -> strings.serviceFirebaseAuth
                "firestore" -> strings.serviceFirestore
                else -> strings.serviceVideoStorage
              },
              statusText = when (item.stage) {
                IntegrationStage.CONNECTED -> strings.serviceConnectedLabel
                IntegrationStage.PENDING_CONSOLE_SETUP -> strings.servicePendingSetupLabel
                else -> strings.statusIntegrationReady
              },
            )
          }

          HorizontalDivider(color = SubtleOutlineVariant)

          Text(
            text = if (uiState.isRemoteCatalogActive) {
              strings.catalogRemoteLabel
            } else {
              strings.catalogFallbackLabel
            },
            style = MaterialTheme.typography.bodySmall,
            color = WarmMutedText,
          )
        }
      }
    }

    item {
      HonestNoticeCard(
        title = strings.brandName,
        body = strings.demoDataDisclaimer,
      )
    }
  }

  if (uiState.authState is AuthState.Authenticated && uiState.shouldOfferMerge) {
    AlertDialog(
      onDismissRequest = {
        if (!uiState.isMergingGuestData) {
          viewModel.skipMergeGuestData()
        }
      },
      containerColor = VelvetSurface,
      titleContentColor = ChampagneGold,
      textContentColor = IvoryText,
      modifier = Modifier.testTag("profile_merge_guest_data_dialog"),
      icon = {
        Icon(
          imageVector = Icons.Rounded.Sync,
          contentDescription = null,
          tint = RoyalGold,
        )
      },
      title = {
        Text(
          text = strings.guestAuth.guestMergeDialogTitle,
          style = MaterialTheme.typography.titleLarge,
        )
      },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          Text(
            text = strings.guestAuth.guestMergeDialogBody(
              uiState.guestDataSummary.favoriteCount,
              maxOf(
                uiState.guestDataSummary.watchHistoryCount,
                uiState.guestDataSummary.episodeProgressCount,
              ),
            ),
            style = MaterialTheme.typography.bodyMedium,
            color = IvoryText.copy(alpha = 0.92f),
          )
          if (uiState.isMergingGuestData) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              CircularProgressIndicator(
                modifier = Modifier.size(16.dp),
                color = RoyalGold,
                strokeWidth = 2.dp,
              )
              Text(
                text = strings.guestAuth.guestMergeInProgress,
                style = MaterialTheme.typography.bodySmall,
                color = ChampagneGold,
              )
            }
          }
        }
      },
      confirmButton = {
        Button(
          onClick = { viewModel.confirmMergeGuestData() },
          enabled = !uiState.isMergingGuestData,
          colors = ButtonDefaults.buttonColors(
            containerColor = RoyalGold,
            contentColor = ObsidianBlack,
          ),
          modifier = Modifier
            .minimumInteractiveComponentSize()
            .testTag("profile_confirm_merge_button"),
        ) {
          Text(
            text = strings.guestAuth.guestMergeConfirmCta,
            fontWeight = FontWeight.Bold,
          )
        }
      },
      dismissButton = {
        TextButton(
          onClick = { viewModel.skipMergeGuestData() },
          enabled = !uiState.isMergingGuestData,
          modifier = Modifier
            .minimumInteractiveComponentSize()
            .testTag("profile_skip_merge_button"),
        ) {
          Text(
            text = strings.guestAuth.guestMergeSkipCta,
            color = WarmMutedText,
          )
        }
      },
    )
  }
}

@Composable
private fun LanguageOptionCard(
  language: AppLanguage,
  selected: Boolean,
  onClick: () -> Unit,
) {
  Surface(
    shape = RoundedCornerShape(14.dp),
    color = if (selected) BurgundyPrimary.copy(alpha = 0.45f) else VelvetSurfaceHigh,
    border = BorderStroke(
      width = if (selected) 1.5.dp else 1.dp,
      color = if (selected) RoyalGold else SubtleOutline,
    ),
    modifier = Modifier
      .fillMaxWidth()
      .minimumInteractiveComponentSize()
      .clip(RoundedCornerShape(14.dp))
      .clickable(onClick = onClick)
      .testTag("language_option_${language.code}"),
  ) {
    Row(
      modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.SpaceBetween,
    ) {
      Column(modifier = Modifier.weight(1f)) {
        Text(
          text = language.nativeLabel,
          style = MaterialTheme.typography.titleSmall,
          fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
          color = if (selected) ChampagneGold else IvoryText,
        )
        Text(
          text = "${language.secondaryLabel} • ${if (language.isRtl) "RTL" else "LTR"}",
          style = MaterialTheme.typography.bodySmall,
          color = WarmMutedText,
        )
      }
      Icon(
        imageVector = if (selected) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
        contentDescription = null,
        tint = if (selected) ChampagneGold else WarmMutedText,
      )
    }
  }
}

@Composable
private fun SettingsToggleRow(
  title: String,
  subtitle: String,
  checked: Boolean,
  onCheckedChange: (Boolean) -> Unit,
  testTag: String,
) {
  Row(
    modifier = Modifier.fillMaxWidth(),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    Column(modifier = Modifier.weight(1f)) {
      Text(
        text = title,
        style = MaterialTheme.typography.titleSmall,
        color = IvoryText,
      )
      Text(
        text = subtitle,
        style = MaterialTheme.typography.bodySmall,
        color = WarmMutedText,
      )
    }
    Switch(
      checked = checked,
      onCheckedChange = onCheckedChange,
      colors = SwitchDefaults.colors(
        checkedThumbColor = ObsidianBlack,
        checkedTrackColor = RoyalGold,
        uncheckedThumbColor = WarmMutedText,
        uncheckedTrackColor = VelvetSurfaceHigh,
        uncheckedBorderColor = SubtleOutline,
      ),
      modifier = Modifier.testTag(testTag),
    )
  }
}

@Composable
private fun BackendServiceRow(
  item: BackendReadinessItem,
  label: String,
  statusText: String,
) {
  val isConnected = item.stage == IntegrationStage.CONNECTED
  val isPending = item.stage == IntegrationStage.PENDING_CONSOLE_SETUP
  Surface(
    color = VelvetSurface,
    modifier = Modifier.fillMaxWidth(),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.SpaceBetween,
    ) {
      Text(
        text = label,
        style = MaterialTheme.typography.bodyMedium,
        color = IvoryText,
        modifier = Modifier.weight(1f),
      )
      Surface(
        shape = RoundedCornerShape(8.dp),
        color = when {
          isConnected -> EmeraldContainer
          isPending -> VelvetSurfaceHigh
          else -> GoldContainer
        },
        border = BorderStroke(
          width = 0.8.dp,
          color = when {
            isConnected -> EmeraldFree.copy(alpha = 0.65f)
            isPending -> SubtleOutline
            else -> RoyalGold.copy(alpha = 0.5f)
          },
        ),
      ) {
        Text(
          text = statusText,
          style = MaterialTheme.typography.labelSmall,
          color = when {
            isConnected -> EmeraldFree
            isPending -> WarmMutedText
            else -> ChampagneGold
          },
          modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
        )
      }
    }
  }
}
