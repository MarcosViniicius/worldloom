extends PanelContainer

signal close_requested

const UIStyle = preload("res://ui/ui_style.gd")
const Living = preload("res://sim/world/living_world.gd")

var _inset := MarginContainer.new()
var _title := Label.new()
var _close := Button.new()
var _picker := OptionButton.new()
var _rows := VBoxContainer.new()
var _empty := Label.new()
var _current: Living = null
var _current_title := ""
var _candidates: Array[Dictionary] = []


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

	_picker.custom_minimum_size = Vector2(48, 48)
	_picker.fit_to_longest_item = false
	_picker.text_overrun_behavior = TextServer.OVERRUN_TRIM_ELLIPSIS
	_picker.item_selected.connect(func(_idx: int) -> void: _render_comparison())
	col.add_child(_picker)

	var scroll := ScrollContainer.new()
	scroll.size_flags_vertical = Control.SIZE_EXPAND_FILL
	scroll.horizontal_scroll_mode = ScrollContainer.SCROLL_MODE_DISABLED
	col.add_child(scroll)
	_rows.size_flags_horizontal = Control.SIZE_EXPAND_FILL
	_rows.add_theme_constant_override("separation", 6)
	scroll.add_child(_rows)
	_empty.autowrap_mode = TextServer.AUTOWRAP_WORD_SMART
	_empty.add_theme_font_size_override("font_size", 14)
	_rows.add_child(_empty)
	refresh_texts()


func refresh_palette() -> void:
	add_theme_stylebox_override("panel", UIStyle.modal_sheet(22))
	_title.add_theme_color_override("font_color", UIStyle.INK)
	_empty.add_theme_color_override("font_color", UIStyle.INK_MUTED)
	UIStyle.apply_ghost_button(_close, 12, 10.0)
	_render_comparison()


func set_safe_margins(left: int, top: int, right: int, bottom: int) -> void:
	_inset.add_theme_constant_override("margin_left", left)
	_inset.add_theme_constant_override("margin_top", top)
	_inset.add_theme_constant_override("margin_right", right)
	_inset.add_theme_constant_override("margin_bottom", bottom)


func refresh_texts() -> void:
	_title.text = tr("compare.title")
	_close.text = tr("person.close")
	_close.accessibility_name = tr("person.close")
	_picker.accessibility_name = tr("compare.pick_branch")
	_empty.text = tr("compare.empty")
	_render_comparison()


func open(current: Living, current_title: String, archive_entries: Array[Dictionary], current_id: int) -> void:
	_current = current
	_current_title = current_title
	_candidates.clear()
	_picker.clear()
	for entry in archive_entries:
		if entry.get("kind") == "living" and int(entry.get("id", 0)) != current_id:
			_candidates.append(entry)
			_picker.add_item(str(entry.get("title", "")))
	refresh_texts()
	show()


static func metrics_for(world: Living) -> Dictionary:
	var alive := 0
	for p in world.residents:
		if p.alive:
			alive += 1
	var upgraded := 0
	for h in world.houses:
		if int(h.get("level", 1)) >= 2:
			upgraded += 1
	return {
		"day": world.day(),
		"era": world.economy.era,
		"pop": alive,
		"coins": world.economy.treasury,
		"food": world.economy.food,
		"trust": world.gov.trust,
		"homes2": upgraded,
		"works": world.economy.structures.size(),
	}


static func compute_delta(world_a: Living, world_b: Living) -> Dictionary:
	var a := metrics_for(world_a)
	var b := metrics_for(world_b)
	var delta := {}
	for k: String in a.keys():
		delta[k] = int(a[k]) - int(b[k])
	return delta


func _render_comparison() -> void:
	for child in _rows.get_children():
		if child != _empty:
			_rows.remove_child(child)
			child.queue_free()
	if _current == null or _candidates.is_empty():
		_picker.visible = false
		_empty.visible = true
		return
	_picker.visible = true
	_empty.visible = false
	var sel := clampi(_picker.selected, 0, _candidates.size() - 1)
	var entry: Dictionary = _candidates[sel]
	var other: Living = entry.living
	var a := metrics_for(_current)
	var b := metrics_for(other)

	var head := PanelContainer.new()
	head.add_theme_stylebox_override("panel", UIStyle.sunken_well(12, 10.0, 8.0))
	var head_lbl := Label.new()
	head_lbl.autowrap_mode = TextServer.AUTOWRAP_WORD_SMART
	head_lbl.add_theme_font_size_override("font_size", 13)
	head_lbl.add_theme_color_override("font_color", UIStyle.INK_SECONDARY)
	head_lbl.text = "%s (A)  vs  %s (B)" % [_current_title, str(entry.title)]
	head.add_child(head_lbl)
	_rows.add_child(head)

	for metric: Array in [
		["day", "compare.day"],
		["era", "compare.era"],
		["pop", "compare.pop"],
		["coins", "compare.coins"],
		["food", "compare.food"],
		["trust", "compare.trust"],
		["homes2", "compare.homes2"],
		["works", "compare.works"],
	]:
		var key: String = metric[0]
		var va := int(a[key])
		var vb := int(b[key])
		var diff := va - vb
		var diff_str := ("+%d" % diff) if diff > 0 else str(diff)
		var card := PanelContainer.new()
		card.add_theme_stylebox_override("panel", UIStyle.sunken_well(12, 10.0, 8.0))
		var row := HBoxContainer.new()
		card.add_child(row)
		var lbl := Label.new()
		lbl.size_flags_horizontal = Control.SIZE_EXPAND_FILL
		lbl.add_theme_font_size_override("font_size", 14)
		lbl.add_theme_color_override("font_color", UIStyle.INK)
		lbl.text = tr(metric[1])
		row.add_child(lbl)
		var val := Label.new()
		val.add_theme_font_size_override("font_size", 14)
		val.add_theme_color_override("font_color", UIStyle.ACTION if diff > 0 else (UIStyle.ERROR if diff < 0 else UIStyle.INK_MUTED))
		val.text = "%d  /  %d  (%s)" % [va, vb, diff_str]
		row.add_child(val)
		_rows.add_child(card)
