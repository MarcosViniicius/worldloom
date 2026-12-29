extends Control

signal cell_selected(cell: Vector2i)

const Terrain = preload("res://sim/world/valley_terrain.gd")
const Draft = preload("res://sim/world/valley_draft.gd")
const WATER := Color("#397f89")
const FIELD := Color("#9eba72")
const HIGH_FIELD := Color("#c4bd85")
const WOODLAND := Color("#387256")
const ACTION := Color("#fff6e4")

var _map: Texture2D
var _draft: Draft
var _cell := Vector2i(32, 26)
var _brush: Array[Vector2i] = []
var _valid := true
var _blocked: Array[Vector2i] = []


func _ready() -> void:
	focus_mode = Control.FOCUS_ALL
	mouse_filter = Control.MOUSE_FILTER_STOP
	resized.connect(queue_redraw)
	focus_entered.connect(queue_redraw)
	focus_exited.connect(queue_redraw)


func render(draft: Draft) -> void:
	_draft = draft
	var image := Image.create_empty(Terrain.SIZE, Terrain.SIZE, false, Image.FORMAT_RGB8)
	for y in range(Terrain.SIZE):
		for x in range(Terrain.SIZE):
			var index := y * Terrain.SIZE + x
			var color := HIGH_FIELD if draft.terrain.elevation[index] == 2 else FIELD
			match draft.terrain.tiles[index]:
				Terrain.Tile.WATER:
					color = WATER
				Terrain.Tile.WOODLAND:
					color = WOODLAND
			image.set_pixel(x, y, color)
	_map = ImageTexture.create_from_image(image)
	texture_filter = CanvasItem.TEXTURE_FILTER_NEAREST
	queue_redraw()


func highlight(cell: Vector2i, brush: Array[Vector2i], valid: bool, blocked: Array[Vector2i]) -> void:
	_cell = cell
	_brush = brush
	_valid = valid
	_blocked = blocked
	queue_redraw()


func _gui_input(event: InputEvent) -> void:
	if event is InputEventMouseButton and event.button_index == MOUSE_BUTTON_LEFT and event.pressed:
		var rect := _map_rect()
		if rect.has_point(event.position):
			var fraction: Vector2 = (event.position - rect.position) / rect.size
			cell_selected.emit(Vector2i(fraction * Terrain.SIZE))
		accept_event()
	elif event is InputEventKey and event.pressed:
		var offset := Vector2i.ZERO
		match event.keycode:
			KEY_UP: offset.y = -1
			KEY_DOWN: offset.y = 1
			KEY_LEFT: offset.x = -1
			KEY_RIGHT: offset.x = 1
		if offset != Vector2i.ZERO:
			cell_selected.emit((_cell + offset).clamp(Vector2i.ZERO, Vector2i.ONE * (Terrain.SIZE - 1)))
			accept_event()


func _draw() -> void:
	if _map == null or _draft == null:
		return
	var rect := _map_rect()
	var step := rect.size.x / Terrain.SIZE
	draw_texture_rect(_map, rect, false)
	for point in _brush:
		var origin := rect.position + Vector2(point) * step
		var blocked := point in _blocked or (not _valid and _blocked.is_empty())
		draw_rect(Rect2(origin, Vector2.ONE * step),
			Color(0.90, 0.48, 0.21, 0.68) if blocked else Color(0.94, 0.98, 0.80, 0.63))
		if blocked:
			draw_line(origin + Vector2(0, step), origin + Vector2(step, 0), Color("#612a1d"), 1.2)
	if _draft.settlement != Draft.NO_CELL:
		var town := rect.position + Vector2(_draft.settlement) * step + Vector2.ONE * step * 0.5
		draw_circle(town, maxf(3, step * 1.7), Color("#00685f"))
		draw_circle(town, maxf(1.5, step * 0.8), ACTION)
	draw_rect(Rect2(rect.position + Vector2(_cell) * step, Vector2.ONE * step), Color("#182f30"), false, 1.0)
	if has_focus():
		draw_rect(rect.grow(2), Color("#005991"), false, 2.0)


func _map_rect() -> Rect2:
	var edge := minf(size.x, size.y)
	var frame := Vector2.ONE * edge
	return Rect2((size - frame) * 0.5, frame)
