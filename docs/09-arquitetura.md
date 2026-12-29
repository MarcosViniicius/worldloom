# 09 · Arquitetura — Mil Margens (`v2.2.0`)

Consulte também o mapa arquivo por arquivo em [docs/DEVELOPER_GUIDE.md](DEVELOPER_GUIDE.md).

---

## 1. Arquitetura em Camadas (MVVM Unidirecional)

A aplicação é 100% nativa Android em Kotlin e separa estritamente simulação, apresentação 3D, áudio, persistência e UI:

```text
MainActivity (Edge-to-Edge, BackHandler, Camadas 0–4)
 ├── Camada 0: DioramaGlView (OpenGL ES 3.0 GLSurfaceView + Gestos + Placas Diegéticas)
 │      └── MilMargensGlRenderer ──▶ GlShaderLib · GlTerrainChunks · GlMeshLibrary · GlCameraController
 ├── Camadas 1–4: Jetpack Compose UI (HomeHubScreen, GameHudOverlay, PauseOverlay, Sheets, Dialogs)
 │      └── AtlasDesignSystem + MilMargensTheme (Color, Type, Theme, Strings)
 └── GameViewModel (AndroidViewModel + StateFlow<MilMargensUiState> + Coroutine Loop)
        ├── WorldSimulation & SocietyAndRivalsEngine (simulação determinística pura)
        ├── TerrainGenerator & WorldFactory (geração procedural e 5 Histórias)
        ├── WorldStorage (SQLite mil_margens_index.db + .json.gz atômico)
        └── SoundScape (AudioTrack PCM 16 kHz + VibrationEffect)
```

---

## 2. Modelo de Concorrência e Threading

1. **Main Thread (UI & Compose):** Apenas coleta `uiState` (`collectAsStateWithLifecycle`) e despacha intenções para `GameViewModel`.
2. **Thread OpenGL (`GLSurfaceView`):** Lê o `RenderSceneState` imutável de um `AtomicReference` sem locks bloqueantes, mantendo sua própria instância de `GlCameraController` para eliminar condições de corrida com o raycaster da UI thread.
3. **Thread de Áudio (`Dispatchers.Default`):** `SoundScape` preenche buffers PCM de 2048 amostras em streaming (16 kHz) lendo parâmetros `@Volatile` do mundo.
4. **Persistência:** Escritas atômicas (`.tmp` → `renameTo`) em GZIP e atualizações no SQLite são rápidas e isoladas em `WorldStorage`.

---

## 3. Orçamento Móvel e Otimizações Aplicadas

- **Terreno em 1 Draw Call:** Todo o grid `96×96` é mesclado em um único VBO/IBO (`GlTerrainManager`) reconstruído somente quando `terrainRevision`, `season`, `lens` ou fronteiras mudam.
- **Hardware Instancing:** Edifícios, árvores, moradores, barcos, fauna e esquadrões usam `glDrawElementsInstanced` agrupados por `MeshKind` (29 malhas).
- **Zero Churn de GC:** Buffers off-heap (`FloatArrayBuilder`) são reutilizados a cada quadro; timers de fogo/cheia/geada só copiam arrays na simulação quando há células ativas.
- **Estabilidade Térmica:** Frame pacing travado em 30 FPS na thread GL e pausa automática do loop e do áudio em `MainActivity.onPause()`.
