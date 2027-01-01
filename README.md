# EClean Modern

English | [简体中文](README-zh.md)

An entity cleanup plugin for Paper / Folia and a server mod for Fabric and NeoForge 26.1.2 / 26.2 / 26.3 / 26.4, based on [EClean](https://github.com/4o4E/EClean). Supports scheduled cleanup, protection rules, cleanup previews, a shared trash can, and visual statistics. Development takes place on the `architectury` branch.

[Download](https://github.com/MeowCat-Team/EClean-modern/releases/latest) · [Changelog](docs/Changelog.md)

## Installation

1. Use **Paper 1.21.5–26.3 with Java 25** and place the plugin JAR in your server's `plugins/` directory. See the [Paper compatibility guide](docs/Paper.md) for the exact tested builds, including historical Alpha builds and the 26.3 Beta build.
2. Start the server to generate configuration, then adjust `plugins/EClean-Modern/config/normal/config.yml` as needed.
3. Run `/eclean reload`, then `/eclean clean --preview` to check what would be removed.

Trash-can contents do not survive server restarts. Shut down the server completely before replacing the plugin JAR.

For Fabric or NeoForge, install the EClean JAR matching **26.1.2, 26.2, 26.3 or 26.4** in `mods/`. Fabric requires Fabric API. The 26.3/26.4 NeoForge loaders and Paper 26.3/26.4 builds are currently Beta; see the platform guides for the pinned builds. Configuration is generated under `config/eclean/`; clients need no mod. See the [Fabric guide](docs/Fabric.md) or [NeoForge guide](docs/NeoForge.md) for exact dependencies, permissions, and installation.

## Common commands

The main command is `/eclean`, with `/ecl` as an alias. Commands require OP permissions by default.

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
- [Paper versions and compatibility checks](docs/Paper.md)
- [Fabric installation and compatibility](docs/Fabric.md)
- [NeoForge installation and compatibility](docs/NeoForge.md)
- [Velocity centralized configuration](docs/Velocity.md): review, publish and roll back backend cleanup rules
- [PlaceholderAPI variables](docs/Placeholders.md)
- [Building and updating dependencies](docs/Building.md)
