# Zentrale Velocity-Konfiguration

[Zurück zur Startseite](index.md) · [Konfiguration](Configuration.md)

Das Velocity-Plugin prüft, veröffentlicht und verteilt ausschließlich Konfigurationen. **Die Bereinigung wird weiterhin von den einzelnen Backend-Servern ausgeführt**; der Proxy scannt keine Entitäten und führt keine Befehle remote aus. Verwenden Sie Velocity 4.4.2 und Java 25. Diese Funktion befindet sich derzeit in der Beta-Phase; testen Sie sie zunächst mit einem oder zwei unkritischen Backend-Servern auf der Allowlist.

## Wann Sie diese Seite benötigen

- Wenn Sie nur einen Backend-Server haben oder jeder Backend-Server seine eigenen Regeln verwaltet: Eine zentrale Konfiguration ist nicht erforderlich; konfigurieren Sie lokal auf den Backend-Servern wie unter [Konfiguration](Configuration.md) beschrieben.
- Wenn Sie mehrere Backend-Server haben und einheitliche Regeln, einen Testlauf auf einem Teil der Server und bei Problemen einen gemeinsamen Rollback möchten: Lesen Sie weiter.

Selbst bei aktivierter zentraler Konfiguration findet die Bereinigung weiterhin auf den Backend-Servern statt; wenn der Proxy die Verbindung verliert, verwenden die Backend-Server weiterhin den zuletzt angewendeten verwalteten Regelsatz, bis Sie ausdrücklich zur lokalen Verwaltung zurückkehren.

## Begriffe

| Begriff | Bedeutung |
| --- | --- |
| Entwurf | Konfiguration unter `config-sync/draft/` auf dem Proxy; das Speichern eines Entwurfs veröffentlicht ihn nicht automatisch |
| Vorschau | Validiert den Entwurf, listet Ziel-Backend-Server, Ausschlüsse und Änderungen auf und gibt einen Bestätigungscode zurück; wendet nichts an |
| Veröffentlichung | Veröffentlicht die geprüften Regeln mit dem Bestätigungscode als neue Version |
| Version | Versionsnummer, die bei jeder Veröffentlichung erhöht wird; Backend-Server rufen anhand der Version ab |
| Gestaffelte Auslieferung / Pilot | Zuerst werden neue Regeln an einen Teil der Backend-Server ausgeliefert; nach Bestätigung werden sie auf die übrigen Backend-Server ausgeweitet |
| Verwalteter Snapshot | Die letzte vom Backend-Server erfolgreich angewendete Proxy-Regel; bleibt nach einem Verbindungsabbruch oder Neustart des Proxys weiterhin verwendbar |
| Rückgabe an die lokale Verwaltung | Der Backend-Server verwendet nicht mehr den verwalteten Snapshot und nutzt wieder seine eigene lokale Konfiguration |

## Installation und Verzeichnisse

1. Legen Sie die Universal-JAR von EClean in `plugins/` von Velocity; die `plugins/`-Verzeichnisse der Paper-, Folia- und Purpur-Backend-Server verwenden dieselbe JAR. Fabric- und NeoForge-Backend-Server installieren die Mod-JAR aus demselben Release, die zu ihrem Loader und ihrer Spielversion passt. Entfernen Sie ältere EClean-JARs vor dem Neustart.
2. Nach dem Start von Velocity werden Vorlagen unter `plugins/eclean/config-sync/` erzeugt. Das Verzeichnis sieht ungefähr so aus:

```text
plugins/eclean/config-sync/
├── settings.yml          # Proxy-Listener und Backend-Registrierung
├── draft/
│   ├── default.yml       # Netzwerkweite Basisregeln
│   ├── scope.yml         # Welche Backends Änderungen erhalten
│   ├── groups/           # Optional: Gruppen-Überschreibungen
│   └── servers/          # Optional: Überschreibungen pro Server
└── state.json            # Wird zur Laufzeit erzeugt: Veröffentlichungsverlauf und Status
```

3. Jeder Backend-Server, der synchronisiert werden soll, verwendet ein **eigenes zufälliges Token** (mindestens 32 URL-sichere Zeichen), das Velocity und dem jeweiligen Backend-Server über Prozess-Umgebungsvariablen übergeben wird. Schreiben Sie Token-Werte niemals in Konfigurationen, Befehle, Logs oder in die Versionsverwaltung.

Zwei Möglichkeiten, ein Token zu generieren:

```bash
# Linux / macOS
openssl rand -hex 32
```

```powershell
# PowerShell 7 / .NET
[Convert]::ToHexString([Security.Cryptography.RandomNumberGenerator]::GetBytes(32)).ToLowerInvariant()
```

### Umgebungsvariablen setzen

Der Proxy-Prozess muss alle in `settings.yml` aufgeführten Token-Variablen der Backend-Server sehen; jeder Backend-Server-Prozess muss die Variable sehen, die in seiner eigenen `sync.yml` unter `token-env` angegeben ist. Variablennamen können frei gewählt werden, müssen aber `[A-Za-z_][A-Za-z0-9_]{0,127}` entsprechen; in den Konfigurationsdateien steht der Variablenname, nicht der Token-Wert.

Linux (systemd)-Beispiel:

```text
# /etc/eclean-sync.env, Rechte 600
ECLEAN_SYNC_SURVIVAL_TOKEN=<erzeugte lange Zufallszeichenkette>
ECLEAN_SYNC_LOBBY_TOKEN=<andere lange Zufallszeichenkette>
```

```ini
# In der systemd-Unit
EnvironmentFile=/etc/eclean-sync.env
```

Windows-Beispiel:

```powershell
setx ECLEAN_SYNC_SURVIVAL_TOKEN "<erzeugte lange Zufallszeichenkette>"
```

`setx` wirkt sich nur auf Prozesse aus, die danach gestartet werden; öffnen Sie nach dem Setzen das Terminal neu und starten Sie Velocity und die Backend-Server neu. Bei einem Server mit Panel-Verwaltung fügen Sie dieselbe Variable im Bereich für Umgebungsvariablen der Starteinstellungen hinzu und starten den Prozess anschließend neu.

## Minimaler Einstieg: Zuerst einen Backend-Server anbinden

Das folgende Beispiel verwendet den Backend-Namen `survival` und den Namen der Token-Variable `ECLEAN_SYNC_SURVIVAL_TOKEN`.

### 1. Proxy-Listener konfigurieren

Bearbeiten Sie die `plugins/eclean/config-sync/settings.yml` von Velocity:

```yaml
enabled: true
bind: 127.0.0.1
port: 8798
backends:
  survival: ECLEAN_SYNC_SURVIVAL_TOKEN
```

- Die Schlüssel in `backends` müssen genau mit den in Velocity registrierten Backend-Namen übereinstimmen. Backend-Namen dürfen nur Kleinbuchstaben, Ziffern, Punkte, Unterstriche oder Bindestriche enthalten und müssen mit einem Buchstaben oder einer Ziffer beginnen.
- Ein Backend-Server darf nur sein eigenes Token verwenden; verschiedene Backend-Server können sich kein Token teilen.
- Standardmäßig ist `enabled: false`; es wird nicht gelauscht. `bind: 127.0.0.1` akzeptiert nur lokale Loopback-Verbindungen; für Verbindungen zwischen Hosts siehe „Hostübergreifende Verbindungen und HTTPS“ weiter unten.

### 2. Backend-Synchronisierung konfigurieren

Erstellen Sie in jedem Backend-Server, der synchronisiert werden soll, eine `sync.yml` im EClean-Datenverzeichnis (`plugins/EClean-Modern/` bei Paper / Folia / Purpur, `config/eclean/` bei Fabric / NeoForge):

```yaml
enabled: true
endpoint: http://127.0.0.1:8798
server-id: survival
token-env: ECLEAN_SYNC_SURVIVAL_TOKEN
poll-seconds: 30
use-local-on-start: false
```

- `server-id` muss mit einem Schlüssel in `backends` des Proxys übereinstimmen.
- `token-env` ist der Name der Umgebungsvariablen im Prozess dieses Backend-Servers.
- `endpoint` enthält nur Schema, Host und optional den Port; der Pfad darf nur leer oder `/` sein und keine Parameter, Fragmente oder Benutzerinformationen enthalten. HTTP ist nur für `localhost`, `127.0.0.1` oder `[::1]` zulässig.
- `poll-seconds` kann auf 5–3600 Sekunden gesetzt werden.
- `use-local-on-start: true` kann nicht zusammen mit `enabled: true` verwendet werden.

### 3. Entwurf schreiben und Geltungsbereich wählen

Die `config-sync/draft/default.yml` des Proxys enthält die netzwerkweiten Basisregeln; die folgenden vier Schalter müssen ausdrücklich gesetzt werden. In der Vorlage sind alle `false`:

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

Das obige Beispiel bereinigt nur gedroppte Steine und behält den Papierkorb. Sie können vollständigere Regeln mit den Feldern aus [Konfiguration](Configuration.md) schreiben.

Nur diese Abschnitte können synchronisiert werden: `cleanup`, `drop`, `living`, `chunkDensity`, `trashcan` und `perWorld`. Sprache, Berechtigungen, Scheduler-Kapazität, Updateprüfung und Verbindungszugangsdaten werden weiterhin lokal auf den Backend-Servern verwaltet.

Die `config-sync/draft/scope.yml` bestimmt, wer die Konfiguration erhält:

```yaml
mode: allowlist
servers: [survival]
```

- `allowlist` ist der Standardmodus der Vorlage; eine leere Liste bedeutet, dass niemand Konfigurationen erhält.
- `denylist` sendet an alle für die Synchronisierung registrierten Backend-Server, die nicht ausgeschlossen sind.
- Backend-Server, die nicht für die Synchronisierung registriert sind, erhalten niemals Konfigurationen.
- Hierbei handelt es sich um Velocity-Backend-Namen, nicht um Weltnamen; Wildcards werden nicht unterstützt.

### 4. Vorschau, Veröffentlichung und Bestätigung

Führen Sie diese Befehle in der **Velocity-Konsole** aus:

```text
/eclnetwork config preview
/eclnetwork config publish <Bestätigungscode>
/eclnetwork config status
```

- Das Speichern eines Entwurfs veröffentlicht ihn nicht automatisch.
- `preview` validiert den Entwurf, listet Ziele, ausgeschlossene Server und Änderungen pro Server auf und gibt einen Bestätigungscode zurück; es wird nichts angewendet.
- `publish` veröffentlicht die geprüften Regeln. Nach Änderungen am Entwurf ist eine erneute Vorschau erforderlich; Bestätigungscodes sind nur kurze Zeit gültig.
- `status` zeigt die Zielversion, die letzte Abfrage, die tatsächlich angewendete Version sowie die Grundcodes für Ablehnungen durch Backend-Server. Keine Meldung bedeutet nicht, dass die Regeln angewendet wurden.
- Die Ausführung im Spiel erfordert die Proxy-Berechtigung `eclean.network.config`; die Proxy-Konsole ist immer verfügbar.

Die Anbindung ist erst erfolgreich, wenn `status` anzeigt, dass der Backend-Server die Zielversion angewendet hat. Wenn eine Ablehnung angezeigt wird, prüfen Sie zuerst den Grundcode und danach Token, Backend-Namen, Geltungsbereich und Inhalt der Konfiguration.

## Entwürfe, Überschreibungen und Zusammenführung

Dateien unter `draft/`:

- `default.yml`: netzwerkweite Basisregeln.
- `scope.yml`: wählt Ziel-Backend-Server und Gruppen aus.
- `groups/<Gruppen-ID>.yml`: optional, Überschreibungen pro Gruppe.
- `servers/<Backendname>.yml`: optional, Überschreibungen pro Backend-Server.

Reihenfolge der Anwendung: Zuerst wird `default.yml` angewendet, dann die passenden Gruppen in der Reihenfolge, in der sie in `scope.yml` aufgeführt sind (spätere Gruppen haben Vorrang), und zuletzt die Überschreibungen pro Backend-Server. Maps werden Schlüssel für Schlüssel zusammengeführt; Listen und Skalare werden vollständig ersetzt. Mit `{}` können Sie eine verschachtelte Map leeren, mit `[]` eine Liste. Bei reihenfolgeabhängigen Regeln sollten Sie diese in der Überschreibung zuerst leeren und dann in der gewünschten Reihenfolge neu schreiben.

Beispiel:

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

Die `matchers` in der Gruppe `gameplay` **ersetzen** die Standard-`matchers` vollständig; sie werden nicht angehängt. Die `intervalSeconds` in `survival` überschreiben nur diesen Backend-Server.

## Normale Veröffentlichung, Rollback und Verlauf

| Befehl | Verhalten |
| --- | --- |
| `/eclnetwork config preview` | Validiert den Entwurf, listet Ziele, ausgeschlossene Server und Änderungen pro Server auf und gibt einen Bestätigungscode zurück; wendet nichts an |
| `/eclnetwork config publish <Bestätigungscode>` | Veröffentlicht die geprüften Regeln |
| `/eclnetwork config status` | Zeigt Zielversion, letzte Abfrage, tatsächlich angewendete Version und Ablehnungsgründe an |
| `/eclnetwork config history [Version]` | Zeigt gespeicherte veröffentlichte Versionen an oder öffnet die Auditdetails einer angegebenen Version |
| `/eclnetwork config rollback <Version>` | Zeigt eine Vorschau des Rollbacks an |
| `/eclnetwork config rollback <Version> <Bestätigungscode>` | Veröffentlicht diesen Rollback als höhere Version |

Ein normaler Versions-Rollback stellt Regeln nur für Backend-Server wieder her, die **aktuell für die Synchronisierung zugelassen sind und auch in der älteren Version enthalten waren**; ausgeschlossene Server werden nicht erneut einbezogen, und aktuelle Ziele, die in der älteren Version nicht aufgezeichnet wurden, werden nicht geändert. Ein Rollback erzeugt eine höhere Version, sodass betroffene Backend-Server, die vorübergehend offline sind, sie nach dem Verbindungsaufbau abrufen können. Ein Rollback **kann bereits entfernte Entitäten oder Gegenstände nicht wiederherstellen**.

Bevor Sie das Velocity-Plugin aktualisieren, sichern Sie `plugins/eclean/config-sync/state.json`. Neuere Versionen können vorhandene Beta-Archive lesen und setzen die Publisher-Identität nicht zurück; ältere Plugin-Versionen können von neueren Versionen geschriebene Archive nicht lesen. Ersetzen Sie ein neueres Archiv nicht direkt durch eine ältere Sicherung, da Backend-Server eine niedrigere Version nicht akzeptieren.

## Gestaffelte Auslieferung

Wenn bei zwei oder mehr verwalteten Backend-Servern Regeln geändert werden sollen, können Sie die neuen Regeln zunächst auf einem Teil der Server testen.

- Stellen Sie bei der ersten Anbindung zuerst mit einer normalen `publish`-Veröffentlichung eine Basislinie her.
- Eine gestaffelte Auslieferung ändert den veröffentlichten Backend-Bereich nicht; Pilot-Backend-Server können nur aus den Servern ausgewählt werden, deren Regeln sich tatsächlich ändern, und mindestens ein Backend-Server muss für die Ausweitung übrig bleiben.
- Um verwaltete Backend-Server hinzuzufügen oder zu entfernen, führen Sie separat eine normale Veröffentlichung aus.
- Wenn Sie den Entwurf nach dem Start der gestaffelten Auslieferung bearbeiten, ändert das die eingefrorenen Regeln nicht.

| Befehl | Verhalten |
| --- | --- |
| `/eclnetwork config rollout preview <Backend1,Backend2>` | Zeigt Regelunterschiede, Pilot-Backend-Server und Backend-Server, die noch keine Regeln erhalten, in der Vorschau an |
| `/eclnetwork config rollout start <Backend1,Backend2> <Bestätigungscode>` | Friert die geprüften Regeln ein und sendet sie nur an die Pilot-Backend-Server; Regeln und Zielversion der übrigen Server bleiben unverändert |
| `/eclnetwork config rollout status` | Zeigt die Phase der gestaffelten Auslieferung und für jeden Pilot-Backend-Server den Status „angewendet“, „abgelehnt“ oder „nicht gemeldet“ |
| `/eclnetwork config rollout promote [Bestätigungscode]` | Ohne Bestätigungscode wird zuerst eine Vorschau angezeigt; die Ausweitung ist erst möglich, wenn alle Pilot-Backend-Server bestätigt haben, dass sie die Konfiguration derselben Phase angewendet haben |
| `/eclnetwork config rollout rollback [Bestätigungscode]` | Ohne Bestätigungscode wird zuerst eine Vorschau angezeigt; vor der Ausweitung werden nur die Pilot-Backend-Server wiederhergestellt, danach nur die von dieser Auslieferung betroffenen Server |

Ein vollständiges Beispiel für den Ablauf:

1. Mit einer normalen `publish`-Veröffentlichung eine Basislinie herstellen und bestätigen, dass alle verwalteten Backend-Server sie angewendet haben.
2. Den Entwurf ändern, `rollout preview survival-1,survival-2` und anschließend `rollout start survival-1,survival-2 <Bestätigungscode>` ausführen.
3. Mit `rollout status` oder `config status` warten, bis die Pilot-Backend-Server melden, dass sie die Regeln angewendet haben.
4. Wenn die Pilot-Backend-Server in Ordnung sind: zuerst `rollout promote` zur Vorschau ausführen, dann `rollout promote <Bestätigungscode>`, um die Regeln auf die übrigen Server auszuweiten.
5. Wenn bei den Pilot-Backend-Servern Probleme auftreten: zuerst `rollout rollback` zur Vorschau ausführen, dann `rollout rollback <Bestätigungscode>`. Ein Rollback kann bereits entfernte Entitäten oder Gegenstände nicht wiederherstellen.

Eine Ausweitung ist nicht möglich, solange ein Pilot-Backend-Server die Phase ablehnt oder die Version dieser Phase nicht gemeldet hat; der Proxy erweitert den Bereich auch nicht automatisch. Ein Neustart des Proxys behält den Plan bei, die Pilot-Backend-Server müssen jedoch erneut melden. Eine normale Veröffentlichung ist erst zulässig, nachdem die Phase der gestaffelten Auslieferung abgeschlossen oder abgebrochen wurde; nach einer neueren Veröffentlichung kann für die vorherige gestaffelte Auslieferung kein eingeschränkter Rollback mehr verwendet werden. Mit `config history <Version>` sehen Sie Ausführenden, Ziele und geänderte Felder einer Phase.

## Verbindungsabbruch, Ausschluss und Rückgabe an die lokale Verwaltung

- Ein Backend-Server meldet eine Version erst als angewendet, nachdem die Validierung erfolgreich war und der Snapshot gespeichert wurde. Schlägt Validierung, Schreiben oder Aktivierung fehl, bleiben die letzten gültigen Regeln erhalten.
- Ein Verbindungsabbruch des Proxys, das Entfernen eines Backend-Servers aus der Liste oder `enabled: false` in der `sync.yml` des Backend-Servers **stoppt nur zukünftige Aktualisierungen**; der Server kehrt nicht zur lokalen Konfiguration zurück, und der gültige Snapshot bleibt auch nach einem Neustart verwendbar.
- Vor der ersten Synchronisierung verwendet ein Backend-Server weiterhin seine gültige lokale Konfiguration.
- Statusmeldungen werden nach einem Neustart des Proxys nach und nach erneut gesammelt; Veröffentlichungen und Verlauf werden im Datenverzeichnis des Proxys gespeichert. Leeren Sie den Veröffentlichungsstatus nicht manuell, um einen „Rollback“ durchzuführen.

Um ausdrücklich zur lokalen Verwaltung zurückzukehren:

1. Prüfen Sie zuerst die lokale Konfiguration des Backend-Servers und stellen Sie sicher, dass die Regeln korrekt sind.
2. Setzen Sie in der `sync.yml` des Backend-Servers beides:

   ```yaml
   enabled: false
   use-local-on-start: true
   ```

3. Starten Sie den Backend-Server neu. Der verwaltete Snapshot wird erst entfernt, nachdem die lokale Konfiguration validiert und aktiviert wurde.

Ein verwalteter Snapshot ist gleichzeitig an die Proxy-Adresse, die Backend-ID und die dauerhafte Identität im Veröffentlichungsverlauf des Proxys gebunden. Selbst wenn ein Proxy unter derselben Adresse neu aufgebaut wird, kann ein neuer Publisher den alten Snapshot nicht überschreiben. Sichern Sie bei einer Migration den Veröffentlichungsverlauf des Proxys und bewahren Sie ihn auf; wenn Sie die Quelle tatsächlich ändern möchten, kehren Sie zuerst wie oben beschrieben zur lokalen Verwaltung zurück und aktivieren Sie dann die Synchronisierung erneut.

Solange die Verwaltung aktiv ist, kann ein Backend-Server seine lokale Sprache und andere lokale Felder neu laden, ersetzt aber nicht die vom Proxy gelieferten Regeln.

## Hostübergreifende Verbindungen und HTTPS

Standardmäßig wird nur auf `127.0.0.1` gelauscht. Für Verbindungen zwischen Hosts:

- Beschränken Sie die Listen-Adresse auf ein reines Backend-Netzwerk und lassen Sie in der Firewall nur Backend-Server zu;
- Konfigurieren Sie TLS auf dem Proxy:

```yaml
tls:
  key-store: sync.p12
  password-env: ECLEAN_SYNC_TLS_PASSWORD
```

- `key-store` ist eine PKCS#12-Datei mit einem Pfad relativ zum Verzeichnis `config-sync/`; `password-env` ist der Name der Umgebungsvariablen, die das Keystore-Passwort enthält.
- Der Hostname des Zertifikats muss mit der HTTPS-Domain übereinstimmen, die die Backend-Server verwenden, und die Zertifikatskette muss von den JVMs der Backend-Server vertraut werden; deaktivieren Sie die Zertifikatsprüfung nicht.
- Ändern Sie `endpoint` der Backend-Server in `https://ihre-domain:8798`.
- Mit `keytool` können Sie ein PKCS#12-Zertifikat erzeugen; setzen Sie `CN` und `SAN` auf die Domain, die die Backend-Server verwenden.

Wenn der Proxy-Listener an eine Nicht-Loopback-Adresse gebunden ist, muss TLS konfiguriert sein; HTTP auf der Backend-Seite ist nur für Loopback-Adressen zulässig, verwenden Sie daher für Verbindungen zwischen Hosts HTTPS.

## Fehlerbehebung

**Ein Backend-Server ruft keine Konfiguration ab**

Prüfen Sie: ob `enabled` in der `settings.yml` des Proxys `true` ist und `bind`/`port` erreichbar sind; ob die Schlüssel in `backends` mit den in Velocity registrierten Backend-Namen übereinstimmen; ob Proxy und Backend-Server die entsprechenden Umgebungsvariablen sehen; ob jedes Token unterschiedlich ist; ob `server-id`, `token-env` und `endpoint` in der `sync.yml` des Backend-Servers korrekt sind; ob die `allowlist` in `scope.yml` diesen Backend-Server enthält; und ob `enabled` in der `sync.yml` des Backend-Servers `true` ist.

**`status` zeigt eine Ablehnung oder keine Meldung**

`status` zeigt den Grundcode für eine Ablehnung an. Keine Meldung bedeutet nicht, dass die Regeln angewendet wurden; nach einem Neustart des Proxys werden Statusmeldungen nach und nach erneut gesammelt. Beheben Sie zuerst die Ursache gemäß Grundcode und zeigen Sie danach erneut eine Vorschau an und veröffentlichen Sie erneut.

**`preview` schlägt fehl**

Prüfen Sie die YAML-Syntax, ob in `default.yml` die vier `enabled`-Schalter ausdrücklich gesetzt sind, ob Felder enthalten sind, die nicht synchronisiert werden dürfen, ob Modus und Backend-Namen in `scope.yml` gültig sind und ob Token und `endpoint` den Anforderungen entsprechen. Die Fehlermeldungen nennen das konkrete Problem.

**`publish` meldet einen ungültigen Bestätigungscode**

Bestätigungscodes sind nur kurze Zeit gültig; wenn sich der Entwurf nach der Vorschau geändert hat, ist eine erneute Vorschau erforderlich. Führen Sie `preview` erneut aus und veröffentlichen Sie dann mit dem neuen Bestätigungscode.

**Backend-Server behalten nach einem Verbindungsabbruch des Proxys die alten Regeln**

Dies ist erwartetes Verhalten: Der verwaltete Snapshot bleibt wirksam. Um zur lokalen Konfiguration zurückzukehren, setzen Sie gemäß „Rückgabe an die lokale Verwaltung“ `enabled: false` und `use-local-on-start: true` und starten Sie den Server neu.

**Entitäten sind nach einem Rollback nicht zurückgekehrt**

Ein Rollback stellt nur Regeln wieder her; bereits entfernte Entitäten oder Gegenstände werden nicht wiederhergestellt.

**Alter Status kann nach einem Upgrade nicht gelesen werden**

Sichern Sie `state.json` vor dem Upgrade; ältere Plugin-Versionen können von neueren Versionen geschriebene Archive nicht lesen. Ersetzen Sie ein neueres Archiv daher nicht direkt durch eine ältere Sicherung.

## Befehlsberechtigungen und Sprache

- Die Konfigurationsbefehle des Proxys lauten `/eclnetwork ...`. Die Proxy-Konsole ist immer verfügbar; die Ausführung im Spiel erfordert die Proxy-Berechtigung `eclean.network.config`. Berechtigungen von Backend-Servern gewähren keine Proxy-Berechtigungen.
- Die Verwaltungsbefehle des Proxys unterstützen vereinfachtes Chinesisch und Englisch; Spieler verwenden ihre Clientsprache, die Konsole die JVM-Sprache des Proxys, und wenn keine Übereinstimmung gefunden wird, wird Englisch verwendet. Die bestehende Mehrsprachigkeit der Backend-Server bleibt unberührt.

## Nächste Schritte

- Lokale Konfigurationsfelder und vollständige Beispiele: [Konfiguration](Configuration.md)
- Befehle und Menüs: [Befehle und Menüs](Commands.md)
- Berechtigungsknoten: [Berechtigungen](Permissions.md)
