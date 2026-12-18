package com.example.engine

internal data class WaterRipple(
  var x: Float,
  var y: Float,
  var radius: Float,
  var maxRadius: Float,
  var alpha: Float,
  var speed: Float,
  var strokeWidth: Float = 3f,
  var isRainRipple: Boolean = false,
)

internal data class RainDrop(
  var x: Float,
  var y: Float,
  var length: Float,
  var speed: Float,
  var alpha: Float,
  var thickness: Float,
)

internal data class RainSplash(
  var x: Float,
  var y: Float,
  var vx: Float,
  var vy: Float,
  var life: Float,
  var maxLife: Float,
  var radius: Float,
)

internal data class AmbientParticle(
  var x: Float,
  var y: Float,
  var vx: Float,
  var vy: Float,
  var radius: Float,
  var baseAlpha: Float,
  var phase: Float,
  var hueSlot: Int,
)

internal data class KoiFish(
  var x: Float,
  var y: Float,
  var angle: Float,
  var targetAngle: Float,
  var speed: Float,
  var baseSpeed: Float,
  var size: Float,
  var phase: Float,
  var primaryColor: Int,
  var secondaryColor: Int,
  var patternSeed: Int,
  var burstTimer: Float = 0f,
)

internal data class LilyPad(
  var x: Float,
  var y: Float,
  var radius: Float,
  var rotation: Float,
  var driftPhase: Float,
  var hasFlower: Boolean,
  var flowerHue: Int,
)

internal data class SkyCreature(
  var x: Float,
  var y: Float,
  var vx: Float,
  var vy: Float,
  var size: Float,
  var wingPhase: Float,
  var wingSpeed: Float,
  var isButterfly: Boolean,
  var colorIndex: Int,
  var scatterTimer: Float = 0f,
)

internal data class WalkerPerson(
  var x: Float,
  var yRatio: Float,
  var zDepth: Float, // 0.85 (near) .. 1.45 (far)
  var direction: Float, // +1 right, -1 left
  var speed: Float,
  var walkPhase: Float,
  var scale: Float,
  var umbrellaColor: Int,
  var coatColor: Int,
  var scarfColor: Int,
  var styleVariant: Int,
)

internal data class TouchWeatherCallout(
  var x: Float,
  var y: Float,
  var age: Float,
  var duration: Float = 2.7f,
)
