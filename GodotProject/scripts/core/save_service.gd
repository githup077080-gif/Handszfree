extends Node
const SAVE_PATH := "user://shadowfall_profile.cfg"
var _config := ConfigFile.new()
func _ready() -> void:
	var error := _config.load(SAVE_PATH)
	if error != OK and error != ERR_FILE_NOT_FOUND:
		push_warning("Save profile could not be read: %s" % error)
func get_unlocked_stage(world_index: int) -> int:
	return clampi(int(_config.get_value("progress", "world_%d" % world_index, 0)), 0, 6)
func unlock_stage(world_index: int, stage_index: int) -> void:
	var current := get_unlocked_stage(world_index)
	_config.set_value("progress", "world_%d" % world_index, maxi(current, clampi(stage_index, 0, 6)))
	var error := _config.save(SAVE_PATH)
	if error != OK:
		push_warning("Could not save progression: %s" % error)
func get_setting_value(section: String, key: String, fallback: Variant) -> Variant:
	return _config.get_value("settings/" + section, key, fallback)
func set_setting_value(section: String, key: String, value: Variant) -> void:
	_config.set_value("settings/" + section, key, value)
	_config.save(SAVE_PATH)
