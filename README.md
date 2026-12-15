# ShadowCore Engine / SHADOWFALL

Android-first 2D pixel-art action platformer built with Kotlin and OpenGL ES 3.0.

## Campaign data
The campaign registry contains **100 deterministic stages across seven worlds**:
1. Forgotten Castle — 15 stages
2. The Abyss — 15 stages
3. Cursed Forest — 14 stages
4. Hollow Temple — 14 stages
5. Frozen Kingdom — 14 stages
6. Demon Fortress — 14 stages
7. End of Shadows — 14 stages

The final stage of every world is marked as its boss stage. Kotlin campaign data is defined in `ShadowfallCampaign`; `data/stages.json` is synchronized to the same 100-stage structure.

## Implemented
- Android application shell with animated Mother Jandh Enjoy / SHADOWFALL splash.
- Main menu, seven-world selection, stage selection, and return navigation.
- Launching the selected campaign level in the OpenGL gameplay surface.
- Settings screen with English, Persian, Pashto, and Arabic labels; graphics quality, master/music/SFX volume, difficulty, and vibration preferences.
- Settings persisted locally with Android SharedPreferences.
- 320x180 virtual pixel space, integer viewport scaling, sprite batching, pixel camera, physics, animation state, enemy AI, and audio adapter classes.
- First-world authored player/background/platform/trap/enemy/boss textures and atmospheric parallax/ember/torch/fog effects.
- GitHub Actions unit tests and Android debug APK artifact.

## Build
Run `gradle :app:testDebugUnitTest :app:assembleDebug` with Android SDK 35 installed.

## Known incomplete work (do not treat as shipped features)
- The gameplay renderer is still an early slice: selected stage geometry is loaded, but enemy placement/AI is not yet fully driven by every stage's enemy list, and world-specific boss behavior/art is incomplete.
- The settings UI stores volume and graphics preferences, but these controls are not yet fully wired to live rendering/audio. No complete music/SFX asset pack is present.
- Difficulty selection is stored but does not yet change the gameplay simulation.
- Save slots, unlock/progression rules, pause/game-over/victory screens, achievements, accessibility controls, and complete control remapping remain to be implemented.
- Only a limited set of art assets exists; the remaining six worlds need distinct background, tileset, traps, enemies, bosses, and animation atlases.
- Godot-era files are retained as legacy source/reference; the active Android app is the Kotlin/OpenGL implementation.

A green CI run proves the code compiles and unit tests pass. It does not by itself prove the full game is feature-complete or visually validated on a physical device.
