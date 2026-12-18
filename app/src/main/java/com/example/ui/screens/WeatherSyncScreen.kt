package com.example.ui.screens

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Cloud
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Thunderstorm
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.model.PRESET_CITIES
import com.example.model.WeatherCondition
import com.example.model.WeatherSourceMode
import com.example.ui.AppStrings
import com.example.ui.MainUiState
import kotlin.math.roundToInt

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun WeatherSyncScreen(
  uiState: MainUiState,
  strings: AppStrings,
  onSetWeatherSource: (WeatherSourceMode) -> Unit,
  onSelectManualWeather: (WeatherCondition) -> Unit,
  onToggleWeatherOverlay: (Boolean) -> Unit,
  onToggleTouchWeatherReveal: (Boolean) -> Unit,
  onSelectCity: (String) -> Unit,
  onRefreshWeather: (Boolean) -> Unit,
  onLocationDenied: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val weather = uiState.effectiveWeather
  val config = uiState.config

  val locationPermissionLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
      if (granted) {
        onRefreshWeather(true)
      } else {
        onLocationDenied()
        onRefreshWeather(false)
      }
    }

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
          text = strings.weatherHeader,
          style = MaterialTheme.typography.headlineMedium,
          color = MaterialTheme.colorScheme.onBackground,
        )
        Text(
          text = strings.weatherSubtitle,
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
    }

    // Current Rain & Weather Hero Status Card
    item {
      Surface(
        modifier = Modifier.fillMaxWidth().widthIn(max = 680.dp).testTag("weather_status_card"),
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surface,
        border =
          BorderStroke(
            1.5.dp,
            if (weather.isRaining) MaterialTheme.colorScheme.secondary
            else MaterialTheme.colorScheme.primary,
          ),
      ) {
        Column(
          modifier = Modifier.padding(18.dp),
          verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
          ) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(12.dp),
              modifier = Modifier.weight(1f),
            ) {
              Surface(
                shape = RoundedCornerShape(16.dp),
                color =
                  (if (weather.isRaining) MaterialTheme.colorScheme.secondary
                  else MaterialTheme.colorScheme.tertiary)
                    .copy(alpha = 0.16f),
                modifier = Modifier.size(52.dp),
              ) {
                Icon(
                  imageVector =
                    when (weather.condition) {
                      WeatherCondition.CLEAR -> Icons.Rounded.WbSunny
                      WeatherCondition.CLOUDY -> Icons.Rounded.Cloud
                      WeatherCondition.THUNDERSTORM -> Icons.Rounded.Thunderstorm
                      else -> Icons.Rounded.WaterDrop
                    },
                  contentDescription = null,
                  tint =
                    if (weather.isRaining) MaterialTheme.colorScheme.secondary
                    else MaterialTheme.colorScheme.tertiary,
                  modifier = Modifier.padding(13.dp),
                )
              }

              Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                  text = if (weather.isRaining) strings.isRainingYes else strings.isRainingNo,
                  style = MaterialTheme.typography.titleLarge,
                  color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                  text = "${strings.weatherName(weather.condition)} • ${weather.locationName}",
                  style = MaterialTheme.typography.bodyMedium,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
              }
            }

            Text(
              text = "${weather.temperatureC.roundToInt()}°C",
              style = MaterialTheme.typography.headlineMedium,
              color = MaterialTheme.colorScheme.primary,
            )
          }

          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            MetricBadge(
              label = strings.humidityLabel,
              value = "${weather.humidityPercent}%",
              modifier = Modifier.weight(1f),
            )
            MetricBadge(
              label = strings.rainAmountLabel,
              value = "${String.format("%.1f", weather.precipitationMm)} mm",
              modifier = Modifier.weight(1f),
            )
            MetricBadge(
              label = strings.windLabel,
              value = "${weather.windSpeedKmh.roundToInt()} km/h",
              modifier = Modifier.weight(1f),
            )
          }
        }
      }
    }

    // Source Switcher: Live vs Manual Simulation
    item {
      Column(
        modifier = Modifier.fillMaxWidth().widthIn(max = 680.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        Text(
          text = strings.weatherSourceTitle,
          style = MaterialTheme.typography.titleMedium,
          color = MaterialTheme.colorScheme.onBackground,
        )
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          SourceOptionChip(
            label = strings.sourceLive,
            selected = config.weatherSource == WeatherSourceMode.AUTO_LIVE,
            onClick = { onSetWeatherSource(WeatherSourceMode.AUTO_LIVE) },
            testTag = "source_live_button",
            modifier = Modifier.weight(1f),
          )
          SourceOptionChip(
            label = strings.sourceSimulation,
            selected = config.weatherSource == WeatherSourceMode.MANUAL_SIMULATION,
            onClick = { onSetWeatherSource(WeatherSourceMode.MANUAL_SIMULATION) },
            testTag = "source_simulation_button",
            modifier = Modifier.weight(1f),
          )
        }
      }
    }

    if (config.weatherSource == WeatherSourceMode.AUTO_LIVE) {
      item {
        Row(
          modifier = Modifier.fillMaxWidth().widthIn(max = 680.dp),
          horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          Button(
            onClick = {
              locationPermissionLauncher.launch(Manifest.permission.ACCESS_COARSE_LOCATION)
            },
            colors =
              ButtonDefaults.buttonColors(
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
              ),
            shape = RoundedCornerShape(16.dp),
            modifier =
              Modifier.weight(1f).heightIn(min = 48.dp).testTag("sync_location_weather_button"),
          ) {
            Icon(
              imageVector = Icons.Rounded.MyLocation,
              contentDescription = null,
              modifier = Modifier.size(18.dp),
            )
            Spacer(modifier = Modifier.size(8.dp))
            Text(
              text = strings.useDeviceLocation,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          }

          OutlinedButton(
            onClick = { onRefreshWeather(false) },
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.heightIn(min = 48.dp).testTag("refresh_weather_button"),
          ) {
            if (uiState.isFetchingWeather) {
              CircularProgressIndicator(
                modifier = Modifier.size(18.dp),
                strokeWidth = 2.dp,
                color = MaterialTheme.colorScheme.primary,
              )
            } else {
              Icon(
                imageVector = Icons.Rounded.Refresh,
                contentDescription = strings.refreshWeatherNow,
                modifier = Modifier.size(18.dp),
              )
            }
            Spacer(modifier = Modifier.size(6.dp))
            Text(text = strings.refreshWeatherNow, maxLines = 1)
          }
        }
      }

      item {
        Column(
          modifier = Modifier.fillMaxWidth().widthIn(max = 680.dp),
          verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          Text(
            text = strings.citySelectTitle,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onBackground,
          )
          FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            PRESET_CITIES.forEach { city ->
              val selected = config.selectedCityKey == city.key
              Surface(
                modifier =
                  Modifier.heightIn(min = 48.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .clickable { onSelectCity(city.key) }
                    .testTag("city_chip_${city.key}"),
                shape = RoundedCornerShape(14.dp),
                color =
                  if (selected) MaterialTheme.colorScheme.primaryContainer
                  else MaterialTheme.colorScheme.surfaceVariant,
                border =
                  BorderStroke(
                    1.dp,
                    if (selected) MaterialTheme.colorScheme.primary
                    else MaterialTheme.colorScheme.outline,
                  ),
              ) {
                Row(
                  modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                  verticalAlignment = Alignment.CenterVertically,
                ) {
                  Text(
                    text = if (config.languageCode == "en") city.nameEn else city.nameVi,
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                  )
                }
              }
            }
          }
        }
      }
    } else {
      item {
        Column(
          modifier = Modifier.fillMaxWidth().widthIn(max = 680.dp),
          verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          Text(
            text = strings.simulationTitle,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onBackground,
          )
          FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            WeatherCondition.entries.forEach { cond ->
              val selected = config.manualWeather == cond
              Surface(
                modifier =
                  Modifier.heightIn(min = 48.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .clickable { onSelectManualWeather(cond) }
                    .testTag("sim_weather_${cond.name.lowercase()}"),
                shape = RoundedCornerShape(14.dp),
                color =
                  if (selected) MaterialTheme.colorScheme.primaryContainer
                  else MaterialTheme.colorScheme.surfaceVariant,
                border =
                  BorderStroke(
                    1.dp,
                    if (selected) MaterialTheme.colorScheme.primary
                    else MaterialTheme.colorScheme.outline,
                  ),
              ) {
                Row(
                  modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                  verticalAlignment = Alignment.CenterVertically,
                ) {
                  Text(
                    text = strings.weatherName(cond),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                  )
                }
              }
            }
          }
        }
      }
    }

    // Toggles for live weather overlay & touch weather reveal
    item {
      Column(
        modifier = Modifier.fillMaxWidth().widthIn(max = 680.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        SettingToggleCard(
          title = strings.weatherOverlayToggle,
          subtitle = strings.weatherOverlayDesc,
          checked = config.liveWeatherOverlayEnabled,
          onCheckedChange = onToggleWeatherOverlay,
          testTag = "toggle_weather_overlay",
        )
        SettingToggleCard(
          title = strings.touchWeatherToggle,
          subtitle = strings.touchWeatherDesc,
          checked = config.touchWeatherRevealEnabled,
          onCheckedChange = onToggleTouchWeatherReveal,
          testTag = "toggle_touch_weather",
        )
      }
    }
  }
}

@Composable
private fun MetricBadge(label: String, value: String, modifier: Modifier = Modifier) {
  Surface(
    modifier = modifier,
    shape = RoundedCornerShape(14.dp),
    color = MaterialTheme.colorScheme.surfaceVariant,
  ) {
    Column(
      modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
      verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
      Text(
        text = label,
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        maxLines = 1,
      )
      Text(
        text = value,
        style = MaterialTheme.typography.titleMedium,
        color = MaterialTheme.colorScheme.onSurface,
        maxLines = 1,
      )
    }
  }
}

@Composable
private fun SourceOptionChip(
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
        .clip(RoundedCornerShape(16.dp))
        .clickable(onClick = onClick)
        .testTag(testTag),
    shape = RoundedCornerShape(16.dp),
    color =
      if (selected) MaterialTheme.colorScheme.primaryContainer
      else MaterialTheme.colorScheme.surface,
    border =
      BorderStroke(
        width = if (selected) 1.5.dp else 1.dp,
        color =
          if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
      ),
  ) {
    Row(
      modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.Center,
    ) {
      Text(
        text = label,
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.onSurface,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
    }
  }
}

@Composable
fun SettingToggleCard(
  title: String,
  subtitle: String,
  checked: Boolean,
  onCheckedChange: (Boolean) -> Unit,
  testTag: String,
  modifier: Modifier = Modifier,
) {
  Surface(
    modifier =
      modifier
        .fillMaxWidth()
        .clip(RoundedCornerShape(18.dp))
        .clickable { onCheckedChange(!checked) }
        .testTag(testTag),
    shape = RoundedCornerShape(18.dp),
    color = MaterialTheme.colorScheme.surface,
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
  ) {
    Row(
      modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Text(
          text = title,
          style = MaterialTheme.typography.titleMedium,
          color = MaterialTheme.colorScheme.onSurface,
        )
        Text(
          text = subtitle,
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
      Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
  }
}
