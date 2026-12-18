package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.model.ColorPalettePreset
import com.example.model.WallpaperConfig
import com.example.model.WallpaperMode
import com.example.model.SceneType
import com.example.model.WeatherCondition
import com.example.model.WeatherSnapshot
import com.example.model.WeatherSourceMode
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
    val PALETTE = stringPreferencesKey("palette")
    val DENSITY = floatPreferencesKey("density")
    val SPEED = floatPreferencesKey("speed")
    val WEATHER_SOURCE = stringPreferencesKey("weather_source")
    val MANUAL_WEATHER = stringPreferencesKey("manual_weather")
    val LIVE_WEATHER_OVERLAY = booleanPreferencesKey("live_weather_overlay")
    val TOUCH_WEATHER_REVEAL = booleanPreferencesKey("touch_weather_reveal")
    val SHOW_CLOCK_SCREENSAVER = booleanPreferencesKey("show_clock_screensaver")
    val SELECTED_CITY_KEY = stringPreferencesKey("selected_city_key")
    val LANGUAGE_CODE = stringPreferencesKey("language_code")

    val WEATHER_CONDITION = stringPreferencesKey("weather_condition")
    val WEATHER_TEMP_C = doublePreferencesKey("weather_temp_c")
    val WEATHER_HUMIDITY = intPreferencesKey("weather_humidity")
    val WEATHER_PRECIP_MM = doublePreferencesKey("weather_precip_mm")
    val WEATHER_WIND_KMH = doublePreferencesKey("weather_wind_kmh")
    val WEATHER_LOCATION = stringPreferencesKey("weather_location")
    val WEATHER_IS_SIMULATED = booleanPreferencesKey("weather_is_simulated")
    val WEATHER_UPDATED_AT = longPreferencesKey("weather_updated_at")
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
      val scene = enumOrDefault(prefs[Keys.SCENE], SceneType.KOI_POND)
      val mode = enumOrDefault(prefs[Keys.MODE], scene.mode)
      WallpaperConfig(
        mode = mode,
        scene = scene,
        palette = enumOrDefault(prefs[Keys.PALETTE], ColorPalettePreset.EMERALD_ABYSS),
        density = (prefs[Keys.DENSITY] ?: 1.0f).coerceIn(0.4f, 1.5f),
        speed = (prefs[Keys.SPEED] ?: 1.0f).coerceIn(0.4f, 1.8f),
        weatherSource = enumOrDefault(prefs[Keys.WEATHER_SOURCE], WeatherSourceMode.AUTO_LIVE),
        manualWeather = enumOrDefault(prefs[Keys.MANUAL_WEATHER], WeatherCondition.LIGHT_RAIN),
        liveWeatherOverlayEnabled = prefs[Keys.LIVE_WEATHER_OVERLAY] ?: true,
        touchWeatherRevealEnabled = prefs[Keys.TOUCH_WEATHER_REVEAL] ?: true,
        showClockInScreensaver = prefs[Keys.SHOW_CLOCK_SCREENSAVER] ?: true,
        selectedCityKey = prefs[Keys.SELECTED_CITY_KEY] ?: "hanoi",
        languageCode = prefs[Keys.LANGUAGE_CODE]?.takeIf { it == "vi" || it == "en" } ?: "vi",
      )
    }

  val weatherFlow: Flow<WeatherSnapshot> =
    safePreferences.map { prefs ->
      WeatherSnapshot(
        condition = enumOrDefault(prefs[Keys.WEATHER_CONDITION], WeatherCondition.LIGHT_RAIN),
        temperatureC = prefs[Keys.WEATHER_TEMP_C] ?: 24.0,
        humidityPercent = prefs[Keys.WEATHER_HUMIDITY] ?: 84,
        precipitationMm = prefs[Keys.WEATHER_PRECIP_MM] ?: 1.2,
        windSpeedKmh = prefs[Keys.WEATHER_WIND_KMH] ?: 11.0,
        locationName = prefs[Keys.WEATHER_LOCATION] ?: "Hà Nội",
        isSimulated = prefs[Keys.WEATHER_IS_SIMULATED] ?: true,
        updatedAtMillis = prefs[Keys.WEATHER_UPDATED_AT] ?: 0L,
      )
    }

  suspend fun selectScene(scene: SceneType) {
    dataStore.edit { prefs ->
      prefs[Keys.MODE] = scene.mode.name
      prefs[Keys.SCENE] = scene.name
    }
  }

  suspend fun selectPalette(palette: ColorPalettePreset) {
    dataStore.edit { prefs -> prefs[Keys.PALETTE] = palette.name }
  }

  suspend fun setDensity(density: Float) {
    dataStore.edit { prefs -> prefs[Keys.DENSITY] = density.coerceIn(0.4f, 1.5f) }
  }

  suspend fun setSpeed(speed: Float) {
    dataStore.edit { prefs -> prefs[Keys.SPEED] = speed.coerceIn(0.4f, 1.8f) }
  }

  suspend fun setWeatherSource(source: WeatherSourceMode) {
    dataStore.edit { prefs -> prefs[Keys.WEATHER_SOURCE] = source.name }
  }

  suspend fun setManualWeather(condition: WeatherCondition) {
    dataStore.edit { prefs ->
      prefs[Keys.WEATHER_SOURCE] = WeatherSourceMode.MANUAL_SIMULATION.name
      prefs[Keys.MANUAL_WEATHER] = condition.name
    }
  }

  suspend fun setLiveWeatherOverlayEnabled(enabled: Boolean) {
    dataStore.edit { prefs -> prefs[Keys.LIVE_WEATHER_OVERLAY] = enabled }
  }

  suspend fun setTouchWeatherRevealEnabled(enabled: Boolean) {
    dataStore.edit { prefs -> prefs[Keys.TOUCH_WEATHER_REVEAL] = enabled }
  }

  suspend fun setShowClockInScreensaver(enabled: Boolean) {
    dataStore.edit { prefs -> prefs[Keys.SHOW_CLOCK_SCREENSAVER] = enabled }
  }

  suspend fun setSelectedCityKey(cityKey: String) {
    dataStore.edit { prefs -> prefs[Keys.SELECTED_CITY_KEY] = cityKey }
  }

  suspend fun setLanguageCode(code: String) {
    val sanitized = if (code == "en") "en" else "vi"
    dataStore.edit { prefs -> prefs[Keys.LANGUAGE_CODE] = sanitized }
  }

  suspend fun saveWeatherSnapshot(snapshot: WeatherSnapshot) {
    dataStore.edit { prefs ->
      prefs[Keys.WEATHER_CONDITION] = snapshot.condition.name
      prefs[Keys.WEATHER_TEMP_C] = snapshot.temperatureC
      prefs[Keys.WEATHER_HUMIDITY] = snapshot.humidityPercent
      prefs[Keys.WEATHER_PRECIP_MM] = snapshot.precipitationMm
      prefs[Keys.WEATHER_WIND_KMH] = snapshot.windSpeedKmh
      prefs[Keys.WEATHER_LOCATION] = snapshot.locationName
      prefs[Keys.WEATHER_IS_SIMULATED] = snapshot.isSimulated
      prefs[Keys.WEATHER_UPDATED_AT] = snapshot.updatedAtMillis
    }
  }

  private inline fun <reified T : Enum<T>> enumOrDefault(raw: String?, fallback: T): T {
    if (raw == null) return fallback
    return enumValues<T>().firstOrNull { it.name == raw } ?: fallback
  }
}
