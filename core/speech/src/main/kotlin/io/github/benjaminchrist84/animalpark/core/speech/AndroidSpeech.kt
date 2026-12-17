package io.github.benjaminchrist84.animalpark.core.speech

import android.content.Context
import android.speech.tts.TextToSpeech
import android.speech.tts.Voice
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.ProcessLifecycleOwner
import io.github.benjaminchrist84.animalpark.core.model.Language

/**
 * [Speech] on top of Android's [TextToSpeech]. App-scoped: the engine starts lazily on the first text and
 * stops reading when the app goes to the background. A text that arrives before the engine is ready is
 * read once it is (only the latest one).
 */
internal class AndroidSpeech(private val context: Context) :
    Speech,
    DefaultLifecycleObserver {
    private val lock = Any()
    private var tts: TextToSpeech? = null
    private var ready = false
    private var pending: List<SpeechPart>? = null
    private var utteranceCounter = 0

    init {
        ProcessLifecycleOwner.get().lifecycle.addObserver(this)
    }

    override fun speak(text: String, language: Language) = speakAll(listOf(SpeechPart(text, language)))

    override fun speakAll(parts: List<SpeechPart>) {
        synchronized(lock) {
            if (!ready) {
                pending = parts
                ensureEngine()
                return
            }
            speakNow(parts)
        }
    }

    override fun hasVoice(language: Language): Boolean {
        synchronized(lock) {
            val engine = tts
            if (!ready || engine == null) {
                ensureEngine()
                return false
            }
            return voiceFor(engine, language) != null
        }
    }

    override fun stop() {
        synchronized(lock) {
            pending = null
            tts?.stop()
        }
    }

    override val isSpeaking: Boolean
        get() = synchronized(lock) { pending != null || tts?.isSpeaking == true }

    override fun onStop(owner: LifecycleOwner) = stop()

    private fun ensureEngine() {
        if (tts != null) return
        tts = TextToSpeech(context.applicationContext) { status ->
            synchronized(lock) {
                if (status != TextToSpeech.SUCCESS) {
                    tts?.shutdown()
                    tts = null
                    pending = null
                    return@synchronized
                }
                ready = true
                tts?.setSpeechRate(SPEECH_RATE)
                pending?.let(::speakNow)
                pending = null
            }
        }
    }

    /** Cancels what is being read, then queues each part that has a voice of its language. */
    private fun speakNow(parts: List<SpeechPart>) {
        val engine = tts ?: return
        engine.stop()
        for (part in parts) {
            // Never read a text with a voice of another language: such a part is left out.
            val voice = voiceFor(engine, part.language) ?: continue
            // The voice is taken into the request when it is queued, so each part keeps its own.
            engine.voice = voice
            engine.setSpeechRate(SPEECH_RATE)
            engine.speak(part.text, TextToSpeech.QUEUE_ADD, null, "utterance-${utteranceCounter++}")
        }
    }

    private fun voiceFor(engine: TextToSpeech, language: Language): Voice? {
        val voices = runCatching { engine.voices }.getOrNull().orEmpty().toList()
        val candidates = voices.map { voice ->
            VoiceCandidate(
                name = voice.name,
                localeTag = voice.locale.toLanguageTag(),
                requiresNetwork = voice.isNetworkConnectionRequired,
                quality = voice.quality,
                notInstalled = TextToSpeech.Engine.KEY_FEATURE_NOT_INSTALLED in voice.features.orEmpty(),
            )
        }
        val chosen = selectVoice(candidates, language.speechLocaleTag) ?: return null
        return voices.first { it.name == chosen.name }
    }

    private companion object {
        const val SPEECH_RATE = 0.9f
    }
}
