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

  private data class Vec3(val x: Float, val y: Float, val z: Float)

  private data class LanternFace(
    val p0: Vec3,
    val p1: Vec3,
    val p2: Vec3,
    val p3: Vec3,
    val avgZ: Float,
    val glow: Float,
  )

  fun drawScene(
    canvas: Canvas,
    width: Float,
    height: Float,
    timeSec: Float,
    palette: ColorPalettePreset,
    ripples: List<WaterRipple>,
    walkers: List<WalkerPerson>,
  ) {
    // 1. Atmospheric twilight sky gradient + subtle crescent moon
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

    val horizonY = height * 0.67f
    val primary = palette.primaryHex.toInt()
    val secondary = palette.secondaryHex.toInt()
    val accent = palette.accentHex.toInt()

    // Soft moon halo in night sky
    val moonX = width * 0.78f
    val moonY = height * 0.18f
    val moonR = minOf(width, height) * 0.09f
    fillPaint.shader =
      RadialGradient(
        moonX,
        moonY,
        moonR * 2.6f,
        Color.argb(65, Color.red(accent), Color.green(accent), Color.blue(accent)),
        Color.TRANSPARENT,
        Shader.TileMode.CLAMP,
      )
    canvas.drawCircle(moonX, moonY, moonR * 2.6f, fillPaint)
    fillPaint.shader = null
    fillPaint.color = Color.argb(190, Color.red(accent), Color.green(accent), Color.blue(accent))
    canvas.drawCircle(moonX, moonY, moonR * 0.42f, fillPaint)

    // 2. Depth-layered city skyline
    drawDepthSkyline(canvas, width, height, horizonY, primary, secondary)

    // 3. Realistic evening promenade & reflective stone avenue
    drawPerspectiveBoulevard(canvas, width, height, horizonY, timeSec, primary, secondary)

    // 4. Volumetric glowing streetlamps
    val lampXs = floatArrayOf(width * 0.22f, width * 0.78f)
    for (lx in lampXs) {
      drawStreetLamp3D(canvas, lx, horizonY, height, timeSec, accent)
    }

    // 5. Perspective shimmer ripples from footsteps & touch
    for (ripple in ripples) {
      val ry = ripple.y.coerceAtLeast(horizonY + 12f)
      val depthRatio = ((ry - horizonY) / (height - horizonY)).coerceIn(0.2f, 1.2f)
      val col = if (ripple.isFootstepRipple) accent else secondary
      strokePaint.color =
        Color.argb(
          (ripple.alpha * 180).toInt().coerceIn(0, 255),
          Color.red(col),
          Color.green(col),
          Color.blue(col),
        )
      strokePaint.strokeWidth = ripple.strokeWidth * (0.6f + depthRatio * 0.5f)
      canvas.save()
      canvas.scale(1.45f, 0.36f, ripple.x, ry)
      canvas.drawCircle(ripple.x, ry, ripple.radius * (0.55f + depthRatio * 0.55f), strokePaint)
      canvas.restore()
    }

    // 6. Depth-sort walkers far -> near
    val sortedWalkers = walkers.sortedByDescending { it.zDepth }
    val basePersonH = minOf(width, height) * 0.26f

    for (w in sortedWalkers) {
      val depthScale = (1.12f / w.zDepth).coerceIn(0.68f, 1.28f)
      val groundY = horizonY + (height - horizonY) * ((w.yRatio - 0.65f) * 2.4f).coerceIn(0.16f, 0.86f)
      val personH = basePersonH * w.scale * depthScale

      val nearestLampX = if (kotlin.math.abs(w.x - lampXs[0]) < kotlin.math.abs(w.x - lampXs[1])) lampXs[0] else lampXs[1]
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
    fillPaint.color = Color.argb(115, 11, 20, 18)
    val farCount = 11
    val fw = width / farCount
    for (i in 0 until farCount) {
      val bh = height * (0.13f + ((i * 29 + 7) % 17) * 0.012f)
      canvas.drawRect(i * fw + 1f, horizonY - bh, (i + 1) * fw - 1f, horizonY, fillPaint)
    }

    val midCount = 7
    val mw = width / midCount
    for (i in 0 until midCount) {
      val left = i * mw + 4f
      val right = (i + 1) * mw - 4f
      val bh = height * (0.09f + ((i * 41) % 13) * 0.011f)
      val top = horizonY - bh
      fillPaint.color = Color.argb(185, 8, 15, 13)
      canvas.drawRect(left, top, right, horizonY, fillPaint)

      val winColor = if (i % 2 == 0) primary else secondary
      fillPaint.color = Color.argb(54, Color.red(winColor), Color.green(winColor), Color.blue(winColor))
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

    fillPaint.shader =
      LinearGradient(
        0f,
        horizonY,
        0f,
        height,
        Color.argb(242, 12, 22, 19),
        Color.argb(255, 4, 8, 7),
        Shader.TileMode.CLAMP,
      )
    canvas.drawRect(0f, horizonY, width, height, fillPaint)
    fillPaint.shader = null

    val curbY = horizonY + groundH * 0.14f
    fillPaint.color = Color.argb(165, 16, 28, 24)
    canvas.drawRect(0f, horizonY, width, curbY, fillPaint)
    strokePaint.color = Color.argb(52, Color.red(primary), Color.green(primary), Color.blue(primary))
    strokePaint.strokeWidth = 2.2f
    canvas.drawLine(0f, curbY, width, curbY, strokePaint)

    for (step in 1..6) {
      val t = step / 6f
      val y = curbY + (height - curbY) * (t * t)
      strokePaint.color = Color.argb((10 + step * 3).coerceAtMost(28), 180, 210, 200)
      strokePaint.strokeWidth = 1.0f + t
      canvas.drawLine(0f, y, width, y, strokePaint)
    }

    fillPaint.shader =
      LinearGradient(
        0f,
        horizonY - 18f,
        0f,
        horizonY + groundH * 0.24f,
        intArrayOf(
          Color.TRANSPARENT,
          Color.argb(42, Color.red(secondary), Color.green(secondary), Color.blue(secondary)),
          Color.TRANSPARENT,
        ),
        floatArrayOf(0f, 0.45f, 1f),
        Shader.TileMode.CLAMP,
      )
    canvas.drawRect(0f, horizonY - 18f, width, horizonY + groundH * 0.24f, fillPaint)
    fillPaint.shader = null

    for (p in 0..3) {
      val px = width * (0.16f + p * 0.23f) + sin(timeSec * 0.4f + p) * 8f
      val py = curbY + (height - curbY) * (0.28f + (p % 2) * 0.34f)
      val rx = width * (0.11f + (p % 2) * 0.05f)
      val ry = rx * 0.20f
      fillPaint.shader =
        RadialGradient(
          px,
          py,
          rx,
          Color.argb(38, Color.red(secondary), Color.green(secondary), Color.blue(secondary)),
          Color.TRANSPARENT,
          Shader.TileMode.CLAMP,
        )
      canvas.save()
      canvas.scale(1f, ry / rx, px, py)
      canvas.drawCircle(px, py, rx, fillPaint)
      canvas.restore()
    }
    fillPaint.shader = null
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

    strokePaint.color = Color.rgb(22, 34, 30)
    strokePaint.strokeWidth = 7f
    canvas.drawLine(lx, horizonY + 4f, lx, lampTopY, strokePaint)
    strokePaint.color = Color.argb(95, 255, 220, 160)
    strokePaint.strokeWidth = 2f
    canvas.drawLine(lx + 1.8f, horizonY, lx + 1.8f, lampTopY, strokePaint)

    path.reset()
    path.moveTo(lx - 6f, lampTopY + 4f)
    path.lineTo(lx + 6f, lampTopY + 4f)
    path.lineTo(lx + height * 0.14f, horizonY + height * 0.14f)
    path.lineTo(lx - height * 0.14f, horizonY + height * 0.14f)
    path.close()
    fillPaint.shader =
      LinearGradient(
        lx,
        lampTopY,
        lx,
        horizonY + height * 0.14f,
        Color.argb(64, 255, 220, 145),
        Color.TRANSPARENT,
        Shader.TileMode.CLAMP,
      )
    canvas.drawPath(path, fillPaint)
    fillPaint.shader = null

    val haloR = height * 0.12f
    fillPaint.shader =
      RadialGradient(
        lx,
        lampTopY,
        haloR,
        Color.argb(150, 255, 224, 152),
        Color.TRANSPARENT,
        Shader.TileMode.CLAMP,
      )
    canvas.drawCircle(lx, lampTopY, haloR, fillPaint)
    fillPaint.shader = null

    fillPaint.color = Color.rgb(255, 238, 190)
    canvas.drawCircle(lx, lampTopY, 6.5f, fillPaint)

    for (r in 0..6) {
      val ry = horizonY + 14f + r * 20f
      val rw = 12f + r * 9.5f + sin(timeSec * 3.2f + r * 0.9f) * 6f
      fillPaint.color = Color.argb((72 - r * 9).coerceAtLeast(10), 255, 218, 140)
      canvas.drawRoundRect(RectF(lx - rw, ry, lx + rw, ry + 5f), 4f, 4f, fillPaint)
    }

    fillPaint.color = Color.argb(130, Color.red(accent), Color.green(accent), Color.blue(accent))
    canvas.drawOval(RectF(lx - 11f, lampTopY - 9f, lx + 11f, lampTopY - 2f), fillPaint)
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
    fillPaint.shader =
      LinearGradient(
        x,
        groundY,
        x,
        groundY + personH * 0.52f,
        Color.argb(72, Color.red(coatColor), Color.green(coatColor), Color.blue(coatColor)),
        Color.TRANSPARENT,
        Shader.TileMode.CLAMP,
      )
    val stride = sin(phase) * personH * 0.14f * dir
    canvas.drawOval(
      RectF(x - personH * 0.12f + sway, groundY + 2f, x + personH * 0.12f + sway, groundY + personH * 0.36f),
      fillPaint,
    )
    canvas.drawOval(
      RectF(x + stride - personH * 0.06f, groundY + 2f, x + stride + personH * 0.06f, groundY + personH * 0.44f),
      fillPaint,
    )
    fillPaint.shader = null
  }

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
    val lean = dir * personH * 0.032f

    val hipX = x + lean * 0.45f
    val hipY = groundY - personH * 0.47f - bob
    val waistX = x + lean * 0.65f
    val waistY = groundY - personH * 0.58f - bob
    val shoulderX = x + lean * 0.92f
    val shoulderY = groundY - personH * 0.80f - bob
    val neckX = shoulderX + dir * personH * 0.015f
    val neckY = groundY - personH * 0.855f - bob
    val headX = neckX + dir * personH * 0.02f
    val headY = groundY - personH * 0.925f - bob

    fillPaint.color = Color.argb(105, 0, 0, 0)
    canvas.drawOval(RectF(x - personH * 0.21f, groundY - 5f, x + personH * 0.21f, groundY + 7f), fillPaint)

    val depthFade = (1f - (zDepth - 0.85f) * 0.22f).coerceIn(0.65f, 1f)
    val coatBase = shadeColor(walker.coatColor, 1.0f * depthFade)
    val coatShadow = shadeColor(walker.coatColor, 0.56f * depthFade)
    val coatRim = blendColor(walker.coatColor, Color.rgb(255, 224, 165), 0.48f)
    val farLimbColor = shadeColor(walker.coatColor, 0.44f * depthFade)
    val nearLimbColor = shadeColor(walker.coatColor, 0.78f * depthFade)
    val skinTone = shadeColor(Color.rgb(218, 176, 152), depthFade)

    // 1. Far Leg
    drawArticulatedLeg(
      canvas = canvas,
      hipX = hipX - dir * personH * 0.02f,
      hipY = hipY,
      groundY = groundY,
      personH = personH,
      phase = phase + PI.toFloat(),
      dir = dir,
      color = farLimbColor,
      bootColor = Color.rgb(16, 20, 24),
    )

    // 2. Far Arm
    drawArticulatedArm(
      canvas = canvas,
      shoulderX = shoulderX - dir * personH * 0.025f,
      shoulderY = shoulderY + personH * 0.025f,
      personH = personH,
      swingPhase = phase,
      dir = dir,
      holdsLantern = false,
      sleeveColor = farLimbColor,
      handColor = shadeColor(skinTone, 0.82f),
    )

    // 3. Flowing Scarf
    drawFlowingScarf(canvas, neckX, neckY, personH, phase, dir, walker.scarfColor, depthFade)

    // 4. 3D-Shaded Trench Coat / Jacket Torso
    val hemY = groundY - personH * (if (walker.styleVariant % 2 == 0) 0.25f else 0.34f) - bob * 0.6f
    val coatSwing = -sin(phase) * personH * 0.035f - dir * personH * 0.055f
    val shoulderHalf = personH * 0.095f
    val waistHalf = personH * 0.068f
    val hemHalf = personH * (if (walker.styleVariant % 2 == 0) 0.145f else 0.115f)

    path.reset()
    path.moveTo(shoulderX - shoulderHalf, shoulderY)
    path.quadTo(shoulderX, shoulderY - personH * 0.025f, shoulderX + shoulderHalf, shoulderY)
    path.quadTo(waistX + waistHalf * 1.05f, waistY, x + hemHalf + coatSwing * 0.4f, hemY)
    path.quadTo(x + coatSwing * 0.5f, hemY + personH * 0.022f, x - hemHalf + coatSwing, hemY)
    path.quadTo(waistX - waistHalf * 1.05f, waistY, shoulderX - shoulderHalf, shoulderY)
    path.close()

    val gradLeft = if (lightDir > 0f) coatShadow else coatRim
    val gradRight = if (lightDir > 0f) coatRim else coatShadow
    fillPaint.shader =
      LinearGradient(
        shoulderX - hemHalf,
        shoulderY,
        shoulderX + hemHalf,
        hemY,
        intArrayOf(gradLeft, coatBase, gradRight),
        floatArrayOf(0f, 0.55f, 1f),
        Shader.TileMode.CLAMP,
      )
    canvas.drawPath(path, fillPaint)
    fillPaint.shader = null

    strokePaint.color = Color.argb(110, 255, 232, 185)
    strokePaint.strokeWidth = (personH * 0.011f).coerceAtLeast(1.4f)
    canvas.drawPath(path, strokePaint)

    strokePaint.color = Color.argb(165, 14, 18, 22)
    strokePaint.strokeWidth = (personH * 0.018f).coerceAtLeast(2f)
    canvas.drawLine(waistX - waistHalf, waistY, waistX + waistHalf, waistY, strokePaint)

    // 5. Near Leg
    drawArticulatedLeg(
      canvas = canvas,
      hipX = hipX + dir * personH * 0.015f,
      hipY = hipY,
      groundY = groundY,
      personH = personH,
      phase = phase,
      dir = dir,
      color = nearLimbColor,
      bootColor = Color.rgb(26, 33, 38),
    )

    // 6. Neck, Head, Hair & Scarf collar
    strokePaint.color = skinTone
    strokePaint.strokeWidth = (personH * 0.045f).coerceAtLeast(4f)
    canvas.drawLine(shoulderX, shoulderY, headX, headY + personH * 0.04f, strokePaint)

    val headR = personH * 0.068f
    fillPaint.shader =
      RadialGradient(
        headX + lightDir * headR * 0.35f,
        headY - headR * 0.25f,
        headR * 1.35f,
        skinTone,
        shadeColor(skinTone, 0.62f),
        Shader.TileMode.CLAMP,
      )
    canvas.drawOval(
      RectF(headX - headR * 0.88f, headY - headR * 1.05f, headX + headR * 0.92f, headY + headR * 0.98f),
      fillPaint,
    )
    fillPaint.shader = null

    fillPaint.color = Color.rgb(19, 25, 29)
    path.reset()
    path.addArc(
      RectF(headX - headR * 0.96f, headY - headR * 1.12f, headX + headR * 0.96f, headY + headR * 0.6f),
      if (dir > 0f) 145f else -10f,
      215f,
    )
    canvas.drawPath(path, fillPaint)
    if (walker.styleVariant % 2 == 0) {
      canvas.drawOval(
        RectF(
          headX - dir * headR * 0.95f - headR * 0.45f,
          headY - headR * 0.35f,
          headX - dir * headR * 0.25f + headR * 0.3f,
          headY + headR * 1.15f,
        ),
        fillPaint,
      )
    }

    fillPaint.color = shadeColor(walker.scarfColor, depthFade)
    canvas.drawRoundRect(
      RectF(neckX - headR * 0.85f, neckY - personH * 0.022f, neckX + headR * 0.85f, neckY + personH * 0.032f),
      8f,
      8f,
      fillPaint,
    )

    // 7. Near Arm (+ True 3D-Projected Swinging Hand Lantern on foreground walkers!)
    val holdsLantern = walker.styleVariant % 2 == 0
    val handPoint =
      drawArticulatedArm(
        canvas = canvas,
        shoulderX = shoulderX + dir * personH * 0.015f,
        shoulderY = shoulderY + personH * 0.025f,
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

  private fun drawArticulatedLeg(
    canvas: Canvas,
    hipX: Float,
    hipY: Float,
    groundY: Float,
    personH: Float,
    phase: Float,
    dir: Float,
    color: Int,
    bootColor: Int,
  ) {
    val legLen = groundY - hipY
    val thighLen = legLen * 0.52f
    val shinLen = legLen * 0.48f

    val swing = sin(phase) * 0.46f * dir
    val kneeBend = (cos(phase).coerceAtLeast(0f)) * 0.58f
    val thighAngle = (PI.toFloat() / 2f) - swing
    val kneeX = hipX + cos(thighAngle) * thighLen
    val kneeY = hipY + sin(thighAngle) * thighLen

    val shinAngle = thighAngle + dir * kneeBend
    val ankleX = kneeX + cos(shinAngle) * shinLen
    val ankleY = (kneeY + sin(shinAngle) * shinLen).coerceAtMost(groundY - personH * 0.02f)

    strokePaint.color = color
    strokePaint.strokeWidth = (personH * 0.068f).coerceAtLeast(5.5f)
    canvas.drawLine(hipX, hipY, kneeX, kneeY, strokePaint)

    strokePaint.strokeWidth = (personH * 0.052f).coerceAtLeast(4.2f)
    canvas.drawLine(kneeX, kneeY, ankleX, ankleY, strokePaint)

    fillPaint.color = bootColor
    val footLen = personH * 0.088f
    val footH = personH * 0.036f
    canvas.drawRoundRect(
      RectF(
        ankleX - (if (dir > 0f) footLen * 0.26f else footLen * 0.74f),
        ankleY - footH * 0.4f,
        ankleX + (if (dir > 0f) footLen * 0.74f else footLen * 0.26f),
        ankleY + footH * 0.7f,
      ),
      6f,
      6f,
      fillPaint,
    )
  }

  private fun drawArticulatedArm(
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
      handX = elbowX + dir * foreLen * 0.86f
      handY = elbowY - foreLen * 0.22f
    } else {
      val swing = sin(swingPhase) * 0.42f * dir
      val upperAngle = (PI.toFloat() / 2f) - swing
      elbowX = shoulderX + cos(upperAngle) * upperLen
      elbowY = shoulderY + sin(upperAngle) * upperLen
      val foreAngle = upperAngle - dir * 0.22f
      handX = elbowX + cos(foreAngle) * foreLen
      handY = elbowY + sin(foreAngle) * foreLen
    }

    strokePaint.color = sleeveColor
    strokePaint.strokeWidth = (personH * 0.048f).coerceAtLeast(4.2f)
    canvas.drawLine(shoulderX, shoulderY, elbowX, elbowY, strokePaint)

    strokePaint.strokeWidth = (personH * 0.040f).coerceAtLeast(3.5f)
    canvas.drawLine(elbowX, elbowY, handX, handY, strokePaint)

    fillPaint.color = handColor
    canvas.drawCircle(handX, handY, (personH * 0.022f).coerceAtLeast(2.5f), fillPaint)

    return Pair(handX, handY)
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

    strokePaint.color = Color.argb(200, 45, 58, 52)
    strokePaint.strokeWidth = (personH * 0.012f).coerceAtLeast(1.8f)
    canvas.drawLine(handX, handY, cx, cy - personH * 0.045f, strokePaint)

    // Warm halo around lantern
    val haloR = personH * 0.19f
    fillPaint.shader =
      RadialGradient(
        cx,
        cy,
        haloR,
        Color.argb(125, Color.red(lanternColor), Color.green(lanternColor), Color.blue(lanternColor)),
        Color.TRANSPARENT,
        Shader.TileMode.CLAMP,
      )
    canvas.drawCircle(cx, cy, haloR, fillPaint)
    fillPaint.shader = null

    val r = personH * 0.042f
    val h = personH * 0.088f
    val sides = 6
    val yaw = timeSec * 0.9f
    val pitch = 0.25f
    val focal = personH * 1.4f

    fun rot(lx: Float, ly: Float, lz: Float): Vec3 {
      val x1 = lx * cos(yaw) - lz * sin(yaw)
      val z1 = lx * sin(yaw) + lz * cos(yaw)
      val y2 = ly * cos(pitch) - z1 * sin(pitch)
      val z2 = ly * sin(pitch) + z1 * cos(pitch)
      return Vec3(x1, y2, z2)
    }

    fun proj(v: Vec3): Pair<Float, Float> {
      val s = focal / (focal + v.z)
      return Pair(cx + v.x * s, cy + v.y * s)
    }

    val topRing = ArrayList<Vec3>(sides)
    val botRing = ArrayList<Vec3>(sides)
    for (i in 0 until sides) {
      val a = (i.toFloat() / sides) * (2f * PI.toFloat())
      topRing.add(rot(cos(a) * r, -h * 0.5f, sin(a) * r))
      botRing.add(rot(cos(a) * r * 0.86f, h * 0.5f, sin(a) * r * 0.86f))
    }

    val faces = ArrayList<LanternFace>(sides)
    for (i in 0 until sides) {
      val n = (i + 1) % sides
      val avgZ = (topRing[i].z + topRing[n].z + botRing[n].z + botRing[i].z) / 4f
      val glow = (0.72f + (0.3f * (-avgZ / r))).coerceIn(0.45f, 1.25f)
      faces.add(LanternFace(topRing[i], topRing[n], botRing[n], botRing[i], avgZ, glow))
    }
    faces.sortByDescending { it.avgZ }

    for (f in faces) {
      val (x0, y0) = proj(f.p0)
      val (x1, y1) = proj(f.p1)
      val (x2, y2) = proj(f.p2)
      val (x3, y3) = proj(f.p3)
      path.reset()
      path.moveTo(x0, y0)
      path.lineTo(x1, y1)
      path.lineTo(x2, y2)
      path.lineTo(x3, y3)
      path.close()
      val c = shadeColor(lanternColor, f.glow)
      fillPaint.color = Color.argb(215, Color.red(c), Color.green(c), Color.blue(c))
      canvas.drawPath(path, fillPaint)
      strokePaint.color = Color.argb(180, 26, 36, 32)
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
