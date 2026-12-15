extends Node2D
const DIRECTOR_SCRIPT = preload("res://scripts/game/stage_director.gd")
var director: ShadowfallStageDirector
func _ready() -> void:
	director = DIRECTOR_SCRIPT.new()
	add_child(director)
	director.stage_loaded.connect(_on_stage_loaded)
	director.load_stage(GameState.current_world, GameState.current_stage)
func _on_stage_loaded(stage_data: Dictionary) -> void:
	name = "W%d_L%d_Runtime" % [int(stage_data["world"]), int(stage_data["stage"])]
	AudioService.play_music(StringName("world_%d" % int(stage_data["world"])))
