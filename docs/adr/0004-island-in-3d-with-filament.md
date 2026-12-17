# 0004. The island in 3D with Filament

Status: accepted

## Context
The web app shows the island in 3D with Three.js and CC0 low-poly models from Kenney (`.glb`). The Android app should look close to it. Options looked at: SceneView (a community wrapper around Filament for Compose), Filament directly, a game engine embedded as a library (Godot, Unity), a WebView with the Three.js code, and pre-rendered 2.5D sprites.

## Decision
The island is rendered with **Google's Filament** directly (`filament-android`, `gltfio-android`, `filament-utils-android`), without a wrapper library. All Filament code lives in `:core:world3d`, which exposes a small Compose API (a composable that shows the scene and reports taps on stands and on the ground). The same `.glb` models as on the web are loaded with gltfio.

Mini-games are drawn with plain Compose in 2D, as overlays over or instead of the island, like on the web.

We turned down:
- SceneView: easier, but a community project whose versions were unclear; the user chose Filament directly.
- Godot or Unity as a library: heavy, not Compose, complicated builds.
- WebView with Three.js: not native.
- 2.5D sprites: not real 3D.

## Consequences
More code of our own for camera, lighting, picking and the Android surface lifecycle. That code is kept in one module, so it could be swapped later without touching the features.

## Addendum: mini-games with a 3D scene on the web

On the web, the octopus maze and the bear's Connect Four draw their own small 3D scenes. On Android they are drawn in 2D with Compose for now, with the same elements (maze, pearls, octopus and its mother; board, dropping discs, bear) and the same feedback. The rules are identical. A 3D version with Filament can follow later without changing the game logic.
