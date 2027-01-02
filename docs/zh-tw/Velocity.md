# Velocity 集中設定

[返回首頁](index.md) · [設定說明](Configuration.md)

Velocity 外掛只審核、發布與分發設定。**清理仍由各子伺服器執行**；代理不會掃描實體，也不會遠端執行指令。請使用 Velocity 4.4.2 與 Java 25。這個功能目前是 Beta，建議先在白名單內選一兩台非關鍵子伺服器試用。

## 什麼時候需要看這頁

- 只有一台子伺服器，或者每台子伺服器各自管理規則：不需要集中設定，依[設定說明](Configuration.md)在子伺服器本機設定即可。
- 多台子伺服器想統一規則、先在一部分子伺服器試跑、出問題時統一回滾：繼續往下看。

即使啟用了集中設定，清理仍然發生在子伺服器；代理斷線時，子伺服器會繼續使用已經套用的最後一份受管規則，直到你明確交還本機管理。

## 先認識幾個詞

| 詞 | 意思 |
| --- | --- |
| 草稿 | 代理端 `config-sync/draft/` 裡的設定；儲存草稿不會自動發布 |
| 預覽 | 驗證草稿，列出目標子伺服器、排除項目與變化，並傳回確認碼；不會套用 |
| 發布 | 用確認碼把預覽過的規則發布成一個新版本 |
| 版本 | 每次發布遞增的版本號；子伺服器依版本拉取 |
| 灰度 / 試點 | 先把新規則發給一部分子伺服器試跑，確認後再推廣給其餘子伺服器 |
| 受管快照 | 子伺服器最後一次成功套用的代理規則；代理斷線或重新啟動後仍可使用 |
| 交還本機管理 | 讓子伺服器停止使用受管快照，重新使用自己的本機設定 |

## 安裝與目錄

1. 把 EClean 的 Universal JAR 放入 Velocity 的 `plugins/`；Paper、Folia、Purpur 子伺服器的 `plugins/` 也使用同一份 JAR。Fabric 與 NeoForge 子伺服器安裝同一發行版中與載入器及遊戲版本相符的模組 JAR。重新啟動前移除舊的 EClean JAR。
2. 啟動 Velocity 後會產生 `plugins/eclean/config-sync/` 範本。目錄大致如下：

```text
plugins/eclean/config-sync/
├── settings.yml          # 代理監聽與子服註冊
├── draft/
│   ├── default.yml       # 全網基礎規則
│   ├── scope.yml         # 下發給哪些子服
│   ├── groups/           # 可選：分組覆蓋
│   └── servers/          # 可選：單服覆蓋
└── state.json            # 運行後生成：發佈歷史與狀態
```

3. 每個需要同步的子伺服器使用**不同的隨機權杖**（至少 32 個 URL 安全字元），透過處理程序環境變數注入 Velocity 與對應子伺服器。不要把權杖值寫進設定、指令、日誌或版本庫。

生成權杖的兩種方式：

```bash
# Linux / macOS
openssl rand -hex 32
```

```powershell
# PowerShell 7 / .NET
[Convert]::ToHexString([Security.Cryptography.RandomNumberGenerator]::GetBytes(32)).ToLowerInvariant()
```

### 設定環境變數

代理處理程序需要看到 `settings.yml` 裡列出的所有子伺服器權杖變數；每個子伺服器處理程序需要看到自己 `sync.yml` 裡 `token-env` 指定的變數。變數名稱可以自訂，但要符合 `[A-Za-z_][A-Za-z0-9_]{0,127}`；設定檔裡寫的是變數名稱，不是權杖值。

Linux（systemd）範例：

```text
# /etc/eclean-sync.env，權限設爲 600
ECLEAN_SYNC_SURVIVAL_TOKEN=<生成的長隨機串>
ECLEAN_SYNC_LOBBY_TOKEN=<另一條不同的長隨機串>
```

```ini
# systemd 服務單元中
EnvironmentFile=/etc/eclean-sync.env
```

Windows 範例：

```powershell
setx ECLEAN_SYNC_SURVIVAL_TOKEN "<生成的長隨機串>"
```

`setx` 只影響之後啟動的處理程序；設定後重新開啟終端機，並重新啟動 Velocity 與子伺服器。使用面板伺服器時，在啟動設定的環境變數區域加入同名變數，然後重新啟動處理程序。

## 最小接入流程：先接一台子伺服器

以下以子伺服器名稱 `survival`、權杖變數名稱 `ECLEAN_SYNC_SURVIVAL_TOKEN` 為例。

### 1. 設定代理監聽

編輯 Velocity 的 `plugins/eclean/config-sync/settings.yml`：

```yaml
enabled: true
bind: 127.0.0.1
port: 8798
backends:
  survival: ECLEAN_SYNC_SURVIVAL_TOKEN
```

- `backends` 的鍵必須和 Velocity 已註冊的子伺服器名稱完全一致。子伺服器名稱只能使用小寫字母、數字、點、底線或連字號，並以字母或數字開頭。
- 一個子伺服器只能使用自己的權杖；不同的子伺服器不能共用同一個權杖。
- 預設 `enabled: false`，不會監聽。`bind: 127.0.0.1` 只接受本機回送連線；跨機器連線見下面的「跨機器與 HTTPS」。

### 2. 設定子伺服器同步

在每個需要同步的子伺服器的 EClean 資料目錄（Paper / Folia / Purpur 為 `plugins/EClean-Modern/`，Fabric / NeoForge 為 `config/eclean/`）建立 `sync.yml`：

```yaml
enabled: true
endpoint: http://127.0.0.1:8798
server-id: survival
token-env: ECLEAN_SYNC_SURVIVAL_TOKEN
poll-seconds: 30
use-local-on-start: false
```

- `server-id` 必須和代理 `backends` 裡的鍵一致。
- `token-env` 是該子伺服器處理程序裡的環境變數名稱。
- `endpoint` 只寫協定、主機與選填的連接埠；路徑只能為空或 `/`，不能帶參數、片段或使用者資訊。HTTP 只允許 `localhost`、`127.0.0.1` 或 `[::1]`。
- `poll-seconds` 可設為 5–3600 秒。
- `use-local-on-start: true` 不能與 `enabled: true` 同時使用。

### 3. 寫草稿並選擇範圍

代理端 `config-sync/draft/default.yml` 是整個網路的基本規則，必須明確寫好這四個開關；範本裡全部是 `false`：

```yaml
drop:
  enabled: true
  mode: remove-matching
  matchers: ["STONE"]
living:
  enabled: false
chunkDensity:
  enabled: false
trashcan:
  enabled: true
```

上面的範例只清理石頭掉落物，並保留垃圾桶。你可以依[設定說明](Configuration.md)的欄位寫更完整的規則。

只允許同步這些部分：`cleanup`、`drop`、`living`、`chunkDensity`、`trashcan`、`perWorld`。語言、權限、排程容量、更新檢查與連線憑證仍由子伺服器本機管理。

`config-sync/draft/scope.yml` 決定下發給誰：

```yaml
mode: allowlist
servers: [survival]
```

- `allowlist` 是範本預設模式；清單為空表示誰都不下發。
- `denylist` 會發給已註冊同步且未被排除的子伺服器。
- 未註冊同步的子伺服器永遠不接收。
- 這裡用的是 Velocity 子伺服器名稱，不是世界名稱，也不支援萬用字元。

### 4. 預覽、發布、確認

在 **Velocity 主控台**執行：

```text
/eclnetwork config preview
/eclnetwork config publish <確認碼>
/eclnetwork config status
```

- 儲存草稿不會自動發布。
- `preview` 驗證草稿，列出目標、排除的伺服器與各伺服器變化，並傳回確認碼；不會套用。
- `publish` 發布已預覽的規則。更改草稿後要重新預覽；確認碼短時間內有效。
- `status` 查看目標版本、最近查詢、實際套用版本，以及子伺服器拒絕的原因代碼。沒有回報不等於已套用。
- 在遊戲內執行需要代理端 `eclean.network.config` 權限；代理主控台始終可用。

當 `status` 顯示該子伺服器已經套用目標版本，才算接入成功。如果顯示拒絕，先看原因代碼，再檢查權杖、子伺服器名稱、範圍與設定內容。

## 草稿、覆寫與合併

`draft/` 下的檔案：

- `default.yml`：整個網路的基本規則。
- `scope.yml`：選擇目標子伺服器與分組。
- `groups/<分組ID>.yml`：選用，分組覆寫。
- `servers/<子伺服器名稱>.yml`：選用，單一伺服器覆寫。

套用順序是：先套用 `default.yml`，再依 `scope.yml` 中列出的順序套用相符的分組（後面的優先），最後套用單一伺服器覆寫。映射逐鍵合併；清單與純量整體替換。可以用 `{}` 清空巢狀映射、用 `[]` 清空清單。對順序敏感的規則，建議在覆寫中先清空再依所需順序重寫。

範例：

```yaml
# scope.yml
mode: allowlist
servers: [survival, lobby]
groups:
  - id: gameplay
    servers: [survival]
```

```yaml
# groups/gameplay.yml
drop:
  matchers: ["STONE", "DIRT"]
```

```yaml
# servers/survival.yml
cleanup:
  intervalSeconds: 1200
```

`gameplay` 群組裡的 `matchers` 會**整體替換**預設的 `matchers`，不會附加；`survival` 的 `intervalSeconds` 只覆寫該子伺服器。

## 一般發布、回滾與歷史

| 指令 | 行為 |
| --- | --- |
| `/eclnetwork config preview` | 驗證草稿，列出目標、排除的伺服器與各伺服器變化，並傳回確認碼；不會套用 |
| `/eclnetwork config publish <確認碼>` | 發布已預覽的規則 |
| `/eclnetwork config status` | 查看目標版本、最近查詢、實際套用版本與拒絕原因 |
| `/eclnetwork config history [版本]` | 查看已儲存的發布版本，或開啟指定版本的稽核詳情 |
| `/eclnetwork config rollback <版本>` | 預覽回滾 |
| `/eclnetwork config rollback <版本> <確認碼>` | 用更高的版本發布這次回滾 |

一般版本回滾只還原**目前允許同步且舊版本也包含**的子伺服器規則；不會重新納入被排除的伺服器，也不會更動舊版本沒有記錄的目前目標。回滾會產生一個更高的版本，暫時離線的受影響子伺服器上線後也能拉取。回滾**不能還原已經清掉的實體或物品**。

升級 Velocity 外掛前，請備份 `plugins/eclean/config-sync/state.json`。新版能讀取既有的 Beta 封存，不會重設發布方身分；舊版外掛讀不了新版寫出的封存。不要用舊備份直接替換新版封存，因為子伺服器不會接受更低的版本。

## 灰度發布

已有兩台或更多受管子伺服器需要改規則時，可以先讓其中一部分試跑。

- 首次接入先用一般 `publish` 建立基準。
- 灰度時不改變已發布的子伺服器範圍；試點只能從實際有變更的子伺服器中考選，並且至少留一台待推廣。
- 需要增減受管子伺服器時，單獨執行一般發布。
- 灰度開始後再編輯草稿，不會改變已凍結的規則。

| 指令 | 行為 |
| --- | --- |
| `/eclnetwork config rollout preview <子伺服器1,子伺服器2>` | 預覽規則差異、試點伺服器與暫不下發的伺服器 |
| `/eclnetwork config rollout start <子伺服器1,子伺服器2> <確認碼>` | 凍結審核過的規則，只發給試點；其他伺服器的規則與目標版本不變 |
| `/eclnetwork config rollout status` | 查看灰度階段與試點的已套用、拒絕、未回報狀態 |
| `/eclnetwork config rollout promote [確認碼]` | 不帶確認碼先預覽；所有試點確認套用同一階段的設定後才能推廣 |
| `/eclnetwork config rollout rollback [確認碼]` | 不帶確認碼先預覽；推廣前只還原試點伺服器，推廣後只還原本次動過的伺服器 |

一個完整的時間線範例：

1. 用一般 `publish` 建立基準，確認所有受管子伺服器都已套用。
2. 改草稿，執行 `rollout preview survival-1,survival-2`，再執行 `rollout start survival-1,survival-2 <確認碼>`。
3. 用 `rollout status` 或 `config status` 等待試點伺服器回報已套用。
4. 試點沒問題：先執行 `rollout promote` 預覽，再執行 `rollout promote <確認碼>` 推廣給其餘伺服器。
5. 試點出問題：先執行 `rollout rollback` 預覽，再執行 `rollout rollback <確認碼>`。回滾不能還原已經清掉的實體或物品。

試點拒絕或沒有回報本階段版本時不能推廣，代理也不會自動擴大範圍。代理重新啟動會保留計畫，但試點必須重新回報。完成或取消灰度階段後，才可以執行一般發布；有更新的發布後，前一次灰度不能再用局部回滾。用 `config history <版本>` 查看某階段的操作者、目標與變化欄位。

## 斷線、排除與交還本機管理

- 子伺服器驗證成功並儲存快照後才回報已套用。驗證、寫入或啟用失敗會保留上一次有效規則。
- 代理斷線、把子伺服器移出名單，或在子伺服器 `sync.yml` 裡設定 `enabled: false`，**只會停止後續更新**，不會回到本機設定；有效快照在重新啟動後也仍可用。
- 首次同步前，子伺服器繼續使用有效的本機設定。
- 狀態回報在代理重新啟動後逐步重新收集；發布與歷史儲存在代理資料目錄中。不要手動清空發布狀態來「回滾」。

如果要明確交還本機管理：

1. 先檢查子伺服器本機設定，確認規則正確。
2. 在子伺服器 `sync.yml` 中同時寫入：

   ```yaml
   enabled: false
   use-local-on-start: true
   ```

3. 重新啟動子伺服器。只有本機設定通過驗證並啟用後，受管快照才會被移除。

受管快照同時綁定代理位址、子伺服器 ID 與代理發布歷史裡的持久身分。即使在原位址重新搭建代理，新發布方也不能覆寫舊快照。遷移時請備份並保留代理的發布歷史；如果確實要更換來源，先依上面的流程交還本機管理，再啟用同步。

受管期間，子伺服器可以重載本機語言與其他本機欄位，但不會替換代理下發的規則。

## 跨機器與 HTTPS

預設只監聽 `127.0.0.1`。跨機器連線時：

- 把監聽位址限制在後端專用網路，防火牆只放行子伺服器；
- 在代理端設定 TLS：

```yaml
tls:
  key-store: sync.p12
  password-env: ECLEAN_SYNC_TLS_PASSWORD
```

- `key-store` 是 PKCS#12 檔案，路徑相對於 `config-sync/` 目錄；`password-env` 是儲存 keystore 密碼的環境變數名稱。
- 憑證的主機名稱必須符合子伺服器使用的 HTTPS 網域，憑證鏈要受子伺服器 JVM 信任；不要關閉憑證驗證。
- 子伺服器的 `endpoint` 改成 `https://你的網域:8798`。
- 可以用 `keytool` 產生 PKCS#12 憑證，把 `CN` 與 `SAN` 寫成子伺服器存取的網域。

代理監聽在非回送位址時必須設定 TLS；子伺服器端 HTTP 也只允許回送位址，跨機器請使用 HTTPS。

## 排錯

**子伺服器不拉取設定**

檢查：代理 `settings.yml` 的 `enabled` 是否為 `true`，`bind`/`port` 是否可達；`backends` 的鍵是否與 Velocity 已註冊的子伺服器名稱一致；代理與子伺服器是否都能看到對應的環境變數；每條權杖是否不同；子伺服器 `sync.yml` 的 `server-id`、`token-env`、`endpoint` 是否正確；`scope.yml` 的 `allowlist` 是否包含該子伺服器；子伺服器 `sync.yml` 的 `enabled` 是否為 `true`。

**`status` 顯示拒絕或沒有回報**

`status` 會顯示拒絕的原因代碼。沒有回報不等於已套用；代理重新啟動後狀態回報會逐步重新收集。先依原因代碼修正，再重新預覽、發布。

**`preview` 失敗**

檢查 YAML 語法、`default.yml` 是否明確寫了四個 `enabled` 開關、是否有不允許同步的欄位、`scope.yml` 的模式與子伺服器名稱是否有效，以及權杖與 `endpoint` 是否符合要求。錯誤訊息會指出具體問題。

**`publish` 提示確認碼無效**

確認碼短時間內有效，而且草稿在預覽後發生變化就要重新預覽。重新執行 `preview`，再用新確認碼發布。

**代理斷線後子伺服器還保留舊規則**

這是預期行為：受管快照會繼續生效。要回到本機設定，依「交還本機管理」設定 `enabled: false` 與 `use-local-on-start: true` 後重新啟動。

**回滾後實體沒有回來**

回滾只還原規則，不會還原已經清掉的實體或物品。

**升級後讀不了舊狀態**

升級前備份 `state.json`；舊版外掛讀不了新版寫出的封存，不要用舊備份直接替換新版封存。

## 指令權限與語言

- 代理端設定指令是 `/eclnetwork ...`。代理主控台始終可用；遊戲內執行需要代理端 `eclean.network.config` 權限。子伺服器權限不會授予代理端權限。
- 代理管理指令支援簡體中文與英語；玩家依用戶端語言、主控台依代理 JVM 語言選擇，未符合時使用英語。子伺服器原有的多語言支援不受影響。

## 下一步

- 本機設定欄位與完整範例：[設定說明](Configuration.md)
- 指令與選單：[指令與選單](Commands.md)
- 權限節點：[權限](Permissions.md)
