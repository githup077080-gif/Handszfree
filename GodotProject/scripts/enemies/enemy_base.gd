extends CharacterBody2D
class_name ShadowfallEnemyBase
signal defeated
signal health_changed(current: int, maximum: int)
enum LifeState { ACTIVE, STUNNED, DEFEATED }
@export var maximum_health := 2
@export var contact_damage := 1
var current_health := 0
var life_state: LifeState = LifeState.ACTIVE
func _ready() -> void:
	current_health = maximum_health
	add_to_group("enemies")
	health_changed.emit(current_health, maximum_health)
func receive_hit(damage: int = 1) -> void:
	if life_state == LifeState.DEFEATED:
		return
	current_health = maxi(0, current_health - maxi(1, damage))
	health_changed.emit(current_health, maximum_health)
	if current_health == 0:
		life_state = LifeState.DEFEATED
		defeated.emit()
		queue_free()
