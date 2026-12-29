# 03 · Moradores, interação direta, lares e dinastias

[Plano](../PLANO.md) · [Mundo e poderes](02-mundo.md) · [Cidades e economia](04-cidades.md) · [Governo e impostos](05-governo.md)

## O que torna cada pessoa viva e única

Toda pessoa tem identificador permanente, nome e título editáveis, aniversário, aparência, pronomes, traços de personalidade, nível de maestria, saúde, humor, lar atual, bolsa familiar, ocupação, objetivo imediato, vínculos sociais e memórias marcantes. A ficha responde em três segundos: **Quem é? O que está fazendo e por quê? Quanto seu lar prosperou? O que posso fazer com ela agora?**

**Exemplo de ficha interativa**

> **Lia Moura · 32 anos · Praticante Barqueira**  
> Casa da Amendoeira *(Nível 2 · Caiada · 34 moedas)* · Humor: Confiante (78)  
> Levando cestos ao celeiro — a horta baixa alagou. Pagou 1 moeda de imposto hoje.  
> Parceira de Nara · Irmã de Caio (Casa do Forno)  
> **Ações rápidas:** `Seguir` · `Dar Ordem` · `Inspirar` · `Curar` · `Doar Moedas` · `Ver Árvore`

Nenhuma frase aparece sem lastro real na simulação: se Lia carrega comida, aquela carga saiu de um estoque real; se pagou imposto, essa moeda entrou no cofre da cidade.

## Interação direta do jogador com moradores

Ao tocar em qualquer pessoa no mapa, além de inspecionar sua vida, o jogador dispõe de **ações diretas imediatas** (respeitando as regras do Modo Livre ou Modo Jornada):

| Ação direta | O que faz na hora | Disponibilidade |
|---|---|---|
| **Seguir de Perto** | Ancora a câmera na escala *Pessoa*, inclinando o ângulo para ver expressões, ferramentas e entregas | Todos os modos |
| **Dar Ordem Prioritária** | Aponta um prédio, recurso ou lote para a pessoa priorizar hoje (*trabalhar nesta obra*, *colher aqui*, *patrulhar ponte*, *descansar*) | Livre e Jornada (1 ordem ativa por vez por morador; expira ao concluir o turno/tarefa) |
| **Conceder Bolsa / Auxílio** | Transfere `5` ou `20` moedas do Tesouro Municipal diretamente para o lar daquela pessoa (+afinidade e alívio imediato) | Livre e Jornada (na Era 3+, com saldo no tesouro) |
| **Convidar ao Conselho / Guarda** | Nomeia ou indica um adulto qualificado para vaga aberta na guarda, tutoria ou administração direta | Livre e Jornada (conforme regime vigente) |
| **Inspirar Ideia** *(Poder)* | Raio dourado: +30 turnos de experiência no ofício atual (ou acelera 1 marca de prática da cidade) e +20 de humor | Modo Livre (e recompensa rara de evento na Jornada) |
| **Curar & Vigor** *(Poder)* | Remove qualquer doença/indisposição instantaneamente e restaura comida, água e descanso para 100 | Modo Livre |
| **Laço ou Faísca** *(Poder)* | Aproxima dois moradores (+25 afinidade para amizade/união) ou planta uma rivalidade (−25 afinidade) | Modo Livre |
| **Favoritar e Personalizar** | Destaca com estrela no mapa/crônica e permite editar nome, sobrenome, título honorífico e cor do traje | Todos os modos |

## Criador de famílias e invariantes genealógicos

No rascunho atual de Vale, marque primeiro os nove lotes da vila e abra **Família**. O protótipo salva um lar fundador com até oito moradores, valida filiação, adoção e tutela em conjunto e mostra os integrantes na vista 3D. A união entre famílias, a árvore histórica e a vida econômica entram com a simulação urbana.

1. Escolher cidade e casa disponível (ou fundar novo lar com abrigo inicial), exibindo vagas, água e demanda diária adicional.
2. Criar de `1` a `8` moradores de uma vez: escolher nome, aparência, idade, pronomes, até **2 traços** e vocação inicial, ou sortear grupos prontos com prévia travada.
3. Definir laços de filiação (biológica ou adoção), parceria, fraternidade e tutela em árvore visual ou lista acessível, validando tudo de forma atômica (um erro destaca o elo inválido sem criar meia família).

### Invariantes obrigatórios
- **Pessoa** é o indivíduo; **Lar** compartilha teto, despensa doméstica e bolsa de moedas (máximo 8 integrantes); **Família / Dinastia** é a rede histórica de parentesco através das gerações e cidades.
- Toda pessoa viva pertence a exatamente um lar ativo (incluindo alojamento provisório em mudança ou pós-desastre).
- Proibir ciclos de ancestralidade, parceria com menores, união entre parentes diretos/irmãos ou tutela inválida. Responsável criado deve ser adulto e ao menos 16 anos mais velho na filiação direta. Adoção e nascimento têm idênticos direitos civis e sucessórios.
- Falecimento encerra trabalho, voto e vaga residencial, mantendo intactos nome, obras construídas, retrato memorial e árvore genealógica. Menores órfãos recebem tutela de parente adulto elegível ou acolhimento comunitário no mesmo turno.

## Riqueza doméstica e evolução das casas

As famílias não são peças estáticas: a partir da **Era 3**, os trabalhadores ganham moedas, pagam impostos e usam a poupança do lar no **Mercado Local** para melhorar a própria vida e evoluir sua moradia no mapa:

| Nível da residência | Condição para evoluir | Mudança visual e benefício aos moradores |
|---|---|---|
| **Nível 1 · Cabana / Casa Simples** | Construção base (4 vagas, ampliável para 8) | Paredes rústicas e telhado simples; abrigo básico |
| **Nível 2 · Casa Caiada com Quintal** | Lar acumula ≥ 25 moedas livres + compra madeira/cerâmica no mercado | Fachada clara, horta de temperos/flores, +10 recuperação de descanso e proteção contra frio na Bruma |
| **Nível 3 · Sobrado Ribeirinho** | Era 4+, ≥ 60 moedas livres + ferramentas e pedra no mercado | Dois andares com varanda e lanterna acesa à noite, comporta até 8 pessoas com folga, +15 humor e prestígio cívico |

Se os impostos subirem demais (ex.: >30%), a poupança dos lares seca, a evolução urbana desacelera e famílias prósperas podem decidir migrar para outra cidade com impostos mais justos.

## Saúde, educação e maestria de ofícios

### Saúde e Clínica (Ciclo fechado)
- **O que gera Indisposição:** passar 3+ dias seguidos com fome/sede, enfrentar geada na Bruma sem casa Nível 2/lenha, beber de poço atingido por contaminação ou sofrer pequeno incidente em pedreira/forja/incêndio.
- **Graus e tratamento:**
  - *Indisposição Leve* (3 dias): caminha mais devagar e produz metade em tarefas pesadas.
  - *Acamado* (5 dias): permanece em casa, suspende o ofício e pede cuidado de um familiar ou da **Clínica**.
  - **Clínica ativa com Ervas Medicinais:** atende moradores acamados, reduzindo o tempo de recuperação para `1–2` dias e bloqueando contágio em bairros densos.
- **Emergência grave:** no modo tranquilo ninguém morre por privação; no modo comum (a partir de M7), 7 dias seguidos com comida ou água em zero abrem alerta crítico de saúde por mais 3 dias — oferecendo refúgio, subsídio ou socorro antes de qualquer falecimento.

### Educação e Maestria
| Faixa etária | Papel na comunidade | Efeito educacional |
|---|---|---|
| **0–5 anos** | Brincar e receber cuidado | Sem exigência produtiva; precisa de adulto no lar ou rede de cuidado |
| **6–12 anos** | Escola básica e descoberta | Na **Escola**, descobre vocação favorita e ganha base cultural |
| **13–17 anos** | Aprendizagem supervisionada | Cada dois dias na **Escola** ou **Escola de Ofícios** equivalem a `+3` turnos de experiência prática |
| **18–59 anos** | Trabalho pleno, voto, guarda, conselho e fundação de lar | Evolui de **Iniciante** (`0`) → **Praticante** (`30` turnos) → **Mestre** (`120` turnos) |
| **60+ anos** | Tutoria, conselho, ofício leve e memória oral | Transmite experiência mais rápido aos jovens e preserva crônicas antigas |

- **Praticante** (`30+` turnos no ofício): +5 na pontuação da tarefa, +2 moedas de renda diária na Era monetária e produz `+1` unidade bônus a cada 3 dias trabalhados com ferramenta.
- **Mestre** (`120+` turnos): +10 na escolha, +5 moedas de renda, habilita **obras e receitas superiores** (ferramentas de ferro, balsas rápidas, monumentos) e pode lecionar na Escola de Ofícios.

## Personalidade, rotina diária e reação política

Cada pessoa possui indicadores inteiros de `0` a `100` para **Comida**, **Água**, **Descanso**, **Segurança**, **Saúde** e **Humor/Convívio**.
- **Traços de personalidade (até 2 por pessoa):** *Curioso* (estudo/inovação), *Dedicado* (ofício), *Sociável* (festas/taverna), *Prudente* (evita risco), *Solidário* (cuida de vizinhos), *Ambicioso* (busca riqueza/conselho), *Valente* (guarda/defesa), *Artífice* (obras/forja), *Austero* (poupa moedas) e *Rebelde* (primeiro a protestar contra impostos altos ou decretos autoritários).
- **Decisão diária determinística:**
  1. Proteção imediata (fugir de fogo/cheia/incursão, buscar tratamento se acamado ou acudir criança dependente).
  2. Ordem direta do jogador (se ativa e viável).
  3. Pontuação das melhores alternativas locais (urgência da necessidade + bônus de maestria + traço pessoal + prioridade/salário municipal − custo de deslocamento), mantendo a tarefa atual se a diferença for menor que 10 pontos e desempatando por ID.
  4. Conciliação no fechamento: 1 porção de comida e 1 dose de água atendem o dia; comprar comida variada ou bens de conforto no mercado soma `+10` a `+15` no Humor; festivais somam `+20`.

## Vínculos, rivalidades, migração e herança

- Até `12` vínculos sociais ativos além do parentesco permanente. Ajuda mútua, trabalho lado a lado e festivais sobem afinidade (`+5` a `+10`); quebras de acordo, disputas de lote ou faísca divina criam rivalidades (`−8` a `−25`).
- **Migração orgânica:** se um lar passar 7 dias em privação ou enfrentar impostos extorsivos com humor abaixo de 25, compara sua cidade com cidades vizinhas conhecidas (segurança, impostos, vagas de casa, comida e parentes). Se outra cidade superar a atual em `20+` pontos, a família faz as malas e viaja de barco ou estrada levando sua bolsa de moedas!
- **Herança justa:** no falecimento, o patrimônio pessoal quita pendências locais e divide-se em partes inteiras iguais entre herdeiros conforme a lei municipal (ou vai ao fundo público na ausência de sucessores), registrando tudo na crônica da dinastia.

## Provas obrigatórias do domínio de pessoas
- Dar ordem direta a um morador, pausar, salvar e recarregar mantendo o mesmo destino e resultado.
- Subir imposto acima de 35% por duas estações e verificar queda de poupança doméstica, protesto de moradores com traço *Rebelde* e tentativa de migração para cidade vizinha de imposto baixo.
- Acompanhar uma jovem da Escola até virar Mestre Ferreira, construir obra avançada e deixar herança e sobrado para seus filhos adotivos.
