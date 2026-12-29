# 06 · Crônicas, lendas e futuros alternativos

[Plano](../PLANO.md) · [Governo e impostos](05-governo.md) · [Dados](10-dados.md) · [Provas de aceitação](12-qualidade.md)

## Uma história viva e 100% rastreável

Cada decisão do jogador — seja lançar um meteorito, subir o imposto de mercado para `25%`, perdoar uma dívida em audiência ou construir um grande monumento — vira memória verificável das cidades e famílias. Toda entrada de crônica registra **o fato, o lugar, a data, os envolvidos e o elo direto com a causa**.

**Exemplos de leitura na Crônica**

> **Dia 4 · Estação das Águas · Figueira**  
> A reserva do celeiro entregou 4 porções. A horta da margem continua coberta de água.  
> **Ver a horta** · Quem recebeu · Lei do celeiro

> **Dia 38 · Estação do Sol · Figueira (Era 4)**  
> O Imposto de Ofício subiu de 10% para 30%. O cofre arrecadou +18 moedas, mas 2 lares abriram petição na praça.  
> **Abrir impostos** · Ver lares afetados · Criar outro futuro daqui

## Caso canônico F01 · A primeira cheia

Este caso de referência fixa a matemática determinística para arte, tutorial, simulação isolada (`sim/WorldFactory.kt` e `sim/WorldSimulation.kt`), localização (`ui/theme/Strings.kt`) e recuperação de partidas (`sim/WorldStorage.kt`).

- **Local** — Figueira, no Vale da Amora. Uma praça, duas hortas, poço ativo, celeiro e três casas de quatro moradores. A casa da Amendoeira inclui Lia Moura. Seu irmão Caio vive na casa do Forno. A terceira é a casa do Junco.
- **Ponto comum** — início do dia 1 antes do amanhecer, `12` porções livres e `24` protegidas. Duas hortas com trabalhador e água. Todos os lares ligados à praça. Registrar marco anterior à escolha. Na primeira prova, reiniciar equivale a carregar o cenário original.
- **Choque** — no amanhecer do dia 1 a horta baixa fica indisponível por seis dias completos. A alta fornece `8` porções ao dia. Consumo de `12`. Retomada da baixa no dia 7. Sem importações, perdas, auxílio externo, venda, mudança populacional, nova obra ou outro incidente durante a janela. A rota de entregas da praça às casas continua livre.
- **Decisão excepcional de cenário** — a lei começa fechada. Intervenção tutorial vale no amanhecer do dia 1 antes da distribuição. Abrir permite cobrir apenas o déficit. Delegar escolhe socorro automático. Manter fechada conserva as `24` protegidas.
- **Condição de encerramento** — depois do fechamento do dia 6, antes de produzir no dia 7. A prova mede porções que faltaram, independentemente de quais pessoas foram priorizadas.

| Dia fechado | Produção | Livre ao fim, ambos | Reserva fechada | Falta do dia, fechada | Reserva aberta | Falta do dia, aberta |
|---|---:|---:|---:|---:|---:|---:|
| 1 | 8 | 8 | 24 | 0 | 24 | 0 |
| 2 | 8 | 4 | 24 | 0 | 24 | 0 |
| 3 | 8 | 0 | 24 | 0 | 24 | 0 |
| 4 | 8 | 0 | 24 | 4 | 20 | 0 |
| 5 | 8 | 0 | 24 | 4 | 16 | 0 |
| 6 | 8 | 0 | 24 | 4 | 12 | 0 |

**Total** — a cidade demanda `72` porções. Produz `48` e dispõe de `12` livres no início. Fechada, entrega `60` e faltam `12`. Aberta ou delegada, entrega `72` e restam `12` protegidas. Nos dois casos, saldo inicial total de `36` mais produção de `48` equivale a `84`. O livro concilia entregas e saldo final sem sobras ocultas. No dia 7, sem novo evento, ambas as hortas somam `16` e o saldo livre volta a `4`.

### Coordenadas e lares de referência de F01

Identificar como `F01`, revisão 1, semente `4106`, terreno fixo `64 × 64` no formato Vale. Coordenadas começam em `(0, 0)` a noroeste (`X` a leste, `Y` a sul). Canal nas linhas `30` e `31` com ponte na coluna `31`; praça em `(30, 25)`, horta alta em `(25, 23)`, horta baixa em `(26, 28)`, celeiro em `(33, 25)`, poço em `(30, 23)` e casas em `(28, 25)`, `(28, 26)` e `(28, 27)`, ligadas pelos caminhos da coluna `29` e linha `24`.

| Lar e ID | Moradores em ordem de ID, com idade inicial | Relações e rotina de referência |
|---|---|---|
| `1 · Amendoeira` | 1 Lia Moura, 32 · 2 Nara Luz, 34 · 3 Ivo Luz, 8 · 4 Dália Moura, 63 | Lia e Nara são parceiras e responsáveis por Ivo. Dália é mãe de Lia e Caio. Lia conduz a barca e Nara cultiva a horta alta. |
| `2 · Forno` | 5 Caio Moura, 29 · 6 Bia Reis, 30 · 7 Rui Reis, 6 · 8 Tom Reis, 3 | Caio e Bia são parceiros e responsáveis por Rui e Tom. Caio trabalha na horta baixa, depois ajuda no transporte. |
| `3 · Junco` | 9 Eva Vale, 45 · 10 Sol Vale, 19 · 11 Noa Vale, 13 · 12 Gil Vale, 70 | Gil é pai de Eva. Eva é responsável por Sol e Noa. Sol é adulto independente. Eva cuida do celeiro. |

**Rastreamento de entrega no Dia 4:** rodízio iniciando em `1, 2, 3`. Oito porções livres atendem `3` pessoas do lar 1, `3` do lar 2 e `2` do lar 3. No ramo aberto, as `4` porções da reserva completam `1`, `1` e `2` entregas respectivamente (a ficha do Junco mostra exatamente `2` porções vindas da reserva; no ramo fechado, registra `2` faltas).

## Camadas da crônica

| Escala | O que registra | Apresentação |
|---|---|---|
| **Mundo e Poderes** | Fundação, impacto de meteorito, nova Era alcançada, catástrofes, tratados e ramificações | Marco ilustrado permanente na régua do tempo com atalho para o ponto do mapa |
| **Cidade e Fisco** | Mudanças de impostos, audiências resolvidas, festivais, eleições, monumentos e cercos/tréguas | Resumo consolidado da crise ou reforma com saldo antes/depois |
| **Dinastia e Família** | Casamentos entre cidades, evolução da casa para Sobrado, adoções, migrações e heranças | Nó vivo na árvore genealógica vinculado a todos os parentes |
| **Pessoa e Lendas** | Promoção a Mestre, inspiração divina recebida, ordem heroica cumprida, mandato no conselho | Biografia cronológica no memorial ou ficha ativa |
| **Auditoria Diária** | Entregas, tributos recolhidos, compras na feira e rotas | Detalhe completo por 60 dias, condensado depois em séries estacionais |

## Ramificações ("E se eu tivesse governado diferente?")

Qualquer marco salvo (automático antes de grandes decisões/catástrofes ou criado manualmente pelo jogador) permite abrir **Outro Futuro**:
1. Copia o mundo em limite seguro de turno preservando IDs ancestrais, sementes e histórico anterior, abrindo a nova linha do tempo pausada com nome próprio.
2. O **Comparador A/B** coloca dois ramos com ancestral comum lado a lado (em paisagem) ou em alternância instantânea com câmera sincronizada (em retrato), comparando: **Era alcançada, população, saldo do Tesouro, carga de impostos, número de Sobrados, confiança, monumentos e o destino individual de cada família ancestral**.

## Caso de validação multigeracional e fiscal (M6–M9)

Salvar um marco na **Era 3** com `100` moedas no cofre:
- **Ramo A (Estado Construtor):** subir Imposto de Ofício para `25%`, financiar Forja e Ponte Monumental, compensando a pressão fiscal com Subsídio Alimentar e Festival das Águas.
- **Ramo B (Porto Livre):** baixar Imposto de Ofício para `5%` e Tarifa de Mercado para `0%`, deixando as famílias enriquecerem, evoluírem suas casas para Sobrados e atraírem imigrantes das vilas vizinhas.
Dez anos depois, abrir o Comparador A/B e inspecionar a família de Ivo Luz (filho de Lia e Nara) nos dois universos: verificar endereço, nível da casa, profissão, riqueza acumulada e quem governa a cidade.
