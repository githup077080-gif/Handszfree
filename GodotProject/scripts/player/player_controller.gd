extends CharacterBody2D
class_name ShadowfallPlayerController
signal attack_started
signal landed
@export var run_speed := 220.0
@export var ground_acceleration := 1900.0
@export var air_acceleration := 1150.0
@export var jump_velocity := -435.0
@export_range(0.0, 0.3) var coyote_duration := 0.12
@export_range(0.0, 0.3) var jump_buffer_duration := 0.14
@export var attack_cooldown := 0.34
@export var invulnerability_duration := 0.9
var _coyote_timer := 0.0
var _jump_buffer_timer := 0.0
var _attack_timer := 0.0
var _attack_anim_timer := 0.0
var _hurt_timer := 0.0
var _was_grounded := false
var _facing := 1.0
var _gravity: float = ProjectSettings.get_setting("physics/2d/default_gravity")
var _sprite: AnimatedSprite2D
func _ready() -> void:
	add_to_group("player")
	_sprite = get_node_or_null("AnimatedSprite2D") as AnimatedSprite2D
	_was_grounded = is_on_floor()
func _physics_process(delta: float) -> void:
	_coyote_timer = coyote_duration if is_on_floor() else maxf(0.0, _coyote_timer - delta)
	_jump_buffer_timer = maxf(0.0, _jump_buffer_timer - delta)
	_attack_timer = maxf(0.0, _attack_timer - delta)
	_attack_anim_timer = maxf(0.0, _attack_anim_timer - delta)
	_hurt_timer = maxf(0.0, _hurt_timer - delta)
	if Input.is_action_just_pressed("jump"):
		_jump_buffer_timer = jump_buffer_duration
	var direction := Input.get_axis("move_left", "move_right")
	var acceleration := ground_acceleration if is_on_floor() else air_acceleration
	velocity.x = move_toward(velocity.x, direction * run_speed, acceleration * delta)
	if absf(direction) > 0.05:
		_facing = signf(direction)
	if not is_on_floor():
		velocity.y += _gravity * delta
	if _jump_buffer_timer > 0.0 and _coyote_timer > 0.0:
		velocity.y = jump_velocity
		_jump_buffer_timer = 0.0
		_coyote_timer = 0.0
		AudioService.play_sfx(&"player_jump")
	if Input.is_action_just_released("jump") and velocity.y < 0.0:
		velocity.y *= 0.48
	if Input.is_action_just_pressed("attack") and _attack_timer <= 0.0:
		_attack_timer = attack_cooldown
		_attack_anim_timer = 0.19
		attack_started.emit()
		_try_hit_enemy()
		AudioService.play_sfx(&"player_attack")
	move_and_slide()
	if is_on_floor() and not _was_grounded:
		landed.emit()
		AudioService.play_sfx(&"player_land")
	_was_grounded = is_on_floor()
	_update_animation()
func _update_animation() -> void:
	if _sprite == null:
		return
	_sprite.flip_h = _facing < 0.0
	_sprite.modulate = (Color(1.0, 0.55, 0.62, 0.8) if int(_hurt_timer * 18.0) % 2 == 0 else Color.WHITE) if _hurt_timer > 0.0 else Color.WHITE
	if _attack_anim_timer > 0.0:
		if _sprite.animation != "attack": _sprite.play("attack")
	elif not is_on_floor():
		if _sprite.animation != "jump": _sprite.play("jump")
	elif absf(velocity.x) > 18.0:
		if _sprite.animation != "run": _sprite.play("run")
	else:
		if _sprite.animation != "idle": _sprite.play("idle")
func _try_hit_enemy() -> void:
	var attack_center := global_position + Vector2(_facing * 28.0, -4.0)
	for enemy in get_tree().get_nodes_in_group("enemies"):
		if is_instance_valid(enemy) and enemy is Node2D:
			if (enemy.global_position - attack_center).length() <= 38.0 and enemy.has_method("receive_hit"):
				enemy.receive_hit(1)
func apply_damage(amount: int = 1) -> void:
	if _hurt_timer > 0.0: return
	_hurt_timer = invulnerability_duration
	GameState.damage_player(amount)
	velocity.y = -180.0
	velocity.x = -_facing * 90.0
	AudioService.play_sfx(&"player_hurt")
