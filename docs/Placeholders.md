# PlaceholderAPI Placeholders

[Home](en/index.md) · [Configuration](Configuration.md)

The following placeholders are available on Paper, Folia, and Purpur after installing PlaceholderAPI and enabling `advanced.papi.enabled`. `advanced.papi.enabled` defaults to `true`, so they are usually available as soon as PlaceholderAPI is installed. EClean does not register these placeholders on Velocity, Fabric, or NeoForge.

## How to use

Put placeholders in any text that supports PlaceholderAPI, such as TAB headers and footers, scoreboard plugin line text, or hologram text. The examples below are just text; the exact configuration format is determined by the plugin:

```text
&6Next cleanup: &f%eclean_before_next_formatted%
&7Total entities: &f%eclean_total_entities%
&7Loaded chunks: &f%eclean_total_chunks%
&7Trash items: &f%eclean_trashcan_total%
&7Last drop cleanup: &f%eclean_last_drop%
```

You can test with PlaceholderAPI's built-in parse command, for example:

```text
/papi parse me %eclean_total_entities%
```

## Placeholder list

| Placeholder | Meaning | Notes |
| --- | --- | --- |
| `%eclean_before_next%` / `%eclean_next_clean%` | Seconds until the next scheduled cleanup | Both names are equivalent; with multiple worlds, the nearest one is used |
| `%eclean_before_next_formatted%` / `%eclean_next_clean_formatted%` | Formatted remaining time | Format follows the player's client language; without a player context, the server language is used |
| `%eclean_last_drop%` | Number of entities actually removed by the most recently completed dropped-item cleanup request | Server-wide requests sum across worlds; a stack of dropped items counts as one entity; previews do not update it |
| `%eclean_last_living%` | Number of entities actually removed by the most recently completed living-entity cleanup request | Server-wide requests sum across worlds; previews do not update it |
| `%eclean_last_chunk%` | Number of entities actually removed by the most recently completed density cleanup request or dense entity menu action | Server-wide requests sum across worlds; previews do not update it |
| `%eclean_trashcan_countdown%` | Seconds until the earliest-expiring entry expires | 0 when the trash can is empty or all entries have no timed expiry |
| `%eclean_trashcan_countdown_formatted%` | Formatted trash can countdown | Format follows the player's client language |
| `%eclean_trashcan_entries%` | Number of trash can entries | Number of merged entries, not the total item count |
| `%eclean_trashcan_total%` | Total number of items in the trash can | Sum of all item counts in merged entries |
| `%eclean_total_entities%` | Total entities on the server | From the cache of loaded chunks |
| `%eclean_total_chunks%` | Total loaded chunks on the server | From the cache of loaded chunks |
| `%eclean_world_<world>_entities%` | Total entities in the specified world | World names are case-sensitive; returns nothing when that world has no cache |
| `%eclean_last_clean_time%` | End time of the most recent execution with an audit record | Format `yyyy-MM-dd HH:mm:ss`; returns nothing when there is no record; may be a zero-removal or failed record |
| `%eclean_last_removal_time%` | Time of the most recent actual entity removal | Same format; returns nothing when there is no removal record |
| `%eclean_total_removed_entities%` | Cumulative entities actually removed in this process | Does not include item counts from clearing the trash can; resets on restart |
| `%eclean_history_count%` | Number of history records currently retained | At most 100; resets on restart |

## Counting rules and refresh

- `total_entities`, `total_chunks`, and `world_*_entities` come from the statistics cache of loaded chunks and refresh every 10 seconds; totals are 0 until the first scan completes. Placeholder requests do not trigger world scans or load chunks.
- World names preserve case; the world name in `%eclean_world_<world>_entities%` must match the world name on the server.
- If statistics encounter a chunk unload or a task failure, collection failure is reported and the last complete cache is kept.
- `last_drop`, `last_living`, and `last_chunk` update after an actual cleanup completes; previews do not update them. Values for server-wide cleanup requests are the sum across worlds.
- Trash can entry count, total items, and countdown come from the trash can currently in memory; adding new items does not extend the expiry time of existing entries.
- History and cumulative removal counts reset on restart; at most 100 history records are retained.
- `last_clean_time` and `last_removal_time` use the server's local time zone, in the fixed format `yyyy-MM-dd HH:mm:ss`.

## Time and language

Formatted durations (`*_formatted` and the trash can countdown) prefer the client language of the online player the placeholder belongs to; without a player context or a matching language, the server's configured language is used. Trash can expiry is calculated per entry; adding new items does not extend the expiry time of existing entries.

Trash can contents, history, and cumulative removal counts reset after a server restart. `last_clean_time` and `last_removal_time` also come from in-memory history and are empty after a restart.

## Troubleshooting missing values or zeros

1. Confirm the platform is Paper, Folia, or Purpur; Velocity, Fabric, and NeoForge do not register these placeholders.
2. Confirm PlaceholderAPI is installed and enabled on the server and that EClean's expansion is registered.
3. Check whether `advanced.papi.enabled` is `true`; if it was manually set to `false`, set it back and run `/eclean reload`.
4. Check the placeholder spelling, including the `%eclean_` prefix and trailing `%`. Test one individually with `/papi parse me <placeholder>`.
5. `total_entities` and `total_chunks` are 0 until the first scan completes; wait a moment after startup before checking.
6. `world_<world>_entities` returns nothing when the world is not found; confirm the world name's case is correct.
7. Empty or 0 history, cumulative removal counts, and recent times after a restart are expected; trash can contents also do not persist across restarts.
8. If `last_drop`, `last_living`, or `last_chunk` is 0, first confirm the corresponding module is enabled, the world is not excluded, and a real cleanup ran rather than `--preview`.

## Next steps

- Commands and menus: [Commands and Menus](Commands.md)
- Configuration fields and complete examples: [Configuration](Configuration.md)
- Permission nodes: [Permissions](Permissions.md)
