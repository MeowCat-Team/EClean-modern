# EClean Modern

[English](README.md) | 简体中文

Minecraft 服务端清理工具：定时清理、保护规则和垃圾桶回收。多服可用 Velocity 集中管理清理规则。

[GitHub 下载](https://github.com/MeowCat-Team/EClean-modern/releases) · [Modrinth](https://modrinth.com/plugin/ecl-modern) · [更新日志](docs/Changelog-zh.md)

## 安装

**需要 Java 25。** 升级前停服，移除旧 EClean JAR，保留配置目录。垃圾桶内容不跨重启保留。

| 平台 | 下载 | 放到哪里 |
| --- | --- | --- |
| Paper / Folia / Purpur | Universal（Minecraft 1.21.5–26.4，以平台实际提供的版本为准） | `plugins/` |
| Velocity 4.4.2 | Universal（同一个 JAR），按[代理配置指南](docs/Velocity-zh.md)启用同步 | 代理的 `plugins/` |
| Fabric | Fabric 包；需要 Fabric Loader 0.20.1+ 和匹配游戏版本的 [Fabric API](https://modrinth.com/mod/fabric-api) | `mods/` |
| NeoForge | NeoForge 包；加载器必须与游戏版本匹配 | `mods/` |

Fabric 和 NeoForge 服按下载页的 Minecraft 版本选包，只安装对应加载器的一份。客户端不用安装 EClean。

## 初次配置

子服默认开启定时掉落物清理。先在测试服启动并检查配置：插件版是 `plugins/EClean-Modern/config/normal/config.yml`，模组版是 `config/eclean/config/normal/config.yml`。修改后执行 `/eclean reload`，再用 `/eclean clean --preview` 确认清理范围。Velocity 只分发规则，实际清理在子服执行。

## 常用命令

| 命令 | 用途 |
| --- | --- |
| `/eclean clean --preview` | 只预览，不删除 |
| `/eclean clean` | 立即清理 |
| `/eclean trash` | 打开共享垃圾桶 |
| `/eclean reload` | 重载配置和语言 |

[完整命令](docs/Commands-zh.md) · [配置](docs/Configuration-zh.md) · [权限](docs/Permissions-zh.md)
