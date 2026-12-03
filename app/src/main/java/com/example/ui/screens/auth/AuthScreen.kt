package com.example.ui.screens.auth

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.R
import com.example.core.designsystem.DramaMaghrebLogo
import com.example.core.i18n.AppLanguage
import com.example.core.i18n.LocalAppStrings
import com.example.ui.theme.BurgundyDeep
import com.example.ui.theme.BurgundyPrimary
import com.example.ui.theme.ChampagneGold
import com.example.ui.theme.IvoryText
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.RoseError
import com.example.ui.theme.RoyalGold
import com.example.ui.theme.SubtleOutline
import com.example.ui.theme.VelvetSurface
import com.example.ui.theme.VelvetSurfaceHigh
import com.example.ui.theme.WarmMutedText

@Composable
fun AuthScreen(
  currentLanguage: AppLanguage,
  onLanguageSelected: (AppLanguage) -> Unit,
  onAuthSuccess: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val context = LocalContext.current
  val scope = rememberCoroutineScope()
  val strings = LocalAppStrings.current
  val credentialManager = remember(context) { CredentialManager.create(context) }

  var isLoading by remember { mutableStateOf(false) }
  var errorMessage by remember { mutableStateOf<String?>(null) }

  LaunchedEffect(Unit) {
    attemptAutoSignIn(
      context = context,
      credentialManager = credentialManager,
      onAuthSuccess = onAuthSuccess,
      onUnauthenticated = {},
      scope = scope,
    )
  }

  Box(
    modifier = modifier
      .fillMaxSize()
      .background(ObsidianBlack)
      .testTag("auth_screen"),
  ) {
    val heroRequest = remember(context) {
      ImageRequest.Builder(context)
        .data(R.drawable.img_hero_casablanca_nights)
        .crossfade(true)
        .build()
    }
    AsyncImage(
      model = heroRequest,
      contentDescription = null,
      contentScale = ContentScale.Crop,
      modifier = Modifier
        .fillMaxWidth()
        .height(380.dp)
        .background(VelvetSurfaceHigh),
    )
    Box(
      modifier = Modifier
        .fillMaxSize()
        .background(
          Brush.verticalGradient(
            colorStops = arrayOf(
              0.0f to ObsidianBlack.copy(alpha = 0.55f),
              0.30f to BurgundyDeep.copy(alpha = 0.45f),
              0.52f to ObsidianBlack,
              1.0f to ObsidianBlack,
            )
          )
        ),
    )

    Column(
      modifier = Modifier
        .fillMaxSize()
        .windowInsetsPadding(WindowInsets.statusBars)
        .windowInsetsPadding(WindowInsets.navigationBars)
        .verticalScroll(rememberScrollState())
        .padding(horizontal = 20.dp, vertical = 16.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.SpaceBetween,
    ) {
      // Language selector bar at top
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        AppLanguage.entries.forEach { lang ->
          val selected = lang == currentLanguage
          Surface(
            shape = RoundedCornerShape(20.dp),
            color = if (selected) BurgundyPrimary else ObsidianBlack.copy(alpha = 0.72f),
            border = BorderStroke(
              width = 1.dp,
              color = if (selected) RoyalGold else SubtleOutline,
            ),
            modifier = Modifier
              .padding(horizontal = 4.dp)
              .minimumInteractiveComponentSize()
              .clip(RoundedCornerShape(20.dp))
              .clickable { onLanguageSelected(lang) }
              .testTag("auth_language_${lang.code}"),
          ) {
            Text(
              text = lang.nativeLabel,
              style = MaterialTheme.typography.labelMedium,
              color = if (selected) ChampagneGold else IvoryText,
              modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            )
          }
        }
      }

      Spacer(modifier = Modifier.height(140.dp))

      // Center Luxury Auth Card
      Column(
        modifier = Modifier.widthIn(max = 480.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(18.dp),
      ) {
        DramaMaghrebLogo(
          emblemSize = 42.dp,
          showTagline = true,
          tagline = strings.brandTagline,
        )

        Surface(
          shape = RoundedCornerShape(22.dp),
          color = VelvetSurface.copy(alpha = 0.96f),
          border = BorderStroke(1.dp, RoyalGold.copy(alpha = 0.45f)),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Column(
            modifier = Modifier.padding(22.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp),
          ) {
            Text(
              text = strings.authGateTitle,
              style = MaterialTheme.typography.headlineSmall,
              color = ChampagneGold,
              textAlign = TextAlign.Center,
            )

            Text(
              text = strings.authGateSubtitle,
              style = MaterialTheme.typography.bodyMedium,
              color = IvoryText.copy(alpha = 0.9f),
              textAlign = TextAlign.Center,
            )

            if (errorMessage != null) {
              Surface(
                shape = RoundedCornerShape(12.dp),
                color = RoseError.copy(alpha = 0.14f),
                border = BorderStroke(1.dp, RoseError.copy(alpha = 0.6f)),
                modifier = Modifier.fillMaxWidth(),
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
                    text = errorMessage!!,
                    style = MaterialTheme.typography.bodySmall,
                    color = IvoryText,
                    modifier = Modifier.weight(1f),
                  )
                }
              }
            }

            Button(
              onClick = {
                errorMessage = null
                isLoading = true
                onGoogleSignInClicked(
                  context = context,
                  credentialManager = credentialManager,
                  strings = strings,
                  onAuthSuccess = {
                    isLoading = false
                    onAuthSuccess()
                  },
                  onAuthError = { msg ->
                    isLoading = false
                    errorMessage = msg
                  },
                  scope = scope,
                  onAuthCancelled = {
                    isLoading = false
                    errorMessage = strings.authErrorCancelled
                  },
                )
              },
              enabled = !isLoading,
              colors = ButtonDefaults.buttonColors(
                containerColor = RoyalGold,
                contentColor = ObsidianBlack,
              ),
              shape = RoundedCornerShape(14.dp),
              contentPadding = PaddingValues(horizontal = 20.dp, vertical = 14.dp),
              modifier = Modifier
                .fillMaxWidth()
                .minimumInteractiveComponentSize()
                .testTag("google_sign_in_button"),
            ) {
              if (isLoading) {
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
                  text = strings.signInWithGoogle,
                  style = MaterialTheme.typography.labelLarge,
                  fontWeight = FontWeight.Bold,
                )
              }
            }

            // Honest disclosure for Email/Password provider configuration
            Surface(
              shape = RoundedCornerShape(12.dp),
              color = VelvetSurfaceHigh,
              border = BorderStroke(1.dp, SubtleOutline),
              modifier = Modifier.fillMaxWidth(),
            ) {
              Row(
                modifier = Modifier.padding(12.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.Top,
              ) {
                Icon(
                  imageVector = Icons.Rounded.Info,
                  contentDescription = null,
                  tint = RoyalGold,
                  modifier = Modifier
                    .padding(top = 2.dp)
                    .size(18.dp),
                )
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                  Text(
                    text = strings.emailAuthConsoleNoticeTitle,
                    style = MaterialTheme.typography.labelMedium,
                    color = ChampagneGold,
                  )
                  Text(
                    text = strings.emailAuthConsoleNoticeBody,
                    style = MaterialTheme.typography.bodySmall,
                    color = WarmMutedText,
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
