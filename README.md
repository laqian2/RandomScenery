# RandomScenery 世界造景

**繁體中文** | [English](README.en.md)

Minecraft 伺服器插件，支援 Paper、Spigot 26.3

[下載](https://github.com/laqian2/RandomScenery/raw/main/release/RandomScenery.jar) | [回報問題](https://github.com/laqian2/RandomScenery/issues/new/choose)

作者：qian2

![從真的生成出來的地圖切下一塊，不是遊戲截圖](docs/cover.png)

把投影檔丟進資料夾，它就會自己長在世界裡。樹、石頭、房子、天上的島都可以，每一次都是當場隨機拼的。

玩家不用裝任何東西，放進世界的全是原版方塊。

## 特色

- **丟檔案就會長**：讀得懂 Litematica 的 `.litematic`、結構方塊的 `.nbt`、WorldEdit 的 `.schem`
- **一個主題一個資料夾**：帶一份自己的設定，要多密、長在哪、哪些生態域都寫在那裡。別人做的主題，整個資料夾放進來就能用
- **當場隨機拼**：把檔案當積木，每次重抽哪幾塊、朝哪邊、隔多遠、差多高，不會疊在一起。樹、水池、石頭可以種在別的積木上，草、花、雪鋪在表面
- **站得穩**：地上的會看地面斜不斜，不插進別的樹裡，需要的話往下補地基
- **礦物跟原版一樣多**：可以把石頭裡的礦換成原版的比例，每次重抽，越深層的礦越靠底部
- **換顏色**：同一個檔案換掉幾種方塊，就是另一種樣子

內建主題 **天空群島**：島形、樹、水池、石頭、花草、礦物全部分開，生成的時候才組起來，兩座島不會一樣。有緩緩起伏的草坡、用天然石橋連起來的雙島、長著石峰的山島。27 種地方各有自己的樣子，離地 55～80 格，跟著地形高低走。

![九種地方的島，不是遊戲截圖](docs/islands.jpg)

## 不影響原版機制

- **只長在新生成的地方**，走過的地圖不會動。碰到舊區塊的那一組就不長，不會在交界被切掉一半
- 在伺服器生成區塊的背景執行緒做，平常沒有任何定時工作
- 不改原版的生態域、村莊、礦物和地形
- 拔掉插件，已經長出來的都還在，就是普通的方塊

## 安裝

1. [下載 RandomScenery.jar](https://github.com/laqian2/RandomScenery/raw/main/release/RandomScenery.jar)，放進伺服器的 `plugins` 資料夾
2. 重開伺服器，往沒去過的地方走

長出來的是真的方塊，裝到正式的世界之前請先備份。

預設是繁體中文。想換英文就把 `config.yml` 的 `language` 改成 `en_us`。

## 加自己的東西

1. 在 `plugins/RandomScenery/themes` 開一個新資料夾，把檔案丟進去
2. 打 `/scenery reload`，資料夾裡會多一份寫好說明的 `theme.yml`
3. 打 `/scenery place 資料夾名字` 馬上放一組來看，不要就 `/scenery undo`

完整的寫法看[自訂說明](docs/CUSTOMIZE.md)。

## 指令

權限 `scenery.admin`，預設是 OP。

| 指令 | 用途 |
| --- | --- |
| `/scenery menu [關鍵字]` | 打開測試箱子，左鍵放一個，右鍵去最近的一個 |
| `/scenery go [主題] [種類]` | 帶你去最近的一個，再打一次去下一個。什麼都不寫就是最近的任何一個 |
| `/scenery place [主題] [種類]` | 在這裡放一個來看 |
| `/scenery undo` | 拿掉剛才放的，最多往回十次 |
| `/scenery list`、`reload` | 看有哪些主題、重讀設定和檔案 |
| `/scenery update` | 更新（其他 Random 系列一起，加 `only` 就只更新這個） |

## 設定檔

| 檔案 | 內容 |
| --- | --- |
| `config.yml` | 語言、關掉哪些主題、更新 |
| `themes/` | 每個資料夾是一個主題 |
| `themes/sky_islands/places/` | 天空群島在每種地方的樣子，一種一個檔。刪掉就不會長 |
| `themes/example.yml` | 主題怎麼設定，先看前面四項就夠了 |
| `ores.yml` | 礦物的比例 |
| `messages.yml` | 訊息文字 |

更多說明：[自訂說明](docs/CUSTOMIZE.md)、[更新紀錄](CHANGELOG.md)、[一起改](CONTRIBUTING.md)

## 同系列

[旅行商團](https://github.com/laqian2/RandomCaravan)、[路上奇遇](https://github.com/laqian2/RandomEncounters)、[世界日常](https://github.com/laqian2/RandomEvents)、[隨機釣魚](https://github.com/laqian2/RandomFishing)。每個都能單獨裝。

授權：[GPL v3](LICENSE)
