# 构建与依赖更新

[返回首页](../README-zh.md) · [English](Building.md) | 简体中文

`architectury` 分支包含六个模块：`common` 提供平台无关的规则与服务，`paper` 负责 Paper/Folia 适配，`mod-common` 提供共用原生 Minecraft 运行时，`fabric` 与 `neoforge` 提供加载器入口和转换后的产物，`velocity` 提供代理端集中配置。默认构建两种加载器的 Minecraft 26.1.2 版本，需要 JDK 25。Paper 插件位于 `paper/build/libs/`，模组位于 `<loader>/build/<minecraftVersion>/libs/`；Paper API 仍固定为 `26.1.2.build.74-stable`。单独构建代理端用 `./gradlew :velocity:build`，产物位于 `velocity/build/libs/`；使用方法见 [Velocity 集中配置](Velocity-zh.md)。

项目提交 Gradle 依赖锁与 SHA-256 校验清单，wrapper 下载使用官方 SHA-256，CI Action 固定提交。校验清单以当前成功构建的依赖为基线，并不等同于漏洞扫描或所有发布方签名验证。

```shell
./gradlew build
```

Windows 使用 `gradlew.bat build`。

两种模组加载器共用源码也支持 26.2、26.3 和 26.4，使用 `./gradlew :mod-common:check :fabric:build :neoforge:build -PminecraftVersion=26.2` 构建。各加载器、游戏版本分别保存产物与依赖锁，26.3 使用 `-PminecraftVersion=26.3`，26.4 使用 `-PminecraftVersion=26.4`。Build CI 验证八种组合。安装与运行说明见 [Fabric 文档](Fabric-zh.md) 和 [NeoForge 文档](NeoForge-zh.md)。

Paper 编译 API 的固定版本不代表运行兼容范围。已测试的具体构建与校验值记录在 [`paper/compatibility.json`](../paper/compatibility.json)，1.21.5–26.4 的范围及 Java 25 要求见 [Paper 文档](Paper-zh.md)。Build CI 除单元测试外，还会在清单中的每个 Paper 版本上验证最终插件 JAR。

Architectury 根据目标加载器转换 `mod-common`。最终模组包含领域代码、转换后的原生实现、共用资源，以及内置 Kotlin/配置库。Architectury 仍用于构建；EClean 从 0.3.8 起改用加载器原生事件，运行时无需 Architectury API。Fabric 需要 Fabric API。生产 smoke 会核对实际运行的最终模组与匹配的运行依赖。

更新依赖时先修改版本目录，再显式生成候选锁与校验数据，审查下载来源和校验差异后提交，日常 CI 不自动刷新这些文件：

```shell
./gradlew build --write-locks --write-verification-metadata sha256
./gradlew :mod-common:check :fabric:build :neoforge:build -PminecraftVersion=26.2 --write-locks --write-verification-metadata sha256
./gradlew :mod-common:check :fabric:build :neoforge:build -PminecraftVersion=26.3 --write-locks --write-verification-metadata sha256
./gradlew :mod-common:check :fabric:build :neoforge:build -PminecraftVersion=26.4 --write-locks --write-verification-metadata sha256
```

## 发布版本

手动触发的 `Release` 工作流会构建 `architectury` 上触发时的确切提交。创建标签前会验证 Paper 兼容范围、八份 Fabric/NeoForge 产物，以及 Minecraft 26.1.2 上 Velocity 与 Paper、Folia、Fabric、NeoForge 的真实集中配置联动。工作流从 `build.gradle.kts` 读取版本号，从 `docs/Changelog.md` 提取日志。GitHub Release 包含十份 JAR：Paper/Folia、Velocity 各一份，Fabric、NeoForge 各四份；之后将同一批产物发布至 [Modrinth](https://modrinth.com/plugin/ecl-modern)。

请在仓库 Actions secrets 中配置有权为项目 `VW7EmMIj`（`ecl-modern`）创建版本的 `MODRINTH_TOKEN`。`0.4.0-beta.1` 这类版本是 GitHub 预发布，不替换 Latest，全部 Modrinth 产物走 Beta 渠道。正式发布时，NeoForge 26.3/26.4 变体仍为 Beta。Paper/Folia 使用兼容清单；Velocity 只标注四平台联动实测的游戏版本。各模组版本使用精确的游戏和加载器元数据，Fabric 需要 Fabric API，不需要 Architectury API。

Modrinth 版本号与显示名称标注平台及支持的游戏版本：

| 产物 | 版本号 | 显示名称 |
| --- | --- | --- |
| Paper/Folia | `<version>+paper.<minimum>-<maximum>` | `<version> (Paper / Folia, MC <minimum>-<maximum>)` |
| Velocity | `<version>+velocity.<minecraft>` | `<version> (Velocity, MC <minecraft>)` |
| Fabric | `<version>+fabric.<minecraft>` | `<version> (Fabric, MC <minecraft>)` |
| NeoForge | `<version>+neoforge.<minecraft>` | `<version> (NeoForge, MC <minecraft>)` |

0.3.7 的 Paper 版本号为 `0.3.7+paper.1.21.5-26.3`，显示名称为 `0.3.7 (Paper / Folia, MC 1.21.5-26.3)`。NeoForge 示例为 `0.3.7+neoforge.26.2` / `0.3.7 (NeoForge, MC 26.2)`。工作流显式设置 `modrinth-version` 与 `modrinth-name`；Modrinth 的部分列表与选择器可能显示版本号。若 GitHub Release 已成功、Modrinth 发布失败，可使用 **Re-run failed jobs** 重跑失败的发布任务，无需重新创建 tag 或构建。

已发布的正式版本可运行 **Modrinth version names** 工作流，填写基础版本号（例如 `0.3.4`）。它只按该发布原有的游戏版本更新名称和版本号，并保留文件和游戏元数据。可先在本地运行 `python .github/scripts/modrinth-names.py --base-version 0.3.4 --check` 预览改名计划。
