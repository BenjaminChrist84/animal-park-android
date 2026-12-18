package io.github.benjaminchrist84.animalpark.core.world3d.filament

import android.content.res.AssetManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.os.SystemClock
import android.util.Log
import com.google.android.filament.Camera
import com.google.android.filament.ColorGrading
import com.google.android.filament.Colors
import com.google.android.filament.Engine
import com.google.android.filament.EntityManager
import com.google.android.filament.Filament
import com.google.android.filament.LightManager
import com.google.android.filament.MaterialInstance
import com.google.android.filament.PBRNeutralToneMapper
import com.google.android.filament.Renderer
import com.google.android.filament.Scene
import com.google.android.filament.View
import com.google.android.filament.Viewport
import com.google.android.filament.gltfio.AssetLoader
import com.google.android.filament.gltfio.FilamentAsset
import com.google.android.filament.gltfio.FilamentInstance
import com.google.android.filament.gltfio.Gltfio
import com.google.android.filament.gltfio.ResourceLoader
import com.google.android.filament.gltfio.UbershaderProvider
import io.github.benjaminchrist84.animalpark.core.model.Animal
import io.github.benjaminchrist84.animalpark.core.model.Avatar
import io.github.benjaminchrist84.animalpark.core.world3d.GroundPoint
import io.github.benjaminchrist84.animalpark.core.world3d.IslandDaylight
import io.github.benjaminchrist84.animalpark.core.world3d.IslandLayout
import io.github.benjaminchrist84.animalpark.core.world3d.StandPlacement
import io.github.benjaminchrist84.animalpark.core.world3d.daylight.DayNight
import io.github.benjaminchrist84.animalpark.core.world3d.math.CameraHeading
import io.github.benjaminchrist84.animalpark.core.world3d.math.CameraRig
import io.github.benjaminchrist84.animalpark.core.world3d.math.StandGeometry
import io.github.benjaminchrist84.animalpark.core.world3d.math.TreeFade
import io.github.benjaminchrist84.animalpark.core.world3d.math.Vec3
import io.github.benjaminchrist84.animalpark.core.world3d.math.Yaw
import io.github.benjaminchrist84.animalpark.core.world3d.math.plus
import io.github.benjaminchrist84.animalpark.core.world3d.math.times
import io.github.benjaminchrist84.animalpark.core.world3d.mesh.Affine
import io.github.benjaminchrist84.animalpark.core.world3d.mesh.AnimalChild
import io.github.benjaminchrist84.animalpark.core.world3d.mesh.BearColors
import io.github.benjaminchrist84.animalpark.core.world3d.mesh.ClosedStand
import io.github.benjaminchrist84.animalpark.core.world3d.mesh.Fireworks
import io.github.benjaminchrist84.animalpark.core.world3d.mesh.GlbFixes
import io.github.benjaminchrist84.animalpark.core.world3d.mesh.GrownUpAnimals
import io.github.benjaminchrist84.animalpark.core.world3d.mesh.IslandModel
import io.github.benjaminchrist84.animalpark.core.world3d.mesh.Motion
import io.github.benjaminchrist84.animalpark.core.world3d.mesh.StandLock
import io.github.benjaminchrist84.animalpark.core.world3d.park.DecorationItem
import io.github.benjaminchrist84.animalpark.core.world3d.park.IslandPlan
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import java.nio.ByteBuffer
import kotlin.math.cos
import kotlin.math.sin

/**
 * The island's Filament world: engine, scene, lights and every loaded model. It is built once per process and
 * kept while the app runs, so coming back to the island (from a mini-game, after a rotation) does not load the
 * models again and, above all, does not compile the shaders again: on a new [Engine] the first frame alone took
 * 1.5–5 s on the emulator. Only the surface (swap chain) belongs to an [IslandRenderer] and goes with it.
 *
 * Reading and building the model files happens off the main thread ([obtain]); the Filament objects are created
 * on the main thread, where all calls to this class happen.
 */
internal class IslandWorld private constructor(private val files: ModelFiles) {
    val engine: Engine = Engine.create()
    val renderer: Renderer = engine.createRenderer()
    val view: View = engine.createView()
    private val scene: Scene = engine.createScene()
    private val cameraEntity = EntityManager.get().create()
    val camera: Camera = engine.createCamera(cameraEntity)
    private val sun = EntityManager.get().create()

    private val materialProvider = UbershaderProvider(engine)
    private val assetLoader = AssetLoader(engine, materialProvider, EntityManager.get())
    private val resourceLoaders = mutableMapOf<String, ResourceLoader>()
    private val idlers = mutableListOf<Pair<FilamentInstance, Float>>()

    // --- Challenge mode: closed stands and the fireworks when one opens (ClosedStand, Fireworks) ---
    private val locks: Map<Animal, StandLock> = IslandLayout.stands.associate { it.animal to StandLock() }
    private val fireworks = Fireworks()

    /** The Kenney model of each stand's animal, placed again with a pose while it sleeps or wakes. */
    private val standAnimals = HashMap<Animal, StandAnimal>()

    /** The sleeper nodes of the code-built animals, which nod while their stand is closed. */
    private val figureNodes = HashMap<Animal, Int>()

    /** The idle movement of each code-built animal, run in slow motion while it sleeps. */
    private var animalMotions: Map<Animal, Motion> = emptyMap()

    /** The materials whose colour changes (the chameleon's skin), by name. */
    private val animatedMaterials = HashMap<String, List<MaterialInstance>>()

    /** The trees that turn see-through while they hide the avatar or a looked-at stand ([fadeTrees]). */
    private val fadingTrees = mutableListOf<FadingTree>()

    /** Animals not in their resting pose at the moment, so they are put back once. */
    private val posed = HashSet<Animal>()
    private var lastTime = -1.0

    /** Called as each firework rocket goes up, for its sound. */
    var onFirework: () -> Unit = {}
    private var motions: List<Motion> = emptyList()
    private val movingNodes = HashMap<String, Int>()
    private val matrix = FloatArray(16)

    private var avatarAsset: FilamentAsset? = null
    private var avatarModel: Model? = null
    private var currentAvatar: Avatar? = null

    /** The code-built head and tail of an animal child avatar (cat, fox), hung onto the bones of its body. */
    private var animalChildAsset: FilamentAsset? = null
    private var animalChildTail = 0
    private var tailPhase = 0.0

    private var warmedUp = false

    /** Sun, moon, ambient light, lamps and glow by the time of day (web `daynight.js`). */
    private val lights = IslandLights(engine, scene, renderer, view, sun)
    private var dayNight = DayNight(IslandDaylight.clock)

    /** The [IslandRenderer] that draws the world at the moment; a new one takes over from an old one. */
    var owner: Any? = null

    init {
        val start = SystemClock.elapsedRealtime()
        view.scene = scene
        view.camera = camera
        view.antiAliasing = View.AntiAliasing.FXAA
        view.isShadowingEnabled = true
        view.colorGrading = ColorGrading.Builder().toneMapper(PBRNeutralToneMapper()).build(engine)
        camera.setExposure(APERTURE, SHUTTER_SPEED, ISO)

        renderer.clearOptions = Renderer.ClearOptions().apply { clear = true }

        // The sun by day, the moon by night; colour, direction and intensity follow the clock (IslandLights).
        LightManager.Builder(LightManager.Type.SUN)
            .color(1.0f, 0.96f, 0.88f)
            .intensity(IslandLights.SUN_LUX.toFloat())
            .direction(-0.35f, -1.0f, -0.55f)
            .sunAngularRadius(1.5f)
            .castShadows(true)
            .shadowOptions(LightManager.ShadowOptions().apply { mapSize = 2048 })
            .build(engine, sun)
        scene.addEntity(sun)

        loadIsland()
        updateDaylight(0.0, IslandLayout.AVATAR_START)
        Log.i(TAG, "World built in ${SystemClock.elapsedRealtime() - start} ms")
    }

    fun setAvatar(avatar: Avatar) {
        if (avatar == currentAvatar) return
        currentAvatar = avatar
        avatarAsset?.let(::destroyAsset)
        animalChildAsset?.let(::destroyAsset)
        animalChildAsset = null
        val model = Model.forAvatar(avatar)
        avatarModel = model
        avatarAsset = loadModel(model)
        if (AnimalChild.isAnimalChild(avatar)) avatarAsset?.let { dressAnimalChild(it, avatar) }
    }

    /**
     * Turns the girl's body into an animal child (web `animalChild.js`): its atlas is already repainted
     * ([Model.forAvatar]); the human head goes, the animal head sits on the head bone and the tail on the torso bone.
     */
    private fun dressAnimalChild(body: FilamentAsset, avatar: Avatar) {
        body.getFirstEntityByName(AnimalChild.HUMAN_HEAD).takeIf { it != 0 }?.let(scene::remove)
        val bytes = files.animalChildren[avatar] ?: return
        val parts = assetLoader.createAsset(direct(bytes)) ?: return
        finishLoading(parts, resourceLoader("generated"))
        animalChildAsset = parts
        val tm = engine.transformManager
        for ((node, bone) in listOf(AnimalChild.HEAD_NODE to AnimalChild.HEAD_BONE, AnimalChild.TAIL_NODE to AnimalChild.TORSO_BONE)) {
            val child = parts.getFirstEntityByName(node)
            val parent = body.getFirstEntityByName(bone)
            if (child == 0 || parent == 0) {
                Log.e(TAG, "Animal child node $node or bone $bone not found")
                continue
            }
            tm.setParent(tm.getInstance(child), tm.getInstance(parent))
        }
        animalChildTail = parts.getFirstEntityByName(AnimalChild.TAIL_NODE)
    }

    fun placeAvatar(position: GroundPoint, heading: Double) {
        val asset = avatarAsset ?: return
        val model = avatarModel ?: return
        setTransform(asset, model, position, heading)
    }

    /**
     * Plays the idle animation of the stand animals, moves the code-built moving parts (squirrel, decoration) and
     * plays the avatar's idle or walk animation at [time] seconds.
     */
    fun animate(time: Double, walking: Boolean) {
        val dt = if (lastTime < 0) 0.0 else (time - lastTime).coerceIn(0.0, 0.1)
        lastTime = time
        for ((instance, offset) in idlers) animate(instance, IDLE, time + offset)
        animateStands(dt, time)
        val tm = engine.transformManager
        for (motion in motions) {
            motion.update(time) { name, local ->
                val entity = movingNodes[name] ?: return@update
                local.columnMajorInto(matrix)
                // Instances can change when other components are created, so look it up each time.
                tm.setTransform(tm.getInstance(entity), matrix)
            }
        }
        avatarAsset?.instance?.let { animate(it, if (walking) WALK else IDLE, time) }
        if (animalChildAsset != null && animalChildTail != 0) {
            // The tail sways slowly when standing and livelier when walking.
            tailPhase += dt * (if (walking) AnimalChild.WALK_SWAY else 1.0)
            AnimalChild.tailSway(tailPhase).columnMajorInto(matrix)
            tm.setTransform(tm.getInstance(animalChildTail), matrix)
        }
    }

    /**
     * Moves the light of the time of day on by [dt] seconds and shows it; the stand light hangs at the stand the
     * avatar at [avatar] is near.
     */
    fun updateDaylight(dt: Double, avatar: GroundPoint) {
        // A debug build may have set another clock (IslandDaylight.useDebugClock).
        if (dayNight.clock !== IslandDaylight.clock) dayNight = DayNight(IslandDaylight.clock)
        dayNight.update(dt)
        lights.apply(dayNight.state, avatar, dt)
    }

    /** Jumps to the light of the current time, for example after a mini-game. */
    fun snapDaylight(avatar: GroundPoint) {
        dayNight.snap()
        lights.apply(dayNight.state, avatar, 0.0)
    }

    /**
     * Draws one frame into an off-screen swap chain, so the GPU compiles the shaders before the island is shown.
     * Does nothing once a renderer draws the world.
     */
    fun warmUp() {
        if (warmedUp || owner != null) return
        warmedUp = true
        val start = SystemClock.elapsedRealtime()
        val chain = engine.createSwapChain(WARM_UP_WIDTH, WARM_UP_HEIGHT, 0L)
        val aspect = WARM_UP_WIDTH.toDouble() / WARM_UP_HEIGHT
        val pose = CameraRig().pose(IslandLayout.AVATAR_START * CameraRig.FOLLOW_FRACTION, CameraHeading.START, aspect)
        camera.setProjection(pose.verticalFovDegrees, aspect, 0.5, 400.0, Camera.Fov.VERTICAL)
        camera.lookAt(pose.eye.x, pose.eye.y, pose.eye.z, pose.target.x, pose.target.y, pose.target.z, 0.0, 1.0, 0.0)
        view.viewport = Viewport(0, 0, WARM_UP_WIDTH, WARM_UP_HEIGHT)
        // A blended tree copy in view, so the shader of fading trees is compiled too.
        val probe = fadingTrees.firstOrNull()
        probe?.let {
            setTransform(it.blended.root, pose.target, 0.0, it.item.scale)
            scene.addEntities(it.blended.entities)
        }
        // Once with the evening lamps in view and once without, so the shaders of both cases are compiled.
        for (lamps in listOf(true, false)) {
            lights.setLampsInScene(lamps)
            if (renderer.beginFrame(chain, System.nanoTime())) {
                renderer.render(view)
                renderer.endFrame()
            }
        }
        lights.setLampsInScene(true)
        probe?.let {
            scene.removeEntities(it.blended.entities)
            setTransform(it.blended.root, it.item.position, it.item.rotation, it.item.scale)
        }
        // Queued after the frame: the swap chain goes once the frame is done.
        engine.destroySwapChain(chain)
        Log.i(TAG, "Warm-up frame queued in ${SystemClock.elapsedRealtime() - start} ms")
    }

    // --- Loading -------------------------------------------------------------------------------------------------

    private fun loadIsland() {
        val island = assetLoader.createAsset(direct(files.island.bytes))
        if (island == null) {
            Log.e(TAG, "Could not create the island asset")
        } else {
            finishLoading(island, resourceLoader("generated"))
            findMovingNodes(island)
            lights.findGlowing(island.instance.materialInstances)
        }

        for (stand in IslandLayout.stands) {
            val model = Model.forStand(stand) ?: continue
            val asset = loadModel(model) ?: continue
            val yaw = stand.rotationY
            val offset = Yaw.rotate(0.0, StandGeometry.ANIMAL_Z, yaw)
            setTransform(asset, model, stand.position + offset, yaw)
            idlers += asset.instance to stand.angle.toFloat() / 90f
            standAnimals[stand.animal] = StandAnimal(asset, model, stand.position + offset, yaw, stand.angle.toFloat() / 90f)
            // Like the web's model slots: the code-built stand-in goes once the model is there.
            if (island != null && stand.animal in IslandModel.cubePetAnimals) {
                val placeholder = island.getFirstEntityByName(IslandModel.placeholderNode(stand.animal))
                if (placeholder != 0) scene.remove(placeholder)
            }
        }

        if (island != null) {
            for (animal in GrownUpAnimals.codeBuilt) {
                val entity = island.getFirstEntityByName(GrownUpAnimals.sleeperNode(animal))
                if (entity != 0) figureNodes[animal] = entity
            }
            val names = GrownUpAnimals.animatedMaterials.values.map { it.first }.toSet()
            for (material in island.instance.materialInstances) {
                if (material.name in names) animatedMaterials[material.name] = animatedMaterials[material.name].orEmpty() + material
            }
        }

        loadDecoration()
    }

    // --- Challenge mode ------------------------------------------------------------------------------------------

    /**
     * Shows the stands in [open] open and all others closed (challenge mode). The stands in [celebrate] open with
     * sparkles, a waking animal and fireworks (also when they are not shown closed yet); all others change at once.
     */
    fun setOpenStands(open: Set<Animal>, celebrate: Set<Animal> = emptySet()) {
        for (stand in IslandLayout.stands) {
            val lock = locks.getValue(stand.animal)
            val shouldOpen = stand.animal in open
            when {
                shouldOpen && stand.animal in celebrate -> celebrateOpening(stand)
                shouldOpen && lock.isOpening -> Unit
                lock.closed != !shouldOpen || lock.isOpening -> lock.setClosed(!shouldOpen)
            }
        }
    }

    /** Opens [animal]'s stand with sparkles, a waking animal and fireworks; the other stands stay as they are. */
    fun celebrateOpening(animal: Animal) {
        celebrateOpening(IslandLayout.stands.first { it.animal == animal })
    }

    private fun celebrateOpening(stand: StandPlacement) {
        val lock = locks.getValue(stand.animal)
        if (!lock.closed && !lock.isOpening) lock.setClosed(true)
        lock.celebrateOpening(effects(stand))
    }

    private fun effects(stand: StandPlacement) = object : StandLock.Effects {
        private fun world(x: Double, y: Double, z: Double): Vec3 {
            val p = stand.position + Yaw.rotate(x, z, stand.rotationY)
            return Vec3(p.x, y, p.z)
        }

        override fun sparkle() {
            val right = Yaw.rotate(1.0, 0.0, stand.rotationY)
            fireworks.sparkle(world(0.0, 2.4, 0.0), Vec3(right.x, 0.0, right.z))
        }

        override fun fireworks() {
            val colors = listOf(IslandModel.roofColors.getValue(stand.animal), 0xfff8ec)
            fireworks.launch(world(0.0, 4.3, -0.8), colors, StandLock.FIREWORKS_DELAY) { onFirework() }
        }
    }

    /** Runs the locks, poses the sleeping or waking animals and moves the closed parts and the sparks. */
    private fun animateStands(dt: Double, time: Double) {
        val tm = engine.transformManager
        val set: (String, Affine) -> Unit = { name, local ->
            val entity = movingNodes[name]
            if (entity != null) {
                local.columnMajorInto(matrix)
                tm.setTransform(tm.getInstance(entity), matrix)
            }
        }
        for (stand in IslandLayout.stands) {
            val animal = stand.animal
            val lock = locks.getValue(animal)
            lock.update(dt, effects(stand))
            ClosedStand.transforms(animal, lock, time, zLift(stand), set)
            // The animal's own idle movement, in slow motion while it sleeps.
            val t = lock.animationTime(dt, time)
            animalMotions[animal]?.let { motion ->
                motion.update(t, set)
                motion.colors(t) { name, r, g, b ->
                    animatedMaterials[name]?.forEach { it.setParameter("baseColorFactor", Colors.RgbaType.LINEAR, r, g, b, 1f) }
                }
            }
            val standAnimal = standAnimals[animal]
            if (standAnimal != null && lock.sleep > 0) animate(standAnimal.asset.instance, IDLE, t + standAnimal.offset)
            val idle = GrownUpAnimals.kenneyIdle(animal, t)
            val pose = lock.pose(time)
            if (pose.isRest && animal !in posed && idle == null) continue
            if (pose.isRest) posed -= animal else posed += animal
            standAnimal?.let { placeStandAnimal(it, pose, idle) }
            figureNodes[animal]?.let { entity ->
                pose.around(ClosedStand.animalPivot(stand)).columnMajorInto(matrix)
                tm.setTransform(tm.getInstance(entity), matrix)
            }
        }
        if (fireworks.isActive || sparksShown) {
            fireworks.update(dt)
            fireworks.transforms(time, set)
            sparksShown = fireworks.isActive
        }
    }

    private var sparksShown = false

    /** Taller animals dream a little higher (web `createZzz`). */
    private fun zLift(stand: StandPlacement) = maxOf(0.0, stand.animalHeight - 0.5) * 0.3

    /**
     * Places a stand's Kenney animal like [setTransform], nodding, breathing or hopping by [pose] around its feet, and
     * moved by its own [idle] movement (the rabbit's hops, the bee's hovering).
     */
    private fun placeStandAnimal(standAnimal: StandAnimal, pose: ClosedStand.Pose, idle: Affine?) {
        val (asset, model, position, yaw) = standAnimal
        val box = asset.boundingBox
        val half = box.halfExtent
        val modelHeight = (2 * half[1]).takeIf { it > 0f } ?: 1f
        val s = model.height / modelHeight
        val bottom = box.center[1] - half[1]
        val world = Affine.translation(position.x, 0.0, position.z) * Affine.rotationY(yaw) *
            pose.around(Vec3(0.0, model.feet, 0.0)) * Affine.translation(0.0, model.feet, 0.0) * (idle ?: Affine.IDENTITY) *
            Affine.translation(0.0, -bottom * s, 0.0) * Affine.scale(s, s, s)
        world.columnMajorInto(matrix)
        val tm = engine.transformManager
        tm.setTransform(tm.getInstance(asset.root), matrix)
    }

    private data class StandAnimal(
        val asset: FilamentAsset,
        val model: Model,
        val position: GroundPoint,
        val yaw: Double,
        val offset: Float,
    )

    /** The Nature Kit models of the decoration plan, one instanced asset per model. */
    private fun loadDecoration() {
        for ((path, items) in IslandPlan.decoration.groupBy { it.path }) {
            val instances = arrayOfNulls<FilamentInstance>(items.size)
            val bytes = files.models[path] ?: continue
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
            loadFadingTrees(path, instances.zip(items).filter { it.second.fades })
        }
    }

    /**
     * Trees that may hide the avatar get a second, blended copy that is shown instead while they fade (gltfio's
     * opaque materials cannot fade): see [fadeTrees].
     */
    private fun loadFadingTrees(path: String, trees: List<Pair<FilamentInstance?, DecorationItem>>) {
        if (trees.isEmpty()) return
        val bytes = files.blendedModels[path] ?: return
        val copies = arrayOfNulls<FilamentInstance>(trees.size)
        val asset = assetLoader.createInstancedAsset(direct(bytes), copies) ?: run {
            Log.e(TAG, "Could not load the blended $path")
            return
        }
        finishLoading(asset, resourceLoader(path.substringBeforeLast('/')))
        for ((copy, tree) in copies.zip(trees)) {
            val (opaque, item) = tree
            if (copy == null || opaque == null) continue
            scene.removeEntities(copy.entities)
            setTransform(copy.root, item.position, item.rotation, item.scale)
            recolorNature(copy, alpha = 1f)
            fadingTrees += FadingTree(opaque, copy, item)
        }
    }

    /** A tree that turns see-through while it hides what the camera looks at, by showing its [blended] copy. */
    private class FadingTree(val opaque: FilamentInstance, val blended: FilamentInstance, val item: DecorationItem) {
        val position = GroundPoint(item.position.x, item.position.z)
        var opacity = 1.0
        var showsBlended = false
    }

    /**
     * Fades the trees that stand between the camera at [camera] and [target] (the avatar, or the stand of a
     * look-over) over [dt] seconds, like the web's `fadeTrees` ([TreeFade]).
     */
    fun fadeTrees(camera: Vec3, target: GroundPoint, dt: Double) {
        val eye = GroundPoint(camera.x, camera.z)
        for (tree in fadingTrees) {
            val opacity = TreeFade.next(tree.opacity, TreeFade.hides(eye, target, tree.position), dt)
            if (opacity == tree.opacity) continue
            tree.opacity = opacity
            val blended = opacity < 1.0
            if (blended != tree.showsBlended) {
                tree.showsBlended = blended
                scene.removeEntities(if (blended) tree.opaque.entities else tree.blended.entities)
                scene.addEntities(if (blended) tree.blended.entities else tree.opaque.entities)
            }
            if (blended) recolorNature(tree.blended, alpha = opacity.toFloat())
        }
    }

    /** The entities of the island's nodes that move (see [IslandModel.Built.motions]), by name. */
    private fun findMovingNodes(island: FilamentAsset) {
        motions = files.island.motions
        animalMotions = files.island.animals
        val names = mutableSetOf<String>()
        // Collect the names the motions set, by running them once.
        for (motion in motions + animalMotions.values) motion.update(0.0) { name, _ -> names += name }
        for (stand in IslandLayout.stands) GrownUpAnimals.nodes(stand).forEach { names += it.name }
        for (stand in IslandLayout.stands) {
            ClosedStand.nodes(stand).forEach { names += it.name }
        }
        Fireworks.nodes().forEach { names += it.name }
        for (name in names) {
            val entity = island.getFirstEntityByName(name)
            if (entity == 0) {
                Log.e(TAG, "Moving node $name not found")
                continue
            }
            movingNodes[name] = entity
        }
    }

    private fun loadModel(model: Model): FilamentAsset? {
        val bytes = files.models[model.path] ?: return null
        val asset = assetLoader.createAsset(direct(bytes))
        if (asset == null) {
            Log.e(TAG, "Could not load ${model.path}")
            return null
        }
        finishLoading(asset, resourceLoader(model.atlas))
        return asset
    }

    /**
     * Each model folder has its own `Textures/colormap.png` under the same relative URI, so every folder gets its
     * own [ResourceLoader] to keep the textures apart.
     */
    private fun resourceLoader(folder: String): ResourceLoader = resourceLoaders.getOrPut(folder) {
        ResourceLoader(engine).also { loader ->
            files.colormaps[folder]?.let { loader.addResourceData(COLORMAP, direct(it)) }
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
    }

    private fun destroyAsset(asset: FilamentAsset) {
        scene.removeEntities(asset.entities)
        assetLoader.destroyAsset(asset)
        if (asset == avatarAsset) avatarAsset = null
        if (asset == animalChildAsset) animalChildAsset = null
    }

    /** [alpha] is set on the blended copies of fading trees, whose other materials are white in the files. */
    private fun recolorNature(instance: FilamentInstance, alpha: Float? = null) {
        for (material in instance.materialInstances) {
            // The Nature Kit files say metallic 1, which looks dark without reflections around: make them matte.
            material.setParameter("metallicFactor", 0f)
            material.setParameter("roughnessFactor", 0.9f)
            val color = NATURE_COLORS[material.name] ?: if (alpha != null) WHITE else continue
            material.setParameter("baseColorFactor", Colors.RgbaType.SRGB, color[0], color[1], color[2], alpha ?: 1f)
        }
    }

    // --- Transforms and animation --------------------------------------------------------------------------------

    private fun setTransform(asset: FilamentAsset, model: Model, position: GroundPoint, yaw: Double) {
        setTransform(asset.root, asset, model.height, position, yaw, y = model.feet)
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

    /**
     * A Kenney model and how tall it stands on the island; [atlas] names the colour atlas it is loaded with (its
     * folder, or a recoloured copy).
     */
    private data class Model(
        val path: String,
        val height: Double,
        val atlas: String = path.substringBeforeLast('/'),
        /** Where its feet are: on the ground, or behind the counter at the stand's animal height. */
        val feet: Double = 0.0,
    ) {
        companion object {
            fun forAvatar(avatar: Avatar) = when (avatar) {
                Avatar.GIRL -> Model("models/characters/character-female-b.glb", HUMAN_HEIGHT)
                Avatar.BOY -> Model("models/characters/character-male-f.glb", HUMAN_HEIGHT)
                // Animal children walk upright on the girl's body, a little smaller (AnimalChild).
                Avatar.CAT, Avatar.FOX -> Model(
                    AnimalChild.BODY_PATH,
                    HUMAN_HEIGHT * AnimalChild.SCALE / 2,
                    atlas = animalChildAtlas(avatar),
                )
            }

            private const val HUMAN_HEIGHT = 1.45

            /** The girl's colour atlas repainted for an animal child ([AnimalChild.repaintAtlas]). */
            fun animalChildAtlas(avatar: Avatar) = "models/characters#${avatar.id}"

            /**
             * Grown-up animals with a Kenney model; the others are built in code ([GrownUpAnimals]). Like on the
             * web, they stand behind the counter at the stand's animal height (web `animalHeight`, the bear 0.35 on
             * its step), the rabbit on its carrot crate, the bee hovering.
             */
            fun forStand(stand: StandPlacement): Model? {
                val feet = stand.animalHeight
                return when (stand.animal) {
                    Animal.FOX -> Model("models/pets/animal-fox.glb", 1.8, feet = feet)
                    Animal.BEE -> Model("models/pets/animal-bee.glb", 1.8, feet = feet)
                    Animal.RABBIT -> Model("models/pets/animal-bunny.glb", 1.9, feet = feet)
                    // The polar bear, recoloured brown like on the web (BearColors).
                    Animal.BEAR -> Model("models/pets/animal-polar.glb", 1.8, atlas = BROWN_BEAR_ATLAS, feet = feet)
                    Animal.ELEPHANT -> Model("models/pets/animal-elephant.glb", 1.8, feet = feet)
                    Animal.PARROT -> Model("models/pets/animal-parrot.glb", 1.55, feet = feet)
                    Animal.BEAVER -> Model("models/pets/animal-beaver.glb", 1.62, feet = feet)
                    Animal.PENGUIN -> Model("models/pets/animal-penguin.glb", 1.71, feet = feet)
                    Animal.DOG -> Model("models/pets/animal-dog.glb", 1.7, feet = feet)
                    else -> null
                }
            }

            const val BROWN_BEAR_ATLAS = "models/pets#brown-bear"
        }
    }

    /** Everything read from the assets and built in memory before the Filament objects are made. */
    private class ModelFiles(
        val island: IslandModel.Built,
        val models: Map<String, ByteArray>,
        val colormaps: Map<String, ByteArray>,
        /** The code-built head and tail of each animal child avatar ([AnimalChild.build]). */
        val animalChildren: Map<Avatar, ByteArray>,
        /** Blended copies of the trees that fade ([GlbFixes.blended]), by path. */
        val blendedModels: Map<String, ByteArray>,
    ) {
        companion object {
            fun read(assets: AssetManager): ModelFiles {
                val start = SystemClock.elapsedRealtime()
                val atlas = DecorAtlasPainter.paint()
                val atlasDone = SystemClock.elapsedRealtime()
                val island = IslandModel.build(atlas)
                val islandDone = SystemClock.elapsedRealtime()
                val paths = Avatar.entries.map { Model.forAvatar(it).path } +
                    IslandLayout.stands.mapNotNull { Model.forStand(it)?.path }
                val models = mutableMapOf<String, ByteArray>()
                for (path in paths.distinct()) readAsset(assets, path)?.let { models[path] = it }
                for (path in IslandPlan.decoration.map { it.path }.distinct()) {
                    readAsset(assets, path)?.let { models[path] = GlbFixes.sceneRootFromParent(it) }
                }
                val colormaps = models.keys.map { it.substringBeforeLast('/') }.distinct()
                    .mapNotNull { folder -> readAsset(assets, "$folder/$COLORMAP", quiet = true)?.let { folder to it } }
                    .toMap()
                    .toMutableMap()
                colormaps[Model.BROWN_BEAR_ATLAS] = brownBearAtlas(colormaps.getValue("models/pets"))
                val animalChildren = AnimalChild.looks.keys.associateWith { AnimalChild.build(it) }
                colormaps["models/characters"]?.let { girl ->
                    for ((avatar, look) in AnimalChild.looks) {
                        colormaps[Model.animalChildAtlas(avatar)] =
                            repainted(girl) { pixels, _, _ -> AnimalChild.repaintAtlas(pixels, look) }
                    }
                }
                // The obstacle grid is needed by the first walk: build it here too, off the main thread.
                IslandPlan.warmUp()
                Log.i(
                    TAG,
                    "Model files read in ${SystemClock.elapsedRealtime() - start} ms " +
                        "(decoration atlas ${atlasDone - start} ms, island ${islandDone - atlasDone} ms)",
                )
                val blendedModels = IslandPlan.decoration.filter { it.fades }.map { it.path }.distinct()
                    .mapNotNull { path -> models[path]?.let { path to GlbFixes.blended(it) } }
                    .toMap()
                return ModelFiles(island, models, colormaps, animalChildren, blendedModels)
            }

            /** The Cube Pets atlas with the bear's colour columns repainted brown ([BearColors]). */
            private fun brownBearAtlas(colormap: ByteArray): ByteArray = repainted(colormap, BearColors::paintBrown)

            /** [colormap] (PNG) with its ARGB pixels changed by [paint] (pixels, width, height). */
            private fun repainted(colormap: ByteArray, paint: (IntArray, Int, Int) -> Unit): ByteArray {
                val decoded = BitmapFactory.decodeByteArray(colormap, 0, colormap.size)
                val bitmap = decoded.copy(Bitmap.Config.ARGB_8888, true)
                decoded.recycle()
                val pixels = IntArray(bitmap.width * bitmap.height)
                bitmap.getPixels(pixels, 0, bitmap.width, 0, 0, bitmap.width, bitmap.height)
                paint(pixels, bitmap.width, bitmap.height)
                bitmap.setPixels(pixels, 0, bitmap.width, 0, 0, bitmap.width, bitmap.height)
                val out = java.io.ByteArrayOutputStream()
                bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
                bitmap.recycle()
                return out.toByteArray()
            }

            private fun readAsset(assets: AssetManager, path: String, quiet: Boolean = false): ByteArray? = try {
                assets.open(path).use { it.readBytes() }
            } catch (e: java.io.IOException) {
                if (!quiet) Log.e(TAG, "Missing asset $path", e)
                null
            }
        }
    }

    companion object {
        init {
            Filament.init()
            Gltfio.init()
        }

        private const val TAG = "IslandWorld"
        private const val WARM_UP_WIDTH = 320
        private const val WARM_UP_HEIGHT = 200
        private const val COLORMAP = "Textures/colormap.png"
        private const val IDLE = "idle"
        private const val WALK = "walk"

        // Sunny-day exposure (EV100 ≈ 15), kept at night: the night is darker, but stays readable for children.
        private const val APERTURE = 16f
        private const val SHUTTER_SPEED = 1f / 125f
        private const val ISO = 100f

        /** Kenney Nature Kit colours replaced for a sunny island (sRGB). */
        private val NATURE_COLORS = mapOf(
            "leafsGreen" to floatArrayOf(0.36f, 0.74f, 0.24f),
            "woodBark" to floatArrayOf(0.58f, 0.38f, 0.22f),
        )
        private val WHITE = floatArrayOf(1f, 1f, 1f)

        private val loadingScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        private var files: Deferred<ModelFiles>? = null

        /** The world, if it has been built already (main thread). */
        var current: IslandWorld? = null
            private set

        /**
         * The world, built on the first call: the files are read on a background thread (once, even if the caller
         * goes away meanwhile), the Filament objects are made on the calling main thread.
         */
        suspend fun obtain(assets: AssetManager): IslandWorld {
            current?.let { return it }
            val pending = files ?: loadingScope.async { ModelFiles.read(assets) }.also { files = it }
            val read = pending.await()
            return current ?: IslandWorld(read).also {
                current = it
                files = null
            }
        }
    }
}

private fun direct(bytes: ByteArray): ByteBuffer = ByteBuffer.allocateDirect(bytes.size).apply {
    put(bytes)
    flip()
}
