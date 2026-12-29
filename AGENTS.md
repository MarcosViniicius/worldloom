# Como trabalhar em Mil Margens

Este repositório começou por uma especificação. O pedido que originou M0 limitou a entrega a documentação. Uma nova solicitação de implementação pode iniciar M1. Não confundir uma tarefa descrita para o futuro com autorização para executá-la na sessão atual.

## Antes de alterar o projeto

1. Ler [README](README.md), [plano mestre](PLANO.md) e [progresso real](PROGRESSO.md). Conferir também as mudanças locais. Não descartar trabalho existente.
2. Identificar o primeiro item liberado pelo pedido atual. Ler os documentos donos das regras, os testes de aceite correspondentes e as [decisões](docs/13-decisoes.md). Ao mexer em qualquer tela, incluir [DESIGN](DESIGN.md) e [interface](docs/08-interface.md).
3. Declarar no registro da tarefa a pessoa ou modelo responsável, arquivos ou módulos afetados, dependências e evidência esperada. Se a tarefa for só análise, evitar alterações fora do pedido.
4. Distinguir requisito do usuário, decisão de projeto, hipótese numérica e estado implementado. A instrução atual do usuário prevalece sobre planos anteriores. Este guia não autoriza publicação, instalação em telefone de terceiros, envio de arquivos ou uso de credenciais.

## Uma fonte para cada regra

| Tema | Fonte de verdade |
|---|---|
| Objetivo, escopo e ordem | [PLANO.md](PLANO.md) |
| Status e pendência | [PROGRESSO.md](PROGRESSO.md) |
| Mecânicas | [Experiência](docs/01-experiencia.md), [mundo](docs/02-mundo.md), [pessoas](docs/03-pessoas.md), [cidade](docs/04-cidades.md), [governo](docs/05-governo.md) |
| Caso de referência, memória e comparação | [Crônicas](docs/06-cronicas.md) |
| Visual, arte e navegação | [DESIGN.md](DESIGN.md), [arte](docs/07-arte.md), [interface](docs/08-interface.md) |
| Fronteiras de módulos e dados persistidos | [Arquitetura](docs/09-arquitetura.md) e [dados](docs/10-dados.md) |
| Ambiente, comandos e testes | [Compilação](docs/11-compilacao.md) e [qualidade](docs/12-qualidade.md) |

Se duas páginas divergirem, consultar a fonte do assunto e o registro de decisões. Corrigir resumo e referência na mesma mudança. Se houver risco de perder dados ou contrariar requisito do usuário, manter o estado seguro, registrar o conflito específico e avançar o que for independente. Não fazer uma segunda implementação para contornar a divergência.

## Trabalho entre vários modelos

As frentes abaixo definem propriedade de arquivos, sem exigir execução simultânea ou criação de agentes. Uma pessoa pode ocupar várias frentes. Se houver mais de um colaborador, combinar reservas de tarefa antes das alterações e usar uma frente de integração para arquivos compartilhados.

| Frente | Responsabilidade | Combinar antes de mudar |
|---|---|---|
| Integração | Sessão, ciclo de vida, projeto Godot, perfis de exportação, revisão e progresso central | Versão do motor, entradas da cena e integração das entregas |
| Simulação | Calendário, terreno, economia, população e política | Comandos públicos, determinismo, idioma neutro e casos de referência |
| Apresentação | Arte, câmera, animação, toque e áudio | Unidades, seleção, níveis de detalhe e orçamento |
| Experiência | Tema, painéis, navegação, acessibilidade e traduções | Contratos de leitura, design, nomes das chaves e duas orientações |
| Dados e qualidade | Persistência, migração, testes, relatórios e desempenho | Esquema, cargas de referência, arquivos de teste e compatibilidade |

- Uma tarefa por alteração coerente. Identificar pelo código do marco e item, como M3.2. Se usar branches, preferir nomes curtos como m3-2-estoques. Não misturar refatoração geral, troca de motor e entrega funcional.
- Um responsável por arquivo compartilhado de cada vez. Em frentes concorrentes, manter as notas na entrega da tarefa e consolidar o progresso por integração. Separar cenas por responsabilidade para evitar conflitos de edição.
- Antes de dividir trabalho, acordar entrada, saída, dono dos dados, situação de erro e exemplo verificável. Ordem de integração recomendada para nova regra — contrato e teste, domínio, apresentação, tradução, persistência, prova completa.
- Cada modelo registra o que realmente alterou e as limitações. Não apagar alterações alheias, inventar resultados, marcar testes não executados como aprovados ou declarar funcionamento em iOS com base só no Android.
- Alteração que muda comportamento salvo exige avaliação de migração. Alteração visual exige prova no menor tamanho em ambas as orientações. Texto novo exige PT-BR e EN na mesma entrega. Ajuste econômico exige reconciliação e nova execução de F01 se tocar a cadeia de alimento.

## Critério de conclusão por tarefa

- [ ] Entrega corresponde ao pedido e ao marco. Sem dependências ou mudanças amplas sem justificativa.
- [ ] Caminho normal, erro e recuperação relevantes foram testados. Evidência identifica versão, ambiente e resultado.
- [ ] Quando aplicável, rotação, pausa, restauração, acessibilidade e idiomas mantêm o estado correto.
- [ ] Regras, testes, instruções de uso e licenças afetadas estão atualizados. Nenhum segredo, cache, binário temporário ou dado pessoal entrou na alteração.
- [ ] [Progresso](PROGRESSO.md) reflete o estado real, registra bloqueios, riscos e uma próxima tarefa concreta. Regras não aplicáveis são identificadas com motivo.

## Modelo breve de passagem de trabalho

> **Item e estado** — código, resultado e responsável.  
> **Mudança** — arquivos, decisões e impacto na partida.  
> **Prova** — procedimento reproduzível, ambiente, esperado e obtido.  
> **Lacunas** — testes não executados, bloqueios e risco residual.  
> **Próximo passo** — primeiro item elegível, dependências e condição de conclusão.

Ao iniciar M1, criar a menor prova executável descrita no [roteiro](PLANO.md). Usar o nome Mil Margens como provisório. A primeira evidência de implementação é o projeto abrindo e sendo testado. A existência destes guias conclui apenas M0.
