---
layout: docs-home
pageClass: docs-home-page
sidebar: false
intro:
  name: EClean Modern
  tagline: 為 Minecraft 伺服器設定定時清理、保護規則與共享垃圾桶。
  index: 文件索引
  preview: 清理預覽
  previewDetails: 查看目前的規則會清理哪些內容，不刪除實體。
  copy: 複製指令
  copied: 已複製指令。
  copyError: 無法存取剪貼簿，請手動複製指令。
resources:
  - title: 設定說明
    details: 欄位、預設值、完整設定範例與常見情境。
    link: /zh-tw/Configuration
  - title: 指令與選單
    details: 預覽、清理、垃圾桶、選單與清理歷史。
    link: /zh-tw/Commands
  - title: 權限
    details: 權限節點、LuckPerms 角色範本與平台差異。
    link: /zh-tw/Permissions
  - title: 佔位符
    details: TAB、計分板與全息可用的統計變數。
    link: /zh-tw/Placeholders
  - title: Velocity 集中設定
    details: 單一伺服器接入、灰度發布、回滾與交還本機管理。
    link: /zh-tw/Velocity
  - title: GitHub
    details: 原始碼、發行版與問題回報。
    link: https://github.com/MeowCat-Team/EClean-modern
---

## 5 分鐘上手

<QuickPreview />

1. 安裝外掛或模組（所有平台都需要 Java 25），啟動一次伺服器，讓 EClean 產生設定檔。
   - Paper / Folia / Purpur：`plugins/EClean-Modern/config/normal/config.yml`
   - Fabric / NeoForge：`config/eclean/config/normal/config.yml`
2. 先不要改規則，執行 `/eclean clean --preview`，確認預設設定會清理哪些東西。
3. 需要調整時，編輯 `normal/config.yml`，然後依序執行 `/eclean config validate`、`/eclean reload`。
4. 再用 `/eclean clean --preview` 確認清理範圍；確認無誤後再讓自動清理執行。

> **注意：** 預設設定會定時清理掉落物。預設垃圾桶為開啟狀態，物品會先進入垃圾桶並保留 600 秒；伺服器重新啟動後垃圾桶內容不會保留。完整說明見[設定說明](Configuration.md)。

## 常用指令

| 指令 | 作用 | 什麼時候用 |
| --- | --- | --- |
| `/eclean clean --preview` | 預覽清理範圍，不刪除實體 | 改完規則、上線前 |
| `/eclean clean` | 立即執行一次清理 | 確認規則後 |
| `/eclean reload` | 重載設定與語言 | 改完設定後 |
| `/eclean trash` | 開啟共享垃圾桶 | 玩家需要取回物品時 |
| `/eclean history` | 查看最近清理紀錄 | 檢查清理結果時 |
| `/eclean config effective` | 查看目前生效的規則及來源 | 規則沒有按預期生效時 |

需要完整指令、參數與選單操作，請直接看[指令與選單](Commands.md)。
