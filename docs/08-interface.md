# 08 · Interface moderna, fluxos, gestos e idiomas

[Sistema visual](../DESIGN.md) · [Arte 3D e som](07-arte.md) · [Qualidade](12-qualidade.md)

## Arquitetura de navegação sem atrito

- **Entrada rápida:** Tela inicial sobre diorama vivo → `Continuar Último Mundo`, `Novo Mundo` (Livre ou Jornada), `Histórias` ou `Códice das Margens`.
- **Tudo a 1 ou 2 toques dentro da partida:** o mapa 3D nunca some atrás de menus pesados. A barra superior mostra o pulso vital e as lentes; o **Pill Dock** inferior abre gavetas deslizantes (*Bottom Sheets* em retrato, *Side Cards* em paisagem) para **Poderes**, **Construir**, **Governo & Impostos** e **Crônica**.
- **Pilha previsível de retorno:** o botão Voltar do Android (e o botão equivalente visível no iOS) fecha confirmação → recolhe folha expandida → desativa pincel ativo → fecha menu de pausa, sempre protegendo rascunhos.

## Esquemas de tela modernos (Retrato e Paisagem)

### 1. Partida ativa com seleção e ações rápidas

~~~text
RETRATO · 390 × 844
┌───────────────────────────────────────┐
│ [≡ Figueira · Era 4]  [🍞+8 💰142 😊78] │
│ [⏸ Dia 12 · Flores · 1×]   [👁 Lentes] │
│   🔔 Audiência na Praça: Barqueiros   │
│                                       │
│        horta alta      forja ♨        │
│   ~~~~~~~~~~~~~~ rio ~~~~~~~~~~~~~~   │
│               ══ponte══     🏮 cais   │
│                       ◎ Lia           │
│                                       │
├───────────────────────────────────────┤
│ ── (alça deslizante) ──               │
│ [Retrato] Lia Moura · 32a     [★] [✕] │
│ Praticante Barqueira · Lar Nv.2 (34$) │
│ "Levando cestos · Pagou 1$ de imposto"│
│ [Seguir] [✨Inspirar] [💚Curar] [Ordem]│
├───────────────────────────────────────┤
│  (🗺 Mapa) (⚡Poder) (🏗Obra) (⚖Gov/$) (📜) │
└───────────────────────────────────────┘

PAISAGEM · 844 × 390
┌──────────────────────────────────────────────────────────────────────────┐
│ [≡ Figueira·Era 4] [🍞+8 💰142 😊78] [⏸ Dia 12·1×] [👁] │ ⚖ Governo & $ [✕] │
│                                                        │ [Impostos][Leis] │
│         horta alta             forja ♨                 │ Ofício:    [15%] │
│   ~~~~~~~~~~~~~~~~~~~ rio ~~~~~~~~~~~~~~~~~~~          │ ──●─────── 0..40%│
│                    ══ponte══            🏮 cais        │ Mercado:   [10%] │
│                             ◎ Lia                      │ ─●──────── 0..30%│
│                                                        │ +24$/est · 😊 -2 │
│  (🗺 Mapa) (⚡Poderes) (🏗 Obras) (⚖ Gov/$) (📜 Crônica) │ [🎉 Festival 15$]│
└──────────────────────────────────────────────────────────────────────────┘
~~~

### 2. Gaveta de Poderes do Criador (Estilo WorldBox moderno)

~~~text
GAVETA DE PODERES (Bottom Sheet 38% da altura — mapa continua vivo acima!)
┌───────────────────────────────────────┐
│ ⚡ Poderes · Raio: (1) [3] (5) (9) [✕] │
│ [⛰Terra][🌿Bioma][⛈Clima][✨Vida][⚔Paz]│
├───────────────────────────────────────┤
│  [🌧 Chuva]  [☀ Sol]   [🌊 Cheia]     │
│   Fértil     Dourado    Súbita        │
│  [⚡ Raio]   [🔥 Seca]  [☄ Meteorito]  │
│   Certeiro   Intensa    de Cobre      │
├───────────────────────────────────────┤
│ Toque ou arraste no mapa · [↩ Desfazer]│
└───────────────────────────────────────┘
~~~

### 3. Painel de Impostos, Orçamento e Audiências

~~~text
PAINEL GOVERNO & IMPOSTOS (Bottom Sheet 60%)
┌───────────────────────────────────────┐
│ ⚖ Governo de Figueira · Conselho  [✕] │
│ [💰 Impostos] [📋 Orçamento] [📜 Leis] │
├───────────────────────────────────────┤
│ Cofre: 142 $ (+22 $/est) · Conf.: 74  │
│                                       │
│ Imposto de Ofício               [15%] │
│ 0% ─────●────────────── 40% (Equilíb.)│
│                                       │
│ Tarifa de Mercado / Alfândega   [10%] │
│ 0% ────●─────────────── 30%           │
│                                       │
│ Tributo de Sobrados       [−] 1 $ [+] │
│ Isentar setor: [Nenhum ▾]             │
│ Prévia: +22 $/est · Consumo feira -4% │
├───────────────────────────────────────┤
│ 🔔 Audiência (2d): Guilda dos Barcos  │
│ "Zerar tarifa por 1 estação por +20M?"│
│ [Aceitar acordo] [Meio-termo] [Negar] │
└───────────────────────────────────────┘
~~~

## Vocabulário de toque e proteção contra erros

| Intenção do jogador | Gesto principal | Alternativa de 1 mão / Acessibilidade |
|---|---|---|
| **Inspecionar pessoa ou obra** | Toque curto no mundo (área mínima `48 × 48` dp) | Busca/lista de moradores e prédios próximos; desambiguação visual se houver sobreposição |
| **Mover a câmera** | Arrastar com 1 dedo no modo `Mapa` | Com pincel ativo: mover com 2 dedos **ou** tocar no chip rápido `Mover / Pintar` |
| **Zoom pelas 4 escalas** | Pinça suave ancorada no ponto tocado | Botões `+` e `−` ou chips diretos `Atlas · Cidade · Rua · Pessoa` |
| **Usar poder ou pintar bioma** | Escolher poder + tocar ou arrastar no terreno | Modo *Prévia Segura* com contorno no chão + botão explícito `Aplicar` / `Cancelar` |
| **Ajustar impostos e orçamento** | Arrastar slider em degraus de `5%` com clique tátil | Botões `−5%` e `+5%` laterais para ajuste cirúrgico sem arraste |
| **Dar ordem direta a morador** | Tocar em `Ordem` na ficha → tocar no destino no mapa | Escolher destino numa lista curta de obras/locais disponíveis |
| **Alternar Lentes do Mapa** | Tocar em `👁 Lentes` e escolher o filtro | Legenda flutuante mostra cores + padrões tracejados e botão `Limpar Lente` |

**Regras de ouro contra toques acidentais:**
1. A UI consome o toque primeiro: arrastar um slider de imposto ou rolar uma lista nunca move o mapa nem lança um raio lá atrás.
2. Colocar o segundo dedo para dar zoom cancela imediatamente qualquer pintura ou seleção pendente.
3. Poderes catastróficos (Meteorito, Tremor, Cheia grande) sobre uma cidade habitada oferecem um botão rápido **Guardar Marco Antes** na própria barra do pincel.

## Contrato completo das telas

| Tela / Folha | Conteúdo imediato | Ações principais do jogador | Tratamento de estado vazio / erro |
|---|---|---|---|
| **Meus Mundos** | Miniatura viva da costa, Era, população, cofre e data | Continuar, Duplicar, Ramificar ou Criar Novo | Sem saves: destaque convidativo para criar primeiro mundo ou jogar *A Primeira Cheia* |
| **Gerador de Mundo** | Prévia 3D/mapa instantânea, formato, biomas e riqueza | Sortear semente, ajustar réguas e Fundar | Explica se parâmetros extremos geraram pouca terra fértil e oferece ajuste em 1 toque |
| **Dock de Poderes** | 7 gavetas categorizadas, seletor de raio e modo prévia | Esculpir, pintar biomas, invocar clima/catástrofe ou abençoar | Na *Jornada*, poderes divinos mostram cadeado claro com opção *"Copiar mundo para Modo Livre"* |
| **Construtor & Monumentos** | Obras agrupadas por Era com custo, vagas e prévia no lote | Posicionar obra, traçar estrada/ponte/muralha, priorizar fila | Destaca insumo faltante (ex.: *"Faltam 4 barras de metal"*) e aponta como produzir ou importar |
| **Governo, Impostos & Leis** | Sliders fiscais com prévia ao vivo, orçamento, regime e 11 leis | Ajustar impostos, alocar subsídios, mudar lei, celebrar Festival | Antes da Era 3 (sem moeda), mostra progresso claro para destravar o Mercado e o Tesouro |
| **Audiência na Praça** | Retrato 3D de quem pede, motivo real e prazo restante | Escolher entre 3–4 decisões estratégicas ou *Deixar ao Conselho* | Se o prazo expirou, mostra no diário como o Conselho votou e o impacto aplicado |
| **Morador & Dinastia** | Retrato 3D, humor, saúde, maestria, bolsa do lar e árvore | Seguir, Dar Ordem, Inspirar, Curar, Doar Moedas, Favoritar | Se falecido, exibe memorial honroso, obras de que participou e link direto para descendentes |
| **Diplomacia & Fronteiras** | Mapa regional de relações (`−100` a `+100`), rotas e tratados | Criar rota comercial, propor aliança/casamento, impor embargo ou trégua | Em mapa com 1 única cidade, oferece botão para fundar nova colônia em outra margem/ilha |
| **Crônica & Comparador A/B** | Linha do tempo ilustrada, filtros e visão dupla de futuros | Voltar ao local do evento, abrir marco salvo ou comparar 2 ramos | Sem ancestral comum na mesma data: oferece avançar até igualar o dia sem alterar em segredo |
| **Códice das Margens** | Grade ilustrada de eras, biomas, reações, monumentos e selos | Inspecionar descobertas e dicas de combinações | Silhuetas curiosas indicam pistas sutis de como descobrir novos fenômenos |

## Acessibilidade de primeira classe

- Operação completa com **uma única mão** (sem nunca exigir pinça obrigatória), espelhamento para canhotos em Paisagem, alto contraste, escala de texto `100%`, `125%`, `150%` e `200%`, *Reduzir Movimento* e controles independentes de Música, Ambiente, Efeitos e Vibração.
- **Lentes daltônicas seguras:** toda lente de mapa combina variação de luminosidade com ícones e hachuras/tracejados sobre os lotes críticos (nunca apenas verde vs. vermelho).
- Nomes semânticos (`accessibility_name`) em todos os sliders fiscais, poderes, cartões de audiência e botões de tempo para leitura limpa em TalkBack e VoiceOver.

## Localização PT-BR e EN

Chaves estáveis em inglês nos catálogos `.po`, troca em tempo real sem recarregar cena, parâmetros nomeados idênticos e suporte a pluralização. Nunca persistir texto traduzido dentro do arquivo de save.

| Chave conceitual | Português brasileiro | English |
|---|---|---|
| `dock.powers` | Poderes | Powers |
| `dock.government` | Governo e $ | Gov & Tax |
| `tax.income.label` | Imposto de ofício ({rate}%) | Craft tax ({rate}%) |
| `tax.market.label` | Tarifa de mercado ({rate}%) | Market tariff ({rate}%) |
| `tax.preview.balance` | Prévia: {coins} moedas por estação | Preview: {coins} coins per season |
| `tax.warning.protest` | Risco de protesto e fuga de famílias | Risk of protest and family exodus |
| `city.festival.start` | Celebrar Festival das Águas | Hold Waters Festival |
| `era.unlocked` | Nova era alcançada: {era} | New era reached: {era} |
| `audience.prompt` | Audiência na praça · {faction} | Plaza audience · {faction} |
| `power.meteor.copper` | Meteorito de minério | Ore meteorite |
| `person.action.inspire` | Inspirar | Inspire |
| `person.action.order` | Dar ordem | Give order |
| `world.branch` | Criar outro futuro | Create a new future |
