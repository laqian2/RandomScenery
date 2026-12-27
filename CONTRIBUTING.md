# 一起改

**繁體中文** | [English](CONTRIBUTING.en.md)

## 回報問題

到 [Issues](https://github.com/laqian2/RandomScenery/issues/new/choose) 照表單填。有錯誤訊息的話，請附上 `logs/latest.log` 裡的那一段。

## 自己編譯

需要 JDK 25 和 Maven。

```
mvn package
```

做好的檔案在 `target/RandomScenery.jar`。

## 檔案在哪

| 位置 | 內容 |
| --- | --- |
| `src/main/java/me/qian2/scenery/` | 程式 |
| `src/main/java/me/qian2/shared/` | Random 系列插件共用的，正本在 [RandomEvents](https://github.com/laqian2/RandomEvents)，請不要改這裡 |
| `src/main/resources/` | 預設的設定檔 |
| `release/` | 自動更新讀這裡，請不要手動改 |

## 改之前

- 只用 Paper 和 Spigot 都有的功能。會碰到伺服器內部的只有 `Noise.java`，兩邊都一樣，問不到時要能照常運作。
- 只動新生成的區塊。生成在背景執行緒，不要在那裡載入區塊或等主執行緒。
- 新文字寫成「中文 | English」。
- 送出的內容會採用 [GPL v3](LICENSE)。
- 說明文件中英分頁，改了一邊，另一邊也要改。
