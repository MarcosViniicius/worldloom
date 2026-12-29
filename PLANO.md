# Plano Mestre e Roadmap — Mil Margens

**Versão atual entregue:** `v2.2.0` (`versionCode = 13`) — Aplicação nativa Android (Kotlin + Jetpack Compose + OpenGL ES 3.0), limpa de todo código legado.

---

## 1. Pilares Entregues (`v1.0` → `v2.2.0`)

| Pilar | Escopo Implementado | Status |
|---|---|---|
| **Planeta 3D Vivo (OpenGL ES 3.0)** | Curvatura planetária, terreno unificado 1 draw call, água animada, 29 malhas instanciadas, ciclo solar/entardecer das lanternas, chuva/neve/relâmpagos, lentes de dados e otimização zero-GC | Concluído |
| **Caixa de Areia & 6 Eras** | 4 formatos de mundo, 8 biomas, 5 categorias de poderes (terreno, biomas, clima/catástrofes, pessoas, diplomacia), 29 tipos de obras + 4 Grandes Monumentos | Concluído |
| **Sociedade, Dinastias e Invenções** | Moradores nomeados com traços/vocações/vínculos, casas evolutivas (L1–L3), 16 invenções ligadas às Eras, árvore dinástica, criador de famílias e ordens diretas | Concluído |
| **Economia, Governo e Reinos Rivais** | Impostos em tempo real com prévia de confiança/evasão, orçamento setorial, regimes, leis, constituição, festivais, audiências, IA de reinos vizinhos, tratados, guerras e esquadrões | Concluído |
| **Crônicas, Histórias e Ramificações** | 5 Histórias jogáveis (incluindo `F01 — A Primeira Cheia`), Códice permanente, SQLite + GZIP atômico, ramificação instantânea e Comparador A/B | Concluído |
| **Áudio Reativo & Háptico** | Sintetizador streaming PCM 16 kHz (`SoundScape`), música adaptativa por contexto, ambiência e vibração tátil | Concluído |
| **UX/UI *Atlas Cartográfico Vivo*** | Planeta 3D vivo na Home, Menu de Pausa integrado, HUD compacto + Modo Contemplação, tipografia autoral local, Okabe-Ito, Alto Contraste, modo canhoto e confirmações destrutivas | Concluído |

---

## 2. Próximas Evoluções Recomendadas (`v2.3+`)

Para futuros desenvolvedores que desejem expandir o projeto:

1. **Suíte de Testes Automatizados (`v2.3`)**:
   - Criar testes JUnit/Robolectric em `app/src/test/java/com/milmargens/` cobrindo `WorldSimulation.advanceTurn`, cenário canônico `F01`, conservação fiscal, `SocietyAndRivalsEngine` e round-trip GZIP de `WorldStorage`.
2. **Assinatura de Produção & Play Store (`v2.3`)**:
   - Habilitar `isMinifyEnabled = true` + regras R8 para `kotlinx.serialization` no `release`, configurar keystore de produção externa e gerar `.aab` (App Bundle).
3. **Combate Visual e Navios Mercantes Avançados (`v2.4`)**:
   - Expandir `GlMeshLibrary` com muralhas conectadas por vizinhança (auto-tiling), projéteis em arco durante cercos e rotas comerciais animadas entre portos aliados.
4. **Acessibilidade Avançada (`v2.4`)**:
   - Auditoria completa em TalkBack com semântica customizada de mapa e navegação por teclado/controle físico em tablets e ChromeOS.
