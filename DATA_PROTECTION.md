# Luma Safe · Schutz des Lernstands

## GitHub-Updates

Die reguläre App speichert die selbst eingetragene Quelle, den Kanal und die Option zur Startprüfung lokal in separaten SharedPreferences. Der manuelle Luma-Safe-Export enthält diese Geräteeinstellungen nicht. Ohne Repository bleibt die Updatesuche inaktiv. Mit Quelle und eingeschalteter Startprüfung ruft Luma beim Start die öffentlichen Release-Metadaten ab. Die manuelle Suche ist unabhängig davon möglich. Beim Download erhält GitHub zusätzlich die angeforderte Asset-ID. Die Anfragen enthalten weder Zugangstokens noch Lernstände, Texte, Notizen, Sicherungen oder Gerätekennungen. Wie bei jeder direkten Verbindung sehen die beteiligten Server die IP-Adresse und technische Anfragedaten.

Die APK liegt im privaten App-Cache. Nur die geprüfte Datei wird dem Android-Installer mit temporärem Leserecht übergeben. Luma fordert die Freigabe zur Installation aus dieser Quelle erst bei einem gewählten Update an. Die [Anleitung](docs/updates.md) beschreibt Prüfung, Aufbewahrung und Grenzen.

## Grammar Core im getrennten Entwicklungsbuild

Die App de.luma.corelab hat einen eigenen Speicherbereich. Es werden keine Profile oder Backups aus de.luma importiert. Die reguläre App bleibt unabhängig. Die Zusatzprüfung erhält die Sprache und den aktuellen Text über Android-Binder. Sie läuft in einem isolierten Prozess ohne Internetberechtigung. Der Adapter protokolliert weder Text noch Vorschläge. Der Dienst wird nach Inaktivität entbunden. Ein Sprachwechsel trennt die Sitzung. Die optionale Serverprüfung erfordert weiterhin die ausdrückliche Bestätigung pro Übertragung. Bei einem lokalen Fehler erfolgt kein automatischer Serveraufruf.

Installierte Hauptregeln liegen im privaten noBackupFilesDir. Sie enthalten keine persönlichen Daten. Das Löschen eines Pakets betrifft nur die installierte Regelkopie. Der vorhandene Umgang mit ausdrücklich bestätigten Trainingsfehlern und persönlichen Merkzetteln bleibt unverändert. Die Gerätevergleiche verwenden ausschließlich synthetische Testtexte.

## Bestandsaufnahme und Fehlerfälle

Luma speichert das Profil in Room (SQLite, Schema 5). Die Migrationen 1 → 2 (Focus, Ereignisse und Runden), 2 → 3 (Grammatik), 3 → 4 (Academy) und 4 → 5 (Quest) ergänzen Tabellen und Indizes. Es gibt keinen destruktiven Fallback. Android-Backups sind im Manifest abgeschaltet. Bisher gab es keine portable Kopie. App-Updates mit derselben Paketkennung und Signatur behalten die Daten normalerweise. Eine Deinstallation, „Speicherinhalt löschen“, ein verlorenes oder defektes Gerät können sämtliche lokalen Kopien vernichten.

| Bereich | Gesicherter Stand und Grenzen |
| --- | --- |
| Trainer und Focus | Je Sprache eine Runde. Aufgabenschlange, Reihenfolge, Wiederholungen, Antworten als richtig/falsch, Zähler und Zeit bleiben erhalten. Die Ereignis-ID besteht aus Sitzung und absoluter Position. In derselben Transaktion liegen Wortstand, Adaptivität, Grammatikversuch, Checkpoint und Quest. Früher war die Grammatik ein zweiter Schreibvorgang. |
| XP und Aufstiege | Deep Focus bucht sofort pro Aufgabe, reguläre Lektionen erst beim Abschluss. Die letzte Bewertung bleibt bis dahin mit offenen XP fortsetzbar. Der Primärschlüssel der Historie schützt den Abschluss. QuestReceipt verhindert doppelte Quest- und Komboboni. Die Auswertung verbucht keine XP. Wird die App nach dem Verbrauch der Auswertung beendet, kann die Animation entfallen. |
| Dialoge | Bisher nur im Arbeitsspeicher. Jetzt speichern bewertete Schritte pro Szene die Verzweigung, Stufe, kanonische Menüauswahl und Fehlversuche. Erneutes Öffnen derselben Szene setzt sie fort. Keine Tonaufnahme, kein Antwortwortlaut. Individuelle Reaktionen können beim Fortsetzen durch den Standardtext ersetzt werden. |
| Academy und Grammatik | Stand und Antworten werden je Schritt gespeichert. Prüfungsergebnisse und fällige XP werden gemeinsam beim Abschluss gebucht. Die Academy archiviert alle vorhandenen Berichte, Grammatik hält zusätzlich zur Historie nur die letzte detaillierte Auswertung je Sprache. |
| Grenzen | Bei Prozessabbruch vor dem Commit muss die letzte Eingabe wiederholt werden. Nicht bewertete Eingaben, unfertige Entwürfe und Hilfeansichten können verloren gehen. Bewusstes Verwerfen oder Ersetzen einer Runde beendet die Runde mit noch offenen Abschluss-XP. Ein voller Datenträger, beschädigte Daten oder fehlende Zugriffsrechte können Schreiben verhindern. |

## Stabile Inhaltskennungen

Lektions- und Feldkennungen sind dauerhafte Schlüssel. Titel, Position und Beispiele können sich ändern. Die bisher aus dem Zielwort abgeleiteten IDs im englischen und französischen Trainer einschließlich A1 können bei Schreibkorrekturen über `courses/word-keys-v1.json` zugeordnet werden. Dort steht als Schlüssel die neue vollständige ID, als Wert die ursprüngliche Speicher-ID. Eine Zuordnung muss eindeutig, direkt und innerhalb derselben Sprache sein. Die bisherige Schreibweise darf dann kein eigenständiger neuer Eintrag sein. Testdaten siehe `WordKeysTest`. Ohne Änderung der Inhalte ist die Datei leer.

Bei einem Paketwechsel werden nur Kursindex, Wörterbuch und Felddaten neu aufgebaut. Persönliche Verweise auf entfernte Inhalte bleiben erhalten, können aber bis zur Rückkehr des Eintrags oder einer kuratierten Zuordnung unsichtbar sein. Keine automatische Zusammenlegung ähnlich geschriebener Wörter. Eine nicht mehr auflösbare Aufgabe kann das Fortsetzen verhindern.

## Interne und externe Kopien

- **Backup jetzt erstellen** schreibt eine manuelle, dauerhaft aufbewahrte interne Generation. Luma überprüft die temporäre Datei nach dem Schreiben und synchronisiert sie vor dem Umbenennen. Die fertige Datei wird nochmals gelesen. Dateien liegen in `noBackupFilesDir/safe`. Interne Sicherungen sind nicht zusätzlich passwortverschlüsselt.
- **Automatische Sicherungen** sind ab Werk aus. Bei Aktivierung bündelt Android einen täglichen oder wöchentlichen Auftrag per JobScheduler. Ein täglicher Lauf vergleicht den letzten automatischen Stand mit dem aktuellen bei gleichem Zeitstempel. Ein wöchentlicher Lauf erstellt auch ohne Änderungen eine Kopie. Android kann Termine bei wenig Speicher, Energiesparmaßnahmen oder erzwungenem App-Stopp verschieben. Es gibt keinen dauerhaft laufenden Dienst.
- Automatische und vorbeugende Kopien teilen sich fünf Plätze. Manuelle Sicherungen werden nicht automatisch gelöscht. Erst nach erfolgreichem Schreiben und Prüfen einer neuen Generation werden ältere automatische Dateien entfernt. Bei Fehlern kann der Speicherverbrauch daher höher liegen. Wiederholte Vorschauen erzeugen ebenfalls Schutzkopien.
- **Export** nutzt den Android-Dateidialog ohne Zugriff auf den gesamten Speicher. Der gewählte Anbieter muss Schreiben und anschließendes Lesen erlauben. Bei Abbruch oder Fehler kann eine leere oder unvollständige externe Datei zurückbleiben. Eine erfolgreiche lokale Prüfung garantiert nicht, dass ein Cloud-Anbieter die Datei schon auf seinen Server übertragen hat. Luma lädt keine Sicherungen auf eigene Server hoch. Für die gesonderte, einzeln bestätigte Textprüfung gelten die [Hinweise zu Grammar Studio](docs/grammar-studio.md).
- **Vertraulichkeit** hängt auch vom gewählten Speicherort und Passwort ab. Ein Klartextexport kann persönliche Notizen, Entwürfe, Antworten und Zeitzonen enthalten. Keine Zugangsdaten in Notizen eintragen. Das Exportpasswort wird nicht gespeichert oder protokolliert. Es gibt keine Passwortwiederherstellung. Eine Debug-APK erlaubt einem autorisierten Debugging-Rechner Zugriff auf App-Daten.
- **Speicherbedarf** ist begrenzt. Der JSON-Leser verarbeitet die Tabellen zeilenweise. Dateihülle, Nutzdaten und Prüfkopien können zeitweise gleichzeitig im RAM liegen. Sehr große Stände können das Limit oder den verfügbaren Speicher überschreiten. Freien Platz für Sicherung und SQLite-Transaktion einplanen.

## Update und Wiederanlauf

Beim ersten Migrationsschritt wird vor dem Ändern der Tabellen eine logische Kopie des bisherigen Schemas erstellt. Nach jedem Schritt laufen SQLite-Prüfungen. Room prüft anschließend das Zielschema. Bei Fehlern bleibt die Migration unbestätigt. Auch ein revisionsbedingter Wechsel eines installierten Kursindexes erhält eine Schutzkopie vor dem Austausch. Bei fehlendem Speicherplatz zunächst Platz außerhalb von Luma schaffen und erneut starten.

Kann Room die Datenbank weiterhin nicht öffnen, Luma installiert lassen. Eine korrigierte, gleich signierte Version mit funktionierendem Migrationspfad über die Installation spielen. Danach die Schutzkopie über **Profil → Einstellungen → Luma Safe → Backup-Verlauf** prüfen und bei Bedarf ausdrücklich wiederherstellen. Der normale Import setzt eine öffnungsfähige Datenbank voraus. Ein beschädigter Datenträger oder eine unlesbare Datenbank lässt sich damit nicht automatisch reparieren. Bei einer Neuinstallation ist nur eine zuvor extern gesicherte Datei erreichbar.

Zur Wiederherstellung wählen Nutzer die Datei, prüfen die Vorschau und bestätigen **Lernstand ersetzen**. Neuere Ergebnisse stehen danach nur in der Schutzkopie. Ein Zusammenführen von Geräten ist noch nicht vorgesehen. Bei versehentlicher Auswahl die Generation **Vor Wiederherstellung** im Verlauf prüfen, bevor weitere Importe alte Generationen verdrängen.

## Prüfung von Version 0.16.0

| Prüfung | Ergebnis |
| --- | --- |
| Phase 1 | 12 lokale Tests zu Neustart, Focus, Quest, Tonereignissen, Dialogen und Wortkennungen bestanden. Zusätzlich alle vier SQLite-Startschemata mit Testprofilen bis Schema 5 geprüft. |
| Phase 2 | 4 lokale Tests bestanden. Wiederherstellung zweimal aus demselben Stand, ältere Schema-1-Datei, falsche Version, ungültige Zeilen, gekürzte und veränderte Dateien, Änderung nach Vorschau und SQL-Abbruch beim Einfügen in Journey. |
| Phase 3 | Alle 140 lokalen Tests einschließlich Passwortprüfung, manipuliertem Chiffretext, Rotation, fehlgeschlagener Sicherung, Migration und Paketwechsel bestanden. Android Lint meldete 0 Fehler und 2 bestehende Warnungen zu Gson und String.toUri. |
| Rundlauf | Vergleich aller 17 persönlichen Tabellenbereiche als identische JSON-Bytes bei festem Zeitstempel. Zwei Sprachprofile, vier Academy-Berichte, aktive Sitzungen, Merkzettel, Wort- und Grammatikstände, Achievements, XP, Streaks und Quest-Daten in einer separaten Room-Datenbank. |
| Grenzen der Prüfung | Keine Coin-Tabelle vorhanden. Keine echte Deinstallation, kein physischer Stromausfall, kein wochenlanger Hintergrundlauf und keine Prüfung einzelner USB- oder Cloud-Anbieter. Ein Test schließt und öffnet die Datenbank nach einer Bewertung, ein weiterer unterbricht einen laufenden Import per SQLite-Trigger. |
