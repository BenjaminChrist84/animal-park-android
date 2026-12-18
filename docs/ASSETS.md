# Assets

Third-party files in `core/world3d/src/main/assets/models/` (the same files and subfolders as `public/models/` in the web app). All of them are CC0 (public domain); crediting is voluntary, and we do it here.
In the web app, the rabbit's jump-and-run art and everything else in the 3D world (owl, octopus, chameleon, rooster, stands, decoration, water, sky, ...) is built in code, without image or font files. The Android app follows the same approach: anything not in the table below is drawn in code (`:core:world3d` for the island, Compose for the mini-games), and animal pictures in the UI are the system's emoji. The only bundled font is the owl's school font (see Fonts below).

| File(s) | Used for | Source | Licence |
| --- | --- | --- | --- |
| `pets/animal-fox.glb` | Grown-up fox | [Cube Pets 2.0 by Kenney](https://kenney.nl/assets/cube-pets) | [CC0 1.0](https://creativecommons.org/publicdomain/zero/1.0/) |
| `pets/animal-bee.glb` | Grown-up bee at the shapes stand (wings flap in code) | [Cube Pets 2.0 by Kenney](https://kenney.nl/assets/cube-pets) | CC0 1.0 |
| `pets/animal-bunny.glb` | Grown-up rabbit at the jump-and-run stand (hops in code) | [Cube Pets 2.0 by Kenney](https://kenney.nl/assets/cube-pets) | CC0 1.0 |
| `pets/animal-polar.glb` | Grown-up bear (recoloured brown in code, like on the web: `BearColors.kt` repaints the bear's own copy of the colour atlas) | [Cube Pets 2.0 by Kenney](https://kenney.nl/assets/cube-pets) | CC0 1.0 |
| `pets/animal-elephant.glb` | Grown-up elephant at the memory stand | [Cube Pets 2.0 by Kenney](https://kenney.nl/assets/cube-pets) | CC0 1.0 |
| `pets/animal-parrot.glb` | Grown-up parrot at the languages stand | [Cube Pets 2.0 by Kenney](https://kenney.nl/assets/cube-pets) | CC0 1.0 |
| `pets/animal-beaver.glb` | Grown-up beaver at the puzzle stand | [Cube Pets 2.0 by Kenney](https://kenney.nl/assets/cube-pets) | CC0 1.0 |
| `pets/animal-penguin.glb` | Grown-up penguin at the directions stand | [Cube Pets 2.0 by Kenney](https://kenney.nl/assets/cube-pets) | CC0 1.0 |
| `pets/animal-dog.glb` | Grown-up dog at the feelings stand | [Cube Pets 2.0 by Kenney](https://kenney.nl/assets/cube-pets) | CC0 1.0 |
| `pets/Textures/colormap.png` | Colour atlas of the Cube Pets models | [Cube Pets 2.0 by Kenney](https://kenney.nl/assets/cube-pets) | CC0 1.0 |
| `characters/character-female-b.glb` | Girl avatar, and the body of the cat and fox avatars (repainted in code to fur, paws and their own shirt colour, `AnimalChild.kt`; the human head is hidden) | [Mini Characters by Kenney](https://kenney.nl/assets/mini-characters) | CC0 1.0 |
| `characters/character-male-f.glb` | Boy avatar | [Mini Characters by Kenney](https://kenney.nl/assets/mini-characters) | CC0 1.0 |
| `characters/Textures/colormap.png` | Colour atlas of the Mini Characters models | [Mini Characters by Kenney](https://kenney.nl/assets/mini-characters) | CC0 1.0 |
| `nature/tree_*.glb` (default, oak, fat, detailed, palmDetailedTall, palmShort) | Trees and palms (Android: on the grass outside the round path and on the beach) | [Nature Kit 2.1 by Kenney](https://kenney.nl/assets/nature-kit) | CC0 1.0 |
| `nature/plant_bush*.glb`, `flower_*.glb`, `mushroom_redGroup.glb`, `stump_round.glb`, `log.glb`, `stone_*.glb`, `lily_large.glb` | Bushes, flowers, mushrooms, stumps, logs, beach stones, lily pads (Android: not used yet) | [Nature Kit 2.1 by Kenney](https://kenney.nl/assets/nature-kit) | CC0 1.0 |

The web app replaces the Nature Kit colours in code (`NATURE_COLORS` in `src/world/island.js`) so they fit a sunny island; the Android island does the same (`NATURE_COLORS` in `IslandRenderer.kt`) and also makes them matte (the files say `metallicFactor: 1`).

Notes for Android (gltfio):
- The Nature Kit files list node 1 (a child of `tmpParent`) as the scene root, which gltfio rejects. `GlbFixes.sceneRootFromParent` patches this in memory when loading; the files stay unchanged.
- Cube Pets and Mini Characters both reference `Textures/colormap.png`; each model folder gets its own gltfio `ResourceLoader`, so the two atlases do not mix.
- The stands, the island ground and the fountain are built in code (`IslandModel.kt`). The grown-up owl, octopus, chameleon, rooster, frog and squirrel (Cube Pets has none of them) are built in code in the Cube Pets style like the web's `animals/<animal>.js` (`Owl.kt`, `Octopus.kt`, `Chameleon.kt`, `Rooster.kt`, `Frog.kt`, `Squirrel.kt`); `GrownUpAnimals.kt` places them. The elephant, the parrot, the beaver, the penguin and the dog have a simple code-built stand-in (two spheres) that is hidden once their Cube Pets model has loaded, like the web's model slots; it only shows if the model file cannot be loaded.
- The heads and tails of the cat and fox avatars are built in code (`AnimalChild.kt`, like the web's `animals/animalChild.js`) and hang on the bones of the girl's body; the Cube Pets cat is no longer bundled.
- The trees that fade (see spec/island.md) are loaded a second time with their materials patched to blend in memory (`GlbFixes.blended`); the files stay unchanged.
- The pictures of the stand decoration (roof signs, counter tiles of the squirrel, beaver, penguin and dog) are painted in code with Android's `Canvas` (`DecorAtlasPainter.kt`, emoji from the system font, like the web's canvas) into one atlas, which goes into the island `.glb` as a JPEG. No image file is bundled for them.

## Fonts

| File | Used for | Source | Licence |
| --- | --- | --- | --- |
| `feature/owl/src/main/res/font/andika_bold.ttf` (Andika Bold, unmodified) | The owl's letters and words: answer tiles, chalkboard, spelling slots and feedback. Its character variant `cv39` (turned on in code) gives the lowercase "l" a tail, so it differs from a capital "I". | [Andika by SIL International](https://software.sil.org/andika/), file from [google/fonts](https://github.com/google/fonts/tree/main/ofl/andika) | [SIL Open Font License 1.1](https://openfontlicense.org/) (Reserved Font Names "Andika" and "SIL"; bundling the unmodified file is allowed; a subset or other modified version must be renamed) |

## Adding a model

1. Check on the source page that the licence is CC0.
2. Put the `.glb` (and its texture folder, if it has one) under `core/world3d/src/main/assets/models/`.
3. Load it with gltfio inside `:core:world3d` (external textures through the resource loader from assets), with a primitive placeholder.
4. Add a row to the table above.
