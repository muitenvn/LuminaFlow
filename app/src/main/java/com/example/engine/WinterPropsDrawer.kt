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

  /** Cozy dome brick/clay winter stove built progressively from 0f..1f. */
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
    val dx = -size * 0.16f
    val dy = size * 0.11f

    // Warm golden ambient glow on ice once lit
    if (lit > 0.02f) {
      val pulse = 1f + sin(timeSec * 8f) * 0.06f + cos(timeSec * 12f) * 0.04f
      fillPaint.color = Color.argb((42 * lit).toInt(), 255, 168, 72)
      rect.set(cx - size * 2.15f * pulse, cy - size * 1.15f, cx + size * 2.15f * pulse, cy + size * 1.25f)
      canvas.drawOval(rect, fillPaint)
      fillPaint.color = Color.argb((58 * lit).toInt(), 255, 202, 108)
      rect.set(cx - size * 1.2f * pulse, cy - size * 0.6f, cx + size * 1.2f * pulse, cy + size * 0.85f)
      canvas.drawOval(rect, fillPaint)
    }

    // Ground contact shadow
    fillPaint.color = Color.argb((74 * p).toInt(), 54, 98, 138)
    rect.set(cx - size * 0.98f, cy - size * 0.14f, cx + size * 1.05f, cy + size * 0.42f)
    canvas.drawOval(rect, fillPaint)

    // Stage 1 (0..0.30): 3D stone hearth slab block
    val baseP = (p / 0.30f).coerceIn(0f, 1f)
    val bw = size * (0.48f + baseP * 0.44f)
    val bh = size * 0.24f
    BlockCharacterDrawer.drawIsoBox(
      canvas, cx - bw, cy - bh * 0.18f, cx + bw, cy + bh * 0.92f,
      dx, dy, Color.rgb(126, 138, 154), fillPaint, strokePaint, path, 110, 1.3f,
    )
    if (p < 0.24f) return

    // Stage 2 (0.24..0.72): Stepped 3D terracotta brick courses forming a blocky dome stove
    val domeP = ((p - 0.24f) / 0.48f).coerceIn(0f, 1f)
    val courses = 4
    val courseH = size * 0.24f
    for (c in 0 until courses) {
      val cp = ((domeP * courses) - c).coerceIn(0f, 1f)
      if (cp <= 0.02f) continue
      val halfW = size * (0.76f - c * 0.11f)
      val bot = cy - size * 0.04f - c * courseH
      val top = bot - courseH * cp
      val brickColor = if (c % 2 == 0) Color.rgb(186, 102, 74) else Color.rgb(172, 92, 66)
      BlockCharacterDrawer.drawIsoBox(
        canvas, cx - halfW, top, cx + halfW, bot,
        dx * (1f - c * 0.06f), dy * 0.85f, brickColor, fillPaint, strokePaint, path, 108, 1.25f,
      )
      // Vertical mortar seams
      if (cp > 0.5f) {
        strokePaint.color = Color.argb(115, 96, 44, 30)
        strokePaint.strokeWidth = 1.2f
        val cols = 3 - (c / 2)
        for (m in 1..cols) {
          val mx = cx - halfW + (halfW * 2f) * (m.toFloat() / (cols + 1))
          canvas.drawLine(mx, top + 1f, mx, bot - 1f, strokePaint)
        }
      }
    }

    // Arched firebox door on the front lower tiers
    if (domeP > 0.34f) {
      val archW = size * 0.30f
      val archH = size * 0.44f * ((domeP - 0.34f) / 0.66f).coerceIn(0f, 1f)
      fillPaint.color = Color.rgb(42, 26, 24)
      rect.set(cx - archW, cy - archH * 1.05f, cx + archW, cy + size * 0.02f)
      canvas.drawArc(rect, 180f, 180f, true, fillPaint)
      canvas.drawRect(cx - archW, cy - archH * 0.35f, cx + archW, cy - size * 0.02f, fillPaint)

      if (lit > 0.04f) {
        val flicker = sin(timeSec * 12f) * 0.08f
        fillPaint.color = Color.argb((235 * lit).toInt(), 248, 122, 42)
        rect.set(cx - archW * 0.78f, cy - archH * (0.62f + flicker), cx + archW * 0.78f, cy + size * 0.02f)
        canvas.drawArc(rect, 180f, 180f, true, fillPaint)
        fillPaint.color = Color.argb((248 * lit).toInt(), 255, 224, 96)
        rect.set(cx - archW * 0.48f, cy - archH * (0.42f - flicker * 0.6f), cx + archW * 0.48f, cy + size * 0.02f)
        canvas.drawArc(rect, 180f, 180f, true, fillPaint)
      }
      strokePaint.color = Color.rgb(106, 52, 36)
      strokePaint.strokeWidth = 2.0f
      rect.set(cx - archW, cy - archH * 1.05f, cx + archW, cy + size * 0.02f)
      canvas.drawArc(rect, 180f, 180f, false, strokePaint)
    }

    // Stage 3 (0.70..1.0): 3D cast-iron chimney stack + rain cap + snow rim
    if (p > 0.70f) {
      val chP = ((p - 0.70f) / 0.30f).coerceIn(0f, 1f)
      val pipeX = cx + size * 0.24f
      val pipeBot = cy - size * 0.94f
      val pipeTop = pipeBot - size * 0.54f * chP
      val pipeW = size * 0.14f
      BlockCharacterDrawer.drawIsoBox(
        canvas, pipeX - pipeW, pipeTop, pipeX + pipeW, pipeBot,
        dx * 0.6f, dy * 0.6f, Color.rgb(66, 76, 88), fillPaint, strokePaint, path, 115, 1.2f,
      )
      if (chP > 0.70f) {
        BlockCharacterDrawer.drawIsoBox(
          canvas, pipeX - pipeW * 1.65f, pipeTop - size * 0.10f, pipeX + pipeW * 1.65f, pipeTop - size * 0.02f,
          dx * 0.7f, dy * 0.6f, Color.rgb(50, 58, 70), fillPaint, strokePaint, path, 115, 1.1f,
        )
      }
      // Subtle snow dusting on left crown edge
      fillPaint.color = Color.argb(215, 246, 252, 255)
      canvas.drawRect(cx - size * 0.44f, cy - size * 1.01f, cx - size * 0.08f, cy - size * 0.95f, fillPaint)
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
