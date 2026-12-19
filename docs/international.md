# Luma International · 0.15.0

## Sprachpakete und Auslieferung

Die App liefert beide Kurse mit. Nach der Installation funktioniert der Wechsel im Lernpfad über den Sprachnamen und im Profil über die Sprachwahl. Das Verzeichnis [index-v1.json](../app/src/main/resources/courses/index-v1.json) registriert die Sprachpaare mit Zielnamen, Sprachregion, Revision und festem Speicherplatz. Die deutsche Oberfläche bleibt unverändert. Die Dateien unter `app/src/main/resources/courses/` werden ohne Netzverbindung aus den Java-Ressourcen gelesen.

[de-fr-v2.json](../app/src/main/resources/courses/de-fr-v2.json) ist eine eigenständige UTF-8-Datei mit den sechs Kompetenzbereichen, 30 Zielen auf fünf Stufen, Aufgabenschlüsseln, Prüfungsvorgaben und einem zusätzlichen Abschnitt `supplement`. Die Aufgaben und Texte wurden für Luma geschrieben. Die endgültige Lizenz für eine öffentliche Weitergabe steht aus. Das Paket enthält weder Audioaufnahmen noch Modelle.

Für ein weiteres Sprachpaar mit deutscher Ausgangssprache werden ein Eintrag mit freiem positivem Slot und eine Datei `de-xx-vN.json` benötigt. Die Kennungen der Lernfelder und Regeln beginnen mit `xx-`. Wortpaare und Satzrahmen stehen in `practice`, Regeln und Dialoge im Zusatzabschnitt. Die Sprachmodule für freie Eingaben benötigen eigene Regeln und Tests. Unbekannte Zielsprachen erhalten keine englische Grammatikbewertung. Die bereits veröffentlichten englischen Dialoge und Grammatikthemen bleiben über einen Adapter zugänglich.

Der Import prüft Schema, Sprachpaar, Revision, Querverweise, Lernziele, Auswahlmöglichkeiten, Beispielmarkierungen und Formen. Room ersetzt beim Kursimport nur Feld- und Wörterbuchdaten des gewählten Kurses in einer Transaktion. Die App hat keinen Download-Client. Vor einer Verteilung über Luma Distribution fehlen signierte Manifeste, Versions- und Größenkontrollen für externe Dateien, ein atomarer Paketwechsel mit Rückfallversion und Inhaltsmigrationen. Slots und fachliche IDs dürfen niemals für andere Inhalte wiederverwendet werden. Auch Bezeichnungen der Kapitel und Übungsausdrücke sind in Version 1 Teil persistierter Schlüssel.

## Speicher und Wechsel

Room bleibt bei Schema 5. Die bisherigen englischen Schlüssel und Migrationen bleiben gültig. Der neue Kurs verwendet die folgenden getrennten Bereiche.

| Bereich | Englisch | Französisch |
| --- | --- | --- |
| Auswahl in UserSettings | de-en | de-fr |
| SavedRound für Trainer und Focus | 1 | 2 |
| GrammarSlot für laufende und letzte Runde | 1 und 2 | 3 und 4 |
| Grammatik, Notizen und Kompetenzschlüssel | bisherige IDs | fr-… |
| Kursübersicht, Aufgaben, Wörterbuch, aktive und letzte Runde, Prüfungsberichte | bisheriger Namensraum | de-fr/… |
| Trainer und Dialoge | de-en-… und dialogue-de-en-… | de-fr-… und dialogue-de-fr-… |
| Tages- und Wochenquests | day/… und week/… | de-fr/day/… und de-fr/week/… |

Der Wechsel baut die aktive Ansicht mit dem passenden Trainer, Grammatikstand und den Zielen der Sprache neu auf. Trainer, Kurs und Grammatik speichern jeweils eine laufende Runde je Sprache. Freie Dialoge bleiben für die Dauer des Gesprächs im Arbeitsspeicher. Abgeschlossene Gespräche liefern eine Ergebniszeile. Sprachaufnahmen und vollständige Gesprächsprotokolle werden nicht in die Prüfungsberichte übernommen.

Lern-XP, Quest- und Combo-Boni, Rang, gewähltes Design, Lerntage, Streak, übergreifende Erfolge und Einstellungen gehören zum gemeinsamen Profil. Die vorhandene Version hat kein Coins-Konto. Die neue Version führt keine zweite Währung ein. Die Sprachbilanz und fällige Wörter richten sich nach dem gewählten Kurs. Die Tages- und Wochenquests werden separat geführt. Die bisherige Aktivität bestimmt weiter den allgemeinen Umfang mit.

## Französischer Einstieg

Neun Kapitel mit je drei Feldern behandeln Begrüßung, Name und Wohnort, Familie, Uhrzeiten, Tagesablauf, Absagen, Einkaufen, Bestellen, Café, Orientierung, Hotel und Bahn. Jedes Feld enthält Lesen, Hören, Grammatik, Wortwahl, Schreiben und Sprechen sowie eine eigenständige interne Prüfungsaufgabe. Das ergibt 162 Lernaufgaben und 27 Prüfungsaufgaben. Mikrolektionen wählen drei Karten aus. Der Trainer kombiniert 108 zweisprachige Ausdrücke mit passenden Satzrahmen und variiert Aufgabentyp und Reihenfolge.

Das bisherige Kurswörterbuch umfasst 108 Einträge. Feld und Kapitel liefern Thema und GER-Zuordnung. Bei Nomen stehen Genus, bestimmter Artikel und Plural im Eintrag, bei Verben die sechs Präsensformen. Weitere Formen, Synonyme und Gegenbegriffe werden dort angegeben, wo sie für die Aufgabe nützlich sind. Die Suche vergleicht Wortanfänge in beiden Sprachen und berücksichtigt Akzente.

Die 18 Grammatikthemen haben jeweils drei zweisprachige Beispiele mit typischen Fehlern. Die Prüfungen kombinieren diese mit Lücken, Korrekturen, Wortfolgen und freien Antworten. Der Ausblick aufs Futur proche enthält Zeitumformungen. Die Auswertung normalisiert Unicode und Apostrophe. Akzente bleiben bei Schreibaufgaben relevant. In freien Texten prüft Luma begrenzte Wortgruppen und bekannte Formen. Fehlende Hinweise sind keine Bestätigung der grammatikalischen Richtigkeit. Unbekannte freie Varianten können unbewertet bleiben.

Die 54 Gespräche haben einen ersten Verzweigungspunkt. Die 40 neuen Szenen enden nach der Antwort auf die passende Folgefrage. Zur aktuellen Frage passen jeweils bestimmte Absichten, Formulierungen und Synonyme. Die Regeln berücksichtigen höfliche Einleitungen und Kurzantworten. Unklare Bestellungen, Alternativen und unbekannte Verneinungen führen zur Rückfrage. Nicht abgedeckt sind beliebige Nebensätze, mehrere Bestellungen in einem Satz, freie Themenwechsel oder verlässliche semantische Analyse. Die Texteingabe kann unabhängig vom Gesprächserfolg einen Grammatikhinweis erhalten.

## Adaptives Französischtraining

Bis 0.13.1 war die adaptive Themenreihe fest mit dem englischen Katalog verknüpft. Für Französisch gab es bereits die zwölf Lernfelder, zwölf Merkzettel und sieben Gespräche. Die vorhandenen Felder, Trainer und Speicherplätze bleiben erhalten. Die gemeinsame Themenauswahl lädt jetzt abhängig vom Sprachpaar den englischen oder französischen Index. Der französische Cache hält höchstens zwei dekodierte Wortlisten.

Im Kurspfad führen 27 verknüpfte Themen zu je vier Lektionen. Die übrigen drei Themen behandeln Verben, Eigenschaften und Präpositionen. Die Unterteilung und den Lernfortschritt beschreibt der [Lehrplan](../CURRICULUM.md).

Die 30 Themen umfassen jeweils 40 Ausdrücke mit zwei zweisprachigen Beispielen. Das ergibt 1.200 unterschiedliche Einträge. Artikel, Pluralformen, Konjugationen und die vorherigen Trainer- oder Wörterbuchlisten zählen nicht zusätzlich. Einige Ausdrücke erscheinen auch im bisherigen Kurs. 440 Nomen und 20 Berufsbezeichnungen haben Artikel, Genus und Plural. 40 Einzelverben haben sechs Präsensformen. Die 49 Einträge mit Synonymen enthalten eigene Satzvarianten. Der [Katalog zur Durchsicht](../dist/Luma-0.15.0-French-Review.tsv) weist den Stand der fachlichen Prüfung aus.

A1.1 bis A1.4 sind interne Übungsstufen. Die Auswahl berücksichtigt die letzten zwölf Ergebnisse im Thema, verwendete Hilfen, wiederholte Fehler, gefestigte Wörter und die zugeordnete Grammatik. Pro Kompetenz beeinflussen jüngste Schwierigkeiten die Aufgabenwahl. Die Einstellung für Französisch liegt in `de-fr/a1/adaptive`. Für Englisch bleibt `a1/adaptive` gültig. Französisch nutzt die Wortkennungen `de-fr-a1-fr-…` sowie `fr-a1-…` für die Kompetenzen. Der Schemawechsel entfällt. Die Migrationen von Version 1 bis 5 bleiben erhalten.

Quick Learn umfasst 5–8 Aufgaben mit 3–5 Ausdrücken, Standard 15–20 mit 8–12 und Intensiv 25–35 mit 15–20. Die Voreinstellung liegt bei 18 Aufgaben. Focus kann die Runden weiter kürzen. Deep Focus erzeugt Blöcke von fünf Aufgaben und berücksichtigt bereits verwendete Inhalte. Der endliche Katalog begrenzt die Zahl unterschiedlicher Aufgaben. Die gesonderte Nachsprechrunde verwendet die Quick-Learn-Länge. Sie lässt sich ohne Aufnahme auf schriftliche Antworten umstellen.

### Bewertung und Grenzen

Die App wählt deutsch-französische Satzpaare pro Eintrag. Für eine Lücke entfernt sie genau den im Satz enthaltenen Ausdruck. Bei unpassender Kombination, fehlerhaftem Lösungsschlüssel oder unbekannter Satzvariante weicht der Generator auf eine feste Wortaufgabe aus. Die Prüfungen laufen auch bei der Wiederaufnahme. Die Regeln erkennen ausgewählte Fehler etwa bei Artikeln, Plural, Elision, Stellung und Verbformen. Mehrdeutige Wörter wie „livre“ brauchen Kontext. Luma korrigiert den Artikel hier nicht pauschal.

Bei einer höflichen Bestellung akzeptiert Luma etwa „Un café, s’il vous plaît.“ oder „Puis-je avoir un café, s’il vous plaît ?“. Die Texteingabe unterscheidet richtig, verstanden mit Korrektur, falsch und unbewertet. Akzente bleiben relevant, besonders bei Bedeutungsunterschieden wie ou und où. Nicht erkannte freie Formulierungen können unbewertet bleiben. Automatische Prüfungen erkennen nur die hinterlegten Muster. Eine unabhängige sprachdidaktische Prüfung steht aus.

## Academy, Quest und Focus

Der zusätzliche A1.4-Alltagstest wählt zwölf unterschiedliche Themen aus den 30 Kurztexten. Dabei haben bisher schwierige Lese- und Hörthemen Vorrang. Mit lokaler Stimme wechseln sich Lesen und Hören ab. Ohne Sprachausgabe sind alle zwölf Fragen lesbar. Die Ergebnisse führen zum jeweiligen A1-Thema zurück.


Der Einstiegstest hat sechs Aufgaben ohne Hörpflicht und vergibt keine XP. Die interne Abschlussübung verwendet zwölf Aufgaben mit Höranteil. Dazu kommen Bereichstests, Diktate und persönliche Selbstkontrollen für Sprechen und Schreiben. Unter Tests werden die jüngsten zwölf neuen Prüfungsberichte pro Sprache angezeigt. Die vorherige Version hatte keinen solchen Verlauf. Der frühere letzte Durchlauf und die alten XP-Einträge bleiben erhalten. Bei der langfristigen Planung der Kompetenzen orientiert sich Luma an [France Éducation international zu DELF und DALF](https://www.france-education-international.fr/article/epreuves-entrainement-delf). Für A2 bis C1 liegen französische Lernziele vor. Weder Prüfungsreife noch vollständige GER-Abdeckung sind fachlich bestätigt.

Unter Kurs → Profil zeigt der Skilltree pro Kompetenz, welche Felder eines Kapitels zuletzt gelungen sind. Die Verknüpfung führt zum nächsten offenen Ziel. Im Kurspfad gibt es pro Dreierkapitel sechs Lese- und Grammatikfragen. Vier richtige Antworten bei vollständig bearbeiteter Challenge ergeben bei aktivierten Erfolgen einen Passport-Stempel. Unter Luma Quest → Rekorde stehen diese Stempel und drei Erfolge je Sprache. Der Fokusmodus, Wiederholungsplan, Antworttöne und die gespeicherten Runden laufen über die vorhandenen Mechanismen. Prüfungen behalten ihre verzögerte Auswertung, Selbstchecks und unklare Antworten erhalten keinen Richtig- oder Falschton.

## Sprache auf dem Gerät

Für Französisch wählt Luma eine lokal installierte Stimme mit Sprache fr und Region FR ohne Netzwerkanforderung. Die Hörbeispiele umfassen unter anderem Liaison, Nasalvokale und stumme Endungen. Ohne passende Stimme stehen Textaufgaben und der Einstiegstest weiter zur Verfügung. Höranteile können offenbleiben. Die interne Abschlussübung benötigt die Sprachdaten.

Das vorhandene englische Vosk-Modell bleibt unverändert. Französisch nutzt ab Android 12 ausschließlich den [lokalen Erkennungsdienst](https://developer.android.com/reference/android/speech/SpeechRecognizer#createOnDeviceSpeechRecognizer(android.content.Context)). Ab Android 13 verlangt Luma vor der Aufnahme eine Bestätigung über [die lokal installierten Sprachen](https://developer.android.com/reference/android/speech/RecognitionSupport#getInstalledOnDeviceLanguages()). Auf Android 12 entscheidet der lokale Dienst beim Versuch. Bei fehlender Unterstützung, einem Fehler oder abgelehnter Berechtigung ist Texteingabe möglich. Die App lädt kein Modell nach. Die Transkription prüft keine Phonetik. Die Erkennung kann einzelne Wörter falsch wiedergeben.

