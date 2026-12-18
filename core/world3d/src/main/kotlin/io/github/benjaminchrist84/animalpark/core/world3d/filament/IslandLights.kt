package io.github.benjaminchrist84.animalpark.core.world3d.filament

import com.google.android.filament.Colors
import com.google.android.filament.Engine
import com.google.android.filament.EntityManager
import com.google.android.filament.IndirectLight
import com.google.android.filament.LightManager
import com.google.android.filament.MaterialInstance
import com.google.android.filament.Renderer
import com.google.android.filament.Scene
import com.google.android.filament.View
import io.github.benjaminchrist84.animalpark.core.model.Animal
import io.github.benjaminchrist84.animalpark.core.world3d.GroundPoint
import io.github.benjaminchrist84.animalpark.core.world3d.IslandLayout
import io.github.benjaminchrist84.animalpark.core.world3d.daylight.DaylightKeys
import io.github.benjaminchrist84.animalpark.core.world3d.daylight.DaylightState
import io.github.benjaminchrist84.animalpark.core.world3d.daylight.LinearColor
import io.github.benjaminchrist84.animalpark.core.world3d.daylight.StandLight
import io.github.benjaminchrist84.animalpark.core.world3d.math.Vec3
import io.github.benjaminchrist84.animalpark.core.world3d.math.Yaw
import io.github.benjaminchrist84.animalpark.core.world3d.math.plus
import io.github.benjaminchrist84.animalpark.core.world3d.mesh.Glow
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * The island's light by day and night (web `environment.js` `createLights` / `applyDaylightToLights`, `lamps.js`,
 * `island.js` `setLightsOn`): one sun light for the sun or the moon, the ambient light from sky and ground, two warm
 * point lights for the evening (one over the fountain, one at the stand the avatar is near) and the glow of lamp
 * glass, fairy lights, roofs and the rooster's clock.
 *
 * The island was tuned by day before it had a night, so the colours here are the Android day colours scaled by how
 * the web's colours differ from its own day colours, and the intensities by how the web's differ from its day ones.
 */
internal class IslandLights(
    private val engine: Engine,
    private val scene: Scene,
    private val renderer: Renderer,
    private val view: View,
    private val sun: Int,
) {
    private val plazaLamp = pointLight(Vec3(0.0, 3.6, 0.0))
    private val standLamp = pointLight(Vec3(0.0, 2.6, 0.0))
    private val standLight = StandLight(IslandLayout.stands.associate { it.animal to it.visitPoint })
    private val lampPositions: Map<Animal, Vec3> = IslandLayout.stands.associate { stand ->
        val p = stand.position + Yaw.rotate(0.0, STAND_LAMP_Z, stand.rotationY)
        stand.animal to Vec3(p.x, STAND_LAMP_HEIGHT, p.z)
    }
    private var standLampAt: Animal? = null

    private var glowing: List<Pair<MaterialInstance, LinearColor>> = emptyList()
    private var shownGlow = -1.0
    private var ambient: IndirectLight? = null
    private var ambientColors: Pair<LinearColor, LinearColor>? = null
    private var shownSky: LinearColor? = null

    init {
        // The point lights stay in the scene by day with intensity 0, so the shaders are never rebuilt when they
        // switch on (like the web; in Filament, punctual lights select a shader variant of their own).
        scene.addEntity(plazaLamp)
        scene.addEntity(standLamp)
    }

    /** Adds or removes the two point lights (for the warm-up frames, which compile the shaders of both cases). */
    fun setLampsInScene(inScene: Boolean) {
        for (lamp in listOf(plazaLamp, standLamp)) {
            if (inScene) scene.addEntity(lamp) else scene.remove(lamp)
        }
    }

    /** The materials of the island that glow in the evening (see [Glow]). */
    fun findGlowing(materials: Array<MaterialInstance>) {
        glowing = materials.mapNotNull { material ->
            val name = material.name ?: return@mapNotNull null
            if (!material.material.hasParameter(EMISSIVE)) return@mapNotNull null
            val color = when {
                name == Glow.LIT_PICTURES -> CLOCK_GLOW
                name.startsWith(Glow.LAMP_PREFIX) -> LAMP_GLOW
                name.startsWith(Glow.BULB_PREFIX) -> srgb(name.removePrefix(Glow.BULB_PREFIX)) * BULB_GLOW
                name.startsWith(Glow.AWNING_PREFIX) ->
                    srgb(name.removePrefix(Glow.AWNING_PREFIX)).lerp(AWNING_GLOW, AWNING_WARMTH) * AWNING_STRENGTH
                else -> return@mapNotNull null
            }
            material to color
        }
        shownGlow = -1.0
    }

    /** Shows [state] (see `DayNight`); [avatar] is where the avatar is, [dt] the time since the last frame. */
    fun apply(state: DaylightState, avatar: GroundPoint, dt: Double) {
        applySunAndMoon(state)
        applyAmbient(state)
        applyLamps(state.lightsOn, avatar, dt)
        applyGlow(state.lightsOn)
        val sky = state.skyHorizon
        if (sky == shownSky) return
        shownSky = sky
        renderer.clearOptions = renderer.clearOptions.apply {
            clearColor = doubleArrayOf(sky.r, sky.g, sky.b, 1.0)
        }
        // The far sea fades into the colour of the horizon, like the web's fog (50 to 125 units).
        fog.color = floatArrayOf(sky.r.toFloat(), sky.g.toFloat(), sky.b.toFloat())
        view.fogOptions = fog
    }

    private val fog = View.FogOptions().apply {
        enabled = true
        distance = FOG_START
        density = FOG_DENSITY
        heightFalloff = 0f
        maximumOpacity = 1f
        inScatteringSize = -1f
    }

    /** By day the sun lights the island, at night the moon does. */
    private fun applySunAndMoon(state: DaylightState) {
        val bySun = state.sunIntensity >= state.moonIntensity
        var direction = if (bySun) state.sunDirection else state.moonDirection
        // A lower light would stretch the shadows across the whole island.
        if (direction.y < MIN_SHADOW_ELEVATION) {
            val flat = hypot(direction.x, direction.z).takeIf { it > 0 } ?: 1.0
            val scale = sqrt(1 - MIN_SHADOW_ELEVATION * MIN_SHADOW_ELEVATION) / flat
            direction = Vec3(direction.x * scale, MIN_SHADOW_ELEVATION, direction.z * scale)
        }
        val lm = engine.lightManager
        val light = lm.getInstance(sun)
        lm.setDirection(light, -direction.x.toFloat(), -direction.y.toFloat(), -direction.z.toFloat())
        val color = if (bySun) relative(SUN_DAY, state.sunColor, WEB_SUN_DAY) else state.moonColor
        lm.setColor(light, color.r.toFloat(), color.g.toFloat(), color.b.toFloat())
        val intensity = if (bySun) state.sunIntensity else state.moonIntensity
        lm.setIntensity(light, (SUN_LUX * intensity / DaylightKeys.SUN_INTENSITY_DAY).toFloat())
    }

    /** The web's hemisphere light as two spherical-harmonics bands; rebuilt only when its colours really change. */
    private fun applyAmbient(state: DaylightState) {
        val sky = relative(AMBIENT_SKY_DAY, state.hemisphereSky, WEB_HEMI_SKY_DAY)
        val ground = relative(AMBIENT_GROUND_DAY, state.hemisphereGround, WEB_HEMI_GROUND_DAY)
        val intensity = (AMBIENT_LUX * state.hemisphereIntensity / DaylightKeys.HEMI_INTENSITY_DAY).toFloat()
        val shown = ambient
        val last = ambientColors
        if (shown != null && last != null && close(last.first, sky) && close(last.second, ground)) {
            shown.intensity = intensity
            return
        }
        val light = IndirectLight.Builder().irradiance(2, harmonics(sky, ground)).intensity(intensity).build(engine)
        scene.indirectLight = light
        shown?.let(engine::destroyIndirectLight)
        ambient = light
        ambientColors = sky to ground
    }

    private fun applyLamps(lightsOn: Double, avatar: GroundPoint, dt: Double) {
        standLight.update(avatar, dt)
        val lm = engine.lightManager
        standLight.current?.takeIf { it != standLampAt }?.let { animal ->
            standLampAt = animal
            val p = lampPositions.getValue(animal)
            lm.setPosition(lm.getInstance(standLamp), p.x.toFloat(), p.y.toFloat(), p.z.toFloat())
        }
        lm.setIntensityCandela(lm.getInstance(plazaLamp), (lightsOn * LAMP_CANDELA).toFloat())
        lm.setIntensityCandela(lm.getInstance(standLamp), (lightsOn * LAMP_CANDELA * standLight.weight).toFloat())
    }

    /** Lamp glass, fairy lights, roofs and the rooster's clock glow with [amount] (0..1) of the evening lights. */
    private fun applyGlow(amount: Double) {
        if (abs(amount - shownGlow) < GLOW_STEP && !(amount == 0.0 && shownGlow != 0.0)) return
        shownGlow = amount
        for ((material, color) in glowing) {
            // The lamp glass glows a little by day too, like the web's (0.1 + 2.2 × amount).
            val strength = if (color === LAMP_GLOW) LAMP_DAY + amount * LAMP_NIGHT else amount
            material.setParameter(
                EMISSIVE,
                Colors.RgbType.LINEAR,
                (color.r * strength).toFloat(),
                (color.g * strength).toFloat(),
                (color.b * strength).toFloat(),
            )
        }
    }

    private fun pointLight(position: Vec3): Int {
        val entity = EntityManager.get().create()
        val color = LinearColor.ofSrgb(LAMP_COLOR)
        LightManager.Builder(LightManager.Type.POINT)
            .color(color.r.toFloat(), color.g.toFloat(), color.b.toFloat())
            .intensityCandela(0f)
            .falloff(LAMP_FALLOFF)
            .position(position.x.toFloat(), position.y.toFloat(), position.z.toFloat())
            .castShadows(false)
            .build(engine, entity)
        return entity
    }

    private fun close(a: LinearColor, b: LinearColor) =
        abs(a.r - b.r) < COLOR_STEP && abs(a.g - b.g) < COLOR_STEP && abs(a.b - b.b) < COLOR_STEP

    companion object {
        // Sunny-day light, tuned before the island had a night; the web's day values map onto these.
        const val SUN_LUX = 100_000.0
        const val AMBIENT_LUX = 35_000.0
        private val SUN_DAY = LinearColor(1.0, 0.96, 0.88)
        private val AMBIENT_SKY_DAY = LinearColor(0.62, 0.78, 1.0)
        private val AMBIENT_GROUND_DAY = LinearColor(0.55, 0.6, 0.42)
        private val WEB_SUN_DAY = LinearColor.ofSrgb(DaylightKeys.SUN_COLOR_DAY)
        private val WEB_HEMI_SKY_DAY = LinearColor.ofSrgb(DaylightKeys.HEMI_SKY_DAY)
        private val WEB_HEMI_GROUND_DAY = LinearColor.ofSrgb(DaylightKeys.HEMI_GROUND_DAY)

        /** Lowest elevation (its sine) of the light that casts shadows (web: 16°). */
        private val MIN_SHADOW_ELEVATION = sin(Math.toRadians(16.0))

        // Web `createLights`: PointLight(0xffb36b, 9 × lightsOn, distance 13); the candela are tuned by eye so the
        // pools of light look like the web's (three.js decays by d^1.4, Filament physically by d^2).
        private const val LAMP_COLOR = 0xffb36b
        private const val LAMP_CANDELA = 900_000.0
        private const val LAMP_FALLOFF = 13f

        /** Where the stand's evening light hangs, in Android stand space (web (0, 2.6, 1.8), counter 0.6 further back). */
        private const val STAND_LAMP_Z = 1.2
        private const val STAND_LAMP_HEIGHT = 2.6

        private const val EMISSIVE = "emissiveFactor"

        // Web `lampGlass`: emissive 0xffb347, intensity 0.1 + 2.2 × amount.
        private val LAMP_GLOW = LinearColor.ofSrgb(0xffb347)
        private const val LAMP_DAY = 0.1
        private const val LAMP_NIGHT = 2.2

        /** The web's fairy lights are unlit; here they glow in their own colour at night. */
        private const val BULB_GLOW = 1.0

        // Web `awningMaterial`: the roof's colour warmed by 0xffb060, intensity 0.3 × amount.
        private val AWNING_GLOW = LinearColor.ofSrgb(0xffb060)
        private const val AWNING_WARMTH = 0.35
        private const val AWNING_STRENGTH = 0.3

        // Web `setStandGlow`: the clock's picture glows 0xfff0c8 × 0.55 × amount.
        private val CLOCK_GLOW = LinearColor.ofSrgb(0xfff0c8) * 0.55

        private const val FOG_START = 50f

        /** Exponential fog that is 90 % thick where the web's linear fog ends (125 units). */
        private const val FOG_DENSITY = 0.0307f

        private const val GLOW_STEP = 0.002
        private const val COLOR_STEP = 0.002

        private fun srgb(hex: String) = LinearColor.ofSrgb(hex.toInt(16))

        /** [androidDay] changed by how [web] differs from [webDay], channel by channel. */
        private fun relative(androidDay: LinearColor, web: LinearColor, webDay: LinearColor) = LinearColor(
            androidDay.r * web.r / max(webDay.r, 1e-4),
            androidDay.g * web.g / max(webDay.g, 1e-4),
            androidDay.b * web.b / max(webDay.b, 1e-4),
        )

        /** Two SH bands in Filament's pre-scaled form: constant term and the y (up/down) term. */
        private fun harmonics(sky: LinearColor, ground: LinearColor): FloatArray {
            val s = doubleArrayOf(sky.r, sky.g, sky.b)
            val g = doubleArrayOf(ground.r, ground.g, ground.b)
            val sh = FloatArray(4 * 3)
            for (i in 0..2) {
                sh[i] = ((s[i] + g[i]) / 2).toFloat()
                sh[3 + i] = ((s[i] - g[i]) / 2).toFloat()
            }
            return sh
        }
    }
}
