package com.example.engine

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Typeface
import com.example.model.ColorPalettePreset
import com.example.model.SceneType
import com.example.model.SeasonalCalendarResolver
import com.example.model.TouchInteractionStyle
import com.example.model.WallpaperConfig
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

class LivingSceneEngine(private val isScreensaverMode: Boolean = false) {
  private val livingRenderer = LivingWorldRenderer()
  private val ambientRenderer = AmbientEffectsRenderer()

  private val ripples = mutableListOf<WaterRipple>()
  private val swipeTrail = mutableListOf<SwipeTrailPoint>()
  private val burstSparks = mutableListOf<TouchBurstSpark>()
  private val lanterns = mutableListOf<FloatingLantern>()

  private val rng = Random(2026)
  private var timeSec = 0f
  private var parallaxOffsetX = 0.5f
  private var activePointerX = -1f
  private var activePointerY = -1f
  private var pointerHoldTimer = 0f
  private var hueCounter = 0

  private val uiFillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
  private val uiStrokePaint =
    Paint(Paint.ANTI_ALIAS_FLAG).apply {
      style = Paint.Style.STROKE
      strokeCap = Paint.Cap.ROUND
      strokeJoin = Paint.Join.ROUND
    }
  private val ribbonPath = Path()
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

  private val timeFormat = SimpleDateFormat("HH:mm", Locale.getDefault())
  private val dateFormatVi = SimpleDateFormat("EEEE, dd/MM", Locale("vi", "VN"))
  private val dateFormatEn = SimpleDateFormat("EEEE, MMM d", Locale.ENGLISH)

  fun setParallaxOffset(xOffset: Float) {
    parallaxOffsetX = xOffset.coerceIn(0f, 1f)
  }

  fun onTap(x: Float, y: Float, config: WallpaperConfig) {
    activePointerX = x
    activePointerY = y
    pointerHoldTimer = 0.65f

    if (config.scene == SceneType.SEASONAL_EVENT) {
      val activeEvent = SeasonalCalendarResolver.resolveActiveEvent(config)
      livingRenderer.onSeasonalTap(x, y, config.touchStyle, activeEvent)
      return
    }

    val intensity = config.touchIntensity

    if (config.scene == SceneType.KOI_POND) {
      spawnRipplePair(x, y, config.speed * 0.72f, intensity)
      livingRenderer.onKoiTap(x, y, config.touchStyle, intensity, ripples)
      if (config.touchStyle == TouchInteractionStyle.FLOATING_LANTERN) {
        spawnLantern(x, y, intensity * 0.9f)
      }
      return
    }

    when (config.touchStyle) {
      TouchInteractionStyle.RIPPLE_BLOOM -> {
        spawnRipplePair(x, y, config.speed, intensity)
        spawnRadialSparks(x, y, (14 * intensity).toInt().coerceIn(6, 22), intensity)
      }
      TouchInteractionStyle.AURORA_RIBBON -> {
        spawnRipplePair(x, y, config.speed, intensity * 0.85f)
        if (config.swipeTrailEnabled) {
          addSwipePoint(x, y, 24f * intensity)
        }
        spawnRadialSparks(x, y, (10 * intensity).toInt().coerceIn(5, 16), intensity)
      }
      TouchInteractionStyle.STARDUST_ATTRACTOR -> {
        spawnRipplePair(x, y, config.speed, intensity * 0.9f)
        spawnInwardSparks(x, y, (12 * intensity).toInt().coerceIn(6, 18), intensity)
      }
      TouchInteractionStyle.FLOATING_LANTERN -> {
        spawnRipplePair(x, y, config.speed, intensity * 0.7f)
        spawnLantern(x, y, intensity)
        spawnRadialSparks(x, y, (8 * intensity).toInt().coerceIn(4, 14), intensity * 0.8f)
      }
    }

    livingRenderer.onTap(x, y, config.touchStyle)
    ambientRenderer.onTapOrDrag(x, y)
  }

  fun onDrag(x: Float, y: Float, config: WallpaperConfig) {
    activePointerX = x
    activePointerY = y
    pointerHoldTimer = 0.35f

    if (config.scene == SceneType.SEASONAL_EVENT) {
      val activeEvent = SeasonalCalendarResolver.resolveActiveEvent(config)
      livingRenderer.onSeasonalDrag(x, y, config.touchStyle, activeEvent)
      return
    }

    val intensity = config.touchIntensity

    if (config.scene == SceneType.KOI_POND) {
      livingRenderer.onKoiDrag(x, y, config.touchStyle, intensity, ripples)
      if (config.touchStyle == TouchInteractionStyle.FLOATING_LANTERN && rng.nextFloat() < 0.08f) {
        spawnLantern(x, y, intensity * 0.8f)
      }
      return
    }

    livingRenderer.onDrag(x, y, config.touchStyle)
    ambientRenderer.onTapOrDrag(x, y)

    when (config.touchStyle) {
      TouchInteractionStyle.RIPPLE_BLOOM -> {
        if (ripples.size < 40 && rng.nextFloat() < 0.36f) {
          ripples.add(
            WaterRipple(
              x = x,
              y = y,
              radius = 6f,
              maxRadius = 125f * intensity,
              alpha = 0.65f,
              speed = 185f * config.speed,
              strokeWidth = 2.4f,
            )
          )
        }
        if (rng.nextFloat() < 0.45f) {
          spawnRadialSparks(x, y, 2, intensity * 0.7f)
        }
      }
      TouchInteractionStyle.AURORA_RIBBON -> {
        if (config.swipeTrailEnabled) {
          addSwipePoint(x, y, 20f * intensity)
        }
        if (rng.nextFloat() < 0.55f) {
          spawnRadialSparks(x, y, 2, intensity * 0.65f)
        }
      }
      TouchInteractionStyle.STARDUST_ATTRACTOR -> {
        if (rng.nextFloat() < 0.45f) {
          spawnInwardSparks(x, y, 2, intensity)
        }
      }
      TouchInteractionStyle.FLOATING_LANTERN -> {
        if (config.swipeTrailEnabled) {
          addSwipePoint(x, y, 13f * intensity)
        }
        if (rng.nextFloat() < 0.14f) {
          spawnLantern(x, y, intensity * 0.85f)
        } else if (rng.nextFloat() < 0.55f) {
          spawnRadialSparks(x, y, 2, intensity * 0.6f)
        }
      }
    }
  }

  fun onPointerUp() {
    pointerHoldTimer = 0f
    livingRenderer.onPointerUp()
  }

  fun renderFrame(
    canvas: Canvas,
    width: Float,
    height: Float,
    dtSeconds: Float,
    config: WallpaperConfig,
  ) {
    if (width <= 0f || height <= 0f) return
    val dt = dtSeconds.coerceIn(0.001f, 0.05f)
    timeSec += dt

    if (pointerHoldTimer > 0f) {
      pointerHoldTimer = (pointerHoldTimer - dt).coerceAtLeast(0f)
    }

    livingRenderer.ensurePopulated(width, height, config.density)
    ambientRenderer.ensurePopulated(width, height, config.density)

    updateRipples(dt)
    updateInteractiveLayers(dt, config)

    val shiftX = (parallaxOffsetX - 0.5f) * -28f
    canvas.save()
    if (shiftX != 0f) {
      val overscan = (width + 36f) / width
      canvas.scale(overscan, overscan, width * 0.5f, height * 0.5f)
      canvas.translate(shiftX, 0f)
    }

    val activeEvent =
      if (config.scene == SceneType.SEASONAL_EVENT) {
        SeasonalCalendarResolver.resolveActiveEvent(config)
      } else {
        null
      }

    when (config.scene) {
      SceneType.KOI_POND -> {
        livingRenderer.updateKoiPond(dt, width, height, config, ripples)
        livingRenderer.drawKoiPond(canvas, width, height, timeSec, config.palette, ripples)
      }
      SceneType.SKY_FLOCK -> {
        livingRenderer.updateSkyFlock(dt, width, height, config)
        livingRenderer.drawSkyFlock(canvas, width, height, timeSec, config.palette, ripples)
      }
      SceneType.EVENING_STROLL -> {
        livingRenderer.updateEveningStroll(dt, width, height, config, ripples)
        livingRenderer.drawEveningStroll(canvas, width, height, timeSec, config.palette, ripples)
      }
      SceneType.SEASONAL_EVENT -> {
        val event = activeEvent ?: SeasonalCalendarResolver.resolveActiveEvent(config)
        livingRenderer.updateSeasonalEvent(dt, width, height, config, event)
        livingRenderer.drawSeasonalEvent(canvas, width, height, timeSec, config.palette, event)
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

    // Draw interactive touch/swipe magic above the scene (Koi Pond handles its own organic water magic + optional warm lanterns)
    if (config.scene == SceneType.KOI_POND) {
      if (lanterns.isNotEmpty()) {
        drawFloatingLanternsOnly(canvas, config.palette)
      }
    } else if (config.scene != SceneType.SEASONAL_EVENT) {
      drawInteractiveMagic(canvas, config.palette, config.touchStyle)
    }

    canvas.restore()

    if (isScreensaverMode && config.showClockInScreensaver) {
      drawScreensaverClock(
        canvas = canvas,
        width = width,
        height = height,
        languageCode = config.languageCode,
        isLightScene = activeEvent?.isLightBackground == true,
      )
    }
  }

  private fun spawnRipplePair(x: Float, y: Float, speedMul: Float, intensity: Float) {
    ripples.add(
      WaterRipple(
        x = x,
        y = y,
        radius = 8f,
        maxRadius = 235f * intensity.coerceIn(0.6f, 1.35f),
        alpha = 0.95f,
        speed = 230f * speedMul,
        strokeWidth = 3.4f,
      )
    )
    ripples.add(
      WaterRipple(
        x = x,
        y = y,
        radius = 2f,
        maxRadius = 148f * intensity.coerceIn(0.6f, 1.35f),
        alpha = 0.65f,
        speed = 175f * speedMul,
        strokeWidth = 2.0f,
      )
    )
    if (ripples.size > 54) {
      repeat(ripples.size - 54) { ripples.removeAt(0) }
    }
  }

  private fun addSwipePoint(x: Float, y: Float, width: Float) {
    swipeTrail.add(
      SwipeTrailPoint(
        x = x,
        y = y,
        age = 0f,
        maxAge = 0.85f,
        width = width,
        hueSlot = hueCounter++ % 3,
      )
    )
    if (swipeTrail.size > 72) {
      swipeTrail.removeAt(0)
    }
  }

  private fun spawnRadialSparks(x: Float, y: Float, count: Int, intensity: Float) {
    for (i in 0 until count) {
      val a = rng.nextFloat() * (2f * PI.toFloat())
      val spd = (55f + rng.nextFloat() * 145f) * intensity
      burstSparks.add(
        TouchBurstSpark(
          x = x,
          y = y,
          vx = cos(a) * spd,
          vy = sin(a) * spd,
          radius = 2.4f + rng.nextFloat() * 3.2f,
          age = 0f,
          maxAge = 0.65f + rng.nextFloat() * 0.55f,
          hueSlot = i % 3,
        )
      )
    }
    if (burstSparks.size > 110) {
      repeat(burstSparks.size - 110) { burstSparks.removeAt(0) }
    }
  }

  private fun spawnInwardSparks(x: Float, y: Float, count: Int, intensity: Float) {
    for (i in 0 until count) {
      val a = rng.nextFloat() * (2f * PI.toFloat())
      val dist = (75f + rng.nextFloat() * 95f) * intensity
      val sx = x + cos(a) * dist
      val sy = y + sin(a) * dist
      val spd = (95f + rng.nextFloat() * 90f) * intensity
      burstSparks.add(
        TouchBurstSpark(
          x = sx,
          y = sy,
          vx = -cos(a) * spd,
          vy = -sin(a) * spd,
          radius = 2.4f + rng.nextFloat() * 2.8f,
          age = 0f,
          maxAge = 0.55f + rng.nextFloat() * 0.35f,
          hueSlot = i % 3,
        )
      )
    }
    if (burstSparks.size > 110) {
      repeat(burstSparks.size - 110) { burstSparks.removeAt(0) }
    }
  }

  private fun spawnLantern(x: Float, y: Float, intensity: Float) {
    lanterns.add(
      FloatingLantern(
        x = x,
        y = y,
        vx = (rng.nextFloat() - 0.5f) * 26f,
        vy = -52f - rng.nextFloat() * 44f,
        radius = (11f + rng.nextFloat() * 7f) * intensity.coerceIn(0.75f, 1.3f),
        age = 0f,
        maxAge = 3.8f + rng.nextFloat() * 1.4f,
        swayPhase = rng.nextFloat() * 6.28f,
        hueSlot = hueCounter++ % 3,
      )
    )
    if (lanterns.size > 24) {
      lanterns.removeAt(0)
    }
  }

  private fun updateRipples(dt: Float) {
    val iter = ripples.iterator()
    while (iter.hasNext()) {
      val r = iter.next()
      r.radius += r.speed * dt
      val progress = (r.radius / r.maxRadius).coerceIn(0f, 1f)
      r.alpha =
        (1f - progress) *
          when {
            r.isFootstepRipple -> 0.55f
            r.isSwimWake -> 0.45f
            else -> 0.95f
          }
      if (r.radius >= r.maxRadius) {
        iter.remove()
      }
    }
  }

  private fun updateInteractiveLayers(dt: Float, config: WallpaperConfig) {
    val trailIter = swipeTrail.iterator()
    while (trailIter.hasNext()) {
      val p = trailIter.next()
      p.age += dt
      if (p.age >= p.maxAge) trailIter.remove()
    }

    val sparkIter = burstSparks.iterator()
    while (sparkIter.hasNext()) {
      val s = sparkIter.next()
      s.age += dt
      s.vx *= 0.96f
      s.vy *= 0.96f
      s.x += s.vx * dt
      s.y += s.vy * dt
      if (s.age >= s.maxAge) sparkIter.remove()
    }

    val lanternIter = lanterns.iterator()
    while (lanternIter.hasNext()) {
      val l = lanternIter.next()
      l.age += dt
      l.swayPhase += dt * 2.4f * config.speed
      l.x += (l.vx + sin(l.swayPhase) * 24f) * dt
      l.y += l.vy * config.speed * dt
      if (l.age >= l.maxAge) lanternIter.remove()
    }
  }

  private fun drawInteractiveMagic(
    canvas: Canvas,
    palette: ColorPalettePreset,
    style: TouchInteractionStyle,
  ) {
    val colors = intArrayOf(palette.primaryHex.toInt(), palette.secondaryHex.toInt(), palette.accentHex.toInt())

    // 1. Aurora Swipe Ribbon Trail (smooth glowing curved segments)
    if (swipeTrail.size >= 2) {
      for (i in 1 until swipeTrail.size) {
        val prev = swipeTrail[i - 1]
        val curr = swipeTrail[i]
        // Skip large jumps between separate gestures
        val dx = curr.x - prev.x
        val dy = curr.y - prev.y
        if (dx * dx + dy * dy > 220f * 220f) continue

        val lifeRatio = (1f - curr.age / curr.maxAge).coerceIn(0f, 1f)
        val c = colors[curr.hueSlot]
        // Outer luminous ribbon halo
        uiStrokePaint.color = Color.argb((lifeRatio * 95).toInt(), Color.red(c), Color.green(c), Color.blue(c))
        uiStrokePaint.strokeWidth = curr.width * (0.4f + lifeRatio * 0.95f)
        canvas.drawLine(prev.x, prev.y, curr.x, curr.y, uiStrokePaint)

        // Bright inner silk core
        uiStrokePaint.color = Color.argb((lifeRatio * 220).toInt(), 240, 255, 250)
        uiStrokePaint.strokeWidth = (curr.width * 0.28f * lifeRatio).coerceAtLeast(1.8f)
        canvas.drawLine(prev.x, prev.y, curr.x, curr.y, uiStrokePaint)
      }
    }

    // 2. Active Magnetic Attractor Pulse (zero shader allocations)
    if (style == TouchInteractionStyle.STARDUST_ATTRACTOR && pointerHoldTimer > 0f && activePointerX >= 0f) {
      val pulseAlpha = (pointerHoldTimer / 0.65f).coerceIn(0f, 1f)
      val c = colors[1]
      val r = Color.red(c)
      val g = Color.green(c)
      val b = Color.blue(c)
      val haloR = 68f + sin(timeSec * 8f) * 10f
      uiFillPaint.color = Color.argb((42 * pulseAlpha).toInt(), r, g, b)
      canvas.drawCircle(activePointerX, activePointerY, haloR, uiFillPaint)
      uiFillPaint.color = Color.argb((84 * pulseAlpha).toInt(), r, g, b)
      canvas.drawCircle(activePointerX, activePointerY, haloR * 0.52f, uiFillPaint)

      uiStrokePaint.color = Color.argb((180 * pulseAlpha).toInt(), 230, 255, 248)
      uiStrokePaint.strokeWidth = 2.2f
      canvas.drawCircle(activePointerX, activePointerY, 22f + sin(timeSec * 9f) * 5f, uiStrokePaint)
    }

    // 3. Touch Burst Sparks / Stardust (zero shader allocations per frame)
    for (s in burstSparks) {
      val lifeRatio = (1f - s.age / s.maxAge).coerceIn(0f, 1f)
      val c = colors[s.hueSlot]
      val r = Color.red(c)
      val g = Color.green(c)
      val b = Color.blue(c)
      uiFillPaint.color = Color.argb((48 * lifeRatio).toInt(), r, g, b)
      canvas.drawCircle(s.x, s.y, s.radius * 2.6f, uiFillPaint)
      uiFillPaint.color = Color.argb((235 * lifeRatio).toInt(), 245, 255, 250)
      canvas.drawCircle(s.x, s.y, s.radius * lifeRatio, uiFillPaint)
    }

    // 4. Floating Lanterns / Large Glowing Fireflies (zero shader allocations per frame)
    drawFloatingLanternsOnly(canvas, palette)
  }

  private fun drawFloatingLanternsOnly(canvas: Canvas, palette: ColorPalettePreset) {
    val colors = intArrayOf(palette.primaryHex.toInt(), palette.secondaryHex.toInt(), palette.accentHex.toInt())
    for (l in lanterns) {
      val fadeIn = (l.age / 0.25f).coerceIn(0f, 1f)
      val fadeOut = ((l.maxAge - l.age) / 0.8f).coerceIn(0f, 1f)
      val alpha = minOf(fadeIn, fadeOut)
      val c = colors[l.hueSlot]
      val r = Color.red(c)
      val g = Color.green(c)
      val b = Color.blue(c)

      uiFillPaint.color = Color.argb((34 * alpha).toInt(), r, g, b)
      canvas.drawCircle(l.x, l.y, l.radius * 3.1f, uiFillPaint)
      uiFillPaint.color = Color.argb((68 * alpha).toInt(), r, g, b)
      canvas.drawCircle(l.x, l.y, l.radius * 1.9f, uiFillPaint)

      uiFillPaint.color = Color.argb((220 * alpha).toInt(), r, g, b)
      canvas.drawCircle(l.x, l.y, l.radius * 0.72f, uiFillPaint)
      uiFillPaint.color = Color.argb((240 * alpha).toInt(), 255, 250, 232)
      canvas.drawCircle(l.x, l.y + l.radius * 0.1f, l.radius * 0.36f, uiFillPaint)
    }
  }

  private fun drawScreensaverClock(
    canvas: Canvas,
    width: Float,
    height: Float,
    languageCode: String,
    isLightScene: Boolean,
  ) {
    val now = Date()
    val timeText = timeFormat.format(now)
    val dateText = if (languageCode == "en") dateFormatEn.format(now) else dateFormatVi.format(now)

    val baseSize = minOf(width, height)
    clockPaint.textSize = (baseSize * 0.16f).coerceIn(48f, 132f)
    clockPaint.color =
      if (isLightScene) Color.argb(235, 24, 58, 92) else Color.argb(235, 242, 250, 247)
    val clockY = height * 0.19f
    canvas.drawText(timeText, width * 0.5f, clockY, clockPaint)

    subTextPaint.textAlign = Paint.Align.CENTER
    subTextPaint.textSize = (baseSize * 0.038f).coerceIn(18f, 34f)
    subTextPaint.color =
      if (isLightScene) Color.argb(200, 48, 86, 122) else Color.argb(190, 198, 224, 214)
    canvas.drawText(dateText, width * 0.5f, clockY + subTextPaint.textSize * 1.55f, subTextPaint)
    subTextPaint.textAlign = Paint.Align.LEFT
  }
}
