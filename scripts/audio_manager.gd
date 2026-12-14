extends Node
var player: AudioStreamPlayer
var enabled := true

func _ready() -> void:
	player = AudioStreamPlayer.new()
	add_child(player)

func play_tone(frequency: float = 440.0, duration: float = 0.09, volume: float = 0.18) -> void:
	if not enabled: return
	var rate := 22050
	var count := int(rate * duration)
	var bytes := PackedByteArray()
	bytes.resize(count * 2)
	for i in range(count):
		var envelope := 1.0 - float(i) / count
		var sample := sin(TAU * frequency * float(i) / rate) * envelope * volume
		var value := int(clamp(sample, -1.0, 1.0) * 32767.0)
		bytes.encode_s16(i * 2, value)
	var stream := AudioStreamWAV.new()
	stream.format = AudioStreamWAV.FORMAT_16_BITS
	stream.mix_rate = rate
	stream.stereo = false
	stream.data = bytes
	player.stream = stream
	player.play()

func jump() -> void: play_tone(520.0,0.07,0.12)
func death() -> void: play_tone(95.0,0.28,0.2)
func checkpoint() -> void: play_tone(740.0,0.16,0.13)
