package io.github.benjaminchrist84.animalpark.core.world3d.mesh

/**
 * A node of a code-built model that moves: its [parts] are a mesh of their own, placed by [rest] under the node
 * [parent] (or under the stand when `null`). [name] is the node's name in the island `.glb`, by which the renderer
 * finds it to move it.
 */
class MovingNode(val name: String, val parent: String?, val rest: Affine, val parts: Parts)

/** Moves [MovingNode]s: gives the local transform of each named node at a time in seconds. */
interface Motion {
    /** Calls [set] with the local transform of every moving node at [time]. */
    fun update(time: Double, set: (name: String, local: Affine) -> Unit)

    /**
     * Calls [set] with the colour at [time] of every material that changes colour (the chameleon's skin), by
     * material name, as linear RGB.
     */
    fun colors(time: Double, set: (material: String, red: Float, green: Float, blue: Float) -> Unit) = Unit
}

/** A scale of zero: how a moving part hides (three.js `visible = false`). */
internal val HIDDEN: Affine = Affine.scale(0.0, 0.0, 0.0)
