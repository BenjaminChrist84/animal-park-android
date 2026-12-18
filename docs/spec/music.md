# Background music

The island's background music, ported from the web's `src/music/` (`music.js`, `instruments.js`, `score.js`, `transport.js`, `level.js` and their tests). Where this page and the reference differ, the reference wins.

## Behaviour (same as the web)

- An original, relaxed piece in D major, form A A' B A'' with 8 bars each (32 bars, about 77 s at 100 bpm, swing 0.4). Every second pass changes the lead (marimba / kalimba), the strumming, the congas, adds a vibraphone colour in the A parts and, in B, a kalimba harmony and a clave. Same notes, chords, rhythm and instruments as the web.
- Plays on the island and the medal collection at full background level, on the start screens (profile list, new profile, parent area) at 0.6, while the read-aloud voice speaks at 0.35 (`Speech.isSpeaking`). Silent in a mini-game (including its result screen), in the background, and while muted. It shares the mute switch of the sound effects (`SoundEffects.muted`, the island HUD's speaker button).
- Fades like the web (`MusicLevel.fadeConstant`): in slowly (0.8 s time constant), duck quickly (0.12 s), out gently (0.35 s), mute almost at once (0.05 s). After fading out it stops and later continues at the next 4-bar phrase.
- At night it plays the night arrangement (80 bpm, vibraphone lead, pad instead of strums, softer drums): while the island's lamps are on, around sunset to sunrise by the device's clock (`IslandDaylight.isNight`, wired in `:app`; see island.md, Day and night).

## Code

- `:core:sound`, package `music`: `Score.kt` (the tune and `planBar`), `Transport.kt` (look-ahead clock), `MusicLevel.kt` (levels and fades), `MusicSynth.kt` + `Dsp.kt` (instruments and mixing chain), `MusicPlayer.kt` (the web's `createMusic` without audio output). All pure Kotlin with unit tests that render the music to PCM.
- `AndroidMusic` streams the PCM to an `AudioTrack` from a background thread; thread and track exist only while the music plays or fades out.
- `:app` maps the top screen of the back stack to `Music.setActive(active, menu)` (`AppNavigation.kt`, `Music.follow`).

## Differences from the web

- **No unlock tap.** Android has no autoplay rule. The title screen stays silent like the web's before its first tap; the music starts on the profile list.
- **Room:** a Freeverb-style reverb (eight combs, four all-passes, about 1.8 s) instead of the convolver with 2.2 s of decaying stereo noise, which would cost far too much CPU on a phone. Its loudness is matched to the web's normalized convolver.
- **Mono, 32 kHz.** The web renders stereo (only the room differs between the channels) at the device rate. The tone filter stops at 6.5 kHz anyway, so 32 kHz loses nothing audible and saves battery.
- **Compressor:** a simple soft-knee compressor with the same threshold, knee, ratio, attack, release and Chromium's make-up gain rule, not Chromium's exact algorithm.
- **Timing:** the music clock is the count of rendered samples, so steps start exactly on their sample; changes of state (fade, duck, mute) take effect after the audio buffer (about 130 ms).
- **Audio focus** (Android only): the music asks for the audio focus when it starts and gives it back when it stops. It falls silent while another app holds the focus for a while (a call) and returns afterwards; if another app takes the focus for good (music elsewhere), it stays silent until the app comes back to the foreground. Short "may duck" sounds of other apps are ducked by the system.
- **Background:** follows the whole app's lifecycle (`ProcessLifecycleOwner`), so turning the device does not interrupt the music.
