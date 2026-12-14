extends Area2D
signal trap_triggered

@export_enum("spike","fake_safe","falling_floor","saw","lava_jet","ambush","reverse_gravity","illusion","ice_spike","crusher","adaptive","hidden_blade","poison_mist") var trap_kind := "spike"
var phase := 0.0
var armed := true
var start_position := Vector2.ZERO
var revealed := false

func _ready() -> void:
	start_position = position
	var shape := CollisionShape2D.new()
	var rect := RectangleShape2D.new()
	rect.size = Vector2(34, 24)
	shape.shape = rect
	add_child(shape)
	body_entered.connect(_on_body_entered)
	queue_redraw()

func _process(delta: float) -> void:
	phase += delta
	match trap_kind:
		"saw":
			rotation += delta * 4.5
			position.y = start_position.y + sin(phase * 2.1) * 24.0
		"crusher":
			position.y = start_position.y + absf(sin(phase * 1.5)) * 38.0
		"falling_floor":
			if phase > 1.0:
				position.y = start_position.y + sin(phase * 4.0) * 8.0
		"lava_jet", "poison_mist":
			revealed = fposmod(phase, 2.4) > 1.0
			monitoring = revealed
		"ambush", "hidden_blade":
			revealed = fposmod(phase, 2.8) > 1.5
			monitoring = revealed
	queue_redraw()

func _on_body_entered(body: Node2D) -> void:
	if not armed or not body is CharacterBody2D:
		return
	armed = false
	if trap_kind == "reverse_gravity":
		body.velocity.y = -470.0
		armed = true
		return
	if trap_kind == "illusion":
		position.x = clampf(position.x + 48.0, 35.0, 605.0)
		armed = true
		return
	trap_triggered.emit()
	armed = true

func _draw() -> void:
	var danger := Color("#ff536d")
	var glow := Color("#ffd27a")
	match trap_kind:
		"spike", "ice_spike":
			var c := Color("#7ce8ff") if trap_kind == "ice_spike" else danger
			for i in range(3):
				draw_colored_polygon(PackedVector2Array([Vector2(-18 + i * 12, 10), Vector2(-12 + i * 12, -14), Vector2(-6 + i * 12, 10)]), c)
		"falling_floor", "fake_safe":
			draw_rect(Rect2(-23, -5, 46, 10), Color("#42634e") if trap_kind == "fake_safe" else Color("#655078"))
			draw_line(Vector2(-20, -4), Vector2(20, -4), Color("#b6f0a0") if trap_kind == "fake_safe" else glow, 2)
		"saw", "crusher":
			draw_circle(Vector2.ZERO, 14, Color("#c4c5d4"))
			draw_circle(Vector2.ZERO, 6, Color("#292335"))
			for i in range(8):
				var angle := TAU * float(i) / 8.0
				draw_line(Vector2(cos(angle) * 8, sin(angle) * 8), Vector2(cos(angle) * 17, sin(angle) * 17), Color("#f4eaff"), 3)
		"lava_jet":
			if revealed:
				draw_colored_polygon(PackedVector2Array([Vector2(-12, 12), Vector2(-5, -20), Vector2(0, -7), Vector2(7, -25), Vector2(13, 12)]), Color("#ff6b28"))
			else:
				draw_rect(Rect2(-14, 5, 28, 7), Color("#8d3425"))
		"poison_mist":
			draw_circle(Vector2(-7, 0), 10, Color(0.42, 0.9, 0.45, 0.55))
			draw_circle(Vector2(5, -5), 12, Color(0.3, 0.75, 0.4, 0.5))
		"ambush", "hidden_blade":
			if revealed:
				draw_colored_polygon(PackedVector2Array([Vector2(-13, 12), Vector2(0, -19), Vector2(13, 12)]), danger)
			else:
				draw_rect(Rect2(-14, 5, 28, 6), Color("#34303b"))
		"illusion", "adaptive":
			draw_rect(Rect2(-18, -5, 36, 10), Color("#9b62d0"))
			draw_line(Vector2(-15, 0), Vector2(15, 0), Color("#f1c8ff"), 2)
		"reverse_gravity":
			draw_line(Vector2(-13, 5), Vector2(0, -12), Color("#83cfff"), 3)
			draw_line(Vector2(0, -12), Vector2(13, 5), Color("#83cfff"), 3)
