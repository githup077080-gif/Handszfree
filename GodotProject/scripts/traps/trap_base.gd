extends Area2D
class_name ShadowfallTrapBase
signal activated
signal player_caught(player: Node2D)
@export var damage := 1
@export var one_shot := true
var _spent := false
func _ready() -> void:
	body_entered.connect(_on_body_entered)
func activate() -> void:
	if _spent:
		return
	_spent = one_shot
	activated.emit()
func _on_body_entered(body: Node2D) -> void:
	if _spent or not body.is_in_group("player"):
		return
	activate()
	player_caught.emit(body)
	if body.has_method("apply_damage"):
		body.apply_damage(damage)
