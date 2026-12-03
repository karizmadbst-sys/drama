package com.example.ui.screens.admin

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.core.i18n.AppLanguage
import com.example.core.i18n.LocalAppStrings
import com.example.ui.theme.ChampagneGold
import com.example.ui.theme.EmeraldContainer
import com.example.ui.theme.EmeraldFree
import com.example.ui.theme.IvoryText
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.RoyalGold
import com.example.ui.theme.SubtleOutline
import com.example.ui.theme.VelvetSurface
import com.example.ui.theme.WarmMutedText

private const val DEFAULT_ADMOB_INTERSTITIAL_TEST_ID = "ca-app-pub-3940256099942544/1033173712"

@Composable
internal fun AdminMonetizationTab(
  uiState: AdminDashboardUiState,
  language: AppLanguage,
  isWide: Boolean,
  viewModel: AdminDashboardViewModel,
  modifier: Modifier = Modifier,
) {
  val strings = LocalAppStrings.current
  val mStrings = strings.monetization
  val config = uiState.monetizationOverview.config

  var adsEnabled by remember(config.ads.adsEnabled) { mutableStateOf(config.ads.adsEnabled) }
  var preRollEnabled by remember(config.ads.preRollEnabled) { mutableStateOf(config.ads.preRollEnabled) }
  var preRollFreqText by remember(config.ads.preRollFrequency) {
    mutableStateOf(config.ads.preRollFrequency.coerceAtLeast(1).toString())
  }
  var interstitialUnitId by remember(config.ads.adMobInterstitialUnitId) {
    mutableStateOf(config.ads.adMobInterstitialUnitId.ifBlank { DEFAULT_ADMOB_INTERSTITIAL_TEST_ID })
  }

  LazyColumn(
    modifier = modifier
      .fillMaxSize()
      .testTag("admin_monetization_tab"),
    contentPadding = PaddingValues(16.dp),
    verticalArrangement = Arrangement.spacedBy(16.dp),
  ) {
    // 100% Free Ad-Supported Notice Card
    item {
      Surface(
        shape = RoundedCornerShape(16.dp),
        color = EmeraldContainer,
        border = BorderStroke(1.dp, EmeraldFree.copy(alpha = 0.65f)),
        modifier = Modifier.fillMaxWidth(),
      ) {
        Column(
          modifier = Modifier.padding(14.dp),
          verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          Text(
            text = strings.freeAccessSupportedByAdsBadge,
            style = MaterialTheme.typography.titleSmall,
            color = EmeraldFree,
            fontWeight = FontWeight.Bold,
          )
          Text(
            text = strings.demoDataDisclaimer,
            style = MaterialTheme.typography.bodySmall,
            color = IvoryText.copy(alpha = 0.9f),
          )
        }
      }
    }

    // AdMob Interstitial Configuration
    item {
      Surface(
        shape = RoundedCornerShape(16.dp),
        color = VelvetSurface,
        border = BorderStroke(1.dp, RoyalGold.copy(alpha = 0.55f)),
        modifier = Modifier.fillMaxWidth(),
      ) {
        Column(
          modifier = Modifier.padding(14.dp),
          verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          Text(
            text = mStrings.adminAdsConfigTitle,
            style = MaterialTheme.typography.titleMedium,
            color = ChampagneGold,
            fontWeight = FontWeight.Bold,
          )

          AdminSwitchRow(
            label = mStrings.adminAdsEnabledToggle,
            checked = adsEnabled,
            onCheckedChange = { adsEnabled = it },
          )

          AdminSwitchRow(
            label = mStrings.adminPreRollToggle,
            checked = preRollEnabled,
            onCheckedChange = { preRollEnabled = it },
          )

          OutlinedTextField(
            value = preRollFreqText,
            onValueChange = { preRollFreqText = it },
            label = { Text(mStrings.adminPreRollFreqLabel) },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            singleLine = true,
            colors = adminFieldColors(),
            modifier = Modifier
              .fillMaxWidth()
              .testTag("admin_preroll_frequency_input"),
          )

          OutlinedTextField(
            value = interstitialUnitId,
            onValueChange = { interstitialUnitId = it },
            label = { Text(mStrings.adminInterstitialUnitIdLabel) },
            placeholder = { Text(DEFAULT_ADMOB_INTERSTITIAL_TEST_ID, color = WarmMutedText) },
            singleLine = true,
            colors = adminFieldColors(),
            modifier = Modifier
              .fillMaxWidth()
              .testTag("admin_interstitial_unit_id_input"),
          )

          Button(
            onClick = {
              val resolvedFreq = preRollFreqText.toIntOrNull()?.coerceAtLeast(1) ?: 1
              val resolvedUnitId = interstitialUnitId.trim().ifBlank { DEFAULT_ADMOB_INTERSTITIAL_TEST_ID }
              viewModel.saveAdsConfig(
                config.ads.copy(
                  adsEnabled = adsEnabled,
                  preRollEnabled = preRollEnabled,
                  interstitialEnabled = preRollEnabled,
                  rewardedEnabled = false,
                  preRollFrequency = resolvedFreq,
                  interstitialFrequency = resolvedFreq,
                  adMobInterstitialUnitId = resolvedUnitId,
                )
              )
            },
            enabled = !uiState.isSaving,
            colors = ButtonDefaults.buttonColors(containerColor = RoyalGold, contentColor = ObsidianBlack),
            modifier = Modifier
              .fillMaxWidth()
              .minimumInteractiveComponentSize()
              .testTag("admin_save_ads_button"),
          ) {
            Text(mStrings.adminSaveAdsCta, fontWeight = FontWeight.Bold)
          }
        }
      }
    }
  }
}

@Composable
private fun AdminSwitchRow(
  label: String,
  checked: Boolean,
  onCheckedChange: (Boolean) -> Unit,
) {
  Row(
    modifier = Modifier.fillMaxWidth(),
    horizontalArrangement = Arrangement.SpaceBetween,
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Text(text = label, color = IvoryText, modifier = Modifier.weight(1f))
    Switch(
      checked = checked,
      onCheckedChange = onCheckedChange,
      colors = SwitchDefaults.colors(checkedThumbColor = ObsidianBlack, checkedTrackColor = RoyalGold),
    )
  }
}
