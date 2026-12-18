package io.github.benjaminchrist84.animalpark.core.world3d.mesh

import io.github.benjaminchrist84.animalpark.core.world3d.math.Vec3

/**
 * Collects the parts of a code-built model, one [MeshBuilder] per colour, under nested transforms, so that ports of
 * the web's three.js models read like the original: every shape is centred like its three.js geometry and placed
 * with a position, an Euler rotation (XYZ) and a scale. Pictures from the decoration atlas go to their own builder.
 *
 * Simplifications against three.js: [box] has no rounding ([roundedBox] has), cylinders and cones have no bottom
 * cap unless asked for.
 */
class Parts {
    private val builders = LinkedHashMap<Int, MeshBuilder>()
    private val pictureBuilder = MeshBuilder()

    /** Pictures that glow in the evening (the rooster's big clock). */
    private val litPictureBuilder = MeshBuilder()
    private var frame: Affine = Affine.IDENTITY

    /** Adds shapes under the extra transform of a three.js group placed at [position], turned and scaled. */
    fun group(position: Vec3 = Affine.ZERO, rotation: Vec3 = Affine.ZERO, scale: Vec3 = Affine.ONE, block: Parts.() -> Unit) {
        val saved = frame
        frame = frame * Affine.compose(position, rotation, scale)
        block()
        frame = saved
    }

    /** Adds [shape] (in the shape's own space) in [color], placed like a three.js mesh. */
    fun shape(color: Int, position: Vec3, rotation: Vec3 = Affine.ZERO, scale: Vec3 = Affine.ONE, shape: MeshBuilder.() -> Unit) {
        val builder = builders.getOrPut(color) { MeshBuilder() }
        builder.transform = frame * Affine.compose(position, rotation, scale)
        builder.shape()
        builder.transform = null
    }

    fun sphere(
        color: Int,
        radius: Double,
        at: Vec3,
        scale: Vec3 = Affine.ONE,
        rotation: Vec3 = Affine.ZERO,
        segments: Int = 10,
        rings: Int = 7,
    ) = shape(color, at, rotation, scale) { sphere(Affine.ZERO, radius, segments, rings) }

    /** The upper half of a sphere (three.js `thetaLength = PI / 2`). */
    fun dome(color: Int, radius: Double, at: Vec3, scale: Vec3 = Affine.ONE, segments: Int = 10, rings: Int = 4) =
        shape(color, at, scale = scale) { sphere(Affine.ZERO, radius, segments, rings, upperHalf = true) }

    /** An icosphere with one subdivision (three.js `IcosahedronGeometry(r, 1)`): a low-poly ball. */
    fun ball(color: Int, radius: Double, at: Vec3, scale: Vec3 = Affine.ONE, rotation: Vec3 = Affine.ZERO, detail: Int = 1) =
        shape(color, at, rotation, scale) { icosphere(radius, detail) }

    /** three.js `BoxGeometry` (and `roundedBox`, without the rounding). */
    fun box(color: Int, width: Double, height: Double, depth: Double, at: Vec3, rotation: Vec3 = Affine.ZERO, scale: Vec3 = Affine.ONE) =
        shape(color, at, rotation, scale) { box(Vec3(-width / 2, -height / 2, -depth / 2), Vec3(width / 2, height / 2, depth / 2)) }

    /** three.js `CylinderGeometry(radiusTop, radiusBottom, height, segments)`, centred on [at]. */
    fun cylinder(
        color: Int,
        radiusTop: Double,
        radiusBottom: Double,
        height: Double,
        segments: Int,
        at: Vec3,
        rotation: Vec3 = Affine.ZERO,
        scale: Vec3 = Affine.ONE,
        bottomCap: Boolean = false,
        phase: Double = 0.0,
    ) = shape(color, at, rotation, scale) {
        cylinder(radiusBottom, -height / 2, height / 2, segments, topRadius = radiusTop, bottomCap = bottomCap, phase = phase)
    }

    /** three.js `ConeGeometry(radius, height, segments)`: the tip at +y, centred on [at]. */
    fun cone(
        color: Int,
        radius: Double,
        height: Double,
        segments: Int,
        at: Vec3,
        rotation: Vec3 = Affine.ZERO,
        scale: Vec3 = Affine.ONE,
        phase: Double = 0.0,
    ) = shape(color, at, rotation, scale) {
        cylinder(radius, -height / 2, height / 2, segments, topRadius = 0.0, bottomCap = true, phase = phase)
    }

    /** three.js `RoundedBoxGeometry(width, height, depth, 2, radius)` (the web's `roundedBox`), centred on [at]. */
    fun roundedBox(
        color: Int,
        width: Double,
        height: Double,
        depth: Double,
        radius: Double,
        at: Vec3,
        rotation: Vec3 = Affine.ZERO,
        scale: Vec3 = Affine.ONE,
    ) = shape(color, at, rotation, scale) { roundedBox(width, height, depth, radius) }

    /**
     * The web's `chunkyBox` (`modelKit.js`): a box with one small chamfer on every edge, like the blocks of Kenney's
     * Cube Pets (`RoundedBoxGeometry` with one segment), centred on [at].
     */
    fun chunkyBox(
        color: Int,
        width: Double,
        height: Double,
        depth: Double,
        bevel: Double,
        at: Vec3,
        rotation: Vec3 = Affine.ZERO,
        scale: Vec3 = Affine.ONE,
    ) = shape(color, at, rotation, scale) {
        roundedBox(width, height, depth, minOf(bevel, width / 2.5, height / 2.5, depth / 2.5), steps = 1)
    }

    /**
     * The web's `disc(radius, depth, sides)`: a flat cylinder facing +z, for eyes, cheeks and spots, placed like a
     * three.js mesh (so [rotation] turns the disc after it was stood up to face +z).
     */
    fun disc(color: Int, radius: Double, depth: Double, sides: Int, at: Vec3, rotation: Vec3 = Affine.ZERO, scale: Vec3 = Affine.ONE) =
        group(at, rotation, scale) {
            cylinder(
                color, radius, radius, depth, sides, Affine.ZERO, rotation = v(Math.PI / 2, 0.0, 0.0), bottomCap = true,
                phase =
                    Math.PI / 2,
            )
        }

    /**
     * The web's `petEye(size, options)`: an eye in the Cube Pets style facing +z, a flat oval with a big dark pupil
     * shifted by [look] (x, y in eye radii). [extra] adds more shapes in the eye's own space (the owl's highlight).
     */
    fun petEye(
        size: Double,
        at: Vec3,
        white: Int = PET_EYE_WHITE,
        pupil: Int = PET_EYE_PUPIL,
        look: Pair<Double, Double> = 0.0 to -0.1,
        pupilSize: Double = 0.64,
        extra: Parts.() -> Unit = {},
    ) = group(at) {
        disc(white, size, 0.04, 12, Affine.ZERO, scale = v(1.0, 1.12, 1.0))
        disc(pupil, size * pupilSize, 0.04, 10, v(look.first * size, look.second * size, 0.025))
        extra()
    }

    /** three.js `TorusGeometry`: around the z axis, so `rotation.x = PI / 2` lays it flat. */
    fun torus(
        color: Int,
        radius: Double,
        tube: Double,
        radial: Int,
        tubular: Int,
        at: Vec3,
        rotation: Vec3 = Affine.ZERO,
        scale: Vec3 = Affine.ONE,
        arc: Double = 2 * Math.PI,
    ) = shape(color, at, rotation, scale) { torus(radius, tube, radial, tubular, arc) }

    /** three.js `CapsuleGeometry(radius, length)` along y. */
    fun capsule(color: Int, radius: Double, length: Double, at: Vec3, rotation: Vec3 = Affine.ZERO) =
        shape(color, at, rotation) { capsule(radius, length) }

    /** A rod of [radius] and [length] along [axis] ('x', 'y' or 'z'), like the web decoration's `rod`. */
    fun rod(color: Int, radius: Double, length: Double, at: Vec3, axis: Char = 'y', rotation: Vec3? = null) {
        val turn = rotation ?: when (axis) {
            'x' -> Vec3(0.0, 0.0, Math.PI / 2)
            'z' -> Vec3(Math.PI / 2, 0.0, 0.0)
            else -> Affine.ZERO
        }
        cylinder(color, radius, radius, length, 6, at, turn)
    }

    /** The web's `cartoonEye(size)`: a white ball, a big dark pupil and a highlight, looking along +z. */
    fun cartoonEye(size: Double, at: Vec3, rotation: Vec3 = Affine.ZERO) = group(at, rotation) {
        sphere(WHITE, size, Affine.ZERO, segments = 10, rings = 7)
        sphere(INK, size * 0.6, Vec3(0.0, -size * 0.05, size * 0.55), segments = 8, rings = 5)
        sphere(WHITE, size * 0.2, Vec3(size * 0.2, size * 0.2, size * 1.05), segments = 6, rings = 4)
    }

    /** A flat picture of [width] × [height] facing +z, showing the atlas [region] (see [DecorAtlas]). */
    fun picture(region: DecorAtlas.Region, width: Double, height: Double, at: Vec3, rotation: Vec3 = Affine.ZERO) {
        pictureBuilder.transform = frame * Affine.compose(at, rotation)
        val (u0, v0, u1, v1) = region.uv()
        pictureBuilder.picture(width, height, u0, v0, u1, v1)
        pictureBuilder.transform = null
    }

    /**
     * A round picture of [radius] facing +z, showing the square atlas [region] (three.js `CircleGeometry`); a [lit]
     * one glows in the evening.
     */
    fun pictureDisc(
        region: DecorAtlas.Region,
        radius: Double,
        at: Vec3,
        rotation: Vec3 = Affine.ZERO,
        segments: Int = 32,
        lit: Boolean = false,
    ) {
        val builder = if (lit) litPictureBuilder else pictureBuilder
        builder.transform = frame * Affine.compose(at, rotation)
        val (u0, v0, u1, v1) = region.uv()
        builder.pictureDisc(radius, segments, u0, v0, u1, v1)
        builder.transform = null
    }

    /** A pennant or other thin triangle, visible from both sides. */
    fun flatTriangle(color: Int, a: Vec3, b: Vec3, c: Vec3) {
        val builder = builders.getOrPut(color) { MeshBuilder() }
        builder.transform = frame
        builder.doubleSidedTriangle(a, b, c)
        builder.transform = null
    }

    /**
     * The collected triangles, one part per colour ([material] maps a colour, maybe marked by [Glow], to a material
     * index); the pictures with [pictureMaterial], the lit ones with [litPictureMaterial].
     */
    fun build(material: (Int) -> Int, pictureMaterial: Int, litPictureMaterial: Int = pictureMaterial): List<Pair<MeshData, Int>> =
        builders.map { (color, builder) -> builder.build() to material(color) } +
            (pictureBuilder.build() to pictureMaterial) + (litPictureBuilder.build() to litPictureMaterial)

    companion object {
        const val WHITE = 0xffffff
        const val INK = 0x1d1d1d
        const val PET_EYE_WHITE = 0xf4f1e8
        const val PET_EYE_PUPIL = 0x383c4a
    }
}

internal fun v(x: Double, y: Double, z: Double) = Vec3(x, y, z)
