# 11 · Compilação, APK e Ambiente — Mil Margens (`v2.2.0`)

---

## 1. Requisitos de Ambiente

- **JDK 21** (`sourceCompatibility = JavaVersion.VERSION_21`, `targetCompatibility = JavaVersion.VERSION_21`)
- **Android SDK 36** (`compileSdk = 36`, `targetSdk = 36`, `minSdk = 24`) configurado via variável `ANDROID_SDK_ROOT`
- **Gradle Wrapper** (`./gradlew`, gerenciado pelo repositório em `gradle/wrapper/`)
- **Importante:** Não crie arquivo `local.properties` no ambiente cloud; não modifique `debug.keystore` ou `debug.keystore.base64`.

---

## 2. Comandos de Compilação

```bash
# Compilar APK Debug (rápido, usado para emulador e depuração)
./gradlew :app:assembleDebug
# Saída: app/build/outputs/apk/debug/app-debug.apk

# Compilar APK Release (assinado com debugConfig atual para instalação direta)
./gradlew :app:assembleRelease
# Saída: app/build/outputs/apk/release/app-release.apk

# Compilar Debug + Release em um único comando
./gradlew :app:assembleDebug :app:assembleRelease

# Executar testes unitários JVM (quando adicionados em app/src/test/)
./gradlew :app:testDebugUnitTest
```

---

## 3. Versionamento e Instalação em Dispositivo Físico

- Os metadados de versão ficam em `app/build.gradle.kts`:
  - `applicationId = "com.aistudio.milmargens.vrmkqp"`
  - `versionCode = 13`
  - `versionName = "2.2.0"`
- **Regra de ouro ao distribuir nova versão:** Sempre incremente `versionCode` e rode **ambos** `:app:assembleDebug` e `:app:assembleRelease` para garantir que nenhum APK antigo fique em cache na pasta `app/build/outputs/apk/release/`.
- Antes da publicação oficial na Google Play Store, substitua `signingConfigs.debugConfig` no `buildTypes.release` por uma keystore de produção segura, habilite `isMinifyEnabled = true` e gere o bundle com `./gradlew :app:bundleRelease`.
