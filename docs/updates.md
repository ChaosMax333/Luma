# Luma über GitHub Releases aktualisieren

## Quelle und Einrichtung

Das Projekt verwendet [ChaosMax333/Luma](https://github.com/ChaosMax333/Luma) auf dem Zweig `main`. In regulären Builds ist `ChaosMax333/Luma` als Quelle voreingestellt. Der zuvor erstellte lokale Build 0.18.0 mit Paketkennung `de.luma` und Android-Versionscode 21 hat noch ein editierbares Quellenfeld. Luma kann beim Start im Hintergrund suchen. Die Lernoberfläche wartet nicht auf das Ergebnis. Während einer Übung wird ein Angebot zurückgestellt, bis eine der Seiten Willkommen, Lernpfad, Profil oder Einstellungen geöffnet ist.

1. Unter **Profil → Einstellungen → App-Updates** die Quelle prüfen. Luma benötigt kein GitHub-Konto und kein Zugriffstoken.
2. Ist das Quellenfeld leer, `ChaosMax333/Luma` ohne die Git-Endung `.git` eintragen und **Quelle speichern** antippen. Erst veröffentlichte [Releases mit APK](https://github.com/ChaosMax333/Luma/releases) stehen der App zur Verfügung. Ein Git-Push allein erzeugt kein Update.
3. **Stable** berücksichtigt reguläre Veröffentlichungen. **Beta** berücksichtigt zusätzlich die als Pre-Release markierten Veröffentlichungen. Beide Kanäle wählen den höchsten passenden Versionscode. Ein Wechsel zu Stable führt zu keinem Downgrade.
4. **Nach Updates suchen** prüft auch dann manuell, wenn **Beim Start suchen** ausgeschaltet ist. Mit leerem Feld und **Quelle entfernen** lässt sich eine selbst eingetragene Quelle entfernen.
5. Version, Änderungen, Build und Größe im Dialog prüfen. Erst **Herunterladen** startet die Übertragung. Falls Android die Installationsfreigabe verlangt, über **Freigabe öffnen** die Quelle für Luma zulassen und zurückkehren. Anschließend **Installieren** wählen und den Android-Dialog bestätigen. Die Freigabe lässt sich danach in Android wieder entziehen.

Luma Core Lab ist ein separater Testbuild. Er hat weder den Updatebereich noch die Installationsberechtigung. Seine APK ist kein Update für die reguläre App.

## Veröffentlichungsformat

Für jede Veröffentlichung den `versionCode` in `app/build.gradle.kts` erhöhen und `versionName` setzen. Versionscodes sind für Stable und Beta gemeinsam strikt aufsteigend zu vergeben. Die folgende Tabelle zeigt das nächste Update nach Build 21.

| GitHub-Feld | Beispiel |
| --- | --- |
| Tag | `v0.18.1` |
| Release-Text | Änderungen für die Nutzer, auf Deutsch |
| Release-Status | Öffentlich und kein Entwurf |
| Pre-Release | Für Beta aktivieren |
| APK als Release-Asset | `Luma-22.apk` mit internem Versionscode 22 |

Der Tag dient der Anzeige. Er beginnt optional mit v oder V, dann mit einer Ziffer, gefolgt von höchstens 79 Zeichen aus Buchstaben, Ziffern, Punkt, Unterstrich, Plus und Bindestrich. Der APK-Name liefert den numerischen Vergleichswert, da die [Release-API](https://docs.github.com/en/rest/releases/releases#list-releases) kein eigenes Android-Feld dafür hat. Ein Build benötigt eine universelle APK. Keine ZIP-Datei, kein AAB und keine Split-APKs. Die Datei muss den Status `uploaded`, eine Größe bis 512 MiB und den von GitHub gelieferten `sha256:`-Digest haben. Fehlende Prüfsummen, unpassende Namen und Entwürfe werden nicht zur Installation angeboten. Für jede Version nur ein passendes Asset und einen eindeutigen Code verwenden.

Die Suche liest bis zu fünf Seiten mit jeweils 30 Einträgen und maximal 4 MiB pro Seite. Sind alle fünf Seiten voll, meldet sie eine unvollständige Suche. Für einen langen Verlauf eignet sich ein eigenes Repository für APK-Releases. Im Dialog erscheinen bis zu 12.000 Zeichen des Release-Texts als Klartext.

## Signatur und Daten

**Für ein Update muss das bisherige Signaturzertifikat erhalten bleiben.** Das gilt auch beim ersten Wechsel von einer lokal installierten Debug-APK. Eine mit einem neuen Release-Schlüssel signierte APK lässt sich nicht über den bisherigen Debug-Build installieren. Den privaten Debug-Schlüssel weder veröffentlichen noch als öffentlichen Produktionsschlüssel verwenden. Bei einem Konflikt die bestehende Installation behalten und die Schlüsselzuordnung klären. Vor wichtigen Versionswechseln empfiehlt sich zusätzlich ein Export mit Luma Safe.

Der Download verwendet die [GitHub-Asset-ID](https://docs.github.com/en/rest/releases/assets#get-a-release-asset) aus derselben Quelle. Luma akzeptiert nur HTTPS und prüft das Ziel jeder Weiterleitung. Temporäre Dateien liegen außerhalb des freigegebenen Pfads. Luma kontrolliert Anzahl der Bytes und SHA-256, dann mit Android die Paketkennung, den tatsächlichen höheren Versionscode, die vollständige Menge aktueller [Signaturzertifikate](https://developer.android.com/reference/android/content/pm/SigningInfo#getApkContentsSigners()) und die Mindest-API. Eine Schlüsselrotation mit abweichenden aktuellen Zertifikaten wird vorsorglich abgelehnt. Eine Prüfsumme allein belegt keine Herausgeberschaft.

Unmittelbar vor der Übergabe wiederholt Luma die Prüfungen. Der [FileProvider](https://developer.android.com/reference/androidx/core/content/FileProvider) gibt nur die ausgewählte Datei über eine temporäre Leseberechtigung frei. Die [Android-Installationsfreigabe](https://developer.android.com/reference/android/content/pm/PackageManager#canRequestPackageInstalls()) und die Bestätigung im Paketinstaller sind getrennte Schritte. Luma führt keine Deinstallation aus. Der Updater ändert keine Room-Tabelle und keine Lern- oder Backupformate. Bestehende Daten bleiben im selben App-Speicher. Künftige Schemaänderungen benötigen weiterhin reguläre Migrationen.

Der Download läuft im ViewModel. Eine Drehung des Geräts kann er überstehen. Nach einem Prozessabbruch erneut suchen. Vollständig geprüfte APKs kann Luma nach erneuter Prüfung wiederverwenden. Beim Start entfernt Luma abgebrochene Downloads und geprüfte Dateien von bereits installierten Builds oder nach einem Tag. Android kann den Cache vorher leeren. Es gibt keinen periodischen Dienst. Ein abgebrochener Netzwerkzugriff kann bis zum Ende des laufenden Lese-Timeouts auslaufen.

## Optionaler Release-Build

Für die Konfiguration der veröffentlichten Alpha-APK 0.18.0 verwende `./gradlew --max-workers=2 -PlumaUpdateRepo= :app:assembleDebug`. Das Quellenfeld bleibt dabei editierbar. Der eigene lokale Debug-Schlüssel ergibt eine andere Signatur als bei der veröffentlichten APK.

Die Voreinstellung kommt aus `gradle.properties`. Mit `-PlumaUpdateRepo=` bleibt das Quellenfeld lokal konfigurierbar. Mit `-PlumaUpdateRepo=Besitzer/Repository` lässt sich für einen Build eine andere Quelle festlegen. Die App erzeugt keine eigenen Schlüssel.

Die [Vorlage für den Signierworkflow](android-release.yml.example) ist inaktiv. Kopiere sie bei Bedarf nach `.github/workflows/android-release.yml`. Der manuell gestartete Workflow verwendet den Standardbranch, JDK 17, Android SDK 35 und die GitHub-Umgebung `release`. Er setzt das aktuelle öffentliche Repository als Quelle. Den Standardbranch und die Umgebung schützen und nur geprüfte Revisionen signieren. Die folgenden Werte gehören ausschließlich in die geschützten Secrets der Umgebung. Der Geheimwert für den Keystore muss in ein einzelnes GitHub-Secret passen.

| Secret | Inhalt |
| --- | --- |
| `LUMA_KEYSTORE_BASE64` | Bestehender Release-Keystore als Base64 |
| `LUMA_STORE_PASSWORD` | Keystore-Passwort |
| `LUMA_KEY_ALIAS` | Alias des Schlüssels |
| `LUMA_KEY_PASSWORD` | Schlüsselpasswort |

Der Workflow führt die lokalen Tests aus, baut die APK, richtet sie aus, signiert und prüft sie. Das Ergebnis liegt sieben Tage als Workflow-Artefakt vor. Die enthaltene APK aus dem Artefakt entnehmen und als einzelne Datei an das gewünschte GitHub Release hängen. Der Workflow erstellt weder das Repository noch eine Veröffentlichung. Vor einer öffentlichen Weitergabe weiterhin alle Ressourcenrechte klären.

## Prüfung

Mit `./gradlew --max-workers=2 -PlumaUpdateRepo= :app:assembleDebug :app:assembleDebugAndroidTest :app:testDebugUnitTest` ohne voreingestellte Netzwerkquelle kompilieren und testen. Die lokalen Tests verwenden synthetische Metadaten, simulierte Netzwerkantworten und temporäre Dateien. Der optionale Gerätetest `de.luma.update.UpdateDeviceTest` prüft die Ablehnung derselben Version und die Grenzen der URI-Freigabe. Er startet keine Installation.

Für eine vollständige Abnahme zwei eigene, gleich signierte Testversionen mit aufsteigenden Codes und ein öffentliches Test-Release verwenden. Auf einem Testgerät die ältere Version mit einem synthetischen Lernstand einrichten. Eine Vorabversion nur im Beta-Kanal anbieten, den Download einmal abbrechen, erneut laden und im Installer bestätigen. Anschließend Version, Einstellungen, XP und gespeicherte Runde vergleichen. Im Flugmodus Start und Lernen erneut prüfen.
