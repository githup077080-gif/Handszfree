extends Node2D

const PLAYER_SCRIPT = preload("res://scripts/player.gd")
const TRAP_SCRIPT = preload("res://scripts/trap.gd")
const AUDIO_SCRIPT = preload("res://scripts/audio_manager.gd")
var world_data: Dictionary
var player: CharacterBody2D
var world_index := 0
var level_index := 0
var deaths := 0
var hud: Label
var message: Label
var world_root: Node2D
var audio_manager: Node

func _ready() -> void:
	world_data = JSON.parse_string(FileAccess.get_file_as_string("res://data/worlds.json"))
	_build_hud()
	audio_manager = Node.new()
	audio_manager.set_script(AUDIO_SCRIPT)
	add_child(audio_manager)
	_build_level()

func _build_hud() -> void:
	var layer := CanvasLayer.new()
	add_child(layer)
	hud = Label.new()
	hud.position = Vector2(14, 10)
	hud.add_theme_color_override("font_color", Color(0.94,0.88,1))
	hud.add_theme_font_size_override("font_size", 14)
	layer.add_child(hud)
	message = Label.new()
	message.position = Vector2(210, 42)
	message.add_theme_color_override("font_color", Color(1,0.72,0.35))
	message.add_theme_font_size_override("font_size", 18)
	layer.add_child(message)
	_add_touch_button(layer, "◀", Vector2(18, -76), false, "ui_left")
	_add_touch_button(layer, "▶", Vector2(88, -76), false, "ui_right")
	_add_touch_button(layer, "JUMP", Vector2(-112, -76), true, "ui_accept")
	_update_hud()

func _add_touch_button(layer: CanvasLayer, caption: String, offset: Vector2, right_side: bool, action: String) -> void:
	var button := Button.new()
	button.text = caption
	button.custom_minimum_size = Vector2(66, 54)
	button.modulate = Color(0.82,0.72,1,0.78)
	if right_side:
		button.anchor_left = 1.0
		button.anchor_right = 1.0
		button.offset_left = offset.x
		button.offset_right = offset.x + 90
	else:
		button.anchor_left = 0.0
		button.anchor_right = 0.0
		button.offset_left = offset.x
		button.offset_right = offset.x + 66
	button.anchor_top = 1.0
	button.anchor_bottom = 1.0
	button.offset_top = offset.y
	button.offset_bottom = offset.y + 54
	button.button_down.connect(func(): Input.action_press(action))
	button.button_up.connect(func(): Input.action_release(action))
	layer.add_child(button)

func _build_level() -> void:
	if is_instance_valid(world_root):
		world_root.queue_free()
	world_root = Node2D.new()
	world_root.name = "World"
	add_child(world_root)
	var world: Dictionary = world_data["worlds"][world_index]
	var colors: Array = world["palette"]
	var bg := ColorRect.new()
	bg.position = Vector2.ZERO
	bg.size = Vector2(640,360)
	bg.color = Color.from_string(colors[0], Color(0.04,0.03,0.08))
	world_root.add_child(bg)
	_draw_distant_silhouette(world_root, Color.from_string(colors[1],Color(0.2,0.1,0.3)))
	_add_platform(world_root, Vector2(320,344), Vector2(640,32), Color(0.13,0.1,0.2))
	# Each stage adds more gaps, platforms and hazards. Pattern is deterministic.
	var hazard_count := 2 + world_index * 2 + level_index
	for i in range(3 + world_index):
		var px: float = 150.0 + float(i) * (300.0 / float(max(1, 2 + world_index)))
		var py := 270.0 - float((i + level_index) % 3) * 43.0
		_add_platform(world_root, Vector2(px,py), Vector2(72,12), Color.from_string(colors[1],Color(0.3,0.2,0.4)))
	for i in range(hazard_count):
		var trap := Area2D.new()
		trap.set_script(TRAP_SCRIPT)
		trap.trap_kind = _trap_for_stage(i, world_index, level_index)
		trap.position = Vector2(95.0 + (i % 9) * 55.0, 319.0 - float((i % 3) * 42))
		trap.trap_triggered.connect(_on_trap_triggered)
		world_root.add_child(trap)
	# Exit gate
	var exit_area := Area2D.new()
	exit_area.position = Vector2(612,292)
	var exit_shape := CollisionShape2D.new()
	var exit_rect := RectangleShape2D.new()
	exit_rect.size = Vector2(24,90)
	exit_shape.shape = exit_rect
	exit_area.add_child(exit_shape)
	exit_area.body_entered.connect(func(body): if body == player: _next_level())
	world_root.add_child(exit_area)
	if is_instance_valid(player):
		player.queue_free()
	player = CharacterBody2D.new()
	player.set_script(PLAYER_SCRIPT)
	player.position = Vector2(38,285)
	world_root.add_child(player)
	player.jumped.connect(func(): audio_manager.jump())
	_update_hud()

func _add_platform(parent: Node2D, pos: Vector2, size: Vector2, tint: Color) -> void:
	var body := StaticBody2D.new()
	body.position = pos
	var shape := CollisionShape2D.new()
	var rect := RectangleShape2D.new()
	rect.size = size
	shape.shape = rect
	body.add_child(shape)
	var visual := ColorRect.new()
	visual.position = -size * 0.5
	visual.size = size
	visual.color = tint
	body.add_child(visual)
	parent.add_child(body)

func _draw_distant_silhouette(parent: Node2D, tint: Color) -> void:
	for i in range(9):
		var tower := ColorRect.new()
		tower.position = Vector2(i*82-12, 180 + float((i*37)%55))
		tower.size = Vector2(34, 180 - float((i*37)%55))
		tower.color = tint.darkened(0.28)
		parent.add_child(tower)

func _trap_for_stage(index: int, world: int, stage: int) -> String:
	var pools := [
		["spike","fake_safe","falling_floor"],
		["spike","saw","falling_floor","lava_jet"],
		["spike","saw","ambush","fake_safe"],
		["saw","reverse_gravity","illusion","spike"],
		["ice_spike","saw","falling_floor","fake_safe"],
		["crusher","lava_jet","saw","ambush"],
		["illusion","fake_safe","crusher","adaptive"]
	]
	return pools[world][(index + stage) % pools[world].size()]

func _on_trap_triggered() -> void:
	_die()

func _update_hud() -> void:
	if is_instance_valid(hud):
		var world_name: String = world_data["worlds"][world_index]["name"]
		hud.text = "SHADOWFALL  |  %s  |  Stage %02d/07  |  Deaths: %d" % [world_name, level_index+1, deaths]

func _process(_delta: float) -> void:
	if is_instance_valid(player) and player.global_position.y > 430:
		_die()

func _die() -> void:
	if not is_instance_valid(player): return
	deaths += 1
	if is_instance_valid(audio_manager): audio_manager.death()
	player.global_position = Vector2(38,285)
	player.velocity = Vector2.ZERO
	_update_hud()
	message.text = "THE SHADOWS CLAIM YOU"
	get_tree().create_timer(0.8).timeout.connect(func(): message.text = "")

func _next_level() -> void:
	if level_index < 6:
		level_index += 1
	else:
		level_index = 0
		world_index = (world_index + 1) % 7
	_build_level()
	message.text = "WORLD SHIFT"
	get_tree().create_timer(1.0).timeout.connect(func(): message.text = "")

func _input(event: InputEvent) -> void:
	if event.is_action_pressed("ui_cancel"):
		get_tree().paused = not get_tree().paused
