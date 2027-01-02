# 設定說明

[返回首頁](index.md) · [指令與選單](Commands.md)

這篇講三件事：設定檔在哪裡、每個欄位是什麼意思、改完怎麼確認生效。指令的完整用法見[指令與選單](Commands.md)。

## 先看預設會發生什麼

裝好 EClean、不改任何設定時，normal 預設的實際效果：

| 模組 | 範本預設 | 實際效果 |
| --- | --- | --- |
| `drop` | `enabled: true`、`mode: keep-matching`、`matchers: []` | 清掉所有未受保護的掉落物 |
| `living` | `enabled: true`、`mode: remove-matching`、`matchers: []` | 不清任何生物 |
| `chunkDensity` | `enabled: true`、`entityLimits: {}` | 不刪除實體 |
| `trashcan` | `enabled: true`、`clearIntervalSeconds: 600` | 回收被清理的掉落物，項目保留 600 秒；重新啟動後內容遺失 |

> **注意：** `drop.mode: keep-matching` 加上 `matchers: []` 不是「什麼都不清」，而是「所有未受保護的掉落物都不保留」。預設 `protectEnchanted`、`protectLore`、`protectWrittenBook` 都是 `false`，所以附魔物品、帶有 lore 的物品與成書也會被清走（預設會先進入垃圾桶）。上線前請先執行 `/eclean clean --preview`。

## 設定檔在哪裡

下表中的路徑都相對於伺服器的 EClean 資料目錄：

| 平台 | 資料目錄 | 預設設定檔 |
| --- | --- | --- |
| Paper / Folia / Purpur | `plugins/EClean-Modern/` | `config/normal/config.yml` |
| Fabric / NeoForge | `config/eclean/` | `config/normal/config.yml` |
| Velocity 代理 | `plugins/eclean/config-sync/` | 見 [Velocity 集中設定](Velocity.md) |

資料目錄根部的 `config.yml` 只負責選擇預設：

```yaml
profile: normal
```

- `normal`（預設）：單一檔案 `config/normal/config.yml`，適合大多數伺服器。也可以在裡面寫入選用的 `advanced` 節點。
- `dev`：依功能拆分到多個檔案，適合需要查看完整欄位的服主。它不是開發/測試模式，不會放寬任何清理保護。

`dev` 的檔案對應關係：

| 檔案 | 內容 |
| --- | --- |
| `config/dev/config.yml` | `global` |
| `config/dev/cleanup.yml` | `cleanup` |
| `config/dev/drop.yml` | `drop` |
| `config/dev/living.yml` | `living` |
| `config/dev/chunk-density.yml` | `chunkDensity` |
| `config/dev/trashcan.yml` | `trashcan` |
| `config/dev/per-world.yml` | `perWorld` |
| `config/dev/advanced.yml` | `advanced` |

兩套預設支援相同的完整欄位，彼此不繼承。切換預設會替換整組清理規則。

切換方式：

- 修改根目錄 `config.yml` 的 `profile: normal|dev`，然後重新啟動；或
- 執行 `/eclean config profile normal|dev`，立即切換並熱重載。

常用檢查指令：

| 指令 | 作用 |
| --- | --- |
| `/eclean config show` | 查看目前預設與設定檔路徑 |
| `/eclean config validate` | 唯讀驗證磁碟上的目前預設與語言檔案，不遷移、不建立檔案、不啟用服務 |
| `/eclean config diff` | 比對執行中的設定與磁碟上的候選設定，顯示變更及舊/新值，不重載 |
| `/eclean config effective [世界名稱]` | 查看執行中的規則；指定世界後列出該世界的開關、距離與週期覆寫及來源 |
| `/eclean reload` | 驗證並套用設定與語言 |

首次從舊版升級時，EClean 會先驗證舊設定，把既有的保護規則、停用世界與功能開關遷移到 `normal`，並把原檔案永久保留在 `config-backup-<時間戳>/`。缺少的舊功能設定不會自動啟用清理；無法辨識的欄位需要先修正。

## 一份完整的 normal 設定範例

下面列出 normal 支援的全部欄位，值都是預設值。你可以整段複製後按需求刪改；省略的欄位會使用內建預設值。

```yaml
global:
  language: zh_cn
  debug: false
  debugCooldownMillis: 1000

cleanup:
  intervalSeconds: 600
  cron: null
  cleanWhenNoPlayers: true
  broadcastWhenNoPlayers: true
  alertEnabled: false
  alertEntityThreshold: 500
  alertCheckIntervalSeconds: 600

drop:
  enabled: true
  disabledWorlds: []
  mode: keep-matching
  protectEnchanted: false
  protectLore: false
  protectWrittenBook: false
  matchers: []
  maxDistance: null
  typeRules: {}

living:
  enabled: true
  disabledWorlds: []
  mode: remove-matching
  settings:
    cleanNamed: false
    cleanLeashed: false
    cleanMounted: false
  protectTamed: true
  protectAllay: true
  matchers: []
  maxDistance: null
  typeRules: {}

chunkDensity:
  enabled: true
  disabledWorlds: []
  protectTamed: true
  protectAllay: true
  settings:
    cleanNamed: false
    cleanLeashed: false
    cleanMounted: false
  alertThreshold: 50
  entityLimits: {}

trashcan:
  enabled: true
  collectFromDropCleanup: true
  clearIntervalSeconds: 600
  stacking:
    enabled: true
    sortByCount: true
    showRemainingTimeInLore: true
  despawnRecovery:
    enabled: false
    disabledWorlds: []
    matchers: []

perWorld:
  worlds: {}

advanced:
  menu:
    primaryColor: "<gold>"
    secondaryColor: "<gray>"
    accentColor: "<yellow>"
  scheduler:
    cleanupTickIntervalTicks: 20
    trashcanTickIntervalTicks: 20
    chunkScanBatchSize: 100
    chunkScanIntervalTicks: 10
  papi:
    enabled: true
  bStats:
    enabled: true
  update:
    enabled: true
```

## 欄位速查

### global

| 欄位 | 預設值 | 說明 |
| --- | --- | --- |
| `language` | `zh_cn` | 主控台、非玩家來源與沒有可用翻譯的玩家使用的語言；玩家預設跟隨用戶端語言 |
| `debug` | `false` | 是否輸出除錯訊息；也可以用 `/eclean debug` 臨時切換 |
| `debugCooldownMillis` | `1000` | 相同除錯訊息的合併時間視窗（毫秒），必須 ≥ 0 |
| `updateCheck` | `true` | 舊版更新檢查開關，仍相容；新設定建議使用 `advanced.update.enabled` |

### cleanup

| 欄位 | 預設值 | 說明 |
| --- | --- | --- |
| `intervalSeconds` | `600` | 自動清理間隔（秒），必須 ≥ 1；啟用 `cron` 時忽略 |
| `cron` | `null` | Quartz Cron，例如 `0 0 3 * * ?`；`null` 或空字串表示使用間隔排程 |
| `cleanWhenNoPlayers` | `true` | 沒有玩家在線時是否照常自動清理；設為 `false` 只限制自動清理，管理員仍可手動執行 |
| `broadcastWhenNoPlayers` | `true` | 沒有玩家在線時是否照常廣播清理公告 |
| `alertEnabled` | `false` | 是否開啟依世界、依實體類型的數量提醒 |
| `alertEntityThreshold` | `500` | 數量達到該值時提醒，必須 ≥ 0；依「世界 + 實體類型」分別統計，達到即觸發 |
| `alertCheckIntervalSeconds` | `600` | 數量提醒的檢查間隔（秒），必須 ≥ 1 |

### drop

| 欄位 | 預設值 | 說明 |
| --- | --- | --- |
| `enabled` | `true` | 是否啟用掉落物清理；設為 `false` 後自動與手動掉落物清理都不會刪除東西 |
| `disabledWorlds` | `[]` | 不參與掉落物清理的世界，整串比對的正規表示式 |
| `mode` | `keep-matching` | `remove-matching` 只清比對項目；`keep-matching` 保留比對項目、清除其餘 |
| `blacklistMode` | `false` | 舊版欄位；明確的 `mode` 優先，新設定不要再使用 |
| `protectEnchanted` | `false` | 保護附魔物品 |
| `protectLore` | `false` | 保護帶有 lore 的物品 |
| `protectWrittenBook` | `false` | 保護已簽名的成書，以及已有內容的書與筆；空白的書與筆仍依其他規則處理 |
| `matchers` | `[]` | 比對物品類型的正規表示式清單，整串比對 |
| `maxDistance` | `null` | 只清理距最近玩家超過該值（公尺）的掉落物；`null` 表示不限制 |
| `typeRules` | `{}` | 依物品類型精確覆寫；鍵是精確類型名稱，可寫 `enabled` 與 `maxDistance` |

`typeRules` 範例：

```yaml
drop:
  maxDistance: 8
  typeRules:
    DIAMOND:
      enabled: false
    DIRT:
      maxDistance: 4
```

`DIAMOND` 不參與掉落物清理；`DIRT` 距最近玩家超過 4 格才清理；其他類型使用全域的 `maxDistance: 8`。`typeRules` 的 `maxDistance` 優先於全域距離與 `perWorld` 距離。

### living

| 欄位 | 預設值 | 說明 |
| --- | --- | --- |
| `enabled` | `true` | 是否啟用生物清理 |
| `disabledWorlds` | `[]` | 不參與生物清理的世界，整串比對的正規表示式 |
| `mode` | `remove-matching` | 同 `drop.mode` |
| `blacklistMode` | `true` | 舊版欄位；明確的 `mode` 優先 |
| `settings.cleanNamed` | `false` | 是否清理有自訂名稱的生物 |
| `settings.cleanLeashed` | `false` | 是否清理被拴繩的生物 |
| `settings.cleanMounted` | `false` | 是否清理騎乘中或被騎乘的生物 |
| `protectTamed` | `true` | 保護已馴服生物 |
| `protectAllay` | `true` | 保護悅靈 |
| `matchers` | `[]` | 比對實體類型的正規表示式清單，整串比對 |
| `maxDistance` | `null` | 只清理距最近玩家超過該值的生物；`null` 表示不限制 |
| `typeRules` | `{}` | 依實體類型精確覆寫；鍵是精確類型名稱，可寫 `enabled` 與 `maxDistance` |

### chunkDensity

| 欄位 | 預設值 | 說明 |
| --- | --- | --- |
| `enabled` | `true` | 是否啟用密集區塊清理 |
| `disabledWorlds` | `[]` | 不參與密集清理的世界，整串比對的正規表示式 |
| `protectTamed` | `true` | 保護已馴服生物；這是密度模組自己的設定，與 `living` 不會互相覆寫 |
| `protectAllay` | `true` | 保護悅靈 |
| `settings.cleanNamed` | `false` | 是否允許密度規則清理有自訂名稱的生物 |
| `settings.cleanLeashed` | `false` | 是否允許清理被拴繩的生物 |
| `settings.cleanMounted` | `false` | 是否允許清理騎乘中或被騎乘的生物 |
| `alertThreshold` | `50` | 區塊內單一實體類型數量嚴格超過該值時警示；計數包含受保護實體 |
| `entityLimits` | `{}` | 依區塊、依實體類型設定上限；鍵是正規表示式，值為非負整數；為空時不刪除實體 |

`chunkDensity` 只統計與清理生物（不含玩家與掉落物）。保護設定先過濾，再套用 `entityLimits`：比對同一個正規表示式的多類實體共用該上限；重疊規則依設定順序依序執行，前面的規則已經刪掉的物件不會再計入後面的規則。`alertThreshold` 的計數發生在保護過濾之前，所以受保護實體也會計入警示數量。

### trashcan

| 欄位 | 預設值 | 說明 |
| --- | --- | --- |
| `enabled` | `true` | 是否啟用共享垃圾桶；關閉後掉落物清理直接刪除，不回收 |
| `collectFromDropCleanup` | `true` | 掉落物清理時是否回收進垃圾桶；需要 `trashcan.enabled` 也為 `true` |
| `clearIntervalSeconds` | `600` | 每個合併項目的存活秒數，必須 ≥ 1；`null` 表示本次處理程序內不依時間過期 |
| `stacking.enabled` | `true` | 相同物品是否自動合併為一個項目 |
| `stacking.sortByCount` | `true` | 是否依數量遞減排列項目 |
| `stacking.showRemainingTimeInLore` | `true` | 是否在項目說明中顯示剩餘存活時間 |
| `despawnRecovery.enabled` | `false` | 是否回收自然消失的掉落物；需要 `trashcan.enabled` |
| `despawnRecovery.disabledWorlds` | `[]` | 不參與自然消失回收的世界，整串比對的正規表示式 |
| `despawnRecovery.matchers` | `[]` | 要回收的物品類型正規表示式，整串比對；為空時不回收任何物品 |

垃圾桶是記憶體儲存：內容、到期時間、歷史與累計刪除計數都不會跨伺服器重新啟動保留。併入新物品不會延長既有項目的到期時間。

### perWorld

| 欄位 | 預設值 | 說明 |
| --- | --- | --- |
| `worlds.<世界名稱>.enabled` | 未設定 | 設為 `false` 時，該世界的掉落物、生物與密集清理都不參與自動與手動清理，也不參與自動排程 |
| `worlds.<世界名稱>.intervalSeconds` | 未設定 | 覆寫該世界的自動清理間隔（秒），必須 ≥ 1；不能與 `cleanup.cron` 同時使用 |
| `worlds.<世界名稱>.dropMaxDistance` | 未設定 | 覆寫該世界的 `drop.maxDistance` |
| `worlds.<世界名稱>.livingMaxDistance` | 未設定 | 覆寫該世界的 `living.maxDistance` |

`perWorld.worlds` 的鍵是精確世界名稱，不是正規表示式。Paper / Folia / Purpur 使用世界資料夾名稱，例如 `world`、`world_nether`；Fabric / NeoForge 使用維度 ID，例如 `minecraft:overworld`、`minecraft:the_nether`。包含冒號的鍵在 YAML 中要加引號。

### advanced

| 欄位 | 預設值 | 說明 |
| --- | --- | --- |
| `menu.primaryColor` | `<gold>` | 選單標題顏色；必須是單一 MiniMessage 顏色標籤 |
| `menu.secondaryColor` | `<gray>` | 說明文字顏色 |
| `menu.accentColor` | `<yellow>` | 操作提示顏色 |
| `scheduler.cleanupTickIntervalTicks` | `20` | 清理計時器檢查間隔（tick），1–1200；不改變 `intervalSeconds` 的實際秒數 |
| `scheduler.trashcanTickIntervalTicks` | `20` | 垃圾桶過期檢查間隔（tick），1–1200；不改變項目的實際到期時間 |
| `scheduler.chunkScanBatchSize` | `100` | 每次掃描每批最多提交的區塊數量，1–1000 |
| `scheduler.chunkScanIntervalTicks` | `10` | 上一批完成後到下一批提交的等待 tick，1–1200 |
| `papi.enabled` | `true` | 是否註冊 PlaceholderAPI 擴充功能；僅 Paper / Folia / Purpur，且需要安裝 PAPI |
| `bStats.enabled` | `true` | 是否啟用 bStats 統計回報 |
| `update.enabled` | `true` | 是否檢查更新；舊的 `global.updateCheck: false` 也會關閉 |

## 模式與比對規則

### 兩種清理模式

| `mode` | `matchers` 為空 | `matchers` 非空 |
| --- | --- | --- |
| `remove-matching` | 不清任何物件 | 只清比對到的物件 |
| `keep-matching` | 清所有未受保護的物件 | 保留比對到的物件，清除其餘未受保護物件 |

這裡的「保護」包括該模組自己的保護設定：`protectEnchanted`、`protectLore`、`protectWrittenBook`、`protectTamed`、`protectAllay`、`settings.*`，以及 `typeRules` 中 `enabled: false` 的類型。

### 正規表示式怎麼寫

`matchers`、`disabledWorlds`、`entityLimits` 的鍵都是 Java 正規表示式，並且是**整串比對**，不是「包含」。常用寫法：

| 寫法 | 實際比對到 |
| --- | --- |
| `DIAMOND` | 只有 `DIAMOND`，不比對 `DIAMOND_BLOCK`、`DIAMOND_ORE` |
| `DIAMOND.*` | `DIAMOND`、`DIAMOND_BLOCK`、`DIAMOND_ORE` 等 |
| `ZOMBIE` | 只有 `ZOMBIE`，不比對 `ZOMBIE_VILLAGER` |
| `ZOMBIE.*` | `ZOMBIE`、`ZOMBIE_VILLAGER` 等 |
| `.*` | 全部 |
| `EXAMPLE:.*` | 命名空間為 `EXAMPLE` 的全部模組類型 |
| `world.*` | `world`、`world_nether`、`world_the_end` 等世界名稱 |

- 原版類型名稱不帶命名空間，例如 `DIAMOND`、`ZOMBIE`。
- 模組類型是大寫的 `命名空間:路徑`，例如 `EXAMPLE:CUSTOM_MOB`。
- `typeRules` 與 `perWorld.worlds` 的鍵是精確字串，不是正規表示式。
- YAML 中建議為正規表示式鍵加引號，尤其是包含 `*`、`?`、`[` 等字元時，例如 `"ZOMBIE.*": 30`。

### 距離限制

`drop.maxDistance` 與 `living.maxDistance` 表示：只有距最近玩家**超過**該值的物件才會被清理。`null` 表示不限制。沒有玩家在線時依「超過」處理，因此會被清理。`typeRules` 裡的 `maxDistance` 優先於全域值與 `perWorld` 覆寫值。

## 常見情境

### 只清石頭與泥土的掉落物

```yaml
drop:
  enabled: true
  mode: remove-matching
  matchers: ["STONE", "DIRT"]
living:
  enabled: false
chunkDensity:
  enabled: false
```

`STONE` 不會比對 `STONE_SLAB`；要連變體一起清就寫 `STONE.*`。

### 只清殭屍（含殭屍村民等）

```yaml
drop:
  enabled: false
chunkDensity:
  enabled: false
living:
  enabled: true
  mode: remove-matching
  matchers: ["ZOMBIE.*"]
```

如果只想清普通殭屍，寫 `ZOMBIE`。

### 某個世界完全不清理

```yaml
perWorld:
  worlds:
    world_nether:
      enabled: false
```

Fabric / NeoForge：

```yaml
perWorld:
  worlds:
    "minecraft:the_nether":
      enabled: false
```

也可以在每個模組的 `disabledWorlds` 裡單獨排除，例如 `drop.disabledWorlds: ["world_nether"]`；但 `perWorld.worlds.<世界名稱>.enabled: false` 會同時關掉該世界的掉落物、生物與密集清理。

### 改自動清理間隔

```yaml
cleanup:
  intervalSeconds: 1800
  cron: null
```

如果原本寫了 `cron`，要先改成 `null`。如果 `perWorld` 裡給某個世界寫了 `intervalSeconds`，不能同時啟用 `cleanup.cron`。

### 每天凌晨 3 點清理

```yaml
cleanup:
  cron: "0 0 3 * * ?"
  intervalSeconds: 600
```

啟用 `cron` 後，`intervalSeconds` 不再決定自動清理時間。`cron` 使用 Quartz 格式，不是 Linux crontab 的五段格式。`perWorld` 中不能再寫 `intervalSeconds`，否則驗證會失敗。

### 保護命名、馴服、拴繩、騎乘生物

```yaml
living:
  protectTamed: true
  protectAllay: true
  settings:
    cleanNamed: false
    cleanLeashed: false
    cleanMounted: false
chunkDensity:
  protectTamed: true
  protectAllay: true
  settings:
    cleanNamed: false
    cleanLeashed: false
    cleanMounted: false
```

`living` 與 `chunkDensity` 各有一套保護設定，互不繼承。只改其中一個模組，不會影響另一個。

### 只清距離玩家較遠的掉落物

```yaml
drop:
  maxDistance: 8
```

距最近玩家不超過 8 格的掉落物不會被清理，超過 8 格才清理。沒有玩家在線時，所有掉落物都依「超過」處理。

### 關閉更新檢查與 bStats

```yaml
advanced:
  update:
    enabled: false
  bStats:
    enabled: false
```

舊設定裡的 `global.updateCheck: false` 仍會關閉更新檢查；新設定推薦使用 `advanced.update.enabled`。

### 掉落物清理不回收，直接刪除

```yaml
trashcan:
  enabled: false
```

或者保留垃圾桶，但關閉掉落物回收：

```yaml
trashcan:
  enabled: true
  collectFromDropCleanup: false
```

兩者關閉任意一個，掉落物清理都會直接刪除，不再進入垃圾桶。

### 垃圾桶不依時間過期

```yaml
trashcan:
  clearIntervalSeconds: null
```

只在目前伺服器處理程序內不過期；重新啟動後仍然全部遺失。

### 回收自然消失的掉落物

```yaml
trashcan:
  enabled: true
  despawnRecovery:
    enabled: true
    disabledWorlds: []
    matchers: ["DIAMOND", "DIAMOND.*"]
```

只回收比對到的物品類型；`matchers` 為空時不會回收任何物品。只處理自然消失，不處理玩家撿起或被清理掉的掉落物。

### 開啟實體數量提醒

```yaml
cleanup:
  alertEnabled: true
  alertEntityThreshold: 500
  alertCheckIntervalSeconds: 600
```

依世界、依實體類型統計，數量達到門檻時提醒擁有 `eclean.alerts` 權限的線上玩家。它與 `chunkDensity.alertThreshold` 不是同一回事：後者依區塊內單一實體類型計數，只在密度清理結果中提示。

### 暫時關閉所有清理

```yaml
drop:
  enabled: false
living:
  enabled: false
chunkDensity:
  enabled: false
```

關閉模組也會讓手動 `/eclean clean ...` 不再刪除對應模組的物件。目前沒有單獨的「只關閉自動清理」開關；需要保留手動清理時，請不要關閉模組，並注意自動清理仍會依間隔或 Cron 執行。

## 改完怎麼驗證，改壞了怎麼辦

建議順序：

1. `/eclean config validate`：只檢查磁碟上的目前預設與語言檔案，不套用修改。
2. `/eclean config diff`：查看哪些欄位與執行中的設定不同，不重載。
3. `/eclean reload`：驗證並套用設定與語言；失敗時繼續使用上一次有效的設定。
4. `/eclean config effective [世界名稱]`：確認執行中的規則、世界覆寫與來源。
5. `/eclean clean --preview`：預覽實際會被清理的物件，不刪除、不寫入歷史、不更改倒數計時。

如果首次啟動載入失敗，自動與手動清理及回收會暫停，修正檔案後執行 `/eclean reload` 即可恢復。誤刪既有設定檔也會報錯，不會重新產生可能擴大刪除範圍的預設規則。

修改大範圍規則前，建議先複製一份資料目錄或至少複製 `config/` 目錄。舊版升級產生的 `config-backup-<時間戳>/` 會永久保留，不要把它當作執行中的設定繼續編輯。

## 語言與介面

- 子伺服器依每位玩家的 Minecraft 用戶端語言顯示指令回覆、選單、清理公告與警示，不需要用戶端模組。切換語言後，已開啟的選單可關閉再開啟。
- 主控台、非玩家指令來源與沒有可用翻譯的玩家使用 `global.language`，預設 `zh_cn`。
- 內建語言：`zh_cn`、`zh_tw`、`en_us`、`ja_jp`、`ko_kr`、`de_de`、`fr_fr`、`es_es`、`pt_br`、`ru_ru`。同語言的其他地區會使用對應翻譯，例如 `zh_hk` 使用繁中、`es_mx` 使用西語、`en_gb` 使用英語。
- 可以在資料目錄的 `lang/<語言代碼>.yml` 中覆寫部分文案或新增語言，例如 `lang/fr_ca.yml`。保留 `{world}` 等佔位符與 MiniMessage 標籤，儲存後執行 `/eclean reload`。缺少或不相容的項目會退回內建或伺服器語言；格式錯誤的附加語言檔案會記錄警告並略過，既有翻譯檔案不會被覆寫。
- 實體與物品名稱使用 Minecraft 翻譯，遊戲 ID 與設定鍵不翻譯。垃圾桶搜尋支援用戶端語言的原版名稱、英文名稱與物品 ID；用戶端資源包或模組的自訂譯名不在原版搜尋索引內。
- 選單顏色由 `advanced.menu` 的三個顏色標籤控制，不會修改物品本身的中繼資料。

## 排程、掃描與其他行為

- 清理與統計依區塊分批掃描，預設每批最多 100 個區塊，上一批完成後等待 10 tick 再提交下一批。清理會略過已卸載的區塊並在結果中計數；統計遇到區塊卸載或工作失敗會回報收集失敗，保留既有的完整快取。
- Fabric 與 NeoForge 啟用清理模組且設定 `cleanup.cleanWhenNoPlayers: true` 時，會讓空服繼續執行以執行定時清理；否則依循 `pause-when-empty-seconds` 暫停設定。未完成的手動清理會先執行完畢。
- 更新檢查在啟動或啟用後約 20 秒首次執行，之後每 6 小時檢查一次。版本依 SemVer 比較，允許 `v` 前綴；正式版本只提示更高的正式版本，預先發佈安裝可提示更高的預先發佈版本。檢查失敗會節流提示，不會自動下載或安裝更新。

## 下一步

- 指令、參數與選單操作：[指令與選單](Commands.md)
- 權限節點與授權範例：[權限](Permissions.md)
- 在 TAB、計分板中顯示統計：[PlaceholderAPI 佔位符](Placeholders.md)
- 多子伺服器統一規則：[Velocity 集中設定](Velocity.md)
