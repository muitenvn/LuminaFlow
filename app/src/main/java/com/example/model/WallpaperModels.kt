package com.example.model

enum class WallpaperMode {
  LIVING_WORLD, // Mode 2 (Main): Koi Pond, Sky Flock, Evening Stroll
  AMBIENT_FLOW, // Mode 1: Water Ripples, Particle Field, Aurora Gradient
}

enum class SceneType(val mode: WallpaperMode) {
  // Mode 2 (Main - Living World)
  KOI_POND(WallpaperMode.LIVING_WORLD),
  SKY_FLOCK(WallpaperMode.LIVING_WORLD),
  EVENING_STROLL(WallpaperMode.LIVING_WORLD),
  SEASONAL_EVENT(WallpaperMode.LIVING_WORLD),

  // Mode 1 (Ambient Flow)
  WATER_RIPPLE(WallpaperMode.AMBIENT_FLOW),
  PARTICLE_FIELD(WallpaperMode.AMBIENT_FLOW),
  AURORA_GRADIENT(WallpaperMode.AMBIENT_FLOW),
}

enum class SeasonalEvent(val isLightBackground: Boolean) {
  WINTER_CHRISTMAS(isLightBackground = true),
  TET_NEW_YEAR(isLightBackground = true),
  MID_AUTUMN(isLightBackground = false),
  HALLOWEEN(isLightBackground = false),
  SUMMER_BEACH(isLightBackground = true),
}

enum class TouchInteractionStyle {
  RIPPLE_BLOOM,
  AURORA_RIBBON,
  STARDUST_ATTRACTOR,
  FLOATING_LANTERN,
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

data class WallpaperConfig(
  val mode: WallpaperMode = WallpaperMode.LIVING_WORLD,
  val scene: SceneType = SceneType.KOI_POND,
  val autoSeasonalEvent: Boolean = true,
  val manualSeasonalEvent: SeasonalEvent = SeasonalEvent.WINTER_CHRISTMAS,
  val palette: ColorPalettePreset = ColorPalettePreset.EMERALD_ABYSS,
  val touchStyle: TouchInteractionStyle = TouchInteractionStyle.AURORA_RIBBON,
  val touchIntensity: Float = 1.0f,
  val swipeTrailEnabled: Boolean = true,
  val density: Float = 1.0f,
  val speed: Float = 1.0f,
  val showClockInScreensaver: Boolean = true,
  val languageCode: String = "vi",
)
