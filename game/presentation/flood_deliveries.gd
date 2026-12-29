extends Node3D

const ORIGIN := Vector3(-5.95, 0.52, 1.23)
const ROUTES := [
	[ORIGIN, Vector3(-4.65, 0.45, 0.7), Vector3(-4.43, 0.44, -0.87)],
	[ORIGIN, Vector3(-5.48, 0.43, 0.7), Vector3(-6.65, 0.44, -2.76)],
	[ORIGIN, Vector3(-2.63, 0.64, 0.7), Vector3(2.53, 0.64, 0.7),
		Vector3(4.82, 0.45, 0.7), Vector3(4.92, 0.44, 1.61)],
]

var _crates: Array[MeshInstance3D] = []
var _paths: Array[Curve3D] = []
var _animation: Tween


func _ready() -> void:
	var mesh := BoxMesh.new()
	mesh.size = Vector3(0.31, 0.23, 0.28)
	var paint := StandardMaterial3D.new()
	paint.albedo_color = Color("#e7b84c")
	paint.roughness = 0.98
	for route: Array in ROUTES:
		var path := Curve3D.new()
		for point: Vector3 in route:
			path.add_point(point)
		_paths.append(path)
		var crate := MeshInstance3D.new()
		crate.mesh = mesh
		crate.material_override = paint
		add_child(crate)
		crate.hide()
		_crates.append(crate)


func play(report: Dictionary) -> void:
	if int(report.get("released", 0)) <= 0:
		return
	clear()
	_animation = create_tween().set_parallel()
	for index in range(_crates.size()):
		if int(report.reserve_by_household[index]) <= 0:
			continue
		var crate := _crates[index]
		var route := _paths[index]
		crate.position = ORIGIN
		crate.show()
		_animation.tween_method(_place.bind(crate, route), 0.0, route.get_baked_length(), 1.2)
	_animation.chain().tween_callback(clear)


func clear() -> void:
	if _animation and _animation.is_running():
		_animation.kill()
	for crate in _crates:
		crate.hide()


func _place(distance: float, crate: MeshInstance3D, route: Curve3D) -> void:
	crate.position = route.sample_baked(distance)
