# Relatório de Qualidade — Mil Margens (`v3.0.0` · `versionCode = 14`)

[Guia do Desenvolvedor](docs/DEVELOPER_GUIDE.md) · [Progresso](PROGRESSO.md) · [Matriz de Qualidade](docs/12-qualidade.md) · [Licenças](LICENSES.md) · [Privacidade](PRIVACIDADE.md)

---

## Resumo Técnico

- **Versão atual:** `3.0.0` (`versionCode = 14`), `applicationId = com.aistudio.milmargens.vrmkqp`, `minSdk = 24`, `compileSdk/targetSdk = 36`.
- **Arquitetura 3.0 limpa:** 39 arquivos Kotlin em `app/src/main` + suíte JVM automatizada em `app/src/test`, zero código legado.
- **Compilação e Testes:** `:app:testDebugUnitTest`, `:app:assembleDebug` e `:app:assembleRelease` validados no Gradle 9.3.1 / AGP 9.1.1 / Kotlin 2.2.21, além de validação em dispositivo físico Android via ADB preservando saves legados `96×96` (`schemaVersion = 3`).

## Verificações Implementadas na Arquitetura

| Área | Situação | Detalhes |
|---|---|---|
| **Renderização 3D & Fluidez** | **Otimizado** | OpenGL ES 3.0 com 16 setores `32×32` (*dirty chunks*), sombras direcionais de relevo, 4 identidades arquitetônicas (casas e praças), cones vulcânicos 3D, animações procedurais e partículas contextuais sem alocação por frame na thread GL. |
| **Simulação Viva & Economia** | **Validado** | Mapas `128×128` e `96×96`, ciclo solar contínuo de 15 min (`1×..16×`), Utility AI de moradores, civilizações espontâneas, economia fechada com salários/inflação/Gini/caravanas e ecossistema acoplado (biomassa, escoamento, erosão, poluição e vulcões). |
| **UX/UI & Responsividade** | **Concluído** | Design *Atlas Cartográfico Vivo*, Home 3D, Pausa integrada, HUD solar compacto em Retrato/Paisagem (incluindo modo canhoto), Inspetor Universal (morador, família, civilização, fauna, vulcão e transporte), 6+ lentes estratégicas e alvos `>= 48.dp`. |
| **Acessibilidade** | **Implementado** | Perfis daltônicos Okabe-Ito (`DEUTERANOPIA`, `PROTANOPIA`, `TRITANOPIA`), Alto Contraste, `reduceMotion`, `textScale` até `1.35×`, `tapOnlyPaint`, sensibilidade/inversão de câmera e selos `ConfirmSealDialog` para ações destrutivas. |
| **Persistência Offline** | **Implementado** | Índice SQLite (`mil_margens_index.db`) + snapshots `.json.gz` atômicos + upgrade automático de saves legados `96×96` (`schemaVersion < 4`) + ramificação A/B + backup/importação JSON. |
| **Internacionalização** | **Implementado** | 100% bilíngue `PT-BR` e `EN` via `tr(lang, pt, en)` em todos os painéis, inspetores e placas diegéticas 3D. |

## Pendências Recomendadas para Publicação Comercial (Play Store)

1. Configurar keystore de produção externa e ativar `isMinifyEnabled = true` (com regras R8 para `kotlinx.serialization`) antes de subir `.aab` na Google Play Store.
2. Realizar auditoria assistiva completa com leitor de tela TalkBack ativado em diferentes fabricantes.
