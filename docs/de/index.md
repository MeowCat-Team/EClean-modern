---
layout: docs-home
pageClass: docs-home-page
sidebar: false
intro:
  name: EClean Modern
  tagline: Richten Sie automatische Bereinigungen, Schutzregeln und einen gemeinsamen Papierkorb für Ihren Minecraft-Server ein.
  index: Dokumentation
  preview: Bereinigungsvorschau
  previewDetails: Zeigt, was die aktuellen Regeln bereinigen würden, ohne Entitäten zu entfernen.
  copy: Befehl kopieren
  copied: Befehl kopiert.
  copyError: Kein Zugriff auf die Zwischenablage. Kopieren Sie den Befehl manuell.
resources:
  - title: Konfiguration
    details: Felder, Standardwerte, vollständige Konfigurationsbeispiele und häufige Szenarien.
    link: /de/Configuration
  - title: Befehle und Menüs
    details: Vorschau, Bereinigung, Papierkorb, Menüs und Bereinigungsverlauf.
    link: /de/Commands
  - title: Berechtigungen
    details: Berechtigungsknoten, LuckPerms-Rollenvorlagen und Plattformunterschiede.
    link: /de/Permissions
  - title: Platzhalter
    details: Statistikvariablen für TAB, Scoreboards und Hologramme.
    link: /de/Placeholders
  - title: Zentrale Velocity-Konfiguration
    details: Einbindung einzelner Backend-Server, gestaffelte Auslieferung, Rollback und Rückgabe an die lokale Verwaltung.
    link: /de/Velocity
  - title: GitHub
    details: Quellcode, Releases und Problemberichte.
    link: https://github.com/MeowCat-Team/EClean-modern
---

## In 5 Minuten loslegen

<QuickPreview />

1. Plugin oder Mod installieren (alle Plattformen erfordern Java 25), den Server einmal starten, damit EClean die Konfigurationsdateien erzeugt.
   - Paper / Folia / Purpur: `plugins/EClean-Modern/config/normal/config.yml`
   - Fabric / NeoForge: `config/eclean/config/normal/config.yml`
2. Die Regeln zunächst nicht ändern; `/eclean clean --preview` ausführen und prüfen, was die Standardkonfiguration bereinigen würde.
3. Bei Bedarf `normal/config.yml` bearbeiten und anschließend nacheinander `/eclean config validate` und `/eclean reload` ausführen.
4. Mit `/eclean clean --preview` erneut den Bereinigungsumfang prüfen; erst danach die automatische Bereinigung laufen lassen.

> **Hinweis:** Die Standardkonfiguration bereinigt gedroppte Gegenstände zeitgesteuert. Der Papierkorb ist standardmäßig aktiv; Gegenstände landen zuerst dort und bleiben 600 Sekunden erhalten. Nach einem Serverneustart bleibt der Inhalt des Papierkorbs nicht erhalten. Die vollständige Beschreibung steht in der [Konfiguration](Configuration.md).

## Häufige Befehle

| Befehl | Zweck | Wann verwenden |
| --- | --- | --- |
| `/eclean clean --preview` | Bereinigungsumfang in der Vorschau anzeigen, ohne Entitäten zu löschen | Nach Regeländerungen, vor dem Livegang |
| `/eclean clean` | Sofort eine Bereinigung ausführen | Nach Bestätigung der Regeln |
| `/eclean reload` | Konfiguration und Sprache neu laden | Nach Konfigurationsänderungen |
| `/eclean trash` | Gemeinsamen Papierkorb öffnen | Wenn Spieler Gegenstände zurückholen möchten |
| `/eclean history` | Letzte Bereinigungseinträge anzeigen | Bei der Untersuchung von Bereinigungsergebnissen |
| `/eclean config effective` | Aktuell wirksame Regeln und ihre Herkunft anzeigen | Wenn Regeln nicht wie erwartet wirken |

Für vollständige Befehle, Parameter und Menübedienung siehe [Befehle und Menüs](Commands.md).
