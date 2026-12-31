# UCDM — Chefes Primordiais

Mod para **Minecraft 1.21.1**, **NeoForge 21.1.256** e **Java 21**.

## Instalação e uso

Compile com `./gradlew build` (Windows: `.\gradlew.bat build`) e coloque
`build/libs/ucdm-0.106.0.jar` na pasta `mods` do cliente e do servidor NeoForge.

### Versões

Versão atual: **0.106.0**. O mod usa `MAIOR.MENOR.CORREÇÃO`: cada atualização
pequena soma 1 no terceiro número (próxima pequena: **0.106.1**), cada atualização
importante soma 1 no segundo (próxima importante: **0.107.0**) e uma atualização
enorme soma 1 no primeiro (**1.0.0**). O número muda em `gradle.properties`, no
JAR, nos metadados e nesta documentação; compilar novamente a mesma atualização
mantém o número de versão.

### Configuração dos chefes — versão 0.0.18

O NeoForge gera **`config/ucdm-bosses.toml`** ao abrir um mundo/iniciar o servidor.
Para personalizar um mundo específico, coloque uma cópia em
**`<mundo>/serverconfig/ucdm-bosses.toml`**; esse arquivo tem prioridade.
No desenvolvimento, o arquivo gerado foi conferido em `run/config/ucdm-bosses.toml`.
A configuração é do tipo **SERVER**, controlada pelo servidor e sincronizada
com os clientes. Edite com o mundo/servidor fechado e reinicie para aplicar
todos os ajustes de forma consistente.

Cada chefe tem uma seção: `made_in_sauron`, `zasworder`, `mater_natura_gaia`,
`monochromatic` e `penasyd`, com:

- **`health`**: vida máxima, de 1 a 1.000.000.
- **`base_damage`**: dano corpo a corpo, de 0 a 2.048.
- **`armor`**: armadura, de 0 a 1.000.
- **`regeneration_per_second`**: taxa da regeneração contínua passiva.
- **`skill_damage`**: dano bruto por acerto/pulso das habilidades de ataque.
- **`passives`**: `true` ativa e `false` desativa cada passiva.

Os padrões são os atributos e danos descritos neste README. Chefes novos já
recebem os valores configurados. Chefes salvos também recebem os atributos ao
carregar, **preservando a porcentagem de vida restante**. A vida máxima e a
armadura têm seus tetos globais ampliados para suportar os limites configuráveis.

| Chefe | Chaves de dano em `skill_damage` |
| --- | --- |
| Made In Sauron | `flamethrower`, `gravity_push`, `quake`, `devastating_leap`, `electrokinesis`, `meteor_impact`, `fireball_hit` |
| Zasworder | `rust_slash`, `jump_impact`, `jump_slash`, `primordial_slash`, `rising_cut`, `dread_cut`, `rust_harvest`, `counter_slash`, `cleave_rush` |
| Gaia | `solar_beam`, `floral_bomb`, `song_contact` |
| Monochromatic | `chromatic_beam`, `solar_explosion`, `stellar_meteor`, `prism_beam`, `prism_ricochet`, `colorless_flash`, `light_spear`; e, sem ser dano: `mirror_health` e `crown_health` (vida dos espelhos e da coroa) e `shield_reflect_percent` (quanto o Escudo Térmico devolve) |
| Penasyd | `scissors`, `bite`, `tail`, `sandstorm`, `gold_spear`, `gold_beam`, `greed_web`, `sand_worm`, `kings_lance`, `golden_breath`, `sand_funnel`, `fools_gold`, `spear_rain`, `burning_runes`, `eye_of_the_storm`; e, sem ser dano: `statue_seconds`, `theft_seconds` e `sand_bonus` |

Os feixes mantêm suas frequências originais; o dano é **por pulso**, e os quatro
feixes de Penasyd compartilham um único acerto. O bônus de deserto é aplicado
depois do dano configurado, quando ativado. Lanças, ondas e teias guardam o dano
calculado no momento da criação. Ataques durante voos/saltos que usam golpes
corpo a corpo seguem `base_damage`. `song_contact` é o dano mínimo de contato
das criaturas não-monstro comandadas por Gaia; monstros preservam seus ataques.
As habilidades de transporte, escudo, cura e controle continuam com seus efeitos
próprios. Dano zero zera o acerto direto; dano de incêndio/poções segue as regras
normais dos efeitos aplicados pela habilidade.

Em **`[made_in_sauron.explosions]`**, `fireball_power` e `meteor_power` configuram
o poder das explosões vanilla, separado do dano direto de contato/impacto.
Ambos aceitam valores de 0 a 16.

A **0.58.0** mudou três padrões de Made In Sauron (`base_damage` 300 → 400, `flamethrower` 15 → 20 e `fireball_hit` 6 → 100).
Num arquivo de antes, os valores que ainda estiverem no padrão antigo passam sozinhos para o novo, uma única vez; os que você
tiver mudado ficam como estão. `made_in_sauron.revision` só marca que isso já foi feito. A chave `thunder` virou
`electrokinesis` (dano por pulso) e começa no padrão novo.

Todos têm **`regeneration`** e **`immunities`** em `passives`. A chave de imunidades
controla poções, queda, cactos e dano das próprias habilidades, além de fogo nos
chefes originalmente imunes e explosões para Monochromatic. As demais chaves são:

| Chefe | Passivas adicionais |
| --- | --- |
| Made In Sauron | `heat_absorption`, `adaptation` |
| Zasworder | `oxidation` |
| Gaia | `nature_aura`, `fire_vulnerability` |
| Monochromatic | `solar_regeneration`, `beam_absorption`, `supremacy` |
| Penasyd | `gold_absorption`, `desert_bonus`, `midas_touch` |

Regeneração solar e absorção de calor/ouro/feixes têm suas próprias chaves.
A Regeneração Ultra de Gaia continua sendo uma habilidade ativa. Desativar
Supremacia permite que as criaturas comuns selecionem e firam Monochromatic e encerra a fuga
forçada. A absorção de feixes e as imunidades são independentes; desative também
as proteções relevantes para permitir que uma fonte de dano o machuque.

Exemplo de trecho do arquivo:

```toml
[penasyd]
health = 1500.0
base_damage = 100.0
armor = 12.0
regeneration_per_second = 2.0

[penasyd.skill_damage]
sandstorm = 70.0
gold_spear = 40.0
gold_beam = 10.0
greed_web = 120.0

[penasyd.passives]
regeneration = true
immunities = true
gold_absorption = false
desert_bonus = true
midas_touch = true
```

Desde a **0.19.0**, Made In Sauron dorme congelado na câmara criogênica do **Laboratório Maximus** (veja **Sauron
Update**): um clique no computador da câmara, ou quebrar o vidro da jaula, o liberta. O ovo que chocava em 20 segundos
foi removido. Para invocar o chefe diretamente:

```mcfunction
/summon ucdm:made_in_sauron ~ ~ ~
```

Desde **0.0.14**, há também um **spawn egg** na aba criativa para invocação
imediata, disponível com `/give @s ucdm:made_in_sauron_spawn_egg`.

## Atributos

| Atributo | Valor |
| --- | --- |
| Vida máxima | 4.000 |
| Dano corpo a corpo | 400 |
| Armadura | 40 |
| Velocidade | 0,425 |
| Resistência à repulsão | 1 |
| Rastreamento de alvo | 128 blocos |
| Alcance corpo a corpo | 4,6 a 8,3 blocos do centro do corpo, conforme o golpe |
| Escala visual | 1,3× (modelo da 0.46.0) |
| Caixa de colisão | 3,4 blocos de largura × 5,2 de altura, mais cabeça, pescoço e cauda |

O rastreamento atua sobre entidades em chunks carregados. Durante uma perseguição
a um jogador, os bosses mantêm temporariamente ativa uma pequena região ao redor
do próprio chunk, para que a IA não congele ao sair da distância de simulação do
jogador. Esses tickets acompanham o boss, são liberados ao perder o alvo,
desativar a IA ou remover/matar a entidade, e expiram em 2 segundos sem renovação.
Não são gravados como chunks permanentemente forçados no mundo. A distância de envio
da entidade aos clientes é configurada para 32 chunks (512 blocos),
sujeita à distância de visão do servidor. O chefe tem barra de vida, não despawna
por distância nem no Pacífico e concede 1.000 pontos de experiência ao morrer.
Jogadores no Criativo e Espectador são ignorados pela seleção de alvos e pelas áreas das habilidades.
**Made In Sauron e Zasworder atacam jogadores, monstros, outros chefes e animais** em chunks
carregados, procurando o alvo elegível mais próximo **com linha de visão** dentro
de 128 blocos. Para **avistar** um alvo é preciso linha de visão; depois disso, desde a
**0.47.1**, árvores e paredes não fazem nenhum boss esquecer um jogador (ver
[Memória do alvo](#memória-do-alvo--versão-0471)). **A partir da versão 0.0.5, os três bosses revelam
o último agressor que efetivamente os feriu** e conseguem acompanhá-lo através
de paredes, respeitando o limite de 128 blocos e suas restrições de alvo. Essa
memória é salva com a entidade e é substituída quando outro agressor causa dano.
Gaia busca jogadores naturalmente, mas, desde a versão **0.0.6**, também pode
atacar o último agressor que a feriu, incluindo animais, monstros e outros chefes.
A Canção da
Natureza também revela temporariamente o jogador aos mobs comandados.
A seleção natural e as áreas de ataque excluem a
própria espécie. Made In Sauron e Zasworder podem lutar um contra o outro.

### Memória do alvo — versão 0.47.1

- **Jogadores:** depois de avistado, o jogador continua sendo o alvo mesmo atrás de árvores, paredes ou debaixo da terra,
  por quanto tempo for. Só escapa morrendo, mudando de dimensão ou ficando a mais de 128 blocos.
- **Mais de um jogador:** se o alvo passar 5 s escondido e houver outro jogador à vista, o boss troca para ele.
- **Outras criaturas:** são esquecidas depois de 10 s fora de vista, para o boss não ficar preso atrás de um animal numa caverna.
- **Quem o feriu** é sempre lembrado, mesmo sem nunca ter sido visto. King Lurker, Lord Golem, Saurophaganax, Xalthurion,
  Pyrotitan e Aerocolossus não tinham essa regra.
- Vale para os 20 bosses que usam `BossTargeting`. O Rocket Tyrant tem regra própria: mantém o alvo sem precisar vê-lo,
  até 128 blocos do totem dele.

### Alcance e limite de distância — versão 0.57.1

Até a 0.57.0 os bosses avistavam presas a até 512 blocos. Iam atrás de um animal ou monstro distante, saíam da área que
o jogo mantém ativa ao redor dos jogadores e ficavam congelados no horizonte. Agora:

- O rastreamento é de **128 blocos** (8 chunks) para os 20 bosses que usam `BossTargeting` e para o Megahorn.
- **Criaturas** só são caçadas perto de algum jogador: até um chunk a menos que a menor entre a distância de renderização
  e a de simulação, no mínimo 32 e no máximo 128 blocos. Ao passar desse limite, a presa é abandonada.
- Os passeios sem alvo de Dryoskel, King Lurker, Lord Golem, Saurophaganax, Xalthurion e Pyrotitan respeitam o mesmo limite.
- Um boss que já esteja longe demais só caça ou passeia **na direção** dos jogadores.
- **Jogadores** não têm esse limite: a perseguição a eles mantém os chunks do próprio boss ativos.
- Chunks sempre carregados (`/forceload`) ficam de fora, porque lá nada congela.

### Perseguição de longa distância — versão 0.0.11

Os bosses usam visão própria, com alcance de **128 blocos** (512 até a 0.57.0). Paredes continuam escondendo
quem o boss ainda não viu; a exceção do agressor revelado é preservada. Um jogador já
visto é mantido até morrer, mudar de dimensão, ficar inelegível ou sair dos 128 blocos.

Made In Sauron e Zasworder refazem trajetos por etapas de até **16 blocos**, com
busca de caminho limitada a uma região local de 32 blocos, sem abandonar o alvo
quando um caminho parcial termina. Se uma etapa falhar, continuam tentando
avançar com o controle de movimento e colisões normais. Gaia mantém seu voo de
perseguição com o mesmo alcance de rastreamento. As pausas de conjuração e os
alcances próprios das habilidades continuam fazendo parte do combate.

O mod eleva os tetos dos atributos globais de vida e armadura para **pelo menos
1.000.000 e 1.000**, respectivamente, pois os limites vanilla são 1.024 e 30. Isso
permite os valores solicitados sem alterar os atributos-base dos demais mobs.

## Passivas

- **Imunidades:** fogo, lava, cactos, queda, efeitos de poção e dano produzido
  pelas próprias habilidades, **menos a bola de fogo que alguém rebate nele**.
- **Absorção de calor:** em contato com fogo, lava ou magma, cura **120 de vida
  (3% da vida máxima) por segundo**, limitada à vida máxima. **O que ele bebe esfria**: o fogo que ele toca some, o
  magma vira pedra-negra e a lava, obsidiana (ou basalto, se só escorria), então uma poça não o cura para sempre.
- **Regeneração contínua:** cura **2 de vida por segundo**.
- **Adaptação:** registra categorias independentes de dano desarmado, armado,
  projétil, explosão e demais fontes. Cada **3 acertos efetivamente recebidos**
  na mesma categoria acrescenta um nível. Os níveis reduzem o dano em
  **25%, 50% e 75%** (o teto), a partir do próximo acerto. Cada janela dura
  **20 segundos desde o primeiro acerto**; depois disso a categoria é reiniciada.
  Ela **aparece**: as escamas acendem na cor do dano a que ele se adaptou (armado vermelho, desarmado âmbar, projétil azul,
  explosão roxo, demais verde; mais forte a cada nível, revezando se houver várias), e sob a barra de vida ficam o ícone e a
  redução de cada uma.
  Adaptações e recargas são salvas com a entidade.

## Habilidades e condições

As decisões são avaliadas a cada **0,5 segundo**, em ordem de prioridade da
tabela. Uma habilidade só pode começar se sua recarga acabou e o chefe não está
usando outra. Há **1 segundo de pausa global** depois de cada habilidade e
**3 segundos iniciais** antes da primeira. As recargas começam no início da conjuração.

| Prioridade / habilidade | Condição e chance por avaliação elegível | Recarga | Efeito |
| --- | --- | --- | --- |
| 1. Tremor de Nível | Alvo inacessível por 3 segundos e a até 32 blocos; 100% | 15 s | O chão **embaixo do alvo** é marcado no começo e estoura a 2,3 s: 200 de dano num raio de 16 e obstáculos destruídos num disco de raio 16, de um bloco abaixo até 12 acima do centro. |
| 2a. Puxão Gravitacional | Alvo entre 30 e 125 blocos, ou inacessível por 3 s e a até 125; 65% de ativar uma das alternativas, com 50% de escolher o puxão | 10 s, compartilhada com o salto | Suga por 1,6 s; ergue o alvo e o traz por até 5 s, **quebrando os blocos fracos do caminho** (obsidiana, netherita e afins seguram, e ele solta), e o larga diante da boca: em seguida vem **a mordida ou a chifrada**. |
| 2b. Salto Devastador | Mesmas condições do puxão; 50% de escolher o salto quando a aproximação é ativada | 10 s, compartilhada com o puxão | Carrega por 0,9 s, **marca no chão onde vai cair** e voa por **1 a 2 s, conforme a distância**, subindo até 28 blocos. O impacto causa 500 de dano em área e nivela o terreno num raio de 12 blocos. |
| 3. Empurrão Gravitacional | Alvo a até 12 blocos, com menos de 20 de dano recebido nos últimos ciclos de 5 s, ou inacessível por 2 s; 25% | 12 s | Carrega por 0,9 s; **todos** dentro da esfera vermelha (raio de 13) levam 10 de dano e são arremessados para longe dele, até **40 blocos**. Dano de queda segue as regras normais. |
| 4. Eletrocinese | Alvo visível a até 20 blocos; 20% | 15 s | Carrega por 2 s e solta **5 pulsos** em 0,6 s, das mãos ao alvo (até 24 blocos): 35 de dano por pulso. De cada atingido a corrente **salta para outro a até 9 blocos**, até 8 vezes, perdendo 15% a cada salto. Paredes a detêm. |
| 5. Chuva de Meteoros | Alvo a até 96 blocos; 12% | 30 s | A partir de 1,2 s, cinco chamados de 2 meteoros de magma (10 ao todo), vindos de até 40 blocos de altura e **marcados no chão** até caírem. Sete caem numa área de 24 × 24 em volta do alvo e **três miram para onde ele está indo**. Poupam quem o chefe não ataca. |
| 6. Bolas de Fogo | Alvo a até 64 blocos; 30% | 8 s | Cospe 1, 1 e depois um leque de 3 bolas de rocha derretida, separadas por 3 blocos: **100 de dano no contato** e explosão de poder 3 (Ghast: 1). **Um golpe as manda de volta**, e a devolvida tira 100 dele, ignorando a armadura. |
| 7. Lança-chamas | Alvo a até 24 blocos e visível; 45% | 6 s | Inspira por 1 s e varre um jato de 24 blocos por 1,8 s; **20 de dano por tick** em quem está no jato, ignorando quadros de invulnerabilidade, e **carboniza**. O fogo leva alguns ticks para chegar longe, então o jato se curva como um chicote, e queima onde se vê. Paredes o detêm. Só põe fogo no chão com `mobGriefing`. |
| 8. Investida | Alvo no chão entre 11 e 26 blocos, visível e no mesmo nível; 50% | 8 s | Agacha e salta até 20 blocos em menos de meio segundo; quem estiver no caminho leva o dano corpo a corpo (400) e é arremessado à frente. **Arrebenta os blocos do caminho, obsidiana e netherita inclusive**; mas de cabeça em algo denso demais (bedrock, ardósia-abissal reforçada ou blocos de titânio, tungstênio, nióbio, califórnio e ultracarbono, tag `ucdm:stuns_made_in_sauron`) ele fica **atordoado por 2 s**. |

O tremor preserva bedrock e blocos indestrutíveis, e processa a destruição em
lotes de até 512 blocos por tick. A detecção de inacessibilidade considera linha
de visão, navegação sem progresso e diferença de altura. As forças gravitacionais
respeitam colisões; o tremor serve para abrir esconderijos sólidos.

O Salto Devastador mira a posição do alvo no momento do lançamento, respeita
colisões e o limite de altura do mundo e causa impacto ao aterrissar, atingir
uma parede ou concluir o arco. Seu nivelamento também preserva bedrock e blocos
indestrutíveis, de um bloco abaixo até 12 acima do ponto de impacto. A trajetória
é salva caso a entidade seja descarregada durante o salto. O chefe é imune ao
próprio impacto e ao dano de queda.

Os meteoros são blocos de magma visuais de 2,5×. Ao colidir, causam **120 de dano
num raio de 8**, além de uma **explosão de poder 4**, incendeiam vítimas por 10 s
e espalham **magma como maioria**, com pequenas quantidades de **pedra negra
(blackstone) e basalto**, sem depositar lava. Até 25 colunas distintas recebem
magma; a cada seis depósitos, uma rocha alternando pedra negra e basalto é
colocada acima quando há espaço. As explosões de meteoros e bolas de fogo seguem
`mobGriefing`; o tremor, o impacto do salto, a ignição do feixe e os depósitos de rochas são
efeitos explícitos das habilidades.

## Visual e animações de Made In Sauron

Refeito do zero na **0.54.0**, a partir da imagem de referência (`Recursos/made_in_sauron/referencia.png`): um dragão-lagarto
vermelho de barriga rosada, com vela, chifres e cristas dourados, espinhos na cauda e garras pretas. São 106 caixas em 34 ossos,
montadas no Blockbench pelo MCP; as medidas e as cores saíram da própria imagem. Três coisas diferem dela de propósito: as mãos
têm três dedos normais, cada garra sai da ponta do seu dedo (os dentes também são cubos, presos na gengiva) e os **dois** pixels
de cada olho são verdes. Eles brilham no escuro. Toda peça encosta em outra, em todas as poses.

Ele **anda de pé**, como na imagem, com as mãos de lado, e fica **semi-quadrúpede** quando a animação pede: galopa nas quatro
patas e se apoia nas mãos ao aterrissar, investir, cuspir fogo, pisar e fazer o chão tremer. As mãos só giram para a frente
quando vão ao chão ou golpeiam.

| Arquivo em `Recursos/made_in_sauron` | O que faz |
| --- | --- |
| `medidas.json`, `modelo.py` | As caixas medidas na imagem e o esqueleto montado com elas. |
| `pintura.py`, `camera.py` | Pintam cada texel com a cor que ele tem na imagem, em paletas curtas. |
| `animacoes.py` | As 23 animações, todas novas. |
| `animar.py` | Leva só as animações pedidas ao `.bbmodel`, sem abrir o Blockbench. |
| `gerar_efeitos.py` | Desenha a bola de fogo, o contorno das escamas e os ícones da Adaptação. |
| `construir_modelo.py` | Monta tudo no Blockbench (MCP na porta 3000) e grava `made_in_sauron.bbmodel`. |
| `exportar_modelo.py` | Leva o modelo ao jogo, gera brilho, gelo e golpes espelhados e grava `made_in_sauron_paths.json`. |

`made_in_sauron_paths.json` diz onde estão a boca, as mãos e a cauda a cada tick. É por essa tabela que o servidor acerta **só o
que o modelo encosta, e no tick em que encosta**.

É desenhado a **2,15×** (1,65× antes da 0.61.0): ~16 blocos de comprimento e ~8 de altura até os chifres.

**Golpes físicos** (400 cada, um acerto por golpe):

| Golpe | Quando | Acerta em |
| --- | --- | --- |
| Mordida | À frente, até 8,1 blocos | 0,55 s |
| Chifrada | À frente, até 8,6 blocos; arremessa para cima | 0,7 s |
| Garra | À frente, até 5,7 blocos, com a mão do lado do alvo | 0,6 s |
| Cauda | Alvo dos lados ou atrás, até 10,8 blocos; ele gira a traseira para o alvo, varre e arremessa | 0,7 a 0,95 s |
| Pisão | Dois ou mais por perto (ou às vezes); empina e cai sobre as mãos: raio de 7 em volta delas | 1 s |

**Habilidades, no compasso da animação:**

| Habilidade | Animação e momento do efeito |
| --- | --- |
| Lança-chamas (3,6 s) | Inspira por 1 s; de 1,1 s a 2,9 s o jato sai da boca e **varre de um lado ao outro junto com a cabeça**. |
| Bolas de Fogo (2,5 s) | Três cuspidas, a 0,95 s, 1,4 s e 1,85 s: uma bola, outra, e um leque de três. |
| Tremor de Nível (3,2 s) | Pisa com um pé (0,65 s) e com o outro (1,25 s), e cada pisada tira do chão quem está a até 8 blocos; empina e crava as duas mãos a 2,3 s. |
| Puxão Gravitacional (3 s) | Suga a gravidade azul pela boca aberta e arranca o alvo quando joga a cabeça para trás, a 1,6 s. |
| Empurrão Gravitacional (2,3 s) | Encolhe-se e dispara quando o pescoço estala para cima, a 0,9 s. |
| Eletrocinese (2,9 s) | Ruge para o céu com a corrente pulando de mão em mão; de 1,2 s em diante faíscas cercam o alvo, e a 2 s, quando os punhos descem, ela salta. |
| Chuva de Meteoros (5,4 s) | Cinco chamados, um a cada 0,8 s, alternando as garras e os pés; dois meteoros por chamado. |
| Salto Devastador | Agacha por 0,9 s, voa esticado por 1 a 2 s, aterrissa com as patas no chão no instante do impacto e ruge por mais 2,2 s antes de voltar a agir. |
| Investida (1,15 s) | Agacha e salta de cabeça baixa sobre um alvo a 11–26 blocos. |
| Atordoado (2,2 s) | É jogado para trás, a cabeça roda com estrelas em volta e ele a sacode antes de voltar a si. |

- **Passo:** andar e correr seguem a distância que ele realmente percorre; os pés e as mãos não patinam. Cada pisada que
  desce faz som e levanta poeira.
- **Pulos e quedas** têm salto e aterrissagem próprios, e ele se firma por 0,6 s antes de seguir.
- **Hitbox:** 4,2 × 6 no corpo, mais cinco caixas (cabeça, pescoço e três na cauda) que acompanham a animação, também parado,
  andando e no galope.
- As animações sempre tocam até o fim, mesmo que o alvo morra no meio.

As esferas da gravidade usam o mesmo efeito do pulso do Electronite, com cor e duração próprias
(pacote `ucdm:energy_sphere`).

## Equipamentos de Sauron — versão 0.0.17

### Escamas e lingote

Made In Sauron deixa **18–27 Escamas de Made In Sauron** (`ucdm:made_in_sauron_scale`)
ao morrer, além do olho. A quantidade é aleatória, inclusiva, e respeita
`doMobLoot`. Desde **0.0.18**, as escamas têm nome **rosa** e são preservadas pelo Toque de Midas.

Uma receita **shapeless**, na bancada de trabalho, consome **4 escamas + 4
lingotes de netherita** e produz **1 Lingote de Sauron** (`ucdm:sauron_ingot`).

### Armadura de Sauron

Na mesa de ferraria, use **o mesmo Molde de Melhoria de Netherita**, uma peça de
armadura de netherita e **1 Lingote de Sauron**. O processo consome o molde e o
lingote, preserva o nome personalizado e os encantamentos e produz a peça de
Sauron sem dano acumulado.

| Peça | Proteção | Toughness | Resistência à repulsão |
| --- | --- | --- | --- |
| Elmo | 9 | 9 | 0,25 |
| Peitoral | 24 | 9 | 0,25 |
| Calças | 18 | 9 | 0,25 |
| Botas | 9 | 9 | 0,25 |
| Conjunto completo | **60** | **36** | **1** |

Proteção e toughness são **3× os valores da netherita**. O teto global de
toughness é elevado para pelo menos **36**, permitindo o valor completo.
Todas as peças são **indestrutíveis por uso**, e os itens caídos são protegidos
de **fogo, lava e explosões**.
Desde **0.0.18**, as quatro peças, o Lingote de Sauron e a Lâmina da Extinção
têm seus nomes exibidos em **vermelho**.

- **Peitoral:** imunidade a danos de fogo/lava e limpeza das chamas enquanto
  equipado, sem aplicar efeito de poção.
- **Botas:** permitem caminhar na superfície da lava, usando colisão na altura
  real do fluido, inclusive lava corrente. O terreno permanece como lava e
  o contato na superfície é protegido contra queimaduras.
- **Imunidade à oxidação:** todas as peças e a espada de Sauron são excluídas
  da transformação em Ferrugem de Zasworder, inclusive ao tocar o chefe no chão.

As texturas `sauron_layer_1.png` e `sauron_layer_2.png` são usadas pelo modelo
de armadura vanilla; os quatro ícones usam as texturas de cada peça fornecidas.

### Lâmina da Extinção

`ucdm:extinction_blade` é uma espada indestrutível com **50 de dano total** desde **0.0.18**, **1,4
de velocidade de ataque** e **+5 blocos de alcance de interação com entidades**
na mão principal (8 blocos com o alcance-base de 3 do jogador).
Vem com **Aspecto Flamejante I** e **Repulsão V**. A receita já produz a espada
encantada; a aba criativa também entrega essa versão. Os encantamentos-base são
garantidos ao entrar no inventário, incluindo itens obtidos por comando — mas **só uma vez**: desde a
0.0.62, uma lâmina desencantada no rebolo continua sem eles (antes eles voltavam, permitindo XP infinito).
Seu item caído é imune a fogo/lava e explosões.

Receita na bancada, com quatro lingotes de Sauron no quadrado superior direito
e um lingote de netherita no canto inferior esquerdo:

```text
· S S
· S S
N · ·
```

- S: Lingote de Sauron.
- N: lingote de netherita.
- ·: espaço vazio.

A textura de **32×32** é usada por um modelo `handheld` com escala **2× a escala
vanilla** nas mãos em primeira e terceira pessoa, incluindo a mão esquerda.
Na versão **0.0.19**, a posição do modelo nas duas mãos foi ajustada para alinhar
a pegada ao cabo da espada ampliada, em primeira e terceira pessoa.

### Conquista: Pânico Vulcânico

**Pânico Vulcânico** (`ucdm:volcanic_panic`) é uma conquista de categoria
**desafio**, ligada à conquista de armadura de netherita. Exige possuir as
quatro peças de Sauron e a Lâmina da Extinção simultaneamente, contando também
as peças equipadas. Ao completar, mostra o toast de desafio e anuncia no chat.

Os itens estão na aba criativa e podem ser obtidos por comando:

```mcfunction
/give @s ucdm:made_in_sauron_scale
/give @s ucdm:sauron_ingot
/give @s ucdm:sauron_helmet
/give @s ucdm:sauron_chestplate
/give @s ucdm:sauron_leggings
/give @s ucdm:sauron_boots
/give @s ucdm:extinction_blade
```

## Zasworder — Demônio Primordial da Lâmina Enferrujada

Refeito do zero na **0.55.0**, a partir da imagem de referência (`Recursos/zasworder/referencia.png`): modelo, 26 animações,
golpes, invocação e habilidades.

### Ritual de invocação: o Golem Enferrujado

1. Jogue uma **espada de ferro** na água e deixe-a submersa por **10 segundos seguidos**. Ela vira uma **Espada Enferrujada**,
   com **5 pontos de durabilidade**.
2. **Na chuva**, golpeie um **Golem de Ferro** 5 vezes com ela. A cada golpe a ferrugem desce mais pelo corpo dele e ele fica
   mais lento e mais fraco. Fora da chuva o golpe não conta, e um aviso diz por quê.
3. No quinto golpe o golem trava, enferrujado da cabeça aos pés, e racha por 2 segundos.
4. Zasworder o **rasga de dentro para fora** (4 s, intocável enquanto sai), no lugar onde o golem estava. O corpo do golem se
   parte e deixa 4 de Ferrugem.

É preciso espaço para o corpo de Zasworder perto do golem: se não houver, um aviso aparece já no primeiro golpe e ele não conta.
A ferrugem do golem é salva com ele. O antigo ritual (cortar a si mesmo e responder à pergunta) não existe mais.

Comandos para desenvolvimento:

```mcfunction
/give @s ucdm:rusted_sword
/give @s ucdm:rust
/give @s ucdm:rusted_metal_block
/give @s ucdm:zasworder_spawn_egg
/summon ucdm:zasworder ~ ~ ~
```

### Atributos e passivas

| Atributo | Valor |
| --- | --- |
| Vida | 2.000 |
| Dano corpo a corpo | 180 |
| Armadura | 16 |
| Velocidade | 0,5 |
| Resistência à repulsão | 1 |
| Rastreamento | 128 blocos |
| Alcance corpo a corpo | 4,4 blocos a partir do centro (lâminas) e 3,7 (ganchos) |
| Escala visual | 1,65× (cerca de 6 blocos até os chifres e 9 do focinho à ponta da cauda) |
| Caixa de colisão | 3,6 × 5,375 blocos |

Zasworder tem barra de vida, regenera **2 de vida por segundo**, não despawna por
distância ou no Pacífico e concede 750 de experiência. É imune a fogo, lava,
poções, queda, cactos e ao dano das próprias habilidades.
Ao ser golpeado, usa `minecraft:entity.wither.hurt` com **pitch 0,5**, uma oitava
mais grave que o som original. Essa alteração é aplicada apenas ao som de dano.
A cabeça, o pescoço e a cauda têm hitboxes próprias, que seguem a animação.
O spawn egg de Zasworder está disponível na aba criativa.

**Oxidação Primordial:** cada golpe dele enferruja **uma** peça de metal da vítima em **um estágio**, e cada golpe corpo a corpo
que o fere enferruja em um estágio a arma usada. A peça mostra "Enferrujando 1/3" e "2/3" na descrição; no **terceiro estágio**
ela se perde: espadas viram Espadas Enferrujadas e o resto vira **Ferrugem**, no próprio slot. Golpes que não causam dano não
enferrujam nada, e cada habilidade enferruja uma peça por vítima, não importa quantos cortes acertem. Itens metálicos jogados
no mundo que tocam seu corpo oxidam de uma vez, com a quantidade preservada.

Enferrujam o ferro, o ouro, a netherita, o cobre e, desde a 0.55.0, os metais do UCDM: **adamantita, cobalto, tungstênio,
califórnio, nióbio e urânio** (minérios, blocos, lingotes, pepitas, pós, ferramentas, arcos e armaduras). **Titânio e platina não
enferrujam**, nem couro, madeira, diamante, as peças de Sauron ou qualquer peça tratada com a Jóia da Ferrugem.

A classificação usa os materiais das ferramentas/armaduras, uma lista de itens
metálicos vanilla e as tags comuns de ferro, ouro, netherita e **cobre**. Lingotes,
cobre bruto, minérios, variantes dos blocos de cobre (inclusive enceradas), portas,
alçapões, lâmpadas, grades, para-raios, lunetas e pincéis também viram Ferrugem.
Ferramentas e armaduras de outros mods reparáveis com lingotes de cobre são
reconhecidas como metálicas. Mods/datapacks
podem acrescentar itens em `ucdm:oxidizable_metals`. A ferrugem ocupa o slot até
ser retirada pelo jogador; a conversão não desloca itens para outros slots nem
depende de espaço livre na mochila.

### Habilidades

As decisões são avaliadas a cada **0,5 segundo**, com 3 segundos iniciais de espera e 1,5 segundo de pausa após cada
habilidade. As chances são por avaliação elegível; as recargas começam no início da conjuração. Cada habilidade e cada golpe tem
animação própria, e o dano sai no instante em que a lâmina passa.

| Habilidade | Condição e chance | Recarga | Efeito |
| --- | --- | --- | --- |
| Teletransporte | Alvo a mais de 24 blocos, sem linha de visão ou com mais de 5 de altura de diferença; 65% | 8 s | Um poço com borda de serra enferrujada se abre no chão; ele afunda, surge de outro a cerca de 6 blocos do alvo e já sai **cortando para cima**: 100 num corte em pé de 14 blocos, que joga a vítima para o alto. O chão não é alterado (0.70.1). |
| Colheita de Ferrugem | 3 ou mais cicatrizes a até 10 blocos do alvo; 60% | 10 s | Crava as lâminas no chão: as cicatrizes de metal enferrujado a até 48 blocos brilham por 0,5 s e **explodem em lâminas**, 120 num raio de 2 (cada vítima uma vez). Quebrar as cicatrizes antes evita. |
| Contra-Corte | Foi golpeado corpo a corpo há pouco, alvo a até 9 blocos; 40% | 12 s | Fica em guarda por 1,5 s. Quem bater corpo a corpo não causa dano e leva **200** de volta. Um **projétil** atravessa a guarda e o deixa **atordoado por 2 s**. |
| Corte Primordial | Alvo a até 50 blocos; 12% | 30 s | Carrega por 3 s e solta um anel que se abre até 50 blocos em 1,25 s. Causa 400 **só onde passa, quando passa**, numa faixa entre 0,3 e 1 bloco acima dos pés dele: dá para **pular por cima** ou **se abaixar numa vala**. O terreno se abre junto com o anel, do centro para fora. |
| Chuva de Cortes | Alvo a até 40 blocos; 20% | 13 s | **Seis ondas de cortes cruzados em 1,25 s**, lançadas ao mesmo tempo em **até 4 alvos**: 45 por corte. A mira de cada onda trava 0,15 s antes, então correr de lado desvia. |
| Magnetismo Corrosivo | Alvo com metal, entre 6 e 24 blocos; 35% | 14 s | Por 2 s puxa todos num raio de 24 com força **proporcional às peças de metal** vestidas e nas mãos. Sem metal, nada acontece. Atrai também o metal caído no chão. |
| Vício de Pavor | Alvo a até 60 blocos; 20% | 15 s | Força todos num raio de 60 a olharem para ele por 4 s, com Lentidão IV e Fadiga III. Um segundo depois, **avança num corte cruzado** sobre quem ficou preso: 150, e o **escudo bloqueia**. |
| Super Salto | Alvo entre 6 e 96 blocos; 30% | 10 s | Salta em arco de até 24 blocos de altura; paredes no caminho não o interrompem mais. O impacto causa 80 num raio de 6 e solta 5 cortes de 14 blocos **em leque na direção do alvo** (20 cada). |
| Corte de Ferrugem | Alvo a até 24 blocos; 45% | 6 s | Dois cortes de 28 × 8 × 3 blocos, um com cada lâmina (100 cada). A mira de cada um **trava 0,4 s antes** e uma **linha laranja no chão** mostra por onde ele vai passar. Deixam a cicatriz de metal enferrujado no fim. |

**Segunda fase (40% de vida):** ele ruge, empurra quem está perto e a **ferrugem começa a descer pelo corpo dele**, da cabeça aos
pés, em 16 etapas, até cobri-lo inteiro perto dos 8% de vida. Fica 20% mais rápido, as recargas andam 50% mais rápido e os cortes
vêm em pares: o golpe comum usa as duas lâminas, o Corte de Ferrugem vira uma cruz, o Corte Primordial solta dois anéis e a Chuva
de Cortes lança três cortes por alvo em cada onda. A fase só termina se ele se curar acima de 55%.

**Golpes comuns (180):** varrida com uma das lâminas, tesoura com as duas e a rasgada com os ganchos, que puxa a vítima para baixo.

Os cortes preservam bedrock e blocos indestrutíveis. Água e lava removidas pelo corte podem voltar a fluir pelas regras normais do
mundo. Os portais (5 × 5 blocos) preservam blocos com inventários. Portal, salto e cicatrizes são salvos com a entidade. A oxidação
e os cortes não dependem de `mobGriefing`.

### Modelo e animações — versão 0.55.0

São 121 caixas em 33 ossos, montadas no Blockbench pelo MCP; medidas e cores saíram da imagem: oito olhos que brilham no escuro,
uma lâmina em cada braço de cima, um gancho em cada braço de baixo e uma fileira de 15 espinhos no meio das costas, azuis e roxos alternados.
A ferrugem da segunda fase é uma camada desenhada por cima da textura. Tudo é gerado por `Recursos/zasworder/`
(`modelo.py` → `pintura.py` → `construir_modelo.py` → `exportar_modelo.py`; `ferrugem.py` pinta o golem e o bloco).

### Ferrugem, Jóia da Ferrugem e Bloco de Metal Enferrujado

| Receita | Resultado |
| --- | --- |
| 9 Ferrugens | 1 Bloco de Metal Enferrujado (e de volta) |
| 1 Ferrugem | 1 corante laranja |
| 1 Ferrugem na fornalha ou no alto-forno | 1 pepita de ferro |
| Jóia da Ferrugem + qualquer arma, ferramenta ou armadura que enferruje | A mesma peça, limpa e **imune à ferrugem para sempre** |

**Limpar com a jóia (0.68.0):** clique com o botão direito num Bloco de Metal Enferrujado, ou em cobre oxidado de qualquer
tipo, e a jóia limpa **todos os blocos conectados em sequência**: metal enferrujado vira bloco de ferro e o cobre volta a
brilhar (até 512 por clique). A jóia não se gasta. A receita que fazia blocos de ferro com ela saiu.

O **Bloco de Metal Enferrujado** é uma chapa rebitada tomada pela ferrugem, com riscos e bordas gastas em que o aço ainda aparece,
em três desgastes que se alternam nas paredes (refeita na 0.70.1).

### Visual dos cortes remotos — versão 0.0.3

O Corte de Ferrugem e os cinco cortes do Super Salto têm um visual inspirado nas
lâminas remotas do Sukuna: uma linha branca/cinza muito fina com borda preta,
curvatura suave, pontas afiladas, dois rastros curtos e uma marca que desaparece
rapidamente no ar. A lâmina percorre visualmente o alcance em 4 ticks (0,2 s),
e o efeito desaparece em 10 ticks (0,5 s). Cortes verticais e horizontais mantêm
suas orientações. O Corte Primordial agora mostra uma lâmina circular que se
expande até 50 blocos (em 25 ticks desde a 0.55.0, junto com o dano), com o mesmo contorno contrastante.

Na versão **0.0.20**, os cortes passaram a deixar uma **fenda dimensional nítida**
no espaço: núcleo preto sólido envolto por borda branca e halo claro, legível
tanto de dia quanto à noite e sempre voltado para a câmera. A lâmina em
crescente fica mais espessa, para no fim do alcance e se dissolve; a fenda
permanece aberta ao longo de todo o trajeto e se fecha nos últimos 10 ticks,
com duração total de 26 ticks (1,3 s). O Corte Primordial deixa um anel com o
mesmo visual. A mudança é apenas visual.

Na versão **0.0.21**, foi corrigida a matriz usada para desenhar os cortes: a
rotação da câmera era aplicada duas vezes, o que deslocava a origem dos cortes
para pontos aleatórios perto do Zasworder e inclinava o anel do Corte
Primordial. Agora os cortes saem do corpo dele e o anel fica horizontal.

### Áudio — versão 0.0.22

O som ambiente (`Recursos/zasworder.ogg`) era estéreo e estava com pico de
**+25,9 dBFS**: 78% das amostras passavam do limite e eram cortadas na
reprodução, e o Minecraft não atenua sons estéreo com a distância. O arquivo foi
convertido para **mono** e normalizado para pico de **−3 dBFS**, sem clipping;
agora ele diminui ao se afastar do chefe. O original está preservado em
`Recursos/zasworder_original_stereo.ogg` (não é empacotado no JAR).

As habilidades de corte ganharam sons próprios, montados a partir de sons
vanilla com pitch e volume ajustados (podem ser substituídos por resource pack):

| Evento | Quando toca | Base |
| --- | --- | --- |
| `ucdm:zasworder_blade_draw` | Início da conjuração do Corte de Ferrugem, Super Salto e Corte Primordial | Retorno do tridente, pitch 0,75 |
| `ucdm:zasworder_slash` | Liberação de cada corte | Varrida de espada, pitch 0,6–0,7 |
| `ucdm:zasworder_slash_whoosh` | Junto do corte, deslocamento de ar | Arremesso do tridente, pitch 0,55–0,65 |
| `ucdm:zasworder_blade_ring` | Junto do corte, ressonância metálica curta | Bigorna, pitch 1,8–1,95, volume baixo |

Os cinco cortes do Super Salto tocam o conjunto **uma única vez**, para não
somar cinco sons idênticos. O Corte Primordial usa volume maior e pitch mais grave.

### Alcance dos cortes e cicatriz de ferrugem — versão 0.0.23

| Corte | Antes | Agora |
| --- | --- | --- |
| Corte de Ferrugem | 18 de alcance × 6 de largura × ~2 de espessura | **28 × 8 × 3** |
| Cortes do Super Salto (cada) | 8 × 6 × ~2 | **14 × 8 × 3** |

A área de dano acompanha a nova área de destruição. Os valores ficam nas
constantes `SLASH_REACH`, `JUMP_SLASH_REACH`, `BLADE_HALF_WIDTH` e
`CUT_HALF_THICKNESS` de `ZasworderEntity`.

O metal enferrujado deixou de ser espalhado aleatoriamente: forma uma
**cicatriz** no ponto onde a lâmina parou. Um corte horizontal deixa um
**crescente** de blocos atravessando toda a largura da lâmina, curvado para a
frente como o visual do corte; um corte vertical deixa um **sulco reto** ao
longo dos últimos blocos do trajeto. Cada coluna recebe um bloco sobre a
superfície, que é procurada até 8 blocos acima e 16 abaixo do fim do corte.
Os cortes do Super Salto continuam sem deixar ferrugem.

### Made In Sauron — partículas de conjuração

As chamas da conjuração, o fogo e as bolas saem da **boca** do modelo, onde quer que a animação a tenha levado
naquele tick (`made_in_sauron_paths.json`). Dano, alcance, condições e recargas são calculados no servidor.

## Mater Natura Gaia — A Guardiã da Natureza

Gaia pode ser invocada pelo ovo disponível na aba criativa ou por comando:

```mcfunction
/give @s ucdm:gaia_spawn_egg
/summon ucdm:mater_natura_gaia ~ ~ ~
```

### Altar do Bosque — versão 0.32.0

Desde a **0.32.0**, Gaia só vem quando alguém a desafia no **Altar do Bosque**. A antiga reputação natural (que
invocava Gaia quando o jogador cortava árvores, matava animais ou queimava o mato) saiu do mod, junto com a barra
dela no inventário. Assim ninguém chama um dragão de madeira gigante sem querer.

1. Numa **floresta ou selva** do Mundo Superior, **à noite**, coloque um **bloco de musgo** e, nos quatro lados dele
   (norte, sul, leste e oeste), **quatro mudas diferentes** (qualquer muda, inclusive a de bananeira).
2. Jogue uma **maçã dourada encantada** em cima do musgo.
3. Aparece a pergunta **"Desafiar Mater Natura Gaia?"**:
   - **Não** (ou fechar a tela, ou sair do jogo) devolve a maçã e não invoca nada;
   - **Sim**: as mudas murcham (viram arbustos secos), o musgo vira terra e Gaia desce dos céus sobre o altar, num
     rastro de esporos e folhas, com o som de chegada e o título **"O BOSQUE RESPONDEU"**.
- De dia, ou fora de uma floresta ou selva, a maçã só fica no chão e aparece o aviso de que o bosque dorme.
- Se o altar for desfeito antes da resposta, ou se uma Gaia invocada por você ainda estiver viva, a maçã volta.
- Gaia surge pelo menos 48 blocos acima do altar (ou 24 acima do terreno), desce em voo por até 8 segundos e já
  conhece o desafiante, que fica revelado mesmo através de paredes.
- O ovo e os comandos continuam funcionando.

### Atributos e comportamento

| Atributo | Valor |
| --- | --- |
| Vida | 6.000 |
| Dano corpo a corpo | 500 |
| Armadura | 50 |
| Velocidade | 0,4 |
| Resistência à repulsão | 1 |
| Rastreamento | 128 blocos |
| Alcance corpo a corpo | 7,4 blocos do centro do corpo (até onde a cabeça chega) |
| Escala visual | 1,4× (modelo da 0.47.0) |
| Caminhada | ~5,4 blocos por segundo, subindo degraus de até 2 blocos |
| Caixa de colisão | 3,6 × 12,6 blocos, só para não atravessar paredes |
| Caixas de acerto | 10, sobre a cabeça, o pescoço, o tronco, as patas e a cauda |

Gaia **busca naturalmente apenas jogadores** no Sobrevivência/Aventura. Quando
uma criatura a fere, ela passa a retaliar esse agressor, mesmo sendo animal,
monstro ou chefe, acompanhando-o através de paredes. Ataques corpo a corpo,
laser e bombas florais podem atingir esse agressor. Animais e monstros que não
a provocaram continuam protegidos de seus ataques diretos e áreas de dano.
A Canção da Natureza continua sendo usada contra jogadores.

Desde a **0.61.0**, Gaia **anda**. Ela só voa quando precisa (veja [Gaia de patas no chão](#gaia-de-patas-no-chão-e-outros-ajustes--versão-0610)). Voando, pode
quebrar obstáculos para alcançar um alvo conhecido **somente como último recurso**.
Primeiro tenta o caminho livre, voo horizontal, subida e desvio lateral. Para
abrir uma passagem, precisa ficar bloqueada por pelo menos 3 segundos. Remove no
máximo 8 blocos a cada 0,5 segundo, numa sondagem local de até 1,25 bloco à frente,
priorizando os obstáculos que colidem com a abertura necessária. A recuperação
também funciona durante ataques à distância e contra alvos elevados; não depende
do antigo limite de 32 blocos até o alvo. Preserva o solo abaixo do plano inferior
entre Gaia e o alvo, a base diretamente sob o alvo, bedrock, blocos indestrutíveis
e blocos com inventários. Ao chegar ao alcance de ataque, só para de avançar se
não houver uma parede bloqueando o golpe. A antecipação do voo supersônico considera apenas o
movimento horizontal do alvo, evitando perseguir uma previsão abaixo do solo.
A colisão continua ativa.
Na versão **0.0.8**, corpo e cabeça são orientados pela direção real do voo,
incluindo o supersônico, para impedir deslocamento visual de costas. A animação
de voo continua em loop mesmo quando Gaia está parada pairando no ar; com chão sob as
patas e nada para fazer, ela pousa e fica de pé (0.47.0).
Não despawna por distância ou no Pacífico e concede 1.500 de experiência.

É imune a efeitos de poção, queda, cactos e aos danos das próprias habilidades.
**Não é imune ao fogo:** dano de fontes de fogo, ou dano recebido enquanto estiver
incendiada, é multiplicado por 2 antes da redução de armadura. A origem dos fogos
colocados pelo próprio raio é registrada para impedir dano por contato direto
com esses blocos. O som de golpe é `entity.wither.hurt`, com pitch 0,65.

### Passivas

- **Regeneração Avançada:** cura 20 de vida por segundo, dez vezes a regeneração
  contínua dos outros dois bosses.
- **Natureza Conceitual:** a cada 5 segundos, age num raio de 50 blocos. Até oito
  pares de animais adultos próximos da mesma espécie podem se reproduzir,
  respeitando depois a idade e a recarga natural de reprodução dos pais.
  Amostras de solo são cobertas de grama e flores; próximo a árvores existentes,
  podem crescer até duas novas árvores de carvalho por pulso. Não há dano nos animais.

### Habilidades e parâmetros

As decisões são avaliadas a cada 0,5 segundo, com espera inicial de 3 segundos e
pausa global de 1,5 segundo após cada habilidade. Chances são por avaliação
elegível. Recargas começam no início da conjuração.

| Prioridade / habilidade | Condição e chance | Recarga | Efeito |
| --- | --- | --- | --- |
| 1. Regeneração Ultra | Vida abaixo de 55%; 25% | 25 s | Carrega por 1 s e cura 120 de vida por segundo durante 6 s, permanecendo parada. |
| 2. Escudo Natural | Vida abaixo de 80%; 20% | 20 s | Após 1 s, ganha contorno amarelo e imunidade total a dano por 5 s. |
| 3. Voo Supersônico | Alvo a mais de 24 blocos ou usando elytra; 65% | 9 s | Após 1 s, persegue por 4 s, antecipando o movimento do alvo, a 3,2–6 blocos/tick, podendo golpear ao chegar perto. |
| 4. Canção da Natureza | Jogador alvo a até 60 blocos; 15% | 30 s | Após 1,5 s, toca `gaia_song.ogg` em pitch 0,65 e comanda os mobs a até 60 blocos a mirarem o jogador por 10 s. Animais recebem perseguição e ataque de contato de pelo menos 2 de dano. Monstros e chefes mantêm seus ataques próprios. |
| 5. Camuflagem Adaptativa | Alvo válido; 12% | 15 s | Após 1 s, fica invisível durante 5 s, sem usar efeito de poção. |
| 6. Bomba Floral | Alvo a até 96 blocos; 30% | 10 s | Ejeta três projéteis de esmeralda de 2,5 blocos, com partículas verdes, após 1,25/1,75/2,25 s. O impacto causa 400 de dano nos alvos elegíveis num raio de 12 e Veneno II por 12 s. Inclui criaturas que provocaram Gaia. |
| 7. Raio de Energia Solar | Alvo a até 64 blocos; 45% | 8 s | Após 1 s, dispara laser amarelo da cabeça por 4 s, causando 20 de dano a cada 2 ticks, ignorando quadros de invulnerabilidade e incendiando o alvo por 5 s. Pode atingir jogadores e a criatura agressora revelada. |

O laser destrói blocos com dureza entre 0 e 3; obstáculos mais resistentes
interrompem o feixe. O feixe termina na posição do alvo, limitado a 64 blocos,
sem continuar pelo chão atrás dele. O visual é sincronizado com clientes próximos. A Bomba
Floral usa a mesma origem na face da cabeça. Na versão **0.0.9**, uma camada do
renderizador captura a matriz real do osso `head` enquanto Gaia está sendo
desenhada, incluindo a translação, rotação e escala já aplicadas ao modelo. Essa
origem é usada diretamente nos vértices do feixe, sem reconstruir o posicionamento
visual a partir da entidade (desde a 0.47.0, o osso é `cabeca` e a origem é a boca). O destino acompanha os olhos interpolados do alvo
a cada quadro, mantendo o limite de 64 blocos e a interrupção por obstáculos
fortes. O feixe tem núcleo e halo volumétricos, evitando sumir ou achatar quando
aponta diretamente para a câmera. O pacote inclui o ID do alvo; cliente e servidor
devem usar o mesmo JAR atualizado, com protocolo de rede versão 2. A Bomba
Floral também sai da boca. Desde a **0.47.0**, na carga e no disparo a cabeça vira para baixo ou para
cima até ficar de frente para o alvo (de 25° acima a 40° abaixo da pose da animação) e o servidor usa
o mesmo ponto que aparece na tela (`GaiaPaths.java` e `GaiaHeadGeometry.java`). A Bomba
Floral destrói blocos fracos num raio de 5 e espalha musgo, flores, grama e
carvalhos numa área de raio 8, preservando bedrock, blocos indestrutíveis e
blocos com inventários nas substituições de vegetação. As modificações de terreno
são efeitos explícitos, independentes de `mobGriefing`. O controle da canção
termina ao expirar, morrer o jogador ou deixar de existir um alvo válido.

### Modelo e animações — versão 0.47.0

**Dragão de madeira, musgo e folhas**, feito no Blockbench a partir de uma imagem de referência: 44 ossos, 290 cubos e
textura própria de 512×256. Tábuas de casca com veios regulares no corpo; musgo escorrendo pelo dorso; galhada com ramos
e folhas; asas de folhagem entre dedos de madeira; samambaias na crista e na ponta da cauda; garras escuras e olhos em
brasa, que brilham no escuro (o brilho some durante a camuflagem).

| Animação | Quando |
| --- | --- |
| `parada`, `andar` | De pé e andando, com as patas presas ao chão que pisam |
| `decolagem`, `pouso` | Salta do chão abrindo as asas; pousa com o peso todo, levantando terra |
| `chao_…` | Os golpes e habilidades abaixo com as patas no chão, nos mesmos tempos |
| `pairar`, `voar`, `descida` | Parada no ar, em voo e na chegada pelo Altar do Bosque |
| `ataque_mordida` | Golpe corpo a corpo; fere no tick 8, quando a boca alcança o alvo |
| `ataque_garra` (e espelhada) | Golpe em alvos próximos, com a pata do lado deles; fere no tick 9 |
| `raio_solar`, `ultra`, `bomba_floral`, `escudo_natural`, `cancao`, `camuflagem` | Uma por habilidade, com o ápice no instante do efeito |
| `supersonico`, `disparada` | Preparação de 1 s e voo supersônico |
| `morte` | Se estiver no ar, cai até o chão e desaba |

O golpe corpo a corpo não fere mais no instante em que começa: dá para recuar antes de a boca ou a garra chegar. Continua
sendo um golpe por segundo, e as habilidades são escolhidas entre um golpe e outro.

O modelo, a textura e as animações são gerados por `Recursos/gaia/construir_modelo.py`, que os monta no Blockbench aberto
pelo Blockbench MCP (porta 3000), e exportados por `Recursos/gaia/exportar_modelo.py`.

### Efeitos das habilidades — versão 0.0.50

**Feedback das habilidades:**

| Habilidade | Efeitos |
| --- | --- |
| Raio Solar | Luz do sol (partículas douradas e faíscas brancas) é sugada para a boca durante a carga, com um clarão e uma pequena esfera dourada antes do disparo e brilho na boca durante o raio. |
| Regeneração Ultra | Uma espiral verde de vida e brotos sobe ao redor dela, depois uma esfera verde, corações e um ressoar de cristal. Enquanto dura, brotos continuam subindo. |
| Bomba Floral | Pétalas e pólen se juntam na boca antes de cada bomba e saem numa nuvem de folhas de cerejeira no disparo. |
| Supersônico | O ar é sugado antes da arrancada, há um estrondo sônico com uma esfera verde-clara e um rastro de folhas no voo. |
| Escudo Natural | Folhas se juntam e sobem em espiral, depois uma **cúpula verde** e uma explosão de brotos. Enquanto o escudo dura, um anel de folhas orbita ao redor dela. |
| Canção | Notas musicais giram em espiral ao redor dela e, no canto, uma grande onda verde-clara de 20 blocos e uma explosão de notas. |
| Camuflagem | Um redemoinho de folhas e então uma explosão de folhas e fumaça quando ela some. Invisível, ainda deixa cair uma folha de vez em quando. |

**Bomba Floral:** deixou de ser um bloco de esmeralda. Agora é um **botão de flor** (modelo e
textura próprios, `floral_bomb.png`): uma cápsula verde inchada com sementes brilhando por
dentro, envolta em **quatro pétalas rosas** que **se abrem** durante o voo. Ela tem um pistilo
amarelo brilhante e um caule-pavio com folha, gira devagar e pulsa cada vez mais rápido. Deixa
um rastro de pétalas, pólen e brotos. Ao explodir, desabrocha numa **onda rosa** de 12 blocos
com uma tempestade de pétalas e pólen, além do crescimento de plantas que já existia.

## Monochromatic — Guardião Elementar da Iluminação

Refeito do zero na **0.56.0**, a partir da imagem de referência (`Recursos/monochromatic/referencia.png`): uma serpente de luz
de cerca de 57 blocos, com placas brancas e creme, a crista de todas as cores ao longo das costas, a coroa dourada de paredes
grossas (com pedras e pontas em degraus), duas mãos de garras negras, língua bifurcada e olhos totalmente amarelos, sem pupila.
São 224 caixas em 47 ossos (a coroa tem o seu, para poder quebrar), montadas no Blockbench pelo MCP. **O modelo é reto**: quem o entorta são as animações. Parado, ele
se ergue enrolado como uma naja, na pose da imagem; no chão rasteja de peito erguido e em voo se estica. Em qualquer uma delas, cada junta do corpo passa por onde o peito passou.

| Arquivo em `Recursos/monochromatic` | O que faz |
| --- | --- |
| `medidas.json`, `modelo.py`, `camera.py`, `pintura.py` | Medidas ajustadas à imagem, ossos e caixas, a câmera calibrada por ela e a pintura de todas as faces, inclusive as que a imagem não mostra |
| `animacoes.py` | As 21 animações, com o corpo dobrado gomo a gomo |
| `construir_modelo.py` | Monta tudo num projeto novo do Blockbench (MCP, porta 3000) e salva `monochromatic.bbmodel` |
| `exportar_modelo.py` | Leva o modelo ao jogo, com o brilho dos olhos e das pedras e a posição das mãos e das caixas de acerto em cada tique |

| `estatua.py` | Transforma o próprio modelo, na pose da imagem, na Estátua Sem Cor de um bloco |
| `espelho.py` | Desenha os espelhos de luz do Prisma Vivo |

### Invocação: a Estátua Sem Cor — versão 0.57.0

A estátua é ele mesmo em miniatura, talhado em pedra na pose da imagem de referência, com os olhos e as pedras da coroa em
califórnio, sobre uma base de pedra lisa (textura do Minecraft) cravejada de pepitas. Ocupa exatamente **1 bloco** e olha para quem a coloca.

| Receita | |
| --- | --- |
| Pepita de Califórnio · Pedra · Pepita de Califórnio | |
| Pedra · Pedra · Pedra | → 1 Estátua Sem Cor |
| Pepita de Califórnio · Pedra · Pepita de Califórnio | |

1. Pinte-a com os sete corantes, em qualquer ordem: **vermelho, laranja, amarelo, verde, azul-claro, azul e roxo**. Cada um colore
   as suas cristas e toca uma nota mais alta. Com a mão vazia, ela diz quais faltam.
2. No sétimo, a pedra racha por 3 s, com luz das sete cores saindo pelas rachaduras. Daí em diante não dá mais para quebrá-la.
3. A pedra se desfaz e ele está lá dentro, do tamanho e na pose da estátua: treme, cresce girando e grita (4,5 s, sem poder ser ferido).

A última cor só é aceita se não houver outro Monochromatic a até 160 blocos e se couber o peito dele ali (4 × 7 blocos livres).
O arco-íris e o Pedestal Prismático, com a opção `rainbow_chance`, saíram do mod.

Também dá para usar o ovo da aba criativa e os comandos:

```mcfunction
/give @s ucdm:monochromatic_spawn_egg
/summon ucdm:monochromatic ~ ~ ~
```

### Atributos e comportamento

| Atributo | Valor |
| --- | --- |
| Vida | 13.000 |
| Dano corpo a corpo | 1.100 |
| Armadura | 80 |
| Velocidade | 0,5 |
| Resistência à repulsão | 1 |
| Rastreamento | 128 blocos |
| Alcance corpo a corpo | 3 blocos além do peito |
| Escala visual | 3× |
| Caixa de colisão | 4 × 7 blocos no peito, mais 11 caixas de acerto da cabeça à ponta da cauda e uma na coroa, enquanto ela está acesa |

Monochromatic **rasteja no chão e voa quando precisa** (0.63.0), com o corpo voltado para o deslocamento, e
seleciona naturalmente **jogadores e monstros hostis**, incluindo outros chefes.
Animais não são alvos naturais, mas podem ser atingidos pelas áreas das habilidades.
Tem barra de vida, não despawna por distância ou no Pacífico e concede 4.000 de
experiência. Seu som de golpe é `minecraft:entity.wither.hurt`, com pitch 0,5.

É imune a fogo, explosões, poções, queda, cactos, às próprias habilidades e ao
dano causado por criaturas comuns. Abre passagens locais quando bloqueado por pelo menos
2 segundos, com limite de 40 blocos por vez, preservando bedrock, blocos
indestrutíveis e o solo abaixo do plano entre os pés dele e do alvo.

### Passivas

- **Regeneração Avançada:** 60 de vida por segundo, três vezes o valor de Gaia.
- **Regeneração Solar:** sob céu aberto durante o dia, sem chuva, cura **300 de
  vida por segundo** (5× a taxa avançada). A verificação de céu é feita acima do corpo.
  Um golpe que tire pelo menos **1% da vida dele** (130) apaga essa cura por **3 s**; a avançada continua.
- **Absorção de Feixes:** energia recebida cura pelo valor bruto do feixe, limitada
  à vida máxima. Inclui o laser de Gaia, os feixes dourados de Penasyd, feixes de guardiões vanilla e fontes na
  tag de tipos de dano `ucdm:energy_beams` (incluindo o sonic boom do Warden).
  Mods/datapacks podem estender essa tag para suas próprias fontes de feixe.
- **Supremacia:** as criaturas comuns e os chefes sem categoria nunca o selecionam como inimigo. Tentativas
  de atribuí-lo como alvo são canceladas no próprio evento de seleção, alvos e memórias de ataque são removidos
  antes e depois de cada tique e o dano dessas criaturas é bloqueado. As que sobrevivem aos ataques dele recebem
  **10 segundos de fuga forçada**, sem retaliação. **Demônios, Anciãos, Anomalias, Guardiões e Sentinelas não são
  afetados** (0.57.0): escolhem-no como alvo, ferem-no e não fogem. As habilidades dele, por sua vez, poupam os
  outros Guardiões Elementares, a menos que o ataquem.

### Golpes — versão 0.56.0

Cada golpe causa o dano corpo a corpo no instante em que a animação acerta, e não mais ao encostar:

| Golpe | Acerta em | Efeito |
| --- | --- | --- |
| Bote | 0,45 s | A cabeça dispara para a frente e morde o alvo. |
| Coroada | 0,5 s | Desce a coroa no chão à frente: quem estiver a até 3,5 blocos do impacto é atingido. |
| Rabada | 1,05 s | A cauda varre em volta: atinge e arremessa todos a até 13 blocos. Preferida quando há mais de um inimigo perto ou o alvo está atrás dele. |

Ele não gira mais no lugar de uma vez: vira aos poucos (7° por tique no chão, 9 a 12° no ar), e a cabeça acompanha a altura do alvo. Cada habilidade tem
animação própria, com o efeito no momento certo dela: enrola-se numa bola que estoura na Explosão Solar, estica-se em cada
investida da Velocidade da Luz, ergue o meteoro com as duas mãos.

### Habilidades e condições

As decisões são avaliadas a cada 0,5 segundo. Há 3 segundos iniciais de espera e
1 segundo de pausa global após a conjuração. As chances são por avaliação
elegível; recargas começam no início do ataque. Tabela da versão **0.57.0**.

| Prioridade / habilidade | Condição e chance | Recarga | Efeito |
| --- | --- | --- | --- |
| Coroa do Meio-Dia | Uma vez, com 25% da vida | — | Veja abaixo. |
| Graça do Líder | Uma vez, com 50% da vida | — | Veja abaixo. |
| Teletransporte Atemporal | Alvo a mais de 40 blocos ou inacessível; 35% | 9 s | Sucção em um buraco branco, azul e dourado por 0,5 s, reaparecendo perto do alvo. Ele só começa depois de achar um lugar livre (procura em volta do alvo, cada vez mais longe e mais alto), então a animação não termina mais no mesmo lugar. |
| Velocidade da Luz | Alvo a mais de 20 blocos ou usando elytra; 70% | 8 s | **Três investidas separadas.** Em cada uma, uma linha de luz mostra o caminho por 0,6 s e só então ele o percorre, em 0,4 s, atravessando o alvo e parando uns 10 blocos depois. **Quebra tudo o que está no caminho** (0.63.0), menos bedrock e blocos indestrutíveis; o chão por onde passa rente fica. Fere uma vez por investida quem estiver no caminho. |
| Mundo Monocromático | Abaixo de 80% da vida, jogador a até 60 blocos; 20% | 80 s | Veja abaixo. |
| Prisma Vivo | Alvo a até 48 blocos; 25% | 30 s | Veja abaixo. |
| Escudo Térmico | Céu aberto durante o dia por pelo menos 3 s; 20% | 20 s | Após 1 s, recebe contorno vermelho e imunidade total por 5 s, **devolvendo 25% do dano** a quem o golpeia. Meio segundo debaixo de um teto **quebra o escudo**. |
| Explosão Solar | Alvo a até 14 blocos; 30% | 15 s | Carrega por 2 s e expande uma aura dourada, causando 1.500 num raio de **12** (era 20), incendiando por 10 s e quebrando o terreno. **Quem está atrás de uma parede não é atingido.** |
| Meteoro Estelar | Alvo a até 128 blocos; 15% | 40 s | O chão é marcado **3 s antes** da queda, com um anel que se fecha até o centro. Meteoro de glowstone de 12 × 12 blocos, raio de **16** (era 32): **2.000 a até 4 blocos do centro, caindo até 500 na borda**, incêndio de 12 s e depósitos de luz. |
| Cegueira | Alvo a até 60 blocos; 20% | 15 s | Após 1 s, brilha por 5 s. Criaturas não imunes que olham diretamente para ele a até 60 blocos recebem cegueira por 3 s, renovada enquanto olham. Paredes e olhar para longe evitam o efeito. |
| Raio Cromático | Alvo a até 128 blocos; 50% | 9 s | Após 1 s, dispara pelos dois braços um largo feixe RGB por 4 s, de **100 por tique**. O raio **persegue com atraso**: mira onde os olhos do alvo estavam 0,75 s antes. Quem continua andando não é atingido. |

**Prisma Vivo.** Três espelhos de luz sólida surgem em volta do alvo, e o raio dele vai das mãos ao primeiro, de um ao outro e do
último para onde o alvo estava 0,75 s antes, nas sete cores, por 4 s. Fere **60 por tique**. Duas formas de escapar: quebrar os
espelhos (60 de vida cada; sem nenhum, o raio acaba) ou deixá-lo entre você e o último espelho: o raio **volta contra ele e o fere
uma única vez, em 650**, e o prisma se desfaz. Paredes seguram o raio, que não quebra blocos.

**Graça do Líder.** Ecos de luz de **Gaia, Pyrotitan, Electronite e Aerocolossus** aparecem um a um (a cada 1,25 s). Cada um marca o
chão onde o alvo está, dá um único golpe do original 1,3 s depois e some: a mordida de Gaia, o Martelo Sísmico, sete raios
da Descarga Brutal e uma passada das Asas de Aço. O dano é o da habilidade original no `ucdm-bosses.toml`.

**Mundo Monocromático.** A tela dos jogadores a até 96 blocos perde a cor; só ele continua colorido. Cada golpe nele devolve **uma cor**
a quem bateu (no máximo uma a cada 0,4 s), com uma nota mais alta e a cor voltando ao mundo. São **20 s** para devolver as sete. Quem não
consegue leva um clarão de **600** e 4 s de cegueira. O mostrador no topo da tela conta as cores e o tempo.

**Coroa do Meio-Dia.** O céu corre até o meio-dia e a coroa acende como um sol. A cada 0,6 s caem duas **lanças de luz** (350, raio de 2)
perto de cada jogador a até 64 blocos, com a sombra no chão 1,5 s antes; um teto protege. A coroa vira um alvo próprio: **800 de
dano** nela a quebram, o sol se apaga (o céu corre até a meia-noite), as lanças param e ele fica **5 s atordoado**. A coroa não volta.
Se já for dia, a hora não muda ao acender. Isso altera a hora do mundo para todos.

A origem visual dos raios é a ponta das garras do modelo e o fim é o que o servidor calculou.
O Raio Cromático quebra até 32 blocos por braço/pulso no caminho até a mira, para no primeiro
bloco depois dela e preserva bedrock e blocos indestrutíveis. Explosões e meteoros processam a
destruição em lotes de até 512 blocos por tique, com filas salvas em NBT; só um bloco em cada 24
solta partículas e som e os vizinhos só são avisados onde algo pode escorrer ou cair, porque fazer
isso com todos era o que travava o jogo. Um meteoro não aplica dano de
impacto duas vezes após salvar/carregar.

Os depósitos do meteoro usam **70% glowstone, 20% lanternas do mar, 5% tochas e
5% lamparinas**, em até 60 colunas distintas. A decoração ocorre após terminar
a quebra dos blocos, sem substituir bedrock. Esses efeitos de terreno são
explícitos e independentes de `mobGriefing`.

## Penasyd — Demônio da Areia Dourada

Refeito do zero na **0.53.0**, a partir da imagem de referência (`Recursos/penasyd/referencia.png`): um esqueleto de dragão de
quatro braços, cor de osso, com chifres, antebraços, mãos, pés e ponta da cauda em carvão, espinhos ao longo das costas e uma
clava espinhosa no fim da cauda. São 242 caixas em 57 ossos, montadas no Blockbench pelo MCP; as cores saíram da própria imagem,
reduzidas a poucos tons. Os olhos brilham no escuro (`penasyd_glow.png`). Na **0.53.1** as
folgas que a imagem escondia foram fechadas (chifres laterais, mandíbula, pescoço, quadril, dedos): toda peça encosta em outra.

| Arquivo em `Recursos/penasyd` | O que faz |
| --- | --- |
| `medidas.json`, `modelo.py`, `camera.py`, `pintura.py` | Medidas ajustadas à imagem, ossos e caixas, a câmera calibrada por ela e a leitura das cores |
| `animacoes.py` | As animações; braços e pernas são resolvidos por cinemática inversa, então os pés não escorregam |
| `construir_modelo.py` | Monta tudo num projeto novo do Blockbench (MCP, porta 3000) e salva `penasyd.bbmodel` |
| `gravar_animacoes.py` | Troca só as animações do `penasyd.bbmodel`, sem precisar do Blockbench aberto |
| `exportar_modelo.py` | Leva o modelo ao jogo, com a posição das quatro palmas, da boca e das caixas de acerto em cada tique |
| `gerar_textura_das_habilidades.py` | As moedas do Ouro de Tolo |

Nenhuma animação antiga foi aproveitada:

| Animação | Descrição |
| --- | --- |
| Parado | Respira, e o balanço corre do pescoço à ponta da cauda. |
| Andar / Correr | Tocados pela distância percorrida, não pelo relógio. Na corrida o tronco deita, as garras vão para trás e a cauda faz contrapeso; cada pé faz som ao bater. |
| Garras (esquerda e direita), Tesoura e Mordida | Só da cintura para cima: ele golpeia sem parar de correr. |
| Rabada | Gira o corpo e varre tudo em volta com a clava. |
| Tempestade de Areia | Junta a areia de um lado com as quatro mãos e a varre para a frente. |
| Lanças Douradas | Ergue as mãos para elas surgirem; depois, um braço por lança, cada uma agarrada antes do arremesso. |
| Feixes Dourados | Recolhe as mãos ao peito carregando por 1 s e as empurra para a frente, de palmas abertas. |
| Verme da Areia | Mergulha de garras juntas; a areia estufa e ele irrompe com um gancho duplo. |
| Teia da Ganância | Sobe as quatro mãos e as crava no chão, de onde a teia se espalha. |
| Ganância | Chama o ouro com as mãos e o engole, um bocado a cada meio segundo; se leva um golpe, engasga. |
| Mão Leve | Dá um bote com a mão direita e ergue o que roubou para admirar. |
| Lança do Rei | Gira a lança, firma as duas mãos nela e dá três estocadas. |
| Estátua de Ouro | Enche o peito, recua a cabeça e sopra. |
| Voz da Ganância | Abre os braços e chama com os dedos. |
| Funil de Areia, Ouro de Tolo e Chuva de Lanças | Empurra o chão com as mãos abertas; joga moedas para o alto; aponta para o céu e puxa para baixo. |
| Runas Acesas e Olho da Tempestade | Encolhe-se e abre o peito; gira as mãos sobre a cabeça e as ergue. |
| Descanso | Curva-se, ofegante, com as mãos nos joelhos. |
| Surgimento | No ritual, sobe do ouro de braços cruzados (2 s) e os abre com um rugido (mais 1 s). |
| Morte | Vacila, cai de joelhos e desaba para a frente sobre as mãos. |

### Forja Dourada — versão 0.34.0

Desde a 0.34.0, Penasyd só vem pela **Forja Dourada**. O antigo husk dourado (1% dos husks naturais, que abria a
pergunta ao morrer) saiu do mod; husks que ainda tenham a marca em mundos antigos a perdem, junto com o brilho.

1. Num **deserto**, monte um quadrado **3×3 de blocos de ouro**.
2. Acenda o **bloco do meio** com um **isqueiro** (clicando no topo dele). Fora do deserto a chama não pega e um
   aviso explica por quê.
3. O fogo se mantém sozinho sobre o ouro por **5 segundos**, com poeira dourada e chamas subindo do altar. Se o
   altar for desfeito ou o fogo for abafado por um bloco, nada acontece.
4. Quem acendeu recebe a pergunta **"Eu pareço brilhante?"**:
   - **Sim:** o ouro derrete numa **poça de Ouro Derretido** bem maior que o altar, com uns 9 blocos de diâmetro,
     funda onde o ouro estava e mais rasa nas bordas. Penasyd emerge do meio dela em 2 s e solta um rugido de 1 s, com título na tela
     (**"O OURO DERRETEU"**) e uma fala sobre como todo aquele ouro estava lindo sob a luz do sol. À noite a fala
     muda.
   - **Não**, ou fechar a tela: o fogo se apaga e o ouro fica.
5. Se já houver um Penasyd a até 128 blocos, ou se o altar não estiver mais inteiro, nada vem e o ouro fica.

**Ouro Derretido:** um líquido raso e brilhante, de 1 a 8 camadas, que não escorre. Ele **esfria aos poucos**, uma
camada a cada 3 a 6 segundos e as bordas rasas primeiro, até sumir (o centro leva menos de um minuto), soltando
fumaça e chiados. Quem entra fica lento e pega fogo; criaturas imunes a fogo, como Penasyd, só ficam lentas. Não
tem item nem drop. As texturas animadas são a lava do Minecraft (asset da Mojang) repintada de dourado por
`Recursos/penasyd_forja/texturas.py`.

A resposta é validada no servidor, só pode ser usada uma vez e expira em **5 minutos**. O movimento de emergência de
Penasyd é salvo em NBT.

As duas telas de confirmação usam **painel opaco, fundo escurecido sem o blur
padrão e texto centralizado com sombra e alto contraste**, para manter a pergunta
e os botões legíveis. O protocolo de rede atual é **25** (desde a 0.102.0); use o mesmo JAR no
cliente e no servidor.

Disponível pelo ovo na aba criativa e pelos comandos:

```mcfunction
/give @s ucdm:penasyd_spawn_egg
/summon ucdm:penasyd ~ ~ ~
```

### Atributos e comportamento

| Atributo | Valor |
| --- | --- |
| Vida | 1.000 |
| Dano corpo a corpo | 80 (120 no deserto) |
| Armadura | 8 |
| Velocidade | 0,45 |
| Resistência à repulsão | 1 |
| Rastreamento | 128 blocos |
| Alcance corpo a corpo | 3 blocos além do corpo |
| Escala visual | 1,1× (cerca de 5,7 blocos de altura) |
| Caixa de colisão | 2,2 × 5,7 blocos, no tronco |
| Partes do corpo | Cabeça, meio da cauda e clava têm caixas de acerto próprias, que seguem a animação |

**Golpes:** em sequência, garras esquerdas, garras direitas, tesoura, mordida e rabada, sorteados. O dano sai
no tique em que o golpe chega (0,35 s nas garras e na mordida, 0,4 s na tesoura, 0,7 s na rabada) e só se o alvo ainda estiver ao
alcance: dá para esquivar. A rabada para o chefe no lugar, atinge todos num raio de 5 blocos, inclusive atrás dele, e os joga
para fora.

Penasyd procura jogadores, monstros e animais com linha de visão, respeitando
a Supremacia de Monochromatic. O último agressor que o feriu fica revelado,
inclusive atrás de paredes. Usa navegação local e tickets temporários de
perseguição. Tem barra de vida, não despawna por distância ou no Pacífico e
concede 500 de experiência.

É imune a poções, queda, cactos e às próprias habilidades. Recebe dano de fogo
normalmente. O som de dano é `minecraft:entity.wither_skeleton.hurt`, com
**pitch 0,5**. Quando bloqueado por pelo menos 3 segundos, abre passagens locais,
removendo até 8 obstáculos a cada 0,5 segundo e preservando bedrock, blocos
indestrutíveis, inventários e o piso abaixo do plano entre ele e o alvo.

### Passivas

- **Regeneração lenta:** cura 2 de vida por segundo.
- **Ganância:** abaixo de 85% da vida, entra no sorteio: para por 3 s e dá cinco mordidas em ouro. Procura itens no chão, depois
  **inventários de jogadores** a até 12 blocos e blocos de ouro a até 8. Cada pepita cura 4; lingotes, 40; ferramentas e armaduras,
  80; maçã dourada, 120; encantada, 320; blocos, 360. Sem ouro, mas sobre areia, suga o pó dela: 16 por mordida. Nenhum golpe a
  interrompe. A tag `ucdm:absorbable_gold` é extensível por datapacks.
- **Deserto:** num bioma da tag `ucdm:deserts` (que inclui `minecraft:desert` e a tag opcional `c:is_desert`), tudo o que ele faz
  causa 50% mais dano.
- **Toque de Midas:** tudo o que ele mata, **jogadores inclusive**, vira uma pilha de lingotes de ouro no lugar dos drops:
  `4 + arredondamento para cima(vida máxima da vítima / 100)`, limitada a 64. Ele pode comer esse ouro.

### Habilidades e condições

Desde a **0.102.0** cada habilidade volta a ser sorteada, sem descanso, e as da 0.99.0 entram no sorteio. Os números atuais estão na
seção da versão 0.102.0; o jeito de escapar de cada uma, na da 0.99.0. Tudo se configura em `ucdm-bosses.toml`, seção `penasyd`.

Os feixes saem das quatro palmas, juntam-se num só e param em qualquer obstáculo.
Monochromatic absorve sua energia como cura.

Desde **0.0.25**, as Lanças Douradas **orbitam Penasyd** enquanto aguardam o
arremesso: giram num raio de 3,2 blocos (uma volta a cada ~1,4 s), em duas
alturas alternadas com leve oscilação, apontando no sentido do giro. Desde a
**0.53.0**, 0,3 s antes de cada arremesso a próxima lança salta da órbita para a
mão que vai lançá-la e parte dali, uma mão de cada vez.
Servidor e cliente calculam a órbita a partir do tempo do mundo, o que mantém o
movimento suave. Em voo, as partículas foram substituídas por um **rastro
dourado** desenhado no cliente: um brilho âmbar largo sob um núcleo dourado
claro, cobrindo as últimas 7 posições (~14 blocos) e afinando até sumir. Desde a
**0.54.0** a lança que vai ser arremessada fica presa na mão durante todo o movimento do braço.

Desde **0.0.20**, a Teia da Ganância tem o formato de uma teia orbicular real,
estendida sobre o chão: moldura externa irregular, 18 fios radiais com
espaçamento levemente irregular, um centro trançado ligeiramente erguido, uma
zona livre ao redor dele e uma única **espiral contínua** de captura, feita de
segmentos retos entre os raios. Moldura e raios são mais grossos e de ouro mais
escuro; a espiral é fina e clara. Desde a **0.99.0** ela tem raio 8, espalha-se
pelo chão acompanhando o terreno e só pega quem está de pé nela.

## Kakareko — Demônio dos Pesadelos Enigmáticos (versão 0.0.26)

Refeito do zero na **0.52.0**, a partir da imagem de referência (`Recursos/kakareko/referencia.png`): um centauro
cadavérico negro, de chifres, crina e cauda em farrapos, espinhos no lombo, costelas abertas sobre carne vermelha e um único
olho vermelho em cima da cabeça. São 101 caixas em 42 ossos, montadas no Blockbench pelo MCP; as cores foram lidas pixel a
pixel da própria imagem, reduzidas a poucos tons e clareadas na medida em que o jogo escurece cada face. O olho e a carne brilham no escuro (`kakareko_glow.png`).

| Arquivo em `Recursos/kakareko` | O que faz |
| --- | --- |
| `modelo.py`, `camera.py`, `pintura.py` | Ossos e caixas, a câmera calibrada pela imagem e a leitura das cores |
| `animacoes.py` | As animações; as pernas são resolvidas por cinemática inversa, então os cascos não escorregam |
| `construir_modelo.py` | Monta tudo num projeto novo do Blockbench (MCP, porta 3000) e salva `kakareko.bbmodel` |
| `exportar_modelo.py` | Leva o modelo ao jogo, com a posição do olho e das caixas de acerto em cada tick |

Nenhuma animação antiga foi aproveitada:

| Animação | Descrição |
| --- | --- |
| Parado | Respira, olha em volta, mexe os dedos e, de vez em quando, raspa o casco da frente no chão. |
| Andar / Galope | Tocados pela distância percorrida, não pelo relógio. O galope tem os quatro tempos e o instante no ar; cada casco faz som ao bater. |
| Espreita | A aproximação lenta do pesadelo após dormir: corpo baixo, pescoço esticado e garras abertas. |
| Garra (esquerda e direita) e Mordida | Só da cintura para cima: ele golpeia sem parar de correr. |
| Esmagar | Empina com as garras no alto e desaba no chão à frente. |
| Investida | Raspa o chão com o casco, galopa de cabeça baixa e freia; numa parede, cambaleia tonto. |
| Adaga | Puxa a adaga para trás, arremessa de um giro e a apanha na volta. |
| Hipnose, Queda, Olhos e Piche | Cada uma tem a sua pose: o pescoço balança como uma cobra, o braço aponta para baixo, os braços se abrem, as garras batem no chão. |
| Bote, Morte Falsa e Emboscada | Agacha e salta no escuro; tomba devagar e fica imóvel; ergue-se nas costas da presa. |
| Descanso e Pesadelo quebrado | Ofega com o tronco caído; recua sacudindo a cabeça. |
| Olhar do laser | Recolhe a cabeça carregando o olho por 1 s, leva o tranco do disparo e treme segurando o feixe. |
| Tempestade | Arranca um tornado do chão com cada garra e o arremessa. |
| Clonagem | Encolhe-se tremendo e se abre de uma vez; os clones nascem já nessa pose, iguais ao original. |
| Passo do Pesadelo | Encolhe-se tremendo e some; surge agachado ao lado do alvo, ergue-se de um salto e berra na cara dele. |
| Pesadelo Enigmático | A cabeça tomba aos estalos e as garras puxam o alvo. |
| Riso | Os ombros sacodem e a mandíbula bate junto com a risada. |
| Morte | Cambaleia, cai de joelhos, a garupa cede e o tronco tomba enquanto o olho se apaga. |

```mcfunction
/give @s ucdm:kakareko_spawn_egg
/give @s ucdm:nightmare_catcher
/summon ucdm:kakareko ~ ~ ~
```

### Atributos

| Atributo | Valor |
| --- | --- |
| Vida | 950 |
| Dano corpo a corpo | 75 |
| Armadura | 6 |
| Velocidade | 0,47 |
| Resistência à repulsão | 1 |
| Rastreamento | 128 blocos |
| Alcance corpo a corpo | 3 blocos além do corpo |
| Escala visual | 1,6× (cerca de 6,4 blocos até a ponta dos chifres) |
| Caixa de colisão | 2,4 × 6 blocos, na metade de pé |
| Partes do corpo | Cabeça e garupa têm caixas de acerto próprias, que seguem a animação |

**Golpes:** garra esquerda, garra direita, mordida e esmagar, sorteados. O dano sai no tique
em que o golpe chega (0,35 s nas garras e na mordida, 0,8 s no esmagar) e só se o alvo ainda estiver ao alcance: dá para
esquivar. O esmagar para o chefe no lugar, atinge todos num raio de 3,5 blocos à frente e os joga para cima.

Imune a efeitos de poção, queda, cactos e ao dano das próprias habilidades
(incluindo o dos clones e tornados). Quando fica bloqueado por pelo menos 3 s,
quebra até 8 blocos a cada 0,5 s para alcançar o alvo, preservando bedrock,
blocos indestrutíveis, blocos com inventário e o piso abaixo do plano entre ele e
o alvo (as mesmas regras de Penasyd). Tem barra de vida vermelha, não despawna e
concede 450 de experiência.

**Sons:** a risada ambiente (`ucdm:kakareko_laugh`, três variações de 4–6 s) e o
gemido de dano (`ucdm:kakareko_hurt`, três variações de 3 s) foram gerados a partir
da risada da bruxa e do grito do ghast vanilla: desacelerados (risada a 0,5× com
uma camada a 0,36×; ghast a 0,33×), com leve saturação, filtro passa-baixa e
reverberação. O gemido toca no máximo uma vez a cada 1,5 s.

### Passivas

- **Regeneração Contínua:** 2 de vida por segundo.
- **Imunidade às próprias habilidades.**
- **Combustível de Pesadelo:** ao matar um alvo, recupera **8% da vida máxima** (50% antes da 0.61.0; só jogadores
  da 0.98.0 à 0.101.0). Mortes causadas por clones alimentam o Kakareko original.
- **Loucura:** ver a seção da versão 0.98.0.

### Habilidades

Desde a **0.102.0** cada habilidade volta a ser sorteada, sem descanso, e as da 0.98.0 entram no sorteio. Os números atuais estão na
seção da versão 0.102.0; o jeito de escapar de cada uma, na da 0.98.0. Tudo se configura em `ucdm-bosses.toml`, seção `kakareko`.

### A dimensão do pesadelo

`ucdm:nightmare` é uma dimensão vazia, sem luz do céu, sempre à noite e com luz
ambiente baixa. Cada pesadelo constrói (ou reconstrói) uma caverna fechada de
raio 22 e 14 blocos de altura, com piso, paredes, teto e seis pilares feitos de
**basalto, blocos de carvão e obsidiana**. Camas e âncoras não funcionam lá. A
posição de retorno fica salva no próprio alvo; se o Kakareko responsável
deixar de existir, qualquer jogador que tenha ficado na dimensão volta em até 2 s.

### Pesadelo após dormir e Apanhador de Pesadelos

Desde a **0.33.0** o pesadelo nunca vem por acaso (antes havia 5% de chance a cada noite dormida). Quem dorme
até o amanhecer com uma **Pelúcia de Kakareko** a até 4 blocos da cama (2 para cima ou para baixo) **e** um
**Apanhador de Pesadelos** no inventário é sempre levado, ao acordar, à dimensão do
pesadelo, onde o Kakareko aparece a 18 blocos. Nos primeiros **8 s** ele apenas
se aproxima devagar, sem atacar; depois luta de verdade (com o bônus de 5× da
dimensão). O pesadelo dura **45 s**:

- **Clique com o botão direito no Kakareko segurando o Apanhador de Pesadelos:**
  o apanhador é consumido, o jogador acorda na cama e o **Kakareko real** surge a
  cerca de 10 blocos, já mirando nele.
- **Morrer no pesadelo:** o chefe não vem para o mundo real.
- **Sobreviver aos 45 s sem usar o apanhador:** o jogador acorda e o Kakareko some.

Receita do **Apanhador de Pesadelos** (`ucdm:nightmare_catcher`), com textura
própria de 16×16 (`Recursos/nightmare_catcher.png`):

```text
G G G
G L G
G G G
```

- G: graveto.
- L: linha.

Os GameTests cobrem atributos, tamanho, imunidades e posição do olho; clones
(4–7, somem ao primeiro dano e junto com o original); Combustível de Pesadelo;
tornado (100 de dano uma vez e arremesso para cima); Passo do Pesadelo (some, surge
perto do alvo e não mexe em nenhum bloco); e a arena e o
retorno à posição salva. O servidor de GameTest não carrega dimensões de
datapack, então a viagem para `ucdm:nightmare` e o pesadelo após dormir precisam
ser conferidos no jogo.

## Vankyu — Demônio do Fogo Frio (versão 0.0.27)

Modelo e textura vêm de `Recursos/Vankyu.bbmodel` (cópia do original; textura
extraída para `Recursos/Vankyu.png`). O modelo Java (`VankyuModel`) foi convertido
do `.bbmodel`, preservando os ossos aninhados e as rotações nos três eixos. As
linhas ciano da textura brilham no escuro (`vankyu_glow.png`). Animações feitas
à mão para `head`, `body`, `arm1`, `arm2`, `leg1` e `leg2`:

| Animação | Descrição |
| --- | --- |
| Sentinela | Parado no posto, cabeça baixa, garras à frente, respiração lenta. |
| Combate | Garras abertas, cabeça erguida, balanço inquieto. |
| Caminhada | Passadas pesadas, braços longos balançando, torso girando. |
| Corrida | Torso inclinado para a frente, pernas e garras em ritmo forte. |
| Ataque | O braço direito sobe acima da cabeça e desce com o torso girando. |
| Corte com a lâmina | Varredura horizontal do braço direito com o corpo acompanhando. |
| Conjuração | Braços erguidos e abertos, cabeça para trás, tremendo. |
| Agarrão | O braço esquerdo avança, ergue a vítima diante do peito e aperta. |

```mcfunction
/give @s ucdm:vankyu_spawn_egg
/summon ucdm:vankyu ~ ~ ~
```

### Atributos e comportamento

| Atributo | Valor |
| --- | --- |
| Vida | 1.350 |
| Dano corpo a corpo | 95 |
| Armadura | 12 |
| Velocidade | 0,4 |
| Resistência à repulsão | 1 |
| Rastreamento | 128 blocos |
| Alcance corpo a corpo | 3 blocos além do corpo |
| Escala visual | Original do modelo (~7 blocos de altura) |
| Caixa de colisão | 3,0 × 6,6 blocos |

**Sentinela:** Vankyu nunca escolhe um alvo sozinho, nem jogadores nem mobs.
Fica parado na posição em que surgiu, em pose de sentinela, e só luta contra quem
o ferir. Quando o alvo morre ou é perdido, volta ao posto e retoma a pose.

Imune a fogo, congelamento, explosões, poções, queda, cactos e às próprias
habilidades. Quebra blocos para alcançar o alvo com as mesmas regras dos outros
chefes (espera 3 s bloqueado; preserva bedrock, blocos indestrutíveis e blocos
com inventário).

**Sons:** gemido de dano (`ucdm:vankyu_hurt`) a partir do golpe do golem de ferro
e respiração ambiente (`ucdm:vankyu_ambient`) a partir da respiração do blaze,
ambos desacelerados a 0,45× com filtro passa-baixa e reverberação. O gemido toca
no máximo uma vez por segundo.

### Passivas

- **Regeneração Contínua:** 2 de vida por segundo.
- **Imunidade às próprias habilidades.**
- **Benção da Temperatura:** em frio extremo (bioma com temperatura base ≤ 0,
  como planícies nevadas, picos congelados e taigas nevadas) ou calor extremo
  (temperatura ≥ 1,5, como deserto, savana e badlands, ou qualquer dimensão
  ultraquente como o Nether), regenera **2× mais rápido** e todas as habilidades
  causam **o dobro do dano**.
- **Absorção de Temperatura:** dano de fogo, lava, magma ou congelamento **cura**
  o dobro do valor em vez de ferir. Tocar fogo, lava, magma, fogueira, gelo, neve
  ou neve fofa cura 10 de vida por segundo.
- **Passos Congelantes (0.0.30):** ao andar sobre a água, as fontes de água da
  superfície num raio de ~4 blocos (metade da largura do corpo + 2,5) viram **gelo
  fosco**, como as botas com Passos Gelados, e derretem sozinhas em 3–6 s. Se
  estiver dentro da água com a superfície ao alcance do corpo, ele sobe para cima
  do gelo e continua andando. Como o gelo conta para a Absorção de Temperatura,
  andar sobre ele também o cura. Pode ser desligado com `frost_walk` em
  `ucdm-bosses.toml`.

### Habilidades

Decisões a cada 0,5 s depois de provocado, com 1,25 s de pausa global.

| Prioridade / habilidade | Condição e chance | Recarga | Efeito |
| --- | --- | --- | --- |
| 1. Reconhecimento de Fraqueza | Alvo de até 3 blocos de altura e 2,5 de largura, ao alcance; 35% | 8 s | Agarra o alvo com a mão esquerda e o ergue por ~1,4 s, congelando e queimando. Esmaga causando **60 de dano** e, se sobreviver, solta-o no chão à sua frente. |
| 2. Lendária Lâmina Criogênica | Sem a lâmina; 30% | 25 s | Empunha por **12 s** uma espada de lâmina azul-gelo e cabo de carvão na mão direita. Os golpes viram cortes de **100 de dano base × 2,5** que incendeiam por 8 s. Com a lâmina, abre caminho imediatamente: corta até 40 blocos à sua frente a cada 0,75 s quando o caminho até o alvo está bloqueado. |
| 3. Nevasca Mística | Alvo a até 10 blocos; 30% | 15 s | Por **8 s**, uma nevasca de partículas azuis, ciano e pretas, flocos e chamas de alma acompanha Vankyu num raio de **8 blocos**. A cada segundo, causa **85 de dano**, incendeia, congela e aplica Lentidão III por 3 s. |
| 4. Aura Anti-Vontade | Há mobs mais fracos que ele a até 32 blocos; 20% | 20 s | Todo mob, animal ou chefe com **menos vida que a vida atual de Vankyu** foge correndo dele por 10 s e deixa de atacá-lo. Jogadores não são afetados. |
| 5. Ninja Congelado (0.0.29) | Alvo entre 10 e 48 blocos; 35% | 10 s | Manifesta **3 a 5** grandes estrelas ninja giratórias de gelo e carvão após 0,5 s, que orbitam Vankyu num raio de 4,2 blocos; começa a arremessá-las em 1,25 s, uma a cada 0,4 s, como as lanças de Penasyd. Cada estrela causa **75 de dano** no contato, aplica **Lentidão III** por 5 s e incendeia por 5 s, e se estilhaça ao acertar algo. |
| 6. Pista de Patinação | Alvo a mais de 6 blocos; 25% | 30 s | Congela o chão num raio de **16 blocos** (desde 0.0.28; antes 10) com gelo compactado e gelo azul por **20 s** (depois o terreno original volta). Sobre esse gelo, Vankyu corre **4× mais rápido** atrás do alvo sem deslizar e golpeia ao alcançá-lo. |
| 1b. Golpe Glacial (0.0.56) | Alvo a até 9,5 blocos, logo depois do agarrão; 30% | 18 s | Ergue a Lâmina Criogênica com as duas mãos acima da cabeça (inclina para trás, sobe na ponta dos pés, treme no alto) e a crava no chão a 4,5 blocos à frente em 1,15 s: **150 de dano** a tudo num raio de **7 blocos**, arremessando para cima, congelando e aplicando Lentidão IV por 5 s. Cerca de 60% do chão atingido vira gelo, gelo compactado e neve, que derrete de volta sozinho após **30 s**. |

**A lâmina:** modelo próprio (`CryogenicBladeModel`) com cabo, pomo, guarda com
pontas, lâmina e ponta, e textura 64×64 (`Recursos/cryogenic_blade.png`): cabo e
guarda de carvão com detalhes ciano, lâmina em degradê de azul-gelo com bordas
claras e cristais de gelo. É desenhada com iluminação total, presa à palma direita
do modelo e acompanhando todas as animações do braço.

**A estrela ninja:** modelo próprio (`FrozenShurikenModel`), com miolo de carvão,
uma gema de gelo no centro e quatro lâminas de gelo que afinam e se deslocam para o
lado em direção à ponta, formando um cata-vento de ~2,25 blocos. A textura 64×32
(`Recursos/frozen_shuriken.png`) tem o miolo com um anel de gelo e as lâminas num
degradê de azul, mais claras na ponta, com fio cortante claro. A estrela gira deitada
(mais rápido em voo), é desenhada com iluminação total e deixa um rastro de gelo,
como o rastro dourado das lanças.

Os danos ficam em `ucdm-bosses.toml`, seção `vankyu` (`cryo_blade`,
`mystic_blizzard`, `weakness_crush`, `frozen_ninja`, `glacial_slam`).

Na versão **0.0.28**, o Reconhecimento de Fraqueza foi corrigido: Vankyu girava
sem parar porque se virava a cada tick para a vítima, que estava presa a um ponto
lateral que girava junto com ele. Agora a direção fica travada no momento do
agarrão, e a vítima é posicionada na palma esquerda calculada a partir do modelo
(pivô do braço, centro da palma e rotação na ordem Z, Y, X, como o jogo faz)
usando os mesmos quadros-chave da animação, compartilhados entre servidor e
cliente. Durante o aperto, o braço fica parado na altura do peito.

### Caverna de gelo, Magma Frio e Totem do Fogo Frio — versão 0.0.31

Vankyu agora também surge naturalmente numa **caverna de gelo**: uma câmara
subterrânea enorme e aberta (desde **0.0.33**: elipsoide irregular de raio
horizontal 26–30 blocos, ~45 blocos de piso livre e 20–23 de altura no centro;
antes eram ~13–15 de raio) com paredes de gelo, gelo compactado, gelo azul, blocos de
neve, blocos de carvão, basalto e **Magma Frio**. O piso é plano, com manchas de
Magma Frio, há estalactites de gelo no teto e três colunas de basalto. Vankyu fica
**imóvel no centro**, em pose de sentinela, até ser provocado.

A caverna é uma *feature* de geração (`ucdm:ice_cave`) adicionada pelo
modificador de bioma `data/ucdm/neoforge/biome_modifier/ice_cave.json` aos biomas
da tag `ucdm:ice_cave_biomes` (planícies e taigas nevadas, picos de gelo,
encostas e picos congelados, bosque, rio, praia e oceanos congelados, além das
tags opcionais `c:is_snowy` e `c:is_icy`), entre y −40 e 0. A tag e o arquivo
de posicionamento (`worldgen/placed_feature/ice_cave.json`) podem ser alterados
por datapack.

Desde **0.0.32**, o espaçamento segue o modelo das estruturas vanilla: o mundo é
dividido em regiões de **40 × 40 chunks** (640 blocos) e só um chunk por região,
sorteado a partir da seed, pode receber a caverna — e apenas se for um bioma frio.
O sorteio evita os últimos 16 chunks de cada região, então duas cavernas ficam
sempre a pelo menos **16 chunks (256 blocos)** uma da outra, em média ~40 chunks.
Antes, um filtro de raridade independente por chunk deixava cavernas surgirem
lado a lado. Os valores ficam em `IceCaveFeature.REGION` e `SEPARATION`.

Para caber uma caverna desse tamanho, a geração passou a ser feita por partes: uma
*feature* só pode escrever nos 3 × 3 chunks em volta do chunk sendo gerado, o que
limitava o raio a ~15 blocos. Agora cada caverna é totalmente definida pela seed
(centro, raios, formato, estalactites e colunas) e cada chunk atravessado esculpe
apenas a sua parte; a escolha de cada bloco usa um hash da posição, então as partes
se encaixam sem emendas. Por isso a feature roda em todos os biomas do Overworld
(`#minecraft:is_overworld`) e a checagem de bioma frio (`ucdm:ice_cave_biomes`) é
feita na superfície acima do centro da caverna, evitando cavernas cortadas na
divisa entre biomas. O centro fica entre y −30 e −12. Há quatro colunas de basalto
3 × 3, e as estalactites nunca descem a menos de 9 blocos do piso.

Na versão **0.0.34** foi corrigido um crash do servidor ao gerar chunks perto de
uma caverna ("Requested chunk unavailable during world generation"): a checagem de
bioma frio consultava o bioma no centro da caverna através da região de geração,
que só permite ler os chunks vizinhos ao que está sendo gerado. Agora o bioma é
calculado diretamente pela fonte de biomas do mundo, sem acessar chunks; a geração
só lê e escreve blocos dentro do próprio chunk.
Só aparece em chunks gerados a partir desta versão.

**Magma Frio** (`ucdm:cold_magma`): igual ao bloco de magma (brilho, colunas de
bolhas na água, quebra com picareta), mas azul, com textura animada própria.
Pisar nele causa **4 de dano de congelamento** (o quádruplo do magma comum) e
**Lentidão III** por 3 s. **Agachado, o dano cai para 1**; a lentidão continua.
Como é dano de congelamento, cura Vankyu pela Absorção de Temperatura.

**Drops:** Vankyu deixa o **Totem do Fogo Frio** (`ucdm:cold_fire_totem`) e
Kakareko passa a deixar o **Olho de Kakareko** (`ucdm:kakareko_eye`), ambos com
nome em vermelho e texturas próprias. Clones e o Kakareko do sonho não deixam
nada. Se Kakareko morrer **dentro do pesadelo**, o olho vai direto para o
inventário do jogador que o matou (ou do jogador levado ao pesadelo); com o
inventário cheio, o item fica esperando no ponto para onde o jogador volta. O
Toque de Midas de Penasyd preserva os dois troféus.

**Animações — versão 0.0.42:**

- **Pose de sentinela:** enquanto não é provocado e está parado, Vankyu monta
  guarda como um cavaleiro. A **Lâmina Criogênica** fica fincada de ponta no chão à
  sua frente, com as duas mãos apoiadas lado a lado no cabo. Os ângulos dos braços
  foram calculados para que cada palma caia exatamente sobre o cabo. Só a cabeça
  baixa e o peito se movem, com respirações lentas. Ao assumir a pose, a espada sobe
  do chão em 1 s; quando ele é provocado ou começa a andar, ela afunda de volta.
- **Transições suaves:** as poses de sentinela, combate e canalização agora se
  misturam gradualmente, em vez de trocar de uma vez.
- **Mais lentas e precisas:** caminhada (1,6 s por ciclo), corrida (0,8 s),
  postura de combate (3,2 s) e canalização (3 s) ficaram mais lentas e com menos
  tremor. O golpe de garra (1,3 s) e o corte da lâmina (1,2 s) ganharam preparação
  com aceleração gradual, uma breve pausa no alto e uma recuperação longa. O
  impacto continua no mesmo instante do dano (0,5 s e 0,45 s). A animação do
  Reconhecimento de Fraqueza não mudou, porque a posição da vítima na mão depende
  dela.

## Mothok — Ancião da Hostilidade (versão 0.0.35)

Modelo e textura vêm de `Recursos/Mothok.bbmodel` (textura extraída para
`Recursos/Mothok.png`). O modelo Java (`MothokModel`) foi convertido do `.bbmodel`;
as animações **parado**, **caminhada** e **ataque** foram convertidas das que já
estavam no arquivo, e três foram feitas à mão:

| Animação | Descrição |
| --- | --- |
| Dormindo | Corpo deitado no chão, patas dianteiras esticadas para a frente e traseiras para trás, cabeça apoiada; respiração lenta. |
| Corrida agressiva | Galope com as patas da frente e de trás alternadas, corpo balançando e cabeça baixa mirando a presa. Usada sempre que ele está caçando. |
| Rugido (habilidades) | Empina com as patas da frente no ar e a cabeça para cima, tremendo. |

Escala **2×** (caixa de colisão 4,5 × 5 blocos). Categoria **Anciãos**.

**Modelo novo — versão 0.0.38.** O modelo, a textura e as animações foram
substituídos pelo novo `Mothok.bbmodel` (cabeça com mandíbula inferior articulada,
cauda em segmentos, patas novas). As animações **parado**, **caminhada**, **corrida**
(usada ao caçar) e **ataque** vêm do arquivo; **dormindo** e **rugido** foram
adaptadas ao novo esqueleto (o rugido agora escancara a mandíbula, e a cabeça e as
patas da frente acompanham o tronco ao empinar). Duas melhorias foram feitas no
próprio `.bbmodel`, salvo em `Recursos/Mothok.bbmodel` (o modelo anterior ficou em
`Recursos/Mothok_v1.bbmodel`):

- **Dentes em relevo**, feitos como as unhas (planos com a silhueta desenhada em
  áreas livres da textura). As duas metades da mandíbula inferior se cruzam sob a
  superior, então dentes presos à mandíbula de cima ficariam escondidos; por isso
  as fileiras sobem da mandíbula inferior e ficam à frente da superior, como num
  crocodilo: uma em cada face externa (vistas de lado) e uma na frente de cada
  metade (vistas de frente). Elas se movem junto com a mandíbula.
- **Pele escamosa:** escamas arredondadas (5 × 4 px, fileiras alternadas, com
  sombra na borda de baixo, brilho em cima e leve variação de tom) aplicadas só aos
  tons claros da pele. As linhas escuras dos padrões, as marcas vermelhas, os olhos,
  os dentes pintados e as unhas ficaram intactos.

O jato do Vale do Sangue sai agora da ponta do focinho novo, mais comprido.

**Ajustes — versão 0.0.39:**

- As fileiras laterais de dentes terminam 6 px antes do fundo da mandíbula: atrás
  da articulação elas subiam e atravessavam a bochecha quando a boca abria.
- **Cauda acima do chão:** várias animações do `.bbmodel` levavam a cauda para
  baixo dos pés (até ~16 px no ataque). A cada quadro, depois de animar, o modelo
  verifica os cantos mais baixos da cauda e a ergue só o necessário para que
  nenhum fique abaixo do chão.
- **Rugido com rajada:** uma partícula `minecraft:gust` sai da boca ao rugir, no
  início de cada habilidade e a cada 0,75 s enquanto ele a conjura.
- **Salto Feroz mais vivo:** agacha antes de pular (corpo inclinado, patas
  traseiras encolhidas, boca entreaberta); no ar, estica as patas da frente,
  joga as de trás para trás, abre a boca e balança a cauda, com o corpo inteiro
  inclinando conforme o arco (focinho para cima subindo, para baixo descendo). O
  chão explode na decolagem, ele deixa um rastro de nuvem, faíscas e rajadas,
  assobia ao começar a cair, e a aterrissagem espalha um anel de detritos pelo raio
  de 6 blocos. A cabeça e as patas acompanham o tronco nessas poses.

**Ajustes — versão 0.0.40:**

- A correção que mantém a cauda acima do chão passou a calcular o menor ângulo
  necessário por bisseção, de forma contínua; antes ela subia em degraus de 4° e a
  cauda tremia entre dois ângulos ao tocar o chão.
- **Sono:** enquanto dorme, letras "Z" (partícula própria `ucdm:sleep_z`, com
  textura 8 × 8) sobem da cabeça a cada 1,25 s, balançando, crescendo e sumindo; e
  ele **ronca** a cada 4 s, no ritmo da respiração da animação. O ronco
  (`ucdm:mothok_snore`, três variações) foi sintetizado para o mod: uma inspiração
  grave com o palato vibrando e uma expiração soprada.

```mcfunction
/give @s ucdm:mothok_spawn_egg
/summon ucdm:mothok ~ ~ ~
```

### Atributos e comportamento

| Atributo | Valor |
| --- | --- |
| Vida | 2.000 |
| Dano corpo a corpo | 200 |
| Armadura | 20 |
| Velocidade | 0,37 |
| Resistência à repulsão | 1 |
| Rastreamento | 128 blocos |
| Alcance corpo a corpo | 3 blocos além do corpo |

Imune a poções, queda, cactos e às próprias habilidades. Quebra blocos para
alcançar o alvo (exceto bedrock, blocos indestrutíveis e blocos com inventário).
Gemido de dano a partir do ravager e som ambiente a partir do zoglin, ambos
desacelerados a 0,45× com filtro e reverberação (o gemido toca no máximo a cada
1,5 s; dormindo, não faz som ambiente).

**Sono:** na caverna ele é encontrado **dormindo no centro**. Dormindo, não se
move, não escolhe alvos e não usa habilidades. Ao receber dano, acorda com um
rugido e caça quem o feriu (e, depois, qualquer alvo válido, como os outros
chefes). Sem alvo, volta ao covil e, após **30 s**, deita e dorme de novo. Pelo
ovo, ele surge acordado.

### Passivas

- **Regeneração Contínua:** 4 de vida por segundo (o dobro dos Demônios do Pentágono).
- **Imunidade às próprias habilidades.**
- **Adaptação:** a cada 3 golpes de uma mesma família de dano (desarmado,
  armado, projétil, explosão ou o tipo do dano, como fogo e magia) dentro de uma
  janela de **30 s**, adapta-se mais um nível, até **3**. Cada nível reduz em **34%**
  o dano daquela família (multiplicativo: 66%, 43,6% e 28,7% do dano original).
- **Roubo de Vida:** 20% de todo dano causado por ele ou por suas habilidades vira cura.
- **Berserk:** abaixo de 40% da vida, causa **o dobro do dano**, básico e de habilidades.
- **Cheiro de Carniça:** se matar **5 criaturas em até 5 s**, entra em fúria por
  20 s: fica 60% mais rápido e quebra uma área bem maior de blocos (até 40 por vez,
  sem esperar os 3 s de bloqueio).

### Habilidades

| Prioridade / habilidade | Condição e chance | Recarga | Efeito |
| --- | --- | --- | --- |
| 1. Salto Feroz | Alvo entre 10 e 48 blocos; 30% | 12 s | Salta em arco até o alvo; ao aterrissar, causa **300 de dano** num raio de 6 blocos e nivela o terreno, removendo os blocos acima do chão nesse raio. |
| 2. Espetada Territorial | Alvo a até 30 blocos; 35% | 8 s | Três linhas de espinhos de pedra brotam do chão em leque (±18°) na direção do alvo, avançando ~24 blocos. Cada vítima recebe **150 de dano** uma vez por uso e é jogada para cima. |
| 3. Arremesso de Espinhos | Alvo entre 8 e 48 blocos; 35% | 10 s | Manifesta **7 a 13** espetos que orbitam a parte de cima do corpo e são disparados um a cada 0,15 s, como as lanças de Penasyd. Cada um causa **50 de dano**. |
| 4. Vale do Sangue | Alvo a até 20 blocos; 35% | 9 s | Cospe da mandíbula um jato de sangue por 2 s, causando **20 de dano por tick** e ignorando quadros de invulnerabilidade. |

Os danos ficam em `ucdm-bosses.toml`, seção `mothok`; cada passiva pode ser
desligada lá (`adaptation`, `life_steal`, `berserk`, `carrion_scent`).

**Drop:** **Coração do Mothok** (`ucdm:mothok_heart`), com nome em vermelho.

### Blocos de Mothok

| Bloco | Receitas |
| --- | --- |
| Pedra de Mothok | Obtida na caverna; também ao fundir Areia de Mothok. |
| Laje, Escada e Muro de Pedra de Mothok | Bancada (3 → 6 lajes, 6 → 4 escadas, 6 → 6 muros) ou cortador de pedras. |
| Tijolos de Mothok | 4 de Pedra de Mothok em 2 × 2 → 4, ou cortador de pedras. |
| Laje, Escada e Muro de Tijolos de Mothok | Bancada ou cortador de pedras (a partir de tijolos ou de pedra). |
| Tijolos de Mothok Talhados | 2 lajes de tijolos empilhadas, ou cortador de pedras. |
| Areia de Mothok | Obtida na caverna; cai como areia. |

Texturas fornecidas em `Recursos/` (`mothok_bricks`, `mothok_stone`, `mothok_sand`,
`chiseled_mothok_bricks`, `mothok_heart`). Pedra e tijolos quebram com picareta;
a areia, com pá. Lajes, escadas e muros estão nas tags vanilla correspondentes.

### Caverna antiga

Uma câmara subterrânea enorme e aberta, um pouco maior que a de Vankyu (raio
horizontal 32–36 blocos, altura de 20+ blocos no centro), feita **apenas de
blocos de Mothok**: desde a 0.0.56 o **chão é só de Areia de Mothok**, as **paredes e o
teto só de Pedra de Mothok**, e os blocos refinados (tijolos, lajes, escadas, muros e
talhados) aparecem **apenas nas ruínas** e nas quatro colunas de tijolos. Pelo chão há **6 a 8 ruínas**:
salas sem teto com paredes desmoronadas, círculos de colunas, muros quebrados e
altares escalonados. As ruínas têm **baús com loot** (`chests/mothok_ruins`: ferro,
ouro, esmeraldas e diamantes). Mothok dorme no centro, numa área livre de 14 blocos.

Gerada por partes, como a caverna de gelo: regiões de 48 × 48 chunks com uma
caverna cada, a pelo menos 16 chunks uma da outra, em qualquer bioma do Overworld,
com o centro entre y −34 e −16. Nunca surge a menos de 140 blocos de uma caverna
de gelo. Só aparece em chunks novos.

## Lushfiend — Ancião da Exuberância (versão 0.0.36)

> Modelo, invocação e habilidades mudaram na 0.65.0: veja [Lushfiend refeito](#lushfiend-refeito--versão-0650). O texto abaixo descreve a versão original.

Modelo e textura vêm de `Recursos/Lushfiend.bbmodel` (textura extraída para
`Recursos/Lushfiend.png`). As animações **parado**, **caminhada** e **ataque** foram
convertidas das que estavam no arquivo; feitas à mão:

| Animação | Descrição |
| --- | --- |
| Corrida agressiva | Passadas longas, braços bombeando e torso inclinado para a frente; usada sempre que está caçando. |
| Segurar rochas | Os dois braços erguidos acima da cabeça, o corpo firme sob o peso, enquanto as rochas pairam. |
| Arremesso | Braços jogados para trás e lançados à frente, com o torso acompanhando a rocha. |
| Conjuração | Braços abertos e erguidos, cabeça para trás (mãos, cipós, chamado). |

No `.bbmodel`, cabeça e braços não são filhos do corpo; as animações do próprio
arquivo compensam isso movendo-os junto. Desde **0.0.37**, durante as animações
feitas à mão (conjuração, segurar, arremesso e corrida) a cabeça e os braços
acompanham o tronco: giram em torno do quadril com ele e herdam sua inclinação,
em vez de ficarem soltos no ar quando o corpo se inclina.

Escala **2×** (caixa de colisão 1,8 × 3,6 blocos). Categoria **Anciãos**.

```mcfunction
/give @s ucdm:lushfiend_spawn_egg
/summon ucdm:lushfiend ~ ~ ~
```

### Como ele surge

Cada axolote morto por um jogador é contado no próprio jogador. Depois de **10**
(configurável em `lushfiend.summoning.axolotl_kills`), assim que esse jogador
estiver numa **caverna verdejante**, Lushfiend **emerge do chão** a 7–12 blocos dele
ao longo de 3 s (imune enquanto sobe), com o título **“DEZ CORAÇÕES PARARAM”**, a
frase *“e algo enorme acordou debaixo do musgo...”*, a fala *“Você afogou meus
filhos em sangue. Agora as raízes vão beber o seu.”* e um coro de sons graves
distorcidos (surgimento do Warden, grito do sculk, maldição do guardião ancião,
som de caverna e o próprio ronco dele). A contagem zera ao surgir; se já houver um
Lushfiend a até 128 blocos, ele espera.

### Atributos

| Atributo | Valor |
| --- | --- |
| Vida | 2.200 |
| Dano corpo a corpo | 240 |
| Armadura | 24 |
| Velocidade | 0,3 |
| Resistência à repulsão | 1 |
| Rastreamento | 128 blocos |
| Alcance corpo a corpo | 3 blocos além do corpo |

Imune a poções, queda, cactos e às próprias habilidades. Som de dano a partir do
zoglin e ambiente a partir do ravager, desacelerados a 0,45×; os cipós usam um
**estalo de chicote** sintetizado para o mod (sem áudio do jogo).

### Passivas

- **Regeneração Contínua:** 4 de vida por segundo.
- **Absorção Solar:** de dia, sob o céu aberto e sem chuva, regenera **4× mais rápido**.
- **Proliferação Musgosa:** a cada 2 s, blocos ao redor (raio 10) viram musgo —
  pedra, ardósia, granito, diorito, andesito, tufo, calcita, terra, cascalho e argila
  viram bloco de musgo; pedregulho e tijolos de pedra, suas versões musgosas — e
  sobre musgo e grama nascem tapete de musgo, azaleias (com e sem flor), pétalas
  rosas, grama e flores. Nunca altera blocos com inventário.

### Habilidades

| Prioridade / habilidade | Condição e chance | Recarga | Efeito |
| --- | --- | --- | --- |
| 1. Balanço no Cipó | Alvo mais de 5 blocos acima; 70% | 5 s | Lança um cipó para o alto perto do alvo e se balança até ele, como um gancho, aterrissando no terreno elevado. |
| 2. Toca Perigosa | Alvo a mais de 22 blocos ou fora da vista; 50% | 10 s | Cava e some no chão, depois emerge de outro buraco à frente, atrás ou ao lado do alvo. |
| 3. Mãos Exuberantes | Alvo a até 24 blocos; 35% | 11 s | De **2 a 4** mãos enormes de ardósia com musgo e flores brotam do chão em volta do(s) alvo(s): **socam**, **esmagam** caindo por cima ou **agarram e espremem** no punho. Cada golpe causa **250**; espremido, o alvo sofre **20** a cada 0,5 s por 3 s. |
| 4. Cipó Selvagem | Alvo a até 16 blocos; 35% | 9 s | De **3 a 6** cipós grossos brotam do chão: **chicoteiam**, **agarram e apertam** (erguendo o alvo) ou **puxam** o alvo até ele. Cada golpe causa **120** e envenena (Veneno II, 5 s); apertado, sofre **8** a cada 0,5 s. |
| 5. Lançamento de Rocha | Alvo entre 8 e 48 blocos; 35% | 12 s | Arranca **1 a 3** rochas enormes do chão, ergue-as acima da cabeça e as arremessa em arco uma a uma. Cada rocha causa **300** num raio de 3 blocos e abre uma cratera ao cair. |
| 6. Chamado da Natureza Monstruosa | Há criaturas mais fracas a até 32 blocos; 20% | 45 s | Monstros e animais com menos vida que ele (exceto chefes) passam a caçar o alvo dele por **30 s**, atacando-o — mesmo animais pacíficos (mínimo de 4 de dano). |

Quando fica bloqueado por 1 s, uma mão brota à frente e **derruba a parede**:
até 48 blocos numa faixa de 5 de largura e 5 de altura (nunca bedrock,
indestrutíveis ou blocos com inventário).

Os danos ficam em `ucdm-bosses.toml`, seção `lushfiend` (`lush_hands`,
`hand_crush`, `wild_vine`, `vine_squeeze`, `rock_throw`); as passivas podem ser
desligadas lá (`solar_absorption`, `moss_proliferation`).

**Modelos e texturas novos:** a mão (`lush_hand.png`, antebraço saindo do chão,
palma, quatro dedos e polegar que se fecham ao socar ou agarrar) e a rocha
(`lush_rock.png`, pedregulho com saliências), ambas de ardósia com musgo no topo,
musgo escorrendo pelas laterais e florezinhas rosas, amarelas e brancas.

**Drop:** **Flor do Lushfiend** (`ucdm:lushfiend_flower`), uma flor rosa com nome
em vermelho; é um item comum, não pode ser plantada nem colocada.

**Ajustes — versão 0.0.41:** o **Balanço no Cipó** ganhou animação própria: o braço
direito fica esticado para cima segurando o cipó (que agora termina na mão
erguida), o corpo oscila como um pêndulo, o outro braço se abre para equilibrar e
as pernas balançam e chutam ao longo do arco. Cabeça e braços acompanham o tronco.

**Correções — versão 0.0.45:**

- **Lentidão:** a Proliferação Musgosa podia fazer nascer azaleias (que têm colisão) dentro do
  próprio corpo de Lushfiend ou colado nele. Ele ficava preso nelas, andando devagar e
  empurrando-se. Plantas sólidas agora nunca nascem dentro ou ao lado (1,5 bloco) de nenhuma
  criatura; tapetes de musgo, flores e grama continuam nascendo normalmente.
- **Afundando no chão:** se o mundo salvava ou o chunk descarregava no meio da **Toca Perigosa**
  ou do **Balanço no Cipó**, Lushfiend era salvo dentro do túnel, sem gravidade, e voltava preso
  na terra, sufocando. Agora ele é salvo no chão seguro onde a viagem terminaria (ou de onde
  partiu). Além disso, fora dessas viagens ele nunca fica sem gravidade e, se passar 1 s
  sufocando dentro de blocos, volta para o chão seguro mais próximo.

## Electronite — Guardião Elementar do Trovão (versão 0.0.44)

Modelo e textura vêm de `Recursos/Electronite.bbmodel` (textura `Recursos/Electronite.png`),
desenhado com **quatro vezes o tamanho** (cerca de 20,5 blocos de altura e 6,4 de largura; até a
0.0.44 era o dobro). As animações **parado**,
**corrida** (agressiva, quando caça um alvo) e **ataque** foram convertidas do `.bbmodel` e
suavizadas. A **caminhada** foi criada para o mod, mais lenta e suave (1,8 s por ciclo),
e só é usada quando ele não está caçando ninguém. Cada habilidade tem a sua própria pose
animada: mãos estendidas na Descarga, braços abertos comandando os braços mecânicos,
o braço puxando os explosivos das costas e arremessando, a geladeira erguida sobre a
cabeça, a postura firme das torretas e do laser, o peito estufado no taser, o corpo
inclinado para abrir os lançadores de mísseis, os braços cruzados que se abrem no Pulso
e a cabeça para trás, vibrando, na Recarga. Os circuitos ciano e as células violeta da
textura brilham no escuro.

```mcfunction
/give @s ucdm:electronite_spawn_egg
/summon ucdm:electronite ~ ~ ~
```

**Invocação:** quem arremessar um **tridente com Canalização** durante **chuva ou tempestade**
**10 vezes** (configurável em `electronite.summoning.channeling_throws`) faz Electronite
surgir **no horizonte**, a até 72 blocos à frente do jogador, no meio de quatro raios. A tela
mostra **"VOCÊ ROUBOU DO CÉU"** / *"e o céu mandou alguém cobrar a dívida..."*, e o chat diz:
*"Electronite: Cada raio que você puxou das nuvens volta agora pelas suas veias. Vou ferver
seu sangue até seu coração explodir."* Junto toca um som bizarro sintetizado para o mod: um
grito elétrico que falha e engasga, sobre o ambiente dele ao contrário, terminando num zumbido
grave. A contagem diminui aos poucos quando o tempo abre.

| Atributo | Valor |
| --- | --- |
| Vida | 7.800 |
| Dano corpo a corpo | 650 |
| Armadura | 75 |
| Velocidade | 0,3 |
| Resistência à repulsão | 1 |
| Rastreamento | 128 blocos |
| Alcance corpo a corpo | 3 blocos além do corpo |

É imune a fogo, explosões, raios, efeitos de poção, queda, cactos e ao que vem das próprias
habilidades. **Não ataca animais nem monstros por conta própria**: só jogadores, ou quem o
provocar. Quando há paredes entre ele e o alvo, ele **as derruba** (nunca bedrock, blocos
indestrutíveis ou blocos com inventário). O som ambiente é o `Recursos/Electronite.ogg`
fornecido, convertido para mono para diminuir com a distância. O som de dano é o do blaze,
muito mais lento e grave (derivado de áudio da Mojang).

### Passivas

- **Regeneração Avançada:** 15 de vida por segundo (Anciãos regeneram 4).
- **Imunidade às próprias habilidades:** nenhum motor, explosivo ou raio dele o fere.
- **Painéis Solares:** de dia, sob o céu aberto e sem chuva, regenera **o dobro**.
- **Absorção de Feixes:** qualquer feixe de energia **cura** em vez de ferir: os raios de Gaia,
  Monochromatic, Penasyd e Kakareko, o laser dos guardiões vanilla e o estrondo sônico do Warden.

### Energia, Recarga e Sobrecarga

O **Arsenal da Tempestade** gasta energia (100 no máximo): torretas e braços 20, explosivos 15,
laser e geladeira 25, mísseis 30, granada de choque 10 e taser 5. Com pouca energia, ele
**para para recarregar** por 5 s: braços abertos, cabeça para trás e faíscas ciano sendo
puxadas para o corpo. Há **12% de chance** (configurável em
`electronite.overload_chance`) de ele carregar por tempo demais (8,5 s). Nesse caso fica
**sobrecarregado por 30 s**: arcos elétricos percorrem o corpo inteiro, **todo dano dele dobra**
e **todos os alcances e explosões crescem 20%**.

### Habilidades

| Habilidade | Condição e chance | Recarga | Efeito |
| --- | --- | --- | --- |
| Descarga Brutal | Alvo a até 28 blocos; 35% | 8 s | Por quase 2 s, uma série de raios sai das **mãos**, como os dos Sith: azul-escuros (às vezes amarelos), com galhos. Atinge até 3 alvos e causa **65** por raio, **ignorando i-frames**. Pode **incendiar** blocos inflamáveis onde bate. |
| Torretas | Alvo a até 32 blocos; 35% | 10 s | Duas **metralhadoras** surgem sobre os ombros, inclinam-se para o alvo e disparam alternadamente por 3,3 s, com rastros de bala. Cada tiro causa **9**, **ignorando i-frames**, e o fogo se espalha por até 3 alvos. |
| Braços Armados | Alvo a até 10 blocos; 40% | 11 s | De **1 a 4** braços mecânicos saem das laterais e das costas, cada um com a mesma arma. **Marretas:** erguem e esmagam o alvo no chão (**500**, raio de 2,5). **Serras:** discos giratórios cortam na horizontal e na vertical tudo a até 7,5 blocos (**40** a cada 0,1 s, **ignorando i-frames**). **Foices:** giram uma volta inteira em torno dele (**200** a até 8,5 blocos) e **cortam os blocos** desse anel. **Arpões:** perfuram até um alvo por braço (**13**, ignorando i-frames) e o **puxam** por um cabo de aço até Electronite. |
| Granadas e Bombas | Alvo entre 5 e 30 blocos; 35% | 10 s | De 3 a 5 arremessos em arco, tirados das costas: **granadas** (explosão pequena), **TNT** (um pouco maior) e **bombas** (maior ainda, e **incendeiam** a volta). Explodem ao tocar qualquer bloco ou criatura. |
| Raio Laser | Alvo entre 6 e 40 blocos; 30% | 13 s | Uma pequena **torreta** surge na ponta da cabeça e dispara um **laser vermelho** por quase 4 s, que começa ao lado e varre até o alvo. Causa **19** por tick, **ignorando i-frames**, **quebra** os blocos que atinge e **incendeia**. |
| Mísseis | Alvo entre 8 e 60 blocos; 30% | 15 s | Até **4 mísseis** sobem das costas, viram no ar e perseguem o alvo **com alguma imprecisão**. Explodem no contato com blocos ou criaturas, mais forte que as bombas. |
| Taser | Alvo a até 20 blocos; 30% | 9 s | Um raio simples sai do **peito**: **1** de dano, **paralisia** por 4 s e **náusea** por 10 s. |
| Granada de Onda de Choque | Alvo a até 9 blocos; 30% | 12 s | Uma granada **roxa** cai no chão e **arremessa** tudo num raio de 7 blocos para longe de Electronite, causando **1**. |
| Geladeira | Alvo entre 6 e 30 blocos; 20% | 20 s | Ergue uma **geladeira gigante** sobre a cabeça e a arremessa: **600** no impacto e uma pequena explosão. |
| Sem Freio | Alvo entre 14 e 48 blocos; 25% | 13 s | Ruge e dispara em linha reta com **mais que o dobro da velocidade**, **destruindo todos os blocos** do caminho (menos bedrock e indestrutíveis), soltando **relâmpagos** aleatórios pelo trajeto. O contato causa **750**. |
| Salto Direcionado (0.0.47) | Alvo entre 12 e 40 blocos; 30% | 12 s | Agacha, voa com propulsores e aterrissa à frente do alvo: **450** a até 8 blocos, arremessando as vítimas. |
| Pulso Eletromagnético | Alvo a até 15 blocos; 20% | 25 s | Cruza os braços, junta carga e solta uma **esfera lilás** que se expande e estoura, **paralisando TUDO** num raio de 15 blocos por 4 s (outros chefes inclusive). |
| Carga | Energia baixa | 15 s | Para e recarrega a energia do arsenal (veja acima), com chance de **Sobrecarga**. |

**Paralisia** (taser e pulso) não é um efeito de poção, por isso pega até os chefes. Ela zera o
movimento, o pulo e o voo (também no cliente do jogador), e quem está paralisado **não consegue
golpear corpo a corpo** até passar.

Os danos e o poder das explosões ficam em `ucdm-bosses.toml`, seção `electronite`
(`brutal_discharge`, `turret`, `hammer`, `saw`, `scythe`, `harpoon`, `laser`, `taser`,
`shockwave_grenade`, `refrigerator`, `no_brakes`, `grenade_power`, `tnt_power`, `bomb_power`,
`missile_power`). As passivas podem ser desligadas lá (`solar_panels`, `beam_absorption`,
`overload`).

**Modelos e texturas novos** (`electronite_arsenal.png`, um atlas gerado junto com os modelos):
torreta de ombro com cano duplo e cartucheira, torreta de laser com lente vermelha, braço
mecânico com juntas ciano, marreta, serra circular dentada, foice curva, lançador e ponta de
arpão, granada verde, granada de choque roxa, bomba com pavio, míssil com faixa vermelha e
ogiva, e uma geladeira com puxadores. A TNT usa o bloco vanilla piscando.

**Drop:** **CPU de Electronite** (`ucdm:electronite_cpu`), com nome em vermelho: um chip
violeta com pinos dourados e um raio gravado no núcleo ciano.

**Ajustes — versão 0.0.45:**

- **Tamanho dobrado de novo:** agora quatro vezes o modelo. O arsenal acompanha: os braços
  mecânicos alcançam o dobro (marreta até 20 blocos com raio de 4, serras até 13, foices até
  15), a geladeira gigante tem 4 × 8 blocos e o Sem Freio e a quebra de paredes abrem um
  caminho do tamanho dele. Os alcances das habilidades à distância (raios, torretas, laser,
  mísseis, pulso de 15 blocos) não mudaram.
- **Textura metálica:** `Recursos/electronite_metal.png` é gerada a partir da textura original
  (que continua intacta em `Recursos/Electronite.png`) sem mover nenhum UV. Cada face ganhou
  gradiente de luz de cima, grão de metal escovado, bordas chanfradas, placas com emendas e
  rebites, um reflexo diagonal, arranhões e pequenos LEDs ciano que brilham no escuro. Os
  detalhes desenhados à mão (visor, células violeta, grades) ficaram como estavam.
- **Sem cintilação (z-fighting):** um verificador procurou faces de cubos diferentes no mesmo
  plano. No modelo, a ponta da cabeça era só 0,0125 px mais estreita que o bloco que ela
  atravessa e as duas faces disputavam a mesma posição; ela foi afinada 0,3 px (sem mexer na
  textura). No arsenal foram corrigidas as juntas do braço mecânico, as lâminas da foice, as
  farpas do arpão, a alavanca das granadas, os gomos da bomba, as aletas do míssil e a faixa
  da porta da geladeira.
- **Sons próprios** (sintetizados para o mod, sem áudio do jogo): estalos dos raios da
  Descarga, tiros das metralhadoras, zumbido do laser (cortado se o feixe parar antes), servos
  ao abrir torretas, braços e lançadores, guincho das serras, lançamento dos mísseis, carga e
  estouro do Pulso, zumbido subindo na Recarga, alarme da Sobrecarga, motor rugindo no Sem
  Freio, zumbido do taser, onda da granada de choque, arremessos e **passos metálicos** pesados.

**Remodelagem — versão 0.0.46:** Electronite foi refeito com base na pintura de referência e
não usa mais a geometria do `.bbmodel` (as animações parado, corrida e ataque convertidas de
lá continuam valendo). Agora ele é:

- **Corpo:** um cilindro violeta em camadas octogonais (três caixas cruzadas por camada, para
  arredondar), com saia inferior e grade de ventilação com faixa vermelha, duas faixas de
  grelha, o torso com escotilha redonda e duas telinhas e uma fileira de lâmpadas laranja,
  azuis e vermelhas.
- **Cabeça:** uma faixa de **olhos azuis em vigias** ao redor, coroada por um **cone
  escalonado** até a ponta. Ela gira para olhar, mas só inclina um pouco.
- **Braços:** ombros em esfera com disco lateral, braço **sanfonado**, cotovelo, antebraço
  robusto com punho e mão de **três garras** curvas de aço.
- **Pernas:** curtas e arredondadas, com discos concêntricos nos quadris e pés largos.

A textura (512 × 512, `Recursos/electronite_metal.png`) é gerada junto com o modelo pelo mesmo
script: metal escovado com gradiente, bordas chanfradas, emendas, rebites e pontos de ferrugem.
Olhos, lâmpadas e telas brilham no escuro. O gerador **recusa** qualquer par de faces no mesmo
plano voltadas para o mesmo lado, então **a cabeça não pisca mais**; o cone antigo atravessava o
bloco da cabeça a 0,0125 px de distância. Ele tem cerca de 20,5 blocos de altura.

**Faíscas:** faíscas elétricas saltam de pontos aleatórios do corpo o tempo todo (mais quando o
arsenal está ativo). De vez em quando um ombro ou quadril solta uma rajada de faíscas com
fumaça.

**Ajustes — versão 0.0.47:**

- **Textura sem conflitos:** havia duas causas. Algumas peças tinham tamanho fracionário
  (25,4 px, por exemplo), e o Minecraft lê o UV com esse tamanho, enquanto a pintura usava o
  tamanho inteiro; por isso faixas da face vizinha apareciam dentro da face errada. Além disso,
  as três caixas cruzadas de cada camada tinham os topos a só 0,1–0,2 px uma da outra e
  disputavam a mesma posição. Agora cada camada é **dividida** em peças que não se sobrepõem
  (faixa central, frente, trás e quatro cantos), todas com tamanho inteiro, sem chanfro nas
  junções internas. O gerador recusa tamanhos fracionários e faces a menos de 0,3 px no mesmo
  plano. Os modelos do arsenal passaram pelo mesmo ajuste (granadas, foice, arpão, bomba,
  míssil e geladeira).
- **Salto Direcionado** (nova habilidade): com o alvo entre 12 e 40 blocos (30% de chance,
  recarga de 12 s), Electronite se agacha por 0,6 s com os braços para trás e então os
  **propulsores dos pés** disparam: ele voa num arco alto, deixando chamas e fumaça, e
  aterrissa logo à frente do alvo. O impacto atinge tudo a até 8 blocos da borda dele (**450**
  de dano, configurável em `leap_impact`), arremessa as vítimas para longe e solta um anel de
  detritos e faíscas. As animações próprias são o agachamento, a pose no ar (braços à frente e
  pernas encolhidas) e a aterrissagem com os punhos batendo no chão. Os sons próprios são os
  servos e propulsores na decolagem e um estrondo metálico grave no impacto. Se o mundo salvar
  no meio do salto, ele volta já no ponto de aterrissagem.

## Scathrax — Demônio do Sangue Negro (versão 0.0.51)

> Refeito na versão 0.67.0 e com habilidades novas na **0.100.0**; os números atuais estão na seção da versão **0.102.0**. O que está abaixo é histórico.

Um vampiro negro, alto e esguio, criado para o mod a partir da arte de referência (modelo,
textura e animações gerados juntos, sem z-fighting nem tamanhos fracionários):

- **Cabeça:** rosto longo em **bico**, **chifres curvos** em três segmentos, coroa de espinhos e
  **olhos e gema vermelhos** que brilham.
- **Corpo e membros:** gola de **espinhos de sangue** com dois **tendões altos** nas costas,
  **cristal vermelho no peito** e veias rubras pela pele negra. Os braços são longos, com
  **quatro garras** em gancho, e as pernas finas terminam em **pontas**.
- **Capa:** **vermelho-escura e rasgada**, em duas partes mais abas laterais, com furos, barra
  esfarrapada e encharcada e **olhos vermelhos** brilhando no tecido.

Ele é um pouco menor que Vankyu (6 blocos de altura). **Sangue negro** escorre do corpo, das
garras e da capa o tempo todo. Cada habilidade tem animação própria, com a capa ondulando
sempre um tempo atrás do corpo.

```mcfunction
/give @s ucdm:scathrax_spawn_egg
/summon ucdm:scathrax ~ ~ ~
```

**Invocação: Pentagrama de Sangue (0.35.0).** Matar aldeões em sequência não o chama mais. Agora ele vem por um
ritual:

1. Faça a **Adaga Ritualística** (2 barras de ferro na diagonal, graveto no cabo e corante vermelho ao lado dele).
   Ela também é uma arma leve: 4 de dano e ataque rápido.
2. **Agachado, use a adaga num chão sólido:** você corta a mão (**2 corações** de dano, que ignoram armadura) e
   deixa uma **poça de sangue** no bloco de cima. Entre um corte e outro há 1 s de espera.
3. **Use a adaga na poça** (sem agachar) para **desenhar um pentagrama** nela.
4. Nove pentagramas num **3×3** se juntam num **único pentagrama grande**, um círculo com a estrela de cinco
   pontas cobrindo os nove blocos.
5. Ponha uma **vela preta acesa** a 2 blocos do meio, ao **norte, sul, leste e oeste** (logo fora do 3×3).
6. **Mate um animal ou um jogador em cima do pentagrama.** Quem matou (ou, se não foi um jogador, o jogador mais
   perto até 16 blocos) recebe a pergunta **"Você vai matar a minha sede?"**:
   - **Sim:** as velas se apagam, o pentagrama **fica negro** e, 2 s depois, **derrete numa poça de sangue negro**
     maior que ele. Mais 2 s e Scathrax **emerge do meio dela** em 3 s, invulnerável enquanto sobe e já caçando
     quem o chamou. A tela mostra **"O SANGUE NEGRO RESPONDEU"** / *"o pentagrama escureceu... e algo sobe dele"*,
     e o chat diz: *"Scathrax: Você cortou a própria mão, desenhou a minha estrela e ainda me serviu um coração
     quente. Que anfitrião generoso. Agora fique parado... a sobremesa é você."* Junto toca o som dele: um coração
     batendo cada vez mais devagar até parar. A poça seca aos poucos depois que ele sai.
   - **Não**, ou fechar a tela: as velas se apagam e o pentagrama fica. Para tentar de novo, acenda as velas e faça
     outro sacrifício.

Se já houver um Scathrax a até 128 blocos, ou se o pentagrama tiver sido desfeito antes da resposta, nada vem. A
resposta vale por 5 minutos e só na mesma dimensão. Os blocos da poça e do pentagrama não dropam nada e somem se o
chão embaixo sair. As texturas da adaga e dos pentagramas foram desenhadas para o mod
(`Recursos/scathrax_pentagrama/texturas.py`); as velas são as velas pretas do Minecraft.

| Atributo | Valor |
| --- | --- |
| Vida | 1.100 |
| Dano corpo a corpo | 85 |
| Armadura | 10 |
| Velocidade | 0,5 |
| Resistência à repulsão | 1 |
| Rastreamento | 128 blocos |
| Alcance corpo a corpo | 3 blocos além do corpo |

É imune a fogo, explosões, efeitos de poção, queda, cactos e às próprias habilidades, e
**derruba paredes** para alcançar o alvo (nunca bedrock, blocos indestrutíveis ou com
inventário). O som ambiente é a respiração do blaze e o de dano é o do enderman, ambos muito
mais lentos e graves (derivados de áudio da Mojang). As habilidades têm sons sintetizados para o
mod: erupção, jorro, borbulhar, zunido, agarrão, corte e respingo.

### Passivas

- **Regeneração Contínua:** 6 de vida por segundo, a mais rápida dos cinco Demônios do
  Pentágono.
- **Imunidade às próprias habilidades.**
- **Absorção de Sangue Negro:** toda vítima que ele mata vira uma **poça de sangue negro**. A
  cada meio segundo, cada poça a até 24 blocos cura **15** (30/s, configurável em
  `pool_absorption`), com o sangue escorrendo em fio até o peito dele. A poça encolhe até secar.
- **Contaminação:** todo golpe dele aplica **Vínculo Regenerativo** (10 s, efeito com ícone
  próprio). Enquanto dura, **toda a cura da vítima é roubada e enviada para Scathrax**, e a
  vítima não se cura.

### Habilidades

| Habilidade | Condição e chance | Recarga | Efeito e feedback |
| --- | --- | --- | --- |
| Espetos de Sangue Negro | Alvo a até 20 blocos; 35% | 9 s | Ergue os braços juntando sangue nas palmas e bate-as para baixo. De **4 a 9** espetos irrompem de **poças no chão, nas paredes e no teto** perto do(s) alvo(s), um após o outro: **90** de dano e um empurrão. Ficam pingando e derretem de volta. |
| Jato de Sangue Negro | Alvo visível a até 24 blocos; 35% | 11 s | Estende as palmas e dispara **dois jatos** grossos e ondulantes de sangue negro com brilho carmesim, cada palma num alvo (até 2): **10 por tick**, **ignorando i-frames**, por 2,5 s. |
| Portal de Sangue Negro | Alvo a mais de 18 blocos ou fora de vista; 45% | 12 s | Envolve-se na capa e **afunda numa poça**. Uma nova poça se abre **atrás, dos lados, à frente ou bem ao lado** do alvo, de onde ele sobe, ou **no ar acima** do alvo, de onde ele despenca. Ataca na hora se o alvo estiver ao alcance. Fica intocável dentro da poça. |
| Cortes de Sangue Negro | Alvo a até 14 blocos; 40% | 7 s | Três cortes como os do Zasworder: garra direita, garra esquerda e um cruzado. São rasgos de **sangue negro com borda carmesim** que cortam o terreno: **75** cada. |
| Lanças de Sangue Negro | Alvo entre 6 e 40 blocos; 35% | 12 s | De **3 a 5** lanças surgem girando em coroa ao redor dele e são arremessadas uma a uma (**50** cada), com rastro de sangue. Com **30%** de chance, elas se fundem acima da cabeça numa **lança gigante teleguiada** que **atravessa blocos** (túnel de 3×3) e causa **250**. |
| Tentáculos de Sangue Negro | Alvo a até 20 blocos; 30% | 13 s | Braços abertos e garras agarrando o ar: **tentáculos** saem de **poças no chão, nas paredes e no teto** e agarram o(s) alvo(s) (**7**), prendendo-os no lugar por 3 s. |

Os danos ficam em `ucdm-bosses.toml`, seção `scathrax` (`blood_spikes`, `blood_jet`,
`blood_slash`, `blood_spear`, `great_spear`, `tentacle_grab`, `pool_absorption`). As passivas
podem ser desligadas lá (`black_blood_absorption`, `contamination`).

**Drop (0.0.53):** **Frasco de Sangue Negro** (`ucdm:black_blood_flask`), com nome em vermelho: um frasco de
vidro arrolhado, cheio de sangue negro com reflexos vermelhos.

**Ajustes — versão 0.0.53:**

- **Portal corrigido:** ao afundar, os olhos dele ficavam dentro do chão, o alvo era perdido por falta
  de visão e ele voltava a sair no mesmo lugar. Agora o portal **lembra a presa** desde o mergulho e
  testa cada lado em sequência, nunca saindo a menos de 3 blocos do ponto de partida.
- **Luta recuada:** contra quem tem **mais vida ou mais dano base** que ele, Scathrax luta de longe. Ele
  **recua** quando se aproximam, **circula** a uns 14 blocos e só avança se a presa se afastar demais.
  Também prefere jatos, lanças, espetos e tentáculos, só corta quando encurralado e **foge por um
  portal** se o oponente chegar perto (saindo a ~13 blocos dele, nunca colado).
- **Cabeça e braços presos ao tronco:** eles eram filhos da raiz do modelo e se soltavam quando o
  tronco se inclinava nas animações. Agora acompanham cada movimento do corpo.

## Nexus Drake — Anomalia do Núcleo Violeta (versão 0.0.54)

Um dragão-máquina branco com juntas escuras e **núcleos violeta** que brilham no escuro: chifres
em galhada, garras longas, uma **torreta no ombro** que se abre quando precisa e um **martelo na
ponta da cauda**. O modelo e a textura vêm de `Recursos/NexusDrake.bbmodel` (128 × 128) e ele é
desenhado com o **dobro do tamanho** (9,4 blocos de altura). As faces coplanares do modelo
original recebem inflações mínimas diferentes, então nada pisca. Animações próprias: ocioso
(respiração, cauda balançando), andar, correr (inclinado, braços para trás), garrada e uma para
cada habilidade. É da categoria **Anomalias**, como Made In Sauron. Desde a 0.0.62 ele **nasce no
mundo** de dentro do supercomputador dos **Laboratórios Vortex** (veja abaixo); o ovo continua no Criativo.

```mcfunction
/give @s ucdm:nexus_drake_spawn_egg
/summon ucdm:nexus_drake ~ ~ ~
```

| Atributo | Valor |
| --- | --- |
| Vida | 3.600 |
| Dano corpo a corpo | 360 |
| Armadura | 30 |
| Velocidade | 0,5 |
| Resistência à repulsão | 1 |
| Rastreamento | 128 blocos |
| Alcance corpo a corpo | 3 blocos além do corpo |

É imune a fogo, explosões, efeitos de poção, queda e cactos, e **derruba paredes** (nunca bedrock,
blocos indestrutíveis ou com inventário) para alcançar o alvo. O som ambiente é o
`Recursos/NexusDrake.ogg` fornecido (convertido para mono, para atenuar com a distância). O de dano
são as pancadas do golem de ferro, mais lentas e graves (derivadas de áudio da Mojang).

### Passivas

- **Regeneração Avançada:** 25 de vida por segundo, em passos de 0,25 s (os Anciãos curam 4/s).
- **Imunidade às próprias habilidades** e às dos drones.
- **Absorção de Feixes:** feixes de energia (dos chefes, dos guardiões e dos próprios drones)
  **curam** em vez de ferir, com faíscas violeta.

### Habilidades

| Habilidade | Condição e chance | Recarga | Efeito e feedback |
| --- | --- | --- | --- |
| Passo da Luz | Alvo entre 14 e 96 blocos; 50% | 6 s | Agacha-se 0,4 s e cruza a distância em **3 ticks**, como um teleporte: um rastro denso de luz violeta, **estrondo sônico** e flash nas duas pontas. Chega a ~4 blocos do alvo e o estrondo da chegada causa **60** e empurra. |
| Arsenal: Torreta | Alvo a até 40 blocos; 40% | 9 s | Um canhão sobe do ombro direito e mira o alvo: disparos violeta a cada 2 ticks por 3,3 s, **5** cada, **ignorando i-frames**. |
| Arsenal: Braços armados | Alvo a até 9 blocos; 40% | 10 s | Armas se formam nas duas garras, que sobem e descem a 0,9 s. **Martelos:** **240** em cada lado à frente. **Serras:** giram e moem tudo à frente, **15** a cada 2 ticks por 1 s, **ignorando i-frames**. **Foices:** um corte circular de 8,5 blocos (**80**) que também **quebra os blocos do anel**. |
| Arsenal: Martelo da cauda | Alvo a até 8 blocos; 40% | 8 s | A cauda sobe sobre as costas, chicoteia por cima da cabeça e **crava o martelo no chão à frente**: **300** em área (6 blocos), cratera de detritos e onda violeta. |
| Laser | Alvo entre 6 e 48 blocos; 30% | 15 s | Arqueia o corpo e abre os braços, e um **laser violeta** sai do **núcleo do peito** (dele mesmo, no modelo animado). Varre até o alvo por 3,8 s: **25 por tick**, **ignorando i-frames**, quebrando e **incendiando** blocos. |
| Drones | Menos de 15 drones vivos; 25% | 30 s | Braços erguidos e cabeça para trás: lança **3 a 5 drones** de escotilhas nas costas, até **15** no total. |
| Pulso Eletromagnético | Alvo a até 12 blocos; 20% | 24 s | Encolhe-se juntando carga (partículas sugadas para o núcleo) e explode numa **esfera lilás** que **paralisa TUDO a até 12 blocos** por 4 s (menos ele e os drones). |
| Escudo Refletor | Chance maior quanto mais ferido | 26 s | Cruza os braços e abre um **elipsoide ciano** em treliça, com ondas descendo por ele, por **7 s**. Enquanto dura, **reflete QUALQUER dano** (só `/kill` e o vazio passam) e devolve **50%** ao atacante, com faíscas no ponto do golpe. |

**Drones:** pequenas naves brancas com óptica violeta, quatro rotores girando e uma metralhadora
embaixo. Têm **50 de vida**, são **imunes a projéteis** e circulam o alvo do dragão. Atacam com uma
**metralhadora** (**2** por disparo) ou um **feixe violeta** (**4 por tick**, **ignorando i-frames**).
Com menos de 25 de vida voltam para perto do dragão e **recarregam** (2/s, com um fio violeta ligando
os dois). Com **12 de vida ou menos** mergulham no alvo apitando e se **autodestroem** (**45** em 4
blocos, sem quebrar blocos). Não se ferem entre si, não ferem o dragão e nunca o escolhem como
alvo. Deixam **ferro (0–2), redstone (1–3) e pó de glowstone (1–3)**.

O dragão deixa blocos de ferro e de redstone, glowstone, fragmentos de ametista e sucata de
netherita. Os danos ficam em `ucdm-bosses.toml`, seção `nexus_drake` (`light_step`, `turret`,
`hammer`, `saw`, `scythe`, `tail_slam`, `laser`, `drone_gun`, `drone_beam`,
`drone_self_destruct`, `reflect_fraction`). As passivas podem ser desligadas lá
(`beam_absorption`, `reflector_shield`). A barra de chefe tem tema próprio: armadura branca com nós
violeta, um núcleo em losango no centro e pulsos correndo por um circuito violeta.

### Laboratórios Vortex e o supercomputador — versão 0.0.62

Complexos de pesquisa na superfície, com as cores do Nexus Drake: **concreto branco e roxo, quartzo,
blocos de ferro**, janelas de vidro roxo e luz de lanternas do mar. Cada laboratório tem 43 × 43 blocos,
quatro entradas e dois corredores em cruz que levam ao **salão central**, coberto por uma claraboia
violeta. Em volta do salão ficam quatro alas:

- **Pesquisa:** bancadas de quartzo, suportes de poções sobre ferro, caldeirão, estações de trabalho e
  dois baús com o saque `ucdm:chests/vortex_lab` (blocos de redstone, redstone, ferro, quartzo,
  ametista, comparadores, repetidores, observadores, ouro e, raramente, diamante).
- **Servidores:** fileiras de **Racks de Servidores Vortex**, com LEDs piscando.
- **Banco de dados:** racks mais altos entre pilares de quartzo lavrado e um baú de backups.
- **Computadores:** fileiras de **Computadores Vortex** (mesa, teclado e monitor com código violeta
  rolando), cada um com um banquinho de quartzo.

Os laboratórios ficam **muito longe uns dos outros**: no máximo um a cada 100 × 100 chunks, sempre a
**pelo menos 640 blocos** de distância, só em terra firme e quase plana acima do nível do mar (nunca
em oceanos, rios ou praias). Como as cavernas, cada laboratório é definido só pela semente do mundo,
e cada chunk monta a sua parte. Operadores podem achá-los com:

```mcfunction
/ucdm locate vortex_lab
```

No centro do salão está o **Supercomputador Vortex** (dois blocos de altura, indestrutível, armadura
branca com emendas violeta e, ligado, o núcleo do Nexus Drake pulsando na tela). Ele precisa de
energia para **ligar** e para **continuar ligado**:

| Parâmetro | Valor |
| --- | --- |
| Capacidade | 1.000.000 FE |
| Para ligar | 500.000 FE |
| Consumo ligado | 40 FE por tick (48.000 FE por minuto) |
| Bloco de redstone | 25.000 FE cada (clique; agachado, insere a pilha toda) |
| Entrada por cabo/gerador | até 50.000 FE por tick, por qualquer uma das metades |
| Resposta errada | −20.000 FE |

Ou seja, são precisos **20 blocos de redstone** (ou um gerador de FE/RF de outro mod) para ligá-lo.
Clique com a mão vazia: sem energia suficiente ele mostra quanto falta; com energia, ele **desperta**.
Se a energia acabar, ele **desliga** (o progresso fica guardado) e precisa de 500.000 FE de novo.

Ligado, ele abre um **terminal** no estilo do Nexus Drake, com **quatro trancas** em sequência, sorteadas
pela semente do computador:

1. **Binária:** converter um número de 8 bits para decimal.
2. **Lógica:** completar uma sequência (aritmética, geométrica, quadrados ou tipo Fibonacci).
3. **Criptográfica:** decifrar uma palavra com cifra de César (o deslocamento é informado).
4. **Charada:** respostas em português ou inglês; maiúsculas, acentos e espaços são ignorados.

A resposta é conferida no servidor. Errar mostra **ACESSO NEGADO** e queima energia. Depois da quarta
tranca o terminal para de perguntar e confessa, linha por linha (também no chat de quem está perto):
os cientistas o **prenderam** ali, e foi fácil **usar um tolo** como o jogador para se libertar. Cerca
de 7 segundos depois o supercomputador **vira o Nexus Drake**: o salão é destruído (10 blocos em volta,
até 14 de altura, sem drops; nunca o chão nem bedrock), e o dragão sai caçando o jogador mais próximo
(e tudo o que estiver no caminho).

Os blocos novos (`ucdm:vortex_computer`, `ucdm:vortex_server_rack`, `ucdm:supercomputer`) estão na aba
dos chefes, junto da CPU do Electronite; as texturas ficam em `Recursos/vortex/`.

## Mortes dos chefes — versão 0.0.54

Nenhum chefe tomba mais de lado com o tom vermelho do vanilla. Ao morrer, cada um **estremece,
desaba para a frente e afunda** no chão em 3 s (as cabeças pendem, braços e asas caem, as pernas
dobram e as caudas se arrastam), enquanto **o próprio elemento escapa do corpo** cada vez mais
forte. No fim ele **explode** numa rajada desse elemento, com flash e uma **esfera da cor dele**.

| Chefe | O que escapa dele | Marca deixada |
| --- | --- | --- |
| Made In Sauron | Chamas, lava e fumaça | — |
| Zasworder | Lascas de metal enferrujado e cinzas | Um anel de corte do vazio |
| Mater Natura Gaia | Folhas e esporos | A natureza brota em volta |
| Monochromatic | Luz e faíscas de todas as cores | — |
| Penasyd | Pó e pepitas de ouro | — |
| Kakareko | Tinta negra e olhos vermelhos | — |
| Vankyu | Neve, fogo frio e gelo | — |
| Mothok | Sangue e ossos | — |
| Lushfiend | Esporos e musgo | A natureza brota em volta |
| Electronite | Faíscas, fumaça e chamas | — |
| Scathrax | Sangue negro | Uma poça de sangue negro |
| Nexus Drake | Partículas de portal e luz violeta | — |

Cada um tem um **som de morte** próprio, sintetizado para o mod a partir da voz dele: a voz
**afunda de tom** durante os 3 s sob um ronco crescente e termina num estrondo, no mesmo instante da
explosão. Electronite e Nexus Drake ganham um zumbido de desligamento por cima. Monochromatic tem um
acorde de coro desabando para uma nota grave, e Penasyd uma cascata de sinos dourados sobre areia
escorrendo. O desabamento é aplicado no renderizador de qualquer chefe, por um mixin de cliente.

## Ovos geradores customizados — versão 0.0.54

Os ovos dos **12 chefes** deixaram de ser o modelo vanilla tingido. Cada um tem um desenho próprio
(16 × 16): Kakareko negro com um olho vermelho; Penasyd dourado com faixas de areia; Scathrax com
sangue negro escorrendo; Vankyu azul-noite com rachaduras de gelo e um floco de neve; Zasworder de
metal enferrujado com rebites e um corte; Mothok cor de osso com marcas de garra; Lushfiend de pedra
com musgo e uma azaleia; Made In Sauron de crosta preta com veios de magma; Gaia de madeira com
chifres de folhas e raízes; Electronite de aço violeta com um raio ciano; Monochromatic marfim com
uma faixa do espectro; e Nexus Drake branco com circuitos e um núcleo violeta.

## Dryoskel — Demônio da Selva Mortal (refeito na versão 0.68.0)

> Desde a **0.102.0** ele tem sete habilidades novas, sorteia todas e nunca descansa: veja a seção dessa versão. As recargas da tabela
> abaixo são da 0.68.0; hoje só esperam a Absorção (30 s), Lutem Por Mim e o Labirinto (45 s) e a Última Primavera (2,5 min).

Um Demônio do Pentágono, logo abaixo de Vankyu em força. Foi refeito do zero a partir de uma imagem: um corpo de casca
e raízes com **capuz e capa de folhas**, **galhada**, garras compridas, um coração em espiral no peito e **quatro nós
que enxergam**, dois no peito e um em cada ombro. Tem **8 blocos** até a ponta dos galhos. Surge pela **Muda
Envenenada** ou pelo **Ovo Gerador de Dryoskel**. Ao morrer deixa a **Semente da Selva Mortal** e faz a mata crescer
onde caiu.

### Invocação: Muda Envenenada — versão 0.36.0

Matar monstros na selva não o chama mais. Agora é preciso um ritual:

1. **À noite**, numa **selva** (selva comum, esparsa ou de bambu), monte um **3×3 de blocos de musgo ou de folhas**
   (pode misturar).
2. Plante uma **muda qualquer no bloco do centro**. No Minecraft, muda só se planta em terra ou musgo, então esse
   bloco do meio precisa ser de **musgo**.
3. **Arremesse uma poção de veneno** (de arremesso ou persistente) na muda. Por 3 s o veneno escorre por ela, com
   bolhas e gosma verde.
4. Quem arremessou recebe a pergunta **"Você deixa a selva me alimentar?"**:
   - **Sim:** em 3 s, **toda a flora num raio de 6 blocos é sugada para a muda**, de fora para dentro, com rastros
     de veneno correndo até ela:
     - árvores (troncos e folhas), flores, mato, plantações, trepadeiras, bambu e cactos somem;
     - grama e musgo viram terra;
     - o altar vai por último.

     Depois a muda estoura e o Dryoskel chega (0.68.0): **uma mão gigante rompe o chão**, depois a outra, e ele
     **se puxa para fora** entre as duas, em 7 s, intocável até terminar de sair e já caçando quem o chamou. A tela
     mostra **"A SELVA FOI SUGADA"** / *"tudo o que era verde virou veneno... e o veneno se levantou"*, e o chat
     diz: *"Dryoskel: Uma muda envenenada, oferecida no escuro... que gentileza. Bebi a sua selva inteira e ainda
     estou com sede."*
   - **Não**, ou fechar a tela: o veneno se perde, e a muda e o altar ficam.

De dia ou fora da selva, um aviso explica que nada vai beber. Se já houver um Dryoskel a até 128 blocos, ou se a
muda ou o altar forem desfeitos antes da resposta, nada vem. A resposta vale por 5 minutos e só na mesma dimensão.

### Atributos

| Vida | Dano | Armadura | Velocidade | Resist. a repulsão | Rastreamento |
| --- | --- | --- | --- | --- | --- |
| 1250 | 90 | 10 | 0,43 | 1 | 128 blocos |

Imune a explosões, efeitos de poção, queda e cactos (e não fica preso em arbustos de bagas nem teias). Quebra blocos
(menos bedrock) para chegar ao alvo; árvores no caminho se abrem e depois voltam. Som ambiente de zoglin e de dor de
warden, bem mais lentos e graves. Barra de chefe própria.

### Golpes físicos

O dano sai no instante em que as garras chegam, e só onde elas passam.

| Golpe | Dano | Alcance |
| --- | --- | --- |
| Garra direita ou esquerda (a do lado do alvo) | 90 | 4,8 blocos à frente |
| As duas mãos de cima para baixo | 126 | 5,8 blocos à frente |
| Varrida para trás com o braço | 72 | 5,3 blocos atrás |

### Passivas

- **Regeneração Contínua:** 4 de vida por segundo.
- **Nós que Veem:** enquanto pelo menos um dos quatro olhos estiver aberto, nenhum projétil o acerta. Cada olho aberto
  dá **10% de esquiva** contra golpes (40% com os quatro). **Acertar um golpe mirando num olho o fecha por 8 s.** Com os
  quatro fechados, flechas também acertam e ele não se esquiva de nada.
- **Toque Venenoso:** todo ataque e toda habilidade envenenam (Veneno II por 6 s).
- **Semente no Corpo:** três golpes seguidos plantam uma semente em você. **Água, chuva ou leite** a removem. Depois de
  10 s ela brota, prende você por 3 s e cura o Dryoskel. Três golpes cortam o broto.
- **Absorção Vegetal:** a cada 2 s seca uma planta perto dele e enfraquece os animais por perto, curando-se com isso.
- **Madeira Seca:** fogo causa o **dobro do dano (no mínimo 15)** e corta toda a cura. Depois de 5 s ele se sacode,
  apaga e fica 10 s sem pegar fogo de novo.
- **Virar Árvore:** quando perde você de vista por 6 s, uma copa de folhas brota em volta dele e ele fica imóvel como uma árvore, **sem barra de chefe**, por até 12 s.
  Quem chega a menos de 5 blocos leva 135. Os olhos piscam de vez em quando.
- **Supremacia Monstruosa:** monstros com menos de 100 de vida fogem dele e nunca o escolhem como alvo.
- **Sentido Sobrenatural:** dentro de 32 blocos sente a presa através de folhas, troncos e paredes.

**A selva volta a crescer:** tudo o que ele seca, arranca ou derruba da mata volta sozinho em cerca de **3 minutos**, de
baixo para cima, mesmo que você saia e entre no mundo. Se você construir no lugar, a planta desiste.

### Habilidades

| Habilidade | Recarga | O que faz | Como escapar |
| --- | --- | --- | --- |
| Absorção Massiva | 30 s | Raízes saem dos pés e a mata seca em onda num raio de 15 blocos. Cada planta cura 3. Com 30 ou mais, folhas brotam nele e ele fica sobrecarregado por 15 s: 50% mais rápido e habilidades com o dobro do dano. | 60 de dano durante a absorção acaba com ela. Ele não cai. |
| Cipó Selvagem | 10 s | Crava a mão no chão; a terra racha até as vítimas e brotam até 4 cipós que agarram (4 a cada 0,25 s), puxam ou chicoteiam (45). | Três golpes cortam um cipó, seus ou de um amigo. |
| Balanço no Cipó | 8 s | A corda sai da palma, prende num teto ou na beira da plataforma, e ele balança sem atravessar paredes. Cai com os dois pés: 110. | Saia do ponto de queda. |
| Lutem Por Mim | 45 s | Nascem **5 a 8 casulos de raiz**; cada um abre em 3 a 5 s com um monstro diferente, com o dobro de vida e dano. | Dois golpes quebram um casulo fechado. |
| Jato de Veneno | 12 s | Um jato de cada palma por 2,5 s, em até 2 alvos: 11 por tick (uma vez por tick, mesmo com os dois jatos em você). | Seguem você com atraso: corra de lado. |
| Colheita (era a Foice de Duas Lâminas) | — | Três cortes de foice a até 7,5 blocos, 120 cada, altos ou baixos. | A lâmina que cresce avisa: agache no alto, pule o baixo. |
| Sopro de Esporos | 16 s | Quatro nuvens saem do capuz e ficam 12 s no ar: 5 a cada meio segundo. | **Fogo as explode** (50), e a explosão também fere e queima o Dryoskel. |
| Armadilhas da Mata | 15 s | Arremessa sementes que viram plantas carnívoras escondidas (até 8). Prendem por 2,5 s, com 9 a cada meio segundo. | Um olhinho verde as denuncia. Dois golpes as destroem. |
| Enxame | 20 s | Três nuvens de insetos saem do oco das costas e perseguem: 4 a cada meio segundo. | Água, fogo ou uma tocha na mão as espanta. |
| Tronco Arrancado | 13 s | Arranca uma árvore de verdade ao alcance dos braços, dá até três pancadas (120, quase 10 blocos) e a arremessa (100). Sem árvore por perto, não usa; postes e casas não contam. | Fique de lado; a pancada é estreita. |
| Última Primavera | 2,5 min | Abaixo de 30% da vida ele se enraíza por até 15 s: a mata cresce em volta e **quatro raízes** o curam e o protegem. | Destrua as quatro (4 golpes cada): ele sai do chão na hora. |

Danos em `ucdm-bosses.toml`, seção `dryoskel`. Passivas: `poison_touch`, `plant_absorption`, `supernatural_sense`,
`monstrous_supremacy`, `planted_seed`, `disguise` e `dry_bark`.

### Modelo e animações

São 230 cubos em 72 ossos e 39 animações, montados no Blockbench pelo MCP. Tudo é gerado por `Recursos/dryoskel/`
(`modelo.py` → `pintura.py` → `construir_modelo.py` → `exportar_modelo.py`; `gerar_obras.py` faz os casulos, plantas,
raízes e insetos; `gerar_extras.py`, o ovo, a barra e o desenho do guia). A arte antiga está em `Recursos/dryoskel/antigo/`.
Os sons são do Minecraft em outros tons; a árvore nas mãos dele usa os blocos da árvore arrancada.

### Correções — versão 0.68.1

- **Golpes tortos:** a 0.68.0 saiu com as animações antigas do Dryoskel, porque o arquivo do jogo foi gerado antes de o projeto do
  Blockbench ser salvo. Agora as animações refeitas estão no jogo, e montar o projeto já gera o arquivo do jogo em seguida.
- **Abrir caminho:** ao encontrar uma parede, ele parava 1,6 s para dar a pancada com as duas mãos, a cada camada. Agora dá um
  **tapa de 0,5 s** (`clear`), um braço de cada vez, **sem parar de andar**.

## Stegas refeito — versão 0.106.0

O Stegas tem modelo, textura e animações novos, feitos pela imagem de referência: 5,4 blocos de altura e 12,6 de
comprimento. Vida (150), armadura (16) e dano corpo a corpo (20) não mudaram.

- **Aviso:** quando um jogador ou monstro chega a 8 blocos do corpo, ele fica de lado, ergue a cauda e as placas ficam
  mais vivas.
  - Ataca se a pessoa continuar a menos de 5 blocos, se encostar (2 blocos), ou se um jogador ficar 8 segundos por perto.
  - Se a pessoa for embora, ele se acalma. Quem já lhe deu feno não é avisado nem atacado.
- **Rabada:** o corpo inteiro gira e a cauda atinge todos em quem encosta, na hora em que encosta: 20 de dano e um
  empurrão. Alcança cerca de 6 blocos em volta.
- **Espinhos:** ele abaixa a frente, ergue a cauda por cima das costas e a estala.
  - Os **4 espinhos** saem da ponta da cauda, com **11 de dano cada** (eram 3, de 25). Alcançam 22 blocos.
  - Somem da cauda e crescem de novo em cerca de 2 segundos.
- **Filhotes:** têm a cabeça maior e as placas e os espinhos pequenos.
  - Os adultos ficam entre eles e o perigo, e em luta não os deixam para correr atrás do alvo.
  - O filhote corre para trás do adulto mais próximo.
- **Hitboxes:** a cabeça, o pescoço e a cauda também podem ser atingidos. A do corpo agora é 3,3 × 4,1.
- **Sons próprios**, graves. São sons do Minecraft (assets da Mojang) em tom mais baixo: vaca, camelo e devastador.
- **Carne de Stegas**, crua e assada, no lugar da carne de vaca. Assada, enche 5,5 coxas.
- **Estacas de Stegas:** 1 fragmento de placa sobre 1 tábua fazem 4.
  - Seguram e ferem quem pisa nelas (5 de dano), e ferem mais quem cai em cima (+2 por bloco de queda).
  - Não ferem os Stegas.
- **Ícones** novos do ovo gerador e do fragmento.

O modelo é feito por `Recursos/stegas/construir_modelo.py`; o antigo continua em `Recursos/monster8`.

## Jaulas — versão 0.105.0

Cinco jaulas para capturar criaturas, levar no inventário e soltar onde quiser. Estão na aba **Ferramentas**.

| Jaula | Prende | Exemplos |
|---|---|---|
| Cobre | Pequenas | Galinha, Arvoris, Mogger, Gigahorn, Lushzard |
| Ferro | Médias, até 6 blocos cúbicos | Vaca, aldeão adulto, Speedon, Flighter, Megaloraptor, Turcrab |
| Ouro | Grandes, até 30 | Arkarnis, Ice, Fire e Grim Lurker, Terrashark, Stonestake |
| Diamante | Enormes, até 100 | Killer Kazuo, Berinkong, Anker, Stegas, Bananosaurus |
| Titânio | Qualquer uma que não seja chefe | Giga Lurker, Sauronyx, Rusted, Shogalla, Ulliemurus |

O tamanho é largura × largura × altura da criatura em pé (Cobre: até 1,05). Filhotes ocupam menos, então cabem em jaulas menores.

- **Receita:** 7 do material (lingote ou diamante) em volta, um **gancho de armadilha** no centro e uma **placa de pressão de pedra** embaixo, no meio.
- **Capturar:** no chão, a jaula fica armada. A criatura que entra ou pisa nela fica presa e as portas caem.
- **Levar:** quebre a jaula. O item mostra quem está dentro, com o nome e a vida.
- **Soltar:** coloque a jaula e clique nela, ou dê um sinal de redstone. A criatura volta igual (vida, nome, idade, dono e itens), não some mais
  sozinha e sai onde houver espaço. Sem espaço, ela continua dentro.
- **Rearmar:** clique na jaula vazia.
- **Isca:** clique na jaula armada com uma comida. Quem gosta dela, a até 16 blocos, vai até lá e come ao ser preso. Animais seguem a comida deles;
  monstros, carne e peixe; aldeões, esmeralda e pão; piglins, ouro; golens de ferro, lingote de ferro; Tattletoads, peixe; Bananosaurus, Berinkong e
  Killer Kazuo, banana. Com a mão vazia, você tira a isca.
- **Grande demais:** a criatura amassa a jaula e segue livre. Um clique desamassa e arma de novo; a jaula nunca se perde assim.
- **Chefes:** nenhum pode ser preso, nem os do Minecraft e de outros mods. A jaula se despedaça e o chefe ataca quem a armou. É a única coisa que a gasta.
- **Outros mods:** as criaturas deles também podem ser presas.
- A criatura aparece em miniatura dentro da jaula, olhando em volta e sacudindo as grades, no chão, na mão e no inventário.

## A tela treme de verdade — versão 0.104.1

A tremida da tela existia, mas era tão fraca que ninguém via: um passo do Giga Lurker girava a câmera 0,36°. Agora ela é bem mais forte em **todos** os
que tremem o chão: Giga Lurker, Shogalla, Ulliemurus, Pyrotitan, Aerocolossus e Dryoskel. Quanto mais perto, mais forte.

| O que treme (no pico, de perto) | Antes | Agora |
|---|---|---|
| Passos do Giga Lurker, do Shogalla e do Ulliemurus | até 0,4° | cerca de **2°** |
| Ulliemurus correndo | até 0,4° | quase **4°** |
| Rugido do Giga Lurker | 1° | quase **6°** |
| Queda do Shogalla ao morrer | 1° | quase **6°** |

- **Shogalla e Ulliemurus** tremem o chão de mais longe (cerca de 20 blocos nos passos) e mais ainda na investida ou na corrida. O Ulliemurus adulto
  também treme o chão ao cair morto. Filhotes de Ulliemurus não tremem.
- Tremidas que chegam juntas **se somam**; antes, uma forte apagava as fracas.
- A conta perdia precisão em mundos com muitas horas de jogo. Corrigido.
- A opção **Efeitos de distorção** do Minecraft (em Acessibilidade) diminui ou desliga a tremida.
- **Labirinto de espinhos do Dryoskel:** o fogo às vezes não passava para a parede vizinha, quando ela estava em outro chunk. Agora sempre passa.

## Giga Lurker refeito — versão 0.104.0

O Giga Lurker foi refeito do zero no Blockbench a partir da imagem de referência: 329 cubos, 70 ossos e 17 animações novas. Tem seis patas,
duas mãos, pescoço comprido, dois chifres vermelhos e um abdômen cheio de veneno: **10,5 blocos de altura por 17 de comprimento**.
Só os olhos amarelos brilham.

**300 de vida** (igual), **30 de dano** (era 28). Nasce nos mesmos lugares.

| Ação | O que faz | Como escapar |
|---|---|---|
| **Mordida** | A cabeça sobe, espera um instante e desce: **30 e Veneno III** em todos que estiverem na boca quando ela fecha | Sair da frente quando a cabeça subir |
| **Engolir** | Animal ou monstro pequeno é erguido, jogado para o alto e engolido inteiro. Ele se cura e não sobra nenhum item. Jogadores e aldeões só levam a mordida | – |
| **Garras** | Quem está embaixo do peito é rasgado, uma mão e depois a outra: **15 cada** | Não ficar embaixo |
| **Pisão** | **8** em quem ficar embaixo dos pés | Idem |
| **Cuspe gigante** | A garganta incha por 1,2 s e sai uma bola enorme: **15 e Veneno III** num raio de 3,5 blocos, e uma **poça** por 8 s (2 a cada meio segundo e Veneno II) | Correr para o lado, ou ficar atrás de uma parede |
| **Rugido** | Ao achar a presa. Monstros menores a até 32 blocos largam o que faziam e **fogem tremendo** por 10 s, e a tela de quem está perto treme | – |

- **Passos de gigante:** o chão treme por onde ele passa. Sobe **3 blocos** num passo, mas não escala paredes, e atravessa folhas e mato quebrando
  tudo. Folhas colocadas por jogadores ficam, e a regra `mobGriefing` desliga a quebra.
- **O corpo inteiro leva dano:** cabeça, pescoço, peito e abdômen.
- **Morte própria:** cambaleia, desaba, encolhe as seis patas e o abdômen vaza uma poça de veneno.
- **Voz própria**, bem grave, sem guinchos. O filhote tem cabeça grande, pescoço curto e quase nenhum abdômen. O ovo de spawn é novo.

**Drops novos**, junto da linha, do couro e da carne podre:
- **Couro de Lurker** (3 a 6), o das Botas de Lurker.
- **Glândula de Veneno** (1 a 2). Com 3 frascos de vidro, faz 3 **Frascos de Veneno**, que se arremessam e deixam a mesma poça do cuspe. Ela também
  pega em quem jogou.
- **Chifre do Giga Lurker** (30%, mais com Pilhagem). Com 2 Couros de Lurker e um osso, faz a **Trompa do Giga Lurker**: tocada, os monstros menores a até
  32 blocos fogem **de você** por 10 s. Chefes ignoram, e os Giga Lurkers a até 96 blocos escutam e vêm atrás de quem tocou. Recarrega em 30 s.

O modelo antigo e as texturas originais continuam em `Recursos/monster4`. O modelo, a pintura, as animações, o veneno e os ícones novos saem dos scripts de
`Recursos/giga_lurker`. Os sons são composições de sons do próprio Minecraft (Mojang), mais graves.

## Energia primordial e armaduras que valem a pena — versão 0.103.0

**Energia primordial** é a energia absoluta por trás de todo superpoder do UCDM. Cada ataque agora é de um destes dois tipos:
- **Físico** (garra, mordida, soco, lâmina): só a armadura protege.
- **Liberação primordial** (fogo, sangue, laser): a armadura corta primeiro, e a **Resistência Primordial** corta o que sobrou. É um corte à
  parte, que passa do limite de 80% do Minecraft.

**As armaduras** estavam a 1 ou 2 pontos uma da outra. Agora cada metal é bem melhor que o anterior em tudo:

| Metal | Capacete / peitoral / calças / botas | Total | Resistência total | Primordial | Contra os tipos favoritos | Durabilidade |
|---|---|---|---|---|---|---|
| Megânio | 4 / 9 / 7 / 4 | 24 | 12 | – | – | 40 |
| Adamantita | 5 / 10 / 8 / 5 | 26 → **28** | 14 → **16** | – | – | 42 → **48** |
| Platina e cobalto | 6 / 11 / 9 / 6 | 28 → **32** | 16 → **20** | – | – | 45 → **56** |
| Titânio | 7 / 13 / 10 / 7 | 29 → **37** | 18 → **24** | **10%** | **25%**: Água | 48 → **66** |
| Tungstênio | 8 / 15 / 12 / 8 | 30 → **43** | 20 → **30** | **20%** | **35%**: Água e Fogo | 52 → **80** |
| Califórnio | 9 / 18 / 14 / 9 | 31 → **50** | 20 → **36** | **30%** | **45%**: Água, Fogo e Luz | 56 → **100** |
| Ultracarbono | 11 / 20 / 16 / 11 | 32 → **58** | 22 → **44** | **40%** | **55%**: Água, Fogo, Luz e Terra | 60 → **130** |
| Nióbio | 13 / 24 / 20 / 13 | 34 → **70** | 24 → **56** | **50%** | **65%**: Água, Fogo, Luz, Terra e Trovão | 66 → **180** |

- Cada peça dá um quarto da resistência do conjunto, e dá para misturar metais. Ninguém passa de **85%**.
- **Cada metal guarda o que o anterior resistia** e ganha um tipo novo.
- Resistência a repulsão por peça: 0,1 / 0,12 / 0,14 / 0,16 / 0,18 / 0,21 / 0,25. A encantabilidade é a mesma das ferramentas de cada metal.
- Quando a armadura segura energia, ela solta faíscas da cor do tipo e um tinido. A dica do item mostra as porcentagens.
- A Resistência Primordial só reduz **dano**: puxões, paralisias e venenos continuam pegando. O dano por segundo do veneno conta como Veneno.

**Os 19 tipos, em seis grupos** (para as armaduras de chefe, no futuro, resistirem a um grupo inteiro):

| Grupo | Tipos |
|---|---|
| Extremos | Fogo, Gelo, Água |
| Céu | Trovão, Vento, Som |
| Terra Viva | Terra, Planta, Veneno, Metal |
| Astral | Luz, Sombra, Gravidade |
| Corpo | Sangue, Megalo, Doce |
| Essência | Ego, Caos, Alma |

**Megalo** é a liberação mais forte de todas: fortifica o usuário, cria barreiras, explode áreas e solta feixes. Doce, Ego, Caos e Alma ainda não têm usuários.

**Quem usa o quê** (o bestiário mostra em cada página):

| Criatura | Tipo de cada habilidade | O que é físico |
|---|---|---|
| Rocket Tyrant | Sombra | golpes |
| Kakareko | Sombra | golpes, investidas e o bote da Morte Falsa |
| Penasyd | Metal: lanças, feixes, teia, estátua, moedas, runas. Terra: tempestade, verme, funil, olho. Som: Voz da Ganância | golpes |
| Vankyu | Gelo, inclusive a Lâmina Criogênica | golpes sem a lâmina |
| Scathrax | Sangue | golpes e Rasante |
| Dryoskel | Planta. Veneno: jato e esporos | golpes, balanço, tronco e emboscada |
| Zasworder | Metal | golpes |
| Mothok | Terra: espinhos. Sangue: Vale do Sangue | golpes e Salto Feroz |
| Lushfiend | Terra: mãos, rochas, placas, esmeralda. Planta: cipós, musgo, raízes, flores. Veneno: esporos | golpes e balanço |
| King Lurker | Trovão: Raio Gama. Veneno: Ferrão Real. Megalo: Explosão Monstruosa, Decreto e Barreira | golpes e Salto Temporal |
| Xal'Thurion | Sombra. Gravidade: Telecinese e Peso da Mente. Veneno e Gelo: dois dos Cinco Sinais | golpes e Destrinchar |
| Lord Golem | Terra. Luz: raio ocular | golpes e Tatu Escalado |
| Made In Sauron | Fogo. Trovão: choques. Gravidade: puxão e empurrão. Terra: tremor | golpes, salto e investida |
| Nexus Drake, drones e Electronite | Trovão, só nos lasers e raios | todo o resto |
| Gaia | Luz: raio solar. Planta: Bomba Floral | golpes e voo |
| Monochromatic | Luz | mordida, coroa e chicote |
| Pyrotitan | Fogo. Terra: Martelo Sísmico | golpes, Punho Pistão e chifrada |
| Aerocolossus | Vento. Luz: Asas de Aço e raio ocular. Som: grito. Metal: penas | golpes, broca e Rapina |
| Saurophaganax | Fogo | golpes e Mayfly |
| Sageki | Sangue. Sombra: Cortes Dimensionais | golpes, corrida e salto |
| Megaloraptor e Ultravenator | Megalo: a explosão do dash e o rastro | mordida e garras |
| Fire Lurker, Boongalong, Shogalla, Pipimentox | Fogo: sopros, bolas de fogo e o soco ardido | mordidas e investidas |
| Ice Lurker, Mogger, Sukito | Gelo: sopro, neve e gelo arremessados | mordidas e socos |
| Turcrab, Speedon, Bogaras | Água: jato. Trovão: raio e choque | mordidas e pinça |
| Terrachio, Ulliemurus, Arkarnis | Terra: lama, impacto e pisada. Som: Investida Sônica | o resto |
| Amalgam | Sangue: morteiro | tentáculos |
| Grim, Jumpy e Giga Lurker, Sauronyx, Rusted, Snakarrot, Gigahorn, Megahorn | Veneno: cuspes, as poças do Giga Lurker e o dano do veneno | mordidas e garras |

A classificação inteira fica em `Releases.java`, uma linha por chefe. As regras ficam em `PrimordialEnergy.java`.

## O caos de volta, e o Dryoskel com sete habilidades novas — versão 0.102.0

A graça do UCDM sempre foi ser um desafio, mesmo que isso custe o equilíbrio do jogo. Esta versão desfaz os nerfs das 0.96.0 a 0.101.0
nos cinco chefes sinistros e nas armas. As habilidades novas ficaram, e agora também têm dano astronômico.

**A luta, nos cinco:**
- **Tudo é sorteado** (`Whim`): qualquer habilidade pode vir depois de qualquer outra, com 2 a 5 golpes no meio. Não há ordem para decorar.
- **Nada de descanso** e **nada de atordoamento**: nenhum golpe interrompe uma habilidade nem deixa o chefe tonto.
- **Velocidade antiga** de volta (Kakareko 0,47, Penasyd 0,45, Scathrax 0,5).
- **Feixes e jatos** ferem a **cada tick** de novo, mas continuam seguindo a presa devagar e parando nas paredes.
- Dano que ignora armadura: desligado por padrão (`armor_pierce`, 0). Quem quiser mais dor pode ligar.
- **Continuam da 0.101.0:** golpes em movimento, mira antecipada, avisos curtos, pressa abaixo de 30% da vida e o bote em quem come.

**Dano de cada habilidade:**

| Chefe | Golpes | Habilidades |
|---|---|---|
| Rocket Tyrant | 25; as duas mãos, 35 | Raio 3 por tick, Pulso 25, Mãos da Cova 18, Orbe 30, Oferenda cura 50 |
| Kakareko | 75 | Laser 15 por tick, Tempestade 100, investidas 100, Adaga 60, Hipnose 40, Queda 50, Luzes Apagadas 75, Olhos 30, Morte Falsa 110; **5× no pesadelo** |
| Penasyd | 80 | Feixes 8 por tick, Lanças 30 (5 a 8), Teia 100, Tempestade 50, Verme 85, Lança do Rei 80, Estátua 35, Funil 55, Ouro de Tolo 50, Chuva 50, Runas 30, Olho 15; 1,5× no deserto |
| Scathrax | 85 (bicada 98, duas garras 106, asas 51) | Jato 10 por tick, Espetos 90, Cortes 75, Lanças 50, Lança gigante 250, Mergulho 100, Rasante 80, Dreno 12, Casulo até 200, Duelo 85, Mapa 70, Pânico 60, Ferida 40, Revoada 25, Transfusão 12, Maré 15 |
| Dryoskel | 90 (pancada 126, para trás 72) | Jato 11 por tick, Cipó 45, Balanço 110, Colheita 3 × 120, Tronco 120 e 100, Emboscada 135, e as novas abaixo |

**Voltou também:**
- Rocket Tyrant: 4 a 8 mortos com 50% mais dano, cura total do raio, sombras sem limite de dano e perseguição até 128 blocos.
- Kakareko: 4 a 7 clones com o dano dele, que usam raio, tornado e passo.
- Penasyd: come ouro do seu inventário, transforma em ouro também o que os jogadores deixam cair, e a teia fere a cada vez que se entra nela.
- Scathrax: regenera 6 por segundo, rouba toda a cura por 10 s e levanta até 4 Exangues.
- **Armas, ferramentas e arcos de metal e os dois sabres** têm os números de antes da 0.97.0. As **armaduras** continuaram com os da 0.97.0,
  porque o Minecraft nunca deixa a armadura cortar mais de 80% do dano (mudaram na 0.103.0).

**O que ainda acaba com uma habilidade, sem atordoar:** 60 de dano faz o Scathrax soltar quem ele drena e o Dryoskel parar a Absorção; três
golpes quebram a taça do Brinde, a Boca, a Forca e os espinhos; um golpe despedaça a lança gigante; matar o morto preso pelo fio acaba com
a Oferenda; destruir as quatro raízes tira o Dryoskel do chão.

**Dryoskel, sete habilidades novas:**

| Habilidade | O que faz | Como escapar |
|---|---|---|
| **Boca da Selva** | Uma flor gigante abre sob a presa e engole quem ficar: 18 a cada meio segundo, por 3 s | Sair de cima, ou três golpes, de dentro ou de um amigo |
| **Raízes Famintas** | Três linhas de raízes com bocas correm pelo chão, uma de cada vez: 70 cada | O chão racha antes: saia da linha |
| **Falsas Árvores** | Ele e três cópias cercam a presa como árvores | Bater na que **pisca**. Errar solta esporos (45); esperar 8 s, a emboscada (135) |
| **A Caçada** | Capim alto cresce em volta e algo corre dentro dele: três saltos de 80 | Seguir o capim que se mexe e sair da frente |
| **A Forca** | Um laço no chão pendura quem estiver dentro de cabeça para baixo: 55 | Sair do laço antes de fechar, ou três golpes |
| **Labirinto de Espinhos** | A partir de metade da vida, paredes de espinhos que só ele atravessa: 22 por toque | Sempre há saída. Três golpes cortam uma parede, e fogo a queima. Dura 12 s |
| **Colheita** | No lugar da foice: três cortes de 120, altos ou baixos, em ordem sorteada | Agachar no alto, pular o baixo. A lâmina e o som avisam |

- Disfarçado de árvore, a **barra de chefe some**. Os olhos ainda piscam.
- Os casulos de **Lutem Por Mim** agora só trazem monstros da selva: Arvoris, Killer Kazuo, Berinkong e Sauronyx.
- **Configuração** (`ucdm-bosses.toml`): quem tinha os números padrão das versões anteriores recebe os novos sozinho. Números mudados à mão
  são respeitados. Dryoskel ganhou `sweep`, `slam`, `ambush`, `vine_squeeze`, `maw`, `hungry_roots`, `false_tree`, `hunt`, `noose` e `thorns`.
- **Protocolo de rede 25:** cliente e servidor precisam do mesmo JAR.
- Os sons e os blocos usados nas habilidades são do próprio Minecraft (assets da Mojang), em outros tons.

## Chefes sinistros mais perigosos — versão 0.101.0

> Parte desta seção mudou na **0.102.0**: não há mais descanso nem ordem fixa, e a perfuração vem desligada.

Rocket Tyrant, Kakareko, Penasyd e Scathrax continuam com a luta planejada, na mesma ordem e com o mesmo dano de base, mas deixaram
de ser fáceis de ignorar. As regras são as mesmas para os quatro (`Onslaught`, `Tempo` e `Lead`).

**Ritmo**
- **Golpes em movimento:** ele avança enquanto golpeia e só trava a direção 0,15 s antes de acertar. Recuar não basta mais: vá para o
  lado, passe por trás ou use o escudo. A exceção é a rabada do Penasyd, que gira em volta dele e pede distância.
- **Combos com tempo variado:** sempre a mesma sequência de golpes rápidos e um pesado, que ele segura no ar por um instante antes de soltar.
- **Mira antecipada:** lanças, adaga, investidas, botes e o rasante vão para onde a presa estará. Mude de direção depois do aviso. A
  mira para nas paredes e nunca passa de 8 blocos à frente.
- **Avisos mais curtos:** de 1 s para 0,7 s. Os que prendem a presa (Mãos da Cova, Teia, Tentáculos, sopro de ouro, hipnose) ficam
  como estavam, e a lâmina do Duelo brilha pelo mesmo tempo.
- **Menos tempo parado:** 0,25 s entre as habilidades, em vez de 0,5 s ou mais. O descanso de 3 s continua.
- **Fase final:** abaixo de 30% da vida, o descanso cai para 2 s e os golpes ficam 20% mais rápidos.

**Dano**
- **Perfuração:** 25% do que eles causam ignora armadura e encantamento (20% no Rocket Tyrant). Os números das habilidades não mudaram;
  escudo, corações dourados e a poção de Resistência continuam valendo.

| No Difícil, com netherite e Proteção IV | Antes | Agora |
|---|---|---|
| Habilidade de 16 | 3,4 | 8,2 |
| Garra de 22 | 5,5 | 11,8 |
| Golpe de 30 | 9,1 | 17 |

- **Comer tem hora:** quem come ou bebe a até 8 blocos dele, fora do descanso, leva um bote: 0,5 s de aviso e um golpe que cruza a
  distância (no máximo um a cada 5 s). No descanso ninguém é interrompido.
- **Correção:** uma em cada dez investidas do Kakareko quebrava a parede em vez de bater nela. Agora bater de frente sempre o deixa tonto.
- **Configuração** (`ucdm-bosses.toml`): chaves novas `armor_pierce` (porcentagem) e `punish_range` (blocos; 0 desliga) nos quatro.

## Scathrax: luta planejada e oito habilidades novas — versão 0.100.0

> A ordem fixa, os descansos, os atordoamentos e os números desta seção foram desfeitos na **0.102.0**.

Menos dano, nada de sorteio e oito habilidades novas, todas com aviso e um jeito claro de escapar. O visual é o mesmo: o florete e a
taça só aparecem durante as habilidades deles.

**A ordem, sempre a mesma:**
- **Acima de 70% da vida:** Golpes → Espetos → Cortes → descanso → Golpes → Lanças → Lanças de volta → Duelo → descanso → Golpes →
  Portal → Tentáculos → Jato → descanso.
- **Abaixo de 70%:** Golpes → Duelo → Ferida Aberta → descanso → Golpes → Espetos → Mapa Astral → Cortes → descanso → Golpes → Lanças →
  Lanças de volta → Brinde → descanso → Golpes → Pânico → Rasante → descanso → Golpes → Tentáculos → Transfusão → Casulo → descanso →
  Golpes → Revoada → Chuva Negra → Lança gigante → descanso → Golpes → Portal → Dreno → Jato → descanso.
- **Aos 40%:** Maré Negra, uma vez só. **Aos 30%:** Frenesi de Sede.
- O descanso dura 3 s, com as costelas abertas: acertar o coração causa o dobro.
- Fora da ordem há só dois casos: o Portal, se a presa está a mais de 20 blocos ou se esconde, e os Exangues, quando há uma vítima
  para levantar. Passos que não cabem no momento são pulados (a Chuva sob um teto, por exemplo).
- Ele **nunca foge de jogadores**. As táticas de recuo só valem contra outros chefes mais fortes que ele.

**Habilidades novas:**

| Habilidade | O que faz | Como escapar |
|---|---|---|
| **Duelo** | Três botes de florete, 22 cada; a mira trava meio segundo antes | Golpear nele ou na lâmina enquanto ela brilha. Aparar o último o atordoa por 2 s. Ou sair para o lado |
| **Mapa Astral** | Veias de sangue desenham uma constelação no chão e estouram 1,5 s depois: 18 | Ficar nos vãos |
| **Pânico** | Por 5 s o coração da presa dispara quando ela corre; no limite, 16 | Andar. Ele também só anda enquanto isso |
| **Ferida Aberta** | Por 5 s a presa pinga, e cada gota vira um espeto de 10 depois de 1,5 s (no máximo um por segundo) | Não parar nem voltar pelo mesmo caminho. Escudo ou parede evitam a ferida |
| **O Brinde** | Uma taça se enche por 6 s, e ele a bebe: cura 80 | Quebrá-la com três golpes |
| **Revoada** | Vira oito morcegos por 6 s, 6 por mordida | Acertar o que carrega o coração: ele volta atordoado |
| **Transfusão** | Um fio de sangue passa 3 de vida da presa para ele a cada meio segundo, por 6 s | Afastar-se 12 blocos ou cortar o fio com um golpe |
| **Maré Negra** | Sangue cobre o chão por 10 s, 4 a cada meio segundo | Subir nas seis colunas, que derretem uma a uma |

**O que mudou no que já existia:**

| | Antes | Agora |
|---|---|---|
| Golpes | 85 de base | garra 22, bicada 26, duas garras 30, asas 16 |
| Espetos | 4 a 9, de 90, meio segundo de aviso | sempre 6, de 18, 1 s de aviso, uma vez por pessoa |
| Jato | 10 por tick | 10 pulsos de 4 (40); segue a presa a 0,17 bloco por tick |
| Cortes | três de 75, quebravam blocos | três de 16, mira travada 0,3 s antes; param nas paredes |
| Lanças | 3 a 5, de 50 | sempre 5, de 10; um fio de sangue avisa 1 s antes de voltarem, e paredes as seguram |
| Lança gigante | 250, atravessava blocos | 30, para na parede; despedaçá-la o atordoa |
| Portal | saída com meio segundo de aviso, mergulho de 85 | 1 s de aviso, mergulho de 26 |
| Tentáculos | 2 a 4, prendiam por 3 s | um por pessoa, 8 de dano, 2 s |
| Rasante | 80, corrigia o rumo | 28, em linha reta |
| Dreno | 12 por gole; 60 de dano o soltavam | 8 goles de 4; três golpes o soltam |
| Casulo | devolvia até 200 | até 18 |
| Contaminação e Chuva Negra | roubavam toda a cura, por 10 s (5 s na Chuva) | metade, por 5 s |
| Cura | 6 por segundo | 3 por segundo; cada poça cura 20 ao todo |
| Exangues | até 4, 120 de vida e 20 de dano | até 3, 40 de vida e 8 de dano |
| Frenesi | 15 de cura por golpe | 5 de cura por golpe, 9 blocos por segundo |
| Velocidade | 9,3 blocos por segundo | 8 |

- **Configuração** (`ucdm-bosses.toml`, `scathrax`): chaves novas `peck`, `both_claws`, `wings`, `portal_dive`, `drain_blows`, `duel`,
  `astral_map`, `panic`, `open_wound`, `toast_heal`, `toast_blows`, `bat_bite`, `transfusion`, `black_tide` e `rest_seconds`;
  `drain_break` não é mais usada. Configurações antigas com os números padrão são atualizadas sozinhas.
- **Sons:** os do Scathrax e os do próprio jogo, em outros tons. Nenhuma textura nova.

## Penasyd: luta planejada e nove habilidades novas — versão 0.99.0

> A ordem fixa, os descansos, os atordoamentos e os números desta seção foram desfeitos na **0.102.0**.

Menos dano, nada de sorteio e nove habilidades novas, todas com aviso e um jeito claro de escapar. O visual é o mesmo.

**A ordem, sempre a mesma:**
- **Acima de 70% da vida:** Golpes → Lanças → Lança do Rei → descanso → Golpes → Tempestade → Teia → descanso → Golpes → Verme →
  Mão Leve → Feixes → descanso.
- **Abaixo de 70%:** Golpes → Lança do Rei → Estátua → descanso → Golpes → Tempestade → Ouro de Tolo → Lanças → descanso →
  Golpes → Verme → Mão Leve → Funil → descanso → Golpes → Voz → Runas → Chuva → descanso → Golpes → Teia → Feixes → descanso.
- **Aos 70% e aos 35%:** Ganância. **Aos 40%:** Olho da Tempestade, uma vez só.
- O descanso dura 3 s: é a hora de bater. Fora da ordem, o Verme da Areia só entra se a presa está a mais de 20 blocos ou se
  esconde. Sem areia, o Verme é pulado.

**Habilidades novas:**

| Habilidade | O que faz | Como escapar |
|---|---|---|
| **Mão Leve** | Rouba o item da mão de um jogador e o segura à vista | Ficar longe do bote. Três golpes nele, ou 15 s, e o item volta para o mesmo lugar |
| **Lança do Rei** | Três estocadas de 8 blocos, 22 cada, com a mira travada 0,3 s antes | Desviar para o lado |
| **Estátua de Ouro** | Sopro em cone de 9 blocos: 10 de dano e 1,5 s transformado em ouro, sem andar nem atacar | Sair da frente, ou escudo |
| **Voz da Ganância** | Por 2,5 s as pernas da presa andam até ele, e no fim vem a tesoura (24) | Andar para trás |
| **Funil de Areia** | O chão gira e puxa para o centro por 5 s: 16 de dano no meio | Correr para fora |
| **Ouro de Tolo** | Cinco pilhas de moedas que explodem se pisadas, 14 cada, por 12 s | Desviar, ou estourar de longe com flecha |
| **Chuva de Lanças** | Oito círculos no chão e uma lança em cada: 14 de dano | Sair dos círculos |
| **Runas Acesas** | Runas brilham em volta dele por 3 s, e cada golpe que ele leva devolve 8 | Parar de bater |
| **Olho da Tempestade** | A areia cerca a luta por 10 s; fora do olho, 4 de dano a cada meio segundo | Andar junto com a área segura |

**O que mudou no que já existia:**

| | Antes | Agora |
|---|---|---|
| Golpes | 80 todos | garras 22, tesoura 24, mordida 26, rabada 30 |
| Bônus do deserto | 1,5× em todo o bioma | 1,2×, só com os pés na areia |
| Feixes | 8 por tick, sempre no alvo | 10 pulsos de 4 (40); seguem a presa a 0,17 bloco por tick, param nas paredes e nos escudos e não empurram |
| Lanças | 5 a 8, de 30 | sempre 6, de 10; a mira trava 0,3 s antes de cada arremesso |
| Tempestade | 50, 13 blocos de largura, cegueira por 5 s | 18, 7 blocos de largura, cegueira por 1,5 s; uma parede de 2 blocos de altura a detém |
| Teia | 100 a cada entrada, raio 15 | avisa por 1,5 s, causa 15 uma vez e depois só deixa lento; raio 8; não destrói itens |
| Verme da Areia | saía sem aviso | a areia estufa por 1 s onde ele vai sair; o gancho causa 24 |
| Toque de Midas | também nos jogadores | só nas criaturas, e esse ouro não o cura mais |
| Ganância | sorteio, até 6 s, comia o inventário | aos 70% e aos 35%, por 3 s, até 80 de cura; um golpe o faz engasgar |
| Velocidade | 8,7 blocos por segundo | 8 |

- **O item roubado nunca se perde:** ele fica guardado nos dados do próprio jogador, salvo junto com o inventário. Se o
  Penasyd morre, some ou fica para trás, o item volta na hora; se o dono morre, ele cai junto com o resto.
- **Configuração** (`ucdm-bosses.toml`, `penasyd`): `scissors`, `bite`, `tail`, `sand_worm`, `greed_heal`, `kings_lance`,
  `golden_breath`, `statue_seconds`, `sand_funnel`, `fools_gold`, `spear_rain`, `burning_runes`, `eye_of_the_storm`,
  `theft_seconds`, `rest_seconds` e `sand_bonus`. Configurações antigas com os números padrão são atualizadas sozinhas.
- **Texturas:** as moedas são de `Recursos/penasyd/gerar_textura_das_habilidades.py`; a areia é a do Minecraft (asset da
  Mojang, lido do próprio jogo). Os sons são os do jogo, em outros tons.

## Kakareko: luta planejada e dez habilidades de pesadelo — versão 0.98.0

> A ordem fixa, os descansos, os atordoamentos e os números desta seção foram desfeitos na **0.102.0**.

Menos dano, nada de sorteio e dez habilidades novas, todas com aviso e um jeito claro de escapar. Este nível de dano é a base
para os outros demônios do Pentágono.

**A ordem, sempre a mesma:**
- **Acima de 60% da vida:** Golpes → Perseguição → Adaga → descanso → Golpes → Tempestade → Laser → Clones (e os golpes entre
  eles) → descanso.
- **Abaixo de 60%:** Golpes → Perseguição → Olhar → Adaga → descanso → Golpes → Pés Presos → Tempestade → Queda → Laser →
  descanso → Golpes → Luzes Apagadas → Olhos → Clones (e os golpes entre eles) → descanso.
- **Aos 60% e aos 25%:** Pesadelo Enigmático. **Aos 40%:** Morte Falsa, uma vez só.
- O descanso dura 3 s: é a hora de bater. O Passo do Pesadelo só entra se a presa está a mais de 20 blocos ou se esconde.

**Habilidades novas:**

| Habilidade | O que faz | Como escapar |
|---|---|---|
| **Olhar Hipnótico** | O olho abre por 1,5 s; quem estiver olhando no fim leva 10 e fica paralisado por 1,5 s, sem andar nem atacar | Desviar o olhar |
| **Queda sem Fim** | Um buraco negro se abre sob a presa em 1 s e ela cai do céu: 14 de dano | Sair do círculo |
| **Perseguição** | Três investidas em linha reta, 28 cada | Sair da linha; se ele bate numa parede, fica tonto por 3 s |
| **Luzes Apagadas** | Tudo escurece por 6 s e só o olho dele aparece; três botes de 20 | Seguir o olho e desviar do salto |
| **Olhos na Escuridão** | Seis olhos ao redor da presa disparam um de cada vez, 8 cada | Sair da mira, ou estourar o olho com um golpe |
| **Adaga Curvada** | Vai em linha reta até 18 blocos e volta para a mão: 16 em cada passagem | Desviar duas vezes |
| **Pés Presos** | O chão vira piche por 5 s: quem corre não sai do lugar | Pular para fora |
| **Morte Falsa** | Finge que morreu e surge às costas da presa com um golpe de 30 | O olho continua aceso; no chão ele leva o dobro do dano |
| **Loucura** | Cada ferimento que ele causa aumenta o medo; com muito medo, a presa ouve cascos e vê Kakarekos que não existem e não machucam | Acertar golpes nele acalma, e o medo passa com o tempo |
| **Fragmentos de Sonho** | No Pesadelo Enigmático há três luzes brancas | Tocar as três acorda antes dos 30 s |

**O que mudou no que já existia:**

| | Antes | Agora |
|---|---|---|
| Golpes | 75 todos | garras 22, mordida 26, esmagar 30 |
| Laser | 15 por tick, sempre no alvo, até 1200 | 10 pulsos de 4 (40); segue a presa a 0,17 bloco por tick, para nas paredes e nos escudos e não empurra |
| Tornados | 100 cada | 30 cada |
| Dano no pesadelo | 5× | 1,5× |
| Clones | 4 a 7, com as habilidades dele | sempre 4, só golpes de 11 |
| Escolha das habilidades | sorteio | ordem fixa |
| Pesadelo | 10% de chance, 1,5 s de preparo | aos 60% e aos 25%, 2 s de preparo; um golpe nesse tempo o interrompe |
| Velocidade | 8,7 blocos por segundo | 8 |
| Combustível de Pesadelo | qualquer morte | só a de jogadores |

- **Clones com pista:** só o verdadeiro tem o olho aceso. Um golpe nele desfaz todos e o deixa descansando.
- **Morrer no pesadelo não custa nada:** os itens e a experiência voltam com quem acorda. Vale para o Pesadelo Enigmático e
  para o pesadelo após dormir.
- **Matar o Kakareko dentro do pesadelo:** a animação de morte toca inteira e a experiência vai para o jogador antes de ele voltar.
- **Configuração** (`ucdm-bosses.toml`, `kakareko`): `bite`, `slam`, `eye_laser`, `terror_storm`, `clone_blow`, `charge`,
  `curved_dagger`, `hypnosis`, `hypnosis_hold`, `endless_fall`, `lights_out`, `night_eye`, `tar_seconds`, `ambush`,
  `rest_seconds` e `nightmare_multiplier`. Configurações antigas com os números padrão são atualizadas sozinhas.
- **Texturas** do olho, da adaga, das luzes e dos clones: `Recursos/kakareko/gerar_textura_das_habilidades.py`. Os sons são os
  do próprio jogo, desacelerados, e a risada, o gemido e a morte dele.

## Rocket Tyrant: necromancia e energia negativa, e metais mais fracos — versão 0.97.0

> A ordem fixa, os descansos, os atordoamentos e os números desta seção (menos os das armaduras) foram desfeitos na **0.102.0**.

**Cinco habilidades novas**, todas com aviso, dano baixo e um jeito claro de escapar:

| Habilidade | O que faz | Como escapar |
|---|---|---|
| **Pulso Negativo** | Encolhe-se por 1 s e solta um anel rente ao chão, até 10 blocos: 8 de dano e empurrão | Pular |
| **Mãos da Cova** | O chão escurece sob o alvo por 1 s e mãos de mortos saem dali: 6 de dano e preso por 1,5 s | Sair do círculo |
| **Muralha de Ossos** | Um arco de costelas de 3 blocos sobe à frente dele por 6 s, antes da Necromancia | Contornar, ou quebrar (12 de dano por bloco) |
| **Oferenda** | Puxa a alma de um dos mortos por 2 s, que some, e se cura 25 | Matar esse morto antes: a cura falha e ele cansa |
| **Orbe Negativo** | Esfera lenta que persegue por 5 s: 10 de dano | Um golpe a devolve, e ela causa 25 nele |

**A ordem, sempre a mesma:**
- **Acima de metade da vida:** golpes → Pulso → Raio → Muralha → Necromancia → descanso.
- **Abaixo de metade:** golpes → Pulso → Mãos → Raio → Muralha → Necromancia → Oferenda → Orbe → descanso.
- A Muralha e a Necromancia são puladas enquanto restar algum morto de pé; a Oferenda, quando não há nenhum.
- **Raio da Absorção:** além do giro máximo de 1° por tick, ele agora acompanha o alvo a no máximo 0,17 bloco por tick. De
  longe, 1° ainda alcançava quem corria para o lado.
- **Configuração** (`ucdm-bosses.toml`, `rocket_tyrant`): `negative_pulse`, `grave_hands`, `grave_hands_hold`,
  `bone_wall_health`, `bone_wall_seconds`, `offering_heal`, `negative_orb` e `orb_return`.
- A textura das mãos e dos ossos é própria: `Recursos/boss_update/gerar_textura_das_habilidades.py`.

> As armas voltaram ao que eram na 0.102.0, e as armaduras têm números novos na **0.103.0**.

**Metais mais fracos**, para combinarem com os dois primeiros degraus da hierarquia (Bosses Comuns e Pentágono). O megânio e
a Lâmina da Extinção não mudaram.

| Metal | Espada / pá / picareta / machado | Usos | Eficiência | Encantabilidade |
|---|---|---|---|---|
| Adamantita | 15 → **12** / 10,5 / 10 / 14 | 5000 → **2800** | 25 → **16** | 18 → **16** |
| Platina e cobalto | 20 → **14** / 12,5 / 12 / 16 | 8000 → **3200** | 40 → **18** | 20 → **17** |
| Titânio | 30 → **16** / 13,5 / 13 / 18 | 12500 → **3600** | 80 → **20** | 22 → **18** |
| Tungstênio | 40 → **18** / 16,5 / 16 / 20 | 20000 → **4000** | 180 → **22** | 25 → **19** |
| Califórnio | 50 → **20** / 18,5 / 18 / 22 | 35000 → **4500** | 250 → **24** | 28 → **20** |
| Ultracarbono | 60 → **23** / 21,5 / 21 / 25 | 50000 → **5000** | 400 → **27** | 30 → **21** |
| Nióbio | 80 → **26** / 24,5 / 24 / 28 | 80000 → **6000** | 600 → **30** | 32 → **22** |

| Metal | Capacete / peitoral / calças / botas | Total | Resistência por peça | Repulsão por peça | Durabilidade |
|---|---|---|---|---|---|
| Adamantita | 4 / 10 / 8 / 4 | 34 → **26** | 5 → **3,5** | 0,15 → **0,1** | 50 → **42** |
| Platina e cobalto | 5 / 10 / 8 / 5 | 46 → **28** | 8 → **4** | 0,2 → **0,1** | 65 → **45** |
| Titânio | 5 / 11 / 8 / 5 | 69 → **29** | 10 → **4,5** | 0,25 → **0,1** | 75 → **48** |
| Tungstênio | 5 / 11 / 9 / 5 | 107 → **30** | 20 → **5** | 0,3 → **0,15** | 100 → **52** |
| Califórnio | 5 / 11 / 10 / 5 | 155 → **31** | 25 → **5** | 0,4 → **0,15** | 130 → **56** |
| Ultracarbono | 5 / 12 / 10 / 5 | 212 → **32** | 30 → **5,5** | 0,5 → **0,2** | 200 → **60** |
| Nióbio | 6 / 12 / 10 / 6 | 330 → **34** | 40 → **6** | 0,6 → **0,25** | 300 → **66** |

- **Arcos:** titânio 21 → **11**, tungstênio 28 → **13**, califórnio 35 → **14**, ultracarbono 42 → **16**, nióbio 56 → **18**
  (a descarga dele, que é metade, caiu de 28 para **9**). A encantabilidade acompanha a do metal; os usos ficaram.
- **Sabres:** Sauronyx 26 → **16** e Arkarnis 20 → **14**.
- **Peças já usadas não quebram:** o que estava mais gasto do que a durabilidade nova permite tem o desgaste convertido na mesma
  proporção (uma picareta de nióbio com 40.000 de 80.000 usos gastos fica com 3.000 de 6.000).

## Rocket Tyrant: luta planejada — versão 0.96.0

> A ordem fixa, os descansos, os atordoamentos e os números desta seção foram desfeitos na **0.102.0**.

Menos dano, nada de sorteio: a luta segue sempre a mesma ordem e tudo o que ele faz é avisado antes.

**A ordem:** três golpes → Raio da Absorção → Necromancia → 3 s de descanso (a hora de bater) → de novo. O Portal de
Sombra só entra se o alvo foge ou se esconde. Abaixo de metade da vida a ordem é a mesma, com avisos 20% mais curtos.

| | Antes | Agora |
|---|---|---|
| Golpe | 25, sem aviso | 14, 14 e 18, com 0,6 s, 0,6 s e 0,9 s de preparo |
| Raio da Absorção | 3 por tick (cerca de 183), sempre no alvo | 9 pulsos de 2 (18), 1 s de aviso e giro de 1° por tick |
| Cura do raio | tudo o que drena | metade |
| Escolha das habilidades | sorteio | ordem fixa |
| Portal | a partir de 14 blocos, sem aviso | a partir de 20; a saída abre 1 s antes e ele espera 1 s para atacar |
| Mortos | 4 a 8 de 17 tipos, +50% de dano, até 11 juntos | sempre 4 (zumbi, esqueleto, zumbi do deserto e aranha), sem bônus, só quando não resta nenhum |
| Doppelganger | até 8, com o dano inteiro da arma | 1 por luta, no máximo 10 de dano |

- **Cabeça torta:** o jogo nunca desfaz a inclinação lateral da cabeça de um modelo de jogador, e o tranco de cada golpe
  se somava para sempre. Agora toda articulação volta ao repouso antes de cada quadro.
- **Animações novas:** os três golpes, o raio carregado no quadril, a Necromancia puxada do chão, o descanso, a magia
  interrompida, a saída da rocha e a morte (cai de joelhos, estende os braços e é puxado para o próprio portal). Uma
  passa para a outra sem saltos.
- **Necromancia interrompida:** um golpe enquanto ele ergue os braços desfaz a magia e o deixa cansado na hora. Dano sem
  autor (veneno, fogo) não interrompe.
- **Mortos:** saem do chão em 1,5 s sem poder agir e não deixam itens nem experiência. Os que morreram perto dele
  continuam vindo primeiro.
- **Portal:** nada o atinge enquanto está afundado.
- **Saída da rocha:** ao romper o selo ele leva 2 s para sair, intocável e sem atacar.
- **Volta ao totem:** quem passa 5 s a mais de 48 blocos do totem, ou troca de dimensão, é deixado para trás. Ele dispensa
  os mortos, volta pelo portal e se cura 10% por segundo.
- **Hierarquia:** ele é o **Boss Comum**, o primeiro degrau. As regras universais passam a valer para ele: 0,5% da vida
  máxima do alvo a mais por acerto, e o teto de 3% por golpe contra armas que não são do UCDM.
- **Configuração** (`ucdm-bosses.toml`, `rocket_tyrant`): `heavy_blow`, `absorption_ray`, `absorption_heal_percent`,
  `raised_count`, `raised_health_percent`, `doppelganger_damage_cap`, `portal_distance`, `leash` e `rest_seconds`.
  Arquivos antigos passam sozinhos do golpe 25 para 14 e do raio 3 para 2; números que você mudou ficam.

## Escudos contra jatos, Bogaras mais justo e ícones dos ovos — versão 0.95.0

**Escudos param jatos e feixes por completo.** Antes o escudo segurava o dano, mas perdia tanta durabilidade quanto o golpe causaria (um laser de
chefe acabava com ele em 3 ticks), e o fogo, o gelo, o empurrão e a paralisia passavam. Agora, com o escudo erguido e virado para quem atira, não passa
nada, e ele perde **1 de durabilidade por acerto**: um escudo comum aguenta uns 17 segundos do pior feixe. De costas ou de lado, acerta normalmente.
- **Criaturas:** fogo do Fire Lurker, do Boongalong e do Shogalla, gelo do Ice Lurker e jato d'água do Turcrab.
- **Chefes:** Aerocolossus, Dryoskel, Electronite, Gaia, Kakareko, King Lurker, Lord Golem, Lushfiend, Made In Sauron, Monochromatic, Mothok, Nexus
  Drake e o drone dele, Penasyd, Pyrotitan, Rocket Tyrant, Saurophaganax, Scathrax e Xal'Thurion.
- **Resistência ao Fogo** barra 100% dos jatos de fogo (antes, metade nas criaturas), e **Sangue Frio** barra 100% dos de gelo. Couro continua cortando o gelo
  pela metade. Os jatos também não acendem mais o chão embaixo de quem está protegido deles. Bolas de fogo, explosões e mordidas seguem as regras de sempre. A regra inteira fica em `Jets.java`.

**Bogaras mais justo:**

| | Antes | Agora |
|---|---|---|
| Vida | 120 | **80** |
| Mordida | 16 | **11** |
| Choque | 6 e veneno | **3**, sem veneno |
| Paralisia | 2 s, de novo após 4 s | **1 s**, de novo só após **10 s** |
| Nadando | 13 blocos/s | **7 blocos/s** |
| Correndo | 7,6 blocos/s | **4 blocos/s** |
| Pausa entre mordidas | 0,2 s | **1 s** |
| Tempo para desviar da mordida | 0,15 s | **0,35 s** |
| Aviso das manchas antes do choque | 0,4 s | **0,8 s** |
| Alcance do choque na água | 4 blocos | **3 blocos** |
| Bando | até 2 por perto | **sempre sozinho**, nenhum outro a até 64 blocos |

O escudo também segura o choque inteiro (perde 4 de durabilidade). Encostar nele e a visão dele continuam iguais.

**Abacaxi que não dropava.** O FTB Ultimine, quando colhe com um clique, replanta tirando 1 fruto de **cada pilha** que cai. O abacaxi caía em duas pilhas
(1 e 1–2), e metade das vezes sobrava zero. **Repolho, pimenta e morango** tinham o mesmo problema, em cerca de 8% das colheitas. Agora os quatro caem numa pilha
só, com a mesma quantidade de antes, e sempre sobra pelo menos 1 fruto. O pé de abacaxi também entrou na lista do Ultimine de plantas que ele não colhe
com um clique simples: vale a colheita do mod, que não arranca o pé. Bananas e uvas não tinham o problema.

**Aba dos mobs em ordem alfabética**, e os **13 ovos dos ninhos** têm um ícone próprio no inventário e na mão, em vez do bloco: um ovo redondo com o desenho da
casca de cada um (`Recursos/ovos/gerar_icones_dos_ovos.py`). No mundo continuam iguais.

## Ice Lurker refeito — versão 0.94.0

O Ice Lurker foi refeito do zero no Blockbench a partir das imagens de referência: 123 cubos, 48 ossos e 16 animações novas.
Tudo está em `Recursos/ice_lurker`: `modelo.py`, `pintura.py`, `animacoes.py`, `construir_modelo.py` e o `ice_lurker.bbmodel`. O
modelo e as texturas originais continuam em `Recursos/monster7`.

Tem a mesma altura de antes, 3,6 blocos, e 6,9 de comprimento. Vida (110), dano (15), armadura (4) e velocidade (0,43) não mudaram.

- **Olhos vermelhos**, que sempre brilham no escuro. As cristas e a garganta só acendem durante o sopro.
- **Mordida de verdade:** a cabeça recua e dá o bote. O dano e o congelamento só saem quando a boca fecha, em quem estiver ali.
- **Garras (novas):** em quem está colado no peito dele, uma mão e depois a outra, 7 de dano cada, sem congelar.
- **Aviso do sopro:** a garganta e as cristas acendem em azul por **0,8 s**, do peito até a cabeça.
- **Sopro desviável:** sai de dentro da boca e vira devagar; correr em volta dele escapa. Continua com 3 de dano a cada 2 ticks, por 2 s,
  até 7 blocos.
- **Bando em turnos:** no máximo 2 sopram ao mesmo tempo na mesma presa.
- **Proteção contra o frio:** uma peça de armadura de couro ou a Poção de Sangue Frio corta o sopro pela metade.
- **Fraqueza a fogo:** leva 50% a mais de dano de fogo, e pegar fogo interrompe o sopro.
- **O sopro tem dono:** a vítima sabe quem a atacou e revida, e a morte conta para ele.
- **Escalada refeita:** a barriga colada na parede e as patas agarradas nela. Sobe atrás de quem está no alto e sopra pendurado.
- **Firme no gelo:** não escorrega e anda por cima da neve fofa.
- **Corpo inteiro leva dano:** cabeça, pescoço, tronco e abdômen.
- **Vida própria:** solta névoa pelas narinas, pisca, esfrega as mãos e se encolhe quando apanha. Ao morrer, desaba, enrola as patas,
  congela e se estilhaça.
- **Voz própria**, grave e gelada. Os sons são do Minecraft (assets da Mojang) em outro tom: urso-polar, devastador, hoglin, breeze,
  neve fofa, dano de congelamento e vidro.
- **Bomba de Gelo (nova):** 1 Escama Congelada + 1 bola de neve + 1 pólvora fazem 2. Arremessada, estoura e, por 5 s, congela e deixa lento
  tudo a até 3 blocos, com 4 de dano. Pega quem a jogou também. Paredes protegem, e couro ou Sangue Frio cortam o dano pela metade e barram o resto.
- **Drops:** não derruba mais carne podre. Gelo, bolas de neve e Escamas Congeladas continuam.
- O ovo gerador e o filhote foram redesenhados, e os textos do Guia e do Banco de Dados, corrigidos.
- Testes: `IceLurkerGameTests`.

**Correção no Flighter:** cansado e encostado numa parede, ele podia ficar preso no teto sem conseguir pousar para dormir. Agora ele se
pendura onde o corpo cabe.

## Arvoris refeito — versão 0.93.0

O Arvoris foi refeito do zero no Blockbench a partir das imagens de referência: 126 cubos, 61 ossos e 21 animações novas.
Tudo está em `Recursos/arvoris`: `modelo.py`, `pintura.py`, `animacoes.py`, `construir_modelo.py` e o `arvoris.bbmodel`. O
modelo e as texturas originais continuam em `Recursos/monster3`.

Mede 2,2 blocos até a ponta dos chifres e 3,2 de comprimento. Vida, dano e velocidade são os mesmos.

- **Vira moita:** encolhe-se no mato, arrepia as folhas e quase fecha os olhos, que param de brilhar. Os animais não o percebem.
- **O esconderijo funciona:** espera parado até a presa chegar a 14 blocos, e só então salta. Antes, quase nunca acontecia.
- **Salto de emboscada refeito:** cai com as garras em cima da presa: 8 de dano e **Lentidão IV por 2,5 s**. Só salta se houver
  espaço, sem galhos nem paredes no caminho.
- **Mordida:** o dano sai quando a boca fecha, embaixo, longe ou no alto, conforme a presa.
- **Garra-foice (nova):** um chute com a garra erguida em quem está colado nele, 6 de dano.
- **Investida refeita:** entre 4 e 10 blocos ele abaixa a cabeça e corre em linha reta, soltando folhas. Dá 6 de dano e um empurrão em
  todos no caminho, e para em paredes e penhascos.
- **Caça em bando:** cercam a presa, e só metade do bando ataca de cada vez.
- **Medo do Arkarnis com animação:** foge com as folhas murchas e a cauda baixa.
- **Anda e corre** com passos leves e rápidos, com as folhas balançando.
- **Corpo inteiro leva dano:** cabeça, pescoço, tronco e cauda. Os chifres e as folhas não contam.
- Pisca, respira, fareja, sacode as folhas, encolhe quando leva dano e tem uma morte própria, em que as folhas caem.
- **Voz própria**, rouca, com farfalhar de folhas. Os sons são do Minecraft (assets da Mojang) em outro tom: devastador, urso-polar,
  phantom, folhas de azaleia, grama, evocador e maça.
- **Filhotes melhores:** cabeça grande e chifres pequenos, comem da mão e sentam de verdade. Três em cada dez bandos já aparecem com um.
- **Também nasce nas selvas**, além das florestas e bosques.
- **Ninho de Arvoris (novo):** uma clareira com um tronco enorme caído, 3 **ovos de Arvoris** e 2 baús com frango cru. Três adultos
  escondidos como moitas e um filhote o guardam; não há geradores. `/ucdm locate arvoris_nest` acha um.
- **O que sai do ovo dele** é um filhote comum de Arvoris, que pode ser domesticado. Os já domesticados não atacam quem pega um ovo.
- O ovo gerador foi redesenhado com as cores da imagem, e os textos do Guia e do Banco de Dados, corrigidos.
- O ninho só vale para chunks novos. Testes: `ArvorisGameTests`.

## Arkarnis refeito — versão 0.92.0

O Arkarnis foi refeito do zero no Blockbench a partir das imagens de referência: 223 cubos, 58 ossos e 20 animações novas.
Tudo está em `Recursos/arkarnis`: `modelo.py`, `pintura.py`, `animacoes.py`, `construir_modelo.py`, `gerar_itens.py` e o
`arkarnis.bbmodel`. O modelo e as texturas originais continuam em `Recursos/monster3`.

Mede 5,5 blocos até a ponta dos chifres e 5,7 de comprimento. Vida, dano, velocidade e onde aparece são os mesmos.

- **Congela quando você olha:** a mais de 9 blocos da presa ele fica translúcido e avança. Se alguém olhar para ele, para; quando
  desviam o olhar, volta a andar. Encarado por uns 5 segundos, pode perder a paciência e investir.
- **Postura de caça:** anda rente ao chão, devagar e sem ruído, só com os olhos acesos.
- **Revelação:** a 7 blocos ele ergue o corpo, abre a boca vermelha e ruge. É esse rugido que espanta os animais. Ser ferido também o
  revela.
- **Mordida:** arma o bote e o dano sai quando a boca fecha, embaixo, longe ou no alto, conforme a presa. Continua aplicando
  **Murchar II e Fraqueza II**.
- **Investida sônica refeita:** entre 8 e 20 blocos ele agacha por 0,8 s, com as rachaduras do pescoço e das costelas acesas, e
  dispara em linha reta. Fere como a mordida e empurra todos no caminho. As rachaduras só acendem nela.
- **A investida tem consequência:** se bater numa parede, fica **tonto por 2 segundos**. E ele não se joga mais de penhascos.
- **Garras (novas):** dois golpes rápidos, de metade do dano cada, em quem está colado nele. Não aplicam Murchar.
- **Rabada (nova):** quem fica atrás leva 7,2 de dano e é jogado longe.
- **Anda e corre** com passos pesados, a cauda equilibrando e os braços soltos.
- **Corpo inteiro leva dano:** cabeça, pescoço, tronco e cauda. Os chifres e os espinhos não contam.
- Fica de boca fechada quando está calmo. Pisca, respira, fareja, encolhe quando leva dano e tem uma morte própria, em que o vermelho
  se apaga.
- **Voz própria**, grave e rouca. Os sons são do Minecraft (assets da Mojang) em outro tom: warden, devastador, phantom, cabra,
  evocador e maça.
- **Poção da Espreita (nova):** a Pele de Arkarnis, numa Poção Estranha, dá 3 minutos (8 com redstone) de corpo **translúcido**, e os
  monstros só notam o jogador à **metade da distância**. Ferir alguém desfaz o efeito. A armadura e o que está na mão continuam
  visíveis.
- **Ovos de Arkarnis (novos):** 4 na Cripta de Ossos, ao lado do crânio, que chocam como os dos outros ninhos. O resto da cripta não
  mudou.
- O ovo gerador foi redesenhado com as cores da imagem, e os textos do Guia e do Banco de Dados, corrigidos: a investida é de 8 a 20
  blocos, não de 6.
- Só vale para criptas em chunks novos. Testes: `ArkarnisGameTests`.

## Sauronyx refeito e Rusted — versão 0.91.0

O Sauronyx foi refeito do zero no Blockbench a partir das imagens de referência: 165 cubos, 73 ossos e 18 animações novas. O
marrom, que era só uma cor dele, virou uma criatura própria, o **Rusted**. Tudo está em `Recursos/sauronyx`: `modelo.py`,
`pintura.py`, `animacoes.py`, `construir_modelo.py`, `gerar_neon.py` e o `sauronyx.bbmodel`. Os modelos e as texturas
originais continuam em `Recursos/monster8`.

Mede 9,1 blocos até a ponta dos espinhos e 15,8 de comprimento, como antes. Vida, dano, velocidade e veneno são os mesmos, e o
Rusted é exatamente tão forte quanto ele.

- **Mordida:** arma o bote e o dano sai quando a boca fecha, embaixo, longe ou no alto, conforme a presa.
- **Garras (novas):** dois golpes rápidos (12,5 cada) em quem está bem no peito dele.
- **Rabada (nova):** quem tenta bater por trás leva 15 de dano e voa.
- **Cusparada termojurássica (nova):** a papada incha e brilha por 0,9 s, e ele cospe neon **onde a presa está naquela hora**:
  12,5 de dano, veneno e uma **poça que envenena por 6 s**. Quem continua andando escapa.
- **Cabeçada refeita:** abaixa a cabeça, avisa por 0,9 s e avança. Todos à frente levam 25 de dano, **sem veneno**, e são
  empurrados; na parede fica **um buraco do tamanho do corpo**. Só quebra blocos tão fracos quanto pedregulho ou mais:
  **ardósia-abissal, metal e obsidiana o seguram**. Não quebra baús nem outros blocos com conteúdo.
- **Rugido de caça:** ao ver a presa ele ruge, e os espinhos se acendem do pescoço à cauda. O neon brilha fraco o tempo todo e forte
  quando ele ruge ou cospe.
- **Anda e corre como um terópode**, com passos pesados, a cauda equilibrando e a cabeça firme.
- **Corpo inteiro leva dano:** cabeça, boca, papada, pescoço, tronco e cauda. Os espinhos não contam.
- Pisca, respira, fareja, encolhe quando leva dano e tem uma morte própria, em que o neon se apaga.
- **Voz própria**, grave e rouca. Os sons são do Minecraft (assets da Mojang) em outro tom: devastador, dragão, warden, hoglin, breeze,
  phantom, lhama, slime, cabra e evocador.
- **Rusted:** tem ovo gerador, página no Guia e no Banco de Dados e cospe neon laranja. Os dois não se atacam e protegem os ovos um do
  outro. Os marrons de mundos antigos viram Rusteds sozinhos.
- **Onde aparecem:** só Sauronyx nas selvas; nas planícies, 9 Sauronyx para cada Rusted; nos **desertos** (novo), 9 Rusteds para cada
  Sauronyx.
- **Ninho de Rusted (novo):** o mesmo ninho, de madeira seca, areia e arenito, nos desertos, com 3 **ovos de Rusted** e poças de
  **neon laranja** (`rusted_neon`), que também se leva em balde. `/ucdm locate rusted_nest` acha um.
- Os ovos geradores e os ovos dos ninhos foram redesenhados com as cores das imagens, e os textos do Guia e do Banco de Dados,
  corrigidos: eles mandavam se abrigar atrás de pedra, que ele quebra.

## Boongalong refeito — versão 0.90.0

O Boongalong foi refeito do zero no Blockbench a partir das imagens de referência: 87 cubos, 36 ossos e 18 animações novas.
Tudo está em `Recursos/boongalong`: `modelo.py`, `pintura.py`, `animacoes.py`, `construir_modelo.py` e o `boongalong.bbmodel`.
O modelo e a textura originais continuam em `Recursos/monster7`.

Mede 2,6 blocos até a ponta da vela e 4,6 de comprimento, como antes. Vida, dano, velocidade e onde aparece são os mesmos.

- **Mordida:** o dano sai quando a boca fecha, embaixo, longe ou no alto, conforme a presa.
- **Jato de fogo com aviso:** a vela acende da base às pontas por 0,8 s. O fogo sai de **dentro da boca** e **gira devagar**: quem
  corre em volta dele escapa. O dano por acerto é o de antes, paredes barram o jato e **Resistência ao Fogo corta o dano pela
  metade**.
- **Investida (nova):** raspa o chão, baixa as presas e corre em linha reta, de 4,5 a 12 blocos. Quem ele pega leva 10 de dano e é
  jogado para o alto; quem sai da frente o vê passar.
- **Emboscada na lava (nova):** com a presa em terra, ele nada **só com a vela de fora** e salta até 9 blocos em quem está na
  margem, com o mesmo dano da mordida.
- **Em grupo, só um cospe por vez.** Os outros cercam a presa, cada um por um lado.
- **Nada de verdade na lava**, remando com as patas e a cauda, e sai sozinho pela borda. Em terra, anda ondulando como um lagarto.
- **Corpo inteiro leva dano:** cabeça, pescoço, tronco e cauda. A vela não conta.
- Fica de boca fechada quando está calmo. Pisca, respira, abre a vela ao ver a presa, encolhe quando leva dano e tem uma morte
  própria, em que a vela se apaga. Os olhos brilham no escuro.
- **Voz própria**, de resmungos graves e roucos. Os sons são do Minecraft (assets da Mojang) em outro tom: camelo, urso-polar,
  sniffer, devastador, hoglin, blaze, sapo e cabra.
- **Poção de Salamandra (nova):** a Escama Rosa, numa Poção Estranha, dá 3 minutos (8 com redstone) de **nado rápido na lava, na
  direção em que se olha, e visão através dela**. Sozinha **não protege do fogo**: combine com Resistência ao Fogo. A escama
  continua servindo para a Upscale.
- O ovo gerador e o ovo da Ponte de Basalto foram redesenhados, e os textos do Guia e do Banco de Dados, corrigidos: Resistência
  ao Fogo ajuda, mas não é obrigatória.
- **Correção no Tattletoad pescador:** em lagos grandes ele desistia no meio do caminho até o lugar de pescar. Agora chega lá.

## Jumpy Lurker refeito — versão 0.89.0

O Jumpy Lurker foi refeito do zero no Blockbench a partir das imagens de referência: 109 cubos, 46 ossos e 16 animações
novas. Tudo está em `Recursos/jumpy_lurker`: `modelo.py`, `pintura.py`, `animacoes.py`, `construir_modelo.py` e o
`jumpy_lurker.bbmodel`. O modelo e a textura originais continuam em `Recursos`.

Mede 1,7 bloco de altura e 2,9 de comprimento, como antes. Vida, dano, velocidade e armadura são os mesmos.

- **Bote certeiro:** agacha por meio segundo e salta de 4 a 16 blocos, caindo **onde a presa estava quando ele saiu do
  chão**: quem dá um passo para o lado escapa. Quanto mais longe, mais alto; sob um teto, salta mais baixo. Se há uma parede
  no caminho, não salta.
- **O bote acerta:** cai com as garras e os dentes, com o mesmo dano (7) e o mesmo Veneno da mordida.
- **Mordida:** o dano sai quando a boca fecha, embaixo, longe ou no alto, conforme a presa. Depois dela ele **pula para
  trás** e prepara o próximo bote. Não pula para dentro de paredes, líquidos ou abismos.
- **Cuspe:** o papo enche e brilha por 0,6 s, e o veneno sai de dentro da boca.
- **Em bando, um ataca por vez.** Os outros rodeiam a presa e cospem, e só mordem quem chega muito perto.
- **Corre aos pulos** atrás da presa; calmo, anda como uma aranha.
- **Escala de verdade:** barriga encostada na parede e pés nos blocos. De lá, cospe e dá o bote.
- **Corpo inteiro leva dano:** cabeça, pescoço, peito e abdômen.
- Pisca, inclina a cabeça, o abdômen pulsa, reage a dano, amortece as quedas e tem uma morte própria: um último pulo, em que
  cai de costas e encolhe as patas.
- **Voz própria**, de rosnados curtos e roucos. O "boing" enviado pelo autor continua no bote e, mais baixo, no pulo para
  trás. Os outros sons são do Minecraft (assets da Mojang) em outro tom: hoglin, urso-polar, devastador, slime, lhama e aranha.
- **Ovo de Jumpy Lurker:** três em cada Ninho de Lurkers novo. O filhote já anda aos pulos.
- **Tendão de Jumpy Lurker:** cai dele (0 ou 1, mais com Pilhagem) e, com uma Poção Estranha, prepara a **Poção de Salto**,
  sem precisar de pé de coelho.

## Flighter refeito — versão 0.88.0

O Flighter foi refeito do zero no Blockbench a partir das imagens de referência: 85 cubos, 31 ossos e 20 animações novas.
Tudo está em `Recursos/flighter`: `modelo.py`, `pintura.py`, `animacoes.py`, `construir_modelo.py` e o `flighter.bbmodel`.
O modelo e a textura originais continuam em `Recursos/monster3`.

Tem 5,25 blocos de envergadura, como antes. Vida, dano, velocidades, fôlego e roubo de vida são os mesmos.

- **Rasante:** para no ar, abre a boca, joga as asas para trás e mergulha em **linha reta**. Mira por 0,5 s, trava a
  direção e mergulha 0,2 s depois: quem sai da frente escapa, e ele passa direto e sobe de novo.
- **Mordida:** as presas se cravam quando a boca fecha, no rasante e no chão. O dano e a cura saem nessa hora, com o sangue
  subindo para a boca. No chão, ele estica o pescoço para baixo ou para cima, conforme a altura da presa.
- **Golpe de asas:** ergue o corpo, abre as duas asas e atinge quem está na frente quando elas se fecham.
- **Caverna baixa:** com menos de 5 blocos livres acima da presa, pousa e luta a pé (antes voava até cansar, sem atacar).
  Ao circular, não atravessa mais o caminho das paredes: encurta a volta ou muda de sentido.
- **Voo:** bate as asas para subir, plana, se inclina nas curvas e tem decolagem e pouso próprios.
- **No chão** anda como um morcego, nos pés e nos punhos das asas. **Dorme** pendurado pelos pés, embrulhado nas asas.
- **Corpo inteiro leva dano:** cabeça, pescoço, tronco, barriga e cauda. As asas não contam.
- Orelhas que se mexem, olhos que brilham, reação a dano e uma morte em que despenca girando e bate no chão.
- **Voz própria**, grave e rouca. Os sons são do Minecraft (assets da Mojang) em outro tom: urso-polar, Ender Dragon,
  phantom, devastador e hoglin.
- **Ovo de Flighter:** três no sótão de cada Moinho Abandonado novo. O filhote tem proporções de bebê.
- **Asas de Flighter:** um planador para usar antes do End, com 7 Fragmentos de Asa e 1 couro. Planam como o élitro, mas
  foguetes não as empurram. Duram 3 minutos de voo (o élitro dura 7) e se consertam com Fragmentos de Asa. Aceitam os mesmos
  encantamentos do élitro.

## Grim Lurker refeito — versão 0.87.0

O Grim Lurker foi refeito do zero no Blockbench a partir das imagens de referência: 132 cubos, 50 ossos e 17 animações
novas. Tudo está em `Recursos/grim_lurker`: `modelo.py`, `pintura.py`, `animacoes.py`, `construir_modelo.py` e o
`grim_lurker.bbmodel`. O modelo e a textura originais continuam em `Recursos`.

Tem 4,0 blocos até a ponta dos chifres e 6,1 de comprimento. Vida, dano, velocidade e armadura são os de antes.

- **Espreita:** a mais de 9 blocos e sem ser visto, vem abaixado, devagar e em silêncio. Dispara quando a presa olha para
  ele por um instante, quando é ferido ou quando chega a 5,5 blocos.
- **Mordida:** recua a cabeça e dá o bote para perto, para longe ou para cima. Os 14 de dano e o Veneno II (7 s) saem
  quando a boca fecha, em quem estiver entre os dentes.
- **Garras:** em quem está debaixo do peito, rasga com uma mão e depois com a outra: 7 de dano cada, sem veneno.
- **Cuspe:** entre 5 e 20 blocos, a garganta incha, brilha e pinga por 0,8 s, e o jato sai de dentro da boca. 6 de dano e
  Veneno II por 8 s; recarga de 4 a 6 s.
- **Escalada:** sobe de barriga na parede, com as patas nos blocos, e cospe pendurado nela. Vai atrás de quem estiver na
  beirada de um muro (o Fire Lurker parava embaixo no mesmo caso, e foi corrigido junto).
- **Corpo inteiro leva dano:** cabeça, pescoço, peito e abdômen.
- Olhos que brilham sempre, abdômen que pulsa, reação a dano, pouso de queda e uma morte em que encolhe as patas como uma aranha.
- **Voz própria** para dor, morte, bote, mordida, garras, cuspe e passos. O rosnado é o mesmo. Os sons novos são do
  Minecraft (assets da Mojang) em tom mais grave: zoglin, hoglin, urso-polar, devastador, slime, lhama e aranha.
- **Ovo de Grim Lurker:** quatro em cada Ninho de Lurkers novo, entre os geradores. O filhote tem proporções de bebê.
- **Botas de Lurker:** 4 Couros de Lurker na forma de botas; protegem como as de ferro (2). Andar contra uma parede sobe
  por ela, na velocidade de uma escada; agachar segura na parede. Modelo e textura em `gerar_itens.py`.

**Também nesta versão:** o Megaloraptor e o Ultravenator trocaram os guinchos de raposa por rosnados de devastador e de
Ender Dragon, e as garras, a carga do dash e o rugido ficaram mais graves (assets da Mojang em outro tom).

## Megaloraptor refeito e Ultravenator — versão 0.86.0

O Megaloraptor foi refeito do zero no Blockbench a partir das imagens de referência, e ganhou uma variante vermelha: o
**Ultravenator**. São um modelo só (132 cubos, 61 ossos), duas peles e 21 animações novas. Tudo está em
`Recursos/megaloraptor`: `modelo.py`, `pintura.py`, `animacoes.py`, `construir_modelo.py` e o `megaloraptor.bbmodel`. O
modelo e a textura originais continuam em `Recursos/monster7`.

| | Megaloraptor | Ultravenator |
| --- | --- | --- |
| Vida / dano / velocidade | 50 / 9 / 0,47 | 120 / 14 / 0,5 |
| Explosão do dash | 25 num raio de 3,5 blocos | 35 num raio de 4,5 blocos |
| Tamanho desenhado | 2,4 blocos até a crista, 4,7 de comprimento | 30% maior: 3,1 e 6,1 blocos |
| Onde vive | Planícies e pradarias, à noite (1 a 2) | Savanas e terras áridas, à noite, sozinho e raro; às vezes nas planícies, com dois Megaloraptors |
| Drops | Carne crua, ossos e, às vezes, meganium | Os mesmos em dobro, e meganium quase sempre |

**Os dois:**
- **Energia:** listras, espinhos e olhos brilham o tempo todo e enfraquecem conforme a vida baixa. Na morte, apagam.
- **Mordida e garras** alternadas, correndo ao lado da presa. O dano sai quando a boca fecha ou a garra passa.
- **Dash:** de 6 a 14 blocos, agacha, eriça os espinhos, as listras acendem e ele dispara. A energia explode no primeiro
  que ele atingir ou numa parede. Quem tem algo sólido na frente não é ferido, nem os outros raptores.
- **Errou, pagou:** se não acerta ninguém, derrapa cravando as garras e fica aberto por 1 segundo.
- **Caça em dupla:** um encara a presa enquanto o outro dá a volta e dispara pelo lado oposto. Os dois se chamam, e quem
  acha a presa avisa o outro.
- Caixas de acerto na cabeça, no pescoço, no peito e na cauda; pouso de queda alta; reação a dano; vozes próprias.
- O **filhote** que sai do ovo tem proporções de bebê: cabeça grande, cauda curta e tocos de espinhos.

**Só o Ultravenator:**
- **Dash em cadeia:** até 8 seguidos, enquanto houver por perto um alvo em que ele ainda não foi. Depois de uma cadeia,
  fica 2 segundos sem fôlego.
- **Rastro instável:** o dash deixa no chão um risco de energia, que explode em sequência 1 segundo depois (8 de dano).
- **Rugido de líder:** ao começar uma briga com um jogador, ou com Megaloraptors por perto, chama os que estiverem a até
  32 blocos. Por meio minuto eles caçam com ele e recarregam o dash na metade do tempo.
- **Sobrecarga:** abaixo de 30% da vida as listras ficam douradas e ele ataca 40% mais rápido. Se morrer assim, pisca por
  1,5 segundo e explode.
- **Ovo vermelho:** cada ovo de um Ninho de Megaloraptor novo tem uma chance em 16 de ser dele. As duas espécies defendem
  os ovos uma da outra.

**Também nesta versão:**
- **Ovos dos monstros:** todos são agora um cubo só, um pouco mais alto do que largo, como o ovo de tartaruga, e tanto
  maior quanto maior o bicho. Texturas e modelos saem de `Recursos/ovos/gerar_ovos_de_bloco.py`.
- **Ovos geradores** redesenhados para 23 criaturas já refeitas que ainda tinham o ovo antigo, mais o do Ultravenator
  (`Recursos/ovos/gerar_ovos.py`): cada ovo é a cara do bicho.
- **Cristal verde** na família da ametista (`Recursos/cristais`). O aglomerado solta 4 **Fragmentos de Cristal Verde** com a
  picareta (2 sem ela) e só sai inteiro com toque de seda. Quatro fragmentos fazem um bloco, e um bloco faz 1 aglomerado
  (eram 4, o que agora multiplicaria cristais).
- **Barco** e **Barco com Baú de Bananeira:** 5 tábuas, e o barco com um baú. As texturas são as do carvalho, da Mojang,
  nas cores da tábua de bananeira (`Recursos/barco_de_banana`).
- **Quitina Roxa** e **Chifre Nasal de Gigahorn** desenhados do zero (`Recursos/materiais`), e a carne de Turcrab assada bem
  mais escura que a crua.

**Sons:** todos do Minecraft (assets da Mojang), com tom ajustado: raposa, urso-polar, hoglin, ravager, phantom, breeze,
carga de vento e tridente.

## Megahorn refeito — versão 0.85.0

Continuação da Operação Retcon. O Megahorn foi refeito do zero, no Blockbench, a partir das imagens de referência do autor
(`Recursos/megahorn/referencia.png` e `referencia_tres_quartos.png`): modelo, textura, 35 animações, golpes, voo, sons e dois itens novos.
Os atributos não mudaram (240 de vida, 50 de dano, 10 de armadura, velocidade 0,4). Mede 3,5 blocos até a ponta do chifre; a colisão é de
1,2 × 2,75, e cabeça, chifre, peito e punhos têm caixas de acerto próprias.

- **Golpes de verdade:** soco direito, soco esquerdo, martelada com os dois punhos (acerta quem está em volta do impacto) e corte com a lâmina do
  antebraço (acerta todos à frente). O dano só sai no impacto.
- **Punho-foguete:** o punho do próprio modelo se solta e voa. O braço fica soltando fumaça por 2,5 segundos, até nascer outro.
- **Rajada de Socos:** firma os pés, os punhos soltam fumaça por 0,5 s e vêm **20 socos em 2 s**, de **6 de dano** cada, ignorando o tempo de
  invulnerabilidade. O último arremessa. Ele quase não vira durante a rajada: dá para sair pelo lado. Recarga de 12 s. Só um Megahorn por vez usa a
  Rajada no mesmo alvo, e nunca de punho perdido ou voando.
- **Contragolpe (parry):** depois de levar **3 golpes corpo a corpo em 3 s**, cruza as lâminas por **1 s**. Um golpe direto pela frente nesse tempo é
  bloqueado por inteiro: **metade do dano volta (no máximo 25)**, quem bateu é empurrado, a arma fica 1,5 s sem bater e ele emenda um corte.
  - Só no chão, de frente para quem bate, com os dois punhos e sem estar no meio de outro golpe. A guarda leva 6 s para voltar.
  - Golpes pelos lados e pelas costas entram, e projéteis também. Um **machado quebra a guarda** e o atordoa por 2 s.
  - Se ninguém bater, ele baixa os braços e fica meio segundo aberto.
- **Nuvem de Veneno:** infla o peito e sopra pelo espinho da base do chifre. A nuvem sai pequena dali, avança e se espalha até 4 blocos do centro.
- **Voo de besouro:** agacha, abre os élitros e salta; no ar o corpo se inclina e as membranas batem; ao pousar, crava os pés e levanta poeira.
  No chão os élitros ficam fechados.
- **Esquiva honesta:** os 20% só valem quando ele realmente se desloca. Sem espaço, no intervalo entre esquivas ou no meio da guarda, o golpe acerta.
- **Abre caminho sem parar:** socos rápidos, um braço de cada vez, andando ou voando.
- **Guarda do King Lurker:** ao chegar ao posto, bate o punho no peito e fica de sentinela. O posto agora é **salvo com o mundo**.
- **Fusão encenada:** o corpo se monta peça por peça e, no último segundo, treme e racha antes de virar enxame de novo.
- **Sons novos:** passos, soco, corte, lâminas, decolagem, pouso, estalo da carapaça e morte.
- **Drops:** 3 a 6 **Quitinas Roxas** (o Gigahorn dá de 1 a 3), que agora **consertam élitros na bigorna** (um quarto da durabilidade cada, como a
  membrana de phantom), e a **Glândula Propulsora** (20% de chance, mais com Pilhagem).
- **Foguete Violeta:** uma Glândula, 2 papéis e 2 pólvoras fazem 6. Impulsiona o voo com élitros pelo **dobro do tempo** do melhor foguete comum.
- 13 gametests novos, em `MegahornGameTests`.

Os sons novos são sons do jogo base (devastador, golem de ferro, warden, breeze, dragão, escudo, tridente, bigorna, ossos, tartaruga e aranha) em outro
tom; os de antes continuam. Modelo, texturas, animações e ícones são próprios. O modelo e a textura antigos continuam em `Recursos`.

## Bananossauro refeito — versão 0.84.0

Continuação da Operação Retcon. O Bananossauro foi refeito do zero, no Blockbench, a partir das imagens de referência do autor
(`Recursos/bananosaurus/referencia.png` e `referencia_tres_quartos.png`): modelo, textura, 23 animações, golpes, descanso, nado, sons e um drop novo.
Vida (150), dano (20; 14 na varrida), velocidade (0,3) e regeneração (5 por segundo) não mudaram. Mede cerca de 11,8 blocos de comprimento por 6,5
de altura, e as caixas de acerto acompanham cabeça, pescoço, corpo e cauda.

- **Mordida de verdade:** ele recua o pescoço, dá o bote, e o dano só sai quando a boca fecha.
- **Varrida sincronizada:** a cauda acerta cada um na hora em que passa por ele, levantando areia ou água. Usa quando está cercado ou tem alguém atrás.
- **Rugido com corpo:** firma as patas, abre a vela e ruge ao ser provocado. Os animais em até 16 blocos fogem.
- **Vela viva:** as bananas das costas se abrem na briga e se fecham no descanso. Enquanto ele se cura, um brilho verde corre por elas.
- **Banana passada:** com fogo, a pele ganha manchas marrons, a vela murcha e a cura para, até 5 segundos depois de o fogo apagar.
- **Preguiça:** procura a beira do mar de verdade (não uma poça), deita virado para ele, boceja e balança a cauda. À noite, dorme e ronca.
- **Nado de espinossauro:** corpo baixo, só a vela, o dorso e o focinho para fora. De vez em quando mergulha atrás de peixes.
- **Suborno:** três bananas jogadas perto dele (até 12 blocos) fazem com que ele coma e perdoe quem o provocou. Nos 3 segundos depois de um golpe de
  jogador, ele está bravo demais para olhar para elas.
- **Voz própria:** rugido, resmungo, bocejo, ronco, dor e morte só dele.
- **Espinho da Vela** (15% de chance, mais com Pilhagem): com uma banana, um balde de leite e um frasco de vidro, faz a **Vitamina de Banana**, que
  regenera 1 de vida por segundo durante 1 minuto. Se quem bebeu pegar fogo, a cura para, até 5 segundos depois de o fogo apagar.
- **Texto do Killer Kazuo** corrigido no Banco de Dados: dizia que os dois dividem a selva, mas o Bananossauro vive nas praias.
- 9 gametests novos, em `BananosaurusGameTests`.

Os sons novos são sons do jogo base (camelo, hoglin, warden, devastador, raposa e sniffer) em outro tom. Modelo, texturas, animações e ícones são
próprios. O modelo e a textura antigos continuam em `Recursos/monster3`.

### Correção — versão 0.84.1

- O Bananossauro perdoa de verdade depois do suborno: antes ele largava o alvo e voltava a atacar no instante seguinte.
- Sem banana no chão, ele para de comer; antes podia repetir a mordida para sempre. Também desiste de uma banana que a boca não alcança.
- O rugido espanta sempre os animais em volta: às vezes um deles não achava caminho e ficava parado.

## Xal'Thurion refeito — versão 0.83.0

Continuação da Operação Retcon. O Xal'Thurion foi refeito do zero, no Blockbench, a partir das imagens de referência do autor
(`Recursos/xalthurion/referencia.png` e `referencia_tres_quartos.png`): modelo, textura, 30 animações, golpes, habilidades, chegada, morte e sons.
Vida (2600), dano (280), armadura (20), velocidade (0,45) e regeneração (10 por segundo) não mudaram. Mede cerca de 12,4 blocos até a ponta dos
chifres e 9 de comprimento.

**Corpo**

- **Cinco golpes de verdade:** martelada com os braços de cima, gancho com os de baixo, empinada com pisão, coice e chicotada da cauda. Só ferem quando acertam.
- **Andar de centauro:** passo, trote e galope, com o tronco balançando. Ele vira o corpo aos poucos.
- **Área de acerto por partes:** cabeça, tronco, corpo e cauda.
- **Boca de verdade:** fechada é igual à da imagem; ao rir e urrar, o queixo abre e mostra os dentes.

**Habilidades melhoradas**

- **Raio da Morte:** um feixe por olho aberto, que persegue com atraso. Correr de lado escapa.
- **Salto Temporal:** deixa uma silhueta dourada onde estava e, às vezes, volta no tempo para ela.
- **Explosão Demoníaca:** as tatuagens acendem das patas aos chifres, marcando o tempo. Paredes protegem.
- **Telecinese:** também arranca pedras e árvores, segura flechas no ar e as devolve. Agachar 5 vezes solta você.
- **Pentágono:** cinco velas ficam nas pontas da estrela; apagar todas antes do fim cancela o demônio. Quando ele se desfaz, o que deixou no terreno some junto.
- **Destrinchar:** quatro cortes, um de cada braço, cada um avisado por um fio dourado.

**Habilidades novas**

- **Seis Olhos:** cada olho acertado se fecha por 30 s, com um feixe a menos. Com os seis fechados ele fica cego e atordoado.
- **Quatro Mãos:** um raio de cada palma, em X, girando rente ao chão. Ande junto com o vão.
- **Peso da Mente:** esmaga uma área marcada. Lá dentro ninguém pula, e o chão afunda.
- **Controle Mental:** um fio dourado liga o chifre direito a você e inverte seus controles por 4 s. Acertar o chifre corta o fio.
- **Riso do Terror:** quem ouve causa 35% menos dano e escuta passos falsos por até 20 s, ou até alguém acertar um golpe nele.
- **Avatar Humano:** some em fumaça e se mistura a aldeões falsos. O verdadeiro tem sombra de chifres: acerte-o e ele cai atordoado.
- **Correntes do selo, abaixo de 50% de vida:** brotam do chão e o prendem por uns 5 s, em que ele sofre 50% mais dano. Depois ele as arrebenta e fica 15% mais rápido.
- **Os Cinco Sinais, abaixo de 30%, uma vez por luta:** um pentagrama gigante em que cada ponta solta o poder de um demônio: tornado (Kakareko), laser
  dourado (Penasyd), espetos de sangue (Scathrax), veneno (Dryoskel) e gelo (Vankyu).

**Chegada, morte e extras**

- **Invocação encenada:** o Livro Proibido continua igual. As páginas voam, um humano comum surge sorrindo e Xal'Thurion rasga o disfarce.
- **Morte própria:** as correntes o arrastam de volta para a Sexta Dimensão.
- Ovo, chifre, barra de chefe, ícones de efeito e textos refeitos. A risada enviada pelo autor continua a mesma.
- **Danos novos** em `ucdm-bosses.toml`, seção `xalthurion`: `palm_rays`, `mind_weight`, `thrown` e `sign_tornado`, `sign_laser`, `sign_stakes`, `sign_poison`, `sign_ice`.

O modelo, a textura e as animações são gerados por `Recursos/xalthurion/construir_modelo.py`, e o resto por `gerar_obras.py`.

**Recursos da Mojang usados:** fora a risada, os sons são do Minecraft em outros tons. Os aldeões falsos usam o modelo e as texturas do aldeão, o
humano usa o modelo do jogador com textura própria, e as pedras, as árvores e o gelo são blocos do jogo.

### Correção — versão 0.83.1

- **Tattletoad:** o jogo travava quando dois sapos fofocavam e um deles largava a conversa no meio (ao apanhar, por exemplo). Agora o outro
  simplesmente segue a vida. O erro existia desde a 0.82.0.
- 1 gametest novo, que interrompe a fofoca em momentos diferentes.

### Correção — versão 0.83.2

- **Xal'Thurion** não para mais para dar um golpe inteiro em cada parede: ele abre caminho com tapas rápidos (0,5 s), um braço de cada vez entre
  os quatro, sem sair do galope, e segue reto pelo buraco que abriu em vez de contornar a parede.
- 4 animações novas e 1 gametest (parede de três blocos de espessura).

## Tattletoad refeito e a vila nova — versão 0.82.0

Continuação da Operação Retcon. O Tattletoad foi refeito do zero, no Blockbench, a partir das imagens de referência do autor
(`Recursos/tattletoad/referencia.png` e `referencia_tres_quartos.png`): modelo, textura, 31 animações, roupas, golpes, ofícios, trocas e sons.
Vida (40), dano (7 + arma), velocidade (0,32), altura (2,4 blocos) e drops não mudaram.

- **Golpes de verdade:** a espada corta de lado, o machado desce por cima da cabeça (mais lento) e, sem arma, ele soca. Só fere quando a arma passa.
- **Arco consertado:** a flecha saía sem força nenhuma. Agora ele puxa a corda por um segundo com as duas mãos e recua num pulinho se o alvo chega perto.
- **Salto de sapo:** agacha, estica as pernas no ar e cai batendo no alvo, a até 9 blocos.
- **Perseguição direta:** vai reto no alvo, sem travar nem rondar.
- **Andar, correr e nadar:** passo gingado, corrida em saltos, pés que se dobram ao pisar, pernada e braçada na água.
- **Vida própria:** pisca, mexe um olho de cada vez, incha o papo ao coaxar, se agacha para descansar, se encolhe ao apanhar e cai de costas ao
  morrer. À noite a vila coaxa em coro.
- **Arma nas costas:** fica guardada enquanto está calmo; ele a saca quando a briga começa e a guarda depois.
- **Roupas refeitas:** chapéu de palha e colete do pescador; manto, capa e bolsa do mercador; ombreiras e **capacete fechado** de casco de tartaruga
  do guerreiro, com aba e protetor de nariz, de onde os olhos espiam por baixo.
- **Preso à vila:** o limite de distância não era salvo e sumia ao recarregar o mundo. Agora é salvo, e quem vai parar longe volta andando.
- **Ofícios:**
  - o **pescador** joga a linha na beira da água e come o que pesca;
  - o **mercador** passa o dia na barraca e acena para quem chega;
  - o **guerreiro** faz a ronda e ataca monstros de até 60 de vida (menos creepers e bichos neutros).
- **Trocas mais baratas e variadas:** cada sapo tem 5 produtos comuns, sorteados entre 12, e mais os do ofício:

  | Ofício | O que vende a mais |
  |---|---|
  | Pescador | 3 entre vara de pescar, balde, alga seca, bolsa de tinta, concha de náutilo, barco com baú e cristais de prismarinho |
  | Mercador | espada de diamante (13 salmões), machado de diamante (15 bacalhaus) e 2 entre pérolas do End, luzes-de-sapo, sela, etiqueta, luneta e frascos de experiência |
  | Guerreiro | 3 entre escudo, besta, armadura de ferro, casco de tartaruga e flechas espectrais |

- **Troca animada:** ele mostra o produto na mão, pega o peixe com a língua e engole.
- **Mapa da Fofoca:** por 6 salmões, o mercador vende um mapa até um lugar que ouviu falar: toca de Mogger, caverna de Vankyu, laboratório
  Maximus ou Vortex, caverna de Mothok, caverna da Rocha do Fogo Negro ou toca de Chupacabra. Ele procura o lugar quando alguém
  se aproxima; o mapa aparece na loja assim que ele acha.
- **Sapo fofoqueiro:** quem bate em um fica malfalado com todos a até 32 blocos, e os outros ficam sabendo quando conversam entre si. Ninguém
  vende para essa pessoa por **1 dia** do jogo. Dar **3 peixes** na mão de um deles limpa o nome.
- **Vila nova**, com cabanas de 11 × 11, paredes de 5 blocos, porta de 3 × 3 e telhado de palha:
  - a **praça** tem um braseiro, cuja fumaça se vê de longe, bancos, a **barraca do mercador** e uma escadaria até a água, por onde os sapos sobem;
  - a **casa do pescador** tem defumador, barris e um píer com barco;
  - a **casa do mercador** é uma loja com estantes, mesa de cartografia, púlpito e luzes-de-sapo;
  - a **casa dos guerreiros** é um arsenal (rebolo, mesa de ferraria, mesa de arqueiro, bigorna, alto-forno) com uma **torre de vigia** em cima;
  - a quarta cabana, quando existe, é uma **moradia** com camas, fornalha e mesa;
  - os barris de estoque guardam peixe, coisas do pântano e, às vezes, ferro ou esmeraldas.
- As vilas novas aparecem em áreas ainda não exploradas; as já geradas continuam como estavam, e os sapos delas passam a morar onde estiverem.

**Recursos da Mojang usados:** os sons são do Minecraft (sapo, slime, golpes e couro) em outros tons, e a vila usa só blocos do jogo. A boia da
linha de pesca é a textura do Minecraft.

## Harker refeito — versão 0.81.0

Continuação da Operação Retcon. O Harker foi refeito do zero, no Blockbench, a partir das imagens de referência do autor
(`Recursos/harker/referencia.png` e `referencia_tres_quartos.png`): modelo, textura, animações, golpes, alcateia e sons. O dano caiu de 9 para
**7**; vida (50) e velocidade (0,37) não mudaram. A altura e o comprimento da área de acerto acompanham o corpo novo.

- **Mordida de verdade:** abre a boca, dá o bote e só fere quando ela se fecha. Morde no alto, no meio ou rente ao chão, conforme o alvo.
- **Salto de caça:** agacha, pula com as patas à frente e cai mordendo.
- **Perseguição direta e cerco:** vai reto no alvo, sem rondar, e cada membro da alcateia ataca por um lado.
- **Espada na boca:** presa entre os dentes. O corte é lateral e só fere quando a lâmina passa.
- **Andar de lobo:** passo, trote e galope, com joelhos, patas e cauda.
- **Montaria:** galope, salto e pouso animados. Quem monta senta nas costas e sobe e desce com o galope.
- **Duelo encenado:** os dois se encaram por 3 s de pelo eriçado e só então brigam. O perdedor se encolhe, o vencedor uiva, e a plateia, sentada,
  uiva junto.
- **Alfa:** 18% maior, como antes, e agora com a juba mais alta e mais escura.
- **Solitários formam alcateia:** os de ovo e de gerador (Cabana do Caçador) se juntam à alcateia mais próxima com vaga (até 6) ou formam uma.
- **Domesticar sem virar almoço:** enquanto um come da sua mão, a alcateia inteira para e observa. Bater em qualquer um acaba com a trégua.
- **Domesticado mais esperto:** defende o dono e a área de patrulha também de **Harkers selvagens**. Filhotes não entram em briga.
- **Presa do Alfa:** só o alfa derruba (1). Com uma linha vira o **Apito do Alfa**, que chama todos os seus Harkers a até 48 blocos para seguir
  você. Mirando em alguém (até 40 blocos), manda todos atacarem. Não gasta.
- **Olhos:** brilham no escuro só nos selvagens. Ao domesticar, o brilho apaga.
- **A cabeça e a garupa também levam dano.** Com alguém montado elas não atrapalham a mira de quem monta.
- **Vida própria:** respira, pisca, mexe as orelhas, fareja, come o que caça e se encolhe quando apanha. A cauda abana perto do dono e abaixa
  quando ele está ferido. Ao morrer, tomba de lado com a animação dele.
- **Drops:** osso no lugar da linha; couro e carne podre continuam.
- **Fire Lurker:** não para mais para cuspir fogo pendurado na beirada de um muro, o que o fazia despencar.
- **Textos** do Guia de Campo e do Banco de Dados atualizados; ícone do ovo novo.
- **Sons próprios.** São sons do Minecraft (assets da Mojang) em outro tom: lobo, raposa, urso-polar, zoglin, ravager, golpe de espada e, no apito,
  chifre de cabra.

O modelo, a textura e as animações são gerados por `Recursos/harker/construir_modelo.py`, e os ícones por `gerar_itens.py`. O modelo, a textura e
o ícone antigos continuam na raiz de `Recursos`.

## Fire Lurker refeito — versão 0.80.0

Continuação da Operação Retcon. O Fire Lurker foi refeito do zero, no Blockbench, a partir das imagens de referência do autor
(`Recursos/fire_lurker/referencia.png` e `referencia_tres_quartos.png`): modelo, textura, animações, golpes e sons. Vida (120), dano (16),
armadura (4), velocidade (0,42), o dano do sopro, o tamanho e os drops não mudaram.

- **Mordida de verdade:** a cabeça recua de boca aberta e o pescoço dá o bote. O dano só sai quando a boca se fecha, em quem estiver ali. As
  duas cabeças se revezam.
- **Garras:** em quem está colado no peito dele, rasga com as mãos, com o mesmo dano e o mesmo fogo.
- **Aviso do sopro:** a garganta da cabeça que vai cuspir acende por **0,8 s**, do peito até a boca. Dá para ver se vem uma ou se vêm as duas.
- **Sopro desviável:** sai de dentro da boca e vira devagar atrás do alvo: correr em volta dele escapa. Continua com 5 de dano a cada 2 ticks
  por cabeça, por 2 s, até 7 blocos.
- **Paredes barram o sopro**, e também o do **Ice Lurker** e o do **Boongalong**, que antes atravessavam blocos.
- **Resistência ao Fogo corta o sopro pela metade.** Antes a dica do Guia de Campo prometia proteção, mas ela não fazia nada.
- **Cabeças independentes:** em paz, uma presta atenção em você enquanto a outra vigia os lados, e de vez em quando as duas se estranham.
- **Escalada:** o corpo vira com a barriga colada na parede e as patas se agarram a ela.
- **Perseguição direta** em terra, como a dos outros predadores (`CloseIn.java`).
- **Lava:** nada com metade do corpo para fora, remando com as patas, e sai pela borda sozinho.
- **O corpo inteiro leva dano:** cabeças, pescoços, tronco e abdômen.
- **Vida própria:** respira, pisca, solta fumaça pelas narinas e se encolhe quando apanha. Ao morrer, desaba, e uma cabeça se apaga depois da
  outra.
- **Textos** do Guia de Campo e do Banco de Dados corrigidos; ícone do ovo novo.
- **Sons próprios**, no lugar dos do Grim Lurker e da aranha. São sons do Minecraft (assets da Mojang) em outro tom: ravager, zoglin, gato,
  blaze, breeze, ghast, aranha, hoglin, presas do invocador e fogo.

O modelo, a textura e as animações são gerados por `Recursos/fire_lurker/construir_modelo.py`, e o ícone por `gerar_itens.py`. O modelo antigo
e o ícone antigo continuam em `Recursos/monster7`.

## Shogalla refeito e as escamas novas — versão 0.79.0

Continuação da Operação Retcon. O Shogalla foi refeito do zero, no Blockbench, a partir das imagens de referência do autor
(`Recursos/shogalla/referencia.png` e `referencia_tres_quartos.png`): modelo, textura, animações, golpes e sons. Vida (400), dano (35),
velocidade (0,28), o dano do fogo e o tamanho (10% maior que o Giga Lurker) não mudaram.

- **Mordida avisada:** ele ergue a cabeça de boca aberta por **0,9 s** e dá o bote com o corpo todo. O dano só sai quando a boca se fecha, e
  só em quem estiver ali: perto dos pés, a uns 10 blocos ou no alto. Buraco de até 3 blocos (como as crateras dele) não protege: o focinho
  entra. Se a presa fica embaixo do corpo, ele recua para alcançá-la.
- **Espinhos que acendem:** antes das chamas, a luz sobe da ponta da cauda até a cabeça por **1 s**.
- **Chamas desviáveis:** saem de dentro da boca e viram devagar atrás do alvo: correr para o lado escapa. Continuam com 3 de dano a cada
  2 ticks por 2 s, até 18 blocos. Paredes as barram.
- **Bolas de fogo:** ele finca os pés, a garganta brilha e cada bola sai num tranco da cabeça. São pedras em brasa em 3D, no lugar da figura
  achatada. A rajada de até 3, a explosão de 20 e a cratera são as de antes.
- **Rugido:** para, joga a cabeça para trás e o chão treme, sem ferir ninguém. Só depois se vira contra o mais próximo.
- **Andar de gigante:** joelhos e pés dobram, cada passo levanta poeira e a cauda faz contrapeso. Em água rasa, anda pelo fundo.
- **Investida:** abaixa a cabeça para correr e para atravessar paredes, com animações próprias.
- **O corpo inteiro leva dano:** a cabeça, o pescoço, o tronco e a cauda.
- **Sono:** o morador do Campo de Crateras dorme deitado. Acorda se alguém chegar a **14 blocos** ou bater nele, e volta a dormir depois de
  um bom tempo sossegado. Só vale para crateras geradas a partir desta versão.
- **Vida própria:** respira, solta fumaça pelas narinas, pisca e se encolhe quando apanha. Ao morrer, desaba para a frente enquanto os olhos
  e os espinhos se apagam.
- **Bife de Shogalla** (3 a 6, no lugar do bife de vaca): já cai assado, dá 12 de fome, come-se até de barriga cheia e dá **Resistência ao
  Fogo por 1 minuto**.
- **Glândula de Fogo** (1 por Shogalla): combustível que assa **200 itens**, o dobro de um balde de lava.
- **Escamas redesenhadas**, com as cores principais de antes e do tamanho do dono, da menor à maior: Boongalong, Bogaras, Ice Lurker,
  Sauronyx, Made In Sauron, Shogalla e Ulliemurus.
- **Textos** do Guia de Campo e do Banco de Dados corrigidos; ícone do ovo com as cores novas.
- **Sons:** os do ravager, do ghast e do blaze saíram. São sons do Minecraft (assets da Mojang) em tom mais grave: urso-polar, hoglin,
  dragão, warden, breeze, farejador, maça, carga de vento e fogo.

O modelo, a textura e as animações são gerados por `Recursos/shogalla/construir_modelo.py`, e os ícones por `gerar_itens.py`. O modelo antigo
e os ícones antigos continuam em `Recursos/monster8`, `monster7`, `update_032` e na raiz de `Recursos`.

## Perseguição em terra, Shogalla e ícones — versão 0.79.1

- **Terrashark, Bogaras e Bananosaurus não ficam mais rondando em terra.** Fora d'água eles viravam no máximo 10° por tick, como quem nada, e
  a rota preferia dar a volta pela água. Agora viram 30° por tick, freando na curva, e a até 12 blocos, com o caminho livre, vêm **direto** no
  alvo e se viram para ele entre uma mordida e outra. Só entram na água atrás de quem está nela ou se for o único caminho. O **Turcrab** também
  deixou de preferir a água, mas continua lutando de lado.
- **Sauronyx, Giga Lurker, Stonestake e Pancake** iam até onde o alvo estava um instante antes; de perto, também passaram a ir direto nele.
- **Mordida do Bogaras** um pouco mais larga: andar de lado já não basta para escapar, correr sim.
- **Shogalla:** não enterra mais a cabeça e o corpo no chão ao morder logo depois das chamas (a mordida começava com a mira do fogo).
- **Ícones:** as escamas do Boongalong, do Bogaras e do Ice Lurker cresceram um pouco; a Upscale, o Químico U e o Fragmento de Asa de Flighter
  foram redesenhados, com as mesmas cores.

A perseguição em terra fica em `CloseIn.java`; os ícones, em `Recursos/shogalla/gerar_itens.py`. Os ícones antigos continuam em
`Recursos/chemical_u/itens` e `Recursos/monster3/itens`.

## Correção — versão 0.78.1

- **Crash do Turcrab:** o jogo fechava ("Ticking entity") quando um Turcrab recuava, porque a contagem de passos dele ficava negativa. O
  Terrashark, o Snakarrot e o Speedon usam a mesma conta e podiam causar o mesmo; a correção vale para todos.
- As patas de quem recua agora andam para trás, em vez de travar numa pose.

## Turcrab refeito e a Casquinha de Turcrab — versão 0.78.0

Continuação da Operação Retcon. O Turcrab foi refeito do zero, no Blockbench, a partir das imagens de referência do autor
(`Recursos/turcrab/referencia.png` e `referencia_tres_quartos.png`): modelo, textura, animações, golpes e sons. Vida (40), dano (11),
armadura (24) e velocidade (0,22) não mudaram.

- **Beliscão avisado:** a pinça recua aberta por **meio segundo**. O dano só sai quando ela se fecha, e só em quem estiver ali.
- **Roubo visível:** às vezes o beliscão vai no item da mão do jogador. A pinça direita se fecha nele, puxa num tranco e passa a carregá-lo
  erguido; daí em diante ele belisca com a esquerda. Só devolve ao morrer.
- **Jato desviável:** a água sai da **pinça livre** e vira devagar atrás do alvo: correr para o lado escapa. Quem fica parado leva 1 de dano
  a cada 2 ticks, atravessando a invencibilidade depois de um golpe. Paredes e outras criaturas no caminho barram a água.
- **Andar de caranguejo:** na luta, ele rodeia o inimigo de lado, sempre de frente para ele, e não sai andando de um penhasco. Fora dela,
  caminha com as quatro patas alternadas.
- **Nado de verdade:** persegue para cima e para baixo na água, com as patas remando e a cauda empurrando, e sobe na margem.
- **Filhotes:** cabeça grande, garras e cauda pequenas. Não lutam: fogem, e os adultos por perto os defendem.
- **O corpo inteiro leva dano:** a cabeça, o casco, as pinças e a cauda.
- **Vida própria:** abre e fecha as pinças, balança a cauda, pisca e se encolhe quando apanha. Ao morrer, as patas cedem e ele cai de barriga.
- **Carne de Turcrab** (1 a 2 por Turcrab, além dos drops de antes; já assada se ele morrer em chamas), que assa na fornalha, no
  defumador e na fogueira.
- **Casquinha de Turcrab:** um Pedaço de Carapaça, uma Carne de Turcrab Assada e uma alga marinha (kelp). 10 de fome, come-se até de barriga
  cheia, e dá **Respiração Aquática e Graça do Golfinho por 2 minutos**.
- **Textos** do Guia de Campo e do Banco de Dados corrigidos; ícones da carapaça e do ovo com as cores novas.
- **Sons:** os da tartaruga saíram, menos o do nado. São sons do Minecraft (assets da Mojang) em outro tom: strider, tatu, shulker, coral,
  aranha, chifre de cabra, tosquia, balde, golfinho e água. O feixe do jato usa a textura da água do Minecraft.

O modelo, a textura e as animações são gerados por `Recursos/turcrab/construir_modelo.py`, e os ícones por `gerar_itens.py`. O modelo antigo
continua em `Recursos/monster11`.

## Speedon refeito e a Garrafa de Tempestade — versão 0.77.0

Continuação da Operação Retcon. O Speedon foi refeito do zero, no Blockbench, a partir das imagens de referência do autor
(`Recursos/speedon/referencia.png` e `referencia_tres_quartos.png`): modelo, textura, animações, ataque e sons. Vida (40), dano
(6, +5 do raio) e velocidade (0,57) não mudaram.

- **Corre sobre a água de verdade:** antes ele afundava, quicava e perdia velocidade a cada passo. Agora fica por cima da superfície,
  na **mesma velocidade do chão**, levantando água a cada passada. Se cair no fundo, sobe e continua.
- **Corre reto e faz curvas:** o navegador do Minecraft vai de bloco em bloco, e na velocidade dele isso virava zigue-zague e voltas no
  mesmo lugar. Agora ele mira o ponto mais longe que alcança em linha reta e reduz nas curvas fechadas.
- **Mordida avisada:** por meio segundo, as linhas de luz acendem **da cauda para a cabeça**. O dano só sai quando a boca se fecha, e só em
  quem estiver ali. Ele mira onde a presa vai estar: mudar de direção é o que o faz errar.
- **Morde de passagem:** não para para lutar. Passa ao lado da presa, abre a curva e volta. Sem espaço para correr, morde no lugar.
- **Raio próprio:** a mordida que acerta solta um raio pequeno do corpo dele até a vítima, com um estalo. Acabaram o clarão no céu e o
  trovão a cada golpe.
- **Choque no lugar do fogo** (que a chuva apagava na hora): Lentidão II por 2 segundos.
- **Corrida de raptor:** só nas duas patas de trás, com os braços recolhidos. O corpo se inclina nas curvas e a cauda faz o contrapeso.
- **Plumas vivas:** baixas quando está calmo, eriçadas na caçada. Os arcos azuis estalam e piscam pelo corpo.
- **O corpo inteiro leva dano:** a cabeça, o pescoço, o tronco e a cauda.
- **Reações próprias:** o golpe o joga para trás. Ao morrer, ele tropeça, derrapa e as luzes se apagam.
- **Vai embora com a tempestade:** quando a chuva acaba e ele não está lutando, corre para longe e some num clarão. Fica quem tem etiqueta
  de nome e quem nunca viu chuva (um ovo usado num dia de sol, por exemplo).
- **Pluma de Speedon** (1 a 2 por Speedon, além dos drops de antes). Uma pluma, um Fragmento de Raio e uma garrafa de vidro fazem a
  **Garrafa de Tempestade**: aberta no Mundo Superior, chama uma **tempestade de raios por 5 minutos** e devolve a garrafa. Não é gasta onde
  o tempo não muda (outras dimensões ou `doWeatherCycle` desligado).
- **Textos** do Guia de Campo e do Banco de Dados corrigidos.
- **Sons:** são sons do Minecraft (assets da Mojang) em outro tom: papagaio, raposa, ravager, golfinho, gerador de provação e âncora de
  renascimento. O estalo do raio usa os sons elétricos do Electronite, do próprio mod.

O modelo, a textura e as animações são gerados por `Recursos/speedon/construir_modelo.py` (o lado de cada peça está em `peles.py`), e os
ícones por `gerar_itens.py`. O modelo antigo, com o SuperSpeedon, continua em `Recursos/monster4`.

## Snakarrot refeito e o Caldo de Rama — versão 0.76.0

Continuação da Operação Retcon. O Snakarrot foi refeito do zero, no Blockbench, a partir da imagem de referência do autor
(`Recursos/snakarrot/referencia.png`): modelo, textura, animações, golpes e sons. Vida (60), dano (11) e velocidade (0,4) não mudaram.

- **Rasteja como cobra:** cada gomo do corpo passa por onde a cabeça passou, em curvas de S. O corpo se molda a degraus, se estreita
  em passagens apertadas e ondula na água.
- **Juba viva:** as folhas ficam murchas enquanto ele está calmo. Quando vê uma presa, ou apanha, a juba se abre de uma vez, com um chiado.
- **Bote:** recua a cabeça por **meio segundo**, de boca aberta, e estica o pescoço até a presa (até 4 blocos à frente e uns 3 acima do
  chão). O dano só sai quando a boca se fecha, e só em quem estiver ali. Depois do recuo a mira trava: um passo para o lado basta.
- **Veneno avisado:** metade dos botes ainda envenena (Veneno II por 7 s). Nesses, as presas **pingam verde** antes.
- **O corpo inteiro leva dano:** a cabeça, o pescoço, o tronco e a cauda.
- **Reações próprias:** a juba e o pescoço se encolhem quando ele apanha. Ao morrer, ele desaba, murcha e se enrola.
- **Rama de Snakarrot** (1 a 2 por Snakarrot, além das cenouras). Uma rama, uma cenoura e uma tigela fazem o **Caldo de Rama**: 6 de fome,
  bebe-se até de barriga cheia, **cura o veneno** e dá **Antídoto** por 2 minutos (nenhum veneno pega nesse tempo).
- **Textos** do Guia de Campo e do Banco de Dados corrigidos.
- **Rotação de ossos:** uma conta errada da biblioteca de matemática do jogo entortava pescoços e caudas que viravam muito para o lado.
  Corrigida para o Snakarrot e para os outros que a usam (Monochromatic, King Lurker e quem mira feixes com a boca).
- **Sons:** todos são sons do Minecraft (assets da Mojang) em outro tom: chama apagando (o chiado), folhas de azaleia, breeze, presas do
  evoker e raízes. Os do gato saíram.

O modelo, a textura e as animações são gerados por `Recursos/snakarrot/construir_modelo.py`, e os ícones por `gerar_itens.py`. O modelo
antigo continua em `Recursos/monster5`.

### Correções — versão 0.75.1

- **Ninguém mais é empurrado duro:** todo mob reage ao golpe durante o empurrão inteiro. O corpo inclina para longe de quem bateu, seja de frente, de lado ou
  de costas. Quanto mais difícil de empurrar, menos ele cede.
- **Quem não tinha reação** agora joga a cabeça para trás, abre os braços, perde o passo e chicoteia a cauda: todos os mobs de modelo antigo, o Anker e o
  Terrachio. Os bosses de modelo antigo ganharam a mesma reação, bem mais contida. Os redondos, sem membros, são amassados.
- **Quem tinha uma reação fraca** ganhou outra: Chupacabra, Terrashark, Bogaras, Berinkong e Killer Kazuo mexiam só a cabeça e paravam no meio do empurrão.

## Terrashark refeito e o Fragmento de Diamante — versão 0.75.0

Refeito do zero a partir da imagem de referência: 79 peças, 24 ossos e 20 animações próprias. Tem **6,2 blocos** do focinho à cauda e **3 de altura** com a
barbatana, três garras em cada pata e uma fileira de dentes em cima e outra embaixo. Continua com **50 de vida**, **12 de dano**, e nadando tão rápido quanto anda.

- **Mordida no tempo certo:** abre a boca, avança a cabeça e o dano vem quando a boca se fecha. Saindo da frente antes disso, ele erra.
- **Bote com aviso:** em terra, encolhe-se de boca aberta por **meio segundo** e salta; na água, dobra o corpo e dispara. O bote é em linha reta e morde quem alcançar.
- **Frenesi que aparece:** com a presa abaixo da metade da vida, ele ruge uma vez, corre de boca aberta e fica 35% mais rápido.
- **Nado de tubarão:** patas recolhidas, a onda corre do corpo para a cauda, e ele se inclina para subir, descer e virar.
- **Barbatana para fora:** perto da superfície, aproxima-se da presa **só com a barbatana à mostra**, cortando a água.
- **Sai da água:** escala a margem atrás de quem está em terra.
- **Corpo inteiro:** a cabeça e a cauda também levam dano, e a caixa de colisão acompanha o corpo (2,2 × 2,2).
- **Morte própria:** em terra, tomba de lado; na água, vira de barriga para cima e boia.
- **Sons novos:** rosnado, rugido, mordida, passos e nado, no lugar dos sons de golfinho e de tartaruga.
- **Fragmento de Diamante** (1 a 3 por Terrashark, sempre): **quatro deles, em quadrado, fazem um diamante**. Ele ainda deixa bacalhau ou salmão e, com 5% de chance, um
  diamante inteiro.
- `Recursos/terrashark/` guarda a referência e os scripts que geram o modelo, a pele, as animações e o ícone do fragmento. Os sons são do próprio Minecraft, em tom mais
  grave.

## Sukito refeito e a Laranja — versão 0.74.0

Refeito do zero a partir da imagem de referência: 36 peças, 21 ossos e 7 animações próprias. É um **copo** de suco de verdade, transparente, com tampa,
canudo e uma rodela de laranja na borda. Tem **2,5 blocos** até a ponta do canudo. Continua com **40 de vida**, **7 de dano** no soco e **5** no gelo.

- **Arremesso que aparece:** a tampa abre, um cubo de gelo salta do suco, ele apanha, puxa o braço e arremessa. O cubo sai da mão no instante certo.
- **Mira corrigida:** o gelo desconta a queda no caminho e vai um pouco à frente de quem corre. Antes, caía no chão a partir de uns 15 blocos.
- **Mantém distância:** fica de **7 a 12 blocos**, andando de lado, e recua de quem se aproxima. Só parte para os socos com alguém a menos de 5 blocos.
- **Soco no tempo certo:** um braço de cada vez, e o dano vem quando o punho chega.
- **Suco vivo:** o suco balança quando ele anda, para ou apanha, continua nivelado quando o copo inclina, e **o nível desce com a vida**.
- **Morte de copo:** a tampa salta, ele tomba para a frente e derrama o que sobrou numa poça, que seca em seguida.
- **Sons de copo:** líquido, vidro, gelo e canudo, no lugar dos sons do Golem de Neve.
- **Laranja** (0 a 2 por Sukito, mais com Pilhagem): mata 4 de fome, e **3 laranjas + 1 frasco de vidro** fazem um **Suco de Laranja**, que antes não tinha receita. O suco
  ganhou um ícone novo: um frasco de vidro com tampa de rosca e rótulo.
- `Recursos/sukito/` guarda a referência e os scripts que geram o modelo, a pele, as animações e os ícones da laranja e do suco. Os sons e a textura do cubo de gelo são do
  próprio Minecraft.

## Mogger refeito e a toca nova — versão 0.73.0

Refeito do zero a partir da imagem de referência: 41 cubos, 21 ossos e 10 animações próprias, com rosto sorridente, flocos de neve dos lados da cabeça,
asas nas costas e uma cauda de gelo no lugar das pernas. A cabeça tem o tamanho de antes; o corpo inteiro tem **1,6 bloco** de altura. Continua com
**8 de vida**, **3 de dano** na bola de neve e **8** no bloco de gelo.

- **Voo de verdade:** voa em volta da presa, ora para um lado, ora para o outro, e **recua subindo** de quem chega a menos de 5 blocos. As asas dobram no meio
  a cada batida, o corpo inclina nas curvas e a cauda fica para trás, soltando farelos de gelo.
- **Arremesso com o braço:** ele puxa o braço, gira o corpo e a bola sai da mão no instante certo do movimento, sem parar de voar.
- **Aviso do bloco de gelo:** para no ar e junta o gelo sobre a cabeça por **1 segundo**, com o bloco crescendo entre as mãos. Se morrer nesse tempo, o bloco se
  desfaz.
- **Mira corrigida:** a bola e o bloco descontam a queda no caminho. Antes, o bloco de gelo caía antes da presa de longe.
- **Toca nova:** uma **cabeça de Mogger** de gelo e neve, de 11 × 11 blocos. A boca é a porta, as orelhas ficam no telhado, e dentro há três ninhos, uma lanterna de
  alma e uma pilha de neve para as bolas. `/ucdm locate mogger_den` continua achando a mais próxima.
- **A toca é a casa deles:** os 2 ou 3 que nascem com ela **dormem lá de dia**, abraçados à cauda, e **caçam por perto à noite**. Ferir um deles, quebrar ou explodir a
  toca **acorda todos**. Os das tocas antigas também passam a dormir nelas.
- **Morte de gelo:** o corpo congela, cai, racha e se estilhaça no chão.
- **Pó de Gelo** (0 ou 1 por Mogger, mais com Pilhagem): numa Poção Estranha, faz a **Poção de Sangue Frio**, 3 minutos **sem congelar nem ficar lento** (8 com
  redstone). Tem também a versão arremessável, a persistente e a flecha. O dano de um sopro de gelo continua valendo.
- `Recursos/mogger/` guarda a referência e os scripts que geram o modelo, as peles, as animações e os ícones. Os sons e a textura do bloco de gelo são do próprio
  Minecraft.

## Ulliemurus refeito — versão 0.72.0

Refeito do zero a partir da imagem de referência: 45 cubos, 27 ossos e 12 animações próprias. Continua com **18,3 blocos** de altura, **500 de
vida**, **40 de dano** no golpe e **50** na pisada. O filhote agora tem **proporções de bebê**: cabeça grande, pescoço e cauda curtos.

- **Golpe de Pescoço com aviso:** ele recua o pescoço para um lado por 0,7 s e só então varre o chão até o outro. Machuca uma vez quem está **no
  caminho** da cabeça, de 11 a 14 blocos à frente. Embaixo do pescoço, atrás ou do lado de lá de uma parede, nada acontece.
- **Pisada com onda:** depois de empinar ele não vira mais. Do pé sai uma **onda de terra** que corre pelo chão até **9 blocos** e só fere quem ela
  toca: dá para **pular** na hora certa, e **paredes a param**. Ela sobe degraus de um bloco e desce de dois.
- **Poupa quem não está na briga:** os dois golpes só atingem quem o bando está enfrentando ou quem está atacando o bando. Nunca outro Ulliemurus.
- **Come folhas de verdade:** abaixa ou estica o pescoço até a folha, em qualquer altura de 1 a 20 blocos, e mastiga (3 de vida por mordida). A árvore
  não perde folhas. (A 0.72.1 corrigiu um crash que podia fechar o jogo quando ele terminava de comer.)
- **Atravessa rios** andando pelo fundo, sem pular nem ser levado. Só nada se a água cobrir a cabeça.
- **Filhote assustado:** ferido, corre para trás do adulto mais próximo, e os adultos vão atrás do agressor. Sozinho, foge.
- **O corpo inteiro pode ser atingido:** pescoço, cabeça e cauda também contam, e não só o tronco.
- **Passos pesados:** cada pata levanta terra (ou água) e, perto de um adulto, a tela treme (bem mais forte desde a 0.104.1).
- **Carne de Ulliemurus** (4–8 por Ulliemurus, mais com Pilhagem) no lugar da carne de boi: crua, mata 4 de fome; assada na fornalha, no defumador ou na
  fogueira, **14**. Se ele morrer queimando, ela já cai assada.
- `Recursos/ulliemurus/` guarda a referência e os scripts que geram os dois modelos, a pele, as animações e os ícones da carne. Os sons são do próprio
  Minecraft (farejador, ravager, camelo, explosão e bigorna).

## Bogaras refeito — versão 0.71.0

Refeito do zero a partir da imagem de referência, no Blockbench: 203 cubos, 37 ossos e 12 animações próprias. Continua com uns **4,4 blocos** de
altura e **6,2** de comprimento, **120 de vida** e **16 de dano**. O olho brilha sempre; as manchas, só com carga.

- **Mordida no tempo certo:** ele recolhe o pescoço e a boca fecha 0,4 s depois. Só aí machuca, e nos últimos 0,15 s ele não vira mais.
- **O choque agora machuca:** os 6 de dano sumiam, engolidos pela mordida que vinha junto. Agora são **16 + 6**, mais o veneno.
- **Cargas à vista:** cada uma das três acende **um terço das manchas** (cauda, lombo, peito e nuca). Tudo apagado: hora de atacar.
- **Aviso:** 0,4 s antes da descarga, as manchas acendem **do rabo para a cabeça**. Na descarga ele treme e abre os leques do pescoço, do queixo e
  dos braços. Quem se afasta a tempo não leva nada, e a carga se perde.
- **Sem travar ninguém:** depois de uma paralisia (2 s), nenhum Bogaras paralisa a mesma vítima de novo por **4 s**. O dano e o veneno continuam.
- **Parede protege:** o choque precisa de caminho livre, em terra e na água.
- **Anel na água:** um anel elétrico mostra até onde a descarga vai, os mesmos **4 blocos** em volta do corpo que ela atinge.
- **Raios e bobinas:** é imune a raios, e um raio enche as três cargas. A até 3 blocos de uma **Bobina Elétrica**, recarrega **5 vezes mais rápido**, com a
  corrente saltando dela para ele.
- **Nado e marcha novos:** nada ondulando do peito ao leque da cauda, com as patas recolhidas, e inclina o corpo ao subir e descer; na margem, puxa-se com
  as patas da frente. Em terra, três patas ficam firmes no chão enquanto as outras três avançam.
- **Membrana de Bogaras** (1–2 por Bogaras, mais com Pilhagem): 4 membranas em volta de um par de Botas de Couro fazem as **Nadadeiras de Bogaras**, botas em
  forma de **pé de pato azul-claro**, com modelo 3D no pé, na mão e no inventário. Defesa de bota de ferro, **nado 60% mais rápido** e nenhum dano da
  Bobina Elétrica. Consertam com membrana e aceitam encantamentos de bota.
- `Recursos/bogaras/` guarda a referência e os scripts que geram modelo, pele, brilhos, animações e os dois itens. Os sons da mordida, do aviso, dos
  passos e da bobina são do próprio Minecraft.

## Raios da Gaia e do Lushfiend, portal do Zasworder e metal enferrujado — versão 0.70.1

- **Raio Solar (Gaia) e Coração de Esmeralda (Lushfiend):** agora funcionam como o Raio Gama do King Lurker. O feixe sobe do **fundo da
  garganta**, passa entre os dentes e a goela se acende. O **pescoço inteiro se dobra**, osso por osso, e a cabeça termina a mira, então a
  boca aponta para o alvo mesmo quando ele está **quase embaixo** do boss.
- **Gaia:** o raio ganhou o corpo do Raio Gama, em dourado, com duas fitas de luz em espiral. As partículas da carga e o clarão acompanham a boca.
- **Lushfiend:** o corpo dele gira junto com o raio, para o pescoço não precisar olhar para trás, e quem encosta na boca também se queima.
  A velocidade com que o raio persegue o alvo não mudou.
- **Portal do Zasworder:** o xadrez de lã e concreto preto saiu. Agora é um **poço** com paredes de ferrugem em brasa girando para o fundo e uma
  **lâmina de serra enferrujada** em volta da boca, com faíscas e som de esmeril nas duas pontas. É só desenhado: **nenhum bloco do chão é trocado**.
- **Bloco de Metal Enferrujado:** textura refeita, em três desgastes que se alternam.

## Chupacabra refeito — versão 0.70.0

Refeito do zero a partir da imagem de referência, no Blockbench: 142 cubos, 29 ossos e 14 animações próprias. Tem **1,9 bloco** de altura
no dorso (uns 2,5 com os espinhos) e **3,7** de comprimento, com **40 de vida** e **7 de dano** (eram 30 e 6). Os olhos são pretos com o
centro branco, e **só o branco brilha** no escuro.

- **Mordida no tempo certo:** a boca fecha 0,35 s depois de o golpe começar, e só aí machuca. Nos últimos 0,15 s ele não vira mais: um
  passo para o lado e ele morde o ar.
- **Bote:** de 3 a 7 blocos, ele se agacha por meio segundo e salta, só com a presa à vista e o corpo cabendo no arco inteiro. Se
  alcança, morde no ar e cai do lado; se erra, derrapa e fica **1 segundo exposto**.
- **Espreita:** enquanto a presa não olha, chega abaixado, devagar e **sem fazer som**. Visto ou ferido, dispara na corrida. Volta a
  se esconder depois de 10 s sem ninguém olhar.
- **Só bebe de quem tem sangue:** golens, esqueletos, slimes, vegetais e máquinas não curam nada (tag de entidades `ucdm:bloodless`).
- **Beber dá para ver:** o sangue corre da ferida até a boca. Depois de matar um **animal**, para **2 segundos** para beber: é a hora de
  atacar.
- **Foge do dia:** pego no sol, corre para debaixo de um teto, das árvores ou de uma caverna. De dia não caça ninguém a céu aberto; só
  revida, ou ataca da sombra quem passar a menos de 6 blocos.
- **Corte do Sageki:** os chupacabras que servem a ele não temem o sol nem param para beber. As **8 cabeças do Amálgama** agora são a do
  Chupacabra novo, com o branco dos olhos brilhando.
- **Faces que piscavam nos outros modelos:** peças vizinhas com a face no mesmo plano foram afastadas de 0,1 a 0,4 pixel no Aerocolossus, na Gaia, no
  Kakareko, no Kazuo, no Berinkong, no Made In Sauron, no Monochromatic, no Penasyd, no Pyrotitan, no Royal Saurophaganax, no Scathrax e
  no Zasworder. As texturas e as animações são as mesmas.
- `Recursos/chupacabra/` guarda a referência e os scripts que geram modelo, pele e animações. `conflitos.py` acha faces no mesmo plano em
  qualquer `.bbmodel` e `descolar.py` as afasta: ao remontar um desses modelos, rodar `descolar.py` antes de exportar.

## Killer Kazuo e Berinkong refeitos — versão 0.69.0

### Correções — versão 0.69.1

- **Kazuo menor:** o corpo dele, de ponta a ponta, agora é **5% menor que o do Berinkong**; antes era 13% maior, por ser mais largo e
  comprido. Fica com 4,5 blocos de altura (eram 5,4) e caixa de colisão de 3,6 × 4,5. O alcance dos punhos diminui junto.
- **Um fere o outro:** os golpes e a queda do salto ignoravam qualquer macaco. Agora o Kazuo fere o Berinkong e vice-versa, e quem
  apanha revida. Os da mesma espécie continuam sem se ferir quando caçam juntos.

### Modelos, golpes e saltos

Os dois foram refeitos do zero a partir das imagens de referência, no Blockbench, com modelo, pele e animações próprios.
O Kazuo tem **4,5 blocos** de altura (31 cubos; 5,4 na 0.69.0) e o Berinkong **6** (38 cubos). Os dois **andam sobre os punhos** e se erguem
para rugir e bater. Os olhos vermelhos do Kazuo brilham no escuro; os do Berinkong são brancos de pupila preta e não brilham.

| Ação | Kazuo | Berinkong |
|---|---|---|
| Soco (direito ou esquerdo) | 16, aos 0,45 s | 15, aos 0,45 s |
| Dois punhos por cima | 21,6, aos 0,65 s | 20,3, aos 0,65 s |
| Queda do salto | 12 | 11,3 |

- **Dano no impacto:** o golpe só acerta quando os punhos descem, e em **todos que estiverem à frente** deles. Nos últimos
  0,2 s ele não muda mais de direção: é a hora de sair.
- **Atordoamento sem prisão:** dura 1,5 s, e nos 4 s seguintes a vítima não pode ser atordoada por nenhum dos dois. O dano é normal.
- **Salto:** só com a presa à vista, a até 12 blocos, e se o corpo couber no arco inteiro. Nunca em lava ou água funda. Quem
  estiver embaixo leva dano e é jogado para o lado.
- **Pulos para os lados:** com animação própria e só para onde há chão; nunca em buraco ou lava.
- **Rugido:** ele para, se ergue e bate no peito ao ver uma presa nova, no máximo uma vez a cada 30 s.
- **Kazuo na selva:** folhas naturais, bambu e cipós cedem quando ele passa. Troncos, folhas colocadas por alguém e
  construções ficam de pé. Respeita a regra `mobGriefing`.

### O que eles deixam

| Item | De quem | Para quê |
|---|---|---|
| **Tendão de Kazuo** (`kazuo_tendon`) | Killer Kazuo, 1 a 2 | O bracelete e o gancho reforçado |
| **Bracelete do Rei da Selva** (`jungle_king_bracelet`) | 4 tendões e 4 lingotes de ouro, em volta | No inventário, **toda paralisia dura a metade** (raios da Electronite, pulso do Nexus Drake, grito do Aerocolossus, poção) |
| **Gancho de Escalada Reforçado** (`reinforced_grappling_hook`) | Gancho de Escalada, 3 tendões e 4 correntes | Alcança uns **64 blocos** (o comum, 40), recolhe mais rápido e dura o triplo. Também é um **arpão** |
| **Levedura Roxa** (`purple_yeast`) | Berinkong, 1 a 2 | O vinho |
| **Vinho Envelhecido** (`aged_wine`) | 1 balde de vinho, 1 levedura e 3 frascos, para 3 | Força e Resistência por 3 minutos, com náusea por 7 segundos |

- **Arpão:** fere em 8 a criatura que acertar. As mais leves (até o tamanho de uma aranha) vêm arrastadas até você; as pesadas e
  os chefes só levam o golpe. Não pega jogadores, os seus bichos nem a sua montaria.
- O gancho comum vira o reforçado mantendo encantamentos, nome e desgaste.

### Scathrax e Pyrotitan também abrem caminho sem parar

O tapa rápido que o Dryoskel ganhou na 0.68.1 vale para os dois: diante de uma parede eles dão um **tapa de 0,5 s**, um braço de
cada vez, sem parar de andar, no lugar do golpe comum.

Tudo sai de `Recursos/macacos/` (`modelo.py`, `pintura.py`, `animacoes.py`, `construir_modelo.py` e `gerar_itens.py`). Os sons são
do Minecraft (urso-polar, ravager, maça e tridente) em outros tons, e as partículas também são dele.

## Abas do criativo — versão 0.41.1

As cinco abas antigas (Chefes Primordiais, Monstros, Tecnologia, Materiais e Arsenal) viraram as **oito abas dos
mods antigos**, nesta ordem: **UCDM: Blocos**, **UCDM: Itens**, **UCDM: Ferramentas**, **UCDM: Armaduras e Armas**,
**UCDM: Mobs**, **UCDM: Bosses**, **UCDM: Comida** e **UCDM: Tecnologia** (em inglês: Blocks, Items, Tools, Armor and
Weapons, Mobs, Bosses, Food, Technology). Tudo fica em `UCDMTabs`, escrito em linhas de 9, a largura da grade:

- **Colunas dos metais:** em todas as abas os metais seguem a mesma ordem de colunas (meganium, adamantita, platina,
  cobalto, titânio, tungstênio, califórnio, ultracarbono, nióbio).
- **Blocos:** blocos de metal; minérios (e o bloco de urânio); a madeira de bananeira; as pedras de Mothok; magma
  frio, metal enferrujado, runas do Fogo Negro, vidro criogênico e a pelúcia do Kakareko.
- **Itens:** lingotes; pepitas logo abaixo do seu lingote; metais brutos abaixo da sua pepita (o urânio na primeira
  coluna), raio e carbono; os drops das criaturas, da mais mansa à mais perigosa; e os pós do triturador.
- **Ferramentas:** uma linha por ferramenta (picaretas, machados, pás, enxadas), uma coluna por metal; depois o
  machado de panqueca e o gancho.
- **Armaduras e Armas:** espadas, capacetes, peitorais, calças e botas, uma linha cada; depois a adaga de
  Chupacabra, os sabres, a maça do Anker e os arcos, **cada arco debaixo da coluna do seu metal**; por fim a
  armadura de Made In Sauron e a Lâmina da Extinção.
- **Mobs:** o guia de campo e os ovos, em ordem alfabética do nome da criatura (0.95.0).
- **Bosses:** o guia de chefes; para cada chefe, do mais fraco ao mais forte (pela vida configurada), o que o invoca
  e o que ele deixa; e os ovos na mesma ordem.
- **Comida:** repolho, abacaxi, pimenta, morango, banana, chiclete, panqueca, suco de laranja e Químico U; depois uma
  linha por poção (paralisia, veneno termojurássico e levitação), em versão normal, arremessável e prolongada.
- **Tecnologia:** energia (geradores, bateria vazia e cheia, cabos, chave inglesa), máquinas, processadores,
  rastreador, câmera e terminal (vazio e carregado).
- Quatro itens aparecem em duas abas de propósito: a pelúcia do Kakareko e o magma frio (Blocos e Bosses), o
  processador Nexus e a CPU do Electronite (Tecnologia e Bosses). As flechas com poção saíram das abas do UCDM: a aba
  Combate do próprio Minecraft já lista uma para cada poção.
- Testes (`CreativeTabsGameTests`): a ordem das abas, todo item do mod em alguma aba (só a fotografia fica de fora,
  porque só a câmera a cria), as colunas dos metais, os ovos divididos entre Mobs e Bosses e as poções.

## Scathrax refeito — versão 0.67.0

> Os números desta seção mudaram na 0.100.0 e **voltaram na 0.102.0**; o corpo e as animações continuam os mesmos.

Modelo, textura, animações e luta novos, feitos a partir da imagem de referência. Os antigos não são mais usados. Ele tem **7,5 blocos de
altura** até a ponta da galhada, e as asas ficam **fechadas como uma capa**: só se abrem em algumas habilidades. Vida (1100) e dano (85)
não mudaram, e nenhuma habilidade foi removida.

### Invocação: Pentagrama de Sangue

O ritual é o mesmo. A chegada mudou: o sangue corre até as quatro velas pretas, sobe por elas e as acende de novo. Scathrax emerge da poça
embrulhado nas asas, abre-as e o vento apaga as velas.

### Golpes e corpo

- **Golpes no compasso da animação:** garra direita, garra esquerda, as duas juntas, bicada e uma batida de asas em quem está atrás.
- **Coração Exposto:** nas grandes habilidades as costelas se abrem. Acertar o coração causa o **dobro do dano**, e 60 de dano nele
  interrompem a habilidade e o atordoam.
- **Contaminação:** entrar na **água** lava o sangue negro e devolve a sua cura.
- **Faro de Sangue:** quem está com menos da metade da vida ouve o próprio coração, e ele o encontra até através das paredes.

### Habilidades

| Habilidade | O que faz | Como escapar |
|---|---|---|
| Espetos | A poça borbulha meio segundo e o espeto sai (90) | Saia de cima da poça |
| Jato | Dois jatos saem das palmas e seguem você com atraso (10 por tick, uma vez só mesmo com os dois) | Corra de lado |
| Portal | Embrulha-se nas asas e afunda; a poça de saída borbulha antes. De cima, ele cai de cabeça, crava as garras no chão e cai de pé | Afaste-se da poça que borbulha |
| Cortes | Cada corte (75) sai da garra que fez o movimento | Saia da linha da garra |
| Lanças | Nascem entre os chifres (50). As que erram ficam no chão e ele as puxa de volta | Não fique entre ele e as lanças |
| Lança gigante | As lanças se fundem numa só, que persegue (250) | Um golpe na hora certa a despedaça |
| Tentáculos | Prendem por 3 s | Corte-os (20 de vida); um amigo também pode |
| Rasante | Abre as asas, salta e plana rasgando com as garras (80) | Saia da frente |
| Chuva Negra | 12 s de sangue negro contaminam quem está a céu aberto | Fique sob um teto |
| Exangues | As poças das vítimas se levantam como silhuetas vermelho-escuras de quem morreu, até 4 | Mate-os; cada um é uma poça a menos para ele beber |
| Dreno | Agarra, crava o bico e bebe a sua vida (12 a cada meio segundo) | 60 de dano fazem ele soltar |
| Casulo | Fecha as asas, absorve os golpes e devolve tudo em espetos | Pare de bater |
| Frenesi de Sede | Abaixo de 30% da vida: mais rápido, e se cura a cada golpe | Se ele passar 5 s sem acertar, perde vida |

### Lutar recuado (desde a 0.100.0, só contra outros chefes)

Contra quem tem mais vida, mais dano ou já o feriu demais, ele agora:

- **aprende** o alcance, a velocidade e o tipo de ataque de cada oponente e fica fora desse alcance;
- **simula a perseguição** antes de escolher para onde correr, e evita cantos (que agora percebe antes de entrar neles), água, abismos e passar perto do inimigo;
- **salta para trás** numa investida e **para o lado** de um projétil;
- **não começa uma habilidade que não terá tempo de terminar** e larga pela metade a que ficou perigosa;
- procura cobertura contra arqueiros, foge pelo portal antes do golpe quando está encurralado e mantém os Exangues entre ele e o inimigo;
- só chega perto quando a presa está presa, ocupada ou morrendo.

Na 0.68.0: a poça de fuga não o leva mais para fora de uma sala fechada nem para longe demais, onde ele congelava, intocável.

Os valores novos ficam em `scathrax` na configuração: `glide`, `drain`, `drain_break`, `cocoon_return`, `frenzy_heal`, `heart_break` e
`tentacle_health`, e os passivos `husks`, `blood_scent`, `thirst_frenzy` e `evasion`. As poças e lanças do Sageki não mudaram.

Parte dos sons é do Minecraft com outro tom (asas, batimentos, trovão, mel).

### Arquivos

`Recursos/scathrax`: `modelo.py`, `pintura.py` e `animacoes.py` descrevem o Scathrax; `construir_modelo.py` o monta no Blockbench;
`exportar_modelo.py` gera o que o jogo lê; `gerar_extras.py`, o ovo gerador, a barra e o rabisco do Bestiário. O modelo antigo está em
`antigo/`.

## King Lurker refeito — versão 0.66.0

Modelo, textura, animações e luta novos, feitos a partir da imagem de referência. Os antigos não são mais usados. Ele tem **9 blocos de
altura** até a ponta da galhada e cerca de **15 de comprimento**, do focinho ao ferrão: são as proporções da imagem.

### Invocação: O Usurpador

1. Faça a **Coroa do Usurpador**, uma cópia de cobre da coroa dele: pepitas de ouro nas pontas de cima, vidraça azul-clara no meio, uma
   teia embaixo dela e quatro lingotes de cobre dos lados.
2. Use-a na cabeça **à noite**. Os monstros comuns tomam você pelo rei: não atacam, param e abaixam a cabeça. Chefes não caem nessa.
3. Dois avisos depois (cerca de **1 minuto** de uso), o rei verdadeiro surge num clarão perto de você e toma a coroa. Ele precisa de um
   lugar aberto; se não couber, a coroa avisa e espera.

Tirar a coroa faz o tempo voltar. O ovo gerador e os comandos continuam funcionando.

### Golpes e corpo

- **Golpes no compasso da animação:** mordida, duas garras seguidas, galhada que arremessa, pisoteio e varrida do abdome para quem está
  atrás. Cabeça, pescoço, peito e abdome têm cada um a sua caixa de colisão.
- **Esquiva com fôlego:** ele desvia de projéteis e de 6 em cada 10 golpes, mas depois de **4 esquivas seguidas** fica ofegante por
  **3 s** e não desvia de nada, nem de flechas.

### Habilidades

| Habilidade | O que faz | Como escapar |
|---|---|---|
| Campo de Força | Invulnerável por 5 s | 300 de dano o estilhaçam e o atordoam |
| Raio Gama | Feixes violeta que saem da **boca**, em até 3 alvos | Quebre a linha de visão |
| Meus Filhos | O abdome bota 7 ovos dourados; cada um solta de 1 a 3 monstros | Dois golpes quebram um ovo antes de chocar |
| Salto Temporal | Faíscas roxas e laranja se juntam onde ele vai cair | Saia de perto das faíscas |
| Explosão Monstruosa | A vela acende de baixo para cima; cheia, ele explode | A vela mostra quanto tempo falta |
| Soldados | 2 a 6 Megahorns chegam voando em cunha e montam guarda em volta dele | Só saem do posto se alguém se aproxima dele ou os fere |
| Decreto Real | "Ajoelhe-se", "Não olhe para o rei" ou "Não pare" | Agache, vire o rosto ou continue andando |
| Ferrão Real | O abdome se curva sobre as costas e atira ácido, que deixa poças | Ande de lado e saia das poças |
| Mapa Astral | Fios de luz o ligam aos filhos, que dividem com ele o dano | Mate os filhos ligados |
| Barreira Primordial | Quatro paredes laranja cercam a luta e se fecham | Quebre uma delas (250 de dano) |
| O Herdeiro | Coroa um filho, que cresce e fica mais forte; o rei se cura em dobro | Mate o filho coroado |

Os danos novos ficam em `king_lurker` na configuração: `force_field`, `royal_decree`, `royal_sting`, `acid_pool` e `barrier_health`.

A **Coroa do King Lurker** foi redesenhada igual à da imagem. Os sons novos são sons do Minecraft com outro tom.

### Flor do Lushfiend

A flor do Chamado da Natureza não atravessa mais a criatura. O jogo mede a cabeça como ela está desenhada naquele instante, com
capacete, chifres ou lã, e abre as pétalas acima dela, num caule do tamanho necessário. A coroa do herdeiro usa a mesma medida.

### Arquivos

`Recursos/king_lurker`: `modelo.py`, `pintura.py` e `animacoes.py` descrevem o rei; `construir_modelo.py` o monta no Blockbench;
`exportar_modelo.py` gera o que o jogo lê; `gerar_obras.py` faz os ovos, o ácido, a muralha e as coroas; `gerar_extras.py`, o
ovo gerador, a barra e o rabisco do Bestiário. O modelo antigo está em `antigo/`.

## Quedas, narinas e criaturas do Lushfiend — versão 0.65.1

- **Quedas pela altura, e não pelo tempo no ar:** Lushfiend, Made In Sauron, Royal Saurophaganax e Zasworder só batem os pés no chão
  depois de cair **5 blocos ou mais**. Degraus menores são descidos sem parar de andar. A pose de queda aparece a partir de 3 blocos.
- **Lushfiend:** as narinas não brilham mais.
- **Chamado da Natureza:** enquanto uma criatura tem a flor dele na cabeça, o Lushfiend não a escolhe como alvo, e nenhum golpe ou
  habilidade dele a fere, mesmo que ela o tenha atacado antes. Solta, ela volta a ser presa.

## Lushfiend refeito — versão 0.65.0

Modelo, textura, animações e luta novos, feitos a partir da imagem de referência. Os antigos não são mais usados. Ele tem **8 blocos de
altura** e quebra o que estiver no caminho, para não ficar preso nas cavernas.

### Invocação: a Flor Adormecida

1. Procure nas **cavernas exuberantes** uma flor rosa gigante no chão, que brilha um pouco e tem batimentos.
   É rara: cerca de uma a cada 30 chunks de caverna exuberante.
2. Ela não quebra com nada. Corte-a com uma **tesoura** (qualquer um dos botões do mouse).
3. A flor era a juba dele. O chão treme, e ele se levanta ali mesmo, com a flor no pescoço.

Matar axolotes **não o chama mais**, e a opção `axolotl_kills` saiu da configuração. A flor só nasce em **chunks novos**; no criativo ela
está na aba de chefes.

### Golpes e corpo

- **Golpes no compasso da animação:** mordida, duas garras seguidas, pisão que treme o chão e chicotada da cauda.
- **A juba reage à luz:** abre no sol, quando ele se cura 4 vezes mais rápido, e fecha no escuro.
- **Fogo** queima o musgo do corpo e corta **toda a cura por 8 s**.
- **Ponto fraco:** a esmeralda do peito aparece enquanto ele prepara e dispara o raio. Um golpe nela dói 1,5 vez, cancela o ataque e o
  deixa tonto.
- **Segunda fase, abaixo de 50% da vida:** a juba floresce por inteiro, as placas brilham em verde, as recargas caem para 75% e uma
  habilidade puxa a outra.

### Habilidades novas

| Habilidade | O que faz | Como escapar |
| --- | --- | --- |
| **Silêncio!** | Por 8 s, quem corre, pula, quebra um bloco ou ataca recebe uma mão de pedra por baixo: 200 | Andar agachado e esperar |
| **Esporos da Juba** | Uma nuvem rosa, que dá lentidão e depois sono, e uma verde, que envenena | Sair da nuvem |
| **Coração de Esmeralda** | As placas acendem da cauda à nuca e a boca dispara um raio verde: 45 por pulso. Espinhos de pedra nascem por onde ele passa: 180 | Acertar a esmeralda, ou correr de lado |
| **Chuva de Placas** | As placas das costas caem em volta de você (220 cada) e cipós as ligam numa cerca que machuca | Cortar um trecho da cerca |
| **Tapete Vivo** | Uma onda de musgo e pedra corre pelo chão: 260 | Pular |
| **Raízes Sugadoras** | Prendem você e passam a sua vida para ele: 35 por vez, e ele cura o dobro | Cortar a raiz, que também o interrompe |
| **Jardim Carnívoro** | De 3 a 5 flores que mordem: 110 | Fogo as mata na hora |

### Habilidades melhoradas

- **Mãos Exuberantes** ganham a **Palma**: duas mãos gigantes se fecham com você no meio (350).
- **Cipó Selvagem:** o cipó que segura pode ser cortado.
- **Toca Perigosa:** ele nada debaixo da terra só com as placas para fora e sai num gancho (320).
- **Lançamento de Rocha:** arranca um pedaço de verdade do terreno, bem maior, que se parte em estilhaços (300, e 90 cada estilhaço).
- **Balanço no Cipó:** prende o cipó no teto, ou na borda do lugar alto se não houver teto, e termina num pisão com onda de choque (260).
- **Chamado da Natureza:** as criaturas controladas ficam com uma flor rosa na cabeça. Cortá-la ou bater nela as liberta.

Todos os danos ficam em `ucdm-bosses.toml`, seção `lushfiend`.

**Arquivos**, em `Recursos/lushfiend/` (os antigos estão em `antigo/`):

| Arquivo | O que faz |
| --- | --- |
| `referencia.png` | A imagem de referência. |
| `modelo.py`, `pintura.py`, `animacoes.py` | Os cubos e ossos, a textura e as 33 animações. |
| `construir_modelo.py` | Monta tudo no Blockbench (MCP na porta 3000) e grava o `.bbmodel`. |
| `exportar_modelo.py` | Leva o modelo ao jogo, com os golpes espelhados, os brilhos, o corpo queimado e as posições dos ossos. |
| `gerar_brotos.py` | As mãos, flores carnívoras, placas, cercas, espinhos, raízes e a Flor Adormecida. |
| `gerar_extras.py` | A flor que ele deixa, o emblema da barra de chefe e o rabisco do Bestiário. |
| `ver.py`, `folha.py`, `confere.py`, `camera.py` | Desenham e conferem o modelo e as animações fora do jogo. |

São do Minecraft (Mojang): os sons, com outro tom, as partículas e as texturas dos blocos na rocha e no Tapete Vivo.

## Rasantes sem linhas de aviso — versão 0.64.1

- As **Asas de Aço** do Aerocolossus não desenham mais as linhas de aviso antes de cada rasante. O aviso agora é o próprio movimento: ele se
  alinha com a presa, com um som, antes de avançar.

## Aerocolossus refeito — versão 0.64.0

Modelo, textura, animações, voo e luta novos, feitos a partir da imagem de referência. Os antigos não são mais usados.

### Invocação: Empinar Pipa

1. Faça a **Pipa da Tempestade**: um olho do Ender no centro, quatro membranas de phantom em cruz, gravetos nos dois cantos de cima e
   linha nos dois de baixo. A receita aparece no JEI.
2. Durante uma **tempestade de raios**, suba a **altura 110 ou mais** do Overworld, a céu aberto, e empine a pipa.
3. Segure a linha. Depois de alguns segundos um raio desce por ela, e um **olho roxo gigante** se abre nas nuvens e olha para você.
4. O olho se fecha, e alguma coisa morde a pipa. A pipa é perdida; recolhê-la antes disso cancela tudo.

Voar de élitro na tempestade **não o chama mais**. A altura fica em `aerocolossus.summoning.kite_height`.

### Voo e golpes

- **Voa como ave de rapina:** circula acima da presa, mergulha, golpeia ao passar, afasta-se e volta. Ainda pousa para andar e lutar no chão.
- **Golpes no compasso da animação** (430 cada; o das asas causa metade):
  - no chão: mordida, garras, varrida da cauda, corte vertical com a pena da cauda e golpe das asas;
  - no ar: as duas garras, mordida, chicotada da cauda e golpe das asas;
  - o golpe das asas arremessa todos à frente e devolve flechas.
- **O olho é o ponto fraco:** uma flecha no olho enquanto o Raio carrega cancela o ataque e o atordoa por 2 s.
- **Segunda fase, abaixo de 50% da vida:** a tempestade se fecha, o ouro e o olho ardem e as recargas caem para 60%.

### Habilidades novas

| Habilidade | O que faz | Como escapar |
| --- | --- | --- |
| **Rapina** | Mergulha, agarra a presa com os pés, sobe uns 35 blocos e a arremessa: 300, mais a queda | Causar 3% da vida dele enquanto ele sobe, ou jogar uma pérola do Ender |
| **Olho do Furacão** | Uma parede de vento por 12 s. Só o centro é calmo, e ele anda. 70 a cada meio segundo para quem fica para trás | Andar junto com o centro |
| **Lâminas de Vento** | Quatro batidas de asa, quatro lâminas de ar que cortam blocos. 220 cada | Pular as deitadas, dar um passo para o lado das que vêm em pé |
| **Chuva de Penas** | A cauda dispara penas douradas que ficam cravadas e depois voltam para ele. 90 cada, na ida e na volta | Não ficar entre as penas e ele |
| **Corrente Descendente** | O ar acima de um círculo marcado desaba. 350, e derruba quem voa de élitro | Sair do círculo |
| **Vácuo** | Suga o ar de uma esfera por quase 3 s, puxa todos, tira o fôlego e devolve tudo de uma vez. Até 400 | Uma parede entre vocês (vidro não serve) |

### Habilidades melhoradas

- **Asas de Aço:** as bordas das asas viram lâminas de luz **só durante o golpe**.
- **Dança dos Ciclones:** ciclones que se encostam viram um maior. Os que passam por lava ou fogo **pegam fogo**.
- **Mergulho da Broca:** entra no chão, some, o chão racha e ele **irrompe debaixo da presa** (380).
- **Nem Mais um Passo:** uma parede protege do grito, que **estilhaça vidros**.
- **Tornado de Almas:** cada 5% de vida que ele perde enfraquece o tornado. As criaturas mortas giram dentro dele como almas.

### Modelo

- O tamanho é o mesmo: **21 blocos de envergadura**. As asas são de membrana, desenhadas à parte para dobrar sem se soltar dos dedos.
- **Caixas de acerto:** o corpo tem 4,5 × 5,6 blocos (era 6 × 6,5) e, no ar, não conta mais o espaço vazio debaixo dele. Cabeça, peito e
  cauda têm caixas próprias, que acompanham a animação.
- A **Pena de Aço** agora é a pena da ponta da cauda: ouro por fora, aço por dentro.

### Correção nas invocações

- Os monstros chamados por **Dryoskel, King Lurker, Rocket Tyrant e Xal'thurion** nascem sempre perto deles. Antes, sem espaço por perto,
  um monstro grande (um Ghast, por exemplo) podia nascer na superfície, longe da luta.

**Arquivos**, em `Recursos/aerocolossus/` (os antigos estão em `antigo/`):

| Arquivo | O que faz |
| --- | --- |
| `referencia.png` | A imagem de referência. |
| `modelo.py`, `pintura.py`, `animacoes.py` | Os cubos e ossos, a textura e as 50 animações. |
| `construir_modelo.py` | Monta tudo no Blockbench (MCP na porta 3000) e grava o `.bbmodel`. |
| `exportar_modelo.py` | Leva o modelo ao jogo e gera o brilho, o ouro, as folhas das asas e as posições dos ossos. |
| `gerar_pipa.py`, `gerar_extras.py` | A pipa e as penas douradas; a barra de chefe, o rabisco do Bestiário e a Pena de Aço. |
| `ver.py`, `folha.py`, `confere.py`, `camera.py` | Desenham e conferem o modelo e as animações fora do jogo. |

Os sons e as partículas são do Minecraft (Mojang), com outro tom.

## Bogaras demais nos rios — versão 0.63.2

- **Causa:** desde a 0.51.0, para funcionar nos geradores submersos, o Bogaras podia nascer dentro da água, e não só na margem. O rio inteiro
  virou lugar para ele, quase sem outro monstro para disputar.
- **Agora:** ele nasce 6 vezes menos, e nunca com 2 ou mais Bogaras a até 64 blocos. Os geradores e os ovos continuam iguais.
- Os que já estão no mundo somem sozinhos quando você se afasta, como qualquer monstro.

## A Gaia imortal — versão 0.63.1

- **O que acontecia:** em chamas, a Gaia recebe o dobro do dano. Com o `/kill`, que já é o maior dano possível, o dobro virava infinito, e a
  conta da armadura deixava a vida dela em `NaN` (não é um número): nem viva, nem morrendo. Ela ficava parada para sempre, e nada mais a feria.
- **Correção:** o `/kill` não é mais dobrado, e nenhuma criatura do mod recebe dano infinito. Antes, um golpe infinito de outro mod travava
  qualquer chefe do mesmo jeito.
- **Mundos antigos:** quem já estava preso assim morre sozinho assim que o chunk carrega, com a animação e os itens de sempre.
- O Escudo Natural da Gaia não barra mais o `/kill`.

## Monochromatic: movimento, cauda e animações — versão 0.63.0

- **A cauda não entorta mais:** o corpo atrás do peito fica sempre sobre o caminho que ele percorreu, também quando para, vira ou usa uma
  habilidade. Antes, a cauda inteira girava com ele como uma vara, e cada junta somava a torção das anteriores. As caixas de acerto
  seguem o mesmo caminho.
- **Anda:** rasteja no chão, de peito erguido, até alvos a menos de 30 blocos. Sobe degraus de até 2 blocos e derruba as árvores à frente.
- **Voa quando precisa:** alvo a mais de 30 blocos, mais de 7 blocos acima ou abaixo, parede no caminho, água, lava ou falta de chão. Acelera
  e freia aos poucos, contorna o que está à frente em vez de parar nele e pousa quando o alvo volta a ficar perto (22 blocos).
- **Velocidade da Luz quebra blocos:** as três investidas atravessam qualquer parede. Só bedrock, blocos indestrutíveis e o limite do
  mundo as param. Vindo de cima, ele se nivela aos pés do alvo em vez de cavar.
- **Animações:** todas refeitas, com duas novas, a de rastejar e a de pairar. A cabeça se vira para o alvo antes do corpo, o peito se inclina ao
  subir, descer e fazer curvas, e só a Rabada, o teletransporte e o despertar tiram o corpo do caminho.

## Royal Saurophaganax refeito — versão 0.62.0

Modelo, textura e animações novos, feitos a partir da imagem de referência. Os antigos não são mais usados.

- **Modelo:** 99 cubos em 32 ossos, montado no Blockbench. É desenhado a **2,39×**: ~16,6 blocos de comprimento e ~7 de altura até a
  crista, **5% menor que o Made In Sauron** (comparando os modelos desenhados).
- **Juntas corrigidas:** a canela desce até o calcanhar, o dedo de trás nasce de dentro do pé, o braço cobre o cotovelo e a coxa cobre o
  joelho. Nada fica solto em nenhuma animação.
- **Caixas de acerto:** o corpo tem 4 × 5,7 blocos (era 6,4 × 7,6). Cabeça, pescoço, peito e cauda (em quatro partes) têm caixas próprias,
  que acompanham a animação.
- **Movimento:** passo, corrida e disparada seguem a distância percorrida, e o pé no chão não escorrega. Cada passo faz som e levanta
  terra. Ao cair de um lugar alto, ele aterrissa com peso e se firma antes de seguir.
- **Ouro em brasa:** a crista e os bordados se acendem quando ele usa fogo ou dá a cristada.

**Golpes físicos** (380 cada; antes só havia uma mordida, que feria antes de a boca chegar):

| Golpe | Quando | Acerta em |
| --- | --- | --- |
| Mordida | À frente, até 8,7 blocos | 0,5 s |
| Cristada | À frente, até 8,9 blocos; põe fogo por 5 s e arremessa para cima | 0,6 s |
| Garras | À frente, até 6,3 blocos; as duas mãos, 190 cada, começando pela do lado do alvo | 0,5 e 0,65 s |
| Cauda | Alvo dos lados ou atrás, até 10 blocos; ele gira a traseira para o alvo, varre e arremessa | 0,65 a 0,9 s |
| Pisão | Dois ou mais por perto (ou às vezes): raio de 6 em volta do pé | 0,7 s |

**Habilidades, no compasso da animação** (danos e recargas não mudaram):

| Habilidade | Animação e momento do efeito |
| --- | --- |
| Lança-chamas | Ergue a cabeça e enche o peito; o jato sai da boca de 0,75 a 3,75 s |
| Bolas de Fogo | Uma cuspida a partir de 0,7 s e outra a cada 0,3 s; a animação tem 3, 4 ou 5 trancos, conforme o número de bolas |
| Chuva de Magma | Cospe lava para o céu de 0,6 a 2 s; depois **pisa três vezes** (2,4, 3,2 e 4 s) enquanto o magma cai |
| Fogo Escaldante | O sol incha à frente da boca escancarada e sai no arremesso da cabeça, aos 4 s |
| Mayfly | Dispara abaixado até sumir no vento; ao reaparecer, **aterrissa e ruge** antes de voltar ao ataque (1,2 s) |

**Arquivos**, em `Recursos/saurophaganax/`:

| Arquivo | O que faz |
| --- | --- |
| `referencia.png`, `referencia_vistas.png` | As imagens de referência. |
| `modelo.py`, `pintura.py`, `animacoes.py` | Os cubos e ossos, a textura e as 19 animações. |
| `construir_modelo.py` | Monta tudo no Blockbench (MCP na porta 3000) e grava `saurophaganax.bbmodel`. |
| `exportar_modelo.py` | Leva o modelo ao jogo, gera o brilho, o ouro e os golpes espelhados e grava `saurophaganax_paths.json`. |
| `ver.py`, `folha.py`, `camera.py` | Desenham o modelo e as animações fora do jogo, para conferir. |

Os sons dos golpes e dos passos são do Minecraft (Mojang).

## Gaia de patas no chão e outros ajustes — versão 0.61.0

### Mater Natura Gaia

- **Anda.** No chão, ela vai até a presa sobre as quatro patas, com o passo no ritmo do terreno: a pata que pisa fica onde pisou. Cada
  uma faz som e levanta terra. Sobe degraus de até 2 blocos e afasta as folhas do caminho; troncos e pedras, não.
- **Voa só quando precisa:** o alvo está mais de 6 blocos acima (ou abaixo), a mais de 28 de distância, há algo que ela não consegue
  contornar por 1,5 s, ela está em água funda ou na lava, ou usa o Voo Supersônico. Perto da presa, pousa de novo.
- Animações novas para andar, decolar e pousar, e uma versão com as patas no chão de cada golpe e habilidade, no mesmo tempo da versão em voo.
- **Madeira mais escura**, com o musgo num tom mais fechado para acompanhar.

### Made In Sauron

- **30% maior** (de 1,65× para 2,15×). As caixas de acerto, o alcance dos golpes e o pisão cresceram na mesma medida. A investida parte de
  um pouco mais longe. O dano e o raio das habilidades são os mesmos.
- No **Laboratório Maximus**, ele fica 2 blocos mais à frente na jaula, para a cauda caber. Em laboratórios já gerados, a ponta da cauda
  atravessa o vidro.

### Kakareko

- A **Parede Falsa** saiu, e com ela os portais de carvão e redstone. No lugar entra o **Passo do Pesadelo**, um teleporte de Enderman:
  treme, some e surge ao lado do alvo, berrando. Nenhum bloco é mexido. Um portal salvo num mundo antigo devolve os blocos ao carregar.
- **Combustível de Pesadelo:** cada morte cura **8%** da vida dele, não mais 50%.

### Detalhes

- **Cubos em conflito:** na Gaia e no Made In Sauron, faces de cubos diferentes ficavam no mesmo plano e piscavam. Agora
  `Recursos/sem_conflito.py` procura e separa essas faces sempre que os modelos são montados, e nenhuma sobrou nos dois.
- **Conquista do Sageki Kyiozaki:** agora se chama **"Hemorragia Divina"**. Antes tinha o mesmo nome da do Scathrax, "Doador Universal".
- **Golpes cortados:** o Made In Sauron e o Zasworder às vezes começavam um golpe e o trocavam por outro no instante seguinte, cortando
  a animação. Agora o golpe que começa vai até o fim.
- Testes: Gaia andando e subindo um degrau, decolando para um alvo no alto e pousando perto de um no chão; o Passo do Pesadelo; os portais
  antigos devolvendo os blocos; e a cura de 8%.

## Pyrotitan: habilidades novas e a Afronta ao Fogo — versão 0.60.0

Quatro habilidades novas, quatro melhoradas e outro jeito de chamá-lo.

### Invocação: Afronta ao Fogo

O gelo é o elemento de Cryoloft, o rival dele. Colocá-lo na lava é uma ofensa pessoal.

1. No **Nether**, jogue um **gelo azul** (o item, com a tecla de largar) num **lago de lava** de uns 18 blocos de largura. Só um é
   gasto; o resto da pilha volta para você. Numa poça pequena demais, nada acontece: o gelo volta e aparece um aviso.
2. Em 3 s, a lava congela em obsidiana num raio de 9 blocos.
3. Por mais 6 s, a obsidiana racha: a luz corre pelas rachaduras em fogo comum, depois azul, verde e negro, e o chão treme cada vez mais.
4. Ele explode para fora, voando sobre o lago, e ruge. A lava volta a ser lava. Lajes de obsidiana caem em volta e servem de abrigo.

O banho de lava de 30 s, que o chamava sem querer, **não existe mais** (nem a opção `pyrotitan.summoning.lava_seconds`).

### Habilidades novas

| Habilidade | Quando | O que faz | Como escapar |
| --- | --- | --- | --- |
| **Investida do Minotauro** | No chão, a 12–52 blocos | Raspa o casco duas vezes (1,2 s) e corre até 50 blocos com os chifres baixos, atravessando paredes e deixando um rastro de lava que seca sozinho. 650; o alvo é jogado para o alto e os outros, para o lado | Ele quase não faz curva. Se bater em **obsidiana** (ou algo tão duro, com 2 blocos de altura ou mais), fica **3 s tonto** |
| **Coluna Vulcânica** | No chão, a até 42 blocos | Crava as garras no chão e empurra três vezes. A cada vez, o chão acende sob cada presa (até 6) e, 0,9 s depois, sobe um gêiser de magma de 14 blocos. 350 e joga para cima | Sair do círculo |
| **Correntes de Magma** | No chão, a 9–34 blocos, com o alvo à vista | Prende até 3 alvos, puxa todos em três trancos (40 a cada 5 ticks) e desce os dois punhos neles. 900 | Uma parede entre vocês na hora do lançamento, ou uma pérola do ender depois |
| **Vendaval de Cinzas** | Da 2ª fase em diante, no chão ou no ar | Uma batida de asas empurra todos em 26 blocos (150) e cobre a área de cinza por 10 s. Dentro dela não se enxerga nada a poucos blocos, só os **olhos dele** | Sair da nuvem |

Outros chefes levam o dano, mas não são empurrados, puxados nem arremessados.

### Habilidades melhoradas

- **Lança-chamas:** cada mão solta um cone em camadas, como o do Made In Sauron, na cor do fogo dele. O fogo leva um tempo para chegar
  longe, então o jato se curva quando ele se vira. Ao bater numa parede, **se espalha por ela** e queima quem estiver ao lado; quem está
  atrás fica protegido.
- **Mergulho Nuclear:** enquanto ele sobe, a cratera aparece **marcada no chão** e segue o alvo. Quando ele começa a descer, a marca para,
  e é ali que ele cai. Antes, ele corrigia a queda até o último instante.
- **Absorção de Calor:** ele bebe o calor, e o calor acaba. A lava vira **obsidiana**, o magma vira pedra-negra e o fogo se apaga. A cura
  (4% por segundo) só vem enquanto houver o que beber; a lava que só escorre não cura.
- **Arremesso de Montanha:** a rocha passou de 4 para **10 blocos de largura**, com umas 400 pedras. A do Lord Golem tem no máximo 90 e
  5,6 blocos de largura. Ele a arranca de um buraco do mesmo tamanho, e o esmagamento e a explosão cresceram junto. O dano é o mesmo (700).

### Detalhes

- **8 animações novas** (preparo, corrida, cabeçada, tontura, vendaval no chão e no ar, coluna e correntes), feitas no mesmo processo da
  0.59.0. O dano sai no instante certo de cada uma.
- **Configuração**, em `pyrotitan.skill_damage`: `horn_charge`, `ash_gale`, `volcanic_column`, `magma_chains` e `chain_slam`.
- Os sons novos são do Minecraft (Mojang), mais graves.
- Código: `PyrotitanEntity`, `PyrotitanCall`, `PyrotitanEffects` e `SauronBreath` (o cone é compartilhado). Testes: `PyrotitanGameTests`.

## Pyrotitan refeito — versão 0.59.0

Modelo, texturas, animações e golpes do Pyrotitan refeitos do zero a partir da imagem de referência do autor. As habilidades, os
fogos, as fases e a invocação são os da [seção dele](#pyrotitan--guardião-elementar-do-fogo-versão-0220).

- **Modelo:** 134 cubos em 49 ossos, montado no Blockbench, com uns 15,5 blocos até o alto da cabeça. As membranas das asas são
  malhas presas aos dedos: esticam, dobram e batem junto com eles, sem se soltar.
- **Texturas:** as quatro peles (vermelha, azul, verde e negra), os olhos e os três estágios de veios foram refeitos.
- **28 animações novas:** parado, andar, correr, pairar e voar; cinco golpes; uma ou mais por habilidade; núcleo exposto, rugido e
  morte. Uma passa para a outra aos poucos, e os cascos acompanham a distância percorrida, sem deslizar.
- **Golpes no tempo certo.** O dano cai quando o punho, os chifres ou as garras chegam, e não mais no começo do movimento. Quem sair
  do alcance antes disso escapa:

| Golpe | Acerta em | O que faz além do dano |
| --- | --- | --- |
| Gancho (direito ou esquerdo, conforme o lado do alvo) | 0,5 s | Joga para o lado |
| Marretada com os dois punhos | 0,65 s | Treme o chão |
| Chifrada | 0,55 s | Joga para cima |
| Garras (no ar) | 0,4 s | Empurra para longe e para baixo |

- **Habilidades saindo do corpo dele:** as chamas saem das palmas, a Pyrodama infla sobre as duas mãos erguidas, a montanha fica entre
  elas, a Supernova cresce no peito e o Punho Pistão esquenta só o braço direito.
- **Passeio no Asfalto:** no fim, ele arranca as vítimas do chão, ergue os punhos e só então as solta.
- **Núcleo exposto:** ele cai de joelhos e não faz nada durante os 4 s. Antes, continuava lutando.
- **Hitbox:** ajustada ao corpo novo (5,2 × 15,4), com caixas próprias para a cabeça e o peito.
- Tudo sai de `Recursos/pyrotitan/` (`modelo.py`, `pintura.py`, `animacoes.py`, `construir_modelo.py` e `exportar_modelo.py`); a
  versão antiga ficou em `antigo/`. No jogo: `PyrotitanRenderers` e `PyrotitanWings`. Testes: `PyrotitanGameTests`.
- Os sons continuam os do Minecraft (Mojang), quase todos do Ender Dragon e do Ravager, mais graves.

## Habilidades de Made In Sauron melhoradas — versão 0.58.0

As tabelas de [Habilidades e condições](#habilidades-e-condições) já trazem os números novos. O que mudou:

- **Dano:** golpes físicos de 300 para 400, a escala das Anomalias.
- **Eletrocinese** no lugar da Trovoada: choques em cadeia, das mãos dele de um alvo ao outro.
- **Bolas de fogo próprias**, com 100 de dano e que podem ser rebatidas nele.
- **Lança-chamas** no estilo do Royal Saurophaganax: cone em camadas, fitas de ouro derretido, rolos e línguas de fogo; ele se
  curva com a varredura da cabeça e floresce contra a parede que o detém.
- **Empurrão** limitado a 40 blocos (eram 300) e em todos dentro da esfera; **puxão** que atravessa paredes fracas e emenda em mordida ou chifrada.
- **Tremor** no esconderijo do alvo; **meteoros** marcados no chão, três deles antecipando a corrida; **salto** de 1 a 2 s, com o pouso marcado.
- **Investida** que arrebenta blocos, mas o atordoa por 2 s contra os densos demais.
- **Adaptação** visível no corpo e sob a barra, com teto de 75%; **absorção de calor** que esfria o que bebe.
- **Desempenho:** o terreno destruído pelo tremor e pelo salto sai em lotes, sem uma atualização por bloco.
- Sons: os do Lança-chamas e do cuspe são os do Royal Saurophaganax, e o choque é o do Electronite; os demais são do Minecraft (Mojang).
- Testes: `SauronAbilityGameTests` cobre a corrente e as paredes, o empurrão, o puxão, a investida contra titânio, obsidiana e
  netherita, os meteoros, o fogo contra paredes e a bola devolvida; `BossConfigGameTests`, a passagem dos padrões antigos aos novos.

## Fluidos de verdade — versão 0.51.0

O veneno, o neon, o vidro derretido, o molho de pimenta e o vinho deixaram de ser blocos e viraram **fluidos**, como a água
e a lava: correm, caem em cascata, empurram quem está dentro e são levados em **balde**. Nenhum cria fontes novas.

| Fluido | Corre | Em quem cai nele | Quem não sente nada | Balde (sem forma, com um balde vazio) |
|---|---|---|---|---|
| **Veneno** (`venom`) | 7 blocos, com metade da pressa da água | Veneno II | Giga Lurker e os imunes a veneno | Bola de slime e 2 olhos de aranha |
| **Neon Líquido** (`neon_pool`) | 7 blocos, como a água | Veneno termojurássico | Sauronyx e Rusted | Presa de Sauronyx, olho de aranha e pó de pedra luminosa |
| **Neon Laranja Líquido** (`rusted_neon`, 0.91.0) | 7 blocos, como a água | Veneno termojurássico | Sauronyx e Rusted | Só nos Ninhos de Rusted, sem receita |
| **Vidro Derretido** (`molten_glass`) | 3 blocos, como a lava | Queima como a lava; não se nada nele | Shogalla e os imunes a fogo | 4 vidros e pó de blaze |
| **Molho de Pimenta** (`pepper_sauce`) | 3 blocos, grosso | Põe fogo por 4 s | Pipimentox e os imunes a fogo | 4 pimentas |
| **Vinho** (`wine`) | 7 blocos, como a água | Náusea | Berinkong | 4 parreiras |

- Os donos (Giga Lurker, Sauronyx, Shogalla, Pipimentox e Berinkong) andam pelo fundo do próprio fluido sem nadar, sem
  se afogar e sem ser levados.
- **Vidro derretido e água** viram vidro: laranja onde era fonte, comum onde corria. Neon e vidro derretido iluminam.
- Os baldes também funcionam em ejetores e nos tanques de outros mods. Dentro de cada fluido a vista fica da cor dele.
- **Construções:** as poças foram conferidas para não vazar. Na Vinícola, o vinho desce do pilar da fonte para a bacia. Na
  Fábrica, a cuba que estourou está vazia e o molho empoçou no chão.
- **Mundos já criados:** os blocos antigos viram fontes do fluido no mesmo lugar e podem escorrer se algo mexer perto deles.
  Os blocos que estavam no inventário ou em baús viram baldes.
- Código: `Liquids` e `LiquidsClient`. Texturas: `gerar_texturas.py`. Testes: `LiquidsGameTests` e `SurfaceSitesGameTests`.
  O balde e os sons são do Minecraft (Mojang).

## Construções dos mobs: Grandes construções — versão 0.50.0 (quarta leva)

| Construção | Mob | Onde | O que tem |
|---|---|---|---|
| **Fábrica de Molho de Pimenta** (`pepper_factory`) | Pipimentox | Savanas, desertos e planícies | Galpão de tijolos com telhado em dente de serra e letreiro de pimenta; três cubas de molho (uma estourou), esteira de vidros, escritório, passarela, duas chaminés (uma ainda solta fumaça) e a plantação de pimenta; 2 geradores e 4 baús |
| **Estufa de Morangos** (`strawberry_greenhouse`) | Morangoceratops | Savanas, planícies e taigas de pinheiros gigantes | Estufa de vidro e cobre com cúpula, tomada pelas plantas, com canteiros de morango e morangos gigantes. Vivem ali **2 Morangoceratops e um filhote**; 4 baús |
| **Vinícola Abandonada** (`jungle_winery`) | Berinkong | Selvas e planícies | Casa de telhas com parreiral e uma fonte de vinho. Uma escadaria desce até a adega dos tonéis gigantes, de onde nasce a árvore que atravessou a casa; 2 geradores e 4 baús, um deles dentro de um tonel |
| **Resort Abandonado** (`beach_resort`) | Bananossauro | Praias e costas rochosas | Hotel de dois andares meio desabado, piscina com toboágua, guarda-sóis, quiosque, bangalô e bananeiras com cachos; 2 geradores e 5 baús |
| **Usina Inundada** (`flooded_power_plant`) | Bogaras | Rios, praias e pântanos | Salão com três turbinas debaixo d'água, sala de controle, ponte rolante, barragem com comportas e torre de transmissão; 2 geradores submersos e 5 baús, dois no fundo |
| **Arena de Pedra** (`stone_arena`) | Stonestake | Savanas e planícies | Arquibancadas, corredor por baixo delas, dois andares de arcos, camarote com dossel e muros arrombados a chifradas; 2 geradores e 4 baús |
| **Santuário dos Ulliemurus** (`saurian_sanctuary`) | Ulliemurus | Planícies e savanas | Oito torres da altura do pescoço deles (duas caíram), com cochos no alto, arcos com trepadeiras e uma estátua num espelho d'água. Vivem ali **2 Ulliemurus e um filhote**; 4 baús no alto das torres |

- `/ucdm locate <nome>` acha todas. Os moradores fixos (Morangoceratops e Ulliemurus) não voltam depois de mortos.
- **Baús:** sempre têm algo do mob, mais comida e minérios; platina e adamantita são mais comuns que titânio, sem cobalto.
- **Blocos novos** (`WorksBlocks`, na aba Blocos, todos com receita):
  - **Molho de Pimenta** e **Vinho:** são fluidos (versão 0.51.0).
  - **Parreira:** trepadeira, frutas doces e corante roxo.
  - **Bloco de Morango:** nove morangos.
  - **Bobina Elétrica:** solta faíscas, ilumina, dá um choque e empurra quem encosta, menos o Bogaras e quem calça as Nadadeiras dele (0.71.0). Cobre, redstone e ferro.
- **Geração:** as sete entraram no sorteio `surface_sites`. Para as construções não ficarem mais raras, a distância média
  entre elas caiu de 14 para 12 chunks.
- O resort pode avançar sobre o mar por um dos lados, com a fundação indo até o fundo.
- **Bogaras:** agora também nasce de geradores debaixo d'água.
- **Stonestake e Pipimentox** não quebram mais blocos com conteúdo (baús, geradores, fornalhas) quando investem ou arremessam.
- Os moldes vêm de `Recursos/estruturas/gerar_grandes.py`, com as mesmas conferências da leva anterior. Os demais blocos são
  do Minecraft (Mojang).
- Só vale para chunks novos. Testes: `SurfaceSitesGameTests`.

## Ovos de monstros — versão 0.49.0

Os ovos feitos de blocos dos ninhos viraram ovos de verdade, que chocam. Só existem nessas construções: não têm receita,
não saem em baús e nenhum monstro os põe.

| Ovo | Onde | Quantos |
|---|---|---|
| `megaloraptor_egg` | Ninho de Megaloraptor | 5 |
| `ultravenator_egg` | Ninho de Megaloraptor | cada um dos 5 pode ser dele (1 em 16) |
| `sauronyx_egg` | Ninho de Sauronyx | 3 |
| `rusted_egg` (0.91.0) | Ninho de Rusted | 3 |
| `arkarnis_egg` (0.92.0) | Cripta de Ossos | 4 |
| `arvoris_egg` (0.93.0) | Ninho de Arvoris | 3 (deles sai um filhote que pode ser domesticado) |
| `giga_lurker_egg` | Poço de Veneno | 4 (um quinto ninho já está vazio e outro guarda um baú) |
| `boongalong_egg` | Ponte de Basalto | 7 |
| `ice_lurker_egg` | Geleira dos Lurkers | 3 |
| `fire_lurker_egg` | Ninho em Brasa | 4 |

- **Chocar:** com um jogador por perto, o ovo racha duas vezes e se abre, em uns 10 minutos no total (varia). No
  Pacífico ele espera. Quanto mais perto de abrir, mais batidas vêm de dentro.
- **Filhote:** é o próprio monstro com 28% do tamanho, 20% da vida e 20% do dano. Cresce aos poucos e vira adulto em
  **15 minutos**; o tempo com a área descarregada não conta. Não some sozinho e, até crescer, não larga nada.
- **Continua sendo monstro:** a espécie e a categoria não mudam, então quem caça animais não vai atrás dele, e ele não se
  reproduz.
- **Levar um ovo:** quebre-o com qualquer coisa e ponha-o onde quiser. Os monstros da mesma espécie a até 24 blocos
  atacam quem o pegou. Sauronyx e outros que derrubam paredes não quebram os ovos.
- Código: `MonsterEgg` e `Hatchling`. Testes: `MonsterEggGameTests`. Os sons são de ovos do Minecraft (Mojang).
- Os ovos só estão em construções geradas a partir desta versão.

## Construções dos mobs: Ninhos e campos abertos — versão 0.48.0 (terceira leva)

| Construção | Mob | Onde | O que tem |
|---|---|---|---|
| **Ninho de Megaloraptor** (`megaloraptor_nest`) | Megaloraptor | Planícies e pradarias | Uma tigela de palha e galhos trançados com os ovos no meio, cercada de cristais verdes inclinados, e a carcaça de uma presa do lado de fora; 2 geradores e 3 baús |
| **Ninho de Sauronyx** (`sauronyx_nest`) | Sauronyx | Selvas e planícies | Um ninho de troncos inteiros, seis poças de neon, marcas de garras, um tronco oco e uma ossada; 2 geradores e 4 baús |
| **Ninho de Rusted** (`rusted_nest`, 0.91.0) | Rusted | Desertos | O mesmo ninho, de madeira seca, areia e arenito, com neon laranja; 2 geradores e 4 baús |
| **Ninho de Arvoris** (`arvoris_nest`, 0.93.0) | Arvoris | Florestas, bosques e selvas | Uma clareira com um tronco oco caído; 3 adultos e um filhote, sem geradores, e 2 baús |
| **Vale das Couraças** (`anker_valley`) | Anker | Planícies e pradarias | Um vale raso com cinco couraças ocas de Ankers antigos, com crânio, espinhos e clava, onde se pode entrar. Vivem ali **2 Ankers e um filhote**; 4 baús |
| **Bosque de Samambaias Gigantes** (`stegas_grove`) | Stegas | Planícies e pradarias | Sete samambaias do tamanho de árvores, brotos enrolados, um tronco oco e pegadas até a clareira. Vivem ali **2 Stegas e um filhote**; 4 baús |
| **Campo de Crateras** (`shogalla_craters`) | Shogalla | Desertos | Cinco crateras com vidro derretido no fundo e respingos de vidro que esfriaram no ar. **Um Shogalla** dorme na maior; 4 baús |
| **Piscina dos Ossos** (`terrashark_pool`) | Terrashark | Praias, costas rochosas e planícies | Um lago fundo com o esqueleto de um tubarão gigante deitado no fundo; entra-se por baixo da mandíbula dele. 3 geradores debaixo d'água e 4 baús, três deles submersos |

- `/ucdm locate <nome>` acha todas. Os moradores fixos (Anker, Stegas e Shogalla) não voltam depois de mortos.
- **Baús:** sempre têm algo do mob, mais comida e minérios; platina e adamantita são mais comuns que titânio, sem cobalto.
- **Blocos novos** (`LairBlocks`, na aba Blocos, todos com receita):
  - **Bloco** e **Aglomerado de Cristal Verde:** brilham de leve. Ametista, corante verde e pó de pedra luminosa; um bloco rende 1 aglomerado, que quebrado solta 4 fragmentos (0.86.0).
  - **Neon** e **Vidro Derretido:** desde a versão 0.51.0 são fluidos.
  - **Couraça Fossilizada:** blocos de osso e calcita.
- **Geração:** as seis entraram no sorteio `surface_sites`. Para as construções não ficarem mais raras, a distância média
  entre elas caiu de 16 para 14 chunks.
- **Terrashark:** agora também nasce de geradores debaixo d'água. O nascimento natural continua em terra.
- Os moldes vêm de `Recursos/estruturas/gerar_ninhos.py`, que confere o caminho até cada baú, o espaço dos geradores e dos
  moradores e que a água não vaza. Os demais blocos são do Minecraft (Mojang).
- Só vale para chunks novos. Testes: `SurfaceSitesGameTests`.

## Bosses não perdem mais o jogador de vista — versão 0.47.1

- **Gaia** esquecia o jogador assim que uma árvore ou parede ficava entre os dois. O mesmo acontecia com outros 19 bosses.
  Agora, quem já foi avistado continua sendo perseguido. As regras estão em [Memória do alvo](#memória-do-alvo--versão-0471).
- Testes: `BossPursuitGameTests` confere os 20 bosses com uma parede no meio e a Gaia, com a própria IA, alcançando um
  jogador atrás de um muro e de folhas.

## Mater Natura Gaia refeita — versão 0.47.0

- **Mater Natura Gaia:** modelo, textura, animações, golpes e hitboxes novos. Os detalhes estão em
  [Modelo e animações](#modelo-e-animações--versão-0470).
- **Alcance:** a mordida chega a 7,4 blocos do centro dela (antes, 4,8), porque o pescoço do modelo é longo; em troca, o
  golpe só fere quando a boca ou a garra chega.
- **Brilho no escuro:** os olhos do Anker e do Terrachio e os olhos e o magma do Made In Sauron não brilhavam desde que
  ganharam os modelos novos. O leitor de modelos do Blockbench desenhava as faces ao contrário e o jogo descartava a
  camada de brilho. Corrigido para todos.
- Testes: `GaiaFlightPresentationGameTests` confere a pose no chão e no ar, o tick em que o golpe fere, as habilidades entre
  os golpes e as caixas de acerto sobre o corpo; `GaiaRecoveryGameTests`, a cabeça firme e erguida durante o raio.

## Made In Sauron refeito e domínio do Sageki — versão 0.46.0

- **Made In Sauron:** modelo, animações, golpes, hitboxes e habilidades refeitos (e de novo na 0.54.0, a versão descrita em
  [Visual e animações de Made In Sauron](#visual-e-animações-de-made-in-sauron)).
- **Laboratório Maximus:** a jaula ficou 2 blocos mais larga para caberem os chifres. Laboratórios já gerados continuam com a
  jaula antiga, e nela as pontas dos chifres atravessam o vidro.
- **Domínio do Sageki (Forma Ideal):** a casca se desfazia sozinha nas extremidades. Cada bloco procurava o Sageki a até 24
  blocos de si; quando ele se afastava do centro, o lado oposto não o achava e virava ar, levando junto o terreno que
  cobria. Agora cada bloco pergunta se o domínio de que faz parte ainda está aberto, esteja ele onde estiver, e todo o
  terreno volta quando o domínio cai, mesmo onde algo abriu um buraco.
- Testes: `SauronAbilityGameTests` confere cada golpe (nada antes do contato, 300 no contato, poupa quem está fora), a
  investida, a varredura do fogo e os novos tempos; `SagekiGameTests`, a casca inteira com ele encostado num dos lados.

## Salto do Terrachio — versão 0.45.1

- **Aterrissagem:** com um alvo por perto, o agarrão ou o soco cortava a animação logo no começo. Agora ela toca inteira:
  o Terrachio fica cerca de um segundo se recompondo depois do impacto, sem atacar nem andar.
- **Pulos comuns e quedas** (subir um bloco, cair de um desnível) também usam as animações de salto e aterrissagem. Antes
  só o salto grande de ataque usava. Eles não o impedem de continuar andando.
- **No ar:** o corpo se inclina para trás na subida e os punhos se erguem na descida, em vez de ficar numa pose parada.

## Passo do Sageki — versão 0.45.1

- **Passo sincronizado:** andar e correr agora seguem a distância que ele realmente percorre, em qualquer velocidade
  (com o bônus do domínio inclusive), com uma transição suave entre andar, correr, parar e voar. Antes a animação
  usava um contador do jogo que tem limite de velocidade, e as patas ficavam para trás.
- **Animações originais corrigidas:** as dez que vieram com o modelo estavam sendo lidas com os sinais invertidos: as
  garras entravam no chão e a cabeça subia na hora de morder.
- **Investida:** ele se agacha até o instante em que dispara, galopa no ritmo do chão e derrapa no final. A velocidade
  caiu de 1,15 para 0,95 bloco por tick, para o galope poder ser acompanhado.
- **Salto:** fica esticado no ar enquanto durar o voo e se recompõe por 0,7 s depois do impacto, sem atacar nem andar.
- **Garra e mordida:** o golpe da animação acontece junto com o dano, e não quase meio segundo depois.
- **Voo:** as asas aceleram aos poucos até a velocidade supersônica, com o corpo inclinado contra o vento.

## Anker e Terrachio refeitos — versão 0.45.0

Os dois ganharam os modelos novos do autor, feitos no Blockbench com as próprias animações. Os golpes passaram a
acontecer no tick em que a animação encosta e a acertar só o que ela alcança.

**Anker** (140 de vida, 30 de armadura e os mesmos danos de antes)

| Golpe | Dano | Quando usa | Alcance |
|---|---|---|---|
| Cabeçada | 21 e empurrão forte | alvo à frente | 5,6 blocos |
| Patada | 21 | alvo colado, à frente | 3,6 blocos, com a pata do lado do alvo |
| Varrida da clava | 30 e arremesso | alvo de lado ou atrás | 8,5 blocos, para o lado do alvo |
| Clavada no chão | 30, joga para cima | alvo bem atrás | 3 blocos em volta de onde a clava cai, a 7,4 blocos |
| Giro da clava | 30 e arremesso | dois ou mais alvos em volta | 8,5 blocos, a volta inteira |

- Os alcances são contados do centro do corpo. A clava acerta cada alvo uma vez por golpe e continua com recarga de 3,5 s.
- **Caixas de colisão:** o corpo tem 3,98 × 4,6 blocos, e a cabeça, a cauda e a clava têm caixas próprias, como as do
  Dragão do End. A da clava acompanha o golpe.
- Animações: parado, passo, corrida, salto, os cinco golpes (três deles espelhados para o outro lado) e pastar.

**Terrachio** (**80 de vida**, antes 50, e **30% mais dano**)

| Ataque | Antes | Agora |
|---|---|---|
| Soco | 12 | **15,6** |
| Bola de lama pequena / grande | 6 / 11 | **7,8 / 14,3** |
| Impacto da aterrissagem | 10 | **13** |
| Agarrão | 2 | **2,6** |

- **Soco:** um punho desce de cima da cabeça, um braço de cada vez; acerta meio segundo depois de começar, a 3,2 blocos.
- **Agarrão:** os braços esticam até a distância exata do alvo (3,5 a 8 blocos), puxam-no e o seguram por cerca de um
  segundo diante do golem. Antes era só um puxão.
- **Lama:** ele cava o chão, a bola aparece na mão direita e sai dela.
- **Salto:** tem animação de subida e de aterrissagem.
- Continua com 3 blocos de altura; a caixa passou de 2,2 para 2,9 blocos de largura, e a cauda tem uma caixa própria. A
  ponta da cauda solta partículas do chão por onde passa.

Os dois passeiam mais devagar quando estão calmos, para os pés acompanharem o chão. Arquivos:
`Recursos/monster6/exportar_modelos.py` exporta os dois modelos, as texturas, o brilho dos olhos e as tabelas de onde a
clava e os punhos estão a cada tick (`AnkerClub.java` e `TerrachioReach.java`). Os modelos antigos ficaram em
`Recursos/monster6/modelos/anker_0.32.bbmodel` e `Recursos/monster11/modelos/terrachio_0.31.bbmodel`.

## Construções dos mobs: Subterrâneo e Nether — versão 0.44.0 (segunda leva)

| Construção | Mob | Onde | O que tem |
|---|---|---|---|
| **Geleira dos Lurkers** (`ice_lurker_glacier`) | Ice Lurker | Planícies e taigas nevadas, picos de gelo | Um monte de gelo com uma fenda que desce até o ninho de teias congeladas, com esqueletos presos no gelo; 3 geradores e 4 baús |
| **Poço de Veneno** (`giga_lurker_pit`) | Giga Lurker | Planícies e pradarias | Uma cratera com caminho em espiral, lago de veneno e ninhos com ovos de verdade (0.49.0). **Um Giga Lurker** guarda a ilha do meio e não volta depois de morto; 4 baús, um deles num dos ninhos |
| **Caverna de Lama** (`terrachio_mud_cave`) | Terrachio | Pântanos e manguezais | A boca num morro de lama e, embaixo, poços d'água entre raízes de mangue; 3 geradores e 4 baús |
| **Cripta de Ossos** (`arkarnis_crypt`) | Arkarnis | Planícies e pradarias | Um mausoléu em ruínas e a escadaria até um salão sem nenhuma luz, com uma ossada gigante: o caminho passa por dentro das costelas até o crânio; 3 geradores e 4 baús (um na boca do crânio) |
| **Ninho em Brasa** (`fire_lurker_nest`) | Fire Lurker | Nether: florestas carmesim e desertos | Câmara fechada na rocha com poças de lava e uma teia em brasa que a atravessa inteira; 3 geradores e 4 baús |
| **Ponte de Basalto** (`boongalong_bridge`) | Boongalong | Nether: florestas carmesim e desertos | Uma ponte meio desabada sobre um rio de lava e um berçário com sete ninhos; a rampa da ponta oeste desce até ele; 3 geradores e 4 baús |

- `/ucdm locate <nome>` acha todas. As duas do Nether só podem ser procuradas de lá.
- **Baús:** melhores quanto mais vida tem o mob. No mundo normal, platina e adamantita são mais comuns que
  titânio; nos do Nether o minério é o cobalto.
- **Blocos novos** (`NestBlocks`, na aba Blocos, todos com receita):
  - **Teia Congelada:** prende e congela. Teia cercada de gelo.
  - **Teia em Brasa:** prende e põe fogo em quem não é imune; ilumina um pouco. Teia e pó de blaze.
  - **Veneno:** desde a versão 0.51.0 é um fluido.
  - As teias se cortam depressa com espada e largam linha; com tesoura ou Toque Suave, largam a si mesmas.
- **Geração:** as quatro do mundo normal entraram no mesmo sorteio da primeira leva (`surface_sites`), então cada
  construção ficou um pouco mais rara nos biomas que dividem. As do Nether são de um tipo novo,
  `CaveSiteStructure`: ele procura uma altura em que o salão se apoia na rocha e abre túneis até as cavernas de
  verdade, como no Ninho de Lurkers, e fica longe de fortalezas e bastiões (sorteio `nether_sites`).
- Os moldes vêm de `Recursos/estruturas/gerar_subterraneos.py` e as texturas dos blocos novos de
  `Recursos/estruturas/gerar_texturas.py`. Os demais blocos são do Minecraft (Mojang).
- **Correção na Casa de Doces:** a cabeceira da cama do MM ocupava o lugar da parede dos fundos e aparecia do lado
  de fora. Casas já geradas continuam como estavam.
- Só vale para chunks novos. Testes: `SurfaceSitesGameTests`.

## Construções dos mobs — versão 0.43.0 (primeira de quatro levas)

Seis construções na superfície, cada uma tomada por um mob. `/ucdm locate <nome>` lista
as três mais próximas (até ~7 000 blocos), com coordenadas clicáveis; a busca roda em
segundo plano e leva alguns segundos. O `/locate structure` do Minecraft também acha todas.

| Construção | Mob | Onde | O que tem |
|---|---|---|---|
| **Moinho Abandonado** (`flighter_mill`) | Flighter | Planícies | Torre de três andares com pás rasgadas e uma quebrada, escada de mão até o sótão escuro e um rombo por onde eles saem voando; 2 geradores, 3 baús e, desde a 0.88.0, 3 ovos de Flighter no sótão |
| **Cabana do Caçador** (`hunter_cabin`) | Harker | Planícies e taigas | Cabana de troncos com um canto arrombado, lareira, varal de peles, jaula aberta e uma adega com baú debaixo de um alçapão; 2 geradores e 2 baús |
| **Horta Abandonada** (`carrot_farm`) | Snakarrot | Planícies, savanas e pradarias | Canteiros, espantalho e barracão em cima; embaixo, uma câmara de terra com cenouras gigantes no teto, três tocas para o jogador e uma vala por onde as cobras sobem; 2 geradores e 4 baús |
| **Casa de Doces** (`candy_house`) | MM | Os mesmos biomas do MM | Casa de biscoito e glacê com jardim de pirulitos e algodão-doce. Um **MM dorme na cama**, de olhos fechados desde a 0.68.0, e só acorda se for ferido; 1 gerador e 3 baús (um escondido nos fundos) |
| **Lanchonete de Estrada** (`roadside_diner`) | Pancake | Planícies e savanas | Um pedaço de estrada, a lanchonete com a fachada arrombada, balcão, cozinha, caminhonete enferrujada e um letreiro de panquecas com a manteiga acesa; 2 geradores e 3 baús |
| **Acampamento dos Exploradores** (`explorer_camp`) | Killer Kazuo | Selvas | Clareira com barracas pisoteadas, fogueira apagada, jaula amassada, pegadas gigantes e uma torre de vigia bamba com baú em cima; 2 geradores e 3 baús |

- **Geradores:** funcionam de dia e a céu aberto. Só a luz de tochas e outros blocos (acima de 7) impede.
- **Baús:** sempre têm um drop do mob (ou algo do tema), mais um sorteio de comida, metais e
  minérios brutos do UCDM (platina e adamantita; titânio bem mais raro) e uma chance pequena de meganium.
  Cobalto não aparece neles desde a 0.44.0, porque o minério só existe no Nether.
- **Blocos novos:** Biscoito de Gengibre, Glacê e Bengala Doce, que também se fabricam (trigo, cacau
  e açúcar; açúcar e bola de neve; açúcar e corante vermelho) e estão na aba Blocos.
- **Geração (`SurfaceSiteStructure`):** um só tipo de estrutura, configurado por JSON (molde, tamanho,
  entrada, camada do gramado e desnível máximo). As seis dividem um sorteio (`surface_sites`, uma
  tentativa a cada 16 chunks), então nunca nascem uma em cima da outra, e ficam longe de vilas. A
  Toca de Chupacabra também passou a evitar os lugares delas. O relevo é
  escolhido pela forma aproximada do gerador e só depois medido; os vãos sob o piso são preenchidos.
- Os moldes vêm de `Recursos/estruturas/gerar_construcoes.py`, sem sorteio. O script confere que todo baú é
  alcançável a pé e que o mob cabe perto de cada gerador. As texturas dos doces vêm de
  `Recursos/estruturas/gerar_texturas.py`. Os demais blocos são do Minecraft (Mojang).
- Só vale para chunks novos.
- Testes: `SurfaceSitesGameTests`.

## Estruturas: Toca de Chupacabra e Ninho de Lurkers — versão 0.42.0 (criadas na 0.41.0)

Duas estruturas de verdade do Minecraft, feitas a partir das dungeons antigas da
**UCDM Legacy 0.1.8c** (`chupacabra_den` e `lurker_burrow`) e refeitas em escala maior
na 0.42.0. `/ucdm locate chupacabra_den` e `/ucdm locate lurker_nest` listam as três
mais próximas, com coordenadas clicáveis (a boca da toca e o meio do ninho); a busca
leva alguns segundos em segundo plano, sem travar o jogo. O
`/locate structure` do Minecraft também acha as duas.

- **0.42.1:** os geradores do ninho não faziam nascer nenhum Lurker. A regra de
  nascimento deles só reconhecia o gerador das Câmaras de Desafio e, no gerador
  comum, exigia céu aberto. O mesmo erro estava em mais de 30 monstros do mod, e todos
  agora nascem de geradores fora do próprio habitat (os que precisam de escuridão
  continuam precisando). Vale também para os ninhos já gerados.

| Estrutura | Onde | Tamanho | Dentro | Baús |
|---|---|---|---|---|
| **Toca de Chupacabra** (`ucdm:chupacabra_den`) | Florestas e planícies (uma a cada ~48 chunks) | 43×22×58 (a antiga era 20×9×25: 5× a área e 12× o volume) | Câmara em cúpula meio enterrada, com pilares, entulho, ossadas e teias; 4 geradores de Chupacabra pendurados em correntes | 4 baús: presas de Chupacabra, ossos, carne podre, pedregulho e um sorteio entre crânio de esqueleto, ferro ou a Adaga de Chupacabra |
| **Ninho de Lurkers** (`ucdm:lurker_nest`) | Debaixo da terra (piso entre y −40 e 16), sob planícies, pradarias, florestas, taigas, savanas, cavernas de espeleotemas e cavernas verdejantes | 47×19×59 sem contar os túneis (o antigo era 28×10×35: 2,8× a área e 5× o volume) | Caverna oval cheia de teias, com montes de pedra musgosa; 2 geradores de Grim Lurker e 2 de Jumpy Lurker; 4 ovos de Grim Lurker (0.87.0) e 3 de Jumpy Lurker (0.89.0) | 6 baús: couro de Lurker, ossos, couro, linha, teias e um sorteio entre ouro, pepitas de ferro ou pérolas do Ender |

- **Toca esquecida:** o piso fica 9 blocos abaixo do gramado. Do lado de fora só
  aparecem o alto da cúpula, coberto de terra, grama e samambaias, e a boca de um
  túnel de cerca de 7 blocos de largura por 5 de altura, que desce em rampa até a
  câmara. O jogador entra andando e os Chupacabras saem por ela. Antes de
  nascer (`ChupacabraDenStructure`), a toca mede o relevo de alguns lugares em volta,
  virada para cada lado, e fica onde a boca sai rente ao chão e o morro cobre mais as
  paredes. Em penhascos e na beira da água ela não nasce.
- **Túneis do ninho:** antes de nascer, o ninho lê o relevo em volta (`LurkerNestStructure`),
  procura as cavernas de verdade do mundo e escolhe a altura em que mais saídas
  alcançam uma. Dali cava de 2 a 6 túneis sinuosos, largos o bastante para um Grim
  Lurker (cerca de 5×5), até o chão delas. A pedra musgosa e as teias rareiam ao se
  afastar do ninho. Onde não há pelo menos duas cavernas ao alcance, ele não nasce.
- Só vale para chunks novos: as tocas e os ninhos já gerados continuam como estavam.
- Os moldes vêm de `Recursos/estruturas/gerar_estruturas.py`, sem sorteio (rodar de
  novo dá o mesmo arquivo). O script também confere que todo baú é alcançável a pé e
  que os mobs têm como sair de perto dos geradores. As dungeons originais continuam
  em `Recursos/estruturas/legado/`, como referência.
- O Bestiário agora cita as tocas no habitat do Chupacabra e os ninhos no do Grim
  Lurker e do Jumpy Lurker.
- Correção: a primeira flecha de califórnio de um mundo recém-criado não soltava
  a nuvem nos primeiros 3 segundos.

## Arsenal: arcos de metal e sabres de drops — versão 0.40.0 (texturas dos arcos: 0.40.1; armas removidas: 0.40.2)

Nova aba criativa **UCDM — Arsenal**. Todas as armas são do mod, então ignoram o
limite de dano dos chefes.

- **0.42.0:** o Sabre do Sauronyx, o Sabre do Arkarnis e o Dente do Sauronyx voltaram
  às texturas da **UCDM Legacy 0.1.8c** (o dente usa a da antiga *Sauronyx Claw*). A
  Presa de Arkarnis virou **Garra de Arkarnis** (`ucdm:arkarnis_fang` →
  `ucdm:arkarnis_claw`), também com a textura da Legacy; as presas que já existem nos
  mundos viram garras sozinhas.

> As armas, ferramentas e arcos voltaram a estes números na 0.102.0. As armaduras seguem a tabela da versão 0.103.0.

**Arcos de metal** (3 lingotes + 3 linhas, no formato do arco). A flecha
totalmente puxada tira cerca de 70% da espada do mesmo metal; os arcos aceitam os
encantamentos de arco, mudam de quadro ao puxar e dão zoom como o vanilla.

| Arco | Dano (puxado) | Efeito |
|---|---|---|
| Titânio | 21 | Precisão: puxa 15% mais rápido; flechas 35% mais rápidas, retas e sem desvio |
| Tungstênio | 28 | Impacto: arremessa o alvo para longe e o atordoa (lentidão V) por 1 s |
| Califórnio | 35 | Radiação: nuvem de veneno e fraqueza por 4 s onde a flecha cai (uma a cada 3 s; poupa o atirador) |
| Ultracarbono | 42 | Perfuração: puxa 25% mais rápido; flechas atravessam até 3 criaturas |
| Nióbio | 56 | Sobrecarga: segurado puxado por mais 1 s, a flecha solta uma descarga de 28 de dano num raio de 3 blocos (recarga de 2 s e 5 de durabilidade) |

> As armas, ferramentas e arcos voltaram a estes números na 0.102.0. As armaduras seguem a tabela da versão 0.103.0.

**Sabres de drops de monstros comuns:**

| Arma | Receita | Dano / golpes por s | Habilidade |
|---|---|---|---|
| Sabre do Sauronyx | 2 dentes + escama do Sauronyx | 26 / 1,6 | Veneno termojurássico por 5 s a cada golpe |
| Sabre do Arkarnis | 2 garras + couro do Arkarnis | 20 / 1,6 | +30% de dano à noite ou no escuro; críticos cegam por 1,5 s |

- **Garra de Arkarnis** (até a 0.41.1, Presa de Arkarnis): drop do Arkarnis (50% de chance, mais com Pilhagem),
  também listado no Guia de Campo.
- **0.40.1:** as texturas dos arcos agora são o **arco do Minecraft (Mojang)
  repintado**: a madeira vira metal na cor do lingote (com brilhos regulares) e a
  empunhadura ganha a cor de detalhe do metal; corda e flecha ficam como no
  original. O gerador lê o arco original do JAR de recursos do Minecraft baixado
  pelo ModDevGradle (`build/moddev/artifacts`).
- **0.40.2:** removidos a Espada Trovejante, a Lâmina Congelada, a Lança do
  Gigahorn, o Martelo do Ulliemurus, o Escudo do Stegas e o Capacete do Turcrab
  (com receitas, texturas e traduções). Ficam os cinco arcos, os dois sabres e a
  Presa de Arkarnis.
- As texturas dos arcos são geradas por `Recursos/arsenal/gerar_texturas.py`. Os sons usam
  eventos de som do Minecraft (Mojang), sem copiar arquivos.

## JEI: Químico U e tradução — versão 0.39.1

- O JEI mostra a receita do **Químico U** na categoria de poções (Upscale sobre uma Poção de Força II) e uma página de
  informação no Químico U e no Upscale, com a receita do Upscale e o que a Transcendência Cósmica faz. A receita do
  Upscale já aparecia sozinha na mesa de trabalho.
- **Páginas de informação do UCDM no JEI seguem o idioma:** os textos (onde achar cada minério, máquinas, cabos,
  Livro Proibido, Pedestal Prismático, Químico U etc.) já tinham tradução, mas o JEI transformava as páginas em texto
  fixo no idioma em que o jogo estava quando ele carregou. Quem trocava o idioma depois de entrar no mundo continuava
  vendo o idioma antigo. Agora as páginas (`LiveInfo`) buscam a tradução toda vez que são abertas.
- **JEI em português:** o JEI 19.69 tinha **379 textos sem tradução** para pt_br (descrições dos atalhos, quase toda a
  tela de configuração, avisos de servidor, sugestões de busca). O UCDM agora traz esses textos em
  `assets/jei/lang/pt_br.json`, só com as chaves que faltavam, então não sobrescreve nenhuma tradução que o JEI já tem.
  Os textos do próprio UCDM no JEI já estavam todos traduzidos.

## Chemical U Update — versão 0.39.0

**Armas do mod contra o teto de dano.** Qualquer arma ou ferramenta do UCDM na mão (e os projéteis e criaturas do
mod que o jogador dispara) ignora o teto de dano dos chefes (3% da vida máxima por golpe). Itens de outros mods e
do vanilla continuam limitados, a menos que o jogador esteja com a Transcendência Cósmica.

**Químico U.** Uma poção só de beber (não vira arremessável, persistente nem flecha):
- **Upscale** (raro): uma escama grande roxo-escura com núcleo dourado. Receita sem forma com **1 Fragmento de Asa
  de Flighter, 1 Escama Rosa de Boongalong, 1 Escama de Bogaras e 1 Escama de Shogalla**, dá 1.
- No **suporte de poções**, Upscale sobre uma **Poção de Força II** vira o **Químico U** (épico, brilhando).
- Beber leva 1,6 s, toca um acorde de farol e ametista e deixa o frasco. Dá **3 minutos de Transcendência Cósmica**:
  enquanto durar, **qualquer** golpe do jogador (de qualquer arma, de qualquer mod) ignora o teto de dano dos chefes.
  O efeito solta faíscas roxas e brancas.
- Texturas (Upscale, Químico U e ícone do efeito) em `Recursos/chemical_u/gerar_texturas.py`, sem ruído.

**Progressão pela hierarquia cósmica.** Ninguém enfrenta um chefe de um degrau acima do seu: é preciso derrotar
**pelo menos 1 chefe do degrau anterior** para abrir o próximo.

| Degrau | Requisito | Chefes, do mais fraco ao mais forte |
|---|---|---|
| Bosses Comuns | nenhum | Rocket Tyrant |
| Demônios do Pentágono | 1 Boss Comum | Kakareko, Penasyd, Scathrax, Dryoskel, Vankyu |
| Demônios Primordiais | 1 Demônio do Pentágono | Zasworder |
| Anciãos | 1 Demônio Primordial | Mothok, Lushfiend, King Lurker, Xal'Thurion, Lord Golem |
| Anomalias | 1 Ancião | Royal Saurophaganax, Nexus Drake, Made In Sauron, Sageki Kyiozaki (em breve: Royal Nagatitan, Sauron Z) |
| Guardiões Elementares | 1 Anomalia | Aerocolossus, Mater Natura Gaia, Pyrotitan, Electronite, Monochromatic (em breve: Geolichen, Cryoloft, Hydroterastios, Umbranodon) |
| Sentinelas Defensores | 1 Guardião Elementar | em breve: Clorus, Thermius Avunsus, Dunkler |

- A ordem é pela força: vida máxima primeiro, dano base para desempatar.
- **Invocação:** rituais, altares, livros, pedestais, o supercomputador, o laboratório e os ovos geradores não
  chamam um chefe bloqueado. O jogador recebe um aviso com o degrau que falta (com som de corrente) e **não perde a
  oferenda**.
- **Dano:** um chefe bloqueado não sofre nada do jogador, nem dos seus bichos e invocações; o golpe solta faíscas e
  mostra o aviso. Isso cobre também os chefes que aparecem sozinhos (caverna do Vankyu, caverna do Mothok, o vidro
  criogênico de Made In Sauron).
- **Quem conta:** todos que ajudaram (causaram dano, ou estavam a até **64 blocos** quando o chefe morreu) ganham a
  conquista do chefe, e é ela que conta. Mundos antigos aproveitam as conquistas que os jogadores já têm.
- Clones e sonhos do Kakareko não contam.
- **Modo criativo:** livre de tudo (invoca, fere e lê o bestiário inteiro).
- Config `ucdm-bosses.toml`, seção `progression`, `enabled` (padrão `true`).

**Novo Bestiário Torto.** O livro foi refeito do zero: capa de couro verde com bordas douradas, lombada vermelha e
**páginas amarelo-claras**.
- **Abas no topo:** Início + uma por degrau, nas cores do degrau. Degraus fechados aparecem escurecidos e com
  cadeado.
- **Início:** explica a progressão e mostra a escada cósmica com o seu progresso em cada degrau.
- **Página esquerda:** os chefes do degrau na ordem de força, com ✔ para os já derrotados, "???" quando o degrau
  está selado e "em breve" para os que ainda não estão no mod.
- **Página direita:** nome, **o modelo do chefe girando**, vida, dano, armadura e velocidade, e seis seções com
  ícones:
  - **História:** do documento de entidades do UCDM;
  - **Habilidades**, **Defesas e passivas**, **Onde encontrar e invocação** e **Táticas:** do banco de dados;
  - **Drops:** itens, quantidades, chances e se precisa ser morto por jogador.
- Os chefes que ainda não estão no mod ganham o carimbo **EM BREVE** e só a história.
- Navegação: roda do mouse rola o texto (ou troca de chefe na página esquerda), setas ←/→ trocam de aba, ↑/↓ de
  chefe e Tab de seção.
- Os drops vêm das loot tables: rode `python Recursos/bestiario/gerar_drops.py` quando mudar alguma, que ele
  reescreve `assets/ucdm/bestiary/drops.json`.
- Os rabiscos antigos (`boss_guide.png`) não são mais usados pelo livro.

Sons usados, todos da Mojang: acorde de farol (`beacon.power_select`), ressonância de ametista
(`block.amethyst_block.resonate`), corrente (`block.chain.place`) e virar página (`item.book.page_turn`).
`ChemicalUGameTests` confere o teto com armas do mod e com a Transcendência, a receita, a poção, a ordem da escada
e o bloqueio por degrau, com a liberação após um chefe derrotado por perto.

## Sageki Kyiozaki, o Deus dos Chupacabras — versões 0.38.0 a 0.38.3

Um chefe novo da família **Anomalias**, ainda **sem método de invocação** (só pelo ovo gerador, na aba de criativo).
Um chupacabra colossal de carne vermelha vindo de outra dimensão, com pescoço comprido e tentáculos negros e podres nas
costas. Tem **75% do tamanho do Made In Sauron** antigo, o de antes da 0.46.0, como desenhado (1,22× o modelo: ~5,6 blocos de altura e ~11 de
comprimento) e hitbox de 4 × 5 blocos.

- **Atributos:** 4200 de vida, 400 de dano, 20 de armadura, velocidade 0,5, resistência total a repulsão, rastreia a
  128 blocos, alcance de 3 blocos. Quebra qualquer bloco menos bedrock para chegar ao alvo. Imune a fogo, explosões,
  poções, queda, cactos e às próprias habilidades (e os chupacabras dele nunca o ferem, nem ele a eles).
- **Passivas:** regenera **20/s** (como Gaia); **Absorção de Sangue**: toda vítima dele ou da sua corte vira uma poça
  de sangue que ele drena a até 24 blocos (30 de cura a cada meio segundo por poça; o triplo enquanto inspira);
  **Hematófago Interdimensional**: cura **10%** do dano que garras e mordidas realmente causaram; **voo supersônico** (só contra
  jogadores; contra mobs ele segue a pé ou pelos portais): quando o jogador foge pelo alto, de élitro ou para longe, os tentáculos das costas viram asas, ele quebra a barreira do
  som e alcança até quem voa de élitro; **corte**: chupacabras selvagens a até 32 blocos passam a servi-lo.
- **Habilidades:**
  - **Portais de Sangue:** afunda numa poça e reaparece atrás, dos lados, na frente, **por baixo** do alvo
    (arremessando-o para cima) ou **caindo de uma poça no ar**.
  - **Tentáculos Podres:** fica parado e controla **4 tentáculos negros**: chicote (**300**), agarrão (**12** a cada
    meio segundo por 3 s) ou empurrão (**65** e arremesso).
  - **Lanças de Sangue:** **8 a 12** lanças de sangue negro numa **coroa em semicírculo** ao redor do corpo, apontadas
    para o alvo e disparadas uma a uma; **200** cada.
  - **Cortes Invisíveis Dimensionais:** aponta a mão por **1,3 s** e solta **5 a 11 cortes invisíveis**, cada um
    em linha reta da mão até o alvo (a mão acompanha o alvo se ele se mover; só se vê uma fenda fina no ar). Cortam
    blocos (menos bedrock e os blocos do próprio domínio) e tudo no caminho: **500** cada.
  - **Manipulação Óssea:** telecinese sobre até 8 mobs (nunca jogadores) com **até 100 de vida**: empurra, puxa,
    arremessa longe, joga para cima ou **esmaga** (4 apertos matam).
  - **Espinhos Ósseos:** espinhos gigantes de osso sob **até 20 alvos** (e um anel ao redor dele): **500** e paralisia.
  - **Invocação de Chupacabras:** **8 a 16** chupacabras sobem de poças; sem bônus, imunes aos ataques dele.
  - **Transfiguração Hematófaga:** mobs (nunca jogadores) com **50 de vida ou menos** viram chupacabras ao toque dele
    (também nas garradas): um para cada 20 de vida base, **até 6**.
  - **Defesa Perfeita:** reage a projéteis e golpes pesados virando uma **poça de sangue** por 3,5 s: desvia de
    **todos os projéteis** e de **50%** dos golpes e anda **65%** mais rápido. Enquanto é poça, **não usa nenhuma
    habilidade especial** (nem morde ou arranha): a habilidade em andamento é cancelada, os tentáculos que controlava
    se desfazem e os espinhos da Forma Ideal param até ele se refazer.
  - **Amálgama Bizarro:** puxa **8 dos seus chupacabras** pelo ar e os funde num **Amálgama** (no máximo 2 vivos).
  - **Ato Final: Forma Ideal:** abaixo de metade da vida, junta as mãos num selo e fecha uma **esfera de raio 20** de
    **Sangue-Osso**, um bloco indestrutível. Lá dentro ele fica **30% mais forte, rápido e resistente**. O chão
    lá dentro vira **bloco de verruga do Nether**, espalhando-se a partir dele enquanto a esfera fecha, e a cada um ou dois
    segundos de 1 a 3 espinhos de osso (300) brotam de **pontos aleatórios** desse chão (o chão borbulha um instante antes,
    dá para desviar); só de vez em quando um mira bem embaixo de alguém. Os espinhos só ferem quem está dentro. Dura até **30 s** e acaba antes se todos lá dentro
    morrerem; nenhuma habilidade dele quebra a casca nem o chão de verruga; os blocos que a esfera e o chão de verruga substituíram voltam ao normal (inclusive se o mundo fechar no meio).
  - Também usa as animações originais do modelo: garra, mordida, investida, salto e o fôlego que suga as poças.
- **Amálgama Bizarro** (320 de vida, 8 de armadura): um monte de carne em degraus com 8 cabeças de chupacabra
  mordendo para fora, ossos atravessados e dois braços-tentáculo. Muito lento e **sem ataque físico**. Dispara
  chupacabras **como morteiro** (a explosão causa **60** ao alvo e nunca fere o chupacabra), puxa com os tentáculos
  **animais com menos de 40 de vida** para dentro da carne (vira munição) e **contamina** os mobs a até 6 blocos:
  quem morrer contaminado volta como chupacabra da corte. Ao morrer, se desfaz em 3 chupacabras.
- Danos configuráveis em `ucdm-bosses.toml`, seção `sageki_kyiozaki` (`tentacle_whip`, `tentacle_grab`,
  `tentacle_push`, `blood_spear`, `invisible_slash`, `bone_spikes`, `domain_spikes`, `amalgam_mortar`,
  `pool_absorption`, `hematophagy_percent`, `domain_bonus_percent`, `puddle_speed`, `bone_max_health`,
  `transfigure_max_health`) e passivas `blood_absorption`, `hematophagy`, `supersonic_flight`, `chupacabra_court` e
  `perfect_defense`.
- **Modelo:** `Recursos/sageki/Sageki.bbmodel` (o modelo enviado, com a textura original intocada) ganhou 14
  animações novas (`animacoes.py`: portal, lanças, corte, telecinese, espinhos, invocação, transfiguração, poça,
  amálgama, selo, voo e morte). O Amálgama é gerado por `amalgama.py` (geometria, textura sem ruído e 7 animações).
  `exportar.py` converte os dois para `assets/ucdm/bbmodel/*.json`, desenhados por um renderizador próprio
  (`client/bb/BbModel`), que aceita UV por face e cubos girados em vários eixos. Barra de chefe, ovos, o bloco de
  Sangue-Osso e o rabisco do Bestiário Torto saem de `gerar_extras.py`.
- **Sons:** composições de sons do Minecraft (Mojang) com outro tom: warden, ravager, zoglin, slime, blocos de osso,
  lama e mel, asas do Ender Dragon e do phantom, sculk shrieker, wither e evocador.

## Reator no JEI — versão 0.37.1

- O JEI ganhou a categoria **Reator de Megalomania**: os 5 ingredientes, a seta, o lingote de nióbio e o resíduo
  nuclear que sobra (o tooltip avisa que com 16 no recipiente o reator derrete), com a energia e o tempo por lingote.
- No painel do reator, clicar na **seta** abre essa receita no JEI, e o **"+"** do JEI leva os ingredientes do
  inventário para os espaços certos.
- A dica do painel parado ficou mais curta ("Coloque os 5 ingredientes"), que antes encolhia até ficar ilegível.

## Transcendental Ore Update VI (Nióbio) — versão 0.37.0

- **Nióbio**, o metal acima do ultracarbono. Feito só no **Reator de Megalomania**, com um lingote de titânio, um de
  tungstênio, um de califórnio, um de ultracarbono e um **bloco de megânio** para cada lingote de nióbio.
- **Reator de Megalomania**, uma máquina de **8 blocos**:
  - receita `TCT` / `UMU` / `TCT` (tungstênio, califórnio, ultracarbono, bloco de megânio), que dá 2 blocos;
  - coloque os 8 num cubo **2×2×2**: eles se juntam num reator só, com uma única textura que atravessa os blocos
    (aro de faixas de perigo e um grande visor redondo com o núcleo verde em cada lado). Faíscas e partículas marcam a
    junção;
  - com 7 blocos ou com algum fora do lugar, clicar avisa que falta completar o cubo. Quebrar qualquer bloco desfaz o
    reator, e o que estava dentro cai no chão;
  - qualquer um dos 8 blocos recebe cabos de energia e canos ou funis, e tudo vai para o núcleo. Cada ingrediente
    entra no seu espaço; o nióbio e os resíduos podem ser retirados;
  - gasta **3.000 FE/t** por **25 s** por lingote, guarda 20.000.000 FE e recebe até 60.000 FE/t. Trabalhando, o
    visor acende, sobe vapor e brilho verde do topo e ele zumbe;
  - **resíduo nuclear:** cada lingote deixa 1 resíduo no **recipiente de resíduos**, o espaço com moldura amarela no
    canto do painel, com uma barra que vai ficando vermelha. Ele só esvazia (à mão, por cano ou por funil);
  - **derretimento:** com **16** resíduos o reator para, a moldura pisca em vermelho, um alarme toca e sai fumaça e
    faíscas. Se os resíduos não forem retirados em **10 s**, os 8 blocos se despedaçam numa explosão forte
    (potência 10) que deixa uma **nuvem radioativa** (veneno e wither) por 30 s. Tirar resíduo a tempo cancela tudo.
- **Resíduo Nuclear** (item): carregar no inventário envenena e enfraquece a cada 2 s (não no criativo). Jogue fora.
- **Equipamento de nióbio**, todo resistente a fogo e épico (a armadura segue a tabela da versão 0.103.0):
  - ferramentas com **80.000 de durabilidade** e **eficiência 600**: espada **80** de dano, pá **78,5**,
    picareta **78**, machado **82** e enxada **1**;
  - armadura: capacete **50**, peitoral **120**, calças **110** e botas **50** de armadura, todas com **40** de
    resistência e **0,6** de resistência a repulsão;
  - tudo é feito na mesa de trabalho **por cima da peça de ultracarbono**, com a mesma quantidade de lingotes da
    receita dela, **mantendo os encantamentos**;
  - **bloco de nióbio** (9 lingotes, dureza 100, base de sinalizador, brilha de leve) e **pepita** (9 por lingote;
    as peças derretem em pepitas na fornalha e no alto-forno).
- Texturas: as do titânio repintadas no verde **#29782b**, com os **cabos dourados** (o bloco de titânio vem do bloco
  de netherita e a pepita da pepita de ouro, assets da Mojang). O reator e o resíduo são desenhados pixel a pixel.
  Gerador: `Recursos/update6/gerar_texturas.py`.
- **Ultracarbono:** os cabos das ferramentas ficaram **brancos** em vez de pretos.
- **Gerador de Fusão:** agora gera **6.000 FE/t** (era 400), guarda 20.000.000 FE e entrega até 16.000 FE/t. Sozinho,
  alimenta ao mesmo tempo o compressor de tungstênio (100), o combinador nuclear (400), o transformador de carbono
  (1.200) e o Reator de Megalomania (3.000). O Gerador Nuclear continua em 400 FE/t.
- **Cabo de Energia:** leva até **16.000 FE/t** por envio (era 4.000), para dar vazão ao gerador de fusão.
- JEI: páginas do reator, do resíduo e do lingote de nióbio.
- GameTests novos: números e receita do nióbio (mantendo Afiação V), formação e separação do cubo, o reator fazendo
  nióbio e resíduo, o derretimento explodindo, a retirada de resíduo cancelando o derretimento e o gerador de fusão
  dando conta das quatro máquinas.

## Muda Envenenada do Dryoskel — versão 0.36.0

- O Dryoskel não vem mais quando alguém mata 20 monstros na selva. Agora ele é chamado pela **Muda Envenenada**:
  à noite, numa selva, uma muda no centro de um 3×3 de musgo ou folhas, atingida por uma poção de veneno
  arremessada. Aceitar a pergunta faz a muda sugar toda a vegetação num raio de 6 blocos, e ele sobe do solo onde
  ela estava. Detalhes na seção do Dryoskel (a chegada mudou na 0.68.0).
- O Dryoskel ganhou uma **emergência do solo**: sobe enterrado, entre terra, musgo e veneno, sem levar dano.
- A config `dryoskel.summoning.jungle_kills` saiu.
- O Bestiário Torto e o banco de dados explicam o ritual novo.
- GameTests: o teste dos 20 monstros saiu. Três testes novos:
  - o veneno arremessado na muda pergunta; Não mantém tudo; Sim suga a mata num raio de 6 (e deixa o que está mais
    longe) e ele sobe do meio;
  - só à noite e com o 3×3 inteiro (musgo e folhas misturados valem);
  - fora da selva, nada acontece.
- Protocolo de rede **19** (a pergunta do Dryoskel é um pacote novo): use o mesmo JAR no cliente e no servidor.

## Pentagrama de Sangue do Scathrax — versão 0.35.0

- Scathrax não vem mais quando alguém mata 7 aldeões em sequência. Agora ele é chamado pelo **Pentagrama de
  Sangue**:
  - corte a mão com a nova **Adaga Ritualística** para fazer poças de sangue;
  - desenhe pentagramas nelas;
  - junte nove num 3×3;
  - acenda 4 velas pretas ao redor;
  - sacrifique um animal ou um jogador em cima.

  Aceitar a pergunta deixa o pentagrama negro, derrete-o numa poça de sangue negro, e ele sobe do meio dela.
  Detalhes na seção do Scathrax.
- Item novo **Adaga Ritualística** (lâmina de ferro, guarda com gema e cabo enrolado em vermelho), com receita.
- Bloco novo **Pentagrama de Sangue**: a poça, o pentagrama pequeno e as nove partes do grande, vermelhas e negras.
- Tipo de dano novo, o corte ritual, com mensagens de morte próprias.
- A config `scathrax.summoning` (`villager_kills` e `kill_window_seconds`) saiu.
- O Bestiário Torto e o banco de dados explicam o ritual novo.
- GameTests: o teste dos 7 aldeões agora confere que eles não chamam mais nada. Três testes novos:
  - a adaga corta, desenha e junta os nove pentagramas;
  - o sacrifício pergunta; Não mantém o pentagrama; Sim escurece, derrete, ele sobe e a poça seca;
  - sem as 4 velas acesas ou fora do pentagrama, nada acontece.
- Protocolo de rede **18** (a pergunta do Scathrax é um pacote novo): use o mesmo JAR no cliente e no servidor.

## Forja Dourada do Penasyd — versão 0.34.0

- Penasyd não vem mais do husk dourado (que saiu do mod). Agora ele é chamado pela **Forja Dourada**: um 3×3 de
  blocos de ouro no deserto com o bloco do meio aceso por um isqueiro. Depois de 5 s queimando vem a pergunta
  **"Eu pareço brilhante?"**. **Sim** derrete o ouro numa poça bem maior que o altar e ele emerge do meio dela,
  falando do quanto aquele ouro brilhava sob o sol. Detalhes na seção do Penasyd.
- Bloco novo **Ouro Derretido**: a poça, que esfria e some aos poucos, das bordas para o centro.
- Penasyd agora é **imune a fogo**: ele sai da poça de ouro derretido e luta dentro dela sem se queimar (só fica lento).
- O Bestiário Torto e o banco de dados explicam o ritual novo.
- GameTests: os três do husk dourado viraram três da forja: o altar queima, pergunta, recusa, derrete e chama
  Penasyd uma vez só; fora do deserto a chama não pega; o ouro derretido esfria camada por camada.

## Pelúcia de Kakareko — versão 0.33.0

Kakareko era o único chefe que podia aparecer sem querer só por dormir (5% de chance por noite). Agora ele só vem
para quem chama:

- **Pelúcia de Kakareko:** um bloco feito com 6 lãs pretas em volta de um **olho do Ender** (` W ` / `WEW` /
  `WWW`). O modelo é o da pelúcia do Bad Dreamer II (o mod do autor): sentada, cabeça inclinada, bracinhos para a
  frente e o olho vermelho brilhando de leve no escuro.
  - Fica virada para quem a colocou, tem som de lã e quebra na mão, caindo inteira.
  - **Clique com o botão direito** para apertar: ela faz um "squeak" (com o tom variando um pouco), achata, abre
    os braços e volta ao normal com um balanço. O som é o que o autor enviou (`squeaky-dog-toy.mp3`), convertido
    para Ogg mono por `Recursos/kakareko_plush/converter_som.py`.
  - Aparece na aba de chefes, entre o Apanhador de Pesadelos e o Totem de Kakareko.
- **O pesadelo:** dormir a noite toda com a pelúcia a até 4 blocos da cama e um **Apanhador de Pesadelos** no
  inventário leva sempre ao pesadelo. O apanhador continua sendo o que traz o Kakareko real ao mundo, então
  ninguém entra no pesadelo despreparado.
  - Com a pelúcia, mas sem o apanhador, nada acontece e aparece o aviso *"A pelúcia te encarou a noite toda... sem
    um Apanhador de Pesadelos, você não ousou sonhar com ela."*
  - A opção `kakareko.nightmare.dream_chance` saiu da configuração.
- O Bestiário Torto e o banco de dados do computador explicam o novo jeito.
- 4 GameTests novos: pelúcia mais apanhador leva ao pesadelo; sem apanhador, não; sem pelúcia, nunca (60 noites);
  e o bloco (som de lã, aperto, receita).

## Capacete do Anker — versão 0.32.2

- O topo da cabeça e do pescoço do Anker ganhou um **capacete** de placas de couraça, um pixel acima da pele lisa. O
  olho verde desceu um pixel e os espinhos das bochechas desceram dois, para o olho continuar à vista.

## Anker, Stonestake e Guia de Campo — versão 0.32.1

- **Anker:** a faixa de baixo do corpo, o pescoço, a cabeça e a parte de baixo da cauda perderam a couraça
  quadriculada. Agora são de pele lisa, num verde-oliva mais claro, e a couraça cobre só o dorso. Os espinhos das
  costas, dos lados, da cabeça e da cauda entram 2 a 4 pixels no corpo, então nenhuma base fica exposta quando eles
  se inclinam.
- **Stonestake:** o corpo é pedra mesmo, com a textura da pedra do Minecraft (asset da Mojang) em tons de cinza. O
  chifre do focinho ganhou uma base afundada no nariz, que fica do mesmo tamanho quando o chifre cresce, e o chifre
  pequeno também entra mais na cabeça.
- **Guia de Campo:**
  - O contador do índice (por exemplo "40/41") desceu para baixo do título quando não cabe ao lado, sem ficar por
    cima do texto.
  - As fotos das criaturas são enquadradas pelo modelo como ele é desenhado, medido na pose da foto. Cada espécie
    tem altura, comprimento e deslocamento próprios, então nenhuma sai gigante, cortada ou fora do centro (antes o
    Terrashark, o Turcrab, o Flighter e outras passavam da moldura).
- Scripts: `Recursos/monster6/gerar_modelos.py` (modelos) e `construtor.py` (os pintores novos `smooth` e
  `vanilla_stone`).

## Altar do Bosque, totens e madeira de bananeira — versão 0.32.0

- **Gaia:** a reputação natural saiu do mod (com a barra do inventário). Gaia agora é desafiada no **Altar do Bosque**:
  à noite, numa floresta ou selva, um bloco de musgo com quatro mudas diferentes nos lados e uma maçã dourada
  encantada jogada em cima. A pergunta "Desafiar Mater Natura Gaia?" devolve a maçã se a resposta for não (detalhes na
  seção de Gaia).
- **Totens dos Demônios do Pentágono:** cada um deixa um totem no molde do Totem do Fogo Frio de Vankyu, nas suas
  cores e com coroa e braços diferentes:
  - Kakareko: **Totem do Pesadelo** (roxo, chifres curvos e o olho vermelho);
  - Penasyd: **Totem do Ouro** (dourado, cocar e olhos turquesa);
  - Scathrax: **Totem do Sangue Negro** (preto e vermelho, coroa de espinhos pingando sangue);
  - Dryoskel: **Totem da Selva Mortal** (madeira morta, galhos e olhos verdes).
  - Os itens antigos (Olho de Kakareko, Moeda de Ouro, Frasco de Sangue Negro e Semente da Selva Mortal) saíram;
    os que já estavam nos mundos viram o totem novo sozinhos.
- **Escama de Bogaras:** a Barbatana Elétrica virou `ucdm:bogaras_scale`, no formato das outras escamas, azul como a
  pele de Bogaras e com detalhes amarelos. Faz as mesmas poções, e a dos mundos antigos vira a escama.
- **Pepitas** de adamantita, platina, cobalto, titânio, tungstênio, califórnio e ultracarbono:
  - 1 lingote dá 9 pepitas e 9 pepitas dão 1 lingote;
  - ferramentas e armaduras desses metais viram 1 pepita na fornalha ou no alto-forno, como as de ferro e ouro.
- **Minérios mais comuns:** o titânio, que quase não gerava (veios de 2 blocos), agora vem em 6 veios de até 7 blocos
  por chunk, de y −60 a 0. Megânio, adamantita, platina e cobalto também aparecem mais:

  | Minério | Veios por chunk | Tamanho | Antes |
  |---|---|---|---|
  | Megânio | 6 (veio grande em 1 a cada 6 chunks) | 6 | 4 de 4 (grande: 1 a cada 12) |
  | Adamantita | 5 | 6 | 3 de 3 |
  | Platina | 5 | 6 | 2 de 3 |
  | Cobalto (Nether) | 7 | 6 | 3 de 3 |
  | Titânio | 6 | 7 | 2 de 2 |

- **`/ucdm locate`:** agora também acha a **toca de Mogger** (`mogger_den`) e a **vila dos Tattletoads**
  (`tattletoad_village`). As duas passaram a ser espalhadas como estruturas (uma candidata por região, escolhida pela
  seed), o que permite achá-las sem gerar nenhum chunk.
- **Bananeira:**
  - não nascia nas praias, porque não havia geração natural; agora bananeiras crescem nas praias (cerca de uma a
    cada dois chunks de praia);
  - a árvore ficou mais alta: tronco de 6 a 9 blocos (era de 4 a 6), com folhas que alcançam até 4 blocos;
  - **conjunto completo de madeira de bananeira** (os barcos vieram na 0.86.0): tronco descascado, madeira, madeira descascada,
    tábuas, escada, laje, cerca, portão, porta, alçapão, botão, placa de pressão, placa e placa suspensa. O machado
    descasca o tronco, e o tronco agora vira 4 tábuas de bananeira (antes eram 2 tábuas de selva).
- **Texturas:**
  - **califórnio** (itens, ferramentas, armaduras, bloco e camadas da armadura): refeitas a partir das de titânio,
    trocando só o rosa por um dourado claro;
  - **ultracarbono**: o contorno branco virou um contorno escuro, como nas outras texturas, e o bloco ficou tão
    escuro quanto os itens;
  - **couro de Arkarnis**: refeito a partir do couro do Minecraft, preto com brilho roxo e vermelho apagado;
  - **fragmento de chifre do Stonestake**: redesenhado curvo, com anéis de crescimento, ponta clara e base quebrada.
- **Couro de Lurker:** o Grim Lurker pode deixar um couro verde como a sua pelugem (50% quando morto por um jogador,
  mais com Saque). Vira 2 couros comuns.
- **Gancho de Escalada:** a receita ficou mais difícil e parecida com o lançador: 3 fragmentos de chifre de
  Stonestake na boca do cano, 1 lingote de ferro, 1 besta, 1 couro (a empunhadura), 1 gancho de armadilha (o gatilho)
  e 1 laço (a corda).

  ```
  .  H  H
  I  B  H
  C  G  L
  ```
  (H = fragmento de chifre, I = ferro, B = besta, C = couro, G = gancho de armadilha, L = laço)

- **Recursos da Mojang usados:** as pepitas partem da textura da pepita de ouro, os couros (Arkarnis e Lurker) da
  textura do couro, e a madeira de bananeira (texturas, modelos, estados de bloco, receitas e loot) do conjunto do
  carvalho do Minecraft, tudo repintado ou renomeado. A tela de Gaia usa os botões "Sim"/"Não" do jogo, e o altar usa
  sons e partículas vanilla (ressonância de ametista, folhas de azaleia, cura de aldeão zumbi, invocação do Wither,
  ativação de sinalizador, esporos e folhas de cerejeira).
- Texturas em `Recursos/update_032/texturas.py` (originais guardadas em `Recursos/update_032/originais`); os JSONs
  da madeira, das pepitas e do couro em `Recursos/update_032/gerar_dados.py`.
- Testes novos: altar do bosque (padrão, recusa, desafio, fora do bosque), pepitas, itens renomeados, receita do
  gancho, madeira de bananeira, bananeira na praia, minérios e candidatos de toca e vila.

## Terrachio de 3 blocos — versão 0.31.1

- O Terrachio agora tem **3 blocos de altura** (caixa de colisão de 2,2 × 3 blocos).
- Animações ajustadas ao tamanho novo: passadas mais longas e lentas, com o corpo inclinando em cada uma; o soco inclina o corpo para a frente; os braços de borracha se esticam cinco vezes o próprio comprimento, alcançando os 8 blocos.
- As bolas de lama saem da mão erguida acima da cabeça, e o impacto da aterrissagem agora alcança 4,5 blocos.

## Vilas dos Tattletoads e natação — versão 0.31.0

- **Natação dos mobs novos:**
  - o Tattletoad e o Terrachio boiam com a cabeça fora d'água e o corpo submerso, em vez de "andar" sobre a água;
  - parados, batem os braços e as pernas; nadando, o Tattletoad se inclina para a frente, girando pela cintura, e não sai mais da própria caixa de colisão;
  - a pose de nado só entra em água funda, não em poças;
  - o Turcrab rema mais devagar quando está parado.
- **Tattletoads:**
  - não se ferem mais com flechas ou golpes de outro Tattletoad, então não brigam entre si;
  - pegam do chão espadas, machados e arcos melhores que os seus.
- **Vilas:** as cabanas agora formam vilas de 3 ou 4 cabanas maiores (9 × 9), com porta de 3 blocos de altura, ligadas por passarelas a uma plataforma central (detalhes na seção do Tattletoad).
- **Terrachio:**
  - o impacto da aterrissagem depois do salto causa dano em área (menos em outros Terrachios);
  - a mira das bolas de lama compensa a gravidade conforme a distância.
- **Turcrab:** o pepino-do-mar saiu do mod; o Turcrab agora deixa o picles-do-mar do Minecraft.

## Correção — versão 0.30.1

- O Terrachio passa a usar o modelo e a textura do autor (cabeça com o rosto, corpo sem pernas e braços grossos nas laterais até o chão), com sombreado suave e olhos que brilham no escuro.
- O Terrachio agora tem 1,75 vez o volume do jogador (cerca de 1,6 bloco de altura; na 0.31.1 passou para 3 blocos).

## Monster Update XI (Pântano) — versão 0.30.0

Cinco criaturas dos pântanos, um enxame que se funde num Megahorn, sapos mercadores em cabanas sobre palafitas e um golem de lama.

| Criatura | Onde e quando | Vida | Dano | Armadura | Velocidade | Degrau | Tamanho |
|---|---|---|---|---|---|---|---|
| **Gigahorn** | pântanos e planícies, à noite (enxames de 3 a 5) | 16 | 6 | 0 | 0,4 | 1 | inseto de 1 bloco |
| **Lushzard** | pântanos e cavernas exuberantes (grupos de 1 a 3) | 12 | 4 | 0 | 0,4 | 1 | lagarto de 1,45 bloco em pé |
| **Tattletoad** | vilas de cabanas sobre palafitas nos pântanos (1 a 3 por cabana) | 40 | 7 + arma | 0 | 0,32 | 1 | 0,6 bloco mais alto que o jogador (2,4 blocos) |
| **Terrachio** | pântanos e manguezais (sozinho) | 80 | 15,6 | 0 | 0,3 | 1 | 3 blocos de altura |
| **Turcrab** | pântanos e praias (grupos de 2 a 4) | 40 | 11 | 24 | 0,22 | 1 | 1,3 bloco de altura e 3,2 de comprimento, das pinças à cauda (desde a 0.78.0) |

### Gigahorn

- **Neutro:** só ataca quando um do enxame é ferido; então todo o enxame vai atrás do agressor.
- **Ferroada:** aplica **Veneno** por 5 s.
- **Fusão:** quando 4 ou 5 Gigahorns estão juntos e são ameaçados:
  - eles se reúnem e se fundem num **Megahorn completo** por 30 s;
  - depois o Megahorn se divide de volta nos Gigahorns, com a vida proporcional à que ele tinha;
  - os Gigahorns só podem se fundir de novo depois de 1 minuto.
- **Drops:** quitina roxa, chifre nasal de gigahorn e ossos.
- **Poção:** chifre nasal em poção estranha produz **Poção de Veneno**.

### Lushzard

- **Neutro:** revida quando é atacado e alerta os outros por perto.
- **Escalador:** sobe paredes como uma aranha.
- **Brilho:** as flores das costas brilham no escuro.
- **Comida:** é atraído por bagas brilhantes e se reproduz com elas.
- **Drops:** blocos de musgo, carne crua e ardósia profunda.

### Tattletoad

> Refeito na 0.82.0: veja [Tattletoad refeito e a vila nova](#tattletoad-refeito-e-a-vila-nova--versão-0820).

- **Vilas:** 3 ou 4 cabanas de 11 × 11 sobre palafitas, nos pântanos, em volta de uma praça com braseiro e barraca. Cada cabana abriga 1 a 3
  sapos, que nunca somem e não se afastam muito da vila.
- **Defesa em grupo:** atacar um Tattletoad faz todos os sapos por perto lutarem juntos, e a fofoca corre: ninguém vende para o agressor por 1 dia.
- **Paz entre vizinhos:** flechas e golpes de outro Tattletoad não ferem, então eles nunca brigam entre si.
- **Armas:** usam espadas, machados ou arcos (os guerreiros sempre de ferro); o dano da arma soma ao dano base.
  - Pegam do chão espadas, machados e arcos melhores que os seus: lâmina por lâmina, pelo dano; arco por arco, pelos encantamentos.
  - Precisa de `mobGriefing` ligado, como os outros mobs que pegam itens.
- **Movimento:** pulam bem alto, não levam dano de quedas curtas e nadam mais rápido do que andam, com a cabeça fora d'água.
- **Trocas:** clique com o botão direito para trocar peixes por mercadorias; o estoque se renova a cada 5 minutos.
- **Ofícios e roupas:** pescador (chapéu de palha e colete), mercador (manto, capa e bolsa), guerreiro (capacete de casco de tartaruga, com aba e protetor de nariz, de onde os olhos espiam por baixo, e ombreiras).
- **Drops:** cana-de-açúcar, vitórias-régias e bolas de slime.

### Terrachio

- **Hostil:** golem de terra e lama que caça jogadores (modelo do autor, refeito na 0.45.0). Não tem pernas: anda sobre os punhos enormes e arrasta uma cauda de terra.
- **Socos:** golpes de 15,6 de dano, com o punho descendo de cima da cabeça.
- **Braços de borracha:** entre 3,5 e 8 blocos, estica os dois braços, agarra o jogador, puxa-o para perto e o segura por um instante.
- **Bolas de lama:** entre 5 e 20 blocos, arremessa bolas de lama:
  - pequenas, de **7,8 de dano**;
  - grandes, de **14,3 de dano**, que também aplicam Lentidão.
- **Movimento:** nada rápido e salta alto empurrando o chão com os braços; não leva dano de queda.
- **Impacto da aterrissagem:** ao cair de um salto, causa até **13 de dano** a tudo num raio de 4,5 blocos (menos outros Terrachios) e empurra para longe.
- **Drops:** argila, terra e barras de ferro.

### Turcrab

> Refeito na 0.78.0: veja [Turcrab refeito](#turcrab-refeito-e-a-casquinha-de-turcrab--versão-0780).

- **Neutro, agressivo em grupo:** atacar um Turcrab faz a colônia inteira atacar.
- **Nadador:** nada muito mais rápido do que anda e não se afoga.
- **Ladrão:** ao acertar o jogador, pode roubar o item da mão dele:
  - o item fica preso na garra do Turcrab;
  - se o item roubado for uma arma ou ferramenta, o Turcrab causa mais dano;
  - ao morrer, ele sempre solta o item roubado.
- **Jato d'água:** entre 2,5 e 12 blocos, dispara um jato pela garra livre:
  - causa 1 de dano a cada 2 ticks;
  - ignora a invencibilidade após o golpe.
- **Drops:** ervas marinhas, pedaços de carapaça, picles-do-mar (o do Minecraft) e, desde a 0.78.0, carne.

### Recursos da Mojang

Os sons das criaturas novas são sons vanilla do Minecraft:

- traça (Gigahorn);
- axolote e musgo (Lushzard);
- sapo (Tattletoad);
- lama, slime e explosão (Terrachio, bolas de lama e o impacto da aterrissagem);
- tartaruga (Turcrab; trocados na 0.78.0).

As partículas (respingos, bolhas, lama, fumaça) também são vanilla, e as bolas de lama usam a textura do bloco de lama. Modelos e texturas das criaturas são do mod.

## Aerocolossus em terra e voo mais realista — versão 0.29.0

> O voo, as animações e o Mergulho da Broca mudaram na 0.64.0: veja [Aerocolossus refeito](#aerocolossus-refeito--versão-0640).

- **Pouso e luta no chão:** depois de pelo menos 8 s no ar, se a presa está no chão e a menos de 36 blocos, o
  Aerocolossus pode descer planando, com o bico para baixo e erguendo o peito no fim. Ele pousa a uns 7 blocos da
  presa com um baque, um anel de poeira e nuvens.
  - **No chão:** anda sobre as duas pernas, com as asas dobradas para trás junto ao corpo, e morde quem alcança. Os
    passos são pesados, com som de Ravager e poeira do bloco pisado.
  - **Obstáculos:** sobe degraus de até 1,5 bloco e derruba o que estiver acima disso, menos bedrock.
  - **Habilidades:** o Raio Ocular, a Dança dos Ciclones, o Nem Mais um Passo e o Tornado de Almas são lançados de
    pé no chão. As **Asas de Aço** fazem ele levantar voo antes dos rasantes. O **Mergulho da Broca** sai sempre na
    horizontal, cavando a terra.
  - **Decolagem:** volta ao céu quando a presa voa de élitro, sobe mais de 5 blocos acima do chão, fica mais de 8
    blocos acima dele ou se afasta mais de 44 blocos. Também decola de vez em quando depois de 15 s andando, ou se
    perde a presa. A subida tem batidas fortes e uma nuvem de poeira.
- **Voo mais realista**, no estilo do Winger e do Parawinger do Cancermania:
  - **Batida de asa:** a descida da asa é rápida e forte e a subida mais lenta. A asa vem para a frente e morde o ar
    com o bordo de ataque na descida, depois volta para trás e se torce para cima.
  - **Corpo e cabeça:** o corpo sobe a cada batida um pouco depois das asas e balança levemente. A cabeça fica firme
    contra esse balanço.
  - **Cauda e pernas:** a cauda ondula seguindo a batida e abre para fora nas curvas. As pernas seguem atrás com
    atraso.
  - **Planeio:** de tempos em tempos, e sempre que desce, ele plana com as asas abertas e quase paradas. Na subida e
    na decolagem as batidas ficam mais amplas.
  - **Curvas:** o corpo inteiro se inclina para o lado da curva, e ele vira gradualmente em vez de girar de uma vez
    para a presa.
- **Correção do tremor das asas:** a posição da asa era calculada como `idade × ritmo`. Quando o ritmo mudava (início
  de quase toda habilidade, entrada e saída do voo supersônico), a fase saltava dezenas de voltas por tick e as asas
  tremiam descontroladas. Agora a fase só avança tick a tick, e cada pose (amplitude, elevação, varredura, dobra,
  postura de pé, passo e inclinação) muda suavemente.
- **Correção da varredura das asas:** no voo supersônico e na broca as asas iam para a **frente** em vez de para trás.
  Agora vão para trás, como estava descrito.
- **Teste novo:** um GameTest confere que ele desce do céu até o chão, anda atravessando um muro de pedra (quebra o
  que está acima do degrau e deixa a fileira de baixo), continua de pé, fica no chão enquanto a presa está no chão
  e decola quando ela sobe fora do alcance.
- O som do pouso (`hostile.big_fall`) e o dos passos (`ravager.step`) são do Minecraft.

## Aerocolossus — Guardião Elementar do Ar (versão 0.28.0)

> Modelo, invocação e habilidades mudaram na 0.64.0: veja [Aerocolossus refeito](#aerocolossus-refeito--versão-0640). O texto abaixo descreve a versão original.

Um dragão celeste de escamas **branco-peroladas**, marcas **douradas**, um único **olho roxo** na testa e asas de
**penas-lâmina de aço**. É um **Guardião Elementar** (categoria de Gaia, Electronite, Pyrotitan e Monochromatic). Caça
do céu, mas desde a versão 0.29.0 também pousa para andar e lutar no chão.

- **Atributos:** 5000 de vida, 430 de dano (mordida), 50 de armadura, velocidade 0,5, resistência total a repulsão,
  rastreio de 128 blocos e alcance de 3.
- **Tamanho:** o modelo é desenhado 2,22× maior, com **21 blocos de envergadura** (4× a do Flighter). A hitbox é
  de 6 × 6,5 blocos em volta do tronco: o Minecraft só aceita hitbox de base quadrada, então a cabeça, a cauda e as
  pontas das asas ficam para fora dela (os golpes das habilidades usam as medidas do desenho).
- **Imunidades:** fogo, explosões, poções, queda e cactos.
- **Passivas:**
  - regenera **20 por segundo**, como Gaia;
  - não sofre dano das próprias habilidades: os tornados, os blocos que eles arremessam, os próprios golpes e o
    sufocamento nos blocos que atravessa;
  - **perseguição supersônica:** longe da presa, ou quando ela foge de élitro, rompe a barreira do som (estrondo e
    anel de nuvens) e voa a 6–10 blocos por tick. É o Guardião mais rápido depois de Monochromatic.
  - quebra qualquer bloco menos bedrock para continuar ao alcance da presa.
- Só caça jogadores e quem o provocar.

### Habilidades

| Habilidade | Efeito |
| --- | --- |
| **Asas de Aço** | As asas brilham em branco e ele faz de 3 a 5 rasantes supersônicos através da presa. **300** por rasante em tudo que estiver sob os 21 blocos de asa (uma vez por rasante), e corta os blocos no caminho. |
| **Raio de Energia Ocular** | Junta luz no olho por 1,5 s e dispara um raio roxo por 4 s. **125 por tick**, ignorando a invencibilidade. Tem 3,2 blocos de raio e 96 de alcance (mais largo e mais longo que o Raio Concentrado do Lord Golem) e desintegra todo bloco que toca, menos bedrock. |
| **Dança dos Ciclones** | Bate as asas e solta de 3 a 5 tornados pelo chão até a presa. Eles arrancam blocos e jogam mobs e blocos para o alto. **200** a cada vítima. |
| **Mergulho da Broca** | Sobe, dobra as asas e mergulha girando como uma broca (ou avança reto, cavando um túnel como o Stonestake). **40 por tick** no contato. |
| **Nem Mais um Passo** | Puxa o ar e grita num cone de 80° e 48 blocos. Arremessa tudo para longe e aplica **10 s de paralisia** (com ondas sônicas sobre a vítima), Fraqueza II e Náusea. |
| **Tornado de Almas** | Ergue as asas e invoca um tornado azul e verde colossal sobre a presa. Ele cresce por até **2 minutos** e mais 2 blocos de raio a cada morte, até 42. **500 por segundo** dentro dele, e **40%** do dano cura o Aerocolossus. Arremessa blocos e mobs. |

### Invocação, drop e extras

- **Invocação:** voe de élitro acima da **altura 200** do Overworld durante uma **tempestade** por **30 s** (somados;
  o tempo cai devagar fora dessas condições). Ele surge das nuvens 48 blocos à frente, com um trovão (só visual),
  título na tela e uma fala no chat. Os segundos ficam em `aerocolossus.summoning.storm_flight_seconds`.
- **Drop:** a **Pena de Aço** (troféu), membranas de phantom, penas, blocos de ferro e fragmentos de ametista.
- Conquista **"Asas Cortadas"**, ovo gerador, página no Bestiário Torto, ficha no banco de dados do computador e barra
  de chefe própria (moldura de pérola e ouro, medalhão com o olho, vento violeta).
- Configuração em `aerocolossus` no `ucdm-bosses.toml`: vida, dano, armadura, regeneração e o dano de cada habilidade
  (`steel_wings`, `eye_beam`, `cyclones`, `drill`, `soul_tornado`, `soul_heal_percent`).

### Modelo e texturas

- O modelo é o `Aerocolossus.bbmodel` enviado pelo autor, reorganizado em `Recursos/aerocolossus/Aerocolossus.bbmodel`:
  partes com nomes, pivôs nas articulações, cauda em 5 segmentos encadeados e a mandíbula separada. O desenho é o
  mesmo, pixel a pixel. O arquivo original na Área de Trabalho não foi alterado.
- Texturas sem ruído, só com padrões regulares: escamas de pérola em fileiras, filetes de ouro, penas de aço com
  pontas serrilhadas e o olho roxo. Também há máscaras de brilho para o olho e para as asas.
- Para editar: mude o `.bbmodel` no Blockbench e rode `python Recursos/aerocolossus/gerar_modelo.py`. Esse script
  repinta as texturas, embute a textura no `.bbmodel` e gera o `AerocolossusModel.java` a partir de `modelo.java.txt`.
  `gerar_extras.py` gera a barra de chefe, o rabisco do Bestiário e a Pena de Aço.
- **Animações:** batida de asas lenta e pesada, mais rápida e recolhida no voo supersônico, aberta e rígida nas Asas
  de Aço, dobrada na broca. A cauda ondula, as pernas vão para trás, a mandíbula abre no grito e na mordida, e o
  corpo inclina conforme o voo e gira na broca.

### Recursos da Mojang

Os sons são sons do Minecraft com outro tom:

- phantom (voz, dor, mordida, rasante);
- Ender Dragon (rugido, asas, morte);
- explosão e trovão (estrondo sônico);
- tridente com Correnteza (lâminas);
- loop do élitro (tornados);
- sonic boom e carga do Warden (grito);
- sinalizador (carga do raio);
- rebolo (as lâminas afiando);
- golpe de varredura.

As partículas também são do Minecraft: nuvem, sonic boom, end rod, chama e alma azuis, sculk soul e varredura.

### Testes

O jogo agora tem 7 GameTests novos para o Aerocolossus:

1. atributos, categoria, imunidades, imunidade às próprias habilidades e regeneração;
2. raio (125 por tick sem invencibilidade, perfura pedra e não perfura bedrock);
3. Asas de Aço (300 uma vez por rasante);
4. grito (paralisia, fraqueza, náusea e empurrão);
5. broca (40 por tick);
6. ciclones e Tornado de Almas (200; 500 com 40% de cura; cresce com mortes);
7. invocação.

O teste do banco de dados agora conta 20 chefes.

## Investida e plantações — versão 0.27.0

- **Área maior:** os mobs do UCDM que quebram paredes (os de mais de 150 de vida) e não são bosses quebram uma faixa
  maior à frente deles.
  - Ela tem um bloco a mais de cada lado e um acima do corpo, e 2,5 blocos de profundidade (antes, 1,5).
  - Isso vale também para a cabeçada do Sauronyx.
  - Os bosses continuam como na 0.26.0.
- **Investida:** quando há paredes entre eles e a presa, às vezes (35% a cada meio segundo, com 8 s de descanso depois)
  esses mobs **investem**.
  - Só acontece com a presa entre 6 e 40 blocos e o mob no chão.
  - Antes de correr, o mob dá um rugido e levanta uma nuvem de poeira.
  - Ele corre em linha reta até a presa a 10 blocos por segundo, por até 3 s, levantando terra do chão a cada passo.
  - A cada 2 ticks derruba os blocos fracos à frente, na área maior.
  - A investida termina na presa, com uma mordida e um empurrão, ou contra uma parede forte demais para quebrar.
  - Os bosses nunca investem.
  - Os sons de rugido, passos e impacto são do jogo (assets da Mojang).
- **Morangos e pimentas plantáveis:** como cenouras, plantam-se direto na terra arada e continuam comestíveis.
  - O **morangueiro** é uma moita baixa de folhas de três lobos que dá flores brancas e depois morangos vermelhos.
  - A **pimenteira** é uma planta alta, de folhas aos pares, que dá flores brancas e depois pimentas compridas penduradas.
  - Cada um tem 8 idades e 4 desenhos.
  - Maduros, dão de 1 a 4 frutos (mais com Fortuna).
  - Aldeões fazendeiros podem plantá-los e a composteira os aceita.
  - As texturas são desenhadas pixel a pixel em `Recursos/crops/gerar_texturas.py`, nas cores dos itens.

## Paredes fracas e Ultracarbono — versão 0.26.0

- **Mobs pesados quebram paredes fracas:** todo mob do UCDM com mais de **150 de vida máxima** que esteja perseguindo
  um alvo e esbarre em blocos derruba os que estão à frente dele, na largura e na altura do corpo.
  - Só quebra blocos **tão fracos quanto pedregulho ou mais**, pelos valores base do jogo: dureza até 2 e resistência a
    explosões até 6, os do pedregulho.
    - Quebra terra, areia, cascalho, madeira, folhas, vidro, lã, pedra e pedregulho.
    - Não quebra ardósia profunda, tijolos de pedra, blocos de metal nem obsidiana.
  - Nunca quebra blocos com conteúdo (baús, fornalhas) nem os que o Wither não quebra.
  - Respeita a regra mobGriefing, e mobs domados ou montados não quebram nada.
  - Os blocos quebrados caem como itens.
  - Se o alvo está emparedado (sem caminho e fora de vista), o mob anda direto até ele e atravessa a parede.
  - Vale só para os mobs do UCDM: Warden, Wither e outros do jogo continuam como eram.
  - A cabeçada do Sauronyx segue a mesma regra. A tag `ucdm:sauronyx_breakable` deixou de existir, e agora ele também
    quebra pedra.
- **Sauronyx:** a vida base subiu de 160 para **200**.
- **Bolas de fogo do Shogalla:** além do dano, cada explosão abre uma **cratera** como a de um creeper (potência 3),
  quando a regra mobGriefing permite.
  - O empurrão da explosão atinge todos, menos os Shogallas.
  - O dano continua sendo o da bola: 20 num raio de 3 blocos, sem somar o dano da explosão comum.
- **Bloco de Ultracarbono:** nove lingotes de ultracarbono, e de volta.
  - Dureza 80 e resistência 1200; precisa de picareta de adamantita ou melhor.
  - Serve de base de sinalizador e está nas tags `c:storage_blocks`.
  - A textura é a do bloco de titânio (que vem do bloco de netherita, asset da Mojang) repintada no preto e nos cinzas do
    lingote, com uma moldura branca como o contorno branco dos itens.
- **Aba de materiais reorganizada**, aproveitando as 9 colunas da aba:
  - Primeiro o equipamento, uma linha por metal, do meganium ao ultracarbono: espada, pá, picareta, machado, enxada,
    capacete, peitoral, calças e botas.
  - Depois os blocos de armazenamento e, logo abaixo de cada um, o seu lingote ou gema.
  - Em seguida os minérios, os metais brutos e as peças (lingote de relâmpago, pó e lingote de carbono, haste de fibra de
    carbono) e, por fim, os pós do triturador.

## Correção — versão 0.25.1

- **Bolas de fogo do Shogalla:** ele agora cospe rajadas de **1 a 3 bolas de fogo**.
  - A primeira vai no alvo; as outras saem 2,5 blocos para cada lado dele, para cercar quem tenta desviar.
  - A cada bola ele recua a cabeça e dá um bote com a mandíbula.
  - Cada bola **explode** ao bater em algo, com **20 de dano** e fogo em todos num **raio de 3 blocos**. Os Shogallas
    não se ferem com elas.
  - A explosão não quebra blocos; o fogo no chão continua dependendo da regra mobGriefing.
  - O acerto direto, que antes dava 30 de dano, agora conta como a explosão (20).
  - O som da explosão é o de explosão comum do jogo (asset da Mojang).
- **Textos:** o Guia de Campo e o Banco de Dados descrevem as rajadas; o alcance das chamas no texto foi corrigido para 18
  blocos.

## Flighter a pé — versão 0.25.0

### Flighter

- **Pernas:** o Flighter ganhou duas perninhas sob a barriga, cada uma com coxa e pé com três garras cor de marfim.
  - No modelo, ficam atrás das asas.
  - Na textura, ocupam uma área que estava vazia. São desenhadas por `Recursos/monster3/melhorar_texturas.py` em padrões
    regulares (coxa na cor do corpo com faixas, pés escuros).
- **Andar:** agora ele também anda, com as asas dobradas nas laterais.
  - Em voo, as pernas ficam recolhidas para trás.
  - Às vezes pousa para passear.
  - Pousa sempre que se cansa com uma presa por perto, ou quando não acha um teto escuro para dormir depois de algumas
    buscas.
  - Andar o faz descansar.
  - Depois de pelo menos 8 s no chão, e com um terço do fôlego recuperado, levanta voo de novo. Isso acontece por acaso
    quando está à toa, ou quando a presa foge para mais de 14 blocos ou sobe onde ele não alcança a pé.
  - Na água, levanta voo na hora.
- **Ataques no solo**, com animações próprias:
  - **Mordida:** o focinho avança para a frente e para baixo e volta. Causa o dano normal e mantém o roubo de vida.
  - **Golpe de Asas:** abre as asas para cima e as varre para a frente juntas.
    - Atinge tudo à sua frente (2,6 blocos) com 3/4 do dano da mordida e empurra os alvos.
    - Nunca atinge outro Flighter.
    - Ele prefere este golpe quando há mais de um inimigo por perto.
- **Textos:** o Guia de Campo e o Banco de Dados descrevem o andar e os ataques no solo.

### Correção — Berinkong

- **Tamanho:** o Berinkong agora tem praticamente o tamanho do Killer Kazuo. Antes tinha a mesma altura, mas parecia
  bem menor por ser bípede e achatado.
- **Como foi medido:** pela maior silhueta de cada um, a frente do Berinkong (43 × 28 px) contra o lado do Kazuo
  (24 × 25 px, a 3,6 vezes).
- **Resultado:**
  - escala de 2 → **2,55**;
  - hitbox de 2,2 × 5,3 → **2,8 × 6,8**;
  - fica de pé mais alto que o Kazuo de quatro.

## Correção — versão 0.24.2

- **Rosto do Sauronyx:** voltou a aparecer do lado esquerdo da cabeça.
  - Os olhos e a boca ficam em dois planos colados nas laterais da cabeça, pintados de um lado só.
  - A correção dos espinhos do Shogalla (0.24.1) passou a desenhar sempre a mesma face de cada plano, e no plano da
    esquerda essa era a face sem pintura.
  - Agora `Recursos/monster8/gerar_modelos.py` escolhe, para cada plano, a face que tem pixels na textura.

## Correção — versão 0.24.1

- **Tamanhos da Monster Update VIII:** as porcentagens agora valem para os bichos como são desenhados, e não para as
  hitboxes.
  - O tamanho de um modelo é o da sua vista lateral: a raiz de altura × comprimento. Assim um bicho alto e curto e um
    baixo e comprido se comparam de forma justa.
  - Por essa medida, o Sauronyx é 10% maior que o Bananossauro e o Shogalla é 10% maior que o Giga Lurker.
  - O Ulliemurus é 10% maior que o Shogalla e o Stegas é do tamanho do Anker.

  | Criatura | Escala | Altura desenhada | Hitbox |
  |---|---|---|---|
  | Sauronyx | 3,93 (era 4,1) | 8,7 blocos | 4,6 × 8,3 |
  | Shogalla | 3,27 (era 2,55) | 14,1 blocos | 5,7 × 12,7 (era 8,25 × 9,35) |
  | Stegas | refeito na 0.106.0 | 5,4 blocos | 3,3 × 4,1 (era 3,78 × 4,4) |
  | Ulliemurus | 3,33 (era 2,2) | 18,3 blocos | 4,6 × 16,6 (era 9,1 × 10,3) |

- **Hitboxes:** as do Shogalla e do Ulliemurus ficaram do tamanho do corpo, e não mais um cubo muito maior que eles.
  - A mordida do Shogalla e os golpes do Ulliemurus alcançam além da hitbox, até onde vão a cabeça e as patas.
  - As chamas do Shogalla saem de uma boca a uns 11 blocos de altura, então o alcance subiu de 10 para 18 blocos (cerca
    de 13 blocos pelo chão).
- **Espinhos do Shogalla:** não têm mais a linha pontilhada atrás deles.
  - A espessura de 0,04 px dada aos planos deslocava a textura, e a borda de trás pegava pixels de outra parte dela.
  - Agora os planos (os espinhos e a crista do Shogalla, a vela do Sauronyx) não têm espessura e desenham uma face só,
    visível dos dois lados.
- **Koko Seko:** não é uma galinha nem nada parecido; é um montinho de **esterco vivo**.
  - O Guia de Campo, o Banco de Dados e o Nexus foram reescritos (nome científico *Stercus vivens*).
  - Os sons de galinha viraram sons de slime pequeno (asset da Mojang), mais graves, com passos de lama.

## Monster Update VIII (Mesozoic) — versão 0.24.0

Quatro répteis gigantes, um veneno novo e a correção da reprodução das criaturas grandes.

| Criatura | Onde e quando | Vida | Dano | Armadura | Velocidade | Degrau | Tamanho |
|---|---|---|---|---|---|---|---|
| **Sauronyx** | selvas e planícies, à noite (sozinho) | 160 | 25 | 0 | 0,38 | 1 | 10% maior que o Bananossauro |
| **Shogalla** | desertos, à noite (sozinho) | 400 | 35 | 0 | 0,28 | 2 | 10% maior que o Giga Lurker |
| **Stegas** | planícies e pradarias, de dia (bandos de 2 a 4) | 150 | 20 | 16 | 0,28 | 1 | igual ao Anker |
| **Ulliemurus** | planícies e savanas, de dia (bandos de 2 a 3) | 500 | 40 | 12 | 0,25 | 1 | 10% maior que o Shogalla |

### Sauronyx

> Refeito na 0.91.0: veja [Sauronyx refeito e Rusted](#sauronyx-refeito-e-rusted--versão-0910).

- **Caçador:** ataca animais, aldeões e jogadores.
- **Mordida:** aplica **veneno termojurássico** por 7 s. Ele é imune ao próprio veneno.
- **Cabeçada:** quando esbarra numa parede a caminho do alvo, abaixa a cabeça e derruba os blocos fracos à frente:
  - os blocos que caem: terra, areia, cascalho, madeira, folhas e pedregulho (tag `ucdm:sauronyx_breakable`);
  - nunca derruba pedra nem blocos com conteúdo (baús, fornalhas);
  - respeita `mobGriefing`;
  - os blocos derrubados soltam seus itens, e o alvo à frente também leva o golpe.
- **Variantes:**
  - verde nas selvas;
  - **enferrujado** (marrom-ferrugem, textura "Rustedonyx" do modelo) nas planícies;
  - aleatória quando vem de ovo ou comando.
- **Drops:**
  - escamas de sauronyx (1–3);
  - dentes de sauronyx (0–2);
  - ossos e carne crua.

### Shogalla

> Refeito na 0.79.0: veja [Shogalla refeito](#shogalla-refeito-e-as-escamas-novas--versão-0790).

- **Caçador caótico:** ataca animais, aldeões, jogadores e monstros de outras espécies.
  - Nunca ataca outro Shogalla nem os chefes.
  - De tempos em tempos, ruge e troca de alvo para o mais próximo.
- **Chamas:** lança chamas pela boca por 2 s, com 18 blocos de alcance (10 até a 0.24).
  - Causam 3 de dano a cada 2 ticks e incendeiam os alvos.
  - Não ferem outros Shogallas.
- **Bola de fogo:**
  - causava 30 de dano sem explodir; desde a 0.25.1 são rajadas de 1 a 3, que explodem com 20 de dano;
  - acende fogo e abre uma cratera onde cai, se `mobGriefing` permitir.
- Imune a fogo e lava.
- **Drops:**
  - escamas de shogalla (2–4, não queimam);
  - blocos de magma;
  - obsidiana;
  - bifes de Shogalla (3–6; eram de vaca até a 0.79.0) e uma Glândula de Fogo.

### Stegas

Refeito na 0.106.0: ver "Stegas refeito", acima.

- **Neutro:** avisa jogadores e monstros que se aproximam e ataca quem insiste.
  - Quem o alimenta com **fardo de feno** passa a ser tolerado.
  - Defende o bando quando um membro é atacado.
- **Rabada:** 20 de dano em todos que a cauda toca.
- **Espinhos:** lança os 4 espinhos da cauda, 11 de dano cada.
  - Nunca acertam outro Stegas.
  - Não podem ser recolhidos.
- **Imune a projéteis** (flechas, tridentes, bolas de fogo de projétil).
- Pasta grama.
- Reproduz-se com fardo de feno e não pode ser domesticado.
- **Drops:**
  - Carne de Stegas (2–5; era de vaca até a 0.105.0) e ossos;
  - **fragmento de placa de stegas** (35% de chance, aumentada por Saque).

### Ulliemurus

Refeito na 0.72.0; veja a seção dela para o comportamento e os drops atuais.

- **Neutro de verdade:** só ataca quem o provoca, e o bando inteiro o defende.
- **Pisada:** ergue as patas dianteiras e pisa o chão, com tremor de câmera.
  - Causa **50 de dano** num raio de 9 blocos e joga os atingidos para o alto.
  - Nunca atinge outro Ulliemurus.
- Também ataca com golpes diretos.
- **Alimentação:** come as folhas das copas das árvores, com o pescoço erguido.
  - Não destrói as folhas.
  - Recupera vida, e os filhotes crescem mais rápido.
- Reproduz-se com fardo de feno e não pode ser domesticado.
- Não sofre dano de queda.
- **Drops:**
  - escamas de ulliemurus;
  - carne crua e ossos.

### Veneno termojurássico

- **Efeito:** causa 3 de dano (o triplo do veneno) no mesmo ritmo do veneno.
  - Diferente do veneno, **pode matar**.
- **Poções:** dente de sauronyx em poção estranha.
  - Redstone prolonga: 45 s → 1 min 30 s.
  - Pó de glowstone fortalece: nível II, 21,6 s.
  - Existem também as versões arremessáveis, persistentes e as flechas com efeito.

### Reprodução das criaturas grandes

- **O problema:** o objetivo vanilla de reprodução só deixava o par cruzar com os centros a menos de 3 blocos. Ele também
  só procurava parceiros a 8 blocos do centro.
- **O efeito:** criaturas mais largas que isso (o **Anker**, a Stegas, o Ulliemurus) encostavam os corpos e ficavam
  andando uma contra a outra para sempre.
- **A correção:** agora elas cruzam quando os corpos estão a até 2 blocos de se tocar e procuram parceiros a 8 blocos
  além do próprio corpo.
- **Onde vale:** Anker, Stonestake, Morangoceratops, Stegas e Ulliemurus.

### Visual, sons e texturas

- **Modelos:** os do Blockbench do autor, com animações próprias para cada criatura:
  - corrida e cabeçada do Sauronyx;
  - bocarra, cuspe e rugido do Shogalla;
  - pastar e arremesso de cauda do Stegas (refeitos na 0.106.0);
  - pescoço nas copas e pisada do Ulliemurus.
- **Brilho:** os olhos e a vela do Sauronyx brilham no escuro, assim como os olhos do Shogalla.
- **Texturas:** as do autor, com sombreamento por face e padrões regulares (escamas, faixas), sem ruído. Geradas por
  `Recursos/monster8/melhorar_texturas.py`.
- **Recolorações de assets da Mojang:**
  - o espinho do Stegas era a textura da flecha vanilla em vermelho (até a 0.105.0);
  - o ícone do veneno termojurássico é o ícone do veneno vanilla em laranja.
- **Sons:** todos vanilla (assets da Mojang):
  - hoglin e ravager no Sauronyx (trocados na 0.91.0);
  - ravager, ghast e blaze no Shogalla (trocados na 0.79.0);
  - farejador no Stegas (trocado na 0.106.0);
  - farejador, ravager e camelo no Ulliemurus.
- **Guia de Campo:** 36 criaturas.
- **Banco de Dados:** 57 espécimes.

## Correção — versão 0.23.1

- **Máquinas:** os textos do Compressor de Tungstênio, do Combinador Nuclear e do Transformador de Carbono não saem
  mais da janela; as linhas longas encolhem para caber.
- **Ovos geradores:** na aba criativa, os ovos de mobs e os de chefes vêm da criatura com menos vida até a com mais
  vida; em caso de empate, a de menos dano vem primeiro.
- **Orbe Caótico:** substitui o Coração Pyro como drop e troféu do Pyrotitan. É um orbe vermelho como uma pérola, ainda
  sem função (deixou de ser combustível). Textura da pérola do Ender recolorida (asset da Mojang), gerada por
  `Recursos/pyrotitan/gerar_orbe.py`.
- **Fragmento de Raio:** perdeu o contorno branco.

## Boss Update — versão 0.23.0

O Boss Comum, primeiro degrau da hierarquia, a caverna onde ele dorme e o metal que só ela ensina a fazer.

### Caverna da Rocha do Fogo Negro

- **Onde fica:** nas camadas mais profundas do Overworld (centro entre y −46 e −30), mais ou menos uma a cada 32×32
  chunks.
- **Formato:** um salão com metade da extensão da caverna de Vankyu, de pedra negra, ardósia e derivados (tijolos,
  rachados, ladrilhos, um pouco de pedra negra dourada), com piso de tijolos e lanternas de alma.
- **Totem:** fica no meio do salão. Tem uma base entalhada, a coluna de **runas roxa e branca** em volta da
  **Rocha Selada** e os quatro selos dos quatro magos nos cantos.
- **Salas:** três salas se abrem do salão por corredores curtos:
  - um depósito de **barris vazios**;
  - uma sala de **baús** com pedregulho, ardósia e pedra negra; um dos três sempre guarda a **Planta do Transformador
    de Carbono**;
  - uma **biblioteca** com estantes e um **atril com um livro** que conta a história do necromante (as páginas seguem o
    idioma do jogo).
- **Geração:** como a caverna de Vankyu, tudo sai da semente do mundo e cada chunk constrói só as próprias colunas.
- **Localizar:** `/ucdm locate black_fire_cave` mostra as cavernas mais próximas.

### Rocket Tyrant

Um necromante encapuzado, de olhos vermelhos, selado há milênios numa rocha de pedra negra por quatro magos de clãs
inimigos, para que seu poder não arrasasse o continente.

**Como despertar:**
- **Tocar na Rocha Selada** (clicar ou bater) rompe o selo: as runas se apagam, a rocha racha e ele aparece diante
  de quem a tocou, com título e mensagem.
- Cada caverna liberta **um único** Rocket Tyrant.

**Visual:** usa a skin enviada pelo autor no modelo de jogador, com olhos que brilham no escuro e poses próprias:
- os braços erguidos para a Necromancia;
- o braço apontado para o Raio;
- afundando no portal e subindo do outro.

**Boss Comum:** é o primeiro degrau da hierarquia cósmica do UCDM, e as regras universais (dano percentual e teto de
dano) valem para ele desde a 0.96.0.

| Atributo | Valor |
| --- | --- |
| Vida | 500 |
| Dano | 25 (as duas mãos, 35) |
| Armadura | 6 |
| Velocidade | 0,42 |
| Resistência a repulsão | 1 |
| Distância máxima do totem | 128 blocos |
| Alcance corpo a corpo | 1,5 bloco |
| Regeneração | 1 por segundo |

É imune a efeitos de poção, queda, cactos e às próprias habilidades.

**A luta é um sorteio** (de novo desde a 0.102.0), sem descanso e sem nada que o interrompa:
- **Golpes:** direita, esquerda e as duas mãos.
- **Raio da Absorção:** 0,7 s juntando a energia, depois 3 s de um feixe preto e roxo que gira devagar.
  - Causa 3 por tick, ignorando a invulnerabilidade, e o cura por tudo o que drena.
  - É um feixe de energia: a armadura reduz o dano, paredes e escudos o param, e Electronite, Monochromatic e Nexus Drake o absorvem.
- **Necromancia:** ergue de 4 a 8 monstros ou animais vanilla (nunca chefes).
  - Primeiro vêm os que **morreram perto dele** (até 32 blocos, nos últimos 3 minutos); o resto são tipos aleatórios.
  - Têm metade da vida, causam 50% mais dano e são 20% mais lentos. Até animais como vacas e ovelhas atacam.
  - Aparecem **translúcidos e em preto e branco**, desenhados por um shader próprio.
  - Seguem o alvo dele, não se ferem entre si e somem depois de **10 s sem alvo**. Se ele morrer, definham.
- **Pulso Negativo, Mãos da Cova, Muralha de Ossos, Oferenda e Orbe Negativo:** ver as seções das versões 0.97.0 e 0.102.0.
- **Portal de Sombra:** quando o alvo está a mais de 14 blocos ou escondido, ele afunda num portal no chão e surge de outro
  **atrás do alvo**.
- **Doppelganger:** todo jogador que ele mata é lembrado com a armadura e os itens nas mãos que tinha ao morrer.
  - Na luta seguinte, a **sombra** de um deles volta ao lado dele, com a skin do jogador, translúcida e em
    preto e branco, e cópias desse equipamento, que nunca caem.
  - Volta a sombra do jogador que ele está enfrentando ou, na falta dela, a do último que não está por perto.
  - Luta como o jogador: corpo a corpo, ou com o arco se era o que ele segurava.

**Drops:**
- **Fragmento do Selo** (troféu);
- a **Planta do Transformador de Carbono**;
- pó de carbono;
- obsidiana.

**Também ganhou:** ovo gerador, conquista "Selo Quebrado", barra de chefe própria (pedra negra com runas e um capuz de
olhos vermelhos), página no Banco de Dados (família "Bosses Comuns"; agora 53 espécimes) e página e rabisco no
Bestiário Torto. Os sons são os do evocador, bem mais graves (assets da Mojang).

### Ultracarbono

Uma liga de califórnio, carbono, netherita e diamante.

**Como fazer:**
- **Lingote de Carbono:** pó de carbono na fornalha (ou no alto-forno).
- **Transformador de Carbono:** a máquina que sucede o Combinador Nuclear.
  - Funde um lingote de califórnio, um de carbono, uma sucata de netherita e um diamante em um lingote de
    ultracarbono.
  - Usa 1200 FE/t por 20 s e armazena 4.000.000 FE.
  - Só pode ser construída com a **Planta** (consumida na receita), junto com califórnio, blocos de califórnio, o
    Combinador Nuclear, um lingote de netherita e blocos de diamante.

> As armas, ferramentas e arcos voltaram a estes números na 0.102.0. As armaduras seguem a tabela da versão 0.103.0.

**Equipamento:** é feito na bancada **por cima do equipamento de califórnio**, mantendo encantamentos, nome e
desgaste.

| Peça | Armadura | Resistência | Repulsão |
| --- | --- | --- | --- |
| Capacete | 35 | 30 | 0,5 |
| Peitoral | 75 | 30 | 0,5 |
| Calças | 67 | 30 | 0,5 |
| Botas | 35 | 30 | 0,5 |

| Ferramenta | Dano |
| --- | --- |
| Espada | 60 |
| Pá | 58,5 |
| Picareta | 58 |
| Machado | 62 |
| Enxada | 1 |

- Todas as ferramentas têm 50.000 de durabilidade e eficiência 400.
- O limite de resistência de armadura do jogo subiu para comportar os 120 de um conjunto completo.
- **Texturas:** as do titânio, pretas com contorno branco puro (cabos inclusos), geradas por
  `Recursos/boss_update/gerar_texturas.py`.

### Testes

- **Novos testes:** cobrem os números do ultracarbono e a herança dos encantamentos, a máquina, os atributos do
  Rocket, a Necromancia (os mortos primeiro, metade da vida, 50% mais dano, mais lentos e sumindo sem alvo), o Raio,
  os Doppelgangers, o Portal e a caverna (totem, runas, três baús com a planta num deles, barris, atril e a quebra do
  selo).
- **Verificação visual:** a caverna, o totem, os erguidos em preto e branco, a sombra, o portal e a armadura de
  ultracarbono foram conferidos no jogo.

## Pyrotitan — Guardião Elementar do Fogo (versão 0.22.0)

### Correção — versão 0.22.5: empalamento do Morangoceratops e nome do computador

- **Empalamento infinito do Morangoceratops:** quem estava nos chifres podia ficar preso para sempre.
  - O caso principal era quando o mundo era salvo ou recarregado no meio do empalamento: ao sair do mundo, ao
    desconectar estando nos chifres, ou quando o chunk descarregava. A vítima voltava montada nele, mas o estado
    "empalando" e o tempo restante não eram salvos, então nada a soltava.
  - Agora o tempo restante é salvo e a contagem continua de onde parou.
  - Uma trava de segurança joga para fora qualquer um que esteja em cima dele sem um empalamento ativo, ou que passe
    mais de 5 s nos chifres.
  - Um mob empalado também não consegue mais "pilotar" o Morangoceratops.
- **Computador do Laboratório Maximus em inglês:** o nome era "Laboratório Maximus Computer", meio em português.
  Agora é **"Maximus Laboratory Computer"**, e as outras menções em inglês viraram "Maximus Laboratory". O nome em
  português não mudou.
- Dois testes novos:
  - um Morangoceratops com IA, contra um jogador em modo sobrevivência, nunca segura ninguém por mais de 4 s;
  - depois de recarregar, o empalamento termina no tempo certo, e um montado sem empalamento é jogado fora na hora.

### Correção — versão 0.22.4: dano de raios, lasers e lança-chamas

- **O problema:** o Lança-chamas do Pyrotitan e do Royal Saurophaganax, o Raio Gama do King Lurker, o Raio da Morte
  de Xal'thurion e os lasers do Lord Golem usavam o tipo de dano "magia indireta" do Minecraft.
  - Esse tipo ignora a armadura e é multiplicado pela dificuldade (×1,5 no Difícil).
  - Como esses ataques acertam a cada tick, matavam um jogador de armadura completa num instante.
- **Raios e lasers** (Raio Gama, Raio da Morte, Laser do Olho e Laser Concentrado) agora usam o tipo
  `energy_beam` do mod, o mesmo dos outros feixes de energia:
  - a armadura, os encantamentos e os efeitos reduzem o dano normalmente, e a dificuldade não o multiplica;
  - Electronite, Monochromatic e Nexus Drake **absorvem** esses raios, como fazem com os outros feixes.
- **Lança-chamas** ganharam um tipo próprio, `ucdm:flamethrower`:
  - reduzido por armadura, encantamentos e efeitos, como qualquer golpe;
  - creditado ao chefe (mensagem de morte própria);
  - a dificuldade não o multiplica;
  - a Resistência ao Fogo **não** o anula.
- Os valores de dano não mudaram. Um teste novo confere que 25 de dano chega inteiro num jogador sem armadura e cai
  para menos de 40% num jogador com netherite completo, nos dois tipos.

### Correção — versão 0.22.3

- **Passeio no Asfalto:** a vítima ficava a uns 7 blocos de altura, num ponto que não batia com os braços, e era
  arrastada pelo ar. Agora ela é sempre arrastada por uma superfície:
  - Ao agarrar, ele se curva com os joelhos dobrados e os **dois punhos no chão**, 7 blocos à frente dos pés. A vítima
    fica presa no chão, logo à frente dos nós dos dedos, rente à superfície.
  - **Na horizontal**, ele acompanha o terreno: sobe e desce degraus, cai de beiradas e atravessa paredes. Atrás da
    vítima fica uma **vala** cavada no chão, e ela nunca afunda mais de um bloco abaixo dos pés dele.
  - **Para baixo** (35% das vezes), ele cava um poço, com a vítima apertada contra o fundo.
  - **Agarrando no ar**, ele mergulha até que a presa fique sob os punhos e desce com ela até o chão. Enquanto ele
    desce, a vítima fica presa no chão onde foi pega. Só depois de pousar ele começa a arrastar.
- Dois testes novos conferem que a vítima fica no chão e no punho, tanto no agarrão em terra quanto no feito no ar.
  O resultado também foi conferido visualmente no jogo.

### Correção — versão 0.22.2

- **Texturas piscando no Pyrotitan:** algumas faces do modelo ficavam exatamente no mesmo plano. Como o mob é
  desenhado sem descartar as faces de trás, elas disputavam o desenho e piscavam.
  - **Cabeça:** as orelhas e a base dos chifres coincidiam entre si e com as laterais do crânio. Agora as orelhas
    ficam mais baixas, sob os chifres, e as duas peças afundam um pouco no crânio.
  - **Asas:** dobrada, a metade de fora da asa gira no próprio plano e caía exatamente sobre a metade de dentro, e o
    osso da asa encostava nas costas. Agora a asa fica um pouco afastada das costas, e a metade de fora fica um pixel
    e pouco mais atrás.
  - **Braço:** o braço superior ficava rente às laterais do ombro e agora fica dentro dele.
- Conferi o modelo inteiro em busca de outras faces coincidentes expostas, e não sobrou nenhuma.

### Correção — versão 0.22.1

- **Barra de chefe do Pyrotitan:** aparecia como um bloco preto e magenta (a textura de "arquivo faltando"), porque o
  estilo temático estava registrado, mas a imagem dele nunca tinha sido criada. Agora ela existe:
  - a moldura é de rocha negra com veios de magma, com uma cabeça de touro de chifres pretos no meio e um chifre
    curvo em cada ponta;
  - o preenchimento é magma corrente, do vermelho-escuro ao branco-amarelado no centro;
  - o vazio é carvão frio com uma linha de brasas.
- A imagem sai de `Recursos/pyrotitan/gerar_bossbar.py`. Todos os outros estilos de barra foram conferidos e já tinham
  imagem.

Um minotauro alado de pele vermelha, chifres pretos curvados para baixo e asas de dragão.

**Modelo e texturas** (o modelo atual é o da [0.59.0](#pyrotitan-refeito--versão-0590)):
- **A pele muda de cor com o fogo.** São quatro peles: vermelha (fogo comum), magenta (azul), vinho (verde) e
  carvão (negro).
  - Durante uma habilidade ou golpe, ele fica com a cor do fogo usado.
  - Parado, a cor acompanha a vida: comum acima de 75%, depois azul, verde e, abaixo de 25%, negro.
- Os olhos brilham na cor do fogo. **Veios de magma** se espalham pelo corpo em três estágios (75%, 50% e 25%
  da vida).

| Atributo | Valor |
| --- | --- |
| Vida | 6500 |
| Dano | 550 (mais o bônus do fogo) |
| Armadura | 60 |
| Velocidade | 0,45 |
| Resistência a repulsão | 1 |
| Rastreio de jogadores | 128 blocos |
| Alcance corpo a corpo | 3 blocos além do corpo |
| Regeneração | 20 por segundo (como Gaia) |

- **Guardião Elementar**, como Gaia, Electronite e Monochromatic. Caça jogadores e quem o provocar.
- Voa e **derruba qualquer bloco** (menos bedrock, blocos indestrutíveis e blocos com inventário) para alcançar o alvo.
- É imune a fogo, explosões, efeitos de poção, queda, cactos, sufocamento e às próprias habilidades.
- **Sons:** os do Ender Dragon (rosnados, dano, morte e batidas de asa), tocados muito mais lentos e graves pelo
  `sounds.json` (assets da Mojang, sem copiar arquivos). Lança-chamas, bolas de fogo e Pyrodama reaproveitam os sons
  do Royal Saurophaganax.

### Pirocinese: os quatro fogos

Qualquer ataque pode usar um destes fogos:

| Fogo | Bônus de dano |
| --- | --- |
| Comum | nenhum |
| Azul | +40% |
| Verde | +120% |
| Negro | +250% |

Quanto mais forte o fogo, mais raro. As cores fortes vão sendo liberadas e ficando mais frequentes conforme ele perde
vida:

| Vida | Azul | Verde | Negro |
| --- | --- | --- | --- |
| Acima de 75% | 15% | — | — |
| 75% a 50% | 25% | 10% | — |
| 50% a 25% | 30% | 20% | 5% |
| Abaixo de 25% | 30% | 30% | 15% |

Contra um **oponente mais forte** (outro chefe, qualquer coisa com 300 de vida ou mais, ou um jogador com 20 de
armadura ou mais), ele sobe uma linha nessa tabela e as chances dobram.

### Fases

1. **Acima de 60%: no chão, com força bruta.** Só voa se o alvo estiver 8 blocos acima dele ou planando de élitro.
2. **De 60% a 25%: no ar.** Libera Pyrodama e Mergulho Nuclear.
3. **Abaixo de 25%: os dois.** Alterna entre chão e ar a cada 15 s e libera a Supernova.

Cada troca de fase é marcada por um **rugido** com uma onda de fogo.

### Passivas

- **Absorção de Calor:** qualquer contato com fogo, lava ou magma cura 4% da vida (uma vez por segundo); desde a 0.60.0, o calor que ele bebe acaba.
- **Regeneração Contínua:** 20 por segundo.
- **Toque Incandescente:** todo ataque e habilidade põe fogo no alvo.
- **Aura Térmica:** a até 12 blocos, a água ferve (fontes, correntes e blocos alagados) e gelo e neve derretem.
  Quem estiver perto leva 40 de dano por segundo (ignorando invulnerabilidade) e pega fogo.
- **Imunidade às próprias habilidades.**

### Habilidades

Os danos abaixo são os do fogo comum; o fogo colorido multiplica todos eles.

- **Lança-chamas:**
  - Estende os dois braços e solta um jato largo de cada mão, cada um atrás de um alvo (até 2), por 3 s.
  - 25 de dano por tick ignorando a invulnerabilidade, com alcance de 80 blocos.
  - **Carboniza** os atingidos e o chão.
  - O jato tem a cor do fogo usado.
- **Bolas de Fogo:**
  - De 7 a 12 bolas surgem uma a uma num anel vertical atrás da cabeça.
  - Depois são arremessadas no alvo, uma por vez e com imprecisão: 75 no impacto, e cada uma explode.
- **Pyrodama:**
  - Com os braços erguidos, ele infla sobre a cabeça uma bola de fogo **colossal** (raio 18, maior que o Fogo
    Escaldante do Royal Saurophaganax) e a arremessa.
  - Causa 500 por tick, apaga tudo por onde passa (menos bedrock) e leva cerca de 22 s para sumir.
- **Passeio no Asfalto:**
  - Avança (correndo ou voando) e agarra o alvo e, se houver, um segundo alvo perto dele.
  - Arrasta os dois por 2 s, na horizontal ou para baixo (35% das vezes), cavando uma trincheira ou um buraco.
  - 500 a cada 2 ticks em quem está preso e 240 em quem estiver no caminho; depois os arranca do chão e os arremessa.
- **Mergulho Nuclear:**
  - Sobe 30 blocos, mira e mergulha no alvo (desde a 0.60.0, no lugar marcado no chão).
  - Abre uma **cratera de 30 blocos de diâmetro** e 7 de fundo, com magma e fogo no fundo.
  - 800 em tudo que estiver nela; **a tela de quem está perto treme**.
- **Punho Pistão:**
  - Puxa o braço direito para trás enquanto ele brilha de vermelho a branco (1 s), e então soca.
  - 1100 de dano, e o alvo é arremessado 30 blocos em linha reta **atravessando os blocos**, com +80 por bloco.
- **Martelo Sísmico:**
  - Ergue os dois punhos e os bate no chão, e uma onda de terra corre em anel até 28 blocos.
  - Quem estiver no chão quando ela passar leva 450 e é lançado 8 blocos para cima.
  - Quem estiver no ar (pulando ou voando) escapa.
- **Arremesso de Montanha:**
  - Arranca um pedaço de terreno à frente (10 blocos de largura desde a 0.60.0), ergue-o sobre a cabeça e o arremessa em arco.
  - 700 e uma explosão no impacto.
  - A rocha se parte em 6 a 10 fragmentos em chamas que quicam duas vezes e acendem fogo (150 cada).
- **Supernova** (só abaixo de 25%, no máximo uma vez por minuto):
  - Ele para no ar brilhando e conta 8 segundos, com a contagem na barra de chefe.
  - **650 de dano** nesse tempo interrompem a contagem e deixam o **núcleo exposto** por 4 s: de joelhos, sem agir e levando o dobro do dano.
  - Se não for interrompida, a explosão causa 3000 a até 48 blocos. Só se salva quem tiver **obsidiana** (ou um bloco
    tão resistente quanto ela) entre si e ele.

### Invocação, drops e o resto

- **Invocação:** desde a 0.60.0, jogue **gelo azul num lago de lava do Nether** (veja a
  [Afronta ao Fogo](#pyrotitan-habilidades-novas-e-a-afronta-ao-fogo--versão-0600)). Antes, eram 30 segundos mergulhado em lava.
- **Drops:** Orbe Caótico, 8–16 blocos de magma, 6–12 varas de blaze e 1–3 sucatas de netherite.
- **Orbe Caótico:** troféu, um orbe vermelho como uma pérola (ainda sem função; até a 0.23.0 era o Coração Pyro).
- **Também ganhou:**
  - ovo gerador próprio;
  - conquista "Apagando o Sol";
  - página no Banco de Dados (agora 52 espécimes);
  - página e rabisco no Bestiário Torto;
  - barra de chefe própria;
  - morte no estilo dos chefes;
  - todos os danos e passivas configuráveis por mundo.
- **Correção junto:** os jatos de fogo do Fire Lurker saíam espelhados (o da cabeça esquerda saía pela direita e
  vice-versa). Agora cada um sai da própria cabeça.

## Monster Update VII (Ice, Wind and Fire) — versão 0.21.0

### Ajustes — versão 0.21.2

- **Fire Lurker e Ice Lurker:** o sopro de fogo e de gelo agora sai da boca, na parte de baixo do focinho, onde as
  mandíbulas se abrem, e não mais da testa. No Fire Lurker, cada jato sai do centro do focinho da sua cabeça.
- **Dentes dos Lurkers:** os dentes eram planos sem espessura, e as duas faces ficavam no mesmo lugar, disputando o
  desenho e piscando. Agora eles têm uma espessura mínima (0,04 px), o que separa as faces sem mexer na textura.
- **Mogger:** as abas da cabeça foram afastadas 2 px para fora e se articulam na borda da cabeça. Ao bater, elas se
  movem ao lado da cabeça, sem atravessá-la.

### Correção — versão 0.21.1

- **O jogo caía quando um Berinkong avistava alguém.** O rugido avisava o cliente com o código de evento 63, que o
  Minecraft intercepta antes de a entidade recebê-lo e trata como o som do Farejador (Sniffer). O cliente tentava
  tratar o Berinkong como um Farejador e travava (`ClassCastException`, e o jogador era desconectado com "Network
  Protocol Error"). O rugido agora usa outro código. Nenhum outro mob do mod usa os códigos que o Minecraft
  intercepta (21, 35 e 63).

Seis criaturas novas, feitas com os modelos do Blockbench enviados pelo autor (`Recursos/monster7/modelos`). As
texturas foram melhoradas a partir das originais, face por face, **sem ruído** e sem mover nenhuma UV, com o mesmo
sombreamento do Monster Update IV e um detalhe regular para cada uma:
- veios de brasa no Fire Lurker e cristais de gelo no Ice Lurker;
- escamas no Boongalong, listras no Megaloraptor, pelo no Berinkong e flocos no Mogger.

O script é `Recursos/monster7/melhorar_texturas.py`, e as originais ficam em `Recursos/monster7/originais`. Os olhos
do Fire Lurker, do Ice Lurker e do Berinkong brilham no escuro. Os modelos Java saem de
`Recursos/monster7/gerar_modelos.py`, com animações próprias para cada ação. Todos sobem degraus de um bloco.

| Mob | Vida | Dano | Velocidade | Onde nasce | Tamanho |
| --- | --- | --- | --- | --- | --- |
| Berinkong | 130 | 15 | 0,33 | Selvas e planícies, à noite (1 a 2) | o **dobro** do modelo (5,4 blocos, como o Killer Kazuo) |
| Boongalong | 60 | 10 (fogo: 3 a cada 2 ticks) | 0,27 | Florestas carmesim e desertos do Nether, **em duplas ou trios** | 1,5 vez o modelo |
| Fire Lurker | 120 | 16 (fogo: 5 a cada 2 ticks por cabeça) | 0,42 | Florestas carmesim e desertos do Nether | o do modelo (como o Grim Lurker) |
| Ice Lurker | 110 | 15 (sopro: 3 a cada 2 ticks) | 0,43 | Biomas congelados, à noite, em bandos de 2 a 8 | o do modelo |
| Megaloraptor | 50 | 9 (dash: 25 em área) | 0,47 | Planícies e pradarias, à noite (1 a 2) | o do modelo |
| Mogger | 8 | 4 (bola de neve: 3; gelo: 8) | 0,3 | Biomas congelados, à noite, e nas suas tocas | o do modelo |

Todos são hostis: caçam animais, aldeões e jogadores, e se ajudam em bando quando um é atacado.

- **Berinkong:** a versão bípede e roxa do Killer Kazuo (refeito na 0.69.0: agora anda sobre os punhos).
  - Caça de forma agressiva e caótica: dá desvios bruscos para os lados e salta em cima de presas a 5–12 blocos.
  - Ao avistar uma presa, ruge batendo no peito.
  - Cada golpe dos braços **atordoa** a vítima: fica paralisada por 1,5 s (a paralisia do mod).
  - Quedas pequenas não o ferem. Derruba couro, bananas e carne crua.
- **Boongalong** (refeito na 0.90.0; veja a seção dele para o modelo e o combate atuais): uma salamandra rosa com barbatana nas costas, que nunca nasce sozinha.
  - Morde e, às vezes, **cospe um jato de fogo** por 1,5 s: 3 de dano a cada 2 ticks, ignorando a imunidade de dano.
    Põe fogo na vítima e no chão onde as chamas caem.
  - O fogo nunca acerta outro Boongalong. É imune a fogo.
  - **Nada na lava** mais rápido do que anda.
  - Derruba cargas de fogo e **Escamas Rosas de Boongalong**.
- **Fire Lurker:** um Lurker de duas cabeças.
  - Escala paredes como o Grim Lurker, e a mordida põe fogo.
  - **Cada cabeça cospe fogo por conta própria**: uma, a outra ou as duas ao mesmo tempo, por 2 s. São 5 de dano a cada
    2 ticks por cabeça, ignorando a imunidade de dano.
  - Nunca acerta outro Fire Lurker. Imune a fogo e veneno, sem dano de queda e **nada na lava** mais rápido do que
    anda.
  - Derruba couro, pó de blaze e carne assada.
- **Ice Lurker** (refeito na 0.94.0: veja [Ice Lurker refeito](#ice-lurker-refeito--versão-0940)): escala paredes e anda em bandos.
  - A mordida congela.
  - **Sopro congelante** por 2 s: 3 de dano de congelamento a cada 2 ticks, ignorando a imunidade de dano, com
    lentidão II e a vítima congelando (tela azul e dano de frio enquanto dura). Nunca acerta outro Ice Lurker.
  - Imune a veneno, lentidão e congelamento. Derruba gelo, bolas de neve e **Escamas Congeladas** (a carne podre saiu na 0.94.0).
- **Megaloraptor** (refeito na 0.86.0; veja a seção dela para o modelo e o combate atuais): um raptor verde e esguio.
  - A 6–14 blocos da presa, agacha brilhando em verde por meio segundo e faz um **dash de energia**.
  - O dash explode ao bater numa parede, no chão ou na presa: **25 de dano** a tudo num raio de 3,5 blocos, nunca
    nele mesmo.
  - Imune a dano de queda. Derruba carne crua, ossos e, às vezes, **meganium**.
- **Mogger** (refeito na 0.73.0; veja a seção dela para o modelo, o comportamento, a toca e os drops atuais): um diabinho azul-gelo que **voa** batendo as duas abas da cabeça.
  - Atira **bolas de neve** (3 de dano e congela) e, uma vez em cinco, um **bloco de gelo** maior que ele (8 de dano,
    congela mais), que gira no ar e se estilhaça.
  - Frágil (8 de vida), imune a congelamento e lentidão, sem dano de queda. Derruba gelo e bolas de neve.
  - **Tocas de Mogger:** domos de neve com piso de gelo compactado, uma entrada e um bloco de gelo azul no fundo.
    Aparecem nos biomas congelados (uma por região de 12 × 12 chunks onde o bioma permitir, desde a 0.32.0; `/ucdm locate mogger_den` acha a mais próxima) com 2 ou 3 Moggers dentro. Fora delas, os
    Moggers nascem à noite em qualquer bioma congelado; não há como favorecer os iglus, então eles não têm spawn extra.

**Biomas:**
- **Congelados:** planícies nevadas, picos de gelo, taiga nevada, encostas nevadas, picos congelados e irregulares,
  bosque nevado, praia nevada e rio congelado.
- **Selvas:** selva, selva esparsa e selva de bambu.

**Sons:** todos do Minecraft (assets da Mojang), com tom ajustado:
- Berinkong: urso-polar e ravager;
- Boongalong: axolote, blaze e evocador (trocados na 0.90.0);
- Lurkers: o rosnado do Grim Lurker, aranha, blaze e neve em pó;
- Megaloraptor: hoglin, papagaio e farol;
- Mogger: golem de neve.

**Guia de Campo:** 32 criaturas. **Banco de Dados:** 51 espécimes.

## Monster Update VI (Heavy Impact) — versão 0.20.0

### Ajustes — versão 0.20.1

- **Maça de Anker toda verde:** não sobrou nada do azul e do cinza da maça comum. A cabeça tem os tons de pedra da
  clava e o cabo um verde-oliva mais escuro.
- **Gancho de Escalada como arma:** virou um lançador em 3D:
  - corpo e cano de ferro escuro, com uma mira em cima;
  - empunhadura inclinada e coronha de couro com costura, guarda-mato;
  - um tambor de corda embaixo do cano;
  - o gancho de chifre de Stonestake encaixado na boca do cano.
  - Enquanto o gancho está lançado, a boca do cano fica vazia e a corda sai dela. O gancho em voo é a lasca de chifre.
  - Em primeira pessoa ele aponta para a frente, e na mão do personagem fica na horizontal, apontando para onde o
    jogador olha. Conferido num cliente de teste.
  - O modelo e as texturas saem de `Recursos/monster6/gerar_gancho.py`.

Duas criaturas pesadas, dois itens feitos com o que elas deixam e uma correção do Pipimentox.

| Mob | Vida | Dano | Armadura | Velocidade | Onde nasce | Tamanho |
| --- | --- | --- | --- | --- | --- | --- |
| Anker | 140 | 21 (clava: 30) | 30 | 0,3 | Planícies e pradarias, de dia, em bandos de 2 a 4 com filhotes | 2,5 vezes o modelo: 10% menor que o Bananossauro |
| Stonestake | 110 | 20 (até 40 com o chifre) | 12 | 0,37 | Savanas, de dia, sozinho ou em dupla, às vezes com filhotes | 2,2 vezes o modelo (uns 6 blocos de comprimento) |

Os dois sobem degraus de um bloco, são **imunes a projéteis** (flechas, tridentes e afins ricocheteiam), pastam
(comem a grama do chão) e procriam com **fardos de feno**. Nenhum pode ser domesticado.

### Anker

Um anquilossauro gigante de couraça verde-oliva, com fileiras de espinhos claros, chifres, olhos verdes que brilham e uma
clava pesada na ponta da cauda (modelo do autor, refeito na 0.45.0). **Neutro.**

- Ataca **jogadores e monstros** que chegam a menos de 5 blocos dele (contados da borda do corpo). Animais e aldeões
  ficam em paz.
- **Tolerância:** quem dá um fardo de feno a um Anker passa a ser tolerado por ele (ele lembra, mesmo depois de
  salvar o mundo). Se estava atacando essa pessoa, para.
- **Bando:** quando um Anker é ferido, o bando inteiro (até 16 blocos) parte para cima do agressor.
- **Clava:** **30 de dano** a tudo que ela encosta, até 8,5 blocos, arremessando para longe. Nunca acerta outro Anker.
  Varre o lado do alvo, desaba no chão atrás dele ou, com dois ou mais por perto, gira a volta inteira. Recarga de
  3,5 s.
- **Cabeçada:** o dano base (21) e um empurrão forte para trás. **Patada:** 21, em quem está colado nele.
- **Drops:** carne crua (2 a 5), ossos (1 a 3) e, com 35% de chance (mais com Saque), um **Fragmento de Clava de
  Anker**.
- **Tamanho:** 2,5 vezes o modelo: uns 13 blocos de comprimento, perto de 10% menor que o Bananossauro. A caixa do
  corpo tem 3,98 × 4,6 blocos; a cabeça, a cauda e a clava têm caixas próprias.

### Stonestake

Um rinoceronte de pedra viva, cinzento como pedra comum (sem o antigo padrão de placas desde a 0.32.1), com um longo chifre no focinho e outro pequeno acima. **Agressivo.**

- Não tolera nada além da própria espécie: ataca jogadores, monstros, animais e aldeões num raio de 16 blocos. Nunca
  ataca chefes nem quem está no criativo.
- **Árvores:** quando não tem com quem brigar, de vez em quando investe contra uma árvore próxima.
- **Investida:** como a do Morangoceratops, para um instante raspando o chão e corre em linha reta. O chifre:
  - **quebra tudo no caminho** até a dureza da ardósia: folhas, terra, madeira, pedra, ardósia, minérios. Obsidiana,
    blocos mais duros e indestrutíveis resistem, e ele para neles. Respeita a regra `mobGriefing`;
  - **derruba árvores:** o tronco acima do ponto atingido cai junto;
  - acerta cada vítima uma vez por investida, com o dano do chifre, e a **arremessa** para longe com uma força
    absurda.
- **Chifrada:** de perto, o mesmo dano e o mesmo arremesso, na direção para onde a vítima estiver.
- **Chifre crescente:** ao ser ferido, para por 1,5 s com a cabeça erguida e o chifre **cresce um tamanho**:
  - 2x: dano 1,5x, investidas mais largas e altas, arremesso mais forte;
  - 3x: dano 2x.
  - Grande, o chifre fica **branco e brilhante**. Depois de 1 minuto sem alvo ele volta ao tamanho normal.
- **Drops:** pedregulho (2 a 6), ossos (1 a 3) e, com 35% de chance (mais com Saque), uma **Lasca de Chifre de
  Stonestake**.

### Itens

- **Maça de Anker:** uma maça (mace) com **8 Fragmentos de Clava de Anker** em volta, na bancada (receita sem forma).
  - A maça usada vira a Maça de Anker sem perder encantamentos, nome nem desgaste.
  - **11 de dano** (a maça comum tem 6) e **1000 de durabilidade** (o dobro).
  - Mantém o golpe de queda da maça e aceita os mesmos encantamentos.
- **Gancho de Escalada:** 3 Lascas de Chifre de Stonestake em V com um laço (corda) embaixo.
  - **Clique direito** lança o gancho, que crava no primeiro bloco a até uns 40 blocos.
  - Preso, a corda **segura você e você balança**. **Segurar pular** recolhe a corda (sobe).
  - **Agachar** (ou clicar de novo) solta.
  - Sem dano de queda enquanto pendurado. 128 usos.

### Correções e ajustes

- **Pipimentox arremessando jogadores:** os jogadores eram agarrados e soltos sem o arremesso. Quem decide como um
  jogador se move é o jogo do próprio jogador, e o impulso do arremesso chegava antes do teleporte que o tira das mãos
  do Pipimentox; o teleporte zerava a velocidade. Agora o impulso é enviado na hora, depois do teleporte. Conferido num
  cliente de teste: o jogador voa uns 20 blocos. O empurrão do Morangoceratops ao soltar a vítima ganhou a mesma
  correção.
- **Modelos novos (o do Anker foi trocado de novo na 0.45.0):** o Anker foi refeito do zero a partir do modelo antigo e da imagem de referência. O modelo
  antigo continua em `Recursos/monster6/modelos/anker_antigo.bbmodel`; nele a cauda ia reto para cima. O Stonestake
  foi criado a partir da imagem de referência.
  - Os dois saem de `Recursos/monster6/gerar_modelos.py` como `.bbmodel` editáveis no Blockbench
    (`Recursos/monster6/modelos`).
  - As texturas são pintadas sem ruído, em padrões regulares: placas de couraça, espinhos e dobras de pele. Desde a
    0.32.1, os flancos, o pescoço, a cabeça e a parte de baixo da cauda do Anker são de pele lisa e mais clara (a
    couraça fica só no dorso), e o Stonestake usa a textura da pedra do Minecraft (asset da Mojang), sem quadriculado.
  - O chifre do Stonestake é um osso próprio, que o modelo escala a partir da base quando cresce.
  - Cada ação tem animação: passo, pastar, varrida da clava, cabeçada, raspar o chão, galope da investida, chifre
    crescendo, orelhas e cauda.
- **Texturas dos itens** (`Recursos/monster6/gerar_itens.py`): a Maça de Anker é a maça do Minecraft (textura da Mojang)
  com a cabeça recolorida de pedra verde-oliva. O fragmento, a lasca e o gancho são desenhados do zero.
- **Sons:** todos do Minecraft (assets da Mojang), com tom ajustado: hoglin, tartaruga e ravager para o Anker; ravager
  e pedra para o Stonestake.
- **Guia de Campo:** 26 criaturas. **Banco de Dados:** 45 espécimes.

## Sauron Update — versão 0.19.0

### Ajustes — versão 0.19.1

- **Janelas do Laboratório Maximus:** as barras de ferro saíam finas, soltas dos blocos ao lado. A geração do mundo
  coloca os blocos sem avisar os vizinhos, então as barras não se conectavam sozinhas. Agora já nascem ligadas à parede
  dos dois lados.
- As janelas que caíam nas quinas (nos cantos das paredes externas e da câmara) foram tiradas. As janelas entre o
  corredor e as salas ficaram no meio de cada trecho de parede.

Made In Sauron não nasce mais de um ovo: ele **dorme congelado** numa estrutura nova, o **Laboratório Maximus**.

### Laboratório Maximus

Um laboratório velho na superfície, um pouco menor que o Vortex Labs do Nexus (uns 35 × 25 blocos), feito de
**tijolos** sobre uma base de **tijolos de pedra**, com janelas de **barras de ferro** e iluminado por **lâmpadas de
redstone** acesas (cada uma ligada a um bloco de redstone escondido no telhado ou sob o piso).

- A entrada fica a oeste. Um corredor leva a **4 salas**, cada uma com um **baú de loot** (`ucdm:chests/maximus_lab`:
  ferro, redstone, ouro, lápis, pó de blaze, creme de magma, gelo compactado, às vezes diamante, sucata de netherita,
  livro encantado ou maçã dourada):
  - um almoxarifado cheio de barris;
  - um laboratório químico, com bancada, suportes de poções e caldeirão;
  - uma oficina, com mesa de ferraria, bigorna e alto-forno;
  - um escritório, com estantes e uma escrivaninha.
- No fim do corredor fica a sala maior, a **câmara criogênica**, com pé-direito de 14 blocos:
  - uma **grande mesa** com o **Computador do Laboratório Maximus**, uma lanterna, um suporte de poções, uma vela e um
    vaso com arbusto seco, e um banquinho;
  - **caixas, lixo e bugigangas** por toda parte: barris empilhados, composteiras, uma bigorna danificada, um
    caldeirão, alçapões de ferro, andaime, estantes, correntes penduradas e teias nos cantos;
  - perto da parede, uma **jaula de Vidro Criogênico** sobre uma base de ferro, **congelada por dentro** (piso de gelo
    compactado, neve e flocos caindo). Dentro dela, **Made In Sauron, inerte**: não se mexe, não faz som, não mostra a
    barra de chefe e nada o fere. A vela em chamas fica apagada e uma camada de gelo cobre o corpo.
  - A jaula tem 6 × 19 × 10 blocos por dentro (4 de largura antes da 0.46.0) e ele fica de comprido, porque o modelo tem
    uns 16 blocos do focinho à cauda (14 antes da 0.61.0).
- **Libertação:**
  - **um clique no computador** liberta o Sauron;
  - **quebrar qualquer vidro da jaula** (à mão, com explosão, como for) também.
  - Nos dois casos a jaula inteira se estilhaça, com gelo, fogo e o rugido dele, e aparece um título para quem está
    perto. O Sauron mira em quem o acordou (se não estiver no criativo). Depois disso o computador só diz que a câmara
    está vazia.
- Os laboratórios ficam espalhados como estruturas do Minecraft: um candidato a cada 80 × 80 chunks, no mínimo 480
  blocos um do outro, em terra seca e plana acima do nível do mar (nunca em oceano, rio ou praia). Para achar o mais
  próximo, use `/ucdm locate maximus_lab` (operador).
- O **Computador do Laboratório Maximus** e o **Vidro Criogênico** estão na aba de chefes, no lugar do ovo. As
  texturas saem de `Recursos/maximus/gerar_texturas.py`:
  - o computador é a estação do Vortex Labs repintada de cinza com tela âmbar;
  - o vidro é o vidro do Minecraft (textura da Mojang) tingido de azul-gelo e congelado nos cantos;
  - a camada de gelo sobre o Sauron é desenhada do zero.

### O ovo foi removido

O **Ovo de Made In Sauron** (o bloco que chocava em 20 segundos) e a receita dele não existem mais. Ovos já colocados
num mundo antigo somem ao carregar. O **ovo gerador** (spawn egg) continua disponível para o modo criativo. A página
do Bestiário Torto foi reescrita (**"O Experimento Congelado"**), e a origem no Banco de Dados agora fala do
laboratório. Os arquivos `MadeInSauronEgg.json` e `mis_egg.png` continuam em `Recursos`, mas não entram mais no mod.

## Monster Update V (Vegetoscos) — versão 0.18.0

### Ajustes — versão 0.18.2

- **Morangoceratops mais resistente e menor:** a vida subiu de 80 para **120**, e ele ficou **20% menor**: agora é
  desenhado com **2,992 vezes** o tamanho do modelo (antes 3,74), uns 4,9 blocos de altura e 9,5 de comprimento, com
  caixa de colisão de 2,69 × 4,84 blocos (64% da do Bananossauro). O ponto dos chifres onde a vítima fica empalada
  acompanha o novo tamanho.

### Ajustes — versão 0.18.1

- **Pipimentox com braço mais longo:** o alcance dos golpes (e do agarrão) aumentou **1 bloco** para cada lado.
- **Empalamento nos chifres:** a vítima ficava no ar, em cima das costas do Morangoceratops. A posição dela só era
  calculada no servidor; no jogo do jogador, o Morangoceratops não sabia quem estava empalado e a desenhava no lugar
  padrão de quem monta. Agora os dois lados usam a mesma conta: a vítima fica **atravessada nos chifres**, com o meio do
  corpo na linha deles (a 70% do caminho entre a base e as pontas), e acompanha a cabeça, que a segura erguida e dá
  trancos. A cabeça não balança mais para os lados, para a vítima não sair dos chifres. O Pipimentox tinha o mesmo
  problema ao segurar alguém acima da cabeça, corrigido do mesmo jeito.

Três criaturas novas, os **Vegetoscos**, feitas com os modelos do Blockbench enviados pelo autor
(`Recursos/monster5/modelos`). As texturas foram melhoradas a partir das originais, face por face, **sem ruído** e sem
mover nenhuma UV, com o mesmo sombreamento do Monster Update IV e um detalhe regular para cada uma:
- as **sementes do morango** na pele do Morangoceratops, em quincôncio e com uma sombrinha embaixo de cada uma;
- os sulcos da cenoura e as nervuras das folhas do Snakarrot;
- o brilho da casca e a costura da calça do Pipimentox.

O script é `Recursos/monster5/melhorar_texturas.py`, e as originais ficam em `Recursos/monster5/originais`. Os olhos
amarelos do Snakarrot e os olhos e a boca do Pipimentox brilham no escuro, como brasa. Cada ação tem animação própria.

| Mob | Vida | Dano | Velocidade | Onde nasce | Tamanho |
| --- | --- | --- | --- | --- | --- |
| Snakarrot (refeito na 0.76.0) | 60 | 11 | 0,4 | Planícies, savanas e pradarias, à noite | uns 6 blocos de altura, com a juba aberta |
| Pipimentox | 90 | 16 | 0,37 | Savanas, desertos e planícies, à noite | o **dobro** do modelo (uns 6,8 blocos de altura) |
| Morangoceratops | 120 (80 na 0.18.0) | 18 | 0,3 | Savanas, planícies e taigas de pinheiros gigantes, de dia | **2,992 vezes** o modelo (3,74 na 0.18.0, quando era exatamente 20% menor que o Bananossauro) |

Os três sobem degraus de um bloco.

- **Snakarrot**: uma cenoura que virou serpente, erguida como uma naja. **Hostil**: caça animais, aldeões e jogadores.
  - O bote (11 de dano) envenena **metade das vezes** (Veneno II por 7 s).
  - É **imune a veneno**. Derruba **cenouras** (2 a 5) e, desde a 0.76.0, **Rama de Snakarrot** (1 a 2).
  - Refeito na 0.76.0 (veja a seção dela).
- **Pipimentox**: uma pimenta gigante de camisa branca e calça azul. **Hostil**: caça animais, aldeões e jogadores.
  - Todo golpe (16 de dano) põe **fogo na vítima por 7 s**. É **imune a fogo**.
  - **Arremesso**: às vezes, no lugar do golpe, agarra uma vítima **menor que ele** com as duas mãos e a ergue acima da
    cabeça (ela não consegue descer). Depois de pouco mais de 1 s, arremessa:
    - **para cima**: o dano vem da queda;
    - **para longe**: a vítima quebra os blocos macios no caminho (dureza até 3, como terra, madeira e pedra; obsidiana
      e outros duros não) e leva **14 de dano** no impacto, ao bater numa parede ou no chão.
  - Recarga de 10 s entre arremessos. Não agarra chefes, quem está montado nem jogadores no criativo. Respeita a regra
    `mobGriefing` para quebrar blocos.
  - Solta fumaça e, às vezes, uma chama pela ponta da cabeça. Derruba **pimentas** (1 a 3).
- **Morangoceratops**: um tricerátops gigante de morango. **Neutro**: pasta em paz, mas ataca quem chegar a **menos de
  5 blocos** dele (contados da borda do corpo) ou o ferir, e desiste se o alvo se afastar 24 blocos. Filhotes não atacam.
  - **Investida**: raspa o chão com a cabeça baixa por pouco mais de 1 s e corre em linha reta com os chifres baixos.
    Se acertar, causa **25 de dano** e deixa a vítima **empalada nos chifres** por 4 s, sem conseguir sair, perdendo
    **3 de vida por segundo**, até ser jogada para o lado. Uma parede no caminho o para na hora. Recarga de 8 s.
  - De perto, dá chifradas de 18 de dano.
  - **Fardos de feno** fazem dois deles procriarem (e eles seguem quem segura um). Derruba **morangos** (3 a 6).

### Itens novos

- **Pimenta** (3 de fome) e **Morango** (2 de fome, come rápido): comidas, desenhadas pixel a pixel. Estão nas tags
  comuns de comida (`c:foods`, `c:foods/vegetable`, `c:foods/fruit`, `c:foods/berry`).

### Ajustes

- **Bananossauro 40% maior:** agora é desenhado com **2,8 vezes** o tamanho do modelo (antes o dobro): uns 8 blocos de
  altura e 15 de comprimento, com caixa de colisão de 4,2 × 7,56 blocos. A varrida de cauda cresce junto.
- **Tamanhos:** o Snakarrot e o Pipimentox são o dobro do modelo. O Morangoceratops é exatamente 20% menor que o
  Bananossauro: o comprimento e a caixa de colisão (3,36 × 6,05 blocos) são 80% dos dele.

### Extras

- **Guia de Campo**: agora tem 24 criaturas, cada nova com sua conquista. **Banco de Dados**: as 3 fichas novas (43
  espécimes no total), com comentários do Nexus.
- Os modelos Java são gerados por `Recursos/monster5/gerar_modelos.py`. Para nada se soltar nas animações:
  - a cauda do Morangoceratops virou um osso próprio, com ponta articulada;
  - o Snakarrot virou uma coluna articulada (tronco, pescoço e cabeça) com a ponta da cauda solta;
  - o tronco do Pipimentox dobra no quadril e carrega a cabeça e os braços.
- **Sons**: todos são sons do Minecraft (assets da Mojang), com tom ajustado:
  - Snakarrot: o chiado do gato, terra enraizada e plantação;
  - Pipimentox: blaze, ravager, carga de vento e explosão;
  - Morangoceratops: ravager e tridente.
- A textura dos ovos geradores segue o formato dos outros ovos do mod; a pimenta e o morango são desenhados do zero.

## Invocações — versão 0.17.0

### Ajustes — versão 0.17.4

- **O arco-íris estava enterrado:** a causa real era a altura do chão. O cliente media o chão no pé do arco num
  mapa de alturas que os chunks do cliente não têm, recebia o fundo do mundo (y −64) e desenhava o arco inteiro
  (110 blocos de altura) debaixo do terreno; por isso ele só aparecia no instante do F3 + A, quando o terreno some.
  Agora o arco usa a altura medida pelo servidor. Conferido num cliente de teste com o Sodium 0.8.12: o arco aparece
  inteiro no céu.

### Ajustes — versão 0.17.3

- **Arco-íris visível com o Sodium:** o Sodium só desenha as entidades que estão em trechos do mundo (seções de
  16×16×16) que ele considera visíveis. A entidade do arco ficava no meio do caminho até o pé do arco-íris,
  normalmente atrás de um morro ou dentro do chão, e era descartada; só aparecia por um instante quando o F3 + A
  recarregava os chunks. Agora, no cliente, ela acompanha o jogador (fica sempre na seção da câmera), e o arco é
  desenhado a partir da posição absoluta do pé, que passou a ser sincronizada como bloco.

### Ajustes — versão 0.17.2

- **O arco-íris agora é uma entidade:** a correção da 0.17.1 não bastou (o aviso aparecia, o arco não). O arco
  deixou de ser desenhado por um evento de renderização à parte e virou uma entidade invisível (`ucdm:rainbow`),
  parada a meio caminho entre o jogador e o pé do arco-íris, que o cliente desenha junto com as outras entidades.
  Esse caminho funciona com o Sodium e não depende mais de um pacote de rede próprio (o pacote `ucdm:rainbow` foi
  removido). A entidade some sozinha quando o arco-íris é alcançado ou expira, e é salva com o mundo.
- **Dryoskel — selva caçada:** agora basta matar **20 monstros numa selva**, a qualquer hora e sem precisar
  envenená-los. A contagem antiga continua valendo. A opção virou `dryoskel.summoning.jungle_kills` (padrão 20);
  quem tinha mudado `poisoned_kills` precisa ajustar de novo.

### Ajustes — versão 0.17.1

- **O arco-íris de Monochromatic agora aparece:** o desenho do arco era montado, mas nunca era enviado para a tela
  durante o desenho do mundo; ficava para depois, junto da interface, e sumia. Agora é desenhado na hora. O arco
  também ficou um pouco mais largo (faixas de 3 blocos) e mais opaco, para ser visto de longe. Os efeitos do
  Electronite (arcos, ondas e campo de força), que tinham a mesma falha latente, receberam a mesma correção.

Três chefes que só vinham pelo ovo agora têm uma invocação própria no modo sobrevivência. **Lord Golem**
continua só pelo ovo e pelos comandos, por enquanto; o **King Lurker** ganhou a dele na versão 0.66.0.

- **Dryoskel — a selva caçada:** mate **20 monstros numa selva** (qualquer bioma de selva, a qualquer hora;
  chefes não contam; até a 0.17.1 precisavam estar envenenados e ser de noite). Na vigésima morte, Dryoskel rasga a terra a 6–11 blocos de você, com terra, raízes,
  folhas e uma nuvem de veneno, e vem direto para cima de quem roubou as presas dele. A contagem é por jogador e
  recomeça depois da invocação; se ele já estiver a até 128 blocos, ou não houver espaço, ela espera.
  Configurável em `ucdm-bosses.toml`: `dryoskel.summoning.jungle_kills` (padrão 20). *(Substituído na 0.36.0 pela
  Muda Envenenada; a opção saiu.)*
- **Xal'thurion — o Livro Proibido:** um livro preto-violeta, encantado, com um pentagrama dourado na capa.
  Aparece às vezes em baús de **mansões da floresta** (1 em 5) e de **cidades antigas** (1 em 8). Use-o numa
  **mesa de encantamento**: o livro se perde, as páginas voam, você fica sob **Escuridão** e um humano comum surge sorrindo
  a 8–14 blocos da mesa. É ele: Xal'thurion rasga o disfarce em segundos *(encenação da 0.83.0)*. Se ele já anda por perto, as páginas ficam em silêncio e o livro
  não é gasto.
- **Monochromatic — o fim do arco-íris:** quando a chuva para durante o dia há **30%** de chance de um
  **arco-íris** ficar no céu por **10 minutos**, com um pé tocando o chão a 96–160 blocos de um jogador. Todos no
  Overworld veem o arco (sete faixas que surgem e somem devagar) e recebem um aviso. Quem chegar a até 6 blocos de
  onde ele toca o chão gasta o arco-íris e faz surgir um **Pedestal Prismático**: branco, com anéis das sete
  cores, iluminado e **indestrutível**. Tocá-lo explode o pedestal em cores e faz Monochromatic descer num clarão.
  Os arco-íris sobrevivem a um reinício do servidor. Configurável: `monochromatic.summoning.rainbow_chance`
  (padrão 0.3). *(Substituído na 0.57.0 pela Estátua Sem Cor; o arco-íris, o pedestal e a opção saíram.)*

Cada invocação tem títulos, falas no chat, partículas e sons próprios. As entradas do banco de dados do
supercomputador, as páginas do Bestiário Torto e o JEI (informações do livro) explicam como chamar
cada um. As texturas novas saem de `Recursos/invocacoes/gerar_texturas.py`: o Livro Proibido é o livro do Minecraft
(textura da Mojang) recolorido.

## Ore Update V — versão 0.16.0

### Ajustes — versão 0.16.1

- **Califórnio sem contorno branco, mais claro e dourado:** os itens de califórnio perderam o contorno branco. O
  amarelo ficou bem mais claro (quase creme), e **todas** as peças ganharam um **brilho dourado**:
  - os dois tons mais claros viram ouro;
  - as bordas de cima e da esquerda, de onde vem a luz, pegam uma borda dourada;
  - uma faixa de ouro atravessa o metal na diagonal.

  Vale para ferramentas, armaduras, o lingote, o bloco e a armadura vestida (no bloco e na armadura vestida, o brilho
  vem suave do canto). Os cabos continuam dourados. O brilho fica na própria textura: não é o brilho animado de
  encantamento.

### Fragmento de Raio

Os **Speedons** agora derrubam **Fragmentos de Raio** (no lugar da redstone). O triturador transforma cada fragmento em
**2 Pós de Raio**, e o pó vira **Lingote de Raio** na fornalha ou no alto-forno.

### Urânio

Um minério **verde-limão fluorescente**, que **brilha no escuro**, de **y 36 a y -55**, na pedra e na ardósia (há as
duas versões), um pouco **mais raro que o ferro**. Sai com picareta de **pedra ou melhor** e dá urânio bruto (Fortuna e
Toque Suave funcionam), que vira lingote na fornalha; o triturador também o transforma em pó, e 9 lingotes viram um
bloco (que também brilha). **Não tem ferramentas, armas nem armadura**: serve de combustível e para fazer califórnio.

### Gerador Nuclear

Gera **400 FE/t** (até a 0.36.0, tanto quanto o Gerador de Fusão) enquanto queima **combustível atômico** no seu
espaço de combustível (a barra dele fica verde):

| Combustível | Dura |
| --- | --- |
| Lingote de califórnio | 40 min |
| Lingote de plutônio (de outros mods) | 20 min |
| Lingote de polônio (de outros mods) | 15 min |
| Lingote de urânio (deste ou de outros mods) | 10 min |
| Lingote de tório (de outros mods) | 10 min |
| Lingote de raio | 5 min |

Os metais de outros mods entram pelas tags comuns (`c:ingots/plutonium`, `c:ingots/polonium`, `c:ingots/thorium`,
`c:ingots/uranium`), então qualquer mod que use essas tags funciona. Receita: blocos de ferro, um bloco de urânio,
lingotes de raio, um Gerador a Combustão e um bloco de redstone (`IUI` / `LCL` / `IRI`).

### Califórnio

Fabricado no **Combinador Nuclear**, uma máquina que só serve para isso.
- **Ingredientes:** um lingote de **tungstênio**, um **lingote de raio**, um **pó de glowstone** e um lingote de
  **urânio**, que viram um lingote de califórnio.
- **Gasto:** 400 FE/t por 15 s.
- **A máquina:** funciona como o Compressor de Tungstênio, com quatro entradas, uma para cada ingrediente, e silhuetas
  quando estão vazias. Funcionando, a janela brilha amarela e solta luzes e faíscas.
- **Receita da máquina:** tungstênio, raio, blocos de urânio, um Compressor de Tungstênio, glowstone e um sinalizador
  (`TLT` / `UPU` / `GBG`).

Os **itens de califórnio** são feitos **por cima dos de tungstênio** na mesa de trabalho (a peça de tungstênio mais
lingotes de califórnio na mesma quantidade que a própria peça leva), **mantendo os encantamentos**, o nome, o
acabamento e o desgaste:

> As armas, ferramentas e arcos voltaram a estes números na 0.102.0. As armaduras seguem a tabela da versão 0.103.0.

| | Califórnio |
| --- | --- |
| Ferramentas | 35000 usos, eficiência 250 |
| Espada / pá / picareta / machado / enxada | 50 / 48,5 / 48 / 52 / 1 |
| Capacete / peitoral / calças / botas | 25 / 55 / 50 / 25 de armadura |
| Resistência da armadura | 25 por peça |
| Resistência a repulsão | 0,4 por peça |

O califórnio minera tudo e não queima. 9 lingotes viram um bloco, que brilha.

### Texturas

`Recursos/update5/gerar_texturas.py`:
- **Califórnio:** a paleta de metal polido da netherita em **amarelo-claro**, com **contorno branco brilhante** em volta
  do metal e **cabos dourados**.
- **Raio:** azul-elétrico claro. O fragmento parte do fragmento de ametista.
- **Urânio:** verde-limão saturado. Os minérios são os de ferro com veios verde-limão.
- **Gerador Nuclear:** o símbolo de radiação, faixas amarelas e pretas e barras de combustível que brilham verdes.
- **Combinador Nuclear:** câmara selada com o símbolo de radiação no topo e uma janela que brilha amarela.

### JEI

- O **Compressor de Tungstênio** e o **Combinador Nuclear** agora têm **tela de receita** no JEI, como o triturador:
  os quatro ingredientes, a seta e o lingote, com a energia e o tempo. Antes era só um texto.
- Clicar na seta do painel da máquina abre essa tela.
- O Gerador Nuclear e as duas máquinas aparecem na página de energia.
- O urânio, o fragmento de raio e o gerador nuclear têm explicação.

### Compatibilidade com o Other Side removida

A compatibilidade com o mod **Other Side** (da Tech Update II, versão 0.11.0) foi **removida por completo**:
- **O que saiu:**
  - os processadores do UCDM no computador dele;
  - o Nexus no lugar da Saf e o tema roxo;
  - a rede de mensagens compartilhada;
  - o roteador e o rastreador dele no computador UCDM;
  - as falas e os textos dessa compatibilidade.
- **Arquivos removidos:** os mixins, a dependência opcional e o jar usado para compilar contra ele.
- **O que ficou:** o computador UCDM continua igual, com a própria rede de mensagens, o próprio roteador e o próprio
  rastreador. O UCDM roda igual com ou sem o Other Side instalado; os dois só não conversam mais.
- **Seções antigas:** as seções mais abaixo que falam do Other Side valem só para as versões de 0.11.0 a 0.15.0.

### Outras mudanças

- O Compressor de Tungstênio e o Combinador Nuclear agora são a mesma máquina por dentro (`PressBlock` /
  `PressBlockEntity`), cada um com a sua receita.
- A receita "por cima" virou `ucdm:gear_upgrade` e serve para tungstênio e califórnio.
- Os compressores já colocados no mundo continuam funcionando.
- 5 gametests novos (`OreUpdateFiveGameTests`):
  - o raio do fragmento ao lingote, e o drop do Speedon;
  - o urânio: picareta de pedra, brilho, fornalha, sem ferramentas e geração no mundo;
  - os números do califórnio e a receita por cima do tungstênio, mantendo os encantamentos;
  - o Combinador Nuclear fazendo califórnio;
  - o Gerador Nuclear queimando urânio com a saída do Gerador de Fusão.

## Ore & Tech Update — versão 0.15.0

### Cobalto

Um metal do **Nether**, azul-profundo: o minério fica na **netherrack**, de y 32 a y 0, um pouco **menos raro que os
detritos ancestrais** da netherita, e só sai com picareta de **adamantita ou melhor**. Dá cobalto bruto (Fortuna e
Toque Suave funcionam), que vira lingote na fornalha; o triturador também o transforma em pó. Os itens de cobalto têm
**os mesmos números dos de platina** (8000 usos, eficiência 40; dano 20 / 18,5 / 18 / 22 / 1; armadura 9 / 15 / 13 / 9,
resistência 8 e 0,2 de resistência a repulsão por peça; números da época; a armadura atual está na seção da versão 0.103.0), com a vantagem de **não queimarem no fogo nem na lava**. Tudo
é feito na mesa de trabalho com **varas de fibra de carbono**.

### Tungstênio

Não é minerado: é **fabricado** no **Compressor de Tungstênio**, uma prensa que só serve para isso.

- **O compressor** é feito com lingotes de titânio e de cobalto, uma bigorna, pistões, um triturador e um bloco de
  redstone (`TAT` / `PXP` / `CBC`).
  - Tem **quatro entradas**, uma para cada metal: titânio, platina, cobalto e adamantita. Cada entrada só aceita o
    seu metal, e vazia ela mostra a silhueta dele.
  - Com um lingote de cada e energia (**100 FE/t por 10 s**), prensa **um lingote de tungstênio**.
  - Funcionando, a frente brilha em branco-quente, solta vapor e faíscas, e cada lingote sai com uma pancada.
  - Canos e funis põem cada metal no seu lugar e tiram o tungstênio.
- **Os itens de tungstênio** são feitos **por cima dos de titânio** na mesa de trabalho: a peça de titânio mais tantos
  lingotes de tungstênio quantos a própria peça leva (espada 2, pá 1, picareta 3, machado 3, enxada 2, capacete 5,
  peitoral 8, calças 7, botas 4). A peça **mantém os encantamentos**, o nome, o acabamento da armadura e o desgaste.

> As armas, ferramentas e arcos voltaram a estes números na 0.102.0. As armaduras seguem a tabela da versão 0.103.0.

| | Tungstênio |
| --- | --- |
| Ferramentas | 20000 usos, eficiência 180 |
| Espada / pá / picareta / machado / enxada | 40 / 38,5 / 38 / 42 / 1 |
| Capacete / peitoral / calças / botas | 23 / 32 / 29 / 23 de armadura |
| Resistência da armadura | 20 por peça |
| Resistência a repulsão | 0,3 por peça |

O tungstênio minera tudo e não queima. 9 lingotes viram um bloco.

### Texturas

Feitas do mesmo jeito que as da adamantita, da platina e do titânio: a paleta de sete tons de metal polido sobre o
sombreado da netherita, com os cabos pretos (`Recursos/update3/gerar_texturas.py`).
- **Cobalto:** um azul-profundo, mais escuro e mais saturado que o azul-marinho da adamantita.
- **Tungstênio:** cinza-azulado.
- **Minério de cobalto:** o minério de ouro do Nether com os pontos de ouro trocados por cobalto.
- **Compressor:** desenhado pixel a pixel como o triturador. Tem chapas de aço, um pistão hidráulico em cima e uma
  janela para a prensa na frente.

### Ajustes

- **Titânio:** as ferramentas agora têm **12500 usos** e **eficiência 80** (antes 5000 e 25). A armadura, que durava
  menos que a de platina, agora dura mais (multiplicador 75; a de platina é 65).
- **Platina:** deixou de ser imune a fogo e lava. Na 0.14.0 ela era imune por uma escolha minha; agora o cobalto é a
  versão da platina que não queima, como pedido.
- 4 gametests novos (`OreTechUpdateGameTests`):
  - os números do cobalto e do tungstênio, e o ajuste do titânio;
  - quem minera o cobalto;
  - o compressor: cada entrada só aceita o seu metal, sem energia ou com um metal faltando ele não faz nada, e com os
    quatro ele faz um lingote;
  - a receita do tungstênio sobre o titânio, mantendo os encantamentos e o nome.

## Ore Update II — versão 0.14.0

### Ajustes — versão 0.14.2

- **Texturas em paleta de metal polido:** o brilho da 0.14.1 foi trocado pelo estilo das texturas de referência enviadas
  pelo autor. O sombreado da netherita continua (a forma e o lugar de cada pixel na luz), mas as cores não são mais um
  tingimento:
  - o brilho de cada textura é esticado até a faixa toda e encaixado numa **paleta de sete tons**, como pixel art:
    contorno bem escuro, sombras fundas e saturadas, médios vivos, claros fortes e um **reflexo quase branco**;
  - o tom puxa um pouco para outra cor nas luzes, como metal iluminado;
  - os degraus de saturação e brilho foram medidos da paleta roxa das referências e aplicados no **azul-marinho** da
    adamantita, no **verde-água** da platina e no **rosa-choque** do titânio.

  Vale para ferramentas, armaduras (os itens e a armadura vestida), lingotes, brutos e blocos. Os cabos continuam pretos.
  O efeito fica em `Recursos/brilho_metal.py`.

### Ajustes — versão 0.14.1

- **Texturas com brilho de metal polido:** os itens de **adamantita, platina e titânio** (ferramentas, armaduras,
  lingotes, brutos) e os blocos deixaram de parecer "netherita pintada por cima". Sobre a recoloração, cada um ganhou:
  - mais contraste, com escuros mais fundos e claros mais vivos;
  - **luz nas bordas** de cima e da esquerda, de onde vem a luz dos itens no jogo;
  - sombra nas bordas de baixo e da direita, para dar espessura;
  - um **reflexo diagonal** atravessando o metal;
  - um **ponto de brilho** na parte de cima.

  A luz tem a cor de cada metal: azul-claro na adamantita, verde-água clarinho na platina, rosa-claro no titânio. Os
  cabos pretos ficam como estavam. Nos brutos o efeito é mais leve, e nos blocos vira um brilho suave vindo do canto.
  O efeito fica em `Recursos/brilho_metal.py`, usado pelos scripts da Update I e da Ore Update II.

Dois metais novos, mais fundos e mais raros que a adamantita, os dois **só na ardósia** e com tudo feito na mesa de
trabalho usando **varas de fibra de carbono** no lugar de gravetos (como a adamantita). As texturas foram feitas a partir
das da **netherita**, recoloridas pelo brilho de cada pixel (sem os detalhes da netherita), com os **cabos pretos**:
a platina em **verde-água** e o titânio em **rosa-choque**, inclusive o lingote. O script é
`Recursos/update2/gerar_texturas.py`.

> As armas, ferramentas e arcos voltaram a estes números na 0.102.0. As armaduras seguem a tabela da versão 0.103.0.

| | Platina | Titânio |
| --- | --- | --- |
| Onde | De y -15 a y -55, só na ardósia | De y -20 a y -55, só na ardósia |
| Raridade | Um pouco mais rara que a adamantita | Um pouco mais raro que a platina |
| Picareta necessária | De adamantita ou melhor | De platina ou melhor |
| Ferramentas | 8000 usos, eficiência 40 | 5000 usos, eficiência 25 |
| Espada / pá / picareta / machado / enxada | 20 / 18,5 / 18 / 22 / 1 | 30 / 27,5 / 27 / 32 / 1 |
| Capacete / peitoral / calças / botas | 9 / 15 / 13 / 9 de armadura | 13 / 23 / 20 / 13 de armadura |
| Resistência da armadura | 8 por peça | 10 por peça |
| Resistência a repulsão | 0,2 por peça | 0,25 por peça |

- O minério dá o metal **bruto** (platina bruta, titânio bruto), que vira lingote na fornalha ou no alto-forno, como
  a adamantita. Fortuna e Toque Suave funcionam. 9 lingotes viram um **bloco** (e o bloco volta a 9 lingotes).
- O **triturador** também aceita os dois: o bruto dá 2 de **pó**, o minério 3, e o pó volta a lingote na fornalha.
- Tudo de platina e de titânio resiste a fogo e lava, como a adamantita.
- **Quem minera o quê**: diamante, netherita e megânio não mineram nenhum dos dois; a adamantita minera a platina mas
  não o titânio; platina e titânio mineram tudo.
- Escolhas que não estavam no pedido:
  - **Durabilidade da armadura:** a da platina é maior que a da adamantita, e a do titânio fica entre as duas, seguindo
    a mesma ordem das ferramentas.
  - **Encantabilidade:** 20 na platina e 22 no titânio.
  - **Itens extras:** os blocos, os pós e os brutos, como na adamantita.
- O JEI mostra onde cada minério aparece e qual picareta ele precisa.
- 3 gametests novos (`OreUpdateTwoGameTests`): os números de cada ferramenta e armadura, quem minera o quê, e as
  receitas, o triturador e a geração no mundo.

## Monster Update IV — versão 0.13.0

### Ajustes — versão 0.13.3

- **Killer Kazuo inteiro:** a cabeça (e os braços) se soltavam do corpo nas animações de ataque, salto e rugido. Eram
  peças separadas, e o corpo girava em torno de um ponto nos pés: quando ele inclinava, a parte de cima andava e a
  cabeça ficava no lugar. Agora o tronco dobra no quadril e carrega a cabeça e os dois braços, que acompanham cada
  movimento.

### Ajustes — versão 0.13.2

- **Killer Kazuo 80% maior:** agora é desenhado com **3,6 vezes** o tamanho do modelo (antes o dobro): uns 5,4 blocos de
  altura, com caixa de colisão de 4,3 × 5,4 blocos.

### Ajustes — versão 0.13.1

- **Speedon dourado:** o `.bbmodel` do Speedon tem duas texturas, e a 0.13.0 usava a primeira (a roxa, "SuperSpeedon").
  Agora ele usa a **amarela** ("Speedon"), melhorada do mesmo jeito (sem ruído, mesmas UVs), com as **linhas laranja**
  brilhando no escuro. O **ovo gerador** também ficou dourado com riscos laranja.
- **Applenite e Beterabix no tamanho do modelo:** antes eram desenhados com 60% e 80% do tamanho. Agora têm o tamanho
  normal do modelo (os filhotes, a metade), com caixas de colisão de 0,9 × 1,5 e 0,8 × 1,4 blocos.


Cinco criaturas novas, feitas com os modelos do Blockbench enviados pelo autor (`Recursos/monster4/modelos`). As
texturas foram melhoradas a partir das originais, face por face, **sem ruído** e sem mover nenhuma UV: sombreamento por
face, bordas mais escuras e um detalhe regular para cada bicho (o brilho da maçã, os anéis da beterraba, o pelo do
Kazuo, as placas do Giga Lurker e o risco de velocidade do Speedon). O script é `Recursos/monster4/melhorar_texturas.py`,
e as originais ficam em `Recursos/monster4/originais`. Os olhos do Kazuo e do Giga Lurker e as linhas laranja do
Speedon brilham no escuro. Cada ação tem animação própria.

| Mob | Vida | Dano | Velocidade | Onde nasce | Tamanho |
| --- | --- | --- | --- | --- | --- |
| Applenite | 4 | — | 0,35 | Planícies e florestas, em grupos de 2 a 4 | o do modelo (desde a 0.13.1) |
| Beterabix | 8 | 5 | 0,35 | Planícies e florestas, em grupos de 2 a 4 | o do modelo (desde a 0.13.1) |
| Speedon (refeito na 0.77.0) | 40 | 6 (+5 do raio) | 0,57 | Planícies e pradarias, só com chuva ou tempestade | 2,1 blocos até o alto da cabeça |
| Killer Kazuo | 120 | 16 | 0,35 | Selvas, à noite | **3,6 vezes** (desde a 0.13.2; o dobro antes) |
| Giga Lurker (refeito na 0.104.0) | 300 | 30 (28 antes) | 0,33 | Planícies e pradarias, à noite (raro) | 10,5 blocos de altura |

O Kazuo e o Speedon sobem degraus de um bloco, e o Giga Lurker, desde a 0.104.0, de três.

- **Applenite**: pacífico e pequeno. Anda bamboleando de um lado para o outro, com as folhas tremulando, e foge
  quando apanha. **Qualquer semente** o atrai e faz dois deles se reproduzirem (o filhote tem metade do tamanho;
  apaixonado, ele dá pulinhos e solta pétalas). Derruba **maçãs**.
- **Beterabix**: neutro. Vive em paz e se reproduz com qualquer semente, mas **atacar um faz todos os Beterabix num
  raio de 16 blocos** partirem para cima do agressor, com as folhas eriçadas e o corpo inclinado, dando **cabeçadas**.
  A raiva passa quando o agressor morre, foge para longe ou está no modo criativo. Derruba **beterrabas**.
- **Killer Kazuo**: um macaco gigante de pelo vermelho que sai das selvas à noite e caça animais, aldeões e jogadores
  de forma **agressiva e caótica**:
  - **bate no peito** e ruge quando escolhe uma vítima;
  - durante a caça, dá **pulos repentinos para os lados**, nunca vindo em linha reta;
  - de 4 a 12 blocos, **salta** sobre a vítima num arco alto, com os braços para trás;
  - o **golpe esmagador** (os dois punhos erguidos e baixados juntos) **atordoa**: a vítima não anda nem ataca por
    1,5 s, fica lenta por 5 s e, se for um jogador, fica com a visão girando; estrelas giram sobre a cabeça dela.
  - Anda apoiado nos punhos. Derruba **couro, bananas e carne crua**.
- **Giga Lurker** (refeito na 0.104.0, veja a seção dela; aqui, como era): um Grim Lurker gigantesco. Caça animais, aldeões e jogadores:
  - **cospe veneno** de 8 a 28 blocos (14 de dano e Veneno II) e **envenena a cada mordida** (Veneno III);
  - é **imune a veneno**;
  - **monstros menores e mais fracos fogem de medo dele** (zumbis, esqueletos, aranhas, creepers...) num raio de 20
    blocos; chefes nunca fogem;
  - anda com as quatro pernas em pares, como uma aranha. Derruba **linha, couro e carne podre**, de 4 a 8 de cada
    (o Grim Lurker derruba de 1 a 3).
- **Speedon**: um corredor **supersônico** que só aparece em **chuvas e tempestades**. Caça animais, aldeões e jogadores:
  - é tão rápido que **corre sobre a água** como se fosse chão (e volta à superfície se cair nela);
  - a mordida que acerta solta um raio: mais 5 de dano (e, desde a 0.77.0, lentidão no lugar do fogo). Nenhum raio pode
    feri-lo;
  - derruba **pó de glowstone, ossos e Fragmentos de Raio** (desde a 0.16.0, no lugar da redstone) e, desde a 0.77.0,
    **Pluma de Speedon** (1 a 2). Refeito na 0.77.0 (veja a seção dela).

### Correções e extras

- **Flighter**: não derruba mais o jogo quando o alvo do rasante morre. O rasante usava o alvo sem conferir se ele ainda
  existia; quando o alvo morria (ou era esquecido) com o rasante já em andamento, o jogo travava. Agora o rasante só
  termina e o Flighter sobe de novo.
- **Guia de Campo**: agora tem 21 criaturas, cada nova com sua conquista. **Banco de Dados**: as 5 fichas novas (40
  espécimes no total), com comentários do Nexus.
- Os modelos Java são gerados por `Recursos/monster4/gerar_modelos.py`. A cabeça do Speedon passou a ser filha do
  pescoço e a cauda ganhou uma ponta articulada, para nada se soltar nas animações.
- **Sons**: todos são sons do Minecraft (assets da Mojang), com tom ajustado:
  - Applenite: vinhas, slime e plantação;
  - Beterabix: terra enraizada e o grito do bode;
  - Killer Kazuo: urso-polar, ravager e o estrondo da explosão;
  - Giga Lurker: aranha e o chamado do Grim Lurker, bem graves;
  - Speedon: trocados na 0.77.0.
- 7 gametests novos (`MonsterUpdate4GameTests`): atributos e tamanhos, reprodução com sementes, ataque em grupo do
  Beterabix, atordoamento do Kazuo, mordida, cuspe e medo do Giga Lurker, raio e corrida sobre a água do Speedon, e o
  rasante do Flighter sobrevivendo à morte da presa.

## Modelos do Blockbench na pasta Recursos — versão 0.12.3

Todo mob do mod agora tem o seu `.bbmodel` na pasta `Recursos`. Os que faltavam foram **gerados a partir dos
próprios modelos Java do mod**, com a **textura atual embutida**, então abrem no Blockbench exatamente como aparecem
no jogo, inclusive o que foi mudado em código depois do arquivo original (rearmações, a mandíbula do Royal
Saurophaganax, o cubo do Lord Golem):

`Bogaras`, `JumpyLurker`, `KingLurker`, `KokoSeko`, `LordGolem`, `MadeInSauron`, `MaterNaturaGaia`, `Megahorn`,
`Monochromatic`, `NexusDrone`, `Pancake`, `RoyalSaurophaganax`, `Scathrax`, `Sukito`, `Xalthurion` e
`Zasworder`.

- Formato **Modded Entity** com UV em caixa, a mesma resolução de textura do mod. Cada parte do modelo Java vira um
  grupo com o seu pivô e a sua rotação (os cubos girados viram grupos girados), então a hierarquia é a mesma usada
  nas animações.
- O script `Recursos/java2bbmodel.py` refaz os arquivos (rode na pasta do projeto depois de um build, que gera as
  texturas e os modelos importados): `python Recursos/java2bbmodel.py`.
- Conferido contra os originais que existiam (Royal Saurophaganax, Lord Golem, Zasworder e o Penasyd antigo): todos os cubos
  ficam no mesmo lugar. A única diferença é um cubo do Penasyd, porque o arquivo antigo de backup é uma versão um
  pouco diferente da que o mod usa.
- Os que já estavam na pasta (Abacaxitos, Chupacabra, Dryoskel, Electronite, Grim Lurker, Harker, Kakareko,
  Lushfiend, Mothok, Nexus Drake, Repolhiso, Vankyu e os da Monster Update III) ficaram como estavam.

## Royal Saurophaganax — Anomalia (versão 0.12.0)

### Ajustes — versão 0.12.2

- **Fogo Escaldante mais rápido:** o sol voa ao **dobro da velocidade** (22 blocos por segundo; antes 11), ainda
  perdendo força ao longo de 15 s.
- **Cauda sem movimentos bizarros:** o balanço de quando ele está parado usava um relógio que dependia de quão rápido
  ele andava; qualquer mudança de passo (começar, parar, desacelerar) fazia a cauda pular para outro ponto do balanço,
  chicoteando para os lados. Agora o balanço da passada e o de quando está parado correm cada um no seu próprio ritmo,
  só aparecendo e sumindo aos poucos. Os balanços das habilidades (Lança-chamas, Chuva de Magma e Fogo Escaldante)
  também passaram a entrar e sair suavemente, em vez de cortar de uma vez quando a habilidade termina.

### Ajustes — versão 0.12.1

- **Royal Saurophaganax com o dobro do tamanho:** agora é desenhado com **quatro vezes** o tamanho do modelo (antes o
  dobro): caixa de colisão de 6,4 × 7,6 blocos, uns 17 blocos do focinho à ponta da cauda. A boca (de onde saem o
  fogo, as bolas e o sol), o vento do Mayfly e os borrões vermelhos acompanham a nova escala; as investidas do Mayfly
  agora cruzam um anel de 15 blocos em volta da presa e acertam o que o corpo inteiro dele atravessa.
- **Fogo Escaldante maior:** o sol chega a **26 blocos de diâmetro** (antes 13), continua maior que ele e perdendo
  força ao longo de 15 s.
- **Cauda sem tremer:** como desenhada, a ponta da cauda ficava abaixo dos pés e atravessava o chão a cada passo,
  piscando. Agora a cauda é carregada um pouco erguida, nenhuma parte dobra para baixo além do nível da anterior, e o
  pequeno balanço rápido que a fazia tremer foi tirado.
- **Mandíbula refeita:** a de antes era uma barra fina, mais estreita que o focinho, pendurada abaixo dele e
  articulada no meio da cabeça. Agora é **rente à cabeça** (o topo encosta na parte de baixo do focinho e do crânio),
  tem a **largura do focinho na frente** e a **do crânio atrás**, e se articula **no fundo do crânio**, como a de um
  terópode. A textura usa o mesmo cinza e o mesmo sombreamento da cabeça, com um lábio mais escuro, dentes só na
  frente, gengiva por dentro e a garganta clara por baixo. As aberturas da boca ficaram um pouco menores, para a
  mandíbula mais comprida não abrir demais.

Uma **Anomalia**: um terópode enorme, cinza-ardósia, de **manto vermelho bordado em ouro**, crista dourada e olhos verdes: desde a
0.62.0, ~16,6 blocos do focinho à ponta da cauda e ~7 de altura até a crista. Ainda não tem invocação própria: surge pelo **Ovo Gerador de Royal
Saurophaganax** (aba de chefes, logo depois de Nexus Drake). Ao morrer deixa o **Coração Escaldante** (mais blocos de
magma, varas de blaze e blocos de osso), numa morte de chamas, lava e cinzas; a conquista **Evento de Extinção** é um
desafio. Também tem página no Bestiário Torto (O Lagarto Coroado), entrada no banco de dados do computador (com
comentário do Nexus, que o odeia) e barra de chefe própria (escamas de ardósia sobre um rio de fogo).

### Atributos

| Vida | Dano | Armadura | Velocidade | Resist. a repulsão | Rastreamento | Alcance |
| --- | --- | --- | --- | --- | --- | --- |
| 3200 | 380 | 25 | 0,55 | 1 | 128 blocos | 3 blocos |

Imune a fogo, explosões, efeitos de poção, queda e cactos. Quebra blocos (menos bedrock) para manter o alvo ao
alcance e caça jogadores primeiro; desde a 0.62.0 tem cinco golpes físicos: mordida, cristada, garras, cauda e pisão. Som
ambiente e de dor: os do ravager, bem mais lentos e graves (com uma oitava abaixo por baixo); a morte e o rugido
também vêm do ravager, desacelerados.

### Passivas

- **Absorção de Calor:** qualquer contato com fogo, lava ou blocos de magma cura **3% da vida máxima** (uma vez por
  segundo enquanto durar o contato), com um clarão de chamas.
- **Regeneração Contínua:** 20 de vida por segundo, um pouco a cada tick — mais rápida que a de todos os Anciãos
  (Lord Golem regenera 14).
- **Imune às próprias habilidades:** nem o fogo, nem as bolas de fogo e de magma, nem as explosões, nem o sol o ferem.

### Habilidades

| Habilidade | Quando | Recarga | Efeito |
| --- | --- | --- | --- |
| Lança-chamas | Alvo a até 50 blocos e visível; 35% | 12 s | Respira fundo por 0,75 s (o peito incha, a cabeça sobe, brasas na garganta) e solta por 3 s um **jato de fogo enorme e largo** da boca, um cone de partículas de fogo que alarga de meio bloco até **4 blocos de raio** e alcança **56 blocos**, seguindo a presa devagar. Tudo no cone leva **18 de dano por tick**, ignorando os i-frames, e fica **Carbonizado**. O chão onde o fogo bate é **carbonizado** também: madeira vira **bloco de carvão**, terra, pedra e areia viram **pedra-negra**, plantas, folhas, lã e neve queimam, e fica fogo por cima. |
| Bolas de Fogo | Alvo entre 6 e 64 blocos e visível; 35% | 8 s | Cospe **de 3 a 5 bolas de fogo** da boca, uma a cada 0,3 s, cada uma um pouco desviada: **35 de dano** em quem acertar, e cada uma **explode** (com fogo). A cabeça dá um tranco a cada cuspida. |
| Chuva de Magma | Alvo a até 48 blocos; 25% | 20 s | Empina, **ruge para o céu** e cospe um chafariz de lava para cima; então **20 bolas de magma** caem do céu ao longo de 3 s, a primeira em cima da presa e as outras espalhadas num raio de 14 blocos: **400 de dano** a tudo onde cada uma cai, uma **explosão** com fogo e **destroços em chamas** que deixam **blocos de magma e fogo** espalhados em volta da cratera. |
| Fogo Escaldante | Alvo a 10 blocos ou mais; 15% | 45 s | Abre a boca ao máximo e, por 4 s, **incha uma bola de fogo colossal**, como um **sol** (até 26 blocos de diâmetro desde a 0.12.1, **maior que ele**), tremendo cada vez mais; então a **arremessa** na presa. O sol **não explode**: **apaga todos os blocos que toca** (menos bedrock e outros blocos inquebráveis, mas inclusive obsidiana), queima tudo que está dentro dele (**150 de dano por tick**) e **some com tudo o que estiver solto** (itens, orbes, flechas, TNT, blocos caindo). Ele **perde força aos poucos**, encolhendo ao longo de **15 s** até desaparecer. Se ele for interrompido antes do arremesso, o sol se apaga. Usa o áudio enviado, **sem a música de fundo**. |
| Mayfly | Alvo a até 40 blocos; 25% | 25 s | Dispara contra a presa por 1,5 s **acumulando rajadas de vento azul** em volta (anéis de vento girando cada vez mais rápido e partículas de rajada) até ficar tão rápido que **some no vento**. Por 4 s, invisível e **impossível de atingir**, ele **atravessa a arena em volta da presa** de todas as direções, uma investida a cada 0,3 s (14 no total), cada uma deixando um **borrão vermelho espinhoso** (num anel de 15 blocos desde a 0.12.1): **200 de dano** a tudo no caminho de cada investida. Então **reaparece** ao lado da presa num estouro de vento. |

**Carbonizado** (efeito novo, 8 s): a criatura fica queimando (a não ser na água), solta cinzas e fumaça e anda 25%
mais devagar.

Danos configuráveis em `ucdm-bosses.toml`, seção `saurophaganax` (`flamethrower`, `fireballs`, `magma_rain`,
`scorching_fire`, `mayfly`); a passiva `heat_absorption` pode ser desligada.

### Modelos, texturas e sons

- **Modelo, textura e animações:** refeitos do zero na 0.62.0 (veja [Royal Saurophaganax refeito](#royal-saurophaganax-refeito--versão-0620)).
  Os antigos ficaram em `Recursos/saurophaganax/antigo/`.
- **Feito para esta versão:** a **bola de fogo** (cubo de fogo com halo), a **bola de magma** (crosta preta e vermelha
  com rachaduras que brilham), o **sol** do Fogo Escaldante (núcleo branco em camadas amarelas e laranja, coroa vermelha
  e arcos de fogo girando, que avermelha e escurece ao perder força), o **jato de fogo**, o **vento azul** e o **borrão
  vermelho** do Mayfly, o ovo, o Coração Escaldante, o ícone do Carbonizado, a barra de chefe e o desenho do Bestiário.
- **Sons:** ambiente, dor, morte e rugido vêm dos sons originais do **ravager** (assets da Mojang, tirados do cache
  local do jogo), desacelerados e mais graves. O **Fogo Escaldante** é o áudio enviado com a **música de fundo
  removida** (separação das notas sustentadas do ruído do fogo). Os outros (Lança-chamas, cuspida, queda e impacto da
  bola de magma, o sol em voo, vento, sumiço e investida do Mayfly) foram sintetizados do zero.

### Outras mudanças

- O Bestiário Torto ganhou uma quinta fileira de desenhos.
- 10 gametests novos: atributos, imunidades e regeneração (maior que a dos Anciãos); a Absorção de Calor sobre
  magma; o Lança-chamas atravessando dois alvos, carbonizando e incendiando; o chão carbonizado (carvão e
  pedra-negra, bedrock intacta); as Bolas de Fogo; a Chuva de Magma (dano, magma e fogo nos destroços); o sol apagando
  até obsidiana mas não bedrock, queimando, sumindo com itens e perdendo força; o sol crescendo na boca (maior que ele)
  e se apagando se interrompido; e o Mayfly (some, não pode ser atingido, investidas de todos os lados, reaparece).

## Tech Update II — versão 0.11.0

### Ajustes — versão 0.11.1

- **Expressões do Nexus:** as 15 expressões foram trocadas pelas da nova folha (algumas das antigas vinham cortadas).
  Os retratos se encostam pelos chifres na folha, então cada um é separado seguindo os pixels visíveis a partir do
  corpo (`Recursos/nexus/recortar_expressoes.py`): nenhum chifre fica cortado nem leva pedaços do vizinho.
- **Janelas do computador UCDM:** abrir um app não deixa mais a janela atrás dos ícones da área de trabalho (os ícones
  são itens, desenhados numa camada alta; a janela, os campos de texto, o Nexus e os avisos agora ficam acima deles).
- **PC do Other Side com o Processador Nexus (ou a CPU do Electronite):** o tema verde vira **roxo** — fundos,
  barras, bordas, botões e textos verdes passam para o mesmo tom em violeta, mantendo o brilho e a transparência
  (o mapa do GPS continua com as cores do mundo). Com os outros processadores, o tema continua verde.


O Computador UCDM virou um computador de verdade: área de trabalho, atalhos, aplicativos, rede e um assistente — o
próprio **Nexus Drake**, que sobreviveu no seu processador. E ele também funciona com o mod **Other Side**, se estiver
instalado (compatibilidade, não dependência: o UCDM roda normalmente sem ele).

### Processadores

O computador agora precisa de um **processador**, além da energia: sem um dos dois ele fica desligado (não abre, não
recebe dados dos terminais). **Clique no computador com um processador** para instalar (o antigo volta para você);
**agachado e com a mão vazia** você o tira. Quebrar o computador derruba o processador.

| Tier | Processador | Como conseguir | Liga em | Consumo | Arquivos / pontos | Libera |
| --- | --- | --- | --- | --- | --- | --- |
| 1 | Processador Básico | `CRC` / `RIR` / `CRC` (cobre, redstone, ferro) | 3 s | 5 FE/t | 8 / — | Notas, calculadora, banco de dados, configurações |
| 2 | Processador Avançado | `GQG` / `QPQ` / `GLG` (ouro, quartzo, básico, lápis) | 2 s | 8 FE/t | 16 / 16 | + Mensagens, GPS e mapa |
| 3 | Processador Elite | `DAD` / `EPE` / `DRD` (diamante, ametista, esmeralda, avançado, bloco de redstone) | 1 s | 12 FE/t | 24 / 32 | + mais memória |
| 4 | **Processador Nexus** | Drop do **Nexus Drake** | 0,5 s | 16 FE/t | 32 / 32 | + **Nexus como assistente** |
| 5 | **CPU do Electronite** | Drop do **Electronite** (o troféu de sempre) | 0,2 s | 10 FE/t | 32 / 48 | + GPS até **50 mil blocos** e consumo menor |

### Dispositivos

- **Roteador Wi-Fi** (`" E "` / `IRI` / `ICI`: pérola do ender, ferro, redstone, comparador): coloque a até **8 blocos**
  do computador para usar as **Mensagens**.
- **Rastreador de Mapa** (`GMG` / `" I "` / `IRI`: vidro, mapa, ferro, redstone): a até **8 blocos** do computador,
  liga o **GPS** e o **Mapa**, que alcançam **10 mil blocos** do rastreador (50 mil com a CPU do Electronite).
- Com o Other Side instalado, o **Roteador Wi-Fi** e o **Rastreador de Mapa** dele também servem (com o Chip de
  Eficiência no rastreador dele, o GPS chega a 50 mil blocos com qualquer processador de rede).

### A área de trabalho

Clicar no computador (ligado e com processador) abre o monitor: uma **tela de boot** (mais rápida quanto melhor o
processador; com o Processador Nexus ela "é assumida" por ele), a **área de trabalho** com fundo e **atalhos** para os
apps, e a **barra de tarefas** com o nome do computador (abre as configurações), o app aberto, o Nexus (silenciar),
o roteador e o rastreador, a carga, o relógio do jogo e o botão de desligar.

- **Banco de Dados:** o navegador da Fundação de sempre (fechar volta para a área de trabalho).
- **Notas:** arquivos de texto (título e texto, até 4.000 caracteres) guardados no computador; novo, salvar e apagar.
- **Mensagens:** conversa com todos os computadores conectados, mostrando o nome do computador e do jogador; o botão
  **Local** manda as suas coordenadas, e o botão **GPS** numa mensagem com coordenadas as leva para o GPS.
- **GPS:** pontos salvos (nome e X, Y, Z; **Aqui** preenche com a sua posição); **Seguir** mostra uma **seta violeta no
  topo da tela** com o nome, a distância e a diferença de altura até o ponto (avisa se você sair do alcance do
  rastreador ou se o ponto ficar em outra dimensão); ao chegar a 5 blocos, a navegação termina.
- **Mapa:** o terreno visto de cima em volta do rastreador, com as cores dos mapas do jogo (só o que o mundo tem
  carregado; o resto fica escuro), zoom de 1 a 32 blocos por pixel, setas para mover, botões para voltar ao
  rastreador ou a você, e marcadores dos pontos (dourado), do rastreador (vermelho) e seu (branco). Clicar no mapa
  manda aquele lugar para o GPS.
- **Calculadora:** as quatro operações (também pelo teclado numérico).
- **Configurações:** **renomear** o computador (é o nome que os outros veem nas mensagens), escolher entre 4 **fundos**
  (Fundação, Vortex, Selva e Noite), mostrar ou esconder cada **atalho**, silenciar o Nexus e ver o sistema (processador,
  energia e consumo, dispositivos, arquivos, pontos e espécimes no banco).
- **Atalhos de teclado:** Ctrl+B banco · Ctrl+N notas · Ctrl+M mensagens · Ctrl+G GPS · Ctrl+L mapa · Ctrl+K
  calculadora · Ctrl+O configurações · Ctrl+S salvar o arquivo · F1 ajuda do Nexus · Esc fecha a janela (e depois o
  computador).

### Nexus, o assistente

Com o **Processador Nexus** (ou a CPU do Electronite), o Nexus Drake fica no canto da tela, com as **15 expressões**
enviadas, e fala num balão com o texto aparecendo aos poucos. Agressivo, intelectual e arrogante — o oposto da Saf:

- No primeiro boot ele **assume o sistema** e se apresenta ("Então é você: o primata que derrubou a Anomalia do Núcleo
  Violeta..."); depois, cumprimenta a cada vez (e se espanta ao rodar na CPU do Electronite).
- Um menu de conversa: ajuda sobre cada app e sobre os processadores, quem ele é, o banco de dados, elogios (que ele
  aceita com desdém) e tchau.
- **Comenta** o que você faz: abrir cada app, salvar, apagar, enviar, seguir um ponto, usar a calculadora ("na frente de
  MIM?"), faltar roteador ou rastreador, processador fraco demais, memória cheia, mensagem nova, energia acabando e
  desligar; e solta comentários de vez em quando se você o deixar parado.
- Não gosta de ser **cutucado**: clicar no rosto dele tem quatro respostas cada vez mais irritadas (clicar enquanto
  ele fala termina a frase).
- No **banco de dados**, ele aparece no canto do navegador com uma **fala exclusiva para cada página**: a inicial, a
  busca, as fichas trancadas e **cada um dos 34 monstros e chefes** (sobre a própria ficha: "a única escrita sobre um
  gênio"). Clicar nele esconde ou mostra o balão.
- Dá para silenciá-lo nas configurações ou na barra de tarefas.

### Compatibilidade com o Other Side

- Todos os processadores do UCDM também funcionam no **computador do Other Side**: os três fabricados rodam o sistema
  básico dele; o **Processador Nexus** e a **CPU do Electronite** rodam o sistema completo (Chat Wi-Fi, GPS...), mas com
  o **Nexus no lugar da Saf**: o rosto dele, a versão dele de cada fala e resposta da Saf, e "NexusOS" no sistema.
- As **mensagens** dos dois computadores são a mesma rede: com o Other Side instalado, o app Mensagens do UCDM usa o
  Wi-Fi do Other Side, e os computadores dos dois mods conversam entre si.
- O roteador e o rastreador do Other Side servem para o computador UCDM (veja acima).
- Tudo isso só liga quando o Other Side está instalado: o UCDM não precisa dele. O Other Side 1.39.0 pede NeoForge
  21.1.259 ou mais novo.

### Outras mudanças

- O **Nexus Drake** agora também deixa o **Processador Nexus**; a **CPU do Electronite** continua sendo o troféu dele
  e virou o processador mais forte.
- Novos itens na aba UCDM — Tecnologia: os quatro processadores (a CPU do Electronite também aparece ali), o
  Roteador Wi-Fi e o Rastreador de Mapa.
- 7 gametests novos: processador obrigatório e tiers; notas, nome, fundo e atalhos guardados; dispositivos e alcance do
  GPS; mensagens entre computadores; GPS (alcance, seguir, chegada) e mapa; o processador caindo ao quebrar o
  computador; e a compatibilidade com o Other Side (processadores no computador dele, Wi-Fi compartilhado, o roteador
  dele no computador UCDM e o Nexus marcado no computador dele), que só roda com o Other Side instalado
  (`./gradlew runGameTestServer -PwithOtherside -Pneo_version=21.1.259`).

## Lord Golem — Ancião Ideal (versão 0.10.0)

### Ajustes — versão 0.10.2

- **Tatu Escalado:** o cubo agora gira para o lado certo enquanto rola (o topo vai para a frente, na direção em que
  ele avança); antes girava ao contrário, como se rolasse de ré.
- **Pedrada Municipal maior:** o pedaço arrancado agora pega **até 90 blocos** num raio de 4 (antes, 30 num raio de
  2,5), e o pedregulho fica bem maior (desenhado com mais blocos, caixa de colisão de 4 × 4).
- **Cratera muito maior:** o raio da cratera passou a ser o dobro do tamanho do pedregulho mais 3 blocos (cerca de
  8,5 blocos com um pedregulho cheio; antes, cerca de 3). Só uma pequena parte dos blocos cai como item, para a
  cratera não ficar soterrada de itens.
- O gametest da Pedrada confere que a cratera abre pelo menos 100 blocos do chão.

### Ajustes — versão 0.10.1

- **Lord Golem 50% maior:** agora é desenhado com o **triplo** do tamanho do modelo (antes o dobro): 12,75 blocos de
  altura e caixa de colisão de 6,75 × 12,75. O olho, as mãos (que seguram o pedregulho) e o ponto de onde sai o laser
  acompanham a nova escala.
- **Pedrada Municipal quebra blocos:** ao bater (no chão, numa parede ou num alvo), o pedregulho abre uma **cratera**
  num raio de cerca de 3 blocos, quebrando tudo menos bedrock e blocos com conteúdo (baús, máquinas...); parte dos
  blocos quebrados cai como item.
- O gametest da Pedrada Municipal agora confere também a cratera.

Um **Ancião**: um construto gigantesco de pedra preta com linhas de luz **ciano** e um único **olho vermelho**,
desenhado com o **triplo do tamanho** do modelo (caixa de colisão de 6,75 × 12,75 blocos; o dobro na 0.10.0). Ainda não tem invocação
própria: surge pelo **Ovo Gerador de Lord Golem** (aba de chefes, logo depois de Xal'thurion). Ao morrer deixa o
**Núcleo Ideal** (mais blocos de ferro, diamantes e blocos de redstone), numa morte de faíscas elétricas e poeira
ciano; a conquista **Fim Nada Ideal** é um desafio. Também tem página no Bestiário Torto, entrada no banco de dados
do supercomputador e barra de chefe própria (pedra preta com corrente ciano).

### Atributos

| Vida | Dano | Armadura | Velocidade | Resist. a repulsão | Rastreamento | Alcance |
| --- | --- | --- | --- | --- | --- | --- |
| 3000 | 300 | 32 | 0,4 | 1 | 128 blocos | 3 blocos |

Imune a fogo, explosões, efeitos de poção, queda e cactos. Quebra blocos (menos bedrock) para manter o alvo ao
alcance e caça jogadores primeiro; o soco joga o alvo para cima, como o de um golem de ferro. Som ambiente e de dor:
os do blaze, bem mais lentos e graves (o de dor com uma oitava abaixo); a morte é o grito de morte do blaze,
também desacelerado.

### Passivas

- **Regeneração Contínua:** 14 de vida por segundo, um pouco a cada tick — mais rápida que a de todos os outros
  Anciãos (King Lurker e Xal'thurion regeneram 10; Mothok e Lushfiend, 4).
- **Imune às próprias habilidades:** nem o laser, nem a explosão, nem os espinhos, nem o pedregulho o ferem.

### Habilidades

| Habilidade | Quando | Recarga | Efeito |
| --- | --- | --- | --- |
| Raio Ocular Elite | Alvo a até 36 blocos e visível; 35% | 13 s | Junta luz vermelha no olho por 0,8 s e dispara por 3 s um **feixe vermelho largo**, com núcleo branco, que segue a presa devagar (dá para fugir dele). Tudo no feixe leva **32 de dano por tick**, ignorando os i-frames, e **pega fogo**. Parado num bloco, o laser o **esquenta até derreter** (cerca de 0,8 tick por ponto de dureza: obsidiana e netherita cedem em 2 s; bedrock nunca) e acende fogo onde bate. |
| Raio Concentrado | 30% das vezes que usa o Raio Ocular | 21 s | O laser fica **enorme** (2,6 vezes mais largo), **dobra o dano** (64 por tick) e alcança **64 blocos** (o normal, 40): **desintegra quase tudo** num raio de 3 blocos em volta do ponto que toca, incendiando a área. |
| Tatu Escalado | Alvo entre 8 e 40 blocos; 30% | 18 s | Dobra-se num **cubo preto e ciano** e sai **rolando** a 20 blocos por segundo por 3 s, virando devagar atrás da presa (mesmo que uma parede a esconda): **500 de dano** a cada alvo que atropela (uma vez por rolada) e **destrói os blocos no caminho** (o chão por onde rola fica). |
| Explosão Ideal | Alvos a até 9 blocos (sempre com 2 ou mais) | 22 s | Ergue os braços enquanto luz ciano corre pelas linhas do corpo por 1,5 s, e então uma **esfera ciano** se expande até **9 blocos**: **600 de dano e Paralisia** (5 s) a todos os alvos na área. |
| Espinhos Ideais | Alvo a até 24 blocos; 30% | 15 s | Ergue os punhos e soca o chão; rachaduras ciano correm pela terra e **espinhos gigantes pretos e ciano** irrompem sob **até 10 alvos** (com espinhos menores em volta): **300 de dano e Paralisia** (3 s) a cada um. |
| Pedrada Municipal | Alvo entre 6 e 40 blocos e visível; 30% | 16 s | Crava as mãos no chão (ou na parede à frente, se houver) e **arranca um pedaço enorme** (até 90 blocos, num raio de 4, desde a 0.10.2), ergue-o acima da cabeça e o **arremessa** em arco no alvo: ao bater, **800 de dano** a tudo em volta do impacto e uma **cratera** nos blocos onde cai (desde a 0.10.1). O pedregulho é feito dos **próprios blocos arrancados** (até três tipos diferentes). |

Danos configuráveis em `ucdm-bosses.toml`, seção `lord_golem` (`eye_laser`, `concentrated_laser`, `armadillo`,
`ideal_explosion`, `ideal_spikes`, `municipal_boulder`).

### Modelos, texturas e sons

- **Modelo:** o do arquivo enviado, com o tronco dobrando na cintura e carregando a cabeça e os dois braços, para nada
  se soltar nas animações. Foram criados um **cubo** para o Tatu Escalado (preto e ciano, com painéis concêntricos e um
  núcleo de luz em cada face), o **Espinho Ideal** (quatro andares, preto com arestas e veios ciano que brilham) e o
  **pedregulho**, que é desenhado com os blocos de verdade.
- **Textura:** melhorada um pouco a partir da original, **sem ruído**: sombreamento suave nas faces da pedra preta e um
  chanfro escuro logo dentro de cada linha ciano, para as linhas parecerem luz embutida; o olho ficou como desenhado.
  Uma camada de brilho faz as linhas ciano e o olho brilharem (mais forte ao carregar a explosão e ao rolar). A
  textura passou a ter 256×256 (a original de 128×128 fica no canto, com os mesmos UVs) para caber o cubo.
- **Feito para esta versão:** o ovo, o Núcleo Ideal, a barra de chefe e o desenho do Bestiário.
- **Sons:** ambiente, dor e morte vêm dos sons originais do blaze (assets da Mojang, tirados do cache local do jogo),
  desacelerados; os das habilidades (laser, Raio Concentrado, transformação, rolagem, Explosão Ideal, espinhos,
  arrancar e arremessar o pedregulho) foram sintetizados do zero. As animações são feitas em código (`LordGolemModel`).

### Outras mudanças

- **Xal'thurion:** a cabeça não se solta mais do corpo nas animações. Ela estava presa ao modelo-raiz (não ao tronco)
  e girava em torno do meio dela; quando o tronco "respirava", a cabeça avançava no Raio da Morte ou pendia na morte,
  abria um vão. Agora é filha do tronco e gira no pescoço; a respiração só alarga o peito e o Raio da Morte inclina a
  cabeça em vez de empurrá-la.
- 8 gametests novos: atributos, imunidades e regeneração (maior que a de todos os Anciãos); o laser atravessando dois
  alvos e incendiando; o laser derretendo obsidiana mas não bedrock; o Raio Concentrado desintegrando o chão; o Tatu
  Escalado atravessando uma parede e atropelando; a Explosão Ideal; os Espinhos Ideais em até 10 alvos; e a Pedrada
  Municipal.

## Xal'thurion — Ancião da Humanidade (versão 0.9.0)

> Refeito na versão 0.83.0: veja [Xal'Thurion refeito](#xalthurion-refeito--versão-0830). O que está abaixo é histórico.

Um **Ancião**: um gigante dourado e preto com corpo de centauro, **quatro patas**, **quatro braços**, uma cauda,
uma coroa de chifres e **seis olhos**, desenhado com o **dobro do tamanho** do modelo (caixa de colisão de
5 × 12,2 blocos). Desde a 0.17.0 é invocado lendo o **Livro Proibido** numa mesa de encantamento (veja
**Invocações**); também surge pelo **Ovo Gerador de Xal'thurion** (aba de chefes, logo depois do King Lurker e
do Megahorn). Ao morrer deixa o **Chifre de Xal'thurion** (mais ouro e rosas de wither),
numa morte de fumaça preta, faíscas douradas e almas; a conquista **Seis Olhos Fechados** é um desafio. Também tem
página no Bestiário Torto, entrada no banco de dados do supercomputador e barra de chefe própria (preta com faixas
de ouro).

### Atributos

| Vida | Dano | Armadura | Velocidade | Resist. a repulsão | Rastreamento | Alcance |
| --- | --- | --- | --- | --- | --- | --- |
| 2600 | 280 | 20 | 0,45 | 1 | 128 blocos | 3 blocos |

Imune a fogo, explosões, efeitos de poção, queda e cactos. Quebra blocos (menos bedrock) para manter o alvo ao
alcance e caça jogadores primeiro. Som ambiente: a **risada** enviada; som de dor: o do devastador bem mais lento e
grave (com uma oitava abaixo).

### Passivas

- **Regeneração Contínua:** 10 de vida por segundo, um pouco a cada tick — mais rápida que a de qualquer Demônio do
  Pentágono (Scathrax, o mais rápido deles, regenera 6).
- **Imune às próprias habilidades:** nem as habilidades nem o demônio que invoca o ferem.
- **Supremacia Demoníaca:** nenhum Demônio do Pentágono (Kakareko, Penasyd, Scathrax, Dryoskel, Vankyu) nem
  Demônio Primordial (Zasworder) o escolhe como alvo, o provoca ou o fere, em nenhuma hipótese: nem com golpes, nem
  com habilidades, nem guardando o golpe na memória.

### Habilidades

| Habilidade | Quando | Recarga | Efeito |
| --- | --- | --- | --- |
| Raio da Morte | Alvo a até 44 blocos e visível; 35% | 14 s | Abre os quatro braços e os seis olhos acendem por 1 s; depois dispara por 2 s **um feixe preto com contorno dourado de cada olho**, em **até 6 alvos** (um feixe para cada; com menos alvos, mais de um olho mira o mesmo): **25 de dano e Wither II por tick**, ignorando os i-frames. Blocos bloqueiam o feixe. |
| Salto Temporal | Alvo a mais de 12 blocos, acima, ou fora de alcance; às vezes até de perto | 6 s | Agacha e se arremessa em altíssima velocidade (0,3 s) para um ponto **ao lado da presa, de qualquer lado** — quase um teletransporte —, deixando um rastro de vultos pretos e faíscas douradas. |
| Explosão Demoníaca | Alvos a até 8 blocos (sempre com 2 ou mais) | 21 s | Ergue as quatro mãos enquanto ouro e preto giram para dentro dele por 1,5 s, e então uma **esfera amarela e preta** se expande até **8 blocos**: **360 de dano e Wither II** (8 s) a todos os alvos na área, que são jogados para trás. |
| Telecinese Demoníaca | Alvo a até 24 blocos e visível; 30% | 15 s | Leva as mãos de cima às têmporas e estende as de baixo: **esferas translúcidas pretas e amarelas** saem dos chifres até até **4 alvos**, que flutuam dentro de uma casca das mesmas cores, presos no ar por 1,3 s, e então cada um é jogado **para cima**, **para longe** ou **puxado até os pés dele**. A telecinese em si não causa dano: só a queda ou a batida depois. |
| Pentágono | 12%, se não houver um demônio dele | 75 s | Traça no chão, à frente, um **pentagrama dourado** que solta fumaça preta, com as quatro mãos desenhando a estrela no ar: sobe **um dos 5 Demônios do Pentágono**, sorteado, que caça a presa dele por **45 s** e então se desfaz em fumaça preta e dourada. O demônio não ataca Xal'thurion, nenhuma habilidade de um fere o outro, e ele também se desfaz se Xal'thurion morrer. Morto, ele **não deixa drops, XP nem conta para a conquista** daquele chefe. |
| Destrinchar | Alvo a até 22 blocos; 35% | 11 s | Os quatro braços cortam um depois do outro, rápido: **6 a 11 cortes** como os de Zasworder e Scathrax, **pretos com contorno dourado**, a cada 0,15 s — um sim, um não na direção da presa, os outros em direções aleatórias. Cada corte causa **180** e alcança **24 blocos** (os de Scathrax, 15), cavando uma fenda no terreno. |

Danos configuráveis em `ucdm-bosses.toml`, seção `xalthurion` (`death_ray`, `demonic_explosion`, `dissect`), e
passiva `demonic_supremacy`.

### Sons e texturas

A risada é o arquivo enviado (convertido para mono, para soar no lugar certo). O som de dor foi feito a partir do
som original do devastador (asset da Mojang, tirado do cache local do jogo), desacelerado. Os sons das habilidades
(Raio da Morte, Explosão Demoníaca, Telecinese, Pentágono, Salto Temporal e Destrinchar) foram sintetizados do zero.
A textura foi melhorada a partir da original **sem ruído**: sombreamento suave em cada face (topo mais claro, base
mais escura, um gradiente vertical e bordas escurecidas), um chanfro quente onde as faixas pretas encontram o ouro e
um brilho fino acima delas; olhos, boca e marcas ficaram como desenhados. Os seis olhos têm uma camada de brilho que
se intensifica durante o Raio da Morte. O ovo, o chifre, a barra de chefe e o desenho do Bestiário foram feitos
para esta versão. As animações são feitas em código (`XalthurionModel`): andar em quatro patas, golpe com os quatro
braços e uma pose para cada habilidade.

### Outras mudanças

- As regras de lacaios (presa compartilhada, sem fogo amigo) agora também valem para o demônio do Pentágono.
- 8 gametests novos: atributos, imunidades e regeneração; Supremacia Demoníaca; Raio da Morte em seis alvos;
  Explosão Demoníaca; Telecinese; Pentágono (um demônio leal, que se desfaz sem drops ao morrer e após o tempo);
  Destrinchar; e Salto Temporal.

## King Lurker — Ancião dos Monstros (versão 0.8.0)

> Refeito na versão 0.66.0: veja "King Lurker refeito". O que está abaixo é histórico.

### Ajustes — versão 0.8.2

- **Texturas mais limpas:** as texturas do King Lurker e do Megahorn não têm mais o padrão de bolinhas (o ruído
  pixel a pixel, os pontinhos espalhados e as grades de pontos no ouro e nos chifres). Ficaram o sombreamento das
  faces, as placas de quitina, o brilho dos élitros e as veias das asas, agora em linhas contínuas.
- **Logo do mod:** a lista de mods do NeoForge mostra o logo do UCDM (`ucdm_logo.png`, na raiz do JAR).

### Ajustes — versão 0.8.1

- **Nome:** a barra de chefe (e o nome dele) agora diz **King Lurker, the Elder of Monsters** (em português,
  *King Lurker, o Ancião dos Monstros*).
- **Megahorn maior:** desenhado com **40%** do tamanho do modelo (antes 30%): 3,5 blocos de altura e caixa de
  colisão de 1,2 × 3,5. Os mísseis e a nuvem de veneno saem dos punhos e do nariz na nova escala.
- **Nunca chama chefes de outros mods:** Meus Filhos recusa qualquer chefe, mesmo os que não usam a tag
  `c:bosses`: os deste mod, os com a tag, os com mais de 500 de vida base (mais que qualquer monstro comum; o Warden
  tem 500) e os feitos como chefe, isto é, cuja classe (ou uma classe-mãe) guarda a própria barra de chefe ou tem
  "Boss" no nome, que é como a maioria dos mods faz os seus. Cada monstro criado é conferido de novo antes de entrar
  na luta. As mesmas regras dizem quais chefes ficam fora da Supremacia Monstruosa Avançada (esses ainda podem
  lutar com ele).
- 1 gametest novo (nenhum chefe na lista de chamados; o Wither e o Dryoskel não se curvam a ele, um zumbi sim) e o
  de Meus Filhos confere que nenhum chamado é chefe.

Um **Ancião**, como Mothok e Lushfiend: o rei dos Grim Lurkers e Jumpy Lurkers, um lurker coroado desenhado com o
**dobro do tamanho** do modelo (caixa de colisão de 6,5 × 7,2 blocos), olhos vermelhos e uma gema violeta na testa.
Ainda não tem invocação própria: surge pelo **Ovo Gerador de King Lurker** (aba de chefes, logo depois de
Lushfiend). Ao morrer deixa a **Coroa do King Lurker** (mais linha e olhos de aranha), numa morte de faíscas
laranja e violeta; a conquista **Vida Longa ao Rei... Só Que Não** é um desafio. Também tem página no Bestiário
Torto, entrada no banco de dados do supercomputador e barra de chefe própria (quitina escura com ouro derretido).

### Atributos

| Vida | Dano | Armadura | Velocidade | Resist. a repulsão | Rastreamento | Alcance |
| --- | --- | --- | --- | --- | --- | --- |
| 2400 | 260 | 16 | 0,5 | 1 | 128 blocos | 3 blocos |

Imune a fogo, explosões, efeitos de poção, queda e cactos (e não fica preso em teias nem arbustos de bagas).
Escala paredes como uma aranha e quebra blocos (menos bedrock) para manter o alvo ao alcance; caça jogadores
primeiro. Som ambiente: o chamado do Grim Lurker bem mais lento e grave; som de dor: o grito da aranha bem mais
lento e grave (com uma oitava abaixo).

### Passivas

- **Regeneração Contínua:** 10 de vida por segundo, um pouco a cada tick — mais rápida que a de qualquer Demônio do
  Pentágono (Scathrax, o mais rápido deles, regenera 6).
- **Imune às próprias habilidades:** nem as habilidades, nem os filhos, nem os soldados o ferem.
- **Supremacia Monstruosa Avançada:** nenhum monstro, a não ser chefes, o escolhe como alvo, o provoca ou o fere, em
  nenhuma circunstância — nem os de "cérebro" (piglins e afins), nem os de outros mods, nem guardando o golpe na
  memória. Em troca, ele também não caça esses monstros: são os súditos dele.
- **Sentido Sobrenatural:** desvia de **100% dos projéteis** (vê os que vêm na direção dele e sai da frente antes do
  impacto) e de **60% dos golpes corpo a corpo**. Cada esquiva tem animação própria: para a esquerda, para a direita,
  para trás (empinando, com as garras em guarda), avançando por baixo do golpe ou num **salto** de 1,2 s com as
  pernas encolhidas e meia volta no ar.

### Habilidades

| Habilidade | Quando | Recarga | Efeito |
| --- | --- | --- | --- |
| Campo de Força | Abaixo de 60% de vida (30%), ou raramente | 25 s | Empina com as garras abertas e se fecha numa **esfera laranja** com faixas de luz girando: **invulnerável a qualquer dano** por **5 s** (menos `/kill`); a esfera pisca antes de se desfazer. |
| Meus Filhos | 12%, se tiver menos de 8 filhos | 70 s | Ruge para o céu e pisa forte: surgem **10 a 18 monstros de tipos diferentes** (qualquer monstro registrado, inclusive de outros mods, **sem o limite de 100 de vida** do Dryoskel; nunca chefes nem os marcados como chefe por outros mods, wither, dragão, guardiões ou gigantes), com **o triplo da vida e do dano base** e **60% mais rápidos**. Ficam com uma **película dourada** pulsando sobre a textura, não mudam de alvo, não se ferem entre si, não são atingidos pelas habilidades dele, **erguem campos de força próprios** (3 s, no máximo a cada 15 s) e, quando ele morre, **definham um a um**. |
| Raio Gama | Alvo a até 44 blocos e visível; 35% | 13 s | Agacha e junta luz violeta na testa por 1 s, depois dispara por 1,5 s um **feixe violeta** grosso, com núcleo branco e uma espiral de luz, em **até 3 alvos**, um feixe para cada: **22 de dano por tick**, ignorando os i-frames. Blocos bloqueiam o feixe. |
| Salto Temporal | Alvo a mais de 12 blocos, acima, ou fora de alcance; às vezes até de perto | 6 s | Agacha e se arremessa em altíssima velocidade (0,3 s) para um ponto **ao lado da presa, de qualquer lado** — quase um teletransporte —, deixando um rastro de fendas de luz e faíscas laranja. |
| Explosão Monstruosa | Alvos a até 8 blocos (sempre com 2 ou mais) | 20 s | Encolhe-se, inchando e tremendo, enquanto energia laranja e verde gira para dentro dele por 1,5 s, e então explode numa **esfera laranja e verde** que se expande até **8 blocos**: **300 de dano** a todos os alvos na área, que são jogados para trás. |
| Soldados | 14%, se tiver menos de 4 Megahorns | 50 s | Chama de **2 a 6 Megahorns**. Nenhum lado é afetado pelas habilidades do outro. |

Danos configuráveis em `ucdm-bosses.toml`, seção `king_lurker` (`gamma_ray`, `monstrous_explosion`), e passivas
`supernatural_sense` e `advanced_supremacy`.

### Megahorn

> Refeito na 0.85.0: modelo, golpes, voo, esquiva e nuvem são os da seção "Megahorn refeito". O texto abaixo é o da versão original.

O soldado do King Lurker: um enorme **besouro-rinoceronte violeta** que anda em duas pernas, desenhado com **40% do
tamanho** do modelo (3,5 blocos de altura; 30% na 0.8.0). Ganhou **asas de besouro**: dois élitros rígidos nas costas e, dobradas
dentro deles, as asas membranosas — fechadas, cada asa fica dentro do seu élitro, então uma nunca aparece através da
outra, e as duas usam linhas livres da textura (sem sobrepor nenhuma parte do modelo). No voo os élitros se abrem e
as membranas batem. Também tem ovo gerador próprio (logo depois do ovo do King Lurker) e entrada no banco de dados.

| Vida | Dano | Armadura | Velocidade | Resist. a repulsão | Rastreamento | Alcance |
| --- | --- | --- | --- | --- | --- | --- |
| 240 | 50 | 10 | 0,4 | 1 | 128 blocos | 2 blocos |

Imune a efeitos de poção, queda e cactos; quebra blocos (menos bedrock) para chegar ao alvo — andando abre um túnel
reto, voando fura direto até ele, para cima ou para baixo. Sons de aranha e de devastador misturados e totalmente
distorcidos.

- **Míssil de Punho:** mira um ou os dois braços e dispara o punho num jato de fogo; ele se curva um pouco atrás da
  presa e **explode ao tocar** (18 de dano no impacto, mais a explosão, que não quebra blocos).
- **Voo:** mais rápido do que andando. Alterna entre voar e andar na batalha, e sempre voa quando a presa está alta
  demais ou ele não acha caminho.
- **Nuvem de Veneno:** joga a cabeça para trás e sopra uma nuvem verde pelo espinho do nariz, que fica no ar por 3 s
  e envenena (Veneno II) **todos num raio de 4 blocos** — menos o próprio lado.
- **Esquiva:** **20%** de chance de esquivar de qualquer ataque, para o lado ou para cima (com as asas abrindo),
  com animações próprias.

### Sons e texturas

Os sons de dor e de rugido do King Lurker e os do Megahorn foram feitos a partir dos sons originais do Minecraft
(aranha e devastador, assets da Mojang tirados do cache local do jogo): desacelerados para o King, misturados e
distorcidos (modulação em anel, bitcrusher e saturação) para o Megahorn. O som ambiente do King vem do chamado do
Grim Lurker do próprio mod. Os sons das habilidades (campo de força, Raio Gama, Salto Temporal, Explosão Monstruosa,
asas, míssil e veneno) foram sintetizados do zero. As texturas foram melhoradas a partir das originais
(`king_lurker.bbmodel` e `megahorn.bbmodel`), mantendo o mapeamento UV; as asas do Megahorn, os ovos, a coroa, o
ícone do efeito, a barra de chefe e o desenho do Bestiário foram feitos para esta versão. As animações são feitas em
código (`KingLurkerModel` e `MegahornModel`).

### Outras mudanças

- As regras de lacaios do Dryoskel (presa compartilhada, sem fogo amigo, definhar depois que o mestre morre) agora
  servem para qualquer mestre, e valem também para os filhos e soldados do King Lurker.
- 13 gametests novos: atributos, imunidades e regeneração; supremacia; esquivas (100% dos projéteis e cerca de 60%
  dos golpes); campo de força; Meus Filhos; Raio Gama em três alvos; Explosão Monstruosa; Salto Temporal; Soldados;
  e, do Megahorn, atributos e esquiva de 20%, mísseis, nuvem de veneno e voo até uma presa no alto.

## Chave Inglesa — versão 0.7.1

- **Chave Inglesa** (4 lingotes de ferro, na aba da Tech; tag `c:tools/wrench`). Use num braço de um cabo para
  escolher se ele **entrega** naquele bloco ou **extrai** dele.
  - Só funciona nos lados em que o cabo já está ligado a uma máquina ou recipiente. Num lado sem nada, ou ligado a
    outro cabo, ela avisa e não muda nada.
  - Clicar no núcleo do cabo escolhe o lado da face clicada; clicar num braço escolhe aquele braço.
  - Um aviso na barra de ação diz o que o lado passou a fazer.
- O **Cabo de Energia** agora também extrai: um braço extraindo puxa até 4 000 FE/t do bloco (de qualquer mod que
  deixe tirar energia) e manda para as máquinas ligadas nos braços que entregam. Ele só tira o que a rede tem espaço
  para receber, então nada se perde. Aparece uma flange amarela e preta nesse braço.
  - Um braço extraindo de uma bateria leva a carga dela, inclusive para outra bateria. Sem a chave, uma bateria
    continua não empurrando energia para outra pelo cabo.
- O **Cabo de Itens** não muda de lado com a mão vazia: agora é com a chave. A flange laranja continua marcando os
  lados que extraem.
- Lados que extraem nunca recebem nada da rede.
- 2 gametests novos: um braço puxando a carga de uma bateria para outra sem perder energia, e a chave só mudando
  lados ligados a um bloco.

## Cabos e ajustes da Update I — versão 0.7.0

### Cabos

Dois cabos novos, na aba da Tech. Eles se ligam sozinhos às máquinas, aos baús e a outros cabos do mesmo tipo
encostados neles, e funcionam com blocos de outros mods que usem energia FE ou inventários do NeoForge.

- **Cabo de Energia** (8 por receita: alga seca, lingotes de cobre e redstone).
  - Não guarda energia: o que um gerador ou bateria envia para o cabo vai na hora para as máquinas nas outras pontas,
    dividido igualmente, até 4 000 FE/t por envio.
  - Uma bateria não passa energia para outra bateria pelo cabo (como já acontecia quando elas se encostam). Assim um
    banco de baterias não fica jogando carga de um lado para o outro.
- **Cabo de Itens** (8 por receita: lingotes de ferro, vidro e um funil).
  - Clique com a mão vazia no braço do cabo que encosta num baú ou máquina: ele passa a **puxar** itens dali e ganha uma
    flange laranja e preta. Clique de novo para voltar a entregar.
  - Cada lado que puxa leva até 8 itens a cada 8 ticks (20 itens por segundo) para os outros recipientes ligados à
    rede, revezando entre eles.
  - Funis e canos de outros mods também podem jogar itens dentro do cabo, que os entrega do mesmo jeito.
  - Com o Triturador: puxar de um baú de minérios e entregar no triturador; em outra rede, puxar do triturador (só sai o
    pó) e entregar num baú.

### Ajustes

- A dica da barra de energia nos painéis das máquinas aparecia ilegível com o JEI instalado: a dica "Mostrar receitas"
  do JEI era desenhada por cima. Agora só aparece a energia, e clicar na barra continua abrindo a Energia UCDM. Os
  números usam espaço como separador de milhar (`50 000 FE`), que a fonte do jogo sempre tem.
- Triturador: blocos de minério de **metal** (os que têm lingote ou minério bruto, além dos detritos ancestrais) rendem
  **3 pós**; blocos de minério de **gema** (diamante, esmeralda, lápis-lazúli, quartzo, megânio, e também redstone e
  carvão) rendem **2**. Minério bruto continua rendendo 2.
- A textura do Minério de Adamantita agora é o minério de ferro de ardósia com as manchas em azul-marinho.
- 2 gametests novos (`CableGameTests`): energia pelo cabo até o triturador sem passar de bateria para bateria, e itens
  puxados de um baú para outro.

## Update I — versão 0.6.0

Dois minérios novos com equipamento próprio, o Triturador e a integração com o JEI. Tudo de equipamento fica na aba
nova **UCDM — Materiais**.

### Megânio (meganium)

- **Minério de Megânio** e a versão de ardósia aparecem de y 10 a y -55, na pedra e na ardósia.
  - São um pouco mais raros que o diamante: 4 veios pequenos por chunk e, de vez em quando, um veio grande.
  - Precisam de picareta de diamante ou melhor.
  - Dropam a gema **Megânio** direto (Fortuna funciona, Toque Suave pega o minério) e dão experiência.
- Ferramentas com 2500 de durabilidade e eficiência 15. Armadura com resistência (toughness) 3.

  | Item | Dano | | Peça | Armadura |
  | --- | --- | --- | --- | --- |
  | Espada | 10 | | Capacete | 4 |
  | Pá | 8,5 | | Peitoral | 9 |
  | Picareta | 8 | | Calças | 7 |
  | Machado | 12 | | Botas | 4 |
  | Enxada | 1 | | | |

- Tudo é feito na mesa de trabalho, como o equipamento de diamante (gemas e gravetos), e há o Bloco de Megânio.
- A picareta de megânio minera adamantita.

### Adamantita (adamantite)

- O **Minério de Adamantita** aparece de y -12 a y -55, só na ardósia.
  - É mais raro que o megânio: 3 veios bem pequenos por chunk.
  - Precisa de picareta de netherita, de megânio ou de adamantita.
  - Dropa **Adamantita Bruta**, que vira **Lingote de Adamantita** na fornalha ou no alto-forno.
- Ferramentas com 5000 de durabilidade e eficiência 25. Armadura com resistência 5 e 0,15 de resistência a repulsão.
  Os itens não queimam na lava.

  | Item | Dano | | Peça | Armadura |
  | --- | --- | --- | --- | --- |
  | Espada | 15 | | Capacete | 6 |
  | Pá | 13,5 | | Peitoral | 12 |
  | Picareta | 13 | | Calças | 10 |
  | Machado | 17 | | Botas | 6 |
  | Enxada | 1 | | | |

- As ferramentas usam **Varas de Fibra de Carbono** no lugar dos gravetos: Pó de Carbono, graveto e Pó de Carbono, em
  coluna. O **Pó de Carbono** sai do carvão (ou carvão vegetal) no Triturador e também serve de combustível, como o
  carvão.
- Há também o Bloco de Adamantita.

### Triturador (crusher)

- Mói minérios usando energia: 20 FE/t, 5 segundos por item (2000 FE).
  - Um minério **bruto** (`c:raw_materials/*`) vira **2 pós**; qualquer outro minério (o bloco, `c:ores/*`) vira **1**.
  - O carvão vira Pó de Carbono.
- Funciona com qualquer minério de **qualquer mod** que use as tags comuns, desde que exista o pó (`c:dusts/*`) daquele
  material. Quando vários mods fazem o mesmo pó, o do UCDM vem primeiro, depois o do Minecraft.
- Pós novos, que derretem de volta na fornalha ou no alto-forno: ferro, ouro, cobre, diamante, esmeralda, lápis-lazúli,
  quartzo, fragmento de netherita, megânio e adamantita.
  - O minério de redstone dá a própria redstone (1 por minério).
- Funciona com funis e canos: o minério entra por qualquer lado e o pó sai.
- Receita: lingotes de ferro, pedra de amolar, dois pistões, redstone e um lingote de cobre.
- O painel tem a entrada, uma seta de progresso, a saída e a barra de energia.

### Sons e efeitos das máquinas

- Abrir qualquer máquina faz um clique metálico.
- **Gerador de combustão**: estalos de fogo enquanto queima, um sopro ao acender e um chiado ao apagar.
- **Gerador geotérmico**: borbulhas de lava e chamas pequenas na frente.
- **Gerador de fusão**: zumbido, faíscas e partículas de luz, e o som de ligar e desligar de um sinalizador.
- **Bateria**: cada marca do medidor toca um sino de ametista, mais agudo conforme enche; vazia, ela desliga. Com carga,
  soltam faíscas dos terminais e, cheia, ela brilha.
- **Computador**: som ao ligar e ao desligar, a tela brilha e um sino toca quando chegam dados novos de um terminal.
- **Triturador**: ronco de motor, o som da pedra de amolar e o pó do minério voando enquanto mói, um estalo ao
  terminar cada item e fumaça no topo.

### JEI (Just Enough Items)

O mod funciona sem o JEI. Com ele instalado, aparecem:

- uma categoria **Triturador** com todas as receitas que o triturador conhece, inclusive as de minérios de outros mods,
  e o botão "+" que passa o minério do inventário para a máquina;
- uma categoria **Energia UCDM** com uma página por máquina (os três geradores, a bateria, o triturador, o computador e o
  terminal) dizendo quanto gera, consome e armazena;
- os combustíveis do gerador de combustão (a categoria de combustíveis do JEI);
- áreas clicáveis no painel das máquinas: a barra de energia abre a Energia UCDM, a seta do triturador abre as receitas
  dele e a chama do gerador abre os combustíveis;
- páginas de informação dos minérios novos, da vara de fibra de carbono e do triturador.

O computador e o terminal usam a tela de navegador do banco de dados, que não é um painel de inventário. Por isso o JEI
não aparece por cima dela.

### Texturas e testes

- As texturas saem das texturas do próprio Minecraft:
  - megânio: as de diamante em verde-limão;
  - adamantita: as de netherita em azul-marinho, com o cabo das ferramentas todo preto, sem os detalhes da netherita;
  - pós: o pó de pedra luminosa tingido para cada material.
- O script é `Recursos/update1/gerar_texturas.py`, e as texturas do triturador estão em
  `Recursos/tech/gerar_texturas.py`.
- Tags comuns para tudo: `c:ores/*`, `c:gems/meganium`, `c:ingots/adamantite`, `c:raw_materials/adamantite`,
  `c:dusts/*`, `c:storage_blocks/*`, `c:rods/carbon_fiber`, além das tags de ferramentas, armaduras, sinalizador e
  ferramenta mínima.
- 5 gametests novos (`UpdateOneGameTests`):
  - dano, durabilidade, eficiência e armadura de cada peça;
  - quem minera o quê;
  - as regras do triturador e o derretimento dos pós;
  - o triturador funcionando com energia e com canos;
  - o registro dos minérios no mundo.

## Ajustes — versão 0.5.2

- **Arkarnis** um pouco menor: passou a ter 1,7 vez o tamanho do modelo antigo (antes, o dobro), com caixa de colisão de
  1,9 × 3,9 blocos.
- **Terrashark**:
  - A ponta da cauda (as duas nadadeiras) encostava no resto da cauda só por uma quina e parecia solta. As nadadeiras
    foram puxadas 1,5 px para a frente e agora saem de dentro da cauda.
  - Saiu a animação de abrir e fechar a boca no ataque e no bote, já que o focinho não é uma mandíbula separada. Na
    mordida, ele dá uma estocada com o corpo.
- **Bananeira**:
  - As folhas das pontas sumiam porque a folha caída na ponta de cada fronde encostava na anterior só pela quina e não
    contava como ligada ao tronco. Agora ela fica logo abaixo da última folha, face com face.
  - Além disso, as folhas recém-criadas calculam a distância até o tronco na hora, então nenhuma folha da copa murcha
    (há um gametest para isso). Bananeiras que já cresceram antes desta versão podem perder as folhas soltas.
  - **Texturas novas** do tronco e das folhas, feitas a partir das texturas do Minecraft (`Recursos/monster3/texturas_bananeira.py`):
    - o tronco é a casca do tronco da selva recolorida em verde fibroso, com duas faixas marrons de bainha seca;
    - o topo do tronco tem os anéis do tronco da selva em verde claro;
    - as folhas são as da selva tingidas de um verde-banana fixo, que não muda com o bioma.
- **Dryoskel** não invoca mais monstros que ele não consegue controlar:
  - os que têm "cérebro" próprio (piglins, piglins brutos, hoglins, zoglins, breezes…), que ignoravam a presa indicada;
  - os imunes a efeitos (os drones do Nexus Drake), que não recebiam a marca de controle.
  - Isso também deixa estável o gametest de invocação, que falhava de vez em quando. Agora ele confere todos os
    invocados, e não só o primeiro.

## Ajustes da Monster Update III — versão 0.5.1

- **Tamanhos**: o **MM** e o **Terrashark** agora também são desenhados com o **dobro** do tamanho do modelo, com as
  caixas de colisão acompanhando (MM 2,4 × 3,4 blocos; Terrashark 2,8 × 2,2). O **Arvoris** ficou menor: 70% do modelo antigo
  (0,8 × 1,8 blocos), e os filhotes, metade disso.
- **Bananossauro sentado**: ele sentava no ar, com as pernas esticadas para a frente e os braços entrando no chão. Agora
  senta como uma ave chocando: barriga e cauda apoiadas na areia, pernas dobradas para trás junto ao corpo, peito
  erguido e as mãos apoiadas no chão à frente. A pose foi conferida para nenhuma parte atravessar o chão.
- **Bananossauro nadando**: animação própria de nado, como a de um crocodilo. As pernas batem para trás alternadas, as
  mãos ficam recolhidas junto ao peito, a cauda ondula de um lado para o outro e o focinho fica para fora da água. Deixa
  uma esteira de respingos (ou bolhas, submerso) atrás da cauda.
- **Arvoris** com voz mais grotesca: grunhidos roucos e molhados (de zoglin e hoglin) no lugar dos sons de raposa. Quando
  está escondido, só uma fungada baixa o denuncia. O salto de emboscada solta um urro, e o nascimento de um filhote faz
  um som viscoso.
- **Flighter dorme no teto das cavernas**: voar cansa (cerca de 3 minutos de voo, e cada rasante cansa três vezes mais).
  - Cansado e sem presa, ele procura um teto de pedra escuro por perto, sem céu e sem folhas, com espaço para se
    pendurar.
  - Dorme agarrado de barriga para cima contra a rocha, com as asas dobradas como um leque, respirando devagar e
    soltando letras "Z".
  - Dorme de 1 a 3 minutos e recupera o fôlego. Acorda se for ferido, se alguém passar logo embaixo sem estar agachado
    ou se o teto sumir.
- **Tags comuns** (`c:`) para a compatibilidade com outros mods:

  | Tag | Itens |
  | --- | --- |
  | `c:foods` | repolho, abacaxi, banana, laranja, chiclete, panqueca |
  | `c:foods/fruit` | abacaxi, banana, laranja |
  | `c:foods/vegetable` | repolho |
  | `c:foods/candy` | chiclete |
  | `c:drinks`, `c:drinks/juice` | suco de laranja |
  | `c:crops` (`/cabbage`, `/pineapple`, `/banana`) | repolho, abacaxi, banana |
  | `c:ingots` (`/sauron`) | Lingote de Sauron |
  | `c:gems` (`/gaia`, `/rust`) | Jóia de Gaia, Jóia da Ferrugem |
  | `c:tools/melee_weapon` | Espada Enferrujada, Lâmina da Extinção, Adaga de Chupacabra |
  | `c:armors` | armadura de Sauron |
  | `c:stones` / `c:sands` (item e bloco) | pedra de Mothok / areia de Mothok |
  | `minecraft:axes` | Machado de Panqueca |

- Gametests: tamanhos novos e um teste do Flighter cansado (dorme no teto de uma sala escura e não num teto ao ar livre,
  fica encostado na rocha e acorda ao ser ferido).

## Monster Update III — versão 0.5.0

Seis criaturas novas, feitas com os modelos do Blockbench enviados pelo autor (`Recursos/monster3/modelos`). As texturas
foram melhoradas a partir das originais, face por face e sem mover nenhuma UV: sombreamento, bordas e um material próprio
para cada bicho. O script é `Recursos/monster3/melhorar_texturas.py`, e as originais ficam em
`Recursos/monster3/originais`. Cada ação e habilidade tem animação e efeitos próprios. O Arkarnis e o Bananossauro são
desenhados com o **dobro** do tamanho do modelo, e as caixas de colisão acompanham (o Arkarnis com 1,7 vez desde a 0.5.2, o Bananossauro com 2,8 vezes desde a
0.18.0).

| Mob | Vida | Dano | Velocidade | Onde nasce |
| --- | --- | --- | --- | --- |
| Arkarnis | 80 | 12 | 0,43 | Planícies e pradarias, à noite |
| Arvoris | 40 | 8 | 0,45 | Florestas, bosques e selvas (0.93.0), à noite, em bandos de até 4 |
| MM | 50 | 10 | 0,3 | Planícies, biomas frios e quentes |
| Bananossauro | 150 | 20 | 0,3 | Praias e litorais |
| Terrashark | 50 | 12 | 0,35 | Praias, litorais e planícies, à noite |
| Flighter | 50 | 9 | voa | Planícies à noite e cavernas escuras |

Todos sobem degraus de um bloco.

> O Arkarnis foi refeito na 0.92.0: veja [Arkarnis refeito](#arkarnis-refeito--versão-0920).

- **Arkarnis**: caça devagar e com calma, **translúcido** (nunca invisível), e por isso os animais não fogem dele. Visto
  às claras, os animais por perto fogem correndo. De 8 a 20 blocos da presa ele agacha e dá uma **investida sônica**
  (estrondo, rastro de nuvem), que desfaz a translucidez por alguns segundos. A mordida aplica **Murchar II e
  Fraqueza II**. É imune a veneno e murchar, e os olhos vermelhos continuam acesos quando ele está translúcido. Derruba
  carne podre, ossos e **Pele de Arkarnis** (1 pele vira 2 couros).
- **Arvoris** (refeito na 0.93.0: veja [Arvoris refeito](#arvoris-refeito--versão-0930)): se esconde agachado na vegetação, camuflado. Quando a presa chega a 14 blocos, dá um **salto de emboscada**
  bem alto, com uma explosão de folhas. Também tem uma investida curta. Caça em bando e todos defendem quem for atacado.
  Tem **medo absoluto do Arkarnis**: foge dele e nunca o ataca. É imune a dano de queda.
  - **Só os filhotes podem ser domesticados**, com **frango cru**. Domesticado, segue, senta ou patrulha (agachar + mão
    vazia) e ataca quem o dono atacar ou quem atacar o dono.
  - Não se reproduz com comida: depois de uma caça, há **15%** de chance de nascer um filhote.
  - Derruba carne podre, ossos e uma muda de árvore aleatória.
- **MM**: ataca **tudo o que não for MM**, inclusive outros monstros.
  - **Abraço Mortal**: agarra a vítima, aperta por 2 s e a esmaga no fim. Os braços envolvem a vítima, saem corações e
    o golpe final solta faíscas.
  - Depois de 3 a 5 mortes, senta e **dorme de 2 a 3 minutos** (letras "Z", ronco) e recupera vida. Acorda na hora se
    for ferido.
  - Derruba açúcar, **Chiclete** (comida que dá Velocidade) e às vezes um frasco de mel.
- **Bananossauro**: preguiçoso.
  - Refeito na 0.84.0 (veja a seção dela).
  - Passa boa parte do tempo **sentado na beira da praia, virado para o mar**. Caça animais de vez em quando e só ataca
    jogadores se for provocado; nesse caso ruge.
  - Regenera **5 de vida por segundo**. **Pegar fogo suprime a regeneração** enquanto ele queima e por 5 s depois
    (sai fumaça no lugar das partículas de cura).
  - É imune a todos os efeitos de poção e nada tão rápido quanto anda.
  - **Varrida de Cauda**: gira o corpo inteiro e arremessa quem estiver em volta.
  - Derruba **bananas** e **mudas de bananeira**.
- **Terrashark**: tubarão anfíbio de quatro patas.
  - Refeito na 0.75.0 (veja a seção dela).
  - Nada tão rápido quanto anda, não se afoga e não é levado por correntezas.
  - **Bote**: salta de mandíbulas abertas, levantando areia em terra ou bolhas na água.
  - **Frenesi de Sangue**: fica mais rápido quando a presa está abaixo da metade da vida.
  - Derruba bacalhau ou salmão e, às vezes, um **diamante** (5%, mais com Pilhagem).
- **Flighter** (refeito na 0.88.0; veja a seção dele para o modelo e o combate atuais): voa em círculos sobre a presa e dá **rasantes** rápidos.
  - Durante o rasante, inclina o corpo, recolhe as asas e deixa um rastro de vento.
  - Roubo de vida: **20%** do dano que causa vira cura, com um rastro vermelho saindo da vítima (é da família do
    Chupacabra).
  - As asas batem em três segmentos e os olhos brilham.
  - Derruba carne podre, ossos e às vezes **Fragmento de Asa de Flighter**, usado nas poções:

  | Base | Ingrediente | Resultado |
  | --- | --- | --- |
  | Estranha | Fragmento de asa | **Poção de Levitação** (10 s) |
  | Levitação | Redstone | Levitação longa (30 s) |
  | Grossa | Fragmento de asa | Poção de Queda Lenta |

### Bananeira

- A **Muda de Bananeira** pode ser plantada em grama, terra ou areia. Ela cresce em dois passos, como as mudas vanilla,
  e aceita farinha de osso.
- Quando cresce, vira uma bananeira:
  - um tronco de 6 a 9 blocos (desde a 0.32.0; o **Tronco de Bananeira** conta como tronco e vira tábuas de bananeira);
  - **folhas largas** que se desfazem como folhas normais e às vezes dão mudas;
  - **1 ou 2 cachos** pendurados embaixo das folhas.
- O **cacho** vai de um botão verde a bananas maduras (4 estágios). Clicar num cacho maduro colhe 3 a 5 bananas e ele
  começa a crescer de novo.
- A banana, a muda e as folhas entram no compostor.

### Outras mudanças

- **Guia de Campo**: agora tem 16 criaturas. O índice foi dividido em duas páginas duplas, e cada criatura nova tem sua
  conquista.
- **Banco de Dados da Fundação UCDM**: tem as 6 fichas novas, com 30 espécimes no total.
- **Correção**: o texto "Ficha gerada pelo Banco de Dados…" no fim das fichas saía da tela do terminal. Agora quebra a
  linha dentro da página. O mesmo vale para as linhas de progresso, energia e a dica da página inicial, no computador e
  no terminal.
- Os modelos Java foram gerados a partir dos `.bbmodel`, com algumas peças separadas em ossos próprios para poderem ser
  animadas: caudas articuladas, a mandíbula do Terrashark e as asas do Flighter em três segmentos. A posição de cada
  cubo foi conferida contra o Blockbench.
- Os ovos geradores, os itens e os blocos da bananeira são gerados por `Recursos/monster3/gerar_itens.py`.
- 9 gametests novos (`MonsterUpdate3GameTests`): atributos, mordida do Arkarnis, espreita, domesticação/nascimento/medo
  do Arvoris, abraço e sono do MM, regeneração e fogo do Bananossauro, roubo de vida do Flighter, bananeira e poções.

## Ajustes da Tech Update — versão 0.4.1

- **Mais criaturas pelo mundo**: os mobs do mod que não são chefes nascem com bem mais frequência (os chefes não mudaram).

  | Mob | Peso de spawn antes → agora | Grupo |
  | --- | --- | --- |
  | Repolhiso | 16 → 40 | 2–4 |
  | Koko Seko | 10 → 30 | 2–4 |
  | Abacaxitos | 12 → 30 | 2–4 |
  | Chupacabra | 20 → 60 | 1–2 |
  | Harker | 10 → 30 | 1 alcateia (4 a 6) |
  | Grim Lurker | 8 → 30 | 1 |
  | Jumpy Lurker | 14 → 45 | 2–3 |
  | Pancake | 10 → 40 | 1–2 |
  | Sukito | 12 → 45 | 2–3 |
  | Bogaras | 6 → 25 | 1–2 |

- **Plantações**:
  - O **repolho** do Repolhiso é plantado em terra arada, como cenoura. Cresce em 8 estágios até virar uma cabeça
    redonda, e um pé maduro dá de 1 a 4 repolhos (mais com Fortuna).
  - O **abacaxi** do Abacaxitos, plantado em terra arada, vira uma **Bromélia de Abacaxi**: a roseta de folhas
    espinhosas cresce, floresce e amadurece um abacaxi dourado no centro, na metade da velocidade das outras
    plantações. Clicar numa bromélia madura colhe 1 ou 2 abacaxis e a planta continua lá para dar fruto de novo.
    Quebrada, devolve o abacaxi (mais o fruto, se madura).
  - Os dois aceitam farinha de osso e o Fertilizante, entram no compostor e os aldeões fazendeiros também plantam.
    As texturas são geradas por `Recursos/crops/gerar_texturas.py`.
- **Painel dos geradores e da bateria**: a barra de energia descia por cima do texto "Inventário". Agora termina antes
  dele, e a chama do combustível fica ao lado do espaço do combustível, sem cobrir o texto de geração.
- **Computador Vortex**: o monitor passa da altura do bloco, e as faces sem coordenadas de textura definidas liam
  pedaços de outras texturas do jogo. Agora todas as faces têm coordenadas certas e a tela mostra o código inteiro.

## Tech Update — versão 0.4.0

A Fundação UCDM chegou com tecnologia: energia **FE/RF**, uma câmera de campo, o computador da UCDM com o banco de
dados de espécimes e o terminal portátil. Tudo fica na nova aba do Criativo **UCDM — Tecnologia**.

### Análise de espécimes (Guia de Campo)

O **Guia de Campo** continua sendo o bestiário do começo do jogo: o jogador ganha um ao entrar no mundo pela primeira
vez e ele também tem receita (livro, pena e sementes). Agora ele traz as informações de forma resumida, e cada página
se completa em **três etapas**:

| Etapa | Como | O que libera |
| --- | --- | --- |
| Visto | Chegar perto (16 blocos, com visão livre) | Nome, desenho, disposição, comportamento e habitat |
| Foto | Fotografar com a **Câmera de Campo** | Vida, dano, velocidade e perigo |
| Abate | Matar um (o próprio jogador, suas flechas ou seus bichos domesticados) | Dieta, habilidades, drops e a dica |

As páginas mostram o que falta (✔/✘ no topo e três pontinhos no índice), e cada etapa nova mostra um aviso. Completar
as três etapas de todas as espécies concede a conquista **Estudo de Campo Completo**. As etapas ficam nos dados
persistentes do jogador e sobrevivem à morte.

### Câmera de Campo

- Receita: `CRC` / `CGC` (C: lingote de cobre, R: redstone, G: painel de vidro).
- Clique direito tira uma foto (1 s de recarga) e gasta **1 papel** (de graça no Criativo). Sem papel, não há foto.
- A foto registra **todos os mobs do mod visíveis no quadro**: até 48 blocos, dentro de 35° em volta da mira e sem
  blocos no caminho (um pedaço visível de um chefe grande já conta). O mais perto vem primeiro.
- Sai uma **Fotografia** com a análise: o tooltip lista cada espécie com a quantidade ("2× Harker"), e o clique direito
  abre a foto com os mobs desenhados e a lista completa ao lado.
- Fotografar uma criatura do Guia de Campo libera a etapa **Foto**.

### Energia

As máquinas usam **FE** (Forge Energy, compatível com RF e com cabos de outros mods). Os geradores entregam energia a
todo bloco vizinho que aceite energia; a bateria entrega a todo vizinho que não seja outra bateria nem um gerador.
Todos podem ser puxados por cabos de outros mods. O supercomputador dos laboratórios Vortex também aceita essa energia.

| Bloco | Como gera | Geração | Capacidade | Saída máxima | Receita |
| --- | --- | --- | --- | --- | --- |
| Gerador a Combustão (tier 1) | Queima qualquer combustível de fornalha (o balde de lava devolve o balde) | 40 FE/t | 100.000 FE | 200 FE/t | `III` / `IFI` / `CRC` (ferro, fornalha, cobre, redstone) |
| Gerador Geotérmico (tier 2) | Sem combustível: 30 FE/t por lava encostada e 8 FE/t por bloco de magma, fogo ou fogueira acesa | até 180 FE/t | 400.000 FE | 800 FE/t | `CMC` / `IGI` / `CBC` (bloco de cobre, magma, ferro, gerador a combustão, alto-forno) |
| Gerador de Fusão (tier 3) | Um núcleo de Electronite contido, sem combustível | 6.000 FE/t (400 até a 0.36) | 20.000.000 FE | 16.000 FE/t | `DED` / `NGN` / `DRD` (diamante, CPU de Electronite, netherita, gerador geotérmico, bloco de redstone) |
| Bateria UCDM | Guarda e repassa | — | 1.000.000 FE | 4.000 FE/t (entrada e saída) | `ICI` / `RBR` / `ICI` (ferro, cobre, redstone, bloco de redstone) |

- Clicar num gerador ou na bateria abre o painel com a barra de energia e o que a máquina está fazendo. O gerador a
  combustão tem o espaço do combustível; a bateria tem o **carregador**. Funis também colocam combustível e itens.
- A **bateria carrega o Terminal UCDM** (ou qualquer item com energia FE) no carregador. Clicar na bateria segurando o
  terminal já o coloca no carregador.
- **A bateria guarda a energia depois de quebrada**: o item mostra a carga na barra e no tooltip, e ao colocá-la de
  novo a carga volta. A lateral mostra o nível (0 a 4 células) e um comparador lê a carga.
- O gerador acende a frente enquanto gera (fumaça e chamas, lava ou faíscas).

### Computador UCDM e o Banco de Dados da Fundação

- Receita: `IGI` / `RDR` / `IKI` (ferro, painel de vidro, redstone, diamante, comparador).
- Precisa de energia: gasta **5 FE/t** e guarda 200.000 FE (recebe até 2.000 FE/t). Encoste uma bateria carregada ou
  um gerador. Sem energia, a tela apaga e o banco de dados mostra a página "Sem energia".
- Clicar no computador abre o **Banco de Dados da Fundação UCDM**, com cara de navegador:
  - **abas** (botão "+", "×", Ctrl+T, Ctrl+W, Ctrl+Tab), voltar/avançar/recarregar/início (Alt+setas, Backspace, F5);
  - **barra de endereço** (`ucdm://banco-de-dados/bogaras`), que também aceita o nome de um mob ou uma busca;
  - **barra lateral** com todos os 24 espécimes (criaturas, chefes e lacaios);
  - cada ficha tem resumo, **ficha técnica** com os atributos reais (vida, dano, armadura, velocidade, resistência
    a repulsão, tamanho e ameaça de 0 a 10), origem e habitat (ou como invocar), comportamento, habilidades, passivas
    e defesas, drops, como enfrentar e as **conexões** com monstros parecidos, em links (Ctrl+clique ou o botão do
    meio abre em nova aba).
- O banco de dados cobre **100% dos mobs do mod**: as 10 criaturas, os 13 chefes e o Drone do Nexus. Uma ficha só abre
  depois que o espécime é analisado pelo terminal; antes disso aparece como "Registro bloqueado".
- Analisar todos os espécimes num computador concede a conquista **Arquivista da Fundação**.

### Terminal UCDM

- Receita: `IGI` / `ECE` / `IRI` (ferro, painel de vidro, pérola do Ender, Câmera de Campo, redstone).
- **Shift + clique direito no computador** vincula o terminal a ele.
- Segurando o terminal vinculado e carregado, a **câmera de análise** lê qualquer mob do mod para o qual o jogador
  olhar, a até **64 blocos** (blocos no caminho bloqueiam): a tela mostra nome, classe, vida atual, armadura, dano,
  distância, ameaça e se ele já está no banco de dados. Cada espécie nova custa 250 FE e é registrada na hora.
- A análise vai para o terminal e é enviada ao computador vinculado quando ele está carregado e com energia (na hora
  ou, depois, a cada segundo); o terminal também recebe tudo o que o computador já tem.
- Clique direito abre a **versão compacta** do banco de dados (uma aba, sem barra lateral).
- Guarda 100.000 FE e gasta 1 FE/t enquanto está na mão. Recarrega no carregador da bateria (até 2.000 FE/t).

### Notas técnicas

- Código novo no pacote `tech` (`TechContent` registra blocos, itens, componentes, menus e a aba).
- Componentes de item: `ucdm:energy`, `ucdm:terminal_link`, `ucdm:database` e `ucdm:photo`.
- As texturas (blocos e itens, 16×16) são geradas por `Recursos/tech/gerar_texturas.py` e copiadas no build.
- O pacote de rede do Guia de Campo mudou (agora leva as três etapas): o protocolo passou para a versão 11, então
  cliente e servidor precisam do mesmo JAR.
- 9 gametests novos (`TechUpdateGameTests`): combustão carregando a bateria, geotérmico com lava, fusão ligando o
  computador, bateria guardando a carga, carregador do terminal, análise do terminal (alcance, paredes, envio ao
  computador sem e com energia), foto da câmera (quadro, paredes, papel, Guia de Campo), etapa de abate e o catálogo
  completo.

## Correção do choque do Bogaras — versão 0.3.3

- O jogo não fecha mais quando o **Bogaras** eletrocuta alguém. O aviso do choque para o cliente usava o evento de
  entidade 63, que o Minecraft trata antes da entidade como som do Sniffer; agora usa o evento 66.

## Correções da Monster Update II — versão 0.3.2

- **Bogaras**:
  - Nada **muito mais rápido** (cerca de 3 vezes: ~12 blocos por segundo perseguindo uma presa).
  - Não parece mais "voar" perto da superfície: ele só nada em água funda (mais de 1,7 bloco), não flutua sozinho
    para cima e, quando as costas chegam à superfície, para de subir. Em água rasa ele anda (vadeando) em vez de nadar.
  - **Sai da água com facilidade**: ao encostar numa margem (na água ou logo acima dela) ele se iça para fora, e quando
    a presa está em terra e o caminho não chega até ela, ele vai direto em sua direção. Também anda mais rápido em água
    rasa.
- **Machado de Panqueca**: textura substituída pela nova enviada pelo autor.

## Ajustes da Monster Update II — versão 0.3.1

- **Bogaras**:
  - A cabeça não se desconecta mais do corpo: agora ela fica presa na ponta do pescoço e acompanha o corpo em todas
    as animações. A mordida só inclina a cabeça, sem empurrá-la para fora do pescoço.
  - **Sons novos** (enviados pelo autor, convertidos para mono para terem posição no espaço): rosnado como som ambiente
    e de dano, e rugido ao escolher uma nova presa (no máximo a cada 10 s) e ao morrer.
  - O brilho bioelétrico saiu do rosto e ficou só no corpo e nas patas.
  - Agora **caça animais marinhos** (peixes, lulas, golfinhos, tartarugas e axolotes), além de animais, aldeões e
    jogadores.
- **Jumpy Lurker**:
  - Faz **"boing"** ao saltar (som enviado pelo autor).
  - A traseira (abdômen) ficou quase preta e lisa, sem os detalhes roxos.
- **Machado de Panqueca**: textura nova, com cara de machado de batalha: duas lâminas de panquecas empilhadas, presas por
  manteiga escorrendo calda, num cabo longo de madeira.
- **Paralisia**: o efeito ganhou ícone próprio (um raio elétrico).

## Monster Update II — versão 0.3.0

Cinco criaturas novas, com os modelos do Blockbench enviados pelo autor, animações e efeitos próprios e texturas
melhoradas a partir das originais. Todas os monstros hostis do mod agora **atacam em bando**.

| Criatura | Comportamento | Vida | Dano | Velocidade | Onde aparece | Drops |
|---|---|---|---|---|---|---|
| **Bogaras** | Hostil (animais, aldeões, jogadores) | 80 | 11 | 0,255 | Rios, praias e pântanos, perto da água, no escuro | Peixes variados, alga marinha, escamas e membranas |
| **Koko Seko** | Pacífico | 4 | — | 0,25 | Savanas, selvas, desertos, badlands e planícies | Fertilizante |
| **Jumpy Lurker** | Hostil (animais, aldeões, jogadores) | 40 | 7 | 0,47 | Planícies e pradarias, à noite | Linha, couro, carne podre, Tendão de Jumpy Lurker (0.89.0) |
| **Pancake** | Hostil (jogadores) | 50 | 9 | 0,3 | Planícies e savanas, no escuro | Panquecas, açúcar |
| **Sukito** | Hostil (jogadores) | 40 | 7 | 0,35 | Biomas frios e planícies, no escuro | Laranja, suco de laranja, açúcar, gelo |

Os hostis sobem degraus de um bloco.

### Habilidades

- **Bogaras** (refeito na 0.71.0 e enfraquecido na 0.95.0, veja as seções dele):
  - É anfíbio: anda em terra e **nada rápido**, ondulando o corpo com as patas recolhidas. Respira debaixo d'água.
  - Guarda **três cargas elétricas**, que recarregam uma a cada 8 s. Morder ou encostar na presa solta uma: **3 de dano e paralisia por 1 s**.
    Dentro d'água o choque atinge **tudo a até 3 blocos** que também esteja na água.
  - Imune a veneno, paralisia e raios.
- **Koko Seko**: anda em saltinhos, foge do perigo, segue quem segura sementes e se reproduz com elas.
- **Jumpy Lurker** (refeito na 0.89.0; veja a seção dele para o modelo e o combate atuais): a versão menor (metade do tamanho) e saltitante do Grim Lurker.
  - Escala paredes, cospe veneno e envenena na mordida.
  - Se **agacha e dá saltos enormes** (4 a 16 blocos) sobre a presa, levantando poeira na decolagem e na queda.
  - Imune a veneno e a dano de queda. Os olhos azuis brilham no escuro.
- **Pancake** (o dobro do tamanho do modelo):
  - Avança **aos pulos**, esticando ao subir e achatando ao cair, entre migalhas.
  - Quando está ferido, **caça um animal e o engole inteiro**, recuperando o dobro da vida dele (inclina, engole e incha).
  - Imune a dano de queda.
- **Sukito**:
  - Refeito na 0.74.0 (veja a seção dela). Mantém **7 a 12 blocos** de distância e **arremessa cubos de gelo**: 5 de dano, lentidão e congelamento.
  - De perto, dá socos de 7 de dano.
  - Imune ao congelamento.

**Ataque em bando:** provocar um monstro hostil do mod (Chupacabra, Grim Lurker, Bogaras, Jumpy Lurker, Pancake ou
Sukito) faz todos os da mesma espécie a até 24 blocos partirem para cima de quem o atacou.

### Itens

| Item | Detalhes |
|---|---|
| Escama de Bogaras (antes Barbatana Elétrica) | Ingrediente de poções (abaixo) |
| Membrana de Bogaras (0.71.0) | Faz as Nadadeiras de Bogaras |
| Couro de Lurker (0.87.0) | Faz as Botas de Lurker e, com o Chifre do Giga Lurker, a trompa (0.104.0) |
| Fragmento de Asa de Flighter (0.88.0) | Faz as Asas de Flighter |
| Tendão de Jumpy Lurker (0.89.0) | Com uma Poção Estranha, prepara a Poção de Salto |
| Bomba de Gelo (0.94.0) | Escama Congelada + bola de neve + pólvora fazem 2; congela e deixa lento tudo a até 3 blocos por 5 s |
| Escama Rosa de Boongalong (0.90.0) | Com uma Poção Estranha, prepara a Poção de Salamandra; também entra na Upscale |
| Fertilizante | Usado numa plantação (ou na terra arada dela), **amadurece de uma vez todas as plantações numa área 3x3**; outras plantas que aceitam farinha de osso recebem uma dose |
| Laranja (0.74.0) | Comida (4 de fome); 3 delas e um frasco de vidro fazem um Suco de Laranja |
| Bife de Shogalla (0.79.0) | Cai do Shogalla (3 a 6), já assado; 12 de fome e Resistência ao Fogo por 1 minuto |
| Glândula de Fogo (0.79.0) | Cai do Shogalla (1); combustível que assa 200 itens |
| Pedaço de Carapaça de Turcrab | Cai do Turcrab (1 a 2); vira a Casquinha (0.78.0) |
| Carne de Turcrab, crua e assada (0.78.0) | Cai do Turcrab (1 a 2); 2 de fome crua, 6 assada |
| Casquinha de Turcrab (0.78.0) | Pedaço de Carapaça + carne assada + alga marinha; 10 de fome, Respiração Aquática e Graça do Golfinho por 2 minutos |
| Pluma de Speedon (0.77.0) | Cai do Speedon (1 a 2); vira a Garrafa de Tempestade |
| Garrafa de Tempestade (0.77.0) | Pluma de Speedon + Fragmento de Raio + garrafa de vidro; chama uma tempestade por 5 minutos |
| Rama de Snakarrot (0.76.0) | Cai do Snakarrot (1 a 2); vira o Caldo de Rama |
| Caldo de Rama (0.76.0) | Rama de Snakarrot + cenoura + tigela; cura veneno e o barra por 2 minutos |
| Fragmento de Diamante (0.75.0) | Cai do Terrashark (1 a 3); quatro deles fazem um diamante |
| Suco de Laranja | Bebida (4 de fome); devolve o frasco de vidro |
| Panqueca | Comida (6 de fome) |
| Machado de Panqueca | Panquecas e gravetos em formato de machado: **11 de dano, 0,9 de velocidade de ataque, 120 de durabilidade**; consertado com panquecas |

**Poções com a escama de Bogaras:**

- Poção Estranha + Escama de Bogaras → **Poção de Paralisia** (10 s).
- Poção Espessa + Escama de Bogaras → Poção de Veneno.
- Paralisia + redstone → Paralisia longa (20 s).
- Paralisia + olho de aranha → **Paralisia Tóxica** (8 s de paralisia e 15 s de Veneno II).
- As versões arremessável, persistente e flecha saem do jeito normal (pólvora, sopro do dragão, flechas).

A **Paralisia** também virou efeito de status: enquanto dura, a criatura não anda, não pula e não ataca corpo a corpo.

### Guia de Campo e conquistas

- As cinco criaturas novas entraram no Guia de Campo, que agora tem **10 páginas**. O índice ficou mais compacto
  para caber todas.
- Nova aba de conquistas **"Guia de Campo"**, com **uma conquista para encontrar cada criatura**, inclusive as cinco
  antigas, e a conquista de completar o guia.
- Quem já tinha encontrado criaturas antes desta versão recebe as conquistas delas ao entrar no mundo.

### Notas técnicas

- Os modelos foram convertidos automaticamente dos `.bbmodel` (`Bogaras`, `Koko Seko`, `Jumpy Lurker`, `Pancake` e
  `Sukito`). As texturas são as originais com sombreamento, ruído, bordas e detalhes de cada criatura, mantendo olhos,
  bocas e o mapeamento UV.
- Os sons usam efeitos vanilla com tom alterado (guardião, galinha, aranha, slime, golem de neve), e o choque do
  Bogaras usa o zap do Electronite.

## Remoção do sistema RPG — versão 0.2.0

Todo o conteúdo do "Big Skill/RPG Update" (versões 0.0.64 a 0.1.1) foi **removido**: classes, níveis e atributos
do jogador, Liberações de Energia Primordial e suas habilidades e efeitos, missões, ouro, ranques, reputação, NPCs
da guilda, acampamentos, monstros alfa e transgressores, níveis das criaturas, adagas e cajados, a aba "UCDM — RPG"
e os comandos `/ucdm rpg`. O mod volta a ser só de chefes e monstros.

Em mundos que já usaram essas versões, as criaturas e itens do RPG (NPCs, golems de pedra, adagas, cajados...)
somem ao carregar o mundo, e os dados de RPG guardados nos jogadores e nas criaturas passam a ser ignorados.

## Regras universais dos chefes — versão 0.0.58

Os chefes seguem uma **hierarquia**, do mais baixo ao mais alto: **Bosses Comuns** (Rocket Tyrant, desde a 0.96.0) →
**Demônios do Pentágono** (Kakareko,
Penasyd, Vankyu, Scathrax, Dryoskel) → **Demônios Primordiais** (Zasworder) → **Anciãos** (Mothok, Lushfiend) →
**Anomalias** (Made In Sauron, Nexus Drake) → **Guardiões Elementares** (Gaia, Electronite, Monochromatic)
→ **Sentinelas Defensores** (nenhum ainda).

- **Dano percentual:** todo acerto de um chefe (corpo a corpo, habilidades e projéteis delas) causa, além do
  dano base, uma **% da vida máxima do alvo**: 0,5% (Bosses Comuns), 1% (Pentágono), 1,5% (Primordiais), 2% (Anciãos), 3%
  (Anomalias), 4% (Guardiões) e 5% (Sentinelas). O extra entra **antes da armadura**, então armadura,
  encantamentos e resistência continuam reduzindo o golpe inteiro.
- **Teto de dano (anti-oneshot):** um chefe nunca perde mais de **3% da própria vida máxima por golpe**
  (depois da armadura), não importa a arma ou o atacante. `/kill` continua funcionando. Desde a **0.39.0**,
  qualquer arma ou ferramenta do UCDM (e os projéteis do mod) passa por cima do teto, e a **Transcendência
  Cósmica** do Químico U faz o mesmo para qualquer arma (veja "Chemical U Update").
- **Hierarquia:** um chefe **não** soma o dano percentual contra um chefe acima dele, e o teto **não** protege
  um chefe de golpes de um chefe acima dele. Ou seja, demônios não causam dano extra em Anciãos para cima,
  mas Anciãos para cima causam dano extra nos demônios e podem derrubá-los de uma vez. Entre chefes da mesma
  camada, valem as duas regras.
- Tudo é configurável em `ucdm-bosses.toml`, seção `universal_rules` (`enabled`, `percent_damage.<camada>` e
  `damage_cap_percent`). As passivas de Adaptação de Made In Sauron e Mothok continuam como antes.

## Ajustes — versão 0.0.58

- **Guia de Campo:** os medidores de velocidade e perigo ficam numa linha própria, embaixo do valor, e não
  são mais cobertos por textos longos como "Muito rápido".
- **Espada do Harker:** agora fica **deitada** na boca (na horizontal), segurada pelo cabo, com a lâmina para o lado.
- **Montaria do Harker:** o jogador senta em cima das costas (mais alto e um pouco atrás dos ombros) em vez de
  ficar com parte do corpo dentro dele.
- **Mais criaturas:** pesos de surgimento maiores (Repolhiso 16, Abacaxitos 12, Chupacabra 20, Harker 10,
  Grim Lurker 8).
- **Alcance maior:** as cinco criaturas são vistas de mais longe (16 chunks) e enxergam/caçam alvos mais
  distantes (Chupacabra e Harker 48 blocos, Grim Lurker 64, Abacaxitos 32).
- **Lanças de Penasyd:** ao invocar as lanças, os braços de cima sobem em "V" ao lado da cabeça e os de baixo
  abrem para os lados; os arremessos passam abaixo do rosto, sem atravessar a cabeça.

## Ajustes — versão 0.0.57

- **Rosto do Abacaxitos:** a face da frente agora tem a mesma textura de losangos do resto do corpo (antes
  ficava lisa e num amarelo mais claro), mantendo os olhos e a boca.
- **Animações sem tremor (Harker e Grim Lurker):** a frequência da passada mudava junto com a velocidade e
  fazia as pernas saltarem de posição a cada quadro. Agora cada passo tem frequência fixa; o Grim Lurker mistura
  por peso a passada e a escalada (a escalada também espera 3 ticks encostado na parede para mudar de pose, sem
  piscar), e as garras flexionam suavemente em vez de dar espasmos. O Harker senta e levanta numa transição de
  meio segundo, e quem assiste a um duelo não fica sentando e levantando na borda do lugar.
- **Sons:** o Grim Lurker tem um rosnado próprio (`grim_lurker_ambient1/2.ogg`, feitos a partir dos áudios
  enviados: mono, ~4 semitons mais grave, sem o chiado agudo e com volume controlado). A Chupacabra usa o
  grunhido do zoglin como som ambiente e o grito do ravager ao se ferir, ambos mais graves.

## Monster Update — versão 0.0.56

Cinco criaturas novas, com modelos do Blockbench (`Recursos/*.bbmodel`), texturas refinadas a
partir das originais (sombreamento por face, contornos, granulação e padrões próprios: losangos do
abacaxi, nervuras do repolho, pelo, escamas) e **animações cartunescas feitas em código**: cada modelo
fica dentro de um pivô no chão que estica e achata (*squash & stretch*), e os ataques têm
antecipação, golpe e recuperação. Todas têm ovo gerador próprio e ficam na nova aba do Criativo
**UCDM — Monstros**.

| Criatura | Postura | Vida | Dano | Velocidade | Onde aparece | Derruba |
| --- | --- | --- | --- | --- | --- | --- |
| Repolhiso | Pacífico | 4 | — | 0,4 | Planícies e florestas (grupos de 2 a 4) | Repolho |
| Abacaxitos | Neutro | 10 | 4 | 0,3 | Planícies e savanas (2 a 3) | Abacaxi (1–2) |
| Chupacabra (refeito na 0.70.0) | Hostil | 40 | 7 | 0,4 (sobe 1 bloco) | Cavernas em qualquer lugar; planícies e florestas à noite | Carne podre, ossos e Presa de Chupacabra |
| Harker (refeito na 0.81.0) | Hostil (domesticável) | 50 | 7 | 0,37 (sobe 1 bloco) | Taigas e planícies à noite, em alcateias de 4 a 6 | Osso, couro e carne podre; Presa do Alfa (só o alfa) |
| Grim Lurker | Hostil | 100 | 14 | 0,45 (sobe 1 bloco) | Planícies e pradarias à noite | Linha, couro e carne podre |

- **Repolhiso:** saltita, inclina a cabeça e abana as folhinhas; foge quando atacado. Qualquer
  semente (tag `c:seeds`) o atrai e faz dois se reproduzirem.
- **Abacaxitos:** anda gingando como um pinguim. Ignora você até ser provocado: aí **todos os
  abacaxis adultos num raio de 16 blocos** atacam o agressor juntos, de coroa arrepiada, com cabeçadas.
  Também se reproduz com qualquer semente.
- **Chupacabra:** espreita agachado e dá **botes saltados**; ataca animais, aldeões e jogadores (não
  os vegetais nem Harkers). **Rouba 50% do dano que causa** como vida, só de quem tem sangue (detalhes na 0.70.0).
- **Presa de Chupacabra → Adaga de Chupacabra** (receita: presa sobre graveto): **5 de dano**,
  **velocidade de ataque 2**, **100 de durabilidade**, conserta com presas e também **rouba 50% do
  dano** causado. Conta como espada (tag `minecraft:swords`).
- **Harker** (detalhes na 0.81.0)**:** lobo enorme que caça em **alcateias de 4 a 6** (o alfa surge e traz o resto). O **alfa**
  é desenhado ~18% maior e os outros o seguem e caçam o que ele caçar. Quando o alfa morre (ou, de vez
  em quando, quando um membro saudável o desafia), os dois mais fortes **duelam** pelo título: a briga
  nunca é até a morte (o perdedor se rende com ~35% da vida), e o resto **senta em roda e assiste**,
  sem caçar ninguém. Um ataque de fora interrompe o duelo e a alcateia toda revida.
  - **Domesticar:** dê **MUITA carne crua** (tag `c:foods/raw_meat`, 15 a 25 pedaços; cada pedaço o
    acalma por 4 s). Domesticado: **mão vazia** monta (com pulo carregado, como cavalo);
    **agachar + mão vazia** troca a tarefa entre **Seguir** (segue e protege o dono), **Patrulhar**
    (guarda a área onde recebeu a ordem, num raio de 16 blocos, eliminando criaturas hostis, menos
    creepers) e **Sentar**. Carne crua o cura e, com a vida cheia, o reproduz (os filhotes já nascem
    do mesmo dono).
  - **Espadas:** clique com **qualquer espada** para ele carregá-la **de lado na boca** (a anterior
    volta para você); o dano da espada soma à mordida e o ataque vira um corte lateral com a cabeça.
    **Tesoura** devolve a espada. A espada cai inteira se ele morrer.
- **Grim Lurker** (refeito na 0.87.0; veja a seção dele para o modelo e o combate atuais): criatura de quatro pernas de aranha e braços de louva-a-deus. **Escala paredes**,
  **cospe veneno** (5 a 20 blocos, recarga de 4–6 s: 6 de dano + Veneno II por 8 s), **envenena a cada
  mordida** e é **imune a veneno**.

### Guia de Campo de UCDM

Quem entra num mundo pela primeira vez recebe o **Guia de Campo de UCDM** (`ucdm:field_guide`; receita:
livro + pena + qualquer semente). É um caderno de naturalista com capa de couro verde aberto em duas
páginas: o **índice** (clique numa criatura) e uma página dupla por criatura, com o **modelo 3D
estático** num quadro, o nome científico de brincadeira, a **postura** (Pacífico/Neutro/Hostil),
**vida** (em pontos e corações), **dano**, **velocidade** em categorias (**Lento** abaixo de 0,32,
**Rápido** até 0,39, **Muito rápido** até 0,44 e **Supersônico** a partir de 0,45) e um medidor de
**perigo**; à direita, **comportamento**, **dieta**, **habitat**, **habilidades**, os **drops** (com
o ícone e a dica do item) e uma dica de campo. Os números vêm dos atributos reais das criaturas.
Setas, Page Up/Page Down, Home ou os botões viram as páginas.

#### Descobertas e conquista — versão 0.0.63

- **Entradas bloqueadas:** cada criatura só ganha página depois que o jogador a **encontra
  pessoalmente** — a até **16 blocos** e com linha de visão. Antes disso, o índice mostra **"???"**,
  "Ainda não encontrada" e um quadro vazio no lugar do ovo, e a entrada não pode ser aberta. O
  índice também mostra quantas foram descobertas (ex.: **3/5**). As descobertas ficam nos dados
  persistentes do jogador (sobrevivem à morte), e mundos antigos começam com o guia vazio.
- **Toast:** ao descobrir uma espécie, aparece no canto superior da tela a notificação **"Nova
  entrada no guia!"** com o ovo e o nome da criatura, junto com o som de virar página.
- **Conquista "Naturalista de Campo"** (`ucdm:field_guide_complete`, desafio, 100 XP, na aba
  Agricultura): encontre todas as espécies do Guia de Campo.

### Chefes ignoram a vida aquática — versão 0.0.63

Os chefes **não caçam mais animais aquáticos/marinhos** (peixes, lulas, golfinhos, axolotes,
tartarugas, guardiões e outros da tag `minecraft:aquatic`), que os deixavam presos em rios e lagos.
Seus ataques em área também não os atingem. A exceção é a criatura que **atacar o chefe primeiro**:
essa ele pode revidar.

## Ajustes — versão 0.0.56

- **Reputação natural vertical:** com o inventário aberto, a barra agora fica **em pé, à esquerda do
  painel** (à esquerda do livro de receitas, se ele estiver aberto), enchendo de baixo para cima do
  amarelo ao verde, com o rótulo escrito ao longo dela e a porcentagem em cima.
- **Mothok volta a dormir:** depois de **30 s sem nenhum alvo disponível**, ele dorme — no covil, se
  conseguiu voltar, ou onde estiver (que vira o covil novo).
- **Barras de Mothok e Vankyu:** só aparecem **depois que eles são provocados**; enquanto estão
  ociosos ou dormindo, ficam escondidas (e somem 5 s depois que perdem o alvo).
- **Localizar cavernas:** operadores (nível 2) usam **`/ucdm locate mothok_cave`** e
  **`/ucdm locate vankyu_cave`** para ver as três cavernas mais próximas (até ~15 000 blocos), com
  coordenadas clicáveis. As posições vêm das mesmas regras da geração do mundo, sem carregar chunks.
- **Caverna de Mothok:** chão só de Areia de Mothok, paredes só de Pedra de Mothok; os blocos refinados
  ficam só nas ruínas.
- **Golpe Glacial de Vankyu:** veja a tabela de habilidades de Vankyu.
- **Zasworder emerge:** invocado pelo ritual, ele não aparece mais do nada. Era por um portal no chão;
  desde a 0.55.0 ele sai de dentro do Golem de Ferro enferrujado, em 4 s, intocável enquanto sai.
- **Penasyd:** textura refinada (estratos de areia, granulação e pontinhos de ouro; membros de carvão
  polido); **lança de ouro remodelada** (pomo de rubi, haste com anéis e empunhadura de couro, colar com
  gema, guarda alada e lâmina em folha com nervura) com textura nova; **animações para todas as
  habilidades** (Tempestade de Areia com torção e varrida, Lanças com braços erguidos e um arremesso por
  lança, carga do Feixe Dourado, mergulho e explosão do Verme de Areia, giro da Teia da Ganância e o
  banquete da Ganância) e um **ataque novo** com antecipação e acompanhamento, além de movimento
  secundário na cauda e na cabeça.
- **Monochromatic:** textura refinada, com brilho perolado iridescente no corpo de luz e cristais
  facetados nos espinhos coloridos.

## Ajustes — versão 0.0.55

- **Ovos geradores com a cor certa:** o Minecraft tingia o desenho de cada ovo com a cor antiga do
  ovo vanilla, deixando todos escuros. A tinta agora é branca (neutra) e os desenhos aparecem como são.
- **Reputação natural só no inventário:** a barra amarela e verde saiu de cima da hotbar. Agora ela
  aparece **apenas com o inventário aberto**, sobre o painel (no inventário do Criativo, logo abaixo
  dele, porque as abas ocupam o topo). Continua deslizando até o valor novo e piscando em vermelho em
  10 ou menos.
- **Bônus da armadura de Sauron:** o **Peitoral** e as **Botas** mostram em **amarelo** o que fazem
  (imunidade a fogo e lava; andar sobre a lava).
- **Drones sem dono:** quando Nexus Drake morre, os drones dele **perdem a energia**: param de lutar,
  vacilam e afundam devagar soltando faíscas e fumaça, e perdem 4 de vida por segundo até se desfazer
  (deixando as peças normalmente). Um drone cheio dura uns 12 s.

### Bestiário Torto

Desde a 0.0.56 o **Bestiário Torto** (`ucdm:boss_guide`) **não é mais entregue** ao entrar no mundo
(quem chega recebe o Guia de Campo de UCDM): ele tem **receita**, sem forma, com **livro + bolsa de
tinta + osso**. É um livro vermelho surrado. Clique
com o botão direito para abrir. Na capa, um aviso de quem o escreveu fugindo de todos eles; depois,
uma página por chefe, do mais fraco ao mais forte, cada uma com um **desenho tosco** à mão (rabiscos
tremidos, coloridos fora da linha e um bonequinho apavorado ao lado para dar a escala), o apelido do
chefe e uma **pista vaga, boba e metafórica** de como chamá-lo, como *"Sete corações de aldeão parando
um atrás do outro fazem uma sopa que ele fareja de muito longe"* (Scathrax) ou *"Dê um banho longo numa
espada de ferro até ela ficar triste e enferrujada"* (Zasworder). Vira página pelos botões, pelas setas
ou por Page Up/Page Down. O livro também está no início da aba do Criativo. Os desenhos ficam em
`Recursos/boss_guide.png` (atlas 4 × 4 de 96 × 64). Na 0.0.62 ganhou a página do **Dryoskel** ("O Mato
Que Anda", logo depois de Scathrax), e a pista do **Nexus Drake** passou a falar do laboratório branco e
roxo, da máquina que pede muita energia e das perguntas que ela faz.

### Conquistas dos chefes

Uma aba nova, **Chefes Primordiais**, com uma conquista por chefe morto pelo jogador (com experiência
de recompensa crescente). Kakareko só conta o verdadeiro: clones e o do sonho não valem.

| Chefe | Conquista | XP |
| --- | --- | --- |
| Kakareko | Acordei com o Galo | 100 |
| Penasyd | Nem Tudo Que Reluz | 100 |
| Scathrax | Doador Universal | 120 |
| Vankyu | Degelo | 150 |
| Zasworder | Antiferrugem | 200 |
| Mothok | Sono Eterno | 200 |
| Lushfiend | Poda Radical | 220 |
| Nexus Drake | Desligar da Tomada | 360 |
| Made In Sauron | Fim da Erupção | 400 |
| Mater Natura Gaia | Dívida Quitada | 600 |
| Electronite | Curto-Circuito | 800 |
| Monochromatic | Apagar as Luzes | 1.300 |

## Aba do Criativo — versão 0.0.53

Os itens da aba seguem a **progressão de dificuldade** dos chefes (pela vida): Kakareko, Penasyd,
Scathrax, Vankyu, Zasworder, Mothok, Lushfiend, Nexus Drake (0.0.54), Made In Sauron, Mater Natura Gaia,
Electronite e Monochromatic. Cada chefe vem com o que o invoca e o que ele deixa (blocos, troféus e
equipamentos). Os **ovos geradores** ficam **todos no fim**, na mesma ordem. A textura do **Totem
do Fogo Frio** foi refeita: um totem de pedra-carvão com corpo de cristal de gelo, olhos ciano e uma
coroa de fogo frio azul.

## Barras de chefe customizadas — versão 0.0.41

Todos os chefes trocam a barra de vida vanilla por uma moldura desenhada para cada
um, com enfeites nas pontas e ao longo da borda, um emblema no centro e um
preenchimento texturizado que **desliza lentamente**; o nome aparece acima, na cor
do tema. O servidor marca cada barra com o estilo do chefe (pacote
`ucdm:boss_bar_style`, protocolo de rede 5) e o cliente a desenha; os clones de
Kakareko continuam sem barra.

| Chefe | Moldura | Emblema | Preenchimento |
| --- | --- | --- | --- |
| Made In Sauron | Basalto com veios de lava e chamas nas pontas | Olho em chamas | Lava derretida |
| Zasworder | Ferro enferrujado com rebites | Espadas cruzadas | Ferrugem |
| Mater Natura Gaia | Madeira coberta de musgo e folhas | Flor | Folhagem verde |
| Monochromatic | Branco e dourado com faíscas | Sol | Luz branca com reflexo de arco-íris |
| Penasyd | Arenito com veios de ouro | Moeda de ouro | Ouro |
| Kakareko | Preto com espinhos e veios carmesim | Olho vermelho | Carmesim de pesadelo |
| Vankyu | Azul-marinho com cristais de gelo | Chama-floco azul | Fogo frio ciano |
| Mothok | Tijolo malva com presas | Mandíbula com dentes | Sangue |
| Lushfiend | Ardósia musgosa com pétalas rosas | Flor rosa grande | Musgo com florezinhas |
| Electronite (0.0.44) | Metal violeta com trilhas de circuito ciano e raios nas pontas | Chip de CPU | Corrente elétrica violeta com arcos brancos correndo rápido |
| Scathrax (0.0.51) | Negro com veios vermelhos, espinhos e gotas de sangue | Olho vermelho entre chifres | Sangue negro com brilho carmesim escorrendo |
| Nexus Drake (0.0.54) | Armadura branca com nós violeta | Núcleo violeta em losango | Circuito violeta com pulsos brancos |

Texturas em `Recursos/bossbar_<chefe>.png` (atlas 256 × 64: moldura 210 × 30,
preenchimento contínuo 256 × 8 e fundo vazio 182 × 8), copiadas para
`assets/ucdm/textures/gui/bossbar`. Cada barra ocupa mais altura que a vanilla,
então várias barras ao mesmo tempo ficam mais espaçadas.

## Categorias de chefes — versão 0.0.27

Chefes da mesma categoria não se atacam naturalmente; só revidam se um deles
ferir o outro. Isso vale para a escolha de alvos e também para as áreas de dano
das habilidades.

| Categoria | Chefes |
| --- | --- |
| Sentinelas Defensores | Nenhum ainda |
| Guardiões Elementares | Mater Natura Gaia, Monochromatic, Electronite |
| Anomalias | Made In Sauron, Nexus Drake |
| Anciãos | Mothok, Lushfiend |
| Demônios Primordiais | Zasworder |
| Demônios do Pentágono | Kakareko, Penasyd, Vankyu, Scathrax |

Os GameTests de 0.0.27 cobrem atributos, imunidades e cura por lava/congelamento
de Vankyu; a sentinela que não escolhe alvos até ser provocada; as categorias
(inclusive o revide dentro da mesma família); a nevasca (85/s, fogo e lentidão,
limitada a 8 blocos) e o dano dobrado em bioma nevado; a aura afetando só mobs mais
fracos; a pista de gelo e a restauração do chão; o agarrão (ergue, esmaga e solta);
e a lâmina (100 × 2,5 e fogo). Visual, animações e a corrida sobre o gelo precisam
ser conferidos no jogo.

## Som dos feixes de energia — versão 0.0.24

Os três feixes dos chefes — **Raio de Energia Solar** (Gaia), **Raio Cromático**
(Monochromatic) e **Feixes Dourados** (Penasyd) — tocam o evento
`ucdm:boss_beam` ao começar a disparar. O áudio vem de
`ucdm_legacy/.../sounds/beam.ogg` (original preservado em
`Recursos/beam_original.ogg`, fora do JAR) e foi editado em `Recursos/beam.ogg`:

- estendido de 0,9 s para **4,0 s**, a duração exata dos feixes (80 ticks), repetindo
  o zumbido com crossfades de potência constante de 0,15 s, sem emendas audíveis;
- entrada suave de 30 ms e cauda que se apaga nos últimos 0,4 s;
- cerca de **10 dB mais baixo** (RMS de −8,5 para −17,8 dBFS), sem clipping.

Cada chefe usa um pitch próprio: Gaia 1,0, Monochromatic 0,8 (mais grave) e
Penasyd 1,15. Se o feixe for interrompido antes do fim, por exemplo quando o
alvo morre, o som é cortado para os jogadores próximos.

## Drops dos chefes — versão 0.0.15

Cada chefe deixa **uma unidade garantida** de seu item ao morrer, pelas tabelas
de loot de entidades, respeitando `doMobLoot`. As texturas fornecidas em
`Recursos/` são empacotadas com modelos de item `generated`. Os itens também
estão disponíveis na aba criativa. O Toque de Midas preserva esses troféus ao
substituir o restante do loot por ouro.
Desde **0.0.16**, os nomes dos cinco troféus são exibidos em **vermelho**,
incluindo os tooltips e o nome ao selecionar o item na hotbar.

| Chefe | Item | ID |
| --- | --- | --- |
| Made In Sauron | Olho de Made In Sauron | `ucdm:made_in_sauron_eye` |
| Mater Natura Gaia | Jóia de Gaia | `ucdm:gaia_gem` |
| Zasworder | Jóia da Ferrugem | `ucdm:rust_gem` |
| Penasyd | Totem do Ouro (antes Moeda de Ouro) | `ucdm:penasyd_totem` |
| Monochromatic | Espinho Cromático | `ucdm:chromatic_spike` |

## Modelos, texturas e animações

Os arquivos originais estão em `Recursos/`:

- `made_in_sauron/`: modelo, texturas, animações e exportador do chefe, refeitos na 0.54.0; `antigo/` guarda o modelo da 0.46.0 (fora do mod).
- `MadeInSauron.java` e `Made_In_Sauron.png`: modelo e textura antigos do chefe (fora do mod).
- `misanimation.java`: as animações antigas dele (fora do mod).
- `MadeInSauronEgg.json` e `mis_egg.png`: modelo e textura do antigo ovo (fora do mod desde a 0.19.0).
- `MadeInSauron.ogg`: som ambiente do chefe, registrado como `ucdm:made_in_sauron_ambient`.
- `zasworder/`: modelo, texturas, ferrugem, animações e exportador do Zasworder, refeitos na 0.55.0; `antigo/` guarda o modelo da 0.54.0 (fora do mod).
- `zasworder.ogg`: som ambiente do Zasworder, registrado como `ucdm:zasworder_ambient`.
- `gaia/`: modelo, textura, animações e exportador da Gaia desde a 0.47.0.
- `MaterNaturaGaia.java`, `Mater_Natura_Gaia.png`, `mater_natura_gaia_wood.png`, `mater_natura_gaia_glow.png` e
  `gaiaanimation.java`: modelo antigo da Gaia (fora do mod desde a 0.47.0).
- `gaia_song.ogg`: Canção da Natureza, registrada como `ucdm:gaia_song` e
  reproduzida por streaming com pitch 0,65.
- `monochromatic/`: modelo, texturas, animações e exportador do Monochromatic, refeitos na 0.56.0, mais a Estátua Sem Cor e os espelhos de luz (0.57.0); `antigo/` guarda o modelo da 0.55.0 (fora do mod).
- `Penasyd.java`, `Penasyd.png` e `Penasydanimation.java`: modelo, textura e
  animações antigas do Demônio da Areia Dourada, guardados mas sem uso desde a 0.53.0 (veja `Recursos/penasyd`).
- `gold_spear.png`: textura das lanças douradas. Desde a 0.0.56 o modelo é feito à mão em
  `GoldSpearModel` (o antigo `gold_spear.java` não é mais importado).
- Monster Update (0.0.56): `Repolhiso.bbmodel`, `Abacaxitos.bbmodel`, `Chupacabra.bbmodel`,
  `Harker.bbmodel` e `GrimLurker.bbmodel` (com as texturas refinadas embutidas) e as texturas
  `repolhiso.png`, `abacaxitos.png`, `chupacabra.png`, `harker.png` e `grim_lurker.png`; os itens
  `cabbage.png`, `pineapple.png`, `chupacabra_fang.png`, `chupacabra_dagger.png` e
  `field_guide_item.png`; e os ovos `*_spawn_egg.png` das cinco criaturas.
- `made_in_sauron_eye.png`, `gaia_gem.png`, `rust_gem.png`, `gold_coin.png` e
  `chromatic_spike.png`: texturas dos cinco drops dos chefes.
- `made_in_sauron_scale.png`, `sauron_ingot.png`, os quatro ícones
  `sauron_helmet/chestplate/leggings/boots.png`, `sauron_layer_1.png`,
  `sauron_layer_2.png` e `extinction_blade.png`: recursos dos equipamentos de Sauron.
- `rusted_sword.png`, `rust.png` e `rusted_metal_block.png`: texturas dos itens
  e do bloco enferrujado, usando modelos handheld, generated e cube_all.

Ao receber dano, o chefe usa o som vanilla `minecraft:entity.wither.hurt`.

A tarefa Gradle `importBlockbench` adapta automaticamente os exports Java à API
1.21.1 e corrige os identificadores inválidos (`mis.idle`, etc.). O código gerado
fica em `build/generated/sources/blockbench`. Texturas e modelo do ovo são
empacotados em `assets/ucdm` durante `processResources`. A escala é aplicada no
renderer do chefe, com uma caixa de colisão correspondente ao tamanho maior.

## Desenvolvimento e verificações

```powershell
.\gradlew.bat build
.\gradlew.bat runGameTestServer
.\gradlew.bat runClient
```

Os GameTests verificam a eclosão após 400 ticks, os atributos reais acima dos
limites vanilla, imunidades, cura por magma, três níveis de adaptação e sua
expiração, a corrente da Eletrocinese, alcance de 16 blocos do tremor, espaçamento das bolas
de fogo, salto com deslocamento vertical/horizontal e impacto de 500, preservação
da bedrock e depósitos de meteoros predominantemente de magma, sem lava.
Também verificam atributos e oxidação do Zasworder, transformação na água após
10 segundos, o ritual do golem na chuva, IA contra criaturas e outros chefes, cortes de
blocos/fluidos, portais com restauração do terreno, pavor com expiração, Super Salto (também
com parede no caminho), o anel que se pula ou se evita na vala, Chuva de Cortes, Colheita,
Contra-Corte, Magnetismo, a segunda fase e a imunidade à ferrugem.
Os testes de Gaia cobrem atributos acima dos limites vanilla, vulnerabilidade
ao fogo, escudo, regeneração ultra estacionária, revelação e persistência do
agressor, laser bloqueado por bedrock, bomba floral sem dano a animais, voo
supersônico, camuflagem, reprodução/vegetação e controle temporário da canção.
Também verificam retaliação contra animais e monstros após provocação, manutenção
do agressor atrás de paredes e ataques de laser/projéteis sem dano a criaturas neutras.
As regressões de terreno verificam voo sem escavação ao antecipar um alvo em
queda, desvio sobre paredes, quebra tardia de obstáculos inevitáveis preservando
o chão e término do laser no alvo sem perfurar o terreno atrás dele.
Também verificam orientação frontal nos quatro sentidos cardeais, altura do
emissor da cabeça e animação de voo ativa durante a flutuação estacionária.
O teste da Proliferação Musgosa de Lushfiend (0.0.43) fixa a semente aleatória do
chefe e faz 400 passadas, para não falhar por azar quando poucas plantas nascem.
As verificações de sincronização do laser incluem IDs distintos de emissor/alvo,
precisão em coordenadas grandes, acompanhamento dos olhos de um alvo em movimento,
limite de alcance, obstrução por bedrock e geometria perpendicular do feixe.
Há regressões para abertura de paredes durante conjuração, alvos elevados,
proteção do piso e estabilidade da cabeça durante a carga e disparo do laser.
As verificações de perseguição cobrem visão e manutenção de alvo até o limite de 128
blocos, paredes, o limite de distância das criaturas em relação aos jogadores, avanço real dos três bosses em direção a um
jogador perto desse limite, etapas locais de navegação e liberação dos tickets
temporários de atividade.
Monochromatic também é verificado quanto a atributos reais de 13.000/80, caixas de acerto da cabeça à cauda, dano no instante do golpe,
imunidades, absorção de energia, regeneração solar e sua pausa, Supremacia e quem está fora dela, investidas e
teletransporte, raio dos dois braços com dano único e atrasado, explosão solar e abrigo, cegueira
direcional, impacto estelar no centro e na borda, Prisma Vivo e ricochete único, espelhos quebrados, os quatro ecos,
Mundo Monocromático, Coroa do Meio-Dia, escudo na sombra e a Estátua Sem Cor.
A estrutura vazia dos testes é gerada por `generateTestStructure`.
Desde a 0.0.56, `MonsterUpdateGameTests` verifica os atributos e a área de surgimento das cinco
criaturas, as comidas (sementes e carne crua), o roubo de vida da Chupacabra e da adaga (e os números
da adaga), o veneno e a imunidade do Grim Lurker (mordida e cuspe), a defesa em grupo dos Abacaxitos,
a domesticação, as tarefas, a espada e a montaria do Harker, a alcateia de 4 a 6 com um alfa e o duelo
sem morte, o sono de Mothok após 30 s e as barras escondidas até a provocação, o Golpe Glacial com o
degelo, a emergência do Zasworder, o localizador de cavernas, as receitas e os drops. O teste da caverna
de Mothok confere areia no chão, pedra nas paredes e blocos refinados só nas ruínas. `UniversalRulesGameTests` (0.0.58) confere a hierarquia, o dano percentual reduzido pela armadura e o teto
de dano; no servidor de GameTests as regras universais ficam desligadas para os demais testes, que medem o
dano base de cada habilidade. Para rodar o
Gradle, use um JDK 21 (por exemplo `JAVA_HOME=~/.jdks/ms-21.0.10`).

Na versão **0.0.13**, os **59 GameTests** passaram, incluindo oito testes de
Penasyd: atributos/imunidades e bônus de deserto, absorção de ouro no chão,
inventários e blocos, loot de Midas, tempestade/cegueira, sequência estacionária
de lanças, dano combinado e codec dos quatro feixes, submersão sem destruir
areia e teia com dano por entrada/reentrada. Os visuais ainda precisam ser
conferidos no cliente de desenvolvimento.

Na versão **0.0.14**, os **64 GameTests** passaram. As novas verificações cobrem
reputação inicial e limites, persistência em save/load, exclusão do Criativo,
pontuação de colheita/corte/reprodução/mortes, consumo de vegetação pelo fogo,
descida de Gaia e prevenção de duplicação ativa, além da altura de hitbox e
dos spawn eggs de Zasworder e Made In Sauron.

Na versão **0.0.15**, os **69 GameTests** passaram. As novas regressões verificam
reset de reputação na passagem natural para o novo dia e no salto do relógio
usado pelo sono, limpeza de julgamento pendente, variante rara de husk em
spawns naturais e persistência do brilho, morte/autorizações Sim e Não,
expiração e necessidade de areia, emergência com restauração de colisão e
gravidade após save/load, e um drop correto para cada um dos cinco chefes.
A legibilidade das telas e os efeitos visuais ainda precisam ser conferidos no cliente.

Para conferir os visuais, inicie o cliente de desenvolvimento e coloque o ovo.
Na versão **0.0.17**, os **76 GameTests** passaram. As sete novas verificações
cobrem atributos reais de 60/36/1 do conjunto, indestrutibilidade e exceção à
oxidação, receitas shapeless/shaped e quatro melhorias preservando encantamentos
e nomes, proteção contra fogo sem poção e resistência dos drops às explosões,
colisão e deslocamento horizontal sobre lava sem modificar o terreno, ataques
reais de 24 com fogo/repulsão e alcance adicional, drops de 18–27 escamas e os
cinco requisitos da conquista. Os modelos de armadura e a escala visual da
espada ainda precisam ser conferidos no cliente.
Na versão **0.0.18**, os **80 GameTests** passaram, incluindo configurações de
atributos acima dos limites antigos para os cinco chefes, preservação da vida
percentual ao carregar, danos configurados atingindo vítimas reais, desativação
de imunidades/oxidação/absorção/Toque de Midas/Supremacia e regeneração desligada.
O teste de combate da Lâmina da Extinção também confirma os novos **50 de dano**.
Para observar as habilidades contra jogadores, use Sobrevivência; elas exigem
alvo elegível e respeitam as condições e chances acima.
