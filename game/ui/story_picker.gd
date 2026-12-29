extends PanelContainer

signal story_selected(story_id: String)
signal close_requested

const UIStyle = preload("res://ui/ui_style.gd")
const Stories = preload("res://content/scenarios/launch_stories.gd")

var _inset := MarginContainer.new()
var _title := Label.new()
var _close := Button.new()
var _list_box := VBoxContainer.new()
var _play_buttons: Dictionary[String, Button] = {}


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
	_title.add_theme_font_size_override("font_size", 22)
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
	_list_box.size_flags_horizontal = Control.SIZE_EXPAND_FILL
	_list_box.add_theme_constant_override("separation", 8)
	scroll.add_child(_list_box)
	_rebuild_cards()
	refresh_texts()


func set_safe_margins(left: int, top: int, right: int, bottom: int) -> void:
	_inset.add_theme_constant_override("margin_left", left)
	_inset.add_theme_constant_override("margin_top", top)
	_inset.add_theme_constant_override("margin_right", right)
	_inset.add_theme_constant_override("margin_bottom", bottom)


func refresh_palette() -> void:
	add_theme_stylebox_override("panel", UIStyle.modal_sheet(22))
	_title.add_theme_color_override("font_color", UIStyle.INK)
	UIStyle.apply_ghost_button(_close, 12, 10.0)
	_rebuild_cards()
	refresh_texts()


func refresh_texts() -> void:
	_title.text = tr("stories.title")
	_close.text = tr("person.close")
	_close.accessibility_name = tr("person.close")
	for child in _list_box.get_children():
		_list_box.remove_child(child)
		child.queue_free()
	_play_buttons.clear()
	_rebuild_cards()


func _rebuild_cards() -> void:
	if not _play_buttons.is_empty():
		return
	for item in Stories.catalog():
		var sid := str(item.id)
		var card := PanelContainer.new()
		card.add_theme_stylebox_override("panel", UIStyle.sunken_well(14, 12.0, 10.0))
		_list_box.add_child(card)
		var row := HBoxContainer.new()
		row.add_theme_constant_override("separation", 8)
		card.add_child(row)
		var text_col := VBoxContainer.new()
		text_col.size_flags_horizontal = Control.SIZE_EXPAND_FILL
		text_col.add_theme_constant_override("separation", 2)
		row.add_child(text_col)
		var name_lbl := Label.new()
		name_lbl.add_theme_font_size_override("font_size", 15)
		name_lbl.add_theme_color_override("font_color", UIStyle.INK)
		name_lbl.text = tr(str(item.title_key))
		text_col.add_child(name_lbl)
		var desc_lbl := Label.new()
		desc_lbl.autowrap_mode = TextServer.AUTOWRAP_WORD_SMART
		desc_lbl.add_theme_font_size_override("font_size", 13)
		desc_lbl.add_theme_color_override("font_color", UIStyle.INK_SECONDARY)
		desc_lbl.text = tr(str(item.desc_key))
		text_col.add_child(desc_lbl)
		var play_btn := Button.new()
		play_btn.custom_minimum_size = Vector2(72, 48)
		play_btn.add_theme_font_size_override("font_size", 14)
		play_btn.text = tr("stories.play")
		play_btn.accessibility_name = "%s: %s" % [tr("stories.play"), name_lbl.text]
		UIStyle.apply_primary_button(play_btn, 12, 12.0)
		play_btn.pressed.connect(func() -> void: story_selected.emit(sid))
		_play_buttons[sid] = play_btn
		row.add_child(play_btn)
