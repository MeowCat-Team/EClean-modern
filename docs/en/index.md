---
layout: docs-home
pageClass: docs-home-page
sidebar: false
intro:
  name: EClean Modern
  tagline: Set up scheduled cleanup, protection rules, and a shared trash can for your Minecraft server.
  index: Documentation
  preview: Cleanup preview
  previewDetails: See what the current rules would clean without removing any entities.
  copy: Copy command
  copied: Command copied.
  copyError: Clipboard unavailable. Copy the command manually.
resources:
  - title: Configuration
    details: Fields, defaults, a complete configuration example, and common scenarios.
    link: /en/Configuration
  - title: Commands and Menus
    details: Preview, cleanup, trash can, menus, and cleanup history.
    link: /en/Commands
  - title: Permissions
    details: Permission nodes, LuckPerms role templates, and platform differences.
    link: /en/Permissions
  - title: Placeholders
    details: Statistics variables for TAB, scoreboards, and holograms.
    link: /en/Placeholders
  - title: Centralized Velocity Configuration
    details: Enrolling individual backends, staged rollout, rollback, and returning to local management.
    link: /en/Velocity
  - title: GitHub
    details: Source code, releases, and issue reports.
    link: https://github.com/MeowCat-Team/EClean-modern
---

## Get started in 5 minutes

<QuickPreview />

1. Install the plugin or mod (all platforms require Java 25) and start the server once so EClean generates the configuration files.
   - Paper / Folia / Purpur: `plugins/EClean-Modern/config/normal/config.yml`
   - Fabric / NeoForge: `config/eclean/config/normal/config.yml`
2. Do not change any rules yet. Run `/eclean clean --preview` to see what the default configuration will clean.
3. To make changes, edit `normal/config.yml`, then run `/eclean config validate` and `/eclean reload` in that order.
4. Run `/eclean clean --preview` again to confirm the cleanup scope. Only then let automatic cleanup run.

> **Note:** The default configuration cleans dropped items on a schedule. The trash can is enabled by default; items enter it first and are kept for 600 seconds. Trash can contents are not kept across server restarts. See [Configuration](Configuration.md) for details.

## Common commands

| Command | Purpose | When to use |
| --- | --- | --- |
| `/eclean clean --preview` | Preview the cleanup scope without removing entities | After changing rules, before going live |
| `/eclean clean` | Run cleanup once immediately | After confirming the rules |
| `/eclean reload` | Reload configuration and language | After changing configuration |
| `/eclean trash` | Open the shared trash can | When players need to recover items |
| `/eclean history` | View recent cleanup records | When investigating cleanup results |
| `/eclean config effective` | View the rules currently in effect and their source | When rules do not behave as expected |

For the full command reference, arguments, and menu controls, see [Commands and Menus](Commands.md).
