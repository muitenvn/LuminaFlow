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
    fillPaint.shader =
      LinearGradient(0f, 0f, 0f, height, p.bgTopHex.toInt(), p.bgBottomHex.toInt(), Shader.TileMode.CLAMP)
    canvas.drawRect(0f, 0f, width, height, fillPaint)
    fillPaint.shader = null

    val primary = p.primaryHex.toInt()
    val secondary = p.secondaryHex.toInt()
    val accent = p.accentHex.toInt()

    // Multi-layer smooth sine ocean waves
    val waveCount = (5 * config.density).toInt().coerceIn(3, 8)
    for (i in 0 until waveCount) {
      val ratio = i.toFloat() / waveCount
      val baseY = height * (0.28f + ratio * 0.58f)
      val amp = height * (0.025f + ratio * 0.015f)
      val freq = 2.6f + i * 0.7f
      val speed = (0.85f + i * 0.25f) * config.speed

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

      val layerColor = if (i % 2 == 0) primary else secondary
      fillPaint.color =
        Color.argb((28 + i * 11).coerceAtMost(95), Color.red(layerColor), Color.green(layerColor), Color.blue(layerColor))
      canvas.drawPath(wavePath, fillPaint)

      // Crest highlight line
      strokePaint.color = Color.argb(65, Color.red(accent), Color.green(accent), Color.blue(accent))
      strokePaint.strokeWidth = 2.2f
      canvas.drawPath(wavePath, strokePaint)
    }

    // Touch & Wake Ripples
    for (ripple in ripples) {
      val c = if (ripple.isSwimWake || ripple.isFootstepRipple) accent else secondary
      strokePaint.color =
        Color.argb((ripple.alpha * 200).toInt().coerceIn(0, 255), Color.red(c), Color.green(c), Color.blue(c))
      strokePaint.strokeWidth = ripple.strokeWidth
      canvas.drawCircle(ripple.x, ripple.y, ripple.radius, strokePaint)
    }
  }

  fun drawParticleField(
    canvas: Canvas,
    width: Float,
    height: Float,
    config: WallpaperConfig,
    ripples: List<WaterRipple>,
  ) {
    val pal = config.palette
    fillPaint.shader =
      LinearGradient(0f, 0f, width * 0.4f, height, pal.bgTopHex.toInt(), pal.bgBottomHex.toInt(), Shader.TileMode.CLAMP)
    canvas.drawRect(0f, 0f, width, height, fillPaint)
    fillPaint.shader = null

    val colors = intArrayOf(pal.primaryHex.toInt(), pal.secondaryHex.toInt(), pal.accentHex.toInt())
    val linkDist = minOf(width, height) * 0.16f

    // Constellation links between close particles
    strokePaint.strokeWidth = 1.6f
    val count = particles.size
    for (i in 0 until count) {
      val a = particles[i]
      for (j in i + 1 until count) {
        val b = particles[j]
        val d = hypot(a.x - b.x, a.y - b.y)
        if (d < linkDist) {
          val alpha = ((1f - d / linkDist) * 75f).toInt().coerceIn(0, 90)
          val c = colors[a.hueSlot]
          strokePaint.color = Color.argb(alpha, Color.red(c), Color.green(c), Color.blue(c))
          canvas.drawLine(a.x, a.y, b.x, b.y, strokePaint)
        }
      }
    }

    // Glowing particles
    for (p in particles) {
      val pulse = 0.72f + 0.28f * sin(p.phase)
      val c = colors[p.hueSlot]
      val glowR = p.radius * 3.1f
      fillPaint.shader =
        RadialGradient(
          p.x,
          p.y,
          glowR,
          Color.argb((125 * p.baseAlpha * pulse).toInt().coerceIn(0, 255), Color.red(c), Color.green(c), Color.blue(c)),
          Color.TRANSPARENT,
          Shader.TileMode.CLAMP,
        )
      canvas.drawCircle(p.x, p.y, glowR, fillPaint)
      fillPaint.shader = null

      fillPaint.color = Color.argb((220 * p.baseAlpha * pulse).toInt().coerceIn(0, 255), Color.red(c), Color.green(c), Color.blue(c))
      canvas.drawCircle(p.x, p.y, p.radius, fillPaint)
    }

    for (ripple in ripples) {
      val c = pal.accentHex.toInt()
      strokePaint.color =
        Color.argb((ripple.alpha * 145).toInt().coerceIn(0, 255), Color.red(c), Color.green(c), Color.blue(c))
      strokePaint.strokeWidth = ripple.strokeWidth
      canvas.drawCircle(ripple.x, ripple.y, ripple.radius, strokePaint)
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
    fillPaint.shader =
      LinearGradient(0f, 0f, 0f, height, pal.bgTopHex.toInt(), pal.bgBottomHex.toInt(), Shader.TileMode.CLAMP)
    canvas.drawRect(0f, 0f, width, height, fillPaint)
    fillPaint.shader = null

    val t = timeSec * config.speed
    val colors = intArrayOf(pal.primaryHex.toInt(), pal.secondaryHex.toInt(), pal.accentHex.toInt())
    val blobCount = (4 * config.density).toInt().coerceIn(3, 6)
    val baseR = maxOf(width, height) * 0.48f

    for (i in 0 until blobCount) {
      val cx = width * (0.25f + 0.5f * (0.5f + 0.5f * sin(t * (0.28f + i * 0.08f) + i * 1.9f)))
      val cy = height * (0.2f + 0.6f * (0.5f + 0.5f * cos(t * (0.22f + i * 0.07f) + i * 1.3f)))
      val c = colors[i % colors.size]
      fillPaint.shader =
        RadialGradient(
          cx,
          cy,
          baseR,
          Color.argb(125, Color.red(c), Color.green(c), Color.blue(c)),
          Color.TRANSPARENT,
          Shader.TileMode.CLAMP,
        )
      canvas.drawCircle(cx, cy, baseR, fillPaint)
    }
    fillPaint.shader = null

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
      val c = colors[r % colors.size]
      strokePaint.color = Color.argb(72, Color.red(c), Color.green(c), Color.blue(c))
      strokePaint.strokeWidth = height * 0.032f
      canvas.drawPath(wavePath, strokePaint)
    }

    for (ripple in ripples) {
      val c = pal.accentHex.toInt()
      strokePaint.color =
        Color.argb((ripple.alpha * 150).toInt().coerceIn(0, 255), Color.red(c), Color.green(c), Color.blue(c))
      strokePaint.strokeWidth = ripple.strokeWidth
      canvas.drawCircle(ripple.x, ripple.y, ripple.radius, strokePaint)
    }
  }
}
