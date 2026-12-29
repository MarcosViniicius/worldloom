class_name CityGovernment
extends RefCounted

const FORMAT_VERSION := 1

enum AudienceKind { DOCK_TARIFF, TAX_PETITION, ORCHARD_DISPUTE }
enum Regime { ASSEMBLY, COUNCIL, DYNASTY, DIRECT }
enum Law { GRANARY, FOOD_PRIORITY, WORKDAY, HOUSING, PLAZA_NIGHT, SCHOOL_ACCESS, MIGRATION, FOREST, SUCCESSION, TRADE, GUARD }

const LAW_COUNT := 11

var regime := Regime.DIRECT
var laws: Array[int] = [0, 0, 1, 0, 0, 0, 0, 0, 0, 0, 0]
var council_ids: Array[int] = []
var last_election_day := 0
var craft_tax_rate := 10
var market_tariff_rate := 5
var property_tax := 1
var exempt_vocation := 0
var budget_food_subsidy := 20
var budget_works := 30
var budget_health_edu := 20
var trust := 75
var protest_days := 0
var emigration_count := 0
var tariff_waiver_days := 0
var pending_audience: Dictionary = {}
var next_audience_id := 1


func combined_tax_load() -> int:
	return craft_tax_rate + (0 if tariff_waiver_days > 0 else market_tariff_rate)


func preview_tax_impact(craft_rate: int, tariff_rate: int, prop_tax: int, worker_count: int, taxed_house_count: int) -> Dictionary:
	var clamped_craft := clampi(craft_rate, 0, 40)
	var clamped_tariff := clampi(tariff_rate, 0, 30)
	var clamped_prop := clampi(prop_tax, 0, 5)
	@warning_ignore("integer_division")
	var daily_craft := worker_count * ((10 * clamped_craft) / 100)
	@warning_ignore("integer_division")
	var daily_market := maxi(0, worker_count / 2) * ((4 * clamped_tariff) / 100)
	var seasonal_revenue := (daily_craft + daily_market) * 15 + taxed_house_count * clamped_prop
	var load := clamped_craft + clamped_tariff
	var trust_delta := 0
	if load <= 5:
		trust_delta = 3
	elif load <= 15:
		trust_delta = 1
	elif load <= 25:
		trust_delta = -4
	elif load < 35:
		trust_delta = -10
	else:
		trust_delta = -16
	return {
		"seasonal_revenue": seasonal_revenue,
		"trust_delta": trust_delta,
		"protest_risk": load >= 35,
	}


func set_tax_rates(craft_rate: int, tariff_rate: int, prop_tax: int, exempt: int) -> bool:
	if craft_rate < 0 or craft_rate > 40 or craft_rate % 5 != 0:
		return false
	if tariff_rate < 0 or tariff_rate > 30 or tariff_rate % 5 != 0:
		return false
	if prop_tax < 0 or prop_tax > 5:
		return false
	if exempt < 0 or exempt > 3:
		return false
	craft_tax_rate = craft_rate
	market_tariff_rate = tariff_rate
	property_tax = prop_tax
	exempt_vocation = exempt
	return true


func maybe_spawn_audience(day_number: int, era: int, has_market: bool) -> Dictionary:
	if not pending_audience.is_empty():
		return {}
	if combined_tax_load() >= 30 and day_number >= 3:
		pending_audience = {
			"id": next_audience_id,
			"kind": AudienceKind.TAX_PETITION,
			"faction_key": "audience.faction_households",
			"prompt_key": "audience.tax_petition",
			"deadline_day": day_number + 3,
			"options": [
				{"id": 1, "label_key": "audience.opt_lower_tax"},
				{"id": 2, "label_key": "audience.opt_hold_tax"},
				{"id": 3, "label_key": "audience.opt_subsidize"},
			],
		}
		next_audience_id += 1
		return pending_audience
	if era >= 3 and has_market and day_number >= 5 and next_audience_id == 1:
		pending_audience = {
			"id": next_audience_id,
			"kind": AudienceKind.DOCK_TARIFF,
			"faction_key": "audience.faction_dock",
			"prompt_key": "audience.dock_tariff",
			"deadline_day": day_number + 3,
			"options": [
				{"id": 1, "label_key": "audience.opt_waive_tariff"},
				{"id": 2, "label_key": "audience.opt_compromise"},
				{"id": 3, "label_key": "audience.opt_decline"},
			],
		}
		next_audience_id += 1
		return pending_audience
	return {}


func set_regime(next_regime: int) -> bool:
	if next_regime < Regime.ASSEMBLY or next_regime > Regime.DIRECT:
		return false
	regime = next_regime
	return true


func set_law(law_id: int, option: int) -> bool:
	if law_id < 0 or law_id >= LAW_COUNT or option < 0 or option > 2:
		return false
	laws[law_id] = option
	return true


func law_option(law_id: int) -> int:
	if law_id < 0 or law_id >= laws.size():
		return 0
	return laws[law_id]


func run_election(residents: Array[Dictionary], current_day: int) -> Dictionary:
	var candidates: Array[Dictionary] = []
	for p in residents:
		if p.alive and int(p.age) >= 18:
			candidates.append(p)
	if candidates.size() < 2:
		return {"quorum": false, "voters": candidates.size(), "winners": [], "tied": false}
	var tally: Dictionary[int, int] = {}
	for c in candidates:
		tally[int(c.id)] = 0
	# Each eligible adult casts exactly one vote for the best-aligned candidate
	for voter in candidates:
		var best_id := 0
		var best_score := -999999
		for cand in candidates:
			var cid := int(cand.id)
			var score := int(cand.get("craft_xp", 0)) + int(cand.get("mood", 0))
			if int(cand.get("household_id", 0)) == int(voter.get("household_id", 0)):
				score += 20
			if score > best_score or (score == best_score and cid < best_id):
				best_score = score
				best_id = cid
		if best_id > 0:
			tally[best_id] += 1
	var ranked := candidates.duplicate()
	ranked.sort_custom(func(a: Dictionary, b: Dictionary) -> bool:
		var va := int(tally.get(int(a.id), 0))
		var vb := int(tally.get(int(b.id), 0))
		if va != vb:
			return va > vb
		return int(a.id) < int(b.id))
	var had_tie: bool = ranked.size() >= 2 and int(tally.get(int(ranked[0].id), 0)) == int(tally.get(int(ranked[1].id), 0))
	var winners: Array[int] = []
	for i in range(mini(3, ranked.size())):
		winners.append(int(ranked[i].id))
	council_ids = winners
	last_election_day = current_day
	return {"quorum": true, "voters": candidates.size(), "winners": winners, "tied": had_tie}


func snapshot() -> Dictionary:
	return {
		"format": FORMAT_VERSION,
		"regime": regime,
		"laws": laws.duplicate(),
		"council_ids": council_ids.duplicate(),
		"last_election_day": last_election_day,
		"craft_tax_rate": craft_tax_rate,
		"market_tariff_rate": market_tariff_rate,
		"property_tax": property_tax,
		"exempt_vocation": exempt_vocation,
		"budget_food_subsidy": budget_food_subsidy,
		"budget_works": budget_works,
		"budget_health_edu": budget_health_edu,
		"trust": trust,
		"protest_days": protest_days,
		"emigration_count": emigration_count,
		"tariff_waiver_days": tariff_waiver_days,
		"pending_audience": pending_audience.duplicate(true),
		"next_audience_id": next_audience_id,
	}


static func restore(data: Variant) -> CityGovernment:
	if not data is Dictionary or data.get("format") != FORMAT_VERSION:
		return null
	var gov := CityGovernment.new()
	gov.regime = clampi(int(data.get("regime", Regime.DIRECT)), Regime.ASSEMBLY, Regime.DIRECT)
	if data.get("laws") is Array and (data.laws as Array).size() == LAW_COUNT:
		for i in range(LAW_COUNT):
			gov.laws[i] = clampi(int(data.laws[i]), 0, 2)
	if data.get("council_ids") is Array:
		for cid: Variant in data.council_ids:
			gov.council_ids.append(int(cid))
	gov.last_election_day = maxi(0, int(data.get("last_election_day", 0)))
	gov.craft_tax_rate = clampi(int(data.get("craft_tax_rate", 10)), 0, 40)
	gov.market_tariff_rate = clampi(int(data.get("market_tariff_rate", 5)), 0, 30)
	gov.property_tax = clampi(int(data.get("property_tax", 1)), 0, 5)
	gov.exempt_vocation = clampi(int(data.get("exempt_vocation", 0)), 0, 3)
	gov.budget_food_subsidy = clampi(int(data.get("budget_food_subsidy", 20)), 0, 100)
	gov.budget_works = clampi(int(data.get("budget_works", 30)), 0, 100)
	gov.budget_health_edu = clampi(int(data.get("budget_health_edu", 20)), 0, 100)
	gov.trust = clampi(int(data.get("trust", 75)), 0, 100)
	gov.protest_days = maxi(0, int(data.get("protest_days", 0)))
	gov.emigration_count = maxi(0, int(data.get("emigration_count", 0)))
	gov.tariff_waiver_days = maxi(0, int(data.get("tariff_waiver_days", 0)))
	gov.next_audience_id = maxi(1, int(data.get("next_audience_id", 1)))
	if data.get("pending_audience") is Dictionary and not (data.pending_audience as Dictionary).is_empty():
		var aud := (data.pending_audience as Dictionary).duplicate(true)
		for k: String in ["id", "kind", "deadline_day"]:
			if aud.has(k):
				aud[k] = int(aud[k])
		if aud.get("options") is Array:
			var clean_opts: Array[Dictionary] = []
			for opt: Variant in aud.options:
				if opt is Dictionary:
					var o_copy := (opt as Dictionary).duplicate(true)
					if o_copy.has("id"):
						o_copy["id"] = int(o_copy["id"])
					clean_opts.append(o_copy)
			aud["options"] = clean_opts
		gov.pending_audience = aud
	return gov
