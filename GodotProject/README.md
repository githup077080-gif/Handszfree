# SHADOWFALL - Clean Godot Rebuild

This is the active Godot 4.3 project. It replaces the Unity experiment and is organized as a modular production codebase.

## Modules
- `scripts/core`: game state, persistence, audio routing and scene routing.
- `scripts/player`: player controller and movement/combat input.
- `scripts/enemies`: reusable enemy health/state and boss phase logic.
- `scripts/traps`: reusable hazard activation and damage contract.
- `scripts/game`: stage catalog loading and runtime orchestration.
- `scripts/ui`: menu presentation and navigation.
- `data`: seven world profiles and 49 stage design records.
- `tools`: deterministic project/data validation.

## Android build
GitHub Actions installs Godot 4.3, Android SDK components and export templates, validates the catalog, runs headless import/startup checks, and exports an ARM64 debug APK.

## Production status
This foundation commit is not a finished game. The 49 records are design data, not 49 completed playable levels. Final world tilesets, character/enemy animation, authored level geometry, trap encounters, audio, mobile controls and full device playtesting remain production work. No APK is considered complete until CI produces an artifact and it is tested on a device.


## Forgotten Castle - Stage 1-1 implementation

The first playable-stage pass now builds its level at runtime from reusable systems:
- Original procedural pixel-art character frames, castle skyline, blood moon, platforms, spikes, saw hazards and portal.
- Precision movement with coyote time, jump buffering, variable jump height, attack range and temporary damage immunity.
- Patrol/chase skeleton enemy, checkpoint respawn, stage-clear trigger and persistent unlock.
- Mobile touch buttons, vitality HUD, generated gameplay sound effects and a looping ambient drone.

This is the first-stage implementation pass, not a claim that the entire game is production-finished. The Android CI job validates and smoke-tests the Godot project before attempting the APK export.

The Android export workflow installs the Godot Android Gradle build template with `--install-android-build-template` and provisions the Android 34 platform, Build Tools 34, NDK r23c and CMake 3.10.2.4988404.
