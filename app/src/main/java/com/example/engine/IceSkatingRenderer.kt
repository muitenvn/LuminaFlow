package com.example.engine

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import com.example.model.ColorPalettePreset
import com.example.model.TouchInteractionStyle
import com.example.model.WallpaperConfig
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.random.Random

/**
 * Bright frosted winter skating rink scene with:
 * - Cached glacial ice gradient and subtle specular ice sheen bands
 * - Precomputed delicate corner frost-crystal ferns
 * - Smooth curving dual skate-blade carve trails (ring buffers, zero per-frame allocs)
 * - Cute cozy 2.5D/isometric chibi ice skaters wearing knit beanies & fluttering striped scarves
 * - Interactive tap/swipe ice carving & crystal dust puffs
 */
internal class IceSkatingRenderer {
  private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
  private val strokePaint =
    Paint(Paint.ANTI_ALIAS_FLAG).apply {
      style = Paint.Style.STROKE
      strokeCap = Paint.Cap.ROUND
      strokeJoin = Paint.Join.ROUND
    }
  private val path = Path()
  private val tempRect = RectF()

  // Cached screen-size shader
  private var cachedW = -1f
  private var cachedH = -1f
  private var cachedPalette: ColorPalettePreset? = null
  private var cachedIceShader: LinearGradient? = null

  // Precomputed frost fern segments: [x0, y0, x1, y1, width, alpha] per segment
  private var frostSegments = FloatArray(0)
  private var frostSegCount = 0

  // Precomputed subtle frozen-lake crack lines: [x0, y0, x1, y1, alpha]
  private var crackSegments = FloatArray(0)
  private var crackSegCount = 0

  // Skaters & fixed-size primitive trail buffers
  private class Skater(
    var x: Float,
    var y: Float,
    var vx: Float,
    var vy: Float,
    var angle: Float,
    var targetSpeed: Float,
    var stridePhase: Float,
    var scale: Float,
    var coatColor: Int,
    var trimColor: Int,
    var hatColor: Int,
    var scarfColorA: Int,
    var scarfColorB: Int,
    var hairColor: Int,
    var orbitCxRatio: Float,
    var orbitCyRatio: Float,
    var orbitRxRatio: Float,
    var orbitRyRatio: Float,
    var orbitPhase: Float,
    var orbitSpeed: Float,
    var figureEightFreq: Float,
    var spinTimer: Float = 0f,
    var attractTimer: Float = 0f,
    var trailTimer: Float = 0f,
    var trailHead: Int = 0,
    var trailCount: Int = 0,
  ) {
    val maxTrail = 68
    val trailX = FloatArray(maxTrail)
    val trailY = FloatArray(maxTrail)
    val trailNx = FloatArray(maxTrail)
    val trailNy = FloatArray(maxTrail)
    val trailAge = FloatArray(maxTrail)
  }

  private val skaters = mutableListOf<Skater>()
  private var drawOrder = IntArray(0)

  // User swipe skate-carve trail ring buffer
  private val maxUserTrail = 96
  private val uTrailX = FloatArray(maxUserTrail)
  private val uTrailY = FloatArray(maxUserTrail)
  private val uTrailNx = FloatArray(maxUserTrail)
  private val uTrailNy = FloatArray(maxUserTrail)
  private val uTrailAge = FloatArray(maxUserTrail)
  private val uTrailBreak = BooleanArray(maxUserTrail)
  private var uTrailHead = 0
  private var uTrailCount = 0
  private var lastUserX = -1f
  private var lastUserY = -1f

  // Snowflakes / frost bubbles (fixed arrays)
  private var snowCount = 0
  private var snowX = FloatArray(0)
  private var snowY = FloatArray(0)
  private var snowVx = FloatArray(0)
  private var snowVy = FloatArray(0)
  private var snowR = FloatArray(0)
  private var snowAlpha = FloatArray(0)
  private var snowPhase = FloatArray(0)
  private var snowIsRing = BooleanArray(0)

  // Ice spray / frost crystal puffs
  private val maxPuffs = 80
  private val puffX = FloatArray(maxPuffs)
  private val puffY = FloatArray(maxPuffs)
  private val puffVx = FloatArray(maxPuffs)
  private val puffVy = FloatArray(maxPuffs)
  private val puffR = FloatArray(maxPuffs)
  private val puffAge = FloatArray(maxPuffs)
  private val puffMaxAge = FloatArray(maxPuffs)
  private var puffHead = 0

  // Frost bloom rings when tapping ice
  private val maxBlooms = 12
  private val bloomX = FloatArray(maxBlooms)
  private val bloomY = FloatArray(maxBlooms)
  private val bloomR = FloatArray(maxBlooms)
  private val bloomMaxR = FloatArray(maxBlooms)
  private val bloomAge = FloatArray(maxBlooms)
  private var bloomHead = 0

  private var initializedW = 0f
  private var initializedH = 0f
  private var lastDensity = -1f
  private var pointerTargetX = -1f
  private var pointerTargetY = -1f
  private val rng = Random(202612)

  fun ensurePopulated(width: Float, height: Float, density: Float) {
    if (width <= 0f || height <= 0f) return
    val needResize = initializedW != width || initializedH != height
    val needDensity = kotlin.math.abs(lastDensity - density) > 0.15f
    if (!needResize && !needDensity && skaters.isNotEmpty()) return

    initializedW = width
    initializedH = height
    lastDensity = density
    val baseDim = minOf(width, height)

    buildFrostFerns(width, height)
    buildIceCracks(width, height)

    // Populate cozy chibi skaters (matching reference outfits: dark puffer, powder blue, amber/slate, etc.)
    skaters.clear()
    val count = (4 * density).toInt().coerceIn(3, 6)
    val coatPalettes =
      intArrayOf(
        Color.rgb(216, 224, 232), // Cozy cream/ice puffer (like left skater)
        Color.rgb(112, 152, 194), // Soft glacial blue coat (like top-right skater)
        Color.rgb(98, 114, 126),  // Warm slate winter coat (like bottom-right skater)
        Color.rgb(118, 168, 158), // Frosted sage-mint jacket
        Color.rgb(176, 134, 168), // Soft berry-lilac parka
        Color.rgb(198, 146, 108), // Caramel wool coat
      )
    val trimPalettes =
      intArrayOf(
        Color.rgb(74, 84, 96),
        Color.rgb(62, 86, 118),
        Color.rgb(208, 122, 68), // Warm amber scarf/vest accent
        Color.rgb(58, 96, 92),
        Color.rgb(108, 72, 102),
        Color.rgb(108, 72, 52),
      )
    val hatPalettes =
      intArrayOf(
        Color.rgb(92, 104, 120),
        Color.rgb(122, 154, 190),
        Color.rgb(62, 68, 78),
        Color.rgb(78, 132, 124),
        Color.rgb(154, 98, 136),
        Color.rgb(156, 104, 68),
      )
    val scarfAs =
      intArrayOf(
        Color.rgb(224, 118, 92),
        Color.rgb(186, 146, 104),
        Color.rgb(216, 124, 72),
        Color.rgb(236, 198, 112),
        Color.rgb(240, 178, 198),
        Color.rgb(122, 192, 224),
      )
    val scarfBs =
      intArrayOf(
        Color.rgb(248, 244, 236),
        Color.rgb(120, 92, 72),
        Color.rgb(246, 234, 214),
        Color.rgb(242, 248, 244),
        Color.rgb(114, 82, 110),
        Color.rgb(246, 250, 255),
      )
    val hairPalettes =
      intArrayOf(
        Color.rgb(58, 48, 46),
        Color.rgb(112, 76, 56),
        Color.rgb(42, 36, 38),
        Color.rgb(86, 62, 48),
      )

    for (i in 0 until count) {
      val orbitCx = 0.24f + ((i * 37 + 15) % 52) / 100f
      val orbitCy = 0.26f + ((i * 29 + 11) % 48) / 100f
      val orbitRx = 0.16f + (i % 3) * 0.065f
      val orbitRy = 0.13f + ((i + 1) % 3) * 0.055f
      val phase = i * (2f * PI.toFloat() / count)
      val sx = width * (orbitCx + cos(phase) * orbitRx)
      val sy = height * (orbitCy + sin(phase) * orbitRy)
      val speed = baseDim * (0.145f + (i % 3) * 0.025f)
      skaters.add(
        Skater(
          x = sx,
          y = sy,
          vx = -sin(phase) * speed,
          vy = cos(phase) * speed,
          angle = atan2(cos(phase), -sin(phase)),
          targetSpeed = speed,
          stridePhase = rng.nextFloat() * 6.28f,
          scale = baseDim * (0.062f + (i % 2) * 0.009f),
          coatColor = coatPalettes[i % coatPalettes.size],
          trimColor = trimPalettes[i % trimPalettes.size],
          hatColor = hatPalettes[i % hatPalettes.size],
          scarfColorA = scarfAs[i % scarfAs.size],
          scarfColorB = scarfBs[i % scarfBs.size],
          hairColor = hairPalettes[i % hairPalettes.size],
          orbitCxRatio = orbitCx,
          orbitCyRatio = orbitCy,
          orbitRxRatio = orbitRx,
          orbitRyRatio = orbitRy,
          orbitPhase = phase,
          orbitSpeed = (if (i % 2 == 0) 1f else -1f) * (0.34f + (i % 3) * 0.07f),
          figureEightFreq = if (i % 2 == 0) 2.0f else 1.5f,
        )
      )
    }
    drawOrder = IntArray(skaters.size) { it }

    // Populate floating snowflakes & translucent ice bubbles
    snowCount = (34 * density).toInt().coerceIn(18, 48)
    snowX = FloatArray(snowCount)
    snowY = FloatArray(snowCount)
    snowVx = FloatArray(snowCount)
    snowVy = FloatArray(snowCount)
    snowR = FloatArray(snowCount)
    snowAlpha = FloatArray(snowCount)
    snowPhase = FloatArray(snowCount)
    snowIsRing = BooleanArray(snowCount)
    for (i in 0 until snowCount) {
      snowX[i] = rng.nextFloat() * width
      snowY[i] = rng.nextFloat() * height
      snowVx[i] = 8f + rng.nextFloat() * 18f
      snowVy[i] = 18f + rng.nextFloat() * 28f
      val isRing = i % 4 == 0
      snowIsRing[i] = isRing
      snowR[i] = if (isRing) (3.2f + rng.nextFloat() * 4.0f) else (1.5f + rng.nextFloat() * 2.4f)
      snowAlpha[i] = if (isRing) (70f + rng.nextFloat() * 65f) else (150f + rng.nextFloat() * 90f)
      snowPhase[i] = rng.nextFloat() * 6.28f
    }

    // Clear transient buffers on resize
    uTrailHead = 0
    uTrailCount = 0
    lastUserX = -1f
    lastUserY = -1f
    for (i in 0 until maxPuffs) puffAge[i] = 999f
    for (i in 0 until maxBlooms) bloomAge[i] = 999f
  }

  private fun buildFrostFerns(width: Float, height: Float) {
    // Upper bound on segments: 6 floats per segment
    val maxSegs = 260
    val buf = FloatArray(maxSegs * 6)
    var count = 0
    val localRng = Random(7788)
    val base = minOf(width, height)

    fun pushSeg(x0: Float, y0: Float, x1: Float, y1: Float, w: Float, alpha: Float) {
      if (count >= maxSegs) return
      val idx = count * 6
      buf[idx] = x0
      buf[idx + 1] = y0
      buf[idx + 2] = x1
      buf[idx + 3] = y1
      buf[idx + 4] = w
      buf[idx + 5] = alpha
      count++
    }

    fun growBranch(
      x: Float,
      y: Float,
      angle: Float,
      len: Float,
      widthPx: Float,
      depth: Int,
      alpha: Float,
    ) {
      if (depth <= 0 || len < 6f || count >= maxSegs) return
      val nx = x + cos(angle) * len
      val ny = y + sin(angle) * len
      pushSeg(x, y, nx, ny, widthPx, alpha)

      // Delicate side pine-frost needles along main stem
      val needles = if (depth >= 2) 3 else 2
      for (n in 1..needles) {
        val t = n.toFloat() / (needles + 0.5f)
        val bx = x + (nx - x) * t
        val by = y + (ny - y) * t
        val nLen = len * (0.48f - t * 0.16f)
        val spread = 0.56f + localRng.nextFloat() * 0.18f
        pushSeg(bx, by, bx + cos(angle + spread) * nLen, by + sin(angle + spread) * nLen, widthPx * 0.65f, alpha * 0.85f)
        pushSeg(bx, by, bx + cos(angle - spread) * nLen, by + sin(angle - spread) * nLen, widthPx * 0.65f, alpha * 0.85f)
      }

      if (depth > 1) {
        growBranch(nx, ny, angle + 0.24f, len * 0.72f, widthPx * 0.72f, depth - 1, alpha * 0.88f)
        growBranch(nx, ny, angle - 0.28f, len * 0.66f, widthPx * 0.68f, depth - 1, alpha * 0.84f)
      }
    }

    // Lush frost fern cluster in top-right corner (signature look from screenshot)
    growBranch(width + 6f, -4f, Math.toRadians(142.0).toFloat(), base * 0.20f, 2.4f, 3, 0.72f)
    growBranch(width + 4f, height * 0.08f, Math.toRadians(166.0).toFloat(), base * 0.16f, 2.0f, 3, 0.64f)
    growBranch(width * 0.84f, -6f, Math.toRadians(112.0).toFloat(), base * 0.14f, 1.8f, 2, 0.58f)

    // Delicate frost cluster in bottom-left corner
    growBranch(-6f, height + 6f, Math.toRadians(-38.0).toFloat(), base * 0.18f, 2.1f, 3, 0.62f)
    growBranch(-4f, height * 0.86f, Math.toRadians(-14.0).toFloat(), base * 0.13f, 1.6f, 2, 0.52f)

    // Subtle tiny crystal twigs in top-left & bottom-right corners
    growBranch(-4f, height * 0.06f, Math.toRadians(28.0).toFloat(), base * 0.11f, 1.5f, 2, 0.46f)
    growBranch(width + 4f, height * 0.92f, Math.toRadians(-152.0).toFloat(), base * 0.11f, 1.5f, 2, 0.46f)

    frostSegments = buf
    frostSegCount = count
  }

  private fun buildIceCracks(width: Float, height: Float) {
    val maxCracks = 36
    val buf = FloatArray(maxCracks * 5)
    var count = 0
    val localRng = Random(31415)
    val base = minOf(width, height)

    fun addCrackChain(startX: Float, startY: Float, baseAngle: Float, steps: Int, alpha: Float) {
      var cx = startX
      var cy = startY
      var a = baseAngle
      for (s in 0 until steps) {
        if (count >= maxCracks) return
        val len = base * (0.055f + localRng.nextFloat() * 0.075f)
        a += (localRng.nextFloat() - 0.5f) * 0.36f
        val nx = cx + cos(a) * len
        val ny = cy + sin(a) * len
        val idx = count * 5
        buf[idx] = cx
        buf[idx + 1] = cy
        buf[idx + 2] = nx
        buf[idx + 3] = ny
        buf[idx + 4] = alpha * (1f - s.toFloat() / (steps + 1.5f))
        count++
        cx = nx
        cy = ny
      }
    }

    // Long crisp diagonal skate-cut / crystalline ice hairlines like screenshot
    addCrackChain(width * 0.56f, height * 0.24f, Math.toRadians(-34.0).toFloat(), 5, 0.65f)
    addCrackChain(width * 0.30f, height * 0.72f, Math.toRadians(68.0).toFloat(), 4, 0.55f)
    addCrackChain(width * 0.04f, height * 0.52f, Math.toRadians(8.0).toFloat(), 5, 0.42f)
    addCrackChain(width * 0.72f, height * 0.68f, Math.toRadians(-162.0).toFloat(), 4, 0.40f)

    crackSegments = buf
    crackSegCount = count
  }

  fun onTap(x: Float, y: Float, style: TouchInteractionStyle) {
    pointerTargetX = x
    pointerTargetY = y
    lastUserX = x
    lastUserY = y
    pushUserTrailPoint(x, y, forceBreak = true)

    // Spawn expanding frost crystal bloom ring
    bloomX[bloomHead] = x
    bloomY[bloomHead] = y
    bloomR[bloomHead] = 6f
    bloomMaxR[bloomHead] = 64f + rng.nextFloat() * 28f
    bloomAge[bloomHead] = 0f
    bloomHead = (bloomHead + 1) % maxBlooms

    // Burst of sparkling shaved ice dust
    spawnIcePuffs(x, y, 10, 95f)

    val attract = style == TouchInteractionStyle.STARDUST_ATTRACTOR
    for (s in skaters) {
      val dx = s.x - x
      val dy = s.y - y
      val dist = hypot(dx, dy).coerceAtLeast(1f)
      if (attract) {
        s.attractTimer = 2.0f
      } else if (dist < 320f) {
        // Playful twirl & swoosh away carving a bright arc!
        s.spinTimer = 0.85f
        val push = 1.65f * s.targetSpeed
        s.vx = (dx / dist) * push
        s.vy = (dy / dist) * push
        spawnIcePuffs(s.x, s.y, 6, 65f)
      }
    }
  }

  fun onDrag(x: Float, y: Float, style: TouchInteractionStyle) {
    pointerTargetX = x
    pointerTargetY = y
    val dist = if (lastUserX >= 0f) hypot(x - lastUserX, y - lastUserY) else 0f
    if (dist > 6f || lastUserX < 0f) {
      pushUserTrailPoint(x, y, forceBreak = dist > 140f)
      if (rng.nextFloat() < 0.55f) {
        spawnIcePuffs(x, y, 2, 42f)
      }
      lastUserX = x
      lastUserY = y
    }
    if (style == TouchInteractionStyle.STARDUST_ATTRACTOR) {
      for (s in skaters) {
        s.attractTimer = 1.1f
      }
    }
  }

  fun onPointerUp() {
    lastUserX = -1f
    lastUserY = -1f
  }

  private fun pushUserTrailPoint(x: Float, y: Float, forceBreak: Boolean) {
    val prevIdx = (uTrailHead - 1 + maxUserTrail) % maxUserTrail
    var nx = 0f
    var ny = 1f
    if (!forceBreak && uTrailCount > 0) {
      val dx = x - uTrailX[prevIdx]
      val dy = y - uTrailY[prevIdx]
      val len = hypot(dx, dy).coerceAtLeast(0.001f)
      nx = -dy / len
      ny = dx / len
    }
    uTrailX[uTrailHead] = x
    uTrailY[uTrailHead] = y
    uTrailNx[uTrailHead] = nx
    uTrailNy[uTrailHead] = ny
    uTrailAge[uTrailHead] = 0f
    uTrailBreak[uTrailHead] = forceBreak
    uTrailHead = (uTrailHead + 1) % maxUserTrail
    if (uTrailCount < maxUserTrail) uTrailCount++
  }

  private fun spawnIcePuffs(x: Float, y: Float, count: Int, speed: Float) {
    for (i in 0 until count) {
      val a = rng.nextFloat() * (2f * PI.toFloat())
      val spd = speed * (0.35f + rng.nextFloat() * 0.85f)
      puffX[puffHead] = x + (rng.nextFloat() - 0.5f) * 8f
      puffY[puffHead] = y + (rng.nextFloat() - 0.5f) * 8f
      puffVx[puffHead] = cos(a) * spd
      puffVy[puffHead] = sin(a) * spd
      puffR[puffHead] = 1.8f + rng.nextFloat() * 2.8f
      puffAge[puffHead] = 0f
      puffMaxAge[puffHead] = 0.45f + rng.nextFloat() * 0.45f
      puffHead = (puffHead + 1) % maxPuffs
    }
  }

  fun update(dt: Float, width: Float, height: Float, config: WallpaperConfig) {
    val speedMul = config.speed
    val baseDim = minOf(width, height)

    // Update skaters along smooth sweeping figure-eight / curved orbits
    for (i in skaters.indices) {
      val s = skaters[i]
      if (s.spinTimer > 0f) {
        s.spinTimer = (s.spinTimer - dt).coerceAtLeast(0f)
      }
      if (s.attractTimer > 0f) {
        s.attractTimer = (s.attractTimer - dt).coerceAtLeast(0f)
      }

      s.orbitPhase += dt * s.orbitSpeed * speedMul
      val targetX: Float
      val targetY: Float
      if (s.attractTimer > 0f && pointerTargetX >= 0f) {
        val swirlAngle = s.orbitPhase * 2.1f
        val ringR = baseDim * 0.14f
        targetX = (pointerTargetX + cos(swirlAngle) * ringR).coerceIn(width * 0.08f, width * 0.92f)
        targetY = (pointerTargetY + sin(swirlAngle) * ringR).coerceIn(height * 0.10f, height * 0.90f)
      } else {
        targetX = width * (s.orbitCxRatio + cos(s.orbitPhase) * s.orbitRxRatio)
        targetY = height * (s.orbitCyRatio + sin(s.orbitPhase * s.figureEightFreq) * s.orbitRyRatio)
      }

      var steerX = targetX - s.x
      var steerY = targetY - s.y
      val steerDist = hypot(steerX, steerY).coerceAtLeast(1f)
      steerX = (steerX / steerDist) * s.targetSpeed * speedMul
      steerY = (steerY / steerDist) * s.targetSpeed * speedMul

      // Gentle avoidance between skaters so they glide gracefully past one another
      for (j in skaters.indices) {
        if (i == j) continue
        val o = skaters[j]
        val dx = s.x - o.x
        val dy = s.y - o.y
        val d = hypot(dx, dy)
        val minSep = s.scale * 2.8f
        if (d > 0.1f && d < minSep) {
          val push = (1f - d / minSep) * s.targetSpeed * 1.4f
          steerX += (dx / d) * push
          steerY += (dy / d) * push
        }
      }

      val blend = (dt * 2.4f).coerceAtMost(1f)
      s.vx += (steerX - s.vx) * blend
      s.vy += (steerY - s.vy) * blend

      s.x += s.vx * dt
      s.y += s.vy * dt

      // Soft rink edge wrap-cushion
      val pad = s.scale * 0.9f
      if (s.x < pad) {
        s.x = pad
        s.vx = kotlin.math.abs(s.vx) * 0.85f
      } else if (s.x > width - pad) {
        s.x = width - pad
        s.vx = -kotlin.math.abs(s.vx) * 0.85f
      }
      if (s.y < pad) {
        s.y = pad
        s.vy = kotlin.math.abs(s.vy) * 0.85f
      } else if (s.y > height - pad) {
        s.y = height - pad
        s.vy = -kotlin.math.abs(s.vy) * 0.85f
      }

      val spd = hypot(s.vx, s.vy).coerceAtLeast(1f)
      val desiredAngle = atan2(s.vy, s.vx)
      var diff = (desiredAngle - s.angle) % (2f * PI.toFloat())
      if (diff > PI.toFloat()) diff -= 2f * PI.toFloat()
      if (diff < -PI.toFloat()) diff += 2f * PI.toFloat()
      s.angle += diff * (dt * 6.5f).coerceAtMost(1f)
      s.stridePhase += dt * (4.2f + (spd / s.targetSpeed) * 2.4f) * speedMul

      // Age existing skate trail points
      for (t in 0 until s.trailCount) {
        val idx = (s.trailHead - 1 - t + s.maxTrail) % s.maxTrail
        s.trailAge[idx] += dt
      }

      // Emit new curved skate blade track point behind skater's feet
      s.trailTimer -= dt
      if (s.trailTimer <= 0f) {
        s.trailTimer = 0.048f
        val footX = s.x - cos(s.angle) * s.scale * 0.10f
        val footY = s.y + s.scale * 0.34f
        val nx = -sin(s.angle)
        val ny = cos(s.angle)
        val h = s.trailHead
        s.trailX[h] = footX
        s.trailY[h] = footY
        s.trailNx[h] = nx
        s.trailNy[h] = ny
        s.trailAge[h] = 0f
        s.trailHead = (h + 1) % s.maxTrail
        if (s.trailCount < s.maxTrail) s.trailCount++

        // Kick up delicate ice spray when turning sharply or spinning
        if (kotlin.math.abs(diff) > 0.25f || s.spinTimer > 0f) {
          spawnIcePuffs(footX, footY, 1, 36f)
        }
      }
    }

    // Age user swipe trail
    for (t in 0 until uTrailCount) {
      val idx = (uTrailHead - 1 - t + maxUserTrail) % maxUserTrail
      uTrailAge[idx] += dt
    }

    // Update snow & ice bubbles
    for (i in 0 until snowCount) {
      snowPhase[i] += dt * 1.8f
      snowX[i] += (snowVx[i] + sin(snowPhase[i]) * 12f) * dt * speedMul
      snowY[i] += snowVy[i] * dt * speedMul
      if (snowY[i] > height + 12f) {
        snowY[i] = -10f
        snowX[i] = rng.nextFloat() * width
      }
      if (snowX[i] > width + 12f) snowX[i] = -10f
    }

    // Update ice puffs
    for (i in 0 until maxPuffs) {
      if (puffAge[i] < puffMaxAge[i]) {
        puffAge[i] += dt
        puffVx[i] *= 0.93f
        puffVy[i] *= 0.93f
        puffX[i] += puffVx[i] * dt
        puffY[i] += puffVy[i] * dt
      }
    }

    // Update tap frost blooms
    for (i in 0 until maxBlooms) {
      if (bloomAge[i] < 0.72f) {
        bloomAge[i] += dt
        val p = (bloomAge[i] / 0.72f).coerceIn(0f, 1f)
        bloomR[i] = 6f + bloomMaxR[i] * (1f - (1f - p) * (1f - p))
      }
    }
  }

  fun draw(
    canvas: Canvas,
    width: Float,
    height: Float,
    timeSec: Float,
    palette: ColorPalettePreset,
  ) {
    // 1. Bright glacial frosted-ice lake gradient (cached!)
    if (cachedIceShader == null || cachedW != width || cachedH != height || cachedPalette != palette) {
      cachedW = width
      cachedH = height
      cachedPalette = palette
      val colors =
        when (palette) {
          ColorPalettePreset.TWILIGHT_SAKURA ->
            intArrayOf(
              Color.rgb(248, 242, 252),
              Color.rgb(226, 224, 246),
              Color.rgb(202, 218, 245),
              Color.rgb(182, 206, 238),
            )
          ColorPalettePreset.SUNSET_AMBER ->
            intArrayOf(
              Color.rgb(252, 246, 242),
              Color.rgb(232, 228, 236),
              Color.rgb(208, 224, 242),
              Color.rgb(186, 212, 236),
            )
          else ->
            intArrayOf(
              Color.rgb(240, 250, 255),
              Color.rgb(212, 236, 252),
              Color.rgb(184, 220, 246),
              Color.rgb(160, 204, 238),
            )
        }
      cachedIceShader =
        LinearGradient(
          0f,
          0f,
          width * 0.85f,
          height,
          colors,
          floatArrayOf(0f, 0.36f, 0.72f, 1f),
          Shader.TileMode.CLAMP,
        )
    }
    fillPaint.shader = cachedIceShader
    canvas.drawRect(0f, 0f, width, height, fillPaint)
    fillPaint.shader = null

    // 2. Soft glossy sunlight sheen bands across the frozen surface
    fillPaint.color = Color.argb(46, 255, 255, 255)
    for (b in 0..2) {
      val shift = sin(timeSec * 0.22f + b * 1.4f) * width * 0.03f
      val bx = width * (0.14f + b * 0.34f) + shift
      path.reset()
      path.moveTo(bx - width * 0.11f, 0f)
      path.lineTo(bx + width * 0.07f, 0f)
      path.lineTo(bx - width * 0.15f, height)
      path.lineTo(bx - width * 0.33f, height)
      path.close()
      canvas.drawPath(path, fillPaint)
    }

    // 3. Subtle icy crack hairlines on the frozen lake
    for (i in 0 until crackSegCount) {
      val idx = i * 5
      val x0 = crackSegments[idx]
      val y0 = crackSegments[idx + 1]
      val x1 = crackSegments[idx + 2]
      val y1 = crackSegments[idx + 3]
      val a = crackSegments[idx + 4]
      strokePaint.color = Color.argb((a * 115).toInt(), 112, 166, 208)
      strokePaint.strokeWidth = 2.1f
      canvas.drawLine(x0, y0 + 1.2f, x1, y1 + 1.2f, strokePaint)
      strokePaint.color = Color.argb((a * 210).toInt(), 255, 255, 255)
      strokePaint.strokeWidth = 1.2f
      canvas.drawLine(x0, y0, x1, y1, strokePaint)
    }

    // 4. Sweeping carved skate-blade trails behind each skater
    for (s in skaters) {
      drawSkaterCarveTrail(canvas, s)
    }

    // 5. User-carved swipe ice tracks
    drawUserCarveTrail(canvas)

    // 6. Tap frost crystal blooms
    for (i in 0 until maxBlooms) {
      val age = bloomAge[i]
      if (age >= 0.72f) continue
      val life = (1f - age / 0.72f).coerceIn(0f, 1f)
      val bx = bloomX[i]
      val by = bloomY[i]
      val br = bloomR[i]
      strokePaint.color = Color.argb((life * 140).toInt(), 102, 168, 218)
      strokePaint.strokeWidth = 2.4f * life + 0.8f
      canvas.drawCircle(bx, by, br, strokePaint)
      strokePaint.color = Color.argb((life * 220).toInt(), 255, 255, 255)
      strokePaint.strokeWidth = 1.5f * life + 0.5f
      canvas.drawCircle(bx, by, br * 0.82f, strokePaint)

      // 6-point delicate crystal star rays
      for (r in 0..5) {
        val a = r * (PI.toFloat() / 3f) + age * 0.4f
        val r0 = br * 0.35f
        val r1 = br * 0.92f
        canvas.drawLine(
          bx + cos(a) * r0,
          by + sin(a) * r0,
          bx + cos(a) * r1,
          by + sin(a) * r1,
          strokePaint,
        )
      }
    }

    // 7. Sort skaters by vertical position (far -> near) with zero allocations
    val n = skaters.size
    for (i in 0 until n) drawOrder[i] = i
    for (i in 1 until n) {
      val key = drawOrder[i]
      val keyY = skaters[key].y
      var j = i - 1
      while (j >= 0 && skaters[drawOrder[j]].y > keyY) {
        drawOrder[j + 1] = drawOrder[j]
        j--
      }
      drawOrder[j + 1] = key
    }

    for (k in 0 until n) {
      drawChibiSkater(canvas, skaters[drawOrder[k]], timeSec)
    }

    // 8. Shaved ice crystal puffs
    for (i in 0 until maxPuffs) {
      val age = puffAge[i]
      val maxA = puffMaxAge[i]
      if (age >= maxA) continue
      val life = (1f - age / maxA).coerceIn(0f, 1f)
      fillPaint.color = Color.argb((life * 230).toInt(), 255, 255, 255)
      canvas.drawCircle(puffX[i], puffY[i], puffR[i] * (0.5f + life * 0.7f), fillPaint)
    }

    // 9. Delicate corner frost-fern crystals framing the frosted screen
    for (i in 0 until frostSegCount) {
      val idx = i * 6
      val x0 = frostSegments[idx]
      val y0 = frostSegments[idx + 1]
      val x1 = frostSegments[idx + 2]
      val y1 = frostSegments[idx + 3]
      val w = frostSegments[idx + 4]
      val a = frostSegments[idx + 5]
      // Crisp glacial blue crystal shadow edge
      strokePaint.color = Color.argb((a * 165).toInt(), 92, 152, 204)
      strokePaint.strokeWidth = w + 0.9f
      canvas.drawLine(x0, y0 + 0.9f, x1, y1 + 0.9f, strokePaint)
      // Shimmering white frost needle
      strokePaint.color = Color.argb((a * 235).toInt(), 250, 254, 255)
      strokePaint.strokeWidth = w * 0.72f
      canvas.drawLine(x0, y0, x1, y1, strokePaint)
    }

    // 10. Floating snowflakes & icy specular bubbles
    for (i in 0 until snowCount) {
      if (snowIsRing[i]) {
        strokePaint.color = Color.argb(snowAlpha[i].toInt(), 150, 202, 238)
        strokePaint.strokeWidth = 1.2f
        canvas.drawCircle(snowX[i], snowY[i], snowR[i], strokePaint)
        fillPaint.color = Color.argb((snowAlpha[i] * 0.45f).toInt(), 255, 255, 255)
        canvas.drawCircle(snowX[i], snowY[i], snowR[i] * 0.85f, fillPaint)
      } else {
        fillPaint.color = Color.argb(snowAlpha[i].toInt(), 255, 255, 255)
        canvas.drawCircle(snowX[i], snowY[i], snowR[i], fillPaint)
      }
    }
  }

  private fun drawSkaterCarveTrail(canvas: Canvas, s: Skater) {
    if (s.trailCount < 2) return
    val maxLife = 3.2f
    val bladeSep = s.scale * 0.14f

    for (t in 0 until s.trailCount - 1) {
      val i0 = (s.trailHead - 1 - t + s.maxTrail) % s.maxTrail
      val i1 = (s.trailHead - 2 - t + s.maxTrail) % s.maxTrail
      val age = s.trailAge[i0]
      if (age >= maxLife) break
      val life = (1f - age / maxLife).coerceIn(0f, 1f)
      val x0 = s.trailX[i0]
      val y0 = s.trailY[i0]
      val x1 = s.trailX[i1]
      val y1 = s.trailY[i1]
      if ((x1 - x0) * (x1 - x0) + (y1 - y0) * (y1 - y0) > 120f * 120f) continue

      val ox0 = s.trailNx[i0] * bladeSep
      val oy0 = s.trailNy[i0] * bladeSep
      val ox1 = s.trailNx[i1] * bladeSep
      val oy1 = s.trailNy[i1] * bladeSep

      // Left & right skate blade grooves (soft ice blue shadow + crisp white highlight)
      strokePaint.strokeWidth = 2.0f * (0.4f + life * 0.6f)
      strokePaint.color = Color.argb((life * 95).toInt(), 108, 162, 206)
      canvas.drawLine(x0 + ox0, y0 + oy0 + 1f, x1 + ox1, y1 + oy1 + 1f, strokePaint)
      canvas.drawLine(x0 - ox0, y0 - oy0 + 1f, x1 - ox1, y1 - oy1 + 1f, strokePaint)

      strokePaint.strokeWidth = 1.4f * (0.4f + life * 0.6f)
      strokePaint.color = Color.argb((life * 225).toInt(), 255, 255, 255)
      canvas.drawLine(x0 + ox0, y0 + oy0, x1 + ox1, y1 + oy1, strokePaint)
      canvas.drawLine(x0 - ox0, y0 - oy0, x1 - ox1, y1 - oy1, strokePaint)
    }
  }

  private fun drawUserCarveTrail(canvas: Canvas) {
    if (uTrailCount < 2) return
    val maxLife = 3.6f
    val sep = 4.2f
    for (t in 0 until uTrailCount - 1) {
      val i0 = (uTrailHead - 1 - t + maxUserTrail) % maxUserTrail
      val i1 = (uTrailHead - 2 - t + maxUserTrail) % maxUserTrail
      if (uTrailBreak[i0]) continue
      val age = uTrailAge[i0]
      if (age >= maxLife) break
      val life = (1f - age / maxLife).coerceIn(0f, 1f)
      val x0 = uTrailX[i0]
      val y0 = uTrailY[i0]
      val x1 = uTrailX[i1]
      val y1 = uTrailY[i1]
      val ox0 = uTrailNx[i0] * sep
      val oy0 = uTrailNy[i0] * sep
      val ox1 = uTrailNx[i1] * sep
      val oy1 = uTrailNy[i1] * sep

      strokePaint.strokeWidth = 2.6f * (0.35f + life * 0.65f)
      strokePaint.color = Color.argb((life * 115).toInt(), 92, 158, 208)
      canvas.drawLine(x0 + ox0, y0 + oy0 + 1.2f, x1 + ox1, y1 + oy1 + 1.2f, strokePaint)
      canvas.drawLine(x0 - ox0, y0 - oy0 + 1.2f, x1 - ox1, y1 - oy1 + 1.2f, strokePaint)

      strokePaint.strokeWidth = 1.8f * (0.35f + life * 0.65f)
      strokePaint.color = Color.argb((life * 240).toInt(), 255, 255, 255)
      canvas.drawLine(x0 + ox0, y0 + oy0, x1 + ox1, y1 + oy1, strokePaint)
      canvas.drawLine(x0 - ox0, y0 - oy0, x1 - ox1, y1 - oy1, strokePaint)
    }
  }

  /**
   * Draws an adorable cozy chibi/isometric winter ice skater wearing a knit beanie,
   * puffy jacket, tiny skates, and a fluttering striped scarf trailing in the breeze.
   */
  private fun drawChibiSkater(canvas: Canvas, s: Skater, timeSec: Float) {
    val size = s.scale
    val facing = if (cos(s.angle) >= 0f) 1f else -1f
    val glideBob = sin(s.stridePhase * 2f) * size * 0.038f
    val stride = sin(s.stridePhase) * size * 0.14f
    val spinOffset = if (s.spinTimer > 0f) sin(s.spinTimer * 18f) * 0.35f else 0f
    val tiltDeg = (sin(s.stridePhase) * 6.5f + spinOffset * 32f) * facing

    // 1. Elongated soft glacial-blue drop shadow on the ice (bottom-right angle like screenshot)
    fillPaint.color = Color.argb(82, 82, 132, 178)
    canvas.save()
    canvas.translate(s.x + size * 0.24f, s.y + size * 0.36f)
    canvas.rotate(12f)
    tempRect.set(-size * 0.44f, -size * 0.14f, size * 0.56f, size * 0.16f)
    canvas.drawOval(tempRect, fillPaint)
    canvas.restore()

    // 2. Fluttering striped winter scarf ribbon behind skater (in world space, opposite velocity)
    val dirX = cos(s.angle)
    val dirY = sin(s.angle)
    val neckX = s.x - dirX * size * 0.04f
    val neckY = s.y - size * 0.20f + glideBob
    val tailBaseAngle = s.angle + PI.toFloat()
    val segCount = 5
    val segLen = size * 0.16f
    val scarfWidth = size * 0.15f
    var px = neckX
    var py = neckY
    for (i in 0 until segCount) {
      val wave = sin(timeSec * 8.5f + s.orbitPhase * 2f - i * 0.9f) * (0.28f + i * 0.09f)
      val segA = tailBaseAngle + wave
      val nx = px + cos(segA) * segLen
      val ny = py + sin(segA) * segLen - size * 0.02f
      strokePaint.color = if (i % 2 == 0) s.scarfColorA else s.scarfColorB
      strokePaint.strokeWidth = scarfWidth * (1f - i * 0.08f)
      canvas.drawLine(px, py, nx, ny, strokePaint)
      // Tiny dark outline sheen for crisp pixel-cozy readability
      px = nx
      py = ny
    }

    canvas.save()
    canvas.translate(s.x, s.y + glideBob)
    canvas.rotate(tiltDeg)
    canvas.scale(facing, 1f)

    // 3. Cute skating legs & metallic ice skate blades
    strokePaint.color = Color.rgb(66, 78, 94)
    strokePaint.strokeWidth = (size * 0.11f).coerceAtLeast(3f)
    canvas.drawLine(-size * 0.10f - stride * 0.5f, size * 0.08f, -size * 0.14f - stride, size * 0.28f, strokePaint)
    canvas.drawLine(size * 0.10f + stride * 0.5f, size * 0.08f, size * 0.14f + stride, size * 0.28f, strokePaint)

    // Tiny white/silver skate blades
    strokePaint.color = Color.rgb(225, 240, 250)
    strokePaint.strokeWidth = 2.0f
    canvas.drawLine(-size * 0.24f - stride, size * 0.32f, -size * 0.02f - stride, size * 0.32f, strokePaint)
    canvas.drawLine(size * 0.04f + stride, size * 0.32f, size * 0.26f + stride, size * 0.32f, strokePaint)

    // Cozy dark boots
    fillPaint.color = Color.rgb(52, 58, 68)
    tempRect.set(-size * 0.22f - stride, size * 0.21f, -size * 0.03f - stride, size * 0.31f)
    canvas.drawRoundRect(tempRect, 4f, 4f, fillPaint)
    tempRect.set(size * 0.05f + stride, size * 0.21f, size * 0.24f + stride, size * 0.31f)
    canvas.drawRoundRect(tempRect, 4f, 4f, fillPaint)

    // 4. Outstretched cozy coat arms & mittens
    val armSwing = sin(s.stridePhase) * size * 0.09f
    strokePaint.color = s.coatColor
    strokePaint.strokeWidth = (size * 0.15f).coerceAtLeast(4f)
    canvas.drawLine(-size * 0.16f, -size * 0.10f, -size * 0.42f, size * 0.02f - armSwing, strokePaint)
    canvas.drawLine(size * 0.16f, -size * 0.10f, size * 0.42f, size * 0.01f + armSwing, strokePaint)

    fillPaint.color = s.trimColor
    canvas.drawCircle(-size * 0.44f, size * 0.03f - armSwing, size * 0.085f, fillPaint)
    canvas.drawCircle(size * 0.44f, size * 0.02f + armSwing, size * 0.085f, fillPaint)

    // 5. Rounded puffy winter parka torso + cozy dark hem trim
    fillPaint.color = s.coatColor
    tempRect.set(-size * 0.27f, -size * 0.23f, size * 0.27f, size * 0.15f)
    canvas.drawRoundRect(tempRect, size * 0.18f, size * 0.18f, fillPaint)

    // Subtle crisp outline so light puffer jackets pop clearly on bright ice
    strokePaint.color = Color.argb(120, 48, 66, 86)
    strokePaint.strokeWidth = 1.4f
    canvas.drawRoundRect(tempRect, size * 0.18f, size * 0.18f, strokePaint)

    // Coat bottom trim band
    fillPaint.color = s.trimColor
    tempRect.set(-size * 0.26f, size * 0.06f, size * 0.26f, size * 0.15f)
    canvas.drawRoundRect(tempRect, size * 0.06f, size * 0.06f, fillPaint)

    // Center coat zip line
    strokePaint.color = Color.argb(110, 42, 56, 72)
    strokePaint.strokeWidth = 1.5f
    canvas.drawLine(size * 0.04f, -size * 0.18f, size * 0.04f, size * 0.12f, strokePaint)

    // Cozy neck scarf wrap
    fillPaint.color = s.scarfColorA
    tempRect.set(-size * 0.24f, -size * 0.27f, size * 0.24f, -size * 0.15f)
    canvas.drawRoundRect(tempRect, size * 0.08f, size * 0.08f, fillPaint)

    // 6. Cute round chibi head with warm face & tiny eyes
    val headY = -size * 0.39f
    val headR = size * 0.22f
    fillPaint.color = Color.rgb(244, 208, 184)
    canvas.drawCircle(0f, headY, headR, fillPaint)

    // Warm hair fringe framing face
    fillPaint.color = s.hairColor
    tempRect.set(-headR * 1.02f, headY - headR * 0.55f, headR * 0.45f, headY + headR * 0.62f)
    canvas.drawOval(tempRect, fillPaint)

    // Rosy cheek & cute dot eye
    fillPaint.color = Color.argb(105, 240, 128, 134)
    canvas.drawCircle(headR * 0.44f, headY + headR * 0.24f, headR * 0.18f, fillPaint)
    fillPaint.color = Color.rgb(36, 32, 38)
    canvas.drawCircle(headR * 0.52f, headY + headR * 0.02f, (headR * 0.11f).coerceAtLeast(1.4f), fillPaint)

    // 7. Cozy ribbed knit winter beanie + folded cuff + bouncy pom-pom!
    fillPaint.color = s.hatColor
    tempRect.set(-headR * 1.08f, headY - headR * 1.18f, headR * 1.08f, headY + headR * 0.10f)
    canvas.drawArc(tempRect, 180f, 180f, true, fillPaint)

    // Crisp beanie highlight outline
    strokePaint.color = Color.argb(95, 255, 255, 255)
    strokePaint.strokeWidth = 1.4f
    canvas.drawArc(tempRect, 205f, 110f, false, strokePaint)

    // Ribbed cuff brim
    fillPaint.color = shadeColor(s.hatColor, 0.80f)
    tempRect.set(-headR * 1.12f, headY - headR * 0.42f, headR * 1.12f, headY - headR * 0.06f)
    canvas.drawRoundRect(tempRect, headR * 0.18f, headR * 0.18f, fillPaint)

    // Bouncy white/cream pom-pom on top
    fillPaint.color = Color.rgb(246, 250, 255)
    canvas.drawCircle(-headR * 0.10f, headY - headR * 1.16f, headR * 0.28f, fillPaint)
    strokePaint.color = Color.argb(90, 92, 128, 160)
    strokePaint.strokeWidth = 1.1f
    canvas.drawCircle(-headR * 0.10f, headY - headR * 1.16f, headR * 0.28f, strokePaint)

    canvas.restore()
  }

  private fun shadeColor(color: Int, factor: Float): Int {
    val r = (Color.red(color) * factor).toInt().coerceIn(0, 255)
    val g = (Color.green(color) * factor).toInt().coerceIn(0, 255)
    val b = (Color.blue(color) * factor).toInt().coerceIn(0, 255)
    return Color.rgb(r, g, b)
  }
}
