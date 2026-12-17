# Animal Park for Android

The native Android version of **Animal Park** ("Tierinsel" / "Djurön"), a learning app for children aged 4–10.
Children choose a profile, walk around an island and play short learning games (mini-games) with the animals there:
maths with the fox first, the other animals follow. Texts are in German and Swedish and are read aloud.

The rules are ported from the web app; see [docs/spec/](docs/spec/). Terms: [GLOSSARY.md](GLOSSARY.md).
Decisions: [docs/adr/](docs/adr/). Plan: [docs/ROADMAP.md](docs/ROADMAP.md). Assets and licences: [docs/ASSETS.md](docs/ASSETS.md).

## Requirements

- JDK 21 (also used on CI). Use a regular OpenJDK build (Temurin, Corretto, Microsoft, ...): **GraalVM's `jlink` fails** in
  AGP's JDK image transform.
- Android SDK with platform **API 37.1** (`platforms;android-37.1`) and build tools 36.0.0.
- `local.properties` with `sdk.dir=...` (Android Studio creates it; it is not committed).
- Devices: **Android 12 (API 31) or newer** (`minSdk 31`), phones and tablets, portrait and landscape
  (designed primarily for tablets in landscape).

## Build, run, test

```sh
./gradlew build              # compiles all modules, runs Android Lint, ktlint and all unit tests
./gradlew ktlintFormat       # formats all Kotlin sources and build scripts (run before committing)
./gradlew ktlintCheck        # code style check only (also part of build)
./gradlew :app:assembleDebug # debug APK in app/build/outputs/apk/debug/
./gradlew :app:installDebug  # install on a running emulator or device
./gradlew test               # unit tests only
./gradlew :feature:fox:testDebugUnitTest  # one module's tests
```

Configuration cache and build cache are on (`gradle.properties`).

## Module map

```
:app                  Application (Koin start), MainActivity, Navigation 3 back stack, per-profile language
:core:model           (JVM) Profile, Avatar, Language, Animal, RoundResult, age rules
:core:domain          (JVM) Round, tasksPerRound, applyRoundResult, encouragement, MEDAL_STARS,
                      parent gate, MiniGameDefinition + MiniGameRegistry, random helpers
:core:database        Room: profiles, difficulty steps, stars, worn medals (cascade delete); schema in core/database/schemas
:core:data            ProfileRepository, ProgressRepository (= ProgressStore), active profile (DataStore), YearClock
:core:designsystem    Theme (brand colours, no dynamic colour), big buttons, stars and medals, animal emoji and colours
:core:ui              Shared quiz screens: QuizTaskLayout, FeedbackOverlay, RoundResultScreen
:core:i18n            All child-facing strings (values/ = German, values-sv/ = Swedish), ProvideLanguage, LocalizedStrings
:core:speech          Speech interface + TextToSpeech implementation
:core:sound           SoundEffects interface + generated tones via AudioTrack, persisted mute switch
:core:input           Generic commands (ADR 0001), CommandBus, key/press/back translators
:core:world3d         The 3D island with Filament: IslandView (Compose API), renderer, in-code island mesh, pure math
                      (camera, picking, routing, walking); Kenney models in assets/models/
:feature:profiles     Title, "Who is playing?", new profile form, parent gate, medal collection
:feature:parentarea   Parent area behind the parent gate: per child stars, medals, steps (changeable), last played
:feature:island       Island screen: 3D island + HUD overlay, stand dialog, taps/keys -> Commands
:feature:fox          The fox's maths mini-game: pure logic in package `...feature.fox.logic` + UI
```

Dependency rules: features depend only on `:core:*`, never on each other. `:core:model` and `:core:domain` are plain
Kotlin/JVM. Mini-game logic lives in its feature module in a `logic` package that has **no Android imports** and is
tested with plain JVM unit tests (e.g. `feature/fox/src/test/.../logic/`). `:app` is the only module that knows all
features; it maps navigation keys to their screens and collects every `MiniGameDefinition` into the `MiniGameRegistry`.

## How the island works

- `:feature:island` shows `IslandView(avatar, walkOrder, onStandTap, onGroundTap, onWalkFinish)` from
  `:core:world3d` and never sees a Filament type. Taps become `Command.Select("stand:fox")` or
  `Command.Select("ground:x,z")`, arrow keys/WASD `Command.Direction`; `IslandViewModel` turns them into a `WalkOrder`
  (state down); the scene reports `onWalkFinish(order)` (event up), and at a stand the stand dialog opens.
- Rendering (`core/world3d/.../filament/IslandRenderer.kt`): one Filament `Engine` per visit of the island, drawn into a
  `TextureView` (so the Compose HUD, dialogs and navigation transitions layer correctly) through `UiHelper`; frames come
  from the `Choreographer` only while the screen is resumed. Leaving the island (mini-game, medals, profile switch)
  destroys every Filament object; the avatar's pose survives in `rememberIslandSceneState()` (saveable).
- Materials: no `matc` step. Everything is glTF rendered with gltfio's ubershaders (`UbershaderProvider`): the Kenney
  `.glb` models, and the island itself, which `IslandModel` builds in code as an in-memory `.glb` (flat-shaded
  low-poly meshes, one colour material per colour). Light: one sun with shadows plus a two-band spherical-harmonics
  ambient light, PBR-neutral tone mapping, FXAA.
- Pure math without Android types lives in `core/world3d/.../math/` with JVM tests: camera rig and screen rays,
  ray/plane and ray/box picking, routing (round path, bending around the fountain), walking and smoothing.
- Only `filament-android` and `gltfio-android` are used; `filament-utils` is not needed (own math, no KTX/IBL files).

## Conventions

- Everything in code and developer docs is English. Child-facing texts only in `:core:i18n` string resources;
  resource names are the web keys with `.` replaced by `_` (e.g. `fox_task_plus`).
- Texts are shown in the **profile's** language, not the device language: `ProvideLanguage` wraps the UI so that
  `stringResource` resolves in that language, and `LocalizedStrings` does the same outside composition (texts to read
  aloud). Before a profile is chosen, the device default is used (Swedish if the device language starts with `sv`,
  else German). Language splits are disabled in the app bundle so both languages are always installed.
- Architecture after Google's guide: ViewModels expose `StateFlow` UI state, events go up. Repositories are the single
  source of truth.
- Koin: each module exposes its own Koin module (`dataModule`, `speechModule`, `foxModule`, ...); `:app` aggregates them in
  `appModule`. `KoinModulesTest` in `:app` verifies the graph. Every mini-game registers its `MiniGameDefinition` with a
  `named(<animal>)` qualifier.
- Input: mini-games and the island only react to `Command`s (ADR 0001); the system back gesture maps to `Command.Back`.
- Build logic lives in convention plugins in `build-logic/`:
  `animalpark.android.application`, `animalpark.android.library`, `animalpark.android.library.compose`,
  `animalpark.android.feature`, `animalpark.android.room`, `animalpark.jvm.library`, `animalpark.koin`.
  Versions only in `gradle/libs.versions.toml`. Android Lint runs on all modules (also the JVM ones) as part of `build`.
- AGP 9 built-in Kotlin is used, so Android modules do not apply `org.jetbrains.kotlin.android`.
- Code style: ktlint (Gradle plugin `org.jlleitschuh.gradle.ktlint`, applied by the convention plugins) with the
  `android_studio` style and the Compose rules (`io.nlopez.compose.rules`), configured in `.editorconfig`
  (PascalCase composables allowed, `LocalLanguage` is the allowed CompositionLocal). `ktlintCheck` runs in `build`
  and on CI; fix with `./gradlew ktlintFormat`. The included `build-logic` build is not checked. No detekt yet.

## Status

Milestone 1 (see the roadmap) is in progress. Real: profiles, parent gate, medal collection, progress rules, the fox's
task generator and its quiz, speech, sounds, per-profile language, the 3D island with walking avatar and stands.
