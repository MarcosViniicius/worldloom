extends SceneTree

const Clock = preload("res://sim/core/turn_clock.gd")
const Main = preload("res://app/foundation.tscn")
const Terrain = preload("res://sim/world/valley_terrain.gd")
const Flood = preload("res://sim/world/first_flood.gd")
const Archive = preload("res://storage/flood_archive.gd")
const Draft = preload("res://sim/world/valley_draft.gd")
const DraftStore = preload("res://storage/valley_draft_store.gd")
const Household = preload("res://sim/people/founding_household.gd")
const Living = preload("res://sim/world/living_world.gd")
const Codex = preload("res://storage/codex_store.gd")
const Stories = preload("res://content/scenarios/launch_stories.gd")
const BranchComparator = preload("res://ui/branch_comparator.gd")
const UIStyle = preload("res://ui/ui_style.gd")

var _failures: int = 0
var _checks: int = 0
var _archive_path := "user://test-flood-archive-%d-%d" % [OS.get_process_id(), Time.get_ticks_usec()]


func _initialize() -> void:
	_run.call_deferred()


func _run() -> void:
	_test_clock()
	_test_valley_generator()
	_test_flood()
	_test_archive()
	_test_draft()
	_test_households()
	_test_living_world()
	_test_economy_and_government()
	_test_m7_features()
	_test_m8_government_and_diplomacy()
	_test_m9_and_m10()
	await _test_foundation()
	_remove_test_archive(_archive_path)
	if "--verify-failure" in OS.get_cmdline_user_args():
		_check(false, "Deliberate failure to verify the runner exit code")
	print("%d checks, %d failed." % [_checks, _failures])
	quit(0 if _checks > 0 and _failures == 0 else 1)


func _test_clock() -> void:
	var clock := Clock.new()
	_check(not clock.advance(3.0) and clock.completed_turns == 0, "Clock starts paused")
	clock.is_paused = false
	_check(not clock.advance(0.25), "Fraction of a turn is retained")
	_check(clock.advance(0.25) and clock.turn_of_day() == 1, "Turn completes after 0.5 seconds")
	clock.step_day()
	_check(clock.is_paused and clock.day_of_year() == 2 and clock.turn_of_day() == 1,
		"Step advances to the same turn on the next day")
	for year_day in range(59):
		clock.step_day()
	_check(clock.year() == 2 and clock.day_of_year() == 1, "Year rolls over after 60 days")

	for speed: int in [1, 2, 4]:
		var timed := Clock.new()
		timed.speed = speed
		timed.is_paused = false
		for frame in range(16):
			timed.advance(0.125 / speed)
		_check(timed.completed_turns == 4, "Equivalent simulated time at %d×" % speed)

	var stalled := Clock.new()
	stalled.is_paused = false
	stalled.advance(6.0)
	_check(stalled.completed_turns == Clock.MAX_TURNS_PER_UPDATE, "Catch-up is limited per update")
	stalled.advance(0.125)
	_check(stalled.completed_turns == 12, "Catch-up preserves pending turns")


func _test_valley_generator() -> void:
	var authored := Terrain.first_flood()
	_check(authored.tile_at(Vector2i(31, 30)) == Terrain.Tile.BRIDGE and
		authored.tile_at(Vector2i(30, 30)) == Terrain.Tile.WATER, "Authored channel has a bridge")
	_check(authored.reachable(Terrain.PLAZA, Terrain.LOW_GARDEN) and
		not authored.reachable(Terrain.PLAZA, Terrain.LOW_GARDEN, [Terrain.LOW_GARDEN]),
		"Flood blocks the lower garden without moving it")
	var valid := true
	for seed_number in range(100):
		var first := Terrain.generate(seed_number)
		var second := Terrain.generate(seed_number)
		if first.tiles != second.tiles or first.elevation != second.elevation:
			valid = false
		var previous_channel := PackedInt32Array()
		for x in range(Terrain.SIZE):
			var channel := PackedInt32Array()
			for y in range(Terrain.SIZE):
				if first.tile_at(Vector2i(x, y)) == Terrain.Tile.WATER:
					channel.append(y)
			if channel.size() != 2 or (x > 0 and not (channel[0] in previous_channel or channel[1] in previous_channel)):
				valid = false
			previous_channel = channel
	_check(valid, "100 seeds give reproducible connected channels")
	_check(Terrain.generate(3).tiles != Terrain.generate(4).tiles, "Different seeds can shape different valleys")


func _test_flood() -> void:
	for choice: int in [Flood.Policy.CLOSED, Flood.Policy.OPEN, Flood.Policy.AUTOMATIC]:
		var first := Flood.new()
		var open_reserve := choice != Flood.Policy.CLOSED
		_check(first.queue_policy(21, choice) and first.queue_policy(21, choice),
			"Retrying the same policy command is idempotent")
		_check(not first.queue_policy(21, (choice + 1) % 3), "Reusing the command ID with a different policy fails")
		for turn in range(24):
			first.advance_turn()
		_check(not first.queue_policy(22, Flood.Policy.OPEN), "A policy submitted after the decision window fails")
		for day_number in range(1, 7):
			var expected_missing := 0 if open_reserve or day_number <= 3 else 4
			var expected_stock := 24 - 4 * maxi(0, day_number - 3) if open_reserve else 24
			var daily := first.report(day_number)
			_check(daily.production == 8 and daily.water == 12 and daily.missing == expected_missing and
				daily.reserve_stock == expected_stock and daily.free_stock == maxi(0, 12 - day_number * 4),
				"First flood reconciles day %d under policy %d" % [day_number, choice])
		var day_four := first.report(4)
		_check(day_four.regular_by_household == [3, 3, 2] and
			day_four.reserve_by_household == ([1, 1, 2] if open_reserve else [0, 0, 0]),
			"Day 4 attributes reserves to the correct households")
		_check(first.total_missing == (0 if open_reserve else 12), "Flood reconciles all six days")
		for turn in range(4):
			first.advance_turn()
		_check(first.report(7).production == 16 and first.free_stock == 4 and
			not first.advance_turn(), "Both gardens recover on day 7 and the scenario ends")

	var original := Flood.new()
	original.queue_policy(1, Flood.Policy.AUTOMATIC)
	for turn in range(14):
		original.advance_turn()
	var json_copy: Variant = JSON.parse_string(JSON.stringify(original.snapshot()))
	var recovered := Flood.restore(json_copy)
	_check(recovered != null, "A mid-day snapshot round-trips through JSON")
	if recovered != null:
		for turn in range(14):
			original.advance_turn()
			recovered.advance_turn()
		_check(original.events() == recovered.events() and original.report(7) == recovered.report(7),
			"Snapshot restoration reproduces events and balances")
	json_copy["completed_turns"] = 1.5
	_check(Flood.restore(json_copy) == null, "Snapshot rejects fractional turn numbers")
	var canonical: Dictionary
	for speed: int in [1, 2, 4]:
		var replayed := Flood.new()
		var timer := Clock.new()
		timer.is_paused = false
		timer.speed = speed
		replayed.queue_policy(1, Flood.Policy.AUTOMATIC)
		while timer.completed_turns < 24:
			timer.advance(0.125)
			while replayed.completed_turns < mini(timer.completed_turns, 24):
				replayed.advance_turn()
			if replayed.completed_turns == 12:
				replayed = Flood.restore(replayed.snapshot())
		if canonical.is_empty():
			canonical = replayed.report(6)
		_check(canonical == replayed.report(6), "The restored outcome is independent of %d× speed" % speed)


func _test_archive() -> void:
	var store := Archive.new(_archive_path)
	var id := store.create_world()
	var trial := Flood.new()
	_check(id > 0 and store.save_world(id, "Figueira", trial, true) == OK,
		"A world waiting for its vote can be saved")
	_check(store.save_world(id, "../../name_is_text", trial, true) == OK,
		"Display names are stored as text without affecting paths")
	trial.queue_policy(1, Flood.Policy.OPEN)
	for index in range(20):
		trial.advance_turn()
		if (index + 1) % 4 == 0:
			_check(store.save_world(id, "Figueira", trial, false) == OK, "Advance a save generation")

	var current := store.load_world(id)
	_check(current.get("generation") == 7 and current.flood.completed_turns == 20,
		"The newest valid generation is selected")
	var directory := _archive_path.path_join(str(id))
	_check(DirAccess.get_files_at(directory).size() == Archive.KEEP_GENERATIONS, "Only three valid generations remain")
	var bad := FileAccess.open(directory.path_join("generation-7.json"), FileAccess.WRITE)
	bad.store_string("{cut off")
	bad.close()
	var temporary := FileAccess.open(directory.path_join("generation-8.json.partial"), FileAccess.WRITE)
	temporary.store_string("interrupted")
	temporary.close()
	var fallback := store.load_world(id)
	_check(fallback.get("recovered") == true and fallback.get("generation") == 6 and
		fallback.flood.completed_turns == 16, "Corruption and interrupted writes recover the previous valid generation")

	var copy := store.duplicate_world(id, "Figueira")
	_check(copy > id and store.entries().size() == 2, "Homonymous worlds remain independent")
	var duplicate := store.load_world(copy)
	duplicate.flood.advance_turn()
	store.save_world(copy, "Figueira", duplicate.flood, false)
	_check(store.load_world(copy).flood.completed_turns == 17 and store.load_world(id).flood.completed_turns == 16,
		"Writing a copy leaves the source untouched")
	var third := store.duplicate_world(id, "Figueira")
	_check(third > copy and store.entries().size() == 3, "Q07: Three homonymous worlds stay isolated")
	_check(store.trash_world(copy) == OK and store.entries().size() == 2 and store.trashed_entries().size() == 1,
		"Q07: Moving a world to trash removes it from active entries")
	_check(store.restore_world(copy) == OK and store.entries().size() == 3 and store.trashed_entries().is_empty(),
		"Q07: Restoring from trash recovers the world")
	store.simulate_write_error = true
	_check(store.save_world(id, "Figueira", duplicate.flood, false) != OK and store.load_world(id).flood.completed_turns == 16,
		"Q08: Simulated write failure leaves existing valid generation intact")
	store.simulate_write_error = false
	_check(store.trash_world(third) == OK and store.purge_world(third) == OK and store.trashed_entries().is_empty(),
		"Purging removes a trashed world permanently")


func _remove_test_archive(path: String) -> void:
	for child in DirAccess.get_directories_at(path):
		_remove_test_archive(path.path_join(child))
	for file in DirAccess.get_files_at(path):
		DirAccess.remove_absolute(ProjectSettings.globalize_path(path.path_join(file)))
	DirAccess.remove_absolute(ProjectSettings.globalize_path(path))


func _test_draft() -> void:
	var world := Draft.new(123)
	var origin := Vector2i(0, 0)
	var before := world.terrain.tile_at(origin)
	_check(world.brush_cells(origin, 3).size() == 11, "Circular brush clips to the map edge")
	_check(world.paint(origin, 0, Terrain.Tile.WOODLAND) and
		world.terrain.tile_at(origin) == Terrain.Tile.WOODLAND and world.undo() and
		world.terrain.tile_at(origin) == before, "Paint and undo restore the original tile")
	_check(world.paint(origin, 0, Terrain.Tile.WATER) and world.reshape(origin, 0, 1) and
		world.terrain.tile_at(origin) == Terrain.Tile.LAND, "Raising shallow water creates land")
	_check(world.reshape(origin, 0, -1) and world.terrain.tile_at(origin) == Terrain.Tile.WATER,
		"Lowering the bank to zero fills the cell with water")
	_check(world.reshape(origin, 1, 0) and world.terrain.tile_at(Vector2i(1, 0)) == Terrain.Tile.WATER,
		"Leveling takes the original center elevation")
	var plaza := Draft.NO_CELL
	for y in range(Terrain.SIZE):
		for x in range(Terrain.SIZE):
			var point := Vector2i(x, y)
			if world.can_found(point):
				plaza = point
				break
		if plaza != Draft.NO_CELL:
			break
	_check(plaza != Draft.NO_CELL and world.found(plaza), "A generated valley admits a valid founding site")
	var state := world.snapshot()
	_check(not world.paint(plaza + Vector2i(2, 0), 3, Terrain.Tile.WATER) and world.snapshot() == state,
		"A brush crossing the settlement footprint applies no partial edit")
	var path := _archive_path.path_join("draft")
	var store := DraftStore.new(path)
	_check(store.save(world) == OK, "A drafted valley is saved")
	_check(world.paint(origin, 0, Terrain.Tile.WATER) and store.save(world) == OK,
		"An edited draft writes its next generation")
	var loaded := DraftStore.new(path).load_latest()
	_check(loaded != null and loaded.snapshot() == world.snapshot(), "Reopening the draft restores the custom terrain")
	var broken := FileAccess.open(path.path_join("slot-0.json"), FileAccess.WRITE)
	broken.store_string("truncated")
	broken.close()
	var recovered := DraftStore.new(path).load_latest()
	_check(recovered != null and recovered.snapshot() == state, "Draft falls back to the valid slot if interrupted")


func _test_households() -> void:
	var parent := {"name": "Rita", "age": 36, "guardian": 0, "relationship": Household.Relationship.NONE}
	var child := {"name": "Clara", "age": 7, "guardian": 1, "relationship": Household.Relationship.ADOPTION}
	var valid: Variant = Household.validate([parent, child])
	_check(valid != null and valid[1].guardian == 1, "A child and an adult can form an adoptive household")
	var child_guardian := child.duplicate()
	child_guardian.guardian = 2
	_check(Household.validate([parent, child_guardian]) == null, "A minor cannot be their own guardian")
	var too_young := parent.duplicate()
	too_young.age = 20
	var diagnostic := {}
	_check(Household.validate([too_young, child], diagnostic) == null and diagnostic.index == 1,
		"An invalid age gap identifies the dependent")
	var copied_trait := parent.duplicate()
	copied_trait.first_trait = 2
	copied_trait.second_trait = 2
	_check(Household.validate([copied_trait]) == null, "Duplicate traits are rejected")
	_check(Household.validate(Array([parent, parent, parent, parent, parent, parent, parent, parent, parent])) == null,
		"The draft cannot exceed eight people")
	var draft := Draft.new(123)
	_check(not draft.set_household([parent, child]), "A household requires a founded site")
	for y in range(Terrain.SIZE):
		if draft.settlement != Draft.NO_CELL:
			break
		for x in range(Terrain.SIZE):
			if draft.found(Vector2i(x, y)):
				break
	_check(draft.set_household([parent, child]) and not draft.undo(), "Undo cannot remove an occupied town site")
	var accepted := draft.snapshot()
	_check(not draft.set_household([too_young, child]) and draft.snapshot() == accepted,
		"Invalid family edits leave the previous household intact")
	var restored := Draft.restore(accepted)
	_check(restored != null and restored.founding_household == draft.founding_household,
		"The saved draft preserves appearances, ages and relationships")

	var spouse_a := {"name": "Ana", "age": 30, "guardian": 0, "relationship": Household.Relationship.NONE, "partner": 2, "siblings": []}
	var spouse_b := {"name": "Beto", "age": 32, "guardian": 0, "relationship": Household.Relationship.NONE, "partner": 1, "siblings": []}
	var sib_a := {"name": "Lia", "age": 8, "guardian": 1, "relationship": Household.Relationship.BIRTH, "partner": 0, "siblings": [4]}
	var sib_b := {"name": "Ivo", "age": 6, "guardian": 1, "relationship": Household.Relationship.BIRTH, "partner": 0, "siblings": [3]}
	_check(Household.validate([spouse_a, spouse_b, sib_a, sib_b]) != null,
		"Q09: Mutual adult partnership and child siblings validate together")
	var bad_partner := spouse_b.duplicate()
	bad_partner.age = 16
	bad_partner.guardian = 1
	bad_partner.relationship = Household.Relationship.CARE
	_check(Household.validate([spouse_a, bad_partner]) == null, "Q09: Partnership with a minor is rejected")
	var sib_spouse := spouse_b.duplicate()
	sib_spouse.siblings = [1]
	var spouse_a_sib := spouse_a.duplicate()
	spouse_a_sib.siblings = [2]
	_check(Household.validate([spouse_a_sib, sib_spouse]) == null, "Q09: Partnership between siblings is rejected")


func _test_living_world() -> void:
	var draft := Draft.new(42)
	var site := Draft.NO_CELL
	for y in range(Terrain.SIZE):
		if site != Draft.NO_CELL:
			break
		for x in range(Terrain.SIZE):
			if draft.can_found(Vector2i(x, y)):
				site = Vector2i(x, y)
				break
	_check(site != Draft.NO_CELL and draft.found(site), "Living world test finds valid founding site")
	var founder_a := {"name": "Marina", "age": 31, "guardian": 0, "relationship": 0, "partner": 2, "siblings": []}
	var founder_b := {"name": "Tomas", "age": 33, "guardian": 0, "relationship": 0, "partner": 1, "siblings": []}
	var child := {"name": "Clara", "age": 8, "guardian": 1, "relationship": 1, "partner": 0, "siblings": []}
	_check(draft.set_household([founder_a, founder_b, child]), "Draft accepts multi-member founding household")

	var world := Living.from_draft(draft)
	_check(world.residents.size() == 3 and world.houses.size() == 1, "LivingWorld spawns household and house from draft")
	_check(world.residents[0].partner_id == world.residents[1].id, "Partnership IDs map across residents")

	_check(world.apply_command(1, "POWER_DROUGHT", {"center": [site.x, site.y], "radius": 3}) and
		world.apply_command(1, "POWER_DROUGHT", {"center": [site.x, site.y], "radius": 3}),
		"LivingWorld commands are idempotent")
	_check(not world.apply_command(1, "POWER_FERTILE_RAIN", {"center": [site.x, site.y], "radius": 3}),
		"Reusing command ID with different power fails")

	var house_cell: Vector2i = world.houses[0].cell
	_check(world.apply_command(2, "BRUSH", {"center": [house_cell.x, house_cell.y], "radius": 0, "tool": "water"}),
		"Q20: Water brush executes on populated house cell")
	_check(world.residents.size() == 3 and world.terrain.tile_at(world.residents[0].cell) != Terrain.Tile.WATER,
		"Q20: Carving water relocates residents onto dry land without loss")

	var new_house_cell: Vector2i = world.houses[0].cell
	_check(world.apply_command(3, "POWER_DROUGHT", {"center": [new_house_cell.x, new_house_cell.y], "radius": 1}),
		"Q20: Drought dries area around house")
	_check(world.apply_command(4, "POWER_LIGHTNING", {"center": [new_house_cell.x, new_house_cell.y]}),
		"Q20: Lightning strikes house cell")
	var idx := new_house_cell.y * Terrain.SIZE + new_house_cell.x
	_check(world.houses[0].damaged and world.fire_days[idx] > 0,
		"Q20: Lightning damages shelter and ignites dry cell")
	_check(world.apply_command(5, "POWER_FERTILE_RAIN", {"center": [new_house_cell.x, new_house_cell.y], "radius": 3}),
		"Q20: Fertile rain casts over fire")
	_check(world.fire_days[idx] == 0 and world.drought_days[idx] == 0 and world.fertile_days[idx] > 0,
		"Q20: Fertile rain extinguishes fire and clears drought")
	_check(world.apply_command(6, "POWER_SUDDEN_FLOOD", {"center": [site.x, site.y], "radius": 3}),
		"Q20: Sudden flood casts cleanly")
	for person in world.residents:
		_check(world.terrain.contains(person.cell) and world.terrain.tile_at(person.cell) != Terrain.Tile.WATER,
			"Q20: Resident stays safely inside walkable map after disasters")

	var first_id := int(world.residents[0].id)
	var before_xp := int(world.residents[0].craft_xp)
	_check(world.apply_command(7, "POWER_INSPIRE", {"person_id": first_id}) and
		int(world.person_by_id(first_id).craft_xp) == before_xp + 30,
		"Inspire adds 30 craft xp")
	_check(world.apply_command(8, "POWER_HEAL", {"person_id": first_id}) and
		int(world.person_by_id(first_id).health) == 100 and int(world.person_by_id(first_id).food) == 100,
		"Heal restores health and vigor to 100")
	_check(world.apply_command(9, "DIRECT_ORDER", {"person_id": first_id, "target": [site.x, site.y], "task": "work"}),
		"Direct order assigns target cell")
	_check(world.apply_command(10, "TOGGLE_FAVORITE", {"person_id": first_id}) and bool(world.person_by_id(first_id).favorite),
		"Favorite toggles cleanly")

	var second_family := [{"name": "Nora", "age": 28, "guardian": 0, "relationship": 0}]
	_check(world.apply_command(11, "ADD_HOUSEHOLD", {"cell": [site.x + 1, site.y], "members": second_family, "name": "home.settler"}) and
		world.houses.size() == 2 and world.residents.size() == 4,
		"Adding a second household expands the living settlement")

	for turn in range(8):
		world.advance_turn()
	var json_snap: Variant = JSON.parse_string(JSON.stringify(world.snapshot()))
	var copy := Living.restore(json_snap)
	_check(copy != null and copy.residents.size() == 4 and copy.houses.size() == 2,
		"LivingWorld JSON snapshot round-trips cleanly")
	if copy != null:
		for turn in range(8):
			world.advance_turn()
			copy.advance_turn()
		_check(world.snapshot() == copy.snapshot(),
			"Restored LivingWorld stays bit-identical across subsequent turns")

	var store := Archive.new(_archive_path.path_join("living"))
	var lid := store.create_world()
	_check(store.save_living(lid, "Vale Vivo", world) == OK, "LivingWorld saves to archive")
	var loaded := store.load_world(lid)
	_check(not loaded.is_empty() and loaded.get("kind") == "living" and loaded.living.residents.size() == 4,
		"LivingWorld reloads from archive with all residents")


func _test_economy_and_government() -> void:
	var draft := Draft.new(42)
	var site := Draft.NO_CELL
	for y in range(Terrain.SIZE):
		if site != Draft.NO_CELL:
			break
		for x in range(Terrain.SIZE):
			if draft.can_found(Vector2i(x, y)):
				site = Vector2i(x, y)
				break
	draft.found(site)
	var m1 := {"name": "Marina", "age": 31, "guardian": 0, "relationship": 0, "partner": 2, "siblings": []}
	var m2 := {"name": "Tomas", "age": 33, "guardian": 0, "relationship": 0, "partner": 1, "siblings": []}
	var m3 := {"name": "Clara", "age": 8, "guardian": 1, "relationship": 1, "partner": 0, "siblings": []}
	draft.set_household([m1, m2, m3])
	var world := Living.from_draft(draft)

	# Q10: Build queue, 50% cancel refund, cut route, demolish 25% refund, idempotent command
	var well_spot := site + Vector2i(2, 0)
	var wood_before := world.economy.wood
	var stone_before := world.economy.stone
	_check(world.apply_command(101, "QUEUE_BUILD", {"kind": "well", "cell": [well_spot.x, well_spot.y], "priority": 1}) and
		world.apply_command(101, "QUEUE_BUILD", {"kind": "well", "cell": [well_spot.x, well_spot.y], "priority": 1}),
		"Q10: Queueing build command is idempotent")
	_check(world.economy.wood == wood_before - 2 and world.economy.stone == stone_before - 2,
		"Q10: Queued build reserves exact materials")
	var bid := int(world.economy.build_queue[0].id)
	world.economy.advance_builds(world.terrain, world.settlement, 1)
	_check(int(world.economy.build_queue[0].progress) == 1, "Q10: Build reaches 50 percent progress")
	_check(world.apply_command(102, "CANCEL_BUILD", {"build_id": bid}) and
		world.economy.wood == wood_before - 1 and world.economy.stone == stone_before - 1,
		"Q10: Cancelling at 50 percent refunds unspent half")

	var isolated := site + Vector2i(4, 0)
	for offset: Vector2i in Terrain.DIRECTIONS:
		var p := isolated + offset
		world.apply_command(110 + offset.x * 3 + offset.y, "BRUSH", {"center": [p.x, p.y], "radius": 0, "tool": "water"})
	_check(world.apply_command(120, "QUEUE_BUILD", {"kind": "garden", "cell": [isolated.x, isolated.y], "priority": 1}),
		"Q10: Cut-off site can be queued")
	world.economy.advance_builds(world.terrain, world.settlement, 2)
	_check(world.economy.build_queue[0].status_key == "build.no_route" and int(world.economy.build_queue[0].progress) == 0,
		"Q10: Blocked route pauses construction with clear status")
	world.apply_command(121, "CANCEL_BUILD", {"build_id": int(world.economy.build_queue[0].id)})

	var quarry_spot := site + Vector2i(-2, 0)
	world.apply_command(122, "QUEUE_BUILD", {"kind": "quarry", "cell": [quarry_spot.x, quarry_spot.y], "priority": 1})
	world.economy.advance_builds(world.terrain, world.settlement, 4)
	_check(world.economy.has_structure("quarry"), "Quarry finishes construction")
	var wood_after_build := world.economy.wood
	_check(world.apply_command(123, "DEMOLISH_STRUCTURE", {"struct_id": int(world.economy.structures[0].id)}) and
		world.economy.wood == wood_after_build + 0, "Q10: Demolish applies 25 percent integer refund")

	# Build structures to unlock Era 2 and Era 3
	world.apply_command(124, "QUEUE_BUILD", {"kind": "woodcamp", "cell": [site.x + 2, site.y + 1], "priority": 1})
	world.economy.advance_builds(world.terrain, world.settlement, 2)
	world.apply_command(125, "QUEUE_BUILD", {"kind": "garden", "cell": [site.x + 2, site.y - 1], "priority": 1})
	world.economy.advance_builds(world.terrain, world.settlement, 2)
	_check(world.economy.evaluate_era(world.houses) == 2 or world.economy.era >= 2, "City advances to Era 2")
	world.apply_command(126, "QUEUE_BUILD", {"kind": "workshop", "cell": [site.x - 2, site.y + 1], "priority": 1})
	world.economy.advance_builds(world.terrain, world.settlement, 4)
	world.apply_command(127, "QUEUE_BUILD", {"kind": "granary", "cell": [site.x - 2, site.y - 1], "priority": 1})
	world.economy.advance_builds(world.terrain, world.settlement, 4)
	_check(world.economy.evaluate_era(world.houses) == 3 or world.economy.era >= 3, "City advances to Era 3")
	for t in range(8):
		world.advance_turn()
	world.apply_command(128, "QUEUE_BUILD", {"kind": "market", "cell": [site.x, site.y - 2], "priority": 1})
	world.economy.advance_builds(world.terrain, world.settlement, 6)
	_check(world.economy.has_structure("market"), "Market built in Era 3")

	# Q21: Low tax -> household savings + House Lv.2 + exact coin conservation
	var snap_before_preview := world.snapshot()
	var preview := world.gov.preview_tax_impact(40, 30, 5, 2, 1)
	_check(preview.protest_risk and world.snapshot() == snap_before_preview,
		"Live tax preview predicts protest risk with zero side effects")
	_check(world.apply_command(130, "SET_TAX_RATES", {"craft_rate": 0, "tariff_rate": 0, "prop_tax": 0, "exempt": 0}),
		"Q21: Low tax rates applied")
	var conserved := true
	for day_idx in range(10):
		for t in range(4):
			world.advance_turn()
			if not world.economy.verify_conservation(world.houses):
				conserved = false
	_check(conserved, "Q21: Coin conservation holds every turn under low tax")
	_check(int(world.houses[0].level) >= 2 and int(world.houses[0].coins) > 0,
		"Q21: Low tax grows savings and evolves house to Level 2")

	# Q21: Extortionate 40% tax + 30% tariff -> protest, audience petition, trust drop, emigration
	_check(world.apply_command(131, "SET_TAX_RATES", {"craft_rate": 40, "tariff_rate": 30, "prop_tax": 5, "exempt": 0}),
		"Q21: Extortionate tax rates applied")
	var trust_before := world.gov.trust
	var saw_protest := false
	for day_idx in range(20):
		for t in range(4):
			world.advance_turn()
			if not world.economy.verify_conservation(world.houses):
				conserved = false
		if world.gov.protest_days > 0:
			saw_protest = true
	_check(conserved, "Q21: Coin conservation holds across 40 percent tax and season rollover")
	_check(saw_protest and world.gov.trust < trust_before and world.gov.emigration_count > 0,
		"Q21: Extortionate taxes trigger protests, trust loss, and fiscal exodus")
	_check(not world.gov.pending_audience.is_empty(), "High taxes spawn a plaza audience petition")
	var aud_id := int(world.gov.pending_audience.id)
	_check(world.apply_command(132, "RESOLVE_AUDIENCE", {"audience_id": aud_id, "option_id": 1}) and
		world.gov.pending_audience.is_empty() and world.gov.craft_tax_rate == 30,
		"Resolving audience option lowers tax cleanly")
	_check(world.apply_command(133, "START_FESTIVAL", {}) and world.economy.verify_conservation(world.houses),
		"Festival preserves coin conservation")


func _test_m7_features() -> void:
	# 4 geographic formats reproducible and habitable
	for geo_kind: int in [Terrain.GeoFormat.VALLEY, Terrain.GeoFormat.ARCHIPELAGO, Terrain.GeoFormat.PLATEAU, Terrain.GeoFormat.DELTA]:
		var d1 := Draft.new(777, geo_kind)
		var d2 := Draft.new(777, geo_kind)
		_check(d1.terrain.tiles == d2.terrain.tiles and d1.terrain.elevation == d2.terrain.elevation,
			"GeoFormat %d is reproducible" % geo_kind)
		var found_site := Draft.NO_CELL
		for y in range(Terrain.SIZE):
			if found_site != Draft.NO_CELL:
				break
			for x in range(Terrain.SIZE):
				if d1.can_found(Vector2i(x, y)):
					found_site = Vector2i(x, y)
					break
		_check(found_site != Draft.NO_CELL, "GeoFormat %d admits a valid settlement site" % geo_kind)

	# M7 Disasters + Q09 Guardianship & Inheritance
	var draft := Draft.new(42)
	var site := Vector2i(32, 26)
	for y in range(Terrain.SIZE):
		if draft.settlement != Draft.NO_CELL:
			break
		for x in range(Terrain.SIZE):
			if draft.found(Vector2i(x, y)):
				site = Vector2i(x, y)
				break
	var adult_a := {"name": "Ana", "age": 34, "guardian": 0, "relationship": 0}
	var child_b := {"name": "Ivo", "age": 8, "guardian": 1, "relationship": 1}
	draft.set_household([adult_a, child_b])
	var world := Living.from_draft(draft)
	world.apply_command(201, "ADD_HOUSEHOLD", {"cell": [site.x + 1, site.y], "members": [{"name": "Beto", "age": 40, "guardian": 0, "relationship": 0}], "name": "home.settler"})
	world.houses[0].coins = 40
	world.economy.coins_emitted += 40
	var ana_id := int(world.residents[0].id)
	var ivo_id := int(world.residents[1].id)
	var beto_id := int(world.residents[2].id)
	world._handle_death(ana_id)
	_check(int(world.person_by_id(ivo_id).guardian_id) == beto_id and world.economy.verify_conservation(world.houses),
		"Q09: Orphan receives new adult guardian and inheritance preserves coin conservation")

	_check(world.apply_command(202, "POWER_METEORITE", {"center": [site.x + 3, site.y]}), "Meteorite casts cleanly")
	var midx := site.y * Terrain.SIZE + (site.x + 3)
	_check(world.ore_cells[midx] >= 10, "Meteorite deposits rich mineral ore")
	_check(world.apply_command(203, "POWER_QUAKE", {"center": [site.x, site.y], "radius": 5}), "Quake casts cleanly")
	_check(world.apply_command(204, "POWER_FROST", {"center": [site.x, site.y], "radius": 5}), "Frost casts cleanly")
	_check(world.apply_command(205, "POWER_FAUNA", {"center": [site.x, site.y], "radius": 3, "kind": 2}), "Pollinators spawn cleanly")

	# Codex persistence
	var codex_path := _archive_path.path_join("codex.json")
	var c1 := Codex.new(codex_path)
	c1.unlock("powers", "meteor")
	c1.unlock("eras", 5)
	var c2 := Codex.new(codex_path)
	_check("meteor" in c2.data.powers and 5 in c2.data.eras, "Codex persists discoveries globally")

	# Q12: 100-year headless simulation across 10 seeds
	var q12_ok := true
	var max_bytes := 0
	var max_era := 1
	for s_idx in range(10):
		var seed_num := 100 + s_idx * 17
		var d := Draft.new(seed_num)
		var fsite := Draft.NO_CELL
		for y in range(Terrain.SIZE):
			if fsite != Draft.NO_CELL:
				break
			for x in range(Terrain.SIZE):
				if d.found(Vector2i(x, y)):
					fsite = Vector2i(x, y)
					break
		d.set_household([
			{"name": "Marina", "age": 24, "guardian": 0, "relationship": 0, "partner": 2, "siblings": []},
			{"name": "Tomas", "age": 26, "guardian": 0, "relationship": 0, "partner": 1, "siblings": []},
		])
		var sim := Living.from_draft(d)
		sim.economy.auto_manage = true
		for turn in range(6000 * 4):
			sim.advance_turn()
		if sim.year() != 101 or not sim.economy.verify_conservation(sim.houses):
			q12_ok = false
		if sim.economy.wood < 0 or sim.economy.stone < 0 or sim.economy.treasury < 0:
			q12_ok = false
		var living_pop := 0
		for p in sim.residents:
			if p.alive:
				living_pop += 1
		if living_pop == 0:
			q12_ok = false
		max_era = maxi(max_era, sim.economy.era)
		var sz := JSON.stringify(sim.snapshot()).to_utf8_buffer().size()
		max_bytes = maxi(max_bytes, sz)
	_check(q12_ok and max_era >= 5 and max_bytes < 131072,
		"Q12: 100-year simulation across 10 seeds stays conserved, alive, reaches Era %d, size %d B" % [max_era, max_bytes])


func _test_m8_government_and_diplomacy() -> void:
	var draft := Draft.new(42)
	var site := Vector2i(32, 26)
	for y in range(Terrain.SIZE):
		if draft.settlement != Draft.NO_CELL:
			break
		for x in range(Terrain.SIZE):
			if draft.found(Vector2i(x, y)):
				site = Vector2i(x, y)
				break
	draft.set_household([{"name": "Marina", "age": 30, "guardian": 0, "relationship": 0}])
	var world := Living.from_draft(draft)

	# Q13: Lack of quorum (< 2 adults), then full election, tie-break, 4 regimes, 11 laws, expired audience
	_check(not world.apply_command(301, "RUN_ELECTION", {}), "Q13: Election with 1 adult rejects due to lack of quorum")
	world.apply_command(302, "ADD_HOUSEHOLD", {"cell": [site.x + 1, site.y], "members": [
		{"name": "Tomas", "age": 32, "guardian": 0, "relationship": 0},
		{"name": "Nora", "age": 28, "guardian": 0, "relationship": 0},
	], "name": "home.settler"})
	_check(world.apply_command(303, "RUN_ELECTION", {}) and world.gov.council_ids.size() == 3,
		"Q13: Election with 3 adults elects 3 council members")
	for reg: int in range(4):
		_check(world.apply_command(310 + reg, "SET_REGIME", {"regime": reg}) and world.gov.regime == reg,
			"Q13: Regime %d applies cleanly" % reg)
	for lid: int in range(11):
		_check(world.apply_command(320 + lid, "SET_LAW", {"law_id": lid, "option": 1}) and world.gov.law_option(lid) == 1,
			"Q13: Municipal law %d applies cleanly" % lid)

	world.apply_command(340, "SET_TAX_RATES", {"craft_rate": 35, "tariff_rate": 10, "prop_tax": 1, "exempt": 0})
	for d in range(4):
		for t in range(4):
			world.advance_turn()
	_check(not world.gov.pending_audience.is_empty(), "High tax opens audience")
	world.apply_command(341, "SET_TAX_RATES", {"craft_rate": 10, "tariff_rate": 5, "prop_tax": 1, "exempt": 0})
	for d in range(5):
		for t in range(4):
			world.advance_turn()
	_check(world.gov.pending_audience.is_empty(), "Q13: Expired audience resolves automatically via council")

	# Q14 & Q22: Neighbor city, trade route custody, broken route refund once, dispute, guard, Golden Peace
	var neighbor_cell := Vector2i(site.x - 10 if site.x >= 20 else site.x + 10, site.y)
	var border_cell := Vector2i(site.x - 5 if site.x >= 20 else site.x + 5, site.y)
	_check(world.apply_command(350, "FOUND_NEIGHBOR_CITY", {"name": "Porto Alto", "cell": [neighbor_cell.x, neighbor_cell.y], "relation": 20}),
		"Q14: Neighbor city founded")
	var cid := int(world.diplomacy.cities[0].id)
	var treasury_before := world.economy.treasury
	_check(world.apply_command(351, "START_TRADE_ROUTE", {"city_id": cid, "custody": 10}) and
		world.economy.treasury == treasury_before - 10 and world.economy.custody_coins == 10,
		"Q14: Trade route places coins into custody")
	var rid := int(world.diplomacy.trade_routes[0].id)
	_check(world.apply_command(352, "BREAK_TRADE_ROUTE", {"route_id": rid}) and
		world.economy.treasury == treasury_before and world.economy.custody_coins == 0,
		"Q14: Breaking route refunds custody once")
	_check(not world.apply_command(353, "BREAK_TRADE_ROUTE", {"route_id": rid}) and world.economy.treasury == treasury_before,
		"Q14: Cannot break same route twice for phantom coins")

	_check(world.apply_command(354, "TOGGLE_PERMANENT_PEACE", {"enabled": false}), "Permanent peace toggled off")
	_check(world.apply_command(355, "START_DISPUTE", {"city_id": cid, "border_cell": [border_cell.x, border_cell.y]}),
		"Q22: Border dispute and blockade start")
	_check(world.diplomacy.cities[0].dispute_active and world.houses.size() == 2,
		"Q22: Civilians shelter without deleting any household")
	_check(not world.apply_command(356, "START_TRADE_ROUTE", {"city_id": cid, "custody": 5}),
		"Q22: Trade blocked during active dispute")
	_check(world.apply_command(357, "POWER_GOLDEN_PEACE", {}) and world.diplomacy.permanent_peace and
		not world.diplomacy.cities[0].dispute_active and not world.diplomacy.cities[0].blockade,
		"Q14/Q22: Golden Peace immediately restores peace and clears blockades")
	_check(world.apply_command(358, "START_TRADE_ROUTE", {"city_id": cid, "custody": 8}),
		"Q22: Trade resumes cleanly after peace")
	for d in range(8):
		for t in range(4):
			world.advance_turn()
	_check(world.economy.verify_conservation(world.houses) and world.economy.custody_coins == 0,
		"Q14/Q22: Completed route settles custody with exact coin conservation")
	var snap: Variant = JSON.parse_string(JSON.stringify(world.snapshot()))
	var restored := Living.restore(snap)
	_check(restored != null and restored.diplomacy.cities.size() == 1 and restored.gov.laws == world.gov.laws,
		"M8: Regimes, 11 laws, and diplomacy round-trip cleanly")


func _test_m9_and_m10() -> void:
	# M9.1: Era 6 Grand Monument (river_academy) + coin conservation
	var world := Living.new()
	world.settlement = Vector2i(32, 26)
	world.economy.era = 6
	world.economy.wood = 80
	world.economy.stone = 80
	world.economy.treasury = 400
	world.economy.coins_emitted = 400
	var acad_cell := Vector2i(34, 26)
	_check(world.apply_command(401, "QUEUE_BUILD", {"kind": "river_academy", "cell": [acad_cell.x, acad_cell.y], "priority": 1}),
		"M9.1: Era 6 river_academy monument queues cleanly")
	for d in range(15):
		for t in range(4):
			world.advance_turn()
	_check(world.economy.has_structure("river_academy") and world.economy.verify_conservation(world.houses),
		"M9.1: river_academy completes while conserving exact coin balance")
	var bridge_cell := Vector2i(35, 26)
	_check(world.apply_command(402, "QUEUE_BUILD", {"kind": "monumental_bridge", "cell": [bridge_cell.x, bridge_cell.y], "priority": 1}),
		"M9.1: Era 6 monumental_bridge queues cleanly")
	for d in range(15):
		for t in range(4):
			world.advance_turn()
	_check(world.economy.has_structure("monumental_bridge") and world.economy.verify_conservation(world.houses),
		"M9.1: monumental_bridge completes while conserving exact coin balance")

	var fam: Array = Household.validate([
		{"name": "Sol", "age": 34, "pronoun": 1, "outfit": 0, "vocation": 1, "first_trait": 1, "second_trait": 2, "guardian": 0, "relationship": 0, "partner": 2, "siblings": []},
		{"name": "Mar", "age": 35, "pronoun": 2, "outfit": 1, "vocation": 2, "first_trait": 3, "second_trait": 4, "guardian": 0, "relationship": 0, "partner": 1, "siblings": []},
		{"name": "Luz", "age": 11, "pronoun": 1, "outfit": 2, "vocation": 0, "first_trait": 1, "second_trait": 3, "guardian": 1, "relationship": 1, "partner": 0, "siblings": []},
	])
	world._spawn_household(Vector2i(30, 26), "home.test", fam)
	var parent_id := int(world.residents[0].id)
	var gen := world.genealogy_for(parent_id)
	_check(not (gen.partner as Dictionary).is_empty() and (gen.children as Array).size() >= 1,
		"M9.1: Genealogy resolves partner and children links accurately")
	for _season in range(2):
		world.economy.record_seasonal_branches(true, 1)
	_check(world.economy.branch_level("ports") >= 1 and world.economy.branch_level("wisdom") >= 1 and world.economy.branch_level("order") >= 1,
		"City specialization branches advance seasonally to Rank 1 mastery")
	var vitals := world.summary_vitals()
	var goal := world.active_goal()
	_check(int(vitals.era) == 6 and not str(goal.key).is_empty(),
		"LivingWorld exposes summary vitals and dynamic progression goal")

	# M9.1: All 5 Launch Stories + deterministic setup + A/B comparator delta
	var stories := Stories.catalog()
	_check(stories.size() == 5, "Q15: All 5 launch stories registered")
	var story_worlds := {}
	for sid: String in ["two_wells", "two_cities_bridge", "tariff_revolt", "copper_star"]:
		var sw := Stories.create_living_story(sid)
		_check(sw != null and sw.settlement != Draft.NO_CELL and sw.houses.size() >= 1,
			"Q15: Launch story %s builds valid starting world" % sid)
		story_worlds[sid] = sw
	var revolt_eval := Stories.evaluate_story("tariff_revolt", story_worlds["tariff_revolt"])
	_check(not bool(revolt_eval.completed) and int(story_worlds["tariff_revolt"].gov.craft_tax_rate) == 35,
		"Q15: Tariff revolt begins with high tax challenge active")
	_check(story_worlds["two_cities_bridge"].diplomacy.cities.size() == 1 and story_worlds["copper_star"].diplomacy.cities.size() == 1,
		"Q15: Two-City Bridge and Copper Star initialize neighbor cities on valid map cells")
	story_worlds["tariff_revolt"].gov.trust = 72
	_check(bool(Stories.evaluate_story("tariff_revolt", story_worlds["tariff_revolt"]).completed),
		"Q15: Tariff revolt detects victory condition cleanly")
	var delta := BranchComparator.compute_delta(world, story_worlds["tariff_revolt"])
	_check(int(delta.era) >= 3 and delta.has("trust"), "M9.1: A/B comparator computes branch deltas cleanly")

	# M9.3 / M10.1 (Q17): Archive JSON backup round-trip, v1->v2 migration, future schema protection
	var mig_archive := Archive.new(_archive_path.path_join("migration"))
	var wid := mig_archive.create_world()
	_check(wid > 0 and mig_archive.save_living(wid, "Vila Migrada", world) == OK, "M10: Saves archive v2 cleanly")
	var exported := mig_archive.export_world_json(wid)
	var imported_id := mig_archive.import_world_json(exported)
	_check(imported_id > wid and mig_archive.load_world(imported_id).title == "Vila Migrada",
		"M9.3: Manual JSON backup exports and imports cleanly")

	# Inject legacy v1 generation file and verify clean forward migration
	var legacy_dir := ProjectSettings.globalize_path(_archive_path.path_join("migration").path_join(str(wid)))
	var v1_payload := JSON.stringify({
		"format": 1,
		"kind": "living",
		"title": "Legado v1",
		"waiting": false,
		"state": world.snapshot(),
	})
	var v1_envelope := JSON.stringify({"payload": v1_payload, "digest": v1_payload.sha256_text()})
	var f_v1 := FileAccess.open(legacy_dir.path_join("generation-90.json"), FileAccess.WRITE)
	f_v1.store_string(v1_envelope)
	f_v1.close()
	var loaded_v1 := mig_archive.load_world(wid)
	_check(not loaded_v1.is_empty() and loaded_v1.title == "Legado v1" and bool(loaded_v1.get("migrated", false)),
		"Q17: Legacy format=1 save migrates cleanly into v2 loader")

	# Inject future format=99 file and verify safe fallback to valid v1 without losing data
	var v99_payload := JSON.stringify({
		"format": 99,
		"kind": "living",
		"title": "Futuro",
		"waiting": false,
		"state": world.snapshot(),
	})
	var v99_envelope := JSON.stringify({"payload": v99_payload, "digest": v99_payload.sha256_text()})
	var f_v99 := FileAccess.open(legacy_dir.path_join("generation-99.json"), FileAccess.WRITE)
	f_v99.store_string(v99_envelope)
	f_v99.close()
	var fallback := mig_archive.load_world(wid)
	_check(not fallback.is_empty() and fallback.title == "Legado v1",
		"Q17: Future format>FORMAT_VERSION rejects safely and preserves older valid generation")


func _test_foundation() -> void:
	var scene := Main.instantiate()
	scene._archive = Archive.new(_archive_path.path_join("scene"))
	scene._draft_store = DraftStore.new(_archive_path.path_join("editor"))
	scene._codex = Codex.new(_archive_path.path_join("scene_codex.json"))
	root.add_child(scene)
	var controls := scene.get_node("HUD/FoundationHUD")
	_check(scene.clock.is_paused, "Foundation scene opens paused")
	controls.step_requested.emit()
	_check(scene.clock.day_of_year() == 2, "HUD step reaches the shared clock")
	controls.pause_requested.emit()
	_check(not scene.clock.is_paused, "HUD continuation reaches the shared clock")
	scene.notification(Node.NOTIFICATION_APPLICATION_PAUSED)
	_check(scene.clock.is_paused, "Application suspension pauses the clock")
	controls.speed_requested.emit()
	_check(scene.clock.speed == 2, "HUD cycles the speed")

	for locale: String in ["pt_BR", "en"]:
		TranslationServer.set_locale(locale)
		controls.refresh(2, 1, 0, true, 2)
		var expected := "Dia 2 · Ano 1" if locale == "pt_BR" else "Day 2 · Year 1"
		_check(controls._time.text == expected, "Date is translated to %s" % locale)
		_check(controls._step.text == ("+1 dia" if locale == "pt_BR" else "+1 day"),
			"Day control is translated to %s" % locale)

	for dimensions: Vector2i in [Vector2i(320, 568), Vector2i(568, 320)]:
		root.size = dimensions
		await process_frame
		await process_frame
		var viewport := root.get_visible_rect()
		for target: Control in [controls._open_library, controls._language, controls._new_world_btn,
				controls._stories_home_btn, controls._play, controls._speed, controls._step,
				controls._lia, controls._zoom_in, controls._zoom_out, controls._atlas]:
			_check(viewport.encloses(target.get_global_rect()) and target.size.x >= 48 and target.size.y >= 48,
				"Control fits and remains tappable at %s" % dimensions)
	await _test_valley(scene.get_node("RiverStudy"), controls)
	_test_playable_flood(scene, controls)
	controls.library_requested.emit()
	controls.library.editor_requested.emit()
	_check(controls.editor.visible and not controls.library.visible, "The valley editor opens from the library")
	controls.editor._seed.text = "9"
	controls.editor._regenerate.pressed.emit()
	controls.editor._preview.cell_selected.emit(Vector2i(10, 10))
	controls.editor._category_buttons[1].pressed.emit()
	controls.editor._apply.pressed.emit()
	_check(controls.editor.draft.terrain.seed_value == 9 and
		controls.editor.draft.terrain.tile_at(Vector2i(10, 10)) == Terrain.Tile.WOODLAND,
		"Seed input and terrain tool work through the editor")
	controls.editor.explore_requested.emit(controls.editor.draft)
	_check(scene._viewing_draft and scene.valley._generated != null and not controls.editor.visible
		and not scene.valley.lia.visible and not controls._clock_actions.visible,
		"The draft renders as a separate 3D valley")
	controls.editor_preview_closed.emit()
	_check(not scene._viewing_draft and controls.editor.visible and scene.valley.lia.visible and
		controls.editor.draft.terrain.tile_at(Vector2i(10, 10)) == Terrain.Tile.WOODLAND,
		"Returning from 3D retains the edited draft")
	var founding: Draft = controls.editor.draft
	var site := Draft.NO_CELL
	for y in range(Terrain.SIZE):
		if site != Draft.NO_CELL:
			break
		for x in range(Terrain.SIZE):
			if founding.can_found(Vector2i(x, y)):
				site = Vector2i(x, y)
				break
	controls.editor._category_buttons[2].pressed.emit()
	controls.editor._preview.cell_selected.emit(site)
	_check(controls.editor._radius.disabled and controls.editor._preview._brush.size() == 9,
		"The town tool previews all nine founding plots")
	controls.editor._apply.pressed.emit()
	_check(founding.settlement == site and controls.editor._family.visible,
		"A successful founding action exposes the family editor")
	controls.editor.family_requested.emit()
	_check(controls.family_editor.visible, "The family editor opens after marking a valid site")
	controls.family_editor._randomize.pressed.emit()
	_check(controls.family_editor._members.size() == 4 and int(controls.family_editor._members[0].partner) == 2,
		"Family editor randomize creates valid mutual partnership and siblings")
	controls.family_editor._save.pressed.emit()
	_check(controls.editor.visible and not controls.family_editor.visible and
		founding.founding_household.size() == 4,
		"Saving the randomized family updates the editor and the persisted draft")
	controls.editor.explore_requested.emit(founding)
	var founder: Node3D = scene.valley._generated.get_child(scene.valley._generated.get_child_count() - 1)
	_check(not str(founder.profile.name).is_empty(), "The created residents are represented in the 3D valley")
	controls.editor_preview_closed.emit()
	controls.editor.launch_requested.emit(founding)
	_check(scene.living != null and controls.pill_dock.visible and scene._world_id > 0,
		"Launching a drafted valley starts a saved LivingWorld with PillDock")
	var original_id: int = scene._world_id
	controls.pill_dock._select_tab(controls.pill_dock.Tab.POWERS)
	_check(controls.pill_dock._sheet.visible and controls.pill_dock.is_paint_active() and controls.pill_dock._tool_banner.visible,
		"PillDock powers drawer opens and activates paint mode with active tool banner")
	scene.valley.living_cell_tapped.emit(site)
	_check(scene.living.events.size() >= 2, "Tapping 3D ground casts active PillDock power into LivingWorld")
	controls.pill_dock._select_tab(controls.pill_dock.Tab.BUILD)
	_check(controls.pill_dock._tool_banner.visible, "PillDock build tab shows active build instruction banner")
	scene.valley.living_cell_tapped.emit(site + Vector2i(2, 0))
	_check(scene.living.economy.build_queue.size() == 1, "Tapping 3D ground in Build tab queues structure")
	controls.pill_dock._select_tab(controls.pill_dock.Tab.GOV)
	controls.pill_dock._craft_plus.pressed.emit()
	_check(scene.living.gov.craft_tax_rate == 15, "Tax button updates LivingWorld craft tax rate")
	controls._lens.pressed.emit()
	_check(scene.valley._generated.active_lens == 1, "Lens button switches 3D map data lens")
	controls.pill_dock.branch_requested.emit()
	_check(scene._world_id > original_id and scene._archive.entries().size() >= 2,
		"Q11: Branching creates an independent future without overwriting origin")
	controls.pill_dock._select_tab(controls.pill_dock.Tab.MORE)
	controls.pill_dock._select_more(3)
	controls.pill_dock._compare_btn.pressed.emit()
	_check(controls.comparator.visible and controls.comparator._picker.item_count >= 1,
		"M9: BranchComparator lists saved future branch for A/B comparison")
	controls.comparator._close.pressed.emit()
	_check(not controls.comparator.visible, "BranchComparator closes cleanly")
	controls.pill_dock._theme_btn.pressed.emit()
	_check(UIStyle.DARK_MODE and UIStyle.BG == Color("#102328"), "Q16: Dark theme switches to DESIGN.md dark tokens")
	controls.pill_dock._atmo_btn.pressed.emit()
	_check(scene.valley.evening_lanterns and scene.valley._generated.evening_lanterns,
		"M9.2: Evening lanterns atmosphere syncs light and 3D emissive lanterns")
	controls.pill_dock._theme_btn.pressed.emit()
	controls.pill_dock._atmo_btn.pressed.emit()
	_check(not UIStyle.DARK_MODE and not scene.valley.evening_lanterns,
		"Preferences restore morning light theme")
	_check(not controls.pill_dock._craft_slider.accessibility_name.is_empty() and
		not controls.pill_dock._dock_buttons[1].accessibility_name.is_empty(),
		"Q16: Interactive dock and sliders expose semantic accessibility labels")
	controls.pill_dock._stories_btn.pressed.emit()
	_check(controls.story_picker.visible, "M9: StoryPicker opens from More -> Options")
	for dimensions: Vector2i in [Vector2i(320, 568), Vector2i(568, 320)]:
		root.size = dimensions
		await process_frame
		await process_frame
		_check(root.get_visible_rect().encloses(controls.story_picker._close.get_global_rect()),
			"StoryPicker header closes cleanly within %s" % dimensions)
	controls.story_picker.close_requested.emit()
	controls.pill_dock._sound_btn.pressed.emit()
	_check(not scene._sound_enabled and not scene._sound.enabled, "M9.2: Sound toggle updates SoundScape")
	controls.pill_dock._sound_btn.pressed.emit()
	for _s in range(3):
		controls.pill_dock._text_scale_btn.pressed.emit()
	_check(is_equal_approx(UIStyle.TEXT_SCALE, 2.0), "Q16: Text scale cycles up to 200%")
	root.size = Vector2i(320, 568)
	await process_frame
	await process_frame
	_check(root.get_visible_rect().encloses(controls.pill_dock._dock_panel.get_global_rect()),
		"Q16: PillDock fits at 320x568 with 200% text scale")
	controls.pill_dock._text_scale_btn.pressed.emit()
	_check(is_equal_approx(UIStyle.TEXT_SCALE, 1.0), "Text scale cycles cleanly back to 100%")
	scene.valley.living_resident_tapped.emit(scene.living.residents[0])
	controls.pill_dock._person_dynasty.pressed.emit()
	_check(controls.dynasty_tree.visible and root.get_visible_rect().encloses(controls.dynasty_tree._close.get_global_rect()),
		"M9.1: DynastyTree opens from PersonCard and fits portrait viewport")
	controls.dynasty_tree.close_requested.emit()
	controls.pill_dock._select_tab(controls.pill_dock.Tab.GOV)
	controls.pill_dock._select_gov_sub(1)
	var before_law: int = scene.living.gov.law_option(0)
	controls.pill_dock._law_buttons[0].pressed.emit()
	_check(scene.living.gov.law_option(0) == (before_law + 1) % 3,
		"Gov Laws tab updates municipal law option cleanly")
	controls.pill_dock._select_gov_sub(2)
	controls.pill_dock._dip_city_btn.pressed.emit()
	controls.pill_dock._dip_route_btn.pressed.emit()
	controls.pill_dock._dip_ally_btn.pressed.emit()
	_check(scene.living.diplomacy.cities.size() == 1 and scene.living.diplomacy.trade_routes.size() == 1 and
		bool(scene.living.diplomacy.cities[0].alliance),
		"Gov Diplomacy tab founds neighbor, opens trade route, and seals alliance")
	_check(controls._living_vitals.visible and not controls._living_vitals.text.is_empty(),
		"Living HUD top telemetry strip displays city vitals and goal")
	controls.pill_dock._select_tab(controls.pill_dock.Tab.MAP)
	scene.valley.living_resident_tapped.emit(scene.living.residents[0])
	_check(controls.pill_dock._person_card.visible, "Tapping a living resident opens the PillDock action card")
	controls.pill_dock.resident_inspire_requested.emit(int(scene.living.residents[0].id))
	_check(int(scene.living.residents[0].craft_xp) >= 45, "PillDock inspire button updates resident in 3D world")
	for dimensions: Vector2i in [Vector2i(320, 568), Vector2i(568, 320)]:
		root.size = dimensions
		await process_frame
		await process_frame
		var viewport := root.get_visible_rect()
		for btn: Button in controls.pill_dock._dock_buttons:
			_check(viewport.encloses(btn.get_global_rect()) and btn.size.x >= 48 and btn.size.y >= 48,
				"PillDock button fits at %s" % dimensions)
		for btn: Button in [controls._open_library, controls._language, controls._exit_living,
				controls._living_play, controls._living_speed, controls._living_step, controls._lens]:
			_check(viewport.encloses(btn.get_global_rect()) and btn.size.x >= 48 and btn.size.y >= 48,
				"Living top control fits at %s" % dimensions)
		_check(controls._title_card.get_global_rect().end.y <= viewport.size.y * 0.25,
			"Living title card remains compact at %s" % dimensions)
	controls.living_exit_requested.emit()
	_check(scene.living == null and not controls.pill_dock.visible, "Exiting LivingWorld restores base valley")
	controls.library_requested.emit()
	controls.library.editor_requested.emit()
	controls.editor.close_requested.emit()
	_check(not controls.editor.visible and controls.library.visible, "Closing the editor returns to the library")
	scene.queue_free()


func _test_playable_flood(scene: Node, controls: Control) -> void:
	controls.flood_requested.emit()
	_check(scene.flood != null and scene.clock.is_paused and controls._flood_choices.visible,
		"The scenario waits for a policy decision")
	controls.step_requested.emit()
	_check(scene.clock.completed_turns == 0, "Day stepping cannot bypass the decision")
	controls.flood_policy_requested.emit(Flood.Policy.CLOSED)
	for day_number in range(6):
		controls.step_requested.emit()
	_check(scene.flood_review and scene.clock.is_paused and scene.flood.total_missing == 12 and controls._replay.visible,
		"Keeping the reserve closed reaches the expected summary")
	var retained_id: int = scene._world_id
	controls.flood_replay_requested.emit()
	controls.flood_policy_requested.emit(Flood.Policy.OPEN)
	for day_number in range(6):
		controls.step_requested.emit()
	_check(scene.flood_review and scene.flood.total_missing == 0 and scene.flood.reserve_stock == 12,
		"Replay starts fresh and shows the open-reserve outcome")
	controls.library_requested.emit()
	_check(controls.library.visible and controls.library._list.item_count == 2,
		"Library lists both flood outcomes")
	controls.library.load_requested.emit(retained_id)
	_check(not controls.library.visible and scene.flood.total_missing == 12 and scene.clock.is_paused,
		"Reopening a saved outcome restores the correct branch")
	controls.flood_requested.emit()
	_check(scene.flood == null and not controls._flood_frame.visible and scene.clock.is_paused,
		"Leaving the scenario opens a paused valley again")


func _test_valley(valley: Node3D, controls: Control) -> void:
	var camera = valley.camera
	var lia = valley.lia
	_check(valley._residents.size() == 12, "All twelve authored villagers have a visible actor")
	controls.resident_requested.emit(5)
	_check(controls._person_title.text == "Caio Moura" and controls._person.household == 2,
		"Villager records link to the correct household")
	controls.follow_requested.emit()
	_check(camera.follows == valley._residents[5], "Any inspected villager can be followed")
	controls.close_inspection_requested.emit()
	controls.atlas_requested.emit()
	var screen_point: Vector2 = camera.unproject_position(lia.global_position + Vector3.UP * 0.85)
	camera.touch(0, screen_point, true)
	camera.touch(0, screen_point, false)
	_check(controls._inspection.visible, "Touching Lia selects her")
	controls.follow_requested.emit()
	_check(camera.follows == lia and controls._view_scale == 3, "Follow binds the camera to Lia")
	var earlier: Vector3 = camera.focus
	controls.step_requested.emit()
	await process_frame
	await process_frame
	_check(camera.focus.is_equal_approx(lia.global_position) and earlier.distance_to(camera.focus) > 0.2,
		"Camera tracks the same actor along her route")

	root.size = Vector2i(320, 568)
	await process_frame
	await process_frame
	_check(camera.follows == lia and controls._inspection.visible, "Resize preserves selection and tracking")
	for target: Control in [controls._follow, controls._close_inspection]:
		_check(root.get_visible_rect().encloses(target.get_global_rect()) and target.size.y >= 48,
			"Inspection actions fit with phone-sized controls")
	controls.atlas_requested.emit()
	_check(camera.follows == null and controls._view_scale == 0 and camera.focus == Vector3.ZERO,
		"Atlas restores the full valley")
	controls.close_inspection_requested.emit()
	_check(not controls._inspection.visible, "Closing inspection clears it")

	var midpoint := root.get_visible_rect().get_center()
	var anchor: Vector3 = camera.ground_at(midpoint)
	camera.touch(0, midpoint + Vector2(-30, 0), true)
	camera.touch(1, midpoint + Vector2(30, 0), true)
	camera.drag_touch(0, midpoint + Vector2(-60, 0))
	camera.drag_touch(1, midpoint + Vector2(60, 0))
	camera.touch(0, midpoint + Vector2(-60, 0), false)
	camera.touch(1, midpoint + Vector2(60, 0), false)
	_check(camera.ground_at(midpoint).distance_to(anchor) < 0.01 and controls._view_scale > 0,
		"Pinching zooms around the same point on the ground")
	_check(not controls._inspection.visible, "Lifting two fingers never selects an entity")
	camera.touch(0, midpoint, true)
	camera.resize_view()
	camera.touch(0, midpoint, false)
	_check(not controls._inspection.visible, "Resizing halfway through a gesture cancels it")


func _check(condition: bool, message: String) -> void:
	_checks += 1
	if not condition:
		_failures += 1
		printerr("FAIL: ", message)
