package io.github.benjaminchrist84.animalpark.core.world3d.filament

import android.view.Choreographer
import android.view.Surface
import android.view.TextureView
import com.google.android.filament.Camera
import com.google.android.filament.Fence
import com.google.android.filament.SwapChain
import com.google.android.filament.Viewport
import com.google.android.filament.android.UiHelper
import io.github.benjaminchrist84.animalpark.core.model.Animal
import io.github.benjaminchrist84.animalpark.core.model.Avatar
import io.github.benjaminchrist84.animalpark.core.world3d.AvatarPose
import io.github.benjaminchrist84.animalpark.core.world3d.GroundPoint
import io.github.benjaminchrist84.animalpark.core.world3d.IslandLayout
import io.github.benjaminchrist84.animalpark.core.world3d.IslandSceneState
import io.github.benjaminchrist84.animalpark.core.world3d.WalkOrder
import io.github.benjaminchrist84.animalpark.core.world3d.WalkTarget
import io.github.benjaminchrist84.animalpark.core.world3d.math.CameraHeading
import io.github.benjaminchrist84.animalpark.core.world3d.math.CameraPose
import io.github.benjaminchrist84.animalpark.core.world3d.math.CameraRig
import io.github.benjaminchrist84.animalpark.core.world3d.math.CameraZoom
import io.github.benjaminchrist84.animalpark.core.world3d.math.IslandPicker
import io.github.benjaminchrist84.animalpark.core.world3d.math.KEY_STEP_DISTANCE
import io.github.benjaminchrist84.animalpark.core.world3d.math.Pick
import io.github.benjaminchrist84.animalpark.core.world3d.math.StandLookOver
import io.github.benjaminchrist84.animalpark.core.world3d.math.Vec3
import io.github.benjaminchrist84.animalpark.core.world3d.math.Walker
import io.github.benjaminchrist84.animalpark.core.world3d.math.distanceTo
import io.github.benjaminchrist84.animalpark.core.world3d.math.follow
import io.github.benjaminchrist84.animalpark.core.world3d.math.minus
import io.github.benjaminchrist84.animalpark.core.world3d.math.times
import io.github.benjaminchrist84.animalpark.core.world3d.park.IslandPlan

/**
 * Draws the shared [IslandWorld] into a [TextureView] and moves the avatar and the camera.
 *
 * Lifecycle: created when the island enters composition, [setRunning] follows the lifecycle (frames are only
 * requested from the [Choreographer] while running), [destroy] releases the surface when the composable leaves.
 * The world itself stays for the next visit. All calls happen on the main thread.
 */
internal class IslandRenderer(private val world: IslandWorld, private val sceneState: IslandSceneState, avatar: Avatar) :
    Choreographer.FrameCallback,
    UiHelper.RendererCallback {

    /** Called when the avatar reaches the target of a [WalkOrder]. */
    var onWalkFinished: (WalkOrder) -> Unit = {}

    /** Called once, when the first frame has been drawn. */
    var onFirstFrame: () -> Unit = {}

    /** Called as each firework rocket goes up when a stand opens (for its sound). */
    var onFirework: () -> Unit = {}

    /** How many pixels at the top of the view the HUD covers. */
    var coveredTopPx: Float = 0f

    /** Whether the system asks for less motion: then the camera does not look over to a stand that opens. */
    var reducedMotion: Boolean = false

    /** The camera distance while the child has not zoomed (see [CameraZoom.startDistance]). */
    var startDistance: Double = CameraZoom.FAR

    private val engine = world.engine
    private val uiHelper = UiHelper(UiHelper.ContextErrorPolicy.DONT_CHECK)
    private var swapChain: SwapChain? = null

    private val walker = Walker(sceneState.avatarPose.position, sceneState.avatarPose.heading)
    private var currentOrder: WalkOrder? = null
    private val rig = CameraRig()
    private var focus = cameraGoal(walker.position, cameraDistance)
    private var heading = sceneState.cameraHeading
    private var cameraPose: CameraPose? = null
    private var lookOver: LookOver? = null
    private var width = 0
    private var height = 0

    private val choreographer = Choreographer.getInstance()
    private var running = false
    private var destroyed = false
    private var drawn = false
    private var firstFrameFence: Fence? = null
    private var lastFrameNanos = 0L
    private var time = 0.0

    init {
        world.owner = this
        world.onFirework = { if (world.owner === this) onFirework() }
        world.setAvatar(avatar)
        world.placeAvatar(walker.position, walker.heading)
        uiHelper.renderCallback = this
    }

    fun attachTo(textureView: TextureView) {
        uiHelper.attachTo(textureView)
    }

    fun setRunning(run: Boolean) {
        if (destroyed || run == running) return
        running = run
        if (run) {
            // After a mini-game or a while in the background, the time of day may have moved on (web `setPaused`).
            world.snapDaylight(walker.position)
            lastFrameNanos = 0L
            choreographer.postFrameCallback(this)
        } else {
            choreographer.removeFrameCallback(this)
        }
    }

    fun setAvatar(avatar: Avatar) {
        if (destroyed) return
        world.setAvatar(avatar)
        world.placeAvatar(walker.position, walker.heading)
    }

    /** The camera distance shown: the child's zoom, else the start distance. */
    private val cameraDistance: Double get() = sceneState.cameraDistance ?: startDistance

    /** The child dragged one finger [dxPx] pixels to the right: the camera turns, and stays turned while the avatar stands. */
    fun turnBy(dxPx: Float) {
        if (destroyed || width == 0) return
        heading = CameraHeading.dragged(heading, dxPx.toDouble(), width.toDouble())
        sceneState.cameraHeading = heading
        sceneState.manualHeading = true
    }

    /** The child spread two fingers by [scale] (< 1 when pinching them together). */
    fun zoomBy(scale: Float) {
        if (destroyed) return
        sceneState.cameraDistance = CameraZoom.zoomed(cameraDistance, scale.toDouble())
    }

    /** Starts walking for a new [order]; an order already being walked is ignored. */
    fun walk(order: WalkOrder) {
        if (order.id == currentOrder?.id) return
        currentOrder = order
        // Walking hands the camera's heading back to the automatic one.
        sceneState.manualHeading = false
        val from = walker.position
        val route = when (val target = order.target) {
            is WalkTarget.Stand -> IslandPlan.routeToStand(from, target.animal)
            is WalkTarget.Ground -> IslandPlan.routeToPoint(from, target.point)
            // Right and down on the screen, turned with the camera like on the web.
            is WalkTarget.Step -> IslandPlan.routeInDirection(
                from,
                CameraHeading.screenToGround(target.dx.toDouble(), target.dy.toDouble(), heading),
                KEY_STEP_DISTANCE,
            )
        }
        // An empty route (already there, or no way) finishes the order in the next frame.
        walker.follow(route)
    }

    /**
     * Challenge mode: shows the stands in [open] open (all of them when `null`), the others closed; the stands in
     * [celebrate] open with sparkles, a waking animal and fireworks. Like the web (`world.js`), the first
     * celebrated stand gets a look-over by the camera and opens when the camera is there (not when the system asks
     * for less motion).
     */
    fun setOpenStands(open: Set<Animal>?, celebrate: Set<Animal>) {
        if (destroyed) return
        val shown = open ?: Animal.entries.toSet()
        val looked = celebrate.firstOrNull()?.takeIf { !reducedMotion && it in shown }
        // A stand that closes again during its look-over is not opened by it.
        lookOver?.let { if (!it.opened && it.stand !in shown) lookOver = null }
        if (looked != null && looked != lookOver?.stand) {
            // A look-over still waiting for its stand opens that one at once.
            openLookedStand()
            lookOver = LookOver(looked, walker.position)
        }
        // The stand of a waiting look-over stays as it is until the camera is there, also when the island tells
        // again which stands are open (e.g. once the celebration has been reported).
        val waiting = lookOver?.takeIf { !it.opened }?.stand
        world.setOpenStands(if (waiting != null) shown - waiting else shown, celebrate - setOfNotNull(waiting))
    }

    /** The camera of the last rendered frame: what the finger sees when it touches down. */
    val shownCamera: CameraPose? get() = cameraPose

    /**
     * What is under the pixel ([x], [y]) of the view as seen by [camera] (by default the last rendered one); a stand
     * within [slackPx] still counts (see [IslandPicker.pickNear]).
     */
    fun pick(x: Float, y: Float, slackPx: List<Double>, camera: CameraPose? = cameraPose): Pick? {
        val pose = camera ?: return null
        if (width == 0 || height == 0) return null
        val w = width.toDouble()
        val h = height.toDouble()
        return IslandPicker.pickNear({ dx, dy -> pose.rayThrough(x + dx, y + dy, w, h) }, slackPx)
    }

    override fun doFrame(frameTimeNanos: Long) {
        if (!running) return
        choreographer.postFrameCallback(this)
        // Only one renderer draws the shared world; an older one (e.g. still leaving) keeps still.
        if (world.owner !== this) return
        val dt = if (lastFrameNanos == 0L) 0.0 else ((frameTimeNanos - lastFrameNanos) / 1e9).coerceIn(0.0, MAX_STEP)
        lastFrameNanos = frameTimeNanos
        update(dt)
        val chain = swapChain ?: return
        if (uiHelper.isReadyToRender && world.renderer.beginFrame(chain, frameTimeNanos)) {
            world.view.viewport = Viewport(0, 0, width, height)
            world.renderer.render(world.view)
            world.renderer.endFrame()
            if (!drawn && firstFrameFence == null) firstFrameFence = engine.createFence()
        }
        checkFirstFrame()
    }

    /**
     * The first frame on a new world compiles all shaders on the GPU, which takes a while after [doFrame] has
     * returned; a fence tells when it is really done, without waiting for it.
     */
    private fun checkFirstFrame() {
        val fence = firstFrameFence ?: return
        if (fence.wait(Fence.Mode.DONT_FLUSH, 0) != Fence.FenceStatus.CONDITION_SATISFIED) return
        engine.destroyFence(fence)
        firstFrameFence = null
        drawn = true
        onFirstFrame()
    }

    private fun update(dt: Double) {
        time += dt
        walker.step(dt)
        if (!walker.isWalking) {
            currentOrder?.let {
                currentOrder = null
                onWalkFinished(it)
            }
        }
        sceneState.avatarPose = AvatarPose(walker.position, walker.heading)
        world.placeAvatar(walker.position, walker.heading)

        heading = CameraHeading.next(heading, walker.position, dt, sceneState.manualHeading, walker.isWalking)
        sceneState.cameraHeading = heading
        val distance = cameraDistance
        focus = follow(focus, cameraGoal(walker.position, distance), dt, CameraRig.FOLLOW_SHARPNESS)
        val blend = lookOver(dt)
        if (width > 0 && height > 0) {
            val aspect = width.toDouble() / height
            val follow = rig.pose(focus, heading, aspect, coveredTopPx / height.toDouble(), distance)
            val pose = lookOver?.takeIf { blend > 0 }?.let { tour ->
                val stand = IslandLayout.stands.first { it.animal == tour.stand }
                val eye = StandLookOver.eye(stand.position, stand.visitPoint - stand.position, aspect)
                // On its way the camera climbs in an arc, so it flies over the trees.
                val flying = lerp(follow.eye, eye, blend) + Vec3(0.0, StandLookOver.arc(tour.time), 0.0)
                follow.copy(eye = flying, target = lerp(follow.target, StandLookOver.target(stand.position), blend))
            } ?: follow
            cameraPose = pose
            val camera = world.camera
            camera.setProjection(pose.verticalFovDegrees, pose.aspect, NEAR, FAR, Camera.Fov.VERTICAL)
            camera.setShift(0.0, pose.filamentShiftY)
            camera.lookAt(pose.eye.x, pose.eye.y, pose.eye.z, pose.target.x, pose.target.y, pose.target.z, 0.0, 1.0, 0.0)
            // Trees between the camera and what it looks at turn see-through: the avatar, or the stand on a look-over.
            val looked = lookOver?.let { tour -> IslandLayout.stands.first { it.animal == tour.stand }.position } ?: walker.position
            world.fadeTrees(pose.eye, looked, dt)
        }
        world.animate(time, walker.isWalking)
        world.updateDaylight(dt, walker.position)
    }

    private fun cameraGoal(avatar: GroundPoint, distance: Double) = avatar * CameraZoom.followFraction(distance)

    // --- Look-over to a stand that just opened (web `world.js`) ---------------------------------------------------

    /** A look-over to [stand], started with the avatar at [from]. */
    private class LookOver(val stand: Animal, val from: GroundPoint) {
        var time = 0.0
        var opened = false
    }

    /**
     * Moves the look-over on by [dt] and returns how far the camera is towards the stand (0..1). The stand opens
     * when the camera is there; walking ends the look-over at once (the stand then opens right away).
     */
    private fun lookOver(dt: Double): Double {
        val tour = lookOver ?: return 0.0
        tour.time += dt
        if (tour.time >= StandLookOver.FLY) openLookedStand()
        val walked = walker.position.distanceTo(tour.from) > StandLookOver.WALK_TOLERANCE
        if (walked || tour.time >= StandLookOver.LENGTH) {
            openLookedStand()
            lookOver = null
            return 0.0
        }
        return StandLookOver.blend(tour.time)
    }

    private fun openLookedStand() {
        val tour = lookOver ?: return
        if (tour.opened) return
        tour.opened = true
        world.celebrateOpening(tour.stand)
    }

    private fun lerp(a: Vec3, b: Vec3, t: Double) = a + (b - a) * t

    // --- Surface -------------------------------------------------------------------------------------------------

    override fun onNativeWindowChanged(surface: Surface) {
        swapChain?.let(engine::destroySwapChain)
        swapChain = engine.createSwapChain(surface, uiHelper.swapChainFlags)
    }

    override fun onDetachedFromSurface() {
        swapChain?.let {
            engine.destroySwapChain(it)
            // Make sure the surface is no longer used before it goes away.
            engine.flushAndWait()
            swapChain = null
        }
    }

    override fun onResized(width: Int, height: Int) {
        this.width = width
        this.height = height
    }

    /** Releases the surface; the [IslandWorld] stays for the next visit. */
    fun destroy() {
        if (destroyed) return
        // The island is left during a look-over: its stand opens now, so it is open on the next visit.
        openLookedStand()
        lookOver = null
        setRunning(false)
        destroyed = true
        uiHelper.detach()
        swapChain?.let {
            engine.destroySwapChain(it)
            engine.flushAndWait()
        }
        swapChain = null
        firstFrameFence?.let(engine::destroyFence)
        firstFrameFence = null
        if (world.owner === this) world.owner = null
    }

    private companion object {
        const val MAX_STEP = 0.1
        const val NEAR = 0.5
        const val FAR = 400.0
    }
}
