# Wissenswelten

Wissenswelten ist eine offline nutzbare Android-Lernapp für Mathematik, Chemie und Physik. Die Oberfläche verwendet Kotlin, Jetpack Compose und Material 3. Lerninhalte liegen als versionierte JSON-Dateien in den App-Assets und können unabhängig von der UI ergänzt werden.

## Funktionen

- Drei Lernwelten mit Modulen, Lernzielen, strukturierten Erklärabschnitten und Quizfragen
- 57 Mathematiklektionen in 15 Modulen mit insgesamt 305 Quizfragen
- Lineare Algebra als Lernpfad mit sechs aufeinander aufbauenden Modulen, 20 Lektionen und 120 Fragen
- Chemie- und Physiklektionen sowie das interaktive Periodensystem mit 118 Elementen
- Sofortiges Quizfeedback und lokale Gamification mit XP, Levels, Tagesziel, Level-up-Erlebnis, XP-Verlauf sowie einmaligen Lektion- und Modulboni
- Lokal gespeicherte Gamification-Events und Claims in Room; Lernfortschritt und Quiz-Bestresultate bleiben in SharedPreferences
- Voraussetzungssperren mit Begründung; abgeschlossene Lektionen bleiben stets wiederholbar
- Vektoraddition, editierbare 2D-Matrizen, Transformationen, Determinantenflächen und Eigenrichtungen als Compose-Visualisierungen
- Offlinebetrieb ohne Konto und ohne Netzwerkberechtigung

Der gesamte Katalog umfasst 69 Lektionen und 325 Quizfragen; davon entfallen 57 Lektionen und 305 Fragen auf Mathematik. Die Lineare Algebra orientiert sich didaktisch an den bereitgestellten 16 Transkripten von *3Blue1Brown – Essence of Linear Algebra*. Alle Erklärungen und Aufgaben sind eigenständig formuliert.

## Technische Basis

- Android Gradle Plugin 9.5.3
- Gradle Wrapper 9.6.0
- Kotlin 2.2.10 mit Compose Compiler Plugin
- Java/Kotlin Bytecode-Ziel 17
- `compileSdk` und `targetSdk`: 35; `minSdk`: 26
- Compose BOM 2024.12.01, Material 3
- App-Version: 1.3.1 (versionCode 5)

Für lokale Builds werden Android SDK Platform 35 und ein JDK mit Java-17-Kompatibilität benötigt. `local.properties` bleibt lokal und ist von Git ausgeschlossen.

## Projektstruktur

```text
app/src/main/assets/content/
  manifest.json                 # Einstiegspunkt, Lernwelten und Content-Version
  mathematics/                  # Module und Lektionen als JSON
    linear_algebra.json         # Vektoren, Linearkombinationen und Basis
    linear_transformations.json # Transformationen und Matrizen
    linear_systems.json         # Determinanten, Rang und Gleichungssysteme
    vector_products.json        # Skalarprodukt, Dualität und Kreuzprodukt
    eigenvalues.json            # Basiswechsel und Eigenwerte
    abstract_vector_spaces.json # Funktionen und abstrakte Räume
  chemistry/                    # Chemie-Module und Lektionen
  physics/                      # Physik-Module und Lektionen
app/src/main/java/de/wissenswelten/app/
  data/content/                 # AssetContentRepository und ContentValidator
  data/progress/                # SharedPreferences-Lernfortschritt und Room-XP-Journal
  domain/content/               # Inhaltstypen, Lernpfad und Fortschritt
  ui/math/                      # Wiederverwendbare Compose-Visualisierungen
  MainActivity.kt               # Compose-Navigation und Lektionen
  Elements.kt                   # Elementdaten des Periodensystems
  PeriodicTableScreen.kt        # Periodensystem-UI

docs/CONTENT_AUTHORING.md       # Anleitung für neue Lerninhalte
tools/validate_content.py       # Offline-Prüfung aller Content-Dateien
```

## Wissensarchitektur

`AssetContentRepository` liest das Root-Manifest, danach die Lernwelt-Manifeste und die referenzierten Moduldateien. Es liefert für alle Lernwelten dieselben Domain-Modelle. Nicht lesbare Module oder einzelne Lektionen werden übersprungen und als `ContentIssue` gemeldet; ein defekter Eintrag beendet nicht den App-Prozess.

Eine Lektion kann Voraussetzungen über stabile Lektions-IDs angeben. Der Validator prüft unbekannte IDs und Zyklen. Die UI zeigt bei gesperrten Lektionen sowohl die fehlenden Themen als auch den fachlichen Grund. Abgeschlossene Lektionen bleiben unabhängig von neuen Voraussetzungen geöffnet.

Die Visualisierungen werden über das optionale JSON-Feld `visualization` gewählt. Unterstützt werden `VECTOR_ADDITION`, `LINEAR_TRANSFORMATION`, `DETERMINANT` und `EIGENVECTOR`. Matrixwerte und Flächen werden aus denselben Zahlen berechnet, die in der Darstellung angezeigt werden.

Der Lernfortschritt ist vom Content getrennt. Bestehende Preferences-Namen (`learning`, `xp`, `completed`, `best_scores`) und die vorhandenen Lektions-IDs bleiben erhalten. Beim ersten Start von Version 1.3 wird der bisherige XP-Bestand einmalig in Room übernommen; danach ist Room die Quelle der Lifetime-XP. Vorherige Abschlüsse werden als historische Claims übernommen und nicht erneut vergütet. Neue XP-Regeln liegen zentral in `XpRewardPolicy`; ältere JSON-Felder wie `xpPerCorrect` und `completionBonus` steuern keine XP. Die frühere Physik-ID `phys_v` wird beim Lesen auf `phys_motion` abgebildet.

## Inhalte ergänzen und prüfen

Die Anleitung mit Modulreihenfolge, JSON-Feldern, Lernvoraussetzungen, Visualisierungstypen, Quellenpflege und Quizregeln steht in [docs/CONTENT_AUTHORING.md](docs/CONTENT_AUTHORING.md). Ein vollständiges JSON-Muster befindet sich in [docs/example_lesson.json](docs/example_lesson.json).

Nach Content-Änderungen ausführen:

```powershell
python tools/validate_content.py
```

Der Validator prüft JSON-Syntax, eindeutige IDs und Reihenfolgen, Modul- und Voraussetzung-Referenzen, Zyklen, Pflichttexte, Abschnittstypen, Quellenlinks sowie Quizantworten. Er kontrolliert außerdem den vorgesehenen Mindestumfang der Mathematikbibliothek.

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

`local.properties` muss auf das lokale Android SDK zeigen und wird nicht versioniert.

## Fachquellen

Die lineare-Algebra-Lernstrecke nutzt die bereitgestellten Transkripte als didaktische Referenz und verweist auf [3Blue1Brown – Linear Algebra](https://www.3blue1brown.com/topics/linear-algebra). Weitere Mathematikquellen sind unter anderem [OpenStax College Algebra 2e](https://openstax.org/books/college-algebra-2e/pages/index), [OpenStax Precalculus 2e](https://openstax.org/books/precalculus-2e/pages/index), [OpenStax Calculus Volume 1](https://openstax.org/books/calculus-volume-1/pages/index), [OpenStax Introductory Statistics 2e](https://openstax.org/books/introductory-statistics-2e/pages/index), [MIT OpenCourseWare Linear Algebra](https://ocw.mit.edu/courses/18-06sc-linear-algebra-fall-2011/) und [Serlo Mathematik](https://de.serlo.org/mathe/1385/zahlen-und-groessen). Die Erklärungen sind eigenständig formuliert.

Für die Elementdaten siehe die Hinweise und Quellen in [PeriodicTableScreen.kt](app/src/main/java/de/wissenswelten/app/PeriodicTableScreen.kt) und [Elements.kt](app/src/main/java/de/wissenswelten/app/Elements.kt).
