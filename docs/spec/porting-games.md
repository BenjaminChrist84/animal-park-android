# Porting a mini-game from the web app

The Android app catches up with the web app animal by animal. The web source is the specification.

## Where the specification is

- `.web-reference/` holds a read-only copy of the web app's source (`src/`, `docs/`, `GLOSSARY.md`); the web commit is in `.web-reference/COMMIT`. It is gitignored and refreshed by the coordinator. Never edit it, never commit it, never look for the web app anywhere else.
- A game's rules: `.web-reference/src/minigames/<animal>/` (logic, steps, tests). Its look: `.web-reference/src/ui/<animal>*.js|.css` and, for some games, a scene in the minigame folder. Texts: `.web-reference/src/i18n/de.json` and `sv.json` (keys starting with `<animal>.`, `stand.<animal>.`, `medal.<animal>`, plus `time.*` for the rooster; the owl's word lists are in `.web-reference/src/i18n/owl/`).
- Shared flow: `.web-reference/src/minigames/round.js`, `progress.js`, `finishRound.js`, `quizGame.js`. On Android these already exist in `:core:domain`, `:core:ui` and `:core:data`; reuse them.

## Rules

- **Behaviour is identical**: steps, start step per age, task generation, what counts as a mistake, what "completed" means, star and step rules (`star`, `stepChange`, `keepStep` overrides), round length. Port the web tests for the logic as JVM unit tests; add more where the web has none.
- **Logic is pure Kotlin** in package `...feature.<animal>.logic` without Android imports, with the random source injected.
- **Drawing**: plain Compose (Canvas, shapes, emoji, animations) in 2D (ADR 0004). Where the web draws a 3D scene inside the game (octopus maze, bear's Connect Four), draw an equivalent 2D Compose scene with the same elements and feedback (see ADR 0004 addendum). Keep it bright, friendly, large touch targets, and readable on a 360dp phone and a tablet, portrait and landscape.
- **Input**: only through `:core:input` generic commands (ADR 0001). Keyboard where the web supports it.
- **Texts**: game-specific strings go into the feature module's own `src/main/res/values/strings.xml` (German) and `values-sv/strings.xml` (Swedish), prefixed with the animal (`owl_task_spell`). Shared strings stay in `:core:i18n`. Strings are resolved in the profile's language like everywhere else.
- **Speech and sound**: read aloud what the web reads aloud, via `:core:speech`. Effects via `:core:sound`; a game-specific sound (e.g. the frog's tones) may be synthesized inside the feature module.
- **Registration**: the feature module provides `single<MiniGameDefinition>(named("<animal>"))` and a `<Animal>GameRoute(onDone)` composable. The scaffolding for this already exists; only fill it in.
- **Stay in your module**: change only `feature/<animal>/`. If you really need a change in a `:core:*` module, keep it small and additive (new function or parameter with a default), and say so in your report. Never touch another feature module, the island, or `:app` except where your brief says.
- **Done**: `./gradlew :feature:<animal>:build` and `./gradlew build` green (with OpenJDK 21, not GraalVM). Do not commit; the coordinator merges.
