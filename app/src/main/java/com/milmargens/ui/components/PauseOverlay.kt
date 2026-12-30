package com.milmargens.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.milmargens.sim.WorldSnapshot
import com.milmargens.ui.theme.CinzelDisplayFamily
import com.milmargens.ui.theme.LocalAppLanguage
import com.milmargens.ui.theme.MilTheme
import com.milmargens.ui.theme.tr

/**
 * Integrated In-World Pause Overlay resting over the dimmed live 3D planet.
 * Replaces abrupt ejection to the Home screen with a calm, AAA-grade Atlas pause menu.
 */
@Composable
fun PauseOverlay(
    world: WorldSnapshot,
    onResume: () -> Unit,
    onSaveBranch: () -> Unit,
    onOpenSavedWorlds: () -> Unit,
    onOpenSettings: () -> Unit,
    onReturnToGlobe: () -> Unit
) {
    val c = MilTheme.colors
    val lang = LocalAppLanguage.current

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xA6081115))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onResume
            )
            .testTag("pause_overlay"),
        contentAlignment = Alignment.Center
    ) {
        AtlasPanel(
            cornerRadius = 18.dp,
            drawCorners = true,
            accentBorder = c.latao,
            modifier = Modifier
                .fillMaxWidth(0.88f)
                .widthIn(max = 390.dp)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {}
                )
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = tr(lang, "✦  PAUSA DO ATLAS  ✦", "✦  ATLAS PAUSED  ✦"),
                    style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 2.sp, fontWeight = FontWeight.Bold),
                    color = c.latao
                )
                val displayedTitle = world.displayTitle(tr(lang, "Mundo Autônomo", "Autonomous World"))
                val displayedEra = if (world.isObserving) maxOf(world.era, world.neighbors.maxOfOrNull { it.era } ?: 1) else world.era
                Text(
                    text = displayedTitle.uppercase(),
                    style = MaterialTheme.typography.headlineMedium.copy(fontFamily = CinzelDisplayFamily),
                    color = c.tinta,
                    textAlign = TextAlign.Center
                )
                Text(
                    text = "${tr(lang, "Era", "Era")} ${romanEra(displayedEra)} · ${tr(lang, "Dia", "Day")} ${world.day} · ${world.totalLivingPopulation()} ${tr(lang, "habitantes", "citizens")}",
                    style = MilTheme.mono(sizeSp = 11.5f, bold = false),
                    color = c.tintaMuted
                )

                CompassDivider(tint = c.latao)

                BrassRibbonButton(
                    text = tr(lang, "Retomar Partida", "Resume World"),
                    icon = Icons.Rounded.PlayArrow,
                    onClick = onResume,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("pause_resume_button")
                )

                PauseActionRow(
                    icon = Icons.Rounded.AccountTree,
                    label = tr(lang, "Salvar Ramificação (Outro Futuro)", "Save Branch (New Timeline)"),
                    tint = c.poder,
                    tag = "pause_branch_button",
                    onClick = { onSaveBranch(); onResume() }
                )
                PauseActionRow(
                    icon = Icons.Rounded.Inventory2,
                    label = tr(lang, "Meus Mundos Salvos", "Saved Worlds"),
                    tint = c.acao,
                    tag = "pause_worlds_button",
                    onClick = onOpenSavedWorlds
                )
                PauseActionRow(
                    icon = Icons.Rounded.Tune,
                    label = tr(lang, "Opções & Acessibilidade", "Settings & Accessibility"),
                    tint = c.latao,
                    tag = "pause_settings_button",
                    onClick = onOpenSettings
                )

                CompassDivider(tint = c.linha)

                PauseActionRow(
                    icon = Icons.Rounded.Public,
                    label = tr(lang, "Voltar ao Globo Inicial", "Return to Globe Menu"),
                    tint = c.tintaSecundaria,
                    tag = "pause_return_globe_button",
                    onClick = onReturnToGlobe
                )
            }
        }
    }
}

@Composable
private fun PauseActionRow(
    icon: ImageVector,
    label: String,
    tint: Color,
    tag: String,
    onClick: () -> Unit
) {
    val c = MilTheme.colors
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = c.superficieElevada,
        border = BorderStroke(1.dp, c.linha),
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .testTag(tag)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(20.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = c.tinta,
                modifier = Modifier.weight(1f)
            )
            Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = c.tintaMuted, modifier = Modifier.size(18.dp))
        }
    }
}
