extends CharacterBody2D
class_name ShadowfallPlayerController
signal attack_started
signal landed
@export var run_speed := 210.0
@export var ground_acceleration := 1800.0
@export var air_acceleration := 1050.0
@export var jump_velocity := -420.0
@export_range(0.0, 0.3) var coyote_duration := 0.11
@export_range(0.0, 0.3) var jump_buffer_duration := 0.13
@export var attack_cooldown := 0.32
var _coyote_timer := 0.0
var _jump_buffer_timer := 0.0
var _attack_timer := 0.0
var _was_grounded := false
var _gravity: float = ProjectSettings.get_setting("physics/2d/default_gravity")
func _ready() -> void:
	add_to_group("player")
	_was_grounded = is_on_floor()
func _physics_process(delta: float) -> void:
	_coyote_timer = coyote_duration if is_on_floor() else maxf(0.0, _coyote_timer - delta)
	_jump_buffer_timer = maxf(0.0, _jump_buffer_timer - delta)
	_attack_timer = maxf(0.0, _attack_timer - delta)
	if Input.is_action_just_pressed("jump"):
		_jump_buffer_timer = jump_buffer_duration
	var direction := Input.get_axis("move_left", "move_right")
	var acceleration := ground_acceleration if is_on_floor() else air_acceleration
	velocity.x = move_toward(velocity.x, direction * run_speed, acceleration * delta)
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
		attack_started.emit()
		AudioService.play_sfx(&"player_attack")
	move_and_slide()
	if is_on_floor() and not _was_grounded:
		landed.emit()
	_was_grounded = is_on_floor()
func apply_damage(amount: int = 1) -> void:
	GameState.damage_player(amount)
