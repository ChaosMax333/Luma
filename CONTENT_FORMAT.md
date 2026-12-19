# Kursformat 1

Der [Sprachindex](app/src/main/resources/courses/index-v1.json) registriert die beiden eingebetteten UTF-8-Pakete [Deutsch → Englisch](app/src/main/resources/courses/de-en-v1.json) und [Deutsch → Französisch](app/src/main/resources/courses/de-fr-v2.json). Alle Texte, Beispiele, Antworten und Prüfungsvorgaben des neuen Abschnitts liegen hier. Der erste Aufruf des Kurspfads validiert das Paket und importiert es in einer Transaktion. Die App startet auch ohne Aufruf des neuen Kurses mit dem bisherigen Katalog.

## Lernfelder Französisch ab 0.15.0

Der Sprachindex zeigt auf Revision 2. `fields[].path` verbindet die vorhandene Feldkennung mit genau einer Themenkennung `topic`, einer internen Einstiegsstufe `band`, vier geordneten Lektionsnamen `steps` und zwei Szenenkennungen `scenes`. Die Schritte beziehen sich auf die gleich nummerierten Wortgruppen. Die vollständigen 40 Ausdrücke stehen in der referenzierten Datei. Die vier kurzen Wörterbuch- und Trainerbeispiele eines Feldes bleiben Teil der Einführung. Pro Feld werden alle sechs Aufgabenbereiche und ein separater Prüfungstext beziehungsweise Prüfungsschlüssel ausgeliefert.

Die Feldprüfung verwendet je eine Aufgabe zu Lesen, Grammatik und Wortschatz, bei vorhandener Sprachausgabe auch Hören. Der separate Prüfungsinhalt ersetzt die Übungsaufgabe derselben Kompetenz. Hinzu kommt pro Lektion eine Wortfrage mit vollständigem Originalbeispiel. Die beiden falschen Optionen stammen aus derselben Zehnergruppe. `Card.checked()` vergleicht fortgesetzte Fragen mit dem verknüpften Inhalt.

Beim Import von Revision 2 aktualisiert Room die französische Übersicht und die eingebetteten Feld- und Wörterbuchdaten in einer Transaktion. `de-fr/progress/field/<Feld-ID>` hält abgeschlossene Schritte und die letzte Prüfung in `CoursePart`. Im Speicherpunkt ist `fieldStep` für frühere Runden optional und standardmäßig 0. Ein expliziter Feldschritt wird beim Verbuchen einer abgeschlossenen Runde genau einmal ergänzt. Neue Datenbankspalten sind nicht erforderlich.

Der Befehl `python3 tools/french_review.py dist/Luma-0.15.0-French-Review.tsv` erzeugt eine fachlich filterbare Tabelle aus den mitgelieferten Ressourcen ohne Zugriff auf Nutzerdaten. Jede Zeile erhält zunächst den Prüfstatus „offen“. Die Spalte „Weitere Antworten“ enthält hinterlegte Alternativen. Die Spalte „Optionen“ enthält bei freien Antworten die zu verwerfenden Beispiele.

## Erweiterung Französisch A1 ab 0.14.0

Der [Themenindex](app/src/main/resources/fr-a1/index-v1.json) verknüpft jede `fr-…`-ID mit Regel, Dialog, Kurztext, Verständnisfrage und freier Antwortaufgabe. Die entsprechende Datei `fr-a1/<id ohne fr->-v1.json` enthält pro Eintrag die Lernstufe `band`, die Wortart oder Funktionsgruppe `part`, die Vokabel `entry` und zwei vollständige zweisprachige Satzpaare `examples`.

- `term` enthält den zu lernenden Ausdruck, `german` die Bedeutung. Bei Nomen bezeichnet `lemma` den Singular ohne Artikel. `gender`, `article` und `plural` ergänzen die Formen. Bei Verben ist `lemma` der Infinitiv. `conjugations` folgt der Reihenfolge je, tu, il, nous, vous, ils.
- `synonyms` gilt für den einzelnen Ausdruck. Ganze Satzvarianten stehen nach Beispiel geordnet in `sentenceAlternatives`. Die Lückenlösung muss als vollständiger Ausdruck im Satz vorkommen.
- Der lokale Index `forms-v1.tsv` enthält pro Zeile Grundform, Artikel, Plural und Genus oder Infinitiv und sechs Formen. Bei Änderungen der Formen ist er zusammen mit der Wortliste zu aktualisieren. Die Grammatikprüfung nutzt ihn unabhängig vom Themen-Cache.
- Der zusätzliche Wortschatz bleibt außerhalb der Room-Feldtabellen. Neue Regeln und Dialoge stehen in `courses/de-fr-v2.json` unter `supplement`. Revision 2 behält die bisherigen Schlüssel. Die ursprüngliche Revision dient unter `app/src/test/resources/courses/` als Ausgangspunkt für den Upgrade-Test.

## Erweiterung Englisch A1 ab 0.11.0

Der zusätzliche [A1-Index](app/src/main/resources/a1/index-v1.json) wird beim ersten Zugriff auf die englischen A1-Themen geladen. Je Themen-ID gibt es eine Datei `a1/<id>-v1.json`. Nur angeforderte Wortgruppen werden dekodiert. Die Assets bleiben in der APK. Das bisherige Kurswörterbuch und die französische Datei bleiben eigenständig.

- Der Index speichert Titel, Grammatikschlüssel, Rollenspiel, Kurztext, Verständnisfrage, Lösung, Optionen und Begründung. Zu jeder Alltagssituation gehören Aufgabenstellung, gestufte Hilfe, mögliche Antworten und zwei inhaltlich falsche Alternativen.
- Die vier Gruppen pro Thema definieren Wortart und zwei ausgerichtete Satzpaare. Der Stern markiert die Einfügestelle. Einzelne Einträge können den ersten englischen Satz sowie beide deutschen Sätze ersetzen, etwa für Kasus oder trennbare Verben. Die deutsche Grundform bleibt davon unabhängig. Die Zusatzfelder `forms`, `synonyms`, `antonyms` und `alternatives` sind optional.
- Der Schlüssel eines Wortstands besteht aus `de-en-a1-<Thema>/<englischer Ausdruck in Kleinschreibung>`. Themen oder Ausdrücke mit bestehenden Ständen nur mit Zuordnung zu den alten Schlüsseln umbenennen. Text-, Grammatik- und Dialogfragen erzeugen keine fiktiven Wortstände.
- `A1Generator` erzeugt dieselben `Exercise`- und `Session`-Objekte wie der bisherige Trainer. `TaskInfo` hält Lernziel, Stufe, Hilfen und bei Bedarf Hörtext, Regelbezug oder Dialogkontext. Die Runde speichert die erzeugten Aufgaben mit dem Hilfestatus im englischen Speicherplatz. Die Wiederaufnahme älterer Runden verwendet weiter die Katalog-IDs.
- Die letzte Auswahl und bis zu zwölf Ergebnisse pro Thema sowie pro Kompetenz im Thema liegen unter `CoursePart("a1/adaptive")`. Der Lernversuch, der nächste Wortstand, das Kompetenzprofil und der Speicherpunkt werden in der vorhandenen Room-Transaktion geschrieben. Die neue A1-Reihe ändert Schema 5 nicht.
- `Adaptation.level` wertet richtige, unterstützte und falsche Antworten aus. Drei Fehler unter den letzten vier Antworten führen in der Automatik zurück zur ersten Stufe. Die nächsten Stufen benötigen mindestens 2, 5 und 8 Wörter mit positivem Wiederholungsstand. Für die höchste Stufe sind zusätzlich drei gefestigte Wörter oder eine gefestigte Regel erforderlich. Die Schwellen sind projektinterne Heuristiken.
- `EnglishAnswers` verwendet Schreibvarianten, Kurzformen, hinterlegte Synonyme, Satzvarianten und eingeschränkte Bestellmuster. Eine bekannte Korrektur mit passender Bedeutung kann als inhaltlicher Erfolg zählen. Hilfe und sprachliche Korrektur verhindern dabei den nächsten Wortstufenaufstieg. Korrekturaufgaben können die Zielform erzwingen. Unklare freie Eingaben unterbrechen die Auswertung vor Lernereignis, Ton und XP. Diktate und Nachsprechaufgaben prüfen die vorgegebene Wortfolge.

Die Automatik gilt für die neue Themenreihe. Die bisherigen 54 Lektionen, Grammatikprüfungen, Kurstests und französischen Übungen behalten ihre eigenen Auswahlverfahren. Es gibt keine zusätzliche Abhängigkeit, KI oder Hintergrundarbeit.

## Struktur

| Schlüssel | Bedeutung |
| --- | --- |
| `schema`, `revision` | Ganzzahlen. Format 1 und positive Ausgabe des Pakets. |
| `source`, `target` | Zweibuchstabige Sprachcodes. Die Ausgangssprache ist `de`, die Zielsprache ist `en` oder `fr`. |
| `credits`, `license` | Herkunft und tatsächlicher Rechtestand. Vor einer öffentlichen Weitergabe die Rechte und Lizenz der Eigeninhalte klären. |
| `levels[]` | A1, A2, B1, B2 und C1 in dieser Reihenfolge. Jeweils `code`, `title` und sechs `goals` in der Reihenfolge Lesen, Hören, Sprechen, Schreiben, Grammatik, Wortschatz. Ohne Lernfelder erscheint die Stufe als geplant. |
| `plans` | `placement` bestimmt die Zahl schriftlicher Einstiegsfragen, `final` die Zahl der Abschlussfragen, `practice` die Länge der Kurzrunde und `points` die XP pro richtiger objektiver Antwort. |
| `fields[]` | Eindeutige, dauerhafte `id` aus Kleinbuchstaben, Zahlen und Bindestrichen, dazu `level`, `chapter`, `title`, `goal`, `tip` und `interest`. Reihenfolge im Paket ist die Reihenfolge im Lernpfad. |
| `rule`, `scene` | Schlüssel der Grammatikbibliothek und Suffix einer Dialog-ID, etwa `be` und `hello`. Die Regel muss zur Stufe passen. Regeln enthalten Anwendungen, Ausnahmen, typische Fehler und gebundene Beispielsätze. Dialoge referenzieren vorhandene Verzweigungen und das lokale Phrasenlexikon. |
| `alphabet`, `numbers` | Optionale zusätzliche Sprechfolgen in der Zielsprache. |
| `words[]` | Mindestens drei unterscheidbare Wörter je Feld, mit `term`, `translation`, `pos`, `example`. Optional `forms`, `synonyms[]`, `antonyms[]`, `variant`, `usage`, `collocation`. Das Beispiel wird auch als Diktat verwendet. |
| `tasks[]`, `assessment` | Ein Trainingsobjekt pro Kompetenz und eine zusätzliche objektive Prüfungsfrage. |

### Aufgaben

```json
{
  "skill": "GRAMMAR",
  "kind": "GAP",
  "context": "You ___ from Berlin.",
  "prompt": "Welche Form passt zu „you“?",
  "key": "are",
  "choices": [
    "are",
    "am",
    "is"
  ],
  "reason": "Zu you gehört are, auch bei einer einzelnen Person."
}
```

- `skill` und `kind` werden zusammen geprüft. `READ` nutzt `TEXT`, `LISTEN` nutzt `AUDIO`, `GRAMMAR` nutzt `GAP` mit genau einer Lücke `___`. Für `VOCAB` stehen `FORMATION`, `SYNONYM`, `ANTONYM`, `REGISTER` und `CONTEXT` zur Verfügung. `WORD` und `DICTATION` erzeugt die Engine lokal.
- Objektive Aufgaben verwenden `context`, `prompt`, `key`, `reason` und drei eindeutige `choices`. Genau eine Option entspricht dem Schlüssel. Bei Hörfragen dient der Kontext als TTS-Skript und bleibt bis zur Korrektur verdeckt. Das aktuelle Paket referenziert keine externen Audiodateien.
- `SPEAK` und `WRITE` nutzen `OPEN`. Die Felder `prompt`, `key` und `criteria` enthalten Arbeitsauftrag, Beispiel und zwei voneinander unterscheidbare Kriterien. Eigene Formulierungen sind ausdrücklich erwünscht.
- Für `interest` gelten die vorhandenen Kategorien `FOOD`, `IT`, `GAME`, `TRAVEL`, `RAIL`, `DAILY`, `WORK`, `TECH`. Der englische Dialogwortschatz liegt gesondert in [en-v1.json](app/src/main/resources/dialogue/en-v1.json). Ein Wörterbuchsynonym schaltet keine Gesprächsverzweigung frei.

## Änderungen prüfen und veröffentlichen

Neue Felder mit stabilen IDs anlegen. Eine bereits vergebene ID nie für ein anderes Lernziel wiederverwenden. Vorlagen immer als vollständige Kombination lesen. Bei Hörtexten Zahlen und Eigennamen mit mehreren Offline-Stimmen überprüfen. Für neue Inhalte Urheberschaft und Lizenzbedingungen dokumentieren. Eine qualifizierte Person sollte Übersetzung, Natürlichkeit, Niveau, Varianten, Aufgabenstellung und Eindeutigkeit aller Optionen prüfen. Die automatisierten Prüfungen in [TESTING.md](TESTING.md) ergänzen diese Durchsicht.

Der Validator prüft die Struktur und Referenzen. Er kann zwei inhaltlich gleichwertige Antwortoptionen mit verschiedener Schreibweise übersehen. Ein Paket mit einem ungültigen Feld wird zurückgewiesen. Vor dem Austausch werden alle Datensätze vorbereitet. Der Import aktualisiert nur Wörterbuch und Inhaltsabschnitte. Laufende Runden enthalten die konkreten Aufgaben, damit beim Fortsetzen die Reihenfolge erhalten bleibt.

Room-Schema 4 führt `CoursePart` für Übersicht, Felder, aktive und letzte Runde, `DictionaryRow` mit Präfixindizes auf beiden Sprachen und `Competence` für die Wiederholungsstände ein. Kompetenzen sind über Lernfeld und Bereich identifiziert, bei Einzelwörtern zusätzlich über den Ausdruck. Erst der Rundenabschluss aktualisiert das Profil. Wer IDs oder Vokabelschreibweisen ändert, muss bestehende Fortschritte zuordnen.

## Sprachmodule seit 0.10.0

Der Index nennt Kurs-ID, Anzeigename, Sprachregion, stabilen Slot und erwartete Revision. Bei Deutsch → Französisch enthält jedes Lernfeld zusätzlich `practice` mit einem deutschen und einem französischen Satzrahmen (`de`, `target`) mit je einem Platzhalter `{w}` und mindestens vier kompatiblen Paaren in `pairs`. Bei Nomen sind `gender`, `article` und `plural` Pflicht, bei Verben sechs Präsensformen in `conjugations` in der Reihenfolge je, tu, il, nous, vous, ils.

In `supplement` stehen die Namens- und Ortslisten, Regeltexte und Beispiele in `rules`, Szenen in `conversations` sowie die zugehörigen Absichten und Varianten in `phrases`. Jedes Regelbeispiel hat einen Zielsatz mit genau einer Markierung `[richtig|typischer Fehler]`, seine deutsche Übersetzung und optional den Ausgangssatz für die Umformung. Die erste Dialogfrage bestimmt den folgenden Zweig. Danach folgen gemeinsame Fragen. Jede Antwort nennt Beispiel, Reaktion, deutsche Übersetzung und Absicht. Die Auswertung berücksichtigt nur im aktuellen Schritt angebotene Absichten. Weitere Details stehen in der [technischen Dokumentation](docs/international.md).
