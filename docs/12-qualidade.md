# 12 · Qualidade, experimentos de diversão e aceite

[Plano](../PLANO.md) · [Caso F01](06-cronicas.md) · [Orçamentos](09-arquitetura.md) · [Progresso](../PROGRESSO.md)

Os resultados já executados ficam registrados em [Progresso](../PROGRESSO.md). Nenhum marco avança como concluído sem evidência reproduzível.

## Matriz de provas técnicas e funcionais (Q01–Q22)

| ID | Marco | Procedimento de teste | Critério objetivo de aprovação |
|---|---|---|---|
| **Q01** | M1 | Importar cópia limpa, rodar `run_all.gd` headless e abrir cena móvel | Zero erros de importação, relógio pausável, troca PT-BR/EN imediata e código de saída confiável |
| **Q02** | M1–M2 | Girar tela 10 vezes, suspender app e interromper pinça ou pincel | Seleção e estado intactos, zero comando duplicado e nenhum botão fora da área segura |
| **Q03** | M2 | 20 seleções de moradores perto de árvores, ponte e multidão nas 4 escalas | Pelo menos 19 seleções certeiras (com lista de desambiguação quando sobreposto) e zero clique vazado |
| **Q04** | M3 | Rodar F01 em `1×`, `2×` e `4×`, pausando no dia 3 e restaurando instantâneo JSON | Mesmo estado exato: fechada falta `12`, aberta/delegada falta `0` e sobram `12` na reserva |
| **Q05** | M3–M5 | Gerar 100 sementes por formato geográfico e repetir com mesmos parâmetros | Geografia idêntica, drenagem contínua sem laços e locais de fundação realmente acessíveis |
| **Q06** | M4 | Teste cego da Primeira Cheia com 5 pessoas sem instrução externa | Pelo menos 4 acham a causa, tomam decisão e identificam uma família afetada em até 5 minutos |
| **Q07** | M5 | Criar 3 mundos com mesmo nome, duplicar, apagar um e restaurar da lixeira | Isolamento absoluto entre saves, IDs independentes e recuperação fiel |
| **Q08** | M5 | Interromper escrita `.partial`, corromper último arquivo e simular disco cheio | Carregador recupera a geração anterior íntegra sem sobrescrever originais nem mentir sucesso |
| **Q09** | M5–M7 | Testar adoção, tutela de órfão, casamento entre cidades, herança e ciclo inválido | Grafo genealógico válido, rejeição atômica de ciclos e soma exata do patrimônio herdado |
| **Q10** | M6 | Cortar rota de obra, cancelar em 50%, demolir prédio pronto e repetir ID do comando | Materiais e moedas reconciliados exatamente uma vez, com motivo claro na ficha |
| **Q11** | M6 | Jogar offline em modo avião, trocar idioma na crônica e ramificar antes de reforma fiscal | Zero dependência de rede, histórico traduzido na hora e mundo original inalterado |
| **Q12** | M7 | Simular 100 anos em 10 sementes sem interface gráfica verificando invariantes diários | Zero estoque/cofre negativo, zero ID vazado, evolução das Eras estável e tamanho de save controlado |
| **Q13** | M8 | Testar votação empatada, falta de quórum, audiência expirada e troca de regime | Voto único por adulto elegível, resolução automática limpa da audiência e ata histórica fiel |
| **Q14** | M8 | Romper tratado comercial com barco em trânsito, iniciar disputa de fronteira e ativar Paz Dourada | Custódia monetária e carga contabilizadas uma única vez; transição imediata e segura para paz |
| **Q15** | M9 | Comparar dois ramos (Estado Construtor vs. Porto Livre), testar temas, 200% de fonte e 1 mão | Diferenças fiscais/urbanas explicadas sem falsa causalidade e zero texto essencial cortado |
| **Q16** | M9–M10 | Navegar com TalkBack/VoiceOver, *Reduzir Movimento* e filtro de daltonismo nas Lentes | Todos os sliders fiscais, poderes, lentes e audiências operáveis com rótulos semânticos claros |
| **Q17** | M10 | Migrar saves de esquemas anteriores e tentar abrir esquema de versão futura | Migração preserva cidades/famílias/cofres; versão futura exibe aviso amigável sem apagar o arquivo |
| **Q18** | M4–M10 | Ensaio térmico e de bateria (10 min em M4, 20 min em M6, 30 min em M9–M10) | `30 fps` sustentados (`p95 ≤ 36 ms`), toque `p95 ≤ 100 ms`, sem throttling severo (>20%) nem crash de RAM |
| **Q19** | M10 | Instalação limpa e atualização com pacotes assinados Android e iOS offline | Dados preservados, créditos e licenças acessíveis, zero ferramenta interna de debug exposta |
| **Q20** | M5–M7 | **Bateria de Poderes em Cadeia:** esculpir canal, lançar meteorito, provocar incêndio e apagar com Chuva Fértil sobre vila povoada | Nenhum morador some ou fica preso fora da grade; drenagem, jazida de minério e reparos conciliam sem erro |
| **Q21** | M6 | **Reconciliação Fiscal e de Mercado:** alternar impostos de `0%` a `40%`, isenções e subsídios por 4 estações | `Moedas emitidas = Cofre + Bolsas dos Lares + Custódia + Manutenção gasta`; casas evoluem a Nv.2/3 com imposto baixo e protestos/migração disparam a `35%+` |
| **Q22** | M8 | **Ciclo de Conflito e Defesa:** disputar marco fronteiriço com guarda ativa, muralha e bloqueio fluvial, depois assinar trégua | Civis buscam abrigo, nenhum lar é deletado na troca de bandeira e rotas comerciais retomam sem saldo fantasma |

## Matriz de aparelhos e layouts

Validar em Android de entrada (`4 GB` RAM), Android intermediário (`6–8 GB` RAM, como o Samsung Galaxy A52s já usado na fundação), iPhone físico de base e iPhone recente com ilha/recorte. Conferir resoluções lógicas `320 × 568`, `360 × 800`, `390 × 844` e `430 × 932` em **Retrato e Paisagem**, nos temas **Claro e Escuro**, em **PT-BR e EN**, mantendo sempre o diorama visível e os controles fora de notches e barras de gestos.

## Experimentos de diversão, impacto visual e balanceamento

- **Prazer de Caixa de Areia ("Fator WorldBox"):** entregar o Modo Livre a 5 jogadores por 10 minutos sem roteiro; meta de pelo menos 4 experimentarem poderes combinados (ex.: criar ilha + povoar + lançar chuva/meteorito) e descobrirem sozinhos uma reação da vila com satisfação visível.
- **Escolhas Fiscais e Políticas com Peso:** ninguém deve achar que existe uma única porcentagem "certa" de imposto. Em testes de sessão, tanto o estilo *Porto Livre (imposto baixo, casas ricas, imigração)* quanto o estilo *Grande Construtor (imposto médio/alto, subsídios, monumentos e guarda forte)* devem ser viáveis e visualmente distintos no mapa.
- **Autonomia Confiável:** rodar 30 mundos padrão por 10 anos sem intervenção humana; pelo menos 24 devem sustentar cidades vivas e evoluir de Era sozinhos.
- **Zero Fadiga de Pop-up:** fora de pausas configuradas pelo próprio jogador, zero janelas bloqueantes forçadas; audiências não respondidas são resolvidas pelo conselho sem travar a brincadeira.

## Graus de severidade

- **P0 (Crítico):** perda/corrupção de save, crash, vazamento de memória ou criação/sumiço fantasma de estoque/moedas → para tudo e corrige antes de avançar.
- **P1 (Bloqueante de Marco):** divergência determinística, botão inacessível em uma orientação/idioma, queda sustentada abaixo de 27 fps no perfil alvo → bloqueia saída do marco.
- **P2 (Importante com contorno):** falha visual/UX menor sem perda de dados → entra na fila priorizada do próximo subitem.
- **P3 (Polimento):** detalhe cosmético → agrupado em M9.
