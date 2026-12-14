extends Area2D
signal trap_triggered

@export_enum("spike","fake_safe","falling_floor","saw","lava_jet","ambush","reverse_gravity","illusion","ice_spike","crusher","adaptive") var trap_kind := "spike"
var phase := 0.0
var armed := true

func _ready() -> void:
	var shape := CollisionShape2D.new()
	var rect := RectangleShape2D.new()
	rect.size = Vector2(30,22)
	shape.shape = rect
	add_child(shape)
	body_entered.connect(_on_body_entered)
	queue_redraw()

func _process(delta: float) -> void:
	phase += delta
	if trap_kind == "saw":
		rotation += delta * 3.0
	elif trap_kind == "falling_floor" and phase > 1.3:
		position.y += sin(phase * 5.0) * delta * 12.0
	queue_redraw()

func _on_body_entered(body: Node2D) -> void:
	if not armed or not body is CharacterBody2D: return
	armed = false
	if trap_kind == "fake_safe":
		modulate = Color(1,0.25,0.3)
	elif trap_kind == "illusion":
		position.x += 42
	elif trap_kind == "reverse_gravity":
		body.velocity.y = 330
	else:
		trap_triggered.emit()
	armed = true

func _draw() -> void:
	match trap_kind:
		"spike","ice_spike":
			var c := Color(0.85,0.23,0.4) if trap_kind == "spike" else Color(0.45,0.85,1)
			for i in range(3):
				draw_colored_polygon(PackedVector2Array([Vector2(-18+i*12,9),Vector2(-12+i*12,-13),Vector2(-6+i*12,9)]),c)
		"falling_floor":
			draw_rect(Rect2(-23,-5,46,10),Color(0.34,0.25,0.48))
			draw_rect(Rect2(-23,-5,46,2),Color(0.9,0.48,0.72))
		"saw","crusher":
			draw_circle(Vector2.ZERO,12,Color(0.72,0.74,0.84))
			draw_circle(Vector2.ZERO,5,Color(0.18,0.13,0.25))
		"fake_safe","illusion":
			draw_rect(Rect2(-18,-4,36,8),Color(0.18,0.45,0.3))
		"lava_jet":
			draw_colored_polygon(PackedVector2Array([Vector2(-10,10),Vector2(0,-20),Vector2(10,10)]),Color(1,0.35,0.08))
		"ambush","adaptive":
			draw_rect(Rect2(-9,-12,18,24),Color(0.45,0.18,0.55))
		"reverse_gravity":
			draw_line(Vector2(-12,0),Vector2(12,0),Color(0.5,0.8,1),3)
