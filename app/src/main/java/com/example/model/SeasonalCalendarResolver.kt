package com.example.model

import java.util.Calendar

/**
 * Offline seasonal event resolver using device calendar date and a verified
 * Gregorian lookup table for Vietnamese Tết Nguyên Đán & Trung thu (2025–2035).
 * Requires zero network access and zero extra permissions.
 */
object SeasonalCalendarResolver {
  // Pair(month 1-12, dayOfMonth) for Mùng 1 Tết (Vietnamese Lunar New Year)
  private val tetDates =
    mapOf(
      2025 to (1 to 29),
      2026 to (2 to 17),
      2027 to (2 to 6),
      2028 to (1 to 26),
      2029 to (2 to 13),
      2030 to (2 to 2),
      2031 to (1 to 23),
      2032 to (2 to 11),
      2033 to (1 to 31),
      2034 to (2 to 19),
      2035 to (2 to 8),
    )

  // Pair(month 1-12, dayOfMonth) for Tết Trung Thu (15/8 ÂL)
  private val midAutumnDates =
    mapOf(
      2025 to (10 to 6),
      2026 to (9 to 25),
      2027 to (9 to 15),
      2028 to (10 to 3),
      2029 to (9 to 22),
      2030 to (9 to 12),
      2031 to (10 to 1),
      2032 to (9 to 19),
      2033 to (9 to 8),
      2034 to (9 to 27),
      2035 to (9 to 16),
    )

  fun detectEventForToday(now: Calendar = Calendar.getInstance()): SeasonalEvent {
    val year = now.get(Calendar.YEAR)
    val month = now.get(Calendar.MONTH) + 1 // 1..12
    val day = now.get(Calendar.DAY_OF_MONTH)
    val todayKey = dayOfYearApprox(year, month, day)

    // 1. Tết Nguyên Đán priority window: 14 days before Mùng 1 to 12 days after
    tetDates[year]?.let { (tm, td) ->
      val tetDay = dayOfYearApprox(year, tm, td)
      if (todayKey in (tetDay - 14)..(tetDay + 12)) {
        return SeasonalEvent.TET_NEW_YEAR
      }
    }

    // 2. Trung thu priority window: 10 days before 15/8 ÂL to 3 days after
    midAutumnDates[year]?.let { (mm, md) ->
      val midDay = dayOfYearApprox(year, mm, md)
      if (todayKey in (midDay - 10)..(midDay + 3)) {
        return SeasonalEvent.MID_AUTUMN
      }
    }

    // 3. Seasonal fallback windows covering the whole year predictably
    return when {
      month == 12 || (month == 11 && day >= 15) || month == 1 -> SeasonalEvent.WINTER_CHRISTMAS
      month == 10 || (month == 11 && day < 15) -> SeasonalEvent.HALLOWEEN
      month == 9 -> SeasonalEvent.MID_AUTUMN
      month in 2..3 -> SeasonalEvent.TET_NEW_YEAR
      else -> SeasonalEvent.SUMMER_BEACH // April..August
    }
  }

  fun resolveActiveEvent(config: WallpaperConfig): SeasonalEvent =
    if (config.autoSeasonalEvent) detectEventForToday() else config.manualSeasonalEvent

  private fun dayOfYearApprox(year: Int, month: Int, day: Int): Int {
    val cal = Calendar.getInstance().apply {
      set(Calendar.YEAR, year)
      set(Calendar.MONTH, month - 1)
      set(Calendar.DAY_OF_MONTH, day)
    }
    return cal.get(Calendar.DAY_OF_YEAR)
  }
}
