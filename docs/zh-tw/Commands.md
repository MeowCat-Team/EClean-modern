# 指令與選單

[返回首頁](index.md) · [設定說明](Configuration.md)

子伺服器主指令是 `/eclean`，別名 `/ecl`。如果 `/ecl` 和其他外掛衝突，請使用 `/eclean`。所有指令預設需要 OP 權限；完整的權限節點見[權限](Permissions.md)。

## 先看這三條

| 指令 | 什麼時候用 | 說明 |
| --- | --- | --- |
| `/eclean clean --preview` | 改完規則、上線前 | 只統計會被清理的物件，不刪除實體、不寫入歷史、不更改倒數計時 |
| `/eclean clean` | 確認規則後立刻執行 | 不顯示清理前提示，直接清理；仍受模組開關與世界限制 |
| `/eclean reload` | 改完設定後 | 驗證並套用設定與語言；失敗時保留上一次有效設定，排程清理會重新計時 |

## 改完設定先檢查

| 指令 | 作用 |
| --- | --- |
| `/eclean config show` | 查看目前預設與設定檔路徑 |
| `/eclean config validate` | 只檢查磁碟上的目前預設與語言檔案，不套用修改 |
| `/eclean config diff` | 查看設定檔與目前生效設定的差異，不重載 |
| `/eclean config effective [世界名稱]` | 查看目前生效的規則、世界覆寫與來源 |
| `/eclean config profile <normal\|dev>` | 切換預設並立即重新載入 |
| `/eclean reload` | 重新載入設定與語言檔案 |

`/eclean config` 不帶子指令時等同於 `show`。`validate` 不會遷移、建立檔案或啟用服務；`diff` 只顯示差異，不會讓修改生效。切換預設會替換整組清理規則，兩套預設互不繼承。

## 查看伺服器現在怎麼樣

| 指令 | 作用 |
| --- | --- |
| `/eclean stats` | 查看目前所在世界的實體與區塊統計（僅玩家） |
| `/eclean stats <世界名稱>` | 查看指定世界的統計（主控台也可用） |
| `/eclean stats gui [世界名稱]` | 開啟統計選單（僅玩家） |
| `/eclean status all` | 查看全服所有世界的狀態 |
| `/eclean status <世界名稱>` | 查看單一世界的狀態 |
| `/eclean top entity [數量] [世界名稱]` | 查看實體數量最多的類型 |
| `/eclean top chunk [數量] [世界名稱]` | 查看實體數量最多的區塊 |
| `/eclean entity <實體類型> [世界名稱] [最小數量]` | 查看該類型在各區塊的分布，只顯示數量嚴格大於最小數量的區塊；最小數量預設為 0 |
| `/eclean entity <實體類型> <世界名稱> <區塊X> <區塊Z>` | 查看指定區塊內該類型的實體座標 |
| `/eclean players` | 查看線上玩家及座標 |
| `/eclean show` | 開啟密集實體統計選單（僅玩家） |
| `/eclean history [數量]` | 查看最近的清理紀錄，預設 10 筆，最多 100 筆 |
| `/eclean debug` | 切換除錯訊息 |
| `/eclean tp <世界名稱> <x> <y> <z>` | 傳送到指定座標（僅玩家） |

幾個範例：

```text
/eclean stats world_nether
/eclean top entity 10 world
/eclean entity ZOMBIE world 20
/eclean entity ZOMBIE world 0 0
/eclean history 20
```

- `top` 的參數位置固定為「類型 → 數量 → 世界」。指定世界時必須先寫數量；數量範圍 1–100，預設 10。未知世界會明確報錯。
- `entity` 的原版類型寫 `ZOMBIE` 這種名稱；模組類型寫大寫的 `命名空間:路徑`，例如 `EXAMPLE:CUSTOM_MOB`。實體類型與世界名稱都可以用 Tab 補全。
- `stats gui <世界名稱>` 查看其他世界時，除了 `eclean.command.stats.gui`，還需要 `eclean.command.stats.world`。

## 預覽與執行清理

| 指令 | 清理範圍 |
| --- | --- |
| `/eclean clean` 或 `/eclean clean all` | 所有世界，全部清理模組（掉落物、生物、密集實體）；**不會**清空垃圾桶 |
| `/eclean clean all <世界名稱> [--preview]` | 指定世界的全部清理模組 |
| `/eclean clean drop [世界名稱] [--preview]` | 只清掉落物 |
| `/eclean clean entity [世界名稱] [--preview]` | 只清生物 |
| `/eclean clean chunk [世界名稱] [--preview]` | 只清密集實體 |
| `/eclean clean trash [--preview]` | 清空共享垃圾桶；加上 `--preview` 只顯示待清除的物品數量 |

- `--preview` 可以放在 `clean` 之後的任意位置，不區分大小寫；任何 `--preview` 都需要 `eclean.command.clean.preview`，同時還需要對應清理目標的權限。
- 子指令支援首字母縮寫：`all`=`a`、`entity`=`e`、`drop`=`d`、`chunk`=`c`、`trash`=`t`。例如 `/eclean clean d --preview`。
- 指定世界時，必須寫成 `clean all <世界名稱>`、`clean drop <世界名稱>` 這種形式；不能省略 `all`/`drop`/`entity`/`chunk`。
- 自動清理與所有 `/eclean clean ...`（包括指定世界與 `--preview`）都遵守對應模組的 `enabled`、`disabledWorlds` 與 `perWorld.worlds.<世界名稱>.enabled`。指定世界不會繞過這些限制；模組關閉時，手動清理也不會刪除對應物件。
- `--preview` 統計實際規則選中的物件，不更新上次清理計數、歷史或倒數計時，也不廣播清理完成訊息與密集區警示。
- `cleanup.cleanWhenNoPlayers: false` 只限制無人在線時的自動清理；管理員仍可透過指令手動執行清理。
- `/eclean clean` 與 `/eclean clean entity|drop|chunk` 都會立刻執行，不等待清理前提示或倒數計時。

## 垃圾桶

| 指令 | 作用 |
| --- | --- |
| `/eclean trash` 或 `/eclean trash open` | 開啟共享垃圾桶（僅玩家；需要垃圾桶已啟用） |
| `/eclean trash stats` | 查看每個合併項目的類型、數量與剩餘時間 |
| `/eclean clean trash [--preview]` | 清空共享垃圾桶；預覽只顯示待清除數量 |

掉落物清理只有在 `trashcan.enabled` 與 `trashcan.collectFromDropCleanup` 都開啟時，才會把物品回收到垃圾桶；關閉任意一項表示直接刪除。回收會保留完整數量與物品中繼資料；回收失敗時保留原實體。垃圾桶是記憶體儲存，重新啟動後內容不會保留。

垃圾桶選單的操作：

- 前五列是物品，第六列是翻頁、分類、排序與搜尋控制項。
- 頂部拖曳、數字鍵換物與連按兩下收集不會轉移展示物品。
- 在下方自己的背包裡：左鍵存入一個、右鍵存入一半、Shift+左鍵存入整組。
- 點指南針開啟私有搜尋框，輸入遊戲語言中的原版物品名稱（例如 `鑽石`）、英文名稱或 ID（例如 `minecraft:diamond`）。搜尋範圍是目前垃圾桶中的物品類型。
- 有多個比對項目時可以點擊選擇；沒有比對項目時會推薦相近拼寫，不會自動套用修正。按 Esc 或點「返回垃圾桶」退出，原篩選不變。已篩選時左鍵點指南針清除，右鍵重新編輯。
- Paper 1.21.5–1.21.6 沒有 Paper Dialog API，改用私有鐵砧輸入與儲物箱候選選單；在鐵砧中點擊輸出欄位提交。
- 搜尋不會讀取或傳送聊天，也不需要資源包。

「無定時過期」只適用於目前服務處理程序，不保證重新啟動後恢復；新物品併入舊項目不會延長該項目的到期時間。

## 選單與回收

### 密集實體選單

`/eclean show` 開啟密集實體統計選單。右鍵先預覽，顯示區塊、實體類型、預計清理與保留數量；30 秒內確認後才執行。

- 它與自動密度清理共用規則與世界開關，保護對象及限額內對象會保留。
- 確認前設定發生變化，需要重新預覽；後來出現的實體不會被加入本次刪除範圍。
- 選單裡的傳送與刪除操作分別檢查 `eclean.command.show.teleport` 與 `eclean.command.show.clean`。

### 統計選單與聊天點擊

- 統計選單支援翻頁。
- `/eclean stats` 裡的實體類型可點擊，查看該類型在各區塊的分布。
- `/eclean entity` 裡的區塊列可點擊，查看該區塊內該類型的所有實體。
- 實體座標可點擊，點擊後直接傳送，受對應權限檢查。
- 跨世界統計選單同時需要 `eclean.command.stats.gui` 與 `eclean.command.stats.world`；選單中的實體分布、區塊詳情與傳送操作各自檢查對應權限。
- 一般傳送及選單傳送會等待平台實際結果，失敗不會提示成功。臨時傳送開關在目前選單工作階段中持續生效，關閉並重新開啟選單後恢復預設關閉。
- Folia 不支援外掛熱卸載；關閉伺服器後再替換外掛。臨時傳送在傳送成功後開始倒數計時，退出後會在本次服務處理程序中的下次登入嘗試返回；返回位置不跨伺服器重新啟動儲存。

## 清理歷史

`/eclean history [數量]` 查看最近紀錄，預設 10 筆，數量範圍 1–100。

歷史依「實際執行的世界與模組」記錄，包含來源、操作者、範圍、設定版本、耗時、實際刪除數、失敗刪除數、略過區塊數與執行中斷標記。自動、指令與選單入口共用紀錄；合併的並行請求只記一次實際執行；預覽不記歷史。

所有實體清理數量都依實體計數（一組掉落物算一個實體），垃圾桶數量依物品件數計數。歷史最多保留 100 筆，歷史紀錄與累計計數在重新啟動後重設。

## 常見問題

**提示「你沒有權限使用該指令」**

先檢查對應權限節點；預設只有 OP 有權限。`--preview` 除了目標清理權限，還需要 `eclean.command.clean.preview`。`eclean.admin` 會授予全部能力。詳見[權限](Permissions.md)。

**提示「不存在名為 xxx 的世界」**

Paper / Folia / Purpur 使用世界資料夾名稱；Fabric / NeoForge 使用維度 ID，例如 `minecraft:overworld`。世界名稱區分大小寫，建議用 Tab 補全。`top` 指定世界時還要先寫數量，例如 `/eclean top entity 10 world`。

**`--preview` 數量是 0**

可能是模組沒啟用、世界被 `disabledWorlds` 或 `perWorld.worlds.<世界名稱>.enabled: false` 排除、`remove-matching` 的 `matchers` 為空，或目前沒有符合條件的已載入實體。先用 `/eclean config effective <世界名稱>` 確認生效規則。

**執行了 `clean` 但沒刪東西**

先確認模組 `enabled`、世界開關與 `perWorld` 沒有把該世界排除；再確認改完設定後執行過 `/eclean reload`。用 `/eclean clean --preview` 看規則實際選中了多少物件。

**`/ecl` 用不了**

可能和其他外掛衝突，改用 `/eclean`。

**重載後倒數計時變了**

`/eclean reload` 會重新開始排程清理的計時，這是預期行為。

**垃圾桶或歷史在重新啟動後沒了**

垃圾桶與歷史都是記憶體儲存，不跨伺服器重新啟動保留；這是目前行為，不是設定錯誤。

**主控台執行不了某些指令**

`/eclean stats`（不帶世界名稱）、`/eclean stats gui`、`/eclean trash open`、`/eclean show`、`/eclean tp` 只能由玩家執行。主控台可以用 `/eclean stats <世界名稱>` 等其他帶世界參數的指令。

## 下一步

- 欄位、預設值與完整範例：[設定說明](Configuration.md)
- 權限節點與角色範本：[權限](Permissions.md)
- 佔位符清單：[PlaceholderAPI 佔位符](Placeholders.md)
- 代理集中設定：[Velocity 集中設定](Velocity.md)
