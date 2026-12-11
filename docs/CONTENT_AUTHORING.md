# Content Authoring

Lerninhalte liegen unter `app/src/main/assets/content/`. Die App lädt sie über `AssetContentRepository`; UI und Fortschrittssystem hängen nicht von Dateinamen oder einer bestimmten Moduldatei ab.

## Dateien und Referenzen

- Das Root-Manifest `content/manifest.json` listet Lernwelten und die Content-Version.
- Ein Lernwelt-Manifest enthält `schemaVersion`, `worldId` und geordnete Module.
- Ein Modul-Eintrag besitzt `id`, `title`, `description`, `order`, `difficulty`, `file` und `lessonIds`.
- Die referenzierte Moduldatei verwendet dieselbe Modul-ID und enthält ein `lessons`-Array.
- Lektions-IDs sind dauerhaft: XP, Quizresultate, Abschlüsse und Abschlussboni werden nach diesen IDs gespeichert.

Für eine neue Lektion in einem Modul: Lektion in die Moduldatei einfügen, die ID in `lessonIds` ergänzen und eine eindeutige Reihenfolge vergeben. Für ein neues Modul: neue JSON-Datei anlegen und die Metadaten samt IDs in das Lernwelt-Manifest eintragen. Neue Lernwelten benötigen zusätzlich ein Root-Manifest-Element und ein Lernwelt-Manifest.

## Lineare Algebra in Version 1.3

Der Pfad verwendet sechs Module in dieser Reihenfolge:

1. `linear_algebra`: Vektoren, Linearkombinationen, Spann und Basis
2. `linear_transformations`: lineare Abbildungen, Matrizen, Verkettung und 3D
3. `linear_systems`: Determinante, Inverse, Spaltenraum, Kern, Rang und Cramersche Regel
4. `vector_products`: Skalarprodukt, Dualität und Kreuzprodukt
5. `eigenvalues`: Basiswechsel und Eigenwerte
6. `abstract_vector_spaces`: Funktionen als Vektoren und lineare Operatoren

Die Reihenfolge der 20 Lektionen folgt den 16 bereitgestellten Transkripten. Inhalte sind eigenständig formuliert; der offizielle Themenüberblick ist [3Blue1Brown – Linear Algebra](https://www.3blue1brown.com/topics/linear-algebra). Bestehende IDs wie `vectors_intro`, `matrices_intro`, `determinants_linear_systems` und `dot_product` bleiben unverändert.

## Lektion und Lernpfad

Eine vollständige Lektion enthält:

- `id`, `worldId`, `moduleId`, Titel, Untertitel, Symbol und Schwierigkeitsgrad
- `estimatedMinutes` und eine eindeutige `order`
- `learningObjectives`, Einführung, strukturierte `sections` und Zusammenfassung
- mindestens fünf Quizfragen mit vier Optionen, genau einer richtigen Antwort und Erklärung
- nachvollziehbare `sources`

Die Gamification-Vergütung ist zentral in `XpRewardPolicy` definiert. Ältere JSON-Felder wie `xpPerCorrect` und `completionBonus` können in bestehenden Inhalten verbleiben, steuern aber keine XP. Frage- und Lektions-IDs sind dauerhaft und müssen stabil bleiben.

Abschnittstypen sind `CONCEPT`, `DEFINITION`, `FORMULA`, `EXAMPLE`, `EXPLANATION`, `KEY_POINT`, `WARNING` und `APPLICATION`. Schreibe Formeln als umbrechbaren Text mit Zeichen wie `x²`, `√x`, `∑`, `π` und `Δx`.

Voraussetzungen sind optionale Lektions-IDs:

```json
"prerequisites": ["vectors_intro"],
"prerequisiteReason": "Die Komponentenrechnung wird gebraucht, um gewichtete Vektorsummen zu bilden."
```

Wenn eine Lektion Voraussetzungen aufführt, muss eine konkrete fachliche Begründung angegeben sein. Voraussetzungen müssen auf existierende Lektionen zeigen und einen gerichteten azyklischen Graphen bilden. Abgeschlossene Lektionen werden von der App auch dann weiterhin geöffnet, wenn später Voraussetzungen ergänzt werden.

## Visuelle Komponenten

Das optionale Feld `visualization` verbindet eine Lektion mit einer wiederverwendbaren Compose-Ansicht:

- `VECTOR_ADDITION`: 2D-Koordinatenebene und einstellbare Linearkombination
- `LINEAR_TRANSFORMATION`: Matrixeditor, Basisvektoren und transformiertes Gitter
- `DETERMINANT`: Einheitsquadrat, transformierte Fläche, Orientierung und Determinantenwert
- `EIGENVECTOR`: Eigenrichtungen und ihre Bilder unter einer konkreten Matrix

Die Formeln, Koordinaten und Zahlenwerte in der Visualisierung müssen aus denselben Eingangsdaten berechnet werden. Dekorative Graphen ohne mathematische Verbindung zum Inhalt gehören nicht in diese Felder.

## Quizfragen

Jede Frage benötigt eine eindeutige `id`, `prompt`, `answers` und eine `explanation`. Verwende vier eigenständige Optionen. Genau ein Eintrag hat `isCorrect: true`; falsche Optionen sollen plausible Denkfehler abbilden. Die UI mischt Antworten beim Laden, daher darf der richtige Schlüssel nicht an einer festen Position vorausgesetzt werden.

Prüfe Rechenaufgaben und Erklärungen: Ergebnis, Vorzeichen und Einheiten müssen übereinstimmen. Fragen sollen Anwendung und Verständnis abfragen, nicht nur Begriffe wiederholen.

## Quellen

Quellen sind pro Lektion ein Array aus `title`, `institution`, `url` und optional `chapter`. Trage nur tatsächlich konsultierte Quellen ein und verwende HTTPS. Formuliere Erklärungen eigenständig und kopiere keine langen Passagen aus Lehrwerken oder Transkripten.

## Vollständiges Muster

[docs/example_lesson.json](example_lesson.json) zeigt eine vollständige Lektion mit Lernzielen, Abschnitten, fünf Quizfragen und Quelle. Für einen linearen Algebra-Inhalt können zusätzlich `prerequisites`, `prerequisiteReason` und eines der Visualisierungsfelder ergänzt werden.

## Validieren und bauen

Im Projektverzeichnis ausführen:

```powershell
python tools/validate_content.py
.\gradlew.bat test
.\gradlew.bat assembleDebug
```

Der Content-Validator prüft Syntax, IDs, Referenzen, Reihenfolgen, Pflichtfelder, Abschnittstypen, Voraussetzungen, Zyklen, XP-Werte, Quizantworten und Quellen. Fehler in Assets werden zur Laufzeit als `ContentIssue` behandelt; betroffene Module oder Lektionen können übersprungen werden, ohne die gesamte App zu beenden.

## Fortschritt und XP

XP und nutzerspezifischer Fortschritt gehören ausschließlich in die lokale Progress-Speicherung, nie ins Content-JSON. Room speichert das unveränderliche XP-Eventjournal und Reward-Claims; SharedPreferences bleiben für Abschlüsse und beste Quizresultate zuständig. Ändere daher bei einer Textkorrektur oder Umbenennung nicht die ID einer veröffentlichten Lektion.
