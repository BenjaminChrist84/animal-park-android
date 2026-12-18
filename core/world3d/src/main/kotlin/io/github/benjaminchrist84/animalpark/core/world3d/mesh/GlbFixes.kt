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

    private val OPAQUE = "\"alphaMode\":\"OPAQUE\"".toByteArray(Charsets.US_ASCII)

    // The same length as OPAQUE: the space after the value is valid JSON and keeps the chunk sizes.
    private val BLEND = "\"alphaMode\":\"BLEND\" ".toByteArray(Charsets.US_ASCII)

    /**
     * A copy of [glb] whose opaque materials blend, so they can be faded with the alpha of their base colour (the
     * trees that hide the avatar, see `TreeFade`). gltfio picks its blended ubershader for them.
     */
    fun blended(glb: ByteArray): ByteArray {
        val copy = glb.copyOf()
        // Only in the JSON chunk, which follows the 12-byte header and its own 8-byte chunk header.
        val jsonEnd = if (glb.size >= 20) minOf(glb.size, 20 + littleEndianInt(glb, 12)) else 0
        var from = 0
        while (true) {
            val index = indexOf(copy, OPAQUE, from)
            if (index < 0 || index + OPAQUE.size > jsonEnd) return copy
            BLEND.copyInto(copy, destinationOffset = index)
            from = index + BLEND.size
        }
    }

    private fun littleEndianInt(bytes: ByteArray, at: Int): Int =
        (bytes[at].toInt() and 0xff) or ((bytes[at + 1].toInt() and 0xff) shl 8) or
            ((bytes[at + 2].toInt() and 0xff) shl 16) or ((bytes[at + 3].toInt() and 0xff) shl 24)

    private fun indexOf(haystack: ByteArray, needle: ByteArray, from: Int = 0): Int {
        outer@ for (i in from..haystack.size - needle.size) {
            for (j in needle.indices) if (haystack[i + j] != needle[j]) continue@outer
            return i
        }
        return -1
    }
}
