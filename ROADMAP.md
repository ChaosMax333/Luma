# Entwicklungsplan für Luma

## Luma Grammar Core

- [x] Getrennter Fork mit BetterType-Historie, Build-Prüfung der XML-Quellen und SHA-256-gebundenen Regelpaketen.
- [x] Portierung für Englisch und Französisch, anschließend Polnisch. Vergleich mit der JVM-Referenz und eigene Android-Gerätetests.
- [x] Separater Studio-Build mit lokalem Provider, Abbruch, Sprachwechsel und Rückfall auf Luma.
- [ ] [Weitere Prüfmodule](luma-grammar-core/LANGUAGE_SUPPORT.md) auf zusätzlichen Geräten und mit größeren, fachlich kuratierten Testsätzen prüfen.
- [ ] Startzeiten, Speichergrenzen, Abbruch während der Initialisierung und Energiebedarf unter Last verbessern und messen. Android 10 und 11 vor einer breiteren Einführung gesondert untersuchen.
- [ ] [Offene Ressourcenrechte](luma-grammar-core/THIRD_PARTY_LICENSES.md) und Lizenztexte einschließlich Modell- und Wörterbuchquellen klären. Vor Freigabe vollständige Quellen, reproduzierbaren Build und Austauschbarkeit der Bibliothek überprüfen.

## Grammar Studio · 0.17.0

- [x] Isolierte JVM- und Android-Probe, lokale Inhaltsprüfung mit dem Open-Source-LanguageTool und prüfbare TSV-Ausgabe.
- [x] Lokale Regeln, einzeln bestätigte Verbindung zum eigenen Dienst, deutschsprachige Hinweise und persönliches Regeltraining für beide Kurse.
- [ ] Weitere LanguageTool-Regeln fachlich auf deutsche Erklärungen und Regeln abbilden. Die verbliebenen Hinweise aus der Inhaltsprüfung einzeln nachprüfen.
- [x] XML-Laufzeit und Abhängigkeitsreduktion im separaten Android-Port untersuchen. Weitere Messungen sind im Abschnitt Grammar Core aufgeführt.
- [ ] Netzwerkausfälle mit weiteren selbst betriebenen HTTPS-Installationen prüfen. Keine automatische Übertragung einführen.

## Luma Safe · 0.16.0

- [x] Bewertete Aufgaben einschließlich Dialogzweig und Grammatikfortschritt transaktional sichern.
- [x] Versioniertes Offline-Backup mit Vorschau, Schutzkopie und optional passwortgeschütztem Export über Androids Dateiauswahl.
- [x] Automatische lokale Generationen sowie Schutz vor Datenbank- und Kurspaketwechseln.
- [ ] Einen optionalen WebDAV-Anbieter für Nextcloud über BackupProvider ergänzen. Zugangsdaten separat im geschützten Gerätespeicher verwalten und automatische externe Kopien grundsätzlich verschlüsseln.
- [ ] Für mehrere Geräte eine Konfliktstrategie, stabile Geräte- und Ereigniskennungen sowie Tests für gleichzeitige Änderungen entwickeln. Eine vollständige Wiederherstellung ersetzt derzeit den Stand.
- [ ] Referenzdateien und einen unabhängigen Web-Decoder samt Tests für Unicode-Passwörter, alle Checkpoints und ältere Versionen entwickeln. Die Web Edition ist noch nicht implementiert.
- [ ] Große Stände mit weniger RAM verarbeiten, eine Verwaltung manueller Kopien und einen Wiederherstellungszugang bei nicht öffnungsfähiger Datenbank ergänzen.

## Französisch A1 · Lernfelder · 0.15.0

- [x] 27 Lernfelder in neun Kapiteln mit je vier adaptiven Lektionen und einer Abschlussprüfung anbieten.
- [x] 1.200 Ausdrücke, 2.400 Satzpaare, 54 Rollenspiele und den bestehenden Wiederholungsplan verknüpfen.
- [x] Lernstände des bisherigen Kurses erhalten, Prüfungsstände getrennt speichern und den Katalog zur Durchsicht exportieren.
- [ ] Die neuen und übernommenen Formulierungen fachlich prüfen und die verbleibenden A1-Lücken systematisch mit den Kompetenzzielen abgleichen.
- [ ] Zusätzliche freie Antwortvarianten anhand der Sprachprüfung ergänzen. Derzeit sind die neuen Dialoge kurze Gespräche mit einer Verzweigung.

## Belohnungen und Sprachvorschau · 0.12.0

- [x] Level- und Rangaufstiege lokal pro Runde sammeln und auf der Ergebnisseite gemeinsam anzeigen. Bei einem Neustart eine ausstehende abgeschlossene Runde als Auswertung öffnen.
- [x] Die sechs vorhandenen Ränge mit eigenen Motiven, abgestimmten Farben und Klangfolgen darstellen. Bewegungen und Töne einzeln steuerbar machen und Focus berücksichtigen.
- [x] Die Auswertung um die tatsächlich verdienten XP, den Levelstand, die Genauigkeit, abgeschlossene Quests, neue Erfolge und Rekorde ergänzen.
- [x] Zwei passive Vorschaukarten in die Sprachauswahl aufnehmen.
- [ ] Vietnamesisch (Tiếng Việt, vi) und Polnisch (Polski, pl) sind geplant. Die Kursentwicklung hat für beide Sprachen noch nicht begonnen. Es gibt keinen Veröffentlichungstermin.

## Englisch A1 · 0.11.0

- [x] 25 Themen mit je vier Wortgruppen, Satzkontexten, Verständnisfragen und offenen Antwortaufgaben einbinden. Hinweise, Lernautomatik, vier manuelle Stufen, Focus-Runden, Fortschritt und interne Tests ergänzen.
- [x] Acht A1-Grammatikthemen mit deutschen Erklärungen und typischen Fehlern hinzufügen. Alternative Bestellungen und Umschreibungen getrennt von gezielten Formübungen bewerten.
- [ ] Die neuen Wortformen und Bedeutungen, Beispielsätze, Distraktoren und Zuordnung zu den internen Stufen mit Englischlehrkräften durchgehen. Die Häufigkeit einzelner Vorlagen und die Lernkurve mit absoluten Anfängern überprüfen.
- [ ] Weitere alltagsnahe Textsorten wie Schilder, Fahrpläne, Formulare und persönliche Nachrichten ergänzen. Mehr unabhängige Hörtexte mit verschiedenen Stimmen sowie Übungen zu Buchstabieren und Lautunterscheidung anbieten.
- [ ] Freie Interaktion über mehrere Gesprächsschritte und sehr kurze eigene Mitteilungen mit Beurteilungsrastern erproben. Alternative Prüfungsformen entwickeln und an unabhängigen Aufgaben prüfen. Die Grenze zur vollständigen GER-Abdeckung bleibt offen.
- [ ] Die Suche im thematischen Wortschatz und im bisherigen Kurswörterbuch zusammenführen. Übungsstufen und Empfehlungen für die älteren Lektionen gesondert evaluieren.

## Luma International · 0.10.0

- [x] Deutsch → Französisch als zweites vorinstalliertes Paket integrieren. Den Kurswechsel mit getrennten Speicherplätzen, Kompetenzen, Prüfungen, Merkzetteln und Quests umsetzen.
- [x] Einen A1-Einstieg mit 12 Lernfeldern, 7 verzweigten Dialogen, 12 Grammatikthemen, Hörbeispielen, Skilltree, Kapitelchallenges und Passport-Stempeln anbieten.
- [ ] Französische Übersetzungen, Gebrauch, Aussprache, Progression und Testfragen durch qualifizierte Lehrkräfte prüfen lassen. Mehr Aufgabenvarianten je Lernziel entwickeln und die A1-Lücken systematisch erfassen.
- [ ] A2 mit Reise- und Einkaufsgesprächen, Passé composé, Imparfait, Futur proche, reflexiven Verben und Objektpronomen ausbauen. In B1 folgen zusammenhängende Stellungnahmen, Futur simple, Conditionnel und Relativsätze.
- [ ] B2 um Berufskommunikation, längere Texte, Subjonctif, indirekte Rede und Passiv erweitern. C1 soll akademisches Schreiben, differenzierte Argumentation und idiomatische Fachsprache enthalten.
- [ ] Eigene interne Prüfungssätze zur Orientierung an DELF A1 bis B2 und DALF C1 ausbauen. Für offene Antworten verlässliche Bewertungsraster erproben.
- [ ] Luma Distribution für geprüfte Paketdownloads, signierte Updates und Wiederherstellung vorbereiten. Zuerst stabile unabhängige IDs für Stempel und Wortbausteine sowie Regeln für Versionswechsel definieren.

## Luma Quest

### Phase 1 · Gamification Core · 0.9.0

- [x] Lernereignisse aus den bestehenden Übungen, Dialogen, Grammatikrunden und dem Englischkurs in Room verarbeiten. Eindeutige Belege sichern die einmalige Gutschrift.
- [x] Lern-XP und bereits erreichte Level übernehmen, die XP-Kurve nach dem Umstieg anheben und sechs Ränge mit selbst gezeichneten Abzeichen und Profilmotiven bereitstellen.
- [x] Persönliche Tages- und Wochenquests, Tausch, Combos, begrenzte Bonus-XP, optionale Effekte und zusätzliche Abzeichen integrieren.
- [x] Den Quest-Bereich und seine einzelnen Funktionen abschaltbar machen. Prüfungen und fachliche Einstufung bleiben unabhängig von Spielrängen.

Die folgenden Phasen sind geplant. Sie sind in 0.9.0 weder implementiert noch als Schaltflächen freigeschaltet.

### Phase 2 · Challenges

- [ ] Freiwillige, jederzeit pausierbare Kapitelherausforderungen mit freundlichen Figuren, visueller Fortschrittsanzeige, Aufgabengenerator und passenden Wiederholungen anbieten. Fehlversuche lösen Hilfen oder zusätzliche Übungen aus. Keine Wartezeit und kein Verlust.
- [ ] Den Fähigkeitsbaum für Wortschatz, Grammatik, Lesen, Hören, Sprechen und Schreiben mit dem Kompetenzprofil und dem GER-Lehrplan verbinden. Aussagekräftige Nachweise von Selbsteinschätzungen unterscheiden und alle verfügbaren Inhalte direkt zugänglich lassen.
- [ ] Persönliche Herausforderungen aus den verfügbaren Kapiteln und Lernbedürfnissen ableiten. Speicherung, Wiederaufnahme, Abschluss und erneuten Start nach Fehlern auf Gerät und JVM prüfen.

### Phase 3 · Economy

- [ ] Luma Coins ausschließlich durch Lernaktivität vergeben. Eindeutige Gutschriften und atomare Käufe mit Buchungsverlauf, Bestandsprüfung und Schutz gegen negative Salden einführen. Kein Echtgeld, keine zufälligen Käufe und keine Zugangsschranken für Übungen.
- [ ] Luma Collection mit eigener Avatar-Gestaltung, Kleidung, Zubehör, Rahmen, Profilhintergründen, Farbschemata und optionalen Erfolgstönen entwerfen. Feste Preise, Vorschau, Besitz und geprüfte Grafikrechte dokumentieren.
- [ ] Doppelausführung, konkurrierende Käufe, Kaufabbruch, Migration und Wiederherstellung dauerhaft erworbener Gegenstände testen.

### Phase 4 · Collection

- [ ] Den Luma Passport mit Themenstempeln, Freischaltdatum und trainierten Fähigkeiten aus abgeschlossenen Lernfeldern füllen.
- [ ] Einen optionalen regelbasierten Begleiter mit freundlichen Reaktionen, Zubehör und kosmetischer Entwicklung einführen. Inaktivität hat keine negativen Folgen.
- [ ] Versionierte lokale Ereignispakete und wiederholbare saisonale Aufgaben vorbereiten. Eine spätere Verteilung über den Luma Distribution Service darf den lokalen Betrieb nicht beeinträchtigen. Thema, Herkunft, Version, Lizenz und wiederholbare Belohnungsregeln prüfen.
- [ ] Für jede Phase die Tests, APK, Gerätemigration, Logcat und Dokumentation erneut prüfen. Eine spätere soziale Nutzung erfordert eine eigene freiwillige Entscheidung und eine getrennte Datenschutzprüfung.

## GER-Kurs 0.8.0 und Ausbau

Luma – An open-source, privacy-first, offline language learning platform designed to guide learners from beginner level to C1 exam readiness.

- [x] Vorhandene Architektur und Datenhaltung prüfen. Kotlin, Compose, Material 3, MVVM und Room weiterverwenden.
- [x] 30 beobachtbare Lernziele, ein versioniertes Deutsch-Englisch-Paket, strukturelle Validierung, transaktionalen Import und Migration 3 → 4 umsetzen.
- [x] Einen A1-Abschnitt mit sechs Lernbereichen, adaptiven Wiederholungen, Einstieg, Kompetenztests und interner Abschnittsprüfung anbieten.
- [ ] Die Beispielsätze, Distraktoren, Diktate, Dialogreaktionen und Selbstcheck-Kriterien von Sprachlehrkräften gegenlesen lassen. Schwierigkeit anhand freiwilliger Lernversuche überprüfen. Erst dann zusätzliche A1-Kapitel mit unabhängigen Prüfungsvarianten veröffentlichen.
- [ ] Das A1-Angebot um längere Hördialoge, zusätzliche Rollen, neue Wortformen, alternative Antwortmuster und mehr Transferaufgaben erweitern. Gestaffelte Hilfen und genauere Fehlerkategorien erproben.
- [ ] Auch englische Regel- und Dialogdefinitionen vollständig ins Paket überführen. Lizenzen für Quellcode, Inhalte und Abhängigkeiten prüfen. Beitragsregeln, Prüfprotokoll und barrierearme Vorlagen für externe Beiträge ergänzen.
- [ ] A2 mit Reise, Beruf, Gesundheit und Einkauf entwickeln. Danach B1 mit Berichten und Problemlösen, B2 mit Argumentation und Berufssprache und C1 mit wissenschaftlichen Texten, präzisem Stil und Synthese ausbauen.
- [ ] Pro verfügbarer Stufe eigene Abschlussprüfungen und einen stufenübergreifenden, validierten Einstieg entwickeln. Langfristig mit eigenen Aufgaben das Zeitmanagement und die Fertigkeiten aus anspruchsvollen Prüfungen wie Cambridge C1 Advanced üben. Keine Zertifikate oder Garantie einer Prüfungsreife anbieten.

## MVP 0.1

- [x] Android-Grundprojekt mit Gradle Wrapper, Kotlin, Compose und Material 3 ab API 29 bauen.
- [x] Onboarding, Lernpfad, Lektionen, Übungen und Auswertung verbinden. Statistik, Wortschatz, Profil, Kurswahl und Einstellungen ergänzen.
- [x] Room mit versioniertem Schema, Kursdaten, Lernhistorie und Einstellungen einrichten.
- [x] Einen deutschen Einstiegskurs für Englisch mit zusammenpassenden Wortgruppen und Satzmustern anlegen.
- [x] Die lokale Aufgabengenerierung, Offline-Sprachausgabe, Fehlerwiederholung und adaptive Auswahl implementieren.
- [x] XP, Level, Tagesziel, Streak, Rekorde und Abzeichen berechnen.
- [x] Antworten und Abschlüsse zuverlässig speichern und die Oberfläche aus dem gespeicherten Zustand aktualisieren.
- [x] Lernregeln mit Unit-Tests absichern, Debug-APK bauen und prüfen.

## Sprechen und Dialoge 0.2 und 0.3

- [x] Englische Sprachübungen mit lokaler Erkennung, Modell in der APK und Textalternative anbieten.
- [x] Den Kurs auf acht Lernfelder mit 48 Lektionen erweitern.
- [x] 16 geführte Dialoge mit Verzweigungen, Hilfen und Auswertung ergänzen.

## Stabilität und Dialoge 0.4.0

- [x] Den Wechsel zwischen Lernfeldern mit stabilen Compose-Gruppen absichern und den Fehler auf dem Nothing Phone (3a) reproduzieren.
- [x] Unvollständige Lektionen vor der Aufgabengenerierung aussortieren und deutlich kennzeichnen.
- [x] Frei formulierte Antworten anhand von Absichten, Synonymen und Satzmustern prüfen. Tippfehler, gezielte Grammatikhinweise, Wiederholung, drei Stufen und deutsche Übersetzungen ergänzen.
- [x] Eine austauschbare Dialogauswertung mit Kontext und Schnittstelle für zukünftige Sprachmodelle einführen.

## Focus und Motivation 0.5.0

- [x] Normale Lektionen um Luma Focus, kurze und längere gemischte Runden und offene Etappen mit Pausenhinweisen ergänzen.
- [x] Aktuellen Stand, Bewertungen, Seed und offene Belohnungen in Room speichern und die Migration von Version 1 testen.
- [x] Lokale Soundeffekte und Gerätevibration getrennt einstellen, Überschneidungen mit der Sprachausgabe vermeiden.
- [x] Quests, Wiedereinstieg, Tagesrekord, Wochenziel, Streak-Schutz, Kalender, Bonusaufgaben und Meisterschaftsstufen anzeigen.
- [x] Acht Interessengebiete gewichten und sechs Lektionen sowie zwei Dialoge zum digitalen Alltag hinzufügen.
- [x] Erinnerungen ohne dauerhaften Hintergrundprozess planen und Gradle für den Laptop begrenzen.

## Grammatik und Antworttöne 0.6.0

- [x] 19 Kernthemen mit kompakten und ausführlichen Erklärungen, Merksätzen und Übungen anbieten.
- [x] Persönliche Merkzettel, optionale automatische Speicherung und regelbezogene Wiederholungen integrieren.
- [x] Drei Prüfungsgrößen und sechs Aufgabenformen mit eigener Pause, Einzelauswertung und einmaliger XP-Gutschrift umsetzen.
- [x] Offline-Regeln für unterstützte Formulierungen, markierte Korrekturen und ungeklärte Antworten in Übungen und Dialogen nutzen.
- [x] Eigene Antworttöne über die Medienlautstärke ausgeben und mit der Sprachausgabe koordinieren.
- [ ] Zusätzliche Satzmuster pro Thema, mehr alternative Antworten und mehrere zusammenhängende Fehler pro Satz erproben.
- [ ] Beispiele mit Sprachlehrkräften gegenprüfen. Die Einstufungen der Themen sind Lernhilfen und bilden keine vollständigen Niveaus ab.

## Geräteprüfung vor der Weitergabe

- [ ] App im Flugmodus frisch starten, eine Lektion abschließen, App schließen und Lernstand nach Neustart kontrollieren.
- [ ] Englische Offline-Stimme mit und ohne installierte Stimmdaten prüfen. Während einer Hörübung auf „Ohne Ton weiter“ wechseln.
- [ ] Zwei Lektionen am selben Tag absolvieren und einen Streak-Tag erwarten. Am Folgetag Quick Learn abschließen und genau einen neuen Lerntag erwarten.
- [ ] Große Schrift, Bildschirmdrehung, Dunkelmodus, Tastatur und TalkBack auf Android 10 und einer neueren Android-Version prüfen.

## Nächste Schritte für den Dialogmodus

1. Mit Lernenden weitere echte Formulierungen und Gegenbeispiele sammeln und vor jeder Regelerweiterung als Testfälle ergänzen. Audioaufnahmen nur mit ausdrücklicher Einwilligung verarbeiten.
2. Schwierigkeitsstufen mit unterschiedlich langen Gesprächswegen erweitern. Prüfen, ob Nutzer ihre Stufe über Neustarts behalten möchten.

## Danach

- Die Lernhistorie bei großen Datenmengen seitenweise abrufen und ältere Ereignisse nach Ablauf des Wiederaufnahmefensters zusammenfassen.
- Mit Lernenden die Dauer der Kurzrunden, die Verständlichkeit der Pausentexte und die individuelle Reizbelastung prüfen. Die Bedienoptionen sind keine klinisch geprüfte Intervention.
- Langzeittests für Android-Energiesparmodus, Erinnerungen nach Neustart und Zeitzonenwechsel sowie 15-, 25- und 45-Minuten-Hinweise durchführen.
- Die Lautstärkebalance der Töne, Haptik und das Zusammenspiel mit unterschiedlichen Offline-Stimmen auf mehreren Geräten beurteilen.
- Inhalt durch Sprachlehrkräfte prüfen und um weitere Dialogvarianten, Hörvarianten und weitere Kurse erweitern.
- Zukünftige Schemaänderungen gegen alle archivierten Schemafassungen prüfen.
- Optionalen Export, Import und später eine ausdrücklich aktivierbare Synchronisation mit Konfliktbehandlung konzipieren.
