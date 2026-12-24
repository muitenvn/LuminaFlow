package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccessTime
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.PhonelinkSetup
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material.icons.rounded.Wallpaper
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.ui.AppStrings
import com.example.ui.MainUiState
import com.example.ui.UpdateUiStatus
import kotlin.math.roundToInt

@Composable
fun SetupSettingsScreen(
  uiState: MainUiState,
  strings: AppStrings,
  onApplyLiveWallpaper: () -> Unit,
  onOpenScreensaverSettings: () -> Unit,
  onTestScreensaverClock: () -> Unit,
  onDensityChange: (Float) -> Unit,
  onSpeedChange: (Float) -> Unit,
  onToggleScreensaverClock: (Boolean) -> Unit,
  onSelectLanguage: (String) -> Unit,
  onCheckForUpdates: () -> Unit,
  onOpenUpdateDownload: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val config = uiState.config

  LazyColumn(
    modifier = modifier.fillMaxSize(),
    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 16.dp),
    horizontalAlignment = Alignment.CenterHorizontally,
    verticalArrangement = Arrangement.spacedBy(14.dp),
  ) {
    item {
      Column(
        modifier = Modifier.fillMaxWidth().widthIn(max = 680.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
      ) {
        Text(
          text = strings.setupHeader,
          style = MaterialTheme.typography.headlineMedium,
          color = MaterialTheme.colorScheme.onBackground,
        )
        Text(
          text = strings.setupSubtitle,
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
    }

    // Live Wallpaper Card
    item {
      Surface(
        modifier = Modifier.fillMaxWidth().widthIn(max = 680.dp),
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.6f)),
      ) {
        Column(
          modifier = Modifier.padding(18.dp),
          verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
          ) {
            Surface(
              shape = RoundedCornerShape(14.dp),
              color = MaterialTheme.colorScheme.primary.copy(alpha = 0.16f),
              modifier = Modifier.size(44.dp),
            ) {
              Icon(
                imageVector = Icons.Rounded.Wallpaper,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(10.dp),
              )
            }
            Text(
              text = strings.applyLiveWallpaper,
              style = MaterialTheme.typography.titleLarge,
              color = MaterialTheme.colorScheme.onSurface,
            )
          }
          Text(
            text = strings.liveWallpaperGuide,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          Button(
            onClick = onApplyLiveWallpaper,
            colors =
              ButtonDefaults.buttonColors(
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
              ),
            shape = RoundedCornerShape(16.dp),
            modifier =
              Modifier.fillMaxWidth().heightIn(min = 50.dp).testTag("setup_apply_wallpaper_button"),
          ) {
            Text(text = strings.applyLiveWallpaper, style = MaterialTheme.typography.labelLarge)
          }
        }
      }
    }

    // Android Screensaver (DreamService) Card
    item {
      Surface(
        modifier = Modifier.fillMaxWidth().widthIn(max = 680.dp),
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.6f)),
      ) {
        Column(
          modifier = Modifier.padding(18.dp),
          verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
          ) {
            Surface(
              shape = RoundedCornerShape(14.dp),
              color = MaterialTheme.colorScheme.secondary.copy(alpha = 0.16f),
              modifier = Modifier.size(44.dp),
            ) {
              Icon(
                imageVector = Icons.Rounded.PhonelinkSetup,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.secondary,
                modifier = Modifier.padding(10.dp),
              )
            }
            Text(
              text = strings.applyScreensaver,
              style = MaterialTheme.typography.titleLarge,
              color = MaterialTheme.colorScheme.onSurface,
            )
          }
          Text(
            text = strings.screensaverGuide,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          Button(
            onClick = onOpenScreensaverSettings,
            colors =
              ButtonDefaults.buttonColors(
                containerColor = MaterialTheme.colorScheme.secondary,
                contentColor = MaterialTheme.colorScheme.onSecondary,
              ),
            shape = RoundedCornerShape(16.dp),
            modifier =
              Modifier.fillMaxWidth().heightIn(min = 50.dp).testTag("setup_screensaver_button"),
          ) {
            Text(text = strings.applyScreensaver, style = MaterialTheme.typography.labelLarge)
          }
          OutlinedButton(
            onClick = onTestScreensaverClock,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
            shape = RoundedCornerShape(16.dp),
            modifier =
              Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("test_screensaver_clock_button"),
          ) {
            Icon(
              imageVector = Icons.Rounded.AccessTime,
              contentDescription = null,
              modifier = Modifier.size(18.dp),
            )
            Spacer(modifier = Modifier.size(8.dp))
            Text(text = strings.testScreensaverClock, style = MaterialTheme.typography.labelLarge)
          }
        }
      }
    }

    // Sliders: Density & Speed
    item {
      Surface(
        modifier = Modifier.fillMaxWidth().widthIn(max = 680.dp),
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
      ) {
        Column(
          modifier = Modifier.padding(16.dp),
          verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          SliderRow(
            label = strings.densityLabel,
            value = config.density,
            valueRange = 0.4f..1.5f,
            displayValue = "${(config.density * 100).roundToInt()}%",
            onValueChange = onDensityChange,
            testTag = "density_slider",
          )
          SliderRow(
            label = strings.speedLabel,
            value = config.speed,
            valueRange = 0.4f..1.8f,
            displayValue = "${String.format("%.1f", config.speed)}x",
            onValueChange = onSpeedChange,
            testTag = "speed_slider",
          )
        }
      }
    }

    // Screensaver clock toggle
    item {
      SettingToggleCard(
        title = strings.screensaverClockToggle,
        subtitle = strings.screensaverClockDesc,
        checked = config.showClockInScreensaver,
        onCheckedChange = onToggleScreensaverClock,
        testTag = "toggle_screensaver_clock",
        modifier = Modifier.widthIn(max = 680.dp),
      )
    }

    // Language selector (only vi and en)
    item {
      Surface(
        modifier = Modifier.fillMaxWidth().widthIn(max = 680.dp),
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
      ) {
        Column(
          modifier = Modifier.padding(16.dp),
          verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Icon(
              imageVector = Icons.Rounded.Language,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.primary,
              modifier = Modifier.size(20.dp),
            )
            Text(
              text = strings.languageTitle,
              style = MaterialTheme.typography.titleMedium,
              color = MaterialTheme.colorScheme.onSurface,
            )
          }

          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            LanguageButton(
              label = "Tiếng Việt",
              selected = config.languageCode == "vi",
              onClick = { onSelectLanguage("vi") },
              testTag = "lang_vi_button",
              modifier = Modifier.weight(1f),
            )
            LanguageButton(
              label = "English",
              selected = config.languageCode == "en",
              onClick = { onSelectLanguage("en") },
              testTag = "lang_en_button",
              modifier = Modifier.weight(1f),
            )
          }
        }
      }
    }

    // Simple App Update Check Card
    item {
      val upd = uiState.updateState
      val statusText =
        when (upd.status) {
          UpdateUiStatus.IDLE -> null
          UpdateUiStatus.CHECKING -> strings.updateChecking
          UpdateUiStatus.UP_TO_DATE -> strings.updateUpToDate
          UpdateUiStatus.UPDATE_AVAILABLE ->
            upd.updateInfo?.let { strings.updateAvailableShort(it.latestVersion) }
          UpdateUiStatus.NO_RELEASE -> strings.updateNoRelease
          UpdateUiStatus.ERROR -> strings.updateError
        }
      val statusColor =
        when (upd.status) {
          UpdateUiStatus.UPDATE_AVAILABLE -> MaterialTheme.colorScheme.primary
          UpdateUiStatus.ERROR -> MaterialTheme.colorScheme.error
          else -> MaterialTheme.colorScheme.onSurfaceVariant
        }

      Surface(
        modifier = Modifier.fillMaxWidth().widthIn(max = 680.dp),
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
      ) {
        Column(
          modifier = Modifier.padding(16.dp),
          verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Icon(
              imageVector = Icons.Rounded.SystemUpdate,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.primary,
              modifier = Modifier.size(20.dp),
            )
            Text(
              text = strings.updateSectionTitle,
              style = MaterialTheme.typography.titleMedium,
              color = MaterialTheme.colorScheme.onSurface,
            )
          }

          Text(
            text = strings.updateCurrentVersion(upd.currentVersion),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )

          if (statusText != null) {
            Text(
              text = statusText,
              style = MaterialTheme.typography.bodyMedium,
              color = statusColor,
            )
          }

          if (upd.status == UpdateUiStatus.UPDATE_AVAILABLE && upd.updateInfo != null) {
            Button(
              onClick = onOpenUpdateDownload,
              colors =
                ButtonDefaults.buttonColors(
                  containerColor = MaterialTheme.colorScheme.primary,
                  contentColor = MaterialTheme.colorScheme.onPrimary,
                ),
              shape = RoundedCornerShape(14.dp),
              modifier =
                Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("open_update_download_button"),
            ) {
              Text(text = strings.updateDownloadButton, style = MaterialTheme.typography.labelLarge)
            }
          } else {
            OutlinedButton(
              onClick = onCheckForUpdates,
              enabled = upd.status != UpdateUiStatus.CHECKING,
              border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
              shape = RoundedCornerShape(14.dp),
              modifier =
                Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("check_updates_button"),
            ) {
              Text(
                text =
                  if (upd.status == UpdateUiStatus.CHECKING) strings.updateChecking
                  else strings.updateCheckButton,
                style = MaterialTheme.typography.labelLarge,
              )
            }
          }
        }
      }
      Spacer(modifier = Modifier.height(8.dp))
    }
  }
}

@Composable
private fun SliderRow(
  label: String,
  value: Float,
  valueRange: ClosedFloatingPointRange<Float>,
  displayValue: String,
  onValueChange: (Float) -> Unit,
  testTag: String,
) {
  Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Text(
        text = label,
        style = MaterialTheme.typography.titleMedium,
        color = MaterialTheme.colorScheme.onSurface,
      )
      Text(
        text = displayValue,
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.primary,
      )
    }
    Slider(
      value = value,
      onValueChange = onValueChange,
      valueRange = valueRange,
      colors =
        SliderDefaults.colors(
          thumbColor = MaterialTheme.colorScheme.primary,
          activeTrackColor = MaterialTheme.colorScheme.primary,
          inactiveTrackColor = MaterialTheme.colorScheme.surfaceVariant,
        ),
      modifier = Modifier.testTag(testTag),
    )
  }
}

@Composable
private fun LanguageButton(
  label: String,
  selected: Boolean,
  onClick: () -> Unit,
  testTag: String,
  modifier: Modifier = Modifier,
) {
  Surface(
    modifier =
      modifier
        .heightIn(min = 48.dp)
        .clip(RoundedCornerShape(14.dp))
        .clickable(onClick = onClick)
        .testTag(testTag),
    shape = RoundedCornerShape(14.dp),
    color =
      if (selected) MaterialTheme.colorScheme.primaryContainer
      else MaterialTheme.colorScheme.surfaceVariant,
    border =
      BorderStroke(
        width = if (selected) 1.5.dp else 1.dp,
        color =
          if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
      ),
  ) {
    Row(
      modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
      horizontalArrangement = Arrangement.Center,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Text(
        text = label,
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.onSurface,
      )
    }
  }
}
