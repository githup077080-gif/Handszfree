extends Node
signal music_requested(track_id: StringName)
signal sfx_requested(event_id: StringName)
var music_enabled := true
var sfx_enabled := true
var master_volume := 1.0
func play_music(track_id: StringName) -> void:
	if music_enabled:
		music_requested.emit(track_id)
func play_sfx(event_id: StringName) -> void:
	if sfx_enabled:
		sfx_requested.emit(event_id)
func set_master_volume(value: float) -> void:
	master_volume = clampf(value, 0.0, 1.0)
