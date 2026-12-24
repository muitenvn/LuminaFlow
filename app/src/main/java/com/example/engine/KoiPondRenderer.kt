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
import com.example.model.TouchInteractionStyle
import com.example.model.WallpaperConfig
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.random.Random

/**
 * High-craft, zero-per-frame-allocation Japanese garden Koi pond renderer.
 * Features harmonized palette-aware jade/teal water gradients, soft cached radial
 * caustic pools (no hard-edged flat circles or diagonal bands), clustered river pebbles,
 * authentic Koi varieties with clipped organic markings and flowing translucent fins,
 * undulating radial-shaded lily pads with layered lotus blossoms, drifting sakura petals,
 * and rich interactive touch physics (food morsels, splash droplets, current wakes,
 * lily pad nudging, and curious Koi attraction).
 */
internal class KoiPondRenderer {
  private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
  private val strokePaint =
    Paint(Paint.ANTI_ALIAS_FLAG).apply {
      style = Paint.Style.STROKE
      strokeCap = Paint.Cap.ROUND
      strokeJoin = Paint.Join.ROUND
    }

  private val tempPath = Path()
  private val bodyPath = Path()
  private val clipPath = Path()
  private val tempRect = RectF()
  private val ovalRect = RectF()

  private val spineSegCount = 11
  private val spineX = FloatArray(spineSegCount)
  private val spineY = FloatArray(spineSegCount)
  private val leftX = FloatArray(spineSegCount)
  private val leftY = FloatArray(spineSegCount)
  private val rightX = FloatArray(spineSegCount)
  private val rightY = FloatArray(spineSegCount)
  private val finSides = floatArrayOf(-1f, 1f)
  private val koiWidthProfile =
    floatArrayOf(0.22f, 0.285f, 0.295f, 0.26f, 0.215f, 0.168f, 0.126f, 0.09f, 0.06f, 0.036f, 0.018f)

  private val kois = mutableListOf<KoiActor>()
  private val pebbles = mutableListOf<PondStone>()
  private val sandDots = mutableListOf<SandGrain>()
  private val ferns = mutableListOf<UnderwaterFern>()
  private val lilyPads = mutableListOf<LotusPad>()
  private val petals = mutableListOf<FloatingPetal>()
  private val duckweeds = mutableListOf<DuckweedDot>()
  private val bubbles = mutableListOf<PondBubble>()
  private val foodPellets = mutableListOf<FoodPellet>()
  private val splashDrops = mutableListOf<SplashDroplet>()
  private val currentWake = mutableListOf<CurrentTrailNode>()
  private val causticPools = mutableListOf<CausticPool>()

  // Cached shaders (never re-allocated per frame!)
  private var cachedBgShader: LinearGradient? = null
  private var cachedSunGlowShader: RadialGradient? = null
  private var cachedVignetteShader: RadialGradient? = null
  private var cachedCausticShader: RadialGradient? = null
  private var cachedCausticWarmShader: RadialGradient? = null
  private var cachedPadUnitShader: RadialGradient? = null
  private var cachedLureGlowShader: RadialGradient? = null
  private var cachedRippleCrestColor: Int = Color.rgb(206, 242, 238)
  private var cachedW = -1f
  private var cachedH = -1f
  private var cachedPalette: ColorPalettePreset? = null

  private var initializedW = 0f
  private var initializedH = 0f
  private var lastDensity = -1f
  private var lastDragX = -1f
  private var lastDragY = -1f
  private var holdGlowX = -1f
  private var holdGlowY = -1f
  private var holdGlowTimer = 0f
  private var rng = Random(7742)

  private data class KoiPatch(
    val segStart: Int,
    val lengthSegs: Float,
    val lateralOffset: Float,
    val widthFactor: Float,
    val isSumi: Boolean,
  )

  private data class KoiActor(
    var x: Float,
    var y: Float,
    var angle: Float,
    var targetAngle: Float,
    var speed: Float,
    var baseSpeed: Float,
    var size: Float,
    var phase: Float,
    var wanderPhase: Float,
    var depth: Float, // 0.65 (deep) .. 1.0 (near surface)
    val baseColor: Int,
    val dorsalTint: Int,
    val primaryColor: Int,
    val finColor: Int,
    val accentColor: Int,
    val hasBarbelAccent: Boolean,
    val patternSeed: Int,
    val patches: List<KoiPatch>,
    var burstTimer: Float = 0f,
    var wakeTimer: Float = 0f,
    var nibbleCooldown: Float = 0f,
    var interestX: Float = -1f,
    var interestY: Float = -1f,
    var interestTimer: Float = 0f,
  )

  private data class PondStone(
    val x: Float,
    val y: Float,
    val rx: Float,
    val ry: Float,
    val rotation: Float,
    val baseColor: Int,
    val highlightColor: Int,
    val hasMoss: Boolean,
    val mossAngle: Float,
  )

  private data class SandGrain(
    val x: Float,
    val y: Float,
    val r: Float,
    val alpha: Int,
  )

  private data class UnderwaterFern(
    val anchorX: Float,
    val anchorY: Float,
    val baseAngle: Float,
    val length: Float,
    val leafPairs: Int,
    val phase: Float,
  )

  private data class LotusPad(
    var x: Float,
    var y: Float,
    var vx: Float,
    var vy: Float,
    val homeX: Float,
    val homeY: Float,
    val radius: Float,
    var rotation: Float,
    val notchOffset: Float,
    var driftPhase: Float,
    val hasFlower: Boolean,
    val flowerHue: Int,
    val flowerOffsetX: Float,
    val flowerOffsetY: Float,
    val dewCount: Int,
    val dewSeed: Float,
  )

  private data class FloatingPetal(
    var x: Float,
    var y: Float,
    var vx: Float,
    var vy: Float,
    var angle: Float,
    var spin: Float,
    val size: Float,
    val color: Int,
    var phase: Float,
  )

  private data class DuckweedDot(
    var x: Float,
    var y: Float,
    var vx: Float,
    var vy: Float,
    val homeX: Float,
    val homeY: Float,
    val radius: Float,
    val color: Int,
  )

  private data class FoodPellet(
    var x: Float,
    var y: Float,
    var vx: Float,
    var vy: Float,
    val radius: Float,
    var age: Float,
    val maxAge: Float,
    var pulseTimer: Float,
  )

  private data class SplashDroplet(
    var x: Float,
    var y: Float,
    var vx: Float,
    var vy: Float,
    val radius: Float,
    var age: Float,
    val maxAge: Float,
    var landed: Boolean = false,
  )

  private data class CurrentTrailNode(
    val x: Float,
    val y: Float,
    var age: Float,
    val maxAge: Float,
    val width: Float,
  )

  private data class CausticPool(
    val baseXRatio: Float,
    val baseYRatio: Float,
    val radiusRatio: Float,
    val driftX: Float,
    val driftY: Float,
    val speed: Float,
    val phase: Float,
    val warm: Boolean,
  )

  fun ensurePopulated(width: Float, height: Float, density: Float) {
    if (width <= 0f || height <= 0f) return
    val needResize = initializedW != width || initializedH != height
    val needDensity = abs(lastDensity - density) > 0.15f
    if (!needResize && !needDensity && kois.isNotEmpty()) return

    initializedW = width
    initializedH = height
    lastDensity = density
    val seedRng = Random(4242)
    val baseDim = minOf(width, height)

    // 1. Soft breathing caustic light pools (unit-radius shaders cached separately)
    causticPools.clear()
    causticPools.add(CausticPool(0.20f, 0.16f, 0.50f, 0.045f, 0.030f, 0.34f, 0.0f, warm = true))
    causticPools.add(CausticPool(0.76f, 0.28f, 0.44f, 0.040f, 0.035f, 0.29f, 1.4f, warm = false))
    causticPools.add(CausticPool(0.46f, 0.48f, 0.54f, 0.050f, 0.025f, 0.24f, 2.7f, warm = false))
    causticPools.add(CausticPool(0.22f, 0.74f, 0.46f, 0.038f, 0.032f, 0.31f, 3.9f, warm = false))
    causticPools.add(CausticPool(0.80f, 0.78f, 0.48f, 0.042f, 0.028f, 0.27f, 5.1f, warm = true))

    // 2. Natural clustered riverbed pebbles around the pond margins (center stays clean & serene)
    pebbles.clear()
    sandDots.clear()
    val stonePalette =
      arrayOf(
        Pair(Color.rgb(34, 62, 66), Color.rgb(66, 102, 104)),
        Pair(Color.rgb(42, 64, 62), Color.rgb(80, 108, 102)),
        Pair(Color.rgb(48, 60, 58), Color.rgb(88, 102, 96)),
        Pair(Color.rgb(28, 52, 58), Color.rgb(56, 90, 96)),
        Pair(Color.rgb(54, 68, 64), Color.rgb(98, 114, 104)),
      )
    val clusterCenters =
      arrayOf(
        Pair(0.14f, 0.14f),
        Pair(0.86f, 0.18f),
        Pair(0.10f, 0.54f),
        Pair(0.90f, 0.56f),
        Pair(0.22f, 0.88f),
        Pair(0.82f, 0.86f),
      )
    val stonesPerCluster = (5 * density).toInt().coerceIn(3, 8)
    for (cluster in clusterCenters) {
      val cx = width * cluster.first
      val cy = height * cluster.second
      for (j in 0 until stonesPerCluster) {
        val a = seedRng.nextFloat() * (2f * PI.toFloat())
        val dist = baseDim * (0.015f + seedRng.nextFloat() * 0.19f)
        val sx = (cx + cos(a) * dist).coerceIn(baseDim * 0.01f, width - baseDim * 0.01f)
        val sy = (cy + sin(a) * dist * 0.9f).coerceIn(baseDim * 0.01f, height - baseDim * 0.01f)
        val rx = baseDim * (0.016f + seedRng.nextFloat() * 0.036f)
        val ry = rx * (0.64f + seedRng.nextFloat() * 0.28f)
        val swatch = stonePalette[seedRng.nextInt(stonePalette.size)]
        pebbles.add(
          PondStone(
            x = sx,
            y = sy,
            rx = rx,
            ry = ry,
            rotation = seedRng.nextFloat() * 180f,
            baseColor = swatch.first,
            highlightColor = swatch.second,
            hasMoss = j % 3 == 0,
            mossAngle = seedRng.nextFloat() * 360f,
          )
        )
      }
      // Delicate submerged sand grains near pebble clusters
      for (g in 0 until 7) {
        val a = seedRng.nextFloat() * (2f * PI.toFloat())
        val dist = baseDim * (0.04f + seedRng.nextFloat() * 0.22f)
        sandDots.add(
          SandGrain(
            x = cx + cos(a) * dist,
            y = cy + sin(a) * dist,
            r = baseDim * (0.0028f + seedRng.nextFloat() * 0.0038f),
            alpha = 32 + seedRng.nextInt(34),
          )
        )
      }
    }

    // 3. Soft corner underwater pond ferns (depth framing without clutter)
    ferns.clear()
    ferns.add(UnderwaterFern(width * 0.03f, height * 0.12f, 0.52f, baseDim * 0.22f, 7, 0.4f))
    ferns.add(UnderwaterFern(width * 0.97f, height * 0.20f, 2.55f, baseDim * 0.20f, 6, 1.8f))
    ferns.add(UnderwaterFern(width * 0.02f, height * 0.86f, -0.58f, baseDim * 0.24f, 7, 3.1f))
    ferns.add(UnderwaterFern(width * 0.98f, height * 0.82f, -2.42f, baseDim * 0.22f, 6, 4.4f))

    // 4. Authentic harmonized Koi varieties (no neon green/cyan!)
    kois.clear()
    val koiCount = (6 * density).toInt().coerceIn(4, 9)
    for (i in 0 until koiCount) {
      val variety = i % 6
      val size = baseDim * (0.076f + seedRng.nextFloat() * 0.030f)
      val baseSpd = baseDim * (0.074f + seedRng.nextFloat() * 0.034f)
      val angle = seedRng.nextFloat() * (2f * PI.toFloat())
      val depth = 0.72f + (i % 4) * 0.09f

      val baseColor: Int
      val dorsalTint: Int
      val primaryColor: Int
      val finColor: Int
      val accentColor: Int
      val patches = mutableListOf<KoiPatch>()

      when (variety) {
        0 -> {
          // Kohaku: crisp warm pearl + vermilion-coral patches
          baseColor = Color.rgb(246, 241, 232)
          dorsalTint = Color.rgb(255, 252, 246)
          primaryColor = Color.rgb(232, 86, 48)
          finColor = Color.rgb(244, 242, 234)
          accentColor = Color.rgb(212, 62, 34)
          patches.add(KoiPatch(1, 2.4f, 0.06f, 0.95f, false))
          patches.add(KoiPatch(4, 2.2f, -0.08f, 0.88f, false))
          patches.add(KoiPatch(7, 1.5f, 0.04f, 0.78f, false))
        }
        1 -> {
          // Yamabuki Ogon: luminous honey-gold
          baseColor = Color.rgb(245, 204, 92)
          dorsalTint = Color.rgb(255, 232, 146)
          primaryColor = Color.rgb(228, 152, 38)
          finColor = Color.rgb(250, 232, 178)
          accentColor = Color.rgb(198, 118, 22)
          patches.add(KoiPatch(0, 1.9f, 0.0f, 0.82f, false))
          patches.add(KoiPatch(3, 2.6f, 0.04f, 0.76f, false))
          patches.add(KoiPatch(6, 1.8f, -0.04f, 0.70f, false))
        }
        2 -> {
          // Sanke: ivory + persimmon red + delicate sumi ink accents
          baseColor = Color.rgb(244, 240, 234)
          dorsalTint = Color.rgb(255, 252, 248)
          primaryColor = Color.rgb(220, 74, 52)
          finColor = Color.rgb(240, 238, 232)
          accentColor = Color.rgb(38, 44, 48)
          patches.add(KoiPatch(0, 2.0f, -0.04f, 0.92f, false))
          patches.add(KoiPatch(3, 2.2f, 0.08f, 0.88f, false))
          patches.add(KoiPatch(6, 1.5f, -0.05f, 0.72f, false))
          patches.add(KoiPatch(2, 0.9f, 0.34f, 0.42f, true))
          patches.add(KoiPatch(5, 1.0f, -0.28f, 0.44f, true))
          patches.add(KoiPatch(7, 0.7f, 0.16f, 0.38f, true))
        }
        3 -> {
          // Showa: soft charcoal velvet + glowing tangerine saddle + pearl
          baseColor = Color.rgb(42, 48, 52)
          dorsalTint = Color.rgb(74, 82, 86)
          primaryColor = Color.rgb(234, 96, 52)
          finColor = Color.rgb(218, 212, 202)
          accentColor = Color.rgb(242, 238, 230)
          patches.add(KoiPatch(1, 1.9f, -0.10f, 0.92f, false))
          patches.add(KoiPatch(4, 2.2f, 0.06f, 0.90f, false))
          patches.add(KoiPatch(2, 1.2f, 0.24f, 0.62f, true)) // reused slot for cream contrast in Showa
          patches.add(KoiPatch(6, 1.4f, -0.14f, 0.68f, true))
        }
        4 -> {
          // Platinum Ogon: serene pearly silver-ivory
          baseColor = Color.rgb(228, 238, 236)
          dorsalTint = Color.rgb(252, 255, 254)
          primaryColor = Color.rgb(206, 218, 214)
          finColor = Color.rgb(236, 246, 244)
          accentColor = Color.rgb(214, 198, 162)
          patches.add(KoiPatch(1, 2.8f, 0.0f, 0.64f, false))
          patches.add(KoiPatch(5, 2.0f, 0.0f, 0.56f, false))
        }
        else -> {
          // Asagi-inspired: soft slate-blue dorsal + warm apricot flank blush
          baseColor = Color.rgb(238, 236, 228)
          dorsalTint = Color.rgb(248, 246, 240)
          primaryColor = Color.rgb(92, 134, 152)
          finColor = Color.rgb(242, 226, 208)
          accentColor = Color.rgb(232, 128, 76)
          patches.add(KoiPatch(1, 5.2f, 0.0f, 0.68f, false))
          patches.add(KoiPatch(2, 1.5f, 0.36f, 0.48f, true))
          patches.add(KoiPatch(4, 1.7f, -0.34f, 0.46f, true))
        }
      }

      // Spread fish gracefully across the pond so they don't start clumped
      val startX = width * (0.18f + ((i % 3) * 0.32f) + (seedRng.nextFloat() - 0.5f) * 0.14f)
      val startY = height * (0.18f + ((i / 3) * 0.30f) + (seedRng.nextFloat() - 0.5f) * 0.12f)
      kois.add(
        KoiActor(
          x = startX.coerceIn(width * 0.12f, width * 0.88f),
          y = startY.coerceIn(height * 0.12f, height * 0.88f),
          angle = angle,
          targetAngle = angle,
          speed = baseSpd,
          baseSpeed = baseSpd,
          size = size,
          phase = seedRng.nextFloat() * 6.28f,
          wanderPhase = seedRng.nextFloat() * 6.28f,
          depth = depth,
          baseColor = baseColor,
          dorsalTint = dorsalTint,
          primaryColor = primaryColor,
          finColor = finColor,
          accentColor = accentColor,
          hasBarbelAccent = true,
          patternSeed = variety,
          patches = patches,
          wakeTimer = seedRng.nextFloat() * 0.45f,
        )
      )
    }
    kois.sortBy { it.depth }

    // 5. Well-composed Lily Pads & Lotus Clusters around balanced thirds
    lilyPads.clear()
    duckweeds.clear()
    val padSpecs =
      arrayOf(
        // xRatio, yRatio, radiusRatio, hasFlower, flowerHue
        floatArrayOf(0.18f, 0.24f, 0.092f, 1f, 0f),
        floatArrayOf(0.28f, 0.29f, 0.062f, 0f, 1f),
        floatArrayOf(0.82f, 0.42f, 0.088f, 1f, 1f),
        floatArrayOf(0.22f, 0.74f, 0.096f, 1f, 2f),
        floatArrayOf(0.32f, 0.70f, 0.056f, 0f, 0f),
        floatArrayOf(0.76f, 0.80f, 0.072f, 0f, 1f),
      )
    val maxPads = (padSpecs.size * density.coerceIn(0.6f, 1.2f)).toInt().coerceIn(3, padSpecs.size)
    for (i in 0 until maxPads) {
      val s = padSpecs[i]
      val px = width * s[0]
      val py = height * s[1]
      val pr = baseDim * s[2]
      lilyPads.add(
        LotusPad(
          x = px,
          y = py,
          vx = 0f,
          vy = 0f,
          homeX = px,
          homeY = py,
          radius = pr,
          rotation = seedRng.nextFloat() * 360f,
          notchOffset = seedRng.nextFloat() * 6.28f,
          driftPhase = seedRng.nextFloat() * 6.28f,
          hasFlower = s[3] > 0.5f,
          flowerHue = s[4].toInt(),
          flowerOffsetX = (seedRng.nextFloat() - 0.5f) * pr * 0.45f,
          flowerOffsetY = (seedRng.nextFloat() - 0.5f) * pr * 0.45f,
          dewCount = 2 + seedRng.nextInt(2),
          dewSeed = seedRng.nextFloat() * 6.28f,
        )
      )
      // Tiny jade duckweed cluster tucked beside selected pads
      if (i % 2 == 0) {
        val dwBaseAngle = seedRng.nextFloat() * 6.28f
        for (d in 0 until 7) {
          val da = dwBaseAngle + (seedRng.nextFloat() - 0.5f) * 1.1f
          val dd = pr * (1.06f + seedRng.nextFloat() * 0.44f)
          val dx = px + cos(da) * dd
          val dy = py + sin(da) * dd
          val tone = seedRng.nextInt(28)
          duckweeds.add(
            DuckweedDot(
              x = dx,
              y = dy,
              vx = 0f,
              vy = 0f,
              homeX = dx,
              homeY = dy,
              radius = baseDim * (0.0045f + seedRng.nextFloat() * 0.005f),
              color = Color.rgb(66 + tone, 134 + tone, 78 + tone / 2),
            )
          )
        }
      }
    }

    // 6. Delicate drifting sakura/lotus petals resting on the water surface
    petals.clear()
    val petalCount = (12 * density).toInt().coerceIn(7, 18)
    val petalColors =
      intArrayOf(
        Color.rgb(248, 198, 212),
        Color.rgb(252, 224, 232),
        Color.rgb(248, 240, 236),
        Color.rgb(248, 212, 184),
      )
    for (i in 0 until petalCount) {
      petals.add(
        FloatingPetal(
          x = seedRng.nextFloat() * width,
          y = seedRng.nextFloat() * height,
          vx = 4f + seedRng.nextFloat() * 6f,
          vy = 3f + seedRng.nextFloat() * 5f,
          angle = seedRng.nextFloat() * 360f,
          spin = (seedRng.nextFloat() - 0.5f) * 16f,
          size = baseDim * (0.009f + seedRng.nextFloat() * 0.006f),
          color = petalColors[i % petalColors.size],
          phase = seedRng.nextFloat() * 6.28f,
        )
      )
    }

    bubbles.clear()
    foodPellets.clear()
    splashDrops.clear()
    currentWake.clear()
  }

  fun onTap(
    x: Float,
    y: Float,
    style: TouchInteractionStyle,
    intensity: Float,
    ripples: MutableList<WaterRipple>,
  ) {
    val safeInt = intensity.coerceIn(0.6f, 1.4f)
    holdGlowX = x
    holdGlowY = y
    holdGlowTimer = 1.0f
    lastDragX = x
    lastDragY = y

    // 1. Spawn water splash droplets arcing outward from the tap point
    val dropCount = (6 * safeInt).toInt().coerceIn(4, 10)
    for (i in 0 until dropCount) {
      val a = (i.toFloat() / dropCount) * (2f * PI.toFloat()) + (rng.nextFloat() - 0.5f) * 0.45f
      val spd = (42f + rng.nextFloat() * 58f) * safeInt
      splashDrops.add(
        SplashDroplet(
          x = x + cos(a) * 4f,
          y = y + sin(a) * 4f,
          vx = cos(a) * spd,
          vy = sin(a) * spd - 36f * safeInt,
          radius = (2.6f + rng.nextFloat() * 2.8f) * safeInt.coerceAtMost(1.25f),
          age = 0f,
          maxAge = 0.42f + rng.nextFloat() * 0.24f,
        )
      )
    }
    if (splashDrops.size > 38) {
      repeat(splashDrops.size - 38) { splashDrops.removeAt(0) }
    }

    // 2. Drop tiny floating Koi food morsels so fish gracefully curve over to nibble!
    val pelletCount = if (style == TouchInteractionStyle.STARDUST_ATTRACTOR) 5 else 3
    for (i in 0 until pelletCount) {
      val a = rng.nextFloat() * (2f * PI.toFloat())
      val r = 10f + rng.nextFloat() * 26f
      foodPellets.add(
        FoodPellet(
          x = x + cos(a) * r,
          y = y + sin(a) * r,
          vx = cos(a) * (14f + rng.nextFloat() * 18f),
          vy = sin(a) * (14f + rng.nextFloat() * 18f),
          radius = 3.2f + rng.nextFloat() * 1.8f,
          age = 0f,
          maxAge = 9.5f + rng.nextFloat() * 3.5f,
          pulseTimer = 0.2f + rng.nextFloat() * 0.6f,
        )
      )
    }
    if (foodPellets.size > 22) {
      repeat(foodPellets.size - 22) { foodPellets.removeAt(0) }
    }

    // 3. Drop 2 delicate blossom petals near the ripple
    val baseDim = minOf(initializedW, initializedH).coerceAtLeast(320f)
    for (i in 0 until 2) {
      val a = rng.nextFloat() * (2f * PI.toFloat())
      petals.add(
        FloatingPetal(
          x = x + cos(a) * 12f,
          y = y + sin(a) * 12f,
          vx = cos(a) * 32f,
          vy = sin(a) * 32f,
          angle = rng.nextFloat() * 360f,
          spin = (rng.nextFloat() - 0.5f) * 70f,
          size = baseDim * (0.009f + rng.nextFloat() * 0.005f),
          color = if (i == 0) Color.rgb(252, 212, 224) else Color.rgb(252, 240, 232),
          phase = rng.nextFloat() * 6.28f,
        )
      )
    }
    if (petals.size > 28) {
      repeat(petals.size - 28) { petals.removeAt(0) }
    }

    // 4. Outward impulse on floating petals, duckweed & lily pads
    pushSurfaceObjects(x, y, strength = 1.0f * safeInt, radius = baseDim * 0.36f)

    // 5. Gentle Koi reaction: attract curious fish toward food (closer startle dart only if tapped right on top in non-attractor mode)
    val attractAll = style == TouchInteractionStyle.STARDUST_ATTRACTOR
    for (koi in kois) {
      val dx = koi.x - x
      val dy = koi.y - y
      val dist = hypot(dx, dy).coerceAtLeast(1f)
      if (!attractAll && dist < koi.size * 0.85f) {
        // Playful shy dart when finger taps right on the fish's back
        koi.targetAngle = atan2(dy, dx)
        koi.burstTimer = 0.85f
        koi.wakeTimer = 0f
      } else if (dist < baseDim * 1.1f || attractAll) {
        koi.interestX = x + (rng.nextFloat() - 0.5f) * 28f
        koi.interestY = y + (rng.nextFloat() - 0.5f) * 28f
        koi.interestTimer = if (attractAll) 6.5f else 4.8f
        koi.burstTimer = maxOf(koi.burstTimer, 0.35f)
      }
    }

    // 6. Extra soft outer expanding water crest
    if (ripples.size < 52) {
      ripples.add(
        WaterRipple(
          x = x,
          y = y,
          radius = 12f,
          maxRadius = baseDim * 0.38f * safeInt.coerceAtMost(1.2f),
          alpha = 0.62f,
          speed = 118f,
          strokeWidth = 2.6f,
        )
      )
    }
  }

  fun onDrag(
    x: Float,
    y: Float,
    style: TouchInteractionStyle,
    intensity: Float,
    ripples: MutableList<WaterRipple>,
  ) {
    val safeInt = intensity.coerceIn(0.6f, 1.4f)
    holdGlowX = x
    holdGlowY = y
    holdGlowTimer = 0.55f

    val baseDim = minOf(initializedW, initializedH).coerceAtLeast(320f)
    val movedDist =
      if (lastDragX >= 0f) hypot(x - lastDragX, y - lastDragY) else 0f

    if (movedDist > 4f) {
      currentWake.add(
        CurrentTrailNode(
          x = x,
          y = y,
          age = 0f,
          maxAge = 0.95f,
          width = (18f + (movedDist * 0.25f).coerceAtMost(16f)) * safeInt.coerceAtMost(1.2f),
        )
      )
      if (currentWake.size > 46) currentWake.removeAt(0)

      if (ripples.size < 46 && rng.nextFloat() < 0.38f) {
        ripples.add(
          WaterRipple(
            x = x,
            y = y,
            radius = 5f,
            maxRadius = baseDim * 0.22f * safeInt.coerceAtMost(1.2f),
            alpha = 0.58f,
            speed = 108f,
            strokeWidth = 2.0f,
          )
        )
      }
      pushSurfaceObjects(x, y, strength = 0.42f * safeInt, radius = baseDim * 0.26f)
    }

    lastDragX = x
    lastDragY = y

    // Nearby Koi gently follow the fingertip ripples
    val pullRadius = if (style == TouchInteractionStyle.STARDUST_ATTRACTOR) baseDim * 1.4f else baseDim * 0.72f
    for (koi in kois) {
      val dist = hypot(x - koi.x, y - koi.y)
      if (dist < pullRadius && dist > koi.size * 0.7f) {
        koi.interestX = x
        koi.interestY = y
        koi.interestTimer = 2.2f
      }
    }
  }

  private fun pushSurfaceObjects(x: Float, y: Float, strength: Float, radius: Float) {
    for (pad in lilyPads) {
      val dx = pad.x - x
      val dy = pad.y - y
      val dist = hypot(dx, dy).coerceAtLeast(1f)
      if (dist < radius + pad.radius) {
        val f = (1f - dist / (radius + pad.radius)) * 28f * strength
        pad.vx += (dx / dist) * f
        pad.vy += (dy / dist) * f
      }
    }
    for (petal in petals) {
      val dx = petal.x - x
      val dy = petal.y - y
      val dist = hypot(dx, dy).coerceAtLeast(1f)
      if (dist < radius) {
        val f = (1f - dist / radius) * 58f * strength
        petal.vx += (dx / dist) * f
        petal.vy += (dy / dist) * f
        petal.spin += (if (dx > 0f) 1f else -1f) * 35f * strength
      }
    }
    for (dw in duckweeds) {
      val dx = dw.x - x
      val dy = dw.y - y
      val dist = hypot(dx, dy).coerceAtLeast(1f)
      if (dist < radius * 0.85f) {
        val f = (1f - dist / (radius * 0.85f)) * 42f * strength
        dw.vx += (dx / dist) * f
        dw.vy += (dy / dist) * f
      }
    }
  }

  fun update(
    dt: Float,
    width: Float,
    height: Float,
    config: WallpaperConfig,
    ripples: MutableList<WaterRipple>,
  ) {
    val speedMul = config.speed
    val baseDim = minOf(width, height).coerceAtLeast(320f)
    if (holdGlowTimer > 0f) {
      holdGlowTimer = (holdGlowTimer - dt).coerceAtLeast(0f)
    }

    // 1. Update food pellets (gentle drift + soft golden rings)
    val fIter = foodPellets.iterator()
    while (fIter.hasNext()) {
      val fp = fIter.next()
      fp.age += dt
      fp.vx *= (1f - dt * 2.2f).coerceIn(0.6f, 1f)
      fp.vy *= (1f - dt * 2.2f).coerceIn(0.6f, 1f)
      fp.x += fp.vx * dt
      fp.y += fp.vy * dt
      fp.pulseTimer -= dt
      if (fp.pulseTimer <= 0f) {
        fp.pulseTimer = 1.6f + rng.nextFloat() * 0.8f
        if (ripples.size < 46) {
          ripples.add(
            WaterRipple(
              x = fp.x,
              y = fp.y,
              radius = 3f,
              maxRadius = baseDim * 0.085f,
              alpha = 0.34f,
              speed = 34f,
              strokeWidth = 1.3f,
              isSwimWake = true,
            )
          )
        }
      }
      if (fp.age >= fp.maxAge) fIter.remove()
    }

    // 2. Update splash droplets (arc + micro-ripple when landing)
    val dIter = splashDrops.iterator()
    while (dIter.hasNext()) {
      val drop = dIter.next()
      drop.age += dt
      drop.vy += 170f * dt
      drop.x += drop.vx * dt
      drop.y += drop.vy * dt
      if (!drop.landed && drop.age >= drop.maxAge * 0.72f) {
        drop.landed = true
        if (ripples.size < 50) {
          ripples.add(
            WaterRipple(
              x = drop.x,
              y = drop.y,
              radius = 2f,
              maxRadius = baseDim * 0.095f,
              alpha = 0.44f,
              speed = 66f,
              strokeWidth = 1.4f,
            )
          )
        }
      }
      if (drop.age >= drop.maxAge) dIter.remove()
    }

    // 3. Update water drag current trail
    val wakeIter = currentWake.iterator()
    while (wakeIter.hasNext()) {
      val n = wakeIter.next()
      n.age += dt
      if (n.age >= n.maxAge) wakeIter.remove()
    }

    // 4. Update Koi fish with smooth steering, food seeking, and gentle separation
    val margin = baseDim * 0.10f
    for (i in kois.indices) {
      val koi = kois[i]
      if (koi.burstTimer > 0f) koi.burstTimer = (koi.burstTimer - dt).coerceAtLeast(0f)
      if (koi.nibbleCooldown > 0f) koi.nibbleCooldown = (koi.nibbleCooldown - dt).coerceAtLeast(0f)
      if (koi.interestTimer > 0f) koi.interestTimer = (koi.interestTimer - dt).coerceAtLeast(0f)

      // Check closest food pellet first
      var targetFood: FoodPellet? = null
      var bestFoodDist = baseDim * 0.58f
      for (fp in foodPellets) {
        val d = hypot(fp.x - koi.x, fp.y - koi.y)
        if (d < bestFoodDist) {
          bestFoodDist = d
          targetFood = fp
        }
      }

      if (targetFood != null) {
        val desiredAngle = atan2(targetFood.y - koi.y, targetFood.x - koi.x)
        koi.targetAngle = lerpAngle(koi.targetAngle, desiredAngle, (dt * 3.8f).coerceAtMost(1f))
        if (bestFoodDist < koi.size * 0.34f && koi.nibbleCooldown <= 0f) {
          // Nibble!
          koi.nibbleCooldown = 0.55f
          koi.burstTimer = 0.35f
          foodPellets.remove(targetFood)
          if (ripples.size < 48) {
            ripples.add(
              WaterRipple(
                x = targetFood.x,
                y = targetFood.y,
                radius = 4f,
                maxRadius = baseDim * 0.16f,
                alpha = 0.56f,
                speed = 76f,
                strokeWidth = 1.9f,
              )
            )
          }
          if (bubbles.size < 28) {
            bubbles.add(
              PondBubble(
                x = targetFood.x,
                y = targetFood.y,
                radius = 3.2f,
                vy = -26f,
                life = 0f,
                maxLife = 1.4f,
                wobblePhase = koi.phase,
              )
            )
          }
        }
      } else if (koi.interestTimer > 0f && koi.interestX >= 0f) {
        val distToInterest = hypot(koi.interestX - koi.x, koi.interestY - koi.y)
        if (distToInterest > koi.size * 0.65f) {
          val desiredAngle = atan2(koi.interestY - koi.y, koi.interestX - koi.x)
          koi.targetAngle = lerpAngle(koi.targetAngle, desiredAngle, (dt * 2.4f).coerceAtMost(1f))
        } else {
          // Gentle circling around tap area
          koi.targetAngle += dt * 0.9f * (if (i % 2 == 0) 1f else -1f)
        }
      } else {
        // Serene organic wandering
        koi.wanderPhase += dt * (0.48f + (i % 3) * 0.14f) * speedMul
        koi.targetAngle += (sin(koi.wanderPhase) * 0.54f + sin(koi.wanderPhase * 0.37f) * 0.25f) * dt * speedMul
      }

      // Gentle personal-space separation so fish rarely stack on each other
      var sepX = 0f
      var sepY = 0f
      for (j in kois.indices) {
        if (i == j) continue
        val other = kois[j]
        val dx = koi.x - other.x
        val dy = koi.y - other.y
        val dist = hypot(dx, dy).coerceAtLeast(1f)
        val minSpace = (koi.size + other.size) * 0.64f
        if (dist < minSpace) {
          val push = (1f - dist / minSpace)
          sepX += (dx / dist) * push
          sepY += (dy / dist) * push
        }
      }
      if (sepX != 0f || sepY != 0f) {
        val sepAngle = atan2(sepY, sepX)
        koi.targetAngle = lerpAngle(koi.targetAngle, sepAngle, (dt * 1.45f).coerceAtMost(1f))
      }

      // Soft turning back from pond banks
      if (koi.x < margin || koi.x > width - margin || koi.y < margin || koi.y > height - margin) {
        val centerAngle = atan2(height * 0.5f - koi.y, width * 0.5f - koi.x)
        koi.targetAngle = lerpAngle(koi.targetAngle, centerAngle, (dt * 2.4f).coerceAtMost(1f))
      }

      val targetSpd =
        koi.baseSpeed *
          speedMul *
          (1f + koi.burstTimer * 1.05f + (if (targetFood != null) 0.28f else 0f))
      koi.speed += (targetSpd - koi.speed) * (dt * 3.2f).coerceAtMost(1f)

      val turnRate = (2.15f + koi.burstTimer * 1.1f) * speedMul
      koi.angle = lerpAngle(koi.angle, koi.targetAngle, (dt * turnRate).coerceAtMost(1f))
      koi.x += cos(koi.angle) * koi.speed * dt
      koi.y += sin(koi.angle) * koi.speed * dt
      koi.phase += dt * (4.3f + (koi.speed / koi.baseSpeed) * 1.9f) * speedMul

      // Gentle swimming tail ripples + occasional oxygen bubble
      koi.wakeTimer -= dt * (0.9f + koi.burstTimer * 1.3f) * speedMul
      if (koi.wakeTimer <= 0f) {
        koi.wakeTimer = 0.85f + (i % 3) * 0.14f
        if (ripples.size < 34) {
          val tailX = koi.x - cos(koi.angle) * koi.size * 1.15f
          val tailY = koi.y - sin(koi.angle) * koi.size * 1.15f
          ripples.add(
            WaterRipple(
              x = tailX,
              y = tailY,
              radius = koi.size * 0.14f,
              maxRadius = koi.size * (0.96f + koi.burstTimer * 0.38f),
              alpha = 0.28f + koi.burstTimer * 0.20f,
              speed = 42f * speedMul,
              strokeWidth = 1.4f,
              isSwimWake = true,
            )
          )
        }
        if (bubbles.size < 22 && abs(sin(koi.phase)) > 0.72f) {
          bubbles.add(
            PondBubble(
              x = koi.x - cos(koi.angle) * koi.size * 0.65f,
              y = koi.y - sin(koi.angle) * koi.size * 0.65f,
              radius = (koi.size * 0.026f).coerceIn(1.8f, 3.8f),
              vy = -18f - (i % 3) * 5f,
              life = 0f,
              maxLife = 1.6f,
              wobblePhase = koi.phase,
            )
          )
        }
      }

      // Gently nudge nearby lily pads if a Koi swims right under their rim
      for (pad in lilyPads) {
        val pdx = pad.x - koi.x
        val pdy = pad.y - koi.y
        val pdist = hypot(pdx, pdy).coerceAtLeast(1f)
        if (pdist < pad.radius * 0.95f) {
          pad.vx += (pdx / pdist) * 8f * dt
          pad.vy += (pdy / pdist) * 8f * dt
        }
      }
    }

    // 5. Update Lily Pads (spring return to home + gentle floating drift)
    for (pad in lilyPads) {
      pad.driftPhase += dt * 0.42f * speedMul
      val homeOffsetX = (pad.homeX + sin(pad.driftPhase) * 9f) - pad.x
      val homeOffsetY = (pad.homeY + cos(pad.driftPhase * 0.78f) * 7f) - pad.y
      pad.vx += homeOffsetX * 1.4f * dt
      pad.vy += homeOffsetY * 1.4f * dt
      pad.vx *= (1f - dt * 2.8f).coerceIn(0.6f, 1f)
      pad.vy *= (1f - dt * 2.8f).coerceIn(0.6f, 1f)
      pad.x += pad.vx * dt
      pad.y += pad.vy * dt
      pad.rotation += sin(pad.driftPhase * 0.65f) * 2.4f * dt
    }

    // 6. Update Duckweed clusters
    for (dw in duckweeds) {
      dw.vx += (dw.homeX - dw.x) * 0.9f * dt
      dw.vy += (dw.homeY - dw.y) * 0.9f * dt
      dw.vx *= (1f - dt * 2.4f).coerceIn(0.6f, 1f)
      dw.vy *= (1f - dt * 2.4f).coerceIn(0.6f, 1f)
      dw.x += dw.vx * dt
      dw.y += dw.vy * dt
    }

    // 7. Update floating sakura/water petals
    for (p in petals) {
      p.phase += dt * 1.1f * speedMul
      val driftVx = 5f + sin(p.phase) * 7f
      val driftVy = 3.5f + cos(p.phase * 0.8f) * 5f
      p.vx += (driftVx - p.vx) * (dt * 1.4f).coerceAtMost(1f)
      p.vy += (driftVy - p.vy) * (dt * 1.4f).coerceAtMost(1f)
      p.x += p.vx * dt * speedMul
      p.y += p.vy * dt * speedMul
      p.spin *= (1f - dt * 0.8f).coerceIn(0.8f, 1f)
      p.angle += p.spin * dt
      if (p.x > width + 24f) p.x = -20f
      if (p.x < -24f) p.x = width + 20f
      if (p.y > height + 24f) p.y = -20f
      if (p.y < -24f) p.y = height + 20f
    }

    // 8. Update rising bubbles
    val bIter = bubbles.iterator()
    while (bIter.hasNext()) {
      val b = bIter.next()
      b.life += dt
      b.wobblePhase += dt * 4.5f
      b.x += sin(b.wobblePhase) * 12f * dt
      b.y += b.vy * dt
      if (b.life >= b.maxLife) bIter.remove()
    }
  }

  fun draw(
    canvas: Canvas,
    width: Float,
    height: Float,
    timeSec: Float,
    palette: ColorPalettePreset,
    ripples: List<WaterRipple>,
  ) {
    ensureCachedShaders(width, height, palette)

    // 1. Even, luminous Japanese garden pond water bed gradient (always full opacity!)
    fillPaint.alpha = 255
    fillPaint.shader = cachedBgShader
    canvas.drawRect(0f, 0f, width, height, fillPaint)

    // 2. Consistent soft sunlit top-left corner wash + bottom-right depth vignette
    fillPaint.shader = cachedSunGlowShader
    canvas.drawRect(0f, 0f, width, height, fillPaint)
    fillPaint.shader = cachedVignetteShader
    canvas.drawRect(0f, 0f, width, height, fillPaint)
    fillPaint.shader = null

    // 3. Soft corner submerged pond-weed silhouettes swaying gently
    drawUnderwaterFerns(canvas, timeSec)

    // 4. Clustered natural riverbed pebbles & fine sand grains
    drawRiverbedPebbles(canvas)

    // 5. Soft radial caustic pools + subtle animated dappled ripple ribbons (ZERO hard circles/stripes!)
    drawWaterCaustics(canvas, width, height, timeSec)

    // 6. Soft two-pass parallax riverbed shadows under every Koi
    for (koi in kois) {
      drawSingleKoi(canvas, koi, isShadow = true)
    }

    // 7. Koi bodies (depth-sorted: deeper fish drawn first)
    for (koi in kois) {
      drawSingleKoi(canvas, koi, isShadow = false)
    }

    // 8. Rising oxygen bubbles
    for (b in bubbles) {
      val alpha = ((1f - b.life / b.maxLife) * 135).toInt().coerceIn(0, 155)
      strokePaint.color = Color.argb(alpha, 212, 246, 242)
      strokePaint.strokeWidth = 1.2f
      canvas.drawCircle(b.x, b.y, b.radius, strokePaint)
      fillPaint.color = Color.argb((alpha * 0.72f).toInt(), 246, 255, 252)
      canvas.drawCircle(b.x - b.radius * 0.3f, b.y - b.radius * 0.3f, b.radius * 0.30f, fillPaint)
    }

    // 9. Gentle bow & tail hydrodynamic wakes
    for (koi in kois) {
      drawGentleSwimWake(canvas, koi, timeSec)
    }

    // 10. Silky finger water-drag current ribbon
    drawCurrentWakeTrail(canvas)

    // 11. Active warm golden food-lure glow when touching/holding water
    if (holdGlowTimer > 0f && holdGlowX >= 0f && cachedLureGlowShader != null) {
      val pulse = (holdGlowTimer / 1.0f).coerceIn(0f, 1f)
      val r = minOf(width, height) * (0.14f + sin(timeSec * 5f) * 0.015f)
      canvas.save()
      canvas.translate(holdGlowX, holdGlowY)
      canvas.scale(r, r)
      fillPaint.shader = cachedLureGlowShader
      fillPaint.alpha = (pulse * 120).toInt().coerceIn(0, 130)
      canvas.drawCircle(0f, 0f, 1f, fillPaint)
      fillPaint.alpha = 255
      fillPaint.shader = null
      canvas.restore()
    }

    // 12. Layered liquid surface ripples
    for (ripple in ripples) {
      WaterSurfaceDrawer.drawOrganicWaterRipple(
        canvas = canvas,
        ripple = ripple,
        timeSec = timeSec,
        crestColor = cachedRippleCrestColor,
        strokePaint = strokePaint,
        fillPaint = fillPaint,
        path = tempPath,
        perspectiveYScale = 0.88f,
      )
    }

    // 13. Floating Koi food morsels & drifting sakura petals & duckweed clusters
    drawFoodPellets(canvas, timeSec)
    drawDuckweedAndPetals(canvas)

    // 14. Lush undulating lily pads & layered watercolor lotus blossoms
    for (pad in lilyPads) {
      drawLilyPad(canvas, pad, timeSec)
    }

    // 15. Crisp arcing tap splash droplets above the surface
    drawSplashDroplets(canvas)
  }

  private fun ensureCachedShaders(width: Float, height: Float, palette: ColorPalettePreset) {
    if (cachedBgShader != null && cachedW == width && cachedH == height && cachedPalette == palette) {
      return
    }
    cachedW = width
    cachedH = height
    cachedPalette = palette

    val topCol: Int
    val midCol: Int
    val deepCol: Int
    val sunCol: Int
    val causticCool: Int
    val causticWarm: Int
    when (palette) {
      ColorPalettePreset.TWILIGHT_SAKURA -> {
        topCol = Color.rgb(30, 62, 78)
        midCol = Color.rgb(18, 46, 62)
        deepCol = Color.rgb(10, 26, 38)
        sunCol = Color.argb(66, 238, 198, 212)
        causticCool = Color.argb(38, 148, 212, 224)
        causticWarm = Color.argb(32, 248, 206, 218)
        cachedRippleCrestColor = Color.rgb(228, 232, 246)
      }
      ColorPalettePreset.SUNSET_AMBER -> {
        topCol = Color.rgb(34, 82, 78)
        midCol = Color.rgb(18, 56, 58)
        deepCol = Color.rgb(10, 32, 34)
        sunCol = Color.argb(72, 255, 224, 158)
        causticCool = Color.argb(36, 138, 218, 204)
        causticWarm = Color.argb(40, 255, 224, 156)
        cachedRippleCrestColor = Color.rgb(248, 238, 212)
      }
      ColorPalettePreset.OCEAN_BIOLUME -> {
        topCol = Color.rgb(24, 92, 112)
        midCol = Color.rgb(12, 62, 82)
        deepCol = Color.rgb(6, 34, 48)
        sunCol = Color.argb(68, 186, 244, 252)
        causticCool = Color.argb(42, 142, 234, 248)
        causticWarm = Color.argb(30, 188, 250, 238)
        cachedRippleCrestColor = Color.rgb(208, 246, 255)
      }
      ColorPalettePreset.EMERALD_ABYSS -> {
        // Serene, balanced, luminous Japanese Jade-Teal garden pond
        topCol = Color.rgb(28, 92, 86)
        midCol = Color.rgb(16, 66, 68)
        deepCol = Color.rgb(8, 36, 40)
        sunCol = Color.argb(64, 198, 242, 222)
        causticCool = Color.argb(40, 132, 226, 214)
        causticWarm = Color.argb(34, 212, 246, 214)
        cachedRippleCrestColor = Color.rgb(210, 246, 238)
      }
    }

    cachedBgShader =
      LinearGradient(
        width * 0.12f,
        0f,
        width * 0.88f,
        height,
        intArrayOf(topCol, midCol, deepCol),
        floatArrayOf(0f, 0.56f, 1f),
        Shader.TileMode.CLAMP,
      )

    cachedSunGlowShader =
      RadialGradient(
        width * 0.16f,
        height * 0.12f,
        maxOf(width, height) * 0.72f,
        intArrayOf(sunCol, Color.argb(18, 160, 224, 212), Color.TRANSPARENT),
        floatArrayOf(0f, 0.48f, 1f),
        Shader.TileMode.CLAMP,
      )

    cachedVignetteShader =
      RadialGradient(
        width * 0.5f,
        height * 0.48f,
        maxOf(width, height) * 0.78f,
        intArrayOf(Color.TRANSPARENT, Color.argb(44, 3, 14, 18), Color.argb(102, 2, 10, 14)),
        floatArrayOf(0.45f, 0.80f, 1f),
        Shader.TileMode.CLAMP,
      )

    // Unit-radius soft radial shaders (scaled with canvas matrix — zero per-frame allocations!)
    cachedCausticShader =
      RadialGradient(
        0f,
        0f,
        1f,
        intArrayOf(
          causticCool,
          Color.argb(18, Color.red(causticCool), Color.green(causticCool), Color.blue(causticCool)),
          Color.TRANSPARENT,
        ),
        floatArrayOf(0f, 0.52f, 1f),
        Shader.TileMode.CLAMP,
      )

    cachedCausticWarmShader =
      RadialGradient(
        0f,
        0f,
        1f,
        intArrayOf(
          causticWarm,
          Color.argb(16, Color.red(causticWarm), Color.green(causticWarm), Color.blue(causticWarm)),
          Color.TRANSPARENT,
        ),
        floatArrayOf(0f, 0.50f, 1f),
        Shader.TileMode.CLAMP,
      )

    cachedPadUnitShader =
      RadialGradient(
        -0.22f,
        -0.24f,
        1.25f,
        intArrayOf(
          Color.rgb(86, 164, 106),
          Color.rgb(44, 122, 82),
          Color.rgb(28, 86, 62),
        ),
        floatArrayOf(0f, 0.58f, 1f),
        Shader.TileMode.CLAMP,
      )

    cachedLureGlowShader =
      RadialGradient(
        0f,
        0f,
        1f,
        intArrayOf(
          Color.argb(140, 248, 228, 178),
          Color.argb(46, 178, 242, 230),
          Color.TRANSPARENT,
        ),
        floatArrayOf(0f, 0.45f, 1f),
        Shader.TileMode.CLAMP,
      )
  }

  private fun drawUnderwaterFerns(canvas: Canvas, timeSec: Float) {
    for (f in ferns) {
      val sway = sin(timeSec * 0.72f + f.phase) * 0.08f
      val dirAngle = f.baseAngle + sway
      val tipX = f.anchorX + cos(dirAngle) * f.length
      val tipY = f.anchorY + sin(dirAngle) * f.length
      val midX = f.anchorX + cos(f.baseAngle) * f.length * 0.52f
      val midY = f.anchorY + sin(f.baseAngle) * f.length * 0.52f

      strokePaint.color = Color.argb(72, 16, 62, 56)
      strokePaint.strokeWidth = 2.4f
      tempPath.reset()
      tempPath.moveTo(f.anchorX, f.anchorY)
      tempPath.quadTo(midX, midY, tipX, tipY)
      canvas.drawPath(tempPath, strokePaint)

      fillPaint.color = Color.argb(66, 26, 86, 72)
      for (p in 1..f.leafPairs) {
        val t = p.toFloat() / (f.leafPairs + 0.5f)
        val bx = (1f - t) * (1f - t) * f.anchorX + 2f * (1f - t) * t * midX + t * t * tipX
        val by = (1f - t) * (1f - t) * f.anchorY + 2f * (1f - t) * t * midY + t * t * tipY
        val frondLen = f.length * (0.28f * (1f - t * 0.48f))
        for (side in finSides) {
          val la = dirAngle + side * (0.92f + sin(timeSec * 0.9f + p) * 0.06f)
          val lx = bx + cos(la) * frondLen
          val ly = by + sin(la) * frondLen
          val perp = la + PI.toFloat() * 0.5f
          val w = frondLen * 0.28f
          tempPath.reset()
          tempPath.moveTo(bx, by)
          tempPath.quadTo((bx + lx) * 0.5f + cos(perp) * w, (by + ly) * 0.5f + sin(perp) * w, lx, ly)
          tempPath.quadTo((bx + lx) * 0.5f - cos(perp) * w, (by + ly) * 0.5f - sin(perp) * w, bx, by)
          canvas.drawPath(tempPath, fillPaint)
        }
      }
    }
  }

  private fun drawRiverbedPebbles(canvas: Canvas) {
    // Subtle sand grains around clusters
    fillPaint.color = Color.argb(46, 134, 168, 158)
    for (g in sandDots) {
      fillPaint.alpha = g.alpha
      canvas.drawCircle(g.x, g.y, g.r, fillPaint)
    }
    fillPaint.alpha = 255

    // Smooth river stones with soft offset cast shadows & gentle moss accents
    for (p in pebbles) {
      canvas.save()
      canvas.translate(p.x, p.y)
      canvas.rotate(p.rotation)

      // Soft diffused shadow down-right
      fillPaint.color = Color.argb(44, 2, 16, 20)
      tempRect.set(-p.rx * 1.1f + 4f, -p.ry * 1.1f + 6f, p.rx * 1.1f + 4f, p.ry * 1.1f + 6f)
      canvas.drawOval(tempRect, fillPaint)

      // Stone base body
      fillPaint.color = Color.argb(175, Color.red(p.baseColor), Color.green(p.baseColor), Color.blue(p.baseColor))
      tempRect.set(-p.rx, -p.ry, p.rx, p.ry)
      canvas.drawOval(tempRect, fillPaint)

      // Soft upper-left rounded highlight facet
      fillPaint.color = Color.argb(72, Color.red(p.highlightColor), Color.green(p.highlightColor), Color.blue(p.highlightColor))
      tempRect.set(-p.rx * 0.72f, -p.ry * 0.72f, p.rx * 0.34f, p.ry * 0.24f)
      canvas.drawOval(tempRect, fillPaint)

      // Faint velvet moss accent on selected corner stones
      if (p.hasMoss) {
        val mx = cos(Math.toRadians(p.mossAngle.toDouble())).toFloat() * p.rx * 0.42f
        val my = sin(Math.toRadians(p.mossAngle.toDouble())).toFloat() * p.ry * 0.40f
        fillPaint.color = Color.argb(56, 56, 118, 76)
        canvas.drawCircle(mx, my, minOf(p.rx, p.ry) * 0.36f, fillPaint)
      }
      canvas.restore()
    }
  }

  private fun drawWaterCaustics(canvas: Canvas, width: Float, height: Float, timeSec: Float) {
    val baseDim = minOf(width, height)

    // 1. Soft cached RadialGradient caustic glow pools (seamless feathered edges!)
    for (pool in causticPools) {
      val cx = width * (pool.baseXRatio + sin(timeSec * pool.speed + pool.phase) * pool.driftX)
      val cy = height * (pool.baseYRatio + cos(timeSec * pool.speed * 0.85f + pool.phase) * pool.driftY)
      val r = baseDim * (pool.radiusRatio + sin(timeSec * 0.45f + pool.phase) * 0.04f)
      val shader = if (pool.warm) cachedCausticWarmShader else cachedCausticShader
      if (shader != null) {
        canvas.save()
        canvas.translate(cx, cy)
        canvas.scale(r * 1.15f, r * 0.92f)
        fillPaint.shader = shader
        fillPaint.alpha = (165 + sin(timeSec * 0.6f + pool.phase) * 45f).toInt().coerceIn(95, 220)
        canvas.drawCircle(0f, 0f, 1f, fillPaint)
        fillPaint.alpha = 255
        fillPaint.shader = null
        canvas.restore()
      }
    }

    // 2. Subtle shimmering underwater caustic light ribbons (organic wave refraction)
    strokePaint.strokeCap = Paint.Cap.ROUND
    for (r in 0..3) {
      val baseY = height * (0.14f + r * 0.23f)
      val amp = baseDim * 0.032f
      tempPath.reset()
      val steps = 12
      for (s in 0..steps) {
        val t = s.toFloat() / steps
        val x = -width * 0.06f + t * width * 1.12f
        val y =
          baseY +
            sin(t * 5.2f + timeSec * (0.42f + r * 0.08f) + r * 1.5f) * amp +
            cos(t * 8.6f - timeSec * 0.34f + r * 0.8f) * amp * 0.42f
        if (s == 0) tempPath.moveTo(x, y) else tempPath.lineTo(x, y)
      }
      strokePaint.color = Color.argb(13, 186, 242, 234)
      strokePaint.strokeWidth = baseDim * 0.042f
      canvas.drawPath(tempPath, strokePaint)

      strokePaint.color = Color.argb(16, 218, 250, 244)
      strokePaint.strokeWidth = baseDim * 0.011f
      canvas.drawPath(tempPath, strokePaint)
    }
  }

  private fun drawSingleKoi(canvas: Canvas, koi: KoiActor, isShadow: Boolean) {
    val segLen = koi.size * 0.165f
    val shadowShift = if (isShadow) koi.size * (0.28f * koi.depth) else 0f

    spineX[0] = koi.x + shadowShift * 0.72f
    spineY[0] = koi.y + shadowShift * 0.92f
    val backAngle = koi.angle + PI.toFloat()

    for (i in 1 until spineSegCount) {
      val flex = (0.08f + i * 0.048f) * (1f + koi.burstTimer * 0.25f)
      val wave = sin(koi.phase - i * 0.54f) * flex
      val segAngle = backAngle + wave
      spineX[i] = spineX[i - 1] + cos(segAngle) * segLen
      spineY[i] = spineY[i - 1] + sin(segAngle) * segLen
    }

    for (i in 0 until spineSegCount) {
      val tangent =
        if (i == 0) koi.angle
        else atan2(spineY[i - 1] - spineY[i], spineX[i - 1] - spineX[i])
      val perp = tangent + (PI.toFloat() / 2f)
      val halfW = koi.size * koiWidthProfile[i]
      leftX[i] = spineX[i] + cos(perp) * halfW
      leftY[i] = spineY[i] + sin(perp) * halfW
      rightX[i] = spineX[i] - cos(perp) * halfW
      rightY[i] = spineY[i] - sin(perp) * halfW
    }

    // Build smooth body contour path
    bodyPath.reset()
    val headTipX = spineX[0] + cos(koi.angle) * koi.size * 0.17f
    val headTipY = spineY[0] + sin(koi.angle) * koi.size * 0.17f
    bodyPath.moveTo(leftX[0], leftY[0])
    for (i in 1 until spineSegCount - 1) {
      val mx = (leftX[i] + leftX[i + 1]) * 0.5f
      val my = (leftY[i] + leftY[i + 1]) * 0.5f
      bodyPath.quadTo(leftX[i], leftY[i], mx, my)
    }
    bodyPath.lineTo(leftX[spineSegCount - 1], leftY[spineSegCount - 1])
    bodyPath.lineTo(rightX[spineSegCount - 1], rightY[spineSegCount - 1])
    for (i in spineSegCount - 2 downTo 1) {
      val mx = (rightX[i] + rightX[i - 1]) * 0.5f
      val my = (rightY[i] + rightY[i - 1]) * 0.5f
      bodyPath.quadTo(rightX[i], rightY[i], mx, my)
    }
    bodyPath.quadTo(headTipX, headTipY, leftX[0], leftY[0])
    bodyPath.close()

    if (isShadow) {
      // Soft two-pass diffused underwater cast shadow
      drawKoiFinsAndTail(canvas, koi, isShadow = true)
      fillPaint.color = Color.argb(30, 2, 16, 20)
      strokePaint.color = Color.argb(24, 2, 16, 20)
      strokePaint.strokeWidth = koi.size * 0.11f
      canvas.drawPath(bodyPath, strokePaint)
      canvas.drawPath(bodyPath, fillPaint)
      return
    }

    val depthAlpha = (205 + koi.depth * 50f).toInt().coerceIn(185, 255)

    // 1. Translucent flowing pectoral, pelvic & caudal tail fins
    drawKoiFinsAndTail(canvas, koi, isShadow = false)

    // 2. Smooth body base fill
    fillPaint.color =
      Color.argb(depthAlpha, Color.red(koi.baseColor), Color.green(koi.baseColor), Color.blue(koi.baseColor))
    canvas.drawPath(bodyPath, fillPaint)

    // 3. Clipped organic markings, lateral shading & dorsal highlight (NEVER leaks outside outline!)
    canvas.save()
    canvas.clipPath(bodyPath)

    // Soft flank depth shading around rim for plump 3D look
    strokePaint.color = Color.argb(46, 12, 34, 38)
    strokePaint.strokeWidth = koi.size * 0.14f
    canvas.drawPath(bodyPath, strokePaint)

    // Organic curved color patches
    for (patch in koi.patches) {
      val col = if (patch.isSumi) koi.accentColor else koi.primaryColor
      val pAlpha = if (patch.isSumi && koi.patternSeed != 2) 228 else 242
      fillPaint.color = Color.argb(pAlpha, Color.red(col), Color.green(col), Color.blue(col))
      drawOrganicPatch(canvas, koi, patch)
    }

    // Subtle soft dorsal ridge sheen highlight
    tempPath.reset()
    tempPath.moveTo(spineX[0], spineY[0])
    for (i in 1 until spineSegCount - 3) {
      tempPath.lineTo(spineX[i], spineY[i])
    }
    strokePaint.color =
      Color.argb(54, Color.red(koi.dorsalTint), Color.green(koi.dorsalTint), Color.blue(koi.dorsalTint))
    strokePaint.strokeWidth = koi.size * 0.16f
    canvas.drawPath(tempPath, strokePaint)

    // Faint pearlescent dorsal scale glints
    fillPaint.color = Color.argb(38, 255, 252, 245)
    for (i in 2..6) {
      val s = koi.size * 0.036f
      canvas.drawCircle(spineX[i], spineY[i], s, fillPaint)
    }

    canvas.restore()

    // 4. Translucent curving dorsal fin ridge waving gently along the spine
    tempPath.reset()
    tempPath.moveTo(spineX[3], spineY[3])
    for (i in 4..7) {
      val drift = sin(koi.phase - i * 0.65f) * koi.size * 0.075f
      val tan = atan2(spineY[i - 1] - spineY[i], spineX[i - 1] - spineX[i])
      val perp = tan + PI.toFloat() * 0.5f
      tempPath.lineTo(spineX[i] + cos(perp) * drift, spineY[i] + sin(perp) * drift)
    }
    strokePaint.color =
      Color.argb(115, Color.red(koi.finColor), Color.green(koi.finColor), Color.blue(koi.finColor))
    strokePaint.strokeWidth = koi.size * 0.048f
    canvas.drawPath(tempPath, strokePaint)
    strokePaint.color = Color.argb(145, 255, 254, 248)
    strokePaint.strokeWidth = koi.size * 0.018f
    canvas.drawPath(tempPath, strokePaint)

    // 5. Delicate Koi barbels (whiskers) sweeping gently backward
    if (koi.hasBarbelAccent) {
      val perp = koi.angle + PI.toFloat() * 0.5f
      val snoutX = spineX[0] + cos(koi.angle) * koi.size * 0.13f
      val snoutY = spineY[0] + sin(koi.angle) * koi.size * 0.13f
      strokePaint.color =
        Color.argb(175, Color.red(koi.accentColor), Color.green(koi.accentColor), Color.blue(koi.accentColor))
      strokePaint.strokeWidth = (koi.size * 0.016f).coerceAtLeast(1.0f)
      for (side in finSides) {
        val bx = snoutX + cos(perp) * side * koi.size * 0.085f
        val by = snoutY + sin(perp) * side * koi.size * 0.085f
        val cx = bx + cos(koi.angle + side * 0.65f) * koi.size * 0.09f
        val cy = by + sin(koi.angle + side * 0.65f) * koi.size * 0.09f
        val ex = bx + cos(koi.angle + side * 1.18f) * koi.size * 0.14f
        val ey = by + sin(koi.angle + side * 1.18f) * koi.size * 0.14f
        tempPath.reset()
        tempPath.moveTo(bx, by)
        tempPath.quadTo(cx, cy, ex, ey)
        canvas.drawPath(tempPath, strokePaint)
      }
    }

    // 6. Glossy expressive eyes with tiny sunlit catchlight
    val perp = koi.angle + PI.toFloat() * 0.5f
    val eyeOffset = koi.size * 0.165f
    val eyeBaseX = spineX[0] + cos(koi.angle) * koi.size * 0.02f
    val eyeBaseY = spineY[0] + sin(koi.angle) * koi.size * 0.02f
    val eyeR = (koi.size * 0.036f).coerceAtLeast(1.6f)
    for (side in finSides) {
      val ex = eyeBaseX + cos(perp) * side * eyeOffset
      val ey = eyeBaseY + sin(perp) * side * eyeOffset
      fillPaint.color = Color.argb(235, 18, 22, 24)
      canvas.drawCircle(ex, ey, eyeR, fillPaint)
      fillPaint.color = Color.argb(215, 250, 252, 248)
      canvas.drawCircle(ex - eyeR * 0.30f, ey - eyeR * 0.30f, eyeR * 0.36f, fillPaint)
    }
  }

  private fun drawOrganicPatch(canvas: Canvas, koi: KoiActor, patch: KoiPatch) {
    val idxA = patch.segStart.coerceIn(0, spineSegCount - 2)
    val idxB = (patch.segStart + patch.lengthSegs).toInt().coerceIn(idxA + 1, spineSegCount - 1)
    val steps = (idxB - idxA).coerceAtLeast(1)
    clipPath.reset()

    var firstX = 0f
    var firstY = 0f
    for (k in 0..steps) {
      val idx = idxA + k
      val tan = if (idx == 0) koi.angle else atan2(spineY[idx - 1] - spineY[idx], spineX[idx - 1] - spineX[idx])
      val perp = tan + PI.toFloat() * 0.5f
      val w = koi.size * koiWidthProfile[idx] * patch.widthFactor
      val cx = spineX[idx] + cos(perp) * koi.size * koiWidthProfile[idx] * patch.lateralOffset
      val cy = spineY[idx] + sin(perp) * koi.size * koiWidthProfile[idx] * patch.lateralOffset
      val endBulge = if (k == 0 || k == steps) 0.58f else 1.0f
      val px = cx + cos(perp) * w * endBulge
      val py = cy + sin(perp) * w * endBulge
      if (k == 0) {
        firstX = px
        firstY = py
        clipPath.moveTo(px, py)
      } else {
        clipPath.lineTo(px, py)
      }
    }
    for (k in steps downTo 0) {
      val idx = idxA + k
      val tan = if (idx == 0) koi.angle else atan2(spineY[idx - 1] - spineY[idx], spineX[idx - 1] - spineX[idx])
      val perp = tan + PI.toFloat() * 0.5f
      val w = koi.size * koiWidthProfile[idx] * patch.widthFactor
      val cx = spineX[idx] + cos(perp) * koi.size * koiWidthProfile[idx] * patch.lateralOffset
      val cy = spineY[idx] + sin(perp) * koi.size * koiWidthProfile[idx] * patch.lateralOffset
      val endBulge = if (k == 0 || k == steps) 0.58f else 1.0f
      clipPath.lineTo(cx - cos(perp) * w * endBulge, cy - sin(perp) * w * endBulge)
    }
    clipPath.quadTo(firstX, firstY, firstX, firstY)
    clipPath.close()
    canvas.drawPath(clipPath, fillPaint)
  }

  private fun drawKoiFinsAndTail(canvas: Canvas, koi: KoiActor, isShadow: Boolean) {
    val finAlpha = if (isShadow) 26 else 148
    val finRgb = if (isShadow) Color.rgb(2, 16, 20) else koi.finColor
    val finBaseCol = Color.argb(finAlpha, Color.red(finRgb), Color.green(finRgb), Color.blue(finRgb))
    val finRimCol = Color.argb(if (isShadow) 0 else 108, 255, 254, 248)
    val finWave = sin(koi.phase * 0.92f) * 0.22f

    // 1. Wide flowing pectoral fan fins
    val pecX = spineX[2]
    val pecY = spineY[2]
    for (side in finSides) {
      val fa = koi.angle + side * (1.76f + finWave * side)
      val leadX = pecX + cos(fa - side * 0.42f) * koi.size * 0.42f
      val leadY = pecY + sin(fa - side * 0.42f) * koi.size * 0.42f
      val tipX = pecX + cos(fa + side * 0.08f) * koi.size * 0.48f
      val tipY = pecY + sin(fa + side * 0.08f) * koi.size * 0.48f
      val trailX = pecX + cos(fa + side * 0.62f) * koi.size * 0.26f
      val trailY = pecY + sin(fa + side * 0.62f) * koi.size * 0.26f

      tempPath.reset()
      tempPath.moveTo(pecX, pecY)
      tempPath.quadTo(leadX, leadY, tipX, tipY)
      tempPath.quadTo(trailX, trailY, spineX[3], spineY[3])
      tempPath.close()

      fillPaint.color = finBaseCol
      canvas.drawPath(tempPath, fillPaint)
      if (!isShadow) {
        strokePaint.color = finRimCol
        strokePaint.strokeWidth = 1.0f
        canvas.drawLine(pecX, pecY, tipX * 0.88f + pecX * 0.12f, tipY * 0.88f + pecY * 0.12f, strokePaint)
        canvas.drawLine(pecX, pecY, leadX * 0.82f + pecX * 0.18f, leadY * 0.82f + pecY * 0.18f, strokePaint)
      }
    }

    // 2. Smaller pelvic/ventral fins further back
    val pelvX = spineX[5]
    val pelvY = spineY[5]
    for (side in finSides) {
      val fa = koi.angle + side * (2.15f + finWave * side * 0.6f)
      val tipX = pelvX + cos(fa) * koi.size * 0.26f
      val tipY = pelvY + sin(fa) * koi.size * 0.26f
      tempPath.reset()
      tempPath.moveTo(pelvX, pelvY)
      tempPath.quadTo(pelvX + cos(fa - side * 0.35f) * koi.size * 0.22f, pelvY + sin(fa - side * 0.35f) * koi.size * 0.22f, tipX, tipY)
      tempPath.quadTo(pelvX + cos(fa + side * 0.4f) * koi.size * 0.14f, pelvY + sin(fa + side * 0.4f) * koi.size * 0.14f, spineX[6], spineY[6])
      tempPath.close()
      fillPaint.color = Color.argb(if (isShadow) 18 else 112, Color.red(finRgb), Color.green(finRgb), Color.blue(finRgb))
      canvas.drawPath(tempPath, fillPaint)
    }

    // 3. Flowing translucent scalloped fan tail (caudal fin)
    val tailX = spineX[spineSegCount - 1]
    val tailY = spineY[spineSegCount - 1]
    val tailDir =
      atan2(
        spineY[spineSegCount - 1] - spineY[spineSegCount - 4],
        spineX[spineSegCount - 1] - spineX[spineSegCount - 4],
      )
    val sweep = koi.size * 0.50f
    val forkSwing = sin(koi.phase - 3.6f) * 0.18f
    val leftTipX = tailX + cos(tailDir - 0.46f + forkSwing) * sweep
    val leftTipY = tailY + sin(tailDir - 0.46f + forkSwing) * sweep
    val rightTipX = tailX + cos(tailDir + 0.46f + forkSwing) * sweep
    val rightTipY = tailY + sin(tailDir + 0.46f + forkSwing) * sweep
    val notchX = tailX + cos(tailDir + forkSwing * 0.6f) * sweep * 0.56f
    val notchY = tailY + sin(tailDir + forkSwing * 0.6f) * sweep * 0.56f

    tempPath.reset()
    tempPath.moveTo(tailX, tailY)
    tempPath.quadTo(tailX + cos(tailDir - 0.62f + forkSwing) * sweep * 0.68f, tailY + sin(tailDir - 0.62f + forkSwing) * sweep * 0.68f, leftTipX, leftTipY)
    tempPath.quadTo(notchX, notchY, rightTipX, rightTipY)
    tempPath.quadTo(tailX + cos(tailDir + 0.62f + forkSwing) * sweep * 0.68f, tailY + sin(tailDir + 0.62f + forkSwing) * sweep * 0.68f, tailX, tailY)
    tempPath.close()

    fillPaint.color = finBaseCol
    canvas.drawPath(tempPath, fillPaint)
    if (!isShadow) {
      strokePaint.color = Color.argb(96, 255, 254, 248)
      strokePaint.strokeWidth = 0.9f
      canvas.drawLine(tailX, tailY, (leftTipX + notchX) * 0.5f, (leftTipY + notchY) * 0.5f, strokePaint)
      canvas.drawLine(tailX, tailY, notchX, notchY, strokePaint)
      canvas.drawLine(tailX, tailY, (rightTipX + notchX) * 0.5f, (rightTipY + notchY) * 0.5f, strokePaint)
    }
  }

  private fun drawGentleSwimWake(canvas: Canvas, koi: KoiActor, timeSec: Float) {
    val speedRatio = (koi.speed / koi.baseSpeed.coerceAtLeast(1f)).coerceIn(0.8f, 2.0f)
    val cosA = cos(koi.angle)
    val sinA = sin(koi.angle)
    val perpX = -sinA
    val perpY = cosA
    val bowX = koi.x + cosA * koi.size * 0.14f
    val bowY = koi.y + sinA * koi.size * 0.14f

    strokePaint.color = Color.argb((46 * speedRatio.coerceAtMost(1.35f)).toInt().coerceIn(0, 76), 214, 248, 246)
    strokePaint.strokeWidth = (koi.size * 0.022f).coerceAtLeast(1.1f)
    for (side in finSides) {
      tempPath.reset()
      tempPath.moveTo(bowX + perpX * side * koi.size * 0.23f, bowY + perpY * side * koi.size * 0.23f)
      tempPath.quadTo(
        bowX - cosA * koi.size * 0.34f + perpX * side * koi.size * 0.42f,
        bowY - sinA * koi.size * 0.34f + perpY * side * koi.size * 0.42f,
        bowX - cosA * koi.size * 0.90f + perpX * side * koi.size * 0.50f,
        bowY - sinA * koi.size * 0.90f + perpY * side * koi.size * 0.50f,
      )
      canvas.drawPath(tempPath, strokePaint)
    }

    val tailX = koi.x - cosA * koi.size * 1.18f
    val tailY = koi.y - sinA * koi.size * 1.18f
    for (w in 0..1) {
      val back = w * koi.size * 0.44f
      val sway = sin(koi.phase - w * 1.2f + timeSec) * koi.size * (0.08f + w * 0.05f)
      val cx = tailX - cosA * back + perpX * sway
      val cy = tailY - sinA * back + perpY * sway
      val halfW = koi.size * (0.20f + w * 0.13f)
      tempPath.reset()
      tempPath.moveTo(cx - perpX * halfW, cy - perpY * halfW)
      tempPath.quadTo(cx - cosA * koi.size * 0.12f, cy - sinA * koi.size * 0.12f, cx + perpX * halfW, cy + perpY * halfW)
      strokePaint.color = Color.argb((52 - w * 20).coerceAtLeast(14), 216, 248, 244)
      strokePaint.strokeWidth = (koi.size * (0.022f - w * 0.006f)).coerceAtLeast(0.9f)
      canvas.drawPath(tempPath, strokePaint)
    }
  }

  private fun drawCurrentWakeTrail(canvas: Canvas) {
    if (currentWake.size < 2) return
    for (i in 1 until currentWake.size) {
      val prev = currentWake[i - 1]
      val curr = currentWake[i]
      val dx = curr.x - prev.x
      val dy = curr.y - prev.y
      if (dx * dx + dy * dy > 160f * 160f) continue
      val life = (1f - curr.age / curr.maxAge).coerceIn(0f, 1f)
      strokePaint.color = Color.argb((life * 34).toInt(), 162, 238, 234)
      strokePaint.strokeWidth = curr.width * (0.55f + life * 0.6f)
      canvas.drawLine(prev.x, prev.y, curr.x, curr.y, strokePaint)

      strokePaint.color = Color.argb((life * 92).toInt(), 228, 252, 248)
      strokePaint.strokeWidth = (curr.width * 0.22f * life).coerceAtLeast(1.2f)
      canvas.drawLine(prev.x, prev.y, curr.x, curr.y, strokePaint)
    }
  }

  private fun drawFoodPellets(canvas: Canvas, timeSec: Float) {
    for (fp in foodPellets) {
      val fade = ((fp.maxAge - fp.age) / 1.8f).coerceIn(0f, 1f)
      val bob = sin(timeSec * 3.8f + fp.x * 0.04f) * 1.2f
      // Tiny water meniscus halo
      fillPaint.color = Color.argb((fade * 46).toInt(), 255, 224, 152)
      canvas.drawCircle(fp.x, fp.y + bob, fp.radius * 2.2f, fillPaint)
      // Golden pellet core
      fillPaint.color = Color.argb((fade * 238).toInt(), 236, 178, 72)
      canvas.drawCircle(fp.x, fp.y + bob, fp.radius, fillPaint)
      fillPaint.color = Color.argb((fade * 220).toInt(), 255, 238, 192)
      canvas.drawCircle(fp.x - fp.radius * 0.26f, fp.y + bob - fp.radius * 0.26f, fp.radius * 0.36f, fillPaint)
    }
  }

  private fun drawDuckweedAndPetals(canvas: Canvas) {
    // Tiny jade duckweed clusters
    for (dw in duckweeds) {
      fillPaint.color = Color.argb(185, Color.red(dw.color), Color.green(dw.color), Color.blue(dw.color))
      canvas.drawCircle(dw.x, dw.y, dw.radius, fillPaint)
    }

    // Drifting sakura & lotus petals with tiny surface shadows
    for (p in petals) {
      canvas.save()
      canvas.translate(p.x, p.y)
      canvas.rotate(p.angle)

      // Faint contact shadow
      fillPaint.color = Color.argb(34, 4, 20, 22)
      ovalRect.set(-p.size + 2f, -p.size * 0.62f + 3f, p.size + 2f, p.size * 0.62f + 3f)
      canvas.drawOval(ovalRect, fillPaint)

      // Delicate notched petal shape
      tempPath.reset()
      tempPath.moveTo(-p.size * 0.9f, 0f)
      tempPath.cubicTo(-p.size * 0.4f, -p.size * 0.95f, p.size * 0.6f, -p.size * 0.85f, p.size, -p.size * 0.2f)
      tempPath.lineTo(p.size * 0.68f, 0f)
      tempPath.lineTo(p.size, p.size * 0.2f)
      tempPath.cubicTo(p.size * 0.6f, p.size * 0.85f, -p.size * 0.4f, p.size * 0.95f, -p.size * 0.9f, 0f)
      tempPath.close()
      fillPaint.color = Color.argb(218, Color.red(p.color), Color.green(p.color), Color.blue(p.color))
      canvas.drawPath(tempPath, fillPaint)

      fillPaint.color = Color.argb(120, 255, 252, 248)
      canvas.drawCircle(-p.size * 0.24f, -p.size * 0.14f, p.size * 0.28f, fillPaint)
      canvas.restore()
    }
  }

  private fun drawLilyPad(canvas: Canvas, pad: LotusPad, timeSec: Float) {
    val px = pad.x
    val py = pad.y
    val r = pad.radius

    // 1. Build organic undulating notched lily-pad contour in local coords
    canvas.save()
    canvas.translate(px, py)
    canvas.rotate(pad.rotation)

    tempPath.reset()
    val notchHalf = 0.28f
    val steps = 28
    tempPath.moveTo(0f, 0f)
    for (s in 0..steps) {
      val t = s.toFloat() / steps
      val a = notchHalf + t * (2f * PI.toFloat() - notchHalf * 2f)
      val wave = 1f + sin(a * 7f + pad.notchOffset) * 0.035f + cos(a * 4f - pad.notchOffset) * 0.022f
      val vx = cos(a) * r * wave
      val vy = sin(a) * r * wave
      tempPath.lineTo(vx, vy)
    }
    tempPath.close()

    // Soft underwater parallax shadow (down-right light direction)
    canvas.save()
    canvas.translate(r * 0.12f, r * 0.16f)
    fillPaint.color = Color.argb(56, 2, 18, 20)
    canvas.drawPath(tempPath, fillPaint)
    canvas.restore()

    // Subtle warm bronze-crimson rim underneath leaf edge
    strokePaint.color = Color.argb(95, 96, 62, 54)
    strokePaint.strokeWidth = (r * 0.06f).coerceAtLeast(2.0f)
    canvas.drawPath(tempPath, strokePaint)

    // Lush radial-shaded botanical leaf fill strictly clipped inside undulating contour
    canvas.save()
    canvas.clipPath(tempPath)
    if (cachedPadUnitShader != null) {
      canvas.save()
      canvas.scale(r, r)
      fillPaint.alpha = 255
      fillPaint.shader = cachedPadUnitShader
      canvas.drawRect(-1.15f, -1.15f, 1.15f, 1.15f, fillPaint)
      fillPaint.shader = null
      canvas.restore()
    } else {
      fillPaint.color = Color.rgb(42, 118, 78)
      canvas.drawPath(tempPath, fillPaint)
    }

    // Center darker radial dip where stem connects
    fillPaint.color = Color.argb(58, 16, 52, 36)
    canvas.drawCircle(0f, 0f, r * 0.22f, fillPaint)

    // Delicate branching curved veins radiating outward
    strokePaint.color = Color.argb(66, 168, 232, 178)
    strokePaint.strokeWidth = (r * 0.022f).coerceAtLeast(1.1f)
    for (v in 0 until 7) {
      val a = 0.56f + v * ((2f * PI.toFloat() - 1.12f) / 6f)
      val endX = cos(a) * r * 0.84f
      val endY = sin(a) * r * 0.84f
      val ctrlX = cos(a + 0.14f) * r * 0.44f
      val ctrlY = sin(a + 0.14f) * r * 0.44f
      bodyPath.reset()
      bodyPath.moveTo(0f, 0f)
      bodyPath.quadTo(ctrlX, ctrlY, endX, endY)
      canvas.drawPath(bodyPath, strokePaint)
    }

    // Glistening crystal water dew drops resting on the leaf
    for (d in 0 until pad.dewCount) {
      val da = 1.1f + d * 1.9f + pad.dewSeed * 0.4f
      val dd = r * (0.36f + (d % 2) * 0.22f)
      val dx = cos(da) * dd
      val dy = sin(da) * dd
      val dr = (r * (0.045f + (d % 2) * 0.015f)).coerceAtLeast(1.8f)
      fillPaint.color = Color.argb(54, 10, 44, 30)
      canvas.drawCircle(dx + 1.2f, dy + 1.5f, dr, fillPaint)
      fillPaint.color = Color.argb(122, 224, 250, 238)
      canvas.drawCircle(dx, dy, dr, fillPaint)
      fillPaint.color = Color.argb(235, 255, 255, 255)
      canvas.drawCircle(dx - dr * 0.28f, dy - dr * 0.28f, dr * 0.36f, fillPaint)
    }

    canvas.restore()

    // Soft sunlit top-left rim sheen along the leaf perimeter (uses outer save/translate/rotate)
    strokePaint.color = Color.argb(74, 198, 244, 206)
    strokePaint.strokeWidth = 1.3f
    canvas.drawPath(tempPath, strokePaint)
    canvas.restore()

    // 2. Layered watercolor lotus blossom
    if (pad.hasFlower) {
      drawLotusBlossom(
        canvas = canvas,
        fx = px + pad.flowerOffsetX,
        fy = py + pad.flowerOffsetY,
        flowerR = r * 0.48f,
        hue = pad.flowerHue,
        sway = sin(timeSec * 0.85f + pad.driftPhase) * 3.2f,
      )
    }
  }

  private fun drawLotusBlossom(
    canvas: Canvas,
    fx: Float,
    fy: Float,
    flowerR: Float,
    hue: Int,
    sway: Float,
  ) {
    val outerColor: Int
    val midColor: Int
    val innerColor: Int
    when (hue) {
      0 -> {
        // Rose-pink lotus
        outerColor = Color.rgb(228, 126, 158)
        midColor = Color.rgb(246, 174, 198)
        innerColor = Color.rgb(255, 224, 234)
      }
      1 -> {
        // Pearl-ivory lotus
        outerColor = Color.rgb(224, 232, 228)
        midColor = Color.rgb(246, 248, 244)
        innerColor = Color.rgb(255, 254, 250)
      }
      else -> {
        // Warm apricot-peach lotus
        outerColor = Color.rgb(234, 158, 114)
        midColor = Color.rgb(250, 198, 156)
        innerColor = Color.rgb(255, 236, 212)
      }
    }

    canvas.save()
    canvas.translate(fx, fy)
    canvas.rotate(sway)

    // Soft blossom drop shadow resting on the lily pad
    fillPaint.color = Color.argb(62, 10, 38, 28)
    canvas.drawCircle(flowerR * 0.10f, flowerR * 0.14f, flowerR * 0.82f, fillPaint)

    // Ring 1: Outer wide pointed lotus petals
    drawLotusPetalRing(canvas, 8, flowerR * 1.00f, flowerR * 0.34f, 0f, outerColor, 236)
    // Ring 2: Mid staggered cupped petals
    drawLotusPetalRing(canvas, 8, flowerR * 0.80f, flowerR * 0.28f, 22.5f, midColor, 244)
    // Ring 3: Inner luminous petals
    drawLotusPetalRing(canvas, 6, flowerR * 0.56f, flowerR * 0.22f, 12f, innerColor, 250)

    // Golden stamen core + tiny radial anther dots
    fillPaint.color = Color.rgb(218, 162, 42)
    canvas.drawCircle(0f, 0f, flowerR * 0.20f, fillPaint)
    fillPaint.color = Color.rgb(252, 218, 96)
    canvas.drawCircle(0f, 0f, flowerR * 0.13f, fillPaint)
    fillPaint.color = Color.rgb(255, 244, 178)
    for (s in 0 until 8) {
      val a = (s.toFloat() / 8f) * (2f * PI.toFloat())
      canvas.drawCircle(cos(a) * flowerR * 0.22f, sin(a) * flowerR * 0.22f, flowerR * 0.036f, fillPaint)
    }

    canvas.restore()
  }

  private fun drawLotusPetalRing(
    canvas: Canvas,
    count: Int,
    length: Float,
    halfWidth: Float,
    angleOffsetDeg: Float,
    color: Int,
    alpha: Int,
  ) {
    val step = 360f / count
    fillPaint.color = Color.argb(alpha, Color.red(color), Color.green(color), Color.blue(color))
    strokePaint.color = Color.argb(60, 255, 252, 248)
    strokePaint.strokeWidth = 0.85f
    for (p in 0 until count) {
      canvas.save()
      canvas.rotate(angleOffsetDeg + p * step)
      bodyPath.reset()
      bodyPath.moveTo(0f, 0f)
      bodyPath.cubicTo(-halfWidth, -length * 0.36f, -halfWidth * 0.72f, -length * 0.80f, 0f, -length)
      bodyPath.cubicTo(halfWidth * 0.72f, -length * 0.80f, halfWidth, -length * 0.36f, 0f, 0f)
      bodyPath.close()
      canvas.drawPath(bodyPath, fillPaint)
      canvas.drawPath(bodyPath, strokePaint)
      canvas.restore()
    }
  }

  private fun drawSplashDroplets(canvas: Canvas) {
    for (drop in splashDrops) {
      val p = (drop.age / drop.maxAge).coerceIn(0f, 1f)
      val alpha = ((1f - p * p) * 215).toInt().coerceIn(0, 225)
      val r = drop.radius * (1f - p * 0.45f)
      fillPaint.color = Color.argb((alpha * 0.45f).toInt(), 188, 244, 246)
      canvas.drawCircle(drop.x, drop.y, r * 1.9f, fillPaint)
      fillPaint.color = Color.argb(alpha, 232, 252, 254)
      canvas.drawCircle(drop.x, drop.y, r, fillPaint)
      fillPaint.color = Color.argb(alpha, 255, 255, 255)
      canvas.drawCircle(drop.x - r * 0.25f, drop.y - r * 0.28f, r * 0.38f, fillPaint)
    }
  }

  private fun lerpAngle(current: Float, target: Float, t: Float): Float {
    var diff = (target - current) % (2f * PI.toFloat())
    if (diff > PI.toFloat()) diff -= 2f * PI.toFloat()
    if (diff < -PI.toFloat()) diff += 2f * PI.toFloat()
    return current + diff * t
  }
}
