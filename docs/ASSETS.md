# Assets

Third-party files in `core/world3d/src/main/assets/models/` (the same files and subfolders as `public/models/` in the web app). All of them are CC0 (public domain); crediting is voluntary, and we do it here.
In the web app, the rabbit's jump-and-run art and everything else in the 3D world (owl, octopus, chameleon, rooster, stands, decoration, water, sky, ...) is built in code, without image or font files. The Android app follows the same approach: anything not in the table below is drawn in code (`:core:world3d` for the island, Compose for the mini-games), and animal pictures in the UI are the system's emoji.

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
- The stands, the island ground, the fountain and the placeholder animals (owl, octopus, chameleon, rooster) are built in code (`IslandModel.kt`).

## Adding a model

1. Check on the source page that the licence is CC0.
2. Put the `.glb` (and its texture folder, if it has one) under `core/world3d/src/main/assets/models/`.
3. Load it with gltfio inside `:core:world3d` (external textures through the resource loader from assets), with a primitive placeholder.
4. Add a row to the table above.
