class_name ValleyDraft
extends RefCounted

const Terrain = preload("res://sim/world/valley_terrain.gd")
const Household = preload("res://sim/people/founding_household.gd")
const NO_CELL := Vector2i(-1, -1)
const BRUSH_RADII := [0, 1, 3, 5, 9]
const MAX_SEED := 2147483647
const MAX_HEIGHT := 2

var terrain: Terrain
var settlement := NO_CELL
var founding_household: Array[Dictionary] = []
var _previous_cells: Dictionary[Vector2i, Vector2i] = {}
var _previous_settlement := NO_CELL
var _has_undo := false


func _init(seed_number: int = Terrain.F01_SEED, geo_format: int = Terrain.GeoFormat.VALLEY) -> void:
	terrain = Terrain.generate(seed_number, geo_format)


func brush_cells(center: Vector2i, radius: int) -> Array[Vector2i]:
	var cells: Array[Vector2i] = []
	if not terrain.contains(center) or radius not in BRUSH_RADII:
		return cells
	for y in range(center.y - radius, center.y + radius + 1):
		for x in range(center.x - radius, center.x + radius + 1):
			var point := Vector2i(x, y)
			var offset := point - center
			if terrain.contains(point) and offset.length_squared() <= radius * radius:
				cells.append(point)
	return cells


func paint(center: Vector2i, radius: int, tile: int) -> bool:
	if tile not in [Terrain.Tile.LAND, Terrain.Tile.WATER, Terrain.Tile.WOODLAND]:
		return false
	var cells := brush_cells(center, radius)
	if not _prepare_edit(cells):
		return false
	for cell in cells:
		var index := cell.y * Terrain.SIZE + cell.x
		terrain.tiles[index] = tile
		terrain.elevation[index] = 0 if tile == Terrain.Tile.WATER else maxi(1, int(terrain.elevation[index]))
	return true


func reshape(center: Vector2i, radius: int, delta: int) -> bool:
	if delta not in [-1, 0, 1]:
		return false
	var cells := brush_cells(center, radius)
	if not _prepare_edit(cells):
		return false
	var level := terrain.elevation[center.y * Terrain.SIZE + center.x]
	for cell in cells:
		var index := cell.y * Terrain.SIZE + cell.x
		var height := level if delta == 0 else clampi(int(terrain.elevation[index]) + delta, 0, MAX_HEIGHT)
		terrain.elevation[index] = height
		if height == 0:
			terrain.tiles[index] = Terrain.Tile.WATER
		elif terrain.tiles[index] == Terrain.Tile.WATER:
			terrain.tiles[index] = Terrain.Tile.LAND
	return true


func blocked_brush_cells(cells: Array[Vector2i]) -> Array[Vector2i]:
	var blocked: Array[Vector2i] = []
	for cell in cells:
		if terrain.tile_at(cell) in [Terrain.Tile.BRIDGE, Terrain.Tile.ROAD] or _is_settlement_lot(cell):
			blocked.append(cell)
	return blocked


func _prepare_edit(cells: Array[Vector2i]) -> bool:
	if cells.is_empty() or not blocked_brush_cells(cells).is_empty():
		return false
	_previous_cells.clear()
	_previous_settlement = settlement
	for cell in cells:
		var index := cell.y * Terrain.SIZE + cell.x
		_previous_cells[cell] = Vector2i(terrain.tiles[index], terrain.elevation[index])
	_has_undo = true
	return true


func can_found(center: Vector2i) -> bool:
	if settlement != NO_CELL or not terrain.contains(center):
		return false
	if terrain.tile_at(center) != Terrain.Tile.LAND:
		return false
	var base_height := terrain.elevation[center.y * Terrain.SIZE + center.x]
	for y in range(center.y - 1, center.y + 2):
		for x in range(center.x - 1, center.x + 2):
			var point := Vector2i(x, y)
			if terrain.tile_at(point) != Terrain.Tile.LAND:
				return false
			if absi(int(terrain.elevation[y * Terrain.SIZE + x]) - base_height) > 1:
				return false
	for y in range(center.y - 12, center.y + 13):
		for x in range(center.x - 12, center.x + 13):
			var point := Vector2i(x, y)
			if terrain.contains(point) and (point - center).length() <= 12.0 and terrain.tile_at(point) == Terrain.Tile.WATER:
				return true
	return false


func found(center: Vector2i) -> bool:
	if not can_found(center):
		return false
	_previous_cells.clear()
	_previous_settlement = settlement
	settlement = center
	_has_undo = true
	return true


func undo() -> bool:
	if not _has_undo or (_previous_settlement == NO_CELL and not founding_household.is_empty()):
		return false
	for cell in _previous_cells:
		var index := cell.y * Terrain.SIZE + cell.x
		terrain.tiles[index] = _previous_cells[cell].x
		terrain.elevation[index] = _previous_cells[cell].y
	settlement = _previous_settlement
	_previous_cells.clear()
	_has_undo = false
	return true


func set_household(members: Array) -> bool:
	if settlement == NO_CELL or members.is_empty():
		return false
	var checked: Variant = Household.validate(members)
	if checked == null:
		return false
	founding_household = checked
	return true


func snapshot() -> Dictionary:
	return {"format": 1, "generator": Terrain.GENERATOR_VERSION, "seed": terrain.seed_value,
		"geo_format": terrain.geo_format,
		"tiles": Marshalls.raw_to_base64(terrain.tiles), "elevation": Marshalls.raw_to_base64(terrain.elevation),
		"settlement": [settlement.x, settlement.y], "household": founding_household.duplicate(true)}


static func restore(data: Variant) -> ValleyDraft:
	if not data is Dictionary or data.get("format") != 1 or data.get("generator") != Terrain.GENERATOR_VERSION:
		return null
	var seed_number := _whole(data.get("seed"), 0, MAX_SEED)
	if seed_number < 0 or not data.get("settlement") is Array or data.settlement.size() != 2:
		return null
	var x := _whole(data.settlement[0], -1, Terrain.SIZE - 1)
	var y := _whole(data.settlement[1], -1, Terrain.SIZE - 1)
	if x < -1 or y < -1 or (x < 0) != (y < 0):
		return null
	var tile_pattern: Variant = data.get("tiles")
	var height_pattern: Variant = data.get("elevation")
	var expected := Terrain.SIZE * Terrain.SIZE
	var encoding_size := int(ceilf(expected / 3.0)) * 4
	if not tile_pattern is String or not height_pattern is String:
		return null
	if tile_pattern.length() != encoding_size or height_pattern.length() != encoding_size:
		return null
	var tiles := Marshalls.base64_to_raw(tile_pattern)
	var elevation := Marshalls.base64_to_raw(height_pattern)
	if tiles.size() != expected or elevation.size() != expected:
		return null
	for index in range(expected):
		if tiles[index] not in [Terrain.Tile.LAND, Terrain.Tile.WATER, Terrain.Tile.WOODLAND] or elevation[index] > 2:
			return null
		if (tiles[index] == Terrain.Tile.WATER) != (elevation[index] == 0):
			return null
	var geo_format := _whole(data.get("geo_format", 0), 0, Terrain.GeoFormat.DELTA)
	if geo_format < 0:
		return null
	var draft := ValleyDraft.new(seed_number, geo_format)
	draft.terrain.tiles = tiles
	draft.terrain.elevation = elevation
	if x >= 0:
		for yy in range(y - 1, y + 2):
			for xx in range(x - 1, x + 2):
				if draft.terrain.tile_at(Vector2i(xx, yy)) != Terrain.Tile.LAND:
					return null
		draft.settlement = Vector2i(x, y)
	var household: Variant = Household.validate(data.get("household", []))
	if household == null or (x < 0 and not household.is_empty()):
		return null
	draft.founding_household = household
	return draft


static func _whole(value: Variant, low: int, high: int) -> int:
	if value is int and value >= low and value <= high:
		return value
	if value is float and is_finite(value) and value == floorf(value) and value >= low and value <= high:
		return int(value)
	return low - 1


func _is_settlement_lot(point: Vector2i) -> bool:
	return settlement != NO_CELL and absi(point.x - settlement.x) <= 1 and absi(point.y - settlement.y) <= 1
