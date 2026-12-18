package io.github.benjaminchrist84.animalpark.core.sound

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class ToneSynthTest {
    @Test
    fun `length follows the melody`() {
        val pcm = ToneSynth.render(listOf(Tone(440.0, 100), Tone(0.0, 50)), sampleRate = 1000)
        assertEquals(150, pcm.size)
        assertTrue(pcm.takeLast(50).all { it == 0.toShort() })
    }

    @Test
    fun `every effect has a short, audible melody`() {
        for (effect in SoundEffect.entries) {
            val pcm = ToneSynth.pcm(effect)
            assertTrue(pcm.isNotEmpty())
            assertTrue(pcm.size < ToneSynth.SAMPLE_RATE * 2, "$effect is longer than 2 s")
            assertTrue(pcm.any { it > 1000 }, "$effect is silent")
        }
    }

    @Test
    fun `fades in without a click`() {
        val pcm = ToneSynth.render(listOf(Tone(440.0, 100)))
        assertEquals(0, pcm.first().toInt())
    }

    @Test
    fun `the firework hisses up and pops after the rise`() {
        val pcm = FireworkSynth.render(sampleRate = 8_000)
        val rise = (FireworkSynth.RISE_S * 8_000).toInt()
        assertEquals(((FireworkSynth.RISE_S + 0.25) * 8_000).toInt(), pcm.size)
        assertTrue(pcm.take(rise).any { it > 1000 }, "no hiss")
        assertTrue(pcm.drop(rise).take(800).any { it > 1000 }, "no pop")
        assertTrue(pcm.takeLast(50).all { kotlin.math.abs(it.toInt()) < 200 }, "does not fade out")
    }
}
