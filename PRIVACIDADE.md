# Privacidade e Funcionamento Local — Mil Margens (`v2.2.0`)

Última atualização: 29/12/2026

## 100% Offline, Privado e Local

*Mil Margens* funciona integralmente no dispositivo Android sem internet, sem criação de conta, sem anúncios, sem compras integradas e sem telemetria:

- **Armazenamento privado do app (`context.filesDir/mil_margens_v2/`)**:
  - Mundos e ramificações de linha do tempo salvos em snapshots JSON comprimidos (`.json.gz`) com escrita atômica.
  - Preferências locais em `prefs.json`.
  - Índice rápido de mundos, ramificações A/B e Códice em banco SQLite local (`mil_margens_index.db`).
- **Backup sob controle do usuário:** A exportação e importação em texto JSON (Configurações → Backup) ocorre apenas quando acionada manualmente pelo jogador.
- **Permissões mínimas (`AndroidManifest.xml`):**
  - `android.permission.VIBRATE` (permissão normal de instalação para retorno háptico opcional, desativável nas Configurações).
  - **Nenhuma** permissão de internet (`INTERNET`), localização, câmera, microfone, contatos ou armazenamento externo amplo é solicitada.
- **Exclusão definitiva:** Qualquer mundo salvo pode ser apagado com confirmação no menu **Partidas**, removendo o snapshot em disco e o registro no índice SQLite.
