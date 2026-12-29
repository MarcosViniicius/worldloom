extends RefCounted

const Flood = preload("res://sim/world/first_flood.gd")
const Living = preload("res://sim/world/living_world.gd")

const DIRECTORY := "user://flood_worlds"
const FILE_PREFIX := "generation-"
const FILE_SUFFIX := ".json"
const TRASH_FILE := "trashed.json"
const FORMAT_VERSION := 2
const MAX_BYTES := 256 * 1024
const KEEP_GENERATIONS := 3

var _base_path: String
var simulate_write_error := false


func _init(base_path: String = DIRECTORY) -> void:
	_base_path = base_path


func create_world() -> int:
	var root := ProjectSettings.globalize_path(_base_path)
	var prepared := DirAccess.make_dir_recursive_absolute(root)
	if prepared != OK:
		return 0
	var next_id := 1
	for folder in DirAccess.get_directories_at(root):
		if folder.is_valid_int():
			next_id = maxi(next_id, folder.to_int() + 1)
	return next_id if DirAccess.make_dir_absolute(_world_directory(next_id)) == OK else 0


func save_world(id: int, title: String, flood: Flood, waiting: bool) -> Error:
	var snapshot := flood.snapshot()
	if waiting != snapshot.commands.is_empty():
		return ERR_INVALID_PARAMETER
	return _write_generation(id, title, "flood", waiting, snapshot)


func save_living(id: int, title: String, living: Living) -> Error:
	if living == null:
		return ERR_INVALID_PARAMETER
	return _write_generation(id, title, "living", false, living.snapshot())


func _write_generation(id: int, title: String, kind: String, waiting: bool, snapshot: Dictionary) -> Error:
	var directory := _world_directory(id)
	if directory.is_empty() or not DirAccess.dir_exists_absolute(directory):
		return ERR_DOES_NOT_EXIST
	if not _valid_title(title):
		return ERR_INVALID_PARAMETER
	if simulate_write_error:
		return ERR_FILE_CANT_WRITE
	var generations := _generations(directory)
	var generation := 1 if generations.is_empty() else generations[0] + 1
	var data := JSON.stringify({
		"format": FORMAT_VERSION,
		"kind": kind,
		"title": title,
		"waiting": waiting,
		"state": snapshot,
	})
	var record := JSON.stringify({"payload": data, "digest": data.sha256_text()})
	if record.to_utf8_buffer().size() > MAX_BYTES:
		return ERR_OUT_OF_MEMORY

	var destination := directory.path_join(_filename(generation))
	var temporary := destination + ".partial"
	var file := FileAccess.open(temporary, FileAccess.WRITE)
	if file == null:
		return FileAccess.get_open_error()
	var stored := file.store_string(record)
	file.flush()
	file.close()
	if not stored or _decode(temporary).is_empty():
		return ERR_FILE_CANT_WRITE

	var rename_error := DirAccess.rename_absolute(temporary, destination)
	if rename_error != OK:
		return rename_error

	var valid_count := 1
	for old in generations:
		var old_file := directory.path_join(_filename(old))
		if _decode(old_file).is_empty():
			continue
		valid_count += 1
		if valid_count > KEEP_GENERATIONS:
			DirAccess.remove_absolute(old_file)
	return OK


func load_world(id: int) -> Dictionary:
	var directory := _world_directory(id)
	if directory.is_empty():
		return {}
	var candidates := _generations(directory)
	for index in range(candidates.size()):
		var record := _decode(directory.path_join(_filename(candidates[index])))
		if not record.is_empty():
			record["id"] = id
			record["generation"] = candidates[index]
			record["recovered"] = index > 0
			record["trashed"] = FileAccess.file_exists(directory.path_join(TRASH_FILE))
			return record
	return {}


func duplicate_world(source_id: int, title: String) -> int:
	var source := load_world(source_id)
	if source.is_empty() or not _valid_title(title):
		return 0
	var destination_id := create_world()
	if destination_id == 0:
		return 0
	var err := (save_living(destination_id, title, source.living) if source.kind == "living"
		else save_world(destination_id, title, source.flood, source.waiting))
	if err != OK:
		return 0
	return destination_id


func trash_world(id: int) -> Error:
	var directory := _world_directory(id)
	if directory.is_empty() or not DirAccess.dir_exists_absolute(directory):
		return ERR_DOES_NOT_EXIST
	var marker := directory.path_join(TRASH_FILE)
	var file := FileAccess.open(marker, FileAccess.WRITE)
	if file == null:
		return FileAccess.get_open_error()
	file.store_string(JSON.stringify({"trashed_at": int(Time.get_unix_time_from_system())}))
	file.flush()
	file.close()
	return OK


func restore_world(id: int) -> Error:
	var directory := _world_directory(id)
	if directory.is_empty() or not DirAccess.dir_exists_absolute(directory):
		return ERR_DOES_NOT_EXIST
	var marker := directory.path_join(TRASH_FILE)
	if not FileAccess.file_exists(marker):
		return ERR_DOES_NOT_EXIST
	return DirAccess.remove_absolute(marker)


func purge_world(id: int) -> Error:
	var directory := _world_directory(id)
	if directory.is_empty() or not DirAccess.dir_exists_absolute(directory):
		return ERR_DOES_NOT_EXIST
	for file in DirAccess.get_files_at(directory):
		DirAccess.remove_absolute(directory.path_join(file))
	return DirAccess.remove_absolute(directory)


func entries(include_trashed := false) -> Array[Dictionary]:
	var found: Array[Dictionary] = []
	var root := ProjectSettings.globalize_path(_base_path)
	if not DirAccess.dir_exists_absolute(root):
		return found
	for folder in DirAccess.get_directories_at(root):
		if not folder.is_valid_int() or str(folder.to_int()) != folder or folder.to_int() <= 0:
			continue
		var record := load_world(folder.to_int())
		if not record.is_empty() and bool(record.trashed) == include_trashed:
			found.append(record)
	found.sort_custom(func(a: Dictionary, b: Dictionary) -> bool: return int(a.id) > int(b.id))
	return found


func trashed_entries() -> Array[Dictionary]:
	return entries(true)


func export_world_json(id: int) -> String:
	var directory := _world_directory(id)
	if directory.is_empty():
		return ""
	for candidate in _generations(directory):
		var path := directory.path_join(_filename(candidate))
		if _decode(path).is_empty():
			continue
		var file := FileAccess.open(path, FileAccess.READ)
		if file == null:
			continue
		var raw := file.get_as_text()
		file.close()
		return raw
	return ""


func import_world_json(raw_json: String) -> int:
	if raw_json.is_empty() or raw_json.to_utf8_buffer().size() > MAX_BYTES:
		return 0
	var decoded := _decode_string(raw_json)
	if decoded.is_empty():
		return 0
	var new_id := create_world()
	if new_id == 0:
		return 0
	var err := (save_living(new_id, str(decoded.title), decoded.living) if decoded.kind == "living"
		else save_world(new_id, str(decoded.title), decoded.flood, bool(decoded.waiting)))
	if err != OK:
		purge_world(new_id)
		return 0
	return new_id


func _decode(path: String) -> Dictionary:
	var file := FileAccess.open(path, FileAccess.READ)
	if file == null or file.get_length() == 0 or file.get_length() > MAX_BYTES:
		return {}
	var raw := file.get_as_text()
	file.close()
	return _decode_string(raw)


func _decode_string(raw: String) -> Dictionary:
	var envelope: Variant = _parse(raw)
	if not envelope is Dictionary or not envelope.get("payload") is String:
		return {}
	var payload: String = envelope.payload
	if payload.sha256_text() != envelope.get("digest"):
		return {}
	var data: Variant = _parse(payload)
	if not data is Dictionary or not data.get("waiting") is bool:
		return {}
	var fmt := int(data.get("format", 0))
	if fmt < 1 or fmt > FORMAT_VERSION:
		return {}
	if not data.get("title") is String or not _valid_title(data.title):
		return {}
	var kind := str(data.get("kind", "flood"))
	var migrated := fmt < FORMAT_VERSION
	if kind == "living":
		var living := Living.restore(data.get("state"))
		if living == null:
			return {}
		return {"kind": "living", "title": data.title, "waiting": false, "flood": null, "living": living, "migrated": migrated}
	var world := Flood.restore(data.get("state"))
	if world == null or data.waiting != world.snapshot().commands.is_empty():
		return {}
	return {"kind": "flood", "title": data.title, "waiting": data.waiting, "flood": world, "living": null, "migrated": migrated}


func _parse(input: String) -> Variant:
	var json := JSON.new()
	return json.data if json.parse(input) == OK else null


func _valid_title(title: String) -> bool:
	return not title.strip_edges().is_empty() and title.length() <= 48 and not "\n" in title and not "\r" in title


func _world_directory(id: int) -> String:
	if id <= 0:
		return ""
	return ProjectSettings.globalize_path(_base_path.path_join(str(id)))


func _filename(generation: int) -> String:
	return "%s%d%s" % [FILE_PREFIX, generation, FILE_SUFFIX]


func _generations(directory: String) -> Array[int]:
	var found: Array[int] = []
	if not DirAccess.dir_exists_absolute(directory):
		return found
	for entry in DirAccess.get_files_at(directory):
		if not entry.begins_with(FILE_PREFIX) or not entry.ends_with(FILE_SUFFIX):
			continue
		var number := entry.trim_prefix(FILE_PREFIX).trim_suffix(FILE_SUFFIX)
		if number.is_valid_int() and number.to_int() > 0 and str(number.to_int()) == number:
			found.append(number.to_int())
	found.sort()
	found.reverse()
	return found
