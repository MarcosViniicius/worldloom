extends RefCounted

const Draft = preload("res://sim/world/valley_draft.gd")
const MAX_BYTES := 24 * 1024

var _directory: String
var _latest_generation := 0


func _init(directory: String = "user://valley_draft") -> void:
	_directory = ProjectSettings.globalize_path(directory)


func load_latest() -> Draft:
	var best: Draft = null
	_latest_generation = 0
	for slot in range(2):
		var record := _read(_path(slot))
		if not record.is_empty() and int(record.generation) > _latest_generation:
			_latest_generation = int(record.generation)
			best = record.draft
	return best


func save(draft: Draft) -> Error:
	var result := DirAccess.make_dir_recursive_absolute(_directory)
	if result != OK:
		return result
	var generation := _latest_generation + 1
	var path := _path(generation % 2)
	var temporary := path + ".partial"
	var payload := JSON.stringify({"generation": generation, "draft": draft.snapshot()})
	var file := FileAccess.open(temporary, FileAccess.WRITE)
	if file == null:
		return FileAccess.get_open_error()
	var written := file.store_string(JSON.stringify({"payload": payload, "digest": payload.sha256_text()}))
	file.flush()
	file.close()
	if not written or _read(temporary).is_empty():
		return ERR_FILE_CANT_WRITE
	if FileAccess.file_exists(path):
		result = DirAccess.remove_absolute(path)
		if result != OK:
			return result
	result = DirAccess.rename_absolute(temporary, path)
	if result == OK:
		_latest_generation = generation
	return result


func _path(slot: int) -> String:
	return _directory.path_join("slot-%d.json" % slot)


func _read(path: String) -> Dictionary:
	var file := FileAccess.open(path, FileAccess.READ)
	if file == null or file.get_length() > MAX_BYTES:
		return {}
	var json := JSON.new()
	var decoded := json.parse(file.get_as_text())
	file.close()
	if decoded != OK or not json.data is Dictionary or not json.data.get("payload") is String:
		return {}
	var payload: String = json.data.payload
	if payload.sha256_text() != json.data.get("digest") or json.parse(payload) != OK:
		return {}
	var data: Variant = json.data
	if not data is Dictionary or not data.get("generation") is float:
		return {}
	var number: float = data.generation
	if number < 1 or number > 2147483647 or number != floorf(number):
		return {}
	var draft := Draft.restore(data.get("draft"))
	return {"generation": int(number), "draft": draft} if draft != null else {}
