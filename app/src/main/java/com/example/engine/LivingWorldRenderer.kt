package com.example.engine

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import com.example.model.ColorPalettePreset
import com.example.model.WallpaperConfig
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.random.Random

internal class LivingWorldRenderer {
  private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
  private val strokePaint =
    Paint(Paint.ANTI_ALIAS_FLAG).apply {
      style = Paint.Style.STROKE
      strokeCap = Paint.Cap.ROUND
      strokeJoin = Paint.Join.ROUND
    }

  private val tempPath = Path()
  private val spineX = FloatArray(10)
  private val spineY = FloatArray(10)
  private val leftX = FloatArray(10)
  private val leftY = FloatArray(10)
  private val rightX = FloatArray(10)
  private val rightY = FloatArray(10)

  private val kois = mutableListOf<KoiFish>()
  private val lilyPads = mutableListOf<LilyPad>()
  private val creatures = mutableListOf<SkyCreature>()
  private val walkers = mutableListOf<WalkerPerson>()

  private var initializedWidth = 0f
  private var initializedHeight = 0f
  private var lastDensity = -1f

  fun ensurePopulated(width: Float, height: Float, density: Float) {
    if (width <= 0f || height <= 0f) return
    val needResize = initializedWidth != width || initializedHeight != height
    val needDensity = kotlin.math.abs(lastDensity - density) > 0.15f
    if (!needResize && !needDensity && kois.isNotEmpty()) return

    initializedWidth = width
    initializedHeight = height
    lastDensity = density
    val rng = Random(4242)

    // Populate Koi Pond
    kois.clear()
    val koiCount = (5 * density).toInt().coerceIn(3, 9)
    val koiColors =
      listOf(
        Pair(Color.rgb(255, 107, 53), Color.rgb(255, 245, 235)), // Kohaku Orange/White
        Pair(Color.rgb(255, 196, 61), Color.rgb(255, 248, 220)), // Gold Ogon
        Pair(Color.rgb(39, 216, 132), Color.rgb(180, 255, 235)), // Emerald Spirit
        Pair(Color.rgb(240, 112, 107), Color.rgb(255, 255, 255)), // Coral Red/White
        Pair(Color.rgb(63, 216, 238), Color.rgb(220, 248, 255)), // Cyan Pearl
      )
    val baseDim = minOf(width, height)
    for (i in 0 until koiCount) {
      val (c1, c2) = koiColors[i % koiColors.size]
      val size = baseDim * (0.068f + rng.nextFloat() * 0.036f)
      val baseSpd = baseDim * (0.08f + rng.nextFloat() * 0.05f)
      val angle = rng.nextFloat() * (2f * PI.toFloat())
      kois.add(
        KoiFish(
          x = width * (0.15f + rng.nextFloat() * 0.7f),
          y = height * (0.15f + rng.nextFloat() * 0.7f),
          angle = angle,
          targetAngle = angle,
          speed = baseSpd,
          baseSpeed = baseSpd,
          size = size,
          phase = rng.nextFloat() * 6.28f,
          primaryColor = c1,
          secondaryColor = c2,
          patternSeed = i,
        )
      )
    }

    lilyPads.clear()
    val padCount = (4 * density).toInt().coerceIn(2, 6)
    for (i in 0 until padCount) {
      lilyPads.add(
        LilyPad(
          x = width * (0.12f + rng.nextFloat() * 0.76f),
          y = height * (0.14f + rng.nextFloat() * 0.72f),
          radius = baseDim * (0.055f + rng.nextFloat() * 0.04f),
          rotation = rng.nextFloat() * 360f,
          driftPhase = rng.nextFloat() * 6.28f,
          hasFlower = i % 2 == 0,
          flowerHue = i % 3,
        )
      )
    }

    // Populate Sky Flock
    creatures.clear()
    val creatureCount = (14 * density).toInt().coerceIn(7, 24)
    for (i in 0 until creatureCount) {
      val isButterfly = i % 3 != 0
      creatures.add(
        SkyCreature(
          x = rng.nextFloat() * width,
          y = height * (0.12f + rng.nextFloat() * 0.62f),
          vx = (if (isButterfly) 28f else 62f) * (0.7f + rng.nextFloat() * 0.6f),
          vy = (rng.nextFloat() - 0.5f) * 24f,
          size = baseDim * (if (isButterfly) 0.022f else 0.028f) * (0.8f + rng.nextFloat() * 0.5f),
          wingPhase = rng.nextFloat() * 6.28f,
          wingSpeed = if (isButterfly) 7.5f + rng.nextFloat() * 3f else 5.2f + rng.nextFloat() * 2f,
          isButterfly = isButterfly,
          colorIndex = i % 4,
        )
      )
    }

    // Populate Walkers (Rainy Stroll)
    walkers.clear()
    val walkerCount = (2 * density).toInt().coerceIn(1, 4)
    val umbrellaColors =
      listOf(
        Color.rgb(39, 216, 132),
        Color.rgb(63, 216, 238),
        Color.rgb(240, 112, 107),
        Color.rgb(227, 179, 65),
      )
    for (i in 0 until walkerCount) {
      val dir = if (i % 2 == 0) 1f else -1f
      walkers.add(
        WalkerPerson(
          x = width * (0.18f + 0.3f * i),
          yRatio = 0.72f + (i % 2) * 0.055f,
          direction = dir,
          speed = width * (0.065f + (i % 3) * 0.015f),
          walkPhase = rng.nextFloat() * 6.28f,
          scale = 0.88f + (i % 2) * 0.18f,
          umbrellaColor = umbrellaColors[i % umbrellaColors.size],
        )
      )
    }
  }

  fun onTap(x: Float, y: Float) {
    // Koi react gracefully: nearby koi swim out briefly, distant koi curve curiously toward splash
    for (koi in kois) {
      val dx = koi.x - x
      val dy = koi.y - y
      val dist = hypot(dx, dy)
      if (dist < 240f) {
        koi.targetAngle = atan2(dy, dx)
        koi.burstTimer = 1.1f
      } else if (dist < 620f) {
        koi.targetAngle = atan2(-dy, -dx)
        koi.burstTimer = 0.45f
      }
    }

    // Sky creatures flutter away from immediate tap or swirl around
    for (c in creatures) {
      val dx = c.x - x
      val dy = c.y - y
      val dist = hypot(dx, dy).coerceAtLeast(1f)
      if (dist < 340f) {
        val push = (1f - dist / 340f) * 180f
        c.vx += (dx / dist) * push
        c.vy += (dy / dist) * push - 45f
        c.scatterTimer = 1.2f
      }
    }

    // Walkers subtly quicken step for a moment if tapped nearby
    for (w in walkers) {
      if (kotlin.math.abs(w.x - x) < 220f) {
        w.walkPhase += 0.35f
      }
    }
  }

  fun updateKoiPond(dt: Float, width: Float, height: Float, config: WallpaperConfig) {
    val speedMul = config.speed
    for (pad in lilyPads) {
      pad.driftPhase += dt * 0.45f * speedMul
    }
    for (koi in kois) {
      if (koi.burstTimer > 0f) {
        koi.burstTimer = (koi.burstTimer - dt).coerceAtLeast(0f)
      }
      val desiredSpeed = koi.baseSpeed * speedMul * (1f + koi.burstTimer * 1.45f)
      koi.speed += (desiredSpeed - koi.speed) * (dt * 4f).coerceAtMost(1f)

      // Gentle wandering
      koi.targetAngle += (sin(koi.phase * 0.17f) * 0.55f) * dt * speedMul

      // Soft boundary steering so fish stay gracefully inside the pond
      val margin = minOf(width, height) * 0.12f
      if (koi.x < margin || koi.x > width - margin || koi.y < margin || koi.y > height - margin) {
        val centerAngle = atan2(height * 0.5f - koi.y, width * 0.5f - koi.x)
        koi.targetAngle = lerpAngle(koi.targetAngle, centerAngle, (dt * 2.5f).coerceAtMost(1f))
      }

      koi.angle = lerpAngle(koi.angle, koi.targetAngle, (dt * 2.8f * speedMul).coerceAtMost(1f))
      koi.x += cos(koi.angle) * koi.speed * dt
      koi.y += sin(koi.angle) * koi.speed * dt
      koi.phase += dt * (4.8f + koi.burstTimer * 5f) * speedMul
    }
  }

  fun drawKoiPond(
    canvas: Canvas,
    width: Float,
    height: Float,
    timeSec: Float,
    palette: ColorPalettePreset,
    ripples: List<WaterRipple>,
  ) {
    // Deep pond gradient
    fillPaint.shader =
      LinearGradient(
        0f,
        0f,
        0f,
        height,
        palette.bgTopHex.toInt(),
        palette.bgBottomHex.toInt(),
        Shader.TileMode.CLAMP,
      )
    canvas.drawRect(0f, 0f, width, height, fillPaint)
    fillPaint.shader = null

    // Soft underwater caustic light patches
    val primary = palette.primaryHex.toInt()
    val secondary = palette.secondaryHex.toInt()
    for (i in 0..3) {
      val cx = width * (0.22f + 0.2f * i) + sin(timeSec * 0.35f + i) * 45f
      val cy = height * (0.25f + (i % 2) * 0.42f) + cos(timeSec * 0.28f + i * 1.4f) * 35f
      val r = minOf(width, height) * 0.36f
      fillPaint.shader =
        RadialGradient(
          cx,
          cy,
          r,
          Color.argb(32, Color.red(secondary), Color.green(secondary), Color.blue(secondary)),
          Color.TRANSPARENT,
          Shader.TileMode.CLAMP,
        )
      canvas.drawCircle(cx, cy, r, fillPaint)
    }
    fillPaint.shader = null

    // Draw Koi shadows first, then Koi bodies
    for (koi in kois) {
      drawSingleKoi(canvas, koi, isShadow = true)
    }
    for (koi in kois) {
      drawSingleKoi(canvas, koi, isShadow = false)
    }

    // Draw water ripples above fish, below lily pads
    for (ripple in ripples) {
      val color = if (ripple.isRainRipple) Color.WHITE else primary
      strokePaint.color =
        Color.argb(
          (ripple.alpha * 190).toInt().coerceIn(0, 255),
          Color.red(color),
          Color.green(color),
          Color.blue(color),
        )
      strokePaint.strokeWidth = ripple.strokeWidth
      canvas.drawCircle(ripple.x, ripple.y, ripple.radius, strokePaint)
    }

    // Draw floating lily pads & lotus flowers
    for (pad in lilyPads) {
      val px = pad.x + sin(pad.driftPhase) * 10f
      val py = pad.y + cos(pad.driftPhase * 0.8f) * 8f

      // Pad shadow
      fillPaint.color = Color.argb(55, 0, 0, 0)
      canvas.drawCircle(px + 6f, py + 10f, pad.radius, fillPaint)

      // Pad leaf with characteristic V-notch
      fillPaint.color = Color.argb(215, 22, 86, 62)
      val oval = RectF(px - pad.radius, py - pad.radius, px + pad.radius, py + pad.radius)
      canvas.drawArc(oval, pad.rotation + 18f, 324f, true, fillPaint)

      // Subtle leaf veins
      strokePaint.color = Color.argb(80, 120, 220, 175)
      strokePaint.strokeWidth = 2f
      for (v in 0..4) {
        val a = Math.toRadians((pad.rotation + 48f + v * 62f).toDouble()).toFloat()
        canvas.drawLine(px, py, px + cos(a) * pad.radius * 0.78f, py + sin(a) * pad.radius * 0.78f, strokePaint)
      }

      if (pad.hasFlower) {
        val fx = px + pad.radius * 0.25f
        val fy = py - pad.radius * 0.15f
        val petalColor =
          when (pad.flowerHue) {
            0 -> Color.rgb(255, 182, 203)
            1 -> Color.rgb(245, 250, 246)
            else -> Color.rgb(255, 214, 153)
          }
        val petalLen = pad.radius * 0.42f
        for (p in 0..7) {
          canvas.save()
          canvas.translate(fx, fy)
          canvas.rotate(p * 45f + sin(pad.driftPhase) * 4f)
          fillPaint.color = petalColor
          canvas.drawOval(RectF(-petalLen * 0.28f, -petalLen, petalLen * 0.28f, 0f), fillPaint)
          canvas.restore()
        }
        fillPaint.color = Color.rgb(255, 210, 76)
        canvas.drawCircle(fx, fy, pad.radius * 0.12f, fillPaint)
      }
    }
  }

  private fun drawSingleKoi(canvas: Canvas, koi: KoiFish, isShadow: Boolean) {
    val segCount = 9
    val segLen = koi.size * 0.18f
    val shadowOffset = if (isShadow) koi.size * 0.18f else 0f

    // Build spine from head backwards
    spineX[0] = koi.x + shadowOffset * 0.6f
    spineY[0] = koi.y + shadowOffset
    var currAngle = koi.angle + PI.toFloat()

    val widthProfile = floatArrayOf(0.24f, 0.30f, 0.28f, 0.23f, 0.18f, 0.13f, 0.08f, 0.05f, 0.02f)

    for (i in 1 until segCount) {
      val wave = sin(koi.phase - i * 0.58f) * (0.14f + i * 0.055f)
      val segAngle = currAngle + wave
      spineX[i] = spineX[i - 1] + cos(segAngle) * segLen
      spineY[i] = spineY[i - 1] + sin(segAngle) * segLen
    }

    for (i in 0 until segCount) {
      val tangent =
        if (i == 0) {
          koi.angle
        } else {
          atan2(spineY[i - 1] - spineY[i], spineX[i - 1] - spineX[i])
        }
      val perp = tangent + (PI.toFloat() / 2f)
      val halfW = koi.size * widthProfile[i]
      leftX[i] = spineX[i] + cos(perp) * halfW
      leftY[i] = spineY[i] + sin(perp) * halfW
      rightX[i] = spineX[i] - cos(perp) * halfW
      rightY[i] = spineY[i] - sin(perp) * halfW
    }

    // Pectoral fins
    val finAngleBase = koi.angle
    val finWave = sin(koi.phase) * 0.28f
    fillPaint.color =
      if (isShadow) {
        Color.argb(40, 0, 0, 0)
      } else {
        Color.argb(175, Color.red(koi.secondaryColor), Color.green(koi.secondaryColor), Color.blue(koi.secondaryColor))
      }

    for (side in listOf(-1f, 1f)) {
      val fx = spineX[2]
      val fy = spineY[2]
      val fa = finAngleBase + side * (1.85f + finWave * side)
      tempPath.reset()
      tempPath.moveTo(fx, fy)
      tempPath.quadTo(
        fx + cos(fa - side * 0.35f) * koi.size * 0.38f,
        fy + sin(fa - side * 0.35f) * koi.size * 0.38f,
        fx + cos(fa) * koi.size * 0.42f,
        fy + sin(fa) * koi.size * 0.42f,
      )
      tempPath.quadTo(
        fx + cos(fa + side * 0.35f) * koi.size * 0.22f,
        fy + sin(fa + side * 0.35f) * koi.size * 0.22f,
        fx,
        fy,
      )
      canvas.drawPath(tempPath, fillPaint)
    }

    // Tail fin
    val tailX = spineX[segCount - 1]
    val tailY = spineY[segCount - 1]
    val tailDir = atan2(spineY[segCount - 1] - spineY[segCount - 3], spineX[segCount - 1] - spineX[segCount - 3])
    val tailSweep = koi.size * 0.42f
    tempPath.reset()
    tempPath.moveTo(tailX, tailY)
    tempPath.quadTo(
      tailX + cos(tailDir - 0.5f) * tailSweep * 0.7f,
      tailY + sin(tailDir - 0.5f) * tailSweep * 0.7f,
      tailX + cos(tailDir - 0.38f) * tailSweep,
      tailY + sin(tailDir - 0.38f) * tailSweep,
    )
    tempPath.quadTo(
      tailX + cos(tailDir) * tailSweep * 0.48f,
      tailY + sin(tailDir) * tailSweep * 0.48f,
      tailX + cos(tailDir + 0.38f) * tailSweep,
      tailY + sin(tailDir + 0.38f) * tailSweep,
    )
    tempPath.quadTo(
      tailX + cos(tailDir + 0.5f) * tailSweep * 0.7f,
      tailY + sin(tailDir + 0.5f) * tailSweep * 0.7f,
      tailX,
      tailY,
    )
    canvas.drawPath(tempPath, fillPaint)

    // Main body contour
    tempPath.reset()
    val headTipX = spineX[0] + cos(koi.angle) * koi.size * 0.16f
    val headTipY = spineY[0] + sin(koi.angle) * koi.size * 0.16f
    tempPath.moveTo(headTipX, headTipY)
    for (i in 0 until segCount) {
      tempPath.lineTo(leftX[i], leftY[i])
    }
    for (i in segCount - 1 downTo 0) {
      tempPath.lineTo(rightX[i], rightY[i])
    }
    tempPath.close()

    fillPaint.color = if (isShadow) Color.argb(46, 0, 0, 0) else koi.secondaryColor
    canvas.drawPath(tempPath, fillPaint)

    if (!isShadow) {
      // Koi color patches
      fillPaint.color = koi.primaryColor
      val patchIndices = if (koi.patternSeed % 2 == 0) intArrayOf(1, 3, 5) else intArrayOf(0, 2, 4)
      for (idx in patchIndices) {
        val r = koi.size * widthProfile[idx] * 0.85f
        canvas.drawCircle(spineX[idx], spineY[idx], r, fillPaint)
      }

      // Eyes
      fillPaint.color = Color.rgb(18, 22, 24)
      val eyeOffset = koi.size * 0.14f
      val perp = koi.angle + (PI.toFloat() / 2f)
      val eyeBaseX = spineX[0] + cos(koi.angle) * koi.size * 0.04f
      val eyeBaseY = spineY[0] + sin(koi.angle) * koi.size * 0.04f
      canvas.drawCircle(eyeBaseX + cos(perp) * eyeOffset, eyeBaseY + sin(perp) * eyeOffset, koi.size * 0.035f, fillPaint)
      canvas.drawCircle(eyeBaseX - cos(perp) * eyeOffset, eyeBaseY - sin(perp) * eyeOffset, koi.size * 0.035f, fillPaint)
    }
  }

  fun updateSkyFlock(dt: Float, width: Float, height: Float, config: WallpaperConfig, isRaining: Boolean) {
    val speedMul = config.speed
    val windBoost = if (isRaining) 1.25f else 1f
    for (c in creatures) {
      if (c.scatterTimer > 0f) {
        c.scatterTimer = (c.scatterTimer - dt).coerceAtLeast(0f)
      }
      val targetVx = (if (c.isButterfly) 30f else 68f) * speedMul * windBoost
      c.vx += (targetVx - c.vx) * (dt * 1.4f).coerceAtMost(1f)
      c.vy += (sin(c.wingPhase * 0.35f) * 28f - c.vy) * (dt * 1.8f).coerceAtMost(1f)

      c.x += c.vx * dt
      c.y += c.vy * dt
      c.wingPhase += dt * c.wingSpeed * speedMul * (1f + c.scatterTimer * 0.8f)

      if (c.x > width + c.size * 3f) {
        c.x = -c.size * 3f
        c.y = height * (0.12f + ((c.y / height + 0.27f) % 0.6f))
      } else if (c.x < -c.size * 4f) {
        c.x = width + c.size * 2f
      }
      if (c.y < height * 0.06f) c.y = height * 0.06f
      if (c.y > height * 0.78f) c.y = height * 0.78f
    }
  }

  fun drawSkyFlock(
    canvas: Canvas,
    width: Float,
    height: Float,
    timeSec: Float,
    palette: ColorPalettePreset,
    ripples: List<WaterRipple>,
  ) {
    fillPaint.shader =
      LinearGradient(
        0f,
        0f,
        0f,
        height,
        palette.bgTopHex.toInt(),
        palette.bgBottomHex.toInt(),
        Shader.TileMode.CLAMP,
      )
    canvas.drawRect(0f, 0f, width, height, fillPaint)
    fillPaint.shader = null

    val primary = palette.primaryHex.toInt()
    val secondary = palette.secondaryHex.toInt()
    val accent = palette.accentHex.toInt()

    // Glowing moon / sun halo
    val orbX = width * 0.74f
    val orbY = height * 0.22f
    val orbR = minOf(width, height) * 0.16f
    fillPaint.shader =
      RadialGradient(
        orbX,
        orbY,
        orbR * 2.1f,
        Color.argb(95, Color.red(accent), Color.green(accent), Color.blue(accent)),
        Color.TRANSPARENT,
        Shader.TileMode.CLAMP,
      )
    canvas.drawCircle(orbX, orbY, orbR * 2.1f, fillPaint)
    fillPaint.shader = null
    fillPaint.color = Color.argb(215, Color.red(accent), Color.green(accent), Color.blue(accent))
    canvas.drawCircle(orbX, orbY, orbR * 0.42f, fillPaint)

    // Layered rolling hills with gentle wind sway
    drawHillLayer(canvas, width, height, 0.68f, 0.04f, timeSec * 0.35f, Color.argb(145, 16, 40, 34))
    drawHillLayer(canvas, width, height, 0.77f, 0.032f, timeSec * 0.5f + 1.4f, Color.argb(210, 11, 27, 22))
    drawHillLayer(canvas, width, height, 0.86f, 0.024f, timeSec * 0.7f + 2.6f, Color.argb(255, 7, 16, 13))

    // Touch wind rings
    for (ripple in ripples) {
      strokePaint.color =
        Color.argb((ripple.alpha * 130).toInt().coerceIn(0, 255), Color.red(secondary), Color.green(secondary), Color.blue(secondary))
      strokePaint.strokeWidth = ripple.strokeWidth
      canvas.drawCircle(ripple.x, ripple.y, ripple.radius, strokePaint)
    }

    // Butterflies & Birds
    val paletteColors = intArrayOf(primary, secondary, accent, Color.rgb(255, 196, 107))
    for (c in creatures) {
      val color = paletteColors[c.colorIndex % paletteColors.size]
      val flap = sin(c.wingPhase)
      if (c.isButterfly) {
        val wingSpread = 0.35f + 0.65f * kotlin.math.abs(flap)
        canvas.save()
        canvas.translate(c.x, c.y)
        canvas.rotate((c.vy * 0.12f).coerceIn(-18f, 18f))

        fillPaint.color = Color.argb(210, Color.red(color), Color.green(color), Color.blue(color))
        // Upper & lower wings
        val w = c.size * wingSpread
        val h = c.size * 0.85f
        canvas.drawOval(RectF(-w * 1.15f, -h, 0f, h * 0.15f), fillPaint)
        canvas.drawOval(RectF(0f, -h, w * 1.15f, h * 0.15f), fillPaint)
        fillPaint.color = Color.argb(165, Color.red(accent), Color.green(accent), Color.blue(accent))
        canvas.drawOval(RectF(-w * 0.82f, 0f, 0f, h * 0.85f), fillPaint)
        canvas.drawOval(RectF(0f, 0f, w * 0.82f, h * 0.85f), fillPaint)
        canvas.restore()
      } else {
        // Stylized soaring bird
        strokePaint.color = Color.argb(225, Color.red(accent), Color.green(accent), Color.blue(accent))
        strokePaint.strokeWidth = (c.size * 0.14f).coerceAtLeast(2.4f)
        val wingY = flap * c.size * 0.68f
        tempPath.reset()
        tempPath.moveTo(c.x - c.size * 1.25f, c.y - wingY)
        tempPath.quadTo(c.x - c.size * 0.55f, c.y - wingY * 0.65f - c.size * 0.25f, c.x, c.y)
        tempPath.quadTo(c.x + c.size * 0.55f, c.y - wingY * 0.65f - c.size * 0.25f, c.x + c.size * 1.25f, c.y - wingY)
        canvas.drawPath(tempPath, strokePaint)
      }
    }
  }

  private fun drawHillLayer(
    canvas: Canvas,
    width: Float,
    height: Float,
    baseYRatio: Float,
    ampRatio: Float,
    phase: Float,
    color: Int,
  ) {
    tempPath.reset()
    val baseY = height * baseYRatio
    val amp = height * ampRatio
    tempPath.moveTo(0f, height)
    tempPath.lineTo(0f, baseY)
    val steps = 14
    for (i in 0..steps) {
      val t = i.toFloat() / steps
      val x = t * width
      val y = baseY + sin(t * 4.2f + phase) * amp + cos(t * 2.1f - phase * 0.5f) * amp * 0.5f
      tempPath.lineTo(x, y)
    }
    tempPath.lineTo(width, height)
    tempPath.close()
    fillPaint.color = color
    canvas.drawPath(tempPath, fillPaint)
  }

  fun updateRainyStroll(dt: Float, width: Float, config: WallpaperConfig) {
    val speedMul = config.speed
    for (w in walkers) {
      w.x += w.direction * w.speed * speedMul * dt
      w.walkPhase += dt * 5.2f * speedMul
      val pad = width * 0.14f
      if (w.x > width + pad && w.direction > 0f) {
        w.x = -pad
      } else if (w.x < -pad && w.direction < 0f) {
        w.x = width + pad
      }
    }
  }

  fun drawRainyStroll(
    canvas: Canvas,
    width: Float,
    height: Float,
    timeSec: Float,
    palette: ColorPalettePreset,
    isRaining: Boolean,
    ripples: List<WaterRipple>,
  ) {
    fillPaint.shader =
      LinearGradient(
        0f,
        0f,
        0f,
        height,
        palette.bgTopHex.toInt(),
        palette.bgBottomHex.toInt(),
        Shader.TileMode.CLAMP,
      )
    canvas.drawRect(0f, 0f, width, height, fillPaint)
    fillPaint.shader = null

    val horizonY = height * 0.72f
    val primary = palette.primaryHex.toInt()
    val secondary = palette.secondaryHex.toInt()
    val accent = palette.accentHex.toInt()

    // Distant minimalist skyline silhouettes
    fillPaint.color = Color.argb(145, 9, 17, 15)
    val bCount = 9
    val bw = width / bCount
    for (i in 0 until bCount) {
      val bh = height * (0.14f + ((i * 37) % 19) * 0.011f)
      canvas.drawRect(i * bw + 2f, horizonY - bh, (i + 1) * bw - 2f, horizonY, fillPaint)
    }

    // Warm glowing streetlamps + wet ground reflections
    val lampPositions = floatArrayOf(width * 0.24f, width * 0.76f)
    for (lx in lampPositions) {
      val ly = horizonY - height * 0.24f
      strokePaint.color = Color.argb(180, 40, 62, 54)
      strokePaint.strokeWidth = 5f
      canvas.drawLine(lx, horizonY, lx, ly, strokePaint)

      fillPaint.shader =
        RadialGradient(
          lx,
          ly,
          height * 0.16f,
          Color.argb(135, 255, 214, 130),
          Color.TRANSPARENT,
          Shader.TileMode.CLAMP,
        )
      canvas.drawCircle(lx, ly, height * 0.16f, fillPaint)
      fillPaint.shader = null

      fillPaint.color = Color.rgb(255, 224, 150)
      canvas.drawCircle(lx, ly, 7f, fillPaint)

      // Shimmering reflection on wet pavement
      for (r in 0..5) {
        val ry = horizonY + 14f + r * 22f
        val rw = 16f + r * 11f + sin(timeSec * 3f + r) * 6f
        fillPaint.color = Color.argb((75 - r * 10).coerceAtLeast(12), 255, 214, 130)
        canvas.drawRoundRect(RectF(lx - rw, ry, lx + rw, ry + 6f), 4f, 4f, fillPaint)
      }
    }

    // Wet street surface
    fillPaint.shader =
      LinearGradient(
        0f,
        horizonY,
        0f,
        height,
        Color.argb(215, 8, 15, 13),
        Color.argb(255, 4, 8, 7),
        Shader.TileMode.CLAMP,
      )
    canvas.drawRect(0f, horizonY, width, height, fillPaint)
    fillPaint.shader = null

    // Puddle ripples on ground
    for (ripple in ripples) {
      val ry = ripple.y.coerceAtLeast(horizonY + 8f)
      strokePaint.color =
        Color.argb((ripple.alpha * 170).toInt().coerceIn(0, 255), Color.red(secondary), Color.green(secondary), Color.blue(secondary))
      strokePaint.strokeWidth = ripple.strokeWidth * 0.85f
      canvas.save()
      canvas.scale(1.35f, 0.42f, ripple.x, ry)
      canvas.drawCircle(ripple.x, ry, ripple.radius, strokePaint)
      canvas.restore()
    }

    // Articulated walking silhouettes (with umbrella automatically raised when raining!)
    val basePersonHeight = minOf(width, height) * 0.22f
    for (w in walkers) {
      val groundY = height * w.yRatio
      val h = basePersonHeight * w.scale
      drawWalker(canvas, w.x, groundY, h, w.walkPhase, w.direction, isRaining, w.umbrellaColor, accent)
    }

    // Subtle foreground glow accent
    fillPaint.shader =
      LinearGradient(0f, horizonY - 2f, 0f, horizonY + 8f, Color.argb(60, Color.red(primary), Color.green(primary), Color.blue(primary)), Color.TRANSPARENT, Shader.TileMode.CLAMP)
    canvas.drawRect(0f, horizonY - 2f, width, horizonY + 8f, fillPaint)
    fillPaint.shader = null
  }

  private fun drawWalker(
    canvas: Canvas,
    x: Float,
    groundY: Float,
    personH: Float,
    phase: Float,
    dir: Float,
    isRaining: Boolean,
    umbrellaColor: Int,
    rimColor: Int,
  ) {
    val bob = kotlin.math.abs(sin(phase)) * personH * 0.03f
    val hipY = groundY - personH * 0.46f - bob
    val shoulderY = groundY - personH * 0.80f - bob
    val headY = groundY - personH * 0.92f - bob

    // Ground shadow
    fillPaint.color = Color.argb(85, 0, 0, 0)
    canvas.drawOval(RectF(x - personH * 0.22f, groundY - 5f, x + personH * 0.22f, groundY + 7f), fillPaint)

    val silhouetteColor = Color.rgb(18, 28, 25)
    strokePaint.color = silhouetteColor
    strokePaint.strokeWidth = (personH * 0.068f).coerceAtLeast(5f)

    // Legs swinging smoothly
    val stride = sin(phase) * personH * 0.20f * dir
    val lift1 = (cos(phase).coerceAtLeast(0f)) * personH * 0.05f
    val lift2 = ((-cos(phase)).coerceAtLeast(0f)) * personH * 0.05f
    canvas.drawLine(x, hipY, x + stride, groundY - lift1, strokePaint)
    canvas.drawLine(x, hipY, x - stride, groundY - lift2, strokePaint)

    // Torso coat
    strokePaint.strokeWidth = (personH * 0.12f).coerceAtLeast(9f)
    canvas.drawLine(x, shoulderY, x, hipY + personH * 0.04f, strokePaint)

    // Head
    fillPaint.color = silhouetteColor
    canvas.drawCircle(x + dir * personH * 0.02f, headY, personH * 0.078f, fillPaint)

    // Arms & Umbrella
    strokePaint.strokeWidth = (personH * 0.055f).coerceAtLeast(4f)
    if (isRaining) {
      val handX = x + dir * personH * 0.16f
      val handY = shoulderY + personH * 0.12f
      canvas.drawLine(x, shoulderY + personH * 0.03f, handX, handY, strokePaint)

      // Umbrella shaft
      val topY = headY - personH * 0.26f
      strokePaint.color = Color.argb(210, Color.red(rimColor), Color.green(rimColor), Color.blue(rimColor))
      strokePaint.strokeWidth = 3.2f
      canvas.drawLine(handX, handY, handX, topY, strokePaint)

      // Umbrella canopy
      val uRadius = personH * 0.38f
      fillPaint.color = Color.argb(220, Color.red(umbrellaColor), Color.green(umbrellaColor), Color.blue(umbrellaColor))
      canvas.drawArc(
        RectF(handX - uRadius, topY - uRadius * 0.55f, handX + uRadius, topY + uRadius * 0.55f),
        180f,
        180f,
        true,
        fillPaint,
      )
    } else {
      // Relaxed swinging arm during clear weather
      val armSwing = -sin(phase) * personH * 0.14f * dir
      canvas.drawLine(x, shoulderY + personH * 0.03f, x + armSwing, hipY + personH * 0.06f, strokePaint)
    }
  }

  private fun lerpAngle(current: Float, target: Float, t: Float): Float {
    var diff = (target - current) % (2f * PI.toFloat())
    if (diff > PI.toFloat()) diff -= 2f * PI.toFloat()
    if (diff < -PI.toFloat()) diff += 2f * PI.toFloat()
    return current + diff * t
  }
}
