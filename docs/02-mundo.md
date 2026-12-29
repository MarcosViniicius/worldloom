# 02 · Mundos, biomas, tempo e poderes do criador

[Plano](../PLANO.md) · [Experiência](01-experiencia.md) · [Cidades](04-cidades.md) · [Dados](10-dados.md)

## Relógio comum e controle total do tempo

Um dia é a unidade de decisão econômica e social. Cada dia possui quatro turnos iguais: **1. Amanhecer**, **2. Trabalho**, **3. Distribuição** e **4. Fechamento**. A `1×`, cada turno dura `0,5` segundo real (`2` segundos por dia). **15 dias formam uma estação e 4 estações formam um ano de 60 dias** (`2` minutos reais por ano a `1×`, ou `30` segundos a `4×`). O relógio real do telefone nunca avança a partida escondido.

- **Estações com personalidade visual e mecânica:**
  - **Águas** (dias 1–15): chuvas frequentes, rios cheios, pesca abundante, risco maior de cheia nas várzeas baixas.
  - **Flores** (dias 16–30): clima ameno, bônus de regeneração florestal, polinização nos pomares e época favorita para festivais e casamentos.
  - **Sol** (dias 31–45): dias luminosos, secagem rápida de argila/obras, evaporação alta e risco de seca ou incêndio em mata seca.
  - **Bruma** (dias 46–60): neblina matinal nos vales, ventos frios nos planaltos (risco de geada), menor produção agrícola sem estufa/estoque e maior consumo de lenha/abrigo.
- **Controles sempre à mão:** `Pausar/Continuar`, `+1 dia` (avança 4 turnos até o mesmo momento do dia seguinte e volta a pausar), `1×`, `2×` e `4×`.
- **Fila segura na pausa:** o jogador pode pausar o mundo, esculpir um rio, ajustar três impostos, encomendar uma ponte e inspirar dois moradores; tudo mostra prévia imediata e aplica de forma determinística no próximo limite de turno elegível, com opção de cancelar antes da execução.

## Gerador de mundos

1. Escolher o **Modo** (*Livre*, *Jornada* ou *História*), o **Formato Geográfico**, tamanho e semente opcional (copiável e compartilhável como código curto).
2. Ajustar **Cobertura de água** (`20%–80%`), **Relevo** (*suave, médio, escarpado*), **Clima** (*úmido, equilibrado, árido*), **Riqueza mineral** (*escassa, normal, abundante*) e **Frequência de perigos naturais** (*desligada, baixa, normal, intensa*).
3. Visualizar a **prévia interativa instantânea** com marcadores de água doce, solo fértil, jazidas minerais e locais recomendados para fundação.
4. Escolher como começar: **Terra Virgem** (mundo vazio pronto para esculpir), **Primeira Vila** (um povoado inicial), **Bacia Disputada** (2 a 4 vilas autônomas já espalhadas) ou **Criador de Famílias**.

| Formato | Geografia dominante | Dinâmica estratégica e de sandbox |
|---|---|---|
| **Vale** | Rio principal sinuoso cortando colinas e várzeas férteis | Controlar pontes, aproveitar várzeas ricas e domar cheias sazonais |
| **Arquipélago** | Múltiplas ilhas, recifes, enseadas e canais marítimos | Frota de barcos, portos comerciais, faróis e especialização por ilha |
| **Planalto** | Terraços altos, desfiladeiros, cachoeiras e jazidas de pedra/metal | Mineração rica, passagens defensáveis, aquedutos e proteção contra geada |
| **Delta** | Malha ramificada de canais, ilhotas de aluvião e manguezais | Fertilidade altíssima, pontes curtas, preservação ciliar e rotas anfíbias |

**Tamanhos de grade** — **Pequeno** `64 × 64` células (M4 e celulares de entrada), **Médio** `128 × 128`, **Grande** `256 × 256` (após validação térmica `Q18`). Cada célula mede `8 × 8` metros na cena 3D, organizada em blocos de `16 × 16`.

## Os 8 Biomas, recursos e fauna viva

O gerador calcula elevação inteira, nível do mar, drenagem contínua até lagos/oceano, umidade e temperatura para distribuir **8 biomas distintos**, que o jogador também pode pintar manualmente a qualquer momento:

| Bioma | Recursos principais | Efeito no jogo e leitura visual |
|---|---|---|
| **Várzea** | Solo aluvial, argila, junco | Colheita muito alta (+50%), mas vulnerável a cheias; terra escura e margens verdes |
| **Campo** | Terra arável, pasto aberto | Construção fácil e estradas rápidas; gramíneas douradas/verdes ondulando ao vento |
| **Mata Densa** | Madeira renovável, ervas, caça leve | Segura erosão e amortece enchentes; copas volumosas em camadas |
| **Pomar Silvestre** | Frutas, mel, madeira leve | Alimentação variada que sobe humor e saúde; árvores floridas ou carregadas de frutos |
| **Serra Rochosa** | Pedra, cobre, ferro | Passagem íngreme, ótima defesa e berço da metalurgia; lajes claras e veios metálicos |
| **Brejo** | Ervas medicinais, turfa, aves | Absorve água de enchentes, dificulta obras pesadas sem drenagem; vitórias-régias e taboas |
| **Costa e Mangue** | Cardumes ricos, sal, conchas | Ideal para portos, pesqueiros e faróis; areia clara, espuma animada e águas rasas turquesa |
| **Estepe Árida** | Pedra seca, salitre, espaço plano | Exige canais de irrigação ou cisternas para florescer; tons ocre, cactos/arbustos secos |

### Ecossistema e criaturas
A fauna deixa o mapa vivo visualmente e interage de forma clara e leve com a economia:
- **Cardumes e aves aquáticas:** aumentam o rendimento de pesqueiros próximos.
- **Abelhas e polinizadores:** ampliam a colheita de hortas e pomares vizinhos na estação das Flores.
- **Animais de quintal e rebanhos (cabras/aves):** criados em currais a partir da Era 2, fornecem alimento constante mesmo no inverno/Bruma.
- **Javalis e gafanhotos (pragas opcionais/invocáveis):** consomem lavouras desprotegidas até serem afastados por cercas, guardas ou chuva forte.

## As 7 Gavetas de Poderes e Intervenções do Jogador

Inspirado na diversão imediata de *WorldBox*, mas conectado a uma economia e sociedade profundas, o **Dock do Criador** organiza todas as ações em **7 gavetas táteis** (todas ativas no Modo Livre; as administrativas/urbanas/diplomáticas ativas também no Modo Jornada):

### 1. Gaveta de Geografia & Água (Esculpir o Terreno)
| Ferramenta | Efeito determinístico na grade | Proteção e feedback visual |
|---|---|---|
| **Elevar / Baixar Relevo** | Sobe ou desce 1 nível de altura por passagem do pincel | Ondas sutis de poeira/grama; recalcula drenagem e costas na hora |
| **Nivelar Terraço** | Iguala células vizinhas à altura do toque inicial | Ideal para preparar distritos e praças nas encostas |
| **Cavar Canal / Rio** | Rebaixa abaixo da lâmina d'água e conecta fluxos hídricos | Água preenche com espuma branca; barcos passam a navegar pelo novo canal |
| **Abrir Nascente** | Cria fonte permanente de água doce em serra ou colina | Alimenta poços, irrigação e forma córregos águas abaixo |
| **Erguer Dique / Aterro** | Cria barreira elevada contra transbordamento ou aterra brejo | Mostra prévia das células que ficarão protegidas da próxima cheia |

### 2. Gaveta de Biomas, Flora & Fauna (Pintar Vida)
- **Pincéis dos 8 Biomas:** convertem solo compatível instantaneamente (ex.: transformar estepe árida em pomar florido ou várzea).
- **Plantar Floresta / Ervas / Pomar:** preenche recursos naturais maduros prontos para coleta sustentável.
- **Espalhar Vida:** soltar **Cardumes**, **Rebanhos**, **Polinizadores** ou testar a resiliência da vila soltando **Javalis** ou **Nuvem de Gafanhotos**.

### 3. Gaveta de Clima, Bênçãos & Catástrofes (Forças da Natureza)
| Poder | Raio padrão | Duração / Efeito concreto na simulação |
|---|---|---|
| **Chuva Fértil** | 3–9 células | Apaga incêndios, encerra seca local, enche cisternas e dá +25% de produção às hortas por 5 dias |
| **Sol Dourado (Bênção)** | 5 células | Dobra maturação de pomares/hortas, seca lama de obras e dá +15 de humor aos moradores na área |
| **Fonte Pura (Cura Ambiental)** | 3 células | Limpa contaminação de água, remove pragas agrícolas e cura indisposição leve de quem estiver no raio |
| **Seca Escaldante** | 5–9 células | Reduz umidade a zero por 6 dias; hortas sem irrigação caem pela metade e matas ficam inflamáveis |
| **Monção / Cheia Súbita** | Bacia / 5 cél. | Eleva o nível do rio por 3 a 6 dias, alagando várzeas sem dique/comporta |
| **Raio Certeiro** | 1 célula | Atinge ponto exato com clarão e trovão; pode incendiar mata seca ou danificar estrutura desprotegida |
| **Vendaval / Geada** | 5–9 células | Atraso naval temporário (vendaval) ou paralisação agrícola de inverno em terras altas (geada por 4 dias) |
| **Tremor de Terra** | 5 células | Fratura rochas, pode abrir passagem numa serra, danificar pontes antigas e expor pedreiras |
| **Meteorito de Minério** | 3 células | Impacto espetacular com cratera fumegante: destrói obstáculos no centro, mas deposita **rica jazida de cobre e ferro** |

### 4. Gaveta de Pessoas & Dinastias (Toque Humano Direto)
- **Criar Morador ou Família:** posiciona novos habitantes ou abre o Criador de Famílias completo.
- **Inspirar Ideia (Raio Dourado):** concede surto de criatividade (+30 de progresso de ofício ou avanço imediato em prática da cidade).
- **Abençoar Saúde e Vigor:** cura doenças/indisposição na hora e restaura energia e alimentação para 100.
- **Laço de Amizade / Faísca de Rivalidade:** aproxima dois moradores (amizade/parceria futura) ou cria rixa pessoal que afeta votos e vizinhança.
- **Dar Ordem Direta:** seleciona um morador e aponta um destino/tarefa prioritária (*"trabalhar nesta obra"*, *"buscar comida"*, *"mudar para esta casa"*, *"patrulhar ponte"*).
- **Favoritar e Batizar:** fixa estrela na cabeça/ficha, edita nome, título e roupa sem quebrar histórico.

### 5, 6 e 7. Gavetas de Urbanismo, Governo/Impostos e Diplomacia/Conflitos
Integradas diretamente no dock inferior para acesso em 1 toque:
- **Construir (Gaveta 5):** estradas, pontes, habitações, produção, serviços, muralhas e Grandes Monumentos ([detalhes em 04 · Cidades](04-cidades.md)).
- **Governo e Impostos (Gaveta 6):** sliders de alíquotas fiscais, orçamento público, leis, audiências na praça e festivais ([detalhes em 05 · Governo](05-governo.md)).
- **Diplomacia e Conflitos (Gaveta 7):** rotas comerciais, tratados, alianças, trégua/Paz Dourada ou faísca de disputa territorial entre cidades ([detalhes em 05 · Governo](05-governo.md)).

## Regras de pincel, segurança e recuperação

- **Raios selecionáveis:** `0` (célula única precisa), `1`, `3`, `5` e `9` células.
- **Máscara visual e tátil:** antes de aplicar alterações destrutivas em terreno habitado, o contorno mostra células válidas, bloqueadas e quantas casas/obras serão afetadas (com padrão tracejado além da cor).
- **Proteção de vidas e ponto de retorno:** apagar uma casa com poder de terreno **nunca deleta os moradores em silêncio** — eles saem desabrigados procurando abrigo, e para grandes catástrofes manuais o jogo oferece salvar um **marco automático de 1 toque** antes do impacto para que o jogador possa brincar sem medo de estragar sua cidade favorita.

## Ecologia viva e regeneração

| Fenômeno natural | Aviso no mundo | Impacto | Recuperação |
|---|---|---|---|
| **Cheia sazonal** | Régua do cais sobe e água muda de tom 1 dia antes | Inunda células baixas sem dique por 3–6 dias | Água recua, fertiliza várzea (+10% na colheita seguinte) e abre reparos |
| **Seca de verão** | Folhagem amarela 2 dias antes | Hortas sem canal/cisterna produzem metade | Chuva natural/divina ou fim do ciclo de 5 dias |
| **Incêndio** | Fumaça e estalos na mata seca | Avança 1 célula combustível/dia; água e estradas largas servem de aceiro | Brigada de moradores com baldes do poço, chuva ou fim da mata seca |
| **Esgotamento / Regeneração** | Solo ralo ou jazida baixa | Extração cai pela metade | Mata replantada ou em repouso regenera em 2 estações; cobre/ferro são finitos a menos que um novo meteorito caia |
