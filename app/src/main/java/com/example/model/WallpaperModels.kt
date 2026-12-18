package com.example.model

enum class WallpaperMode {
  LIVING_WORLD, // Mode 2 (Main): Koi, Sky Flock, Rainy Stroll
  AMBIENT_FLOW, // Mode 1: Water Ripples, Particle Field, Aurora Gradient
}

enum class SceneType(val mode: WallpaperMode) {
  // Mode 2 (Main - Living World)
  KOI_POND(WallpaperMode.LIVING_WORLD),
  SKY_FLOCK(WallpaperMode.LIVING_WORLD),
  RAINY_STROLL(WallpaperMode.LIVING_WORLD),

  // Mode 1 (Ambient Flow)
  WATER_RIPPLE(WallpaperMode.AMBIENT_FLOW),
  PARTICLE_FIELD(WallpaperMode.AMBIENT_FLOW),
  AURORA_GRADIENT(WallpaperMode.AMBIENT_FLOW),
}

enum class ColorPalettePreset(
  val bgTopHex: Long,
  val bgBottomHex: Long,
  val primaryHex: Long,
  val secondaryHex: Long,
  val accentHex: Long,
) {
  EMERALD_ABYSS(
    bgTopHex = 0xFF071310,
    bgBottomHex = 0xFF040907,
    primaryHex = 0xFF27D884,
    secondaryHex = 0xFF3FD8EE,
    accentHex = 0xFFA6F7D0,
  ),
  TWILIGHT_SAKURA(
    bgTopHex = 0xFF100E1E,
    bgBottomHex = 0xFF070710,
    primaryHex = 0xFFF48FB1,
    secondaryHex = 0xFF7C8CFF,
    accentHex = 0xFFFFD180,
  ),
  SUNSET_AMBER(
    bgTopHex = 0xFF0D181A,
    bgBottomHex = 0xFF180D0A,
    primaryHex = 0xFFFFB74D,
    secondaryHex = 0xFF4DD0E1,
    accentHex = 0xFFFF8A65,
  ),
  OCEAN_BIOLUME(
    bgTopHex = 0xFF051324,
    bgBottomHex = 0xFF030812,
    primaryHex = 0xFF38BDF8,
    secondaryHex = 0xFF34D399,
    accentHex = 0xFFE0F2FE,
  ),
}

enum class WeatherCondition(val isRaining: Boolean, val rainIntensity: Float) {
  CLEAR(isRaining = false, rainIntensity = 0f),
  CLOUDY(isRaining = false, rainIntensity = 0f),
  LIGHT_RAIN(isRaining = true, rainIntensity = 0.4f),
  HEAVY_RAIN(isRaining = true, rainIntensity = 0.85f),
  THUNDERSTORM(isRaining = true, rainIntensity = 1.0f),
}

enum class WeatherSourceMode {
  AUTO_LIVE,
  MANUAL_SIMULATION,
}

data class CityCoordinate(
  val key: String,
  val nameVi: String,
  val nameEn: String,
  val latitude: Double,
  val longitude: Double,
)

val PRESET_CITIES =
  listOf(
    CityCoordinate("hanoi", "Hà Nội", "Hanoi", 21.0285, 105.8542),
    CityCoordinate("hcmc", "TP. Hồ Chí Minh", "Ho Chi Minh City", 10.8231, 106.6297),
    CityCoordinate("danang", "Đà Nẵng", "Da Nang", 16.0544, 108.2022),
    CityCoordinate("tokyo", "Tokyo", "Tokyo", 35.6762, 139.6503),
    CityCoordinate("london", "London", "London", 51.5072, -0.1276),
    CityCoordinate("seattle", "Seattle", "Seattle", 47.6062, -122.3321),
  )

data class WeatherSnapshot(
  val condition: WeatherCondition = WeatherCondition.LIGHT_RAIN,
  val temperatureC: Double = 24.0,
  val humidityPercent: Int = 84,
  val precipitationMm: Double = 1.4,
  val windSpeedKmh: Double = 11.0,
  val locationName: String = "Hà Nội",
  val isSimulated: Boolean = true,
  val updatedAtMillis: Long = 0L,
) {
  val isRaining: Boolean
    get() = condition.isRaining
}

data class WallpaperConfig(
  val mode: WallpaperMode = WallpaperMode.LIVING_WORLD,
  val scene: SceneType = SceneType.KOI_POND,
  val palette: ColorPalettePreset = ColorPalettePreset.EMERALD_ABYSS,
  val density: Float = 1.0f,
  val speed: Float = 1.0f,
  val weatherSource: WeatherSourceMode = WeatherSourceMode.AUTO_LIVE,
  val manualWeather: WeatherCondition = WeatherCondition.LIGHT_RAIN,
  val liveWeatherOverlayEnabled: Boolean = true,
  val touchWeatherRevealEnabled: Boolean = true,
  val showClockInScreensaver: Boolean = true,
  val selectedCityKey: String = "hanoi",
  val languageCode: String = "vi",
)
