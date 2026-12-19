# Tests für Luma

## 0.18.0 · GitHub-Updates · 19. Dezember 2026

Alle 160 lokalen Tests in 44 Klassen bestanden ohne Überspringen. Darunter sind acht Tests für die Release-Auswahl, Kanalgrenzen, Zertifikatsprüfung, Dateigröße, Prüfsummen, Fortschritt, Cache und Abbruch sowie zwei Compose-Tests mit simulierten Netzwerkantworten. Sie prüfen die asynchrone Startsuche, manuelle Suche, Anzeige der Versionshinweise, Zustimmung zum Download, Offline-Verhalten und gespeicherte Kanalwahl. Die zusammengeführten Android-Manifeste wurden verglichen. Nur die reguläre App enthält die Installationsberechtigung und den nicht exportierten Update-Provider.

Der Offline-Build mit JDK 17 und höchstens zwei Workern erzeugte die reguläre Debug-APK und die Test-APK. `aapt` meldete `de.luma`, Code 21 und Version 0.18.0. `apksigner verify` bestätigte die v2-Signatur und dasselbe Zertifikat wie bei der bisherigen lokalen Debug-APK 0.17.0. SHA-256 der neuen APK ist `66041264d0366868f0c85c0b821a7ec7a3e24552fc9a0a61076641d07ffdd42d`.

Ein zusätzlicher lokaler Durchlauf verwendete die 111.046.354 Bytes der neuen APK mit synthetischen Release-Metadaten. Die Auswahl bot Code 21 über 20 an und ignorierte ihn über 21. Der Prüfer bestätigte Größe und SHA-256. Der Fortschritt erreichte 100 Prozent. Die mit `apksigner` ausgelesenen Zertifikatswerte beider Debug-Versionen bestanden den Identitätsvergleich. Der Wert eines abweichenden Testschlüssels wurde abgewiesen.

Der Workflow wurde als YAML eingelesen. Das Signierskript richtete eine lokale Testkopie der APK 0.17.0 aus, signierte sie mit einem kurzlebigen Testschlüssel und prüfte das Ergebnis mit `apksigner` und `zipalign`. Das ist kein produktiver Release-Schlüssel. Keine Veröffentlichung und kein Lauf auf einem GitHub-Runner.

Nach dem lokalen Testlauf wurde 0.18.0 über ADB auf dem Nothing Phone 3a als Update von 0.17.0 installiert. Die Paketkennung, App-ID und das Erstinstallationsdatum blieben gleich. Luma öffnete den Lernpfad. Unter App-Updates wurde `ChaosMax333/Luma` gespeichert. Stable und die automatische Startsuche waren aktiv. Die manuelle Suche meldete „Kein neueres Update für diesen Kanal verfügbar.“ Die öffentliche API lieferte zum selben Zeitpunkt null Releases. Gradle erzeugte für Debug und Release die erwartete Quellenangabe.

Der automatisierte Gerätetest wurde kompiliert. Die Installation eines veröffentlichten GitHub-Releases einschließlich Android-Freigabe, Paketinstaller und Vergleich des Lernstands nach dem In-App-Update steht noch aus. [Ablauf und Abnahme](docs/updates.md)

## Schnellere Sprachprüfung in Luma Core Lab · 16. Dezember 2026

Der erste Gradle-Lauf kam vor der Pause bis zur Testausführung. Gewertet wurde der vollständig wiederholte Offline-Lauf mit JDK 17 und zwei Workern. Alle 150 Lab-Tests in 42 Klassen bestanden. Zwei neue Tests halten die Zusatzprüfung künstlich zurück und prüfen die vorzeitige Anzeige vorhandener Hinweise sowie das Ausbleiben einer vorzeitigen Entwarnung. Robolectric protokollierte im ersten vollständigen Lauf eine SQLite-CloseGuard-Warnung während CourseStorageTest. Der Ursprung der nicht geschlossenen Testressource ist ungeklärt.

Auf dem Nothing Phone 3a bestanden die drei gezielten Tests im ersten gemeinsamen Lauf in 85,369 Sekunden. Die Messwerte stehen im [Messprotokoll](luma-grammar-core/PERFORMANCE_REPORT.md). Der Testaufbau verwendet synthetische Sätze und flüchtige Lerndaten.

- CorePracticeTest setzt die Bewertung im Testzustand. Er prüft die freigegebene Schaltfläche „Weiter“, den Aufgabenwechsel vor dem ersten Ergebnis, zwei verschiedene Hinweise und das Verschwinden des alten Hinweises. Die Messung beginnt nach der Eingabe. Sie enthält weder die echte Antwortbewertung noch einen physischen Tastendruck.
- CoreStudioUiTest kontrolliert die Übernahme eines Vorschlags im Eingabefeld und im Entwurf. Das vorhandene englische Paket blieb installiert. Das Entfernen eines anfangs fehlenden englischen Pakets wird nur bei einem entsprechenden Ausgangszustand ausgeführt.
- CoreLabTest prüft bei englischen und französischen Sätzen die Regelkennungen und die Korrekturen. Er misst die Vorbereitung getrennt von den Prüfungen nach dem Laden. Fehlende Pakete werden für den Test vorübergehend eingerichtet.

Die Gerätemessungen decken weder die Mikrofonfunktion noch alle Trainingsbildschirme ab. Die Prüfung verändert keine Kursinhalte. Das Verfahren zur sprachlichen Freigabe und die bisherigen redaktionellen Befunde bleiben unverändert.

### Zweites Lab-Update mit Abbruchtest

Die beiden Lab-Pakete wurden über `adb install -r` aktualisiert. Die SHA-256-Werte auf dem Telefon stimmen mit den lokalen APKs überein. Das reguläre Paket hat weiterhin die unten dokumentierte Prüfsumme. Die englischen und französischen Hauptregeln bestanden die erneute XSD-Prüfung. Ihre SHA-256-Werte entsprechen dem bisherigen Paketindex. Die gespeicherten 120 Gerätefälle wurden erneut mit den zugehörigen JVM-Protokollen verglichen. Es gab keine Abweichungen bei den geprüften Merkmalen.

| Paket | SHA-256 nach dem Lab-Update |
| --- | --- |
| de.luma.corelab | `48ca88e70e132bea8789809a79ba30b0d28704284a365006843a36794e0ae937` |
| de.luma.corelab.test | `5acd5a8d16474cc69ee47ed04d58156257a91569f075a0c53721099e90aec928` |

## Grammar Core · 16. Dezember 2026

- Regulärer Build von Luma 0.17.0 mit 148 bestandenen lokalen Tests in 42 Testklassen. Die reguläre APK enthält keine LanguageTool-Regelmodule. Die installierte Version auf dem Nothing Phone behielt die Prüfsumme der bisherigen 0.17.0. Kein Update der regulären App, keine Datenbankänderung.
- Für die Android-Bibliothek bestanden drei JUnit-Tests zu Regeloptionen und Integrität sowie vier Python-Tests zur XML-Verarbeitung und zu uneindeutigen Lizenzangaben. Ein nativer Linux-Test prüfte den Hunspell-Dateileser mit anonymem Speicher sowie Größen- und Zeilengrenzen. Die Hauptregeln aller 13 geprüften Sprachen bestanden die XSD-Prüfung. Das lokale [Vergleichsprotokoll](luma-grammar-core/PERFORMANCE_REPORT.md) enthält den Gerätevergleich und den davon getrennten JVM-Korpuslauf.
- Die erste Lab-Suite meldete 27 Tests ohne Fehler, davon 23 ausgeführt und vier wegen ihrer Voraussetzungen übersprungen. Für AudioFeedbackDeviceTest, FocusDeviceTest und PathDeviceTest fehlte das eingerichtete Profil. Für die explizite USB-Serverprobe war kein lokaler Server aktiviert. Die übrigen Tests umfassten unter anderem Erststart, Academy, Dialog, Grammatikqualität, Safe, Quest und die Einwilligung im Studio. Es gab keinen Test mit einem importierten Nutzerprofil.
- CoreStudioUiTest verwendet eine In-Memory-Datenbank. Fehlende englische Pakete installiert der Test über die Oberfläche und entfernt sie anschließend wieder. Dann prüft er, ob Luma wieder die eigenen Regeln verwendet. Bereits vorhandene Pakete lässt er installiert. Der Test kontrolliert zusätzlich, dass die Serveradresse leer und der XP-Stand bei null bleibt.
- Bei einer früheren Wiederholung blieb der Entwurf nach dem simulierten Tippen unverändert. Die Ursache blieb offen. Der überarbeitete Test löst die Compose-Aktion der sichtbaren, aktiven Schaltfläche aus und kontrolliert danach das Eingabefeld sowie den Entwurf im ViewModel. Damit prüft er die Schaltflächenaktion. Physische Touch-Koordinaten sind nicht abgedeckt.
- [Build und Gerätetests reproduzieren](luma-grammar-core/PORTING_GUIDE.md). JDK 17, Android SDK 35, höchstens zwei Gradle-Worker. Die lokale SDK-Installation meldete fehlende Platform-Tools. Die Gerätetests verwendeten das vorhandene System-ADB. Die JNI-Debugbibliothek konnte vom Build nicht verkleinert werden. Eine öffentliche Binärfreigabe steht aus.

### Installationsnachweis vor der Beschleunigung

Am 16. Dezember wurden ausschließlich die Paketdateien auf dem Gerät mit den lokalen Builds verglichen. Alle vier SHA-256-Werte stimmten überein. Die reguläre Installation wurde gegen die unveränderte APK in dist geprüft. Die anderen Pakete sind getrennte lokale Testinstallationen.

| Paket | SHA-256 der installierten APK |
| --- | --- |
| de.luma | `13c17f3c50ebd8f8d003e9b845ccfc957a626f89dfb0d5f8be24440bca5d094d` |
| de.luma.corelab | `c529c6efc72bdc3efad824f9fd4335ac22408aee2ac0bc8cfb3c6795805e70ac` |
| de.luma.corelab.test | `cf9f722aa38293872ed1016ac76aa7b770dab62363dee1847fdafc1a51175c0c` |
| de.luma.grammar.probe | `6285c7fad86402ccee54f0d99e8bc30945bf6209da2e077c8fbaae81d83d18fd` |

### Wiederholung auf dem Nothing Phone 3a

Der erste Lauf des überarbeiteten UI-Tests fand bei gesperrtem Bildschirm keine aktive Compose-Oberfläche. Nach dem Entsperren bestand CoreStudioUiTest auf demselben installierten Build in 24,262 Sekunden. Die Korrektur von „I have a apple.“ zu „I have an apple.“ war im Eingabefeld und im ViewModel vorhanden.

Die erneute Ausführung von CoreStudioUiTest im gemeinsamen Lauf war ebenfalls erfolgreich. Während des anschließenden CoreLabTest brach ADB ab. Der gemeinsame Lauf zählt deshalb nicht als abgeschlossene Suite. Nach der Wiederverbindung bestand der separat gestartete CoreLabTest in 43,025 Sekunden. Die lokale Prüfung meldete EN_A_VS_AN für Englisch und ACCORD_R_PERS_VERBE für Französisch. Bei beiden Treffern änderte der erste Korrekturvorschlag den Ausgangstext. Beide Studio-Tests liegen damit auf dem installierten Build jeweils als vollständiger Einzellauf vor.

Die vorhandenen Ergebnisdateien für 120 Gerätefälle und 11.072 Korpustexte wurden erneut verglichen. Die geprüften Merkmale stimmten in beiden Vergleichen vollständig überein. Die vier Python-Tests und der native Lesertest bestanden ebenfalls.

## 0.15.0 · Französische Lernfelder · 15. Dezember 2026

### Prüfungen und Daten

Der Offline-Build läuft mit `./gradlew --offline --max-workers=2 assembleDebug assembleDebugAndroidTest testDebugUnitTest lintDebug --continue`. Die Tests `FrenchFieldTest`, `FrenchExpansionTest` und `FrenchTest` verwenden den eingebetteten Kurs. Der [Fachkatalog für Excel](dist/Luma-0.15.0-French-Review.xlsx) und der [TSV-Export](dist/Luma-0.15.0-French-Review.tsv) enthalten 1.906 Prüfzeilen mit 16 Spalten. Alle Zellen der Excel-Tabelle wurden gegen den TSV-Export verglichen. `python3 tools/french_review.py` erzeugt die TSV-Datei erneut.

- Die Lektionstests erzeugen 864 einzelne Feldrunden mit 16.848 Aufgaben und 1.440 weitere A1-Runden mit 25.920 Aufgaben. Die erste Stichprobe verwendet 27 Felder, je vier Schritte und acht Längen. Die zweite kombiniert alle 30 Themen, vier Stufen, sechs Längen und Audio an oder aus. Zusammen sind das 2.304 Runden mit 42.768 Aufgaben. Die Zahlen beziehen sich auf Testdurchläufe. Derselbe Inhalt kann in unterschiedlichen Runden erscheinen.
- Die Prüfung vergleicht normalisierte Fingerabdrücke innerhalb jeder Runde. Sie kontrolliert Stufen, Zuordnung der Kerngruppen, Lösungsschlüssel, falsche Optionen, deaktivierte Hörübungen und die Herkunft der Satzpaare. Weitere Tests öffnen alle 27 Feldprüfungen mit und ohne Höranteil. Sie prüfen die unveränderte Wiederaufnahme jeder Karte, die Zahl der Wortfragen, unterschiedliche Fortschrittskennungen und die volle Punktzahl bei korrekten Lösungen.
- `FrenchFieldTest` prüft für jedes neue Lernfeld eine zusätzlich vorgegebene Übersetzung. Die übrigen Übersetzungen wurden gegen ihre hinterlegten Paare und auf Konsistenz geprüft. Das ist keine unabhängige fachliche Freigabe. Die Grammatikprüfung hatte in „Le pantalon vous va ?“ das Objektpronomen als Subjekt interpretiert. Tests prüfen den korrekten Satz und das fehlerhafte „Vous va à Paris.“.
- Alle 40 neuen Szenen werden mit beiden Folgefragen und mit Zustimmung und Ablehnung durchlaufen. Varianten aus der Phrasenliste müssen zur vorgesehenen Antwort passen. Unbekannte Aussagen bleiben unbewertet.
- Der Upgrade-Test importiert das alte französische Paket aus `app/src/test/resources/courses/de-fr-v1.json`. Er speichert vor dem Wechsel eine pausierte Kursrunde und Wortfortschritt. Anschließend prüft er das erneute Öffnen, den Speicherpunkt einer Feldlektion, doppelte Abschlussaufrufe, die Fortsetzung einer Prüfung, das gespeicherte Teilergebnis und die Trennung von Englisch und Französisch.

### APK und Gerät

Die signierte [Debug-APK](dist/Luma-0.15.0-debug.apk) hat die SHA-256-Prüfsumme `43f4fe0ff704dcfbd97c13174974687488761b49e859beebccbafd1d603f8d44`. Der Vergleich mit dem Projekt bestätigte die 32 französischen A1-Dateien, den Sprachindex und das neue Kurspaket. Alle 26 früheren Wortlisten und ihre Themenbeschreibungen blieben erhalten. Gegenüber 0.14.0 waren die 42 verglichenen englischen Kursdateien, Assets und Tonsignale unverändert.

Das Nothing Phone 3a (A059, API 37) erhielt das Update von 0.14.0 auf 0.15.0 (Code 18) mit `adb install -r`. Der Hash der installierten APK war identisch. Beim anschließenden Kaltstart meldete Luma den Lernstand aus Room-Schema 5. SQLite meldete eine intakte Datenbank. Die Prüfsummen der Nutzerdaten in 18 Tabellen stimmten unmittelbar vor und nach dem Update überein. Ausgenommen waren die aus dem Paket wiederherstellbaren französischen Kurs-, Feld- und Wörterbuchinhalte. Die Geräteprüfungen arbeiteten ohne Mikrofonaufnahme. Die neuen Lernversuche wurden in einer separaten In-Memory-Datenbank durchgeführt.

### Testergebnisse

Alle 130 lokalen Tests bestanden ohne Überspringen. Der vollständige Gradle-Lauf dauerte 12 Minuten und 58 Sekunden. Nach der präzisierten Dialogprüfung wurde die Test-APK in einem weiteren Lauf neu gebaut. Beide Builds liefen offline mit maximal zwei Workern. Android Lint meldete keine Fehler und die beiden bestehenden Hinweise zu Gson und `String.toUri`. Der englische Prüfexport blieb bytegleich. Die 1.200 Wortpaare und 2.400 Satzpaare aus dem französischen Gradle-Test stimmen mit dem Fachkatalog überein.

Im ersten Gerätelauf bestanden 20 von 21 Tests, darunter das Öffnen aller 27 Felder, eine Standardlektion und die Lernfeldprüfung für Farben. Der Restauranttest scheiterte bei der Prüfung der verneinten Suppenbestellung. Zwei isolierte Wiederholungen mit unverändertem App- und Testcode bestanden. Die genaue Ursache des ersten Fehlschlags ließ sich nicht reproduzieren. Die frühere Wartebedingung prüfte die bereits sichtbare Dialogseite. Der angepasste Test kontrolliert zusätzlich Eingabetext, Sendebereitschaft, tatsächlichen Zustandswechsel, Rückfrage und das Ausbleiben einer Bestellung.

Der abschließende Gerätelauf bestand alle 21 Tests in 111,497 Sekunden. Die verneinte Bestellung führte zur Rückfrage und zu keinem Eintrag im Gespräch. Die anschließende Bestellung wurde angenommen. Der Kaltstart dauerte 584 ms laut ADB. Im Crash-Protokoll gab es keinen Eintrag für Luma. Beim erneuten Vergleich waren alle 18 Prüfsummen der Nutzerdaten weiterhin identisch.

## 0.14.0 · Französisch A1 · 14. Dezember 2026

### Prüfverfahren

`./gradlew --offline --max-workers=2 assembleDebug assembleDebugAndroidTest testDebugUnitTest lintDebug --continue` baut die beiden APKs und prüft das Projekt. Der Inhaltsabgleich schreibt `app/build/reports/grammar/french-review.tsv`. Für eine erneute gezielte Prüfung dienen `testDebugUnitTest --tests 'de.luma.French*' --rerun-tasks` und auf Android die Klasse `de.luma.FrenchDeviceTest`.

- `FrenchExpansionTest` vergleicht die normalisierten Lernformen und Grundformen, beide Beispiele jedes Eintrags, die Formenliste, die Lückenlösungen und die zulässigen Varianten. Im ersten Durchlauf fiel die doppelte Lernform „neuf“ als Zahl und Adjektiv auf. Das Adjektiv wurde durch „imperméable“ ersetzt. „Un livre“ und „une livre de fraises“ sind feste Gegenbeispiele für eine pauschale Genuskorrektur.
- Die Lektionstests kombinieren 26 Themen, vier Stufen, sechs Aufgabenanzahlen und zwei Audiokonfigurationen. Für jeden Seed prüfen sie Umfang, eindeutige Inhaltsfingerprints, passende Sprache und Stufe sowie die Bewertung der Lösung. Weitere Tests decken Deep Focus, freie Kaffee-Bestellungen, Negation, Akzente, abweichende Apostrophe, unklare Antworten und beschädigte Aufgabenschlüssel ab.
- Die Nachsprechtests prüfen pro Thema und Stufe eine Runde mit sechs Aufgaben einschließlich des Übergangs zu schriftlichen Antworten. Sie simulieren keine akustische Qualität.
- `FrenchA1StorageTest` öffnet eine neue Testdatenbank, speichert je eine englische und französische Runde und prüft nach dem erneuten Öffnen Einstufung, Merkzettel, Wortstand, Kompetenzen und den Abschluss des A1.4-Alltagstests. Die vorhandenen Migrationstests bleiben Bestandteil des Gesamtlaufs.
- Der [Prüfkatalog](dist/Luma-0.14.0-French-Review.tsv) markiert die fachliche Durchsicht als offen. Die [Excel-Fassung](dist/Luma-0.14.0-French-Review.xlsx) bietet Filter und eine Auswahlliste für die Fachprüfung. Der XML-Abgleich hat alle 1.040 Zeilen mit je 16 Feldern gegen den TSV-Export geprüft. Der [technische Überblick](docs/international.md) beschreibt die Grenzen der lokalen Erkennung und der internen A1-Stufen.

### Ergebnisse vom 14. Dezember 2026

Der Offline-Build mit maximal zwei Gradle-Workern war nach 12 Minuten und 49 Sekunden erfolgreich. Android Lint meldete keine Fehler und zwei bestehende Warnungen zu Gson und der Verwendung von `String.toUri`. Alle 126 lokalen Tests bestanden, keiner wurde übersprungen. 1.248 französische Lektionen mit 22.464 Aufgaben in sieben Formaten bestanden den Test mit 5, 8, 15, 20, 25 beziehungsweise 35 Aufgaben. Zusätzlich wurden 104 Nachsprechrunden in vier Stufen geprüft. Für Deep Focus ergaben zwölf aufeinanderfolgende Blöcke 60 unterschiedliche Aufgaben. Der Wortschatztest bestätigte 1.040 eindeutige Einträge, 2.080 unterschiedliche französische Beispielsätze und die Übereinstimmung der 500 Zeilen des Formenverzeichnisses.

Die APK enthält den französischen Basiskurs und alle 28 Dateien der A1-Erweiterung bytegleich zum Projekt. Gegenüber 0.13.1 blieben 43 geprüfte Dateien aus englischem Kurs, Sprachindex, Assets und Tonsignalen unverändert. Auch der englische Prüfkatalog ist bytegleich. Die signierte [Debug-APK](dist/Luma-0.14.0-debug.apk) hat die SHA-256-Prüfsumme `90dc2656c21a50387ab121314807d998966ed02d88161f4bba51e6d0a22cf36c`.

Auf dem Nothing Phone 3a (A059, API 37) wurde 0.13.1 per `adb install -r` auf 0.14.0 (Versionscode 17) aktualisiert. Die vorhandene Test-APK wurde ebenfalls aktualisiert. Alle 20 Gerätetests bestanden in 97,31 Sekunden. Sie umfassten eine vollständige französische Standardlektion mit 18 Aufgaben, den Wechsel vom Nachsprechen zur schriftlichen Übung, einen Restaurantdialog mit Verneinung, Sprachwechsel, gespeicherte Runden, englische Grammatik, Quest, Tonwiedergabe und Aufstiegsanimationen. Lernversuche des französischen Gerätetests fanden in einer separaten Datenbank im Arbeitsspeicher statt.

Beim Kaltstart öffnete Room Schema 5 und meldete einen verfügbaren Lernstand. Im Crash-Protokoll gab es keinen Eintrag für Luma. Die installierte APK hatte die oben angegebene Prüfsumme. SQLite bestätigte die Datenbankintegrität. Beim ersten Vergleich nach dem Gerätelauf waren alle 18 geprüften Tabellen identisch zum Stand vor dem Update. Beim zweiten Vergleich nach der zusätzlichen Audioprüfung war ausschließlich `UserSettings` verändert. Der aktive Kurs war nun Französisch, der gespeicherte Änderungszeitpunkt lag zwischen den beiden Testläufen. Alle übrigen 17 Prüfsummen blieben gleich. Es wurde kein Speicherstand zurückgeschrieben.

Zwei Audiotests wurden zur Kontrolle der Logausgabe wiederholt. Die lokale Stimme fr-FR bestätigte den Abschluss mit `onDone`. Die Abfrage des lokalen Erkennungsdienstes konnte fr-FR als installierte Sprache nicht bestätigen. Das kann auch bei einem Fehler der Dienstabfrage auftreten. Die schriftliche Alternative ist verfügbar. Es gab keine Mikrofonaufnahme, keine phonetische Bewertung und keine menschliche Prüfung der Hörbarkeit.

## 0.13.1 · Englische Grammatik · 14. Dezember 2026

Der [Sprachqualitätsbericht](GRAMMAR_QUALITY_REPORT.md) dokumentiert die Fehlerquellen, den Umfang der Stichproben, die Grenzen und den Stand der fachlichen Prüfung.

Mit `./gradlew --offline --max-workers=2 testDebugUnitTest --tests de.luma.EnglishCatalogueTest --tests de.luma.GrammarQualityTest --tests de.luma.EnglishA1Test --rerun-tasks` lassen sich die gezielten Prüfungen und der Export erneut ausführen. Die Datei entsteht unter `app/build/reports/grammar/english-review.tsv`. Der [Referenzdatensatz](app/src/test/resources/english-grammar-reference.tsv) enthält handgeschriebene Minimalpaare in der Reihenfolge Fehlerkategorie, fehlerhafter Satz und korrekter Satz.

Der Gerätetest `GrammarQualityDeviceTest` führt die fünf gemeldeten Fälle mit der Android-Laufzeit aus. Er prüft außerdem 150 Schreibaufgaben aus 25 Themen und die Bewertung der alternativen Formulierung zu „I don't know his name.“. Der Test benötigt keine persönliche Lernsitzung.

## 0.13.0 · Lektionslänge und Abwechslung · 13. Dezember 2026

### Fehlerursache

Die Detailansicht im Lernpfad übergab ausschließlich `wordsFor(lesson.id)`. Das waren fünf englische oder vier französische Ausdrücke. `Mode.LESSON` gab sieben Aufgaben vor. `ExerciseEngine.generate` füllte die Liste der verfügbaren Wörter nach Verbrauch erneut auf und wiederholte eine feste Typfolge. Die Zufallsauswahl von Satzvorlage und Antwortreihenfolge prüfte den Inhalt der entstandenen Aufgabe nicht. Im erweiterten Englischtraining verwendete `A1Generator` zyklische Indizes für Wörter und Aufgabenarten. Bei gleichem Lernstand kam für ein Wort häufig derselbe Satz zurück. Deep Focus übernahm aus früheren Etappen nur Zähler.

### Auswahl und Speicherung

- `LessonLength` ordnet der gewählten Aufgabenzahl einen Wortumfang innerhalb der passenden Spanne zu. Quick Learn beginnt bei 4 Ausdrücken und 6 Aufgaben, Standard bei 10 und 18, Intensiv bei 18 und 30. Luma Focus verwendet weiterhin drei Aufgaben für Quick Learn und höchstens fünf reguläre Aufgaben in den anderen Modi. Die Mikrolektionen in der Academy bleiben eigenständig.
- `Catalog.lessonWords` hält einen Kern aus dem geöffneten Thema fest und ergänzt zuerst aus derselben Einheit. Das Worttraining mit einer gefilterten Auswahl und das A1-Training mit bekannten Wörtern bleiben auf ihre Auswahl beschränkt. Satzvorlagen sind an das jeweilige Wortthema gebunden.
- `selectTerms` strebt bei der Wortauswahl 40 Prozent neue, 40 Prozent bekannte und 20 Prozent unsichere Ausdrücke an. Bei vielen Schwächen sinkt der Anteil neuer Wörter auf 20 Prozent. Fehlt eine Gruppe, werden Plätze umverteilt. Thema, Rundungsgrenzen und Vorkenntnisse können die Anteile verschieben. Die Prozentwerte beziehen sich auf die Wortauswahl, nicht auf jede einzelne Aufgabe. Beim ersten Start ist naturgemäß noch kein Wort als bekannt markiert.
- `LessonPlanner` priorisiert je Abschnitt passende Formate. Er berücksichtigt die vier A1-Stufen, die Verfügbarkeit einer Offline-Stimme, Fälligkeit, Fehler und bereits verwendete Kontexte. Die einfachste Stufe des erweiterten A1-Trainings arbeitet mit Erkennen, Zuordnen, Lücken und Satzbausteinen. Die Sprechübung bleibt auf das Nachsprechen spezialisiert.
- Der Inhaltsvergleich vereinheitlicht Unicode, Großschreibung, Satz- und Leerzeichen. Er ignoriert die Antwortreihenfolge, sortiert Zuordnungspaare und reserviert bei Hörübungen auch die schriftliche Ersatzfrage. Ein Aufgabenversuch erhält eine Kennung aus Sitzung, fortlaufender Position und 128 Bit des SHA-256-Inhaltshashs. Die bestehende Verbuchung sichert Position und Sitzung unabhängig vom Eingabeformat gegen doppelte Gutschrift.
- `CoursePart` enthält die Lektionslänge und pro Kurs die letzten 64 beantworteten Inhaltskennungen. Diese werden in späteren Lektionen nach Möglichkeit gemieden. Innerhalb einer Runde sind verwendete Inhalte ausgeschlossen. Eine ausdrücklich gekennzeichnete Korrektur kann pro Fehler einmal hinzukommen. Sie erhöht die Zahl richtiger Erstversuche nicht.
- `SavedRound` hält für Deep Focus auch Fingerabdrücke früherer Blöcke fest. Nach einem Neustart bleibt die Aufgabenfolge erhalten. Ältere Speicherstände lassen sich ohne Schemaänderung laden. Für bereits abgeschlossene Blöcke aus Version 0.12.0 fehlen die damaligen Fingerabdrücke.

### Lokale Prüfung

`./gradlew --max-workers=2 --console=plain --offline assembleDebug assembleDebugAndroidTest testDebugUnitTest lintDebug --continue`

Alle 110 lokalen Tests bestanden. Kein Test wurde übersprungen. `LessonDiversityTest` erzeugte mit den Seeds 0 bis 1799 jeweils 200 Lektionen für jede Kombination aus englischem Lernpfad, französischem Lernpfad oder englischem A1-Training und Quick Learn, Standard oder Intensiv. Die Stichprobe enthält die vier Schwierigkeitsstufen, neue und fortgeschrittene Profile sowie Runden mit und ohne Audio.

Alle 1.800 Lektionen erreichten die angeforderte Zahl an Ausdrücken und Aufgaben. Die 32.414 Aufgaben enthielten innerhalb ihrer jeweiligen Lektion keine doppelten Fingerabdrücke, auch nach Umstellung auf schriftliche Ersatzaufgaben. Geprüft wurden außerdem richtige Lösungen, eindeutige Auswahlmöglichkeiten, benachbarte Wortmengen, Satzvorlagen und Aufgabentypen sowie mindestens drei Typen in kurzen und vier in längeren Lektionen.

| Aufgabenart | Anzahl |
|---|---:|
| Auswahl | 7.827 |
| Zuordnung | 4.723 |
| Lücke | 6.927 |
| Wort schreiben | 3.770 |
| Satz ordnen | 5.455 |
| Diktat oder Hörwort | 944 |
| Satz oder Antwort schreiben | 2.768 |

Die Gruppierung folgt dem Eingabeformat. Hörfragen mit Antwortmöglichkeiten zählen zur Auswahl. Sprechlektionen werden separat geprüft. Die Stichprobe misst die technische Vielfalt, keine Lernerfolge.

- Zusätzliche Tests prüfen leere und erschöpfte Wortlisten, Einzelwörter, permutierte Antwortmöglichkeiten und Paare, Unicode-Varianten, die Gewichtung bei gemischtem Lernstand, gezielte Korrekturen und die Kennungen bereits gelöster Aufgaben.
- Für Deep Focus liefen pro Kursvariante zwölf aufeinanderfolgende Blöcke mit jeweils fünf Aufgaben. Ein früher Versuch endete schon im fünften Block nach drei Aufgaben. Der Generator berücksichtigt jetzt zusätzlich verfügbare Ausdrücke außerhalb der ersten Auswahl. Alle drei Durchläufe erreichten jeweils 60 unterschiedliche Fragen.
- Der Room-Test öffnet die Datenbank erneut, prüft die gespeicherte Länge von 31 Aufgaben, die bisherigen Aufgaben und 25 gesicherte XP. Er liest auch einen Speicherstand ohne die neuen Felder und prüft beim Sprachwechsel die getrennten Verlaufslisten.
- Die reguläre UI-Lektion prüft 18 Aufgaben, zehn Ausdrücke und 100 Lern-XP. Der Tontest prüft die vollständige Lektion. Weitere Tests decken unter anderem die kurzen Focus-Runden, die Academy, die Combo-Grenze, Quests, Streaks und einmalige Aufstiegsanzeigen ab.

Der Offline-Build mit höchstens zwei Workern war erfolgreich. Android Lint meldete keine Fehler und zwei Warnungen zur Gson-Version und zur KTX-Erweiterung für URIs. Die Debug-Signatur wurde geprüft. Alle 29 JSON-Kursdateien und zwölf WAV-Dateien stimmen mit der APK 0.12.0 überein. Die zusätzlichen französischen Satzvorlagen stehen in `Packs.kt`.

### Nothing Phone 3a

Auf dem A059 mit Android API 37 wurde Version 0.12.0 über `adb install -r` auf 0.13.0 mit Versionscode 15 aktualisiert. Auch die bereits vorhandene Test-APK wurde aktualisiert. Alle 17 ausgeführten Gerätetests bestanden. Ausgenommen blieben Tests, die im persönlichen Profil Einstellungen oder eine Übungsrunde ändern.

`LessonDeviceTest` verwendete eine separate Datenbank im Arbeitsspeicher. Geprüft wurden die Voreinstellung von 18 Aufgaben, die Auswahl von Intensiv und die Erhöhung auf 31 in den Einstellungen. Die englische Runde enthielt 18 Ausdrücke und 31 verschiedene Aufgaben. Der Test prüfte die Antworten über das ViewModel, 165 Lern-XP, 15 Combo-XP, einen Lerntag und die einmalige Aufstiegsanzeige am Ende. Nach dem Wechsel zu Französisch wurde eine Runde mit 31 unterschiedlichen Aufgaben aus dem französischen Kurs erzeugt.

Nach den Gerätetests und einem Kaltstart stimmten die SHA-256-Prüfsummen aller 18 verglichenen Tabellen für Lernstand und Einstellungen mit dem Stand vor dem Update überein. SQLite bestätigte die Integrität und Schema 5. Logcat meldete den geladenen Lernstand. Im geprüften Absturzprotokoll gab es keinen neuen Luma-Eintrag.

Die installierte Datei und [die lokale Debug-APK](dist/Luma-0.13.0-debug.apk) haben die SHA-256-Prüfsumme `b16327cc88bb81c7ec35b66654b28d9ae7186367ff07dff90f7522e7ff906ca4`.

### Grenzen

Die Erkennung ist regelbasiert. Inhaltlich ähnliche freie Umschreibungen können verschiedene Schlüssel erhalten. Bei einer sehr kleinen Auswahl kann dasselbe Wort direkt in einem anderen Satzkontext erscheinen. Die Suche prüft eine endliche Kandidatenmenge und verkürzt die Runde bei Bedarf. Deep Focus erzeugt Blöcke mit bis zu fünf Aufgaben, solange noch geeignete unterschiedliche Kandidaten vorhanden sind. Bei Erschöpfung öffnet Luma die Auswertung mit den bereits gesicherten XP.

## 0.12.0 · Aufstiege und Sprachvorschau · 13. Dezember 2026

### Verhalten und Speicherung

Luma sammelt Aufstiege während der Runde. Die Ergebnisse für Übungen, Kursaufgaben, Grammatikprüfungen, Miniübungen und Dialoge verwenden denselben Rundenbericht. Er enthält die tatsächlich verbuchten Lern-, Combo- und Quest-XP, die erreichte Genauigkeit und den Levelfortschritt. Die Auswertung nennt abgeschlossene Quests, neue Erfolge, Rekorde für Combo und Lernserie sowie neue Ränge, wenn sie erreicht wurden. Luma führt kein Coins-Konto.

`CelebrationStore` verwendet in Room die vorhandene Tabelle `CoursePart`. Pro Kurs und Rundentyp merkt sich Luma einen laufenden Bericht. Die bestehende Buchung speichert die Änderungen in derselben Transaktion. Beim Abschluss steht der fertige Bericht unter `celebration/ready` bereit. Nach einem Neustart öffnet er eine eigene Ergebnisseite. Erst auf der aktiven Ergebnisseite übernimmt die App den Bericht einmalig in einer Transaktion. Die Anzeige selbst vergibt keine XP.

Die Levelanimation dauert regulär 2,65 Sekunden, ein Rangaufstieg 3,3 Sekunden. Mehrere Aufstiege teilen sich einen Ablauf vom ersten bis zum letzten Level. Bei mehreren Rängen zeigt die Animation den höchsten erreichten Rang. In der Auswertung stehen alle erreichten Ränge. Novice ist der Einstiegsrang und hat sein eigenes Motiv bei Levelaufstiegen. [Die sechs Motive im Compose-Test ansehen](docs/celebrations.png).

**Überspringen**, **Fortfahren** und die Zurück-Taste schließen die Anzeige. Die vier Optionen unter **Töne und Feedback** steuern Levelanimationen, Ranganimationen, Partikel und Erfolgssounds. Focus und Deep Focus verkürzen den Ablauf auf 0,82 Sekunden und verzichten auf Konfetti und Aufstiegston. Wenn Android Animationen deaktiviert, erscheint die Auswertung direkt. Alle Grafiken und Töne sind lokal verfügbar.

### Lokaler Build

`./gradlew --max-workers=2 --console=plain --offline assembleDebug assembleDebugAndroidTest testDebugUnitTest lintDebug --continue`

Der Offline-Build war erfolgreich. Alle 105 lokalen Tests bestanden, keiner wurde übersprungen. Android Lint meldete 0 Fehler und 11 bestehende Warnungen zu Abhängigkeitsversionen und einer KTX-Erweiterung. Zwei frühere Läufe zeigten einen Start-Timeout im Grammatiktest und einen unerwarteten Gesamtstand von 65 XP im Lektionstest. Beide UI-Tests verwenden nun eigene Room-Datenbanken. Der Lektionstest prüft 0 XP vor dem Start und 45 XP nach sieben richtigen Antworten. Der Grammatiktest wartet ausdrücklich auf einen geladenen Zustand oder einen Ladefehler.

- `CelebrationTest` prüft den Schritt von Level 1 auf 2, echte Quest- und Abzeichenbuchungen und eine Deep-Focus-Runde mit 65 doppelt eingereichten Antworten. Der Aufstieg von 9 auf 12 enthält Explorer, 325 Lern-XP und 15 Combo-XP. Die Datenbank wird mehrfach geschlossen und neu geöffnet. Von vier gleichzeitigen Abrufen erhält genau einer den Bericht. Ein erneuter Abschluss erzeugt keine zweite Gutschrift.
- Die Tests decken Ranggrenzen, einzeln deaktivierte Animationen, ausgeschaltete Systemanimationen, reduzierte Partikel, Focus und stumme Wiedergabe ab. `CelebrationUiTest` prüft auch das Überspringen während der Animation und genau einen Tonaufruf bei erneuter Compose-Darstellung.
- Die APK enthält dieselben 29 Kursdateien und sieben bisherigen WAV-Dateien wie 0.11.0, jeweils byteweise verglichen. Die fünf mit `tools/rank_tones.py` erzeugten Melodien enthalten je 1,65 Sekunden Mono-Audio bei 24 kHz. Der gemessene Spitzenwert beträgt 13.400 bei 16 Bit, der Effektivwert je nach Melodie 2.436 bis 3.054.

### Nothing Phone 3a

Auf dem A059 mit Android API 37 wurde die installierte Version 0.11.0 mit `adb install -r` auf 0.12.0 (Versionscode 14) aktualisiert. Die vorhandene Test-APK wurde ebenfalls aktualisiert. Alle 16 ausgeführten Gerätetests bestanden. Sie umfassten die beiden neuen Tests sowie Englisch A1, Französisch, Quests, Ton, Lehrplan, Grammatik, Dialoge, Sprechfunktionen, Erststart und Lernpfad. Tests, die Einstellungen des persönlichen Profils ändern, blieben ausgenommen.

Die beiden neuen Tests verwenden isolierte Room-Datenbanken. Sie prüfen den genauen Hinweistext für Vietnamesisch und Polnisch, beide Eigenbezeichnungen und die unveränderte Kurswahl. In einer laufenden Deep-Focus-Aufgabe wurde Level 10 erreicht. Erst nach Abschluss erschienen Level und Explorer zusammen. Eine vorbereitete abgeschlossene Runde öffnete beim Start eines neuen ViewModels die Auswertung mit Adventurer. Bei einem zweiten Abruf war der Bericht verbraucht. Die XP blieben unverändert.

SoundPool lud alle zwölf WAV-Dateien und akzeptierte für jede einen stummen Wiedergabeaufruf. Ein zusätzlicher Durchlauf des Adventurer-Tests bestätigte in Logcat die automatische Wiedergabe mit `Playing ADVENTURER stream=1 gain=0.4`. Die Lautsprecherausgabe wurde nicht akustisch gemessen. Zum Hörtest stehen die Vorschauen unter **Profil → Einstellungen → Töne und Feedback** bereit.

Nach den Tests und einem Kaltstart meldete Luma den geladenen Lernstand. Im geprüften Absturzprotokoll gab es keinen neuen Eintrag für Luma. SQLite bestätigte die Integrität und Schema 5. Alle 18 verglichenen Tabellen für Lernstand und Einstellungen hatten vor und nach dem Update identische SHA-256-Prüfsummen, auch beim erneuten Vergleich nach dem Tontest.

Die installierte APK und [die lokale Debug-APK](dist/Luma-0.12.0-debug.apk) haben die SHA-256-Prüfsumme `39ab7e1f3dadf870aa7501899a9e4c483f85bceef4753b08467c024499a90577`.

### Grenzen

Die App markiert die Anzeige unmittelbar vor dem ersten Bild als verbraucht. Stirbt der Prozess genau dazwischen, kann die Animation ausfallen. Die bereits gespeicherten XP bleiben erhalten. Die Wiederherstellung wurde lokal durch erneutes Öffnen der Datenbank und am Gerät mit einem neuen ViewModel geprüft. Ein erzwungener Prozessabbruch in diesem kurzen Zeitfenster wurde nicht simuliert.

## 0.11.0 · Englisches A1-Training · 13. Dezember 2026

### Lokale Prüfung

`./gradlew --max-workers=2 --console=plain --offline assembleDebug assembleDebugAndroidTest testDebugUnitTest lintDebug --continue`

Der Offline-Build mit maximal zwei Workern war erfolgreich. Alle 98 lokalen Tests wurden ausgeführt und bestanden. Android Lint meldete 0 Fehler und 11 Hinweise, davon zehn zu Bibliotheks- und Pluginversionen und einen zur KTX-Erweiterung für URIs.

- `EnglishA1Test` vergleicht den bisherigen Katalog, das englische Kurswörterbuch und die 25 neuen Dateien nach einheitlicher Normalisierung. Geprüft werden Zahl, Eindeutigkeit, Übersetzungsstichproben, Stufen, Szenen, Regelverweise, Lösungsschlüssel, Lücken und Wiederherstellung der Beispielsätze.
- Die vollständige Schleife über vier Aufgabenformate ergibt 7.000 unterschiedliche Schlüssel aus Typ, Vorgabe und Lösung. Die separate Stichprobe erzeugt 25 × 80 Runden × 7 Aufgaben mit den Startwerten 0 bis 79 pro Thema, jeweils über alle vier Stufen mit und ohne Audio. Die 14.000 Aufgaben dürfen sich wiederholen. Die beiden Zahlen dürfen nicht addiert werden.
- Die Tests prüfen die 94 hinterlegten Antworten und 50 gezielt falschen Alternativen der neuen Alltagssituationen, höfliche Kaffeebestellungen einschließlich Kurzformen, Verneinung, Rechtschreib- und Artikelfehler, unbekannte Antworten, Synonyme und britisch-amerikanische Varianten. Kontrollierte Übungen fordern die Zielform. Ein Regressionstest prüft unter anderem die Grundform nach „Does Mia …“.
- Die Automatik wird mit simulierten Erfolgen, schwachen Grammatikständen, Fehlern und Hilfen geprüft. 200 gewichtete Wiederholungsrunden prüfen die Bevorzugung unsicherer Einträge. Wiederholungen mit bekannten Wörtern werden getrennt für alle Themen und Stufen geprüft.
- `EnglishA1StorageTest` prüft die einmalige Verbuchung, eine beantwortete Runde mit Hilfe, getrennte Speicherplätze, Sprachwechsel, Datenbankneustart, XP und den englischen Kompetenzstand. Die bisherigen Start-, Migrations-, Französisch-, Dialog-, Sound- und Quest-Tests laufen weiter.

Die signierte Debug-APK enthält alle 26 Dateien der neuen Themenreihe sowie die bisherigen drei Dateien für Englisch, Französisch und den Sprachindex. Alle 29 Dateien wurden byteweise mit dem Projekt verglichen. Die drei bisherigen Dateien stimmen auch mit der ausgelieferten 0.10.0 überein.

### Nothing Phone 3a

Auf dem A059 mit Android API 37 wurde Version 0.10.0 über `adb install -r` auf 0.11.0 mit Versionscode 13 aktualisiert. Die vorhandene Test-APK wurde ebenfalls aktualisiert und blieb installiert. Alle 14 ausgeführten Instrumentierungstests bestanden. Dazu gehörten der französische Kurs, Start, Lernpfad, Sound, Grammatik, Quest, Dialoge und Sprechfunktionen.

`EnglishA1DeviceTest` und sein lokales Gegenstück verwenden eine getrennte Room-Datenbank im Arbeitsspeicher. Geprüft wurden der Einstieg in die Themen, ein Hinweis, eine bewertete Antwort, Pause und Fortsetzen, zwölf Testantworten über das ViewModel, die Empfehlung nach einem gezielten Fehler und der Wechsel zu A1.4. Eine unklare freie Eingabe ließ Wortstand, XP und Urteil unberührt. Nach fünf richtigen Deep-Focus-Aufgaben blieben 25 XP, das Thema und der Übergang in die nächste Etappe beim Fortsetzen erhalten.

Die Daten der 18 im Prüfprotokoll zu 0.10.0 aufgeführten Tabellen wurden vor dem Update und nach den Tests samt Kaltstart verglichen. Alle SHA-256-Prüfsummen stimmten überein. SQLite bestätigte die Integrität und Schema 5. Der Kaltstart meldete den geladenen Lernstand. Das Absturzprotokoll enthielt im beobachteten Zeitraum keinen neuen Eintrag für Luma. Die Logcat-Angabe von 270 Wörtern bezieht sich auf den bisherigen Room-Katalog. Das zusätzliche Material wird themenweise aus der APK gelesen.

Installierte und lokale Datei `dist/Luma-0.11.0-debug.apk` haben die SHA-256-Prüfsumme `7094c403e94189f75ff5bd405d9afcc92a3f3165dee51bc955e8dc00b4e904c0`.

### Grenzen

Die technische Prüfung ersetzt keine sprachdidaktische Begutachtung. Insbesondere das Niveau, die natürliche Verwendung von Synonymen und die Übertragbarkeit auf eigene Gespräche müssen noch unabhängig geprüft werden. Die automatisierten Lernversuche messen weder Aussprachequalität noch tatsächliche Lernerfolge.

## 0.10.0 · Luma International · 13. Dezember 2026

Der abschließende Offline-Build mit maximal zwei Workern war erfolgreich. Der Aufruf im eingerichteten Projekt lautete `./gradlew --max-workers=2 --console=plain --offline assembleDebug assembleDebugAndroidTest testDebugUnitTest lintDebug --continue`. Android Lint meldete 0 Fehler und 11 Hinweise zu Abhängigkeitsversionen und einer KTX-Erweiterung.

### Lokal

- 90 Tests bestanden, keine Fehler oder übersprungenen Tests. Die vorherigen Englisch-, Start-, Speicher-, Migrations-, Quest- und Audiotests liefen mit. Der bestehende Test für einmalige Gutschriften erwartet jetzt auch das sprachspezifische Abzeichen.
- `FrenchTest` prüft die Paketstruktur, ausgewählte Übersetzungen, alle Lückensätze und Wortbeispiele auf bekannte Fehlermuster, Unicode, Akzente und typische Grammatikfehler. Für jedes Thema wurden 20 Grammatikaufgaben mit passender Lösung und bekannter Fehlervariante bewertet.
- Für jede der zwölf Lektionen wurden 16 Durchläufe mit allen acht Trainerformaten erzeugt. 30 Startwerte prüfen Einstiegs- und Abschlussübungen sowie die Mikrolektion ohne Ton. Die Tests decken die Dialogbeispiele und die hinterlegten Varianten in jedem Zweig, freie Bestellungen, Verneinungen, Mehrdeutigkeit und fachfremde Eingaben ab.
- `FrenchStorageTest` vergleicht den Stand nach einem englischen Lernversuch unmittelbar vor dem Wechsel mit dem Stand nach Rückwechsel und Datenbankneustart. Er prüft Speicherplätze, Wörterbuchsuche, Notizen, Prüfungen, Kompetenzstände, XP, Quests und den Stempel einer französischen Kapitelchallenge.
- `FrenchUiTest` prüft die französische Ersteinrichtung, eine Regelkarte und den Einstiegstest mit sechs richtigen Antworten ohne XP. Fehlerhaft getrennte Beispielmarkierungen aus dem ersten Paketentwurf wurden korrigiert und die Validierung ergänzt.

### Nothing Phone 3a

Luma 0.10.0, Versionscode 12, wurde mit `adb install -r` über 0.9.0 auf einem A059 mit Android API 37 installiert. Die Test-APK wurde ebenfalls aktualisiert und blieb installiert. Alle 13 ausgeführten Instrumentierungstests bestanden. Die neue Testklasse `FrenchDeviceTest` nutzt für Lernversuche eine separate Room-Datenbank im Arbeitsspeicher. Geprüft wurden der Wechsel Französisch → Englisch → Französisch, Fortsetzen derselben Mikrolektion und ein vollständiger Restaurantdialog mit abgelehnter Bestellung, Rückfrage und alternativer Formulierung. Das echte Profil blieb bei seiner bisherigen Sprachauswahl.

Die lokale Stimme fr-FR bestätigte die Ausgabe des Testsatzes mit `onDone`. Die Lautsprecherlautstärke, menschlich wahrgenommene Qualität und eine echte französische Mikrofonaufnahme wurden nicht geprüft. Für die manuelle Hörprobe im ersten französischen Lernfeld **Langsam anhören** wählen. Das Erkennen von Sprache und die sprachliche Qualität der Übersetzungen benötigen zusätzliche Praxistests. Es fand keine fachliche GER-Abnahme statt.

Die SHA-256-Prüfsummen der sortierten Datensätze von 18 Tabellen waren vor dem Update und nach den Tests identisch. Verglichen wurden `UserProgress`, `UserSettings`, `Streak`, `LearningHistory`, `Achievement`, `FocusSettings`, `StudyEvent`, `SavedRound`, `GrammarNote`, `GrammarSlot`, `GrammarProgress`, `GrammarPreferences`, `Competence`, `CoursePart`, `DictionaryRow`, `Journey`, `Mission` und `QuestReceipt`. SQLite meldete intakte Daten und Schema 5. Der anschließende Kaltstart lud den Lernstand. Das geprüfte Android-Absturzprotokoll enthielt keinen Luma-Eintrag.

Die installierte APK und `dist/Luma-0.10.0-debug.apk` haben die SHA-256-Prüfsumme `060fab7176d82dfd6d0872bfa8e7d5a8ef07234f87b4909664637b2c03a4ae5b`. Beide Kurspakete und der Index wurden byteweise mit dem APK-Inhalt verglichen.

## 0.9.0 · Luma Quest, Phase 1

### Prüfstand vom 13. Dezember 2026

- Debug-Build 0.9.0, Versionscode 11, mit maximal zwei Gradle-Workern. Alle 83 lokalen Tests bestanden, keine übersprungenen Tests. Lint meldete 0 Fehler und 11 bestehende Hinweise zu Abhängigkeiten und KTX.
- Das Update von 0.8.0 auf 0.9.0 sowie die separate Test-APK wurden auf dem Nothing Phone (3a), A059, API 37 mit `adb install -r` installiert. Die Test-APK blieb installiert. Alle 11 Instrumentierungstests bestanden, darunter Quest-Oberfläche, sieben SoundPool-Dateien, Englischkurs, Grammatik, Dialoge, synthetische Sprachbeispiele, Erststart und Lernpfad.
- Die Prüfsummen der 15 verglichenen Tabellen stimmten vor und nach dem Update überein. Geprüft wurden `UserProgress`, `UserSettings`, `Streak`, `LearningHistory`, `Achievement`, `FocusSettings`, `StudyEvent`, `SavedRound`, `GrammarNote`, `GrammarSlot`, `GrammarProgress`, `GrammarPreferences`, `Competence`, `CoursePart` und `DictionaryRow`. SQLite-Integrität und Schema 5 wurden kontrolliert. Das übernommene Level entsprach der alten Formel. Im echten Profil waren vier Quests und null neue Ereignisbelege vorhanden.
- Der Kaltstart öffnete den Lernstand. Im untersuchten Logcat-Zeitraum fand sich kein Luma-Absturz. Logcat bestätigte auch den Start eines Combo-Tons. Eine Hörprüfung durch einen Menschen steht aus. Alle sieben PCM-Dateien wurden aus den eigenen Synthesevorgaben bytegenau reproduziert und mit dem APK-Inhalt verglichen.
- Die installierte Datei und `dist/Luma-0.9.0-debug.apk` haben denselben SHA-256-Wert `d1fa474a0e6cd57152893a1387ad7799555461b79a286fc04ff809cdf16f59c1`.

### Abgedeckte Fälle

- `QuestEngineTest` vergleicht über 3.500 alte XP-Stände mit dem neuen Level, prüft die ansteigenden Intervalle bis Level 250, alle Ranggrenzen, die fünf Combo-Meilensteine, das Tageslimit und das Verhalten bei Fehlern, nicht bewertbaren Antworten und Prüfungen. Weitere Fälle decken wechselnde Inhalte, Focus-Größe, Tausch, Sommerzeit und die Abzeichenbedingungen ab.
- `QuestStorageTest` baut Schema 4 aus dem archivierten Export nach und prüft alte XP, Level, Einstellungen, Abzeichen, Kompetenzstände und den Kursspeicher. Fünf konkurrierende Einreichungen desselben Schritts dürfen zusammen nur einen Treffer ergeben. Geprüft werden Neustart, Tag- und Wochenwechsel, Rückkehr zum vorigen Datum, deaktivierte Funktionen, vollständige und unvollständige Prüfungen, Rangwechsel, die erste richtige Antwort nach einem Fehler und der Schutz vor doppelten Gutschriften.
- `QuestUiTest` und `QuestDeviceTest` verwenden je ein isoliertes Room-Profil. Beide tauschen eine Tagesquest, wählen ein Profilmotiv und lösen eine Kurzrunde mit absichtlich doppelten Aufrufen. Erwartet werden eine Dreierserie, genau ein Combo-XP, der angezeigte Rekord und ein frei zugänglicher Kurs nach Abschalten von Luma Quest.
- `SoundDeviceTest` prüft das Laden aller sieben WAV-Dateien in SoundPool und fordert die Wiedergabe mit Lautstärke null an. Das ist ein technischer Funktionstest. Die Hörbarkeit und die persönliche Lautstärkebalance lassen sich damit nicht feststellen.

### Manuell zu prüfen

1. Unter **Profil → Einstellungen → Töne und Feedback** die neuen Vorschauen für Combo und Quest anhören. In einem Training drei Aufgaben korrekt lösen und auf den einzelnen Zusatzton achten. Bei ausgeschalteten Effekten, Lautstärke null und im Focus-Modus soll kein zusätzlicher Quest-Ton erklingen.
2. Mit groß eingestellter Schrift und TalkBack die Quests, Zeitangaben und freigeschalteten Profilmotive im hellen und dunklen Modus prüfen. Rotieren und zurückkehren darf keine weitere Belohnung auslösen.
3. Das Tagesziel mit einer Lernpause über Mitternacht und den Wochenwechsel von Sonntag auf Montag überprüfen. Die Konten für Lern-XP und bereits verdiente Bonus-XP müssen dabei unverändert bleiben.

## 0.8.0 · Prüfstand vom 13. Dezember 2026

- Debug-Build 0.8.0 mit Versionscode 10 erfolgreich. Alle 71 lokalen Tests bestanden. Keine übersprungenen Tests. Lint meldete 0 Fehler und 11 Hinweise zu Abhängigkeiten und KTX.
- Auf dem Nothing Phone (3a), A059, API 37 wurde 0.7.0 per ADB mit `install -r` auf 0.8.0 aktualisiert. Die separate Test-APK wurde ebenfalls aktualisiert. Neun Tests aus den sechs unten genannten Klassen bestanden. Kein Löschen der Installation oder der App-Daten.
- Die Prüfsummen aller zwölf bisherigen Nutzertabellen einschließlich Fortschritt, Historie, Einstellungen, Grammatik und gespeicherter Runde waren vor und nach dem Update identisch. Für den Vergleich wurden die konsistent gelesene lokale SQLite-Datei und ihr WAL in einem temporären Verzeichnis ausgewertet. Das Protokoll enthält Prüfsummen statt Lernantworten.
- Der Kaltstart öffnete Schema 4 und meldete einen geladenen Lernstand. Im geprüften Logcat-Zeitfenster gab es keinen Luma-Absturz. Die APK enthält das geprüfte Kurspaket, das bisherige Vosk-Modell und die fünf Tondateien. Die Prüfsumme der installierten APK stimmt mit `dist/Luma-0.8.0-debug.apk` überein.
- SHA-256 `1ec51e88432248f59684410ee489be4b262418597371c9d8e1392e80746f1706`.
- Die Sprachtests verwenden synthetische Sprachbeispiele und Stille. Ein Live-Mikrofontest der neuen freien Antworten, ein Hörtest der TTS-Diktate, die fachliche Freigabe und Messungen auf älteren Geräten stehen aus.

## Reproduzieren

Verwendet werden JDK 17, das Android-SDK für API 35 und der Gradle Wrapper. Im lokalen Arbeitsordner richtet `source .tools/env` die vorhandene Werkzeugkette ein. Für `--offline` müssen die Abhängigkeiten und das Robolectric-Systemabbild bereits lokal vorhanden sein.

```sh
./gradlew --max-workers=2 --offline --console=plain assembleDebug assembleDebugAndroidTest testDebugUnitTest lintDebug --continue
```

Der Gradle-Heap ist auf 1.280 MiB begrenzt, der Heap der Unit-Tests auf 768 MiB. Es läuft jeweils ein Build. Die Berichte stehen unter `app/build/reports/tests/testDebugUnitTest/` und `app/build/reports/lint-results-debug.html`. Die maschinenlesbaren Tests stehen unter `app/build/test-results/testDebugUnitTest/`.

## Was die Tests abdecken

| Prüfung | Beobachtung |
| --- | --- |
| CurriculumTest | 30 Ziele, vier Kapitel, 12 Felder, 48 Einträge, Referenzen, unvollständige Pakete, fehlerhafte Optionen, Lösungen und bekannte Grammatikmuster |
| variedSeedsStaySolvable | 250 Seeds mit jeweils 6 Feldaufgaben, 12 Prüfungsfragen, 6 Einstiegsfragen und 3 Wortschatzkarten. Insgesamt 6.750 generierte Instanzen. Der zugrunde liegende redaktionelle Pool ist kleiner. |
| Kompetenzprofil | Fehler, Zeitabstände, Interessen, frühzeitige Wiederholung, Zuordnung der Bereiche, Selbstcheck, fehlende Stimme, ausgelassenes Hören, Diktat und bekannte Wortstände |
| CourseStorageTest | Schema 3 mit vorhandenen Daten, Wechsel auf 4, zweisprachige Suche, Wiederaufnahme nach erneutem Öffnen, doppelte Eingaben, einmalige XP, Streak und unveränderter alter Speicherplatz |
| CurriculumUiTest und CurriculumDeviceTest | Einstieg über die Oberfläche, sichtbare C1-Planung, erste A1-Leseaufgabe, Feedback, Pause und Fortsetzung, bewusstes Verwerfen der isolierten Testübung, sechs Einstiegsfragen und Kompetenzprofil. Der Gerätetest prüft zusätzlich drei Schreibaufgaben mit Selbstkontrolle. |
| Vorhandene Tests | Weitere Migrationen ab 1 und 2, Grammatikbibliothek, Dialogmuster und Synonyme, Fehlerkorrektur, Wortübungen, Tonereignisse, Wiederholungen, Kalender, XP und Streaks |

## Gerätetest

Vor dem Aktualisieren Gerätekennung, Paket, freien Speicher und Signatur prüfen. Die bestehende Installation braucht denselben Signaturschlüssel. Die Test-APK gehört zu diesem Debug-Build. Tests mit Schreibzugriff auf Übungsdaten sollen auf einer separaten Datenbank laufen. Beim Lernpfadtest wird der existierende Kurs nur geöffnet.

```sh
adb devices -l
adb -s "$SERIAL" install -r app/build/outputs/apk/debug/app-debug.apk
adb -s "$SERIAL" install -r app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk
adb -s "$SERIAL" shell am instrument -w -e class de.luma.QuestDeviceTest,de.luma.SoundDeviceTest,de.luma.CurriculumDeviceTest,de.luma.GrammarDeviceTest,de.luma.DialogueDeviceTest,de.luma.SpeakingDeviceTest,de.luma.FirstStartDeviceTest,de.luma.PathDeviceTest de.luma.test/androidx.test.runner.AndroidJUnitRunner
```

`SERIAL` ist die autorisierte Gerätekennung. Ein erfolgreiches Ende der Instrumentierung muss explizit bestätigt sein. Danach Start der Hauptaktivität, Schema, Logcat und Crash-Puffer ab dem Updatezeitpunkt sowie Prüfsummen der bisherigen Nutzertabellen kontrollieren. Bei einer Abweichung die Ursache untersuchen und vorhandene Daten erhalten.

## Manuelle Abnahme

1. Im Flugmodus ein Lernfeld öffnen und den Text der Hörfrage zuerst bei normaler, dann bei langsamer Geschwindigkeit anhören. Mit einer deaktivierten Stimme prüfen, dass nur die Höranteile entfallen.
2. Beim Kurzdiktat Satzzeichen variieren. Anschließend eine andere Wortfolge eingeben. Ton und Textkorrektur kontrollieren. Im Testmodus die verzögerte Auswertung prüfen.
3. Das Mikrofon nur bei Bedarf aktivieren. Kurze und längere Antworten ausprobieren, eine fehlerhafte Erkennung bearbeiten und ein persönliches Beispiel mit beiden Kriterien vergleichen. Das Gerät ermittelt keine verlässliche Aussprachequalität.
4. Eine Schreibaufgabe pausieren, die App neu öffnen und den Entwurf prüfen. Bildschirmdrehung, große Schrift und Vorlesefunktion zusätzlich auf Android 10 testen.
5. Die Inhalte einer qualifizierten Sprachlehrkraft zum Gegenlesen vorlegen. Automatische Prüfungen belegen weder Natürlichkeit noch eine validierte Niveaueinstufung.
