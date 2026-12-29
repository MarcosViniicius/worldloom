extends PanelContainer

signal close_requested
signal save_requested(title: String)
signal load_requested(id: int)
signal duplicate_requested(id: int)
signal trash_requested(id: int)
signal restore_requested(id: int)
signal purge_requested(id: int)
signal new_requested
signal stories_requested
signal editor_requested

const UIStyle = preload("res://ui/ui_style.gd")

var _title := Label.new()
var _close := Button.new()
var _mode_active := Button.new()
var _mode_trash := Button.new()
var _list := ItemList.new()
var _name := LineEdit.new()
var _save := Button.new()
var _open := Button.new()
var _copy := Button.new()
var _delete := Button.new()
var _restore := Button.new()
var _purge := Button.new()
var _new := Button.new()
var _stories := Button.new()
var _editor := Button.new()
var _notice_box := PanelContainer.new()
var _mode_track := PanelContainer.new()
var _inset := MarginContainer.new()
var _notice := Label.new()
var _can_save := false
var _showing_trash := false
var _active_entries: Array[Dictionary] = []
var _trashed_entries: Array[Dictionary] = []
var _current_id := 0
var _entry_titles: Array[String] = []
var _active_bar := VBoxContainer.new()
var _trash_bar := HBoxContainer.new()


func _ready() -> void:
	_inset.add_theme_constant_override("margin_left", 16)
	_inset.add_theme_constant_override("margin_right", 16)
	_inset.add_theme_constant_override("margin_top", 18)
	_inset.add_theme_constant_override("margin_bottom", 16)
	add_child(_inset)
	var column := VBoxContainer.new()
	column.add_theme_constant_override("separation", 10)
	_inset.add_child(column)

	var heading := HBoxContainer.new()
	heading.add_theme_constant_override("separation", 8)
	column.add_child(heading)
	heading.add_child(_title)
	_title.add_theme_font_size_override("font_size", 24)
	_title.size_flags_horizontal = Control.SIZE_EXPAND_FILL
	_title.clip_text = true
	_add_action(heading, _close, close_requested.emit)
	UIStyle.apply_ghost_button(_close, 12, 12.0)

	_mode_track.add_theme_stylebox_override("panel", UIStyle.sunken_well(14, 4.0, 4.0))
	column.add_child(_mode_track)
	var mode_row := HBoxContainer.new()
	mode_row.add_theme_constant_override("separation", 2)
	_mode_track.add_child(mode_row)
	var group := ButtonGroup.new()
	for btn: Button in [_mode_active, _mode_trash]:
		btn.toggle_mode = true
		btn.button_group = group
		btn.add_theme_font_size_override("font_size", 14)
		UIStyle.apply_segment_tab(btn, 10, false, 8.0)
	_mode_active.button_pressed = true
	_add_action(mode_row, _mode_active, func() -> void: _set_trash_view(false))
	_add_action(mode_row, _mode_trash, func() -> void: _set_trash_view(true))

	_notice_box.add_theme_stylebox_override("panel", UIStyle.stylebox(UIStyle.GOLD_SOFT, 12, 12.0, 8.0))
	column.add_child(_notice_box)
	_notice.add_theme_font_size_override("font_size", 13)
	_notice.add_theme_color_override("font_color", UIStyle.GOLD)
	_notice.autowrap_mode = TextServer.AUTOWRAP_WORD_SMART
	_notice_box.add_child(_notice)
	_notice_box.hide()

	column.add_child(_list)
	_list.size_flags_vertical = Control.SIZE_EXPAND_FILL
	_list.fixed_icon_size = Vector2i(0, 0)
	_list.add_theme_constant_override("v_separation", 16)
	_list.item_selected.connect(_select_entry)
	_list.item_activated.connect(_open_entry)

	column.add_child(_active_bar)
	_active_bar.add_theme_constant_override("separation", 8)

	var save_row := HBoxContainer.new()
	save_row.add_theme_constant_override("separation", 6)
	_active_bar.add_child(save_row)
	save_row.add_child(_name)
	_name.size_flags_horizontal = Control.SIZE_EXPAND_FILL
	_name.custom_minimum_size.y = 48
	_name.max_length = 48
	_name.text_changed.connect(func(_text: String) -> void: _update_actions())
	save_row.add_child(_save)
	_save.custom_minimum_size = Vector2(48, 48)
	_save.add_theme_font_size_override("font_size", 13)
	UIStyle.apply_soft_action_button(_save, 12, 12.0)
	_save.pressed.connect(func() -> void: save_requested.emit(_name.text.strip_edges()))

	var primary_row := HBoxContainer.new()
	primary_row.add_theme_constant_override("separation", 6)
	_active_bar.add_child(primary_row)
	_add_action(primary_row, _open, _open_selected)
	_add_action(primary_row, _editor, editor_requested.emit)
	_open.custom_minimum_size.y = 52
	_editor.custom_minimum_size.y = 52
	_open.add_theme_font_size_override("font_size", 14)
	_editor.add_theme_font_size_override("font_size", 14)
	UIStyle.apply_primary_button(_open, 12, 10.0)
	UIStyle.apply_soft_action_button(_editor, 12, 10.0)

	var secondary_row := HFlowContainer.new()
	secondary_row.add_theme_constant_override("h_separation", 6)
	secondary_row.add_theme_constant_override("v_separation", 6)
	_active_bar.add_child(secondary_row)
	for pair: Array in [[_new, new_requested.emit], [_stories, stories_requested.emit], [_copy, _copy_selected], [_delete, _trash_selected]]:
		var btn: Button = pair[0]
		secondary_row.add_child(btn)
		btn.custom_minimum_size = Vector2(96, 48)
		btn.size_flags_horizontal = Control.SIZE_EXPAND_FILL
		btn.add_theme_font_size_override("font_size", 13)
		btn.pressed.connect(pair[1])
	UIStyle.apply_tonal_button(_new, 12, 8.0)
	UIStyle.apply_gold_button(_stories, 12, 8.0)
	UIStyle.apply_tonal_button(_copy, 12, 8.0)
	UIStyle.apply_danger_button(_delete, 12, 8.0)

	_trash_bar.add_theme_constant_override("separation", 6)
	column.add_child(_trash_bar)
	_add_action(_trash_bar, _restore, _restore_selected)
	_add_action(_trash_bar, _purge, _purge_selected)
	_restore.custom_minimum_size.y = 52
	_purge.custom_minimum_size.y = 52
	UIStyle.apply_primary_button(_restore, 12, 12.0)
	UIStyle.apply_danger_button(_purge, 12, 12.0)
	_trash_bar.hide()
	refresh_language()


func open(entries: Array[Dictionary], current_id: int, current_title: String, can_save: bool, trashed: Array[Dictionary] = []) -> void:
	_can_save = can_save
	_active_entries = entries
	_trashed_entries = trashed
	_current_id = current_id
	_name.text = current_title
	_populate_list()
	show_notice("")
	if _list.item_count == 0:
		show_notice("library.trash_empty" if _showing_trash else "library.empty")
	_update_actions()
	show()


func refresh_language() -> void:
	_title.text = tr("library.title")
	_close.text = tr("person.close")
	_mode_active.text = tr("library.active_tab")
	_mode_trash.text = tr("library.trash_tab")
	_save.text = tr("library.save")
	_open.text = tr("library.open")
	_copy.text = tr("library.copy")
	_delete.text = tr("library.trash")
	_restore.text = tr("library.restore")
	_purge.text = tr("library.purge")
	_new.text = tr("library.new")
	_stories.text = tr("stories.open_menu")
	_editor.text = tr("editor.title")
	_name.placeholder_text = tr("library.name")
	_name.accessibility_name = tr("library.name")
	if visible:
		_populate_list()


func refresh_palette() -> void:
	add_theme_stylebox_override("panel", UIStyle.modal_sheet(20))
	_mode_track.add_theme_stylebox_override("panel", UIStyle.sunken_well(14, 4.0, 4.0))
	_notice_box.add_theme_stylebox_override("panel", UIStyle.stylebox(UIStyle.GOLD_SOFT, 12, 12.0, 8.0))
	_notice.add_theme_color_override("font_color", UIStyle.GOLD)
	UIStyle.apply_ghost_button(_close, 12, 12.0)
	for btn: Button in [_mode_active, _mode_trash]:
		UIStyle.apply_segment_tab(btn, 10, false, 8.0)
	UIStyle.apply_soft_action_button(_save, 12, 12.0)
	UIStyle.apply_primary_button(_open, 12, 10.0)
	UIStyle.apply_soft_action_button(_editor, 12, 10.0)
	UIStyle.apply_tonal_button(_new, 12, 8.0)
	UIStyle.apply_gold_button(_stories, 12, 8.0)
	UIStyle.apply_tonal_button(_copy, 12, 8.0)
	UIStyle.apply_danger_button(_delete, 12, 8.0)
	UIStyle.apply_primary_button(_restore, 12, 12.0)
	UIStyle.apply_danger_button(_purge, 12, 12.0)


func _set_trash_view(active: bool) -> void:
	_showing_trash = active
	_mode_active.button_pressed = not active
	_mode_trash.button_pressed = active
	_active_bar.visible = not active
	_trash_bar.visible = active
	_populate_list()
	show_notice("")
	if _list.item_count == 0:
		show_notice("library.trash_empty" if _showing_trash else "library.empty")
	_update_actions()


func _populate_list() -> void:
	_list.clear()
	_entry_titles.clear()
	var source := _trashed_entries if _showing_trash else _active_entries
	for entry in source:
		var caption := tr("library.recovered_entry").format({"title": entry.title}) if entry.recovered else str(entry.title)
		if entry.get("kind") == "living":
			caption += " · " + tr("library.living_tag")
		var index := _list.add_item(caption)
		_list.set_item_metadata(index, entry.id)
		_entry_titles.append(entry.title)
		if not _showing_trash and int(entry.id) == _current_id:
			_list.select(index)


func show_notice(key: String) -> void:
	_notice.text = tr(key) if not key.is_empty() else ""
	_notice_box.visible = not key.is_empty()


func _select_entry(index: int) -> void:
	if not _showing_trash and _name.text.is_empty() and _can_save:
		_name.text = _entry_titles[index]
	_update_actions()


func _open_selected() -> void:
	var selected := _list.get_selected_items()
	if not selected.is_empty() and not _showing_trash:
		_open_entry(selected[0])


func _open_entry(index: int) -> void:
	if not _showing_trash:
		load_requested.emit(int(_list.get_item_metadata(index)))


func _copy_selected() -> void:
	var selected := _list.get_selected_items()
	if not selected.is_empty():
		duplicate_requested.emit(int(_list.get_item_metadata(selected[0])))


func _trash_selected() -> void:
	var selected := _list.get_selected_items()
	if not selected.is_empty():
		trash_requested.emit(int(_list.get_item_metadata(selected[0])))


func _restore_selected() -> void:
	var selected := _list.get_selected_items()
	if not selected.is_empty():
		restore_requested.emit(int(_list.get_item_metadata(selected[0])))


func _purge_selected() -> void:
	var selected := _list.get_selected_items()
	if not selected.is_empty():
		purge_requested.emit(int(_list.get_item_metadata(selected[0])))


func _add_action(row: HBoxContainer, button: Button, callback: Callable) -> void:
	row.add_child(button)
	button.custom_minimum_size = Vector2(48, 48)
	if button != _close:
		button.size_flags_horizontal = Control.SIZE_EXPAND_FILL
	button.pressed.connect(callback)


func _update_actions() -> void:
	var has_entry := not _list.get_selected_items().is_empty()
	_open.disabled = not has_entry
	_copy.disabled = not has_entry
	_delete.disabled = not has_entry
	_restore.disabled = not has_entry
	_purge.disabled = not has_entry
	_save.disabled = not _can_save or _name.text.strip_edges().is_empty()
