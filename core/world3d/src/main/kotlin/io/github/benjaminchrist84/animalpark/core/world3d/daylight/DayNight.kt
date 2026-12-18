package io.github.benjaminchrist84.animalpark.core.world3d.daylight

import io.github.benjaminchrist84.animalpark.core.world3d.math.Vec3
import kotlin.math.exp
import kotlin.math.pow

/** A colour in linear RGB (three.js `Color`, which converts sRGB hex values to linear). */
data class LinearColor(val r: Double, val g: Double, val b: Double) {
    fun lerp(to: LinearColor, t: Double) = LinearColor(r + (to.r - r) * t, g + (to.g - g) * t, b + (to.b - b) * t)

    operator fun times(s: Double) = LinearColor(r * s, g * s, b * s)

    companion object {
        fun ofSrgb(hex: Int) = LinearColor(linear((hex shr 16) and 0xff), linear((hex shr 8) and 0xff), linear(hex and 0xff))

        private fun linear(channel: Int): Double {
            val c = channel / 255.0
            return if (c <= 0.04045) c / 12.92 else ((c + 0.055) / 1.055).pow(2.4)
        }
    }
}

/** The blended light the island shows right now (web `daynight.js` state). */
data class DaylightState(
    val phase: DayPhase,
    val moonPhase: Double,
    val sunElevation: Double,
    val skyZenith: LinearColor,
    val skyHorizon: LinearColor,
    val sunColor: LinearColor,
    val moonColor: LinearColor,
    val hemisphereSky: LinearColor,
    val hemisphereGround: LinearColor,
    val cloudGlow: LinearColor,
    val sunIntensity: Double,
    val moonIntensity: Double,
    val hemisphereIntensity: Double,
    val lightsOn: Double,
    val stars: Double,
    val sunGlow: Double,
    val sunVisible: Double,
    /** Towards the sun and the moon (unit vectors). */
    val sunDirection: Vec3,
    val moonDirection: Vec3,
) {
    /** Moves every blended value [k] (0..1) of the way to [target]; phase, moon phase and elevation jump. */
    fun towards(target: DaylightState, k: Double) = DaylightState(
        phase = target.phase,
        moonPhase = target.moonPhase,
        sunElevation = target.sunElevation,
        skyZenith = skyZenith.lerp(target.skyZenith, k),
        skyHorizon = skyHorizon.lerp(target.skyHorizon, k),
        sunColor = sunColor.lerp(target.sunColor, k),
        moonColor = moonColor.lerp(target.moonColor, k),
        hemisphereSky = hemisphereSky.lerp(target.hemisphereSky, k),
        hemisphereGround = hemisphereGround.lerp(target.hemisphereGround, k),
        cloudGlow = cloudGlow.lerp(target.cloudGlow, k),
        sunIntensity = sunIntensity + (target.sunIntensity - sunIntensity) * k,
        moonIntensity = moonIntensity + (target.moonIntensity - moonIntensity) * k,
        hemisphereIntensity = hemisphereIntensity + (target.hemisphereIntensity - hemisphereIntensity) * k,
        lightsOn = lightsOn + (target.lightsOn - lightsOn) * k,
        stars = stars + (target.stars - stars) * k,
        sunGlow = sunGlow + (target.sunGlow - sunGlow) * k,
        sunVisible = sunVisible + (target.sunVisible - sunVisible) * k,
        sunDirection = (sunDirection + (target.sunDirection - sunDirection) * k).normalized(),
        moonDirection = (moonDirection + (target.moonDirection - moonDirection) * k).normalized(),
    )

    companion object {
        fun of(daylight: Daylight) = DaylightState(
            phase = daylight.phase,
            moonPhase = daylight.moonPhase,
            sunElevation = daylight.sunElevation,
            skyZenith = LinearColor.ofSrgb(daylight.skyZenith),
            skyHorizon = LinearColor.ofSrgb(daylight.skyHorizon),
            sunColor = LinearColor.ofSrgb(daylight.sunColor),
            moonColor = LinearColor.ofSrgb(daylight.moonColor),
            hemisphereSky = LinearColor.ofSrgb(daylight.hemisphereSky),
            hemisphereGround = LinearColor.ofSrgb(daylight.hemisphereGround),
            cloudGlow = LinearColor.ofSrgb(daylight.cloudGlow),
            sunIntensity = daylight.sunIntensity,
            moonIntensity = daylight.moonIntensity,
            hemisphereIntensity = daylight.hemisphereIntensity,
            lightsOn = daylight.lightsOn,
            stars = daylight.stars,
            sunGlow = daylight.sunGlow,
            sunVisible = daylight.sunVisible,
            sunDirection = directionOf(daylight.sunElevation, daylight.sunAzimuth),
            moonDirection = directionOf(daylight.moonElevation, daylight.moonAzimuth),
        )
    }
}

/**
 * Follows the [clock] (web `createDayNight`): evaluates the daylight now and then and blends the scene smoothly
 * towards it, so changes never jump. [daylightAt] computes the daylight of a moment (the device's time zone by
 * default).
 */
class DayNight(val clock: IslandClock, private val daylightAt: (IslandClock) -> Daylight = ::daylightNow) {
    // With a sped-up debug clock the light has to follow quickly.
    private val interval = if (clock.speed > 1) 0.1 else EVALUATION_INTERVAL
    private var target = DaylightState.of(daylightAt(clock))
    private var sinceEvaluation = 0.0

    /** The blended state the scene shows right now. */
    var state: DaylightState = target
        private set

    private fun evaluate() {
        target = DaylightState.of(daylightAt(clock))
        sinceEvaluation = 0.0
    }

    fun update(dt: Double) {
        sinceEvaluation += dt
        if (sinceEvaluation >= interval) evaluate()
        val k = if (clock.speed > 1) 1.0 else 1 - exp(-dt / BLEND_TIME)
        state = state.towards(target, k)
    }

    /** Jumps straight to the current time, for example after a pause. */
    fun snap() {
        evaluate()
        state = target
    }

    companion object {
        /** How quickly the scene follows a new evaluation (seconds). */
        const val BLEND_TIME = 1.5

        /** How often the clock is read at normal speed (seconds). */
        const val EVALUATION_INTERVAL = 30.0

        /** The daylight at [clock]'s time, seen from the meridian of the clock's time zone. */
        fun daylightNow(clock: IslandClock): Daylight {
            val now = clock.now()
            val instant = now.toInstant()
            return computeDaylight(instant, longitude = standardMeridian(instant, now.zone))
        }
    }
}
