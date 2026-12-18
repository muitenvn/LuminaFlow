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
import com.example.model.TouchInteractionStyle
import com.example.model.WallpaperConfig
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.floor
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
  private val pebbles = mutableListOf<PondPebble>()
  private val pondBubbles = mutableListOf<PondBubble>()
  private val lilyPads = mutableListOf<LilyPad>()

  private val creatures = mutableListOf<SkyCreature>()
  private val skySparkles = mutableListOf<SkySparkle>()
  private val walkers = mutableListOf<WalkerPerson>()
  private val rainyStrollRenderer = RainyStrollRenderer()

  private var initializedWidth = 0f
  private var initializedHeight = 0f
  private var lastDensity = -1f
  private var lastTapX = -1f
  private var lastTapY = -1f
  private var tapGustTimer = 0f

  fun ensurePopulated(width: Float, height: Float, density: Float) {
    if (width <= 0f || height <= 0f) return
    val needResize = initializedWidth != width || initializedHeight != height
    val needDensity = kotlin.math.abs(lastDensity - density) > 0.15f
    if (!needResize && !needDensity && kois.isNotEmpty()) return

    initializedWidth = width
    initializedHeight = height
    lastDensity = density
    val rng = Random(4242)
    val baseDim = minOf(width, height)

    // Populate riverbed stones for realistic water depth
    pebbles.clear()
    val pebbleCount = (18 * density).toInt().coerceIn(10, 28)
    for (i in 0 until pebbleCount) {
      val rx = baseDim * (0.018f + rng.nextFloat() * 0.038f)
      val ry = rx * (0.62f + rng.nextFloat() * 0.32f)
      pebbles.add(
        PondPebble(
          x = rng.nextFloat() * width,
          y = rng.nextFloat() * height,
          rx = rx,
          ry = ry,
          rotation = rng.nextFloat() * 180f,
          shade = 16 + rng.nextInt(26),
        )
      )
    }

    // Populate Koi Pond
    kois.clear()
    val koiCount = (5 * density).toInt().coerceIn(3, 8)
    val koiColors =
      listOf(
        Pair(Color.rgb(255, 107, 53), Color.rgb(255, 245, 235)),
        Pair(Color.rgb(255, 196, 61), Color.rgb(255, 248, 220)),
        Pair(Color.rgb(39, 216, 132), Color.rgb(185, 255, 235)),
        Pair(Color.rgb(240, 112, 107), Color.rgb(255, 250, 248)),
        Pair(Color.rgb(63, 216, 238), Color.rgb(225, 250, 255)),
      )
    for (i in 0 until koiCount) {
      val (c1, c2) = koiColors[i % koiColors.size]
      val size = baseDim * (0.068f + rng.nextFloat() * 0.034f)
      val baseSpd = baseDim * (0.088f + rng.nextFloat() * 0.045f)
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
          wakeTimer = rng.nextFloat() * 0.25f,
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
          radius = baseDim * (0.055f + rng.nextFloat() * 0.038f),
          rotation = rng.nextFloat() * 360f,
          driftPhase = rng.nextFloat() * 6.28f,
          hasFlower = i % 2 == 0,
          flowerHue = i % 3,
        )
      )
    }

    // Populate Sky Flock (depth-layered birds & butterflies)
    creatures.clear()
    val creatureCount = (15 * density).toInt().coerceIn(8, 24)
    for (i in 0 until creatureCount) {
      val isButterfly = i % 3 != 0
      val zDepth = 0.78f + (i % 4) * 0.22f
      creatures.add(
        SkyCreature(
          x = rng.nextFloat() * width,
          y = height * (0.12f + rng.nextFloat() * 0.56f),
          vx = (if (isButterfly) 32f else 74f) / zDepth * (0.75f + rng.nextFloat() * 0.45f),
          vy = (rng.nextFloat() - 0.5f) * 24f,
          zDepth = zDepth,
          size = (baseDim * (if (isButterfly) 0.025f else 0.031f)) / zDepth,
          wingPhase = rng.nextFloat() * 6.28f,
          wingSpeed = if (isButterfly) 8.2f + rng.nextFloat() * 2.8f else 5.6f + rng.nextFloat() * 1.8f,
          isButterfly = isButterfly,
          colorIndex = i % 4,
          trailTimer = rng.nextFloat() * 0.2f,
        )
      )
    }

    // Populate ambient fireflies/pollen for Sky Flock
    skySparkles.clear()
    val moteCount = (24 * density).toInt().coerceIn(12, 36)
    for (i in 0 until moteCount) {
      skySparkles.add(
        SkySparkle(
          x = rng.nextFloat() * width,
          y = height * (0.18f + rng.nextFloat() * 0.68f),
          vx = 8f + rng.nextFloat() * 18f,
          vy = -6f - rng.nextFloat() * 14f,
          radius = 1.8f + rng.nextFloat() * 2.6f,
          life = rng.nextFloat() * 3f,
          maxLife = 3.2f + rng.nextFloat() * 2.2f,
          color = Color.rgb(190, 255, 225),
        )
      )
    }

    // Populate Walkers (Evening Promenade - 2.5D depth layered)
    walkers.clear()
    val walkerCount = (3 * density).toInt().coerceIn(2, 5)
    val lanternColors =
      listOf(
        Color.rgb(255, 206, 108),
        Color.rgb(63, 216, 238),
        Color.rgb(255, 168, 120),
        Color.rgb(120, 245, 190),
      )
    val coatColors =
      listOf(
        Color.rgb(24, 42, 38),
        Color.rgb(34, 38, 56),
        Color.rgb(46, 33, 38),
        Color.rgb(28, 48, 52),
      )
    val scarfColors =
      listOf(
        Color.rgb(63, 216, 238),
        Color.rgb(240, 112, 107),
        Color.rgb(227, 179, 65),
        Color.rgb(39, 216, 132),
      )
    for (i in 0 until walkerCount) {
      val dir = if (i % 2 == 0) 1f else -1f
      val zDepth = 0.88f + (i % 3) * 0.24f
      walkers.add(
        WalkerPerson(
          x = width * (0.14f + 0.23f * i),
          yRatio = 0.69f + (1.4f - zDepth) * 0.16f,
          zDepth = zDepth,
          direction = dir,
          speed = width * (0.068f / zDepth),
          walkPhase = rng.nextFloat() * 6.28f,
          scale = 0.92f + (i % 2) * 0.14f,
          lanternColor = lanternColors[i % lanternColors.size],
          coatColor = coatColors[i % coatColors.size],
          scarfColor = scarfColors[i % scarfColors.size],
          styleVariant = i,
        )
      )
    }
  }

  fun onTap(x: Float, y: Float, style: TouchInteractionStyle) {
    lastTapX = x
    lastTapY = y
    tapGustTimer = 1.4f

    val attractMode = style == TouchInteractionStyle.STARDUST_ATTRACTOR

    for (koi in kois) {
      val dx = koi.x - x
      val dy = koi.y - y
      val dist = hypot(dx, dy)
      if (attractMode) {
        koi.targetAngle = atan2(-dy, -dx)
        koi.burstTimer = 0.9f
        koi.wakeTimer = 0f
      } else if (dist < 260f) {
        koi.targetAngle = atan2(dy, dx)
        koi.burstTimer = 1.25f
        koi.wakeTimer = 0f
      } else if (dist < 640f) {
        koi.targetAngle = atan2(-dy, -dx)
        koi.burstTimer = 0.45f
      }
    }

    for (c in creatures) {
      val dx = c.x - x
      val dy = c.y - y
      val dist = hypot(dx, dy).coerceAtLeast(1f)
      if (attractMode) {
        val pull = (1f - (dist / 620f).coerceAtMost(1f)) * 165f
        c.vx += (-dx / dist) * pull
        c.vy += (-dy / dist) * pull
        c.scatterTimer = 1.0f
      } else if (dist < 380f) {
        val push = (1f - dist / 380f) * 210f
        c.vx += (dx / dist) * push
        c.vy += (dy / dist) * push - 55f
        c.scatterTimer = 1.4f
      }
    }

    for (i in 0 until 8) {
      val angle = (i / 8f) * (2f * PI.toFloat())
      skySparkles.add(
        SkySparkle(
          x = x,
          y = y,
          vx = cos(angle) * (65f + (i % 3) * 25f),
          vy = sin(angle) * (65f + (i % 3) * 25f) - 25f,
          radius = 2.6f,
          life = 0f,
          maxLife = 1.3f,
          color = Color.rgb(210, 255, 240),
        )
      )
    }
    if (skySparkles.size > 64) {
      repeat(skySparkles.size - 64) { skySparkles.removeAt(0) }
    }

    for (w in walkers) {
      if (kotlin.math.abs(w.x - x) < 240f) {
        w.walkPhase += 0.3f
      }
    }
  }

  fun onDrag(x: Float, y: Float, style: TouchInteractionStyle) {
    lastTapX = x
    lastTapY = y
    tapGustTimer = 0.7f
    if (style == TouchInteractionStyle.STARDUST_ATTRACTOR) {
      for (koi in kois) {
        val dx = x - koi.x
        val dy = y - koi.y
        if (hypot(dx, dy) < 520f) {
          koi.targetAngle = atan2(dy, dx)
          koi.burstTimer = 0.45f
        }
      }
      for (c in creatures) {
        val dx = x - c.x
        val dy = y - c.y
        val dist = hypot(dx, dy).coerceAtLeast(1f)
        if (dist < 440f) {
          c.vx += (dx / dist) * 24f
          c.vy += (dy / dist) * 24f
        }
      }
    }
  }

  fun updateKoiPond(
    dt: Float,
    width: Float,
    height: Float,
    config: WallpaperConfig,
    ripples: MutableList<WaterRipple>,
  ) {
    val speedMul = config.speed
    for (pad in lilyPads) {
      pad.driftPhase += dt * 0.48f * speedMul
    }

    for (koi in kois) {
      if (koi.burstTimer > 0f) {
        koi.burstTimer = (koi.burstTimer - dt).coerceAtLeast(0f)
      }
      val desiredSpeed = koi.baseSpeed * speedMul * (1f + koi.burstTimer * 1.55f)
      koi.speed += (desiredSpeed - koi.speed) * (dt * 4f).coerceAtMost(1f)

      koi.targetAngle += (sin(koi.phase * 0.17f) * 0.58f) * dt * speedMul

      val margin = minOf(width, height) * 0.11f
      if (koi.x < margin || koi.x > width - margin || koi.y < margin || koi.y > height - margin) {
        val centerAngle = atan2(height * 0.5f - koi.y, width * 0.5f - koi.x)
        koi.targetAngle = lerpAngle(koi.targetAngle, centerAngle, (dt * 2.6f).coerceAtMost(1f))
      }

      koi.angle = lerpAngle(koi.angle, koi.targetAngle, (dt * 2.9f * speedMul).coerceAtMost(1f))
      koi.x += cos(koi.angle) * koi.speed * dt
      koi.y += sin(koi.angle) * koi.speed * dt
      koi.phase += dt * (5.2f + koi.burstTimer * 5.2f) * speedMul

      // Continuous realistic swimming wakes & tail ripples!
      koi.wakeTimer -= dt * (1f + koi.burstTimer * 1.8f) * speedMul
      if (koi.wakeTimer <= 0f) {
        koi.wakeTimer = 0.24f
        if (ripples.size < 54) {
          // Head bow ripple
          val headX = koi.x + cos(koi.angle) * koi.size * 0.12f
          val headY = koi.y + sin(koi.angle) * koi.size * 0.12f
          ripples.add(
            WaterRipple(
              x = headX,
              y = headY,
              radius = koi.size * 0.18f,
              maxRadius = koi.size * (1.15f + koi.burstTimer * 0.65f),
              alpha = 0.42f + koi.burstTimer * 0.25f,
              speed = 68f * speedMul,
              strokeWidth = 1.9f,
              isSwimWake = true,
            )
          )
          // Tail swish ripple
          val tailX = koi.x - cos(koi.angle) * koi.size * 0.92f
          val tailY = koi.y - sin(koi.angle) * koi.size * 0.92f
          ripples.add(
            WaterRipple(
              x = tailX,
              y = tailY,
              radius = koi.size * 0.10f,
              maxRadius = koi.size * (0.95f + koi.burstTimer * 0.55f),
              alpha = 0.36f + koi.burstTimer * 0.22f,
              speed = 54f * speedMul,
              strokeWidth = 1.5f,
              isSwimWake = true,
            )
          )
        }
        // Occasional rising water bubble behind koi
        if (pondBubbles.size < 26 && kotlin.math.abs(sin(koi.phase)) > 0.7f) {
          pondBubbles.add(
            PondBubble(
              x = koi.x - cos(koi.angle) * koi.size * 0.7f,
              y = koi.y - sin(koi.angle) * koi.size * 0.7f,
              radius = (koi.size * 0.032f).coerceIn(2f, 5f),
              vy = -24f - (koi.patternSeed % 3) * 8f,
              life = 0f,
              maxLife = 1.6f,
              wobblePhase = koi.phase,
            )
          )
        }
      }
    }

    val bIter = pondBubbles.iterator()
    while (bIter.hasNext()) {
      val b = bIter.next()
      b.life += dt
      b.wobblePhase += dt * 5f
      b.x += sin(b.wobblePhase) * 14f * dt
      b.y += b.vy * dt
      if (b.life >= b.maxLife) bIter.remove()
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
    val primary = palette.primaryHex.toInt()
    val secondary = palette.secondaryHex.toInt()
    val accent = palette.accentHex.toInt()

    // 1. Deep pond bed gradient with radial depth vignette
    fillPaint.shader =
      LinearGradient(
        0f,
        0f,
        width * 0.2f,
        height,
        palette.bgTopHex.toInt(),
        palette.bgBottomHex.toInt(),
        Shader.TileMode.CLAMP,
      )
    canvas.drawRect(0f, 0f, width, height, fillPaint)
    fillPaint.shader = null

    // 2. Submerged riverbed pebbles (adds instant depth below the water!)
    for (p in pebbles) {
      canvas.save()
      canvas.translate(p.x, p.y)
      canvas.rotate(p.rotation)
      fillPaint.color = Color.argb(120, 0, 0, 0)
      canvas.drawOval(RectF(-p.rx + 3f, -p.ry + 4f, p.rx + 3f, p.ry + 4f), fillPaint)
      fillPaint.color = Color.argb(145, p.shade, p.shade + 14, p.shade + 10)
      canvas.drawOval(RectF(-p.rx, -p.ry, p.rx, p.ry), fillPaint)
      fillPaint.color = Color.argb(38, Color.red(secondary), Color.green(secondary), Color.blue(secondary))
      canvas.drawOval(RectF(-p.rx * 0.65f, -p.ry * 0.65f, p.rx * 0.25f, p.ry * 0.15f), fillPaint)
      canvas.restore()
    }

    // 3. Animated underwater caustic light lattice (water refraction on pond floor)
    strokePaint.strokeWidth = 2.6f
    val causticCols = 4
    val causticRows = 5
    val cellW = width / causticCols
    val cellH = height / causticRows
    for (r in 0..causticRows) {
      for (c in 0..causticCols) {
        val cx = c * cellW + sin(timeSec * 0.7f + r * 1.3f + c) * (cellW * 0.18f)
        val cy = r * cellH + cos(timeSec * 0.6f + c * 1.1f + r) * (cellH * 0.18f)
        val rad = minOf(cellW, cellH) * (0.42f + 0.12f * sin(timeSec * 1.1f + c + r))
        strokePaint.color = Color.argb(26, Color.red(secondary), Color.green(secondary), Color.blue(secondary))
        canvas.drawCircle(cx, cy, rad, strokePaint)
      }
    }

    // Soft underwater caustic light patches
    for (i in 0..3) {
      val cx = width * (0.22f + 0.2f * i) + sin(timeSec * 0.35f + i) * 45f
      val cy = height * (0.25f + (i % 2) * 0.42f) + cos(timeSec * 0.28f + i * 1.4f) * 35f
      val r = minOf(width, height) * 0.38f
      fillPaint.shader =
        RadialGradient(
          cx,
          cy,
          r,
          Color.argb(38, Color.red(secondary), Color.green(secondary), Color.blue(secondary)),
          Color.TRANSPARENT,
          Shader.TileMode.CLAMP,
        )
      canvas.drawCircle(cx, cy, r, fillPaint)
    }
    fillPaint.shader = null

    // 4. Koi shadows on riverbed, then Koi bodies swimming inside the water
    for (koi in kois) {
      drawSingleKoi(canvas, koi, isShadow = true)
    }
    for (koi in kois) {
      drawSingleKoi(canvas, koi, isShadow = false)
    }

    // 5. Rising bubbles
    for (b in pondBubbles) {
      val alpha = ((1f - b.life / b.maxLife) * 165).toInt().coerceIn(0, 180)
      strokePaint.color = Color.argb(alpha, Color.red(accent), Color.green(accent), Color.blue(accent))
      strokePaint.strokeWidth = 1.3f
      canvas.drawCircle(b.x, b.y, b.radius, strokePaint)
    }

    // 6. Translucent water surface sheen & drifting wave highlights ABOVE the fish
    for (s in 0..3) {
      val bandY = height * (0.18f + s * 0.22f) + sin(timeSec * 0.45f + s) * 18f
      fillPaint.shader =
        LinearGradient(
          0f,
          bandY - 26f,
          width,
          bandY + 26f,
          intArrayOf(
            Color.TRANSPARENT,
            Color.argb(24, Color.red(accent), Color.green(accent), Color.blue(accent)),
            Color.TRANSPARENT,
          ),
          floatArrayOf(0f, 0.5f, 1f),
          Shader.TileMode.CLAMP,
        )
      canvas.drawRect(0f, bandY - 26f, width, bandY + 26f, fillPaint)
    }
    fillPaint.shader = null

    // 7. Surface Ripples (from Koi swimming + User taps + Raindrops!)
    for (ripple in ripples) {
      val color =
        when {
          ripple.isFootstepRipple -> accent
          ripple.isSwimWake -> accent
          else -> primary
        }
      val baseAlpha = if (ripple.isSwimWake) 155 else 210
      strokePaint.color =
        Color.argb(
          (ripple.alpha * baseAlpha).toInt().coerceIn(0, 255),
          Color.red(color),
          Color.green(color),
          Color.blue(color),
        )
      strokePaint.strokeWidth = ripple.strokeWidth
      canvas.drawCircle(ripple.x, ripple.y, ripple.radius, strokePaint)
    }

    // 8. Floating lily pads & lotus blossoms on top of the water surface
    for (pad in lilyPads) {
      val px = pad.x + sin(pad.driftPhase) * 10f
      val py = pad.y + cos(pad.driftPhase * 0.8f) * 8f

      fillPaint.color = Color.argb(68, 0, 0, 0)
      canvas.drawCircle(px + 7f, py + 11f, pad.radius, fillPaint)

      fillPaint.color = Color.argb(222, 22, 88, 63)
      val oval = RectF(px - pad.radius, py - pad.radius, px + pad.radius, py + pad.radius)
      canvas.drawArc(oval, pad.rotation + 18f, 324f, true, fillPaint)

      strokePaint.color = Color.argb(85, 132, 228, 182)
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
    val shadowOffset = if (isShadow) koi.size * 0.20f else 0f

    spineX[0] = koi.x + shadowOffset * 0.6f
    spineY[0] = koi.y + shadowOffset
    val currAngle = koi.angle + PI.toFloat()

    val widthProfile = floatArrayOf(0.24f, 0.30f, 0.28f, 0.23f, 0.18f, 0.13f, 0.08f, 0.05f, 0.02f)

    for (i in 1 until segCount) {
      val wave = sin(koi.phase - i * 0.58f) * (0.14f + i * 0.055f)
      val segAngle = currAngle + wave
      spineX[i] = spineX[i - 1] + cos(segAngle) * segLen
      spineY[i] = spineY[i - 1] + sin(segAngle) * segLen
    }

    for (i in 0 until segCount) {
      val tangent =
        if (i == 0) koi.angle
        else atan2(spineY[i - 1] - spineY[i], spineX[i - 1] - spineX[i])
      val perp = tangent + (PI.toFloat() / 2f)
      val halfW = koi.size * widthProfile[i]
      leftX[i] = spineX[i] + cos(perp) * halfW
      leftY[i] = spineY[i] + sin(perp) * halfW
      rightX[i] = spineX[i] - cos(perp) * halfW
      rightY[i] = spineY[i] - sin(perp) * halfW
    }

    val finAngleBase = koi.angle
    val finWave = sin(koi.phase) * 0.28f
    fillPaint.color =
      if (isShadow) {
        Color.argb(46, 0, 0, 0)
      } else {
        Color.argb(180, Color.red(koi.secondaryColor), Color.green(koi.secondaryColor), Color.blue(koi.secondaryColor))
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

    fillPaint.color = if (isShadow) Color.argb(52, 0, 0, 0) else koi.secondaryColor
    canvas.drawPath(tempPath, fillPaint)

    if (!isShadow) {
      fillPaint.color = koi.primaryColor
      val patchIndices = if (koi.patternSeed % 2 == 0) intArrayOf(1, 3, 5) else intArrayOf(0, 2, 4)
      for (idx in patchIndices) {
        val r = koi.size * widthProfile[idx] * 0.85f
        canvas.drawCircle(spineX[idx], spineY[idx], r, fillPaint)
      }

      fillPaint.color = Color.rgb(18, 22, 24)
      val eyeOffset = koi.size * 0.14f
      val perp = koi.angle + (PI.toFloat() / 2f)
      val eyeBaseX = spineX[0] + cos(koi.angle) * koi.size * 0.04f
      val eyeBaseY = spineY[0] + sin(koi.angle) * koi.size * 0.04f
      canvas.drawCircle(eyeBaseX + cos(perp) * eyeOffset, eyeBaseY + sin(perp) * eyeOffset, koi.size * 0.035f, fillPaint)
      canvas.drawCircle(eyeBaseX - cos(perp) * eyeOffset, eyeBaseY - sin(perp) * eyeOffset, koi.size * 0.035f, fillPaint)
    }
  }

  fun updateSkyFlock(dt: Float, width: Float, height: Float, config: WallpaperConfig) {
    val speedMul = config.speed
    if (tapGustTimer > 0f) {
      tapGustTimer = (tapGustTimer - dt).coerceAtLeast(0f)
    }

    for (c in creatures) {
      if (c.scatterTimer > 0f) {
        c.scatterTimer = (c.scatterTimer - dt).coerceAtLeast(0f)
      }
      val targetVx = ((if (c.isButterfly) 32f else 74f) / c.zDepth) * speedMul
      c.vx += (targetVx - c.vx) * (dt * 1.4f).coerceAtMost(1f)
      c.vy += (sin(c.wingPhase * 0.35f) * 28f - c.vy) * (dt * 1.8f).coerceAtMost(1f)

      c.x += c.vx * dt
      c.y += c.vy * dt
      c.wingPhase += dt * c.wingSpeed * speedMul * (1f + c.scatterTimer * 0.8f)

      // Emit delicate pollen / wind wake particles behind moving creatures
      c.trailTimer -= dt * speedMul
      if (c.trailTimer <= 0f) {
        c.trailTimer = if (c.isButterfly) 0.14f else 0.18f
        if (skySparkles.size < 68) {
          skySparkles.add(
            SkySparkle(
              x = c.x - c.size * 0.6f,
              y = c.y,
              vx = -c.vx * 0.18f,
              vy = 8f + sin(c.wingPhase) * 12f,
              radius = if (c.isButterfly) 2.2f else 1.5f,
              life = 0f,
              maxLife = 0.85f,
              color = if (c.isButterfly) Color.rgb(180, 250, 225) else Color.rgb(210, 240, 255),
            )
          )
        }
      }

      if (c.x > width + c.size * 3f) {
        c.x = -c.size * 3f
        c.y = height * (0.12f + ((c.y / height + 0.27f) % 0.56f))
      } else if (c.x < -c.size * 4f) {
        c.x = width + c.size * 2f
      }
      if (c.y < height * 0.06f) c.y = height * 0.06f
      if (c.y > height * 0.74f) c.y = height * 0.74f
    }

    val sIter = skySparkles.iterator()
    while (sIter.hasNext()) {
      val s = sIter.next()
      s.life += dt
      s.x += s.vx * dt * speedMul
      s.y += s.vy * dt * speedMul
      if (s.life >= s.maxLife) {
        sIter.remove()
      }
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

    // Twinkling high-altitude stars
    for (i in 0..22) {
      val sx = width * (((i * 73 + 19) % 100) / 100f)
      val sy = height * (((i * 41 + 7) % 48) / 100f)
      val twinkle = (90 + (sin(timeSec * 2.2f + i) * 75f)).toInt().coerceIn(25, 180)
      fillPaint.color = Color.argb(twinkle, Color.red(accent), Color.green(accent), Color.blue(accent))
      canvas.drawCircle(sx, sy, if (i % 4 == 0) 2.2f else 1.4f, fillPaint)
    }

    // Glowing moon / sun halo + subtle atmospheric rays
    val orbX = width * 0.74f
    val orbY = height * 0.21f
    val orbR = minOf(width, height) * 0.16f
    fillPaint.shader =
      RadialGradient(
        orbX,
        orbY,
        orbR * 2.5f,
        Color.argb(110, Color.red(accent), Color.green(accent), Color.blue(accent)),
        Color.TRANSPARENT,
        Shader.TileMode.CLAMP,
      )
    canvas.drawCircle(orbX, orbY, orbR * 2.5f, fillPaint)
    fillPaint.shader = null
    fillPaint.color = Color.argb(225, Color.red(accent), Color.green(accent), Color.blue(accent))
    canvas.drawCircle(orbX, orbY, orbR * 0.42f, fillPaint)

    // Drifting soft cloud layers
    for (cl in 0..3) {
      val cx = ((width * (0.25f * cl) + timeSec * (11f + cl * 4f)) % (width + 220f)) - 110f
      val cy = height * (0.14f + (cl % 2) * 0.11f)
      val cw = minOf(width, height) * (0.22f + cl * 0.04f)
      fillPaint.color = Color.argb(32, Color.red(secondary), Color.green(secondary), Color.blue(secondary))
      canvas.drawOval(RectF(cx - cw, cy - cw * 0.28f, cx + cw, cy + cw * 0.28f), fillPaint)
      canvas.drawOval(RectF(cx - cw * 0.6f, cy - cw * 0.42f, cx + cw * 0.45f, cy + cw * 0.18f), fillPaint)
    }

    // 4 depth-layered hills with atmospheric haze
    drawHillLayer(canvas, width, height, 0.62f, 0.045f, timeSec * 0.22f, Color.argb(105, 22, 48, 42))
    drawHillLayer(canvas, width, height, 0.70f, 0.038f, timeSec * 0.35f + 1.1f, Color.argb(165, 16, 38, 32))
    drawHillLayer(canvas, width, height, 0.79f, 0.030f, timeSec * 0.50f + 2.1f, Color.argb(220, 10, 25, 20))
    drawHillLayer(canvas, width, height, 0.88f, 0.022f, timeSec * 0.65f + 3.2f, Color.argb(255, 6, 13, 10))

    // Foreground swaying grass blades reacting to wind + touch gust!
    drawSwayingMeadowGrass(canvas, width, height, timeSec, primary)

    // Floating pollen & creature wake sparkles
    for (s in skySparkles) {
      val alpha = ((1f - s.life / s.maxLife) * 200).toInt().coerceIn(0, 210)
      fillPaint.color = Color.argb(alpha, Color.red(s.color), Color.green(s.color), Color.blue(s.color))
      canvas.drawCircle(s.x, s.y, s.radius * (1f - 0.35f * (s.life / s.maxLife)), fillPaint)
    }

    // Touch wind gust rings
    for (ripple in ripples) {
      strokePaint.color =
        Color.argb((ripple.alpha * 145).toInt().coerceIn(0, 255), Color.red(secondary), Color.green(secondary), Color.blue(secondary))
      strokePaint.strokeWidth = ripple.strokeWidth
      canvas.drawCircle(ripple.x, ripple.y, ripple.radius, strokePaint)
    }

    // Depth-sorted Butterflies & Birds (far -> near)
    val paletteColors = intArrayOf(primary, secondary, accent, Color.rgb(255, 196, 107))
    val sortedCreatures = creatures.sortedByDescending { it.zDepth }
    for (c in sortedCreatures) {
      val color = paletteColors[c.colorIndex % paletteColors.size]
      val flap = sin(c.wingPhase)
      val depthAlpha = (240 - (c.zDepth - 0.78f) * 85f).toInt().coerceIn(135, 240)
      if (c.isButterfly) {
        val wingSpread = 0.32f + 0.68f * kotlin.math.abs(flap)
        canvas.save()
        canvas.translate(c.x, c.y)
        canvas.rotate((c.vy * 0.14f).coerceIn(-22f, 22f))

        val w = c.size * wingSpread
        val h = c.size * 0.92f
        // Outer luminous wings
        fillPaint.color = Color.argb(depthAlpha, Color.red(color), Color.green(color), Color.blue(color))
        canvas.drawOval(RectF(-w * 1.22f, -h, 0f, h * 0.18f), fillPaint)
        canvas.drawOval(RectF(0f, -h, w * 1.22f, h * 0.18f), fillPaint)
        fillPaint.color = Color.argb((depthAlpha * 0.82f).toInt(), Color.red(accent), Color.green(accent), Color.blue(accent))
        canvas.drawOval(RectF(-w * 0.86f, 0f, 0f, h * 0.88f), fillPaint)
        canvas.drawOval(RectF(0f, 0f, w * 0.86f, h * 0.88f), fillPaint)

        // Inner wing vein & slender butterfly body
        strokePaint.color = Color.argb(depthAlpha, 16, 28, 24)
        strokePaint.strokeWidth = (c.size * 0.13f).coerceAtLeast(1.8f)
        canvas.drawLine(0f, -h * 0.48f, 0f, h * 0.55f, strokePaint)
        canvas.restore()
      } else {
        // Feathered soaring bird silhouette with tapered wings + tail
        val wingY = flap * c.size * 0.74f
        val bodyCol = Color.argb(depthAlpha, Color.red(accent), Color.green(accent), Color.blue(accent))
        strokePaint.color = bodyCol
        strokePaint.strokeWidth = (c.size * 0.16f).coerceAtLeast(2.4f)
        tempPath.reset()
        tempPath.moveTo(c.x - c.size * 1.35f, c.y - wingY)
        tempPath.quadTo(c.x - c.size * 0.55f, c.y - wingY * 0.68f - c.size * 0.28f, c.x, c.y)
        tempPath.quadTo(c.x + c.size * 0.55f, c.y - wingY * 0.68f - c.size * 0.28f, c.x + c.size * 1.35f, c.y - wingY)
        canvas.drawPath(tempPath, strokePaint)

        fillPaint.color = bodyCol
        canvas.drawOval(RectF(c.x - c.size * 0.24f, c.y - c.size * 0.10f, c.x + c.size * 0.28f, c.y + c.size * 0.10f), fillPaint)
      }
    }
  }

  private fun drawSwayingMeadowGrass(
    canvas: Canvas,
    width: Float,
    height: Float,
    timeSec: Float,
    primary: Int,
  ) {
    val bladeCount = 34
    val spacing = width / bladeCount
    strokePaint.strokeWidth = 2.6f
    for (i in 0..bladeCount) {
      val bx = i * spacing + (i % 3) * 4f
      val by = height * 0.90f + sin(i * 0.7f) * 10f
      val bladeH = height * (0.045f + (i % 4) * 0.015f)
      var sway = sin(timeSec * 2.1f + i * 0.45f) * 11f
      if (tapGustTimer > 0f && lastTapX >= 0f) {
        val dist = kotlin.math.abs(bx - lastTapX)
        if (dist < 220f) {
          val pushDir = if (bx >= lastTapX) 1f else -1f
          sway += pushDir * (1f - dist / 220f) * tapGustTimer * 24f
        }
      }
      strokePaint.color =
        if (i % 5 == 0) Color.argb(135, Color.red(primary), Color.green(primary), Color.blue(primary))
        else Color.argb(230, 8, 22, 17)
      tempPath.reset()
      tempPath.moveTo(bx, height)
      tempPath.lineTo(bx, by)
      tempPath.quadTo(bx + sway * 0.4f, by - bladeH * 0.55f, bx + sway, by - bladeH)
      canvas.drawPath(tempPath, strokePaint)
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
    val steps = 16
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

  fun updateEveningStroll(
    dt: Float,
    width: Float,
    height: Float,
    config: WallpaperConfig,
    ripples: MutableList<WaterRipple>,
  ) {
    val speedMul = config.speed
    val horizonY = height * 0.67f
    for (w in walkers) {
      w.x += w.direction * w.speed * speedMul * dt
      w.walkPhase += dt * 5.2f * speedMul

      val stepIndex = floor((w.walkPhase / PI).toDouble()).toInt()
      if (stepIndex != w.lastStepIndex) {
        w.lastStepIndex = stepIndex
        val groundY = horizonY + (height - horizonY) * ((w.yRatio - 0.65f) * 2.4f).coerceIn(0.16f, 0.86f)
        if (ripples.size < 44) {
          ripples.add(
            WaterRipple(
              x = w.x + w.direction * 14f,
              y = groundY,
              radius = 3f,
              maxRadius = 46f / w.zDepth,
              alpha = 0.55f,
              speed = 65f * speedMul,
              strokeWidth = 1.8f,
              isFootstepRipple = true,
            )
          )
        }
      }

      val pad = width * 0.14f
      if (w.x > width + pad && w.direction > 0f) {
        w.x = -pad
      } else if (w.x < -pad && w.direction < 0f) {
        w.x = width + pad
      }
    }
  }

  fun drawEveningStroll(
    canvas: Canvas,
    width: Float,
    height: Float,
    timeSec: Float,
    palette: ColorPalettePreset,
    ripples: List<WaterRipple>,
  ) {
    rainyStrollRenderer.drawScene(
      canvas = canvas,
      width = width,
      height = height,
      timeSec = timeSec,
      palette = palette,
      ripples = ripples,
      walkers = walkers,
    )
  }

  private fun lerpAngle(current: Float, target: Float, t: Float): Float {
    var diff = (target - current) % (2f * PI.toFloat())
    if (diff > PI.toFloat()) diff -= 2f * PI.toFloat()
    if (diff < -PI.toFloat()) diff += 2f * PI.toFloat()
    return current + diff * t
  }
}
