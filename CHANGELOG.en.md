# Changes

[繁體中文](CHANGELOG.md) | **English**

## 1.1.0

- Clearer `/scenery go` messages. They always name the theme, as in "Sky Islands (Frozen ocean)", so it no longer sounds like a search for an ocean
- Commands take the theme first and then the kind, and Tab lists them step by step, so themes may share names. The name of a kind alone still works
- `/scenery go` with nothing after it goes to the nearest scenery of any theme
- Visiting things on the ground no longer stops inside hills or trees. For things underground you stop right above and are told how deep they are
- Theme settings rewritten: four settings to get going, the rest sorted by what you want, with Chinese and English in separate files
- The three Sky Islands settings you may want to change are now at the top
- Fixed the list of blocks to stand on, which did nothing. It is now called `stand-on`
- Removed `monsters`. Mobs spawn on the islands as in vanilla

## 1.0.0

- First version: drop `.litematic`, `.nbt` or `.schem` files into a folder in `themes` and they grow in newly generated land
- One folder and one settings file per theme, with random mixes, looks that follow the biome, block swaps and vanilla amounts of ore
- Comes with Sky Islands, with a look for each of 23 kinds of place
