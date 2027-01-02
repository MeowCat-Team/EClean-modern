# PlaceholderAPI 占位符

[返回首页](index.md) · [配置说明](Configuration-zh.md)

Paper、Folia、Purpur 安装 PlaceholderAPI 并启用 `advanced.papi.enabled` 后可以使用以下占位符。`advanced.papi.enabled` 默认是 `true`，一般安装 PlaceholderAPI 后即可使用。EClean 不在 Velocity、Fabric 或 NeoForge 上注册这些占位符。

## 怎么用

把占位符写进任何支持 PlaceholderAPI 的文本里，例如 TAB 的 header/footer、计分板插件的行文本或全息文本。下面只是文本示例，具体配置格式由对应插件决定：

```text
&6下一次清理：&f%eclean_before_next_formatted%
&7全服实体：&f%eclean_total_entities%
&7全服已加载区块：&f%eclean_total_chunks%
&7垃圾桶物品：&f%eclean_trashcan_total%
&7最近一次掉落物清理：&f%eclean_last_drop%
```

可以用 PlaceholderAPI 自带的解析命令测试，例如：

```text
/papi parse me %eclean_total_entities%
```

## 占位符列表

| 占位符 | 含义 | 说明 |
| --- | --- | --- |
| `%eclean_before_next%` / `%eclean_next_clean%` | 距离下一次计划清理的秒数 | 两个名字等价；多世界时取最近的一次 |
| `%eclean_before_next_formatted%` / `%eclean_next_clean_formatted%` | 格式化后的剩余时间 | 格式跟随玩家客户端语言；没有玩家上下文时用服务器语言 |
| `%eclean_last_drop%` | 最近完成的掉落物清理请求实际删除的实体数 | 全服请求为各世界之和；一组掉落物算一个实体；预览不更新 |
| `%eclean_last_living%` | 最近完成的生物清理请求实际删除的实体数 | 全服请求为各世界之和；预览不更新 |
| `%eclean_last_chunk%` | 最近完成的密度清理请求或密集实体菜单实际删除的实体数 | 全服请求为各世界之和；预览不更新 |
| `%eclean_trashcan_countdown%` | 最早到期条目的剩余秒数 | 空桶或全部条目无定时过期时为 0 |
| `%eclean_trashcan_countdown_formatted%` | 格式化后的垃圾桶倒计时 | 格式跟随玩家客户端语言 |
| `%eclean_trashcan_entries%` | 垃圾桶条目数 | 合并后的条目数，不是物品总件数 |
| `%eclean_trashcan_total%` | 垃圾桶物品总件数 | 合并条目内所有物品数量之和 |
| `%eclean_total_entities%` | 全服实体总数 | 来自已加载区块的缓存 |
| `%eclean_total_chunks%` | 全服已加载区块总数 | 来自已加载区块的缓存 |
| `%eclean_world_<世界名>_entities%` | 指定世界的实体总数 | 世界名区分大小写；没有该世界缓存时不返回内容 |
| `%eclean_last_clean_time%` | 最近一次有审计记录的执行结束时间 | 格式 `yyyy-MM-dd HH:mm:ss`；没有记录时不返回内容；可为零删除或失败记录 |
| `%eclean_last_removal_time%` | 最近一次实际删除实体的时间 | 格式同上；没有删除记录时不返回内容 |
| `%eclean_total_removed_entities%` | 本次进程内累计实际删除的实体数 | 不包含清空垃圾桶的物品件数；重启重置 |
| `%eclean_history_count%` | 当前保留的历史记录条数 | 最多 100 条；重启重置 |

## 统计口径与刷新

- `total_entities`、`total_chunks` 和 `world_*_entities` 来自已加载区块的统计缓存，每 10 秒刷新一次；首次扫描完成前总数是 0。占位符请求不会触发世界扫描或加载区块。
- 世界名保留大小写；`%eclean_world_<世界名>_entities%` 里的世界名要和服务器里的世界名一致。
- 统计遇到区块卸载或任务失败会报告采集失败，并保留上一次完整缓存。
- `last_drop`、`last_living`、`last_chunk` 在实际清理完成后更新；预览不更新。全服清理请求的数值是各世界之和。
- 垃圾桶条目数、物品总数和倒计时来自当前内存中的垃圾桶；合并新物品不会延长已有条目的到期时间。
- 历史和累计删除计数在重启后重置，最多保留 100 条历史记录。
- `last_clean_time` 和 `last_removal_time` 使用服务器本地时区，格式固定为 `yyyy-MM-dd HH:mm:ss`。

## 时间与语言

格式化时长（`*_formatted` 和垃圾桶倒计时）优先使用占位符所属在线玩家的客户端语言；没有玩家上下文或没有对应语言时，使用服务器配置的语言。垃圾桶的过期时间按条目计算，合入新物品不会延长已有条目的到期时间。

垃圾桶内容、历史和累计删除计数在服务器重启后重置。`last_clean_time` 和 `last_removal_time` 也来自内存中的历史，重启后为空。

## 不显示或一直是 0 怎么查

1. 确认平台是 Paper、Folia 或 Purpur；Velocity、Fabric、NeoForge 不注册这些占位符。
2. 确认服务器已安装并启用 PlaceholderAPI，EClean 的扩展已注册。
3. 检查配置中的 `advanced.papi.enabled` 是否为 `true`；如果被手动改成 `false`，改回后执行 `/eclean reload`。
4. 核对占位符拼写，注意 `%eclean_` 前缀和结尾的 `%`。用 `/papi parse me <占位符>` 单独测试。
5. `total_entities`、`total_chunks` 首次扫描完成前是 0，启动后稍等再查。
6. `world_<世界名>_entities` 在找不到对应世界时不返回内容；确认世界名大小写正确。
7. 重启后历史、累计删除计数和最近时间为空或 0 是预期行为；垃圾桶内容也不会跨重启保留。
8. 如果 `last_drop`、`last_living`、`last_chunk` 是 0，先确认对应模块已启用、世界没有被排除，并且确实执行过真实清理而不是 `--preview`。

## 下一步

- 命令与菜单：[命令与菜单](Commands-zh.md)
- 配置字段与完整示例：[配置说明](Configuration-zh.md)
- 权限节点：[权限](Permissions-zh.md)
