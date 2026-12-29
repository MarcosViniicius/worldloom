class_name PowerVfx
extends Node3D

const MAX_ACTIVE := 18
const DURATION_FAST := 0.25
const DURATION_NORMAL := 1.05

var reduce_motion := false
var _pool: Array[MeshInstance3D] = []
var _active: Array[Dictionary] = []
var _materials: Dictionary[Color, StandardMaterial3D] = {}


func _process(delta: float) -> void:
	if _active.is_empty():
		return
	var index := _active.size() - 1
	while index >= 0:
		var item := _active[index]
		item.elapsed = float(item.elapsed) + delta
		var t := clampf(float(item.elapsed) / float(item.duration), 0.0, 1.0)
		var node: MeshInstance3D = item.node
		if t >= 1.0 or not is_instance_valid(node):
			_recycle(node)
			_active.remove_at(index)
		else:
			var kind := str(item.kind)
			var base_pos: Vector3 = item.origin
			var base_scale: Vector3 = item.base_scale
			if kind == "rise":
				node.position = base_pos + Vector3.UP * (t * 0.9)
				node.scale = base_scale * (1.0 - t * 0.5)
			elif kind == "fall":
				node.position = base_pos + Vector3.UP * ((1.0 - t) * 1.3)
				node.scale = base_scale * (0.8 + t * 0.4)
			elif kind == "ring":
				var spread := 1.0 + t * float(item.spread)
				node.scale = Vector3(base_scale.x * spread, base_scale.y * (1.0 - t * 0.7), base_scale.z * spread)
			else:
				node.scale = base_scale * (1.0 - t * 0.6)
			var mat := node.material_override as StandardMaterial3D
			if mat != null:
				mat.albedo_color.a = clampf(1.0 - t, 0.0, 0.9)
		index -= 1


func spawn(kind: String, world_pos: Vector3, radius_cells: int = 1) -> void:
	if reduce_motion:
		return
	var span := clampf(0.35 + radius_cells * 0.24, 0.35, 2.6)
	match kind:
		"rain":
			_emit_piece("fall", world_pos + Vector3(0, 0.15, 0), Vector3(span * 1.4, 0.18, span * 1.4), Color(0.28, 0.66, 0.85, 0.55), DURATION_NORMAL, 1.0, true)
			_emit_piece("ring", world_pos + Vector3(0, 0.05, 0), Vector3(span, 0.05, span), Color(0.45, 0.82, 0.92, 0.75), DURATION_NORMAL, 0.6)
		"sun":
			_emit_piece("rise", world_pos + Vector3(0, 0.1, 0), Vector3(span * 0.9, 1.2, span * 0.9), Color(0.98, 0.80, 0.28, 0.55), DURATION_NORMAL, 1.0, true)
		"drought":
			_emit_piece("ring", world_pos + Vector3(0, 0.06, 0), Vector3(span, 0.08, span), Color(0.84, 0.56, 0.22, 0.72), DURATION_NORMAL, 0.5)
		"flood":
			_emit_piece("ring", world_pos + Vector3(0, 0.06, 0), Vector3(span, 0.08, span), Color(0.22, 0.56, 0.68, 0.78), DURATION_NORMAL, 0.8)
		"lightning":
			_emit_piece("flash", world_pos + Vector3(0, 0.95, 0), Vector3(0.14, 1.9, 0.14), Color(1.0, 0.95, 0.55, 0.95), DURATION_FAST, 1.0, true)
			_emit_piece("ring", world_pos + Vector3(0, 0.06, 0), Vector3(0.45, 0.08, 0.45), Color(0.92, 0.42, 0.18, 0.85), 0.65, 1.4)
		"meteor":
			_emit_piece("fall", world_pos + Vector3(0, 0.4, 0), Vector3(0.45, 0.85, 0.45), Color(0.96, 0.48, 0.18, 0.95), 0.55, 1.0, true)
			_emit_piece("ring", world_pos + Vector3(0, 0.08, 0), Vector3(1.1, 0.12, 1.1), Color(0.94, 0.62, 0.24, 0.88), DURATION_NORMAL, 1.2)
		"quake":
			_emit_piece("ring", world_pos + Vector3(0, 0.06, 0), Vector3(span, 0.10, span), Color(0.58, 0.44, 0.30, 0.82), 0.85, 1.0)
		"frost":
			_emit_piece("ring", world_pos + Vector3(0, 0.06, 0), Vector3(span, 0.06, span), Color(0.65, 0.88, 0.98, 0.80), DURATION_NORMAL, 0.7)
		"inspire":
			_emit_piece("rise", world_pos + Vector3(0, 0.35, 0), Vector3(0.32, 0.32, 0.32), Color(0.96, 0.78, 0.24, 0.9), 0.9, 1.0)
		"heal":
			_emit_piece("rise", world_pos + Vector3(0, 0.35, 0), Vector3(0.32, 0.32, 0.32), Color(0.32, 0.82, 0.52, 0.9), 0.9, 1.0)
		_:
			_emit_piece("ring", world_pos + Vector3(0, 0.05, 0), Vector3(span * 0.6, 0.05, span * 0.6), Color(0.94, 0.90, 0.75, 0.7), 0.45, 0.4)


func clear_all() -> void:
	for item in _active:
		_recycle(item.node)
	_active.clear()


func _emit_piece(anim_kind: String, origin: Vector3, base_scale: Vector3, tint: Color, duration: float, spread: float, cylinder := false) -> void:
	if _active.size() >= MAX_ACTIVE:
		var oldest: Dictionary = _active.pop_front()
		_recycle(oldest.node)
	var node := _acquire(cylinder)
	var mat := StandardMaterial3D.new()
	mat.albedo_color = tint
	mat.transparency = BaseMaterial3D.TRANSPARENCY_ALPHA
	mat.shading_mode = BaseMaterial3D.SHADING_MODE_UNSHADED
	node.material_override = mat
	node.position = origin
	node.scale = base_scale
	node.show()
	_active.append({
		"node": node,
		"kind": anim_kind,
		"origin": origin,
		"base_scale": base_scale,
		"duration": duration,
		"spread": spread,
		"elapsed": 0.0,
	})


func _acquire(cylinder: bool) -> MeshInstance3D:
	var node: MeshInstance3D = _pool.pop_back() if not _pool.is_empty() else MeshInstance3D.new()
	if node.get_parent() == null:
		add_child(node)
	if cylinder:
		var cyl := CylinderMesh.new()
		cyl.top_radius = 0.5
		cyl.bottom_radius = 0.5
		cyl.height = 1.0
		cyl.radial_segments = 10
		node.mesh = cyl
	else:
		var ring := TorusMesh.new()
		ring.inner_radius = 0.38
		ring.outer_radius = 0.5
		ring.rings = 14
		ring.ring_segments = 6
		node.mesh = ring
	return node


func _recycle(node: MeshInstance3D) -> void:
	if is_instance_valid(node):
		node.hide()
		_pool.append(node)
