# PlaceholderAPI-Platzhalter

[Zurück zur Startseite](index.md) · [Konfiguration](Configuration.md)

Die folgenden Platzhalter stehen auf Paper, Folia und Purpur zur Verfügung, nachdem PlaceholderAPI installiert und `advanced.papi.enabled` aktiviert wurde. `advanced.papi.enabled` ist standardmäßig `true`; in der Regel sind die Platzhalter daher sofort nach der Installation von PlaceholderAPI nutzbar. EClean registriert diese Platzhalter nicht auf Velocity, Fabric oder NeoForge.

## Verwendung

Schreiben Sie die Platzhalter in jeden Text, der PlaceholderAPI unterstützt, z. B. in Header und Footer von TAB, in Zeilentexte von Scoreboard-Plugins oder in Hologrammtexte. Die folgenden Beispiele sind nur Text; das konkrete Konfigurationsformat legt das jeweilige Plugin fest:

```text
&6Nächste Bereinigung: &f%eclean_before_next_formatted%
&7Gesamtzahl Entitäten: &f%eclean_total_entities%
&7Geladene Chunks: &f%eclean_total_chunks%
&7Gegenstände im Papierkorb: &f%eclean_trashcan_total%
&7Letzte Bereinigung gedroppter Gegenstände: &f%eclean_last_drop%
```

Mit dem integrierten Auswertungsbefehl von PlaceholderAPI lässt sich ein Platzhalter testen, zum Beispiel:

```text
/papi parse me %eclean_total_entities%
```

## Platzhalterliste

| Platzhalter | Bedeutung | Hinweis |
| --- | --- | --- |
| `%eclean_before_next%` / `%eclean_next_clean%` | Sekunden bis zur nächsten geplanten Bereinigung | Beide Namen sind gleichwertig; bei mehreren Welten wird der nächste Termin verwendet |
| `%eclean_before_next_formatted%` / `%eclean_next_clean_formatted%` | Formatierte verbleibende Zeit | Das Format folgt der Clientsprache des Spielers; ohne Spielerkontext wird die Serversprache verwendet |
| `%eclean_last_drop%` | Anzahl der Entitäten, die durch die zuletzt abgeschlossene Anfrage zur Bereinigung gedroppter Gegenstände tatsächlich entfernt wurden | Serverweite Anfragen sind die Summe über alle Welten; ein Stapel gedroppter Gegenstände zählt als eine Entität; die Vorschau aktualisiert den Wert nicht |
| `%eclean_last_living%` | Anzahl der Entitäten, die durch die zuletzt abgeschlossene Anfrage zur Kreaturenbereinigung tatsächlich entfernt wurden | Serverweite Anfragen sind die Summe über alle Welten; die Vorschau aktualisiert den Wert nicht |
| `%eclean_last_chunk%` | Anzahl der Entitäten, die durch die zuletzt abgeschlossene Dichtebereinigungsanfrage oder Aktion im Menü für dichte Entitätsbestände tatsächlich entfernt wurden | Serverweite Anfragen sind die Summe über alle Welten; die Vorschau aktualisiert den Wert nicht |
| `%eclean_trashcan_countdown%` | Verbleibende Sekunden bis zum Ablauf des Eintrags mit der frühesten Ablaufzeit | 0, wenn der Papierkorb leer ist oder alle Einträge kein zeitgesteuertes Ablaufen haben |
| `%eclean_trashcan_countdown_formatted%` | Formatierter Papierkorb-Countdown | Das Format folgt der Clientsprache des Spielers |
| `%eclean_trashcan_entries%` | Anzahl der Papierkorb-Einträge | Anzahl der zusammengefassten Einträge, nicht die Gesamtzahl der Gegenstände |
| `%eclean_trashcan_total%` | Gesamtzahl der Gegenstände im Papierkorb | Summe aller Gegenstandsmengen in den zusammengefassten Einträgen |
| `%eclean_total_entities%` | Gesamtzahl der Entitäten auf dem Server | Aus dem Cache der geladenen Chunks |
| `%eclean_total_chunks%` | Gesamtzahl der geladenen Chunks auf dem Server | Aus dem Cache der geladenen Chunks |
| `%eclean_world_<Weltname>_entities%` | Gesamtzahl der Entitäten in der angegebenen Welt | Weltnamen unterscheiden zwischen Groß- und Kleinschreibung; ohne Cache für diese Welt wird kein Inhalt zurückgegeben |
| `%eclean_last_clean_time%` | Endzeit der letzten Ausführung mit Auditdatensatz | Format `yyyy-MM-dd HH:mm:ss`; ohne Datensatz wird kein Inhalt zurückgegeben; kann ein Datensatz mit null Löschungen oder ein fehlgeschlagener Datensatz sein |
| `%eclean_last_removal_time%` | Zeitpunkt der letzten tatsächlichen Entfernung von Entitäten | Gleiches Format; ohne Löschdatensatz wird kein Inhalt zurückgegeben |
| `%eclean_total_removed_entities%` | Kumulierte Anzahl der in diesem Prozess tatsächlich entfernten Entitäten | Enthält nicht die Gegenstandsmengen beim Leeren des Papierkorbs; wird beim Neustart zurückgesetzt |
| `%eclean_history_count%` | Anzahl der aktuell aufbewahrten Verlaufseinträge | Höchstens 100; wird beim Neustart zurückgesetzt |

## Zählweise und Aktualisierung

- `total_entities`, `total_chunks` und `world_*_entities` stammen aus dem Statistik-Cache der geladenen Chunks und werden alle 10 Sekunden aktualisiert; bis zum Abschluss des ersten Scans sind die Gesamtzahlen 0. Platzhalteranfragen lösen keine Welt-Scans aus und laden keine Chunks.
- Weltnamen behalten ihre Groß- und Kleinschreibung bei; der Weltname in `%eclean_world_<Weltname>_entities%` muss mit dem Weltnamen auf dem Server übereinstimmen.
- Treten bei der Statistik ein Chunk-Unload oder ein Aufgabenfehler auf, wird ein Erfassungsfehler gemeldet und der letzte vollständige Cache beibehalten.
- `last_drop`, `last_living` und `last_chunk` werden nach Abschluss einer tatsächlichen Bereinigung aktualisiert; die Vorschau aktualisiert sie nicht. Bei serverweiten Bereinigungsanfragen ist der Wert die Summe über alle Welten.
- Anzahl der Papierkorb-Einträge, Gesamtzahl der Gegenstände und Countdown stammen aus dem aktuell im Speicher befindlichen Papierkorb; das Hinzufügen neuer Gegenstände verlängert die Ablaufzeit bestehender Einträge nicht.
- Verlauf und kumulierte Löschzähler werden beim Neustart zurückgesetzt; es werden höchstens 100 Verlaufseinträge aufbewahrt.
- `last_clean_time` und `last_removal_time` verwenden die lokale Zeitzone des Servers im festen Format `yyyy-MM-dd HH:mm:ss`.

## Zeit und Sprache

Formatierte Zeitdauern (`*_formatted` und der Papierkorb-Countdown) verwenden bevorzugt die Clientsprache des Online-Spielers, dem der Platzhalter gehört; ohne Spielerkontext oder ohne passende Sprache wird die in der Serverkonfiguration festgelegte Sprache verwendet. Die Ablaufzeit des Papierkorbs wird pro Eintrag berechnet; das Hinzufügen neuer Gegenstände verlängert die Ablaufzeit bestehender Einträge nicht.

Papierkorbinhalt, Verlauf und kumulierte Löschzähler werden nach einem Serverneustart zurückgesetzt. `last_clean_time` und `last_removal_time` stammen ebenfalls aus dem Verlauf im Arbeitsspeicher und sind nach einem Neustart leer.

## Fehlersuche: keine Anzeige oder immer 0

1. Bestätigen Sie, dass die Plattform Paper, Folia oder Purpur ist; Velocity, Fabric und NeoForge registrieren diese Platzhalter nicht.
2. Bestätigen Sie, dass PlaceholderAPI auf dem Server installiert und aktiviert und die EClean-Erweiterung registriert ist.
3. Prüfen Sie, ob `advanced.papi.enabled` in der Konfiguration `true` ist; wenn der Wert manuell auf `false` gesetzt wurde, setzen Sie ihn zurück und führen `/eclean reload` aus.
4. Prüfen Sie die Schreibweise des Platzhalters, insbesondere das Präfix `%eclean_` und das abschließende `%`. Testen Sie ihn einzeln mit `/papi parse me <Platzhalter>`.
5. `total_entities` und `total_chunks` sind bis zum Abschluss des ersten Scans 0; warten Sie nach dem Start einen Moment und prüfen Sie erneut.
6. `world_<Weltname>_entities` gibt keinen Inhalt zurück, wenn die entsprechende Welt nicht gefunden wird; prüfen Sie, ob die Groß- und Kleinschreibung des Weltnamens korrekt ist.
7. Dass Verlauf, kumulierte Löschzähler und letzte Zeitpunkte nach einem Neustart leer oder 0 sind, ist erwartetes Verhalten; auch der Papierkorbinhalt bleibt nicht über einen Neustart erhalten.
8. Wenn `last_drop`, `last_living` oder `last_chunk` 0 ist, prüfen Sie zuerst, ob das entsprechende Modul aktiviert, die Welt nicht ausgeschlossen ist und tatsächlich eine echte Bereinigung statt einer Vorschau mit `--preview` ausgeführt wurde.

## Nächste Schritte

- Befehle und Menüs: [Befehle und Menüs](Commands.md)
- Konfigurationsfelder und vollständige Beispiele: [Konfiguration](Configuration.md)
- Berechtigungsknoten: [Berechtigungen](Permissions.md)
