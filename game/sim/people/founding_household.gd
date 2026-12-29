extends RefCounted

const MAX_MEMBERS := 8
const MAX_NAME := 32
const MAX_AGE := 120

enum Relationship { NONE, BIRTH, ADOPTION, CARE }
enum Pronoun { UNSPECIFIED, SHE, HE, THEY }
enum Outfit { RIVER, CLAY, FERN, GOLD }
enum Vocation { NONE, GROWER, MAKER, CAREGIVER }
enum Trait { NONE, CURIOUS, DEDICATED, SOCIABLE, PRUDENT, SUPPORTIVE }


# Guardian and partner references use 1-based slots. Zero denotes none.
static func validate(input: Variant, diagnostic: Variant = null) -> Variant:
	if not input is Array or input.size() > MAX_MEMBERS:
		return null
	var output: Array[Dictionary] = []
	for member: Variant in input:
		if not member is Dictionary or not member.get("name") is String:
			return null
		var name: String = member.name.strip_edges()
		var age := _int(member.get("age"), MAX_AGE)
		var guardian := _int(member.get("guardian"), input.size())
		var relationship := _int(member.get("relationship"), Relationship.CARE)
		var pronoun := _int(member.get("pronoun", 0), Pronoun.THEY)
		var outfit := _int(member.get("outfit", 0), Outfit.GOLD)
		var vocation := _int(member.get("vocation", 0), Vocation.CAREGIVER)
		var first_trait := _int(member.get("first_trait", 0), Trait.SUPPORTIVE)
		var second_trait := _int(member.get("second_trait", 0), Trait.SUPPORTIVE)
		var partner := _int(member.get("partner", 0), input.size())
		var raw_siblings: Variant = member.get("siblings", [])
		if not raw_siblings is Array:
			return _reject(diagnostic, "family.invalid_sibling", output.size())
		var siblings: Array[int] = []
		for sib_val: Variant in raw_siblings:
			var sib_slot := _int(sib_val, input.size())
			if sib_slot <= 0 or sib_slot in siblings:
				return _reject(diagnostic, "family.invalid_sibling", output.size())
			siblings.append(sib_slot)
		siblings.sort()
		if name.is_empty() or name.length() > MAX_NAME or "\n" in name or "\r" in name:
			return _reject(diagnostic, "family.invalid_name", output.size())
		if [age, guardian, relationship, pronoun, outfit, vocation, first_trait, second_trait, partner].min() < 0:
			return _reject(diagnostic, "family.invalid_age", output.size())
		if first_trait > 0 and first_trait == second_trait:
			return _reject(diagnostic, "family.invalid_traits", output.size())
		output.append({"name": name, "age": age, "guardian": guardian, "relationship": relationship,
			"pronoun": pronoun, "outfit": outfit, "vocation": vocation,
			"first_trait": first_trait, "second_trait": second_trait,
			"partner": partner, "siblings": siblings})

	for index in range(output.size()):
		var slot := index + 1
		var member := output[index]
		if member.age >= 18:
			if member.guardian != 0 or member.relationship != Relationship.NONE:
				return _reject(diagnostic, "family.invalid_adult", index)
		else:
			if member.guardian == 0 or member.relationship == Relationship.NONE:
				return _reject(diagnostic, "family.invalid_guardian", index)
			var caregiver: Dictionary = output[int(member.guardian) - 1]
			if caregiver.age < 18:
				return _reject(diagnostic, "family.invalid_guardian", index)
			if member.relationship != Relationship.CARE and caregiver.age - member.age < 16:
				return _reject(diagnostic, "family.invalid_gap", index)
		if member.partner > 0:
			var partner_slot := int(member.partner)
			var spouse: Dictionary = output[partner_slot - 1]
			if partner_slot == slot or int(member.age) < 18 or int(spouse.age) < 18:
				return _reject(diagnostic, "family.invalid_partner", index)
			if int(spouse.partner) != slot or partner_slot in member.siblings:
				return _reject(diagnostic, "family.invalid_partner", index)
		for sib_slot: int in member.siblings:
			var sibling: Dictionary = output[sib_slot - 1]
			if sib_slot == slot or not (slot in sibling.siblings):
				return _reject(diagnostic, "family.invalid_sibling", index)
			if int(member.guardian) == sib_slot or int(sibling.guardian) == slot:
				return _reject(diagnostic, "family.invalid_sibling", index)
			if int(member.partner) == sib_slot:
				return _reject(diagnostic, "family.invalid_sibling", index)
	return output


static func _reject(diagnostic: Variant, key: String, index: int) -> Variant:
	if diagnostic is Dictionary:
		diagnostic["key"] = key
		diagnostic["index"] = index
	return null


static func _int(value: Variant, limit: int) -> int:
	if value is int and value >= 0 and value <= limit:
		return value
	if value is float and is_finite(value) and value == floorf(value) and value >= 0 and value <= limit:
		return int(value)
	return -1
