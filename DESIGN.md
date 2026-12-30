# Sistema Visual — Atlas Cartográfico Vivo (`DESIGN.md`)

Documentação completa do sistema de design implementado na versão `v2.2.0` do **Mil Margens**, criado para eliminar estética genérica e integrar toda a interface ao mundo 3D como um **atlas de cartografia medieval-renascentista em pergaminho, obsidiana e latão envelhecido**.

---

## 1. Filosofia Estética

1. **O planeta 3D é sempre o protagonista:** Uma única instância viva de `DioramaGlView` (OpenGL ES 3.0) ocupa 100% da tela na camada 0, compartilhada sem recarga nem piscada entre a **Tela Inicial (Home)** e a **Partida**.
2. **Pergaminho & Latão (Claro) / Obsidiana & Latão (Escuro):** Cartões translúcidos (`vidroHud`, `superficie`) com filete metálico de latão (`lataoFilete`), divisores com rosa dos ventos (`CompassDivider`) e selos de lacre carmim (`WaxSealChip`, `ConfirmSealDialog`) para alertas e decisões irreversíveis.
3. **HUD compacto que respira:** Em retrato ou paisagem, nenhuma pílula é cortada na borda da tela; controles secundários de câmera/lentes/iluminação ficam unificados no popover **Vista**, e o **Modo Contemplação** (`👁`) oculta toda a UI deixando 98% do planeta 3D livre.

---

## 2. Tokens de Cor (`ui/theme/Color.kt`)

Definidos na classe imutável `MilMargensColors` e resolvidos por `resolveAtlasColors(darkTheme, colorblindProfile, highContrast)`:

### Paletas Base
- **Modo Claro (*Pergaminho & Latão*)**:
  - Superfícies: `fundo = #EFE8D6`, `superficie = #F8F3E6`, `superficieElevada = #FCF9F0`, `rebaixo = #E5DCC6`, `vidroHud = #EEFAF5E8`
  - Tintas: `tinta = #1D2722` (contraste > 12:1), `tintaSecundaria = #475750`, `tintaMuted = #6B7871`
  - Acentos: `acao = #0F5E55` (verde-esmeralda cartográfico), `ouro = #A97218`, `latao = #B5883A`, `lataoFilete = #C4A25E`, `poder = #5E3FA3`, `agua = #1E6A94`
  - Semânticos: `sucesso = #217346`, `aviso = #B5690A`, `erro = #B52A24`, `seloLacre = #9E2420`
- **Modo Escuro (*Obsidiana & Latão*)**:
  - Superfícies: `fundo = #0E1513`, `superficie = #16201D`, `superficieElevada = #1E2B27`, `rebaixo = #101916`, `vidroHud = #E8141E1B`
  - Tintas: `tinta = #F2ECE0`, `tintaSecundaria = #B8C4BC`, `tintaMuted = #82928A`
  - Acentos luminosos: `acao = #3AC4B2`, `ouro = #E3B04B`, `latao = #CFA556`, `poder = #B497FF`, `agua = #5FB6E8`

### Perfis de Daltonismo (Okabe-Ito) e Alto Contraste
- `STANDARD`: Paleta cartográfica padrão.
- `DEUTERANOPIA` / `PROTANOPIA`: Substitui par verde/vermelho por **Azul Cerúleo** (`#0072B2` / `#56B4E9`), **Vermelhão** (`#D55E00` / `#FF7B3B`) e **Ouro/Âmbar** (`#E69F00`). Também altera arcos diplomáticos no OpenGL/Compose.
- `TRITANOPIA`: Substitui azul/amarelo por **Turquesa** (`#008B8B` / `#40E0D0`) e **Carmesim/Magenta** (`#C2185B` / `#FF6699`).
- `highContrast = true`: Maximiza contraste de tintas (`#000000` / `#FFFFFF`), engrossa bordas e eleva opacidade dos painéis `vidroHud` (`alpha >= 0.96`).

---

## 3. Tipografia Autoral (`ui/theme/Type.kt`)

Todas as fontes são **embutidas localmente** em `app/src/main/res/font/` (sem dependência de rede ou Downloadable Fonts):

| Família | Arquivo `.ttf` | Uso | Pesos (`FontVariation.Settings` em API 26+) |
|---|---|---|---|
| `CinzelDisplayFamily` | `cinzel.ttf` | Brasão da Home, títulos de diálogos/decretos, nomes de eras e cidades no mapa 3D | `Medium (500)`, `SemiBold (600)`, `Bold (700)`, `ExtraBold (800)` |
| `PlusJakartaSansFamily` | `plus_jakarta_sans.ttf` | Corpo, botões, abas, descrições e etiquetas do HUD | `Normal (400)`, `Medium (500)`, `SemiBold (600)`, `Bold (700)` |
| `JetBrainsMonoFamily` | `jetbrains_mono.ttf` | Números de telemetria (`MilTheme.mono()`): tesouro, dia, população, taxas `%`, coordenadas | `Medium (500)`, `Bold (700)` com `fontFeatureSettings = "tnum"` (dígitos tabulares sem tremedeira) |

O multiplicador `textScale` (`0.9f` a `1.35f`) é propagado via `LocalTextScale` dentro de `MilMargensTheme`.

---

## 4. Biblioteca de Componentes (`ui/components/AtlasDesignSystem.kt`)

| Componente | Função |
|---|---|
| `AtlasPanel` | Cartão base para gavetas (Poderes, Obras, Governo, Crônica) com borda de latão e topo acentuado |
| `AtlasDialogFrame` | Moldura padrão de modais com título em `Cinzel`, `CompassDivider` e botão de fechar de `48.dp` |
| `CompassDivider` | Linha ornamental de latão com estrela/losango central de bússola |
| `BrassRibbonButton` | CTA principal (ex.: *Continuar Mundo* na Home, *Retomar* na Pausa) com gradiente de latão e brilho sutil |
| `AtlasSegmentedBar` | Barra segmentada com rolagem opcional, ícones e estado ativo em relevo (usada em categorias de Poderes, Leis, Configurações) |
| `ResourceBadge` / `ResourceStockStrip` | Chips compactos de estoque (Comida, Madeira, Pedra, Ferro, Tesouro) em fonte tabular + indicador de déficit |
| `BrushRadiusDial` | Seletor concêntrico (`1×1`, `3×3`, `5×5`) embutido no cabeçalho de Poderes e no banner de ferramenta ativa |
| `WaxSealChip` | Alerta flutuante em estilo selo de lacre (Audiência, Primeira Cheia, Toasts) |
| `VitalBarRow` | Barra de status do morador (Vigor, Felicidade, Maestria, Inteligência) com ícone, rótulo e porcentagem tabular |
| `ConfirmSealDialog` | Diálogo de confirmação com lacre carmim para ações destrutivas (Catástrofes, Declaração de Guerra, Exclusão de Mundo), com atalho opcional *"Salvar Ramificação antes"* |
| `romanEra(era)` | Formata eras `1..6` em algarismos romanos (`I` a `VI`) |

---

## 5. Mapa de Telas e Fluxos

1. **Home 3D Viva (`HomeHubScreen.kt`)**:
   - Fundo 100% transparente sobre o planeta 3D em rotação orbital suave (arrastar gira o globo com inércia).
   - Topo: pílula de status do mundo + alternadores rápidos de Tema, Idioma (`PT`/`EN`) e Configurações.
   - Rodapé flutuante: brasão *Mil Margens* em Cinzel, CTA `BrassRibbonButton` (*Continuar*) e grade de 4 medalhões (*Novo Mundo*, *Crônicas*, *Partidas*, *Códice*).
2. **Transição Cinemática (`MainActivity.kt`)**:
   - Ao entrar na partida, `animatedZoom` mergulha suavemente de `0.68f` (órbita) para o zoom da cidade em `580ms` (`0ms` se `reduceMotion = true`) sem recriar o contexto OpenGL.
3. **HUD de Partida (`GameHudOverlay.kt`)**:
   - **Retrato**: Barra superior em 2 linhas enxutas (Menu/Cidade + Telemetria/Configurações; Tempo/Velocidade + Escala + Popover **Vista** + Olho de Contemplação) + Dock inferior (`Mapa`, `Poderes`, `Obras`, `Gov & $`, `Crônica`).
   - **Paisagem**: Barra única compacta no topo + `LandscapeNavRail` lateral (espelhável para canhotos) + gaveta lateral (`280–340.dp`).
   - **Modo Contemplação**: Oculta docas, gavetas e alertas; mantém apenas 2 pílulas discretas nos cantos superiores (Pausa/Dia e Sair da Contemplação).
4. **Menu de Pausa Integrado (`PauseOverlay.kt`)**:
   - Sobrepõe véu translúcido sobre o planeta 3D pausado com resumo da cidade, *Retomar*, *Salvar Ramificação*, *Partidas*, *Configurações* e *Voltar ao Globo*.
5. **Placas Diegéticas no 3D (`DioramaGlView.kt`)**:
   - Rótulos de cidades e reinos vizinhos desenhados sobre o canvas projetado do OpenGL com pino de latão, nível de detalhe por zoom (LOD) e arcos diplomáticos com cores Okabe-Ito.
## Controles e inspetores do Atlas 3.0

O Atlas mantém pergaminho ou obsidiana, bordas finas de latão, a ação cartográfica em `MilTheme.colors.acao` e a combinação Cinzel, Plus Jakarta Sans e JetBrains Mono. Os instrumentos compactos mantêm o mundo 3D visível e respeitam as áreas reservadas do Android.

| Tela | Estrutura dominante | Por quê |
|---|---|---|
| Carta Náutica | Mapa de prévia seguido de parâmetros | O mapa mostra o efeito do formato e da escala antes da criação. |
| HUD solar | Leitura tabular com menu de tempo | A hora e a temperatura ficam visíveis durante a observação. A pausa e os multiplicadores ficam no mesmo controle de 48 dp. |
| Inspetor Vivo | Prontuário em quatro abas | A mesma moldura dá acesso a vitais, mente, vínculos e patrimônio sem encobrir o jogo com dados concorrentes. |
| Ficha de Civilização | Registro cívico com estoques e histórico de preços | Cultura e governo explicam de quem é a cidade. Estoques físicos, segurança e preços mostram como ela se sustenta. |
| Ficha Ecológica & Vulcânica | Registro de observação natural e geológica | Espécie, tamanho e rota explicam o comportamento da fauna; pressão magmática e cinzas indicam o risco vulcânico. |

As novas lentes combinam cor com hachuras nas frentes de clima. Para verificar mudanças de layout, use o runtime nativo Android em retrato e paisagem com PT/EN, temas claro e escuro, texto ampliado e movimento reduzido. A navegação primária recebe `testTag` e alvos de pelo menos 48 dp nos controles novos.

A lente econômica usa a intensidade do dourado para o patrimônio dos bairros, hachuras para a falta de insumos ou rações e pulsos para cargas em trânsito. A lente de população marca nascimentos recentes com anéis e deslocamentos migratórios com pontos. A lente climática distingue a umidade habitual do solo das frentes de precipitação e de seca. A lente ecológica agrega erosão, poluição e perigos ativos.
