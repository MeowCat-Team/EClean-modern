# 権限

[ホームに戻る](index.md) · [コマンドとメニュー](Commands.md)

EClean は各コマンドと操作ごとに独立した権限を登録しており、デフォルトではすべて OP です。`eclean.admin` は旧バージョンとの互換用の総合管理権限で、すべての機能を付与します。`eclean.trash` はゴミ箱を開くことと同等です。

## つまずきやすい 2 つのポイント

**1. 「プレビュー」だけを付与して「実行」を付与しないことはできない**

`--preview` には 2 つの権限が必要です。対象のクリーンアップ権限と `eclean.command.clean.preview` です。ただし、同じ対象の権限があれば実際のクリーンアップも直接実行できます。例えば `eclean.command.clean.all` と `eclean.command.clean.preview` の両方を付与すると、相手はプレビューもできるし、`/eclean clean` も直接実行できます。

クリーンアップを実行させたくない場合は、クリーンアップ対象の権限を付与しないでください。そうすれば `--preview` も使用できなくなります。

**2. 親権限がすべての子権限を含むとは限らない**

| 親権限 | 付与されるもの | 付与されないもの |
| --- | --- | --- |
| `eclean.command.clean` | `clean.all`、`clean.entity`、`clean.drop`、`clean.chunk` | `clean.preview`、`clean.trash` |
| `eclean.command.stats` | `stats.self`、`stats.world`、`stats.gui` | — |
| `eclean.command.status` | `status.world`、`status.all` | — |
| `eclean.command.entity` | `entity.self`、`entity.world`、`entity.chunk` | — |
| `eclean.command.top` | `top.entity`、`top.chunk` | — |
| `eclean.command.trash` | `trash.open`、`trash.stats` | — |
| `eclean.command.show` | 密集エンティティメニューを開く | `show.teleport`、`show.clean` |

`stats gui <ワールド名>` で他のワールドを表示する場合は、`stats.gui` と `stats.world` の両方が必要です。

## 非 OP への権限付与（LuckPerms の例）

以下のコマンドは LuckPerms を例にしています。他の権限プラグインでも同じ権限ノードを使用し、コマンドの書き方だけが異なります。グループ名は自分のグループ名に置き換えてください。

### 読み取り専用のインスペクターグループ

統計、状態、ランキング、エンティティ分布、クリーンアップ履歴、密集エンティティメニューを閲覧できますが、クリーンアップ、テレポート、削除は実行できません：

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

`show` は密集エンティティメニューを開くことのみを許可します。メニュー内のテレポートと削除にはそれぞれ `show.teleport` と `show.clean` が必要ですが、ここでは付与していません。

### 当番モデレーターグループ

プレビューとクリーンアップの実行、履歴と統計の閲覧ができます：

```text
/lp group moderator permission set eclean.command.clean.all true
/lp group moderator permission set eclean.command.clean.preview true
/lp group moderator permission set eclean.command.history true
/lp group moderator permission set eclean.command.stats.self true
/lp group moderator permission set eclean.command.stats.world true
/lp group moderator permission set eclean.command.stats.gui true
```

注意：このグループは `/eclean clean` を実際に実行できます。プレビューだけではありません。特定の種類のクリーンアップだけを許可したい場合は、`clean.all` を対応する `clean.drop`、`clean.entity`、`clean.chunk` に置き換えてください。

### ゴミ箱ヘルパーグループ

```text
/lp group helper permission set eclean.command.trash.open true
/lp group helper permission set eclean.command.trash.stats true
/lp group helper permission set eclean.alerts true
```

ゴミ箱を空にすることを許可する場合は、別途 `eclean.command.clean.trash` を付与します。

### 管理者グループ

```text
/lp group admin permission set eclean.admin true
```

または OP を直接使用します。`eclean.admin` は EClean のすべての機能を付与します。

権限を付与した後、プレイヤーが `/eclean` を入力すると、補完リストにはそのプレイヤーが権限を持つコマンドのみが表示されます。権限プラグインの確認コマンドで、ノードが有効になっているか確認することもできます。

## 権限ノード一覧

### クリーンアップ

| 権限ノード | 許可される操作 |
| --- | --- |
| `eclean.command.clean` | 親権限：`all`、`entity`、`drop`、`chunk` の実行権限を付与。`preview` と `clean.trash` は含まない |
| `eclean.command.clean.all` | 完全なクリーンアップを実行する。`/eclean clean` と `/eclean clean all ...` を含む |
| `eclean.command.clean.entity` | モブのクリーンアップを実行する |
| `eclean.command.clean.drop` | ドロップアイテムのクリーンアップを実行する |
| `eclean.command.clean.chunk` | 密集エンティティのクリーンアップを実行する |
| `eclean.command.clean.preview` | `--preview` を使用する。対象のクリーンアップ権限も必要 |
| `eclean.command.clean.trash` | 共有ゴミ箱を空にする |

### 設定とメンテナンス

| 権限ノード | 許可される操作 |
| --- | --- |
| `eclean.command.config` | 設定の表示、検証、比較、プリセットの切り替え |
| `eclean.command.reload` | 設定と言語のリロード |
| `eclean.command.debug` | デバッグメッセージの切り替え |

### 統計と照会

| 権限ノード | 許可される操作 |
| --- | --- |
| `eclean.command.stats` | 親権限：`stats.self`、`stats.world`、`stats.gui` を付与 |
| `eclean.command.stats.self` | 現在のワールドの統計を表示する |
| `eclean.command.stats.world` | 指定したワールドの統計を表示する。`stats gui <ワールド>` で他のワールドを表示する場合も必要 |
| `eclean.command.stats.gui` | 統計メニューを開く |
| `eclean.command.status.world` | 指定したワールドの状態を表示する |
| `eclean.command.status.all` | サーバー全体の状態を表示する |
| `eclean.command.entity.self` | 現在のワールドのエンティティ分布を照会する |
| `eclean.command.entity.world` | 指定したワールドのエンティティ分布を照会する |
| `eclean.command.entity.chunk` | 指定したチャンクのエンティティ詳細を照会する |
| `eclean.command.players` | オンラインプレイヤーの座標を表示する |
| `eclean.command.top.entity` | エンティティタイプのランキングを表示する |
| `eclean.command.top.chunk` | チャンクのランキングを表示する |
| `eclean.command.history` | クリーンアップ履歴を表示する |

### メニュー、テレポート、ゴミ箱

| 権限ノード | 許可される操作 |
| --- | --- |
| `eclean.command.show` | 密集エンティティ統計メニューを開く |
| `eclean.command.show.teleport` | 密集エンティティメニュー内でテレポートする |
| `eclean.command.show.clean` | 密集エンティティメニュー内でエンティティを削除する |
| `eclean.command.teleport` | `/eclean tp` でテレポートする |
| `eclean.command.trash` | 親権限：`trash.open`、`trash.stats` を付与 |
| `eclean.command.trash.open` | 共有ゴミ箱を開く。旧エイリアスは `eclean.trash` |
| `eclean.command.trash.stats` | ゴミ箱の統計を表示する |
| `eclean.trash` | 旧バージョン互換の権限。`eclean.command.trash.open` と同等 |
| `eclean.alerts` | プラグインからの自動通知（エンティティ数量アラートと密集アラート）を受け取る |

### その他

| 権限ノード | 許可される操作 |
| --- | --- |
| `eclean.admin` | 旧バージョン互換の総合管理権限。すべての機能を付与する |
| `eclean.network.config` | Velocity プロキシ側の設定コマンドを使用する。プロキシのコンソールでは常に使用できる |

旧バージョンのエイリアスも引き続き互換性があります（例：`eclean.clean.*`、`eclean.stats`、`eclean.history` など）。新しい設定では、上の表にある正規のノードのみを使用することを推奨します。

## プラットフォームごとの違い

- **Paper / Folia**：標準の Bukkit 権限を使用します。権限プラグインが特定の機能（その親権限や互換エイリアスを含む）を明示的に取り消した場合、拒否が他のエイリアス、親権限、`eclean.admin` による付与より優先されます。権限が付与されていない非 OP プレイヤーのデフォルト拒否は、リーフ権限を個別に付与することを妨げません。
- **Fabric**：デフォルトでは OP レベル 2 が必要です。ネイティブの権限識別子では最初のドットがコロンに変換されます（例：`eclean:command.clean.all`、`eclean:admin`）。互換エイリアスも同じ規則で変換されます。
- **NeoForge**：ドット区切りの権限ノードをネイティブの PermissionAPI に登録します。デフォルトのハンドラーは OP レベル 2、親ノード、互換エイリアス、`eclean.admin` による付与をサポートします。カスタム権限ハンドラーが現在の機能に対して返すブール値が最終結果であり、EClean は自身のフォールバックによって `false` を迂回しません。26.3 / 26.4 では `config/neoforge-synced.toml` に `permissionHandler` を設定し、26.1.2 / 26.2 では `<ワールドディレクトリ>/serverconfig/neoforge-server.toml` に設定します。
- **Velocity**：`eclean.network.config` はプロキシ側の設定コマンドの使用を許可します。バックエンドサーバーの権限がプロキシ側の権限を付与することはありません。

## 権限が有効にならない場合の確認方法

1. 権限ノードのプラットフォームごとの書き方を確認します。Paper / NeoForge はドット区切り、Fabric はコロン形式、Velocity はプロキシ側の権限です。
2. 明示的に取り消されていないことを確認します（Paper / Fabric では拒否が他の付与より優先されます）。
3. 追加の権限が不足していないか確認します。`--preview` には `clean.preview`、ワールドをまたぐ統計メニューには `stats.gui` + `stats.world`、メニュー内のテレポート／削除には `show.teleport` / `show.clean` が必要です。
4. 親権限を付与した場合は、それが対象の子権限を実際に含むことを確認します。例えば `eclean.command.clean` は `clean.preview` を含みません。
5. 権限プラグインを変更した後は、保存してプレイヤーに再確認させます。`/eclean` の補完リストまたは権限プラグインの確認コマンドで結果を確認します。
6. NeoForge でカスタム権限ハンドラーを使用する場合は、その機能に対して `true` を返していることを確認します。親ノードの結果だけを返していないようにしてください。

## 次のステップ

- コマンドと引数：[コマンドとメニュー](Commands.md)
- 設定フィールドと例：[設定ガイド](Configuration.md)
- プレースホルダー：[PlaceholderAPI プレースホルダー](Placeholders.md)
