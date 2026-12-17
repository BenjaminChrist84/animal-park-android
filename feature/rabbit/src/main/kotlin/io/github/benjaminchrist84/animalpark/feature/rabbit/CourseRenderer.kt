package io.github.benjaminchrist84.animalpark.feature.rabbit

import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import io.github.benjaminchrist84.animalpark.feature.rabbit.art.CAP_HEIGHT
import io.github.benjaminchrist84.animalpark.feature.rabbit.art.LAYER_WIDTH
import io.github.benjaminchrist84.animalpark.feature.rabbit.art.PixelGrid
import io.github.benjaminchrist84.animalpark.feature.rabbit.art.PixelSprite
import io.github.benjaminchrist84.animalpark.feature.rabbit.art.RabbitFrame
import io.github.benjaminchrist84.animalpark.feature.rabbit.art.RabbitSprites
import io.github.benjaminchrist84.animalpark.feature.rabbit.art.Scenery
import io.github.benjaminchrist84.animalpark.feature.rabbit.art.THEMES
import io.github.benjaminchrist84.animalpark.feature.rabbit.art.materialEdge
import io.github.benjaminchrist84.animalpark.feature.rabbit.art.paintSky
import io.github.benjaminchrist84.animalpark.feature.rabbit.art.palmTrunk
import io.github.benjaminchrist84.animalpark.feature.rabbit.art.rgb
import io.github.benjaminchrist84.animalpark.feature.rabbit.art.seeded
import io.github.benjaminchrist84.animalpark.feature.rabbit.logic.Course
import io.github.benjaminchrist84.animalpark.feature.rabbit.logic.FallerPhase
import io.github.benjaminchrist84.animalpark.feature.rabbit.logic.Material
import io.github.benjaminchrist84.animalpark.feature.rabbit.logic.PlatformKind
import io.github.benjaminchrist84.animalpark.feature.rabbit.logic.Run
import io.github.benjaminchrist84.animalpark.feature.rabbit.logic.RunEvent
import io.github.benjaminchrist84.animalpark.feature.rabbit.logic.RunPhase
import io.github.benjaminchrist84.animalpark.feature.rabbit.logic.Theme
import io.github.benjaminchrist84.animalpark.feature.rabbit.logic.TrapKind
import io.github.benjaminchrist84.animalpark.feature.rabbit.logic.TrapType
import io.github.benjaminchrist84.animalpark.feature.rabbit.logic.createRun
import io.github.benjaminchrist84.animalpark.feature.rabbit.logic.jsRound
import io.github.benjaminchrist84.animalpark.feature.rabbit.logic.platformTop
import io.github.benjaminchrist84.animalpark.feature.rabbit.logic.trapPosition
import java.util.IdentityHashMap
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.random.Random

/** Turns painted pixel grids into bitmaps, once per grid. */
internal object PixelBitmaps {
    private val cache = IdentityHashMap<PixelGrid, Bitmap>()

    @Synchronized
    fun of(grid: PixelGrid): Bitmap = cache.getOrPut(grid) { bitmapOf(grid) }

    fun of(sprite: PixelSprite): Bitmap = of(sprite.grid)

    /** A new bitmap of [grid], not cached (e.g. a sky that changes with the size). */
    fun bitmapOf(grid: PixelGrid): Bitmap = Bitmap.createBitmap(grid.px, grid.w, grid.h, Bitmap.Config.ARGB_8888)
}

/** The painted pieces of each theme, made once (painting a theme takes a moment; do it off the main thread). */
internal object SceneryCache {
    private val cache = HashMap<Theme, Scenery>()

    @Synchronized
    fun of(theme: Theme): Scenery = cache.getOrPut(theme) { THEMES.getValue(theme).paint(theme) }
}

/** The size of the picture in game pixels, how big a game pixel is on screen, and where the ground line is. */
data class PixelView(val w: Int, val h: Int, val scale: Int, val ground: Int)

/**
 * Draws a rabbit run (web: art/renderer.js) into a small bitmap in game pixels, which the screen scales up
 * by a whole number without smoothing. Draws only; the run itself lives in `logic/Run.kt`.
 */
class CourseRenderer(private val course: Course, private val reducedMotion: Boolean = false) {
    private val look: Scenery = SceneryCache.of(course.theme)
    private val theme = look.look
    private val decor = placeDecor(course, look)
    private val trunks = HashMap<Int, PixelSprite>()
    private val pixel = Paint().apply {
        isAntiAlias = false
        isFilterBitmap = false
        isDither = false
    }
    private val fill = Paint(pixel)
    private val fills: Map<Material, Paint> = Material.entries.associateWith { material ->
        Paint(pixel).apply {
            shader =
                BitmapShader(PixelBitmaps.of(look.fills.getValue(material)), Shader.TileMode.REPEAT, Shader.TileMode.REPEAT)
        }
    }
    private val caps: Map<Material, Paint> = Material.entries.associateWith { material ->
        Paint(pixel).apply {
            shader =
                BitmapShader(PixelBitmaps.of(look.caps.getValue(material)), Shader.TileMode.REPEAT, Shader.TileMode.CLAMP)
        }
    }
    private val capMatrix = Matrix()
    private val src = Rect()
    private val dst = RectF()

    var view = PixelView(256, 192, 4, 150)
        private set
    private var sky: Bitmap? = null

    /** The picture of the last [draw]. */
    var bitmap: Bitmap? = null
        private set
    private var canvas: Canvas? = null

    private var camX = 0
    private var shake = 0.0
    private val particles = ArrayList<Particle>()

    private class Particle(var x: Double, var y: Double, val vx: Double, var vy: Double, var life: Double, val colour: Int, val size: Int)

    /** Fits the picture to [widthPx] × [heightPx] screen pixels; a game pixel is a whole number of screen pixels. */
    fun resize(widthPx: Int, heightPx: Int) {
        if (widthPx <= 0 || heightPx <= 0) return
        val portrait = heightPx > widthPx
        val scale = max(1, if (portrait) (widthPx / TARGET_PORTRAIT_WIDTH).roundToInt() else (heightPx / TARGET_HEIGHT).roundToInt())
        val w = ceil(widthPx.toDouble() / scale).toInt()
        val h = ceil(heightPx.toDouble() / scale).toInt()
        if (view.w == w && view.h == h && view.scale == scale && bitmap != null) return
        // Show some ground under the rabbit; in a tall picture a bit more.
        setView(PixelView(w, h, scale, h - max(38, (h * 0.2).roundToInt())))
    }

    /** A fixed small picture, e.g. a course's thumbnail on the map. */
    fun fixedSize(w: Int, h: Int) = setView(PixelView(w, h, 1, h - 14))

    private fun setView(next: PixelView) {
        view = next
        sky = PixelBitmaps.bitmapOf(paintSky(theme.sky, next.w, next.h))
        val target = Bitmap.createBitmap(next.w, next.h, Bitmap.Config.ARGB_8888)
        bitmap = target
        canvas = Canvas(target)
    }

    private fun visible(x0: Double, x1: Double) = x1 >= camX - 40 && x0 <= camX + view.w + 40

    /** Draws [run] at [time] seconds (for animations) into [bitmap]. */
    fun draw(run: Run, time: Double, rabbit: Boolean = true) {
        val c = canvas ?: return
        val (w, h, _, ground) = view
        val body = run.body
        camX = jsRound(min(max(0.0, body.x - w * RABBIT_SCREEN_X), max(0.0, course.endX - w))).toInt()
        var sx = 0f
        var sy = 0f
        if (shake > 0 && !reducedMotion) {
            sx = jsRound((Random.nextDouble() - 0.5) * 4).toFloat()
            sy = jsRound((Random.nextDouble() - 0.5) * 3).toFloat()
        }
        shake = max(0.0, shake - 1.0 / 60)

        c.drawBitmap(sky!!, 0f, 0f, pixel)
        drawClouds(c, time)
        drawLayer(c, look.farLayer, 0.15, ground - look.farLayer.h + 6 - theme.farLift)
        drawLayer(c, look.nearLayer, 0.4, ground - look.nearLayer.h + 10 - theme.nearLift)
        // What shows through the holes.
        rect(c, 0, ground + 10, w, h - ground - 10, theme.deep)
        if (theme.water) drawWater(c, time)

        c.save()
        c.translate(-camX + sx, ground + sy)
        drawDecor(c)
        drawHolders(c)
        drawGround(c, h - ground)
        drawPlatforms(c, run.t)
        drawFlags(c, run, time)
        drawGoal(c)
        drawCarrots(c, run, time)
        drawTraps(c, run, time)
        if (rabbit) drawRabbit(c, run, time)
        drawParticles(c)
        c.restore()
        look.roofLayer?.let { drawLayer(c, it, 0.6, 0) }
    }

    private fun rect(c: Canvas, x: Number, y: Number, w: Number, h: Number, colour: Int) {
        fill.color = colour
        c.drawRect(x.toFloat(), y.toFloat(), x.toFloat() + w.toFloat(), y.toFloat() + h.toFloat(), fill)
    }

    private fun image(c: Canvas, sprite: PixelSprite, x: Number, y: Number) =
        c.drawBitmap(PixelBitmaps.of(sprite), x.toFloat(), y.toFloat(), pixel)

    private fun drawLayer(c: Canvas, layer: PixelGrid, factor: Double, y: Int) {
        val bitmap = PixelBitmaps.of(layer)
        val offset = -jsRound((camX * factor) % LAYER_WIDTH).toInt()
        var x = offset
        while (x < view.w) {
            c.drawBitmap(bitmap, x.toFloat(), y.toFloat(), pixel)
            x += LAYER_WIDTH
        }
    }

    private fun drawClouds(c: Canvas, time: Double) {
        val cloud = RabbitSprites.cloud
        for (i in 0 until theme.clouds) {
            val span = view.w + 80.0
            val x = ((i * 131 + time * (3 + (i % 3)) - camX * 0.08) % span + span) % span - 40
            val y = 14 + ((i * 37) % max(20.0, view.ground * 0.35))
            image(c, cloud, jsRound(x), jsRound(y))
        }
    }

    private fun drawWater(c: Canvas, time: Double) {
        val y = view.ground + 18
        rect(c, 0, y, view.w, view.h - y, WATER)
        val wave = floor(time * 6).toInt() % 8
        var x = -wave
        while (x < view.w) {
            rect(c, x, y, 4, 1, FOAM)
            x += 8
        }
    }

    private fun drawDecor(c: Canvas) {
        for (d in decor) {
            if (!visible(d.x, d.x + 10)) continue
            image(c, d.sprite, d.x - d.sprite.ax, d.y - d.sprite.ay)
        }
    }

    private fun drawGround(c: Canvas, depth: Int) {
        val bottom = depth + 4.0
        for (s in course.segments) {
            if (!visible(s.x0, s.x1)) continue
            val width = s.x1 - s.x0
            c.drawRect(
                s.x0.toFloat(),
                (s.top + CAP_HEIGHT).toFloat(),
                s.x1.toFloat(),
                (s.top + CAP_HEIGHT + bottom - s.top).toFloat(),
                fills.getValue(s.material),
            )
            val cap = caps.getValue(s.material)
            capMatrix.setTranslate(0f, s.top.toFloat())
            cap.shader.setLocalMatrix(capMatrix)
            c.drawRect(s.x0.toFloat(), s.top.toFloat(), s.x1.toFloat(), (s.top + CAP_HEIGHT).toFloat(), cap)
            // Dark edges where the ground ends at a hole or a step.
            val edge = materialEdge(s.material)
            rect(c, s.x0, s.top + 1, 1, bottom - s.top, edge)
            rect(c, s.x1 - 1, s.top + 1, 1, bottom - s.top, edge)
            if (s.material != Material.CLOUD) {
                rect(c, s.x0, s.top - 1, width, 1, INK)
            } else {
                // Puffy tops.
                var x = s.x0 + 2
                while (x < s.x1 - 6) {
                    rect(c, x, s.top - 2, 7, 2, WHITE)
                    x += 10
                }
                x = s.x0 + 2
                while (x < s.x1 - 6) {
                    rect(c, x - 1, s.top - 1, 1, 1, CLOUD_SHADE)
                    x += 10
                }
            }
        }
    }

    private fun drawPlatforms(c: Canvas, t: Double) {
        for (p in course.platforms) {
            if (!visible(p.x0, p.x1)) continue
            val top = jsRound(platformTop(p, t))
            if (p.kind == PlatformKind.CLOUD) {
                val cloud = RabbitSprites.cloud
                image(c, cloud, jsRound((p.x0 + p.x1) / 2 - cloud.ax), top - cloud.ay)
                continue
            }
            val ledge = PixelBitmaps.of(RabbitSprites.ledges.getValue(course.theme))
            var x = p.x0
            while (x < p.x1) {
                val part = min(16.0, p.x1 - x)
                src.set(0, 0, part.toInt(), 8)
                dst.set(x.toFloat(), top.toFloat(), (x + part).toFloat(), (top + 8).toFloat())
                c.drawBitmap(ledge, src, dst, pixel)
                x += 16
            }
        }
    }

    private fun drawHolders(c: Canvas) {
        for (trap in course.traps) {
            if (trap.type != TrapType.FALLER || !visible(trap.x - 30, trap.x + 30)) continue
            val y = trap.top - trap.kind.hang - 10
            if (trap.kind == TrapKind.COCONUT) {
                val height = trap.kind.hang.toInt() + 8
                val trunk = trunks.getOrPut(height) { palmTrunk(height) }
                image(c, trunk, trap.x + 6 - trunk.ax, trap.top - trunk.ay)
            }
            val holder = look.holders[trap.kind] ?: continue
            image(c, holder, jsRound(trap.x - holder.ax), jsRound(y - holder.ay + 6))
        }
    }

    private fun drawFlags(c: Canvas, run: Run, time: Double) {
        course.checkpoints.forEachIndexed { i, flag ->
            if (!visible(flag.x - 10, flag.x + 20)) return@forEachIndexed
            val up = i <= run.checkpoint
            val s = if (up) RabbitSprites.flagUp[floor(time * 4).toInt() % 2] else RabbitSprites.flagIdle
            image(c, s, flag.x - s.ax, flag.y - s.ay)
        }
    }

    private fun drawGoal(c: Canvas) {
        if (!visible(course.goalX - 30, course.goalX + 60)) return
        val s = RabbitSprites.goal
        val top = groundUnder(course.goalX + 8)
        image(c, s, course.goalX + 8 - s.ax, top - s.ay + 2)
    }

    private fun drawCarrots(c: Canvas, run: Run, time: Double) {
        val carrot = RabbitSprites.carrot
        course.carrots.forEachIndexed { i, item ->
            if (run.carrots[i] || !visible(item.x - 8, item.x + 8)) return@forEachIndexed
            val bob = if (reducedMotion) 0.0 else jsRound(sin(time * 3 + i))
            image(c, carrot, item.x - carrot.ax, item.y - carrot.ay + bob)
        }
    }

    private fun drawTraps(c: Canvas, run: Run, time: Double) {
        course.traps.forEachIndexed { i, trap ->
            if (!visible(trap.x - 40, trap.x + 40)) return@forEachIndexed
            val state = run.traps[i]
            val pose = trapPosition(trap, state, run.t)
            val frames = RabbitSprites.traps.getValue(trap.kind)
            val frame = frames[if (trap.type == TrapType.STATIC) 0 else floor(time * if (trap.type == TrapType.FLYER) 8 else 5).toInt() % 2]
            val s = if (pose.facing > 0) frame.right else frame.left
            val wobble = if (state?.phase == FallerPhase.SHAKE) jsRound(sin(time * 60)) else 0.0
            image(c, s, jsRound(pose.x - s.ax + wobble), jsRound(pose.y - s.ay))
        }
    }

    private fun rabbitFrame(run: Run, time: Double): RabbitFrame {
        val body = run.body
        return when (run.phase) {
            RunPhase.READY -> if (floor(time * 1.2).toInt() % 5 == 4) RabbitFrame.BLINK else RabbitFrame.IDLE
            RunPhase.HURT -> RabbitFrame.HURT
            RunPhase.FALLING -> RabbitFrame.FALL
            RunPhase.RESPAWN -> RabbitFrame.IDLE
            RunPhase.TIME_UP -> RabbitFrame.SAD
            RunPhase.GOAL -> when {
                run.phaseTime < 0.7 -> RabbitFrame.RUN1
                floor(run.phaseTime * 4).toInt() % 2 == 1 -> RabbitFrame.CHEER1
                else -> RabbitFrame.CHEER0
            }
            RunPhase.RUNNING -> when {
                !body.onGround -> if (body.vy < 40) RabbitFrame.JUMP else RabbitFrame.FALL
                body.blocked -> RabbitFrame.IDLE
                else -> RUN_FRAMES[floor(body.x / 9).toInt().mod(4)]
            }
        }
    }

    private fun drawRabbit(c: Canvas, run: Run, time: Double) {
        if (run.phase == RunPhase.RESPAWN && floor(run.phaseTime * 10).toInt() % 2 == 1) return
        val s = RabbitSprites.rabbit.getValue(rabbitFrame(run, time))
        image(c, s, jsRound(run.body.x - s.ax), jsRound(run.body.y - s.ay + 2))
    }

    private fun groundUnder(x: Double): Double = course.segments.find { it.x0 <= x && x < it.x1 }?.top ?: 0.0

    // --- Particles: dust, sparkles, stars and confetti ---------------------------------------

    private fun burst(
        x: Double,
        y: Double,
        colours: List<Int>,
        count: Int,
        spread: Double = 60.0,
        up: Double = 60.0,
        life: Double = 0.6,
        size: Int = 1,
    ) {
        val n = if (reducedMotion) ceil(count / 4.0).toInt() else count
        for (i in 0 until n) {
            particles += Particle(
                x = x,
                y = y,
                vx = (Random.nextDouble() - 0.5) * spread,
                vy = -Random.nextDouble() * up,
                life = life * (0.6 + Random.nextDouble() * 0.4),
                colour = colours[i % colours.size],
                size = size,
            )
        }
    }

    private fun drawParticles(c: Canvas) {
        val dt = 1.0 / 60
        for (i in particles.indices.reversed()) {
            val p = particles[i]
            p.life -= dt
            if (p.life <= 0) {
                particles.removeAt(i)
                continue
            }
            p.vy += 160 * dt
            p.x += p.vx * dt
            p.y += p.vy * dt
            rect(c, jsRound(p.x), jsRound(p.y), p.size, p.size, p.colour)
        }
    }

    /** Pictures for what happened in the run. */
    fun react(events: List<RunEvent>, run: Run) {
        val body = run.body
        for (event in events) {
            when (event) {
                RunEvent.LAND, RunEvent.JUMP -> burst(body.x, body.y - 1, DUST, 5, spread = 50.0, up = 20.0, life = 0.35)
                RunEvent.CARROT -> burst(body.x + 4, body.y - 12, SPARKLE, 10, spread = 70.0, up = 70.0, life = 0.5)
                RunEvent.CHECKPOINT -> burst(body.x, body.y - 26, CHEER, 14, spread = 80.0, up = 80.0)
                RunEvent.OUCH, RunEvent.FALL -> {
                    shake = 0.25
                    burst(body.x, body.y - 16, STARS, 8, spread = 60.0, up = 60.0, size = 2)
                }
                RunEvent.GOAL -> burst(
                    course.goalX + 8,
                    groundUnder(course.goalX + 8) - 44,
                    CONFETTI,
                    50,
                    spread = 160.0,
                    up = 140.0,
                    life = 1.6,
                    size = 2,
                )
                else -> Unit
            }
        }
    }

    private class Decor(val x: Double, val y: Double, val sprite: PixelSprite)

    companion object {
        const val THUMB_W = 96
        const val THUMB_H = 60

        // How tall the picture is in game pixels, roughly: the scale is the whole number that comes closest.
        // In portrait the width decides, so enough lies ahead.
        private const val TARGET_HEIGHT = 190.0
        private const val TARGET_PORTRAIT_WIDTH = 250.0
        private const val RABBIT_SCREEN_X = 0.26

        private val RUN_FRAMES = listOf(RabbitFrame.RUN0, RabbitFrame.RUN1, RabbitFrame.RUN2, RabbitFrame.RUN3)
        private val INK = rgb("#3a2430")
        private val WHITE = rgb("#ffffff")
        private val CLOUD_SHADE = rgb("#c6d8f0")
        private val WATER = rgb("#4fb0e0")
        private val FOAM = rgb("#d6f2ff")
        private val CONFETTI = listOf("#ff8c42", "#f7c531", "#4fc35c", "#4aa3df", "#e8577e", "#9b6ad6").map(::rgb)
        private val DUST = listOf(rgb("#ffffff"), rgb("#e8dcc8"))
        private val SPARKLE = listOf(rgb("#ffe36e"), rgb("#ffffff"), rgb("#ff8c42"))
        private val CHEER = listOf(rgb("#4fc35c"), rgb("#ffe36e"), rgb("#ffffff"))
        private val STARS = listOf(rgb("#ffe36e"), rgb("#ffffff"))

        /** Flowers, stones and shells along the ground, the same every time. */
        private fun placeDecor(course: Course, look: Scenery): List<Decor> {
            val random = seeded(course.number * 1013)
            val result = ArrayList<Decor>()
            if (look.decor.isEmpty()) return result
            for (s in course.segments) {
                if (s.material == Material.CLOUD) continue
                var x = s.x0 + 6
                while (x < s.x1 - 6) {
                    result += Decor(x, s.top, look.decor[floor(random() * look.decor.size).toInt()])
                    x += 18 + floor(random() * 30)
                }
            }
            return result
        }

        /** A look at the beginning of [course] for the map. Paints scenery: call it off the main thread. */
        fun thumbnail(course: Course, w: Int = THUMB_W, h: Int = THUMB_H): Bitmap {
            val renderer = CourseRenderer(course, reducedMotion = true)
            renderer.fixedSize(w, h)
            val run = createRun(course, speed = 0.0)
            run.body.x = 150.0
            run.body.y = course.segments.find { it.x0 <= 150 && 150 < it.x1 }?.top ?: 0.0
            renderer.draw(run, 0.0, rabbit = false)
            return requireNotNull(renderer.bitmap)
        }
    }
}
