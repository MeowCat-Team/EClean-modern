# Permissions

[Home](en/index.md) · [Commands and Menus](Commands.md)

EClean registers a separate permission for each command and action, all granted to OPs by default. `eclean.admin` is a legacy-compatible all-in-one administrative permission that grants every capability; `eclean.trash` is equivalent to opening the trash can.

## Two common pitfalls

**1. You cannot grant "preview" without "execute"**

`--preview` requires two permissions: the permission for the cleanup target plus `eclean.command.clean.preview`. However, the same target permission also allows running a real cleanup directly. For example, granting both `eclean.command.clean.all` and `eclean.command.clean.preview` lets the player preview and also run `/eclean clean` directly.

If you do not want someone to run cleanup, do not grant the cleanup target permission; that also prevents them from using `--preview`.

**2. A parent permission does not necessarily include every child permission**

| Parent permission | Grants | Does not grant |
| --- | --- | --- |
| `eclean.command.clean` | `clean.all`, `clean.entity`, `clean.drop`, `clean.chunk` | `clean.preview`, `clean.trash` |
| `eclean.command.stats` | `stats.self`, `stats.world`, `stats.gui` | — |
| `eclean.command.status` | `status.world`, `status.all` | — |
| `eclean.command.entity` | `entity.self`, `entity.world`, `entity.chunk` | — |
| `eclean.command.top` | `top.entity`, `top.chunk` | — |
| `eclean.command.trash` | `trash.open`, `trash.stats` | — |
| `eclean.command.show` | Open the dense entity menu | `show.teleport`, `show.clean` |

`stats gui <world>` requires both `stats.gui` and `stats.world` when viewing another world.

## Granting permissions to non-OPs (LuckPerms example)

The commands below use LuckPerms as an example; other permission plugins use the same permission nodes with different command syntax. Replace the group names with your own.

### Read-only inspector group

Can view statistics, status, rankings, entity distribution, cleanup history, and the dense entity menu, but cannot run cleanup, teleport, or delete:

```text
/lp group inspector permission set eclean.command.stats.self true
/lp group inspector permission set eclean.command.stats.world true
/lp group inspector permission set eclean.command.stats.gui true
/lp group inspector permission set eclean.command.status.world true
/lp group inspector permission set eclean.command.status.all true
/lp group inspector permission set eclean.command.entity.self true
/lp group inspector permission set eclean.command.entity.world true
/lp group inspector permission set eclean.command.entity.chunk true
/lp group inspector permission set eclean.command.top.entity true
/lp group inspector permission set eclean.command.top.chunk true
/lp group inspector permission set eclean.command.show true
/lp group inspector permission set eclean.command.history true
```

`show` only allows opening the dense entity menu; teleport and delete actions in the menu separately require `show.teleport` and `show.clean`, which are not granted here.

### On-duty moderator group

Can preview and run cleanup, and view history and statistics:

```text
/lp group moderator permission set eclean.command.clean.all true
/lp group moderator permission set eclean.command.clean.preview true
/lp group moderator permission set eclean.command.history true
/lp group moderator permission set eclean.command.stats.self true
/lp group moderator permission set eclean.command.stats.world true
/lp group moderator permission set eclean.command.stats.gui true
```

Note: this group can actually run `/eclean clean`, not just preview. To allow only one kind of cleanup, replace `clean.all` with the corresponding `clean.drop`, `clean.entity`, or `clean.chunk`.

### Trash can helper group

```text
/lp group helper permission set eclean.command.trash.open true
/lp group helper permission set eclean.command.trash.stats true
/lp group helper permission set eclean.alerts true
```

To allow clearing the trash can, also grant `eclean.command.clean.trash` separately.

### Administrator group

```text
/lp group admin permission set eclean.admin true
```

Alternatively, use OP directly. `eclean.admin` grants every EClean capability.

After granting permissions, have the player type `/eclean`; the completion list shows only commands they are allowed to use. You can also use your permission plugin's check command to confirm the nodes are in effect.

## Permission node reference

### Cleanup

| Permission node | Allows |
| --- | --- |
| `eclean.command.clean` | Parent permission: grants execution of `all`, `entity`, `drop`, and `chunk`; excludes `preview` and `clean.trash` |
| `eclean.command.clean.all` | Run a full cleanup, including `/eclean clean` and `/eclean clean all ...` |
| `eclean.command.clean.entity` | Run living-entity cleanup |
| `eclean.command.clean.drop` | Run dropped-item cleanup |
| `eclean.command.clean.chunk` | Run dense entity cleanup |
| `eclean.command.clean.preview` | Use `--preview`; also requires the permission for the cleanup target |
| `eclean.command.clean.trash` | Clear the shared trash can |

### Configuration and maintenance

| Permission node | Allows |
| --- | --- |
| `eclean.command.config` | View, validate, and compare configuration, and switch profiles |
| `eclean.command.reload` | Reload configuration and language files |
| `eclean.command.debug` | Toggle debug messages |

### Statistics and queries

| Permission node | Allows |
| --- | --- |
| `eclean.command.stats` | Parent permission: grants `stats.self`, `stats.world`, and `stats.gui` |
| `eclean.command.stats.self` | View statistics for the current world |
| `eclean.command.stats.world` | View statistics for a specified world; also required for `stats gui <world>` when viewing another world |
| `eclean.command.stats.gui` | Open the statistics menu |
| `eclean.command.status.world` | View status for a specified world |
| `eclean.command.status.all` | View server-wide status |
| `eclean.command.entity.self` | Query entity distribution in the current world |
| `eclean.command.entity.world` | Query entity distribution in a specified world |
| `eclean.command.entity.chunk` | Query entity details in a specified chunk |
| `eclean.command.players` | View online player coordinates |
| `eclean.command.top.entity` | View entity type rankings |
| `eclean.command.top.chunk` | View chunk rankings |
| `eclean.command.history` | View cleanup history |

### Menus, teleport, and trash can

| Permission node | Allows |
| --- | --- |
| `eclean.command.show` | Open the dense entity statistics menu |
| `eclean.command.show.teleport` | Teleport from the dense entity menu |
| `eclean.command.show.clean` | Delete entities from the dense entity menu |
| `eclean.command.teleport` | Teleport with `/eclean tp` |
| `eclean.command.trash` | Parent permission: grants `trash.open` and `trash.stats` |
| `eclean.command.trash.open` | Open the shared trash can; legacy alias `eclean.trash` |
| `eclean.command.trash.stats` | View trash can statistics |
| `eclean.trash` | Legacy compatibility permission, equivalent to `eclean.command.trash.open` |
| `eclean.alerts` | Receive automatic plugin notifications (entity count alerts and density alerts) |

### Other

| Permission node | Allows |
| --- | --- |
| `eclean.admin` | Legacy-compatible all-in-one administrative permission that grants every capability |
| `eclean.network.config` | Use Velocity proxy configuration commands; the proxy console is always allowed |

Legacy aliases remain supported, such as `eclean.clean.*`, `eclean.stats`, and `eclean.history`; for new configurations, use only the canonical nodes in the table above.

## Platform differences

- **Paper / Folia**: Uses standard Bukkit permissions. When a permission plugin explicitly revokes a capability (including its parent permission or a compatibility alias), the denial takes precedence over grants from other aliases, parent permissions, or `eclean.admin`; the default denial for unauthorized non-OP players does not prevent granting a leaf permission individually.
- **Fabric**: Requires OP level 2 by default; native permission identifiers convert the first dot to a colon, for example `eclean:command.clean.all` and `eclean:admin`, and compatibility aliases are converted the same way.
- **NeoForge**: Registers dot-separated permission nodes with the native PermissionAPI. The default handler supports OP level 2 as well as grants from parent nodes, compatibility aliases, and `eclean.admin`. For custom permission handlers, the boolean returned for the current capability is final; EClean does not bypass a `false` through its own fallback. On 26.3 / 26.4, set `permissionHandler` in `config/neoforge-synced.toml`; on 26.1.2 / 26.2, set it in `<world directory>/serverconfig/neoforge-server.toml`.
- **Velocity**: `eclean.network.config` allows use of proxy configuration commands; backend permissions do not grant proxy permissions.

## Troubleshooting permissions that do not take effect

1. Confirm the platform syntax for the permission node: Paper / NeoForge use dot-separated nodes, Fabric uses the colon form, and Velocity uses proxy permissions.
2. Confirm the permission is not explicitly revoked (on Paper / Fabric, denial takes precedence over other grants).
3. Check for missing additional permissions: `--preview` requires `clean.preview`; a cross-world statistics menu requires `stats.gui` + `stats.world`; menu teleport and delete require `show.teleport` / `show.clean`.
4. If you granted a parent permission, confirm it actually includes the target child permission; for example, `eclean.command.clean` does not include `clean.preview`.
5. After changing permissions in your permission plugin, confirm the changes are saved and have the player check again; verify with the `/eclean` completion list or your permission plugin's check command.
6. When using a custom permission handler on NeoForge, confirm it returns `true` for the capability rather than only returning the parent node's result.

## Next steps

- Commands and arguments: [Commands and Menus](Commands.md)
- Configuration fields and examples: [Configuration](Configuration.md)
- Placeholders: [PlaceholderAPI Placeholders](Placeholders.md)
