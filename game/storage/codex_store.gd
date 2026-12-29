class_name CodexStore
extends RefCounted

const PATH := "user://codex.json"
const FORMAT_VERSION := 1

var _path: String
var data: Dictionary = {
	"format": FORMAT_VERSION,
	"biomes": [],
	"eras": [1],
	"powers": [],
	"structures": [],
	"formats": [0],
}


func _init(file_path: String = PATH) -> void:
	_path = ProjectSettings.globalize_path(file_path)
	load_codex()


func load_codex() -> void:
	var file := FileAccess.open(_path, FileAccess.READ)
	if file == null:
		return
	var json := JSON.new()
	if json.parse(file.get_as_text()) != OK:
		file.close()
		return
	file.close()
	var raw: Variant = json.data
	if not raw is Dictionary or raw.get("format") != FORMAT_VERSION:
		return
	for key: String in ["biomes", "eras", "powers", "structures", "formats"]:
		if raw.get(key) is Array:
			var arr: Array = []
			for item: Variant in raw[key]:
				arr.append(int(item) if item is float else item)
			data[key] = arr


func unlock(category: String, item: Variant) -> bool:
	if not data.has(category):
		return false
	var list: Array = data[category]
	if item in list:
		return false
	list.append(item)
	save_codex()
	return true


func save_codex() -> Error:
	var dir := _path.get_base_dir()
	if not dir.is_empty():
		DirAccess.make_dir_recursive_absolute(dir)
	var temp := _path + ".partial"
	var file := FileAccess.open(temp, FileAccess.WRITE)
	if file == null:
		return FileAccess.get_open_error()
	file.store_string(JSON.stringify(data))
	file.flush()
	file.close()
	if FileAccess.file_exists(_path):
		DirAccess.remove_absolute(_path)
	return DirAccess.rename_absolute(temp, _path)


func summary() -> Dictionary:
	return {
		"biomes": (data.biomes as Array).size(),
		"eras": (data.eras as Array).size(),
		"powers": (data.powers as Array).size(),
		"structures": (data.structures as Array).size(),
		"formats": (data.formats as Array).size(),
	}
