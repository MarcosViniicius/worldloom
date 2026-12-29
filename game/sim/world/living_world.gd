class_name LivingWorld
extends RefCounted

const Terrain = preload("res://sim/world/valley_terrain.gd")
const Draft = preload("res://sim/world/valley_draft.gd")
const Household = preload("res://sim/people/founding_household.gd")
const Economy = preload("res://sim/cities/city_economy.gd")
const Government = preload("res://sim/government/city_government.gd")
const Diplomacy = preload("res://sim/government/city_diplomacy.gd")

const FORMAT_VERSION := 1
const MAX_EVENTS := 80
const MAX_COMMANDS := 256

enum Biome { VARZEA, FIELD, WOODLAND, ORCHARD, ROCK, WETLAND, COAST, STEPPE }
enum Season { WATERS, FLOWERS, SUN, MIST }

const BIOME_TOOLS := {
	"biome_varzea": Biome.VARZEA,
	"biome_field": Biome.FIELD,
	"biome_woodland": Biome.WOODLAND,
	"biome_orchard": Biome.ORCHARD,
	"biome_rock": Biome.ROCK,
	"biome_wetland": Biome.WETLAND,
	"biome_coast": Biome.COAST,
	"biome_steppe": Biome.STEPPE,
}

var terrain: Terrain
var biomes := PackedByteArray()
var moisture := PackedByteArray()
var fertile_days := PackedByteArray()
var sun_days := PackedByteArray()
var drought_days := PackedByteArray()
var flood_days := PackedByteArray()
var fire_days := PackedByteArray()
var frost_days := PackedByteArray()
var ore_cells := PackedByteArray()
var fauna := PackedByteArray()

var settlement := Draft.NO_CELL
var houses: Array[Dictionary] = []
var residents: Array[Dictionary] = []
var events: Array[Dictionary] = []
var economy := Economy.new()
var gov := Government.new()
var diplomacy := Diplomacy.new()
var completed_turns := 0
var next_house_id := 1
var next_person_id := 1
var next_event_id := 1
var _rng := RandomNumberGenerator.new()
var _commands: Dictionary = {}
var _command_order: Array[int] = []
var _weather_cells: Array[int] = []
var _weather_set: Dictionary[int, bool] = {}


static func from_draft(draft: Draft) -> LivingWorld:
	var world := LivingWorld.new()
	world.terrain = Terrain.new()
	world.terrain.seed_value = draft.terrain.seed_value
	world.terrain.tiles = draft.terrain.tiles.duplicate()
	world.terrain.elevation = draft.terrain.elevation.duplicate()
	world._rng.seed = draft.terrain.seed_value
	world._init_grid_from_terrain()
	if draft.settlement != Draft.NO_CELL:
		world.settlement = draft.settlement
		world._record_event("chronicle.founded", {"x": world.settlement.x, "y": world.settlement.y})
		if not draft.founding_household.is_empty():
			world._spawn_household(world.settlement + Vector2i(-1, -1), "home.founding", draft.founding_household)
	return world


func _init() -> void:
	terrain = Terrain.generate(Terrain.F01_SEED)
	_rng.seed = Terrain.F01_SEED
	_init_grid_from_terrain()


func _init_grid_from_terrain() -> void:
	var total := Terrain.SIZE * Terrain.SIZE
	biomes.resize(total)
	moisture.resize(total)
	fertile_days.resize(total)
	sun_days.resize(total)
	drought_days.resize(total)
	flood_days.resize(total)
	fire_days.resize(total)
	frost_days.resize(total)
	ore_cells.resize(total)
	fauna.resize(total)
	fertile_days.fill(0)
	sun_days.fill(0)
	drought_days.fill(0)
	flood_days.fill(0)
	fire_days.fill(0)
	frost_days.fill(0)
	ore_cells.fill(0)
	fauna.fill(0)
	_weather_cells.clear()
	_weather_set.clear()
	for y in range(Terrain.SIZE):
		for x in range(Terrain.SIZE):
			var point := Vector2i(x, y)
			var index := y * Terrain.SIZE + x
			var tile := terrain.tiles[index]
			if tile == Terrain.Tile.WATER:
				biomes[index] = Biome.COAST
				moisture[index] = 100
				if (x + y * 5) % 19 == 0:
					fauna[index] = 1
			elif tile == Terrain.Tile.WOODLAND:
				biomes[index] = Biome.WOODLAND
				moisture[index] = 65
			elif terrain.elevation[index] >= 2:
				biomes[index] = Biome.ROCK
				moisture[index] = 40
				if (x * 7 + y * 13) % 23 == 0:
					ore_cells[index] = 2
			elif _near_water(point, 2):
				biomes[index] = Biome.VARZEA
				moisture[index] = 75
			else:
				biomes[index] = Biome.FIELD
				moisture[index] = 55


func day() -> int:
	@warning_ignore("integer_division")
	return completed_turns / 4 + 1


func day_of_year() -> int:
	return ((day() - 1) % 60) + 1


func year() -> int:
	@warning_ignore("integer_division")
	return ((day() - 1) / 60) + 1


func season() -> int:
	@warning_ignore("integer_division")
	return ((day_of_year() - 1) / 15) % 4


func turn_of_day() -> int:
	return completed_turns % 4


func person_by_id(id: int) -> Dictionary:
	for person in residents:
		if int(person.id) == id:
			return person
	return {}


func house_by_id(id: int) -> Dictionary:
	for house in houses:
		if int(house.id) == id:
			return house
	return {}


func brush_cells(center: Vector2i, radius: int) -> Array[Vector2i]:
	var cells: Array[Vector2i] = []
	if not terrain.contains(center) or radius not in Draft.BRUSH_RADII:
		return cells
	for y in range(center.y - radius, center.y + radius + 1):
		for x in range(center.x - radius, center.x + radius + 1):
			var point := Vector2i(x, y)
			if terrain.contains(point) and (point - center).length_squared() <= radius * radius:
				cells.append(point)
	return cells


func apply_command(command_id: int, kind: String, payload: Dictionary) -> bool:
	if command_id <= 0:
		return false
	var signature := JSON.stringify({"kind": kind, "payload": payload})
	if _commands.has(command_id):
		return _commands[command_id] == signature
	var ok := _execute_command(kind, payload)
	if ok:
		_commands[command_id] = signature
		_command_order.append(command_id)
		while _command_order.size() > MAX_COMMANDS:
			var oldest: int = _command_order.pop_front()
			_commands.erase(oldest)
	return ok


func _execute_command(kind: String, payload: Dictionary) -> bool:
	match kind:
		"BRUSH":
			return _cmd_brush(payload)
		"POWER_FERTILE_RAIN":
			return _cmd_fertile_rain(payload)
		"POWER_GOLDEN_SUN":
			return _cmd_golden_sun(payload)
		"POWER_DROUGHT":
			return _cmd_drought(payload)
		"POWER_SUDDEN_FLOOD":
			return _cmd_sudden_flood(payload)
		"POWER_LIGHTNING":
			return _cmd_lightning(payload)
		"POWER_METEORITE":
			return _cmd_meteorite(payload)
		"POWER_QUAKE":
			return _cmd_quake(payload)
		"POWER_FROST":
			return _cmd_frost(payload)
		"POWER_FAUNA":
			return _cmd_fauna(payload)
		"POWER_INSPIRE":
			return _cmd_inspire(payload)
		"POWER_HEAL":
			return _cmd_heal(payload)
		"DIRECT_ORDER":
			return _cmd_direct_order(payload)
		"TOGGLE_FAVORITE":
			return _cmd_toggle_favorite(payload)
		"BOND_RESIDENTS":
			return _cmd_bond_residents(payload)
		"ADD_HOUSEHOLD":
			return _cmd_add_household(payload)
		"FOUND_SETTLEMENT":
			return _cmd_found_settlement(payload)
		"QUEUE_BUILD":
			return _cmd_queue_build(payload)
		"CANCEL_BUILD":
			return _cmd_cancel_build(payload)
		"DEMOLISH_STRUCTURE":
			return _cmd_demolish_structure(payload)
		"SET_AUTO_MANAGE":
			economy.auto_manage = bool(payload.get("enabled", false))
			return true
		"SET_TAX_RATES":
			return _cmd_set_tax_rates(payload)
		"RESOLVE_AUDIENCE":
			return _cmd_resolve_audience(payload)
		"START_FESTIVAL":
			return _cmd_start_festival()
		"SET_REGIME":
			return _cmd_set_regime(payload)
		"SET_LAW":
			return _cmd_set_law(payload)
		"RUN_ELECTION":
			return _cmd_run_election()
		"FOUND_NEIGHBOR_CITY":
			return _cmd_found_neighbor_city(payload)
		"START_TRADE_ROUTE":
			return _cmd_start_trade_route(payload)
		"BREAK_TRADE_ROUTE":
			return _cmd_break_trade_route(payload)
		"FORM_ALLIANCE":
			return _cmd_form_alliance(payload)
		"START_DISPUTE":
			return _cmd_start_dispute(payload)
		"TOGGLE_PERMANENT_PEACE":
			diplomacy.permanent_peace = bool(payload.get("enabled", true))
			return true
		"POWER_GOLDEN_PEACE":
			diplomacy.golden_peace()
			_record_event("chronicle.golden_peace", {})
			return true
	return false


func _cmd_brush(payload: Dictionary) -> bool:
	var center := _point(payload.get("center"))
	var radius := int(payload.get("radius", -1))
	var tool := str(payload.get("tool", ""))
	var cells := brush_cells(center, radius)
	if cells.is_empty():
		return false
	if tool in ["land", "water", "woodland"]:
		var tile := Terrain.Tile.LAND if tool == "land" else (Terrain.Tile.WATER if tool == "water" else Terrain.Tile.WOODLAND)
		for cell in cells:
			var index := cell.y * Terrain.SIZE + cell.x
			terrain.tiles[index] = tile
			if tile == Terrain.Tile.WATER:
				terrain.elevation[index] = 0
				biomes[index] = Biome.COAST
				moisture[index] = 100
				fire_days[index] = 0
				drought_days[index] = 0
			else:
				terrain.elevation[index] = maxi(1, int(terrain.elevation[index]))
				if tile == Terrain.Tile.WOODLAND:
					biomes[index] = Biome.WOODLAND
				elif biomes[index] == Biome.COAST or biomes[index] == Biome.WOODLAND:
					biomes[index] = Biome.VARZEA if _near_water(cell, 2) else Biome.FIELD
		_relocate_flooded_entities()
		return true
	if tool in ["raise", "lower", "level"]:
		var delta := 1 if tool == "raise" else (-1 if tool == "lower" else 0)
		var base := int(terrain.elevation[center.y * Terrain.SIZE + center.x])
		for cell in cells:
			var index := cell.y * Terrain.SIZE + cell.x
			var h := base if delta == 0 else clampi(int(terrain.elevation[index]) + delta, 0, Draft.MAX_HEIGHT)
			terrain.elevation[index] = h
			if h == 0:
				terrain.tiles[index] = Terrain.Tile.WATER
				biomes[index] = Biome.COAST
				moisture[index] = 100
				fire_days[index] = 0
			elif terrain.tiles[index] == Terrain.Tile.WATER:
				terrain.tiles[index] = Terrain.Tile.LAND
				biomes[index] = Biome.ROCK if h >= 2 else Biome.FIELD
			elif h >= 2 and biomes[index] in [Biome.VARZEA, Biome.WETLAND]:
				biomes[index] = Biome.ROCK
		_relocate_flooded_entities()
		return true
	if BIOME_TOOLS.has(tool):
		var biome: int = BIOME_TOOLS[tool]
		for cell in cells:
			var index := cell.y * Terrain.SIZE + cell.x
			if terrain.tiles[index] == Terrain.Tile.WATER and biome != Biome.COAST:
				terrain.tiles[index] = Terrain.Tile.LAND
				terrain.elevation[index] = 1
			elif biome == Biome.COAST:
				terrain.tiles[index] = Terrain.Tile.WATER
				terrain.elevation[index] = 0
			elif biome == Biome.WOODLAND:
				terrain.tiles[index] = Terrain.Tile.WOODLAND
				terrain.elevation[index] = maxi(1, int(terrain.elevation[index]))
			elif terrain.tiles[index] == Terrain.Tile.WOODLAND:
				terrain.tiles[index] = Terrain.Tile.LAND
			biomes[index] = biome
			if biome == Biome.STEPPE:
				moisture[index] = mini(int(moisture[index]), 25)
			elif biome == Biome.WETLAND:
				moisture[index] = maxi(int(moisture[index]), 85)
		_relocate_flooded_entities()
		return true
	return false


func _cmd_fertile_rain(payload: Dictionary) -> bool:
	var center := _point(payload.get("center"))
	var radius := int(payload.get("radius", 3))
	var cells := brush_cells(center, radius)
	if cells.is_empty():
		return false
	var put_out := 0
	for cell in cells:
		var index := cell.y * Terrain.SIZE + cell.x
		if fire_days[index] > 0:
			put_out += 1
		fire_days[index] = 0
		drought_days[index] = 0
		frost_days[index] = 0
		fertile_days[index] = 5
		moisture[index] = 100
		if fauna[index] == 3:
			fauna[index] = 0
		_mark_weather(index)
	_record_event("chronicle.power_rain", {"x": center.x, "y": center.y, "fires": put_out})
	return true


func _cmd_golden_sun(payload: Dictionary) -> bool:
	var center := _point(payload.get("center"))
	var radius := int(payload.get("radius", 5))
	var cells := brush_cells(center, radius)
	if cells.is_empty():
		return false
	for cell in cells:
		var index := cell.y * Terrain.SIZE + cell.x
		flood_days[index] = 0
		frost_days[index] = 0
		sun_days[index] = 4
		_mark_weather(index)
	for person in residents:
		if person.alive and (person.cell as Vector2i).distance_to(Vector2(center)) <= radius:
			person.mood = mini(100, int(person.mood) + 15)
	_record_event("chronicle.power_sun", {"x": center.x, "y": center.y})
	return true


func _cmd_drought(payload: Dictionary) -> bool:
	var center := _point(payload.get("center"))
	var radius := int(payload.get("radius", 5))
	var cells := brush_cells(center, radius)
	if cells.is_empty():
		return false
	for cell in cells:
		var index := cell.y * Terrain.SIZE + cell.x
		if terrain.tiles[index] != Terrain.Tile.WATER:
			moisture[index] = 0
			fertile_days[index] = 0
			flood_days[index] = 0
			drought_days[index] = 6
			_mark_weather(index)
	_record_event("chronicle.power_drought", {"x": center.x, "y": center.y})
	return true


func _cmd_sudden_flood(payload: Dictionary) -> bool:
	var center := _point(payload.get("center"))
	var radius := int(payload.get("radius", 5))
	var cells := brush_cells(center, radius)
	if cells.is_empty():
		return false
	if not economy.has_structure("floodgate"):
		for cell in cells:
			var index := cell.y * Terrain.SIZE + cell.x
			if terrain.tiles[index] != Terrain.Tile.WATER and terrain.elevation[index] <= 1:
				flood_days[index] = 4
				fire_days[index] = 0
				drought_days[index] = 0
				moisture[index] = 100
				_mark_weather(index)
		_evacuate_flooded_residents()
	_record_event("chronicle.power_flood", {"x": center.x, "y": center.y})
	return true


func _cmd_lightning(payload: Dictionary) -> bool:
	var center := _point(payload.get("center"))
	if not terrain.contains(center):
		return false
	var index := center.y * Terrain.SIZE + center.x
	var hit_house := ""
	for house in houses:
		if house.cell == center:
			house.damaged = true
			hit_house = house.name
	if terrain.tiles[index] != Terrain.Tile.WATER and (terrain.tiles[index] == Terrain.Tile.WOODLAND or drought_days[index] > 0 or moisture[index] < 45):
		fire_days[index] = 3
		_mark_weather(index)
	for person in residents:
		if person.alive and person.cell == center:
			person.cell = _nearest_safe_land(center)
			person.mood = maxi(0, int(person.mood) - 10)
			person.last_action = "action.seeking_shelter"
	_record_event("chronicle.power_lightning", {"x": center.x, "y": center.y, "house": hit_house})
	return true


func _cmd_meteorite(payload: Dictionary) -> bool:
	var center := _point(payload.get("center"))
	var cells := brush_cells(center, 3)
	if cells.is_empty():
		return false
	for cell in cells:
		var index := cell.y * Terrain.SIZE + cell.x
		var dist := cell.distance_to(Vector2(center))
		if terrain.tiles[index] != Terrain.Tile.WATER:
			if dist <= 1.5:
				biomes[index] = Biome.ROCK
				terrain.tiles[index] = Terrain.Tile.LAND
				ore_cells[index] = mini(20, int(ore_cells[index]) + 10)
				fire_days[index] = 3
				_mark_weather(index)
			for house in houses:
				if house.cell == cell:
					house.damaged = true
	for person in residents:
		if person.alive and (person.cell as Vector2i).distance_to(Vector2(center)) <= 3.0:
			person.cell = _nearest_safe_land(center + Vector2i(4, 0))
			person.mood = maxi(0, int(person.mood) - 12)
			person.last_action = "action.seeking_shelter"
	_record_event("chronicle.power_meteor", {"x": center.x, "y": center.y})
	return true


func _cmd_quake(payload: Dictionary) -> bool:
	var center := _point(payload.get("center"))
	var radius := int(payload.get("radius", 5))
	var cells := brush_cells(center, radius)
	if cells.is_empty():
		return false
	for cell in cells:
		var index := cell.y * Terrain.SIZE + cell.x
		if biomes[index] == Biome.ROCK and ore_cells[index] == 0 and (cell.x + cell.y) % 5 == 0:
			ore_cells[index] = 4
		for house in houses:
			if house.cell == cell:
				house.damaged = true
	for person in residents:
		if person.alive and (person.cell as Vector2i).distance_to(Vector2(center)) <= radius:
			person.cell = _nearest_safe_land(person.cell)
			person.last_action = "action.seeking_shelter"
	_record_event("chronicle.power_quake", {"x": center.x, "y": center.y})
	return true


func _cmd_frost(payload: Dictionary) -> bool:
	var center := _point(payload.get("center"))
	var radius := int(payload.get("radius", 5))
	var cells := brush_cells(center, radius)
	if cells.is_empty():
		return false
	for cell in cells:
		var index := cell.y * Terrain.SIZE + cell.x
		if terrain.tiles[index] != Terrain.Tile.WATER:
			frost_days[index] = 4
			sun_days[index] = 0
			_mark_weather(index)
	_record_event("chronicle.power_frost", {"x": center.x, "y": center.y})
	return true


func _cmd_fauna(payload: Dictionary) -> bool:
	var center := _point(payload.get("center"))
	var radius := int(payload.get("radius", 3))
	var kind := clampi(int(payload.get("kind", 2)), 1, 3)
	var cells := brush_cells(center, radius)
	if cells.is_empty():
		return false
	for cell in cells:
		var index := cell.y * Terrain.SIZE + cell.x
		if kind == 1 and terrain.tiles[index] == Terrain.Tile.WATER:
			fauna[index] = 1
		elif kind in [2, 3] and terrain.tiles[index] != Terrain.Tile.WATER:
			fauna[index] = kind
	_record_event("chronicle.power_fauna", {"kind": kind, "x": center.x, "y": center.y})
	return true


func _cmd_inspire(payload: Dictionary) -> bool:
	var person := person_by_id(int(payload.get("person_id", 0)))
	if person.is_empty() or not person.alive:
		return false
	person.craft_xp = mini(999, int(person.craft_xp) + 30)
	person.mood = mini(100, int(person.mood) + 20)
	person.last_action = "action.inspired"
	_record_event("chronicle.power_inspire", {"name": person.name, "xp": person.craft_xp})
	return true


func _cmd_heal(payload: Dictionary) -> bool:
	var person := person_by_id(int(payload.get("person_id", 0)))
	if person.is_empty() or not person.alive:
		return false
	person.sick_days = 0
	person.health = 100
	person.food = 100
	person.water = 100
	person.rest = 100
	person.mood = maxi(int(person.mood), 80)
	person.last_action = "action.healed"
	_record_event("chronicle.power_heal", {"name": person.name})
	return true


func _cmd_direct_order(payload: Dictionary) -> bool:
	var person := person_by_id(int(payload.get("person_id", 0)))
	var target := _point(payload.get("target"))
	var task := str(payload.get("task", "work"))
	if person.is_empty() or not person.alive or not terrain.contains(target):
		return false
	if task not in ["work", "harvest", "rest", "patrol"]:
		return false
	if terrain.tile_at(target) == Terrain.Tile.WATER:
		target = _nearest_safe_land(target)
	person.order = {"task": task, "target": [target.x, target.y], "turns_left": 4}
	person.last_action = "action.ordered"
	_record_event("chronicle.direct_order", {"name": person.name, "task": task, "x": target.x, "y": target.y})
	return true


func _cmd_toggle_favorite(payload: Dictionary) -> bool:
	var person := person_by_id(int(payload.get("person_id", 0)))
	if person.is_empty():
		return false
	person.favorite = not bool(person.favorite)
	return true


func _cmd_bond_residents(payload: Dictionary) -> bool:
	var a := person_by_id(int(payload.get("a_id", 0)))
	var b := person_by_id(int(payload.get("b_id", 0)))
	var kind := str(payload.get("kind", "friend"))
	if a.is_empty() or b.is_empty() or int(a.id) == int(b.id):
		return false
	if kind == "partner":
		if int(a.age) < 18 or int(b.age) < 18:
			return false
		if int(a.id) in b.siblings or int(b.id) in a.siblings:
			return false
		if int(a.guardian_id) == int(b.id) or int(b.guardian_id) == int(a.id):
			return false
		if int(a.partner_id) > 0 and int(a.partner_id) != int(b.id):
			var old_a := person_by_id(int(a.partner_id))
			if not old_a.is_empty():
				old_a.partner_id = 0
		if int(b.partner_id) > 0 and int(b.partner_id) != int(a.id):
			var old_b := person_by_id(int(b.partner_id))
			if not old_b.is_empty():
				old_b.partner_id = 0
		a.partner_id = int(b.id)
		b.partner_id = int(a.id)
		a.mood = mini(100, int(a.mood) + 12)
		b.mood = mini(100, int(b.mood) + 12)
		_record_event("chronicle.union", {"a": a.name, "b": b.name})
		return true
	if kind == "friend":
		a.mood = mini(100, int(a.mood) + 10)
		b.mood = mini(100, int(b.mood) + 10)
		return true
	if kind == "rival":
		a.mood = maxi(0, int(a.mood) - 10)
		b.mood = maxi(0, int(b.mood) - 10)
		return true
	return false


func _cmd_add_household(payload: Dictionary) -> bool:
	var cell := _point(payload.get("cell"))
	var raw_members: Variant = payload.get("members")
	var house_name := str(payload.get("name", "home.settler"))
	if not terrain.contains(cell) or terrain.tile_at(cell) == Terrain.Tile.WATER:
		return false
	var checked: Variant = Household.validate(raw_members)
	if checked == null or checked.is_empty():
		return false
	if settlement == Draft.NO_CELL:
		settlement = cell
	_spawn_household(cell, house_name, checked)
	_record_event("chronicle.household_arrived", {"count": checked.size(), "x": cell.x, "y": cell.y})
	return true


func _cmd_found_settlement(payload: Dictionary) -> bool:
	var center := _point(payload.get("center"))
	if settlement != Draft.NO_CELL or not terrain.contains(center):
		return false
	for dy in range(-1, 2):
		for dx in range(-1, 2):
			if terrain.tile_at(center + Vector2i(dx, dy)) == Terrain.Tile.WATER:
				return false
	settlement = center
	_record_event("chronicle.founded", {"x": center.x, "y": center.y})
	return true


func _cmd_queue_build(payload: Dictionary) -> bool:
	var kind := str(payload.get("kind", ""))
	var cell := _point(payload.get("cell"))
	var priority := int(payload.get("priority", 1))
	var bid := economy.queue_build(kind, cell, terrain, settlement, priority)
	if bid <= 0:
		return false
	_record_event("chronicle.build_queued", {"kind": kind, "x": cell.x, "y": cell.y})
	return true


func _cmd_cancel_build(payload: Dictionary) -> bool:
	var bid := int(payload.get("build_id", 0))
	if not economy.cancel_build(bid):
		return false
	_record_event("chronicle.build_cancelled", {"id": bid})
	return true


func _cmd_demolish_structure(payload: Dictionary) -> bool:
	var sid := int(payload.get("struct_id", 0))
	if not economy.demolish_structure(sid):
		return false
	_record_event("chronicle.demolished", {"id": sid})
	return true


func _cmd_set_tax_rates(payload: Dictionary) -> bool:
	var craft := int(payload.get("craft_rate", gov.craft_tax_rate))
	var tariff := int(payload.get("tariff_rate", gov.market_tariff_rate))
	var prop := int(payload.get("prop_tax", gov.property_tax))
	var exempt := int(payload.get("exempt", gov.exempt_vocation))
	if not gov.set_tax_rates(craft, tariff, prop, exempt):
		return false
	_record_event("chronicle.tax_changed", {"craft": craft, "tariff": tariff})
	return true


func _cmd_resolve_audience(payload: Dictionary) -> bool:
	var aud_id := int(payload.get("audience_id", 0))
	var opt_id := int(payload.get("option_id", 0))
	if gov.pending_audience.is_empty() or int(gov.pending_audience.id) != aud_id:
		return false
	if opt_id < 1 or opt_id > 3:
		return false
	_apply_audience_option(opt_id)
	return true


func _apply_audience_option(opt_id: int) -> void:
	var kind := int(gov.pending_audience.get("kind", 0))
	if kind == Government.AudienceKind.TAX_PETITION:
		if opt_id == 1:
			gov.craft_tax_rate = maxi(0, gov.craft_tax_rate - 10)
			gov.trust = mini(100, gov.trust + 8)
		elif opt_id == 2:
			gov.trust = maxi(0, gov.trust - 5)
		elif opt_id == 3:
			if economy.treasury >= 5 and not houses.is_empty():
				economy.treasury -= 5
				houses[0].coins = int(houses[0].coins) + 5
			gov.trust = mini(100, gov.trust + 6)
	elif kind == Government.AudienceKind.DOCK_TARIFF:
		if opt_id == 1:
			gov.tariff_waiver_days = 15
			economy.wood += 20
			gov.trust = mini(100, gov.trust + 5)
		elif opt_id == 2:
			gov.market_tariff_rate = maxi(0, gov.market_tariff_rate - 5)
			economy.wood += 10
			gov.trust = mini(100, gov.trust + 2)
		elif opt_id == 3:
			gov.trust = maxi(0, gov.trust - 3)
	_record_event("chronicle.audience_resolved", {"option": opt_id})
	gov.pending_audience = {}


func _cmd_start_festival() -> bool:
	if economy.treasury < 15 or economy.food < 12:
		return false
	economy.treasury -= 15
	economy.maintenance_spent += 15
	economy.food -= 12
	gov.trust = mini(100, gov.trust + 8)
	for person in residents:
		if person.alive:
			person.mood = mini(100, int(person.mood) + 20)
	_record_event("chronicle.festival", {})
	return true


func _cmd_set_regime(payload: Dictionary) -> bool:
	var next_reg := int(payload.get("regime", -1))
	if not gov.set_regime(next_reg):
		return false
	_record_event("chronicle.regime_changed", {"regime": next_reg})
	return true


func _cmd_set_law(payload: Dictionary) -> bool:
	var lid := int(payload.get("law_id", -1))
	var opt := int(payload.get("option", -1))
	if not gov.set_law(lid, opt):
		return false
	_record_event("chronicle.law_changed", {"law": lid, "option": opt})
	return true


func _cmd_run_election() -> bool:
	var res := gov.run_election(residents, day())
	if not bool(res.quorum):
		return false
	_record_event("chronicle.election", {"voters": res.voters})
	return true


func _cmd_found_neighbor_city(payload: Dictionary) -> bool:
	var cname := str(payload.get("name", "Porto Novo")).strip_edges()
	var cell := _point(payload.get("cell"))
	if cname.is_empty() or not terrain.contains(cell):
		return false
	diplomacy.add_neighbor_city(cname, cell, int(payload.get("relation", 15)))
	_record_event("chronicle.neighbor_city", {"name": cname})
	return true


func _cmd_start_trade_route(payload: Dictionary) -> bool:
	var cid := int(payload.get("city_id", 0))
	var custody := int(payload.get("custody", 10))
	var rid := diplomacy.start_trade_route(cid, custody, economy)
	if rid <= 0:
		return false
	_record_event("chronicle.trade_started", {"custody": custody})
	return true


func _cmd_break_trade_route(payload: Dictionary) -> bool:
	var rid := int(payload.get("route_id", 0))
	if not diplomacy.break_trade_route(rid, economy):
		return false
	_record_event("chronicle.trade_broken", {"id": rid})
	return true


func _cmd_form_alliance(payload: Dictionary) -> bool:
	var cid := int(payload.get("city_id", 0))
	if not diplomacy.form_alliance_or_marriage(cid):
		return false
	_record_event("chronicle.alliance", {"id": cid})
	return true


func _cmd_start_dispute(payload: Dictionary) -> bool:
	var cid := int(payload.get("city_id", 0))
	var border := _point(payload.get("border_cell"))
	if not terrain.contains(border):
		border = settlement if settlement != Draft.NO_CELL else Vector2i(32, 26)
	if not diplomacy.start_dispute(cid, border, economy):
		return false
	for person in residents:
		if person.alive:
			person.cell = settlement if settlement != Draft.NO_CELL else person.home_cell
			person.last_action = "action.seeking_shelter"
	_record_event("chronicle.dispute_started", {"id": cid})
	return true


func advance_turn() -> void:
	var turn := turn_of_day()
	match turn:
		0:
			_turn_dawn()
		1:
			_turn_work()
		2:
			_turn_distribution()
		3:
			_turn_close()
	completed_turns += 1


func _turn_dawn() -> void:
	if gov.tariff_waiver_days > 0:
		gov.tariff_waiver_days -= 1
	if gov.protest_days > 0:
		gov.protest_days -= 1
	if not gov.pending_audience.is_empty() and day() > int(gov.pending_audience.get("deadline_day", 0)):
		_apply_audience_option(2)
	var spawned_aud := gov.maybe_spawn_audience(day(), economy.era, economy.has_structure("market"))
	if not spawned_aud.is_empty():
		_record_event("chronicle.audience_opened", {})
	economy.maybe_auto_queue(terrain, settlement)
	var next_fires: Array[Vector2i] = []
	var keep_weather: Array[int] = []
	_weather_set.clear()
	for index: int in _weather_cells:
		@warning_ignore("integer_division")
		var y := index / Terrain.SIZE
		var x := index % Terrain.SIZE
		if fire_days[index] > 0:
			for offset: Vector2i in Terrain.DIRECTIONS:
				var neighbor := Vector2i(x, y) + offset
				if terrain.contains(neighbor):
					var ni := neighbor.y * Terrain.SIZE + neighbor.x
					if fire_days[ni] == 0 and fertile_days[ni] == 0 and flood_days[ni] == 0:
						if terrain.tiles[ni] == Terrain.Tile.WOODLAND and (drought_days[ni] > 0 or moisture[ni] < 35):
							if _rng.randi_range(0, 99) < 35:
								next_fires.append(neighbor)
			fire_days[index] -= 1
			if fire_days[index] == 0 and terrain.tiles[index] == Terrain.Tile.WOODLAND:
				terrain.tiles[index] = Terrain.Tile.LAND
				biomes[index] = Biome.FIELD
		if fertile_days[index] > 0:
			fertile_days[index] -= 1
			moisture[index] = mini(100, int(moisture[index]) + 10)
		if sun_days[index] > 0:
			sun_days[index] -= 1
		if drought_days[index] > 0:
			drought_days[index] -= 1
			var drain := 7 if economy.branch_level("water") >= 1 else 15
			moisture[index] = maxi(0, int(moisture[index]) - drain)
		if flood_days[index] > 0:
			flood_days[index] -= 1
			moisture[index] = mini(100, int(moisture[index]) + 15)
		if frost_days[index] > 0:
			frost_days[index] -= 1
		if fire_days[index] + fertile_days[index] + sun_days[index] + drought_days[index] + flood_days[index] + frost_days[index] > 0:
			keep_weather.append(index)
			_weather_set[index] = true
	_weather_cells = keep_weather
	for burn_cell in next_fires:
		var bi := burn_cell.y * Terrain.SIZE + burn_cell.x
		fire_days[bi] = 3
		_mark_weather(bi)


func _turn_work() -> void:
	for house in houses:
		if house.damaged:
			for person in residents:
				if person.alive and int(person.household_id) == int(house.id) and int(person.age) >= 13:
					house.damaged = false
					break
	var working_adults := 0
	for person in residents:
		if not person.alive:
			continue
		var current: Vector2i = person.cell
		if not terrain.contains(current) or terrain.tile_at(current) == Terrain.Tile.WATER:
			current = _nearest_safe_land(current)
			person.cell = current
		var order: Dictionary = person.order
		if not order.is_empty():
			var goal := _point(order.get("target"))
			if terrain.contains(goal) and terrain.tile_at(goal) != Terrain.Tile.WATER:
				person.cell = _step_toward(current, goal)
			order.turns_left = int(order.turns_left) - 1
			person.last_action = "action.ordered"
			if int(person.age) >= 13:
				person.craft_xp = mini(999, int(person.craft_xp) + 2)
				working_adults += 1
			if int(order.turns_left) <= 0:
				person.order = {}
			continue
		if int(person.sick_days) > 0:
			person.cell = _step_toward(current, person.home_cell)
			person.last_action = "action.resting"
			continue
		if gov.protest_days > 0 and int(person.age) >= 18 and int(person.mood) < 45:
			person.cell = _step_toward(current, settlement if settlement != Draft.NO_CELL else person.home_cell)
			person.last_action = "action.protesting"
			continue
		var anchor: Vector2i = settlement if settlement != Draft.NO_CELL else person.home_cell
		if int(person.age) >= 13:
			working_adults += 1
			var dx := _rng.randi_range(-1, 1)
			var dy := _rng.randi_range(-1, 1)
			var candidate := (anchor + Vector2i(dx, dy)).clamp(Vector2i.ZERO, Vector2i.ONE * (Terrain.SIZE - 1))
			if terrain.tile_at(candidate) != Terrain.Tile.WATER and not _is_hazardous(candidate):
				person.cell = _step_toward(current, candidate)
			var pos: Vector2i = person.cell
			var index := pos.y * Terrain.SIZE + pos.x
			var xp_gain := 2 if (fertile_days[index] > 0 or sun_days[index] > 0 or int(person.first_trait) == Household.Trait.DEDICATED) else 1
			if economy.has_structure("school") and int(person.age) <= 17:
				xp_gain += 1
			person.craft_xp = mini(999, int(person.craft_xp) + xp_gain)
			person.last_action = "action.working"
			if economy.era >= 3 and int(person.age) >= 18:
				var pay := 10 + (5 if int(person.craft_xp) >= 120 else (2 if int(person.craft_xp) >= 30 else 0))
				var rate := 0 if gov.exempt_vocation == int(person.vocation) else gov.craft_tax_rate
				@warning_ignore("integer_division")
				var tax := (pay * rate) / 100
				var net := pay - tax
				economy.coins_emitted += pay
				economy.treasury += tax
				var house := house_by_id(int(person.household_id))
				if not house.is_empty():
					house.coins = int(house.get("coins", 0)) + net
		else:
			person.cell = _step_toward(current, person.home_cell)
			person.last_action = "action.playing"
	if settlement != Draft.NO_CELL:
		economy.wood += 1 + economy.count_structure("woodcamp") * 3
		economy.stone += economy.count_structure("quarry") * 2
		economy.food += economy.count_structure("garden") * 6
		if economy.has_structure("workshop"):
			economy.tools += 1
			economy.comfort_goods += 1
		if economy.has_structure("forge"):
			economy.metal += 1
			economy.tools += 1
			if settlement != Draft.NO_CELL and ore_cells[settlement.y * Terrain.SIZE + settlement.x] > 0:
				economy.metal += 1
		var finished := economy.advance_builds(terrain, settlement, working_adults + (1 if gov.law_option(Government.Law.WORKDAY) == 2 else 0))
		for built in finished:
			_record_event("chronicle.build_done", {"kind": built.kind})
	var completed_routes := diplomacy.tick_routes(economy)
	for _cr in completed_routes:
		_record_event("chronicle.trade_completed", {})
	var guard_active := gov.law_option(Government.Law.GUARD) >= 1 or economy.has_structure("customs")
	var shifted := diplomacy.tick_disputes(guard_active)
	for sc in shifted:
		_record_event("chronicle.border_shifted", {"name": sc.name})


func _turn_distribution() -> void:
	var has_clinic := economy.has_structure("clinic")
	for person in residents:
		if not person.alive:
			continue
		if has_clinic and int(person.sick_days) > 0:
			person.sick_days = maxi(0, int(person.sick_days) - (3 if economy.branch_level("wisdom") >= 1 else 2))
		var pos: Vector2i = person.cell
		var index := pos.y * Terrain.SIZE + pos.x
		var harvest := 16
		if fertile_days[index] > 0 or sun_days[index] > 0 or fauna[index] == 2:
			harvest = 24
		elif drought_days[index] > 0 or flood_days[index] > 0 or frost_days[index] > 0 or fauna[index] == 3:
			harvest = 8
		elif economy.food > 0:
			economy.food = maxi(0, economy.food - 1)
		person.food = clampi(int(person.food) - 10 + harvest, 0, 100)
		var water_gain := 18 if (moisture[index] >= 20 or _near_water(person.cell, 12) or economy.has_structure("well")) else 6
		person.water = clampi(int(person.water) - 10 + water_gain, 0, 100)
	if economy.era >= 3 and (economy.has_structure("market") or not economy.structures.is_empty()) and gov.combined_tax_load() < 35:
		for house in houses:
			if int(house.get("coins", 0)) >= 15:
				house.coins = int(house.coins) - 5
				economy.treasury += 5
				for person in residents:
					if person.alive and int(person.household_id) == int(house.id):
						person.mood = mini(100, int(person.mood) + 4)
			if int(house.level) == 1 and int(house.get("coins", 0)) >= 25 and gov.combined_tax_load() <= 25:
				house.coins = int(house.coins) - 15
				economy.maintenance_spent += 15
				house.level = 2
				_record_event("chronicle.house_upgraded", {"level": 2})
			elif int(house.level) == 2 and economy.era >= 4 and int(house.get("coins", 0)) >= 60 and gov.combined_tax_load() <= 25:
				house.coins = int(house.coins) - 30
				economy.maintenance_spent += 30
				house.level = 3
				_record_event("chronicle.house_upgraded", {"level": 3})


func _turn_close() -> void:
	var new_year := (completed_turns + 1) % 240 == 0
	var new_season := (completed_turns + 1) % 60 == 0
	var tax_load := gov.combined_tax_load()
	var masters := 0
	for person in residents:
		if not person.alive:
			continue
		if int(person.craft_xp) >= 120:
			masters += 1
		var home_ok := true
		var house := house_by_id(int(person.household_id))
		if not house.is_empty() and house.damaged:
			home_ok = false
		person.rest = clampi(int(person.rest) + (12 if home_ok else 4) - 8, 0, 100)
		if int(person.sick_days) > 0:
			person.sick_days -= 1
			person.health = clampi(int(person.health) + 10, 0, 100)
		elif int(person.food) < 15 or int(person.water) < 15:
			person.health = clampi(int(person.health) - 8, 10, 100)
		else:
			person.health = clampi(int(person.health) + 4, 0, 100)
		var pos: Vector2i = person.cell
		var index := pos.y * Terrain.SIZE + pos.x
		var mood_delta := 1 if (sun_days[index] > 0 or biomes[index] == Biome.ORCHARD or tax_load <= 5) else 0
		if not home_ok or fire_days[index] > 0 or flood_days[index] > 0 or frost_days[index] > 0:
			mood_delta -= 4
		if tax_load >= 35:
			mood_delta -= 8
		elif tax_load >= 30:
			mood_delta -= 3
		person.mood = clampi(int(person.mood) + mood_delta, 0, 100)
		if new_year:
			person.age = mini(Household.MAX_AGE, int(person.age) + 1)
	if new_year:
		_process_lifecycle_year()
	if tax_load <= 5:
		gov.trust = mini(100, gov.trust + 1)
	elif tax_load >= 35:
		gov.trust = maxi(0, gov.trust - 3)
		if gov.protest_days == 0:
			gov.protest_days = 2
			_record_event("chronicle.tax_protest", {"rate": gov.craft_tax_rate})
		for house in houses:
			var sum_mood := 0
			var alive_count := 0
			for person in residents:
				if person.alive and int(person.household_id) == int(house.id):
					sum_mood += int(person.mood)
					alive_count += 1
			if alive_count > 0 and sum_mood < alive_count * 50:
				house.emigration_streak = int(house.get("emigration_streak", 0)) + 1
				if int(house.emigration_streak) >= 3:
					house.emigration_streak = 0
					gov.emigration_count += 1
					_record_event("chronicle.tax_exodus", {"house": house.name})
	elif tax_load >= 30:
		gov.trust = maxi(0, gov.trust - 2)
	if new_season:
		for house in houses:
			if int(house.level) >= 2 and gov.property_tax > 0:
				var due := mini(int(house.get("coins", 0)), gov.property_tax)
				house.coins = int(house.get("coins", 0)) - due
				economy.treasury += due
		var maint_due := 0
		for s in economy.structures:
			maint_due += int(Economy.CATALOG.get(s.kind, {}).get("maint", 0))
		var maint_paid := mini(economy.treasury, maint_due)
		economy.treasury -= maint_paid
		economy.maintenance_spent += maint_paid
		if gov.budget_food_subsidy > 0 and economy.treasury >= 2 and not houses.is_empty():
			economy.treasury -= 2
			houses[0].coins = int(houses[0].get("coins", 0)) + 2
		for unlocked_branch: String in economy.record_seasonal_branches(diplomacy.permanent_peace, masters):
			_record_event("chronicle.branch_unlocked", {"branch": unlocked_branch})
	var new_era := economy.evaluate_era(houses, masters)
	if new_era > 0:
		_record_event("chronicle.era_unlocked", {"era": new_era})


func _spawn_household(origin: Vector2i, house_name: String, members: Array) -> void:
	var house_cell := _nearest_safe_land(origin)
	var house_id := next_house_id
	next_house_id += 1
	houses.append({
		"id": house_id,
		"name": house_name,
		"cell": house_cell,
		"level": 1,
		"capacity": Household.MAX_MEMBERS,
		"damaged": false,
		"coins": 0,
		"emigration_streak": 0,
	})
	var slot_to_id: Dictionary = {}
	for slot_index in range(members.size()):
		var person_id := next_person_id
		next_person_id += 1
		slot_to_id[slot_index + 1] = person_id
	for slot_index in range(members.size()):
		var spec: Dictionary = members[slot_index]
		var person_id: int = slot_to_id[slot_index + 1]
		var guardian_slot := int(spec.get("guardian", 0))
		var partner_slot := int(spec.get("partner", 0))
		var sibling_ids: Array[int] = []
		for sib_slot: int in spec.get("siblings", []):
			if slot_to_id.has(sib_slot):
				sibling_ids.append(int(slot_to_id[sib_slot]))
		residents.append({
			"id": person_id,
			"name": spec.name,
			"age": int(spec.age),
			"pronoun": int(spec.get("pronoun", 0)),
			"outfit": int(spec.get("outfit", 0)),
			"vocation": int(spec.get("vocation", 0)),
			"first_trait": int(spec.get("first_trait", 0)),
			"second_trait": int(spec.get("second_trait", 0)),
			"household_id": house_id,
			"guardian_id": int(slot_to_id[guardian_slot]) if guardian_slot > 0 and slot_to_id.has(guardian_slot) else 0,
			"relationship": int(spec.get("relationship", 0)),
			"partner_id": int(slot_to_id[partner_slot]) if partner_slot > 0 and slot_to_id.has(partner_slot) else 0,
			"siblings": sibling_ids,
			"favorite": false,
			"food": 85,
			"water": 85,
			"rest": 85,
			"health": 100,
			"mood": 78,
			"craft_xp": 15 if int(spec.age) >= 18 else 0,
			"sick_days": 0,
			"cell": house_cell,
			"home_cell": house_cell,
			"order": {},
			"alive": true,
			"last_action": "action.settled",
		})


func _relocate_flooded_entities() -> void:
	for house in houses:
		if terrain.tile_at(house.cell) == Terrain.Tile.WATER:
			var safe := _nearest_safe_land(house.cell)
			house.cell = safe
			house.damaged = true
			for person in residents:
				if int(person.household_id) == int(house.id):
					person.home_cell = safe
	_evacuate_flooded_residents()


func _evacuate_flooded_residents() -> void:
	for person in residents:
		if not person.alive:
			continue
		var pos: Vector2i = person.cell
		if not terrain.contains(pos) or terrain.tile_at(pos) == Terrain.Tile.WATER or flood_days[pos.y * Terrain.SIZE + pos.x] > 0:
			person.cell = _nearest_safe_land(pos)
			person.last_action = "action.seeking_shelter"


func _is_hazardous(point: Vector2i) -> bool:
	var index := point.y * Terrain.SIZE + point.x
	return fire_days[index] > 0 or flood_days[index] > 0


func _step_toward(from: Vector2i, goal: Vector2i) -> Vector2i:
	if from == goal:
		return from
	var step := Vector2i(signi(goal.x - from.x), signi(goal.y - from.y))
	for candidate: Vector2i in [
		from + Vector2i(step.x, 0),
		from + Vector2i(0, step.y),
		from + step,
	]:
		if terrain.contains(candidate) and terrain.tile_at(candidate) != Terrain.Tile.WATER:
			return candidate
	return from


func _nearest_safe_land(origin: Vector2i) -> Vector2i:
	var clamped := origin.clamp(Vector2i.ZERO, Vector2i.ONE * (Terrain.SIZE - 1))
	if terrain.tile_at(clamped) != Terrain.Tile.WATER and flood_days[clamped.y * Terrain.SIZE + clamped.x] == 0:
		return clamped
	if settlement != Draft.NO_CELL and terrain.tile_at(settlement) != Terrain.Tile.WATER:
		return settlement
	for radius in range(1, Terrain.SIZE):
		for dy in range(-radius, radius + 1):
			for dx in range(-radius, radius + 1):
				var candidate := clamped + Vector2i(dx, dy)
				if terrain.contains(candidate) and terrain.tile_at(candidate) != Terrain.Tile.WATER:
					if flood_days[candidate.y * Terrain.SIZE + candidate.x] == 0:
						return candidate
	return clamped


func _near_water(point: Vector2i, max_dist: int) -> bool:
	for dy in range(-max_dist, max_dist + 1):
		for dx in range(-max_dist, max_dist + 1):
			var p := point + Vector2i(dx, dy)
			if terrain.contains(p) and terrain.tile_at(p) == Terrain.Tile.WATER:
				return true
	return false


func _mark_weather(index: int) -> void:
	if not _weather_set.has(index):
		_weather_set[index] = true
		_weather_cells.append(index)


func _process_lifecycle_year() -> void:
	var to_die: Array[int] = []
	var living_count := 0
	for person in residents:
		if not person.alive:
			continue
		living_count += 1
		var age := int(person.age)
		if age >= 92 or (age >= 82 and _rng.randi_range(0, 99) < (age - 78) * 6):
			to_die.append(int(person.id))
	for pid: int in to_die:
		if living_count > 2:
			_handle_death(pid)
			living_count -= 1
	if living_count < 16:
		for house in houses:
			if living_count >= 16:
				break
			var members := 0
			var parent_a: Dictionary = {}
			var parent_b: Dictionary = {}
			for p in residents:
				if p.alive and int(p.household_id) == int(house.id):
					members += 1
					if int(p.age) >= 20 and int(p.age) <= 45:
						if parent_a.is_empty():
							parent_a = p
						elif int(p.id) == int(parent_a.get("partner_id", 0)):
							parent_b = p
			if members > 0 and members < Household.MAX_MEMBERS and not parent_a.is_empty() and (not parent_b.is_empty() or _rng.randi_range(0, 99) < 35):
				if int(parent_a.mood) >= 50 and year() % 4 == int(house.id) % 4:
					_spawn_child(house, parent_a)
					living_count += 1
	var dead_indices: Array[int] = []
	for idx in range(residents.size()):
		if not residents[idx].alive:
			dead_indices.append(idx)
	while dead_indices.size() > 16:
		var drop_idx: int = dead_indices.pop_front()
		residents.remove_at(drop_idx)
		for k in range(dead_indices.size()):
			dead_indices[k] -= 1


func _handle_death(person_id: int) -> void:
	var deceased := person_by_id(person_id)
	if deceased.is_empty() or not deceased.alive:
		return
	deceased.alive = false
	deceased["death_day"] = day()
	deceased.order = {}
	var hid := int(deceased.household_id)
	var partner_id := int(deceased.get("partner_id", 0))
	if partner_id > 0:
		var partner := person_by_id(partner_id)
		if not partner.is_empty():
			partner.partner_id = 0
	var replacement_guardian := 0
	for p in residents:
		if p.alive and int(p.household_id) == hid and int(p.age) >= 18:
			replacement_guardian = int(p.id)
			break
	if replacement_guardian == 0:
		for p in residents:
			if p.alive and int(p.age) >= 18:
				replacement_guardian = int(p.id)
				break
	for p in residents:
		if p.alive and int(p.guardian_id) == person_id:
			p.guardian_id = replacement_guardian
	var house := house_by_id(hid)
	if not house.is_empty():
		var house_alive := 0
		for p in residents:
			if p.alive and int(p.household_id) == hid:
				house_alive += 1
		if house_alive == 0 and int(house.get("coins", 0)) > 0:
			var heirs: Array[Dictionary] = []
			for p in residents:
				if p.alive and (int(p.guardian_id) == person_id or int(p.id) == partner_id):
					var heir_house := house_by_id(int(p.household_id))
					if not heir_house.is_empty() and not (heir_house in heirs):
						heirs.append(heir_house)
			var estate := int(house.coins)
			house.coins = 0
			if heirs.is_empty():
				economy.treasury += estate
			else:
				@warning_ignore("integer_division")
				var share := estate / heirs.size()
				var remainder := estate % heirs.size()
				for h in heirs:
					h.coins = int(h.get("coins", 0)) + share
				economy.treasury += remainder
	_record_event("chronicle.memorial", {"name": deceased.name, "age": deceased.age})


func _spawn_child(house: Dictionary, parent: Dictionary) -> void:
	var child_id := next_person_id
	next_person_id += 1
	var names := ["Luan", "Nora", "Davi", "Taina", "Bela", "Rui", "Sol", "Cora"]
	var cname: String = names[child_id % names.size()]
	var sibs: Array[int] = []
	for p in residents:
		if p.alive and int(p.household_id) == int(house.id) and int(p.age) < 18:
			sibs.append(int(p.id))
			(p.siblings as Array[int]).append(child_id)
	residents.append({
		"id": child_id,
		"name": cname,
		"age": 0,
		"pronoun": int(child_id % 3) + 1,
		"outfit": int(child_id % 4),
		"vocation": 0,
		"first_trait": Household.Trait.CURIOUS,
		"second_trait": 0,
		"household_id": int(house.id),
		"guardian_id": int(parent.id),
		"relationship": Household.Relationship.BIRTH,
		"partner_id": 0,
		"siblings": sibs,
		"favorite": false,
		"food": 90,
		"water": 90,
		"rest": 90,
		"health": 100,
		"mood": 80,
		"craft_xp": 0,
		"sick_days": 0,
		"cell": house.cell,
		"home_cell": house.cell,
		"order": {},
		"alive": true,
		"last_action": "action.playing",
	})


func _record_event(key: String, params: Dictionary) -> void:
	events.append({
		"id": next_event_id,
		"day": day(),
		"turn": turn_of_day(),
		"key": key,
		"params": params,
	})
	next_event_id += 1
	while events.size() > MAX_EVENTS:
		events.pop_front()


func _point(raw: Variant) -> Vector2i:
	if raw is Vector2i:
		return raw
	if raw is Array and raw.size() == 2:
		return Vector2i(int(raw[0]), int(raw[1]))
	return Draft.NO_CELL


func snapshot() -> Dictionary:
	var serialized_houses: Array[Dictionary] = []
	for h in houses:
		var copy := h.duplicate(true)
		copy["cell"] = [h.cell.x, h.cell.y]
		serialized_houses.append(copy)
	var serialized_residents: Array[Dictionary] = []
	for r in residents:
		var copy := r.duplicate(true)
		copy["cell"] = [r.cell.x, r.cell.y]
		copy["home_cell"] = [r.home_cell.x, r.home_cell.y]
		serialized_residents.append(copy)
	return {
		"format": FORMAT_VERSION,
		"generator": Terrain.GENERATOR_VERSION,
		"seed": terrain.seed_value,
		"rng_state": [_rng.state & 0xFFFFFFFF, (_rng.state >> 32) & 0xFFFFFFFF],
		"completed_turns": completed_turns,
		"settlement": [settlement.x, settlement.y],
		"tiles": Marshalls.raw_to_base64(terrain.tiles),
		"elevation": Marshalls.raw_to_base64(terrain.elevation),
		"biomes": Marshalls.raw_to_base64(biomes),
		"moisture": Marshalls.raw_to_base64(moisture),
		"fertile_days": Marshalls.raw_to_base64(fertile_days),
		"sun_days": Marshalls.raw_to_base64(sun_days),
		"drought_days": Marshalls.raw_to_base64(drought_days),
		"flood_days": Marshalls.raw_to_base64(flood_days),
		"fire_days": Marshalls.raw_to_base64(fire_days),
		"frost_days": Marshalls.raw_to_base64(frost_days),
		"ore_cells": Marshalls.raw_to_base64(ore_cells),
		"fauna": Marshalls.raw_to_base64(fauna),
		"houses": serialized_houses,
		"residents": serialized_residents,
		"events": events.duplicate(true),
		"economy": economy.snapshot(),
		"gov": gov.snapshot(),
		"diplomacy": diplomacy.snapshot(),
		"next_house_id": next_house_id,
		"next_person_id": next_person_id,
		"next_event_id": next_event_id,
		"commands": _commands.duplicate(true),
		"command_order": _command_order.duplicate(),
	}


static func restore(data: Variant) -> LivingWorld:
	if not data is Dictionary or data.get("format") != FORMAT_VERSION:
		return null
	if data.get("generator") != Terrain.GENERATOR_VERSION:
		return null
	var seed_number := _whole(data.get("seed"), 0, Draft.MAX_SEED)
	var turns := _whole(data.get("completed_turns"), 0, 10000000)
	if seed_number < 0 or turns < 0:
		return null
	if not data.get("settlement") is Array or data.settlement.size() != 2:
		return null
	var sx := _whole(data.settlement[0], -1, Terrain.SIZE - 1)
	var sy := _whole(data.settlement[1], -1, Terrain.SIZE - 1)
	if sx < -1 or sy < -1 or (sx < 0) != (sy < 0):
		return null
	var expected := Terrain.SIZE * Terrain.SIZE
	var arrays: Dictionary = {}
	for field: String in ["tiles", "elevation", "biomes", "moisture", "fertile_days", "sun_days", "drought_days", "flood_days", "fire_days"]:
		var encoded: Variant = data.get(field)
		if not encoded is String:
			return null
		var raw := Marshalls.base64_to_raw(encoded)
		if raw.size() != expected:
			return null
		arrays[field] = raw

	var world := LivingWorld.new()
	world.terrain.seed_value = seed_number
	world.terrain.tiles = arrays["tiles"]
	world.terrain.elevation = arrays["elevation"]
	world.biomes = arrays["biomes"]
	world.moisture = arrays["moisture"]
	world.fertile_days = arrays["fertile_days"]
	world.sun_days = arrays["sun_days"]
	world.drought_days = arrays["drought_days"]
	world.flood_days = arrays["flood_days"]
	world.fire_days = arrays["fire_days"]
	for opt_field: String in ["frost_days", "ore_cells", "fauna"]:
		if data.get(opt_field) is String:
			var opt_raw := Marshalls.base64_to_raw(data.get(opt_field))
			if opt_raw.size() == expected:
				world.set(opt_field, opt_raw)
	for wi in range(expected):
		if world.fire_days[wi] + world.fertile_days[wi] + world.sun_days[wi] + world.drought_days[wi] + world.flood_days[wi] + world.frost_days[wi] > 0:
			world._mark_weather(wi)
	world.settlement = Vector2i(sx, sy)
	world.completed_turns = turns
	world._rng.seed = seed_number
	if data.get("rng_state") is Array and data.rng_state.size() == 2:
		world._rng.state = (int(data.rng_state[0]) & 0xFFFFFFFF) | ((int(data.rng_state[1]) & 0xFFFFFFFF) << 32)
	world.next_house_id = maxi(1, int(data.get("next_house_id", 1)))
	world.next_person_id = maxi(1, int(data.get("next_person_id", 1)))
	world.next_event_id = maxi(1, int(data.get("next_event_id", 1)))
	if data.get("houses") is Array:
		for h: Variant in data.houses:
			if not h is Dictionary or not h.get("cell") is Array or h.cell.size() != 2:
				return null
			var copy := (h as Dictionary).duplicate(true)
			for k: String in ["id", "level", "capacity", "coins", "emigration_streak"]:
				if copy.has(k):
					copy[k] = int(copy[k])
			copy["cell"] = Vector2i(int(h.cell[0]), int(h.cell[1]))
			world.houses.append(copy)
	if data.get("residents") is Array:
		for r: Variant in data.residents:
			if not r is Dictionary or not r.get("cell") is Array or not r.get("home_cell") is Array:
				return null
			var copy := (r as Dictionary).duplicate(true)
			for k: String in ["id", "age", "pronoun", "outfit", "vocation", "first_trait", "second_trait",
					"household_id", "guardian_id", "relationship", "partner_id", "food", "water",
					"rest", "health", "mood", "craft_xp", "sick_days"]:
				if copy.has(k):
					copy[k] = int(copy[k])
			copy["cell"] = Vector2i(int(r.cell[0]), int(r.cell[1]))
			copy["home_cell"] = Vector2i(int(r.home_cell[0]), int(r.home_cell[1]))
			var sibs: Array[int] = []
			for s: Variant in copy.get("siblings", []):
				sibs.append(int(s))
			copy["siblings"] = sibs
			if copy.get("order") is Dictionary and not (copy.order as Dictionary).is_empty():
				var ord_copy := (copy.order as Dictionary).duplicate(true)
				if ord_copy.has("turns_left"):
					ord_copy["turns_left"] = int(ord_copy["turns_left"])
				if ord_copy.get("target") is Array:
					ord_copy["target"] = [int(ord_copy.target[0]), int(ord_copy.target[1])]
				copy["order"] = ord_copy
			world.residents.append(copy)
	if data.get("events") is Array:
		for ev: Variant in data.events:
			if ev is Dictionary:
				var ev_copy := (ev as Dictionary).duplicate(true)
				for k: String in ["id", "day", "turn"]:
					if ev_copy.has(k):
						ev_copy[k] = int(ev_copy[k])
				if ev_copy.get("params") is Dictionary:
					var p_copy := (ev_copy.params as Dictionary).duplicate(true)
					for pk: Variant in p_copy.keys():
						if p_copy[pk] is float:
							p_copy[pk] = int(p_copy[pk])
					ev_copy["params"] = p_copy
				world.events.append(ev_copy)
	if data.has("economy"):
		var restored_econ := Economy.restore(data.get("economy"))
		if restored_econ == null:
			return null
		world.economy = restored_econ
	if data.has("gov"):
		var restored_gov := Government.restore(data.get("gov"))
		if restored_gov == null:
			return null
		world.gov = restored_gov
	if data.has("diplomacy"):
		var restored_dip := Diplomacy.restore(data.get("diplomacy"))
		if restored_dip == null:
			return null
		world.diplomacy = restored_dip
	if data.get("commands") is Dictionary:
		for key: Variant in (data.commands as Dictionary):
			world._commands[int(key)] = str((data.commands as Dictionary)[key])
	if data.get("command_order") is Array:
		for cid: Variant in data.command_order:
			world._command_order.append(int(cid))
	return world


static func _whole(value: Variant, low: int, high: int) -> int:
	if value is int and value >= low and value <= high:
		return value
	if value is float and is_finite(value) and value == floorf(value) and value >= low and value <= high:
		return int(value)
	return low - 1


func summary_vitals() -> Dictionary:
	var pop := 0
	for p in residents:
		if p.alive:
			pop += 1
	return {
		"pop": pop,
		"food": economy.food,
		"wood": economy.wood,
		"stone": economy.stone,
		"coins": economy.treasury,
		"trust": gov.trust,
		"era": economy.era,
	}


func active_goal() -> Dictionary:
	if economy.era < 2:
		return {"key": "goal.reach_era2", "progress": economy.structures.size(), "target": 2}
	if economy.era < 3:
		return {"key": "goal.build_market", "progress": 1 if economy.has_structure("market") else 0, "target": 1}
	if economy.era < 4:
		return {"key": "goal.reach_era4", "progress": economy.era, "target": 4}
	if economy.treasury < 120:
		return {"key": "goal.treasury_goal", "progress": economy.treasury, "target": 120}
	return {"key": "goal.reach_era6", "progress": economy.era, "target": 6}


func genealogy_for(person_id: int) -> Dictionary:
	var subject := person_by_id(person_id)
	if subject.is_empty():
		return {}
	var hid := int(subject.household_id)
	var guardian := person_by_id(int(subject.get("guardian_id", 0)))
	var partner := person_by_id(int(subject.get("partner_id", 0)))
	var siblings: Array[Dictionary] = []
	for sid_v: Variant in subject.get("siblings", []):
		var sib := person_by_id(int(sid_v))
		if not sib.is_empty():
			siblings.append(sib)
	var children: Array[Dictionary] = []
	var memorials: Array[Dictionary] = []
	for r in residents:
		var rid := int(r.id)
		if rid == person_id:
			continue
		if int(r.get("guardian_id", 0)) == person_id:
			children.append(r)
		if not r.alive and int(r.household_id) == hid:
			memorials.append(r)
	return {
		"subject": subject,
		"house": house_by_id(hid),
		"guardian": guardian,
		"partner": partner,
		"siblings": siblings,
		"children": children,
		"memorials": memorials,
	}
