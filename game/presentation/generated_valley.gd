extends Node3D

const Terrain = preload("res://sim/world/valley_terrain.gd")
const Draft = preload("res://sim/world/valley_draft.gd")
const Living = preload("res://sim/world/living_world.gd")
const Villager = preload("res://presentation/villager_actor.gd")
const CELL := Vector2(24.0, 18.0) / Terrain.SIZE
const WATER := Color("#2e737d")
const FIELD := Color("#8db35f")
const HIGHLAND := Color("#b8be7f")
const WOODS := Color("#657c48")
const CLAY := Color("#a8754a")
const OUTSIDE_HEIGHT := -0.45
const BIOME_COLORS := [
	Color("#6f9954"), # VARZEA
	Color("#9eba72"), # FIELD
	Color("#5f7e49"), # WOODLAND
	Color("#7da356"), # ORCHARD
	Color("#a59985"), # ROCK
	Color("#4c745c"), # WETLAND
	Color("#78b8aa"), # COAST
	Color("#c9ad6e"), # STEPPE
]

enum Lens { NORMAL, FOOD_WATER, WEALTH_TAX, MOOD_TRUST }

var active_lens := Lens.NORMAL
var evening_lanterns := false
var reduce_motion := false
var _living_actors: Dictionary[int, Node3D] = {}
var _living_targets: Dictionary[int, Vector3] = {}
var _boats: Array[Dictionary] = []
var _selected_living_id := 0
var _terrain_node: Node3D = null
var _world_ref: Living = null


func render(draft: Draft) -> void:
	_clear_all()
	_build_landscape(draft.terrain, null)
	if draft.settlement != Draft.NO_CELL:
		var site := cell_to_world(draft.settlement, draft.terrain)
		_add_site(site)
		_add_family(site, draft.founding_household)


func render_living(world: Living) -> void:
	_world_ref = world
	_rebuild_living_geometry(world)
	_sync_living_actors(world)


func refresh_living(world: Living) -> void:
	_world_ref = world
	_rebuild_living_geometry(world)
	_sync_living_actors(world)


func sync_living(world: Living, elapsed: float) -> void:
	for person in world.residents:
		var pid := int(person.id)
		if not _living_actors.has(pid):
			continue
		var actor: Villager = _living_actors[pid]
		var target := cell_to_world(person.cell, world.terrain)
		var prev: Vector3 = _living_targets.get(pid, target)
		if prev.distance_to(target) > 0.01:
			actor.routine_start = actor.position
			actor.routine_end = target
			_living_targets[pid] = target
		actor.update_pose(elapsed)
	if not reduce_motion:
		for b in _boats:
			var node: Node3D = b.node
			if is_instance_valid(node):
				var origin: Vector3 = b.origin
				var ph: float = float(b.phase)
				node.position = origin + Vector3(sin(elapsed * 0.45 + ph) * 0.35, sin(elapsed * 1.4 + ph) * 0.018, cos(elapsed * 0.35 + ph) * 0.18)


func living_actor(person_id: int) -> Node3D:
	return _living_actors.get(person_id)


func select_living_actor(person_id: int) -> void:
	if _selected_living_id > 0 and _living_actors.has(_selected_living_id):
		_living_actors[_selected_living_id].set_selected(false)
	_selected_living_id = person_id
	if person_id > 0 and _living_actors.has(person_id):
		_living_actors[person_id].set_selected(true)


func resident_at_screen_point(camera: Camera3D, at: Vector2) -> Array[Dictionary]:
	if _world_ref == null:
		return []
	var targets: Array[Dictionary] = []
	for pid in _living_actors:
		var actor: Node3D = _living_actors[pid]
		var person := _world_ref.person_by_id(pid)
		if person.is_empty():
			continue
		var age := int(person.age)
		var height := 0.28 if age < 6 else (0.38 if age < 16 else 0.52)
		var middle := camera.unproject_position(actor.global_position + Vector3.UP * height * 0.58)
		var feet := camera.unproject_position(actor.global_position)
		var upper := camera.unproject_position(actor.global_position + Vector3.UP * height)
		var silhouette := Geometry2D.get_closest_point_to_segment(at, feet, upper)
		var target := Rect2(middle - Vector2(24, 24), Vector2(48, 48))
		if target.has_point(at) or at.distance_to(silhouette) <= 16:
			targets.append({"person": person, "distance": at.distance_to(silhouette)})
	targets.sort_custom(func(a: Dictionary, b: Dictionary) -> bool: return float(a.distance) < float(b.distance))
	var result: Array[Dictionary] = []
	for item in targets:
		if float(item.distance) > float(targets[0].distance) + 6:
			break
		result.append(item.person)
	return result


func cell_to_world(point: Vector2i, terrain: Terrain) -> Vector3:
	return _corner(point, _height(terrain, point)) + Vector3(CELL.x, 0, CELL.y) * 0.5


func world_to_cell(pos: Vector3) -> Vector2i:
	var grid := pos / Vector3(CELL.x, 1.0, CELL.y)
	var x := floori(grid.x + Terrain.SIZE / 2.0)
	var y := floori(grid.z + Terrain.SIZE / 2.0)
	return Vector2i(x, y)


func _clear_all() -> void:
	_living_actors.clear()
	_living_targets.clear()
	_boats.clear()
	_terrain_node = null
	for child in get_children():
		remove_child(child)
		child.queue_free()


func _rebuild_living_geometry(world: Living) -> void:
	_boats.clear()
	if _terrain_node != null and is_instance_valid(_terrain_node):
		remove_child(_terrain_node)
		_terrain_node.queue_free()
	_terrain_node = Node3D.new()
	add_child(_terrain_node)
	_build_landscape(world.terrain, world, _terrain_node)
	if world.settlement != Draft.NO_CELL:
		_add_site(cell_to_world(world.settlement, world.terrain), _terrain_node)
	for city in world.diplomacy.cities:
		var cpos := cell_to_world(city.cell, world.terrain)
		_add_city_banner(cpos, bool(city.get("alliance", false)), bool(city.get("dispute_active", false)), _terrain_node)
	for house in world.houses:
		var pos := cell_to_world(house.cell, world.terrain)
		_add_shelter(pos, _terrain_node, bool(house.damaged), int(house.get("level", 1)))
	for structure in world.economy.structures:
		var spos := cell_to_world(structure.cell, world.terrain)
		_add_structure(spos, str(structure.kind), _terrain_node)
	for build_item in world.economy.build_queue:
		var bpos := cell_to_world(build_item.cell, world.terrain)
		_add_scaffolding(bpos, _terrain_node)
	_spawn_living_boats(world, _terrain_node)


func _sync_living_actors(world: Living) -> void:
	var active_ids: Dictionary[int, bool] = {}
	for person in world.residents:
		if not person.alive:
			continue
		var pid := int(person.id)
		active_ids[pid] = true
		var world_pos := cell_to_world(person.cell, world.terrain)
		if not _living_actors.has(pid):
			var villager := Villager.new()
			villager.person_id = pid
			villager.profile = person
			villager.routine_start = world_pos
			villager.routine_end = world_pos + Vector3(0.02, 0.0, 0.0)
			add_child(villager)
			villager.scale = Vector3.ONE * 0.40
			_living_actors[pid] = villager
			_living_targets[pid] = world_pos
		else:
			var actor: Villager = _living_actors[pid]
			actor.profile = person
			actor.set_selected(pid == _selected_living_id)
			actor.set_favorite(bool(person.get("favorite", false)))
	for existing_id: int in _living_actors.keys():
		if not active_ids.has(existing_id):
			var node: Node3D = _living_actors[existing_id]
			remove_child(node)
			node.queue_free()
			_living_actors.erase(existing_id)
			_living_targets.erase(existing_id)


func _build_landscape(terrain: Terrain, world: Living = null, target_parent: Node3D = self) -> void:
	var landscape := SurfaceTool.new()
	landscape.begin(Mesh.PRIMITIVE_TRIANGLES)
	var trees: Array[Transform3D] = []
	var tree_tops: Array[Transform3D] = []
	var trunks: Array[Transform3D] = []
	var orchards: Array[Transform3D] = []
	var fires: Array[Transform3D] = []
	var ores: Array[Transform3D] = []
	var pollinators: Array[Transform3D] = []
	for y in range(Terrain.SIZE):
		for x in range(Terrain.SIZE):
			var position := Vector2i(x, y)
			var index := y * Terrain.SIZE + x
			var here := _height(terrain, position)
			var tile := terrain.tile_at(position)
			var a := _corner(position, here)
			var b := a + Vector3(CELL.x, 0, 0)
			var c := b + Vector3(0, 0, CELL.y)
			var d := a + Vector3(0, 0, CELL.y)
			var tint := FIELD if here < 0.5 else HIGHLAND
			if world != null:
				tint = BIOME_COLORS[clampi(int(world.biomes[index]), 0, BIOME_COLORS.size() - 1)]
				if tile == Terrain.Tile.WATER:
					var shallow := _has_land_neighbor(terrain, position)
					tint = WATER.lerp(Color("#78b8aa"), 0.52) if shallow else WATER.darkened(0.08)
				elif world.flood_days[index] > 0:
					tint = tint.lerp(Color("#4ca0a8"), 0.72)
				elif world.frost_days[index] > 0:
					tint = tint.lerp(Color("#cce8f4"), 0.68)
				elif world.fire_days[index] > 0:
					tint = Color("#4a3328")
					fires.append(Transform3D(Basis.from_scale(Vector3(0.20, 0.38, 0.20)), (a + c) * 0.5 + Vector3.UP * 0.18))
				elif world.drought_days[index] > 0:
					tint = tint.lerp(Color("#cfa15a"), 0.60)
				elif world.fertile_days[index] > 0:
					tint = tint.lerp(Color("#549b4f"), 0.45)
				elif world.sun_days[index] > 0:
					tint = tint.lerp(Color("#e8c564"), 0.28)
				if world.ore_cells[index] > 0 and tile != Terrain.Tile.WATER:
					ores.append(Transform3D(Basis.from_scale(Vector3(0.14, 0.22, 0.14)), (a + c) * 0.5 + Vector3.UP * 0.11))
				if world.fauna[index] == 2 and tile != Terrain.Tile.WATER and (x + y) % 2 == 0:
					pollinators.append(Transform3D(Basis.from_scale(Vector3(0.06, 0.06, 0.06)), (a + c) * 0.5 + Vector3.UP * 0.34))
				if active_lens == Lens.FOOD_WATER and tile != Terrain.Tile.WATER:
					var m_ratio := clampf(float(world.moisture[index]) / 100.0, 0.0, 1.0)
					tint = Color("#d48d46").lerp(Color("#4ca0a8"), m_ratio)
				elif active_lens == Lens.WEALTH_TAX and tile != Terrain.Tile.WATER:
					var wealth_tint := Color("#a8a293")
					for h in world.houses:
						if (h.cell as Vector2i).distance_to(Vector2(position)) <= 2.5:
							var lvl := int(h.get("level", 1))
							wealth_tint = Color("#ffd166") if lvl >= 3 else (Color("#c88a1e") if lvl == 2 else Color("#d9c28f"))
							break
					tint = tint.lerp(wealth_tint, 0.72)
				elif active_lens == Lens.MOOD_TRUST and tile != Terrain.Tile.WATER:
					var trust_ratio := clampf(float(world.gov.trust) / 100.0, 0.0, 1.0)
					tint = Color("#b84b3c").lerp(Color("#3a8f63"), trust_ratio)
			else:
				if tile == Terrain.Tile.WATER:
					var shallow2 := _has_land_neighbor(terrain, position)
					tint = WATER.lerp(Color("#78b8aa"), 0.52) if shallow2 else WATER.darkened(0.08)
				elif tile == Terrain.Tile.WOODLAND:
					tint = WOODS
			if tile != Terrain.Tile.WATER and (world == null or active_lens == Lens.NORMAL):
				var jitter := float(((x * 37 + y * 17) % 9) - 4) * 0.014
				tint = tint.lightened(jitter) if jitter > 0.0 else tint.darkened(-jitter)
			if tile == Terrain.Tile.WOODLAND or (world != null and world.biomes[index] == Living.Biome.ORCHARD):
				if (x + y * 11) % 3 != 0:
					var base_pos := (a + c) * 0.5
					var variation := 0.78 + ((x + y * 3) % 6) * 0.06
					var trunk_h := 0.22 * variation
					trunks.append(Transform3D(Basis.from_scale(Vector3(0.075, trunk_h, 0.075)), base_pos + Vector3.UP * (trunk_h * 0.5)))
					var canopy_pos := base_pos + Vector3.UP * (trunk_h + 0.16 * variation)
					var canopy_scale := Vector3(0.26, 0.34, 0.26) * variation
					if world != null and world.biomes[index] == Living.Biome.ORCHARD:
						orchards.append(Transform3D(Basis.from_scale(canopy_scale), canopy_pos))
					else:
						trees.append(Transform3D(Basis.from_scale(canopy_scale), canopy_pos))
						tree_tops.append(Transform3D(Basis.from_scale(canopy_scale * 0.68), canopy_pos + Vector3(0.04, 0.14 * variation, -0.03)))
			_quad(landscape, a, b, c, d, Vector3.UP, tint)
			_cliff(landscape, terrain, position + Vector2i.UP, a, b, Vector3.FORWARD)
			_cliff(landscape, terrain, position + Vector2i.RIGHT, b, c, Vector3.RIGHT)
			_cliff(landscape, terrain, position + Vector2i.DOWN, c, d, Vector3.BACK)
			_cliff(landscape, terrain, position + Vector2i.LEFT, d, a, Vector3.LEFT)

	var material := StandardMaterial3D.new()
	material.vertex_color_use_as_albedo = true
	material.vertex_color_is_srgb = true
	material.cull_mode = BaseMaterial3D.CULL_DISABLED
	material.roughness = 1.0
	var model := MeshInstance3D.new()
	model.mesh = landscape.commit()
	model.material_override = material
	target_parent.add_child(model)
	# Surrounding coastal ocean horizon skirt so map never floats in empty void
	var sea_mesh := BoxMesh.new()
	sea_mesh.size = Vector3(140.0, 0.20, 140.0)
	var sea := MeshInstance3D.new()
	sea.mesh = sea_mesh
	sea.position = Vector3(0, OUTSIDE_HEIGHT + 0.02, 0)
	var sea_mat := StandardMaterial3D.new()
	sea_mat.albedo_color = Color("#28636d")
	sea_mat.roughness = 0.45
	sea.material_override = sea_mat
	sea.cast_shadow = GeometryInstance3D.SHADOW_CASTING_SETTING_OFF
	target_parent.add_child(sea)
	_add_trunks(trunks, Color("#6a472e"), target_parent)
	_add_trees(trees, Color("#3e7755"), target_parent)
	_add_trees(tree_tops, Color("#569668"), target_parent)
	var orchard_tint := Color("#7ab052")
	if world != null:
		match world.season():
			Living.Season.FLOWERS:
				orchard_tint = Color("#db8b8c")
			Living.Season.SUN:
				orchard_tint = Color("#cfa74f")
			Living.Season.MIST:
				orchard_tint = Color("#5f8a6e")
	_add_trees(orchards, orchard_tint, target_parent)
	_add_trees(fires, Color("#e4622a"), target_parent)
	_add_trees(ores, Color("#c87d4b"), target_parent)
	_add_trees(pollinators, Color("#ffd166"), target_parent)


func _add_city_banner(at: Vector3, allied: bool, disputed: bool, target_parent: Node3D) -> void:
	var pole := CylinderMesh.new()
	pole.height = 0.72
	pole.top_radius = 0.03
	pole.bottom_radius = 0.04
	_piece(pole, at + Vector3.UP * 0.36, Color("#815637"), target_parent)
	var flag := BoxMesh.new()
	flag.size = Vector3(0.30, 0.18, 0.04)
	var flag_color := Color("#9c352b") if disputed else (Color("#00685f") if allied else Color("#e7b84c"))
	_piece(flag, at + Vector3(0.15, 0.60, 0.0), flag_color, target_parent)
	if evening_lanterns:
		_lantern(at + Vector3(0.0, 0.76, 0.0), 0.075, target_parent)


func _spawn_living_boats(world: Living, target_parent: Node3D) -> void:
	var count_target := mini(4, world.diplomacy.trade_routes.size() + (1 if world.economy.era >= 2 else 0))
	if count_target <= 0:
		return
	var hull := BoxMesh.new()
	hull.size = Vector3(0.28, 0.08, 0.13)
	var stride := 7
	for y in range(4, Terrain.SIZE - 4, stride):
		for x in range(4, Terrain.SIZE - 4, stride):
			if _boats.size() >= count_target:
				return
			var cell := Vector2i(x, y)
			if world.terrain.tile_at(cell) == Terrain.Tile.WATER:
				var wpos := cell_to_world(cell, world.terrain) + Vector3.UP * 0.045
				var ship := Node3D.new()
				ship.position = wpos
				target_parent.add_child(ship)
				var hull_mesh := BoxMesh.new()
				hull_mesh.size = Vector3(0.26, 0.075, 0.12)
				_piece(hull_mesh, Vector3.ZERO, Color("#7d5233"), ship)
				var mast := CylinderMesh.new()
				mast.height = 0.26
				mast.top_radius = 0.012
				mast.bottom_radius = 0.015
				_piece(mast, Vector3(0.0, 0.15, 0.0), Color("#4f3524"), ship)
				var sail := BoxMesh.new()
				sail.size = Vector3(0.02, 0.16, 0.16)
				_piece(sail, Vector3(0.02, 0.17, 0.0), Color("#fff7e2"), ship)
				if evening_lanterns:
					_lantern(Vector3(-0.10, 0.08, 0.0), 0.038, ship)
				_boats.append({"node": ship, "origin": wpos, "phase": float(_boats.size()) * 1.7})


func _has_land_neighbor(terrain: Terrain, p: Vector2i) -> bool:
	for d: Vector2i in Terrain.DIRECTIONS:
		var np := p + d
		if terrain.contains(np) and terrain.tile_at(np) != Terrain.Tile.WATER:
			return true
	return false


func _add_trunks(trunks: Array[Transform3D], tint: Color, target_parent: Node3D) -> void:
	if trunks.is_empty():
		return
	var shape := CylinderMesh.new()
	shape.top_radius = 0.38
	shape.bottom_radius = 0.54
	shape.height = 1.0
	shape.radial_segments = 6
	var material := StandardMaterial3D.new()
	material.albedo_color = tint
	material.roughness = 0.95
	shape.material = material
	var batch := MultiMesh.new()
	batch.transform_format = MultiMesh.TRANSFORM_3D
	batch.mesh = shape
	batch.instance_count = trunks.size()
	for index in range(trunks.size()):
		batch.set_instance_transform(index, trunks[index])
	var trunks_node := MultiMeshInstance3D.new()
	trunks_node.multimesh = batch
	target_parent.add_child(trunks_node)


func _height(terrain: Terrain, point: Vector2i) -> float:
	if not terrain.contains(point):
		return OUTSIDE_HEIGHT
	return [0.02, 0.46, 0.98][terrain.elevation[point.y * Terrain.SIZE + point.x]]


func _corner(point: Vector2i, height: float) -> Vector3:
	var planar := (Vector2(point) - Vector2.ONE * (Terrain.SIZE / 2.0)) * CELL
	return Vector3(planar.x, height, planar.y)


func _cliff(tool: SurfaceTool, terrain: Terrain, adjacent: Vector2i, a: Vector3, b: Vector3, normal: Vector3) -> void:
	var low := _height(terrain, adjacent)
	if low >= a.y:
		return
	_quad(tool, a, b, Vector3(b.x, low, b.z), Vector3(a.x, low, a.z), normal, CLAY)


func _quad(tool: SurfaceTool, a: Vector3, b: Vector3, c: Vector3, d: Vector3, normal: Vector3, tint: Color) -> void:
	for vertex: Vector3 in [a, b, c, a, c, d]:
		tool.set_normal(normal)
		tool.set_color(tint)
		tool.add_vertex(vertex)


func _add_trees(trees: Array[Transform3D], tint: Color = Color("#3e7755"), target_parent: Node3D = self) -> void:
	if trees.is_empty():
		return
	var shape := SphereMesh.new()
	shape.radius = 0.5
	shape.height = 1.0
	shape.radial_segments = 5
	shape.rings = 3
	var material := StandardMaterial3D.new()
	material.albedo_color = tint
	shape.material = material
	var batch := MultiMesh.new()
	batch.transform_format = MultiMesh.TRANSFORM_3D
	batch.mesh = shape
	batch.instance_count = trees.size()
	for index in range(trees.size()):
		batch.set_instance_transform(index, trees[index])
	var canopy := MultiMeshInstance3D.new()
	canopy.multimesh = batch
	target_parent.add_child(canopy)


func _add_site(at: Vector3, target_parent: Node3D = self) -> void:
	var tile := MeshInstance3D.new()
	var stone := BoxMesh.new()
	stone.size = Vector3(CELL.x * 2.85, 0.03, CELL.y * 2.85)
	var material := StandardMaterial3D.new()
	material.albedo_color = Color("#e9c993")
	stone.material = material
	tile.position = at + Vector3.UP * 0.022
	tile.mesh = stone
	target_parent.add_child(tile)

	var post := MeshInstance3D.new()
	var marker := CylinderMesh.new()
	marker.height = 0.63
	marker.top_radius = 0.064
	marker.bottom_radius = 0.084
	var paint := StandardMaterial3D.new()
	paint.albedo_color = Color("#00685f")
	marker.material = paint
	post.mesh = marker
	post.position = at + Vector3.UP * 0.31
	target_parent.add_child(post)


func _add_family(at: Vector3, household: Array[Dictionary]) -> void:
	if household.is_empty():
		return
	_add_shelter(at + Vector3(-0.24, 0, -0.20))
	if household.size() > 4:
		_add_shelter(at + Vector3(0.24, 0, -0.20))
	for index in range(household.size()):
		var villager := Villager.new()
		villager.person_id = index + 1
		villager.profile = household[index]
		var phase := TAU * index / household.size()
		var location := at + Vector3(cos(phase) * 0.48, 0.015, sin(phase) * 0.39)
		villager.routine_start = location
		villager.routine_end = location + Vector3(0.02, 0.0, 0.0)
		add_child(villager)
		villager.scale = Vector3.ONE * 0.40


func _add_shelter(at: Vector3, target_parent: Node3D = self, damaged := false, level := 1) -> void:
	var w := 0.40 if level >= 3 else 0.35
	var d := 0.32 if level >= 3 else 0.29
	var wall_height := 0.23 if damaged else (0.48 if level >= 3 else 0.32)
	var wall_color := Color("#9d7b60") if damaged else (Color("#fff8e7") if level >= 2 else Color("#edd8af"))
	var roof_color := Color("#5b3a2e") if damaged else (Color("#c88a1e") if level >= 3 else Color("#bc5a3f"))
	var timber := Color("#6b4830")
	var base := BoxMesh.new()
	base.size = Vector3(w + 0.05, 0.055, d + 0.05)
	_piece(base, at + Vector3.UP * 0.028, Color("#a59a86"), target_parent)
	var wall := BoxMesh.new()
	wall.size = Vector3(w, wall_height, d)
	_piece(wall, at + Vector3.UP * (wall_height * 0.5 + 0.05), wall_color, target_parent)
	var post := BoxMesh.new()
	post.size = Vector3(0.035, wall_height + 0.01, 0.035)
	for cx: float in [-1.0, 1.0]:
		for cz: float in [-1.0, 1.0]:
			_piece(post, at + Vector3(cx * w * 0.48, wall_height * 0.5 + 0.05, cz * d * 0.48), timber, target_parent)
	var roof := PrismMesh.new()
	roof.size = Vector3(w + 0.09, 0.17, d + 0.09)
	_piece(roof, at + Vector3.UP * (wall_height + 0.13), roof_color, target_parent)
	var ridge := BoxMesh.new()
	ridge.size = Vector3(w + 0.10, 0.03, 0.035)
	_piece(ridge, at + Vector3.UP * (wall_height + 0.215), roof_color.darkened(0.2), target_parent)
	if not damaged:
		var chimney := BoxMesh.new()
		chimney.size = Vector3(0.065, 0.16, 0.065)
		_piece(chimney, at + Vector3(w * 0.30, wall_height + 0.17, -d * 0.22), Color("#8c8173"), target_parent)
		var puff := SphereMesh.new()
		puff.radius = 0.038
		puff.height = 0.07
		_piece(puff, at + Vector3(w * 0.30, wall_height + 0.30, -d * 0.22), Color("#eef3f2"), target_parent)
	var door := BoxMesh.new()
	door.size = Vector3(0.085, 0.17, 0.025)
	_piece(door, at + Vector3(0, 0.13, d * 0.505), timber, target_parent)
	var win_mesh := BoxMesh.new()
	win_mesh.size = Vector3(0.065, 0.07, 0.024)
	var win_color := Color("#ffd166") if (evening_lanterns and not damaged) else Color("#3b4c54")
	for side: float in [-1.0, 1.0]:
		_piece(win_mesh, at + Vector3(side * w * 0.28, wall_height * 0.65 + 0.04, d * 0.505), win_color, target_parent, evening_lanterns and not damaged)
	if level >= 2 and not damaged:
		var balcony := BoxMesh.new()
		balcony.size = Vector3(w + 0.06, 0.032, 0.09)
		_piece(balcony, at + Vector3(0, 0.27, d * 0.5 + 0.035), timber, target_parent)
		var flowers := BoxMesh.new()
		flowers.size = Vector3(0.14, 0.045, 0.05)
		_piece(flowers, at + Vector3(w * 0.22, 0.305, d * 0.5 + 0.045), Color("#e06d62"), target_parent)
	if evening_lanterns and not damaged:
		_lantern(at + Vector3(-0.14, 0.28, d * 0.56), 0.048, target_parent)


func _add_structure(at: Vector3, kind: String, target_parent: Node3D) -> void:
	var stone := Color("#9e9483")
	var timber := Color("#744e32")
	match kind:
		"garden":
			var rim := BoxMesh.new()
			rim.size = Vector3(0.46, 0.05, 0.40)
			_piece(rim, at + Vector3.UP * 0.03, timber, target_parent)
			var soil := BoxMesh.new()
			soil.size = Vector3(0.40, 0.04, 0.34)
			_piece(soil, at + Vector3.UP * 0.05, Color("#6b4a32"), target_parent)
			var crop := BoxMesh.new()
			crop.size = Vector3(0.08, 0.075, 0.28)
			for i in range(3):
				_piece(crop, at + Vector3(-0.12 + i * 0.12, 0.09, 0.0), Color("#6aa84f"), target_parent)
		"well":
			var curb := CylinderMesh.new()
			curb.top_radius = 0.13
			curb.bottom_radius = 0.145
			curb.height = 0.14
			curb.radial_segments = 10
			_piece(curb, at + Vector3.UP * 0.08, stone, target_parent)
			var water_disc := CylinderMesh.new()
			water_disc.top_radius = 0.105
			water_disc.bottom_radius = 0.105
			water_disc.height = 0.04
			_piece(water_disc, at + Vector3.UP * 0.14, WATER, target_parent)
			var post := BoxMesh.new()
			post.size = Vector3(0.035, 0.22, 0.035)
			_piece(post, at + Vector3(-0.11, 0.22, 0), timber, target_parent)
			_piece(post, at + Vector3(0.11, 0.22, 0), timber, target_parent)
			var roof := PrismMesh.new()
			roof.size = Vector3(0.28, 0.11, 0.24)
			_piece(roof, at + Vector3.UP * 0.37, Color("#b8583f"), target_parent)
		"market":
			var base := BoxMesh.new()
			base.size = Vector3(0.46, 0.05, 0.40)
			_piece(base, at + Vector3.UP * 0.03, stone, target_parent)
			var stall := BoxMesh.new()
			stall.size = Vector3(0.38, 0.16, 0.28)
			_piece(stall, at + Vector3.UP * 0.13, Color("#fff7e2"), target_parent)
			var awning := BoxMesh.new()
			awning.size = Vector3(0.44, 0.08, 0.34)
			_piece(awning, at + Vector3.UP * 0.27, Color("#e7b84c"), target_parent)
			var stripe := BoxMesh.new()
			stripe.size = Vector3(0.14, 0.09, 0.35)
			_piece(stripe, at + Vector3.UP * 0.275, Color("#b8583f"), target_parent)
			if evening_lanterns:
				_lantern(at + Vector3(0.0, 0.34, 0.18), 0.055, target_parent)
		"forge", "workshop":
			var base := BoxMesh.new()
			base.size = Vector3(0.40, 0.24, 0.34)
			_piece(base, at + Vector3.UP * 0.13, stone.darkened(0.12), target_parent)
			var roof := PrismMesh.new()
			roof.size = Vector3(0.44, 0.14, 0.38)
			_piece(roof, at + Vector3.UP * 0.31, Color("#4d3f39"), target_parent)
			var chimney := CylinderMesh.new()
			chimney.height = 0.28
			chimney.top_radius = 0.05
			chimney.bottom_radius = 0.075
			_piece(chimney, at + Vector3(0.12, 0.36, -0.08), stone.darkened(0.25), target_parent)
			var ember := BoxMesh.new()
			ember.size = Vector3(0.12, 0.08, 0.04)
			_piece(ember, at + Vector3(0, 0.09, 0.17), Color("#ff7b29"), target_parent, true)
		"clinic", "school", "academy", "library":
			var plinth := BoxMesh.new()
			plinth.size = Vector3(0.46, 0.06, 0.38)
			_piece(plinth, at + Vector3.UP * 0.04, stone, target_parent)
			var hall := BoxMesh.new()
			hall.size = Vector3(0.40, 0.28, 0.30)
			_piece(hall, at + Vector3.UP * 0.21, Color("#ffffff"), target_parent)
			var pillar := CylinderMesh.new()
			pillar.height = 0.26
			pillar.top_radius = 0.024
			pillar.bottom_radius = 0.028
			for px: float in [-0.15, 0.0, 0.15]:
				_piece(pillar, at + Vector3(px, 0.20, 0.165), Color("#efe6d2"), target_parent)
			var r_color := Color("#00685f") if kind == "clinic" else (Color("#9a6700") if kind == "library" else Color("#3c7394"))
			var roof := PrismMesh.new()
			roof.size = Vector3(0.46, 0.16, 0.36)
			_piece(roof, at + Vector3.UP * 0.42, r_color, target_parent)
			if evening_lanterns:
				_lantern(at + Vector3(0.0, 0.36, 0.20), 0.055, target_parent)
		"lighthouse":
			var plinth := CylinderMesh.new()
			plinth.top_radius = 0.20
			plinth.bottom_radius = 0.24
			plinth.height = 0.14
			_piece(plinth, at + Vector3.UP * 0.08, stone, target_parent)
			var shaft := CylinderMesh.new()
			shaft.top_radius = 0.13
			shaft.bottom_radius = 0.19
			shaft.height = 0.56
			_piece(shaft, at + Vector3.UP * 0.42, Color("#fff8e7"), target_parent)
			var band := CylinderMesh.new()
			band.top_radius = 0.155
			band.bottom_radius = 0.175
			band.height = 0.14
			_piece(band, at + Vector3.UP * 0.38, Color("#b8583f"), target_parent)
			var cap := CylinderMesh.new()
			cap.top_radius = 0.06
			cap.bottom_radius = 0.16
			cap.height = 0.11
			_piece(cap, at + Vector3.UP * 0.78, Color("#2a5459"), target_parent)
			_lantern(at + Vector3.UP * 0.72, 0.105, target_parent)
		"floodgate":
			var wall := BoxMesh.new()
			wall.size = Vector3(0.56, 0.28, 0.16)
			_piece(wall, at + Vector3.UP * 0.15, stone, target_parent)
			var pier := BoxMesh.new()
			pier.size = Vector3(0.14, 0.42, 0.24)
			_piece(pier, at + Vector3(-0.22, 0.22, 0), Color("#cfc4b0"), target_parent)
			_piece(pier, at + Vector3(0.22, 0.22, 0), Color("#cfc4b0"), target_parent)
			var beam := BoxMesh.new()
			beam.size = Vector3(0.54, 0.08, 0.20)
			_piece(beam, at + Vector3.UP * 0.36, Color("#397f89"), target_parent)
			if evening_lanterns:
				_lantern(at + Vector3(0.0, 0.45, 0.0), 0.06, target_parent)
		"river_academy":
			var plinth := BoxMesh.new()
			plinth.size = Vector3(0.58, 0.08, 0.50)
			_piece(plinth, at + Vector3.UP * 0.05, stone, target_parent)
			var hall := BoxMesh.new()
			hall.size = Vector3(0.50, 0.34, 0.42)
			_piece(hall, at + Vector3.UP * 0.25, Color("#fff8e7"), target_parent)
			var dome := SphereMesh.new()
			dome.radius = 0.20
			dome.height = 0.28
			_piece(dome, at + Vector3.UP * 0.45, Color("#00685f"), target_parent)
			var crown := CylinderMesh.new()
			crown.top_radius = 0.05
			crown.bottom_radius = 0.09
			crown.height = 0.14
			_piece(crown, at + Vector3.UP * 0.63, Color("#c88a1e"), target_parent)
			if evening_lanterns:
				_lantern(at + Vector3(0.22, 0.40, 0.22), 0.065, target_parent)
				_lantern(at + Vector3(-0.22, 0.40, 0.22), 0.065, target_parent)
		"monumental_bridge":
			var deck := BoxMesh.new()
			deck.size = Vector3(0.68, 0.14, 0.34)
			_piece(deck, at + Vector3.UP * 0.16, Color("#d8cdb8"), target_parent)
			var tower := BoxMesh.new()
			tower.size = Vector3(0.14, 0.44, 0.36)
			_piece(tower, at + Vector3(-0.25, 0.24, 0), Color("#cfc4b0"), target_parent)
			_piece(tower, at + Vector3(0.25, 0.24, 0), Color("#cfc4b0"), target_parent)
			var cap := BoxMesh.new()
			cap.size = Vector3(0.16, 0.08, 0.38)
			_piece(cap, at + Vector3(-0.25, 0.48, 0), Color("#9a6700"), target_parent)
			_piece(cap, at + Vector3(0.25, 0.48, 0), Color("#9a6700"), target_parent)
			if evening_lanterns:
				_lantern(at + Vector3(-0.25, 0.56, 0.0), 0.06, target_parent)
				_lantern(at + Vector3(0.25, 0.56, 0.0), 0.06, target_parent)
		_:
			var body := BoxMesh.new()
			body.size = Vector3(0.36, 0.24, 0.30)
			var top := PrismMesh.new()
			top.size = Vector3(0.40, 0.13, 0.34)
			_piece(body, at + Vector3.UP * 0.13, Color("#efe1bc"), target_parent)
			_piece(top, at + Vector3.UP * 0.31, Color("#b8583f"), target_parent)


func _lantern(at: Vector3, radius: float, target_parent: Node3D) -> void:
	var bulb := SphereMesh.new()
	bulb.radius = radius
	bulb.height = radius * 2.0
	bulb.radial_segments = 6
	bulb.rings = 3
	var item := MeshInstance3D.new()
	var mat := StandardMaterial3D.new()
	mat.albedo_color = Color("#ffe082")
	mat.emission_enabled = true
	mat.emission = Color("#ffb732")
	mat.emission_energy_multiplier = 1.65
	item.material_override = mat
	item.mesh = bulb
	item.position = at
	target_parent.add_child(item)


func _add_scaffolding(at: Vector3, target_parent: Node3D) -> void:
	var stake := BoxMesh.new()
	stake.size = Vector3(0.28, 0.14, 0.24)
	_piece(stake, at + Vector3.UP * 0.08, Color("#b78356"), target_parent)


func _piece(mesh: PrimitiveMesh, at: Vector3, tint: Color, target_parent: Node3D = self, unshaded := false) -> void:
	var item := MeshInstance3D.new()
	var paint := StandardMaterial3D.new()
	paint.albedo_color = tint
	if unshaded:
		paint.shading_mode = BaseMaterial3D.SHADING_MODE_UNSHADED
		paint.emission_enabled = true
		paint.emission = tint
		paint.emission_energy_multiplier = 1.2
	item.material_override = paint
	item.mesh = mesh
	item.position = at
	target_parent.add_child(item)
