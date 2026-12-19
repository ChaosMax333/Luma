# Luma 0.13.1 · Sprachqualität im Englischkurs

Stand 14. Dezember 2026 · Deutsch → Englisch · Vergleich mit Version 0.13.0

**Fachprüfung offen.** 5.627 Katalogeinträge wurden automatisiert geprüft. Eine fachsprachliche Freigabe für die öffentliche Beta steht aus. Der Prüfkatalog ist als [filterbare Excel-Datei](dist/Luma-0.13.1-English-Review.xlsx) und [TSV](dist/Luma-0.13.1-English-Review.tsv) verfügbar.

## Reproduzierte Ursachen

1. **Ungültige Synonyme im Satz.** `A1Generator.make` setzte Wortsynonyme unmittelbar in vollständige Sätze ein, auch in individuell formulierte Beispiele. Zu „I don't know his name.“ akzeptierte der Schreibtrainer so „I have no idea his name.“. Der korrekte Ersatz lautet „I have no idea what his name is.“. Der Fehler lag in einer akzeptierten Alternative. Die Hauptlösung war korrekt.
2. **Fehlerhafte Sätze in der Zeitformauswahl.** Der englische Grammatiktrainer mischte den absichtlich falschen Satz aus der Fehlerkorrektur auch unter die Optionen von `Format.TENSE`. Diese Aufgabe zeigt jetzt die beiden korrekten Zeitformen. Vollständige Fehlersätze bleiben auf ausdrücklich bezeichnete Korrekturaufgaben und die Gegenüberstellung „Fehlerkorrektur · Falsches Beispiel“ im Merkzettel beschränkt. Einzelne falsche Formen können bei Lücken weiterhin zur Auswahl stehen.
3. **Lücken mit abweichender Schreibung.** Bei 10 Frageanfängen und 14 Einsetzungen im Satzinneren lieferte der Generator die Schreibung des Wörterbucheintrags. Der bisherige Test ignorierte diesen Unterschied. Jetzt wird genau die ausgeschnittene Zeichenfolge eingesetzt, etwa „Who“ in „Who is at the door?“ und „not bad“ in „The food is not bad.“.
4. **Zu frühe Anerkennung von Lösungen.** Textgleichheit konnte die Grammatikprüfung überstimmen. Außerdem konnte die boolesche Auswertung bei Unsicherheit nochmals auf Textgleichheit zurückfallen. Eine als fehlerhaft erkannte Musterlösung kann jetzt keinen richtigen Freitexttreffer erzeugen. Das betrifft auch den Fall, dass der Lernende sie wortgetreu eingibt.
5. **Unzureichende Prüfung der Kombinationen.** Der klassische Trainer prüfte Platzhalter, Gruppengrößen und Eindeutigkeit. Die Zuordnung von Subjekt, Verbform, Objekt und Übersetzung war weitgehend implizit. Bei Bestellungen konnten einzeln gültige Wünsche eine widersprüchliche Bestätigung ergeben. Bei unvereinbaren Varianten fragt der Dialog jetzt nach.
6. **Redaktionelle Fehler.** Weitere Befunde betrafen unter anderem Satzgrenzen, Großschreibung, die Schreibung des Substantivs „checkout“, die deutsche Pronomenstellung und die Grundformen schwach deklinierter Substantive.

Die fünf gemeldeten Beispielsätze kamen im Vergleichsexport von 0.13.0 weder als englische Hauptlösung noch als akzeptierte Variante vor. Sie sind als unabhängige Regressionstests enthalten. Aus dem alten Katalog allein lässt sich die genaue auf dem Gerät angezeigte Aufgabe nicht rekonstruieren.

## Umfang und Änderungen

| Bereich | Geprüfte Einträge |
|---|---:|
| Lernpfad mit 270 Wortpaaren und 780 ausgefüllten Sätzen | 1.050 |
| Erweitertes A1 mit 1.000 Wörtern, 2.000 Kontexten, 25 Texten und 25 Antwortgruppen | 3.050 |
| 84 Grammatikbeispiele aus 28 Themen mit ihren möglichen Namen und Orten | 930 |
| Academy mit 48 Wörterbuchbeispielen und 84 Aufgaben | 132 |
| Dialoge mit 93 Fragen, 186 Beispielantworten und 186 Reaktionen | 465 |
| **Gesamt** | **5.627** |

Die Zählung folgt den Quellen. Mehrfach verwendete Sätze bleiben ihren jeweiligen Themen zugeordnet. Varianten stehen gemeinsam in der zugehörigen Zeile. Absichtlich falsche Beispiele stehen in einer eigenen Spalte.

Der Vergleich der Sprachfelder beider Kataloge ergibt **32 geänderte Einträge**.

| Änderung | Anzahl |
|---|---:|
| Englische A1-Hauptsätze mit korrigierter Zeichensetzung | 9 |
| Überarbeitete englische Satzvarianten einschließlich Großschreibung | 4 |
| Überarbeitete Dialogbeispiele | 2 |
| Deutsche Satzübersetzungen im A1-Training und in der Grammatik | 4 + 4 |
| Korrigierte deutsche Wörterbuchformen | 3 |
| Zurückgezogene pauschale Satzalternativen | 6 |

Damit wurden **23 Satzfassungen** überarbeitet, davon 15 auf Englisch und 8 auf Deutsch. Die 24 korrigierten Lückenlösungen werden separat gezählt, weil die zugrunde liegenden vollständigen Sätze bereits richtig geschrieben waren.

**Entfernte vollständige Satzvorlagen je Thema · 0.** Der Abgleich ergab keine eindeutig fehlerhafte Vorlage, die vollständig entfallen musste. Eine unsichere Ersetzungsregel wurde entfernt. Für „flatmate/roommate“, „fast/quick“ und „softly/gently“ entfiel die automatische Gleichsetzung in jeweils zwei Satzkontexten. Die Wortschatzeinträge bleiben erhalten. Von 90 zuvor automatisch erzeugten A1-Satzvarianten bleiben 84 explizit hinterlegte Fassungen. Die Auswahl der Zeitformen enthält keine vollständige Fehleroption mehr.

## Technische Schutzmaßnahmen

- `EnglishMorphology` enthält Verbformen, Personen, unregelmäßige Plurale, zählbare Objekte und Stoffnamen. `EnglishQuality` vergleicht Wort, Thema, Vorlage und Satzpaar mit dem lokalen Kurs. Für die acht produktiven Objektgruppen prüft es zusätzlich Subjekt und Verbform, semantisch passende Objekte und zulässige Formen ohne Artikel.
- Im erweiterten A1-Training binden Themenblock, Wortart, Formen und die zwei hinterlegten Kontexte die zulässigen Einsetzungen. `sentenceAlternatives` speichert vollständige Varianten je Kontext. Lückenoptionen stammen aus derselben Wortart und demselben Block. Die Prüfung setzt die Lösung wieder in den Satz ein und vergleicht auch die deutsche Vorgabe.
- Die Prüfung erfolgt vor der Ausgabe und beim Wiederaufnehmen gespeicherter Runden. Ungültige Aufgaben werden verworfen oder durch ein lokales Wortpaar beziehungsweise ein hinterlegtes Grammatikbeispiel ersetzt. Bei der Academy dient das mitgelieferte Feld als Referenz für Kontext, Aufgabe und Lösung. Die Datenbank bleibt auf Schema 5.
- `GrammarEngine` und `EnglishAnswers` prüfen unter anderem Kongruenz, Pronomen, Artikel, Zählbarkeit, Plurale, Satzstellung, Fragen, Verneinung, Hilfs- und Modalverben, Zeitformen, unregelmäßige Verben und Präpositionen. Die Regeln berücksichtigen ausgewählte britische und amerikanische Varianten, Kurzformen, alternative Zeitangaben und kontextgebundene Bitten.
- Freie Übersetzungen unterscheiden korrekt, verständlich mit Korrektur, inhaltlich falsch und unsicher. Bei „She like apples.“ zur passenden Übersetzung zeigt Luma die korrekte Verbform und erkennt den Inhalt an. Für die gezielte Formenübung ist die korrekte Form erforderlich. Ein unbekannter freier Satz kann ohne Wertung bleiben.
- Die Prüfung läuft offline. Der Cache für geprüfte Kurstexte ist auf 512 Einträge begrenzt, der A1-Cache auf zwei Themen. Keine neue KI, kein Netzwerkdienst, keine neuen Sprachkurse und keine Änderung am Datenbankschema.

## Reproduzierbare Tests

Der vollständige lokale Lauf verwendet das vorhandene Android-SDK und den lokalen Gradle-Cache.

```sh
./gradlew --max-workers=2 --console=plain --offline assembleDebug assembleDebugAndroidTest testDebugUnitTest lintDebug --continue
```

| Prüfung | Umfang und Aussage |
|---|---|
| [Unabhängige Referenzpaare](app/src/test/resources/english-grammar-reference.tsv) | 48 manuell formulierte Fehler mit der jeweils erwarteten Korrektur. Ein fehlerhafter Satz wird zusätzlich als vermeintliche Lösung eingespeist. |
| [Stichprobe](app/src/test/java/de/luma/GrammarQualityTest.kt) | Seeds 0 bis 9.999. Die Prüfung umfasst die Rekonstruktion von Lücken, Gegenproben mit ungültigen Paaren, eine separate Liste erlaubter Verbformen für die einfachen Objektgruppen und den Vergleich mit bekannten Fehlern. |
| Systematische A1-Abdeckung | Seeds 10.000 bis 19.999. Pro Wort je eine Auswahl- und Schreibaufgabe sowie in beiden Kontexten je eine Lücke, eine Satzordnung, eine Übersetzung und ein Diktat. Die Eindeutigkeit wird über Aufgabenart, Vorgabe und Lösung geprüft. |
| [Katalogexport](app/src/test/java/de/luma/EnglishCatalogueTest.kt) | Der Test prüft die englischen Haupttexte und Lösungsspalten. Absichtliche Fehlersätze und weitere Auswahloptionen sind getrennt aufgeführt. Eine automatisch ersetzte Schreibaufgabe lässt den Exporttest fehlschlagen. |
| [Android-Test](app/src/androidTest/java/de/luma/GrammarQualityDeviceTest.kt) | Die fünf gemeldeten Beispiele, 150 A1-Schreibaufgaben und die ursprüngliche fehlerhafte Synonymersetzung werden direkt mit der Android-Laufzeit geprüft. |

Die Stichprobe und der systematische Durchlauf können dieselben Sätze enthalten. Umgestellte Auswahloptionen erhöhen die Zahl eindeutiger A1-Aufgaben nicht. Die 48 Referenzpaare, die zusätzlichen Tests zu Sprachvarianten und die Gegenproben mit vertauschten Übersetzungen sind unabhängig von der automatischen Regelauswahl. Der Vergleich mit den Kursdateien selbst prüft die Übereinstimmung mit der Vorlage.

## Ergebnisse des lokalen Laufs

- Gradle hat mit maximal zwei Workern im Offline-Modus beide Debug-APKs gebaut. Alle **118 Tests** bestanden, keiner wurde übersprungen. Android Lint meldete nach der Korrektur der Einrückung keine Fehler. Die zwei bestehenden Warnungen zu Gson und `String.toUri` bleiben offen.
- **37.000 generierte Aufgaben mit 20.000 Seeds** bestanden die Prüfungen. Die Zufallsstichprobe umfasste 14.000 Aufgaben aus dem Lernpfad, 6.000 aus dem erweiterten A1-Training, 1.000 aus der Grammatik und 6.000 aus der Academy. Das waren 7.135 unterschiedliche Paare aus Vorgabe und geprüftem Modelltext. Der zweite Durchlauf prüfte 10.000 verschiedene A1-Aufgaben nach Aufgabenart, Vorgabe und Lösung.
- Alle 48 Referenzpaare lieferten die erwartete Korrektur. Alle **3.725 exportierten Lückentexte** ergaben nach dem Einsetzen exakt den zugehörigen Satz. Darunter waren 780 Lernpfad-, 2.000 A1-, 930 Grammatik- und 15 Academy-Einträge.
- Die Debug-Signatur wurde verifiziert. Alle 29 eingebetteten Kursdateien stimmen mit dem Quellstand überein. Das französische Kurspaket, der Kursindex, die zwölf Audiosignale und die Dateien der Offline-Spracherkennung stimmen mit 0.13.0 überein.
- [Debug-APK 0.13.1](dist/Luma-0.13.1-debug.apk) · Versionscode 16 · SHA-256 `b27b0dcdd4f86161674b78e3987f5fb889af6ca16861b47ab2a7ee5bf69b6824`

## Nothing Phone 3a und Datenbestand

Auf dem A059 mit Android API 37 wurden Luma 0.13.0 und die vorhandene Test-APK per `adb install -r` aktualisiert. Android meldete anschließend für Luma Version 0.13.1 mit Versionscode 16. Die installierte APK hatte denselben SHA-256-Wert wie die bereitgestellte Datei.

**Alle 18 ausgeführten Gerätetests bestanden.** Dazu gehörten die fünf vorgegebenen Korrekturen, die 150 Schreibaufgaben aus allen 25 A1-Themen und die Unterscheidung zwischen „I have no idea his name.“ und „I have no idea what his name is.“. Die übrigen Tests deckten unter anderem Lernpfad, Grammatik, Academy, Dialoge, Französisch, Quests, Ton, Nachsprechen und Erststart ab. Die Testlektion lief in einer eigenen Datenbank im Arbeitsspeicher. Nach dem Kaltstart öffnete Room Schema 5, der erste Lernstand wurde geladen und das Absturzprotokoll enthielt keinen Eintrag für Luma.

Vor der Installation und nach dem Kaltstart waren die SQLite-Integritätsprüfungen erfolgreich. Der Vergleich der SHA-256-Prüfsummen über die nach Primärschlüssel sortierten Zeilen ergab bei **16 von 18 Tabellen** vollständige Übereinstimmung. Dazu gehören die Wort- und Grammatikfortschritte, Einstellungen, Lernhistorie, Streaks, Merkzettel und der gespeicherte Grammatikstand.

Für die zwei Unterschiede ließ sich der vorherige Stand aus einer schreibgeschützten Kopie exakt nachweisen. Beim Wechsel vom 13. auf den 14. Dezember kamen in `Mission` vier neue Aufgaben ohne Fortschritt hinzu. Die acht bisherigen Einträge ergaben zusammen die alte Prüfsumme. In `Journey` ergab sich die alte Prüfsumme nach Einsetzen des Vortags und seines aus `QuestReceipt` berechneten Tagesbonus. Alle übrigen Felder waren identisch. Für diese Gegenprobe wurde auf dem Telefon nichts zurückgeschrieben.

## Fachliche Grenzen und manuelle Prüfung

Der Abgleich mit der lokalen Referenz kann eine fehlerhaft zugeordnete Übersetzung aufdecken. Eine bereits im Referenzpaar enthaltene falsche Bedeutung kann er übersehen. Dasselbe gilt für idiomatische Feinheiten, zusammengesetzte Substantive, komplexe Nebensätze und den Gesprächskontext. Beispielsweise behandelt der A1-Trainer „water“ als Stoffnamen. Im Restaurant kann „a water“ eine Portion bezeichnen. Die Erkennung deckt nur die hinterlegten Fälle ab. Offene Schreib- und Sprechaufgaben der Academy behalten ihre Selbstkontrolle.

Die Excel-Datei bietet Filter, eine fixierte Kopfzeile und in Spalte E die Auswahl „offen“, „geprüft“, „überarbeiten“ oder „Rückfrage“. Ein Kontrollimport mit LibreOffice bestätigte alle 5.627 Einträge in allen 13 Spalten. Für den TSV-Import UTF-8 mit Tabulatoren und Textspalten wählen.

Zuerst die beiden Sprachfassungen und die Lösung vergleichen, dann die Varianten, die Lückeneinsetzung und mögliche Mehrdeutigkeiten der Auswahl prüfen. Bei Grammatikaufgaben die beabsichtigte Fehlerform getrennt beurteilen. Befunde in „Kommentar“ festhalten und „Fachprüfung“ erst nach tatsächlicher Durchsicht ändern. Eine bearbeitete Kopie getrennt vom generierten Export aufbewahren.
