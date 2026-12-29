extends Node

const TurnClock = preload("res://sim/core/turn_clock.gd")
const Valley = preload("res://presentation/river_study.gd")
const FoundationHUD = preload("res://ui/foundation_hud.gd")
const Flood = preload("res://sim/world/first_flood.gd")
const Living = preload("res://sim/world/living_world.gd")
const FloodArchive = preload("res://storage/flood_archive.gd")
const DraftStore = preload("res://storage/valley_draft_store.gd")
const CodexStore = preload("res://storage/codex_store.gd")
const Draft = preload("res://sim/world/valley_draft.gd")
const Stories = preload("res://content/scenarios/launch_stories.gd")
const UIStyle = preload("res://ui/ui_style.gd")
const SoundScape = preload("res://presentation/sound_scape.gd")
const PREFERENCES_PATH := "user://preferences.cfg"
const LOCALES := ["pt_BR", "en"]
const SPEEDS := [1, 2, 4]
const TEXT_SCALES := [1.0, 1.25, 1.5, 2.0]

var clock := TurnClock.new()
var flood: Flood = null
var living: Living = null
var flood_review := false
var _flood_waiting := false
var _archive := FloodArchive.new()
var _draft_store := DraftStore.new()
var _codex := CodexStore.new()
var _world_id := 0
var _world_title := ""
var _saved_turn_count := -1
var _saved_waiting := false
var _last_auto_save_ms := 0
var _viewing_draft := false
var _next_cmd_id := 1
var _ordering_person_id := 0
var _selected_living_person_id := 0
var _family_target_living := false
var _living_dirty := false
var _dark_theme := false
var _evening_lanterns := false
var _reduce_motion := false
var _haptics_enabled := true
var _sound_enabled := true
var _text_scale := 1.0
var _sound := SoundScape.new()

@onready var hud: FoundationHUD = $HUD/FoundationHUD
@onready var valley: Valley = $RiverStudy


func _ready() -> void:
	add_child(_sound)
	_load_preferences()
	hud.pause_requested.connect(_toggle_pause)
	hud.step_requested.connect(_step_day)
	hud.speed_requested.connect(_cycle_speed)
	hud.language_requested.connect(_toggle_language)
	hud.zoom_requested.connect(valley.camera.step_scale)
	hud.atlas_requested.connect(valley.camera.overview)
	hud.lia_requested.connect(valley.inspect_lia)
	hud.resident_requested.connect(valley.inspect_resident)
	hud.follow_requested.connect(valley.toggle_following)
	hud.close_inspection_requested.connect(valley.clear_inspection)
	hud.flood_requested.connect(_toggle_flood)
	hud.flood_policy_requested.connect(_choose_flood_policy)
	hud.flood_replay_requested.connect(_start_flood)
	hud.flood_focus_requested.connect(valley.show_lower_garden)
	hud.library_requested.connect(_open_library)
	hud.new_world_requested.connect(_open_valley_editor)
	hud.stories_requested.connect(_open_stories)
	hud.library.close_requested.connect(hud.library.hide)
	hud.library.save_requested.connect(_save_from_library)
	hud.library.load_requested.connect(_resume_world)
	hud.library.duplicate_requested.connect(_duplicate_world)
	hud.library.trash_requested.connect(_trash_world)
	hud.library.restore_requested.connect(_restore_world)
	hud.library.purge_requested.connect(_purge_world)
	hud.library.new_requested.connect(_new_from_library)
	hud.library.stories_requested.connect(_open_stories)
	hud.library.editor_requested.connect(_open_valley_editor)
	hud.story_picker.story_selected.connect(_start_story)
	hud.story_picker.close_requested.connect(hud.story_picker.hide)
	hud.comparator.close_requested.connect(hud.comparator.hide)
	hud.dynasty_tree.close_requested.connect(hud.dynasty_tree.hide)
	hud.dynasty_tree.person_selected.connect(_focus_living_resident)
	hud.editor.close_requested.connect(_close_valley_editor)
	hud.editor.draft_changed.connect(_save_valley_draft)
	hud.editor.explore_requested.connect(_explore_valley_draft)
	hud.editor.family_requested.connect(_open_family_editor)
	hud.editor.launch_requested.connect(_launch_living_world)
	hud.family_editor.apply_requested.connect(_apply_founding_household)
	hud.family_editor.close_requested.connect(_close_family_editor)
	hud.editor_preview_closed.connect(_return_to_valley_editor)
	hud.living_exit_requested.connect(_exit_living_world)
	hud.lens_changed.connect(valley.set_living_lens)
	hud.pill_dock.paint_mode_changed.connect(valley.set_living_paint_mode)
	hud.pill_dock.checkpoint_requested.connect(_save_checkpoint)
	hud.pill_dock.branch_requested.connect(_branch_living_world)
	hud.pill_dock.build_cancel_requested.connect(_cancel_living_build)
	hud.pill_dock.auto_manage_toggled.connect(_toggle_auto_manage)
	hud.pill_dock.tax_rates_requested.connect(_set_living_tax_rates)
	hud.pill_dock.festival_requested.connect(_start_living_festival)
	hud.pill_dock.audience_option_selected.connect(_resolve_living_audience)
	hud.pill_dock.regime_selected.connect(_set_living_regime)
	hud.pill_dock.election_requested.connect(_run_living_election)
	hud.pill_dock.golden_peace_requested.connect(_cast_golden_peace)
	hud.pill_dock.law_changed.connect(_set_living_law)
	hud.pill_dock.neighbor_founded.connect(_found_neighbor_city)
	hud.pill_dock.trade_route_requested.connect(_start_trade_route)
	hud.pill_dock.alliance_requested.connect(_form_alliance)
	hud.pill_dock.break_route_requested.connect(_break_trade_route)
	hud.pill_dock.dispute_requested.connect(_start_dispute)
	hud.pill_dock.add_family_requested.connect(_open_living_family_editor)
	hud.pill_dock.resident_focus_requested.connect(_focus_living_resident)
	hud.pill_dock.resident_follow_requested.connect(_follow_living_resident)
	hud.pill_dock.resident_inspire_requested.connect(_inspire_living_resident)
	hud.pill_dock.resident_heal_requested.connect(_heal_living_resident)
	hud.pill_dock.resident_favorite_requested.connect(_toggle_favorite_living_resident)
	hud.pill_dock.resident_order_started.connect(_start_living_order)
	hud.pill_dock.resident_order_cancelled.connect(func() -> void: _ordering_person_id = 0)
	hud.pill_dock.close_resident_requested.connect(_clear_living_selection)
	hud.pill_dock.theme_toggle_requested.connect(_toggle_dark_theme)
	hud.pill_dock.atmosphere_toggle_requested.connect(_toggle_atmosphere)
	hud.pill_dock.motion_toggle_requested.connect(_toggle_motion)
	hud.pill_dock.haptics_toggle_requested.connect(_toggle_haptics)
	hud.pill_dock.sound_toggle_requested.connect(_toggle_sound)
	hud.pill_dock.text_scale_requested.connect(_cycle_text_scale)
	hud.pill_dock.dynasty_requested.connect(_open_dynasty_tree)
	hud.pill_dock.stories_requested.connect(_open_stories)
	hud.pill_dock.compare_requested.connect(_open_comparator)
	hud.pill_dock.backup_export_requested.connect(_export_living_backup)
	hud.editor.load_draft(_draft_store.load_latest())
	valley.resident_inspected.connect(hud.show_inspection)
	valley.residents_at_touch.connect(hud.show_resident_choices)
	valley.living_cell_tapped.connect(_on_living_cell_tapped)
	valley.living_resident_tapped.connect(_on_living_resident_tapped)
	valley.camera.scale_changed.connect(hud.set_view_scale)
	valley.camera.tracking_changed.connect(_on_tracking_changed)
	_refresh()


func _process(delta: float) -> void:
	if clock.advance(delta):
		if living != null:
			_sync_living()
		else:
			_sync_flood()
		_refresh()
	valley.update_residents(clock.presentation_time())


func _notification(what: int) -> void:
	if what == NOTIFICATION_APPLICATION_PAUSED:
		clock.is_paused = true
		if is_node_ready():
			_save_if_changed()
			_refresh()
	elif what == NOTIFICATION_WM_GO_BACK_REQUEST and is_node_ready():
		if hud.dynasty_tree.visible:
			hud.dynasty_tree.hide()
		elif hud.comparator.visible:
			hud.comparator.hide()
		elif hud.story_picker.visible:
			hud.story_picker.hide()
		elif hud.family_editor.visible:
			_close_family_editor()
		elif _viewing_draft:
			_return_to_valley_editor()
		elif hud.editor.visible:
			_close_valley_editor()
		elif hud.library.visible:
			hud.library.hide()
		elif living != null:
			_exit_living_world()
		elif flood != null:
			_toggle_flood()
		else:
			get_tree().quit()


func _load_preferences() -> void:
	var config := ConfigFile.new()
	config.load(PREFERENCES_PATH)
	var default_locale := "pt_BR" if OS.get_locale_language() == "pt" else "en"
	var selected := str(config.get_value("interface", "locale", default_locale))
	TranslationServer.set_locale(selected if selected in LOCALES else default_locale)
	_dark_theme = bool(config.get_value("interface", "dark_theme", false))
	_evening_lanterns = bool(config.get_value("interface", "evening_lanterns", false))
	_reduce_motion = bool(config.get_value("accessibility", "reduce_motion", false))
	_haptics_enabled = bool(config.get_value("accessibility", "haptics", true))
	_sound_enabled = bool(config.get_value("accessibility", "sound", true))
	_text_scale = clampf(float(config.get_value("accessibility", "text_scale", 1.0)), 1.0, 2.0)
	UIStyle.set_dark_mode(_dark_theme)
	UIStyle.set_text_scale(_text_scale)
	valley.set_evening_lanterns(_evening_lanterns)
	valley.set_reduce_motion(_reduce_motion)
	_sound.set_enabled(_sound_enabled)
	hud.refresh_palette()
	hud.pill_dock.set_preferences(_dark_theme, _evening_lanterns, _reduce_motion, _haptics_enabled, _sound_enabled, _text_scale)


func _save_preferences() -> Error:
	var config := ConfigFile.new()
	config.load(PREFERENCES_PATH)
	config.set_value("interface", "locale", TranslationServer.get_locale())
	config.set_value("interface", "dark_theme", _dark_theme)
	config.set_value("interface", "evening_lanterns", _evening_lanterns)
	config.set_value("accessibility", "reduce_motion", _reduce_motion)
	config.set_value("accessibility", "haptics", _haptics_enabled)
	config.set_value("accessibility", "sound", _sound_enabled)
	config.set_value("accessibility", "text_scale", _text_scale)
	return config.save(PREFERENCES_PATH)


func _toggle_dark_theme() -> void:
	_dark_theme = not _dark_theme
	UIStyle.set_dark_mode(_dark_theme)
	_save_preferences()
	hud.pill_dock.set_preferences(_dark_theme, _evening_lanterns, _reduce_motion, _haptics_enabled, _sound_enabled, _text_scale)
	hud.refresh_palette()
	_sound.play_tap()
	_refresh()


func _toggle_atmosphere() -> void:
	_evening_lanterns = not _evening_lanterns
	_save_preferences()
	valley.set_evening_lanterns(_evening_lanterns)
	hud.pill_dock.set_preferences(_dark_theme, _evening_lanterns, _reduce_motion, _haptics_enabled, _sound_enabled, _text_scale)
	_sound.play_tap()
	_refresh()


func _toggle_motion() -> void:
	_reduce_motion = not _reduce_motion
	valley.set_reduce_motion(_reduce_motion)
	_save_preferences()
	hud.pill_dock.set_preferences(_dark_theme, _evening_lanterns, _reduce_motion, _haptics_enabled, _sound_enabled, _text_scale)
	_sound.play_tap()
	_refresh()


func _toggle_haptics() -> void:
	_haptics_enabled = not _haptics_enabled
	_save_preferences()
	hud.pill_dock.set_preferences(_dark_theme, _evening_lanterns, _reduce_motion, _haptics_enabled, _sound_enabled, _text_scale)
	_haptic_tap()
	_sound.play_tap()
	_refresh()


func _toggle_sound() -> void:
	_sound_enabled = not _sound_enabled
	_sound.set_enabled(_sound_enabled)
	_save_preferences()
	hud.pill_dock.set_preferences(_dark_theme, _evening_lanterns, _reduce_motion, _haptics_enabled, _sound_enabled, _text_scale)
	_sound.play_tap()
	_refresh()


func _cycle_text_scale() -> void:
	var idx := 0
	for i in range(TEXT_SCALES.size()):
		if is_equal_approx(TEXT_SCALES[i], _text_scale):
			idx = i
			break
	_text_scale = TEXT_SCALES[(idx + 1) % TEXT_SCALES.size()]
	UIStyle.set_text_scale(_text_scale)
	_save_preferences()
	hud.pill_dock.set_preferences(_dark_theme, _evening_lanterns, _reduce_motion, _haptics_enabled, _sound_enabled, _text_scale)
	hud.refresh_palette()
	_sound.play_tap()
	_refresh()


func _open_dynasty_tree(person_id: int) -> void:
	if living == null or person_id <= 0:
		return
	hud.dynasty_tree.open(living, person_id)
	_sound.play_tap()


func _haptic_tap() -> void:
	if _haptics_enabled and DisplayServer.get_name() != "headless":
		Input.vibrate_handheld(16)


func _open_stories() -> void:
	clock.is_paused = true
	hud.library.hide()
	hud.story_picker.refresh_texts()
	hud.story_picker.show()


func _start_story(story_id: String) -> void:
	hud.story_picker.hide()
	if story_id == "first_flood":
		_leave_living_state()
		_start_flood()
		return
	var story_world := Stories.create_living_story(story_id)
	if story_world == null:
		return
	var title := tr("story." + ("two_cities" if story_id == "two_cities_bridge" else story_id) + ".title")
	_enter_living_world(story_world, 0, title)
	_living_dirty = true
	_save_world(title)


func _open_comparator() -> void:
	if living == null:
		return
	_save_if_changed()
	var title := _world_title if not _world_title.is_empty() else tr("living.default_name")
	hud.comparator.open(living, title, _archive.entries(), _world_id)


func _export_living_backup() -> void:
	if living == null:
		return
	if not _save_if_changed() or _world_id <= 0:
		hud.pill_dock.show_backup_note(tr("backup.error"))
		return
	var payload := _archive.export_world_json(_world_id)
	if payload.is_empty():
		hud.pill_dock.show_backup_note(tr("backup.error"))
		return
	var path := "user://backup_world_%d.json" % _world_id
	var file := FileAccess.open(path, FileAccess.WRITE)
	if file == null:
		hud.pill_dock.show_backup_note(tr("backup.error"))
		return
	file.store_string(payload)
	file.flush()
	file.close()
	hud.pill_dock.show_backup_note(tr("backup.saved").format({"file": path}))


func _toggle_language() -> void:
	var next := "en" if TranslationServer.get_locale() == "pt_BR" else "pt_BR"
	TranslationServer.set_locale(next)
	var result := _save_preferences()
	_refresh()
	if result != OK:
		hud.show_language_save_error()


func _toggle_pause() -> void:
	if not _can_run_clock():
		return
	clock.is_paused = not clock.is_paused
	_refresh()


func _step_day() -> void:
	if not _can_run_clock():
		return
	clock.step_day()
	if living != null:
		_sync_living()
	else:
		_sync_flood()
	valley.update_residents(clock.presentation_time())
	_refresh()


func _cycle_speed() -> void:
	clock.speed = SPEEDS[(SPEEDS.find(clock.speed) + 1) % SPEEDS.size()]
	_refresh()


func _refresh() -> void:
	if living != null:
		_codex.unlock("formats", living.terrain.geo_format)
		_codex.unlock("eras", living.economy.era)
		for s in living.economy.structures:
			_codex.unlock("structures", str(s.kind))
		hud.set_living_mode(true, _world_title, living.season())
		hud.set_living_telemetry(living.summary_vitals(), living.active_goal())
		hud.pill_dock.set_codex(_codex.summary())
		hud.pill_dock.set_world(living)
	else:
		hud.set_living_mode(false)
		hud.set_living_telemetry({})
	hud.refresh(clock.day_of_year(), clock.year(), clock.turn_of_day(), clock.is_paused, clock.speed)
	hud.refresh_flood(flood, _flood_waiting, flood_review)


func _toggle_flood() -> void:
	if flood == null:
		_start_flood()
		return
	if not _save_if_changed():
		_open_library()
		hud.library.show_notice("library.error")
		return
	flood = null
	flood_review = false
	_flood_waiting = false
	clock = TurnClock.new()
	_reset_archive_slot()
	valley.set_flooded(false)
	valley.set_story_layout(false)
	_refresh()


func _start_flood() -> void:
	if not _save_if_changed():
		_open_library()
		hud.library.show_notice("library.error")
		return
	flood = Flood.new()
	flood_review = false
	_flood_waiting = true
	clock = TurnClock.new()
	_reset_archive_slot()
	valley.clear_inspection()
	valley.camera.overview()
	valley.set_flooded(true)
	valley.set_story_layout(true)
	valley.deliveries.clear()
	_refresh()


func _choose_flood_policy(choice: int) -> void:
	if not _flood_waiting or flood == null:
		return
	if not flood.queue_policy(1, choice):
		return
	_flood_waiting = false
	clock.is_paused = false
	_refresh()


func _can_run_clock() -> bool:
	return not _flood_waiting and not flood_review


func _sync_flood() -> void:
	if flood == null or flood_review:
		return
	var ending_turn := Flood.FLOOD_DAYS * TurnClock.TURNS_PER_DAY
	var prior_day := flood.day()
	while flood.completed_turns < mini(clock.completed_turns, ending_turn):
		flood.advance_turn()
	for day_number in range(prior_day, flood.day()):
		valley.deliveries.play(flood.report(day_number))
	if flood.completed_turns >= ending_turn:
		clock.completed_turns = ending_turn
		clock.is_paused = true
		flood_review = true
		valley.set_flooded(false)
		_save_if_changed()
	elif flood.day() > prior_day and (flood.day() - 1) % 5 == 0 and _world_id > 0:
		if Time.get_ticks_msec() - _last_auto_save_ms >= 15000:
			_save_if_changed()


func _open_library() -> void:
	clock.is_paused = true
	_refresh()
	var active_world := flood != null or living != null
	var suggested := _world_title if not _world_title.is_empty() else tr("library.default_name")
	hud.library.open(_archive.entries(), _world_id, suggested if active_world else "", active_world, _archive.trashed_entries())


func _open_valley_editor() -> void:
	hud.library.hide()
	hud.editor.show()


func _close_valley_editor() -> void:
	hud.editor.hide()
	_open_library()


func _save_valley_draft(draft: Draft) -> void:
	if _draft_store.save(draft) != OK:
		hud.editor.show_save_error()


func _explore_valley_draft(draft: Draft) -> void:
	clock.is_paused = true
	_viewing_draft = true
	hud.editor.hide()
	hud.set_valley_preview(draft.terrain.seed_value)
	valley.show_generated(draft)
	_refresh()


func _return_to_valley_editor() -> void:
	_viewing_draft = false
	valley.hide_generated(flood != null)
	hud.set_valley_preview(-1)
	hud.editor.show()
	_refresh()


func _open_family_editor() -> void:
	if hud.editor.draft.settlement == Draft.NO_CELL:
		return
	_family_target_living = false
	hud.editor.hide()
	hud.family_editor.open(hud.editor.draft.founding_household)


func _open_living_family_editor() -> void:
	if living == null:
		return
	clock.is_paused = true
	_family_target_living = true
	hud.family_editor.open([])


func _close_family_editor() -> void:
	hud.family_editor.hide()
	if _family_target_living:
		_family_target_living = false
		_refresh()
	else:
		hud.editor.show()


func _apply_founding_household(members: Array) -> void:
	if _family_target_living and living != null:
		var target_cell := living.settlement if living.settlement != Draft.NO_CELL else Vector2i(32, 26)
		if living.apply_command(_consume_cmd_id(), "ADD_HOUSEHOLD", {"cell": [target_cell.x, target_cell.y], "members": members, "name": "home.settler"}):
			_living_dirty = true
			valley.refresh_living(living)
			_save_if_changed()
		_close_family_editor()
		return
	var draft := hud.editor.draft
	var previous := draft.founding_household
	if not draft.set_household(members):
		return
	if _draft_store.save(draft) != OK:
		draft.founding_household = previous
		hud.family_editor.show_save_error()
		return
	_close_family_editor()


func _save_from_library(title: String) -> void:
	var written := _save_world(title)
	if written:
		_open_library()
	hud.library.show_notice("library.saved" if written else "library.error")


func _resume_world(id: int) -> void:
	if not _save_if_changed():
		hud.library.show_notice("library.error")
		return
	var record := _archive.load_world(id)
	if record.is_empty():
		hud.library.show_notice("library.unreadable")
		return
	if record.get("kind") == "living":
		hud.library.hide()
		_enter_living_world(record.living, id, record.title)
		return
	_leave_living_state()
	flood = record.flood
	_flood_waiting = record.waiting
	flood_review = flood.completed_turns >= Flood.FLOOD_DAYS * TurnClock.TURNS_PER_DAY
	clock = TurnClock.new()
	clock.completed_turns = flood.completed_turns
	_world_id = id
	_world_title = record.title
	_saved_turn_count = flood.completed_turns
	_saved_waiting = _flood_waiting
	valley.clear_inspection()
	valley.deliveries.clear()
	valley.camera.overview()
	valley.set_story_layout(true)
	valley.set_flooded(not flood_review)
	_refresh()
	hud.library.hide()


func _duplicate_world(id: int) -> void:
	var record := _archive.load_world(id)
	if record.is_empty():
		hud.library.show_notice("library.unreadable")
		return
	var prefix := tr("library.copy_prefix")
	var title := prefix + str(record.title).left(48 - prefix.length())
	var copied := _archive.duplicate_world(id, title)
	if copied > 0:
		_open_library()
	hud.library.show_notice("library.copied" if copied > 0 else "library.error")


func _trash_world(id: int) -> void:
	if id == _world_id:
		_reset_archive_slot()
		if living != null:
			_exit_living_world()
	if _archive.trash_world(id) == OK:
		_open_library()
		hud.library.show_notice("library.trashed")
	else:
		hud.library.show_notice("library.error")


func _restore_world(id: int) -> void:
	if _archive.restore_world(id) == OK:
		_open_library()
		hud.library.show_notice("library.restored")
	else:
		hud.library.show_notice("library.error")


func _purge_world(id: int) -> void:
	if _archive.purge_world(id) == OK:
		_open_library()
		hud.library.show_notice("library.purged")
	else:
		hud.library.show_notice("library.error")


func _new_from_library() -> void:
	if _save_if_changed():
		_leave_living_state()
		hud.library.hide()
		_start_flood()
	else:
		hud.library.show_notice("library.error")


func _save_if_changed() -> bool:
	if living != null:
		if not _living_dirty and _saved_turn_count == living.completed_turns:
			return true
		return _save_world(_world_title if not _world_title.is_empty() else tr("living.default_name"))
	if flood == null or _flood_waiting or (_saved_turn_count == flood.completed_turns and not _saved_waiting):
		return true
	return _save_world(_world_title if not _world_title.is_empty() else tr("library.default_name"))


func _save_world(title: String) -> bool:
	if living != null:
		if _world_id == 0:
			_world_id = _archive.create_world()
			if _world_id == 0:
				hud.show_storage_error(true)
				return false
		if _archive.save_living(_world_id, title, living) != OK:
			hud.show_storage_error(true)
			return false
		_world_title = title
		_saved_turn_count = living.completed_turns
		_living_dirty = false
		_last_auto_save_ms = Time.get_ticks_msec()
		hud.show_storage_error(false)
		return true
	if flood == null:
		return false
	if _world_id == 0:
		_world_id = _archive.create_world()
		if _world_id == 0:
			hud.show_storage_error(true)
			return false
	if _archive.save_world(_world_id, title, flood, _flood_waiting) != OK:
		hud.show_storage_error(true)
		return false
	_world_title = title
	_saved_turn_count = flood.completed_turns
	_saved_waiting = _flood_waiting
	_last_auto_save_ms = Time.get_ticks_msec()
	hud.show_storage_error(false)
	return true


func _reset_archive_slot() -> void:
	_world_id = 0
	_world_title = ""
	_saved_turn_count = -1
	_saved_waiting = false
	_living_dirty = false
	hud.show_storage_error(false)
	_last_auto_save_ms = 0


func _launch_living_world(draft: Draft) -> void:
	var new_world := Living.from_draft(draft)
	hud.editor.hide()
	var title := tr("living.seed_name").format({"seed": draft.terrain.seed_value})
	_enter_living_world(new_world, 0, title)
	_living_dirty = true
	_save_world(title)


func _enter_living_world(world: Living, id: int, title: String) -> void:
	flood = null
	flood_review = false
	_flood_waiting = false
	_viewing_draft = false
	living = world
	_world_id = id
	_world_title = title
	_saved_turn_count = world.completed_turns
	_living_dirty = false
	_ordering_person_id = 0
	_selected_living_person_id = 0
	clock = TurnClock.new()
	clock.completed_turns = world.completed_turns
	valley.show_living(world)
	valley.set_living_paint_mode(hud.pill_dock.is_paint_active())
	_refresh()


func _exit_living_world() -> void:
	if living == null:
		return
	_save_if_changed()
	_leave_living_state()
	_reset_archive_slot()
	clock = TurnClock.new()
	_refresh()


func _leave_living_state() -> void:
	if living == null:
		return
	living = null
	_ordering_person_id = 0
	_selected_living_person_id = 0
	valley.hide_living(flood != null)


func _sync_living() -> void:
	if living == null:
		return
	var prior_day := living.day()
	var prior_era := living.economy.era
	var prior_structs := living.economy.structures.size()
	while living.completed_turns < clock.completed_turns:
		living.advance_turn()
	if living.economy.era > prior_era:
		_sound.play_era()
		_haptic_tap()
	elif living.economy.structures.size() > prior_structs:
		_sound.play_build()
	valley.refresh_living(living)
	if living.day() > prior_day and (living.day() - 1) % 5 == 0 and _world_id > 0:
		if Time.get_ticks_msec() - _last_auto_save_ms >= 15000:
			_save_if_changed()


func _save_checkpoint() -> void:
	if living == null:
		return
	_living_dirty = true
	_save_world(_world_title if not _world_title.is_empty() else tr("living.default_name"))


func _branch_living_world() -> void:
	if living == null:
		return
	if not _save_if_changed():
		return
	var prefix := tr("world.branch_prefix")
	var base_title := _world_title if not _world_title.is_empty() else tr("living.default_name")
	var branch_title := prefix + base_title.left(48 - prefix.length())
	var branch_id := _archive.duplicate_world(_world_id, branch_title)
	if branch_id <= 0:
		hud.show_storage_error(true)
		return
	var loaded := _archive.load_world(branch_id)
	if not loaded.is_empty() and loaded.get("kind") == "living":
		_enter_living_world(loaded.living, branch_id, loaded.title)


func _cancel_living_build(build_id: int) -> void:
	if living == null:
		return
	if living.apply_command(_consume_cmd_id(), "CANCEL_BUILD", {"build_id": build_id}):
		_living_dirty = true
		valley.refresh_living(living)
		_refresh()


func _toggle_auto_manage(enabled: bool) -> void:
	if living == null:
		return
	if living.apply_command(_consume_cmd_id(), "SET_AUTO_MANAGE", {"enabled": enabled}):
		_living_dirty = true
		_refresh()


func _set_living_tax_rates(craft_rate: int, tariff_rate: int, prop_tax: int, exempt: int) -> void:
	if living == null:
		return
	if living.apply_command(_consume_cmd_id(), "SET_TAX_RATES", {
		"craft_rate": craft_rate,
		"tariff_rate": tariff_rate,
		"prop_tax": prop_tax,
		"exempt": exempt,
	}):
		_living_dirty = true
		_haptic_tap()
		_sound.play_coin()
		_refresh()


func _start_living_festival() -> void:
	if living == null:
		return
	if living.apply_command(_consume_cmd_id(), "START_FESTIVAL", {}):
		_living_dirty = true
		_sound.play_festival()
		if living.settlement != Draft.NO_CELL:
			valley.spawn_vfx("sun", living.settlement, 3)
		valley.refresh_living(living)
		_refresh()


func _resolve_living_audience(audience_id: int, option_id: int) -> void:
	if living == null:
		return
	if living.apply_command(_consume_cmd_id(), "RESOLVE_AUDIENCE", {"audience_id": audience_id, "option_id": option_id}):
		_living_dirty = true
		valley.refresh_living(living)
		_refresh()


func _set_living_regime(regime_id: int) -> void:
	if living == null:
		return
	if living.apply_command(_consume_cmd_id(), "SET_REGIME", {"regime": regime_id}):
		_living_dirty = true
		_refresh()


func _run_living_election() -> void:
	if living == null:
		return
	if living.apply_command(_consume_cmd_id(), "RUN_ELECTION", {}):
		_living_dirty = true
		_refresh()


func _cast_golden_peace() -> void:
	if living == null:
		return
	if living.apply_command(_consume_cmd_id(), "POWER_GOLDEN_PEACE", {}):
		_living_dirty = true
		_sound.play_festival()
		_haptic_tap()
		if living.settlement != Draft.NO_CELL:
			valley.spawn_vfx("sun", living.settlement, 5)
		valley.refresh_living(living)
		_refresh()


func _set_living_law(law_id: int, option: int) -> void:
	if living == null:
		return
	if living.apply_command(_consume_cmd_id(), "SET_LAW", {"law_id": law_id, "option": option}):
		_living_dirty = true
		_sound.play_tap()
		_haptic_tap()
		_refresh()


func _found_neighbor_city() -> void:
	if living == null:
		return
	var count := living.diplomacy.cities.size() + 1
	var names := ["Porto Alto", "Vila Pedra", "Ribeira Nova", "Serra Sul"]
	var cname: String = names[(count - 1) % names.size()]
	var base := living.settlement if living.settlement != Draft.NO_CELL else Vector2i(32, 26)
	var offset := Vector2i(clampi(base.x + (12 if count % 2 == 1 else -12), 4, 58), clampi(base.y + (8 if count <= 2 else -8), 4, 58))
	if living.apply_command(_consume_cmd_id(), "FOUND_NEIGHBOR_CITY", {"name": cname, "cell": [offset.x, offset.y]}):
		_living_dirty = true
		_sound.play_build()
		valley.refresh_living(living)
		_refresh()


func _start_trade_route(city_id: int) -> void:
	if living == null:
		return
	if living.apply_command(_consume_cmd_id(), "START_TRADE_ROUTE", {"city_id": city_id, "custody": 10}):
		_living_dirty = true
		_sound.play_coin()
		valley.refresh_living(living)
		_refresh()


func _form_alliance(city_id: int) -> void:
	if living == null:
		return
	if living.apply_command(_consume_cmd_id(), "FORM_ALLIANCE", {"city_id": city_id}):
		_living_dirty = true
		_sound.play_festival()
		valley.refresh_living(living)
		_refresh()


func _break_trade_route(route_id: int) -> void:
	if living == null:
		return
	if living.apply_command(_consume_cmd_id(), "BREAK_TRADE_ROUTE", {"route_id": route_id}):
		_living_dirty = true
		_sound.play_tap()
		valley.refresh_living(living)
		_refresh()


func _start_dispute(city_id: int) -> void:
	if living == null:
		return
	living.apply_command(_consume_cmd_id(), "TOGGLE_PERMANENT_PEACE", {"enabled": false})
	var city := living.diplomacy.city_by_id(city_id)
	var cell: Vector2i = city.get("cell", Vector2i(32, 26))
	if living.apply_command(_consume_cmd_id(), "START_DISPUTE", {"city_id": city_id, "border_cell": [cell.x, cell.y]}):
		_living_dirty = true
		_haptic_tap()
		valley.refresh_living(living)
		_refresh()


func _consume_cmd_id() -> int:
	var cid := _next_cmd_id
	_next_cmd_id += 1
	return cid


func _on_living_cell_tapped(cell: Vector2i) -> void:
	if living == null:
		return
	if _ordering_person_id > 0:
		if living.apply_command(_consume_cmd_id(), "DIRECT_ORDER", {"person_id": _ordering_person_id, "target": [cell.x, cell.y], "task": "work"}):
			_living_dirty = true
			valley.spawn_vfx("inspire", cell, 1)
			valley.refresh_living(living)
		_ordering_person_id = 0
		hud.pill_dock.set_ordering_person(0)
		_refresh()
		return
	var power := hud.pill_dock.current_power()
	if power.is_empty():
		_clear_living_selection()
		return
	var radius := hud.pill_dock.current_radius()
	var ok := false
	var vfx_kind := "brush"
	if power.begins_with("brush:"):
		var tool := power.trim_prefix("brush:")
		ok = living.apply_command(_consume_cmd_id(), "BRUSH", {"center": [cell.x, cell.y], "radius": radius, "tool": tool})
		if ok and tool.begins_with("biome_"):
			_codex.unlock("biomes", tool.trim_prefix("biome_"))
	elif power.begins_with("build:"):
		var build_kind := power.trim_prefix("build:")
		ok = living.apply_command(_consume_cmd_id(), "QUEUE_BUILD", {"kind": build_kind, "cell": [cell.x, cell.y], "priority": 1})
	elif power == "power:rain":
		ok = living.apply_command(_consume_cmd_id(), "POWER_FERTILE_RAIN", {"center": [cell.x, cell.y], "radius": radius})
		vfx_kind = "rain"
		if ok: _codex.unlock("powers", "rain")
	elif power == "power:sun":
		ok = living.apply_command(_consume_cmd_id(), "POWER_GOLDEN_SUN", {"center": [cell.x, cell.y], "radius": radius})
		vfx_kind = "sun"
		if ok: _codex.unlock("powers", "sun")
	elif power == "power:drought":
		ok = living.apply_command(_consume_cmd_id(), "POWER_DROUGHT", {"center": [cell.x, cell.y], "radius": radius})
		vfx_kind = "drought"
		if ok: _codex.unlock("powers", "drought")
	elif power == "power:flood":
		ok = living.apply_command(_consume_cmd_id(), "POWER_SUDDEN_FLOOD", {"center": [cell.x, cell.y], "radius": radius})
		vfx_kind = "flood"
		if ok: _codex.unlock("powers", "flood")
	elif power == "power:lightning":
		ok = living.apply_command(_consume_cmd_id(), "POWER_LIGHTNING", {"center": [cell.x, cell.y]})
		vfx_kind = "lightning"
		if ok: _codex.unlock("powers", "lightning")
	elif power == "power:meteor":
		ok = living.apply_command(_consume_cmd_id(), "POWER_METEORITE", {"center": [cell.x, cell.y]})
		vfx_kind = "meteor"
		if ok: _codex.unlock("powers", "meteor")
	elif power == "power:quake":
		ok = living.apply_command(_consume_cmd_id(), "POWER_QUAKE", {"center": [cell.x, cell.y], "radius": radius})
		vfx_kind = "quake"
		if ok: _codex.unlock("powers", "quake")
	elif power == "power:frost":
		ok = living.apply_command(_consume_cmd_id(), "POWER_FROST", {"center": [cell.x, cell.y], "radius": radius})
		vfx_kind = "frost"
		if ok: _codex.unlock("powers", "frost")
	elif power == "power:pollinators":
		ok = living.apply_command(_consume_cmd_id(), "POWER_FAUNA", {"center": [cell.x, cell.y], "radius": radius, "kind": 2})
		vfx_kind = "sun"
		if ok: _codex.unlock("powers", "pollinators")
	elif power in ["power:inspire", "power:heal", "power:order"]:
		var nearest := _nearest_resident_to(cell, maxi(2, radius))
		if not nearest.is_empty():
			_on_living_resident_tapped(nearest)
		return
	if ok:
		_living_dirty = true
		_haptic_tap()
		if vfx_kind == "brush":
			_sound.play_coin()
		else:
			_sound.play_power()
		valley.spawn_vfx(vfx_kind, cell, radius)
		valley.refresh_living(living)
		_refresh()


func _on_living_resident_tapped(person: Dictionary) -> void:
	if living == null or person.is_empty():
		return
	var pid := int(person.id)
	var power := hud.pill_dock.current_power()
	if power == "power:inspire":
		_inspire_living_resident(pid)
		return
	elif power == "power:heal":
		_heal_living_resident(pid)
		return
	elif power == "power:order":
		_start_living_order(pid)
		return
	_selected_living_person_id = pid
	hud.pill_dock.show_person(person, valley.camera.follows != null)


func _nearest_resident_to(cell: Vector2i, max_dist: int) -> Dictionary:
	var best: Dictionary = {}
	var best_d := float(max_dist + 1)
	for person in living.residents:
		if not person.alive:
			continue
		var d := (person.cell as Vector2i).distance_to(Vector2(cell))
		if d < best_d:
			best_d = d
			best = person
	return best


func _focus_living_resident(person_id: int) -> void:
	if living == null:
		return
	var person := living.person_by_id(person_id)
	if person.is_empty():
		return
	_selected_living_person_id = person_id
	valley.focus_living_resident(person_id, false)
	hud.pill_dock.show_person(person, valley.camera.follows != null)


func _follow_living_resident(person_id: int) -> void:
	if living == null:
		return
	if valley.camera.follows != null:
		valley.camera.stop_following()
	else:
		valley.focus_living_resident(person_id, true)
	var person := living.person_by_id(person_id)
	if not person.is_empty():
		hud.pill_dock.show_person(person, valley.camera.follows != null)


func _inspire_living_resident(person_id: int) -> void:
	if living == null:
		return
	if living.apply_command(_consume_cmd_id(), "POWER_INSPIRE", {"person_id": person_id}):
		var person := living.person_by_id(person_id)
		_living_dirty = true
		valley.spawn_vfx("inspire", person.cell, 1)
		valley.refresh_living(living)
		hud.pill_dock.show_person(person, valley.camera.follows != null)
		_refresh()


func _heal_living_resident(person_id: int) -> void:
	if living == null:
		return
	if living.apply_command(_consume_cmd_id(), "POWER_HEAL", {"person_id": person_id}):
		var person := living.person_by_id(person_id)
		_living_dirty = true
		valley.spawn_vfx("heal", person.cell, 1)
		valley.refresh_living(living)
		hud.pill_dock.show_person(person, valley.camera.follows != null)
		_refresh()


func _toggle_favorite_living_resident(person_id: int) -> void:
	if living == null:
		return
	if living.apply_command(_consume_cmd_id(), "TOGGLE_FAVORITE", {"person_id": person_id}):
		var person := living.person_by_id(person_id)
		_living_dirty = true
		valley.refresh_living(living)
		hud.pill_dock.show_person(person, valley.camera.follows != null)
		_refresh()


func _start_living_order(person_id: int) -> void:
	_ordering_person_id = person_id
	hud.pill_dock.set_ordering_person(person_id)


func _clear_living_selection() -> void:
	_selected_living_person_id = 0
	valley.camera.stop_following()
	if valley._generated != null:
		valley._generated.select_living_actor(0)


func _on_tracking_changed(active: bool) -> void:
	hud.set_following(active)
	hud.pill_dock.set_following(active)
