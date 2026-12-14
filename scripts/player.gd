extends CharacterBody2D
signal jumped

const SPEED := 205.0
const JUMP_VELOCITY := -385.0
const ACCELERATION := 1500.0
const FRICTION := 1900.0

var gravity: float = float(ProjectSettings.get_setting("physics/2d/default_gravity"))
var body_color := Color("#171322")
var cloak_color := Color("#392448")
var eye_color := Color("#d98cff")
var animation_time := 0.0

func _ready() -> void:
	collision_layer = 1
	collision_mask = 1
	var shape := CollisionShape2D.new()
	var rect := RectangleShape2D.new()
	rect.size = Vector2(18, 38)
	shape.shape = rect
	add_child(shape)
	queue_redraw()

func _physics_process(delta: float) -> void:
	animation_time += delta
	if not is_on_floor():
		velocity.y += gravity * delta
	var direction := Input.get_axis("ui_left", "ui_right")
	if direction != 0.0:
		velocity.x = move_toward(velocity.x, direction * SPEED, ACCELERATION * delta)
	else:
		velocity.x = move_toward(velocity.x, 0.0, FRICTION * delta)
	if Input.is_action_just_pressed("ui_accept") and is_on_floor():
		velocity.y = JUMP_VELOCITY
		jumped.emit()
	move_and_slide()
	global_position.x = clampf(global_position.x, 10.0, 630.0)
	queue_redraw()

func _draw() -> void:
	var bob := sin(animation_time * 13.0) * 1.5 if is_on_floor() and absf(velocity.x) > 10.0 else 0.0
	# Compact hand-built pixel silhouette with a trailing cloak.
	draw_rect(Rect2(-8, -18 + bob, 16, 15), body_color)
	draw_rect(Rect2(-10, -5 + bob, 20, 17), cloak_color)
	draw_rect(Rect2(-13, 8 + bob, 10, 9), body_color)
	draw_rect(Rect2(3, 8 + bob, 10, 9), body_color)
	draw_rect(Rect2(-11, -3 + bob, 5, 13), body_color)
	draw_rect(Rect2(7, -3 + bob, 5, 13), body_color)
	draw_rect(Rect2(-6, -13 + bob, 4, 3), eye_color)
	draw_rect(Rect2(3, -13 + bob, 4, 3), eye_color)
	draw_rect(Rect2(-8, -20 + bob, 16, 3), Color("#75508d"))
	draw_rect(Rect2(-15, 1 + bob, 5, 7), Color("#21182d"))
	draw_rect(Rect2(10, 0 + bob, 6, 8), Color("#21182d"))
