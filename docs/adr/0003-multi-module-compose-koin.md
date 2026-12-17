# 0003. Native Android app: multi-module Gradle, Compose and Koin

Status: accepted

## Context
Animal Park exists as a web app (Three.js, plain JavaScript). A native Android app is to follow, built along Google's current guidelines. It will grow to many animals with their own mini-games, so the code base has to stay easy to navigate and fast to build.

## Decision
- **Kotlin only, Jetpack Compose only** (Material 3), no XML layouts and no Fragments.
- **Multi-module Gradle** in the style of Google's "Now in Android": an `:app` module, `:core:*` modules for shared code and one `:feature:*` module per screen group and per mini-game. Shared build setup lives in convention plugins in the included build `build-logic/`; versions live in `gradle/libs.versions.toml`.
- **Koin** for dependency injection (not Hilt). Each module exposes its own Koin module.
- **Architecture after Google's app architecture guide**: UI layer (Compose + ViewModel with `StateFlow` UI state, unidirectional data flow), optional domain layer (use cases, pure Kotlin), data layer (repositories as the single source of truth).
- **Room** for profiles and progress; **Navigation 3** for navigation.
- Android-only, not Kotlin Multiplatform. Pure game logic is still kept in plain Kotlin modules without Android dependencies, so a later move to KMP stays possible.

We turned down:
- Kotlin Multiplatform from the start: more setup, no second native platform planned yet.
- Hilt: the user prefers Koin.
- One single module: simple at first, but builds slow down and boundaries between mini-games blur.

## Consequences
A new mini-game is a new `:feature:<animal>` module that depends on `:core:*` only, never on another feature. More Gradle files, but each module is small and builds in parallel.
