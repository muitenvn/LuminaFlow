package com.example.engine

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import kotlin.math.sin

/**
 * Zero-allocation liquid water ripple & fish wake drawer.
 * Uses multi-layer translucent directional crescent arcs and wave troughs instead of
 * allocating per-frame SweepGradient/RadialGradient shaders.
 */
internal object WaterSurfaceDrawer {
  private val ringRect = RectF()

  fun drawOrganicWaterRipple(
    canvas: Canvas,
    ripple: WaterRipple,
    timeSec: Float,
    crestColor: Int,
    strokePaint: Paint,
    @Suppress("UNUSED_PARAMETER") fillPaint: Paint,
    @Suppress("UNUSED_PARAMETER") path: Path,
    perspectiveYScale: Float = 0.85f,
  ) {
    val r = ripple.radius
    if (r <= 3f || ripple.alpha <= 0.02f) return

    val progress = (r / ripple.maxRadius).coerceIn(0f, 1f)
    val fadeIn = (progress * 4.5f).coerceIn(0f, 1f)
    val fadeOut = (1f - progress) * (1f - progress * 0.25f)
    val fade = (ripple.alpha * fadeIn * fadeOut).coerceIn(0f, 1f)
    if (fade <= 0.015f) return

    val cr = Color.red(crestColor)
    val cg = Color.green(crestColor)
    val cb = Color.blue(crestColor)
    val baseStroke = (ripple.strokeWidth * (0.95f - progress * 0.25f)).coerceAtLeast(1.3f)
    val sunAngle = -140f + sin(timeSec * 0.5f + ripple.x * 0.01f) * 8f

    canvas.save()
    canvas.scale(1f, perspectiveYScale, ripple.x, ripple.y)

    ringRect.set(ripple.x - r, ripple.y - r, ripple.x + r, ripple.y + r)

    // 1. Soft dark wave trough band (refraction shadow on the lower-right side)
    strokePaint.color = Color.argb((fade * 58).toInt().coerceIn(0, 95), 3, 22, 44)
    strokePaint.strokeWidth = baseStroke * 2.1f
    canvas.drawArc(ringRect, sunAngle + 150f, 165f, false, strokePaint)

    // 2. Wide soft translucent water-swell ring
    strokePaint.color = Color.argb((fade * 48).toInt().coerceIn(0, 82), cr, cg, cb)
    strokePaint.strokeWidth = baseStroke * 2.4f
    canvas.drawOval(ringRect, strokePaint)

    // 3. Directional sunlit specular crest crescent (top-left light source)
    strokePaint.color = Color.argb((fade * 140).toInt().coerceIn(0, 185), cr, cg, cb)
    strokePaint.strokeWidth = baseStroke * 1.15f
    canvas.drawArc(ringRect, sunAngle - 20f, 170f, false, strokePaint)

    strokePaint.color = Color.argb((fade * 180).toInt().coerceIn(0, 215), 228, 249, 255)
    strokePaint.strokeWidth = (baseStroke * 0.72f).coerceAtLeast(1.1f)
    canvas.drawArc(ringRect, sunAngle + 8f, 110f, false, strokePaint)

    // 4. Secondary trailing inner wavelet crescent
    if (r > 22f) {
      val innerR = r * 0.64f
      ringRect.set(ripple.x - innerR, ripple.y - innerR, ripple.x + innerR, ripple.y + innerR)
      strokePaint.color = Color.argb((fade * 74).toInt().coerceIn(0, 110), cr, cg, cb)
      strokePaint.strokeWidth = (baseStroke * 0.62f).coerceAtLeast(1.0f)
      canvas.drawArc(ringRect, sunAngle + 16f, 130f, false, strokePaint)

      strokePaint.color = Color.argb((fade * 46).toInt().coerceIn(0, 76), 220, 248, 255)
      canvas.drawArc(ringRect, sunAngle + 190f, 80f, false, strokePaint)
    }

    canvas.restore()
  }

  /**
   * Draws soft, curved hydrodynamic bow glints and faint curved tail wavelets behind a swimming fish.
   */
  fun drawKoiSwimWake(
    canvas: Canvas,
    koi: KoiFish,
    timeSec: Float,
    strokePaint: Paint,
    path: Path,
  ) {
    val speedRatio = (koi.speed / koi.baseSpeed.coerceAtLeast(1f)).coerceIn(0.8f, 2.2f)
    val cosA = kotlin.math.cos(koi.angle)
    val sinA = kotlin.math.sin(koi.angle)
    val perpX = -sinA
    val perpY = cosA

    val bowX = koi.x + cosA * koi.size * 0.12f
    val bowY = koi.y + sinA * koi.size * 0.12f
    strokePaint.color =
      Color.argb((64 * speedRatio.coerceAtMost(1.4f)).toInt().coerceIn(0, 110), 196, 242, 255)
    strokePaint.strokeWidth = (koi.size * 0.026f).coerceAtLeast(1.2f)

    for (side in floatArrayOf(-1f, 1f)) {
      val s0x = bowX + perpX * side * koi.size * 0.24f
      val s0y = bowY + perpY * side * koi.size * 0.24f
      val ctrlX = bowX - cosA * koi.size * 0.34f + perpX * side * koi.size * 0.42f
      val ctrlY = bowY - sinA * koi.size * 0.34f + perpY * side * koi.size * 0.42f
      val endX = bowX - cosA * koi.size * 0.88f + perpX * side * koi.size * 0.52f
      val endY = bowY - sinA * koi.size * 0.88f + perpY * side * koi.size * 0.52f

      path.reset()
      path.moveTo(s0x, s0y)
      path.quadTo(ctrlX, ctrlY, endX, endY)
      canvas.drawPath(path, strokePaint)
    }

    val tailX = koi.x - cosA * koi.size * 1.15f
    val tailY = koi.y - sinA * koi.size * 1.15f
    for (w in 0..1) {
      val back = w * koi.size * 0.46f
      val sway = sin(koi.phase - w * 1.2f + timeSec * 1.2f) * koi.size * (0.10f + w * 0.06f)
      val cx = tailX - cosA * back + perpX * sway
      val cy = tailY - sinA * back + perpY * sway
      val halfW = koi.size * (0.22f + w * 0.14f)

      path.reset()
      path.moveTo(cx - perpX * halfW, cy - perpY * halfW)
      path.quadTo(
        cx - cosA * koi.size * (0.12f + w * 0.06f),
        cy - sinA * koi.size * (0.12f + w * 0.06f),
        cx + perpX * halfW,
        cy + perpY * halfW,
      )
      strokePaint.color = Color.argb((74 - w * 28).coerceAtLeast(18), 210, 246, 255)
      strokePaint.strokeWidth = (koi.size * (0.026f - w * 0.007f)).coerceAtLeast(1.0f)
      canvas.drawPath(path, strokePaint)
    }
  }
}
