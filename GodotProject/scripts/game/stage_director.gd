extends Node
class_name ShadowfallStageDirector
signal stage_loaded(stage_data: Dictionary)
signal stage_completed
signal stage_failed
const STAGES_PATH := "res://data/stages.json"
var _stages_by_id: Dictionary = {}
var active_stage: Dictionary = {}
func _ready() -> void:
	if not FileAccess.file_exists(STAGES_PATH):
		push_error("Stage catalog missing.")
		return
	var parsed: Variant = JSON.parse_string(FileAccess.get_file_as_string(STAGES_PATH))
	if not parsed is Dictionary or not parsed.get("stages", []) is Array:
		push_error("Stage catalog schema invalid.")
		return
	for entry in parsed["stages"]:
		if entry is Dictionary and entry.has("id"):
			_stages_by_id[String(entry["id"])] = entry
func load_stage(world_index: int, stage_index: int) -> bool:
	var stage_id := "W%d-L%d" % [world_index + 1, stage_index + 1]
	if not _stages_by_id.has(stage_id):
		push_error("Unknown stage: " + stage_id)
		return false
	active_stage = _stages_by_id[stage_id]
	GameState.begin_stage(world_index, stage_index)
	stage_loaded.emit(active_stage)
	return true
func complete_stage() -> void:
	if active_stage.is_empty():
		return
	SaveService.unlock_stage(GameState.current_world, GameState.current_stage + 1)
	stage_completed.emit()
func fail_stage() -> void:
	stage_failed.emit()
func get_stage_count() -> int:
	return _stages_by_id.size()
