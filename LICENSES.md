# Auditoria de Licenças e Ativos — Mil Margens (`v2.2.0`)

Última atualização: 29/12/2026

## Bibliotecas e SDKs (Android / Gradle)

Todas as dependências em `app/build.gradle.kts` e `gradle/libs.versions.toml` possuem licenças permissivas comerciais compatíveis com distribuição em lojas:

- **AndroidX Core, Lifecycle, Activity Compose, Jetpack Compose & Material 3 / Icons Extended** — **Apache License 2.0**.
- **Kotlin Standard Library & `kotlinx-serialization-json`** — **Apache License 2.0**.
- **Android OpenGL ES 3.0 / `AudioTrack` / `SQLiteOpenHelper`** — APIs nativas do Android SDK.

## Fontes Tipográficas Embutidas (`app/src/main/res/font/`)

- **Cinzel** (`cinzel.ttf`) — **SIL Open Font License 1.1 (OFL-1.1)**.
- **Plus Jakarta Sans** (`plus_jakarta_sans.ttf`) — **SIL Open Font License 1.1 (OFL-1.1)**.
- **JetBrains Mono** (`jetbrains_mono.ttf`) — **SIL Open Font License 1.1 (OFL-1.1)**.

## Código, Geometria 3D e Áudio

- Todo o código Kotlin (`app/src/main/java/com/milmargens/`), shaders GLSL ES 3.00 (`GlShaderLib.kt`), 29 malhas 3D procedurais (`GlMeshLibrary.kt`), sintetizador de áudio/música (`SoundScape.kt`), textos em `PT-BR`/`EN` e ícone adaptativo (`ic_launcher_foreground.xml` / `img_app_icon_fg_*.jpg`) são originais do projeto *Mil Margens*.
- Nenhuma biblioteca de terceiros não utilizada permanece ativa no APK (`coil-compose` comentada; código legado Godot removido).
