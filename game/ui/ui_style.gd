class_name UIStyle
extends RefCounted

static var DARK_MODE := false
static var TEXT_SCALE := 1.0
static var BG := Color("#efe8d8")
static var SURFACE := Color("#fffbf0")
static var SURFACE_ELEVATED := Color("#ffffff")
static var SUNKEN := Color("#ebe3d1")
static var SUNKEN_DEEP := Color("#e1d8c3")
static var TONAL := Color("#ede6d6")
static var TONAL_HOVER := Color("#e2dac6")
static var TONAL_PRESSED := Color("#d7ceba")
static var ACTION := Color("#00685f")
static var ACTION_HOVER := Color("#005750")
static var ACTION_PRESSED := Color("#004741")
static var ACTION_TEXT := Color("#fffbf0")
static var ACTION_SOFT := Color("#d5eee6")
static var ACTION_SOFT_HOVER := Color("#c4e6db")
static var INK := Color("#182f30")
static var INK_SECONDARY := Color("#385354")
static var INK_MUTED := Color("#536461")
static var HAIRLINE := Color("#e2dac8")
static var LINE := Color("#cfc7b5")
static var FOCUS := Color("#005991")
static var GOLD := Color("#8a5a00")
static var GOLD_SOFT := Color("#f7ebd0")
static var GOLD_SOFT_HOVER := Color("#efe0bd")
static var ERROR := Color("#9c352b")
static var ERROR_SOFT := Color("#f8e1de")
static var ERROR_SOFT_HOVER := Color("#f1d1cd")
static var SHADOW := Color(0.08, 0.14, 0.14, 0.12)
static var SHADOW_SOFT := Color(0.08, 0.14, 0.14, 0.07)


static func set_text_scale(factor: float) -> void:
	TEXT_SCALE = clampf(factor, 1.0, 2.0)


static func scaled_font(base_size: int) -> int:
	return clampi(roundi(float(base_size) * TEXT_SCALE), 10, 48)


static func set_dark_mode(enabled: bool) -> void:
	DARK_MODE = enabled
	if enabled:
		BG = Color("#102328")
		SURFACE = Color("#183238")
		SURFACE_ELEVATED = Color("#1f3e46")
		SUNKEN = Color("#0c2025")
		SUNKEN_DEEP = Color("#09181c")
		TONAL = Color("#203e46")
		TONAL_HOVER = Color("#284c55")
		TONAL_PRESSED = Color("#2f5862")
		ACTION = Color("#82ddc5")
		ACTION_HOVER = Color("#9ae6d2")
		ACTION_PRESSED = Color("#6ac9b0")
		ACTION_TEXT = Color("#102328")
		ACTION_SOFT = Color("#214b48")
		ACTION_SOFT_HOVER = Color("#295c58")
		INK = Color("#fff6e4")
		INK_SECONDARY = Color("#d1e0d9")
		INK_MUTED = Color("#a8bfbb")
		HAIRLINE = Color("#39545a")
		LINE = Color("#4d6e75")
		FOCUS = Color("#a4d6ff")
		GOLD = Color("#ffd166")
		GOLD_SOFT = Color("#3d3118")
		GOLD_SOFT_HOVER = Color("#4c3d1e")
		ERROR = Color("#ffb4a7")
		ERROR_SOFT = Color("#4a2523")
		ERROR_SOFT_HOVER = Color("#5a2d2b")
		SHADOW = Color(0.0, 0.02, 0.03, 0.36)
		SHADOW_SOFT = Color(0.0, 0.02, 0.03, 0.22)
	else:
		BG = Color("#efe8d8")
		SURFACE = Color("#fffbf0")
		SURFACE_ELEVATED = Color("#ffffff")
		SUNKEN = Color("#ebe3d1")
		SUNKEN_DEEP = Color("#e1d8c3")
		TONAL = Color("#ede6d6")
		TONAL_HOVER = Color("#e2dac6")
		TONAL_PRESSED = Color("#d7ceba")
		ACTION = Color("#00685f")
		ACTION_HOVER = Color("#005750")
		ACTION_PRESSED = Color("#004741")
		ACTION_TEXT = Color("#fffbf0")
		ACTION_SOFT = Color("#d5eee6")
		ACTION_SOFT_HOVER = Color("#c4e6db")
		INK = Color("#182f30")
		INK_SECONDARY = Color("#385354")
		INK_MUTED = Color("#536461")
		HAIRLINE = Color("#e2dac8")
		LINE = Color("#cfc7b5")
		FOCUS = Color("#005991")
		GOLD = Color("#8a5a00")
		GOLD_SOFT = Color("#f7ebd0")
		GOLD_SOFT_HOVER = Color("#efe0bd")
		ERROR = Color("#9c352b")
		ERROR_SOFT = Color("#f8e1de")
		ERROR_SOFT_HOVER = Color("#f1d1cd")
		SHADOW = Color(0.08, 0.14, 0.14, 0.12)
		SHADOW_SOFT = Color(0.08, 0.14, 0.14, 0.07)


static func stylebox(
	fill: Color,
	radius: int = 12,
	inset_h: float = 12.0,
	inset_v: float = 8.0,
	border: Color = Color.TRANSPARENT,
	border_width: int = 0,
	shadow_size: int = 0,
	shadow_offset: Vector2 = Vector2.ZERO,
	shadow_color: Color = SHADOW
) -> StyleBoxFlat:
	var box := StyleBoxFlat.new()
	box.bg_color = fill
	box.set_corner_radius_all(radius)
	box.content_margin_left = inset_h
	box.content_margin_right = inset_h
	box.content_margin_top = inset_v
	box.content_margin_bottom = inset_v
	if border_width > 0 and border.a > 0.0:
		box.border_color = border
		box.set_border_width_all(border_width)
	if shadow_size > 0:
		box.shadow_color = shadow_color
		box.shadow_size = shadow_size
		box.shadow_offset = shadow_offset
	return box


static func floating_card(radius: int = 18, inset_h: float = 14.0, inset_v: float = 12.0) -> StyleBoxFlat:
	return stylebox(SURFACE, radius, inset_h, inset_v, HAIRLINE, 1, 12, Vector2(0, 3), SHADOW)


static func sheet_card(radius: int = 20, inset_h: float = 14.0, inset_v: float = 12.0) -> StyleBoxFlat:
	return stylebox(SURFACE, radius, inset_h, inset_v, HAIRLINE, 1, 14, Vector2(0, -2), SHADOW)


static func sunken_well(radius: int = 14, inset_h: float = 10.0, inset_v: float = 8.0) -> StyleBoxFlat:
	return stylebox(SUNKEN, radius, inset_h, inset_v)


static func modal_sheet(radius: int = 22) -> StyleBoxFlat:
	return stylebox(SURFACE, radius, 0.0, 0.0, HAIRLINE, 1, 16, Vector2(0, 4), SHADOW)


static func focus_ring(radius: int = 12) -> StyleBoxFlat:
	var box := StyleBoxFlat.new()
	box.bg_color = Color.TRANSPARENT
	box.border_color = FOCUS
	box.set_border_width_all(2)
	box.set_corner_radius_all(radius)
	box.set_expand_margin_all(2.0)
	return box


static func divider() -> ColorRect:
	var line := ColorRect.new()
	line.color = HAIRLINE
	line.custom_minimum_size = Vector2(0, 1)
	line.mouse_filter = Control.MOUSE_FILTER_IGNORE
	return line


static func section_label(size: int = 13) -> Label:
	var lbl := Label.new()
	lbl.add_theme_font_size_override("font_size", size)
	lbl.add_theme_color_override("font_color", INK_MUTED)
	return lbl


static func apply_primary_button(btn: Button, radius: int = 12, inset_h: float = 14.0) -> void:
	btn.add_theme_stylebox_override("normal", stylebox(ACTION, radius, inset_h, 8.0, Color.TRANSPARENT, 0, 6, Vector2(0, 2), Color(0.0, 0.25, 0.22, 0.20)))
	btn.add_theme_stylebox_override("hover", stylebox(ACTION_HOVER, radius, inset_h, 8.0, Color.TRANSPARENT, 0, 6, Vector2(0, 2), Color(0.0, 0.25, 0.22, 0.20)))
	btn.add_theme_stylebox_override("pressed", stylebox(ACTION_PRESSED, radius, inset_h, 8.0))
	btn.add_theme_stylebox_override("disabled", stylebox(SUNKEN, radius, inset_h, 8.0))
	btn.add_theme_stylebox_override("focus", focus_ring(radius))
	for key: String in ["font_color", "font_hover_color", "font_pressed_color", "font_focus_color"]:
		btn.add_theme_color_override(key, ACTION_TEXT)
	btn.add_theme_color_override("font_disabled_color", Color(INK_MUTED, 0.55))


static func apply_tonal_button(btn: Button, radius: int = 12, inset_h: float = 12.0) -> void:
	btn.add_theme_stylebox_override("normal", stylebox(TONAL, radius, inset_h, 8.0))
	btn.add_theme_stylebox_override("hover", stylebox(TONAL_HOVER, radius, inset_h, 8.0))
	btn.add_theme_stylebox_override("pressed", stylebox(ACTION_SOFT, radius, inset_h, 8.0))
	btn.add_theme_stylebox_override("hover_pressed", stylebox(ACTION_SOFT_HOVER, radius, inset_h, 8.0))
	btn.add_theme_stylebox_override("disabled", stylebox(Color(SUNKEN, 0.6), radius, inset_h, 8.0))
	btn.add_theme_stylebox_override("focus", focus_ring(radius))
	for key: String in ["font_color", "font_hover_color", "font_focus_color"]:
		btn.add_theme_color_override(key, INK)
	btn.add_theme_color_override("font_pressed_color", ACTION)
	btn.add_theme_color_override("font_hover_pressed_color", ACTION)
	btn.add_theme_color_override("font_disabled_color", Color(INK_MUTED, 0.5))


static func apply_soft_action_button(btn: Button, radius: int = 12, inset_h: float = 12.0) -> void:
	btn.add_theme_stylebox_override("normal", stylebox(ACTION_SOFT, radius, inset_h, 8.0))
	btn.add_theme_stylebox_override("hover", stylebox(ACTION_SOFT_HOVER, radius, inset_h, 8.0))
	btn.add_theme_stylebox_override("pressed", stylebox(ACTION, radius, inset_h, 8.0))
	btn.add_theme_stylebox_override("hover_pressed", stylebox(ACTION_HOVER, radius, inset_h, 8.0))
	btn.add_theme_stylebox_override("disabled", stylebox(Color(SUNKEN, 0.6), radius, inset_h, 8.0))
	btn.add_theme_stylebox_override("focus", focus_ring(radius))
	for key: String in ["font_color", "font_hover_color", "font_focus_color"]:
		btn.add_theme_color_override(key, ACTION)
	btn.add_theme_color_override("font_pressed_color", SURFACE)
	btn.add_theme_color_override("font_hover_pressed_color", SURFACE)
	btn.add_theme_color_override("font_disabled_color", Color(INK_MUTED, 0.5))


static func apply_gold_button(btn: Button, radius: int = 12, inset_h: float = 12.0) -> void:
	btn.add_theme_stylebox_override("normal", stylebox(GOLD_SOFT, radius, inset_h, 8.0))
	btn.add_theme_stylebox_override("hover", stylebox(GOLD_SOFT_HOVER, radius, inset_h, 8.0))
	btn.add_theme_stylebox_override("pressed", stylebox(Color("#e8d3a5"), radius, inset_h, 8.0))
	btn.add_theme_stylebox_override("disabled", stylebox(Color(SUNKEN, 0.6), radius, inset_h, 8.0))
	btn.add_theme_stylebox_override("focus", focus_ring(radius))
	for key: String in ["font_color", "font_hover_color", "font_pressed_color", "font_focus_color"]:
		btn.add_theme_color_override(key, GOLD)
	btn.add_theme_color_override("font_disabled_color", Color(INK_MUTED, 0.5))


static func apply_danger_button(btn: Button, radius: int = 12, inset_h: float = 12.0) -> void:
	btn.add_theme_stylebox_override("normal", stylebox(ERROR_SOFT, radius, inset_h, 8.0))
	btn.add_theme_stylebox_override("hover", stylebox(ERROR_SOFT_HOVER, radius, inset_h, 8.0))
	btn.add_theme_stylebox_override("pressed", stylebox(Color("#eabdb8"), radius, inset_h, 8.0))
	btn.add_theme_stylebox_override("disabled", stylebox(Color(SUNKEN, 0.6), radius, inset_h, 8.0))
	btn.add_theme_stylebox_override("focus", focus_ring(radius))
	for key: String in ["font_color", "font_hover_color", "font_pressed_color", "font_focus_color"]:
		btn.add_theme_color_override(key, ERROR)
	btn.add_theme_color_override("font_disabled_color", Color(INK_MUTED, 0.5))


static func apply_ghost_button(btn: Button, radius: int = 12, inset_h: float = 10.0) -> void:
	btn.add_theme_stylebox_override("normal", stylebox(Color.TRANSPARENT, radius, inset_h, 8.0))
	btn.add_theme_stylebox_override("hover", stylebox(Color(0.09, 0.18, 0.19, 0.06), radius, inset_h, 8.0))
	btn.add_theme_stylebox_override("pressed", stylebox(Color(0.09, 0.18, 0.19, 0.11), radius, inset_h, 8.0))
	btn.add_theme_stylebox_override("disabled", stylebox(Color.TRANSPARENT, radius, inset_h, 8.0))
	btn.add_theme_stylebox_override("focus", focus_ring(radius))
	for key: String in ["font_color", "font_hover_color", "font_pressed_color", "font_focus_color"]:
		btn.add_theme_color_override(key, INK_SECONDARY)
	btn.add_theme_color_override("font_disabled_color", Color(INK_MUTED, 0.45))


static func apply_segment_tab(btn: Button, radius: int = 11, solid_active: bool = false, inset_h: float = 6.0) -> void:
	btn.add_theme_stylebox_override("normal", stylebox(Color.TRANSPARENT, radius, inset_h, 6.0))
	btn.add_theme_stylebox_override("hover", stylebox(Color(0.09, 0.18, 0.19, 0.05), radius, inset_h, 6.0))
	var active_fill := ACTION if solid_active else SURFACE_ELEVATED
	var active_shadow := 4 if not solid_active else 0
	btn.add_theme_stylebox_override("pressed", stylebox(active_fill, radius, inset_h, 6.0, Color.TRANSPARENT, 0, active_shadow, Vector2(0, 1), SHADOW_SOFT))
	btn.add_theme_stylebox_override("hover_pressed", stylebox(active_fill, radius, inset_h, 6.0, Color.TRANSPARENT, 0, active_shadow, Vector2(0, 1), SHADOW_SOFT))
	btn.add_theme_stylebox_override("disabled", stylebox(Color.TRANSPARENT, radius, inset_h, 6.0))
	btn.add_theme_stylebox_override("focus", focus_ring(radius))
	btn.add_theme_color_override("font_color", INK_SECONDARY)
	btn.add_theme_color_override("font_hover_color", INK)
	var active_ink := ACTION_TEXT if solid_active else ACTION
	btn.add_theme_color_override("font_pressed_color", active_ink)
	btn.add_theme_color_override("font_hover_pressed_color", active_ink)
	btn.add_theme_color_override("font_focus_color", INK)
	btn.add_theme_color_override("font_disabled_color", Color(INK_MUTED, 0.45))


static func build_base_theme() -> Theme:
	var base := Theme.new()
	base.default_font_size = scaled_font(15)
	base.set_color("font_color", "Label", INK)
	for color_key: String in ["font_color", "font_hover_color", "font_focus_color"]:
		base.set_color(color_key, "Button", INK)
		base.set_color(color_key, "OptionButton", INK)
	base.set_color("font_pressed_color", "Button", ACTION)
	base.set_color("font_hover_pressed_color", "Button", ACTION)
	base.set_color("font_disabled_color", "Button", Color(INK_MUTED, 0.5))
	base.set_color("font_pressed_color", "OptionButton", INK)
	base.set_color("font_disabled_color", "OptionButton", Color(INK_MUTED, 0.5))

	base.set_stylebox("normal", "Button", stylebox(TONAL, 12, 12.0, 8.0))
	base.set_stylebox("hover", "Button", stylebox(TONAL_HOVER, 12, 12.0, 8.0))
	base.set_stylebox("pressed", "Button", stylebox(ACTION_SOFT, 12, 12.0, 8.0))
	base.set_stylebox("hover_pressed", "Button", stylebox(ACTION_SOFT_HOVER, 12, 12.0, 8.0))
	base.set_stylebox("disabled", "Button", stylebox(Color(SUNKEN, 0.6), 12, 12.0, 8.0))
	base.set_stylebox("focus", "Button", focus_ring(12))

	base.set_stylebox("normal", "OptionButton", stylebox(TONAL, 12, 12.0, 8.0))
	base.set_stylebox("hover", "OptionButton", stylebox(TONAL_HOVER, 12, 12.0, 8.0))
	base.set_stylebox("pressed", "OptionButton", stylebox(TONAL_PRESSED, 12, 12.0, 8.0))
	base.set_stylebox("disabled", "OptionButton", stylebox(Color(SUNKEN, 0.6), 12, 12.0, 8.0))
	base.set_stylebox("focus", "OptionButton", focus_ring(12))

	base.set_stylebox("normal", "LineEdit", stylebox(SURFACE_ELEVATED, 12, 12.0, 8.0, LINE, 1))
	base.set_stylebox("focus", "LineEdit", stylebox(SURFACE_ELEVATED, 12, 12.0, 8.0, ACTION, 2))
	base.set_color("font_color", "LineEdit", INK)
	base.set_color("font_placeholder_color", "LineEdit", INK_MUTED)
	base.set_color("caret_color", "LineEdit", ACTION)
	base.set_color("selection_color", "LineEdit", ACTION_SOFT)
	base.set_color("font_selected_color", "LineEdit", INK)

	base.set_stylebox("panel", "ItemList", stylebox(SUNKEN, 14, 8.0, 8.0))
	base.set_stylebox("focus", "ItemList", focus_ring(14))
	base.set_stylebox("selected", "ItemList", stylebox(ACTION_SOFT, 10, 10.0, 6.0))
	base.set_stylebox("selected_focus", "ItemList", stylebox(ACTION_SOFT, 10, 10.0, 6.0))
	base.set_stylebox("hovered", "ItemList", stylebox(TONAL_HOVER, 10, 10.0, 6.0))
	base.set_color("font_color", "ItemList", INK)
	base.set_color("font_selected_color", "ItemList", ACTION)
	base.set_color("font_hovered_color", "ItemList", INK)

	base.set_stylebox("panel", "PopupMenu", stylebox(SURFACE, 14, 6.0, 6.0, HAIRLINE, 1, 10, Vector2(0, 4), SHADOW))
	base.set_stylebox("hover", "PopupMenu", stylebox(ACTION_SOFT, 10, 10.0, 6.0))
	base.set_color("font_color", "PopupMenu", INK)
	base.set_color("font_hover_color", "PopupMenu", ACTION)

	base.set_stylebox("slider", "HSlider", stylebox(SUNKEN_DEEP, 6, 0.0, 4.0))
	base.set_stylebox("grabber_area", "HSlider", stylebox(ACTION, 6, 0.0, 4.0))
	base.set_stylebox("grabber_area_highlight", "HSlider", stylebox(ACTION_HOVER, 6, 0.0, 4.0))

	base.set_stylebox("scroll", "VScrollBar", stylebox(Color.TRANSPARENT, 4, 2.0, 2.0))
	base.set_stylebox("grabber", "VScrollBar", stylebox(Color(LINE, 0.65), 4, 2.0, 2.0))
	base.set_stylebox("grabber_highlight", "VScrollBar", stylebox(INK_MUTED, 4, 2.0, 2.0))
	base.set_stylebox("grabber_pressed", "VScrollBar", stylebox(ACTION, 4, 2.0, 2.0))
	base.set_stylebox("scroll", "HScrollBar", stylebox(Color.TRANSPARENT, 4, 2.0, 2.0))
	base.set_stylebox("grabber", "HScrollBar", stylebox(Color(LINE, 0.65), 4, 2.0, 2.0))
	base.set_stylebox("grabber_highlight", "HScrollBar", stylebox(INK_MUTED, 4, 2.0, 2.0))
	base.set_stylebox("grabber_pressed", "HScrollBar", stylebox(ACTION, 4, 2.0, 2.0))
	return base
