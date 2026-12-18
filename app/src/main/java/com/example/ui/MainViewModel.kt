package com.example.ui

import android.app.Application
import android.app.WallpaperManager
import android.content.ActivityNotFoundException
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.provider.Settings
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.WallpaperPreferencesRepository
import com.example.data.WeatherFetchResult
import com.example.data.WeatherRepository
import com.example.model.ColorPalettePreset
import com.example.model.SceneType
import com.example.model.WallpaperConfig
import com.example.model.WeatherCondition
import com.example.model.WeatherSnapshot
import com.example.model.WeatherSourceMode
import com.example.service.LivingWallpaperService
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class MainUiState(
  val config: WallpaperConfig = WallpaperConfig(),
  val liveWeather: WeatherSnapshot = WeatherSnapshot(),
  val isFetchingWeather: Boolean = false,
  val statusMessage: String? = null,
) {
  val effectiveWeather: WeatherSnapshot
    get() =
      if (config.weatherSource == WeatherSourceMode.MANUAL_SIMULATION) {
        val cond = config.manualWeather
        val simTemp =
          when (cond) {
            WeatherCondition.CLEAR -> 29.0
            WeatherCondition.CLOUDY -> 25.5
            WeatherCondition.LIGHT_RAIN -> 23.0
            WeatherCondition.HEAVY_RAIN -> 21.0
            WeatherCondition.THUNDERSTORM -> 20.0
          }
        val simRain =
          when (cond) {
            WeatherCondition.CLEAR, WeatherCondition.CLOUDY -> 0.0
            WeatherCondition.LIGHT_RAIN -> 1.6
            WeatherCondition.HEAVY_RAIN -> 7.4
            WeatherCondition.THUNDERSTORM -> 14.2
          }
        liveWeather.copy(
          condition = cond,
          temperatureC = simTemp,
          precipitationMm = simRain,
          humidityPercent = if (cond.isRaining) 90 else 64,
          isSimulated = true,
        )
      } else {
        liveWeather
      }
}

class MainViewModel(application: Application) : AndroidViewModel(application) {
  private val prefsRepo = WallpaperPreferencesRepository(application)
  private val weatherRepo = WeatherRepository(application)

  private val isFetching = MutableStateFlow(false)
  private val statusMessage = MutableStateFlow<String?>(null)

  val uiState: StateFlow<MainUiState> =
    combine(prefsRepo.configFlow, prefsRepo.weatherFlow, isFetching, statusMessage) {
        cfg,
        weather,
        fetching,
        msg ->
        MainUiState(
          config = cfg,
          liveWeather = weather,
          isFetchingWeather = fetching,
          statusMessage = msg,
        )
      }
      .stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = MainUiState(),
      )

  init {
    viewModelScope.launch {
      // Gentle initial sync if live mode is active
      refreshLiveWeather(preferDeviceLocation = false)
    }
  }

  fun selectScene(scene: SceneType) {
    viewModelScope.launch { prefsRepo.selectScene(scene) }
  }

  fun selectPalette(palette: ColorPalettePreset) {
    viewModelScope.launch { prefsRepo.selectPalette(palette) }
  }

  fun setDensity(density: Float) {
    viewModelScope.launch { prefsRepo.setDensity(density) }
  }

  fun setSpeed(speed: Float) {
    viewModelScope.launch { prefsRepo.setSpeed(speed) }
  }

  fun setWeatherSource(source: WeatherSourceMode) {
    viewModelScope.launch {
      prefsRepo.setWeatherSource(source)
      if (source == WeatherSourceMode.AUTO_LIVE) {
        refreshLiveWeather(preferDeviceLocation = false)
      }
    }
  }

  fun setManualWeather(condition: WeatherCondition) {
    viewModelScope.launch { prefsRepo.setManualWeather(condition) }
  }

  fun setLiveWeatherOverlay(enabled: Boolean) {
    viewModelScope.launch { prefsRepo.setLiveWeatherOverlayEnabled(enabled) }
  }

  fun setTouchWeatherReveal(enabled: Boolean) {
    viewModelScope.launch { prefsRepo.setTouchWeatherRevealEnabled(enabled) }
  }

  fun setShowClockInScreensaver(enabled: Boolean) {
    viewModelScope.launch { prefsRepo.setShowClockInScreensaver(enabled) }
  }

  fun setSelectedCity(cityKey: String) {
    viewModelScope.launch {
      prefsRepo.setSelectedCityKey(cityKey)
      prefsRepo.setWeatherSource(WeatherSourceMode.AUTO_LIVE)
      refreshLiveWeather(preferDeviceLocation = false, overrideCityKey = cityKey)
    }
  }

  fun setLanguage(code: String) {
    viewModelScope.launch { prefsRepo.setLanguageCode(code) }
  }

  fun showMessage(msg: String) {
    statusMessage.value = msg
  }

  fun clearMessage() {
    statusMessage.value = null
  }

  fun refreshLiveWeather(preferDeviceLocation: Boolean, overrideCityKey: String? = null) {
    viewModelScope.launch {
      if (isFetching.value) return@launch
      isFetching.value = true
      val cfg = uiState.value.config
      val result =
        weatherRepo.fetchLiveWeather(
          selectedCityKey = overrideCityKey ?: cfg.selectedCityKey,
          languageCode = cfg.languageCode,
          preferDeviceLocation = preferDeviceLocation,
        )
      when (result) {
        is WeatherFetchResult.Success -> {
          prefsRepo.saveWeatherSnapshot(result.snapshot)
        }
        is WeatherFetchResult.Error -> {
          val msg = if (cfg.languageCode == "en") result.messageEn else result.messageVi
          statusMessage.value = msg
        }
      }
      isFetching.value = false
    }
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
}
