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
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin

internal class RainyStrollRenderer {
  private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
  private val strokePaint =
    Paint(Paint.ANTI_ALIAS_FLAG).apply {
      style = Paint.Style.STROKE
      strokeCap = Paint.Cap.ROUND
      strokeJoin = Paint.Join.ROUND
    }
  private val path = Path()
  private val tempRect = RectF()
  private val lampRatioXs = floatArrayOf(0.22f, 0.78f)

  // Cached screen-size shaders
  private var cachedW = -1f
  private var cachedH = -1f
  private var cachedSkyShader: LinearGradient? = null
  private var cachedMoonShader: RadialGradient? = null
  private var cachedBoulevardShader: LinearGradient? = null
  private var cachedWaterSheenShader: LinearGradient? = null

  // Pre-allocated 3D lantern projection buffers (zero per-frame allocations)
  private val topX = FloatArray(6)
  private val topY = FloatArray(6)
  private val topZ = FloatArray(6)
  private val botX = FloatArray(6)
  private val botY = FloatArray(6)
  private val botZ = FloatArray(6)
  private val faceOrder = intArrayOf(0, 1, 2, 3, 4, 5)
  private val faceAvgZ = FloatArray(6)

  fun drawScene(
    canvas: Canvas,
    width: Float,
    height: Float,
    timeSec: Float,
    palette: ColorPalettePreset,
    ripples: List<WaterRipple>,
    walkers: List<WalkerPerson>,
  ) {
    val horizonY = height * 0.66f
    val primary = palette.primaryHex.toInt()
    val secondary = palette.secondaryHex.toInt()
    val accent = palette.accentHex.toInt()
    val moonX = width * 0.78f
    val moonY = height * 0.17f
    val moonR = minOf(width, height) * 0.082f
    val groundH = height - horizonY

    if (cachedW != width || cachedH != height || cachedSkyShader == null) {
      cachedW = width
      cachedH = height
      cachedSkyShader =
        LinearGradient(
          0f,
          0f,
          0f,
          horizonY + 24f,
          intArrayOf(
            Color.rgb(24, 58, 118),
            Color.rgb(48, 102, 168),
            Color.rgb(122, 158, 198),
            Color.rgb(214, 174, 148),
          ),
          floatArrayOf(0f, 0.45f, 0.80f, 1f),
          Shader.TileMode.CLAMP,
        )
      cachedMoonShader =
        RadialGradient(
          moonX,
          moonY,
          moonR * 2.8f,
          Color.argb(95, 224, 244, 255),
          Color.TRANSPARENT,
          Shader.TileMode.CLAMP,
        )
      cachedBoulevardShader =
        LinearGradient(
          0f,
          horizonY,
          0f,
          height,
          Color.rgb(34, 62, 92),
          Color.rgb(16, 36, 58),
          Shader.TileMode.CLAMP,
        )
      cachedWaterSheenShader =
        LinearGradient(
          0f,
          horizonY - 12f,
          0f,
          horizonY + groundH * 0.25f,
          intArrayOf(
            Color.TRANSPARENT,
            Color.argb(72, 68, 168, 228),
            Color.TRANSPARENT,
          ),
          floatArrayOf(0f, 0.45f, 1f),
          Shader.TileMode.CLAMP,
        )
    }

    // 1. Luminous twilight cobalt-to-sunset-amber sky
    fillPaint.alpha = 255
    fillPaint.shader = cachedSkyShader
    canvas.drawRect(0f, 0f, width, horizonY + 24f, fillPaint)
    fillPaint.shader = null

    // High-altitude dusk stars
    for (i in 0..16) {
      val sx = width * (((i * 67 + 13) % 100) / 100f)
      val sy = horizonY * (((i * 37 + 9) % 45) / 100f)
      val alpha = (85 + sin(timeSec * 2f + i) * 55f).toInt().coerceIn(25, 150)
      fillPaint.color = Color.argb(alpha, 232, 245, 255)
      canvas.drawCircle(sx, sy, 1.5f, fillPaint)
    }

    // Soft glowing crescent moon in twilight blue sky
    fillPaint.alpha = 255
    fillPaint.shader = cachedMoonShader
    canvas.drawCircle(moonX, moonY, moonR * 2.8f, fillPaint)
    fillPaint.shader = null
    fillPaint.color = Color.rgb(248, 252, 255)
    canvas.drawCircle(moonX, moonY, moonR * 0.42f, fillPaint)

    // 2. Depth-layered evening skyline
    drawDepthSkyline(canvas, width, height, horizonY, primary, secondary)

    // 3. Riverside promenade & ocean-blue water reflection pools
    drawPerspectiveBoulevard(canvas, width, height, horizonY, timeSec, primary, secondary)

    // 4. Volumetric glowing streetlamps
    val lamp0X = width * lampRatioXs[0]
    val lamp1X = width * lampRatioXs[1]
    drawStreetLamp3D(canvas, lamp0X, horizonY, height, timeSec, accent)
    drawStreetLamp3D(canvas, lamp1X, horizonY, height, timeSec, accent)

    // 5. Organic perspective water ripples on wet stone / puddles
    for (ripple in ripples) {
      val ry = ripple.y.coerceAtLeast(horizonY + 12f)
      val depthRatio = ((ry - horizonY) / (height - horizonY)).coerceIn(0.25f, 1.2f)
      val scaledRipple =
        ripple.copy(
          y = ry,
          radius = ripple.radius * (0.55f + depthRatio * 0.55f),
          strokeWidth = ripple.strokeWidth * (0.65f + depthRatio * 0.45f),
        )
      val crest = if (ripple.isFootstepRipple) Color.rgb(198, 240, 255) else blendColor(Color.rgb(175, 232, 255), secondary, 0.3f)
      WaterSurfaceDrawer.drawOrganicWaterRipple(
        canvas = canvas,
        ripple = scaledRipple,
        timeSec = timeSec,
        crestColor = crest,
        strokePaint = strokePaint,
        fillPaint = fillPaint,
        path = path,
        perspectiveYScale = 0.34f,
      )
    }

    // 6. Draw depth-sorted walkers (pre-sorted in LivingWorldRenderer.ensurePopulated)
    val basePersonH = minOf(width, height) * 0.27f

    for (w in walkers) {
      val depthScale = (1.12f / w.zDepth).coerceIn(0.68f, 1.28f)
      val groundY = horizonY + (height - horizonY) * ((w.yRatio - 0.65f) * 2.4f).coerceIn(0.18f, 0.86f)
      val personH = basePersonH * w.scale * depthScale

      val nearestLampX = if (kotlin.math.abs(w.x - lamp0X) < kotlin.math.abs(w.x - lamp1X)) lamp0X else lamp1X
      val lightDir = if (nearestLampX >= w.x) 1f else -1f

      drawWalkerReflection(canvas, w.x, groundY, personH, w.walkPhase, w.direction, w.coatColor, timeSec)
      drawDetailedWalker25D(
        canvas = canvas,
        x = w.x,
        groundY = groundY,
        personH = personH,
        phase = w.walkPhase,
        dir = w.direction,
        lightDir = lightDir,
        zDepth = w.zDepth,
        walker = w,
        timeSec = timeSec,
      )
    }
  }

  private fun drawDepthSkyline(
    canvas: Canvas,
    width: Float,
    height: Float,
    horizonY: Float,
    primary: Int,
    secondary: Int,
  ) {
    fillPaint.color = Color.argb(150, 34, 60, 96)
    val farCount = 11
    val fw = width / farCount
    for (i in 0 until farCount) {
      val bh = height * (0.12f + ((i * 29 + 7) % 17) * 0.011f)
      canvas.drawRect(i * fw + 1f, horizonY - bh, (i + 1) * fw - 1f, horizonY, fillPaint)
    }

    val midCount = 7
    val mw = width / midCount
    for (i in 0 until midCount) {
      val left = i * mw + 4f
      val right = (i + 1) * mw - 4f
      val bh = height * (0.09f + ((i * 41) % 13) * 0.010f)
      val top = horizonY - bh
      fillPaint.color = Color.argb(215, 22, 40, 66)
      canvas.drawRect(left, top, right, horizonY, fillPaint)

      val winColor = if (i % 2 == 0) Color.rgb(255, 212, 134) else secondary
      fillPaint.color = Color.argb(120, Color.red(winColor), Color.green(winColor), Color.blue(winColor))
      val cols = 3
      val rows = 4
      val cellW = (right - left) / (cols + 1)
      val cellH = bh / (rows + 1)
      for (r in 1..rows) {
        for (c in 1..cols) {
          if ((i + r * 3 + c * 5) % 4 == 0) {
            val wx = left + c * cellW - 3f
            val wy = top + r * cellH - 3f
            canvas.drawRect(wx, wy, wx + 5f, wy + 7f, fillPaint)
          }
        }
      }
    }
  }

  private fun drawPerspectiveBoulevard(
    canvas: Canvas,
    width: Float,
    height: Float,
    horizonY: Float,
    timeSec: Float,
    primary: Int,
    secondary: Int,
  ) {
    val groundH = height - horizonY

    // Wet slate-blue stone promenade (cached shader)
    fillPaint.alpha = 255
    fillPaint.shader = cachedBoulevardShader
    canvas.drawRect(0f, horizonY, width, height, fillPaint)
    fillPaint.shader = null

    val curbY = horizonY + groundH * 0.14f
    fillPaint.color = Color.argb(185, 44, 76, 108)
    canvas.drawRect(0f, horizonY, width, curbY, fillPaint)
    strokePaint.color = Color.argb(95, 165, 224, 255)
    strokePaint.strokeWidth = 2.2f
    canvas.drawLine(0f, curbY, width, curbY, strokePaint)

    for (step in 1..6) {
      val t = step / 6f
      val y = curbY + (height - curbY) * (t * t)
      strokePaint.color = Color.argb((18 + step * 4).coerceAtMost(42), 185, 224, 250)
      strokePaint.strokeWidth = 1.0f + t
      canvas.drawLine(0f, y, width, y, strokePaint)
    }

    // Ocean-blue reflective water sheen along promenade edge (cached shader)
    fillPaint.alpha = 255
    fillPaint.shader = cachedWaterSheenShader
    canvas.drawRect(0f, horizonY - 12f, width, horizonY + groundH * 0.25f, fillPaint)
    fillPaint.shader = null

    // Ocean-blue wet stone mirror puddles (zero-alloc layered ovals)
    for (p in 0..3) {
      val px = width * (0.16f + p * 0.23f) + sin(timeSec * 0.4f + p) * 8f
      val py = curbY + (height - curbY) * (0.28f + (p % 2) * 0.34f)
      val rx = width * (0.12f + (p % 2) * 0.05f)
      val ry = rx * 0.21f
      fillPaint.color = Color.argb(32, 58, 168, 232)
      tempRect.set(px - rx, py - ry, px + rx, py + ry)
      canvas.drawOval(tempRect, fillPaint)
      fillPaint.color = Color.argb(46, 86, 186, 245)
      tempRect.set(px - rx * 0.58f, py - ry * 0.58f, px + rx * 0.58f, py + ry * 0.58f)
      canvas.drawOval(tempRect, fillPaint)
    }
  }

  private fun drawStreetLamp3D(
    canvas: Canvas,
    lx: Float,
    horizonY: Float,
    height: Float,
    timeSec: Float,
    accent: Int,
  ) {
    val lampTopY = horizonY - height * 0.24f

    strokePaint.color = Color.rgb(32, 46, 62)
    strokePaint.strokeWidth = 7f
    canvas.drawLine(lx, horizonY + 4f, lx, lampTopY, strokePaint)
    strokePaint.color = Color.argb(120, 255, 224, 168)
    strokePaint.strokeWidth = 2f
    canvas.drawLine(lx + 1.8f, horizonY, lx + 1.8f, lampTopY, strokePaint)

    path.reset()
    path.moveTo(lx - 6f, lampTopY + 4f)
    path.lineTo(lx + 6f, lampTopY + 4f)
    path.lineTo(lx + height * 0.14f, horizonY + height * 0.14f)
    path.lineTo(lx - height * 0.14f, horizonY + height * 0.14f)
    path.close()
    fillPaint.color = Color.argb(30, 255, 224, 152)
    canvas.drawPath(path, fillPaint)

    val haloR = height * 0.11f
    fillPaint.color = Color.argb(38, 255, 226, 156)
    canvas.drawCircle(lx, lampTopY, haloR, fillPaint)
    fillPaint.color = Color.argb(85, 255, 226, 156)
    canvas.drawCircle(lx, lampTopY, haloR * 0.52f, fillPaint)

    fillPaint.color = Color.rgb(255, 240, 198)
    canvas.drawCircle(lx, lampTopY, 6.5f, fillPaint)

    for (r in 0..6) {
      val ry = horizonY + 14f + r * 20f
      val rw = 12f + r * 9.5f + sin(timeSec * 3.2f + r * 0.9f) * 6f
      fillPaint.color = Color.argb((84 - r * 10).coerceAtLeast(12), 255, 220, 148)
      tempRect.set(lx - rw, ry, lx + rw, ry + 5f)
      canvas.drawRoundRect(tempRect, 4f, 4f, fillPaint)
    }

    fillPaint.color = Color.argb(150, Color.red(accent), Color.green(accent), Color.blue(accent))
    tempRect.set(lx - 11f, lampTopY - 9f, lx + 11f, lampTopY - 2f)
    canvas.drawOval(tempRect, fillPaint)
  }

  private fun drawWalkerReflection(
    canvas: Canvas,
    x: Float,
    groundY: Float,
    personH: Float,
    phase: Float,
    dir: Float,
    coatColor: Int,
    timeSec: Float,
  ) {
    val sway = sin(timeSec * 4f + x * 0.02f) * 3f
    fillPaint.color = Color.argb(56, Color.red(coatColor), Color.green(coatColor), Color.blue(coatColor))
    val stride = sin(phase) * personH * 0.14f * dir
    tempRect.set(x - personH * 0.12f + sway, groundY + 2f, x + personH * 0.12f + sway, groundY + personH * 0.34f)
    canvas.drawOval(tempRect, fillPaint)
    fillPaint.color = Color.argb(38, Color.red(coatColor), Color.green(coatColor), Color.blue(coatColor))
    tempRect.set(x + stride - personH * 0.06f, groundY + 2f, x + stride + personH * 0.06f, groundY + personH * 0.42f)
    canvas.drawOval(tempRect, fillPaint)
  }

  /**
   * Sculpted 2.5D stylized human character using anatomical tapered limb polygons,
   * 3/4 face/head profile with layered hair, structured lapel coat, and a 3D-projected lantern.
   */
  private fun drawDetailedWalker25D(
    canvas: Canvas,
    x: Float,
    groundY: Float,
    personH: Float,
    phase: Float,
    dir: Float,
    lightDir: Float,
    zDepth: Float,
    walker: WalkerPerson,
    timeSec: Float,
  ) {
    val bob = kotlin.math.abs(sin(phase)) * personH * 0.026f
    val lean = dir * personH * 0.028f

    val hipX = x + lean * 0.40f
    val hipY = groundY - personH * 0.46f - bob
    val waistX = x + lean * 0.62f
    val waistY = groundY - personH * 0.57f - bob
    val chestX = x + lean * 0.80f
    val chestY = groundY - personH * 0.72f - bob
    val shoulderX = x + lean * 0.90f
    val shoulderY = groundY - personH * 0.785f - bob
    val neckX = shoulderX + dir * personH * 0.015f
    val neckY = groundY - personH * 0.835f - bob
    val headX = neckX + dir * personH * 0.024f
    val headY = groundY - personH * 0.910f - bob

    // Soft contact shadow on wet stone
    fillPaint.color = Color.argb(120, 4, 14, 28)
    canvas.drawOval(RectF(x - personH * 0.22f, groundY - 5f, x + personH * 0.22f, groundY + 7f), fillPaint)

    val depthFade = (1f - (zDepth - 0.85f) * 0.16f).coerceIn(0.75f, 1f)
    val coatBase = shadeColor(walker.coatColor, 1.08f * depthFade)
    val coatShadow = shadeColor(walker.coatColor, 0.64f * depthFade)
    val coatHighlight = blendColor(coatBase, Color.rgb(255, 228, 175), 0.36f)
    val pantsNear = shadeColor(Color.rgb(44, 64, 94), depthFade)
    val pantsFar = shadeColor(Color.rgb(30, 44, 68), depthFade)
    val skinTone = shadeColor(Color.rgb(236, 194, 168), depthFade)
    val skinShadow = shadeColor(Color.rgb(198, 148, 124), depthFade)

    // 1. Far Leg (anatomically tapered thigh & calf + styled shoe)
    drawSculptedLeg(
      canvas = canvas,
      hipX = hipX - dir * personH * 0.020f,
      hipY = hipY,
      groundY = groundY,
      personH = personH,
      phase = phase + PI.toFloat(),
      dir = dir,
      trouserColor = pantsFar,
      bootColor = Color.rgb(24, 30, 40),
    )

    // 2. Far Arm (tapered sleeve + forearm + hand)
    drawSculptedArm(
      canvas = canvas,
      shoulderX = shoulderX - dir * personH * 0.030f,
      shoulderY = shoulderY + personH * 0.022f,
      personH = personH,
      swingPhase = phase,
      dir = dir,
      holdsLantern = false,
      sleeveColor = coatShadow,
      handColor = skinShadow,
    )

    // 3. Flowing Scarf Tail behind shoulders
    drawFlowingScarf(canvas, neckX, neckY, personH, phase, dir, walker.scarfColor, depthFade)

    // 4. Sculpted Torso, Inner Sweater & 3D Coat with Lapels
    val isLongCoat = walker.styleVariant % 2 == 0
    val hemY = groundY - personH * (if (isLongCoat) 0.27f else 0.41f) - bob * 0.6f
    val coatSwing = -sin(phase) * personH * 0.038f - dir * personH * 0.055f
    val shoulderHalf = personH * 0.098f
    val waistHalf = personH * 0.068f
    val hemHalf = personH * (if (isLongCoat) 0.135f else 0.095f)

    // Inner knit shirt / turtleneck core at chest
    path.reset()
    path.moveTo(neckX - personH * 0.045f, shoulderY)
    path.lineTo(neckX + personH * 0.045f, shoulderY)
    path.lineTo(chestX + personH * 0.032f, chestY + personH * 0.04f)
    path.lineTo(chestX - personH * 0.032f, chestY + personH * 0.04f)
    path.close()
    fillPaint.color = shadeColor(Color.rgb(232, 238, 244), depthFade)
    canvas.drawPath(path, fillPaint)

    // Main sculpted coat silhouette
    path.reset()
    path.moveTo(shoulderX - shoulderHalf, shoulderY + personH * 0.015f)
    path.quadTo(shoulderX, shoulderY - personH * 0.025f, shoulderX + shoulderHalf, shoulderY + personH * 0.015f)
    path.cubicTo(
      waistX + waistHalf * 1.1f, waistY,
      x + hemHalf + coatSwing * 0.35f, (waistY + hemY) * 0.52f,
      x + hemHalf + coatSwing * 0.45f, hemY,
    )
    path.quadTo(x + coatSwing * 0.5f, hemY + personH * 0.022f, x - hemHalf + coatSwing, hemY)
    path.cubicTo(
      x - hemHalf + coatSwing * 0.7f, (waistY + hemY) * 0.52f,
      waistX - waistHalf * 1.1f, waistY,
      shoulderX - shoulderHalf, shoulderY + personH * 0.015f,
    )
    path.close()

    fillPaint.color = coatBase
    canvas.drawPath(path, fillPaint)

    // Subtle coat shading band on shadow side (zero-alloc)
    fillPaint.color = Color.argb(72, Color.red(coatShadow), Color.green(coatShadow), Color.blue(coatShadow))
    canvas.drawPath(path, fillPaint)

    // Coat rim highlight & lapel V-line
    strokePaint.color = Color.argb(125, 255, 236, 198)
    strokePaint.strokeWidth = (personH * 0.010f).coerceAtLeast(1.3f)
    canvas.drawPath(path, strokePaint)

    // Lapel fold facing direction
    fillPaint.color = coatHighlight
    path.reset()
    path.moveTo(neckX + dir * personH * 0.015f, shoulderY + personH * 0.01f)
    path.lineTo(chestX + dir * personH * 0.055f, chestY)
    path.lineTo(chestX + dir * personH * 0.015f, chestY + personH * 0.045f)
    path.close()
    canvas.drawPath(path, fillPaint)

    // Waist belt + buckle accent
    strokePaint.color = Color.rgb(28, 34, 42)
    strokePaint.strokeWidth = (personH * 0.020f).coerceAtLeast(2.2f)
    canvas.drawLine(waistX - waistHalf, waistY, waistX + waistHalf, waistY, strokePaint)
    fillPaint.color = Color.rgb(235, 198, 120)
    canvas.drawRect(
      waistX + dir * personH * 0.012f - 3f,
      waistY - 3f,
      waistX + dir * personH * 0.012f + 4f,
      waistY + 3f,
      fillPaint,
    )

    // 5. Near Leg (overlapping front trouser & boot)
    drawSculptedLeg(
      canvas = canvas,
      hipX = hipX + dir * personH * 0.018f,
      hipY = hipY,
      groundY = groundY,
      personH = personH,
      phase = phase,
      dir = dir,
      trouserColor = pantsNear,
      bootColor = Color.rgb(36, 44, 58),
    )

    // 6. Neck + 3/4 Profile Head + Facial Contour + Sculpted Hair
    drawHeadAndHair(
      canvas = canvas,
      shoulderX = shoulderX,
      shoulderY = shoulderY,
      neckX = neckX,
      neckY = neckY,
      headX = headX,
      headY = headY,
      personH = personH,
      dir = dir,
      lightDir = lightDir,
      skinTone = skinTone,
      skinShadow = skinShadow,
      scarfColor = shadeColor(walker.scarfColor, depthFade),
      styleVariant = walker.styleVariant,
      phase = phase,
    )

    // 7. Near Arm (+ True 3D-Projected Swinging Hand Lantern on foreground walkers!)
    val holdsLantern = walker.styleVariant % 2 == 0
    val handPoint =
      drawSculptedArm(
        canvas = canvas,
        shoulderX = shoulderX + dir * personH * 0.018f,
        shoulderY = shoulderY + personH * 0.022f,
        personH = personH,
        swingPhase = phase + PI.toFloat(),
        dir = dir,
        holdsLantern = holdsLantern,
        sleeveColor = coatBase,
        handColor = skinTone,
      )

    if (holdsLantern) {
      drawProjectedLantern3D(
        canvas = canvas,
        handX = handPoint.first,
        handY = handPoint.second,
        personH = personH,
        phase = phase,
        timeSec = timeSec,
        lanternColor = walker.lanternColor,
      )
    }
  }

  private fun drawHeadAndHair(
    canvas: Canvas,
    shoulderX: Float,
    shoulderY: Float,
    neckX: Float,
    neckY: Float,
    headX: Float,
    headY: Float,
    personH: Float,
    dir: Float,
    lightDir: Float,
    skinTone: Int,
    skinShadow: Int,
    scarfColor: Int,
    styleVariant: Int,
    phase: Float,
  ) {
    // Neck column
    val neckW = personH * 0.024f
    fillPaint.color = skinShadow
    canvas.drawRoundRect(
      RectF(neckX - neckW, headY + personH * 0.02f, neckX + neckW, shoulderY + personH * 0.02f),
      neckW,
      neckW,
      fillPaint,
    )

    // Scarf wrap around collar
    fillPaint.color = scarfColor
    canvas.drawRoundRect(
      RectF(
        neckX - personH * 0.056f,
        neckY - personH * 0.022f,
        neckX + personH * 0.056f,
        neckY + personH * 0.030f,
      ),
      10f,
      10f,
      fillPaint,
    )

    val headR = personH * 0.068f
    val hairCol =
      when (styleVariant % 4) {
        0 -> Color.rgb(34, 28, 36)
        1 -> Color.rgb(72, 44, 34)
        2 -> Color.rgb(42, 34, 48)
        else -> Color.rgb(28, 32, 42)
      }

    // Back hair / flowing ponytail for even variants
    if (styleVariant % 2 == 0) {
      val hairSway = sin(phase * 1.1f) * headR * 0.25f
      fillPaint.color = hairCol
      path.reset()
      path.moveTo(headX - dir * headR * 0.55f, headY - headR * 0.45f)
      path.cubicTo(
        headX - dir * headR * 1.45f,
        headY - headR * 0.10f,
        headX - dir * headR * 1.55f + hairSway,
        headY + headR * 0.95f,
        headX - dir * headR * 0.72f + hairSway,
        headY + headR * 1.38f,
      )
      path.quadTo(
        headX - dir * headR * 0.35f,
        headY + headR * 0.65f,
        headX - dir * headR * 0.25f,
        headY + headR * 0.10f,
      )
      path.close()
      canvas.drawPath(path, fillPaint)
    }

    // Sculpted 3/4 head silhouette with chin & subtle nose bridge
    canvas.save()
    canvas.translate(headX, headY)
    canvas.scale(dir, 1f)

    path.reset()
    path.moveTo(0f, -headR * 1.04f) // crown
    path.cubicTo(headR * 0.76f, -headR * 1.02f, headR * 0.92f, -headR * 0.32f, headR * 0.88f, -headR * 0.05f) // brow
    path.lineTo(headR * 1.02f, headR * 0.18f) // nose tip
    path.lineTo(headR * 0.84f, headR * 0.30f) // under nose
    path.quadTo(headR * 0.82f, headR * 0.74f, headR * 0.38f, headR * 0.98f) // chin
    path.quadTo(-headR * 0.55f, headR * 0.96f, -headR * 0.78f, headR * 0.15f) // jaw & back
    path.cubicTo(-headR * 0.88f, -headR * 0.55f, -headR * 0.52f, -headR * 1.05f, 0f, -headR * 1.04f)
    path.close()

    fillPaint.color = skinTone
    canvas.drawPath(path, fillPaint)
    fillPaint.color = Color.argb(70, Color.red(skinShadow), Color.green(skinShadow), Color.blue(skinShadow))
    canvas.drawCircle(-headR * 0.25f * (lightDir * dir), headR * 0.22f, headR * 0.55f, fillPaint)

    // Crisp eye + brow detail so face clearly reads as human!
    fillPaint.color = Color.rgb(34, 30, 38)
    canvas.drawOval(RectF(headR * 0.42f, -headR * 0.12f, headR * 0.62f, headR * 0.04f), fillPaint)
    strokePaint.color = hairCol
    strokePaint.strokeWidth = (headR * 0.10f).coerceAtLeast(1.2f)
    canvas.drawLine(headR * 0.36f, -headR * 0.22f, headR * 0.66f, -headR * 0.24f, strokePaint)

    // Soft cheek blush
    fillPaint.color = Color.argb(65, 232, 118, 122)
    canvas.drawCircle(headR * 0.34f, headR * 0.26f, headR * 0.18f, fillPaint)

    // Sculpted hair crown & bangs framing the forehead
    fillPaint.color = hairCol
    path.reset()
    path.moveTo(headR * 0.92f, -headR * 0.24f)
    path.quadTo(headR * 0.98f, -headR * 0.95f, headR * 0.10f, -headR * 1.15f)
    path.cubicTo(-headR * 0.78f, -headR * 1.15f, -headR * 1.00f, -headR * 0.35f, -headR * 0.80f, headR * 0.38f)
    path.lineTo(-headR * 0.34f, headR * 0.26f)
    path.quadTo(-headR * 0.16f, -headR * 0.24f, headR * 0.18f, -headR * 0.38f)
    path.quadTo(headR * 0.56f, -headR * 0.48f, headR * 0.92f, -headR * 0.24f)
    path.close()
    canvas.drawPath(path, fillPaint)

    // Hair highlight rim
    strokePaint.color = Color.argb(95, 198, 224, 255)
    strokePaint.strokeWidth = (headR * 0.08f).coerceAtLeast(1.2f)
    canvas.drawArc(
      RectF(-headR * 0.84f, -headR * 1.12f, headR * 0.86f, headR * 0.4f),
      -155f,
      110f,
      false,
      strokePaint,
    )

    canvas.restore()
  }

  private fun drawSculptedLeg(
    canvas: Canvas,
    hipX: Float,
    hipY: Float,
    groundY: Float,
    personH: Float,
    phase: Float,
    dir: Float,
    trouserColor: Int,
    bootColor: Int,
  ) {
    val legLen = groundY - hipY
    val thighLen = legLen * 0.52f
    val shinLen = legLen * 0.48f

    val swing = sin(phase) * 0.48f * dir
    val kneeBend = (cos(phase).coerceAtLeast(0f)) * 0.58f
    val thighAngle = (PI.toFloat() / 2f) - swing
    val kneeX = hipX + cos(thighAngle) * thighLen
    val kneeY = hipY + sin(thighAngle) * thighLen

    val shinAngle = thighAngle + dir * kneeBend
    val ankleX = kneeX + cos(shinAngle) * shinLen
    val ankleY = (kneeY + sin(shinAngle) * shinLen).coerceAtMost(groundY - personH * 0.025f)

    // Thigh tapered polygon
    drawTaperedLimbSegment(
      canvas = canvas,
      x0 = hipX,
      y0 = hipY,
      x1 = kneeX,
      y1 = kneeY,
      r0 = personH * 0.044f,
      r1 = personH * 0.032f,
      color = trouserColor,
    )
    // Shin/Calf tapered polygon
    drawTaperedLimbSegment(
      canvas = canvas,
      x0 = kneeX,
      y0 = kneeY,
      x1 = ankleX,
      y1 = ankleY,
      r0 = personH * 0.032f,
      r1 = personH * 0.024f,
      color = trouserColor,
    )

    // Styled boot/shoe with toe cap & light sole
    canvas.save()
    canvas.translate(ankleX, ankleY)
    canvas.scale(dir, 1f)
    val shoeLen = personH * 0.095f
    val shoeH = personH * 0.036f

    path.reset()
    path.moveTo(-shoeLen * 0.25f, -shoeH * 0.45f)
    path.lineTo(shoeLen * 0.24f, -shoeH * 0.45f)
    path.quadTo(shoeLen * 0.78f, -shoeH * 0.15f, shoeLen * 0.74f, shoeH * 0.45f)
    path.lineTo(-shoeLen * 0.26f, shoeH * 0.45f)
    path.close()
    fillPaint.color = bootColor
    canvas.drawPath(path, fillPaint)

    // Crisp light sole strip
    fillPaint.color = Color.rgb(186, 198, 214)
    canvas.drawRoundRect(
      RectF(-shoeLen * 0.26f, shoeH * 0.36f, shoeLen * 0.74f, shoeH * 0.62f),
      3f,
      3f,
      fillPaint,
    )
    canvas.restore()
  }

  private fun drawSculptedArm(
    canvas: Canvas,
    shoulderX: Float,
    shoulderY: Float,
    personH: Float,
    swingPhase: Float,
    dir: Float,
    holdsLantern: Boolean,
    sleeveColor: Int,
    handColor: Int,
  ): Pair<Float, Float> {
    val upperLen = personH * 0.165f
    val foreLen = personH * 0.155f

    val elbowX: Float
    val elbowY: Float
    val handX: Float
    val handY: Float

    if (holdsLantern) {
      elbowX = shoulderX + dir * upperLen * 0.48f
      elbowY = shoulderY + upperLen * 0.84f
      handX = elbowX + dir * foreLen * 0.88f
      handY = elbowY - foreLen * 0.20f
    } else {
      val swing = sin(swingPhase) * 0.44f * dir
      val upperAngle = (PI.toFloat() / 2f) - swing
      elbowX = shoulderX + cos(upperAngle) * upperLen
      elbowY = shoulderY + sin(upperAngle) * upperLen
      val foreAngle = upperAngle - dir * 0.22f
      handX = elbowX + cos(foreAngle) * foreLen
      handY = elbowY + sin(foreAngle) * foreLen
    }

    drawTaperedLimbSegment(
      canvas = canvas,
      x0 = shoulderX,
      y0 = shoulderY,
      x1 = elbowX,
      y1 = elbowY,
      r0 = personH * 0.032f,
      r1 = personH * 0.025f,
      color = sleeveColor,
    )
    drawTaperedLimbSegment(
      canvas = canvas,
      x0 = elbowX,
      y0 = elbowY,
      x1 = handX,
      y1 = handY,
      r0 = personH * 0.025f,
      r1 = personH * 0.019f,
      color = sleeveColor,
    )

    // Hand
    fillPaint.color = handColor
    canvas.drawCircle(handX, handY, (personH * 0.023f).coerceAtLeast(2.6f), fillPaint)

    return Pair(handX, handY)
  }

  private fun drawTaperedLimbSegment(
    canvas: Canvas,
    x0: Float,
    y0: Float,
    x1: Float,
    y1: Float,
    r0: Float,
    r1: Float,
    color: Int,
  ) {
    val angle = atan2(y1 - y0, x1 - x0)
    val perp = angle + (PI.toFloat() / 2f)
    val px = cos(perp)
    val py = sin(perp)

    path.reset()
    path.moveTo(x0 + px * r0, y0 + py * r0)
    path.lineTo(x1 + px * r1, y1 + py * r1)
    path.lineTo(x1 - px * r1, y1 - py * r1)
    path.lineTo(x0 - px * r0, y0 - py * r0)
    path.close()
    fillPaint.color = color
    canvas.drawPath(path, fillPaint)
    canvas.drawCircle(x0, y0, r0, fillPaint)
    canvas.drawCircle(x1, y1, r1, fillPaint)
  }

  private fun drawFlowingScarf(
    canvas: Canvas,
    neckX: Float,
    neckY: Float,
    personH: Float,
    phase: Float,
    dir: Float,
    scarfColor: Int,
    depthFade: Float,
  ) {
    val wave1 = sin(phase * 1.1f) * personH * 0.025f
    val wave2 = cos(phase * 1.3f) * personH * 0.032f
    val tailLen = personH * 0.16f
    strokePaint.color = shadeColor(scarfColor, depthFade)
    strokePaint.strokeWidth = (personH * 0.034f).coerceAtLeast(3f)

    path.reset()
    path.moveTo(neckX - dir * personH * 0.02f, neckY + personH * 0.01f)
    path.quadTo(
      neckX - dir * tailLen * 0.55f,
      neckY + personH * 0.045f + wave1,
      neckX - dir * tailLen,
      neckY + personH * 0.085f + wave2,
    )
    canvas.drawPath(path, strokePaint)
  }

  /**
   * True 3D mathematical projection of a rotating hexagonal evening lantern carried by the walker.
   */
  private fun drawProjectedLantern3D(
    canvas: Canvas,
    handX: Float,
    handY: Float,
    personH: Float,
    phase: Float,
    timeSec: Float,
    lanternColor: Int,
  ) {
    val cordLen = personH * 0.075f
    val swing = sin(phase) * 0.16f
    val cx = handX + sin(swing) * cordLen
    val cy = handY + cos(swing) * cordLen + personH * 0.045f

    strokePaint.color = Color.argb(210, 56, 72, 90)
    strokePaint.strokeWidth = (personH * 0.012f).coerceAtLeast(1.8f)
    canvas.drawLine(handX, handY, cx, cy - personH * 0.045f, strokePaint)

    val haloR = personH * 0.21f
    val lr = Color.red(lanternColor)
    val lg = Color.green(lanternColor)
    val lb = Color.blue(lanternColor)
    fillPaint.color = Color.argb(42, lr, lg, lb)
    canvas.drawCircle(cx, cy, haloR, fillPaint)
    fillPaint.color = Color.argb(86, lr, lg, lb)
    canvas.drawCircle(cx, cy, haloR * 0.52f, fillPaint)

    val r = personH * 0.042f
    val h = personH * 0.088f
    val sides = 6
    val yaw = timeSec * 0.9f
    val pitch = 0.25f
    val cosYaw = cos(yaw)
    val sinYaw = sin(yaw)
    val cosPitch = cos(pitch)
    val sinPitch = sin(pitch)
    val focal = personH * 1.4f

    for (i in 0 until sides) {
      val a = (i.toFloat() / sides) * (2f * PI.toFloat())
      val lxTop = cos(a) * r
      val lzTop = sin(a) * r
      val x1 = lxTop * cosYaw - lzTop * sinYaw
      val z1 = lxTop * sinYaw + lzTop * cosYaw
      val y2 = -h * 0.5f * cosPitch - z1 * sinPitch
      val z2 = -h * 0.5f * sinPitch + z1 * cosPitch
      val sTop = focal / (focal + z2)
      topX[i] = cx + x1 * sTop
      topY[i] = cy + y2 * sTop
      topZ[i] = z2

      val lxBot = lxTop * 0.86f
      val lzBot = lzTop * 0.86f
      val bx1 = lxBot * cosYaw - lzBot * sinYaw
      val bz1 = lxBot * sinYaw + lzBot * cosYaw
      val by2 = h * 0.5f * cosPitch - bz1 * sinPitch
      val bz2 = h * 0.5f * sinPitch + bz1 * cosPitch
      val sBot = focal / (focal + bz2)
      botX[i] = cx + bx1 * sBot
      botY[i] = cy + by2 * sBot
      botZ[i] = bz2
    }

    for (i in 0 until sides) {
      val n = (i + 1) % sides
      faceOrder[i] = i
      faceAvgZ[i] = (topZ[i] + topZ[n] + botZ[n] + botZ[i]) * 0.25f
    }
    // Simple insertion sort of 6 face indices (zero object allocation)
    for (i in 1 until sides) {
      val keyIdx = faceOrder[i]
      val keyZ = faceAvgZ[keyIdx]
      var j = i - 1
      while (j >= 0 && faceAvgZ[faceOrder[j]] < keyZ) {
        faceOrder[j + 1] = faceOrder[j]
        j--
      }
      faceOrder[j + 1] = keyIdx
    }

    for (k in 0 until sides) {
      val i = faceOrder[k]
      val n = (i + 1) % sides
      val glow = (0.72f + (0.3f * (-faceAvgZ[i] / r))).coerceIn(0.45f, 1.25f)
      path.reset()
      path.moveTo(topX[i], topY[i])
      path.lineTo(topX[n], topY[n])
      path.lineTo(botX[n], botY[n])
      path.lineTo(botX[i], botY[i])
      path.close()
      val c = shadeColor(lanternColor, glow)
      fillPaint.color = Color.argb(225, Color.red(c), Color.green(c), Color.blue(c))
      canvas.drawPath(path, fillPaint)
      strokePaint.color = Color.argb(180, 26, 36, 48)
      strokePaint.strokeWidth = 1.4f
      canvas.drawPath(path, strokePaint)
    }
  }

  private fun shadeColor(color: Int, factor: Float): Int {
    val r = (Color.red(color) * factor).toInt().coerceIn(0, 255)
    val g = (Color.green(color) * factor).toInt().coerceIn(0, 255)
    val b = (Color.blue(color) * factor).toInt().coerceIn(0, 255)
    return Color.rgb(r, g, b)
  }

  private fun blendColor(c1: Int, c2: Int, ratio: Float): Int {
    val t = ratio.coerceIn(0f, 1f)
    val r = (Color.red(c1) * (1f - t) + Color.red(c2) * t).toInt().coerceIn(0, 255)
    val g = (Color.green(c1) * (1f - t) + Color.green(c2) * t).toInt().coerceIn(0, 255)
    val b = (Color.blue(c1) * (1f - t) + Color.blue(c2) * t).toInt().coerceIn(0, 255)
    return Color.rgb(r, g, b)
  }
}
