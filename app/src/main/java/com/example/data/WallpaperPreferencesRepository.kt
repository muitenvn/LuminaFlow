package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.model.ColorPalettePreset
import com.example.model.SceneType
import com.example.model.SeasonalEvent
import com.example.model.TouchInteractionStyle
import com.example.model.WallpaperConfig
import java.io.IOException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map

private val Context.wallpaperDataStore: DataStore<Preferences> by
  preferencesDataStore(name = "luminaflow_prefs")

class WallpaperPreferencesRepository(context: Context) {
  private val dataStore = context.applicationContext.wallpaperDataStore

  private object Keys {
    val MODE = stringPreferencesKey("mode")
    val SCENE = stringPreferencesKey("scene")
    val AUTO_SEASONAL_EVENT = booleanPreferencesKey("auto_seasonal_event")
    val MANUAL_SEASONAL_EVENT = stringPreferencesKey("manual_seasonal_event")
    val PALETTE = stringPreferencesKey("palette")
    val TOUCH_STYLE = stringPreferencesKey("touch_style")
    val TOUCH_INTENSITY = floatPreferencesKey("touch_intensity")
    val SWIPE_TRAIL_ENABLED = booleanPreferencesKey("swipe_trail_enabled")
    val DENSITY = floatPreferencesKey("density")
    val SPEED = floatPreferencesKey("speed")
    val SHOW_CLOCK_SCREENSAVER = booleanPreferencesKey("show_clock_screensaver")
    val LANGUAGE_CODE = stringPreferencesKey("language_code")
  }

  private val safePreferences: Flow<Preferences> =
    dataStore.data.catch { exception ->
      if (exception is IOException) {
        emit(emptyPreferences())
      } else {
        throw exception
      }
    }

  val configFlow: Flow<WallpaperConfig> =
    safePreferences.map { prefs ->
      val rawScene = prefs[Keys.SCENE]
      val scene =
        when (rawScene) {
          "RAINY_STROLL" -> SceneType.EVENING_STROLL
          "ICE_SKATING" -> SceneType.SEASONAL_EVENT
          else -> enumOrDefault(rawScene, SceneType.KOI_POND)
        }
      val mode = enumOrDefault(prefs[Keys.MODE], scene.mode)
      WallpaperConfig(
        mode = mode,
        scene = scene,
        autoSeasonalEvent = prefs[Keys.AUTO_SEASONAL_EVENT] ?: true,
        manualSeasonalEvent =
          enumOrDefault(prefs[Keys.MANUAL_SEASONAL_EVENT], SeasonalEvent.WINTER_CHRISTMAS),
        palette = enumOrDefault(prefs[Keys.PALETTE], ColorPalettePreset.EMERALD_ABYSS),
        touchStyle = enumOrDefault(prefs[Keys.TOUCH_STYLE], TouchInteractionStyle.AURORA_RIBBON),
        touchIntensity = (prefs[Keys.TOUCH_INTENSITY] ?: 1.0f).coerceIn(0.4f, 1.6f),
        swipeTrailEnabled = prefs[Keys.SWIPE_TRAIL_ENABLED] ?: true,
        density = (prefs[Keys.DENSITY] ?: 1.0f).coerceIn(0.4f, 1.5f),
        speed = (prefs[Keys.SPEED] ?: 1.0f).coerceIn(0.4f, 1.8f),
        showClockInScreensaver = prefs[Keys.SHOW_CLOCK_SCREENSAVER] ?: true,
        languageCode = prefs[Keys.LANGUAGE_CODE]?.takeIf { it == "vi" || it == "en" } ?: "vi",
      )
    }

  suspend fun selectScene(scene: SceneType) {
    dataStore.edit { prefs ->
      prefs[Keys.MODE] = scene.mode.name
      prefs[Keys.SCENE] = scene.name
    }
  }

  suspend fun enableAutoSeasonalEvent() {
    dataStore.edit { prefs ->
      prefs[Keys.MODE] = SceneType.SEASONAL_EVENT.mode.name
      prefs[Keys.SCENE] = SceneType.SEASONAL_EVENT.name
      prefs[Keys.AUTO_SEASONAL_EVENT] = true
    }
  }

  suspend fun selectManualSeasonalEvent(event: SeasonalEvent) {
    dataStore.edit { prefs ->
      prefs[Keys.MODE] = SceneType.SEASONAL_EVENT.mode.name
      prefs[Keys.SCENE] = SceneType.SEASONAL_EVENT.name
      prefs[Keys.AUTO_SEASONAL_EVENT] = false
      prefs[Keys.MANUAL_SEASONAL_EVENT] = event.name
    }
  }

  suspend fun selectPalette(palette: ColorPalettePreset) {
    dataStore.edit { prefs -> prefs[Keys.PALETTE] = palette.name }
  }

  suspend fun selectTouchStyle(style: TouchInteractionStyle) {
    dataStore.edit { prefs -> prefs[Keys.TOUCH_STYLE] = style.name }
  }

  suspend fun setTouchIntensity(intensity: Float) {
    dataStore.edit { prefs -> prefs[Keys.TOUCH_INTENSITY] = intensity.coerceIn(0.4f, 1.6f) }
  }

  suspend fun setSwipeTrailEnabled(enabled: Boolean) {
    dataStore.edit { prefs -> prefs[Keys.SWIPE_TRAIL_ENABLED] = enabled }
  }

  suspend fun setDensity(density: Float) {
    dataStore.edit { prefs -> prefs[Keys.DENSITY] = density.coerceIn(0.4f, 1.5f) }
  }

  suspend fun setSpeed(speed: Float) {
    dataStore.edit { prefs -> prefs[Keys.SPEED] = speed.coerceIn(0.4f, 1.8f) }
  }

  suspend fun setShowClockInScreensaver(enabled: Boolean) {
    dataStore.edit { prefs -> prefs[Keys.SHOW_CLOCK_SCREENSAVER] = enabled }
  }

  suspend fun setLanguageCode(code: String) {
    val sanitized = if (code == "en") "en" else "vi"
    dataStore.edit { prefs -> prefs[Keys.LANGUAGE_CODE] = sanitized }
  }

  private inline fun <reified T : Enum<T>> enumOrDefault(raw: String?, fallback: T): T {
    if (raw == null) return fallback
    return enumValues<T>().firstOrNull { it.name == raw } ?: fallback
  }
}
