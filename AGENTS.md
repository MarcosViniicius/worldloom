# Guia para Desenvolvedores e Agentes — Mil Margens

Este documento define as convenções de engenharia, fronteiras de módulos e regras operacionais para trabalhar no repositório **Mil Margens** (`v2.2.0+`, aplicação 100% nativa Android em Kotlin, Jetpack Compose e OpenGL ES 3.0).

> **Histórico:** O protótipo legado em Godot (`game/`) e o renderizador isométrico 2D antigo (`ui/diorama/`) foram removidos definitivamente. Toda evolução ocorre exclusivamente em `app/`.

---

## 1. Antes de Alterar o Código

1. Leia [README.md](README.md), [docs/DEVELOPER_GUIDE.md](docs/DEVELOPER_GUIDE.md) e [PROGRESSO.md](PROGRESSO.md) para entender o estado atual dos 30 arquivos Kotlin.
2. Ao mexer em qualquer tela, painel, diálogo ou cor, consulte [DESIGN.md](DESIGN.md) e reutilize os primitivos de `ui/components/AtlasDesignSystem.kt` e tokens de `MilTheme.colors` (nunca hardcode cores hex fora do tema ou dados de túnica/facção).
3. Respeite as fronteiras entre **Simulação pura** (`sim/`), **Orquestração** (`viewmodel/`), **Motor 3D** (`ui/gl/`), **Áudio** (`audio/`) e **Interface** (`ui/components/` + `ui/theme/`).

---

## 2. Fronteiras de Módulos

| Pacote (`com.milmargens.*`) | Responsabilidade | Regra de ouro |
|---|---|---|
| `sim/` | Modelos imutáveis (`WorldSnapshot`), gerador procedural (`TerrainGenerator`), fábrica (`WorldFactory`), motor econômico/climático (`WorldSimulation`), sociedade/rivais (`SocietyAndRivalsEngine`) e persistência (`WorldStorage`). | **Zero dependência de Compose ou OpenGL.** Exceto `WorldStorage` (que usa `Context`/SQLite), todo `sim/` deve permanecer puro e determinístico via `DeterministicRng`. |
| `viewmodel/` | `GameViewModel` (`AndroidViewModel`), loop de tempo real (`MutableStateFlow<MilMargensUiState>`), dispatch de comandos, gerenciamento de diálogos, câmera, ramificações e integração com `SoundScape` e `WorldStorage`. | Nunca bloquear a Main Thread com I/O de disco ou reconstruções pesadas; manter o estado imutável e previsível. |
| `ui/gl/` | Pipeline OpenGL ES 3.0: shaders GLSL (`GlShaderLib`), terreno + água (`GlTerrainChunks`), 29 malhas procedurais (`GlMeshLibrary`), câmera/raycasting (`GlCameraController`), renderer sem churn de GC (`MilMargensGlRenderer`) e bridge Compose + gestos + placas cartográficas (`DioramaGlView`). | **Zero alocação por frame na thread GL.** Cachear `glGetUniformLocation`, reutilizar `FloatArrayBuilder`/buffers off-heap e manter `glCamera` exclusivo da thread GL (sem race condition com a UI). |
| `ui/theme/` | Paletas Pergaminho & Latão / Obsidiana & Latão + perfis daltônicos Okabe-Ito + Alto Contraste (`Color.kt`), tipografia variável (`Type.kt`), `MilMargensTheme` (`Theme.kt`) e helper bilíngue `tr()` (`Strings.kt`). | Todo texto visível ao usuário deve existir em **PT-BR e EN** na mesma entrega. |
| `ui/components/` | Design system reutilizável (`AtlasDesignSystem.kt`), Home 3D flutuante (`HomeHubScreen.kt`), Pausa (`PauseOverlay.kt`), HUD compacto (`GameHudOverlay.kt`), gavetas (`PowersSheet`, `BuildSheet`, `GovernmentSheet`, `ChronicleAndInspector`) e modais (`AtlasDialogs`, `WorldGeneratorDialog`, `FamilyAndResidentDialogs`). | Alvos de toque mínimos de **48.dp**, suporte a **Retrato e Paisagem** (incluindo modo canhoto), `testTag` em controles primários e `ConfirmSealDialog` para ações destrutivas. |
| `audio/` | `SoundScape` — streaming PCM 16 kHz sem alocação + hápticos nativos. | Sempre pausar/retomar no ciclo de vida (`onPause`/`onResume` de `MainActivity`). |

---

## 3. Regras Críticas de Build e Assinatura

- **NUNCA modifique ou apague** `debug.keystore`, `debug.keystore.base64` nem os blocos `signingConfigs` / `signingConfig` em `app/build.gradle.kts` (quebra a atualização de APKs já instalados).
- **NUNCA altere** `namespace` (`com.milmargens`) ou `applicationId` (`com.aistudio.milmargens.vrmkqp`) sem pedido explícito.
- **NUNCA crie** `local.properties` no ambiente cloud.
- **NUNCA execute** `./gradlew clean` sem necessidade extrema (invalida cache incremental).
- **Sempre atualize ambos os APKs** ao preparar uma nova versão instalável: incremente `versionCode`/`versionName` em `app/build.gradle.kts` e compile tanto `:app:assembleDebug` quanto `:app:assembleRelease`.

---

## 4. Critério de Conclusão por Tarefa

- [ ] Código compila limpo com `./gradlew :app:assembleDebug` (e `:app:assembleRelease` em entregas de versão).
- [ ] Todo novo texto está em **PT-BR e EN**; cores respeitam Tema Claro, Tema Escuro, Perfis Okabe-Ito e Alto Contraste.
- [ ] Alterações no `WorldSnapshot` preservam compatibilidade retroativa com JSONs antigos (`ignoreUnknownKeys = true` + valores default em propriedades novas).
- [ ] Alterações visuais respeitam Retrato, Paisagem, Modo Canhoto, `reduceMotion` e `textScale` até `1.35f`.
- [ ] Documentação impactada (`docs/DEVELOPER_GUIDE.md`, `PROGRESSO.md`, `DESIGN.md`) foi atualizada no mesmo commit.
