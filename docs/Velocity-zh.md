# Velocity 集中配置

[返回首页](index.md) · [配置说明](Configuration-zh.md)

Velocity 插件只审核、发布和分发配置。**清理仍由各子服执行**；代理不会扫描实体，也不会远程执行命令。请使用 Velocity 4.4.2 和 Java 25。这个功能目前是 Beta，建议先在白名单内选一两台非关键子服试用。

## 什么时候需要看这页

- 只有一台子服，或者每台子服各自管理规则：不需要集中配置，按[配置说明](Configuration-zh.md)在子服本地配置即可。
- 多台子服想统一规则、先在一部分子服试跑、出问题时统一回滚：继续往下看。

即使启用了集中配置，清理仍然发生在子服；代理断线时，子服会继续使用已经应用的最后一份受管规则，直到你明确交还本地管理。

## 先认识几个词

| 词 | 意思 |
| --- | --- |
| 草稿 | 代理端 `config-sync/draft/` 里的配置；保存草稿不会自动发布 |
| 预览 | 校验草稿，列出目标子服、排除项和变化，并返回确认码；不会应用 |
| 发布 | 用确认码把预览过的规则发布成一个新版本 |
| 版本 | 每次发布递增的版本号；子服按版本拉取 |
| 灰度 / 试点 | 先把新规则发给一部分子服试跑，确认后再推广给其余子服 |
| 受管快照 | 子服最后一次成功应用的代理规则；代理断线或重启后仍可使用 |
| 交还本地管理 | 让子服停止使用受管快照，重新使用自己的本地配置 |

## 安装与目录

1. 把 EClean 的 Universal JAR 放入 Velocity 的 `plugins/`；Paper、Folia、Purpur 子服的 `plugins/` 也使用同一份 JAR。Fabric 和 NeoForge 子服安装同一发行版中与加载器和游戏版本匹配的模组 JAR。重启前移除旧的 EClean JAR。
2. 启动 Velocity 后会生成 `plugins/eclean/config-sync/` 模板。目录大致如下：

```text
plugins/eclean/config-sync/
├── settings.yml          # 代理监听与子服注册
├── draft/
│   ├── default.yml       # 全网基础规则
│   ├── scope.yml         # 下发给哪些子服
│   ├── groups/           # 可选：分组覆盖
│   └── servers/          # 可选：单服覆盖
└── state.json            # 运行后生成：发布历史与状态
```

3. 每个需要同步的子服使用**不同的随机令牌**（至少 32 个 URL 安全字符），通过进程环境变量注入 Velocity 和对应子服。不要把令牌值写进配置、命令、日志或版本库。

生成令牌的两种方式：

```bash
# Linux / macOS
openssl rand -hex 32
```

```powershell
# PowerShell 7 / .NET
[Convert]::ToHexString([Security.Cryptography.RandomNumberGenerator]::GetBytes(32)).ToLowerInvariant()
```

### 设置环境变量

代理进程需要看到 `settings.yml` 里列出的所有子服令牌变量；每个子服进程需要看到自己 `sync.yml` 里 `token-env` 指定的变量。变量名可以自定，但要符合 `[A-Za-z_][A-Za-z0-9_]{0,127}`；配置文件里写的是变量名，不是令牌值。

Linux（systemd）示例：

```text
# /etc/eclean-sync.env，权限设为 600
ECLEAN_SYNC_SURVIVAL_TOKEN=<生成的长随机串>
ECLEAN_SYNC_LOBBY_TOKEN=<另一条不同的长随机串>
```

```ini
# systemd 服务单元中
EnvironmentFile=/etc/eclean-sync.env
```

Windows 示例：

```powershell
setx ECLEAN_SYNC_SURVIVAL_TOKEN "<生成的长随机串>"
```

`setx` 只影响之后启动的进程；设置后重新打开终端，并重启 Velocity 和子服。使用面板服时，在启动设置的环境变量区域添加同名变量，然后重启进程。

## 最小接入流程：先接一台子服

下面以子服名 `survival`、令牌变量名 `ECLEAN_SYNC_SURVIVAL_TOKEN` 为例。

### 1. 配置代理监听

编辑 Velocity 的 `plugins/eclean/config-sync/settings.yml`：

```yaml
enabled: true
bind: 127.0.0.1
port: 8798
backends:
  survival: ECLEAN_SYNC_SURVIVAL_TOKEN
```

- `backends` 的键必须和 Velocity 已注册的子服名完全一致。子服名只能使用小写字母、数字、点、下划线或连字符，并以字母或数字开头。
- 一个子服只能使用自己的令牌；不同的子服不能共用同一个令牌。
- 默认 `enabled: false`，不会监听。`bind: 127.0.0.1` 只接受本机回环连接；跨机器连接见下面的“跨机器与 HTTPS”。

### 2. 配置子服同步

在每个需要同步的子服的 EClean 数据目录（Paper / Folia / Purpur 为 `plugins/EClean-Modern/`，Fabric / NeoForge 为 `config/eclean/`）创建 `sync.yml`：

```yaml
enabled: true
endpoint: http://127.0.0.1:8798
server-id: survival
token-env: ECLEAN_SYNC_SURVIVAL_TOKEN
poll-seconds: 30
use-local-on-start: false
```

- `server-id` 必须和代理 `backends` 里的键一致。
- `token-env` 是该子服进程里的环境变量名。
- `endpoint` 只写协议、主机和可选端口；路径只能为空或 `/`，不能带参数、片段或用户信息。HTTP 只允许 `localhost`、`127.0.0.1` 或 `[::1]`。
- `poll-seconds` 可设为 5–3600 秒。
- `use-local-on-start: true` 不能和 `enabled: true` 同时使用。

### 3. 写草稿并选择范围

代理端 `config-sync/draft/default.yml` 是全网基础规则，必须明确写好这四个开关；模板里全部是 `false`：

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

上面的示例只清理石头掉落物，并保留垃圾桶。你可以按[配置说明](Configuration-zh.md)的字段写更完整的规则。

只允许同步这些部分：`cleanup`、`drop`、`living`、`chunkDensity`、`trashcan`、`perWorld`。语言、权限、调度容量、更新检查和连接凭证仍由子服本地管理。

`config-sync/draft/scope.yml` 决定下发给谁：

```yaml
mode: allowlist
servers: [survival]
```

- `allowlist` 是模板默认模式；列表为空表示谁也不下发。
- `denylist` 会发给已注册同步且未被排除的子服。
- 未注册同步的子服永远不接收。
- 这里用的是 Velocity 子服名，不是世界名，也不支持通配符。

### 4. 预览、发布、确认

在 **Velocity 控制台**执行：

```text
/eclnetwork config preview
/eclnetwork config publish <确认码>
/eclnetwork config status
```

- 保存草稿不会自动发布。
- `preview` 校验草稿，列出目标、排除服及各服变化，并返回确认码；不会应用。
- `publish` 发布已预览的规则。更改草稿后要重新预览；确认码短时有效。
- `status` 查看目标版本、最近查询、实际应用版本，以及子服拒绝的原因代码。没有回报不等于已应用。
- 在游戏内执行需要代理端 `eclean.network.config` 权限；代理控制台始终可用。

当 `status` 显示该子服已经应用目标版本，才算接入成功。如果显示拒绝，先看原因代码，再检查令牌、子服名、范围和配置内容。

## 草稿、覆盖与合并

`draft/` 下的文件：

- `default.yml`：全网基础规则。
- `scope.yml`：选择目标子服和分组。
- `groups/<分组ID>.yml`：可选，分组覆盖。
- `servers/<子服名>.yml`：可选，单服覆盖。

应用顺序是：先套用 `default.yml`，再按 `scope.yml` 中列出的顺序套用匹配的分组（后面的优先），最后套用单服覆盖。映射逐键合并；列表和标量整体替换。可以用 `{}` 清空嵌套映射、用 `[]` 清空列表。对顺序敏感的规则，建议在覆盖中先清空再按所需顺序重写。

示例：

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

`gameplay` 组里的 `matchers` 会**整体替换**默认的 `matchers`，不会追加；`survival` 的 `intervalSeconds` 只覆盖该子服。

## 普通发布、回滚与历史

| 命令 | 行为 |
| --- | --- |
| `/eclnetwork config preview` | 校验草稿，列出目标、排除服及各服变化，并返回确认码；不会应用 |
| `/eclnetwork config publish <确认码>` | 发布已预览的规则 |
| `/eclnetwork config status` | 查看目标版本、最近查询、实际应用版本和拒绝原因 |
| `/eclnetwork config history [版本]` | 查看已保存的发布版本，或打开指定版本的审计详情 |
| `/eclnetwork config rollback <版本>` | 预览回滚 |
| `/eclnetwork config rollback <版本> <确认码>` | 用更高的版本发布这次回滚 |

普通版本回滚只恢复**当前允许同步且旧版本也包含**的子服规则；不会重新纳入被排除的服，也不会改动旧版本没有记录的当前目标。回滚会生成一个更高的版本，暂时离线的受影响子服上线后也能拉取。回滚**不能恢复已经清掉的实体或物品**。

升级 Velocity 插件前，请备份 `plugins/eclean/config-sync/state.json`。新版能读取现有 Beta 归档，不会重置发布方身份；旧版插件读不了新版写出的归档。不要用旧备份直接替换新版归档，因为子服不会接受更低的版本。

## 灰度发布

已有两台或更多受管子服需要改规则时，可以先让其中一部分试跑。

- 首次接入先用普通 `publish` 建立基线。
- 灰度时不改变已发布的子服范围；试点只能从实际有变更的子服中选择，并且至少留一台待推广。
- 需要增减受管子服时，单独执行普通发布。
- 灰度开始后再编辑草稿，不会改变已冻结的规则。

| 命令 | 行为 |
| --- | --- |
| `/eclnetwork config rollout preview <子服1,子服2>` | 预览规则差异、试点服和暂不下发的服 |
| `/eclnetwork config rollout start <子服1,子服2> <确认码>` | 冻结审核过的规则，只发给试点；其他服的规则和目标版本不变 |
| `/eclnetwork config rollout status` | 查看灰度阶段和试点的已应用、拒绝、未回报状态 |
| `/eclnetwork config rollout promote [确认码]` | 不带确认码先预览；所有试点确认应用同一阶段的配置后才能推广 |
| `/eclnetwork config rollout rollback [确认码]` | 不带确认码先预览；推广前只恢复试点服，推广后只恢复本次动过的服 |

一个完整的时间线示例：

1. 用普通 `publish` 建立基线，确认所有受管子服都已应用。
2. 改草稿，执行 `rollout preview survival-1,survival-2`，再执行 `rollout start survival-1,survival-2 <确认码>`。
3. 用 `rollout status` 或 `config status` 等待试点服报告已应用。
4. 试点没问题：先执行 `rollout promote` 预览，再执行 `rollout promote <确认码>` 推广给其余服。
5. 试点出问题：先执行 `rollout rollback` 预览，再执行 `rollout rollback <确认码>`。回滚不能恢复已经清掉的实体或物品。

试点拒绝或没有回报本阶段版本时不能推广，代理也不会自动扩大范围。代理重启会保留计划，但试点必须重新回报。完成或取消灰度阶段后，才可以执行普通发布；有更新的发布后，前一次灰度不能再用局部回滚。用 `config history <版本>` 查看某阶段的操作者、目标和变化字段。

## 断线、排除与交还本地管理

- 子服校验成功并保存快照后才报告已应用。校验、写入或启用失败会保留上一次有效规则。
- 代理断线、把子服移出名单，或在子服 `sync.yml` 里设置 `enabled: false`，**只会停止后续更新**，不会回到本地配置；有效快照在重启后也仍可用。
- 首次同步前，子服继续使用有效的本地配置。
- 状态回报在代理重启后逐步重新收集；发布及历史保存在代理数据目录中。不要手工清空发布状态来“回滚”。

如果要明确交还本地管理：

1. 先检查子服本地配置，确认规则正确。
2. 在子服 `sync.yml` 中同时写：

   ```yaml
   enabled: false
   use-local-on-start: true
   ```

3. 重启子服。只有本地配置通过校验并启用后，受管快照才会被移除。

受管快照同时绑定代理地址、子服 ID 和代理发布历史里的持久身份。即使在原地址重新搭建代理，新发布方也不能覆盖旧快照。迁移时请备份并保留代理的发布历史；如果确实要更换来源，先按上面的流程交还本地管理，再启用同步。

受管期间，子服可以重载本地语言和其他本地字段，但不会替换代理下发的规则。

## 跨机器与 HTTPS

默认只监听 `127.0.0.1`。跨机器连接时：

- 把监听地址限制在后端专用网络，防火墙只放行子服；
- 在代理端配置 TLS：

```yaml
tls:
  key-store: sync.p12
  password-env: ECLEAN_SYNC_TLS_PASSWORD
```

- `key-store` 是 PKCS#12 文件，路径相对于 `config-sync/` 目录；`password-env` 是保存 keystore 密码的环境变量名。
- 证书的主机名必须匹配子服使用的 HTTPS 域名，证书链要受子服 JVM 信任；不要关闭证书验证。
- 子服的 `endpoint` 改成 `https://你的域名:8798`。
- 可以用 `keytool` 生成 PKCS#12 证书，把 `CN` 和 `SAN` 写成子服访问的域名。

代理监听在非回环地址时必须配置 TLS；子服端 HTTP 也只允许回环地址，跨机器请使用 HTTPS。

## 排错

**子服不拉取配置**

检查：代理 `settings.yml` 的 `enabled` 是否为 `true`，`bind`/`port` 是否可达；`backends` 的键是否与 Velocity 已注册的子服名一致；代理和子服是否都能看到对应的环境变量；每条令牌是否不同；子服 `sync.yml` 的 `server-id`、`token-env`、`endpoint` 是否正确；`scope.yml` 的 `allowlist` 是否包含该子服；子服 `sync.yml` 的 `enabled` 是否为 `true`。

**`status` 显示拒绝或没有回报**

`status` 会显示拒绝的原因代码。没有回报不等于已应用；代理重启后状态回报会逐步重新收集。先根据原因代码修正，再重新预览、发布。

**`preview` 失败**

检查 YAML 语法、`default.yml` 是否明确写了四个 `enabled` 开关、是否有不允许同步的字段、`scope.yml` 的模式和子服名是否有效，以及令牌和 `endpoint` 是否符合要求。错误信息会指出具体问题。

**`publish` 提示确认码无效**

确认码短时有效，而且草稿在预览后发生变化就要重新预览。重新执行 `preview`，再用新确认码发布。

**代理断线后子服还保留旧规则**

这是预期行为：受管快照会继续生效。要回到本地配置，按“交还本地管理”设置 `enabled: false` 和 `use-local-on-start: true` 后重启。

**回滚后实体没有回来**

回滚只恢复规则，不会恢复已经清掉的实体或物品。

**升级后读不了旧状态**

升级前备份 `state.json`；旧版插件读不了新版写出的归档，不要用旧备份直接替换新版归档。

## 命令权限与语言

- 代理端配置命令是 `/eclnetwork ...`。代理控制台始终可用；游戏内执行需要代理端 `eclean.network.config` 权限。子服权限不会授予代理端权限。
- 代理管理命令支持简体中文和英语；玩家按客户端语言、控制台按代理 JVM 语言选择，未匹配时使用英语。子服原有的多语言支持不受影响。

## 下一步

- 本地配置字段与完整示例：[配置说明](Configuration-zh.md)
- 命令与菜单：[命令与菜单](Commands-zh.md)
- 权限节点：[权限](Permissions-zh.md)
