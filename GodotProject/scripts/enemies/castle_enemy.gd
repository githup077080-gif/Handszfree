extends CharacterBody2D
class_name ShadowfallCastleEnemy
@export var patrol_distance := 115.0
@export var patrol_speed := 52.0
@export var chase_speed := 88.0
@export var detection_distance := 170.0
@export var maximum_health := 2
var current_health := 2
var _origin_x := 0.0
var _direction := -1.0
var _target: Node2D
var _gravity: float = ProjectSettings.get_setting("physics/2d/default_gravity")
func _ready() -> void:
	add_to_group("enemies")
	current_health = maximum_health
	_origin_x = global_position.x
	_target = get_tree().get_first_node_in_group("player") as Node2D
func _physics_process(delta: float) -> void:
	if not is_on_floor(): velocity.y += _gravity * delta
	var speed := patrol_speed
	if is_instance_valid(_target):
		var distance := _target.global_position.x - global_position.x
		if absf(distance) < detection_distance:
			if absf(distance) > 8.0: _direction = signf(distance)
			speed = chase_speed
		else:
			if global_position.x < _origin_x - patrol_distance: _direction = 1.0
			elif global_position.x > _origin_x + patrol_distance: _direction = -1.0
	else:
		_target = get_tree().get_first_node_in_group("player") as Node2D
	velocity.x = _direction * speed
	move_and_slide()
	for i in range(get_slide_collision_count()):
		var collider := get_slide_collision(i).get_collider()
		if collider != null and collider.is_in_group("player") and collider.has_method("apply_damage"):
			collider.apply_damage(1)
func receive_hit(damage: int = 1) -> void:
	current_health = maxi(0, current_health - maxi(1, damage))
	AudioService.play_sfx(&"enemy_hit")
	if current_health <= 0:
		AudioService.play_sfx(&"enemy_defeat")
		queue_free()
