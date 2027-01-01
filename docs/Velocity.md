# Centralized configuration with Velocity

[Home](../README.md) · English | [简体中文](Velocity-zh.md)

The proxy plugin reviews, publishes and serves configuration. **Cleanup still runs on the backends**; the proxy does not scan entities or execute remote commands. Use Velocity 4.4.2 and Java 25. Start with one or two noncritical backends on the allowlist while testing the beta.

## Install and enroll backends

1. Install the [universal EClean JAR](../README.md#paper-folia-purpur-and-velocity) in Velocity's `plugins/` directory and the same JAR in each Paper, Folia, or Purpur backend's `plugins/` directory. Fabric and NeoForge backends use the matching mod JAR from the same release. Remove any older EClean JARs before restarting. Start Velocity once to generate templates under `plugins/eclean/config-sync/`.
2. Generate a **different random token per backend**, with at least 32 URL-safe characters, and inject it through the environment of the proxy and that backend. Never put token values in YAML, command lines, logs or source control.
3. Edit `plugins/eclean/config-sync/settings.yml` on Velocity. This example allows a proxy and backends on the same loopback network:

   ```yaml
   enabled: true
   bind: 127.0.0.1
   port: 8798
   backends:
     survival: ECLEAN_SYNC_SURVIVAL_TOKEN
     lobby: ECLEAN_SYNC_LOBBY_TOKEN
   ```

   Keys are exact registered Velocity server names: lowercase letters, digits, periods, underscores or hyphens, starting with a letter or digit. Credentials are scoped to one backend. The listener is disabled initially. Across hosts, use HTTPS: bind to a private interface, allow only backends through the firewall, and configure `tls: { key-store: sync.p12, password-env: ECLEAN_SYNC_TLS_PASSWORD }`. The PKCS#12 store must have a private key and certificate chain. The HTTPS hostname must match the certificate and the backend JVM must trust the chain. Do not bypass certificate validation.
4. Create `sync.yml` in each participating backend's EClean data directory (`plugins/EClean-Modern/` on Paper, Folia, and Purpur or `config/eclean/` on Fabric and NeoForge):

   ```yaml
   enabled: true
   endpoint: http://127.0.0.1:8798
   server-id: survival
   token-env: ECLEAN_SYNC_SURVIVAL_TOKEN
   poll-seconds: 30
   use-local-on-start: false
   ```

   Use only an origin for `endpoint`, without a path or parameters. Plain HTTP is loopback-only. Polling accepts 5–3600 seconds. Restart the relevant processes after changing listener settings, enrollments, backend sync settings or credentials. Polling works without players online or a client mod.

## Scope and publish changes

Maintain the following under the proxy's `config-sync/draft/` directory:

- `default.yml`: network defaults. Explicitly set `drop.enabled`, `living.enabled`, `chunkDensity.enabled` and `trashcan.enabled`; they are all disabled in the template. Only `cleanup`, `drop`, `living`, `chunkDensity`, `trashcan` and `perWorld` can be published. Language, permissions, scheduler capacity, updates and credentials remain local.
- `scope.yml`: choose one mode. The default, `allowlist`, selects only listed servers, and an empty list targets none. `denylist` selects every enrolled backend except the listed ones. Unenrolled backends never receive configurations. Names are exact Velocity server names, not Minecraft worlds or wildcards.

  ```yaml
  mode: allowlist
  servers: [survival, lobby]
  groups:
    - id: gameplay
      servers: [survival]
  ```

- `groups/gameplay.yml` and `servers/survival.yml`: optional overrides. Defaults are applied first, then matching groups in `scope.yml` order (later groups win), then the individual server. Maps merge by key; lists and scalars replace. Use `{}` to clear a nested map and `[]` to clear a list. Clear and rebuild order-sensitive rules if their order must change.

Run these commands in the **Velocity console**, or in game with the proxy's `eclean.network.config` permission:

| Command | Behavior |
| --- | --- |
| `/eclnetwork config preview` | Validate and review targets, exclusions and changes. Shows a confirmation token without publishing. |
| `/eclnetwork config publish <token>` | Publish the reviewed plan. If files change or the token expires, preview again. |
| `/eclnetwork config status` | Show desired revision, last check, applied revision and any backend rejection code. A missing report does not mean a successful application. |
| `/eclnetwork config history` | List retained revisions. |
| `/eclnetwork config rollback <revision>` | Preview a rollback. Confirm with `/eclnetwork config rollback <revision> <token>` to publish it as a new revision. |

Saving a draft never publishes it. Rollback restores rules only for currently targeted backends present in the older revision. It neither re-enrolls excluded servers nor overwrites newer targets absent from that revision. Test a small allowlist before rolling out to the network.

Proxy admin messages are available in English and Simplified Chinese. They follow the player's language or the proxy JVM language for the console, falling back to English. Backend translations are unchanged.

## Outages, exclusions and local control

A backend reports success only after validation, activation and durable storage. Failed candidates leave the last valid policy in use. An outage, exclusion or `enabled: false` only **stops future updates**; it does not switch the backend back to local rules. The last valid snapshot survives a restart. Until the first successful sync, backends use their valid local policy. Backend observations are collected again after a proxy restart; publication history is stored on the proxy. Do not delete that state to roll back.

To take back local control, first check the local configuration, then set both `enabled: false` and `use-local-on-start: true` in the backend's `sync.yml` and restart. It removes the managed snapshot only after local settings validate and activate. Snapshots are bound to the proxy origin, backend ID and persistent publisher identity in the proxy archive. Even a replacement proxy at the same address cannot overwrite a snapshot from a different publisher. Preserve the archive during a migration, or take back local control before enabling sync with a new source. While managed, a backend reload can update its local language and other local settings without replacing the published cleanup policy.
