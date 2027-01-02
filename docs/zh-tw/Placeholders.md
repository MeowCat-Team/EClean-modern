# PlaceholderAPI 佔位符

[返回首頁](index.md) · [設定說明](Configuration.md)

Paper、Folia、Purpur 安裝 PlaceholderAPI 並啟用 `advanced.papi.enabled` 後可以使用以下佔位符。`advanced.papi.enabled` 預設是 `true`，一般安裝 PlaceholderAPI 後即可使用。EClean 不在 Velocity、Fabric 或 NeoForge 上註冊這些佔位符。

## 怎麼用

把佔位符寫進任何支援 PlaceholderAPI 的文字裡，例如 TAB 的 header/footer、計分板外掛的列文字或全息文字。下面只是文字範例，具體設定格式由對應外掛決定：

```text
&6下一次清理：&f%eclean_before_next_formatted%
&7全服實體：&f%eclean_total_entities%
&7全服已加載區塊：&f%eclean_total_chunks%
&7垃圾桶物品：&f%eclean_trashcan_total%
&7最近一次掉落物清理：&f%eclean_last_drop%
```

可以用 PlaceholderAPI 內建的解析指令測試，例如：

```text
/papi parse me %eclean_total_entities%
```

## 佔位符清單

| 佔位符 | 含義 | 說明 |
| --- | --- | --- |
| `%eclean_before_next%` / `%eclean_next_clean%` | 距離下一次排程清理的秒數 | 兩個名稱等價；多世界時取最近的一次 |
| `%eclean_before_next_formatted%` / `%eclean_next_clean_formatted%` | 格式化後的剩餘時間 | 格式跟隨玩家用戶端語言；沒有玩家上下文時使用伺服器語言 |
| `%eclean_last_drop%` | 最近完成的掉落物清理請求實際刪除的實體數 | 全服請求為各世界之和；一組掉落物算一個實體；預覽不更新 |
| `%eclean_last_living%` | 最近完成的生物清理請求實際刪除的實體數 | 全服請求為各世界之和；預覽不更新 |
| `%eclean_last_chunk%` | 最近完成的密度清理請求或密集實體選單實際刪除的實體數 | 全服請求為各世界之和；預覽不更新 |
| `%eclean_trashcan_countdown%` | 最早到期項目的剩餘秒數 | 空桶或全部項目無定時過期時為 0 |
| `%eclean_trashcan_countdown_formatted%` | 格式化後的垃圾桶倒數計時 | 格式跟隨玩家用戶端語言 |
| `%eclean_trashcan_entries%` | 垃圾桶項目數 | 合併後的項目數，不是物品總件數 |
| `%eclean_trashcan_total%` | 垃圾桶物品總件數 | 合併項目內所有物品數量之和 |
| `%eclean_total_entities%` | 全服實體總數 | 來自已載入區塊的快取 |
| `%eclean_total_chunks%` | 全服已載入區塊總數 | 來自已載入區塊的快取 |
| `%eclean_world_<世界名稱>_entities%` | 指定世界的實體總數 | 世界名稱區分大小寫；沒有該世界快取時不傳回內容 |
| `%eclean_last_clean_time%` | 最近一次有稽核紀錄的執行結束時間 | 格式 `yyyy-MM-dd HH:mm:ss`；沒有紀錄時不傳回內容；可為零刪除或失敗紀錄 |
| `%eclean_last_removal_time%` | 最近一次實際刪除實體的時間 | 格式同上；沒有刪除紀錄時不傳回內容 |
| `%eclean_total_removed_entities%` | 本次處理程序內累計實際刪除的實體數 | 不包含清空垃圾桶的物品件數；重新啟動後重設 |
| `%eclean_history_count%` | 目前保留的歷史紀錄筆數 | 最多 100 筆；重新啟動後重設 |

## 統計方式與更新

- `total_entities`、`total_chunks` 與 `world_*_entities` 來自已載入區塊的統計快取，每 10 秒更新一次；首次掃描完成前總數是 0。佔位符請求不會觸發世界掃描或載入區塊。
- 世界名稱保留大小寫；`%eclean_world_<世界名稱>_entities%` 裡的世界名稱要和伺服器裡的世界名稱一致。
- 統計遇到區塊卸載或工作失敗會回報收集失敗，並保留上一次的完整快取。
- `last_drop`、`last_living`、`last_chunk` 在實際清理完成後更新；預覽不更新。全服清理請求的數值是各世界之和。
- 垃圾桶項目數、物品總數與倒數計時來自目前記憶體中的垃圾桶；合併新物品不會延長既有項目的到期時間。
- 歷史與累計刪除計數在重新啟動後重設，最多保留 100 筆歷史紀錄。
- `last_clean_time` 與 `last_removal_time` 使用伺服器本地時區，格式固定為 `yyyy-MM-dd HH:mm:ss`。

## 時間與語言

格式化時長（`*_formatted` 與垃圾桶倒數計時）優先使用佔位符所屬線上玩家的用戶端語言；沒有玩家上下文或沒有對應語言時，使用伺服器設定的語言。垃圾桶的到期時間依項目計算，併入新物品不會延長既有項目的到期時間。

垃圾桶內容、歷史與累計刪除計數在伺服器重新啟動後重設。`last_clean_time` 與 `last_removal_time` 也來自記憶體中的歷史，重新啟動後為空。

## 不顯示或一直是 0 怎麼查

1. 確認平台是 Paper、Folia 或 Purpur；Velocity、Fabric、NeoForge 不註冊這些佔位符。
2. 確認伺服器已安裝並啟用 PlaceholderAPI，EClean 的擴充功能已註冊。
3. 檢查設定中的 `advanced.papi.enabled` 是否為 `true`；如果被手動改成 `false`，改回後執行 `/eclean reload`。
4. 核對佔位符拼寫，注意 `%eclean_` 前綴與結尾的 `%`。用 `/papi parse me <佔位符>` 單獨測試。
5. `total_entities`、`total_chunks` 首次掃描完成前是 0，啟動後稍等再查。
6. `world_<世界名稱>_entities` 在找不到對應世界時不傳回內容；確認世界名稱大小寫正確。
7. 重新啟動後歷史、累計刪除計數與最近時間為空或 0 是預期行為；垃圾桶內容也不會跨重新啟動保留。
8. 如果 `last_drop`、`last_living`、`last_chunk` 是 0，先確認對應模組已啟用、世界沒有被排除，並且確實執行過真實清理而不是 `--preview`。

## 下一步

- 指令與選單：[指令與選單](Commands.md)
- 設定欄位與完整範例：[設定說明](Configuration.md)
- 權限節點：[權限](Permissions.md)
