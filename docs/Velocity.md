# Centralized Velocity Configuration

[Home](en/index.md) · [Configuration](Configuration.md)

The Velocity plugin only reviews, publishes, and distributes configuration. **Cleanup still runs on each backend**; the proxy does not scan entities or run remote commands. Use Velocity 4.4.2 and Java 25. This feature is currently in beta; start with one or two noncritical backends on the allowlist while testing.

## When you need this page

- If you have only one backend, or each backend manages its own rules: centralized configuration is not needed; configure locally on each backend as described in [Configuration](Configuration.md).
- If you have multiple backends and want unified rules, a trial on a subset first, and a single rollback if problems arise: keep reading.

Even with centralized configuration enabled, cleanup still happens on the backends; if the proxy disconnects, backends continue using the last managed rules applied until you explicitly return to local management.

## Key terms

| Term | Meaning |
| --- | --- |
| Draft | Configuration under `config-sync/draft/` on the proxy; saving a draft does not publish it automatically |
| Preview | Validates the draft, lists target backends, exclusions, and changes, and returns a confirmation token; does not apply anything |
| Publish | Publishes previewed rules as a new revision using the confirmation token |
| Revision | A version number that increases with each publication; backends fetch by revision |
| Staged rollout / canary | Sends new rules to a subset of backends first, then promotes them to the rest after confirmation |
| Managed snapshot | The last proxy rules successfully applied by a backend; remains usable after the proxy disconnects or restarts |
| Return to local management | Stops a backend from using the managed snapshot and makes it use its own local configuration again |

## Installation and directories

1. Place EClean's Universal JAR in Velocity's `plugins/`; the `plugins/` directory of Paper, Folia, and Purpur backends uses the same JAR. Fabric and NeoForge backends install the mod JAR from the same release that matches their loader and game version. Remove older EClean JARs before restarting.
2. Starting Velocity generates templates under `plugins/eclean/config-sync/`. The directory looks roughly like this:

```text
plugins/eclean/config-sync/
├── settings.yml          # Proxy listener and backend enrollment
├── draft/
│   ├── default.yml       # Network-wide base rules
│   ├── scope.yml         # Which backends receive updates
│   ├── groups/           # Optional: group overrides
│   └── servers/          # Optional: per-server overrides
└── state.json            # Generated at runtime: publication history and status
```

3. Each backend that needs to sync uses a **different random token** (at least 32 URL-safe characters), injected into Velocity and the corresponding backend through process environment variables. Never write token values into configuration, commands, logs, or version control.

Two ways to generate a token:

```bash
# Linux / macOS
openssl rand -hex 32
```

```powershell
# PowerShell 7 / .NET
[Convert]::ToHexString([Security.Cryptography.RandomNumberGenerator]::GetBytes(32)).ToLowerInvariant()
```

### Set environment variables

The proxy process must see every backend token variable listed in `settings.yml`; each backend process must see the variable specified by `token-env` in its own `sync.yml`. Variable names can be chosen freely but must match `[A-Za-z_][A-Za-z0-9_]{0,127}`; configuration files contain the variable name, not the token value.

Linux (systemd) example:

```text
# /etc/eclean-sync.env, mode 600
ECLEAN_SYNC_SURVIVAL_TOKEN=<generated long random string>
ECLEAN_SYNC_LOBBY_TOKEN=<different long random string>
```

```ini
# In the systemd unit
EnvironmentFile=/etc/eclean-sync.env
```

Windows example:

```powershell
setx ECLEAN_SYNC_SURVIVAL_TOKEN "<generated long random string>"
```

`setx` only affects processes started afterward; after setting it, reopen the terminal and restart Velocity and the backends. On a panel-hosted server, add the same variable in the environment-variable section of the startup settings, then restart the process.

## Minimal setup: enroll one backend first

The example below uses the backend name `survival` and the token variable name `ECLEAN_SYNC_SURVIVAL_TOKEN`.

### 1. Configure the proxy listener

Edit Velocity's `plugins/eclean/config-sync/settings.yml`:

```yaml
enabled: true
bind: 127.0.0.1
port: 8798
backends:
  survival: ECLEAN_SYNC_SURVIVAL_TOKEN
```

- Keys in `backends` must exactly match the backend names registered in Velocity. Backend names may contain only lowercase letters, digits, periods, underscores, or hyphens, and must start with a letter or digit.
- A backend may use only its own token; different backends cannot share a token.
- By default `enabled: false`, so nothing is listening. `bind: 127.0.0.1` accepts only local loopback connections; for connections across hosts, see "Across hosts and HTTPS" below.

### 2. Configure backend sync

Create `sync.yml` in the EClean data directory of each backend that needs to sync (`plugins/EClean-Modern/` on Paper / Folia / Purpur, `config/eclean/` on Fabric / NeoForge):

```yaml
enabled: true
endpoint: http://127.0.0.1:8798
server-id: survival
token-env: ECLEAN_SYNC_SURVIVAL_TOKEN
poll-seconds: 30
use-local-on-start: false
```

- `server-id` must match a key in the proxy's `backends`.
- `token-env` is the environment variable name in that backend's process.
- `endpoint` contains only the scheme, host, and optional port; the path may only be empty or `/`, with no query, fragment, or user info. HTTP is allowed only for `localhost`, `127.0.0.1`, or `[::1]`.
- `poll-seconds` can be set from 5 to 3600 seconds.
- `use-local-on-start: true` cannot be used together with `enabled: true`.

### 3. Write a draft and choose the scope

The proxy's `config-sync/draft/default.yml` holds the network-wide base rules. You must explicitly set these four switches; they are all `false` in the template:

```yaml
drop:
  enabled: true
  mode: remove-matching
  matchers: ["STONE"]
living:
  enabled: false
chunkDensity:
  enabled: false
trashcan:
  enabled: true
```

The example above cleans only stone dropped items and keeps the trash can. You can write more complete rules using the fields described in [Configuration](Configuration.md).

Only these sections can be synced: `cleanup`, `drop`, `living`, `chunkDensity`, `trashcan`, and `perWorld`. Language, permissions, scheduler capacity, update checks, and connection credentials remain managed locally on each backend.

`config-sync/draft/scope.yml` determines who receives the configuration:

```yaml
mode: allowlist
servers: [survival]
```

- `allowlist` is the template's default mode; an empty list targets no one.
- `denylist` sends to every enrolled backend that is not excluded.
- Backends not enrolled for sync never receive configuration.
- These are Velocity backend names, not world names, and wildcards are not supported.

### 4. Preview, publish, and confirm

Run these in the **Velocity console**:

```text
/eclnetwork config preview
/eclnetwork config publish <confirmation token>
/eclnetwork config status
```

- Saving a draft does not publish it automatically.
- `preview` validates the draft, lists targets, excluded servers, and per-server changes, and returns a confirmation token; it does not apply anything.
- `publish` publishes the previewed rules. After changing the draft, preview again; confirmation tokens expire quickly.
- `status` shows the target revision, the last check, the actually applied revision, and reason codes for backend rejections. No report does not mean applied.
- Running these in game requires the proxy's `eclean.network.config` permission; the proxy console is always available.

Enrollment is successful only when `status` shows that the backend has applied the target revision. If it shows a rejection, check the reason code first, then the token, backend name, scope, and configuration content.

## Drafts, overrides, and merging

Files under `draft/`:

- `default.yml`: network-wide base rules.
- `scope.yml`: selects target backends and groups.
- `groups/<group-id>.yml`: optional group overrides.
- `servers/<backend-name>.yml`: optional per-server overrides.

Application order: `default.yml` first, then matching groups in the order listed in `scope.yml` (later groups take precedence), and finally per-server overrides. Maps merge key by key; lists and scalars are replaced as a whole. Use `{}` to clear a nested map and `[]` to clear a list. For order-sensitive rules, clear them in the override and rewrite them in the desired order.

Example:

```yaml
# scope.yml
mode: allowlist
servers: [survival, lobby]
groups:
  - id: gameplay
    servers: [survival]
```

```yaml
# groups/gameplay.yml
drop:
  matchers: ["STONE", "DIRT"]
```

```yaml
# servers/survival.yml
cleanup:
  intervalSeconds: 1200
```

The `matchers` in the `gameplay` group **replace** the default `matchers` as a whole and are not appended; the `intervalSeconds` in `survival` overrides only that backend.

## Ordinary publishing, rollback, and history

| Command | Behavior |
| --- | --- |
| `/eclnetwork config preview` | Validate the draft, list targets, excluded servers, and per-server changes, and return a confirmation token; does not apply |
| `/eclnetwork config publish <token>` | Publish the previewed rules |
| `/eclnetwork config status` | View the target revision, last check, actually applied revision, and rejection reasons |
| `/eclnetwork config history [revision]` | View saved published revisions, or open the audit details of a specified revision |
| `/eclnetwork config rollback <revision>` | Preview a rollback |
| `/eclnetwork config rollback <revision> <token>` | Publish this rollback as a higher revision |

An ordinary revision rollback restores rules only for backends that are **currently allowed to sync and were also included in the older revision**; it does not re-enroll excluded servers or change current targets that the older revision did not record. A rollback creates a higher revision, so affected backends that are temporarily offline can fetch it when they come back. A rollback **cannot restore entities or items already removed**.

Before upgrading the Velocity plugin, back up `plugins/eclean/config-sync/state.json`. Newer versions can read existing beta archives and do not reset the publisher identity; older plugin versions cannot read archives written by newer versions. Do not replace a newer archive directly with an old backup, because backends will not accept a lower revision.

## Staged rollout

When two or more managed backends need rule changes, you can first try the new rules on a subset.

- For initial enrollment, first establish a baseline with an ordinary `publish`.
- A staged rollout does not change the published backend scope; canaries can only be chosen from backends whose rules actually change, and at least one backend must remain for promotion.
- To add or remove managed backends, run an ordinary publish separately.
- Editing the draft after the rollout starts does not change the frozen rules.

| Command | Behavior |
| --- | --- |
| `/eclnetwork config rollout preview <backend1,backend2>` | Preview rule differences, canary backends, and backends that will not receive the rules yet |
| `/eclnetwork config rollout start <backend1,backend2> <token>` | Freeze the reviewed rules and send them only to the canaries; other backends keep their rules and target revision |
| `/eclnetwork config rollout status` | View the rollout phase and each canary's applied, rejected, or not-yet-reported state |
| `/eclnetwork config rollout promote [token]` | Without a token, previews first; promotion requires all canaries to confirm they applied the same staged configuration |
| `/eclnetwork config rollout rollback [token]` | Without a token, previews first; before promotion, restores only canary backends; after promotion, restores only the backends changed by this rollout |

A complete timeline example:

1. Establish a baseline with an ordinary `publish` and confirm all managed backends have applied it.
2. Edit the draft, run `rollout preview survival-1,survival-2`, then `rollout start survival-1,survival-2 <token>`.
3. Use `rollout status` or `config status` to wait until the canaries report that they have applied it.
4. If the canaries are fine: run `rollout promote` to preview, then `rollout promote <token>` to promote to the remaining backends.
5. If the canaries have problems: run `rollout rollback` to preview, then `rollout rollback <token>`. A rollback cannot restore entities or items already removed.

Promotion is blocked while any canary rejects the staged revision or has not reported it, and the proxy never expands the scope automatically. A proxy restart keeps the plan, but canaries must report again. An ordinary publish is allowed only after the rollout phase is finished or cancelled; after a newer publication, the previous rollout can no longer use scoped rollback. Use `config history <revision>` to view the operator, targets, and changed fields for a phase.

## Disconnection, exclusion, and returning to local management

- A backend reports an applied revision only after validation succeeds and the snapshot is saved. If validation, writing, or enabling fails, the last valid rules are kept.
- A proxy disconnect, removing a backend from the list, or setting `enabled: false` in the backend's `sync.yml` **only stops future updates**; it does not return to local configuration, and the valid snapshot remains usable after a restart.
- Before the first sync, a backend continues using its valid local configuration.
- Status reports are collected again gradually after a proxy restart; publications and history are stored in the proxy data directory. Do not clear publication state manually to "roll back".

To explicitly return to local management:

1. First check the backend's local configuration and confirm the rules are correct.
2. Set both of the following in the backend's `sync.yml`:

   ```yaml
   enabled: false
   use-local-on-start: true
   ```

3. Restart the backend. The managed snapshot is removed only after the local configuration passes validation and is enabled.

A managed snapshot is bound to the proxy address, the backend ID, and the persistent identity in the proxy's publication history. Even if a proxy is rebuilt at the same address, a new publisher cannot overwrite the old snapshot. When migrating, back up and keep the proxy's publication history; if you really need to change the source, return to local management as described above before enabling sync again.

While managed, a backend can reload its local language and other local fields, but it does not replace rules delivered by the proxy.

## Across hosts and HTTPS

By default it listens only on `127.0.0.1`. For connections across hosts:

- Restrict the listen address to a backend-only network, and allow only backends through the firewall;
- Configure TLS on the proxy:

```yaml
tls:
  key-store: sync.p12
  password-env: ECLEAN_SYNC_TLS_PASSWORD
```

- `key-store` is a PKCS#12 file, with a path relative to the `config-sync/` directory; `password-env` is the name of the environment variable holding the keystore password.
- The certificate hostname must match the HTTPS domain used by the backends, and the certificate chain must be trusted by the backend JVMs; do not disable certificate validation.
- Change each backend's `endpoint` to `https://your-domain:8798`.
- You can use `keytool` to generate a PKCS#12 certificate, with `CN` and `SAN` set to the domain the backends use.

The proxy must be configured with TLS when listening on a non-loopback address; plain HTTP on the backend side is allowed only on loopback addresses, so use HTTPS across hosts.

## Troubleshooting

**A backend does not fetch configuration**

Check: whether `enabled` in the proxy's `settings.yml` is `true` and `bind`/`port` are reachable; whether the `backends` keys match backend names registered in Velocity; whether the proxy and backend can both see the corresponding environment variables; whether every token is different; whether `server-id`, `token-env`, and `endpoint` in the backend's `sync.yml` are correct; whether the `allowlist` in `scope.yml` includes that backend; and whether `enabled` in the backend's `sync.yml` is `true`.

**`status` shows a rejection or no report**

`status` shows the reason code for a rejection. No report does not mean applied; after a proxy restart, status reports are collected again gradually. Fix the cause indicated by the reason code, then preview and publish again.

**`preview` fails**

Check the YAML syntax, whether `default.yml` explicitly sets the four `enabled` switches, whether it contains fields that cannot be synced, whether the mode and backend names in `scope.yml` are valid, and whether the tokens and `endpoint` meet the requirements. Error messages identify the specific problem.

**`publish` reports an invalid confirmation token**

Confirmation tokens expire quickly, and if the draft changes after preview you must preview again. Run `preview` again, then publish with the new token.

**Backends keep old rules after the proxy disconnects**

This is expected: the managed snapshot remains in effect. To return to local configuration, follow "Return to local management", set `enabled: false` and `use-local-on-start: true`, then restart.

**Entities do not come back after a rollback**

A rollback restores rules only; it does not restore entities or items already removed.

**Old state cannot be read after an upgrade**

Back up `state.json` before upgrading; older plugin versions cannot read archives written by newer versions, so do not replace a newer archive directly with an old backup.

## Command permissions and language

- Proxy configuration commands use `/eclnetwork ...`. The proxy console is always available; running them in game requires the proxy's `eclean.network.config` permission. Backend permissions do not grant proxy permissions.
- Proxy administration commands support Simplified Chinese and English; players use their client language, the console uses the proxy JVM language, and English is used when there is no match. Existing backend language support is unaffected.

## Next steps

- Local configuration fields and complete examples: [Configuration](Configuration.md)
- Commands and menus: [Commands and Menus](Commands.md)
- Permission nodes: [Permissions](Permissions.md)
