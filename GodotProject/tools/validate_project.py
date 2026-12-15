#!/usr/bin/env python3
"""Structural validation for the SHADOWFALL Godot rebuild."""
import json
from pathlib import Path
ROOT = Path(__file__).resolve().parents[1]
REQUIRED = [
 "project.godot","export_presets.cfg","scenes/main_menu.tscn","scenes/game.tscn",
 "scripts/core/game_state.gd","scripts/core/save_service.gd","scripts/core/audio_service.gd",
 "scripts/core/scene_service.gd","scripts/player/player_controller.gd",
 "scripts/enemies/enemy_base.gd","scripts/enemies/boss_brain.gd",
 "scripts/traps/trap_base.gd","scripts/game/stage_director.gd","data/worlds.json","data/stages.json"
]
missing=[p for p in REQUIRED if not (ROOT/p).is_file()]
if missing: raise SystemExit("Missing required files: "+", ".join(missing))
worlds=json.loads((ROOT/"data/worlds.json").read_text(encoding="utf-8"))["worlds"]
stages=json.loads((ROOT/"data/stages.json").read_text(encoding="utf-8"))["stages"]
assert len(worlds)==7, f"Expected 7 worlds, got {len(worlds)}"
assert len(stages)==49, f"Expected 49 stage records, got {len(stages)}"
assert len({s["id"] for s in stages})==49, "Stage IDs must be unique"
for s in stages:
 assert s["id"]==f'W{s["world"]}-L{s["stage"]}'
 assert 1<=s["world"]<=7 and 1<=s["stage"]<=7
 assert s["hazards"], f'{s["id"]} has no hazard data'
print("SHADOWFALL structural validation passed: 7 worlds, 49 stage records.")
print("This is not a gameplay-completeness or APK-build certification.")
