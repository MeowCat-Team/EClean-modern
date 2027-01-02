# Konfiguration

[Zurück zur Startseite](index.md) · [Befehle und Menüs](Commands.md)

Dieser Abschnitt behandelt drei Dinge: wo die Konfigurationsdateien liegen, was die einzelnen Felder bedeuten und wie Sie nach Änderungen die Wirksamkeit überprüfen. Die vollständige Befehlsverwendung steht unter [Befehle und Menüs](Commands.md).

## Zuerst: Was standardmäßig passiert

Die tatsächliche Wirkung des Profils `normal`, wenn EClean installiert und keine Konfiguration geändert wurde:

| Modul | Standard in der Vorlage | Tatsächliche Wirkung |
| --- | --- | --- |
| `drop` | `enabled: true`, `mode: keep-matching`, `matchers: []` | Löscht alle ungeschützten gedroppten Gegenstände |
| `living` | `enabled: true`, `mode: remove-matching`, `matchers: []` | Löscht keine Kreaturen |
| `chunkDensity` | `enabled: true`, `entityLimits: {}` | Löscht keine Entitäten |
| `trashcan` | `enabled: true`, `clearIntervalSeconds: 600` | Sammelt bereinigte gedroppte Gegenstände; Einträge bleiben 600 Sekunden erhalten; Inhalt geht beim Neustart verloren |

> **Hinweis:** `drop.mode: keep-matching` zusammen mit `matchers: []` bedeutet nicht „nichts wird bereinigt“, sondern „alle ungeschützten gedroppten Gegenstände werden nicht behalten“. Standardmäßig sind `protectEnchanted`, `protectLore` und `protectWrittenBook` auf `false` gesetzt, daher werden auch verzauberte Gegenstände, Gegenstände mit Lore und beschriebene Bücher bereinigt (standardmäßig landen sie zuerst im Papierkorb). Führen Sie vor dem Livegang zuerst `/eclean clean --preview` aus.

## Wo die Konfigurationsdateien liegen

Die Pfade in der folgenden Tabelle beziehen sich auf das EClean-Datenverzeichnis des Servers:

| Plattform | Datenverzeichnis | Standard-Konfigurationsdatei |
| --- | --- | --- |
| Paper / Folia / Purpur | `plugins/EClean-Modern/` | `config/normal/config.yml` |
| Fabric / NeoForge | `config/eclean/` | `config/normal/config.yml` |
| Velocity-Proxy | `plugins/eclean/config-sync/` | Siehe [Zentrale Velocity-Konfiguration](Velocity.md) |

Die `config.yml` im Stamm des Datenverzeichnisses wählt nur das Profil aus:

```yaml
profile: normal
```

- `normal` (Standard): einzelne Datei `config/normal/config.yml`, für die meisten Server geeignet. Darin kann optional auch ein `advanced`-Abschnitt stehen.
- `dev`: auf mehrere Dateien nach Funktion aufgeteilt, für Serverbetreiber, die alle Felder sehen möchten. Es ist kein Entwicklungs- oder Testmodus und lockert keine Schutzregeln für die Bereinigung.

Dateizuordnung für `dev`:

| Datei | Inhalt |
| --- | --- |
| `config/dev/config.yml` | `global` |
| `config/dev/cleanup.yml` | `cleanup` |
| `config/dev/drop.yml` | `drop` |
| `config/dev/living.yml` | `living` |
| `config/dev/chunk-density.yml` | `chunkDensity` |
| `config/dev/trashcan.yml` | `trashcan` |
| `config/dev/per-world.yml` | `perWorld` |
| `config/dev/advanced.yml` | `advanced` |

Beide Profile unterstützen dieselben vollständigen Felder und erben nicht voneinander. Ein Profilwechsel ersetzt den gesamten Regelsatz für die Bereinigung.

Profil wechseln:

- `profile: normal|dev` in der `config.yml` im Stammverzeichnis ändern und den Server neu starten; oder
- `/eclean config profile normal|dev` ausführen, um sofort umzuschalten und heiß neu zu laden.

Häufige Prüfbefehle:

| Befehl | Zweck |
| --- | --- |
| `/eclean config show` | Aktuelles Profil und Pfade der Konfigurationsdateien anzeigen |
| `/eclean config validate` | Das aktuelle Profil und die Sprachdateien auf der Festplatte nur lesend prüfen; keine Migration, kein Anlegen von Dateien, keine Aktivierung von Diensten |
| `/eclean config diff` | Die laufende Konfiguration mit der Kandidatenkonfiguration auf der Festplatte vergleichen und Änderungen sowie alte und neue Werte anzeigen, ohne neu zu laden |
| `/eclean config effective [Weltname]` | Laufende Regeln anzeigen; bei Angabe einer Welt werden Schalter, Abstände und Perioden-Überschreibungen dieser Welt samt Herkunft aufgelistet |
| `/eclean reload` | Konfiguration und Sprache prüfen und anwenden |

Beim ersten Upgrade von einer älteren Version prüft EClean zuerst die alte Konfiguration, migriert vorhandene Schutzregeln, deaktivierte Welten und Funktionsschalter nach `normal` und bewahrt die Originaldateien dauerhaft unter `config-backup-<Zeitstempel>/` auf. Fehlende Konfigurationen alter Funktionen aktivieren die Bereinigung nicht automatisch; nicht erkennbare Felder müssen zuerst korrigiert werden.

## Ein vollständiges Beispiel für das Profil `normal`

Im Folgenden sind alle von `normal` unterstützten Felder mit ihren Standardwerten aufgeführt. Sie können den gesamten Block kopieren und nach Bedarf kürzen oder ändern; ausgelassene Felder verwenden die eingebauten Standardwerte.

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

## Feldübersicht

### global

| Feld | Standardwert | Beschreibung |
| --- | --- | --- |
| `language` | `zh_cn` | Sprache für die Konsole, Nicht-Spieler-Quellen und Spieler ohne verfügbare Übersetzung; Spieler folgen standardmäßig der Clientsprache |
| `debug` | `false` | Ob Debugmeldungen ausgegeben werden; kann auch mit `/eclean debug` vorübergehend umgeschaltet werden |
| `debugCooldownMillis` | `1000` | Zeitfenster (Millisekunden) zum Zusammenfassen gleicher Debugmeldungen; muss ≥ 0 sein |
| `updateCheck` | `true` | Alter Schalter für die Updateprüfung, weiterhin kompatibel; für neue Konfigurationen wird `advanced.update.enabled` empfohlen |

### cleanup

| Feld | Standardwert | Beschreibung |
| --- | --- | --- |
| `intervalSeconds` | `600` | Intervall der automatischen Bereinigung (Sekunden), muss ≥ 1 sein; wird ignoriert, wenn `cron` aktiviert ist |
| `cron` | `null` | Quartz-Cron, z. B. `0 0 3 * * ?`; `null` oder eine leere Zeichenkette bedeutet intervalbasierte Planung |
| `cleanWhenNoPlayers` | `true` | Ob die automatische Bereinigung auch ohne Spieler auf dem Server normal weiterläuft; bei `false` wird nur die automatische Bereinigung eingeschränkt, Administratoren können sie weiterhin manuell ausführen |
| `broadcastWhenNoPlayers` | `true` | Ob Bereinigungsankündigungen auch ohne Spieler auf dem Server normal gesendet werden |
| `alertEnabled` | `false` | Ob Mengenwarnungen pro Welt und Entitätstyp aktiviert sind |
| `alertEntityThreshold` | `500` | Warnung ab Erreichen dieses Werts; muss ≥ 0 sein; gezählt wird je „Welt + Entitätstyp“, die Warnung wird bei Erreichen ausgelöst |
| `alertCheckIntervalSeconds` | `600` | Prüfintervall (Sekunden) für Mengenwarnungen; muss ≥ 1 sein |

### drop

| Feld | Standardwert | Beschreibung |
| --- | --- | --- |
| `enabled` | `true` | Ob die Bereinigung gedroppter Gegenstände aktiviert ist; bei `false` löschen weder die automatische noch die manuelle Bereinigung gedroppter Gegenstände etwas |
| `disabledWorlds` | `[]` | Welten, die von der Bereinigung gedroppter Gegenstände ausgenommen sind; reguläre Ausdrücke mit vollständiger String-Übereinstimmung |
| `mode` | `keep-matching` | `remove-matching` bereinigt nur Treffer; `keep-matching` behält Treffer und bereinigt den Rest |
| `blacklistMode` | `false` | Altes Feld; ein explizit angegebenes `mode` hat Vorrang, in neuen Konfigurationen nicht mehr verwenden |
| `protectEnchanted` | `false` | Verzauberte Gegenstände schützen |
| `protectLore` | `false` | Gegenstände mit Lore schützen |
| `protectWrittenBook` | `false` | Signierte beschriebene Bücher sowie Bücher und Federn mit Inhalt schützen; leere Bücher und Federn werden weiterhin nach den übrigen Regeln behandelt |
| `matchers` | `[]` | Liste regulärer Ausdrücke für Gegenstandstypen; vollständige String-Übereinstimmung |
| `maxDistance` | `null` | Nur gedroppte Gegenstände bereinigen, die weiter als dieser Wert (Meter) vom nächsten Spieler entfernt sind; `null` bedeutet keine Begrenzung |
| `typeRules` | `{}` | Genaue Überschreibungen pro Gegenstandstyp; Schlüssel sind exakte Typnamen, zulässig sind `enabled` und `maxDistance` |

`typeRules`-Beispiel:

```yaml
drop:
  maxDistance: 8
  typeRules:
    DIAMOND:
      enabled: false
    DIRT:
      maxDistance: 4
```

`DIAMOND` wird nicht von der Bereinigung gedroppter Gegenstände erfasst; `DIRT` wird erst bereinigt, wenn der Abstand zum nächsten Spieler mehr als 4 Blöcke beträgt; alle anderen Typen verwenden das globale `maxDistance: 8`. Das `maxDistance` in `typeRules` hat Vorrang vor dem globalen Abstand und dem `perWorld`-Abstand.

### living

| Feld | Standardwert | Beschreibung |
| --- | --- | --- |
| `enabled` | `true` | Ob die Bereinigung von Kreaturen aktiviert ist |
| `disabledWorlds` | `[]` | Welten, die von der Kreaturenbereinigung ausgenommen sind; reguläre Ausdrücke mit vollständiger String-Übereinstimmung |
| `mode` | `remove-matching` | Wie `drop.mode` |
| `blacklistMode` | `true` | Altes Feld; ein explizit angegebenes `mode` hat Vorrang |
| `settings.cleanNamed` | `false` | Ob Kreaturen mit benutzerdefiniertem Namen bereinigt werden |
| `settings.cleanLeashed` | `false` | Ob mit Leine angeleinte Kreaturen bereinigt werden |
| `settings.cleanMounted` | `false` | Ob reitende oder gerittene Kreaturen bereinigt werden |
| `protectTamed` | `true` | Gezähmte Kreaturen schützen |
| `protectAllay` | `true` | Allays schützen |
| `matchers` | `[]` | Liste regulärer Ausdrücke für Entitätstypen; vollständige String-Übereinstimmung |
| `maxDistance` | `null` | Nur Kreaturen bereinigen, die weiter als dieser Wert vom nächsten Spieler entfernt sind; `null` bedeutet keine Begrenzung |
| `typeRules` | `{}` | Genaue Überschreibungen pro Entitätstyp; Schlüssel sind exakte Typnamen, zulässig sind `enabled` und `maxDistance` |

### chunkDensity

| Feld | Standardwert | Beschreibung |
| --- | --- | --- |
| `enabled` | `true` | Ob die Bereinigung dichter Chunks aktiviert ist |
| `disabledWorlds` | `[]` | Welten, die von der Dichtebreinigung ausgenommen sind; reguläre Ausdrücke mit vollständiger String-Übereinstimmung |
| `protectTamed` | `true` | Gezähmte Kreaturen schützen; dies ist eine eigene Einstellung des Dichtemoduls und überschreibt `living` nicht gegenseitig |
| `protectAllay` | `true` | Allays schützen |
| `settings.cleanNamed` | `false` | Ob Dichtregeln Kreaturen mit benutzerdefiniertem Namen bereinigen dürfen |
| `settings.cleanLeashed` | `false` | Ob Kreaturen mit Leine bereinigt werden dürfen |
| `settings.cleanMounted` | `false` | Ob reitende oder gerittene Kreaturen bereinigt werden dürfen |
| `alertThreshold` | `50` | Warnung, wenn die Anzahl eines einzelnen Entitätstyps in einem Chunk diesen Wert strikt überschreitet; geschützte Entitäten werden mitgezählt |
| `entityLimits` | `{}` | Obergrenzen pro Chunk und Entitätstyp; Schlüssel sind reguläre Ausdrücke, Werte nichtnegative Ganzzahlen; wenn leer, werden keine Entitäten gelöscht |

`chunkDensity` zählt und bereinigt nur Kreaturen (ohne Spieler und gedroppte Gegenstände). Schutzregeln greifen zuerst, danach werden `entityLimits` angewendet: Mehrere Entitätstypen, die auf denselben regulären Ausdruck passen, teilen sich diese Obergrenze; überlappende Regeln werden in Konfigurationsreihenfolge ausgeführt, bereits von früheren Regeln gelöschte Objekte werden bei späteren Regeln nicht mehr mitgezählt. Die Zählung für `alertThreshold` erfolgt vor dem Schutzfilter, daher werden geschützte Entitäten in der Warnungsmenge mitgezählt.

### trashcan

| Feld | Standardwert | Beschreibung |
| --- | --- | --- |
| `enabled` | `true` | Ob der gemeinsame Papierkorb aktiviert ist; wenn deaktiviert, löscht die Bereinigung gedroppter Gegenstände direkt und sammelt nichts ein |
| `collectFromDropCleanup` | `true` | Ob die Bereinigung gedroppter Gegenstände Gegenstände in den Papierkorb einsammelt; erfordert ebenfalls `trashcan.enabled: true` |
| `clearIntervalSeconds` | `600` | Lebensdauer jedes zusammengefassten Eintrags in Sekunden, muss ≥ 1 sein; `null` bedeutet, dass innerhalb dieses Prozesses nicht nach Zeit abgelaufen wird |
| `stacking.enabled` | `true` | Ob gleiche Gegenstände automatisch zu einem Eintrag zusammengefasst werden |
| `stacking.sortByCount` | `true` | Ob Einträge nach Anzahl absteigend sortiert werden |
| `stacking.showRemainingTimeInLore` | `true` | Ob die verbleibende Lebensdauer in der Eintragsbeschreibung angezeigt wird |
| `despawnRecovery.enabled` | `false` | Ob natürlich verschwindende gedroppte Gegenstände eingesammelt werden; erfordert `trashcan.enabled` |
| `despawnRecovery.disabledWorlds` | `[]` | Welten, die vom Einsammeln natürlich verschwindender Gegenstände ausgenommen sind; reguläre Ausdrücke mit vollständiger String-Übereinstimmung |
| `despawnRecovery.matchers` | `[]` | Reguläre Ausdrücke für Gegenstandstypen, die eingesammelt werden sollen; vollständige String-Übereinstimmung; wenn leer, werden keine Gegenstände eingesammelt |

Der Papierkorb ist ein Speicher im Arbeitsspeicher: Inhalt, Ablaufzeiten, Verlauf und kumulierte Löschzähler bleiben nicht über einen Serverneustart erhalten. Das Hinzufügen neuer Gegenstände verlängert die Ablaufzeit bestehender Einträge nicht.

### perWorld

| Feld | Standardwert | Beschreibung |
| --- | --- | --- |
| `worlds.<Welt>.enabled` | Nicht gesetzt | Bei `false` sind gedroppte Gegenstände, Kreaturen und die Dichtebreinigung in dieser Welt von der automatischen und manuellen Bereinigung sowie von der automatischen Planung ausgenommen |
| `worlds.<Welt>.intervalSeconds` | Nicht gesetzt | Überschreibt das Intervall der automatischen Bereinigung für diese Welt (Sekunden), muss ≥ 1 sein; kann nicht zusammen mit `cleanup.cron` verwendet werden |
| `worlds.<Welt>.dropMaxDistance` | Nicht gesetzt | Überschreibt `drop.maxDistance` für diese Welt |
| `worlds.<Welt>.livingMaxDistance` | Nicht gesetzt | Überschreibt `living.maxDistance` für diese Welt |

Die Schlüssel von `perWorld.worlds` sind exakte Weltnamen, keine regulären Ausdrücke. Paper / Folia / Purpur verwenden den Namen des Weltordners, z. B. `world`, `world_nether`; Fabric / NeoForge verwenden Dimensions-IDs, z. B. `minecraft:overworld`, `minecraft:the_nether`. Schlüssel mit Doppelpunkt müssen in YAML in Anführungszeichen gesetzt werden.

### advanced

| Feld | Standardwert | Beschreibung |
| --- | --- | --- |
| `menu.primaryColor` | `<gold>` | Farbe der Menütitel; muss ein einzelnes MiniMessage-Farbtag sein |
| `menu.secondaryColor` | `<gray>` | Farbe des Beschreibungstexts |
| `menu.accentColor` | `<yellow>` | Farbe der Bedienhinweise |
| `scheduler.cleanupTickIntervalTicks` | `20` | Prüfintervall des Bereinigungstimers (Ticks), 1–1200; ändert die tatsächliche Sekundenzahl von `intervalSeconds` nicht |
| `scheduler.trashcanTickIntervalTicks` | `20` | Prüfintervall für ablaufende Papierkorb-Einträge (Ticks), 1–1200; ändert die tatsächliche Ablaufzeit der Einträge nicht |
| `scheduler.chunkScanBatchSize` | `100` | Maximale Anzahl an Chunks, die pro Scanvorgang und Batch übergeben werden, 1–1000 |
| `scheduler.chunkScanIntervalTicks` | `10` | Wartezeit in Ticks nach Abschluss eines Batches bis zur Übergabe des nächsten, 1–1200 |
| `papi.enabled` | `true` | Ob die PlaceholderAPI-Erweiterung registriert wird; nur Paper / Folia / Purpur und PlaceholderAPI muss installiert sein |
| `bStats.enabled` | `true` | Ob die bStats-Statistikübermittlung aktiviert ist |
| `update.enabled` | `true` | Ob nach Updates gesucht wird; das alte `global.updateCheck: false` deaktiviert die Prüfung ebenfalls |

## Modi und Matching-Regeln

### Zwei Bereinigungsmodi

| `mode` | `matchers` leer | `matchers` nicht leer |
| --- | --- | --- |
| `remove-matching` | Bereinigt keine Objekte | Bereinigt nur passende Objekte |
| `keep-matching` | Bereinigt alle ungeschützten Objekte | Behält passende Objekte und bereinigt die übrigen ungeschützten Objekte |

„Schutz“ umfasst hier die Schutzeinstellungen des jeweiligen Moduls: `protectEnchanted`, `protectLore`, `protectWrittenBook`, `protectTamed`, `protectAllay`, `settings.*` sowie Typen mit `enabled: false` in `typeRules`.

### Reguläre Ausdrücke schreiben

Die Schlüssel von `matchers`, `disabledWorlds` und `entityLimits` sind Java-Reguläre Ausdrücke und werden **auf den gesamten String** angewendet, nicht auf enthaltene Teilstrings. Häufige Schreibweisen:

| Schreibweise | Tatsächlich passend |
| --- | --- |
| `DIAMOND` | Nur `DIAMOND`, nicht `DIAMOND_BLOCK`, `DIAMOND_ORE` |
| `DIAMOND.*` | `DIAMOND`, `DIAMOND_BLOCK`, `DIAMOND_ORE` usw. |
| `ZOMBIE` | Nur `ZOMBIE`, nicht `ZOMBIE_VILLAGER` |
| `ZOMBIE.*` | `ZOMBIE`, `ZOMBIE_VILLAGER` usw. |
| `.*` | Alles |
| `EXAMPLE:.*` | Alle Mod-Typen im Namespace `EXAMPLE` |
| `world.*` | Weltnamen wie `world`, `world_nether`, `world_the_end` |

- Vanilla-Typnamen tragen keinen Namespace, z. B. `DIAMOND`, `ZOMBIE`.
- Mod-Typen haben die Form `Namespace:Pfad` in Großbuchstaben, z. B. `EXAMPLE:CUSTOM_MOB`.
- Die Schlüssel von `typeRules` und `perWorld.worlds` sind exakte Zeichenketten, keine regulären Ausdrücke.
- In YAML sollten Regex-Schlüssel in Anführungszeichen gesetzt werden, insbesondere bei Zeichen wie `*`, `?`, `[`, z. B. `"ZOMBIE.*": 30`.

### Abstandsbegrenzung

`drop.maxDistance` und `living.maxDistance` bedeuten: Nur Objekte, die **weiter als** dieser Wert vom nächsten Spieler entfernt sind, werden bereinigt. `null` bedeutet keine Begrenzung. Ohne Spieler auf dem Server gilt der Abstand als „überschritten“, daher werden die Objekte bereinigt. Das `maxDistance` in `typeRules` hat Vorrang vor dem globalen Wert und vor `perWorld`-Überschreibungen.

## Häufige Szenarien

### Nur Steine und Erde aus gedroppten Gegenständen bereinigen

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

`STONE` trifft nicht auf `STONE_SLAB` zu; um auch Varianten zu bereinigen, `STONE.*` verwenden.

### Nur Zombies bereinigen (einschließlich Zombiedörflern usw.)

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

Wenn nur normale Zombies bereinigt werden sollen, `ZOMBIE` verwenden.

### Eine Welt vollständig von der Bereinigung ausnehmen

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

Alternativ lässt sich jede Welt in `disabledWorlds` des jeweiligen Moduls einzeln ausschließen, z. B. `drop.disabledWorlds: ["world_nether"]`; `perWorld.worlds.<Welt>.enabled: false` schaltet jedoch gleichzeitig die Bereinigung gedroppter Gegenstände, Kreaturen und die Dichtebreinigung für diese Welt ab.

### Intervall der automatischen Bereinigung ändern

```yaml
cleanup:
  intervalSeconds: 1800
  cron: null
```

Wenn zuvor `cron` gesetzt war, muss es zuerst auf `null` geändert werden. Wenn in `perWorld` für eine Welt `intervalSeconds` gesetzt ist, kann `cleanup.cron` nicht gleichzeitig aktiviert werden.

### Täglich um 3 Uhr morgens bereinigen

```yaml
cleanup:
  cron: "0 0 3 * * ?"
  intervalSeconds: 600
```

Nach Aktivierung von `cron` bestimmt `intervalSeconds` nicht mehr den Zeitpunkt der automatischen Bereinigung. `cron` verwendet das Quartz-Format, nicht das fünfstellige Format von Linux-crontab. In `perWorld` darf kein `intervalSeconds` mehr stehen, sonst schlägt die Validierung fehl.

### Benannte, gezähmte, angeleinte und gerittene Kreaturen schützen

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

`living` und `chunkDensity` haben jeweils eigene Schutzeinstellungen und erben nicht voneinander. Eine Änderung nur an einem der Module beeinflusst das andere nicht.

### Nur gedroppte Gegenstände in größerer Entfernung vom Spieler bereinigen

```yaml
drop:
  maxDistance: 8
```

Gedroppte Gegenstände, die höchstens 8 Blöcke vom nächsten Spieler entfernt sind, werden nicht bereinigt; erst bei mehr als 8 Blöcken werden sie bereinigt. Ohne Spieler auf dem Server gelten alle gedroppten Gegenstände als „zu weit entfernt“.

### Updateprüfung und bStats deaktivieren

```yaml
advanced:
  update:
    enabled: false
  bStats:
    enabled: false
```

Das alte `global.updateCheck: false` deaktiviert die Updateprüfung weiterhin; für neue Konfigurationen wird `advanced.update.enabled` empfohlen.

### Gedroppte Gegenstände direkt löschen, ohne sie einzusammeln

```yaml
trashcan:
  enabled: false
```

Oder den Papierkorb behalten, aber das Einsammeln gedroppter Gegenstände deaktivieren:

```yaml
trashcan:
  enabled: true
  collectFromDropCleanup: false
```

Wenn eine der beiden Optionen deaktiviert ist, löscht die Bereinigung gedroppte Gegenstände direkt und legt sie nicht mehr in den Papierkorb.

### Papierkorb ohne zeitliches Ablaufen

```yaml
trashcan:
  clearIntervalSeconds: null
```

Gilt nur innerhalb des aktuellen Serverprozesses; nach einem Neustart geht der gesamte Inhalt verloren.

### Natürlich verschwindende gedroppte Gegenstände einsammeln

```yaml
trashcan:
  enabled: true
  despawnRecovery:
    enabled: true
    disabledWorlds: []
    matchers: ["DIAMOND", "DIAMOND.*"]
```

Nur passende Gegenstandstypen werden eingesammelt; bei leerem `matchers` wird kein Gegenstand eingesammelt. Behandelt werden nur natürlich verschwindende Gegenstände, nicht von Spielern aufgenommene oder durch die Bereinigung gelöschte gedroppte Gegenstände.

### Mengenwarnungen für Entitäten aktivieren

```yaml
cleanup:
  alertEnabled: true
  alertEntityThreshold: 500
  alertCheckIntervalSeconds: 600
```

Gezählt wird pro Welt und Entitätstyp; bei Erreichen des Schwellenwerts werden online befindliche Spieler mit der Berechtigung `eclean.alerts` gewarnt. Dies ist nicht dasselbe wie `chunkDensity.alertThreshold`: Letzteres zählt einen einzelnen Entitätstyp pro Chunk und meldet nur im Ergebnis der Dichtebreinigung.

### Alle Bereinigungen vorübergehend deaktivieren

```yaml
drop:
  enabled: false
living:
  enabled: false
chunkDensity:
  enabled: false
```

Das Deaktivieren von Modulen sorgt auch dafür, dass das manuelle `/eclean clean ...` keine Objekte des jeweiligen Moduls mehr löscht. Derzeit gibt es keinen separaten Schalter „nur automatische Bereinigung deaktivieren“; wenn die manuelle Bereinigung erhalten bleiben soll, Module nicht deaktivieren und beachten, dass die automatische Bereinigung weiterhin nach Intervall oder Cron läuft.

## Nach Änderungen prüfen, und was tun, wenn etwas schiefgeht

Empfohlene Reihenfolge:

1. `/eclean config validate`: prüft nur das aktuelle Profil und die Sprachdateien auf der Festplatte, ohne Änderungen anzuwenden.
2. `/eclean config diff`: zeigt, welche Felder von der laufenden Konfiguration abweichen, ohne neu zu laden.
3. `/eclean reload`: prüft und wendet Konfiguration und Sprache an; bei einem Fehler wird weiterhin die letzte gültige Konfiguration verwendet.
4. `/eclean config effective [Weltname]`: bestätigt laufende Regeln, Weltüberschreibungen und deren Herkunft.
5. `/eclean clean --preview`: zeigt in der Vorschau, welche Objekte tatsächlich bereinigt würden; löscht nichts, schreibt keinen Verlauf und ändert keinen Countdown.

Wenn das Laden beim ersten Start fehlschlägt, werden automatische und manuelle Bereinigung sowie das Einsammeln pausiert; nach dem Korrigieren der Dateien stellt `/eclean reload` den Betrieb wieder her. Auch ein versehentliches Löschen einer vorhandenen Konfigurationsdatei führt zu einem Fehler; es werden keine Standardregeln neu erzeugt, die den Löschumfang erweitern könnten.

Vor Änderungen an weitreichenden Regeln wird empfohlen, zuerst eine Kopie des Datenverzeichnisses oder zumindest des Verzeichnisses `config/` anzulegen. Die bei einem Upgrade von einer älteren Version erzeugten `config-backup-<Zeitstempel>/`-Verzeichnisse bleiben dauerhaft erhalten und sollten nicht als laufende Konfiguration weiterbearbeitet werden.

## Sprache und Oberfläche

- Backend-Server zeigen Befehlsantworten, Menüs, Bereinigungsankündigungen und Warnungen in der Minecraft-Clientsprache jedes Spielers an; eine Client-Mod ist nicht erforderlich. Nach einem Sprachwechsel können bereits geöffnete Menüs geschlossen und erneut geöffnet werden.
- Konsole, Nicht-Spieler-Befehlsquellen und Spieler ohne verfügbare Übersetzung verwenden `global.language`, standardmäßig `zh_cn`.
- Eingebaute Sprachen: `zh_cn`, `zh_tw`, `en_us`, `ja_jp`, `ko_kr`, `de_de`, `fr_fr`, `es_es`, `pt_br`, `ru_ru`. Andere Regionen derselben Sprache verwenden die entsprechende Übersetzung, z. B. verwendet `zh_hk` Traditionelles Chinesisch, `es_mx` Spanisch und `en_gb` Englisch.
- In `lang/<Sprachcode>.yml` im Datenverzeichnis können einzelne Texte überschrieben oder neue Sprachen hinzugefügt werden, z. B. `lang/fr_ca.yml`. Platzhalter wie `{world}` und MiniMessage-Tags beibehalten, dann speichern und `/eclean reload` ausführen. Fehlende oder inkompatible Einträge fallen auf die eingebaute Sprache oder die Serversprache zurück; fehlerhafte zusätzliche Sprachdateien werden mit einer Warnung protokolliert und übersprungen, vorhandene Übersetzungsdateien werden nicht überschrieben.
- Entitäts- und Gegenstandsnamen verwenden die Minecraft-Übersetzung; Spiel-IDs und Konfigurationsschlüssel werden nicht übersetzt. Die Papierkorb-Suche unterstützt Vanilla-Namen in der Clientsprache, englische Namen und Gegenstands-IDs; benutzerdefinierte Übersetzungen aus Client-Ressourcenpaketen oder Mods sind nicht im Vanilla-Suchindex enthalten.
- Die Menüfarben werden durch die drei Farbtags in `advanced.menu` gesteuert; die Metadaten der Gegenstände selbst werden nicht verändert.

## Planung, Scans und weiteres Verhalten

- Bereinigung und Statistik scannen Chunks batchweise; standardmäßig werden höchstens 100 Chunks pro Batch verarbeitet, und nach Abschluss eines Batches wird 10 Ticks gewartet, bevor der nächste übergeben wird. Die Bereinigung überspringt entladene Chunks und zählt sie im Ergebnis mit; die Statistik meldet eine fehlgeschlagene Erfassung, wenn ein Chunk entladen wird oder eine Aufgabe fehlschlägt, und behält den letzten vollständigen Cache.
- Fabric und NeoForge lassen den Server weiterlaufen, um die zeitgesteuerte Bereinigung auszuführen, wenn ein Bereinigungsmodul aktiviert und `cleanup.cleanWhenNoPlayers: true` gesetzt ist; andernfalls gilt die Einstellung `pause-when-empty-seconds`. Noch laufende manuelle Bereinigungen werden zuerst abgeschlossen.
- Die Updateprüfung läuft erstmals etwa 20 Sekunden nach dem Start oder nach dem Aktivieren und danach alle 6 Stunden. Versionen werden nach SemVer verglichen, ein Präfix `v` ist zulässig; stabile Versionen melden nur neuere stabile Versionen, Vorabversionen können auch neuere Vorabversionen melden. Fehlgeschlagene Prüfungen werden gedrosselt gemeldet; Updates werden weder automatisch heruntergeladen noch installiert.

## Nächste Schritte

- Befehle, Parameter und Menübedienung: [Befehle und Menüs](Commands.md)
- Berechtigungsknoten und Autorisierungsbeispiele: [Berechtigungen](Permissions.md)
- Statistiken in TAB und Scoreboards anzeigen: [PlaceholderAPI-Platzhalter](Placeholders.md)
- Einheitliche Regeln für mehrere Backend-Server: [Zentrale Velocity-Konfiguration](Velocity.md)
