extends CharacterBody2D
signal jumped

const SPEED := 190.0
const JUMP_VELOCITY := -360.0
var gravity: float = ProjectSettings.get_setting("physics/2d/default_gravity")
var body_color := Color(0.07,0.065,0.11)
var accent := Color(0.55,0.28,0.9)

func _ready() -> void:
	var shape := CollisionShape2D.new()
	var rect := RectangleShape2D.new()
	rect.size = Vector2(20,42)
	shape.shape = rect
	add_child(shape)
	queue_redraw()

func _physics_process(delta: float) -> void:
	if not is_on_floor():
		velocity.y += gravity * delta
	var direction := Input.get_axis("ui_left","ui_right")
	velocity.x = direction * SPEED
	if Input.is_action_just_pressed("ui_accept") and is_on_floor():
		velocity.y = JUMP_VELOCITY
		jumped.emit()
	move_and_slide()
	if Input.is_action_just_pressed("ui_left"): pass

func _draw() -> void:
	# Square-headed shadow wanderer, drawn with crisp pixel-like blocks.
	draw_rect(Rect2(-8,-21,16,15), body_color)
	draw_rect(Rect2(-9,-5,18,19), body_color)
	draw_rect(Rect2(-12,13,9,8), body_color)
	draw_rect(Rect2(3,13,9,8), body_color)
	draw_rect(Rect2(-13,-3,5,16), body_color)
	draw_rect(Rect2(8,-3,5,16), body_color)
	draw_rect(Rect2(-5,-14,3,2), accent)
	draw_rect(Rect2(3,-14,3,2), accent)
