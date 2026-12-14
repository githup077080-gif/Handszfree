extends Node2D

const PLAYER_SCRIPT = preload("res://scripts/player.gd")
const TRAP_SCRIPT = preload("res://scripts/trap.gd")
const WORLDS = preload("res://data/worlds.json")

var player: CharacterBody2D
var world_index := 0
var level_index := 0
var traps: Array[Node2D] = []
var deaths := 0
var hud: Label
var message: Label

func _ready() -> void:
	_build_level()
	_build_hud()

func _build_hud() -> void:
	var layer := CanvasLayer.new()
	add_child(layer)
	hud = Label.new()
	hud.position = Vector2(14, 10)
	hud.add_theme_color_override("font_color", Color(0.88,0.82,1))
	hud.add_theme_font_size_override("font_size", 14)
	layer.add_child(hud)
	message = Label.new()
	message.position = Vector2(210, 42)
	message.add_theme_color_override("font_color", Color(1,0.72,0.35))
	message.add_theme_font_size_override("font_size", 18)
	layer.add_child(message)
	_update_hud()

func _build_level() -> void:
	for n in get_children():
		if n is Node2D and n != player:
			n.queue_free()
	traps.clear()
	var floor := StaticBody2D.new()
	floor.position = Vector2(320, 340)
	var shape := CollisionShape2D.new()
	var rect := RectangleShape2D.new()
	rect.size = Vector2(640, 40)
	shape.shape = rect
	floor.add_child(shape)
	add_child(floor)
	var ground := ColorRect.new()
	ground.position = Vector2(-320,-20)
	ground.size = Vector2(640,40)
	ground.color = Color(0.12,0.09,0.19)
	floor.add_child(ground)
	for i in range(5 + world_index * 2 + level_index):
		var t := Node2D.new()
		t.set_script(TRAP_SCRIPT)
		t.position = Vector2(100 + i * (440.0 / max(1,4 + world_index * 2 + level_index)), 310)
		t.trap_kind = ["spike","falling_floor","saw","fake_safe"][((i + world_index + level_index) % 4)]
		add_child(t)
		traps.append(t)
	if is_instance_valid(player):
		player.queue_free()
	player = CharacterBody2D.new()
	player.set_script(PLAYER_SCRIPT)
	player.position = Vector2(42, 285)
	add_child(player)
	_update_hud()

func _update_hud() -> void:
	if is_instance_valid(hud):
		var world_name: String = WORLDS["worlds"][world_index]["name"]
		hud.text = "SHADOWFALL   |   %s   |   Stage %02d/07   |   Deaths: %d" % [world_name, level_index + 1, deaths]

func _process(_delta: float) -> void:
	if is_instance_valid(player) and player.global_position.y > 430:
		_die()
	if is_instance_valid(player) and player.global_position.x > 625:
		_next_level()

func _die() -> void:
	deaths += 1
	player.global_position = Vector2(42,285)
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
	message.text = "WORLD UNLOCKED"
	get_tree().create_timer(1.0).timeout.connect(func(): message.text = "")

func _input(event: InputEvent) -> void:
	if event.is_action_pressed("ui_cancel"):
		get_tree().paused = not get_tree().paused
