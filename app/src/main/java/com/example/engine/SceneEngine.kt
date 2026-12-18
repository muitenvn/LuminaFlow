package com.example.engine

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import com.example.model.SceneType
import com.example.model.WallpaperConfig
import com.example.model.WeatherCondition
import com.example.model.WeatherSnapshot
import com.example.model.WeatherSourceMode
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt
import kotlin.random.Random

class LivingSceneEngine(private val isScreensaverMode: Boolean = false) {
  private val livingRenderer = LivingWorldRenderer()
  private val ambientRenderer = AmbientEffectsRenderer()

  private val ripples = mutableListOf<WaterRipple>()
  private val rainDrops = mutableListOf<RainDrop>()
  private val splashes = mutableListOf<RainSplash>()
  private var touchCallout: TouchWeatherCallout? = null

  private val rng = Random(2026)
  private var timeSec = 0f
  private var lightningFlash = 0f
  private var nextThunderTimer = 4.5f
  private var parallaxOffsetX = 0f

  private val uiFillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
  private val uiStrokePaint =
    Paint(Paint.ANTI_ALIAS_FLAG).apply {
      style = Paint.Style.STROKE
      strokeCap = Paint.Cap.ROUND
    }
  private val textPaint =
    Paint(Paint.ANTI_ALIAS_FLAG).apply {
      color = Color.WHITE
      typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
    }
  private val subTextPaint =
    Paint(Paint.ANTI_ALIAS_FLAG).apply {
      color = Color.argb(215, 220, 240, 232)
      typeface = Typeface.create("sans-serif", Typeface.NORMAL)
    }
  private val clockPaint =
    Paint(Paint.ANTI_ALIAS_FLAG).apply {
      color = Color.argb(235, 245, 252, 249)
      textAlign = Paint.Align.CENTER
      typeface = Typeface.create("sans-serif-light", Typeface.NORMAL)
    }
  private val rainPaint =
    Paint(Paint.ANTI_ALIAS_FLAG).apply {
      style = Paint.Style.STROKE
      strokeCap = Paint.Cap.ROUND
    }
  private val cloudPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
  private val lightningPath = Path()

  private val timeFormat = SimpleDateFormat("HH:mm", Locale.getDefault())
  private val dateFormatVi = SimpleDateFormat("EEEE, dd/MM", Locale("vi", "VN"))
  private val dateFormatEn = SimpleDateFormat("EEEE, MMM d", Locale.ENGLISH)

  fun setParallaxOffset(xOffset: Float) {
    parallaxOffsetX = xOffset.coerceIn(0f, 1f)
  }

  fun onTap(x: Float, y: Float, config: WallpaperConfig) {
    // Primary touch ripple + harmonic echo
    ripples.add(
      WaterRipple(
        x = x,
        y = y,
        radius = 8f,
        maxRadius = 240f,
        alpha = 0.95f,
        speed = 230f * config.speed,
        strokeWidth = 3.5f,
      )
    )
    ripples.add(
      WaterRipple(
        x = x,
        y = y,
        radius = 2f,
        maxRadius = 155f,
        alpha = 0.65f,
        speed = 175f * config.speed,
        strokeWidth = 2.0f,
      )
    )
    if (ripples.size > 38) {
      ripples.removeAt(0)
    }

    livingRenderer.onTap(x, y)
    ambientRenderer.onTapOrDrag(x, y)

    if (config.touchWeatherRevealEnabled) {
      touchCallout = TouchWeatherCallout(x = x, y = y, age = 0f)
    }
  }

  fun onDrag(x: Float, y: Float) {
    ambientRenderer.onTapOrDrag(x, y)
    if (ripples.size < 28 && rng.nextFloat() < 0.25f) {
      ripples.add(
        WaterRipple(
          x = x,
          y = y,
          radius = 6f,
          maxRadius = 120f,
          alpha = 0.55f,
          speed = 180f,
          strokeWidth = 2.2f,
        )
      )
    }
  }

  fun renderFrame(
    canvas: Canvas,
    width: Float,
    height: Float,
    dtSeconds: Float,
    config: WallpaperConfig,
    liveWeather: WeatherSnapshot,
  ) {
    if (width <= 0f || height <= 0f) return
    val dt = dtSeconds.coerceIn(0.001f, 0.05f)
    timeSec += dt

    val effectiveWeather = resolveEffectiveWeather(config, liveWeather)
    val showWeather = config.liveWeatherOverlayEnabled

    livingRenderer.ensurePopulated(width, height, config.density)
    ambientRenderer.ensurePopulated(width, height, config.density)

    updateRipples(dt)
    updateWeatherSystem(dt, width, height, config, effectiveWeather.condition, showWeather)

    touchCallout?.let {
      it.age += dt
      if (it.age >= it.duration) {
        touchCallout = null
      }
    }

    // Slight parallax translation for launcher home screen swipes
    val shiftX = (parallaxOffsetX - 0.5f) * -28f
    canvas.save()
    canvas.translate(shiftX, 0f)

    when (config.scene) {
      SceneType.KOI_POND -> {
        livingRenderer.updateKoiPond(dt, width, height, config)
        livingRenderer.drawKoiPond(canvas, width, height, timeSec, config.palette, ripples)
      }
      SceneType.SKY_FLOCK -> {
        livingRenderer.updateSkyFlock(dt, width, height, config, showWeather && effectiveWeather.isRaining)
        livingRenderer.drawSkyFlock(canvas, width, height, timeSec, config.palette, ripples)
      }
      SceneType.RAINY_STROLL -> {
        livingRenderer.updateRainyStroll(dt, width, config)
        livingRenderer.drawRainyStroll(
          canvas,
          width,
          height,
          timeSec,
          config.palette,
          showWeather && effectiveWeather.isRaining,
          ripples,
        )
      }
      SceneType.WATER_RIPPLE -> {
        ambientRenderer.drawWaterRipple(canvas, width, height, timeSec, config, ripples)
      }
      SceneType.PARTICLE_FIELD -> {
        ambientRenderer.updateParticles(dt, width, height, config)
        ambientRenderer.drawParticleField(canvas, width, height, config, ripples)
      }
      SceneType.AURORA_GRADIENT -> {
        ambientRenderer.drawAuroraGradient(canvas, width, height, timeSec, config, ripples)
      }
    }

    canvas.restore()

    // Live weather overlay (clouds, rain drops, splashes, thunder flash)
    if (showWeather) {
      drawWeatherOverlay(canvas, width, height, effectiveWeather.condition)
    }

    // Optional minimalist clock in Screensaver (DreamService)
    if (isScreensaverMode && config.showClockInScreensaver) {
      drawScreensaverClock(canvas, width, height, config.languageCode)
    }

    // Touch Weather Reveal callout ("Is it raining right now?")
    touchCallout?.let { callout ->
      drawTouchWeatherCallout(canvas, width, height, callout, config.languageCode, effectiveWeather)
    }
  }

  private fun resolveEffectiveWeather(config: WallpaperConfig, live: WeatherSnapshot): WeatherSnapshot {
    return if (config.weatherSource == WeatherSourceMode.MANUAL_SIMULATION) {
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
      live.copy(
        condition = cond,
        temperatureC = simTemp,
        precipitationMm = simRain,
        humidityPercent = if (cond.isRaining) 90 else 64,
        isSimulated = true,
      )
    } else {
      live
    }
  }

  private fun updateRipples(dt: Float) {
    val iter = ripples.iterator()
    while (iter.hasNext()) {
      val r = iter.next()
      r.radius += r.speed * dt
      val progress = (r.radius / r.maxRadius).coerceIn(0f, 1f)
      r.alpha = (1f - progress) * (if (r.isRainRipple) 0.55f else 0.95f)
      if (r.radius >= r.maxRadius) {
        iter.remove()
      }
    }
  }

  private fun updateWeatherSystem(
    dt: Float,
    width: Float,
    height: Float,
    config: WallpaperConfig,
    condition: WeatherCondition,
    enabled: Boolean,
  ) {
    if (!enabled || !condition.isRaining) {
      rainDrops.clear()
      splashes.clear()
      lightningFlash = (lightningFlash - dt * 3f).coerceAtLeast(0f)
      return
    }

    val targetDrops = (95 * condition.rainIntensity * config.density).toInt().coerceIn(20, 140)
    while (rainDrops.size < targetDrops) {
      rainDrops.add(
        RainDrop(
          x = rng.nextFloat() * width,
          y = rng.nextFloat() * height,
          length = 22f + rng.nextFloat() * 34f * condition.rainIntensity,
          speed = (780f + rng.nextFloat() * 440f) * config.speed,
          alpha = 0.25f + rng.nextFloat() * 0.45f,
          thickness = 1.6f + rng.nextFloat() * 1.4f,
        )
      )
    }
    while (rainDrops.size > targetDrops) {
      rainDrops.removeAt(rainDrops.lastIndex)
    }

    val windX = 110f * condition.rainIntensity
    for (drop in rainDrops) {
      drop.x += windX * dt
      drop.y += drop.speed * dt
      if (drop.y > height) {
        // Spawn splash or pond ripple when rain hits
        if ((config.scene == SceneType.KOI_POND || config.scene == SceneType.WATER_RIPPLE) && ripples.size < 34 && rng.nextFloat() < 0.22f) {
          ripples.add(
            WaterRipple(
              x = rng.nextFloat() * width,
              y = height * (0.12f + rng.nextFloat() * 0.8f),
              radius = 2f,
              maxRadius = 48f + rng.nextFloat() * 36f,
              alpha = 0.45f,
              speed = 110f,
              strokeWidth = 1.5f,
              isRainRipple = true,
            )
          )
        } else if (splashes.size < 36 && rng.nextFloat() < 0.35f) {
          splashes.add(
            RainSplash(
              x = drop.x.coerceIn(0f, width),
              y = height * (0.76f + rng.nextFloat() * 0.22f),
              vx = (rng.nextFloat() - 0.5f) * 80f,
              vy = -70f - rng.nextFloat() * 65f,
              life = 0f,
              maxLife = 0.28f + rng.nextFloat() * 0.16f,
              radius = 2.0f + rng.nextFloat() * 1.8f,
            )
          )
        }
        drop.y = -drop.length
        drop.x = rng.nextFloat() * width - windX * 0.25f
      }
      if (drop.x > width + 40f) {
        drop.x -= width + 40f
      }
    }

    val splashIter = splashes.iterator()
    while (splashIter.hasNext()) {
      val s = splashIter.next()
      s.life += dt
      s.x += s.vx * dt
      s.y += s.vy * dt
      s.vy += 420f * dt
      if (s.life >= s.maxLife) {
        splashIter.remove()
      }
    }

    // Thunderstorm subtle flash
    if (condition == WeatherCondition.THUNDERSTORM) {
      nextThunderTimer -= dt
      if (nextThunderTimer <= 0f) {
        lightningFlash = 0.65f
        nextThunderTimer = 3.5f + rng.nextFloat() * 5.5f
      }
      lightningFlash = (lightningFlash - dt * 2.2f).coerceAtLeast(0f)
    } else {
      lightningFlash = 0f
    }
  }

  private fun drawWeatherOverlay(
    canvas: Canvas,
    width: Float,
    height: Float,
    condition: WeatherCondition,
  ) {
    // Top overcast mist for cloudy/rainy states
    if (condition != WeatherCondition.CLEAR) {
      val mistAlpha = if (condition.isRaining) 110 else 65
      cloudPaint.shader =
        LinearGradient(0f, 0f, 0f, height * 0.28f, Color.argb(mistAlpha, 12, 22, 26), Color.TRANSPARENT, Shader.TileMode.CLAMP)
      canvas.drawRect(0f, 0f, width, height * 0.28f, cloudPaint)
      cloudPaint.shader = null
    }

    if (condition.isRaining) {
      val windSlope = 0.14f * condition.rainIntensity
      for (drop in rainDrops) {
        rainPaint.color = Color.argb((drop.alpha * 255).toInt().coerceIn(0, 255), 196, 236, 255)
        rainPaint.strokeWidth = drop.thickness
        canvas.drawLine(drop.x, drop.y, drop.x - drop.length * windSlope, drop.y - drop.length, rainPaint)
      }

      for (s in splashes) {
        val alpha = ((1f - s.life / s.maxLife) * 180f).toInt().coerceIn(0, 255)
        uiFillPaint.color = Color.argb(alpha, 190, 235, 255)
        canvas.drawCircle(s.x, s.y, s.radius, uiFillPaint)
      }
    }

    if (lightningFlash > 0.02f) {
      uiFillPaint.color = Color.argb((lightningFlash * 75).toInt().coerceIn(0, 120), 215, 240, 255)
      canvas.drawRect(0f, 0f, width, height, uiFillPaint)
      if (lightningFlash > 0.42f) {
        lightningPath.reset()
        val startX = width * 0.58f
        lightningPath.moveTo(startX, 0f)
        lightningPath.lineTo(startX - 28f, height * 0.14f)
        lightningPath.lineTo(startX + 18f, height * 0.24f)
        lightningPath.lineTo(startX - 16f, height * 0.39f)
        uiStrokePaint.color = Color.argb(210, 230, 248, 255)
        uiStrokePaint.strokeWidth = 3.2f
        canvas.drawPath(lightningPath, uiStrokePaint)
      }
    }
  }

  private fun drawScreensaverClock(canvas: Canvas, width: Float, height: Float, languageCode: String) {
    val now = Date()
    val timeText = timeFormat.format(now)
    val dateText = if (languageCode == "en") dateFormatEn.format(now) else dateFormatVi.format(now)

    val baseSize = minOf(width, height)
    clockPaint.textSize = (baseSize * 0.16f).coerceIn(48f, 132f)
    clockPaint.color = Color.argb(235, 242, 250, 247)
    val clockY = height * 0.19f
    canvas.drawText(timeText, width * 0.5f, clockY, clockPaint)

    subTextPaint.textAlign = Paint.Align.CENTER
    subTextPaint.textSize = (baseSize * 0.038f).coerceIn(18f, 34f)
    subTextPaint.color = Color.argb(190, 198, 224, 214)
    canvas.drawText(dateText, width * 0.5f, clockY + subTextPaint.textSize * 1.55f, subTextPaint)
    subTextPaint.textAlign = Paint.Align.LEFT
  }

  private fun drawTouchWeatherCallout(
    canvas: Canvas,
    width: Float,
    height: Float,
    callout: TouchWeatherCallout,
    languageCode: String,
    weather: WeatherSnapshot,
  ) {
    val fadeIn = (callout.age / 0.18f).coerceIn(0f, 1f)
    val fadeOut = ((callout.duration - callout.age) / 0.45f).coerceIn(0f, 1f)
    val alphaFactor = minOf(fadeIn, fadeOut)
    if (alphaFactor <= 0.01f) return

    val isEn = languageCode == "en"
    val tempStr = "${weather.temperatureC.roundToInt()}°C"
    val title =
      when (weather.condition) {
        WeatherCondition.CLEAR -> if (isEn) "No rain • Clear sky" else "Không mưa • Trời quang"
        WeatherCondition.CLOUDY -> if (isEn) "No rain • Cloudy" else "Không mưa • Nhiều mây"
        WeatherCondition.LIGHT_RAIN -> if (isEn) "Raining now • Light rain" else "Trời đang mưa nhẹ"
        WeatherCondition.HEAVY_RAIN -> if (isEn) "Raining now • Heavy rain" else "Trời đang mưa rào"
        WeatherCondition.THUNDERSTORM -> if (isEn) "Thunderstorm & Rain" else "Đang mưa giông"
      }
    val subtitle =
      if (isEn) {
        "$tempStr • Humidity ${weather.humidityPercent}% • ${weather.locationName}"
      } else {
        "$tempStr • Độ ẩm ${weather.humidityPercent}% • ${weather.locationName}"
      }

    val scaleBase = minOf(width, height).coerceAtLeast(320f)
    textPaint.textSize = (scaleBase * 0.036f).coerceIn(22f, 38f)
    subTextPaint.textSize = (scaleBase * 0.027f).coerceIn(17f, 29f)

    val padH = textPaint.textSize * 0.9f
    val iconSpace = textPaint.textSize * 1.45f
    val contentW = maxOf(textPaint.measureText(title), subTextPaint.measureText(subtitle))
    val cardW = (contentW + padH * 2f + iconSpace).coerceAtMost(width - 32f)
    val cardH = textPaint.textSize * 2.95f

    val floatUp = fadeIn * 16f
    val cx = callout.x.coerceIn(cardW * 0.5f + 16f, width - cardW * 0.5f - 16f)
    val cy = (callout.y - cardH * 0.85f - floatUp).coerceIn(cardH * 0.5f + 24f, height - cardH * 0.5f - 24f)

    val rect = RectF(cx - cardW * 0.5f, cy - cardH * 0.5f, cx + cardW * 0.5f, cy + cardH * 0.5f)

    // Translucent tonal pill card
    uiFillPaint.color = Color.argb((218 * alphaFactor).toInt(), 13, 21, 17)
    canvas.drawRoundRect(rect, 28f, 28f, uiFillPaint)

    val borderCol =
      if (weather.isRaining) Color.rgb(63, 216, 238) else Color.rgb(39, 216, 132)
    uiStrokePaint.color =
      Color.argb((190 * alphaFactor).toInt(), Color.red(borderCol), Color.green(borderCol), Color.blue(borderCol))
    uiStrokePaint.strokeWidth = 2.4f
    canvas.drawRoundRect(rect, 28f, 28f, uiStrokePaint)

    // Status icon (Raindrop vs Sun)
    val iconCx = rect.left + padH + iconSpace * 0.35f
    val iconCy = rect.centerY()
    val iconR = textPaint.textSize * 0.42f
    if (weather.isRaining) {
      uiFillPaint.color = Color.argb((240 * alphaFactor).toInt(), 63, 216, 238)
      val dropPath = Path()
      dropPath.moveTo(iconCx, iconCy - iconR * 1.15f)
      dropPath.quadTo(iconCx + iconR * 1.05f, iconCy + iconR * 0.25f, iconCx, iconCy + iconR)
      dropPath.quadTo(iconCx - iconR * 1.05f, iconCy + iconR * 0.25f, iconCx, iconCy - iconR * 1.15f)
      dropPath.close()
      canvas.drawPath(dropPath, uiFillPaint)
    } else {
      uiFillPaint.color = Color.argb((240 * alphaFactor).toInt(), 227, 179, 65)
      canvas.drawCircle(iconCx, iconCy, iconR * 0.72f, uiFillPaint)
    }

    // Text lines
    val textLeft = rect.left + padH + iconSpace
    textPaint.color = Color.argb((250 * alphaFactor).toInt(), 240, 250, 245)
    subTextPaint.color = Color.argb((205 * alphaFactor).toInt(), 175, 208, 194)
    canvas.drawText(title, textLeft, rect.top + textPaint.textSize * 1.35f, textPaint)
    canvas.drawText(subtitle, textLeft, rect.top + textPaint.textSize * 2.38f, subTextPaint)
  }
}
