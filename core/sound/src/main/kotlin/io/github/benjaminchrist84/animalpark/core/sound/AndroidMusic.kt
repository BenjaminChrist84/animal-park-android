package io.github.benjaminchrist84.animalpark.core.sound

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioTrack
import android.os.Process
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.ProcessLifecycleOwner
import io.github.benjaminchrist84.animalpark.core.sound.music.MusicPlayer
import io.github.benjaminchrist84.animalpark.core.sound.music.MusicState
import io.github.benjaminchrist84.animalpark.core.sound.music.MusicSynth
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * [Music] streamed to an [AudioTrack] from a background thread. The thread and the track exist only while the music
 * plays or fades out; once it has faded out (mini-game, background, mute) both are released.
 *
 * Audio focus: the music asks for [AudioManager.AUDIOFOCUS_GAIN] when it starts and gives it back when it stops. It
 * falls silent while another app holds the focus for a while (a call, a voice message) and comes back when the focus
 * returns. If another app takes the focus for good (music started elsewhere), it stays silent until the app comes to
 * the foreground again. Short sounds of other apps ("may duck") are ducked by the system.
 */
internal class AndroidMusic(
    context: Context,
    sound: SoundEffects,
    isSpeaking: () -> Boolean,
    isNight: () -> Boolean,
    scope: CoroutineScope,
) : Music,
    DefaultLifecycleObserver,
    AudioManager.OnAudioFocusChangeListener {
    private val player = MusicPlayer(isSpeaking = isSpeaking, isNight = isNight)
    private val audioManager = context.getSystemService(AudioManager::class.java)
    private val attributes = AudioAttributes.Builder()
        .setUsage(AudioAttributes.USAGE_GAME)
        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
        .build()
    private val focusRequest = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
        .setAudioAttributes(attributes)
        .setAcceptsDelayedFocusGain(true)
        .setWillPauseWhenDucked(false)
        .setOnAudioFocusChangeListener(this)
        .build()

    // Guarded by this.
    private var thread: Thread? = null
    private var holdsFocus = false

    init {
        scope.launch { sound.muted.collect { muted -> update { it.copy(muted = muted) } } }
        scope.launch(Dispatchers.Main) { ProcessLifecycleOwner.get().lifecycle.addObserver(this@AndroidMusic) }
    }

    override fun setActive(active: Boolean, menu: Boolean) = update { it.copy(active = active, menu = menu) }

    /** Back in the foreground: also try for the audio focus again. */
    override fun onStart(owner: LifecycleOwner) = update { it.copy(visible = true, focused = true) }

    override fun onStop(owner: LifecycleOwner) = update { it.copy(visible = false) }

    override fun onAudioFocusChange(focusChange: Int) {
        when (focusChange) {
            AudioManager.AUDIOFOCUS_GAIN -> update { it.copy(focused = true) }
            AudioManager.AUDIOFOCUS_LOSS_TRANSIENT -> update { it.copy(focused = false) }
            AudioManager.AUDIOFOCUS_LOSS -> {
                synchronized(this) { abandonFocus() }
                update { it.copy(focused = false) }
            }
            // AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK: the system lowers the music itself.
        }
    }

    @Synchronized
    private fun update(change: (MusicState) -> MusicState) {
        player.update(change)
        startIfNeeded()
    }

    /** Starts the audio thread if the music should sound and none runs. Call with the lock held. */
    private fun startIfNeeded() {
        if (!player.running || thread != null) return
        if (!holdsFocus) {
            when (audioManager.requestAudioFocus(focusRequest)) {
                AudioManager.AUDIOFOCUS_REQUEST_GRANTED -> holdsFocus = true
                AudioManager.AUDIOFOCUS_REQUEST_DELAYED -> {
                    // Silent until AUDIOFOCUS_GAIN arrives.
                    holdsFocus = true
                    player.update { it.copy(focused = false) }
                    return
                }
                else -> {
                    player.update { it.copy(focused = false) }
                    return
                }
            }
        }
        thread = Thread(::play, "music").also { it.start() }
    }

    private fun abandonFocus() {
        if (!holdsFocus) return
        audioManager.abandonAudioFocusRequest(focusRequest)
        holdsFocus = false
    }

    /** The audio thread: renders and writes blocks until the music has faded out. */
    private fun play() {
        Process.setThreadPriority(Process.THREAD_PRIORITY_AUDIO)
        var ok = false
        val track = runCatching { buildTrack() }.getOrNull()
        if (track != null) {
            try {
                track.play()
                val block = ShortArray(BLOCK_FRAMES)
                ok = true
                while (player.render(block)) {
                    if (track.write(block, 0, block.size) < 0) {
                        ok = false
                        break
                    }
                }
            } catch (_: IllegalStateException) {
                ok = false
            } finally {
                runCatching { track.stop() }
                track.release()
            }
        }
        synchronized(this) {
            thread = null
            when {
                // Wanted again while the thread was finishing.
                ok && player.running -> startIfNeeded()
                // Keep the focus request while waiting for it to come back after a transient loss.
                !player.running && player.state.focused -> abandonFocus()
            }
        }
    }

    private fun buildTrack(): AudioTrack {
        val minimum = AudioTrack.getMinBufferSize(SAMPLE_RATE, AudioFormat.CHANNEL_OUT_MONO, AudioFormat.ENCODING_PCM_16BIT)
        return AudioTrack.Builder()
            .setAudioAttributes(attributes)
            .setAudioFormat(
                AudioFormat.Builder()
                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .setSampleRate(SAMPLE_RATE)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                    .build(),
            )
            .setTransferMode(AudioTrack.MODE_STREAM)
            .setBufferSizeInBytes(maxOf(minimum, BUFFER_FRAMES * 2))
            .build()
    }

    private companion object {
        const val SAMPLE_RATE = MusicSynth.SAMPLE_RATE

        /** Frames rendered at once: 32 ms. */
        const val BLOCK_FRAMES = 1024

        /** Frames in the track's buffer: about 130 ms, so a mute or a fade reacts quickly. */
        const val BUFFER_FRAMES = BLOCK_FRAMES * 4
    }
}
