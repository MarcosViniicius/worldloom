# Mil Margens

**Caixa de areia viva em 3D (OpenGL ES 3.0), construtor de civilizações ribeirinhas e simulador de dinastias nativo para Android · `v2.2.0` (`versionCode = 13`)**

Esculpa vales, arquipélagos, planaltos e deltas com o dedo, semeie biomas, molde o clima ou invoque catástrofes e acompanhe moradores com nome, vocação, linhagem e invenções evoluírem por **6 Eras** — de casas ribeirinhas de barro até cidades muradas com mercados, forjas, escolas, monumentos monumentais e reinos vizinhos ativos. Ajuste impostos com prévia em tempo real, resolva audiências na praça, negocie tratados ou enfrente cercos, e ramifique a linha do tempo para comparar futuros alternativos **100% offline**.

> **Arquitetura atual (limpa, sem legado):** O protótipo legado em Godot (`game/`) e o antigo renderizador isométrico 2D em Canvas (`ui/diorama/`) foram **completamente removidos**. O repositório contém exclusivamente a aplicação nativa **Android (Kotlin + Jetpack Compose Material 3 + OpenGL ES 3.0)** em `app/`.

---

## Visão Geral da Stack

| Camada | Tecnologia | Observações |
|---|---|---|
| **Plataforma** | Android Nativo (`minSdk 24`, `compileSdk 36`, `targetSdk 36`) | `applicationId = com.aistudio.milmargens.vrmkqp` · `namespace = com.milmargens` |
| **Linguagem & Build** | Kotlin `2.2.21` · AGP `9.1.1` · Gradle Kotlin DSL (Java 21) | Version Catalog em `gradle/libs.versions.toml` |
| **Interface (UI)** | Jetpack Compose (BOM `2025.05.01`) · Material 3 · *Atlas Cartográfico Vivo* | `enableEdgeToEdge()`, Retrato & Paisagem, Modo Canhoto, Daltons Okabe-Ito, Alto Contraste |
| **Tipografia Embutida** | `Cinzel` (display) · `Plus Jakarta Sans` (UI) · `JetBrains Mono` (telemetria) | Fontes `.ttf` locais em `app/src/main/res/font/` com pesos variáveis |
| **Motor Gráfico 3D** | **OpenGL ES 3.0** (`GLSurfaceView`) com curvatura planetária | Terreno unificado em 1 draw call, água animada, 29 malhas 3D instanciadas por hardware, clima/ciclo solar |
| **Simulação** | Motor determinístico em Kotlin puro (`96×96` células, 4 fases/dia) | Economia, impostos, 6 Eras, 16 invenções, vínculos sociais, dinastias, reinos rivais e esquadrões |
| **Áudio & Háptico** | `SoundScape` — sintetizador PCM 16 kHz em streaming (`AudioTrack`) | Wavetable senoidal, música pentatônica adaptativa, ambiência climática e `VibrationEffect` |
| **Persistência** | 100% Offline: SQLite (`mil_margens_index.db`) + snapshots JSON GZIP atômicos | Índice instantâneo, ramificação e Comparador A/B, Códice permanente, Backup/Importação JSON |
| **Idiomas** | Português (Brasil) e Inglês (`PT-BR` / `EN`) | Alternância instantânea em tempo de execução |

---

## Como Compilar e Gerar APKs

Requisitos: **JDK 21** e **Android SDK (`ANDROID_SDK_ROOT`)** configurado. Não crie `local.properties` no ambiente cloud.

```bash
# 1. Compilar APK de Debug (usado no emulador / testes rápidos)
./gradlew :app:assembleDebug
# Saída: app/build/outputs/apk/debug/app-debug.apk

# 2. Compilar APK de Release (assinado com debugConfig de desenvolvimento)
./gradlew :app:assembleRelease
# Saída: app/build/outputs/apk/release/app-release.apk

# 3. Compilar ambos de uma vez
./gradlew :app:assembleDebug :app:assembleRelease
```

> **Instalação em dispositivo físico:** Certifique-se de instalar sempre o APK gerado em `app/build/outputs/apk/release/app-release.apk` (ou `debug/app-debug.apk`) da versão atual (`v2.2.0`, `versionCode 13`). Como o `versionCode` foi incrementado (`11 → 12 → 13`), a instalação atualiza diretamente instalações anteriores com a mesma assinatura.

---

## Mapa Completo da Documentação

| Quero entender ou fazer | Documento |
|---|---|
| **Guia Completo do Desenvolvedor (100% dos 30 arquivos Kotlin, fluxos, OpenGL, simulação e extensões)** | **[docs/DEVELOPER_GUIDE.md](docs/DEVELOPER_GUIDE.md)** |
| Sistema Visual *Atlas Cartográfico Vivo*, tokens, cores Okabe-Ito, tipografia e componentes | [DESIGN.md](DESIGN.md) |
| Arquitetura de camadas, fluxo de estado, threading GL↔UI e orçamento móvel | [docs/09-arquitetura.md](docs/09-arquitetura.md) |
| Esquema de dados, `WorldSnapshot`, SQLite, GZIP atômico e backup JSON | [docs/10-dados.md](docs/10-dados.md) |
| Compilação, assinatura, geração de APK/AAB e troubleshooting | [docs/11-compilacao.md](docs/11-compilacao.md) |
| Histórico real de entregas (`M0` → `v2.2.0`), limpeza de legado e pendências | [PROGRESSO.md](PROGRESSO.md) |
| Plano mestre e próximas evoluções sugeridas (`v2.3+`) | [PLANO.md](PLANO.md) |
| Regras de contribuição para desenvolvedores e agentes | [AGENTS.md](AGENTS.md) |
| Matriz de qualidade e relatório técnico atual | [RELATORIO_QUALIDADE.md](RELATORIO_QUALIDADE.md) · [docs/12-qualidade.md](docs/12-qualidade.md) |
| Decisões arquiteturais e histórico de migração (Godot → Android Nativo) | [docs/13-decisoes.md](docs/13-decisoes.md) |
| Especificações de domínio (mecânicas, biomas, sociedade, economia, governo e crônicas) | [01 · Experiência](docs/01-experiencia.md) · [02 · Mundo](docs/02-mundo.md) · [03 · Pessoas](docs/03-pessoas.md) · [04 · Cidades](docs/04-cidades.md) · [05 · Governo](docs/05-governo.md) · [06 · Crônicas](docs/06-cronicas.md) · [07 · Arte](docs/07-arte.md) · [08 · Interface](docs/08-interface.md) |
| Licenças de bibliotecas/fontes e Política de Privacidade Offline | [LICENSES.md](LICENSES.md) · [PRIVACIDADE.md](PRIVACIDADE.md) |
