extends Node2D

const ART = preload("res://scripts/art/pixel_art_factory.gd")
const PLAYER_SCRIPT = preload("res://scripts/player/player_controller.gd")
const ENEMY_SCRIPT = preload("res://scripts/enemies/castle_enemy.gd")
const HAZARD_SCRIPT = preload("res://scripts/traps/hazard.gd")
const CHECKPOINT_SCRIPT = preload("res://scripts/game/checkpoint.gd")
const LEVEL_LENGTH := 2800.0

var _player: CharacterBody2D
var _camera: Camera2D
var _checkpoint_position := Vector2(80, 311)
var _backgrounds: Array[Sprite2D] = []
var _message_label: Label
var _health_label: Label
var _world_label: Label
var _level_complete := false

func _ready() -> void:
	director = preload("res://scripts/game/stage_director.gd").new()
	add_child(director)
	director.stage_loaded.connect(_on_stage_loaded)
	director.load_stage(0, 0)
	GameState.player_died.connect(_on_player_died)
	GameState.health_changed.connect(_on_health_changed)

var director: ShadowfallStageDirector

func _process(_delta: float) -> void:
	if _camera == null:
		return
	for i in range(_backgrounds.size()):
		_backgrounds[i].position.x = _camera.global_position.x * 0.22 + 320.0 + float(i - 1) * 640.0

func _on_stage_loaded(stage_data: Dictionary) -> void:
	_build_forgotten_castle()
	AudioService.play_music(&"world_0")
	_world_label.text = "WORLD I  /  FORGOTTEN CASTLE"
	_message("THE CASTLE REMEMBERS YOU", 2.4)

func _build_forgotten_castle() -> void:
	_build_background()
	_build_ground_and_platforms()
	_build_hazards()
	_build_enemy()
	_build_checkpoint()
	_build_player()
	_build_exit()
	_build_hud()

func _build_background() -> void:
	for i in range(7):
		var bg := Sprite2D.new()
		bg.texture = ART.background_texture(1701 + i)
		bg.centered = true
		bg.position = Vector2(320 + (i - 1) * 640, 180)
		bg.z_index = -100
		bg.texture_filter = CanvasItem.TEXTURE_FILTER_NEAREST
		add_child(bg)
		_backgrounds.append(bg)
	var far_fog := ColorRect.new()
	far_fog.color = Color(0.35, 0.19, 0.32, 0.12)
	far_fog.position = Vector2(0, 270)
	far_fog.size = Vector2(LEVEL_LENGTH, 90)
	far_fog.z_index = -90
	add_child(far_fog)

func _build_ground_and_platforms() -> void:
	_add_platform(280, 340, 560)
	_add_platform(770, 340, 300)
	_add_platform(1210, 340, 420)
	_add_platform(1660, 340, 400)
	_add_platform(2270, 340, 740)
	_add_platform(760, 278, 170)
	_add_platform(1130, 270, 160)
	_add_platform(1500, 278, 170)
	_add_platform(2040, 286, 190)
	_add_platform(2440, 270, 150)

func _add_platform(center_x: float, center_y: float, width: float) -> void:
	var body := StaticBody2D.new()
	body.position = Vector2(center_x, center_y)
	body.collision_layer = 1
	body.collision_mask = 0
	var collision := CollisionShape2D.new()
	var shape := RectangleShape2D.new()
	shape.size = Vector2(width, 28)
	collision.shape = shape
	body.add_child(collision)
	var visual := Sprite2D.new()
	visual.texture = ART.platform_texture()
	visual.scale = Vector2(width / 128.0, 1.0)
	visual.texture_filter = CanvasItem.TEXTURE_FILTER_NEAREST
	body.add_child(visual)
	add_child(body)

func _build_hazards() -> void:
	_add_spike_hazard(370, 312)
	_add_spike_hazard(1260, 312)
	_add_spike_hazard(1840, 312)
	_add_saw_hazard(Vector2(930, 285), 34.0)
	_add_saw_hazard(Vector2(2150, 275), 25.0)

func _add_spike_hazard(x: float, y: float) -> void:
	var area := Area2D.new()
	area.set_script(HAZARD_SCRIPT)
	area.position = Vector2(x, y)
	area.collision_layer = 0
	area.collision_mask = 2
	var shape_node := CollisionShape2D.new()
	var shape := RectangleShape2D.new()
	shape.size = Vector2(46, 16)
	shape_node.shape = shape
	area.add_child(shape_node)
	var visual := Sprite2D.new()
	visual.texture = ART.spike_texture()
	visual.texture_filter = CanvasItem.TEXTURE_FILTER_NEAREST
	area.add_child(visual)
	add_child(area)

func _add_saw_hazard(pos: Vector2, radius: float) -> void:
	var area := Area2D.new()
	area.set_script(HAZARD_SCRIPT)
	area.position = pos
	area.collision_layer = 0
	area.collision_mask = 2
	var shape_node := CollisionShape2D.new()
	var shape := CircleShape2D.new()
	shape.radius = radius * 0.65
	shape_node.shape = shape
	area.add_child(shape_node)
	var saw := Polygon2D.new()
	var points := PackedVector2Array()
	for i in range(16):
		var angle := TAU * float(i) / 16.0
		var r := radius if i % 2 == 0 else radius * 0.58
		points.append(Vector2(cos(angle), sin(angle)) * r)
	saw.polygon = points
	saw.color = Color("#c2b9cb")
	area.add_child(saw)
	var core := Polygon2D.new()
	core.polygon = PackedVector2Array([Vector2(-7,-7),Vector2(7,-7),Vector2(7,7),Vector2(-7,7)])
	core.color = Color("#a51f45")
	area.add_child(core)
	var spin := Timer.new()
	spin.wait_time = 0.025
	spin.autostart = true
	spin.timeout.connect(func(): saw.rotation += 0.09)
	area.add_child(spin)
	add_child(area)

func _build_enemy() -> void:
	var enemy := CharacterBody2D.new()
	enemy.set_script(ENEMY_SCRIPT)
	enemy.position = Vector2(1100, 312)
	enemy.collision_layer = 4
	enemy.collision_mask = 3
	var collision := CollisionShape2D.new()
	var shape := RectangleShape2D.new()
	shape.size = Vector2(20, 27)
	collision.shape = shape
	enemy.add_child(collision)
	var sprite := Sprite2D.new()
	sprite.texture = ART.enemy_texture()
	sprite.texture_filter = CanvasItem.TEXTURE_FILTER_NEAREST
	enemy.add_child(sprite)
	add_child(enemy)

func _build_checkpoint() -> void:
	var area := Area2D.new()
	area.set_script(CHECKPOINT_SCRIPT)
	area.position = Vector2(1480, 292)
	area.collision_layer = 0
	area.collision_mask = 2
	var collision := CollisionShape2D.new()
	var shape := RectangleShape2D.new()
	shape.size = Vector2(34, 64)
	collision.shape = shape
	area.add_child(collision)
	var pole := Polygon2D.new()
	pole.polygon = PackedVector2Array([Vector2(-3, -28),Vector2(3,-28),Vector2(3,28),Vector2(-3,28)])
	pole.color = Color("#bda6c9")
	area.add_child(pole)
	var flag := Polygon2D.new()
	flag.polygon = PackedVector2Array([Vector2(3,-27),Vector2(27,-19),Vector2(3,-10)])
	flag.color = Color("#c52d58")
	area.add_child(flag)
	area.checkpoint_activated.connect(_on_checkpoint_activated)
	add_child(area)

func _build_player() -> void:
	_player = CharacterBody2D.new()
	_player.set_script(PLAYER_SCRIPT)
	_player.position = _checkpoint_position
	_player.collision_layer = 2
	_player.collision_mask = 5
	var collision := CollisionShape2D.new()
	var shape := RectangleShape2D.new()
	shape.size = Vector2(17, 29)
	collision.shape = shape
	_player.add_child(collision)
	var animated := AnimatedSprite2D.new()
	animated.sprite_frames = ART.hero_frames()
	animated.texture_filter = CanvasItem.TEXTURE_FILTER_NEAREST
	animated.play("idle")
	_player.add_child(animated)
	add_child(_player)
	_camera = Camera2D.new()
	_camera.position_smoothing_enabled = true
	_camera.position_smoothing_speed = 5.5
	_camera.limit_left = 0
	_camera.limit_right = int(LEVEL_LENGTH)
	_camera.limit_top = 0
	_camera.limit_bottom = 360
	_player.add_child(_camera)
	_camera.make_current()

func _build_exit() -> void:
	var portal := Sprite2D.new()
	portal.texture = ART.portal_texture()
	portal.texture_filter = CanvasItem.TEXTURE_FILTER_NEAREST
	portal.position = Vector2(2600, 294)
	add_child(portal)
	var exit_area := Area2D.new()
	exit_area.position = Vector2(2600, 286)
	exit_area.collision_layer = 0
	exit_area.collision_mask = 2
	var collision := CollisionShape2D.new()
	var shape := RectangleShape2D.new()
	shape.size = Vector2(38, 72)
	collision.shape = shape
	exit_area.add_child(collision)
	exit_area.body_entered.connect(_on_exit_entered)
	add_child(exit_area)

func _build_hud() -> void:
	var layer := CanvasLayer.new()
	layer.layer = 5
	add_child(layer)
	var panel := ColorRect.new()
	panel.position = Vector2(12, 10)
	panel.size = Vector2(260, 48)
	panel.color = Color(0.045, 0.025, 0.07, 0.82)
	layer.add_child(panel)
	_world_label = Label.new()
	_world_label.position = Vector2(22, 12)
	_world_label.size = Vector2(240, 20)
	_world_label.add_theme_color_override("font_color", Color("#f0d7e9"))
	_world_label.add_theme_font_size_override("font_size", 12)
	layer.add_child(_world_label)
	_health_label = Label.new()
	_health_label.position = Vector2(22, 32)
	_health_label.size = Vector2(230, 20)
	_health_label.add_theme_color_override("font_color", Color("#ff6684"))
	_health_label.add_theme_font_size_override("font_size", 13)
	layer.add_child(_health_label)
	_message_label = Label.new()
	_message_label.position = Vector2(150, 72)
	_message_label.size = Vector2(340, 32)
	_message_label.horizontal_alignment = HORIZONTAL_ALIGNMENT_CENTER
	_message_label.add_theme_color_override("font_color", Color("#f5d6e8"))
	_message_label.add_theme_font_size_override("font_size", 18)
	layer.add_child(_message_label)
	_on_health_changed(GameState.player_health, GameState.max_health)
	_add_touch_button(layer, "◀", Vector2(24, 270), "move_left")
	_add_touch_button(layer, "▶", Vector2(104, 270), "move_right")
	_add_touch_button(layer, "JUMP", Vector2(500, 270), "jump")
	_add_touch_button(layer, "ATK", Vector2(576, 270), "attack")

func _add_touch_button(parent: CanvasLayer, caption: String, pos: Vector2, action: String) -> void:
	var button := Button.new()
	button.text = caption
	button.position = pos
	button.size = Vector2(64, 64)
	button.custom_minimum_size = Vector2(64, 64)
	button.add_theme_font_size_override("font_size", 15)
	button.add_theme_color_override("font_color", Color("#f5e6f4"))
	button.add_theme_stylebox_override("normal", _button_style(Color(0.16,0.09,0.21,0.78)))
	button.add_theme_stylebox_override("pressed", _button_style(Color(0.52,0.13,0.29,0.95)))
	button.focus_mode = Control.FOCUS_NONE
	button.visible = OS.has_feature("mobile")
	button.button_down.connect(func(): Input.action_press(action))
	button.button_up.connect(func(): Input.action_release(action))
	parent.add_child(button)

func _button_style(color: Color) -> StyleBoxFlat:
	var style := StyleBoxFlat.new()
	style.bg_color = color
	style.border_color = Color("#9b668c")
	style.set_border_width_all(2)
	style.set_corner_radius_all(10)
	return style

func _on_checkpoint_activated(pos: Vector2) -> void:
	_checkpoint_position = pos
	_message("CHECKPOINT RESTORED", 1.8)

func _on_exit_entered(body: Node2D) -> void:
	if _level_complete or not body.is_in_group("player"):
		return
	_level_complete = true
	SaveService.unlock_stage(0, 1)
	AudioService.play_sfx(&"portal_open")
	_message("STAGE CLEAR  /  FORGOTTEN CASTLE", 5.0)

func _on_player_died() -> void:
	await get_tree().create_timer(0.55).timeout
	if not is_instance_valid(_player):
		return
	GameState.player_health = GameState.max_health
	GameState.health_changed.emit(GameState.player_health, GameState.max_health)
	_player.global_position = _checkpoint_position
	_player.velocity = Vector2.ZERO
	_message("THE SHADOWS RETURN YOU", 1.6)

func _on_health_changed(current: int, maximum: int) -> void:
	if is_instance_valid(_health_label):
		_health_label.text = "VITALITY  " + "◆ ".repeat(current) + "◇ ".repeat(maximum - current)

func _message(value: String, duration: float) -> void:
	if not is_instance_valid(_message_label):
		return
	_message_label.text = value
	_message_label.modulate.a = 1.0
	var tween := create_tween()
	tween.tween_interval(duration)
	tween.tween_property(_message_label, "modulate:a", 0.0, 0.45)
