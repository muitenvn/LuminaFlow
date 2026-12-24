package com.example.engine

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import com.example.engine.BlockCharacterDrawer.Footwear
import com.example.engine.BlockCharacterDrawer.Headwear
import com.example.engine.BlockCharacterDrawer.Pose
import com.example.model.SeasonalEvent
import com.example.model.WallpaperConfig
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.random.Random

/**
 * Upgraded 3-chapter story-driven festival renderer for Tết, Trung thu, Halloween, and Summer Beach.
 * Matches the Winter world's relaxed 28s pacing, true off-screen entry/exit, actor separation,
 * and shared high-detail 3D blocky characters & props via BlockCharacterDrawer.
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

  private var activeEvent: SeasonalEvent = SeasonalEvent.TET_NEW_YEAR
  private var chapterIndex = 0
  private var chapterTime = 0f
  private val chapterDuration = 28.0f

  private var propProgress = 0f
  private var steamTimer = 0f
  private var skyLanternSpawnTimer = 0f

  // Summer beach volleyball physics
  private var ballT = 0f
  private var ballFromIdx = 0
  private var ballToIdx = 1

  // Ambient floating items
  private var ambientCount = 30
  private val ambX = FloatArray(48)
  private val ambY = FloatArray(48)
  private val ambVx = FloatArray(48)
  private val ambVy = FloatArray(48)
  private val ambSize = FloatArray(48)
  private val ambPhase = FloatArray(48)
  private val ambType = IntArray(48)

  // Blocky festival actors with off-screen entry/exit & separation steering
  private class FestivalActor(
    var x: Float,
    var y: Float,
    var vx: Float,
    var vy: Float,
    var angle: Float,
    var speed: Float,
    var stridePhase: Float,
    var slot: Int,
    var pose: Pose = Pose.IDLE_WALK,
  )

  private val actorCount = 5
  private val actors = Array(actorCount) { i ->
    FestivalActor(-120f, 300f, 0f, 0f, if (i % 2 == 0) 0f else PI.toFloat(), 95f, i * 1.1f, i)
  }
  private val drawOrder = IntArray(actorCount) { it }

  // Interactive burst particles (fireworks / sky lanterns / ghost wisps / foam splashes / steam)
  private val maxBursts = 110
  private val bX = FloatArray(maxBursts)
  private val bY = FloatArray(maxBursts)
  private val bVx = FloatArray(maxBursts)
  private val bVy = FloatArray(maxBursts)
  private val bR = FloatArray(maxBursts)
  private val bAge = FloatArray(maxBursts)
  private val bMaxAge = FloatArray(maxBursts)
  private val bColor = IntArray(maxBursts)
  private val bKind = IntArray(maxBursts) // 0=spark, 1=rising lantern, 2=water ring, 3=soft steam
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

    ambientCount = (28 * density).toInt().coerceIn(16, 44)
    for (i in 0 until ambientCount) {
      ambX[i] = rng.nextFloat() * width
      ambY[i] = rng.nextFloat() * height
      ambVx[i] = (rng.nextFloat() - 0.5f) * 26f
      ambVy[i] = 14f + rng.nextFloat() * 22f
      ambSize[i] = 3f + rng.nextFloat() * 4.5f
      ambPhase[i] = rng.nextFloat() * 6.28f
      ambType[i] = i % 3
    }

    val baseDim = minOf(width, height)
    for (i in 0 until actorCount) {
      actors[i].speed = baseDim * (0.145f + (i % 3) * 0.015f)
    }
    placeActorsOffscreen(width, height)
    for (i in 0 until maxBursts) bAge[i] = 999f
  }

  private fun placeActorsOffscreen(width: Float, height: Float) {
    val offMargin = minOf(width, height) * 0.30f
    for (i in 0 until actorCount) {
      actors[i].x = if (i % 2 == 0) -offMargin - i * 18f else width + offMargin + i * 18f
      actors[i].y = height * (0.68f + (i % 3) * 0.05f)
      actors[i].vx = 0f
      actors[i].vy = 0f
      actors[i].angle = if (i % 2 == 0) 0f else PI.toFloat()
    }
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
          pushBurst(x, y, cos(a) * spd, sin(a) * spd, 3.4f, 0.9f + rng.nextFloat() * 0.4f, colors[i % colors.size], 0)
        }
      }
      SeasonalEvent.MID_AUTUMN -> {
        pushBurst(x, y, (rng.nextFloat() - 0.5f) * 18f, -46f - rng.nextFloat() * 24f, 14f, 5.2f, Color.rgb(255, 198, 92), 1)
        for (i in 0..5) {
          val a = rng.nextFloat() * 6.28f
          pushBurst(x, y, cos(a) * 38f, sin(a) * 38f - 14f, 2.6f, 0.85f, Color.rgb(255, 232, 152), 0)
        }
      }
      SeasonalEvent.HALLOWEEN -> {
        val cols = intArrayOf(Color.rgb(255, 152, 54), Color.rgb(122, 238, 168), Color.rgb(220, 176, 255))
        for (i in 0..12) {
          val a = rng.nextFloat() * 6.28f
          val spd = 48f + rng.nextFloat() * 72f
          pushBurst(x, y, cos(a) * spd, sin(a) * spd - 18f, 3.8f, 1.15f + rng.nextFloat() * 0.4f, cols[i % cols.size], 0)
        }
      }
      SeasonalEvent.SUMMER_BEACH -> {
        pushBurst(x, y, 0f, 0f, 10f, 1.0f, Color.WHITE, 2)
        for (i in 0..9) {
          val a = rng.nextFloat() * 6.28f
          val spd = 55f + rng.nextFloat() * 68f
          pushBurst(x, y, cos(a) * spd, sin(a) * spd, 2.8f, 0.7f, Color.rgb(235, 252, 255), 0)
        }
      }
      else -> Unit
    }
  }

  fun onDrag(x: Float, y: Float, event: SeasonalEvent) {
    if (rng.nextFloat() > 0.35f) return
    when (event) {
      SeasonalEvent.TET_NEW_YEAR ->
        pushBurst(x, y, (rng.nextFloat() - 0.5f) * 30f, -24f + rng.nextFloat() * 18f, 3.0f, 0.75f, Color.rgb(255, 214, 92), 0)
      SeasonalEvent.MID_AUTUMN ->
        pushBurst(x, y, (rng.nextFloat() - 0.5f) * 14f, -34f, 10f, 2.8f, Color.rgb(255, 204, 108), 1)
      SeasonalEvent.HALLOWEEN ->
        pushBurst(x, y, (rng.nextFloat() - 0.5f) * 28f, -28f, 3.2f, 0.9f, Color.rgb(122, 240, 174), 0)
      SeasonalEvent.SUMMER_BEACH ->
        pushBurst(x, y, 0f, 0f, 8f, 0.8f, Color.argb(225, 255, 255, 255), 2)
      else -> Unit
    }
  }

  private fun pushBurst(x: Float, y: Float, vx: Float, vy: Float, r: Float, maxAge: Float, color: Int, kind: Int) {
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
    val baseDim = minOf(width, height)

    if (event != activeEvent) {
      activeEvent = event
      chapterIndex = 0
      chapterTime = 0f
      propProgress = 0f
      placeActorsOffscreen(width, height)
    }

    chapterTime += dt * speedMul
    if (chapterTime >= chapterDuration) {
      chapterTime = 0f
      chapterIndex = (chapterIndex + 1) % 3
      propProgress = 0f
      placeActorsOffscreen(width, height)
    }

    when (event) {
      SeasonalEvent.TET_NEW_YEAR -> updateTet(dt, width, height, baseDim, speedMul)
      SeasonalEvent.MID_AUTUMN -> updateMidAutumn(dt, width, height, baseDim, speedMul)
      SeasonalEvent.HALLOWEEN -> updateHalloween(dt, width, height, baseDim, speedMul)
      SeasonalEvent.SUMMER_BEACH -> updateSummer(dt, width, height, baseDim, speedMul)
      else -> Unit
    }

    // Hard positional pass guarantees actors never clip through each other or solid festival props
    resolveFestivalCollisions(width, height, baseDim, event)

    // Update ambient items
    for (i in 0 until ambientCount) {
      ambPhase[i] += dt * 1.6f * speedMul
      if (event == SeasonalEvent.MID_AUTUMN || event == SeasonalEvent.HALLOWEEN) {
        ambX[i] += sin(ambPhase[i]) * 16f * dt
        ambY[i] -= ambVy[i] * 0.42f * dt * speedMul
        if (ambY[i] < -18f) {
          ambY[i] = height + 14f
          ambX[i] = rng.nextFloat() * width
        }
      } else {
        ambX[i] += (ambVx[i] + sin(ambPhase[i]) * 18f) * dt * speedMul
        ambY[i] += ambVy[i] * dt * speedMul
        if (ambY[i] > height + 18f) {
          ambY[i] = -14f
          ambX[i] = rng.nextFloat() * width
        }
      }
      if (ambX[i] < -16f) ambX[i] = width + 14f
      if (ambX[i] > width + 16f) ambX[i] = -14f
    }

    for (i in 0 until maxBursts) {
      if (bAge[i] < bMaxAge[i]) {
        bAge[i] += dt
        when (bKind[i]) {
          0 -> {
            bVx[i] *= 0.95f
            bVy[i] = bVy[i] * 0.95f + (if (event == SeasonalEvent.TET_NEW_YEAR) 32f else 0f) * dt
          }
          1 -> bX[i] += sin(bAge[i] * 2.2f + i) * 16f * dt
          2 -> bR[i] += 70f * dt
          3 -> bX[i] += sin(bAge[i] * 4.5f + i) * 12f * dt
        }
        bX[i] += bVx[i] * dt
        bY[i] += bVy[i] * dt
      }
    }
  }

  private fun updateTet(dt: Float, width: Float, height: Float, baseDim: Float, speedMul: Float) {
    val t = chapterTime
    val off = baseDim * 0.34f
    val groundY = height * 0.72f
    when (chapterIndex) {
      0 -> {
        // Ch 0: Carry peach (đào) & apricot (mai) pots in, admire & hang lanterns, then pack out
        when {
          t < 6.0f -> {
            propProgress = ((t - 3.5f) / 2.5f).coerceIn(0f, 1f)
            steer(actors[0], width * 0.25f, groundY, width * 0.5f, groundY, dt, baseDim, 0.9f * speedMul, Pose.CARRY_POT)
            steer(actors[1], width * 0.75f, groundY, width * 0.5f, groundY, dt, baseDim, 0.9f * speedMul, Pose.CARRY_POT)
            steer(actors[2], width * 0.42f, groundY + 12f, width * 0.5f, groundY, dt, baseDim, 0.85f * speedMul, Pose.HOLD_RED_ENVELOPE)
            steer(actors[3], width * 0.58f, groundY + 10f, width * 0.5f, groundY, dt, baseDim, 0.85f * speedMul, Pose.HOLD_RED_ENVELOPE)
            steer(actors[4], -off, groundY, -off, groundY, dt, baseDim, 0.8f, Pose.IDLE_WALK)
          }
          t < 21.5f -> {
            propProgress = 1f
            for (i in 0..3) {
              val sway = sin(t * 0.7f + i * 1.6f) * width * 0.055f
              val tx = width * (0.24f + i * 0.17f) + sway
              steer(actors[i], tx, groundY + (i % 2) * 14f, width * 0.5f, groundY, dt, baseDim, 0.65f * speedMul, if (i % 2 == 0) Pose.HOLD_RED_ENVELOPE else Pose.CHEER)
            }
            steer(actors[4], -off, groundY, -off, groundY, dt, baseDim, 0.8f, Pose.IDLE_WALK)
          }
          t < 24.4f -> {
            // Pack flower pots while still standing next to them before walking off-screen
            val p = ((t - 21.5f) / 2.9f).coerceIn(0f, 1f)
            propProgress = (1f - p).coerceIn(0f, 1f)
            steer(actors[0], width * 0.25f, groundY, width * 0.25f, groundY, dt, baseDim, 0.75f * speedMul, Pose.CARRY_POT)
            steer(actors[1], width * 0.75f, groundY, width * 0.75f, groundY, dt, baseDim, 0.75f * speedMul, Pose.CARRY_POT)
            steer(actors[2], width * 0.40f, groundY + 14f, width * 0.25f, groundY, dt, baseDim, 0.7f * speedMul, Pose.IDLE_WALK)
            steer(actors[3], width * 0.60f, groundY + 14f, width * 0.75f, groundY, dt, baseDim, 0.7f * speedMul, Pose.IDLE_WALK)
          }
          else -> {
            propProgress = 0f
            for (i in 0 until actorCount) {
              val exitX = nearestExitX(actors[i].x, width, off)
              steer(actors[i], exitX, groundY, exitX, groundY, dt, baseDim, 1.12f * speedMul, if (i < 2) Pose.CARRY_POT else Pose.IDLE_WALK)
            }
          }
        }
      }
      1 -> {
        // Ch 1: Lively Lion Dance troupe + drummer & lucky red-envelope friends!
        when {
          t < 22.5f -> {
            propProgress = 1f
            val paradeX = width * (0.50f + sin(t * 0.42f) * 0.24f)
            steer(actors[0], paradeX - baseDim * 0.055f, groundY, paradeX + 40f, groundY, dt, baseDim, 0.9f * speedMul, Pose.CHEER)
            steer(actors[1], paradeX + baseDim * 0.055f, groundY, paradeX + 60f, groundY, dt, baseDim, 0.9f * speedMul, Pose.CHEER)
            steer(actors[2], width * 0.22f, groundY + 18f, paradeX, groundY, dt, baseDim, 0.72f * speedMul, Pose.DRUM_PLAY)
            steer(actors[3], width * 0.78f, groundY + 18f, paradeX, groundY, dt, baseDim, 0.72f * speedMul, Pose.HOLD_RED_ENVELOPE)
            steer(actors[4], width * 0.50f, groundY + 34f, paradeX, groundY, dt, baseDim, 0.70f * speedMul, Pose.HOLD_RED_ENVELOPE)
          }
          else -> {
            propProgress = (1f - (t - 22.5f) / 2.8f).coerceIn(0f, 1f)
            for (i in 0 until actorCount) {
              val exitX = nearestExitX(actors[i].x, width, off)
              steer(actors[i], exitX, groundY, exitX, groundY, dt, baseDim, 1.08f * speedMul, Pose.IDLE_WALK)
            }
          }
        }
      }
      else -> {
        // Ch 2: Build square brick stove & boil steaming bánh chưng pot!
        val cx = width * 0.50f
        when {
          t < 6.0f -> {
            propProgress = ((t - 3.5f) / 2.5f).coerceIn(0f, 0.35f)
            for (i in 0..3) {
              val ang = (i / 4f) * (2f * PI.toFloat())
              steer(actors[i], cx + cos(ang) * baseDim * 0.16f, groundY + sin(ang) * 16f, cx, groundY, dt, baseDim, 0.85f * speedMul, Pose.CARRY_BRICK)
            }
            steer(actors[4], -off, groundY, -off, groundY, dt, baseDim, 0.8f, Pose.IDLE_WALK)
          }
          t < 21.5f -> {
            propProgress = (0.35f + (t - 6.0f) / 5.5f).coerceIn(0f, 1f)
            if (propProgress > 0.75f) {
              steamTimer -= dt
              if (steamTimer <= 0f) {
                steamTimer = 0.38f
                pushBurst(cx, groundY - baseDim * 0.12f, (rng.nextFloat() - 0.5f) * 10f, -24f, 8f, 1.8f, Color.rgb(252, 248, 240), 3)
              }
            }
            for (i in 0..3) {
              val side = if (i % 2 == 0) -1f else 1f
              val row = if (i < 2) -14f else 16f
              steer(actors[i], cx + side * baseDim * 0.18f, groundY + row, cx, groundY, dt, baseDim, 0.62f * speedMul, if (propProgress < 0.75f) Pose.PAT_BUILD else Pose.WARM_HANDS)
            }
          }
          t < 24.4f -> {
            val p = ((t - 21.5f) / 2.9f).coerceIn(0f, 1f)
            propProgress = (1f - p).coerceIn(0f, 1f)
            for (i in 0..3) {
              val side = if (i % 2 == 0) -1f else 1f
              val row = if (i < 2) -14f else 16f
              steer(actors[i], cx + side * baseDim * 0.18f, groundY + row, cx, groundY, dt, baseDim, 0.65f * speedMul, Pose.PAT_BUILD)
            }
          }
          else -> {
            propProgress = 0f
            for (i in 0 until actorCount) {
              val exitX = nearestExitX(actors[i].x, width, off)
              steer(actors[i], exitX, groundY, exitX, groundY, dt, baseDim, 1.12f * speedMul, Pose.CARRY_BRICK)
            }
          }
        }
      }
    }
  }

  private fun updateMidAutumn(dt: Float, width: Float, height: Float, baseDim: Float, speedMul: Float) {
    val t = chapterTime
    val off = baseDim * 0.34f
    val groundY = height * 0.73f
    when (chapterIndex) {
      0 -> {
        // Ch 0: Carry moon-viewing table in, set mooncakes & teapot, admire moon, then pack away
        val cx = width * 0.50f
        when {
          t < 6.0f -> {
            propProgress = ((t - 3.6f) / 2.4f).coerceIn(0f, 1f)
            steer(actors[0], cx - baseDim * 0.15f, groundY, cx, groundY, dt, baseDim, 0.85f * speedMul, Pose.CARRY_TABLE)
            steer(actors[1], cx + baseDim * 0.15f, groundY, cx, groundY, dt, baseDim, 0.85f * speedMul, Pose.CARRY_TABLE)
            steer(actors[2], width * 0.28f, groundY + 18f, cx, groundY, dt, baseDim, 0.75f * speedMul, Pose.HOLD_STAR_LANTERN)
            steer(actors[3], width * 0.72f, groundY + 18f, cx, groundY, dt, baseDim, 0.75f * speedMul, Pose.HOLD_KOI_LANTERN)
            steer(actors[4], -off, groundY, -off, groundY, dt, baseDim, 0.8f, Pose.IDLE_WALK)
          }
          t < 21.5f -> {
            propProgress = 1f
            for (i in 0..3) {
              val side = if (i % 2 == 0) -1f else 1f
              val distX = if (i < 2) baseDim * 0.18f else baseDim * 0.30f
              val tx = cx + side * distX + sin(t * 0.6f + i) * 10f
              steer(actors[i], tx, groundY + (i / 2) * 14f, cx, groundY - 40f, dt, baseDim, 0.58f * speedMul, if (i % 2 == 0) Pose.HOLD_STAR_LANTERN else Pose.HOLD_KOI_LANTERN)
            }
          }
          t < 24.4f -> {
            val p = ((t - 21.5f) / 2.9f).coerceIn(0f, 1f)
            propProgress = (1f - p).coerceIn(0f, 1f)
            steer(actors[0], cx - baseDim * 0.16f, groundY, cx, groundY, dt, baseDim, 0.72f * speedMul, Pose.CARRY_TABLE)
            steer(actors[1], cx + baseDim * 0.16f, groundY, cx, groundY, dt, baseDim, 0.72f * speedMul, Pose.CARRY_TABLE)
          }
          else -> {
            propProgress = 0f
            for (i in 0 until actorCount) {
              val exitX = nearestExitX(actors[i].x, width, off)
              steer(actors[i], exitX, groundY, exitX, groundY, dt, baseDim, 1.12f * speedMul, if (i < 2) Pose.CARRY_TABLE else Pose.HOLD_STAR_LANTERN)
            }
          }
        }
      }
      1 -> {
        // Ch 1: Graceful single-pass lantern parade from off-screen left to off-screen right (zero teleport!)
        propProgress = 1f
        val startX = -off * 1.4f
        val span = width + off * 3.4f
        val paradeProgress = (t / (chapterDuration * 0.92f)).coerceIn(0f, 1.2f)
        for (i in 0..3) {
          val tx = startX + (paradeProgress * span) - i * baseDim * 0.24f
          val pose = if (i % 2 == 0) Pose.HOLD_STAR_LANTERN else Pose.HOLD_KOI_LANTERN
          steer(actors[i], tx, groundY + (i % 2) * 16f, tx + 40f, groundY, dt, baseDim, 0.92f * speedMul, pose)
        }
        steer(actors[4], -off * 1.5f, groundY, -off * 1.5f, groundY, dt, baseDim, 0.8f, Pose.IDLE_WALK)
      }
      else -> {
        // Ch 2: Gather spaced apart and periodically release warm rising sky lanterns
        val flyers = 3
        when {
          t < 22.0f -> {
            propProgress = 1f
            skyLanternSpawnTimer -= dt
            if (skyLanternSpawnTimer <= 0f) {
              skyLanternSpawnTimer = 3.2f
              val idx = rng.nextInt(flyers)
              pushBurst(actors[idx].x, actors[idx].y - baseDim * 0.08f, (rng.nextFloat() - 0.5f) * 12f, -42f, 13f, 6.2f, Color.rgb(255, 200, 92), 1)
            }
            for (i in 0 until flyers) {
              val tx = width * ((i + 0.5f) / flyers) + sin(t * 0.6f + i * 2f) * 18f
              steer(actors[i], tx, groundY + (i % 2) * 12f, tx, groundY - 120f, dt, baseDim, 0.65f * speedMul, Pose.CHEER)
            }
            for (i in flyers until actorCount) steer(actors[i], -off, groundY, -off, groundY, dt, baseDim, 0.8f, Pose.IDLE_WALK)
          }
          else -> {
            propProgress = (1f - (t - 22.0f) / 5.0f).coerceIn(0f, 1f)
            for (i in 0 until actorCount) {
              val exitX = if (i % 2 == 0) -off else width + off
              steer(actors[i], exitX, groundY, exitX, groundY, dt, baseDim, 1.0f * speedMul, Pose.IDLE_WALK)
            }
          }
        }
      }
    }
  }

  private fun updateHalloween(dt: Float, width: Float, height: Float, baseDim: Float, speedMul: Float) {
    val t = chapterTime
    val off = baseDim * 0.34f
    val groundY = height * 0.72f
    when (chapterIndex) {
      0 -> {
        // Ch 0: Carry pumpkins into dusk cluster & carve glowing jack-o'-lantern faces
        when {
          t < 6.0f -> {
            propProgress = ((t - 3.0f) / 3.0f).coerceIn(0f, 0.4f)
            for (i in 0..2) {
              val px = width * (0.26f + i * 0.24f)
              steer(actors[i], px, groundY + (i % 2) * 12f, px, groundY, dt, baseDim, 0.85f * speedMul, Pose.CARRY_POT)
            }
            for (i in 3 until actorCount) steer(actors[i], width + off, groundY, width + off, groundY, dt, baseDim, 0.8f, Pose.IDLE_WALK)
          }
          t < 21.5f -> {
            propProgress = (0.4f + (t - 6.0f) / 7.0f).coerceIn(0f, 1f)
            for (i in 0..2) {
              val px = width * (0.26f + i * 0.24f)
              steer(actors[i], px + baseDim * 0.09f, groundY + 14f, px, groundY, dt, baseDim, 0.62f * speedMul, if (propProgress < 0.9f) Pose.PAT_BUILD else Pose.HOLD_CANDY_BUCKET)
            }
          }
          t < 24.4f -> {
            val p = ((t - 21.5f) / 2.9f).coerceIn(0f, 1f)
            propProgress = (1f - p).coerceIn(0f, 1f)
            for (i in 0..2) {
              val px = width * (0.26f + i * 0.24f)
              steer(actors[i], px, groundY + 10f, px, groundY, dt, baseDim, 0.7f * speedMul, Pose.CARRY_POT)
            }
          }
          else -> {
            propProgress = 0f
            for (i in 0 until actorCount) {
              val exitX = nearestExitX(actors[i].x, width, off)
              steer(actors[i], exitX, groundY, exitX, groundY, dt, baseDim, 1.12f * speedMul, Pose.HOLD_CANDY_BUCKET)
            }
          }
        }
      }
      1 -> {
        // Ch 1: Witch-hatted kids trick-or-treating & sharing candy sparkles
        propProgress = 1f
        if (t < 22.5f) {
          for (i in 0..3) {
            val tx = width * (0.22f + i * 0.19f) + sin(t * 0.65f + i * 1.8f) * 28f
            steer(actors[i], tx, groundY + (i % 2) * 14f, width * 0.5f, groundY, dt, baseDim, 0.72f * speedMul, Pose.HOLD_CANDY_BUCKET)
          }
          steer(actors[4], width + off, groundY, width + off, groundY, dt, baseDim, 0.8f, Pose.IDLE_WALK)
        } else {
          propProgress = (1f - (t - 22.5f) / 3.0f).coerceIn(0f, 1f)
          for (i in 0 until actorCount) {
            val exitX = nearestExitX(actors[i].x, width, off)
            steer(actors[i], exitX, groundY, exitX, groundY, dt, baseDim, 1.12f * speedMul, Pose.HOLD_CANDY_BUCKET)
          }
        }
      }
      else -> {
        // Ch 2: Cute floating blocky ghosts tease the pumpkins while kids cheer
        propProgress = if (t < 22.0f) 1f else (1f - (t - 22.0f) / 3.0f).coerceIn(0f, 1f)
        if (t < 22.0f) {
          for (i in 0..2) {
            val tx = width * (0.26f + i * 0.24f) + sin(t * 0.9f + i) * 16f
            steer(actors[i], tx, groundY + 12f, width * 0.5f, height * 0.42f, dt, baseDim, 0.65f * speedMul, Pose.CHEER)
          }
        } else {
          for (i in 0 until actorCount) {
            val exitX = nearestExitX(actors[i].x, width, off)
            steer(actors[i], exitX, groundY, exitX, groundY, dt, baseDim, 1.12f * speedMul, Pose.IDLE_WALK)
          }
        }
      }
    }
  }

  private fun updateSummer(dt: Float, width: Float, height: Float, baseDim: Float, speedMul: Float) {
    val t = chapterTime
    val off = baseDim * 0.34f
    val sandY = height * 0.78f
    val surfY = height * 0.44f
    when (chapterIndex) {
      0 -> {
        // Ch 0: Carry striped umbrellas & set towels on warm sand
        when {
          t < 6.0f -> {
            propProgress = ((t - 3.2f) / 2.8f).coerceIn(0f, 1f)
            steer(actors[0], width * 0.26f, sandY, width * 0.5f, sandY, dt, baseDim, 0.85f * speedMul, Pose.CARRY_UMBRELLA)
            steer(actors[1], width * 0.74f, sandY, width * 0.5f, sandY, dt, baseDim, 0.85f * speedMul, Pose.CARRY_UMBRELLA)
            steer(actors[2], width * 0.46f, sandY + 14f, width * 0.5f, sandY, dt, baseDim, 0.75f * speedMul, Pose.IDLE_WALK)
            for (i in 3 until actorCount) steer(actors[i], width + off, sandY, width + off, sandY, dt, baseDim, 0.8f, Pose.IDLE_WALK)
          }
          t < 21.5f -> {
            propProgress = 1f
            for (i in 0..2) {
              val tx = width * (0.26f + i * 0.24f) + sin(t * 0.6f + i * 2f) * 14f
              steer(actors[i], tx, sandY + (i % 2) * 10f, width * 0.5f, surfY, dt, baseDim, 0.6f * speedMul, Pose.CHEER)
            }
          }
          t < 24.4f -> {
            val p = ((t - 21.5f) / 2.9f).coerceIn(0f, 1f)
            propProgress = (1f - p).coerceIn(0f, 1f)
            steer(actors[0], width * 0.26f, sandY, width * 0.26f, sandY, dt, baseDim, 0.72f * speedMul, Pose.CARRY_UMBRELLA)
            steer(actors[1], width * 0.74f, sandY, width * 0.74f, sandY, dt, baseDim, 0.72f * speedMul, Pose.CARRY_UMBRELLA)
          }
          else -> {
            propProgress = 0f
            for (i in 0 until actorCount) {
              val exitX = nearestExitX(actors[i].x, width, off)
              steer(actors[i], exitX, sandY, exitX, sandY, dt, baseDim, 1.12f * speedMul, if (i < 2) Pose.CARRY_UMBRELLA else Pose.IDLE_WALK)
            }
          }
        }
      }
      1 -> {
        // Ch 1: Build a multi-tower 3D blocky sandcastle with red toy shovels!
        val cx = width * 0.50f
        when {
          t < 6.0f -> {
            propProgress = ((t - 3.5f) / 2.5f).coerceIn(0f, 0.28f)
            for (i in 0..2) {
              val ang = (i - 1) * 1.1f
              steer(actors[i], cx + sin(ang) * baseDim * 0.17f, sandY - 6f, cx, sandY - 12f, dt, baseDim, 0.82f * speedMul, Pose.HOLD_SHOVEL)
            }
            for (i in 3 until actorCount) steer(actors[i], -off, sandY, -off, sandY, dt, baseDim, 0.8f, Pose.IDLE_WALK)
          }
          t < 21.5f -> {
            propProgress = (0.28f + (t - 6.0f) / 8.0f).coerceIn(0f, 1f)
            for (i in 0..2) {
              val ang = (i - 1) * 1.15f
              steer(actors[i], cx + sin(ang) * baseDim * 0.185f, sandY - 4f, cx, sandY - 12f, dt, baseDim, 0.58f * speedMul, if (propProgress < 0.9f) Pose.HOLD_SHOVEL else Pose.CHEER)
            }
          }
          t < 24.4f -> {
            val p = ((t - 21.5f) / 2.9f).coerceIn(0f, 1f)
            propProgress = (1f - p).coerceIn(0f, 1f)
            for (i in 0..2) {
              val ang = (i - 1) * 1.15f
              steer(actors[i], cx + sin(ang) * baseDim * 0.185f, sandY - 4f, cx, sandY - 12f, dt, baseDim, 0.65f * speedMul, Pose.HOLD_SHOVEL)
            }
          }
          else -> {
            propProgress = 0f
            for (i in 0 until actorCount) {
              val exitX = nearestExitX(actors[i].x, width, off)
              steer(actors[i], exitX, sandY, exitX, sandY, dt, baseDim, 1.12f * speedMul, Pose.HOLD_SHOVEL)
            }
          }
        }
      }
      else -> {
        // Ch 2: 2 swimmers bob in swim rings while 2 friends volley a striped beach ball!
        propProgress = if (t in 3.8f..22.0f) 1f else 0f
        ballT += dt * 0.72f * speedMul
        if (ballT >= 1f) {
          ballT = 0f
          val tmp = ballFromIdx
          ballFromIdx = ballToIdx
          ballToIdx = tmp
        }
        if (t < 22.5f) {
          steer(actors[0], width * 0.28f + sin(t * 0.65f) * 20f, surfY, width * 0.5f, surfY, dt, baseDim, 0.65f * speedMul, Pose.SWIM_FLOAT)
          steer(actors[1], width * 0.72f + cos(t * 0.55f) * 20f, surfY + 28f, width * 0.5f, surfY, dt, baseDim, 0.65f * speedMul, Pose.SWIM_FLOAT)
          steer(actors[2], width * 0.28f, sandY, width * 0.72f, sandY, dt, baseDim, 0.72f * speedMul, Pose.VOLLEY_PLAY)
          steer(actors[3], width * 0.72f, sandY, width * 0.28f, sandY, dt, baseDim, 0.72f * speedMul, Pose.VOLLEY_PLAY)
          steer(actors[4], width + off, sandY, width + off, sandY, dt, baseDim, 0.8f, Pose.IDLE_WALK)
        } else {
          for (i in 0 until actorCount) {
            val exitX = nearestExitX(actors[i].x, width, off)
            steer(actors[i], exitX, sandY, exitX, sandY, dt, baseDim, 1.12f * speedMul, Pose.IDLE_WALK)
          }
        }
      }
    }
  }

  private fun nearestExitX(x: Float, width: Float, off: Float): Float =
    if (x < width * 0.5f) -off else width + off

  private fun resolveFestivalCollisions(width: Float, height: Float, baseDim: Float, event: SeasonalEvent) {
    val minDist = baseDim * 0.115f
    repeat(2) {
      for (i in 0 until actorCount) {
        for (j in i + 1 until actorCount) {
          val a = actors[i]
          val b = actors[j]
          if ((a.x < -baseDim * 0.18f || a.x > width + baseDim * 0.18f) &&
            (b.x < -baseDim * 0.18f || b.x > width + baseDim * 0.18f)
          ) continue
          val dx = b.x - a.x
          val dy = b.y - a.y
          val d = hypot(dx, dy)
          if (d < minDist) {
            val safeD = if (d > 0.001f) d else 1f
            val nx = if (d > 0.001f) dx / safeD else if (i % 2 == 0) 1f else -1f
            val ny = if (d > 0.001f) dy / safeD else 0f
            val push = (minDist - d) * 0.5f
            a.x -= nx * push
            a.y -= ny * push
            b.x += nx * push
            b.y += ny * push
          }
        }
      }

      if (propProgress > 0.12f) {
        when (event) {
          SeasonalEvent.TET_NEW_YEAR ->
            if (chapterIndex == 2) {
              for (a in actors) pushOutsideEllipse(a, width * 0.50f, height * 0.68f + 12f, baseDim * 0.125f, baseDim * 0.072f)
            }
          SeasonalEvent.MID_AUTUMN ->
            if (chapterIndex == 0) {
              for (a in actors) pushOutsideEllipse(a, width * 0.50f, height * 0.68f + 18f, baseDim * 0.145f, baseDim * 0.068f)
            }
          SeasonalEvent.HALLOWEEN ->
            for (p in 0..2) {
              val px = width * (0.26f + p * 0.24f)
              val py = height * 0.68f + (p % 2) * 18f + 16f
              for (a in actors) pushOutsideEllipse(a, px, py, baseDim * 0.082f, baseDim * 0.056f)
            }
          SeasonalEvent.SUMMER_BEACH ->
            if (chapterIndex == 1) {
              for (a in actors) pushOutsideEllipse(a, width * 0.50f, height * 0.78f, baseDim * 0.135f, baseDim * 0.072f)
            }
          else -> Unit
        }
      }
    }
  }

  private fun pushOutsideEllipse(a: FestivalActor, cx: Float, cy: Float, rx: Float, ry: Float) {
    val dx = (a.x - cx) / rx
    val dy = (a.y - cy) / ry
    val d = hypot(dx, dy)
    if (d < 1.0f) {
      val safeD = if (d > 0.001f) d else 1f
      val nx = if (d > 0.001f) dx / safeD else 0f
      val ny = if (d > 0.001f) dy / safeD else 1f
      a.x = cx + nx * rx
      a.y = cy + ny * ry
    }
  }

  private fun steer(
    a: FestivalActor,
    tx: Float,
    ty: Float,
    faceX: Float,
    faceY: Float,
    dt: Float,
    baseDim: Float,
    spdMul: Float,
    pose: Pose,
  ) {
    a.pose = pose
    var sepX = 0f
    var sepY = 0f
    val minDist = baseDim * 0.12f
    for (other in actors) {
      if (other === a) continue
      val ox = a.x - other.x
      val oy = a.y - other.y
      val d = hypot(ox, oy)
      if (d in 0.001f..minDist) {
        val push = ((minDist - d) / minDist) * a.speed * 0.75f
        sepX += (ox / d) * push
        sepY += (oy / d) * push
      }
    }
    val dx = tx - a.x
    val dy = ty - a.y
    val dist = hypot(dx, dy)
    val maxSpd = a.speed * spdMul
    if (dist > 6f) {
      val dvx = (dx / dist) * minOf(maxSpd, dist * 2.8f) + sepX
      val dvy = (dy / dist) * minOf(maxSpd, dist * 2.8f) + sepY
      a.vx += (dvx - a.vx) * (dt * 3.8f).coerceAtMost(1f)
      a.vy += (dvy - a.vy) * (dt * 3.8f).coerceAtMost(1f)
    } else {
      a.vx = a.vx * 0.78f + sepX * dt * 2f
      a.vy = a.vy * 0.78f + sepY * dt * 2f
    }
    a.x += a.vx * dt
    a.y += a.vy * dt
    val spd = hypot(a.vx, a.vy)
    val desiredAng = if (spd > 16f) atan2(a.vy, a.vx) else atan2(faceY - a.y, faceX - a.x)
    var diff = (desiredAng - a.angle) % (2f * PI.toFloat())
    if (diff > PI.toFloat()) diff -= 2f * PI.toFloat()
    if (diff < -PI.toFloat()) diff += 2f * PI.toFloat()
    a.angle += diff * (dt * 6f).coerceAtMost(1f)
    a.stridePhase += dt * (if (spd > 12f) 4.4f else 1.8f)
  }

  fun draw(canvas: Canvas, width: Float, height: Float, timeSec: Float, event: SeasonalEvent) {
    ensureBgShader(width, height, event)
    fillPaint.alpha = 255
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
          intArrayOf(Color.rgb(254, 240, 214), Color.rgb(250, 206, 178), Color.rgb(236, 148, 134), Color.rgb(206, 98, 92))
        SeasonalEvent.MID_AUTUMN ->
          intArrayOf(Color.rgb(16, 26, 68), Color.rgb(30, 48, 108), Color.rgb(52, 74, 138), Color.rgb(92, 96, 148))
        SeasonalEvent.HALLOWEEN ->
          intArrayOf(Color.rgb(26, 18, 48), Color.rgb(52, 32, 78), Color.rgb(86, 52, 102), Color.rgb(54, 34, 62))
        else ->
          intArrayOf(Color.rgb(18, 162, 212), Color.rgb(42, 198, 224), Color.rgb(154, 232, 232), Color.rgb(246, 220, 164))
      }
    cachedBgShader = LinearGradient(0f, 0f, 0f, height, colors, floatArrayOf(0f, 0.38f, 0.72f, 1f), Shader.TileMode.CLAMP)
  }

  private fun drawSortedActors(
    canvas: Canvas,
    size: Float,
    headwear: Headwear,
    footwear: Footwear,
    coats: IntArray,
    trims: IntArray,
    pants: IntArray,
    hats: IntArray,
    timeSec: Float,
    showScarf: Boolean = false,
    propY: Float = Float.MAX_VALUE,
    drawProp: (() -> Unit)? = null,
  ) {
    for (i in 0 until actorCount) drawOrder[i] = i
    for (i in 1 until actorCount) {
      val key = drawOrder[i]
      val keyY = actors[key].y
      var j = i - 1
      while (j >= 0 && actors[drawOrder[j]].y > keyY) {
        drawOrder[j + 1] = drawOrder[j]
        j--
      }
      drawOrder[j + 1] = key
    }
    var propDrawn = drawProp == null
    for (k in 0 until actorCount) {
      val a = actors[drawOrder[k]]
      if (!propDrawn && a.y >= propY) {
        drawProp?.invoke()
        propDrawn = true
      }
      if (a.x < -size * 2.5f || a.x > cachedW + size * 2.5f) continue
      BlockCharacterDrawer.drawBlockCharacter(
        canvas = canvas,
        x = a.x,
        y = a.y,
        vx = a.vx,
        vy = a.vy,
        angle = a.angle,
        stridePhase = a.stridePhase,
        size = size,
        coatColor = coats[a.slot % coats.size],
        trimColor = trims[a.slot % trims.size],
        pantsColor = pants[a.slot % pants.size],
        hatColor = hats[a.slot % hats.size],
        scarfColorA = trims[a.slot % trims.size],
        scarfColorB = Color.WHITE,
        hairColor = Color.rgb(48, 38, 38),
        slotIndex = a.slot,
        orbitPhase = a.slot * 1.4f,
        pose = a.pose,
        headwear = headwear,
        footwear = footwear,
        timeSec = timeSec,
        stripeColor = if (a.slot % 2 == 0) Color.rgb(245, 112, 116) else Color.rgb(255, 212, 74),
        fillPaint = fillPaint,
        strokePaint = strokePaint,
        path = path,
        rect = tempRect,
        showScarf = showScarf,
      )
    }
    if (!propDrawn) {
      drawProp?.invoke()
    }
  }

  private fun drawTetScene(canvas: Canvas, width: Float, height: Float, timeSec: Float) {
    val baseDim = minOf(width, height)
    val groundY = height * 0.68f
    fillPaint.color = Color.rgb(196, 108, 86)
    canvas.drawRect(0f, groundY, width, height, fillPaint)
    strokePaint.color = Color.argb(85, 255, 224, 152)
    strokePaint.strokeWidth = 2f
    canvas.drawLine(0f, groundY, width, groundY, strokePaint)

    // Overhead lantern string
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
      val sway = sin(timeSec * 2.0f + l) * 4f
      fillPaint.color = Color.argb(54, 255, 206, 86)
      canvas.drawCircle(lx + sway, ly + 8f, 26f, fillPaint)
      BlockCharacterDrawer.drawIsoBox(
        canvas, lx - 12f + sway, ly - 4f, lx + 12f + sway, ly + 22f,
        -5f, 4f, if (l % 2 == 0) Color.rgb(224, 54, 58) else Color.rgb(245, 168, 54), fillPaint, strokePaint, path, 95, 1.0f,
      )
      strokePaint.color = Color.rgb(255, 224, 112)
      strokePaint.strokeWidth = 2f
      canvas.drawLine(lx + sway, ly + 22f, lx + sway, ly + 36f, strokePaint)
    }

    drawBlossomBranch(canvas, -8f, height * 0.06f, 1f, baseDim * 0.28f, Color.rgb(248, 138, 168))
    drawBlossomBranch(canvas, width + 8f, height * 0.08f, -1f, baseDim * 0.28f, Color.rgb(255, 212, 74))

    val tetPropY = if ((chapterIndex == 0 || chapterIndex == 2) && propProgress > 0.05f) groundY + 12f else Float.MAX_VALUE
    drawSortedActors(
      canvas, baseDim * 0.062f, Headwear.TET_KHAN_XEP, Footwear.BOOTS,
      intArrayOf(Color.rgb(214, 48, 56), Color.rgb(238, 178, 56), Color.rgb(198, 62, 68), Color.rgb(66, 146, 128), Color.rgb(228, 134, 56)),
      intArrayOf(Color.rgb(255, 218, 92), Color.rgb(248, 240, 224)),
      intArrayOf(Color.rgb(78, 38, 42), Color.rgb(92, 62, 42)),
      intArrayOf(Color.rgb(214, 52, 56), Color.rgb(242, 184, 62)),
      timeSec,
      propY = tetPropY,
      drawProp = if (tetPropY != Float.MAX_VALUE) {
        {
          if (chapterIndex == 0) {
            drawBlossomPot(canvas, width * 0.25f, groundY + 12f, baseDim * 0.065f * propProgress, Color.rgb(248, 138, 168))
            drawBlossomPot(canvas, width * 0.75f, groundY + 12f, baseDim * 0.065f * propProgress, Color.rgb(255, 212, 74))
          } else {
            drawBanhChungPot(canvas, width * 0.50f, groundY + 12f, baseDim * 0.095f, propProgress, timeSec)
          }
        }
      } else null,
    )

    // Blocky 3D Lion Dance head hovering above lead pair in Ch 1!
    if (chapterIndex == 1 && propProgress > 0.1f) {
      val lx = actors[0].x + (actors[1].x - actors[0].x) * 0.5f
      val ly = actors[0].y - baseDim * 0.095f + sin(timeSec * 8f) * 6f
      val ls = baseDim * 0.065f * propProgress
      BlockCharacterDrawer.drawIsoBox(canvas, lx - ls, ly - ls * 0.65f, lx + ls, ly + ls * 0.55f, -ls * 0.35f, ls * 0.25f, Color.rgb(224, 52, 56), fillPaint, strokePaint, path, 56, 0.9f)
      fillPaint.color = Color.rgb(255, 218, 74)
      canvas.drawRect(lx - ls * 0.7f, ly - ls * 0.28f, lx - ls * 0.25f, ly + ls * 0.06f, fillPaint)
      canvas.drawRect(lx + ls * 0.25f, ly - ls * 0.28f, lx + ls * 0.7f, ly + ls * 0.06f, fillPaint)
      fillPaint.color = Color.WHITE
      canvas.drawRect(lx - ls * 0.9f, ly + ls * 0.42f, lx + ls * 0.9f, ly + ls * 0.62f, fillPaint)
    }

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

  private fun drawBlossomPot(canvas: Canvas, cx: Float, cy: Float, s: Float, flowerColor: Int) {
    BlockCharacterDrawer.drawIsoBox(canvas, cx - s * 0.65f, cy - s * 0.6f, cx + s * 0.65f, cy + s * 0.25f, -s * 0.24f, s * 0.16f, Color.rgb(196, 78, 56), fillPaint, strokePaint, path, 52, 0.85f)
    strokePaint.color = Color.rgb(92, 56, 42)
    strokePaint.strokeWidth = 4.2f
    canvas.drawLine(cx, cy - s * 0.55f, cx, cy - s * 1.9f, strokePaint)
    canvas.drawLine(cx, cy - s * 1.2f, cx - s * 0.72f, cy - s * 1.75f, strokePaint)
    canvas.drawLine(cx, cy - s * 1.35f, cx + s * 0.72f, cy - s * 1.8f, strokePaint)
    val pts = floatArrayOf(cx, cy - s * 2.0f, cx - s * 0.75f, cy - s * 1.75f, cx + s * 0.75f, cy - s * 1.82f, cx - s * 0.35f, cy - s * 1.55f, cx + s * 0.38f, cy - s * 1.62f)
    for (p in pts.indices step 2) {
      fillPaint.color = flowerColor
      canvas.drawCircle(pts[p], pts[p + 1], s * 0.28f, fillPaint)
      fillPaint.color = Color.rgb(255, 246, 188)
      canvas.drawCircle(pts[p], pts[p + 1], s * 0.10f, fillPaint)
    }
  }

  private fun drawBanhChungPot(canvas: Canvas, cx: Float, cy: Float, s: Float, p: Float, timeSec: Float) {
    // 3D brick stove base + green bánh chưng steamer pot
    BlockCharacterDrawer.drawIsoBox(canvas, cx - s * 0.75f, cy - s * 0.38f, cx + s * 0.75f, cy + s * 0.2f, -s * 0.2f, s * 0.14f, Color.rgb(168, 86, 62), fillPaint, strokePaint, path, 54, 0.9f)
    if (p > 0.65f) {
      val flicker = sin(timeSec * 11f) * 0.08f
      fillPaint.color = Color.rgb(255, 168, 56)
      canvas.drawRect(cx - s * 0.32f, cy - s * (0.28f + flicker), cx + s * 0.32f, cy + s * 0.14f, fillPaint)
    }
    if (p > 0.35f) {
      val potH = s * 0.72f * ((p - 0.35f) / 0.65f).coerceIn(0f, 1f)
      BlockCharacterDrawer.drawIsoBox(canvas, cx - s * 0.56f, cy - s * 0.38f - potH, cx + s * 0.56f, cy - s * 0.36f, -s * 0.18f, s * 0.12f, Color.rgb(174, 186, 198), fillPaint, strokePaint, path, 52, 0.85f)
    }
  }

  private fun drawBlossomBranch(canvas: Canvas, startX: Float, startY: Float, dir: Float, len: Float, flowerColor: Int) {
    strokePaint.color = Color.rgb(92, 56, 44)
    strokePaint.strokeWidth = 6f
    canvas.drawLine(startX, startY, startX + dir * len, startY + len * 0.36f, strokePaint)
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
    for (s in 0..26) {
      val sx = width * (((s * 43 + 17) % 100) / 100f)
      val sy = height * (((s * 29 + 7) % 58) / 100f)
      val a = (110 + sin(timeSec * 2.2f + s) * 80f).toInt().coerceIn(30, 210)
      fillPaint.color = Color.argb(a, 255, 248, 224)
      canvas.drawCircle(sx, sy, 1.9f, fillPaint)
    }

    val mx = width * 0.70f
    val my = height * 0.22f
    val mr = baseDim * 0.13f
    fillPaint.color = Color.argb(38, 255, 232, 152)
    canvas.drawCircle(mx, my, mr * 2.2f, fillPaint)
    fillPaint.color = Color.argb(72, 255, 238, 174)
    canvas.drawCircle(mx, my, mr * 1.48f, fillPaint)
    fillPaint.color = Color.rgb(255, 240, 178)
    canvas.drawCircle(mx, my, mr, fillPaint)

    val groundY = height * 0.68f
    fillPaint.color = Color.rgb(22, 34, 72)
    canvas.drawRect(0f, groundY, width, height, fillPaint)
    strokePaint.color = Color.argb(78, 255, 224, 148)
    strokePaint.strokeWidth = 2f
    canvas.drawLine(0f, groundY, width, groundY, strokePaint)

    val maPropY = if (chapterIndex == 0 && propProgress > 0.08f) groundY + 18f else Float.MAX_VALUE
    drawSortedActors(
      canvas, baseDim * 0.062f, Headwear.MID_AUTUMN_BAND, Footwear.BOOTS,
      intArrayOf(Color.rgb(218, 92, 82), Color.rgb(74, 148, 174), Color.rgb(232, 168, 72), Color.rgb(142, 108, 188), Color.rgb(88, 162, 134)),
      intArrayOf(Color.rgb(255, 224, 112), Color.rgb(246, 240, 232)),
      intArrayOf(Color.rgb(42, 54, 86), Color.rgb(52, 42, 74)),
      intArrayOf(Color.rgb(238, 104, 88), Color.rgb(76, 152, 186)),
      timeSec,
      propY = maPropY,
      drawProp = if (maPropY != Float.MAX_VALUE) {
        {
          val tx = width * 0.50f
          val ty = groundY + 18f
          val tw = baseDim * 0.14f * propProgress
          BlockCharacterDrawer.drawIsoBox(canvas, tx - tw, ty - 24f, tx + tw, ty - 10f, -10f, 8f, Color.rgb(148, 92, 54), fillPaint, strokePaint, path, 56, 0.9f)
          fillPaint.color = Color.rgb(112, 68, 38)
          canvas.drawRect(tx - tw * 0.85f, ty - 10f, tx - tw * 0.68f, ty + 14f, fillPaint)
          canvas.drawRect(tx + tw * 0.68f, ty - 10f, tx + tw * 0.85f, ty + 14f, fillPaint)
          BlockCharacterDrawer.drawIsoBox(canvas, tx - 14f, ty - 38f, tx + 14f, ty - 24f, -4f, 4f, Color.rgb(242, 188, 72), fillPaint, strokePaint, path, 48, 0.8f)
        }
      } else null,
    )

    for (i in 0 until ambientCount / 2) {
      val lx = ambX[i]
      val ly = ambY[i]
      fillPaint.color = Color.argb(46, 255, 198, 92)
      canvas.drawCircle(lx, ly, ambSize[i] * 3.2f, fillPaint)
      BlockCharacterDrawer.drawIsoBox(canvas, lx - ambSize[i] * 0.8f, ly - ambSize[i], lx + ambSize[i] * 0.8f, ly + ambSize[i], -3f, 3f, Color.rgb(255, 196, 88), fillPaint, strokePaint, path, 80, 0.9f)
    }
  }

  private fun drawHalloweenScene(canvas: Canvas, width: Float, height: Float, timeSec: Float) {
    val baseDim = minOf(width, height)
    val mx = width * 0.28f
    val my = height * 0.22f
    val mr = baseDim * 0.115f
    fillPaint.color = Color.argb(42, 232, 224, 255)
    canvas.drawCircle(mx, my, mr * 2.1f, fillPaint)
    fillPaint.color = Color.rgb(246, 240, 224)
    canvas.drawCircle(mx, my, mr, fillPaint)

    val groundY = height * 0.68f
    fillPaint.color = Color.rgb(34, 24, 48)
    canvas.drawRect(0f, groundY, width, height, fillPaint)

    val hwPropY = if (propProgress > 0.05f) groundY + 18f else Float.MAX_VALUE
    drawSortedActors(
      canvas, baseDim * 0.062f, Headwear.HALLOWEEN_WITCH_HAT, Footwear.BOOTS,
      intArrayOf(Color.rgb(72, 46, 108), Color.rgb(218, 108, 48), Color.rgb(62, 134, 98), Color.rgb(122, 52, 92), Color.rgb(48, 56, 78)),
      intArrayOf(Color.rgb(246, 168, 54), Color.rgb(142, 240, 178)),
      intArrayOf(Color.rgb(38, 28, 52), Color.rgb(46, 36, 48)),
      intArrayOf(Color.rgb(42, 30, 58), Color.rgb(52, 36, 68)),
      timeSec,
      showScarf = true,
      propY = hwPropY,
      drawProp = if (hwPropY != Float.MAX_VALUE) {
        {
          for (p in 0..2) {
            val px = width * (0.26f + p * 0.24f)
            val py = groundY + (p % 2) * 18f + 16f
            val pr = baseDim * 0.056f * propProgress
            val flicker = 0.86f + 0.14f * sin(timeSec * 6f + p * 2f)
            if (propProgress > 0.6f) {
              fillPaint.color = Color.argb((52 * flicker).toInt(), 255, 152, 48)
              canvas.drawCircle(px, py, pr * 2.2f, fillPaint)
            }
            BlockCharacterDrawer.drawIsoBox(canvas, px - pr, py - pr * 0.8f, px + pr, py + pr * 0.7f, -pr * 0.35f, pr * 0.25f, Color.rgb(238, 122, 42), fillPaint, strokePaint, path, 52, 0.9f)
            BlockCharacterDrawer.drawIsoBox(canvas, px - pr * 0.2f, py - pr * 1.15f, px + pr * 0.2f, py - pr * 0.78f, -4f, 4f, Color.rgb(68, 108, 52), fillPaint, strokePaint, path, 48, 0.8f)
            if (propProgress > 0.6f) {
              fillPaint.color = Color.rgb(255, 224, 96)
              canvas.drawRect(px - pr * 0.52f, py - pr * 0.36f, px - pr * 0.22f, py - pr * 0.1f, fillPaint)
              canvas.drawRect(px + pr * 0.22f, py - pr * 0.36f, px + pr * 0.52f, py - pr * 0.1f, fillPaint)
              canvas.drawRect(px - pr * 0.48f, py + pr * 0.14f, px + pr * 0.48f, py + pr * 0.36f, fillPaint)
            }
          }
        }
      } else null,
    )

    // Friendly floating 3D blocky sheet ghosts in Ch 2!
    if (chapterIndex == 2 && propProgress > 0.1f) {
      for (g in 0..1) {
        val gx = width * (0.34f + g * 0.32f) + sin(timeSec * 1.2f + g * 2.5f) * 34f
        val gy = height * (0.40f + g * 0.09f) + cos(timeSec * 1.9f + g) * 14f
        val gs = baseDim * 0.046f * propProgress
        BlockCharacterDrawer.drawIsoBox(canvas, gx - gs, gy - gs, gx + gs, gy + gs * 0.85f, -gs * 0.32f, gs * 0.24f, Color.argb(220, 240, 246, 255), fillPaint, strokePaint, path, 95, 1.1f)
        fillPaint.color = Color.rgb(36, 26, 54)
        canvas.drawRect(gx - gs * 0.45f, gy - gs * 0.32f, gx - gs * 0.18f, gy - gs * 0.02f, fillPaint)
        canvas.drawRect(gx + gs * 0.18f, gy - gs * 0.32f, gx + gs * 0.45f, gy - gs * 0.02f, fillPaint)
      }
    }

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
    val shoreY = height * 0.62f
    val tide = sin(timeSec * 1.25f) * height * 0.022f

    path.reset()
    path.moveTo(0f, height)
    path.lineTo(0f, shoreY + tide)
    val segs = 14
    for (i in 0..segs) {
      val t = i.toFloat() / segs
      path.lineTo(t * width, shoreY + tide + sin(t * 7f + timeSec * 1.5f) * 14f)
    }
    path.lineTo(width, height)
    path.close()
    fillPaint.color = Color.rgb(246, 222, 166)
    canvas.drawPath(path, fillPaint)

    strokePaint.color = Color.argb(225, 255, 255, 255)
    strokePaint.strokeWidth = 9f
    path.reset()
    for (i in 0..segs) {
      val t = i.toFloat() / segs
      val x = t * width
      val y = shoreY + tide + sin(t * 7f + timeSec * 1.5f) * 14f
      if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
    }
    canvas.drawPath(path, strokePaint)

    // Ch 0: Striped pastel beach umbrellas & towels opening progressively
    if (chapterIndex == 0 && propProgress > 0.05f) {
      for (u in 0..1) {
        val ux = width * (if (u == 0) 0.26f else 0.74f)
        val uy = height * 0.79f
        val ur = baseDim * 0.11f * propProgress
        BlockCharacterDrawer.drawIsoBox(canvas, ux - ur * 0.7f, uy + 8f, ux + ur * 0.7f, uy + 24f, -6f, 4f, if (u == 0) Color.rgb(252, 168, 134) else Color.rgb(122, 212, 232), fillPaint, strokePaint, path, 80, 1.0f)
        fillPaint.color = Color.argb(55, 146, 108, 62)
        canvas.drawCircle(ux + 10f, uy + 10f, ur * 0.96f, fillPaint)
        val colA = if (u == 0) Color.rgb(245, 96, 98) else Color.rgb(42, 168, 224)
        tempRect.set(ux - ur, uy - ur, ux + ur, uy + ur)
        for (k in 0..7) {
          fillPaint.color = if (k % 2 == 0) colA else Color.WHITE
          canvas.drawArc(tempRect, k * 45f, 45f, true, fillPaint)
        }
        fillPaint.color = Color.rgb(255, 224, 112)
        canvas.drawCircle(ux, uy, 6f, fillPaint)
      }
    }

    val castleY = if (chapterIndex == 1 && propProgress > 0.05f) height * 0.78f + 6f else Float.MAX_VALUE
    drawSortedActors(
      canvas, baseDim * 0.058f, Headwear.SUMMER_SUN_HAT, Footwear.SANDALS,
      intArrayOf(Color.rgb(52, 188, 212), Color.rgb(255, 134, 98), Color.rgb(242, 198, 72), Color.rgb(86, 198, 142), Color.rgb(238, 118, 148)),
      intArrayOf(Color.WHITE, Color.rgb(255, 232, 134)),
      intArrayOf(Color.rgb(36, 118, 168), Color.rgb(218, 92, 76)),
      intArrayOf(Color.rgb(242, 206, 126), Color.rgb(248, 216, 142)),
      timeSec,
      propY = castleY,
      drawProp = if (castleY != Float.MAX_VALUE) {
        {
          val cx = width * 0.50f
          val cy = height * 0.78f
          val s = baseDim * 0.095f
          BlockCharacterDrawer.drawIsoBox(canvas, cx - s, cy - s * 0.52f * propProgress, cx + s, cy + s * 0.25f, -s * 0.22f, s * 0.16f, Color.rgb(228, 194, 132), fillPaint, strokePaint, path, 54, 0.9f)
          if (propProgress > 0.4f) {
            val th = s * 0.65f * ((propProgress - 0.4f) / 0.6f).coerceIn(0f, 1f)
            BlockCharacterDrawer.drawIsoBox(canvas, cx - s * 0.85f, cy - s * 0.52f - th, cx - s * 0.35f, cy - s * 0.48f, -s * 0.14f, s * 0.1f, Color.rgb(236, 204, 144), fillPaint, strokePaint, path, 52, 0.85f)
            BlockCharacterDrawer.drawIsoBox(canvas, cx + s * 0.35f, cy - s * 0.52f - th, cx + s * 0.85f, cy - s * 0.48f, -s * 0.14f, s * 0.1f, Color.rgb(236, 204, 144), fillPaint, strokePaint, path, 52, 0.85f)
            BlockCharacterDrawer.drawIsoBox(canvas, cx - s * 0.30f, cy - s * 0.52f - th * 1.28f, cx + s * 0.30f, cy - s * 0.48f, -s * 0.14f, s * 0.1f, Color.rgb(242, 214, 156), fillPaint, strokePaint, path, 52, 0.85f)
            if (propProgress > 0.85f) {
              strokePaint.color = Color.rgb(122, 82, 52)
              strokePaint.strokeWidth = 2.4f
              canvas.drawLine(cx, cy - s * 0.52f - th * 1.28f, cx, cy - s * 1.65f, strokePaint)
              fillPaint.color = Color.rgb(238, 72, 76)
              canvas.drawRect(cx, cy - s * 1.65f, cx + 16f, cy - s * 1.48f, fillPaint)
            }
          }
        }
      } else null,
    )

    // Ch 2: Striped beach ball arc volleyed between the 2 beach players!
    if (chapterIndex == 2 && propProgress > 0.1f) {
      val a0 = actors[2 + ballFromIdx]
      val a1 = actors[2 + ballToIdx]
      val bx = a0.x + (a1.x - a0.x) * ballT
      val groundBallY = a0.y + (a1.y - a0.y) * ballT
      val arcH = sin(ballT * PI.toFloat()) * baseDim * 0.18f
      fillPaint.color = Color.argb(66, 134, 98, 56)
      tempRect.set(bx - 12f, groundBallY + 14f, bx + 12f, groundBallY + 24f)
      canvas.drawOval(tempRect, fillPaint)
      val br = 13f
      fillPaint.color = Color.WHITE
      canvas.drawCircle(bx, groundBallY - 22f - arcH, br, fillPaint)
      tempRect.set(bx - br, groundBallY - 22f - arcH - br, bx + br, groundBallY - 22f - arcH + br)
      fillPaint.color = Color.rgb(238, 76, 82)
      canvas.drawArc(tempRect, 0f, 120f, true, fillPaint)
      fillPaint.color = Color.rgb(42, 168, 224)
      canvas.drawArc(tempRect, 180f, 120f, true, fillPaint)
    }

    for (i in 0 until ambientCount / 2) {
      if (ambY[i] < shoreY) {
        val a = (110 + sin(timeSec * 3.5f + i) * 90f).toInt().coerceIn(25, 210)
        fillPaint.color = Color.argb(a, 255, 255, 255)
        canvas.drawCircle(ambX[i], ambY[i], ambSize[i] * 0.65f, fillPaint)
      }
    }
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
          fillPaint.color = Color.argb((life * 62).toInt(), r, g, b)
          canvas.drawCircle(bX[i], bY[i], bR[i] * 2.1f, fillPaint)
          BlockCharacterDrawer.drawIsoBox(canvas, bX[i] - bR[i] * 0.55f, bY[i] - bR[i] * 0.7f, bX[i] + bR[i] * 0.55f, bY[i] + bR[i] * 0.7f, -4f, 4f, Color.rgb(r, g, b), fillPaint, strokePaint, path, 80, 0.9f)
        }
        2 -> {
          strokePaint.color = Color.argb((life * 210).toInt(), r, g, b)
          strokePaint.strokeWidth = 2.6f * life + 0.8f
          canvas.drawCircle(bX[i], bY[i], bR[i], strokePaint)
        }
        3 -> {
          fillPaint.color = Color.argb((life * 92).toInt(), r, g, b)
          canvas.drawCircle(bX[i], bY[i], bR[i] * (0.8f + (1f - life) * 1.1f), fillPaint)
        }
      }
    }
  }
}
