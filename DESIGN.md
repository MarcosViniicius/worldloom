---
name: Mil Margens
version: "2.0"
status: especificacao-expandida
colors:
  fundo: "#EFE8D8"
  superficie: "#FFFBF0"
  tinta: "#182F30"
  acao: "#00685F"
  ouro: "#C88A1E"
  poder: "#B45309"
  dark-fundo: "#102328"
  dark-superficie: "#183238"
  dark-tinta: "#FFF6E4"
  dark-acao: "#82DDC5"
  dark-ouro: "#FFD166"
  dark-poder: "#FDBA74"
spacing: 8
type_ratio: 1.25
---

# Sistema visual de Mil Margens

[Plano](PLANO.md) · [Arte 3D, efeitos e som](docs/07-arte.md) · [Telas, wireframes e gestos](docs/08-interface.md)

## Direção estética: "Diorama Vivo & Instrumentos Táteis"

- **A sensação nos primeiros 3 segundos** — abrir o jogo deve parecer olhar para uma **maquete ribeirinha viva, banhada por luz quente e água cristalina**, cercada por controles modernos, macios ao toque e impecavelmente legíveis.
- **Contraste entre Mundo e Interface** — o mundo 3D é rico, colorido, iluminado por sol dourado ou lanternas noturnas, com espuma no rio, fumaça nas forjas e efeitos vibrantes quando o jogador usa poderes; a interface flutua sobre ele em cápsulas e folhas limpas (*Pill Dock* e *Bottom Sheets*), com sombra suave de elevação, zero poluição visual e resposta elástica instantânea.
- **Ação recompensadora ("Juice" com propósito)** — arrastar o slider de impostos dá pequenos pulsos táteis a cada 5% e atualiza na hora o saldo projetado e o humor da cidade; lançar um poder ilumina o cursor no chão; aprovar um festival faz brotar lanternas e música na praça.

## Superfícies, luz, cor e tipografia

**Superfícies modernas em camadas.** Painéis inspirados em papel cartográfico premium (`superficie`) com cantos generosos (`16` a `24` unidades nos painéis flutuantes, `10` nos botões internos), borda sutil de `1` unidade e sombra externa macia sobre o mapa 3D (sem vidro borrado atrás de texto corrido, preservando desempenho móvel e contraste máximo).

**Luz e atmosfera.** O diorama 3D transita suavemente entre manhã luminosa, tarde vibrante e entardecer âmbar com janelas, barcos e faróis acesos — independentemente do tema Claro ou Escuro escolhido para os painéis da interface.

**Hierarquia cromática viva.** Verde-esmeralda profundo (`acao`) comanda decisões principais; dourado-moeda (`ouro`) identifica impostos, tesouro, comércio e prosperidade; âmbar-divino (`poder`) destaca poderes do criador e inspirações; terracota e coral sinalizam alertas urgentes e conflitos.

**Tipografia.** *Source Serif 4 Semibold* dá personalidade editorial aos nomes de cidades, eras, dinastias e audiências. *Source Sans 3* (Regular, Medium e Semibold) com **algarismos tabulares** garante leitura cirúrgica em sliders fiscais, moedas, estoques e botões. Até a incorporação final dos arquivos licenciados, o protótipo usa a fonte do motor mantendo a mesma escala.

## Paleta semântica da interface

Valores sRGB centralizados no tema Godot (sem hexadecimais espalhados em cenas):

| Papel | Tema Claro | Tema Escuro | Aplicação na interface |
|---|---|---|---|
| `fundo` | `#EFE8D8` | `#102328` | Biblioteca de mundos, Códice e fundos de página cheia |
| `superficie` | `#FFFBF0` | `#183238` | *Pill Dock*, *Bottom Sheets*, cartões de audiência e fichas |
| `superficie_elevada` | `#FFFFFF` | `#1F3E46` | Cabeçalhos fixos, chips selecionados e bolhas de ação rápida |
| `rebaixo` | `#E5DFCE` | `#0C2025` | Trilhos de sliders, barras de orçamento, campos de busca e histórico |
| `tinta` | `#182F30` | `#FFF6E4` | Texto principal, títulos e saldos numéricos |
| `tinta_secundaria` | `#385354` | `#D1E0D9` | Subtítulos, descrições de leis e causas |
| `tinta_muted` | `#536461` | `#A8BFBB` | Metadados, datas antigas e rótulos auxiliares |
| `linha` | `#CEC7B6` | `#39545A` | Divisores internos discretos |
| `linha_forte` | `#727C71` | `#88A6A2` | Contorno de botões secundários e trilhos |
| `acao` | `#00685F` | `#82DDC5` | Ação primária, seleção ativa no dock e confirmação positiva |
| `acao_texto` | `#FFFFFF` | `#102328` | Rótulo sobre botão primário |
| `acao_suave` | `#D5EEE6` | `#214B48` | Fundo de item ativo, aba selecionada e prévia positiva |
| `ouro` | `#9A6700` | `#FFD166` | Tesouro, impostos, moedas, mercado e monumentos |
| `poder` | `#B45309` | `#FDBA74` | Gaveta de poderes divinos, inspiração e eventos raros |
| `foco` | `#005991` | `#A4D6FF` | Anel externo de foco acessível (2 dp + afastamento 2 dp) |
| `sucesso` | `#245F3C` | `#A1E5B0` | Superávit, cura, tratado assinado e casa evoluída |
| `alerta` | `#804700` | `#FFD18B` | Pressão fiscal, seca prevista e audiência aguardando resposta |
| `erro` | `#9C352B` | `#FFB4A7` | Déficit crítico, protesto/revolta, disputa ativa e ação destrutiva |
| `informacao` | `#205B7C` | `#A8D8FF` | Lentes de água/alcance, previsões e dicas do Códice |

Contraste mínimo obrigatório: **4,5:1** para texto normal e **3:1** para texto grande, ícones funcionais e bordas de controles. Nenhum indicador depende apenas de cor — todo estado combina ícone, forma/direção (`▲`, `▼`, `●`) e valor numérico.

## Escala tipográfica, grade e ergonomia de toque

| Papel tipográfico | Tamanho / Entrelinha | Uso |
|---|---|---|
| Metadado / Chip | `13 / 16` | Era, estação, coordenadas e badges auxiliares |
| Corpo e Controle | `16 / 24` | Textos de leitura, leis, audiências e botões (`Semibold`) |
| Subtítulo / Saldo | `20 / 26` | Receita fiscal projetada, seção de painel e nome em lista |
| Título de Ficha | `25 / 32` | Morador, cidade, audiência ou poder selecionado |
| Destaque / Era | `31 / 40` | Abertura de Nova Era, monumento concluído e nome do mundo |
| Capa | `39 / 48` | Tela inicial em larguras compatíveis |

- **Espaçamento base `8`:** `4` interno em chips, `8` entre botões irmãos, `12–16` de preenchimento em cartões, `16` de margem segura externa e `24` entre blocos temáticos.
- **Alvos generosos:** todo botão interativo tem no mínimo **`48 × 48`** unidades lógicas (`dp`/`pt`); botões de decisão principal e ícones centrais do *Pill Dock* têm **`56`** de altura; alças de sliders fiscais têm área sensível de **`48 × 48`** ao redor do pino visual.
- **Duas orientações fluidas:** em **Retrato**, *Pill Dock* na base e folhas deslizantes (*Bottom Sheets*) com paradas em `32%` (resumo rápido), `60%` (gestão confortável) e `92%` (árvore/crônica completa). Em **Paisagem**, o mapa ocupa `60%–68%` da tela e os painéis acoplam-se como coluna flutuante lateral de `310–380` unidades (espelhável para mão esquerda).

## Gramática de componentes modernos

| Componente | Anatomia, interação e feedback |
|---|---|
| **Barra Superior Compacta (Top Pill Bar)** | Cápsula esquerda com Menu, Nome da Cidade, Era e Indicadores-chave clicáveis (`Comida`, `Tesouro $`, `Humor`); cápsula direita com Relógio (`Dia · Estação`), `Pausa`, `1×/2×/4×` e botão de **Lentes do Mapa**. |
| **Dock Flutuante (Creator & Civic Pill Dock)** | Cápsula inferior com 5 entradas principais: `Mapa`, `Poderes` *(7 sub-gavetas estilo WorldBox)*, `Construir`, `Governo & $` e `Crônica`. Ícone ativo ganha pílula preenchida e micro-elevação de 2 dp. |
| **Gaveta de Poderes (Power Tray)** | Abas horizontais das 7 categorias + grade limpa de poderes com ícone expressivo + seletor rápido de raio (`1`, `3`, `5`, `9`) e chip de modo (`Pintar` vs. `Mover Câmera`). |
| **Slider Fiscal com Prévia ao Vivo** | Título + alíquota atual em destaque (`15%`), trilho segmentado em passos de 5%, pulso tátil leve ao arrastar e barra dupla de impacto imediato: `+22 $/estação` em verde/ouro vs. `−4 Confiança` em âmbar. |
| **Ficha com Bolha de Ações Rápidas** | Cabeçalho com retrato 3D animado (ou brasão), barras compactas de necessidades/bolsa familiar e **linha horizontal de pílulas de 1 toque** (`Seguir`, `Inspirar`, `Curar`, `Dar Ordem`, `Doar $`). |
| **Lentes Visuais do Mapa (Data Lenses)** | Menu rápido que tinge suavemente lotes e telhados no 3D: *Normal*, *Riqueza & Impostos*, *Fome & Água*, *Felicidade & Lealdade*, *Cobertura de Serviços*, *Fronteiras & Rotas* e *Risco de Cheia/Fogo*, sempre acompanhado de legenda compacta. |
| **Cartão de Audiência / Evento** | Selo flutuante não-bloqueante sobre a Praça; ao abrir, mostra retrato de quem pede, contexto em 2 frases e 3 a 4 botões largos com custo e consequência explícitos antes do toque. |
| **Banner de Nova Era / Descoberta** | Faixa celebratória elegante no topo (3 segundos, dispensável com 1 toque, sem travar a câmera) ao avançar de Era, erguer Monumento ou desbloquear página do **Códice das Margens**. |

## Micro-interações e polimento ("Game Feel")

- **Transições rápidas e elásticas:** abertura de folhas e troca de abas em `150–180 ms` (*ease-out cubic*), nunca lentas a ponto de atrasar o jogador.
- **Números vivos (*Rolling Counters*):** quando impostos entram ou uma compra grande acontece, o saldo do Tesouro rola suavemente por `250 ms` com pequeno brilho dourado (`ouro`).
- **Modo Reduzir Movimento:** desliga automaticamente saltos elásticos, partículas de interface, inclinação variável da câmera e rolagem numérica, mantendo trocas instantâneas e nítidas.

## Critério de aprovação visual

Validar todas as telas nos menores tamanhos lógicos (`320 × 568`, `360 × 800`, `390 × 844` e equivalentes em paisagem), nos temas Claro e Escuro, em PT-BR e EN e com fonte ampliada até `200%`. Conferir que **pelo menos 70% da tela permanece mostrando o diorama 3D vivo** durante a navegação padrão sem ficha expandida.
