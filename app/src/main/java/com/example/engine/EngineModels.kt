package com.example.engine

internal data class WaterRipple(
  var x: Float,
  var y: Float,
  var radius: Float,
  var maxRadius: Float,
  var alpha: Float,
  var speed: Float,
  var strokeWidth: Float = 3f,
  var isFootstepRipple: Boolean = false,
  var isSwimWake: Boolean = false,
)

internal data class SwipeTrailPoint(
  var x: Float,
  var y: Float,
  var age: Float,
  var maxAge: Float,
  var width: Float,
  var hueSlot: Int,
)

internal data class TouchBurstSpark(
  var x: Float,
  var y: Float,
  var vx: Float,
  var vy: Float,
  var radius: Float,
  var age: Float,
  var maxAge: Float,
  var hueSlot: Int,
)

internal data class FloatingLantern(
  var x: Float,
  var y: Float,
  var vx: Float,
  var vy: Float,
  var radius: Float,
  var age: Float,
  var maxAge: Float,
  var swayPhase: Float,
  var hueSlot: Int,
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
  var wakeTimer: Float = 0f,
)

internal data class PondPebble(
  var x: Float,
  var y: Float,
  var rx: Float,
  var ry: Float,
  var rotation: Float,
  var shade: Int,
)

internal data class PondBubble(
  var x: Float,
  var y: Float,
  var radius: Float,
  var vy: Float,
  var life: Float,
  var maxLife: Float,
  var wobblePhase: Float,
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
  var zDepth: Float,
  var size: Float,
  var wingPhase: Float,
  var wingSpeed: Float,
  var isButterfly: Boolean,
  var colorIndex: Int,
  var scatterTimer: Float = 0f,
  var trailTimer: Float = 0f,
)

internal data class SkySparkle(
  var x: Float,
  var y: Float,
  var vx: Float,
  var vy: Float,
  var radius: Float,
  var life: Float,
  var maxLife: Float,
  var color: Int,
)

internal data class WalkerPerson(
  var x: Float,
  var yRatio: Float,
  var zDepth: Float, // 0.85 (near) .. 1.45 (far)
  var direction: Float, // +1 right, -1 left
  var speed: Float,
  var walkPhase: Float,
  var scale: Float,
  var lanternColor: Int,
  var coatColor: Int,
  var scarfColor: Int,
  var styleVariant: Int,
  var lastStepIndex: Int = 0,
)
