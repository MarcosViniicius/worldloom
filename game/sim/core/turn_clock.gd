extends RefCounted

const TURN_SECONDS := 0.5
const TURNS_PER_DAY := 4
const DAYS_PER_YEAR := 60
const MAX_TURNS_PER_UPDATE := 8

var completed_turns: int = 0
var is_paused: bool = true
var speed: int = 1
var _pending_seconds: float = 0.0


func advance(delta: float) -> bool:
	if is_paused or delta <= 0.0:
		return false

	_pending_seconds += delta * speed
	var turns := mini(int(_pending_seconds / TURN_SECONDS), MAX_TURNS_PER_UPDATE)
	completed_turns += turns
	_pending_seconds -= turns * TURN_SECONDS
	return turns > 0


func step_day() -> void:
	is_paused = true
	completed_turns += TURNS_PER_DAY


func day_of_year() -> int:
	@warning_ignore("integer_division")
	return completed_turns / TURNS_PER_DAY % DAYS_PER_YEAR + 1


func year() -> int:
	@warning_ignore("integer_division")
	return completed_turns / TURNS_PER_DAY / DAYS_PER_YEAR + 1


func turn_of_day() -> int:
	return completed_turns % TURNS_PER_DAY


func presentation_time() -> float:
	return completed_turns * TURN_SECONDS + minf(_pending_seconds, TURN_SECONDS)
