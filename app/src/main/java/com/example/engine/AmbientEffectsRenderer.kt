package com.example.engine

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.Shader
import com.example.model.ColorPalettePreset
import com.example.model.WallpaperConfig
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.random.Random

internal class AmbientEffectsRenderer {
  private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
  private val strokePaint =
    Paint(Paint.ANTI_ALIAS_FLAG).apply {
      style = Paint.Style.STROKE
      strokeCap = Paint.Cap.ROUND
    }
  private val wavePath = Path()

  private val particles = mutableListOf<AmbientParticle>()
  private var lastW = 0f
  private var lastH = 0f
  private var lastDensity = -1f
  private var attractX = -1f
  private var attractY = -1f
  private var attractTimer = 0f

  private var cachedBgKey = ""
  private var cachedBgShader: LinearGradient? = null
  private var cachedOceanKey = ""
  private var cachedOceanShader: LinearGradient? = null

  private fun getOrBuildBgShader(pal: ColorPalettePreset, width: Float, height: Float, diagonal: Boolean): LinearGradient {
    val key = "${pal.name}|$width|$height|$diagonal"
    val existing = cachedBgShader
    if (existing != null && cachedBgKey == key) return existing
    val created =
      LinearGradient(
        0f,
        0f,
        if (diagonal) width * 0.4f else 0f,
        height,
        pal.bgTopHex.toInt(),
        pal.bgBottomHex.toInt(),
        Shader.TileMode.CLAMP,
      )
    cachedBgKey = key
    cachedBgShader = created
    return created
  }

  fun ensurePopulated(width: Float, height: Float, density: Float) {
    if (width <= 0f || height <= 0f) return
    val changed = lastW != width || lastH != height || kotlin.math.abs(lastDensity - density) > 0.15f
    if (!changed && particles.isNotEmpty()) return

    lastW = width
    lastH = height
    lastDensity = density
    particles.clear()

    val rng = Random(9182)
    val count = (54 * density).toInt().coerceIn(22, 95)
    for (i in 0 until count) {
      particles.add(
        AmbientParticle(
          x = rng.nextFloat() * width,
          y = rng.nextFloat() * height,
          vx = (rng.nextFloat() - 0.5f) * 34f,
          vy = (rng.nextFloat() - 0.5f) * 34f,
          radius = 3.2f + rng.nextFloat() * 5.8f,
          baseAlpha = 0.35f + rng.nextFloat() * 0.6f,
          phase = rng.nextFloat() * 6.28f,
          hueSlot = i % 3,
        )
      )
    }
  }

  fun onTapOrDrag(x: Float, y: Float) {
    attractX = x
    attractY = y
    attractTimer = 1.6f
  }

  fun updateParticles(dt: Float, width: Float, height: Float, config: WallpaperConfig) {
    if (attractTimer > 0f) {
      attractTimer = (attractTimer - dt).coerceAtLeast(0f)
    }
    val speedMul = config.speed
    for (p in particles) {
      p.phase += dt * 2.1f * speedMul
      if (attractTimer > 0f && attractX >= 0f) {
        val dx = attractX - p.x
        val dy = attractY - p.y
        val dist = hypot(dx, dy).coerceAtLeast(24f)
        if (dist < 480f) {
          // Gentle orbital swirl around touch point
          val pull = (1f - dist / 480f) * 140f * dt
          p.vx += (dx / dist) * pull - (dy / dist) * pull * 0.65f
          p.vy += (dy / dist) * pull + (dx / dist) * pull * 0.65f
        }
      }

      // Clamp velocity & add gentle drift
      p.vx = (p.vx * 0.992f).coerceIn(-210f, 210f)
      p.vy = (p.vy * 0.992f).coerceIn(-210f, 210f)
      p.x += (p.vx + sin(p.phase * 0.6f) * 12f) * speedMul * dt
      p.y += (p.vy + cos(p.phase * 0.5f) * 12f) * speedMul * dt

      if (p.x < -20f) p.x = width + 20f
      if (p.x > width + 20f) p.x = -20f
      if (p.y < -20f) p.y = height + 20f
      if (p.y > height + 20f) p.y = -20f
    }
  }

  fun drawWaterRipple(
    canvas: Canvas,
    width: Float,
    height: Float,
    timeSec: Float,
    config: WallpaperConfig,
    ripples: List<WaterRipple>,
  ) {
    val p = config.palette
    val secondary = p.secondaryHex.toInt()
    val accent = p.accentHex.toInt()

    // Deep ocean blue gradient cached per size & palette
    val oceanKey = "${p.name}|$width|$height"
    val oceanShader =
      if (cachedOceanShader != null && cachedOceanKey == oceanKey) {
        cachedOceanShader!!
      } else {
        val oceanTop = blendColor(Color.rgb(22, 132, 194), secondary, 0.16f)
        val oceanMid = blendColor(Color.rgb(10, 82, 134), p.primaryHex.toInt(), 0.10f)
        val oceanBot = Color.rgb(4, 36, 68)
        LinearGradient(
          0f,
          0f,
          0f,
          height,
          intArrayOf(oceanTop, oceanMid, oceanBot),
          floatArrayOf(0f, 0.52f, 1f),
          Shader.TileMode.CLAMP,
        ).also {
          cachedOceanKey = oceanKey
          cachedOceanShader = it
        }
      }
    fillPaint.alpha = 255
    fillPaint.shader = oceanShader
    canvas.drawRect(0f, 0f, width, height, fillPaint)
    fillPaint.shader = null

    // Underwater sunlit shimmer shafts
    for (ray in 0..2) {
      val rx = width * (0.22f + ray * 0.28f) + sin(timeSec * 0.35f + ray) * 28f
      fillPaint.shader =
        RadialGradient(
          rx,
          height * 0.16f,
          minOf(width, height) * 0.55f,
          Color.argb(46, 168, 236, 255),
          Color.TRANSPARENT,
          Shader.TileMode.CLAMP,
        )
      canvas.drawCircle(rx, height * 0.16f, minOf(width, height) * 0.55f, fillPaint)
    }
    fillPaint.shader = null

    // Multi-layer translucent ocean swells with crest glints
    val waveCount = (5 * config.density).toInt().coerceIn(3, 8)
    for (i in 0 until waveCount) {
      val ratio = i.toFloat() / waveCount
      val baseY = height * (0.22f + ratio * 0.64f)
      val amp = height * (0.022f + ratio * 0.014f)
      val freq = 2.6f + i * 0.65f
      val speed = (0.85f + i * 0.24f) * config.speed

      wavePath.reset()
      wavePath.moveTo(0f, height)
      wavePath.lineTo(0f, baseY)
      val segs = 28
      for (s in 0..segs) {
        val t = s.toFloat() / segs
        val x = t * width
        val y =
          baseY +
            sin(t * freq * 3.14f + timeSec * speed + i) * amp +
            cos(t * (freq * 0.6f) * 3.14f - timeSec * speed * 0.7f) * (amp * 0.45f)
        wavePath.lineTo(x, y)
      }
      wavePath.lineTo(width, height)
      wavePath.close()

      val layerBlue =
        if (i % 2 == 0) Color.rgb(18, 122, 178) else blendColor(Color.rgb(12, 92, 148), secondary, 0.2f)
      fillPaint.color =
        Color.argb((34 + i * 11).coerceAtMost(105), Color.red(layerBlue), Color.green(layerBlue), Color.blue(layerBlue))
      canvas.drawPath(wavePath, fillPaint)

      // Sunlit foam/refraction crest line
      strokePaint.color = Color.argb(85, 195, 242, 255)
      strokePaint.strokeWidth = 2.1f
      canvas.drawPath(wavePath, strokePaint)
    }

    // Organic undulating water ripples (not rigid circles)
    val crestCol = blendColor(Color.rgb(175, 240, 255), accent, 0.35f)
    for (ripple in ripples) {
      WaterSurfaceDrawer.drawOrganicWaterRipple(
        canvas = canvas,
        ripple = ripple,
        timeSec = timeSec,
        crestColor = crestCol,
        strokePaint = strokePaint,
        fillPaint = fillPaint,
        path = wavePath,
        perspectiveYScale = 0.68f,
      )
    }
  }

  private fun blendColor(c1: Int, c2: Int, ratio: Float): Int {
    val t = ratio.coerceIn(0f, 1f)
    val r = (Color.red(c1) * (1f - t) + Color.red(c2) * t).toInt().coerceIn(0, 255)
    val g = (Color.green(c1) * (1f - t) + Color.green(c2) * t).toInt().coerceIn(0, 255)
    val b = (Color.blue(c1) * (1f - t) + Color.blue(c2) * t).toInt().coerceIn(0, 255)
    return Color.rgb(r, g, b)
  }

  fun drawParticleField(
    canvas: Canvas,
    width: Float,
    height: Float,
    config: WallpaperConfig,
    ripples: List<WaterRipple>,
  ) {
    val pal = config.palette
    fillPaint.alpha = 255
    fillPaint.shader = getOrBuildBgShader(pal, width, height, diagonal = true)
    canvas.drawRect(0f, 0f, width, height, fillPaint)
    fillPaint.shader = null

    val c0 = pal.primaryHex.toInt()
    val c1 = pal.secondaryHex.toInt()
    val c2 = pal.accentHex.toInt()
    val linkDist = minOf(width, height) * 0.16f

    // Constellation links between close particles
    strokePaint.strokeWidth = 1.6f
    val count = particles.size
    for (i in 0 until count) {
      val a = particles[i]
      for (j in i + 1 until count) {
        val b = particles[j]
        val dx = a.x - b.x
        val dy = a.y - b.y
        val dSq = dx * dx + dy * dy
        if (dSq < linkDist * linkDist) {
          val d = kotlin.math.sqrt(dSq)
          val alpha = ((1f - d / linkDist) * 75f).toInt().coerceIn(0, 90)
          val c = when (a.hueSlot) {
            0 -> c0
            1 -> c1
            else -> c2
          }
          strokePaint.color = Color.argb(alpha, Color.red(c), Color.green(c), Color.blue(c))
          canvas.drawLine(a.x, a.y, b.x, b.y, strokePaint)
        }
      }
    }

    // Glowing particles (zero per-frame shader allocations!)
    for (p in particles) {
      val pulse = 0.72f + 0.28f * sin(p.phase)
      val c = when (p.hueSlot) {
        0 -> c0
        1 -> c1
        else -> c2
      }
      val r = Color.red(c)
      val g = Color.green(c)
      val b = Color.blue(c)
      val baseA = p.baseAlpha * pulse

      fillPaint.color = Color.argb((34 * baseA).toInt().coerceIn(0, 255), r, g, b)
      canvas.drawCircle(p.x, p.y, p.radius * 3.0f, fillPaint)

      fillPaint.color = Color.argb((74 * baseA).toInt().coerceIn(0, 255), r, g, b)
      canvas.drawCircle(p.x, p.y, p.radius * 1.8f, fillPaint)

      fillPaint.color = Color.argb((225 * baseA).toInt().coerceIn(0, 255), r, g, b)
      canvas.drawCircle(p.x, p.y, p.radius, fillPaint)
    }

    for (ripple in ripples) {
      WaterSurfaceDrawer.drawOrganicWaterRipple(
        canvas = canvas,
        ripple = ripple,
        timeSec = 0f,
        crestColor = c2,
        strokePaint = strokePaint,
        fillPaint = fillPaint,
        path = wavePath,
        perspectiveYScale = 0.85f,
      )
    }
  }

  fun drawAuroraGradient(
    canvas: Canvas,
    width: Float,
    height: Float,
    timeSec: Float,
    config: WallpaperConfig,
    ripples: List<WaterRipple>,
  ) {
    val pal = config.palette
    fillPaint.alpha = 255
    fillPaint.shader = getOrBuildBgShader(pal, width, height, diagonal = false)
    canvas.drawRect(0f, 0f, width, height, fillPaint)
    fillPaint.shader = null

    val t = timeSec * config.speed
    val c0 = pal.primaryHex.toInt()
    val c1 = pal.secondaryHex.toInt()
    val c2 = pal.accentHex.toInt()
    val blobCount = (4 * config.density).toInt().coerceIn(3, 6)
    val baseR = maxOf(width, height) * 0.48f

    for (i in 0 until blobCount) {
      val cx = width * (0.25f + 0.5f * (0.5f + 0.5f * sin(t * (0.28f + i * 0.08f) + i * 1.9f)))
      val cy = height * (0.2f + 0.6f * (0.5f + 0.5f * cos(t * (0.22f + i * 0.07f) + i * 1.3f)))
      val c = when (i % 3) {
        0 -> c0
        1 -> c1
        else -> c2
      }
      val r = Color.red(c)
      val g = Color.green(c)
      val b = Color.blue(c)
      fillPaint.color = Color.argb(32, r, g, b)
      canvas.drawCircle(cx, cy, baseR, fillPaint)
      fillPaint.color = Color.argb(46, r, g, b)
      canvas.drawCircle(cx, cy, baseR * 0.64f, fillPaint)
      fillPaint.color = Color.argb(56, r, g, b)
      canvas.drawCircle(cx, cy, baseR * 0.36f, fillPaint)
    }

    // Silk aurora curtains
    val ribbonCount = 3
    for (r in 0 until ribbonCount) {
      val baseY = height * (0.30f + r * 0.18f)
      wavePath.reset()
      wavePath.moveTo(0f, baseY)
      for (s in 0..24) {
        val ratio = s / 24f
        val x = ratio * width
        val y = baseY + sin(ratio * 5f + t * (0.9f + r * 0.25f) + r) * (height * 0.06f)
        wavePath.lineTo(x, y)
      }
      val c = when (r % 3) {
        0 -> c0
        1 -> c1
        else -> c2
      }
      strokePaint.color = Color.argb(72, Color.red(c), Color.green(c), Color.blue(c))
      strokePaint.strokeWidth = height * 0.032f
      canvas.drawPath(wavePath, strokePaint)
    }

    for (ripple in ripples) {
      WaterSurfaceDrawer.drawOrganicWaterRipple(
        canvas = canvas,
        ripple = ripple,
        timeSec = timeSec,
        crestColor = pal.accentHex.toInt(),
        strokePaint = strokePaint,
        fillPaint = fillPaint,
        path = wavePath,
        perspectiveYScale = 0.85f,
      )
    }
  }
}
