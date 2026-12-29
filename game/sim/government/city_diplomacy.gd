class_name CityDiplomacy
extends RefCounted

const Economy = preload("res://sim/cities/city_economy.gd")

const FORMAT_VERSION := 1

var permanent_peace := true
var cities: Array[Dictionary] = []
var trade_routes: Array[Dictionary] = []
var next_city_id := 1
var next_route_id := 1


func city_by_id(id: int) -> Dictionary:
	for c in cities:
		if int(c.id) == id:
			return c
	return {}


func add_neighbor_city(city_name: String, cell: Vector2i, initial_relation: int = 15) -> int:
	var cid := next_city_id
	next_city_id += 1
	cities.append({
		"id": cid,
		"name": city_name,
		"cell": cell,
		"relation": clampi(initial_relation, -100, 100),
		"alliance": false,
		"embargo": false,
		"blockade": false,
		"dispute_active": false,
		"dispute_days": 0,
		"border_cell": cell,
		"border_owner": 0,
	})
	return cid


func start_trade_route(city_id: int, custody: int, economy: Economy) -> int:
	var city := city_by_id(city_id)
	if city.is_empty() or custody <= 0 or economy.treasury < custody:
		return 0
	if bool(city.embargo) or bool(city.blockade) or bool(city.dispute_active):
		return 0
	economy.treasury -= custody
	economy.custody_coins += custody
	var rid := next_route_id
	next_route_id += 1
	trade_routes.append({
		"id": rid,
		"city_id": city_id,
		"custody_coins": custody,
		"turns_left": 8,
	})
	return rid


func break_trade_route(route_id: int, economy: Economy) -> bool:
	for idx in range(trade_routes.size()):
		var r := trade_routes[idx]
		if int(r.id) == route_id:
			var coins := int(r.custody_coins)
			economy.custody_coins -= coins
			economy.treasury += coins
			trade_routes.remove_at(idx)
			var city := city_by_id(int(r.city_id))
			if not city.is_empty():
				city.relation = clampi(int(city.relation) - 15, -100, 100)
			return true
	return false


func tick_routes(economy: Economy) -> Array[Dictionary]:
	var completed: Array[Dictionary] = []
	var idx := trade_routes.size() - 1
	while idx >= 0:
		var r := trade_routes[idx]
		var city := city_by_id(int(r.city_id))
		if not city.is_empty() and (bool(city.blockade) or bool(city.embargo)):
			idx -= 1
			continue
		r.turns_left = int(r.turns_left) - 1
		if int(r.turns_left) <= 0:
			var coins := int(r.custody_coins)
			economy.custody_coins -= coins
			economy.treasury += coins
			economy.wood += 8
			if not city.is_empty():
				city.relation = clampi(int(city.relation) + 5, -100, 100)
			completed.append(r)
			trade_routes.remove_at(idx)
		idx -= 1
	return completed


func form_alliance_or_marriage(city_id: int) -> bool:
	var city := city_by_id(city_id)
	if city.is_empty() or bool(city.embargo) or bool(city.dispute_active):
		return false
	city.relation = clampi(int(city.relation) + 20, -100, 100)
	if int(city.relation) >= 35:
		city.alliance = true
	return true


func start_dispute(city_id: int, border_cell: Vector2i, economy: Economy) -> bool:
	var city := city_by_id(city_id)
	if city.is_empty() or permanent_peace:
		return false
	city.dispute_active = true
	city.blockade = true
	city.dispute_days = 0
	city.border_cell = border_cell
	city.relation = mini(int(city.relation), -50)
	var idx := trade_routes.size() - 1
	while idx >= 0:
		if int(trade_routes[idx].city_id) == city_id:
			break_trade_route(int(trade_routes[idx].id), economy)
		idx -= 1
	return true


func tick_disputes(guard_active: bool) -> Array[Dictionary]:
	var changed: Array[Dictionary] = []
	for city in cities:
		if not bool(city.dispute_active):
			continue
		if guard_active:
			city.dispute_days = maxi(0, int(city.dispute_days) - 1)
		else:
			city.dispute_days = int(city.dispute_days) + 1
			if int(city.dispute_days) >= 3 and int(city.border_owner) == 0:
				city.border_owner = int(city.id)
				changed.append(city)
	return changed


func golden_peace() -> void:
	permanent_peace = true
	for city in cities:
		city.dispute_active = false
		city.blockade = false
		city.embargo = false
		city.dispute_days = 0
		city.relation = maxi(int(city.relation), 20)


func snapshot() -> Dictionary:
	var ser_cities: Array[Dictionary] = []
	for c in cities:
		var copy := c.duplicate(true)
		copy["cell"] = [c.cell.x, c.cell.y]
		copy["border_cell"] = [c.border_cell.x, c.border_cell.y]
		ser_cities.append(copy)
	return {
		"format": FORMAT_VERSION,
		"permanent_peace": permanent_peace,
		"cities": ser_cities,
		"trade_routes": trade_routes.duplicate(true),
		"next_city_id": next_city_id,
		"next_route_id": next_route_id,
	}


static func restore(data: Variant) -> CityDiplomacy:
	if not data is Dictionary or data.get("format") != FORMAT_VERSION:
		return null
	var dip := CityDiplomacy.new()
	dip.permanent_peace = bool(data.get("permanent_peace", true))
	dip.next_city_id = maxi(1, int(data.get("next_city_id", 1)))
	dip.next_route_id = maxi(1, int(data.get("next_route_id", 1)))
	if data.get("cities") is Array:
		for c: Variant in data.cities:
			if not c is Dictionary or not c.get("cell") is Array or not c.get("border_cell") is Array:
				return null
			var copy := (c as Dictionary).duplicate(true)
			for k: String in ["id", "relation", "dispute_days", "border_owner"]:
				if copy.has(k):
					copy[k] = int(copy[k])
			copy["cell"] = Vector2i(int(c.cell[0]), int(c.cell[1]))
			copy["border_cell"] = Vector2i(int(c.border_cell[0]), int(c.border_cell[1]))
			dip.cities.append(copy)
	if data.get("trade_routes") is Array:
		for r: Variant in data.trade_routes:
			if r is Dictionary:
				var r_copy := (r as Dictionary).duplicate(true)
				for k: String in ["id", "city_id", "custody_coins", "turns_left"]:
					if r_copy.has(k):
						r_copy[k] = int(r_copy[k])
				dip.trade_routes.append(r_copy)
	return dip
