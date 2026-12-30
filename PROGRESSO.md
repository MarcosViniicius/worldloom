# Progresso Real e Histórico — Mil Margens

Este arquivo registra a evolução da aplicação Android em `app/`.

## Mil Margens 3.0.0 · versionCode 14

- Mapas novos de 128×128, escala Clássica de 96×96 e carregamento de snapshots anteriores à versão 4. As cinco Histórias mantêm o terreno de 96×96.
- Relógio solar de 900 segundos a 1×, com velocidades até 16× e salto de um dia. A simulação usa intervalos de 15 minutos do mundo e os quatro marcos civis de 06h, 12h, 18h e 00h.
- Mundo Autônomo com famílias nômades, fundação de aldeias, estilos culturais, governos, sucessões, rebeliões e administração de cidades pelo jogador.
- Necessidades, decisões por utilidade, memórias, aprendizado e vínculos individuais, com recuperação natural de saúde durante o repouso e partículas 3D contextuais (sono, inspiração, socialização e conflito) no nível da rua. Carteiras, consumo cotidiano e salários formam um circuito monetário fechado, com histórico de preços, desigualdade (Gini) e rotas físicas de caravanas e frotas multi-cais.
- Florestas, rebanhos, poluição, frentes de clima, cones vulcânicos 3D com fumarolas, lava e solo basáltico. A chuva escoa das encostas para a várzea, a erosão afeta a colheita e o fogo se propaga por vegetação seca. A biomassa limita a produção de madeira, peixe e gado. O terreno usa setores de 32 células com atualização seletiva na GPU.
- Inspetores universais do Atlas para moradores, famílias, cidades (com estoques e série histórica), grupos de fauna, câmaras vulcânicas e transportes, além de visualização global unificada para o Mundo Autônomo na Home, Pausa, Crônica e Árvore de Linhagens. Lentes de clima, população e ecologia, rotação com dois dedos e acompanhamento de moradores e transportes.
- A suíte JVM cobre a compatibilidade de mapas (96×96 legado e 128×128), o relógio determinístico, a fundação autônoma, a troca de cidade, a conservação no livro-caixa, a entrega de cargas por terra e água, a sustentabilidade demográfica e comercial de longo prazo, o atlas econômico, a ecologia acoplada à produção e o desfecho de F01 com as 72 porções entregues.

---

## Base histórica (`v2.2.0` · `versionCode = 13`)

- **Aplicação ativa:** 100% nativa Android (**Kotlin + Jetpack Compose + OpenGL ES 3.0**).
- **Código legado removido:** O projeto Godot antigo (`game/`, `.github/workflows/godot.yml`), o renderizador isométrico 2D antigo (`ui/diorama/`), fontes antigas (`source_sans_3.ttf`, `source_serif_4.ttf`), imagem hero estática (`img_hero_diorama_*.jpg`) e dependência não usada (`coil-compose`) foram **totalmente removidos**.
- **Compilação:** Ambos os alvos (`:app:assembleDebug` e `:app:assembleRelease`) compilam limpos e atualizados na versão `2.2.0` (`versionCode = 13`).

---

## Linha do Tempo de Entregas Concluídas

### Fase 1 — Fundação e Migração para Android Nativo (`v1.0` → `v1.5`)
- Migração completa das mecânicas conceituais (M0–M10) para arquitetura Android nativa MVVM em Kotlin + Jetpack Compose + `kotlinx.serialization`.
- Motor de simulação determinístico (`96×96` células, 4 turnos diários: `DAWN`, `WORK`, `DISTRIBUTION`, `CLOSING`), gerador de 4 formatos geográficos (`VALLEY`, `ARCHIPELAGO`, `HIGHLAND`, `DELTA`), 8 biomas, 6 Eras, impostos com prévia fiscal, 5 Histórias jogáveis (incluindo o caso canônico `F01 — A Primeira Cheia`), audiências, leis, constituição e Códice.

### Fase 2 — Motor Gráfico 3D OpenGL ES 3.0 & Otimização Mobile (`v2.0`)
- Substituição do canvas 2D isométrico por **OpenGL ES 3.0 real** (`ui/gl/`):
  - 5 programas GLSL ES 3.00 (`Sky`, `Terrain`, `Water`, `Instanced3D`, `Particles`) com curvatura planetária em shader (`uPlanetR`), iluminação hemisférica sol/céu/chão, ciclo dia/entardecer das lanternas, relâmpagos e lentes de dados (`NORMAL`, `WATER`, `FERTILITY`, `WELFARE`, `TRADE`, `DIPLOMACY`).
  - **Terreno unificado** em 1 único draw call (`GlTerrainManager`) + malha de água animada `36×36` + altura suavizada por kernel de 5 pontos compartilhada entre GPU, raycaster 3D e placas diegéticas.
  - **29 malhas 3D procedurais** (`GlMeshLibrary`) renderizadas via **Hardware Instancing** (`glDrawElementsInstanced`) com bandeiras de facção, túnicas coloridas e janelas emissivas ao entardecer.
  - **Otimização agressiva de desempenho (Zero GC Churn):** `glCamera` dedicado à thread GL (zero race condition), cache total de uniform locations, `FloatArrayBuilder` com buffers nativos reutilizáveis, pré-baking de árvores/fauna por revisão de terreno e frame pacing a 30 FPS estáveis.

### Fase 3 — Sociedade Profunda, Reinos Rivais, Áudio Reativo e Persistência Rápida (`v2.0`)
- **`SocietyAndRivalsEngine`**: 16 invenções concretas distribuídas pelas 6 Eras, vínculos sociais orgânicos (amigos, mentores, parceiros, rivais), árvore genealógica real, criação de famílias personalizadas, IA ativa de reinos vizinhos (construção, coleta, caravanas, esquadrões militares, cercos e alianças) e tratados diplomáticos.
- **`SoundScape`**: motor de áudio PCM 16 kHz em streaming (`AudioTrack`) com wavetable senoidal pré-computada (~0,3% CPU), música pentatônica adaptativa por estação/guerra/festival/entardecer, efeitos sonoros procedurais e retorno háptico nativo (`VibrationEffect`).
- **`WorldStorage`**: índice SQLite local (`mil_margens_index.db`) + gravação atômica de snapshots JSON comprimidos em GZIP, ramificação instantânea da linha do tempo, Comparador A/B e Backup/Restauração por texto JSON.

### Fase 4 — Redesign UX/UI *Atlas Cartográfico Vivo* (`v2.1`)
- Instalação local das fontes `Cinzel`, `Plus Jakarta Sans` e `JetBrains Mono` com pesos variáveis (`FontVariation.Settings`).
- Paletas *Pergaminho & Latão* (Claro) e *Obsidiana & Latão* (Escuro) + perfis daltônicos **Okabe-Ito** (`DEUTERANOPIA`, `PROTANOPIA`, `TRITANOPIA`) + **Alto Contraste**.
- **Tela Inicial Integrada 3D:** globo vivo girando ao fundo com menu flutuante transparente e mergulho suave de câmera ao entrar na partida.
- **HUD Compacto & Modo Contemplação:** eliminação de botões cortados no retrato, unificação no popover **Vista**, botão de contemplação (`👁`), Menu de Pausa integrado (`PauseOverlay`) e selos de confirmação (`ConfirmSealDialog`) para catástrofes, guerra e exclusão de mundos.
- **Acessibilidade e Controles:** 4 abas nas Configurações (Visual, Controles, Acessibilidade, Backup), sensibilidade de câmera, inversão de arrasto, pintura por toque único (`tapOnlyPaint`), modo canhoto (Retrato e Paisagem) e escala de texto.

### Fase 5 — Remoção Completa de Legado e Documentação 100% (`v2.2.0`)
- Remoção total do diretório legado `game/`, workflow `.github/workflows/godot.yml`, pacote morto `ui/diorama/`, fontes/imagens antigas e dependência `coil-compose`.
- Documentação técnica completa para futuros desenvolvedores (`docs/DEVELOPER_GUIDE.md` + atualização de todos os documentos raiz e `docs/`).
- Rebuild completo de Debug e Release em `v2.2.0` (`versionCode = 13`).

---

## Lacunas Conhecidas / Backlog para Futuros Desenvolvedores

1. **Persistência Android:** A validação JVM cobre a desserialização de snapshots antigos. O fallback de arquivo GZIP e o índice SQLite dependem de testes com o runtime Android.
2. **Assinatura de Produção (Google Play):** O `buildType.release` atual utiliza `debugConfig` para facilitar testes locais e instalação direta; antes de publicar na Play Store, configurar keystore de produção externa via Secrets/CI.
3. **Validação manual com TalkBack e teste térmico prolongado (30 min)** em aparelhos Android intermediários físicos.
