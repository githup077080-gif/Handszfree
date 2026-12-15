extends Area2D
class_name ShadowfallHazard
@export var damage := 1
@export var one_shot := false
@export var active := true
var _cooldown := 0.0
func _ready() -> void:
	body_entered.connect(_on_body_entered)
func _process(delta: float) -> void:
	_cooldown = maxf(0.0, _cooldown - delta)
func _on_body_entered(body: Node2D) -> void:
	if not active or _cooldown > 0.0 or not body.is_in_group("player"): return
	_cooldown = 0.75
	if body.has_method("apply_damage"): body.apply_damage(damage)
	AudioService.play_sfx(&"trap_hit")
	if one_shot: active = false
