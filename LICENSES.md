# Auditoria de Licenças e Ativos — Mil Margens

Última conferência: 29/12/2026 (`1.0.0-rc1`)

## Motor e dependências

- **Godot Engine 4.8.stable** (`GL Compatibility`) — licença **MIT** ([godotengine.org/license](https://godotengine.org/license)).
- **Android Build Template / Gradle** — componentes padrão da distribuição oficial Godot 4.8 (MIT / Apache-2.0).

## Código, traduções e cena 3D

- **Simulação, apresentação 3D procedural, VFX, UI (`game/sim/`, `game/presentation/`, `game/ui/`, `game/storage/`, `game/content/`)** — código e geometria procedurais originais de *Mil Margens*.
- **Catálogos de tradução (`game/i18n/pt_BR.po`, `game/i18n/en.po`)** — redação original do projeto.
- **Ícone do aplicativo (`game/assets/icon.png`)** — ativo original incluído no repositório.

## Observações para empacotamento final

- Fontes tipográficas personalizadas (*Source Serif 4* / *Source Sans 3* sob SIL OFL 1.1) e faixas musicais externas ainda não foram embutidas no APK atual: o protótipo utiliza a fonte padrão embutida do motor e retorno háptico nativo, evitando pendências de terceiros no pacote `1.0.0-rc1`.
