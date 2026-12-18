package io.github.benjaminchrist84.animalpark.core.world3d.mesh

import io.github.benjaminchrist84.animalpark.core.world3d.math.Vec3
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

/**
 * A small firework and sparkles for a stand that just opened, ported from the web's `src/world/fireworks.js`.
 *
 * The web draws all sparks as one cloud of round points with a colour each. Filament has no such points here, so
 * the sparks are a fixed pool of small balls, nodes of the island `.glb` ([nodes]), grouped by colour ([PALETTE]); a
 * spark takes the next ball of its colour. A spark fades by shrinking instead of becoming transparent, the stand's
 * colours become the nearest palette colour, and a burst has fewer sparks than on the web (40 instead of 70).
 * Rockets, bursts, sparkles, gravity, drag and timing are the web's.
 */
class Fireworks(private val random: Random = Random(1)) {
    private class Spark {
        var position = Vec3(0.0, 0.0, 0.0)
        var velocity = Vec3(0.0, 0.0, 0.0)
        var age = 0.0
        var life = 0.0
        var gravity = 0.0
        var drag = 0.0
        var twinkle = false
        var size = 1.0
        var onDeath: ((Vec3) -> Unit)? = null
    }

    private val pools: List<List<Spark>> = PALETTE.indices.map { c -> List(poolSize(c)) { Spark() } }
    private val next = IntArray(PALETTE.size)
    private val timers = mutableListOf<Pair<Double, () -> Unit>>()

    /** Whether anything is flying or waiting to go up. */
    val isActive: Boolean get() = timers.isNotEmpty() || pools.any { pool -> pool.any { it.life > 0 } }

    private fun spawn(
        color: Int,
        position: Vec3,
        velocity: Vec3,
        life: Double,
        gravity: Double = GRAVITY,
        drag: Double = 1.2,
        twinkle: Boolean = false,
        size: Double = 1.0,
        onDeath: ((Vec3) -> Unit)? = null,
    ) {
        val pool = pools[color]
        val spark = pool[next[color]]
        next[color] = (next[color] + 1) % pool.size
        spark.position = position
        spark.velocity = velocity
        spark.age = 0.0
        spark.life = life
        spark.gravity = gravity
        spark.drag = drag
        spark.twinkle = twinkle
        spark.size = size
        spark.onDeath = onDeath
    }

    private fun burst(at: Vec3, palette: List<Int>) {
        for (i in 0 until BURST_SPARKS) {
            // Evenly over a sphere, a little flattened.
            val y = 1 - 2 * (i + 0.5) / BURST_SPARKS
            val ring = sqrt(1 - y * y)
            val angle = i * 2.39996
            val speed = 2.6 + random.nextDouble() * 0.8
            spawn(
                color = palette[i % palette.size],
                position = at,
                velocity = Vec3(cos(angle) * ring, y * 0.85, sin(angle) * ring) * speed,
                life = 1.3 + random.nextDouble() * 0.5,
                twinkle = i % 4 == 0,
            )
        }
    }

    private fun rocket(from: Vec3, palette: List<Int>, onLaunch: () -> Unit) {
        onLaunch()
        spawn(
            color = GOLD,
            position = from,
            velocity = Vec3(
                (random.nextDouble() - 0.5) * 0.8,
                ROCKET_HEIGHT / ROCKET_RISE + 0.5 * -GRAVITY * 0.6 * ROCKET_RISE,
                (random.nextDouble() - 0.5) * 0.8,
            ),
            life = ROCKET_RISE,
            gravity = GRAVITY * 0.6,
            drag = 0.0,
            size = 1.3,
            onDeath = { burst(it, palette) },
        )
    }

    /**
     * Three rockets that burst above [position] (world space) in the stand's [colors] (sRGB like 0xc0392b), after
     * [delay] seconds and then 0.55 s apart. [onLaunch] runs as each rocket goes up (for its sound).
     */
    fun launch(position: Vec3, colors: List<Int>, delay: Double, onLaunch: () -> Unit) {
        val palette = (colors.map(::nearest) + GOLD + WHITE).distinct()
        listOf(0.0, 0.55, 1.1).forEachIndexed { i, offset ->
            val from = position + Vec3((i - 1) * 0.9, 0.0, 0.0)
            timers += (delay + offset) to { rocket(from, palette, onLaunch) }
        }
    }

    /** Gold and white sparkles that rise around [position] (world space), [right] being the stand's sideways direction. */
    fun sparkle(position: Vec3, right: Vec3 = Vec3(1.0, 0.0, 0.0), count: Int = SPARKLES) {
        val forward = Vec3(-right.z, 0.0, right.x)
        for (i in 0 until count) {
            val angle = random.nextDouble() * PI * 2
            val radius = 0.4 + random.nextDouble() * 1.3
            spawn(
                color = if (i % 3 == 0) WHITE else GOLD,
                position = position + right * (cos(angle) * radius) + forward * (sin(angle) * radius * 0.6) +
                    Vec3(0.0, (random.nextDouble() - 0.5) * 1.4, 0.0),
                velocity = Vec3((random.nextDouble() - 0.5) * 0.4, 0.6 + random.nextDouble() * 0.8, (random.nextDouble() - 0.5) * 0.4),
                life = 0.8 + random.nextDouble() * 0.9,
                gravity = 0.0,
                drag = 0.5,
                twinkle = true,
                size = 0.8,
            )
        }
    }

    fun update(dt: Double) {
        if (timers.isNotEmpty()) {
            val due = mutableListOf<() -> Unit>()
            val left = timers.mapNotNull { (time, action) ->
                val rest = time - dt
                if (rest <= 0) {
                    due += action
                    null
                } else {
                    rest to action
                }
            }
            timers.clear()
            timers += left
            due.forEach { it() }
        }
        for (pool in pools) {
            for (spark in pool) {
                if (spark.life <= 0) continue
                spark.age += dt
                if (spark.age >= spark.life) {
                    spark.life = 0.0
                    spark.onDeath?.invoke(spark.position)
                    continue
                }
                spark.velocity = Vec3(spark.velocity.x, spark.velocity.y + spark.gravity * dt, spark.velocity.z) *
                    max(0.0, 1 - spark.drag * dt)
                spark.position = spark.position + spark.velocity * dt
            }
        }
    }

    /** The transform of every spark node at [time] seconds: dead ones hidden, live ones shrinking as they fade. */
    fun transforms(time: Double, set: (name: String, local: Affine) -> Unit) {
        pools.forEachIndexed { c, pool ->
            pool.forEachIndexed { i, spark ->
                if (spark.life <= 0) {
                    set(nodeName(c, i), HIDDEN)
                } else {
                    val fade = min(1.0, (1 - spark.age / spark.life) * 1.6)
                    val shine = if (spark.twinkle) 0.55 + 0.45 * abs(sin(time * 30 + i)) else 1.0
                    val s = max(0.001, fade * shine * spark.size)
                    set(nodeName(c, i), Affine.translation(spark.position.x, spark.position.y, spark.position.z) * Affine.scale(s, s, s))
                }
            }
        }
    }

    companion object {
        const val ROCKET_RISE = 0.6
        private const val ROCKET_HEIGHT = 1.6
        private const val BURST_SPARKS = 40
        private const val SPARKLES = 36
        private const val GRAVITY = -2.2
        private const val SPARK_RADIUS = 0.07

        /** The colours of the spark pool (sRGB): gold, white and bright colours near the stands' roofs. */
        val PALETTE = listOf(0xffd34d, 0xffffff, 0xe2362b, 0xf28c28, 0xe85d9a, 0x8e5bd0, 0x3b82c4, 0x2e9e6a)
        private const val GOLD = 0
        private const val WHITE = 1

        /** Gold flies most (rockets, sparkles, every burst), white next. */
        private fun poolSize(color: Int) = when (color) {
            GOLD -> 64
            WHITE -> 44
            else -> 26
        }

        fun nodeName(color: Int, i: Int) = "spark-$color-$i"

        /** The palette index nearest to [srgb]. */
        fun nearest(srgb: Int): Int {
            fun channels(c: Int) = Triple((c shr 16) and 0xff, (c shr 8) and 0xff, c and 0xff)
            val (r, g, b) = channels(srgb)
            return PALETTE.indices.minBy { i ->
                val (pr, pg, pb) = channels(PALETTE[i])
                (r - pr) * (r - pr) + (g - pg) * (g - pg) + (b - pb) * (b - pb)
            }
        }

        /** The spark balls, hidden, at the root of the island (they fly in world space). */
        fun nodes(): List<MovingNode> = PALETTE.indices.flatMap { c ->
            val ball = Parts().apply { ball(PALETTE[c], SPARK_RADIUS, Affine.ZERO, detail = 0) }
            List(poolSize(c)) { i -> MovingNode(nodeName(c, i), null, HIDDEN, ball) }
        }
    }
}
