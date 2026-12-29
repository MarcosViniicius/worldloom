class_name FirstFlood
extends RefCounted

const Clock = preload("res://sim/core/turn_clock.gd")
const Terrain = preload("res://sim/world/valley_terrain.gd")
const Provisions = preload("res://sim/cities/flood_provisions.gd")
const Residents = preload("res://content/scenarios/figueira_residents.gd")

const SCENARIO_ID := "first_flood"
const SCHEMA := 1
const FLOOD_DAYS := 6
const FINAL_DAY := 7
const DAILY_GARDEN_YIELD := 8
const DAILY_WATER_CAPACITY := 16
const INITIAL_FREE := 12
const INITIAL_RESERVE := 24
const MAX_COMMANDS := 32

enum Policy { CLOSED, OPEN, AUTOMATIC }
enum Phase { DAWN, WORK, DISTRIBUTION, CLOSE }

var terrain := Terrain.first_flood()
var completed_turns := 0
var free_stock := INITIAL_FREE
var reserve_stock := INITIAL_RESERVE
var policy := Policy.CLOSED
var flood_active := false
var total_missing := 0
var _commands: Array[Dictionary] = []
var _reports: Array[Dictionary] = []
var _events: Array[Dictionary] = []
var _daily_production := 0
var _daily_distribution: Dictionary = {}
var _daily_water := 0


func queue_policy(command_id: int, requested: int) -> bool:
	if command_id <= 0 or command_id > 2147483647 or requested < Policy.CLOSED or requested > Policy.AUTOMATIC:
		return false
	for command in _commands:
		if command.id == command_id:
			return command.policy == requested
	if completed_turns != 0 or _commands.size() >= MAX_COMMANDS:
		return false

	_commands.append({"id": command_id, "policy": requested, "turn": 0})
	return true


func advance_turn() -> bool:
	if completed_turns >= FINAL_DAY * Clock.TURNS_PER_DAY:
		return false

	match completed_turns % Clock.TURNS_PER_DAY:
		Phase.DAWN:
			_begin_day()
		Phase.WORK:
			_produce()
		Phase.DISTRIBUTION:
			_distribute()
		Phase.CLOSE:
			_close_day()
	completed_turns += 1
	return true


func day() -> int:
	@warning_ignore("integer_division")
	return completed_turns / Clock.TURNS_PER_DAY + 1


func report(day_number: int) -> Dictionary:
	if day_number <= 0 or day_number > _reports.size():
		return {}
	return _reports[day_number - 1].duplicate(true)


func events() -> Array[Dictionary]:
	return _events.duplicate(true)


func snapshot() -> Dictionary:
	return {
		"scenario": SCENARIO_ID,
		"schema": SCHEMA,
		"seed": Terrain.F01_SEED,
		"completed_turns": completed_turns,
		"commands": _commands.duplicate(true),
	}


static func restore(snapshot_value: Variant) -> FirstFlood:
	if not snapshot_value is Dictionary:
		return null
	var state: Dictionary = snapshot_value
	if state.get("scenario") != SCENARIO_ID or _integer(state.get("schema")) != SCHEMA:
		return null
	if _integer(state.get("seed")) != Terrain.F01_SEED:
		return null
	var turns := _integer(state.get("completed_turns"))
	var entries: Variant = state.get("commands")
	if turns < 0 or turns > FINAL_DAY * Clock.TURNS_PER_DAY or not entries is Array:
		return null
	if entries.size() > MAX_COMMANDS:
		return null

	var restored := FirstFlood.new()
	var ids := {}
	for candidate: Variant in entries:
		if not candidate is Dictionary or _integer(candidate.get("turn")) != 0:
			return null
		var command_id := _integer(candidate.get("id"))
		var requested := _integer(candidate.get("policy"))
		if ids.has(command_id) or not restored.queue_policy(command_id, requested):
			return null
		ids[command_id] = true

	for turn in range(turns):
		restored.advance_turn()
	return restored


static func _integer(value: Variant) -> int:
	if value is int:
		return value
	if value is float and is_finite(value) and value == floorf(value) and absf(value) <= 2147483647.0:
		return int(value)
	return -1


func _begin_day() -> void:
	var today := day()
	if today == 1:
		for command in _commands:
			var previous := policy
			policy = command.policy
			if previous != policy:
				_record("granary_policy", {"previous": previous, "policy": policy, "command_id": command.id})
		_record("flood_started", {"garden": Terrain.LOW_GARDEN, "days": FLOOD_DAYS})

	flood_active = today <= FLOOD_DAYS
	if today == FLOOD_DAYS + 1:
		_record("flood_ended", {"garden": Terrain.LOW_GARDEN})
	_daily_production = 0
	_daily_water = 0
	_daily_distribution = {}


func _produce() -> void:
	var closed := _closed_garden_cells()
	for garden: Vector2i in [Terrain.HIGH_GARDEN, Terrain.LOW_GARDEN]:
		if terrain.reachable(Terrain.PLAZA, garden, closed):
			_daily_production += DAILY_GARDEN_YIELD
	free_stock += _daily_production


func _distribute() -> void:
	var needs := Residents.food_needs()
	_daily_water = 0
	var water_left := DAILY_WATER_CAPACITY
	for index in range(needs.size()):
		var people := needs[index]
		if terrain.reachable(Terrain.WELL, Terrain.HOMES[index]):
			var water := mini(people, water_left)
			water_left -= water
			_daily_water += water

	_daily_distribution = Provisions.distribute(day(), needs, free_stock, reserve_stock, policy != Policy.CLOSED)
	free_stock = _daily_distribution.free_stock
	reserve_stock = _daily_distribution.reserve_stock
	if _daily_distribution.released > 0:
		_record("reserve_released", {
			"portions": _daily_distribution.released,
			"households": _daily_distribution.reserve_by_household.duplicate(),
			"policy": policy,
		})
	if _daily_distribution.missing > 0:
		_record("food_shortage", {"portions": _daily_distribution.missing})


func _close_day() -> void:
	total_missing += _daily_distribution.missing
	var daily := _daily_distribution.duplicate(true)
	daily["day"] = day()
	daily["production"] = _daily_production
	daily["water"] = _daily_water
	daily["total_missing"] = total_missing
	_reports.append(daily)


func _closed_garden_cells() -> Array[Vector2i]:
	if not flood_active:
		return []
	var cells: Array[Vector2i] = []
	for dy in range(2):
		for dx in range(2):
			cells.append(Terrain.LOW_GARDEN + Vector2i(dx, dy))
	return cells


func _record(kind: String, data: Dictionary) -> void:
	_events.append({"id": _events.size() + 1, "day": day(), "turn": completed_turns % Clock.TURNS_PER_DAY,
		"kind": kind, "data": data})
