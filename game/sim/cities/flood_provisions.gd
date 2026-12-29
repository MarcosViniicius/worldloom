extends RefCounted

# A complete distribution report for one day. All values count whole portions.
static func distribute(day: int, needs: PackedInt32Array, free_stock: int,
		reserve_stock: int, can_release: bool) -> Dictionary:
	var total_need := 0
	for household_need in needs:
		total_need += household_need
	var reserve_budget := mini(reserve_stock, maxi(0, total_need - free_stock)) if can_release else 0
	var regular := PackedInt32Array()
	var emergency := PackedInt32Array()
	regular.resize(needs.size())
	emergency.resize(needs.size())
	var remaining := needs.duplicate()
	var first := posmod(day - 1, needs.size()) if not needs.is_empty() else 0
	var supply := free_stock
	var released := 0
	while supply > 0 or released < reserve_budget:
		var allocated := false
		for offset in range(needs.size()):
			var index := (first + offset) % needs.size()
			if remaining[index] == 0:
				continue
			if supply > 0:
				supply -= 1
				regular[index] += 1
			elif released < reserve_budget:
				released += 1
				emergency[index] += 1
			else:
				break
			remaining[index] -= 1
			allocated = true
		if not allocated:
			break

	var missing := 0
	for household_need in remaining:
		missing += household_need
	return {
		"demand": total_need,
		"delivered": total_need - missing,
		"missing": missing,
		"free_stock": supply,
		"reserve_stock": reserve_stock - released,
		"released": released,
		"regular_by_household": Array(regular),
		"reserve_by_household": Array(emergency),
		"missing_by_household": Array(remaining),
	}
