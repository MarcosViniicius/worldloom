extends PanelContainer

signal close_requested
signal draft_changed(draft: Draft)
signal explore_requested(draft: Draft)
signal family_requested
signal launch_requested(draft: Draft)

const UIStyle = preload("res://ui/ui_style.gd")
const Terrain = preload("res://sim/world/valley_terrain.gd")
const Draft = preload("res://sim/world/valley_draft.gd")
const MapPreview = preload("res://ui/valley_preview.gd")
enum Tool { LAND, WATER, WOODLAND, FOUND, RAISE, LOWER, LEVEL }
const TOOL_KEYS := ["editor.land", "editor.water", "editor.woodland", "editor.found",
	"editor.raise", "editor.lower", "editor.level"]
const CATEGORIES := [
	[Tool.LAND, Tool.WATER, Tool.RAISE, Tool.LOWER, Tool.LEVEL],
	[Tool.WOODLAND], [Tool.FOUND],
]
const CATEGORY_KEYS := ["editor.geography", "editor.biomes", "editor.town"]
const FORMAT_KEYS := ["geo.valley", "geo.archipelago", "geo.plateau", "geo.delta"]

var draft := Draft.new()

var _focus_cell := Vector2i(32, 26)
var _body := BoxContainer.new()
var _preview_frame := PanelContainer.new()
var _sidebar_scroll := ScrollContainer.new()
var _sidebar := VBoxContainer.new()
var _footer_box := VBoxContainer.new()
var _content := VBoxContainer.new()
var _title := Label.new()
var _close := Button.new()
var _seed := LineEdit.new()
var _seed_label := Label.new()
var _format := OptionButton.new()
var _regenerate := Button.new()
var _undo := Button.new()
var _tool := OptionButton.new()
var _radius := OptionButton.new()
var _apply := Button.new()
var _message := Label.new()
var _explore := Button.new()
var _family := Button.new()
var _launch := Button.new()
var _category_buttons: Array[Button] = []
var _category := 0
var _preview := MapPreview.new()
var _notice := ""
var _previous_draft: Draft


func _ready() -> void:
	var inset := MarginContainer.new()
	inset.add_theme_constant_override("margin_left", 16)
	inset.add_theme_constant_override("margin_right", 16)
	inset.add_theme_constant_override("margin_top", 18)
	inset.add_theme_constant_override("margin_bottom", 16)
	add_child(inset)
	_content.add_theme_constant_override("separation", 10)
	inset.add_child(_content)

	var header := HBoxContainer.new()
	header.add_theme_constant_override("separation", 8)
	_content.add_child(header)
	header.add_child(_title)
	_title.add_theme_font_size_override("font_size", 24)
	_title.size_flags_horizontal = Control.SIZE_EXPAND_FILL
	_title.clip_text = true
	header.add_child(_close)
	_close.custom_minimum_size = Vector2(48, 48)
	UIStyle.apply_ghost_button(_close, 12, 12.0)
	_close.pressed.connect(close_requested.emit)

	_content.add_child(_body)
	_body.size_flags_vertical = Control.SIZE_EXPAND_FILL
	_body.add_theme_constant_override("separation", 10)

	_preview_frame.add_theme_stylebox_override("panel", UIStyle.sunken_well(16, 6.0, 6.0))
	_preview_frame.size_flags_horizontal = Control.SIZE_EXPAND_FILL
	_preview_frame.size_flags_vertical = Control.SIZE_EXPAND_FILL
	_preview_frame.custom_minimum_size = Vector2(120, 120)
	_body.add_child(_preview_frame)
	_preview_frame.add_child(_preview)
	_preview.size_flags_horizontal = Control.SIZE_EXPAND_FILL
	_preview.size_flags_vertical = Control.SIZE_EXPAND_FILL
	_preview.custom_minimum_size = Vector2(80, 80)
	_preview.cell_selected.connect(_select)

	_sidebar_scroll.horizontal_scroll_mode = ScrollContainer.SCROLL_MODE_DISABLED
	_sidebar_scroll.size_flags_horizontal = Control.SIZE_EXPAND_FILL
	_sidebar_scroll.size_flags_vertical = Control.SIZE_EXPAND_FILL
	_body.add_child(_sidebar_scroll)
	_sidebar.size_flags_horizontal = Control.SIZE_EXPAND_FILL
	_sidebar.add_theme_constant_override("separation", 8)
	_sidebar_scroll.add_child(_sidebar)

	var map_parameters := HBoxContainer.new()
	map_parameters.add_theme_constant_override("separation", 6)
	_sidebar.add_child(map_parameters)
	_seed_label.add_theme_font_size_override("font_size", 13)
	_seed_label.add_theme_color_override("font_color", UIStyle.INK_SECONDARY)
	map_parameters.add_child(_seed_label)
	map_parameters.add_child(_seed)
	_seed.size_flags_horizontal = Control.SIZE_EXPAND_FILL
	_seed.custom_minimum_size.y = 48
	_seed.max_length = 10
	_seed.virtual_keyboard_type = LineEdit.KEYBOARD_TYPE_NUMBER
	_seed.text_submitted.connect(func(_text: String) -> void: _generate())
	_seed.text = str(draft.terrain.seed_value)
	map_parameters.add_child(_regenerate)
	_regenerate.custom_minimum_size = Vector2(64, 48)
	_regenerate.add_theme_font_size_override("font_size", 14)
	UIStyle.apply_tonal_button(_regenerate, 12, 12.0)
	_regenerate.pressed.connect(_generate)

	var format_row := HBoxContainer.new()
	format_row.add_theme_constant_override("separation", 6)
	_sidebar.add_child(format_row)
	_format.custom_minimum_size = Vector2(48, 48)
	_format.size_flags_horizontal = Control.SIZE_EXPAND_FILL
	_format.fit_to_longest_item = false
	_format.text_overrun_behavior = TextServer.OVERRUN_TRIM_ELLIPSIS
	_format.item_selected.connect(func(_idx: int) -> void: _generate())
	for f_idx in range(FORMAT_KEYS.size()):
		_format.add_item(tr(FORMAT_KEYS[f_idx]), f_idx)
	format_row.add_child(_format)

	var tab_track := PanelContainer.new()
	tab_track.add_theme_stylebox_override("panel", UIStyle.sunken_well(14, 4.0, 4.0))
	_sidebar.add_child(tab_track)
	var tabs := HBoxContainer.new()
	tabs.add_theme_constant_override("separation", 2)
	tab_track.add_child(tabs)
	var group := ButtonGroup.new()
	for index in range(CATEGORY_KEYS.size()):
		var button := Button.new()
		button.toggle_mode = true
		button.button_group = group
		button.add_theme_font_size_override("font_size", 13)
		UIStyle.apply_segment_tab(button, 10, false, 6.0)
		_category_buttons.append(button)
		_add_button(tabs, button, _set_category.bind(index))
	_category_buttons[0].button_pressed = true

	var paint_parameters := HBoxContainer.new()
	paint_parameters.add_theme_constant_override("separation", 6)
	_sidebar.add_child(paint_parameters)
	for control: OptionButton in [_tool, _radius]:
		paint_parameters.add_child(control)
		control.custom_minimum_size = Vector2(48, 48)
		control.size_flags_horizontal = Control.SIZE_EXPAND_FILL
		control.fit_to_longest_item = false
		control.text_overrun_behavior = TextServer.OVERRUN_TRIM_ELLIPSIS
		control.item_selected.connect(func(_index: int) -> void: _refresh_preview())
	_set_category(0)
	for size in Draft.BRUSH_RADII:
		_radius.add_item(str(size), size)

	var edit_buttons := HBoxContainer.new()
	edit_buttons.add_theme_constant_override("separation", 6)
	_sidebar.add_child(edit_buttons)
	_add_button(edit_buttons, _apply, _commit)
	_add_button(edit_buttons, _undo, _revert)
	UIStyle.apply_soft_action_button(_apply, 12, 10.0)
	UIStyle.apply_tonal_button(_undo, 12, 10.0)

	var msg_well := PanelContainer.new()
	msg_well.add_theme_stylebox_override("panel", UIStyle.sunken_well(12, 10.0, 8.0))
	_sidebar.add_child(msg_well)
	_message.add_theme_font_size_override("font_size", 13)
	_message.add_theme_color_override("font_color", UIStyle.INK_SECONDARY)
	_message.autowrap_mode = TextServer.AUTOWRAP_WORD_SMART
	msg_well.add_child(_message)

	_footer_box.add_theme_constant_override("separation", 6)
	_content.add_child(_footer_box)
	var exploration := HBoxContainer.new()
	exploration.add_theme_constant_override("separation", 6)
	_footer_box.add_child(exploration)
	_add_button(exploration, _explore, func() -> void: explore_requested.emit(draft))
	_add_button(exploration, _family, family_requested.emit)
	UIStyle.apply_tonal_button(_explore, 12, 10.0)
	UIStyle.apply_soft_action_button(_family, 12, 10.0)

	_footer_box.add_child(_launch)
	_launch.custom_minimum_size = Vector2(48, 54)
	_launch.size_flags_horizontal = Control.SIZE_EXPAND_FILL
	UIStyle.apply_primary_button(_launch, 14, 14.0)
	_launch.pressed.connect(func() -> void: launch_requested.emit(draft))

	_content.resized.connect(_update_layout)
	refresh_language()
	_update_layout()
	_rebuild_map()


func refresh_language() -> void:
	_title.text = tr("editor.title")
	_close.text = tr("person.close")
	_seed.accessibility_name = tr("editor.seed")
	_seed_label.text = tr("editor.seed_short")
	_format.accessibility_name = tr("editor.format")
	for f_idx in range(FORMAT_KEYS.size()):
		_format.set_item_text(f_idx, tr(FORMAT_KEYS[f_idx]))
	_regenerate.text = tr("editor.generate")
	_undo.text = tr("editor.undo")
	_apply.text = tr("editor.apply")
	_explore.text = tr("editor.explore")
	_family.text = tr("editor.family")
	_launch.text = tr("editor.launch")
	_tool.accessibility_name = tr("editor.tool")
	_radius.accessibility_name = tr("editor.radius")
	_preview.accessibility_name = tr("editor.map")
	for index in range(CATEGORY_KEYS.size()):
		_category_buttons[index].text = tr(CATEGORY_KEYS[index])
	for index in range(_tool.item_count):
		_tool.set_item_text(index, tr(TOOL_KEYS[_tool.get_item_id(index)]))
	for index in range(Draft.BRUSH_RADII.size()):
		var radius: int = Draft.BRUSH_RADII[index]
		_radius.set_item_text(index, tr("editor.single_cell") if radius == 0 else
			tr("editor.radius_value").format({"radius": radius}))
	_refresh_preview()


func load_draft(restored: Draft) -> void:
	if restored != null:
		draft = restored
		_seed.text = str(draft.terrain.seed_value)
		_format.select(draft.terrain.geo_format)
		_rebuild_map()


func show_save_error() -> void:
	_notice = "library.error"
	_refresh_preview()


func _update_layout() -> void:
	var portrait := size.x <= size.y
	_body.vertical = portrait
	_preview_frame.size_flags_stretch_ratio = 0.62 if portrait else 1.0
	_sidebar_scroll.size_flags_stretch_ratio = 1.45 if portrait else 1.0
	_sidebar_scroll.custom_minimum_size.x = 0 if portrait else 240
	var target_parent: Container = _content if portrait else _sidebar
	if _footer_box.get_parent() != target_parent:
		_footer_box.get_parent().remove_child(_footer_box)
		target_parent.add_child(_footer_box)


func _select(cell: Vector2i) -> void:
	_focus_cell = cell
	_notice = ""
	_refresh_preview()


func _generate() -> void:
	if not _seed.text.is_valid_int() or _seed.text.to_int() < 0 or _seed.text.to_int() > Draft.MAX_SEED:
		_notice = "editor.invalid_seed"
		_refresh_preview()
		return
	_previous_draft = draft
	var geo := maxi(0, _format.get_selected_id())
	draft = Draft.new(_seed.text.to_int(), geo)
	_notice = ""
	_rebuild_map()
	draft_changed.emit(draft)


func _commit() -> void:
	var tool := _tool.get_selected_id()
	if tool == Tool.FOUND and draft.settlement != Draft.NO_CELL:
		_notice = "editor.found_already"
		_refresh_preview()
		return
	var applied := false
	match tool:
		Tool.FOUND:
			applied = draft.found(_focus_cell)
		Tool.LAND, Tool.WATER, Tool.WOODLAND:
			var tiles := [Terrain.Tile.LAND, Terrain.Tile.WATER, Terrain.Tile.WOODLAND]
			applied = draft.paint(_focus_cell, _brush_radius(), tiles[tool])
		Tool.RAISE, Tool.LOWER, Tool.LEVEL:
			var delta := 1 if tool == Tool.RAISE else (-1 if tool == Tool.LOWER else 0)
			applied = draft.reshape(_focus_cell, _brush_radius(), delta)
	_notice = "editor.done" if applied else ("editor.blocked_found" if tool == Tool.FOUND else "editor.protected_lot")
	_rebuild_map()
	if applied:
		draft_changed.emit(draft)


func _revert() -> void:
	var changed := draft.undo()
	if not changed and _previous_draft != null:
		draft = _previous_draft
		_previous_draft = null
		_seed.text = str(draft.terrain.seed_value)
		changed = true
	_notice = "editor.undone" if changed else "editor.no_undo"
	_rebuild_map()
	if changed:
		draft_changed.emit(draft)


func _rebuild_map() -> void:
	_preview.render(draft)
	_refresh_preview()


func _brush_radius() -> int:
	return _radius.get_selected_id()


func _set_category(index: int) -> void:
	_category = index
	_tool.clear()
	for tool in CATEGORIES[_category]:
		_tool.add_item(tr(TOOL_KEYS[tool]), tool)
	_tool.select(0)
	_notice = ""
	_refresh_preview()


func _refresh_preview() -> void:
	var founding := _tool.get_selected_id() == Tool.FOUND
	var radius := maxi(0, _brush_radius())
	var cells := draft.brush_cells(_focus_cell, 0 if founding else radius)
	if founding:
		cells.clear()
		for dy in range(-1, 2):
			for dx in range(-1, 2):
				var plot := _focus_cell + Vector2i(dx, dy)
				if draft.terrain.contains(plot):
					cells.append(plot)
	var blocked: Array[Vector2i] = []
	if not founding:
		blocked = draft.blocked_brush_cells(cells)
	var legitimate := draft.can_found(_focus_cell) if founding else blocked.is_empty()
	_preview.highlight(_focus_cell, cells, legitimate, blocked)
	_radius.disabled = founding
	_family.visible = draft.settlement != Draft.NO_CELL
	var key := _notice
	if key.is_empty():
		if founding:
			key = "editor.found_hint" if draft.settlement == Draft.NO_CELL else "editor.found_already"
		else:
			key = "editor.paint_hint"
	_message.text = tr(key)


func _add_button(row: HBoxContainer, button: Button, action: Callable) -> void:
	row.add_child(button)
	button.custom_minimum_size = Vector2(48, 48)
	button.size_flags_horizontal = Control.SIZE_EXPAND_FILL
	button.pressed.connect(action)
