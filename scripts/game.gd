extends Node2D

const PLAYER_SCRIPT = preload("res://scripts/player.gd")
const TRAP_SCRIPT = preload("res://scripts/trap.gd")
const ENEMY_SCRIPT = preload("res://scripts/enemy.gd")

const VIEW_SIZE := Vector2(640, 360)
const WORLD_NAMES := ["Forgotten Castle", "The Abyss", "Cursed Forest", "Hollow Temple", "Frozen Kingdom", "Demon Fortress", "End of Shadows"]
const WORLD_SUBTITLES := ["Ruined halls and false floors", "A burning path above the void", "The forest watches every step", "Ancient magic bends the rules", "A kingdom buried under ice", "The fortress of the fallen", "The final test of the shadow"]
const PALETTES := [
	[Color("#100d20"), Color("#332342"), Color("#a77acb"), Color("#edc5ff")],
	[Color("#170b12"), Color("#51202a"), Color("#e65332"), Color("#ffbd65")],
	[Color("#071713"), Color("#193b2b"), Color("#4d9362"), Color("#b7e89a")],
	[Color("#0b1024"), Color("#252d5b"), Color("#6878d8"), Color("#b8c8ff")],
	[Color("#071522"), Color("#1c3b55"), Color("#65a8c8"), Color("#d3f6ff")],
	[Color("#19080d"), Color("#4a111e"), Color("#bd2c38"), Color("#ff9b54")],
	[Color("#080611"), Color("#211438"), Color("#6844a0"), Color("#f0c5ff")]
]
const TRAP_POOLS := [
	["spike", "fake_safe", "falling_floor", "hidden_blade"],
	["lava_jet", "saw", "falling_floor", "crusher"],
	["ambush", "spike", "illusion", "poison_mist"],
	["reverse_gravity", "illusion", "spike", "crusher"],
	["ice_spike", "falling_floor", "saw", "fake_safe"],
	["lava_jet", "saw", "crusher", "ambush"],
	["illusion", "fake_safe", "crusher", "reverse_gravity"]
]

var world_index := 0
var level_index := 0
var deaths := 0
var unlocked_world := 0
var unlocked_stage := 0
var selected_skin := 0
const SKIN_NAMES := ["DEFAULT", "SHADOW", "HOODED", "KING", "MASK", "GHOST", "BLOOD", "DEMON"]
var screen_mode := "worlds"
var world_root: Node2D
var player: CharacterBody2D
var hud_layer: CanvasLayer
var audio_manager: Node
var world_data: Dictionary = {}
var stages_data: Dictionary = {}
var save_data := ConfigFile.new()
var checkpoint_position := Vector2(48, 286)
var message_label: Label
var pause_overlay: Control

func _ready() -> void:
	world_data = _read_json("res://data/worlds.json")
	stages_data = _read_json("res://data/stages.json")
	_load_progress()
	audio_manager = Node.new()
	if ResourceLoader.exists("res://scripts/audio_manager.gd"):
		audio_manager.set_script(load("res://scripts/audio_manager.gd"))
		add_child(audio_manager)
	_show_world_select()

func _read_json(path: String) -> Dictionary:
	if not FileAccess.file_exists(path):
		return {}
	var parsed = JSON.parse_string(FileAccess.get_file_as_string(path))
	return parsed if parsed is Dictionary else {}

func _load_progress() -> void:
	save_data.load("user://shadowfall_progress.cfg")
	unlocked_world = clampi(int(save_data.get_value("progress", "world", 0)), 0, 6)
	unlocked_stage = clampi(int(save_data.get_value("progress", "stage", 0)), 0, 6)
	selected_skin = clampi(int(save_data.get_value("player", "skin", 0)), 0, 7)

func _save_progress() -> void:
	save_data.set_value("progress", "world", unlocked_world)
	save_data.set_value("progress", "stage", unlocked_stage)
	save_data.save("user://shadowfall_progress.cfg")

func _clear_screen() -> void:
	if is_instance_valid(world_root):
		world_root.queue_free()
	world_root = null
	if is_instance_valid(hud_layer):
		hud_layer.queue_free()
	hud_layer = null
	if is_instance_valid(player):
		player.queue_free()
	player = null

func _make_layer() -> CanvasLayer:
	var layer := CanvasLayer.new()
	add_child(layer)
	hud_layer = layer
	return layer

func _panel(parent: Control, rect: Rect2, color: Color) -> Panel:
	var panel := Panel.new()
	panel.position = rect.position
	panel.size = rect.size
	var style := StyleBoxFlat.new()
	style.bg_color = color
	style.border_color = Color(0.75, 0.57, 0.94, 0.8)
	style.set_border_width_all(2)
	style.set_corner_radius_all(8)
	panel.add_theme_stylebox_override("panel", style)
	parent.add_child(panel)
	return panel

func _label(parent: Control, text_value: String, pos: Vector2, size: Vector2, font_size: int, color: Color = Color("#f3eaff")) -> Label:
	var label := Label.new()
	label.text = text_value
	label.position = pos
	label.size = size
	label.horizontal_alignment = HORIZONTAL_ALIGNMENT_CENTER
	label.vertical_alignment = VERTICAL_ALIGNMENT_CENTER
	label.add_theme_font_size_override("font_size", font_size)
	label.add_theme_color_override("font_color", color)
	label.add_theme_color_override("font_shadow_color", Color(0, 0, 0, 0.8))
	label.add_theme_constant_override("shadow_offset_x", 2)
	label.add_theme_constant_override("shadow_offset_y", 2)
	parent.add_child(label)
	return label

func _button(parent: Control, text_value: String, rect: Rect2, callback: Callable, disabled: bool = false) -> Button:
	var button := Button.new()
	button.text = text_value
	button.position = rect.position
	button.size = rect.size
	button.disabled = disabled
	button.add_theme_font_size_override("font_size", 15)
	var normal := StyleBoxFlat.new()
	normal.bg_color = Color("#30213f") if not disabled else Color("#17131f")
	normal.border_color = Color("#a77acb") if not disabled else Color("#40364b")
	normal.set_border_width_all(2)
	normal.set_corner_radius_all(7)
	button.add_theme_stylebox_override("normal", normal)
	var hover := normal.duplicate()
	hover.bg_color = Color("#503467")
	button.add_theme_stylebox_override("hover", hover)
	button.add_theme_color_override("font_color", Color("#f6eaff"))
	button.add_theme_color_override("font_disabled_color", Color("#71677b"))
	button.pressed.connect(callback)
	parent.add_child(button)
	return button

func _show_world_select() -> void:
	_clear_screen()
	screen_mode = "worlds"
	var layer := _make_layer()
	var root := Control.new()
	root.set_anchors_and_offsets_preset(Control.PRESET_FULL_RECT)
	layer.add_child(root)
	_draw_menu_backdrop(root, 0)
	_label(root, "SHADOWFALL", Vector2(30, 15), Vector2(580, 48), 32, Color("#f1d7ff"))
	_label(root, "SEVEN WORLDS. FORTY-NINE WAYS TO FALL.", Vector2(30, 58), Vector2(580, 24), 12, Color("#bba4ce"))
	_button(root, "CHARACTER", Rect2(480, 18, 140, 32), _show_skin_select)
	for i in range(7):
		var col := i % 2
		var row := i / 2
		var x := 46.0 + float(col) * 278.0
		var y := 100.0 + float(row) * 66.0
		if i == 6:
			x = 185.0
			y = 298.0
		var unlocked := i <= unlocked_world
		var card := _panel(root, Rect2(x, y, 265, 56), Color(0.08, 0.06, 0.13, 0.94))
		var palette: Array = PALETTES[i]
		_label(card, "%02d  %s" % [i + 1, WORLD_NAMES[i]], Vector2(7, 3), Vector2(245, 24), 14, palette[3])
		_label(card, WORLD_SUBTITLES[i] if unlocked else "LOCKED  •  COMPLETE PREVIOUS WORLD", Vector2(8, 29), Vector2(243, 20), 9, Color("#b8a9c6"))
		var hit := Button.new()
		hit.position = Vector2.ZERO
		hit.size = card.size
		hit.flat = true
		hit.disabled = not unlocked
		hit.pressed.connect(_on_world_selected.bind(i))
		card.add_child(hit)
	_label(root, "Tap a world to choose its stages", Vector2(70, 330), Vector2(500, 22), 11, Color("#a995b9"))

func _show_skin_select() -> void:
	_clear_screen()
	screen_mode = "skins"
	var layer := _make_layer()
	var root := Control.new()
	root.set_anchors_and_offsets_preset(Control.PRESET_FULL_RECT)
	layer.add_child(root)
	_draw_menu_backdrop(root, 0)
	_label(root, "CHOOSE YOUR WANDERER", Vector2(30, 18), Vector2(580, 42), 25, Color("#f1d7ff"))
	_label(root, "Eight visual forms. Your movement and abilities stay the same.", Vector2(35, 58), Vector2(570, 24), 11, Color("#c7b5d7"))
	var accents := [Color("#d64b78"), Color("#8c83ff"), Color("#9c65e8"), Color("#f0b94d"), Color("#b05aff"), Color("#63dfff"), Color("#ff3c58"), Color("#ff342f")]
	for i in range(8):
		var col := i % 2
		var row := i / 2
		var x := 72.0 + float(col) * 280.0
		var y := 100.0 + float(row) * 53.0
		var caption: String = SKIN_NAMES[i]
		if i == selected_skin:
			caption = "✓  " + caption + "  (EQUIPPED)"
		_button(root, caption, Rect2(x, y, 230, 42), _select_skin.bind(i), false)
	_button(root, "← BACK TO WORLDS", Rect2(20, 315, 190, 34), _show_world_select)

func _select_skin(index: int) -> void:
	selected_skin = clampi(index, 0, 7)
	save_data.set_value("player", "skin", selected_skin)
	save_data.save("user://shadowfall_progress.cfg")
	_show_skin_select()

func _on_world_selected(index: int) -> void:
	world_index = index
	_show_stage_select()

func _show_stage_select() -> void:
	_clear_screen()
	screen_mode = "stages"
	var layer := _make_layer()
	var root := Control.new()
	root.set_anchors_and_offsets_preset(Control.PRESET_FULL_RECT)
	layer.add_child(root)
	_draw_menu_backdrop(root, world_index)
	_label(root, WORLD_NAMES[world_index].to_upper(), Vector2(25, 18), Vector2(590, 42), 25, PALETTES[world_index][3])
	_label(root, WORLD_SUBTITLES[world_index], Vector2(35, 58), Vector2(570, 24), 11, Color("#c7b5d7"))
	for i in range(7):
		var col := i % 4
		var row := i / 4
		var x := 48.0 + float(col) * 138.0
		var y := 115.0 + float(row) * 88.0
		var available := world_index < unlocked_world or (world_index == unlocked_world and i <= unlocked_stage)
		var stage_label := "STAGE %02d" % (i + 1)
		if i == 6:
			stage_label += "\nBOSS" if world_index == 6 else "\nTRIAL"
		_button(root, stage_label, Rect2(x, y, 112, 62), _on_stage_selected.bind(i), not available)
	_button(root, "← WORLDS", Rect2(20, 315, 120, 34), _show_world_select)

func _on_stage_selected(index: int) -> void:
	level_index = index
	deaths = 0
	_build_level()

func _draw_menu_backdrop(parent: Control, theme_index: int) -> void:
	var bg := ColorRect.new()
	bg.color = PALETTES[theme_index][0]
	bg.set_anchors_and_offsets_preset(Control.PRESET_FULL_RECT)
	parent.add_child(bg)
	for i in range(18):
		var star := ColorRect.new()
		star.position = Vector2(float((i * 79 + 23) % 630), float((i * 47 + 17) % 350))
		star.size = Vector2(2, 2)
		star.color = PALETTES[theme_index][3].darkened(0.2)
		parent.add_child(star)
	for i in range(8):
		var tower := ColorRect.new()
		tower.position = Vector2(float(i * 91 - 20), 240.0 - float((i * 31) % 55))
		tower.size = Vector2(42, 150)
		tower.color = PALETTES[theme_index][1].darkened(0.35)
		parent.add_child(tower)

func _build_level() -> void:
	_clear_screen()
	screen_mode = "game"
	world_root = Node2D.new()
	world_root.name = "LevelWorld"
	add_child(world_root)
	_build_world_art()
	_build_geometry()
	_build_player()
	_build_game_hud()

func _build_world_art() -> void:
	var colors: Array = PALETTES[world_index]
	var bg := ColorRect.new()
	bg.position = Vector2.ZERO
	bg.size = VIEW_SIZE
	bg.color = colors[0]
	world_root.add_child(bg)
	for i in range(14):
		var star := ColorRect.new()
		star.position = Vector2(float((i * 83 + world_index * 17) % 630), float((i * 41 + 9) % 190))
		star.size = Vector2(2, 2)
		star.color = colors[3].darkened(0.15)
		world_root.add_child(star)
	for i in range(10):
		var silhouette := Polygon2D.new()
		var x := float(i * 75 - 20)
		var h := 75.0 + float((i * 29 + world_index * 13) % 80)
		silhouette.polygon = PackedVector2Array([Vector2(x, 300), Vector2(x + 12, 300 - h), Vector2(x + 28, 300 - h - 18), Vector2(x + 47, 300 - h), Vector2(x + 60, 300)])
		silhouette.color = colors[1].darkened(0.25)
		world_root.add_child(silhouette)
	# World-specific landmark silhouettes.
	if world_index == 0 or world_index == 5:
		for i in range(4):
			_add_decoration(Rect2(55 + i * 155, 95, 18, 170), colors[1])
			_add_decoration(Rect2(45 + i * 155, 90, 38, 12), colors[2])
	elif world_index == 1 or world_index == 5:
		for i in range(7):
			_add_decoration(Rect2(i * 100, 285 - (i % 2) * 20, 100, 75), colors[2].darkened(0.3))
	elif world_index == 2:
		for i in range(7):
			_add_decoration(Rect2(i * 96 + 15, 150 + (i % 3) * 12, 13, 155), colors[1])
			_add_decoration(Rect2(i * 96 - 4, 140 + (i % 3) * 12, 52, 18), colors[2])
	elif world_index == 3:
		for i in range(5):
			_add_decoration(Rect2(50 + i * 130, 110, 70, 9), colors[2])
	elif world_index == 4:
		for i in range(18):
			_add_decoration(Rect2(float((i * 37) % 630), float((i * 23) % 230), 3, 3), colors[3])
	elif world_index == 6:
		for i in range(5):
			_add_decoration(Rect2(35 + i * 135, 70 + (i % 2) * 25, 4, 220), colors[2])

func _add_decoration(rect: Rect2, tint: Color) -> void:
	var visual := ColorRect.new()
	visual.position = rect.position
	visual.size = rect.size
	visual.color = tint
	world_root.add_child(visual)

func _build_geometry() -> void:
	var colors: Array = PALETTES[world_index]
	_add_platform(Vector2(320, 348), Vector2(640, 24), colors[1])
	var pattern := (world_index * 7 + level_index) % 7
	var platform_count := 3 + mini(level_index, 3)
	for i in range(platform_count):
		var x := 125.0 + float(i) * (360.0 / float(maxi(1, platform_count - 1)))
		var y := 285.0 - float((i * 2 + pattern + level_index) % 3) * 43.0
		var width := 86.0 if i % 2 == 0 else 66.0
		_add_platform(Vector2(x, y), Vector2(width, 12), colors[2])
	# A real gap appears in later stages; the player must use the platforms.
	if level_index >= 2:
		_add_platform(Vector2(320, 344), Vector2(95, 12), colors[1].darkened(0.2))
	# Hazard count grows gradually, while spacing stays playable.
	var count := 2 + world_index + int(level_index / 2)
	for i in range(count):
		var trap := Area2D.new()
		trap.set_script(TRAP_SCRIPT)
		var pool: Array = TRAP_POOLS[world_index]
		trap.trap_kind = String(pool[(i + level_index + pattern) % pool.size()])
		var x := 145.0 + float(i) * (420.0 / float(maxi(1, count)))
		var y := 326.0
		if i % 3 == 1:
			y = 268.0 - float((i + pattern) % 2) * 38.0
		trap.position = Vector2(x, y)
		trap.trap_triggered.connect(_on_trap_triggered)
		world_root.add_child(trap)
	# Stage 7 of the final world has a boss hazard.
	if world_index == 6 and level_index == 6:
		var boss := Area2D.new()
		boss.set_script(TRAP_SCRIPT)
		boss.trap_kind = "crusher"
		boss.position = Vector2(520, 270)
		boss.scale = Vector2(2.2, 2.2)
		boss.trap_triggered.connect(_on_trap_triggered)
		world_root.add_child(boss)
	_spawn_enemies()
	_add_exit_gate(colors[3])


func _spawn_enemies() -> void:
	# Enemy count and patrol speed rise with world and stage difficulty.
	var count := 1 + int(world_index / 2) + int(level_index / 3)
	if world_index == 6 and level_index == 6:
		count = 2
	for i in range(count):
		var enemy := Area2D.new()
		enemy.set_script(ENEMY_SCRIPT)
		enemy.enemy_kind = "blood" if world_index >= 5 else "stalker"
		enemy.boss_mode = world_index == 6 and level_index == 6 and i == count - 1
		enemy.patrol_speed = 42.0 + float(world_index * 5 + level_index * 2)
		enemy.patrol_distance = 34.0 + float(mini(level_index, 5) * 5)
		# Keep the first spawn away from the player's starting point.
		var spawn_x := 230.0 + float(i) * (300.0 / float(maxi(1, count)))
		enemy.position = Vector2(spawn_x, 326.0)
		enemy.touched_player.connect(_on_enemy_touched)
		world_root.add_child(enemy)

func _on_enemy_touched() -> void:
	_die()

func _add_platform(pos: Vector2, size: Vector2, tint: Color) -> void:
	var body := StaticBody2D.new()
	body.position = pos
	var collision := CollisionShape2D.new()
	var shape := RectangleShape2D.new()
	shape.size = size
	collision.shape = shape
	body.add_child(collision)
	var visual := ColorRect.new()
	visual.position = -size * 0.5
	visual.size = size
	visual.color = tint
	body.add_child(visual)
	world_root.add_child(body)

func _add_exit_gate(glow: Color) -> void:
	var gate := Area2D.new()
	gate.position = Vector2(612, 292)
	var collision := CollisionShape2D.new()
	var shape := RectangleShape2D.new()
	shape.size = Vector2(26, 96)
	collision.shape = shape
	gate.add_child(collision)
	var visual := ColorRect.new()
	visual.position = Vector2(-8, -42)
	visual.size = Vector2(16, 84)
	visual.color = glow
	gate.add_child(visual)
	gate.body_entered.connect(_on_exit_body_entered)
	world_root.add_child(gate)

func _build_player() -> void:
	player = CharacterBody2D.new()
	player.set_script(PLAYER_SCRIPT)
	player.position = checkpoint_position
	player.set_skin(selected_skin)
	world_root.add_child(player)
	if audio_manager and audio_manager.has_method("jump"):
		player.jumped.connect(audio_manager.jump)

func _build_game_hud() -> void:
	var layer := _make_layer()
	var root := Control.new()
	root.set_anchors_and_offsets_preset(Control.PRESET_FULL_RECT)
	layer.add_child(root)
	var colors: Array = PALETTES[world_index]
	_label(root, "%s  •  %02d/07" % [WORLD_NAMES[world_index], level_index + 1], Vector2(8, 5), Vector2(440, 26), 13, colors[3])
	_label(root, "DEATHS %d" % deaths, Vector2(470, 5), Vector2(155, 26), 11, Color("#f2d7ff"))
	message_label = _label(root, "", Vector2(145, 45), Vector2(350, 30), 16, colors[3])
	_button(root, "Ⅱ", Rect2(585, 40, 42, 36), _toggle_pause)
	# Large touch controls for phones.
	var left_button := _button(root, "◀", Rect2(18, 285, 68, 60), _noop)
	left_button.button_down.connect(_hold_left)
	left_button.button_up.connect(_release_left)
	var right_button := _button(root, "▶", Rect2(94, 285, 68, 60), _noop)
	right_button.button_down.connect(_hold_right)
	right_button.button_up.connect(_release_right)
	var jump_button := _button(root, "JUMP", Rect2(520, 280, 100, 65), _noop)
	jump_button.button_down.connect(_hold_jump)
	jump_button.button_up.connect(_release_jump)

func _noop() -> void:
	pass

func _hold_left() -> void:
	Input.action_press("ui_left")

func _release_left() -> void:
	Input.action_release("ui_left")

func _hold_right() -> void:
	Input.action_press("ui_right")

func _release_right() -> void:
	Input.action_release("ui_right")

func _hold_jump() -> void:
	Input.action_press("ui_accept")

func _release_jump() -> void:
	Input.action_release("ui_accept")

func _toggle_pause() -> void:
	if get_tree().paused:
		get_tree().paused = false
		if is_instance_valid(pause_overlay):
			pause_overlay.queue_free()
		return
	get_tree().paused = true
	pause_overlay = Control.new()
	pause_overlay.process_mode = Node.PROCESS_MODE_ALWAYS
	pause_overlay.set_anchors_and_offsets_preset(Control.PRESET_FULL_RECT)
	hud_layer.add_child(pause_overlay)
	var shade := ColorRect.new()
	shade.color = Color(0, 0, 0, 0.78)
	shade.set_anchors_and_offsets_preset(Control.PRESET_FULL_RECT)
	pause_overlay.add_child(shade)
	_label(pause_overlay, "PAUSED", Vector2(150, 95), Vector2(340, 45), 26)
	_button(pause_overlay, "RESUME", Rect2(220, 160, 200, 42), _toggle_pause)
	_button(pause_overlay, "STAGE SELECT", Rect2(220, 210, 200, 42), _return_to_stages)

func _return_to_stages() -> void:
	get_tree().paused = false
	_show_stage_select()

func _on_exit_body_entered(body: Node2D) -> void:
	if body != player:
		return
	_complete_stage()

func _complete_stage() -> void:
	if level_index < 6:
		level_index += 1
		if world_index == unlocked_world:
			unlocked_stage = maxi(unlocked_stage, level_index)
	else:
		if world_index < 6:
			unlocked_world = maxi(unlocked_world, world_index + 1)
			unlocked_stage = 0
		else:
			message_label.text = "THE SHADOWS ARE BROKEN"
			_save_progress()
			get_tree().create_timer(1.4).timeout.connect(_show_world_select)
			return
	_save_progress()
	message_label.text = "STAGE CLEARED"
	get_tree().create_timer(0.7).timeout.connect(_build_level)

func _on_trap_triggered() -> void:
	_die()

func _die() -> void:
	if not is_instance_valid(player):
		return
	deaths += 1
	if audio_manager and audio_manager.has_method("death"):
		audio_manager.death()
	player.global_position = checkpoint_position
	player.velocity = Vector2.ZERO
	if is_instance_valid(message_label):
		message_label.text = "YOU DIED  •  TRY AGAIN"
		get_tree().create_timer(0.8).timeout.connect(func():
			if is_instance_valid(message_label):
				message_label.text = ""
		)
	_update_death_counter()

func _update_death_counter() -> void:
	if not is_instance_valid(hud_layer):
		return
	for child in hud_layer.get_children():
		if child is Control:
			for item in child.get_children():
				if item is Label and item.text.begins_with("DEATHS"):
					item.text = "DEATHS %d" % deaths

func _process(_delta: float) -> void:
	if screen_mode == "game" and is_instance_valid(player) and player.global_position.y > 420:
		_die()

func _input(event: InputEvent) -> void:
	if event.is_action_pressed("ui_cancel") and screen_mode == "game":
		_toggle_pause()
