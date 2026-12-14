extends Area2D
signal touched_player

@export var patrol_speed: float = 48.0
@export var patrol_distance: float = 58.0
@export var enemy_kind: String = "stalker"
@export var boss_mode: bool = false

var origin_x := 0.0
var direction := -1.0
var anim_time := 0.0
var hit_cooldown := 0.0

func _ready() -> void:
	origin_x = position.x
	collision_layer = 0
	collision_mask = 1
	monitoring = true
	monitorable = false
	var hitbox := CollisionShape2D.new()
	var shape := RectangleShape2D.new()
	shape.size = Vector2(25.0, 32.0) if not boss_mode else Vector2(42.0, 48.0)
	hitbox.shape = shape
	hitbox.position.y = -15.0 if not boss_mode else -23.0
	add_child(hitbox)
	body_entered.connect(_on_body_entered)
	queue_redraw()

func _process(delta: float) -> void:
	anim_time += delta
	hit_cooldown = maxf(0.0, hit_cooldown - delta)
	var speed := patrol_speed * (1.35 if boss_mode else 1.0)
	position.x += direction * speed * delta
	if absf(position.x - origin_x) >= patrol_distance:
		direction *= -1.0
	queue_redraw()

func _on_body_entered(body: Node2D) -> void:
	if hit_cooldown > 0.0:
		return
	if body is CharacterBody2D:
		hit_cooldown = 0.8
		touched_player.emit()

func _draw() -> void:
	var s := 1.65 if boss_mode else 1.0
	var bob := sin(anim_time * 7.0) * 1.5
	var red := Color("#ff435f") if enemy_kind == "blood" or boss_mode else Color("#a66bdb")
	var dark := Color("#171020")
	# Pixel shadow and body.
	draw_rect(Rect2(-10*s, -25*s + bob, 20*s, 23*s), dark)
	draw_rect(Rect2(-8*s, -23*s + bob, 16*s, 19*s), red.darkened(0.35))
	draw_rect(Rect2(-6*s, -20*s + bob, 12*s, 12*s), dark)
	draw_rect(Rect2(-5*s, -16*s + bob, 4*s, 2*s), Color("#fff0a8"))
	draw_rect(Rect2(2*s, -16*s + bob, 4*s, 2*s), Color("#fff0a8"))
	# Moving legs.
	var swing := sin(anim_time * 12.0) * 4.0
	draw_rect(Rect2(-7*s + swing, -3*s + bob, 5*s, 9*s), dark)
	draw_rect(Rect2(2*s - swing, -3*s + bob, 5*s, 9*s), dark)
	# Spikes / horns.
	if boss_mode:
		draw_colored_polygon(PackedVector2Array([Vector2(-8*s,-22*s+bob),Vector2(-15*s,-34*s+bob),Vector2(-2*s,-27*s+bob)]), red)
		draw_colored_polygon(PackedVector2Array([Vector2(8*s,-22*s+bob),Vector2(15*s,-34*s+bob),Vector2(2*s,-27*s+bob)]), red)
	else:
		draw_colored_polygon(PackedVector2Array([Vector2(-7*s,-21*s+bob),Vector2(-12*s,-29*s+bob),Vector2(-2*s,-24*s+bob)]), red)
		draw_colored_polygon(PackedVector2Array([Vector2(7*s,-21*s+bob),Vector2(12*s,-29*s+bob),Vector2(2*s,-24*s+bob)]), red)
