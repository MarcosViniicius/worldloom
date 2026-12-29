# 10 · Dados, contratos, salvamentos e migração

[Arquitetura](09-arquitetura.md) · [Crônicas e ramificação](06-cronicas.md) · [Qualidade](12-qualidade.md)

## Modelo de entidades persistidas

IDs locais são inteiros positivos monotônicos jamais reaproveitados. Em ramificações ("outro futuro"), a identidade ancestral combina `(ramo_origem, id_nascimento)` para permitir comparação exata de famílias e cidades entre linhas do tempo.

| Entidade | Campos autoritativos mínimos | Invariante verificado ao salvar/carregar |
|---|---|---|
| **Mundo** | ID, nome, modo (*Livre/Jornada/História*), versão, semente, parâmetros, dia/turno, constituição global e estados RNG | Apenas um mundo ativo em escrita por vez |
| **Bloco / Célula** | Altura, lâmina d'água, bioma (1..8), recurso/jazida, fauna, via, risco, dique e cidade dona | Vizinhança válida, sem recurso negativo |
| **Cidade** | ID, praça, estandarte, **Era (1..6)**, marcas de especialização, regime, **perfil fiscal e orçamento**, tesouro, confiança, lotes e obras | Soma de moradores bate com lares residentes |
| **Perfil Fiscal** | Alíquota de ofício (`0..40`), tarifa de mercado (`0..30`), tributo de lote (`0..5`), isenções setoriais e pesos do orçamento | Inteiros dentro dos limites legais; zero criação espontânea de moedas |
| **Pessoa** | ID, ancestralidade, nome, título, idade/nascimento, aparência, traços, maestria, saúde/indisposição, humor, lar, ofício e **ordem direta ativa** | Exatamente um lar ativo para toda pessoa viva |
| **Lar e Vínculos** | ID, endereço (ou trânsito), **nível da casa (1..3)**, **bolsa de moedas**, despensa local, membros e grafo genealógico/social | Grafo de filiação acíclico; vínculos simétricos |
| **Edifício / Monumento** | ID, tipo, era, lote, estado/dano, jornadas feitas, estoque reservado, trabalhadores e placa histórica | Lote compatível e reservas reconciliadas |
| **Audiência e Pauta** | ID, cidade, tipo, autor/facção, opções válidas, prazo em turnos, votos congelados ou escolha aplicada | Uma resolução única (pelo jogador ou pelo conselho ao vencer prazo) |
| **Tratado / Conflito** | Cidades partes, tipo (*comércio, obra, aliança, casamento, embargo, disputa*), custódia em moedas/carga, marco contestado e duração | Liquidação ou estorno único, nunca duplicado |
| **Evento de Crônica** | ID, dia, turno, escala, tipo, parâmetros tipados, entidades ligadas, causa anterior e efeito contábil | Nunca armazena frase traduzida literal |
| **Códice Global** | Arquivo separado (`user://codex.json`) com descobertas, eras, monumentos, biomas e histórias concluídas | Independente da exclusão de um mundo individual |

## Contratos de Comando, Prévia e Instantâneo

- **Comando idempotente:** `{ command_id, world_id, target_turn, authority, kind, target_id, payload, expected_revision }`. Abrange desde `SET_TAX_RATES`, `RESOLVE_AUDIENCE`, `START_FESTIVAL`, `DIRECT_PERSON_ORDER` e `BUILD_STRUCTURE` até `CAST_CREATOR_POWER` (com centro, raio e semente de efeito). Reenviar o mesmo `command_id` devolve o resultado anterior sem reaplicar; comando inválido falha de forma limpa com motivo localizado e zero mutação parcial.
- **Instantâneo completo:** captura no fechamento de turno todas as tabelas acima, fila de comandos aceitos para o próximo amanhecer, fluxos RNG separados (*terreno, clima, biografia, política, audiências*), saldos em trânsito e última sequência processada.

## Armazenamento local seguro e rotativo

O rascunho atual fica em `user://valley_draft` e usa dois arquivos alternados. Salva semente, grade editada, alturas, implantação da praça e família fundadora. Rascunhos gravados antes do criador de famílias continuam carregando com o lar vazio. Essa estrutura é separada das partidas F01 e das entidades completas de um mundo ativo.

1. Tudo vive em `user://` organizado por ID numérico interno do mundo (nunca pelo nome digitado pelo usuário), acompanhado de manifesto JSON UTF-8 com versões de esquema/simulação, resumo rápido (miniatura, Era, população, saldo do tesouro, data) e digest `SHA-256` (como já prototipado em `game/storage/flood_archive.gd`).
2. **Proteção em camadas por mundo:**
   - `3` gerações automáticas rotativas (a cada 5 dias simulados com mudança, respeitando intervalo mínimo de 15 s reais, e ao pausar/suspender o app);
   - **Marcos protegidos** (salvos manualmente pelo jogador ou com 1 toque antes de lançar grandes catástrofes/mudanças radicais de imposto);
   - Salvamentos manuais nomeados.
3. **Gravação atômica:** escreve em `.partial`, descarrega buffer (`flush`), relê validando JSON, invariantes e `SHA-256`, renomeia para o destino final e só então remove a geração automática mais antiga.

## Recuperação, lixeira e controle de crescimento

- Se a geração mais recente falhar ou tiver sido interrompida por bateria/fechamento brusco, o carregador abre automaticamente a geração íntegra anterior informando quantos dias foram recuperados.
- Exclusão de mundo pede confirmação clara e move para lixeira local por 7 dias antes da remoção definitiva (salvo limpeza imediata solicitada).
- **Retenção inteligente para séculos de jogo:** auditorias operacionais detalhadas (cada moeda de imposto diário e cada compra de feira) ficam completas pelos últimos `60` dias (1 ano); os últimos `4` anos mantêm balanços diários por cidade; períodos mais antigos consolidam séries por estação, preservando integralmente **árvore genealógica, marcos, leis, monumentos, audiências históricas e favoritos**.
