# Mil Margens — plano mestre

[Índice](README.md) · [Estado das entregas](PROGRESSO.md) · [Sistema visual](DESIGN.md) · [Regras de colaboração](AGENTS.md)

## 1. A fantasia central do jogo

**Um mundo vivo na palma da mão onde você pode ser criador divino, governante estrategista ou cronista de uma família — na mesma partida e a qualquer momento.**

À distância, você esculpe um arquipélago com o dedo, faz chover sobre uma várzea seca ou derruba um meteorito de cobre numa serra deserta. As tribos próximas descobrem o minério, fundam forjas e evoluem de cabanas de barro para cidades caiadas com portos movimentados. Ao tocar na praça de Figueira, você assume o leme: sobe o imposto de mercado para 20% a fim de financiar uma grande ponte de pedra, subsidia comida para os lares pobres, resolve uma audiência urgente da guilda dos barqueiros e decreta o Festival das Águas para acalmar os ânimos. Ao aproximar mais um nível, você toca em Lia, a barqueira: vê quanto dinheiro sua família juntou, inspira nela uma nova técnica, cura sua febre ou acompanha seu filho virar mestre construtor. E se quiser saber o que teria acontecido caso tivesse cobrado imposto zero ou declarado embargo à cidade rival? Basta abrir uma cópia daquele dia e comparar os dois futuros.

**Por que o jogo surpreende nos olhos e nas mãos:**
- **Liberdade de WorldBox, mas com sociedade profunda:** você não apenas joga poderes no mapa e assiste bonecos aleatórios; você pode regular impostos, editar leis, traçar rotas comerciais, mediar audiências, erguer monumentos e interagir diretamente com cada pessoa.
- **Evolução visível passo a passo:** o jogador pode entrar por 3 minutos para resolver uma crise e cobrar tributos, ou jogar por semanas evoluindo uma civilização ao longo de **6 Eras** (da Margem Bruta à Grande Bacia) e preenchendo o **Códice das Margens**.
- **Interface moderna, tátil e recompensadora:** diorama 3D luminoso com água viva, lanternas ao entardecer e efeitos de poderes responsivos, combinado a um dock flutuante moderno, lentes coloridas de dados no mapa e controles deslizantes com prévia instantânea das consequências.

### Decisões de produto

| Tema | Direção de projeto |
|---|---|
| Plataforma | Exclusivamente celular. Android é a plataforma de execução e validação dos primeiros marcos. A base continua preparada para a futura exportação iOS. Computador só para desenvolvimento e testes automatizados. |
| Público e ritmo | Quem adora caixas de areia estilo WorldBox, gestão de cidades e histórias emergentes. Sessões de 2 a 40+ minutos, pausa livre, evolução gradual e retorno sempre recompensador. |
| Aparência e UI | Diorama 3D ortográfico rico e colorido (madeira pintada, cerâmica, água viva com espuma, luzes quentes, partículas de poderes) + interface moderna em camadas táteis (*Pill Dock*, *Bottom Sheets* fluidos, lentes de dados e sliders com prévia ao vivo). |
| Tecnologia | Godot 4.8 estável, GDScript tipado, renderizador Compatibility inicialmente (comparado com Mobile em M2). Simulação determinística em grade 2D separada da cena 3D. |
| Interface | Toque fluido com uma ou duas mãos, retrato e paisagem na mesma partida, PT-BR e inglês, feedback tátil e sonoro reativo, alternativas acessíveis a todo gesto complexo. |
| Funcionamento | Um jogador, local, 100% offline, sem conta obrigatória, sem avanço oculto com o app fechado, sem energia/paywall. Sem anúncios ou microtransações em 1.0. |
| Inspirações | Poderes e caixa de areia de **WorldBox**, clareza urbana mobile de **Pocket City 2**, cadeias econômicas de **Cities: Skylines II**, histórias emergentes de **RimWorld** e linhagens/política de **Crusader Kings III**. [Pesquisa e limites](docs/13-decisoes.md). |
| Limite criativo | Universo próprio de povos ribeirinhos fictícios. Mecânicas integradas, nomes, poderes, telas, mapas, arte 3D, efeitos, música e personagens 100% originais. |

### Os 7 pilares que devem permanecer verdadeiros

1. **Liberdade total de papel.** O jogador escolhe a todo instante quanto quer intervir: pode apenas assistir a vila viver sozinha, governar cada imposto e obra como prefeito/guardião, ou usar poderes divinos de caixa de areia.
2. **Toda ação tem reação visível e saborosa.** Subir impostos muda o humor na praça, enche o cofre com moedas animadas e pode gerar protestos ou migração. Jogar chuva fértil faz brotar verde na várzea; inspirar uma artesã acelera a forja.
3. **A escala conecta o global ao íntimo.** Uma lente do mapa mostra onde falta água ou quem está pagando mais imposto; tocar no bairro abre a causa; tocar na casa abre a família, suas moedas, sua saúde e sua história.
4. **Evolução constante para jogar aos poucos.** A civilização progride por **6 Eras** visíveis na arquitetura, nas roupas, nos barcos e nas leis, enquanto o jogador coleciona descobertas no **Códice das Margens** (ou começa com tudo aberto no Modo Livre).
5. **Os moradores mantêm identidade real.** Afastar a câmera para o Atlas, acelerar para 4× ou trocar de idioma nunca substitui indivíduos por estatísticas falsas nem muda o resultado determinístico da simulação.
6. **As consequências deixam marcas e permitem "e se?".** Cheias deixam marcas nas paredes, monumentos guardam o nome de quem os construiu, leis revogadas ficam na ata e qualquer marco salvo pode virar um universo paralelo comparável.
7. **O telefone define o orçamento técnico.** Riqueza visual vem de direção de arte inteligente, shaders leves, instanciamento (`MultiMesh`) e micro-interações fluidas — se o aparelho aquecer, reduzimos ornamentos antes de sacrificar FPS ou integridade da simulação.

## 2. O que o jogador pode fazer (Visão Geral de Interações)

| Camada de interação | Ações diretas nas mãos do jogador |
|---|---|
| **1. Poderes de Mundo (Sandbox)** | Esculpir montanhas, vales, ilhas e canais; pintar 8 biomas; plantar florestas e cardumes; soltar fauna, polinizadores ou pragas; invocar chuva fértil, seca, cheia, raio, vendaval, geada, tremor de terra, bênção de fartura ou meteorito de minério raro. |
| **2. Impostos e Economia** | Ajustar sliders de **Imposto de Renda/Ofício (0%–40%)**, **Tarifa de Mercado/Alfândega (0%–30%)** e **Tributo Territorial**; distribuir o orçamento entre Subsídio Alimentar, Obras, Saúde/Ensino, Defesa e Festivais; regular reservas do celeiro e rotas de comércio. |
| **3. Cidade, Obras e Eras** | Fundar vilas, desenhar estradas, pontes, canais de irrigação, muralhas, portos, mercados, oficinas, forjas, clínicas, escolas, tavernas e **Monumentos Regionais**, evoluindo o assentamento ao longo de **6 Eras**. |
| **4. Leis, Audiências e Política** | Escolher o regime (Assembleia, Conselho, Dinastia Familiar ou Administração Direta), aprovar decretos trabalhistas, migratórios e ambientais, responder a **Audiências Interativas** trazidas por guildas e moradores, e decretar **Festivais** na praça. |
| **5. Pessoas e Dinastias** | Criar famílias personalizadas, batizar, editar traços, **inspirar descobertas**, **curar doenças**, **acalmar ou atiçar rivalidades**, **dar ordens diretas** a um morador selecionado, acompanhar a evolução da casa da família e seguir seus descendentes. |
| **6. Diplomacia e Conflitos** | Firmar tratados comerciais, casamentos entre cidades, obras conjuntas e alianças defensivas; impor embargos, disputar fronteiras, erguer torres de guarda, assistir ou intervir em cercos/incursões — ou ativar **Paz Permanente** a qualquer hora. |
| **7. Tempo e Multiverso** | Pausar, avançar `+1 dia`, acelerar até `4×`, ativar **Lentes Visuais** sobre o mapa, salvar marcos históricos, criar ramificações ("outro futuro") e comparar dois mundos lado a lado. |

## 3. A partida em quatro ritmos de sessão

| Tempo disponível | Experiência típica | O que fica evoluindo para a próxima sessão |
|---|---|---|
| **3 minutos** | Abrir o resumo rápido, conferir o cofre, responder a uma audiência de mercadores, ajustar o imposto de 15% para 10% e ativar um festival. | Humor renovado na cidade, novo acordo comercial em andamento e saldo atualizado. |
| **10 minutos** | Esculpir uma península nova, lançar um meteorito de cobre, fundar um distrito minerador, construir uma forja e levar a vila para a Era da Pedra e Metal. | Ferramentas melhores circulando no mercado, casas evoluindo para alvenaria e novo selo no Códice. |
| **25 minutos** | Mediar uma tensão entre duas cidades ribeirinhas, erguer paliçadas ou negociar uma ponte comum, acompanhar o filho de Lia assumir o conselho. | Tratado regional ou fronteira redesenhada, linhagem na segunda geração e crônica ilustrada. |
| **Longo prazo (dias/semanas)** | Evoluir da Era 1 à Era 6 no modo Jornada, erguer os Grandes Monumentos, completar desafios e comparar linhas do tempo divergentes. | Uma civilização inteira com história rastreável, monumentos permanentes e Códice completo. |

## 4. Escopo de evolução até a versão 1.0

| Dimensão | Prova vertical, M4 | MVP Ampliado, M6 | Versão 1.0 Completa, M10 |
|---|---|---|---|
| **Mundo e Poderes** | Vale pequeno 64×64 e cheia controlada (F01) | Gerador com prévia, pincéis de relevo/água/flora, clima básico e bênçãos | 4 formatos de mapa, 8 biomas, fauna/pragas, 7 gavetas completas de poderes e catástrofes (incluindo tremor e meteorito) |
| **Economia e Impostos** | Produção física, consumo e reserva do celeiro | Moeda circulante, mercado local, sliders de impostos e orçamento, reação popular e Eras 1–4 | 6 Eras completas, alfândega, contratos regionais, melhorias residenciais autônomas e Grandes Monumentos |
| **Cidades e Obras** | Vila inicial com hortas, poço, casas, ponte e celeiro | Fundação livre, fila de obras, prioridades por setor, lentes visuais do mapa e gestor automático | Distritos especializados, muralhas/guarda, irrigação avançada, guildas, tavernas, clínicas, escolas de ofício e portos |
| **Pessoas e Interação** | 12 moradores identificáveis, seleção e seguimento de Lia | Criador de famílias, favoritos, ordens diretas básicas, inspirar/curar e evolução de moradia | Ciclo biográfico completo, saúde/clínica, maestria, rivalidades/amizades, herança e árvores multigeracionais |
| **Governo e Conflitos** | Escolha direta ou delegada sobre a reserva | Leis municipais, confiança, protestos fiscais e primeiras Audiências na Praça | 4 regimes, eleições, catálogo rico de Audiências, Festivais, diplomacia, alianças e disputas/defesa (com opção de Paz Permanente) |
| **UI, Arte e Celular** | Diorama inicial em retrato/paisagem, PT-BR/EN e APK Android | *Pill Dock* moderno, *Bottom Sheets*, lentes do mapa, sliders táteis, retomada e saves rotativos | Iluminação dinâmica/lanternas, efeitos de poderes, áudio reativo, comparador A/B, Códice e matriz Android + iOS assinável |

**Fora de 1.0** permanecem multiplayer online, servidores em nuvem, simulação em segundo plano com o app fechado, combate sangrento/gore (conflitos mantêm estética artesanal de diorama com guardas, cercos, bloqueios e recuos), câmera em primeira pessoa, loja com dinheiro real e execução de scripts arbitrários em saves.

## 5. Roteiro de produção (M0 a M10)

Cada marco entrega um incremento jogável e verificável. A numeração define dependência técnica e criativa, não meses fixos. Itens detalhados ficam em [Progresso](PROGRESSO.md) e provas em [Qualidade](docs/12-qualidade.md).

### M0 · Especificação geral e expansão interativa
- **Entrega** — plano mestre, regras de caixa de areia, economia fiscal, evolução em 6 eras, audiências, sistema visual moderno, arquitetura e matriz de qualidade.
- **Saída** — documentos consistentes entre raiz e `/docs`, caso canônico F01 preservado e roteiro claro para evolução incremental.

### M1 · Fundação móvel
- **Entrada** — M0. Projeto Godot 4.8 em `game/`, controle de versão, relógio de turnos, pausa no ciclo de vida móvel, PT-BR e EN, área segura e exportação de teste.
- **Saída** — importação limpa, suíte sem janela aprovada e abertura validada em Android. Testes no iPhone ficam para quando houver aparelho e acesso a Mac.

### M2 · Diorama vivo e toque fluido
- **Entrada** — M1. Trecho autoral do rio com ponte, casas, hortas, celeiro, árvores e Lia animada; câmera nas 4 escalas, pinça ancorada e seleção confiável de alvos próximos.
- **Saída** — leitura clara em retrato e paisagem, comparação de renderizador (`Compatibility` vs `Mobile`) e orçamento visual medido.

### M3 · Núcleo determinístico reproduzível
- **Entrada** — contratos de M1. Relógio, comandos idempotentes, fluxos pseudoaleatórios separados, gerador de vale, estoques, distribuição e instantâneo JSON validado.
- **Saída** — balanço exato de F01 em 1×, 2× e 4×, restauração no meio da partida sem divergência e zero estoques negativos.

### M4 · A primeira cheia (Fatia vertical inicial)
- **Entrada** — M1, M2 e M3. Partida curta completa no Vale da Amora com 12 moradores, cheia na horta baixa, escolha sobre o celeiro (abrir, manter fechada ou delegar), visualização das entregas e repetição.
- **Saída** — teste de compreensão (`Q06`) aprovado com resultado visual fiel ao núcleo lógico.

### M5 · Caixa de areia, poderes do criador e famílias
- **Entrada** — M4. Implementar o *Pill Dock* moderno, gerador de mundos com prévia, pincéis de terreno/água/biomas, primeiros poderes climáticos e de vida (chuva, seca, cheia, raio, bênção, inspirar e curar morador, ordem direta), criador de famílias e biblioteca com salvamento rotativo.
- **Saída** — jogador consegue esculpir um mundo do zero, povoar com famílias próprias, usar poderes com feedback visual imediato e recuperar saves com segurança (`Q05`, `Q07`, `Q08`, `Q20`).

### M6 · Economia viva, impostos, obras e eras iniciais (MVP Ampliado)
- **Entrada** — M5. Ativar obras construíveis, Eras 1 a 4, moeda circulante, mercado privado, melhoria autônoma das casas, painel de **Impostos e Orçamento** com sliders e reação popular, lentes visuais do mapa, primeiras Audiências na Praça e ramificação de futuros.
- **Saída** — sessão de 20+ minutos onde o jogador constrói, regula impostos, sente o impacto na felicidade/riqueza/migração, evolui a vila até Cidade e cria outro futuro sem corromper a origem (`Q10`, `Q11`, `Q21`).

### M7 · Gerações, saúde, maestria, 8 biomas e grandes catástrofes
- **Entrada** — M6. Completar calendário biográfico, doenças e clínica, escola e maestria de ofícios, 4 formatos geográficos, 8 biomas, fauna/pragas, incêndios, geadas, tremores, meteorito de minério, Eras 5 e 6 e **Códice das Margens**.
- **Saída** — simulação de 100 anos estável sem interface (`Q12`), linhagens consistentes (`Q09`) e progressão tecnológica completa.

### M8 · Governos, audiências, festivais, diplomacia e conflitos
- **Entrada** — M7. Completar os 4 regimes políticos, eleições, catálogo expandido de Audiências Interativas, Festivais na praça, comércio e alfândega entre cidades, casamentos diplomáticos, alianças, muralhas/guardas e disputas territoriais/incursões (com chave de Paz Permanente).
- **Saída** — múltiplas cidades negociam, competem por contribuintes, defendem fronteiras ou firmam federação pacífica com saldos auditáveis (`Q13`, `Q14`, `Q22`).

### M9 · Monumentos, acabamento visual, áudio reativo e histórias
- **Entrada** — M8. Grandes Monumentos, iluminação de entardecer com lanternas acesas, polimento de partículas e micro-interações de UI, paisagem sonora e feedback tátil, árvore genealógica completa, comparador A/B de mundos e pacote de Histórias/Jornada.
- **Saída** — experiência visual e sonora coesa, fluida a uma mão, sem textos truncados e com licenças auditadas (`Q15`, `Q16`).

### M10 · Validação térmica e candidato de lançamento 1.0
- **Entrada** — M9. Congelamento de esquema, testes de migração de saves, bateria de 30 minutos de aquecimento (`Q18`) na matriz Android e iOS, acessibilidade assistiva e pacotes assináveis.
- **Saída** — zero defeitos P0/P1, desempenho sustentado e candidato 1.0 arquivado (`Q17`, `Q18`, `Q19`).

## 6. Como proteger a qualidade diante de um escopo amplo

A amplitude vem de **sistemas modulares que conversam entre si**, não de minigames soltos:
- O mesmo estoque físico e a mesma moeda alimentam impostos, mercado, obras, festivais, audiências e diplomacia.
- Os mesmos poderes do jogador alteram temperatura, água, altura, recursos ou estado dos moradores na grade, deixando a simulação reagir organicamente.
- Se um aparelho de entrada perder quadros em mapas gigantes com muitos efeitos, o jogo reduz partículas secundárias, sombras dinâmicas e densidade de multidão periférica automaticamente, preservando a beleza do diorama central, a nitidez da interface moderna e 100% das regras de decisão.

## 7. Critério final de sucesso

O jogador abre *Mil Margens* no celular, sente prazer imediato no visual vivo do diorama e na resposta macia da interface. Em poucos toques, esculpe uma baía, faz cair um meteorito de minério, vê sua vila crescer até virar uma cidade iluminada por lanternas, ajusta os impostos para bancar uma grande ponte, resolve o pedido urgente dos barqueiros, abençoa sua família favorita e observa as consequências se desdobrarem por gerações — com vontade genuína de jogar "só mais uma estação".
