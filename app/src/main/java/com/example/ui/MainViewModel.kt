package com.example.ui

import android.app.Application
import android.app.WallpaperManager
import android.content.ActivityNotFoundException
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.BuildConfig
import com.example.data.UpdateCheckResult
import com.example.data.UpdateChecker
import com.example.data.UpdateInfo
import com.example.data.WallpaperPreferencesRepository
import com.example.model.ColorPalettePreset
import com.example.model.SceneType
import com.example.model.SeasonalEvent
import com.example.model.TouchInteractionStyle
import com.example.model.WallpaperConfig
import com.example.service.LivingWallpaperService
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class UpdateUiStatus {
  IDLE,
  CHECKING,
  UP_TO_DATE,
  UPDATE_AVAILABLE,
  NO_RELEASE,
  ERROR,
}

data class UpdateUiState(
  val currentVersion: String = UpdateChecker.formatVersionTag(BuildConfig.VERSION_NAME),
  val status: UpdateUiStatus = UpdateUiStatus.IDLE,
  val updateInfo: UpdateInfo? = null,
  val showDialog: Boolean = false,
)

data class MainUiState(
  val config: WallpaperConfig = WallpaperConfig(),
  val statusMessage: String? = null,
  val updateState: UpdateUiState = UpdateUiState(),
)

class MainViewModel(application: Application) : AndroidViewModel(application) {
  private val prefsRepo = WallpaperPreferencesRepository(application)
  private val statusMessage = MutableStateFlow<String?>(null)
  private val updateState = MutableStateFlow(UpdateUiState())

  val uiState: StateFlow<MainUiState> =
    combine(prefsRepo.configFlow, statusMessage, updateState) { cfg, msg, upd ->
        MainUiState(config = cfg, statusMessage = msg, updateState = upd)
      }
      .stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = MainUiState(),
      )

  init {
    checkForUpdates(manual = false)
  }

  fun selectScene(scene: SceneType) {
    viewModelScope.launch { prefsRepo.selectScene(scene) }
  }

  fun enableAutoSeasonalEvent() {
    viewModelScope.launch { prefsRepo.enableAutoSeasonalEvent() }
  }

  fun selectSeasonalEvent(event: SeasonalEvent) {
    viewModelScope.launch { prefsRepo.selectManualSeasonalEvent(event) }
  }

  fun selectPalette(palette: ColorPalettePreset) {
    viewModelScope.launch { prefsRepo.selectPalette(palette) }
  }

  fun selectTouchStyle(style: TouchInteractionStyle) {
    viewModelScope.launch { prefsRepo.selectTouchStyle(style) }
  }

  fun setTouchIntensity(intensity: Float) {
    viewModelScope.launch { prefsRepo.setTouchIntensity(intensity) }
  }

  fun setSwipeTrailEnabled(enabled: Boolean) {
    viewModelScope.launch { prefsRepo.setSwipeTrailEnabled(enabled) }
  }

  fun setDensity(density: Float) {
    viewModelScope.launch { prefsRepo.setDensity(density) }
  }

  fun setSpeed(speed: Float) {
    viewModelScope.launch { prefsRepo.setSpeed(speed) }
  }

  fun setShowClockInScreensaver(enabled: Boolean) {
    viewModelScope.launch { prefsRepo.setShowClockInScreensaver(enabled) }
  }

  fun setLanguage(code: String) {
    viewModelScope.launch { prefsRepo.setLanguageCode(code) }
  }

  fun clearMessage() {
    statusMessage.value = null
  }

  fun openLiveWallpaperSetter(context: Context, fallbackMessage: String) {
    val component = ComponentName(context, LivingWallpaperService::class.java)
    val directIntent =
      Intent(WallpaperManager.ACTION_CHANGE_LIVE_WALLPAPER).apply {
        putExtra(WallpaperManager.EXTRA_LIVE_WALLPAPER_COMPONENT, component)
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
      }
    try {
      context.startActivity(directIntent)
    } catch (_: ActivityNotFoundException) {
      val chooserIntent =
        Intent(WallpaperManager.ACTION_LIVE_WALLPAPER_CHOOSER).apply {
          addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
      try {
        context.startActivity(chooserIntent)
      } catch (_: Exception) {
        statusMessage.value = fallbackMessage
      }
    } catch (_: Exception) {
      statusMessage.value = fallbackMessage
    }
  }

  fun openScreensaverSettings(context: Context, fallbackMessage: String) {
    val intent =
      Intent(Settings.ACTION_DREAM_SETTINGS).apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }
    try {
      context.startActivity(intent)
    } catch (_: Exception) {
      try {
        val displayIntent =
          Intent(Settings.ACTION_DISPLAY_SETTINGS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
          }
        context.startActivity(displayIntent)
      } catch (_: Exception) {
        statusMessage.value = fallbackMessage
      }
    }
  }

  fun checkForUpdates(manual: Boolean) {
    if (updateState.value.status == UpdateUiStatus.CHECKING) return
    updateState.update { it.copy(status = UpdateUiStatus.CHECKING) }
    viewModelScope.launch {
      when (val result = UpdateChecker.checkLatestRelease()) {
        is UpdateCheckResult.UpdateAvailable -> {
          updateState.update {
            it.copy(
              status = UpdateUiStatus.UPDATE_AVAILABLE,
              updateInfo = result.info,
              showDialog = true,
            )
          }
        }
        is UpdateCheckResult.UpToDate -> {
          updateState.update {
            it.copy(
              status = UpdateUiStatus.UP_TO_DATE,
              updateInfo = null,
              showDialog = false,
            )
          }
        }
        UpdateCheckResult.NoReleasesYet -> {
          updateState.update {
            it.copy(
              status = if (manual) UpdateUiStatus.NO_RELEASE else UpdateUiStatus.IDLE,
              updateInfo = null,
              showDialog = false,
            )
          }
        }
        UpdateCheckResult.NetworkError -> {
          updateState.update {
            it.copy(
              status = if (manual) UpdateUiStatus.ERROR else UpdateUiStatus.IDLE,
              showDialog = false,
            )
          }
        }
      }
    }
  }

  fun dismissUpdateDialog() {
    updateState.update { it.copy(showDialog = false) }
  }

  fun openUpdatePage(context: Context, fallbackMessage: String) {
    val targetUrl = updateState.value.updateInfo?.releaseUrl ?: UpdateChecker.RELEASES_PAGE_URL
    updateState.update { it.copy(showDialog = false) }
    try {
      val intent =
        Intent(Intent.ACTION_VIEW, Uri.parse(targetUrl)).apply {
          addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
      context.startActivity(intent)
    } catch (_: Exception) {
      statusMessage.value = fallbackMessage
    }
  }
}
