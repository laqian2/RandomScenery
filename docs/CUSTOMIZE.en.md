# Customizing

[繁體中文](CUSTOMIZE.md) | **English**

Save the file and type `/scenery reload`. Land generated from then on uses the new settings. Anything written wrong is skipped and the console says where.

- [A theme in three minutes](#a-theme-in-three-minutes)
- [What to change for what you want](#what-to-change-for-what-you-want)
- [Examples to copy](#examples-to-copy)
- [Every setting](#every-setting)
- [Random mixes](#random-mixes)
- [Different things in different places](#different-things-in-different-places)
- [Ores](#ores)
- [About the files](#about-the-files)

## A theme in three minutes

1. Make a folder in `plugins/RandomScenery/themes`, such as `my_trees`
2. Drop `.litematic`, `.nbt` or `.schem` files into it
3. Type `/scenery reload` and a `theme.yml` appears in the folder
4. Type `/scenery place my_trees` to see one right away, and `/scenery undo` to take it away

It also shows up in the test chest, `/scenery menu`. To share a theme, give people the whole folder.

## What to change for what you want

| I want | Write |
| --- | --- |
| More or fewer | `distance: 120`, smaller means more |
| Only in some places | `biomes: [plains, forest]` |
| Up in the sky | `place: air` and `height: 55-80` |
| No roots showing | `sink: 1` |
| No floating houses | `foundation: true` |
| It to grow more easily | `slope: 6`, larger is less picky about the ground |
| Something in the chests | `loot: minecraft:chests/simple_dungeon` |
| Ores in the stone | `ores: normal` |
| Other colours | `swap: {oak_log: cherry_log}` |
| Grass, flowers or snow on it | `cover: {short_grass: 25}` |
| Some common, some rare | `weights: {small: 5, big: 1}` |
| Several at once, different every time | [Random mixes](#random-mixes) |
| Different things in deserts and snow | [Different things in different places](#different-things-in-different-places) |

## Examples to copy

Now and then a big tree in the forest:

```yaml
name: 老樹 | Old trees
distance: 48
place: ground
sink: 1
biomes: ["*forest"]
stand-on: [grass_block, dirt, podzol]
```

Huts on flat land, with something in the chests:

```yaml
name: 小屋 | Huts
distance: 300
place: ground
slope: 5
foundation: true
biomes: [plains, meadow]
loot: minecraft:chests/village/village_plains_house
```

A camp with different tents every time:

```yaml
name: 營地 | Camps
distance: 400
place: ground
mix:
  - {files: [fire]}
  - {files: ["tent_*"], count: 2-4, gap: 2-5}
  - {files: [cart, crates, "log_*"], count: 3-6, gap: 1-8}
```

## Every setting

All of them are optional. Unless it says top level only, a setting can go inside a group to change just that group. Write ranges as `3` or `3-8`, and `-15~16` with negative numbers.

| Setting | Meaning | If left out |
| --- | --- | --- |
| `name` | Name, as "中文 \| English" | folder name |
| `enabled` | `false` turns it off. Inside a group, only that group | `true` |
| `distance` | Blocks between two of them on average, smaller means more. Top level only | `256` |
| `apart` | At least this many blocks between two. Top level only | half of `distance` |
| `chance` | Chance that one really grows (%). Top level only | `100` |
| `place` | `ground`, `water` (on the surface), `air` or `underground` | `ground` |
| `height` | Air: blocks from the ground to the lowest part. Underground: blocks from the surface down to the top. Ground and water: blocks to lift it | `55-80` in the air, `10-40` underground, otherwise `0` |
| `sink` | Blocks that sink into the ground | `0` |
| `slope` | How uneven the ground may be, in blocks | `3` |
| `foundation` | Fill the gap below down to the ground, up to 16 blocks | `false` |
| `stand-on` | Only on these blocks. Checked for pieces up to 32 blocks wide | any |
| `biomes` | Only in these biomes. `*` stands for anything, `!` in front means never | all |
| `worlds` | `normal`, `the_end`, `nether` or the name of a world | `normal` |
| `files` | Which files. No extension needed, folders and `*` work | the subfolder named like the group, otherwise all |
| `weights` | How often each file is picked | `1` each |
| `mix` | Random mixes, see below | a single piece |
| `groups` | Different things in different places, the same as the `places` folder, see below | no groups |
| `weight` | Inside a group: how often it is picked when several fit the same place | `1` |
| `turn` | Turn at random | `true` |
| `cover` | Lay these over soil and grass, in percent, such as `{short_grass: 25, poppy: 2}` | nothing |
| `swap` | Swap blocks, such as `{oak_log: cherry_log}`. Directions are kept when both have them | none |
| `ores` | `keep` as in the file, `normal` as common as in vanilla, `none` all stone | `keep` |
| `loot` | Loot table for chests and barrels, such as `minecraft:chests/simple_dungeon` | empty |
| `dig` | Air in the files counts too and digs out the space. Top level only | `false` |
| `icon` | Icon in the test chest | picked from the file |

## Random mixes

Each line of `mix` is one kind of piece. The first piece of the first line goes in the middle. The rest look for room around it, mostly trailing off in one direction, and never overlap.

| Setting | Meaning | If left out |
| --- | --- | --- |
| `files` | Which files to draw from | required |
| `count` | How many, such as `0-2` | `1` |
| `gap` | Blocks between it and what is already there | `4-10` |
| `rise` | In the air: how much higher or lower than the first piece | `0` |
| `where` | `top` puts it on the pieces before it instead of beside them, on soil and grass only | beside them |
| `every` | On top: one per this many blocks of ground, smaller means more. Used instead of `count` | use `count` |
| `sink` | On top: blocks to bury | `0` |
| `slope` | On top: how uneven the ground underneath may be | `1` |
| `swap` | Swap blocks in this line only | as in the group |
| `weights` | How often each file is drawn | `1` each |

On the ground, every piece stands at its own height and is left out where it is too steep. A group reaches at most 110 blocks from its middle.

An island with trees on it, and grass and flowers laid over the top with `cover`:

```yaml
place: air
height: 55-80
ores: normal
mix:
  - {files: [island]}
  - {files: ["small_*"], count: 1-3, gap: 4-9, rise: -12~12}
  - {files: ["pond_*"], where: top, count: 0-1, sink: 3, slope: 0}
  - {files: ["tree_*"], where: top, every: 60, gap: 3}
cover: {short_grass: 20, poppy: 2}
```

The files in `themes/sky_islands/places` work this way. Copy one and change it.

## Different things in different places

Make a folder called `places` inside the theme. The name at the start of a line is the id. A file can hold one or many, may be called anything, and can sit in subfolders. For example `places/cold.yml`:

```yaml
cold:
  name: 寒冷的 | Cold
  biomes: ["snowy_*"]
  sink: 2
```

If the theme has a subfolder with the same name, `cold`, its files are used and you need no `files`. Anything left out comes from `theme.yml`. Built-in files you delete stay gone.

You can also write `groups` in `theme.yml` with the same contents. If both have the same name, `theme.yml` wins.

`swap` makes two looks from the same files:

```yaml
groups:
  green: {biomes: [forest]}
  pink:
    biomes: [cherry_grove]
    swap: {oak_leaves: cherry_leaves, oak_log: cherry_log}
```

## Ores

With `ores: normal`, vanilla amounts of ore grow in stone, deepslate, andesite, diorite, granite and tuff. Ores already in the file are removed first.

The amounts are in `ores.yml` and were measured from vanilla 26.3 chunks. A piece is not as deep as the world, so everything from the surface to bedrock is squeezed into `squeeze` blocks below its surface. The further down, the deeper the ores.

| Setting | Meaning |
| --- | --- |
| `top`, `bottom` | Which part of the vanilla world to squeeze |
| `squeeze` | Into how many blocks below the surface |
| `percent` | "vanilla height, percent of stone". Heights in between are worked out |
| `vein` | Blocks in a vein, roughly |
| `buried` | `true` keeps it out of sight |
| `extra-biomes`, `extra-percent` | How much more to give in these biomes |
| `block` | Another block to use. The default is "name_ore" |
| `enabled` | `false` leaves this one out |

## About the files

- A file can be up to 256 × 384 × 256. Pieces up to 32 blocks wide look at the real ground and keep out of other trees. Larger ones go by the height of the terrain and may touch a nearby village
- Only blocks are placed. Entities, chest contents and sign texts are not carried over. Use `loot` for chests
- Air around the outside is trimmed. Air inside leaves the world as it is, unless you set `dig: true`
- Save leaves as `persistent=true`, or those far from a log will decay
- Blocks this version does not have are left out, and the console lists them
- The Nether has a ceiling, so `place: ground` is for the Overworld and the End for now
- Something already decided but only half generated is finished the way it began, whatever you change
