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
        Color.rgb(46, 108, 122),
        Color.rgb(168, 92, 76),
        Color.rgb(66, 86, 134),
        Color.rgb(154, 122, 68),
      )
    val scarfColors =
      listOf(
        Color.rgb(255, 204, 112),
        Color.rgb(122, 234, 245),
        Color.rgb(255, 146, 168),
        Color.rgb(138, 246, 194),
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

      // Emit occasional organic expanding surface wavelets behind strong tail flicks & bursts
      koi.wakeTimer -= dt * (1f + koi.burstTimer * 1.9f) * speedMul
      if (koi.wakeTimer <= 0f) {
        koi.wakeTimer = 0.48f
        if (ripples.size < 46) {
          val tailX = koi.x - cos(koi.angle) * koi.size * 0.95f
          val tailY = koi.y - sin(koi.angle) * koi.size * 0.95f
          ripples.add(
            WaterRipple(
              x = tailX,
              y = tailY,
              radius = koi.size * 0.14f,
              maxRadius = koi.size * (1.25f + koi.burstTimer * 0.75f),
              alpha = 0.45f + koi.burstTimer * 0.28f,
              speed = 58f * speedMul,
              strokeWidth = 1.8f,
              isSwimWake = true,
            )
          )
        }
        // Rising water bubbles behind swimming koi
        if (pondBubbles.size < 28 && kotlin.math.abs(sin(koi.phase)) > 0.65f) {
          pondBubbles.add(
            PondBubble(
              x = koi.x - cos(koi.angle) * koi.size * 0.7f,
              y = koi.y - sin(koi.angle) * koi.size * 0.7f,
              radius = (koi.size * 0.032f).coerceIn(2f, 5f),
              vy = -24f - (koi.patternSeed % 3) * 8f,
              life = 0f,
              maxLife = 1.7f,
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
    val secondary = palette.secondaryHex.toInt()
    val accent = palette.accentHex.toInt()

    // 1. Crystal ocean-blue lagoon depth gradient (always authentic blue water, gently tinted by palette)
    val waterTop = blendColor(Color.rgb(20, 128, 186), secondary, 0.14f)
    val waterMid = blendColor(Color.rgb(10, 84, 138), palette.primaryHex.toInt(), 0.08f)
    val waterBed = Color.rgb(5, 38, 72)
    fillPaint.shader =
      LinearGradient(
        0f,
        0f,
        width * 0.25f,
        height,
        intArrayOf(waterTop, waterMid, waterBed),
        floatArrayOf(0f, 0.54f, 1f),
        Shader.TileMode.CLAMP,
      )
    canvas.drawRect(0f, 0f, width, height, fillPaint)
    fillPaint.shader = null

    // 2. Submerged riverbed pebbles bathed in ocean blue water
    for (p in pebbles) {
      canvas.save()
      canvas.translate(p.x, p.y)
      canvas.rotate(p.rotation)
      fillPaint.color = Color.argb(95, 2, 16, 36)
      canvas.drawOval(RectF(-p.rx + 3f, -p.ry + 4f, p.rx + 3f, p.ry + 4f), fillPaint)
      val stoneTone = 24 + p.shade
      fillPaint.color = Color.argb(165, stoneTone, stoneTone + 36, stoneTone + 64)
      canvas.drawOval(RectF(-p.rx, -p.ry, p.rx, p.ry), fillPaint)
      fillPaint.color = Color.argb(58, 145, 224, 255)
      canvas.drawOval(RectF(-p.rx * 0.65f, -p.ry * 0.65f, p.rx * 0.25f, p.ry * 0.15f), fillPaint)
      canvas.restore()
    }

    // 3. Wavy underwater caustic refraction web on the ocean-blue pond floor
    strokePaint.strokeWidth = 2.4f
    val causticRows = 5
    for (r in 0..causticRows) {
      val baseY = height * (r / causticRows.toFloat())
      tempPath.reset()
      tempPath.moveTo(0f, baseY)
      val segs = 16
      for (s in 1..segs) {
        val t = s / segs.toFloat()
        val x = t * width
        val y =
          baseY +
            sin(t * 9f + timeSec * 1.1f + r * 1.3f) * (height * 0.025f) +
            cos(t * 5f - timeSec * 0.8f + r) * (height * 0.015f)
        tempPath.lineTo(x, y)
      }
      strokePaint.color = Color.argb(34, 175, 238, 255)
      canvas.drawPath(tempPath, strokePaint)
    }

    // Sunlit turquoise underwater light pools
    for (i in 0..3) {
      val cx = width * (0.20f + 0.21f * i) + sin(timeSec * 0.35f + i) * 42f
      val cy = height * (0.24f + (i % 2) * 0.44f) + cos(timeSec * 0.28f + i * 1.4f) * 32f
      val r = minOf(width, height) * 0.38f
      fillPaint.shader =
        RadialGradient(
          cx,
          cy,
          r,
          Color.argb(52, 86, 208, 245),
          Color.TRANSPARENT,
          Shader.TileMode.CLAMP,
        )
      canvas.drawCircle(cx, cy, r, fillPaint)
    }
    fillPaint.shader = null

    // 4. Koi shadows on riverbed, then Koi bodies swimming inside the blue water
    for (koi in kois) {
      drawSingleKoi(canvas, koi, isShadow = true)
    }
    for (koi in kois) {
      drawSingleKoi(canvas, koi, isShadow = false)
    }

    // 5. Rising oxygen bubbles
    for (b in pondBubbles) {
      val alpha = ((1f - b.life / b.maxLife) * 185).toInt().coerceIn(0, 200)
      strokePaint.color = Color.argb(alpha, 205, 244, 255)
      strokePaint.strokeWidth = 1.4f
      canvas.drawCircle(b.x, b.y, b.radius, strokePaint)
      fillPaint.color = Color.argb((alpha * 0.65f).toInt(), 240, 252, 255)
      canvas.drawCircle(b.x - b.radius * 0.3f, b.y - b.radius * 0.3f, b.radius * 0.28f, fillPaint)
    }

    // 6. Continuous V-shaped Kelvin bow wakes + sinuous tail wavelets on the water surface
    for (koi in kois) {
      WaterSurfaceDrawer.drawKoiSwimWake(canvas, koi, timeSec, strokePaint, tempPath)
    }

    // 7. Translucent ocean surface glint bands ABOVE the fish
    for (s in 0..3) {
      val bandY = height * (0.16f + s * 0.23f) + sin(timeSec * 0.45f + s) * 16f
      fillPaint.shader =
        LinearGradient(
          0f,
          bandY - 24f,
          width,
          bandY + 24f,
          intArrayOf(Color.TRANSPARENT, Color.argb(30, 190, 240, 255), Color.TRANSPARENT),
          floatArrayOf(0f, 0.5f, 1f),
          Shader.TileMode.CLAMP,
        )
      canvas.drawRect(0f, bandY - 24f, width, bandY + 24f, fillPaint)
    }
    fillPaint.shader = null

    // 8. Organic undulating water surface ripples (from koi flicks & user touch/swipe)
    val rippleCrest = blendColor(Color.rgb(198, 245, 255), accent, 0.25f)
    for (ripple in ripples) {
      WaterSurfaceDrawer.drawOrganicWaterRipple(
        canvas = canvas,
        ripple = ripple,
        timeSec = timeSec,
        crestColor = rippleCrest,
        strokePaint = strokePaint,
        path = tempPath,
        perspectiveYScale = 0.80f,
      )
    }

    // 9. Floating lily pads & lotus blossoms on top of the water surface
    for (pad in lilyPads) {
      val px = pad.x + sin(pad.driftPhase) * 10f
      val py = pad.y + cos(pad.driftPhase * 0.8f) * 8f

      fillPaint.color = Color.argb(68, 2, 22, 42)
      canvas.drawCircle(px + 7f, py + 11f, pad.radius, fillPaint)

      fillPaint.color = Color.argb(232, 32, 128, 86)
      val oval = RectF(px - pad.radius, py - pad.radius, px + pad.radius, py + pad.radius)
      canvas.drawArc(oval, pad.rotation + 18f, 324f, true, fillPaint)

      strokePaint.color = Color.argb(105, 165, 242, 196)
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
            0 -> Color.rgb(255, 186, 208)
            1 -> Color.rgb(248, 252, 249)
            else -> Color.rgb(255, 218, 160)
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
        fillPaint.color = Color.rgb(255, 212, 76)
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
        Color.argb(58, 2, 16, 36)
      } else {
        Color.argb(185, Color.red(koi.secondaryColor), Color.green(koi.secondaryColor), Color.blue(koi.secondaryColor))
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

    fillPaint.color = if (isShadow) Color.argb(62, 2, 16, 36) else koi.secondaryColor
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
      val targetVx = ((if (c.isButterfly) 34f else 82f) / c.zDepth) * speedMul
      c.vx += (targetVx - c.vx) * (dt * 1.4f).coerceAtMost(1f)
      c.vy += (sin(c.wingPhase * 0.35f) * 28f - c.vy) * (dt * 1.8f).coerceAtMost(1f)

      c.x += c.vx * dt
      c.y += c.vy * dt
      c.wingPhase += dt * c.wingSpeed * speedMul * (1f + c.scatterTimer * 0.8f)

      // Delicate sunlit pollen / wind wake particles behind moving creatures
      c.trailTimer -= dt * speedMul
      if (c.trailTimer <= 0f) {
        c.trailTimer = if (c.isButterfly) 0.14f else 0.20f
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
              color = if (c.isButterfly) Color.rgb(255, 240, 175) else Color.rgb(225, 245, 255),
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
      if (c.y > height * 0.72f) c.y = height * 0.72f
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
    val primary = palette.primaryHex.toInt()
    val secondary = palette.secondaryHex.toInt()
    val accent = palette.accentHex.toInt()

    // 1. Vibrant bright atmospheric sky (NEVER pitch black!)
    val (skyTop, skyMid, skyHorizon) =
      when (palette) {
        ColorPalettePreset.SUNSET_AMBER ->
          Triple(Color.rgb(28, 76, 148), Color.rgb(88, 152, 212), Color.rgb(245, 202, 160))
        ColorPalettePreset.TWILIGHT_SAKURA ->
          Triple(Color.rgb(34, 66, 142), Color.rgb(92, 134, 214), Color.rgb(232, 188, 218))
        else ->
          Triple(Color.rgb(20, 102, 198), Color.rgb(68, 172, 242), Color.rgb(198, 240, 255))
      }
    fillPaint.shader =
      LinearGradient(
        0f,
        0f,
        0f,
        height * 0.85f,
        intArrayOf(skyTop, skyMid, skyHorizon),
        floatArrayOf(0f, 0.52f, 1f),
        Shader.TileMode.CLAMP,
      )
    canvas.drawRect(0f, 0f, width, height, fillPaint)
    fillPaint.shader = null

    // 2. Warm sunlit orb + soft atmospheric glow
    val orbX = width * 0.76f
    val orbY = height * 0.19f
    val orbR = minOf(width, height) * 0.15f
    fillPaint.shader =
      RadialGradient(
        orbX,
        orbY,
        orbR * 2.8f,
        intArrayOf(
          Color.argb(180, 255, 248, 214),
          Color.argb(72, 255, 232, 180),
          Color.TRANSPARENT,
        ),
        floatArrayOf(0f, 0.45f, 1f),
        Shader.TileMode.CLAMP,
      )
    canvas.drawCircle(orbX, orbY, orbR * 2.8f, fillPaint)
    fillPaint.shader = null
    fillPaint.color = Color.argb(242, 255, 250, 224)
    canvas.drawCircle(orbX, orbY, orbR * 0.44f, fillPaint)

    // 3. Fluffy sunlit cumulus clouds
    for (cl in 0..3) {
      val cx = ((width * (0.28f * cl) + timeSec * (10f + cl * 3.5f)) % (width + 260f)) - 130f
      val cy = height * (0.13f + (cl % 2) * 0.12f)
      val cw = minOf(width, height) * (0.20f + cl * 0.035f)
      // Soft cloud underside
      fillPaint.color = Color.argb(110, 178, 214, 244)
      canvas.drawOval(RectF(cx - cw * 0.92f, cy - cw * 0.14f, cx + cw * 0.92f, cy + cw * 0.30f), fillPaint)
      // Sunlit cream-white puffs
      fillPaint.color = Color.argb(175, 250, 253, 255)
      canvas.drawOval(RectF(cx - cw * 0.85f, cy - cw * 0.28f, cx + cw * 0.85f, cy + cw * 0.18f), fillPaint)
      canvas.drawCircle(cx - cw * 0.32f, cy - cw * 0.16f, cw * 0.34f, fillPaint)
      canvas.drawCircle(cx + cw * 0.14f, cy - cw * 0.24f, cw * 0.40f, fillPaint)
      canvas.drawCircle(cx + cw * 0.52f, cy - cw * 0.10f, cw * 0.26f, fillPaint)
    }

    // 4. Atmospheric distant ridges -> lush sunlit green meadow hills
    drawHillLayer(canvas, width, height, 0.62f, 0.045f, timeSec * 0.20f, Color.argb(145, 92, 152, 198))
    drawHillLayer(canvas, width, height, 0.70f, 0.038f, timeSec * 0.32f + 1.1f, Color.argb(200, 62, 134, 156))
    drawHillLayer(canvas, width, height, 0.79f, 0.030f, timeSec * 0.48f + 2.1f, Color.argb(235, 36, 114, 98))
    drawHillLayer(canvas, width, height, 0.88f, 0.022f, timeSec * 0.62f + 3.2f, Color.argb(255, 22, 86, 62))

    // Foreground swaying grass blades reacting to wind + touch gust
    drawSwayingMeadowGrass(canvas, width, height, timeSec, primary)

    // Floating sunlit pollen & sparkles
    for (s in skySparkles) {
      val alpha = ((1f - s.life / s.maxLife) * 200).toInt().coerceIn(0, 210)
      fillPaint.color = Color.argb(alpha, Color.red(s.color), Color.green(s.color), Color.blue(s.color))
      canvas.drawCircle(s.x, s.y, s.radius * (1f - 0.35f * (s.life / s.maxLife)), fillPaint)
    }

    // Subtle organic air ripples
    for (ripple in ripples) {
      WaterSurfaceDrawer.drawOrganicWaterRipple(
        canvas = canvas,
        ripple = ripple,
        timeSec = timeSec,
        crestColor = Color.rgb(228, 248, 255),
        strokePaint = strokePaint,
        path = tempPath,
        perspectiveYScale = 0.72f,
      )
    }

    // 5. Depth-sorted Sculpted Butterflies & Feathered Soaring Birds (far -> near)
    val butterflyColors =
      intArrayOf(
        Color.rgb(255, 166, 92),
        Color.rgb(122, 234, 255),
        Color.rgb(255, 142, 188),
        Color.rgb(138, 246, 186),
      )
    val sortedCreatures = creatures.sortedByDescending { it.zDepth }
    for (c in sortedCreatures) {
      val depthAlpha = (248 - (c.zDepth - 0.78f) * 80f).toInt().coerceIn(145, 248)
      if (c.isButterfly) {
        val wingColor = butterflyColors[c.colorIndex % butterflyColors.size]
        drawSculptedButterfly(canvas, c, wingColor, accent, depthAlpha)
      } else {
        drawFeatheredBird(canvas, c, depthAlpha)
      }
    }
  }

  private fun drawFeatheredBird(canvas: Canvas, c: SkyCreature, alpha: Int) {
    val speed = hypot(c.vx, c.vy).coerceAtLeast(1f)
    val angleDeg = Math.toDegrees(atan2(c.vy.toDouble(), c.vx.toDouble())).toFloat()
    val facing = if (c.vx >= 0f) 1f else -1f
    val s = c.size * 1.15f
    val flap = sin(c.wingPhase)

    canvas.save()
    canvas.translate(c.x, c.y)
    canvas.rotate(angleDeg.coerceIn(-28f, 28f))
    if (facing < 0f) canvas.scale(-1f, 1f)

    // Back (far) wing silhouette
    val farWingLift = flap * s * 0.92f
    val farElbowX = -s * 0.12f
    val farElbowY = -s * 0.34f + farWingLift * 0.45f
    val farTipX = -s * 0.85f
    val farTipY = -s * 0.25f + farWingLift
    tempPath.reset()
    tempPath.moveTo(s * 0.10f, -s * 0.04f)
    tempPath.quadTo(farElbowX + s * 0.18f, farElbowY - s * 0.18f, farTipX, farTipY)
    tempPath.quadTo(farElbowX - s * 0.28f, farElbowY + s * 0.22f, -s * 0.26f, 0f)
    tempPath.close()
    fillPaint.color = Color.argb((alpha * 0.78f).toInt(), 38, 62, 92)
    canvas.drawPath(tempPath, fillPaint)

    // Forked swallow tail feathers
    tempPath.reset()
    tempPath.moveTo(-s * 0.35f, 0f)
    tempPath.lineTo(-s * 1.05f, -s * 0.22f)
    tempPath.lineTo(-s * 0.72f, 0f)
    tempPath.lineTo(-s * 1.02f, s * 0.20f)
    tempPath.close()
    fillPaint.color = Color.argb(alpha, 28, 46, 72)
    canvas.drawPath(tempPath, fillPaint)

    // Aerodynamic streamlined bird torso + chest + head
    tempPath.reset()
    tempPath.moveTo(s * 0.62f, -s * 0.06f) // forehead
    tempPath.quadTo(s * 0.22f, -s * 0.22f, -s * 0.42f, -s * 0.04f) // back
    tempPath.quadTo(-s * 0.20f, s * 0.22f, s * 0.38f, s * 0.10f) // breast
    tempPath.quadTo(s * 0.58f, s * 0.06f, s * 0.62f, -s * 0.06f)
    tempPath.close()
    fillPaint.color = Color.argb(alpha, 244, 248, 252)
    canvas.drawPath(tempPath, fillPaint)

    // Slate-navy dorsal back & crown shading
    tempPath.reset()
    tempPath.moveTo(s * 0.60f, -s * 0.06f)
    tempPath.quadTo(s * 0.22f, -s * 0.22f, -s * 0.42f, -s * 0.04f)
    tempPath.quadTo(s * 0.08f, -s * 0.02f, s * 0.48f, -s * 0.02f)
    tempPath.close()
    fillPaint.color = Color.argb(alpha, 34, 58, 92)
    canvas.drawPath(tempPath, fillPaint)

    // Pointed beak + bright eye
    tempPath.reset()
    tempPath.moveTo(s * 0.58f, -s * 0.08f)
    tempPath.lineTo(s * 0.84f, -s * 0.02f)
    tempPath.lineTo(s * 0.57f, s * 0.04f)
    tempPath.close()
    fillPaint.color = Color.argb(alpha, 245, 184, 72)
    canvas.drawPath(tempPath, fillPaint)

    fillPaint.color = Color.argb(alpha, 16, 24, 34)
    canvas.drawCircle(s * 0.46f, -s * 0.05f, (s * 0.042f).coerceAtLeast(1.4f), fillPaint)

    // Front (near) sculpted feathered wing with wrist bend & notched primaries
    val nearWingLift = flap * s * 1.12f
    val wristX = s * 0.04f
    val wristY = -s * 0.42f + nearWingLift * 0.48f
    val tipX = -s * 0.96f
    val tipY = -s * 0.30f + nearWingLift
    tempPath.reset()
    tempPath.moveTo(s * 0.16f, -s * 0.02f)
    tempPath.quadTo(wristX + s * 0.24f, wristY - s * 0.20f, tipX, tipY)
    tempPath.lineTo(tipX + s * 0.16f, tipY + s * 0.18f)
    tempPath.lineTo(tipX + s * 0.08f, tipY + s * 0.24f)
    tempPath.quadTo(wristX - s * 0.26f, wristY + s * 0.30f, -s * 0.22f, s * 0.06f)
    tempPath.close()
    fillPaint.shader =
      LinearGradient(
        wristX,
        wristY,
        tipX,
        tipY + s * 0.2f,
        Color.argb(alpha, 56, 86, 128),
        Color.argb(alpha, 232, 242, 252),
        Shader.TileMode.CLAMP,
      )
    canvas.drawPath(tempPath, fillPaint)
    fillPaint.shader = null

    strokePaint.color = Color.argb((alpha * 0.55f).toInt(), 255, 255, 255)
    strokePaint.strokeWidth = (s * 0.045f).coerceAtLeast(1.1f)
    canvas.drawPath(tempPath, strokePaint)

    canvas.restore()
  }

  private fun drawSculptedButterfly(
    canvas: Canvas,
    c: SkyCreature,
    wingColor: Int,
    accent: Int,
    depthAlpha: Int,
  ) {
    val flap = sin(c.wingPhase)
    val wingSpread = 0.28f + 0.72f * kotlin.math.abs(flap)
    canvas.save()
    canvas.translate(c.x, c.y)
    canvas.rotate((c.vy * 0.14f).coerceIn(-22f, 22f))

    val w = c.size * 1.15f * wingSpread
    val h = c.size * 1.02f

    for (side in floatArrayOf(-1f, 1f)) {
      // Sculpted Forewing
      tempPath.reset()
      tempPath.moveTo(0f, -h * 0.12f)
      tempPath.cubicTo(
        side * w * 0.65f, -h * 1.18f,
        side * w * 1.48f, -h * 0.76f,
        side * w * 1.18f, h * 0.04f,
      )
      tempPath.quadTo(side * w * 0.45f, h * 0.24f, 0f, h * 0.08f)
      tempPath.close()
      fillPaint.color = Color.argb(depthAlpha, Color.red(wingColor), Color.green(wingColor), Color.blue(wingColor))
      canvas.drawPath(tempPath, fillPaint)

      // Sculpted Hindwing
      tempPath.reset()
      tempPath.moveTo(0f, h * 0.05f)
      tempPath.cubicTo(
        side * w * 1.08f, h * 0.18f,
        side * w * 0.92f, h * 1.05f,
        side * w * 0.22f, h * 0.78f,
      )
      tempPath.quadTo(side * w * 0.05f, h * 0.42f, 0f, h * 0.22f)
      tempPath.close()
      fillPaint.color = Color.argb((depthAlpha * 0.88f).toInt(), Color.red(accent), Color.green(accent), Color.blue(accent))
      canvas.drawPath(tempPath, fillPaint)

      // Luminous wing eye-spot
      fillPaint.color = Color.argb((depthAlpha * 0.72f).toInt(), 255, 252, 240)
      canvas.drawCircle(side * w * 0.68f, -h * 0.34f, (c.size * 0.12f).coerceAtLeast(1.8f), fillPaint)
    }

    // Slender dark body + antennae
    strokePaint.color = Color.argb(depthAlpha, 22, 32, 46)
    strokePaint.strokeWidth = (c.size * 0.13f).coerceAtLeast(1.8f)
    canvas.drawLine(0f, -h * 0.44f, 0f, h * 0.48f, strokePaint)
    strokePaint.strokeWidth = (c.size * 0.06f).coerceAtLeast(1.0f)
    canvas.drawLine(0f, -h * 0.42f, -w * 0.28f, -h * 0.72f, strokePaint)
    canvas.drawLine(0f, -h * 0.42f, w * 0.28f, -h * 0.72f, strokePaint)
    canvas.restore()
  }

  private fun blendColor(c1: Int, c2: Int, ratio: Float): Int {
    val t = ratio.coerceIn(0f, 1f)
    val r = (Color.red(c1) * (1f - t) + Color.red(c2) * t).toInt().coerceIn(0, 255)
    val g = (Color.green(c1) * (1f - t) + Color.green(c2) * t).toInt().coerceIn(0, 255)
    val b = (Color.blue(c1) * (1f - t) + Color.blue(c2) * t).toInt().coerceIn(0, 255)
    return Color.rgb(r, g, b)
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
        if (i % 5 == 0) Color.argb(180, Color.red(primary), Color.green(primary), Color.blue(primary))
        else Color.argb(235, 18, 72, 48)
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
