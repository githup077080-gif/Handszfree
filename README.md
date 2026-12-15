# ShadowCore Engine

Custom Android-first 2D engine foundation for SHADOWFALL.

## Implemented foundation
- Kotlin Android application shell
- OpenGL ES 3.0 rendering surface
- Bounded fixed-step simulation clock
- Initial physics, animation, enemy AI state, campaign, and audio models
- Virtual 320x180 pixel coordinate space
- Integer-scaled, centered pixel viewport
- GPU-backed colored-quad sprite batch
- Pixel-snapped 2D camera foundation
- GitHub Actions Android debug APK build

## SHADOWFALL campaign target
Seven worlds with seven stages each (49 stages):
1. Forgotten Castle
2. The Abyss
3. Cursed Forest
4. Hollow Temple
5. Frozen Kingdom
6. Demon Fortress
7. End of Shadows

## Build
Run `gradle :app:assembleDebug` with Android SDK 35 installed.

The current scene is a renderer diagnostic, not final SHADOWFALL art or a playable level.
Texture atlases, sprite animation rendering, collision geometry, touch controls, audio
playback, lighting, and authored levels remain future milestones.


## Audio Engine

ShadowCore now includes a channel-based audio bus, music transition director, and an Android playback adapter for SoundPool sound effects and looping MediaPlayer music. Provide actual audio resources through the adapter maps; no placeholder sound assets are bundled yet. Unit tests cover volume scaling, mute/pause, ducking, and music fades.


## Authored visual assets

- `player_atlas.png`: 4x4 transparent animation atlas for the original hooded red-cloaked swordsman. Rows are idle, run, airborne, and attack; each row contains four frames.
- `world1_castle_background.png`: hand-selected, palette-reduced World 1 castle/moon/waterfall background image. It is rendered as a nearest-filtered texture rather than being recreated from colored rectangles.
- `GameTextureRenderer` loads and draws these assets through OpenGL ES 3.0 with nearest-neighbor filtering.


World 1 platform rendering now uses the authored nearest-neighbour masonry texture in the active gameplay renderer. The platform draw pass is camera-culled to keep off-screen geometry out of the texture submission path.


## Stage 10: authored hazards and enemy art
- Added a compact 4x4 transparent pixel-art atlas for environmental tiles, trap families, enemy variants, and boss poses.
- Connected trap and enemy atlas regions to the OpenGL texture renderer with nearest-neighbour sampling.
- Replaced primitive hazard/enemy silhouettes in the first playable slice with authored sprites and camera culling.
- Added subtle animated fire intensity and enemy frame variation while keeping collision and AI data-driven.


## Stage 11: atmospheric rendering upgrade
- Added two parallax silhouette planes to create depth in the World 1 castle scene.
- Added deterministic ambient ember and cold-mote particles without per-frame object allocation.
- Added layered animated torch glow, subtle foreground fog, edge darkening, and a short damage flash overlay.
- Effects render at the fixed 320x180 virtual resolution and use the existing pixel batch, keeping the implementation lightweight for Android devices.
