# Startfehler in Luma 0.1.0

## Befund am Gerät

Auf dem Nothing Phone (3a) mit Android 17 zeigte Luma die Meldung „Lernstand nicht verfügbar“. Logcat enthielt unter dem Tag `Luma` folgenden Stacktrace (gekürzt).

```text
java.util.regex.PatternSyntaxException: Syntax error in regexp pattern near index 9
[{][^}]*}
    at com.android.icu.util.regex.PatternNative.compileImpl(Native Method)
    …
    at kotlin.text.Regex.<init>(Regex.kt:88)
    at de.luma.domain.ExerciseEngine.<init>(ExerciseEngine.kt:41)
    at de.luma.ui.LearningViewModel$load$1.invokeSuspend(LearningViewModel.kt:65)
```

Der Aufruf von `Repository.initialize()` war bereits erfolgreich abgeschlossen. Danach prüfte der Konstruktor der Exercise Engine die Platzhalter der Satzvorlagen. Das letzte schließende Klammerzeichen im regulären Ausdruck stand ohne Maskierung außerhalb einer Zeichenklasse. Die [Android-Implementierung von Pattern](https://android.googlesource.com/platform/prebuilts/fullsdk/sources/+/refs/heads/androidx-constraintlayout-release/android-35/java/util/regex/Pattern.java) verwendet ICU. Mit ICU4C ließ sich der Syntaxfehler an Position 9 lokal als `U_REGEX_RULE_SYNTAX` reproduzieren. Die frühere Testumgebung verwendete für Kotlin-Regex den toleranteren JVM-Parser. Der gemeinsame Fehlerhandler im ViewModel bezeichnete auch Fehler der Engine als Datenbankfehler.

## Korrektur in 0.1.1

- Die Engine prüft beide Sprachen mit wörtlichen Zeichenketten. Sie verlangt je ein `{s}` und `{w}`, entfernt jeweils das erste Vorkommen zur Prüfung und verwirft alle verbleibenden geschweiften Klammern. So bleiben doppelte, unbekannte und unvollständige Platzhalter unzulässig.
- Das ViewModel erstellt Room und Repository innerhalb der Fehlerbehandlung. Bei Fehlern stehen Phase, Exception-Klasse und Stacktrace in Logcat. Die Oberfläche nennt den betroffenen Schritt und bietet einen erneuten Versuch an.
- Die Room-Datenbank bleibt `luma.db` mit Schema 1 und dem Identitätshash `3e6a732b1d337831009b1b6f5f721cce`. Der Schemaexport ist unverändert. Eine Migration ist nicht erforderlich. Es gibt keinen destruktiven Fallback.
- Die Transaktion schreibt sieben Katalogtabellen mit stabilen IDs und legt Einstellungen nur an, wenn sie fehlen. Beim Erststart entstehen zwei Sprachen, ein Kurs, vier Einheiten, acht Lektionen, 40 Vokabeln, vier Grammatikregeln und 48 Vorlagen. Fortschritt, Verlauf, Streak und Abzeichen bleiben beim Laden erhalten.

## Prüfung und Diagnose

```sh
./gradlew assembleDebug testDebugUnitTest lintDebug assembleDebugAndroidTest
adb logcat -d -s Luma:D
```

Die Geräteprüfung verwendet eine separate Datenbank mit zufälligem Namen und entfernt nur diese Testdatei. Die installierte App kann mit `adb install -r app/build/outputs/apk/debug/app-debug.apk` aktualisiert werden. Die App-Daten müssen dafür weder gelöscht noch zurückgesetzt werden.

## Ergebnis auf dem Nothing Phone (3a)

Das Update von 0.1.0 auf 0.1.1 (Versionscode 2) wurde mit identischer Signatur auf Android 17 (API 37) installiert. `FirstStartDeviceTest` hat mit einer frischen Datenbank den Kurs geladen, die Engine initialisiert und für jede Lektion eine Runde erzeugt. Das Testergebnis war `OK (1 test)`. Die separate Test-App wurde anschließend entfernt.

Beim Kaltstart mit der bereits vorhandenen Datenbank meldete die aktualisierte App folgende Schritte in Logcat.

```text
Room opened luma.db schema=1
Catalog committed: lessons=8, words=40, templates=48
Exercise engine ready
First learning state ready
```

Der Hash der auf dem Telefon installierten Debug-APK ist `621623df310555b5a74e2e470ebea0a5210ccdca40e876ecfbcd6be63f74ad8e` (SHA-256).
