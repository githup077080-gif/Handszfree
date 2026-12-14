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
var touch_left_down := false
var touch_right_down := false
var touch_jump_down := false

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
	touch_left_down = false
	touch_right_down = false
	touch_jump_down = false
	_sync_touch_controls()
	Input.action_release("ui_left")
	Input.action_release("ui_right")
	Input.action_release("ui_accept")
	if get_tree().paused:
		get_tree().paused = false
	pause_overlay = null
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
	var view := get_viewport_rect().size
	var sx := view.x / 640.0
	var sy := view.y / 360.0
	_label(root, "SHADOWFALL", Vector2(18, 8) * Vector2(sx, sy), Vector2(400, 44) * Vector2(sx, sy), int(30 * minf(sx, sy)), Color("#f1d7ff"))
	_button(root, "CHARACTERS", Rect2(view.x - 142 * sx, 12 * sy, 132 * sx, 38 * sy), _show_skin_select)
	_label(root, "CHOOSE YOUR WORLD", Vector2(20, 54) * Vector2(sx, sy), Vector2(view.x - 40 * sx, 24 * sy), int(12 * minf(sx, sy)), Color("#c5b1d6"))
	var margin := 18.0 * sx
	var gap := 10.0 * sx
	var card_w := (view.x - margin * 2.0 - gap) * 0.5
	var card_h := minf(49.0 * sy, (view.y - 112.0 * sy) / 4.0)
	for i in range(7):
		var col := i % 2
		var row := int(i / 2)
		var rect := Rect2(margin + col * (card_w + gap), 88.0 * sy + row * (card_h + 7.0 * sy), card_w, card_h)
		var unlocked := i <= unlocked_world
		var palette: Array = PALETTES[i]
		var card := _panel(root, rect, Color(0.055, 0.045, 0.10, 0.97))
		var accent := ColorRect.new()
		accent.position = Vector2(0, 0)
		accent.size = Vector2(5 * sx, card_h)
		accent.color = palette[2]
		card.add_child(accent)
		_label(card, "%02d  %s" % [i + 1, WORLD_NAMES[i]], Vector2(12 * sx, 3 * sy), Vector2(card_w - 20 * sx, 22 * sy), int(12 * minf(sx, sy)), palette[3])
		_label(card, WORLD_SUBTITLES[i] if unlocked else "LOCKED  •  CLEAR THE PREVIOUS WORLD", Vector2(12 * sx, 25 * sy), Vector2(card_w - 20 * sx, 18 * sy), int(8 * minf(sx, sy)), Color("#b8a9c6"))
		var hit := Button.new()
		hit.position = Vector2.ZERO
		hit.size = card.size
		hit.flat = true
		hit.disabled = not unlocked
		hit.focus_mode = Control.FOCUS_NONE
		hit.pressed.connect(_on_world_selected.bind(i))
		card.add_child(hit)
	_label(root, "49 STAGES  •  TOUCH A WORLD TO BEGIN", Vector2(12 * sx, view.y - 22 * sy), Vector2(view.x - 24 * sx, 18 * sy), int(9 * minf(sx, sy)), Color("#a995b9"))

func _show_skin_select() -> void:
	_clear_screen()
	screen_mode = "skins"
	var layer := _make_layer()
	var root := Control.new()
	root.set_anchors_and_offsets_preset(Control.PRESET_FULL_RECT)
	layer.add_child(root)
	_draw_menu_backdrop(root, 0)
	var view := get_viewport_rect().size
	var sx := view.x / 640.0
	var sy := view.y / 360.0
	_label(root, "CHOOSE YOUR WANDERER", Vector2(18, 14) * Vector2(sx, sy), Vector2(view.x - 36 * sx, 38 * sy), int(23 * minf(sx, sy)), Color("#f1d7ff"))
	_label(root, "Eight forms • same abilities", Vector2(20, 52) * Vector2(sx, sy), Vector2(view.x - 40 * sx, 22 * sy), int(10 * minf(sx, sy)), Color("#c7b5d7"))
	var accents := [Color("#d64b78"), Color("#8c83ff"), Color("#9c65e8"), Color("#f0b94d"), Color("#b05aff"), Color("#63dfff"), Color("#ff3c58"), Color("#ff342f")]
	var margin := 34.0 * sx
	var gap := 12.0 * sx
	var w := (view.x - margin * 2.0 - gap) * 0.5
	var h := 43.0 * sy
	for i in range(8):
		var col := i % 2
		var row := int(i / 2)
		var caption: String = str(SKIN_NAMES[i]) + ("  ✓" if i == selected_skin else "")
		var b := _button(root, caption, Rect2(margin + col * (w + gap), 88.0 * sy + row * (h + 8.0 * sy), w, h), _select_skin.bind(i))
		b.add_theme_color_override("font_color", accents[i])
	_button(root, "← BACK TO WORLDS", Rect2(18 * sx, view.y - 42 * sy, 190 * sx, 32 * sy), _show_world_select)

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
	var view := get_viewport_rect().size
	var sx := view.x / 640.0
	var sy := view.y / 360.0
	_label(root, WORLD_NAMES[world_index].to_upper(), Vector2(18, 14) * Vector2(sx, sy), Vector2(view.x - 36 * sx, 38 * sy), int(22 * minf(sx, sy)), PALETTES[world_index][3])
	_label(root, WORLD_SUBTITLES[world_index], Vector2(20, 52) * Vector2(sx, sy), Vector2(view.x - 40 * sx, 22 * sy), int(10 * minf(sx, sy)), Color("#c7b5d7"))
	var margin := 22.0 * sx
	var gap := 10.0 * sx
	var w := (view.x - margin * 2.0 - gap * 3.0) / 4.0
	var h := 67.0 * sy
	for i in range(7):
		var col := i % 4
		var row := int(i / 4)
		var available := world_index < unlocked_world or (world_index == unlocked_world and i <= unlocked_stage)
		var stage_label := "STAGE %02d" % (i + 1)
		if i == 6:
			stage_label += "\nBOSS" if world_index == 6 else "\nTRIAL"
		var b := _button(root, stage_label, Rect2(margin + col * (w + gap), 112.0 * sy + row * (h + 14.0 * sy), w, h), _on_stage_selected.bind(i), not available)
		b.add_theme_font_size_override("font_size", int(12 * minf(sx, sy)))
	_button(root, "← WORLDS", Rect2(18 * sx, view.y - 42 * sy, 130 * sx, 32 * sy), _show_world_select)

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
	var c: Array = PALETTES[world_index]
	var bg := ColorRect.new()
	bg.size = VIEW_SIZE
	bg.color = c[0]
	world_root.add_child(bg)
	# Deep parallax sky, distant ridges and drifting light.
	for layer in range(3):
		for i in range(9):
			var x := float(i * 86 - 28 + layer * 13)
			var ridge := Polygon2D.new()
			var base_y := 235.0 + layer * 31.0
			var peak := 70.0 + float((i * 37 + world_index * 19 + layer * 11) % 90)
			ridge.polygon = PackedVector2Array([Vector2(x, base_y), Vector2(x + 28, base_y - peak), Vector2(x + 58, base_y - peak * 0.65), Vector2(x + 92, base_y)])
			ridge.color = c[1].darkened(0.28 + layer * 0.12)
			world_root.add_child(ridge)
	for i in range(28):
		var star := ColorRect.new()
		star.position = Vector2(float((i * 97 + world_index * 31) % 630), float((i * 53 + 7) % 205))
		star.size = Vector2(2 if i % 3 else 3, 2 if i % 3 else 3)
		star.color = c[3]
		world_root.add_child(star)
	# World-specific landmarks, silhouettes and foreground architecture.
	match world_index:
		0: # Forgotten Castle
			for i in range(5):
				var x := 18.0 + i * 145.0
				_add_decoration(Rect2(x, 104, 24, 190), c[1])
				_add_decoration(Rect2(x - 12, 95, 48, 14), c[2])
				_add_decoration(Rect2(x + 5, 132, 8, 20), Color("#f5bf75"))
			_add_decoration(Rect2(0, 282, 640, 18), c[1].darkened(0.25))
		1: # The Abyss: lava cavern and broken basalt.
			for i in range(8):
				var x := float(i * 88)
				var rock := Polygon2D.new()
				rock.polygon = PackedVector2Array([Vector2(x, 300), Vector2(x + 16, 245 - (i % 3) * 22), Vector2(x + 52, 270), Vector2(x + 88, 300)])
				rock.color = c[1].darkened(0.2)
				world_root.add_child(rock)
				_add_decoration(Rect2(x + 18, 286, 46, 5), c[2])
			_add_decoration(Rect2(0, 319, 640, 5), Color("#ff6b2c"))
		2: # Cursed Forest
			for i in range(9):
				var x := float(i * 78 - 12)
				_add_decoration(Rect2(x + 23, 120, 13, 190), Color("#101c1a"))
				var crown := Polygon2D.new()
				crown.polygon = PackedVector2Array([Vector2(x - 4, 165), Vector2(x + 29, 76 - (i % 3) * 14), Vector2(x + 65, 165), Vector2(x + 48, 150), Vector2(x + 15, 150)])
				crown.color = c[1]
				world_root.add_child(crown)
				_add_decoration(Rect2(x + 25, 190, 8, 5), c[3])
		3: # Hollow Temple
			for i in range(5):
				var x := 28.0 + i * 130.0
				_add_decoration(Rect2(x, 100, 15, 195), c[1])
				_add_decoration(Rect2(x - 12, 92, 39, 10), c[2])
				_add_decoration(Rect2(x + 4, 145, 7, 58), c[3].darkened(0.2))
			_add_decoration(Rect2(0, 285, 640, 8), c[2].darkened(0.25))
		4: # Frozen Kingdom
			for i in range(14):
				var x := float(i * 49)
				var icicle := Polygon2D.new()
				icicle.polygon = PackedVector2Array([Vector2(x, 0), Vector2(x + 24, 0), Vector2(x + 12, 35 + (i % 4) * 12)])
				icicle.color = c[2].darkened(0.2)
				world_root.add_child(icicle)
				_add_decoration(Rect2(x + 8, 190 + (i % 3) * 20, 3, 3), c[3])
		5: # Demon Fortress
			for i in range(6):
				var x := float(i * 112)
				_add_decoration(Rect2(x + 15, 100, 30, 190), c[1])
				var horn := Polygon2D.new()
				horn.polygon = PackedVector2Array([Vector2(x + 4, 118), Vector2(x + 10, 70), Vector2(x + 28, 112), Vector2(x + 44, 70), Vector2(x + 52, 118)])
				horn.color = c[2]
				world_root.add_child(horn)
			_add_decoration(Rect2(0, 314, 640, 7), Color("#ff4b32"))
		6: # End of Shadows
			for i in range(7):
				var x := float(i * 102)
				var shard := Polygon2D.new()
				shard.polygon = PackedVector2Array([Vector2(x + 15, 300), Vector2(x + 38, 55 + (i % 3) * 28), Vector2(x + 62, 300)])
				shard.color = c[1].darkened(0.1)
				world_root.add_child(shard)
				_add_decoration(Rect2(x + 36, 115, 4, 150), c[2])
	# Foreground floor silhouette gives every level a layered pixel-art horizon.
	_add_decoration(Rect2(0, 330, 640, 30), c[1].darkened(0.35))
	_add_decoration(Rect2(0, 330, 640, 3), c[3].darkened(0.15))

func _add_decoration(rect: Rect2, tint: Color) -> void:
	var visual := ColorRect.new()
	visual.position = rect.position
	visual.size = rect.size
	visual.color = tint
	world_root.add_child(visual)

func _build_geometry() -> void:
	var colors: Array = PALETTES[world_index]
	# Two ground sections create a readable, jumpable chasm in every stage.
	_add_platform(Vector2(112, 348), Vector2(224, 24), colors[1])
	_add_platform(Vector2(480, 348), Vector2(320, 24), colors[1])
	var pattern := (world_index * 5 + level_index * 3) % 7
	var platform_count := 3 + mini(level_index, 3)
	for i in range(platform_count):
		var x := 118.0 + float(i) * (400.0 / float(maxi(1, platform_count - 1)))
		var y := 286.0 - float((i * 2 + pattern) % 3) * 43.0
		var width := 78.0 if i % 2 == 0 else 64.0
		_add_platform(Vector2(x, y), Vector2(width, 13), colors[2])
	# A stepping stone is added in harder layouts; stage pattern changes each time.
	if level_index >= 2:
		_add_platform(Vector2(315 + float(pattern % 2) * 28, 306 - float(pattern % 3) * 18), Vector2(52, 10), colors[3].darkened(0.15))
	var count := clampi(2 + world_index + int(level_index / 2), 2, 7)
	var pool: Array = TRAP_POOLS[world_index]
	for i in range(count):
		var trap := Area2D.new()
		trap.set_script(TRAP_SCRIPT)
		trap.trap_kind = String(pool[(i + level_index + pattern) % pool.size()])
		var x := 150.0 + float(i) * (420.0 / float(maxi(1, count)))
		var y := 326.0 if i % 2 == 0 else 270.0 - float((i + pattern) % 2) * 30.0
		trap.position = Vector2(x, y)
		trap.trap_triggered.connect(_on_trap_triggered)
		world_root.add_child(trap)
	if world_index == 6 and level_index == 6:
		var boss_hazard := Area2D.new()
		boss_hazard.set_script(TRAP_SCRIPT)
		boss_hazard.trap_kind = "crusher"
		boss_hazard.position = Vector2(520, 260)
		boss_hazard.scale = Vector2(2.0, 2.0)
		boss_hazard.trap_triggered.connect(_on_trap_triggered)
		world_root.add_child(boss_hazard)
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
	visual.color = tint.darkened(0.12)
	body.add_child(visual)
	var top := ColorRect.new()
	top.position = Vector2(-size.x * 0.5, -size.y * 0.5)
	top.size = Vector2(size.x, 3)
	top.color = PALETTES[world_index][3]
	body.add_child(top)
	for seam in range(maxi(1, int(size.x / 28.0))):
		var mark := ColorRect.new()
		mark.position = Vector2(-size.x * 0.5 + seam * 28.0 + 13.0, -size.y * 0.5 + 4.0)
		mark.size = Vector2(2, maxf(3.0, size.y - 6.0))
		mark.color = tint.darkened(0.28)
		body.add_child(mark)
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
	var view := get_viewport_rect().size
	var sx := view.x / 640.0
	var sy := view.y / 360.0
	var colors: Array = PALETTES[world_index]
	_label(root, "%s  •  %02d/07" % [WORLD_NAMES[world_index], level_index + 1], Vector2(8, 5) * Vector2(sx, sy), Vector2(410, 27) * Vector2(sx, sy), int(12 * minf(sx, sy)), colors[3])
	_label(root, "DEATHS %d" % deaths, Vector2(view.x - 150 * sx, 5 * sy), Vector2(112 * sx, 26 * sy), int(10 * minf(sx, sy)), Color("#f2d7ff"))
	message_label = _label(root, "", Vector2(view.x * 0.25, 42 * sy), Vector2(view.x * 0.5, 30 * sy), int(15 * minf(sx, sy)), colors[3])
	_button(root, "Ⅱ", Rect2(view.x - 48 * sx, 38 * sy, 40 * sx, 36 * sy), _toggle_pause)
	# Thumb-friendly controls. Their callbacks are also released if the pointer leaves a button.
	var left_button := _button(root, "◀", Rect2(18 * sx, view.y - 82 * sy, 70 * sx, 64 * sy), _noop)
	left_button.button_down.connect(_hold_left)
	left_button.button_up.connect(_release_left)
	left_button.mouse_exited.connect(_release_left)
	var right_button := _button(root, "▶", Rect2(96 * sx, view.y - 82 * sy, 70 * sx, 64 * sy), _noop)
	right_button.button_down.connect(_hold_right)
	right_button.button_up.connect(_release_right)
	right_button.mouse_exited.connect(_release_right)
	var jump_button := _button(root, "JUMP", Rect2(view.x - 116 * sx, view.y - 88 * sy, 98 * sx, 70 * sy), _noop)
	jump_button.button_down.connect(_hold_jump)
	jump_button.button_up.connect(_release_jump)
	jump_button.mouse_exited.connect(_release_jump)

func _noop() -> void:
	pass

func _sync_touch_controls() -> void:
	if is_instance_valid(player) and player.has_method("set_touch_controls"):
		var axis := float(int(touch_right_down) - int(touch_left_down))
		player.set_touch_controls(axis, touch_jump_down)

func _hold_left() -> void:
	touch_left_down = true
	_sync_touch_controls()

func _release_left() -> void:
	touch_left_down = false
	_sync_touch_controls()

func _hold_right() -> void:
	touch_right_down = true
	_sync_touch_controls()

func _release_right() -> void:
	touch_right_down = false
	_sync_touch_controls()

func _hold_jump() -> void:
	touch_jump_down = true
	_sync_touch_controls()

func _release_jump() -> void:
	touch_jump_down = false
	_sync_touch_controls()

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
