extends Node3D

const WATER := Color("#397f89")
const FIELD := Color("#9eba72")
const SOIL := Color("#b78356")
const WALL := Color("#efe1bc")
const TILE := Color("#b8583f")
const WOOD := Color("#815637")
const BANK_TOP := 0.34
const ValleyCamera = preload("res://presentation/valley_camera.gd")
const LiaActor = preload("res://presentation/lia_actor.gd")
const VillagerActor = preload("res://presentation/villager_actor.gd")
const Residents = preload("res://content/scenarios/figueira_residents.gd")
const GeneratedValley = preload("res://presentation/generated_valley.gd")
const Draft = preload("res://sim/world/valley_draft.gd")
const Living = preload("res://sim/world/living_world.gd")
const PowerVfx = preload("res://presentation/power_vfx.gd")
const NO_CHOICES: Array[Dictionary] = []
const WALKS := [
	[Vector2(4.65, -1.12), Vector2(7.5, -1.15)],
	[Vector2(-4.22, -0.35), Vector2(-3.77, 0.44)],
	[Vector2(-4.88, -0.63), Vector2(-5.37, 0.29)],
	[Vector2(-4.37, 3.28), Vector2(-3.3, 3.28)],
	[Vector2(-7.3, -2.37), Vector2(-6.4, -1.42)],
	[Vector2(-6.95, -1.42), Vector2(-7.68, -0.26)],
	[Vector2(-6.65, -2.53), Vector2(-6.86, -1.88)],
	[Vector2(-4.65, 1.6), Vector2(-4.43, 2.65)],
	[Vector2(5.45, -0.16), Vector2(6.75, 0.46)],
	[Vector2(5.71, 1.44), Vector2(6.63, 1.68)],
	[Vector2(6.03, 2.31), Vector2(6.5, 3.14)],
]

var _materials: Dictionary[Color, StandardMaterial3D] = {}
var _minor_details := Node3D.new()
var _building_details := false
var _selected_id := 0
var _study_geometry: Node3D
var _floodwater: MeshInstance3D
var _residents: Dictionary[int, Node3D] = {}
var _generated: GeneratedValley
var _living_world: Living = null
var _vfx := PowerVfx.new()
var _paint_active := false
var evening_lanterns := false
var reduce_motion := false

signal resident_inspected(profile: Dictionary)
signal residents_at_touch(profiles: Array[Dictionary])
signal living_cell_tapped(cell: Vector2i)
signal living_resident_tapped(person: Dictionary)

@onready var camera: ValleyCamera = $Camera3D
@onready var lia: LiaActor = $Lia
@onready var deliveries = $Deliveries
@onready var _sun: DirectionalLight3D = $Sun
@onready var _world_env: WorldEnvironment = $WorldEnvironment


func _ready() -> void:
	_study_geometry = Node3D.new()
	_study_geometry.name = "Valley"
	add_child(_study_geometry)
	_study_geometry.add_child(_minor_details)
	add_child(_vfx)
	_build_study()
	_build_residents()
	lia.update_pose(0.0)
	camera.tapped.connect(_on_world_tap)
	camera.scale_changed.connect(_on_scale_changed)
	_minor_details.hide()


func inspect_lia() -> void:
	inspect_resident(1)


func inspect_resident(id: int) -> void:
	if not _residents.has(id):
		return
	if _selected_id > 0 and _selected_id != id:
		_residents[_selected_id].set_selected(false)
		camera.stop_following()
	_selected_id = id
	_residents[id].set_selected(true)
	resident_inspected.emit(Residents.ROSTER[id - 1])
	residents_at_touch.emit(NO_CHOICES)


func clear_inspection() -> void:
	if _selected_id > 0:
		_residents[_selected_id].set_selected(false)
	_selected_id = 0
	camera.stop_following()
	resident_inspected.emit({})
	residents_at_touch.emit(NO_CHOICES)


func toggle_following() -> void:
	if _selected_id == 0:
		return
	var resident := _residents[_selected_id]
	if camera.follows == resident:
		camera.stop_following()
	else:
		camera.start_following(resident)


func update_residents(elapsed: float) -> void:
	if _generated != null:
		if _living_world != null:
			_generated.sync_living(_living_world, elapsed)
		return
	for resident: Node3D in _residents.values():
		resident.update_pose(elapsed)


func set_living_paint_mode(active: bool) -> void:
	_paint_active = active


func show_living(world: Living) -> void:
	clear_inspection()
	_living_world = world
	_study_geometry.hide()
	deliveries.hide()
	for resident: Node3D in _residents.values():
		resident.hide()
	if _generated == null:
		_generated = GeneratedValley.new()
		add_child(_generated)
	_generated.evening_lanterns = evening_lanterns
	_generated.reduce_motion = reduce_motion
	_generated.render_living(world)
	camera.set_story_layout(false)
	camera.overview()


func set_reduce_motion(enabled: bool) -> void:
	reduce_motion = enabled
	if _generated != null:
		_generated.reduce_motion = enabled


func set_evening_lanterns(enabled: bool) -> void:
	evening_lanterns = enabled
	if _sun != null:
		_sun.light_color = Color("#f29c52") if enabled else Color(1.0, 0.91, 0.76, 1.0)
		_sun.light_energy = 0.52 if enabled else 0.78
		_sun.rotation_degrees = Vector3(-28, -42, 0) if enabled else Vector3(-52, -28, 0)
	if _world_env != null and _world_env.environment != null:
		_world_env.environment.background_color = Color("#162630") if enabled else Color("#9ec8cb")
		_world_env.environment.ambient_light_color = Color("#5a748e") if enabled else Color(0.84, 0.93, 1.0, 1.0)
		_world_env.environment.ambient_light_energy = 0.36 if enabled else 0.44
	if _generated != null:
		_generated.evening_lanterns = enabled
		if _living_world != null:
			_generated.refresh_living(_living_world)


func refresh_living(world: Living) -> void:
	_living_world = world
	if _generated != null:
		_generated.refresh_living(world)


func set_living_lens(lens_idx: int) -> void:
	if _generated == null:
		return
	_generated.active_lens = clampi(lens_idx, 0, 3)
	if _living_world != null:
		_generated.refresh_living(_living_world)


func hide_living(story_layout: bool) -> void:
	_living_world = null
	_vfx.clear_all()
	hide_generated(story_layout)


func focus_living_resident(person_id: int, follow := false) -> void:
	if _generated == null:
		return
	_generated.select_living_actor(person_id)
	var actor := _generated.living_actor(person_id)
	if actor != null:
		if follow:
			camera.start_following(actor)
		else:
			camera.show_place(actor.global_position)


func spawn_vfx(kind: String, cell: Vector2i, radius_cells: int = 1) -> void:
	if _generated == null or _living_world == null:
		return
	var pos := _generated.cell_to_world(cell, _living_world.terrain)
	_vfx.spawn(kind, pos, radius_cells)


func show_generated(draft: Draft) -> void:
	clear_inspection()
	_living_world = null
	_study_geometry.hide()
	deliveries.hide()
	for resident: Node3D in _residents.values():
		resident.hide()
	if _generated == null:
		_generated = GeneratedValley.new()
		add_child(_generated)
	_generated.render(draft)
	camera.set_story_layout(false)
	camera.overview()


func hide_generated(story_layout: bool) -> void:
	if _generated == null:
		return
	_generated.queue_free()
	_generated = null
	_study_geometry.show()
	deliveries.show()
	for resident: Node3D in _residents.values():
		resident.show()
	camera.set_story_layout(story_layout)
	camera.overview()


func set_flooded(active: bool) -> void:
	_floodwater.visible = active
	var caio: VillagerActor = _residents[5]
	caio.routine_start = Vector3(-3.88, BANK_TOP, 0.90) if active else _world_point(WALKS[3][0])
	caio.routine_end = Vector3(-4.7, BANK_TOP, 1.45) if active else _world_point(WALKS[3][1])


func set_story_layout(active: bool) -> void:
	camera.set_story_layout(active)
	if not active:
		deliveries.clear()


func show_lower_garden() -> void:
	camera.show_place(_floodwater.global_position)


func _on_world_tap(at: Vector2) -> void:
	if _generated != null:
		if _living_world == null:
			return
		if not _paint_active:
			var picked := _generated.resident_at_screen_point(camera, at)
			if not picked.is_empty():
				_generated.select_living_actor(int(picked[0].id))
				living_resident_tapped.emit(picked[0])
				return
		var origin := camera.project_ray_origin(at)
		var dir := camera.project_ray_normal(at)
		if absf(dir.y) > 0.001:
			var t := (BANK_TOP - origin.y) / dir.y
			var hit := origin + dir * t
			var cell := _generated.world_to_cell(hit)
			if _living_world.terrain.contains(cell):
				living_cell_tapped.emit(cell)
		return
	var targets: Array[Dictionary] = []
	for id in _residents:
		var person := _residents[id]
		var profile: Dictionary = Residents.ROSTER[id - 1]
		var height := 0.68 if profile.age < 6 else (0.94 if profile.age < 16 else 1.27)
		var middle := camera.unproject_position(person.global_position + Vector3.UP * height * 0.58)
		var feet := camera.unproject_position(person.global_position)
		var upper := camera.unproject_position(person.global_position + Vector3.UP * height)
		var silhouette := Geometry2D.get_closest_point_to_segment(at, feet, upper)
		var target := Rect2(middle - Vector2(24, 24), Vector2(48, 48))
		if target.has_point(at) or at.distance_to(silhouette) <= 15:
			targets.append({"id": id, "distance": at.distance_to(silhouette)})
	if targets.is_empty():
		clear_inspection()
		return
	targets.sort_custom(func(a: Dictionary, b: Dictionary) -> bool: return float(a.distance) < float(b.distance))
	var options: Array[Dictionary] = []
	for target in targets:
		if float(target.distance) > float(targets[0].distance) + 6:
			break
		options.append(Residents.ROSTER[int(target.id) - 1])
	if options.size() == 1:
		inspect_resident(int(options[0].id))
	else:
		residents_at_touch.emit(options)


func _build_residents() -> void:
	_residents[1] = lia
	for profile in Residents.ROSTER.slice(1):
		var villager := VillagerActor.new()
		villager.person_id = int(profile.id)
		villager.profile = profile
		villager.name = "Villager%d" % villager.person_id
		var routine: Array = WALKS[villager.person_id - 2]
		villager.routine_start = _world_point(routine[0])
		villager.routine_end = _world_point(routine[1])
		add_child(villager)
		_residents[villager.person_id] = villager


func _world_point(point: Vector2) -> Vector3:
	return Vector3(point.x, BANK_TOP, point.y)


func _on_scale_changed(index: int) -> void:
	_minor_details.visible = index > 0


func _build_study() -> void:
	var sea := _box(Vector3(0, -0.46, 0), Vector3(120.0, 0.24, 120.0), Color("#28636d"))
	sea.cast_shadow = GeometryInstance3D.SHADOW_CASTING_SETTING_OFF
	_box(Vector3(0, -0.62, 0), Vector3(18.5, 0.7, 13.4), Color("#709698"))
	var river := _box(Vector3(0, -0.16, 0), Vector3(18.5, 0.32, 13.4), WATER)
	if DisplayServer.get_name() != "headless":
		var w_shader := Shader.new()
		w_shader.code = """
shader_type spatial;
uniform vec4 base_col : source_color = vec4(0.180, 0.435, 0.482, 1.0);
uniform vec4 crest_col : source_color = vec4(0.365, 0.655, 0.615, 1.0);
void fragment() {
	float wave = sin(UV.x * 48.0 + TIME * 1.4) * cos(UV.y * 42.0 - TIME * 1.1);
	ALBEDO = mix(base_col.rgb, crest_col.rgb, smoothstep(0.35, 0.92, wave) * 0.42);
	ROUGHNESS = 0.46;
	SPECULAR = 0.32;
}
"""
		var w_mat := ShaderMaterial.new()
		w_mat.shader = w_shader
		river.material_override = w_mat
	for side: float in [-1.0, 1.0]:
		_build_bank(side)
		_box(Vector3(side * 5.65, BANK_TOP + 0.012, 0.7), Vector3(7.0, 0.018, 0.89), SOIL)
		_box(Vector3(side * 4.43, BANK_TOP + 0.013, 0.05), Vector3(0.72, 0.018, 3.25), SOIL)

	for index in range(18):
		var x := -2.65 + index * 0.3
		_box(Vector3(x, 0.49, 0.7), Vector3(0.293, 0.19, 1.24), WOOD.lightened(0.04 * (index % 3)))
	for end: float in [-2.55, 0, 2.55]:
		for edge: float in [0.04, 1.36]:
			_box(Vector3(end, 0.43, edge), Vector3(0.16, 0.83, 0.19), WOOD.darkened(0.12))
	_box(Vector3(0, 0.77, 0.062), Vector3(5.25, 0.085, 0.10), WOOD)

	_house(Vector3(-4.43, BANK_TOP, -1.74), Vector3(2.1, 1.17, 1.62), WALL, TILE)
	_house(Vector3(-6.65, BANK_TOP, -3.42), Vector3(1.54, 0.89, 1.17), Color("#e1caa1"), Color("#99624c"))
	_house(Vector3(4.9, BANK_TOP, 2.64), Vector3(1.61, 1.04, 1.37), Color("#f4e7bd"), Color("#bc7042"))
	_house(Vector3(-6.05, BANK_TOP, 2.5), Vector3(2.25, 1.55, 2.0), Color("#f5ebcf"), Color("#895d46"), true)
	_box(Vector3(-4.62, 0.378, 2.63), Vector3(1.45, 0.054, 1.7), Color("#c3ac88"))

	for index in range(6):
		var furrow := 4.65 + index * 0.55
		_box(Vector3(furrow, 0.38, -2.73), Vector3(0.39, 0.105, 3.05), SOIL.darkened(0.23))
		_box(Vector3(furrow, 0.44, -2.73), Vector3(0.14, 0.05, 2.77), FIELD.darkened(0.18))
		_building_details = true
		for plant in range(5):
			var leaf := _box(Vector3(furrow, 0.44, -3.95 + plant * 0.61),
				Vector3(0.25, 0.19, 0.17), FIELD.darkened(0.28))
			leaf.rotation.y = plant * 1.5
		_building_details = false
	for index in range(5):
		_box(Vector3(-4.5 + index * 0.47, 0.374, 4.37), Vector3(0.31, 0.07, 2.35), SOIL.darkened(0.21))
		_box(Vector3(-4.5 + index * 0.47, 0.425, 4.37), Vector3(0.12, 0.048, 2.16), FIELD.darkened(0.18))
	var flooded_patch := CylinderMesh.new()
	flooded_patch.radial_segments = 13
	flooded_patch.top_radius = 1.68
	flooded_patch.bottom_radius = 1.68
	flooded_patch.height = 0.12
	_floodwater = _mesh(Vector3(-3.1, 0.40, 4.37), flooded_patch, WATER.lightened(0.16))
	_floodwater.scale = Vector3(1.50, 1.0, 0.88)
	_floodwater.hide()

	_tree(Vector3(-5.75, BANK_TOP, -0.17), 1.24)
	_tree(Vector3(7.3, BANK_TOP, 4.14), 0.76)
	_tree(Vector3(7.45, BANK_TOP, -5.13), 0.87)
	_tree(Vector3(-8.3, BANK_TOP, -5.25), 0.82)
	_tree(Vector3(-8.2, BANK_TOP, 4.8), 0.77)
	_tree(Vector3(7.95, BANK_TOP, 5.65), 0.60)
	_build_landing()

	_building_details = true
	for index in range(11):
		var z := -5.9 + index * 1.19
		var x := _river_center(z) - 1.62 + (index * 7 % 13) * 0.24
		_box(Vector3(x, 0.016, z), Vector3(0.035, 0.009, 0.44), WATER.lightened(0.28))
	for index in range(18):
		var z := -6.15 + index * 0.7
		if absf(z - 0.7) < 1.0:
			continue
		var side := 1.0 if index % 2 == 0 else -1.0
		var edge := _bank_edge(z, side) + side * 0.16
		for blade in range(3):
			var reed := _box(Vector3(edge + blade * side * 0.08, 0.45 + blade * 0.04, z + blade * 0.09),
				Vector3(0.038, 0.28 + blade * 0.09, 0.04), Color("#70844d"))
			reed.rotation.z = (blade - 1) * 0.17
	_building_details = false


func _river_center(z: float) -> float:
	return sin((z - 0.70) * 0.40) * 1.43


func _bank_edge(z: float, side: float) -> float:
	return _river_center(z) + side * (2.16 + 0.30 * cos(z * 0.7))


func _build_bank(side: float) -> void:
	# Generate the top, the shore shelf and the outer clay cross-section as ribbons.
	var grass := SurfaceTool.new()
	var shoal := SurfaceTool.new()
	var wall := SurfaceTool.new()
	for tool: SurfaceTool in [grass, shoal, wall]:
		tool.begin(Mesh.PRIMITIVE_TRIANGLES)
	for segment in range(28):
		var near := lerpf(-6.7, 6.7, segment / 28.0)
		var far := lerpf(-6.7, 6.7, (segment + 1) / 28.0)
		var shore_near := Vector3(_bank_edge(near, side), BANK_TOP, near)
		var shore_far := Vector3(_bank_edge(far, side), BANK_TOP, far)
		var outer_near := Vector3(side * 9.25, BANK_TOP, near)
		var outer_far := Vector3(side * 9.25, BANK_TOP, far)
		_quad(grass, shore_near, outer_near, outer_far, shore_far)
		_quad(shoal, shore_near, shore_near + Vector3(-side * 0.28, -BANK_TOP + 0.02, 0),
			shore_far + Vector3(-side * 0.28, -BANK_TOP + 0.02, 0), shore_far)
		_quad(wall, outer_near, outer_near + Vector3.DOWN * 0.61,
			outer_far + Vector3.DOWN * 0.61, outer_far)
	for end: float in [-6.7, 6.7]:
		var edge := Vector3(_bank_edge(end, side), BANK_TOP, end)
		var rim := Vector3(side * 9.25, BANK_TOP, end)
		_quad(wall, edge, rim, rim + Vector3.DOWN * 0.61, edge + Vector3.DOWN * 0.61)
	_mesh(Vector3.ZERO, grass.commit(), FIELD)
	_mesh(Vector3.ZERO, shoal.commit(), Color("#a8a475"))
	_mesh(Vector3.ZERO, wall.commit(), SOIL)


func _quad(tool: SurfaceTool, a: Vector3, b: Vector3, c: Vector3, d: Vector3) -> void:
	var normal := (c - a).cross(b - a).normalized()
	if absf(normal.y) > 0.001 and normal.y < 0:
		for vertex: Vector3 in [a, c, b, a, d, c]:
			tool.set_normal(-normal)
			tool.add_vertex(vertex)
	else:
		for vertex: Vector3 in [a, b, c, a, c, d]:
			tool.set_normal(normal)
			tool.add_vertex(vertex)


func _build_landing() -> void:
	var position := Vector3(1.85, 0.19, 3.3)
	_box(position, Vector3(2.42, 0.14, 1.05), WOOD.lightened(0.10))
	for x: float in [0.69, 2.9]:
		for z: float in [2.85, 3.75]:
			_box(Vector3(x, 0.13, z), Vector3(0.14, 0.60, 0.14), WOOD)
	var hull := CylinderMesh.new()
	hull.radial_segments = 8
	hull.top_radius = 0.52
	hull.bottom_radius = 0.34
	hull.height = 0.27
	var vessel := _mesh(Vector3(0.02, 0.095, 3.7), hull, WOOD)
	vessel.scale = Vector3(0.92, 1.0, 2.13)
	_box(Vector3(0.02, 0.24, 3.7), Vector3(0.66, 0.045, 0.15), WALL)


func _house(base: Vector3, dimensions: Vector3, wall: Color, tiles: Color, granary := false) -> void:
	_box(base + Vector3(0, 0.05, 0), Vector3(dimensions.x + 0.065, 0.16, dimensions.z + 0.06), Color("#aa9778"))
	_box(base + Vector3(0, dimensions.y * 0.5, 0), dimensions, wall)
	var door := Vector3(0.66, 0.96, 0.047) if granary else Vector3(0.36, 0.62, 0.045)
	_box(base + Vector3(0, door.y * 0.5, dimensions.z * 0.5), door, WOOD)
	_box(base + Vector3(0, door.y + 0.045, dimensions.z * 0.52), Vector3(door.x + 0.11, 0.09, 0.085), WOOD.darkened(0.14))
	for side: float in [-1.0, 1.0]:
		var window := base + Vector3(side * dimensions.x * 0.31, dimensions.y * 0.67, dimensions.z * 0.504)
		_box(window, Vector3(0.22, 0.23, 0.04), WOOD.darkened(0.25))
		_box(window + Vector3(0, -0.12, 0.02), Vector3(0.29, 0.062, 0.09), WOOD)
	_box(base + Vector3(dimensions.x * 0.506, dimensions.y * 0.64, 0),
		Vector3(0.04, 0.24, 0.28), WOOD.darkened(0.27))
	if granary:
		for band in range(3):
			_box(base + Vector3(0.76, 0.29 + band * 0.16, dimensions.z * 0.508),
				Vector3(0.24, 0.024, 0.02), Color("#477d84"))
	var roof_height := 0.44
	var half_depth := dimensions.z * 0.62
	for side: float in [-1.0, 1.0]:
		var panel := _box(base + Vector3(0, dimensions.y + roof_height * 0.5, side * half_depth * 0.5),
			Vector3(dimensions.x + 0.22, 0.13, Vector2(half_depth, roof_height).length()), tiles)
		panel.rotation.x = side * atan2(roof_height, half_depth)
	_box(base + Vector3(0, dimensions.y + roof_height + 0.04, 0),
		Vector3(dimensions.x + 0.29, 0.11, 0.13), tiles.lightened(0.13))
	var chimney := _box(base + Vector3(dimensions.x * 0.28, dimensions.y + roof_height + 0.16, -dimensions.z * 0.2),
		Vector3(0.26, 0.42, 0.26), Color("#8c8173"))
	chimney.cast_shadow = GeometryInstance3D.SHADOW_CASTING_SETTING_ON
	var puff := SphereMesh.new()
	puff.radius = 0.14
	puff.height = 0.26
	_mesh(base + Vector3(dimensions.x * 0.28, dimensions.y + roof_height + 0.52, -dimensions.z * 0.2), puff, Color("#eef3f2"))
	var gable := PrismMesh.new()
	gable.size = Vector3(dimensions.z, roof_height, dimensions.x)
	var fill := _mesh(base + Vector3(0, dimensions.y + roof_height * 0.5, 0), gable, wall)
	fill.rotation.y = PI / 2.0


func _tree(base: Vector3, scale_factor: float) -> void:
	_box(base + Vector3.UP * 0.48 * scale_factor, Vector3(0.19, 0.96, 0.19) * scale_factor, WOOD)
	for offset: Vector3 in [Vector3(-0.44, 1.24, 0), Vector3(0.27, 1.4, 0.2), Vector3(0.05, 1.68, -0.26)]:
		var crown := SphereMesh.new()
		crown.radius = 0.63 * scale_factor
		crown.height = 1.12 * scale_factor
		crown.radial_segments = 7
		crown.rings = 4
		_mesh(base + offset * scale_factor, crown, Color("#3e7755").lightened(offset.y * 0.10))


func _box(at: Vector3, dimensions: Vector3, tint: Color) -> MeshInstance3D:
	var box := BoxMesh.new()
	box.size = dimensions
	return _mesh(at, box, tint)


func _mesh(at: Vector3, geometry: Mesh, tint: Color) -> MeshInstance3D:
	if not _materials.has(tint):
		var material := StandardMaterial3D.new()
		material.albedo_color = tint
		material.roughness = 1.0
		material.cull_mode = BaseMaterial3D.CULL_DISABLED
		_materials[tint] = material
	var item := MeshInstance3D.new()
	item.mesh = geometry
	item.material_override = _materials[tint]
	item.position = at
	var parent := _minor_details if _building_details else _study_geometry
	parent.add_child(item)
	return item
