# 設定ガイド

[ホームに戻る](index.md) · [コマンドとメニュー](Commands.md)

このページでは、設定ファイルの場所、各フィールドの意味、変更後に反映を確認する方法の 3 点を説明します。コマンドの完全な使い方は[コマンドとメニュー](Commands.md)を参照してください。

## まずデフォルトの動作を確認する

EClean をインストールし、設定を変更しない場合の normal プリセットの実際の動作：

| モジュール | テンプレートのデフォルト | 実際の動作 |
| --- | --- | --- |
| `drop` | `enabled: true`、`mode: keep-matching`、`matchers: []` | 保護されていないドロップアイテムをすべて削除する |
| `living` | `enabled: true`、`mode: remove-matching`、`matchers: []` | どのモブも削除しない |
| `chunkDensity` | `enabled: true`、`entityLimits: {}` | エンティティを削除しない |
| `trashcan` | `enabled: true`、`clearIntervalSeconds: 600` | クリーンアップされたドロップアイテムを回収する。エントリは 600 秒保持され、再起動後は内容が失われる |

> **注意：** `drop.mode: keep-matching` に `matchers: []` を組み合わせることは「何もクリーンアップしない」ではなく、「保護されていないドロップアイテムをすべて残さない」という意味です。デフォルトでは `protectEnchanted`、`protectLore`、`protectWrittenBook` がすべて `false` のため、エンチャントされたアイテム、lore を持つアイテム、記入済みの本もクリーンアップされます（デフォルトでは先にゴミ箱に入ります）。本番投入前に `/eclean clean --preview` を実行してください。

## 設定ファイルの場所

下の表のパスはすべて、サーバーの EClean データディレクトリからの相対パスです：

| プラットフォーム | データディレクトリ | デフォルトの設定ファイル |
| --- | --- | --- |
| Paper / Folia / Purpur | `plugins/EClean-Modern/` | `config/normal/config.yml` |
| Fabric / NeoForge | `config/eclean/` | `config/normal/config.yml` |
| Velocity プロキシ | `plugins/eclean/config-sync/` | [Velocity 集中設定](Velocity.md)を参照 |

データディレクトリ直下の `config.yml` はプリセットを選択するだけです：

```yaml
profile: normal
```

- `normal`（デフォルト）：単一ファイル `config/normal/config.yml`。ほとんどのサーバーに適しています。省略可能な `advanced` セクションをここに書くこともできます。
- `dev`：機能ごとに複数のファイルへ分割されます。すべてのフィールドを確認したいサーバー管理者に適しています。開発・テストモードではなく、クリーンアップの保護を一切緩めません。

`dev` のファイルの対応関係：

| ファイル | 内容 |
| --- | --- |
| `config/dev/config.yml` | `global` |
| `config/dev/cleanup.yml` | `cleanup` |
| `config/dev/drop.yml` | `drop` |
| `config/dev/living.yml` | `living` |
| `config/dev/chunk-density.yml` | `chunkDensity` |
| `config/dev/trashcan.yml` | `trashcan` |
| `config/dev/per-world.yml` | `perWorld` |
| `config/dev/advanced.yml` | `advanced` |

2 つのプリセットは同じ完全なフィールドセットに対応し、互いに継承しません。プリセットを切り替えると、クリーンアップルールのセット全体が置き換わります。

切り替え方法：

- ルートの `config.yml` で `profile: normal|dev` を変更して再起動する、または
- `/eclean config profile normal|dev` を実行して、即座に切り替えてホットリロードする。

よく使う確認コマンド：

| コマンド | 用途 |
| --- | --- |
| `/eclean config show` | 現在のプリセットと設定ファイルのパスを表示する |
| `/eclean config validate` | ディスク上の現在のプリセットと言語ファイルを読み取り専用で検証する。移行、ファイル作成、サービスの有効化は行わない |
| `/eclean config diff` | 実行中の設定とディスク上の候補設定を比較し、変更と旧値・新値を表示する。リロードは行わない |
| `/eclean config effective [ワールド名]` | 実行中のルールを表示する。ワールドを指定すると、そのワールドの有効/無効、距離、周期の上書きとその出所を一覧表示する |
| `/eclean reload` | 設定と言語を検証して適用する |

旧バージョンから初めてアップグレードする際、EClean はまず旧設定を検証し、既存の保護ルール、無効化されたワールド、機能スイッチを `normal` に移行して、元のファイルを `config-backup-<タイムスタンプ>/` に永久に保持します。欠落している旧機能の設定によってクリーンアップが自動的に有効になることはありません。認識できないフィールドは先に修正する必要があります。

## normal の完全な設定例

以下に normal がサポートするすべてのフィールドを示します。値はすべてデフォルト値です。ブロック全体をコピーして必要に応じて削除・変更できます。省略したフィールドには組み込みのデフォルト値が使われます。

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

## フィールド早見表

### global

| フィールド | デフォルト値 | 説明 |
| --- | --- | --- |
| `language` | `zh_cn` | コンソール、プレイヤー以外のコマンド実行元、利用可能な翻訳がないプレイヤーが使用する言語。プレイヤーはデフォルトでクライアント言語に従う |
| `debug` | `false` | デバッグメッセージを出力するか。`/eclean debug` で一時的に切り替えることもできる |
| `debugCooldownMillis` | `1000` | 同一のデバッグメッセージをまとめる時間枠（ミリ秒）。0 以上である必要がある |
| `updateCheck` | `true` | 旧バージョンの更新確認スイッチ。引き続き互換性があり、新しい設定では `advanced.update.enabled` の使用を推奨 |

### cleanup

| フィールド | デフォルト値 | 説明 |
| --- | --- | --- |
| `intervalSeconds` | `600` | 自動クリーンアップの間隔（秒）。1 以上である必要がある。`cron` が有効な場合は無視される |
| `cron` | `null` | Quartz Cron（例：`0 0 3 * * ?`）。`null` または空文字列の場合は間隔スケジュールを使用する |
| `cleanWhenNoPlayers` | `true` | プレイヤーがオンラインでなくても通常どおり自動クリーンアップするか。`false` にすると自動クリーンアップだけが制限され、管理者は引き続き手動で実行できる |
| `broadcastWhenNoPlayers` | `true` | プレイヤーがオンラインでなくても通常どおりクリーンアップの告知をブロードキャストするか |
| `alertEnabled` | `false` | ワールド別・エンティティタイプ別の数量アラートを有効にするか |
| `alertEntityThreshold` | `500` | 数量がこの値に達したときに通知する。0 以上である必要がある。「ワールド + エンティティタイプ」ごとに個別に集計し、到達した時点で発火する |
| `alertCheckIntervalSeconds` | `600` | 数量アラートの確認間隔（秒）。1 以上である必要がある |

### drop

| フィールド | デフォルト値 | 説明 |
| --- | --- | --- |
| `enabled` | `true` | ドロップアイテムのクリーンアップを有効にするか。`false` にすると、自動・手動を問わずドロップアイテムのクリーンアップでは何も削除されない |
| `disabledWorlds` | `[]` | ドロップアイテムのクリーンアップ対象外にするワールド。文字列全体に一致する正規表現 |
| `mode` | `keep-matching` | `remove-matching` は一致した項目だけをクリーンアップする。`keep-matching` は一致した項目を残し、それ以外をクリーンアップする |
| `blacklistMode` | `false` | 旧バージョンのフィールド。明示的な `mode` が優先される。新しい設定では使用しないこと |
| `protectEnchanted` | `false` | エンチャントされたアイテムを保護する |
| `protectLore` | `false` | lore を持つアイテムを保護する |
| `protectWrittenBook` | `false` | 署名済みの記入済みの本と、内容が書かれた本と羽根ペンを保護する。白紙の本と羽根ペンは引き続き他のルールに従う |
| `matchers` | `[]` | アイテムタイプに一致する正規表現のリスト。文字列全体に一致する |
| `maxDistance` | `null` | 最寄りのプレイヤーからの距離がこの値（メートル）を超えるドロップアイテムだけをクリーンアップする。`null` は無制限を表す |
| `typeRules` | `{}` | アイテムタイプごとの正確な上書き。キーは正確なタイプ名で、`enabled` と `maxDistance` を書ける |

`typeRules` の例：

```yaml
drop:
  maxDistance: 8
  typeRules:
    DIAMOND:
      enabled: false
    DIRT:
      maxDistance: 4
```

`DIAMOND` はドロップアイテムのクリーンアップ対象外です。`DIRT` は最寄りのプレイヤーから 4 ブロックを超える場合にのみクリーンアップされます。その他のタイプにはグローバルの `maxDistance: 8` が使われます。`typeRules` の `maxDistance` は、グローバルの距離および `perWorld` の距離より優先されます。

### living

| フィールド | デフォルト値 | 説明 |
| --- | --- | --- |
| `enabled` | `true` | モブのクリーンアップを有効にするか |
| `disabledWorlds` | `[]` | モブのクリーンアップ対象外にするワールド。文字列全体に一致する正規表現 |
| `mode` | `remove-matching` | `drop.mode` と同じ |
| `blacklistMode` | `true` | 旧バージョンのフィールド。明示的な `mode` が優先される |
| `settings.cleanNamed` | `false` | カスタム名を持つモブをクリーンアップするか |
| `settings.cleanLeashed` | `false` | リードでつながれたモブをクリーンアップするか |
| `settings.cleanMounted` | `false` | 乗っている、または乗られているモブをクリーンアップするか |
| `protectTamed` | `true` | テイム済みのモブを保護する |
| `protectAllay` | `true` | アレイを保護する |
| `matchers` | `[]` | エンティティタイプに一致する正規表現のリスト。文字列全体に一致する |
| `maxDistance` | `null` | 最寄りのプレイヤーからの距離がこの値を超えるモブだけをクリーンアップする。`null` は無制限を表す |
| `typeRules` | `{}` | エンティティタイプごとの正確な上書き。キーは正確なタイプ名で、`enabled` と `maxDistance` を書ける |

### chunkDensity

| フィールド | デフォルト値 | 説明 |
| --- | --- | --- |
| `enabled` | `true` | 密集チャンクのクリーンアップを有効にするか |
| `disabledWorlds` | `[]` | 密集クリーンアップ対象外にするワールド。文字列全体に一致する正規表現 |
| `protectTamed` | `true` | テイム済みのモブを保護する。これは密度モジュール独自の設定であり、`living` と互いに上書きし合わない |
| `protectAllay` | `true` | アレイを保護する |
| `settings.cleanNamed` | `false` | 密度ルールでカスタム名を持つモブをクリーンアップすることを許可するか |
| `settings.cleanLeashed` | `false` | リードでつながれたモブのクリーンアップを許可するか |
| `settings.cleanMounted` | `false` | 乗っている、または乗られているモブのクリーンアップを許可するか |
| `alertThreshold` | `50` | チャンク内の単一エンティティタイプの数がこの値を厳密に超えたときに警告する。カウントには保護対象のエンティティも含まれる |
| `entityLimits` | `{}` | チャンクごと・エンティティタイプごとに上限を設定する。キーは正規表現、値は 0 以上の整数。空の場合はエンティティを削除しない |

`chunkDensity` はモブのみを集計・クリーンアップします（プレイヤーとドロップアイテムは含みません）。保護設定で先にフィルタリングしてから `entityLimits` を適用します。同じ正規表現に一致する複数のタイプはその上限を共有します。重複するルールは設定順に順番に実行され、前のルールで削除済みのオブジェクトは後のルールで再びカウントされません。`alertThreshold` のカウントは保護フィルタリングより前に行われるため、保護対象のエンティティも警告の数量に含まれます。

### trashcan

| フィールド | デフォルト値 | 説明 |
| --- | --- | --- |
| `enabled` | `true` | 共有ゴミ箱を有効にするか。無効にするとドロップアイテムのクリーンアップは回収せず直接削除する |
| `collectFromDropCleanup` | `true` | ドロップアイテムのクリーンアップ時にゴミ箱へ回収するか。`trashcan.enabled` も `true` である必要がある |
| `clearIntervalSeconds` | `600` | 集約エントリごとの存続秒数。1 以上である必要がある。`null` は現在のプロセス内では時間による期限切れをしないことを表す |
| `stacking.enabled` | `true` | 同じアイテムを自動的に 1 つのエントリにまとめるか |
| `stacking.sortByCount` | `true` | エントリを数量の降順で並べ替えるか |
| `stacking.showRemainingTimeInLore` | `true` | エントリの説明に残りの存続時間を表示するか |
| `despawnRecovery.enabled` | `false` | 自然消滅したドロップアイテムを回収するか。`trashcan.enabled` が必要 |
| `despawnRecovery.disabledWorlds` | `[]` | 自然消滅の回収対象外にするワールド。文字列全体に一致する正規表現 |
| `despawnRecovery.matchers` | `[]` | 回収するアイテムタイプの正規表現。文字列全体に一致する。空の場合はどのアイテムも回収しない |

ゴミ箱はメモリ上のストレージです。内容、期限、履歴、累計削除数はサーバー再起動をまたいで保持されません。新しいアイテムをまとめても、既存のエントリの期限は延長されません。

### perWorld

| フィールド | デフォルト値 | 説明 |
| --- | --- | --- |
| `worlds.<ワールド>.enabled` | 未設定 | `false` にすると、そのワールドのドロップアイテム、モブ、密集クリーンアップは自動・手動のクリーンアップ対象にならず、自動スケジュールにも含まれない |
| `worlds.<ワールド>.intervalSeconds` | 未設定 | そのワールドの自動クリーンアップ間隔（秒）を上書きする。1 以上である必要がある。`cleanup.cron` と同時に使用できない |
| `worlds.<ワールド>.dropMaxDistance` | 未設定 | そのワールドの `drop.maxDistance` を上書きする |
| `worlds.<ワールド>.livingMaxDistance` | 未設定 | そのワールドの `living.maxDistance` を上書きする |

`perWorld.worlds` のキーは正規表現ではなく正確なワールド名です。Paper / Folia / Purpur ではワールドフォルダー名（例：`world`、`world_nether`）、Fabric / NeoForge ではディメンション ID（例：`minecraft:overworld`、`minecraft:the_nether`）を使います。コロンを含むキーは YAML で引用符で囲む必要があります。

### advanced

| フィールド | デフォルト値 | 説明 |
| --- | --- | --- |
| `menu.primaryColor` | `<gold>` | メニューのタイトル色。単一の MiniMessage カラータグである必要がある |
| `menu.secondaryColor` | `<gray>` | 説明テキストの色 |
| `menu.accentColor` | `<yellow>` | 操作ヒントの色 |
| `scheduler.cleanupTickIntervalTicks` | `20` | クリーンアップタイマーの確認間隔（tick）。1–1200。`intervalSeconds` の実際の秒数は変わらない |
| `scheduler.trashcanTickIntervalTicks` | `20` | ゴミ箱の期限切れ確認間隔（tick）。1–1200。エントリの実際の期限は変わらない |
| `scheduler.chunkScanBatchSize` | `100` | 1 回のスキャンでバッチごとに送信するチャンク数の上限。1–1000 |
| `scheduler.chunkScanIntervalTicks` | `10` | 前のバッチ完了から次のバッチ送信までの待機 tick。1–1200 |
| `papi.enabled` | `true` | PlaceholderAPI 拡張を登録するか。Paper / Folia / Purpur のみで、PAPI のインストールが必要 |
| `bStats.enabled` | `true` | bStats の統計送信を有効にするか |
| `update.enabled` | `true` | 更新を確認するか。旧 `global.updateCheck: false` でも無効になる |

## モードと一致ルール

### 2 つのクリーンアップモード

| `mode` | `matchers` が空 | `matchers` が空でない |
| --- | --- | --- |
| `remove-matching` | どのオブジェクトもクリーンアップしない | 一致したオブジェクトだけをクリーンアップする |
| `keep-matching` | 保護されていないすべてのオブジェクトをクリーンアップする | 一致したオブジェクトを残し、それ以外の保護されていないオブジェクトをクリーンアップする |

ここでいう「保護」には、そのモジュール独自の保護設定（`protectEnchanted`、`protectLore`、`protectWrittenBook`、`protectTamed`、`protectAllay`、`settings.*`）と、`typeRules` で `enabled: false` にされたタイプが含まれます。

### 正規表現の書き方

`matchers`、`disabledWorlds`、`entityLimits` のキーはすべて Java の正規表現で、**文字列全体に一致**する必要があり、「部分一致」ではありません。よく使う書き方：

| 書き方 | 実際に一致するもの |
| --- | --- |
| `DIAMOND` | `DIAMOND` のみ。`DIAMOND_BLOCK`、`DIAMOND_ORE` には一致しない |
| `DIAMOND.*` | `DIAMOND`、`DIAMOND_BLOCK`、`DIAMOND_ORE` など |
| `ZOMBIE` | `ZOMBIE` のみ。`ZOMBIE_VILLAGER` には一致しない |
| `ZOMBIE.*` | `ZOMBIE`、`ZOMBIE_VILLAGER` など |
| `.*` | すべて |
| `EXAMPLE:.*` | 名前空間が `EXAMPLE` のすべての Mod タイプ |
| `world.*` | `world`、`world_nether`、`world_the_end` などのワールド名 |

- バニラのタイプ名には名前空間が付きません（例：`DIAMOND`、`ZOMBIE`）。
- Mod のタイプは大文字の `名前空間:パス` で、例は `EXAMPLE:CUSTOM_MOB` です。
- `typeRules` と `perWorld.worlds` のキーは正規表現ではなく正確な文字列です。
- YAML では正規表現のキー、特に `*`、`?`、`[` などの文字を含むキーを引用符で囲むことを推奨します（例：`"ZOMBIE.*": 30`）。

### 距離制限

`drop.maxDistance` と `living.maxDistance` は、最寄りのプレイヤーからの距離がその値を**超えた**オブジェクトだけがクリーンアップされることを意味します。`null` は無制限を表します。プレイヤーがオンラインでない場合は「超過」として扱われるため、クリーンアップされます。`typeRules` の `maxDistance` は、グローバルの値および `perWorld` の上書き値より優先されます。

## よくあるシナリオ

### ストーンと土のドロップアイテムだけをクリーンアップする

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

`STONE` は `STONE_SLAB` に一致しません。変種もまとめてクリーンアップするには `STONE.*` と書きます。

### ゾンビ（ゾンビ村人などを含む）だけをクリーンアップする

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

通常のゾンビだけをクリーンアップしたい場合は `ZOMBIE` と書きます。

### 特定のワールドではまったくクリーンアップしない

```yaml
perWorld:
  worlds:
    world_nether:
      enabled: false
```

Fabric / NeoForge の場合：

```yaml
perWorld:
  worlds:
    "minecraft:the_nether":
      enabled: false
```

各モジュールの `disabledWorlds` で個別に除外することもできます（例：`drop.disabledWorlds: ["world_nether"]`）。ただし `perWorld.worlds.<ワールド>.enabled: false` は、そのワールドのドロップアイテム、モブ、密集クリーンアップをまとめて無効にします。

### 自動クリーンアップの間隔を変更する

```yaml
cleanup:
  intervalSeconds: 1800
  cron: null
```

`cron` を書いていた場合は、先に `null` に変更してください。`perWorld` でいずれかのワールドに `intervalSeconds` を書いた場合、`cleanup.cron` を同時に有効にすることはできません。

### 毎日午前 3 時にクリーンアップする

```yaml
cleanup:
  cron: "0 0 3 * * ?"
  intervalSeconds: 600
```

`cron` を有効にすると、`intervalSeconds` は自動クリーンアップの時刻を決めなくなります。`cron` は Quartz 形式を使用し、Linux の crontab の 5 フィールド形式ではありません。`perWorld` に `intervalSeconds` を書くことはできず、書くと検証に失敗します。

### 名前付き、テイム済み、リード、騎乗中のモブを保護する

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

`living` と `chunkDensity` はそれぞれ独自の保護設定を持ち、互いに継承しません。片方のモジュールだけを変更しても、もう片方には影響しません。

### プレイヤーから遠いドロップアイテムだけをクリーンアップする

```yaml
drop:
  maxDistance: 8
```

最寄りのプレイヤーから 8 ブロック以内のドロップアイテムはクリーンアップされず、8 ブロックを超えたものだけがクリーンアップされます。プレイヤーがオンラインでない場合、すべてのドロップアイテムが「超過」として扱われます。

### 更新確認と bStats を無効にする

```yaml
advanced:
  update:
    enabled: false
  bStats:
    enabled: false
```

旧設定の `global.updateCheck: false` でも引き続き更新確認は無効になります。新しい設定では `advanced.update.enabled` の使用を推奨します。

### ドロップアイテムのクリーンアップで回収せず、直接削除する

```yaml
trashcan:
  enabled: false
```

または、ゴミ箱を有効にしたままドロップアイテムの回収だけを無効にする：

```yaml
trashcan:
  enabled: true
  collectFromDropCleanup: false
```

どちらか一方でも無効にすると、ドロップアイテムのクリーンアップは直接削除され、ゴミ箱には入らなくなります。

### ゴミ箱を時間で期限切れにしない

```yaml
trashcan:
  clearIntervalSeconds: null
```

期限切れにならないのは現在のサーバープロセス内だけで、再起動後はやはりすべて失われます。

### 自然消滅したドロップアイテムを回収する

```yaml
trashcan:
  enabled: true
  despawnRecovery:
    enabled: true
    disabledWorlds: []
    matchers: ["DIAMOND", "DIAMOND.*"]
```

一致するアイテムタイプだけを回収します。`matchers` が空の場合はどのアイテムも回収されません。自然消滅だけを扱い、プレイヤーが拾ったものやクリーンアップで削除されたドロップアイテムは扱いません。

### エンティティ数量アラートを有効にする

```yaml
cleanup:
  alertEnabled: true
  alertEntityThreshold: 500
  alertCheckIntervalSeconds: 600
```

ワールド別・エンティティタイプ別に集計し、数量がしきい値に達したときに `eclean.alerts` 権限を持つオンラインプレイヤーへ通知します。これは `chunkDensity.alertThreshold` とは別のもので、後者はチャンク内の単一エンティティタイプを数え、密度クリーンアップの結果でのみ通知します。

### すべてのクリーンアップを一時的に無効にする

```yaml
drop:
  enabled: false
living:
  enabled: false
chunkDensity:
  enabled: false
```

モジュールを無効にすると、手動の `/eclean clean ...` でもそのモジュールのオブジェクトは削除されなくなります。現在「自動クリーンアップだけを無効にする」ための独立したスイッチはありません。手動クリーンアップを残したい場合はモジュールを無効にせず、自動クリーンアップが引き続き間隔または Cron で実行されることに注意してください。

## 変更後の確認方法と、設定を壊した場合の対処

推奨する順序：

1. `/eclean config validate`：ディスク上の現在のプリセットと言語ファイルを確認するだけ。変更は適用しない。
2. `/eclean config diff`：どのフィールドが実行中の設定と異なるかを表示する。リロードは行わない。
3. `/eclean reload`：設定と言語を検証して適用する。失敗した場合は直前の有効な設定を使い続ける。
4. `/eclean config effective [ワールド名]`：実行中のルール、ワールド上書き、その出所を確認する。
5. `/eclean clean --preview`：実際にクリーンアップされるオブジェクトをプレビューする。削除、履歴の書き込み、カウントダウンの変更は行わない。

初回起動時の読み込みに失敗した場合、自動・手動のクリーンアップと回収は停止します。ファイルを修正して `/eclean reload` を実行すると復旧します。既存の設定ファイルを誤って削除した場合もエラーになり、削除範囲を広げる可能性のあるデフォルトルールが再生成されることはありません。

大規模なルールを変更する前に、データディレクトリ全体、または少なくとも `config/` ディレクトリをコピーすることを推奨します。旧バージョンからのアップグレードで生成される `config-backup-<タイムスタンプ>/` は永久に保持されるため、実行中の設定として編集しないでください。

## 言語と UI

- バックエンドサーバーはプレイヤーごとの Minecraft クライアント言語に従って、コマンドの応答、メニュー、クリーンアップの告知、アラートを表示します。クライアント Mod は不要です。言語を切り替えた後は、開いているメニューを閉じて開き直してください。
- コンソール、プレイヤー以外のコマンド実行元、利用可能な翻訳がないプレイヤーは `global.language` を使用します。デフォルトは `zh_cn` です。
- 組み込み言語：`zh_cn`、`zh_tw`、`en_us`、`ja_jp`、`ko_kr`、`de_de`、`fr_fr`、`es_es`、`pt_br`、`ru_ru`。同じ言語の他の地域では対応する翻訳が使われます。例えば `zh_hk` は繁体字中国語、`es_mx` はスペイン語、`en_gb` は英語を使用します。
- データディレクトリの `lang/<言語コード>.yml` で一部の文言を上書きしたり、新しい言語を追加したりできます（例：`lang/fr_ca.yml`）。`{world}` などのプレースホルダーと MiniMessage タグを保持し、保存後に `/eclean reload` を実行してください。欠落している、または互換性のないエントリは組み込み言語またはサーバー言語にフォールバックします。形式が不正な追加言語ファイルは警告を記録してスキップされ、既存の翻訳ファイルは上書きされません。
- エンティティ名とアイテム名には Minecraft の翻訳が使われ、ゲーム ID と設定キーは翻訳されません。ゴミ箱の検索は、クライアント言語のバニラ名、英語名、アイテム ID に対応します。クライアントのリソースパックや Mod のカスタム訳名はバニラの検索インデックスに含まれません。
- メニューの色は `advanced.menu` の 3 つのカラータグで制御され、アイテム自体のメタデータは変更されません。

## スケジュール、スキャン、その他の動作

- クリーンアップと統計はチャンクをバッチ単位でスキャンします。デフォルトでは 1 バッチあたり最大 100 チャンクで、前のバッチが完了してから 10 tick 待って次のバッチを送信します。クリーンアップはアンロードされたチャンクをスキップし、結果でカウントします。統計はチャンクのアンロードやタスクの失敗が発生すると収集失敗を報告し、既存の完全なキャッシュを保持します。
- Fabric と NeoForge でクリーンアップモジュールが有効で、`cleanup.cleanWhenNoPlayers: true` が設定されている場合、空のサーバーは定期クリーンアップを実行するために稼働を続けます。それ以外の場合は `pause-when-empty-seconds` の一時停止設定に従います。未完了の手動クリーンアップは先に実行完了します。
- 更新確認は起動または有効化から約 20 秒後に初めて実行され、その後は 6 時間ごとに確認します。バージョンは SemVer で比較され、`v` 接頭辞を許可します。正式版にはより新しい正式版のみを通知し、プレリリース版のインストールにはより新しいプレリリース版も通知されます。確認に失敗した場合は通知を間引いて伝え、更新を自動でダウンロードまたはインストールすることはありません。

## 次のステップ

- コマンド、引数、メニュー操作：[コマンドとメニュー](Commands.md)
- 権限ノードと付与の例：[権限](Permissions.md)
- TAB やスコアボードで統計を表示する：[PlaceholderAPI プレースホルダー](Placeholders.md)
- 複数のバックエンドサーバーでルールを統一する：[Velocity 集中設定](Velocity.md)
