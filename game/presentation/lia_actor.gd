extends Node3D

const SKIN := Color("#a46040")
const TUNIC := Color("#2a6f75")
const SCARF := Color("#e7b84c")
const HAIR := Color("#3c251d")
const BOOTS := Color("#463122")
const ROUTE := [
	Vector3(-4.9, 0.35, 0.7), Vector3(-2.7, 0.60, 0.7), Vector3(2.5, 0.60, 0.7),
	Vector3(3.4, 0.35, 0.7), Vector3(4.45, 0.35, 1.45), Vector3(5.3, 0.35, 1.45),
]

var _body := Node3D.new()
var _head := Node3D.new()
var _left_leg := Node3D.new()
var _right_leg := Node3D.new()
var _left_arm := Node3D.new()
var _right_arm := Node3D.new()
var _marker := MeshInstance3D.new()
var _route := Curve3D.new()


func _ready() -> void:
	for point: Vector3 in ROUTE:
		_route.add_point(point)
	_route.bake_interval = 0.08
	add_child(_body)

	var disc := CylinderMesh.new()
	disc.top_radius = 0.28
	disc.bottom_radius = 0.28
	disc.height = 0.012
	disc.radial_segments = 16
	var shadow_mesh := MeshInstance3D.new()
	shadow_mesh.mesh = disc
	shadow_mesh.position = Vector3(0, 0.006, 0)
	var shadow_mat := StandardMaterial3D.new()
	shadow_mat.albedo_color = Color(0.06, 0.12, 0.12, 0.34)
	shadow_mat.transparency = BaseMaterial3D.TRANSPARENCY_ALPHA
	shadow_mat.shading_mode = BaseMaterial3D.SHADING_MODE_UNSHADED
	shadow_mesh.material_override = shadow_mat
	shadow_mesh.cast_shadow = GeometryInstance3D.SHADOW_CASTING_SETTING_OFF
	add_child(shadow_mesh)

	# Tapered emerald traveler tunic + leather belt + buckle
	var tunic := CylinderMesh.new()
	tunic.top_radius = 0.175
	tunic.bottom_radius = 0.245
	tunic.height = 0.50
	tunic.radial_segments = 14
	_piece(_body, Vector3(0, 0.72, 0), tunic, TUNIC)

	var belt := CylinderMesh.new()
	belt.top_radius = 0.215
	belt.bottom_radius = 0.225
	belt.height = 0.075
	belt.radial_segments = 14
	_piece(_body, Vector3(0, 0.61, 0), belt, BOOTS)
	_block(_body, Vector3(0, 0.61, 0.21), Vector3(0.085, 0.065, 0.045), SCARF)

	# Golden neckerchief + shoulder drape
	var scarf_ring := CylinderMesh.new()
	scarf_ring.top_radius = 0.17
	scarf_ring.bottom_radius = 0.20
	scarf_ring.height = 0.11
	scarf_ring.radial_segments = 14
	_piece(_body, Vector3(0, 0.96, 0), scarf_ring, SCARF)
	_block(_body, Vector3(0.14, 0.89, -0.17), Vector3(0.12, 0.24, 0.08), SCARF.darkened(0.08))

	# Head, expressive eyes + catchlights, chestnut bun hair
	_body.add_child(_head)
	_head.position = Vector3(0, 1.00, 0)
	var neck := CylinderMesh.new()
	neck.top_radius = 0.075
	neck.bottom_radius = 0.085
	neck.height = 0.09
	_piece(_head, Vector3(0, 0.03, 0), neck, SKIN)

	var head_sphere := SphereMesh.new()
	head_sphere.radius = 0.23
	head_sphere.height = 0.46
	head_sphere.radial_segments = 16
	head_sphere.rings = 10
	_piece(_head, Vector3(0, 0.24, 0), head_sphere, SKIN)

	var hair_cap := SphereMesh.new()
	hair_cap.radius = 0.242
	hair_cap.height = 0.34
	hair_cap.radial_segments = 16
	hair_cap.rings = 8
	_piece(_head, Vector3(0, 0.32, -0.04), hair_cap, HAIR)
	var bun := SphereMesh.new()
	bun.radius = 0.13
	bun.height = 0.25
	bun.radial_segments = 12
	_piece(_head, Vector3(0, 0.28, -0.23), bun, HAIR)

	var eye := SphereMesh.new()
	eye.radius = 0.028
	eye.height = 0.068
	var glint := SphereMesh.new()
	glint.radius = 0.011
	glint.height = 0.022
	var cheek := SphereMesh.new()
	cheek.radius = 0.032
	cheek.height = 0.032
	for side: float in [-1.0, 1.0]:
		_piece(_head, Vector3(side * 0.08, 0.245, 0.206), eye, Color("#172124"), true)
		_piece(_head, Vector3(side * 0.086 + 0.008, 0.258, 0.226), glint, Color("#ffffff"), true)
		_piece(_head, Vector3(side * 0.138, 0.19, 0.175), cheek, SKIN.lerp(Color("#d86c5c"), 0.35))

	var nose := SphereMesh.new()
	nose.radius = 0.026
	nose.height = 0.045
	_piece(_head, Vector3(0, 0.21, 0.232), nose, SKIN.darkened(0.08))

	# Articulated arms carrying woven crate forward
	for arm_info: Array in [[_left_arm, -0.22], [_right_arm, 0.22]]:
		var pivot: Node3D = arm_info[0]
		_body.add_child(pivot)
		pivot.position = Vector3(float(arm_info[1]), 0.90, 0)
		pivot.rotation.x = -0.68
		var sleeve := CylinderMesh.new()
		sleeve.top_radius = 0.062
		sleeve.bottom_radius = 0.055
		sleeve.height = 0.27
		_piece(pivot, Vector3(0, -0.13, 0), sleeve, TUNIC)
		var hand := SphereMesh.new()
		hand.radius = 0.058
		hand.height = 0.116
		_piece(pivot, Vector3(0, -0.29, 0.02), hand, SKIN)

	_block(_body, Vector3(0, 0.67, 0.34), Vector3(0.40, 0.20, 0.28), Color("#aa7750"))
	for band in range(3):
		_block(_body, Vector3(0, 0.60 + band * 0.06, 0.485), Vector3(0.38, 0.018, 0.018), Color("#dfb078"))
	_block(_body, Vector3(0, 0.78, 0.34), Vector3(0.44, 0.048, 0.31), Color("#d39e62"))

	_leg(_left_leg, -0.11)
	_leg(_right_leg, 0.11)

	var ring := TorusMesh.new()
	ring.inner_radius = 0.30
	ring.outer_radius = 0.37
	ring.rings = 28
	ring.ring_segments = 8
	_marker.mesh = ring
	_marker.position.y = 0.025
	_marker.material_override = _material(SCARF, true)
	add_child(_marker)
	_marker.hide()


func update_pose(elapsed: float) -> void:
	var length := _route.get_baked_length()
	var path := fposmod(2.4 + elapsed * 1.1, length * 2)
	var going_back := path > length
	var travel := length * 2 - path if going_back else path
	position = _route.sample_baked(travel)
	var toward := _route.sample_baked(clampf(travel + (-0.08 if going_back else 0.08), 0, length))
	var direction := toward - position
	if Vector2(direction.x, direction.z).length_squared() > 0.0001:
		rotation.y = atan2(direction.x, direction.z)
	var step := sin(elapsed * 8.8)
	_left_leg.rotation.x = step * 0.45
	_right_leg.rotation.x = -step * 0.45
	_body.position.y = absf(step) * 0.035
	_head.rotation.y = sin(elapsed * 1.8) * 0.07


func set_selected(selected: bool) -> void:
	_marker.visible = selected


func _leg(pivot: Node3D, x: float) -> void:
	_body.add_child(pivot)
	pivot.position = Vector3(x, 0.48, 0)
	var trouser := CylinderMesh.new()
	trouser.top_radius = 0.078
	trouser.bottom_radius = 0.064
	trouser.height = 0.25
	_piece(pivot, Vector3(0, -0.125, 0), trouser, Color("#3e3129"))
	_block(pivot, Vector3(0, -0.34, 0.045), Vector3(0.135, 0.145, 0.22), BOOTS)
	var cuff := CylinderMesh.new()
	cuff.top_radius = 0.078
	cuff.bottom_radius = 0.078
	cuff.height = 0.055
	_piece(pivot, Vector3(0, -0.25, 0), cuff, Color("#6a4a33"))


func _block(parent: Node3D, at: Vector3, dimensions: Vector3, tint: Color) -> void:
	var block := BoxMesh.new()
	block.size = dimensions
	_piece(parent, at, block, tint)


func _piece(parent: Node3D, at: Vector3, geometry: Mesh, tint: Color, unshaded := false) -> MeshInstance3D:
	var item := MeshInstance3D.new()
	item.mesh = geometry
	item.material_override = _material(tint, unshaded)
	item.position = at
	parent.add_child(item)
	return item


func _material(tint: Color, unshaded := false) -> StandardMaterial3D:
	var surface := StandardMaterial3D.new()
	surface.albedo_color = tint
	surface.roughness = 0.85
	if unshaded:
		surface.shading_mode = BaseMaterial3D.SHADING_MODE_UNSHADED
	return surface
