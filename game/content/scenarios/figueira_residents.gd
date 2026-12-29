extends RefCounted

# Stable local IDs match the First Flood scenario.
const ROSTER := [
	{"id": 1, "name": "Lia Moura", "age": 32, "household": 1, "role": "person.role"},
	{"id": 2, "name": "Nara Luz", "age": 34, "household": 1, "role": "resident.grower"},
	{"id": 3, "name": "Ivo Luz", "age": 8, "household": 1, "role": "resident.student"},
	{"id": 4, "name": "Dália Moura", "age": 63, "household": 1, "role": "resident.retired"},
	{"id": 5, "name": "Caio Moura", "age": 29, "household": 2, "role": "resident.grower"},
	{"id": 6, "name": "Bia Reis", "age": 30, "household": 2, "role": "resident.caregiver"},
	{"id": 7, "name": "Rui Reis", "age": 6, "household": 2, "role": "resident.student"},
	{"id": 8, "name": "Tom Reis", "age": 3, "household": 2, "role": "resident.child"},
	{"id": 9, "name": "Eva Vale", "age": 45, "household": 3, "role": "resident.granary"},
	{"id": 10, "name": "Sol Vale", "age": 19, "household": 3, "role": "resident.craft"},
	{"id": 11, "name": "Noa Vale", "age": 13, "household": 3, "role": "resident.apprentice"},
	{"id": 12, "name": "Gil Vale", "age": 70, "household": 3, "role": "resident.retired"},
]

const HOME_KEYS := ["resident.home_amendoeira", "resident.home_forno", "resident.home_junco"]


static func food_needs() -> PackedInt32Array:
	var counts := PackedInt32Array([0, 0, 0])
	for profile in ROSTER:
		counts[int(profile.household) - 1] += 1
	return counts
