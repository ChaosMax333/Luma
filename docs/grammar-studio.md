# Grammar Studio · Technik und Grenzen

## Entscheidung nach dem isolierten Test

Luma 0.17.0 benutzt zwei getrennte Prüfwege. Die mitgelieferten Regeln funktionieren auf dem Telefon ohne Verbindung. Für die zusätzliche Open-Source-Prüfung wählt die lernende Person eine eigene LanguageTool-Instanz. Luma enthält weder die Java-Bibliotheken von LanguageTool noch eine öffentliche API-Adresse. Die Installation eines Servers ist freiwillig.

Der Prototyp unter `tools/language-tool` läuft unabhängig vom Android-Build. Er verwendet `org.languagetool:language-en:6.6` und `language-fr:6.6` auf dem vorhandenen JDK 17. Die [Java-API-Dokumentation](https://dev.languagetool.org/java-api) beschreibt die Java-Version, sprachabhängige Module und das Threading. Wir verwenden en-US und fr. Die Tests laden keine zusätzlichen n-Gramme und keine KI-Dienste.

| Messung am 15. Dezember 2026 | Ergebnis |
| --- | --- |
| Abhängigkeiten | 92 JARs mit zusammen 68.503.993 Bytes. Darunter LT-Core, Wörterbücher, Morfologik, OpenNLP, Lucene, gRPC, JNA, JAXB und Activation. |
| Desktop-Probe, Englisch | 16.113 ms für Initialisierung und erste Prüfung. 34,81 ms im Mittel für 20 warme Aufrufe. Belegter JVM-Heap danach 192 MiB. |
| Desktop-Probe, Französisch | 18.151 ms bis zur ersten Prüfung. 103,64 ms im Mittel für 20 warme Aufrufe. Belegter JVM-Heap des gleichen Prozesses danach 328 MiB. |
| D8 mit API 29 und android.jar 35 | Unverändert wegen doppelter javax.activation-Klassen abgebrochen. Weitere Überschneidungen bei JAXB. Nach experimentellem Ausschluss von vier JARs rund 34 MiB DEX. Testarchiv einschließlich Ressourcen 42.788.637 Bytes. |
| Android Runtime, Nothing Phone 3a | Die isolierte Probe mit `dalvikvm64 -Xmx256m` scheiterte beim ersten Sprachzugriff. `SchemaFactory.newInstance` für W3C XML Schema warf eine IllegalArgumentException. Aufruf über Srx2SaxParser, SRXSentenceTokenizer, Language und Languages. Das temporäre Testarchiv wurde entfernt. |

Die Werte sind Stichproben mit zwei kurzen Sätzen. Der belegte Heap ist weder der Spitzenverbrauch noch eine Android-Messung. Das Archiv ist keine Prognose der APK-Größe. Ein Android-Port mit zusätzlichen XML-Implementierungen und angepassten Abhängigkeiten wäre ein eigenes Projekt. Für diese Kombination ist der lokale Vollbetrieb nicht nachgewiesen. Es gibt keine belastbare Akkumessung, da der Prototyp vor der Textprüfung abbrach. Auf dem Telefon startet kein Grammar-Studio-Dienst. Prüfungen erfolgen nur auf Anforderung. Der optionale PC-Prozess benötigt während seines Betriebs Arbeitsspeicher und CPU.

Zum Nachstellen im Projektstamm nach Einrichtung von JDK und SDK dienen folgende Befehle.

```bash
./gradlew -p tools/language-tool --max-workers=2 classes libraries
java -XX:ActiveProcessorCount=2 -Xmx768m -cp 'tools/language-tool/build/classes/java/main:tools/language-tool/build/lib/*' Probe
```

Der zweite D8-Versuch nahm die Probe und alle JARs außer javax.activation-api-1.2.0, jaxb-core-2.3.0.1, txw2-4.0.5 und istack-commons-runtime-4.1.2 als Eingabe. Ausgabeordner war `tools/language-tool/build/dex`. `python3 tools/language-tool/art-probe.py` kombiniert DEX und Ressourcen für die isolierte Diagnose. Diese Ausschlüsse sind kein Vorschlag zur Auslieferung.

## Eigener Dienst

Die App sendet auf Bestätigung einen formularcodierten POST an `/v2/check` mit `language` und `text`. Standardmäßig gibt es keinen Empfänger. Eingetragen wird der HTTPS-Ursprung ohne Pfad, Passwort, Abfrage oder Fragment. Ein eigener Server mit gültigem TLS-Zertifikat kann nach der [offiziellen Serveranleitung](https://dev.languagetool.org/http-server.html) eingerichtet werden. Öffentliche LanguageTool-Domains sind gesperrt. Weiterleitungen sind aus. Ein fremder Betreiber kann trotzdem protokollieren. Nur eine kontrollierte Instanz ohne Text- oder Request-Body-Logging verwenden, einschließlich Reverse Proxy. Der Client kann dies nicht erzwingen. Die App sendet weder Benutzerkennung, Lernhistorie noch Audiodaten. Die Android-Berechtigung INTERNET wird für diese optionale Prüfung benötigt.

Für einen Test ohne Internet auf dem eigenen PC kann nach Installation der Bibliotheken unser kleiner Java-Adapter verwendet werden. Er lauscht ausschließlich auf 127.0.0.1, akzeptiert nur den Prüfpfad per POST und protokolliert keine Texte. Er nutzt eine einzelne Ausführungsspur und initialisiert auf dem PC beim manuellen Start beide Prüfer. Das ist ein Entwicklungswerkzeug für eine Person.

1. Im Projektstamm `./tools/serve-grammar` starten und die Bereitschaftsmeldung abwarten.
2. In einem zweiten Terminal bei genau einem autorisierten Telefon `adb reverse tcp:18081 tcp:18081` ausführen.
3. In Luma **Mit LanguageTool prüfen → Lokale USB-Verbindung → Text einmal senden** wählen. Nur bei aktivem eigenen Tunnel verwenden. Die HTTP-Ausnahme gilt ausschließlich für die Loopback-Adresse. Der Port ist nicht authentifiziert.
4. Zum Beenden `adb reverse --remove tcp:18081` ausführen und den gestarteten Server mit Strg+C stoppen.

Der letzte Empfänger und der Studio-Entwurf bleiben nur im ViewModel. Das Textfeld einer Lernaufgabe folgt weiterhin den Speicherregeln des zugehörigen Rundentyps. Keine Übernahme ins Studio-Training ohne Anforderung. Ein Verbindungsfehler führt zu lokalen Hinweisen. Eine abgebrochene Anfrage kann das Ziel bereits erreicht haben. Der Client begrenzt Verbindungsaufbau und einzelne Lesevorgänge auf 5 bzw. 15 Sekunden und Antworten auf 1 MiB.

## Prüfung und Bewertung

- `GrammarCheckProvider` liefert für einen Text eine `GrammarCheckResult` mit UTF-16-Positionen, `GrammarIssue` und einzelnen `GrammarCorrection`. Der `OfflineGrammarProvider` ruft die vorhandene deutsche Erklärungslogik zu englischen und französischen Regeln auf. Der `LanguageToolProvider` implementiert `RemoteGrammarProvider`. Eine Änderung am Text macht sämtliche alten Positionen ungültig.
- Bis 4.000 Zeichen je Text. Lokal höchstens ein primärer Engine-Hinweis pro Satz, zusätzliche ausgewählte Schreibweisen und Zeichenfolgen. Die lokale Satzprüfung endet bei 400 Zeichen pro Satz. Abkürzungen und freie Kontexte können die Segmentierung stören. Maximal 60 Hinweise je Anbieter. Bei unbekannten Serverregeln sind die deutschen Hinweise allgemein. Ein leerer Bericht bestätigt weder korrekten Inhalt noch fehlerfreie Grammatik.
- Die zusätzliche Prüfung kann einen bearbeiteten Entwurf liefern. Erst nach Einreichen prüfen EnglishAnswers, FrenchAnswers, Synonymvarianten und die Dialog-Engine das konkrete Lernziel. Strenge Formübungen behalten ihre Zielstruktur. Eine unklare freie Antwort kann ohne Wertung bleiben. Academy-Schreibaufgaben verwenden weiterhin die eigene Kriterienprüfung. Bei Grammatikprüfungen gibt es die zusätzliche Prüfung in der Auswertung. Ein Server-Vorschlag erzeugt keine XP und löst keine Quest aus.
- Bei zuordenbaren Fehlern speichert **Fehler bestätigen und Regel merken** eine Regel-ID, einen Fehlversuch und gegebenenfalls einen leeren Merkzettel. Vorhandene Notizen bleiben erhalten. Die Statistik verbindet diese Daten mit dem bisherigen Regeltraining. Das Studio zählt bestätigte Fehler, keine Diagnosen über die Person. Die Übung unter einer Regel verändert den Wiederholungsstand ohne zusätzliche Quest-Buchung. Die bisherigen Luma-Safe-Tabellen reichen dafür aus.

## Inhaltsprüfung

`./tools/validate-grammar` erzeugt aus den Kursen und Generatoren einen separaten Prüfkorpus. Der Export enthält Vorlagen nach Einsetzen der Wörter, A1-Schreibaufgaben und Varianten, Übungs- und Prüfungstexte, Musterlösungen, Grammatikbeispiele und Dialoge. Bei Verständnisaufgaben mit deutschen Antwortmöglichkeiten wird der fremdsprachige Ausgangstext geprüft. Zufallsübungen verwenden feste Seeds. Es gibt keine Vollabdeckung aller theoretischen Kombinationen. Bewusst falsche Beispiele sind separat gekennzeichnet. Die korrekten Fassungen bleiben im Prüfkorpus.

Der Java-Validator prüft jeden unterschiedlichen Zieltext einmal je Sprache und ordnet die Hinweise den betroffenen Quellen zu. Bei isolierten Vokabeln wird der Hinweis auf Großschreibung am Satzanfang unterdrückt. Die TSV-Datei ist eine Arbeitsliste. Ein erfolgreicher Task bedeutet nur, dass die Prüfung vollständig durchgelaufen ist. Verbindliche manuelle Bewertung siehe [AGENTS.md](../AGENTS.md).

## Lizenz

Die [Open-Source-Quellen](https://github.com/languagetool-org/languagetool) enthalten die [GNU LGPL 2.1](https://github.com/languagetool-org/languagetool/blob/master/COPYING.txt). Die Android-APK verwendet das HTTP-Protokoll. Die Entwicklungswerkzeuge beziehen LanguageTool separat über Gradle. Die JARs und Testarchive werden nicht mit der App weitergegeben. Vor einer Weitergabe von Server-Binaries oder modifizierten Bibliotheken sind die konkreten Lizenztexte, Urheberhinweise, Quellcode- und Austauschmöglichkeiten sowie die separaten Bedingungen der Sprachdaten und transitiven Abhängigkeiten zu prüfen. Siehe auch [LGPL 2.1 im Wortlaut](https://www.gnu.org/licenses/old-licenses/lgpl-2.1.html).

## Prüfbericht zum Kursbestand

`./tools/validate-grammar` lief mit LanguageTool 6.6 über 15.002 Korpuszeilen. Darunter waren 1.479 bewusst falsche Grammatikbeispiele. Nach deren Ausschluss und Zusammenfassung mehrfach verwendeter Texte blieben 6.092 englische und 4.980 französische Prüfeingaben. In der [TSV-Arbeitsliste](../dist/Luma-0.17.0-LanguageTool.tsv) stehen 90 englische und 81 französische Fundstellen. Die Liste enthält Mehrfachverwendungen. Eine Fundstelle ist kein nachgewiesener Fehler.

| Fundstellen | Sichtung und Entscheidung |
| --- | --- |
| 36 | MORFOLOGIK_RULE_EN_US markiert britische Schreibweisen wie neighbour, colour, pyjamas und centre. Diese Varianten bleiben gültig. Das Studio kennzeichnet die erfassten britischen Varianten als optional. |
| 24 | AGREEMENT_POSTPONED_ADJ liest écrit vor einem französischen Zitat als Adjektiv. In den vorliegenden Sätzen ist es das Verb zu La cliente bzw. Ma sœur. Der konkrete Fehlalarm vor « wird im Studio unterdrückt. |
| 44 | POINT und POINTS_2 betreffen Satzendzeichen, unter anderem bei Wortgruppen und Vorlagen ohne abschließenden Punkt. Beim Redigieren im jeweiligen Anzeigezusammenhang prüfen. |
| 23 | Kommas nach Einleitungen, bei No thanks, vor mais und zwischen englischen Hauptsätzen. Redaktionell im Kontext prüfen, insbesondere die Trennung von Antwort und Dank. |
| 20 | Café mit oder ohne Akzent und Vergleiche mit than me. Varianten und Register bei der Anzeige berücksichtigen. Keine automatische Änderung der Lernziele. |
| 9 | Fragen mit nachgestelltem où, Empfehlungen zu voir un film und flan im Restaurant. Gesprochene Frageformen und das Dessert flan sind im vorliegenden Kontext sinnvoll. |
| 15 | Regionale Wortwahl und Stil bei home town, at the weekend, have a shower, any more, really tired und inside of. Bei Do you have any more? bezeichnet more eine Menge. Ein Ersetzen durch anymore würde die Bedeutung ändern. |

Es wurden keine Lerninhalte automatisch geändert. Die Sichtung ersetzt keine redaktionelle Freigabe. Unter anderem bleiben Varianten, Kommas und die Satzendzeichen im jeweiligen Übungsformat zu überprüfen.

Der lokale Server lieferte für „She go to school.“ und „Elle sont ici.“ Änderungsvorschläge. Bei „I go home yesterday.“ und „Une pomme vert.“ meldete er im Einzeltest nichts. Diese Formen erfassen die mitgelieferten Luma-Regeln.

## Abnahme auf dem Nothing Phone 3a am 15. Dezember 2026

| Prüfung | Ergebnis |
| --- | --- |
| Build und Tests | Gradle mit höchstens zwei Workern. Debug- und Test-APK erstellt. 147 lokale Tests bestanden, 0 übersprungen. Lint meldete 0 Fehler und 2 bestehende Warnungen. |
| [Debug-APK](../dist/Luma-0.17.0-debug.apk) | 0.17.0, Versionscode 20. 110.931.041 Bytes, ein Zuwachs von 164.399 Bytes gegenüber 0.16.0. SHA-256 `13c17f3c50ebd8f8d003e9b845ccfc957a626f89dfb0d5f8be24440bca5d094d`. |
| Performance am PC | Fünf Offline-Prüfungen mit je 4.000 Zeichen benötigten auf der JVM im ersten Lauf zusammen 230 ms, im zweiten 189 ms. Sieben einzelne Testanfragen an den lokalen Server dauerten jeweils 38 bis 468 ms. Das sind keine Smartphone-Latenzen. |
| Gerät | Nothing Phone 3a, Android API 37. Update per `adb install -r` über 0.16.0. 24 Gerätetests in rund 128 Sekunden bestanden. Ein Kaltstart mit `am start -W` ergab 592 ms bis zur Anzeige der Aktivität. Im beobachteten Zeitraum kein Luma-Absturz im Crash-Log. |
| Grammar Studio | Offline-Korrektur, erneute Prüfung, Sprachwechsel und Abbruch der Sendebestätigung getestet. Englische und französische Testsätze erreichten den PC über USB. Server und Portweiterleitung wurden danach beendet. Ein externer HTTPS-Server wurde nicht getestet. |
| Lernstand und Luma Safe | Alle 18 Tabellenprüfsummen vor und nach dem Update identisch. SQLite-Integritätsprüfung erfolgreich, Schema 5 unverändert. AES-256-GCM-Sicherung und Wiederherstellung mit separaten Testdaten bestanden. |
