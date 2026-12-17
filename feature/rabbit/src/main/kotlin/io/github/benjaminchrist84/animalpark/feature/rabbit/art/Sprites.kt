package io.github.benjaminchrist84.animalpark.feature.rabbit.art

import io.github.benjaminchrist84.animalpark.feature.rabbit.logic.Theme
import io.github.benjaminchrist84.animalpark.feature.rabbit.logic.TrapKind
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.sin

// The rabbit and everything it meets, painted pixel by pixel in code (web: art/sprites.js).

internal val INK = rgb("#3a2430")

// --- The rabbit ---------------------------------------------------------------

private val FUR = rgb("#d89a5e")
private val FUR_SHADE = rgb("#b06f3a")
private val CREAM = rgb("#fbe8c8")
private val EAR_PINK = rgb("#f19db0")
private val EYE = rgb("#22141c")
private val NOSE = rgb("#e0587a")
private val BLUSH = rgb("#f4a3a8")
private val TAIL = rgb("#fffaf0")
private val WHITE = rgb("#ffffff")

private const val RABBIT_SIZE = 28
private const val RABBIT_AX = 14
private const val RABBIT_AY = 26

/** The frames of the rabbit. */
enum class RabbitFrame { IDLE, BLINK, RUN0, RUN1, RUN2, RUN3, JUMP, FALL, HURT, SAD, CHEER0, CHEER1 }

private enum class Eye { OPEN, CLOSED, X, HAPPY }

/** A pose: where the parts are, in a 28 x 28 frame with the feet on row 25. Arrays as in the web. */
private class Pose(
    val body: DoubleArray = d(12, 20.5, 6.8, 5, 0),
    val belly: DoubleArray = d(14.5, 21.5, 3.4, 2.8),
    val head: DoubleArray = d(18.5, 13.5, 5.2, 4.7),
    val ears: List<DoubleArray> = listOf(d(15, 6, -0.35), d(17.2, 5.6, -0.12)),
    val earSize: DoubleArray = d(1.9, 5.4),
    val tail: DoubleArray? = d(5, 18.5, 2.5),
    val feet: List<DoubleArray> = listOf(d(10, 25, 3.6, 1.4, 0), d(17.5, 25, 1.7, 1.3, 0)),
    val eye: Eye = Eye.OPEN,
    val arms: List<DoubleArray>? = null,
)

private fun d(vararg values: Number) = DoubleArray(values.size) { values[it].toDouble() }

private val RABBIT_POSES: Map<RabbitFrame, Pose> = mapOf(
    RabbitFrame.IDLE to Pose(),
    RabbitFrame.BLINK to Pose(eye = Eye.CLOSED),
    RabbitFrame.RUN0 to Pose(
        body = d(12.5, 20, 7.4, 4.6, -0.12),
        belly = d(15, 21, 3.6, 2.4),
        head = d(19.5, 14.5, 5.2, 4.6),
        ears = listOf(d(14.5, 8, -0.95), d(16.5, 7.2, -0.8)),
        tail = d(5, 17.5, 2.4),
        feet = listOf(d(5, 23.5, 3.4, 1.3, 0.5), d(22.5, 23, 2.2, 1.3, -0.3)),
    ),
    RabbitFrame.RUN1 to Pose(
        body = d(13, 19, 7, 4.8, 0),
        belly = d(15.5, 20, 3.4, 2.6),
        head = d(19.8, 13, 5.2, 4.6),
        ears = listOf(d(15, 6.6, -0.85), d(17, 5.8, -0.7)),
        tail = d(5.6, 16.8, 2.4),
        feet = listOf(d(11, 24, 3.4, 1.3, 0), d(15.5, 24.2, 1.8, 1.3, 0)),
    ),
    RabbitFrame.RUN2 to Pose(
        body = d(12.5, 20.5, 7.4, 4.6, 0.1),
        belly = d(15, 21.5, 3.6, 2.4),
        head = d(19.5, 15, 5.2, 4.6),
        ears = listOf(d(14.5, 8.6, -1.05), d(16.5, 7.8, -0.9)),
        tail = d(5.2, 18.5, 2.4),
        feet = listOf(d(8, 22.5, 3.2, 1.3, -0.4), d(19.5, 25, 1.9, 1.3, 0)),
    ),
    RabbitFrame.RUN3 to Pose(
        body = d(13, 19.5, 7, 4.8, 0),
        belly = d(15.5, 20.5, 3.4, 2.6),
        head = d(19.8, 13.5, 5.2, 4.6),
        ears = listOf(d(15, 7, -0.9), d(17, 6.2, -0.75)),
        tail = d(5.6, 17.3, 2.4),
        feet = listOf(d(12, 24.5, 3.4, 1.3, 0), d(16.5, 24.5, 1.8, 1.3, 0)),
    ),
    RabbitFrame.JUMP to Pose(
        body = d(12.5, 18.5, 7.6, 4.4, -0.45),
        belly = d(15, 19, 3.6, 2.3),
        head = d(19.5, 11, 5.2, 4.6),
        ears = listOf(d(14.2, 5, -1.1), d(16, 4, -0.95)),
        tail = d(5, 20, 2.4),
        feet = listOf(d(6.5, 24, 3.6, 1.3, 0.75), d(23, 17.5, 2, 1.3, -0.6)),
    ),
    RabbitFrame.FALL to Pose(
        body = d(12.5, 18.5, 7, 4.8, 0.2),
        belly = d(15, 19.5, 3.4, 2.5),
        head = d(19.5, 13, 5.2, 4.6),
        ears = listOf(d(15, 5, -0.15), d(17.4, 4.6, 0.1)),
        tail = d(5.5, 16, 2.4),
        feet = listOf(d(10, 24.5, 3.4, 1.3, -0.3), d(20.5, 23.5, 1.9, 1.3, 0.3)),
    ),
    RabbitFrame.HURT to Pose(
        body = d(13, 20.5, 6.8, 5, 0),
        head = d(18.5, 14, 5.2, 4.7),
        eye = Eye.X,
        ears = listOf(d(13, 10, -1.5), d(14.5, 9, -1.35)),
    ),
    RabbitFrame.SAD to Pose(eye = Eye.CLOSED, ears = listOf(d(13.5, 10, -1.45), d(15, 9.4, -1.3))),
    RabbitFrame.CHEER0 to Pose(
        body = d(14, 19.5, 5.4, 6.4, 0),
        belly = d(14.5, 20.5, 3, 4),
        head = d(14.5, 10.5, 5.2, 4.7),
        ears = listOf(d(12, 3, -0.2), d(16.5, 2.8, 0.2)),
        tail = null,
        eye = Eye.HAPPY,
        feet = listOf(d(11, 25, 2.6, 1.4, 0), d(17.5, 25, 2.6, 1.4, 0)),
        arms = listOf(d(8, 12, -0.7), d(21, 12, 0.7)),
    ),
    RabbitFrame.CHEER1 to Pose(
        body = d(14, 17.5, 5.4, 6.4, 0),
        belly = d(14.5, 18.5, 3, 4),
        head = d(14.5, 8.5, 5.2, 4.7),
        ears = listOf(d(11.5, 1.4, -0.35), d(17, 1.2, 0.35)),
        tail = null,
        eye = Eye.HAPPY,
        feet = listOf(d(11, 23.5, 2.4, 1.4, 0.3), d(17.5, 23.5, 2.4, 1.4, -0.3)),
        arms = listOf(d(7.5, 8, -0.45), d(21.5, 8, 0.45)),
    ),
)

private fun paintRabbit(p: Pose): PixelGrid {
    val g = PixelGrid(RABBIT_SIZE, RABBIT_SIZE)
    val (earW, earH) = p.earSize
    val front = p.eye == Eye.HAPPY // the cheering rabbit looks at the child
    // Back ear, tail and back foot behind the body.
    val (bx, by, ba) = p.ears[0]
    g.ellipse(bx, by, earW, earH, FUR_SHADE, ba)
    p.tail?.let { g.ellipse(it[0], it[1], it[2], it[2], TAIL) }
    val backFoot = p.feet[0]
    val frontFoot = p.feet[1]
    g.shaded(backFoot[0], backFoot[1], backFoot[2], backFoot[3], FUR, FUR_SHADE, backFoot[4])
    g.shaded(p.body[0], p.body[1], p.body[2], p.body[3], FUR, FUR_SHADE, p.body[4])
    g.ellipse(p.belly[0], p.belly[1], p.belly[2], p.belly[3], CREAM, p.body[4])
    g.shaded(frontFoot[0], frontFoot[1], frontFoot[2], frontFoot[3], CREAM, FUR_SHADE, frontFoot[4])
    p.arms?.forEach { (ax, ay, aa) -> g.shaded(ax, ay, 1.6, 3, FUR, FUR_SHADE, aa) }
    val (hx, hy, hrx, hry) = p.head
    g.shaded(hx, hy, hrx, hry, FUR, FUR_SHADE)
    // Front ear with its pink inside.
    val (fx, fy, fa) = p.ears[1]
    g.ellipse(fx, fy, earW, earH, FUR, fa)
    g.ellipse(fx + sin(fa) * 0.3, fy + 0.6, earW - 1.05, earH - 1.6, EAR_PINK, fa)
    if (front) {
        g.ellipse(bx + 0.2, by + 0.6, earW - 1.05, earH - 1.6, EAR_PINK, ba)
        g.ellipse(hx, hy + 2.2, 2.6, 1.6, CREAM)
    } else {
        g.ellipse(hx + 2.6, hy + 1.6, 2.3, 1.7, CREAM)
    }
    g.outline(INK)

    // Face.
    val eyes = if (front) listOf(d(hx - 2.6, hy - 0.6), d(hx + 1.6, hy - 0.6)) else listOf(d(hx + 0.6, hy - 1))
    for ((ex, ey) in eyes) {
        when (p.eye) {
            Eye.OPEN -> {
                g.rect(floor(ex), floor(ey), 2, 2, EYE)
                g.set(ex, ey, WHITE)
            }
            Eye.X -> {
                g.set(ex, ey, EYE)
                g.set(ex + 1, ey + 1, EYE)
                g.set(ex + 1, ey, EYE)
                g.set(ex, ey + 1, EYE)
            }
            Eye.HAPPY -> {
                g.set(ex, ey + 1, EYE)
                g.set(ex + 1, ey, EYE)
                g.set(ex + 2, ey + 1, EYE)
            }
            Eye.CLOSED -> {
                g.set(ex, ey + 1, EYE)
                g.set(ex + 1, ey + 1, EYE)
            }
        }
    }
    if (front) {
        g.set(hx, hy + 1.2, NOSE)
        g.set(hx - 0.2, hy + 2.6, EYE)
        g.set(hx + 0.8, hy + 2.6, EYE)
        g.set(hx - 3.6, hy + 1.6, BLUSH)
        g.set(hx + 3.2, hy + 1.6, BLUSH)
    } else {
        g.set(hx + hrx - 0.4, hy + 0.4, NOSE)
        g.set(hx + 1, hy + 2, BLUSH)
        g.set(hx + 2, hy + 2, BLUSH)
    }
    return g
}

// --- Carrots --------------------------------------------------------------------

private val CARROT_BODY = rgb("#f27d2a")
private val CARROT_SHADE = rgb("#c85418")
private val CARROT_LIGHT = rgb("#ffb15c")
private val CARROT_LEAF = rgb("#4fb548")
private val CARROT_LEAF_DARK = rgb("#2e7d32")
private val CARROT_INK = rgb("#5a2a14")
private val GOLD = mapOf(
    CARROT_BODY to rgb("#f7c531"),
    CARROT_SHADE to rgb("#c98d12"),
    CARROT_LIGHT to rgb("#fff0a0"),
    CARROT_LEAF to rgb("#f7dd6a"),
    CARROT_LEAF_DARK to rgb("#c98d12"),
    CARROT_INK to rgb("#6b4508"),
)

private fun paintCarrot(): PixelGrid {
    val g = PixelGrid(12, 16)
    g.ellipse(4.5, 3.5, 1.4, 3, CARROT_LEAF_DARK, -0.5)
    g.ellipse(7.5, 3.5, 1.4, 3, CARROT_LEAF_DARK, 0.5)
    g.ellipse(6, 2.8, 1.4, 3, CARROT_LEAF, 0)
    g.polygon(p(2.5, 6), p(9.5, 6), p(6.8, 15), p(5.2, 15), colour = CARROT_SHADE)
    g.polygon(p(3, 6), p(8.6, 6), p(6.2, 14), p(5, 14), colour = CARROT_BODY)
    g.rect(4, 6, 1, 4, CARROT_LIGHT)
    g.outline(CARROT_INK)
    g.set(7, 8, CARROT_SHADE)
    g.set(6, 11, CARROT_SHADE)
    g.set(5, 9, CARROT_SHADE)
    return g
}

// --- Traps ------------------------------------------------------------------------

private fun paintHog(frame: Int): PixelGrid {
    val g = PixelGrid(20, 14)
    val step = frame
    for (i in 0 until 7) {
        g.polygon(
            p(3 + i * 1.9, 7),
            p(5 + i * 1.9 - step * 0.3, 1 + (i % 2)),
            p(6.5 + i * 1.9, 7),
            colour = rgb("#5b3a22"),
        )
    }
    g.shaded(9, 8.5, 7.5, 4.8, rgb("#8a5a35"), rgb("#5b3a22"))
    g.ellipse(15, 9.5, 3.2, 2.6, rgb("#e8c49a"))
    g.ellipse(6 + step, 13, 1.4, 1, rgb("#5b3a22"))
    g.ellipse(12 - step, 13, 1.4, 1, rgb("#5b3a22"))
    g.outline(INK)
    g.set(15, 8, EYE)
    g.set(18, 10, EYE)
    g.set(14.0, 10.5, BLUSH)
    return g
}

private fun paintPuddle(): PixelGrid {
    val g = PixelGrid(26, 6)
    g.ellipse(13, 3, 12.5, 2.6, rgb("#7a5232"))
    g.ellipse(13, 3, 11, 1.8, rgb("#4a90d9"))
    g.rect(6, 2, 4, 1, rgb("#bfe3ff"))
    g.rect(15, 3, 3, 1, rgb("#bfe3ff"))
    return g
}

private fun paintThorns(): PixelGrid {
    val g = PixelGrid(18, 16)
    val spikes = listOf(1 to 8, 3 to 3, 8 to 1, 13 to 2, 17 to 7, 16 to 13, 2 to 13)
    for ((x, y) in spikes) g.line(9, 9, x, y, rgb("#2f5d24"))
    g.shaded(9, 10, 7, 5.5, rgb("#4e8f3a"), rgb("#2f5d24"))
    g.outline(rgb("#1f3a18"))
    for ((x, y) in listOf(5 to 8, 11 to 7, 8 to 12, 13 to 11)) g.set(x, y, rgb("#e2384d"))
    for ((x, y) in spikes) g.set(x, y, rgb("#d8e8b0"))
    return g
}

private fun paintCone(): PixelGrid {
    val g = PixelGrid(10, 12)
    g.shaded(5, 6.5, 3.6, 5, rgb("#9a5f2c"), rgb("#6b3c18"))
    var y = 3
    while (y < 11) {
        var x = 2 + if (y % 4 == 3) 1 else 0
        while (x < 9) {
            g.set(x, y, rgb("#c58a4c"))
            x += 2
        }
        y += 2
    }
    g.rect(4, 0, 2, 2, rgb("#4a6b2a"))
    g.outline(INK)
    return g
}

private fun paintBeetle(frame: Int): PixelGrid {
    val g = PixelGrid(16, 11)
    for (x in listOf(4, 8, 12)) g.line(x, 7, x + if (frame == 1) 1 else -1, 10, rgb("#1d2a2a"))
    g.shaded(7.5, 6, 6.2, 4, rgb("#2f8c7a"), rgb("#1b5a50"))
    g.ellipse(13.5, 7, 2, 1.8, rgb("#1d2a2a"))
    g.line(7.5, 2.5, 7.5, 9, rgb("#1b5a50"))
    g.outline(INK)
    g.set(5, 4, rgb("#a6f0d8"))
    g.set(10, 4, rgb("#a6f0d8"))
    g.set(14, 6, WHITE)
    return g
}

private fun paintDrip(): PixelGrid {
    val g = PixelGrid(10, 14)
    g.polygon(p(1, 0), p(9, 0), p(5.5, 13), p(4.5, 13), colour = rgb("#5c5a7a"))
    g.polygon(p(2.5, 0), p(6, 0), p(5, 10), colour = rgb("#8e8bb0"))
    g.outline(INK)
    return g
}

private fun paintBat(frame: Int): PixelGrid {
    val g = PixelGrid(20, 12)
    val wing = rgb("#5b3f86")
    if (frame == 1) {
        g.polygon(p(9, 5), p(1, 1), p(3, 5), p(1, 9), colour = wing)
        g.polygon(p(11, 5), p(19, 1), p(17, 5), p(19, 9), colour = wing)
    } else {
        g.polygon(p(9, 6), p(1, 10), p(4, 7), p(2, 4), colour = wing)
        g.polygon(p(11, 6), p(19, 10), p(16, 7), p(18, 4), colour = wing)
    }
    g.shaded(10, 6.5, 3.4, 3.6, rgb("#7d5cb0"), wing)
    g.polygon(p(7.5, 3.5), p(8, 1), p(9.5, 3), colour = rgb("#7d5cb0"))
    g.polygon(p(12.5, 3.5), p(12, 1), p(10.5, 3), colour = rgb("#7d5cb0"))
    g.outline(INK)
    g.set(9, 6, rgb("#ffe36e"))
    g.set(11, 6, rgb("#ffe36e"))
    return g
}

private fun paintCrab(frame: Int): PixelGrid {
    val g = PixelGrid(20, 13)
    val lift = frame
    val dark = rgb("#b8331f")
    g.ellipse(3, 4 - lift, 2.4, 2.2, rgb("#e2523a"))
    g.ellipse(17, 4 - lift, 2.4, 2.2, rgb("#e2523a"))
    g.line(5, 7, 3, 5 - lift, dark)
    g.line(15, 7, 17, 5 - lift, dark)
    for (x in listOf(5, 8, 12, 15)) g.line(x, 9, x + if (x < 10) -2 else 2, 12, dark)
    g.shaded(10, 8, 6.4, 3.6, rgb("#ef6a4a"), dark)
    g.rect(8, 3, 1, 3, dark)
    g.rect(12, 3, 1, 3, dark)
    g.outline(INK)
    g.set(8, 2, WHITE)
    g.set(12, 2, WHITE)
    g.set(3, 3 - lift, rgb("#ffc2b0"))
    g.set(16, 3 - lift, rgb("#ffc2b0"))
    return g
}

private fun paintUrchin(): PixelGrid {
    val g = PixelGrid(16, 13)
    for (i in 0 until 9) {
        val a = PI + (i / 8.0) * PI
        g.line(8, 9, 8 + cos(a) * 7.5, 9 + sin(a) * 7.5, rgb("#3c2457"))
    }
    g.shaded(8, 9.5, 4.8, 3.6, rgb("#6b3f96"), rgb("#3c2457"))
    g.outline(rgb("#24142e"))
    g.set(6, 8, rgb("#c9a6ef"))
    return g
}

private fun paintCoconut(): PixelGrid {
    val g = PixelGrid(12, 12)
    g.shaded(6, 6, 5, 5, rgb("#8a5a2b"), rgb("#5a3615"))
    g.outline(INK)
    g.set(4, 4, rgb("#3a2210"))
    g.set(6, 3, rgb("#3a2210"))
    g.set(5, 5, rgb("#3a2210"))
    g.set(7, 7, rgb("#b5824a"))
    return g
}

private fun paintSnowball(frame: Int): PixelGrid {
    val g = PixelGrid(15, 15)
    g.shaded(7.5, 7.5, 6.5, 6.5, WHITE, rgb("#b8d4ec"))
    g.set(4 + frame, 4, rgb("#dfeaf6"))
    g.set(10 - frame, 11, rgb("#dfeaf6"))
    g.outline(rgb("#3a4a6a"))
    g.set(5, 6, EYE)
    g.set(9, 6, EYE)
    g.rect(6, 9, 3, 1, rgb("#3a4a6a"))
    g.set(4, 8, BLUSH)
    g.set(10, 8, BLUSH)
    return g
}

private fun paintIcicle(): PixelGrid {
    val g = PixelGrid(10, 14)
    g.polygon(p(1, 0), p(9, 0), p(5.5, 13), p(4.5, 13), colour = rgb("#8cc8ee"))
    g.polygon(p(2.5, 0), p(5.5, 0), p(4.8, 10), colour = rgb("#e6f6ff"))
    g.outline(rgb("#2f5f86"))
    return g
}

private fun paintBird(frame: Int): PixelGrid {
    val g = PixelGrid(20, 12)
    val blue = rgb("#3d7fc4")
    if (frame == 1) g.polygon(p(7, 5), p(12, 5), p(10, 0), colour = blue) else g.polygon(p(7, 6), p(12, 6), p(10, 11), colour = blue)
    g.polygon(p(3, 5), p(0, 3), p(1, 8), colour = blue)
    g.shaded(9, 6.5, 6, 3.4, rgb("#5ea8e8"), blue)
    g.ellipse(9.5, 7.6, 3, 1.6, rgb("#e8f4ff"))
    g.polygon(p(15, 5.5), p(19, 6.5), p(15, 7.5), colour = rgb("#f5b833"))
    g.outline(INK)
    g.set(13, 5, EYE)
    return g
}

// --- Course things -------------------------------------------------------------------

private fun paintFlag(active: Boolean, frame: Int): PixelGrid {
    val g = PixelGrid(16, 30)
    g.rect(2, 2, 2, 28, rgb("#8a6a4a"))
    g.rect(2, 2, 1, 28, rgb("#b89070"))
    if (active) {
        // Up and green, with a little carrot on it.
        val wave = frame
        g.polygon(p(4, 3), p(15, 4 + wave), p(14, 10 + wave), p(4, 11), colour = rgb("#2f9e44"))
        g.polygon(p(4, 3), p(14, 4 + wave), p(13, 9 + wave), p(4, 9), colour = rgb("#4fc35c"))
        g.polygon(p(7, 5 + wave), p(11, 5 + wave), p(9, 10 + wave), colour = rgb("#ff8c42"))
        g.rect(8, 3 + wave, 2, 2, rgb("#c8f5a8"))
    } else {
        g.polygon(p(4, 18), p(10, 22), p(4, 26), colour = rgb("#b9b2a6"))
        g.polygon(p(4, 18), p(9, 21.5), p(4, 24), colour = rgb("#e8e4dc"))
    }
    g.ellipse(3, 2, 1.8, 1.8, rgb("#f7c531"))
    g.outline(INK)
    return g
}

private fun paintGoal(): PixelGrid {
    val g = PixelGrid(48, 52)
    // A burrow in a little hill with an arch of carrots on top.
    g.ellipse(24, 50, 23, 16, rgb("#7fbf4a"))
    g.ellipse(24, 51, 22, 14, rgb("#5e9e34"))
    g.ellipse(24, 49, 20, 13, rgb("#7fbf4a"))
    g.ellipse(24, 50, 7.5, 7, rgb("#3b2418"))
    g.ellipse(24, 51, 6, 6, rgb("#1d120c"))
    g.rect(3, 6, 3, 46, rgb("#a86a3a"))
    g.rect(42, 6, 3, 46, rgb("#a86a3a"))
    g.rect(3, 6, 42, 10, rgb("#fff5e0"))
    for (x in 0 until 42 step 4) for (y in 0 until 10 step 4) g.rect(3 + x + ((y / 4) % 2) * 2, 6 + y, 2, 2, rgb("#e8577e"))
    g.outline(INK)
    return g
}

private fun paintLedge(theme: Theme): PixelGrid {
    val g = PixelGrid(16, 8)
    val colours = when (theme) {
        Theme.MEADOW -> listOf("#c08a52", "#8a5a2e", "#e0b07a")
        Theme.FOREST -> listOf("#7a5236", "#4e321e", "#a0764e")
        Theme.CAVE -> listOf("#7e7aa0", "#4c4868", "#aaa6cc")
        Theme.BEACH -> listOf("#d8b886", "#a6835a", "#f2d8a8")
        Theme.PEAKS -> listOf("#9aa6b6", "#5f6b7e", "#ffffff")
    }.map(::rgb)
    g.rect(0, 0, 16, 7, colours[1])
    g.rect(0, 0, 16, 5, colours[0])
    g.rect(0, 0, 16, 1, colours[2])
    g.set(3, 2, colours[1])
    g.set(12, 3, colours[1])
    g.rect(0, 7, 16, 1, INK)
    return g
}

private fun paintCloud(): PixelGrid {
    val g = PixelGrid(36, 14)
    g.ellipse(9, 8, 8, 5, rgb("#c6d8f0"))
    g.ellipse(26, 8, 9, 5, rgb("#c6d8f0"))
    g.ellipse(17, 6, 9, 6, rgb("#c6d8f0"))
    g.ellipse(9, 7, 7, 4, WHITE)
    g.ellipse(26, 7, 8, 4, WHITE)
    g.ellipse(17, 5, 8, 5, WHITE)
    g.outline(rgb("#6f86b0"))
    return g
}

// --- Building -------------------------------------------------------------------------

/** A sprite looking right and its mirror image looking left. */
class SpritePair(val right: PixelSprite, val left: PixelSprite)

private fun pair(grid: PixelGrid, ax: Int, ay: Int) = SpritePair(PixelSprite(grid, ax, ay), PixelSprite(grid.mirror(), grid.w - ax, ay))

private fun paintTrap(kind: TrapKind, frame: Int): SpritePair = when (kind) {
    TrapKind.HOG -> pair(paintHog(frame), 10, 14)
    TrapKind.PUDDLE -> pair(paintPuddle(), 13, 5)
    TrapKind.THORNS -> pair(paintThorns(), 9, 16)
    TrapKind.CONE -> pair(paintCone(), 5, 12)
    TrapKind.BEETLE -> pair(paintBeetle(frame), 8, 11)
    TrapKind.DRIP -> pair(paintDrip(), 5, 13)
    TrapKind.BAT -> pair(paintBat(frame), 10, 10)
    TrapKind.CRAB -> pair(paintCrab(frame), 10, 13)
    TrapKind.URCHIN -> pair(paintUrchin(), 8, 13)
    TrapKind.COCONUT -> pair(paintCoconut(), 6, 12)
    TrapKind.SNOWBALL -> pair(paintSnowball(frame), 7, 15)
    TrapKind.ICICLE -> pair(paintIcicle(), 5, 13)
    TrapKind.BIRD -> pair(paintBird(frame), 10, 10)
}

/** All sprites of the game, painted once on first use. */
object RabbitSprites {
    val rabbit: Map<RabbitFrame, PixelSprite> by lazy {
        RABBIT_POSES.mapValues { (_, pose) -> PixelSprite(paintRabbit(pose), RABBIT_AX, RABBIT_AY) }
    }
    private val carrotGrid by lazy { paintCarrot() }
    val carrot: PixelSprite by lazy { PixelSprite(carrotGrid, 6, 8) }
    val goldenCarrot: PixelSprite by lazy { PixelSprite(carrotGrid.recolour(GOLD), 6, 8) }

    /** Two animation frames per trap kind. */
    val traps: Map<TrapKind, List<SpritePair>> by lazy {
        TrapKind.entries.associateWith { kind -> listOf(0, 1).map { paintTrap(kind, it) } }
    }
    val flagIdle: PixelSprite by lazy { PixelSprite(paintFlag(false, 0), 3, 30) }
    val flagUp: List<PixelSprite> by lazy { listOf(0, 1).map { PixelSprite(paintFlag(true, it), 3, 30) } }
    val goal: PixelSprite by lazy { PixelSprite(paintGoal(), 24, 52) }
    val ledges: Map<Theme, PixelSprite> by lazy { Theme.entries.associateWith { PixelSprite(paintLedge(it), 0, 0) } }
    val cloud: PixelSprite by lazy { PixelSprite(paintCloud(), 18, 4) }
}
