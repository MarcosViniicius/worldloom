extends PanelContainer

signal close_requested
signal apply_requested(members: Array)

const UIStyle = preload("res://ui/ui_style.gd")
const Household = preload("res://sim/people/founding_household.gd")

const PRONOUNS := ["family.unspecified", "family.she", "family.he", "family.they"]
const OUTFITS := ["family.river", "family.clay", "family.fern", "family.gold"]
const VOCATIONS := ["family.unspecified", "resident.grower", "resident.craft", "resident.caregiver"]
const TRAITS := ["family.unspecified", "family.curious", "family.dedicated", "family.sociable",
	"family.prudent", "family.supportive"]
const LINKS := ["family.independent", "family.birth", "family.adoption", "family.care"]
const PRESET_NAMES := ["Marina", "Tomas", "Clara", "Luan", "Nora", "Beto", "Iara", "Caio"]

var _members: Array[Dictionary] = []
var _selected := -1
var _loading := false
var _preset_seed := 1

var _title := Label.new()
var _close := Button.new()
var _save := Button.new()
var _add := Button.new()
var _remove := Button.new()
var _randomize := Button.new()
var _overview := Label.new()
var _error_box := PanelContainer.new()
var _error := Label.new()
var _person := OptionButton.new()
var _name := LineEdit.new()
var _age := LineEdit.new()
var _pronoun := OptionButton.new()
var _outfit := OptionButton.new()
var _vocation := OptionButton.new()
var _trait_one := OptionButton.new()
var _trait_two := OptionButton.new()
var _relationship := OptionButton.new()
var _guardian := OptionButton.new()
var _partner := OptionButton.new()
var _sibling := OptionButton.new()
var _labels: Dictionary[Control, String] = {}


func _ready() -> void:
	var frame := MarginContainer.new()
	frame.add_theme_constant_override("margin_left", 16)
	frame.add_theme_constant_override("margin_right", 16)
	frame.add_theme_constant_override("margin_top", 18)
	frame.add_theme_constant_override("margin_bottom", 16)
	add_child(frame)
	var shell := VBoxContainer.new()
	frame.add_child(shell)
	shell.add_theme_constant_override("separation", 10)

	var top := HBoxContainer.new()
	top.add_theme_constant_override("separation", 8)
	shell.add_child(top)
	top.add_child(_title)
	_title.add_theme_font_size_override("font_size", 24)
	_title.size_flags_horizontal = Control.SIZE_EXPAND_FILL
	_title.clip_text = true
	_button(top, _close, close_requested.emit, false)
	UIStyle.apply_ghost_button(_close, 12, 12.0)

	var overview_box := PanelContainer.new()
	overview_box.add_theme_stylebox_override("panel", UIStyle.sunken_well(12, 12.0, 8.0))
	shell.add_child(overview_box)
	_overview.add_theme_font_size_override("font_size", 13)
	_overview.add_theme_color_override("font_color", UIStyle.INK_SECONDARY)
	_overview.autowrap_mode = TextServer.AUTOWRAP_WORD_SMART
	overview_box.add_child(_overview)

	var selector_box := PanelContainer.new()
	selector_box.add_theme_stylebox_override("panel", UIStyle.sunken_well(14, 6.0, 6.0))
	shell.add_child(selector_box)
	var selector := HBoxContainer.new()
	selector.add_theme_constant_override("separation", 4)
	selector_box.add_child(selector)
	selector.add_child(_person)
	_person.custom_minimum_size = Vector2(48, 48)
	_person.size_flags_horizontal = Control.SIZE_EXPAND_FILL
	_person.fit_to_longest_item = false
	_person.text_overrun_behavior = TextServer.OVERRUN_TRIM_ELLIPSIS
	_person.item_selected.connect(_switch_member)
	_button(selector, _add, _add_member, false)
	_button(selector, _remove, _remove_member, false)
	_button(selector, _randomize, _randomize_family, false)
	UIStyle.apply_soft_action_button(_add, 12, 10.0)
	UIStyle.apply_danger_button(_remove, 12, 10.0)
	UIStyle.apply_tonal_button(_randomize, 12, 10.0)
	_randomize.add_theme_font_size_override("font_size", 13)

	var scroll := ScrollContainer.new()
	scroll.size_flags_vertical = Control.SIZE_EXPAND_FILL
	scroll.horizontal_scroll_mode = ScrollContainer.SCROLL_MODE_DISABLED
	scroll.follow_focus = true
	shell.add_child(scroll)
	var form := VBoxContainer.new()
	form.size_flags_horizontal = Control.SIZE_EXPAND_FILL
	form.add_theme_constant_override("separation", 10)
	scroll.add_child(form)

	var identity_card := _make_card(form)
	_field(identity_card, _name, "family.name").size_flags_horizontal = Control.SIZE_EXPAND_FILL
	var demographics := HBoxContainer.new()
	demographics.add_theme_constant_override("separation", 8)
	identity_card.add_child(demographics)
	_field(demographics, _age, "family.age")
	_field(demographics, _pronoun, "family.pronoun")
	var work := HBoxContainer.new()
	work.add_theme_constant_override("separation", 8)
	identity_card.add_child(work)
	_field(work, _outfit, "family.outfit")
	_field(work, _vocation, "family.vocation")

	var traits_card := _make_card(form)
	var traits := HBoxContainer.new()
	traits.add_theme_constant_override("separation", 8)
	traits_card.add_child(traits)
	_field(traits, _trait_one, "family.trait_one")
	_field(traits, _trait_two, "family.trait_two")

	var links_card := _make_card(form)
	var links := HBoxContainer.new()
	links.add_theme_constant_override("separation", 8)
	links_card.add_child(links)
	_field(links, _relationship, "family.relationship")
	_field(links, _guardian, "family.guardian")
	var kinship := HBoxContainer.new()
	kinship.add_theme_constant_override("separation", 8)
	links_card.add_child(kinship)
	_field(kinship, _partner, "family.partner")
	_field(kinship, _sibling, "family.sibling")

	for picker: OptionButton in [_pronoun, _outfit, _vocation, _trait_one, _trait_two, _relationship, _guardian, _partner, _sibling]:
		picker.fit_to_longest_item = false
		picker.text_overrun_behavior = TextServer.OVERRUN_TRIM_ELLIPSIS

	_name.max_length = Household.MAX_NAME
	_age.max_length = 3
	_age.virtual_keyboard_type = LineEdit.KEYBOARD_TYPE_NUMBER
	_name.text_changed.connect(func(_text: String) -> void: _edit_member())
	_age.text_changed.connect(func(_text: String) -> void: _edit_member())
	for option: OptionButton in [_pronoun, _outfit, _vocation, _trait_one, _trait_two, _relationship, _guardian]:
		option.item_selected.connect(func(_index: int) -> void: _edit_member())
	_partner.item_selected.connect(_set_partner)
	_sibling.item_selected.connect(_set_sibling)

	_error_box.add_theme_stylebox_override("panel", UIStyle.stylebox(UIStyle.ERROR_SOFT, 12, 12.0, 8.0))
	shell.add_child(_error_box)
	_error.autowrap_mode = TextServer.AUTOWRAP_WORD_SMART
	_error.add_theme_font_size_override("font_size", 13)
	_error.add_theme_color_override("font_color", UIStyle.ERROR)
	_error_box.add_child(_error)
	_error_box.hide()

	_button(shell, _save, _submit, false)
	_save.size_flags_horizontal = Control.SIZE_EXPAND_FILL
	_save.custom_minimum_size.y = 54
	UIStyle.apply_primary_button(_save, 14, 14.0)
	refresh_language()


func open(members: Array[Dictionary]) -> void:
	_members = []
	for item in members:
		var copy := item.duplicate(true)
		if not copy.has("partner"):
			copy["partner"] = 0
		if not copy.has("siblings"):
			copy["siblings"] = []
		_members.append(copy)
	_selected = -1
	if _members.is_empty():
		_add_member()
	else:
		_switch_member(0)
	_error_box.hide()
	show()


func refresh_language() -> void:
	_title.text = tr("family.title")
	_close.text = tr("person.close")
	_save.text = tr("family.confirm")
	_add.text = "+"
	_add.accessibility_name = tr("family.add")
	_remove.text = "−"
	_remove.accessibility_name = tr("family.remove")
	_randomize.text = tr("family.randomize")
	_randomize.accessibility_name = tr("family.randomize")
	_person.accessibility_name = tr("family.member")
	for label: Label in _labels:
		label.text = tr(_labels[label])
	_name.accessibility_name = tr("family.name")
	_age.accessibility_name = tr("family.age")
	_options(_pronoun, PRONOUNS)
	_options(_outfit, OUTFITS)
	_options(_vocation, VOCATIONS)
	_options(_trait_one, TRAITS)
	_options(_trait_two, TRAITS)
	_options(_relationship, LINKS)
	_update_overview()
	if _selected >= 0:
		_switch_member(_selected)


func show_save_error() -> void:
	_error.text = tr("library.error")
	_error_box.show()


func _make_card(parent: Container) -> VBoxContainer:
	var card := PanelContainer.new()
	card.add_theme_stylebox_override("panel", UIStyle.sunken_well(16, 12.0, 10.0))
	parent.add_child(card)
	var box := VBoxContainer.new()
	box.add_theme_constant_override("separation", 8)
	card.add_child(box)
	return box


func _field(parent: Container, input: Control, translation: String) -> VBoxContainer:
	var column := VBoxContainer.new()
	column.size_flags_horizontal = Control.SIZE_EXPAND_FILL
	column.add_theme_constant_override("separation", 4)
	parent.add_child(column)
	var label := Label.new()
	label.add_theme_font_size_override("font_size", 13)
	label.add_theme_color_override("font_color", UIStyle.INK_SECONDARY)
	column.add_child(label)
	_labels[label] = translation
	input.accessibility_name = tr(translation)
	input.custom_minimum_size = Vector2(48, 48)
	column.add_child(input)
	return column


func _button(container: Container, button: Button, handler: Callable, expand := true) -> void:
	container.add_child(button)
	button.custom_minimum_size = Vector2(48, 48)
	if expand:
		button.size_flags_horizontal = Control.SIZE_EXPAND_FILL
	button.pressed.connect(handler)


func _options(control: OptionButton, keys: Array) -> void:
	control.clear()
	for key: String in keys:
		control.add_item(tr(key))


func _switch_member(index: int) -> void:
	if index < 0 or index >= _members.size():
		return
	_selected = index
	var member := _members[index]
	_loading = true
	_name.text = member.name
	_age.text = str(member.age) if member.age >= 0 else ""
	_pronoun.select(member.pronoun)
	_outfit.select(member.outfit)
	_vocation.select(member.vocation)
	_trait_one.select(member.first_trait)
	_trait_two.select(member.second_trait)
	_relationship.select(member.relationship)
	_refresh_members()
	_guardian.select(member.guardian)
	_partner.select(int(member.get("partner", 0)))
	var sibs: Array = member.get("siblings", [])
	_sibling.select(int(sibs[0]) if not sibs.is_empty() else 0)
	_loading = false
	_update_overview()


func _refresh_members() -> void:
	_person.clear()
	_guardian.clear()
	_partner.clear()
	_sibling.clear()
	_guardian.add_item(tr("family.independent"))
	_partner.add_item(tr("family.none"))
	_sibling.add_item(tr("family.none"))
	var current_slot := _selected + 1
	var current_age := int(_members[_selected].age) if _selected >= 0 else 0
	for index in range(_members.size()):
		var slot := index + 1
		var label := str(_members[index].name).strip_edges()
		if label.is_empty():
			label = tr("family.member_number").format({"number": slot})
		_person.add_item(label)
		_guardian.add_item(label)
		_partner.add_item(label)
		_sibling.add_item(label)
		_guardian.set_item_disabled(slot, index == _selected or int(_members[index].age) < 18)
		var candidate_age := int(_members[index].age)
		var related := int(_members[_selected].get("guardian", 0)) == slot or int(_members[index].get("guardian", 0)) == current_slot
		var is_sib: bool = slot in (_members[_selected].get("siblings", []) as Array)
		_partner.set_item_disabled(slot, index == _selected or current_age < 18 or candidate_age < 18 or related or is_sib)
		var is_spouse := int(_members[_selected].get("partner", 0)) == slot
		_sibling.set_item_disabled(slot, index == _selected or related or is_spouse)
	_person.select(_selected)
	_add.disabled = _members.size() >= Household.MAX_MEMBERS
	_remove.disabled = _members.size() <= 1


func _edit_member() -> void:
	if _loading or _selected < 0:
		return
	var guardian := _guardian.selected
	var data := _members[_selected]
	data.name = _name.text
	data.age = _age.text.to_int() if _age.text.is_valid_int() else -1
	data.pronoun = _pronoun.selected
	data.outfit = _outfit.selected
	data.vocation = _vocation.selected
	data.first_trait = _trait_one.selected
	data.second_trait = _trait_two.selected
	data.relationship = _relationship.selected
	data.guardian = maxi(0, guardian)
	_refresh_members()
	_guardian.select(data.guardian)
	_partner.select(int(data.get("partner", 0)))
	var sibs: Array = data.get("siblings", [])
	_sibling.select(int(sibs[0]) if not sibs.is_empty() else 0)
	_update_overview()
	_error_box.hide()


func _set_partner(slot: int) -> void:
	if _loading or _selected < 0:
		return
	var my_slot := _selected + 1
	var old_partner := int(_members[_selected].get("partner", 0))
	if old_partner > 0 and old_partner <= _members.size():
		_members[old_partner - 1]["partner"] = 0
	if slot > 0 and slot <= _members.size() and slot != my_slot:
		var other_old := int(_members[slot - 1].get("partner", 0))
		if other_old > 0 and other_old <= _members.size():
			_members[other_old - 1]["partner"] = 0
		_members[_selected]["partner"] = slot
		_members[slot - 1]["partner"] = my_slot
	else:
		_members[_selected]["partner"] = 0
	_refresh_members()
	_partner.select(int(_members[_selected].get("partner", 0)))
	_error_box.hide()


func _set_sibling(slot: int) -> void:
	if _loading or _selected < 0:
		return
	var my_slot := _selected + 1
	var old_sibs: Array = _members[_selected].get("siblings", []).duplicate()
	for prev: int in old_sibs:
		if prev > 0 and prev <= _members.size():
			var other_sibs: Array = _members[prev - 1].get("siblings", [])
			other_sibs.erase(my_slot)
	_members[_selected]["siblings"] = []
	if slot > 0 and slot <= _members.size() and slot != my_slot:
		_members[_selected]["siblings"] = [slot]
		var target_sibs: Array = _members[slot - 1].get("siblings", [])
		if not (my_slot in target_sibs):
			target_sibs.append(my_slot)
	_refresh_members()
	var sibs: Array = _members[_selected].get("siblings", [])
	_sibling.select(int(sibs[0]) if not sibs.is_empty() else 0)
	_error_box.hide()


func _randomize_family() -> void:
	_preset_seed += 1
	var a: String = PRESET_NAMES[_preset_seed % PRESET_NAMES.size()]
	var b: String = PRESET_NAMES[(_preset_seed + 3) % PRESET_NAMES.size()]
	var c: String = PRESET_NAMES[(_preset_seed + 5) % PRESET_NAMES.size()]
	var d: String = PRESET_NAMES[(_preset_seed + 7) % PRESET_NAMES.size()]
	_members = [
		{"name": a, "age": 31, "guardian": 0, "relationship": 0, "pronoun": 1, "outfit": 0,
			"vocation": 1, "first_trait": 2, "second_trait": 5, "partner": 2, "siblings": []},
		{"name": b, "age": 33, "guardian": 0, "relationship": 0, "pronoun": 2, "outfit": 1,
			"vocation": 2, "first_trait": 1, "second_trait": 4, "partner": 1, "siblings": []},
		{"name": c, "age": 9, "guardian": 1, "relationship": 1, "pronoun": 3, "outfit": 2,
			"vocation": 0, "first_trait": 3, "second_trait": 0, "partner": 0, "siblings": [4]},
		{"name": d, "age": 6, "guardian": 1, "relationship": 2, "pronoun": 1, "outfit": 3,
			"vocation": 0, "first_trait": 1, "second_trait": 0, "partner": 0, "siblings": [3]},
	]
	_switch_member(0)
	_error_box.hide()


func _update_overview() -> void:
	_overview.text = tr("family.provisions").format({"count": _members.size(), "capacity": Household.MAX_MEMBERS})


func _add_member() -> void:
	if _members.size() >= Household.MAX_MEMBERS:
		return
	_members.append({"name": "", "age": 25, "guardian": 0, "relationship": 0,
		"pronoun": 0, "outfit": _members.size() % OUTFITS.size(), "vocation": 0,
		"first_trait": 0, "second_trait": 0, "partner": 0, "siblings": []})
	_switch_member(_members.size() - 1)


func _remove_member() -> void:
	if _members.size() <= 1:
		return
	var removed_slot := _selected + 1
	_members.remove_at(_selected)
	for member in _members:
		if int(member.guardian) == removed_slot:
			member.guardian = 0
		elif int(member.guardian) > removed_slot:
			member.guardian -= 1
		if int(member.get("partner", 0)) == removed_slot:
			member["partner"] = 0
		elif int(member.get("partner", 0)) > removed_slot:
			member["partner"] = int(member["partner"]) - 1
		var adjusted_sibs: Array = []
		for sib: int in member.get("siblings", []):
			if sib < removed_slot:
				adjusted_sibs.append(sib)
			elif sib > removed_slot:
				adjusted_sibs.append(sib - 1)
		member["siblings"] = adjusted_sibs
	_switch_member(mini(_selected, _members.size() - 1))


func _submit() -> void:
	var diagnostic := {}
	var valid: Variant = Household.validate(_members, diagnostic)
	if valid == null:
		_switch_member(int(diagnostic.get("index", 0)))
		_error.text = tr(diagnostic.get("key", "family.invalid")).format({"number": _selected + 1})
		_error_box.show()
		return
	apply_requested.emit(valid)
