# GH Bolt

Mod NeoForge que cria, sincroniza e desenha raios no Minecraft. O raio é só visual: não causa dano, não desacelera o tempo e não altera tickrate.

Este arquivo descreve **todos** os comandos e opções da versão `1.0.0`. Serve para uso manual e também pode ser copiado inteiro para uma IA montar comandos válidos.

## Requisitos

| Item | Valor |
| --- | --- |
| Minecraft | `26.1.2` |
| NeoForge | `26.1.2.130` |
| Mod id | `gh_bolt` |
| Jar | `gh_bolt-1.0.0.jar` |
| Lado | cliente e servidor |
| Comando raiz | `/bolt` |

O jar precisa estar no cliente e no servidor. O servidor guarda os efeitos. O cliente desenha.

## O que o mod faz

- Cria efeitos de raio por comando, função de datapack ou console.
- Sincroniza os efeitos para os jogadores da mesma dimensão.
- Remove o efeito quando a duração acaba, quando a entidade some, ou quando alguém usa `/bolt remove` ou `/bolt clear`.
- Os efeitos **não** persistem depois de reiniciar o mundo. Depois do restart, é preciso criar de novo.

Não existem presets nesta versão. Use `/bolt create` completo.

## Permissão

| Quem | O que pode |
| --- | --- |
| Console e função de datapack | criar, alterar, listar e remover qualquer efeito |
| Jogador operador, nível 2 ou mais | o mesmo |
| Jogador comum | nada, a menos que `allow_player_commands` esteja `true` |

Configuração do servidor, arquivo de config do mod:

| Chave | Tipo | Padrão | Mínimo | Máximo | Significado |
| --- | --- | --- | --- | --- | --- |
| `allow_player_commands` | boolean | `false` | | | se `true`, jogador comum cria efeito só em si mesmo |
| `max_effects_per_player` | int | `16` | `1` | `64` | máximo de efeitos por dono |
| `max_effects_per_level` | int | `64` | `1` | `256` | máximo de efeitos no mundo |
| `default_color` | string | `#FACB33` | | | cor padrão do brilho |
| `default_thickness` | float | `0.03` | `0.005` | `0.25` | espessura padrão |
| `default_jitter` | float | `0.15` | `0.0` | `1.0` | tremor padrão |
| `default_update_rate` | int | `5` | `1` | `20` | ticks entre mudanças do tremor |

Jogador comum, com `allow_player_commands=true`, só cria efeito em si mesmo. Não pode usar outra entidade como alvo nem outro dono.

## Regras gerais dos comandos

1. O id do efeito é único **por dono**. Dois jogadores podem ter o mesmo id.
2. Se o mesmo dono já tiver aquele id, `/bolt create` falha. Use `/bolt set` ou `/bolt remove` antes.
3. `/bolt set` altera opções. **Não** muda a forma. Para trocar `border` por `cube`, remova e crie de novo.
4. `/bolt set` **não** aceita `anchor`.
5. Opções podem vir em qualquer ordem, depois dos argumentos obrigatórios da forma.
6. Cada opção aparece como `nome valor`. Exemplo: `color #21c45a`.
7. Cores usam `#RRGGBB`, com `#` e 6 dígitos hexadecimais.
8. Booleanos aceitam só `true` ou `false`.
9. Coordenadas aceitam número, `~` e `^`, iguais aos comandos do Minecraft.
10. Entidade aceita `@s`, `@p`, `@a`, `@e`, `@r`, nome de jogador online ou UUID. O seletor precisa resolver **uma** entidade.
11. No chat, use Tab. O comando sugere formas, entidades, opções e valores comuns.
12. `duration 0` significa efeito infinito, até remove ou clear.
13. Tempo é em ticks. `20` ticks = 1 segundo.

### Id

| Campo | Tipo | Regra |
| --- | --- | --- |
| `id` | string | 1 a 64 caracteres, só `a-z`, `0-9`, `_`, `.`, `/`, `-` |

Válido: `parede`, `gh_time_wall`, `run-trail`.  
Inválido: `Parede`, `meu cubo`, `cubo!`.

### Dono

O dono padrão é quem executou o comando. Console usa um dono interno de console.

`owner <entidade>` troca o dono. Serve para um operador criar o efeito em nome de outro jogador.

Se dois donos tiverem o mesmo id, `/bolt set` e `/bolt remove` precisam de `owner <entidade>`.

## Comandos raiz

```mcfunction
/bolt create <id> <forma> ...
/bolt set <id> <opções>
/bolt set <id> owner <entidade> <opções>
/bolt remove <id>
/bolt remove <id> owner <entidade>
/bolt clear
/bolt clear <entidade>
/bolt list
/bolt list <id>
```

| Comando | Função |
| --- | --- |
| `/bolt create` | cria um efeito novo |
| `/bolt set` | altera opções de um efeito existente |
| `/bolt remove` | inicia o fade out e depois apaga o efeito |
| `/bolt clear` | remove todos os efeitos do executor |
| `/bolt clear <entidade>` | remove todos os efeitos daquele dono |
| `/bolt list` | lista id, forma, dono, dimensão e tempo restante |
| `/bolt list <id>` | lista só aquele id |

`/bolt remove <id> owner <entidade>` é só para operador, console ou função.

## Formas

Formas válidas, sempre em minúsculas:

| Forma | Comando | O que desenha |
| --- | --- | --- |
| `border` | `/bolt create <id> border <chunks\|blocks> <radius> [opções]` | cerca quadrada de raios |
| `follow` | `/bolt create <id> follow <entidade> [opções]` | rastro atrás da entidade |
| `aura` | `/bolt create <id> aura <entidade> [opções]` | raios curtos no corpo |
| `beam` | `/bolt create <id> beam <origem> <destino> [opções]` | raio entre dois pontos |
| `dome` | `/bolt create <id> dome <entidade> [opções]` | domo em volta da entidade |
| `cube` | `/bolt create <id> cube <alvo> [opções]` | cubo de raios nas 12 arestas |

`<origem>` e `<destino>` do beam, e `<alvo>` do cube, aceitam entidade **ou** `x y z`.

## Opções comuns

Valem para todas as formas, no create e no set.

| Opção | Tipo | Padrão | Mínimo | Máximo | Significado |
| --- | --- | --- | --- | --- | --- |
| `color` | string `#RRGGBB` | `#FACB33` | | | cor do brilho |
| `core` | string `#RRGGBB` | `#FFFFFF` | | | cor do núcleo |
| `thickness` | float | `0.03` | `0.005` | `0.25` | espessura do raio |
| `opacity` | float | `0.8` | `0.0` | `1.0` | transparência do brilho |
| `jitter` | float | `0.15` | `0.0` | `1.0` | tremor do raio. `0` deixa liso |
| `update_rate` | int | `5` | `1` | `20` | ticks entre mudanças do desenho. Valor maior pisca menos |
| `duration` | int | `0` | `0` | sem máximo no comando | duração em ticks. `0` = infinito |
| `fade_in` | int | `15` | `0` | sem máximo no comando | ticks para aparecer |
| `fade_out` | int | `15` | `0` | sem máximo no comando | ticks para sumir |
| `owner` | entidade | executor | | | dono do efeito |

## `border`

Cerca quadrada. Os raios circulam o perímetro em várias alturas.

```mcfunction
/bolt create <id> border chunks <radius> [opções]
/bolt create <id> border blocks <radius> [opções]
```

### Argumentos obrigatórios

| Argumento | Tipo | Valores | Significado |
| --- | --- | --- | --- |
| modo | string | `chunks` ou `blocks` | unidade do tamanho |
| `radius` | int | `chunks`: `0` a `8`. `blocks`: `1` a `128` | tamanho da área |

No modo `chunks`, `radius 2` cobre 5x5 chunks, igual à borda do Time Burst.  
No modo `blocks`, `radius` é a distância do centro até a borda, em blocos. `radius 4` gera um quadrado de 8x8.

O `radius` da borda é argumento posicional. **Não** use a opção `radius` na borda. A opção `radius` existe só para `dome` e `cube`.

### Opções da borda

| Opção | Tipo | Padrão | Mínimo | Máximo | Create | Set | Significado |
| --- | --- | --- | --- | --- | --- | --- | --- |
| `anchor` | string | `chunk` | | | sim | não | `chunk` ou `entity <entidade>` |
| `layers` | int | `5` | `1` | `16` | sim | sim | quantidade de andares de raio |
| `strands` | int | `2` | `1` | `8` | sim | sim | fios por andar |
| `follow_y` | boolean | `true` | | | sim | sim | se as alturas acompanham o Y da entidade |

Total de raios da borda = `layers * strands`.

### Âncora da borda

| Valor | Comportamento |
| --- | --- |
| `anchor chunk` | a área fica no chunk/bloco de onde o comando rodou. Padrão |
| `anchor entity <entidade>` | a área segue a entidade no X, Y e Z |

`follow_y` só vale com `anchor chunk`. Com `anchor chunk` e `follow_y true`, a cerca fica no mesmo X/Z, mas sobe e desce com o jogador. Com `follow_y false`, a altura fica travada no Y da criação.

Com `anchor entity`, a borda segue a entidade inteira. `follow_y` não desliga isso.

### Exemplos

```mcfunction
/bolt create parede border chunks 2 anchor chunk color #21c45a core #c8f7c0 layers 5 strands 2 fade_in 15 fade_out 15
/bolt create parede border chunks 2 follow_y false color #21c45a
/bolt create caixa border blocks 4 anchor entity @s color #FACB33 layers 5 strands 2
/bolt set parede follow_y false
/bolt set parede color #ff7a1a
```

## `follow`

Rastro de raios atrás da entidade, no estilo Flash. Só grava ponto novo quando a entidade se move.

```mcfunction
/bolt create <id> follow <entidade> [opções]
```

| Opção | Tipo | Padrão | Mínimo | Máximo | Significado |
| --- | --- | --- | --- | --- | --- |
| `strands` | int | `7` | `1` | `32` | quantidade de fios no corpo |
| `lifetime` | int | `10` | `1` | `200` | ticks que cada ponto do rastro dura |
| `min_speed` | float | `0.08` | sem mínimo no comando | sem máximo no comando | velocidade mínima para gravar ponto. `0` grava sempre |

O rastro começa um pouco atrás da entidade, para não atravessar o corpo para a frente.

Para reduzir o tremor:

```mcfunction
/bolt create rastro follow @s color #FACB33 strands 7 lifetime 12 jitter 0.04 update_rate 10
```

Parado, o rastro quase não aparece, a menos que `min_speed` seja `0`.

## `aura`

Raios curtos em volta do corpo.

```mcfunction
/bolt create <id> aura <entidade> [opções]
```

| Opção | Tipo | Padrão | Mínimo | Máximo | Significado |
| --- | --- | --- | --- | --- | --- |
| `strands` | int | `2` | `1` | `16` | quantidade de raios no corpo |

```mcfunction
/bolt create corpo aura @s color #FACB33 strands 4
```

## `beam`

Um raio entre dois pontos.

```mcfunction
/bolt create <id> beam <origem> <destino> [opções]
```

Cada ponta é:

- uma entidade, por exemplo `@s`
- ou três coordenadas, por exemplo `~ ~1 ~`

| Opção | Tipo | Padrão | Create | Set | Significado |
| --- | --- | --- | --- | --- | --- |
| `from_offset` | 3 floats `x y z` | `0 0 0` | sim | sim | deslocamento a partir da entidade de origem |
| `to_offset` | 3 floats `x y z` | `0 0 0` | sim | sim | deslocamento a partir da entidade de destino |

`beam` **não** aceita `strands`.

Se a ponta for coordenada, o ponto fica fixo no mundo. Se for entidade, o ponto acompanha a entidade.

```mcfunction
/bolt create raio beam ~ ~1 ~ ~8 ~1 ~ color #21c45a duration 40
/bolt create raio beam @s ~ ~1 ~ ~10 ~1 ~ color #21c45a duration 8
/bolt create raio beam @s @p from_offset 0 1 0 to_offset 0 1 0
```

## `dome`

Domo de raios em volta da entidade. O raio pode crescer ou encolher com o tempo.

```mcfunction
/bolt create <id> dome <entidade> [opções]
```

| Opção | Tipo | Padrão | Mínimo | Máximo | Significado |
| --- | --- | --- | --- | --- | --- |
| `radius` | float | `2` | `0.5` | `64` | raio inicial |
| `radius_end` | float | igual a `radius` | `0.5` | `64` | raio final |
| `grow` | int | `duration` se `duration > 0`, senão `40` | `0` | `1200` | ticks para ir de `radius` até `radius_end` |
| `layers` | int | `5` | `1` | `16` | anéis do domo |
| `strands` | int | `3` | `1` | `8` | fios por anel |

Se `radius_end` for omitido, o domo fica no tamanho de `radius`.  
Se `radius` for menor que `radius_end`, o domo cresce. Se for maior, encolhe.  
Depois de chegar em `radius_end`, o tamanho fica parado até o efeito acabar.  
`grow 0` pula a animação e usa `radius_end` na hora.

```mcfunction
/bolt create domo dome @s radius 2 radius_end 12 duration 80 color #21c45a
/bolt create domo dome @s radius 12 radius_end 2 duration 80 color #21c45a
/bolt create domo dome @s radius 8
/bolt create domo dome @s radius 2 radius_end 12 grow 40 layers 8 strands 4
/bolt set domo radius 6
```

No `/bolt set`, se o domo estava parado (`radius` igual a `radius_end`) e você mudar só `radius`, o `radius_end` acompanha e o domo continua parado no tamanho novo.

## `cube`

Cubo de raios nas 12 arestas. A base fica no Y do alvo. Largura, profundidade e altura são `radius * 2`.

```mcfunction
/bolt create <id> cube <entidade> [opções]
/bolt create <id> cube <x> <y> <z> [opções]
```

| Opção | Tipo | Padrão | Mínimo | Máximo | Create | Set | Significado |
| --- | --- | --- | --- | --- | --- | --- | --- |
| `radius` | float | `4` | `0.1` | `64` | sim | sim | metade do lado do cubo |
| `strands` | int | `2` | `1` | `8` | sim | sim | raios por aresta |
| `anchor` | string | `entity` se o alvo for entidade; `block` se o alvo for coordenada | | | sim | não | onde o cubo fica preso |

### Alvo e âncora do cubo

| Comando | Resultado |
| --- | --- |
| `cube @s` | segue essa entidade |
| `cube Steve` | segue esse jogador |
| `cube ~ ~ ~` | fica parado nessa posição |
| `anchor entity <entidade>` | passa a seguir a entidade |
| `anchor block` | trava na posição de criação |
| `anchor chunk` | trava no centro do chunk, no Y de criação |

```mcfunction
/bolt create cubo cube @s radius 4 color #FACB33
/bolt create cubo cube @s radius 0.5 color #FACB33
/bolt create cubo cube @e[type=minecraft:cow,limit=1,sort=nearest] radius 1
/bolt create cubo cube ~ ~ ~ radius 2 anchor block
/bolt create cubo cube @s radius 4 anchor chunk
/bolt set cubo radius 0.25
```

## O que `/bolt set` pode alterar

`/bolt set` aceita as opções comuns e as opções da forma, com estas exceções:

| Não pode no set | Motivo |
| --- | --- |
| forma | a forma só é definida no create |
| `anchor` | âncora só no create |
| modo `chunks`/`blocks` da borda | definido no create |
| `radius` posicional da borda | definido no create |
| entidade/coordenada original, exceto opções de offset do beam | definido no create |

Pode no set, conforme a forma:

| Forma | Opções extras no set |
| --- | --- |
| todas | `color`, `core`, `thickness`, `opacity`, `jitter`, `update_rate`, `duration`, `fade_in`, `fade_out` |
| `border` | `layers`, `strands`, `follow_y` |
| `follow` | `strands`, `lifetime`, `min_speed` |
| `aura` | `strands` |
| `beam` | `from_offset`, `to_offset` |
| `dome` | `radius`, `radius_end`, `grow`, `layers`, `strands` |
| `cube` | `radius`, `strands` |

`owner <entidade>` no set só serve para achar o efeito de outro dono. Não transfere o efeito.

## Tabela rápida de limites

| Campo | Tipo | Mínimo | Máximo | Onde vale |
| --- | --- | --- | --- | --- |
| id | string | 1 caractere | 64 caracteres | todos |
| `thickness` | float | `0.005` | `0.25` | todos |
| `opacity` | float | `0.0` | `1.0` | todos |
| `jitter` | float | `0.0` | `1.0` | todos |
| `update_rate` | int | `1` | `20` | todos |
| `duration` | int | `0` | sem máximo | todos |
| `fade_in` | int | `0` | sem máximo | todos |
| `fade_out` | int | `0` | sem máximo | todos |
| border `chunks` radius | int | `0` | `8` | `border` |
| border `blocks` radius | int | `1` | `128` | `border` |
| border `layers` | int | `1` | `16` | `border` |
| border `strands` | int | `1` | `8` | `border` |
| `follow_y` | boolean | `true` / `false` | | `border` |
| follow `strands` | int | `1` | `32` | `follow` |
| follow `lifetime` | int | `1` | `200` | `follow` |
| follow `min_speed` | float | sem limite | sem limite | `follow` |
| aura `strands` | int | `1` | `16` | `aura` |
| dome `radius` | float | `0.5` | `64` | `dome` |
| dome `radius_end` | float | `0.5` | `64` | `dome` |
| dome `grow` | int | `0` | `1200` | `dome` |
| dome `layers` | int | `1` | `16` | `dome` |
| dome `strands` | int | `1` | `8` | `dome` |
| cube `radius` | float | `0.1` | `64` | `cube` |
| cube `strands` | int | `1` | `8` | `cube` |

## Exemplos prontos

```mcfunction
/bolt create parede border chunks 2 anchor chunk color #21c45a core #c8f7c0 layers 5 strands 2 follow_y false
/bolt create caixa border blocks 6 anchor entity @s color #FACB33
/bolt create rastro follow @s color #FACB33 strands 7 lifetime 12 jitter 0.04 update_rate 10
/bolt create corpo aura @s color #FACB33 strands 4
/bolt create raio beam @s ~ ~1 ~ ~10 ~1 ~ color #21c45a duration 8
/bolt create domo dome @s radius 2 radius_end 12 duration 80 color #21c45a
/bolt create cubo cube @s radius 4 color #FACB33
/bolt create cubo_chao cube ~ ~ ~ radius 2 anchor block color #4fc3f7
/bolt set parede color #ff7a1a
/bolt set rastro jitter 0.02
/bolt list
/bolt remove parede
/bolt clear
```

Função de datapack, com o jogador como executor:

```mcfunction
execute as @s run bolt create gh_time_wall border chunks 2 anchor chunk color #21c45a core #c8f7c0
```

No datapack o comando vai **sem** a barra `/`.

## Erros comuns

| Mensagem | Causa |
| --- | --- |
| `Invalid bolt id` | id com maiúscula, espaço ou símbolo inválido |
| `Invalid bolt shape arguments` | faltou modo, radius, entidade ou coordenada |
| `Unknown or invalid option` | opção inexistente, ou opção de outra forma. Exemplo: `radius` na borda, `strands` no beam, `anchor` no set |
| `Value out of range` | número fora do mínimo/máximo |
| `Invalid color, expected #RRGGBB` | cor sem `#` ou sem 6 dígitos |
| `Bolt effect X already exists for this owner` | id repetido. Use `/bolt set` ou `/bolt remove` |
| `Bolt effect X was not found` | id inexistente, ou dono errado |
| `More than one owner has bolt effect X; specify owner` | dois donos com o mesmo id |
| `Could not resolve entity` | seletor vazio, entidade longe demais, ou nome inválido |
| `You can only create bolt effects on yourself` | jogador comum tentou alvo ou dono diferente |
| `You do not have permission to use /bolt` | jogador comum com `allow_player_commands=false` |
| máximo de efeitos | passou `max_effects_per_player` ou `max_effects_per_level` |

## Gramática para IA

Use exatamente estes tokens, em minúsculas, nesta ordem. Não invente opção, forma ou unidade.

```text
comando     := create | set | remove | clear | list
id          := [a-z0-9_./-]{1,64}
forma       := border | follow | aura | beam | dome | cube
entidade    := @s | @p | @a | @e | @r | nome_de_jogador | uuid
coord       := numero | ~ | ~numero | ^ | ^numero
xyz         := coord coord coord
cor         := #RRGGBB
bool        := true | false

create      := /bolt create id forma args_da_forma opcoes*
set         := /bolt set id [owner entidade] opcoes+
remove      := /bolt remove id [owner entidade]
clear       := /bolt clear [entidade]
list        := /bolt list [id]

border      := border (chunks|blocks) int
follow      := follow entidade
aura        := aura entidade
beam        := beam ponta ponta
dome        := dome entidade
cube        := cube (entidade | xyz)
ponta       := entidade | xyz

opcao_comum := color cor
             | core cor
             | thickness float
             | opacity float
             | jitter float
             | update_rate int
             | duration int
             | fade_in int
             | fade_out int
             | owner entidade

opcao_border_create := anchor chunk
                     | anchor entity entidade
                     | layers int
                     | strands int
                     | follow_y bool

opcao_border_set    := layers int
                     | strands int
                     | follow_y bool

opcao_follow        := strands int | lifetime int | min_speed float
opcao_aura          := strands int
opcao_beam          := from_offset float float float
                     | to_offset float float float
opcao_dome          := radius float
                     | radius_end float
                     | grow int
                     | layers int
                     | strands int
opcao_cube_create   := radius float
                     | strands int
                     | anchor chunk
                     | anchor block
                     | anchor entity entidade
opcao_cube_set      := radius float | strands int
```

Regras obrigatórias para gerar comando:

1. Não use `/bolt preset`. Esse comando não existe.
2. Não use `radius` em `border`, `follow`, `aura` ou `beam`.
3. Não use `strands` em `beam`.
4. Não use `anchor` em `set`.
5. Não use `follow_y` fora de `border`.
6. Não use `lifetime` ou `min_speed` fora de `follow`.
7. Não use `radius_end` ou `grow` fora de `dome`.
8. Não use `from_offset` ou `to_offset` fora de `beam`.
9. Não use `layers` fora de `border` e `dome`.
10. Respeite tipo, mínimo e máximo da tabela de limites.
11. Cor sempre `#` + 6 hex.
12. Um id novo por create. Se o id já existe, use `set` ou `remove`.
13. O efeito é visual. Não adicione dano, slow, tickrate ou partícula vanilla no comando `/bolt`.

## Instalação rápida

1. Coloque `gh_bolt-1.0.0.jar` em `mods` do cliente e do servidor.
2. Entre no mundo com permissão de operador.
3. Use Tab em `/bolt create` para ver as formas.
4. Teste `/bolt create parede border chunks 2 follow_y false`.
5. Remova com `/bolt clear`.
