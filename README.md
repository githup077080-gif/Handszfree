# ShadowCore Engine

Custom Android-first 2D engine foundation for SHADOWFALL.

## Foundation
- Kotlin Android application shell
- OpenGL ES 3.0 rendering surface
- Bounded fixed-step simulation clock
- Initial physics, animation, enemy AI state, campaign, and audio models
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

The current renderer is a diagnostic pixel frame, not final game art. Sprite batching,
pixel-perfect camera, collision geometry, touch controls, audio playback, and playable
levels are subsequent milestones and are not yet complete.
