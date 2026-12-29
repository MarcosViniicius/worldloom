# 04 · Cidades, obras, mercado privado e economia

[Plano](../PLANO.md) · [Eras e experiência](01-experiencia.md) · [Moradores](03-pessoas.md) · [Governo e impostos](05-governo.md) · [Caso F01](06-cronicas.md)

## Clareza total com profundidade real

Ao tocar na praça ou abrir o painel da cidade, o jogador vê em segundos **o pulso vivo do município**: comida, água, saldo do tesouro, humor médio, era atual e qualquer gargalo ativo — e logo abaixo tem controle direto para **construir, definir prioridades, regular reservas ou ajustar impostos**.

Cada setor urbano (*Água*, *Alimentação*, *Obras & Metal*, *Comércio*, *Cuidado & Cultura*, *Defesa*) pode operar em três posturas:
1. **Automático (Delegado):** o prefeito/conselho escolhe obras, aloca mão de obra e mantém estoques equilibrados.
2. **Prioridade Orientada:** o jogador marca o foco da estação (ex.: *Focar em Metalurgia* ou *Expandir Moradia*) e a cidade executa os detalhes.
3. **Ordem Direta do Jogador:** o jogador escolhe exatamente o prédio, a ponte ou o monumento no mapa, desenha a rota e define quem trabalha primeiro.

## Fundação, distritos e expansão territorial

- Escolher local da **Praça**, nome, estandarte (forma, cores e símbolo ribeirinho) e grupo fundador.
- Pacote padrão do Modo Livre / Jornada inicial: 3 lares de 4 pessoas (12 moradores), 3 casas, 1 poço, 2 hortas, 36 porções, 24 madeiras, 12 pedras e 20 moedas no tesouro (o cenário F01 usa seu arranjo canônico próprio).
- O raio inicial cobre `8` passos terrestres a partir da praça e cresce com estradas e **Marcos de Bairro** (`+6` passos conectados por marco). Cada bairro pode ter perfil próprio (*Agrícola*, *Portuário/Mercantil*, *Oficinas/Forja* ou *Residencial/Jardim*) e mostra sua cobertura de água, clínica, guarda e mercado.

## Livro físico de recursos e cadeia econômica

Todas as quantidades autoritativas são **números inteiros**. Nenhum item surge ou some sem lançamento contábil:

**Saldo físico final = saldo inicial + produção + compras/entradas + criação divina explícita − consumo − vendas/saídas − perdas.**

| Recurso | Unidade | Origem principal | Para que serve |
|---|---|---|---|
| **Alimento** | Porções | Hortas, pesqueiros, pomares, currais | 1 porção/pessoa/dia; variedades extras no mercado sobem humor e abastecem festivais |
| **Água** | Doses/dia | Poços, nascentes, canais e cisternas | 1 dose/pessoa/dia + irrigação de várzeas/estepes e combate a incêndios |
| **Madeira** | Unidades | Bosque de coleta e manejo florestal | Casas, barcos, pontes simples, paliçadas, oficinas e lenha de Bruma |
| **Pedra / Argila** | Unidades | Pedreiras, encostas e margens | Poços, pontes de pedra, muralhas, sobrados, canais, forjas e monumentos |
| **Ervas** | Maços | Brejos, matas e hortos medicinais | Insumo da **Clínica** para curar indisposições e prevenir surtos |
| **Minério / Metal** | Barras | Minas na serra ou **Meteorito de Minério** | Fundido na **Forja** (Era 4+) para ferramentas avançadas, comportas e armas da guarda |
| **Ferramentas** | Peças | Oficina (madeira+pedra) ou Forja (metal) | Aceleram obras, dobram durabilidade naval, equipam mestres e habilitam sobrados |
| **Bens de Conforto** | Cestos | Olaria/Oficina (cerâmica, tecidos) e Taverna | Comprados pelas famílias com suas moedas no **Mercado** para subir humor e evoluir casas |
| **Moedas** | Moedas | Cunhagem por trabalho produtivo e comércio | Salários, **impostos**, compras no mercado, orçamento público, audiências, acordos e monumentos |

### Regras sagradas do estoque e da alimentação
- Separar **estoque livre**, **reservado para obras em curso**, **reserva estratégica do celeiro** e **carga em trânsito** (barcos/caravanas).
- Na distribuição diária de alimento base (MVP e crises), cada pessoa consome `1` porção; o rodízio igualitário distribui 1 porção por lar acessível em rodadas sucessivas, rotacionando o primeiro lar a cada dia (fiel ao caso F01).
- Excedentes acima da capacidade da despensa/celeiro aguardam 1 dia no pátio antes de virar perda registrada.

## Como funciona o Mercado Privado (Onde os moradores gastam suas moedas)

A partir da **Era 3 (Remo e Ofício)**, com o **Mercado Local** construído, a economia física ganha vida financeira completa:
1. **Renda do trabalho:** cada adulto que conclui seu turno produtivo recebe renda base (`10` moedas; `+2` se Praticante, `+5` se Mestre). No mesmo ato, desconta-se a alíquota do **Imposto de Ofício** definida pelo jogador (ex.: a 20%, `2` moedas vão ao Tesouro da Cidade e `8` vão à Bolsa do Lar).
2. **Compras das famílias:** no turno de Distribuição, lares com reserva financeira acima de 10 moedas vão ao Mercado comprar:
   - *Refeição variada / quitutes da Taverna* (`2` moedas → `+8` humor no lar);
   - *Bens de Conforto* (`4` moedas → `+12` bem-estar e requisito de evolução residencial);
   - *Materiais e Ferramentas domésticas* (usados automaticamente quando o lar atinge `25` ou `60` moedas para evoluir sua casa para **Nível 2 · Caiada** ou **Nível 3 · Sobrado**!).
3. **Arrecadação comercial:** sobre cada compra no Mercado ou venda a mercadores visitantes incide a **Tarifa de Mercado / Alfândega** configurada pelo jogador, alimentando o cofre público de forma transparente.

## Catálogo de obras e Grandes Monumentos (Eras 1 a 6)

Custos base em Madeira (`M`), Pedra (`P`), Metal (`Fe`), Ferramentas (`F`) e Moedas do Tesouro (`$`), além de jornadas de trabalho adulto (hipóteses iniciais de balanceamento):

| Era | Estrutura | Lote | Custo · Jornadas | Função e impacto visível |
|---:|---|---|---|---|
| 1 | **Praça e Despensa** | 2×2 | Fundação | Coração cívico, guarda 48 porções livres, sedia audiências e festivais |
| 1 | **Casa** *(evolui Nv.1→3)* | 1×1 | 4 M · 2 j | Abriga 4 moradores (ampliação +3 M · 2 j leva a 8 vagas) |
| 1 | **Horta** | 2×2 | 2 M · 2 j | 1 agricultor + água = 8 porções/dia (12 em várzea fértil; 0 se alagada) |
| 1 | **Poço** | 1×1 | 2 M, 2 P · 2 j | Fornece 16 doses diárias de água limpa |
| 1 | **Bosque / Pedreira** | 1×1 / 2×2 | 1 M · 1 j / 3 M · 3 j | Extrai até 3 madeiras/dia ou 2 pedras/dia |
| 1 | **Caminho / Estrada** | 1×1 | 1 j a cada 4 cél. | Liga lotes e reduz custo de caminhada (pedra na Era 4 dobra velocidade) |
| 1 | **Pesqueiro** | 1×1 | 3 M · 2 j | 1 pescador produz 4 porções/dia (+2 perto de cardumes) |
| 2 | **Celeiro Protegido** | 2×1 | 6 M, 2 P · 4 j | Guarda 96 porções estratégicas governadas pela Lei do Celeiro |
| 2 | **Curral de Quintal** | 2×1 | 5 M · 3 j | 1 criador produz 5 porções/dia estáveis mesmo na estação da Bruma |
| 2 | **Olaria / Oficina** | 1×1 | 4 M, 2 P · 3 j | Produz **Ferramentas** básicas ou **Bens de Conforto** (cerâmica/tecidos) |
| 2 | **Ponte de Madeira** | Traçado | 2 M, 1 P / cél. · 2 j | Travessia sobre rios; na Era 4 pode virar **Ponte de Pedra** resistente a tremores |
| 2 | **Dique de Margem** | Traçado | 2 P / cél. · 2 j | Contém cheias normais e protege hortas baixas |
| 3 | **Mercado Local** | 2×2 | 8 M, 4 P · 6 j | Habilita compras privadas dos lares, feiras e **Tarifa de Mercado** |
| 3 | **Cais Ribeirinho** | 2×1 | 6 M, 2 P · 4 j | 1 barqueiro transporta até 12 cargas entre margens, ilhas e cidades |
| 3 | **Escola** | 2×1 | 6 M, 4 P · 5 j | 1 educador forma até 8 crianças/jovens e acelera vocações |
| 3 | **Paliçada e Vigia** | Traçado / 1×1 | 2 M / cél. · 1 j | Protege contra javalis, furtos e incursões leves |
| 4 | **Mina e Forja** | 2×2 / 2×1 | 6 M, 6 P · 6 j | Extrai cobre/ferro da serra/meteorito e forja ferramentas superiores |
| 4 | **Rede de Água e Cisterna** | Traçado / 1×1 | 1 P/cél. · 2 M, 6 P | Estende água por +12 passos e armazena reserva para 3 a 4 dias de seca |
| 4 | **Clínica Herbal** | 2×1 | 6 M, 6 P, 10 $ · 6 j | 1 cuidador usa ervas para curar moradores acamados em 1–2 dias |
| 4 | **Taverna das Margens** | 2×1 | 6 M, 4 P, 12 $ · 5 j | Converte comida extra em convívio noturno (+12 humor, atrai viajantes) |
| 4 | **Posto da Guarda** | 2×1 | 4 M, 8 P, 15 $ · 5 j | 2 guardas patrulham pontes/fronteiras, coíbem contrabando e defendem a vila |
| 5 | **Balsa e Alfândega** | Melhoria Cais | 8 M, 4 P, 2 F, 25 $ | 2 barqueiros, barcos grandes, rotas comerciais externas e cobrança aduaneira |
| 5 | **Escola de Ofícios** | Melhoria Escola | 4 M, 4 P, 2 F, 20 $ | 1 Mestre tutor forma novos Praticantes e Mestres em metade do tempo |
| 5 | **Biblioteca e Arquivo** | 2×2 | 8 M, 8 P, 30 $ · 8 j | Séries históricas, previsões sazonais precisas e prestígio cultural |
| 6 | **Grande Comporta** *(Monumento)* | 3×2 no rio | 20 P, 10 Fe, 4 F, 120 $ | Domina o nível do rio na região inteira, zerando dano de grandes monções |
| 6 | **Farol das Mil Margens** *(Monumento)* | 2×2 na costa | 24 P, 6 Fe, 4 F, 120 $ | Ilumina o mapa à noite, +50% alcance naval e atrai frotas mercantes raras |
| 6 | **Academia Fluvial** *(Monumento)* | 3×3 urbano | 20 M, 24 P, 6 F, 150 $ | Berço de invenções: +15 confiança permanente e formação contínua de Mestres |

## Construção justa, manutenção e diagnóstico

- Toda obra exibe prévia no terreno, recursos necessários, tempo estimado e impacto antes da confirmação. Cancelar devolve materiais ainda não aplicados; demolir recupera 25% dos insumos físicos.
- **Manutenção transparente:** estruturas públicas avançadas (pontes grandes, escola, clínica, guarda, biblioteca) consomem manutenção trimestral/estacional paga pelo orçamento público. Se o jogador zerar o orçamento de manutenção, o prédio não explode: exibe aviso claro de *manutenção pendente / serviço reduzido* até receber reparo ou verba.
- **Diagnóstico em 1 toque:** todo número do painel (*"Faltam 4 porções"*, *"Arrecadação caiu 6 moedas"*, *"3 casas sem água"*) é clicável e aponta no mapa exatamente quais células, rotas ou lares explicam aquele valor.
