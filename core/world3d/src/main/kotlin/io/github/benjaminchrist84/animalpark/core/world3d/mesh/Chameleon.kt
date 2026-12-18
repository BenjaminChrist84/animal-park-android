package io.github.benjaminchrist84.animalpark.core.world3d.mesh

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.random.Random

/**
 * The grown-up chameleon on its branch, built in code in the chunky style of Kenney's Cube Pets like the web's
 * `src/world/animals/chameleon.js`: a block body with a spiky crest and a tail rolled up into a spiral, a big head
 * with a helmet (casque) and turret eyes that roll on their own. It sits a bit sideways, so the children see its curly
 * tail, while its head looks at them. It sways and breathes, its tongue shoots out now and then, and it slowly runs
 * through all the colours of the rainbow (three materials of their own whose colour changes, [Motion.colors]).
 * Faces +z.
 */
object Chameleon {
    // Colour keys with a flag above the 24 colour bits (clear of [Glow]'s flags): materials of their own whose colour
    // changes at run time (see [materials]).
    const val SKIN = 0x10000000
    const val LIGHT = 0x10000001
    const val DARK = 0x10000002
    private const val TONGUE_PINK = 0xff5f8f
    private const val MOUTH = 0x3a2a3a

    /** The web's `chameleon.object.scale.setScalar(1.25)`. */
    const val SCALE = 1.25

    const val ROOT = "chameleon"
    const val BODY = "chameleon-body"
    const val HEAD = "chameleon-head"
    const val TONGUE = "chameleon-tongue"
    private val EYES = listOf("chameleon-eye-left", "chameleon-eye-right")

    private val HEAD_AT = v(0.0, 0.52, 0.44)
    private val TONGUE_AT = v(0.0, -0.12, 0.5)
    private fun eyeAt(side: Double) = v(side * 0.28, 0.1, 0.2)
    private fun eyePhase(side: Double) = if (side > 0) 0.0 else 2.1

    /** The names of the materials whose colour changes, by colour key, with their colour at time 0 (sRGB). */
    val materials: Map<Int, Pair<String, Int>> by lazy {
        val names = mapOf(SKIN to "chameleon-skin", LIGHT to "chameleon-light", DARK to "chameleon-dark")
        val start = HashMap<String, Int>()
        ChameleonMotion.skin(0.0) { name, r, g, b -> start[name] = srgb(r, g, b) }
        names.mapValues { (_, name) -> name to start.getValue(name) }
    }

    /** The tail: blocks along a spiral that rolls down and in, behind the body. */
    private fun Parts.tail() {
        val count = 16
        val turns = PI * 3.2
        val radius = 0.27
        val centerY = 0.3
        val centerZ = -0.62
        for (i in 0 until count) {
            val t = i.toDouble() / (count - 1)
            val angle = t * turns
            val r = radius * (1 - t * 0.78)
            val size = 0.21 - t * 0.13
            chunkyBox(
                if (i == count - 1) DARK else SKIN,
                size * 0.9,
                size,
                size * 1.25,
                0.03,
                v(0.0, centerY + r * cos(angle), centerZ - r * sin(angle)),
                rotation = v(-angle, 0.0, 0.0),
            )
        }
    }

    /** The chameleon's nodes under [parent], the root placed by [rootAt] (stand space to its feet, without its scale). */
    fun nodes(rootAt: Affine, parent: String?): List<MovingNode> {
        val body = Parts().apply {
            chunkyBox(SKIN, 0.54, 0.5, 0.86, 0.1, v(0.0, 0.48, -0.02))
            chunkyBox(LIGHT, 0.44, 0.12, 0.72, 0.04, v(0.0, 0.24, 0.0))
            // A row of spikes along the back, highest in the middle.
            for (i in 0 until 6) {
                val size = 0.1 + sin(i / 5.0 * PI) * 0.05
                chunkyBox(DARK, 0.06, size, size, 0.015, v(0.0, 0.74, 0.32 - i * 0.14), rotation = v(PI / 4, 0.0, 0.0))
            }
            // Stripes on the sides.
            for (side in SIDES) {
                for (z in listOf(-0.22, 0.02, 0.24)) chunkyBox(DARK, 0.04, 0.3, 0.08, 0.015, v(side * 0.27, 0.5, z))
            }
            // Four stubby legs that grip the branch with two-fingered feet.
            for ((x, z) in listOf(-0.21 to 0.24, 0.21 to 0.24, -0.21 to -0.26, 0.21 to -0.26)) {
                chunkyBox(SKIN, 0.14, 0.26, 0.14, 0.03, v(x, 0.15, z))
                for (toe in listOf(
                    -1.0,
                    1.0,
                )) {
                    chunkyBox(DARK, 0.08, 0.06, 0.12, 0.02, v(x, 0.03, z + toe * 0.05), rotation = v(toe * 0.35, 0.0, 0.0))
                }
            }
            tail()
        }
        // A big block head with a short snout, a casque that rises at the back, a long smile and pink cheeks.
        val head = Parts().apply {
            chunkyBox(SKIN, 0.6, 0.5, 0.54, 0.1, v(0.0, 0.02, 0.14))
            chunkyBox(SKIN, 0.38, 0.28, 0.2, 0.07, v(0.0, -0.04, 0.44))
            chunkyBox(DARK, 0.44, 0.16, 0.56, 0.06, v(0.0, 0.3, -0.02), rotation = v(0.4, 0.0, 0.0))
            chunkyBox(MOUTH, 0.3, 0.025, 0.03, 0.01, v(0.0, -0.12, 0.545))
            for (side in SIDES) {
                chunkyBox(MOUTH, 0.025, 0.025, 0.36, 0.01, v(side * 0.19, -0.12, 0.36))
                disc(0xff8fb8, 0.05, 0.02, 8, v(side * 0.15, -0.04, 0.545))
            }
        }
        // Turret eyes that roll on their own, like a real chameleon's: a cone of skin with the eye at its tip.
        val eyes = SIDES.map { side ->
            Parts().apply {
                cylinder(
                    SKIN, 0.12, 0.17, 0.18, 8, v(side * 0.04, 0.0, 0.0), rotation = v(0.0, 0.0, -side * PI / 2), bottomCap = true,
                    phase =
                        PI / 2,
                )
                group(v(side * 0.14, 0.0, 0.0), v(0.0, side * PI / 2, 0.0)) {
                    disc(Parts.PET_EYE_WHITE, 0.105, 0.03, 10, Affine.ZERO)
                    disc(Parts.PET_EYE_PUPIL, 0.065, 0.03, 8, v(0.0, 0.0, 0.02))
                }
            }
        }
        // The tongue shoots out now and then.
        val tongue = Parts().apply {
            chunkyBox(TONGUE_PINK, 0.06, 0.04, 0.5, 0.015, v(0.0, 0.0, 0.25))
            chunkyBox(TONGUE_PINK, 0.12, 0.1, 0.1, 0.03, v(0.0, 0.0, 0.5))
        }
        val pose = ChameleonMotion.rest()
        return listOf(
            MovingNode(ROOT, parent, rootAt * Affine.scale(SCALE, SCALE, SCALE), Parts()),
            MovingNode(BODY, ROOT, pose.getValue(BODY), body),
            MovingNode(HEAD, BODY, pose.getValue(HEAD), head),
            MovingNode(EYES[0], HEAD, pose.getValue(EYES[0]), eyes[0]),
            MovingNode(EYES[1], HEAD, pose.getValue(EYES[1]), eyes[1]),
            MovingNode(TONGUE, HEAD, pose.getValue(TONGUE), tongue),
        )
    }

    private val SIDES = listOf(-1.0, 1.0)

    /** The chameleon's idle movement and colours, as in the web's `update(dt, time)`. */
    class ChameleonMotion(private val random: Random = Random.Default) : Motion {
        private var nextTongue = 4.0

        override fun update(time: Double, set: (name: String, local: Affine) -> Unit) {
            if (time > nextTongue + 0.7) nextTongue = time + 5 + random.nextDouble() * 4
            val flick = time - nextTongue
            val out = if (flick > 0 && flick < 0.7) sin(flick / 0.7 * PI) else 0.0
            pose(time, out, set)
        }

        override fun colors(time: Double, set: (material: String, red: Float, green: Float, blue: Float) -> Unit) = skin(time, set)

        companion object {
            /** The local transform of every moving node at [time], the tongue [out] (0..1). */
            fun pose(time: Double, out: Double, set: (String, Affine) -> Unit) {
                set(BODY, Affine.compose(Affine.ZERO, v(sin(time * 0.8) * 0.03, 0.95, 0.0), v(1.0, 1 + sin(time * 1.8) * 0.02, 1.0)))
                // The body is turned sideways to show the curly tail; the head looks at the children.
                set(HEAD, Affine.compose(HEAD_AT, v(0.0, -0.75 + sin(time * 0.5) * 0.2, 0.0)))
                for ((i, side) in SIDES.withIndex()) {
                    val phase = eyePhase(side)
                    val roll = v(sin(time * 1.3 + phase * 1.7) * 0.35, -side * 0.8 + sin(time * 0.9 + phase) * 0.45, 0.0)
                    set(EYES[i], Affine.compose(eyeAt(side), roll))
                }
                set(TONGUE, if (out > 0.01) Affine.compose(TONGUE_AT, scale = v(1.0, 1.0, max(0.001, out))) else HIDDEN)
            }

            fun rest(): Map<String, Affine> = buildMap { pose(0.0, 0.0) { name, local -> put(name, local) } }

            /**
             * The skin colours at [time]: once around the rainbow in about half a minute. Like three.js's `setHSL`,
             * which works in linear colours, the HSL colours are linear RGB.
             */
            fun skin(time: Double, set: (String, Float, Float, Float) -> Unit) {
                val h = (time * 0.035) % 1
                for ((name, color) in listOf(
                    "chameleon-skin" to hsl(h, 0.7, 0.5),
                    "chameleon-light" to hsl(h, 0.75, 0.75),
                    "chameleon-dark" to hsl((h + 0.04) % 1, 0.7, 0.34),
                )) {
                    set(name, color[0].toFloat(), color[1].toFloat(), color[2].toFloat())
                }
            }
        }
    }

    /** three.js `Color.setHSL`. */
    internal fun hsl(h: Double, s: Double, l: Double): DoubleArray {
        val p = if (l <= 0.5) l * (1 + s) else l + s - l * s
        val q = 2 * l - p
        fun hue(t0: Double): Double {
            var t = t0
            if (t < 0) t += 1
            if (t > 1) t -= 1
            return when {
                t < 1.0 / 6 -> q + (p - q) * 6 * t
                t < 1.0 / 2 -> p
                t < 2.0 / 3 -> q + (p - q) * 6 * (2.0 / 3 - t)
                else -> q
            }
        }
        return doubleArrayOf(hue(h + 1.0 / 3), hue(h), hue(h - 1.0 / 3))
    }

    /** A linear colour as an sRGB colour like 0xc0392b. */
    private fun srgb(r: Float, g: Float, b: Float): Int {
        fun channel(c: Float): Int {
            val v = if (c <= 0.0031308f) c * 12.92 else 1.055 * c.toDouble().pow(1 / 2.4) - 0.055
            return (v.coerceIn(0.0, 1.0) * 255).roundToInt()
        }
        return (channel(r) shl 16) or (channel(g) shl 8) or channel(b)
    }
}
