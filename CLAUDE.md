# Animal Park for Android

The native Android version of Animal Park, a learning app for children aged 4–10. The web version is a separate project (`animal-park`); its rules and terms are adopted here.

## Language

- Everything in the code is written in English: identifiers, comments, commit messages, the README and other developer docs.
- Only the texts that children see in the app are in German or Swedish. Keep them in string resources (`values/` is German, the default; `values-sv/` is Swedish), never inline in the code: shared texts in `:core:i18n`, a mini-game's own texts in its feature module.

## Tech

- Kotlin, Jetpack Compose (Material 3), multi-module Gradle with convention plugins in `build-logic/` and a version catalog in `gradle/libs.versions.toml`.
- Koin for dependency injection, Room for storage, Navigation 3, Kotlin coroutines and Flow.
- The 3D island uses Filament directly, only inside `:core:world3d` (ADR 0004).
- Follow Google's app architecture guide: ViewModels expose immutable UI state as `StateFlow`, events go up, state goes down. Features depend only on `:core:*` modules, never on each other.
- Pure game logic (tasks, rounds, steps, progress rules) is plain Kotlin without Android dependencies and has unit tests.

## Workflow

- Verify changes with `./gradlew build` (compiles, lints and runs unit tests). For UI changes, also check the app on an emulator.
- Before every commit, scan the staged files for secrets and personal data (passwords, tokens, keys, e-mail addresses).
- Ask the user before committing or pushing. Commit messages carry no co-author or attribution lines.
- Repository: https://github.com/BenjaminChrist84/animal-park-android

## Project knowledge

- Domain terms: `GLOSSARY.md`. Use these terms consistently, also in code names.
- Architecture decisions: `docs/adr/`. Treat them as settled unless the user reopens them.
- Game rules ported from the web app: `docs/spec/` and, for every mini-game, the web source in `.web-reference/` (a gitignored, read-only copy; see `docs/spec/porting-games.md`). Ported logic must behave exactly like the web app.
- What comes next: `docs/ROADMAP.md`. Third-party assets and their licences: `docs/ASSETS.md`.
