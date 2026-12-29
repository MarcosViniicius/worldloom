package com.milmargens.ui.theme

import androidx.compose.runtime.staticCompositionLocalOf

enum class AppLanguage { PT_BR, EN }

val LocalAppLanguage = staticCompositionLocalOf { AppLanguage.PT_BR }

/**
 * Compact, zero-allocation bilingual selector keeping PT-BR and EN 100% synced
 * with instant runtime switching as required by DESIGN.md & docs/08-interface.md.
 */
fun tr(lang: AppLanguage, pt: String, en: String): String =
    if (lang == AppLanguage.PT_BR) pt else en
