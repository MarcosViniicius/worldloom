extends Camera3D

signal tapped(at: Vector2)
signal scale_changed(index: int)
signal tracking_changed(active: bool)

# Vertical field size in landscape and horizontal field size in portrait.
const SCALES := [15.5, 10.2, 5.8, 2.9]
const DRAG_THRESHOLD := 8.0
const GROUND_HEIGHT := 0.34
const LANDSCAPE_FRAMING := 0.105

var focus := Vector3.ZERO
var follows: Node3D = null
var _scale := 0
var _touches: Dictionary[int, Vector2] = {}
var _gesture_start := Vector2.ZERO
var _dragging := false
var _pinched := false
var _mouse_held := false
var _story_layout := false


func _ready() -> void:
	resize_view()
	get_viewport().size_changed.connect(resize_view)


func _process(_delta: float) -> void:
	if is_instance_valid(follows):
		focus = follows.global_position
		_apply_view()


func _notification(what: int) -> void:
	if what == NOTIFICATION_APPLICATION_PAUSED or what == NOTIFICATION_APPLICATION_FOCUS_OUT:
		_cancel_gesture()


func resize_view() -> void:
	_cancel_gesture()
	var rect := get_viewport().get_visible_rect()
	keep_aspect = KEEP_WIDTH if rect.size.x < rect.size.y else KEEP_HEIGHT
	_apply_view()


func _apply_view() -> void:
	var wide := keep_aspect == KEEP_HEIGHT
	var inclination := lerpf(46.0, 34.0, inverse_lerp(SCALES[0], SCALES[-1], size))
	rotation_degrees = Vector3(-inclination, 35, 0)
	position = focus + basis.z * 28.0
	h_offset = size * LANDSCAPE_FRAMING if wide else 0.0
	v_offset = -size * (0.16 if _story_layout else 0.02) if not wide else 0.0


func set_story_layout(active: bool) -> void:
	_story_layout = active
	_apply_view()


func set_view_scale(index: int) -> void:
	var next := clampi(index, 0, SCALES.size() - 1)
	size = SCALES[next]
	_set_scale_label(next)
	_apply_view()


func step_scale(direction: int) -> void:
	set_view_scale(_scale + direction)


func overview() -> void:
	_stop_following()
	focus = Vector3.ZERO
	set_view_scale(0)


func show_place(at: Vector3) -> void:
	_stop_following()
	focus = at
	set_view_scale(2)


func start_following(target: Node3D) -> void:
	follows = target
	focus = target.global_position
	set_view_scale(3)
	tracking_changed.emit(true)


func stop_following() -> void:
	_stop_following()


func _stop_following() -> void:
	if follows == null:
		return
	follows = null
	tracking_changed.emit(false)


func _unhandled_input(event: InputEvent) -> void:
	if event is InputEventScreenTouch:
		touch(event.index, event.position, event.pressed, event.canceled)
	elif event is InputEventScreenDrag:
		drag_touch(event.index, event.position)
	elif event is InputEventMouseButton and not OS.has_feature("mobile"):
		if event.button_index == MOUSE_BUTTON_LEFT:
			_mouse_held = event.pressed
			touch(-1, event.position, event.pressed)
		elif event.pressed and event.button_index in [MOUSE_BUTTON_WHEEL_UP, MOUSE_BUTTON_WHEEL_DOWN]:
			var ratio := 1.2 if event.button_index == MOUSE_BUTTON_WHEEL_UP else 1.0 / 1.2
			_zoom_at(ratio, event.position, event.position)
	elif event is InputEventMouseMotion and _mouse_held:
		drag_touch(-1, event.position)


func _input(event: InputEvent) -> void:
	# Finish a world gesture even if the finger is lifted over a HUD button.
	if event is InputEventScreenTouch and not event.pressed and _touches.has(event.index):
		touch(event.index, event.position, false, event.canceled)
		get_viewport().set_input_as_handled()
	elif event is InputEventMouseButton and not event.pressed and event.button_index == MOUSE_BUTTON_LEFT:
		if _mouse_held:
			_mouse_held = false
			touch(-1, event.position, false)
			get_viewport().set_input_as_handled()


func touch(index: int, at: Vector2, pressed: bool, canceled := false) -> void:
	if canceled:
		_cancel_gesture()
		return
	if pressed:
		if _touches.is_empty():
			_gesture_start = at
			_dragging = false
			_pinched = false
		_touches[index] = at
		if _touches.size() > 1:
			_pinched = true
		return
	if not _touches.has(index):
		return
	_touches.erase(index)
	if not _dragging and not _pinched and _touches.is_empty() and at.distance_to(_gesture_start) < DRAG_THRESHOLD:
		tapped.emit(at)


func drag_touch(index: int, at: Vector2) -> void:
	if not _touches.has(index):
		return
	var before := _touches[index]
	var fingers := _touches.keys()
	_touches[index] = at
	if fingers.size() >= 2:
		var first := fingers[0] as int
		var second := fingers[1] as int
		if index != first and index != second:
			return
		var other := _touches[second if index == first else first]
		var previous_gap := before.distance_to(other)
		if previous_gap >= 4.0:
			_zoom_at(at.distance_to(other) / previous_gap, (before + other) * 0.5, (at + other) * 0.5)
	elif not _pinched and (_dragging or at.distance_to(_gesture_start) >= DRAG_THRESHOLD):
		_pan_from(before, at)
		_dragging = true


func _pan_from(before: Vector2, after: Vector2) -> void:
	_stop_following()
	focus += ground_at(before) - ground_at(after)
	_clamp_focus()
	_apply_view()


func _zoom_at(ratio: float, before: Vector2, after: Vector2) -> void:
	_stop_following()
	var anchor := ground_at(before)
	size = clampf(size / maxf(ratio, 0.01), SCALES[-1], SCALES[0])
	_apply_view()
	focus += anchor - ground_at(after)
	_clamp_focus()
	_apply_view()
	for index in range(SCALES.size() - 1):
		if size >= sqrt(SCALES[index] * SCALES[index + 1]):
			_set_scale_label(index)
			return
	_set_scale_label(SCALES.size() - 1)


func ground_at(at: Vector2) -> Vector3:
	var origin := project_ray_origin(at)
	var direction := project_ray_normal(at)
	return origin + direction * ((GROUND_HEIGHT - origin.y) / direction.y)


func _clamp_focus() -> void:
	focus.x = clampf(focus.x, -9.5, 9.5)
	focus.z = clampf(focus.z, -7.0, 7.0)


func _set_scale_label(index: int) -> void:
	if index != _scale:
		_scale = index
		scale_changed.emit(index)


func _cancel_gesture() -> void:
	_touches.clear()
	_mouse_held = false
	_dragging = false
	_pinched = false
