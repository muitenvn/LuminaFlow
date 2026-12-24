package com.example.engine

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import com.example.engine.BlockCharacterDrawer.Footwear
import com.example.engine.BlockCharacterDrawer.Headwear
import com.example.engine.BlockCharacterDrawer.Pose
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
 * Story-driven winter lake diorama featuring:
 * - Relaxed 27-34s pacing per chapter so every build, play, and cleanup step feels unhurried.
 * - True off-screen entry & exit (actors skate completely in from past the edges and leave out).
 * - Separation steering & capped kite flyers (2-3 max) so characters and kites never collide/tangle.
 * - Deep glacial-blue recessed skate grooves flanked by crisp white frost ridges lasting 11-13s.
 * - High-detail 3D blocky characters via BlockCharacterDrawer.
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

  private var frostSegments = FloatArray(0)
  private var frostSegCount = 0
  private var crackSegments = FloatArray(0)
  private var crackSegCount = 0

  private enum class Chapter(val duration: Float) {
    BUILD_STOVE(30.0f),
    HOCKEY_MATCH(34.0f),
    ICE_DRILL_FISH(30.0f),
    KITE_FLYING(28.0f),
    SNOWMAN_BUILD(27.0f),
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

  // Kite state (2-3 flyers max, well-separated lanes)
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
    var pantsColor: Int,
    var hatColor: Int,
    var scarfColorA: Int,
    var scarfColorB: Int,
    var hairColor: Int,
    var slotIndex: Int,
    var orbitPhase: Float,
    var pose: Pose = Pose.SKATE,
    var trailTimer: Float = 0f,
    var trailHead: Int = 0,
    var trailCount: Int = 0,
    var kiteColorA: Int = Color.rgb(232, 82, 82),
    var kiteColorB: Int = Color.rgb(252, 214, 92),
    var kiteX: Float = 0f,
    var kiteY: Float = 0f,
  ) {
    val maxTrail = 110
    val trailX = FloatArray(maxTrail)
    val trailY = FloatArray(maxTrail)
    val trailNx = FloatArray(maxTrail)
    val trailNy = FloatArray(maxTrail)
    val trailAge = FloatArray(maxTrail)
    val trailBreak = BooleanArray(maxTrail)
  }

  private val actors = mutableListOf<Actor>()
  private var drawOrder = IntArray(0)

  // Long-lasting user swipe deep-blue ice carve grooves
  private val maxUserTrail = 140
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

  private var snowCount = 0
  private var snowX = FloatArray(0)
  private var snowY = FloatArray(0)
  private var snowVx = FloatArray(0)
  private var snowVy = FloatArray(0)
  private var snowR = FloatArray(0)
  private var snowAlpha = FloatArray(0)
  private var snowPhase = FloatArray(0)
  private var snowIsRing = BooleanArray(0)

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
    val offMargin = baseDim * 0.11f

    stoveX = width * 0.50f
    stoveY = height * 0.54f
    holeX = width * 0.50f
    holeY = height * 0.56f
    snowmanX = width * 0.50f
    snowmanY = height * 0.55f
    leftGoalX = -offMargin
    leftGoalY = height * 0.54f
    rightGoalX = width + offMargin
    rightGoalY = height * 0.54f
    puckX = width * 0.50f
    puckY = height * 0.54f

    buildFrostFerns(width, height)
    buildIceCracks(width, height)

    actors.clear()
    val count = 6
    val coatPalettes =
      intArrayOf(
        Color.rgb(220, 228, 236),
        Color.rgb(112, 154, 198),
        Color.rgb(196, 86, 88),
        Color.rgb(92, 146, 128),
        Color.rgb(104, 118, 132),
        Color.rgb(198, 144, 102),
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
    val pantsPalettes =
      intArrayOf(
        Color.rgb(62, 74, 92),
        Color.rgb(52, 68, 88),
        Color.rgb(72, 64, 78),
        Color.rgb(56, 78, 72),
        Color.rgb(58, 66, 76),
        Color.rgb(78, 62, 54),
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
        Color.rgb(56, 168, 212),
        Color.rgb(246, 182, 62),
      )
    val kiteColorsB =
      intArrayOf(
        Color.rgb(255, 232, 132),
        Color.rgb(250, 252, 255),
        Color.rgb(224, 88, 108),
      )

    for (i in 0 until count) {
      val startX = if (i % 2 == 0) -offMargin else width + offMargin
      val startY = height * (0.28f + (i / 2) * 0.22f + (if (i % 2 == 0) 0.04f else -0.04f))
      val speed = baseDim * (0.165f + (i % 3) * 0.015f)
      actors.add(
        Actor(
          x = startX,
          y = startY,
          vx = 0f,
          vy = 0f,
          angle = if (i % 2 == 0) 0f else PI.toFloat(),
          targetSpeed = speed,
          stridePhase = rng.nextFloat() * 6.28f,
          scale = baseDim * (0.062f + (i % 2) * 0.005f),
          coatColor = coatPalettes[i % coatPalettes.size],
          trimColor = trimPalettes[i % trimPalettes.size],
          pantsColor = pantsPalettes[i % pantsPalettes.size],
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
    puckActionCooldown = 0.8f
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

    val baseDim = minOf(initializedW, initializedH)
    val offMargin = baseDim * 0.28f
    // Place actors cleanly outside the frame so each chapter truly enters from off-screen
    for (i in actors.indices) {
      val a = actors[i]
      val leftSide = i % 2 == 0
      a.x = if (leftSide) -offMargin - (i * 10f) else initializedW + offMargin + (i * 10f)
      a.y = initializedH * (0.30f + (i / 2) * 0.21f)
      a.vx = 0f
      a.vy = 0f
      a.kiteX = a.x
      a.kiteY = a.y - baseDim * 0.06f
      // Clear stale trails so no ghost groove streaks across the fresh chapter
      a.trailHead = 0
      a.trailCount = 0
    }

    if (chapter == Chapter.HOCKEY_MATCH) {
      puckX = initializedW * 0.50f
      puckY = initializedH * 0.54f
      puckVx = 0f
      puckVy = 0f
      puckOwnerIndex = 2.coerceAtMost(actors.lastIndex)
    }
  }

  private fun nearestExitX(x: Float, width: Float, offMargin: Float): Float =
    if (x < width * 0.5f) -offMargin else width + offMargin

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

    fun growBranch(x: Float, y: Float, angle: Float, len: Float, widthPx: Float, depth: Int, alpha: Float) {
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

    bloomX[bloomHead] = x
    bloomY[bloomHead] = y
    bloomR[bloomHead] = 6f
    bloomMaxR[bloomHead] = 62f + rng.nextFloat() * 24f
    bloomAge[bloomHead] = 0f
    bloomHead = (bloomHead + 1) % maxBlooms

    spawnParticles(x, y, 8, 82f, kind = 0, color = Color.WHITE)

    when (chapter) {
      Chapter.BUILD_STOVE -> {
        if (stoveFireIntensity > 0.2f) {
          spawnParticles(stoveX, stoveY - minOf(initializedW, initializedH) * 0.04f, 6, 60f, kind = 1, color = Color.rgb(255, 198, 86))
        } else {
          spawnParticles(stoveX, stoveY, 6, 54f, kind = 4, color = Color.rgb(214, 158, 126))
        }
      }
      Chapter.HOCKEY_MATCH -> {
        if (goalsVisible && goalPauseTimer <= 0f) {
          val dx = x - puckX
          val dy = y - puckY
          val d = hypot(dx, dy).coerceAtLeast(1f)
          val spd = minOf(initializedW, initializedH) * 0.78f
          puckOwnerIndex = -1
          puckVx = (dx / d) * spd
          puckVy = (dy / d) * spd
          puckActionCooldown = 0.6f
          spawnParticles(puckX, puckY, 6, 62f, kind = 0, color = Color.WHITE)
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
        windGustBoost = (windGustBoost + 0.14f).coerceAtMost(1.0f)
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

  private fun spawnParticles(x: Float, y: Float, count: Int, speed: Float, kind: Int, color: Int) {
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
          2 -> 5.8f + rng.nextFloat() * 5.8f
          1 -> 1.8f + rng.nextFloat() * 2.2f
          3 -> 2.4f + rng.nextFloat() * 2.2f
          4 -> 2.8f + rng.nextFloat() * 2.8f
          else -> 1.8f + rng.nextFloat() * 2.6f
        }
      pAge[pHead] = 0f
      pMaxAge[pHead] =
        when (kind) {
          2 -> 1.65f + rng.nextFloat() * 0.7f
          1 -> 0.82f + rng.nextFloat() * 0.6f
          3 -> 1.2f + rng.nextFloat() * 0.5f
          4 -> 0.7f + rng.nextFloat() * 0.35f
          else -> 0.52f + rng.nextFloat() * 0.42f
        }
      pColor[pHead] = color
      pKind[pHead] = kind
      pHead = (pHead + 1) % maxParticles
    }
  }

  private fun activeFlyerCount(width: Float): Int = if (width >= 600f) 3 else 2

  fun update(dt: Float, width: Float, height: Float, config: WallpaperConfig) {
    val speedMul = config.speed
    val baseDim = minOf(width, height)

    chapterTime += dt * speedMul
    if (chapterTime >= chapter.duration) {
      advanceChapter()
    }

    if (windGustBoost > 0f) windGustBoost = (windGustBoost - dt * 0.65f).coerceAtLeast(0f)
    if (goalFlashLeft > 0f) goalFlashLeft = (goalFlashLeft - dt * 1.2f).coerceAtLeast(0f)
    if (goalFlashRight > 0f) goalFlashRight = (goalFlashRight - dt * 1.2f).coerceAtLeast(0f)

    when (chapter) {
      Chapter.BUILD_STOVE -> updateBuildStove(dt, width, height, baseDim, speedMul)
      Chapter.HOCKEY_MATCH -> updateHockeyMatch(dt, width, height, baseDim, speedMul)
      Chapter.ICE_DRILL_FISH -> updateIceDrillFish(dt, width, height, baseDim, speedMul)
      Chapter.KITE_FLYING -> updateKiteFlying(dt, width, height, baseDim, speedMul)
      Chapter.SNOWMAN_BUILD -> updateSnowmanBuild(dt, width, height, baseDim, speedMul)
    }

    // Hard positional pass guarantees actors never clip through each other or active center props
    resolveCollisionsAndProps(width, height, baseDim)

    // Age user swipe grooves
    for (t in 0 until uTrailCount) {
      val idx = (uTrailHead - 1 - t + maxUserTrail) % maxUserTrail
      uTrailAge[idx] += dt
    }

    // Gentle snow fall
    for (i in 0 until snowCount) {
      snowPhase[i] += dt * 1.5f
      val gustX = windGustBoost * 58f
      snowX[i] += (snowVx[i] + gustX + sin(snowPhase[i]) * 10f) * dt * speedMul
      snowY[i] += snowVy[i] * dt * speedMul
      if (snowY[i] > height + 12f) {
        snowY[i] = -10f
        snowX[i] = rng.nextFloat() * width
      }
      if (snowX[i] > width + 12f) snowX[i] = -10f
    }

    for (i in 0 until maxParticles) {
      if (pAge[i] < pMaxAge[i]) {
        pAge[i] += dt
        val k = pKind[i]
        if (k == 3) {
          pVy[i] += 105f * dt
          pVx[i] *= 0.96f
        } else if (k == 0 || k == 4) {
          pVx[i] *= 0.93f
          pVy[i] *= 0.93f
        } else {
          pVx[i] += sin(pAge[i] * 5.2f + i) * 16f * dt
        }
        pX[i] += pVx[i] * dt
        pY[i] += pVy[i] * dt
      }
    }

    for (i in 0 until maxBlooms) {
      if (bloomAge[i] < 0.78f) {
        bloomAge[i] += dt
        val p = (bloomAge[i] / 0.78f).coerceIn(0f, 1f)
        bloomR[i] = 6f + bloomMaxR[i] * (1f - (1f - p) * (1f - p))
      }
    }
  }

  private fun updateBuildStove(dt: Float, width: Float, height: Float, baseDim: Float, speedMul: Float) {
    val t = chapterTime
    val offMargin = baseDim * 0.34f
    val ringR = baseDim * 0.195f
    val n = actors.size
    when {
      t < 4.4f -> {
        // Stones only begin appearing once skaters arrive near the center
        stoveBuildProgress = ((t - 3.0f) / 1.4f).coerceIn(0f, 0.22f)
        stoveFireIntensity = 0f
        for (i in 0 until n) {
          val a = actors[i]
          val seatAng = seatAngleForSide(i, n)
          a.pose = Pose.CARRY_BRICK
          steerActor(a, stoveX + cos(seatAng) * ringR, stoveY + sin(seatAng) * ringR * 0.72f, stoveX, stoveY, dt, baseDim, 1.12f * speedMul, leaveTrail = true)
        }
      }
      t < 9.6f -> {
        stoveBuildProgress = 0.22f + ((t - 4.4f) / 5.0f).coerceIn(0f, 0.78f)
        stoveFireIntensity = 0f
        buildDustTimer -= dt
        if (buildDustTimer <= 0f) {
          buildDustTimer = 0.34f
          spawnParticles(stoveX, stoveY - baseDim * 0.02f, 2, 34f, kind = 4, color = Color.rgb(222, 182, 154))
        }
        for (i in 0 until n) {
          val a = actors[i]
          val seatAng = seatAngleForSide(i, n)
          val bob = sin(t * 3.8f + i) * 3.0f
          a.pose = Pose.PAT_BUILD
          steerActor(a, stoveX + cos(seatAng) * ringR, stoveY + sin(seatAng) * ringR * 0.72f + bob, stoveX, stoveY, dt, baseDim, 0.68f * speedMul, leaveTrail = false)
        }
      }
      t < 21.8f -> {
        stoveBuildProgress = 1f
        stoveFireIntensity = ((t - 9.6f) / 1.4f).coerceIn(0f, 1f)
        smokeSpawnTimer -= dt
        if (smokeSpawnTimer <= 0f) {
          smokeSpawnTimer = 0.32f
          spawnParticles(stoveX + baseDim * 0.016f, stoveY - baseDim * 0.13f, 1, 22f, kind = 2, color = Color.rgb(244, 248, 255))
          if (rng.nextFloat() < 0.35f) {
            spawnParticles(stoveX, stoveY - baseDim * 0.015f, 1, 24f, kind = 1, color = Color.rgb(255, 202, 94))
          }
        }
        for (i in 0 until n) {
          val a = actors[i]
          val seatAng = seatAngleForSide(i, n) + sin(t * 0.45f + i) * 0.06f
          a.pose = Pose.WARM_HANDS
          steerActor(a, stoveX + cos(seatAng) * (ringR * 1.12f), stoveY + sin(seatAng) * (ringR * 0.78f), stoveX, stoveY, dt, baseDim, 0.62f * speedMul, leaveTrail = false)
        }
      }
      t < 25.6f -> {
        // Stay beside the stove to douse fire with steam & dismantle bricks BEFORE leaving!
        val p = ((t - 21.8f) / 3.8f).coerceIn(0f, 1f)
        if (stoveFireIntensity > 0.08f) {
          spawnParticles(stoveX, stoveY - baseDim * 0.02f, 2, 34f, kind = 2, color = Color.WHITE)
        }
        stoveFireIntensity = (1f - p * 3.2f).coerceIn(0f, 1f)
        stoveBuildProgress = (1f - ((p - 0.18f) / 0.82f).coerceIn(0f, 1f)).coerceIn(0f, 1f)
        for (i in 0 until n) {
          val a = actors[i]
          val seatAng = seatAngleForSide(i, n)
          a.pose = if (p < 0.55f) Pose.PAT_BUILD else Pose.CARRY_BRICK
          steerActor(a, stoveX + cos(seatAng) * ringR, stoveY + sin(seatAng) * ringR * 0.72f, stoveX, stoveY, dt, baseDim, 0.68f * speedMul, leaveTrail = false)
        }
      }
      else -> {
        stoveFireIntensity = 0f
        stoveBuildProgress = 0f
        for (i in 0 until n) {
          val a = actors[i]
          val exitX = nearestExitX(a.x, width, offMargin)
          val exitY = height * (0.28f + (i / 2) * 0.22f)
          a.pose = Pose.CARRY_BRICK
          steerActor(a, exitX, exitY, exitX, exitY, dt, baseDim, 1.12f * speedMul, leaveTrail = true)
        }
      }
    }
  }

  /** Keep even-indexed actors on the left semicircle and odd-indexed on the right so paths never cross the prop. */
  private fun seatAngleForSide(i: Int, n: Int): Float {
    val half = (n / 2).coerceAtLeast(1)
    val slotInSide = i / 2
    val frac = (slotInSide + 0.5f) / half
    return if (i % 2 == 0) {
      // Left semicircle: ~115deg..245deg
      Math.toRadians((120.0 + frac * 120.0)).toFloat()
    } else {
      // Right semicircle: ~-60deg..60deg
      Math.toRadians((-60.0 + frac * 120.0)).toFloat()
    }
  }

  private fun updateHockeyMatch(dt: Float, width: Float, height: Float, baseDim: Float, speedMul: Float) {
    val t = chapterTime
    val offMargin = baseDim * 0.34f
    val goalTargetLeftX = width * 0.17f
    val goalTargetRightX = width * 0.83f
    val goalTargetY = height * 0.54f
    val goalW = baseDim * 0.095f
    val n = actors.size
    goalsVisible = true

    when {
      t < 6.0f -> {
        val p = (t / 5.4f).coerceIn(0f, 1f)
        val ease = 1f - (1f - p) * (1f - p)
        leftGoalX = -offMargin + (goalTargetLeftX + offMargin) * ease
        leftGoalY = goalTargetY
        rightGoalX = (width + offMargin) - (width + offMargin - goalTargetRightX) * ease
        rightGoalY = goalTargetY
        rinkLineAlpha = ease
        puckX = width * 0.50f
        puckY = goalTargetY
        puckVx = 0f
        puckVy = 0f

        for (i in 0 until n) {
          val a = actors[i]
          a.pose = Pose.HOCKEY_CARRY
          val tx: Float
          val ty: Float
          when (i) {
            0 -> {
              tx = leftGoalX + goalW * 0.56f
              ty = leftGoalY - baseDim * 0.02f
            }
            1 -> {
              tx = rightGoalX - goalW * 0.56f
              ty = rightGoalY - baseDim * 0.02f
            }
            else -> {
              val teamLeft = i % 2 == 0
              tx = width * (if (teamLeft) 0.36f else 0.64f)
              ty = goalTargetY + (if (i < 4) -1f else 1f) * height * 0.11f
            }
          }
          steerActor(a, tx, ty, width * 0.5f, goalTargetY, dt, baseDim, 0.96f * speedMul, leaveTrail = true)
        }
      }
      t < 28.0f -> {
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
            a.pose = if ((i % 2 == 0) == scoringTeamEven) Pose.CHEER else Pose.HOCKEY_PLAY
            steerActor(a, a.x, a.y, width * 0.5f, goalTargetY, dt, baseDim, 0.25f, leaveTrail = false)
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
        puckDekePhase += dt * 7.5f * speedMul

        if (puckOwnerIndex !in 0 until n) {
          puckX += puckVx * dt
          puckY += puckVy * dt
          puckVx *= 0.986f
          puckVy *= 0.986f

          val topBoard = height * 0.24f
          val botBoard = height * 0.84f
          if (puckY < topBoard) {
            puckY = topBoard
            puckVy = kotlin.math.abs(puckVy) * 0.78f
          } else if (puckY > botBoard) {
            puckY = botBoard
            puckVy = -kotlin.math.abs(puckVy) * 0.78f
          }

          val goalHalfY = baseDim * 0.082f
          if (puckX <= leftGoalX + goalW * 0.32f) {
            if (kotlin.math.abs(puckY - leftGoalY) < goalHalfY) {
              if (actors.isNotEmpty() && hypot(actors[0].x - puckX, actors[0].y - puckY) < baseDim * 0.072f) {
                puckVx = kotlin.math.abs(puckVx) * 0.74f + 50f
                puckVy += (rng.nextFloat() - 0.5f) * 80f
                spawnParticles(puckX, puckY, 6, 54f, kind = 0, color = Color.WHITE)
              } else {
                goalFlashLeft = 1.0f
                goalPauseTimer = 2.4f
                spawnParticles(leftGoalX, leftGoalY, 14, 90f, kind = 3, color = teamTeal)
              }
            } else {
              puckX = leftGoalX + goalW * 0.32f
              puckVx = kotlin.math.abs(puckVx) * 0.75f
            }
          } else if (puckX >= rightGoalX - goalW * 0.32f) {
            if (kotlin.math.abs(puckY - rightGoalY) < goalHalfY) {
              if (n > 1 && hypot(actors[1].x - puckX, actors[1].y - puckY) < baseDim * 0.072f) {
                puckVx = -kotlin.math.abs(puckVx) * 0.74f - 50f
                puckVy += (rng.nextFloat() - 0.5f) * 80f
                spawnParticles(puckX, puckY, 6, 54f, kind = 0, color = Color.WHITE)
              } else {
                goalFlashRight = 1.0f
                goalPauseTimer = 2.4f
                spawnParticles(rightGoalX, rightGoalY, 14, 90f, kind = 3, color = teamRed)
              }
            } else {
              puckX = rightGoalX - goalW * 0.32f
              puckVx = -kotlin.math.abs(puckVx) * 0.75f
            }
          }

          if (puckActionCooldown <= 0f) {
            for (i in 2 until n) {
              if (hypot(actors[i].x - puckX, actors[i].y - puckY) < baseDim * 0.068f) {
                puckOwnerIndex = i
                puckActionCooldown = 1.85f + rng.nextFloat() * 1.15f
                break
              }
            }
          }
        } else {
          val carrier = actors[puckOwnerIndex]
          val teamEven = puckOwnerIndex % 2 == 0
          val attackDir = if (teamEven) 1f else -1f
          val dekeSide = sin(puckDekePhase) * carrier.scale * 0.22f
          puckX = carrier.x + attackDir * carrier.scale * 0.62f
          puckY = carrier.y + carrier.scale * 0.28f + dekeSide

          if (puckActionCooldown <= 0f) {
            val targetGoalX = if (teamEven) rightGoalX else leftGoalX
            val distToGoal = kotlin.math.abs(targetGoalX - carrier.x)
            val teammateIdx = (2 until n).firstOrNull { it != puckOwnerIndex && (it % 2 == 0) == teamEven }
            if (distToGoal < width * 0.36f || teammateIdx == null || rng.nextFloat() < 0.42f) {
              val aimY = goalTargetY + (if (rng.nextBoolean()) -1f else 1f) * baseDim * 0.05f
              val dx = targetGoalX - puckX
              val dy = aimY - puckY
              val d = hypot(dx, dy).coerceAtLeast(1f)
              val shotSpd = baseDim * 0.74f * speedMul
              puckOwnerIndex = -1
              puckVx = (dx / d) * shotSpd
              puckVy = (dy / d) * shotSpd
              puckActionCooldown = 0.7f
              spawnParticles(puckX, puckY, 5, 52f, kind = 0, color = Color.WHITE)
            } else {
              val mate = actors[teammateIdx]
              val dx = mate.x - puckX
              val dy = mate.y - puckY
              val d = hypot(dx, dy).coerceAtLeast(1f)
              val passSpd = baseDim * 0.56f * speedMul
              puckOwnerIndex = -1
              puckVx = (dx / d) * passSpd
              puckVy = (dy / d) * passSpd
              puckActionCooldown = 0.48f
            }
          }
        }

        for (i in 0 until n) {
          val a = actors[i]
          a.pose = Pose.HOCKEY_PLAY
          val teamEven = i % 2 == 0
          val tx: Float
          val ty: Float
          when (i) {
            0 -> {
              tx = leftGoalX + goalW * 0.62f
              ty = puckY.coerceIn(leftGoalY - baseDim * 0.068f, leftGoalY + baseDim * 0.068f)
            }
            1 -> {
              tx = rightGoalX - goalW * 0.62f
              ty = puckY.coerceIn(rightGoalY - baseDim * 0.068f, rightGoalY + baseDim * 0.068f)
            }
            puckOwnerIndex -> {
              tx = if (teamEven) width * 0.65f else width * 0.35f
              ty = goalTargetY + sin(t * 1.1f + i) * height * 0.14f
            }
            else -> {
              if (puckOwnerIndex < 0 && i == closestSkaterIndex(puckX, puckY)) {
                tx = puckX
                ty = puckY
              } else {
                val laneY = if (i < 4) goalTargetY - height * 0.15f else goalTargetY + height * 0.15f
                tx = (puckX + (if (teamEven) width * 0.10f else -width * 0.10f)).coerceIn(width * 0.25f, width * 0.75f)
                ty = laneY + sin(t * 1.0f + i) * height * 0.04f
              }
            }
          }
          val spd = if (i < 2) 0.72f else 1.02f
          steerActor(a, tx, ty, puckX, puckY, dt, baseDim, spd * speedMul, leaveTrail = true)
        }
      }
      else -> {
        val p = ((t - 28.0f) / 5.4f).coerceIn(0f, 1f)
        leftGoalX = goalTargetLeftX - (goalTargetLeftX + offMargin) * p
        rightGoalX = goalTargetRightX + (width + offMargin - goalTargetRightX) * p
        rinkLineAlpha = (1f - p * 1.35f).coerceIn(0f, 1f)
        puckOwnerIndex = -1
        for (i in 0 until n) {
          val a = actors[i]
          a.pose = Pose.HOCKEY_CARRY
          val tx: Float
          val ty: Float
          when (i) {
            0 -> {
              tx = leftGoalX + goalW * 0.56f
              ty = leftGoalY - baseDim * 0.02f
            }
            1 -> {
              tx = rightGoalX - goalW * 0.56f
              ty = rightGoalY - baseDim * 0.02f
            }
            else -> {
              tx = nearestExitX(a.x, width, offMargin)
              ty = goalTargetY + (if (i < 4) -1f else 1f) * height * 0.16f
            }
          }
          steerActor(a, tx, ty, tx, ty, dt, baseDim, 1.08f * speedMul, leaveTrail = true)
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
    val offMargin = baseDim * 0.34f
    val n = actors.size
    fishPhase += dt * 1.25f * speedMul
    if (fishJumpTimer > 0f) fishJumpTimer = (fishJumpTimer - dt).coerceAtLeast(0f)

    when {
      t < 5.5f -> {
        holeOpenProgress = 0f
        showBucket = false
        augerActive = false
        for (i in 0 until n) {
          val a = actors[i]
          a.pose = if (i == 0) Pose.HOLD_AUGER else Pose.SKATE
          val ang = (i.toFloat() / n) * (2f * PI.toFloat())
          val r = if (i == 0) baseDim * 0.045f else baseDim * 0.19f
          steerActor(a, holeX + cos(ang) * r, holeY + sin(ang) * r * 0.72f, holeX, holeY, dt, baseDim, 0.94f * speedMul, leaveTrail = true)
        }
      }
      t < 12.5f -> {
        val p = ((t - 5.5f) / 6.6f).coerceIn(0f, 1f)
        holeOpenProgress = p
        showBucket = p > 0.65f
        augerActive = true
        augerSpin += dt * 10f * speedMul
        drillChipTimer -= dt
        if (drillChipTimer <= 0f) {
          drillChipTimer = 0.22f
          spawnParticles(holeX, holeY, 3, 62f, kind = 0, color = Color.rgb(232, 248, 255))
        }
        for (i in 0 until n) {
          val a = actors[i]
          if (i == 0) {
            a.pose = Pose.HOLD_AUGER
            steerActor(a, holeX + baseDim * 0.03f, holeY - baseDim * 0.045f, holeX, holeY, dt, baseDim, 0.7f * speedMul, leaveTrail = false)
          } else {
            a.pose = Pose.WARM_HANDS
            val ang = (i.toFloat() / n) * (2f * PI.toFloat())
            val r = baseDim * 0.21f
            steerActor(a, holeX + cos(ang) * r, holeY + sin(ang) * r * 0.72f, holeX, holeY, dt, baseDim, 0.55f * speedMul, leaveTrail = false)
          }
        }
      }
      t < 22.0f -> {
        holeOpenProgress = 1f
        showBucket = true
        augerActive = false
        if (fishJumpTimer <= 0f && rng.nextFloat() < dt * 0.24f) {
          fishJumpTimer = 1.0f
          spawnParticles(holeX, holeY, 8, 52f, kind = 0, color = Color.rgb(218, 244, 255))
        }
        for (i in 0 until n) {
          val a = actors[i]
          if (i < 3) {
            a.pose = Pose.FISH
            val ang = (i - 1) * 1.25f - 0.12f
            val r = baseDim * 0.165f
            steerActor(a, holeX + cos(ang) * r, holeY + sin(ang) * r * 0.72f, holeX, holeY, dt, baseDim, 0.62f * speedMul, leaveTrail = false)
          } else {
            a.pose = Pose.SKATE
            val orbit = t * 0.42f + i * 2.1f
            val tx = width * (0.5f + cos(orbit) * 0.34f)
            val ty = height * (0.5f + sin(orbit * 1.25f) * 0.26f)
            steerActor(a, tx, ty, tx, ty, dt, baseDim, 0.85f * speedMul, leaveTrail = true)
          }
        }
      }
      t < 25.4f -> {
        // Cover the hole cleanly while everyone gathers around BEFORE leaving
        val p = ((t - 22.0f) / 3.4f).coerceIn(0f, 1f)
        holeOpenProgress = (1f - p).coerceIn(0f, 1f)
        showBucket = p < 0.30f
        augerActive = false
        for (i in 0 until n) {
          val a = actors[i]
          val seatAng = seatAngleForSide(i, n)
          a.pose = if (i == 0) Pose.HOLD_AUGER else Pose.PAT_BUILD
          steerActor(a, holeX + cos(seatAng) * baseDim * 0.18f, holeY + sin(seatAng) * baseDim * 0.13f, holeX, holeY, dt, baseDim, 0.68f * speedMul, leaveTrail = false)
        }
      }
      else -> {
        holeOpenProgress = 0f
        showBucket = false
        augerActive = false
        for (i in 0 until n) {
          val a = actors[i]
          a.pose = if (i == 0) Pose.HOLD_AUGER else Pose.SKATE
          val exitX = nearestExitX(a.x, width, offMargin)
          val exitY = height * (0.30f + (i / 2) * 0.20f)
          steerActor(a, exitX, exitY, exitX, exitY, dt, baseDim, 1.12f * speedMul, leaveTrail = true)
        }
      }
    }
  }

  private fun updateKiteFlying(dt: Float, width: Float, height: Float, baseDim: Float, speedMul: Float) {
    val t = chapterTime
    val offMargin = baseDim * 0.34f
    val flyers = activeFlyerCount(width)
    val n = actors.size

    when {
      t < 5.0f -> {
        kiteAltitude = 0.06f
        for (i in 0 until n) {
          val a = actors[i]
          if (i < flyers) {
            a.pose = Pose.HOLD_KITE_SPOOL
            val laneX = width * ((i + 0.5f) / flyers)
            steerActor(a, laneX, height * 0.68f, laneX + 40f, height * 0.45f, dt, baseDim, 0.92f * speedMul, leaveTrail = true)
          } else {
            // Non-flyers stay cleanly off-screen so kite lanes stay airy & untangled!
            a.pose = Pose.SKATE
            val parkX = if (i % 2 == 0) -offMargin else width + offMargin
            steerActor(a, parkX, height * 0.45f, parkX, height * 0.45f, dt, baseDim, 0.9f, leaveTrail = false)
          }
        }
      }
      t < 10.0f -> {
        val p = ((t - 5.0f) / 4.8f).coerceIn(0f, 1f)
        kiteAltitude = (0.06f + p * 0.94f).coerceIn(0f, 1f)
        for (i in 0 until flyers) {
          val a = actors[i]
          a.pose = Pose.HOLD_KITE_SPOOL
          val baseLaneX = width * ((i + 0.5f) / flyers)
          val shift = sin(p * PI.toFloat()) * width * 0.08f
          steerActor(a, baseLaneX + shift, height * (0.68f - p * 0.06f), baseLaneX + 60f, height * 0.3f, dt, baseDim, 1.08f * speedMul, leaveTrail = true)
        }
      }
      t < 22.5f -> {
        kiteAltitude = (1f + windGustBoost * 0.22f).coerceIn(0f, 1.22f)
        for (i in 0 until flyers) {
          val a = actors[i]
          a.pose = Pose.HOLD_KITE_SPOOL
          // Strict separated horizontal lane per flyer so strings never cross!
          val laneCenterX = width * ((i + 0.5f) / flyers)
          val laneHalfW = (width / flyers) * 0.20f
          val phase = t * 0.55f + i * 2.1f
          val tx = laneCenterX + cos(phase) * laneHalfW
          val ty = height * (0.65f + sin(phase * 1.4f) * 0.09f)
          steerActor(a, tx, ty, tx + cos(phase) * 30f, ty - 90f, dt, baseDim, 0.85f * speedMul, leaveTrail = true)
        }
      }
      else -> {
        val p = ((t - 22.5f) / 5.0f).coerceIn(0f, 1f)
        kiteAltitude = (1f - p * 1.08f).coerceIn(0f, 1f)
        for (i in 0 until flyers) {
          val a = actors[i]
          a.pose = Pose.HOLD_KITE_SPOOL
          val exitX = if (i % 2 == 0) -offMargin else width + offMargin
          steerActor(a, exitX, height * (0.60f + i * 0.08f), exitX, height * 0.6f, dt, baseDim, 1.02f * speedMul, leaveTrail = true)
        }
      }
    }

    // Update kite coordinates with lane separation + kite-to-kite avoidance!
    for (i in 0 until flyers) {
      val a = actors[i]
      val lift = baseDim * (0.06f + kiteAltitude * (0.38f + (i % 2) * 0.08f))
      val swayX = sin(t * 1.15f + i * 2.2f) * baseDim * 0.07f * kiteAltitude
      val swayY = cos(t * 1.6f + i * 1.5f) * baseDim * 0.035f * kiteAltitude
      var targetKX = (a.x + swayX + windGustBoost * 24f).coerceIn(42f, width - 42f)
      var targetKY = (a.y - lift + swayY).coerceIn(48f, height - 60f)

      // Push kites softly away from each other if ever getting close
      val minSep = baseDim * 0.24f
      for (j in 0 until flyers) {
        if (i == j) continue
        val other = actors[j]
        val dx = targetKX - other.kiteX
        val dy = targetKY - other.kiteY
        val d = hypot(dx, dy)
        if (d in 0.001f..minSep) {
          val push = (minSep - d) * 0.65f
          targetKX += (dx / d) * push
          targetKY += (dy / d) * push
        }
      }

      a.kiteX += (targetKX - a.kiteX) * (dt * 3.6f).coerceAtMost(1f)
      a.kiteY += (targetKY - a.kiteY) * (dt * 3.6f).coerceAtMost(1f)
    }
  }

  private fun updateSnowmanBuild(dt: Float, width: Float, height: Float, baseDim: Float, speedMul: Float) {
    val t = chapterTime
    val offMargin = baseDim * 0.34f
    val n = actors.size
    when {
      t < 6.0f -> {
        val p = (t / 5.6f).coerceIn(0f, 1f)
        snowmanProgress = (p * 0.25f).coerceIn(0f, 0.25f)
        for (i in 0 until n) {
          val a = actors[i]
          if (i < 2) {
            a.pose = Pose.ROLL_SNOWBALL
            val side = if (i == 0) -1f else 1f
            steerActor(a, snowmanX + side * baseDim * (0.48f - p * 0.36f), snowmanY + baseDim * 0.02f, snowmanX, snowmanY, dt, baseDim, 0.85f * speedMul, leaveTrail = true)
          } else {
            a.pose = Pose.SKATE
            val ang = t * 0.48f + i * 1.9f
            steerActor(a, snowmanX + cos(ang) * baseDim * 0.32f, snowmanY + sin(ang) * baseDim * 0.22f, snowmanX, snowmanY, dt, baseDim, 0.78f * speedMul, leaveTrail = true)
          }
        }
      }
      t < 14.0f -> {
        val p = ((t - 6.0f) / 7.5f).coerceIn(0f, 1f)
        snowmanProgress = (0.25f + p * 0.75f).coerceIn(0f, 1f)
        buildDustTimer -= dt
        if (buildDustTimer <= 0f) {
          buildDustTimer = 0.34f
          spawnParticles(snowmanX, snowmanY - baseDim * 0.04f, 3, 42f, kind = 0, color = Color.WHITE)
        }
        for (i in 0 until n) {
          val a = actors[i]
          val ang = (i.toFloat() / n) * (2f * PI.toFloat())
          val r = baseDim * 0.19f
          a.pose = if (i < 3) Pose.PAT_BUILD else Pose.WARM_HANDS
          steerActor(a, snowmanX + cos(ang) * r, snowmanY + sin(ang) * r * 0.72f, snowmanX, snowmanY, dt, baseDim, 0.62f * speedMul, leaveTrail = false)
        }
      }
      t < 19.5f -> {
        snowmanProgress = 1f
        for (i in 0 until n) {
          val a = actors[i]
          val ang = seatAngleForSide(i, n) + sin(t * 1.1f) * 0.08f
          val r = baseDim * 0.21f
          a.pose = Pose.CHEER
          steerActor(a, snowmanX + cos(ang) * r, snowmanY + sin(ang) * r * 0.72f, snowmanX, snowmanY, dt, baseDim, 0.58f * speedMul, leaveTrail = false)
        }
      }
      t < 22.8f -> {
        // Gently brush/clear the snowman down while characters are right beside it
        val p = ((t - 19.5f) / 3.3f).coerceIn(0f, 1f)
        if (snowmanProgress > 0.15f && rng.nextFloat() < dt * 8f) {
          spawnParticles(snowmanX, snowmanY - baseDim * 0.02f, 3, 46f, kind = 0, color = Color.WHITE)
        }
        snowmanProgress = (1f - p).coerceIn(0f, 1f)
        for (i in 0 until n) {
          val a = actors[i]
          val ang = seatAngleForSide(i, n)
          a.pose = Pose.PAT_BUILD
          steerActor(a, snowmanX + cos(ang) * baseDim * 0.19f, snowmanY + sin(ang) * baseDim * 0.14f, snowmanX, snowmanY, dt, baseDim, 0.65f * speedMul, leaveTrail = false)
        }
      }
      else -> {
        snowmanProgress = 0f
        for (i in 0 until n) {
          val a = actors[i]
          a.pose = Pose.SKATE
          val exitX = nearestExitX(a.x, width, offMargin)
          val exitY = height * (0.30f + (i / 2) * 0.20f)
          steerActor(a, exitX, exitY, exitX, exitY, dt, baseDim, 1.12f * speedMul, leaveTrail = true)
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
    baseDim: Float,
    speedFactor: Float,
    leaveTrail: Boolean,
  ) {
    // Separation force keeps actors from overlapping or crowding together
    var sepX = 0f
    var sepY = 0f
    val minDist = baseDim * 0.115f
    for (other in actors) {
      if (other === a) continue
      val ox = a.x - other.x
      val oy = a.y - other.y
      val d = hypot(ox, oy)
      if (d in 0.001f..minDist) {
        val push = ((minDist - d) / minDist) * a.targetSpeed * 0.85f
        sepX += (ox / d) * push
        sepY += (oy / d) * push
      }
    }

    val dx = targetX - a.x
    val dy = targetY - a.y
    val dist = hypot(dx, dy)
    val maxSpd = a.targetSpeed * speedFactor

    if (dist > 6f) {
      val dirX = dx / dist
      val dirY = dy / dist
      // Gentle lateral S-curve weave while gliding from afar so tracks curve naturally instead of straight rails
      val curveAmp = ((dist - baseDim * 0.08f) / (baseDim * 0.35f)).coerceIn(0f, 1f) * 0.42f
      val sway = sin(chapterTime * 1.6f + a.orbitPhase) * curveAmp
      val curvedVx = dirX - dirY * sway
      val curvedVy = dirY + dirX * sway
      val moveSpd = minOf(maxSpd, dist * 3.0f)
      val desiredVx = curvedVx * moveSpd + sepX
      val desiredVy = curvedVy * moveSpd + sepY
      val blend = (dt * 3.6f).coerceAtMost(1f)
      a.vx += (desiredVx - a.vx) * blend
      a.vy += (desiredVy - a.vy) * blend
    } else {
      a.vx = a.vx * 0.78f + sepX * dt * 2f
      a.vy = a.vy * 0.78f + sepY * dt * 2f
    }

    // NO interior screen clamping so characters genuinely glide in from & exit off-screen!
    a.x += a.vx * dt
    a.y += a.vy * dt

    val spd = hypot(a.vx, a.vy)
    val desiredAngle = if (spd > 16f) atan2(a.vy, a.vx) else atan2(faceY - a.y, faceX - a.x)
    var diff = (desiredAngle - a.angle) % (2f * PI.toFloat())
    if (diff > PI.toFloat()) diff -= 2f * PI.toFloat()
    if (diff < -PI.toFloat()) diff += 2f * PI.toFloat()
    a.angle += diff * (dt * 6.0f).coerceAtMost(1f)
    a.stridePhase += dt * (if (spd > 12f) 4.2f + (spd / a.targetSpeed) * 2.1f else 1.8f)

    for (t in 0 until a.trailCount) {
      val idx = (a.trailHead - 1 - t + a.maxTrail) % a.maxTrail
      a.trailAge[idx] += dt
    }
    if (leaveTrail && spd > 18f) {
      a.trailTimer -= dt
      if (a.trailTimer <= 0f) {
        a.trailTimer = 0.068f
        val footX = a.x - cos(a.angle) * a.scale * 0.08f
        val footY = a.y + a.scale * 0.33f
        val h = a.trailHead
        a.trailX[h] = footX
        a.trailY[h] = footY
        a.trailNx[h] = -sin(a.angle)
        a.trailNy[h] = cos(a.angle)
        a.trailAge[h] = 0f
        a.trailBreak[h] = false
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
              Color.rgb(224, 242, 255),
              Color.rgb(190, 226, 250),
              Color.rgb(158, 206, 238),
              Color.rgb(138, 188, 228),
            )
        }
      cachedIceShader =
        LinearGradient(
          0f, 0f, width * 0.85f, height,
          colors,
          floatArrayOf(0f, 0.36f, 0.72f, 1f),
          Shader.TileMode.CLAMP,
        )
    }
    fillPaint.alpha = 255
    fillPaint.shader = cachedIceShader
    canvas.drawRect(0f, 0f, width, height, fillPaint)
    fillPaint.shader = null

    // Soft sunlight sheen bands
    fillPaint.color = Color.argb(36, 255, 255, 255)
    for (b in 0..2) {
      val shift = sin(timeSec * 0.18f + b * 1.4f) * width * 0.03f
      val bx = width * (0.14f + b * 0.34f) + shift
      path.reset()
      path.moveTo(bx - width * 0.11f, 0f)
      path.lineTo(bx + width * 0.07f, 0f)
      path.lineTo(bx - width * 0.15f, height)
      path.lineTo(bx - width * 0.33f, height)
      path.close()
      canvas.drawPath(path, fillPaint)
    }

    // Subtle ice crack hairlines
    for (i in 0 until crackSegCount) {
      val idx = i * 5
      val a = crackSegments[idx + 4]
      strokePaint.color = Color.argb((a * 96).toInt(), 92, 148, 194)
      strokePaint.strokeWidth = 2.0f
      canvas.drawLine(crackSegments[idx], crackSegments[idx + 1] + 1.2f, crackSegments[idx + 2], crackSegments[idx + 3] + 1.2f, strokePaint)
      strokePaint.color = Color.argb((a * 190).toInt(), 255, 255, 255)
      strokePaint.strokeWidth = 1.2f
      canvas.drawLine(crackSegments[idx], crackSegments[idx + 1], crackSegments[idx + 2], crackSegments[idx + 3], strokePaint)
    }

    if (rinkLineAlpha > 0.02f) {
      val a = (rinkLineAlpha * 118).toInt()
      strokePaint.strokeWidth = 2.4f
      strokePaint.color = Color.argb(a, 212, 74, 78)
      canvas.drawLine(width * 0.50f, height * 0.24f, width * 0.50f, height * 0.84f, strokePaint)
      canvas.drawCircle(width * 0.50f, height * 0.54f, baseDim * 0.12f, strokePaint)
      strokePaint.color = Color.argb(a, 58, 126, 194)
      canvas.drawLine(width * 0.34f, height * 0.24f, width * 0.34f, height * 0.84f, strokePaint)
      canvas.drawLine(width * 0.66f, height * 0.24f, width * 0.66f, height * 0.84f, strokePaint)
    }

    // Crisp deep-blue recessed skate grooves with raised white frost ridges!
    for (a in actors) {
      drawActorCarveTrail(canvas, a)
    }
    drawUserCarveTrail(canvas)

    if (chapter == Chapter.ICE_DRILL_FISH && holeOpenProgress > 0.02f) {
      WinterPropsDrawer.drawProgressiveIceHole(
        canvas, holeX, holeY, baseDim, holeOpenProgress, showBucket, fishPhase, fishJumpTimer, timeSec, fillPaint, strokePaint, path, tempRect,
      )
    }

    for (i in 0 until maxBlooms) {
      val age = bloomAge[i]
      if (age >= 0.78f) continue
      val life = (1f - age / 0.78f).coerceIn(0f, 1f)
      val bx = bloomX[i]
      val by = bloomY[i]
      val br = bloomR[i]
      strokePaint.color = Color.argb((life * 145).toInt(), 64, 134, 192)
      strokePaint.strokeWidth = 2.4f * life + 0.8f
      canvas.drawCircle(bx, by, br, strokePaint)
      strokePaint.color = Color.argb((life * 225).toInt(), 255, 255, 255)
      strokePaint.strokeWidth = 1.4f * life + 0.6f
      canvas.drawCircle(bx, by, br * 0.82f, strokePaint)
      for (r in 0..5) {
        val a = r * (PI.toFloat() / 3f) + age * 0.4f
        canvas.drawLine(bx + cos(a) * br * 0.35f, by + sin(a) * br * 0.35f, bx + cos(a) * br * 0.92f, by + sin(a) * br * 0.92f, strokePaint)
      }
    }

    val propY =
      when (chapter) {
        Chapter.BUILD_STOVE -> if (stoveBuildProgress > 0.02f) stoveY + baseDim * 0.02f else Float.MAX_VALUE
        Chapter.SNOWMAN_BUILD -> if (snowmanProgress > 0.02f) snowmanY + baseDim * 0.02f else Float.MAX_VALUE
        Chapter.HOCKEY_MATCH -> if (goalsVisible) leftGoalY + baseDim * 0.015f else Float.MAX_VALUE
        else -> Float.MAX_VALUE
      }
    var propDrawn = propY == Float.MAX_VALUE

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
      if (!propDrawn && a.y >= propY) {
        drawWinterCenterProp(canvas, baseDim, timeSec)
        propDrawn = true
      }
      if (a.x < -a.scale * 2.2f || a.x > width + a.scale * 2.2f) continue
      if (chapter == Chapter.ICE_DRILL_FISH && a.pose == Pose.FISH && holeOpenProgress > 0.8f) {
        val facing = if (cos(a.angle) >= 0f) 1f else -1f
        val rodBaseX = a.x + facing * a.scale * 0.28f
        val rodBaseY = a.y - a.scale * 0.06f
        val bend = if (fishJumpTimer > 0f) -14f else sin(timeSec * 2.2f + a.slotIndex) * 3f
        val rodTipX = holeX + sin(timeSec * 1.9f + a.slotIndex) * 5f
        val rodTipY = holeY - a.scale * 0.65f + bend
        strokePaint.color = Color.rgb(112, 74, 46)
        strokePaint.strokeWidth = 3.2f
        canvas.drawLine(rodBaseX, rodBaseY, rodTipX, rodTipY, strokePaint)
        strokePaint.color = Color.argb(200, 224, 244, 255)
        strokePaint.strokeWidth = 1.4f
        canvas.drawLine(rodTipX, rodTipY, holeX, holeY, strokePaint)
      }

      val teamStripe = if (a.slotIndex % 2 == 0) teamRed else teamTeal
      BlockCharacterDrawer.drawBlockCharacter(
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
        pantsColor = a.pantsColor,
        hatColor = a.hatColor,
        scarfColorA = a.scarfColorA,
        scarfColorB = a.scarfColorB,
        hairColor = a.hairColor,
        slotIndex = a.slotIndex,
        orbitPhase = a.orbitPhase,
        pose = a.pose,
        headwear = Headwear.WINTER_BEANIE,
        footwear = Footwear.ICE_SKATES,
        timeSec = timeSec,
        stripeColor = teamStripe,
        fillPaint = fillPaint,
        strokePaint = strokePaint,
        path = path,
        rect = tempRect,
      )

      if (chapter == Chapter.ICE_DRILL_FISH && augerActive && a.slotIndex == 0) {
        WinterPropsDrawer.drawIceAuger(canvas, holeX, holeY, a.scale * 1.15f, augerSpin, fillPaint, strokePaint)
      }
    }
    if (!propDrawn) {
      drawWinterCenterProp(canvas, baseDim, timeSec)
    }

    if (chapter == Chapter.HOCKEY_MATCH && goalsVisible && goalPauseTimer <= 0f) {
      fillPaint.color = Color.argb(95, 42, 78, 118)
      tempRect.set(puckX - 8f, puckY - 2f, puckX + 9f, puckY + 7f)
      canvas.drawOval(tempRect, fillPaint)
      fillPaint.color = Color.rgb(26, 32, 42)
      tempRect.set(puckX - 7.5f, puckY - 4.2f, puckX + 7.5f, puckY + 3.8f)
      canvas.drawOval(tempRect, fillPaint)
      strokePaint.color = Color.argb(155, 194, 218, 236)
      strokePaint.strokeWidth = 1.1f
      canvas.drawOval(tempRect, strokePaint)
    }

    if (chapter == Chapter.KITE_FLYING && kiteAltitude > 0.02f) {
      val flyers = activeFlyerCount(width)
      for (i in 0 until flyers) {
        val a = actors[i]
        val facing = if (cos(a.angle) >= 0f) 1f else -1f
        WinterPropsDrawer.drawKiteAndString(
          canvas, a.x + facing * a.scale * 0.34f, a.y - a.scale * 0.24f,
          a.kiteX, a.kiteY, baseDim * 0.048f, a.kiteColorA, a.kiteColorB, timeSec, i * 1.7f, fillPaint, strokePaint, path,
        )
      }
    }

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

    for (i in 0 until frostSegCount) {
      val idx = i * 6
      val a = frostSegments[idx + 5]
      val w = frostSegments[idx + 4]
      strokePaint.color = Color.argb((a * 160).toInt(), 86, 146, 198)
      strokePaint.strokeWidth = w + 0.9f
      canvas.drawLine(frostSegments[idx], frostSegments[idx + 1] + 0.9f, frostSegments[idx + 2], frostSegments[idx + 3] + 0.9f, strokePaint)
      strokePaint.color = Color.argb((a * 235).toInt(), 250, 254, 255)
      strokePaint.strokeWidth = w * 0.72f
      canvas.drawLine(frostSegments[idx], frostSegments[idx + 1], frostSegments[idx + 2], frostSegments[idx + 3], strokePaint)
    }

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

  /** Delicate crisp glacial-blue recessed skate blade carvings with subtle frost edges (lasts 10.5s). */
  private fun drawActorCarveTrail(canvas: Canvas, a: Actor) {
    if (a.trailCount < 2) return
    val maxLife = 10.5f
    val bladeSep = a.scale * 0.082f
    for (t in 0 until a.trailCount - 1) {
      val i0 = (a.trailHead - 1 - t + a.maxTrail) % a.maxTrail
      val i1 = (a.trailHead - 2 - t + a.maxTrail) % a.maxTrail
      if (a.trailBreak[i0] || a.trailBreak[i1]) continue
      val age = a.trailAge[i0]
      if (age >= maxLife) break
      val life = (1f - age / maxLife).coerceIn(0f, 1f)
      val x0 = a.trailX[i0]
      val y0 = a.trailY[i0]
      val x1 = a.trailX[i1]
      val y1 = a.trailY[i1]
      if ((x1 - x0) * (x1 - x0) + (y1 - y0) * (y1 - y0) > 130f * 130f) continue
      val ox0 = a.trailNx[i0] * bladeSep
      val oy0 = a.trailNy[i0] * bladeSep
      val ox1 = a.trailNx[i1] * bladeSep
      val oy1 = a.trailNy[i1] * bladeSep

      // Crisp fine white frost ridge beside each etched blade mark
      strokePaint.strokeWidth = 2.2f * (0.4f + life * 0.6f)
      strokePaint.color = Color.argb((life * 145).toInt(), 255, 255, 255)
      canvas.drawLine(x0 + ox0, y0 + oy0 - 0.7f, x1 + ox1, y1 + oy1 - 0.7f, strokePaint)
      canvas.drawLine(x0 - ox0, y0 - oy0 - 0.7f, x1 - ox1, y1 - oy1 - 0.7f, strokePaint)

      // Delicate deep glacial-blue carved ice groove
      strokePaint.strokeWidth = 1.45f * (0.4f + life * 0.6f)
      strokePaint.color = Color.argb((life * 165).toInt(), 52, 118, 178)
      canvas.drawLine(x0 + ox0, y0 + oy0 + 0.4f, x1 + ox1, y1 + oy1 + 0.4f, strokePaint)
      canvas.drawLine(x0 - ox0, y0 - oy0 + 0.4f, x1 - ox1, y1 - oy1 + 0.4f, strokePaint)
    }
  }

  /** Crisp deep-blue etched swipe tracks flanked by subtle white frost lips (lasts 12s). */
  private fun drawUserCarveTrail(canvas: Canvas) {
    if (uTrailCount < 2) return
    val maxLife = 12.0f
    val sep = 3.6f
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

      strokePaint.strokeWidth = 3.2f * (0.45f + life * 0.55f)
      strokePaint.color = Color.argb((life * 185).toInt(), 255, 255, 255)
      canvas.drawLine(x0 + ox0, y0 + oy0 - 0.9f, x1 + ox1, y1 + oy1 - 0.9f, strokePaint)
      canvas.drawLine(x0 - ox0, y0 - oy0 - 0.9f, x1 - ox1, y1 - oy1 - 0.9f, strokePaint)

      strokePaint.strokeWidth = 2.0f * (0.45f + life * 0.55f)
      strokePaint.color = Color.argb((life * 195).toInt(), 42, 108, 172)
      canvas.drawLine(x0 + ox0, y0 + oy0 + 0.5f, x1 + ox1, y1 + oy1 + 0.5f, strokePaint)
      canvas.drawLine(x0 - ox0, y0 - oy0 + 0.5f, x1 - ox1, y1 - oy1 + 0.5f, strokePaint)
    }
  }

  /** Hard positional separation between actors and active solid props so nothing ever clips through. */
  private fun resolveCollisionsAndProps(width: Float, height: Float, baseDim: Float) {
    val n = actors.size
    val minActorDist = baseDim * 0.115f
    repeat(2) {
      for (i in 0 until n) {
        for (j in i + 1 until n) {
          val a = actors[i]
          val b = actors[j]
          if ((a.x < -baseDim * 0.18f || a.x > width + baseDim * 0.18f) &&
            (b.x < -baseDim * 0.18f || b.x > width + baseDim * 0.18f)
          ) continue
          val dx = b.x - a.x
          val dy = b.y - a.y
          val d = hypot(dx, dy)
          if (d < minActorDist) {
            val safeD = if (d > 0.001f) d else 1f
            val nx = if (d > 0.001f) dx / safeD else if (i % 2 == 0) 1f else -1f
            val ny = if (d > 0.001f) dy / safeD else 0f
            val push = (minActorDist - d) * 0.5f
            a.x -= nx * push
            a.y -= ny * push
            b.x += nx * push
            b.y += ny * push
          }
        }
      }

      when (chapter) {
        Chapter.BUILD_STOVE ->
          if (stoveBuildProgress > 0.08f) {
            val rx = baseDim * 0.125f
            val ry = baseDim * 0.080f
            for (a in actors) pushOutsideEllipse(a, stoveX, stoveY, rx, ry)
          }
        Chapter.ICE_DRILL_FISH ->
          if (holeOpenProgress > 0.10f) {
            val rx = baseDim * 0.122f
            val ry = baseDim * 0.072f
            for (a in actors) pushOutsideEllipse(a, holeX, holeY, rx, ry)
          }
        Chapter.SNOWMAN_BUILD ->
          if (snowmanProgress > 0.08f) {
            val rx = baseDim * 0.095f
            val ry = baseDim * 0.062f
            for (a in actors) pushOutsideEllipse(a, snowmanX, snowmanY, rx, ry)
          }
        Chapter.HOCKEY_MATCH ->
          if (goalsVisible) {
            val rx = baseDim * 0.075f
            val ry = baseDim * 0.072f
            for (a in actors) {
              pushOutsideEllipse(a, leftGoalX - baseDim * 0.025f, leftGoalY, rx, ry)
              pushOutsideEllipse(a, rightGoalX + baseDim * 0.025f, rightGoalY, rx, ry)
            }
          }
        else -> Unit
      }
    }
  }

  private fun pushOutsideEllipse(a: Actor, cx: Float, cy: Float, rx: Float, ry: Float) {
    val dx = (a.x - cx) / rx
    val dy = (a.y - cy) / ry
    val d = hypot(dx, dy)
    if (d < 1.0f) {
      val safeD = if (d > 0.001f) d else 1f
      val nx = if (d > 0.001f) dx / safeD else 0f
      val ny = if (d > 0.001f) dy / safeD else 1f
      a.x = cx + nx * rx
      a.y = cy + ny * ry
    }
  }

  private fun drawWinterCenterProp(canvas: Canvas, baseDim: Float, timeSec: Float) {
    when (chapter) {
      Chapter.BUILD_STOVE ->
        if (stoveBuildProgress > 0.02f) {
          WinterPropsDrawer.drawWinterStove(
            canvas, stoveX, stoveY, baseDim * 0.088f, stoveBuildProgress, stoveFireIntensity, timeSec,
            fillPaint, strokePaint, path, tempRect,
          )
        }
      Chapter.HOCKEY_MATCH ->
        if (goalsVisible) {
          val goalW = baseDim * 0.095f
          val goalH = baseDim * 0.135f
          WinterPropsDrawer.drawHockeyGoal(canvas, leftGoalX, leftGoalY, goalW, goalH, true, goalFlashLeft, fillPaint, strokePaint, path)
          WinterPropsDrawer.drawHockeyGoal(canvas, rightGoalX, rightGoalY, goalW, goalH, false, goalFlashRight, fillPaint, strokePaint, path)
        }
      Chapter.SNOWMAN_BUILD ->
        if (snowmanProgress > 0.02f) {
          WinterPropsDrawer.drawProgressiveSnowman(
            canvas, snowmanX, snowmanY, baseDim * 0.070f, snowmanProgress, fillPaint, strokePaint, path, tempRect,
          )
        }
      else -> Unit
    }
  }
}
