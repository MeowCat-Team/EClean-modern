---
layout: docs-home
pageClass: docs-home-page
sidebar: false
intro:
  name: EClean Modern
  tagline: 为 Minecraft 服务器设置定时清理、保护规则和共享垃圾桶。
  index: 文档索引
  preview: 清理预览
  previewDetails: 查看当前规则会清理什么，不删除实体。
  copy: 复制命令
  copied: 命令已复制。
  copyError: 无法访问剪贴板，请手动复制命令。
resources:
  - title: 配置说明
    details: 字段、默认值、完整配置示例和常见场景。
    link: /Configuration-zh
  - title: 命令与菜单
    details: 预览、清理、垃圾桶、菜单和清理历史。
    link: /Commands-zh
  - title: 权限
    details: 权限节点、LuckPerms 角色模板和平台差异。
    link: /Permissions-zh
  - title: 占位符
    details: TAB、计分板和全息可用的统计变量。
    link: /Placeholders-zh
  - title: Velocity 集中配置
    details: 单服接入、灰度发布、回滚和交还本地管理。
    link: /Velocity-zh
  - title: GitHub
    details: 源码、发行版和问题反馈。
    link: https://github.com/MeowCat-Team/EClean-modern
---

## 5 分钟上手

<QuickPreview />

1. 安装插件或模组（所有平台都需要 Java 25），启动一次服务器，让 EClean 生成配置文件。
   - Paper / Folia / Purpur：`plugins/EClean-Modern/config/normal/config.yml`
   - Fabric / NeoForge：`config/eclean/config/normal/config.yml`
2. 先别改规则，执行 `/eclean clean --preview`，确认默认配置会清理什么。
3. 需要调整时，编辑 `normal/config.yml`，然后依次执行 `/eclean config validate`、`/eclean reload`。
4. 再用 `/eclean clean --preview` 确认清理范围；确认无误后再让自动清理运行。

> **注意：** 默认配置会定时清理掉落物。默认垃圾桶开启，物品会先进入垃圾桶并保留 600 秒；服务器重启后垃圾桶内容不会保留。完整说明见[配置说明](Configuration-zh.md)。

## 常用命令

| 命令 | 作用 | 什么时候用 |
| --- | --- | --- |
| `/eclean clean --preview` | 预览清理范围，不删除实体 | 改完规则、上线前 |
| `/eclean clean` | 立即执行一次清理 | 确认规则后 |
| `/eclean reload` | 重载配置和语言 | 改完配置后 |
| `/eclean trash` | 打开共享垃圾桶 | 玩家需要取回物品时 |
| `/eclean history` | 查看最近清理记录 | 排查清理结果时 |
| `/eclean config effective` | 查看当前生效的规则及来源 | 规则没有按预期生效时 |

需要完整命令、参数和菜单操作，请直接看[命令与菜单](Commands-zh.md)。
