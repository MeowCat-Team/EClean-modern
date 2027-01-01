# EClean Modern

[English](README.md) | 简体中文

EClean Modern 为 Paper、Folia、Purpur、Fabric 和 NeoForge 子服提供定时清理、保护规则、清理预览、共享垃圾桶和统计。Velocity 代理可集中管理子服的清理规则。基于 [EClean](https://github.com/4o4E/EClean) 开发。

[GitHub 下载](https://github.com/MeowCat-Team/EClean-modern/releases) · [Modrinth](https://modrinth.com/plugin/ecl-modern) · [更新日志](docs/Changelog-zh.md)

## 安装

所有平台均需 **Java 25**，旧版 Minecraft 服务端也不例外。替换 EClean 前请完整关闭服务器或代理；只替换旧 JAR，保留配置目录。垃圾桶内容不跨重启保留。子服默认开启定时掉落物清理，建议先在测试服确认规则，再部署到生产服。

### Paper / Folia / Purpur / Velocity

四个平台使用同一个 `EClean-Modern-<版本>-universal.jar`，放入各自的 `plugins/`。Modrinth 按平台列出同一个文件。不要与旧版独立 Paper 或 Velocity JAR 一起安装，也不要重复安装通用 JAR。

| 安装位置 | 启动后如何配置 |
| --- | --- |
| Paper / Folia / Purpur 子服 | 启动生成 `plugins/EClean-Modern/config/normal/config.yml`。修改后执行 `/eclean reload`，再用 `/eclean clean --preview` 确认清理范围。 |
| Velocity 4.4.2 代理 | 启动后会生成 `plugins/eclean/config-sync/`，按[集中配置说明](docs/Velocity-zh.md)启用同步。代理只管理规则，实际清理在子服执行。 |

Universal JAR 的[兼容测试清单](.github/velocity-sync-fixtures.json)覆盖 Minecraft **1.21.5–26.4** 区间内各平台可取得的官方构建。没有官方服务端构建的组合不标为兼容：

| 平台 | 该区间内没有官方构建的版本 |
| --- | --- |
| Paper | 26.1 |
| Folia | 1.21.7、1.21.9、1.21.10、26.1、26.1.1、26.4 |
| Purpur | 26.1、26.1.1 |

测试在 Velocity 4.4.2 上逐个验证原生服务器列表 Ping、向后端转发状态和 EClean 配置同步；不等同于使用 Minecraft 客户端登录游玩。Modrinth 按平台分别列出适用游戏版本，下载的是同一份 Universal JAR。部分测试构建是 Alpha、Beta 或实验版，生产服建议选稳定构建，并先在自己的服务端预览清理范围。

### Fabric / NeoForge

使用与加载器及 Minecraft 版本完全匹配的独立 `EClean-Modern-*-fabric-mc*.jar` 或 `EClean-Modern-*-neoforge-mc*.jar`，放入服务端的 `mods/`，不要放到 `plugins/`。Fabric 需 **Fabric Loader 0.20.1 或更新版本**，并将对应的 Fabric API 也放入 `mods/`；NeoForge 需使用同一 Minecraft 版本线内达到表中最低要求的构建。

| Minecraft | 最低 Fabric API | 最低 NeoForge |
| --- | --- | --- |
| 26.1.2 | `0.155.3+26.1.2` | `26.1.2.114` |
| 26.2 | `0.161.0+26.2` | `26.2.0.88` |
| 26.3 | `0.162.0+26.3` | `26.3.0.66-beta` |
| 26.4 | `0.169.3+26.4` | `26.4.0.16-beta` |

客户端无需安装 EClean。两种模组都不需要 Architectury API，Fabric 也无需 Fabric Language Kotlin。启动后编辑 `config/eclean/config/normal/config.yml`，执行 `/eclean reload` 和 `/eclean clean --preview`。

## 常用命令

子服主命令为 `/eclean`，别名 `/ecl`；默认需要 OP 权限。

| 命令 | 用途 |
| --- | --- |
| `/eclean clean --preview` | 预览清理范围 |
| `/eclean clean` | 立即执行清理 |
| `/eclean trash` | 打开共享垃圾桶 |
| `/eclean stats gui` | 打开统计菜单 |
| `/eclean config diff` | 查看配置变更 |
| `/eclean reload` | 重载配置和语言 |

## 使用文档

- [命令与菜单](docs/Commands-zh.md)：完整命令、回收操作和清理历史
- [配置说明](docs/Configuration-zh.md)：预设、保护规则、调度和语言
- [权限列表](docs/Permissions-zh.md)
- [Velocity 集中配置](docs/Velocity-zh.md)：审核、下发及回滚各子服的清理规则
- [PlaceholderAPI 占位符](docs/Placeholders-zh.md)
