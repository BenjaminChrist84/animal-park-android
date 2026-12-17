# Roadmap

Settled terms are in [GLOSSARY.md](../GLOSSARY.md), settled decisions in [adr/](adr/), ported game rules in [spec/](spec/).

## Milestone 1: foundation and the fox

- Multi-module project, convention plugins, version catalog, Koin, Room, Navigation 3, CI on GitHub Actions
- Profiles (create, choose, delete behind the parent gate), avatar, age, language per profile
- German and Swedish texts, read aloud with TextToSpeech; short sound effects
- Stars, difficulty steps, medals and the medal collection (ADR 0002)
- The island in 3D with Filament (spec/island.md)
- The fox's maths mini-game (spec/fox.md)

## Later

- The other animals, ported from the web app one by one: owl, octopus, bear, chameleon, bee, rooster, rabbit, elephant, frog, parrot (all built on the web; spec in `.web-reference/`, see spec/porting-games.md).
  - Next, to port: the squirrel (sorting), the beaver (puzzles), the penguin (left, right and directions; uses the `Undo` command, ADR 0001) and the dog (recognising feelings). Their modules, stands (outer round path at 135, 180, 225 and 270 degrees, now all seven outer places are taken) and placeholder figures exist; the games, the stand decoration and the real models are still missing.
  - Ask before inventing other animals.
- Catch up with later web changes:
  - Parent area ("Elternbereich", GLOSSARY) behind the parent gate: per profile each animal's stars, medal, difficulty step and last play; only the difficulty step can be changed.
  - Wait until the speech has finished before the next task starts (web cec90ab, `src/minigames/afterSpeech.js`).
  - The elephant's memory as one to three boards per round that grow with the step, mistakes counted over the round, up to 3 per board (web 6302c90, GLOSSARY "Round").
  - Cube Pets models for the grown-up elephant, parrot, beaver, penguin and dog instead of the code-built placeholders (docs/ASSETS.md).
- Milestone 1b: the grown island (outer round path, elephant, frog and parrot stands, web path finding and obstacles); see spec/island.md.
- Island music, day and night, more decoration (benches, signposts, lamps, arch, jetty).
- More input: keyboard, gamepad, later speech and gestures (ADR 0001).
- Google Play release: store listing (title, descriptions, screenshots) in German and Swedish, data-safety form, Families policy / Designed for Families compliance.
- Accounts and sync across devices: deliberately postponed.
