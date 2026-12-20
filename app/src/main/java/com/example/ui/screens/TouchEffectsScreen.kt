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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.model.TouchInteractionStyle
import com.example.ui.AppStrings
import com.example.ui.MainUiState
import com.example.ui.components.InteractiveCanvasStage
import com.example.ui.components.iconForTouchStyle
import kotlin.math.roundToInt

@Composable
fun TouchEffectsScreen(
  uiState: MainUiState,
  strings: AppStrings,
  onSelectTouchStyle: (TouchInteractionStyle) -> Unit,
  onToggleSwipeTrail: (Boolean) -> Unit,
  onIntensityChange: (Float) -> Unit,
  onOpenFullscreen: () -> Unit,
  modifier: Modifier = Modifier,
  isPreviewActive: Boolean = true,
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
          text = strings.touchHeader,
          style = MaterialTheme.typography.headlineMedium,
          color = MaterialTheme.colorScheme.onBackground,
        )
        Text(
          text = strings.touchSubtitle,
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
    }

    item {
      InteractiveCanvasStage(
        config = config,
        strings = strings,
        onOpenFullscreen = onOpenFullscreen,
        modifier = Modifier.widthIn(max = 680.dp),
        isActive = isPreviewActive,
      )
    }

    item {
      Text(
        text = strings.touchStyleSectionTitle,
        style = MaterialTheme.typography.titleMedium,
        color = MaterialTheme.colorScheme.onBackground,
        modifier = Modifier.fillMaxWidth().widthIn(max = 680.dp),
      )
    }

    items(TouchInteractionStyle.entries) { style ->
      SceneSelectionCard(
        title = strings.touchStyleTitle(style),
        description = strings.touchStyleDesc(style),
        icon = iconForTouchStyle(style),
        selected = config.touchStyle == style,
        activeLabel = strings.activeBadge,
        onClick = { onSelectTouchStyle(style) },
        testTag = "touch_style_${style.name.lowercase()}",
        modifier = Modifier.widthIn(max = 680.dp),
      )
    }

    item {
      SettingToggleCard(
        title = strings.swipeTrailToggle,
        subtitle = strings.swipeTrailDesc,
        checked = config.swipeTrailEnabled,
        onCheckedChange = onToggleSwipeTrail,
        testTag = "toggle_swipe_trail",
        modifier = Modifier.widthIn(max = 680.dp),
      )
    }

    item {
      Surface(
        modifier = Modifier.fillMaxWidth().widthIn(max = 680.dp),
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
      ) {
        Column(
          modifier = Modifier.padding(16.dp),
          verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Text(
              text = strings.touchIntensityLabel,
              style = MaterialTheme.typography.titleMedium,
              color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
              text = "${(config.touchIntensity * 100).roundToInt()}%",
              style = MaterialTheme.typography.labelLarge,
              color = MaterialTheme.colorScheme.primary,
            )
          }
          Slider(
            value = config.touchIntensity,
            onValueChange = onIntensityChange,
            valueRange = 0.4f..1.6f,
            colors =
              SliderDefaults.colors(
                thumbColor = MaterialTheme.colorScheme.primary,
                activeTrackColor = MaterialTheme.colorScheme.primary,
                inactiveTrackColor = MaterialTheme.colorScheme.surfaceVariant,
              ),
            modifier = Modifier.testTag("touch_intensity_slider"),
          )
        }
      }
      Spacer(modifier = Modifier.height(8.dp))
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
        .heightIn(min = 68.dp)
        .clip(RoundedCornerShape(18.dp))
        .clickable { onCheckedChange(!checked) }
        .testTag(testTag),
    shape = RoundedCornerShape(18.dp),
    color = MaterialTheme.colorScheme.surface,
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
  ) {
    Row(
      modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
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
      Switch(
        checked = checked,
        onCheckedChange = onCheckedChange,
        colors =
          SwitchDefaults.colors(
            checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
            checkedTrackColor = MaterialTheme.colorScheme.primary,
          ),
      )
    }
  }
}
