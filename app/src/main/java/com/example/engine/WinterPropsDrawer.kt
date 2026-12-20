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
 * Miniature articulated props & character poses for the dynamic winter lake world.
 * Every method reuses the caller's Paint/Path/RectF instances for zero per-frame GC churn.
 */
internal object WinterPropsDrawer {

  /** Cozy dome brick/clay winter stove ("lò sưởi có ống khói") built progressively from 0f..1f. */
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

    // Warm golden ambient glow on ice once lit
    if (lit > 0.02f) {
      val pulse = 1f + sin(timeSec * 9f) * 0.06f + cos(timeSec * 14f) * 0.04f
      fillPaint.color = Color.argb((38 * lit).toInt(), 255, 168, 72)
      rect.set(cx - size * 2.1f * pulse, cy - size * 1.15f, cx + size * 2.1f * pulse, cy + size * 1.25f)
      canvas.drawOval(rect, fillPaint)
      fillPaint.color = Color.argb((54 * lit).toInt(), 255, 198, 102)
      rect.set(cx - size * 1.18f * pulse, cy - size * 0.62f, cx + size * 1.18f * pulse, cy + size * 0.86f)
      canvas.drawOval(rect, fillPaint)
    }

    // Ground contact shadow
    fillPaint.color = Color.argb((74 * p).toInt(), 64, 108, 148)
    rect.set(cx - size * 0.92f, cy - size * 0.14f, cx + size * 1.05f, cy + size * 0.42f)
    canvas.drawOval(rect, fillPaint)

    // Stage 1 (0..0.32): Stone hearth slab base
    val baseP = (p / 0.32f).coerceIn(0f, 1f)
    val bw = size * (0.45f + baseP * 0.43f)
    val bh = size * 0.24f
    fillPaint.color = Color.rgb(122, 134, 148)
    rect.set(cx - bw, cy - bh * 0.2f, cx + bw, cy + bh * 1.05f)
    canvas.drawRoundRect(rect, 8f, 8f, fillPaint)
    strokePaint.color = Color.argb(140, 68, 84, 102)
    strokePaint.strokeWidth = 1.6f
    canvas.drawRoundRect(rect, 8f, 8f, strokePaint)

    // Subtle mortar lines on slab
    if (baseP > 0.55f) {
      strokePaint.color = Color.argb(110, 82, 96, 114)
      strokePaint.strokeWidth = 1.2f
      canvas.drawLine(cx - bw * 0.42f, cy - bh * 0.1f, cx - bw * 0.42f, cy + bh * 0.95f, strokePaint)
      canvas.drawLine(cx + bw * 0.42f, cy - bh * 0.1f, cx + bw * 0.42f, cy + bh * 0.95f, strokePaint)
    }

    if (p < 0.26f) return

    // Stage 2 (0.26..0.72): Terracotta / warm clay brick dome
    val domeP = ((p - 0.26f) / 0.46f).coerceIn(0f, 1f)
    val domeR = size * 0.72f
    val domeTop = cy - domeR * 1.08f * domeP
    path.reset()
    path.moveTo(cx - domeR, cy + size * 0.04f)
    path.cubicTo(
      cx - domeR * 1.02f,
      domeTop - domeR * 0.08f * domeP,
      cx + domeR * 1.02f,
      domeTop - domeR * 0.08f * domeP,
      cx + domeR,
      cy + size * 0.04f,
    )
    path.close()
    fillPaint.color = Color.rgb(186, 102, 74)
    canvas.drawPath(path, fillPaint)

    // Warm sunlit highlight on dome left side
    fillPaint.color = Color.argb(55, 255, 214, 178)
    path.reset()
    path.moveTo(cx - domeR * 0.85f, cy)
    path.quadTo(cx - domeR * 0.56f, domeTop + size * 0.14f, cx - domeR * 0.08f, domeTop + size * 0.12f)
    path.quadTo(cx - domeR * 0.25f, cy - size * 0.1f, cx - domeR * 0.85f, cy)
    path.close()
    canvas.drawPath(path, fillPaint)

    // Brick course arcs along dome wall
    strokePaint.color = Color.argb(125, 118, 56, 38)
    strokePaint.strokeWidth = 1.4f
    val rows = (domeP * 3f).toInt()
    for (r in 1..rows) {
      val ry = cy - domeR * 0.25f * r
      val hw = domeR * (0.95f - r * 0.17f)
      canvas.drawLine(cx - hw, ry, cx + hw, ry, strokePaint)
    }

    // Dome outline
    strokePaint.color = Color.rgb(108, 52, 36)
    strokePaint.strokeWidth = 1.8f
    path.reset()
    path.moveTo(cx - domeR, cy + size * 0.04f)
    path.cubicTo(
      cx - domeR * 1.02f,
      domeTop - domeR * 0.08f * domeP,
      cx + domeR * 1.02f,
      domeTop - domeR * 0.08f * domeP,
      cx + domeR,
      cy + size * 0.04f,
    )
    canvas.drawPath(path, strokePaint)

    // Arched front oven opening
    if (domeP > 0.35f) {
      val archW = domeR * 0.42f
      val archH = domeR * 0.50f * ((domeP - 0.35f) / 0.65f).coerceIn(0f, 1f)
      // Brick arch trim
      fillPaint.color = Color.rgb(142, 74, 52)
      rect.set(cx - archW * 1.24f, cy - archH * 1.18f, cx + archW * 1.24f, cy + archH * 0.65f)
      canvas.drawArc(rect, 180f, 180f, true, fillPaint)
      canvas.drawRect(cx - archW * 1.24f, cy - archH * 0.22f, cx + archW * 1.24f, cy + size * 0.06f, fillPaint)

      // Dark firebox interior
      fillPaint.color = Color.rgb(42, 28, 26)
      rect.set(cx - archW, cy - archH * 0.96f, cx + archW, cy + archH * 0.55f)
      canvas.drawArc(rect, 180f, 180f, true, fillPaint)
      canvas.drawRect(cx - archW, cy - archH * 0.20f, cx + archW, cy + size * 0.06f, fillPaint)

      // Glowing ember grate & cozy dancing flame inside the oven!
      if (lit > 0.04f) {
        val flicker = sin(timeSec * 13f) * 0.09f
        fillPaint.color = Color.argb((235 * lit).toInt(), 248, 122, 42)
        rect.set(cx - archW * 0.78f, cy - archH * (0.48f + flicker), cx + archW * 0.78f, cy + size * 0.06f)
        canvas.drawArc(rect, 180f, 180f, true, fillPaint)

        fillPaint.color = Color.argb((245 * lit).toInt(), 255, 224, 96)
        rect.set(cx - archW * 0.48f, cy - archH * (0.28f - flicker * 0.6f), cx + archW * 0.48f, cy + size * 0.06f)
        canvas.drawArc(rect, 180f, 180f, true, fillPaint)
      }
      // Small firewood ends peeking inside
      strokePaint.color = Color.rgb(92, 54, 34)
      strokePaint.strokeWidth = (size * 0.09f).coerceAtLeast(2.4f)
      canvas.drawLine(cx - archW * 0.55f, cy + size * 0.02f, cx + archW * 0.35f, cy - size * 0.03f, strokePaint)
    }

    // Stage 3 (0.70..1.0): Cast-iron chimney pipe + rain cap + delicate snow dusting
    if (p > 0.70f) {
      val chP = ((p - 0.70f) / 0.30f).coerceIn(0f, 1f)
      val pipeX = cx + domeR * 0.32f
      val pipeBottom = domeTop + size * 0.14f
      val pipeTop = pipeBottom - size * 0.58f * chP
      val pipeW = size * 0.15f
      fillPaint.color = Color.rgb(66, 76, 88)
      rect.set(pipeX - pipeW, pipeTop, pipeX + pipeW, pipeBottom)
      canvas.drawRoundRect(rect, 3f, 3f, fillPaint)
      // Rim highlight
      fillPaint.color = Color.argb(95, 180, 206, 224)
      canvas.drawRect(pipeX - pipeW * 0.62f, pipeTop + 2f, pipeX - pipeW * 0.25f, pipeBottom, fillPaint)
      if (chP > 0.72f) {
        // Little chimney cap
        fillPaint.color = Color.rgb(52, 60, 72)
        rect.set(pipeX - pipeW * 1.65f, pipeTop - size * 0.10f, pipeX + pipeW * 1.65f, pipeTop - size * 0.02f)
        canvas.drawRoundRect(rect, 3f, 3f, fillPaint)
      }
      // Cozy rim of snow on the unheated back edge of dome
      strokePaint.color = Color.argb(185, 246, 252, 255)
      strokePaint.strokeWidth = 3.0f
      canvas.drawLine(cx - domeR * 0.55f, domeTop + size * 0.14f, cx - domeR * 0.12f, domeTop + size * 0.02f, strokePaint)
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
    fillPaint.color = Color.argb(66, 68, 114, 156)
    path.reset()
    path.moveTo(backX, botY + 4f)
    path.lineTo(frontX, botY + 4f)
    path.lineTo(frontX + dir * goalW * 0.12f, botY + goalH * 0.24f)
    path.lineTo(backX + dir * goalW * 0.08f, botY + goalH * 0.24f)
    path.close()
    canvas.drawPath(path, fillPaint)

    // Blue ice crease arc in front of the net
    fillPaint.color = Color.argb(46, 86, 178, 232)
    path.reset()
    path.moveTo(frontX, topY + goalH * 0.58f)
    path.quadTo(frontX + dir * goalW * 0.85f, cy, frontX, botY + goalH * 0.06f)
    path.close()
    canvas.drawPath(path, fillPaint)
    strokePaint.color = Color.argb(128, 214, 72, 78)
    strokePaint.strokeWidth = 1.6f
    canvas.drawPath(path, strokePaint)

    // Mesh net fill & crisp diamond crisscross lines
    path.reset()
    path.moveTo(frontX, topY)
    path.lineTo(backX + dir * goalW * 0.16f, topY + goalH * 0.10f)
    path.lineTo(backX, botY)
    path.lineTo(frontX, botY)
    path.close()
    fillPaint.color = Color.argb(105, 240, 248, 255)
    canvas.drawPath(path, fillPaint)

    strokePaint.color = Color.argb(145, 132, 162, 188)
    strokePaint.strokeWidth = 1.0f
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
    strokePaint.strokeWidth = 3.2f
    canvas.drawLine(frontX, topY, frontX, botY, strokePaint)
    canvas.drawLine(frontX, topY, backX + dir * goalW * 0.16f, topY + goalH * 0.10f, strokePaint)
    canvas.drawLine(backX + dir * goalW * 0.16f, topY + goalH * 0.10f, backX, botY, strokePaint)
    canvas.drawLine(backX, botY, frontX, botY, strokePaint)

    // Goal lamp flash when a goal is scored!
    if (goalFlash > 0.02f) {
      fillPaint.color = Color.argb((140 * goalFlash).toInt(), 255, 86, 76)
      canvas.drawCircle(frontX - dir * goalW * 0.2f, topY - 8f, goalW * 0.45f, fillPaint)
      fillPaint.color = Color.rgb(255, 92, 82)
      canvas.drawCircle(frontX - dir * goalW * 0.2f, topY - 8f, 5.5f, fillPaint)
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
    rect: RectF,
  ) {
    if (openProgress <= 0.02f) return
    val p = openProgress.coerceIn(0f, 1f)
    val rx = baseDim * 0.088f * (0.25f + p * 0.75f)
    val ry = rx * 0.54f

    // Chopped slush snow rim
    fillPaint.color = Color.argb((165 * p).toInt(), 248, 252, 255)
    rect.set(cx - rx * 1.24f, cy - ry * 1.26f, cx + rx * 1.24f, cy + ry * 1.26f)
    canvas.drawOval(rect, fillPaint)

    // Deep dark blue water inside drilled hole
    fillPaint.color = Color.rgb(18, 92, 146)
    rect.set(cx - rx, cy - ry, cx + rx, cy + ry)
    canvas.drawOval(rect, fillPaint)

    // Bevelled ice thickness rim along far edge
    strokePaint.color = Color.rgb(138, 204, 238)
    strokePaint.strokeWidth = 3.0f * p
    canvas.drawArc(rect, 190f, 160f, false, strokePaint)

    if (p > 0.65f) {
      // Swimming shadow & gentle concentric ripple
      val fx = cx + sin(fishPhase) * rx * 0.42f
      val fy = cy + cos(fishPhase * 1.3f) * ry * 0.24f
      fillPaint.color = Color.argb(118, 8, 42, 74)
      rect.set(fx - rx * 0.22f, fy - ry * 0.14f, fx + rx * 0.22f, fy + ry * 0.14f)
      canvas.drawOval(rect, fillPaint)

      val rP = (timeSec * 0.68f) % 1f
      strokePaint.color = Color.argb(((1f - rP) * 165).toInt(), 196, 238, 255)
      strokePaint.strokeWidth = 1.4f
      rect.set(
        cx - rx * (0.24f + rP * 0.66f),
        cy - ry * (0.24f + rP * 0.66f),
        cx + rx * (0.24f + rP * 0.66f),
        cy + ry * (0.24f + rP * 0.66f),
      )
      canvas.drawOval(rect, strokePaint)
    }

    if (showBucket) {
      val bx = cx + baseDim * 0.082f
      val by = cy + baseDim * 0.045f
      val bw = baseDim * 0.024f
      fillPaint.color = Color.argb(72, 62, 108, 150)
      rect.set(bx - bw, by + bw * 0.35f, bx + bw * 1.15f, by + bw * 0.9f)
      canvas.drawOval(rect, fillPaint)
      fillPaint.color = Color.rgb(202, 78, 72)
      rect.set(bx - bw, by - bw * 0.72f, bx + bw, by + bw * 0.62f)
      canvas.drawRoundRect(rect, 4f, 4f, fillPaint)
      strokePaint.color = Color.rgb(245, 240, 232)
      strokePaint.strokeWidth = 1.6f
      canvas.drawLine(bx - bw * 0.9f, by - bw * 0.3f, bx + bw * 0.9f, by - bw * 0.3f, strokePaint)
    }

    // Playful jumping fish arc when hooked
    if (fishJumpTimer > 0f) {
      val t = 1f - fishJumpTimer
      val jx = cx + (t - 0.5f) * rx * 0.88f
      val jy = cy - sin(t * PI.toFloat()) * baseDim * 0.088f
      fillPaint.color = Color.rgb(246, 166, 88)
      rect.set(jx - 8f, jy - 4.2f, jx + 8f, jy + 4.2f)
      canvas.drawOval(rect, fillPaint)
      fillPaint.color = Color.rgb(255, 214, 150)
      canvas.drawCircle(jx - 3f, jy - 1f, 2f, fillPaint)
    }
  }

  /** T-handle spiral steel ice auger actively drilling or carried. */
  fun drawIceAuger(
    canvas: Canvas,
    cx: Float,
    cy: Float,
    size: Float,
    spinAngle: Float,
    fillPaint: Paint,
    strokePaint: Paint,
  ) {
    val topY = cy - size * 0.92f
    val botY = cy + size * 0.14f

    // Main steel shaft
    strokePaint.color = Color.rgb(74, 88, 106)
    strokePaint.strokeWidth = 3.2f
    canvas.drawLine(cx, topY, cx, botY, strokePaint)

    // Spiral corkscrew blades rotating around the shaft
    strokePaint.color = Color.rgb(52, 134, 178)
    strokePaint.strokeWidth = 2.6f
    for (s in 0..3) {
      val y0 = cy - size * (0.48f - s * 0.14f)
      val y1 = y0 + size * 0.11f
      val side = sin(spinAngle + s * 1.4f)
      canvas.drawLine(cx - side * size * 0.15f, y0, cx + side * size * 0.15f, y1, strokePaint)
    }

    // Bright T-handle crossbar with red rubber grips
    val barSwing = cos(spinAngle) * size * 0.24f
    strokePaint.color = Color.rgb(58, 66, 78)
    strokePaint.strokeWidth = 3.2f
    canvas.drawLine(cx - barSwing, topY, cx + barSwing, topY, strokePaint)
    fillPaint.color = Color.rgb(218, 72, 68)
    canvas.drawCircle(cx - barSwing, topY, 3.6f, fillPaint)
    canvas.drawCircle(cx + barSwing, topY, 3.6f, fillPaint)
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
    // Sagging taut kite string
    strokePaint.color = Color.argb(175, 250, 253, 255)
    strokePaint.strokeWidth = 1.4f
    val ctrlX = (handX + kiteX) * 0.5f + sin(timeSec * 2.2f + phase) * 14f
    val ctrlY = (handY + kiteY) * 0.5f + 28f
    path.reset()
    path.moveTo(handX, handY)
    path.quadTo(ctrlX, ctrlY, kiteX, kiteY)
    canvas.drawPath(path, strokePaint)

    // Fluttering tail ribbon with tiny bows
    var tx = kiteX
    var ty = kiteY + kiteSize * 0.72f
    val tailSegs = 5
    strokePaint.color = colorB
    strokePaint.strokeWidth = 2.0f
    for (s in 0 until tailSegs) {
      val wave = sin(timeSec * 8f + phase - s * 0.9f) * kiteSize * 0.28f
      val nx = tx + wave - kiteSize * 0.08f
      val ny = ty + kiteSize * 0.42f
      canvas.drawLine(tx, ty, nx, ny, strokePaint)
      if (s % 2 == 1) {
        fillPaint.color = colorA
        canvas.drawCircle(nx, ny, kiteSize * 0.10f, fillPaint)
      }
      tx = nx
      ty = ny
    }

    // Diamond kite body (4 colored quadrants)
    val tilt = sin(timeSec * 2.4f + phase) * 16f
    canvas.save()
    canvas.translate(kiteX, kiteY)
    canvas.rotate(tilt)

    path.reset()
    path.moveTo(0f, -kiteSize * 0.78f)
    path.lineTo(kiteSize * 0.62f, 0f)
    path.lineTo(0f, kiteSize * 0.88f)
    path.lineTo(-kiteSize * 0.62f, 0f)
    path.close()
    fillPaint.color = colorA
    canvas.drawPath(path, fillPaint)

    path.reset()
    path.moveTo(0f, -kiteSize * 0.78f)
    path.lineTo(kiteSize * 0.62f, 0f)
    path.lineTo(0f, 0f)
    path.close()
    fillPaint.color = colorB
    canvas.drawPath(path, fillPaint)

    path.reset()
    path.moveTo(0f, kiteSize * 0.88f)
    path.lineTo(-kiteSize * 0.62f, 0f)
    path.lineTo(0f, 0f)
    path.close()
    fillPaint.color = colorB
    canvas.drawPath(path, fillPaint)

    // Cross wooden spars
    strokePaint.color = Color.argb(190, 96, 68, 48)
    strokePaint.strokeWidth = 1.6f
    canvas.drawLine(0f, -kiteSize * 0.78f, 0f, kiteSize * 0.88f, strokePaint)
    canvas.drawLine(-kiteSize * 0.62f, 0f, kiteSize * 0.62f, 0f, strokePaint)

    canvas.restore()
  }

  /** Snowman rendered progressively: 0..0.35 base, 0.35..0.68 torso, 0.68..1.0 head+accessories. */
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

    fillPaint.color = Color.argb((72 * p).toInt(), 72, 118, 162)
    rect.set(x - size * 0.72f, y + size * 0.25f, x + size * 0.95f, y + size * 0.75f)
    canvas.drawOval(rect, fillPaint)

    strokePaint.color = Color.argb(95, 116, 166, 206)
    strokePaint.strokeWidth = 1.5f

    val baseScale = (p / 0.32f).coerceIn(0f, 1f)
    fillPaint.color = Color.rgb(248, 252, 255)
    canvas.drawCircle(x, y + size * 0.14f, size * 0.62f * baseScale, fillPaint)
    canvas.drawCircle(x, y + size * 0.14f, size * 0.62f * baseScale, strokePaint)

    if (p < 0.32f) return
    val midScale = ((p - 0.32f) / 0.32f).coerceIn(0f, 1f)
    if (midScale > 0.75f) {
      strokePaint.color = Color.rgb(108, 72, 48)
      strokePaint.strokeWidth = 2.6f
      canvas.drawLine(x - size * 0.45f, y - size * 0.25f, x - size * 1.05f, y - size * 0.65f, strokePaint)
      canvas.drawLine(x + size * 0.45f, y - size * 0.25f, x + size * 1.05f, y - size * 0.62f, strokePaint)
    }
    fillPaint.color = Color.rgb(252, 254, 255)
    canvas.drawCircle(x, y - size * 0.42f, size * 0.46f * midScale, fillPaint)
    strokePaint.color = Color.argb(95, 116, 166, 206)
    strokePaint.strokeWidth = 1.5f
    canvas.drawCircle(x, y - size * 0.42f, size * 0.46f * midScale, strokePaint)

    if (p < 0.64f) return
    val headScale = ((p - 0.64f) / 0.24f).coerceIn(0f, 1f)
    fillPaint.color = Color.WHITE
    canvas.drawCircle(x, y - size * 0.90f, size * 0.34f * headScale, fillPaint)
    canvas.drawCircle(x, y - size * 0.90f, size * 0.34f * headScale, strokePaint)

    if (p < 0.82f) return
    // Buttons, scarf, carrot nose & cozy hat
    fillPaint.color = Color.rgb(42, 48, 56)
    canvas.drawCircle(x, y - size * 0.22f, size * 0.07f, fillPaint)
    canvas.drawCircle(x, y + size * 0.02f, size * 0.07f, fillPaint)

    fillPaint.color = Color.rgb(224, 78, 82)
    rect.set(x - size * 0.36f, y - size * 0.68f, x + size * 0.36f, y - size * 0.48f)
    canvas.drawRoundRect(rect, 5f, 5f, fillPaint)

    fillPaint.color = Color.rgb(32, 38, 46)
    canvas.drawCircle(x - size * 0.12f, y - size * 0.96f, size * 0.055f, fillPaint)
    canvas.drawCircle(x + size * 0.12f, y - size * 0.96f, size * 0.055f, fillPaint)

    fillPaint.color = Color.rgb(245, 132, 54)
    path.reset()
    path.moveTo(x, y - size * 0.90f)
    path.lineTo(x + size * 0.32f, y - size * 0.84f)
    path.lineTo(x, y - size * 0.80f)
    path.close()
    canvas.drawPath(path, fillPaint)

    fillPaint.color = Color.rgb(48, 128, 102)
    rect.set(x - size * 0.36f, y - size * 1.48f, x + size * 0.36f, y - size * 1.06f)
    canvas.drawArc(rect, 180f, 180f, true, fillPaint)
    fillPaint.color = Color.rgb(246, 250, 255)
    canvas.drawCircle(x, y - size * 1.48f, size * 0.11f, fillPaint)
  }

  /** Helper enum for what prop/pose a character displays right now. */
  enum class ActorPose {
    SKATE,
    CARRY_BRICK,
    PAT_BUILD,
    WARM_HANDS,
    HOCKEY_PLAY,
    HOCKEY_CARRY,
    HOLD_AUGER,
    FISH,
    HOLD_KITE_SPOOL,
    ROLL_SNOWBALL,
    CHEER,
  }

  fun drawWinterActor(
    canvas: Canvas,
    x: Float,
    y: Float,
    vx: Float,
    vy: Float,
    angle: Float,
    stridePhase: Float,
    size: Float,
    coatColor: Int,
    trimColor: Int,
    hatColor: Int,
    scarfColorA: Int,
    scarfColorB: Int,
    hairColor: Int,
    slotIndex: Int,
    orbitPhase: Float,
    pose: ActorPose,
    timeSec: Float,
    teamStripeColor: Int,
    fillPaint: Paint,
    strokePaint: Paint,
    rect: RectF,
  ) {
    val facing = if (cos(angle) >= 0f) 1f else -1f
    val spd = kotlin.math.hypot(vx, vy)
    val moving = spd > 16f
    val glideBob =
      if (moving) sin(stridePhase * 2f) * size * 0.036f
      else if (pose == ActorPose.CHEER) kotlin.math.abs(sin(timeSec * 8f + slotIndex)) * -size * 0.14f
      else sin(timeSec * 3.2f + slotIndex) * size * 0.022f
    val stride = if (moving) sin(stridePhase) * size * 0.14f else 0f
    val tiltDeg = if (moving) sin(stridePhase) * 6f * facing else 0f

    // Ground drop shadow
    fillPaint.color = Color.argb(80, 82, 132, 178)
    canvas.save()
    canvas.translate(x + size * 0.22f, y + size * 0.35f)
    canvas.rotate(12f)
    rect.set(-size * 0.42f, -size * 0.14f, size * 0.54f, size * 0.16f)
    canvas.drawOval(rect, fillPaint)
    canvas.restore()

    // Fluttering striped scarf ribbon
    val neckX = x - cos(angle) * size * 0.04f
    val neckY = y - size * 0.20f + glideBob
    val tailBaseAngle = angle + PI.toFloat()
    var px = neckX
    var py = neckY
    for (i in 0..4) {
      val wave = sin(timeSec * 8f + orbitPhase * 2f - i * 0.9f) * (0.28f + i * 0.08f)
      val segA = tailBaseAngle + wave
      val nx = px + cos(segA) * size * 0.15f
      val ny = py + sin(segA) * size * 0.15f - size * 0.02f
      strokePaint.color = if (i % 2 == 0) scarfColorA else scarfColorB
      strokePaint.strokeWidth = size * 0.14f * (1f - i * 0.08f)
      canvas.drawLine(px, py, nx, ny, strokePaint)
      px = nx
      py = ny
    }

    canvas.save()
    canvas.translate(x, y + glideBob)
    canvas.rotate(tiltDeg)
    canvas.scale(facing, 1f)

    // Legs, boots & skates
    strokePaint.color = Color.rgb(66, 78, 94)
    strokePaint.strokeWidth = (size * 0.11f).coerceAtLeast(3f)
    canvas.drawLine(-size * 0.10f - stride * 0.5f, size * 0.08f, -size * 0.14f - stride, size * 0.28f, strokePaint)
    canvas.drawLine(size * 0.10f + stride * 0.5f, size * 0.08f, size * 0.14f + stride, size * 0.28f, strokePaint)

    strokePaint.color = Color.rgb(228, 242, 252)
    strokePaint.strokeWidth = 2.0f
    canvas.drawLine(-size * 0.24f - stride, size * 0.32f, -size * 0.02f - stride, size * 0.32f, strokePaint)
    canvas.drawLine(size * 0.04f + stride, size * 0.32f, size * 0.26f + stride, size * 0.32f, strokePaint)

    fillPaint.color = Color.rgb(52, 58, 68)
    rect.set(-size * 0.22f - stride, size * 0.21f, -size * 0.03f - stride, size * 0.31f)
    canvas.drawRoundRect(rect, 4f, 4f, fillPaint)
    rect.set(size * 0.05f + stride, size * 0.21f, size * 0.24f + stride, size * 0.31f)
    canvas.drawRoundRect(rect, 4f, 4f, fillPaint)

    // Arms + held props matching exact logical activity!
    val armSwing = if (moving) sin(stridePhase) * size * 0.09f else 0f
    strokePaint.color = coatColor
    strokePaint.strokeWidth = (size * 0.14f).coerceAtLeast(4f)
    when (pose) {
      ActorPose.WARM_HANDS -> {
        val rub = sin(timeSec * 8f + slotIndex) * size * 0.03f
        canvas.drawLine(-size * 0.18f, -size * 0.10f, size * 0.30f, -size * 0.04f + rub, strokePaint)
        canvas.drawLine(size * 0.16f, -size * 0.10f, size * 0.38f, -size * 0.02f - rub, strokePaint)
        fillPaint.color = trimColor
        canvas.drawCircle(size * 0.34f, -size * 0.03f, size * 0.08f, fillPaint)
        if (slotIndex % 2 == 0) {
          fillPaint.color = Color.rgb(228, 86, 86)
          rect.set(size * 0.30f, -size * 0.12f, size * 0.44f, size * 0.02f)
          canvas.drawRoundRect(rect, 3f, 3f, fillPaint)
        }
      }
      ActorPose.CARRY_BRICK -> {
        canvas.drawLine(-size * 0.16f, -size * 0.10f, size * 0.28f, -size * 0.01f, strokePaint)
        canvas.drawLine(size * 0.16f, -size * 0.10f, size * 0.40f, -size * 0.03f, strokePaint)
        fillPaint.color = Color.rgb(186, 102, 74)
        rect.set(size * 0.24f, -size * 0.18f, size * 0.56f, size * 0.03f)
        canvas.drawRoundRect(rect, 3f, 3f, fillPaint)
        strokePaint.color = Color.rgb(112, 54, 38)
        strokePaint.strokeWidth = 1.2f
        canvas.drawRoundRect(rect, 3f, 3f, strokePaint)
      }
      ActorPose.PAT_BUILD -> {
        val pat = sin(timeSec * 10f + slotIndex) * size * 0.08f
        canvas.drawLine(-size * 0.16f, -size * 0.10f, size * 0.36f, -size * 0.12f + pat, strokePaint)
        canvas.drawLine(size * 0.16f, -size * 0.10f, size * 0.42f, -size * 0.02f - pat, strokePaint)
        fillPaint.color = trimColor
        canvas.drawCircle(size * 0.38f, -size * 0.10f + pat, size * 0.075f, fillPaint)
        // Small trowel blade
        strokePaint.color = Color.rgb(168, 184, 198)
        strokePaint.strokeWidth = 2.6f
        canvas.drawLine(size * 0.38f, -size * 0.06f + pat, size * 0.56f, -size * 0.10f + pat, strokePaint)
      }
      ActorPose.HOCKEY_PLAY, ActorPose.HOCKEY_CARRY -> {
        val stickWave = if (pose == ActorPose.HOCKEY_PLAY) sin(timeSec * 9f + slotIndex) * size * 0.06f else 0f
        canvas.drawLine(-size * 0.14f, -size * 0.10f, size * 0.22f, size * 0.02f, strokePaint)
        canvas.drawLine(size * 0.16f, -size * 0.10f, size * 0.34f, -size * 0.02f, strokePaint)
        // Curved wooden hockey stick extending to ice surface
        strokePaint.color = Color.rgb(138, 92, 54)
        strokePaint.strokeWidth = 3.0f
        val bx = size * 0.56f + stickWave
        val by = size * 0.31f
        canvas.drawLine(size * 0.18f, -size * 0.02f, bx, by, strokePaint)
        strokePaint.color = teamStripeColor
        strokePaint.strokeWidth = 3.6f
        canvas.drawLine(bx, by, bx + size * 0.22f, by + size * 0.01f, strokePaint)
      }
      ActorPose.HOLD_AUGER -> {
        val crank = sin(timeSec * 12f) * size * 0.08f
        canvas.drawLine(-size * 0.16f, -size * 0.10f, size * 0.28f + crank, -size * 0.18f, strokePaint)
        canvas.drawLine(size * 0.16f, -size * 0.10f, size * 0.44f - crank, -size * 0.18f, strokePaint)
      }
      ActorPose.FISH -> {
        canvas.drawLine(-size * 0.14f, -size * 0.10f, size * 0.28f, -size * 0.02f, strokePaint)
        canvas.drawLine(size * 0.14f, -size * 0.10f, size * 0.36f, -size * 0.04f, strokePaint)
        fillPaint.color = trimColor
        canvas.drawCircle(size * 0.32f, -size * 0.03f, size * 0.08f, fillPaint)
      }
      ActorPose.HOLD_KITE_SPOOL -> {
        val tug = sin(timeSec * 5f + slotIndex) * size * 0.05f
        canvas.drawLine(-size * 0.16f, -size * 0.10f, size * 0.26f, -size * 0.22f + tug, strokePaint)
        canvas.drawLine(size * 0.16f, -size * 0.10f, size * 0.38f, -size * 0.26f + tug, strokePaint)
        fillPaint.color = Color.rgb(196, 144, 92)
        canvas.drawCircle(size * 0.36f, -size * 0.24f + tug, size * 0.085f, fillPaint)
      }
      ActorPose.ROLL_SNOWBALL -> {
        canvas.drawLine(-size * 0.16f, -size * 0.10f, size * 0.32f, 0f, strokePaint)
        canvas.drawLine(size * 0.16f, -size * 0.10f, size * 0.36f, size * 0.08f, strokePaint)
        fillPaint.color = Color.WHITE
        canvas.drawCircle(size * 0.56f, size * 0.10f, size * 0.22f, fillPaint)
        strokePaint.color = Color.argb(95, 116, 166, 206)
        strokePaint.strokeWidth = 1.3f
        canvas.drawCircle(size * 0.56f, size * 0.10f, size * 0.22f, strokePaint)
      }
      ActorPose.CHEER -> {
        val wave = sin(timeSec * 12f + slotIndex) * size * 0.08f
        canvas.drawLine(-size * 0.16f, -size * 0.10f, -size * 0.38f, -size * 0.42f + wave, strokePaint)
        canvas.drawLine(size * 0.16f, -size * 0.10f, size * 0.38f, -size * 0.42f - wave, strokePaint)
        fillPaint.color = trimColor
        canvas.drawCircle(-size * 0.38f, -size * 0.42f + wave, size * 0.08f, fillPaint)
        canvas.drawCircle(size * 0.38f, -size * 0.42f - wave, size * 0.08f, fillPaint)
      }
      ActorPose.SKATE -> {
        canvas.drawLine(-size * 0.16f, -size * 0.10f, -size * 0.42f, size * 0.02f - armSwing, strokePaint)
        canvas.drawLine(size * 0.16f, -size * 0.10f, size * 0.42f, size * 0.01f + armSwing, strokePaint)
        fillPaint.color = trimColor
        canvas.drawCircle(-size * 0.44f, size * 0.03f - armSwing, size * 0.085f, fillPaint)
        canvas.drawCircle(size * 0.44f, size * 0.02f + armSwing, size * 0.085f, fillPaint)
      }
    }

    // Rounded puffy winter parka torso
    fillPaint.color = coatColor
    rect.set(-size * 0.27f, -size * 0.23f, size * 0.27f, size * 0.15f)
    canvas.drawRoundRect(rect, size * 0.18f, size * 0.18f, fillPaint)
    strokePaint.color = Color.argb(120, 48, 66, 86)
    strokePaint.strokeWidth = 1.4f
    canvas.drawRoundRect(rect, size * 0.18f, size * 0.18f, strokePaint)

    // Optional hockey jersey chest stripe
    if (pose == ActorPose.HOCKEY_PLAY || pose == ActorPose.HOCKEY_CARRY) {
      fillPaint.color = teamStripeColor
      canvas.drawRect(-size * 0.26f, -size * 0.06f, size * 0.26f, size * 0.02f, fillPaint)
    }

    fillPaint.color = trimColor
    rect.set(-size * 0.26f, size * 0.06f, size * 0.26f, size * 0.15f)
    canvas.drawRoundRect(rect, size * 0.06f, size * 0.06f, fillPaint)

    fillPaint.color = scarfColorA
    rect.set(-size * 0.24f, -size * 0.27f, size * 0.24f, -size * 0.15f)
    canvas.drawRoundRect(rect, size * 0.08f, size * 0.08f, fillPaint)

    // Chibi head
    val headY = -size * 0.39f
    val headR = size * 0.22f
    fillPaint.color = Color.rgb(244, 208, 184)
    canvas.drawCircle(0f, headY, headR, fillPaint)
    fillPaint.color = hairColor
    rect.set(-headR * 1.02f, headY - headR * 0.55f, headR * 0.45f, headY + headR * 0.62f)
    canvas.drawOval(rect, fillPaint)
    fillPaint.color = Color.argb(105, 240, 128, 134)
    canvas.drawCircle(headR * 0.44f, headY + headR * 0.24f, headR * 0.18f, fillPaint)
    fillPaint.color = Color.rgb(36, 32, 38)
    canvas.drawCircle(headR * 0.52f, headY + headR * 0.02f, (headR * 0.11f).coerceAtLeast(1.4f), fillPaint)

    // Knit winter beanie + pom-pom
    fillPaint.color = hatColor
    rect.set(-headR * 1.08f, headY - headR * 1.18f, headR * 1.08f, headY + headR * 0.10f)
    canvas.drawArc(rect, 180f, 180f, true, fillPaint)
    fillPaint.color = shadeColor(hatColor, 0.80f)
    rect.set(-headR * 1.12f, headY - headR * 0.42f, headR * 1.12f, headY - headR * 0.06f)
    canvas.drawRoundRect(rect, headR * 0.18f, headR * 0.18f, fillPaint)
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
