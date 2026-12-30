package com.milmargens.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.milmargens.sim.GameMode
import com.milmargens.ui.theme.CinzelDisplayFamily
import com.milmargens.ui.theme.LocalAppLanguage
import com.milmargens.ui.theme.MilTheme
import com.milmargens.ui.theme.tr
import com.milmargens.viewmodel.MilMargensUiState

/**
 * Integrated Live-3D Home Overlay floating directly over the rotating OpenGL ES 3.0 planet.
 * Eliminates static cards, SaaS badges ("96x96"), and developer-spec footers in favor of
 * an engraved Cartographic Crest, commanding Brass Ribbon CTA, and 4 airy floating medallions.
 */
@Composable
fun HomeHubScreen(
    state: MilMargensUiState,
    onContinueWorld: () -> Unit,
    onOpenGenerator: () -> Unit,
    onOpenStories: () -> Unit,
    onOpenSavedWorlds: () -> Unit,
    onOpenCodex: () -> Unit,
    onToggleTheme: () -> Unit,
    onToggleLanguage: () -> Unit,
    onOpenSettings: () -> Unit
) {
    val c = MilTheme.colors
    val lang = LocalAppLanguage.current
    val w = state.world

    val topScrim = Brush.verticalGradient(
        0.0f to Color(0xCC0A151A),
        0.55f to Color(0x660A151A),
        1.0f to Color.Transparent
    )
    val bottomScrim = Brush.verticalGradient(
        0.0f to Color.Transparent,
        0.38f to Color(0x880A151A),
        1.0f to Color(0xE6081115)
    )
    val leftLandscapeScrim = Brush.horizontalGradient(
        0.0f to Color(0xE0081115),
        0.65f to Color(0x990A151A),
        1.0f to Color.Transparent
    )

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val isLandscape = maxWidth > maxHeight
        val modeLabel = when {
            w.mode == GameMode.STORY -> tr(lang, "História", "Story")
            w.mode == GameMode.FREE_SANDBOX -> tr(lang, "Livre", "Sandbox")
            else -> tr(lang, "Jornada", "Journey")
        }
        val displayedTitle = w.displayTitle(tr(lang, "Mundo Autônomo", "Autonomous World"))
        val displayedEra = if (w.isObserving) maxOf(w.era, w.neighbors.maxOfOrNull { it.era } ?: 1) else w.era
        val continueSubtitle = "${tr(lang, "Era", "Era")} ${romanEra(displayedEra)} · ${tr(lang, "Dia", "Day")} ${w.day} · ${w.totalLivingPopulation()} ${tr(lang, "hab", "pop")} · $modeLabel"

        if (isLandscape) {
            // Subtle side scrim on the left so the living 3D planet shines completely open on the right!
            Box(
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .fillMaxHeight()
                    .fillMaxWidth(0.56f)
                    .background(leftLandscapeScrim)
            )
            // Top-right utility medallions
            HomeUtilityCluster(
                darkTheme = state.prefs.darkTheme,
                onToggleLanguage = onToggleLanguage,
                onToggleTheme = onToggleTheme,
                onOpenSettings = onOpenSettings,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .statusBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 10.dp)
            )

            // Left floating Atlas column
            Column(
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .statusBarsPadding()
                    .navigationBarsPadding()
                    .padding(horizontal = 24.dp, vertical = 16.dp)
                    .fillMaxWidth(0.46f)
                    .widthIn(max = 420.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
                horizontalAlignment = Alignment.Start
            ) {
                AtlasTitleCrest(centered = false)

                BrassRibbonButton(
                    text = "${tr(lang, "Continuar", "Continue")} · $displayedTitle",
                    subtitle = continueSubtitle,
                    icon = Icons.Rounded.PlayArrow,
                    onClick = onContinueWorld,
                    containerColor = c.acao,
                    contentColor = Color(0xFFFFFBF2),
                    borderColor = Color(0xFFD9A74A),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("home_play_button")
                )

                HomeMedallionRow(
                    savedCount = state.savedWorlds.size,
                    codexUnlocked = state.unlockedCodex.size,
                    codexTotal = com.milmargens.sim.CodexCatalog.entries.size,
                    onOpenGenerator = onOpenGenerator,
                    onOpenStories = onOpenStories,
                    onOpenSavedWorlds = onOpenSavedWorlds,
                    onOpenCodex = onOpenCodex
                )
            }
        } else {
            // PORTRAIT: Top Crest + Open Center 3D Rotating Planet + Floating Bottom Atlas Ribbon
            Box(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth()
                    .height(210.dp)
                    .background(topScrim)
            )
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .height(260.dp)
                    .background(bottomScrim)
            )

            // Top bar: Language on left, Theme & Options on right
            Row(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = 14.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                HomeUtilityMedallion(
                    label = if (lang == com.milmargens.ui.theme.AppLanguage.PT_BR) "PT" else "EN",
                    icon = Icons.Rounded.Translate,
                    contentDesc = tr(lang, "Alternar idioma", "Switch language"),
                    tag = "home_language_button",
                    onClick = onToggleLanguage
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    HomeUtilityMedallion(
                        label = null,
                        icon = if (state.prefs.darkTheme) Icons.Rounded.LightMode else Icons.Rounded.DarkMode,
                        contentDesc = tr(lang, "Alternar tema", "Toggle theme"),
                        tag = "home_theme_button",
                        onClick = onToggleTheme
                    )
                    HomeUtilityMedallion(
                        label = null,
                        icon = Icons.Rounded.Tune,
                        contentDesc = tr(lang, "Opções", "Settings"),
                        tag = "home_settings_button",
                        onClick = onOpenSettings
                    )
                }
            }

            // Engraved Cartographic Crest below top utility row
            Box(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .statusBarsPadding()
                    .padding(top = 60.dp, start = 20.dp, end = 20.dp)
            ) {
                AtlasTitleCrest(centered = true)
            }

            // Bottom floating CTA + 4 Cartographic Medallions
            Column(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .widthIn(max = 460.dp)
                    .navigationBarsPadding()
                    .padding(horizontal = 18.dp, vertical = 18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                BrassRibbonButton(
                    text = "${tr(lang, "Continuar", "Continue")} · $displayedTitle",
                    subtitle = continueSubtitle,
                    icon = Icons.Rounded.PlayArrow,
                    onClick = onContinueWorld,
                    containerColor = c.acao,
                    contentColor = Color(0xFFFFFBF2),
                    borderColor = Color(0xFFD9A74A),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("home_play_button")
                )

                HomeMedallionRow(
                    savedCount = state.savedWorlds.size,
                    codexUnlocked = state.unlockedCodex.size,
                    codexTotal = com.milmargens.sim.CodexCatalog.entries.size,
                    onOpenGenerator = onOpenGenerator,
                    onOpenStories = onOpenStories,
                    onOpenSavedWorlds = onOpenSavedWorlds,
                    onOpenCodex = onOpenCodex
                )
            }
        }
    }
}

@Composable
private fun AtlasTitleCrest(centered: Boolean) {
    val lang = LocalAppLanguage.current
    val brassBright = Color(0xFFE6BD6B)
    val ivoryInk = Color(0xFFFFF8E9)

    Column(
        horizontalAlignment = if (centered) Alignment.CenterHorizontally else Alignment.Start,
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                Icons.Rounded.Explore,
                contentDescription = null,
                tint = brassBright,
                modifier = Modifier.size(16.dp)
            )
            Text(
                text = tr(lang, "ATLAS CARTOGRÁFICO VIVO", "LIVING CARTOGRAPHIC ATLAS"),
                style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 2.2.sp, fontWeight = FontWeight.Bold),
                color = brassBright
            )
        }
        Text(
            text = "MIL MARGENS",
            style = MaterialTheme.typography.displayLarge.copy(
                fontFamily = CinzelDisplayFamily,
                fontWeight = FontWeight.Bold,
                letterSpacing = 2.4.sp
            ),
            color = ivoryInk,
            textAlign = if (centered) TextAlign.Center else TextAlign.Start
        )
        CompassDivider(
            tint = brassBright,
            modifier = Modifier.width(if (centered) 210.dp else 180.dp)
        )
        Text(
            text = tr(
                lang,
                "Arraste o planeta para contemplar suas margens",
                "Drag the globe to survey your shores"
            ),
            style = MaterialTheme.typography.bodySmall,
            color = ivoryInk.copy(alpha = 0.82f),
            textAlign = if (centered) TextAlign.Center else TextAlign.Start
        )
    }
}

@Composable
private fun HomeUtilityCluster(
    darkTheme: Boolean,
    onToggleLanguage: () -> Unit,
    onToggleTheme: () -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    val lang = LocalAppLanguage.current
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        HomeUtilityMedallion(
            label = if (lang == com.milmargens.ui.theme.AppLanguage.PT_BR) "PT" else "EN",
            icon = Icons.Rounded.Translate,
            contentDesc = tr(lang, "Alternar idioma", "Switch language"),
            tag = "home_language_button",
            onClick = onToggleLanguage
        )
        HomeUtilityMedallion(
            label = null,
            icon = if (darkTheme) Icons.Rounded.LightMode else Icons.Rounded.DarkMode,
            contentDesc = tr(lang, "Alternar tema", "Toggle theme"),
            tag = "home_theme_button",
            onClick = onToggleTheme
        )
        HomeUtilityMedallion(
            label = null,
            icon = Icons.Rounded.Tune,
            contentDesc = tr(lang, "Opções", "Settings"),
            tag = "home_settings_button",
            onClick = onOpenSettings
        )
    }
}

@Composable
private fun HomeUtilityMedallion(
    label: String?,
    icon: ImageVector,
    contentDesc: String,
    tag: String,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = Color(0xBF0E1B20),
        border = BorderStroke(1.dp, Color(0xB3D9A74A)),
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .testTag(tag)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = if (label != null) 12.dp else 10.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Icon(icon, contentDescription = contentDesc, tint = Color(0xFFE6BD6B), modifier = Modifier.size(18.dp))
            if (label != null) {
                Text(
                    text = label,
                    style = MilTheme.mono(sizeSp = 12f, bold = true),
                    color = Color(0xFFFFF8E9)
                )
            }
        }
    }
}

@Composable
private fun HomeMedallionRow(
    savedCount: Int,
    codexUnlocked: Int,
    codexTotal: Int,
    onOpenGenerator: () -> Unit,
    onOpenStories: () -> Unit,
    onOpenSavedWorlds: () -> Unit,
    onOpenCodex: () -> Unit
) {
    val lang = LocalAppLanguage.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        HomeActionMedallion(
            icon = Icons.Rounded.Public,
            title = tr(lang, "Novo", "New"),
            badge = null,
            tag = "home_new_world",
            onClick = onOpenGenerator,
            modifier = Modifier.weight(1f)
        )
        HomeActionMedallion(
            icon = Icons.Rounded.AutoStories,
            title = tr(lang, "Crônicas", "Stories"),
            badge = "5",
            tag = "home_stories",
            onClick = onOpenStories,
            modifier = Modifier.weight(1f)
        )
        HomeActionMedallion(
            icon = Icons.Rounded.Inventory2,
            title = tr(lang, "Mundos", "Worlds"),
            badge = if (savedCount > 0) "$savedCount" else null,
            tag = "home_saved_worlds",
            onClick = onOpenSavedWorlds,
            modifier = Modifier.weight(1f)
        )
        HomeActionMedallion(
            icon = Icons.Rounded.MenuBook,
            title = tr(lang, "Códice", "Codex"),
            badge = "$codexUnlocked/$codexTotal",
            tag = "home_codex",
            onClick = onOpenCodex,
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
private fun HomeActionMedallion(
    icon: ImageVector,
    title: String,
    badge: String?,
    tag: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val brassBright = Color(0xFFE6BD6B)
    val ivory = Color(0xFFFFF8E9)
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = Color(0xC70E1B20),
        border = BorderStroke(1.dp, Color(0x99D9A74A)),
        modifier = modifier
            .heightIn(min = 66.dp)
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .testTag(tag)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(3.dp, Alignment.CenterVertically)
        ) {
            Box(
                modifier = Modifier
                    .size(28.dp)
                    .clip(CircleShape)
                    .background(Color(0x29E6BD6B))
                    .border(1.dp, Color(0x73E6BD6B), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = title, tint = brassBright, modifier = Modifier.size(16.dp))
            }
            Text(
                text = title,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold,
                color = ivory,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (badge != null) {
                Text(
                    text = badge,
                    style = MilTheme.mono(sizeSp = 9.5f, bold = true),
                    color = brassBright.copy(alpha = 0.9f),
                    maxLines = 1
                )
            }
        }
    }
}
