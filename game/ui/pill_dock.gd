extends Control

signal tab_changed(tab: int)
signal power_selected(kind: String, radius: int, paint_mode: bool)
signal paint_mode_changed(paint_mode: bool)
signal checkpoint_requested
signal branch_requested
signal add_family_requested
signal resident_focus_requested(person_id: int)
signal resident_follow_requested(person_id: int)
signal resident_inspire_requested(person_id: int)
signal resident_heal_requested(person_id: int)
signal resident_favorite_requested(person_id: int)
signal resident_order_started(person_id: int)
signal resident_order_cancelled
signal close_resident_requested
signal build_cancel_requested(build_id: int)
signal auto_manage_toggled(enabled: bool)
signal tax_rates_requested(craft_rate: int, tariff_rate: int, prop_tax: int, exempt: int)
signal festival_requested
signal audience_option_selected(audience_id: int, option_id: int)
signal regime_selected(regime_id: int)
signal election_requested
signal golden_peace_requested
signal law_changed(law_id: int, option: int)
signal neighbor_founded
signal trade_route_requested(city_id: int)
signal alliance_requested(city_id: int)
signal break_route_requested(route_id: int)
signal dispute_requested(city_id: int)
signal theme_toggle_requested
signal atmosphere_toggle_requested
signal motion_toggle_requested
signal haptics_toggle_requested
signal stories_requested
signal compare_requested
signal backup_export_requested
signal sound_toggle_requested
signal text_scale_requested
signal dynasty_requested(person_id: int)

const UIStyle = preload("res://ui/ui_style.gd")
const Living = preload("res://sim/world/living_world.gd")
const Draft = preload("res://sim/world/valley_draft.gd")
const Economy = preload("res://sim/cities/city_economy.gd")

enum Tab { MAP, POWERS, BUILD, GOV, MORE }
enum DrawerCat { TERRAIN, BIOMES, CLIMATE, PEOPLE }

const TAB_KEYS := ["dock.map", "dock.powers_short", "dock.build", "dock.gov_short", "dock.more"]
const CAT_KEYS := ["editor.geography", "editor.biomes", "dock.climate", "dock.people"]
const POWERS_BY_CAT := [
	[
		{"id": "brush:land", "key": "editor.land"},
		{"id": "brush:water", "key": "editor.water"},
		{"id": "brush:raise", "key": "editor.raise"},
		{"id": "brush:lower", "key": "editor.lower"},
		{"id": "brush:level", "key": "editor.level"},
	],
	[
		{"id": "brush:biome_varzea", "key": "biome.varzea"},
		{"id": "brush:biome_field", "key": "biome.field"},
		{"id": "brush:biome_woodland", "key": "editor.woodland"},
		{"id": "brush:biome_orchard", "key": "biome.orchard"},
		{"id": "brush:biome_rock", "key": "biome.rock"},
		{"id": "brush:biome_wetland", "key": "biome.wetland"},
		{"id": "brush:biome_coast", "key": "biome.coast"},
		{"id": "brush:biome_steppe", "key": "biome.steppe"},
	],
	[
		{"id": "power:rain", "key": "power.rain"},
		{"id": "power:sun", "key": "power.sun"},
		{"id": "power:drought", "key": "power.drought"},
		{"id": "power:flood", "key": "power.flood"},
		{"id": "power:lightning", "key": "power.lightning"},
		{"id": "power:meteor", "key": "power.meteor"},
		{"id": "power:quake", "key": "power.quake"},
		{"id": "power:frost", "key": "power.frost"},
		{"id": "power:pollinators", "key": "power.pollinators"},
	],
	[
		{"id": "power:inspire", "key": "person.action.inspire"},
		{"id": "power:heal", "key": "person.action.heal"},
		{"id": "power:order", "key": "person.action.order"},
	],
]
const BUILD_KINDS := ["garden", "well", "woodcamp", "quarry", "granary", "workshop", "market", "school", "forge", "clinic", "customs", "academy", "library", "floodgate", "lighthouse", "river_academy", "monumental_bridge"]
const VOCATION_KEYS := ["family.unspecified", "resident.grower", "resident.craft", "resident.caregiver"]
const REGIME_KEYS := ["regime.assembly", "regime.council", "regime.dynasty", "regime.direct"]
const LAW_KEYS := ["law.granary", "law.food", "law.workday", "law.housing", "law.plaza", "law.school", "law.migration", "law.forest", "law.succession", "law.trade", "law.guard"]
const BRANCH_KEYS := {"water": "branch.water", "ports": "branch.ports", "metal": "branch.metal", "trade": "branch.trade", "wisdom": "branch.wisdom", "order": "branch.order"}

var _active_tab := Tab.MAP
var _active_cat := DrawerCat.CLIMATE
var _active_power := "power:rain"
var _active_build := "garden"
var _more_subtab := 0
var _radius := 3
var _paint_mode := true
var _favorites_only := false
var _selected_person: Dictionary = {}
var _ordering_id := 0
var _world: Living = null
var _following := false
var _syncing_gov := false

var _layout := VBoxContainer.new()
var _audience_card := PanelContainer.new()
var _audience_title := Label.new()
var _audience_prompt := Label.new()
var _audience_buttons: Array[Button] = []

var _person_card := PanelContainer.new()
var _person_title := Label.new()
var _person_meta := Label.new()
var _person_follow := Button.new()
var _person_inspire := Button.new()
var _person_heal := Button.new()
var _person_order := Button.new()
var _person_fav := Button.new()
var _person_dynasty := Button.new()
var _person_close := Button.new()
var _order_banner := PanelContainer.new()
var _order_label := Label.new()
var _order_cancel := Button.new()
var _tool_banner := PanelContainer.new()
var _tool_banner_label := Label.new()
var _tool_banner_action := Button.new()

var _sheet := PanelContainer.new()
var _sheet_scroll := ScrollContainer.new()
var _powers_box := VBoxContainer.new()
var _cat_buttons: Array[Button] = []
var _power_grid := HFlowContainer.new()
var _power_buttons: Dictionary[String, Button] = {}
var _radius_buttons: Array[Button] = []
var _paint_toggle := Button.new()
var _checkpoint_btn := Button.new()

var _build_box := VBoxContainer.new()
var _build_status := Label.new()
var _build_grid := HFlowContainer.new()
var _build_buttons: Dictionary[String, Button] = {}
var _auto_manage_btn := Button.new()
var _queue_list := ItemList.new()
var _queue_ids: Array[int] = []
var _cancel_build_btn := Button.new()

var _gov_box := VBoxContainer.new()
var _gov_subtab := 0
var _gov_tax_tab_btn := Button.new()
var _gov_laws_tab_btn := Button.new()
var _gov_dip_tab_btn := Button.new()
var _gov_tax_box := VBoxContainer.new()
var _gov_laws_box := VBoxContainer.new()
var _gov_laws_grid := HFlowContainer.new()
var _law_buttons: Array[Button] = []
var _gov_dip_box := VBoxContainer.new()
var _dip_status := Label.new()
var _dip_city_btn := Button.new()
var _dip_route_btn := Button.new()
var _dip_ally_btn := Button.new()
var _dip_break_btn := Button.new()
var _dip_dispute_btn := Button.new()
var _gov_summary := Label.new()
var _craft_label := Label.new()
var _craft_slider := HSlider.new()
var _craft_minus := Button.new()
var _craft_plus := Button.new()
var _tariff_label := Label.new()
var _tariff_slider := HSlider.new()
var _tariff_minus := Button.new()
var _tariff_plus := Button.new()
var _tax_preview_box := PanelContainer.new()
var _tax_preview := Label.new()
var _festival_btn := Button.new()
var _branch_btn := Button.new()
var _regime_opt := OptionButton.new()
var _election_btn := Button.new()
var _peace_btn := Button.new()

var _more_box := VBoxContainer.new()
var _more_fam_btn := Button.new()
var _more_chron_btn := Button.new()
var _more_codex_btn := Button.new()
var _more_opt_btn := Button.new()
var _families_box := VBoxContainer.new()
var _codex_box := VBoxContainer.new()
var _options_box := VBoxContainer.new()
var _theme_btn := Button.new()
var _atmo_btn := Button.new()
var _motion_btn := Button.new()
var _haptics_btn := Button.new()
var _sound_btn := Button.new()
var _text_scale_btn := Button.new()
var _stories_btn := Button.new()
var _compare_btn := Button.new()
var _backup_btn := Button.new()
var _options_note := Label.new()
var _pref_dark := false
var _pref_lanterns := false
var _pref_reduce_motion := false
var _pref_haptics := true
var _pref_sound := true
var _pref_text_scale := 1.0
var _tracks: Array[PanelContainer] = []
var _codex_well := PanelContainer.new()
var _build_status_pill := PanelContainer.new()
var _gov_summary_box := PanelContainer.new()
var _sheet_handle := ColorRect.new()
var _codex_label := Label.new()
var _codex_summary: Dictionary = {"biomes": 0, "eras": 1, "powers": 0, "structures": 0, "formats": 1}
var _fav_filter := Button.new()
var _add_family_btn := Button.new()
var _family_list := ItemList.new()
var _family_ids: Array[int] = []
var _chronicle_box := VBoxContainer.new()
var _chronicle_list := ItemList.new()

var _dock_panel := PanelContainer.new()
var _dock_buttons: Array[Button] = []


func _ready() -> void:
	mouse_filter = Control.MOUSE_FILTER_IGNORE
	_layout.mouse_filter = Control.MOUSE_FILTER_IGNORE
	_layout.add_theme_constant_override("separation", 8)
	_layout.set_anchors_and_offsets_preset(Control.PRESET_BOTTOM_WIDE)
	_layout.grow_vertical = Control.GROW_DIRECTION_BEGIN
	add_child(_layout)

	_build_audience_card()
	_build_order_banner()
	_build_person_card()
	_build_tool_banner()
	_build_sheet()
	_build_dock()
	resized.connect(_update_layout)
	_select_tab(Tab.MAP)
	refresh_language()


func set_world(world: Living) -> void:
	_world = world
	if _world == null:
		_selected_person = {}
		_ordering_id = 0
		_person_card.hide()
		_order_banner.hide()
		_audience_card.hide()
		return
	if not _selected_person.is_empty():
		var refreshed := _world.person_by_id(int(_selected_person.id))
		_selected_person = refreshed
		if refreshed.is_empty():
			_person_card.hide()
		else:
			_refresh_person_card()
	_refresh_audience()
	_refresh_build()
	_refresh_gov()
	_refresh_families()
	_refresh_chronicle()
	_refresh_tool_banner()


func show_person(person: Dictionary, following: bool) -> void:
	_selected_person = person
	_following = following
	if person.is_empty():
		_person_card.hide()
		return
	_refresh_person_card()
	_person_card.show()


func set_following(following: bool) -> void:
	_following = following
	_refresh_person_card()


func set_ordering_person(person_id: int) -> void:
	_ordering_id = person_id
	if person_id <= 0 or _world == null:
		_order_banner.hide()
		return
	var person := _world.person_by_id(person_id)
	if person.is_empty():
		_ordering_id = 0
		_order_banner.hide()
		return
	_order_label.text = tr("dock.order_prompt").format({"name": person.name})
	_order_banner.show()


func current_power() -> String:
	if _active_tab == Tab.BUILD:
		return "build:%s" % _active_build
	return _active_power if (_active_tab == Tab.POWERS and _paint_mode) else ""


func current_radius() -> int:
	return _radius


func is_paint_active() -> bool:
	return _active_tab == Tab.BUILD or (_active_tab == Tab.POWERS and _paint_mode)


func active_tab() -> int:
	return _active_tab


func set_preferences(dark: bool, lanterns: bool, reduce_motion: bool, haptics: bool, sound_on: bool = true, text_scale: float = 1.0) -> void:
	_pref_dark = dark
	_pref_lanterns = lanterns
	_pref_reduce_motion = reduce_motion
	_pref_haptics = haptics
	_pref_sound = sound_on
	_pref_text_scale = text_scale
	_refresh_option_labels()


func show_backup_note(msg: String) -> void:
	_options_note.text = msg


func refresh_palette() -> void:
	_dock_panel.add_theme_stylebox_override("panel", UIStyle.floating_card(26, 6.0, 5.0))
	_sheet.add_theme_stylebox_override("panel", UIStyle.sheet_card(22, 14.0, 10.0))
	_person_card.add_theme_stylebox_override("panel", UIStyle.floating_card(18, 14.0, 12.0))
	_audience_card.add_theme_stylebox_override("panel", UIStyle.stylebox(
		UIStyle.SURFACE, 18, 14.0, 12.0, UIStyle.GOLD, 1, 12, Vector2(0, 3), UIStyle.SHADOW
	))
	_order_banner.add_theme_stylebox_override("panel", UIStyle.stylebox(
		UIStyle.ACTION_SOFT, 14, 12.0, 8.0, UIStyle.ACTION, 1, 8, Vector2(0, 2), UIStyle.SHADOW_SOFT
	))
	_tool_banner.add_theme_stylebox_override("panel", UIStyle.stylebox(
		UIStyle.ACTION_SOFT, 14, 12.0, 6.0, UIStyle.ACTION, 1, 8, Vector2(0, 2), UIStyle.SHADOW_SOFT
	))
	_tool_banner_label.add_theme_color_override("font_color", UIStyle.ACTION)
	UIStyle.apply_tonal_button(_tool_banner_action, 12, 8.0)
	_sheet_handle.color = UIStyle.LINE
	_build_status_pill.add_theme_stylebox_override("panel", UIStyle.sunken_well(12, 10.0, 8.0))
	_gov_summary_box.add_theme_stylebox_override("panel", UIStyle.sunken_well(12, 10.0, 8.0))
	_codex_well.add_theme_stylebox_override("panel", UIStyle.sunken_well(12, 12.0, 10.0))
	for track: PanelContainer in _tracks:
		track.add_theme_stylebox_override("panel", UIStyle.sunken_well(14, 4.0, 4.0))
	_audience_title.add_theme_color_override("font_color", UIStyle.GOLD)
	_order_label.add_theme_color_override("font_color", UIStyle.ACTION)
	_person_meta.add_theme_color_override("font_color", UIStyle.INK_MUTED)
	_build_status.add_theme_color_override("font_color", UIStyle.INK_SECONDARY)
	_craft_label.add_theme_color_override("font_color", UIStyle.INK_SECONDARY)
	_tariff_label.add_theme_color_override("font_color", UIStyle.INK_SECONDARY)
	_options_note.add_theme_color_override("font_color", UIStyle.INK_MUTED)
	for btn: Button in _dock_buttons:
		UIStyle.apply_segment_tab(btn, 20, true, 4.0)
	for btn: Button in _cat_buttons + [_more_fam_btn, _more_chron_btn, _more_codex_btn, _more_opt_btn, _gov_tax_tab_btn, _gov_laws_tab_btn, _gov_dip_tab_btn]:
		UIStyle.apply_segment_tab(btn, 10, false, 4.0)
	for btn: Button in _radius_buttons:
		UIStyle.apply_segment_tab(btn, 10, true, 4.0)
	for btn: Button in [_craft_minus, _craft_plus, _tariff_minus, _tariff_plus]:
		UIStyle.apply_tonal_button(btn, 12, 6.0)
	for btn: Button in [_checkpoint_btn, _branch_btn, _fav_filter, _order_cancel, _person_order, _person_dynasty, _theme_btn, _atmo_btn, _motion_btn, _haptics_btn, _sound_btn, _text_scale_btn, _backup_btn, _dip_dispute_btn]:
		UIStyle.apply_tonal_button(btn, 12, 8.0)
	for btn: Button in [_paint_toggle, _auto_manage_btn, _election_btn, _add_family_btn, _person_follow, _person_heal, _stories_btn, _compare_btn, _dip_city_btn, _dip_route_btn]:
		UIStyle.apply_soft_action_button(btn, 12, 8.0)
	for btn: Button in [_festival_btn, _peace_btn, _person_fav, _person_inspire, _dip_ally_btn]:
		UIStyle.apply_gold_button(btn, 12, 8.0)
	UIStyle.apply_danger_button(_dip_break_btn, 12, 8.0)
	_dip_status.add_theme_color_override("font_color", UIStyle.INK_SECONDARY)
	UIStyle.apply_danger_button(_cancel_build_btn, 12, 10.0)
	UIStyle.apply_ghost_button(_person_close, 12, 8.0)
	_rebuild_power_grid()
	_rebuild_build_grid()
	_refresh_gov()


func refresh_language() -> void:
	for index in range(TAB_KEYS.size()):
		_dock_buttons[index].text = tr(TAB_KEYS[index])
		_dock_buttons[index].accessibility_name = _dock_buttons[index].text
	for index in range(CAT_KEYS.size()):
		_cat_buttons[index].text = tr(CAT_KEYS[index])
		_cat_buttons[index].accessibility_name = _cat_buttons[index].text
	for index in range(Draft.BRUSH_RADII.size()):
		var r: int = Draft.BRUSH_RADII[index]
		_radius_buttons[index].text = "1" if r == 0 else ("R%d" % r)
		_radius_buttons[index].accessibility_name = tr("editor.single_cell") if r == 0 else tr("editor.radius_value").format({"radius": r})
	_paint_toggle.text = tr("dock.paint_mode" if _paint_mode else "dock.camera_mode")
	_checkpoint_btn.text = tr("dock.checkpoint")
	_auto_manage_btn.text = tr("build.auto")
	_cancel_build_btn.text = tr("build.cancel")
	_festival_btn.text = tr("city.festival.start")
	_branch_btn.text = tr("world.branch")
	_election_btn.text = tr("gov.election")
	_peace_btn.text = tr("gov.golden_peace")
	_gov_tax_tab_btn.text = tr("gov.tab_taxes")
	_gov_laws_tab_btn.text = tr("gov.tab_laws")
	_gov_dip_tab_btn.text = tr("gov.tab_diplomacy")
	_dip_city_btn.text = tr("dip.found_neighbor")
	_dip_route_btn.text = tr("dip.start_route")
	_dip_ally_btn.text = tr("dip.ally")
	_dip_break_btn.text = tr("dip.break_route")
	_dip_dispute_btn.text = tr("dip.dispute")
	_regime_opt.clear()
	for rk: String in REGIME_KEYS:
		_regime_opt.add_item(tr(rk))
	_regime_opt.accessibility_name = tr("gov.regime")
	_more_fam_btn.text = tr("dock.families")
	_more_chron_btn.text = tr("dock.chronicle")
	_more_codex_btn.text = tr("dock.codex")
	_more_opt_btn.text = tr("dock.options")
	_refresh_option_labels()
	_stories_btn.text = tr("stories.open_menu")
	_compare_btn.text = tr("compare.open")
	_backup_btn.text = tr("backup.export")
	if _options_note.text.is_empty():
		_options_note.text = tr("credits.summary")
	_craft_slider.accessibility_name = tr("tax.income.label").format({"rate": int(_craft_slider.value)})
	_tariff_slider.accessibility_name = tr("tax.market.label").format({"rate": int(_tariff_slider.value)})
	_refresh_codex()
	_fav_filter.text = tr("dock.favorites_only" if _favorites_only else "dock.all_people")
	_add_family_btn.text = tr("dock.add_family")
	_order_cancel.text = tr("person.close")
	_person_inspire.text = tr("person.action.inspire")
	_person_heal.text = tr("person.action.heal")
	_person_order.text = tr("person.action.order")
	_person_dynasty.text = tr("dynasty.open")
	_person_close.text = tr("person.close")
	_rebuild_power_grid()
	_rebuild_build_grid()
	_refresh_audience()
	_refresh_person_card()
	_refresh_build()
	_refresh_gov()
	_refresh_families()
	_refresh_chronicle()
	_refresh_tool_banner()


func _build_audience_card() -> void:
	_audience_card.add_theme_stylebox_override("panel", UIStyle.stylebox(
		UIStyle.SURFACE, 18, 14.0, 12.0, UIStyle.GOLD, 1, 12, Vector2(0, 3), UIStyle.SHADOW
	))
	_layout.add_child(_audience_card)
	var vbox := VBoxContainer.new()
	vbox.add_theme_constant_override("separation", 6)
	_audience_card.add_child(vbox)
	_audience_title.add_theme_font_size_override("font_size", 16)
	_audience_title.add_theme_color_override("font_color", UIStyle.GOLD)
	vbox.add_child(_audience_title)
	_audience_prompt.add_theme_font_size_override("font_size", 14)
	_audience_prompt.autowrap_mode = TextServer.AUTOWRAP_WORD_SMART
	vbox.add_child(_audience_prompt)
	var row := HBoxContainer.new()
	row.add_theme_constant_override("separation", 6)
	vbox.add_child(row)
	for index in range(3):
		var btn := Button.new()
		btn.custom_minimum_size = Vector2(48, 48)
		btn.size_flags_horizontal = Control.SIZE_EXPAND_FILL
		btn.add_theme_font_size_override("font_size", 13)
		if index == 0:
			UIStyle.apply_primary_button(btn, 12, 8.0)
		elif index == 1:
			UIStyle.apply_soft_action_button(btn, 12, 8.0)
		else:
			UIStyle.apply_tonal_button(btn, 12, 8.0)
		btn.pressed.connect(func() -> void:
			if _world != null and not _world.gov.pending_audience.is_empty():
				audience_option_selected.emit(int(_world.gov.pending_audience.id), index + 1))
		_audience_buttons.append(btn)
		row.add_child(btn)
	_audience_card.hide()


func _build_order_banner() -> void:
	_order_banner.add_theme_stylebox_override("panel", UIStyle.stylebox(
		UIStyle.ACTION_SOFT, 14, 12.0, 8.0, UIStyle.ACTION, 1, 8, Vector2(0, 2), UIStyle.SHADOW_SOFT
	))
	_tool_banner.add_theme_stylebox_override("panel", UIStyle.stylebox(
		UIStyle.ACTION_SOFT, 14, 12.0, 6.0, UIStyle.ACTION, 1, 8, Vector2(0, 2), UIStyle.SHADOW_SOFT
	))
	_tool_banner_label.add_theme_color_override("font_color", UIStyle.ACTION)
	UIStyle.apply_tonal_button(_tool_banner_action, 12, 8.0)
	_layout.add_child(_order_banner)
	var row := HBoxContainer.new()
	row.add_theme_constant_override("separation", 8)
	_order_banner.add_child(row)
	_order_label.size_flags_horizontal = Control.SIZE_EXPAND_FILL
	_order_label.add_theme_font_size_override("font_size", 14)
	_order_label.add_theme_color_override("font_color", UIStyle.ACTION)
	_order_label.autowrap_mode = TextServer.AUTOWRAP_WORD_SMART
	row.add_child(_order_label)
	row.add_child(_order_cancel)
	_order_cancel.custom_minimum_size = Vector2(48, 48)
	_order_cancel.add_theme_font_size_override("font_size", 13)
	UIStyle.apply_tonal_button(_order_cancel, 12, 10.0)
	_order_cancel.pressed.connect(func() -> void:
		set_ordering_person(0)
		resident_order_cancelled.emit())
	_order_banner.hide()


func _build_tool_banner() -> void:
	_tool_banner.add_theme_stylebox_override("panel", UIStyle.stylebox(
		UIStyle.ACTION_SOFT, 14, 12.0, 6.0, UIStyle.ACTION, 1, 8, Vector2(0, 2), UIStyle.SHADOW_SOFT
	))
	_layout.add_child(_tool_banner)
	var row := HBoxContainer.new()
	row.add_theme_constant_override("separation", 8)
	_tool_banner.add_child(row)
	_tool_banner_label.size_flags_horizontal = Control.SIZE_EXPAND_FILL
	_tool_banner_label.size_flags_vertical = Control.SIZE_SHRINK_CENTER
	_tool_banner_label.add_theme_font_size_override("font_size", 13)
	_tool_banner_label.add_theme_color_override("font_color", UIStyle.ACTION)
	_tool_banner_label.autowrap_mode = TextServer.AUTOWRAP_WORD_SMART
	row.add_child(_tool_banner_label)
	_tool_banner_action.custom_minimum_size = Vector2(48, 48)
	_tool_banner_action.add_theme_font_size_override("font_size", 12)
	UIStyle.apply_tonal_button(_tool_banner_action, 12, 8.0)
	_tool_banner_action.pressed.connect(func() -> void:
		if _active_tab == Tab.POWERS:
			_paint_toggle.button_pressed = not _paint_mode
			_toggle_paint_mode()
		elif _active_tab == Tab.BUILD:
			_select_tab(Tab.MAP))
	row.add_child(_tool_banner_action)
	_tool_banner.hide()


func _build_person_card() -> void:
	_person_card.add_theme_stylebox_override("panel", UIStyle.floating_card(18, 14.0, 12.0))
	_layout.add_child(_person_card)
	var vbox := VBoxContainer.new()
	vbox.add_theme_constant_override("separation", 6)
	_person_card.add_child(vbox)
	var top := HBoxContainer.new()
	top.add_theme_constant_override("separation", 6)
	vbox.add_child(top)
	_person_title.size_flags_horizontal = Control.SIZE_EXPAND_FILL
	_person_title.add_theme_font_size_override("font_size", 18)
	top.add_child(_person_title)
	for btn: Button in [_person_dynasty, _person_fav, _person_close]:
		top.add_child(btn)
		btn.custom_minimum_size = Vector2(48, 48)
		btn.add_theme_font_size_override("font_size", 13)
	UIStyle.apply_tonal_button(_person_dynasty, 12, 8.0)
	UIStyle.apply_gold_button(_person_fav, 12, 8.0)
	UIStyle.apply_ghost_button(_person_close, 12, 8.0)
	_person_dynasty.pressed.connect(func() -> void:
		if not _selected_person.is_empty():
			dynasty_requested.emit(int(_selected_person.id)))
	_person_fav.pressed.connect(func() -> void:
		if not _selected_person.is_empty():
			resident_favorite_requested.emit(int(_selected_person.id)))
	_person_close.pressed.connect(func() -> void:
		_selected_person = {}
		_person_card.hide()
		close_resident_requested.emit())
	_person_meta.autowrap_mode = TextServer.AUTOWRAP_WORD_SMART
	_person_meta.add_theme_font_size_override("font_size", 13)
	_person_meta.add_theme_color_override("font_color", UIStyle.INK_MUTED)
	vbox.add_child(_person_meta)
	var actions := HBoxContainer.new()
	actions.add_theme_constant_override("separation", 4)
	vbox.add_child(actions)
	for btn: Button in [_person_follow, _person_inspire, _person_heal, _person_order]:
		actions.add_child(btn)
		btn.custom_minimum_size = Vector2(48, 48)
		btn.size_flags_horizontal = Control.SIZE_EXPAND_FILL
		btn.add_theme_font_size_override("font_size", 13)
	UIStyle.apply_soft_action_button(_person_follow, 12, 6.0)
	UIStyle.apply_gold_button(_person_inspire, 12, 6.0)
	UIStyle.apply_soft_action_button(_person_heal, 12, 6.0)
	UIStyle.apply_tonal_button(_person_order, 12, 6.0)
	_person_follow.pressed.connect(func() -> void:
		if not _selected_person.is_empty():
			resident_follow_requested.emit(int(_selected_person.id)))
	_person_inspire.pressed.connect(func() -> void:
		if not _selected_person.is_empty():
			resident_inspire_requested.emit(int(_selected_person.id)))
	_person_heal.pressed.connect(func() -> void:
		if not _selected_person.is_empty():
			resident_heal_requested.emit(int(_selected_person.id)))
	_person_order.pressed.connect(func() -> void:
		if not _selected_person.is_empty():
			resident_order_started.emit(int(_selected_person.id)))
	_person_card.hide()


func _build_sheet() -> void:
	_sheet.add_theme_stylebox_override("panel", UIStyle.sheet_card(22, 14.0, 10.0))
	_layout.add_child(_sheet)
	var sheet_col := VBoxContainer.new()
	sheet_col.add_theme_constant_override("separation", 8)
	_sheet.add_child(sheet_col)

	var handle_row := CenterContainer.new()
	handle_row.mouse_filter = Control.MOUSE_FILTER_IGNORE
	_sheet_handle.color = UIStyle.LINE
	_sheet_handle.custom_minimum_size = Vector2(36, 4)
	_sheet_handle.mouse_filter = Control.MOUSE_FILTER_IGNORE
	handle_row.add_child(_sheet_handle)
	sheet_col.add_child(handle_row)

	_sheet_scroll.horizontal_scroll_mode = ScrollContainer.SCROLL_MODE_DISABLED
	_sheet_scroll.custom_minimum_size.y = 126
	sheet_col.add_child(_sheet_scroll)
	var root_box := VBoxContainer.new()
	root_box.size_flags_horizontal = Control.SIZE_EXPAND_FILL
	_sheet_scroll.add_child(root_box)

	# Powers tab
	root_box.add_child(_powers_box)
	_powers_box.add_theme_constant_override("separation", 8)
	var cat_track := _make_track()
	_powers_box.add_child(cat_track)
	var cat_row := HBoxContainer.new()
	cat_row.add_theme_constant_override("separation", 2)
	cat_track.add_child(cat_row)
	var cat_group := ButtonGroup.new()
	for index in range(CAT_KEYS.size()):
		var btn := Button.new()
		btn.toggle_mode = true
		btn.button_group = cat_group
		btn.custom_minimum_size = Vector2(48, 48)
		btn.size_flags_horizontal = Control.SIZE_EXPAND_FILL
		btn.add_theme_font_size_override("font_size", 13)
		UIStyle.apply_segment_tab(btn, 10, false, 4.0)
		btn.pressed.connect(_select_cat.bind(index))
		_cat_buttons.append(btn)
		cat_row.add_child(btn)
	_cat_buttons[_active_cat].button_pressed = true
	_power_grid.add_theme_constant_override("h_separation", 6)
	_power_grid.add_theme_constant_override("v_separation", 6)
	_powers_box.add_child(_power_grid)

	var rad_track := _make_track()
	_powers_box.add_child(rad_track)
	var rad_row := HBoxContainer.new()
	rad_row.add_theme_constant_override("separation", 2)
	rad_track.add_child(rad_row)
	var rad_group := ButtonGroup.new()
	for radius: int in Draft.BRUSH_RADII:
		var btn := Button.new()
		btn.toggle_mode = true
		btn.button_group = rad_group
		btn.custom_minimum_size = Vector2(48, 48)
		btn.size_flags_horizontal = Control.SIZE_EXPAND_FILL
		btn.add_theme_font_size_override("font_size", 13)
		UIStyle.apply_segment_tab(btn, 10, true, 4.0)
		btn.button_pressed = radius == _radius
		btn.pressed.connect(_set_radius.bind(radius))
		_radius_buttons.append(btn)
		rad_row.add_child(btn)

	var mode_row := HBoxContainer.new()
	mode_row.add_theme_constant_override("separation", 6)
	_powers_box.add_child(mode_row)
	_paint_toggle.toggle_mode = true
	_paint_toggle.button_pressed = _paint_mode
	_paint_toggle.custom_minimum_size = Vector2(48, 48)
	_paint_toggle.size_flags_horizontal = Control.SIZE_EXPAND_FILL
	_paint_toggle.add_theme_font_size_override("font_size", 14)
	UIStyle.apply_soft_action_button(_paint_toggle, 12, 10.0)
	_paint_toggle.pressed.connect(_toggle_paint_mode)
	mode_row.add_child(_paint_toggle)
	_checkpoint_btn.custom_minimum_size = Vector2(48, 48)
	_checkpoint_btn.size_flags_horizontal = Control.SIZE_EXPAND_FILL
	_checkpoint_btn.add_theme_font_size_override("font_size", 14)
	UIStyle.apply_tonal_button(_checkpoint_btn, 12, 10.0)
	_checkpoint_btn.pressed.connect(checkpoint_requested.emit)
	mode_row.add_child(_checkpoint_btn)

	# Build tab
	root_box.add_child(_build_box)
	_build_box.add_theme_constant_override("separation", 8)
	var build_top := HBoxContainer.new()
	build_top.add_theme_constant_override("separation", 6)
	_build_box.add_child(build_top)
	_build_status_pill.size_flags_horizontal = Control.SIZE_EXPAND_FILL
	_build_status_pill.add_theme_stylebox_override("panel", UIStyle.sunken_well(12, 10.0, 8.0))
	build_top.add_child(_build_status_pill)
	_build_status.add_theme_font_size_override("font_size", 13)
	_build_status.add_theme_color_override("font_color", UIStyle.INK_SECONDARY)
	_build_status.autowrap_mode = TextServer.AUTOWRAP_WORD_SMART
	_build_status_pill.add_child(_build_status)
	_auto_manage_btn.toggle_mode = true
	_auto_manage_btn.custom_minimum_size = Vector2(64, 48)
	_auto_manage_btn.add_theme_font_size_override("font_size", 13)
	UIStyle.apply_soft_action_button(_auto_manage_btn, 12, 10.0)
	_auto_manage_btn.pressed.connect(func() -> void: auto_manage_toggled.emit(_auto_manage_btn.button_pressed))
	build_top.add_child(_auto_manage_btn)
	_build_grid.add_theme_constant_override("h_separation", 6)
	_build_grid.add_theme_constant_override("v_separation", 6)
	_build_box.add_child(_build_grid)
	var queue_row := HBoxContainer.new()
	queue_row.add_theme_constant_override("separation", 6)
	_build_box.add_child(queue_row)
	_queue_list.size_flags_horizontal = Control.SIZE_EXPAND_FILL
	_queue_list.custom_minimum_size.y = 64
	_queue_list.item_selected.connect(func(_idx: int) -> void:
		_cancel_build_btn.disabled = _queue_list.get_selected_items().is_empty())
	queue_row.add_child(_queue_list)
	_cancel_build_btn.custom_minimum_size = Vector2(48, 48)
	_cancel_build_btn.add_theme_font_size_override("font_size", 13)
	UIStyle.apply_danger_button(_cancel_build_btn, 12, 10.0)
	_cancel_build_btn.disabled = true
	_cancel_build_btn.pressed.connect(func() -> void:
		var sel := _queue_list.get_selected_items()
		if not sel.is_empty() and sel[0] < _queue_ids.size():
			build_cancel_requested.emit(_queue_ids[sel[0]]))
	queue_row.add_child(_cancel_build_btn)

	# Gov & Tax tab (Taxes | Laws | Diplomacy)
	root_box.add_child(_gov_box)
	_gov_box.add_theme_constant_override("separation", 8)
	var gov_track := _make_track()
	_gov_box.add_child(gov_track)
	var gov_tabs := HBoxContainer.new()
	gov_tabs.add_theme_constant_override("separation", 2)
	gov_track.add_child(gov_tabs)
	var gov_group := ButtonGroup.new()
	var gov_tab_btns := [_gov_tax_tab_btn, _gov_laws_tab_btn, _gov_dip_tab_btn]
	for g_idx in range(gov_tab_btns.size()):
		var gbtn: Button = gov_tab_btns[g_idx]
		gbtn.toggle_mode = true
		gbtn.button_group = gov_group
		gbtn.custom_minimum_size = Vector2(48, 48)
		gbtn.size_flags_horizontal = Control.SIZE_EXPAND_FILL
		gbtn.add_theme_font_size_override("font_size", 12)
		UIStyle.apply_segment_tab(gbtn, 10, false, 4.0)
		gbtn.pressed.connect(_select_gov_sub.bind(g_idx))
		gov_tabs.add_child(gbtn)
	_gov_tax_tab_btn.button_pressed = true
	_gov_box.add_child(_gov_tax_box)
	_gov_tax_box.add_theme_constant_override("separation", 8)
	_gov_summary_box.add_theme_stylebox_override("panel", UIStyle.sunken_well(12, 10.0, 8.0))
	_gov_tax_box.add_child(_gov_summary_box)
	_gov_summary.add_theme_font_size_override("font_size", 14)
	_gov_summary.autowrap_mode = TextServer.AUTOWRAP_WORD_SMART
	_gov_summary_box.add_child(_gov_summary)
	_build_tax_control(_gov_tax_box, _craft_label, _craft_slider, _craft_minus, _craft_plus, 40)
	_build_tax_control(_gov_tax_box, _tariff_label, _tariff_slider, _tariff_minus, _tariff_plus, 30)
	_tax_preview_box.add_theme_stylebox_override("panel", UIStyle.stylebox(UIStyle.ACTION_SOFT, 12, 10.0, 6.0))
	_gov_tax_box.add_child(_tax_preview_box)
	_tax_preview.add_theme_font_size_override("font_size", 13)
	_tax_preview.add_theme_color_override("font_color", UIStyle.ACTION)
	_tax_preview.autowrap_mode = TextServer.AUTOWRAP_WORD_SMART
	_tax_preview_box.add_child(_tax_preview)
	var gov_actions := HBoxContainer.new()
	gov_actions.add_theme_constant_override("separation", 6)
	_gov_tax_box.add_child(gov_actions)
	for btn: Button in [_festival_btn, _branch_btn]:
		btn.custom_minimum_size = Vector2(48, 48)
		btn.size_flags_horizontal = Control.SIZE_EXPAND_FILL
		btn.add_theme_font_size_override("font_size", 13)
		gov_actions.add_child(btn)
	UIStyle.apply_gold_button(_festival_btn, 12, 8.0)
	UIStyle.apply_tonal_button(_branch_btn, 12, 8.0)
	_festival_btn.pressed.connect(festival_requested.emit)
	_branch_btn.pressed.connect(branch_requested.emit)
	var pol_row := HFlowContainer.new()
	pol_row.add_theme_constant_override("h_separation", 6)
	pol_row.add_theme_constant_override("v_separation", 6)
	_gov_tax_box.add_child(pol_row)
	_regime_opt.custom_minimum_size = Vector2(108, 48)
	_regime_opt.size_flags_horizontal = Control.SIZE_EXPAND_FILL
	_regime_opt.fit_to_longest_item = false
	_regime_opt.text_overrun_behavior = TextServer.OVERRUN_TRIM_ELLIPSIS
	_regime_opt.item_selected.connect(func(idx: int) -> void:
		if not _syncing_gov:
			regime_selected.emit(idx))
	pol_row.add_child(_regime_opt)
	for btn: Button in [_election_btn, _peace_btn]:
		btn.custom_minimum_size = Vector2(48, 48)
		btn.size_flags_horizontal = Control.SIZE_EXPAND_FILL
		btn.add_theme_font_size_override("font_size", 13)
		pol_row.add_child(btn)
	UIStyle.apply_soft_action_button(_election_btn, 12, 10.0)
	UIStyle.apply_gold_button(_peace_btn, 12, 10.0)
	_election_btn.pressed.connect(election_requested.emit)
	_peace_btn.pressed.connect(golden_peace_requested.emit)

	_gov_box.add_child(_gov_laws_box)
	_gov_laws_grid.add_theme_constant_override("h_separation", 6)
	_gov_laws_grid.add_theme_constant_override("v_separation", 6)
	_gov_laws_box.add_child(_gov_laws_grid)
	for l_idx in range(LAW_KEYS.size()):
		var lbtn := Button.new()
		lbtn.custom_minimum_size = Vector2(132, 48)
		lbtn.size_flags_horizontal = Control.SIZE_EXPAND_FILL
		lbtn.add_theme_font_size_override("font_size", 12)
		UIStyle.apply_tonal_button(lbtn, 12, 8.0)
		lbtn.pressed.connect(func() -> void:
			if _world != null:
				var cur := _world.gov.law_option(l_idx)
				law_changed.emit(l_idx, (cur + 1) % 3))
		_law_buttons.append(lbtn)
		_gov_laws_grid.add_child(lbtn)
	_gov_laws_box.hide()

	_gov_box.add_child(_gov_dip_box)
	_gov_dip_box.add_theme_constant_override("separation", 6)
	_dip_status.autowrap_mode = TextServer.AUTOWRAP_WORD_SMART
	_dip_status.add_theme_font_size_override("font_size", 13)
	_dip_status.add_theme_color_override("font_color", UIStyle.INK_SECONDARY)
	_gov_dip_box.add_child(_dip_status)
	var dip_grid := HFlowContainer.new()
	dip_grid.add_theme_constant_override("h_separation", 6)
	dip_grid.add_theme_constant_override("v_separation", 6)
	_gov_dip_box.add_child(dip_grid)
	for dbtn: Button in [_dip_city_btn, _dip_route_btn, _dip_ally_btn, _dip_break_btn, _dip_dispute_btn]:
		dbtn.custom_minimum_size = Vector2(110, 48)
		dbtn.size_flags_horizontal = Control.SIZE_EXPAND_FILL
		dbtn.add_theme_font_size_override("font_size", 12)
		dip_grid.add_child(dbtn)
	UIStyle.apply_soft_action_button(_dip_city_btn, 12, 8.0)
	UIStyle.apply_soft_action_button(_dip_route_btn, 12, 8.0)
	UIStyle.apply_gold_button(_dip_ally_btn, 12, 8.0)
	UIStyle.apply_danger_button(_dip_break_btn, 12, 8.0)
	UIStyle.apply_tonal_button(_dip_dispute_btn, 12, 8.0)
	_dip_city_btn.pressed.connect(neighbor_founded.emit)
	_dip_route_btn.pressed.connect(func() -> void:
		if _world != null and not _world.diplomacy.cities.is_empty():
			trade_route_requested.emit(int(_world.diplomacy.cities[0].id)))
	_dip_ally_btn.pressed.connect(func() -> void:
		if _world != null and not _world.diplomacy.cities.is_empty():
			alliance_requested.emit(int(_world.diplomacy.cities[0].id)))
	_dip_break_btn.pressed.connect(func() -> void:
		if _world != null and not _world.diplomacy.trade_routes.is_empty():
			break_route_requested.emit(int(_world.diplomacy.trade_routes[0].id)))
	_dip_dispute_btn.pressed.connect(func() -> void:
		if _world != null and not _world.diplomacy.cities.is_empty():
			dispute_requested.emit(int(_world.diplomacy.cities[0].id)))
	_gov_dip_box.hide()

	# More tab (Families + Chronicle + Codex)
	root_box.add_child(_more_box)
	_more_box.add_theme_constant_override("separation", 8)
	var more_track := _make_track()
	_more_box.add_child(more_track)
	var more_tabs := HBoxContainer.new()
	more_tabs.add_theme_constant_override("separation", 2)
	more_track.add_child(more_tabs)
	var more_group := ButtonGroup.new()
	var more_btns := [_more_fam_btn, _more_chron_btn, _more_codex_btn, _more_opt_btn]
	for idx in range(more_btns.size()):
		var btn: Button = more_btns[idx]
		btn.toggle_mode = true
		btn.button_group = more_group
		btn.custom_minimum_size = Vector2(48, 48)
		btn.size_flags_horizontal = Control.SIZE_EXPAND_FILL
		btn.add_theme_font_size_override("font_size", 12)
		UIStyle.apply_segment_tab(btn, 10, false, 4.0)
		btn.pressed.connect(_select_more.bind(idx))
		more_tabs.add_child(btn)
	_more_fam_btn.button_pressed = true
	_more_box.add_child(_families_box)
	_families_box.add_theme_constant_override("separation", 6)
	var fam_top := HBoxContainer.new()
	fam_top.add_theme_constant_override("separation", 6)
	_families_box.add_child(fam_top)
	_fav_filter.toggle_mode = true
	_fav_filter.custom_minimum_size = Vector2(48, 48)
	_fav_filter.size_flags_horizontal = Control.SIZE_EXPAND_FILL
	_fav_filter.add_theme_font_size_override("font_size", 13)
	UIStyle.apply_tonal_button(_fav_filter, 12, 8.0)
	_fav_filter.pressed.connect(func() -> void:
		_favorites_only = _fav_filter.button_pressed
		_fav_filter.text = tr("dock.favorites_only" if _favorites_only else "dock.all_people")
		_refresh_families())
	fam_top.add_child(_fav_filter)
	_add_family_btn.custom_minimum_size = Vector2(48, 48)
	_add_family_btn.size_flags_horizontal = Control.SIZE_EXPAND_FILL
	_add_family_btn.add_theme_font_size_override("font_size", 13)
	UIStyle.apply_soft_action_button(_add_family_btn, 12, 8.0)
	_add_family_btn.pressed.connect(add_family_requested.emit)
	fam_top.add_child(_add_family_btn)
	_family_list.custom_minimum_size.y = 84
	_family_list.item_selected.connect(func(idx: int) -> void:
		if idx >= 0 and idx < _family_ids.size():
			var fid := _family_ids[idx]
			_select_tab(Tab.MAP)
			resident_focus_requested.emit(fid))
	_families_box.add_child(_family_list)
	_more_box.add_child(_chronicle_box)
	_chronicle_list.custom_minimum_size.y = 108
	_chronicle_box.add_child(_chronicle_list)
	_chronicle_box.hide()
	_more_box.add_child(_codex_box)
	_codex_well.add_theme_stylebox_override("panel", UIStyle.sunken_well(12, 12.0, 10.0))
	_codex_box.add_child(_codex_well)
	_codex_label.autowrap_mode = TextServer.AUTOWRAP_WORD_SMART
	_codex_label.add_theme_font_size_override("font_size", 14)
	_codex_well.add_child(_codex_label)
	_codex_box.hide()

	_more_box.add_child(_options_box)
	_options_box.add_theme_constant_override("separation", 6)
	var pref_grid := HFlowContainer.new()
	pref_grid.add_theme_constant_override("h_separation", 6)
	pref_grid.add_theme_constant_override("v_separation", 6)
	_options_box.add_child(pref_grid)
	for btn: Button in [_theme_btn, _atmo_btn, _motion_btn, _haptics_btn, _sound_btn, _text_scale_btn]:
		btn.custom_minimum_size = Vector2(120, 48)
		btn.size_flags_horizontal = Control.SIZE_EXPAND_FILL
		btn.add_theme_font_size_override("font_size", 13)
		UIStyle.apply_tonal_button(btn, 12, 8.0)
		pref_grid.add_child(btn)
	_theme_btn.pressed.connect(theme_toggle_requested.emit)
	_atmo_btn.pressed.connect(atmosphere_toggle_requested.emit)
	_motion_btn.pressed.connect(motion_toggle_requested.emit)
	_haptics_btn.pressed.connect(haptics_toggle_requested.emit)
	_sound_btn.pressed.connect(sound_toggle_requested.emit)
	_text_scale_btn.pressed.connect(text_scale_requested.emit)
	var tool_row := HFlowContainer.new()
	tool_row.add_theme_constant_override("h_separation", 6)
	tool_row.add_theme_constant_override("v_separation", 6)
	_options_box.add_child(tool_row)
	for btn: Button in [_stories_btn, _compare_btn, _backup_btn]:
		btn.custom_minimum_size = Vector2(96, 48)
		btn.size_flags_horizontal = Control.SIZE_EXPAND_FILL
		btn.add_theme_font_size_override("font_size", 13)
		tool_row.add_child(btn)
	UIStyle.apply_soft_action_button(_stories_btn, 12, 8.0)
	UIStyle.apply_soft_action_button(_compare_btn, 12, 8.0)
	UIStyle.apply_tonal_button(_backup_btn, 12, 8.0)
	_stories_btn.pressed.connect(stories_requested.emit)
	_compare_btn.pressed.connect(compare_requested.emit)
	_backup_btn.pressed.connect(backup_export_requested.emit)
	_options_note.autowrap_mode = TextServer.AUTOWRAP_WORD_SMART
	_options_note.add_theme_font_size_override("font_size", 12)
	_options_note.add_theme_color_override("font_color", UIStyle.INK_MUTED)
	_options_box.add_child(_options_note)
	_options_box.hide()
	_sheet.hide()


func _refresh_option_labels() -> void:
	_theme_btn.text = tr("opt.theme_dark" if _pref_dark else "opt.theme_light")
	_atmo_btn.text = tr("opt.atmo_lanterns" if _pref_lanterns else "opt.atmo_morning")
	_motion_btn.text = tr("opt.motion_reduced" if _pref_reduce_motion else "opt.motion_normal")
	_haptics_btn.text = tr("opt.haptics_on" if _pref_haptics else "opt.haptics_off")
	_sound_btn.text = tr("opt.sound_on" if _pref_sound else "opt.sound_off")
	_text_scale_btn.text = tr("opt.text_scale").format({"pct": int(roundf(_pref_text_scale * 100.0))})
	for btn: Button in [_theme_btn, _atmo_btn, _motion_btn, _haptics_btn, _sound_btn, _text_scale_btn]:
		btn.accessibility_name = btn.text


func set_codex(summary: Dictionary) -> void:
	_codex_summary = summary
	_refresh_codex()


func _refresh_codex() -> void:
	var txt := tr("codex.summary").format({
		"biomes": _codex_summary.get("biomes", 0),
		"eras": _codex_summary.get("eras", 1),
		"powers": _codex_summary.get("powers", 0),
		"structures": _codex_summary.get("structures", 0),
		"formats": _codex_summary.get("formats", 1),
	})
	if _world != null:
		var specs: Array[String] = []
		for bk: String in BRANCH_KEYS.keys():
			var marks := int(_world.economy.branch_marks.get(bk, 0))
			var rank_mark := "★★" if marks >= 5 else ("★" if marks >= 2 else "")
			specs.append("%s %d/5 %s" % [tr(BRANCH_KEYS[bk]), mini(5, marks), rank_mark])
		txt += "\n" + " · ".join(specs)
	_codex_label.text = txt


func _make_track() -> PanelContainer:
	var track := PanelContainer.new()
	track.add_theme_stylebox_override("panel", UIStyle.sunken_well(14, 4.0, 4.0))
	_tracks.append(track)
	return track


func _build_tax_control(parent: VBoxContainer, label: Label, slider: HSlider, minus: Button, plus: Button, max_val: int) -> void:
	label.add_theme_font_size_override("font_size", 13)
	label.add_theme_color_override("font_color", UIStyle.INK_SECONDARY)
	parent.add_child(label)
	var row := HBoxContainer.new()
	row.add_theme_constant_override("separation", 6)
	parent.add_child(row)
	minus.text = "−5%"
	plus.text = "+5%"
	minus.custom_minimum_size = Vector2(48, 48)
	plus.custom_minimum_size = Vector2(48, 48)
	minus.add_theme_font_size_override("font_size", 13)
	plus.add_theme_font_size_override("font_size", 13)
	UIStyle.apply_tonal_button(minus, 12, 6.0)
	UIStyle.apply_tonal_button(plus, 12, 6.0)
	slider.min_value = 0
	slider.max_value = max_val
	slider.step = 5
	slider.size_flags_horizontal = Control.SIZE_EXPAND_FILL
	slider.size_flags_vertical = Control.SIZE_SHRINK_CENTER
	slider.custom_minimum_size.y = 48
	row.add_child(minus)
	row.add_child(slider)
	row.add_child(plus)
	minus.pressed.connect(func() -> void: slider.value = maxf(0, slider.value - 5))
	plus.pressed.connect(func() -> void: slider.value = minf(max_val, slider.value + 5))
	slider.value_changed.connect(func(_val: float) -> void: _on_tax_slider_changed())


func _build_dock() -> void:
	_dock_panel.add_theme_stylebox_override("panel", UIStyle.floating_card(26, 6.0, 5.0))
	_layout.add_child(_dock_panel)
	var row := HBoxContainer.new()
	row.add_theme_constant_override("separation", 2)
	_dock_panel.add_child(row)
	var group := ButtonGroup.new()
	for index in range(TAB_KEYS.size()):
		var btn := Button.new()
		btn.toggle_mode = true
		btn.button_group = group
		btn.custom_minimum_size = Vector2(48, 48)
		btn.size_flags_horizontal = Control.SIZE_EXPAND_FILL
		btn.clip_text = false
		btn.add_theme_font_size_override("font_size", 13)
		UIStyle.apply_segment_tab(btn, 20, true, 4.0)
		btn.pressed.connect(_select_tab.bind(index))
		_dock_buttons.append(btn)
		row.add_child(btn)


func _select_tab(tab: int) -> void:
	_active_tab = tab
	for index in range(_dock_buttons.size()):
		_dock_buttons[index].button_pressed = index == tab
	_sheet.visible = tab != Tab.MAP
	_powers_box.visible = tab == Tab.POWERS
	_build_box.visible = tab == Tab.BUILD
	_gov_box.visible = tab == Tab.GOV
	_more_box.visible = tab == Tab.MORE
	if tab == Tab.BUILD:
		_refresh_build()
	elif tab == Tab.GOV:
		_refresh_gov()
	elif tab == Tab.MORE:
		_refresh_families()
		_refresh_chronicle()
	tab_changed.emit(tab)
	paint_mode_changed.emit(is_paint_active())
	_refresh_tool_banner()


func _select_more(subtab: int) -> void:
	_more_subtab = subtab
	_more_fam_btn.button_pressed = subtab == 0
	_more_chron_btn.button_pressed = subtab == 1
	_more_codex_btn.button_pressed = subtab == 2
	_more_opt_btn.button_pressed = subtab == 3
	_families_box.visible = subtab == 0
	_chronicle_box.visible = subtab == 1
	_codex_box.visible = subtab == 2
	_options_box.visible = subtab == 3


func _select_gov_sub(sub: int) -> void:
	_gov_subtab = sub
	_gov_tax_tab_btn.button_pressed = sub == 0
	_gov_laws_tab_btn.button_pressed = sub == 1
	_gov_dip_tab_btn.button_pressed = sub == 2
	_gov_tax_box.visible = sub == 0
	_gov_laws_box.visible = sub == 1
	_gov_dip_box.visible = sub == 2


func _select_cat(cat: int) -> void:
	_active_cat = cat
	_rebuild_power_grid()
	var list: Array = POWERS_BY_CAT[cat]
	if not list.is_empty():
		_select_power(list[0].id)


func _rebuild_power_grid() -> void:
	for child in _power_grid.get_children():
		_power_grid.remove_child(child)
		child.queue_free()
	_power_buttons.clear()
	var group := ButtonGroup.new()
	for item: Dictionary in POWERS_BY_CAT[_active_cat]:
		var btn := Button.new()
		btn.toggle_mode = true
		btn.button_group = group
		btn.text = tr(item.key)
		btn.custom_minimum_size = Vector2(48, 48)
		btn.add_theme_font_size_override("font_size", 13)
		UIStyle.apply_tonal_button(btn, 12, 10.0)
		btn.button_pressed = item.id == _active_power
		btn.pressed.connect(_select_power.bind(item.id))
		_power_buttons[item.id] = btn
		_power_grid.add_child(btn)


func _rebuild_build_grid() -> void:
	for child in _build_grid.get_children():
		_build_grid.remove_child(child)
		child.queue_free()
	_build_buttons.clear()
	var group := ButtonGroup.new()
	var current_era := _world.economy.era if _world != null else 1
	for kind: String in BUILD_KINDS:
		var spec: Dictionary = Economy.CATALOG[kind]
		var btn := Button.new()
		btn.toggle_mode = true
		btn.button_group = group
		btn.text = tr("build." + kind)
		btn.custom_minimum_size = Vector2(48, 48)
		btn.add_theme_font_size_override("font_size", 13)
		UIStyle.apply_tonal_button(btn, 12, 10.0)
		btn.disabled = current_era < int(spec.era)
		btn.button_pressed = kind == _active_build
		btn.pressed.connect(func() -> void:
			_active_build = kind
			_refresh_tool_banner())
		_build_buttons[kind] = btn
		_build_grid.add_child(btn)


func _select_power(kind: String) -> void:
	_active_power = kind
	for pid: String in _power_buttons:
		_power_buttons[pid].button_pressed = pid == kind
	power_selected.emit(_active_power, _radius, is_paint_active())
	_refresh_tool_banner()


func _set_radius(radius: int) -> void:
	_radius = radius
	power_selected.emit(_active_power, _radius, is_paint_active())
	_refresh_tool_banner()


func _toggle_paint_mode() -> void:
	_paint_mode = _paint_toggle.button_pressed
	_paint_toggle.text = tr("dock.paint_mode" if _paint_mode else "dock.camera_mode")
	paint_mode_changed.emit(is_paint_active())
	_refresh_tool_banner()


func _refresh_tool_banner() -> void:
	if _active_tab == Tab.POWERS:
		_tool_banner.show()
		if _paint_mode:
			var pkey := _power_label_key(_active_power)
			var area := tr("editor.single_cell") if _radius == 0 else ("R%d" % _radius)
			_tool_banner_label.text = tr("dock.banner_power").format({"name": tr(pkey), "area": area})
			_tool_banner_action.text = tr("dock.camera_mode")
		else:
			_tool_banner_label.text = tr("dock.banner_camera")
			_tool_banner_action.text = tr("dock.paint_mode")
	elif _active_tab == Tab.BUILD:
		_tool_banner.show()
		var spec: Dictionary = Economy.CATALOG.get(_active_build, {})
		_tool_banner_label.text = tr("dock.banner_build").format({
			"name": tr("build." + _active_build),
			"wood": int(spec.get("wood", 0)),
			"stone": int(spec.get("stone", 0)),
			"coins": int(spec.get("coins", 0)),
		})
		_tool_banner_action.text = tr("dock.hide_sheet")
	else:
		_tool_banner.hide()


func _power_label_key(power_id: String) -> String:
	for cat_list: Array in POWERS_BY_CAT:
		for item: Dictionary in cat_list:
			if str(item.get("id", "")) == power_id:
				return str(item.get("key", "power.rain"))
	return "power.rain"


func _on_tax_slider_changed() -> void:
	if _syncing_gov or _world == null:
		return
	var craft := int(_craft_slider.value)
	var tariff := int(_tariff_slider.value)
	_update_tax_preview(craft, tariff)
	tax_rates_requested.emit(craft, tariff, _world.gov.property_tax, _world.gov.exempt_vocation)


func _update_tax_preview(craft: int, tariff: int) -> void:
	_craft_label.text = tr("tax.income.label").format({"rate": craft})
	_tariff_label.text = tr("tax.market.label").format({"rate": tariff})
	if _world == null:
		return
	var workers := 0
	for p in _world.residents:
		if p.alive and int(p.age) >= 18:
			workers += 1
	var taxed_houses := 0
	for h in _world.houses:
		if int(h.get("level", 1)) >= 2:
			taxed_houses += 1
	var preview := _world.gov.preview_tax_impact(craft, tariff, _world.gov.property_tax, workers, taxed_houses)
	var text := tr("tax.preview.balance").format({"coins": preview.seasonal_revenue})
	if preview.protest_risk:
		text += " · " + tr("tax.warning.protest")
		_tax_preview_box.add_theme_stylebox_override("panel", UIStyle.stylebox(UIStyle.ERROR_SOFT, 12, 10.0, 6.0))
		_tax_preview.add_theme_color_override("font_color", UIStyle.ERROR)
	else:
		_tax_preview_box.add_theme_stylebox_override("panel", UIStyle.stylebox(UIStyle.ACTION_SOFT, 12, 10.0, 6.0))
		_tax_preview.add_theme_color_override("font_color", UIStyle.ACTION)
	_tax_preview.text = text


func _refresh_audience() -> void:
	if _world == null or _world.gov.pending_audience.is_empty():
		_audience_card.hide()
		return
	var aud := _world.gov.pending_audience
	_audience_title.text = tr("audience.prompt").format({"faction": tr(str(aud.faction_key))})
	_audience_prompt.text = tr(str(aud.prompt_key))
	var opts: Array = aud.get("options", [])
	for index in range(_audience_buttons.size()):
		if index < opts.size():
			_audience_buttons[index].text = tr(str(opts[index].label_key))
			_audience_buttons[index].show()
		else:
			_audience_buttons[index].hide()
	_audience_card.show()


func _refresh_build() -> void:
	if _world == null:
		return
	_build_status.text = tr("build.status").format({
		"era": _world.economy.era,
		"wood": _world.economy.wood,
		"stone": _world.economy.stone,
		"coins": _world.economy.treasury,
	})
	_auto_manage_btn.button_pressed = _world.economy.auto_manage
	for kind: String in _build_buttons:
		var spec: Dictionary = Economy.CATALOG[kind]
		_build_buttons[kind].disabled = _world.economy.era < int(spec.era)
	_queue_list.clear()
	_queue_ids.clear()
	for b in _world.economy.build_queue:
		var line := "%s (%d/%d) · %s" % [tr("build." + str(b.kind)), int(b.progress), int(b.work_needed), tr(str(b.status_key))]
		_queue_list.add_item(line)
		_queue_ids.append(int(b.id))
	_cancel_build_btn.disabled = true


func _refresh_gov() -> void:
	if _world == null:
		return
	_syncing_gov = true
	_gov_summary.text = tr("gov.summary").format({
		"era": _world.economy.era,
		"coins": _world.economy.treasury,
		"trust": _world.gov.trust,
	})
	_craft_slider.value = _world.gov.craft_tax_rate
	_tariff_slider.value = _world.gov.market_tariff_rate
	_regime_opt.select(clampi(_world.gov.regime, 0, REGIME_KEYS.size() - 1))
	_update_tax_preview(_world.gov.craft_tax_rate, _world.gov.market_tariff_rate)
	_festival_btn.disabled = _world.economy.treasury < 15 or _world.economy.food < 12
	for l_idx in range(_law_buttons.size()):
		var opt := _world.gov.law_option(l_idx)
		_law_buttons[l_idx].text = "%s · %s" % [tr(LAW_KEYS[l_idx]), tr("law.opt_%d" % opt)]
		if opt > 0:
			UIStyle.apply_soft_action_button(_law_buttons[l_idx], 12, 8.0)
		else:
			UIStyle.apply_tonal_button(_law_buttons[l_idx], 12, 8.0)
	var cities := _world.diplomacy.cities
	var routes := _world.diplomacy.trade_routes
	if cities.is_empty():
		_dip_status.text = tr("dip.no_neighbors")
	else:
		var c := cities[0]
		var state_key := "dip.state_dispute" if bool(c.get("dispute_active", false)) else ("dip.state_allied" if bool(c.get("alliance", false)) else "dip.state_neutral")
		_dip_status.text = tr("dip.status_line").format({
			"count": cities.size(),
			"name": str(c.name),
			"rel": int(c.get("relation", 0)),
			"state": tr(state_key),
			"routes": routes.size(),
		})
	_dip_route_btn.disabled = cities.is_empty() or _world.economy.treasury < 10
	_dip_ally_btn.disabled = cities.is_empty()
	_dip_break_btn.disabled = routes.is_empty()
	_dip_dispute_btn.disabled = cities.is_empty()
	_syncing_gov = false


func _refresh_person_card() -> void:
	if _selected_person.is_empty():
		return
	var xp := int(_selected_person.get("craft_xp", 0))
	var rank_key := "rank.master" if xp >= 120 else ("rank.practitioner" if xp >= 30 else "rank.apprentice")
	var voc_idx := clampi(int(_selected_person.get("vocation", 0)), 0, VOCATION_KEYS.size() - 1)
	var fav := bool(_selected_person.get("favorite", false))
	_person_title.text = ("%s ★" % _selected_person.name) if fav else str(_selected_person.name)
	_person_fav.text = "★" if fav else "☆"
	_person_fav.accessibility_name = tr("person.action.favorite")
	_person_follow.text = tr("person.stop" if _following else "person.follow")
	var mood := int(_selected_person.get("mood", 0))
	var health := int(_selected_person.get("health", 100))
	var action_text := tr(str(_selected_person.get("last_action", "action.settled")))
	_person_meta.text = tr("dock.person_summary").format({
		"age": _selected_person.age,
		"rank": tr(rank_key),
		"vocation": tr(VOCATION_KEYS[voc_idx]),
		"mood": mood,
		"health": health,
		"action": action_text,
	})


func _refresh_families() -> void:
	_family_list.clear()
	_family_ids.clear()
	if _world == null:
		return
	for person in _world.residents:
		if not person.alive:
			continue
		if _favorites_only and not bool(person.get("favorite", false)):
			continue
		var prefix := "★ " if bool(person.get("favorite", false)) else ""
		var label := "%s%s · %d" % [prefix, person.name, int(person.age)]
		_family_list.add_item(label)
		_family_ids.append(int(person.id))


func _refresh_chronicle() -> void:
	_chronicle_list.clear()
	if _world == null:
		return
	var idx := _world.events.size() - 1
	while idx >= 0:
		var ev: Dictionary = _world.events[idx]
		var params: Dictionary = ev.get("params", {}).duplicate()
		if params.has("kind"):
			params["kind"] = tr("build." + str(params["kind"]))
		if params.has("branch") and BRANCH_KEYS.has(str(params["branch"])):
			params["branch"] = tr(BRANCH_KEYS[str(params["branch"])])
		var body := tr(str(ev.key)).format(params)
		_chronicle_list.add_item("%s · %s" % [tr("dock.day_short").format({"day": ev.day}), body])
		idx -= 1


func _update_layout() -> void:
	var wide := size.x > size.y
	if wide:
		_sheet_scroll.custom_minimum_size.y = 100
	elif size.y >= 680:
		_sheet_scroll.custom_minimum_size.y = 256
	else:
		_sheet_scroll.custom_minimum_size.y = 148
	_family_list.custom_minimum_size.y = 72 if wide else 112
	_chronicle_list.custom_minimum_size.y = 92 if wide else 148
