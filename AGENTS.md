# Luma · Freigabe von Lerninhalten

Vor der Freigabe neuer oder geänderter Lerninhalte ist `./tools/validate-grammar` im Projektstamm auszuführen. Dafür JDK 17 und das Android-SDK verwenden. Gradle auf maximal zwei Worker begrenzen. Die erstmalige Einrichtung lädt die Open-Source-Bibliotheken aus Maven Central. Für den eigentlichen Prüflauf ist kein öffentlicher Dienst erforderlich.

- Die aktuelle Ausgabe `app/build/reports/grammar/studio-review.tsv` anhand von Sprache, Bereich, Quellkennung und Kontext prüfen. Bei einem abgebrochenen Lauf gilt ein früherer Bericht nicht als Nachweis.
- Neue Hinweise fachlich beurteilen. Bestätigte Fehler an der Quelle korrigieren, akzeptierte Varianten und Fehlalarme im Prüfbericht begründen. Anschließend den Prüfauftrag und die betroffenen Tests erneut ausführen. Vorschläge niemals pauschal übernehmen.
- Absichtlich falsche Sätze ausschließlich im Korrekturteil markieren. Die richtige Lösung ebenfalls exportieren und prüfen. Bei neuen Übungsformaten den Export in GrammarCorpusTest ergänzen.
- Keine Nutzerdaten, Dialogeingaben, Notizen oder Backups in den Prüfkorpus übernehmen. Keine öffentlichen Prüf-APIs verwenden.
- Ergebnis, offene Befunde und Prüfgrenzen in der Freigabedokumentation festhalten. Ein erfolgreicher Programmlauf allein stellt keine sprachliche Freigabe dar.

## Grammar Core

- Änderungen am Android-Port im separaten Git-Verzeichnis `luma-grammar-core` dokumentieren. Quellstand, Prüfsummen, Android-Unterschiede und Lizenztexte nachvollziehbar halten.
- Vor der Freigabe eines Sprachmoduls die Hauptregeln gegen die XSD prüfen, Tests mit einem echten Android-Gerät ausführen und die Ergebnisse mit dem unveränderten LanguageTool derselben Version vergleichen. Geräte- und JVM-Ergebnisse getrennt ausweisen. Fehlalarme und nicht erkannte Fehler belegen.
- Keine externen XML-Quellen oder ausführbaren Downloads im Sprachpaket. Daten nur mit vertrauenswürdigem, in der App verankertem Digest übernehmen. Nur synthetische Eingaben für Gerätelogs verwenden.
- Personenbezogene Lern- und Backupdaten aus dem Testprojekt heraushalten. Die getrennte Lab-Variante ist für lokale Tests vorgesehen. Vor einer Übernahme in die reguläre App Rechte, Mindest-API, Laufzeitabhängigkeiten und Speicherbedarf klären.
