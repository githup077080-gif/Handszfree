extends Node2D

@export_enum("spike","falling_floor","saw","fake_safe") var trap_kind := "spike"
var active := true
var phase := 0.0
var base_y := 0.0

func _ready() -> void:
	base_y = position.y
	queue_redraw()

func _process(delta: float) -> void:
	phase += delta
	if trap_kind == "saw":
		rotation += delta * 2.4
	elif trap_kind == "falling_floor" and phase > 1.8:
		position.y = base_y + sin(phase * 5.0) * 8.0
	queue_redraw()

func _draw() -> void:
	match trap_kind:
		"spike":
			for i in range(3):
				draw_colored_polygon(PackedVector2Array([Vector2(-18+i*12,8),Vector2(-12+i*12,-13),Vector2(-6+i*12,8)]),Color(0.82,0.23,0.38))
		"falling_floor":
			draw_rect(Rect2(-23,-5,46,10),Color(0.34,0.25,0.48))
			draw_rect(Rect2(-23,-5,46,2),Color(0.9,0.48,0.72))
		"saw":
			draw_circle(Vector2.ZERO,12,Color(0.7,0.72,0.82))
			draw_circle(Vector2.ZERO,5,Color(0.18,0.13,0.25))
		"fake_safe":
			draw_rect(Rect2(-18,-4,36,8),Color(0.18,0.45,0.3))
