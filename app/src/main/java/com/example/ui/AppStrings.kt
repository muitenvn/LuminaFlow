package com.example.ui

import com.example.model.ColorPalettePreset
import com.example.model.SceneType
import com.example.model.SeasonalEvent
import com.example.model.TouchInteractionStyle

data class AppStrings(
  val appName: String,
  val navLiving: String,
  val navAmbient: String,
  val navTouch: String,
  val navSetup: String,
  val mode2Header: String,
  val mode2Subtitle: String,
  val mode1Header: String,
  val mode1Subtitle: String,
  val touchHeader: String,
  val touchSubtitle: String,
  val touchStyleSectionTitle: String,
  val swipeTrailToggle: String,
  val swipeTrailDesc: String,
  val touchIntensityLabel: String,
  val setupHeader: String,
  val setupSubtitle: String,
  val tapPreviewHint: String,
  val previewPausedHint: String,
  val fullscreenPreview: String,
  val closeFullscreen: String,
  val applyLiveWallpaper: String,
  val applyScreensaver: String,
  val testScreensaverClock: String,
  val paletteTitle: String,
  val activeBadge: String,
  val densityLabel: String,
  val speedLabel: String,
  val screensaverClockToggle: String,
  val screensaverClockDesc: String,
  val languageTitle: String,
  val liveWallpaperGuide: String,
  val screensaverGuide: String,
  val wallpaperIntentFallback: String,
  val screensaverIntentFallback: String,
  val updateSectionTitle: String,
  val updateCheckButton: String,
  val updateChecking: String,
  val updateUpToDate: String,
  val updateNoRelease: String,
  val updateError: String,
  val updateAvailableTitle: String,
  val updateDownloadButton: String,
  val updateLaterButton: String,
  val updateOpenFallback: String,
) {
  fun sceneTitle(scene: SceneType): String =
    when (scene) {
      SceneType.KOI_POND -> if (isEn) "Koi Pond" else "Hồ Cá Koi"
      SceneType.SKY_FLOCK -> if (isEn) "Sky Flock & Butterflies" else "Đàn Chim & Bướm"
      SceneType.EVENING_STROLL -> if (isEn) "Evening Promenade" else "Phố Đêm & Dạo Bước"
      SceneType.SEASONAL_EVENT -> if (isEn) "Seasonal World" else "Thế Giới Theo Mùa"
      SceneType.WATER_RIPPLE -> if (isEn) "Water Ripples" else "Sóng Nước Tương Tác"
      SceneType.PARTICLE_FIELD -> if (isEn) "Luminous Particles" else "Hạt Sáng Tương Tác"
      SceneType.AURORA_GRADIENT -> if (isEn) "Aurora Gradient" else "Gradient Cực Quang"
    }

  fun sceneDesc(scene: SceneType): String =
    when (scene) {
      SceneType.KOI_POND ->
        if (isEn) "Layered pond caustics, smooth koi wakes & interactive water ripples"
        else "Đáy hồ sỏi khúc xạ ánh sáng, cá Koi bơi tạo gợn sóng liên tục"
      SceneType.SKY_FLOCK ->
        if (isEn) "Depth-layered gliding birds, glowing butterflies & sparkling trails"
        else "Chim bay nhiều tầng sâu, bướm phát sáng & đàn lượn theo cử chỉ chạm"
      SceneType.EVENING_STROLL ->
        if (isEn) "Detailed 2.5D coat walkers holding 3D rotating lanterns on wet stone"
        else "Người dạo phố 2.5D áo khoác chi tiết, đèn lồng xoay 3D & phản chiếu mặt đường"
      SceneType.SEASONAL_EVENT ->
        if (isEn) "3D blocky characters & story cycles across Winter, Tet, Mid-Autumn, Halloween & Summer"
        else "Nhân vật khối 3D chi tiết cao • Chuỗi hoạt động thư giãn cho cả 5 mùa lễ"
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

  fun touchStyleTitle(style: TouchInteractionStyle): String =
    when (style) {
      TouchInteractionStyle.AURORA_RIBBON ->
        if (isEn) "Aurora Swipe Ribbons" else "Dải Lụa Cực Quang"
      TouchInteractionStyle.RIPPLE_BLOOM ->
        if (isEn) "Ripple & Spark Bloom" else "Sóng Nước & Tia Sáng"
      TouchInteractionStyle.STARDUST_ATTRACTOR ->
        if (isEn) "Magnetic Stardust Swirl" else "Từ Trường Hút Sinh Vật"
      TouchInteractionStyle.FLOATING_LANTERN ->
        if (isEn) "Floating Sky Lanterns" else "Thả Đèn Trời & Đom Đóm"
    }

  fun touchStyleDesc(style: TouchInteractionStyle): String =
    when (style) {
      TouchInteractionStyle.AURORA_RIBBON ->
        if (isEn) "Swipe to weave luminous aurora silk ribbons with glowing sparks"
        else "Vuốt màn hình để vẽ dải lụa cực quang phát sáng kèm tia bụi sao"
      TouchInteractionStyle.RIPPLE_BLOOM ->
        if (isEn) "Tap or swipe to burst concentric water rings and radiant sparks"
        else "Chạm hoặc vuốt để tạo vòng sóng nước lan toả cùng tia sáng bung nở"
      TouchInteractionStyle.STARDUST_ATTRACTOR ->
        if (isEn) "Hold or drag to gently draw koi, butterflies & stardust toward your finger"
        else "Giữ hoặc kéo ngón tay để đàn cá, bướm và hạt sao quy tụ xoay quanh"
      TouchInteractionStyle.FLOATING_LANTERN ->
        if (isEn) "Tap or swipe to release warm glowing lanterns drifting upward"
        else "Chạm hoặc vuốt để thả những chiếc đèn lồng phát sáng bay nhẹ lên cao"
    }

  fun paletteName(p: ColorPalettePreset): String =
    when (p) {
      ColorPalettePreset.EMERALD_ABYSS -> if (isEn) "Emerald Abyss" else "Ngọc Lục Bảo"
      ColorPalettePreset.TWILIGHT_SAKURA -> if (isEn) "Twilight Sakura" else "Anh Đào Đêm"
      ColorPalettePreset.SUNSET_AMBER -> if (isEn) "Amber Glow" else "Hổ Phách Ấm"
      ColorPalettePreset.OCEAN_BIOLUME -> if (isEn) "Ocean Biolume" else "Đại Dương Xanh"
    }

  val autoSeasonalChip: String
    get() = if (isEn) "Auto" else "Tự động"

  fun seasonalEventTitle(event: SeasonalEvent): String =
    when (event) {
      SeasonalEvent.WINTER_CHRISTMAS -> if (isEn) "Christmas" else "Giáng sinh"
      SeasonalEvent.TET_NEW_YEAR -> if (isEn) "Tet" else "Tết"
      SeasonalEvent.MID_AUTUMN -> if (isEn) "Mid-Autumn" else "Trung thu"
      SeasonalEvent.HALLOWEEN -> "Halloween"
      SeasonalEvent.SUMMER_BEACH -> if (isEn) "Summer" else "Mùa hè"
    }

  fun seasonalEventLongTitle(event: SeasonalEvent): String =
    when (event) {
      SeasonalEvent.WINTER_CHRISTMAS ->
        if (isEn) "Christmas & Winter" else "Giáng sinh & Mùa đông"
      SeasonalEvent.TET_NEW_YEAR ->
        if (isEn) "Tet Lunar New Year" else "Tết Nguyên Đán"
      SeasonalEvent.MID_AUTUMN ->
        if (isEn) "Mid-Autumn Festival" else "Tết Trung thu"
      SeasonalEvent.HALLOWEEN -> "Halloween"
      SeasonalEvent.SUMMER_BEACH ->
        if (isEn) "Summer Beach" else "Mùa hè bãi biển"
    }

  fun seasonalAutoSubtitle(event: SeasonalEvent): String =
    if (isEn) "Auto by device date: ${seasonalEventLongTitle(event)}"
    else "Tự động theo ngày máy: ${seasonalEventLongTitle(event)}"

  fun seasonalManualSubtitle(event: SeasonalEvent): String =
    if (isEn) "Manual pick: ${seasonalEventLongTitle(event)}"
    else "Đang chọn tay: ${seasonalEventLongTitle(event)}"

  fun updateCurrentVersion(version: String): String =
    if (isEn) "Current version: $version" else "Phiên bản hiện tại: $version"

  fun updateAvailableShort(version: String): String =
    if (isEn) "New version $version is available" else "Đã có bản mới $version"

  fun updateAvailableBody(currentVersion: String, latestVersion: String): String =
    if (isEn) "A newer version ($latestVersion) is ready to download. You are currently on $currentVersion."
    else "Đã có phiên bản mới ($latestVersion) để tải về. Bạn đang dùng $currentVersion."

  private val isEn: Boolean
    get() = navLiving == "Living"
}

fun stringsFor(languageCode: String): AppStrings {
  return if (languageCode == "en") {
    AppStrings(
      appName = "LuminaFlow",
      navLiving = "Living",
      navAmbient = "Effects",
      navTouch = "Touch",
      navSetup = "Apply",
      mode2Header = "Living World",
      mode2Subtitle = "Main mode • Procedural creatures & 2.5D evening promenade",
      mode1Header = "Ambient Flow",
      mode1Subtitle = "Procedural ripples, particles & fluid gradients (zero video)",
      touchHeader = "Touch & Swipe Magic",
      touchSubtitle = "Customize interactive gestures when tapping or swiping your wallpaper",
      touchStyleSectionTitle = "Gesture Effect Style",
      swipeTrailToggle = "Luminous Swipe Ribbon",
      swipeTrailDesc = "Draw a glowing light ribbon following your finger as you swipe",
      touchIntensityLabel = "Reaction Intensity",
      setupHeader = "Wallpaper & Screensaver",
      setupSubtitle = "Apply as interactive Home/Lock wallpaper or Android Screensaver",
      tapPreviewHint = "Tap or swipe canvas to try the active gesture magic",
      previewPausedHint = "Auto-paused while idle • Tap to resume",
      fullscreenPreview = "Fullscreen",
      closeFullscreen = "Close",
      applyLiveWallpaper = "Set as Live Wallpaper",
      applyScreensaver = "Open Screensaver Settings",
      testScreensaverClock = "Preview with Screensaver Clock",
      paletteTitle = "Color Palette",
      activeBadge = "Active",
      densityLabel = "Element Density",
      speedLabel = "Motion Speed",
      screensaverClockToggle = "Minimal Clock in Screensaver",
      screensaverClockDesc = "Show clean time and date when running as Android Screensaver",
      languageTitle = "Language",
      liveWallpaperGuide =
        "Opens Android Live Wallpaper preview so you can apply to Home or Home & Lock screen.",
      screensaverGuide =
        "Opens Android Screensaver settings. Select 'LuminaFlow Screensaver' and enable it while charging or docked.",
      wallpaperIntentFallback = "Live Wallpaper picker is unavailable on this device/emulator.",
      screensaverIntentFallback = "Screensaver settings could not be opened on this device.",
      updateSectionTitle = "App Updates",
      updateCheckButton = "Check for updates",
      updateChecking = "Checking for updates...",
      updateUpToDate = "You are on the latest version",
      updateNoRelease = "No published releases found yet",
      updateError = "Could not check updates. Please check your connection.",
      updateAvailableTitle = "Update available",
      updateDownloadButton = "Download",
      updateLaterButton = "Later",
      updateOpenFallback = "Could not open browser for download link.",
    )
  } else {
    AppStrings(
      appName = "LuminaFlow",
      navLiving = "Sinh vật",
      navAmbient = "Hiệu ứng",
      navTouch = "Tương tác",
      navSetup = "Cài đặt",
      mode2Header = "Thế Giới Sống Động",
      mode2Subtitle = "Chế độ chính • Động vật, hồ nước & phố đi bộ 2.5D",
      mode1Header = "Hiệu Ứng Thuần Tuý",
      mode1Subtitle = "Đồ hoạ thời gian thực không dùng video • Sóng nước, hạt sáng & gradient",
      touchHeader = "Phép Thuật Chạm & Vuốt",
      touchSubtitle = "Tuỳ biến hiệu ứng phản hồi khi bạn chạm giữ hoặc vuốt trên màn hình",
      touchStyleSectionTitle = "Kiểu tương tác chính",
      swipeTrailToggle = "Vệt lụa sáng khi vuốt",
      swipeTrailDesc = "Vẽ dải ánh sáng mượt bám theo đường vuốt ngón tay của bạn",
      touchIntensityLabel = "Cường độ phản hồi chạm",
      setupHeader = "Hình Nền & Màn Hình Chờ",
      setupSubtitle = "Áp dụng làm hình nền động hoặc màn hình chờ tương tác của Android",
      tapPreviewHint = "Chạm hoặc vuốt trực tiếp để thử hiệu ứng tương tác",
      previewPausedHint = "Tạm dừng giảm lag • Chạm để chạy tiếp",
      fullscreenPreview = "Toàn màn hình",
      closeFullscreen = "Đóng",
      applyLiveWallpaper = "Đặt làm Hình nền động",
      applyScreensaver = "Cài đặt Màn hình chờ",
      testScreensaverClock = "Thử giao diện Màn hình chờ",
      paletteTitle = "Bảng màu chủ đạo",
      activeBadge = "Đang chọn",
      densityLabel = "Mật độ chi tiết",
      speedLabel = "Tốc độ chuyển động",
      screensaverClockToggle = "Hiện đồng hồ trên Màn hình chờ",
      screensaverClockDesc = "Hiển thị giờ và ngày tối giản khi chạy ở chế độ màn hình chờ",
      languageTitle = "Ngôn ngữ",
      liveWallpaperGuide =
        "Mở màn hình xem trước Hình nền động của Android để áp dụng cho Màn hình chính hoặc cả Màn hình khoá.",
      screensaverGuide =
        "Mở cài đặt Màn hình chờ hệ thống. Hãy chọn 'LuminaFlow Màn hình chờ' và bật kích hoạt khi sạc/gắn đế.",
      wallpaperIntentFallback =
        "Thiết bị hoặc trình giả lập hiện không hỗ trợ trình chọn Hình nền động.",
      screensaverIntentFallback =
        "Không thể mở mục cài đặt Màn hình chờ trên thiết bị này.",
      updateSectionTitle = "Cập nhật ứng dụng",
      updateCheckButton = "Kiểm tra cập nhật",
      updateChecking = "Đang kiểm tra cập nhật...",
      updateUpToDate = "Bạn đang dùng phiên bản mới nhất",
      updateNoRelease = "Chưa có bản phát hành nào trên GitHub",
      updateError = "Không kiểm tra được cập nhật. Hãy kiểm tra kết nối mạng.",
      updateAvailableTitle = "Có bản cập nhật mới",
      updateDownloadButton = "Tải về",
      updateLaterButton = "Để sau",
      updateOpenFallback = "Không thể mở trình duyệt để tải bản cập nhật.",
    )
  }
}
