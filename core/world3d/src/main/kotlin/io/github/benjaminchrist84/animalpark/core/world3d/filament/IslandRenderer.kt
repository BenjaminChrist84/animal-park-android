package io.github.benjaminchrist84.animalpark.core.world3d.filament

import android.content.res.AssetManager
import android.util.Log
import android.view.Choreographer
import android.view.Surface
import android.view.TextureView
import com.google.android.filament.Camera
import com.google.android.filament.ColorGrading
import com.google.android.filament.Colors
import com.google.android.filament.Engine
import com.google.android.filament.EntityManager
import com.google.android.filament.Filament
import com.google.android.filament.IndirectLight
import com.google.android.filament.LightManager
import com.google.android.filament.PBRNeutralToneMapper
import com.google.android.filament.Renderer
import com.google.android.filament.Scene
import com.google.android.filament.SwapChain
import com.google.android.filament.View
import com.google.android.filament.Viewport
import com.google.android.filament.android.UiHelper
import com.google.android.filament.gltfio.AssetLoader
import com.google.android.filament.gltfio.FilamentAsset
import com.google.android.filament.gltfio.FilamentInstance
import com.google.android.filament.gltfio.Gltfio
import com.google.android.filament.gltfio.ResourceLoader
import com.google.android.filament.gltfio.UbershaderProvider
import io.github.benjaminchrist84.animalpark.core.model.Animal
import io.github.benjaminchrist84.animalpark.core.model.Avatar
import io.github.benjaminchrist84.animalpark.core.world3d.AvatarPose
import io.github.benjaminchrist84.animalpark.core.world3d.GroundPoint
import io.github.benjaminchrist84.animalpark.core.world3d.IslandLayout
import io.github.benjaminchrist84.animalpark.core.world3d.IslandSceneState
import io.github.benjaminchrist84.animalpark.core.world3d.WalkOrder
import io.github.benjaminchrist84.animalpark.core.world3d.WalkTarget
import io.github.benjaminchrist84.animalpark.core.world3d.math.CameraPose
import io.github.benjaminchrist84.animalpark.core.world3d.math.CameraRig
import io.github.benjaminchrist84.animalpark.core.world3d.math.IslandPicker
import io.github.benjaminchrist84.animalpark.core.world3d.math.KEY_STEP_DISTANCE
import io.github.benjaminchrist84.animalpark.core.world3d.math.Pick
import io.github.benjaminchrist84.animalpark.core.world3d.math.StandGeometry
import io.github.benjaminchrist84.animalpark.core.world3d.math.Vec3
import io.github.benjaminchrist84.animalpark.core.world3d.math.Walker
import io.github.benjaminchrist84.animalpark.core.world3d.math.Yaw
import io.github.benjaminchrist84.animalpark.core.world3d.math.follow
import io.github.benjaminchrist84.animalpark.core.world3d.math.plus
import io.github.benjaminchrist84.animalpark.core.world3d.math.times
import io.github.benjaminchrist84.animalpark.core.world3d.mesh.GlbFixes
import io.github.benjaminchrist84.animalpark.core.world3d.mesh.IslandModel
import io.github.benjaminchrist84.animalpark.core.world3d.park.IslandPlan
import java.nio.ByteBuffer
import kotlin.math.cos
import kotlin.math.sin

/**
 * Owns every Filament object of the island and draws it into a [TextureView].
 *
 * Lifecycle: created when the island enters composition, [setRunning] follows the lifecycle (frames are only
 * requested from the [Choreographer] while running), [destroy] releases everything when the composable leaves.
 * All calls happen on the main thread.
 */
internal class IslandRenderer(private val assets: AssetManager, private val sceneState: IslandSceneState, avatar: Avatar) :
    Choreographer.FrameCallback,
    UiHelper.RendererCallback {

    /** Called when the avatar reaches the target of a [WalkOrder]. */
    var onWalkFinished: (WalkOrder) -> Unit = {}

    private val engine = Engine.create()
    private val renderer = engine.createRenderer()
    private val scene = engine.createScene()
    private val view = engine.createView()
    private val cameraEntity = EntityManager.get().create()
    private val camera = engine.createCamera(cameraEntity)
    private val sun = EntityManager.get().create()
    private val indirectLight: IndirectLight
    private val colorGrading: ColorGrading
    private val uiHelper = UiHelper(UiHelper.ContextErrorPolicy.DONT_CHECK)
    private var swapChain: SwapChain? = null

    private val materialProvider = UbershaderProvider(engine)
    private val assetLoader = AssetLoader(engine, materialProvider, EntityManager.get())
    private val resourceLoaders = mutableMapOf<String, ResourceLoader>()
    private val loadedAssets = mutableListOf<FilamentAsset>()
    private val idlers = mutableListOf<Pair<FilamentInstance, Float>>()

    private var avatarAsset: FilamentAsset? = null
    private var avatarModel: Model? = null
    private var currentAvatar: Avatar? = null

    private val walker = Walker(sceneState.avatarPose.position, sceneState.avatarPose.heading)
    private var currentOrder: WalkOrder? = null
    private val rig = CameraRig()
    private var focus = cameraGoal(walker.position)
    private var cameraPose: CameraPose? = null
    private var width = 0
    private var height = 0

    private val choreographer = Choreographer.getInstance()
    private var running = false
    private var destroyed = false
    private var lastFrameNanos = 0L
    private var time = 0.0

    init {
        view.scene = scene
        view.camera = camera
        view.antiAliasing = View.AntiAliasing.FXAA
        view.isShadowingEnabled = true
        colorGrading = ColorGrading.Builder().toneMapper(PBRNeutralToneMapper()).build(engine)
        view.colorGrading = colorGrading
        camera.setExposure(APERTURE, SHUTTER_SPEED, ISO)

        renderer.clearOptions = Renderer.ClearOptions().apply {
            clearColor = doubleArrayOf(SKY[0].toDouble(), SKY[1].toDouble(), SKY[2].toDouble(), 1.0)
            clear = true
        }

        LightManager.Builder(LightManager.Type.SUN)
            .color(1.0f, 0.96f, 0.88f)
            .intensity(SUN_LUX)
            .direction(-0.35f, -1.0f, -0.55f)
            .sunAngularRadius(1.5f)
            .castShadows(true)
            .shadowOptions(LightManager.ShadowOptions().apply { mapSize = 2048 })
            .build(engine, sun)
        scene.addEntity(sun)

        // Ambient light from two spherical-harmonics bands: bright blue sky above, warmer green below.
        indirectLight = IndirectLight.Builder()
            .irradiance(2, ambientHarmonics())
            .intensity(AMBIENT_LUX)
            .build(engine)
        scene.indirectLight = indirectLight

        loadIsland()
        setAvatar(avatar)
        uiHelper.renderCallback = this
    }

    fun attachTo(textureView: TextureView) {
        uiHelper.attachTo(textureView)
    }

    fun setRunning(run: Boolean) {
        if (destroyed || run == running) return
        running = run
        if (run) {
            lastFrameNanos = 0L
            choreographer.postFrameCallback(this)
        } else {
            choreographer.removeFrameCallback(this)
        }
    }

    fun setAvatar(avatar: Avatar) {
        if (avatar == currentAvatar || destroyed) return
        currentAvatar = avatar
        avatarAsset?.let(::destroyAsset)
        val model = Model.forAvatar(avatar)
        avatarModel = model
        avatarAsset = loadModel(model.path)
        placeAvatar()
    }

    /** Starts walking for a new [order]; an order already being walked is ignored. */
    fun walk(order: WalkOrder) {
        if (order.id == currentOrder?.id) return
        currentOrder = order
        val from = walker.position
        val route = when (val target = order.target) {
            is WalkTarget.Stand -> IslandPlan.routeToStand(from, target.animal)
            is WalkTarget.Ground -> IslandPlan.routeToPoint(from, target.point)
            // The camera looks north, so right on the screen is east (+x) and down is south (+z).
            is WalkTarget.Step ->
                IslandPlan.routeInDirection(from, GroundPoint(target.dx.toDouble(), target.dy.toDouble()), KEY_STEP_DISTANCE)
        }
        // An empty route (already there, or no way) finishes the order in the next frame.
        walker.follow(route)
    }

    /** What is under the pixel ([x], [y]) of the view, using the last rendered camera. */
    fun pick(x: Float, y: Float): Pick? {
        val pose = cameraPose ?: return null
        if (width == 0 || height == 0) return null
        return IslandPicker.pick(pose.rayThrough(x.toDouble(), y.toDouble(), width.toDouble(), height.toDouble()))
    }

    override fun doFrame(frameTimeNanos: Long) {
        if (!running) return
        choreographer.postFrameCallback(this)
        val dt = if (lastFrameNanos == 0L) 0.0 else ((frameTimeNanos - lastFrameNanos) / 1e9).coerceIn(0.0, MAX_STEP)
        lastFrameNanos = frameTimeNanos
        update(dt)
        val chain = swapChain ?: return
        if (uiHelper.isReadyToRender && renderer.beginFrame(chain, frameTimeNanos)) {
            renderer.render(view)
            renderer.endFrame()
        }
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
        placeAvatar()

        focus = follow(focus, cameraGoal(walker.position), dt, CameraRig.FOLLOW_SHARPNESS)
        if (width > 0 && height > 0) {
            val pose = rig.pose(focus, width.toDouble() / height)
            cameraPose = pose
            camera.setProjection(
                pose.fovDegrees,
                pose.aspect,
                NEAR,
                FAR,
                if (pose.verticalFov) Camera.Fov.VERTICAL else Camera.Fov.HORIZONTAL,
            )
            camera.lookAt(pose.eye.x, pose.eye.y, pose.eye.z, pose.target.x, pose.target.y, pose.target.z, 0.0, 1.0, 0.0)
        }

        for ((instance, offset) in idlers) animate(instance, IDLE, time + offset)
        avatarAsset?.instance?.let { animate(it, if (walker.isWalking) WALK else IDLE, time) }
    }

    private fun cameraGoal(avatar: GroundPoint) = avatar * CameraRig.FOLLOW_FRACTION

    private fun placeAvatar() {
        val asset = avatarAsset ?: return
        val model = avatarModel ?: return
        setTransform(asset, model, walker.position, walker.heading)
    }

    // --- Loading -------------------------------------------------------------------------------------------------

    private fun loadIsland() {
        val island = assetLoader.createAsset(direct(IslandModel.build()))
        if (island == null) {
            Log.e(TAG, "Could not create the island asset")
        } else {
            finishLoading(island, resourceLoader("generated"))
        }

        for (stand in IslandLayout.stands) {
            val model = Model.forStand(stand.animal) ?: continue
            val asset = loadModel(model.path) ?: continue
            val yaw = stand.rotationY
            val offset = Yaw.rotate(0.0, StandGeometry.ANIMAL_Z, yaw)
            setTransform(asset, model, stand.position + offset, yaw)
            idlers += asset.instance to stand.angle.toFloat() / 90f
        }

        loadDecoration()
    }

    /** The Nature Kit models of the decoration plan, one instanced asset per model. */
    private fun loadDecoration() {
        for ((path, items) in IslandPlan.decoration.groupBy { it.path }) {
            val instances = arrayOfNulls<FilamentInstance>(items.size)
            val bytes = readAsset(path)?.let(GlbFixes::sceneRootFromParent) ?: continue
            val asset = assetLoader.createInstancedAsset(direct(bytes), instances)
            if (asset == null) {
                Log.e(TAG, "Could not load $path")
                continue
            }
            finishLoading(asset, resourceLoader(path.substringBeforeLast('/')))
            for ((instance, item) in instances.zip(items)) {
                if (instance == null) continue
                setTransform(instance.root, item.position, item.rotation, item.scale)
                recolorNature(instance)
                if (!item.shadow) {
                    val rm = engine.renderableManager
                    for (entity in instance.entities) {
                        if (rm.hasComponent(entity)) rm.setCastShadows(rm.getInstance(entity), false)
                    }
                }
            }
        }
    }

    private fun loadModel(path: String): FilamentAsset? {
        val bytes = readAsset(path) ?: return null
        val asset = assetLoader.createAsset(direct(bytes))
        if (asset == null) {
            Log.e(TAG, "Could not load $path")
            return null
        }
        finishLoading(asset, resourceLoader(path.substringBeforeLast('/')))
        return asset
    }

    /**
     * Each model folder has its own `Textures/colormap.png` under the same relative URI, so every folder gets its
     * own [ResourceLoader] to keep the textures apart.
     */
    private fun resourceLoader(folder: String): ResourceLoader = resourceLoaders.getOrPut(folder) {
        ResourceLoader(engine).also { loader ->
            if (folder != "generated") {
                readAsset("$folder/$COLORMAP", quiet = true)?.let { loader.addResourceData(COLORMAP, direct(it)) }
            }
        }
    }

    private fun finishLoading(asset: FilamentAsset, loader: ResourceLoader) {
        loader.loadResources(asset)
        asset.releaseSourceData()
        val rm = engine.renderableManager
        for (entity in asset.renderableEntities) {
            val instance = rm.getInstance(entity)
            rm.setCastShadows(instance, true)
            rm.setReceiveShadows(instance, true)
        }
        scene.addEntities(asset.entities)
        loadedAssets += asset
    }

    private fun recolorNature(instance: FilamentInstance) {
        for (material in instance.materialInstances) {
            // The Nature Kit files say metallic 1, which looks dark without reflections around: make them matte.
            material.setParameter("metallicFactor", 0f)
            material.setParameter("roughnessFactor", 0.9f)
            val color = NATURE_COLORS[material.name] ?: continue
            material.setParameter("baseColorFactor", Colors.RgbaType.SRGB, color[0], color[1], color[2], 1f)
        }
    }

    private fun readAsset(path: String, quiet: Boolean = false): ByteArray? = try {
        assets.open(path).use { it.readBytes() }
    } catch (e: java.io.IOException) {
        if (!quiet) Log.e(TAG, "Missing asset $path", e)
        null
    }

    private fun direct(bytes: ByteArray): ByteBuffer = ByteBuffer.allocateDirect(bytes.size).apply {
        put(bytes)
        flip()
    }

    // --- Transforms and animation --------------------------------------------------------------------------------

    private fun setTransform(asset: FilamentAsset, model: Model, position: GroundPoint, yaw: Double) {
        setTransform(asset.root, asset, model.height, position, yaw, y = 0.0)
    }

    /** Places [root] at [position], turned by [yaw] and scaled by [scale] (the model's own origin stays). */
    private fun setTransform(root: Int, position: Vec3, yaw: Double, scale: Double) {
        val c = cos(yaw)
        val sn = sin(yaw)
        val matrix = floatArrayOf(
            (c * scale).toFloat(), 0f, (-sn * scale).toFloat(), 0f,
            0f, scale.toFloat(), 0f, 0f,
            (sn * scale).toFloat(), 0f, (c * scale).toFloat(), 0f,
            position.x.toFloat(), position.y.toFloat(), position.z.toFloat(), 1f,
        )
        val tm = engine.transformManager
        tm.setTransform(tm.getInstance(root), matrix)
    }

    /** Places [root] so the model stands at [position] with its feet at [y], [height] units tall, turned by [yaw]. */
    private fun setTransform(root: Int, asset: FilamentAsset, height: Double, position: GroundPoint, yaw: Double, y: Double) {
        val box = asset.boundingBox
        val half = box.halfExtent
        val modelHeight = (2 * half[1]).takeIf { it > 0f } ?: 1f
        val s = height / modelHeight
        val bottom = box.center[1] - half[1]
        val c = cos(yaw)
        val sn = sin(yaw)
        // Column-major: rotation around y and uniform scale, then the translation (feet on the ground).
        val matrix = floatArrayOf(
            (c * s).toFloat(), 0f, (-sn * s).toFloat(), 0f,
            0f, s.toFloat(), 0f, 0f,
            (sn * s).toFloat(), 0f, (c * s).toFloat(), 0f,
            position.x.toFloat(), (y - bottom * s).toFloat(), position.z.toFloat(), 1f,
        )
        val tm = engine.transformManager
        tm.setTransform(tm.getInstance(root), matrix)
    }

    private fun animate(instance: FilamentInstance, name: String, seconds: Double) {
        val animator = instance.animator
        for (i in 0 until animator.animationCount) {
            if (animator.getAnimationName(i) == name) {
                val duration = animator.getAnimationDuration(i).takeIf { it > 0f } ?: return
                animator.applyAnimation(i, (seconds % duration).toFloat())
                animator.updateBoneMatrices()
                return
            }
        }
    }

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
        view.viewport = Viewport(0, 0, width, height)
    }

    // --- Teardown ------------------------------------------------------------------------------------------------

    private fun destroyAsset(asset: FilamentAsset) {
        scene.removeEntities(asset.entities)
        assetLoader.destroyAsset(asset)
        loadedAssets -= asset
        if (asset == avatarAsset) avatarAsset = null
    }

    fun destroy() {
        if (destroyed) return
        setRunning(false)
        destroyed = true
        uiHelper.detach()
        swapChain?.let(engine::destroySwapChain)
        swapChain = null

        loadedAssets.toList().forEach(::destroyAsset)
        idlers.clear()
        materialProvider.destroyMaterials()
        materialProvider.destroy()
        assetLoader.destroy()
        resourceLoaders.values.forEach(ResourceLoader::destroy)
        resourceLoaders.clear()

        scene.remove(sun)
        engine.destroyEntity(sun)
        engine.destroyIndirectLight(indirectLight)
        engine.destroyColorGrading(colorGrading)
        engine.destroyRenderer(renderer)
        engine.destroyView(view)
        engine.destroyScene(scene)
        engine.destroyCameraComponent(cameraEntity)
        EntityManager.get().destroy(cameraEntity)
        EntityManager.get().destroy(sun)
        engine.destroy()
    }

    /** A Kenney model and how tall it stands on the island. */
    private data class Model(val path: String, val height: Double) {
        companion object {
            fun forAvatar(avatar: Avatar) = when (avatar) {
                Avatar.GIRL -> Model("models/characters/character-female-b.glb", 1.45)
                Avatar.BOY -> Model("models/characters/character-male-f.glb", 1.45)
                Avatar.CAT -> Model("models/pets/animal-cat.glb", 1.15)
                Avatar.FOX -> Model("models/pets/animal-fox.glb", 1.15)
            }

            /** Grown-up animals with a Kenney model; the others are placeholders in [IslandModel]. */
            fun forStand(animal: Animal) = when (animal) {
                Animal.FOX -> Model("models/pets/animal-fox.glb", 1.8)
                Animal.BEE -> Model("models/pets/animal-bee.glb", 1.8)
                Animal.RABBIT -> Model("models/pets/animal-bunny.glb", 1.9)
                Animal.BEAR -> Model("models/pets/animal-polar.glb", 1.8)
                else -> null
            }
        }
    }

    private companion object {
        init {
            Filament.init()
            Gltfio.init()
        }

        const val TAG = "IslandRenderer"
        const val COLORMAP = "Textures/colormap.png"
        const val IDLE = "idle"
        const val WALK = "walk"
        const val MAX_STEP = 0.1
        const val NEAR = 0.5
        const val FAR = 400.0

        // Sunny-day exposure (EV100 ≈ 15) with a matching sun and sky.
        const val APERTURE = 16f
        const val SHUTTER_SPEED = 1f / 125f
        const val ISO = 100f
        const val SUN_LUX = 100_000f
        const val AMBIENT_LUX = 35_000f

        /** Clear colour (linear) behind the sea's horizon. */
        val SKY = floatArrayOf(0.28f, 0.65f, 1.0f)

        /** Kenney Nature Kit colours replaced for a sunny island (sRGB). */
        val NATURE_COLORS = mapOf(
            "leafsGreen" to floatArrayOf(0.36f, 0.74f, 0.24f),
            "woodBark" to floatArrayOf(0.58f, 0.38f, 0.22f),
        )

        /** Two SH bands in Filament's pre-scaled form: constant term and the y (up/down) term. */
        fun ambientHarmonics(): FloatArray {
            val sky = floatArrayOf(0.62f, 0.78f, 1.0f)
            val ground = floatArrayOf(0.55f, 0.6f, 0.42f)
            val sh = FloatArray(4 * 3)
            for (i in 0..2) {
                sh[i] = (sky[i] + ground[i]) / 2f
                sh[3 + i] = (sky[i] - ground[i]) / 2f
            }
            return sh
        }
    }
}
