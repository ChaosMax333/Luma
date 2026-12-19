# Luma – Änderungen

## 0.18.0 · Alpha-Version · GitHub-Updates · 19. Dezember 2026

- Die reguläre App kann beim Start im Hintergrund nach Updates suchen. Unter **Profil → Einstellungen → App-Updates** lassen sich Quelle, Startprüfung und Kanal ändern. Die manuelle Suche ist auch bei ausgeschalteter Startprüfung möglich.
- Stable berücksichtigt reguläre Versionen. Beta bezieht GitHub-Pre-Releases ein. Der höchste passende Android-Versionscode entscheidet. Ohne eingerichtete Quelle startet kein Abruf.
- Ein Dialog zeigt Version, Änderungen, Downloadgröße und Fortschritt. Luma prüft Dateigröße, Prüfsumme, Paketkennung, Signaturzertifikate, Versionscode und Mindest-API vor der Übergabe an Android. Die Installation erfordert deine Bestätigung.
- Das Room-Schema und das Backupformat von Luma Safe bleiben unverändert. Der optionale [Workflow für signierte APKs](docs/updates.md) veröffentlicht keine Releases.
- [Prüfbericht](TESTING.md) mit 160 erfolgreichen lokalen Tests. Die vollständige Installation über ein öffentliches GitHub-Release auf einem Gerät steht noch aus.

## Luma Core Lab · Schnellere Sprachprüfung · 16. Dezember 2026

- Die Lab-App bereitet installierte englische und französische Sprachpakete beim Öffnen des Studios und bei passenden Trainingsrunden im Hintergrund vor. Sie behält den geladenen Prüfer im Vordergrund bis zu zwei Minuten nach der letzten Prüfung. Der erste Start kann weiterhin mehrere Sekunden dauern.
- Bei freien Antworten in der Zielsprache kann nach der Bewertung ein zusätzlicher Hinweis erscheinen. Das gilt auch für ausgewählte Schreibübungen, Diktate, Grammatiktraining und getippte Dialogantworten. Beim Wechsel zur nächsten Aufgabe verfallen alte Hinweise. Weiterlernen, Punkte und Dialogverlauf bleiben unabhängig von der Zusatzprüfung.
- Das Studio zeigt erste Treffer der eigenen Offline-Regeln schon während des Ladens an. Automatische Hinweise laufen lokal und verwenden keine Mikrofontranskripte. Die reguläre Installation und ihre Daten bleiben unverändert.

## Grammar Core · Entwicklungsstand vom 16. Dezember 2026

- Eigenständiger lokaler [BetterType-Fork](luma-grammar-core/UPSTREAM.md) mit LanguageTool 6.8. Die XML-Schemavalidierung findet beim Build statt. Die isolierte Android-Prüfung lädt genau eine Sprache bei Bedarf. Geprüfte Hauptregeln lassen sich offline installieren, ersetzen und entfernen.
- Die getrennte Debug-App **Luma Core Lab** verwendet den neuen Provider im Studio und im Sprachcheck für Englisch und Französisch. Abbruch, Rückfall auf die Luma-Regeln und die Einwilligung für den optionalen Server bleiben erhalten. Keine Änderung der Lernbewertung, der Kurse, der Datenbank oder der Backupformate.
- Auf dem Nothing Phone 3a bestanden die Studio-Bedienprüfung und die englische und französische Offline-Prüfung in getrennten Testläufen. Der Oberflächentest prüft die Korrektur im Eingabefeld und im Entwurf. [Ablauf und Prüfgrenzen](TESTING.md)
- 120 Gerätefälle mit 15 Sprachkennungen und 11.072 zusätzliche Texte im JVM-Vergleich stimmten bei den geprüften Merkmalen mit der Referenz überein. 148 lokale App-Tests bestanden. [Gerätevergleich und Messwerte](luma-grammar-core/PERFORMANCE_REPORT.md), [Sprachstatus](luma-grammar-core/LANGUAGE_SUPPORT.md) und [Lizenzprüfung](luma-grammar-core/THIRD_PARTY_LICENSES.md) sind getrennt dokumentiert. Die 171 redaktionellen Fundstellen der bisherigen Prüfung bleiben erhalten.
- Der eigene Programmcode steht im Umfang der Rechte des Projektinhabers unter GPL-3.0-or-later. Wegen ungeklärter Rechte an Drittressourcen und der hohen Startkosten gibt es keine öffentliche Freigabe und keine Integration des Forks in das reguläre Luma 0.17.0.

## 0.17.0 · 15. Dezember 2026

**Grammar Studio für Englisch und Französisch**

- Das Studio ist über den Lernpfad und den Grammatikbereich erreichbar. Es markiert Textstellen, erklärt Hinweise auf Deutsch und trennt optionale Stilvorschläge von Fehlern. Korrekturen lassen sich einzeln übernehmen und erneut prüfen.
- Bestätigte Fehler mit passender Regel fließen ins persönliche Grammatiktraining ein. Vorhandene Merkzettel und Notizen bleiben erhalten.
- Schreib-, Übersetzungs-, Grammatik-, Dialog- und Academy-Aufgaben bieten zusätzliche Sprachhinweise. Lernziel, Bedeutung und Gesprächsabsicht bleiben Teil der eigenen Bewertung. In Grammatikprüfungen stehen die Hinweise erst in der Auswertung bereit.
- Die lokale Prüfung funktioniert offline. Die isolierte Android-Probe von LanguageTool 6.6 scheiterte beim Laden der XML-Schemaverarbeitung. Die zusätzliche Prüfung läuft deshalb auf einem eigenen Server. Luma fragt vor jeder Übertragung. Ein lokaler USB-Server für den PC liegt bei.
- Das neue Werkzeug `./tools/validate-grammar` prüfte 11.072 unterschiedliche englische und französische Texte. Es schloss bewusst falsche Beispiele aus. Die 171 Fundstellen sind zur redaktionellen Prüfung dokumentiert. Es gab keine automatischen Änderungen an Kursinhalten.

**Prüfung** · 147 lokale Tests und 24 Gerätetests bestanden. Lint meldete 0 Fehler und 2 Warnungen. Auf dem Nothing Phone 3a wurden die Offline-Korrektur, die LanguageTool-Prüfung beider Sprachen über USB und die verschlüsselte Wiederherstellung mit Testdaten geprüft. Nach dem Update von 0.16.0 stimmten alle 18 Tabellenprüfsummen überein.

[Technischer Bericht](docs/grammar-studio.md) · [Prüfliste](dist/Luma-0.17.0-LanguageTool.tsv) · [Debug-APK](dist/Luma-0.17.0-debug.apk)

## 0.16.0 · 15. Dezember 2026

**Luma Safe · Lernstand sichern und wiederherstellen**

- Profil → Einstellungen → Luma Safe bietet lokale Sicherungen, Verlauf, Dateigrößen, Export und Import. Eine Sicherung lässt sich auch direkt auf der Willkommensseite auswählen.
- Die Datei enthält persönliche Daten beider Kurse einschließlich Intervallen, Merkzetteln, Academy-Berichten, Einstellungen, XP, Rangfortschritt, Profilmotiv, Streaks, Quest-Belegen, aktiven Runden und offenen Belohnungen. Eine separate Coin-Buchhaltung gibt es bislang nicht.
- Der Android-Dateidialog unterstützt lokale und eingebundene externe Speicher. Exporte können mit Passwort verschlüsselt werden. Vor dem Ersetzen prüft Luma die Datei, sichert den aktuellen Stand und zeigt eine Vorschau. Die Übernahme erfolgt erst nach Bestätigung in einer Transaktion.
- Tägliche Sicherungen bei Änderungen und wöchentliche Sicherungen sind optional. Vor Migration, Kurspaketwechsel und Wiederherstellung entstehen Schutzkopien. Luma hält die letzten fünf automatischen Generationen sowie die manuellen Kopien vor.
- Bewertete Dialoge lassen sich nach einem Neustart in derselben Szene fortsetzen. Grammatikversuche im Trainer und Dialog werden zusammen mit dem gewerteten Schritt gesichert. Doppelte Ereignis-IDs werden abgefangen. Für künftige Schreibkorrekturen lassen sich stabile Wortkennungen zuordnen. Schema 5 und die bestehenden Kurse bleiben erhalten.

**Prüfung** · 140 lokale Tests und 22 Gerätetests auf dem Nothing Phone 3a bestanden. Den Dialogtest auf Pausieren und Wiederaufnahme angepasst und die Tests nach einem gesperrten Bildschirm erneut vollständig ausgeführt. Version 0.16.0 wurde über 0.15.0 installiert. Alle 18 Tabellenprüfsummen vor und nach dem Update stimmten überein. Kein Luma-Absturz im geprüften Logcat-Zeitraum.

[Backup-Format](BACKUP_FORMAT.md) · [Daten- und Updateschutz](DATA_PROTECTION.md) · [Debug-APK](dist/Luma-0.16.0-debug.apk)

## 0.15.0 · 15. Dezember 2026

**Französisch · Lernfelder und Prüfungen**

- 15 neue und zwölf erweiterte Lernfelder mit je vier aufeinanderfolgenden Lektionen, Wiederholungen und einer eigenen Prüfung sind im französischen Kurspfad verfügbar.
- 160 zusätzliche Ausdrücke und 320 zweisprachige Beispiele erweitern den Wortschatz. Die bisherigen 26 Themen bleiben erhalten. Insgesamt stehen 30 Themen mit 1.200 Einträgen bereit.
- 40 neue kurze Rollenspiele ergänzen die 14 bisherigen Situationen. Die erste Antwort entscheidet über die Folgefrage. Bei „Le pantalon vous va ?“ wird das Objektpronomen jetzt berücksichtigt.
- Pro Feld zeigt Luma abgeschlossene Lektionen, gelernte Ausdrücke, Regelstand, Schwächen, Fälligkeiten und das letzte Prüfungsergebnis. Frühere Speicherstände behalten ihre Kennungen.
- Alle 130 lokalen Tests und im abschließenden Lauf alle 21 Gerätetests bestanden. Die 18 verglichenen Prüfsummen der Nutzerdaten blieben gleich. Eine unabhängige sprachliche Prüfung ist noch offen.
- [Debug-APK](dist/Luma-0.15.0-debug.apk) · [Lehrplan](CURRICULUM.md) · [Excel-Katalog](dist/Luma-0.15.0-French-Review.xlsx) · [TSV](dist/Luma-0.15.0-French-Review.tsv) · [Testprotokoll](TESTING.md)

## 0.14.0 · 14. Dezember 2026

**Französisch A1**

- Unter **A1-Training · 26 Themen** lernst du 1.040 Wörter und Ausdrücke mit je zwei übersetzten Beispielen. Das Training passt sich pro Thema an. In den Einstellungen kannst du die Schwierigkeit und die Länge der Lektionen ändern.
- 18 Grammatikthemen und 14 Dialoge sind mit dem Training verknüpft. Im Café versteht Luma beispielsweise „Un café, s’il vous plaît“ und „Puis-je avoir un café, s’il vous plaît ?“. Bei unklarer Absicht fragt Luma nach.
- Die neue Nachsprechrunde bietet langsame und normale Wiedergabe. Du kannst jederzeit schriftlich weiterüben. Die Aussprachetipps behandeln Nasalvokale, Liaison und stumme Buchstaben.
- Der interne A1.4-Alltagstest stellt zwölf Fragen. Bei verfügbarer Offline-Stimme wechseln sich Lesen und Hören ab.
- Die bestehenden Speicherplätze und Room-Schema 5 bleiben erhalten. Die adaptive Einstufung wird für Englisch und Französisch getrennt gespeichert. Es gibt keine neue KI und keinen Download von Sprachmodellen.
- Alle 126 lokalen Tests und 20 Gerätetests auf dem Nothing Phone 3a bestanden. Die lokale französische Sprachausgabe war verfügbar. Die Offline-Erkennung für das Mikrofon wurde auf diesem Gerät nicht bestätigt.
- [Debug-APK](dist/Luma-0.14.0-debug.apk) · [Prüfprotokoll](TESTING.md) · [Wortschatz für Excel](dist/Luma-0.14.0-French-Review.xlsx) · [TSV-Export](dist/Luma-0.14.0-French-Review.tsv)

## 0.13.1 · 14. Dezember 2026

**Englische Grammatik und Musterlösungen**

- Das A1-Training verwendet vollständige Satzvarianten. Für „I don't know his name.“ akzeptiert Luma auch „I have no idea what his name is.“. Bei der verkürzten, fehlerhaften Form erklärt Luma die Korrektur.
- Vor der Ausgabe und beim Fortsetzen prüft Luma unter anderem Subjekt, Verbform, zulässige Wörter, Übersetzungspaar und Lösung. Die Auswahl der englischen Zeitform enthält nur grammatisch korrekte Sätze.
- 23 Satzfassungen, 24 Lückenlösungen und drei deutsche Wörterbuchformen wurden korrigiert. Sechs unsichere Satzalternativen entfallen. Unvereinbare Bestellwünsche im Dialog führen zu einer Rückfrage.
- Alle 118 lokalen Tests bestanden. 37.000 Aufgaben mit 20.000 Seeds und 48 unabhängig formulierte Fehlerpaare wurden geprüft. Für die fachliche Durchsicht stehen [5.627 Katalogeinträge](dist/Luma-0.13.1-English-Review.tsv) bereit. Die menschliche Prüfung ist offen.
- Das Nothing Phone 3a erhielt das Update über ADB. Alle 18 ausgeführten Gerätetests bestanden. Die Lernfortschritte und Einstellungen blieben erhalten. Die zwei geänderten Quest-Tabellen ließen sich vollständig durch den Tageswechsel erklären.
- [Debug-APK](dist/Luma-0.13.1-debug.apk) und [Sprachqualitätsbericht](GRAMMAR_QUALITY_REPORT.md). Das Datenbankschema und das französische Kurspaket bleiben unverändert.

## 0.13.0 · 13. Dezember 2026

**Längere Lektionen und mehr Abwechslung**

- Reguläre Lektionen starten mit 10 Ausdrücken und 18 Aufgaben. Unter **Profil → Einstellungen → Lektionslänge** kannst du Quick Learn mit 5–8, Standard mit 15–20 oder Intensiv mit 25–35 Aufgaben wählen und die Länge genau einstellen. Luma Focus behält seine kleinen Etappen.
- Die Vorschau unterscheidet das Hauptthema von ergänzenden Ausdrücken. Sechs Abschnitte führen vom Kennenlernen über Satzbau und Grammatik zur eigenen Anwendung und einer Abschlusswiederholung. In der Wortliste einer Aufgabe kannst du bis zu drei neue Ausdrücke nachschlagen.
- Englisch, Französisch und das erweiterte englische A1-Training nutzen dieselbe Auswahl nach Lernstand und denselben Duplikatschutz. Die französischen Lernthemen haben je eine zusätzliche Satzvorlage erhalten.
- Umgestellte Auswahlmöglichkeiten und vertauschte Wortpaare erzeugen keine neue Aufgabe. Gezielte Korrekturen sind als Wiederholung markiert. Deep Focus prüft auch die Aufgaben früherer Etappen, einschließlich fortgesetzter Runden.
- Bestehende Spielstände bleiben lesbar. Das Datenbankschema, die XP-Regeln für Erstversuche, die Aufstiegsanimationen und die beiden Sprachvorschauen bleiben erhalten.
- Alle 110 lokalen Tests und die 17 ausgeführten Tests auf dem Nothing Phone 3a bestanden. Die Stichprobe umfasste 1.800 Lektionen mit 32.414 Aufgaben ohne doppelte Inhaltskennungen innerhalb einer Lektion. Die Prüfsummen aller 18 verglichenen Tabellen blieben beim Update gleich.

[Fehlerursachen, Tests und Grenzen](TESTING.md)

## 0.12.0 · 13. Dezember 2026

**Rundenabschluss und Sprachvorschau**

- Levelaufstiege erscheinen nach Abschluss der Lernrunde. Mehrere Level und ein neuer Rang teilen sich eine überspringbare Animation mit XP-Balken, Licht und Konfetti. Richtige und falsche Antworten geben weiterhin sofort Rückmeldung.
- Die sechs Rangmotive zeigen einen Keimling, einen bewegten Kompass, einen grünen Gipfel, aufklappende Bücher mit Sternen, eine goldene Medaille und den Stern von Language Legend. Novice verwendet den Levelton. Die fünf weiteren Ränge haben eigene, lokal erzeugte Melodien.
- Die Auswertung schlüsselt Lern-, Combo- und Quest-XP auf und zeigt Genauigkeit, Level, abgeschlossene Quests, neue Abzeichen und persönliche Bestwerte. Es gibt weiterhin kein Coins-Konto.
- Unter **Töne und Feedback** lassen sich Level- und Ranganimationen, verringerte Partikeleffekte und Erfolgssounds einstellen. Focus reduziert Bewegung und verzichtet auf den Aufstiegston. Die Android-Einstellung für deaktivierte Animationen wird berücksichtigt.
- Die Vorschauen für **Vietnamesisch** und **Polnisch** öffnen einen Hinweis zum Planungsstand. Englisch und Französisch bleiben die beiden aktiven Kurse.
- Die App speichert die Anzeige der Belohnungen in der bestehenden Room-Datenbank mit Schema 5. Die Anzeige selbst schreibt keine XP gut. Es gibt keine neuen Bibliotheken oder Sprachpakete.
- Alle 105 lokalen Tests und 16 ausgeführten Gerätetests bestanden. Luma 0.12.0 wurde auf dem Nothing Phone 3a installiert. Die 18 geprüften Tabellen für Lernstand und Einstellungen blieben unverändert. Logcat zeigte keinen neuen Luma-Absturz.

[Rangmotive](docs/celebrations.png) · [Prüfprotokoll und technische Grenzen](TESTING.md)

## 0.11.0 · 13. Dezember 2026

**Englisch A1 · Wortschatz und adaptive Schwierigkeit**

- Im Lernpfad gibt es 25 neue Themen mit 1.000 verschiedenen Ausdrücken und 2.000 zweisprachigen Satzkontexten. Mit dem bisherigen Trainer und Kurswörterbuch umfasst Englisch 1.314 verschiedene Wort- und Ausdrucksformen. 25 kurze Alltagstexte und 25 Situationen für eigene Antworten ergänzen das Material.
- Du kannst mit drei Aufgaben beginnen, eine reguläre Runde üben, bei bekannten Wörtern bleiben oder Deep Focus starten. Der Kurs bietet vier interne Stufen. Die Automatik berücksichtigt Hilfen, Fehler und Fortschritte je Thema. Unter Profil → Einstellungen kannst du die Stufe selbst wählen.
- Die Bewertung erkennt weitere Kurzformen, Synonyme, Schreibvarianten und höfliche Bestellungen. Inhaltlich gelungene Antworten können einen separaten Korrekturhinweis bekommen. Bei unsicherer Bewertung kannst du neu formulieren. Hinweise lassen sich vor der Musterlösung öffnen.
- Acht neue Grammatikthemen erweitern die englische Bibliothek auf 28 Themen, davon 17 für A1. Eine fehlerhafte Empfehlung für Fragen mit „Does … have“ wurde korrigiert.
- Der interne Alltagstest nutzt zwölf Lese- und Hörfragen. Die Übungen sind mit Kompetenzprofil, Wiederholungen, Rollenspielen, Merkzetteln, XP, Streak, Quests und Antworttönen verknüpft. Französisch bleibt erhalten. Die App verwendet weiterhin Room-Schema 5.

Der Offline-Build mit zwei Workern, 98 lokale Tests und 14 Gerätetests bestanden. Lint meldete 0 Fehler und 11 Hinweise. Auf dem Nothing Phone 3a wurde 0.11.0 als Update installiert. Alle 18 verglichenen Tabellen blieben unverändert. Logcat zeigte nach dem Kaltstart einen geladenen Lernstand und keinen neuen Luma-Absturz.

[Umfang, Zählweise und offene Lernziele](CURRICULUM.md) · [Prüfprotokoll](TESTING.md) · [Technisches Format](CONTENT_FORMAT.md)

## 0.10.0 · 13. Dezember 2026

**Luma International · Französisch**

- Im Lernpfad, beim ersten Start und im Profil kannst du zwischen Englisch und Französisch wechseln. Angefangene Lernrunden, Grammatik, Merkzettel, Wörter, Tests und Kompetenzen bleiben je Sprache erhalten. XP, Level, Streak, Einstellungen und Profilmotive bleiben gemeinsam.
- Das eigene französische Kurspaket umfasst vier Kapitel mit zwölf Lernfeldern, 72 Lernaufgaben und zwölf separaten Prüfungsfragen. Hinzu kommen 48 Wörterbucheinträge, 48 kombinierbare Trainerbausteine und zwölf Grammatikthemen mit 36 Beispielen. Die höheren Stufen zeigen geplante Lernziele.
- Sieben Dialoge verarbeiten alternative Antworten auf Französisch. Die App berücksichtigt den aktuellen Gesprächsschritt, fragt bei Unsicherheit nach und trennt Grammatikhinweise vom Gesprächserfolg. Lokale Sprachausgabe für Frankreich und optionale Android-Spracherkennung ergänzen die Texteingabe.
- Das Prüfungszentrum enthält einen internen Einstiegstest, eine Abschlussübung, Bereichstests, getrennte Berichte und Kompetenzprofile. Eigene Aufgaben dienen der Orientierung. Eine vollständige GER-Stufe oder offizielle DELF- bzw. DALF-Prüfung wird damit nicht nachgewiesen.
- Zu den Tages- und Wochenquests kommen Kapitelchallenges, Skilltree, Erfolge und Passport-Stempel. Mikrolektionen, gespeicherte Runden und Antworttöne verwenden die bestehenden Focus- und Quest-Funktionen. Ein Coins-Konto bleibt geplant.
- Der Paketindex und die französische JSON-Datei liegen in der APK. Es gibt keinen externen Paketdownload. Die App bleibt offline und nutzt weiter Room-Schema 5 ohne destruktive Migration.

[Technische Dokumentation und Grenzen](docs/international.md) · [Testdetails](TESTING.md)

Der Build mit maximal zwei Workern, 90 lokale Tests und 13 Gerätetests waren erfolgreich. Lint meldete 0 Fehler und 11 Hinweise. Auf dem Nothing Phone 3a bestätigte die französische Offline-Stimme die Wiedergabe. Die 18 verglichenen Tabellen des vorhandenen Lernprofils blieben unverändert.

## 0.9.0 · 13. Dezember 2026

**Luma Quest · Phase 1**

- Der Lernpfad hat einen eigenen Quest-Bereich mit Tages- und Wochenzielen, Restzeit, Bestwerten, Erfolgen und Rängen. Eine offene Tagesquest lässt sich einmal am Tag tauschen. Der Umfang berücksichtigt vorhandene Lernstände, frühere Aktivitäten und Focus-Einstellungen.
- Die sechs Ränge reichen von Novice bis Language Legend. Jeder Rang schaltet ein selbst gezeichnetes Profilmotiv frei. Die ansteigende Kurve übernimmt alle bisherigen Lern-XP und den bisherigen Levelfortschritt. Die Spielränge sind von der GER-Auswertung getrennt.
- Combos belohnen 3, 5, 10, 15 und 25 richtige Antworten in Folge mit bis zu 15 Bonus-XP pro Lerntag. Fehler kosten keine gesammelten Punkte. Prüfungen, unbewertete freie Eingaben und Selbstkontrollen verändern die Serie nicht.
- 14 zusätzliche Erfolge ergänzen die bisherigen Abzeichen. Zwei neue SoundPool-Töne und kurze Animationen geben Rückmeldung. In den Einstellungen können einzelne Funktionen oder Luma Quest insgesamt abgeschaltet werden.
- Lernereignisse, Zieländerungen und Bonusgutschriften werden lokal in Room mit eindeutigen Belegen verarbeitet. Schema 5 ergänzt `Journey`, `Mission` und `QuestReceipt`. Die neue Regel für Vokabeln berücksichtigt auch die erste richtige Antwort nach einem Fehler.
- Die App bleibt offline. Keine neue KI, Werbung, In-App-Käufe oder zusätzlichen Berechtigungen. Die Phasen 2 bis 4 stehen in der [Roadmap](ROADMAP.md).

**Qualitätssicherung**

- Der Build mit maximal zwei Workern war erfolgreich. 83 lokale Tests und 11 Gerätetests bestanden. Lint meldete 0 Fehler und 11 Hinweise.
- Luma 0.9.0 mit Versionscode 11 wurde auf dem Nothing Phone (3a) als Update installiert. Alle 15 verglichenen Tabellen und das bisherige Level waren unverändert. Vier Quests wurden angelegt. Es gab keine Testgutschriften im echten Profil. Der Kaltstart lud den Lernstand erfolgreich. Im überprüften Zeitraum gab es keinen Luma-Absturz.
- Der [Testbericht](TESTING.md) enthält den APK-Prüfwert und die offenen manuellen Prüfungen. Die Einschätzung des Lernbedarfs ist regelbasiert. Die tatsächliche Hörbarkeit der beiden neuen Effekte und die Bedienung auf älteren Geräten sind noch manuell zu prüfen.

## 0.8.0 · 13. Dezember 2026

**Erster GER-Kursabschnitt**

- Unter Lernpfad → Englischkurs sind 30 überprüfbare Ziele für A1 bis C1 einsehbar. Der erste A1-Abschnitt umfasst vier Kapitel, zwölf Lernfelder, 72 Lernaufgaben, zwölf zusätzliche Prüfungsfragen und 48 Wörter und Wendungen. A2 bis C1 sind als Planung gekennzeichnet.
- Sechs Kompetenzbereiche bieten eigene Trainings, Lernstände und interne Tests. Zusätzlich gibt es einen A1-Einstieg und eine gemischte Übungsprüfung zum Abschnitt. Für Sprechen und Schreiben gibt es ein separates Bewertungsraster zur Selbstkontrolle. XP und Streak bestimmen keine Kompetenzstufe.
- Kurswörter lassen sich über deutsche oder englische Wortanfänge finden. Hörfragen und Kurzdiktate nutzen installierte Offline-Stimmen. Die bisherige lokale Vosk-Erkennung unterstützt die freie Eingabe. Die App hat kein neues KI-Modell und keine neue Netzwerkabhängigkeit.
- Die Grammatikbibliothek enthält jetzt 20 Themen einschließlich am, is und are. Der Dialog zum Kennenlernen berücksichtigt weitere Herkunftsangaben und kann bei „I from Germany“ die Absicht erkennen und einen separaten Grammatikhinweis geben.
- Das versionierte JSON-Paket wird vor dem Import geprüft. Die additive Room-Migration 3 → 4 führt den Kursinhalt, das indizierte Wörterbuch und das Kompetenzprofil ein. Die neue Kursrunde lässt sich getrennt von den bisherigen Übungen pausieren.
- 71 lokale Tests und 9 Gerätetests bestanden. 6.750 generierte Aufgabeninstanzen mit 250 Seeds wurden geprüft. Das Update auf dem Nothing Phone (3a) behielt die Inhalte aller zwölf geprüften Nutzertabellen bei. Kaltstart erfolgreich. Lint meldete 0 Fehler und 11 Hinweise.

Der [Testbericht](TESTING.md) enthält den APK-Prüfwert und die offenen Prüfungen. Die [Lernziele](CURRICULUM.md) und das [Kursformat](CONTENT_FORMAT.md) dokumentieren Umfang und Grenzen. Eine unabhängige sprachdidaktische Prüfung steht aus.

## 0.7.0 · 13. Dezember 2026

**Freie Dialogantworten**

- Die Gesprächsabsicht und die Grammatik werden getrennt ausgewertet. „I would have to soup“ führt beim Mittagessen zur Frage nach Brot. Beim Tippen zeigt Luma zusätzlich die Artikelkorrektur. Bei einem unveränderten Sprachvorschlag gibt es einen Hinweis auf die mögliche Verwechslung ohne Eintrag in den persönlichen Grammatikfehlern.
- Das versionierte englische JSON-Lexikon bündelt Synonyme, umgangssprachliche Ausdrücke, Kurzformen, Wortformen, typische Tippfehler, mögliche Verwechslungen und szenenspezifische Bedeutungen. Die lokal mitgelieferten Daten benötigen keine Netzwerkverbindung.
- Die Erkennung berücksichtigt die offene Frage, frühere Bestellungen, Mengen, Wünsche, Verneinungen und die Stärke der gefundenen Hinweise. Bei einer mehrdeutigen Auswahl gibt es eine Rückfrage. Ein einzelnes „I don't want soup“ bestellt weder Suppe noch automatisch ein Sandwich.
- Vosk stellt für Dialoge bis zu drei Erkennungsvorschläge bereit. Alternativen lassen sich auswählen und der Text vor dem Senden bearbeiten. Aufnahmen und Gesprächsverläufe werden weiterhin nicht dauerhaft gespeichert.
- Version 0.7.0 verwendet Versionscode 9. Room bleibt bei Schema 3. Es war keine Migration nötig.

**Qualitätssicherung**

- Der erste Testlauf deckte eine fehlerhafte Ersetzung innerhalb von „will have“ auf. Die Ersetzung für „ill have“ berücksichtigt jetzt eine Wortgrenze. Wünsche und Übersetzungen sind paarweise im Wörterbuch gespeichert.
- Der separate [Testkorpus](app/src/test/resources/intent-cases.txt) enthält 332 unterschiedliche Texte mit 64 natürlichen Bestellungen, 110 weiteren Varianten, 44 Verneinungen, 40 kontextfremden und 38 mehrdeutigen Aussagen sowie 15 Grammatik-, 14 Sprach- und 7 Schreibfehlerfällen. Weitere Tests prüfen alle bestehenden Antwortzweige der 18 Rollenspiele, sprachliche Varianten in anderen Szenen und die Gesprächshistorie.
- Alle **62 lokalen Tests** im abschließenden Build bestanden. Die Gradle-Läufe erfolgten nacheinander mit höchstens zwei Workern, 1.280 MiB Gradle-Heap und 768 MiB Test-Heap. Lint meldete im vorherigen Gesamtlauf 0 Fehler und 11 Hinweise zu Abhängigkeiten und KTX.
- **7 Gerätetests** bestanden auf dem Nothing Phone (3a), API 37. Die Oberfläche wurde mit einer grammatikalisch fehlerhaften Kaffeebestellung, einer Ablehnung, einer mehrdeutigen Eingabe und „I would have to soup“ bis zu Brot und Rechnung geprüft. Vosk erkannte mit synthetischer Sprache sowohl eine Suppenbestellung als auch „I don't want soup“ als Ablehnung. Geprüft wurden außerdem alternative Transkripte, Kaffee, eine Wortübung, Stille, Erststart und Lernpfad. Die Tests verwendeten kein Live-Mikrofon.
- Die per ADB als Update installierte APK stimmt mit `dist/Luma-0.7.0-debug.apk` überein. SHA-256 `c098e689881aca1da4f4c1065edb4e22bbb5b787a4c7f452b2423ff4e666624b`. Beim Kaltstart lud der Lernstand erfolgreich. Im geprüften Logcat-Zeitraum gab es keinen Luma-Absturz. Die zwölf Prüfsummen der Nutzerdatentabellen einschließlich Grammatik, gespeicherter Runden und Einstellungen waren unmittelbar vor und nach dem Update identisch.
- Das Verfahren bleibt auf die unterstützten Muster und die vorhandenen Gesprächswege begrenzt. Freie Bestellungen sind besonders im Café und beim Mittagessen ausgebaut. Mehrfachwünsche, ungewöhnliche Satzkonstruktionen und Spracherkennungsfehler können weiterhin zu Fehlinterpretationen führen. Die Konfidenzwerte sind Regelgewichte. Qwen ist als optionale spätere Erweiterung vorgesehen. Details stehen in der [technischen Dokumentation](docs/dialog-engine.md).

## 0.6.0 · 13. Dezember 2026

**Grammatik und Lernen**

- Der Lernpfad führt zur englischen Grammatikbibliothek mit 19 Kernthemen, 57 zweisprachigen Satzvorlagen und kurzen, aufklappbaren Erklärungen. Die Zuordnung zu A1, A2 und B1 dient der Orientierung.
- Die Offline-Prüfung kennt ausgewählte Fehler bei Konjugation, Wortfolge, Artikeln, Plural, Zeitformen, Pronomen, fehlenden Bestandteilen und Verneinungen. Rechtschreibung, Zeichensetzung und Stil werden getrennt ausgewiesen. Bekannte Varianten werden akzeptiert. Für unklare freie Sätze gibt es eine Rückmeldung ohne Fehlerpunkt.
- Bei unterstützten Grammatikfehlern lassen sich die markierte Stelle, eine mögliche Korrektur, die Regel und eine kurze Wiederholungsaufgabe direkt im Gespräch oder in der Aufgabe ansehen. Eigene Merkzettel lassen sich bearbeiten, sortieren, favorisieren und als gelernt markieren. Auf Wunsch merkt Luma eine Regel ab dem zweiten Fehler. Eine stabile Regel-ID verhindert Duplikate.
- Drei Aufgaben pro Mikrotraining, Prüfungen mit 5, 10 oder 20 Aufgaben, gemischte Runden, Themenwahl und persönliches Fehlertraining. Der Generator kombiniert sechs Aufgabenformen mit passenden Vorlagen. Ergebnisse zeigen richtige, falsche und unbewertete Antworten, Punkte, Prozent, Stärken, Fehlerhäufigkeiten nach Thema und Wiederholungsempfehlungen.
- Fälligkeit, Fehlerquote und Fehlerzahl steuern die Auswahl. Regelversuche werden pro Antwort gespeichert. Erst beim Abschluss gibt es einmalig 5 XP pro richtiger Antwort. Prüfungen zeigen Lösungen am Schluss. Im Training gibt es unmittelbares Feedback.

**Akustisches Feedback**

In 0.5.0 unterdrückte die Prüfung des Systemtonstatus auch bei aktiver Medienlautstärke die Effekte. Zudem war der Schalter standardmäßig aus und einzelne Dialogantworten hatten kein eigenes Tonereignis. SoundPool lädt jetzt eigene PCM-Töne vor und spielt sie über die Medienlautstärke. Ereignis-IDs schützen vor Wiederholungen beim Neuzeichnen. Eine Warteschlange koordiniert Effekte und die nächste Sprachausgabe. Der aufsteigende Erfolgston dauert 440 ms, der tiefere absteigende Fehlerton 420 ms. Die beiden Dateien in der APK wurden auf Dauer, Signalpegel und Tonhöhenverlauf geprüft.

Unter **Profil → Einstellungen → Töne und Feedback** stehen Schalter, Regler von 0 bis 100 % und Vorschautasten bereit. Neuinstallationen starten mit aktivierten Effekten. Auf dem Testgerät wurde nach Freigabe ausschließlich der Schalter eingeschaltet. Die App-Lautstärke blieb bei 40 %. Die Vorschauen lieferten gültige Stream-IDs und beide Töne wurden im manuellen Hörtest bestätigt.

**Speicher und Prüfung**

- Versionscode 8. Die additive Room-Migration 2 → 3 legt vier Tabellen an. Der Schemavergleich ergab 15 unveränderte Bestandstabellen. Die reguläre Lektion behält ihren eigenen Speicherplatz. Die aktuelle und letzte Grammatikrunde enthalten lokal auch schriftliche Antworten. Ein gespeicherter Zwischenschritt und die eindeutige Historien-ID schützen Fortschritt und XP vor doppelter Verbuchung.
- Der abschließende Gradle-Lauf mit maximal zwei Workern, 1.280 MiB Gradle-Heap und 768 MiB Test-Heap erstellte beide APKs. Alle **56 lokalen Tests** bestanden, keiner wurde übersprungen. Lint meldete 0 Fehler und 10 Hinweise zu Versionen und einer KTX-Empfehlung.
- Die lokalen Tests prüfen unter anderem die Migrationen ab Schema 1 und 2, Merkzettel, Pausieren und Wiederaufnahme, unklare Antworten, Regelintervalle, jede Vorlage mit zehn Namens- oder Ortsvarianten, Prüfungen und den Ton für alle acht regulären Aufgabenarten. Der erste Testaufbau für Schema 2 enthielt einen fehlerhaft maskierten Platzhalter und wurde vor dem erfolgreichen Migrationslauf korrigiert.
- Die erste Installation scheiterte am freien Speicher des Telefons. Nach Freigabe von Speicherplatz gelang das signierte ADB-Update von 0.5.0 auf 0.6.0 auf dem Nothing Phone (3a), API 37. Die vorhandene Test-APK wurde ebenfalls aktualisiert. Der Kaltstart lud 54 Lektionen, 270 Einträge und 140 Kursvorlagen. Im geprüften Logcat-Zeitraum gab es keinen Luma-Absturz.
- Acht Gerätetests bestanden. Geprüft wurden beide Tonvorschauen, Laden aller fünf Effekte, Merkzettel und Grammatiktraining mit Pause und Prüfung, Dialogkorrektur, Erststart, alle neun Lernfelder und zwei Tests der Offline-Erkennung ohne Mikrofon. Lernpfadkarten werden im Test an ihrer Öffnen-Aktion erkannt, damit die gleichnamige Anzeige einer gespeicherten Runde die Auswahl nicht verfälscht. Grammatik und Dialoge liefen mit getrennten Testprofilen. Der Gerätetest für eine neue Quick-Runde blieb wegen der belegten regulären Pause aus.
- Unmittelbar nach der Migration stimmten die Prüfsummen für Wortstände, Lernhistorie einschließlich XP, Streak, Abzeichen, Lernereignisse, gespeicherte Runde und alle weiteren Einstellungen mit dem Stand vor dem Update überein. Nach diesem Abgleich verzeichnete das Gerät vier zusätzliche Lernereignisse. Die letzten Wortänderungen lagen zwischen 05:31 und 05:32 Uhr, vor dem abschließenden Build-Update um 05:35 Uhr. Beim letzten Vergleich war keine reguläre Runde mehr offen. Der genaue Zeitpunkt des Schließens ist nicht gespeichert. XP, Historie, Streak, Abzeichen und die übrigen Einstellungen blieben unverändert. Kein älterer Stand wurde zurückgespielt.
- Die auf dem Telefon installierte APK stimmte per SHA-256 mit der bereitgestellten Datei überein. Alle acht Gerätetests bestanden auch mit der abschließenden Fassung. Der Sound-Schalter blieb ohne erneute Aktivierung eingeschaltet.
- Die Debug-APK `dist/Luma-0.6.0-debug.apk` hat die SHA-256-Prüfsumme `516ce9e16dec8037c1a1effef5e2b514b6adf45d8a1f450b6c8d71ae6d55be94`.

**Bekannte Grenzen**

Die Bibliothek behandelt jeweils eine Kernregel. Längere Themenprüfungen variieren auch Namen und Orte bei gleichem Satzmuster. Die lokale Prüfung meldet jeweils einen Befund und versteht freie Bedeutungen nur innerhalb der unterstützten Muster. Es sind Fehlbewertungen möglich. Eine externe sprachdidaktische Prüfung steht aus. Qwen ist als spätere Erweiterung über die Prüfschnittstelle vorgesehen. Beim Pausieren speichert die App den Entwurf, bei einem abrupten Prozessende zählt der letzte gesicherte Schritt. Live-Mikrofon und das Zusammenspiel mit jeder verfügbaren Offline-Stimme wurden nicht praktisch geprüft.

## 0.5.0 · 12. Dezember 2026

**Focus und Motivation**

- Versionscode 6 folgt auf 0.4.0 mit Code 5. Der normale Lernpfad bleibt erhalten. Luma Focus ist optional und verkürzt reguläre Runden auf fünf Aufgaben vor eventuellen Wiederholungen.
- Quick Learn umfasst drei Aufgaben. Standard Learn umfasst zwölf gemischte Aufgaben ohne Focus. Deep Focus erzeugt Blöcke von fünf Aufgaben ohne Zeitlimit. Richtige Antworten zählen sofort je fünf XP. Pausenhinweise sind nach 15, 25 oder 45 Minuten möglich.
- Die App zeigt richtige Lösungen, kurze passende Hinweise und auf Wunsch eine dezente Animation. SoundPool lädt fünf selbst erzeugte WAV-Dateien vor. Lautstärke, Haptik und Erfolgstöne sind einstellbar. Ereigniskennungen verhindern Wiederholungen beim Neuzeichnen.
- Tages- und Wochenquests, Kalender, optionale Wochenziele, Rekorde, thematische Abzeichen, Meisterschaftsstufen und freiwillige Bonusaufgaben ergänzen die Statistik. Nach drei Tagen ohne Abschluss sind drei Auffrischungsaufgaben und höchstens einmal in sieben Tagen zehn Extra-XP möglich.
- Der Streak berücksichtigt künftig auch abgeschlossene Trainings, Kurzrunden und Dialoge. In Deep Focus gilt die erste geprüfte Aufgabe. Optional lässt sich ein einzelner Fehltag pro sieben Tagen überbrücken. Frühere Lernstände werden nicht rückwirkend umgerechnet.
- Die acht Interessengebiete beeinflussen gemischte Übungen und die Reihenfolge der Dialoge. Der Kurs hat nun neun Lernfelder, 54 Lektionen, 270 Einträge, 140 Vorlagen und 18 Rollenspiele. Bisherige IDs bleiben erhalten.
- Optionale lokale Benachrichtigungen verwenden AlarmManager mit Wochentagen und Ruhezeit. Kein Netzwerkzugriff, kein dauerhafter Hintergrundprozess. Die Benachrichtigungsberechtigung wird erst beim Einschalten angefragt.

**Daten und Build**

Die Migration 1 → 2 ergänzt ausschließlich die Tabellen `FocusSettings`, `SavedRound` und `StudyEvent`. Es gibt keinen destruktiven Fallback. Ein gespeicherter Platz enthält die generierten Aufgaben und Antwortbewertungen, keine Aufnahmen, Eingabetexte oder Dialogverläufe. Bei Deep Focus fasst die App abgeschlossene Blöcke als Zähler zusammen. Die offene Runde liegt auf dem Lernpfad zum Fortsetzen oder zum bewussten Neustart bereit.

Gradle ist auf zwei Worker begrenzt, parallele Projekt-Builds und der dauerhafte Daemon sind deaktiviert. Die Prüfläufe nutzten einen Worker, einen 1.280-MiB-Heap für Gradle und einen 768-MiB-Heap für Tests. Es wurden keine fremden Programme beendet und keine systemweiten Einstellungen geändert.

**Prüfprotokoll**

- Der Vorabvergleich der beiden exportierten Schemata ergab zwölf unveränderte Bestandstabellen. Die ersten Domänentests mit 31, dann 32 und schließlich 33 Tests bestanden. Alle fünf unterschiedlichen lokalen WAV-Dateien haben 24 kHz, Mono, 16 Bit, weiche Ränder und eine Dauer zwischen 335 und 525 ms.
- Beim ersten Datenbanktest kompilierte der Aufruf von `use` für die Room-Instanz nicht. Der Test schließt die Datenbank nun in `finally`. Der Folgelauf für Migration, Erststart und Wiederaufnahme war erfolgreich.
- Im ersten Gesamtlauf bestanden 44 von 46 lokalen Tests. Die Statistikprüfung fand denselben XP-Wert zweimal. Sie ordnet die Wochenbilanz nun ihrer Überschrift zu. Der Focus-Test wartete auf eine neue Runde, obwohl die Testumgebung bereits einen gespeicherten Stand enthalten konnte. Er prüft nun auch die Bestätigung vor dem Ersetzen.

- Der abschließende Gradle-Lauf mit `assembleDebugAndroidTest testDebugUnitTest lintDebug assembleDebug` bestand mit **47 lokalen Tests**, ohne Fehler und ohne übersprungene Tests. Android Lint meldete 0 Fehler und 10 Hinweise zu Abhängigkeitsversionen und einer KTX-Empfehlung. Die generativen Regressionstests decken alle 54 Lektionen ab. Der Test mit 24 Seeds allein erzeugt 9.072 Aufgaben. Die Dialogtests prüfen alle Wege der 18 Rollenspiele.
- Die UI-Prüfung deckt den Schutz vor versehentlichem Überschreiben, Pausieren und Fortsetzen, den Focus-Schalter, den 25-Minuten-Wert und sechs geprüfte Deep-Focus-Aufgaben über die Blockgrenze hinweg ab. Der Alarmtest prüft in Robolectric fehlende und erteilte Berechtigung, einmalige Planung, Ruhezeit und Abschalten. Der deterministische Zeitplantest deckt auch Wochentage und verspätete Zustellung ab.
- Die APK wurde als signiertes Update auf dem Nothing Phone (3a), API 37, eingespielt. Alle **sieben Gerätetests** bestanden. Geprüft wurden Erststart mit separater Datenbank, alle neun Lernfelder mit je einer geöffneten Lektion, Dialogkorrektur, Pausieren und Fortsetzen einer unbeantworteten Quick-Runde, Laden und stumme Wiedergabe der fünf Effekte sowie die lokale Spracherkennung mit synthetischen Beispielen und Stille. Die Test-App bleibt separat installiert. Es gab keine Deinstallation und kein Löschen von App-Daten.
- Nach dem Kaltstart öffnete Room Schema 2 mit 54 Lektionen, 270 Einträgen und 140 Vorlagen. Der SHA-256-Vergleich der Wortstände, Lernhistorie, XP, Streaks und Abzeichen vor und nach dem Update war identisch. Logcat zeigte im Testzeitraum keinen neuen Luma-Absturz. Die Gerätediagnosen enthielten HWUI- und Vibrator-HAL-Meldungen sowie eine fehlgeschlagene Systemressourcenabfrage bei der Codec2-Initialisierung. Der SoundPool-Test erhielt für alle fünf Dateien gültige Stream-IDs.
- Die Debug-APK `dist/Luma-0.5.0-debug.apk` hat die SHA-256-Prüfsumme `852634be42109767ba13a4da444b342e54770bdbe11bc608af7be66f350f8242`.

**Grenzen der Prüfung**

Die akustische Wirkung, reale Vibration, Live-Mikrofon und die zeitliche Abstimmung mit einer hörbaren Offline-Stimme wurden nicht praktisch beurteilt. Auf dem Nutzergerät wurden keine neuen Rechte erteilt. Es gab keinen Echtzeit-Langzeittest der drei Pausenintervalle und keine reale Zustellung einer Erinnerung bei gesperrtem Telefon oder nach einem Systemneustart. Die gespeicherte Runde und die Wiederherstellung nach erneutem Öffnen der Datenbank wurden automatisiert geprüft. Eine im Vordergrund laufende Nutzerlektion wurde auf dem Telefon nicht absichtlich durch Prozessabbruch unterbrochen. Nur eine Übungsrunde ist gleichzeitig speicherbar. Ungeprüfte Antworten und die Verläufe der Rollenspiele bleiben flüchtig. Die Wochenzeit basiert auf erfassten Übungsabschnitten und abgeschlossenen Dialogen und ist keine sekundengenaue Messung der Aufmerksamkeit.

## 0.4.0 · 12. Dezember 2026

### Absturz beim Wechsel zwischen Lernfeldern

Auf dem Nothing Phone (3a), Android API 37, enthielt der Absturzpuffer fünf gleichartige Fehler der Version 0.3.0. Der Hauptthread brach mit `ArrayIndexOutOfBoundsException` in `System.arraycopy`, `MutableVector.add`, `LayoutNode.insertAt` und `UiApplier.insertBottomUp` ab. Beim Einfügen stand der Quellindex 17 außerhalb des Arrays der Länge 16. Der [vollständige Stacktrace eines dieser Abstürze](docs/stacktrace-0.3.0.txt) enthält den Compose-Recomposer und den Android-Frame-Callback.

Im Lernpfad erzeugte eine Schleife eine Überschrift direkt im Elternlayout und übersprang den Rest für geschlossene Felder mit `return@forEach`. Beim Wechsel des aufgeklappten Felds entfiel damit ein variabler Teil des gemeinsamen Layouts an einer Stelle und kam an anderer Stelle hinzu. Compose geriet beim Aktualisieren der Positionen aus dem Takt. Der [Gerätetest mit 0.3.0](docs/reproduktion-0.3.0.txt) scheiterte beim ersten Wechsel zu `de-en-u1` und meldete beim Freigeben der beschädigten Komposition einen weiteren ungültigen Index in `SlotWriter.moveSlotGapTo`.

Die Korrektur kapselt jedes Lernfeld in einer eigenen, mit der stabilen Feld-ID gekennzeichneten Spalte. Die Überschrift bleibt an ihrer Position. Nur die Kinder innerhalb dieser Spalte werden ein- oder ausgeblendet. In einem Zwischenbuild wurde allein dieser Teil des Produktcodes geändert. Derselbe Gerätetest durchlief danach alle acht Felder, prüfte die sechs Lektionstitel pro Feld und öffnete jeweils die erste Lektion. Damit ist der Auslöser auf Ebene der App eingegrenzt. Welcher interne Compiler- oder Laufzeitschritt den inkonsistenten Compose-Zustand erzeugt, wurde nicht separat nachgewiesen.

### Lernstand und Inhalte

- Die Oberfläche schaltet die Felder über lokalen Compose-Zustand um. Beim Aufklappen selbst wird weder eine Room-Abfrage noch die Erzeugung einer Sitzung ausgelöst. Die Navigation übergibt die Lektions-ID. Die App liest die sortierten Lektionen, Vokabeln und Vorlagen in einer Transaktion und beobachtet Lernstände separat über Flow.
- Schema 1 und bestehende Kennungen bleiben erhalten. Die Tabellen haben logische ID-Bezüge, die im Kurskatalog geprüft werden. Der Katalog wird per Upsert aktualisiert. Der Filter für ungültige Lektionen arbeitet nur im Arbeitsspeicher.
- Bei fehlenden, leeren oder mehrfach vorhandenen Antworten, zu wenigen unterschiedlichen Auswahlmöglichkeiten, ungültigen Platzhaltern oder fehlenden Satzmustern überspringt Luma die betroffene Lektion. Das Lernfeld zeigt einen Hinweis. Auch ein leerer Kurs und eine ungültige Lektionsauswahl haben eigene Ansichten.
- Der ViewModel-Status verhindert doppeltes Absenden während der Auswertung. Der Dialog wird im Hintergrund ausgewertet. Erst ein abgeschlossenes Gespräch erzeugt einen Eintrag in der Historie. Wortfortschritte und Streak bleiben davon unberührt.

### Dialoge

Die Texteingabe verarbeitet eigene Sätze mit Anreden, Höflichkeitsformen, Kurzformen, Synonymen und Bestellmustern. Die aktuelle Frage grenzt die möglichen Absichten ein. Mehrdeutige oder unbekannte Antworten bleiben beim selben Schritt. Bei ausgewählten Grammatikmustern gibt es konkrete Hinweise. Die Beispiele erscheinen auf Wunsch. Alle 76 Fragen und Gesprächsimpulse sowie 152 Reaktionen haben deutsche Übersetzungen.

Die Stufen steuern die anfänglichen Hilfen und die Toleranz für Tippfehler. Sie gelten für die laufende App-Sitzung. Es handelt sich um geführte Rollenspiele mit regelbasierter Auswertung. Die Erkennung deckt weder beliebige Gesprächsinhalte noch eine vollständige Grammatikprüfung ab. Kurze Wörter werden bei der Schreibprüfung bewusst strenger behandelt. Der Sprachdecoder verwendet einen begrenzten Szenenwortschatz. Die Modell-Schnittstelle ist für spätere lokale Inferenz oder einen optionalen Ollama-Adapter vorbereitet. Es wurde kein Modell für Textgenerierung installiert und kein Netzwerkzugriff hinzugefügt.

### Geänderte Dateien seit 0.3.0

| Bereich | Dateien |
| --- | --- |
| Version, Ressourcen und Testabhängigkeiten | `app/build.gradle.kts`, `app/src/main/AndroidManifest.xml`, `app/src/main/res/values/strings.xml` |
| Navigation, Lernpfad und Eingabe | `ui/PathScreens.kt`, `ui/LearningViewModel.kt`, `ui/LumaApp.kt`, `ui/DialogueScreens.kt`, `ui/Speaking.kt` |
| Katalog und Dialoglogik | `domain/ExerciseEngine.kt`, `domain/Frames.kt`, `domain/Conversation.kt`, `domain/DialogueEngine.kt`, `data/Dialogues.kt` |
| Lokale Tests | `AppTest.kt`, `FirstStartTest.kt`, `EngineTest.kt`, `DialogueTest.kt` |
| Gerätetests | `PathDeviceTest.kt`, `DialogueDeviceTest.kt` |
| Dokumentation | `README.md`, `ROADMAP.md`, `CHANGELOG.md`, Stacktraces und Bildschirmansichten in `docs/` |

### Prüfung

**Fehlgeschlagene Vorläufe**

- Der Navigationstest auf dem unveränderten Stand 0.3.0 reproduzierte den Prozessabbruch beim Wechsel zu „Unterwegs in der Stadt“. Nach der isolierten Listenkorrektur war dieser Test erfolgreich.
- Ein früherer Compose-Test verglich eine in Großbuchstaben dargestellte Fortschrittsanzeige unter Beachtung der Großschreibung. Andere Tests erwarteten stets die Einführung, obwohl die native Robolectric-Umgebung bereits ein eingerichtetes Profil bereitstellen konnte. Nach einem weiteren fehlgeschlagenen Versuch mit einer Testregel prüfen die Navigationstests den tatsächlich geladenen Startzustand. Die separate Erststartprüfung verlangt weiterhin eine leere Datenbank und die Einführung.
- Der erste Offline-Build der neuen Test-APK fand nicht alle AndroidX-Testabhängigkeiten im lokalen Cache. Gradle lud die fehlenden Bibliotheken für den Build nach. Die App bleibt offline.
- Im ersten erfolgreichen Gerätelauf von 0.4.0 protokollierte das Nothing-System bei der Abfrage des App-Namens eine abgefangene `Resources.NotFoundException` für die ID 0. Die Manifest-Beschriftung verweist jetzt auf `@string/app_name`. AndroidX Test meldete außerdem einen abgefangenen `NoSuchMethodError` beim Aktivieren von Tracing. Der Debug-Build bindet dafür Tracing 1.1.0 mit der benötigten Methode ein.

**Umfang der Regressionstests**

- Der neue Test erzeugt für alle 48 Lektionen über 24 Zufallswerte jeweils sieben Aufgaben. Das ergibt 8.064 Aufgaben inklusive Hör-, Text- und Sprechvarianten. Weitere Tests prüfen Lücken, Auswahlmöglichkeiten, Zuordnungen, Wiederholungen und die Behandlung beschädigter Kataloge.
- Der Dialogtest spielt sämtliche Verzweigungen der 16 Szenen durch. Weitere Fälle decken die vier gewünschten Kaffee- und Teesätze, andere Bestellmuster, Mehrdeutigkeit, Verneinung, Schreibfehler, Grammatikhinweise, Stufen, Übersetzungen sowie eine ungültige Modellausgabe mit Test-Dummy ab.
- Die lokalen Room-Tests öffnen persistierte Daten erneut, übernehmen den vorherigen Kurs mit acht Lektionen und prüfen doppelte Abschlüsse. Auf dem Telefon vergleicht ein SHA-256-Wert die sortierten Wortstände, den Verlauf, den Streak, die Abzeichen und die XP über mehrere Prozessstarts hinweg. Die Tests erzeugen keine zusätzlichen XP im echten Nutzerprofil.
- Audio wurde mit synthetischen Aufnahmen und Stille geprüft. Eine Live-Aufnahme mit Mikrofon, eine Bewertung unterschiedlicher Akzente, ein Test auf einem zweiten Gerät mit Android 10 und eine Sprachmodell-Inferenz wurden nicht durchgeführt. Für künftige Validierung und Erweiterungen siehe [Roadmap](ROADMAP.md).

**Ergebnisse**

- Gradle meldete für `assembleDebug assembleDebugAndroidTest testDebugUnitTest lintDebug` einen erfolgreichen Build. Lint meldete 0 Fehler und 10 Warnungen zu Bibliotheksversionen und einer KTX-Empfehlung.
- Der vollständige lokale Testlauf für die Debug-APK bestand mit 36 Tests ohne Fehler oder ausgelassene Tests. Auch der erneute Lauf mit den korrigierten Ressourcen und der Tracing-Abhängigkeit bestand alle 36 Tests.
- Die auf dem Nothing Phone installierte Version 0.4.0 bestand alle fünf Android-Tests. Der Gerätetest öffnete alle acht Felder und die jeweils erste Lektion. Der Dialogtest wechselte auf „Schwer“, blendete die Übersetzung ein, korrigierte einen Grammatikfehler und erreichte mit „Hi! May I get a cup of coffee, please?“ die Frage nach Milch. Er brach die Runde ohne Speicherung ab. Die Erststartprüfung verwendete eine separate Datenbank. Beide Sprachtests verwendeten synthetische Eingaben.
- Nach dem Update und beim Kaltstart lud Room das bestehende Schema 1 mit 48 Lektionen, 240 Einträgen und 128 Vorlagen. Die Prüfsumme des Lernstands entsprach derjenigen vor der Reparatur. Im geprüften Zeitfenster nach dem Update gab es keine neuen Abstürze von Luma. Android meldete zusätzlich HWUI- und Vibrator-HAL-Diagnosen ohne erkennbaren Funktionsausfall.
- Die finale Debug-APK trägt Versionscode 5. Ihre SHA-256-Prüfsumme ist `61605445d2f82c6230b7a391ec14ee4102fbb447dc4b0baf253985f68f0fc393`. Sie nutzt dasselbe Signaturzertifikat wie das bisherige Paket. Die Test-APK ist separat und bleibt auf dem Gerät. Bei diesem Stabilitätsupdate wurden weder `adb uninstall` noch `pm clear` ausgeführt.
- Beim erneuten Deployment nach den zwei Logcat-Korrekturen war das Telefon nicht mehr per USB oder ADB erreichbar. Die installierte und die abschließend gebaute Fassung heißen beide 0.4.0. Nur die finale Datei enthält den Wechsel auf die App-Namensressource und das aktualisierte AndroidX Tracing. Paketprüfung und lokale Tests bestätigen die Änderungen. Ob die beiden abgefangenen Android-Meldungen auf dem Telefon ausbleiben, ist noch offen.

## 0.3.0

Acht Lernfelder mit 48 Lektionen, 16 geführten Rollenspielen und einer getrennten Auswertung der Dialoge. Beim Wechsel der Felder trat der oben dokumentierte Fehler auf.

## 0.2.0

Lokale Spracherkennung mit Vosk und alternative Texteingabe.

## 0.1.1

Korrektur der Android-spezifischen Vorlagenprüfung beim [Erststart](docs/startfehler-0.1.1.md).
