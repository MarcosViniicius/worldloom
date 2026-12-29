package com.milmargens.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.milmargens.R
import com.milmargens.sim.CodexCatalog
import com.milmargens.ui.theme.AppLanguage
import com.milmargens.ui.theme.LocalAppLanguage
import com.milmargens.ui.theme.MilTheme
import com.milmargens.ui.theme.tr
import com.milmargens.viewmodel.MilMargensUiState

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
    val previewPainter = if (LocalInspectionMode.current) {
        painterResource(R.drawable.img_hero_diorama_1798571189664)
    } else null

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(c.fundo)
            .safeDrawingPadding()
    ) {
        val isLandscape = maxWidth > maxHeight

        val topBar: @Composable () -> Unit = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = c.acaoSuave,
                    border = BorderStroke(1.dp, c.acao.copy(alpha = 0.4f))
                ) {
                    Text(
                        text = "v2.0 · ${tr(lang, "Mundo Vivo 96×96", "Living World 96×96")}",
                        style = MaterialTheme.typography.labelMedium,
                        color = c.acao,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    FilledTonalButton(
                        onClick = onToggleLanguage,
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                        modifier = Modifier.testTag("hub_lang_button")
                    ) {
                        Text(if (lang == AppLanguage.PT_BR) "PT-BR" else "EN", style = MaterialTheme.typography.labelLarge)
                    }
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = c.superficie,
                        border = BorderStroke(1.dp, c.linha)
                    ) {
                        IconButton(onClick = onToggleTheme, modifier = Modifier.testTag("hub_theme_button")) {
                            Icon(
                                if (state.prefs.darkTheme) Icons.Rounded.LightMode else Icons.Rounded.DarkMode,
                                contentDescription = tr(lang, "Alternar tema", "Toggle theme"),
                                tint = c.ouro
                            )
                        }
                    }
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = c.superficie,
                        border = BorderStroke(1.dp, c.linha)
                    ) {
                        IconButton(onClick = onOpenSettings, modifier = Modifier.testTag("hub_settings_button")) {
                            Icon(Icons.Rounded.Tune, contentDescription = tr(lang, "Opções", "Settings"), tint = c.tintaSecundaria)
                        }
                    }
                }
            }
        }

        val heroBanner: @Composable (Modifier) -> Unit = { mod ->
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = c.superficie,
                border = BorderStroke(1.dp, c.linha),
                shadowElevation = 6.dp,
                modifier = mod
            ) {
                Box(modifier = Modifier.fillMaxSize()) {
                    AsyncImage(
                        model = R.drawable.img_hero_diorama_1798571189664,
                        contentDescription = tr(lang, "Diorama ribeirinho de Mil Margens", "Mil Margens riverside diorama"),
                        placeholder = previewPainter,
                        error = previewPainter,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Brush.verticalGradient(listOf(Color.Transparent, Color(0xBB102328))))
                    )
                    Column(
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(text = "Mil Margens", style = MaterialTheme.typography.headlineLarge, color = Color(0xFFFFFBF0))
                        Text(
                            text = tr(
                                lang,
                                "Esculpa rios, governe impostos, inspire moradores e ramifique futuros.",
                                "Sculpt rivers, govern taxes, inspire villagers and branch timelines."
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = Color(0xFFE7EFEA)
                        )
                    }
                }
            }
        }

        val activeWorldCard: @Composable () -> Unit = {
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = c.superficie,
                border = BorderStroke(1.5.dp, c.acao),
                shadowElevation = 4.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = tr(lang, "MUNDO EM CURSO", "ACTIVE WORLD"),
                                style = MaterialTheme.typography.labelSmall,
                                color = c.acao,
                                fontWeight = FontWeight.Bold
                            )
                            Text(text = "${w.worldName} · ${w.cityName}", style = MaterialTheme.typography.titleMedium, color = c.tinta)
                            Text(
                                text = "${tr(lang, w.eraNamePt(), w.eraNameEn())} · ${tr(lang, "Dia", "Day")} ${w.day} · ${w.livingResidents().size} ${tr(lang, "moradores", "residents")}",
                                style = MaterialTheme.typography.bodySmall,
                                color = c.tintaSecundaria
                            )
                        }
                        Surface(shape = RoundedCornerShape(12.dp), color = c.ouroSuave) {
                            Text(
                                text = "$${w.treasury}",
                                style = MaterialTheme.typography.titleMedium,
                                color = c.ouro,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                            )
                        }
                    }

                    Button(
                        onClick = onContinueWorld,
                        colors = ButtonDefaults.buttonColors(containerColor = c.acao, contentColor = c.acaoTexto),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .testTag("hub_continue_button")
                    ) {
                        Icon(Icons.Rounded.PlayArrow, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = tr(lang, "Jogar Mundo Vivo (96×96)", "Play Living World (96×96)"),
                            style = MaterialTheme.typography.titleMedium
                        )
                    }
                }
            }
        }

        val actionGrids: @Composable () -> Unit = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    HubActionTile(
                        icon = Icons.Rounded.Public,
                        title = tr(lang, "Novo Mundo", "New World"),
                        subtitle = tr(lang, "Livre ou Jornada · 4 mapas", "Sandbox / Journey · 4 maps"),
                        accent = c.poder,
                        softBg = c.poderSuave,
                        tag = "hub_new_world_button",
                        onClick = onOpenGenerator,
                        modifier = Modifier.weight(1f)
                    )
                    HubActionTile(
                        icon = Icons.Rounded.AutoStories,
                        title = tr(lang, "5 Histórias", "5 Stories"),
                        subtitle = tr(lang, "F01 Cheia, Tarifa & Cobre", "F01 Flood, Tariff & Copper"),
                        accent = c.ouro,
                        softBg = c.ouroSuave,
                        tag = "hub_stories_button",
                        onClick = onOpenStories,
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    HubActionTile(
                        icon = Icons.Rounded.FolderCopy,
                        title = tr(lang, "Meus Mundos", "My Worlds"),
                        subtitle = "${state.savedWorlds.size} ${tr(lang, "salvos localmente", "saved locally")}",
                        accent = c.informacao,
                        softBg = c.rebaixo,
                        tag = "hub_saved_worlds_button",
                        onClick = onOpenSavedWorlds,
                        modifier = Modifier.weight(1f)
                    )
                    HubActionTile(
                        icon = Icons.Rounded.MenuBook,
                        title = tr(lang, "Códice", "Codex"),
                        subtitle = "${state.unlockedCodex.size} / ${CodexCatalog.entries.size} ${tr(lang, "selos", "seals")}",
                        accent = c.acao,
                        softBg = c.acaoSuave,
                        tag = "hub_codex_button",
                        onClick = onOpenCodex,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        if (isLandscape) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 900.dp)
                    .align(Alignment.TopCenter)
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                topBar()
                Row(
                    modifier = Modifier.weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    heroBanner(Modifier.weight(0.46f).fillMaxHeight())
                    Column(
                        modifier = Modifier
                            .weight(0.54f)
                            .fillMaxHeight()
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        activeWorldCard()
                        actionGrids()
                    }
                }
            }
        } else {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 620.dp)
                    .align(Alignment.TopCenter)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                topBar()
                heroBanner(Modifier.fillMaxWidth().aspectRatio(16f / 9f))
                activeWorldCard()
                actionGrids()
                Text(
                    text = tr(
                        lang,
                        "100% offline · Sem conta · Sem anúncios · Simulação determinística local",
                        "100% offline · No account · No ads · Local deterministic simulation"
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = c.tintaMuted,
                    modifier = Modifier.align(Alignment.CenterHorizontally).padding(top = 4.dp, bottom = 8.dp)
                )
            }
        }
    }
}

@Composable
private fun HubActionTile(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String,
    accent: Color,
    softBg: Color,
    tag: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val c = MilTheme.colors
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(20.dp),
        color = c.superficie,
        border = BorderStroke(1.dp, c.linha),
        shadowElevation = 3.dp,
        modifier = modifier
            .heightIn(min = 104.dp)
            .testTag(tag)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(softBg),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(22.dp))
            }
            Text(title, style = MaterialTheme.typography.titleMedium, color = c.tinta)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = c.tintaMuted)
        }
    }
}
