# 權限

[返回首頁](index.md) · [指令與選單](Commands.md)

EClean 為每個指令與操作註冊了獨立權限，預設全部為 OP。`eclean.admin` 是相容舊版的綜合管理權限，會授予全部能力；`eclean.trash` 等同於開啟垃圾桶。

## 先看兩個容易踩的點

**1. 不能只給「預覽」而不給「執行」**

`--preview` 需要兩個權限：對應清理目標的權限，加上 `eclean.command.clean.preview`。但同一個目標權限也允許直接執行真實清理。例如同時給了 `eclean.command.clean.all` 與 `eclean.command.clean.preview`，對方既能預覽，也能直接執行 `/eclean clean`。

如果你不想讓某人執行清理，就不要給清理目標權限；這樣他也不能使用 `--preview`。

**2. 父權限不一定包含所有子權限**

| 父權限 | 會授予 | 不會授予 |
| --- | --- | --- |
| `eclean.command.clean` | `clean.all`、`clean.entity`、`clean.drop`、`clean.chunk` | `clean.preview`、`clean.trash` |
| `eclean.command.stats` | `stats.self`、`stats.world`、`stats.gui` | — |
| `eclean.command.status` | `status.world`、`status.all` | — |
| `eclean.command.entity` | `entity.self`、`entity.world`、`entity.chunk` | — |
| `eclean.command.top` | `top.entity`、`top.chunk` | — |
| `eclean.command.trash` | `trash.open`、`trash.stats` | — |
| `eclean.command.show` | 開啟密集實體選單 | `show.teleport`、`show.clean` |

`stats gui <世界名稱>` 查看其他世界時，同時需要 `stats.gui` 與 `stats.world`。

## 給非 OP 授權（LuckPerms 範例）

以下指令以 LuckPerms 為例；其他權限外掛使用相同的權限節點，只是指令寫法不同。請把群組名稱換成你自己的群組名稱。

### 唯讀巡檢組

能查看統計、狀態、排行、實體分布、清理歷史與密集實體選單，但不執行清理、不傳送、不刪除：

```text
/lp group inspector permission set eclean.command.stats.self true
/lp group inspector permission set eclean.command.stats.world true
/lp group inspector permission set eclean.command.stats.gui true
/lp group inspector permission set eclean.command.status.world true
/lp group inspector permission set eclean.command.status.all true
/lp group inspector permission set eclean.command.entity.self true
/lp group inspector permission set eclean.command.entity.world true
/lp group inspector permission set eclean.command.entity.chunk true
/lp group inspector permission set eclean.command.top.entity true
/lp group inspector permission set eclean.command.top.chunk true
/lp group inspector permission set eclean.command.show true
/lp group inspector permission set eclean.command.history true
```

`show` 只允許開啟密集實體選單；選單裡的傳送與刪除還分別需要 `show.teleport` 與 `show.clean`，這裡沒有授予。

### 值班版主組

能預覽並執行清理，能查看歷史與統計：

```text
/lp group moderator permission set eclean.command.clean.all true
/lp group moderator permission set eclean.command.clean.preview true
/lp group moderator permission set eclean.command.history true
/lp group moderator permission set eclean.command.stats.self true
/lp group moderator permission set eclean.command.stats.world true
/lp group moderator permission set eclean.command.stats.gui true
```

注意：這個群組可以真正執行 `/eclean clean`，不只是預覽。如果只想開放某一種清理，把 `clean.all` 換成對應的 `clean.drop`、`clean.entity` 或 `clean.chunk`。

### 垃圾桶助手組

```text
/lp group helper permission set eclean.command.trash.open true
/lp group helper permission set eclean.command.trash.stats true
/lp group helper permission set eclean.alerts true
```

如果要允許清空垃圾桶，再單獨授予 `eclean.command.clean.trash`。

### 管理員組

```text
/lp group admin permission set eclean.admin true
```

或者直接使用 OP。`eclean.admin` 會授予全部 EClean 能力。

授權後，可以讓玩家輸入 `/eclean`，補全清單只會顯示其有權限使用的指令；也可以用權限外掛的檢查指令確認節點是否生效。

## 權限節點總表

### 清理

| 權限節點 | 允許的操作 |
| --- | --- |
| `eclean.command.clean` | 父權限：授予 `all`、`entity`、`drop`、`chunk` 執行權限；不含 `preview` 與 `clean.trash` |
| `eclean.command.clean.all` | 執行完整清理，包括 `/eclean clean` 與 `/eclean clean all ...` |
| `eclean.command.clean.entity` | 執行生物清理 |
| `eclean.command.clean.drop` | 執行掉落物清理 |
| `eclean.command.clean.chunk` | 執行密集實體清理 |
| `eclean.command.clean.preview` | 使用 `--preview`；還需要對應清理目標的權限 |
| `eclean.command.clean.trash` | 清空共享垃圾桶 |

### 設定與維護

| 權限節點 | 允許的操作 |
| --- | --- |
| `eclean.command.config` | 查看、驗證、比較設定，切換預設 |
| `eclean.command.reload` | 重載設定與語言 |
| `eclean.command.debug` | 切換除錯訊息 |

### 統計與查詢

| 權限節點 | 允許的操作 |
| --- | --- |
| `eclean.command.stats` | 父權限：授予 `stats.self`、`stats.world`、`stats.gui` |
| `eclean.command.stats.self` | 查看目前世界統計 |
| `eclean.command.stats.world` | 查看指定世界統計；`stats gui <世界名稱>` 查看其他世界時也需要 |
| `eclean.command.stats.gui` | 開啟統計選單 |
| `eclean.command.status.world` | 查看指定世界狀態 |
| `eclean.command.status.all` | 查看全服狀態 |
| `eclean.command.entity.self` | 查詢目前世界實體分布 |
| `eclean.command.entity.world` | 查詢指定世界實體分布 |
| `eclean.command.entity.chunk` | 查詢指定區塊實體詳情 |
| `eclean.command.players` | 查看線上玩家座標 |
| `eclean.command.top.entity` | 查看實體類型排名 |
| `eclean.command.top.chunk` | 查看區塊排名 |
| `eclean.command.history` | 查看清理歷史 |

### 選單、傳送與垃圾桶

| 權限節點 | 允許的操作 |
| --- | --- |
| `eclean.command.show` | 開啟密集實體統計選單 |
| `eclean.command.show.teleport` | 在密集實體選單中傳送 |
| `eclean.command.show.clean` | 在密集實體選單中刪除實體 |
| `eclean.command.teleport` | 使用 `/eclean tp` 傳送 |
| `eclean.command.trash` | 父權限：授予 `trash.open`、`trash.stats` |
| `eclean.command.trash.open` | 開啟共享垃圾桶；舊別名 `eclean.trash` |
| `eclean.command.trash.stats` | 查看垃圾桶統計 |
| `eclean.trash` | 舊版相容權限，等於 `eclean.command.trash.open` |
| `eclean.alerts` | 接收外掛自動提醒（實體數量提醒與密集區警示） |

### 其他

| 權限節點 | 允許的操作 |
| --- | --- |
| `eclean.admin` | 相容舊版的綜合管理權限，授予全部能力 |
| `eclean.network.config` | 使用 Velocity 代理端設定指令；代理主控台始終可用 |

舊版別名仍然相容，例如 `eclean.clean.*`、`eclean.stats`、`eclean.history` 等；新設定建議只使用上表中的標準節點。

## 平台差異

- **Paper / Folia**：使用標準 Bukkit 權限。權限外掛明確撤銷某項能力（包括其父權限或相容別名）時，拒絕優先於其他別名、父權限或 `eclean.admin` 的授權；未授權非 OP 玩家的預設拒絕不會阻止單獨授予葉節點權限。
- **Fabric**：預設要求 OP 等級 2；原生權限識別碼把第一個點轉換成冒號，例如 `eclean:command.clean.all`、`eclean:admin`，相容別名也依同樣規則轉換。
- **NeoForge**：把點分隔的權限節點註冊到原生 PermissionAPI。預設處理器支援 OP 等級 2，以及父節點、相容別名與 `eclean.admin` 的授權。自訂權限處理器對目前能力回傳的布林值是最終結果，EClean 不會透過自身備援繞過 `false`。26.3 / 26.4 在 `config/neoforge-synced.toml` 設定 `permissionHandler`；26.1.2 / 26.2 在 `<世界目錄>/serverconfig/neoforge-server.toml` 設定。
- **Velocity**：`eclean.network.config` 允許使用代理端設定指令；子伺服器權限不會授予代理端權限。

## 權限不生效怎麼查

1. 確認權限節點的平台寫法：Paper / NeoForge 用點分隔節點，Fabric 用冒號形式，Velocity 用代理端權限。
2. 確認沒有明確撤銷（Paper / Fabric 上拒絕優先於其他授權）。
3. 檢查是不是漏了附加權限：`--preview` 需要 `clean.preview`；跨世界統計選單需要 `stats.gui` + `stats.world`；選單傳送/刪除需要 `show.teleport` / `show.clean`。
4. 如果給了父權限，確認它確實包含目標子權限，例如 `eclean.command.clean` 不包含 `clean.preview`。
5. 權限外掛修改後，確認已儲存並讓玩家重新檢查；用 `/eclean` 的補全清單或權限外掛的檢查指令確認結果。
6. NeoForge 使用自訂權限處理器時，確認它對該能力回傳了 `true`，而不是只回傳了父節點結果。

## 下一步

- 指令與參數：[指令與選單](Commands.md)
- 設定欄位與範例：[設定說明](Configuration.md)
- 佔位符：[PlaceholderAPI 佔位符](Placeholders.md)
