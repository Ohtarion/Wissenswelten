# Wissenswelten

Wissenswelten ist eine offline nutzbare Android-Lernapp für Mathematik, Chemie und Physik. Die Oberfläche verwendet Kotlin, Jetpack Compose und Material 3. Lerninhalte liegen als versionierte JSON-Dateien in den App-Assets und können ohne Änderungen am Kotlin-Code erweitert werden.

## Funktionen

- Drei Lernwelten mit Modulen, Lernzielen, strukturierten Erklärabschnitten und Quizfragen
- 41 Mathematiklektionen in zehn Modulen mit insgesamt 205 Quizfragen
- Erhaltene Einstiegslektionen aus Chemie und Physik; insgesamt 53 Lektionen und 225 Quizfragen im Katalog
- Sofortiges Quizfeedback, zufällige Reihenfolge der Antwortoptionen, XP und einmalige Abschlussboni
- Lokal gespeicherte XP, Abschlüsse und beste Quizresultate
- Interaktives Periodensystem mit 118 Elementen, Suche, Stofffamilienfilter und Detailansicht
- Offlinebetrieb ohne Konto und ohne Netzwerkberechtigung

## Technische Basis

- Android Gradle Plugin 9.5.3
- Gradle Wrapper 9.6.0
- Kotlin 2.2.10 mit Compose Compiler Plugin
- Java/Kotlin Bytecode-Ziel 17
- `compileSdk` und `targetSdk`: 35; `minSdk`: 26
- Compose BOM 2024.12.01, Material 3

Die Konfiguration wurde mit `app:assembleDebug` gebaut. Für lokale Builds werden Android SDK Platform 35 und ein JDK mit Java-17-Kompatibilität benötigt. `local.properties` wird lokal vom Android SDK verwendet und nicht versioniert.

## Projektstruktur

```text
app/src/main/assets/content/
  manifest.json                 # Einstiegspunkt, Lernwelten und Schema-/Content-Version
  mathematics/                  # zehn Module mit Lektionen als JSON
  chemistry/                    # Chemie-Module und Lektionen
  physics/                      # Physik-Module und Lektionen
app/src/main/java/de/wissenswelten/app/
  data/content/                 # AssetContentRepository und ContentValidator
  data/progress/                # Fortschrittsspeicherung mit kompatiblen Preferences-Schlüsseln
  domain/content/               # Inhaltstypen und LearningProgress
  MainActivity.kt               # Compose-Navigation und Darstellung
  Elements.kt                   # Elementdaten des Periodensystems
  PeriodicTableScreen.kt        # Periodensystem-UI

tools/validate_content.py       # Offline-Prüfung aller Content-Dateien
```

`AssetContentRepository` liest das Root-Manifest, danach die Manifestdateien der Lernwelten und die dort referenzierten Moduldateien. Es sortiert Inhalte nach ihrer Manifestreihenfolge und stellt der UI dieselbe Schnittstelle für alle Fächer bereit. Nicht lesbare Module oder einzelne Lektionen werden übersprungen und als `ContentIssue` im Katalog gemeldet; ein defekter Eintrag beendet nicht den App-Prozess. Die Oberfläche rendert die Abschnittstypen wie Definition, Formel, Beispiel, Warnung und Anwendung unterschiedlich.

Der Lernfortschritt ist von den JSON-Inhalten getrennt. Bestehende Preferences-Namen (`learning`, `xp`, `completed`, `best_scores`) und Lektionen-IDs bleiben erhalten; bereits abgeschlossene Lektionen gelten als bereits bonifiziert. Die frühere Physik-ID `phys_v` wird beim Lesen auf `phys_motion` abgebildet.

## Lerninhalte erweitern

Die Anleitung mit JSON-Schema, Arbeitsablauf und einem vollständigen Muster steht in [docs/CONTENT_AUTHORING.md](docs/CONTENT_AUTHORING.md). Ein isoliertes gültiges Beispiel ist unter [docs/example_lesson.json](docs/example_lesson.json) abgelegt.

Nach Änderungen an Inhalten zuerst den Validator ausführen:

```powershell
python tools/validate_content.py
```

Der Validator kontrolliert JSON-Syntax, eindeutige IDs und Reihenfolgen, Modul-/Lektionsreferenzen, Pflichttexte, Abschnittstypen, Quellenlinks sowie Quizantworten. Er prüft außerdem den Mindestumfang von 30 Mathematiklektionen und 150 Mathematikfragen; derzeit enthält die Bibliothek 41 Lektionen und 205 Mathematikfragen.

## Build und Tests unter Windows

Android Studio kann den Projektordner mit `settings.gradle.kts` öffnen und synchronisieren. Über die Kommandozeile:

```powershell
.\gradlew.bat test
.\gradlew.bat assembleDebug
```

Die Debug-APK wird hier erzeugt:

```text
app/build/outputs/apk/debug/app-debug.apk
```

`local.properties` muss auf das lokale Android SDK zeigen und bleibt aus Git ausgeschlossen.

## Fachquellen

Die JSON-Lektionen enthalten pro Thema nachvollziehbare Quellenangaben. Verwendet werden unter anderem [OpenStax College Algebra 2e](https://openstax.org/books/college-algebra-2e/pages/index), [OpenStax Precalculus 2e](https://openstax.org/books/precalculus-2e/pages/index), [OpenStax Calculus Volume 1](https://openstax.org/books/calculus-volume-1/pages/index), [OpenStax Introductory Statistics 2e](https://openstax.org/books/introductory-statistics-2e/pages/index), [MIT OpenCourseWare Linear Algebra](https://ocw.mit.edu/courses/18-06sc-linear-algebra-fall-2011/) und [Serlo Mathematik](https://de.serlo.org/mathe/1385/zahlen-und-groessen). Die Erklärungen sind eigenständig formuliert.

Für die Elementdaten siehe die Hinweise und Quellen in [PeriodicTableScreen.kt](app/src/main/java/de/wissenswelten/app/PeriodicTableScreen.kt) und [Elements.kt](app/src/main/java/de/wissenswelten/app/Elements.kt).
