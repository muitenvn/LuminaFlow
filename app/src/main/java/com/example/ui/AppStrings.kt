package com.example.ui

import com.example.model.ColorPalettePreset
import com.example.model.SceneType
import com.example.model.WeatherCondition

data class AppStrings(
  val appName: String,
  val navLiving: String,
  val navAmbient: String,
  val navWeather: String,
  val navSetup: String,
  val mode2Header: String,
  val mode2Subtitle: String,
  val mode1Header: String,
  val mode1Subtitle: String,
  val weatherHeader: String,
  val weatherSubtitle: String,
  val setupHeader: String,
  val setupSubtitle: String,
  val tapPreviewHint: String,
  val fullscreenPreview: String,
  val closeFullscreen: String,
  val applyLiveWallpaper: String,
  val applyScreensaver: String,
  val testScreensaverClock: String,
  val paletteTitle: String,
  val activeBadge: String,
  val isRainingYes: String,
  val isRainingNo: String,
  val weatherSourceTitle: String,
  val sourceLive: String,
  val sourceSimulation: String,
  val useDeviceLocation: String,
  val refreshWeatherNow: String,
  val citySelectTitle: String,
  val simulationTitle: String,
  val weatherOverlayToggle: String,
  val weatherOverlayDesc: String,
  val touchWeatherToggle: String,
  val touchWeatherDesc: String,
  val densityLabel: String,
  val speedLabel: String,
  val screensaverClockToggle: String,
  val screensaverClockDesc: String,
  val languageTitle: String,
  val liveWallpaperGuide: String,
  val screensaverGuide: String,
  val humidityLabel: String,
  val windLabel: String,
  val rainAmountLabel: String,
  val simulatedTag: String,
  val liveTag: String,
  val wallpaperIntentFallback: String,
  val screensaverIntentFallback: String,
  val locationDeniedHint: String,
) {
  fun sceneTitle(scene: SceneType): String =
    when (scene) {
      SceneType.KOI_POND -> if (isEn) "Koi Pond" else "Hồ Cá Koi"
      SceneType.SKY_FLOCK -> if (isEn) "Sky Flock & Butterflies" else "Đàn Chim & Bướm"
      SceneType.RAINY_STROLL -> if (isEn) "Rainy Stroll" else "Phố Mưa & Dạo Bước"
      SceneType.WATER_RIPPLE -> if (isEn) "Water Ripples" else "Sóng Nước Tương Tác"
      SceneType.PARTICLE_FIELD -> if (isEn) "Luminous Particles" else "Hạt Sáng Tương Tác"
      SceneType.AURORA_GRADIENT -> if (isEn) "Aurora Gradient" else "Gradient Cực Quang"
    }

  fun sceneDesc(scene: SceneType): String =
    when (scene) {
      SceneType.KOI_POND ->
        if (isEn) "Swimming koi, drifting lotus pads, touch & rain ripples"
        else "Đàn cá Koi bơi uốn lượn, lá sen, gợn sóng khi chạm & mưa rơi"
      SceneType.SKY_FLOCK ->
        if (isEn) "Gliding birds and glowing butterflies over swaying hills"
        else "Chim bay & bướm lượn trên đồi gió, tán xạ theo cử chỉ chạm"
      SceneType.RAINY_STROLL ->
        if (isEn) "Walking silhouettes who open umbrellas when it rains"
        else "Người dạo bước dưới ánh đèn phố, tự bung ô khi trời đổ mưa"
      SceneType.WATER_RIPPLE ->
        if (isEn) "Layered ocean waves with responsive touch ripple physics"
        else "Sóng đa tầng chuyển động mượt và vòng sóng vật lý khi chạm"
      SceneType.PARTICLE_FIELD ->
        if (isEn) "Bioluminescent particles swirling softly around your finger"
        else "Hạt ánh sáng kết nối chòm sao, xoáy theo điểm chạm"
      SceneType.AURORA_GRADIENT ->
        if (isEn) "Silky fluid mesh gradients drifting smoothly at 60fps"
        else "Dải màu cực quang và gradient lụa lỏng chuyển động mượt mà"
    }

  fun paletteName(p: ColorPalettePreset): String =
    when (p) {
      ColorPalettePreset.EMERALD_ABYSS -> if (isEn) "Emerald Abyss" else "Ngọc Lục Bảo"
      ColorPalettePreset.TWILIGHT_SAKURA -> if (isEn) "Twilight Sakura" else "Anh Đào Đêm"
      ColorPalettePreset.SUNSET_AMBER -> if (isEn) "Amber Glow" else "Hổ Phách Ấm"
      ColorPalettePreset.OCEAN_BIOLUME -> if (isEn) "Ocean Biolume" else "Đại Dương Xanh"
    }

  fun weatherName(w: WeatherCondition): String =
    when (w) {
      WeatherCondition.CLEAR -> if (isEn) "Clear Sky" else "Trời quang"
      WeatherCondition.CLOUDY -> if (isEn) "Cloudy" else "Nhiều mây"
      WeatherCondition.LIGHT_RAIN -> if (isEn) "Light Rain" else "Mưa nhẹ"
      WeatherCondition.HEAVY_RAIN -> if (isEn) "Heavy Rain" else "Mưa rào"
      WeatherCondition.THUNDERSTORM -> if (isEn) "Thunderstorm" else "Giông bão"
    }

  private val isEn: Boolean
    get() = navLiving == "Living"
}

fun stringsFor(languageCode: String): AppStrings {
  return if (languageCode == "en") {
    AppStrings(
      appName = "LuminaFlow",
      navLiving = "Living",
      navAmbient = "Effects",
      navWeather = "Weather",
      navSetup = "Apply",
      mode2Header = "Living World",
      mode2Subtitle = "Main mode • Procedural creatures, walkers & weather reactions",
      mode1Header = "Ambient Flow",
      mode1Subtitle = "Procedural ripples, particles & fluid gradients (zero video)",
      weatherHeader = "Live Weather & Touch",
      weatherSubtitle = "Check if it's raining by touching the screen, with real-time rain effects",
      setupHeader = "Wallpaper & Screensaver",
      setupSubtitle = "Apply as interactive Home/Lock wallpaper or Android Screensaver",
      tapPreviewHint = "Tap or drag canvas to test ripples & weather check",
      fullscreenPreview = "Fullscreen",
      closeFullscreen = "Close",
      applyLiveWallpaper = "Set as Live Wallpaper",
      applyScreensaver = "Open Screensaver Settings",
      testScreensaverClock = "Preview with Screensaver Clock",
      paletteTitle = "Color Palette",
      activeBadge = "Active",
      isRainingYes = "Raining right now",
      isRainingNo = "Not raining right now",
      weatherSourceTitle = "Weather Source",
      sourceLive = "Live (Open-Meteo)",
      sourceSimulation = "Manual Simulation",
      useDeviceLocation = "Sync Coarse Location",
      refreshWeatherNow = "Refresh",
      citySelectTitle = "Quick City Sync",
      simulationTitle = "Simulate Weather Immediately",
      weatherOverlayToggle = "Live Rain & Sky Effects",
      weatherOverlayDesc = "Draw rain streaks, puddle splashes, and umbrellas on the scene",
      touchWeatherToggle = "Show Rain Status on Touch",
      touchWeatherDesc = "Reveal whether it's raining right where you tap the screen",
      densityLabel = "Element Density",
      speedLabel = "Motion Speed",
      screensaverClockToggle = "Minimal Clock in Screensaver",
      screensaverClockDesc = "Show clean time and date when running as Android Screensaver",
      languageTitle = "Language",
      liveWallpaperGuide = "Opens Android Live Wallpaper preview so you can apply to Home or Home & Lock screen.",
      screensaverGuide = "Opens Android Screensaver settings. Select 'LuminaFlow Screensaver' and enable it while charging or docked.",
      humidityLabel = "Humidity",
      windLabel = "Wind",
      rainAmountLabel = "Rain",
      simulatedTag = "Simulated",
      liveTag = "Live",
      wallpaperIntentFallback = "Live Wallpaper picker is unavailable on this device/emulator.",
      screensaverIntentFallback = "Screensaver settings could not be opened on this device.",
      locationDeniedHint = "Location permission denied. Using selected city weather instead.",
    )
  } else {
    AppStrings(
      appName = "LuminaFlow",
      navLiving = "Sinh vật",
      navAmbient = "Hiệu ứng",
      navWeather = "Thời tiết",
      navSetup = "Cài đặt",
      mode2Header = "Thế Giới Sống Động",
      mode2Subtitle = "Chế độ chính • Động vật, người dạo bước & phản ứng thời tiết",
      mode1Header = "Hiệu Ứng Thuần Tuý",
      mode1Subtitle = "Đồ hoạ thời gian thực không dùng video • Sóng nước, hạt sáng & gradient",
      weatherHeader = "Thời Tiết & Chạm Kiểm Tra",
      weatherSubtitle = "Chạm vào màn hình để thấy ngay trời có mưa không và hiệu ứng mưa rơi trực tiếp",
      setupHeader = "Hình Nền & Màn Hình Chờ",
      setupSubtitle = "Áp dụng làm hình nền động hoặc màn hình chờ tương tác của Android",
      tapPreviewHint = "Chạm hoặc vuốt để thử sóng nước & xem trời mưa",
      fullscreenPreview = "Toàn màn hình",
      closeFullscreen = "Đóng",
      applyLiveWallpaper = "Đặt làm Hình nền động",
      applyScreensaver = "Cài đặt Màn hình chờ",
      testScreensaverClock = "Thử giao diện Màn hình chờ",
      paletteTitle = "Bảng màu chủ đạo",
      activeBadge = "Đang chọn",
      isRainingYes = "Trời đang có mưa",
      isRainingNo = "Trời hiện không mưa",
      weatherSourceTitle = "Nguồn dữ liệu thời tiết",
      sourceLive = "Thực tế (Open-Meteo)",
      sourceSimulation = "Mô phỏng thử ngay",
      useDeviceLocation = "Cập nhật theo vị trí",
      refreshWeatherNow = "Làm mới",
      citySelectTitle = "Chọn nhanh thành phố",
      simulationTitle = "Thử ngay các trạng thái thời tiết",
      weatherOverlayToggle = "Hiệu ứng mưa rơi trực tiếp",
      weatherOverlayDesc = "Hiển thị mưa rơi, gợn nước mặt hồ, sấm chớp & tự bung ô",
      touchWeatherToggle = "Hiện trạng thái mưa khi chạm",
      touchWeatherDesc = "Chạm vào màn hình nền để biết ngay trời có mưa không",
      densityLabel = "Mật độ chi tiết",
      speedLabel = "Tốc độ chuyển động",
      screensaverClockToggle = "Hiện đồng hồ trên Màn hình chờ",
      screensaverClockDesc = "Hiển thị giờ và ngày tối giản khi chạy ở chế độ màn hình chờ",
      languageTitle = "Ngôn ngữ",
      liveWallpaperGuide = "Mở màn hình xem trước Hình nền động của Android để áp dụng cho Màn hình chính hoặc cả Màn hình khoá.",
      screensaverGuide = "Mở cài đặt Màn hình chờ hệ thống. Hãy chọn 'LuminaFlow Màn hình chờ' và bật kích hoạt khi sạc/gắn đế.",
      humidityLabel = "Độ ẩm",
      windLabel = "Gió",
      rainAmountLabel = "Lượng mưa",
      simulatedTag = "Mô phỏng",
      liveTag = "Thực tế",
      wallpaperIntentFallback = "Thiết bị hoặc trình giả lập hiện không hỗ trợ trình chọn Hình nền động.",
      screensaverIntentFallback = "Không thể mở mục cài đặt Màn hình chờ trên thiết bị này.",
      locationDeniedHint = "Chưa cấp quyền vị trí gần đúng. Đang dùng dữ liệu của thành phố đã chọn.",
    )
  }
}
