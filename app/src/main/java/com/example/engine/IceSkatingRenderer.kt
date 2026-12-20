package com.example.engine

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import com.example.engine.WinterPropsDrawer.ActorPose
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
 * Coherent, story-driven winter lake diorama where nothing pops into existence out of nowhere.
 * The whole group of miniature characters works together through brisk, looping chapters:
 *   1) BUILD_STOVE    - carry bricks -> build dome clay stove w/ chimney -> light & warm -> pack away
 *   2) HOCKEY_MATCH   - carry netted goals in -> technical stickhandling/passing/shots -> carry goals out
 *   3) ICE_DRILL_FISH - bring spiral T-auger & bucket -> spin-drill hole -> fish w/ rod -> cover & pack
 *   4) KITE_FLYING    - prepare spools -> sprint to launch kites -> soar w/ tails -> reel down & pack
 *   5) SNOWMAN_BUILD  - roll snowballs inward -> stack & dress -> cheer -> brush rink clean
 *
 * Touch/Swipe:
 *   - Swipe carves crisp double skate tracks + snow spray.
 *   - Tap blooms frost crystals and triggers context-aware interaction (warm ember puff on stove,
 *     puck pass/shot nudge during hockey, fish bite at hole, wind gust for kites, cheer hop on snowman).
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

  private var cachedW = -1f
  private var cachedH = -1f
  private var cachedPalette: ColorPalettePreset? = null
  private var cachedIceShader: LinearGradient? = null

  // Precomputed frost fern segments: [x0, y0, x1, y1, width, alpha]
  private var frostSegments = FloatArray(0)
  private var frostSegCount = 0

  // Precomputed subtle frozen-lake crack lines: [x0, y0, x1, y1, alpha]
  private var crackSegments = FloatArray(0)
  private var crackSegCount = 0

  private enum class Chapter(val duration: Float) {
    BUILD_STOVE(11.8f),
    HOCKEY_MATCH(14.2f),
    ICE_DRILL_FISH(13.0f),
    KITE_FLYING(13.2f),
    SNOWMAN_BUILD(12.2f),
  }

  private var chapter = Chapter.BUILD_STOVE
  private var chapterTime = 0f

  // Stove state
  private var stoveX = 0f
  private var stoveY = 0f
  private var stoveBuildProgress = 0f
  private var stoveFireIntensity = 0f
  private var smokeSpawnTimer = 0f
  private var buildDustTimer = 0f

  // Hockey rink & physics state
  private var leftGoalX = 0f
  private var leftGoalY = 0f
  private var rightGoalX = 0f
  private var rightGoalY = 0f
  private var rinkLineAlpha = 0f
  private var goalsVisible = false
  private var puckX = 0f
  private var puckY = 0f
  private var puckVx = 0f
  private var puckVy = 0f
  private var puckOwnerIndex = -1
  private var puckActionCooldown = 0f
  private var puckDekePhase = 0f
  private var goalFlashLeft = 0f
  private var goalFlashRight = 0f
  private var goalPauseTimer = 0f

  // Ice drilling & fishing state
  private var holeX = 0f
  private var holeY = 0f
  private var holeOpenProgress = 0f
  private var showBucket = false
  private var augerActive = false
  private var augerSpin = 0f
  private var fishPhase = 0f
  private var fishJumpTimer = 0f
  private var drillChipTimer = 0f

  // Kite state
  private var kiteAltitude = 0f
  private var windGustBoost = 0f

  // Snowman state
  private var snowmanX = 0f
  private var snowmanY = 0f
  private var snowmanProgress = 0f

  private class Actor(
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
    var slotIndex: Int,
    var orbitPhase: Float,
    var pose: ActorPose = ActorPose.SKATE,
    var trailTimer: Float = 0f,
    var trailHead: Int = 0,
    var trailCount: Int = 0,
    var kiteColorA: Int = Color.rgb(232, 82, 82),
    var kiteColorB: Int = Color.rgb(252, 214, 92),
    var kiteX: Float = 0f,
    var kiteY: Float = 0f,
  ) {
    val maxTrail = 56
    val trailX = FloatArray(maxTrail)
    val trailY = FloatArray(maxTrail)
    val trailNx = FloatArray(maxTrail)
    val trailNy = FloatArray(maxTrail)
    val trailAge = FloatArray(maxTrail)
  }

  private val actors = mutableListOf<Actor>()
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

  // Snowflakes & icy bubbles
  private var snowCount = 0
  private var snowX = FloatArray(0)
  private var snowY = FloatArray(0)
  private var snowVx = FloatArray(0)
  private var snowVy = FloatArray(0)
  private var snowR = FloatArray(0)
  private var snowAlpha = FloatArray(0)
  private var snowPhase = FloatArray(0)
  private var snowIsRing = BooleanArray(0)

  // Particles (zero per-frame allocs)
  // kind: 0 = snow/ice puff, 1 = warm ember, 2 = soft smoke, 3 = festive confetti, 4 = clay/dust puff
  private val maxParticles = 120
  private val pX = FloatArray(maxParticles)
  private val pY = FloatArray(maxParticles)
  private val pVx = FloatArray(maxParticles)
  private val pVy = FloatArray(maxParticles)
  private val pR = FloatArray(maxParticles)
  private val pAge = FloatArray(maxParticles)
  private val pMaxAge = FloatArray(maxParticles)
  private val pColor = IntArray(maxParticles)
  private val pKind = IntArray(maxParticles)
  private var pHead = 0

  // Tap frost crystal blooms
  private val maxBlooms = 10
  private val bloomX = FloatArray(maxBlooms)
  private val bloomY = FloatArray(maxBlooms)
  private val bloomR = FloatArray(maxBlooms)
  private val bloomMaxR = FloatArray(maxBlooms)
  private val bloomAge = FloatArray(maxBlooms)
  private var bloomHead = 0

  private var initializedW = 0f
  private var initializedH = 0f
  private var lastDensity = -1f
  private val rng = Random(202612)

  private val teamRed = Color.rgb(218, 66, 72)
  private val teamTeal = Color.rgb(42, 152, 168)

  fun ensurePopulated(width: Float, height: Float, density: Float) {
    if (width <= 0f || height <= 0f) return
    val needResize = initializedW != width || initializedH != height
    val needDensity = kotlin.math.abs(lastDensity - density) > 0.15f
    if (!needResize && !needDensity && actors.isNotEmpty()) return

    initializedW = width
    initializedH = height
    lastDensity = density
    val baseDim = minOf(width, height)

    stoveX = width * 0.50f
    stoveY = height * 0.53f
    holeX = width * 0.50f
    holeY = height * 0.56f
    snowmanX = width * 0.50f
    snowmanY = height * 0.55f
    leftGoalX = -baseDim * 0.18f
    leftGoalY = height * 0.54f
    rightGoalX = width + baseDim * 0.18f
    rightGoalY = height * 0.54f
    puckX = width * 0.50f
    puckY = height * 0.54f

    buildFrostFerns(width, height)
    buildIceCracks(width, height)

    actors.clear()
    val count = (6).coerceAtMost((5 + density.toInt()).coerceIn(5, 6))
    val coatPalettes =
      intArrayOf(
        Color.rgb(220, 228, 236), // Cream puffer
        Color.rgb(112, 154, 198), // Glacial blue
        Color.rgb(196, 86, 88),   // Cranberry red
        Color.rgb(92, 146, 128),  // Pine sage
        Color.rgb(104, 118, 132), // Warm slate
        Color.rgb(198, 144, 102), // Caramel duffle
      )
    val trimPalettes =
      intArrayOf(
        Color.rgb(74, 86, 102),
        Color.rgb(58, 84, 118),
        Color.rgb(245, 240, 230),
        Color.rgb(212, 168, 92),
        Color.rgb(208, 122, 68),
        Color.rgb(108, 72, 52),
      )
    val hatPalettes =
      intArrayOf(
        Color.rgb(86, 98, 116),
        Color.rgb(122, 158, 196),
        Color.rgb(194, 62, 68),
        Color.rgb(68, 126, 108),
        Color.rgb(62, 70, 82),
        Color.rgb(156, 104, 68),
      )
    val scarfAs =
      intArrayOf(
        Color.rgb(224, 112, 86),
        Color.rgb(196, 148, 98),
        Color.rgb(48, 138, 98),
        Color.rgb(232, 190, 96),
        Color.rgb(218, 122, 72),
        Color.rgb(122, 188, 224),
      )
    val scarfBs =
      intArrayOf(
        Color.rgb(248, 244, 236),
        Color.rgb(120, 92, 72),
        Color.rgb(248, 244, 236),
        Color.rgb(244, 250, 246),
        Color.rgb(246, 234, 214),
        Color.rgb(246, 250, 255),
      )
    val hairPalettes =
      intArrayOf(
        Color.rgb(58, 48, 46),
        Color.rgb(112, 76, 56),
        Color.rgb(42, 36, 38),
        Color.rgb(86, 62, 48),
      )
    val kiteColorsA =
      intArrayOf(
        Color.rgb(234, 82, 82),
        Color.rgb(62, 178, 212),
        Color.rgb(246, 184, 68),
        Color.rgb(74, 192, 134),
      )
    val kiteColorsB =
      intArrayOf(
        Color.rgb(255, 232, 132),
        Color.rgb(250, 252, 255),
        Color.rgb(224, 88, 108),
        Color.rgb(255, 246, 196),
      )

    for (i in 0 until count) {
      val side = if (i % 2 == 0) 0.08f else 0.92f
      val startX = width * side
      val startY = height * (0.38f + (i / 2) * 0.14f)
      val speed = baseDim * (0.21f + (i % 3) * 0.025f)
      actors.add(
        Actor(
          x = startX,
          y = startY,
          vx = 0f,
          vy = 0f,
          angle = if (i % 2 == 0) 0f else PI.toFloat(),
          targetSpeed = speed,
          stridePhase = rng.nextFloat() * 6.28f,
          scale = baseDim * (0.056f + (i % 2) * 0.006f),
          coatColor = coatPalettes[i % coatPalettes.size],
          trimColor = trimPalettes[i % trimPalettes.size],
          hatColor = hatPalettes[i % hatPalettes.size],
          scarfColorA = scarfAs[i % scarfAs.size],
          scarfColorB = scarfBs[i % scarfBs.size],
          hairColor = hairPalettes[i % hairPalettes.size],
          slotIndex = i,
          orbitPhase = i * 1.25f,
          kiteColorA = kiteColorsA[i % kiteColorsA.size],
          kiteColorB = kiteColorsB[i % kiteColorsB.size],
          kiteX = startX,
          kiteY = startY - baseDim * 0.06f,
        )
      )
    }
    drawOrder = IntArray(actors.size) { it }

    snowCount = (36 * density).toInt().coerceIn(20, 52)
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
      snowVx[i] = 10f + rng.nextFloat() * 18f
      snowVy[i] = 18f + rng.nextFloat() * 26f
      val isRing = i % 4 == 0
      snowIsRing[i] = isRing
      snowR[i] = if (isRing) (3.0f + rng.nextFloat() * 3.8f) else (1.5f + rng.nextFloat() * 2.4f)
      snowAlpha[i] = if (isRing) (72f + rng.nextFloat() * 64f) else (155f + rng.nextFloat() * 88f)
      snowPhase[i] = rng.nextFloat() * 6.28f
    }

    uTrailHead = 0
    uTrailCount = 0
    lastUserX = -1f
    lastUserY = -1f
    for (i in 0 until maxParticles) pAge[i] = 999f
    for (i in 0 until maxBlooms) bloomAge[i] = 999f

    chapter = Chapter.BUILD_STOVE
    chapterTime = 0f
    resetChapterFlags()
  }

  private fun resetChapterFlags() {
    stoveBuildProgress = 0f
    stoveFireIntensity = 0f
    rinkLineAlpha = 0f
    goalsVisible = false
    puckOwnerIndex = -1
    puckActionCooldown = 0.6f
    goalFlashLeft = 0f
    goalFlashRight = 0f
    goalPauseTimer = 0f
    holeOpenProgress = 0f
    showBucket = false
    augerActive = false
    fishJumpTimer = 0f
    kiteAltitude = 0f
    snowmanProgress = 0f
  }

  private fun advanceChapter() {
    val entries = Chapter.entries
    chapter = entries[(chapter.ordinal + 1) % entries.size]
    chapterTime = 0f
    resetChapterFlags()
    if (chapter == Chapter.HOCKEY_MATCH) {
      puckX = initializedW * 0.50f
      puckY = initializedH * 0.54f
      puckVx = 0f
      puckVy = 0f
      puckOwnerIndex = 2.coerceAtMost(actors.lastIndex)
    }
  }

  private fun buildFrostFerns(width: Float, height: Float) {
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

    growBranch(width + 6f, -4f, Math.toRadians(142.0).toFloat(), base * 0.20f, 2.4f, 3, 0.72f)
    growBranch(width + 4f, height * 0.08f, Math.toRadians(166.0).toFloat(), base * 0.16f, 2.0f, 3, 0.64f)
    growBranch(width * 0.84f, -6f, Math.toRadians(112.0).toFloat(), base * 0.14f, 1.8f, 2, 0.58f)

    growBranch(-6f, height + 6f, Math.toRadians(-38.0).toFloat(), base * 0.18f, 2.1f, 3, 0.62f)
    growBranch(-4f, height * 0.86f, Math.toRadians(-14.0).toFloat(), base * 0.13f, 1.6f, 2, 0.52f)

    growBranch(-4f, height * 0.06f, Math.toRadians(28.0).toFloat(), base * 0.11f, 1.5f, 2, 0.46f)
    growBranch(width + 4f, height * 0.92f, Math.toRadians(-152.0).toFloat(), base * 0.11f, 1.5f, 2, 0.46f)

    frostSegments = buf
    frostSegCount = count
  }

  private fun buildIceCracks(width: Float, height: Float) {
    val maxCracks = 34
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
        val len = base * (0.055f + localRng.nextFloat() * 0.072f)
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

    addCrackChain(width * 0.56f, height * 0.24f, Math.toRadians(-34.0).toFloat(), 5, 0.58f)
    addCrackChain(width * 0.32f, height * 0.68f, Math.toRadians(68.0).toFloat(), 4, 0.46f)
    addCrackChain(width * 0.04f, height * 0.52f, Math.toRadians(8.0).toFloat(), 4, 0.36f)
    addCrackChain(width * 0.72f, height * 0.64f, Math.toRadians(-162.0).toFloat(), 4, 0.36f)

    crackSegments = buf
    crackSegCount = count
  }

  fun onTap(x: Float, y: Float, style: TouchInteractionStyle) {
    lastUserX = x
    lastUserY = y
    pushUserTrailPoint(x, y, forceBreak = true)

    // Crisp frost crystal bloom ring at tap spot
    bloomX[bloomHead] = x
    bloomY[bloomHead] = y
    bloomR[bloomHead] = 6f
    bloomMaxR[bloomHead] = 62f + rng.nextFloat() * 24f
    bloomAge[bloomHead] = 0f
    bloomHead = (bloomHead + 1) % maxBlooms

    spawnParticles(x, y, count = 8, speed = 82f, kind = 0, color = Color.WHITE)

    // Logical context-aware tap reaction matching the active chapter!
    when (chapter) {
      Chapter.BUILD_STOVE -> {
        if (stoveFireIntensity > 0.2f) {
          spawnParticles(stoveX, stoveY - minOf(initializedW, initializedH) * 0.04f, 6, 62f, kind = 1, color = Color.rgb(255, 198, 86))
        } else {
          spawnParticles(stoveX, stoveY, 6, 54f, kind = 4, color = Color.rgb(214, 158, 126))
        }
      }
      Chapter.HOCKEY_MATCH -> {
        if (goalsVisible && goalPauseTimer <= 0f) {
          val dx = x - puckX
          val dy = y - puckY
          val d = hypot(dx, dy).coerceAtLeast(1f)
          val spd = minOf(initializedW, initializedH) * 0.85f
          puckOwnerIndex = -1
          puckVx = (dx / d) * spd
          puckVy = (dy / d) * spd
          puckActionCooldown = 0.45f
          spawnParticles(puckX, puckY, 6, 65f, kind = 0, color = Color.WHITE)
        }
      }
      Chapter.ICE_DRILL_FISH -> {
        if (holeOpenProgress > 0.7f) {
          fishJumpTimer = 1.0f
          spawnParticles(holeX, holeY, 8, 56f, kind = 0, color = Color.rgb(214, 244, 255))
        }
      }
      Chapter.KITE_FLYING -> {
        windGustBoost = 1.0f
        spawnParticles(x, y, 10, 120f, kind = 0, color = Color.rgb(232, 248, 255))
      }
      Chapter.SNOWMAN_BUILD -> {
        val confetti = intArrayOf(
          Color.rgb(238, 78, 86),
          Color.rgb(252, 206, 84),
          Color.rgb(66, 204, 134),
          Color.rgb(86, 198, 244),
        )
        for (c in confetti) spawnParticles(snowmanX, snowmanY - minOf(initializedW, initializedH) * 0.06f, 2, 74f, kind = 3, color = c)
      }
    }
  }

  fun onDrag(x: Float, y: Float, style: TouchInteractionStyle) {
    val dist = if (lastUserX >= 0f) hypot(x - lastUserX, y - lastUserY) else 0f
    if (dist > 6f || lastUserX < 0f) {
      pushUserTrailPoint(x, y, forceBreak = dist > 140f)
      if (rng.nextFloat() < 0.55f) {
        spawnParticles(x, y, 2, 42f, kind = 0, color = Color.WHITE)
      }
      if (chapter == Chapter.KITE_FLYING) {
        windGustBoost = (windGustBoost + 0.15f).coerceAtMost(1.0f)
      }
      lastUserX = x
      lastUserY = y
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

  private fun spawnParticles(
    x: Float,
    y: Float,
    count: Int,
    speed: Float,
    kind: Int,
    color: Int,
  ) {
    for (i in 0 until count) {
      val a =
        when (kind) {
          1, 2 -> (-PI.toFloat() / 2f) + (rng.nextFloat() - 0.5f) * 0.85f
          3 -> (-PI.toFloat() / 2f) + (rng.nextFloat() - 0.5f) * 1.8f
          else -> rng.nextFloat() * (2f * PI.toFloat())
        }
      val spd = speed * (0.4f + rng.nextFloat() * 0.8f)
      pX[pHead] = x + (rng.nextFloat() - 0.5f) * 8f
      pY[pHead] = y + (rng.nextFloat() - 0.5f) * 6f
      pVx[pHead] = cos(a) * spd
      pVy[pHead] = sin(a) * spd
      pR[pHead] =
        when (kind) {
          2 -> 5.5f + rng.nextFloat() * 5.5f
          1 -> 1.8f + rng.nextFloat() * 2.2f
          3 -> 2.4f + rng.nextFloat() * 2.2f
          4 -> 2.8f + rng.nextFloat() * 2.8f
          else -> 1.8f + rng.nextFloat() * 2.6f
        }
      pAge[pHead] = 0f
      pMaxAge[pHead] =
        when (kind) {
          2 -> 1.45f + rng.nextFloat() * 0.6f
          1 -> 0.78f + rng.nextFloat() * 0.55f
          3 -> 1.1f + rng.nextFloat() * 0.5f
          4 -> 0.65f + rng.nextFloat() * 0.35f
          else -> 0.48f + rng.nextFloat() * 0.40f
        }
      pColor[pHead] = color
      pKind[pHead] = kind
      pHead = (pHead + 1) % maxParticles
    }
  }

  fun update(dt: Float, width: Float, height: Float, config: WallpaperConfig) {
    val speedMul = config.speed
    val baseDim = minOf(width, height)

    chapterTime += dt * speedMul
    if (chapterTime >= chapter.duration) {
      advanceChapter()
    }

    if (windGustBoost > 0f) windGustBoost = (windGustBoost - dt * 0.8f).coerceAtLeast(0f)
    if (goalFlashLeft > 0f) goalFlashLeft = (goalFlashLeft - dt * 1.4f).coerceAtLeast(0f)
    if (goalFlashRight > 0f) goalFlashRight = (goalFlashRight - dt * 1.4f).coerceAtLeast(0f)

    when (chapter) {
      Chapter.BUILD_STOVE -> updateBuildStove(dt, width, height, baseDim, speedMul)
      Chapter.HOCKEY_MATCH -> updateHockeyMatch(dt, width, height, baseDim, speedMul)
      Chapter.ICE_DRILL_FISH -> updateIceDrillFish(dt, width, height, baseDim, speedMul)
      Chapter.KITE_FLYING -> updateKiteFlying(dt, width, height, baseDim, speedMul)
      Chapter.SNOWMAN_BUILD -> updateSnowmanBuild(dt, width, height, baseDim, speedMul)
    }

    // Age user swipe trail
    for (t in 0 until uTrailCount) {
      val idx = (uTrailHead - 1 - t + maxUserTrail) % maxUserTrail
      uTrailAge[idx] += dt
    }

    // Update snow
    for (i in 0 until snowCount) {
      snowPhase[i] += dt * 1.8f
      val gustX = windGustBoost * 68f
      snowX[i] += (snowVx[i] + gustX + sin(snowPhase[i]) * 11f) * dt * speedMul
      snowY[i] += snowVy[i] * dt * speedMul
      if (snowY[i] > height + 12f) {
        snowY[i] = -10f
        snowX[i] = rng.nextFloat() * width
      }
      if (snowX[i] > width + 12f) snowX[i] = -10f
    }

    // Update particles
    for (i in 0 until maxParticles) {
      if (pAge[i] < pMaxAge[i]) {
        pAge[i] += dt
        val k = pKind[i]
        if (k == 3) {
          pVy[i] += 110f * dt
          pVx[i] *= 0.96f
        } else if (k == 0 || k == 4) {
          pVx[i] *= 0.93f
          pVy[i] *= 0.93f
        } else {
          pVx[i] += sin(pAge[i] * 6f + i) * 18f * dt
        }
        pX[i] += pVx[i] * dt
        pY[i] += pVy[i] * dt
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

  private fun updateBuildStove(dt: Float, width: Float, height: Float, baseDim: Float, speedMul: Float) {
    val t = chapterTime
    val ringR = baseDim * 0.145f
    val n = actors.size
    when {
      t < 2.4f -> {
        // Phase 1: Carry clay bricks in from sides to center stove site
        stoveBuildProgress = ((t - 1.2f) / 1.2f).coerceIn(0f, 0.18f)
        stoveFireIntensity = 0f
        for (i in 0 until n) {
          val a = actors[i]
          val seatAng = (i.toFloat() / n) * (2f * PI.toFloat()) - PI.toFloat() / 2f
          val tx = stoveX + cos(seatAng) * ringR
          val ty = stoveY + sin(seatAng) * ringR * 0.65f
          a.pose = ActorPose.CARRY_BRICK
          steerActor(a, tx, ty, stoveX, stoveY, dt, width, height, 1.0f * speedMul, leaveTrail = true)
        }
      }
      t < 5.6f -> {
        // Phase 2: Kneel/pat and trowel bricks to build the dome brick stove + chimney
        stoveBuildProgress = 0.18f + ((t - 2.4f) / 3.0f).coerceIn(0f, 0.82f)
        stoveFireIntensity = 0f
        buildDustTimer -= dt
        if (buildDustTimer <= 0f) {
          buildDustTimer = 0.22f
          spawnParticles(stoveX, stoveY - baseDim * 0.03f, 3, 46f, kind = 4, color = Color.rgb(218, 174, 146))
        }
        for (i in 0 until n) {
          val a = actors[i]
          val seatAng = (i.toFloat() / n) * (2f * PI.toFloat()) - PI.toFloat() / 2f
          val bob = sin(t * 6f + i) * 4f
          val tx = stoveX + cos(seatAng) * (ringR * 0.92f)
          val ty = stoveY + sin(seatAng) * (ringR * 0.62f) + bob
          a.pose = ActorPose.PAT_BUILD
          steerActor(a, tx, ty, stoveX, stoveY, dt, width, height, 0.72f * speedMul, leaveTrail = false)
        }
      }
      t < 9.4f -> {
        // Phase 3: Light stove inside hearth door -> chimney puffs gentle smoke -> gather & warm hands!
        stoveBuildProgress = 1f
        val litP = ((t - 5.6f) / 0.8f).coerceIn(0f, 1f)
        stoveFireIntensity = litP
        smokeSpawnTimer -= dt
        if (smokeSpawnTimer <= 0f) {
          smokeSpawnTimer = 0.28f
          val chimneyX = stoveX + baseDim * 0.025f
          val chimneyY = stoveY - baseDim * 0.145f
          spawnParticles(chimneyX, chimneyY, 1, 28f, kind = 2, color = Color.rgb(240, 246, 252))
          if (rng.nextFloat() < 0.35f) {
            spawnParticles(stoveX, stoveY - baseDim * 0.015f, 1, 24f, kind = 1, color = Color.rgb(255, 198, 92))
          }
        }
        for (i in 0 until n) {
          val a = actors[i]
          val seatAng = (i.toFloat() / n) * (2f * PI.toFloat()) - PI.toFloat() / 2f
          val tx = stoveX + cos(seatAng) * (ringR * 1.05f)
          val ty = stoveY + sin(seatAng) * (ringR * 0.72f)
          a.pose = ActorPose.WARM_HANDS
          steerActor(a, tx, ty, stoveX, stoveY, dt, width, height, 0.68f * speedMul, leaveTrail = false)
        }
      }
      else -> {
        // Phase 4: Extinguish with steam puff, pack bricks neatly away to the ice edge
        val p = ((t - 9.4f) / 2.2f).coerceIn(0f, 1f)
        if (stoveFireIntensity > 0.1f && p > 0.05f) {
          spawnParticles(stoveX, stoveY - baseDim * 0.02f, 5, 42f, kind = 2, color = Color.WHITE)
        }
        stoveFireIntensity = (1f - p * 3f).coerceIn(0f, 1f)
        stoveBuildProgress = (1f - p * 1.15f).coerceIn(0f, 1f)
        for (i in 0 until n) {
          val a = actors[i]
          val edgeX = if (i % 2 == 0) width * 0.07f else width * 0.93f
          val edgeY = height * (0.34f + (i / 2) * 0.16f)
          a.pose = ActorPose.CARRY_BRICK
          steerActor(a, edgeX, edgeY, edgeX, edgeY, dt, width, height, 1.15f * speedMul, leaveTrail = true)
        }
      }
    }
  }

  private fun updateHockeyMatch(dt: Float, width: Float, height: Float, baseDim: Float, speedMul: Float) {
    val t = chapterTime
    val goalTargetLeftX = width * 0.17f
    val goalTargetRightX = width * 0.83f
    val goalTargetY = height * 0.54f
    val goalW = baseDim * 0.095f
    val n = actors.size
    goalsVisible = true

    when {
      t < 2.6f -> {
        // Phase 1: Physically carry left & right hockey goals onto the ice!
        val p = (t / 2.4f).coerceIn(0f, 1f)
        val ease = 1f - (1f - p) * (1f - p)
        leftGoalX = -goalW + (goalTargetLeftX + goalW) * ease
        leftGoalY = goalTargetY
        rightGoalX = (width + goalW) - (width + goalW - goalTargetRightX) * ease
        rightGoalY = goalTargetY
        rinkLineAlpha = ease
        puckX = width * 0.50f
        puckY = goalTargetY
        puckVx = 0f
        puckVy = 0f

        for (i in 0 until n) {
          val a = actors[i]
          a.pose = ActorPose.HOCKEY_CARRY
          val tx: Float
          val ty: Float
          when (i) {
            0 -> {
              tx = leftGoalX + goalW * 0.55f
              ty = leftGoalY - baseDim * 0.02f
            }
            1 -> {
              tx = rightGoalX - goalW * 0.55f
              ty = rightGoalY - baseDim * 0.02f
            }
            else -> {
              val teamLeft = i % 2 == 0
              tx = width * (if (teamLeft) 0.36f else 0.64f)
              ty = goalTargetY + (if (i < 4) -1f else 1f) * height * 0.11f
            }
          }
          steerActor(a, tx, ty, width * 0.5f, goalTargetY, dt, width, height, 1.05f * speedMul, leaveTrail = true)
        }
      }
      t < 11.8f -> {
        // Phase 2: Real tactical mini hockey game!
        leftGoalX = goalTargetLeftX
        rightGoalX = goalTargetRightX
        leftGoalY = goalTargetY
        rightGoalY = goalTargetY
        rinkLineAlpha = 1f

        if (goalPauseTimer > 0f) {
          goalPauseTimer -= dt
          for (i in 0 until n) {
            val a = actors[i]
            val scoringTeamEven = goalFlashRight > 0f
            val isScorerTeam = (i % 2 == 0) == scoringTeamEven
            a.pose = if (isScorerTeam) ActorPose.CHEER else ActorPose.HOCKEY_PLAY
            steerActor(a, a.x, a.y, width * 0.5f, goalTargetY, dt, width, height, 0.3f, leaveTrail = false)
          }
          if (goalPauseTimer <= 0f) {
            puckX = width * 0.50f
            puckY = goalTargetY
            puckVx = 0f
            puckVy = 0f
            puckOwnerIndex = if (rng.nextBoolean()) 2.coerceAtMost(n - 1) else 3.coerceAtMost(n - 1)
          }
          return
        }

        puckActionCooldown = (puckActionCooldown - dt).coerceAtLeast(0f)
        puckDekePhase += dt * 11f * speedMul

        // Puck physics when free (passing / shooting)
        if (puckOwnerIndex !in 0 until n) {
          puckX += puckVx * dt
          puckY += puckVy * dt
          puckVx *= 0.985f
          puckVy *= 0.985f

          // Soft rink boards bounce
          val topBoard = height * 0.24f
          val botBoard = height * 0.84f
          if (puckY < topBoard) {
            puckY = topBoard
            puckVy = kotlin.math.abs(puckVy) * 0.78f
          } else if (puckY > botBoard) {
            puckY = botBoard
            puckVy = -kotlin.math.abs(puckVy) * 0.78f
          }

          // Check goalie saves & goals!
          val goalHalfY = baseDim * 0.082f
          if (puckX <= leftGoalX + goalW * 0.32f) {
            if (kotlin.math.abs(puckY - leftGoalY) < goalHalfY) {
              if (actors.isNotEmpty() && hypot(actors[0].x - puckX, actors[0].y - puckY) < baseDim * 0.068f) {
                // Crisp goalie pad save!
                puckVx = kotlin.math.abs(puckVx) * 0.75f + 60f
                puckVy += (rng.nextFloat() - 0.5f) * 90f
                spawnParticles(puckX, puckY, 6, 62f, kind = 0, color = Color.WHITE)
              } else {
                // GOAL for Teal team!
                goalFlashLeft = 1.0f
                goalPauseTimer = 1.45f
                spawnParticles(leftGoalX, leftGoalY, 14, 96f, kind = 3, color = teamTeal)
              }
            } else {
              puckX = leftGoalX + goalW * 0.32f
              puckVx = kotlin.math.abs(puckVx) * 0.75f
            }
          } else if (puckX >= rightGoalX - goalW * 0.32f) {
            if (kotlin.math.abs(puckY - rightGoalY) < goalHalfY) {
              if (n > 1 && hypot(actors[1].x - puckX, actors[1].y - puckY) < baseDim * 0.068f) {
                puckVx = -kotlin.math.abs(puckVx) * 0.75f - 60f
                puckVy += (rng.nextFloat() - 0.5f) * 90f
                spawnParticles(puckX, puckY, 6, 62f, kind = 0, color = Color.WHITE)
              } else {
                // GOAL for Red team!
                goalFlashRight = 1.0f
                goalPauseTimer = 1.45f
                spawnParticles(rightGoalX, rightGoalY, 14, 96f, kind = 3, color = teamRed)
              }
            } else {
              puckX = rightGoalX - goalW * 0.32f
              puckVx = -kotlin.math.abs(puckVx) * 0.75f
            }
          }

          // Allow closest skater to cleanly receive/intercept puck
          if (puckActionCooldown <= 0f) {
            for (i in 2 until n) {
              if (hypot(actors[i].x - puckX, actors[i].y - puckY) < baseDim * 0.065f) {
                puckOwnerIndex = i
                puckActionCooldown = 1.05f + rng.nextFloat() * 0.65f
                break
              }
            }
          }
        } else {
          // Smooth rhythmic stickhandling / deking in front of carrier's blade!
          val carrier = actors[puckOwnerIndex]
          val teamEven = puckOwnerIndex % 2 == 0
          val attackDir = if (teamEven) 1f else -1f
          val dekeSide = sin(puckDekePhase) * carrier.scale * 0.24f
          puckX = carrier.x + attackDir * carrier.scale * 0.62f
          puckY = carrier.y + carrier.scale * 0.28f + dekeSide

          // After stickhandling for a moment, execute a real wrist pass OR shot on goal!
          if (puckActionCooldown <= 0f) {
            val targetGoalX = if (teamEven) rightGoalX else leftGoalX
            val distToGoal = kotlin.math.abs(targetGoalX - carrier.x)
            val teammateIdx = (2 until n).firstOrNull { it != puckOwnerIndex && (it % 2 == 0) == teamEven }
            if (distToGoal < width * 0.36f || teammateIdx == null || rng.nextFloat() < 0.45f) {
              // Wrist shot aimed cleanly toward upper or lower net corner!
              val aimY = goalTargetY + (if (rng.nextBoolean()) -1f else 1f) * baseDim * 0.05f
              val dx = targetGoalX - puckX
              val dy = aimY - puckY
              val d = hypot(dx, dy).coerceAtLeast(1f)
              val shotSpd = baseDim * 0.92f * speedMul
              puckOwnerIndex = -1
              puckVx = (dx / d) * shotSpd
              puckVy = (dy / d) * shotSpd
              puckActionCooldown = 0.55f
              spawnParticles(puckX, puckY, 5, 58f, kind = 0, color = Color.WHITE)
            } else {
              // Crisp tape-to-tape pass to teammate!
              val mate = actors[teammateIdx]
              val dx = mate.x - puckX
              val dy = mate.y - puckY
              val d = hypot(dx, dy).coerceAtLeast(1f)
              val passSpd = baseDim * 0.68f * speedMul
              puckOwnerIndex = -1
              puckVx = (dx / d) * passSpd
              puckVy = (dy / d) * passSpd
              puckActionCooldown = 0.35f
            }
          }
        }

        // Update goalie & skater tactical movement
        for (i in 0 until n) {
          val a = actors[i]
          a.pose = ActorPose.HOCKEY_PLAY
          val teamEven = i % 2 == 0
          val tx: Float
          val ty: Float
          when (i) {
            0 -> {
              // Red goalie guards left crease tracking puck Y
              tx = leftGoalX + goalW * 0.62f
              ty = puckY.coerceIn(leftGoalY - baseDim * 0.068f, leftGoalY + baseDim * 0.068f)
            }
            1 -> {
              // Teal goalie guards right crease tracking puck Y
              tx = rightGoalX - goalW * 0.62f
              ty = puckY.coerceIn(rightGoalY - baseDim * 0.068f, rightGoalY + baseDim * 0.068f)
            }
            puckOwnerIndex -> {
              // Puck carrier drives diagonally toward opposing slot while deking
              tx = if (teamEven) width * 0.66f else width * 0.34f
              ty = goalTargetY + sin(t * 2.2f + i) * height * 0.14f
            }
            else -> {
              // Open winger/defender either chases loose puck or gets open for a pass
              if (puckOwnerIndex < 0 && i == closestSkaterIndex(puckX, puckY)) {
                tx = puckX
                ty = puckY
              } else {
                val laneY = if (i < 4) goalTargetY - height * 0.14f else goalTargetY + height * 0.14f
                tx = (puckX + (if (teamEven) width * 0.08f else -width * 0.08f)).coerceIn(width * 0.25f, width * 0.75f)
                ty = laneY + sin(t * 1.8f + i) * height * 0.04f
              }
            }
          }
          val spd = if (i < 2) 0.92f else 1.24f
          steerActor(a, tx, ty, puckX, puckY, dt, width, height, spd * speedMul, leaveTrail = true)
        }
      }
      else -> {
        // Phase 3: Carry both hockey goals briskly off the ice so rink is clean again!
        val p = ((t - 11.8f) / 2.2f).coerceIn(0f, 1f)
        leftGoalX = goalTargetLeftX - (goalTargetLeftX + goalW * 1.3f) * p
        rightGoalX = goalTargetRightX + (width + goalW * 1.3f - goalTargetRightX) * p
        rinkLineAlpha = (1f - p * 1.4f).coerceIn(0f, 1f)
        puckOwnerIndex = -1
        for (i in 0 until n) {
          val a = actors[i]
          a.pose = ActorPose.HOCKEY_CARRY
          val tx: Float
          val ty: Float
          when (i) {
            0 -> {
              tx = leftGoalX + goalW * 0.55f
              ty = leftGoalY - baseDim * 0.02f
            }
            1 -> {
              tx = rightGoalX - goalW * 0.55f
              ty = rightGoalY - baseDim * 0.02f
            }
            else -> {
              tx = if (i % 2 == 0) width * 0.06f else width * 0.94f
              ty = goalTargetY + (if (i < 4) -1f else 1f) * height * 0.12f
            }
          }
          steerActor(a, tx, ty, tx, ty, dt, width, height, 1.18f * speedMul, leaveTrail = true)
        }
      }
    }
  }

  private fun closestSkaterIndex(tx: Float, ty: Float): Int {
    var best = 2.coerceAtMost(actors.lastIndex)
    var bestD = Float.MAX_VALUE
    for (i in 2 until actors.size) {
      val d = hypot(actors[i].x - tx, actors[i].y - ty)
      if (d < bestD) {
        bestD = d
        best = i
      }
    }
    return best
  }

  private fun updateIceDrillFish(dt: Float, width: Float, height: Float, baseDim: Float, speedMul: Float) {
    val t = chapterTime
    val n = actors.size
    fishPhase += dt * 1.6f * speedMul
    if (fishJumpTimer > 0f) fishJumpTimer = (fishJumpTimer - dt).coerceAtLeast(0f)

    when {
      t < 2.2f -> {
        // Carry auger, bucket & fishing rods to drilling spot
        holeOpenProgress = 0f
        showBucket = false
        augerActive = false
        for (i in 0 until n) {
          val a = actors[i]
          a.pose = if (i == 0) ActorPose.HOLD_AUGER else ActorPose.SKATE
          val ang = (i.toFloat() / n) * (2f * PI.toFloat())
          val r = if (i == 0) baseDim * 0.045f else baseDim * 0.16f
          steerActor(a, holeX + cos(ang) * r, holeY + sin(ang) * r * 0.7f, holeX, holeY, dt, width, height, 1.0f * speedMul, leaveTrail = true)
        }
      }
      t < 5.4f -> {
        // Lead character actively cranks spiral ice auger while hole opens smoothly & chips spray!
        val p = ((t - 2.2f) / 3.0f).coerceIn(0f, 1f)
        holeOpenProgress = p
        showBucket = p > 0.65f
        augerActive = true
        augerSpin += dt * 14f * speedMul
        drillChipTimer -= dt
        if (drillChipTimer <= 0f) {
          drillChipTimer = 0.14f
          spawnParticles(holeX, holeY, 4, 72f, kind = 0, color = Color.rgb(232, 248, 255))
        }
        for (i in 0 until n) {
          val a = actors[i]
          if (i == 0) {
            a.pose = ActorPose.HOLD_AUGER
            steerActor(a, holeX + baseDim * 0.03f, holeY - baseDim * 0.04f, holeX, holeY, dt, width, height, 0.8f * speedMul, leaveTrail = false)
          } else {
            a.pose = ActorPose.WARM_HANDS
            val ang = (i.toFloat() / n) * (2f * PI.toFloat())
            val r = baseDim * 0.18f
            steerActor(a, holeX + cos(ang) * r, holeY + sin(ang) * r * 0.72f, holeX, holeY, dt, width, height, 0.6f * speedMul, leaveTrail = false)
          }
        }
      }
      t < 10.8f -> {
        // Real ice fishing with curved rods, sagging line & jumping fish!
        holeOpenProgress = 1f
        showBucket = true
        augerActive = false
        if (fishJumpTimer <= 0f && rng.nextFloat() < dt * 0.42f) {
          fishJumpTimer = 1.0f
          spawnParticles(holeX, holeY, 8, 56f, kind = 0, color = Color.rgb(218, 244, 255))
        }
        for (i in 0 until n) {
          val a = actors[i]
          if (i < 3) {
            a.pose = ActorPose.FISH
            val ang = (i - 1) * 1.15f - 0.15f
            val r = baseDim * 0.135f
            steerActor(a, holeX + cos(ang) * r, holeY + sin(ang) * r * 0.72f, holeX, holeY, dt, width, height, 0.7f * speedMul, leaveTrail = false)
          } else {
            a.pose = ActorPose.SKATE
            val orbit = t * 0.9f + i * 2.1f
            val tx = width * (0.5f + cos(orbit) * 0.34f)
            val ty = height * (0.5f + sin(orbit * 1.4f) * 0.25f)
            steerActor(a, tx, ty, tx, ty, dt, width, height, 1.05f * speedMul, leaveTrail = true)
          }
        }
      }
      else -> {
        // Cover hole back cleanly & pack gear out
        val p = ((t - 10.8f) / 2.0f).coerceIn(0f, 1f)
        holeOpenProgress = (1f - p * 1.25f).coerceIn(0f, 1f)
        showBucket = p < 0.35f
        augerActive = false
        for (i in 0 until n) {
          val a = actors[i]
          a.pose = if (i == 0) ActorPose.HOLD_AUGER else ActorPose.SKATE
          val edgeX = if (i % 2 == 0) width * 0.08f else width * 0.92f
          val edgeY = height * (0.34f + (i / 2) * 0.16f)
          steerActor(a, edgeX, edgeY, edgeX, edgeY, dt, width, height, 1.15f * speedMul, leaveTrail = true)
        }
      }
    }
  }

  private fun updateKiteFlying(dt: Float, width: Float, height: Float, baseDim: Float, speedMul: Float) {
    val t = chapterTime
    val n = actors.size
    val flyers = minOf(4, n)

    when {
      t < 2.0f -> {
        kiteAltitude = 0.08f
        for (i in 0 until n) {
          val a = actors[i]
          a.pose = if (i < flyers) ActorPose.HOLD_KITE_SPOOL else ActorPose.SKATE
          val tx = width * (0.18f + (i % 3) * 0.14f)
          val ty = height * (0.64f + (i % 2) * 0.10f)
          steerActor(a, tx, ty, width * 0.8f, height * 0.5f, dt, width, height, 1.0f * speedMul, leaveTrail = true)
        }
      }
      t < 4.6f -> {
        // Sprint diagonally across the ice to catch wind & launch kites skyward!
        val p = ((t - 2.0f) / 2.4f).coerceIn(0f, 1f)
        kiteAltitude = (0.08f + p * 0.92f).coerceIn(0f, 1f)
        for (i in 0 until n) {
          val a = actors[i]
          a.pose = if (i < flyers) ActorPose.HOLD_KITE_SPOOL else ActorPose.SKATE
          val tx = width * (0.24f + p * 0.56f) - (i % 2) * baseDim * 0.11f
          val ty = height * (0.66f - (i % 3) * 0.09f)
          steerActor(a, tx, ty, tx + 60f, ty - 20f, dt, width, height, 1.38f * speedMul, leaveTrail = true)
        }
      }
      t < 10.8f -> {
        // Soaring high with figure-8 arcs, gentle running tugs beneath!
        kiteAltitude = (1f + windGustBoost * 0.25f).coerceIn(0f, 1.25f)
        for (i in 0 until n) {
          val a = actors[i]
          a.pose = if (i < flyers) ActorPose.HOLD_KITE_SPOOL else ActorPose.SKATE
          val phase = t * 1.15f + i * 1.6f
          val tx = width * (0.50f + cos(phase) * 0.30f)
          val ty = height * (0.62f + sin(phase * 1.6f) * 0.14f)
          steerActor(a, tx, ty, tx + cos(phase) * 40f, ty - 80f, dt, width, height, 1.18f * speedMul, leaveTrail = true)
        }
      }
      else -> {
        // Reel kites smoothly down & skate back out
        val p = ((t - 10.8f) / 2.2f).coerceIn(0f, 1f)
        kiteAltitude = (1f - p * 1.05f).coerceIn(0f, 1f)
        for (i in 0 until n) {
          val a = actors[i]
          a.pose = if (i < flyers) ActorPose.HOLD_KITE_SPOOL else ActorPose.SKATE
          val edgeX = if (i % 2 == 0) width * 0.08f else width * 0.92f
          val edgeY = height * (0.36f + (i / 2) * 0.14f)
          steerActor(a, edgeX, edgeY, edgeX, edgeY, dt, width, height, 1.18f * speedMul, leaveTrail = true)
        }
      }
    }

    // Update soaring kite coordinates tethered smoothly above each flyer
    for (i in 0 until flyers) {
      val a = actors[i]
      val lift = baseDim * (0.04f + kiteAltitude * 0.42f)
      val swayX = sin(t * 2.3f + i * 1.7f) * baseDim * 0.11f * kiteAltitude
      val swayY = cos(t * 3.1f + i * 1.3f) * baseDim * 0.04f * kiteAltitude
      val targetKX = (a.x + swayX + (windGustBoost * 38f) - baseDim * 0.08f * kiteAltitude).coerceIn(32f, width - 32f)
      val targetKY = (a.y - lift + swayY).coerceIn(38f, height - 48f)
      a.kiteX += (targetKX - a.kiteX) * (dt * 4.5f).coerceAtMost(1f)
      a.kiteY += (targetKY - a.kiteY) * (dt * 4.5f).coerceAtMost(1f)
    }
  }

  private fun updateSnowmanBuild(dt: Float, width: Float, height: Float, baseDim: Float, speedMul: Float) {
    val t = chapterTime
    val n = actors.size
    when {
      t < 3.0f -> {
        val p = (t / 2.8f).coerceIn(0f, 1f)
        snowmanProgress = (p * 0.25f).coerceIn(0f, 0.25f)
        for (i in 0 until n) {
          val a = actors[i]
          if (i < 2) {
            a.pose = ActorPose.ROLL_SNOWBALL
            val side = if (i == 0) -1f else 1f
            val tx = snowmanX + side * baseDim * (0.34f - p * 0.24f)
            val ty = snowmanY + baseDim * 0.02f
            steerActor(a, tx, ty, snowmanX, snowmanY, dt, width, height, 0.96f * speedMul, leaveTrail = true)
          } else {
            a.pose = ActorPose.SKATE
            val ang = t * 1.1f + i * 1.9f
            steerActor(a, snowmanX + cos(ang) * baseDim * 0.28f, snowmanY + sin(ang) * baseDim * 0.19f, snowmanX, snowmanY, dt, width, height, 0.9f * speedMul, leaveTrail = true)
          }
        }
      }
      t < 6.4f -> {
        val p = ((t - 3.0f) / 3.2f).coerceIn(0f, 1f)
        snowmanProgress = (0.25f + p * 0.75f).coerceIn(0f, 1f)
        buildDustTimer -= dt
        if (buildDustTimer <= 0f) {
          buildDustTimer = 0.26f
          spawnParticles(snowmanX, snowmanY - baseDim * 0.04f, 3, 45f, kind = 0, color = Color.WHITE)
        }
        for (i in 0 until n) {
          val a = actors[i]
          val ang = (i.toFloat() / n) * (2f * PI.toFloat())
          val r = baseDim * 0.15f
          a.pose = if (i < 3) ActorPose.PAT_BUILD else ActorPose.WARM_HANDS
          steerActor(a, snowmanX + cos(ang) * r, snowmanY + sin(ang) * r * 0.7f, snowmanX, snowmanY, dt, width, height, 0.72f * speedMul, leaveTrail = false)
        }
      }
      t < 10.0f -> {
        snowmanProgress = 1f
        for (i in 0 until n) {
          val a = actors[i]
          val ang = (i.toFloat() / n) * (2f * PI.toFloat()) + sin(t * 1.5f) * 0.12f
          val r = baseDim * 0.165f
          a.pose = ActorPose.CHEER
          steerActor(a, snowmanX + cos(ang) * r, snowmanY + sin(ang) * r * 0.7f, snowmanX, snowmanY, dt, width, height, 0.7f * speedMul, leaveTrail = false)
        }
      }
      else -> {
        val p = ((t - 10.0f) / 2.0f).coerceIn(0f, 1f)
        if (snowmanProgress > 0.5f && p > 0.08f) {
          spawnParticles(snowmanX, snowmanY - baseDim * 0.02f, 10, 68f, kind = 0, color = Color.WHITE)
        }
        snowmanProgress = (1f - p * 1.35f).coerceIn(0f, 1f)
        for (i in 0 until n) {
          val a = actors[i]
          a.pose = ActorPose.SKATE
          val edgeX = if (i % 2 == 0) width * 0.07f else width * 0.93f
          val edgeY = height * (0.36f + (i / 2) * 0.16f)
          steerActor(a, edgeX, edgeY, edgeX, edgeY, dt, width, height, 1.15f * speedMul, leaveTrail = true)
        }
      }
    }
  }

  private fun steerActor(
    a: Actor,
    targetX: Float,
    targetY: Float,
    faceX: Float,
    faceY: Float,
    dt: Float,
    width: Float,
    height: Float,
    speedFactor: Float,
    leaveTrail: Boolean,
  ) {
    val dx = targetX - a.x
    val dy = targetY - a.y
    val dist = hypot(dx, dy)
    val maxSpd = a.targetSpeed * speedFactor

    if (dist > 6f) {
      val desiredVx = (dx / dist) * minOf(maxSpd, dist * 3.8f)
      val desiredVy = (dy / dist) * minOf(maxSpd, dist * 3.8f)
      val blend = (dt * 4.2f).coerceAtMost(1f)
      a.vx += (desiredVx - a.vx) * blend
      a.vy += (desiredVy - a.vy) * blend
    } else {
      a.vx *= 0.80f
      a.vy *= 0.80f
    }

    a.x = (a.x + a.vx * dt).coerceIn(a.scale * 0.6f, width - a.scale * 0.6f)
    a.y = (a.y + a.vy * dt).coerceIn(a.scale * 0.9f, height - a.scale * 0.8f)

    val spd = hypot(a.vx, a.vy)
    val desiredAngle =
      if (spd > 20f) atan2(a.vy, a.vx) else atan2(faceY - a.y, faceX - a.x)
    var diff = (desiredAngle - a.angle) % (2f * PI.toFloat())
    if (diff > PI.toFloat()) diff -= 2f * PI.toFloat()
    if (diff < -PI.toFloat()) diff += 2f * PI.toFloat()
    a.angle += diff * (dt * 7.2f).coerceAtMost(1f)
    a.stridePhase += dt * (if (spd > 14f) 4.6f + (spd / a.targetSpeed) * 2.4f else 2.2f)

    for (t in 0 until a.trailCount) {
      val idx = (a.trailHead - 1 - t + a.maxTrail) % a.maxTrail
      a.trailAge[idx] += dt
    }
    if (leaveTrail && spd > 22f) {
      a.trailTimer -= dt
      if (a.trailTimer <= 0f) {
        a.trailTimer = 0.052f
        val footX = a.x - cos(a.angle) * a.scale * 0.08f
        val footY = a.y + a.scale * 0.33f
        val h = a.trailHead
        a.trailX[h] = footX
        a.trailY[h] = footY
        a.trailNx[h] = -sin(a.angle)
        a.trailNy[h] = cos(a.angle)
        a.trailAge[h] = 0f
        a.trailHead = (h + 1) % a.maxTrail
        if (a.trailCount < a.maxTrail) a.trailCount++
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
    val baseDim = minOf(width, height)

    // 1. Bright frosted glacial ice background (cached!)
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

    // 2. Soft glossy sunlight sheen bands
    fillPaint.color = Color.argb(42, 255, 255, 255)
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

    // 3. Subtle ice crack hairlines
    for (i in 0 until crackSegCount) {
      val idx = i * 5
      val a = crackSegments[idx + 4]
      strokePaint.color = Color.argb((a * 110).toInt(), 112, 166, 208)
      strokePaint.strokeWidth = 2.0f
      canvas.drawLine(crackSegments[idx], crackSegments[idx + 1] + 1.2f, crackSegments[idx + 2], crackSegments[idx + 3] + 1.2f, strokePaint)
      strokePaint.color = Color.argb((a * 205).toInt(), 255, 255, 255)
      strokePaint.strokeWidth = 1.2f
      canvas.drawLine(crackSegments[idx], crackSegments[idx + 1], crackSegments[idx + 2], crackSegments[idx + 3], strokePaint)
    }

    // Subtle painted hockey rink markings fade in/out cleanly with the HOCKEY_MATCH chapter!
    if (rinkLineAlpha > 0.02f) {
      val a = (rinkLineAlpha * 118).toInt()
      strokePaint.strokeWidth = 2.2f
      strokePaint.color = Color.argb(a, 212, 74, 78)
      canvas.drawLine(width * 0.50f, height * 0.24f, width * 0.50f, height * 0.84f, strokePaint)
      canvas.drawCircle(width * 0.50f, height * 0.54f, baseDim * 0.12f, strokePaint)
      strokePaint.color = Color.argb(a, 66, 134, 198)
      canvas.drawLine(width * 0.34f, height * 0.24f, width * 0.34f, height * 0.84f, strokePaint)
      canvas.drawLine(width * 0.66f, height * 0.24f, width * 0.66f, height * 0.84f, strokePaint)
    }

    // 4. Sweeping carved skate-blade trails (actors + user swipe)
    for (a in actors) {
      drawActorCarveTrail(canvas, a)
    }
    drawUserCarveTrail(canvas)

    // 5. Ground-level active chapter props
    if (chapter == Chapter.ICE_DRILL_FISH && holeOpenProgress > 0.02f) {
      WinterPropsDrawer.drawProgressiveIceHole(
        canvas = canvas,
        cx = holeX,
        cy = holeY,
        baseDim = baseDim,
        openProgress = holeOpenProgress,
        showBucket = showBucket,
        fishPhase = fishPhase,
        fishJumpTimer = fishJumpTimer,
        timeSec = timeSec,
        fillPaint = fillPaint,
        strokePaint = strokePaint,
        rect = tempRect,
      )
    }

    // 6. Tap frost crystal blooms
    for (i in 0 until maxBlooms) {
      val age = bloomAge[i]
      if (age >= 0.72f) continue
      val life = (1f - age / 0.72f).coerceIn(0f, 1f)
      val bx = bloomX[i]
      val by = bloomY[i]
      val br = bloomR[i]
      strokePaint.color = Color.argb((life * 135).toInt(), 102, 168, 218)
      strokePaint.strokeWidth = 2.2f * life + 0.8f
      canvas.drawCircle(bx, by, br, strokePaint)
      strokePaint.color = Color.argb((life * 215).toInt(), 255, 255, 255)
      strokePaint.strokeWidth = 1.4f * life + 0.5f
      canvas.drawCircle(bx, by, br * 0.82f, strokePaint)
      for (r in 0..5) {
        val a = r * (PI.toFloat() / 3f) + age * 0.4f
        canvas.drawLine(bx + cos(a) * br * 0.35f, by + sin(a) * br * 0.35f, bx + cos(a) * br * 0.92f, by + sin(a) * br * 0.92f, strokePaint)
      }
    }

    // 7. Standing props (only when physically present in the active chapter!)
    if (chapter == Chapter.BUILD_STOVE && stoveBuildProgress > 0.02f) {
      WinterPropsDrawer.drawWinterStove(
        canvas = canvas,
        cx = stoveX,
        cy = stoveY,
        size = baseDim * 0.115f,
        buildProgress = stoveBuildProgress,
        fireIntensity = stoveFireIntensity,
        timeSec = timeSec,
        fillPaint = fillPaint,
        strokePaint = strokePaint,
        path = path,
        rect = tempRect,
      )
    }

    if (chapter == Chapter.HOCKEY_MATCH && goalsVisible) {
      val goalW = baseDim * 0.095f
      val goalH = baseDim * 0.135f
      WinterPropsDrawer.drawHockeyGoal(canvas, leftGoalX, leftGoalY, goalW, goalH, true, goalFlashLeft, fillPaint, strokePaint, path)
      WinterPropsDrawer.drawHockeyGoal(canvas, rightGoalX, rightGoalY, goalW, goalH, false, goalFlashRight, fillPaint, strokePaint, path)
    }

    if (chapter == Chapter.SNOWMAN_BUILD && snowmanProgress > 0.02f) {
      WinterPropsDrawer.drawProgressiveSnowman(
        canvas = canvas,
        x = snowmanX,
        y = snowmanY,
        size = baseDim * 0.068f,
        progress = snowmanProgress,
        fillPaint = fillPaint,
        strokePaint = strokePaint,
        path = path,
        rect = tempRect,
      )
    }

    // 8. Depth-sorted miniature characters (far -> near)
    val n = actors.size
    for (i in 0 until n) drawOrder[i] = i
    for (i in 1 until n) {
      val key = drawOrder[i]
      val keyY = actors[key].y
      var j = i - 1
      while (j >= 0 && actors[drawOrder[j]].y > keyY) {
        drawOrder[j + 1] = drawOrder[j]
        j--
      }
      drawOrder[j + 1] = key
    }
    for (k in 0 until n) {
      val a = actors[drawOrder[k]]
      // Fishing rod line rendered cleanly from angler toward the drilled hole
      if (chapter == Chapter.ICE_DRILL_FISH && a.pose == ActorPose.FISH && holeOpenProgress > 0.8f) {
        val facing = if (cos(a.angle) >= 0f) 1f else -1f
        val rodBaseX = a.x + facing * a.scale * 0.28f
        val rodBaseY = a.y - a.scale * 0.04f
        val bend = if (fishJumpTimer > 0f) -14f else sin(timeSec * 2.5f + a.slotIndex) * 3f
        val rodTipX = holeX + sin(timeSec * 2.2f + a.slotIndex) * 5f
        val rodTipY = holeY - a.scale * 0.65f + bend
        strokePaint.color = Color.rgb(112, 74, 46)
        strokePaint.strokeWidth = 3.0f
        canvas.drawLine(rodBaseX, rodBaseY, rodTipX, rodTipY, strokePaint)
        strokePaint.color = Color.argb(190, 224, 244, 255)
        strokePaint.strokeWidth = 1.2f
        canvas.drawLine(rodTipX, rodTipY, holeX, holeY, strokePaint)
      }

      val teamStripe = if (a.slotIndex % 2 == 0) teamRed else teamTeal
      WinterPropsDrawer.drawWinterActor(
        canvas = canvas,
        x = a.x,
        y = a.y,
        vx = a.vx,
        vy = a.vy,
        angle = a.angle,
        stridePhase = a.stridePhase,
        size = a.scale,
        coatColor = a.coatColor,
        trimColor = a.trimColor,
        hatColor = a.hatColor,
        scarfColorA = a.scarfColorA,
        scarfColorB = a.scarfColorB,
        hairColor = a.hairColor,
        slotIndex = a.slotIndex,
        orbitPhase = a.orbitPhase,
        pose = a.pose,
        timeSec = timeSec,
        teamStripeColor = teamStripe,
        fillPaint = fillPaint,
        strokePaint = strokePaint,
        rect = tempRect,
      )

      // Actively spinning steel T-handle ice auger right in the driller's hands!
      if (chapter == Chapter.ICE_DRILL_FISH && augerActive && a.slotIndex == 0) {
        WinterPropsDrawer.drawIceAuger(canvas, holeX, holeY, a.scale * 1.15f, augerSpin, fillPaint, strokePaint)
      }
    }

    // 9. Hockey puck drawn crisp & unmistakable on the ice
    if (chapter == Chapter.HOCKEY_MATCH && goalsVisible && goalPauseTimer <= 0f) {
      fillPaint.color = Color.argb(90, 48, 86, 124)
      tempRect.set(puckX - 7.5f, puckY - 2f, puckX + 8.5f, puckY + 6.5f)
      canvas.drawOval(tempRect, fillPaint)
      fillPaint.color = Color.rgb(28, 34, 42)
      tempRect.set(puckX - 7f, puckY - 4f, puckX + 7f, puckY + 3.5f)
      canvas.drawOval(tempRect, fillPaint)
      strokePaint.color = Color.argb(145, 190, 214, 232)
      strokePaint.strokeWidth = 1.0f
      canvas.drawOval(tempRect, strokePaint)
    }

    // 10. Soaring kites & strings above actors during KITE_FLYING!
    if (chapter == Chapter.KITE_FLYING && kiteAltitude > 0.02f) {
      val flyers = minOf(4, actors.size)
      for (i in 0 until flyers) {
        val a = actors[i]
        val facing = if (cos(a.angle) >= 0f) 1f else -1f
        WinterPropsDrawer.drawKiteAndString(
          canvas = canvas,
          handX = a.x + facing * a.scale * 0.34f,
          handY = a.y - a.scale * 0.24f,
          kiteX = a.kiteX,
          kiteY = a.kiteY,
          kiteSize = baseDim * 0.044f,
          colorA = a.kiteColorA,
          colorB = a.kiteColorB,
          timeSec = timeSec,
          phase = i * 1.4f,
          fillPaint = fillPaint,
          strokePaint = strokePaint,
          path = path,
        )
      }
    }

    // 11. Particles (snow puffs, embers, chimney smoke, confetti, clay dust)
    for (i in 0 until maxParticles) {
      val age = pAge[i]
      val maxA = pMaxAge[i]
      if (age >= maxA) continue
      val life = (1f - age / maxA).coerceIn(0f, 1f)
      val c = pColor[i]
      val alpha =
        when (pKind[i]) {
          2 -> (life * 92).toInt()
          1 -> (life * 225).toInt()
          4 -> (life * 145).toInt()
          else -> (life * 235).toInt()
        }
      fillPaint.color = Color.argb(alpha, Color.red(c), Color.green(c), Color.blue(c))
      val rad = if (pKind[i] == 2) pR[i] * (0.7f + (1f - life) * 1.15f) else pR[i] * (0.5f + life * 0.65f)
      canvas.drawCircle(pX[i], pY[i], rad, fillPaint)
    }

    // 12. Corner frost-fern crystals framing the frosted screen
    for (i in 0 until frostSegCount) {
      val idx = i * 6
      val a = frostSegments[idx + 5]
      val w = frostSegments[idx + 4]
      strokePaint.color = Color.argb((a * 160).toInt(), 92, 152, 204)
      strokePaint.strokeWidth = w + 0.9f
      canvas.drawLine(frostSegments[idx], frostSegments[idx + 1] + 0.9f, frostSegments[idx + 2], frostSegments[idx + 3] + 0.9f, strokePaint)
      strokePaint.color = Color.argb((a * 235).toInt(), 250, 254, 255)
      strokePaint.strokeWidth = w * 0.72f
      canvas.drawLine(frostSegments[idx], frostSegments[idx + 1], frostSegments[idx + 2], frostSegments[idx + 3], strokePaint)
    }

    // 13. Floating snowflakes & icy sparkles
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

  private fun drawActorCarveTrail(canvas: Canvas, a: Actor) {
    if (a.trailCount < 2) return
    val maxLife = 3.0f
    val bladeSep = a.scale * 0.14f
    for (t in 0 until a.trailCount - 1) {
      val i0 = (a.trailHead - 1 - t + a.maxTrail) % a.maxTrail
      val i1 = (a.trailHead - 2 - t + a.maxTrail) % a.maxTrail
      val age = a.trailAge[i0]
      if (age >= maxLife) break
      val life = (1f - age / maxLife).coerceIn(0f, 1f)
      val x0 = a.trailX[i0]
      val y0 = a.trailY[i0]
      val x1 = a.trailX[i1]
      val y1 = a.trailY[i1]
      if ((x1 - x0) * (x1 - x0) + (y1 - y0) * (y1 - y0) > 120f * 120f) continue
      val ox0 = a.trailNx[i0] * bladeSep
      val oy0 = a.trailNy[i0] * bladeSep
      val ox1 = a.trailNx[i1] * bladeSep
      val oy1 = a.trailNy[i1] * bladeSep
      strokePaint.strokeWidth = 2.0f * (0.4f + life * 0.6f)
      strokePaint.color = Color.argb((life * 92).toInt(), 108, 162, 206)
      canvas.drawLine(x0 + ox0, y0 + oy0 + 1f, x1 + ox1, y1 + oy1 + 1f, strokePaint)
      canvas.drawLine(x0 - ox0, y0 - oy0 + 1f, x1 - ox1, y1 - oy1 + 1f, strokePaint)
      strokePaint.strokeWidth = 1.4f * (0.4f + life * 0.6f)
      strokePaint.color = Color.argb((life * 222).toInt(), 255, 255, 255)
      canvas.drawLine(x0 + ox0, y0 + oy0, x1 + ox1, y1 + oy1, strokePaint)
      canvas.drawLine(x0 - ox0, y0 - oy0, x1 - ox1, y1 - oy1, strokePaint)
    }
  }

  private fun drawUserCarveTrail(canvas: Canvas) {
    if (uTrailCount < 2) return
    val maxLife = 3.8f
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
}
