class_name ValleyTerrain
extends RefCounted

const SIZE := 64
const GENERATOR_VERSION := 1
const F01_SEED := 4106
const PLAZA := Vector2i(30, 25)
const HIGH_GARDEN := Vector2i(25, 23)
const LOW_GARDEN := Vector2i(26, 28)
const GRANARY := Vector2i(33, 25)
const WELL := Vector2i(30, 23)
const HOMES := [Vector2i(28, 25), Vector2i(28, 26), Vector2i(28, 27)]
const DIRECTIONS := [Vector2i.UP, Vector2i.LEFT, Vector2i.RIGHT, Vector2i.DOWN]

enum Tile { LAND, WATER, ROAD, BRIDGE, WOODLAND }
enum GeoFormat { VALLEY, ARCHIPELAGO, PLATEAU, DELTA }

var seed_value: int
var geo_format: int = GeoFormat.VALLEY
var tiles := PackedByteArray()
var elevation := PackedByteArray()


static func generate(seed_number: int, format_kind: int = GeoFormat.VALLEY) -> ValleyTerrain:
	var map := _blank(seed_number)
	map.geo_format = clampi(format_kind, GeoFormat.VALLEY, GeoFormat.DELTA)
	var rng := RandomNumberGenerator.new()
	rng.seed = seed_number
	match map.geo_format:
		GeoFormat.ARCHIPELAGO:
			map.tiles.fill(Tile.WATER)
			map.elevation.fill(0)
			var island_count := 4 + rng.randi_range(0, 2)
			for _i in range(island_count):
				var cx := rng.randi_range(10, SIZE - 11)
				var cy := rng.randi_range(10, SIZE - 11)
				var rad := rng.randi_range(6, 10)
				for y in range(maxi(0, cy - rad), mini(SIZE, cy + rad + 1)):
					for x in range(maxi(0, cx - rad), mini(SIZE, cx + rad + 1)):
						var dist := Vector2(x - cx, y - cy).length()
						if dist <= rad:
							var idx := y * SIZE + x
							map.tiles[idx] = Tile.LAND
							map.elevation[idx] = 2 if dist <= rad * 0.45 else 1
		GeoFormat.PLATEAU:
			map.elevation.fill(2)
			var gorge := 30
			for column in range(SIZE):
				if column % 4 == 0:
					gorge = clampi(gorge + rng.randi_range(-1, 1), 18, 45)
				map._dig_channel(column, gorge)
				for offset in range(-3, 5):
					var row := gorge + offset
					if row >= 0 and row < SIZE:
						var idx := row * SIZE + column
						if map.tiles[idx] == Tile.LAND:
							map.elevation[idx] = 1
		GeoFormat.DELTA:
			var main_c := 30
			for column in range(SIZE):
				if column % 3 == 0:
					main_c = clampi(main_c + rng.randi_range(-1, 1), 22, 40)
				if column < 22:
					map._dig_channel(column, main_c)
				else:
					@warning_ignore("integer_division")
					var spread := mini(14, (column - 20) / 2)
					map._dig_channel(column, clampi(main_c - spread, 4, SIZE - 6))
					map._dig_channel(column, clampi(main_c + spread, 4, SIZE - 6))
				for row in range(SIZE):
					var idx := row * SIZE + column
					if map.tiles[idx] == Tile.LAND:
						map.elevation[idx] = 2 if (row < 10 or row > SIZE - 11) else 1
		_:
			var center := 30
			for column in range(SIZE):
				if column % 3 == 0:
					center = clampi(center + rng.randi_range(-1, 1), 21, 42)
				map._dig_channel(column, center)
				for row in range(SIZE):
					var point := Vector2i(column, row)
					var index: int = map._index(point)
					if map.tiles[index] == Tile.LAND:
						@warning_ignore("integer_division")
						map.elevation[index] = clampi(absi(row - center) / 5, 1, 2)
	return map


static func first_flood() -> ValleyTerrain:
	var map := _blank(F01_SEED)
	for column in range(SIZE):
		@warning_ignore("integer_division")
		var bank := 30 + clampi((column - 30) / 11, -2, 2)
		map._dig_channel(column, bank)
	for y in range(24, 34):
		map._lay_path(Vector2i(31, y))
	for y in range(24, 28):
		map._lay_path(Vector2i(29, y))
	for x in range(24, 35):
		map._lay_path(Vector2i(x, 24))
	return map


static func _blank(seed_number: int) -> ValleyTerrain:
	var map := ValleyTerrain.new()
	map.seed_value = seed_number
	map.tiles.resize(SIZE * SIZE)
	map.elevation.resize(SIZE * SIZE)
	map.elevation.fill(1)
	return map


func _dig_channel(column: int, north_bank: int) -> void:
	for row in range(north_bank, north_bank + 2):
		var index := _index(Vector2i(column, row))
		tiles[index] = Tile.WATER
		elevation[index] = 0


func _lay_path(point: Vector2i) -> void:
	var index := _index(point)
	tiles[index] = Tile.BRIDGE if tiles[index] == Tile.WATER else Tile.ROAD
	elevation[index] = 1


func tile_at(point: Vector2i) -> int:
	if not contains(point):
		return Tile.WATER
	return tiles[_index(point)]


func reachable(origin: Vector2i, destination: Vector2i, closed: Array[Vector2i] = []) -> bool:
	if not contains(origin) or not contains(destination):
		return false
	if tile_at(origin) == Tile.WATER or tile_at(destination) == Tile.WATER:
		return false
	if origin in closed or destination in closed:
		return false
	var seen := PackedByteArray()
	seen.resize(SIZE * SIZE)
	var frontier: Array[Vector2i] = [origin]
	seen[_index(origin)] = 1
	var next_index := 0
	while next_index < frontier.size():
		var point := frontier[next_index]
		next_index += 1
		if point == destination:
			return true
		for offset: Vector2i in DIRECTIONS:
			var next := point + offset
			if not contains(next) or next in closed:
				continue
			var index := _index(next)
			if seen[index] or tiles[index] == Tile.WATER:
				continue
			if absi(int(elevation[index]) - int(elevation[_index(point)])) > 1:
				continue
			seen[index] = 1
			frontier.append(next)
	return false


func contains(point: Vector2i) -> bool:
	return point.x >= 0 and point.x < SIZE and point.y >= 0 and point.y < SIZE


func _index(point: Vector2i) -> int:
	return point.y * SIZE + point.x
