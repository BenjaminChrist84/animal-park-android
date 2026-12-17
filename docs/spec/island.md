# The island

The web island is a small theme park in 3D. The first Android milestone builds a simpler version of it with Filament (ADR 0004); more decoration comes later.

## Layout (same numbers as the web, world units, y up)

Directions are compass angles in degrees seen from above: 0 = north (−z), 90 = east (+x), 180 = south (+z).
`compass(angle, distance) = (x = sin(angle) * distance, z = −cos(angle) * distance)`.

> **Source of truth:** `.web-reference/src/world/parkLayout.js`, `pathfinding.js`, `obstacles.js`, `decorationPlan.js` and their tests (a gitignored read-only copy of the web source; its commit is in `.web-reference/COMMIT`). Where this page and the reference differ, the reference wins.

- Island: grass disc, radius 27; beach ring to radius 29; sea around it (a large flat blue plane is enough).
- Plaza in the middle: radius 3.6, with a fountain (radius 1.5; a simple cylinder is enough).
- Inner round path: radius 9.5, width 1.3. Outer round path: radius 19.5. Four straight spokes from the plaza at 0°, 90°, 180°, 270° to the inner path, continued as avenues to the outer path. The east (90°) avenue continues as the boulevard to the beach and jetty.
- Eight stands on the inner path at distance 14 (octopus 15.5), stands on the outer path at distance 24 (19.5 + 4.5), each facing the plaza:

| Stand | Angle | Roof colour |
| --- | --- | --- |
| bear | 22.5 | #c0392b |
| octopus | 67.5 (distance 15.5) | #8e5bd0 |
| owl | 112.5 | #6b8e4e |
| rabbit | 157.5 | #f28c28 |
| rooster | 202.5 | #3b82c4 |
| bee | 247.5 | #f4b400 |
| chameleon | 292.5 | #e85d9a |
| fox | 337.5 | #e8742a |
| elephant (outer) | 0 | #7d8fa8 |
| frog (outer) | 45 | #2e9e6a |
| parrot (outer) | 315 | #d63a3a (stripe #2f7fd8) |

Free places on the outer path for later animals: 135, 180, 225, 270.

- A stand is a simple counter with a coloured roof (boxes/primitives are fine). The grown-up animal stands at it: use the Kenney models where they exist (fox: `pets/animal-fox.glb`, bee: `pets/animal-bee.glb`, rabbit: `pets/animal-bunny.glb`, bear: `pets/animal-polar.glb`), a simple coloured placeholder for the others (elephant #9aa5b4, frog #4fae45, parrot #e2362b: two stacked spheres with eyes, like the web).
- The avatar starts on the plaza at (0, 3.2) looking north. Avatar models: girl `characters/character-female-b.glb`, boy `characters/character-male-f.glb`, cat `pets/animal-cat.glb`, fox `pets/animal-fox.glb`.
- A few Kenney trees on the grass outside the round path are welcome but optional.
- Kenney `.glb` files reference an external `Textures/colormap.png`; load it through gltfio's resource loader from assets.

## Interaction

- Camera: perspective, looking down at the island at an angle (about 45°), following the avatar loosely.
- Tap a stand → the avatar walks to the stand's visit point (2.2 units in front of the counter, towards the plaza) along the path graph (`createPathGraph` + `planRoute`, Dijkstra, plaza ring and spokes weighted 1.25), with legs that would cross an obstacle detoured (`obstacleMap.avoid`). Walk speed 5 units/s, turning to face the walking direction.
- On arrival, a stand dialog opens: the animal's greeting (fox: `stand.fox.greeting`) read aloud, buttons "Play", "Hear again", "Bye". Animals without a mini-game yet (everyone but the fox on Android for now) greet with their own greeting if it exists and then say `stand.comingSoon`.
- Tap the ground → the avatar walks there around obstacles (`obstacleMap.findRoute`, grid A*), within the walk radius 26 or on the jetty. Keyboard walking slides along obstacles (`obstacleMap.slide`). Obstacles: stands, fountain, benches, flower beds, signposts, arch pillars, lamp posts, tree trunks (`parkFootprints`, `decorationFootprints`). Port all footprint kinds, but register only those of objects Android actually renders, so the avatar never walks around something invisible.
- HUD on the island: profile card (name, avatar, worn medal; tap opens the medal collection), language flag (DE/SV), mute button, "switch profile".
- While a mini-game runs, the island is paused (no rendering work).
- Day/night after the device's clock is a later step, not part of this milestone.

## Performance

- Target 60 fps on a mid-range phone/tablet. Render only while the island is visible (pause the Choreographer callback when the screen is not shown or a mini-game is open). Release all Filament objects when the composable leaves.
