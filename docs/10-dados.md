# 10 · Dados e Persistência — Mil Margens (`v2.2.0`)

Toda a persistência do **Mil Margens** é **100% local, offline e atômica**, gerenciada por `app/src/main/java/com/milmargens/sim/WorldStorage.kt`.

---

## 1. Estrutura em Disco (`context.filesDir`)

| Caminho | Formato | Conteúdo |
|---|---|---|
| `filesDir/mil_margens_v2/prefs.json` | JSON UTF-8 | `AppPreferences` (tema, idioma, `textScale`, `reduceMotion`, volumes, `graphicsQuality`, modo canhoto retrato/paisagem, `colorblindProfile`, `highContrast`, `cameraSensitivity`, `invertCameraPan`, `tapOnlyPaint`) |
| `filesDir/mil_margens_v2/worlds/<worldId>.json.gz` | JSON comprimido GZIP | `WorldSnapshot` completo (grid `96×96`, estruturas, moradores, famílias, dinastias, invenções, reinos rivais, esquadrões, crônica e estado fiscal) |
| `databases/mil_margens_index.db` | SQLite (v2) | Tabelas `worlds` (listagem instantânea no Hub/Partidas sem descompactar GZIP), `branches` (Comparador A/B) e `codex` (descobertas permanentes) |

---

## 2. Garantias de Integridade e Compatibilidade

1. **Escrita Atômica:** Toda gravação escreve primeiro em `<arquivo>.tmp` e executa `renameTo()` após `flush`, prevenindo arquivos corrompidos em caso de fechamento súbito ou falta de bateria.
2. **Evolução de Esquema Segura:** O serializador `kotlinx.serialization.json.Json` usa `ignoreUnknownKeys = true` e `encodeDefaults = true`. Ao adicionar qualquer novo campo a `WorldSnapshot`, `Resident`, `Structure` ou `AppPreferences`, **forneça sempre um valor default** para que saves antigos carreguem sem migração destrutiva.
3. **Migração Automática:** Na inicialização de `WorldStorage`, eventuais arquivos antigos (`codex.json`, `branches.json`) são importados automaticamente para o SQLite `mil_margens_index.db`.
4. **Ramificações e Backup Manual:**
   - **Ramificação:** Clona o `WorldSnapshot` com novo `worldId` e `parentWorldId`, registrando métricas no `BranchRecord` para o **Comparador A/B**.
   - **Backup JSON:** Em *Configurações → Backup*, o jogador pode exportar o snapshot atual em texto JSON e colar para importar em qualquer momento.
