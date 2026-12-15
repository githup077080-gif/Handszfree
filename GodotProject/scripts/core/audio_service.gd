extends Node

const SAMPLE_RATE := 22050
var music_enabled := true
var sfx_enabled := true
var master_volume := 0.8
var _music_player: AudioStreamPlayer
var _sfx_players: Array[AudioStreamPlayer] = []
var _sfx_index := 0
var _music_track := ""

func _ready() -> void:
	_music_player = AudioStreamPlayer.new()
	_music_player.bus = "Master"
	_music_player.volume_db = -20.0
	add_child(_music_player)
	for i in range(5):
		var player := AudioStreamPlayer.new()
		player.bus = "Master"
		player.volume_db = -7.0
		add_child(player)
		_sfx_players.append(player)

func play_music(track_id: StringName) -> void:
	if not music_enabled:
		return
	var key := String(track_id)
	if key == _music_track and _music_player.playing:
		return
	_music_track = key
	var world_index := clampi(int(key.get_slice("_", 1)) if key.contains("_") else 0, 0, 6)
	var root := 54.0 + float(world_index) * 4.0
	_music_player.stream = _make_ambient(root)
	_music_player.play()

func play_sfx(event_id: StringName) -> void:
	if not sfx_enabled or _sfx_players.is_empty():
		return
	var key := String(event_id)
	var frequency := 220.0
	var duration := 0.16
	var decay := 2.0
	var noise := 0.0
	match key:
		"player_jump":
			frequency = 390.0
			duration = 0.19
			decay = 1.3
		"player_attack":
			frequency = 185.0
			duration = 0.14
			decay = 2.8
			noise = 0.22
		"player_land":
			frequency = 105.0
			duration = 0.10
			decay = 3.2
		"player_hurt", "trap_hit":
			frequency = 78.0
			duration = 0.24
			decay = 1.8
			noise = 0.34
		"enemy_hit":
			frequency = 275.0
			duration = 0.11
			decay = 3.5
			noise = 0.12
		"enemy_defeat":
			frequency = 115.0
			duration = 0.36
			decay = 2.0
			noise = 0.18
		"checkpoint":
			frequency = 610.0
			duration = 0.38
			decay = 1.2
		"portal_open":
			frequency = 245.0
			duration = 0.72
			decay = 1.0
			noise = 0.08
	var player := _sfx_players[_sfx_index]
	_sfx_index = (_sfx_index + 1) % _sfx_players.size()
	player.stop()
	player.stream = _make_tone(frequency, duration, decay, noise)
	player.volume_db = linear_to_db(maxf(0.001, master_volume))
	player.play()

func set_master_volume(value: float) -> void:
	master_volume = clampf(value, 0.0, 1.0)
	if is_instance_valid(_music_player):
		_music_player.volume_db = linear_to_db(maxf(0.001, master_volume * 0.28))

func _make_tone(frequency: float, duration: float, decay: float, noise_amount: float) -> AudioStreamWAV:
	var count := int(SAMPLE_RATE * duration)
	var bytes := PackedByteArray()
	bytes.resize(count * 2)
	var rng := RandomNumberGenerator.new()
	rng.seed = int(frequency * 100.0) + count
	for i in range(count):
		var t := float(i) / float(SAMPLE_RATE)
		var envelope := pow(maxf(0.0, 1.0 - float(i) / float(count)), decay)
		var sweep := frequency * (1.0 - 0.28 * float(i) / float(count))
		var sample := sin(TAU * sweep * t) * envelope
		sample += sin(TAU * sweep * 1.51 * t) * envelope * 0.22
		sample += (rng.randf_range(-1.0, 1.0) * noise_amount * envelope)
		bytes.encode_s16(i * 2, int(clampf(sample, -1.0, 1.0) * 26000.0))
	var stream := AudioStreamWAV.new()
	stream.format = AudioStreamWAV.FORMAT_16_BITS
	stream.mix_rate = SAMPLE_RATE
	stream.stereo = false
	stream.data = bytes
	return stream

func _make_ambient(root_frequency: float) -> AudioStreamWAV:
	var count := SAMPLE_RATE * 5
	var bytes := PackedByteArray()
	bytes.resize(count * 2)
	for i in range(count):
		var t := float(i) / float(SAMPLE_RATE)
		var swell := 0.68 + 0.22 * sin(TAU * 0.16 * t)
		var sample := sin(TAU * root_frequency * t) * 0.22
		sample += sin(TAU * (root_frequency * 1.498) * t + 0.3) * 0.12
		sample += sin(TAU * (root_frequency * 2.01) * t) * 0.055
		sample += sin(TAU * 0.5 * t) * 0.035
		sample *= swell
		bytes.encode_s16(i * 2, int(clampf(sample, -1.0, 1.0) * 18000.0))
	var stream := AudioStreamWAV.new()
	stream.format = AudioStreamWAV.FORMAT_16_BITS
	stream.mix_rate = SAMPLE_RATE
	stream.stereo = false
	stream.loop_mode = AudioStreamWAV.LOOP_FORWARD
	stream.loop_begin = 0
	stream.loop_end = count
	stream.data = bytes
	return stream
