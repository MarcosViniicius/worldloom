# 07 · Direção de arte 3D, efeitos de poderes, iluminação e som

[Sistema visual](../DESIGN.md) · [Telas e gestos](08-interface.md) · [Orçamento gráfico](09-arquitetura.md)

## Um diorama vivo que surpreende nos olhos

O objetivo visual de *Mil Margens* é fazer o jogador sentir que segura uma **maquete artesanal viva, colorida e cheia de movimento**:
- Um rio verde-esmeralda com bordas turquesa rasas, filetes brancos de espuma contornando pedras e pequenas ondulações onde barcos remam.
- Encostas em camadas com árvores volumosas balançando suavemente, pomares salpicados de flores/frutas e veios brilhantes de cobre nas serras.
- Uma cidade cuja história se lê sem abrir nenhum menu: cabanas simples de madeira na periferia nova, **sobrados caiados de dois andares com flores nas varandas** nos bairros ricos, rodas d'água girando, fumaça subindo da forja, toldos listrados vibrando na feira e **lanternas alaranjadas acendendo nas janelas, pontes, barcos e no grande farol quando cai o entardecer**.

## Câmera contínua e 4 escalas de riqueza visual

Câmera 3D ortográfica oblíqua (rotação horizontal base de `35°`, inclinação de `48°` no panorama descendo suavemente até `34°` na escala *Pessoa* para mostrar fachadas, varandas e rostos). A rotação em passos de `90°` entra após validação do MVP.

| Escala | Células no eixo curto | O que brilha aos olhos | O que simplifica para manter fluidez |
|---|---:|---|---|
| **1. Atlas** | Acima de `40` | Relevo escultural, costas com espuma, biomas bem distintos, estandartes das cidades, rotas de barcos/caravanas e nuvens de tempestade | Oculta indivíduos isolados; exibe ícones limpos de frotas, marcos e fronteiras |
| **2. Cidade** | `14` a `40` | Bairros inteiros, evolução das casas (Nv.1→3), obras com andaimes, muralhas, monumentos, lentes coloridas de dados e multidão ativa | Simplifica rostos e pequenos objetos de mão |
| **3. Rua** | `5` a `14` | Moradores conversando na praça, barracas de mercado cheias, cestos, barcos atracando, guardas na ponte, animais de quintal e lanternas | Oculta detalhes faciais minúsculos de quem está longe |
| **4. Pessoa** | `1,5` a `5` | Rosto expressivo, roupa do ofício, ferramenta na mão, cesto carregado, aura de inspiração e interior da casa em corte suave quando entra | Esconde rótulos de cidades distantes para focar na cena humana |

Histerese de `10%` entre faixas evita piscadas de LOD. Na ficha de inspeção, um **retrato 3D vivo recortado** (`112–144` dp) mostra o personagem ou monumento em destaque com iluminação dedicada.

## Materiais, paleta do mundo e atmosfera dinâmica

| Elemento do diorama | Cor-base | Acabamento e vida no 3D |
|---|---|---|
| **Água profunda e rasa** | `#397F89` / `#78B8AA` | Duas faixas de profundidade, espuma `#F4F9F8` nas margens/pilares e brilho especular suave do sol/lua |
| **Campo e Várzea** | `#9EBA72` / `#6F9954` | Variação orgânica por mancha, tufos de grama e terra úmida escura nas várzeas férteis |
| **Mata e Pomar** | `#3E7755` / `#588B48` | Copas macias agrupadas, flores rosadas/amarelas na estação das Flores e tons dourados na Bruma |
| **Serra e Minério** | `#A59985` / `#C87D4B` | Degraus chanfrados de rocha clara com cristais/veios de cobre esverdeado e ferro |
| **Paredes e Sobrados** | `#EFE1BC` / `#FFF8E7` | Cal quente com base sombreada junto ao chão, vigas de madeira `#815637` e varandas |
| **Telhas e Toldos** | `#B8583F` / `#E7B84C` | Terracota artesanal nos telhados; tecidos açafrão, azul-rio e carmim diferenciando feiras e guildas |

### Ciclo atmosférico confortável (sem piscar!)
Como um dia econômico dura apenas `2` segundos a `1×`, **nunca** piscar dia/noite a cada 2 segundos! Em vez disso:
- A iluminação segue um **ciclo atmosférico contemplativo lento** (cerca de `3` a `4` minutos reais por ciclo luminoso completo, ou travável pelo jogador nas opções entre *Sol da Manhã*, *Entardecer das Lanternas* e *Ciclo Automático*), somado às mudanças de cor de cada **Estação** (Águas azulada, Flores vibrante, Sol dourado, Bruma suave com neblina leve).
- Durante o **Entardecer das Lanternas** e nos **Festivais**, pontos emissivos leves (sem exigir dezenas de luzes dinâmicas caras!) acendem janelas, postes da praça, barcos e lanternas flutuantes no rio — entregando impacto visual impressionante mesmo em celulares intermediários.

## Efeitos visuais dos poderes e eventos (VFX leves e marcantes)

Para que brincar com os poderes do mundo seja tão gostoso quanto em *WorldBox*, cada intervenção tem assinatura visual clara dentro do orçamento móvel:

| Intervenção / Evento | Efeito visual no diorama |
|---|---|
| **Esculpir Terra / Canal** | Onda elástica rápida na malha do bloco alterado, anel de poeira/espuma d'água e acomodação imediata das árvores/rochas |
| **Chuva Fértil / Monção** | Sombra suave de nuvem no chão, traços oblíquos de chuva, círculos na água e brilho verde fresco nas plantas |
| **Sol Dourado / Inspirar** | Feixe quente translúcido descendo sobre o alvo + partículas douradas ascendentes por 1,2 s |
| **Raio Certeiro** | Clarão instantâneo de 120 ms no ponto atingido, pequena marca de fuligem e faíscas (inicia fogo se mata seca) |
| **Meteorito de Minério** | Rastro diagonal luminoso cruzando o céu (0,6 s), anel de impacto na serra/campo, fumaça curta e rocha fumegante com veios brilhantes de cobre/ferro |
| **Festival na Praça** | Bandeirinhas estendidas entre postes, fogueira central acesa, moradores dançando/conversando e lanternas descendo pela correnteza |
| **Protesto Fiscal / Disputa** | Moradores reunidos na praça com estandartes de reclamação (protesto) ou guardas com escudos pintados e tochas nos marcos de fronteira |

Todos os efeitos usam *billboards* simples, *shaders* leves de vértice/cor e *pools* reutilizáveis de partículas, reduzindo contagem automaticamente no perfil Econômico ou com *Reduzir Movimento* ativo.

## Evolução visual de personagens e edifícios

- **Personagens legíveis e carismáticos:** proporção estilizada de 4 cabeças, silhuetas distintas por idade e ofício (chapéu de palha na horta, lenço vibrante no cais, avental de couro e martelo na forja, capa e lanterna na guarda, insígnia no conselho).
- **Edifícios que contam a Era:**
  - *Construção:* estacas e cordas → andaimes de madeira → prédio pronto com breve animação de assentamento.
  - *Prosperidade:* casas ganham reboco branco, vasos, segundo andar e chaminé conforme a família enriquece no mercado.
  - *Memória:* celeiros guardam os riscos de nível das grandes cheias; monumentos exibem brasão da cidade e placa com o ano e o mestre construtor.

## Paisagem sonora reativa e feedback tátil (Haptics)

O som aprofunda a sensação de mundo vivo conforme o zoom e as decisões:
- **Por escala:** vento suave e correnteza larga no *Atlas*; burburinho de feira, bigorna da forja e sinos de barco na *Cidade/Rua*; passos na terra/madeira, remadas e murmúrios simpáticos na escala *Pessoa*.
- **Feedback de UI e Poderes:** clique de madeira macia nos painéis; **tilintar cristalino de moedas** ao ajustar impostos/fechar acordo comercial; trovão encorpado no raio/meteorito; acorde quente de harpa/violão ao subir de Era ou decretar Festival.
- **Trilha musical adaptativa:** peças acústicas originais (cordas dedilhadas, flauta de madeira, percussão leve ribeirinha) com espaços de respiro para ouvir a natureza — ficando festiva nas celebrações e tensa/minimalista em cheias ou disputas.
- **Resposta tátil (Haptics):** micro-pulso seco a cada degrau de `5%` nos sliders de imposto, confirmação firme ao fundar cidade/lançar poder grande e pulso duplo curto ao tentar ação bloqueada (100% desligável nas opções).
