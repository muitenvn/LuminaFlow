package com.example.engine

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Draws realistic liquid water ripples and fish swimming wakes using undulating wave-crest arcs,
 * shadowed troughs, and V-shaped Kelvin wakes instead of rigid geometric circles.
 */
internal object WaterSurfaceDrawer {

  fun drawOrganicWaterRipple(
    canvas: Canvas,
    ripple: WaterRipple,
    timeSec: Float,
    crestColor: Int,
    strokePaint: Paint,
    path: Path,
    perspectiveYScale: Float = 0.78f,
  ) {
    val r = ripple.radius
    if (r <= 2f || ripple.alpha <= 0.02f) return

    val progress = (r / ripple.maxRadius).coerceIn(0f, 1f)
    val fade = ripple.alpha * (1f - progress * 0.35f)
    val waveAmp = (2.8f + r * 0.032f).coerceAtMost(8.5f) * (1f - progress * 0.45f)
    val lobes = if (r > 70f) 7 else 5
    val phaseShift = ripple.x * 0.04f + ripple.y * 0.03f - timeSec * 3.4f

    // 1. Soft dark wave trough slightly outside/beneath the sunlit crest
    buildWavyLoopPath(
      path = path,
      cx = ripple.x,
      cy = ripple.y + 1.8f,
      baseRadius = r * 1.03f,
      yScale = perspectiveYScale,
      amp = waveAmp * 0.8f,
      lobes = lobes,
      phase = phaseShift + 0.6f,
    )
    strokePaint.color = Color.argb((fade * 95).toInt().coerceIn(0, 140), 3, 24, 46)
    strokePaint.strokeWidth = ripple.strokeWidth * 1.55f
    canvas.drawPath(path, strokePaint)

    // 2. Primary sunlit wave crest
    buildWavyLoopPath(
      path = path,
      cx = ripple.x,
      cy = ripple.y,
      baseRadius = r,
      yScale = perspectiveYScale,
      amp = waveAmp,
      lobes = lobes,
      phase = phaseShift,
    )
    strokePaint.color =
      Color.argb(
        (fade * 190).toInt().coerceIn(0, 225),
        Color.red(crestColor),
        Color.green(crestColor),
        Color.blue(crestColor),
      )
    strokePaint.strokeWidth = ripple.strokeWidth * (1.05f - progress * 0.3f)
    canvas.drawPath(path, strokePaint)

    // 3. Broken specular water-glint arcs on the sunlit upper-left rim
    val arcSpan = 0.72f * PI.toFloat()
    drawGlintArc(
      canvas = canvas,
      path = path,
      strokePaint = strokePaint,
      cx = ripple.x,
      cy = ripple.y,
      radius = r * 0.99f,
      yScale = perspectiveYScale,
      startAngle = -2.55f + sin(timeSec + ripple.x * 0.02f) * 0.25f,
      sweepAngle = arcSpan,
      amp = waveAmp * 0.75f,
      lobes = lobes,
      phase = phaseShift,
      alpha = (fade * 215).toInt().coerceIn(0, 240),
      strokeW = (ripple.strokeWidth * 0.85f).coerceAtLeast(1.5f),
    )

    // 4. Secondary trailing inner wavelet (classic multi-crest liquid wave behavior)
    if (r > 18f) {
      val innerR = r * 0.68f
      drawGlintArc(
        canvas = canvas,
        path = path,
        strokePaint = strokePaint,
        cx = ripple.x,
        cy = ripple.y,
        radius = innerR,
        yScale = perspectiveYScale,
        startAngle = 0.45f + ripple.y * 0.01f,
        sweepAngle = 1.15f * PI.toFloat(),
        amp = waveAmp * 0.55f,
        lobes = lobes,
        phase = phaseShift + 1.4f,
        alpha = (fade * 130).toInt().coerceIn(0, 175),
        strokeW = (ripple.strokeWidth * 0.65f).coerceAtLeast(1.2f),
        color = crestColor,
      )
    }
  }

  /**
   * Draws a continuous curved V-shaped bow wake and undulating S-curve surface wavelets behind a swimming fish.
   */
  fun drawKoiSwimWake(
    canvas: Canvas,
    koi: KoiFish,
    timeSec: Float,
    strokePaint: Paint,
    path: Path,
  ) {
    val speedRatio = (koi.speed / koi.baseSpeed.coerceAtLeast(1f)).coerceIn(0.8f, 2.4f)
    val cosA = cos(koi.angle)
    val sinA = sin(koi.angle)
    val perpX = -sinA
    val perpY = cosA

    val bowX = koi.x + cosA * koi.size * 0.14f
    val bowY = koi.y + sinA * koi.size * 0.14f
    val wakeLen = koi.size * (1.55f + 0.45f * speedRatio)
    val spread = koi.size * (0.68f + 0.18f * speedRatio)

    // V-shaped Kelvin bow wake arms (left and right diverging water crests)
    for (side in floatArrayOf(-1f, 1f)) {
      for (band in 0..1) {
        val bandScale = if (band == 0) 1f else 0.72f
        val startOffset = koi.size * (0.08f + band * 0.24f)
        val sx = bowX - cosA * startOffset + perpX * side * koi.size * (0.14f + band * 0.06f)
        val sy = bowY - sinA * startOffset + perpY * side * koi.size * (0.14f + band * 0.06f)

        path.reset()
        path.moveTo(sx, sy)
        val steps = 8
        for (i in 1..steps) {
          val t = i / steps.toFloat()
          val back = startOffset + t * wakeLen * bandScale
          val lateral =
            side * (koi.size * 0.14f + t * spread * bandScale) +
              sin(t * 7.5f - koi.phase * 0.9f + band) * koi.size * 0.045f * t
          val px = bowX - cosA * back + perpX * lateral
          val py = bowY - sinA * back + perpY * lateral
          path.lineTo(px, py)
        }

        val alpha = ((if (band == 0) 115 else 68) * speedRatio.coerceAtMost(1.5f)).toInt().coerceIn(0, 185)
        strokePaint.color = Color.argb(alpha, 188, 240, 255)
        strokePaint.strokeWidth = (koi.size * (if (band == 0) 0.042f else 0.028f)).coerceAtLeast(1.4f)
        canvas.drawPath(path, strokePaint)
      }
    }

    // Sinuous trailing wavelets behind tail swish
    val tailBaseX = koi.x - cosA * koi.size * 1.1f
    val tailBaseY = koi.y - sinA * koi.size * 1.1f
    for (w in 0..2) {
      val back = w * koi.size * 0.42f
      val sway = sin(koi.phase - w * 1.15f + timeSec * 1.5f) * koi.size * (0.14f + w * 0.07f)
      val cx = tailBaseX - cosA * back + perpX * sway
      val cy = tailBaseY - sinA * back + perpY * sway
      val arcHalf = koi.size * (0.20f + w * 0.14f)

      path.reset()
      path.moveTo(cx - perpX * arcHalf, cy - perpY * arcHalf)
      path.quadTo(
        cx - cosA * koi.size * (0.10f + w * 0.05f),
        cy - sinA * koi.size * (0.10f + w * 0.05f),
        cx + perpX * arcHalf,
        cy + perpY * arcHalf,
      )
      strokePaint.color = Color.argb((105 - w * 28).coerceAtLeast(22), 205, 246, 255)
      strokePaint.strokeWidth = (koi.size * 0.032f * (1f - w * 0.22f)).coerceAtLeast(1.2f)
      canvas.drawPath(path, strokePaint)
    }
  }

  private fun buildWavyLoopPath(
    path: Path,
    cx: Float,
    cy: Float,
    baseRadius: Float,
    yScale: Float,
    amp: Float,
    lobes: Int,
    phase: Float,
  ) {
    path.reset()
    val segs = 36
    for (i in 0..segs) {
      val theta = (i.toFloat() / segs) * (2f * PI.toFloat())
      val mod =
        sin(theta * lobes + phase) * amp +
          cos(theta * (lobes - 2) - phase * 0.7f) * (amp * 0.45f)
      val rr = (baseRadius + mod).coerceAtLeast(1f)
      val px = cx + cos(theta) * rr
      val py = cy + sin(theta) * rr * yScale
      if (i == 0) path.moveTo(px, py) else path.lineTo(px, py)
    }
    path.close()
  }

  private fun drawGlintArc(
    canvas: Canvas,
    path: Path,
    strokePaint: Paint,
    cx: Float,
    cy: Float,
    radius: Float,
    yScale: Float,
    startAngle: Float,
    sweepAngle: Float,
    amp: Float,
    lobes: Int,
    phase: Float,
    alpha: Int,
    strokeW: Float,
    color: Int = Color.rgb(222, 248, 255),
  ) {
    path.reset()
    val steps = 14
    for (i in 0..steps) {
      val theta = startAngle + (i / steps.toFloat()) * sweepAngle
      val mod = sin(theta * lobes + phase) * amp
      val rr = (radius + mod).coerceAtLeast(1f)
      val px = cx + cos(theta) * rr
      val py = cy + sin(theta) * rr * yScale
      if (i == 0) path.moveTo(px, py) else path.lineTo(px, py)
    }
    strokePaint.color = Color.argb(alpha, Color.red(color), Color.green(color), Color.blue(color))
    strokePaint.strokeWidth = strokeW
    canvas.drawPath(path, strokePaint)
  }
}
