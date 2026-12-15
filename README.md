# ShadowCore Engine

Custom Android-first 2D engine foundation for SHADOWFALL.

## Implemented engine systems
- Kotlin Android application shell and OpenGL ES 3.0 rendering surface
- Bounded fixed-step simulation clock and pixel-snapped camera
- GPU-backed sprite batch and nearest-neighbour texture rendering
- Physics, character animation state, enemy AI, boss decision model, and audio systems
- 320x180 virtual pixel space with integer-scaled centered viewport
- Authored player, castle, platform, trap, enemy, and boss pixel-art atlases
- Atmospheric parallax, ember particles, torch glow, fog, edge shading, and damage flash
- GitHub Actions unit-test and Android debug APK pipeline

## SHADOWFALL campaign
The campaign now contains **100 data-driven stages across seven worlds**:
1. Forgotten Castle — 15 stages
2. The Abyss — 15 stages
3. Cursed Forest — 14 stages
4. Hollow Temple — 14 stages
5. Frozen Kingdom — 14 stages
6. Demon Fortress — 14 stages
7. End of Shadows — 14 stages

Every world ends with its own boss encounter. Stage layouts are deterministically generated from world/stage seeds and vary platform placement, trap combinations, enemy groups, checkpoints, and difficulty. Campaign access is available through `ShadowfallCampaign.level(worldIndex, stageIndex)` and `levelById(id)`.

## Build
Run `gradle :app:testDebugUnitTest :app:assembleDebug` with Android SDK 35 installed.

## Current implementation boundary
The campaign data and engine systems are implemented and tested independently. The Android gameplay renderer is still an early playable slice currently loading World 1 Stage 1; full campaign selection/progression, all-world art/audio packs, complete UI/menus, save system, and backend services remain integration milestones. A successful CI build confirms compilation and unit tests, not completion of the full commercial game.
