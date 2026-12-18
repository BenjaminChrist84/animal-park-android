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
| squirrel (outer) | 135 | #c8642a |
| beaver (outer) | 180 | #7a4a24 (stripe #6fb7d9) |
| penguin (outer) | 225 | #3b8beb |
| dog (outer) | 270 | #d9a25c (stripe #e85d5d) |

All seven places on the outer path are taken (never east, the way to the jetty).

- A stand is a simple counter with a coloured roof (boxes/primitives are fine), with a 0.35 high step behind the counter (the octopus: a wooden tub of sea water instead, like the web's `pool`). The grown-up animal stands behind the counter at the stand's animal height (web `animalHeight`: bear 0.35, rabbit 0.65, bee 0.85, chameleon 1.06, all others 0.5), on its prop: the chameleon on its branch, the rooster on its straw bale, the rabbit on its carrot crate, the frog and the squirrel on their stumps, the octopus in its tub, the bee hovering. Kenney models where they exist (fox: `pets/animal-fox.glb`, bee: `pets/animal-bee.glb`, rabbit: `pets/animal-bunny.glb`, bear: `pets/animal-polar.glb` recoloured brown like the web's `paintBearBrown`; elephant, parrot, beaver, penguin, dog: `pets/animal-<id>.glb`, with a two-sphere stand-in that is hidden once the model has loaded); the rabbit hops twice every five seconds and the bee hovers and drifts like on the web (`createGrownUpAnimal`). The owl, the octopus, the chameleon, the rooster and the frog are built in code like the web's `models.js` (`Owl`, `Octopus`, `Chameleon`, `Rooster`, `Frog`), the squirrel like `animals/squirrel.js` (`Squirrel`), all with their idle movement: the owl breathes, blinks, looks around and lifts its wings; the octopus bobs and waves its eight tentacles; the chameleon sways, rolls its eyes, flicks its tongue and runs through the rainbow; the rooster bobs and crows (puffs up, beak open, wings flapping); the frog blinks and croaks with its throat sac; the squirrel swishes its tail, twitches its ears and nibbles. Differences from the web: the Kenney models keep the Android heights (fox, bear and bee 1.8, rabbit 1.9, elephant 1.8, parrot 1.55, beaver 1.62, penguin 1.71, dog 1.7 units), which are up to a fifth larger than the web's scale; three.js's `RoundedBoxGeometry` is ported (`MeshBuilder.roundedBox`), the eyelids and the chameleon's colours as well; the chameleon's colours are three.js HSL colours taken as linear RGB, like three.js does with colour management.
- Every stand is decorated like the web: the squirrel's, beaver's, penguin's and dog's like `standDecor/<animal>.js` (`StandDecor.kt`), the older stands like `standDecor.js` (`OlderStandDecor.kt`): a picture sign on the roof (the rooster: a clock with real-time hands and a weather vane), pictures on the counter front, props on the counter and beside the stand, bunting, fairy lights, a lantern and moving parts (falling leaves, a hovering puzzle piece, a jumping fish, a bouncing ball, two flying bees, three floating notes, the parrot's two waving flags). All pictures come from one shared atlas painted at start-up (`DecorAtlas`, `DecorAtlasPainter`, 1024 × 2688). The signs show pictures and symbols only ("1 2 3", "A B C", flags), so they look the same in German and Swedish, like on the web. Differences from the web:
  - The pyramid roof carries the sign (and the rooster's clock) on its front edge, without posts; fairy lights hang under the edge, bunting starts at the sign's top corners.
  - Bunting and fairy lights hang still; at night lanterns, fairy lights, roofs and the rooster's clock glow (see Day and night), without the web's halos.
  - The hourglass has no glass, the weather-vane rooster is a few flat pieces, puzzle pieces have no holes, Connect Four discs go through the board.
  - The elephant's two left memory cards and the dog's counter bowl lie a few centimetres further in, clear of the Android stand's front posts.
  - The stand footprint (`standFootprint`) is the web's and covers the stand with its decoration, so no extra obstacles are registered for it.
- The avatar starts on the plaza at (0, 3.2) looking north. Avatar models: girl `characters/character-female-b.glb`, boy `characters/character-male-f.glb`, cat `pets/animal-cat.glb`, fox `pets/animal-fox.glb`.
- A few Kenney trees on the grass outside the round path are welcome but optional.
- Kenney `.glb` files reference an external `Textures/colormap.png`; load it through gltfio's resource loader from assets.

## Interaction

- Camera: perspective, looking down at the island at an angle (about 45°), following the avatar loosely. Its heading follows the web (`.web-reference/src/world/cameraRig.js`, ported as `CameraHeading`): it looks outwards from the plaza across the avatar, so every stand is seen from the front when the avatar visits it; on the plaza (within 4 units of the centre, fully from 7) it keeps its heading; turns are damped (rate 1.8/s, at most 0.9 rad/s). Keyboard steps are turned with the camera (`screenToGround`).
- Android only, a deliberate deviation from the web (touch only, no keys): the child pinches with two fingers to zoom the camera continuously between 15 (near) and 33 (far) units from its focus (`CameraZoom`), and drags one finger sideways to turn the camera's heading around the island (a drag across the whole view turns it by half a circle, the near side moving with the finger; the pitch stays 45°, vertical drags do nothing). A new island starts at 24 units on a phone in portrait (window taller than wide and narrower than 600 dp) and at 33 on tablets and in landscape; while the child has not zoomed, turning the device switches between the two. The chosen zoom stays while the app runs (walking, mini-games, turning the device); switching the profile or restarting the app starts at the start distance again; it is not saved per profile. A heading turned by hand stays while the avatar stands; when the avatar starts walking, the automatic heading (`CameraHeading`) takes over again and turns smoothly. Nearer, the camera follows the avatar more closely (from 0.75 of its distance from the plaza at 33 units to all of it at 15), so the avatar stays in the picture. Only a short press without movement is a tap (`IslandGesture`, `TapClassifier`); a drag or a second finger never is, and once a second finger touched, the gesture does not turn the camera any more. Taps pick with the camera as shown, at any zoom and heading. The look-over to a stand that opens starts from and returns to the child's zoom and heading.
- When the free part of the screen below the HUD is wider than tall (landscape), the camera frames the island in that part (field of view and picture shift), so no stand hides behind the HUD buttons.
- Tap a stand → the avatar walks to the stand's visit point (2.2 units in front of the counter, towards the plaza) along the path graph (`createPathGraph` + `planRoute`, Dijkstra, plaza ring and spokes weighted 1.25), with legs that would cross an obstacle detoured (`obstacleMap.avoid`). Walk speed 5 units/s, turning to face the walking direction.
- On arrival, a stand dialog opens: the animal's greeting (fox: `stand.fox.greeting`) read aloud, buttons "Play" (big, full width), below it "Hear again" and "Bye" as two equal buttons (stacked when a label does not fit). Animals without a mini-game yet greet with their own greeting if it exists and then say `stand.comingSoon`. At a closed stand (challenge mode, core-rules.md) the animal sleeps, says how many stars are missing, and there is no "Play".
- Tap the ground → the avatar walks there around obstacles (`obstacleMap.findRoute`, grid A*), within the walk radius 26 or on the jetty. Keyboard walking slides along obstacles (`obstacleMap.slide`). Obstacles: stands, fountain, benches, flower beds, signposts, arch pillars, lamp posts, tree trunks (`parkFootprints`, `decorationFootprints`). Port all footprint kinds, but register only those of objects Android actually renders, so the avatar never walks around something invisible.
- HUD on the island: profile card (name, avatar, worn medal; tap opens the medal collection), language flag (DE/SV; Android only: it shows the active language, the web shows the other one; a tap switches), mute button, "switch profile". In challenge mode also the next stand's animal and "noch 2 ⭐" (on phones below the profile card); a tap reads it out.
- Closed stands (web `closedStand.js`, ported in `ClosedStand` and `Fireworks` in `:core:world3d`): a canvas cover over the pyramid roof, a red cord in front of the counter, a padlock on the sign (on the roof's front edge where a stand has no sign), the animal nodding and breathing in slow motion with three Z letters floating up. A stand that a star opened opens back on the island: sparkles, the lock springs off, the cover rolls back, the cord drops, the animal wakes with a hop and three rockets burst in the stand's colours. The camera looks over to the first stand that opens (web `cameraRig.js` `tourBlend`, ported as `StandLookOver`): it flies in 1.4 s to 9 units in front of the stand (12 when the view is narrower than 0.8), 3.6 high, looking at the stand 4.2 high, stays 4.6 s and flies back; the stand opens when the camera is there. Walking more than 0.3 units ends it at once (the stand then opens right away). There is no look-over when the system's animations are off ("Remove animations"). While asleep, the animal's own idle movement runs in slow motion, like on the web. Simplifications: the Z letters are flat 3D letters that shrink instead of fading, the sparks are a pool of small balls in eight colours (nearest to the stand's colours) that shrink as they fade, a burst has 40 sparks instead of 70.
- While a mini-game runs, the island is paused (no rendering work).

## Day and night

The island follows the device's clock like the web (`daylight.js`, `daynight.js`, `sky.js`, `environment.js`, `lamps.js`, `world.js`), ported in `:core:world3d`, package `daylight` (`Daylight.kt` = `computeDaylight`, `IslandClock` = `createClock`, `DayNight` = `createDayNight`, `StandLight` = `createStandLight`, with the web's tests) and `filament/IslandLights.kt`.

- Sun and moon follow the NOAA formula for latitude 57° and the meridian of the device's standard time zone, so sunrise and sunset shift with the seasons; the moon has its real phase. Every 30 s the light is evaluated again and the scene blends towards it (1.5 s), so nothing jumps; after a mini-game or the background it jumps to the current time.
- One sun light: the sun by day, the moon by night (whichever is stronger), with the web's colours and intensities, shadows never lower than 16°. The ambient light follows the web's hemisphere colours and intensity.
- In the evening (`lightsOn`, around sunset) the glass of lamp posts and lanterns, the fairy-light bulbs, the stand roofs (warmly) and the rooster's big clock glow, and two warm point lights shine: one over the fountain, one at the stand the avatar is near (within 6 units; it fades out, moves and fades in at 1.5/s). The point lights stay in the scene by day at intensity 0, so no shader is rebuilt when they switch on (both cases are compiled in the warm-up frames).
- The far sea fades into the horizon colour of the time of day (Filament fog from 50 units, 90 % at 125, standing in for the web's linear fog 50–125); the clear colour is the horizon colour too.
- The music plays its night arrangement while the lamps are on (`IslandDaylight.isNight`, see music.md).
- Testing: a debug build takes the web's URL parameters as a launch extra, e.g. `adb shell am start -S -n io.github.benjaminchrist84.animalpark/.MainActivity --es islandClock "'date=2026-12-21&time=22:00&speed=60'"` (`time`, `date`, `speed` like the web's `?time=…`). Release builds ignore it; there is no switch in the app.

Differences from the web:

- **No sky dome, stars, sun or moon discs, sun glow or clouds.** The Android camera always looks down at 45° and never sees above the horizon (the web's camera sees a strip of sky), so they would never be visible. The sky's colour shows only in the fog over the far sea.
- **No halos and no pools of light** (the web's additive sprites around lamps and bulbs and on the ground): gltfio's materials have no additive blending. The two point lights give the pools at the plaza and the near stand; the glass and bulbs glow.
- **Colours relative to the Android day.** The island was tuned by day before it had a night, so the sun's and the ambient light's colours are the Android day colours scaled by how the web's colours differ from its day colours, and the intensities by the web's ratio to its day values. The exposure stays the same at night.
- **Fairy lights** are lit like other surfaces and glow in their own colour with the evening lights (on the web they are unlit, 72 % bright by day).
- **Exponential fog** instead of linear; the flickering of the web's halos is left out.
- **`isNight` reads the clock** (cached for 10 s) instead of the island's blended light, so it is also right while the island is not shown (start screens, medal collection).

## Performance

- Target 60 fps on a mid-range phone/tablet. Day and night add two point lights (no shadows), fog and a few material parameters per frame; the ambient light is rebuilt only when its colours change. On the tablet emulator the frame rate was the same by day, by night and without the change (the emulator's frame time varies between 80 and 115 ms either way); not measured on a real phone yet. Render only while the island is visible (pause the Choreographer callback when the screen is not shown or a mini-game is open).
- The Filament world (engine, models, compiled shaders) is built once per process and kept: a new engine has to compile all shaders again, which took 1.5–10 s on the emulator. It is preloaded shortly after the app starts (`IslandPreloader`, with one off-screen frame to compile the shaders), so the first visit, returning from a mini-game and rotating show the island at once. Only the surface is released when the composable leaves. While the world is not ready, the island shows a loading picture (island emoji and spinner).
