package com.example.engine

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * High-detail 3D toy-block winter props matching BlockCharacterDrawer.
 * Every method reuses caller-owned Paint / Path / RectF instances for zero per-frame allocations.
 */
internal object WinterPropsDrawer {

  /** Cozy rounded brick dome winter hearth stove built progressively from 0f..1f. */
  fun drawWinterStove(
    canvas: Canvas,
    cx: Float,
    cy: Float,
    size: Float,
    buildProgress: Float,
    fireIntensity: Float,
    timeSec: Float,
    fillPaint: Paint,
    strokePaint: Paint,
    path: Path,
    rect: RectF,
  ) {
    if (buildProgress <= 0.02f) return
    val p = buildProgress.coerceIn(0f, 1f)
    val lit = fireIntensity.coerceIn(0f, 1f)

    // Warm golden ambient glow pool on the ice once lit
    if (lit > 0.02f) {
      val pulse = 1f + sin(timeSec * 6.5f) * 0.06f + cos(timeSec * 10.5f) * 0.04f
      fillPaint.color = Color.argb((46 * lit).toInt(), 255, 168, 72)
      rect.set(cx - size * 2.45f * pulse, cy - size * 1.1f, cx + size * 2.45f * pulse, cy + size * 1.35f)
      canvas.drawOval(rect, fillPaint)
      fillPaint.color = Color.argb((74 * lit).toInt(), 255, 206, 106)
      rect.set(cx - size * 1.45f * pulse, cy - size * 0.62f, cx + size * 1.45f * pulse, cy + size * 0.88f)
      canvas.drawOval(rect, fillPaint)
    }

    // Soft contact shadow on the ice
    fillPaint.color = Color.argb((64 * p).toInt(), 42, 86, 128)
    rect.set(cx - size * 1.05f, cy - size * 0.16f, cx + size * 1.18f, cy + size * 0.44f)
    canvas.drawOval(rect, fillPaint)

    // Stage 1 (0..0.32): Rounded cobblestone hearth ring (looks like real stones being placed!)
    val stoneP = (p / 0.32f).coerceIn(0f, 1f)
    val stones = 8
    val placed = (stoneP * stones).toInt().coerceAtLeast(1)
    for (i in 0 until placed) {
      val ang = (i.toFloat() / stones) * (2f * PI.toFloat())
      val sx = cx + cos(ang) * size * 0.82f
      val sy = cy + size * 0.06f + sin(ang) * size * 0.24f
      fillPaint.color = if (i % 2 == 0) Color.rgb(138, 150, 166) else Color.rgb(116, 128, 144)
      rect.set(sx - size * 0.20f, sy - size * 0.10f, sx + size * 0.20f, sy + size * 0.12f)
      canvas.drawOval(rect, fillPaint)
    }
    if (stoneP > 0.35f) {
      fillPaint.color = Color.rgb(104, 114, 128)
      rect.set(cx - size * 0.88f, cy - size * 0.18f, cx + size * 0.88f, cy + size * 0.24f)
      canvas.drawOval(rect, fillPaint)
      fillPaint.color = Color.rgb(154, 166, 180)
      rect.set(cx - size * 0.80f, cy - size * 0.22f, cx + size * 0.80f, cy + size * 0.12f)
      canvas.drawOval(rect, fillPaint)
    }
    if (p < 0.26f) return

    // Stage 2 (0.26..0.78): Smooth cozy curved terracotta brick dome rising from the stone base
    val domeP = ((p - 0.26f) / 0.52f).coerceIn(0f, 1f)
    val domeW = size * 0.78f
    val domeH = size * 0.96f
    val baseY = cy + size * 0.02f
    val clipTop = baseY - domeH * domeP

    canvas.save()
    canvas.clipRect(cx - domeW * 1.15f, clipTop, cx + domeW * 1.15f, baseY + size * 0.10f)

    // Main curved terracotta dome body
    path.reset()
    path.moveTo(cx - domeW, baseY)
    path.cubicTo(
      cx - domeW * 1.02f, baseY - domeH * 0.68f,
      cx - domeW * 0.56f, baseY - domeH,
      cx, baseY - domeH,
    )
    path.cubicTo(
      cx + domeW * 0.56f, baseY - domeH,
      cx + domeW * 1.02f, baseY - domeH * 0.68f,
      cx + domeW, baseY,
    )
    path.close()
    fillPaint.color = Color.rgb(194, 102, 72)
    canvas.drawPath(path, fillPaint)

    // Warm shaded right crescent for crisp 3D dome volume
    path.reset()
    path.moveTo(cx + domeW * 0.18f, baseY - domeH * 0.98f)
    path.cubicTo(
      cx + domeW * 0.68f, baseY - domeH * 0.90f,
      cx + domeW * 1.02f, baseY - domeH * 0.56f,
      cx + domeW, baseY,
    )
    path.lineTo(cx + domeW * 0.26f, baseY)
    path.cubicTo(
      cx + domeW * 0.42f, baseY - domeH * 0.42f,
      cx + domeW * 0.36f, baseY - domeH * 0.78f,
      cx + domeW * 0.18f, baseY - domeH * 0.98f,
    )
    path.close()
    fillPaint.color = Color.argb(85, 118, 48, 30)
    canvas.drawPath(path, fillPaint)

    // Soft warm top-left highlight curve
    strokePaint.color = Color.argb(72, 255, 224, 198)
    strokePaint.strokeWidth = 3.2f
    path.reset()
    path.moveTo(cx - domeW * 0.66f, baseY - domeH * 0.34f)
    path.quadTo(cx - domeW * 0.54f, baseY - domeH * 0.80f, cx - domeW * 0.08f, baseY - domeH * 0.88f)
    canvas.drawPath(path, strokePaint)

    // Subtle staggered horizontal brick seams
    strokePaint.color = Color.argb(72, 112, 48, 32)
    strokePaint.strokeWidth = 1.2f
    for (row in 1..4) {
      val ry = baseY - domeH * (row * 0.19f)
      val rw = domeW * (0.98f - row * 0.12f)
      canvas.drawLine(cx - rw, ry, cx + rw, ry, strokePaint)
    }

    // Crisp rim outline around dome
    strokePaint.color = Color.argb(82, 92, 40, 26)
    strokePaint.strokeWidth = 1.4f
    path.reset()
    path.moveTo(cx - domeW, baseY)
    path.cubicTo(
      cx - domeW * 1.02f, baseY - domeH * 0.68f,
      cx - domeW * 0.56f, baseY - domeH,
      cx, baseY - domeH,
    )
    path.cubicTo(
      cx + domeW * 0.56f, baseY - domeH,
      cx + domeW * 1.02f, baseY - domeH * 0.68f,
      cx + domeW, baseY,
    )
    canvas.drawPath(path, strokePaint)

    canvas.restore()

    // Cozy rounded stone arch firebox with glowing logs & flickering layered flames!
    if (domeP > 0.30f) {
      val archW = size * 0.38f
      val archH = size * 0.50f * ((domeP - 0.30f) / 0.70f).coerceIn(0f, 1f)

      // Thick stone brick frame collar around opening
      fillPaint.color = Color.rgb(148, 80, 56)
      rect.set(cx - archW * 1.24f, baseY - archH * 1.22f, cx + archW * 1.24f, baseY + size * 0.04f)
      canvas.drawArc(rect, 180f, 180f, true, fillPaint)
      canvas.drawRect(cx - archW * 1.24f, baseY - archH * 0.42f, cx + archW * 1.24f, baseY + size * 0.02f, fillPaint)

      // Deep dark cavity inside firebox
      fillPaint.color = Color.rgb(44, 24, 20)
      rect.set(cx - archW, baseY - archH, cx + archW, baseY + size * 0.04f)
      canvas.drawArc(rect, 180f, 180f, true, fillPaint)
      canvas.drawRect(cx - archW, baseY - archH * 0.38f, cx + archW, baseY + size * 0.02f, fillPaint)

      // Small crossed firewood logs resting inside
      strokePaint.color = Color.rgb(102, 58, 36)
      strokePaint.strokeWidth = 3.2f
      canvas.drawLine(cx - archW * 0.58f, baseY - size * 0.03f, cx + archW * 0.52f, baseY - size * 0.14f, strokePaint)
      canvas.drawLine(cx + archW * 0.55f, baseY - size * 0.03f, cx - archW * 0.48f, baseY - size * 0.12f, strokePaint)

      if (lit > 0.04f) {
        val f1 = sin(timeSec * 11f) * 0.09f
        val f2 = cos(timeSec * 15f) * 0.07f
        // Warm outer orange flame tongue
        fillPaint.color = Color.argb((240 * lit).toInt(), 252, 118, 38)
        path.reset()
        path.moveTo(cx - archW * 0.68f, baseY)
        path.quadTo(cx - archW * 0.35f, baseY - archH * (0.68f + f1), cx + f2 * archW, baseY - archH * (0.86f + f1))
        path.quadTo(cx + archW * 0.35f, baseY - archH * (0.68f - f2), cx + archW * 0.68f, baseY)
        path.close()
        canvas.drawPath(path, fillPaint)

        // Bright golden-yellow inner flame core
        fillPaint.color = Color.argb((252 * lit).toInt(), 255, 226, 98)
        path.reset()
        path.moveTo(cx - archW * 0.38f, baseY)
        path.quadTo(cx, baseY - archH * (0.64f - f1 * 0.7f), cx + archW * 0.38f, baseY)
        path.close()
        canvas.drawPath(path, fillPaint)
      }
    }

    // Stage 3 (0.72..1.0): Sturdy cast-iron stovepipe chimney + flanged rain cap + soft snow cap
    if (p > 0.72f) {
      val chP = ((p - 0.72f) / 0.28f).coerceIn(0f, 1f)
      val pipeX = cx + size * 0.18f
      val pipeBot = baseY - domeH * 0.88f
      val pipeTop = pipeBot - size * 0.50f * chP
      val pipeW = size * 0.13f

      // Collar ring
      fillPaint.color = Color.rgb(66, 74, 86)
      rect.set(pipeX - pipeW * 1.45f, pipeBot - size * 0.08f, pipeX + pipeW * 1.45f, pipeBot + size * 0.08f)
      canvas.drawOval(rect, fillPaint)

      // Pipe shaft
      fillPaint.color = Color.rgb(74, 84, 98)
      canvas.drawRect(pipeX - pipeW, pipeTop, pipeX + pipeW, pipeBot, fillPaint)
      fillPaint.color = Color.argb(65, 220, 236, 250)
      canvas.drawRect(pipeX - pipeW * 0.65f, pipeTop, pipeX - pipeW * 0.25f, pipeBot, fillPaint)

      if (chP > 0.65f) {
        // Flanged chimney cap
        fillPaint.color = Color.rgb(52, 60, 72)
        rect.set(pipeX - pipeW * 1.85f, pipeTop - size * 0.08f, pipeX + pipeW * 1.85f, pipeTop + size * 0.04f)
        canvas.drawOval(rect, fillPaint)
        fillPaint.color = Color.rgb(246, 252, 255)
        rect.set(pipeX - pipeW * 1.4f, pipeTop - size * 0.10f, pipeX + pipeW * 0.6f, pipeTop - size * 0.02f)
        canvas.drawOval(rect, fillPaint)
      }

      // Cute snow dusting resting on left curve of the dome
      fillPaint.color = Color.argb(228, 246, 252, 255)
      path.reset()
      path.moveTo(cx - domeW * 0.62f, baseY - domeH * 0.68f)
      path.quadTo(cx - domeW * 0.34f, baseY - domeH * 0.99f, cx - domeW * 0.04f, baseY - domeH * 0.92f)
      path.quadTo(cx - domeW * 0.32f, baseY - domeH * 0.80f, cx - domeW * 0.62f, baseY - domeH * 0.68f)
      path.close()
      canvas.drawPath(path, fillPaint)
    }
  }

  /** Netted red-frame ice hockey goal (facing right if facingRight=true, else left). */
  fun drawHockeyGoal(
    canvas: Canvas,
    cx: Float,
    cy: Float,
    goalW: Float,
    goalH: Float,
    facingRight: Boolean,
    goalFlash: Float,
    fillPaint: Paint,
    strokePaint: Paint,
    path: Path,
  ) {
    val dir = if (facingRight) 1f else -1f
    val backX = cx - dir * goalW * 0.68f
    val frontX = cx + dir * goalW * 0.35f
    val topY = cy - goalH
    val botY = cy + goalH * 0.12f

    // Ground shadow
    fillPaint.color = Color.argb(66, 62, 108, 152)
    path.reset()
    path.moveTo(backX, botY + 4f)
    path.lineTo(frontX, botY + 4f)
    path.lineTo(frontX + dir * goalW * 0.14f, botY + goalH * 0.24f)
    path.lineTo(backX + dir * goalW * 0.10f, botY + goalH * 0.24f)
    path.close()
    canvas.drawPath(path, fillPaint)

    // Blue ice crease arc
    fillPaint.color = Color.argb(54, 72, 168, 224)
    path.reset()
    path.moveTo(frontX, topY + goalH * 0.56f)
    path.quadTo(frontX + dir * goalW * 0.88f, cy, frontX, botY + goalH * 0.06f)
    path.close()
    canvas.drawPath(path, fillPaint)
    strokePaint.color = Color.argb(145, 214, 72, 78)
    strokePaint.strokeWidth = 1.8f
    canvas.drawPath(path, strokePaint)

    // Mesh net fill & crisscross
    path.reset()
    path.moveTo(frontX, topY)
    path.lineTo(backX + dir * goalW * 0.16f, topY + goalH * 0.10f)
    path.lineTo(backX, botY)
    path.lineTo(frontX, botY)
    path.close()
    fillPaint.color = Color.argb(115, 240, 248, 255)
    canvas.drawPath(path, fillPaint)

    strokePaint.color = Color.argb(150, 122, 152, 182)
    strokePaint.strokeWidth = 1.1f
    for (i in 1..4) {
      val t = i / 5f
      val mx = frontX + (backX - frontX) * t
      val myTop = topY + goalH * 0.10f * t
      canvas.drawLine(mx, myTop, mx, botY, strokePaint)
      val hy = topY + (botY - topY) * t
      canvas.drawLine(frontX, hy, backX + dir * goalW * 0.16f * (1f - t), hy, strokePaint)
    }

    // Crisp red steel goal frame
    strokePaint.color = Color.rgb(218, 56, 62)
    strokePaint.strokeWidth = 3.5f
    canvas.drawLine(frontX, topY, frontX, botY, strokePaint)
    canvas.drawLine(frontX, topY, backX + dir * goalW * 0.16f, topY + goalH * 0.10f, strokePaint)
    canvas.drawLine(backX + dir * goalW * 0.16f, topY + goalH * 0.10f, backX, botY, strokePaint)
    canvas.drawLine(backX, botY, frontX, botY, strokePaint)

    if (goalFlash > 0.02f) {
      fillPaint.color = Color.argb((150 * goalFlash).toInt(), 255, 86, 76)
      canvas.drawCircle(frontX - dir * goalW * 0.2f, topY - 8f, goalW * 0.48f, fillPaint)
      fillPaint.color = Color.rgb(255, 92, 82)
      canvas.drawCircle(frontX - dir * goalW * 0.2f, topY - 8f, 6.0f, fillPaint)
    }
  }

  /** Ice fishing hole opening progressively as the auger drills (0..1). */
  fun drawProgressiveIceHole(
    canvas: Canvas,
    cx: Float,
    cy: Float,
    baseDim: Float,
    openProgress: Float,
    showBucket: Boolean,
    fishPhase: Float,
    fishJumpTimer: Float,
    timeSec: Float,
    fillPaint: Paint,
    strokePaint: Paint,
    path: Path,
    rect: RectF,
  ) {
    if (openProgress <= 0.02f) return
    val p = openProgress.coerceIn(0f, 1f)
    val rx = baseDim * 0.092f * (0.25f + p * 0.75f)
    val ry = rx * 0.54f

    fillPaint.color = Color.argb((180 * p).toInt(), 248, 252, 255)
    rect.set(cx - rx * 1.24f, cy - ry * 1.26f, cx + rx * 1.24f, cy + ry * 1.26f)
    canvas.drawOval(rect, fillPaint)

    fillPaint.color = Color.rgb(16, 88, 144)
    rect.set(cx - rx, cy - ry, cx + rx, cy + ry)
    canvas.drawOval(rect, fillPaint)

    strokePaint.color = Color.rgb(138, 204, 238)
    strokePaint.strokeWidth = 3.2f * p
    canvas.drawArc(rect, 190f, 160f, false, strokePaint)

    if (p > 0.65f) {
      val fx = cx + sin(fishPhase) * rx * 0.42f
      val fy = cy + cos(fishPhase * 1.3f) * ry * 0.24f
      fillPaint.color = Color.argb(122, 6, 38, 70)
      rect.set(fx - rx * 0.22f, fy - ry * 0.14f, fx + rx * 0.22f, fy + ry * 0.14f)
      canvas.drawOval(rect, fillPaint)

      val rP = (timeSec * 0.65f) % 1f
      strokePaint.color = Color.argb(((1f - rP) * 175).toInt(), 196, 238, 255)
      strokePaint.strokeWidth = 1.6f
      rect.set(
        cx - rx * (0.24f + rP * 0.66f),
        cy - ry * (0.24f + rP * 0.66f),
        cx + rx * (0.24f + rP * 0.66f),
        cy + ry * (0.24f + rP * 0.66f),
      )
      canvas.drawOval(rect, strokePaint)
    }

    if (showBucket) {
      val bx = cx + baseDim * 0.088f
      val by = cy + baseDim * 0.044f
      val bw = baseDim * 0.026f
      BlockCharacterDrawer.drawIsoBox(
        canvas, bx - bw, by - bw * 0.85f, bx + bw, by + bw * 0.55f,
        -bw * 0.4f, bw * 0.3f, Color.rgb(204, 76, 72), fillPaint, strokePaint, path, 108, 1.2f,
      )
    }

    if (fishJumpTimer > 0f) {
      val t = 1f - fishJumpTimer
      val jx = cx + (t - 0.5f) * rx * 0.9f
      val jy = cy - sin(t * PI.toFloat()) * baseDim * 0.09f
      fillPaint.color = Color.rgb(246, 166, 88)
      rect.set(jx - 8.5f, jy - 4.4f, jx + 8.5f, jy + 4.4f)
      canvas.drawOval(rect, fillPaint)
      fillPaint.color = Color.rgb(255, 218, 152)
      canvas.drawCircle(jx - 3f, jy - 1f, 2f, fillPaint)
    }
  }

  /** T-handle spiral steel ice auger actively drilling. */
  fun drawIceAuger(
    canvas: Canvas,
    cx: Float,
    cy: Float,
    size: Float,
    spinAngle: Float,
    fillPaint: Paint,
    strokePaint: Paint,
  ) {
    val topY = cy - size * 0.94f
    val botY = cy + size * 0.14f

    strokePaint.color = Color.rgb(68, 82, 102)
    strokePaint.strokeWidth = 3.6f
    canvas.drawLine(cx, topY, cx, botY, strokePaint)

    strokePaint.color = Color.rgb(46, 132, 178)
    strokePaint.strokeWidth = 2.8f
    for (s in 0..3) {
      val y0 = cy - size * (0.48f - s * 0.14f)
      val y1 = y0 + size * 0.11f
      val side = sin(spinAngle + s * 1.4f)
      canvas.drawLine(cx - side * size * 0.16f, y0, cx + side * size * 0.16f, y1, strokePaint)
    }

    val barSwing = cos(spinAngle) * size * 0.26f
    strokePaint.color = Color.rgb(54, 62, 74)
    strokePaint.strokeWidth = 3.4f
    canvas.drawLine(cx - barSwing, topY, cx + barSwing, topY, strokePaint)
    fillPaint.color = Color.rgb(218, 72, 68)
    canvas.drawCircle(cx - barSwing, topY, 3.8f, fillPaint)
    canvas.drawCircle(cx + barSwing, topY, 3.8f, fillPaint)
  }

  /** Colorful diamond kite with curved sagging string and fluttering bow tail. */
  fun drawKiteAndString(
    canvas: Canvas,
    handX: Float,
    handY: Float,
    kiteX: Float,
    kiteY: Float,
    kiteSize: Float,
    colorA: Int,
    colorB: Int,
    timeSec: Float,
    phase: Float,
    fillPaint: Paint,
    strokePaint: Paint,
    path: Path,
  ) {
    strokePaint.color = Color.argb(180, 62, 98, 136)
    strokePaint.strokeWidth = 1.6f
    val ctrlX = (handX + kiteX) * 0.5f + sin(timeSec * 2.0f + phase) * 14f
    val ctrlY = (handY + kiteY) * 0.5f + 26f
    path.reset()
    path.moveTo(handX, handY)
    path.quadTo(ctrlX, ctrlY, kiteX, kiteY)
    canvas.drawPath(path, strokePaint)

    var tx = kiteX
    var ty = kiteY + kiteSize * 0.72f
    strokePaint.color = colorB
    strokePaint.strokeWidth = 2.2f
    for (s in 0..4) {
      val wave = sin(timeSec * 7f + phase - s * 0.9f) * kiteSize * 0.26f
      val nx = tx + wave - kiteSize * 0.08f
      val ny = ty + kiteSize * 0.42f
      canvas.drawLine(tx, ty, nx, ny, strokePaint)
      if (s % 2 == 1) {
        fillPaint.color = colorA
        canvas.drawCircle(nx, ny, kiteSize * 0.11f, fillPaint)
      }
      tx = nx
      ty = ny
    }

    val tilt = sin(timeSec * 2.2f + phase) * 14f
    canvas.save()
    canvas.translate(kiteX, kiteY)
    canvas.rotate(tilt)

    path.reset()
    path.moveTo(0f, -kiteSize * 0.80f)
    path.lineTo(kiteSize * 0.64f, 0f)
    path.lineTo(0f, kiteSize * 0.90f)
    path.lineTo(-kiteSize * 0.64f, 0f)
    path.close()
    fillPaint.color = colorA
    canvas.drawPath(path, fillPaint)

    path.reset()
    path.moveTo(0f, -kiteSize * 0.80f)
    path.lineTo(kiteSize * 0.64f, 0f)
    path.lineTo(0f, 0f)
    path.close()
    fillPaint.color = colorB
    canvas.drawPath(path, fillPaint)

    path.reset()
    path.moveTo(0f, kiteSize * 0.90f)
    path.lineTo(-kiteSize * 0.64f, 0f)
    path.lineTo(0f, 0f)
    path.close()
    fillPaint.color = colorB
    canvas.drawPath(path, fillPaint)

    strokePaint.color = Color.argb(185, 86, 60, 42)
    strokePaint.strokeWidth = 1.6f
    canvas.drawLine(0f, -kiteSize * 0.80f, 0f, kiteSize * 0.90f, strokePaint)
    canvas.drawLine(-kiteSize * 0.64f, 0f, kiteSize * 0.64f, 0f, strokePaint)
    canvas.restore()
  }

  /** High-detail blocky 3D snowman built progressively from 0..1. */
  fun drawProgressiveSnowman(
    canvas: Canvas,
    x: Float,
    y: Float,
    size: Float,
    progress: Float,
    fillPaint: Paint,
    strokePaint: Paint,
    path: Path,
    rect: RectF,
  ) {
    if (progress <= 0.02f) return
    val p = progress.coerceIn(0f, 1f)
    val dx = -size * 0.16f
    val dy = size * 0.12f

    fillPaint.color = Color.argb((74 * p).toInt(), 62, 108, 152)
    rect.set(x - size * 0.78f, y + size * 0.28f, x + size * 0.92f, y + size * 0.76f)
    canvas.drawOval(rect, fillPaint)

    val baseScale = (p / 0.32f).coerceIn(0f, 1f)
    val br = size * 0.54f * baseScale
    BlockCharacterDrawer.drawIsoBox(
      canvas, x - br, y + size * 0.42f - br * 1.45f, x + br, y + size * 0.42f,
      dx, dy, Color.rgb(246, 251, 255), fillPaint, strokePaint, path, 108, 1.3f,
    )

    if (p < 0.32f) return
    val midScale = ((p - 0.32f) / 0.32f).coerceIn(0f, 1f)
    val mr = size * 0.42f * midScale
    val midBot = y + size * 0.42f - size * 0.78f
    if (midScale > 0.75f) {
      strokePaint.color = Color.rgb(108, 72, 48)
      strokePaint.strokeWidth = 3.0f
      canvas.drawLine(x - mr, midBot - mr * 0.75f, x - size * 0.98f, midBot - mr * 1.45f, strokePaint)
      canvas.drawLine(x + mr, midBot - mr * 0.75f, x + size * 0.98f, midBot - mr * 1.35f, strokePaint)
    }
    BlockCharacterDrawer.drawIsoBox(
      canvas, x - mr, midBot - mr * 1.42f, x + mr, midBot,
      dx * 0.9f, dy * 0.9f, Color.rgb(250, 253, 255), fillPaint, strokePaint, path, 108, 1.25f,
    )

    if (p < 0.64f) return
    val headScale = ((p - 0.64f) / 0.24f).coerceIn(0f, 1f)
    val hr = size * 0.31f * headScale
    val headBot = midBot - size * 0.60f
    BlockCharacterDrawer.drawIsoBox(
      canvas, x - hr, headBot - hr * 1.45f, x + hr, headBot,
      dx * 0.8f, dy * 0.8f, Color.WHITE, fillPaint, strokePaint, path, 108, 1.2f,
    )

    if (p < 0.82f) return
    // Coal buttons, scarf block, carrot nose, eyes & blocky green hat
    fillPaint.color = Color.rgb(38, 44, 52)
    canvas.drawRect(x - 3f, midBot - size * 0.24f, x + 3f, midBot - size * 0.16f, fillPaint)
    canvas.drawRect(x - 3f, midBot - size * 0.44f, x + 3f, midBot - size * 0.36f, fillPaint)

    BlockCharacterDrawer.drawIsoBox(
      canvas, x - hr * 1.15f, headBot - size * 0.04f, x + hr * 1.15f, headBot + size * 0.10f,
      dx * 0.8f, dy * 0.6f, Color.rgb(224, 72, 76), fillPaint, strokePaint, path, 95, 1.0f,
    )
    fillPaint.color = Color.rgb(32, 36, 44)
    canvas.drawRect(x - hr * 0.48f, headBot - hr * 0.92f, x - hr * 0.24f, headBot - hr * 0.68f, fillPaint)
    canvas.drawRect(x + hr * 0.24f, headBot - hr * 0.92f, x + hr * 0.48f, headBot - hr * 0.68f, fillPaint)
    fillPaint.color = Color.rgb(246, 132, 48)
    path.reset()
    path.moveTo(x, headBot - hr * 0.62f)
    path.lineTo(x + size * 0.32f, headBot - hr * 0.48f)
    path.lineTo(x, headBot - hr * 0.36f)
    path.close()
    canvas.drawPath(path, fillPaint)

    val hatTop = headBot - hr * 1.45f
    BlockCharacterDrawer.drawIsoBox(
      canvas, x - hr * 1.25f, hatTop - size * 0.10f, x + hr * 1.25f, hatTop + size * 0.02f,
      dx * 0.8f, dy * 0.6f, Color.rgb(42, 128, 98), fillPaint, strokePaint, path, 100, 1.1f,
    )
    BlockCharacterDrawer.drawIsoBox(
      canvas, x - hr * 0.82f, hatTop - size * 0.44f, x + hr * 0.82f, hatTop - size * 0.10f,
      dx * 0.7f, dy * 0.6f, Color.rgb(48, 138, 106), fillPaint, strokePaint, path, 100, 1.1f,
    )
  }
}
