extends Control

signal pause_requested
signal step_requested
signal speed_requested
signal language_requested
signal zoom_requested(direction: int)
signal atlas_requested
signal lia_requested
signal resident_requested(id: int)
signal follow_requested
signal close_inspection_requested
signal flood_requested
signal flood_policy_requested(choice: int)
signal flood_replay_requested
signal flood_focus_requested
signal library_requested
signal new_world_requested
signal stories_requested
signal editor_preview_closed
signal living_exit_requested
signal lens_changed(lens_index: int)

const UIStyle = preload("res://ui/ui_style.gd")
const TURN_KEYS := ["clock.dawn", "clock.work", "clock.distribution", "clock.close"]
const SCALE_KEYS := ["view.atlas", "view.village", "view.street", "view.person"]
const SEASON_KEYS := ["season.waters", "season.flowers", "season.sun", "season.mist"]
const LENS_KEYS := ["lens.normal", "lens.water", "lens.wealth", "lens.mood"]
const Flood = preload("res://sim/world/first_flood.gd")
const Living = preload("res://sim/world/living_world.gd")
const FloodLibrary = preload("res://ui/flood_library.gd")
const ValleyEditor = preload("res://ui/valley_editor.gd")
const FamilyEditor = preload("res://ui/family_editor.gd")
const PillDock = preload("res://ui/pill_dock.gd")
const StoryPicker = preload("res://ui/story_picker.gd")
const BranchComparator = preload("res://ui/branch_comparator.gd")
const DynastyTree = preload("res://ui/dynasty_tree.gd")
const Residents = preload("res://content/scenarios/figueira_residents.gd")

var _safe_frame := Control.new()
var _modal_scrim := ColorRect.new()
var _top_container := BoxContainer.new()
var _title_card := PanelContainer.new()
var _place := Label.new()
var _title := Label.new()
var _time := Label.new()
var _state := Label.new()
var _warning := Label.new()
var _storage_warning := Label.new()
var _play := Button.new()
var _speed := Button.new()
var _step := Button.new()
var _language := Button.new()
var _controls_panel := PanelContainer.new()
var _header := HBoxContainer.new()
var _top_spacer := Control.new()
var _clock_actions := HBoxContainer.new()
var _scale_label := Label.new()
var _zoom_out := Button.new()
var _zoom_in := Button.new()
var _atlas := Button.new()
var _lia := Button.new()
var _inspection := VBoxContainer.new()
var _person_title := Label.new()
var _person_description := Label.new()
var _follow := Button.new()
var _close_inspection := Button.new()
var _resident_picker := OptionButton.new()
var _person: Dictionary = {}
var _flood := Button.new()
var _open_library := Button.new()
var _return_to_editor := Button.new()
var _exit_living := Button.new()
var _lens := Button.new()
var _home_cta_row := HBoxContainer.new()
var _new_world_btn := Button.new()
var _stories_home_btn := Button.new()
var _living_bar := PanelContainer.new()
var _living_date := Label.new()
var _living_vitals := Label.new()
var _living_play := Button.new()
var _living_speed := Button.new()
var _living_step := Button.new()
var library := FloodLibrary.new()
var editor := ValleyEditor.new()
var family_editor := FamilyEditor.new()
var pill_dock := PillDock.new()
var story_picker := StoryPicker.new()
var comparator := BranchComparator.new()
var dynasty_tree := DynastyTree.new()
var _flood_frame := VBoxContainer.new()
var _flood_title := Label.new()
var _flood_focus := Button.new()
var _flood_text := Label.new()
var _flood_choices := HBoxContainer.new()
var _open_reserve := Button.new()
var _close_reserve := Button.new()
var _delegate := Button.new()
var _replay := Button.new()
var _top_actions_row := HBoxContainer.new()
var _view_scale := 0
var _following := false
var _inspecting := false
var _in_flood := false
var _flood_priority := false
var _preview_seed := -1
var _living_mode := false
var _living_title := ""
var _living_season := 0
var _lens_index := 0


func _ready() -> void:
	theme = UIStyle.build_base_theme()
	_modal_scrim.color = Color(0.08, 0.14, 0.14, 0.28)
	_modal_scrim.set_anchors_and_offsets_preset(Control.PRESET_FULL_RECT)
	_modal_scrim.mouse_filter = Control.MOUSE_FILTER_STOP
	_modal_scrim.hide()
	add_child(_modal_scrim)
	_safe_frame.mouse_filter = Control.MOUSE_FILTER_IGNORE
	add_child(_safe_frame)
	_safe_frame.set_anchors_and_offsets_preset(Control.PRESET_FULL_RECT)
	_build_header()
	_build_controls()
	_safe_frame.add_child(pill_dock)
	pill_dock.set_anchors_and_offsets_preset(Control.PRESET_FULL_RECT)
	pill_dock.hide()
	_safe_frame.add_child(library)
	library.set_anchors_and_offsets_preset(Control.PRESET_FULL_RECT)
	library.add_theme_stylebox_override("panel", UIStyle.modal_sheet(20))
	library.hide()
	library.visibility_changed.connect(_sync_modal_scrim)
	_safe_frame.add_child(editor)
	editor.set_anchors_and_offsets_preset(Control.PRESET_FULL_RECT)
	editor.add_theme_stylebox_override("panel", UIStyle.modal_sheet(20))
	editor.hide()
	editor.visibility_changed.connect(_sync_modal_scrim)
	_safe_frame.add_child(family_editor)
	family_editor.set_anchors_and_offsets_preset(Control.PRESET_FULL_RECT)
	family_editor.add_theme_stylebox_override("panel", UIStyle.modal_sheet(20))
	family_editor.hide()
	family_editor.visibility_changed.connect(_sync_modal_scrim)
	_safe_frame.add_child(story_picker)
	story_picker.set_anchors_and_offsets_preset(Control.PRESET_FULL_RECT)
	story_picker.hide()
	story_picker.visibility_changed.connect(_sync_modal_scrim)
	_safe_frame.add_child(comparator)
	comparator.set_anchors_and_offsets_preset(Control.PRESET_FULL_RECT)
	comparator.hide()
	comparator.visibility_changed.connect(_sync_modal_scrim)
	_safe_frame.add_child(dynasty_tree)
	dynasty_tree.set_anchors_and_offsets_preset(Control.PRESET_FULL_RECT)
	dynasty_tree.hide()
	dynasty_tree.visibility_changed.connect(_sync_modal_scrim)
	resized.connect(_update_safe_area)
	_update_safe_area()


func _notification(what: int) -> void:
	if what == NOTIFICATION_APPLICATION_RESUMED and is_node_ready():
		_update_safe_area.call_deferred()


func refresh(day: int, year: int, turn: int, paused: bool, speed: int) -> void:
	_place.text = (tr("living.subtitle") if _living_mode else
		(tr("foundation.location") if _preview_seed < 0 else tr("editor.generated")))
	_title.text = _living_title if (_living_mode and not _living_title.is_empty()) else tr("foundation.name")
	_time.text = (tr("clock.date").format({"day": day, "year": year}) if _preview_seed < 0 else
		tr("editor.seed_short") + " " + str(_preview_seed))
	_state.text = tr(TURN_KEYS[turn]) if _preview_seed < 0 else ""
	_state.visible = not _state.text.is_empty()
	_play.text = tr("clock.resume" if paused else "clock.pause")
	_step.text = tr("clock.step")
	_speed.text = "%d×" % speed
	_speed.tooltip_text = tr("clock.speed")
	_speed.accessibility_name = "%s %s" % [tr("clock.speed"), _speed.text]
	_living_date.text = tr("living.date").format({"day": day, "season": tr(SEASON_KEYS[_living_season])})
	_living_play.text = "▶" if paused else "⏸"
	_living_play.accessibility_name = tr("clock.resume" if paused else "clock.pause")
	if paused:
		UIStyle.apply_primary_button(_living_play, 12, 10.0)
	else:
		UIStyle.apply_soft_action_button(_living_play, 12, 10.0)
	_living_speed.text = _speed.text
	_living_speed.accessibility_name = _speed.accessibility_name
	_living_step.text = tr("clock.step")
	_exit_living.text = tr("living.exit")
	_lens.text = tr(LENS_KEYS[_lens_index])
	_lens.accessibility_name = tr("lens.title")
	_sync_lens_style()
	_language.text = tr("language.switch")
	_language.accessibility_name = tr("language.label")
	_warning.text = tr("language.save_error")
	_storage_warning.text = tr("library.error")
	_zoom_in.accessibility_name = tr("view.zoom_in")
	_zoom_out.accessibility_name = tr("view.zoom_out")
	_atlas.text = tr("view.reset")
	_lia.text = tr("person.name")
	_lia.accessibility_name = tr("person.inspect")
	_flood.text = tr("flood.exit" if _in_flood else "flood.enter")
	_refresh_person()
	if _resident_picker.item_count > 0:
		_resident_picker.set_item_text(0, tr("resident.choose"))
	_close_inspection.text = tr("person.close")
	_open_library.text = tr("library.title")
	_new_world_btn.text = tr("home.new_world")
	_stories_home_btn.text = tr("stories.open_menu")
	_return_to_editor.text = tr("editor.return")
	set_view_scale(_view_scale)
	set_following(_following)
	library.refresh_language()
	editor.refresh_language()
	family_editor.refresh_language()
	pill_dock.refresh_language()
	story_picker.refresh_texts()
	comparator.refresh_texts()
	dynasty_tree.refresh_texts()


func refresh_palette() -> void:
	theme = UIStyle.build_base_theme()
	_title_card.add_theme_stylebox_override("panel", UIStyle.floating_card(16, 10.0, 6.0))
	_living_bar.add_theme_stylebox_override("panel", UIStyle.floating_card(14, 10.0, 6.0))
	_controls_panel.add_theme_stylebox_override("panel", UIStyle.floating_card(20, 12.0, 10.0))
	_place.add_theme_color_override("font_color", UIStyle.ACTION)
	_scale_label.add_theme_color_override("font_color", UIStyle.INK_SECONDARY)
	_state.add_theme_color_override("font_color", UIStyle.INK_SECONDARY)
	_person_description.add_theme_color_override("font_color", UIStyle.INK_MUTED)
	_flood_text.add_theme_color_override("font_color", UIStyle.INK_SECONDARY)
	UIStyle.apply_tonal_button(_open_library, 12, 8.0)
	UIStyle.apply_ghost_button(_language, 12, 8.0)
	UIStyle.apply_danger_button(_exit_living, 12, 8.0)
	UIStyle.apply_primary_button(_new_world_btn, 12, 10.0)
	UIStyle.apply_gold_button(_stories_home_btn, 12, 10.0)
	UIStyle.apply_tonal_button(_lia, 12, 8.0)
	UIStyle.apply_soft_action_button(_return_to_editor, 12, 10.0)
	UIStyle.apply_tonal_button(_living_speed, 12, 6.0)
	UIStyle.apply_tonal_button(_living_step, 12, 6.0)
	UIStyle.apply_primary_button(_play, 12, 8.0)
	UIStyle.apply_tonal_button(_speed, 12, 6.0)
	UIStyle.apply_tonal_button(_step, 12, 8.0)
	for btn: Button in [_zoom_out, _zoom_in, _atlas]:
		UIStyle.apply_tonal_button(btn, 12, 10.0)
	_living_vitals.add_theme_color_override("font_color", UIStyle.INK_SECONDARY)
	_sync_lens_style()
	library.refresh_palette()
	editor.add_theme_stylebox_override("panel", UIStyle.modal_sheet(20))
	family_editor.add_theme_stylebox_override("panel", UIStyle.modal_sheet(20))
	pill_dock.refresh_palette()
	story_picker.refresh_palette()
	comparator.refresh_palette()
	dynasty_tree.refresh_palette()


func set_view_scale(index: int) -> void:
	_view_scale = index
	_scale_label.text = tr("editor.detail") if _preview_seed >= 0 and index >= 2 else tr(SCALE_KEYS[index])
	_zoom_out.disabled = index == 0
	_zoom_in.disabled = index == SCALE_KEYS.size() - 1


func set_following(active: bool) -> void:
	_following = active
	_follow.text = tr("person.stop" if active else "person.follow")


func show_inspection(profile: Dictionary) -> void:
	_person = profile
	_inspecting = not profile.is_empty()
	_refresh_person()
	_update_panel_visibility()


func show_resident_choices(profiles: Array[Dictionary]) -> void:
	_resident_picker.clear()
	if profiles.is_empty():
		_resident_picker.hide()
		return
	_resident_picker.add_item(tr("resident.choose"), 0)
	_resident_picker.set_item_disabled(0, true)
	for profile in profiles:
		_resident_picker.add_item(profile.name, int(profile.id))
	_resident_picker.select(0)
	_resident_picker.show()


func _refresh_person() -> void:
	if _person.is_empty():
		return
	_person_title.text = _person.name
	_person_description.text = tr("resident.details").format({
		"role": tr(_person.role),
		"age": _person.age,
		"home": tr(Residents.HOME_KEYS[int(_person.household) - 1]),
	})


func refresh_flood(scenario: Flood, awaiting_choice: bool, review: bool) -> void:
	_in_flood = scenario != null
	_flood_priority = awaiting_choice or review
	_flood.text = tr("flood.exit" if scenario != null else "flood.enter")
	if _in_flood:
		UIStyle.apply_soft_action_button(_flood, 12, 10.0)
	else:
		UIStyle.apply_gold_button(_flood, 12, 10.0)
	_clock_actions.visible = _preview_seed < 0 and not awaiting_choice and not review
	_update_panel_visibility()
	_flood_choices.visible = awaiting_choice
	_replay.visible = review
	_play.disabled = awaiting_choice or review
	_step.disabled = awaiting_choice or review
	if scenario == null:
		return

	_open_reserve.text = tr("flood.open")
	_close_reserve.text = tr("flood.keep")
	_delegate.text = tr("flood.delegate")
	_replay.text = tr("flood.replay")
	_flood_focus.text = tr("flood.focus")
	if awaiting_choice:
		_flood_title.text = tr("flood.high_water")
		_flood_text.text = tr("flood.question")
	elif review:
		var final := scenario.report(Flood.FLOOD_DAYS)
		_flood_title.text = tr("flood.receded")
		var demand := 0
		for day_number in range(1, Flood.FLOOD_DAYS + 1):
			demand += int(scenario.report(day_number).demand)
		_flood_text.text = tr("flood.result").format({"delivered": demand - int(final.total_missing),
			"demand": demand, "missing": final.total_missing, "reserve": final.reserve_stock})
	else:
		_flood_title.text = tr("flood.high_water")
		var previous := scenario.report(scenario.day() - 1)
		if previous.is_empty():
			_flood_text.text = tr("flood.waiting")
		else:
			_flood_text.text = tr("flood.daily").format({"day": previous.day, "delivered": previous.delivered,
				"missing": previous.missing, "junco": previous.reserve_by_household[2]})


func _update_panel_visibility() -> void:
	_inspection.visible = _preview_seed < 0 and _inspecting and not _flood_priority
	_flood_frame.visible = _preview_seed < 0 and _in_flood and not _inspection.visible
	_home_cta_row.visible = _preview_seed < 0 and not _living_mode and not _inspecting and not _in_flood
	_flood.visible = _in_flood and _preview_seed < 0 and not _living_mode
	_top_actions_row.visible = _return_to_editor.visible or _flood.visible


func set_valley_preview(seed_number: int) -> void:
	_preview_seed = seed_number
	_return_to_editor.visible = seed_number >= 0
	_lia.visible = seed_number < 0 and not _living_mode
	_open_library.visible = seed_number < 0
	_update_header_grouping()
	_update_panel_visibility()


func set_living_telemetry(vitals: Dictionary, goal: Dictionary = {}) -> void:
	if vitals.is_empty():
		_living_vitals.visible = false
		return
	var line := tr("living.vitals_bar").format({
		"era": int(vitals.get("era", 1)),
		"pop": int(vitals.get("pop", 0)),
		"food": int(vitals.get("food", 0)),
		"coins": int(vitals.get("coins", 0)),
		"trust": int(vitals.get("trust", 75)),
	})
	if not goal.is_empty():
		line += "  ·  " + tr(str(goal.key)).format({
			"progress": int(goal.get("progress", 0)),
			"target": int(goal.get("target", 1)),
		})
	_living_vitals.text = line
	_living_vitals.visible = _living_mode


func set_living_mode(active: bool, world_title: String = "", season_index: int = 0) -> void:
	_living_mode = active
	_living_title = world_title
	_living_season = clampi(season_index, 0, SEASON_KEYS.size() - 1)
	_controls_panel.visible = not active
	pill_dock.visible = active
	_living_bar.visible = active
	_exit_living.visible = active
	_lens.visible = active
	_lia.visible = not active and _preview_seed < 0
	_title.add_theme_font_size_override("font_size", 17 if active else 20)
	if not active:
		_lens_index = 0
		_sync_lens_style()
		pill_dock.set_world(null)
	_update_header_grouping()
	_update_panel_visibility()


func show_language_save_error() -> void:
	_warning.show()


func show_storage_error(active: bool) -> void:
	_storage_warning.visible = active


func _sync_modal_scrim() -> void:
	_modal_scrim.visible = library.visible or editor.visible or family_editor.visible or story_picker.visible or comparator.visible or dynasty_tree.visible


func _sync_lens_style() -> void:
	if _lens_index == 0:
		UIStyle.apply_tonal_button(_lens, 12, 6.0)
	else:
		UIStyle.apply_soft_action_button(_lens, 12, 6.0)


func _update_header_grouping() -> void:
	if _open_library.get_parent() == null:
		return
	if _open_library.get_parent() != _header:
		_open_library.get_parent().remove_child(_open_library)
		_header.add_child(_open_library)
	_open_library.size_flags_horizontal = Control.SIZE_SHRINK_END
	var lang_idx := _language.get_index()
	_header.move_child(_open_library, maxi(0, lang_idx))


func _update_safe_area() -> void:
	var viewport_size := size
	var usable := Rect2(Vector2.ZERO, viewport_size)
	var margin_h := 12.0
	var margin_v := 12.0
	if OS.has_feature("mobile"):
		margin_h = 14.0
		margin_v = 14.0
		var native_area := DisplayServer.get_display_safe_area()
		if native_area.has_area():
			var transform_to_local := get_viewport().get_screen_transform().affine_inverse()
			var safe_in_view := transform_to_local * Rect2(native_area)
			if usable.intersects(safe_in_view):
				usable = usable.intersection(safe_in_view)
		var portrait_mobile := usable.size.y >= usable.size.x
		var min_top := 30.0 if portrait_mobile else 10.0
		if usable.position.y < min_top:
			var delta := min_top - usable.position.y
			usable.position.y = min_top
			usable.size.y = maxf(200.0, usable.size.y - delta)
	_safe_frame.offset_left = usable.position.x + margin_h
	_safe_frame.offset_top = usable.position.y + margin_v
	_safe_frame.offset_right = usable.end.x - viewport_size.x - margin_h
	_safe_frame.offset_bottom = usable.end.y - viewport_size.y - margin_v
	story_picker.set_safe_margins(14, 16, 14, 14)
	comparator.set_safe_margins(14, 16, 14, 14)
	dynasty_tree.set_safe_margins(14, 16, 14, 14)
	var landscape := usable.size.x > usable.size.y
	_top_container.vertical = not landscape
	_top_spacer.visible = landscape
	_title_card.size_flags_horizontal = Control.SIZE_SHRINK_BEGIN if landscape else Control.SIZE_EXPAND_FILL
	_title_card.size_flags_vertical = Control.SIZE_SHRINK_BEGIN
	_living_bar.size_flags_horizontal = Control.SIZE_SHRINK_END if landscape else Control.SIZE_EXPAND_FILL
	_living_bar.size_flags_vertical = Control.SIZE_SHRINK_BEGIN
	_controls_panel.size_flags_horizontal = Control.SIZE_SHRINK_END if landscape else Control.SIZE_FILL
	if landscape:
		_controls_panel.custom_minimum_size.x = 296.0
		_living_bar.custom_minimum_size.x = 264.0
	else:
		_controls_panel.custom_minimum_size.x = 0.0
		_living_bar.custom_minimum_size.x = 0.0


func _build_header() -> void:
	_top_container.set_anchors_and_offsets_preset(Control.PRESET_TOP_WIDE)
	_top_container.add_theme_constant_override("separation", 6)
	_top_container.mouse_filter = Control.MOUSE_FILTER_IGNORE
	_safe_frame.add_child(_top_container)

	_title_card.mouse_filter = Control.MOUSE_FILTER_IGNORE
	_title_card.add_theme_stylebox_override("panel", UIStyle.floating_card(16, 10.0, 6.0))
	_top_container.add_child(_title_card)

	var card_stack := VBoxContainer.new()
	card_stack.mouse_filter = Control.MOUSE_FILTER_IGNORE
	card_stack.add_theme_constant_override("separation", 4)
	_title_card.add_child(card_stack)

	_header.mouse_filter = Control.MOUSE_FILTER_IGNORE
	_header.add_theme_constant_override("separation", 4)
	card_stack.add_child(_header)

	var lettering := VBoxContainer.new()
	lettering.mouse_filter = Control.MOUSE_FILTER_IGNORE
	lettering.size_flags_horizontal = Control.SIZE_EXPAND_FILL
	lettering.size_flags_vertical = Control.SIZE_SHRINK_CENTER
	lettering.add_theme_constant_override("separation", 0)
	_header.add_child(lettering)
	lettering.add_child(_place)
	lettering.add_child(_title)
	_place.add_theme_font_size_override("font_size", 11)
	_place.add_theme_color_override("font_color", UIStyle.ACTION)
	_title.add_theme_font_size_override("font_size", 20)
	_title.clip_text = true

	_open_library.custom_minimum_size = Vector2(48, 48)
	_open_library.add_theme_font_size_override("font_size", 12)
	UIStyle.apply_tonal_button(_open_library, 12, 8.0)
	_open_library.pressed.connect(library_requested.emit)
	_header.add_child(_open_library)

	_language.custom_minimum_size = Vector2(48, 48)
	_language.size_flags_vertical = Control.SIZE_SHRINK_CENTER
	_language.add_theme_font_size_override("font_size", 12)
	UIStyle.apply_ghost_button(_language, 12, 8.0)
	_language.pressed.connect(language_requested.emit)
	_header.add_child(_language)

	_exit_living.custom_minimum_size = Vector2(48, 48)
	_exit_living.size_flags_vertical = Control.SIZE_SHRINK_CENTER
	_exit_living.add_theme_font_size_override("font_size", 12)
	UIStyle.apply_danger_button(_exit_living, 12, 8.0)
	_exit_living.pressed.connect(living_exit_requested.emit)
	_exit_living.hide()
	_header.add_child(_exit_living)

	_top_actions_row.add_theme_constant_override("separation", 6)
	_top_actions_row.mouse_filter = Control.MOUSE_FILTER_IGNORE
	card_stack.add_child(_top_actions_row)

	_flood.size_flags_horizontal = Control.SIZE_EXPAND_FILL
	_flood.custom_minimum_size = Vector2(48, 48)
	_flood.add_theme_font_size_override("font_size", 13)
	UIStyle.apply_gold_button(_flood, 12, 10.0)
	_flood.pressed.connect(flood_requested.emit)
	_flood.hide()
	_top_actions_row.add_child(_flood)

	_return_to_editor.size_flags_horizontal = Control.SIZE_EXPAND_FILL
	_return_to_editor.custom_minimum_size = Vector2(48, 48)
	_return_to_editor.add_theme_font_size_override("font_size", 13)
	UIStyle.apply_soft_action_button(_return_to_editor, 12, 10.0)
	_return_to_editor.pressed.connect(editor_preview_closed.emit)
	_return_to_editor.hide()
	_top_actions_row.add_child(_return_to_editor)

	_top_spacer.mouse_filter = Control.MOUSE_FILTER_IGNORE
	_top_spacer.size_flags_horizontal = Control.SIZE_EXPAND_FILL
	_top_container.add_child(_top_spacer)

	_living_bar.add_theme_stylebox_override("panel", UIStyle.floating_card(14, 10.0, 6.0))
	_top_container.add_child(_living_bar)
	var lstack := VBoxContainer.new()
	lstack.add_theme_constant_override("separation", 4)
	_living_bar.add_child(lstack)
	_living_date.size_flags_horizontal = Control.SIZE_EXPAND_FILL
	_living_date.add_theme_font_size_override("font_size", 13)
	_living_date.clip_text = true
	lstack.add_child(_living_date)
	_living_vitals.add_theme_font_size_override("font_size", 12)
	_living_vitals.add_theme_color_override("font_color", UIStyle.INK_SECONDARY)
	_living_vitals.autowrap_mode = TextServer.AUTOWRAP_WORD_SMART
	_living_vitals.hide()
	lstack.add_child(_living_vitals)
	var lrow := HBoxContainer.new()
	lrow.add_theme_constant_override("separation", 4)
	lstack.add_child(lrow)
	for btn: Button in [_living_play, _living_speed, _living_step, _lens]:
		lrow.add_child(btn)
		btn.custom_minimum_size = Vector2(48, 48)
		btn.size_flags_horizontal = Control.SIZE_EXPAND_FILL
		btn.add_theme_font_size_override("font_size", 12)
	UIStyle.apply_primary_button(_living_play, 12, 6.0)
	UIStyle.apply_tonal_button(_living_speed, 12, 6.0)
	UIStyle.apply_tonal_button(_living_step, 12, 6.0)
	_living_play.pressed.connect(pause_requested.emit)
	_living_speed.pressed.connect(speed_requested.emit)
	_living_step.pressed.connect(step_requested.emit)
	_sync_lens_style()
	_lens.pressed.connect(func() -> void:
		_lens_index = (_lens_index + 1) % LENS_KEYS.size()
		_lens.text = tr(LENS_KEYS[_lens_index])
		_sync_lens_style()
		lens_changed.emit(_lens_index))
	_lens.hide()
	_living_bar.hide()


func _build_controls() -> void:
	var footer := MarginContainer.new()
	_safe_frame.add_child(footer)
	footer.set_anchors_and_offsets_preset(Control.PRESET_BOTTOM_WIDE)
	footer.grow_vertical = Control.GROW_DIRECTION_BEGIN
	footer.mouse_filter = Control.MOUSE_FILTER_IGNORE
	_controls_panel.add_theme_stylebox_override("panel", UIStyle.floating_card(20, 12.0, 10.0))
	footer.add_child(_controls_panel)
	var stack := VBoxContainer.new()
	_controls_panel.add_child(stack)
	stack.add_theme_constant_override("separation", 6)
	_home_cta_row.add_theme_constant_override("separation", 6)
	stack.add_child(_home_cta_row)
	for cta: Button in [_new_world_btn, _stories_home_btn]:
		cta.custom_minimum_size = Vector2(48, 48)
		cta.size_flags_horizontal = Control.SIZE_EXPAND_FILL
		cta.add_theme_font_size_override("font_size", 14)
		_home_cta_row.add_child(cta)
	UIStyle.apply_primary_button(_new_world_btn, 12, 10.0)
	UIStyle.apply_gold_button(_stories_home_btn, 12, 10.0)
	_new_world_btn.pressed.connect(new_world_requested.emit)
	_stories_home_btn.pressed.connect(stories_requested.emit)
	var date_row := HBoxContainer.new()
	date_row.add_theme_constant_override("separation", 8)
	stack.add_child(date_row)
	_time.size_flags_horizontal = Control.SIZE_EXPAND_FILL
	_time.add_theme_font_size_override("font_size", 18)
	date_row.add_child(_time)
	var state_pill := PanelContainer.new()
	state_pill.add_theme_stylebox_override("panel", UIStyle.sunken_well(10, 8.0, 4.0))
	state_pill.add_child(_state)
	_state.add_theme_font_size_override("font_size", 12)
	_state.add_theme_color_override("font_color", UIStyle.INK_SECONDARY)
	date_row.add_child(state_pill)

	var map_row := HBoxContainer.new()
	map_row.add_theme_constant_override("separation", 6)
	stack.add_child(map_row)
	_scale_label.size_flags_horizontal = Control.SIZE_EXPAND_FILL
	_scale_label.add_theme_font_size_override("font_size", 14)
	_scale_label.add_theme_color_override("font_color", UIStyle.INK_SECONDARY)
	map_row.add_child(_scale_label)
	for button: Button in [_zoom_out, _zoom_in, _atlas]:
		map_row.add_child(button)
		button.custom_minimum_size = Vector2(48, 48)
		button.add_theme_font_size_override("font_size", 14)
		UIStyle.apply_tonal_button(button, 12, 10.0)
	_zoom_out.text = "−"
	_zoom_in.text = "+"
	_zoom_out.pressed.connect(func() -> void: zoom_requested.emit(-1))
	_zoom_in.pressed.connect(func() -> void: zoom_requested.emit(1))
	_atlas.pressed.connect(atlas_requested.emit)

	_build_flood_controls(stack)
	stack.add_child(_resident_picker)
	_resident_picker.custom_minimum_size.y = 48
	_resident_picker.fit_to_longest_item = false
	_resident_picker.text_overrun_behavior = TextServer.OVERRUN_TRIM_ELLIPSIS
	_resident_picker.item_selected.connect(func(index: int) -> void:
		resident_requested.emit(_resident_picker.get_item_id(index)))
	_resident_picker.hide()

	stack.add_child(_inspection)
	_inspection.add_theme_constant_override("separation", 6)
	_inspection.add_child(UIStyle.divider())
	_person_title.add_theme_font_size_override("font_size", 18)
	_person_description.add_theme_font_size_override("font_size", 14)
	_person_description.add_theme_color_override("font_color", UIStyle.INK_MUTED)
	_person_description.autowrap_mode = TextServer.AUTOWRAP_WORD_SMART
	_inspection.add_child(_person_title)
	_inspection.add_child(_person_description)
	var person_actions := HBoxContainer.new()
	person_actions.add_theme_constant_override("separation", 6)
	_inspection.add_child(person_actions)
	for button: Button in [_follow, _close_inspection]:
		person_actions.add_child(button)
		button.custom_minimum_size = Vector2(48, 48)
		button.add_theme_font_size_override("font_size", 14)
	UIStyle.apply_soft_action_button(_follow, 12, 10.0)
	UIStyle.apply_tonal_button(_close_inspection, 12, 10.0)
	_follow.size_flags_horizontal = Control.SIZE_EXPAND_FILL
	_follow.pressed.connect(follow_requested.emit)
	_close_inspection.pressed.connect(close_inspection_requested.emit)
	_inspection.hide()

	_clock_actions.add_theme_constant_override("separation", 4)
	stack.add_child(_clock_actions)
	for control: Button in [_play, _speed, _step, _lia]:
		_clock_actions.add_child(control)
		control.custom_minimum_size = Vector2(48, 48)
		control.add_theme_font_size_override("font_size", 13)
	_play.custom_minimum_size.y = 48
	_play.size_flags_horizontal = Control.SIZE_EXPAND_FILL
	UIStyle.apply_primary_button(_play, 12, 8.0)
	UIStyle.apply_tonal_button(_speed, 12, 6.0)
	UIStyle.apply_tonal_button(_step, 12, 8.0)
	UIStyle.apply_tonal_button(_lia, 12, 8.0)
	_play.pressed.connect(pause_requested.emit)
	_speed.pressed.connect(speed_requested.emit)
	_step.pressed.connect(step_requested.emit)
	_lia.pressed.connect(lia_requested.emit)

	stack.add_child(_warning)
	_warning.add_theme_font_size_override("font_size", 13)
	_warning.add_theme_color_override("font_color", UIStyle.ERROR)
	_warning.autowrap_mode = TextServer.AUTOWRAP_WORD_SMART
	_warning.hide()
	stack.add_child(_storage_warning)
	_storage_warning.add_theme_font_size_override("font_size", 13)
	_storage_warning.add_theme_color_override("font_color", UIStyle.ERROR)
	_storage_warning.autowrap_mode = TextServer.AUTOWRAP_WORD_SMART
	_storage_warning.hide()


func _build_flood_controls(stack: VBoxContainer) -> void:
	stack.add_child(_flood_frame)
	_flood_frame.add_theme_constant_override("separation", 6)
	_flood_frame.add_child(UIStyle.divider())
	var heading := HBoxContainer.new()
	heading.add_theme_constant_override("separation", 6)
	_flood_frame.add_child(heading)
	heading.add_child(_flood_title)
	_flood_title.size_flags_horizontal = Control.SIZE_EXPAND_FILL
	_flood_title.autowrap_mode = TextServer.AUTOWRAP_WORD_SMART
	_flood_title.add_theme_font_size_override("font_size", 16)
	heading.add_child(_flood_focus)
	_flood_focus.custom_minimum_size = Vector2(48, 48)
	_flood_focus.add_theme_font_size_override("font_size", 13)
	UIStyle.apply_tonal_button(_flood_focus, 12, 10.0)
	_flood_focus.pressed.connect(flood_focus_requested.emit)
	_flood_frame.add_child(_flood_text)
	_flood_text.add_theme_font_size_override("font_size", 14)
	_flood_text.add_theme_color_override("font_color", UIStyle.INK_SECONDARY)
	_flood_text.autowrap_mode = TextServer.AUTOWRAP_WORD_SMART
	_flood_frame.add_child(_flood_choices)
	_flood_choices.add_theme_constant_override("separation", 6)
	for button: Button in [_open_reserve, _close_reserve, _delegate]:
		_flood_choices.add_child(button)
		button.custom_minimum_size = Vector2(48, 48)
		button.size_flags_horizontal = Control.SIZE_EXPAND_FILL
		button.add_theme_font_size_override("font_size", 13)
	UIStyle.apply_primary_button(_open_reserve, 12, 8.0)
	UIStyle.apply_tonal_button(_close_reserve, 12, 8.0)
	UIStyle.apply_soft_action_button(_delegate, 12, 8.0)
	_open_reserve.pressed.connect(func() -> void: flood_policy_requested.emit(Flood.Policy.OPEN))
	_close_reserve.pressed.connect(func() -> void: flood_policy_requested.emit(Flood.Policy.CLOSED))
	_delegate.pressed.connect(func() -> void: flood_policy_requested.emit(Flood.Policy.AUTOMATIC))
	_flood_frame.add_child(_replay)
	_replay.custom_minimum_size = Vector2(48, 48)
	UIStyle.apply_primary_button(_replay, 12, 12.0)
	_replay.pressed.connect(flood_replay_requested.emit)
	_flood_frame.hide()
