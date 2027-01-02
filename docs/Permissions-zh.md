# 权限

[返回首页](index.md) · [命令与菜单](Commands-zh.md)

EClean 为每个命令和操作注册了独立权限，默认全部为 OP。`eclean.admin` 是兼容旧版的综合管理权限，会授予全部能力；`eclean.trash` 等价于打开垃圾桶。

## 先看两个容易踩的点

**1. 不能只给“预览”而不给“执行”**

`--preview` 需要两个权限：对应清理目标的权限，加上 `eclean.command.clean.preview`。但同一个目标权限也允许直接执行真实清理。例如同时给了 `eclean.command.clean.all` 和 `eclean.command.clean.preview`，对方既能预览，也能直接运行 `/eclean clean`。

如果你不想让某人执行清理，就不要给清理目标权限；这样他也不能使用 `--preview`。

**2. 父权限不一定包含所有子权限**

| 父权限 | 会授予 | 不会授予 |
| --- | --- | --- |
| `eclean.command.clean` | `clean.all`、`clean.entity`、`clean.drop`、`clean.chunk` | `clean.preview`、`clean.trash` |
| `eclean.command.stats` | `stats.self`、`stats.world`、`stats.gui` | — |
| `eclean.command.status` | `status.world`、`status.all` | — |
| `eclean.command.entity` | `entity.self`、`entity.world`、`entity.chunk` | — |
| `eclean.command.top` | `top.entity`、`top.chunk` | — |
| `eclean.command.trash` | `trash.open`、`trash.stats` | — |
| `eclean.command.show` | 打开密集实体菜单 | `show.teleport`、`show.clean` |

`stats gui <世界名>` 查看其他世界时，同时需要 `stats.gui` 和 `stats.world`。

## 给非 OP 授权（LuckPerms 示例）

下面的命令以 LuckPerms 为例；其他权限插件使用同样的权限节点，只是命令写法不同。请把组名换成你自己的组名。

### 只读巡检组

能看统计、状态、排行、实体分布、清理历史和密集实体菜单，但不执行清理、不传送、不删除：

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

`show` 只允许打开密集实体菜单；菜单里的传送和删除还分别需要 `show.teleport` 和 `show.clean`，这里没有授予。

### 值班版主组

能预览并执行清理，能看历史和统计：

```text
/lp group moderator permission set eclean.command.clean.all true
/lp group moderator permission set eclean.command.clean.preview true
/lp group moderator permission set eclean.command.history true
/lp group moderator permission set eclean.command.stats.self true
/lp group moderator permission set eclean.command.stats.world true
/lp group moderator permission set eclean.command.stats.gui true
```

注意：这个组可以真正执行 `/eclean clean`，不只是预览。如果只想开放某一种清理，把 `clean.all` 换成对应的 `clean.drop`、`clean.entity` 或 `clean.chunk`。

### 垃圾桶助手组

```text
/lp group helper permission set eclean.command.trash.open true
/lp group helper permission set eclean.command.trash.stats true
/lp group helper permission set eclean.alerts true
```

如果要允许清空垃圾桶，再单独授予 `eclean.command.clean.trash`。

### 管理员组

```text
/lp group admin permission set eclean.admin true
```

或者直接使用 OP。`eclean.admin` 会授予全部 EClean 能力。

授权后，可以让玩家输入 `/eclean`，补全列表只会显示其有权限使用的命令；也可以用权限插件的检查命令确认节点是否生效。

## 权限节点总表

### 清理

| 权限节点 | 允许的操作 |
| --- | --- |
| `eclean.command.clean` | 父权限：授予 `all`、`entity`、`drop`、`chunk` 执行权限；不含 `preview` 和 `clean.trash` |
| `eclean.command.clean.all` | 执行完整清理，包括 `/eclean clean` 和 `/eclean clean all ...` |
| `eclean.command.clean.entity` | 执行生物清理 |
| `eclean.command.clean.drop` | 执行掉落物清理 |
| `eclean.command.clean.chunk` | 执行密集实体清理 |
| `eclean.command.clean.preview` | 使用 `--preview`；还需要对应清理目标的权限 |
| `eclean.command.clean.trash` | 清空共享垃圾桶 |

### 配置与维护

| 权限节点 | 允许的操作 |
| --- | --- |
| `eclean.command.config` | 查看、校验、比较配置，切换预设 |
| `eclean.command.reload` | 重载配置和语言 |
| `eclean.command.debug` | 切换调试消息 |

### 统计与查询

| 权限节点 | 允许的操作 |
| --- | --- |
| `eclean.command.stats` | 父权限：授予 `stats.self`、`stats.world`、`stats.gui` |
| `eclean.command.stats.self` | 查看当前世界统计 |
| `eclean.command.stats.world` | 查看指定世界统计；`stats gui <世界>` 查看其他世界时也需要 |
| `eclean.command.stats.gui` | 打开统计菜单 |
| `eclean.command.status.world` | 查看指定世界状态 |
| `eclean.command.status.all` | 查看全服状态 |
| `eclean.command.entity.self` | 查询当前世界实体分布 |
| `eclean.command.entity.world` | 查询指定世界实体分布 |
| `eclean.command.entity.chunk` | 查询指定区块实体详情 |
| `eclean.command.players` | 查看在线玩家坐标 |
| `eclean.command.top.entity` | 查看实体类型排名 |
| `eclean.command.top.chunk` | 查看区块排名 |
| `eclean.command.history` | 查看清理历史 |

### 菜单、传送与垃圾桶

| 权限节点 | 允许的操作 |
| --- | --- |
| `eclean.command.show` | 打开密集实体统计菜单 |
| `eclean.command.show.teleport` | 在密集实体菜单中传送 |
| `eclean.command.show.clean` | 在密集实体菜单中删除实体 |
| `eclean.command.teleport` | 使用 `/eclean tp` 传送 |
| `eclean.command.trash` | 父权限：授予 `trash.open`、`trash.stats` |
| `eclean.command.trash.open` | 打开共享垃圾桶；旧别名 `eclean.trash` |
| `eclean.command.trash.stats` | 查看垃圾桶统计 |
| `eclean.trash` | 旧版兼容权限，等价于 `eclean.command.trash.open` |
| `eclean.alerts` | 接收插件自动提醒（实体数量提醒和密集区告警） |

### 其他

| 权限节点 | 允许的操作 |
| --- | --- |
| `eclean.admin` | 兼容旧版的综合管理权限，授予全部能力 |
| `eclean.network.config` | 使用 Velocity 代理端配置命令；代理控制台始终可用 |

旧版别名仍然兼容，例如 `eclean.clean.*`、`eclean.stats`、`eclean.history` 等；新配置建议只使用上表中的规范节点。

## 平台差异

- **Paper / Folia**：使用标准 Bukkit 权限。权限插件显式撤销某项能力（包括其父权限或兼容别名）时，拒绝优先于其他别名、父权限或 `eclean.admin` 的授权；未授权非 OP 玩家的默认拒绝不会阻止单独授予叶子权限。
- **Fabric**：默认要求 OP 等级 2；原生权限标识把第一个点转换成冒号，例如 `eclean:command.clean.all`、`eclean:admin`，兼容别名也按同样规则转换。
- **NeoForge**：把点分权限节点注册到原生 PermissionAPI。默认处理器支持 OP 等级 2，以及父节点、兼容别名和 `eclean.admin` 的授权。自定义权限处理器对当前能力返回的布尔值是最终结果，EClean 不会通过自身回退绕过 `false`。26.3 / 26.4 在 `config/neoforge-synced.toml` 设置 `permissionHandler`；26.1.2 / 26.2 在 `<世界目录>/serverconfig/neoforge-server.toml` 设置。
- **Velocity**：`eclean.network.config` 允许使用代理端配置命令；子服权限不会授予代理端权限。

## 权限不生效怎么查

1. 确认权限节点的平台写法：Paper / NeoForge 用点分节点，Fabric 用冒号形式，Velocity 用代理端权限。
2. 确认没有显式撤销（Paper / Fabric 上拒绝优先于其他授权）。
3. 检查是不是漏了附加权限：`--preview` 需要 `clean.preview`；跨世界统计菜单需要 `stats.gui` + `stats.world`；菜单传送/删除需要 `show.teleport` / `show.clean`。
4. 如果给了父权限，确认它确实包含目标子权限，例如 `eclean.command.clean` 不包含 `clean.preview`。
5. 权限插件修改后，确认已保存并让玩家重新检查；用 `/eclean` 的补全列表或权限插件的检查命令确认结果。
6. NeoForge 使用自定义权限处理器时，确认它对该能力返回了 `true`，而不是只返回了父节点结果。

## 下一步

- 命令与参数：[命令与菜单](Commands-zh.md)
- 配置字段与示例：[配置说明](Configuration-zh.md)
- 占位符：[PlaceholderAPI 占位符](Placeholders-zh.md)
