# Luma Safe · Dateiformat 1

Die Endung ist `.lumabackup`, der MIME-Typ `application/octet-stream`. Eine Datei ist ein vollständiger logischer Stand. Sie enthält weder SQL noch Pfade oder ausführbare Anweisungen. Es gibt keine Abhängigkeit von der SQLite-Seitengröße, der Room-Identität oder einer Android-Gerätekennung.

## Nutzdaten

Ein UTF-8-JSON-Objekt ohne BOM. Reihenfolge der Felder und Tabellen ist für den sequenziellen Leser verbindlich. Der Hash bezieht sich auf die tatsächlichen UTF-8-Bytes einschließlich etwaiger Leerzeichen. Eine andere Implementierung braucht keinen speziellen JSON-Serializer. Zahlen sind ganzzahlig, Zeitpunkte in Millisekunden seit 1970 UTC, Lerntage in Tagen seit 1970 in der gespeicherten Zeitzone. Boolesche Spalten sind 0 oder 1. In eingebetteten JSON-Texten gelten JSON-Booleans.

| Schlüssel | Bedeutung |
| --- | --- |
| format | 1 |
| app | Luma-Version der schreibenden App |
| created | Erstellungszeitpunkt |
| schema | Quellschema 1 bis 5 |
| courses | Objekt mit Kursschlüsseln und numerischen Paketrevisionen. Installierter Index, sonst mitgelieferte Revision |
| data | Tabellenobjekt gemäß nachfolgender Reihenfolge |

Jede Tabelle ist ein Array von Zeilen. Eine Zeile ist ein Array mit festem Spaltensatz. Die erste Spalte ist der eindeutige Schlüssel, aufsteigend numerisch oder binär nach UTF-8 sortiert. Ein Stern kennzeichnet eine Textspalte. Nur `lastDay` darf null sein. Tabellen ab einem späteren Schema fehlen vollständig. Auch leere Tabellen des jeweiligen Schemas sind erforderlich.

| Seit | Tabelle | Spalten in Dateireihenfolge |
| --- | --- | --- |
| 1 | UserProgress | `wordId* attempts errors stage dueDay updatedAt` |
| 1 | LearningHistory | `id* lessonId* finishedAt day zone* correct total xp training` |
| 1 | Streak | `id lastDay count record` |
| 1 | Achievement | `id* earnedAt` |
| 1 | UserSettings | `id courseId* goal appearance* audio onboarded zone* updatedAt` |
| 2 | FocusSettings | `id focus breakMinutes sounds volume badgeSound vibrateRight vibrateWrong animate quests bonus comeback weekly protection interests remind minute weekdays quiet quietFrom quietTo` |
| 2 | SavedRound | `id sessionId* payload*` |
| 2 | StudyEvent | `id* day passed reviews millis shield` |
| 3 | GrammarNote | `ruleId* text* favorite learned` |
| 3 | GrammarProgress | `ruleId* attempts errors stage dueDay` |
| 3 | GrammarSlot | `id payload*` |
| 3 | GrammarPreferences | `id autoSave` |
| 4 | CoursePart | `id* payload*` |
| 4 | Competence | `id* fieldId* skill* attempts errors stage dueDay updatedAt lastKind*` |
| 5 | Journey | `id anchor day combo best comboToday comboXp questXp solved readings hearings rules talks exams finals returns topics millis wins enabled ranks combos achievements chimes design` |
| 5 | Mission | `id* start weekly target* goal reward progress exchanged` |
| 5 | QuestReceipt | `id* day comboXp questXp` |

## Inhalt und Kompatibilität

- `SavedRound.payload` und `GrammarSlot.payload` enthalten die jeweiligen JSON-Checkpoints aus `Checkpoint.kt` und `GrammarProgressRepository.kt`. Sprachslots 1 und 2 stehen für Englisch und Französisch. Bei Grammatik steht je Sprache das ungerade Fach für die aktive, das folgende gerade für die letzte Runde.
- `CoursePart` enthält persönliche Daten. Die Präfixe sind leer für Englisch bzw. `de-fr/` für Französisch. `active` und `last` enthalten CourseRun, `report/<ID>` einen Academy-Bericht, `progress/field/<ID>` einen FieldRecord, `a1/adaptive` die Adaptation und `dialog/<ID>` den DialogCheckpoint. Diese Werte sind eingebettete JSON-Texte. Die globalen Schlüssel unter `celebration/` enthalten Optionen und offene Auswertungen als JSON. `trainer/size` ist eine Dezimalzahl als Text, `trainer/recent/<Kurs>` eine kommagetrennte Liste. `safe/interval` ist OFF, DAILY oder WEEKLY. Die eingebetteten Texte bei einer Übertragung unverändert erhalten. Eine Web-App mit eigener Bearbeitung benötigt zusätzlich die Decoder dieser Domänenmodelle.
- Kursindizes `guide`, Inhalte `field/*`, DictionaryRow, Katalog, Sounddateien und Spracherkennung werden ausgelassen. Nur zu einer begonnenen oder zuletzt ausgewerteten Runde gehörende Aufgaben bleiben Bestandteil des Zustands.
- Lern-XP sind die Summe von LearningHistory.xp. Dazu kommen Journey.comboXp und Journey.questXp. Die Levelkurve verwendet Journey.anchor. Rang, freigeschaltete Profilmotive und Lernpfad werden daraus bzw. aus den Abschlüssen rekonstruiert. QuestReceipt und StudyEvent bleiben als Buchungsbelege erhalten. Eine separate Coin-Währung, Kaufhistorie oder ein zusätzliches Inventar gibt es in 0.16.0 nicht.
- Unbekannte Formate, neuere Schemata, unbekannte Kurse und neuere Paketrevisionen werden abgewiesen. Für frühere Datenbankschemata werden fehlende Grundwerte beim Import ergänzt. Vor 0.16.0 gab es kein öffentliches Luma-Dateiformat. Ein Datenbankabbild ist keine Importdatei.
- Maximal 16 MiB JSON, 250.000 Zeilen und eine Million UTF-16-Codeeinheiten je Textfeld. Bei Überschreitung wird abgebrochen, keine Zeile wird absichtlich abgeschnitten. Bei einer Schemaänderung müssen Feldliste, Decoder, Validierung und Tests vor dem Release aktualisiert werden.

## Dateihülle

| Bytebereich ab 0 | Klartext | Passwortschutz |
| --- | --- | --- |
| 0–5 | ASCII `LUMA1P` | ASCII `LUMA1E` |
| 6–21 | erste 16 Bytes der SHA-256-Prüfsumme | zufälliges Salt, 16 Bytes |
| 22–33 | nächste 12 Bytes der Prüfsumme | zufälliger GCM-Nonce, 12 Bytes |
| ab 34 | 4 restliche Bytes der Prüfsumme, dann ab Byte 38 JSON | Chiffretext, gefolgt von 16 Bytes Authentifizierungstag |

Klartext verwendet SHA-256 der vollständigen JSON-Nutzdaten ohne Dateikopf. Die Prüfsumme ist binär. Sie erkennt beschädigte Daten. Wer die Datei absichtlich ändert, kann die Prüfsumme neu berechnen. Nur vertrauenswürdige Dateien öffnen.

Die Passwortvariante leitet aus dem Passwort (UTF-8, keine Normalisierung) und dem Salt mittels PBKDF2-HMAC-SHA256 mit 600.000 Iterationen 32 Schlüsselbytes ab. AES-256-GCM nutzt die ersten 34 Bytes der Datei unverändert als AAD. Ohne erfolgreich geprüften Tag werden keine Daten verarbeitet. Das Passwort selbst wird nicht gespeichert. Kein automatischer Versuch mit einem schwächeren Verfahren. Siehe [Android-Kryptografieempfehlungen](https://developer.android.com/privacy-and-security/cryptography) und [OWASP zu PBKDF2](https://cheatsheetseries.owasp.org/cheatsheets/Password_Storage_Cheat_Sheet.html#pbkdf2).

## Import

1. Die Dateiquelle liefert einen begrenzten Bytestrom. Der Decoder prüft Hülle, Integrität, Versionen, Spaltentypen, Schlüsselreihenfolge, Wertebereiche, Checkpoints und Berichte. SQL-Bezeichner kommen ausschließlich aus der fest eingebauten Positivliste.
2. Luma sichert den aktuellen Stand in einem eigenen internen Dokument und zeigt die Werte der eingelesenen Kopie. Die Vorschau enthält die Gesamt-XP einschließlich Quest- und Komboboni sowie die Summe der gewerteten Academy-Aufgaben.
3. Erst nach Bestätigung vergleicht Luma den aktuellen Stand mit der Schutzkopie. Bei Änderungen muss die Vorschau neu geöffnet werden. Die Quelle wird beim Bestätigen nicht noch einmal vom Dateianbieter abgefragt.
4. Eine Room-Transaktion ersetzt die persönlichen Zeilen, prüft SQLite und validiert die zurückgelesenen Daten vor dem Commit. Es werden keine Belohnungsereignisse erneut abgespielt. Ein Fehler oder eine Unterbrechung vor dem Commit führt zum Rollback.
