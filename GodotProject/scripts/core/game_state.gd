extends Node
signal stage_changed(world_index: int, stage_index: int)
signal health_changed(current: int, maximum: int)
signal player_died
var current_world := 0
var current_stage := 0
var deaths := 0
var player_health := 3
var max_health := 3
func begin_stage(world_index: int, stage_index: int) -> void:
	current_world = clampi(world_index, 0, 6)
	current_stage = clampi(stage_index, 0, 6)
	player_health = max_health
	stage_changed.emit(current_world, current_stage)
	health_changed.emit(player_health, max_health)
func damage_player(amount: int = 1) -> void:
	player_health = maxi(0, player_health - maxi(1, amount))
	health_changed.emit(player_health, max_health)
	if player_health == 0:
		deaths += 1
		player_died.emit()
