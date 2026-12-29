# Progresso e passagem de trabalho

[Plano](PLANO.md) · [Sistema visual](DESIGN.md) · [Colaboração](AGENTS.md) · [Provas Q01–Q22](docs/12-qualidade.md)

**Posição em 29/12/2026** — candidato `1.0.0-rc1`. Além da Primeira Cheia (`F01`), do editor nos 4 formatos, do Mundo Vivo (`M5–M7`) e de governo/diplomacia (`M8`), o núcleo agora inclui **M9** completo em mecânicas/UI (`ui_style.gd`, 4 Monumentos da Era 6 incluindo `monumental_bridge`, **5 Histórias de lançamento**, **Árvore genealógica** `dynasty_tree.gd`, **Comparador A/B**, iluminação **Entardecer das Lanternas**, **Tema Escuro**, escala de texto até **200%**, sintetizador procedural `sound_scape.gd`, háptica, exportação manual JSON e `LICENSES.md`) e **M10.1/M10.3** (esquema `v2` com migração `v1 → v2` `Q17`, [PRIVACIDADE.md](PRIVACIDADE.md) e [RELATORIO_QUALIDADE.md](RELATORIO_QUALIDADE.md)).

## Como ler o progresso

Uma caixa marcada (`[x]`) registra entrega concluída e verificada com evidência. Código já adiantado no repositório que ainda aguarda parte da matriz de provas permanece em andamento com estado real descrito abaixo. Não converter contagem de itens em percentual de jogo pronto.

| Marco | Estado atual | Evidência necessária para fechar |
|---|---|---|
| M0 · Especificação e Expansão | **Entregue** | Índice, 13 guias, `DESIGN.md` v2.0, decisão `D09` e contratos alinhados |
| M1 · Fundação móvel | Verificada em Android | `Q01` e `Q02` parciais aprovados em Android. iOS e testes de leitores de tela pendentes. |
| M2 · Diorama e toque | Implementado, provas parciais | 4 escalas, pinça, seleção e seguimento. Compatibility mantido após ensaio físico. `Q03` completo pendente. |
| M3 · Núcleo determinístico | Em andamento (código F01 ativo) | `valley_terrain.gd`, `first_flood.gd`, `flood_provisions.gd` e `flood_archive.gd` testados em `run_all.gd`; falta generalizar estrutura para M5+ |
| M4 · A primeira cheia | Jogável, provas parciais | 12 moradores visíveis, intervenção, inspeção da horta, resumo e repetição. Ensaio formal `Q06` e aquecimento `Q18` pendentes. |
| M5 · Caixa de areia, poderes e famílias | Implementado, prova física pendente | `LivingWorld`, *Pill Dock*, poderes M5.2 (`Q20`), parcerias/irmandade, múltiplas famílias, lixeira (`Q07`, `Q08`) e 244 verificações headless aprovadas. Pendente ensaio físico no APK 0.8.0. |
| M6 · Economia viva, impostos e eras (MVP) | Implementado, provas físicas pendentes | `CityEconomy`, `CityGovernment`, Eras 1–4, fila com rotas (`Q10`), mercado, evolução Nv.1–3, sliders fiscais (`Q21`), lentes, audiências e ramificação (`Q11`). Pendente sessão térmica 20 min (`Q18`). |
| M7 · Gerações, saúde, maestria e catástrofes | Implementado, prova física pendente | 4 formatos geográficos, 8 biomas, fauna, meteorito/tremor/geada, Eras 5–6, `CodexStore`, tutela/herança (`Q09`) e simulação 100 anos × 10 sementes (`Q12`). Pendente validação física. |
| M8 · Governos, festivais, diplomacia e conflitos | Implementado, prova física pendente | `CityDiplomacy`, 4 regimes, eleições (`Q13`), 11 leis, rotas/custódia (`Q14`), disputas/Paz Dourada (`Q22`) e controles no *Pill Dock*. |
| M9 · Monumentos, acabamento visual e som | Implementado (provas parciais) | `river_academy` (Era 6), lanternas emissivas, Comparador A/B, 5 Histórias (`Q15`), Tema Escuro, UI `ui_style.gd` e backup JSON/licenças (`Q16`) aprovados no headless e Android debug. Áudio/fontes externas e `TalkBack`/`VoiceOver` manuais pendentes. |
| M10 · Validação térmica e candidato 1.0 | Em andamento (`1.0.0-rc1`) | `Q17` (migração `v1 → v2` e rejeição futura) aprovado no headless. Pendentes bateria térmica `Q18` (30 min), pacote Release assinado (`Q19`) e iOS. |

## Lista rastreável de entregas

### M0 · Especificação e Expansão Interativa
- [x] M0.1 — Pesquisa de referências, conceito ribeirinho original, motor e limites de escopo.
- [x] M0.2 — Calendário, sistemas sociais, econômicos, políticos e caso canônico F01.
- [x] M0.3 — Direção visual, arte 3D, áudio, toques, idiomas e duas orientações.
- [x] M0.4 — Arquitetura modular, persistência atômica, compilação, testes e regras de colaboração.
- [x] M0.5 — **Expansão de amplitude e UI moderna (`D09`):** 7 gavetas de poderes (estilo WorldBox ampliado), 8 biomas, evolução gradual em 6 Eras + Códice, sliders de impostos (`0%–40%`), orçamento e mercado privado, evolução residencial (Nv.1–3), audiências interativas, festivais, saúde/clínica, diplomacia/conflitos e redesign tátil (`DESIGN.md` v2.0 + wireframes em `08-interface.md`).

### M1 · Fundação móvel
- [x] M1.1 — Projeto Godot 4.8 em `game/`, cena 3D inicial, regras de versionamento e importação limpa.
- [x] M1.2 — Relógio de turnos, pausa ao suspender app, tema claro, PT-BR e EN com preferência local e área segura adaptativa.
- [x] M1.3 — Executor headless (`game/tests/run_all.gd`), verificações automatizadas aprovadas, saída `1` em `--verify-failure` e workflow CI definido.
- [x] M1.4 — Perfil Android Debug exportado e APK testado via Wi-Fi em Samsung Galaxy A52s (Android 14).
- [ ] M1.5 — Validar exportação iOS em Mac/iPhone físico e registrar leitura inicial com TalkBack e VoiceOver.

### M2 · Diorama vivo e toque fluido
- [ ] M2.1 — Consolidar curva do rio, ponte, casas, hortas, celeiro, cais e Lia com materiais e escala definitiva (base ativa em `river_study.gd` e `lia_actor.gd`).
- [ ] M2.2 — Fechar câmera em 4 escalas, pinça ancorada, botões alternativos, desambiguação de alvos próximos e seguimento (`Q03`).
- [ ] M2.3 — Concluir comparação `Compatibility` vs `Mobile` em aparelho real e arquivar capturas finais PT-BR/EN em retrato e paisagem.

### M3 · Núcleo determinístico reproduzível
- [ ] M3.1 — Consolidar relógio, comandos idempotentes, fluxos RNG separados, IDs monotônicos e gerador reproduzível (`turn_clock.gd`, `valley_terrain.gd`).
- [ ] M3.2 — Fechar entidades de lares, rotas, produção, reserva e conciliação de F01 (`first_flood.gd`, `flood_provisions.gd`) preparando extensão para múltiplos recursos.
- [x] M3.3 — Instantâneo JSON, restauração no meio do dia, rotação com SHA-256 e equivalência em 1×, 2× e 4× para o cenário F01.

### M4 · A primeira cheia (Fatia vertical inicial)
- [x] M4.1 — Exibir os 12 moradores dos 3 lares, estados visuais da cheia na horta baixa e entregas físicas entre celeiro e casas.
- [ ] M4.2 — Refinar cartão moderno de decisão (abrir reserva, manter fechada, delegar), inspeção visual da causa e resumo fiel ao balanço F01.
- [ ] M4.3 — Integrar introdução dispensável, reinício rápido e aprovar ensaio de compreensão com 5 pessoas (`Q06`) e aquecimento preliminar (`Q18`).

### M5 · Caixa de areia, poderes do criador e famílias
- [x] M5.1 — *Pill Dock* moderno (`pill_dock.gd`), folhas deslizantes adaptativas, gerador com prévia, pincéis de Geografia, Água e 8 Biomas com prévia segura e conversão para Mundo Vivo.
  - [x] Semente editável, vista 2D, raios de 0, 1, 3, 5 e 9 células, abas de terreno, biomas e vila, mudança de altura e nivelamento, máscara de lotes protegidos e visualização 3D a partir da mesma grade.
- [x] M5.2 — Poderes climáticos e humanos iniciais (Chuva Fértil, Sol Dourado, Seca, Cheia, Raio, Inspirar, Curar e Dar Ordem Direta) com VFX leves em pool (`power_vfx.gd`) e bateria `Q20`.
- [x] M5.3 — Criador de Famílias com parcerias, irmandade, sorteio, múltiplas famílias na simulação, favoritos, biblioteca com duplicação, lixeira e testes de falha de escrita (`Q07`, `Q08`).

### M6 · Economia viva, impostos, obras e eras iniciais (MVP Ampliado)
- [x] M6.1 — Construção livre de obras (`city_economy.gd`), fila com prioridades e verificação de rota, estorno em cancelamento/demolição, gestor automático e progressão das **Eras 1 a 4** (`Q10`).
- [x] M6.2 — Moeda circulante com conservação exata, Mercado Local, evolução autônoma das casas (Nv.1→3), painel de Impostos com sliders (`0%–40%`) e prévia ao vivo, protestos e êxodo fiscal (`Q21`).
- [ ] M6.3 — **Lentes Visuais do Mapa**, primeiras **Audiências na Praça** e ramificação de futuros implementadas (`Q11`); pendente ensaio térmico offline de 20 minutos em aparelho físico (`Q18`).

### M7 · Gerações, saúde, maestria, 8 biomas e grandes catástrofes
- [x] M7.1 — Ciclo de vida com envelhecimento, nascimentos, Clínica, Escola/Maestria, tutela de órfãos e herança com conservação monetária (`Q09`).
- [x] M7.2 — 4 formatos geográficos (`Vale`, `Arquipélago`, `Planalto`, `Delta`), 8 biomas, fauna/polinizadores/pragas, incêndio, geada, tremor de terra, Meteorito de Minério, Eras 5–6 e `CodexStore`.
- [x] M7.3 — Simulação headless de 100 anos em 10 sementes (`Q12`) aprovada com invariantes conservados, Eras 5–6 alcançadas e save compacto (< 128 KB).

### M8 · Governos, festivais, diplomacia e conflitos
- [x] M8.1 — 4 regimes políticos, eleições com quórum e desempate, 11 leis municipais, expiração automática de audiências e Festivais na Praça (`Q13`).
- [x] M8.2 — Múltiplas cidades vizinhas (`city_diplomacy.gd`), rotas comerciais com custódia monetária segura, estorno único em ruptura e alianças (`Q14`).
- [x] M8.3 — Disputas de fronteira, bloqueio fluvial, guarda municipal, abrigo civil sem perda de lares e poder/chave de **Paz Permanente / Paz Dourada** (`Q22`).

### M9 · Monumentos, acabamento visual, áudio reativo e histórias
- [x] M9.1 — Construir os **4 Grandes Monumentos da Era 6** (`floodgate`, `lighthouse`, `river_academy`, `monumental_bridge`), **Árvore genealógica** (`dynasty_tree.gd`), **Comparador A/B de futuros** (`branch_comparator.gd`) e as **5 Histórias de lançamento** (`launch_stories.gd`, `story_picker.gd`) com provas headless (`Q15`) e ensaio em Android.
- [x] M9.2 — Ciclo de entardecer com lanternas emissivas (`generated_valley.gd`, `river_study.gd`), sintetizador sonoro procedural (`sound_scape.gd`) e háptica, *Reduzir movimento*, **Tema Escuro** (`ui_style.gd`) e redesign completo da UI (fontes externas *Source Serif 4 / Source Sans 3* opcionais ainda usando fonte padrão do motor).
- [x] M9.3 — Escala de texto até `200%` em `320×568` e nomes semânticos (`Q16` automatizado), exportação/importação manual JSON (`flood_archive.gd`) e auditoria em [LICENSES.md](LICENSES.md) (`TalkBack`/`VoiceOver` manuais nas lacunas).

### M10 · Validação térmica e candidato 1.0
- [x] M10.1 — Esquema `FORMAT_VERSION := 2` congelado com migração automática `v1 → v2`, rejeição não destrutiva de versões futuras (`Q17`) e [PRIVACIDADE.md](PRIVACIDADE.md).
- [ ] M10.2 — Executar bateria térmica de 30 minutos (`Q18`) e regressão completa com pacotes Release assinados Android e iOS (`Q19`).
- [x] M10.3 — Relatório de qualidade e limitações conhecidas arquivado em [RELATORIO_QUALIDADE.md](RELATORIO_QUALIDADE.md) (decisão final de loja condicionada a `Q06`, `Q18` e `Q19`).

## Registro de entregas

| Data | Item e responsável | Evidência | Próximo passo imediato |
|---|---|---|---|
| 29/12/2026 | `M0.1–M0.4` · Especificação base | Estrutura inicial do repositório e índice documental | Iniciar fundação móvel M1. |
| 29/12/2026 | `M1.1–M1.4` + adiantamento `M2–M4` · Codex | Projeto Godot 4.8 em `game/`, testes em `game/tests/run_all.gd`, APK `builds/android/mil-margens-debug.apk` validado em Galaxy A52s e protótipo de câmera/Lia/F01 | Fechar provas formais de M2–M4 antes de abrir o *Pill Dock* e poderes de M5. |
| 29/12/2026 | `M0.5` · Expansão de escopo e UI moderna (`D09`) · Antigravity | Atualização sincronizada de `README.md`, `PLANO.md`, `DESIGN.md` (v2.0), `PROGRESSO.md` e `docs/01`–`13` sem quebrar contratos de F01 nem código existente em `game/` | Concluir `M2.2/M2.3`, `M3.3` e `M4.1–M4.3` (ou iniciar prototipação do *Pill Dock* e gavetas de M5 após fechar a fatia M4). |
| 29/12/2026 | `M5–M7` · Mundo vivo, economia, Eras 1–6 e 100 anos · Antigravity | `living_world.gd`, `city_economy.gd`, `city_government.gd`, `codex_store.gd`, `power_vfx.gd`, `pill_dock.gd`, lixeira e 4 formatos em `valley_terrain.gd`; `244` checks headless (`Q07–Q12`, `Q20`, `Q21`), `300` chaves PT-BR/EN e APK `0.8.0` exportado. | Validar o APK `0.8.0` em Android físico (`Q18`, toque/VFX) e avançar para **M8** (4 regimes, eleições, 11 leis, diplomacia entre múltiplas cidades, alfândega e conflitos/Paz Dourada). |
| 29/12/2026 | `M8.1–M8.3` · Regimes, 11 leis, diplomacia e conflitos · Antigravity | `city_diplomacy.gd`, `city_government.gd`, `living_world.gd`, `pill_dock.gd` (`Q13`, `Q14`, `Q22`), `318` chaves PT-BR/EN e APK `0.9.0` exportado. | Validar APK `0.9.0` em Android físico (`Q18`) e avançar para **M9** (Monumentos em escala final, comparador visual A/B, áudio reativo, tema Escuro e 5 Histórias). |
| 29/12/2026 | Redesign UI + `M9.1–M9.3` + `M10.1/M10.3` (`1.0.0-rc1`) · Antigravity | `ui_style.gd`, UI redesenhada, 4 Monumentos Era 6, `dynasty_tree.gd`, `sound_scape.gd`, `launch_stories.gd`, `branch_comparator.gd`, Tema Escuro + Entardecer das Lanternas, escala `200%`, backup JSON, migração `v1 → v2` (`Q17`), `LICENSES.md`, `PRIVACIDADE.md`, `RELATORIO_QUALIDADE.md` e suíte headless/Android validadas. | Fechar ensaios presenciais/físicos finais (`Q06`, `Q18` 30 min, `TalkBack`, pacote Release `Q19`). |

### Evidência técnica preservada da fundação e protótipo atual
- **Q01 e Q02 parciais (Android físico)** — Godot `4.8.stable.official.6b1d9928d` no Windows e Samsung Galaxy A52s (Android 14, Adreno 642L, `Compatibility`), troca imediata PT-BR/EN persistida, pausa ao minimizar, rotação preservando estado e APK local gerado em `builds/android/mil-margens-debug.apk`.
- **Suíte automatizada em `game/tests/run_all.gd`** — cobre relógio em `1×/2×/4×`, gerador de 100 sementes conectadas, balanço determinístico dos 6 dias + recuperação no dia 7 de `F01`, round-trip de instantâneo JSON, enquadramento mínimo `320×568` / `568×320` com alvos `≥ 48` dp, toque/seguimento de Lia, pinça ancorada e ciclo jogável da Primeira Cheia.
- **Renderizadores Android** — no mesmo diorama inicial do M2 em Galaxy A52s, o Compatibility/OpenGL ES usou cerca de 238 MiB de PSS, e o Mobile/Vulkan cerca de 431 MiB. Amostras em repouso, sem ensaio térmico. Mantido Compatibility.
- **Primeira cheia e salvamento** — no Android, abrir o celeiro entregou 72 de 72 porções e deixou 12 na reserva. A avaliação automatizada cobre também fechamento com 12 porções em falta, delegação, gerações recuperáveis, cópias e abertura do rascunho 2D/3D.
- **M5–M8 em 0.9.0** — suíte headless expandida em `game/tests/run_all.gd` cobrindo 4 formatos geográficos, 8 biomas, poderes em cadeia (`Q20`), tutela/herança (`Q09`), fila de obras com rota/estorno (`Q10`), conservação de moedas e protesto/êxodo fiscal (`Q21`), lixeira e falha de escrita (`Q07`, `Q08`), ramificação (`Q11`), Códice, regimes/eleições/11 leis (`Q13`), rotas com custódia e disputas/Paz Dourada (`Q14`, `Q22`), enquadramento `320×568` e `568×320` do *Pill Dock* e simulação determinística de 100 anos em 10 sementes (`Q12`). Paridade exata de 318 chaves PT-BR/EN e APK de depuração exportado em `builds/android/mil-margens-debug.apk`.
- **Prova física da família (0.7.1)** — no Galaxy A52s, a instalação de validação anterior abriu o rascunho, marcou a praça, gravou uma moradora de teste e mostrou a pessoa e o abrigo na vista 3D.
- **Evolução visual 3D (`1.0.0-rc1`)** — personagens articulados com tronco afilado, cinto/fivela, braços e mãos com ferramentas por vocação, chapéu de palha/boina/capuz, botas articuladas pelos quadris, rosto com olhos e brilho especular e disco de sombra no chão ([villager_actor.gd](game/presentation/villager_actor.gd), [lia_actor.gd](game/presentation/lia_actor.gd)); sombras em tempo real, luz de preenchimento fria e contraste calibrado em `foundation.tscn`; shader de água animado em `river_study.gd`; casas com vigas de madeira, chaminé/fumaça, varanda e flores, árvores com troncos + copas em camadas, água rasa espumosa e monumentos/mercados/oficinas esculpidos em [generated_valley.gd](game/presentation/generated_valley.gd).
- **M9–M10 (`1.0.0-rc1`)** — suíte headless cobre os **4 Monumentos da Era 6**, **6 Ramos de Especialização da Cidade**, **11 Leis e Diplomacia interativa no *Pill Dock***, **5 Histórias de lançamento (`Q15`)**, telemetria vital e meta ativa no topo, genealogia (`dynasty_tree.gd`), Comparador A/B, Tema Escuro + Entardecer das Lanternas + barcos/minério/estandartes 3D, `SoundScape`, escala `200%` em `320×568` (`Q16`), backup JSON e migração `v1 → v2` + rejeição futura (`Q17`). Documentação com paridade exata PT-BR/EN e todos os arquivos Markdown sem links quebrados. No Samsung Galaxy A52s (`192.168.1.52:36671`), a UI redesenhada e o candidato `1.0.0-rc1` executaram sem erros no `logcat`.
- **Enquadramento 3D, clareza de início e HUD enxuto (`1.0.0-rc1`)** — escala 3D ampliada em [valley_camera.gd](game/presentation/valley_camera.gd) e [generated_valley.gd](game/presentation/generated_valley.gd) com oceano contínuo (`#28636d` + fundo `#9ec8cb` em [foundation.tscn](game/app/foundation.tscn) e [river_study.gd](game/presentation/river_study.gd)); início direto com **Novo mundo** + **Histórias** e cabeçalho enxuto sem duplicação no topo do Mundo Vivo em [foundation_hud.gd](game/ui/foundation_hud.gd); faixa de ferramenta ativa (`_tool_banner`) com alternância rápida para câmera/mapa em [pill_dock.gd](game/ui/pill_dock.gd). Validado no Galaxy A52s (`v12-home.png`, `v12-stories.png`, `v12-living-map.png`, `v12-living-powers.png`, `v12-living-build.png`).
- **Lacunas abertas** — ensaio térmico contínuo de 30 min (`Q18`), leitura manual com `TalkBack`/`VoiceOver`, ensaio de compreensão com cinco pessoas (`Q06`), fontes *Source Serif 4 / Source Sans 3* opcionais, pacote Release assinado (`Q19`) e matriz iOS (adiada conforme solicitação).
