# Velocity 集中配置

[返回首页](../README-zh.md) · [English](Velocity.md) | 简体中文

Velocity 插件只审核、发布和分发配置。**清理仍由各子服执行**；代理不会扫描实体，也不会远程执行命令。请使用 Velocity 4.4.2 和 Java 25。Beta 建议先在白名单内选一两台非关键子服试用。

## 安装与注册

1. 将 [EClean 通用 JAR](../README-zh.md#安装)放入 Velocity 的 `plugins/`，Paper、Folia、Purpur 子服的 `plugins/` 也用同一份 JAR。Fabric 和 NeoForge 子服安装同一发行版中与加载器和游戏版本匹配的模组 JAR。重启前移除旧的 EClean JAR。启动 Velocity 后会生成 `plugins/eclean/config-sync/` 模板。
2. 每个子服使用**不同的随机令牌**（至少 32 个 URL 安全字符），通过进程环境变量注入 Velocity 与对应子服。不要把令牌值写进配置、命令、日志或版本库。
3. 编辑 Velocity 的 `plugins/eclean/config-sync/settings.yml`，下例为代理与子服在同一台机器、共享回环网络时的设置：

   ```yaml
   enabled: true
   bind: 127.0.0.1
   port: 8798
   backends:
     survival: ECLEAN_SYNC_SURVIVAL_TOKEN
     lobby: ECLEAN_SYNC_LOBBY_TOKEN
   ```

   映射键必须与 Velocity 已注册的子服名称完全一致，使用小写字母、数字、点、下划线或连字符，以字母或数字起头。一个子服只能用自己的令牌。默认不监听。跨机器连接须使用 HTTPS：将监听地址限制在后端专用网络，防火墙仅放行子服，并在代理端配置 `tls: { key-store: sync.p12, password-env: ECLEAN_SYNC_TLS_PASSWORD }`。证书的主机名须匹配子服使用的 HTTPS 域名，且证书链受子服 JVM 信任；不要关闭证书验证。
4. 在每个需要同步的子服的 EClean 数据目录（Paper、Folia、Purpur 为 `plugins/EClean-Modern/`，Fabric、NeoForge 为 `config/eclean/`）创建 `sync.yml`：

   ```yaml
   enabled: true
   endpoint: http://127.0.0.1:8798
   server-id: survival
   token-env: ECLEAN_SYNC_SURVIVAL_TOKEN
   poll-seconds: 30
   use-local-on-start: false
   ```

   `endpoint` 只写协议、主机和可选端口，不附路径或参数；HTTP 仅允许回环地址。轮询可设为 5–3600 秒。修改监听、注册、后端同步设置或令牌后重启相关进程。玩家不需要在线，客户端不必装模组。

## 编辑范围并发布

在代理端 `config-sync/draft/` 中维护：

- `default.yml`：全网基础规则。必须明确写好 `drop.enabled`、`living.enabled`、`chunkDensity.enabled`、`trashcan.enabled`；自带模板全部关闭。只允许同步 `cleanup`、`drop`、`living`、`chunkDensity`、`trashcan`、`perWorld`。语言、权限、调度容量、更新检查和连接凭证仍由子服管理。
- `scope.yml`：选择谁能拿到配置。模式只能选一个。`allowlist` 是默认，列表为空表示谁也不下发；`denylist` 则发给已注册同步且未被排除的服。未注册同步的子服永远不接收。这里用的是 Velocity 子服名，不是世界名，也不支持通配符。

  ```yaml
  mode: allowlist
  servers: [survival, lobby]
  groups:
    - id: gameplay
      servers: [survival]
  ```

- `groups/gameplay.yml` 和 `servers/survival.yml`：可选覆盖文件。先套用默认，然后按 `scope.yml` 的顺序套用匹配分组（后面优先），最后套用单服。映射逐键合并，列表和标量整体替换，可用 `{}` 清空嵌套映射、`[]` 清空列表。对顺序敏感的规则，建议在覆盖中先清空再按所需顺序重写。

在 **Velocity 控制台**执行以下命令（从游戏执行时需要代理端 `eclean.network.config` 权限）：

| 命令 | 行为 |
| --- | --- |
| `/eclnetwork config preview` | 校验草稿，列出目标、排除服及各服变化，并返回确认码；不会应用。 |
| `/eclnetwork config publish <确认码>` | 发布已预览的规则。更改后要重新预览；确认码短时有效。 |
| `/eclnetwork config status` | 查看目标版本、最近查询、实际应用版本，以及子服拒绝的原因代码。没有回报不等于已应用。 |
| `/eclnetwork config history [版本]` | 查看已保存的发布版本，或打开指定版本的审计详情。 |
| `/eclnetwork config rollback <版本>` | 预览回滚；再用 `/eclnetwork config rollback <版本> <确认码>` 发布一个新的版本。 |

保存草稿不会自动发布。普通版本回滚只恢复**当前允许同步且旧版本也包含**的子服规则；不重新纳入被排除的服，不改动旧版本没有记录的当前目标。

代理管理命令支持简体中文和英语；玩家按客户端语言、控制台按代理 JVM 语言选择，未匹配时使用英语。子服原有的多语言支持不受影响。

## 灰度发布

已有两台或更多受管子服需要改规则时，可以先让其中一部分试跑。首次接入先用普通 `publish` 建立基线；灰度时不改已发布的子服范围，试点只能从实际有变更的子服中选择，且至少留一台待推广。需要增减受管子服时，单独执行普通发布。

| 命令 | 行为 |
| --- | --- |
| `/eclnetwork config rollout preview survival-1,survival-2` | 预览规则差异、试点服和暂不下发的服。 |
| `/eclnetwork config rollout start survival-1,survival-2 <确认码>` | 冻结审核过的规则，只发给试点；其他服的规则和目标版本不变。 |
| `/eclnetwork config rollout status` | 查看灰度阶段和试点的已应用、拒绝、未回报状态；`config status` 可查每台服的实际版本和最近查询。 |
| `/eclnetwork config rollout promote [确认码]` | 不带确认码先预览。只有所有试点确认应用同一阶段的配置，才能手动推广给其余服。 |
| `/eclnetwork config rollout rollback [确认码]` | 不带确认码先预览。推广前只恢复试点服；推广后也仅恢复本次动过的服。 |

灰度开始后再编辑草稿，不会改变已冻结的规则。试点拒绝或没有回报本阶段版本时不能推广，代理也不会自动扩大范围。代理重启会保留计划，但试点必须重新回报。回滚用更高的版本恢复规则，暂时离线的受影响子服也能在上线后拉取；回滚**不能恢复已经清掉的实体或物品**。完成或取消灰度阶段后，才可以执行普通发布；有更新的发布后，前一次灰度不能再用局部回滚。用 `config history <版本>` 查看某阶段的操作者、目标与变化字段。

升级 Velocity 插件前请备份 `plugins/eclean/config-sync/state.json`。新版能读取现有 Beta 归档，不会重置发布方身份；旧版插件读不了新版写出的归档。不要用旧备份直接替换新版归档，因为子服不会接受更低的版本。

## 断线、排除与交还本地管理

子服校验成功并保存快照后才报告已应用。校验、写入或启用失败会保留上一次有效规则。代理断线、把子服移出名单或给子服设置 `enabled: false` **只会停止后续更新**，不会回到本地配置；有效快照在重启后也仍可用。首次同步前，子服继续使用有效的本地配置。状态回报在代理重启后逐步重新收集，发布及历史保存在代理数据目录中，不要手工清空发布状态来「回滚」。

如果要明确交还本地管理，先检查本地规则，再在子服 `sync.yml` 中同时写 `enabled: false` 和 `use-local-on-start: true`，重启。只有本地配置通过校验并启用后才移除受管快照。快照同时绑定代理地址、子服 ID 和代理发布历史里的持久身份；即使在原地址重新搭建代理，新发布方也不能覆盖旧快照。迁移时请备份并保留代理的发布历史；如果确实要更换来源，先通过上述流程交还本地管理，再启用同步。受管期间，子服可重载本地语言和其他本地字段，但不会替换代理下发的规则。
