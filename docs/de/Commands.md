# Befehle und Menüs

[Zurück zur Startseite](index.md) · [Konfiguration](Configuration.md)

Der Hauptbefehl auf Backend-Servern ist `/eclean`, das Alias lautet `/ecl`. Wenn `/ecl` mit anderen Plugins kollidiert, `/eclean` verwenden. Alle Befehle erfordern standardmäßig OP-Rechte; die vollständigen Berechtigungsknoten stehen unter [Berechtigungen](Permissions.md).

## Die drei wichtigsten Befehle

| Befehl | Wann verwenden | Beschreibung |
| --- | --- | --- |
| `/eclean clean --preview` | Nach Regeländerungen, vor dem Livegang | Zählt nur die Objekte, die bereinigt würden; löscht keine Entitäten, schreibt keinen Verlauf und ändert keinen Countdown |
| `/eclean clean` | Nach Bestätigung der Regeln sofort ausführen | Zeigt keinen Hinweis vor der Bereinigung und bereinigt direkt; Modulschalter und Welteinschränkungen gelten weiterhin |
| `/eclean reload` | Nach Konfigurationsänderungen | Prüft und wendet Konfiguration und Sprache an; bei einem Fehler bleibt die letzte gültige Konfiguration erhalten, die Zeitplanung geplanter Bereinigungen beginnt von vorn |

## Nach Konfigurationsänderungen zuerst prüfen

| Befehl | Zweck |
| --- | --- |
| `/eclean config show` | Aktuelles Profil und Pfade der Konfigurationsdateien anzeigen |
| `/eclean config validate` | Nur das aktuelle Profil und die Sprachdateien auf der Festplatte prüfen, ohne Änderungen anzuwenden |
| `/eclean config diff` | Unterschiede zwischen der Konfigurationsdatei und der aktuell wirksamen Konfiguration anzeigen, ohne neu zu laden |
| `/eclean config effective [Weltname]` | Aktuell wirksame Regeln, Weltüberschreibungen und Herkunft anzeigen |
| `/eclean config profile <normal\|dev>` | Profil wechseln und sofort neu laden |
| `/eclean reload` | Konfiguration und Sprachdateien neu laden |

`/eclean config` ohne Unterbefehl entspricht `show`. `validate` migriert nichts, legt keine Dateien an und aktiviert keine Dienste; `diff` zeigt nur Unterschiede an und macht Änderungen nicht wirksam. Ein Profilwechsel ersetzt den gesamten Regelsatz für die Bereinigung; die beiden Profile erben nicht voneinander.

## Aktuellen Serverzustand anzeigen

| Befehl | Zweck |
| --- | --- |
| `/eclean stats` | Entitäts- und Chunk-Statistiken der aktuellen Welt anzeigen (nur Spieler) |
| `/eclean stats <Weltname>` | Statistiken der angegebenen Welt anzeigen (auch für die Konsole) |
| `/eclean stats gui [Weltname]` | Statistikmenü öffnen (nur Spieler) |
| `/eclean status all` | Status aller Welten auf dem Server anzeigen |
| `/eclean status <Weltname>` | Status einer einzelnen Welt anzeigen |
| `/eclean top entity [Anzahl] [Weltname]` | Typen mit der höchsten Entitätsanzahl anzeigen |
| `/eclean top chunk [Anzahl] [Weltname]` | Chunks mit der höchsten Entitätsanzahl anzeigen |
| `/eclean entity <Entitätstyp> [Weltname] [Mindestanzahl]` | Verteilung dieses Typs über die Chunks anzeigen; nur Chunks mit einer Anzahl strikt größer als die Mindestanzahl werden angezeigt; Standard für die Mindestanzahl ist 0 |
| `/eclean entity <Entitätstyp> <Weltname> <ChunkX> <ChunkZ>` | Koordinaten der Entitäten dieses Typs im angegebenen Chunk anzeigen |
| `/eclean players` | Online-Spieler und ihre Koordinaten anzeigen |
| `/eclean show` | Statistikmenü für dichte Entitätsbestände öffnen (nur Spieler) |
| `/eclean history [Anzahl]` | Letzte Bereinigungsdatensätze anzeigen, standardmäßig 10, maximal 100 |
| `/eclean debug` | Debugmeldungen umschalten |
| `/eclean tp <Weltname> <x> <y> <z>` | Zu den angegebenen Koordinaten teleportieren (nur Spieler) |

Einige Beispiele:

```text
/eclean stats world_nether
/eclean top entity 10 world
/eclean entity ZOMBIE world 20
/eclean entity ZOMBIE world 0 0
/eclean history 20
```

- Die Parameterreihenfolge von `top` ist fest: „Typ → Anzahl → Welt“. Wird eine Welt angegeben, muss zuerst die Anzahl geschrieben werden; der Zahlenbereich ist 1–100, Standard ist 10. Unbekannte Welten lösen eine klare Fehlermeldung aus.
- Für `entity` werden Vanilla-Typen mit Namen wie `ZOMBIE` geschrieben; Mod-Typen haben die Form `Namespace:Pfad` in Großbuchstaben, z. B. `EXAMPLE:CUSTOM_MOB`. Entitätstypen und Weltnamen können per Tab vervollständigt werden.
- `stats gui <Weltname>` benötigt für andere Welten neben `eclean.command.stats.gui` auch `eclean.command.stats.world`.

## Bereinigung in der Vorschau und ausführen

| Befehl | Bereinigungsumfang |
| --- | --- |
| `/eclean clean` oder `/eclean clean all` | Alle Welten, alle Bereinigungsmodule (gedroppte Gegenstände, Kreaturen, Entitäten in dichten Chunks); der Papierkorb wird **nicht** geleert |
| `/eclean clean all <Weltname> [--preview]` | Alle Bereinigungsmodule der angegebenen Welt |
| `/eclean clean drop [Weltname] [--preview]` | Nur gedroppte Gegenstände bereinigen |
| `/eclean clean entity [Weltname] [--preview]` | Nur Kreaturen bereinigen |
| `/eclean clean chunk [Weltname] [--preview]` | Nur Entitäten in dichten Chunks bereinigen |
| `/eclean clean trash [--preview]` | Gemeinsamen Papierkorb leeren; mit `--preview` wird nur die Anzahl der zu entfernenden Gegenstände angezeigt |

- `--preview` kann an beliebiger Stelle nach `clean` stehen und ist nicht case-sensitiv; jedes `--preview` erfordert `eclean.command.clean.preview` sowie die Berechtigung für das jeweilige Bereinigungsziel.
- Unterbefehle unterstützen Abkürzungen mit dem ersten Buchstaben: `all`=`a`, `entity`=`e`, `drop`=`d`, `chunk`=`c`, `trash`=`t`. Beispiel: `/eclean clean d --preview`.
- Wird eine Welt angegeben, muss die Form `clean all <Welt>`, `clean drop <Welt>` usw. verwendet werden; `all`/`drop`/`entity`/`chunk` darf nicht weggelassen werden.
- Die automatische Bereinigung und alle `/eclean clean ...` (einschließlich Weltangabe und `--preview`) beachten `enabled`, `disabledWorlds` und `perWorld.worlds.<Welt>.enabled` des jeweiligen Moduls. Eine Weltangabe umgeht diese Einschränkungen nicht; bei deaktiviertem Modul löscht auch die manuelle Bereinigung keine entsprechenden Objekte.
- `--preview` zählt die Objekte, die nach den tatsächlichen Regeln ausgewählt würden; es aktualisiert weder den letzten Bereinigungszähler noch Verlauf oder Countdown und sendet weder Abschlussmeldungen der Bereinigung noch Dichtewarnungen.
- `cleanup.cleanWhenNoPlayers: false` schränkt nur die automatische Bereinigung ohne Spieler ein; Administratoren können die Bereinigung weiterhin per Befehl manuell ausführen.
- `/eclean clean` und `/eclean clean entity|drop|chunk` werden sofort ausgeführt und warten weder auf einen Hinweis vor der Bereinigung noch auf einen Countdown.

## Papierkorb

| Befehl | Zweck |
| --- | --- |
| `/eclean trash` oder `/eclean trash open` | Gemeinsamen Papierkorb öffnen (nur Spieler; der Papierkorb muss aktiviert sein) |
| `/eclean trash stats` | Typ, Anzahl und verbleibende Zeit jedes zusammengefassten Eintrags anzeigen |
| `/eclean clean trash [--preview]` | Gemeinsamen Papierkorb leeren; die Vorschau zeigt nur die zu entfernende Anzahl |

Die Bereinigung gedroppter Gegenstände sammelt Gegenstände nur dann in den Papierkorb ein, wenn `trashcan.enabled` und `trashcan.collectFromDropCleanup` beide aktiviert sind; ist eine der beiden Optionen deaktiviert, werden sie direkt gelöscht. Beim Einsammeln bleiben die vollständige Anzahl und die Metadaten der Gegenstände erhalten; schlägt das Einsammeln fehl, bleibt die ursprüngliche Entität erhalten. Der Papierkorb ist ein Speicher im Arbeitsspeicher; der Inhalt bleibt nach einem Neustart nicht erhalten.

Bedienung des Papierkorb-Menüs:

- Die ersten fünf Reihen enthalten die Gegenstände, die sechste Reihe Steuerelemente zum Blättern, Kategorisieren, Sortieren und Suchen.
- Ziehen aus der oberen Leiste, Tauschen per Zifferntaste und Doppelklick zum Einsammeln übertragen keine angezeigten Gegenstände.
- Im eigenen Inventar darunter: Linksklick legt einen Gegenstand ab, Rechtsklick die Hälfte, Shift+Linksklick den ganzen Stapel.
- Ein Klick auf den Kompass öffnet ein eigenes Suchfeld; geben Sie einen Vanilla-Gegenstandsnamen in der Spielsprache ein (z. B. `Diamant`), einen englischen Namen oder eine ID (z. B. `minecraft:diamond`). Der Suchbereich umfasst die Gegenstandstypen, die sich aktuell im Papierkorb befinden.
- Gibt es mehrere Treffer, können Sie einen auswählen; ohne Treffer werden ähnliche Schreibweisen vorgeschlagen, eine automatische Korrektur wird nicht angewendet. Mit Esc oder einem Klick auf „Zurück zum Papierkorb“ wird die Suche beendet, der bisherige Filter bleibt erhalten. Bei aktivem Filter löscht ein Linksklick auf den Kompass ihn, ein Rechtsklick öffnet die Bearbeitung erneut.
- Paper 1.21.5–1.21.6 verfügt über keine Paper Dialog API; stattdessen werden ein eigenes Amboss-Eingabefeld und ein Kisten-Auswahlmenü verwendet. Die Eingabe wird durch einen Klick auf den Ausgangsslot im Amboss bestätigt.
- Die Suche liest oder sendet keinen Chat und benötigt kein Ressourcenpaket.

„Kein zeitgesteuertes Ablaufen“ gilt nur für den aktuellen Serverprozess und garantiert keine Wiederherstellung nach einem Neustart; neue Gegenstände, die in einen bestehenden Eintrag eingefügt werden, verlängern dessen Ablaufzeit nicht.

## Menüs und Einsammeln

### Menü für dichte Entitätsbestände

`/eclean show` öffnet das Statistikmenü für dichte Entitätsbestände. Ein Rechtsklick zeigt zuerst eine Vorschau mit Chunk, Entitätstyp, voraussichtlich zu bereinigender und beibehaltener Anzahl; ausgeführt wird erst nach Bestätigung innerhalb von 30 Sekunden.

- Es nutzt dieselben Regeln und Weltenschalter wie die automatische Dichtebreinigung; geschützte Objekte und Objekte innerhalb der Grenzwerte bleiben erhalten.
- Ändert sich die Konfiguration vor der Bestätigung, ist eine erneute Vorschau erforderlich; später erschienene Entitäten werden nicht in den diesmaligen Löschumfang aufgenommen.
- Die Teleport- und Löschaktionen im Menü prüfen jeweils `eclean.command.show.teleport` und `eclean.command.show.clean`.

### Statistikmenü und Chat-Klicks

- Das Statistikmenü unterstützt Blättern.
- Entitätstypen in `/eclean stats` sind anklickbar und zeigen die Verteilung dieses Typs über die Chunks.
- Chunk-Zeilen in `/eclean entity` sind anklickbar und zeigen alle Entitäten dieses Typs im jeweiligen Chunk.
- Entitätskoordinaten sind anklickbar und teleportieren direkt; dabei gilt die entsprechende Berechtigungsprüfung.
- Das weltübergreifende Statistikmenü erfordert sowohl `eclean.command.stats.gui` als auch `eclean.command.stats.world`; Entitätsverteilung, Chunk-Details und Teleportaktionen im Menü prüfen jeweils ihre eigenen Berechtigungen.
- Normale und Menü-Teleports warten auf das tatsächliche Ergebnis der Plattform; ein Fehler wird nicht als Erfolg gemeldet. Der temporäre Teleportschalter gilt für die aktuelle Menüsitzung; nach Schließen und erneutem Öffnen des Menüs ist er wieder standardmäßig deaktiviert.
- Folia unterstützt kein Hot-Unloading von Plugins; das Plugin erst nach dem Herunterfahren des Servers ersetzen. Der temporäre Teleport beginnt den Countdown nach erfolgreicher Teleportation; nach dem Verlassen wird beim nächsten Anmeldeversuch innerhalb dieses Serverprozesses eine Rückkehr versucht; die Rückkehrposition wird nicht über einen Serverneustart hinweg gespeichert.

## Bereinigungsverlauf

`/eclean history [Anzahl]` zeigt die letzten Datensätze, standardmäßig 10, Zahlenbereich 1–100.

Der Verlauf wird nach „tatsächlich ausgeführte Welt und Modul“ aufgezeichnet und enthält Quelle, Ausführenden, Umfang, Konfigurationsversion, Dauer, tatsächlich gelöschte Anzahl, fehlgeschlagene Löschungen, übersprungene Chunks und eine Kennzeichnung für Unterbrechungen. Automatische Ausführung, Befehle und Menüeinträge nutzen gemeinsame Datensätze; zusammengeführte parallele Anfragen werden nur einmal als tatsächliche Ausführung aufgezeichnet; die Vorschau wird nicht protokolliert.

Alle Entitätsbereinigungszahlen zählen Entitäten (ein Stapel gedroppter Gegenstände gilt als eine Entität); Papierkorbzahlen zählen einzelne Gegenstände. Der Verlauf behält höchstens 100 Datensätze; Verlauf und kumulierte Zähler werden nach einem Neustart zurückgesetzt.

## Häufige Fragen

**Meldung „Du hast keine Berechtigung, diesen Befehl zu verwenden“**

Prüfen Sie zuerst den entsprechenden Berechtigungsknoten; standardmäßig haben nur OPs die Berechtigung. `--preview` erfordert neben der Berechtigung für das Ziel auch `eclean.command.clean.preview`. `eclean.admin` gewährt alle Fähigkeiten. Siehe [Berechtigungen](Permissions.md).

**Meldung „Eine Welt mit dem Namen xxx existiert nicht“**

Paper / Folia / Purpur verwenden Weltordnernamen; Fabric / NeoForge verwenden Dimensions-IDs, z. B. `minecraft:overworld`. Weltnamen unterscheiden zwischen Groß- und Kleinschreibung; Tab-Vervollständigung wird empfohlen. Bei `top` muss vor der Welt die Anzahl angegeben werden, z. B. `/eclean top entity 10 world`.

**`--preview`-Anzahl ist 0**

Möglicherweise ist das Modul nicht aktiviert, die Welt ist über `disabledWorlds` oder `perWorld.worlds.<Welt>.enabled: false` ausgeschlossen, `matchers` ist bei `remove-matching` leer, oder derzeit gibt es keine passenden geladenen Entitäten. Prüfen Sie zuerst mit `/eclean config effective <Welt>`, welche Regeln wirksam sind.

**`clean` ausgeführt, aber nichts gelöscht**

Prüfen Sie zuerst, ob `enabled` des Moduls, der Weltenschalter und `perWorld` die Welt ausschließen; prüfen Sie dann, ob nach der Konfigurationsänderung `/eclean reload` ausgeführt wurde. Mit `/eclean clean --preview` sehen Sie, wie viele Objekte die Regeln tatsächlich auswählen.

**`/ecl` funktioniert nicht**

Möglicherweise kollidiert es mit einem anderen Plugin; verwenden Sie `/eclean`.

**Countdown nach dem Neuladen geändert**

`/eclean reload` startet die Zeitplanung geplanter Bereinigungen neu; dies ist das erwartete Verhalten.

**Papierkorb oder Verlauf nach einem Neustart verschwunden**

Papierkorb und Verlauf sind Speicher im Arbeitsspeicher und bleiben nicht über einen Serverneustart erhalten; dies ist das aktuelle Verhalten und kein Konfigurationsfehler.

**Konsole kann bestimmte Befehle nicht ausführen**

`/eclean stats` (ohne Weltname), `/eclean stats gui`, `/eclean trash open`, `/eclean show` und `/eclean tp` können nur von Spielern ausgeführt werden. Die Konsole kann andere Befehle mit Weltparameter wie `/eclean stats <Weltname>` verwenden.

## Nächste Schritte

- Felder, Standardwerte und vollständige Beispiele: [Konfiguration](Configuration.md)
- Berechtigungsknoten und Rollenvorlagen: [Berechtigungen](Permissions.md)
- Platzhalterliste: [PlaceholderAPI-Platzhalter](Placeholders.md)
- Zentrale Proxy-Konfiguration: [Zentrale Velocity-Konfiguration](Velocity.md)
