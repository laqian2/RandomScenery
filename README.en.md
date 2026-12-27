# RandomScenery

[繁體中文](README.md) | **English**

A Minecraft server plugin for Paper and Spigot 26.3

[Download](https://github.com/laqian2/RandomScenery/raw/main/release/RandomScenery.jar) | [Report a problem](https://github.com/laqian2/RandomScenery/issues/new/choose)

Author: qian2

![A slice of a really generated world, not a screenshot](docs/cover.png)

Drop a schematic into a folder and it grows in your world by itself. Trees, rocks, houses, islands in the sky: every one is put together at random, on the spot.

Players install nothing, and everything placed is a vanilla block.

## Features

- **Drop files in and they grow**: reads `.litematic` from Litematica, `.nbt` from structure blocks and `.schem` from WorldEdit
- **One folder per theme**: with its own settings for how often, where and in which biomes. To use somebody else's theme, copy the folder in
- **Mixed on the spot**: files are building pieces. Which ones, which way they face, how far apart and how high are drawn again every time, and they never overlap. Trees, ponds and rocks can stand on other pieces, with grass, flowers or snow over the top
- **Stands properly**: things on the ground check the slope, keep out of other trees, and can fill in a foundation
- **Ores as common as in vanilla**: optionally swaps the ores in stone for vanilla amounts, drawn again each time, with deeper ores nearer the bottom
- **New colours**: swap a few blocks and one file becomes another look

The built-in theme is **Sky Islands**. Shapes, trees, ponds, rocks, flowers and ores are all separate and only come together when the land is generated, so no two islands are alike. There are gentle grassy slopes, pairs joined by a natural stone bridge, and islands with a rocky peak. 27 kinds of place have their own look, 55 to 80 blocks above the ground and following its height.

![Islands over nine kinds of place, not a screenshot](docs/islands.jpg)

## Leaves vanilla alone

- **Only grows in newly generated land.** Existing map never changes. A group that would touch old chunks is skipped, so nothing is cut in half at the border
- Works on the server's own world generation threads, with no timers running the rest of the time
- Does not touch vanilla biomes, villages, ores or terrain
- Remove the plugin and everything that has grown stays, as ordinary blocks

## Installing

1. [Download RandomScenery.jar](https://github.com/laqian2/RandomScenery/raw/main/release/RandomScenery.jar) into the server's `plugins` folder
2. Restart, then travel somewhere new

What grows is made of real blocks, so back up a world you care about first.

The default language is Traditional Chinese. For English, set `language` in `config.yml` to `en_us`.

## Adding your own

1. Make a new folder in `plugins/RandomScenery/themes` and drop your files into it
2. Type `/scenery reload`. A `theme.yml` with every setting explained appears in the folder
3. Type `/scenery place folder_name` to see one right away, and `/scenery undo` to take it away

Everything you can write is in the [customizing guide](docs/CUSTOMIZE.en.md).

## Commands

Permission `scenery.admin`, given to operators by default.

| Command | Use |
| --- | --- |
| `/scenery menu [word]` | Open the test chest. Left-click places one, right-click takes you to the nearest |
| `/scenery go [theme] [kind]` | Go to the nearest one, and type it again for the next. With nothing after it, the nearest of any theme |
| `/scenery place [theme] [kind]` | Place one here to look at |
| `/scenery undo` | Take away the last one you placed, up to ten times |
| `/scenery list`, `reload` | See the themes, read settings and files again |
| `/scenery update` | Update, along with the other Random plugins. Add `only` for just this one |

## Files

| File | Contents |
| --- | --- |
| `config.yml` | Language, themes to turn off, updates |
| `themes/` | Each folder is a theme |
| `themes/sky_islands/places/` | How Sky Islands looks over each kind of place, one file each. Delete one to have none there |
| `themes/example.yml` | How to set up a theme. The first four settings are all you need |
| `ores.yml` | How common ores are |
| `messages.yml` | Texts |

More: [customizing guide](docs/CUSTOMIZE.en.md), [changes](CHANGELOG.en.md), [contributing](CONTRIBUTING.en.md)

## The same series

[RandomCaravan](https://github.com/laqian2/RandomCaravan), [RandomEncounters](https://github.com/laqian2/RandomEncounters), [RandomEvents](https://github.com/laqian2/RandomEvents) and [RandomFishing](https://github.com/laqian2/RandomFishing). Each works on its own.

License: [GPL v3](LICENSE)
