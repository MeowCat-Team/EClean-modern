# Berechtigungen

[Zurück zur Startseite](index.md) · [Befehle und Menüs](Commands.md)

EClean registriert für jeden Befehl und jede Aktion eine eigene Berechtigung, standardmäßig alle für OPs. `eclean.admin` ist eine Gesamtverwaltungsberechtigung zur Kompatibilität mit älteren Versionen und gewährt alle Fähigkeiten; `eclean.trash` entspricht dem Öffnen des Papierkorbs.

## Zwei leicht zu übersehende Punkte

**1. „Vorschau“ lässt sich nicht ohne „Ausführen“ vergeben**

`--preview` erfordert zwei Berechtigungen: die Berechtigung für das jeweilige Bereinigungsziel und zusätzlich `eclean.command.clean.preview`. Dieselbe Zielberechtigung erlaubt jedoch auch die direkte Ausführung einer echten Bereinigung. Werden z. B. `eclean.command.clean.all` und `eclean.command.clean.preview` zusammen vergeben, kann die Person sowohl die Vorschau nutzen als auch `/eclean clean` direkt ausführen.

Wenn Sie nicht möchten, dass jemand eine Bereinigung ausführt, vergeben Sie keine Berechtigung für das Bereinigungsziel; dann kann die Person auch `--preview` nicht verwenden.

**2. Übergeordnete Berechtigungen enthalten nicht unbedingt alle untergeordneten**

| Übergeordnete Berechtigung | Gewährt | Gewährt nicht |
| --- | --- | --- |
| `eclean.command.clean` | `clean.all`, `clean.entity`, `clean.drop`, `clean.chunk` | `clean.preview`, `clean.trash` |
| `eclean.command.stats` | `stats.self`, `stats.world`, `stats.gui` | — |
| `eclean.command.status` | `status.world`, `status.all` | — |
| `eclean.command.entity` | `entity.self`, `entity.world`, `entity.chunk` | — |
| `eclean.command.top` | `top.entity`, `top.chunk` | — |
| `eclean.command.trash` | `trash.open`, `trash.stats` | — |
| `eclean.command.show` | Öffnet das Menü für dichte Entitätsbestände | `show.teleport`, `show.clean` |

`stats gui <Weltname>` benötigt für andere Welten gleichzeitig `stats.gui` und `stats.world`.

## Berechtigungen für Nicht-OPs vergeben (LuckPerms-Beispiel)

Die folgenden Befehle verwenden LuckPerms als Beispiel; andere Berechtigungs-Plugins verwenden dieselben Berechtigungsknoten, nur die Befehlssyntax unterscheidet sich. Ersetzen Sie den Gruppennamen durch Ihren eigenen Gruppennamen.

### Gruppe für schreibgeschützte Inspektionen

Kann Statistiken, Status, Ranglisten, Entitätsverteilung, Bereinigungsverlauf und das Menü für dichte Entitätsbestände anzeigen, aber weder bereinigen noch teleportieren oder löschen:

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

`show` erlaubt nur das Öffnen des Menüs für dichte Entitätsbestände; Teleportieren und Löschen im Menü erfordern zusätzlich `show.teleport` bzw. `show.clean`, die hier nicht vergeben werden.

### Gruppe für diensthabende Moderatoren

Kann Bereinigungen in der Vorschau ansehen und ausführen sowie Verlauf und Statistiken einsehen:

```text
/lp group moderator permission set eclean.command.clean.all true
/lp group moderator permission set eclean.command.clean.preview true
/lp group moderator permission set eclean.command.history true
/lp group moderator permission set eclean.command.stats.self true
/lp group moderator permission set eclean.command.stats.world true
/lp group moderator permission set eclean.command.stats.gui true
```

Hinweis: Diese Gruppe kann `/eclean clean` tatsächlich ausführen, nicht nur eine Vorschau anzeigen. Wenn nur eine bestimmte Bereinigungsart erlaubt werden soll, `clean.all` durch `clean.drop`, `clean.entity` oder `clean.chunk` ersetzen.

### Papierkorb-Helfergruppe

```text
/lp group helper permission set eclean.command.trash.open true
/lp group helper permission set eclean.command.trash.stats true
/lp group helper permission set eclean.alerts true
```

Wenn das Leeren des Papierkorbs erlaubt werden soll, zusätzlich `eclean.command.clean.trash` vergeben.

### Administratorengruppe

```text
/lp group admin permission set eclean.admin true
```

Alternativ direkt OP verwenden. `eclean.admin` gewährt alle Fähigkeiten von EClean.

Nach der Vergabe kann ein Spieler `/eclean` eingeben; die Vervollständigungsliste zeigt nur Befehle, für die er berechtigt ist. Mit dem Prüfbefehl des Berechtigungs-Plugins lässt sich bestätigen, ob ein Knoten wirksam ist.

## Übersicht der Berechtigungsknoten

### Bereinigung

| Berechtigungsknoten | Erlaubte Aktion |
| --- | --- |
| `eclean.command.clean` | Übergeordnete Berechtigung: gewährt Ausführungsrechte für `all`, `entity`, `drop`, `chunk`; enthält nicht `preview` und `clean.trash` |
| `eclean.command.clean.all` | Vollständige Bereinigung ausführen, einschließlich `/eclean clean` und `/eclean clean all ...` |
| `eclean.command.clean.entity` | Kreaturenbereinigung ausführen |
| `eclean.command.clean.drop` | Bereinigung gedroppter Gegenstände ausführen |
| `eclean.command.clean.chunk` | Bereinigung von Entitäten in dichten Chunks ausführen |
| `eclean.command.clean.preview` | `--preview` verwenden; erfordert zusätzlich die Berechtigung für das jeweilige Bereinigungsziel |
| `eclean.command.clean.trash` | Gemeinsamen Papierkorb leeren |

### Konfiguration und Wartung

| Berechtigungsknoten | Erlaubte Aktion |
| --- | --- |
| `eclean.command.config` | Konfiguration anzeigen, validieren und vergleichen, Profil wechseln |
| `eclean.command.reload` | Konfiguration und Sprache neu laden |
| `eclean.command.debug` | Debugmeldungen umschalten |

### Statistiken und Abfragen

| Berechtigungsknoten | Erlaubte Aktion |
| --- | --- |
| `eclean.command.stats` | Übergeordnete Berechtigung: gewährt `stats.self`, `stats.world`, `stats.gui` |
| `eclean.command.stats.self` | Statistiken der aktuellen Welt anzeigen |
| `eclean.command.stats.world` | Statistiken der angegebenen Welt anzeigen; wird auch für `stats gui <Welt>` bei anderen Welten benötigt |
| `eclean.command.stats.gui` | Statistikmenü öffnen |
| `eclean.command.status.world` | Status der angegebenen Welt anzeigen |
| `eclean.command.status.all` | Status des gesamten Servers anzeigen |
| `eclean.command.entity.self` | Entitätsverteilung der aktuellen Welt abfragen |
| `eclean.command.entity.world` | Entitätsverteilung der angegebenen Welt abfragen |
| `eclean.command.entity.chunk` | Entitätsdetails des angegebenen Chunks abfragen |
| `eclean.command.players` | Koordinaten der Online-Spieler anzeigen |
| `eclean.command.top.entity` | Rangliste der Entitätstypen anzeigen |
| `eclean.command.top.chunk` | Rangliste der Chunks anzeigen |
| `eclean.command.history` | Bereinigungsverlauf anzeigen |

### Menüs, Teleport und Papierkorb

| Berechtigungsknoten | Erlaubte Aktion |
| --- | --- |
| `eclean.command.show` | Menü für dichte Entitätsbestände öffnen |
| `eclean.command.show.teleport` | Im Menü für dichte Entitätsbestände teleportieren |
| `eclean.command.show.clean` | Im Menü für dichte Entitätsbestände Entitäten löschen |
| `eclean.command.teleport` | `/eclean tp` zum Teleportieren verwenden |
| `eclean.command.trash` | Übergeordnete Berechtigung: gewährt `trash.open`, `trash.stats` |
| `eclean.command.trash.open` | Gemeinsamen Papierkorb öffnen; altes Alias `eclean.trash` |
| `eclean.command.trash.stats` | Papierkorb-Statistiken anzeigen |
| `eclean.trash` | Alte Kompatibilitätsberechtigung, entspricht `eclean.command.trash.open` |
| `eclean.alerts` | Automatische Hinweise des Plugins erhalten (Mengenwarnungen für Entitäten und Dichtewarnungen) |

### Sonstiges

| Berechtigungsknoten | Erlaubte Aktion |
| --- | --- |
| `eclean.admin` | Gesamtverwaltungsberechtigung zur Kompatibilität mit älteren Versionen, gewährt alle Fähigkeiten |
| `eclean.network.config` | Konfigurationsbefehle auf der Velocity-Proxy-Seite verwenden; die Proxy-Konsole ist immer verfügbar |

Alte Aliasse bleiben kompatibel, z. B. `eclean.clean.*`, `eclean.stats`, `eclean.history`; für neue Konfigurationen wird empfohlen, nur die kanonischen Knoten aus der obigen Tabelle zu verwenden.

## Plattformunterschiede

- **Paper / Folia**: Verwenden Standard-Bukkit-Berechtigungen. Wenn ein Berechtigungs-Plugin eine Fähigkeit ausdrücklich entzieht (einschließlich ihrer übergeordneten Berechtigung oder eines Kompatibilitäts-Alias), hat die Ablehnung Vorrang vor anderen Aliasen, übergeordneten Berechtigungen oder `eclean.admin`. Die standardmäßige Ablehnung für nicht berechtigte Nicht-OP-Spieler verhindert nicht, dass ein Blattknoten einzeln vergeben wird.
- **Fabric**: Erfordert standardmäßig OP-Stufe 2; native Berechtigungskennungen wandeln den ersten Punkt in einen Doppelpunkt um, z. B. `eclean:command.clean.all`, `eclean:admin`; Kompatibilitäts-Aliasse werden nach derselben Regel umgewandelt.
- **NeoForge**: Registriert punktgetrennte Berechtigungsknoten in der nativen PermissionAPI. Der Standard-Handler unterstützt OP-Stufe 2 sowie Berechtigungen über übergeordnete Knoten, Kompatibilitäts-Aliasse und `eclean.admin`. Gibt ein benutzerdefinierter Berechtigungs-Handler für die aktuelle Fähigkeit einen booleschen Wert zurück, ist dieser das endgültige Ergebnis; EClean umgeht ein `false` nicht durch einen eigenen Fallback. In 26.3 / 26.4 wird `permissionHandler` in `config/neoforge-synced.toml` gesetzt; in 26.1.2 / 26.2 in `<Weltverzeichnis>/serverconfig/neoforge-server.toml`.
- **Velocity**: `eclean.network.config` erlaubt die Verwendung der Konfigurationsbefehle auf der Proxy-Seite; Berechtigungen von Backend-Servern gewähren keine Proxy-Berechtigungen.

## Vorgehen, wenn Berechtigungen nicht wirken

1. Prüfen Sie die Plattform-Schreibweise des Berechtigungsknotens: Paper / NeoForge verwenden punktgetrennte Knoten, Fabric die Doppelpunkt-Form, Velocity Proxy-Berechtigungen.
2. Stellen Sie sicher, dass nichts ausdrücklich entzogen wurde (auf Paper / Fabric hat die Ablehnung Vorrang vor anderen Berechtigungen).
3. Prüfen Sie, ob zusätzliche Berechtigungen fehlen: `--preview` erfordert `clean.preview`; das weltübergreifende Statistikmenü `stats.gui` + `stats.world`; Menü-Teleport/Löschen `show.teleport` / `show.clean`.
4. Wenn eine übergeordnete Berechtigung vergeben wurde, prüfen Sie, ob sie das gewünschte untergeordnete Recht tatsächlich enthält; `eclean.command.clean` enthält z. B. nicht `clean.preview`.
5. Nach Änderungen im Berechtigungs-Plugin prüfen, ob sie gespeichert wurden, und den Spieler erneut prüfen lassen; das Ergebnis über die Vervollständigungsliste von `/eclean` oder den Prüfbefehl des Berechtigungs-Plugins bestätigen.
6. Wenn NeoForge einen benutzerdefinierten Berechtigungs-Handler verwendet, prüfen Sie, ob dieser für die Fähigkeit `true` zurückgibt und nicht nur das Ergebnis des übergeordneten Knotens.

## Nächste Schritte

- Befehle und Parameter: [Befehle und Menüs](Commands.md)
- Konfigurationsfelder und Beispiele: [Konfiguration](Configuration.md)
- Platzhalter: [PlaceholderAPI-Platzhalter](Placeholders.md)
