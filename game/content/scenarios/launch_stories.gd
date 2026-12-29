class_name LaunchStories
extends RefCounted

const Terrain = preload("res://sim/world/valley_terrain.gd")
const Draft = preload("res://sim/world/valley_draft.gd")
const Household = preload("res://sim/people/founding_household.gd")
const Living = preload("res://sim/world/living_world.gd")

const STORIES := [
	{"id": "first_flood", "kind": "flood", "title_key": "story.first_flood.title", "desc_key": "story.first_flood.desc"},
	{"id": "two_wells", "kind": "living", "title_key": "story.two_wells.title", "desc_key": "story.two_wells.desc"},
	{"id": "two_cities_bridge", "kind": "living", "title_key": "story.two_cities.title", "desc_key": "story.two_cities.desc"},
	{"id": "tariff_revolt", "kind": "living", "title_key": "story.tariff_revolt.title", "desc_key": "story.tariff_revolt.desc"},
	{"id": "copper_star", "kind": "living", "title_key": "story.copper_star.title", "desc_key": "story.copper_star.desc"},
]


static func catalog() -> Array[Dictionary]:
	var items: Array[Dictionary] = []
	for entry: Dictionary in STORIES:
		items.append(entry.duplicate())
	return items


static func _find_site(draft: Draft) -> Vector2i:
	for r in range(0, 24):
		for dy in range(-r, r + 1):
			for dx in range(-r, r + 1):
				var cell := Vector2i(32 + dx, 26 + dy)
				if draft.can_found(cell):
					return cell
	return Vector2i(32, 26)


static func _base_family() -> Array[Dictionary]:
	return [
		{"name": "Lia Moura", "age": 32, "pronoun": Household.Pronoun.SHE, "outfit": Household.Outfit.RIVER, "vocation": Household.Vocation.GROWER, "first_trait": Household.Trait.DEDICATED, "second_trait": Household.Trait.PRUDENT, "guardian": 0, "relationship": Household.Relationship.NONE, "partner": 2, "siblings": []},
		{"name": "Tomás Vale", "age": 34, "pronoun": Household.Pronoun.HE, "outfit": Household.Outfit.CLAY, "vocation": Household.Vocation.MAKER, "first_trait": Household.Trait.SUPPORTIVE, "second_trait": Household.Trait.PRUDENT, "guardian": 0, "relationship": Household.Relationship.NONE, "partner": 1, "siblings": []},
		{"name": "Rosa Alves", "age": 12, "pronoun": Household.Pronoun.SHE, "outfit": Household.Outfit.FERN, "vocation": Household.Vocation.NONE, "first_trait": Household.Trait.CURIOUS, "second_trait": Household.Trait.SOCIABLE, "guardian": 1, "relationship": Household.Relationship.BIRTH, "partner": 0, "siblings": [4]},
		{"name": "Beto Vale", "age": 8, "pronoun": Household.Pronoun.HE, "outfit": Household.Outfit.GOLD, "vocation": Household.Vocation.NONE, "first_trait": Household.Trait.CURIOUS, "second_trait": Household.Trait.DEDICATED, "guardian": 2, "relationship": Household.Relationship.BIRTH, "partner": 0, "siblings": [3]},
	]


static func create_living_story(story_id: String) -> Living:
	var geo := Terrain.GeoFormat.VALLEY
	var seed_val := 104
	if story_id == "two_wells":
		geo = Terrain.GeoFormat.ARCHIPELAGO
		seed_val = 104
	elif story_id == "two_cities_bridge":
		geo = Terrain.GeoFormat.DELTA
		seed_val = 208
	elif story_id == "tariff_revolt":
		geo = Terrain.GeoFormat.VALLEY
		seed_val = 315
	elif story_id == "copper_star":
		geo = Terrain.GeoFormat.PLATEAU
		seed_val = 422
	else:
		return null

	var draft := Draft.new(seed_val, geo)
	var site := _find_site(draft)
	draft.found(site)
	draft.set_household(_base_family())
	var world := Living.from_draft(draft)
	world.terrain.geo_format = geo

	var neighbor := Vector2i(clampi(site.x + 12, 4, Terrain.SIZE - 5), clampi(site.y + 6, 4, Terrain.SIZE - 5))
	match story_id:
		"two_wells":
			world.economy.era = 2
			world.economy.stone = 4
			world.economy.wood = 22
			world.apply_command(9001, "POWER_DROUGHT", {"center": [site.x, site.y], "radius": 5})
		"two_cities_bridge":
			world.economy.era = 3
			world.economy.wood = 44
			world.economy.stone = 10
			world.diplomacy.permanent_peace = true
			world.apply_command(9002, "FOUND_NEIGHBOR_CITY", {"name": "Porto Pedra", "cell": [neighbor.x, neighbor.y]})
		"tariff_revolt":
			world.economy.era = 3
			world.economy.treasury = 4
			world.economy.coins_emitted = 4
			world.gov.craft_tax_rate = 35
			world.gov.market_tariff_rate = 25
			world.gov.trust = 38
			for person in world.residents:
				person["mood"] = 42
		"copper_star":
			world.economy.era = 3
			world.economy.stone = 18
			world.economy.treasury = 35
			world.economy.coins_emitted = 35
			var target := Vector2i(clampi(site.x + 4, 2, Terrain.SIZE - 3), clampi(site.y + 2, 2, Terrain.SIZE - 3))
			world.apply_command(9003, "POWER_METEORITE", {"center": [target.x, target.y]})
			world.apply_command(9004, "FOUND_NEIGHBOR_CITY", {"name": "Serra Alta", "cell": [neighbor.x, neighbor.y]})
	return world


static func evaluate_story(story_id: String, world: Living) -> Dictionary:
	if world == null:
		return {"completed": false, "progress": 0, "target": 1}
	match story_id:
		"two_wells":
			var wells := world.economy.count_structure("well")
			return {"completed": wells >= 2 and world.day() >= 31, "progress": wells, "target": 2}
		"two_cities_bridge":
			var routes: int = world.diplomacy.trade_routes.size()
			var has_dispute := false
			for city in world.diplomacy.cities:
				if bool(city.get("dispute_active", false)):
					has_dispute = true
					break
			return {"completed": routes >= 1 and not has_dispute, "progress": routes, "target": 1}
		"tariff_revolt":
			return {"completed": world.gov.trust >= 70, "progress": world.gov.trust, "target": 70}
		"copper_star":
			return {"completed": world.economy.era >= 4 and not world.houses.is_empty(), "progress": world.economy.era, "target": 4}
	return {"completed": false, "progress": 0, "target": 1}
