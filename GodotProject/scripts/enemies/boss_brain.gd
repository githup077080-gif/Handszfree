extends Node
class_name ShadowfallBossBrain
signal phase_changed(phase: int)
signal attack_requested(attack_id: StringName)
enum Phase { INTRO, HUNT, ENRAGED, DEFEATED }
@export_range(0.05, 0.8) var enrage_health_ratio := 0.35
var phase: Phase = Phase.INTRO
func begin_encounter() -> void:
	_set_phase(Phase.HUNT)
func update_health(current: int, maximum: int) -> void:
	if maximum > 0 and phase != Phase.DEFEATED and float(current) / float(maximum) <= enrage_health_ratio:
		_set_phase(Phase.ENRAGED)
func request_attack(attack_id: StringName) -> void:
	if phase == Phase.HUNT or phase == Phase.ENRAGED:
		attack_requested.emit(attack_id)
func defeat() -> void:
	_set_phase(Phase.DEFEATED)
func _set_phase(next_phase: Phase) -> void:
	if phase != next_phase:
		phase = next_phase
		phase_changed.emit(int(phase))
