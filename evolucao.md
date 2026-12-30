# Mil Margens 3.0 — Simulador de Mundo 3D Vivo e Civilizações Autônomas

Evolução estrutural do **Mil Margens** atual para um ecossistema e simulador de civilizações verdadeiramente autônomo em escala **128×128**, com ciclo contínuo de dia e noite de **15 minutos reais** (acelerável até **16×**), inteligência artificial baseada em utilidade para personagens com necessidades, memórias e objetivos próprios, fundação espontânea de civilizações multiculturais, economia real com salários/inflação/desigualdade, cadeia alimentar viva com poluição e vulcões, animações 3D contextuais e simulação em 3 níveis de processamento (LOD) independente da distância da câmera.

---

## Revisão do Usuário e Decisões Críticas

> [!IMPORTANT]
> As escolhas abaixo foram confirmadas na entrevista inicial e guiam todo o plano. Todo o conteúdo existente do **Mil Margens v2.2.0** (as 5 Histórias, o caso canônico *A Primeira Cheia*, o Códice, as ramificações A/B, o áudio adaptativo e a identidade visual *Atlas Cartográfico Vivo* com acessibilidade Okabe-Ito) será **preservado integralmente**.

- **Decisão Confirmada 1 — Evolução Incremental sem Perda**: Construir diretamente sobre a arquitetura nativa Android (Kotlin + Jetpack Compose + OpenGL ES 3.0) existente, preservando mundos salvos `96×96` por retrocompatibilidade automática enquanto novos mundos nascem em **`128×128`**.
- **Decisão Confirmada 2 — Mundo Amplo 128×128 com Foco Estratégico**: Expandir a grade para `128×128` (16.384 células, +77% de área navegável) suportando múltiplas civilizações autônomas, ecossistemas completos e grandes populações graças à simulação em **3 camadas de LOD** e terreno OpenGL particionado em setores sujos (*dirty chunks*).
- **Decisão Confirmada 3 — Ciclo de 15 Minutos Reais + Acelerador até 16×**: Um dia completo (00:00 → 24:00) dura **900 segundos reais em `1×`**, com controles de velocidade `Pausa`, `1×`, `2×`, `4×`, `8×`, `16×` e salto `+1d`, mantendo os poderes livres do criador sempre acessíveis.
- **Decisão Confirmada 4 — Todos os 5 Pilares em Profundidade Real**: IA autônoma de NPCs, civilizações espontâneas/culturas/revoluções/crime, ecossistema completo com cadeia alimentar/poluição/vulcões, economia real com salários/inflação/caravanas e animações 3D contextuais com visão estratégica completa.

> [!NOTE]
> **Compromisso de Desempenho Mobile**: Para manter 30 FPS estáveis e baixo consumo térmico em celulares intermediários em mapas `128×128` com centenas de agentes, o motor desacopla a **taxa de renderização**, a **simulação de agentes próximos** e a **simulação macro de civilizações distantes**, garantindo que nenhuma parte do mundo congele fora da câmera sem sobrecarregar a CPU.

---

## 1. Visão Geral e Conceito Central

- **O que o simulador entrega**: Um mundo 3D vivo e persistente onde o jogador pode simplesmente soltar a câmera e assistir durante gerações enquanto nômades fundam aldeias perto de rios, desenvolvem culturas e estilos arquitetônicos próprios, negociam por caravanas e barcos, sofrem crises inflacionárias ou revoluções políticas, caçam rebanhos migratórios, poluem bacias com forjas ou fogem de erupções vulcânicas — ou intervir a qualquer instante como arquiteto, governante ou força da natureza.
- **Público-alvo**: Jogadores de *WorldBox*, *RimWorld*, *Banished* e *Civilization* no celular que desejam um simulador profundo, legível, tátil e 100% offline onde cada mecânica gera efeitos em cadeia reais (nada puramente cosmético).
- **Valor Principal**: Elimina a sensação de "cenário estático esperando o clique do jogador". Personagens tomam decisões motivadas por fome, sono, personalidade, memórias traumáticas ou afetivas e laços familiares; cidades competem por espaço, recursos e rotas; e o ecossistema reage ao desmatamento, à caça excessiva e ao clima.

---

## 2. Experiência do Usuário e Design Visual

A nova geração aprofunda a identidade **Atlas Cartográfico Vivo** (pergaminho/obsidiana, filetes de latão, tipografia autoral `Cinzel` + `Plus Jakarta Sans` + `JetBrains Mono` tabular e acessibilidade Okabe-Ito), expandindo a visualização 3D e os painéis estratégicos sem poluir a tela.

### Fluxos Principais do Jogador

1. **Nascimento do Mundo 128×128**: No Gerador de Mundos (*Carta Náutica*), o jogador escolhe escala (`128×128 Grande` padrão ou `96×96 Clássico`), formato geográfico (Vale, Arquipélago, Planalto, Delta), presença de **Cadeia Vulcânica**, densidade de fauna e modo de partida — incluindo o novo início **Mundo Autônomo (Gênese Espontânea)**, onde pequenos grupos nômades se espalham pelo planeta e fundam civilizações por conta própria.
2. **Relógio Solar de 15 Minutos & Atmosfera Viva**: A barra superior exibe relógio contínuo (`06:15 · Manhã`, `13:40 · Sol Alto`, `18:50 · Entardecer`, `23:10 · Noite`), temperatura média regional (`22°C`) e seletor rápido de velocidade (`⏸`, `1×`, `2×`, `4×`, `8×`, `16×`, `+1d`). O sol percorre um arco 3D real, projetando sombras direcionais de relevo e edifícios; ao anoitecer, casas e praças acendem lanternas quentes, NPCs voltam para dormir e animais noturnos/predadores tornam-se mais ativos.
3. **Observação Universal (Qualquer Pessoa, Família, Rebanho ou Cidade)**:
   - Tocar em **qualquer morador** (de qualquer civilização!) abre o **Inspetor Vivo**, agora com 4 abas compactas: *Vitais & Humor* (Fome, Sono, Saúde, Social, Emoção dominante), *Mente & Objetivo* (Personalidade, Habilidades com XP, Meta de vida atual e Memórias episódicas datadas), *Laços & Família* (Cônjuge, Filhos, Amigos, Rivais, Transmissão de saber) e *Patrimônio* (Moedas pessoais, Salário diário, Profissão, Casa própria).
   - Tocar em **qualquer cidade** (do jogador ou rival autônoma) abre a **Ficha da Civilização**: Cultura, Idioma/Prefixo, Estilo Arquitetônico, Regime e Líder atual, Economia (Inflação, Índice Gini de desigualdade, Salário médio, Caixa), Segurança/Crime, Diplomacia e Botão *Assumir / Apenas Observar*.
   - Tocar em um **grupo de fauna** mostra espécie, tamanho da manada, presa/predador, rota de migração e estado ecológico.
4. **Lentes Estratégicas do Atlas (Popover `Vista`)**:
   - **Natural**: Biomas, relevo, neve/chuva/cinzas, vegetação e fronteiras sutis.
   - **Político & Cultural**: Cores das civilizações, capitais, vassalos, zonas rebeldes e idiomas.
   - **Econômico & Comércio**: Riqueza por bairro, inflação, rotas de caravanas/barcos pulsantes e gargalos de suprimento.
   - **Populacional**: Densidade demográfica, natalidade, fluxos de refugiados e migração.
   - **Climático & Térmico**: Mapa de calor (`-10°C` a `45°C`), umidade, frentes de tempestade e focos de seca.
   - **Ecológico & Riscos**: Saúde florestal, poluição do ar/água, atividade vulcânica, incêndios e risco de cheia.
5. **Câmera Livre 360° e Imersão**:
   - Gesto de dois dedos permite **rotação orbital contínua 360°** (além do botão rápido de 90°), pinça vai da **Visão Orbital Planetária** até o **Nível da Rua** onde se observam animações contextuais dos moradores, e o botão **Seguir** trava a câmera suavemente sobre qualquer personagem, caravana ou barco.

### Linguagem Visual, Animações 3D e Feedback

- **Estilos Arquitetônicos por Cultura**: 4 identidades visuais distintas geradas proceduralmente na GPU para que cada civilização pareça única à distância:
  - *Ribeirinha* (telhados de terracota, pilares de madeira clara, cais amplos);
  - *Serrana* (alvenaria de pedra cinza, telhados inclinados de ardósia, torres robustas);
  - *Mercantil* (cúpulas ocres e turquesa, arcos amplos, bazares coloridos);
  - *Nômade / Boreal* (tendas e cabanas de pinho escuro, paliçadas rúnicas e fogueiras centrais).
- **Personagens Expressivos e Animados**: Variação visual por idade (criança menor, adulto, ancião com cajado), paleta cultural, chapéu/ferramenta da vocação e **ciclos de animação procedural no shader/instancing** (balanço de caminhada, golpe ritmado de colheita/lenha/martelo, vara de pesca na margem, choque de escudos em combate, gestos de conversa em duplas e partículas sutis de emoção/sono/invenção).
- **Feedback Micro-Interativo**: Mantém todos os padrões Material 3 / *Atlas* (alvos de toque `>= 48.dp`, `WindowInsets` completos, animações `spring()` < 300ms, selos `ConfirmSealDialog` para catástrofes, e adaptação em tempo real do `SoundScape` para tempestades, vulcões, sinos de revolução e comércio).

---

## 3. Decisões-Chave de Produto e Trade-Offs

### Decisão 1 — Relógio Híbrido (Tempo Contínuo de 15 Minutos + Checkpoints Econômicos Determinísticos)
- **Abordagem Escolhida**: Um relógio contínuo `timeOfDay` (`0.0..1.0`, onde `1.0 = 900s` reais em `1×`) move o sol, a temperatura horária, as rotinas de sono/trabalho/socialização dos NPCs, caravanas, barcos e animais a cada instante; enquanto balanços macro (impostos, inflação, demografia, envelhecimento, eleições e o caso `F01`) executam em marcos determinísticos às `06:00`, `12:00`, `18:00` e `00:00`.
- **Por quê**: Oferece imersão genuína de ciclo de 15 minutos e rotinas diárias visíveis (moradores acordando ao amanhecer e voltando para casa à noite) sem sacrificar o determinismo econômico nem quebrar o caso canônico `F01` ou o acelerador de `16×`.
- **Alternativa Descartada**: Simulação puramente por frame para finanças — causaria deriva numérica entre `1×` e `16×` e tornaria impossível reproduzir resultados determinísticos.

### Decisão 2 — Terreno 128×128 em Chunks `32×32` com Atualização Seletiva (*Dirty Chunks*)
- **Abordagem Escolhida**: Dividir o mapa `128×128` em uma grade `4×4` (16 chunks de `32×32` células) com VBO/IBO independentes, reconstruindo na GPU apenas o chunk afetado por terraformação, incêndio, desmatamento, poluição ou fluxo de lava.
- **Por quê**: Em `128×128` (16.384 células), reconstruir a malha inteira a cada pincelada causaria engasgos perceptíveis; com 16 chunks, editar terreno ou propagar fogo atualiza apenas ~6% dos vértices em < 1 ms, mantendo a renderização em apenas 16 draw calls leves e zero churn de GC.
- **Alternativa Descartada**: Um único VBO monolítico para `128×128` (lento para editar) ou chunks `8×8` (256 draw calls desperdiçando CPU em mobile).

### Decisão 3 — Inteligência Artificial Modular por Utilidade (Utility AI) + LOD em 3 Camadas
- **Abordagem Escolhida**: Cada personagem avalia uma função de utilidade ponderada por `[Necessidades (Fome/Sono/Saúde/Social) × Personalidade × Emoção × Memórias × Vínculos × Oportunidade Econômica]` para escolher sua próxima ação autônoma (`Work`, `Eat`, `Sleep`, `Build`, `Fish`, `Hunt`, `Trade`, `Socialize`, `Court`, `Study`, `Explore`, `CommitCrime`, `Patrol`, `Flee`, `Fight`). Entidades fora da câmera nunca param: passam para `Tier 1` (decisões por tick regional) e `Tier 2` (agregação macro sincronizada), voltando instantaneamente ao `Tier 0` animado quando a câmera se aproxima.
- **Por quê**: Gera histórias emergentes genuínas estilo *RimWorld* (ex.: um cidadão ambicioso e faminto durante crise inflacionária recorre ao furto ou lidera uma revolução; um pai transmite maestria ao filho) sem derreter a bateria com 300 pathfindings por frame.
- **Alternativa Descartada**: Árvores de comportamento rígidas (repetitivas e pouco emergentes) ou simulação completa de todos os agentes a 30 Hz (inviável em celulares).

### Decisão 4 — Economia Fechada com Salários, Patrimônio, Desigualdade (Gini) e Inflação Real
- **Abordagem Escolhida**: Cada morador e família possui carteira própria e patrimônio; oficinas, fazendas, mercados e obras públicas pagam salários reais; a oferta de moeda relativa ao estoque de bens gera **índice de preços (inflação)**; a concentração de patrimônio gera **índice Gini** que alimenta insatisfação, criminalidade e movimentos revolucionários. Mercadorias físicas viajam de verdade entre cidades por **caravanas terrestres** e **barcos fluviais/marítimos** (que podem ser atrasados por tempestades ou interceptados em guerras).
- **Por quê**: Cumpre o princípio central de que nenhuma métrica é decorativa — imprimir gastos sem produção causa inflação, impostos regressivos elevam o Gini e disparam crime ou secessão, e bloquear um porto encarece comida na cidade vizinha.

### Decisão 5 — Ecossistema Acoplado à Civilização (Cadeia Alimentar + Poluição + Vulcões)
- **Abordagem Escolhida**: Fauna simulada em **bandos/manadas autônomas** (herbívoros, predadores, gado doméstico, cardumes e aves) com biomassa, reprodução, migração sazonal e caça; vegetação que cresce/regenera conforme umidade e temperatura; exploração intensa que causa **desmatamento**, erosão e **poluição** (forjas/carvoarias degradam saúde e fertilidade rio abaixo); e **vulcões ativos** com pressão magmática que entram em erupção emitindo lava (altera relevo para basalto fértil após resfriar) e nuvem de cinzas que resfria o clima temporariamente.
- **Por quê**: Conecta natureza e sociedade num ciclo vivo contínuo: caçar todos os cervos empurra lobos para atacar o gado da vila; desmatar a serra agrava enchentes na várzea; cinzas vulcânicas geram um ano sem verão e crise econômica.

---

## 4. Arquitetura Técnica e Estratégia de Dados *(Referência Técnica)*

### Diagrama de Arquitetura e Fluxo do Mundo Vivo

```text
┌────────────────────────────────────────────────────────────────────────────┐
│                   CAMADA DE APRESENTAÇÃO & INTERFACE                       │
│  ┌──────────────────────────────┐   ┌───────────────────────────────────┐  │
│  │  Motor 3D OpenGL ES 3.0      │   │  Atlas Cartográfico Vivo (UI)     │  │
│  │  • 16 Chunks Terreno 32×32   │   │  • Relógio Solar 15m + 1×..16×    │  │
│  │  • Sol 3D + Sombras de Relevo│   │  • Inspetor Universal (NPC/Cidade │  │
│  │  • Água + Clima + Cinzas/Lava│   │    /Família/Fauna)                │  │
│  │  • 4 Estilos Arquitetônicos  │   │  • 6 Lentes Estratégicas          │  │
│  │  • Instancing + Animação NPC │   │  • Painéis Economia/Política/Eco  │  │
│  │  • Câmera Livre 360° & Seguir│   │  • Crônica, Gráficos e Poderes    │  │
│  └──────────────▲───────────────┘   └────────────────▲──────────────────┘  │
└─────────────────┼────────────────────────────────────┼─────────────────────┘
                  │ RenderSceneState (AtomicRef)       │ StateFlow + Comandos
┌─────────────────┴────────────────────────────────────┴─────────────────────┐
│               ORQUESTRADOR DE TEMPO REAL (ViewModel & Loop)                │
│  • Relógio Contínuo (900s = 1 dia @ 1×, escala 1×..16×)                    │
│  • Escalonador de LOD (Tier 0 Próximo │ Tier 1 Regional │ Tier 2 Macro)    │
│  • Ponte de Áudio Adaptativo (SoundScape: Clima/Noite/Guerra/Vulcão)       │
└──────────────────────────────────┬─────────────────────────────────────────┘
                                   │ Estado Imutável + Eventos
┌──────────────────────────────────▼─────────────────────────────────────────┐
│                    NÚCLEO DE SIMULAÇÃO MODULAR (Kotlin Puro)               │
│  ┌──────────────────┐ ┌──────────────────┐ ┌────────────────────────────┐  │
│  │ Clima & Terreno  │ │ Utility AI NPCs  │ │ Civilizações & Política    │  │
│  │ • Ciclo Solar    │ │ • Necessidades   │ │ • Fundação Espontânea      │  │
│  │ • Temperatura    │ │ • Emoções/Metas  │ │ • Culturas & Idiomas       │  │
│  │ • Chuva/Neve/Seca│ │ • Memórias       │ │ • Eleições, Leis, Crime    │  │
│  │ • Vulcões/Sismos │ │ • Laços/Famílias │ │ • Revoluções & Diplomacia  │  │
│  └────────┬─────────┘ └────────┬─────────┘ └─────────────┬──────────────┘  │
│           │                    │                         │                 │
│  ┌────────▼────────────────────▼─────────────────────────▼──────────────┐  │
│  │       Economia Real & Ecossistema Dinâmico (Acoplamento Total)       │  │
│  │  • Cadeia Alimentar, Migração, Regeneração Florestal & Poluição      │  │
│  │  • Produção, Salários, Patrimônio, Inflação, Gini, Caravanas & Barcos│  │
│  └──────────────────────────────────┬───────────────────────────────────┘  │
└─────────────────────────────────────┼──────────────────────────────────────┘
                                      ▼
┌────────────────────────────────────────────────────────────────────────────┐
│            PERSISTÊNCIA LOCAL PERSISTENTE (100% Offline)                   │
│  • SQLite (Índice Mundos, Ramos A/B, Códice) + Snapshots .json.gz Atômicos │
│  • Retrocompatibilidade Automática: Carrega mundos 96×96 e 128×128         │
└────────────────────────────────────────────────────────────────────────────┘
```

### Modelo de Dados e Estado Principais

- **Mundo Dinâmico (`WorldSnapshot`, Schema v4 retrocompatível)**:
  - Dimensão flexível `gridSize` (`128` para mundos novos, `96` para saves antigos), `timeOfDay` (`0.0..1.0`), `temperature` (grade térmica), `pollution` (grade de poluição), `volcanoSites` (coordenadas, pressão magmática, estado ativo/dormente) e `dirtyChunkMask` (bitmask de 16 bits para atualização instantânea da GPU).
- **Agente Autônomo (`Resident` expandido)**:
  - *Vitais*: `hunger`, `energy/sleep`, `health`, `social`, `emotion` (`JOY`, `CONTENT`, `ANXIOUS`, `ANGRY`, `GRIEVING`, `INSPIRED`).
  - *Mente*: `skills` (nível por ofício + transmissão aos filhos), `lifeGoal` (ex.: *Fundar oficina*, *Casar e ter filhos*, *Explorar novas margens*, *Tornar-se líder*, *Inventar nova técnica*), `memories` (eventos datados com valência emocional positiva/negativa que influenciam decisões futuras), `personalCoins`, `dailyWage`, `criminalRecord`.
  - *Animação & LOD*: `animState` (`IDLE`, `WALK`, `WORK`, `BUILD`, `FISH`, `HUNT`, `COMBAT`, `SOCIAL`, `SLEEP`), `animPhase`, `facingYaw`, `appearanceSeed`, `simTier` (`0`, `1`, `2`).
- **Civilização & Cultura (`Civilization` / `CityState` unificados)**:
  - `cultureId`, `architecturalStyle` (`RIVERINE`, `HIGHLAND`, `MERCANTILE`, `BOREAL`), `languageSeed` (gerador procedural consistente de topônimos e sobrenomes), `traditions`, `leaderId`, `regime`, `laws`, `inflationRate`, `giniIndex`, `crimeRate`, `unrestScore`, `rebellionRisk`, `treasury`, `stockpiles` e `diplomacyMatrix`.
- **Ecossistema (`FaunaGroup`)**:
  - Espécie (`DEER`, `BOAR`, `WOLF`, `BEAR`, `CATTLE`, `FISH_SHOAL`, `EAGLE`), `isDomestic`, `count`, `hunger`, `x/y`, `migrationTargetX/Y`, `state` (`GRAZE`, `HUNT`, `FLEE`, `MIGRATE`, `REPRODUCE`).
- **Fluxo Econômico & Militar (`TradeCaravan`, `BoatEntity`, `MilitarySquad`)**:
  - Caravanas terrestres com carroças/mulas e barcos que transportam cargas reais (comida, madeira, minério, ferramentas) entre depósitos, gerando impostos alfandegários ou sendo saqueados/destruídos em conflitos e crimes.

### Mapeamento Interativo de Componentes e Estados

| Ação do Jogador | Mutação de Estado & Efeito Sistêmico | Feedback Visual / Sonoro |
|---|---|---|
| Ajustar velocidade (`⏸`, `1×..16×`, `+1d`) | Escalona `dt` do relógio de 15 min e cadência de ticks de LOD sem alterar determinismo econômico | Sol acelera suavemente; indicador tabular do relógio atualiza em tempo real |
| Rotação livre (2 dedos) / Seguir agente | Atualiza `cameraYawDeg` contínuo (`0..360°`) e trava alvo no agente/caravana/barco selecionado | Transição suave de perspectiva orbital até nível da rua com animações 3D visíveis |
| Selecionar qualquer NPC, Família, Cidade ou Fauna | Carrega inspetor contextual sem restringir apenas à cidade do jogador; permite observar ou assumir gestão | Anel de destaque em latão no 3D + abertura do painel com abas de vitais/memórias/economia |
| Trocar Lente no Popover `Vista` | Atualiza `DataLens` e remapeia paleta dos 16 chunks no shader (com suporte a Okabe-Ito) | Transição instantânea para mapa Político, Econômico, Populacional, Climático ou Ecológico |
| Terraformar / Invocar Vulcão / Alterar Clima | Marca bits em `dirtyChunkMask`, atualiza elevação/temperatura/umidade, dispara fugas na Utility AI e registra na Crônica | Apenas os chunks tocados são reconstruídos (< 1 ms); partículas de lava/cinza/chuva + `SoundScape` |
| Acompanhar Crises (Inflação, Crime, Revolução) | Altos impostos/Gini elevam `unrestScore` e `crimeRate`; guardas prendem/multam ou facção rebelde proclama cidade independente | Selo de lacre flutuante na HUD, novos banners culturais no 3D e marco no histórico de civilizações |

### Estratégia de Implementação Progressiva (6 Ondas Coesas)

1. **Onda 1 — Fundação 128×128, Relógio 15 Minutos, Clima Térmico e Chunks 3D**:
   - Migração de `WORLD_SIZE` fixo para `gridSize` dinâmico (`128` novos / `96` legado), 16 chunks de terreno `32×32` com *dirty flags*, ciclo solar contínuo de 15 minutos (`1×..16×`) com sombras direcionais de relevo, temperatura, chuva/tempestade/neve/seca e rotação livre 360° da câmera.
2. **Onda 2 — Inteligência Artificial Modular de Personagens (Utility AI + Memórias + LOD)**:
   - Motor de necessidades (fome, sono, saúde, socialização), emoções, objetivos de vida, memórias episódicas, habilidades transmissíveis entre gerações, romances/famílias, comportamentos autônomos completos e escalonador de processamento `Tier 0 / Tier 1 / Tier 2`.
3. **Onda 3 — Ecossistema Vivo, Vegetação Dinâmica, Poluição e Vulcões**:
   - Cadeias alimentares (herbívoros, predadores, gado, cardumes), reprodução e migração sazonal, crescimento/regeneração florestal, desmatamento e poluição com impacto sanitário/agrícola, além de terremotos e erupções vulcânicas com lava e nuvem de cinzas.
4. **Onda 4 — Civilizações Espontâneas, Culturas, Política, Revoluções e Crime**:
   - Gênese autônoma de aldeias → cidades com expansão territorial/urbana, 4 culturas/idiomas/estilos arquitetônicos, líderes/sucessões/eleições, sistema de criminalidade/guardas/punições e mecânica de revoluções e independências.
5. **Onda 5 — Economia Real (Salários, Patrimônio, Inflação, Gini e Caravanas)**:
   - Carteiras individuais, salários por produção, propriedade, cálculo real de inflação e desigualdade (Gini), crises econômicas, rotas comerciais e transporte físico por caravanas terrestres e barcos.
6. **Onda 6 — Animações 3D Contextuais, Lentes Estratégicas e Painéis Universais**:
   - Animações procedurais de NPCs (caminhada, trabalho, construção, pesca, combate, socialização), variações visuais de personagens e 4 estilos arquitetônicos no OpenGL ES 3.0, inspetor universal (qualquer NPC/família/cidade/fauna), 6 lentes estratégicas completas e gráficos históricos de evolução, finalizando com build completo Debug + Release.
