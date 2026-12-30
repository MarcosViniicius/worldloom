# Guia Técnico do Desenvolvedor — Mil Margens

O inventário inicial descreve a base 2.2.0. A seção **Mil Margens 3.0** descreve os módulos e fluxos introduzidos por esta evolução.

---

## 1. Mapa Completo de Arquivos do Projeto

### Raiz & Configuração Gradle
| Arquivo | Função |
|---|---|
| `settings.gradle.kts` | Define `rootProject.name = "Mil Margens"` e inclui `:app` |
| `build.gradle.kts` | Plugins raiz (`android.application`, `kotlin.compose`, `kotlin.serialization`) |
| `gradle/libs.versions.toml` | Version Catalog centralizado (AGP `9.1.1`, Kotlin `2.2.21`, Compose BOM `2025.05.01`, Serialization `1.8.1`) |
| `app/build.gradle.kts` | `namespace = "com.milmargens"`, `applicationId = "com.aistudio.milmargens.vrmkqp"`, `minSdk = 24`, `compileSdk/targetSdk = 36`, `versionCode = 13`, `versionName = "2.2.0"`, Java 21, `signingConfigs.debugConfig` |
| `app/src/main/AndroidManifest.xml` | Permissão `VIBRATE`, `<uses-feature glEsVersion="0x00030000" required="false" />`, `MainActivity` com `configChanges` para rotação sem destruir contexto GL |
| `app/src/main/res/font/` | Fontes locais embutidas: `cinzel.ttf`, `plus_jakarta_sans.ttf`, `jetbrains_mono.ttf` |
| `app/src/main/res/mipmap-*` & `drawable/` | Ícone adaptativo customizado (`ic_launcher_foreground.xml`, `ic_launcher_background.xml`, `img_app_icon_fg_*.jpg`) |

---

### Pacote `com.milmargens` (Entrada e Composição de Camadas)
- **`MainActivity.kt` (508 linhas)**
  - Ativa `enableEdgeToEdge()`, injeta `LocalAppLanguage` e `MilMargensTheme` (tema claro/escuro, `textScale`, perfil daltônico, alto contraste) e pausa/retoma `GameViewModel` (loop + `SoundScape`) no `onPause`/`onResume`.
  - **`MilMargensApp`**: gerencia a pilha de 5 camadas sobre um único `Box(fillMaxSize)`:
    - **Camada 0 (Persistente)**: `DioramaGlView` — única superfície OpenGL ES 3.0 viva, compartilhada entre Home (`isHomeShowcase = true`, zoom `0.68f`) e Partida (mergulho suave via `animateFloatAsState` em `580ms`).
    - **Camada 1**: `HomeHubScreen` (overlay flutuante transparente sobre o globo 3D).
    - **Camada 2**: `GameWorldHudLayer` (HUD compacto Retrato/Paisagem, alertas, inspetor de morador, banner de ferramenta, gavetas e doca).
    - **Camada 3**: `PauseOverlay` (menu de pausa integrado sobre o mundo 3D pausado).
    - **Camada 4**: Modais compartilhados (`ConfirmSealDialog` para catástrofes, `WorldGeneratorDialog`, `StoriesPickerDialog`, `CodexDialog`, `SavedWorldsDialog`, `SettingsDialog`, `AudienceDialog`, `FirstFloodDialog`, `GoalTipDialog`, `DynastyTreeDialog`, `BranchComparatorDialog`, `FamilyCreatorDialog`, `ResidentCustomizeDialog`).
  - **`BackHandler`**: desempilha previsivelmente (Pausa → Modo Contemplação → Ordem Direta → Morador Selecionado → Ferramenta Ativa → Gaveta Aberta → Abre Menu de Pausa).

---

### Pacote `com.milmargens.sim` (Núcleo Determinístico e Persistência)
| Arquivo | Linhas | Responsabilidade |
|---|---|---|
| `WorldModels.kt` | 816 | Todos os modelos `@Serializable` imutáveis: `WORLD_SIZE = 96`, `DeterministicRng` (LCG 64-bit), `GameMode` (`SANDBOX`, `JOURNEY`, `STORY`), `GeoFormat` (`VALLEY`, `ARCHIPELAGO`, `HIGHLAND`, `DELTA`), `Season` (`WATERS`, `FLOWERS`, `SUN`, `HARVEST`), `TurnPhase` (`DAWN`, `WORK`, `DISTRIBUTION`, `CLOSING`), `CameraScale` (`ATLAS`, `CITY`, `STREET`, `PERSON`), `DataLens` (6 lentes), `LightMode`, `GraphicsQuality`, `StructureType` (29 obras + 4 monumentos Era 6), `PowerCategory` (`TERRAIN`, `BIOMES`, `CLIMATE`, `PEOPLE`, `DIPLOMACY`), `PowerTool` (com `isCatastrophe` e `isDivineSandboxOnly`), `Vocation`, `ResidentTrait`, `Resident`, `Household`, `NeighborCity`, `MilitarySquad`, `InventionCatalog` (16 invenções), `AudienceCase`, `FirstFloodState`, `ChronicleEntry`, `BranchRecord`, `WorldSnapshot`, `CodexCatalog` e `StoryCatalog` (5 Histórias). |
| `TerrainGenerator.kt` | 314 | Geração procedural determinística do grid `96×96` (`elevation`, `biome`, `moisture`, `fertility`, `riverDepth`, `forestDensity`, `oreRichness`) para os 4 formatos (`VALLEY`, `ARCHIPELAGO`, `HIGHLAND`, `DELTA`) com rios esculpidos e bacias férteis. |
| `WorldFactory.kt` | 389 | Criação de novos mundos customizados (`createCustomWorld`), famílias fundadoras, cidades rivais iniciais e carregamento das 5 Histórias de lançamento (incluindo `F01 — A Primeira Cheia` com Lia Moura e horta baixa em `(44, 48)`). |
| `WorldSimulation.kt` | 1.486 | Motor principal de turno e economia: `computeTaxPreview()`, `advanceTurn()` despachando `stepDawn` (decaimento de timers de fogo/cheia/geada com alocação preguiçosa, recuo da cheia F01, audiências), `stepWork` (produção de comida/madeira/pedra/ferro, construção progressiva, pesca/forja), `stepDistribution` (mercado privado, consumo, tributos com evasão/fiscalização, orçamento público, saúde, felicidade e protestos) e `stepClosing` (avanço de dia/estação/ano, evolução de Eras 1–6, ciclo vital, imigração, integração com `SocietyAndRivalsEngine`). Também contém `applyPowerTool()`, `placeStructure()`, `resolveAudience()`, `decideFirstFlood()` e `performResidentAction()`. |
| `SocietyAndRivalsEngine.kt` | 804 | Motor profundo de sociedade e geopolítica: descoberta das 16 invenções (`tryDiscoverInvention`), evolução de vínculos sociais (`friend`, `mentor`, `partner`, `rival`), casamentos/nascimentos/dinastias, criação de famílias customizadas (`FamilyMemberInput`), IA autônoma dos reinos vizinhos (crescimento, obras, caravanas, relações diplomáticas), despacho e movimentação de `MilitarySquad` e resolução de cercos/tratados. |
| `WorldStorage.kt` | 356 | Camada de persistência 100% offline: `AppPreferences` (18 campos), `SavedWorldSummary`, banco SQLite `mil_margens_index.db` (`worlds`, `branches`, `codex`) + gravação atômica de snapshots `.json.gz` (`.tmp` → `renameTo`) em `filesDir/mil_margens_v2/worlds/`, migração automática de arquivos JSON legados e exportação/importação de backup em string JSON. |

---

### Pacote `com.milmargens.viewmodel` (Estado e Loop de Tempo Real)
- **`GameViewModel.kt` (1.071 linhas)**
  - `AppScreen` (`HOME_HUB`, `GAME_WORLD`), `DockTab` (`MAP`, `POWERS`, `BUILD`, `GOVERNMENT`, `CHRONICLE`) e `MilMargensUiState` (fonte única de verdade imutável exposta via `StateFlow`).
  - **Loop da simulação**: coroutine contínua controlando tick de turno conforme `speedMultiplier` (`1×`, `2×`, `4×`), animação de barcos fluviais (`boats`), limpeza de `vfxEvents` expirados, seguimento suave de morador (`followingResidentId`) e atualização contínua de contexto do `SoundScape`.
  - **Interação de Mapa**: `onTileTappedOrPainted(x, y, isDrag)` roteia inteligentemente entre ordem direta a morador, pintura de poder (com confirmação `pendingCatastrophePower` para catástrofes), construção de obra ou seleção de morador/célula.
  - **Auto-save e Ramificação**: persiste silenciosamente ao pausar/trocar de mundo, cria ramificações instantâneas (`createTimelineBranch`) e alimenta o Comparador A/B.

---

### Pacote `com.milmargens.ui.gl` (Motor 3D OpenGL ES 3.0)
| Arquivo | Linhas | Responsabilidade |
|---|---|---|
| `GlShaderLib.kt` | 614 | Compila e linka 5 programas GLSL ES 3.00: `Sky` (céu atmosférico + estrelas/estação/relâmpago), `Terrain` (curvatura planetária `uPlanetR`, iluminação hemisférica, lanternas dinâmicas `uLanterns[6]`, bordas de território e 6 lentes de dados), `Water` (ondas senoidais animadas, especular solar e reflexo de lanternas), `Instanced` (desenho instanciado de objetos 3D com `matFlag` para albedo/túnica/janela emissiva) e `Particles` (chuva, neve, fumaça, faíscas e VFX de poderes). |
| `GlTerrainChunks.kt` | 476 | `GlTerrainManager`: gera 1 único VBO/IBO unificado para todo o mapa `96×96` (14 floats/vértice = **1 draw call**) e uma malha de água contínua `36×36`. Expõe `smoothedCellHeight()` e `sampleTerrainHeight()` com kernel de 5 pontos idêntico ao da GPU — garantindo que nenhuma casa, árvore ou morador flutue ou afunde. Reconstrói apenas quando `worldId`, `terrainRevision`, `season`, `lens` ou fronteiras mudam. |
| `GlMeshLibrary.kt` | 567 | Constrói na GPU **29 malhas 3D procedurais** (`MeshKind`): praça, casas L1–L3, horta, poço, celeiro, oficina, mercado, forja, pedreira, escola/biblioteca, clínica, taverna, torre/guarda, doca/ponte, farol, grande monumento, andaime, estrada, 3 tipos de árvore, morador, barco, esquadrão, fauna, anel cursor e nuvem. Cada vértice tem 10 floats (`pos3 + norm3 + rgb3 + matFlag1`). |
| `GlCameraController.kt` | 190 | Matemática de câmera orbital isométrica/perspectiva (`update`, `screenToWorldTile` via raycasting iterativo contra `sampleTerrainHeight`, `worldToScreen` para projetar placas de cidades e arcos diplomáticos com precisão de pixel). |
| `MilMargensGlRenderer.kt` | 906 | `GLSurfaceView.Renderer` otimizado para **zero churn de GC**: instância `glCamera` exclusiva da thread GL, todas as uniform locations cacheadas no `onSurfaceCreated`, `FloatArrayBuilder` reutilizável para batches de instancing e partículas, cache de posições de árvores/fauna por `terrainRevision`, rotação orbital suave em `isHomeShowcase` e limitador estável de 30 FPS. |
| `DioramaGlView.kt` | 430 | Composable que envolve `GLSurfaceView` via `AndroidView`, aplica gestos multi-toque (arrasto com `cameraSensitivity` e `invertCameraPan`, pinça de zoom, rotação na Home, pintura contínua ou `tapOnlyPaint`) e desenha sobreposto no Compose `Canvas` as **placas cartográficas diegéticas** (pino de latão, LOD por zoom, nomes em Cinzel/Jakarta) e arcos diplomáticos com suporte a daltonismo Okabe-Ito. |

---

### Pacote `com.milmargens.audio`
- **`SoundScape.kt` (402 linhas)**: Sintetizador PCM 16 kHz em streaming (`AudioTrack`, chunks de 2048 amostras) usando wavetable senoidal pré-computada de 1024 entradas (zero `sin`/`exp` por amostra, ~0,3% de CPU) e pool fixo de 12 vozes. Gera música pentatônica reativa ao zoom, estação, entardecer, festivais e guerra, ambiência de chuva/vento, SFX de ações/poderes/obras e feedback háptico (`VibrationEffect`).

---

### Pacote `com.milmargens.ui.theme` & `com.milmargens.ui.components`
| Arquivo | Linhas | Responsabilidade |
|---|---|---|
| `ui/theme/Color.kt` | 258 | Paletas *Pergaminho & Latão* / *Obsidiana & Latão*, `resolveAtlasColors()` com Okabe-Ito (`DEUTERANOPIA`, `PROTANOPIA`, `TRITANOPIA`) e Alto Contraste |
| `ui/theme/Type.kt` | 163 | Famílias variáveis `CinzelDisplayFamily`, `PlusJakartaSansFamily`, `JetBrainsMonoFamily`, `buildMilTypography()` e `buildMonoTelemetryStyle()` |
| `ui/theme/Theme.kt` | 115 | `MilMargensTheme`, `LocalMilColors`, `LocalTextScale`, `MilTheme.colors` e `MilTheme.mono()` |
| `ui/theme/Strings.kt` | 14 | `AppLanguage`, `LocalAppLanguage` e helper `tr(lang, pt, en)` |
| `ui/components/AtlasDesignSystem.kt` | 744 | Primitivos reutilizáveis do Design System (`AtlasPanel`, `AtlasDialogFrame`, `CompassDivider`, `BrassRibbonButton`, `AtlasSegmentedBar`, `ResourceBadge`, `ResourceStockStrip`, `BrushRadiusDial`, `WaxSealChip`, `VitalBarRow`, `ConfirmSealDialog`, `romanEra`) |
| `ui/components/HomeHubScreen.kt` | 463 | Overlay flutuante transparente da Home sobre o planeta 3D vivo |
| `ui/components/PauseOverlay.kt` | 177 | Menu de pausa integrado com resumo da partida e atalhos rápidos |
| `ui/components/GameHudOverlay.kt` | 1.137 | `TopHudPillBar` (Retrato 2 linhas + Paisagem 1 linha + Modo Contemplação + Popover **Vista**), `FloatingAlertsStack`, `ActiveToolBanner`, `BottomPillDock` e `LandscapeNavRail` |
| `ui/components/PowersSheet.kt` | 254 | Gaveta de Poderes com `BrushRadiusDial` integrado no cabeçalho, 5 categorias e aviso de selo na Jornada |
| `ui/components/BuildSheet.kt` | 327 | Gaveta de Obras com `ResourceStockStrip`, filtro por Eras em algarismos romanos e badges de custo/déficit |
| `ui/components/GovernmentSheet.kt` | 571 | Gaveta de Governo, Impostos com prévia ao vivo, Orçamento, Leis, Constituição, Festivais e Diplomacia (com `ConfirmSealDialog` antes de declarar guerra) |
| `ui/components/ChronicleAndInspector.kt` | 596 | `ResidentInspectorCard` (barras vitais, vocação, ordens diretas, seguir), `ChronicleSheet` (eventos, população, invenções, ramificação) e decretos (`AudienceDialog`, `FirstFloodDialog`, `GoalTipDialog`) |
| `ui/components/AtlasDialogs.kt` | 731 | `DynastyTreeDialog` (árvore genealógica com conectores em latão), `BranchComparatorDialog` (A/B), `StoriesPickerDialog` (5 Histórias), `CodexDialog`, `SavedWorldsDialog` (com confirmação de exclusão) e `SettingsDialog` (4 abas: Visual, Controles, Acessibilidade, Backup) |
| `ui/components/WorldGeneratorDialog.kt` | 379 | Gerador de novos mundos em estilo Carta Náutica com rosa dos ventos, prévia de relevo e controles numéricos |
| `ui/components/FamilyAndResidentDialogs.kt` | 378 | `FamilyCreatorDialog` e `ResidentCustomizeDialog` com seletores nomeados de cor de túnica acessíveis a daltônicos |

---

## 2. Fluxo de Dados e Threading

```text
[Toque / Botão Compose]
        │
        ▼
  GameViewModel (Main Thread / viewModelScope)
   ├── Atualiza WorldSnapshot via WorldSimulation / SocietyAndRivalsEngine (imutável)
   ├── Emite MilMargensUiState via StateFlow ──▶ Compose UI recomposes (HUD, Gavetas, Modais)
   ├── Atualiza AtomicReference<RenderSceneState> ──▶ Thread OpenGL (MilMargensGlRenderer.onDrawFrame)
   ├── Atualiza voláteis em SoundScape ──▶ Coroutine Dispatchers.Default (AudioTrack PCM 16 kHz)
   └── Persiste em background ──▶ WorldStorage (SQLite + .json.gz atômico)
```

### Invariantes Críticas para Não Quebrar Desempenho
1. **Nunca compartilhar `GlCameraController` entre a UI thread e a GL thread**: `DioramaGlView` mantém seu próprio `uiCamera` para raycasting/projeção de rótulos, e `MilMargensGlRenderer` usa seu próprio `glCamera`.
2. **Nunca alocar `ByteBuffer` ou `FloatArray` por frame em `onDrawFrame`**: use `FloatArrayBuilder` e `terrainFloats` pré-alocados.
3. **Incremente `world.terrainRevision`** sempre que alterar `elevation`, `biome`, `moisture`, `fireTimer`, `floodTimer`, `frostTimer` ou `forestDensity` — é essa flag que avisa `GlTerrainManager` para reconstruir o VBO do terreno.

---

## 3. Receitas Rápidas de Extensão

### Como adicionar um novo Poder Divino ou Climático
1. Adicione o item no enum `PowerTool` em `sim/WorldModels.kt` (defina `category`, `isCatastrophe`, `isDivineSandboxOnly`, `namePt/En`, `descPt/En`).
2. Implemente o efeito na grade em `WorldSimulation.applyPowerTool()` (lembre de incrementar `terrainRevision` se alterar o mapa e emitir um `VfxEvent`).
3. Mapeie um ícone Material em `powerIcon()` dentro de `ui/components/PowersSheet.kt`.

### Como adicionar uma nova Obra / Edifício
1. Adicione no enum `StructureType` em `sim/WorldModels.kt` (era, custos de comida/madeira/pedra/ferro/ouro, rótulos PT/EN).
2. Mapeie sua malha 3D em `GlMeshLibrary.meshForStructure()` (ou crie um novo `MeshKind` em `GlMeshLibrary.kt`).
3. Mapeie seu ícone em `structureIcon()` em `ui/components/BuildSheet.kt` e adicione o efeito econômico em `WorldSimulation.kt`.

### Como adicionar uma nova Preferência persistida
1. Adicione o campo com **valor default** em `AppPreferences` (`sim/WorldStorage.kt`) para manter compatibilidade com `prefs.json` existentes.
2. Exponha o controle na aba correspondente de `SettingsDialog` (`ui/components/AtlasDialogs.kt`).
3. Conecte o consumo em `MainActivity.kt`, `GameViewModel.kt` ou `DioramaGlView.kt`.
## Mil Margens 3.0

`WorldSnapshot.gridSize` define o stride de todas as grades. Saves anteriores ao esquema 4 assumem 96 células por lado. O gerador de mapas livres usa 128 por padrão. As cinco histórias usam o mapa clássico, incluindo as células originais de F01.

`SolarClock` usa milissegundos simulados e preserva o instante solar no save. A 1×, um dia leva 900.000 ms. `ResidentAi` e o transporte avaliam o estado a cada quinze minutos do mundo. `WorldSimulation` mantém os checkpoints às 06h, 12h, 18h e 00h. A câmera muda o custo de apresentação dos moradores. As contas, o movimento lógico e os eventos seguem o relógio do mundo.

| Módulo | Responsabilidade |
|---|---|
| `ResidentAi` | Utilidade, deslocamento local, vitais com convalescença durante o repouso, vínculos, memórias e habilidades, preservando ordens diretas do jogador sem interferência das rotinas de Histórias. |
| `CivilizationEngine` | Povos nômades, cidades autônomas com expansão completa por eras (cais, pedreiras, clínicas, escolas, forjas), 4 estilos arquitetônicos (casas e praças 3D distintas), relações, continuidade familiar e administração. |
| `EconomyEngine` | Circuito monetário fechado (folha salarial, consumo cotidiano, tarifas), preço, Gini, estoque e rotas físicas terrestres e marítimas multi-cais. |
| `EcosystemEngine` | Clima regional, biomassa, fauna, poluição, cones vulcânicos 3D com pressão magmática e fumarolas, e propagação do fogo a cada marco. A produção de madeira, peixe e gado usa a biomassa local. |
| `WatershedEngine` | Escoamento de chuva por cotas de relevo. A cobertura florestal reduz a vazão das encostas e protege o solo. A erosão persistida afeta a fertilidade e as cheias na várzea. Saves antigos começam com o solo íntegro. |
| `EconomicAtlas` | Patrimônio residencial agregado em distritos de oito células, corrigido pelo índice de preços. Estoques e falta de rações alimentam as hachuras da lente. |
| `GlTerrainManager` | Setores de 32 células, bordas contínuas, altura para sombras, água e dados cartográficos. Compara as grades imutáveis com o último snapshot consumido pela GL para recuperar setores alterados mesmo quando a thread perde estados intermediários. |

O roteiro canônico continua usando o motor de Histórias e sua economia de distribuição. Os mundos livres e de Jornada integram os novos módulos. O desenvolvimento local pode rodar a suíte com `./gradlew :app:testDebugUnitTest`.
