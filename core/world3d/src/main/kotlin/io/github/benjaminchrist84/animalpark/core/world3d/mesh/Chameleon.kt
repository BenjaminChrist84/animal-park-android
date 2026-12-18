package io.github.benjaminchrist84.animalpark.core.world3d.mesh

import kotlin.math.PI
import kotlin.math.max
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.random.Random

/**
 * The grown-up chameleon on its branch, built in code like the web's `createChameleon` (`src/world/models.js`): a
 * rounded body with soft spikes, stripes, four little legs and a curly tail, sitting a bit sideways so the children
 * see the tail; the head with a helmet-like crest, a smile, pink cheeks and turret eyes looks at the children. It
 * sways and breathes, its eyes roll on their own, its tongue shoots out now and then, and its skin slowly runs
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

    /** The web's `chameleon.object.scale.setScalar(1.25)`. */
    const val SCALE = 1.25

    const val ROOT = "chameleon"
    const val BODY = "chameleon-body"
    const val HEAD = "chameleon-head"
    const val TONGUE = "chameleon-tongue"
    private val EYES = listOf("chameleon-eye-left", "chameleon-eye-right")

    private val HEAD_AT = v(0.0, 0.52, 0.46)
    private val TONGUE_AT = v(0.0, -0.11, 0.42)
    private fun eyeAt(side: Double) = v(side * 0.24, 0.1, 0.17)
    private fun eyePhase(side: Double) = if (side > 0) 0.0 else 2.1

    /** The names of the materials whose colour changes, by colour key, with their colour at time 0 (sRGB). */
    val materials: Map<Int, Pair<String, Int>> by lazy {
        val names = mapOf(SKIN to "chameleon-skin", LIGHT to "chameleon-light", DARK to "chameleon-dark")
        val start = HashMap<String, Int>()
        ChameleonMotion.skin(0.0) { name, r, g, b -> start[name] = srgb(r, g, b) }
        names.mapValues { (_, name) -> name to start.getValue(name) }
    }

    /** The chameleon's nodes under [parent], the root placed by [rootAt] (stand space to its feet, without its scale). */
    fun nodes(rootAt: Affine, parent: String?): List<MovingNode> {
        val body = Parts().apply {
            roundedBox(SKIN, 0.52, 0.5, 0.86, 0.2, v(0.0, 0.47, 0.0))
            roundedBox(LIGHT, 0.4, 0.14, 0.7, 0.06, v(0.0, 0.24, 0.02))
            // A row of soft spikes along the back.
            for (i in 0 until 5) cone(DARK, 0.06, 0.13, 4, v(0.0, 0.75, 0.3 - i * 0.16), rotation = v(-0.25, 0.0, 0.0), phase = PI / 2)
            // Stripes on the sides.
            for (side in SIDES) {
                for (z in listOf(-0.18, 0.08)) roundedBox(DARK, 0.04, 0.3, 0.08, 0.02, v(side * 0.26, 0.5, z))
            }
            // Four little legs that hold on to the branch.
            for ((x, z) in listOf(-0.2 to 0.26, 0.2 to 0.26, -0.2 to -0.26, 0.2 to -0.26)) {
                roundedBox(SKIN, 0.13, 0.26, 0.13, 0.05, v(x, 0.13, z))
                roundedBox(DARK, 0.17, 0.07, 0.16, 0.03, v(x, 0.03, z + 0.02))
            }
            // The curly tail.
            torus(SKIN, 0.21, 0.085, 6, 16, v(0.0, 0.36, -0.6), rotation = v(0.0, PI / 2, PI * 0.05), arc = PI * 1.55)
            torus(DARK, 0.09, 0.05, 5, 12, v(0.0, 0.3, -0.62), rotation = v(0.0, PI / 2, PI * 0.8), arc = PI * 1.6)
        }
        val head = Parts().apply {
            roundedBox(SKIN, 0.5, 0.46, 0.5, 0.18, v(0.0, 0.02, 0.12))
            // A short, rounded snout.
            roundedBox(SKIN, 0.32, 0.24, 0.14, 0.09, v(0.0, -0.06, 0.38))
            cone(DARK, 0.17, 0.34, 4, v(0.0, 0.27, -0.04), rotation = v(-0.55, 0.0, 0.0), phase = PI / 2)
            torus(0x3a2a3a, 0.06, 0.014, 5, 10, v(0.0, -0.08, 0.452), rotation = v(0.0, 0.0, PI), arc = PI)
            for (side in SIDES) {
                sphere(0xff8fb8, 0.05, v(side * 0.2, -0.08, 0.37), scale = v(1.0, 1.0, 0.4), segments = 8, rings = 6)
                // The turret the eye rolls in.
                sphere(SKIN, 0.14, eyeAt(side), segments = 10, rings = 8)
            }
        }
        val eyes = SIDES.map { side -> Parts().apply { cartoonEye(0.085, v(side * 0.04, 0.0, 0.09)) } }
        val tongue = Parts().apply {
            cylinder(TONGUE_PINK, 0.03, 0.03, 0.5, 6, v(0.0, 0.0, 0.25), rotation = v(PI / 2, 0.0, 0.0))
            sphere(TONGUE_PINK, 0.06, v(0.0, 0.0, 0.5), segments = 8, rings = 6)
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
                    set(
                        EYES[i],
                        Affine.compose(
                            eyeAt(side),
                            v(
                                sin(time * 1.3 + phase * 1.7) * 0.35,
                                side * 0.35 + sin(time * 0.9 + phase) * 0.5,
                                0.0,
                            ),
                        ),
                    )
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
