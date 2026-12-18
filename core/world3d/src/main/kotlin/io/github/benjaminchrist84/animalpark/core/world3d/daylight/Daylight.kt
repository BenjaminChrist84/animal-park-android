package io.github.benjaminchrist84.animalpark.core.world3d.daylight

import io.github.benjaminchrist84.animalpark.core.world3d.math.Vec3
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.Month
import java.time.ZoneId
import java.time.ZoneOffset
import kotlin.math.PI
import kotlin.math.asin
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.tan

/*
 * Day and night on the island (web `daylight.js`): maps a moment in time to the sun, the moon and the colours of the
 * light. Pure functions, so they can be tested.
 *
 * The sun follows an approximate solar formula (NOAA) for a fixed latitude, so sunrise and sunset shift with the
 * seasons. No location is asked for: the longitude defaults to the meridian of the device's standard time zone.
 * Colours are sRGB hex numbers like 0xffa06a.
 */

private const val DEG = PI / 180
private const val DAY_MS = 86_400_000.0

/** Between southern Sweden and northern Germany. */
const val DEFAULT_LATITUDE = 57.0

private const val SYNODIC_MONTH = 29.530588853

/** A known new moon: 2000-01-06 18:14 UTC. */
private val KNOWN_NEW_MOON = LocalDateTime.of(2000, 1, 6, 18, 14).toInstant(ZoneOffset.UTC).toEpochMilli()

fun smoothstep(edge0: Double, edge1: Double, x: Double): Double {
    val t = min(1.0, max(0.0, (x - edge0) / (edge1 - edge0)))
    return t * t * (3 - 2 * t)
}

/** Longitude (degrees east) of the time zone [zone]'s standard time, without summer time, in the year of [instant]. */
fun standardMeridian(instant: Instant, zone: ZoneId = ZoneId.systemDefault()): Double {
    val year = instant.atZone(zone).year
    val rules = zone.rules
    // Like the web: the smaller of the offsets on 1 January and 1 July (the larger one is summer time).
    val january = rules.getOffset(LocalDate.of(year, Month.JANUARY, 1).atStartOfDay()).totalSeconds
    val july = rules.getOffset(LocalDate.of(year, Month.JULY, 1).atStartOfDay()).totalSeconds
    return min(january, july) / 60.0 / 4.0
}

/** Elevation and azimuth (degrees; azimuth from north, clockwise) of a body in the sky. */
data class SkyPosition(val elevation: Double, val azimuth: Double)

/** The position of a body with [declination] and [hourAngle] (radians) seen from [latitude] (degrees). */
private fun horizontal(latitude: Double, declination: Double, hourAngle: Double): SkyPosition {
    val lat = latitude * DEG
    val sinElevation = sin(lat) * sin(declination) + cos(lat) * cos(declination) * cos(hourAngle)
    val elevation = asin(max(-1.0, min(1.0, sinElevation)))
    val fromSouth = atan2(sin(hourAngle), cos(hourAngle) * sin(lat) - tan(declination) * cos(lat))
    val azimuth = (fromSouth / DEG + 180 + 360) % 360
    return SkyPosition(elevation / DEG, azimuth)
}

/** Sun declination and hour angle (radians, 0 at solar noon). */
data class SunAngles(val declination: Double, val hourAngle: Double)

fun sunAngles(instant: Instant, longitude: Double): SunAngles {
    val utc = instant.atZone(ZoneOffset.UTC)
    val start = LocalDate.of(utc.year, Month.JANUARY, 1).atStartOfDay().toInstant(ZoneOffset.UTC).toEpochMilli()
    val days = (instant.toEpochMilli() - start) / DAY_MS
    val gamma = (2 * PI / 365) * (days - 0.5)
    val equationOfTime = 229.18 * (
        0.000075 + 0.001868 * cos(gamma) - 0.032077 * sin(gamma) - 0.014615 * cos(2 * gamma) - 0.040849 * sin(2 * gamma)
        )
    val declination = 0.006918 - 0.399912 * cos(gamma) + 0.070257 * sin(gamma) - 0.006758 * cos(2 * gamma) +
        0.000907 * sin(2 * gamma) - 0.002697 * cos(3 * gamma) + 0.00148 * sin(3 * gamma)
    // Whole seconds, like `getUTCSeconds`.
    val utcMinutes = utc.hour * 60 + utc.minute + utc.second / 60.0
    val solarMinutes = utcMinutes + equationOfTime + 4 * longitude
    val hourAngle = (solarMinutes / 4 - 180) * DEG
    return SunAngles(declination, hourAngle)
}

/** Moon phase 0..1: 0 new moon, 0.25 first quarter, 0.5 full moon, 0.75 last quarter. */
fun moonPhase(instant: Instant): Double {
    val lunations = (instant.toEpochMilli() - KNOWN_NEW_MOON) / DAY_MS / SYNODIC_MONTH
    return lunations - floor(lunations)
}

// --- Colours ---------------------------------------------------------------------------------------------------

private fun lerpHex(a: Int, b: Int, t: Double): Int {
    fun channel(shift: Int): Int {
        val from = (a shr shift) and 0xff
        val to = (b shr shift) and 0xff
        // JavaScript's Math.round rounds halves up.
        return floor(from + (to - from) * t + 0.5).toInt() shl shift
    }
    return channel(16) or channel(8) or channel(0)
}

/** Interpolates a value along keyframes (sun elevation to value). */
private fun <T> along(keys: List<Pair<Double, T>>, elevation: Double, lerp: (T, T, Double) -> T): T {
    if (elevation <= keys[0].first) return keys[0].second
    for (i in 1 until keys.size) {
        val (e1, v1) = keys[i]
        if (elevation <= e1) {
            val (e0, v0) = keys[i - 1]
            return lerp(v0, v1, (elevation - e0) / (e1 - e0))
        }
    }
    return keys.last().second
}

private fun numberAlong(keys: List<Pair<Double, Double>>, elevation: Double) = along(keys, elevation) { a, b, t -> a + (b - a) * t }

private fun colorAlong(keys: List<Pair<Double, Int>>, elevation: Double) = along(keys, elevation, ::lerpHex)

// Keyframes over the sun elevation in degrees. The night stays readable for children.
private val SKY_ZENITH = listOf(-16.0 to 0x0b1636, -8.0 to 0x1a2a5e, -3.0 to 0x33468c, 0.0 to 0x4a6cb5, 5.0 to 0x5a98dc, 12.0 to 0x5bb8f5)
private val SKY_HORIZON = listOf(-16.0 to 0x1a2a55, -8.0 to 0x3a3f7c, -3.0 to 0xd9816f, 0.0 to 0xffa06a, 5.0 to 0xffd0a0, 12.0 to 0xd4efff)
private val SUN_COLOR = listOf(0.0 to 0xff8040, 5.0 to 0xffb870, 14.0 to 0xfff0d6)
private val SUN_INTENSITY = listOf(-3.0 to 0.0, 1.0 to 0.7, 8.0 to 1.7, 20.0 to 2.3)
private val HEMI_SKY = listOf(-16.0 to 0x5a6fb0, -6.0 to 0x7078b8, 0.0 to 0xffc0a0, 10.0 to 0xe4f4ff)
private val HEMI_GROUND = listOf(-16.0 to 0x223448, -2.0 to 0x5a6a58, 10.0 to 0x8fae6a)
private val HEMI_INTENSITY = listOf(-16.0 to 0.85, -6.0 to 0.9, 0.0 to 1.15, 10.0 to 1.5)
private val CLOUD_GLOW = listOf(-16.0 to 0x141d3c, -6.0 to 0x4a4a80, -2.0 to 0xe08a8a, 2.0 to 0xffa47a, 7.0 to 0xffdcc0, 14.0 to 0xdde8f0)
private const val MOON_COLOR = 0xa9c2ff

/** The web's day values, the ones the island shows at full daylight. */
object DaylightKeys {
    val SUN_COLOR_DAY = SUN_COLOR.last().second
    val SUN_INTENSITY_DAY = SUN_INTENSITY.last().second
    val HEMI_SKY_DAY = HEMI_SKY.last().second
    val HEMI_GROUND_DAY = HEMI_GROUND.last().second
    val HEMI_INTENSITY_DAY = HEMI_INTENSITY.last().second
}

/** The time of day, named by the sun's elevation (the web's `phase` strings). */
enum class DayPhase { NIGHT, DAWN, DUSK, GOLDEN, DAY }

private fun phaseName(elevation: Double, morning: Boolean): DayPhase = when {
    elevation < -8 -> DayPhase.NIGHT
    elevation < 0 -> if (morning) DayPhase.DAWN else DayPhase.DUSK
    elevation < 8 -> DayPhase.GOLDEN
    else -> DayPhase.DAY
}

/** Everything the island needs to know about the light at a moment (web `computeDaylight`'s result). */
data class Daylight(
    val sunElevation: Double,
    val sunAzimuth: Double,
    val moonElevation: Double,
    val moonAzimuth: Double,
    val moonPhase: Double,
    val moonIllumination: Double,
    val phase: DayPhase,
    /** 0 = lamps off, 1 = all lamps on. They switch on around sunset. */
    val lightsOn: Double,
    val stars: Double,
    /** Warm glow of the sky around the sun at sunrise and sunset. */
    val sunGlow: Double,
    val sunVisible: Double,
    val skyZenith: Int,
    val skyHorizon: Int,
    val sunColor: Int,
    val sunIntensity: Double,
    val moonColor: Int,
    val moonIntensity: Double,
    val hemisphereSky: Int,
    val hemisphereGround: Int,
    val hemisphereIntensity: Double,
    val cloudGlow: Int,
)

/**
 * Everything the island needs to know about the light at [instant], seen from [latitude] and [longitude] (degrees;
 * by default the meridian of the device's standard time zone).
 */
fun computeDaylight(instant: Instant, latitude: Double = DEFAULT_LATITUDE, longitude: Double = standardMeridian(instant)): Daylight {
    val (declination, hourAngle) = sunAngles(instant, longitude)
    val sun = horizontal(latitude, declination, hourAngle)
    val elevation = sun.elevation

    // The moon trails the sun by its phase: new moon rises with the sun, full moon rises at sunset. Its declination
    // mirrors the sun's at full moon.
    val phase = moonPhase(instant)
    val moonDeclination = declination * cos(2 * PI * phase)
    val moon = horizontal(latitude, moonDeclination, hourAngle - 2 * PI * phase)
    val moonIllumination = (1 - cos(2 * PI * phase)) / 2

    val darkness = 1 - smoothstep(-8.0, -3.0, elevation)
    val moonUp = smoothstep(-2.0, 8.0, moon.elevation)

    return Daylight(
        sunElevation = elevation,
        sunAzimuth = sun.azimuth,
        moonElevation = moon.elevation,
        moonAzimuth = moon.azimuth,
        moonPhase = phase,
        moonIllumination = moonIllumination,
        phase = phaseName(elevation, sin(hourAngle) < 0),
        lightsOn = 1 - smoothstep(-4.0, 3.0, elevation),
        stars = 1 - smoothstep(-11.0, -3.0, elevation),
        sunGlow = smoothstep(-8.0, -1.0, elevation) * (1 - smoothstep(5.0, 16.0, elevation)),
        sunVisible = smoothstep(-2.0, 1.0, elevation),
        skyZenith = colorAlong(SKY_ZENITH, elevation),
        skyHorizon = colorAlong(SKY_HORIZON, elevation),
        sunColor = colorAlong(SUN_COLOR, elevation),
        sunIntensity = numberAlong(SUN_INTENSITY, elevation),
        moonColor = MOON_COLOR,
        moonIntensity = 0.75 * darkness * moonUp * (0.4 + 0.6 * moonIllumination),
        hemisphereSky = colorAlong(HEMI_SKY, elevation),
        hemisphereGround = colorAlong(HEMI_GROUND, elevation),
        hemisphereIntensity = numberAlong(HEMI_INTENSITY, elevation),
        cloudGlow = colorAlong(CLOUD_GLOW, elevation),
    )
}

/** Direction (unit vector) towards a body in world space: north is −z, east is +x, up is +y. */
fun directionOf(elevation: Double, azimuth: Double): Vec3 {
    val e = elevation * DEG
    val a = azimuth * DEG
    return Vec3(cos(e) * sin(a), sin(e), -cos(e) * cos(a))
}
