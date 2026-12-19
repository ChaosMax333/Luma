# Freie Antworten in Luma 0.7.0

## Was eine Antwort auslöst

Im Rollenspiel **Mittagessen bestellen** sorgt eine klare Bestellung für den nächsten Gesprächsschritt. Die Grammatik wird separat betrachtet.

| Äußerung | Reaktion |
| --- | --- |
| I would have to soup. | Jo fragt nach Brot. Beim Tippen erklärt Luma „the“ anstelle von „to“. Beim Sprechen weist Luma auf eine mögliche Verwechslung hin. |
| The soup sounds good. | Bestellung der Suppe und Frage nach Brot |
| I don't want soup. | Ablehnung. Das Gericht wird ausgeschlossen. Luma fragt nach, ohne automatisch das Sandwich zu wählen. |
| I don't want soup but I'll take the sandwich. | Bestellung des Sandwichs und Nachfrage zum Belag |
| Two bowls of tomato soup without onions. | Die Bestätigung berücksichtigt die Menge, die Suppenart und den Wunsch. |
| Soup or sandwich? | Luma fragt, welches Gericht gemeint ist. |
| How much is the soup? | Jo nennt einen beispielhaften Preis im Rollenspiel. Die Bestellung bleibt offen. |
| Yesterday I had soup. | Keine Bestellung. Die bloße Erwähnung eines Gerichts reicht nicht. |

Nur ein passender Zweig erhöht den Gesprächszähler. Rückfragen und Zwischenfragen verändern den Stand nicht und kosten keinen Ersttreffer. Ein verständlicher Satz mit einem Grammatikfehler erhält den Kommunikationserfolg. Der Hinweis auf die Regel ist davon unabhängig. Die XP werden wie bisher beim abgeschlossenen Gespräch einmalig in Room gebucht.

## Daten und Architektur

Das englische Lexikon steht in [en-v1.json](../app/src/main/resources/dialogue/en-v1.json) und wird als Java-Ressource in die APK gepackt. Gson liest die Daten lokal ein. Der Sprachcode und die Versionsnummer werden geprüft. Die Kursdaten und die Room-Struktur bleiben unverändert.

1. `DialogueContext` liefert Szene, Frage, Verlauf, Schwierigkeitsgrad und Herkunft der Eingabe. `ContextAnalyzer` ordnet das Angebot der aktuellen Frage zu und sucht bei Rückbezügen nach dem letzten erkannten Gegenstand. Dadurch kann „Just the soup“ nach der Brotfrage eine Ablehnung sein.
2. `SynonymRepository` normalisiert Token, Kurzformen, Schreibvarianten und die Ausdrücke der Szene. Längere Phrasen haben Vorrang. „Check“ bezeichnet beim Mittagessen die Rechnung. Das Lexikon trennt allgemeine Ausdrücke, szenenbezogene Synonyme, irreguläre Formen, Fehler und mögliche Sprachverwechslungen.
3. `PhraseRepository` erkennt Bitten, Anrede, Höflichkeitsformen, Zustimmung, Ablehnung, Preis- und Hilfefragen. Das Vokabular der Szene fließt auch in die lokale Spracherkennung ein.
4. `EntityExtractor` wertet die verbleibende Wortgruppe als Ganzes aus. Für Bestellungen sind Gericht, Getränk, Menge, Wünsche und Ausschlüsse relevant. Die Unterscheidung zwischen „no soup“ und „soup without onions“ berücksichtigt, worauf sich die Verneinung bezieht. Vergangenheitsformen werden nicht pauschal in Bestellverben umgewandelt.
5. `IntentRecognizer` liefert eine `Interpretation` mit Absicht, Regelgewicht, möglicher Zweignummer, erkannten Angaben und optionaler Rückfrage. Unterstützt sind `ORDER_FOOD`, `ORDER_DRINK`, `ASK_PRICE`, `ACCEPT`, `DECLINE`, `GREETING`, `FAREWELL`, `ASK_QUESTION`, `REQUEST_HELP`, `REQUEST_BILL`, `ANSWER` und `UNKNOWN`. Bei gleich guten konkurrierenden Treffern bleibt die Frage offen.
6. `RuleBasedDialogueEngine` wechselt nur bei einem vorhandenen Antwortzweig mit einem Gewicht ab 0,80. Die Werte sind heuristisch. Eine sichere Preisfrage kann ein hohes Gewicht haben und die Bestellung trotzdem offenlassen. Bei einer passenden Antwort nutzt die Engine die Reaktion des Zweigs oder eine angepasste Mengenbestätigung mit Übersetzung.
7. Die vorhandene `GrammarEngine` implementiert `GrammarValidator` und prüft unabhängig von der Bedeutung den ursprünglichen Wortlaut auf unterstützte Fehler. Ein konkreter Artikelhinweis ergänzt die Verwechslung bei „to soup“. Die Compose-Ansicht verknüpft die markierte Korrektur mit der Regel und der Merkzettelfunktion.
8. `DialogueEngine`, `ModelDialogueEngine` und `LanguageModelProvider` stehen als Schnittstellen für eine spätere lokale Qwen-Auswertung bereit. Die aktuelle Version enthält keinen Qwen-Modellaufruf. Die Auswertung erfordert keine Internetberechtigung.

## Spracherkennung

Luma verwendet das mitgelieferte Vosk-Modell. Für Dialoge fordert Luma bis zu drei Erkennungen an. Doppelte und leere Vorschläge entfallen. Bei unbekannten Wörtern im ersten Vorschlag fordert Luma zur Wiederholung auf. Die erste Hypothese bleibt ausgewählt. Alternativen lassen sich bewusst antippen. So kann eine nachrangige Version ohne „not“ eine Ablehnung nicht selbständig in eine Bestellung verwandeln. Über **Erkannten Text bearbeiten** lässt sich die Eingabe vor dem Senden ändern.

Unverändert übernommene Sprachhypothesen werden im Gespräch ohne Belastung des Grammatikverlaufs behandelt. Bei erkannten Verwechslungen bietet Luma eine Hilfestellung an. Nach einer Änderung des Wortlauts gilt der korrigierte Text als manuelle Eingabe. Weder Aufnahmen noch der Gesprächsverlauf werden dauerhaft gespeichert.

## Erweiterung und Grenzen

- Für eine weitere Sprache wird eine eigene versionierte Datei mit passenden Szenen, Regeln, Hinweisen und einem geeigneten Offline-Sprachmodell benötigt. Die vorhandenen Satzmuster und deutschen Erklärungen sind auf den Englischkurs zugeschnitten.
- `menus` ordnet einer Szenenkennung und einer Position in `Dialogue.turns` die Angebote in Zweigreihenfolge zu. Bei einer Änderung der Reihenfolge müssen die Positionen geprüft werden. Der freie Bestellparser greift gezielt in Café, Mittagessen und Obststand. Auch die Wegfrage hat einen eigenen Satz von Zielen. Die übrigen Schritte nutzen szenenbezogene Varianten, Normalisierung und den Abgleich mit den vorgesehenen Antwortabsichten.
- Das System kann keine beliebigen neuen Gerichte, Gesprächsziele oder Figuren erfinden. Mehrfachbestellungen, Ironie, verschachtelte Verneinungen, längere Erzählungen und unbekannte Dialekte können zu Rückfragen oder Fehlinterpretationen führen. Die Beträge in den Preisantworten sind fiktive Übungswerte in Pfund.
- Einfache Tippfehler werden über Varianten und begrenzte Wortabstände behandelt. Kurze Wörter wie „soup“ verwenden gezielte Korrekturen, damit „soap“ nicht als Suppe durchgeht. Die Stufe Leicht erlaubt bis zu zwei bearbeitete Wörter, die anderen Stufen eines. Die Grammatikprüfung deckt ausgewählte Muster ab.
- Die Beispiele im [Testkorpus](../app/src/test/resources/intent-cases.txt) stehen separat von der Erkennungsdatenbank. Die Spalten enthalten Szene, erwarteten Zweig oder „-“ für eine offene Frage, Fallgruppe und Wortlaut. Die Prüfung deckt 332 unterschiedliche Texte in Café und Restaurant ab. Zusätzlich prüfen Tests die vorhandenen Antworten aller 18 Szenen, andere freie Varianten, Rückbezüge, den Schutz von Verneinungen und die Trennung von Kommunikation und Grammatik. Die Testabdeckung ist keine Messung der Trefferquote im freien Gespräch.


## Prüfung auf dem Gerät

Die Tests für den Dialog laufen mit einem separaten Room-Profil im Arbeitsspeicher. Die über ADB aktualisierte Luma-Installation behält ihre Daten. Die Dateien unter `app/src/androidTest/assets` werden ausschließlich mit der Test-APK ausgeliefert. Für `lunch.pcm` und `decline.pcm` wurden mit Flite 2.2, Stimme slt, „I would like the soup“ und „I don't want soup“ synthetisiert und als 16-kHz-Mono-PCM gespeichert. Der Test übergibt die Samples dem echten Vosk-Decoder und prüft die Bedeutung des ersten Transkripts. Raumgeräusche und individuelle Aussprache sind damit nicht abgedeckt.

Für die lokale Prüfung genügt ein einzelner Gradle-Lauf.

```sh
./gradlew --max-workers=2 testDebugUnitTest assembleDebug assembleDebugAndroidTest
```

Auf einem dafür vorgesehenen verbundenen Gerät mit bereits eingerichteter Luma-Installation können die beiden Testklassen nach dem Update ausgeführt werden.

```sh
adb install -r app/build/outputs/apk/debug/app-debug.apk
adb install -r app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk
adb shell am instrument -w -e class de.luma.DialogueDeviceTest,de.luma.SpeakingDeviceTest de.luma.test/androidx.test.runner.AndroidJUnitRunner
```
