# Commands and Menus

[Home](en/index.md) · [Configuration](Configuration.md)

The main command on backend servers is `/eclean`, with `/ecl` as an alias. If `/ecl` conflicts with another plugin, use `/eclean`. All commands require OP permission by default; for the full list of permission nodes, see [Permissions](Permissions.md).

## Start with these three

| Command | When to use | Description |
| --- | --- | --- |
| `/eclean clean --preview` | After changing rules, before going live | Only counts objects that would be cleaned; does not remove entities, write history, or change countdowns |
| `/eclean clean` | Immediately after confirming the rules | Runs cleanup directly without a pre-cleanup notice; still subject to module switches and world restrictions |
| `/eclean reload` | After changing configuration | Validates and applies configuration and language files; on failure, keeps the last valid configuration, and scheduled cleanup restarts its timer |

## Check configuration after changes

| Command | Purpose |
| --- | --- |
| `/eclean config show` | View the current profile and configuration file paths |
| `/eclean config validate` | Checks only the current profile and language files on disk; does not apply changes |
| `/eclean config diff` | Shows differences between the configuration files and the currently effective configuration; does not reload |
| `/eclean config effective [world]` | View currently effective rules, world overrides, and their sources |
| `/eclean config profile <normal\|dev>` | Switch profiles and reload immediately |
| `/eclean reload` | Reload configuration and language files |

`/eclean config` without a subcommand is equivalent to `show`. `validate` does not migrate, create files, or activate services; `diff` only shows differences and does not apply changes. Switching profiles replaces the entire set of cleanup rules, and the two profiles do not inherit from each other.

## Check the current state of the server

| Command | Purpose |
| --- | --- |
| `/eclean stats` | View entity and chunk statistics for your current world (players only) |
| `/eclean stats <world>` | View statistics for the specified world (also available from the console) |
| `/eclean stats gui [world]` | Open the statistics menu (players only) |
| `/eclean status all` | View status for all worlds on the server |
| `/eclean status <world>` | View status for a single world |
| `/eclean top entity [amount] [world]` | View entity types with the highest counts |
| `/eclean top chunk [amount] [world]` | View chunks with the highest entity counts |
| `/eclean entity <entity type> [world] [minimum]` | View the distribution of that type across chunks; only chunks with a count strictly greater than the minimum are shown; the minimum defaults to 0 |
| `/eclean entity <entity type> <world> <chunkX> <chunkZ>` | View the coordinates of that type's entities in the specified chunk |
| `/eclean players` | View online players and their coordinates |
| `/eclean show` | Open the dense entity statistics menu (players only) |
| `/eclean history [amount]` | View recent cleanup records; 10 by default, up to 100 |
| `/eclean debug` | Toggle debug messages |
| `/eclean tp <world> <x> <y> <z>` | Teleport to the specified coordinates (players only) |

Examples:

```text
/eclean stats world_nether
/eclean top entity 10 world
/eclean entity ZOMBIE world 20
/eclean entity ZOMBIE world 0 0
/eclean history 20
```

- `top` arguments have a fixed order: type, amount, then world. Specifying a world requires an amount first; amounts range from 1 to 100 and default to 10. Unknown worlds produce a clear error.
- For `entity`, write vanilla types as names such as `ZOMBIE`, and modded types as uppercase `namespace:path`, for example `EXAMPLE:CUSTOM_MOB`. Entity types and world names support Tab completion.
- `stats gui <world>` requires `eclean.command.stats.world` in addition to `eclean.command.stats.gui` when viewing another world.

## Previewing and running cleanup

| Command | Cleanup scope |
| --- | --- |
| `/eclean clean` or `/eclean clean all` | All worlds and all cleanup modules (dropped items, living entities, dense entities); **does not** clear the trash can |
| `/eclean clean all <world> [--preview]` | All cleanup modules in the specified world |
| `/eclean clean drop [world] [--preview]` | Only dropped items |
| `/eclean clean entity [world] [--preview]` | Only living entities |
| `/eclean clean chunk [world] [--preview]` | Only dense entities |
| `/eclean clean trash [--preview]` | Clear the shared trash can; with `--preview`, only shows the number of items that would be cleared |

- `--preview` can appear anywhere after `clean` and is case-insensitive; any `--preview` requires `eclean.command.clean.preview` as well as the permission for the corresponding cleanup target.
- Subcommands support single-letter abbreviations: `all`=`a`, `entity`=`e`, `drop`=`d`, `chunk`=`c`, `trash`=`t`. For example, `/eclean clean d --preview`.
- When specifying a world, use the form `clean all <world>` or `clean drop <world>`; `all`/`drop`/`entity`/`chunk` cannot be omitted.
- Automatic cleanup and all `/eclean clean ...` commands (including world-specific runs and `--preview`) respect the module's `enabled`, `disabledWorlds`, and `perWorld.worlds.<world>.enabled` settings. Specifying a world does not bypass these restrictions; when a module is disabled, manual cleanup does not remove its objects either.
- `--preview` counts objects selected by the actual rules and does not update the last cleanup counts, history, or countdowns, nor broadcast cleanup completion messages or density alerts.
- `cleanup.cleanWhenNoPlayers: false` only restricts automatic cleanup when no players are online; administrators can still run cleanup manually with commands.
- `/eclean clean` and `/eclean clean entity|drop|chunk` run immediately without waiting for a pre-cleanup notice or countdown.

## Trash can

| Command | Purpose |
| --- | --- |
| `/eclean trash` or `/eclean trash open` | Open the shared trash can (players only; requires the trash can to be enabled) |
| `/eclean trash stats` | View the type, count, and remaining time of each aggregated entry |
| `/eclean clean trash [--preview]` | Clear the shared trash can; preview only shows the number of items to be cleared |

Dropped-item cleanup stores items in the trash can only when both `trashcan.enabled` and `trashcan.collectFromDropCleanup` are enabled; disabling either one means items are deleted directly. Recovery preserves the full stack count and item metadata; if recovery fails, the original entity is kept. The trash can is stored in memory and does not survive restarts.

Trash can menu controls:

- The first five rows hold items; the sixth row holds pagination, category, sorting, and search controls.
- Dragging from the top inventory, hotbar swaps, and double-click collection do not transfer displayed items.
- In your own inventory below: left-click deposits one item, right-click deposits half a stack, and Shift+left-click deposits the whole stack.
- Click the compass to open a private search box and enter a vanilla item name in your game language (for example `Diamond`), an English name, or an ID (for example `minecraft:diamond`). The search covers item types currently in the trash can.
- When there are multiple matches, you can click to select one; when there are none, similar spellings are suggested and corrections are never applied automatically. Press Esc or click "Back to trash" to exit; the current filter remains unchanged. When a filter is active, left-click the compass to clear it or right-click to edit it again.
- Paper 1.21.5–1.21.6 have no Paper Dialog API and use a private anvil for input and a chest menu for candidates; click the anvil output slot to submit.
- Search does not read or send chat and requires no resource pack.

"No timed expiry" applies only to the current server process and does not survive a restart; adding new items to an existing entry does not extend that entry's expiry time.

## Menus and recovery

### Dense entity menu

`/eclean show` opens the dense entity statistics menu. Right-click first shows a preview with the chunk, entity type, and expected removal and retention counts; cleanup runs only after confirmation within 30 seconds.

- It shares rules and world switches with automatic density cleanup; protected objects and objects within limits are kept.
- If configuration changes before confirmation, preview again; entities that appear later are not added to the current removal scope.
- Teleport and delete actions in the menu check `eclean.command.show.teleport` and `eclean.command.show.clean` respectively.

### Statistics menu and chat clicks

- The statistics menu supports pagination.
- Entity types in `/eclean stats` are clickable to view that type's distribution across chunks.
- Chunk rows in `/eclean entity` are clickable to view all entities of that type in that chunk.
- Entity coordinates are clickable and teleport directly when clicked, subject to the corresponding permission check.
- A cross-world statistics menu requires both `eclean.command.stats.gui` and `eclean.command.stats.world`; entity distribution, chunk details, and teleport actions in the menu each check their own permissions.
- Normal teleports and menu teleports wait for the platform's actual result; a failure is never reported as success. The temporary teleport toggle persists for the current menu session and returns to off by default when the menu is closed and reopened.
- Folia does not support hot-unloading plugins; stop the server before replacing the plugin. Temporary teleport starts its countdown after a successful teleport; after you leave, the next login in this server process attempts to return you. The return location is not saved across server restarts.

## Cleanup history

`/eclean history [amount]` views recent records; 10 by default, with an amount from 1 to 100.

History records each world and module actually executed, including source, operator, scope, configuration version, duration, actual removals, failed removals, skipped chunks, and an interrupted flag. Automatic, command, and menu entry points share the same records; merged concurrent requests record only one actual execution; previews do not write history.

All entity cleanup counts are entity counts (a stack of dropped items counts as one entity), while trash can counts are item counts. History keeps at most 100 records, and history records and cumulative counts reset on restart.

## Troubleshooting

**The server says you do not have permission to use this command**

First check the corresponding permission node; by default only OPs have permission. In addition to the target cleanup permission, `--preview` requires `eclean.command.clean.preview`. `eclean.admin` grants all capabilities. See [Permissions](Permissions.md) for details.

**The server says no world named xxx exists**

Paper / Folia / Purpur use world folder names; Fabric / NeoForge use dimension IDs, for example `minecraft:overworld`. World names are case-sensitive; Tab completion is recommended. When specifying a world with `top`, write the amount first, for example `/eclean top entity 10 world`.

**`--preview` reports 0**

The module may be disabled, the world may be excluded by `disabledWorlds` or `perWorld.worlds.<world>.enabled: false`, `matchers` may be empty for `remove-matching`, or there may be no loaded entities that match. First use `/eclean config effective <world>` to confirm the effective rules.

**`clean` ran but removed nothing**

First confirm the module's `enabled` setting, the world switches, and `perWorld` do not exclude the world; then confirm you ran `/eclean reload` after changing configuration. Use `/eclean clean --preview` to see how many objects the rules actually select.

**`/ecl` does not work**

It may conflict with another plugin; use `/eclean` instead.

**The countdown changed after reloading**

`/eclean reload` restarts the timer for scheduled cleanup; this is expected behavior.

**The trash can or history is gone after a restart**

The trash can and history are both stored in memory and do not persist across server restarts; this is current behavior, not a configuration error.

**The console cannot run some commands**

`/eclean stats` (without a world), `/eclean stats gui`, `/eclean trash open`, `/eclean show`, and `/eclean tp` can only be run by players. The console can use other commands that take a world argument, such as `/eclean stats <world>`.

## Next steps

- Fields, defaults, and complete examples: [Configuration](Configuration.md)
- Permission nodes and role templates: [Permissions](Permissions.md)
- Placeholder list: [PlaceholderAPI Placeholders](Placeholders.md)
- Centralized proxy configuration: [Centralized Velocity Configuration](Velocity.md)
