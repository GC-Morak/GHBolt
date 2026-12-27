# GH Bolt — especificação para criação do mod

Este arquivo descreve um mod NeoForge cujo único trabalho é criar, sincronizar e desenhar raios. Outro chat deve usar este documento como contrato de implementação.

O mod **não** desacelera o tempo, **não** causa dano, **não** mexe em tickrate e **não** substitui o Palladium. Quem decide quando um raio aparece é um comando, uma função de datapack ou uma habilidade do addon `gh_true_hero`.

## 1. Objetivo

Criar o mod `gh_bolt` para Minecraft **26.1.2** e NeoForge **26.1.2.130**.

O visual de referência já existe no mod do usuário:

`/home/morak/Documentos/GitHub/gh-speedster/`

Esse mod desenha raios no cliente, a cada frame. O Palladium, no addon atual, tenta fazer a borda do Time Burst com projéteis e rastros. Esse caminho falha porque o rastro some quando o projétil sai do alcance ou da câmera.

O `gh_bolt` deve desenhar o raio do mesmo jeito que o `gh-speedster`: geometria própria no cliente, sem entidade de projétil e sem trail do Palladium.

## 2. Versão alvo e aviso de API

A instância onde o mod será usado é:

- Pasta: `/home/morak/Documentos/curseforge/minecraft/Instances/Palladium Test`
- Minecraft: `26.1.2`
- NeoForge: `26.1.2.130`
- Palladium instalado: `palladium-5.1.0-26.1.2.jar`
- Sodium e Iris também estão instalados. O desenho precisa continuar visível com esses mods.

O `gh-speedster` de referência está em **Minecraft 1.21.1**, NeoForge `21.1.65`, Java 21. Os nomes de classe, o evento de render, o formato de vértice, o registro de payload e o `mods.toml` dessa versão **não** devem ser copiados sem conferir a API do 26.1.2.

Regras para o chat que for implementar:

1. Criar o projeto novo com o MDK / NeoForge ModDev compatível com **26.1.2**.
2. Confirmar a versão de Java exigida pelo NeoForge 26.1.2. Não assumir Java 21 só porque o `gh-speedster` usa 21. Nesta máquina existe JDK 25 em `/home/morak/.local/jdk-25`.
3. Reaproveitar a **lógica** de desenho do `gh-speedster`: pontos, jitter, prisma, núcleo branco, borda temporal.
4. Reescrever imports, registro e render para a API real do 26.1.2. Se um método de 1.21.1 não existir, procurar o equivalente no NeoForge 26.1.2 e manter o mesmo resultado visual.
5. Não depender de Palladium, Pehkui, Cloth Config, `gh_core` nem Tick Rate API. O mod de raios fica independente.

## 3. O que copiar do gh-speedster

Usar estes arquivos como referência de comportamento. Ler o código antes de reimplementar.

| Arquivo | O que aproveitar |
| --- | --- |
| `src/main/java/com/godsandheroes/speedster/client/SpeedsterClientEvents.java` | `renderTemporalBorder`, `getPerimeterPos`, `drawLightningQuad`, `renderLightningRibbon`, `renderLightningAura`, `parseHexColor`, `getVerticalOffset` |
| `src/main/java/com/godsandheroes/speedster/client/AbilityVfxClient.java` | Raio curto entre dois pontos, fade nos últimos ticks |
| `src/main/java/com/godsandheroes/speedster/client/render/PlayerSnapshot.java` | Ideia de gravar posição, yaw e timestamp para o rastro |
| `src/main/java/com/godsandheroes/speedster/network/SpeedsterNetwork.java` | Registro de payload servidor → cliente |
| `src/main/java/com/godsandheroes/speedster/network/SyncDecelAreaPayload.java` | Payload pequeno e codec |
| `src/main/java/com/godsandheroes/speedster/network/SyncDecelAreaPayloadHandler.java` | Handler no cliente com `enqueueWork` |
| `src/main/java/com/godsandheroes/speedster/SpeedsterConfig.java` | Nomes e defaults de cor, espessura, jitter e taxa de atualização |
| `build.gradle`, `gradle.properties`, `META-INF/neoforge.mods.toml` | Só como modelo de projeto. Versões e dependências devem ser as do 26.1.2 |

Não copiar do `gh-speedster`:

- habilidades de speedster, energia, dash, punch, magnet, phasing
- mixins
- afterimage / ghost player
- escurecimento de tela
- sons
- dependências `gh_core`, Pehkui, Tick Rate API, Cloth Config
- a lógica que liga o raio sozinha quando o jogador é speedster

No `gh_bolt`, o raio só existe se alguém criou um efeito por comando ou preset.

## 4. Identidade do mod

| Campo | Valor |
| --- | --- |
| Mod id | `gh_bolt` |
| Nome | `GH Bolt` |
| Pacote Java | `com.godsandheroes.bolt` |
| Versão inicial | `1.0.0` |
| Comando raiz | `/bolt` |
| Lado | cliente e servidor. O servidor guarda os efeitos. O cliente desenha. |
| Dependência obrigatória | Minecraft 26.1.2 e NeoForge 26.1.2.130 |
| Dependência opcional | nenhuma |

O jar final deve se chamar `gh_bolt-1.0.0.jar` e ser instalável em:

`/home/morak/Documentos/curseforge/minecraft/Instances/Palladium Test/mods/`

## 5. Arquitetura

```text
comando / função / console
        |
        v
servidor: BoltSavedData ou mapa em memória por mundo
        |
        | payload de sync
        v
cliente: lista de efeitos ativos
        |
        | RenderLevelStageEvent, depois das entidades
        v
desenho dos prismas de raio
```

### 5.1 Servidor

O servidor é a fonte da verdade.

- Guarda cada efeito com um id único.
- Valida números, cores, alvos e permissão.
- Sincroniza criação, alteração e remoção para os jogadores da mesma dimensão que precisam ver o efeito.
- No login, no respawn e na troca de dimensão, reenvia os efeitos visíveis para aquele jogador.
- Remove efeito de entidade quando a entidade some, morre ou muda de dimensão, se o efeito estiver preso a ela.
- Remove efeito com duração quando o tempo acaba.
- Não desenha nada.

Efeitos sem duração ficam até `/bolt remove` ou `/bolt clear`. Eles **não** precisam persistir depois de reiniciar o mundo na versão 1.0.0. Se o servidor reiniciar, os efeitos somem. O addon recria o efeito quando a habilidade estiver ativa, se isso for necessário depois.

### 5.2 Cliente

O cliente:

- Recebe a lista de efeitos.
- No tick do cliente, grava snapshots das entidades que têm efeito `follow`.
- No render do mundo, desenha todos os efeitos da dimensão atual.
- Usa `partialTick` para interpolar posição de entidade e progresso da órbita.
- Não decide sozinho criar efeito de slow time.

O desenho deve acontecer mesmo se a câmera estiver longe do jogador, desde que o efeito esteja na dimensão. Não usar alcance de tracking de projétil.

### 5.3 Por que não usar entidade

Projétil, armor stand e trail do Palladium somem ou quebram com distância, tracking e câmera. O `gh_bolt` desenha direto no mundo, como `renderTemporalBorder` do `gh-speedster`.

## 6. Modelo de um efeito

Cada efeito tem:

| Campo | Tipo | Padrão | Função |
| --- | --- | --- | --- |
| `id` | string `[a-z0-9_./-]{1,64}` | obrigatório | Nome usado para alterar e remover |
| `owner` | UUID ou vazio | quem executou | Dono do efeito, para permissão e `clear` |
| `dimension` | resource location | dimensão do executor | Onde o efeito existe |
| `shape` | enum | obrigatório | `border`, `follow`, `aura`, `beam` |
| `color` | hex | `#FACB33` | Cor do brilho |
| `core` | hex | `#FFFFFF` | Cor do núcleo |
| `thickness` | float | `0.03` | Espessura do brilho. O núcleo usa `thickness * 0.33` |
| `opacity` | float 0–1 | `0.8` | Alpha do brilho. O núcleo usa até `0.9` |
| `jitter` | float | `0.15` | Tremor máximo, igual ao config do speedster |
| `update_rate` | int 1–20 | `5` | Ticks até o padrão de jitter mudar |
| `duration` | int ticks, `0` = infinito | `0` | Tempo de vida |
| `fade_in` | int ticks | `15` | Entrada. Na borda, isso também é a expansão saindo do corpo |
| `fade_out` | int ticks | `15` | Saída ao remover ou expirar |
| `seed` | long | aleatório na criação | Deixa o tremor estável entre clientes |

Campos extras por forma estão nas seções seguintes.

Limites da versão 1.0.0:

- no máximo 16 efeitos por jogador
- no máximo 64 efeitos por mundo
- `thickness` entre `0.005` e `0.25`
- `jitter` entre `0` e `1`
- raio de borda em chunks entre `0` e `8`
- raio de borda em blocos entre `1` e `128`

Se um limite for estourado, o comando falha e não cria o efeito.

## 7. Formas

### 7.1 `border` — borda de área

Esta é a forma do Time Burst. A referência direta é `renderTemporalBorder` e `getPerimeterPos` em `SpeedsterClientEvents.java`.

Parâmetros:

| Campo | Padrão | Significado |
| --- | --- | --- |
| `mode` | `chunks` | `chunks` ou `blocks` |
| `radius` | `2` | Em `chunks`, `2` significa 5x5 chunks: o chunk central e 2 para cada lado. Em `blocks`, é a metade do lado a partir do centro |
| `anchor` | `chunk` | `chunk` prende no chunk onde o efeito nasceu. `entity` recentraliza no chunk ou na posição da entidade |
| `entity` | executor | Usado quando `anchor` é `entity` |
| `layers` | `5` | Quantidade de alturas |
| `strands` | `2` | Fios por altura. O speedster usa 2, em fases opostas |
| `follow_y` | `true` | As alturas acompanham o Y da entidade âncora |

Cálculo da área, igual ao addon atual e ao speedster:

```text
chunkX = chunk da âncora
chunkZ = chunk da âncora
minX = (chunkX - radius) * 16
minZ = (chunkZ - radius) * 16
maxX = (chunkX + radius + 1) * 16
maxZ = (chunkZ + radius + 1) * 16
```

Para o Time Burst de 5x5 chunks, `radius` é `2`. A área vai de `chunk-2` até `chunk+3` em coordenadas de bloco, ou seja 80x80 blocos.

No modo `blocks`:

```text
minX = centerX - radius
maxX = centerX + radius
minZ = centerZ - radius
maxZ = centerZ + radius
```

`center` é a posição da entidade, ou o centro do bloco onde o efeito foi criado se a âncora for fixa.

Alturas padrão, relativas ao Y da âncora, iguais ao speedster:

```text
playerY - 2.5
playerY
playerY + 2.5
playerY + 5.0
playerY + 7.5
```

Se `layers` for diferente de 5, distribuir as alturas entre `playerY - 2.5` e `playerY + 7.5`.

Desenho de cada altura `L`:

1. `progress = (gameTime + partialTick) * 0.015`
2. `pOffset = L * 0.17`
3. Se `L` for par, a órbita anda em `progress + pOffset`. Se for ímpar, anda em `-progress + pOffset`.
4. Cada fio tem 25 pontos, índices `0..24`.
5. O fio 1 usa fase `levelProgress + pct * 0.25`.
6. O fio 2 usa fase `levelProgress + 0.5 + pct * 0.25`.
7. A altura de cada ponto oscila com `sin(p * PI * 6) * 0.8`. O segundo fio soma `PI` na fase do seno.
8. A posição no perímetro sai de `getPerimeterPos`.
9. Cada ponto recebe jitter de até `0.4` em X, Y e Z, com seed estável: `(gameTime / update_rate) * 100 + L * 1000 + i * 31`, e `+ 5000` no segundo fio.
10. Cada segmento é desenhado duas vezes: brilho na cor do efeito com alpha `expansion * opacity`, e núcleo na cor `core` com alpha `expansion * 0.9`.

`getPerimeterPos` deve ser o mesmo algoritmo do speedster:

```text
progress = progress - floor(progress)
se progress < 0: progress += 1
w = maxX - minX
h = maxZ - minZ
dist = progress * (2*w + 2*h)

se dist < w:                 (minX + dist, y, minZ)
senão se dist < w+h:         (maxX, y, minZ + (dist - w))
senão se dist < 2*w+h:       (maxX - (dist - (w+h)), y, maxZ)
senão:                       (minX, y, maxZ - (dist - (2*w+h)))
```

Expansão inicial, igual ao speedster:

- Durante `fade_in` ticks, `expansion` vai de 0 a 1.
- Enquanto `expansion < 1`, cada fio também desenha um raio saindo do peito da entidade âncora até o primeiro ponto do fio.
- O peito é a posição interpolada da entidade mais `(0, 1, 0)`.
- Esse raio de entrada tem 12 segmentos e jitter de até `1.0`.
- O ponto final desse raio é `peito.lerp(primeiroPontoDoFio, expansion)`.
- Ao remover ou expirar, `expansion` volta de 1 a 0 durante `fade_out` ticks, e o efeito só some depois disso.

Se a âncora for uma entidade e ela não estiver carregada no cliente, o cliente não desenha aquele efeito naquele frame. O servidor mantém o efeito.

### 7.2 `follow` — rastro seguindo entidade

Referência: gravação de snapshots e `renderLightningRibbon` no `gh-speedster`.

Parâmetros:

| Campo | Padrão | Significado |
| --- | --- | --- |
| `entity` | executor | Quem o rastro segue |
| `strands` | `7` | Fios ao longo do corpo |
| `lifetime` | `10` | Ticks que cada ponto do rastro dura |
| `min_speed` | `0.08` | Velocidade mínima para gravar ponto novo. `0` grava sempre |

Comportamento:

- O cliente grava um snapshot por tick enquanto a entidade se move acima de `min_speed`, ou quando ela teleporta mais de 2 blocos.
- Snapshot guarda posição, yaw, se está agachado, nadando ou planando, e o game time.
- Altura do fio usa `getVerticalOffset`: altura 1.8 em pé, 1.5 agachado, 0.6 nadando ou planando, multiplicada pela porcentagem do fio.
- Cada fio liga o ponto atual ao snapshot anterior e depois liga snapshots consecutivos.
- O alpha cai com a idade do snapshot.
- Cada segmento tem brilho colorido e núcleo claro.
- O seed do segmento usa os timestamps dos dois snapshots e o índice do fio, para o tremor não piscar de forma diferente a cada frame sem necessidade.
- Snapshots mais velhos que `lifetime` são descartados.

O rastro é visual local do cliente, reconstruído a partir do movimento da entidade. O servidor só precisa dizer que o efeito `follow` está ativo, qual entidade, cor e parâmetros. Não é necessário mandar cada ponto do rastro pela rede.

### 7.3 `aura` — raios em volta do corpo

Referência: `renderLightningAura`.

Parâmetros:

| Campo | Padrão | Significado |
| --- | --- | --- |
| `entity` | executor | Corpo que recebe a aura |
| `strands` | `2` | Quantidade de raios curtos |

Comportamento:

- A cada `update_rate` ticks, cada raio escolhe um ponto no corpo e um ponto próximo, com seed `(gameTime / update_rate) * 100 + índice`.
- O deslocamento respeita o yaw da entidade.
- Espessura da aura: `thickness * 0.5`, como no speedster.
- Cada raio tem brilho e núcleo.

### 7.4 `beam` — raio entre dois pontos

Referência: `AbilityVfxClient.renderBolts` e `drawLightningQuad`.

Parâmetros:

| Campo | Padrão | Significado |
| --- | --- | --- |
| `from` | posição ou entidade | Início |
| `to` | posição ou entidade | Fim |
| `from_offset` | `0 0 0` | Offset a partir da entidade de origem |
| `to_offset` | `0 0 0` | Offset a partir da entidade de destino |

Se `from` ou `to` for entidade, o cliente usa a posição interpolada dela mais o offset. Se for coordenada, o ponto fica fixo no mundo.

O beam redesenha o jitter a cada `update_rate`, com seed estável. Se tiver `duration`, o alpha cai nos últimos 8 ticks, como no `AbilityVfxClient`.

## 8. Desenho do prisma

Copiar a ideia de `drawLightningQuad`.

Para cada segmento entre dois pontos:

1. Dividir em 4 partes.
2. Nos pontos intermediários, aplicar jitter até `min(jitter, distância * 0.3)`.
3. Montar um tubo de seção quadrada em volta da linha.
4. A direção lateral sai do produto vetorial da direção do segmento com `(0, 1, 0)`. Se o segmento for quase vertical, usar `(1, 0, 0)`.
5. Desenhar as 4 faces do prisma com `POSITION_COLOR`.
6. O mesmo segmento é desenhado de novo, mais fino, na cor do núcleo.

Estado de render usado pelo speedster, a ser reproduzido com a API do 26.1.2:

- blend ligado
- depth test ligado
- depth mask desligado durante o desenho
- cull desligado
- shader de posição e cor
- pontos já relativos à câmera

No fim do desenho, restaurar depth mask, cull e blend.

Todos os clientes devem ver o mesmo tremor. Por isso o jitter usa seed derivada do efeito e do tempo, e não `Math.random()` solto a cada frame.

## 9. Comandos

O comando raiz é `/bolt`. Funções de datapack e o console precisam conseguir executar. Em função, o executor pode ser um jogador (`execute as @s run bolt ...`).

Permissão:

- Console e função de datapack: podem criar, alterar e remover qualquer efeito.
- Jogador com permissão de operador, nível 2 ou mais: pode fazer o mesmo.
- Jogador comum: na versão 1.0.0, não cria efeito por conta própria. A config `allow_player_commands` começa `false`.
- `/bolt list` pode ser usado por operador. Jogador comum só vê os próprios efeitos se `allow_player_commands` estiver ligado.

### 9.1 Criar

```mcfunction
/bolt create <id> border chunks <radius> [opções]
/bolt create <id> border blocks <radius> [opções]
/bolt create <id> follow <entity> [opções]
/bolt create <id> aura <entity> [opções]
/bolt create <id> beam <from> <to> [opções]
```

`<from>` e `<to>` aceitam seletor de uma entidade ou coordenadas `x y z`, inclusive `~`.

Se o id já existir, o comando falha. Para trocar um efeito existente, usar `/bolt set` ou remover antes.

Opções comuns, todas opcionais, em qualquer ordem:

```text
color <#RRGGBB>
core <#RRGGBB>
thickness <float>
opacity <float>
jitter <float>
update_rate <int>
duration <int>
fade_in <int>
fade_out <int>
owner <entity>
```

Opções de `border`:

```text
anchor chunk
anchor entity <entity>
layers <int>
strands <int>
follow_y true|false
```

Opções de `follow`:

```text
strands <int>
lifetime <int>
min_speed <float>
```

Opções de `aura`:

```text
strands <int>
```

Opções de `beam`:

```text
from_offset <x> <y> <z>
to_offset <x> <y> <z>
```

Exemplos:

```mcfunction
/bolt create gh_time_wall border chunks 2 anchor entity @s color #21c45a core #c8f7c0 layers 5 strands 2 fade_in 15 fade_out 15
/bolt create gh_time_wall border chunks 2 anchor chunk color #21c45a core #c8f7c0
/bolt create run_trail follow @s color #21c45a lifetime 12 strands 7
/bolt create body_aura aura @s color #21c45a strands 3
/bolt create hit_beam beam @s ~ ~1 ~ ~10 ~1 ~ color #21c45a duration 8
```

Para o Time Burst, a borda deve nascer presa ao chunk de origem, não seguir o jogador. Usar `anchor chunk` depois de posicionar a execução no jogador, ou gravar o chunk no momento do `create`. O centro é o chunk da posição onde o comando rodou.

### 9.2 Alterar

```mcfunction
/bolt set <id> color #ff7a1a
/bolt set <id> core #ffe082
/bolt set <id> thickness 0.04
/bolt set <id> opacity 0.7
/bolt set <id> jitter 0.2
/bolt set <id> duration 100
```

`/bolt set` aceita as mesmas opções visuais do create. Não muda a forma. Para mudar de `border` para `follow`, remover e criar de novo.

Alterar a cor precisa sincronizar na hora, porque o addon troca a cor quando o jogador muda a customização da Speed Force.

### 9.3 Remover e listar

```mcfunction
/bolt remove <id>
/bolt clear
/bolt clear <entity>
/bolt list
/bolt list <id>
```

- `/bolt remove <id>` inicia o `fade_out` e depois apaga.
- `/bolt clear` remove os efeitos do executor.
- `/bolt clear <entity>` remove os efeitos cujo owner é aquela entidade.
- `/bolt list` mostra id, forma, dono, dimensão e tempo restante.

Comando com id inexistente falha e informa isso. Não criar efeito parcial.

### 9.4 Preset

Na versão 1.0.0, preset em datapack é desejável e pode entrar se não atrasar o resto. Se entrar, o formato é:

`data/<namespace>/bolt/<nome>.json`

```json
{
  "shape": "border",
  "mode": "chunks",
  "radius": 2,
  "anchor": "chunk",
  "color": "#21c45a",
  "core": "#c8f7c0",
  "layers": 5,
  "strands": 2,
  "fade_in": 15,
  "fade_out": 15
}
```

Uso:

```mcfunction
/bolt preset <id> <namespace>:<nome>
/bolt preset <id> <namespace>:<nome> color #ff7a1a
```

O preset preenche os campos. Opções escritas no comando sobrescrevem o preset.

Se o preset ficar para depois, o comando `/bolt create` completo já precisa existir, porque o addon vai chamar esse comando.

## 10. Rede

Usar payloads NeoForge no estilo do `gh-speedster`, adaptados ao 26.1.2.

Payloads mínimos:

1. `BoltSyncPayload` — cria ou substitui um efeito no cliente. Leva todos os campos do efeito.
2. `BoltRemovePayload` — manda o cliente iniciar o fade de saída de um id.
3. `BoltClearPayload` — limpa efeitos de um owner, ou todos os efeitos visíveis daquele cliente.

Regras:

- Só servidor envia esses payloads.
- Cliente não cria efeito por conta própria.
- Ao entrar no mundo, o servidor manda todos os efeitos da dimensão do jogador.
- Ao mudar de dimensão, o cliente descarta os efeitos da dimensão anterior e recebe os da nova.
- O payload de `border` com `anchor chunk` leva `dimension`, `chunkX`, `chunkZ`, `radius` e o Y inicial. O cliente não recalcula o centro a partir do jogador local, a menos que `anchor` seja `entity`.

## 11. Config

Config de servidor, arquivo simples:

| Chave | Padrão | Função |
| --- | --- | --- |
| `allow_player_commands` | `false` | Jogador comum pode criar efeito em si mesmo |
| `max_effects_per_player` | `16` | Limite por dono |
| `max_effects_per_level` | `64` | Limite por mundo |
| `default_color` | `#FACB33` | Cor se o comando omitir `color` |
| `default_thickness` | `0.03` | Espessura padrão |
| `default_jitter` | `0.15` | Tremor padrão |
| `default_update_rate` | `5` | Piscada padrão |

Não criar tela de config na versão 1.0.0.

## 12. Estrutura sugerida do projeto

```text
gh_bolt/
  build.gradle
  gradle.properties
  settings.gradle
  src/main/java/com/godsandheroes/bolt/
    GhBolt.java
    BoltConfig.java
    command/BoltCommands.java
    effect/BoltEffect.java
    effect/BoltShape.java
    effect/BoltSavedData.java
    network/BoltNetwork.java
    network/BoltSyncPayload.java
    network/BoltRemovePayload.java
    network/BoltClearPayload.java
    client/BoltClientEvents.java
    client/BoltRenderer.java
    client/BoltMesh.java
    client/FollowTrailStore.java
  src/main/resources/
    META-INF/neoforge.mods.toml
    assets/gh_bolt/lang/en_us.json
    assets/gh_bolt/lang/pt_br.json
```

`BoltMesh` concentra `drawLightningQuad`, para borda, rastro, aura e beam usarem o mesmo prisma.

`BoltRenderer` escolhe a forma e chama o desenho.

Textos de comando em `pt_br` e `en_us`.

## 13. Como o addon gh_true_hero vai referenciar o mod

O addon atual está em:

`/home/morak/Documentos/curseforge/minecraft/Instances/Palladium Test/palladium/addonpacks/gh_true_hero-1.0.0`

O chat que criar o `gh_bolt` **não** precisa editar o addon, a menos que isso seja pedido depois. O mod precisa, porém, aceitar exatamente estes usos, porque é assim que o addon vai chamar.

Estado atual do Time Burst no addon:

- A habilidade é toggle.
- Ao ligar, `data/gh_true_hero/function/time_zone/start.mcfunction` grava o chunk de origem em `gh_time_cx` e `gh_time_cz`, coloca a tag `gh_time_on` e chama `tickrate area 5 1 true world`.
- A área jogável é 5x5 chunks: o jogador pode se afastar até 2 chunks do chunk de origem.
- Ao desligar, sair da área ou a habilidade acabar, `end.mcfunction` remove `gh_time_on` e reseta o tickrate.
- A cor do jogador está nas tags `gh_trail_<cor>`.

Quando o addon for ligado ao mod, a função de início deve executar, como o jogador:

```mcfunction
execute if entity @s[tag=gh_trail_green] run bolt create gh_time_wall border chunks 2 anchor chunk color #21c45a core #c8f7c0 layers 5 strands 2 fade_in 15 fade_out 15
```

E a função de fim:

```mcfunction
bolt remove gh_time_wall
```

O id `gh_time_wall` é por jogador. Dois jogadores podem usar Time Burst ao mesmo tempo. Por isso o id sozinho não pode ser global no mundo inteiro.

Regra de id:

- O id é único **por owner**.
- `/bolt create gh_time_wall ...` executado pelo jogador A cria o efeito `gh_time_wall` do jogador A.
- O jogador B pode ter outro `gh_time_wall`.
- `/bolt remove gh_time_wall` remove o efeito com esse id cujo owner é o executor.
- Console e função sem owner explícito usam o owner do executor. Se a função rodar como o jogador, o owner é esse jogador.
- `/bolt remove gh_time_wall owner <jogador>` fica disponível para operador e console.

Se o comando rodar de novo com o mesmo id e o mesmo owner, a versão 1.0.0 deve falhar. O addon vai remover antes de criar, ou o start só cria se ainda não existir. O mod pode aceitar `/bolt create` repetido como no-op bem-sucedido somente se todos os parâmetros forem iguais. O mais simples e seguro é: id repetido para o mesmo owner falha, e o addon remove antes de criar.

Cores que o addon vai mandar:

| Tag | Glow | Core |
| --- | --- | --- |
| `gh_trail_orange` ou nenhuma | `#ff7a1a` | `#ffe082` |
| `gh_trail_blue` | `#1a7aff` | `#b3e5ff` |
| `gh_trail_dark_blue` | `#0a3d91` | `#6ea8ff` |
| `gh_trail_cyan` | `#00bcd4` | `#66d9e8` |
| `gh_trail_red` | `#e53935` | `#ffcdd2` |
| `gh_trail_black` | `#000000` | `#c4c4c4` |
| `gh_trail_white` | `#d0d0d0` | `#f0f0f0` |
| `gh_trail_pink` | `#ff4fa3` | `#ffc1e3` |
| `gh_trail_green` | `#21c45a` | `#c8f7c0` |
| `gh_trail_yellow` | `#ffe135` | `#fff9c4` |
| `gh_trail_purple` | `#7b1fa2` | `#ce93d8` |
| `gh_trail_violet` | `#7c4dff` | `#d1c4ff` |
| `gh_trail_gold` | `#ffb300` | `#ffe082` |

Preto com glow `#000000` quase não aparece em blend aditivo. Para a tag `gh_trail_black`, o addon pode mandar `color #2a2a2a` e `core #c4c4c4`. O mod só desenha a cor que receber.

O addon também tem sons `gh_true_hero:entrando_slow_time` e `gh_true_hero:saindo_slow_time`. O `gh_bolt` não toca esses sons.

## 14. Ordem de implementação

1. Criar o projeto NeoForge 26.1.2 e confirmar que o jar carrega na instância Palladium Test.
2. Implementar `drawLightningQuad` e um comando de teste `/bolt create debug beam` entre dois pontos.
3. Implementar sync servidor → cliente, login e troca de dimensão.
4. Implementar `border` com o mesmo perímetro, alturas, dois fios, expansão e colapso do `gh-speedster`.
5. Implementar `follow` e `aura`.
6. Implementar `/bolt set`, `/bolt remove`, `/bolt clear` e `/bolt list`.
7. Aplicar limites, permissões e mensagens.
8. Testar com Sodium e Iris.
9. Gerar `gh_bolt-1.0.0.jar`.

Preset em datapack entra depois que os comandos acima estiverem estáveis.

## 15. Testes de aceite

O mod só está pronto se estes testes passarem na instância `Palladium Test`, Minecraft 26.1.2:

1. O jar carrega no cliente e num mundo singleplayer sem erro de mixin ou de payload.
2. `/bolt create teste beam ~ ~1 ~ ~8 ~1 ~ color #21c45a duration 40` desenha um raio e ele some sozinho.
3. `/bolt create parede border chunks 2 anchor chunk color #21c45a core #c8f7c0` desenha a borda 5x5 em volta do chunk atual.
4. A borda continua inteira quando o jogador anda até a beira da área e quando a câmera se afasta. O raio não aparece e desaparece em pedaços por causa de distância.
5. Os dois fios de cada altura orbitam, em sentidos alternados, com núcleo claro.
6. Ao criar, os raios saem do corpo até a borda em cerca de 15 ticks.
7. `/bolt remove parede` recolhe a borda e depois some.
8. `/bolt set parede color #ff7a1a` troca a cor sem recriar o efeito.
9. `/bolt create rastro follow @s` desenha rastro enquanto o jogador corre.
10. `/bolt create aura aura @s` desenha raios curtos no corpo.
11. Dois jogadores, ou dois owners, podem ter o mesmo id `gh_time_wall` sem um apagar o do outro.
12. `/bolt clear @s` remove só os efeitos daquele owner.
13. Sair do mundo e voltar não deixa raio fantasma de efeito que o servidor já não tem.
14. Com Sodium e Iris ligados, o raio continua visível e não quebra o render do mundo.
15. O mod não altera tickrate, não dá lentidão e não depende do Palladium para desenhar.

## 16. Fora do escopo da versão 1.0.0

- Dano, colisão ou empurrão causados pelo raio
- Slow time, tickrate ou escurecimento de tela
- Afterimage do jogador
- Integração automática com a tag `gh_time_on` sem comando
- Editor gráfico
- Persistência dos efeitos depois de reiniciar o servidor
- Forma `path` com vários pontos livres
- Dependência de Palladium

Esses itens podem ser pedidos depois. A versão 1.0.0 precisa entregar borda, rastro, aura, beam e os comandos desta especificação.

## 17. Entrega esperada

O chat de criação deve entregar:

- código-fonte do mod `gh_bolt` para Minecraft 26.1.2 e NeoForge 26.1.2.130
- jar compilado `gh_bolt-1.0.0.jar`
- lista curta dos comandos
- confirmação dos testes da seção 15, ou a lista do que não pôde ser testado

Não editar o addon `gh_true_hero` nessa etapa. O contrato de chamada está na seção 13, para a integração ser feita depois que o mod existir.
