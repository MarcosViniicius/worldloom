extends Node3D

var person_id: int = 1
var profile: Dictionary = {}
var routine_start := Vector3.ZERO
var routine_end := Vector3.ZERO

var _figure := Node3D.new()
var _torso := Node3D.new()
var _head := Node3D.new()
var _left_arm := Node3D.new()
var _right_arm := Node3D.new()
var _left_leg := Node3D.new()
var _right_leg := Node3D.new()
var _marker := MeshInstance3D.new()
var _star := MeshInstance3D.new()
var _materials: Dictionary[Color, StandardMaterial3D] = {}


func _ready() -> void:
	add_child(_figure)
	var cloth_palette := [Color("#2f787d"), Color("#b8583f"), Color("#568259"), Color("#c88a1e")]
	var tint: Color = cloth_palette[person_id % cloth_palette.size()]
	if profile.has("outfit"):
		tint = cloth_palette[clampi(int(profile.outfit), 0, cloth_palette.size() - 1)]
	var skin_palette := [Color("#6e422d"), Color("#b77850"), Color("#e0a886"), Color("#8d583a")]
	var skin: Color = skin_palette[person_id % skin_palette.size()]
	var hair_palette := [Color("#2a1d19"), Color("#4b3022"), Color("#8b532f"), Color("#c59a5b")]
	var hair: Color = hair_palette[(person_id * 3) % hair_palette.size()]
	var age := int(profile.get("age", 24))
	var figure_scale := 0.56 if age < 6 else (0.76 if age < 16 else 1.0)
	_figure.scale = Vector3.ONE * figure_scale

	# Soft ground contact shadow disc
	var disc := CylinderMesh.new()
	disc.top_radius = 0.24
	disc.bottom_radius = 0.24
	disc.height = 0.01
	disc.radial_segments = 14
	var shadow_mesh := MeshInstance3D.new()
	shadow_mesh.mesh = disc
	shadow_mesh.position = Vector3(0, 0.006, 0)
	var shadow_mat := StandardMaterial3D.new()
	shadow_mat.albedo_color = Color(0.06, 0.12, 0.12, 0.34)
	shadow_mat.transparency = BaseMaterial3D.TRANSPARENCY_ALPHA
	shadow_mat.shading_mode = BaseMaterial3D.SHADING_MODE_UNSHADED
	shadow_mesh.material_override = shadow_mat
	shadow_mesh.cast_shadow = GeometryInstance3D.SHADOW_CASTING_SETTING_OFF
	_figure.add_child(shadow_mesh)

	_figure.add_child(_torso)
	_torso.position = Vector3(0, 0.44, 0)

	# Articulated hips -> legs -> cuffed leather boots
	_build_leg(_left_leg, -0.095, tint.darkened(0.45))
	_build_leg(_right_leg, 0.095, tint.darkened(0.45))

	# Tapered jacket/tunic + belt + brass buckle + collar
	var tunic := CylinderMesh.new()
	tunic.top_radius = 0.145
	tunic.bottom_radius = 0.205
	tunic.height = 0.40
	tunic.radial_segments = 12
	_mesh_on(_torso, tunic, Vector3(0, 0.20, 0), tint)

	var pants_trim := CylinderMesh.new()
	pants_trim.top_radius = 0.16
	pants_trim.bottom_radius = 0.16
	pants_trim.height = 0.07
	pants_trim.radial_segments = 12
	_mesh_on(_torso, pants_trim, Vector3(0, 0.03, 0), tint.darkened(0.25))

	var belt := CylinderMesh.new()
	belt.top_radius = 0.185
	belt.bottom_radius = 0.19
	belt.height = 0.065
	belt.radial_segments = 12
	_mesh_on(_torso, belt, Vector3(0, 0.11, 0), Color("#4f3524"))

	var buckle := BoxMesh.new()
	buckle.size = Vector3(0.07, 0.055, 0.04)
	_mesh_on(_torso, buckle, Vector3(0, 0.11, 0.18), Color("#dfb04a"), false, true)

	var collar := CylinderMesh.new()
	collar.top_radius = 0.135
	collar.bottom_radius = 0.165
	collar.height = 0.075
	collar.radial_segments = 12
	_mesh_on(_torso, collar, Vector3(0, 0.39, 0), Color("#efe6d2") if person_id % 2 == 0 else Color("#d9a34a"))

	# Vocation chest gear & master cape
	var vocation := int(profile.get("vocation", 0))
	var role_str := str(profile.get("role", ""))
	if age < 16:
		var pack := BoxMesh.new()
		pack.size = Vector3(0.22, 0.24, 0.12)
		_mesh_on(_torso, pack, Vector3(0, 0.22, -0.17), Color("#8c5e3c"))
	elif vocation == 2 or "craft" in role_str or "potter" in role_str or "builder" in role_str:
		var apron := BoxMesh.new()
		apron.size = Vector3(0.22, 0.32, 0.04)
		_mesh_on(_torso, apron, Vector3(0, 0.17, 0.165), Color("#634430"))
	elif int(profile.get("craft_xp", 0)) >= 120:
		var cape := BoxMesh.new()
		cape.size = Vector3(0.28, 0.36, 0.04)
		_mesh_on(_torso, cape, Vector3(0, 0.21, -0.16), Color("#00685f"))

	# Articulated arms + hands + vocation tool
	_build_arm(_left_arm, -0.195, tint, skin, 0)
	_build_arm(_right_arm, 0.195, tint, skin, vocation if age >= 16 else 0)

	# Expressive stylized head + eyes + catchlights + hair/hats
	_torso.add_child(_head)
	_head.position = Vector3(0, 0.44, 0)
	var neck := CylinderMesh.new()
	neck.top_radius = 0.065
	neck.bottom_radius = 0.075
	neck.height = 0.08
	neck.radial_segments = 8
	_mesh_on(_head, neck, Vector3(0, 0.02, 0), skin)

	var skull := SphereMesh.new()
	skull.radius = 0.205
	skull.height = 0.41
	skull.radial_segments = 14
	skull.rings = 8
	_mesh_on(_head, skull, Vector3(0, 0.21, 0), skin)

	# Eyes, white catchlights & soft blush cheeks
	var eye_mesh := SphereMesh.new()
	eye_mesh.radius = 0.026
	eye_mesh.height = 0.062
	eye_mesh.radial_segments = 8
	eye_mesh.rings = 4
	var glint_mesh := SphereMesh.new()
	glint_mesh.radius = 0.010
	glint_mesh.height = 0.020
	glint_mesh.radial_segments = 6
	glint_mesh.rings = 3
	var cheek_mesh := SphereMesh.new()
	cheek_mesh.radius = 0.028
	cheek_mesh.height = 0.028
	cheek_mesh.radial_segments = 6
	cheek_mesh.rings = 3
	var blush := skin.lerp(Color("#d86c5c"), 0.35)
	for side: float in [-1.0, 1.0]:
		_mesh_on(_head, eye_mesh, Vector3(side * 0.072, 0.215, 0.184), Color("#172124"), true)
		_mesh_on(_head, glint_mesh, Vector3(side * 0.078 + 0.008, 0.228, 0.202), Color("#ffffff"), true)
		_mesh_on(_head, cheek_mesh, Vector3(side * 0.125, 0.165, 0.158), blush)

	# Nose
	var nose := SphereMesh.new()
	nose.radius = 0.024
	nose.height = 0.042
	nose.radial_segments = 8
	nose.rings = 4
	_mesh_on(_head, nose, Vector3(0, 0.185, 0.208), skin.darkened(0.08))

	# Distinct Hairstyles & Vocation Hats
	_build_hair_and_hat(hair, tint, vocation, role_str, age)

	# Crisp selection glow ring & favorite gem
	var ring := TorusMesh.new()
	ring.inner_radius = 0.27
	ring.outer_radius = 0.34
	ring.rings = 24
	ring.ring_segments = 6
	_marker.mesh = ring
	_marker.position.y = 0.025
	_marker.material_override = _material(Color("#ffd166"), true)
	add_child(_marker)
	_marker.hide()

	var star_mesh := SphereMesh.new()
	star_mesh.radius = 0.08
	star_mesh.height = 0.22
	star_mesh.radial_segments = 4
	star_mesh.rings = 2
	_star.mesh = star_mesh
	_star.position.y = 1.32 * figure_scale
	_star.material_override = _material(Color("#ffd166"), true)
	add_child(_star)
	_star.visible = bool(profile.get("favorite", false))
	update_pose(0.0)


func _build_leg(pivot: Node3D, x: float, trousers: Color) -> void:
	_figure.add_child(pivot)
	pivot.position = Vector3(x, 0.44, 0)
	var leg := CylinderMesh.new()
	leg.top_radius = 0.068
	leg.bottom_radius = 0.056
	leg.height = 0.24
	leg.radial_segments = 10
	_mesh_on(pivot, leg, Vector3(0, -0.12, 0), trousers)
	var boot := BoxMesh.new()
	boot.size = Vector3(0.115, 0.13, 0.18)
	_mesh_on(pivot, boot, Vector3(0, -0.31, 0.035), Color("#463122"))
	var cuff := CylinderMesh.new()
	cuff.top_radius = 0.068
	cuff.bottom_radius = 0.068
	cuff.height = 0.05
	cuff.radial_segments = 10
	_mesh_on(pivot, cuff, Vector3(0, -0.23, 0), Color("#6a4a33"))


func _build_arm(pivot: Node3D, x: float, sleeve: Color, skin: Color, tool_vocation: int) -> void:
	_torso.add_child(pivot)
	pivot.position = Vector3(x, 0.35, 0)
	var sleeve_mesh := CylinderMesh.new()
	sleeve_mesh.top_radius = 0.056
	sleeve_mesh.bottom_radius = 0.048
	sleeve_mesh.height = 0.23
	sleeve_mesh.radial_segments = 10
	_mesh_on(pivot, sleeve_mesh, Vector3(0, -0.11, 0), sleeve)
	var hand := SphereMesh.new()
	hand.radius = 0.052
	hand.height = 0.104
	hand.radial_segments = 8
	hand.rings = 5
	_mesh_on(pivot, hand, Vector3(0, -0.25, 0.015), skin)
	if tool_vocation == 1:
		var handle := CylinderMesh.new()
		handle.top_radius = 0.018
		handle.bottom_radius = 0.018
		handle.height = 0.44
		handle.radial_segments = 6
		_mesh_on(pivot, handle, Vector3(0, -0.24, 0.11), Color("#7d5638"))
		var blade := BoxMesh.new()
		blade.size = Vector3(0.08, 0.03, 0.09)
		_mesh_on(pivot, blade, Vector3(0, -0.04, 0.14), Color("#94a3a8"))
	elif tool_vocation == 2:
		var haft := CylinderMesh.new()
		haft.top_radius = 0.018
		haft.bottom_radius = 0.018
		haft.height = 0.26
		haft.radial_segments = 6
		_mesh_on(pivot, haft, Vector3(0, -0.24, 0.10), Color("#7d5638"))
		var hammer := BoxMesh.new()
		hammer.size = Vector3(0.075, 0.07, 0.12)
		_mesh_on(pivot, hammer, Vector3(0, -0.14, 0.12), Color("#6f7b82"))
	elif tool_vocation == 3:
		var staff := CylinderMesh.new()
		staff.top_radius = 0.018
		staff.bottom_radius = 0.018
		staff.height = 0.46
		staff.radial_segments = 6
		_mesh_on(pivot, staff, Vector3(0, -0.20, 0.09), Color("#7d5638"))
		var orb := SphereMesh.new()
		orb.radius = 0.045
		orb.height = 0.09
		_mesh_on(pivot, orb, Vector3(0, 0.05, 0.09), Color("#ffd166"), true)


func _build_hair_and_hat(hair: Color, tint: Color, vocation: int, role_str: String, age: int) -> void:
	var cap := SphereMesh.new()
	cap.radius = 0.215
	cap.height = 0.30
	cap.radial_segments = 14
	cap.rings = 6
	_mesh_on(_head, cap, Vector3(0, 0.29, -0.035), hair)
	var style := person_id % 4
	if style == 1:
		var bun := SphereMesh.new()
		bun.radius = 0.115
		bun.height = 0.22
		bun.radial_segments = 10
		_mesh_on(_head, bun, Vector3(0, 0.25, -0.21), hair)
	elif style == 2:
		var back := BoxMesh.new()
		back.size = Vector3(0.32, 0.24, 0.14)
		_mesh_on(_head, back, Vector3(0, 0.16, -0.16), hair)
	if age >= 16 and (vocation == 1 or "grower" in role_str):
		var brim := CylinderMesh.new()
		brim.top_radius = 0.34
		brim.bottom_radius = 0.36
		brim.height = 0.035
		brim.radial_segments = 16
		_mesh_on(_head, brim, Vector3(0, 0.36, -0.01), Color("#dfb667"))
		var crown := CylinderMesh.new()
		crown.top_radius = 0.16
		crown.bottom_radius = 0.21
		crown.height = 0.13
		crown.radial_segments = 14
		_mesh_on(_head, crown, Vector3(0, 0.43, -0.01), Color("#d4a44e"))
		var ribbon := CylinderMesh.new()
		ribbon.top_radius = 0.215
		ribbon.bottom_radius = 0.215
		ribbon.height = 0.035
		ribbon.radial_segments = 14
		_mesh_on(_head, ribbon, Vector3(0, 0.385, -0.01), tint)
	elif age >= 16 and (vocation == 3 or "caregiver" in role_str or "baker" in role_str):
		var beret := CylinderMesh.new()
		beret.top_radius = 0.235
		beret.bottom_radius = 0.19
		beret.height = 0.11
		beret.radial_segments = 14
		_mesh_on(_head, beret, Vector3(0.02, 0.38, -0.03), tint.lightened(0.18))
	elif age < 16:
		var hood := SphereMesh.new()
		hood.radius = 0.215
		hood.height = 0.24
		hood.radial_segments = 12
		_mesh_on(_head, hood, Vector3(0, 0.35, -0.02), tint.lightened(0.1))


func update_pose(elapsed: float) -> void:
	var progress := fposmod(elapsed * 0.24 + person_id * 0.39, 2.0)
	var returning := progress > 1.0
	position = routine_start.lerp(routine_end, 2.0 - progress if returning else progress)
	var direction := routine_end - routine_start
	if returning:
		direction = -direction
	if Vector2(direction.x, direction.z).length_squared() > 0.0001:
		rotation.y = atan2(direction.x, direction.z)
	var walk := elapsed * 8.2 + float(person_id)
	var swing := sin(walk) * 0.48
	_left_leg.rotation.x = swing
	_right_leg.rotation.x = -swing
	_left_arm.rotation.x = -swing * 0.85
	_right_arm.rotation.x = swing * 0.72
	_torso.position.y = 0.44 + absf(sin(walk)) * 0.032
	_head.rotation.y = sin(elapsed * 1.4 + float(person_id)) * 0.08


func set_selected(selected: bool) -> void:
	_marker.visible = selected


func set_favorite(favored: bool) -> void:
	_star.visible = favored


func _mesh_on(parent: Node3D, shape: Mesh, at: Vector3, tint: Color, unshaded := false, metal := false) -> MeshInstance3D:
	var item := MeshInstance3D.new()
	item.mesh = shape
	item.position = at
	item.material_override = _material(tint, unshaded, metal)
	parent.add_child(item)
	return item


func _material(tint: Color, unshaded := false, metal := false) -> StandardMaterial3D:
	if unshaded or metal:
		var special := StandardMaterial3D.new()
		special.albedo_color = tint
		if unshaded:
			special.shading_mode = BaseMaterial3D.SHADING_MODE_UNSHADED
		if metal:
			special.metallic = 0.55
			special.roughness = 0.35
		return special
	if not _materials.has(tint):
		var surface := StandardMaterial3D.new()
		surface.albedo_color = tint
		surface.roughness = 0.85
		_materials[tint] = surface
	return _materials[tint]
