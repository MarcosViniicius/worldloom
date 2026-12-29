# 09 · Arquitetura modular e desempenho móvel

[Plano](../PLANO.md) · [Contratos de dados](10-dados.md) · [Decisões](13-decisoes.md)

**A fundação e o primeiro corte vertical já existem em `game/`.** Há módulos operacionais de relógio, terreno, cenário F01, câmera em quatro escalas, ator 3D, HUD adaptativo, persistência rotativa, tradução PT-BR/EN e executor headless de testes. A arquitetura abaixo organiza a expansão limpa até a versão 1.0 sem acoplar regras de simulação à cena 3D.

## Base tecnológica

Godot 4.8 estável (edição padrão), GDScript estaticamente tipado nas fronteiras públicas e estruturas de domínio, renderizador `Compatibility` validado em Android físico e comparado com `Mobile` em M2. Uma única base de código exporta para Android e iOS.

A simulação roda sobre **grade bidimensional determinística de inteiros** (organizada em blocos `16 × 16`) e tabelas compactas por ID; a apresentação consome visões imutáveis/somente leitura em coordenadas 3D. Trocar qualidade gráfica, lente do mapa, idioma ou orientação da tela **jamais** altera um único cálculo econômico, fiscal ou biográfico.

## Organização de módulos (`game/`)

| Caminho | Responsabilidade exclusiva |
|---|---|
| `game/project.godot` | Configuração do motor, janela adaptativa, autoloads mínimos e catálogos i18n |
| `game/app/` | Sessão ativa, fila de comandos do jogador, ciclo de vida móvel e roteamento de modos (*Livre*, *Jornada*, *Histórias*) |
| `game/sim/core/` | Relógio de 4 turnos, IDs monotônicos, barramento de comandos/eventos e fluxos RNG determinísticos separados |
| `game/sim/world/` | Grade de blocos, elevação, drenagem, 8 biomas, clima, estações, recursos, fauna e aplicação física dos **Poderes do Criador** |
| `game/sim/people/` | Moradores, lares, bolsas domésticas, saúde/clínica, escola/maestria, traços, ordens diretas, vínculos e genealogia |
| `game/sim/cities/` | Estoques físicos, obras por Era (1–6), evolução residencial (Nv.1–3), **Mercado Local**, rotas e Grandes Monumentos |
| `game/sim/government/` | **Impostos, tarifas, orçamento público**, 4 regimes, 11 leis, eleições, **Audiências na Praça**, Festivais, diplomacia e disputas/guarda |
| `game/content/` | Catálogos versionados de eras, obras, poderes, audiências, especializações, histórias e Códice das Margens |
| `game/presentation/` | Câmera 4 escalas, malhas do diorama, água/espuma, VFX leves de poderes, lanternas noturnas, lentes 3D, áudio e seleção espacial |
| `game/ui/` | Tema centralizado (`DESIGN.md`), *Pill Dock*, *Bottom Sheets*, sliders fiscais com prévia, cartões de audiência e comparador A/B |
| `game/i18n/` | Catálogos `pt_BR.po` e `en.po` com chaves estáveis e pluralização |
| `game/storage/` | Salvamento atômico rotativo, marcos de ramificação, perfil do Códice, validação SHA-256 e migrações |
| `game/tests/` | Suíte determinística sem janela (`run_all.gd`), cenários fiscais/poderes e geradores sintéticos de carga |

### Regras rígidas de fronteira
- **UI → Sessão → Comando → Simulação → Estado/Eventos → UI & Apresentação.** Nenhum botão de imposto, pincel de meteorito ou card de audiência muta variáveis de cidade ou pessoa diretamente: tudo entra como `Comando` validado e numerado.
- **Prévia fiscal e de pincel sem efeito colateral:** o cálculo que alimenta a prévia ao vivo do slider de imposto (`+22 $/est · −4 Confiança`) usa funções puras de leitura sobre o estado atual, sem consumir RNG nem gravar eventos.
- Nenhum nó `Node3D` permanente por célula ou habitante fora do campo de visão: o modelo simula todos os habitantes em dados puros; a apresentação instancia apenas atores visíveis com *object pooling* e `MultiMesh` por bloco para vegetação, casas distantes e partículas.

## Execução determinística dos 4 turnos do dia

| Turno | Ordem exata de processamento | Saídas observáveis |
|---|---|---|
| **1. Amanhecer** | Aplicar comandos aceitos (poderes, impostos, leis, ordens diretas, decisões de audiência), atualizar clima/estação/cheias/incêndios, recalcular rotas afetadas e gerar novas audiências elegíveis | Terreno/clima atualizados, alíquotas em vigor e selos de audiência |
| **2. Trabalho** | Resolver emergências/guarda, cumprir ordens diretas, alocar trabalhadores e aprendizes, extrair/transformar recursos, progredir obras/monumentos, **emitir renda de ofício e recolher Imposto de Ofício** | Produção física, moedas no cofre/lares e progresso de maestria |
| **3. Distribuição** | Liquidar caravanas/barcos, repartir água e alimento (incluindo reserva/subsídio), processar **compras dos lares no Mercado Local + Tarifa de Mercado**, aplicar evolução de casas (Nv.1→3) e atendimento na Clínica | Entregas, feiras movimentadas, casas evoluindo e arrecadação comercial |
| **4. Fechamento** | Conciliar livros físicos e monetários, concluir obras/festivais, atualizar humor/saúde/confiança, resolver votações/protestos fiscais/migrações, verificar avanço de **Era (1–6)** e gravar instantâneo elegível | Balanço fechado, banner de Nova Era, histórico e save seguro |

Poderes de inspeção, troca de lente visual e abertura de painéis respondem imediatamente no quadro atual. Na virada de estação (a cada 15 dias), rodam cobrança de Tributo Territorial, manutenção pública, marcas de especialização, regeneração ecológica e avaliação de disputas fronteiriças.

## Escala, efeitos visuais e orçamento de desempenho

| Perfil móvel | Mapa, população e cidades | Apresentação 3D e VFX | Meta mínima sustentada |
|---|---|---|---|
| **Econômico** *(4 GB RAM)* | `64²`, até `250` pessoas, `3` cidades | `24` atores detalhados, lanternas emissivas sem luz dinâmica, VFX compactos | `30 fps` cravados, < `350 MiB` RAM |
| **Padrão** *(6–8 GB RAM)* | `128²`, até `900` pessoas, `6` cidades | `48` atores detalhados, sombras curtas, espuma/chuva/partículas completas | `30 fps` sustentados (opção `60 fps`), < `550 MiB` RAM |
| **Ampliado** *(topo de linha)* | `256²`, até `2.000` pessoas, `12` cidades | `72` atores detalhados, agrupamento agressivo por bloco e LOD de frotas | Liberado após aprovação térmica de 30 min (`Q18`) |

- **Orçamento de quadro a 30 fps (`33,3 ms`):** até `6 ms` para simulação (distribuindo pathfinding por fila justa e cache de campo de fluxo para destinos comuns como Praça e Mercado), `4 ms` para UI/lentes e `12 ms` de preparação de cena na CPU; GPU abaixo de `28 ms`.
- **Degradação graciosa:** se um poder em cadeia (ex.: meteorito + incêndio + chuva em cidade grande) elevar o custo visual, o motor reduz primeiro partículas secundárias e sombras periféricas, mantendo `100%` da precisão determinística da simulação e a fluidez do toque (`p95 < 100 ms`).

## Convenções de código

Arquivos e funções em `snake_case`, classes em `PascalCase`, constantes em `UPPER_SNAKE_CASE`, código em inglês e documentação em português brasileiro. Todo novo subsistema (impostos, poderes, audiências, eras, mercado) exige testes unitários headless em `game/tests/` antes de ganhar interface definitiva.
