# 命令与菜单

[返回首页](index.md) · [配置说明](Configuration-zh.md)

子服主命令是 `/eclean`，别名 `/ecl`。如果 `/ecl` 和其他插件冲突，请使用 `/eclean`。所有命令默认需要 OP 权限；完整的权限节点见[权限](Permissions-zh.md)。

## 先看这三条

| 命令 | 什么时候用 | 说明 |
| --- | --- | --- |
| `/eclean clean --preview` | 改完规则、上线前 | 只统计会被清理的对象，不删除实体、不写历史、不改倒计时 |
| `/eclean clean` | 确认规则后立刻执行 | 不显示清理前提示，直接清理；仍然受模块开关和世界限制 |
| `/eclean reload` | 改完配置后 | 校验并应用配置和语言；失败时保留上一次有效配置，计划清理会重新计时 |

## 改完配置先检查

| 命令 | 作用 |
| --- | --- |
| `/eclean config show` | 查看当前预设和配置文件路径 |
| `/eclean config validate` | 只检查磁盘上的当前预设和语言文件，不应用修改 |
| `/eclean config diff` | 查看配置文件和当前生效配置的差异，不重载 |
| `/eclean config effective [世界名]` | 查看当前生效的规则、世界覆盖和来源 |
| `/eclean config profile <normal\|dev>` | 切换预设并立即重新加载 |
| `/eclean reload` | 重新加载配置和语言文件 |

`/eclean config` 不带子命令时等同于 `show`。`validate` 不会迁移、创建文件或激活服务；`diff` 只显示差异，不会让修改生效。切换预设会替换整套清理规则，两套预设互不继承。

## 查看服务器现在怎么样

| 命令 | 作用 |
| --- | --- |
| `/eclean stats` | 查看当前所在世界的实体和区块统计（仅玩家） |
| `/eclean stats <世界名>` | 查看指定世界的统计（控制台也可用） |
| `/eclean stats gui [世界名]` | 打开统计菜单（仅玩家） |
| `/eclean status all` | 查看全服所有世界的状态 |
| `/eclean status <世界名>` | 查看单个世界的状态 |
| `/eclean top entity [数量] [世界名]` | 查看实体数量最多的类型 |
| `/eclean top chunk [数量] [世界名]` | 查看实体数量最多的区块 |
| `/eclean entity <实体类型> [世界名] [最小数量]` | 查看该类型在各区块的分布，只显示数量严格大于最小数量的区块；最小数量默认为 0 |
| `/eclean entity <实体类型> <世界名> <区块X> <区块Z>` | 查看指定区块内该类型的实体坐标 |
| `/eclean players` | 查看在线玩家及坐标 |
| `/eclean show` | 打开密集实体统计菜单（仅玩家） |
| `/eclean history [数量]` | 查看最近的清理记录，默认 10 条，最多 100 条 |
| `/eclean debug` | 切换调试消息 |
| `/eclean tp <世界名> <x> <y> <z>` | 传送到指定坐标（仅玩家） |

几个例子：

```text
/eclean stats world_nether
/eclean top entity 10 world
/eclean entity ZOMBIE world 20
/eclean entity ZOMBIE world 0 0
/eclean history 20
```

- `top` 的参数位置固定为“类型 → 数量 → 世界”。指定世界时必须先写数量；数量范围 1–100，默认 10。未知世界会明确报错。
- `entity` 的原版类型写 `ZOMBIE` 这种名称；模组类型写大写的 `命名空间:路径`，例如 `EXAMPLE:CUSTOM_MOB`。实体类型和世界名都可以用 Tab 补全。
- `stats gui <世界名>` 查看其他世界时，除了 `eclean.command.stats.gui`，还需要 `eclean.command.stats.world`。

## 预览与执行清理

| 命令 | 清理范围 |
| --- | --- |
| `/eclean clean` 或 `/eclean clean all` | 所有世界，全部清理模块（掉落物、生物、密集实体）；**不会**清空垃圾桶 |
| `/eclean clean all <世界名> [--preview]` | 指定世界的全部清理模块 |
| `/eclean clean drop [世界名] [--preview]` | 只清掉落物 |
| `/eclean clean entity [世界名] [--preview]` | 只清生物 |
| `/eclean clean chunk [世界名] [--preview]` | 只清密集实体 |
| `/eclean clean trash [--preview]` | 清空共享垃圾桶；加 `--preview` 只显示待清除的物品数量 |

- `--preview` 可以放在 `clean` 之后的任意位置，不区分大小写；任何 `--preview` 都需要 `eclean.command.clean.preview`，同时还需要对应清理目标的权限。
- 子命令支持首字母缩写：`all`=`a`、`entity`=`e`、`drop`=`d`、`chunk`=`c`、`trash`=`t`。例如 `/eclean clean d --preview`。
- 指定世界时，必须写成 `clean all <世界>`、`clean drop <世界>` 这种形式；不能省略 `all`/`drop`/`entity`/`chunk`。
- 自动清理和所有 `/eclean clean ...`（包括指定世界和 `--preview`）都遵守对应模块的 `enabled`、`disabledWorlds` 和 `perWorld.worlds.<世界>.enabled`。指定世界不会绕过这些限制；模块关闭时，手动清理也不会删除对应对象。
- `--preview` 统计实际规则选中的对象，不更新上次清理计数、历史或倒计时，也不广播清理完成消息和密集区告警。
- `cleanup.cleanWhenNoPlayers: false` 只限制无人在线时的自动清理；管理员仍可通过命令手动执行清理。
- `/eclean clean` 和 `/eclean clean entity|drop|chunk` 都会立刻执行，不等待清理前提示或倒计时。

## 垃圾桶

| 命令 | 作用 |
| --- | --- |
| `/eclean trash` 或 `/eclean trash open` | 打开共享垃圾桶（仅玩家；需要垃圾桶已启用） |
| `/eclean trash stats` | 查看每个聚合条目的类型、数量和剩余时间 |
| `/eclean clean trash [--preview]` | 清空共享垃圾桶；预览只显示待清除数量 |

掉落物清理只有在 `trashcan.enabled` 和 `trashcan.collectFromDropCleanup` 都开启时，才会把物品回收到垃圾桶；关闭任意一项表示直接删除。回收会保留完整数量和物品元数据；回收失败时保留原实体。垃圾桶是内存存储，重启后内容不会保留。

垃圾桶菜单的操作：

- 前五行是物品，第六行是翻页、分类、排序和搜索控件。
- 顶部拖拽、数字键换物和双击归集不会转移展示物品。
- 在下方自己的背包里：左键存入一个、右键存入一半、Shift+左键存入整组。
- 点指南针打开私有搜索框，输入游戏语言中的原版物品名（例如 `钻石`）、英文名或 ID（例如 `minecraft:diamond`）。搜索范围是当前垃圾桶中的物品类型。
- 有多个匹配项时可以点击选择；没有匹配时会推荐相近拼写，不会自动应用纠错。按 Esc 或点“返回垃圾桶”退出，原筛选不变。已筛选时左键点指南针清除，右键重新编辑。
- Paper 1.21.5–1.21.6 没有 Paper Dialog API，改用私有铁砧输入和箱子候选菜单；在铁砧中点击输出槽提交。
- 搜索不会读取或发送聊天，也不需要资源包。

“无定时过期”只适用于当前服务进程，不保证重启恢复；新物品合入旧条目不会延长该条目的到期时间。

## 菜单与回收

### 密集实体菜单

`/eclean show` 打开密集实体统计菜单。右键先预览，显示区块、实体类型、预计清理和保留数量；30 秒内确认后才执行。

- 它与自动密度清理共用规则和世界开关，保护对象及限额内对象会保留。
- 确认前配置发生变化，需要重新预览；后来出现的实体不会被加入本次删除范围。
- 菜单里的传送和删除操作分别检查 `eclean.command.show.teleport` 和 `eclean.command.show.clean`。

### 统计菜单与聊天点击

- 统计菜单支持翻页。
- `/eclean stats` 里的实体类型可点击，查看该类型在各个区块的分布。
- `/eclean entity` 里的区块行可点击，查看该区块内该类型的所有实体。
- 实体坐标可点击，点击后直接传送，受对应权限检查。
- 跨世界统计菜单同时需要 `eclean.command.stats.gui` 与 `eclean.command.stats.world`；菜单中的实体分布、区块详情和传送操作各自检查对应权限。
- 普通传送及菜单传送会等待平台实际结果，失败不会提示成功。临时传送开关在当前菜单会话中持续生效，关闭并重新打开菜单后恢复默认关闭。
- Folia 不支持插件热卸载；关闭服务器后再替换插件。临时传送在传送成功后开始倒计时，退出后会在本次服务进程中的下次登录尝试返回；返回位置不跨服务器重启保存。

## 清理历史

`/eclean history [数量]` 查看最近记录，默认 10 条，数量范围 1–100。

历史按“实际执行的世界与模块”记录，包含来源、操作者、范围、配置版本、耗时、实际删除数、失败删除数、跳过区块数和执行中断标记。自动、命令和菜单入口共用记录；合并的并发请求只记一次实际执行；预览不记历史。

所有实体清理数量都按实体计数（一组掉落物算一个实体），垃圾桶数量按物品件数计数。历史最多保留 100 条，历史记录和累计计数在重启后重置。

## 常见问题

**提示“你没有权限使用该命令”**

先检查对应权限节点；默认只有 OP 有权限。`--preview` 除了目标清理权限，还需要 `eclean.command.clean.preview`。`eclean.admin` 会授予全部能力。详见[权限](Permissions-zh.md)。

**提示“不存在名为 xxx 的世界”**

Paper / Folia / Purpur 用世界文件夹名；Fabric / NeoForge 用维度 ID，例如 `minecraft:overworld`。世界名区分大小写，建议用 Tab 补全。`top` 指定世界时还要先写数量，例如 `/eclean top entity 10 world`。

**`--preview` 数量是 0**

可能是模块没启用、世界被 `disabledWorlds` 或 `perWorld.worlds.<世界>.enabled: false` 排除、`remove-matching` 的 `matchers` 为空，或当前没有符合条件的已加载实体。先用 `/eclean config effective <世界>` 确认生效规则。

**执行了 `clean` 但没删东西**

先确认模块 `enabled`、世界开关和 `perWorld` 没有把该世界排除；再确认改完配置后执行过 `/eclean reload`。用 `/eclean clean --preview` 看规则实际选中了多少对象。

**`/ecl` 用不了**

可能和其他插件冲突，改用 `/eclean`。

**重载后倒计时变了**

`/eclean reload` 会重新开始计划清理的计时，这是预期行为。

**垃圾桶或历史在重启后没了**

垃圾桶和历史都是内存存储，不跨服务器重启保留；这是当前行为，不是配置错误。

**控制台执行不了某些命令**

`/eclean stats`（不带世界名）、`/eclean stats gui`、`/eclean trash open`、`/eclean show`、`/eclean tp` 只能由玩家执行。控制台可以用 `/eclean stats <世界名>` 等其他带世界参数的命令。

## 下一步

- 字段、默认值和完整示例：[配置说明](Configuration-zh.md)
- 权限节点和角色模板：[权限](Permissions-zh.md)
- 占位符列表：[PlaceholderAPI 占位符](Placeholders-zh.md)
- 代理集中配置：[Velocity 集中配置](Velocity-zh.md)
