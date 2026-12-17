package io.github.benjaminchrist84.animalpark.core.world3d.mesh

import io.github.benjaminchrist84.animalpark.core.world3d.math.Vec3
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertSame
import kotlin.test.assertTrue

class GlbBuilderTest {
    private fun le(bytes: ByteArray) = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)

    @Test
    fun `island glb has a valid header and aligned chunks`() {
        val glb = IslandModel.build().bytes
        val buffer = le(glb)
        assertEquals(GlbBuilder.MAGIC, buffer.getInt(0))
        assertEquals(2, buffer.getInt(4))
        assertEquals(glb.size, buffer.getInt(8))
        val jsonLength = buffer.getInt(12)
        assertEquals(GlbBuilder.CHUNK_JSON, buffer.getInt(16))
        assertEquals(0, jsonLength % 4)
        val binLength = buffer.getInt(20 + jsonLength)
        assertEquals(GlbBuilder.CHUNK_BIN, buffer.getInt(24 + jsonLength))
        assertEquals(glb.size, 28 + jsonLength + binLength)

        val json = String(glb, 20, jsonLength, Charsets.UTF_8)
        assertTrue(json.contains("\"byteLength\":$binLength"))
        assertTrue(json.contains("stand-fox") && json.contains("fountain") && json.contains("sea"))
        // One coloured roof per stand, from the spec.
        for (color in IslandModel.roofColors.values) assertTrue(json.contains("c%06x".format(color)))
    }

    @Test
    fun `mesh builder makes outward facing flat triangles`() {
        val mesh = MeshBuilder().apply { box(Vec3(0.0, 0.0, 0.0), Vec3(1.0, 1.0, 1.0)) }.build()
        assertEquals(36, mesh.vertexCount)
        // Every normal points away from the box centre.
        for (i in 0 until mesh.vertexCount) {
            val px = mesh.positions[i * 3] - 0.5f
            val py = mesh.positions[i * 3 + 1] - 0.5f
            val pz = mesh.positions[i * 3 + 2] - 0.5f
            val dot = px * mesh.normals[i * 3] + py * mesh.normals[i * 3 + 1] + pz * mesh.normals[i * 3 + 2]
            assertTrue(dot > 0f)
        }
    }

    @Test
    fun `scene root fix points nature kit scenes at the parent node`() {
        val original = "xx\"scenes\":[{\"nodes\":[1]}]yy".toByteArray()
        val fixed = GlbFixes.sceneRootFromParent(original)
        assertEquals("xx\"scenes\":[{\"nodes\":[0]}]yy", String(fixed))
        assertEquals(original.size, fixed.size)
        val untouched = "\"scenes\":[{\"nodes\":[0]}]".toByteArray()
        assertSame(untouched, GlbFixes.sceneRootFromParent(untouched))
    }
}
