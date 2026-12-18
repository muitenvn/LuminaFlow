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

  private data class UmbrellaPanel(
    val p0: Vec3,
    val p1: Vec3,
    val p2: Vec3,
    val avgZ: Float,
    val shade: Float,
  )

  fun drawScene(
    canvas: Canvas,
    width: Float,
    height: Float,
    timeSec: Float,
    palette: ColorPalettePreset,
    isRaining: Boolean,
    ripples: List<WaterRipple>,
    walkers: List<WalkerPerson>,
  ) {
    // 1. Atmospheric night/twilight sky gradient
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
    val vanishX = width * 0.5f
    val primary = palette.primaryHex.toInt()
    val secondary = palette.secondaryHex.toInt()
    val accent = palette.accentHex.toInt()

    // 2. Depth-layered city skyline (far misty layer + mid architectural silhouettes + lit windows)
    drawDepthSkyline(canvas, width, height, horizonY, primary, secondary)

    // 3. 3D Perspective wet boulevard & cobblestone reflections
    drawPerspectiveBoulevard(canvas, width, height, horizonY, vanishX, timeSec, primary, secondary)

    // 4. Perspective streetlamps with volumetric light cones & wet floor shimmer
    val lampXs = floatArrayOf(width * 0.22f, width * 0.78f)
    for (lx in lampXs) {
      drawStreetLamp3D(canvas, lx, horizonY, height, timeSec, accent)
    }

    // 5. Perspective puddle ripples on wet ground
    for (ripple in ripples) {
      val ry = ripple.y.coerceAtLeast(horizonY + 12f)
      val depthRatio = ((ry - horizonY) / (height - horizonY)).coerceIn(0.2f, 1.2f)
      strokePaint.color =
        Color.argb(
          (ripple.alpha * 175).toInt().coerceIn(0, 255),
          Color.red(secondary),
          Color.green(secondary),
          Color.blue(secondary),
        )
      strokePaint.strokeWidth = ripple.strokeWidth * (0.6f + depthRatio * 0.5f)
      canvas.save()
      canvas.scale(1.45f, 0.36f, ripple.x, ry)
      canvas.drawCircle(ripple.x, ry, ripple.radius * (0.55f + depthRatio * 0.55f), strokePaint)
      canvas.restore()
    }

    // 6. Depth-sort walkers far -> near (true painter's depth order)
    val sortedWalkers = walkers.sortedByDescending { it.zDepth }
    val basePersonH = minOf(width, height) * 0.26f

    for (w in sortedWalkers) {
      val depthScale = (1.12f / w.zDepth).coerceIn(0.68f, 1.28f)
      val groundY = horizonY + (height - horizonY) * ((w.yRatio - 0.65f) * 2.4f).coerceIn(0.16f, 0.86f)
      val personH = basePersonH * w.scale * depthScale

      // Nearest streetlamp influence for 3D cylindrical rim-lighting
      val nearestLampX = if (kotlin.math.abs(w.x - lampXs[0]) < kotlin.math.abs(w.x - lampXs[1])) lampXs[0] else lampXs[1]
      val lightDir = if (nearestLampX >= w.x) 1f else -1f

      // Draw puddle reflection under boots first
      drawWalkerReflection(canvas, w.x, groundY, personH, w.walkPhase, w.direction, w.coatColor, timeSec)

      // Draw detailed 2.5D articulated human figure + real 3D projected umbrella
      drawDetailedWalker25D(
        canvas = canvas,
        x = w.x,
        groundY = groundY,
        personH = personH,
        phase = w.walkPhase,
        dir = w.direction,
        lightDir = lightDir,
        zDepth = w.zDepth,
        isRaining = isRaining,
        walker = w,
        accentColor = accent,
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
    // Far hazy towers
    fillPaint.color = Color.argb(115, 11, 20, 18)
    val farCount = 11
    val fw = width / farCount
    for (i in 0 until farCount) {
      val bh = height * (0.13f + ((i * 29 + 7) % 17) * 0.012f)
      canvas.drawRect(i * fw + 1f, horizonY - bh, (i + 1) * fw - 1f, horizonY, fillPaint)
    }

    // Midground buildings with subtle lit windows
    val midCount = 7
    val mw = width / midCount
    for (i in 0 until midCount) {
      val left = i * mw + 4f
      val right = (i + 1) * mw - 4f
      val bh = height * (0.09f + ((i * 41) % 13) * 0.011f)
      val top = horizonY - bh
      fillPaint.color = Color.argb(185, 8, 15, 13)
      canvas.drawRect(left, top, right, horizonY, fillPaint)

      // Tiny warm/cyan window lights
      val winColor = if (i % 2 == 0) primary else secondary
      fillPaint.color = Color.argb(46, Color.red(winColor), Color.green(winColor), Color.blue(winColor))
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
    vanishX: Float,
    timeSec: Float,
    primary: Int,
    secondary: Int,
  ) {
    // Wet ground base gradient
    fillPaint.shader =
      LinearGradient(
        0f,
        horizonY,
        0f,
        height,
        Color.argb(230, 9, 17, 15),
        Color.argb(255, 3, 7, 6),
        Shader.TileMode.CLAMP,
      )
    canvas.drawRect(0f, horizonY, width, height, fillPaint)
    fillPaint.shader = null

    // 3D perspective radial avenue lines converging at vanishing point
    strokePaint.strokeWidth = 1.6f
    val rayCount = 8
    for (i in -rayCount..rayCount) {
      val bottomX = vanishX + i * (width * 0.14f)
      strokePaint.color = Color.argb(34, Color.red(secondary), Color.green(secondary), Color.blue(secondary))
      canvas.drawLine(vanishX, horizonY, bottomX, height, strokePaint)
    }

    // Horizontal receding pavement seams (exponential Z perspective spacing)
    val groundH = height - horizonY
    for (step in 1..9) {
      val t = (step / 9f)
      val y = horizonY + groundH * (t * t)
      strokePaint.color = Color.argb((18 + step * 4).coerceAtMost(55), Color.red(primary), Color.green(primary), Color.blue(primary))
      strokePaint.strokeWidth = 1.2f + t * 1.4f
      canvas.drawLine(0f, y, width, y, strokePaint)
    }

    // Horizon atmospheric mist glow
    fillPaint.shader =
      LinearGradient(
        0f,
        horizonY - 12f,
        0f,
        horizonY + 18f,
        Color.TRANSPARENT,
        Color.argb(55, Color.red(primary), Color.green(primary), Color.blue(primary)),
        Shader.TileMode.CLAMP,
      )
    canvas.drawRect(0f, horizonY - 12f, width, horizonY + 18f, fillPaint)
    fillPaint.shader = null

    // Subtle rain-slick sheen patches
    fillPaint.color = Color.argb(18, Color.red(secondary), Color.green(secondary), Color.blue(secondary))
    for (p in 0..2) {
      val px = width * (0.2f + p * 0.3f) + sin(timeSec * 0.6f + p) * 14f
      val py = horizonY + groundH * (0.35f + (p % 2) * 0.25f)
      canvas.drawOval(RectF(px - 65f, py - 10f, px + 65f, py + 10f), fillPaint)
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

    // Metallic post with 3D cylindrical highlight
    strokePaint.color = Color.rgb(22, 34, 30)
    strokePaint.strokeWidth = 7f
    canvas.drawLine(lx, horizonY + 4f, lx, lampTopY, strokePaint)
    strokePaint.color = Color.argb(95, 255, 220, 160)
    strokePaint.strokeWidth = 2f
    canvas.drawLine(lx + 1.8f, horizonY, lx + 1.8f, lampTopY, strokePaint)

    // Volumetric 3D light cone reaching down to wet pavement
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

    // Lantern halo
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

    // Shimmering wet pavement light column
    for (r in 0..6) {
      val ry = horizonY + 14f + r * 20f
      val rw = 12f + r * 9.5f + sin(timeSec * 3.2f + r * 0.9f) * 6f
      fillPaint.color = Color.argb((72 - r * 9).coerceAtLeast(10), 255, 218, 140)
      canvas.drawRoundRect(RectF(lx - rw, ry, lx + rw, ry + 5f), 4f, 4f, fillPaint)
    }

    // Subtle rim highlight on lamp cap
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
        groundY + personH * 0.55f,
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
    isRaining: Boolean,
    walker: WalkerPerson,
    accentColor: Int,
  ) {
    // Natural walking vertical bob + slight forward lean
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

    // Soft ambient contact shadow under feet
    fillPaint.color = Color.argb(105, 0, 0, 0)
    canvas.drawOval(RectF(x - personH * 0.21f, groundY - 5f, x + personH * 0.21f, groundY + 7f), fillPaint)

    val depthFade = (1f - (zDepth - 0.85f) * 0.22f).coerceIn(0.65f, 1f)
    val coatBase = shadeColor(walker.coatColor, 1.0f * depthFade)
    val coatShadow = shadeColor(walker.coatColor, 0.56f * depthFade)
    val coatRim = blendColor(walker.coatColor, Color.rgb(255, 224, 165), 0.48f)
    val farLimbColor = shadeColor(walker.coatColor, 0.44f * depthFade)
    val nearLimbColor = shadeColor(walker.coatColor, 0.78f * depthFade)
    val skinTone = shadeColor(Color.rgb(218, 176, 152), depthFade)

    // 1. Far Leg (back depth plane, darker)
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

    // 2. Far Arm (back depth plane)
    drawArticulatedArm(
      canvas = canvas,
      shoulderX = shoulderX - dir * personH * 0.025f,
      shoulderY = shoulderY + personH * 0.025f,
      personH = personH,
      swingPhase = phase,
      dir = dir,
      isHoldingUmbrella = false,
      sleeveColor = farLimbColor,
      handColor = shadeColor(skinTone, 0.82f),
    )

    // 3. Flowing Scarf tail behind neck (2.5D motion)
    drawFlowingScarf(canvas, neckX, neckY, personH, phase, dir, walker.scarfColor, depthFade)

    // 4. 3D-Shaded Trench Coat / Jacket Torso with cylindrical lighting & flared hem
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

    // Cylindrical 3D shading gradient across torso toward streetlamp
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

    // Coat collar & belt seam for crisp clothing detail
    strokePaint.color = Color.argb(110, 255, 232, 185)
    strokePaint.strokeWidth = (personH * 0.011f).coerceAtLeast(1.4f)
    canvas.drawPath(path, strokePaint)

    // Belt accent
    strokePaint.color = Color.argb(165, 14, 18, 22)
    strokePaint.strokeWidth = (personH * 0.018f).coerceAtLeast(2f)
    canvas.drawLine(waistX - waistHalf, waistY, waistX + waistHalf, waistY, strokePaint)

    // 5. Near Leg (foreground depth plane, brighter + trouser crease)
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

    // 6. Neck, Head, Hair & Facial Profile
    strokePaint.color = skinTone
    strokePaint.strokeWidth = (personH * 0.045f).coerceAtLeast(4f)
    canvas.drawLine(shoulderX, shoulderY, headX, headY + personH * 0.04f, strokePaint)

    // Head cranium with 3D spherical shading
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

    // Sculpted hair / beanie crown
    fillPaint.color = Color.rgb(19, 25, 29)
    path.reset()
    path.addArc(
      RectF(headX - headR * 0.96f, headY - headR * 1.12f, headX + headR * 0.96f, headY + headR * 0.6f),
      if (dir > 0f) 145f else -10f,
      215f,
    )
    canvas.drawPath(path, fillPaint)
    if (walker.styleVariant % 2 == 0) {
      // Flowing back hair lock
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

    // Scarf wrap around neck
    fillPaint.color = shadeColor(walker.scarfColor, depthFade)
    canvas.drawRoundRect(
      RectF(neckX - headR * 0.85f, neckY - personH * 0.022f, neckX + headR * 0.85f, neckY + personH * 0.032f),
      8f,
      8f,
      fillPaint,
    )

    // 7. Near Arm + Hand (+ Real 3D Projected Umbrella when raining, or sleek folded umbrella when clear)
    val handPoint =
      drawArticulatedArm(
        canvas = canvas,
        shoulderX = shoulderX + dir * personH * 0.015f,
        shoulderY = shoulderY + personH * 0.025f,
        personH = personH,
        swingPhase = phase + PI.toFloat(),
        dir = dir,
        isHoldingUmbrella = isRaining,
        sleeveColor = coatBase,
        handColor = skinTone,
      )

    if (isRaining) {
      drawProjectedUmbrella3D(
        canvas = canvas,
        handX = handPoint.first,
        handY = handPoint.second,
        personH = personH,
        dir = dir,
        lightDir = lightDir,
        phase = phase,
        umbrellaColor = walker.umbrellaColor,
        accentColor = accentColor,
      )
    } else {
      // Sleek folded umbrella held casually at side during dry weather
      val fx = handPoint.first
      val fy = handPoint.second
      strokePaint.color = walker.umbrellaColor
      strokePaint.strokeWidth = (personH * 0.024f).coerceAtLeast(2.6f)
      canvas.drawLine(fx, fy - personH * 0.03f, fx - dir * personH * 0.08f, fy + personH * 0.24f, strokePaint)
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

    // Tapered thigh
    strokePaint.color = color
    strokePaint.strokeWidth = (personH * 0.068f).coerceAtLeast(5.5f)
    canvas.drawLine(hipX, hipY, kneeX, kneeY, strokePaint)

    // Tapered shin
    strokePaint.strokeWidth = (personH * 0.052f).coerceAtLeast(4.2f)
    canvas.drawLine(kneeX, kneeY, ankleX, ankleY, strokePaint)

    // Boot / Shoe silhouette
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
    isHoldingUmbrella: Boolean,
    sleeveColor: Int,
    handColor: Int,
  ): Pair<Float, Float> {
    val upperLen = personH * 0.165f
    val foreLen = personH * 0.155f

    val elbowX: Float
    val elbowY: Float
    val handX: Float
    val handY: Float

    if (isHoldingUmbrella) {
      elbowX = shoulderX + dir * upperLen * 0.55f
      elbowY = shoulderY + upperLen * 0.78f
      handX = elbowX + dir * foreLen * 0.78f
      handY = elbowY - foreLen * 0.46f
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
   * True 3D mathematical projection of an octagonal dome umbrella onto 2D Canvas.
   * Tilts dynamically in 3D space with walking cadence and sorts canopy facets back-to-front.
   */
  private fun drawProjectedUmbrella3D(
    canvas: Canvas,
    handX: Float,
    handY: Float,
    personH: Float,
    dir: Float,
    lightDir: Float,
    phase: Float,
    umbrellaColor: Int,
    accentColor: Int,
  ) {
    val shaftLen = personH * 0.44f
    val tiltZ = dir * 0.16f + sin(phase * 0.5f) * 0.04f
    val tiltX = 0.24f // slight forward pitch toward viewer so 3D dome underside & ribs are visible!
    val apexX = handX + sin(tiltZ) * shaftLen
    val apexY = handY - cos(tiltZ) * shaftLen

    // Shaft
    strokePaint.color = Color.argb(225, Color.red(accentColor), Color.green(accentColor), Color.blue(accentColor))
    strokePaint.strokeWidth = (personH * 0.015f).coerceAtLeast(2.2f)
    canvas.drawLine(handX, handY + personH * 0.03f, apexX, apexY - personH * 0.04f, strokePaint)

    // 3D Canopy Dome Parameters
    val radius = personH * 0.36f
    val domeH = personH * 0.135f
    val segments = 8
    val focal = personH * 2.2f
    val spinOffset = sin(phase * 0.35f) * 0.12f

    fun transform3D(lx: Float, ly: Float, lz: Float): Vec3 {
      // Rotate around X (pitch toward camera)
      val y1 = ly * cos(tiltX) - lz * sin(tiltX)
      val z1 = ly * sin(tiltX) + lz * cos(tiltX)
      // Rotate around Z (tilt into walking direction)
      val x2 = lx * cos(tiltZ) - y1 * sin(tiltZ)
      val y2 = lx * sin(tiltZ) + y1 * cos(tiltZ)
      return Vec3(x2, y2, z1)
    }

    fun project(v: Vec3): Pair<Float, Float> {
      val pScale = focal / (focal + v.z)
      return Pair(apexX + v.x * pScale, apexY + v.y * pScale)
    }

    val apex3D = transform3D(0f, -domeH * 0.18f, 0f)
    val midRing = ArrayList<Vec3>(segments)
    val rimRing = ArrayList<Vec3>(segments)
    for (i in 0 until segments) {
      val theta = (i.toFloat() / segments) * (2f * PI.toFloat()) + spinOffset
      val cosT = cos(theta)
      val sinT = sin(theta)
      midRing.add(transform3D(cosT * radius * 0.56f, domeH * 0.24f, sinT * radius * 0.56f))
      rimRing.add(transform3D(cosT * radius, domeH * 0.85f, sinT * radius))
    }

    // Build inner + outer dome triangular/quad panels and sort far-to-near by average Z
    val panels = ArrayList<UmbrellaPanel>(segments * 2)
    for (i in 0 until segments) {
      val next = (i + 1) % segments
      val m0 = midRing[i]
      val m1 = midRing[next]
      val r0 = rimRing[i]
      val r1 = rimRing[next]

      val centerX = (r0.x + r1.x) * 0.5f
      val lightDot = ((centerX / radius) * lightDir * 0.45f + 0.55f).coerceIn(0.28f, 1.15f)

      panels.add(
        UmbrellaPanel(
          p0 = apex3D,
          p1 = m0,
          p2 = m1,
          avgZ = (apex3D.z + m0.z + m1.z) / 3f,
          shade = (lightDot * 1.06f).coerceIn(0.35f, 1.18f),
        )
      )
      panels.add(
        UmbrellaPanel(
          p0 = m0,
          p1 = r0,
          p2 = r1,
          avgZ = (m0.z + r0.z + r1.z + m1.z) / 4f,
          shade = lightDot,
        )
      )
      panels.add(
        UmbrellaPanel(
          p0 = m0,
          p1 = r1,
          p2 = m1,
          avgZ = (m0.z + r1.z + m1.z) / 3f,
          shade = lightDot * 0.96f,
        )
      )
    }

    // Painter's sort: largest Z (farthest from viewer) first
    panels.sortByDescending { it.avgZ }

    for (panel in panels) {
      val (x0, y0) = project(panel.p0)
      val (x1, y1) = project(panel.p1)
      val (x2, y2) = project(panel.p2)
      path.reset()
      path.moveTo(x0, y0)
      path.lineTo(x1, y1)
      path.lineTo(x2, y2)
      path.close()

      val baseCol = shadeColor(umbrellaColor, panel.shade)
      fillPaint.color = Color.argb(215, Color.red(baseCol), Color.green(baseCol), Color.blue(baseCol))
      canvas.drawPath(path, fillPaint)
    }

    // 3D Canopy Ribs & Wet Rim Highlight
    val (ax2d, ay2d) = project(apex3D)
    strokePaint.strokeWidth = (personH * 0.010f).coerceAtLeast(1.3f)
    for (i in 0 until segments) {
      val (mx, my) = project(midRing[i])
      val (rx, ry) = project(rimRing[i])
      val (nx, ny) = project(rimRing[(i + 1) % segments])
      val depthAlpha = if (rimRing[i].z < 0f) 195 else 95
      strokePaint.color = Color.argb(depthAlpha, 230, 248, 244)
      canvas.drawLine(ax2d, ay2d, mx, my, strokePaint)
      canvas.drawLine(mx, my, rx, ry, strokePaint)
      canvas.drawLine(rx, ry, nx, ny, strokePaint)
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
