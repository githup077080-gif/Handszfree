extends Area2D
class_name ShadowfallCheckpoint
signal checkpoint_activated(world_position: Vector2)
var activated := false
func _ready() -> void:
	body_entered.connect(_on_body_entered)
func _on_body_entered(body: Node2D) -> void:
	if activated or not body.is_in_group("player"): return
	activated = true
	checkpoint_activated.emit(global_position + Vector2(0, -24))
	AudioService.play_sfx(&"checkpoint")
