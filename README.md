# EClean Modern

English | [简体中文](README-zh.md)

Minecraft server cleanup with schedules, protection rules, and a shared trash can. Use Velocity to manage cleanup rules across backends.

[GitHub downloads](https://github.com/MeowCat-Team/EClean-modern/releases) · [Modrinth](https://modrinth.com/plugin/ecl-modern) · [Changelog](docs/Changelog.md)

## Installation

**Java 25 is required.** Before upgrading, stop the server or proxy, remove the old EClean JAR, and keep its configuration directory. Trash can contents do not survive restarts.

| Platform | Download | Install in |
| --- | --- | --- |
| Paper / Folia / Purpur | Universal (Minecraft 1.21.5–26.4, where your platform has a build) | `plugins/` |
| Velocity 4.4.2 | Universal (same JAR); follow the [Velocity setup guide](docs/Velocity.md) | Proxy `plugins/` |
| Fabric | Fabric; needs Fabric Loader 0.20.1+ and a matching [Fabric API](https://modrinth.com/mod/fabric-api) | `mods/` |
| NeoForge | NeoForge; use the loader for your Minecraft version | `mods/` |

For Fabric and NeoForge, check the Minecraft version on the download page and install only the JAR for your loader. Clients do not need EClean.

## First setup

Backends clean up dropped items on a schedule by default. Start on a test server and check the config: `plugins/EClean-Modern/config/normal/config.yml` for plugins, or `config/eclean/config/normal/config.yml` for mods. Run `/eclean reload` after editing, then `/eclean clean --preview` to check what would be removed. Velocity distributes rules; the backends do the cleanup.

## Common commands

| Command | Purpose |
| --- | --- |
| `/eclean clean --preview` | Preview without removing entities |
| `/eclean clean` | Run cleanup immediately |
| `/eclean trash` | Open the shared trash can |
| `/eclean reload` | Reload configuration and language files |

[All commands](docs/Commands.md) · [Configuration](docs/Configuration.md) · [Permissions](docs/Permissions.md)
