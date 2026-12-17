package io.github.benjaminchrist84.animalpark.core.world3d.mesh

/** Small in-memory repairs of third-party `.glb` files, so the asset files stay as they came from the source. */
object GlbFixes {
    private val CHILD_AS_SCENE_ROOT = "\"scenes\":[{\"nodes\":[1]".toByteArray(Charsets.US_ASCII)
    private val PARENT_AS_SCENE_ROOT = "\"scenes\":[{\"nodes\":[0]".toByteArray(Charsets.US_ASCII)

    /**
     * Kenney's Nature Kit files list node 1 as the scene root, although it is the child of node 0 (`tmpParent`).
     * glTF requires scene nodes to be roots and gltfio refuses such files ("Unable to parse glTF file"), so the
     * scene is pointed at node 0. The replacement has the same length, so the chunk sizes stay valid.
     * Returns [glb] itself when the pattern is not found.
     */
    fun sceneRootFromParent(glb: ByteArray): ByteArray {
        val index = indexOf(glb, CHILD_AS_SCENE_ROOT)
        if (index < 0) return glb
        return glb.copyOf().also { PARENT_AS_SCENE_ROOT.copyInto(it, destinationOffset = index) }
    }

    private fun indexOf(haystack: ByteArray, needle: ByteArray): Int {
        outer@ for (i in 0..haystack.size - needle.size) {
            for (j in needle.indices) if (haystack[i + j] != needle[j]) continue@outer
            return i
        }
        return -1
    }
}
