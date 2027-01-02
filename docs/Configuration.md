# Configuration

[Home](en/index.md) · [Commands and Menus](Commands.md)

This page covers three things: where the configuration files are, what each field means, and how to verify changes after editing. For full command usage, see [Commands and Menus](Commands.md).

## What happens by default

With EClean installed and no configuration changes, the `normal` profile behaves as follows:

| Module | Template default | Actual effect |
| --- | --- | --- |
| `drop` | `enabled: true`, `mode: keep-matching`, `matchers: []` | Cleans all unprotected dropped items |
| `living` | `enabled: true`, `mode: remove-matching`, `matchers: []` | Cleans no living entities |
| `chunkDensity` | `enabled: true`, `entityLimits: {}` | Removes no entities |
| `trashcan` | `enabled: true`, `clearIntervalSeconds: 600` | Recovers cleaned dropped items; entries are kept for 600 seconds; contents are lost on restart |

> **Note:** `drop.mode: keep-matching` with `matchers: []` does not mean "clean nothing"; it means "keep no unprotected dropped items". By default, `protectEnchanted`, `protectLore`, and `protectWrittenBook` are all `false`, so enchanted items, items with lore, and written books are also cleaned (by default they enter the trash can first). Run `/eclean clean --preview` before going live.

## Where the configuration files are

The paths in the table below are relative to the server's EClean data directory:

| Platform | Data directory | Default configuration file |
| --- | --- | --- |
| Paper / Folia / Purpur | `plugins/EClean-Modern/` | `config/normal/config.yml` |
| Fabric / NeoForge | `config/eclean/` | `config/normal/config.yml` |
| Velocity proxy | `plugins/eclean/config-sync/` | See [Centralized Velocity Configuration](Velocity.md) |

The `config.yml` at the root of the data directory only selects the profile:

```yaml
profile: normal
```

- `normal` (default): a single file, `config/normal/config.yml`, suitable for most servers. You can also include an optional `advanced` section in it.
- `dev`: split across multiple files by feature, for server owners who want to see every field. It is not a development or test mode and does not relax any cleanup protection.

`dev` file mapping:

| File | Contents |
| --- | --- |
| `config/dev/config.yml` | `global` |
| `config/dev/cleanup.yml` | `cleanup` |
| `config/dev/drop.yml` | `drop` |
| `config/dev/living.yml` | `living` |
| `config/dev/chunk-density.yml` | `chunkDensity` |
| `config/dev/trashcan.yml` | `trashcan` |
| `config/dev/per-world.yml` | `perWorld` |
| `config/dev/advanced.yml` | `advanced` |

Both profiles support the same full set of fields and do not inherit from each other. Switching profiles replaces the entire set of cleanup rules.

To switch:

- Edit `profile: normal|dev` in the root `config.yml`, then restart; or
- Run `/eclean config profile normal|dev` to switch immediately and hot reload.

Common inspection commands:

| Command | Purpose |
| --- | --- |
| `/eclean config show` | View the current profile and configuration file paths |
| `/eclean config validate` | Read-only validation of the current profile and language files on disk; does not migrate, create files, or activate services |
| `/eclean config diff` | Compare the running configuration with the candidate configuration on disk; shows changes with old and new values without reloading |
| `/eclean config effective [world]` | View running rules; specifying a world lists that world's switches, distance, and interval overrides and their sources |
| `/eclean reload` | Validate and apply configuration and language files |

On the first upgrade from an older version, EClean validates the old configuration, migrates existing protection rules, disabled worlds, and feature switches to `normal`, and permanently keeps the original files in `config-backup-<timestamp>/`. Missing legacy feature configurations do not automatically enable cleanup; unrecognized fields must be corrected first.

## A complete normal configuration example

The following lists every field supported by `normal`, with default values. You can copy the whole block and edit it as needed; omitted fields use the built-in defaults.

```yaml
global:
  language: zh_cn
  debug: false
  debugCooldownMillis: 1000

cleanup:
  intervalSeconds: 600
  cron: null
  cleanWhenNoPlayers: true
  broadcastWhenNoPlayers: true
  alertEnabled: false
  alertEntityThreshold: 500
  alertCheckIntervalSeconds: 600

drop:
  enabled: true
  disabledWorlds: []
  mode: keep-matching
  protectEnchanted: false
  protectLore: false
  protectWrittenBook: false
  matchers: []
  maxDistance: null
  typeRules: {}

living:
  enabled: true
  disabledWorlds: []
  mode: remove-matching
  settings:
    cleanNamed: false
    cleanLeashed: false
    cleanMounted: false
  protectTamed: true
  protectAllay: true
  matchers: []
  maxDistance: null
  typeRules: {}

chunkDensity:
  enabled: true
  disabledWorlds: []
  protectTamed: true
  protectAllay: true
  settings:
    cleanNamed: false
    cleanLeashed: false
    cleanMounted: false
  alertThreshold: 50
  entityLimits: {}

trashcan:
  enabled: true
  collectFromDropCleanup: true
  clearIntervalSeconds: 600
  stacking:
    enabled: true
    sortByCount: true
    showRemainingTimeInLore: true
  despawnRecovery:
    enabled: false
    disabledWorlds: []
    matchers: []

perWorld:
  worlds: {}

advanced:
  menu:
    primaryColor: "<gold>"
    secondaryColor: "<gray>"
    accentColor: "<yellow>"
  scheduler:
    cleanupTickIntervalTicks: 20
    trashcanTickIntervalTicks: 20
    chunkScanBatchSize: 100
    chunkScanIntervalTicks: 10
  papi:
    enabled: true
  bStats:
    enabled: true
  update:
    enabled: true
```

## Field reference

### global

| Field | Default | Description |
| --- | --- | --- |
| `language` | `zh_cn` | Language used by the console, non-player sources, and players without an available translation; players follow their client language by default |
| `debug` | `false` | Whether to output debug messages; you can also toggle this temporarily with `/eclean debug` |
| `debugCooldownMillis` | `1000` | Time window (milliseconds) for coalescing identical debug messages; must be ≥ 0 |
| `updateCheck` | `true` | Legacy update-check switch, still supported; new configurations should use `advanced.update.enabled` |

### cleanup

| Field | Default | Description |
| --- | --- | --- |
| `intervalSeconds` | `600` | Automatic cleanup interval in seconds; must be ≥ 1; ignored when `cron` is enabled |
| `cron` | `null` | Quartz Cron, for example `0 0 3 * * ?`; `null` or an empty string uses interval scheduling |
| `cleanWhenNoPlayers` | `true` | Whether automatic cleanup still runs when no players are online; setting this to `false` only restricts automatic cleanup, and administrators can still run it manually |
| `broadcastWhenNoPlayers` | `true` | Whether cleanup announcements are still broadcast when no players are online |
| `alertEnabled` | `false` | Whether to enable count alerts per world and entity type |
| `alertEntityThreshold` | `500` | Alert when the count reaches this value; must be ≥ 0; counted separately per world and entity type, and the alert triggers as soon as the threshold is reached |
| `alertCheckIntervalSeconds` | `600` | Check interval for count alerts in seconds; must be ≥ 1 |

### drop

| Field | Default | Description |
| --- | --- | --- |
| `enabled` | `true` | Whether dropped-item cleanup is enabled; when `false`, neither automatic nor manual dropped-item cleanup removes anything |
| `disabledWorlds` | `[]` | Worlds excluded from dropped-item cleanup; regexes matched against the full string |
| `mode` | `keep-matching` | `remove-matching` cleans only matches; `keep-matching` keeps matches and cleans everything else |
| `blacklistMode` | `false` | Legacy field; an explicit `mode` takes precedence; do not use it in new configurations |
| `protectEnchanted` | `false` | Protect enchanted items |
| `protectLore` | `false` | Protect items with lore |
| `protectWrittenBook` | `false` | Protect signed written books and books and quills with content; blank books and quills are still handled by the other rules |
| `matchers` | `[]` | List of regexes matching item types; matched against the full string |
| `maxDistance` | `null` | Only clean dropped items farther than this distance (in blocks) from the nearest player; `null` means no limit |
| `typeRules` | `{}` | Exact overrides per item type; keys are exact type names, and each can set `enabled` and `maxDistance` |

`typeRules` example:

```yaml
drop:
  maxDistance: 8
  typeRules:
    DIAMOND:
      enabled: false
    DIRT:
      maxDistance: 4
```

`DIAMOND` is excluded from dropped-item cleanup; `DIRT` is cleaned only when more than 4 blocks from the nearest player; other types use the global `maxDistance: 8`. `typeRules` `maxDistance` takes precedence over the global distance and `perWorld` distance.

### living

| Field | Default | Description |
| --- | --- | --- |
| `enabled` | `true` | Whether living-entity cleanup is enabled |
| `disabledWorlds` | `[]` | Worlds excluded from living-entity cleanup; regexes matched against the full string |
| `mode` | `remove-matching` | Same as `drop.mode` |
| `blacklistMode` | `true` | Legacy field; an explicit `mode` takes precedence |
| `settings.cleanNamed` | `false` | Whether to clean living entities with custom names |
| `settings.cleanLeashed` | `false` | Whether to clean leashed living entities |
| `settings.cleanMounted` | `false` | Whether to clean living entities that are riding or being ridden |
| `protectTamed` | `true` | Protect tamed living entities |
| `protectAllay` | `true` | Protect allays |
| `matchers` | `[]` | List of regexes matching entity types; matched against the full string |
| `maxDistance` | `null` | Only clean living entities farther than this distance from the nearest player; `null` means no limit |
| `typeRules` | `{}` | Exact overrides per entity type; keys are exact type names, and each can set `enabled` and `maxDistance` |

### chunkDensity

| Field | Default | Description |
| --- | --- | --- |
| `enabled` | `true` | Whether dense chunk cleanup is enabled |
| `disabledWorlds` | `[]` | Worlds excluded from dense chunk cleanup; regexes matched against the full string |
| `protectTamed` | `true` | Protect tamed living entities; this is the density module's own setting and is independent of `living` |
| `protectAllay` | `true` | Protect allays |
| `settings.cleanNamed` | `false` | Whether density rules may clean living entities with custom names |
| `settings.cleanLeashed` | `false` | Whether density rules may clean leashed living entities |
| `settings.cleanMounted` | `false` | Whether density rules may clean living entities that are riding or being ridden |
| `alertThreshold` | `50` | Alert when a single entity type's count in a chunk strictly exceeds this value; the count includes protected entities |
| `entityLimits` | `{}` | Per-chunk, per-entity-type limits; keys are regexes and values are non-negative integers; when empty, no entities are removed |

`chunkDensity` counts and cleans only living entities (not players or dropped items). Protection settings filter first, then `entityLimits` apply: multiple entity types matching the same regex share that limit; overlapping rules run in configuration order, and objects already removed by an earlier rule are not counted again by later rules. The `alertThreshold` count happens before protection filtering, so protected entities are included in the alert count.

### trashcan

| Field | Default | Description |
| --- | --- | --- |
| `enabled` | `true` | Whether the shared trash can is enabled; when disabled, dropped-item cleanup deletes items directly without recovery |
| `collectFromDropCleanup` | `true` | Whether dropped-item cleanup stores items in the trash can; requires `trashcan.enabled` to be `true` as well |
| `clearIntervalSeconds` | `600` | Lifetime in seconds of each aggregated entry; must be ≥ 1; `null` means entries do not expire by time within this process |
| `stacking.enabled` | `true` | Whether identical items are automatically merged into one entry |
| `stacking.sortByCount` | `true` | Whether entries are sorted by count in descending order |
| `stacking.showRemainingTimeInLore` | `true` | Whether to show the remaining lifetime in the entry's lore |
| `despawnRecovery.enabled` | `false` | Whether to recover naturally despawned dropped items; requires `trashcan.enabled` |
| `despawnRecovery.disabledWorlds` | `[]` | Worlds excluded from despawn recovery; regexes matched against the full string |
| `despawnRecovery.matchers` | `[]` | Item type regexes to recover; matched against the full string; when empty, no items are recovered |

The trash can is stored in memory: contents, expiry times, history, and cumulative removal counts do not persist across server restarts. Adding new items to an entry does not extend its expiry time.

### perWorld

| Field | Default | Description |
| --- | --- | --- |
| `worlds.<world>.enabled` | Not set | When `false`, dropped items, living entities, and dense chunk cleanup in that world are excluded from both automatic and manual cleanup, as well as from the automatic schedule |
| `worlds.<world>.intervalSeconds` | Not set | Override the world's automatic cleanup interval in seconds; must be ≥ 1; cannot be combined with `cleanup.cron` |
| `worlds.<world>.dropMaxDistance` | Not set | Override `drop.maxDistance` for that world |
| `worlds.<world>.livingMaxDistance` | Not set | Override `living.maxDistance` for that world |

Keys in `perWorld.worlds` are exact world names, not regexes. Paper / Folia / Purpur use the world folder name, for example `world` or `world_nether`; Fabric / NeoForge use dimension IDs, for example `minecraft:overworld` or `minecraft:the_nether`. Keys containing a colon must be quoted in YAML.

### advanced

| Field | Default | Description |
| --- | --- | --- |
| `menu.primaryColor` | `<gold>` | Menu title color; must be a single MiniMessage color tag |
| `menu.secondaryColor` | `<gray>` | Description text color |
| `menu.accentColor` | `<yellow>` | Action hint color |
| `scheduler.cleanupTickIntervalTicks` | `20` | Cleanup timer check interval in ticks, 1–1200; does not change the actual duration of `intervalSeconds` |
| `scheduler.trashcanTickIntervalTicks` | `20` | Trash can expiry check interval in ticks, 1–1200; does not change the actual expiry time of entries |
| `scheduler.chunkScanBatchSize` | `100` | Maximum number of chunks submitted per batch during a scan, 1–1000 |
| `scheduler.chunkScanIntervalTicks` | `10` | Wait in ticks after the previous batch completes before the next batch is submitted, 1–1200 |
| `papi.enabled` | `true` | Whether to register the PlaceholderAPI expansion; Paper / Folia / Purpur only, and requires PlaceholderAPI to be installed |
| `bStats.enabled` | `true` | Whether bStats metrics reporting is enabled |
| `update.enabled` | `true` | Whether to check for updates; the legacy `global.updateCheck: false` also disables it |

## Modes and matching rules

### The two cleanup modes

| `mode` | `matchers` empty | `matchers` non-empty |
| --- | --- | --- |
| `remove-matching` | Cleans nothing | Cleans only matching objects |
| `keep-matching` | Cleans all unprotected objects | Keeps matching objects and cleans the remaining unprotected objects |

Here, "protection" includes the module's own protection settings: `protectEnchanted`, `protectLore`, `protectWrittenBook`, `protectTamed`, `protectAllay`, `settings.*`, and types with `enabled: false` in `typeRules`.

### How to write regexes

Keys in `matchers`, `disabledWorlds`, and `entityLimits` are Java regexes and are matched against the **full string**, not as a substring. Common patterns:

| Pattern | What it matches |
| --- | --- |
| `DIAMOND` | Only `DIAMOND`, not `DIAMOND_BLOCK` or `DIAMOND_ORE` |
| `DIAMOND.*` | `DIAMOND`, `DIAMOND_BLOCK`, `DIAMOND_ORE`, and so on |
| `ZOMBIE` | Only `ZOMBIE`, not `ZOMBIE_VILLAGER` |
| `ZOMBIE.*` | `ZOMBIE`, `ZOMBIE_VILLAGER`, and so on |
| `.*` | Everything |
| `EXAMPLE:.*` | All modded types in the `EXAMPLE` namespace |
| `world.*` | World names such as `world`, `world_nether`, and `world_the_end` |

- Vanilla type names have no namespace, for example `DIAMOND` and `ZOMBIE`.
- Modded types are uppercase `namespace:path`, for example `EXAMPLE:CUSTOM_MOB`.
- Keys in `typeRules` and `perWorld.worlds` are exact strings, not regexes.
- In YAML, quoting regex keys is recommended, especially when they contain `*`, `?`, `[`, and similar characters, for example `"ZOMBIE.*": 30`.

### Distance limits

`drop.maxDistance` and `living.maxDistance` mean that only objects farther than that distance from the nearest player are cleaned. `null` means no limit. When no players are online, objects are treated as farther than the limit, so they are cleaned. A `maxDistance` in `typeRules` takes precedence over the global value and `perWorld` overrides.

## Common scenarios

### Clean only stone and dirt dropped items

```yaml
drop:
  enabled: true
  mode: remove-matching
  matchers: ["STONE", "DIRT"]
living:
  enabled: false
chunkDensity:
  enabled: false
```

`STONE` does not match `STONE_SLAB`; use `STONE.*` to clean variants as well.

### Clean only zombies (including zombie villagers, etc.)

```yaml
drop:
  enabled: false
chunkDensity:
  enabled: false
living:
  enabled: true
  mode: remove-matching
  matchers: ["ZOMBIE.*"]
```

To clean only regular zombies, use `ZOMBIE`.

### Exclude an entire world from cleanup

```yaml
perWorld:
  worlds:
    world_nether:
      enabled: false
```

Fabric / NeoForge:

```yaml
perWorld:
  worlds:
    "minecraft:the_nether":
      enabled: false
```

You can also exclude a world separately in each module's `disabledWorlds`, for example `drop.disabledWorlds: ["world_nether"]`; however, `perWorld.worlds.<world>.enabled: false` turns off dropped-item, living-entity, and density cleanup for that world at once.

### Change the automatic cleanup interval

```yaml
cleanup:
  intervalSeconds: 1800
  cron: null
```

If `cron` was previously set, change it to `null` first. If a world has an `intervalSeconds` entry under `perWorld`, `cleanup.cron` cannot be enabled at the same time.

### Clean at 3 AM every day

```yaml
cleanup:
  cron: "0 0 3 * * ?"
  intervalSeconds: 600
```

When `cron` is enabled, `intervalSeconds` no longer determines automatic cleanup times. `cron` uses Quartz format, not the five-field Linux crontab format. `intervalSeconds` cannot be set in `perWorld` at the same time; validation fails otherwise.

### Protect named, tamed, leashed, and mounted living entities

```yaml
living:
  protectTamed: true
  protectAllay: true
  settings:
    cleanNamed: false
    cleanLeashed: false
    cleanMounted: false
chunkDensity:
  protectTamed: true
  protectAllay: true
  settings:
    cleanNamed: false
    cleanLeashed: false
    cleanMounted: false
```

`living` and `chunkDensity` each have their own protection settings and do not inherit from each other. Changing one module does not affect the other.

### Clean only dropped items farther from players

```yaml
drop:
  maxDistance: 8
```

Dropped items no more than 8 blocks from the nearest player are not cleaned; only those farther than 8 blocks are. When no players are online, all dropped items are treated as beyond the limit.

### Disable update checks and bStats

```yaml
advanced:
  update:
    enabled: false
  bStats:
    enabled: false
```

The legacy `global.updateCheck: false` still disables update checks; new configurations should use `advanced.update.enabled`.

### Delete dropped items directly without recovery

```yaml
trashcan:
  enabled: false
```

Or keep the trash can but disable dropped-item recovery:

```yaml
trashcan:
  enabled: true
  collectFromDropCleanup: false
```

If either is disabled, dropped-item cleanup deletes items directly instead of sending them to the trash can.

### Trash can entries that do not expire by time

```yaml
trashcan:
  clearIntervalSeconds: null
```

Entries do not expire only within the current server process; they are still all lost on restart.

### Recover naturally despawned dropped items

```yaml
trashcan:
  enabled: true
  despawnRecovery:
    enabled: true
    disabledWorlds: []
    matchers: ["DIAMOND", "DIAMOND.*"]
```

Only matching item types are recovered; when `matchers` is empty, no items are recovered. Only natural despawns are handled, not dropped items picked up by players or removed by cleanup.

### Enable entity count alerts

```yaml
cleanup:
  alertEnabled: true
  alertEntityThreshold: 500
  alertCheckIntervalSeconds: 600
```

Counts are tracked per world and entity type, and online players with the `eclean.alerts` permission are notified when a count reaches the threshold. This is separate from `chunkDensity.alertThreshold`, which counts a single entity type per chunk and only reports in density cleanup results.

### Temporarily disable all cleanup

```yaml
drop:
  enabled: false
living:
  enabled: false
chunkDensity:
  enabled: false
```

Disabling a module also stops manual `/eclean clean ...` commands from removing objects for that module. There is currently no separate switch to disable only automatic cleanup; if you need manual cleanup, do not disable the modules, and note that automatic cleanup still runs on its interval or Cron schedule.

## How to verify changes and recover from mistakes

Recommended order:

1. `/eclean config validate`: checks only the current profile and language files on disk; does not apply changes.
2. `/eclean config diff`: shows which fields differ from the running configuration; does not reload.
3. `/eclean reload`: validates and applies configuration and language files; if it fails, the last valid configuration remains in use.
4. `/eclean config effective [world]`: confirms the running rules, world overrides, and their sources.
5. `/eclean clean --preview`: previews the objects that would actually be cleaned, without removing them, writing history, or changing countdowns.

If the first startup fails to load, automatic and manual cleanup and recovery are paused; fix the files and run `/eclean reload` to resume. Deleting an existing configuration file also produces an error instead of regenerating default rules that could expand the deletion scope.

Before changing broad rules, copy the data directory, or at least the `config/` directory. The `config-backup-<timestamp>/` directory created by an upgrade from an older version is kept permanently; do not keep editing it as a live configuration.

## Language and interface

- Backend servers display command replies, menus, cleanup announcements, and alerts in each player's Minecraft client language; no client mod is required. After changing language, close and reopen any open menu.
- The console, non-player command sources, and players without an available translation use `global.language`, which defaults to `zh_cn`.
- Built-in languages: `zh_cn`, `zh_tw`, `en_us`, `ja_jp`, `ko_kr`, `de_de`, `fr_fr`, `es_es`, `pt_br`, `ru_ru`. Other regional variants of the same language use the corresponding translation, for example `zh_hk` uses Traditional Chinese, `es_mx` uses Spanish, and `en_gb` uses English.
- You can override some messages or add a new language in `lang/<locale>.yml` in the data directory, for example `lang/fr_ca.yml`. Keep placeholders such as `{world}` and MiniMessage tags, then save and run `/eclean reload`. Missing or incompatible entries fall back to the built-in or server language; malformed add-on language files log a warning and are skipped, and existing translation files are not overwritten.
- Entity and item names use Minecraft translations; game IDs and configuration keys are not translated. Trash can search supports vanilla names in the client language, English names, and item IDs; custom names from client resource packs or mods are not included in the vanilla search index.
- Menu colors are controlled by the three color tags under `advanced.menu`; they do not modify item metadata.

## Scheduling, scanning, and other behavior

- Cleanup and statistics scan chunks in batches, with at most 100 chunks per batch by default; after a batch completes, the next batch is submitted after a 10-tick wait. Cleanup skips unloaded chunks and counts them in the result; statistics report collection failure when a chunk unloads or a task fails, keeping the last complete cache.
- When a cleanup module is enabled on Fabric or NeoForge and `cleanup.cleanWhenNoPlayers: true` is set, the empty server keeps running to perform scheduled cleanup; otherwise the `pause-when-empty-seconds` pause setting applies. Incomplete manual cleanup runs to completion first.
- Update checks run for the first time about 20 seconds after startup or enablement, then every 6 hours. Versions are compared using SemVer and may have a `v` prefix; release builds only suggest newer release versions, while prerelease installs may be offered newer prereleases. Failed checks are reported with throttling and never download or install updates automatically.

## Next steps

- Commands, arguments, and menu controls: [Commands and Menus](Commands.md)
- Permission nodes and authorization examples: [Permissions](Permissions.md)
- Show statistics in TAB and scoreboards: [PlaceholderAPI Placeholders](Placeholders.md)
- Unified rules across backend servers: [Centralized Velocity Configuration](Velocity.md)
