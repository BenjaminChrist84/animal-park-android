# Roadmap

Settled terms are in [GLOSSARY.md](../GLOSSARY.md), settled decisions in [adr/](adr/), ported game rules in [spec/](spec/).

## Milestone 1: foundation and the fox

- Multi-module project, convention plugins, version catalog, Koin, Room, Navigation 3, CI on GitHub Actions
- Profiles (create, choose, delete behind the parent gate), avatar, age, language per profile
- German and Swedish texts, read aloud with TextToSpeech; short sound effects
- Stars, difficulty steps, medals and the medal collection (ADR 0002)
- Switching the avatar from the profile card or the island's name badge, each avatar with its own stars and medals (web d1b8655); the medal collection moves to a 🏅 HUD button; a 👥 button beside the name badge goes back to the profile list (web e512d4b)
- The parent area behind the parent gate: per child each animal's stars, medal, step (changeable) and when it was last played
- Challenge mode (web 7517f1d): stands open one by one with the stars of all avatars, closed stands on the island, the opening celebration, the HUD's next stand, locks in the medal collection and the switch in the parent area
- The island in 3D with Filament (spec/island.md); Android only: pinch to zoom and drag to turn the camera, the language flag shows the active language
- The island's models like the web (web e619cb5, 0f85b1f, 7d308bb): the owl, octopus, chameleon, rooster, frog and squirrel built in code in the Cube Pets style; the cat and fox avatars walk upright on the girl's body with code-built heads and tails; trees in front of the avatar or a looked-at stand turn see-through and the look-over flies in an arc over the trees; the octopus stands behind its counter instead of in a tub (web e512d4b)
- The fox's maths mini-game (spec/fox.md)
- Island music: the web's background music, synthesized in code, softer on the start screens, silent in mini-games and in the background, quieter while the voice speaks (spec/music.md)
- Day and night on the island after the device's clock: sun, moon, ambient light, glowing lamps and stand lights, the music's night arrangement (spec/island.md)

## Later

- The other animals, ported from the web app one by one: owl, octopus, bear, chameleon, bee, rooster, rabbit, elephant, frog, parrot (all built on the web; spec in `.web-reference/`, see spec/porting-games.md).
  - Next, to port: the squirrel (sorting), the beaver (puzzles), the penguin (left, right and directions; uses the `Undo` command, ADR 0001) and the dog (recognising feelings). Their modules, stands (outer round path at 135, 180, 225 and 270 degrees, now all seven outer places are taken), grown-up animals (Cube Pets; the squirrel built in code) and stand decoration exist; the games are still missing.
  - Ask before inventing other animals.
- Milestone 1b: the grown island (outer round path, elephant, frog and parrot stands, web path finding and obstacles); see spec/island.md.
- More input: keyboard, gamepad, later speech and gestures (ADR 0001).
- Google Play release: store listing (title, descriptions, screenshots) in German and Swedish, data-safety form, Families policy / Designed for Families compliance.
- Accounts and sync across devices: deliberately postponed.
