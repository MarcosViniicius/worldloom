extends PanelContainer

signal person_selected(person_id: int)
signal close_requested

const UIStyle = preload("res://ui/ui_style.gd")
const Living = preload("res://sim/world/living_world.gd")

var _inset := MarginContainer.new()
var _title := Label.new()
var _close := Button.new()
var _tree_box := VBoxContainer.new()
var _world: Living = null
var _subject_id := 0


func _ready() -> void:
	mouse_filter = Control.MOUSE_FILTER_STOP
	add_theme_stylebox_override("panel", UIStyle.modal_sheet(22))
	_inset.set_anchors_and_offsets_preset(Control.PRESET_FULL_RECT)
	add_child(_inset)
	var col := VBoxContainer.new()
	col.add_theme_constant_override("separation", 10)
	_inset.add_child(col)

	var header := HBoxContainer.new()
	header.add_theme_constant_override("separation", 8)
	col.add_child(header)
	_title.add_theme_font_size_override("font_size", UIStyle.scaled_font(22))
	_title.size_flags_horizontal = Control.SIZE_EXPAND_FILL
	header.add_child(_title)
	_close.custom_minimum_size = Vector2(48, 48)
	UIStyle.apply_ghost_button(_close, 12, 10.0)
	_close.pressed.connect(close_requested.emit)
	header.add_child(_close)

	var scroll := ScrollContainer.new()
	scroll.size_flags_vertical = Control.SIZE_EXPAND_FILL
	scroll.horizontal_scroll_mode = ScrollContainer.SCROLL_MODE_DISABLED
	col.add_child(scroll)
	_tree_box.size_flags_horizontal = Control.SIZE_EXPAND_FILL
	_tree_box.add_theme_constant_override("separation", 8)
	scroll.add_child(_tree_box)
	refresh_texts()


func set_safe_margins(left: int, top: int, right: int, bottom: int) -> void:
	_inset.add_theme_constant_override("margin_left", left)
	_inset.add_theme_constant_override("margin_top", top)
	_inset.add_theme_constant_override("margin_right", right)
	_inset.add_theme_constant_override("margin_bottom", bottom)


func refresh_palette() -> void:
	add_theme_stylebox_override("panel", UIStyle.modal_sheet(22))
	_title.add_theme_color_override("font_color", UIStyle.INK)
	_title.add_theme_font_size_override("font_size", UIStyle.scaled_font(22))
	UIStyle.apply_ghost_button(_close, 12, 10.0)
	_rebuild()


func refresh_texts() -> void:
	_title.text = tr("dynasty.title")
	_close.text = tr("person.close")
	_close.accessibility_name = tr("person.close")
	_rebuild()


func open(world: Living, person_id: int) -> void:
	_world = world
	_subject_id = person_id
	refresh_texts()
	show()


func _rebuild() -> void:
	for child in _tree_box.get_children():
		_tree_box.remove_child(child)
		child.queue_free()
	if _world == null or _subject_id <= 0:
		return
	var data := _world.genealogy_for(_subject_id)
	if data.is_empty():
		return
	var subject: Dictionary = data.subject
	var sub_card := PanelContainer.new()
	sub_card.add_theme_stylebox_override("panel", UIStyle.floating_card(14, 12.0, 10.0))
	_tree_box.add_child(sub_card)
	var sub_lbl := Label.new()
	sub_lbl.autowrap_mode = TextServer.AUTOWRAP_WORD_SMART
	sub_lbl.add_theme_font_size_override("font_size", UIStyle.scaled_font(16))
	sub_lbl.add_theme_color_override("font_color", UIStyle.INK)
	var status := tr("dynasty.living") if subject.alive else tr("dynasty.memorial")
	sub_lbl.text = "%s · %d · %s" % [str(subject.name), int(subject.age), status]
	sub_card.add_child(sub_lbl)

	if not (data.guardian as Dictionary).is_empty():
		_add_group("dynasty.guardian", [data.guardian])
	if not (data.partner as Dictionary).is_empty():
		_add_group("dynasty.partner", [data.partner])
	if not (data.siblings as Array).is_empty():
		_add_group("dynasty.siblings", data.siblings)
	if not (data.children as Array).is_empty():
		_add_group("dynasty.children", data.children)
	if not (data.memorials as Array).is_empty():
		_add_group("dynasty.memorials", data.memorials)


func _add_group(header_key: String, members: Array) -> void:
	var lbl := UIStyle.section_label(UIStyle.scaled_font(13))
	lbl.text = tr(header_key)
	_tree_box.add_child(lbl)
	for m: Dictionary in members:
		var pid := int(m.id)
		var btn := Button.new()
		btn.custom_minimum_size = Vector2(48, 48)
		btn.add_theme_font_size_override("font_size", UIStyle.scaled_font(14))
		var mark := " · " + tr("dynasty.memorial") if not bool(m.alive) else ""
		btn.text = "%s · %d%s" % [str(m.name), int(m.age), mark]
		btn.accessibility_name = "%s: %s" % [tr(header_key), str(m.name)]
		UIStyle.apply_tonal_button(btn, 12, 10.0)
		btn.pressed.connect(func() -> void:
			_subject_id = pid
			_rebuild()
			person_selected.emit(pid))
		_tree_box.add_child(btn)
