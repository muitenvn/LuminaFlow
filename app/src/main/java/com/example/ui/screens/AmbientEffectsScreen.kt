package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BlurOn
import androidx.compose.material.icons.rounded.Wallpaper
import androidx.compose.material.icons.rounded.Waves
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.model.ColorPalettePreset
import com.example.model.SceneType
import com.example.ui.AppStrings
import com.example.ui.MainUiState
import com.example.ui.components.InteractiveCanvasStage
import com.example.ui.components.PaletteSelectorRow

@Composable
fun AmbientEffectsScreen(
  uiState: MainUiState,
  strings: AppStrings,
  onSelectScene: (SceneType) -> Unit,
  onSelectPalette: (ColorPalettePreset) -> Unit,
  onOpenFullscreen: () -> Unit,
  onApplyWallpaper: () -> Unit,
  modifier: Modifier = Modifier,
  isPreviewActive: Boolean = true,
) {
  val ambientScenes =
    listOf(SceneType.WATER_RIPPLE, SceneType.PARTICLE_FIELD, SceneType.AURORA_GRADIENT)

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
          text = strings.mode1Header,
          style = MaterialTheme.typography.headlineMedium,
          color = MaterialTheme.colorScheme.onBackground,
        )
        Text(
          text = strings.mode1Subtitle,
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

    items(ambientScenes) { scene ->
      SceneSelectionCard(
        title = strings.sceneTitle(scene),
        description = strings.sceneDesc(scene),
        icon = iconForAmbientScene(scene),
        selected = uiState.config.scene == scene,
        activeLabel = strings.activeBadge,
        onClick = { onSelectScene(scene) },
        testTag = "scene_card_${scene.name.lowercase()}",
        modifier = Modifier.widthIn(max = 680.dp),
      )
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
      Button(
        onClick = onApplyWallpaper,
        colors =
          ButtonDefaults.buttonColors(
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary,
          ),
        shape = RoundedCornerShape(16.dp),
        modifier =
          Modifier.fillMaxWidth()
            .widthIn(max = 680.dp)
            .heightIn(min = 50.dp)
            .testTag("ambient_apply_wallpaper_button"),
      ) {
        Icon(
          imageVector = Icons.Rounded.Wallpaper,
          contentDescription = null,
          modifier = Modifier.size(18.dp),
        )
        Spacer(modifier = Modifier.size(8.dp))
        Text(text = strings.applyLiveWallpaper, style = MaterialTheme.typography.labelLarge)
      }
      Spacer(modifier = Modifier.height(8.dp))
    }
  }
}

private fun iconForAmbientScene(scene: SceneType): ImageVector =
  when (scene) {
    SceneType.WATER_RIPPLE -> Icons.Rounded.Waves
    SceneType.PARTICLE_FIELD -> Icons.Rounded.AutoAwesome
    SceneType.AURORA_GRADIENT -> Icons.Rounded.BlurOn
    else -> Icons.Rounded.Waves
  }
