# Luma · Alpha-Version

**Luma befindet sich noch in der Alpha-Phase.** Funktionen und Lerninhalte können sich ändern. Wenn du Luma testest, sichere deinen Lernstand vor Updates mit Luma Safe.

Mit Luma lernst du Englisch und Französisch auf Deutsch. Die kurzen Lektionen funktionieren offline und ohne Konto. Du brauchst Android 10 oder neuer.

[Alpha-APK herunterladen](https://github.com/ChaosMax333/Luma/releases/download/v0.18.0-alpha/Luma-21.apk) · [Versionshinweise](docs/releases/v0.18.0-alpha.md) · [Prüfbericht](TESTING.md)

Der Download enthält den signierten Debug-Build 21 für Tests. Die fachliche Prüfung der Lerninhalte ist noch offen. Rückmeldungen sind über die [GitHub-Issues](https://github.com/ChaosMax333/Luma/issues) willkommen. Bitte teile dort keine persönlichen Daten oder Backups.

## App-Updates · 0.18.0

Reguläre Builds verwenden [ChaosMax333/Luma](https://github.com/ChaosMax333/Luma/releases) als Updatequelle. In der bereits gebauten Debug-APK 0.18.0 trägst du unter **Profil → Einstellungen → App-Updates** die Quelle `ChaosMax333/Luma` ein und wählst **Quelle speichern**. Für Alpha-Vorabversionen wähle **Beta**. Dort kannst du auch zwischen Stable und Beta wechseln, die Startsuche ausschalten und manuell nach Updates suchen. Das Lernen funktioniert weiterhin offline. Download und Installation bestätigst du selbst.

[Einrichtung, Release-Format und Signierung](docs/updates.md)

## Luma Grammar Core · Lokaler Entwicklungsstand

Die separate Android-Bibliothek Luma Grammar Core kann die Texte in Grammar Studio zusätzlich auf dem Gerät prüfen. Nur die getrennte Debug-App **Luma Core Lab** enthält den Adapter. Dort in **Grammar Studio** die Sprache wählen, **Grammar Core offline installieren** und danach **Offline prüfen** antippen. Das erste Laden dauert je nach Gerät mehrere Sekunden. Anschließend nutzt Luma Core Lab dieselbe Sitzung für weitere Aufgaben. Nach einer freien Texteingabe kannst du gleich weiterlernen. Zusätzliche Hinweise erscheinen direkt bei der Antwort, solange die Aufgabe geöffnet ist. **Prüfung abbrechen** beendet den Auftrag. **Offline-Paket entfernen** schaltet die Zusatzprüfung ab.

Der experimentelle BetterType-Fork wird in einem eigenen Repository verwaltet. Der reguläre Build und die Alpha-APK benötigen ihn nicht. [Lizenzhinweise](NOTICE)

## Grammar Studio · 0.17.0

Öffne **Grammar Studio** auf dem Lernpfad oder unter **Grammatik**. Wähle Englisch oder Französisch, schreibe deinen Text und tippe auf **Offline prüfen**. Du kannst einen Vorschlag übernehmen und den geänderten Text erneut prüfen. Markierte Stilhinweise sind freiwillig. Im Bereich **Mein Grammatiktraining** wählst du eine Regel mit bisherigen Versuchen und übst sie gezielt.

In Übersetzungen, Dialogen, Schreibaufgaben und Grammatikübungen öffnet **Sprachcheck** eine zusätzliche Prüfung. Eine Korrektur lässt sich als Entwurf übernehmen. Die App bewertet die Antwort erst beim Einreichen. Ein formal richtiger Satz kann die Frage verfehlen.

**Mit LanguageTool prüfen** ist optional und benötigt einen eigenen Server. Die App fragt vor jeder Übertragung. Ohne Server bleibt die lokale Prüfung verfügbar. Für die zusätzliche Prüfung über USB kannst du den mitgelieferten Server auf deinem PC starten.

[Einrichtung, Messungen und Grenzen](docs/grammar-studio.md)

## Luma Safe · 0.16.0

Öffne **Profil → Einstellungen → Luma Safe**. Mit **Backup jetzt erstellen** speicherst du einen geprüften Stand auf dem Gerät. Unter **Automatische Sicherungen** kannst du täglich bei Änderungen oder wöchentlich sichern lassen. Die fünf jüngsten automatischen Sicherungen einschließlich der Schutzkopien bleiben im Verlauf.

Für einen Gerätewechsel aktiviere **Export mit Passwort**, tippe auf **Backup exportieren** und wähle den Speicherort im Android-Dateidialog. Bewahre das Passwort getrennt auf. **Interne Kopien gehen bei der Deinstallation verloren.** Sichere regelmäßig eine `.lumabackup`-Datei außerhalb des Geräts.

Beim ersten Start oder in Luma Safe öffnest du **Backup wiederherstellen**. Prüfe Datum, Kurse, XP und Prüfungsergebnisse. Erst **Lernstand ersetzen** übernimmt die Daten. Eine interne Kopie des bisherigen Stands findest du im Verlauf.

[Dateiformat](BACKUP_FORMAT.md) · [Datenschutz, Wiederanlauf und Grenzen](DATA_PROTECTION.md)

## Französisch A1 · 0.15.0

Wähle **Deutsch → Französisch → Französischkurs · A1 bis C1 → Pfad**. Jedes der 27 Lernfelder enthält vier Lektionen, zwei Dialoge und eine Lernfeldprüfung. Unter „Schritt für Schritt“ siehst du deinen Fortschritt und kannst ab drei geübten Ausdrücken wiederholen.

Für freies Training wähle **Deutsch → Französisch → A1-Training · 30 Themen**. Jedes Thema bietet 40 Ausdrücke, zwei Beispiele pro Eintrag, eine Grammatikregel und ein passendes Rollenspiel. Die vier internen Lernabschnitte A1.1 bis A1.4 passen sich an deine Ergebnisse an. Unter **Profil → Einstellungen** kannst du Schwierigkeit und Lektionslänge selbst wählen.

**Nachsprechen üben** startet eine kurze Runde mit einzelnen Ausdrücken und Sätzen. Du kannst dir das Beispiel langsam oder normal anhören und bei Bedarf **Schriftlich weiterüben** wählen. Für die Beispiele brauchst du eine lokale französische Stimme. Eine Aufnahme beginnt erst auf Wunsch.

[Französisch A1 und technische Grenzen](docs/international.md)

## Englische Grammatik · 0.13.1

Luma prüft englische Übungen vor der Anzeige und beim Fortsetzen einer Runde. Bei „I don't know his name.“ ist zum Beispiel auch „I have no idea what his name is.“ möglich. Lücken übernehmen die Schreibweise aus dem vollständigen Satz. Die fachliche Durchsicht des Englischkurses steht aus.

[Prüfbericht](GRAMMAR_QUALITY_REPORT.md)

## Lektionslänge und Abwechslung · 0.13.0

Eine normale Lektion startet mit **10 Ausdrücken und 18 Aufgaben**. Unter **Profil → Einstellungen → Lektionslänge** wählst du Quick Learn, Standard oder Intensiv. Mit **−** und **+** passt du die Zahl der Aufgaben an. Die Einstellung gilt für neue Runden in beiden Sprachen. Pausierte Runden behalten ihre ursprüngliche Reihenfolge und Länge.

Im Lernpfad zeigt die Vorschau das Hauptthema sowie ergänzende Wörter. Die Aufgaben führen vom Kennenlernen über Verständnis, Satzbau und Grammatik zur eigenen Anwendung und einer Abschlusswiederholung. Über **Neue Wörter ansehen** kannst du dir bis zu drei noch unbekannte Ausdrücke des Abschnitts zeigen lassen. Eine falsche Antwort kann am Ende als **Wiederholung** zurückkehren. Die erste Antwort zählt für die Lektionswertung.

[Technik und Tests](TESTING.md)

## Belohnungen und Sprachvorschau · 0.12.0

Am Ende einer Lernrunde siehst du die verdienten XP, die Genauigkeit und den Levelfortschritt. Bei einem Aufstieg füllt sich der XP-Balken und wechselt zum neuen Level. Der Bildschirm fasst alle Aufstiege der Runde zusammen. Mit **Überspringen** gelangst du sofort zur Auswertung. Nach der Animation heißt die Schaltfläche **Fortfahren**. Auch die Android-Zurück-Taste schließt die Animation. Die Gutschrift bleibt erhalten.

Unter **Profil → Einstellungen → Töne und Feedback** kannst du Level- und Ranganimationen getrennt schalten, Partikel reduzieren, Erfolgssounds ausschalten und die Melodien vorhören. Luma Focus und Deep Focus verwenden eine kurze, ruhige Variante. Sind Animationen systemweit ausgeschaltet, erscheint die Auswertung direkt. Für die automatischen Aufstiege gelten auch die bestehenden Schalter für Luma Quest, Ränge, Animationen und Töne.

In der Sprachauswahl findest du unter **Weitere Sprachen** die beiden Vorschauen **Vietnamesisch · Tiếng Việt** und **Polnisch · Polski**. Ein Tipp öffnet eine Information und lässt deinen aktiven Kurs unverändert.

[Die sechs Rangmotive ansehen](docs/celebrations.png) · [Prüfprotokoll](TESTING.md)

## Englisch A1 · 0.11.0

Öffne **Lernpfad → A1-Training · 25 Themen** und wähle ein Thema. Im Bereich **Wortschatz** findest du die Ausdrücke mit zwei zweisprachigen Beispielen. In jedem Thema kannst du eine Regel nachlesen, ein passendes Rollenspiel öffnen und eine kurze Runde mit Quick Learn starten. Für die Beispiele und Hörübungen brauchst du eine englische Offline-Stimme auf dem Gerät.

- Unter **Profil → Einstellungen → Schwierigkeit · Englisch A1** wählst du Automatisch, Sehr einfach, Einfach, Mittel oder Anspruchsvoll. Die Automatik berücksichtigt die letzten Antworten pro Thema, Hilfen, Wortstände und Grammatik. Deine Antwortzeit hat keinen Einfluss. Änderungen gelten ab der nächsten Runde.
- Bei einer freien Eingabe kannst du erst einen Hinweis und dann ein Beispiel aufrufen. Für eine höfliche Kaffeebestellung sind unter anderem „A coffee, please.“ und „Could I get a coffee, please?“ möglich. Kann Luma eine Formulierung nicht einordnen, kannst du sie ohne Punktabzug ändern.
- Unter **Englischkurs · A1 bis C1 → Tests → A1.4 · Alltagstest** kannst du dich an zwölf kurzen Texten versuchen. Das Ergebnis dient der Selbsteinschätzung. Die vier A1-Unterteilungen sind interne Übungsstufen.

Das neue Training ergänzt die 54 bisherigen Lektionen um 1.000 Ausdrücke, 2.000 aus Vorlagen und Einzelbeispielen gebildete englische Sätze und 25 Kurztexte. Der französische Kurs bleibt separat. Der [Lehrplan](CURRICULUM.md) erläutert die Zählweise und offene Lernziele. [Kursformat](CONTENT_FORMAT.md) und [Prüfprotokoll](TESTING.md) beschreiben die technische Umsetzung.

## Luma International 0.10.0

Tippe beim Einrichten auf **DE → EN** oder später im **Lernpfad** oben auf den Sprachnamen. Wähle **Deutsch → Französisch**. Du kannst im Profil jederzeit zurückwechseln. Beide Pakete sind in der APK enthalten.

- **Französischkurs · A1 bis C1** startet mit neun Kapiteln und 27 A1-Lernfeldern. Pro Feld übst du Lesen, Hören, Sprechen, Schreiben, Grammatik und Wortschatz. Die Mikrolektion kombiniert drei Aufgaben. A2 bis C1 zeigen geplante Lernziele. Eine fachlich geprüfte vollständige GER-Stufe liegt noch nicht vor.
- **Grammatik** bietet 18 französische Merkzettel mit Beispielen, Erklärungen und Übungen. Das Kurswörterbuch enthält 108 Einträge mit Zusatzangaben wie Geschlecht, Artikel, Plural und Konjugationen. Der bisherige Trainer bleibt verfügbar. Die 1.200 Einträge im neuen A1-Training werden separat gezählt.
- **Dialoge** bietet 54 französische Rollenspiele. Im Restaurant kannst du etwa „Je voudrais de la soupe“ oder „Un potage, s’il vous plaît“ schreiben. Bei einer offenen Frage bleibt der Versuch unbewertet. Die Erkennung ist regelbasiert und versteht nur die jeweils unterstützten Absichten.
- **Tests** führt zu einem internen A1-Einstiegstest mit sechs Aufgaben, Bereichstests, dem A1.4-Alltagstest, der Abschlussübung mit zwölf Fragen und dem Prüfungsverlauf. Im **Kursprofil** stehen deine Kompetenzwerte und der nächste Übungsschritt. Die Ergebnisse dienen deiner Orientierung.
- **Luma Quest → Rekorde** zeigt Stempel und persönliche Erfolge. Für einen Stempel löst du mindestens vier von sechs Fragen der Kapitelchallenge richtig. Quests, Übungen, Merkzettel und Prüfungen sind pro Sprache getrennt. XP, Level, Streak, Profilmotiv und Einstellungen gehören zum gemeinsamen Profil.
- Für Hörübungen brauchst du lokal installierte französische Stimmdaten für Frankreich. Ab Android 12 kann das Mikrofon bei vorhandener lokaler Erkennung Französisch transkribieren. Die Texteingabe bleibt verfügbar. Luma bewertet keine Aussprache. Es gibt keine zusätzliche KI oder Cloud-Verbindung.

[Technik, Kursinhalte und Grenzen](docs/international.md) · [Prüfprotokoll](TESTING.md) · [Französisches Kurspaket](app/src/main/resources/courses/de-fr-v2.json)

## Luma Quest 0.9.0 · Phase 1

Über **Lernpfad → Luma Quest** erreichst du deine Tages- und Wochenziele, Rekorde und Rangabzeichen. Unter **Profil → Einstellungen → Motivation und Streak** kannst du Luma Quest komplett pausieren oder Quests, Combos, Erfolge, Ränge und zusätzliche Töne einzeln ausschalten. Dein Lernpfad bleibt offen. Der Spielrang zeigt Aktivität an. Die getrennte Auswertung deiner Sprachkompetenzen steht im jeweiligen **Sprachkurs → Profil**.

![Luma Quest mit Rangabzeichen und Tagesziel](docs/quest.png)

### Ränge und Fortschritt

| Level | Rang | Profilmotiv |
| --- | --- | --- |
| 1–9 | Novice | Keimling |
| 10–24 | Explorer | Kompass |
| 25–49 | Adventurer | Gipfel |
| 50–74 | Scholar | Buch |
| 75–99 | Master | Kristall |
| ab 100 | Language Legend | Stern |

Jeder Rang hat eine eigene Farbgebung und ein gezeichnetes Abzeichen. Unter **Ränge** lässt sich ein bereits freigeschaltetes Motiv als Profilabzeichen wählen. **Aktuellen Rang tragen** folgt den Aufstiegen automatisch. Beim Update bleiben die bisherigen Lern-XP, das erreichte Level und der Fortschritt innerhalb dieses Levels erhalten. Das aktuelle Level benötigt insgesamt 100 XP. Die nächsten Stufen benötigen jeweils vier XP mehr als die vorangegangene. Bei einer Neuinstallation beginnt die Kurve auf Level 1.

### Quests und Combos

- **Quests** zeigt täglich zwei und wöchentlich zwei Aufgaben. Jede Tagesquest bringt einmalig 8 Bonus-XP, jede Wochenquest 20. Einmal pro Lerntag kann eine offene Tagesquest getauscht werden. Die Ersatzaufgabe beginnt bei null. Bereits verdiente XP bleiben erhalten.
- Der Wechsel erfolgt um Mitternacht in der beim Einrichten gespeicherten Zeitzone. Die Woche beginnt am Montag. Das Erreichen der Ziele wird beim Lernen geprüft. Es ist kein Hintergrunddienst nötig.
- Der Generator berücksichtigt die bisherigen Versuche und Fehler bei Vokabeln, Regeln und Lesefragen, verfügbare Lektionen, Dialoge, abgeschlossene Runden der vorigen sieben Tage und die Wiederholungsstufen. Er bevorzugt einen passenden Übungsschwerpunkt. Das Wochenziel und die verbleibenden Tage begrenzen den Umfang. Der Focus-Modus verkleinert Aufgaben und vermeidet zusätzliche Töne und Aufstiegsanimationen.
- Für eine Serie von 3, 5, 10, 15 und 25 richtigen Antworten gibt es der Reihe nach 1, 2, 3, 4 und 5 Bonus-XP. Maximal 15 Combo-XP sind pro Lerntag möglich. Eine gewertete falsche Antwort beendet die Serie. Die Bestleistung bleibt gespeichert. Pausen, unklare Antworten, Selbstchecks und Prüfungen verändern die Serie nicht. Einzelne richtige Antworten können bereits vor dem Rundenabschluss belohnt werden.
- **Rekorde** zeigt die Aufteilung in Lern-XP, Quest-XP und Combo-XP. Die Summe bestimmt das Level. Tagesziel, Kalender und bisherige XP-Abzeichen verwenden weiterhin die Lern-XP. Persönliche Rekorde und bereits erworbene Abzeichen bleiben erhalten. Die 14 neuen Abzeichen verteilen sich auf zehn Kategorien. Ein Prüfungsabzeichen bedeutet Teilnahme. Die interne A1-Abschlussprüfung muss dafür vollständig bearbeitet sein.
- Bei aktivierten Effekten spielen die kurzen Combo- und Quest-Töne nach der Antwort über SoundPool. Fallen mehrere Meilensteine zusammen, bündelt Luma die Anzeige und priorisiert einen Ton. Im Prüfungsverlauf bleiben die Combo-Hinweise aus. Lautstärke und Animationen lassen sich unter **Töne und Feedback** einstellen.

### Speicherung und Grenzen

Die additive Room-Migration 4 → 5 legt `Journey`, `Mission` und `QuestReceipt` an. Die bestehenden Datensätze bleiben bestehen. Die stabile Ereigniskennung verhindert, dass ein doppelt ausgelöster Schritt erneut zahlt. Quest-Belege speichern Kennung, Lerntag und Bonusbeträge. Sie enthalten keine Antworten oder Aufnahmen. Aktualisierungen erfolgen in derselben Datenbanktransaktion wie der Lernschritt. Die lokale Belegliste wächst mit der Zahl der Ereignisse. Eine spätere Verdichtung muss den Schutz vor Doppelbuchungen erhalten.

Beim ersten Start werden bestehende Lernzeit, Dialogabschlüsse und bearbeitete Lernpfadlektionen berücksichtigt. Neue Serien und Quests beginnen mit dem Update. Fehlerhäufigkeiten und Wiederholungsstufen liefern eine einfache Heuristik für den Umfang, keine GER-Einstufung. Fragen zum Leseverständnis stammen derzeit aus dem A1-Abschnitt. Lernzeit erfasst aktive Wortübungen und abgeschlossene Dialoge. Weiterführende Herausforderungen, virtuelle Währung, Avatare und Sammlungen stehen in der [Roadmap](ROADMAP.md).

## Englischkurs 0.8.0

Öffne **Lernpfad → Englischkurs · A1 bis C1**. Du kannst direkt mit dem ersten Lernfeld beginnen, unter **Tests** den A1-Einstieg wählen oder unter **Profil** eine einzelne Kompetenz trainieren. Über den Stufenwähler siehst du die Ziele von A1 bis C1. Spielbar ist der erste A1-Abschnitt. Die weiteren Stufen sind als Planung gekennzeichnet.

- Vier Kapitel mit zwölf Lernfeldern verbinden kurze Texte, Hörfragen, eigene Antworten, Grammatik und Wortschatz. Du kannst in kurzen Runden mit drei Karten üben. Die meisten Fragen haben eine direkte Erklärung. Sprech- und Schreibaufgaben enthalten Beispiele und zwei Kriterien zur Selbstkontrolle.
- Die Kurssuche findet Wortanfänge in beiden Sprachen. In der Grammatikbibliothek gibt es jetzt auch **Sein mit am, is und are** mit Übungen und persönlichem Merkzettel. Die bisherigen 54 Lektionen und 18 Rollenspiele bleiben erreichbar.
- Eine lokale englische Android-Stimme ermöglicht Hörübungen und Kurzdiktate in zwei Geschwindigkeiten. Ohne installierte Stimme bleibt der Hörbereich offen. Die vorhandene optionale Vosk-Erkennung liefert einen bearbeitbaren Text. Transkripte können gerade bei Namen und Buchstaben abweichen. Die App bewertet keine Aussprache. Es wurde kein weiteres Modell integriert.
- Die Kursrunde besitzt einen eigenen Speicherplatz. Die App sichert Antworten und speichert Schreibentwürfe nach kurzer Eingabepause oder beim Pausieren. Beim unmittelbaren Prozessende können die letzten Zeichen fehlen. Sprechtexte werden beim Verlassen verworfen. Ein Abschluss sichert Stand und Wiederholungstermin, die letzte Auswertung bleibt abrufbar.
- Die Auswahl berücksichtigt fällige Wiederholungen, Fehler, bearbeitete Karten, vorhandene Regel- und Wortstände sowie Interessen. Ein erfolgreich bearbeiteter Bereich ist eine Momentaufnahme. Die Tests dienen der Orientierung im A1-Abschnitt. XP und Streaks sind Motivationshilfen.

Die [Lernziele und Bewertung](CURRICULUM.md), das [Kursformat](CONTENT_FORMAT.md), der [Testbericht](TESTING.md) und die [weiteren Schritte](ROADMAP.md) beschreiben den Umfang dieses Entwicklungsschritts. Eine unabhängige fachliche Prüfung der Inhalte ist offen.

Die folgenden Ansichten stammen aus dem Robolectric-Test der Compose-Oberfläche.

| Einstieg | Lernpfad | Einstellungen |
| --- | --- | --- |
| ![Tagesziel wählen](docs/welcome.png) | ![Lektion auswählen](docs/path.png) | ![Dunkelmodus](docs/settings.png) |

## Grammatik ab Luma 0.6.0

Öffne **Lernpfad → Grammatik**. Die Bibliothek behandelt 28 englische Grammatikthemen, davon 17 für A1. A1, A2 und B1 helfen bei der Auswahl. Die Themen bilden jeweils einen Ausschnitt der Stufe ab. Jede Karte enthält eine kurze Erklärung, einen Merksatz, einen Beispielsatz und auf Wunsch mehr Beispiele, typische Fehler und Ausnahmen.

| Bibliothek | Eine Regel lernen | Rückmeldung im Gespräch |
| --- | --- | --- |
| ![Themen und Stufen](docs/grammar.png) | ![Beispiel für das Simple Present](docs/present.png) | ![Markierter Fehler mit Wiederholungsaufgabe](docs/correction.png) |

- **Regel merken** legt einen Eintrag unter **Meine Merkzettel** an. Dort kannst du eine eigene Notiz ändern, Favoriten und gelernte Regeln markieren und nach Thema, Stufe oder Favoriten sortieren. Auf Wunsch merkt Luma eine Regel ab dem zweiten erkannten Fehler automatisch. Die persönliche Markierung „Gelernt“ ändert den Wiederholungsplan nicht.
- **Regel üben** startet drei Aufgaben zum Thema. **Mikrotraining starten** mischt Themen und bevorzugt fällige Regeln und wiederholte Fehler. Richtige Wiederholungen in zeitlichem Abstand verlängern den Abstand auf 1, 3, 7, 14, 30 und 60 Tage. Ein Fehler macht die Regel wieder fällig. Einzelne Wiederholungsaufgaben im Feedback bringen keine XP.
- **Grammatikprüfung** bietet 5, 10 oder 20 Aufgaben, gemischt, zu einer Regel oder zu bisherigen Fehlern. Möglich sind Lücken, Korrekturen, Zeitformauswahl, Wortreihenfolge, eigene Sätze mit deutscher Vorgabe und Zeitwechsel. Zeitformaufgaben gibt es nur bei geeigneten Vorlagen. In längeren Themenprüfungen wiederholen sich Satzmuster mit anderen Namen oder Orten.
- **Pause** und die Zurück-Taste sichern auch den Entwurf. Nach jeder bewerteten Antwort sichert Luma den Stand. Bei unerwartetem Prozessende kann der letzte noch nicht abgegebene Entwurf verloren gehen. Eine Grammatikrunde hat einen eigenen Platz neben der regulären Lektion. Bei Abbruch bleiben bereits erfasste Regelversuche erhalten.
- **Training** gibt sofort Rückmeldung mit Ton, **Prüfungen** zeigen Lösungen erst am Ende und spielen während der Prüfung keine Bewertungstöne. Die Auswertung nennt Punkte, Prozent, Stärken und Wiederholungsthemen. Öffne eine Aufgabe für die Einzelkorrektur. Pro richtiger Antwort gibt es beim Abschluss einmalig 5 XP. Unbewertete Antworten zählen weder als Fehler noch für die Prozentzahl. Eine vollständig unbewertete Runde bringt keine XP und keinen Streak.
- Bei unterstützten Fehlern markiert Luma die Stelle und zeigt eine mögliche Korrektur. **Zur Regel** öffnet die Erklärung direkt in der Aufgabe. Beim Beispiel „She work in a restaurant.“ markiert Luma „work“ und schlägt „She works in a restaurant.“ vor.

### Technik und Grenzen

Die lokale `GrammarEngine` prüft ausgewählte Muster in freien Lern- und Dialogantworten. Sie unterscheidet Grammatik, Rechtschreibung, Zeichensetzung und Stil. Äquivalenzen umfassen bekannte Kurzformen, Synonyme, Höflichkeitsformen und einige umgestellte Zeitangaben. Stil und Zeichensetzung führen für sich zu keinem Fehlerpunkt. Bei unbekannten Satzvarianten meldet Luma Unsicherheit. In Grammatikrunden kannst du die Antwort dann ohne Wertung überspringen, in Lektionen oder Gesprächen neu formulieren. Bei Hör- und Nachsprechaufgaben zählt die vorgegebene Wortfolge.

Die Regeln können Fehler übersehen oder korrekte Sätze missverstehen. Sie zeigen jeweils einen Befund. Es gibt keine allgemeine Bedeutungsprüfung und keine Einstufung des gesamten Sprachniveaus. Die Schnittstelle `GrammarValidator` trennt die Bewertung von der Anzeige. Die APK enthält kein Sprachmodell zur Grammatikprüfung.

`grammar/Library.kt` enthält die deutsch-englischen Beispiele und die jeweiligen Fehlervarianten. `GrammarExerciseGenerator` und `GrammarExamEngine` erzeugen und bewerten die Runden. Die reguläre Exercise Engine nutzt dieselbe Prüfung für Texte. Die Room-Migration 2 → 3 ergänzt ausschließlich `GrammarNote`, `GrammarProgress`, `GrammarPreferences` und `GrammarSlot`. Die App speichert die Antworten der laufenden und der letzten abgeschlossenen Grammatikrunde lokal, damit du Lösungen wieder öffnen kannst. Die XP-Historie enthält nur das Ergebnis. Der nächste Abschluss ersetzt die letzte Detailansicht.

## Focus und Motivation seit 0.5.0

Wähle auf dem **Lernpfad** eine gemischte Runde oder öffne wie bisher eine einzelne Lektion. Keine Aufgabe läuft ab.

| Modus | Umfang | Lernfortschritt |
| --- | --- | --- |
| Quick Learn | 3–5 Ausdrücke, 5–8 Aufgaben | XP und Lerntag beim Abschluss |
| Standard | 8–12 Ausdrücke, 15–20 Aufgaben | Gemischte Vokabeln, Wiederholung, XP und Lerntag |
| Intensiv | 15–20 Ausdrücke, 25–35 Aufgaben | Vertiefung und Anwendung |
| Deep Focus | Offenes Training in Etappen zu 5 Aufgaben | 5 XP sofort pro richtiger Antwort, kein zusätzlicher Abschlussbonus |
| Lernpfad | Eingestellte Lektionslänge | Fortschritt im Kurs, XP und Lerntag |

**Profil → Einstellungen → Luma Focus** reduziert die Bewegung und teilt die Runde in kleine Etappen. Lektionen, Worttraining, Standard und Intensiv haben dann fünf reguläre Aufgaben. Fehlerkorrekturen können hinzukommen. Quick Learn bleibt bei drei Aufgaben. Deep Focus funktioniert unabhängig von diesem Schalter. Der Pausenhinweis ist freiwillig und kann nach 15, 25 oder 45 Minuten erscheinen. Beim Verlassen des Bildschirms läuft die aktive Lernzeit nicht weiter.

**Pause** sichert die Runde und führt zurück. Über **Fortsetzen** gelangst du nach einem App-Neustart zur aktuellen Aufgabe oder zum letzten Feedback. **Neu beginnen** verlangt eine Bestätigung. Es gibt einen Speicherplatz für eine Übungsrunde. Der Start einer weiteren Runde erfordert bei belegtem Platz eine Entscheidung. Bereits verbuchte XP und Wortstände bleiben bestehen. Ungeprüfte Eingaben in Wortlektionen und Gesprächsverläufe werden nicht dauerhaft gespeichert.

| Kurze Übung | Fortsetzen nach einer Pause |
| --- | --- |
| ![Focus-Aufgabe](docs/focus.png) | ![Gespeicherte Runde](docs/resume.png) |

### Einstellungen und Motivation

- **Töne und Feedback** bietet eine Vorschau für richtige und falsche Antworten, Abschluss, Levelaufstieg, Erfolge, Combos und Quests. Bei Neuinstallationen sind Effekte eingeschaltet. Vorhandene Schalterstellungen bleiben beim Update erhalten. Lautstärke, Erfolgston, beide Vibrationsarten und Animationen lassen sich einstellen. Die Effekte nutzen die Medienlautstärke und einen eigenen Regler von 0 bis 100 %. Die Vorschau funktioniert auch bei deaktiviertem Schalter. Bei 0 % bleibt sie stumm. Die Sprachausgabe bleibt separat steuerbar.
- **Motivation und Streak** enthält Schalter für Quests, Bonusaufgaben, Wiedereinstieg und Streak-Schutz. Wähle bei Bedarf ein Wochenziel von einem bis sieben Tagen. Die Woche beginnt montags. Null schaltet das Wochenziel aus.
- **Statistik** zeigt Tages- und Wochenquests, Rekorde und den monatsweise blätterbaren Kalender. Fortschrittsziele geben Orientierung ohne XP-Abzug. Der Kalender unterscheidet Abschluss, Übung ohne Abschluss und geschützte Tage. Die Zeiterfassung zählt aktive Übungszeit bis zu geprüften Antworten sowie abgeschlossene Dialoge. Frühere Versionen haben keine Lernzeit aufgezeichnet.
- **Profil** zeigt Abzeichen für Themen, Dialoge, XP-Meilensteine und die erste gemeisterte Vokabel. Unter **Wörter** siehst du die Stufe von 0 bis 6. Stufe 6 bedeutet „Gemeistert“. Fällige Wiederholungen bleiben sinnvoll.
- **Interessen** umfasst Kochen und Gastronomie, IT und Linux, Gaming, Reisen, Eisenbahn und Verkehr, Alltag, Beruf und Technik. Passende Inhalte erhalten bei der gemischten Auswahl das fünffache Gewicht. Dialoge werden im jeweiligen Lernfeld vorgezogen und mit einem Stern markiert. Gezielt geöffnete Lektionen behalten ihre Wortgruppe.
- **Erinnerungen** sind aus. Erst beim Einschalten fragt Luma bei Bedarf nach der Android-Berechtigung. Eine frei einstellbare tägliche Uhrzeit, einzelne Wochentage und eine Ruhezeit sind konfigurierbar. Bei gleichen Ruhezeitgrenzen bleibt der ganze Tag ruhig. Android darf eine Zustellung verschieben. Luma prüft Wochentag und Ruhezeit bei der Auslieferung erneut. Ein einzelner lokaler Alarm wird nach Ablauf, Neustart, Update oder Änderung der Gerätezeit neu geplant. Es läuft kein dauerhafter Erinnerungsdienst.

### Anerkennung ohne Zeitdruck

Eine abgeschlossene Kurzrunde, ein Dialog oder ein Worttraining zählt ebenso wie eine Lektion. Bei Deep Focus zählt bereits die erste geprüfte Aufgabe. Ein Kalendertag kann den Streak höchstens einmal erhöhen. Der optionale Schutz überbrückt eine einzelne Lücke höchstens einmal in sieben Tagen. Der fehlende Tag gibt weder XP noch einen zusätzlichen Lerntag.

Ab drei Tagen seit dem letzten Abschluss bietet Luma eine Auffrischung mit drei Aufgaben an, bevorzugt mit bekannten Wörtern. Die 10 Extra-XP sind höchstens einmal in sieben Tagen verfügbar. Nach manchen regulären Runden bietet Luma eine freiwillige Bonusfrage an. Du kannst direkt zum Lernpfad zurückkehren. Dein Ergebnis ist zu diesem Zeitpunkt bereits gespeichert.

### Technische Hinweise

`FocusSettings`, `SavedRound` und `StudyEvent` ergänzen die bestehenden zwölf Tabellen durch die explizite Room-Migration 1 → 2. Die Aufgabenfolge, der Seed, Antwortbewertungen, Wiederholungen, der aktuelle Index und die noch offenen XP gehören zum lokalen Speicherstand. Eine eindeutige Kennung pro beantworteter Aufgabe schützt den Wortstand und die Deep-Focus-XP vor doppelter Verbuchung. Deep Focus behält den aktuellen Block, die Zähler und kompakte Fingerabdrücke der früheren Aufgaben. Das erlaubt den Duplikatschutz auch nach einer Pause.

Die Antworttöne steigen bei Erfolg in 440 ms an und fallen bei einem Fehler in 420 ms ab. Die sieben kurzen PCM-Dateien entstehen mit `python3 tools/tones.py` aus eigenen Sinustönen. SoundPool lädt sie vor. Eindeutige Ereignisse lösen die Wiedergabe aus. Die Wiedergabe konkurriert nicht mit der Sprachausgabe. Es ist kein Download nötig.

Gradle verwendet maximal zwei Worker, keine parallelen Projekt-Builds und keinen dauerhaft laufenden Daemon. Kotlin kompiliert im Gradle-Prozess. Der JVM-Heap ist auf 1.280 MiB begrenzt, der Heap der Tests auf 768 MiB. Diese Werte betreffen den Heap, nicht den gesamten Arbeitsspeicher. Für knappe Systeme kann `--max-workers=1` ergänzt werden.

## Freie Dialogantworten ab 0.7.0

Öffne **Dialoge → Mittagessen bestellen**. Probiere „The soup sounds good“ oder „I'd like two bowls of tomato soup“. Jo erkennt die Bestellung und fragt nach Brot. Bei „I don't want soup“ bleibt die Frage offen. „Soup or sandwich?“ führt zu einer Rückfrage. Die Beispiele unter **Beispiele anzeigen** sind freiwillige Hilfen.

Luma kann im Mittagsdialog auch „I would have to soup“ als Suppenbestellung verstehen. Bei einer getippten Eingabe siehst du zusätzlich den Artikelhinweis zu „the“. Bei einem unverändert übernommenen Sprachvorschlag weist die App auf die mögliche Verwechslung hin, ohne einen persönlichen Grammatikfehler zu speichern.

Der [technische Überblick zur Dialogerkennung](docs/dialog-engine.md) beschreibt die lokalen Sprachdaten, die Entscheidungsregeln, die Tests und die Grenzen der 18 geführten Szenen.

## Dialoge auf Englisch

Öffne **Dialoge → Im Café bestellen**. Höre die Frage an, tippe auf **Sprechen** und sage „I'd like a coffee, please“. Kontrolliere den erkannten Text und tippe auf **Antwort senden**. Sam fragt nach Milch. Wenn du stattdessen Tee bestellst, fragt Sam nach der Teesorte. Vosk kann bis zu drei Vorschläge liefern. Tippe auf eine Alternative oder auf **Erkannten Text bearbeiten**. Über **Eigene Antwort tippen** kannst du direkt frei schreiben. Das Mikrofon ist dafür optional.

Jedes der neun Lernfelder hat sechs Lektionen und zwei Rollenspiele mit je vier oder fünf Antworten. Die Situationen reichen vom Bestellen und Reisen bis zu Terminen, Meinungen und Kompromissen. **Beispiele anzeigen** bietet zwei mögliche Formulierungen zum Anhören und Ausprobieren. Mit **Hilfe aus** kannst du die deutschen Hinweise ausblenden.

Unter **Dialoge** stellst du die Schwierigkeit für neue Gespräche bis zum nächsten App-Prozessstart ein. **Leicht** zeigt die Übersetzung und die Aufgabe an und erlaubt zwei leicht vertippte Wörter. **Mittel** zeigt die Aufgabe. **Schwer** beginnt auf Englisch ohne Lösungshinweis. In beiden höheren Stufen darf ein längeres Wort leicht abweichen. Mit **Übersetzen** liest du die deutsche Fassung der aktuellen Äußerung, einschließlich der Reaktion auf deine vorherige Antwort. Alle Hilfen sind optional.

Luma verwendet Regeln auf dem Gerät. Die aktuelle Frage bestimmt die möglichen Absichten. So führen „May I get a cup of coffee?“ und „A coffee, please!“ zur Frage nach Milch. „I would like some tea“ führt zur Wahl der Teesorte. Auch später reagiert das Gegenüber passend zur gewählten Antwort. Bei „I wants coffee“ geht die Bestellung weiter und Luma erklärt separat die Verbform. Wenn eine Antwort offenbleibt, kannst du sie mit **Erneut versuchen** ändern. Unklare Antworten führen zu keinem Fehlerabzug.

Die Regeln zerlegen freie Bestellungen in Phrasen, Gegenstände, Mengen und Wünsche. Weitere Szenen nutzen bekannte Absichten, Synonyme, Kurzformen und einen Vergleich normalisierter Wortfolgen. Sie prüfen einige häufige Grammatikfehler. Andere korrekte Sätze können unbekannt bleiben, falsche Sätze können akzeptiert werden. Der Gesprächsverlauf folgt den vorbereiteten Situationen. Der Wortschatz der Offline-Spracherkennung ist enger als die Texteingabe.

Die App hält den Verlauf nur während der Runde im Arbeitsspeicher. Room speichert beim Abschluss die Sitzungs- und Dialogkennung, Zeitangaben, die Anzahl der Antworten und Ersttreffer sowie die XP als Training. Die Szenen in `data/Dialogues.kt` und die neuen Lektionen in `data/ConversationTopics.kt` verwenden stabile IDs. Der Katalog wird über Upserts aktualisiert.

| Auswahl der Rollenspiele | Gespräch mit Beispielen |
| --- | --- |
| ![Dialoge](docs/dialogues.png) | ![Kaffee bestellen](docs/cafe.png) |

## Englisch sprechen üben ab Version 0.2.0

Öffne eine Lektion oder wähle unter **Wörter** eine Wortgruppe aus. Mit **Sprechen üben** startest du eine Runde mit einzelnen Ausdrücken und ganzen Sätzen in der gewählten Länge. Wenn eine englische Offline-Stimme eingerichtet ist und die Hörübungen aktiviert sind, kannst du dir die Beispiele vorlesen lassen.

Tippe auf **Sprechen**, erlaube den Mikrofonzugriff und warte auf „Sprich jetzt“. Nach einer Pause, beim Tippen auf **Fertig** oder nach rund acht Sekunden endet die Aufnahme. Du siehst den erkannten Text und kannst den Versuch wiederholen. Erst **Prüfen** wertet deine Antwort. Die App vergleicht die erkannten Wörter mit der Vorlage. Akzent und Lautbildung erhalten keine eigene Bewertung. Bei fehlender Berechtigung oder Problemen kannst du die Runde schriftlich fortsetzen.

Luma verwendet das mitgelieferte [englische Vosk-Modell](https://alphacephei.com/vosk/models) und verarbeitet die Sprache auf dem Gerät. Beim ersten Versuch entpackt die App das Modell in ihren privaten Speicher (rund 68 MiB). Das ZIP-Archiv hat die SHA-256-Prüfsumme `30f26242c4eb449f948e42cb302dd7a686cb29a3423a8367f99ff41780942498`. Das Modell, Vosk Android und JNA werden unter Apache 2.0 verwendet. Der [Lizenztext](app/src/main/assets/Apache-2.0.txt) ist in der APK enthalten.

## Version 0.1.1

Der [Fehlerbericht zum App-Start](docs/startfehler-0.1.1.md) dokumentiert die Exception auf Android, die Korrektur der Vorlagenprüfung und den Test auf dem Nothing Phone (3a).

## Architektur und Aufbau

Ein Android-Modul enthält drei Schichten unter `app/src/main/java/de/luma`.

- `ui` enthält die Compose-Oberfläche, die Navigation, den Sitzungszustand im ViewModel und die Anbindung an Android Text-to-Speech. Die UI beobachtet StateFlow und übermittelt Benutzeraktionen ans ViewModel.
- `domain` enthält die Lernregeln, die Aufgabengenerierung, die Bewertung und die zeitabhängigen Berechnungen. Diese Logik ist unabhängig von der Android-Oberfläche und lässt sich mit festen Zufallswerten und Zeitpunkten testen.
- `data` enthält den lokalen Kurskatalog, Room-Tabellen, DAO und Repository. Das Repository kapselt Schreibtransaktionen und stellt die Daten als Flow bereit.

Die Dialogauswertung läuft im ViewModel über `DialogueEngine` auf einem Hintergrund-Dispatcher. `DialogueContext` enthält Szene, aktuellen Gesprächsschritt, Verlauf und Stufe. Das englische Lexikon `app/src/main/resources/dialogue/en-v1.json` wird lokal mit Gson geladen. Die aktive `RuleBasedDialogueEngine` liefert eine `DialogueResponse` mit lokaler Antwortabsicht, Hilfetext und optionaler Reaktion. Für spätere Inferenz kann `ModelDialogueEngine` einen `LanguageModelProvider` verwenden. Der Adapter prüft den Antwortindex und fällt bei ungültigen Indizes auf die Regeln zurück. Es gibt kein installiertes LLM und keinen Ollama-Client. Die Internetberechtigung wird für die Updatesuche, APK-Downloads und die optionale Prüfung über einen eigenen LanguageTool-Server verwendet.

Vor der Aufgabengenerierung prüft `Catalog.playable()` unter anderem Kurszuordnung, Vorlagen und mindestens vier unterscheidbare Antwortmöglichkeiten. Unbrauchbare Lektionen werden im Speicher ausgesondert. Ein Hinweis im Lernfeld und ein Logcat-Eintrag unter `Luma` helfen bei der Diagnose. Die jeweiligen Fortschrittsdaten bleiben in Room.

Die lokalen Tests liegen unter `app/src/test`, die Gerätetests unter `app/src/androidTest`. Der Entwicklungsplan steht in [ROADMAP.md](ROADMAP.md).

## APK bauen und installieren

Voraussetzungen sind ein JDK 17, die Android-SDK-Plattform 35 und Build Tools 35.0.0. Für die Installation per USB werden außerdem die Platform Tools mit ADB benötigt. Das Projekt kann in Android Studio geöffnet werden. Für die Kommandozeile müssen `JAVA_HOME` und `ANDROID_HOME` gesetzt sein. Alternativ kann `local.properties` mit einem Eintrag wie `sdk.dir=/pfad/zum/Android/Sdk` das SDK angeben.

Für die Konfiguration der Alpha-APK 0.18.0 und Tests ohne voreingestellte Netzwerkquelle verwende die folgenden Befehle. Ohne `-PlumaUpdateRepo=` wird die in `gradle.properties` hinterlegte Quelle verwendet.

```sh
./gradlew --max-workers=2 -PlumaUpdateRepo= assembleDebug assembleDebugAndroidTest
./gradlew --max-workers=2 -PlumaUpdateRepo= testDebugUnitTest lintDebug
```

Der erste Build und der erste Robolectric-Test benötigen Internet für Werkzeuge und Bibliotheken. Die installierte App läuft offline. Unter Windows ersetzt `gradlew.bat` den Aufruf `./gradlew`.

Die Debug-APK liegt unter `app/build/outputs/apk/debug/app-debug.apk`. Sie ist für lokale Tests signiert. Für ein Update mit Erhalt der Daten muss derselbe Signaturschlüssel verwendet werden. Eigene Builds verwenden einen eigenen Debug-Schlüssel und können die veröffentlichte APK daher nicht direkt aktualisieren. Private Schlüssel gehören nicht ins Repository.

1. Auf dem Telefon in den Geräteinformationen siebenmal auf die Build-Nummer tippen. USB-Debugging in den Entwickleroptionen einschalten.
2. Telefon per USB-Datenkabel verbinden, entsperren und den Dialog zum Debugging für den eigenen Rechner bestätigen.
3. Im Projektordner die folgenden Befehle ausführen. Das Gerät sollte bei ADB als `device` erscheinen.

```sh
adb devices
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

Alternativ die APK auf das Telefon kopieren, in der Dateien-App öffnen und dieser App falls nötig vorübergehend die Installation aus dieser Quelle erlauben. Die fertige App heißt **Luma**. USB-Debugging kann danach wieder ausgeschaltet werden.

## Lernen mit dem englischen Trainer

- Im englischen Lernpfad gibt es 54 Themen in neun Lernfeldern. Zum Kernwortschatz jedes Themas kommen passende Ausdrücke aus dem Kurs. Die erste Runde kann direkt nach Wahl des Tagesziels beginnen.
- Die Engine wählt die Ausdrücke gewichtet aus und kombiniert sie mit unterschiedlichen Satzvorlagen und Aufgabenformaten. Fälligkeit, Fehlerquote und Lernstufe beeinflussen die Auswahl. Die sechs Abschnitte einer regulären Lektion führen vom Erkennen zur selbstständigen Anwendung und Wiederholung. Wortgruppen begrenzen die Auswahl der Ablenkantworten.
- Subjektregeln bestimmen die passende Verbform in beiden Sprachen. Die Satzvorlagen enthalten geprüfte Kombinationen von Verben und Wortgruppen. Ab Stufe zwei kommen Formen der dritten Person hinzu. Die Texteingabe akzeptiert abweichende Großschreibung, Leerzeichen und abschließende Satzzeichen. Die Grammatikprüfung erkennt ausgewählte Synonyme und Varianten.
- Für Hörübungen muss die Android-Sprachausgabe eine englische Offline-Stimme anbieten. Bei Bedarf über die Systemeinstellungen englische Stimmdaten installieren und Hörübungen in Luma neu einschalten. Bei deaktivierter oder fehlender Stimme gibt es eine Auswahlaufgabe von Englisch nach Deutsch. Während einer Hörübung ist ein Wechsel zur Texteingabe mit deutscher Vorlage möglich.
- Bei Lektionen, Worttraining, Standard und Intensiv werden falsche Aufgaben einmal am Ende wiederholt. Fehler setzen die Vokabel sofort auf fällig. Richtige Antworten auf fällige Wörter verlängern das Intervall auf 1, 3, 7, 14, 30 und schließlich 60 Tage. Sofortige Korrekturen und vorzeitiges Üben verlängern das Intervall nicht.
- Ein Abschluss bringt 5 XP, jede richtige Erstantwort weitere 5 XP und eine perfekte Runde 5 Bonus-XP. Die Levelkurve ist im Abschnitt Luma Quest beschrieben. Worttraining und Dialoge zählen zum XP-Ziel. Für Themenabzeichen zählen die abgeschlossenen Lektionen des jeweiligen Lernfelds.
- Der lokale Kalender behält die Zeitzone des ersten Starts. Mitternacht und Sommerzeit folgen deren Regeln, auch unterwegs. Ohne Schutz und ohne Abschluss am Vortag oder heute wird der aktive Streak mit null angezeigt. Der Rekord bleibt erhalten.

## Speicherung, Erweiterungen und Grenzen

Room speichert den Kurskatalog, Wortstände, Einstellungen, abgeschlossene Runden, Streak und freigeschaltete Abzeichen in `luma.db`. Bei Wortübungen wird der Lernstand nach jedem geprüften Versuch gespeichert. Der Abschluss schreibt Historie, Streak und neue Abzeichen in derselben Transaktion. Eine eindeutige Sitzungs-ID verhindert doppelte Abschlüsse. Die laufende Runde bleibt bei Rotation im ViewModel. Nach einem Prozessabbruch kann man eine gespeicherte Übungsrunde fortsetzen. Eine Deinstallation löscht den lokalen Lernstand.

Das exportierte Schema liegt unter `app/schemas/de.luma.data.LumaDatabase/5.json`. Bei Änderungen die Versionsnummer erhöhen, explizite Migrationen am Room-Builder registrieren und mit dem bestehenden Schema testen. Es gibt keinen destruktiven Fallback. Weitere Kurse verwenden den [Sprachindex und versionierte Inhalte](CONTENT_FORMAT.md). Für die freie Eingabe braucht jede Sprache zusätzlich passende Auswertungsregeln.

Die App verwendet keine Analyse-SDKs und kein Konto. Eine Serveranfrage zur Sprachprüfung erfolgt nur nach Einzelbestätigung. Die Android-Sprachausgabe erhält nur vorgegebene Wörter und Sätze aus dem Kurs. Weder deine Sprachaufnahme noch der erkannte Text werden in Dateien, Logs oder der Datenbank gespeichert. Zeitstempel und eindeutige Abschluss-IDs erleichtern einen späteren optionalen Datenabgleich. Ein Sync-Protokoll, die Einwilligung und Konfliktauflösung sind noch zu entwickeln.

## Tests

`GrammarTest` prüft Beispiele, Fehlerstellen, Varianten, unklare Antworten und Prüfungen. `GrammarUiTest` prüft den Eingabeentwurf und eine Auswertung mit einer unbewerteten Antwort. `GrammarStorageTest` prüft das archivierte Schema 2, Merkzettel, doppeltes Einreichen und Wiederaufnahme. `AnswerSoundTest` prüft die Bewertungstöne aller acht regulären Aufgabenformen und im Gespräch. `GrammarDeviceTest` und `DialogueDeviceTest` verwenden isolierte Testprofile. `AudioFeedbackDeviceTest` spielt die beiden Vorschauen ab. Der einmalige Testparameter `enableLumaSounds=true` schaltet die Effekte im Geräteprofil ein und wird nur auf ausdrücklichen Wunsch übergeben.

`FocusTest` prüft die Modi, Interessen, XP, Ziele, Streak-Schutz, Tonereignisse und Erinnerungstermine. `FocusStorageTest` baut die alte Datenbank anhand des exportierten Schemas 1 auf und prüft Migration, Neustart und doppelte Verbuchungen. `FocusUiTest` prüft die Bedienung und das Weiterschalten bei Deep Focus. `FocusDeviceTest` prüft eine unbeantwortete Kurzrunde auf dem eingerichteten Gerät bei freiem Speicherplatz für eine Runde.

`ProgressTest` prüft XP, Level, Abzeichen, Lernintervalle und den Kalender einschließlich Sommerzeitwechsel und Reisen. `EngineTest` erzeugt mit reproduzierbarem Zufall Aufgaben in allen Lektionen und prüft Lösungen, Auswahlmöglichkeiten, Formen, Gewichtung und Wiederholungen. `AppTest` verwendet Robolectric, Compose und eine lokale Room-Datenbank für den Durchlauf einer Lektion und das erneute Öffnen der Daten. `DialogueTest` prüft alle Gesprächswege und Antwortvarianten. `AppTest` spielt einen Cafébesuch mit Wechsel zur Tastatur durch. `FirstStartDeviceTest` verwendet eine separate temporäre Room-Datenbank. `SpeakingDeviceTest` prüft die lokale Erkennung mit synthetischen Flite-Sprachbeispielen (Stimme slt, 16 kHz, Mono, 16 Bit) und Stille ohne Mikrofon. Zum Dialogtest gehören die Samples `lunch.pcm` und `decline.pcm` mit einer Suppenbestellung und ihrer Verneinung. Die Testbibliotheken werden nicht in die APK aufgenommen. Weitere manuelle Geräteprüfungen stehen in der Roadmap.

`FirstStartTest` vergleicht den geladenen Katalog mit den mitgelieferten Daten, prüft das Onboarding, den Neustart und die Diagnose bei einer ungültigen Vorlage. `FirstStartDeviceTest` läuft zusätzlich auf der Android-Laufzeit mit einer eigenen, leeren Datenbank. Die separate Test-APK lässt sich mit `./gradlew assembleDebugAndroidTest` bauen.

`SpeakingDeviceTest` führt der echten Erkennung ein synthetisches englisches Beispiel und Stille zu. Die Testdatei `drink-water.pcm` wurde lokal mit Flite 2.2 (Stimme slt) und FFmpeg aus „I drink water.“ erzeugt. Sie liegt nur in der Test-APK. Der Test greift nicht auf das Mikrofon zu.


Auf einem bereits eingerichteten Testgerät prüft `PathDeviceTest` alle neun Lernfelder. `DialogueDeviceTest` prüft freie Eingabe, Hilfen und Abbruch ohne Abschluss. Der Lernpfadtest setzt eine abgeschlossene Einführung voraus. Die Tests lassen sich nach Installation der jeweiligen APKs per ADB ohne Löschen der App ausführen.

```sh
adb install -r app/build/outputs/apk/debug/app-debug.apk
adb install -r app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk
adb shell am instrument -w de.luma.test/androidx.test.runner.AndroidJUnitRunner
```
