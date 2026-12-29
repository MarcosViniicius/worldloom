class_name CityEconomy
extends RefCounted

const Terrain = preload("res://sim/world/valley_terrain.gd")
const Draft = preload("res://sim/world/valley_draft.gd")

const FORMAT_VERSION := 1

const CATALOG := {
	"garden": {"era": 1, "wood": 2, "stone": 0, "coins": 0, "work": 2, "maint": 0},
	"well": {"era": 1, "wood": 2, "stone": 2, "coins": 0, "work": 2, "maint": 0},
	"woodcamp": {"era": 1, "wood": 1, "stone": 0, "coins": 0, "work": 1, "maint": 0},
	"quarry": {"era": 1, "wood": 3, "stone": 0, "coins": 0, "work": 3, "maint": 0},
	"granary": {"era": 2, "wood": 6, "stone": 2, "coins": 0, "work": 4, "maint": 0},
	"workshop": {"era": 2, "wood": 4, "stone": 2, "coins": 0, "work": 3, "maint": 0},
	"market": {"era": 3, "wood": 8, "stone": 4, "coins": 0, "work": 6, "maint": 1},
	"school": {"era": 3, "wood": 6, "stone": 4, "coins": 0, "work": 5, "maint": 1},
	"forge": {"era": 4, "wood": 6, "stone": 6, "coins": 0, "work": 6, "maint": 1},
	"clinic": {"era": 4, "wood": 6, "stone": 6, "coins": 10, "work": 6, "maint": 2},
	"customs": {"era": 5, "wood": 8, "stone": 4, "coins": 25, "work": 6, "maint": 2},
	"academy": {"era": 5, "wood": 4, "stone": 4, "coins": 20, "work": 5, "maint": 2},
	"library": {"era": 5, "wood": 8, "stone": 8, "coins": 30, "work": 8, "maint": 2},
	"floodgate": {"era": 6, "wood": 0, "stone": 20, "coins": 120, "work": 10, "maint": 3},
	"lighthouse": {"era": 6, "wood": 0, "stone": 24, "coins": 120, "work": 10, "maint": 3},
	"river_academy": {"era": 6, "wood": 12, "stone": 20, "coins": 150, "work": 12, "maint": 3},
	"monumental_bridge": {"era": 6, "wood": 16, "stone": 26, "coins": 160, "work": 12, "maint": 3},
}

var era := 1
var wood := 24
var stone := 12
var food := 36
var tools := 0
var metal := 0
var comfort_goods := 0
var treasury := 20
var coins_emitted := 20
var custody_coins := 0
var maintenance_spent := 0
var auto_manage := false
var branch_marks := {"water": 0, "ports": 0, "metal": 0, "trade": 0, "wisdom": 0, "order": 0}
var structures: Array[Dictionary] = []
var build_queue: Array[Dictionary] = []
var next_structure_id := 1
var next_build_id := 1


func has_structure(kind: String) -> bool:
	for s in structures:
		if s.kind == kind:
			return true
	return false


func count_structure(kind: String) -> int:
	var count := 0
	for s in structures:
		if s.kind == kind:
			count += 1
	return count


func cell_occupied(cell: Vector2i) -> bool:
	for s in structures:
		if s.cell == cell:
			return true
	for b in build_queue:
		if b.cell == cell:
			return true
	return false


func queue_build(kind: String, cell: Vector2i, terrain: Terrain, settlement: Vector2i, priority: int = 1) -> int:
	if not CATALOG.has(kind):
		return 0
	var spec: Dictionary = CATALOG[kind]
	if era < int(spec.era):
		return 0
	if not terrain.contains(cell) or terrain.tile_at(cell) == Terrain.Tile.WATER or cell == settlement:
		return 0
	if cell_occupied(cell):
		return 0
	var req_wood := int(spec.wood)
	var req_stone := int(spec.stone)
	var req_coins := int(spec.coins)
	if wood < req_wood or stone < req_stone or treasury < req_coins:
		return 0
	wood -= req_wood
	stone -= req_stone
	treasury -= req_coins
	custody_coins += req_coins
	var bid := next_build_id
	next_build_id += 1
	build_queue.append({
		"id": bid,
		"kind": kind,
		"cell": cell,
		"priority": clampi(priority, 1, 3),
		"progress": 0,
		"work_needed": int(spec.work),
		"reserved_wood": req_wood,
		"reserved_stone": req_stone,
		"reserved_coins": req_coins,
		"status_key": "build.queued",
	})
	_sort_queue()
	return bid


func cancel_build(build_id: int) -> bool:
	for index in range(build_queue.size()):
		var item := build_queue[index]
		if int(item.id) == build_id:
			var total_work := maxi(1, int(item.work_needed))
			var remaining := maxi(0, total_work - int(item.progress))
			@warning_ignore("integer_division")
			var refund_wood := (int(item.reserved_wood) * remaining) / total_work
			@warning_ignore("integer_division")
			var refund_stone := (int(item.reserved_stone) * remaining) / total_work
			@warning_ignore("integer_division")
			var refund_coins := (int(item.reserved_coins) * remaining) / total_work
			var spent_coins := int(item.reserved_coins) - refund_coins
			wood += refund_wood
			stone += refund_stone
			treasury += refund_coins
			custody_coins -= int(item.reserved_coins)
			maintenance_spent += spent_coins
			build_queue.remove_at(index)
			return true
	return false


func demolish_structure(struct_id: int) -> bool:
	for index in range(structures.size()):
		var item := structures[index]
		if int(item.id) == struct_id:
			@warning_ignore("integer_division")
			wood += int(item.cost_wood) / 4
			@warning_ignore("integer_division")
			stone += int(item.cost_stone) / 4
			structures.remove_at(index)
			return true
	return false


func advance_builds(terrain: Terrain, settlement: Vector2i, worker_power: int) -> Array[Dictionary]:
	var completed: Array[Dictionary] = []
	if build_queue.is_empty():
		return completed
	var budget := maxi(1, worker_power) + (1 if branch_level("metal") >= 1 else 0)
	var index := 0
	while index < build_queue.size() and budget > 0:
		var item := build_queue[index]
		if settlement != Draft.NO_CELL and not terrain.reachable(settlement, item.cell):
			item.status_key = "build.no_route"
			index += 1
			continue
		var need := int(item.work_needed) - int(item.progress)
		var step := mini(need, budget)
		item.progress = int(item.progress) + step
		budget -= step
		item.status_key = "build.in_progress"
		if int(item.progress) >= int(item.work_needed):
			var spec: Dictionary = CATALOG[item.kind]
			var built := {
				"id": next_structure_id,
				"kind": item.kind,
				"cell": item.cell,
				"era": int(spec.era),
				"cost_wood": int(item.reserved_wood),
				"cost_stone": int(item.reserved_stone),
			}
			next_structure_id += 1
			custody_coins -= int(item.reserved_coins)
			maintenance_spent += int(item.reserved_coins)
			structures.append(built)
			completed.append(built)
			build_queue.remove_at(index)
		else:
			index += 1
	return completed


func maybe_auto_queue(terrain: Terrain, settlement: Vector2i) -> int:
	if not auto_manage or not build_queue.is_empty() or settlement == Draft.NO_CELL:
		return 0
	var plan := ["garden", "well", "woodcamp", "quarry", "workshop", "granary", "market", "school", "forge", "clinic", "customs", "academy", "library", "floodgate", "lighthouse", "river_academy", "monumental_bridge"]
	for kind: String in plan:
		var spec: Dictionary = CATALOG[kind]
		if era < int(spec.era):
			continue
		if count_structure(kind) >= (2 if kind == "garden" else 1):
			continue
		if wood < int(spec.wood) or stone < int(spec.stone) or treasury < int(spec.coins):
			continue
		var spot := _find_build_spot(terrain, settlement)
		if spot != Draft.NO_CELL:
			return queue_build(kind, spot, terrain, settlement, 1)
	return 0


func evaluate_era(houses: Array[Dictionary], masters: int = 0) -> int:
	var previous := era
	if era == 1 and (structures.size() >= 2 or (wood >= 20 and stone >= 10 and not houses.is_empty())):
		era = 2
	if era == 2 and (has_structure("market") or (structures.size() >= 3 and has_structure("workshop"))):
		era = 3
	var has_lv2 := false
	for h in houses:
		if int(h.get("level", 1)) >= 2:
			has_lv2 = true
			break
	if era == 3 and (has_structure("forge") or has_structure("clinic") or (has_structure("market") and has_lv2)):
		era = 4
	if era == 4 and (has_structure("forge") or has_structure("clinic")) and (has_structure("school") or masters >= 1):
		era = 5
	if era == 5 and (has_structure("library") or has_structure("customs")) and (treasury >= 60 or masters >= 2):
		era = 6
	return era if era > previous else 0


func branch_level(branch: String) -> int:
	var marks := int(branch_marks.get(branch, 0))
	return 2 if marks >= 5 else (1 if marks >= 2 else 0)


func record_seasonal_branches(peaceful: bool, masters: int = 0) -> Array[String]:
	var unlocked: Array[String] = []
	var checks := {
		"water": has_structure("well") or has_structure("garden") or has_structure("floodgate"),
		"ports": has_structure("customs") or has_structure("lighthouse") or has_structure("monumental_bridge"),
		"metal": has_structure("workshop") or has_structure("quarry") or has_structure("forge"),
		"trade": has_structure("market") and treasury > 0,
		"wisdom": has_structure("school") or has_structure("clinic") or has_structure("academy") or has_structure("library") or masters >= 1,
		"order": peaceful and (era >= 2 or has_structure("granary")),
	}
	for branch: String in checks.keys():
		if not bool(checks[branch]):
			continue
		var before := branch_level(branch)
		branch_marks[branch] = mini(10, int(branch_marks.get(branch, 0)) + 1)
		if branch_level(branch) > before:
			unlocked.append(branch)
	return unlocked


func verify_conservation(houses: Array[Dictionary]) -> bool:
	var household_coins := 0
	for h in houses:
		household_coins += int(h.get("coins", 0))
	return coins_emitted == treasury + household_coins + custody_coins + maintenance_spent


func _find_build_spot(terrain: Terrain, settlement: Vector2i) -> Vector2i:
	for radius in range(2, 8):
		for dy in range(-radius, radius + 1):
			for dx in range(-radius, radius + 1):
				var p := settlement + Vector2i(dx, dy)
				if terrain.contains(p) and terrain.tile_at(p) != Terrain.Tile.WATER and not cell_occupied(p):
					if terrain.reachable(settlement, p):
						return p
	return Draft.NO_CELL


func _sort_queue() -> void:
	build_queue.sort_custom(func(a: Dictionary, b: Dictionary) -> bool:
		if int(a.priority) != int(b.priority):
			return int(a.priority) > int(b.priority)
		return int(a.id) < int(b.id))


func snapshot() -> Dictionary:
	var ser_structs: Array[Dictionary] = []
	for s in structures:
		var copy := s.duplicate(true)
		copy["cell"] = [s.cell.x, s.cell.y]
		ser_structs.append(copy)
	var ser_queue: Array[Dictionary] = []
	for b in build_queue:
		var copy := b.duplicate(true)
		copy["cell"] = [b.cell.x, b.cell.y]
		ser_queue.append(copy)
	return {
		"format": FORMAT_VERSION,
		"era": era,
		"wood": wood,
		"stone": stone,
		"food": food,
		"tools": tools,
		"metal": metal,
		"comfort_goods": comfort_goods,
		"treasury": treasury,
		"coins_emitted": coins_emitted,
		"custody_coins": custody_coins,
		"maintenance_spent": maintenance_spent,
		"auto_manage": auto_manage,
		"branch_marks": branch_marks.duplicate(),
		"structures": ser_structs,
		"build_queue": ser_queue,
		"next_structure_id": next_structure_id,
		"next_build_id": next_build_id,
	}


static func restore(data: Variant) -> CityEconomy:
	if not data is Dictionary or data.get("format") != FORMAT_VERSION:
		return null
	var econ := CityEconomy.new()
	econ.era = clampi(int(data.get("era", 1)), 1, 6)
	econ.wood = maxi(0, int(data.get("wood", 24)))
	econ.stone = maxi(0, int(data.get("stone", 12)))
	econ.food = maxi(0, int(data.get("food", 36)))
	econ.tools = maxi(0, int(data.get("tools", 0)))
	econ.metal = maxi(0, int(data.get("metal", 0)))
	econ.comfort_goods = maxi(0, int(data.get("comfort_goods", 0)))
	econ.treasury = maxi(0, int(data.get("treasury", 20)))
	econ.coins_emitted = maxi(0, int(data.get("coins_emitted", 20)))
	econ.custody_coins = maxi(0, int(data.get("custody_coins", 0)))
	econ.maintenance_spent = maxi(0, int(data.get("maintenance_spent", 0)))
	econ.auto_manage = bool(data.get("auto_manage", false))
	if data.get("branch_marks") is Dictionary:
		for bk: String in econ.branch_marks.keys():
			econ.branch_marks[bk] = clampi(int(data.branch_marks.get(bk, 0)), 0, 10)
	econ.next_structure_id = maxi(1, int(data.get("next_structure_id", 1)))
	econ.next_build_id = maxi(1, int(data.get("next_build_id", 1)))
	if data.get("structures") is Array:
		for s: Variant in data.structures:
			if not s is Dictionary or not s.get("cell") is Array or s.cell.size() != 2:
				return null
			var copy := (s as Dictionary).duplicate(true)
			for k: String in ["id", "era", "cost_wood", "cost_stone"]:
				if copy.has(k):
					copy[k] = int(copy[k])
			copy["cell"] = Vector2i(int(s.cell[0]), int(s.cell[1]))
			econ.structures.append(copy)
	if data.get("build_queue") is Array:
		for b: Variant in data.build_queue:
			if not b is Dictionary or not b.get("cell") is Array or b.cell.size() != 2:
				return null
			var copy := (b as Dictionary).duplicate(true)
			for k: String in ["id", "priority", "progress", "work_needed", "reserved_wood", "reserved_stone", "reserved_coins"]:
				if copy.has(k):
					copy[k] = int(copy[k])
			copy["cell"] = Vector2i(int(b.cell[0]), int(b.cell[1]))
			econ.build_queue.append(copy)
	return econ
