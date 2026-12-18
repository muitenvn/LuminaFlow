package com.example.data

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationManager
import androidx.core.content.ContextCompat
import com.example.model.PRESET_CITIES
import com.example.model.WeatherCondition
import com.example.model.WeatherSnapshot
import java.io.IOException
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject

sealed interface WeatherFetchResult {
  data class Success(val snapshot: WeatherSnapshot) : WeatherFetchResult

  data class Error(val messageVi: String, val messageEn: String) : WeatherFetchResult
}

class WeatherRepository(private val context: Context) {
  private val client =
    OkHttpClient.Builder()
      .connectTimeout(8, TimeUnit.SECONDS)
      .readTimeout(8, TimeUnit.SECONDS)
      .build()

  fun hasCoarseLocationPermission(): Boolean {
    return ContextCompat.checkSelfPermission(
      context,
      Manifest.permission.ACCESS_COARSE_LOCATION,
    ) == PackageManager.PERMISSION_GRANTED
  }

  suspend fun fetchLiveWeather(
    selectedCityKey: String,
    languageCode: String,
    preferDeviceLocation: Boolean,
  ): WeatherFetchResult =
    withContext(Dispatchers.IO) {
      val deviceLoc =
        if (preferDeviceLocation && hasCoarseLocationPermission()) {
          getLastKnownCoarseLocation()
        } else {
          null
        }

      val city = PRESET_CITIES.firstOrNull { it.key == selectedCityKey } ?: PRESET_CITIES.first()
      val lat = deviceLoc?.latitude ?: city.latitude
      val lon = deviceLoc?.longitude ?: city.longitude
      val label =
        if (deviceLoc != null) {
          if (languageCode == "en") "Current Location" else "Vị trí hiện tại"
        } else {
          if (languageCode == "en") city.nameEn else city.nameVi
        }

      val url =
        "https://api.open-meteo.com/v1/forecast" +
          "?latitude=$lat&longitude=$lon" +
          "&current=temperature_2m,relative_humidity_2m,precipitation,rain,weather_code,wind_speed_10m" +
          "&timezone=auto"

      val request = Request.Builder().url(url).get().build()
      try {
        client.newCall(request).execute().use { response ->
          if (!response.isSuccessful) {
            return@withContext WeatherFetchResult.Error(
              messageVi = "Máy chủ thời tiết phản hồi mã ${response.code}",
              messageEn = "Weather server returned HTTP ${response.code}",
            )
          }
          val body = response.body?.string().orEmpty()
          if (body.isBlank()) {
            return@withContext WeatherFetchResult.Error(
              messageVi = "Không nhận được dữ liệu thời tiết",
              messageEn = "Empty response from weather server",
            )
          }
          val root = JSONObject(body)
          val current = root.getJSONObject("current")
          val temp = current.optDouble("temperature_2m", 25.0)
          val humidity = current.optInt("relative_humidity_2m", 75)
          val precipitation = current.optDouble("precipitation", 0.0)
          val rain = current.optDouble("rain", 0.0)
          val weatherCode = current.optInt("weather_code", 0)
          val wind = current.optDouble("wind_speed_10m", 8.0)

          val condition = mapWmoCodeToCondition(weatherCode, rain.coerceAtLeast(precipitation))
          WeatherFetchResult.Success(
            WeatherSnapshot(
              condition = condition,
              temperatureC = temp,
              humidityPercent = humidity,
              precipitationMm = rain.coerceAtLeast(precipitation),
              windSpeedKmh = wind,
              locationName = label,
              isSimulated = false,
              updatedAtMillis = System.currentTimeMillis(),
            )
          )
        }
      } catch (_: IOException) {
        WeatherFetchResult.Error(
          messageVi = "Không có kết nối mạng để cập nhật thời tiết thực tế",
          messageEn = "Network unavailable for live weather sync",
        )
      } catch (_: Exception) {
        WeatherFetchResult.Error(
          messageVi = "Lỗi phân tích dữ liệu thời tiết",
          messageEn = "Failed to parse weather data",
        )
      }
    }

  @SuppressLint("MissingPermission")
  private fun getLastKnownCoarseLocation(): Location? {
    return try {
      val manager = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager ?: return null
      val providers = listOf(LocationManager.NETWORK_PROVIDER, LocationManager.PASSIVE_PROVIDER)
      providers
        .mapNotNull { provider ->
          runCatching { manager.getLastKnownLocation(provider) }.getOrNull()
        }
        .maxByOrNull { it.time }
    } catch (_: SecurityException) {
      null
    }
  }

  private fun mapWmoCodeToCondition(wmoCode: Int, rainMm: Double): WeatherCondition {
    return when (wmoCode) {
      in 95..99 -> WeatherCondition.THUNDERSTORM
      65, 67, 81, 82 -> WeatherCondition.HEAVY_RAIN
      in 51..63, 66, 80 -> WeatherCondition.LIGHT_RAIN
      in 1..3, 45, 48 -> if (rainMm >= 0.2) WeatherCondition.LIGHT_RAIN else WeatherCondition.CLOUDY
      else -> if (rainMm >= 2.0) WeatherCondition.HEAVY_RAIN else if (rainMm >= 0.1) WeatherCondition.LIGHT_RAIN else WeatherCondition.CLEAR
    }
  }
}
