# 13 · Pesquisa, decisões de projeto e gestão de riscos

[Plano](../PLANO.md) · [Arquitetura](09-arquitetura.md) · [Colaboração](../AGENTS.md)

Fontes oficiais consultadas em 29/12/2026. Esta página separa **requisitos diretos do usuário**, **decisões de engenharia/design** e **hipóteses numéricas de balanceamento**.

## Referências de jogos e como *Mil Margens* vai além

| Referência | O que inspira | Como *Mil Margens* amplia e torna próprio |
|---|---|---|
| [WorldBox](https://www.superworldbox.com/) e [changelog](https://www.superworldbox.com/changelog) | Prazer imediato de esculpir mundos, pintar biomas, lançar poderes/catástrofes e ver civilizações reagirem | Acrescenta **controle direto de impostos, orçamento, obras, audiências políticas, evolução em 6 Eras, ordens a moradores e ramificação de futuros**, tudo num diorama 3D luminoso |
| [Pocket City 2](https://pocketcitygame.com/) | Clareza de construção urbana, eventos ativos e aproximação até o nível da rua no celular | Conecta a escala da rua à biografia real de cada família, sua poupança doméstica e evolução autônoma das casas |
| [Cities: Skylines II](https://www.paradoxinteractive.com/games/cities-skylines-ii/features/economy-production) | Cadeias rastreáveis entre moradores, produção, impostos, mercado e serviços | Mantém contabilidade em inteiros simples e auditáveis, com lentes visuais limpas e diagnóstico em 1 toque |
| [RimWorld](https://rimworldgame.com/) | Histórias memoráveis nascidas de traços, saúde, crises e convivência | Filtra eventos em crônicas legíveis e **Audiências na Praça** que enriquecem a partida sem microgerenciamento exaustivo |
| [Crusader Kings III](https://www.paradoxinteractive.com/games/crusader-kings-iii/about) | Dinastias, sucessão, casamentos diplomáticos e peso das gerações | Traz linhagens, heranças e alianças familiares para famílias ribeirinhas comuns e casas regentes locais |

Nenhum ativo gráfico, texto, som ou interface dos jogos citados pode ser copiado; toda a direção ribeirinha, regras combinadas e arte são originais.

## Escolha tecnológica

| Alternativa | Avaliação | Motivo da decisão / Gatilho de revisão |
|---|---|---|
| **Godot 4.8 padrão + GDScript tipado** | Cenas em texto amigáveis a múltiplos colaboradores/modelos, 3D leve, UI flexível, i18n nativo e exportação Android/iOS validada | **Escolhido.** Se o processamento de rotas/agentes em mapas `256²` saturar os `6 ms` de CPU em M7–M8 após otimização algorítmica, mover apenas o subnúcleo crítico para GDExtension nativa. |
| Godot C# (.NET) | Bom ecossistema em desktop | Suporte móvel ainda com restrições adicionais na documentação 4.8; evitado para não criar atrito em Android/iOS. |
| Unity / Nativo duplo | Alternativas maduras | Custariam reescrita da fundação já testada em Android físico e duplicação de UI no caso nativo. |

## Registro de decisões rastreáveis (D01–D09)

| ID | Data | Tipo | Decisão vigente | Gatilho de revisão |
|---|---|---|---|---|
| **D01** | 29/12/2026 | Produto | Jogo 100% mobile (Android/iOS), um jogador, offline, sem anúncios, sem energia e sem avanço oculto fora do app. | Apenas por nova ordem explícita do titular. |
| **D02** | 29/12/2026 | Engenharia | Godot 4.8 estável, GDScript estaticamente tipado e simulação determinística em inteiros separada da árvore 3D. | Gargalo medido acima do orçamento de quadro em aparelhos-alvo. |
| **D03** | 29/12/2026 | Arte/Câmera | Diorama 3D ortográfico oblíquo com 4 escalas contínuas (*Atlas, Cidade, Rua, Pessoa*), ciclo atmosférico confortável e lanternas emissivas leves. | Ensaio visual e térmico de M2 e M6 (`Q03`, `Q18`). |
| **D04** | 29/12/2026 | Render | Iniciar com `Compatibility` (já validado em Galaxy A52s) e comparar com `Mobile` na mesma cena em M2.3. | Medição comparativa de FPS, bateria e shaders em aparelhos reais. |
| **D05** | 29/12/2026 | Dados | Mundo único ativo em memória, 4 turnos/dia, gravação atômica rotativa com `SHA-256` e cópias independentes para ramificar futuros. | Crescimento de arquivo em `Q12` (100 anos simulados). |
| **D06** | 29/12/2026 | UX/Idiomas | Paridade obrigatória entre Retrato e Paisagem e entre PT-BR e EN em toda entrega funcional. | Bloqueia aceite de qualquer marco se violado (`P1`). |
| **D07** | 29/12/2026 | Roteiro | Preservar a fatia vertical enxuta e determinística **F01 (A primeira cheia)** até M4 como alicerce antes de abrir toda a amplitude de M5–M9. | Conclusão de M4 (`Q04`, `Q06`). |
| **D08** | 29/12/2026 | Marca | *Mil Margens* permanece como nome de trabalho da ambientação ribeirinha. | Definição comercial antes de M10. |
| **D09** | 29/12/2026 | **Requisito do Usuário** | **Expansão de amplitude interativa e modernização visual:** ampliar o jogo para combinar caixa de areia estilo WorldBox (7 gavetas de poderes, 8 biomas, catástrofes e bênçãos), gestão ativa com sliders de impostos (`0%–40%`), tarifas, orçamento e mercado privado, evolução gradual em **6 Eras** + **Códice**, audiências interativas, festivais, interação direta com moradores, diplomacia/conflitos opcionais e UI moderna/tátil (*Pill Dock*, *Bottom Sheets*, lentes de mapa e VFX). | Revisar balanceamento numérico após testes de diversão de M5 e M6 (`Q20`, `Q21`), mantendo intacta a base F01 já construída. |

## Riscos mapeados e respostas preventivas

| Risco | Como detectar cedo | Resposta arquitetada | Marco |
|---|---|---|---|
| **Amplitude virar excesso de menus confusos** | Jogador demora a achar poderes ou impostos em tela pequena | Concentrar tudo em 5 botões do *Pill Dock* + *Bottom Sheets* que deixam o mapa visível e ações contextuais de 1 toque na seleção | M5–M6 |
| **Inflação ou dinheiro sem utilidade** | Lares acumulam centenas de moedas sem mudança na cidade | Mercado Privado drena moedas para conforto, alimentação variada e evolução autônoma das casas (Nv.1→3), reconciliado em `Q21` | M6 |
| **Efeitos de poderes travarem celular de entrada** | Queda de FPS ao combinar meteorito, fogo e chuva (`Q20`) | *Object pooling* de partículas, lanternas por material emissivo (sem dezenas de `OmniLight3D`) e redução automática de ornamentos | M5–M9 |
| **Falta temporária de Mac / iPhone físico** | Item M1.5 segue aberto em máquina Windows | Manter verificação iOS explicitamente aberta sem fingir aprovação; blindar áreas seguras e resoluções iPhone nos testes automatizados | M1–M10 |
| **Divergência entre modelos colaborando** | Conflito de contratos ou progresso desatualizado | Seguir `AGENTS.md`: uma fonte por regra, contratos tipados em `10-dados.md` e suíte `run_all.gd` rodando limpa a cada alteração | Todos |
