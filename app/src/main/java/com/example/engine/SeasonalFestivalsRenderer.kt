package com.example.engine

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import com.example.model.SeasonalEvent
import com.example.model.WallpaperConfig
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.random.Random

/**
 * Procedural festival renderer for the 4 non-winter seasonal events:
 * - TET_NEW_YEAR: Warm spring courtyard, peach/apricot blossoms, red envelopes & fireworks
 * - MID_AUTUMN: Indigo twilight full moon, silk clouds, star lanterns & rising sky lanterns
 * - HALLOWEEN: Plum dusk mist, glowing pumpkins, witch-hat trick-or-treaters & friendly ghosts
 * - SUMMER_BEACH: Sunlit turquoise ocean waves, white foam, striped umbrellas & swim rings
 *
 * Uses cached screen-size gradients and fixed-size primitive arrays to stay smooth & lightweight.
 */
internal class SeasonalFestivalsRenderer {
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
  private var cachedEvent: SeasonalEvent? = null
  private var cachedBgShader: LinearGradient? = null

  // Ambient floating items (petals / stars-lanterns / wisps / sea glints)
  private var ambientCount = 34
  private val ambX = FloatArray(48)
  private val ambY = FloatArray(48)
  private val ambVx = FloatArray(48)
  private val ambVy = FloatArray(48)
  private val ambSize = FloatArray(48)
  private val ambPhase = FloatArray(48)
  private val ambType = IntArray(48)

  // Strolling miniature festival characters
  private val charCount = 4
  private val charX = FloatArray(charCount)
  private val charY = FloatArray(charCount)
  private val charDir = FloatArray(charCount)
  private val charPhase = FloatArray(charCount)
  private val charSpeed = FloatArray(charCount)

  // Interactive burst particles (fireworks / sky lanterns / ghost wisps / foam splashes)
  private val maxBursts = 96
  private val bX = FloatArray(maxBursts)
  private val bY = FloatArray(maxBursts)
  private val bVx = FloatArray(maxBursts)
  private val bVy = FloatArray(maxBursts)
  private val bR = FloatArray(maxBursts)
  private val bAge = FloatArray(maxBursts)
  private val bMaxAge = FloatArray(maxBursts)
  private val bColor = IntArray(maxBursts)
  private val bKind = IntArray(maxBursts) // 0=spark/petal, 1=rising lantern, 2=water splash ring
  private var bHead = 0

  private var lastW = 0f
  private var lastH = 0f
  private var lastDensity = -1f
  private val rng = Random(889911)

  fun ensurePopulated(width: Float, height: Float, density: Float) {
    if (width <= 0f || height <= 0f) return
    val needResize = lastW != width || lastH != height
    val needDensity = kotlin.math.abs(lastDensity - density) > 0.15f
    if (!needResize && !needDensity && ambientCount > 0) return
    lastW = width
    lastH = height
    lastDensity = density

    ambientCount = (30 * density).toInt().coerceIn(18, 46)
    for (i in 0 until ambientCount) {
      ambX[i] = rng.nextFloat() * width
      ambY[i] = rng.nextFloat() * height
      ambVx[i] = (rng.nextFloat() - 0.5f) * 28f
      ambVy[i] = 14f + rng.nextFloat() * 24f
      ambSize[i] = 3f + rng.nextFloat() * 4.5f
      ambPhase[i] = rng.nextFloat() * 6.28f
      ambType[i] = i % 3
    }

    for (i in 0 until charCount) {
      charX[i] = width * (0.16f + i * 0.22f)
      charY[i] = height * (0.74f + (i % 2) * 0.08f)
      charDir[i] = if (i % 2 == 0) 1f else -1f
      charPhase[i] = rng.nextFloat() * 6.28f
      charSpeed[i] = width * (0.048f + (i % 3) * 0.012f)
    }

    for (i in 0 until maxBursts) bAge[i] = 999f
  }

  fun onTap(x: Float, y: Float, event: SeasonalEvent) {
    when (event) {
      SeasonalEvent.TET_NEW_YEAR -> {
        val colors = intArrayOf(
          Color.rgb(255, 212, 74),
          Color.rgb(245, 86, 82),
          Color.rgb(255, 162, 184),
          Color.rgb(255, 244, 178),
        )
        for (i in 0..17) {
          val a = (i / 18f) * (2f * PI.toFloat())
          val spd = 72f + rng.nextFloat() * 90f
          pushBurst(x, y, cos(a) * spd, sin(a) * spd, 3.2f, 0.85f + rng.nextFloat() * 0.4f, colors[i % colors.size], 0)
        }
      }
      SeasonalEvent.MID_AUTUMN -> {
        // Release a warm glowing sky lantern drifting upward
        pushBurst(x, y, (rng.nextFloat() - 0.5f) * 20f, -54f - rng.nextFloat() * 28f, 14f, 4.2f, Color.rgb(255, 198, 92), 1)
        for (i in 0..5) {
          val a = rng.nextFloat() * 6.28f
          pushBurst(x, y, cos(a) * 40f, sin(a) * 40f - 15f, 2.5f, 0.8f, Color.rgb(255, 232, 152), 0)
        }
      }
      SeasonalEvent.HALLOWEEN -> {
        val cols = intArrayOf(Color.rgb(255, 152, 54), Color.rgb(122, 238, 168), Color.rgb(220, 176, 255))
        for (i in 0..11) {
          val a = rng.nextFloat() * 6.28f
          val spd = 48f + rng.nextFloat() * 75f
          pushBurst(x, y, cos(a) * spd, sin(a) * spd - 20f, 3.8f, 1.1f + rng.nextFloat() * 0.4f, cols[i % cols.size], 0)
        }
      }
      SeasonalEvent.SUMMER_BEACH -> {
        pushBurst(x, y, 0f, 0f, 10f, 0.9f, Color.WHITE, 2)
        for (i in 0..9) {
          val a = rng.nextFloat() * 6.28f
          val spd = 55f + rng.nextFloat() * 68f
          pushBurst(x, y, cos(a) * spd, sin(a) * spd, 2.8f, 0.65f, Color.rgb(235, 252, 255), 0)
        }
      }
      else -> Unit
    }
  }

  fun onDrag(x: Float, y: Float, event: SeasonalEvent) {
    if (rng.nextFloat() > 0.35f) return
    when (event) {
      SeasonalEvent.TET_NEW_YEAR ->
        pushBurst(x, y, (rng.nextFloat() - 0.5f) * 32f, -24f + rng.nextFloat() * 20f, 3.0f, 0.7f, Color.rgb(255, 214, 92), 0)
      SeasonalEvent.MID_AUTUMN ->
        pushBurst(x, y, (rng.nextFloat() - 0.5f) * 18f, -38f, 9f, 2.2f, Color.rgb(255, 204, 108), 1)
      SeasonalEvent.HALLOWEEN ->
        pushBurst(x, y, (rng.nextFloat() - 0.5f) * 28f, -28f, 3.2f, 0.85f, Color.rgb(122, 240, 174), 0)
      SeasonalEvent.SUMMER_BEACH ->
        pushBurst(x, y, 0f, 0f, 8f, 0.7f, Color.argb(220, 255, 255, 255), 2)
      else -> Unit
    }
  }

  private fun pushBurst(
    x: Float,
    y: Float,
    vx: Float,
    vy: Float,
    r: Float,
    maxAge: Float,
    color: Int,
    kind: Int,
  ) {
    bX[bHead] = x
    bY[bHead] = y
    bVx[bHead] = vx
    bVy[bHead] = vy
    bR[bHead] = r
    bAge[bHead] = 0f
    bMaxAge[bHead] = maxAge
    bColor[bHead] = color
    bKind[bHead] = kind
    bHead = (bHead + 1) % maxBursts
  }

  fun update(dt: Float, width: Float, height: Float, config: WallpaperConfig, event: SeasonalEvent) {
    val speedMul = config.speed

    for (i in 0 until ambientCount) {
      ambPhase[i] += dt * 1.9f * speedMul
      if (event == SeasonalEvent.MID_AUTUMN || event == SeasonalEvent.HALLOWEEN) {
        ambX[i] += sin(ambPhase[i]) * 18f * dt
        ambY[i] -= ambVy[i] * 0.45f * dt * speedMul
        if (ambY[i] < -16f) {
          ambY[i] = height + 14f
          ambX[i] = rng.nextFloat() * width
        }
      } else {
        ambX[i] += (ambVx[i] + sin(ambPhase[i]) * 20f) * dt * speedMul
        ambY[i] += ambVy[i] * dt * speedMul
        if (ambY[i] > height + 16f) {
          ambY[i] = -14f
          ambX[i] = rng.nextFloat() * width
        }
      }
      if (ambX[i] < -16f) ambX[i] = width + 14f
      if (ambX[i] > width + 16f) ambX[i] = -14f
    }

    for (i in 0 until charCount) {
      charX[i] += charDir[i] * charSpeed[i] * speedMul * dt
      charPhase[i] += dt * 5.0f * speedMul
      val pad = width * 0.12f
      if (charX[i] > width + pad) charX[i] = -pad
      if (charX[i] < -pad) charX[i] = width + pad
    }

    for (i in 0 until maxBursts) {
      if (bAge[i] < bMaxAge[i]) {
        bAge[i] += dt
        val k = bKind[i]
        if (k == 0) {
          bVx[i] *= 0.95f
          bVy[i] = bVy[i] * 0.95f + (if (event == SeasonalEvent.TET_NEW_YEAR) 35f else 0f) * dt
        } else if (k == 1) {
          bX[i] += sin(bAge[i] * 2.5f + i) * 18f * dt
        } else if (k == 2) {
          bR[i] += 76f * dt
        }
        bX[i] += bVx[i] * dt
        bY[i] += bVy[i] * dt
      }
    }
  }

  fun draw(canvas: Canvas, width: Float, height: Float, timeSec: Float, event: SeasonalEvent) {
    ensureBgShader(width, height, event)
    fillPaint.shader = cachedBgShader
    canvas.drawRect(0f, 0f, width, height, fillPaint)
    fillPaint.shader = null

    when (event) {
      SeasonalEvent.TET_NEW_YEAR -> drawTetScene(canvas, width, height, timeSec)
      SeasonalEvent.MID_AUTUMN -> drawMidAutumnScene(canvas, width, height, timeSec)
      SeasonalEvent.HALLOWEEN -> drawHalloweenScene(canvas, width, height, timeSec)
      SeasonalEvent.SUMMER_BEACH -> drawSummerBeachScene(canvas, width, height, timeSec)
      else -> Unit
    }

    drawBurstLayer(canvas)
  }

  private fun ensureBgShader(width: Float, height: Float, event: SeasonalEvent) {
    if (cachedBgShader != null && cachedW == width && cachedH == height && cachedEvent == event) return
    cachedW = width
    cachedH = height
    cachedEvent = event
    val colors =
      when (event) {
        SeasonalEvent.TET_NEW_YEAR ->
          intArrayOf(
            Color.rgb(254, 240, 214),
            Color.rgb(250, 206, 178),
            Color.rgb(236, 148, 134),
            Color.rgb(206, 98, 92),
          )
        SeasonalEvent.MID_AUTUMN ->
          intArrayOf(
            Color.rgb(16, 26, 68),
            Color.rgb(30, 48, 108),
            Color.rgb(52, 74, 138),
            Color.rgb(92, 96, 148),
          )
        SeasonalEvent.HALLOWEEN ->
          intArrayOf(
            Color.rgb(26, 18, 48),
            Color.rgb(52, 32, 78),
            Color.rgb(86, 52, 102),
            Color.rgb(54, 34, 62),
          )
        else ->
          intArrayOf(
            Color.rgb(18, 162, 212),
            Color.rgb(42, 198, 224),
            Color.rgb(154, 232, 232),
            Color.rgb(246, 220, 164),
          )
      }
    cachedBgShader =
      LinearGradient(0f, 0f, 0f, height, colors, floatArrayOf(0f, 0.38f, 0.72f, 1f), Shader.TileMode.CLAMP)
  }

  private fun drawTetScene(canvas: Canvas, width: Float, height: Float, timeSec: Float) {
    val baseDim = minOf(width, height)

    // Warm festive courtyard floor
    fillPaint.color = Color.rgb(196, 108, 86)
    canvas.drawRect(0f, height * 0.68f, width, height, fillPaint)
    strokePaint.color = Color.argb(75, 255, 222, 152)
    strokePaint.strokeWidth = 2f
    canvas.drawLine(0f, height * 0.68f, width, height * 0.68f, strokePaint)

    // Overhead festive lantern string
    val yArc = height * 0.14f
    strokePaint.color = Color.rgb(112, 42, 38)
    strokePaint.strokeWidth = 2.4f
    path.reset()
    path.moveTo(0f, yArc)
    path.quadTo(width * 0.5f, yArc + height * 0.08f, width, yArc)
    canvas.drawPath(path, strokePaint)

    for (l in 0..4) {
      val t = 0.16f + l * 0.17f
      val lx = width * t
      val ly = yArc + sin(t * PI.toFloat()) * height * 0.042f + 18f
      val sway = sin(timeSec * 2.2f + l) * 4f
      fillPaint.color = Color.argb(56, 255, 206, 86)
      canvas.drawCircle(lx + sway, ly + 8f, 26f, fillPaint)
      fillPaint.color = if (l % 2 == 0) Color.rgb(224, 54, 58) else Color.rgb(245, 168, 54)
      tempRect.set(lx - 13f + sway, ly - 4f, lx + 13f + sway, ly + 22f)
      canvas.drawOval(tempRect, fillPaint)
      fillPaint.color = Color.rgb(255, 224, 112)
      canvas.drawLine(lx + sway, ly + 22f, lx + sway, ly + 36f, strokePaint)
    }

    // Flowering peach (đào) & apricot (mai) branches framing top corners
    drawBlossomBranch(canvas, -8f, height * 0.06f, 1f, baseDim * 0.28f, Color.rgb(248, 138, 168))
    drawBlossomBranch(canvas, width + 8f, height * 0.08f, -1f, baseDim * 0.28f, Color.rgb(255, 212, 74))

    // Strolling miniature characters in red/gold festive outfits holding red envelopes
    for (i in 0 until charCount) {
      val bob = kotlin.math.abs(sin(charPhase[i])) * 4f
      val bodyColor = if (i % 2 == 0) Color.rgb(208, 48, 56) else Color.rgb(238, 178, 56)
      drawFestiveMiniPerson(
        canvas = canvas,
        x = charX[i],
        y = charY[i] - bob,
        size = baseDim * 0.056f,
        facing = charDir[i],
        coatColor = bodyColor,
        hatColor = Color.rgb(248, 214, 102),
        propKind = 0, // Red envelope
        timeSec = timeSec,
      )
    }

    // Drifting peach & apricot petals
    for (i in 0 until ambientCount) {
      fillPaint.color =
        if (ambType[i] == 0) Color.argb(215, 255, 164, 188)
        else if (ambType[i] == 1) Color.argb(220, 255, 224, 102)
        else Color.argb(175, 255, 244, 214)
      canvas.save()
      canvas.translate(ambX[i], ambY[i])
      canvas.rotate(ambPhase[i] * 50f)
      tempRect.set(-ambSize[i], -ambSize[i] * 0.55f, ambSize[i], ambSize[i] * 0.55f)
      canvas.drawOval(tempRect, fillPaint)
      canvas.restore()
    }
  }

  private fun drawBlossomBranch(
    canvas: Canvas,
    startX: Float,
    startY: Float,
    dir: Float,
    len: Float,
    flowerColor: Int,
  ) {
    strokePaint.color = Color.rgb(92, 56, 44)
    strokePaint.strokeWidth = 6f
    val ex = startX + dir * len
    val ey = startY + len * 0.36f
    canvas.drawLine(startX, startY, ex, ey, strokePaint)
    strokePaint.strokeWidth = 3.5f
    canvas.drawLine(startX + dir * len * 0.45f, startY + len * 0.16f, startX + dir * len * 0.72f, startY - len * 0.05f, strokePaint)
    for (f in 0..7) {
      val t = 0.16f + f * 0.11f
      val fx = startX + dir * len * t + sin(f * 2.1f) * 14f
      val fy = startY + len * 0.36f * t + cos(f * 1.9f) * 14f
      fillPaint.color = flowerColor
      for (p in 0..4) {
        val a = p * (2f * PI.toFloat() / 5f)
        canvas.drawCircle(fx + cos(a) * 6f, fy + sin(a) * 6f, 5.2f, fillPaint)
      }
      fillPaint.color = Color.rgb(255, 244, 186)
      canvas.drawCircle(fx, fy, 3.2f, fillPaint)
    }
  }

  private fun drawMidAutumnScene(canvas: Canvas, width: Float, height: Float, timeSec: Float) {
    val baseDim = minOf(width, height)

    // Twinkling stars
    for (s in 0..24) {
      val sx = width * (((s * 43 + 17) % 100) / 100f)
      val sy = height * (((s * 29 + 7) % 58) / 100f)
      val a = (110 + sin(timeSec * 2.4f + s) * 80f).toInt().coerceIn(30, 210)
      fillPaint.color = Color.argb(a, 255, 248, 224)
      canvas.drawCircle(sx, sy, 1.8f, fillPaint)
    }

    // Radiant golden full moon (Trăng rằm)
    val mx = width * 0.70f
    val my = height * 0.22f
    val mr = baseDim * 0.13f
    fillPaint.color = Color.argb(38, 255, 232, 152)
    canvas.drawCircle(mx, my, mr * 2.2f, fillPaint)
    fillPaint.color = Color.argb(72, 255, 238, 174)
    canvas.drawCircle(mx, my, mr * 1.48f, fillPaint)
    fillPaint.color = Color.rgb(255, 240, 178)
    canvas.drawCircle(mx, my, mr, fillPaint)
    fillPaint.color = Color.argb(36, 228, 184, 102)
    canvas.drawCircle(mx - mr * 0.25f, my - mr * 0.15f, mr * 0.28f, fillPaint)
    canvas.drawCircle(mx + mr * 0.22f, my + mr * 0.25f, mr * 0.22f, fillPaint)

    // Drifting silk twilight clouds
    for (c in 0..2) {
      val cx = ((width * (0.28f * c) + timeSec * (12f + c * 4f)) % (width + 220f)) - 110f
      val cy = height * (0.18f + c * 0.08f)
      fillPaint.color = Color.argb(58, 212, 224, 252)
      tempRect.set(cx - 72f, cy - 16f, cx + 72f, cy + 16f)
      canvas.drawRoundRect(tempRect, 18f, 18f, fillPaint)
    }

    // Quiet moonlit garden hills & lane
    fillPaint.color = Color.rgb(22, 34, 72)
    canvas.drawRect(0f, height * 0.68f, width, height, fillPaint)
    strokePaint.color = Color.argb(72, 255, 224, 148)
    strokePaint.strokeWidth = 2f
    canvas.drawLine(0f, height * 0.68f, width, height * 0.68f, strokePaint)

    // Children strolling carrying glowing star lanterns
    for (i in 0 until charCount) {
      val bob = kotlin.math.abs(sin(charPhase[i])) * 4f
      drawFestiveMiniPerson(
        canvas = canvas,
        x = charX[i],
        y = charY[i] - bob,
        size = baseDim * 0.056f,
        facing = charDir[i],
        coatColor = if (i % 2 == 0) Color.rgb(218, 92, 82) else Color.rgb(74, 148, 174),
        hatColor = Color.rgb(66, 52, 86),
        propKind = 1, // Glowing star lantern
        timeSec = timeSec,
      )
    }

    // Rising ambient sky lanterns
    for (i in 0 until ambientCount / 2) {
      val lx = ambX[i]
      val ly = ambY[i]
      fillPaint.color = Color.argb(46, 255, 198, 92)
      canvas.drawCircle(lx, ly, ambSize[i] * 3.2f, fillPaint)
      fillPaint.color = Color.argb(225, 255, 194, 88)
      tempRect.set(lx - ambSize[i] * 0.9f, ly - ambSize[i] * 1.1f, lx + ambSize[i] * 0.9f, ly + ambSize[i] * 1.1f)
      canvas.drawRoundRect(tempRect, 4f, 4f, fillPaint)
    }
  }

  private fun drawHalloweenScene(canvas: Canvas, width: Float, height: Float, timeSec: Float) {
    val baseDim = minOf(width, height)

    // Pale misty harvest moon
    val mx = width * 0.28f
    val my = height * 0.22f
    val mr = baseDim * 0.115f
    fillPaint.color = Color.argb(42, 232, 224, 255)
    canvas.drawCircle(mx, my, mr * 2.1f, fillPaint)
    fillPaint.color = Color.rgb(246, 240, 224)
    canvas.drawCircle(mx, my, mr, fillPaint)

    // Spooky cobbled ground
    fillPaint.color = Color.rgb(34, 24, 48)
    canvas.drawRect(0f, height * 0.68f, width, height, fillPaint)

    // Glowing smiling jack-o'-lantern pumpkins
    val pumpXs = floatArrayOf(0.18f, 0.52f, 0.84f)
    for (p in pumpXs.indices) {
      val px = width * pumpXs[p]
      val py = height * (0.69f + (p % 2) * 0.05f)
      val pr = baseDim * 0.052f
      val flicker = 0.85f + 0.15f * sin(timeSec * 7f + p * 2f)
      fillPaint.color = Color.argb((48 * flicker).toInt(), 255, 152, 48)
      canvas.drawCircle(px, py, pr * 2.1f, fillPaint)
      fillPaint.color = Color.rgb(238, 124, 42)
      tempRect.set(px - pr * 1.15f, py - pr * 0.85f, px + pr * 1.15f, py + pr * 0.85f)
      canvas.drawOval(tempRect, fillPaint)
      // Stem
      fillPaint.color = Color.rgb(66, 98, 52)
      canvas.drawRect(px - 4f, py - pr * 1.1f, px + 4f, py - pr * 0.72f, fillPaint)
      // Glowing eyes & grin
      fillPaint.color = Color.rgb(255, 224, 96)
      canvas.drawCircle(px - pr * 0.38f, py - pr * 0.12f, pr * 0.16f, fillPaint)
      canvas.drawCircle(px + pr * 0.38f, py - pr * 0.12f, pr * 0.16f, fillPaint)
      canvas.drawArc(RectF(px - pr * 0.48f, py - pr * 0.05f, px + pr * 0.48f, py + pr * 0.48f), 10f, 160f, true, fillPaint)
    }

    // Friendly floating mini ghosts
    for (g in 0..1) {
      val gx = width * (0.34f + g * 0.36f) + sin(timeSec * 1.4f + g * 2.5f) * 32f
      val gy = height * (0.38f + g * 0.11f) + cos(timeSec * 2.1f + g) * 14f
      val gs = baseDim * 0.042f
      fillPaint.color = Color.argb(190, 240, 244, 255)
      canvas.drawCircle(gx, gy, gs, fillPaint)
      canvas.drawRect(gx - gs, gy, gx + gs, gy + gs * 0.85f, fillPaint)
      fillPaint.color = Color.rgb(36, 26, 54)
      canvas.drawCircle(gx - gs * 0.3f, gy - gs * 0.08f, gs * 0.16f, fillPaint)
      canvas.drawCircle(gx + gs * 0.3f, gy - gs * 0.08f, gs * 0.16f, fillPaint)
    }

    // Trick-or-treaters in witch hats
    for (i in 0 until charCount) {
      val bob = kotlin.math.abs(sin(charPhase[i])) * 4f
      drawFestiveMiniPerson(
        canvas = canvas,
        x = charX[i],
        y = charY[i] - bob,
        size = baseDim * 0.056f,
        facing = charDir[i],
        coatColor = if (i % 2 == 0) Color.rgb(72, 46, 108) else Color.rgb(218, 108, 48),
        hatColor = Color.rgb(42, 30, 58),
        propKind = 2, // Candy bucket / witch hat
        timeSec = timeSec,
      )
    }

    // Glowing orange & lime-mint wisps
    for (i in 0 until ambientCount) {
      val isMint = ambType[i] == 0
      fillPaint.color = if (isMint) Color.argb(56, 122, 240, 174) else Color.argb(56, 255, 162, 68)
      canvas.drawCircle(ambX[i], ambY[i], ambSize[i] * 2.2f, fillPaint)
      fillPaint.color = if (isMint) Color.argb(220, 210, 255, 232) else Color.argb(220, 255, 232, 162)
      canvas.drawCircle(ambX[i], ambY[i], ambSize[i] * 0.65f, fillPaint)
    }
  }

  private fun drawSummerBeachScene(canvas: Canvas, width: Float, height: Float, timeSec: Float) {
    val baseDim = minOf(width, height)

    // Rolling scalloped white ocean foam shoreline
    val shoreY = height * 0.62f
    val tide = sin(timeSec * 1.4f) * height * 0.022f
    path.reset()
    path.moveTo(0f, height)
    path.lineTo(0f, shoreY + tide)
    val segs = 14
    for (i in 0..segs) {
      val t = i.toFloat() / segs
      val x = t * width
      val y = shoreY + tide + sin(t * 7f + timeSec * 1.6f) * 14f
      path.lineTo(x, y)
    }
    path.lineTo(width, height)
    path.close()
    fillPaint.color = Color.rgb(246, 222, 166)
    canvas.drawPath(path, fillPaint)

    // Crisp white surf foam edge
    strokePaint.color = Color.argb(220, 255, 255, 255)
    strokePaint.strokeWidth = 9f
    path.reset()
    for (i in 0..segs) {
      val t = i.toFloat() / segs
      val x = t * width
      val y = shoreY + tide + sin(t * 7f + timeSec * 1.6f) * 14f
      if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
    }
    canvas.drawPath(path, strokePaint)

    // Bobbing colorful inflatable swim rings in the turquoise water
    val ringColors = intArrayOf(Color.rgb(255, 118, 122), Color.rgb(255, 212, 74))
    for (r in 0..1) {
      val rx = width * (0.28f + r * 0.44f) + sin(timeSec * 1.1f + r * 2f) * 14f
      val ry = height * (0.32f + r * 0.14f) + cos(timeSec * 1.4f + r) * 8f
      val rad = baseDim * 0.056f
      fillPaint.color = Color.argb(56, 8, 72, 102)
      canvas.drawCircle(rx + 6f, ry + 8f, rad, fillPaint)
      strokePaint.color = ringColors[r]
      strokePaint.strokeWidth = rad * 0.46f
      canvas.drawCircle(rx, ry, rad * 0.72f, strokePaint)
      strokePaint.color = Color.WHITE
      strokePaint.strokeWidth = 3f
      canvas.drawArc(RectF(rx - rad * 0.72f, ry - rad * 0.72f, rx + rad * 0.72f, ry + rad * 0.72f), 200f, 70f, false, strokePaint)
    }

    // Striped pastel beach umbrellas
    val umbXs = floatArrayOf(0.22f, 0.78f)
    for (u in umbXs.indices) {
      val ux = width * umbXs[u]
      val uy = height * (0.78f + (u % 2) * 0.04f)
      val ur = baseDim * 0.11f
      fillPaint.color = Color.argb(55, 146, 108, 62)
      canvas.drawCircle(ux + 10f, uy + 10f, ur * 0.96f, fillPaint)
      val colA = if (u == 0) Color.rgb(245, 96, 98) else Color.rgb(42, 168, 224)
      for (k in 0..7) {
        fillPaint.color = if (k % 2 == 0) colA else Color.WHITE
        canvas.drawArc(RectF(ux - ur, uy - ur, ux + ur, uy + ur), k * 45f, 45f, true, fillPaint)
      }
      fillPaint.color = Color.rgb(255, 224, 112)
      canvas.drawCircle(ux, uy, 6f, fillPaint)
    }

    // Sunlit beachgoers strolling along the shore
    for (i in 0 until charCount) {
      val bob = kotlin.math.abs(sin(charPhase[i])) * 3.5f
      drawFestiveMiniPerson(
        canvas = canvas,
        x = charX[i],
        y = height * 0.67f + (i % 2) * 18f - bob,
        size = baseDim * 0.052f,
        facing = charDir[i],
        coatColor = if (i % 2 == 0) Color.rgb(52, 188, 212) else Color.rgb(255, 134, 98),
        hatColor = Color.rgb(242, 206, 126),
        propKind = 3, // Sun hat
        timeSec = timeSec,
      )
    }

    // Sparkling sunlit water glints
    for (i in 0 until ambientCount / 2) {
      if (ambY[i] < shoreY) {
        val a = (110 + sin(timeSec * 3.5f + i) * 90f).toInt().coerceIn(25, 210)
        fillPaint.color = Color.argb(a, 255, 255, 255)
        canvas.drawCircle(ambX[i], ambY[i], ambSize[i] * 0.65f, fillPaint)
      }
    }
  }

  private fun drawFestiveMiniPerson(
    canvas: Canvas,
    x: Float,
    y: Float,
    size: Float,
    facing: Float,
    coatColor: Int,
    hatColor: Int,
    propKind: Int,
    timeSec: Float,
  ) {
    // Ground shadow
    fillPaint.color = Color.argb(66, 20, 26, 40)
    tempRect.set(x - size * 0.4f, y + size * 0.25f, x + size * 0.45f, y + size * 0.46f)
    canvas.drawOval(tempRect, fillPaint)

    canvas.save()
    canvas.translate(x, y)
    canvas.scale(facing, 1f)

    // Torso
    fillPaint.color = coatColor
    tempRect.set(-size * 0.26f, -size * 0.20f, size * 0.26f, size * 0.24f)
    canvas.drawRoundRect(tempRect, size * 0.16f, size * 0.16f, fillPaint)

    // Head
    val headY = -size * 0.36f
    val headR = size * 0.22f
    fillPaint.color = Color.rgb(246, 210, 184)
    canvas.drawCircle(0f, headY, headR, fillPaint)
    fillPaint.color = Color.rgb(36, 30, 36)
    canvas.drawCircle(headR * 0.42f, headY + headR * 0.04f, (headR * 0.11f).coerceAtLeast(1.4f), fillPaint)

    // Event-specific hat & handheld prop
    when (propKind) {
      0 -> { // Tết red envelope
        fillPaint.color = Color.rgb(228, 48, 54)
        canvas.drawRect(size * 0.22f, -size * 0.08f, size * 0.42f, size * 0.14f, fillPaint)
        fillPaint.color = Color.rgb(255, 216, 86)
        canvas.drawCircle(size * 0.32f, size * 0.02f, size * 0.05f, fillPaint)
      }
      1 -> { // Trung thu glowing star lantern
        val lx = size * 0.48f
        val ly = -size * 0.10f + sin(timeSec * 3f) * 3f
        fillPaint.color = Color.argb(66, 255, 206, 86)
        canvas.drawCircle(lx, ly, size * 0.34f, fillPaint)
        fillPaint.color = Color.rgb(255, 198, 74)
        canvas.drawCircle(lx, ly, size * 0.14f, fillPaint)
      }
      2 -> { // Halloween pointed witch hat
        fillPaint.color = hatColor
        path.reset()
        path.moveTo(-headR * 1.4f, headY - headR * 0.4f)
        path.lineTo(headR * 1.4f, headY - headR * 0.4f)
        path.lineTo(0f, headY - headR * 1.95f)
        path.close()
        canvas.drawPath(path, fillPaint)
      }
      3 -> { // Summer wide sun hat
        fillPaint.color = hatColor
        tempRect.set(-headR * 1.5f, headY - headR * 0.85f, headR * 1.5f, headY - headR * 0.35f)
        canvas.drawOval(tempRect, fillPaint)
      }
    }

    canvas.restore()
  }

  private fun drawBurstLayer(canvas: Canvas) {
    for (i in 0 until maxBursts) {
      val age = bAge[i]
      val maxA = bMaxAge[i]
      if (age >= maxA) continue
      val life = (1f - age / maxA).coerceIn(0f, 1f)
      val c = bColor[i]
      val r = Color.red(c)
      val g = Color.green(c)
      val b = Color.blue(c)
      when (bKind[i]) {
        0 -> {
          fillPaint.color = Color.argb((life * 235).toInt(), r, g, b)
          canvas.drawCircle(bX[i], bY[i], bR[i] * (0.4f + life * 0.7f), fillPaint)
        }
        1 -> {
          fillPaint.color = Color.argb((life * 60).toInt(), r, g, b)
          canvas.drawCircle(bX[i], bY[i], bR[i] * 2.1f, fillPaint)
          fillPaint.color = Color.argb((life * 225).toInt(), r, g, b)
          tempRect.set(bX[i] - bR[i] * 0.55f, bY[i] - bR[i] * 0.7f, bX[i] + bR[i] * 0.55f, bY[i] + bR[i] * 0.7f)
          canvas.drawRoundRect(tempRect, 5f, 5f, fillPaint)
        }
        2 -> {
          strokePaint.color = Color.argb((life * 210).toInt(), r, g, b)
          strokePaint.strokeWidth = 2.6f * life + 0.8f
          canvas.drawCircle(bX[i], bY[i], bR[i], strokePaint)
        }
      }
    }
  }
}
