# EClean Modern

English | [简体中文](README-zh.md)

EClean Modern provides scheduled entity cleanup, protection rules, cleanup previews, a shared trash can, and statistics. It runs on Paper, Folia, Purpur, Fabric, and NeoForge backends. A Velocity proxy can centrally manage backend cleanup rules. Based on [EClean](https://github.com/4o4E/EClean).

[GitHub releases](https://github.com/MeowCat-Team/EClean-modern/releases) · [Modrinth](https://modrinth.com/plugin/ecl-modern) · [Changelog](docs/Changelog.md)

## Installation

**Java 25 is required on all platforms**, even on older Minecraft servers. Fully stop the server or proxy before replacing EClean. Remove the old EClean JAR, not its configuration directory. The trash can does not survive restarts. The default backend configuration enables scheduled dropped-item cleanup, so review the rules on a test server before deploying in production.

### Paper, Folia, Purpur, and Velocity

Use the same `EClean-Modern-<version>-universal.jar` in each server or proxy's `plugins/` directory. Modrinth lists the same file under separate platform entries. Do not install it alongside an older standalone Paper or Velocity JAR or a second copy of the universal JAR.

| Where | What to do after installation |
| --- | --- |
| Paper / Folia / Purpur backend | Start the server to generate `plugins/EClean-Modern/config/normal/config.yml`. Edit it, run `/eclean reload`, then check the cleanup scope with `/eclean clean --preview`. |
| Velocity 4.4.2 proxy | Start the proxy to generate `plugins/eclean/config-sync/`, then follow [the sync setup](docs/Velocity.md). Velocity only manages rules; the backends perform cleanup. |

The [Universal JAR compatibility matrix](.github/velocity-sync-fixtures.json) covers the official builds available for each platform from Minecraft **1.21.5 through 26.4**. Versions without official server builds are not advertised as compatible:

| Platform | Versions without an official build in this range |
| --- | --- |
| Paper | 26.1 |
| Folia | 1.21.7, 1.21.9, 1.21.10, 26.1, 26.1.1, 26.4 |
| Purpur | 26.1, 26.1.1 |

Velocity 4.4.2 is checked with native server-list pings, backend status forwarding, and EClean configuration sync. These checks do not log in with a Minecraft client. Modrinth lists exact game versions separately per platform, but the download is the same Universal JAR. Some pinned server builds are Alpha, Beta, or experimental. Prefer a stable build in production and preview cleanup on your server before deploying.

### Fabric and NeoForge

Use the separate `EClean-Modern-*-fabric-mc*.jar` or `EClean-Modern-*-neoforge-mc*.jar` that matches your loader and exact Minecraft version. Install it in the server's `mods/` directory, not `plugins/`. Fabric needs **Fabric Loader 0.20.1+** and the corresponding Fabric API JAR in `mods/`; NeoForge needs at least the indicated loader build for the same Minecraft version.

| Minecraft | Minimum Fabric API | Minimum NeoForge |
| --- | --- | --- |
| 26.1.2 | `0.155.3+26.1.2` | `26.1.2.114` |
| 26.2 | `0.161.0+26.2` | `26.2.0.88` |
| 26.3 | `0.162.0+26.3` | `26.3.0.66-beta` |
| 26.4 | `0.169.3+26.4` | `26.4.0.16-beta` |

Clients do not need EClean. Neither mod requires Architectury API, and Fabric does not need Fabric Language Kotlin. After starting the server, edit `config/eclean/config/normal/config.yml`, then run `/eclean reload` and `/eclean clean --preview`.

## Common commands

On backends, the main command is `/eclean`, with `/ecl` as an alias. Commands require OP permissions by default.

| Command | Purpose |
| --- | --- |
| `/eclean clean --preview` | Preview cleanup without removing entities |
| `/eclean clean` | Run cleanup immediately |
| `/eclean trash` | Open the shared trash can |
| `/eclean stats gui` | Open the statistics menu |
| `/eclean config diff` | View configuration changes |
| `/eclean reload` | Reload configuration and language files |

## Documentation

- [Commands and menus](docs/Commands.md): full command reference, item recovery, and cleanup history
- [Configuration](docs/Configuration.md): profiles, protection rules, scheduling, and language
- [Permissions](docs/Permissions.md)
- [Velocity centralized configuration](docs/Velocity.md): review, publish and roll back backend cleanup rules
- [PlaceholderAPI variables](docs/Placeholders.md)
