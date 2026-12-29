# Relatório de Qualidade — Mil Margens (`v2.2.0` · `versionCode = 13`)

[Guia do Desenvolvedor](docs/DEVELOPER_GUIDE.md) · [Progresso](PROGRESSO.md) · [Matriz de Qualidade](docs/12-qualidade.md) · [Licenças](LICENSES.md) · [Privacidade](PRIVACIDADE.md)

---

## Resumo Técnico

- **Versão atual:** `2.2.0` (`versionCode = 13`), `applicationId = com.aistudio.milmargens.vrmkqp`, `minSdk = 24`, `compileSdk/targetSdk = 36`.
- **Base limpa:** 30 arquivos Kotlin (~15.636 linhas), zero código legado (Godot `game/` e renderizador 2D `ui/diorama/` removidos, dependência `coil-compose` comentada, fontes/imagens mortas removidas).
- **Compilação verificada:** `:app:assembleDebug` e `:app:assembleRelease` compilando limpos sem erros no Gradle Kotlin DSL / AGP 9.1.1 / Kotlin 2.2.21.

## Verificações Implementadas na Arquitetura

| Área | Situação | Detalhes |
|---|---|---|
| **Renderização 3D & Fluidez** | **Otimizado** | OpenGL ES 3.0 em superfície única persistente, terreno 1 draw call, hardware instancing, zero alocação por frame na thread GL, uniform cache, `glCamera` isolada, frame pacing 30 FPS. |
| **UX/UI & Responsividade** | **Concluído** | Design *Atlas Cartográfico Vivo*, Home 3D interativa, Menu de Pausa integrado, HUD compacto sem cortes em Retrato/Paisagem, Modo Contemplação, modo canhoto (Retrato e Paisagem), `48.dp` touch targets e `testTag` nos controles primários. |
| **Acessibilidade** | **Implementado** | Perfis daltônicos Okabe-Ito (`DEUTERANOPIA`, `PROTANOPIA`, `TRITANOPIA`), Alto Contraste, `reduceMotion`, `textScale` até `1.35×`, `tapOnlyPaint`, sensibilidade/inversão de câmera e selos `ConfirmSealDialog` para ações destrutivas. |
| **Persistência Offline** | **Implementado** | Índice SQLite (`mil_margens_index.db`) + snapshots `.json.gz` atômicos + ramificação e Comparador A/B + backup/importação JSON + `ignoreUnknownKeys = true`. |
| **Internacionalização** | **Implementado** | 100% bilíngue `PT-BR` e `EN` via `tr(lang, pt, en)` com troca imediata em runtime. |

## Pendências Recomendadas para Futuros Releases (Play Store)

1. Adicionar testes unitários JVM em `app/src/test/` para `WorldSimulation`, `SocietyAndRivalsEngine` e `WorldStorage`.
2. Configurar keystore de produção externa e ativar `isMinifyEnabled = true` (com regras R8 para `kotlinx.serialization`) antes de subir `.aab` na Google Play Store.
3. Realizar bateria manual de 30 minutos de teste térmico e leitura completa com TalkBack em dispositivo físico intermediário.
