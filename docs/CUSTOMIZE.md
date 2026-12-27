# 自訂說明

**繁體中文** | [English](CUSTOMIZE.en.md)

改完存檔，打 `/scenery reload` 就生效，之後生成的地方照新的長。寫錯的那一項會略過，後台會說是哪裡。

- [三分鐘加一個主題](#三分鐘加一個主題)
- [想要什麼，改哪裡](#想要什麼改哪裡)
- [可以直接抄的例子](#可以直接抄的例子)
- [每一項設定](#每一項設定)
- [隨機拼](#隨機拼)
- [不同地方長不同的](#不同地方長不同的)
- [礦物](#礦物)
- [檔案要注意什麼](#檔案要注意什麼)

## 三分鐘加一個主題

1. 在 `plugins/RandomScenery/themes` 開一個資料夾，例如 `my_trees`
2. 把 `.litematic`、`.nbt` 或 `.schem` 丟進去，檔名可以用中文
3. 打 `/scenery reload`，資料夾裡會多一份 `theme.yml`
4. 打 `/scenery place my_trees`，馬上看得到。不要就打 `/scenery undo`

測試箱子 `/scenery menu` 也會自己多出這一項。想分享給別人，把整個資料夾給他就好。

## 想要什麼，改哪裡

| 我想要 | 就寫 |
| --- | --- |
| 多一點、少一點 | `distance: 120`，數字越小越多 |
| 只在某些地方 | `biomes: [plains, forest]` |
| 長在天上 | `place: air` 和 `height: 55-80` |
| 樹根不要露出來 | `sink: 1` |
| 房子不要懸空 | `foundation: true` |
| 太常長不出來 | `slope: 6`，數字越大越不挑地面 |
| 箱子裡有東西 | `loot: minecraft:chests/simple_dungeon` |
| 石頭裡有礦 | `ores: normal` |
| 換顏色 | `swap: {oak_log: cherry_log}` |
| 鋪草、花或雪 | `cover: {short_grass: 25}` |
| 有的常見、有的稀有 | `weights: {small: 5, big: 1}` |
| 一次長好幾個，每次不一樣 | [隨機拼](#隨機拼) |
| 沙漠和雪地長不同的 | [不同地方長不同的](#不同地方長不同的) |

## 可以直接抄的例子

森林裡偶爾一棵大樹：

```yaml
name: 老樹 | Old trees
distance: 48
place: ground
sink: 1
biomes: ["*forest"]
stand-on: [grass_block, dirt, podzol]
```

平地上的小屋，箱子裡有東西：

```yaml
name: 小屋 | Huts
distance: 300
place: ground
slope: 5
foundation: true
biomes: [plains, meadow]
loot: minecraft:chests/village/village_plains_house
```

一個營地，每次的帳篷都不一樣：

```yaml
name: 營地 | Camps
distance: 400
place: ground
mix:
  - {files: [fire]}
  - {files: ["tent_*"], count: 2-4, gap: 2-5}
  - {files: [cart, crates, "log_*"], count: 3-6, gap: 1-8}
```

## 每一項設定

全部可以不寫。沒有特別說「最外面」的，都可以寫在組裡只改那一組。範圍寫成 `3` 或 `3-8`，有負數時寫成 `-15~16`。

| 參數 | 意思 | 沒寫的話 |
| --- | --- | --- |
| `name` | 名字，寫「中文 \| English」 | 資料夾的名字 |
| `enabled` | `false` 就不長。寫在組裡就只關那一組 | `true` |
| `distance` | 平均幾格一個，越小越密。只能寫在最外面 | `256` |
| `apart` | 兩個之間至少隔幾格。只能寫在最外面 | `distance` 的一半 |
| `chance` | 有幾成的機會真的長（%）。只能寫在最外面 | `100` |
| `place` | `ground` 地上、`water` 水面、`air` 天上、`underground` 地底 | `ground` |
| `height` | 天上：最低的地方離地幾格。地底：頂端在地面下幾格。地上和水上：往上抬幾格 | 天上 `55-80`，地底 `10-40`，其他 `0` |
| `sink` | 陷進地裡幾格 | `0` |
| `slope` | 地面最多差幾格 | `3` |
| `foundation` | 底下懸空的地方往下補到地面，最多 16 格 | `false` |
| `stand-on` | 只站在這些方塊上。寬 32 格以內的才看得到 | 都可以 |
| `biomes` | 只在這些生態域。`*` 代表任何字，前面加 `!` 就是不要 | 全部 |
| `worlds` | `normal`、`the_end`、`nether` 或世界的名字 | `normal` |
| `files` | 用哪些檔案，不用寫副檔名，可以寫資料夾和 `*` | 跟組同名的子資料夾，沒有的話就是全部 |
| `weights` | 哪個檔案比較常出現 | 每個都是 `1` |
| `mix` | 隨機拼，看下面 | 只放一塊 |
| `groups` | 不同地方長不同的，跟 `places` 資料夾一樣，看下面 | 不分組 |
| `weight` | 寫在組裡：同一個地方有好幾組可以長時，哪組比較常出現 | `1` |
| `turn` | 隨機轉方向 | `true` |
| `cover` | 在表面的土和草地上鋪一層，數字是百分之幾，例如 `{short_grass: 25, poppy: 2}` | 不鋪 |
| `swap` | 換掉方塊，例如 `{oak_log: cherry_log}`。兩邊的方向一樣就會照留 | 不換 |
| `ores` | `keep` 照檔案、`normal` 換成原版的比例、`none` 全部變石頭 | `keep` |
| `loot` | 箱子和木桶的戰利品表，例如 `minecraft:chests/simple_dungeon` | 空的 |
| `dig` | 檔案裡的空氣也算，把那裡挖空。只能寫在最外面 | `false` |
| `icon` | 測試箱子裡的圖示 | 從檔案裡挑 |

## 隨機拼

`mix` 的每一行是一種積木。第一行的第一塊放在中間，其他的往外找空位，大多往同一個方向延伸，不會疊在一起。

| 參數 | 意思 | 沒寫的話 |
| --- | --- | --- |
| `files` | 從哪些檔案抽 | 一定要寫 |
| `count` | 抽幾塊，例如 `0-2` | `1` |
| `gap` | 跟已經放好的隔幾格 | `4-10` |
| `rise` | 天上的：比第一塊高或低幾格 | `0` |
| `where` | 寫 `top` 就不放旁邊，改放在前面那些積木的上面，只站在土和草地上 | 放旁邊 |
| `every` | 放上面的：平均幾格地一個，越小越多。寫了就不看 `count` | 用 `count` |
| `sink` | 放上面的：往下埋幾格 | `0` |
| `slope` | 放上面的：底下的地最多差幾格 | `1` |
| `swap` | 只換這一行的方塊 | 照整組的 |
| `weights` | 哪個檔案比較常抽到 | 每個都是 `1` |

地上的每一塊各自站在自己的地面上，太斜的那塊不放。整組最遠伸到離中心 110 格。

一座長著樹的島，用 `cover` 再鋪上草和花：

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

內建的 `themes/sky_islands/places` 就是這樣做的，可以直接複製一份來改。

## 不同地方長不同的

在主題的資料夾裡開一個 `places` 資料夾。最外層的名字就是代號，一個檔案寫一種或很多種都可以，檔名隨便取，也可以再開子資料夾。例如 `places/cold.yml`：

```yaml
cold:
  name: 寒冷的 | Cold
  biomes: ["snowy_*"]
  sink: 2
```

主題裡有同名的子資料夾 `cold`，就會自己用那裡的檔案，不用寫 `files`。沒寫的項目照 `theme.yml` 的。刪掉的內建檔案不會再長回來。

也可以不開資料夾，直接在 `theme.yml` 寫 `groups`，內容一樣。兩邊同名時用 `theme.yml` 的。

同一批檔案也能用 `swap` 做出兩種顏色：

```yaml
groups:
  green: {biomes: [forest]}
  pink:
    biomes: [cherry_grove]
    swap: {oak_leaves: cherry_leaves, oak_log: cherry_log}
```

## 礦物

主題寫 `ores: normal`，石頭、深板岩、安山岩、閃長岩、花崗岩、凝灰岩裡就會長出原版比例的礦。原本檔案裡的礦會先拿掉。

比例寫在 `ores.yml`，是從原版 26.3 的區塊量出來的。一塊東西沒有地底那麼厚，所以把地表到基岩的分佈壓縮進地面以下 `squeeze` 格，越往底部，礦越深層。

| 參數 | 意思 |
| --- | --- |
| `top`、`bottom` | 壓縮原版的哪一段高度 |
| `squeeze` | 壓縮進地面以下幾格 |
| `percent` | 「原版高度 佔石頭的百分比」，中間的會自己算 |
| `vein` | 一脈大約幾塊 |
| `buried` | `true` 就不露在外面 |
| `extra-biomes`、`extra-percent` | 在這些生態域多給多少 |
| `block` | 換成別的方塊，沒寫就是「名字_ore」 |
| `enabled` | `false` 就不放這種 |

## 檔案要注意什麼

- 一個檔案最大 256 × 384 × 256。寬在 32 格以內的會看真的地面，也不會插進別的樹裡；更大的用地形的高度估，附近有村莊時可能碰到
- 只放方塊。實體、箱子內容、告示牌的字不會帶過來，箱子可以用 `loot`
- 四周的空氣會自動切掉。中間的空氣預設不動原本的方塊，要挖空就寫 `dig: true`
- 樹葉記得存成不會枯的（`persistent=true`），不然遠離樹幹的會掉
- 這個版本沒有的方塊會留空，後台會說是哪些
- 地獄有天花板，目前不適合放在地上，`place: ground` 請用在主世界和終界
- 已經決定要長、但只生成到一半的，會照原本的樣子長完，不受改設定影響
