package io.github.benjaminchrist84.animalpark.core.world3d.mesh

import io.github.benjaminchrist84.animalpark.core.model.Avatar
import io.github.benjaminchrist84.animalpark.core.world3d.math.Vec3
import kotlin.math.PI
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * The animal avatars (cat and fox), ported from the web's `src/world/animals/animalChild.js`: animal children that
 * walk upright on two legs like the girl and the boy. The body is the rigged Kenney child of the girl
 * (`character-female-b.glb`) with its walk and idle clips; its colour atlas is repainted ([repaintAtlas]) so skin
 * and trousers become fur, the shoes become paws and the shirt gets the avatar's own colour. The renderer hides the
 * human head and puts the animal head built here on the head bone ([HEAD_NODE]) and a tail on the torso bone
 * ([TAIL_NODE]), which sways gently ([tailSway]). Faces +z.
 */
object AnimalChild {
    /** The girl and the boy stand at the web's scale 2; the animal children at 1.85, a little smaller. */
    const val SCALE = 1.85

    const val BODY_PATH = "models/characters/character-female-b.glb"

    /** The node names of the girl's model that the renderer uses. */
    const val HEAD_BONE = "head"
    const val TORSO_BONE = "torso"
    const val HUMAN_HEAD = "head-mesh"

    /** The nodes of [build]'s model, which the renderer hangs onto the bones. */
    const val HEAD_NODE = "animal-child-head"
    const val TAIL_NODE = "animal-child-tail"

    private const val INK = 0x2a2a30

    /** How an animal child looks (sRGB colours); the cat has tabby [stripes], the fox dark ear [tips]. */
    data class Look(
        val fur: Int,
        val light: Int,
        val paws: Int,
        val shirt: Int,
        val iris: Int,
        val nose: Int,
        val ear: Int,
        val stripes: Int = 0,
        val tips: Int = 0,
    )

    val looks: Map<Avatar, Look> = mapOf(
        Avatar.CAT to Look(
            fur = 0x8a8794,
            light = 0xf2eff5,
            paws = 0xf2eff5,
            shirt = 0xe8584f,
            iris = 0xf2a531,
            nose = 0xf29bb2,
            ear = 0xf6b3c4,
            stripes = 0x6a6773,
        ),
        Avatar.FOX to Look(
            fur = 0xe8742a,
            light = 0xfaf3e8,
            paws = 0x3b2a22,
            shirt = 0x2f8fd6,
            iris = 0x3a2618,
            nose = 0x241a16,
            ear = 0xfaf3e8,
            tips = 0x3b2a22,
        ),
    )

    fun isAnimalChild(avatar: Avatar) = avatar in looks

    // --- Repainting the body --------------------------------------------------------------------------------------

    /** What a colour of the girl's body in the Kenney atlas shows. */
    enum class BodyPart(val reference: Int) {
        SKIN(0xeeb993),
        SHIRT(0xf2ce86),
        TROUSERS(0x9065d9),
        SHOES(0x41414a),
        SOLES(0xeaeaf2),
    }

    /** Sorts a colour of the girl's body into skin, shirt, trousers, shoes or soles; `null` for anything else. */
    fun classifyBodyColor(r: Int, g: Int, b: Int): BodyPart? {
        val high = maxOf(r, g, b)
        val low = minOf(r, g, b)
        return when {
            high - low < 24 -> if (high < 128) BodyPart.SHOES else BodyPart.SOLES
            b > g -> BodyPart.TROUSERS
            r >= g && g >= b -> if (g - b < 55) BodyPart.SKIN else BodyPart.SHIRT
            else -> null
        }
    }

    private fun luminance(r: Int, g: Int, b: Int) = 0.299 * r + 0.587 * g + 0.114 * b

    private fun luminance(rgb: Int) = luminance((rgb shr 16) and 255, (rgb shr 8) and 255, rgb and 255)

    /**
     * The new colour (0xrrggbb) of one atlas colour, or `null` to keep it. Each part keeps the light and dark shades
     * of the model relative to its reference colour.
     */
    fun repaintColor(r: Int, g: Int, b: Int, look: Look): Int? {
        val part = classifyBodyColor(r, g, b) ?: return null
        val target = when (part) {
            BodyPart.SKIN, BodyPart.TROUSERS -> look.fur
            BodyPart.SHIRT -> look.shirt
            BodyPart.SHOES, BodyPart.SOLES -> look.paws
        }
        val shade = min(1.15, max(0.6, luminance(r, g, b) / luminance(part.reference)))
        // The soles sit under the paws: a bit darker, so the feet keep their shape.
        val factor = if (part == BodyPart.SOLES) shade * 0.8 else shade
        fun channel(shift: Int) = min(255, (((target shr shift) and 255) * factor).roundToInt())
        return (channel(16) shl 16) or (channel(8) shl 8) or channel(0)
    }

    /** Repaints the girl's colour atlas ([pixels] as ARGB) for [look] in place; the alpha stays. */
    fun repaintAtlas(pixels: IntArray, look: Look) {
        val repainted = HashMap<Int, Int?>()
        for (i in pixels.indices) {
            val argb = pixels[i]
            val rgb = argb and 0xffffff
            val color = repainted.getOrPut(rgb) { repaintColor((rgb shr 16) and 255, (rgb shr 8) and 255, rgb and 255, look) } ?: continue
            pixels[i] = (argb and 0xff000000.toInt()) or color
        }
    }

    // --- Head and tail (in the units of the girl at scale 2, origin at the neck) ---------------------------------

    /** The web's own `petEye` of the animal children: a flattened white ball, a coloured ring, a pupil and a highlight. */
    private fun Parts.childEye(size: Double, iris: Int, at: Vec3) = group(at) {
        sphere(Parts.WHITE, size, Affine.ZERO, scale = v(1.0, 1.0, 0.55), segments = 14, rings = 10)
        sphere(iris, size * 0.72, v(0.0, -size * 0.06, size * 0.22), scale = v(1.0, 1.0, 0.5), segments = 12, rings = 10)
        sphere(0x111114, size * 0.42, v(0.0, -size * 0.06, size * 0.36), scale = v(1.0, 1.0, 0.4), segments = 10, rings = 8)
        sphere(Parts.WHITE, size * 0.2, v(size * 0.24, size * 0.2, size * 0.48), segments = 6, rings = 4)
    }

    /** A blocky ear: a four-sided pyramid with a flat side to the front, leaning by [lean]. */
    private fun Parts.ear(width: Double, height: Double, color: Int, at: Vec3, lean: Double) =
        cone(color, width, height, 4, at, rotation = v(0.0, PI / 4, lean), phase = PI / 2)

    private fun Parts.catFace(look: Look) {
        roundedBox(look.light, 0.38, 0.2, 0.12, 0.07, v(0.0, 0.21, 0.4))
        cone(look.nose, 0.055, 0.06, 3, v(0.0, 0.29, 0.47), rotation = v(-PI / 2, 0.0, PI), phase = PI / 2)
        roundedBox(INK, 0.03, 0.06, 0.02, 0.01, v(0.0, 0.24, 0.465))
        // Three whiskers on each side, fanning out.
        for (side in SIDES) {
            for (tilt in listOf(-1.0, 0.0, 1.0)) {
                box(INK, 0.28, 0.014, 0.014, v(side * 0.3, 0.24 + tilt * 0.04, 0.45), rotation = v(0.0, 0.0, side * tilt * 0.18))
            }
        }
        // Tabby stripes on the forehead.
        for (x in listOf(-0.12, 0.0, 0.12)) {
            roundedBox(look.stripes, 0.05, 0.13, 0.04, 0.02, v(x, 0.66, 0.39))
            roundedBox(look.stripes, 0.05, 0.2, 0.04, 0.02, v(x, 0.5, -0.39))
        }
        for (side in SIDES) {
            ear(0.17, 0.3, look.fur, v(side * 0.27, 0.82, -0.04), -side * 0.18)
            ear(0.1, 0.19, look.ear, v(side * 0.265, 0.79, 0.03), -side * 0.18)
        }
    }

    private fun Parts.foxFace(look: Look) {
        // A pointed snout: narrower towards the black nose.
        roundedBox(look.light, 0.3, 0.2, 0.16, 0.07, v(0.0, 0.2, 0.42))
        roundedBox(look.light, 0.2, 0.15, 0.16, 0.06, v(0.0, 0.22, 0.54))
        roundedBox(look.nose, 0.1, 0.07, 0.06, 0.03, v(0.0, 0.27, 0.62))
        for (side in SIDES) {
            roundedBox(look.light, 0.2, 0.2, 0.08, 0.06, v(side * 0.34, 0.15, 0.37))
            ear(0.2, 0.4, look.fur, v(side * 0.27, 0.88, -0.05), -side * 0.14)
            ear(0.11, 0.22, look.ear, v(side * 0.265, 0.83, 0.04), -side * 0.14)
            ear(0.095, 0.15, look.tips, v(side * 0.295, 1.02, -0.035), -side * 0.14)
        }
    }

    /** The animal head of [avatar], with its origin at the neck. */
    fun head(avatar: Avatar): Parts {
        val look = looks.getValue(avatar)
        return Parts().apply {
            roundedBox(look.fur, 0.92, 0.72, 0.8, 0.2, v(0.0, 0.37, 0.0))
            if (avatar == Avatar.CAT) catFace(look) else foxFace(look)
            for (side in SIDES) childEye(0.11, look.iris, v(side * 0.2, 0.44, 0.39))
        }
    }

    /** The tail of [avatar] around its pivot, pointing back and up from it. */
    fun tail(avatar: Avatar): Parts {
        val look = looks.getValue(avatar)
        return Parts().apply {
            if (avatar == Avatar.CAT) {
                capsule(look.fur, 0.055, 0.34, v(0.0, 0.12, -0.12), rotation = v(-1.1, 0.0, 0.0))
                capsule(look.fur, 0.055, 0.3, v(0.0, 0.38, -0.3), rotation = v(-0.25, 0.0, 0.0))
                sphere(look.stripes, 0.065, v(0.0, 0.55, -0.34), segments = 8, rings = 6)
            } else {
                // A big bushy tail with a white tip, easy to see from the camera behind the avatar.
                capsule(look.fur, 0.16, 0.4, v(0.0, 0.2, -0.24), rotation = v(-0.85, 0.0, 0.0))
                capsule(look.light, 0.15, 0.1, v(0.0, 0.43, -0.5), rotation = v(-0.85, 0.0, 0.0))
            }
        }
    }

    /** The head and tail are built in the units of the girl at scale 2; the bones live in the model's own units. */
    private const val BONE_SCALE = 0.5
    private val TAIL_AT = v(0.0, 0.03, -0.09)

    /** The head's local transform on the head bone. */
    val headOnBone: Affine = Affine.scale(BONE_SCALE, BONE_SCALE, BONE_SCALE)

    /**
     * The tail's local transform on the torso bone after it swayed for [phase] seconds: slowly when standing, livelier
     * when walking (the caller runs the phase 2.2 times faster then, like the web).
     */
    fun tailSway(phase: Double): Affine =
        Affine.compose(TAIL_AT, v(0.0, sin(phase * 2.4) * 0.35, sin(phase * 2.4 - 0.8) * 0.12), v(BONE_SCALE, BONE_SCALE, BONE_SCALE))

    /** How much faster the tail sways while the avatar walks. */
    const val WALK_SWAY = 2.2

    /** The `.glb` with [avatar]'s head ([HEAD_NODE]) and tail ([TAIL_NODE]) as two root nodes. */
    fun build(avatar: Avatar): ByteArray {
        val glb = GlbBuilder()
        val materials = HashMap<Int, Int>()
        val material = { srgb: Int -> materials.getOrPut(srgb) { glb.material("animal-child-%06x".format(srgb), srgb, roughness = 0.85) } }
        val head = glb.mesh(HEAD_NODE, head(avatar).build(material, 0))
        val tail = glb.mesh(TAIL_NODE, tail(avatar).build(material, 0))
        glb.node(HEAD_NODE, head, headOnBone)
        glb.node(TAIL_NODE, tail, tailSway(0.0))
        return glb.build()
    }

    private val SIDES = listOf(-1.0, 1.0)
}
