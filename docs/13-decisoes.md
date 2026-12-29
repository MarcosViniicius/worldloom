# 13 · Decisões Arquiteturais (ADR) — Mil Margens

Registro conciso das principais decisões técnicas que definem a arquitetura atual (`v2.2.0`).

---

### ADR-01 · Migração Definitiva de Godot para Android Nativo (Kotlin + Compose + OpenGL ES 3.0)
- **Contexto:** O projeto iniciou com um protótipo conceitual em Godot (`game/`), porém a distribuição nativa Android, acessibilidade Material 3, tamanho de APK, integração com teclado/rotacionamento e produtividade em Kotlin motivaram a reescrita completa em Android nativo.
- **Decisão:** Adotar exclusivamente Kotlin + Jetpack Compose + OpenGL ES 3.0 nativo em `app/` e remover permanentemente `game/`, `.github/workflows/godot.yml` e o protótipo intermediário 2D `ui/diorama/`.
- **Consequência:** Codebase unificada (~15,6 mil linhas em 30 arquivos), zero runtime externo pesado e controle total sobre GPU, áudio e memória.

### ADR-02 · OpenGL ES 3.0 com Superfície Única Persistente e Zero GC Churn
- **Contexto:** Telas separadas para Home e Partida causavam recriação de contexto OpenGL e telas pretas; alocações de `FloatBuffer` por frame causavam travamentos em celulares intermediários.
- **Decisão:** Manter uma única `DioramaGlView` na camada 0 de `MainActivity`, usar `glCamera` exclusiva da thread GL, unificar o terreno em 1 draw call, instanciar 29 malhas por hardware, reutilizar buffers off-heap e travar o pacing em 30 FPS.

### ADR-03 · Persistência 100% Offline (SQLite + Snapshots GZIP Atômicos)
- **Contexto:** O jogador precisa listar dezenas de mundos, ramificar futuros e comparar linhas do tempo instantaneamente sem depender de nuvem ou login.
- **Decisão:** Indexar metadados/ramos/Códice no SQLite (`mil_margens_index.db`) e armazenar cada `WorldSnapshot` como JSON GZIP gravado atomicamente via `.tmp` → `renameTo()`.

### ADR-04 · Áudio Procedural em Streaming (`SoundScape`) sem Arquivos MP3 Pesados
- **Contexto:** Faixas de áudio estáticas incham o APK e não reagem dinamicamente ao zoom, estação, chuva, festival ou guerra.
- **Decisão:** Sintetizar áudio em streaming 16 kHz via `AudioTrack` com wavetable senoidal pré-computada (~0,3% CPU) e pool fixo de 12 vozes.

### ADR-05 · Design System *Atlas Cartográfico Vivo* com Fontes Locais e Okabe-Ito
- **Contexto:** Interfaces geradas com fontes padrão e gradientes genéricos quebravam a imersão e tinham problemas de contraste/daltonismo.
- **Decisão:** Embutir `Cinzel`, `Plus Jakarta Sans` e `JetBrains Mono` em `res/font/`, centralizar primitivos em `AtlasDesignSystem.kt`, suportar perfis Okabe-Ito + Alto Contraste e exigir confirmação em lacre (`ConfirmSealDialog`) para ações destrutivas.
