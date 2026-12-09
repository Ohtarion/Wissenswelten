# Wissenswelten – Android-Projekt (Version 1.1)

Wissenswelten ist eine native Android-Lernapp mit Kotlin und Jetpack Compose. Die Oberfläche ist auf einen spielerischen Einstieg ausgelegt. Die App benötigt zur Laufzeit keine Internetverbindung und fordert keine besonderen Berechtigungen an.

## Zielgerät und technische Basis

- Getestetes Zielprofil: Android 12 (z. B. OPPO CPH2065)
- Mindestversion: Android 8.0 (API 26)
- `compileSdk`: 35
- Kotlin: 2.0.21
- Android Gradle Plugin: 8.7.3
- Jetpack Compose mit Material 3

## Enthaltene Funktionen

- Drei Lernwelten: Mathematik, Chemie und Physik
- 15 Einstiegslektionen mit Erklärungen und Multiple-Choice-Fragen
- XP-Punkte und gespeicherter Abschlussfortschritt
- Interaktives Periodensystem mit allen 118 Elementen
- Elemente über Namen, Symbol oder Ordnungszahl suchen
- Filter für Metalle, Halbmetalle, Nichtmetalle, Halogene und Edelgase
- Elementdetails: Ordnungszahl, Symbol, Name, gerundete Atommasse, Gruppe, Periode und Stofffamilie
- Fortschritt und XP werden lokal auf dem Gerät gespeichert
- Offline nutzbar; kein Konto und keine Netzwerkberechtigung notwendig

## Projektstruktur

- `app/src/main/java/de/wissenswelten/app/MainActivity.kt` – App-Einstieg, Lernwelten, Lektionen und Fortschritt
- `app/src/main/java/de/wissenswelten/app/Elements.kt` – Offline-Datenbasis der 118 Elemente
- `app/src/main/java/de/wissenswelten/app/PeriodicTableScreen.kt` – interaktives Periodensystem und Suche

## APK mit Android Studio erstellen

1. ZIP-Datei entpacken.
2. Android Studio öffnen und **Open** wählen.
3. Den Projektordner `Wissenswelten` auswählen (den Ordner, in dem `settings.gradle.kts` liegt).
4. Beim ersten Start die Gradle-Synchronisierung abwarten. Dafür benötigt Android Studio Internetzugang, um Plugins und Bibliotheken herunterzuladen.
5. Falls Android Studio ein SDK anfordert, Android SDK Platform 35 installieren.
6. **Build → Build Bundle(s) / APK(s) → Build APK(s)** auswählen.
7. Die Debug-APK befindet sich üblicherweise unter `app/build/outputs/apk/debug/app-debug.apk`.
8. Die APK auf das Android-Gerät kopieren und installieren. Gegebenenfalls muss Android die Installation aus dieser Dateiquelle erlauben.

Hinweis: Dieses Projektpaket enthält den vollständigen Quellcode, aber keine bereits gebaute APK und keinen Gradle-Wrapper. Ein Android-SDK und eine APK-Build-Umgebung waren in der Erstellungsumgebung nicht verfügbar; deshalb konnte hier kein Installationspaket erzeugt oder auf einem Gerät getestet werden.

## Datenhinweis zum Periodensystem

Die Elementnamen, Symbole und Ordnungszahlen bilden die 118 von IUPAC anerkannten Elemente ab. Die Atommasse wird als gerundeter Lernwert angezeigt. Eckige Klammern kennzeichnen bei Elementen ohne charakteristische natürliche Isotopenzusammensetzung eine repräsentative Massenzahl eines langlebigen Isotops. Für wissenschaftliche Präzisionswerte bitte die Originaltabellen konsultieren.

Referenzen:

- IUPAC, *Periodic Table of Elements*: https://iupac.org/what-we-do/periodic-table-of-elements/
- NIST, *Periodic Table of the Elements*: https://www.nist.gov/pml/periodic-table-elements
