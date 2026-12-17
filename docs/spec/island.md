# The island (first milestone)

The web island is a small theme park in 3D. The first Android milestone builds a simpler version of it with Filament (ADR 0004); more decoration comes later.

## Layout (same numbers as the web, world units, y up)

Directions are compass angles in degrees seen from above: 0 = north (−z), 90 = east (+x), 180 = south (+z).
`compass(angle, distance) = (x = sin(angle) * distance, z = −cos(angle) * distance)`.

- Island: grass disc, radius 19; beach ring to radius 21; sea around it (a large flat blue plane is enough).
- Plaza in the middle: radius 3.6, with a fountain (radius 1.5; a simple cylinder is enough).
- Round path: radius 9.5, width 1.3. Four straight spokes from the plaza at 0°, 90°, 180°, 270°.
- Eight stands at distance 14 (octopus 15.5), each facing the plaza:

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

- A stand is a simple counter with a coloured roof (boxes/primitives are fine). The grown-up animal stands at it: use the Kenney models where they exist (fox: `pets/animal-fox.glb`, bee: `pets/animal-bee.glb`, rabbit: `pets/animal-bunny.glb`, bear: `pets/animal-polar.glb`), a simple coloured placeholder for the others.
- The avatar starts on the plaza at (0, 3.2) looking north. Avatar models: girl `characters/character-female-b.glb`, boy `characters/character-male-f.glb`, cat `pets/animal-cat.glb`, fox `pets/animal-fox.glb`.
- A few Kenney trees on the grass outside the round path are welcome but optional.
- Kenney `.glb` files reference an external `Textures/colormap.png`; load it through gltfio's resource loader from assets.

## Interaction

- Camera: perspective, looking down at the island at an angle (about 45°), following the avatar loosely.
- Tap a stand → the avatar walks to the stand's visit point (2.2 units in front of the counter, towards the plaza), turning to face its walking direction (walk speed 5 units/s). Straight lines are enough for this milestone (a direct line to the round path, along it, then to the stand is nicer; pathfinding like the web comes later).
- On arrival, a stand dialog opens: the animal's greeting (fox: `stand.fox.greeting`) read aloud, buttons "Play", "Hear again", "Bye". Animals without a mini-game yet say `stand.comingSoon`.
- Tap the ground → the avatar walks there (stay within radius 18).
- HUD on the island: profile card (name, avatar, worn medal; tap opens the medal collection), language flag (DE/SV), mute button, "switch profile".
- While a mini-game runs, the island is paused (no rendering work).
- Day/night after the device's clock is a later step, not part of this milestone.

## Performance

- Target 60 fps on a mid-range phone/tablet. Render only while the island is visible (pause the Choreographer callback when the screen is not shown or a mini-game is open). Release all Filament objects when the composable leaves.
