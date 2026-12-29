# 12 · Qualidade e Checklist de Validação — Mil Margens (`v2.2.0`)

---

## 1. Critérios Obrigatórios Antes de Cada Merge

1. **Build Limpo:** `./gradlew :app:assembleDebug :app:assembleRelease` conclui com código `0`.
2. **Integridade de Dados:** Saves antigos abrem sem crash (`ignoreUnknownKeys = true`); exclusão de mundos, ramificação e importação JSON funcionam sem perda de dados.
3. **Sem Regressão Visual ou de Toque:**
   - Testar Retrato e Paisagem (incluindo modo canhoto).
   - Confirmar zero texto cortado no HUD em `textScale = 1.35f`.
   - Conferir contraste em Tema Claro, Tema Escuro, Alto Contraste e nos 3 perfis Okabe-Ito.
   - Garantir alvos de toque `>= 48.dp` e `ConfirmSealDialog` em catástrofes, guerra e exclusão de mundo.
4. **Ciclo de Vida e Áudio:** Minimizar o app pausa o loop de simulação e silencia `SoundScape`; voltar retoma instantaneamente sem travar o contexto OpenGL ES 3.0.
5. **Bilinguismo:** Todo novo texto existe em `PT-BR` e `EN` via `tr(lang, pt, en)`.

---

## 2. Cenários Críticos de Teste Manual e Futuro JUnit

| ID | Cenário | Resultado Esperado |
|---|---|---|
| `Q01` | Abertura na Home 3D e toque em *Continuar* | Planeta gira suavemente; transição faz zoom contínuo sem piscar nem recriar OpenGL |
| `Q02` | Caso canônico `F01` (A Primeira Cheia) | Dia 1 apresenta decisão; Dia 7 recua a cheia e restaura produção da horta baixa `(44, 48)` |
| `Q03` | Poder catastrófico (ex.: Seca / Cheia) | Exibe `ConfirmSealDialog` com opção *Salvar Ramificação antes de armar* |
| `Q04` | Declaração de Guerra na aba Diplomacia | Exibe `ConfirmSealDialog`; ao confirmar, altera relação e mobiliza esquadrões |
| `Q05` | Modo Contemplação (`👁`) e botão Voltar | Oculta 98% do HUD; botão Voltar restaura o HUD antes de abrir Pausa |
| `Q06` | Ramificação e Comparador A/B | Cria ramo no SQLite/GZIP, exibe métricas lado a lado e carrega qualquer ramo instantaneamente |
| `Q07` | Perfis de Daltonismo + Alto Contraste | Paleta UI e arcos diplomáticos no mapa trocam imediatamente para cores Okabe-Ito |
