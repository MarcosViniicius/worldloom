# Relatório Final de Qualidade — Mil Margens (`1.0.0-rc1`)

[Plano mestre](PLANO.md) · [Progresso](PROGRESSO.md) · [Matriz Q01–Q22](docs/12-qualidade.md) · [Licenças](LICENSES.md) · [Privacidade](PRIVACIDADE.md)

## Resumo executivo

- **Versão avaliada**: `1.0.0-rc1` (`Godot 4.8.stable.official.6b1d9928d`, `GL Compatibility`).
- **Suíte headless ([run_all.gd](game/tests/run_all.gd))**: valida determinismo, balanço canônico `F01`, mundos gerados em 4 formatos, 8 biomas, poderes em cadeia, economia/impostos com conservação exata de moedas, ciclos de 100 anos em 10 sementes, governos/11 leis/eleições/diplomacia/Paz Dourada, Grandes Monumentos da Era 6, 5 Histórias de lançamento, Genealogia, Comparador A/B, backup JSON e migração `v1 → v2` com proteção contra versões futuras (`format > FORMAT_VERSION`).
- **Internacionalização e documentação**: catálogos `pt_BR.po` e `en.po` com paridade exata de chaves e todos os documentos Markdown sem links quebrados.
- **Dispositivo físico Android (Samsung Galaxy A52s, Android 14)**: APK `builds/android/mil-margens-debug.apk` executado em PT-BR e EN, Tema Claro e Tema Escuro, Entardecer das Lanternas, *Pill Dock*, editor de vales/família, 5 Histórias e Comparador A/B com `0` erros no `logcat`.

## Situação da matriz Q01–Q22

| Grupo | Provas | Situação atual | Observação |
|---|---|---|---|
| **Fundação e toque** | `Q01`–`Q05` | Aprovado parcial | `Q01`/`Q02` e toque/pinça testados em headless + Galaxy A52s; varredura formal completa em paisagem/canhoto e iOS listadas abaixo. |
| **F01 e compreensão** | `Q06` | Pendente | Mecânica `F01` validada em headless e Android; **ensaio presencial com 5 jogadores ainda não realizado**. |
| **Persistência e ramos** | `Q07`, `Q08`, `Q11`, `Q17` | **Aprovado em suíte** | Gravação atômica com SHA-256, lixeira, simulação de falha, ramificação A/B, backup JSON e migração `v1 → v2` + rejeição segura de `format=99`. |
| **Economia e 100 anos** | `Q09`, `Q10`, `Q12`, `Q13`, `Q14`, `Q21`, `Q22` | **Aprovado em suíte** | Conservação exata de moedas, rotas, tutela/herança, protesto/êxodo, eleições/leis, custódia comercial, disputas/Paz Dourada e 100 anos × 10 sementes. |
| **Conteúdo e UI 1.0** | `Q15`, `Q16`, `Q20` | **Aprovado parcial** | 5 Histórias, 4 Monumentos Era 6, genealogia, Tema Escuro, escala `200%` em `320×568` e `accessibility_name` verificados; **revisão manual com TalkBack/VoiceOver pendente**. |
| **Térmica e pacotes loja** | `Q18`, `Q19` | Pendente | **Sessão térmica contínua de 20–30 min em hardware real, pacote Release assinado final e validação iOS em macOS pendentes.** |

## Riscos e pendências antes da publicação em loja

1. **Ensaio térmico `Q18` (30 minutos)** em aparelho Android intermediário sem recarga externa.
2. **Leitura manual em `TalkBack` (Android) e `VoiceOver` (iOS)** + **ensaio `Q06` com 5 pessoas**.
3. **Exportação Release assinada (`Q19`)** com keystore de produção e assinatura iOS em macOS.
4. **Ativos musicais/tipográficos dedicados** (*Source Serif 4 / Source Sans 3* e peças acústicas), caso se decida substituir a fonte padrão e o sintetizador procedural `SoundScape`.
