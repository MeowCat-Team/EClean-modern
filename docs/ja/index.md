---
layout: docs-home
pageClass: docs-home-page
sidebar: false
intro:
  name: EClean Modern
  tagline: Minecraft サーバーの定期クリーンアップ、保護ルール、共有ゴミ箱を設定します。
  index: ドキュメント
  preview: クリーンアップのプレビュー
  previewDetails: エンティティを削除せず、現在のルールで何が対象になるか確認します。
  copy: コマンドをコピー
  copied: コマンドをコピーしました。
  copyError: クリップボードを使用できません。コマンドを手動でコピーしてください。
resources:
  - title: 設定ガイド
    details: フィールド、デフォルト値、完全な設定例、よくあるシナリオ。
    link: /ja/Configuration
  - title: コマンドとメニュー
    details: プレビュー、クリーンアップ、ゴミ箱、メニュー、クリーンアップ履歴。
    link: /ja/Commands
  - title: 権限
    details: 権限ノード、LuckPerms のロールテンプレート、プラットフォームごとの違い。
    link: /ja/Permissions
  - title: プレースホルダー
    details: TAB、スコアボード、ホログラムで使える統計変数。
    link: /ja/Placeholders
  - title: Velocity 集中設定
    details: 単一サーバーの接続、段階的リリース、ロールバック、ローカル管理への切り戻し。
    link: /ja/Velocity
  - title: GitHub
    details: ソースコード、リリース、問題の報告。
    link: https://github.com/MeowCat-Team/EClean-modern
---

## 5 分で始める

<QuickPreview />

1. プラグインまたは Mod をインストールし（すべてのプラットフォームで Java 25 が必要）、サーバーを一度起動して EClean に設定ファイルを生成させます。
   - Paper / Folia / Purpur：`plugins/EClean-Modern/config/normal/config.yml`
   - Fabric / NeoForge：`config/eclean/config/normal/config.yml`
2. まずルールは変更せず、`/eclean clean --preview` を実行して、デフォルト設定で何がクリーンアップされるかを確認します。
3. 調整が必要な場合は `normal/config.yml` を編集し、続けて `/eclean config validate`、`/eclean reload` を実行します。
4. もう一度 `/eclean clean --preview` でクリーンアップ対象を確認します。問題なければ自動クリーンアップを実行させます。

> **注意：** デフォルト設定ではドロップアイテムが定期クリーンアップされます。デフォルトではゴミ箱が有効で、アイテムはいったんゴミ箱に入り 600 秒保持されます。サーバー再起動後、ゴミ箱の内容は保持されません。詳細は[設定ガイド](Configuration.md)を参照してください。

## よく使うコマンド

| コマンド | 用途 | 使う場面 |
| --- | --- | --- |
| `/eclean clean --preview` | クリーンアップ対象をプレビューし、エンティティは削除しない | ルール変更後、本番投入前 |
| `/eclean clean` | 今すぐ 1 回クリーンアップを実行する | ルールを確認した後 |
| `/eclean reload` | 設定と言語をリロードする | 設定変更後 |
| `/eclean trash` | 共有ゴミ箱を開く | プレイヤーがアイテムを取り戻す必要があるとき |
| `/eclean history` | 最近のクリーンアップ履歴を表示する | クリーンアップ結果を調査するとき |
| `/eclean config effective` | 現在有効なルールとその出所を表示する | ルールが期待どおりに反映されていないとき |

完全なコマンド、引数、メニュー操作については[コマンドとメニュー](Commands.md)を参照してください。
