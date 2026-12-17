# Assets

Third-party files in `core/world3d/src/main/assets/models/` (the same files and subfolders as `public/models/` in the web app). All of them are CC0 (public domain); crediting is voluntary, and we do it here.
In the web app, the rabbit's jump-and-run art and everything else in the 3D world (owl, octopus, chameleon, rooster, stands, decoration, water, sky, ...) is built in code, without image or font files. The Android app follows the same approach: anything not in the table below is drawn in code (`:core:world3d` for the island, Compose for the mini-games), and animal pictures in the UI are the system's emoji. The only bundled font is the owl's school font (see Fonts below).

| File(s) | Used for | Source | Licence |
| --- | --- | --- | --- |
| `pets/animal-fox.glb` | Fox avatar and grown-up fox | [Cube Pets 2.0 by Kenney](https://kenney.nl/assets/cube-pets) | [CC0 1.0](https://creativecommons.org/publicdomain/zero/1.0/) |
| `pets/animal-cat.glb` | Cat avatar | [Cube Pets 2.0 by Kenney](https://kenney.nl/assets/cube-pets) | CC0 1.0 |
| `pets/animal-bee.glb` | Grown-up bee at the shapes stand (wings flap in code) | [Cube Pets 2.0 by Kenney](https://kenney.nl/assets/cube-pets) | CC0 1.0 |
| `pets/animal-bunny.glb` | Grown-up rabbit at the jump-and-run stand (hops in code) | [Cube Pets 2.0 by Kenney](https://kenney.nl/assets/cube-pets) | CC0 1.0 |
| `pets/animal-polar.glb` | Grown-up bear (on the web recoloured brown in code; on Android not yet, it is still white) | [Cube Pets 2.0 by Kenney](https://kenney.nl/assets/cube-pets) | CC0 1.0 |
| `pets/Textures/colormap.png` | Colour atlas of the Cube Pets models | [Cube Pets 2.0 by Kenney](https://kenney.nl/assets/cube-pets) | CC0 1.0 |
| `characters/character-female-b.glb` | Girl avatar | [Mini Characters by Kenney](https://kenney.nl/assets/mini-characters) | CC0 1.0 |
| `characters/character-male-f.glb` | Boy avatar | [Mini Characters by Kenney](https://kenney.nl/assets/mini-characters) | CC0 1.0 |
| `characters/Textures/colormap.png` | Colour atlas of the Mini Characters models | [Mini Characters by Kenney](https://kenney.nl/assets/mini-characters) | CC0 1.0 |
| `nature/tree_*.glb` (default, oak, fat, detailed, palmDetailedTall, palmShort) | Trees and palms (Android: on the grass outside the round path and on the beach) | [Nature Kit 2.1 by Kenney](https://kenney.nl/assets/nature-kit) | CC0 1.0 |
| `nature/plant_bush*.glb`, `flower_*.glb`, `mushroom_redGroup.glb`, `stump_round.glb`, `log.glb`, `stone_*.glb`, `lily_large.glb` | Bushes, flowers, mushrooms, stumps, logs, beach stones, lily pads (Android: not used yet) | [Nature Kit 2.1 by Kenney](https://kenney.nl/assets/nature-kit) | CC0 1.0 |

The web app replaces the Nature Kit colours in code (`NATURE_COLORS` in `src/world/island.js`) so they fit a sunny island; the Android island does the same (`NATURE_COLORS` in `IslandRenderer.kt`) and also makes them matte (the files say `metallicFactor: 1`).

Notes for Android (gltfio):
- The Nature Kit files list node 1 (a child of `tmpParent`) as the scene root, which gltfio rejects. `GlbFixes.sceneRootFromParent` patches this in memory when loading; the files stay unchanged.
- Cube Pets and Mini Characters both reference `Textures/colormap.png`; each model folder gets its own gltfio `ResourceLoader`, so the two atlases do not mix.
- The stands, the island ground, the fountain and the placeholder animals (owl, octopus, chameleon, rooster, elephant, frog, parrot, squirrel, beaver, penguin, dog) are built in code (`IslandModel.kt`).
- The web app takes the grown-up elephant, parrot, beaver, penguin and dog from Cube Pets (`pets/animal-elephant.glb`, `animal-parrot.glb`, `animal-beaver.glb`, `animal-penguin.glb`, `animal-dog.glb`, same source and licence as the other Cube Pets). They are not in the Android assets yet (see ROADMAP); add their rows to the table when they are copied over. The squirrel, like the frog, has no Cube Pets model and stays built in code.

## Fonts

| File | Used for | Source | Licence |
| --- | --- | --- | --- |
| `feature/owl/src/main/res/font/andika_bold.ttf` (Andika Bold, unmodified) | The owl's letters and words: answer tiles, chalkboard, spelling slots and feedback. Its character variant `cv39` (turned on in code) gives the lowercase "l" a tail, so it differs from a capital "I". | [Andika by SIL International](https://software.sil.org/andika/), file from [google/fonts](https://github.com/google/fonts/tree/main/ofl/andika) | [SIL Open Font License 1.1](https://openfontlicense.org/) (Reserved Font Names "Andika" and "SIL"; bundling the unmodified file is allowed; a subset or other modified version must be renamed) |

## Adding a model

1. Check on the source page that the licence is CC0.
2. Put the `.glb` (and its texture folder, if it has one) under `core/world3d/src/main/assets/models/`.
3. Load it with gltfio inside `:core:world3d` (external textures through the resource loader from assets), with a primitive placeholder.
4. Add a row to the table above.
