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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AcUnit
import androidx.compose.material.icons.rounded.Air
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BeachAccess
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Celebration
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DirectionsWalk
import androidx.compose.material.icons.rounded.NightsStay
import androidx.compose.material.icons.rounded.PhonelinkSetup
import androidx.compose.material.icons.rounded.Wallpaper
import androidx.compose.material.icons.rounded.Water
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.model.ColorPalettePreset
import com.example.model.SceneType
import com.example.model.SeasonalCalendarResolver
import com.example.model.SeasonalEvent
import com.example.ui.AppStrings
import com.example.ui.MainUiState
import com.example.ui.components.InteractiveCanvasStage
import com.example.ui.components.PaletteSelectorRow

@Composable
fun LivingWorldScreen(
  uiState: MainUiState,
  strings: AppStrings,
  onSelectScene: (SceneType) -> Unit,
  onEnableAutoSeasonal: () -> Unit,
  onSelectSeasonalEvent: (SeasonalEvent) -> Unit,
  onSelectPalette: (ColorPalettePreset) -> Unit,
  onOpenFullscreen: () -> Unit,
  onApplyWallpaper: () -> Unit,
  onOpenScreensaver: () -> Unit,
  modifier: Modifier = Modifier,
  isPreviewActive: Boolean = true,
) {
  val activeSeasonalEvent = SeasonalCalendarResolver.resolveActiveEvent(uiState.config)
  val livingScenes =
    listOf(
      SceneType.KOI_POND,
      SceneType.SKY_FLOCK,
      SceneType.EVENING_STROLL,
      SceneType.SEASONAL_EVENT,
    )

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
          text = strings.mode2Header,
          style = MaterialTheme.typography.headlineMedium,
          color = MaterialTheme.colorScheme.onBackground,
        )
        Text(
          text = strings.mode2Subtitle,
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
    }

    item {
      InteractiveCanvasStage(
        config = uiState.config,
        strings = strings,
        onOpenFullscreen = onOpenFullscreen,
        modifier = Modifier.widthIn(max = 680.dp),
        isActive = isPreviewActive,
      )
    }

    items(livingScenes) { scene ->
      val isSelected = uiState.config.scene == scene
      val isSeasonal = scene == SceneType.SEASONAL_EVENT
      Column(
        modifier = Modifier.fillMaxWidth().widthIn(max = 680.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        SceneSelectionCard(
          title = strings.sceneTitle(scene),
          description =
            if (isSeasonal) {
              if (uiState.config.autoSeasonalEvent) {
                strings.seasonalAutoSubtitle(activeSeasonalEvent)
              } else {
                strings.seasonalManualSubtitle(activeSeasonalEvent)
              }
            } else {
              strings.sceneDesc(scene)
            },
          icon =
            if (isSeasonal) iconForSeasonalEvent(activeSeasonalEvent)
            else iconForLivingScene(scene),
          selected = isSelected,
          activeLabel = strings.activeBadge,
          onClick = { onSelectScene(scene) },
          testTag = "scene_card_${scene.name.lowercase()}",
        )

        if (isSeasonal) {
          LazyRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            contentPadding = PaddingValues(end = 8.dp),
          ) {
            item {
              SeasonalEventChip(
                label = strings.autoSeasonalChip,
                icon = Icons.Rounded.CalendarMonth,
                selected = uiState.config.autoSeasonalEvent,
                onClick = onEnableAutoSeasonal,
                testTag = "seasonal_chip_auto",
              )
            }
            items(SeasonalEvent.entries) { event ->
              val chipSelected =
                !uiState.config.autoSeasonalEvent && uiState.config.manualSeasonalEvent == event
              SeasonalEventChip(
                label = strings.seasonalEventTitle(event),
                icon = iconForSeasonalEvent(event),
                selected = chipSelected,
                onClick = { onSelectSeasonalEvent(event) },
                testTag = "seasonal_chip_${event.name.lowercase()}",
              )
            }
          }
        }
      }
    }

    item {
      PaletteSelectorRow(
        selectedPalette = uiState.config.palette,
        strings = strings,
        onSelectPalette = onSelectPalette,
        modifier = Modifier.widthIn(max = 680.dp),
      )
    }

    item {
      Row(
        modifier = Modifier.fillMaxWidth().widthIn(max = 680.dp).padding(top = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        Button(
          onClick = onApplyWallpaper,
          colors =
            ButtonDefaults.buttonColors(
              containerColor = MaterialTheme.colorScheme.primary,
              contentColor = MaterialTheme.colorScheme.onPrimary,
            ),
          shape = RoundedCornerShape(16.dp),
          modifier =
            Modifier.weight(1f).heightIn(min = 50.dp).testTag("quick_apply_wallpaper_button"),
        ) {
          Icon(
            imageVector = Icons.Rounded.Wallpaper,
            contentDescription = null,
            modifier = Modifier.size(18.dp),
          )
          Spacer(modifier = Modifier.size(8.dp))
          Text(
            text = strings.applyLiveWallpaper,
            style = MaterialTheme.typography.labelLarge,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }

        OutlinedButton(
          onClick = onOpenScreensaver,
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
          shape = RoundedCornerShape(16.dp),
          modifier =
            Modifier.heightIn(min = 50.dp).testTag("quick_screensaver_button"),
        ) {
          Icon(
            imageVector = Icons.Rounded.PhonelinkSetup,
            contentDescription = strings.applyScreensaver,
            modifier = Modifier.size(20.dp),
          )
        }
      }
      Spacer(modifier = Modifier.height(8.dp))
    }
  }
}

@Composable
fun SceneSelectionCard(
  title: String,
  description: String,
  icon: ImageVector,
  selected: Boolean,
  activeLabel: String,
  onClick: () -> Unit,
  testTag: String,
  modifier: Modifier = Modifier,
) {
  Surface(
    modifier =
      modifier
        .fillMaxWidth()
        .heightIn(min = 72.dp)
        .clip(RoundedCornerShape(18.dp))
        .clickable(onClick = onClick)
        .testTag(testTag),
    shape = RoundedCornerShape(18.dp),
    color =
      if (selected) MaterialTheme.colorScheme.primaryContainer
      else MaterialTheme.colorScheme.surface,
    border =
      BorderStroke(
        width = if (selected) 1.5.dp else 1.dp,
        color =
          if (selected) MaterialTheme.colorScheme.primary
          else MaterialTheme.colorScheme.outline,
      ),
  ) {
    Row(
      modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
      Surface(
        shape = RoundedCornerShape(14.dp),
        color =
          if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.2f)
          else MaterialTheme.colorScheme.surfaceVariant,
        modifier = Modifier.size(44.dp),
      ) {
        Icon(
          imageVector = icon,
          contentDescription = null,
          tint =
            if (selected) MaterialTheme.colorScheme.primary
            else MaterialTheme.colorScheme.secondary,
          modifier = Modifier.padding(10.dp),
        )
      }

      Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f, fill = false),
          )
          if (selected) {
            Surface(
              shape = RoundedCornerShape(8.dp),
              color = MaterialTheme.colorScheme.primary.copy(alpha = 0.18f),
            ) {
              Text(
                text = activeLabel,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary,
                maxLines = 1,
                softWrap = false,
                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
              )
            }
          }
        }
        Text(
          text = description,
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          maxLines = 2,
          overflow = TextOverflow.Ellipsis,
        )
      }

      if (selected) {
        Icon(
          imageVector = Icons.Rounded.CheckCircle,
          contentDescription = activeLabel,
          tint = MaterialTheme.colorScheme.primary,
          modifier = Modifier.size(22.dp),
        )
      }
    }
  }
}

@Composable
private fun SeasonalEventChip(
  label: String,
  icon: ImageVector,
  selected: Boolean,
  onClick: () -> Unit,
  testTag: String,
) {
  Surface(
    modifier =
      Modifier.heightIn(min = 48.dp)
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
          if (selected) MaterialTheme.colorScheme.primary
          else MaterialTheme.colorScheme.outline,
      ),
  ) {
    Row(
      modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
      Icon(
        imageVector = icon,
        contentDescription = null,
        tint =
          if (selected) MaterialTheme.colorScheme.primary
          else MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.size(16.dp),
      )
      Text(
        text = label,
        style = MaterialTheme.typography.labelLarge,
        color =
          if (selected) MaterialTheme.colorScheme.onSurface
          else MaterialTheme.colorScheme.onSurfaceVariant,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
    }
  }
}

private fun iconForLivingScene(scene: SceneType): ImageVector =
  when (scene) {
    SceneType.KOI_POND -> Icons.Rounded.Water
    SceneType.SKY_FLOCK -> Icons.Rounded.Air
    SceneType.EVENING_STROLL -> Icons.Rounded.DirectionsWalk
    SceneType.SEASONAL_EVENT -> Icons.Rounded.Celebration
    else -> Icons.Rounded.Water
  }

private fun iconForSeasonalEvent(event: SeasonalEvent): ImageVector =
  when (event) {
    SeasonalEvent.WINTER_CHRISTMAS -> Icons.Rounded.AcUnit
    SeasonalEvent.TET_NEW_YEAR -> Icons.Rounded.Celebration
    SeasonalEvent.MID_AUTUMN -> Icons.Rounded.NightsStay
    SeasonalEvent.HALLOWEEN -> Icons.Rounded.AutoAwesome
    SeasonalEvent.SUMMER_BEACH -> Icons.Rounded.BeachAccess
  }
