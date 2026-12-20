package com.example.engine

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

/**
 * Shared high-detail 3D isometric blocky toy-character renderer used across all 5 seasons.
 * Renders beveled multi-face boxes (lit top, base front, shaded side) with articulated limbs,
 * flowing ribbons, expressive faces, seasonal headwear, and activity-specific props.
 *
 * Reuses caller-owned Paint / Path / RectF objects to eliminate per-frame allocations.
 */
internal object BlockCharacterDrawer {

  enum class Headwear {
    NONE,
    WINTER_BEANIE,
    TET_KHAN_XEP,
    MID_AUTUMN_BAND,
    HALLOWEEN_WITCH_HAT,
    SUMMER_SUN_HAT,
  }

  enum class Footwear {
    ICE_SKATES,
    BOOTS,
    SANDALS,
  }

  enum class Pose {
    IDLE_WALK,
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
    CARRY_POT,
    HOLD_RED_ENVELOPE,
    DRUM_PLAY,
    CARRY_TABLE,
    HOLD_STAR_LANTERN,
    HOLD_KOI_LANTERN,
    HOLD_CANDY_BUCKET,
    HOLD_SHOVEL,
    CARRY_UMBRELLA,
    SWIM_FLOAT,
    VOLLEY_PLAY,
  }

  /** Draws a clean 3D box (front face + angled lit top + shaded side depth). */
  fun drawIsoBox(
    canvas: Canvas,
    left: Float,
    top: Float,
    right: Float,
    bottom: Float,
    depthX: Float,
    depthY: Float,
    frontColor: Int,
    fillPaint: Paint,
    strokePaint: Paint,
    path: Path,
    outlineAlpha: Int = 46,
    outlineWidth: Float = 0.85f,
  ) {
    val topColor = tintColor(frontColor, 1.22f)
    val sideColor = shadeColor(frontColor, 0.76f)

    // Top angled face
    path.reset()
    path.moveTo(left, top)
    path.lineTo(left + depthX, top - depthY)
    path.lineTo(right + depthX, top - depthY)
    path.lineTo(right, top)
    path.close()
    fillPaint.color = topColor
    canvas.drawPath(path, fillPaint)
    if (outlineAlpha > 0) {
      strokePaint.color = Color.argb(outlineAlpha, 34, 48, 66)
      strokePaint.strokeWidth = outlineWidth
      canvas.drawPath(path, strokePaint)
    }

    // Side shaded face (right side when depthX >= 0, left side otherwise)
    path.reset()
    if (depthX >= 0f) {
      path.moveTo(right, top)
      path.lineTo(right + depthX, top - depthY)
      path.lineTo(right + depthX, bottom - depthY)
      path.lineTo(right, bottom)
    } else {
      path.moveTo(left, top)
      path.lineTo(left + depthX, top - depthY)
      path.lineTo(left + depthX, bottom - depthY)
      path.lineTo(left, bottom)
    }
    path.close()
    fillPaint.color = sideColor
    canvas.drawPath(path, fillPaint)
    if (outlineAlpha > 0) {
      strokePaint.color = Color.argb(outlineAlpha, 34, 48, 66)
      strokePaint.strokeWidth = outlineWidth
      canvas.drawPath(path, strokePaint)
    }

    // Front face
    fillPaint.color = frontColor
    canvas.drawRect(left, top, right, bottom, fillPaint)

    // Crisp subtle top-edge specular bevel highlight
    strokePaint.color = Color.argb(82, 255, 255, 255)
    strokePaint.strokeWidth = outlineWidth.coerceAtLeast(0.8f)
    canvas.drawLine(left + 0.8f, top + 0.8f, right - 0.8f, top + 0.8f, strokePaint)

    if (outlineAlpha > 0) {
      strokePaint.color = Color.argb(outlineAlpha, 34, 48, 66)
      strokePaint.strokeWidth = outlineWidth
      canvas.drawRect(left, top, right, bottom, strokePaint)
    }
  }

  fun drawBlockCharacter(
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
    pantsColor: Int,
    hatColor: Int,
    scarfColorA: Int,
    scarfColorB: Int,
    hairColor: Int,
    slotIndex: Int,
    orbitPhase: Float,
    pose: Pose,
    headwear: Headwear,
    footwear: Footwear,
    timeSec: Float,
    stripeColor: Int,
    fillPaint: Paint,
    strokePaint: Paint,
    path: Path,
    rect: RectF,
    showScarf: Boolean = true,
  ) {
    val facing = if (cos(angle) >= 0f) 1f else -1f
    val spd = hypot(vx, vy)
    val moving = spd > 14f
    val inWater = pose == Pose.SWIM_FLOAT
    val bob =
      when {
        inWater -> sin(timeSec * 3.8f + slotIndex * 1.4f) * size * 0.05f
        pose == Pose.CHEER -> kotlin.math.abs(sin(timeSec * 7.5f + slotIndex)) * -size * 0.14f
        moving -> kotlin.math.abs(sin(stridePhase)) * -size * 0.055f
        else -> sin(timeSec * 2.8f + slotIndex) * size * 0.02f
      }
    val stride = if (moving && !inWater) sin(stridePhase) * size * 0.14f else 0f
    val tiltDeg = if (moving && !inWater) sin(stridePhase) * 4.5f * facing else 0f
    val depthX = -size * 0.11f
    val depthY = size * 0.08f

    // Ground/water soft angled shadow
    if (!inWater) {
      fillPaint.color = Color.argb(66, 36, 56, 82)
      canvas.save()
      canvas.translate(x + size * 0.14f, y + size * 0.34f)
      canvas.rotate(8f)
      rect.set(-size * 0.38f, -size * 0.12f, size * 0.44f, size * 0.14f)
      canvas.drawOval(rect, fillPaint)
      canvas.restore()
    }

    // Smooth curved two-tone flowing scarf ribbon behind neck
    if (showScarf && !inWater) {
      val backDir = -facing
      val nx0 = x + backDir * size * 0.14f
      val ny0 = y - size * 0.22f + bob
      val flutter = sin(timeSec * 5.2f + orbitPhase * 1.6f) * size * 0.085f
      val tailLen = size * (if (moving) 0.44f else 0.28f)
      val tipX = nx0 + backDir * tailLen
      val tipY = ny0 + size * 0.09f + flutter

      path.reset()
      path.moveTo(nx0, ny0 - size * 0.055f)
      path.quadTo(nx0 + backDir * tailLen * 0.5f, ny0 - size * 0.04f - flutter * 0.45f, tipX, tipY - size * 0.025f)
      path.lineTo(tipX, tipY + size * 0.045f)
      path.quadTo(nx0 + backDir * tailLen * 0.5f, ny0 + size * 0.07f - flutter * 0.45f, nx0, ny0 + size * 0.055f)
      path.close()
      fillPaint.color = scarfColorA
      canvas.drawPath(path, fillPaint)

      // Contrasting scarf tip stripe
      fillPaint.color = scarfColorB
      canvas.drawCircle(tipX - backDir * size * 0.05f, tipY + size * 0.01f, size * 0.04f, fillPaint)
    }

    canvas.save()
    canvas.translate(x, y + bob)
    canvas.rotate(tiltDeg)
    canvas.scale(facing, 1f)

    // Back 3D arm
    drawBlockArm(
      canvas = canvas,
      side = -1f,
      size = size,
      coatColor = shadeColor(coatColor, 0.88f),
      trimColor = trimColor,
      pose = pose,
      moving = moving,
      stridePhase = stridePhase,
      timeSec = timeSec,
      slotIndex = slotIndex,
      depthX = depthX * 0.7f,
      depthY = depthY * 0.7f,
      fillPaint = fillPaint,
      strokePaint = strokePaint,
      path = path,
    )

    // 3D blocky legs & footwear (skip submerged legs when floating in swim ring)
    if (!inWater) {
      val legW = size * 0.12f
      val legTop = size * 0.08f
      val legBot = size * 0.26f
      // Back leg
      drawIsoBox(
        canvas, -size * 0.16f - stride, legTop, -size * 0.16f + legW - stride, legBot,
        depthX * 0.65f, depthY * 0.65f, shadeColor(pantsColor, 0.9f), fillPaint, strokePaint, path, 40, 0.75f,
      )
      // Front leg
      drawIsoBox(
        canvas, size * 0.04f + stride, legTop, size * 0.04f + legW + stride, legBot,
        depthX * 0.65f, depthY * 0.65f, pantsColor, fillPaint, strokePaint, path, 40, 0.75f,
      )
      // Boots / sandals / ice skate blades
      when (footwear) {
        Footwear.ICE_SKATES -> {
          // Dark boot blocks + crisp metallic silver-blue blades
          drawIsoBox(
            canvas, -size * 0.19f - stride, size * 0.22f, -size * 0.01f - stride, size * 0.30f,
            depthX * 0.55f, depthY * 0.5f, Color.rgb(48, 56, 68), fillPaint, strokePaint, path, 48, 0.75f,
          )
          drawIsoBox(
            canvas, size * 0.02f + stride, size * 0.22f, size * 0.20f + stride, size * 0.30f,
            depthX * 0.55f, depthY * 0.5f, Color.rgb(48, 56, 68), fillPaint, strokePaint, path, 48, 0.75f,
          )
          strokePaint.color = Color.rgb(228, 244, 255)
          strokePaint.strokeWidth = 2.0f
          canvas.drawLine(-size * 0.21f - stride, size * 0.32f, size * 0.02f - stride, size * 0.32f, strokePaint)
          canvas.drawLine(0f + stride, size * 0.32f, size * 0.24f + stride, size * 0.32f, strokePaint)
        }
        Footwear.BOOTS -> {
          drawIsoBox(
            canvas, -size * 0.19f - stride, size * 0.23f, -size * 0.01f - stride, size * 0.31f,
            depthX * 0.55f, depthY * 0.5f, Color.rgb(58, 46, 42), fillPaint, strokePaint, path, 46, 0.75f,
          )
          drawIsoBox(
            canvas, size * 0.02f + stride, size * 0.23f, size * 0.20f + stride, size * 0.31f,
            depthX * 0.55f, depthY * 0.5f, Color.rgb(58, 46, 42), fillPaint, strokePaint, path, 46, 0.75f,
          )
        }
        Footwear.SANDALS -> {
          fillPaint.color = Color.rgb(228, 178, 128)
          canvas.drawRect(-size * 0.18f - stride, size * 0.26f, -size * 0.02f - stride, size * 0.31f, fillPaint)
          canvas.drawRect(size * 0.02f + stride, size * 0.26f, size * 0.18f + stride, size * 0.31f, fillPaint)
        }
      }
    }

    // Main 3D blocky torso
    val torsoTop = -size * 0.24f
    val torsoBot = if (inWater) size * 0.05f else size * 0.12f
    val torsoHalfW = size * 0.22f
    drawIsoBox(
      canvas, -torsoHalfW, torsoTop, torsoHalfW, torsoBot,
      depthX, depthY, coatColor, fillPaint, strokePaint, path, 52, 0.85f,
    )

    // Chest detailing: zipper, trim belt, or jersey stripe
    fillPaint.color = trimColor
    canvas.drawRect(-torsoHalfW, torsoBot - size * 0.08f, torsoHalfW, torsoBot, fillPaint)
    fillPaint.color = Color.argb(65, 255, 255, 255)
    canvas.drawRect(-size * 0.02f, torsoTop + size * 0.04f, size * 0.02f, torsoBot - size * 0.08f, fillPaint)

    if (pose == Pose.HOCKEY_PLAY || pose == Pose.HOCKEY_CARRY) {
      fillPaint.color = stripeColor
      canvas.drawRect(-torsoHalfW, -size * 0.09f, torsoHalfW, -size * 0.01f, fillPaint)
    }
    if (showScarf && !inWater) {
      drawIsoBox(
        canvas, -torsoHalfW * 1.04f, torsoTop - size * 0.06f, torsoHalfW * 1.04f, torsoTop + size * 0.04f,
        depthX * 0.9f, depthY * 0.7f, scarfColorA, fillPaint, strokePaint, path, 42, 0.75f,
      )
    }

    // Bright bobbing inflatable swim ring around waist when SWIM_FLOAT!
    if (inWater) {
      fillPaint.color = Color.argb(66, 8, 72, 104)
      rect.set(-size * 0.42f, -size * 0.02f, size * 0.46f, size * 0.20f)
      canvas.drawOval(rect, fillPaint)
      strokePaint.color = stripeColor
      strokePaint.strokeWidth = size * 0.14f
      rect.set(-size * 0.34f, -size * 0.08f, size * 0.34f, size * 0.12f)
      canvas.drawOval(rect, strokePaint)
      strokePaint.color = Color.WHITE
      strokePaint.strokeWidth = 2.4f
      canvas.drawArc(rect, 195f, 70f, false, strokePaint)
    }

    // 3D blocky head with layered hair, blush & crisp expressive eyes
    val headHalf = size * 0.21f
    val headBot = -size * 0.27f
    val headTop = headBot - size * 0.36f
    drawIsoBox(
      canvas, -headHalf, headTop, headHalf, headBot,
      depthX * 0.96f, depthY * 0.96f, Color.rgb(248, 216, 188), fillPaint, strokePaint, path, 50, 0.85f,
    )

    // Side & top blocky hair
    fillPaint.color = hairColor
    canvas.drawRect(-headHalf, headTop, -headHalf * 0.32f, headBot - size * 0.05f, fillPaint)
    canvas.drawRect(-headHalf, headTop, headHalf, headTop + size * 0.09f, fillPaint)
    // Cute bangs
    canvas.drawRect(headHalf * 0.08f, headTop + size * 0.08f, headHalf * 0.65f, headTop + size * 0.14f, fillPaint)

    // Warm rosy cheek & crisp expressive eye (with tiny white sparkle!)
    fillPaint.color = Color.argb(115, 240, 126, 134)
    canvas.drawRect(headHalf * 0.16f, headBot - size * 0.12f, headHalf * 0.56f, headBot - size * 0.06f, fillPaint)
    fillPaint.color = Color.rgb(30, 28, 36)
    val eyeR = (size * 0.036f).coerceAtLeast(1.8f)
    canvas.drawRect(headHalf * 0.10f - eyeR, headBot - size * 0.19f, headHalf * 0.10f + eyeR, headBot - size * 0.12f, fillPaint)
    canvas.drawRect(headHalf * 0.68f - eyeR, headBot - size * 0.19f, headHalf * 0.68f + eyeR, headBot - size * 0.12f, fillPaint)
    fillPaint.color = Color.WHITE
    canvas.drawCircle(headHalf * 0.10f - eyeR * 0.35f, headBot - size * 0.175f, (eyeR * 0.38f).coerceAtLeast(0.8f), fillPaint)
    canvas.drawCircle(headHalf * 0.68f - eyeR * 0.35f, headBot - size * 0.175f, (eyeR * 0.38f).coerceAtLeast(0.8f), fillPaint)

    // Seasonal 3D blocky headwear
    drawHeadwear(canvas, headwear, headHalf, headTop, depthX, depthY, hatColor, fillPaint, strokePaint, path, rect)

    // Front 3D articulated arm + held props!
    drawBlockArm(
      canvas = canvas,
      side = 1f,
      size = size,
      coatColor = coatColor,
      trimColor = trimColor,
      pose = pose,
      moving = moving,
      stridePhase = stridePhase,
      timeSec = timeSec,
      slotIndex = slotIndex,
      depthX = depthX * 0.7f,
      depthY = depthY * 0.7f,
      fillPaint = fillPaint,
      strokePaint = strokePaint,
      path = path,
    )

    // Detailed front handheld props matching pose
    drawHeldProp(
      canvas = canvas,
      pose = pose,
      size = size,
      trimColor = trimColor,
      stripeColor = stripeColor,
      timeSec = timeSec,
      slotIndex = slotIndex,
      depthX = depthX * 0.65f,
      depthY = depthY * 0.65f,
      fillPaint = fillPaint,
      strokePaint = strokePaint,
      path = path,
      rect = rect,
    )

    canvas.restore()
  }

  private fun drawHeadwear(
    canvas: Canvas,
    headwear: Headwear,
    headHalf: Float,
    headTop: Float,
    depthX: Float,
    depthY: Float,
    hatColor: Int,
    fillPaint: Paint,
    strokePaint: Paint,
    path: Path,
    rect: RectF,
  ) {
    when (headwear) {
      Headwear.WINTER_BEANIE -> {
        val rimH = headHalf * 0.38f
        // Main ribbed knit dome block
        drawIsoBox(
          canvas, -headHalf * 1.06f, headTop - headHalf * 0.62f, headHalf * 1.06f, headTop + headHalf * 0.14f,
          depthX * 0.96f, depthY * 0.9f, hatColor, fillPaint, strokePaint, path, 48, 0.8f,
        )
        // Turned cuff band
        drawIsoBox(
          canvas, -headHalf * 1.10f, headTop - rimH * 0.52f, headHalf * 1.10f, headTop + rimH * 0.52f,
          depthX * 0.96f, depthY * 0.65f, shadeColor(hatColor, 0.78f), fillPaint, strokePaint, path, 44, 0.75f,
        )
        // Crisp blocky white pom-pom cube on top
        val pom = headHalf * 0.28f
        drawIsoBox(
          canvas, -pom + depthX * 0.4f, headTop - headHalf * 1.04f, pom + depthX * 0.4f, headTop - headHalf * 0.56f,
          depthX * 0.45f, depthY * 0.45f, Color.rgb(246, 251, 255), fillPaint, strokePaint, path, 36, 0.7f,
        )
      }
      Headwear.TET_KHAN_XEP -> {
        // Traditional Vietnamese festive headpiece block + gold emblem
        drawIsoBox(
          canvas, -headHalf * 1.08f, headTop - headHalf * 0.48f, headHalf * 1.08f, headTop + headHalf * 0.18f,
          depthX * 0.95f, depthY * 0.85f, hatColor, fillPaint, strokePaint, path, 95, 1.1f,
        )
        fillPaint.color = Color.rgb(255, 218, 86)
        canvas.drawCircle(headHalf * 0.12f, headTop - headHalf * 0.16f, headHalf * 0.18f, fillPaint)
      }
      Headwear.MID_AUTUMN_BAND -> {
        // Festive twilight headband with tiny gold star
        drawIsoBox(
          canvas, -headHalf * 1.06f, headTop - headHalf * 0.12f, headHalf * 1.06f, headTop + headHalf * 0.24f,
          depthX * 0.95f, depthY * 0.6f, hatColor, fillPaint, strokePaint, path, 85, 1.0f,
        )
        fillPaint.color = Color.rgb(255, 224, 102)
        canvas.drawCircle(headHalf * 0.25f, headTop + headHalf * 0.06f, headHalf * 0.16f, fillPaint)
      }
      Headwear.HALLOWEEN_WITCH_HAT -> {
        // Wide brim block + tall angled pointed witch cone
        drawIsoBox(
          canvas, -headHalf * 1.48f, headTop - headHalf * 0.08f, headHalf * 1.48f, headTop + headHalf * 0.14f,
          depthX, depthY * 0.65f, hatColor, fillPaint, strokePaint, path, 110, 1.1f,
        )
        path.reset()
        path.moveTo(-headHalf * 0.86f, headTop - headHalf * 0.06f)
        path.lineTo(headHalf * 0.86f, headTop - headHalf * 0.06f)
        path.lineTo(-headHalf * 0.22f, headTop - headHalf * 1.72f)
        path.close()
        fillPaint.color = tintColor(hatColor, 1.12f)
        canvas.drawPath(path, fillPaint)
        strokePaint.color = Color.argb(115, 22, 16, 36)
        strokePaint.strokeWidth = 1.2f
        canvas.drawPath(path, strokePaint)
        // Bright orange hat buckle band
        fillPaint.color = Color.rgb(246, 138, 48)
        canvas.drawRect(-headHalf * 0.82f, headTop - headHalf * 0.26f, headHalf * 0.82f, headTop - headHalf * 0.06f, fillPaint)
      }
      Headwear.SUMMER_SUN_HAT -> {
        // Wide straw sun hat brim + ribboned crown block
        drawIsoBox(
          canvas, -headHalf * 1.52f, headTop - headHalf * 0.08f, headHalf * 1.52f, headTop + headHalf * 0.14f,
          depthX, depthY * 0.6f, hatColor, fillPaint, strokePaint, path, 95, 1.0f,
        )
        drawIsoBox(
          canvas, -headHalf * 0.92f, headTop - headHalf * 0.64f, headHalf * 0.92f, headTop - headHalf * 0.06f,
          depthX * 0.85f, depthY * 0.7f, tintColor(hatColor, 1.06f), fillPaint, strokePaint, path, 95, 1.0f,
        )
        fillPaint.color = Color.rgb(42, 168, 214)
        canvas.drawRect(-headHalf * 0.92f, headTop - headHalf * 0.26f, headHalf * 0.92f, headTop - headHalf * 0.08f, fillPaint)
      }
      Headwear.NONE -> Unit
    }
  }

  private fun drawBlockArm(
    canvas: Canvas,
    side: Float,
    size: Float,
    coatColor: Int,
    trimColor: Int,
    pose: Pose,
    moving: Boolean,
    stridePhase: Float,
    timeSec: Float,
    slotIndex: Int,
    depthX: Float,
    depthY: Float,
    fillPaint: Paint,
    strokePaint: Paint,
    path: Path,
  ) {
    val swing = if (moving) sin(stridePhase) * size * 0.10f * side else 0f
    val armX: Float
    val armY: Float
    when (pose) {
      Pose.CHEER -> {
        val wave = sin(timeSec * 10f + slotIndex) * size * 0.07f
        armX = side * size * 0.28f
        armY = -size * 0.42f + wave
      }
      Pose.WARM_HANDS -> {
        val rub = sin(timeSec * 8f + slotIndex) * size * 0.03f
        armX = size * (0.24f + side * 0.04f)
        armY = -size * 0.10f + rub * side
      }
      Pose.PAT_BUILD -> {
        val pat = sin(timeSec * 9f + slotIndex) * size * 0.07f
        armX = size * 0.28f
        armY = -size * 0.12f + pat * side
      }
      Pose.CARRY_BRICK, Pose.CARRY_POT, Pose.CARRY_TABLE, Pose.CARRY_UMBRELLA -> {
        armX = size * (0.22f + side * 0.05f)
        armY = -size * 0.14f
      }
      Pose.HOLD_KITE_SPOOL, Pose.HOLD_STAR_LANTERN, Pose.HOLD_KOI_LANTERN -> {
        armX = if (side > 0f) size * 0.28f else -size * 0.26f
        armY = if (side > 0f) -size * 0.26f else -size * 0.04f
      }
      Pose.HOLD_AUGER -> {
        val crank = sin(timeSec * 11f) * size * 0.06f
        armX = size * (0.24f + side * 0.07f) + crank * side
        armY = -size * 0.18f
      }
      else -> {
        armX = side * size * 0.28f
        armY = -size * 0.08f + swing
      }
    }
    val w = size * 0.095f
    val h = size * 0.20f
    drawIsoBox(
      canvas, armX - w * 0.5f, armY, armX + w * 0.5f, armY + h,
      depthX, depthY, coatColor, fillPaint, strokePaint, path, 44, 0.75f,
    )
    // Mitten / hand cube at wrist
    fillPaint.color = trimColor
    canvas.drawRect(armX - w * 0.45f, armY + h - size * 0.06f, armX + w * 0.45f, armY + h + size * 0.02f, fillPaint)
  }

  private fun drawHeldProp(
    canvas: Canvas,
    pose: Pose,
    size: Float,
    trimColor: Int,
    stripeColor: Int,
    timeSec: Float,
    slotIndex: Int,
    depthX: Float,
    depthY: Float,
    fillPaint: Paint,
    strokePaint: Paint,
    path: Path,
    rect: RectF,
  ) {
    when (pose) {
      Pose.CARRY_BRICK -> {
        // Neat compact stack of 2 cozy clay bricks tucked in front of chest
        drawIsoBox(
          canvas, size * 0.16f, -size * 0.08f, size * 0.44f, size * 0.03f,
          depthX * 0.55f, depthY * 0.5f, Color.rgb(198, 108, 76), fillPaint, strokePaint, path, 54, 0.75f,
        )
        drawIsoBox(
          canvas, size * 0.18f, -size * 0.19f, size * 0.42f, -size * 0.08f,
          depthX * 0.55f, depthY * 0.5f, Color.rgb(214, 126, 90), fillPaint, strokePaint, path, 54, 0.75f,
        )
      }
      Pose.PAT_BUILD -> {
        val pat = sin(timeSec * 9f + slotIndex) * size * 0.07f
        strokePaint.color = Color.rgb(186, 200, 214)
        strokePaint.strokeWidth = 3.2f
        canvas.drawLine(size * 0.30f, -size * 0.06f + pat, size * 0.56f, -size * 0.10f + pat, strokePaint)
      }
      Pose.WARM_HANDS -> {
        if (slotIndex % 2 == 0) {
          drawIsoBox(
            canvas, size * 0.24f, -size * 0.14f, size * 0.42f, size * 0.04f,
            depthX * 0.6f, depthY * 0.6f, Color.rgb(222, 76, 78), fillPaint, strokePaint, path, 95, 1.0f,
          )
        }
      }
      Pose.HOCKEY_PLAY, Pose.HOCKEY_CARRY -> {
        val wave = if (pose == Pose.HOCKEY_PLAY) sin(timeSec * 9f + slotIndex) * size * 0.05f else 0f
        strokePaint.color = Color.rgb(138, 92, 54)
        strokePaint.strokeWidth = 3.2f
        val bx = size * 0.54f + wave
        val by = size * 0.31f
        canvas.drawLine(size * 0.22f, -size * 0.02f, bx, by, strokePaint)
        strokePaint.color = stripeColor
        strokePaint.strokeWidth = 4.0f
        canvas.drawLine(bx, by, bx + size * 0.24f, by + size * 0.01f, strokePaint)
      }
      Pose.HOLD_KITE_SPOOL -> {
        drawIsoBox(
          canvas, size * 0.26f, -size * 0.28f, size * 0.44f, -size * 0.12f,
          depthX * 0.6f, depthY * 0.6f, Color.rgb(198, 146, 92), fillPaint, strokePaint, path, 95, 1.0f,
        )
      }
      Pose.ROLL_SNOWBALL -> {
        val r = size * 0.24f
        fillPaint.color = Color.rgb(248, 252, 255)
        canvas.drawCircle(size * 0.54f, size * 0.10f, r, fillPaint)
        strokePaint.color = Color.argb(120, 96, 152, 198)
        strokePaint.strokeWidth = 1.4f
        canvas.drawCircle(size * 0.54f, size * 0.10f, r, strokePaint)
      }
      Pose.HOLD_RED_ENVELOPE -> {
        drawIsoBox(
          canvas, size * 0.24f, -size * 0.14f, size * 0.46f, size * 0.10f,
          depthX * 0.5f, depthY * 0.4f, Color.rgb(228, 52, 56), fillPaint, strokePaint, path, 100, 1.0f,
        )
        fillPaint.color = Color.rgb(255, 218, 86)
        canvas.drawCircle(size * 0.35f, -size * 0.02f, size * 0.045f, fillPaint)
      }
      Pose.DRUM_PLAY -> {
        val beat = sin(timeSec * 14f + slotIndex) * size * 0.06f
        strokePaint.color = Color.rgb(118, 72, 42)
        strokePaint.strokeWidth = 2.6f
        canvas.drawLine(size * 0.22f, -size * 0.06f, size * 0.48f, -size * 0.18f + beat, strokePaint)
        fillPaint.color = Color.rgb(246, 214, 102)
        canvas.drawCircle(size * 0.48f, -size * 0.18f + beat, size * 0.05f, fillPaint)
      }
      Pose.HOLD_STAR_LANTERN -> {
        val lx = size * 0.52f
        val ly = -size * 0.12f + sin(timeSec * 3.2f + slotIndex) * 4f
        strokePaint.color = Color.rgb(122, 78, 46)
        strokePaint.strokeWidth = 2.2f
        canvas.drawLine(size * 0.24f, -size * 0.18f, lx, ly - size * 0.16f, strokePaint)
        strokePaint.strokeWidth = 1.4f
        canvas.drawLine(lx, ly - size * 0.16f, lx, ly, strokePaint)
        fillPaint.color = Color.argb(68, 255, 206, 86)
        canvas.drawCircle(lx, ly, size * 0.34f, fillPaint)
        fillPaint.color = Color.rgb(255, 210, 74)
        path.reset()
        for (k in 0..9) {
          val rad = if (k % 2 == 0) size * 0.18f else size * 0.08f
          val a = (k / 10f) * (2f * PI.toFloat()) - PI.toFloat() / 2f
          val px = lx + cos(a) * rad
          val py = ly + sin(a) * rad
          if (k == 0) path.moveTo(px, py) else path.lineTo(px, py)
        }
        path.close()
        canvas.drawPath(path, fillPaint)
      }
      Pose.HOLD_KOI_LANTERN -> {
        val lx = size * 0.52f
        val ly = -size * 0.12f + cos(timeSec * 3.2f + slotIndex) * 4f
        strokePaint.color = Color.rgb(122, 78, 46)
        strokePaint.strokeWidth = 2.2f
        canvas.drawLine(size * 0.24f, -size * 0.18f, lx, ly - size * 0.12f, strokePaint)
        fillPaint.color = Color.argb(68, 255, 134, 82)
        canvas.drawCircle(lx, ly, size * 0.32f, fillPaint)
        fillPaint.color = Color.rgb(246, 98, 72)
        rect.set(lx - size * 0.18f, ly - size * 0.11f, lx + size * 0.14f, ly + size * 0.11f)
        canvas.drawOval(rect, fillPaint)
        path.reset()
        path.moveTo(lx + size * 0.12f, ly)
        path.lineTo(lx + size * 0.26f, ly - size * 0.10f)
        path.lineTo(lx + size * 0.26f, ly + size * 0.10f)
        path.close()
        canvas.drawPath(path, fillPaint)
      }
      Pose.HOLD_CANDY_BUCKET -> {
        drawIsoBox(
          canvas, size * 0.22f, -size * 0.04f, size * 0.46f, size * 0.18f,
          depthX * 0.6f, depthY * 0.5f, Color.rgb(242, 128, 44), fillPaint, strokePaint, path, 100, 1.0f,
        )
        fillPaint.color = Color.rgb(255, 224, 96)
        canvas.drawRect(size * 0.26f, -size * 0.08f, size * 0.42f, -size * 0.04f, fillPaint)
      }
      Pose.HOLD_SHOVEL -> {
        val dig = sin(timeSec * 8f + slotIndex) * size * 0.08f
        strokePaint.color = Color.rgb(168, 122, 74)
        strokePaint.strokeWidth = 2.6f
        canvas.drawLine(size * 0.22f, -size * 0.08f, size * 0.50f, size * 0.18f + dig, strokePaint)
        fillPaint.color = Color.rgb(232, 78, 82)
        canvas.drawRect(size * 0.44f, size * 0.14f + dig, size * 0.58f, size * 0.28f + dig, fillPaint)
      }
      Pose.CARRY_UMBRELLA -> {
        strokePaint.color = Color.rgb(142, 104, 68)
        strokePaint.strokeWidth = 3.2f
        canvas.drawLine(size * 0.26f, size * 0.18f, size * 0.34f, -size * 0.48f, strokePaint)
        fillPaint.color = stripeColor
        path.reset()
        path.moveTo(size * 0.34f, -size * 0.52f)
        path.lineTo(size * 0.16f, -size * 0.18f)
        path.lineTo(size * 0.44f, -size * 0.16f)
        path.close()
        canvas.drawPath(path, fillPaint)
      }
      Pose.CARRY_POT -> {
        drawIsoBox(
          canvas, size * 0.20f, -size * 0.12f, size * 0.52f, size * 0.12f,
          depthX * 0.65f, depthY * 0.6f, Color.rgb(188, 72, 54), fillPaint, strokePaint, path, 95, 1.0f,
        )
        fillPaint.color = stripeColor
        canvas.drawCircle(size * 0.36f, -size * 0.24f, size * 0.14f, fillPaint)
      }
      Pose.CARRY_TABLE -> {
        drawIsoBox(
          canvas, size * 0.20f, -size * 0.12f, size * 0.62f, -size * 0.02f,
          depthX * 0.7f, depthY * 0.7f, Color.rgb(148, 92, 56), fillPaint, strokePaint, path, 95, 1.0f,
        )
      }
      else -> Unit
    }
  }

  fun tintColor(color: Int, factor: Float): Int {
    val r = (Color.red(color) * factor).toInt().coerceIn(0, 255)
    val g = (Color.green(color) * factor).toInt().coerceIn(0, 255)
    val b = (Color.blue(color) * factor).toInt().coerceIn(0, 255)
    return Color.rgb(r, g, b)
  }

  fun shadeColor(color: Int, factor: Float): Int = tintColor(color, factor)
}
