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
