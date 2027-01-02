# 配置说明

[返回首页](index.md) · [命令与菜单](Commands-zh.md)

这篇讲三件事：配置文件在哪、每个字段是什么意思、改完怎么确认生效。命令的完整用法见[命令与菜单](Commands-zh.md)。

## 先看默认会发生什么

装好 EClean、不改任何配置时，normal 预设的实际效果：

| 模块 | 模板默认 | 实际效果 |
| --- | --- | --- |
| `drop` | `enabled: true`、`mode: keep-matching`、`matchers: []` | 清掉所有未被保护的掉落物 |
| `living` | `enabled: true`、`mode: remove-matching`、`matchers: []` | 不清任何生物 |
| `chunkDensity` | `enabled: true`、`entityLimits: {}` | 不删除实体 |
| `trashcan` | `enabled: true`、`clearIntervalSeconds: 600` | 回收被清理的掉落物，条目保留 600 秒；重启后内容丢失 |

> **注意：** `drop.mode: keep-matching` 加 `matchers: []` 不是“什么都不清”，而是“所有未被保护的掉落物都不保留”。默认 `protectEnchanted`、`protectLore`、`protectWrittenBook` 都是 `false`，所以附魔物品、带 lore 的物品和成书也会被清走（默认会先进入垃圾桶）。上线前请先执行 `/eclean clean --preview`。

## 配置文件在哪

下表中的路径都相对于服务器的 EClean 数据目录：

| 平台 | 数据目录 | 默认配置文件 |
| --- | --- | --- |
| Paper / Folia / Purpur | `plugins/EClean-Modern/` | `config/normal/config.yml` |
| Fabric / NeoForge | `config/eclean/` | `config/normal/config.yml` |
| Velocity 代理 | `plugins/eclean/config-sync/` | 见 [Velocity 集中配置](Velocity-zh.md) |

数据目录根部的 `config.yml` 只负责选择预设：

```yaml
profile: normal
```

- `normal`（默认）：单文件 `config/normal/config.yml`，适合大多数服务器。也可以在其中写可选的 `advanced` 节点。
- `dev`：按功能拆分到多个文件，适合需要看完整字段的服主。它不是开发/测试模式，不会放宽任何清理保护。

`dev` 的文件对应关系：

| 文件 | 内容 |
| --- | --- |
| `config/dev/config.yml` | `global` |
| `config/dev/cleanup.yml` | `cleanup` |
| `config/dev/drop.yml` | `drop` |
| `config/dev/living.yml` | `living` |
| `config/dev/chunk-density.yml` | `chunkDensity` |
| `config/dev/trashcan.yml` | `trashcan` |
| `config/dev/per-world.yml` | `perWorld` |
| `config/dev/advanced.yml` | `advanced` |

两套预设支持相同的完整字段，彼此不继承。切换预设会替换整套清理规则。

切换方式：

- 修改根目录 `config.yml` 的 `profile: normal|dev`，然后重启；或
- 执行 `/eclean config profile normal|dev`，立即切换并热重载。

常用检查命令：

| 命令 | 作用 |
| --- | --- |
| `/eclean config show` | 查看当前预设和配置文件路径 |
| `/eclean config validate` | 只读校验磁盘上的当前预设和语言文件，不迁移、不创建文件、不激活服务 |
| `/eclean config diff` | 对比运行中的配置和磁盘上的候选配置，显示变化及旧/新值，不重载 |
| `/eclean config effective [世界名]` | 查看运行中的规则；指定世界后列出该世界的开关、距离和周期覆盖及来源 |
| `/eclean reload` | 校验并应用配置和语言 |

首次从旧版升级时，EClean 会先验证旧配置，把已有的保护规则、禁用世界和功能开关迁移到 `normal`，并把原文件永久保留在 `config-backup-<时间戳>/`。缺失的旧功能配置不会自动启用清理；无法识别的字段需要先修正。

## 一份完整的 normal 配置示例

下面列出 normal 支持的全部字段，值都是默认值。你可以整段复制后按需删改；省略的字段会使用内置默认值。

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

## 字段速查

### global

| 字段 | 默认值 | 说明 |
| --- | --- | --- |
| `language` | `zh_cn` | 控制台、非玩家来源和没有可用翻译的玩家使用的语言；玩家默认跟随客户端语言 |
| `debug` | `false` | 是否输出调试消息；也可以用 `/eclean debug` 临时切换 |
| `debugCooldownMillis` | `1000` | 相同调试消息的合并时间窗口（毫秒），必须 ≥ 0 |
| `updateCheck` | `true` | 旧版更新检查开关，仍兼容；新配置建议使用 `advanced.update.enabled` |

### cleanup

| 字段 | 默认值 | 说明 |
| --- | --- | --- |
| `intervalSeconds` | `600` | 自动清理间隔（秒），必须 ≥ 1；启用 `cron` 时忽略 |
| `cron` | `null` | Quartz Cron，例如 `0 0 3 * * ?`；`null` 或空字符串表示使用间隔调度 |
| `cleanWhenNoPlayers` | `true` | 没有玩家在线时是否照常自动清理；设为 `false` 只限制自动清理，管理员仍可手动执行 |
| `broadcastWhenNoPlayers` | `true` | 没有玩家在线时是否照常广播清理公告 |
| `alertEnabled` | `false` | 是否开启按世界、按实体类型的数量提醒 |
| `alertEntityThreshold` | `500` | 数量达到该值时提醒，必须 ≥ 0；按“世界 + 实体类型”分别统计，达到即触发 |
| `alertCheckIntervalSeconds` | `600` | 数量提醒的检查间隔（秒），必须 ≥ 1 |

### drop

| 字段 | 默认值 | 说明 |
| --- | --- | --- |
| `enabled` | `true` | 是否启用掉落物清理；设为 `false` 后自动和手动掉落物清理都不会删除东西 |
| `disabledWorlds` | `[]` | 不参与掉落物清理的世界，整串匹配的正则 |
| `mode` | `keep-matching` | `remove-matching` 只清匹配项；`keep-matching` 保留匹配项、清其余 |
| `blacklistMode` | `false` | 旧版字段；显式 `mode` 优先，新配置不要再用 |
| `protectEnchanted` | `false` | 保护附魔物品 |
| `protectLore` | `false` | 保护带 lore 的物品 |
| `protectWrittenBook` | `false` | 保护已签名的成书，以及已有内容的书与笔；空白书与笔仍按其他规则处理 |
| `matchers` | `[]` | 匹配物品类型的正则列表，整串匹配 |
| `maxDistance` | `null` | 只清理距最近玩家超过该值（米）的掉落物；`null` 表示不限制 |
| `typeRules` | `{}` | 按物品类型精确覆盖；键是精确类型名，可写 `enabled` 和 `maxDistance` |

`typeRules` 示例：

```yaml
drop:
  maxDistance: 8
  typeRules:
    DIAMOND:
      enabled: false
    DIRT:
      maxDistance: 4
```

`DIAMOND` 不参与掉落物清理；`DIRT` 距最近玩家超过 4 格才清理；其他类型使用全局的 `maxDistance: 8`。`typeRules` 的 `maxDistance` 优先于全局距离和 `perWorld` 距离。

### living

| 字段 | 默认值 | 说明 |
| --- | --- | --- |
| `enabled` | `true` | 是否启用生物清理 |
| `disabledWorlds` | `[]` | 不参与生物清理的世界，整串匹配的正则 |
| `mode` | `remove-matching` | 同 `drop.mode` |
| `blacklistMode` | `true` | 旧版字段；显式 `mode` 优先 |
| `settings.cleanNamed` | `false` | 是否清理有自定义名称的生物 |
| `settings.cleanLeashed` | `false` | 是否清理被拴绳的生物 |
| `settings.cleanMounted` | `false` | 是否清理骑乘中或被骑乘的生物 |
| `protectTamed` | `true` | 保护已驯服生物 |
| `protectAllay` | `true` | 保护悦灵 |
| `matchers` | `[]` | 匹配实体类型的正则列表，整串匹配 |
| `maxDistance` | `null` | 只清理距最近玩家超过该值的生物；`null` 表示不限制 |
| `typeRules` | `{}` | 按实体类型精确覆盖；键是精确类型名，可写 `enabled` 和 `maxDistance` |

### chunkDensity

| 字段 | 默认值 | 说明 |
| --- | --- | --- |
| `enabled` | `true` | 是否启用密集区块清理 |
| `disabledWorlds` | `[]` | 不参与密集清理的世界，整串匹配的正则 |
| `protectTamed` | `true` | 保护已驯服生物；这是密度模块自己的设置，和 `living` 不互相覆盖 |
| `protectAllay` | `true` | 保护悦灵 |
| `settings.cleanNamed` | `false` | 是否允许密度规则清理有自定义名称的生物 |
| `settings.cleanLeashed` | `false` | 是否允许清理被拴绳的生物 |
| `settings.cleanMounted` | `false` | 是否允许清理骑乘中或被骑乘的生物 |
| `alertThreshold` | `50` | 区块内单一实体类型数量严格超过该值时告警；计数包含受保护实体 |
| `entityLimits` | `{}` | 按区块、按实体类型设置上限；键是正则，值为非负整数；为空时不删除实体 |

`chunkDensity` 只统计和清理生物（不含玩家和掉落物）。保护设置先过滤，再应用 `entityLimits`：匹配同一个正则的多类实体共享该上限；重叠规则按配置顺序依次执行，前面的规则已经删掉的对象不会再计入后面的规则。`alertThreshold` 的计数发生在保护过滤之前，所以受保护实体也计入告警数量。

### trashcan

| 字段 | 默认值 | 说明 |
| --- | --- | --- |
| `enabled` | `true` | 是否启用共享垃圾桶；关闭后掉落物清理直接删除，不回收 |
| `collectFromDropCleanup` | `true` | 掉落物清理时是否回收入垃圾桶；需要 `trashcan.enabled` 也为 `true` |
| `clearIntervalSeconds` | `600` | 每个聚合条目的存活秒数，必须 ≥ 1；`null` 表示本次进程内不按时间过期 |
| `stacking.enabled` | `true` | 相同物品是否自动合并为一个条目 |
| `stacking.sortByCount` | `true` | 是否按数量降序排列条目 |
| `stacking.showRemainingTimeInLore` | `true` | 是否在条目说明中显示剩余存活时间 |
| `despawnRecovery.enabled` | `false` | 是否回收自然消失的掉落物；需要 `trashcan.enabled` |
| `despawnRecovery.disabledWorlds` | `[]` | 不参与自然消失回收的世界，整串匹配的正则 |
| `despawnRecovery.matchers` | `[]` | 要回收的物品类型正则，整串匹配；为空时不回收任何物品 |

垃圾桶是内存存储：内容、到期时间、历史和累计删除计数都不会跨服务器重启保留。合入新物品不会延长已有条目的到期时间。

### perWorld

| 字段 | 默认值 | 说明 |
| --- | --- | --- |
| `worlds.<世界>.enabled` | 未设置 | 设为 `false` 时，该世界的掉落物、生物和密集清理都不参与自动和手动清理，也不参与自动计划 |
| `worlds.<世界>.intervalSeconds` | 未设置 | 覆盖该世界的自动清理间隔（秒），必须 ≥ 1；不能和 `cleanup.cron` 同时使用 |
| `worlds.<世界>.dropMaxDistance` | 未设置 | 覆盖该世界的 `drop.maxDistance` |
| `worlds.<世界>.livingMaxDistance` | 未设置 | 覆盖该世界的 `living.maxDistance` |

`perWorld.worlds` 的键是精确世界名，不是正则。Paper / Folia / Purpur 用世界文件夹名，例如 `world`、`world_nether`；Fabric / NeoForge 用维度 ID，例如 `minecraft:overworld`、`minecraft:the_nether`。包含冒号的键在 YAML 中要加引号。

### advanced

| 字段 | 默认值 | 说明 |
| --- | --- | --- |
| `menu.primaryColor` | `<gold>` | 菜单标题颜色；必须是单个 MiniMessage 颜色标签 |
| `menu.secondaryColor` | `<gray>` | 说明文字颜色 |
| `menu.accentColor` | `<yellow>` | 操作提示颜色 |
| `scheduler.cleanupTickIntervalTicks` | `20` | 清理计时器检查间隔（tick），1–1200；不改变 `intervalSeconds` 的实际秒数 |
| `scheduler.trashcanTickIntervalTicks` | `20` | 垃圾桶过期检查间隔（tick），1–1200；不改变条目的实际到期时间 |
| `scheduler.chunkScanBatchSize` | `100` | 每次扫描每批最多提交的区块数量，1–1000 |
| `scheduler.chunkScanIntervalTicks` | `10` | 上一批完成后到下一批提交的等待 tick，1–1200 |
| `papi.enabled` | `true` | 是否注册 PlaceholderAPI 扩展；仅 Paper / Folia / Purpur，且需要安装 PAPI |
| `bStats.enabled` | `true` | 是否启用 bStats 统计上报 |
| `update.enabled` | `true` | 是否检查更新；旧 `global.updateCheck: false` 也会关闭 |

## 模式与匹配规则

### 两种清理模式

| `mode` | `matchers` 为空 | `matchers` 非空 |
| --- | --- | --- |
| `remove-matching` | 不清任何对象 | 只清匹配的对象 |
| `keep-matching` | 清所有未被保护的对象 | 保留匹配的对象，清其余未受保护对象 |

这里的“保护”包括该模块自己的保护设置：`protectEnchanted`、`protectLore`、`protectWrittenBook`、`protectTamed`、`protectAllay`、`settings.*`，以及 `typeRules` 中 `enabled: false` 的类型。

### 正则怎么写

`matchers`、`disabledWorlds`、`entityLimits` 的键都是 Java 正则，并且是**整串匹配**，不是“包含”。常用写法：

| 写法 | 实际匹配到 |
| --- | --- |
| `DIAMOND` | 只有 `DIAMOND`，不匹配 `DIAMOND_BLOCK`、`DIAMOND_ORE` |
| `DIAMOND.*` | `DIAMOND`、`DIAMOND_BLOCK`、`DIAMOND_ORE` 等 |
| `ZOMBIE` | 只有 `ZOMBIE`，不匹配 `ZOMBIE_VILLAGER` |
| `ZOMBIE.*` | `ZOMBIE`、`ZOMBIE_VILLAGER` 等 |
| `.*` | 全部 |
| `EXAMPLE:.*` | 命名空间为 `EXAMPLE` 的全部模组类型 |
| `world.*` | `world`、`world_nether`、`world_the_end` 等世界名 |

- 原版类型名不带命名空间，例如 `DIAMOND`、`ZOMBIE`。
- 模组类型是大写的 `命名空间:路径`，例如 `EXAMPLE:CUSTOM_MOB`。
- `typeRules` 和 `perWorld.worlds` 的键是精确字符串，不是正则。
- YAML 中建议给正则键加引号，尤其是包含 `*`、`?`、`[` 等字符时，例如 `"ZOMBIE.*": 30`。

### 距离限制

`drop.maxDistance` 和 `living.maxDistance` 表示：只有距最近玩家**超过**该值的对象才会被清理。`null` 表示不限制。没有玩家在线时按“超过”处理，因此会被清理。`typeRules` 里的 `maxDistance` 优先于全局值和 `perWorld` 覆盖值。

## 常见场景

### 只清石头和泥土的掉落物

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

`STONE` 不会匹配 `STONE_SLAB`；要连变种一起清就写 `STONE.*`。

### 只清僵尸（含僵尸村民等）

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

如果只想清普通僵尸，写 `ZOMBIE`。

### 某个世界完全不清理

```yaml
perWorld:
  worlds:
    world_nether:
      enabled: false
```

Fabric / NeoForge：

```yaml
perWorld:
  worlds:
    "minecraft:the_nether":
      enabled: false
```

也可以在每个模块的 `disabledWorlds` 里单独排除，例如 `drop.disabledWorlds: ["world_nether"]`；但 `perWorld.worlds.<世界>.enabled: false` 会同时关掉该世界的掉落物、生物和密集清理。

### 改自动清理间隔

```yaml
cleanup:
  intervalSeconds: 1800
  cron: null
```

如果原来写了 `cron`，要先改成 `null`。如果 `perWorld` 里给某个世界写了 `intervalSeconds`，不能同时启用 `cleanup.cron`。

### 每天凌晨 3 点清理

```yaml
cleanup:
  cron: "0 0 3 * * ?"
  intervalSeconds: 600
```

启用 `cron` 后，`intervalSeconds` 不再决定自动清理时间。`cron` 使用 Quartz 格式，不是 Linux crontab 的五段格式。`perWorld` 中不能再写 `intervalSeconds`，否则校验会失败。

### 保护命名、驯服、拴绳、骑乘生物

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

`living` 和 `chunkDensity` 各有一套保护设置，互不继承。只改其中一个模块，不会影响另一个。

### 只清距离玩家较远的掉落物

```yaml
drop:
  maxDistance: 8
```

距最近玩家不超过 8 格的掉落物不会被清理，超过 8 格才清理。没有玩家在线时，所有掉落物都按“超过”处理。

### 关闭更新检查和 bStats

```yaml
advanced:
  update:
    enabled: false
  bStats:
    enabled: false
```

旧配置里的 `global.updateCheck: false` 仍会关闭更新检查；新配置推荐使用 `advanced.update.enabled`。

### 掉落物清理不回收，直接删除

```yaml
trashcan:
  enabled: false
```

或者保留垃圾桶，但关闭掉落物回收：

```yaml
trashcan:
  enabled: true
  collectFromDropCleanup: false
```

两者关闭任意一个，掉落物清理都会直接删除，不再进入垃圾桶。

### 垃圾桶不按时间过期

```yaml
trashcan:
  clearIntervalSeconds: null
```

只在当前服务器进程内不过期；重启后仍然全部丢失。

### 回收自然消失的掉落物

```yaml
trashcan:
  enabled: true
  despawnRecovery:
    enabled: true
    disabledWorlds: []
    matchers: ["DIAMOND", "DIAMOND.*"]
```

只回收匹配的物品类型；`matchers` 为空时不会回收任何物品。只处理自然消失，不处理玩家捡起或被清理掉的掉落物。

### 开启实体数量提醒

```yaml
cleanup:
  alertEnabled: true
  alertEntityThreshold: 500
  alertCheckIntervalSeconds: 600
```

按世界、按实体类型统计，数量达到阈值时提醒有 `eclean.alerts` 权限的在线玩家。它和 `chunkDensity.alertThreshold` 不是一回事：后者按区块内单一实体类型计数，只在密度清理结果中提示。

### 暂时关闭所有清理

```yaml
drop:
  enabled: false
living:
  enabled: false
chunkDensity:
  enabled: false
```

关闭模块也会让手动 `/eclean clean ...` 不再删除对应模块的对象。当前没有单独的“只关闭自动清理”开关；需要保留手动清理时，请不要关闭模块，并注意自动清理仍会按间隔或 Cron 运行。

## 改完怎么验证，改坏了怎么办

推荐顺序：

1. `/eclean config validate`：只检查磁盘上的当前预设和语言文件，不应用修改。
2. `/eclean config diff`：查看哪些字段和运行中的配置不同，不重载。
3. `/eclean reload`：校验并应用配置和语言；失败时继续使用上一次有效配置。
4. `/eclean config effective [世界名]`：确认运行中的规则、世界覆盖和来源。
5. `/eclean clean --preview`：预览实际会被清理的对象，不删除、不写历史、不改倒计时。

如果首次启动加载失败，自动和手动清理及回收会暂停，修正文件后执行 `/eclean reload` 即可恢复。误删已有配置文件也会报错，不会重新生成可能扩大删除范围的默认规则。

修改大范围规则前，建议先复制一份数据目录或至少复制 `config/` 目录。旧版升级产生的 `config-backup-<时间戳>/` 会永久保留，不要把它当作运行配置继续编辑。

## 语言与界面

- 子服按每位玩家的 Minecraft 客户端语言显示命令回复、菜单、清理公告和告警，不需要客户端模组。切换语言后，已打开的菜单可关闭再打开。
- 控制台、非玩家命令来源和没有可用翻译的玩家使用 `global.language`，默认 `zh_cn`。
- 内置语言：`zh_cn`、`zh_tw`、`en_us`、`ja_jp`、`ko_kr`、`de_de`、`fr_fr`、`es_es`、`pt_br`、`ru_ru`。同语言的其他地区会使用对应翻译，例如 `zh_hk` 使用繁中、`es_mx` 使用西语、`en_gb` 使用英语。
- 可以在数据目录的 `lang/<语言代码>.yml` 中覆盖部分文案或添加新语言，例如 `lang/fr_ca.yml`。保留 `{world}` 等占位符和 MiniMessage 标签，保存后执行 `/eclean reload`。缺失或不兼容的条目会回退到内置或服务器语言；格式错误的附加语言文件会记录警告并跳过，现有翻译文件不会被覆盖。
- 实体和物品名称使用 Minecraft 翻译，游戏 ID 和配置键不翻译。垃圾桶搜索支持客户端语言的原版名称、英文名称和物品 ID；客户端资源包或模组的自定义译名不在原版搜索索引内。
- 菜单颜色由 `advanced.menu` 的三个颜色标签控制，不会修改物品本身的元数据。

## 调度、扫描与其他行为

- 清理和统计按区块分批扫描，默认每批最多 100 个区块，上一批完成后等待 10 tick 再提交下一批。清理会跳过已卸载区块并在结果中计数；统计遇到区块卸载或任务失败会报告采集失败，保留已有完整缓存。
- Fabric 和 NeoForge 启用清理模块且设置 `cleanup.cleanWhenNoPlayers: true` 时，会让空服继续运行以执行定时清理；否则遵循 `pause-when-empty-seconds` 暂停设置。未完成的手动清理会先执行完毕。
- 更新检查在启动或启用后约 20 秒首次执行，之后每 6 小时检查一次。版本按 SemVer 比较，允许 `v` 前缀；正式版只提示更高的正式版本，预发布安装可提示更高的预发布版本。检查失败会节流提示，不会自动下载或安装更新。

## 下一步

- 命令、参数和菜单操作：[命令与菜单](Commands-zh.md)
- 权限节点和授权示例：[权限](Permissions-zh.md)
- 在 TAB、计分板中显示统计：[PlaceholderAPI 占位符](Placeholders-zh.md)
- 多子服统一规则：[Velocity 集中配置](Velocity-zh.md)
