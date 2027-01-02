# Changelog

[Home](../README.md) · English | [简体中文](Changelog-zh.md)

All notable changes to this project will be documented in this file.

The format is based on [Keep a Changelog](https://keepachangelog.com/en/1.1.0/),
and this project adheres to [Semantic Versioning](https://semver.org/spec/v2.0.0.html).

## Unreleased

- **Cross-version server mods**: Fabric and NeoForge each use one server JAR across their listed Minecraft versions. Install only the JAR for your loader; Fabric still needs the matching Fabric API. The Paper/Folia/Purpur/Velocity Universal package is unchanged.

## 0.4.0

**Universal JAR · Minecraft 1.21.5–26.4**

- **Staged configuration rollout**: send reviewed rules to selected Velocity backends without editing the server allowlist. Promote the frozen candidate manually only after every canary reports that it applied the staged revision. A rejection or missing report blocks promotion.
- **Scoped rollback and audit**: restore the rules on only the servers touched by the rollout. Each stage records its operator, targets, and changed fields. See the [Velocity rollout guide](https://github.com/MeowCat-Team/EClean-modern/blob/v0.4.0/docs/Velocity.md#staged-rollout).
- **Upgrade**: back up the proxy's `plugins/eclean/config-sync/state.json` and keep existing configs when replacing the old JAR. The new proxy reads Beta archives; older plugins cannot read archives written by 0.4.0.
- **Downloads**: Paper, Folia, Purpur, and Velocity share one Java 25 Universal download. Fabric and NeoForge still use separate JARs for Minecraft `26.1.2`, `26.2`, `26.3`, and `26.4`.

## 0.4.0-beta.3

**Universal JAR · Minecraft 1.21.5–26.4**

- Install the same Java 25 plugin JAR on Paper, Folia, and Purpur backends and on Velocity 4.4.2. All 30 available official server combinations passed live status forwarding and configuration sync checks.
- Official builds are unavailable for Paper `26.1`; Folia `1.21.7`, `1.21.9`, `1.21.10`, `26.1`, `26.1.1`, and `26.4`; and Purpur `26.1` and `26.1.1`. Velocity forwards server-list status from vanilla `26.1`, but there is no official `26.1` backend build that can load EClean.
- Modrinth has one Universal download for the overall `1.21.5–26.4` range. See the platform build exceptions above. Fabric and NeoForge still use separate JARs per Minecraft version.

## 0.4.0-beta.2

- **Universal Java 25 plugin**: `EClean-Modern-0.4.0-beta.2-universal.jar` replaces the separate Paper and Velocity JARs. Install the same file on Paper, Folia, and Purpur backends and on the Velocity proxy. Velocity only manages rules; cleanup still happens on the backends.
- **Upgrading**: Stop each backend or proxy and remove its old EClean JAR before installing the replacement. Keep existing configuration and data. Fabric and NeoForge still use separate JARs for each Minecraft version.

## 0.4.0-beta.1

- **Velocity configuration sync**: review, publish and roll back backend cleanup rules from the proxy, with allowlists, denylists and group overrides. Backends pull without requiring players online.
- **Deployment note**: install matching beta builds on Velocity and its backends, and start with a small allowlist of noncritical servers. Exclusion, proxy downtime or a changed publisher identity leaves the last valid policy in place; it does not revert to local rules automatically.

## 0.3.9

### Added

- **Minecraft 26.4**: add Fabric and NeoForge (Beta) server builds. Older variants remain available. Fabric requires Loader 0.20.1 or newer and Fabric API for your Minecraft version.
- **Paper**: extend the tested range to 1.21.5–26.4. The tested 26.4 build is 65 (Alpha).
- **Player languages**: commands, menus, and announcements follow each player's Minecraft language, with 10 bundled translations. The console keeps the configured server language.

### Fixed

- **Trash-can search**: search in a private screen instead of chat. Find vanilla items by name in your Minecraft language, by English name, or by item ID. Select a spelling suggestion if needed, or press Esc to leave. Paper 1.21.5–1.21.6 use a private anvil for input.

## 0.3.8

### Fixed

- **Moonrise compatibility**: query entities through the active native spatial index instead of vanilla's `entityManager`, which Moonrise replaces. Preserve chunk ownership, unloaded-chunk checks, and entities above or below build height.

### Changed

- **Runtime dependencies**: Fabric and NeoForge use their native lifecycle, command, tick, and player events. EClean no longer requires Architectury API on any supported game version; the Architectury multi-module build remains. Fabric still requires Fabric API.
- **Compatibility verification**: add checksum-pinned Moonrise `1.1.2+151ce65` real-server tests for both loaders on 26.2, alongside the existing six mod and eleven Paper server profiles. Update installation guides and Modrinth release dependencies.

## 0.3.7

### Added

- **Minecraft 26.3**: add separate Fabric and NeoForge server artifacts, using Fabric API `0.162.0+26.3`, Architectury API `22.0.5`, and NeoForge `26.3.0.66-beta`. Preserve the existing 26.1.2 and 26.2 variants.
- **Paper 26.3**: extend the tested compatibility range to 1.21.5–26.3 with checksum-pinned Paper build 169 (Beta), while retaining the existing compile API and minimum `api-version`.

### Changed

- **Build and release**: verify all six mod combinations and eleven Paper builds; publish one Paper/Folia artifact and six mod artifacts with matching dependencies and version names.
- **Beta channels**: explicitly opt in to the pinned Paper 26.3 Beta test and mark the NeoForge 26.3 Modrinth variant as Beta.
- **26.3 verification**: adapt registry test initialization and server command-output checks; document NeoForge's new permission-handler configuration path.

## 0.3.6

### Added

- **NeoForge 26.1.2 and 26.2**: provide dedicated server artifacts with the same native commands, loaded-chunk cleanup, statistics, item recovery, menus, reloads, temporary teleports, and update checks as Fabric.
- **NeoForge permissions**: integrate with the native PermissionAPI, register canonical nodes and compatibility aliases, and respect the selected handler's final boolean decisions.
- **NeoForge item expiry**: recover items through the native expiration event, respecting custom item lifespans and extensions from other mods. Real-server checks cover both early expiration and delayed recovery after a longer lifespan.
- **Mod platform verification**: use one real-server smoke suite for both loaders and both game versions, verify the packaged mod and matching Architectury API, and include all four mod artifacts in the manual Release workflow and separate Modrinth versions.

### Changed

- **Architectury modules**: organize the project into `common`, `paper`, `mod-common`, `fabric`, and `neoforge`. Both mod loaders share the native server implementation under `org.meowcat.eclean.mod`; loader entrypoints remain in their own packages.
- **Development branch**: use `architectury` as the default branch and the target of CI, release, and version-name maintenance workflows.

### Upgrade notes

- Fabric and NeoForge now require the Architectury API JAR matching the server's game version. Fabric still requires Fabric API. Install these dependencies on the server; vanilla clients can continue to connect.

## 0.3.5

### Changed

- **Release names**: use matching platform and Minecraft version suffixes for Paper/Folia and Fabric releases on Modrinth, with consistent version, platform, and game version display names.
- **Package namespace**: move source packages, plugin entrypoints, Fabric Mixins, and bundled library namespaces to `org.meowcat.eclean`.
- **Paper compatibility**: verify the same Java 25 plugin on ten Paper versions from 1.21.5 to 26.2, lower `api-version` to the verified minimum, and use the tested game list for CI and Modrinth metadata. Historical Alpha builds are identified in the compatibility guide.
- **Fabric documentation**: remove the obsolete scaffold READMEs; the current bilingual guides remain under `docs/`.

## 0.3.4

### Added

- **Fabric 26.1.2 and 26.2**: complete server adapters, commands, loaded-chunk cleanup and statistics, transactional configuration reloads, native item recovery, vanilla-client menus, permission checks, temporary teleports, update checks, and per-version artifacts. CI builds both targets and releases publish each to Modrinth with Fabric API dependency metadata.

## 0.3.3

### Added

- **Modrinth publishing**: publish the GitHub Release artifact and changelog to Modrinth in a separately retryable job, using the pinned Paper API's Minecraft version and Paper/Folia loader metadata. Requires the `MODRINTH_TOKEN` Actions secret.

### Changed

- **Messages and translations**: rewrite English and Simplified Chinese command help, menus, cleanup results, and configuration diagnostics with matching meanings, controls, and formatting. Refresh unchanged previous defaults in both languages on reload while preserving custom translations.

## 0.3.2

### Changed

- **Shared platform logic**: move more configuration lifecycle, command routing, cleanup orchestration and auditing, world statistics, alerts, and trash-can services into `common` for reuse by future platform adapters. Paper retains platform operations and UI interactions; superseded entry points and wrappers have been removed.
- **Update checks**: move GitHub release requests and parsing, version selection, notice deduplication, and failure throttling into `common`. Paper retains the existing asynchronous schedule and console messages.
- **Menu themes**: move menu color-tag substitution into `common` while keeping the existing theme settings.

## 0.3.1

### Changed

- **Trash-can layout**: center category, sort, and search controls in a symmetrical footer. Page buttons remain visible when disabled, show the current page in their tooltips, and use a consistent icon size. Empty results now include guidance, and filtering and deposit controls have clearer descriptions.
- **Menu styling**: use consistent footers across trash, statistics, and density menus, remove default italics from menu controls, and match cleanup confirmation colors to their actions.
- **Cleanup summaries**: manual and scheduled cleanup share the same colored format. Worlds due in the same scheduled batch produce one combined summary; partial results include failure counts and a history command hint. Previews show their selected counts without broadcasting a real cleanup result.
- **Language upgrades**: refresh unchanged older default menu titles and cleanup messages automatically while preserving customized translations. English and Simplified Chinese are both updated.
- **Update diagnostics**: identify GitHub API rate limits explicitly in the configured language and retain automatic retries.

### Fixed

- **Statistics during chunk unloading**: skip chunks unloaded after discovery without reloading them, aborting later scan batches, or printing exception stacks. Genuine collection failures remain failures, and a query for an unloaded chunk is reported as unavailable.
- **Countdown announcements**: prevent duplicate cleanup-start messages during the final fractional second and repeated countdown messages when polling more than once per second.

## 0.3.0

### Added

- **Configuration profiles and diagnostics**: independent `normal` and `dev` profiles, `/eclean config profile <normal|dev>`, read-only `config validate` and `config diff`, and `config effective [world]` to show active defaults and world overrides with their sources.
- **Explicit matching modes**: `drop.mode` and `living.mode` accept `remove-matching` or `keep-matching`. Density cleanup has independent `protectTamed` and `protectAllay` options, both enabled by default.
- **Scoped commands**: `/eclean clean all <world> [--preview]`, `--preview` anywhere after `clean`, and `/eclean trash open`.
- **Cleanup audit details**: source, actor, world/scope, configuration revision, duration, actual removals, failed removals, skipped chunks, and interrupted execution. Concurrent requests sharing one execution produce one record; previews produce none.
- **PlaceholderAPI counters**: `%eclean_total_removed_entities%` and `%eclean_last_removal_time%` expose process-lifetime actual entity removals and the latest removal time.

### Fixed

- **Cleanup boundaries**: automatic cleanup, manual commands, previews, and density-menu cleanup respect module switches, disabled worlds, per-world switches, and applicable protection rules. Previews no longer update history, counts, or timers, recover items, or broadcast cleanup results.
- **Item recovery**: preserve stack amounts, custom names, lore, enchantments, and persistent metadata. Failed recovery retains the source; failed source removal rolls back the pending store transfer. Genuine lore is no longer stripped by matching translated display text.
- **Menu interactions**: block unsafe drag/click transfers and invalid slot mappings; handle pagination, expiry, and custom stack limits. Search sessions survive inventory closure, support cancellation and timeout, and keep search input out of public chat.
- **Density-menu deletion**: show a scoped preview and require confirmation within 30 seconds. Execution rechecks configuration and protections and only considers entities present in the preview; repeated confirmation cannot submit twice.
- **Permissions and teleport results**: preserve explicit permission denials, recheck menu access, and require world-statistics permission for cross-world statistics menus. Teleports report the actual asynchronous outcome, reject non-finite/out-of-range coordinates, and start temporary-return timers only after success.
- **Scheduling and statistics**: access chunks on their owning regions, avoid loading unloaded chunks, scan in bounded batches, and complete pending operations on cancellation or scheduling failure. Failed statistics scans no longer publish partial caches; empty loaded chunks are included.
- **Configuration reloads**: reject malformed or unknown fields, invalid ranges, regexes, and Cron expressions; retain the previous configuration on reload failure. Validate legacy configuration before migration and preserve backups. Configuration, profile, and language are published together, and configured services are reapplied on reload.
- **Messages and translations**: escape ordinary message arguments, avoid recursive placeholder substitution, and construct click actions as components. Missing translations or incompatible custom placeholders fall back per key. Localize durations, display Minecraft entity names with exact IDs, and correct ambiguous help/menu text.

- **Version metadata**: PlaceholderAPI reports the plugin's release version, and incremental builds refresh the version embedded in `plugin.yml`.

### Changed

- **Command syntax**: `top` now uses fixed positions: `/eclean top <entity|chunk> [amount] [world]`. Specifying a world requires an amount from 1 to 100; `/eclean top entity 10 123` queries the world named `123`. Unknown worlds report an error.
- **Cleanup counters**: `last_drop`, `last_living`, and `last_chunk` describe the most recently completed corresponding cleanup request; server-wide requests sum their world results. One dropped stack counts as one entity. Trash-can totals and trash-clear audit counts use item amounts.
- **History semantics**: keep the latest 100 records. `history_count` is the retained record count, `last_clean_time` is the latest recorded execution end, including zero-removal or failed executions, and `last_removal_time` only advances after actual entity removal.
- **Update checks**: use SemVer precedence, ignore draft releases, keep stable installations on stable releases, deduplicate update notices, and throttle failure messages. `advanced.update.enabled` is the recommended switch; legacy `global.updateCheck: false` still disables checking.
- **Internal structure**: separate platform-independent code into `common` and the server implementation into `paper`, share command/permission definitions, inject adapter dependencies explicitly, and remove superseded cleanup planners and helpers.
- **Build reproducibility**: require JDK 25, pin Paper API to `26.1.2.build.74-stable`, commit Gradle dependency locks and SHA-256 verification metadata, verify the wrapper download, and pin CI Actions to commits.
- **Documentation**: English is now the default for the project overview and complete usage guides, with Simplified Chinese available from every page.

### Upgrade notes

- The root `config.yml` must explicitly select `profile: normal` or `profile: dev`. Profiles do not inherit from each other; switching profiles replaces the complete rule set. Back up existing configuration and review `config validate`, `config diff`, and `config effective` before applying changes.
- Explicit `mode` takes precedence over legacy `blacklistMode`. An empty matcher list removes nothing with `remove-matching` and selects all unprotected candidates with `keep-matching`. Density cleanup now protects tamed mobs and allays by default.
- Cross-world statistics menus require both `eclean.command.stats.gui` and `eclean.command.stats.world`. Configuration diagnostics and profile switching require `eclean.command.config`.
- Trash-can contents, cleanup history/cumulative counters, and temporary-return locations remain in memory and do not survive restart. Adding items to an existing trash entry does not extend its expiry.
- Replace the plugin with a full server shutdown; Folia hot unloading is unsupported.

## 0.2.9

### Added
- **i18n language system**: flat-key language files (`lang/zh_cn.yml`, `lang/en_us.yml`), auto-merge missing keys, configurable language in `config.yml`.
- **Cron cleanup scheduling**: `cleanup.yml` supports `cron` expressions while keeping `intervalSeconds`.
- **Cleanup rules refinement**: distance-to-player filtering, per-entity-type rules, and per-world distance overrides.
- **Trash can enhancements**: category filter, search (via chat), and sort options (count/name/time).
- **More PlaceholderAPI variables**: last clean time, next clean time, trash-can entries/total, cleanup history count.
- **Debug rate limiting**: repeated debug messages are merged within a configurable cooldown.

## 0.2.8

### Changed
- **bStats**: switched to the registered plugin ID so usage data is recorded on the project's own bStats dashboard.

## 0.2.7

### Added
- **Server-wide status**: `/eclean status all` shows entity/chunk statistics for every world.
- **Single-world status**: `/eclean status <world>` shows one world's status.
- **Cleanup history**: `/eclean history` shows recent cleanup records.
- **Top lists**: `/eclean top entity` and `/eclean top chunk` show the busiest entity types/chunks.
- **Stats GUI**: `/eclean stats gui [world]` opens a clickable statistics menu.
- **New PlaceholderAPI variables**: total entities, total chunks, and per-world entity counts.
- **Entity threshold alerts**: optional periodic alerts when a world/entity type exceeds a configured count.

### Changed
- Updated dependencies and removed unused Maven repositories.

## 0.2.6

### Added
- **Stats detail view**: entity types in `/eclean stats` are now clickable to show per-chunk distribution.
- **Chunk entity list**: chunk rows in `/eclean entity` are clickable to list the entities in that chunk.
- **Click-to-teleport**: entity coordinates in chat are clickable and teleport the admin directly to that position.

### Fixed
- **Fixed number-key exploit in trash can**: unhandled clicks such as hotbar number keys can no longer take the display item without deducting from the store.
- **Fixed trash-can lore leaking onto taken items**: plugin-generated lore is cleaned when items are deposited.
- **Fixed expired-entry window**: adding to or taking from an expired entry is no longer possible.
- **Fixed wrong-entry deduction when stacking is disabled**: taking now deducts from the exact clicked entry.
- **Fixed menu listener leaks and Folia thread-safety issues** in `MenuManager`.
- **Fixed remaining-time lore not refreshing** while the trash-can menu is open.
- **Fixed pager staying on an empty page** after entries shrink.

## 0.2.5

### Fixed
- **Fixed trash-can item duplication**: items are now deducted from the store before being given to the player, so stale menus, concurrent players, or expired entries can no longer create extra items.
- **Fixed other open trash-can menus showing stale counts**: all open menus are refreshed after taking items.
- Added tests to ensure taking never removes more than available and display lore never leaks into the stored/taken item.

## 0.2.4

### Changed
- **Removed the global `RuntimeServices` singleton**: services are now a plain class owned by the plugin instance and accessed through `EClean.services` / `PL.services`.
- All command, cleanup, config, listener, menu, and PAPI code now use the plugin-owned services container.

## 0.2.3

### Changed
- **Unified menu lifecycle**: all open menus are now tracked by `MenuManager` and cleaned up on close, quit, and plugin disable.
- Reused the update-check `HttpClient` instead of creating a new one each check.
- Dense-chunk alerts now parse each message once before sending to all admins.
- Trash-can item storage reads config values outside the write lock.
- Reused a single MiniMessage regex for stripping tags.
- Removed leftover dead legacy tests.

## 0.2.2

### Fixed
- **Chunk cleanup preview now matches real cleanup**: the dry-run count no longer shows the total number of dense entities; it shows how many would actually be removed.
- **Stats/entity/players commands now require the admin permission**, matching the plugin's permission design.
- **Async callbacks are consistent for empty worlds/chunks**: chunk scanning now calls back on the global scheduler just like drop and living cleanup.

### Changed
- Optimized dense-chunk checks by grouping entities by type before applying limits.
- Avoided unnecessary menu refresh scheduling when no trash-can menu is open.
- Menus only rebuild item stacks when the item actually needs updating.
- Reused a single MiniMessage instance instead of creating it repeatedly.

## 0.2.1

### Changed
- **Big internal cleanup and refactor** — no player-facing behavior changed.
- Removed dead code and duplicate classes.
- Split the command handling into smaller files so it is easier to maintain.
- Unified repeated logic across drop/living cleanup, world planning, pager buttons, cleanup announcements, and scheduler gateways.
- Moved hardcoded command messages into `lang.yml`.
- Updated the Gradle wrapper.
- Cleaned up disabled/dead tests.

## 0.2.0

### Added
- **Trash can item stacking**: identical items are merged into one slot automatically. One slot shows one item type with its total count (e.g., Dirt × 2345). No capacity limit — you can store as many as you want.
- **Per-item countdown**: each item type has its own lifetime and disappears on its own when it expires, without affecting other items. The remaining time is shown right in the item description.
- **New stats command**: `/eclean trash stats` (admin only) shows every item type in the trash can with its count and remaining time.
- **New config options**: `trashcan.yml` gains three commented options — stacking on/off, sorting, and showing the remaining time.

### Changed
- The trash can is no longer limited to 54 slots × 64 items each — capacity is unlimited.
- The whole bin is no longer cleared on a fixed timer; each item type now expires on its own.
- The item description now shows the total count (can exceed 64) and the remaining time.

### Removed
- Removed the capacity limit setting (capacity is unlimited now; the old setting in existing config files is ignored automatically).
- Removed the server-wide "bin will be cleared soon" reminder messages.

## 0.1.9

### Fixed
- **Fixed several problems with the automatic language file upgrade**: quoted text, reset marks, and multi-line text could be converted wrongly when switching from old color codes to the new text format — all handled correctly now.
- **Fixed the upgrade continuing after a backup failure**: the upgrade now stops if the old file cannot be backed up, so the original file is never lost.
- **Fixed the plugin failing to start when the language file is damaged**: it now falls back to the built-in default file automatically.
- Removed duplicate code.

## 0.1.8

### Fixed
- **Fixed identical items not merging** in the trash can — each one took its own slot.
- **Fixed items taken from the trash can carrying leftover information** (strange description lines).
- **Fixed item description text showing format tags literally** instead of formatting.
- **Fixed possible item loss** when the server handles multiple regions at the same time.
- **Fixed the countdown staying visible after the feature is disabled**.
- **Fixed memory usage growing** when opening and closing the trash can repeatedly.
- **Fixed the inventory display getting out of sync** when putting items in from the player's backpack.
- **Fixed duplicate reminder messages** with multiple worlds — countdown and cleanup announcements are no longer sent several times.
- **Fixed commands not working on some servers**.
- **Fixed color codes not showing**: old color codes displayed as garbage text on new servers; everything now uses the new text format.
- **Fixed the language file being read incompletely or coming up empty**.

### Changed
- **Rewrote the plugin's base structure** — no longer relies on the old plugin framework.
- **Rewrote the trash can feature**: the menu is now chest-style, and items stay in the bin after closing and reopening the menu.
- **Default cleanup interval changed from 6000 s (100 min) to 600 s (10 min)**.
- **The "bin cleared" notice is now sent to admins only**.
- **Faster config reload**: only the changed parts are reloaded.

### Added
- **Capacity limit setting** for the trash can: configure how many slots it holds; new items are discarded when full (removed in a later version).
- Added automated tests to keep the feature stable.

## 0.1.7

### Changed
- **Rewrote the menu framework** — no longer relies on the old plugin framework.
- **Rewrote the countdown variable display**.
- **Rewrote language file loading**.
- Greatly reduced dependency on the old plugin framework.

## 0.1.6

### Added
- **Automatic text color upgrade**: old color codes are converted to the new text format on first startup.
- **Preview mode**: `/ecl clean --preview` shows what would be cleaned without removing anything.
- **Per-world settings**: `per-world.yml` lets you set a separate cleanup interval for each world.

### Changed
- **Each world counts down separately**.
- Messages now use the new text format.
- Removed old color-handling code.

## 0.1.5

### Changed
- **Rewrote the command system** — no longer relies on the old plugin framework.
- **Rewrote server task scheduling** for compatibility with new server versions.

## 0.1.4

### Added
- Added a one-command way to start a local server for testing.

### Changed
- The debug command, update check, and event handling no longer rely on the old plugin framework.
- Files generated by local testing are no longer tracked in version control.

### Fixed
- **Fixed an error when counting chunks on new-architecture servers**.
- **Fixed an error when loading chunks on new-architecture servers**.
- **Fixed garbled console logs**: logs now go through the plugin logger; Chinese text was replaced with English to avoid garbled output.
- Announcements sent to players are no longer duplicated in the console.

## 0.1.3

### Added
- **Support for new-architecture servers (Folia)**.
- **Rewrote the config system**: default settings split into multiple files, every option commented.
- **New world statistics feature**.
- Added automated tests.

### Changed
- **Renamed the project to EClean-Modern** and upgraded to the new server interface.
- **Major internal rewrite**: cleanup logic split into parts, task scheduling rewritten, statistics collected chunk by chunk to fit the new server architecture.
- Updated documentation.
