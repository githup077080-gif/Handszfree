extends Control
func _ready() -> void:
	var background := ColorRect.new()
	background.color = Color("#100b1b")
	background.set_anchors_and_offsets_preset(Control.PRESET_FULL_RECT)
	add_child(background)
	var title := Label.new()
	title.text = "SHADOWFALL"
	title.horizontal_alignment = HORIZONTAL_ALIGNMENT_CENTER
	title.add_theme_font_size_override("font_size", 42)
	title.add_theme_color_override("font_color", Color("#e8c7ff"))
	title.anchor_left = 0.15
	title.anchor_right = 0.85
	title.anchor_top = 0.22
	title.anchor_bottom = 0.42
	add_child(title)
	var subtitle := Label.new()
	subtitle.text = "THE SEVEN CURSED WORLDS"
	subtitle.horizontal_alignment = HORIZONTAL_ALIGNMENT_CENTER
	subtitle.add_theme_font_size_override("font_size", 12)
	subtitle.add_theme_color_override("font_color", Color("#9b82b7"))
	subtitle.anchor_left = 0.15
	subtitle.anchor_right = 0.85
	subtitle.anchor_top = 0.42
	subtitle.anchor_bottom = 0.52
	add_child(subtitle)
	var start_button := Button.new()
	start_button.text = "BEGIN JOURNEY"
	start_button.anchor_left = 0.35
	start_button.anchor_right = 0.65
	start_button.anchor_top = 0.64
	start_button.anchor_bottom = 0.78
	start_button.pressed.connect(_start_game)
	add_child(start_button)
func _start_game() -> void:
	GameState.begin_stage(0, 0)
	SceneService.open_scene("res://scenes/game.tscn")
