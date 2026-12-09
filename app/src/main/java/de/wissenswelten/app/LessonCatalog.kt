package de.wissenswelten.app

import androidx.compose.ui.graphics.Color

data class QuizQuestion(
    val prompt: String,
    val choices: List<String>,
    val correctIndex: Int,
    val explanation: String
)

data class Lesson(
    val id: String,
    val title: String,
    val subtitle: String,
    val symbol: String,
    val objective: String,
    val introduction: String,
    val explanation: String,
    val example: String,
    val questions: List<QuizQuestion>,
    val xpPerCorrect: Int = 5,
    val completionBonus: Int = 20
)

data class LearningWorld(
    val id: String,
    val name: String,
    val emoji: String,
    val color: Color,
    val description: String,
    val lessons: List<Lesson>
)

private fun question(prompt: String, correct: String, vararg distractors: String, explanation: String): QuizQuestion {
    val choices = (listOf(correct) + distractors).take(4).shuffled(kotlin.random.Random(prompt.hashCode()))
    return QuizQuestion(prompt, choices, choices.indexOf(correct), explanation)
}

val learningWorlds = listOf(
    LearningWorld(
        id = "math", name = "Mathematik", emoji = "∑", color = Color(0xFFE9DFFF),
        description = "Muster erkennen, Zusammenhänge verstehen",
        lessons = listOf(
            Lesson(
                "math_functions", "Grundlagen der Funktionen", "Eingabe wird Ausgabe", "f(x)",
                "Du kannst erklären, was eine Funktion zuordnet und Funktionswerte bestimmen.",
                "Eine Funktion ist eine eindeutige Zuordnung: Jedem erlaubten Eingabewert wird genau ein Ausgabewert zugeordnet.",
                "Bei der Schreibweise f(x) ist x die Eingabe und f(x) die zugehörige Ausgabe. Eine Funktion kann durch eine Formel, eine Tabelle oder einen Graphen beschrieben werden. Ein x-Wert darf nicht zu zwei verschiedenen y-Werten führen.",
                "Für f(x) = 2x + 3 gilt bei x = 4: f(4) = 2 · 4 + 3 = 11. Im Koordinatensystem liegt der Punkt (4|11) auf dem Graphen.",
                listOf(
                    question("Was beschreibt f(3) bei einer Funktion f?", "Den Ausgabewert zur Eingabe 3", "Die Steigung des Graphen", "Die Eingabe, zu der der Funktionswert 3 ist", explanation = "f(3) bedeutet: Setze 3 als Eingabe ein und lies den zugehörigen Ausgabewert ab oder berechne ihn."),
                    question("Welche Zuordnung ist eine Funktion?", "Jeder x-Wert hat genau einen y-Wert.", "Ein x-Wert hat immer zwei verschiedene y-Werte.", "Jeder y-Wert muss genau einem x-Wert gehören.", explanation = "Entscheidend ist die Eindeutigkeit der Ausgabe für jede erlaubte Eingabe. Verschiedene Eingaben dürfen dieselbe Ausgabe haben."),
                    question("Gegeben ist f(x) = 2x + 3. Wie groß ist f(4)?", "11", "8", "14", explanation = "Setze x = 4 ein: 2 · 4 + 3 = 8 + 3 = 11."),
                    question("Was bedeutet der Punkt (2|5) auf dem Graphen von f?", "f(2) = 5", "f(5) = 2", "Die Steigung ist 2", explanation = "Im Punkt (x|y) steht die erste Koordinate für die Eingabe und die zweite für den Funktionswert."),
                    question("Eine Gerade geht durch (0|1) und (2|5). Welche Steigung hat sie?", "2", "1/2", "4", explanation = "Die Steigung ist die Änderung von y geteilt durch die Änderung von x: (5 − 1) / (2 − 0) = 2.")
                )
            ),
            Lesson("math_n", "Natürliche Zahlen", "ℕ · Zahlen zum Zählen", "ℕ", "Natürliche Zahlen ordnen Mengen.", "Mit natürlichen Zahlen zählen wir Dinge und ordnen Reihenfolgen.", "Die natürlichen Zahlen sind 1, 2, 3, …; je nach Konvention wird die 0 dazugenommen.", "Drei Bücher lassen sich mit der Zahl 3 zählen.", listOf(question("Welche Zahl ist natürlich?", "8", "−3", "2/5", explanation = "Natürliche Zahlen dienen zum Zählen; negative Zahlen und echte Brüche gehören nicht dazu."))),
            Lesson("math_z", "Ganze Zahlen", "ℤ · Unter null und darüber", "ℤ", "Ganze Zahlen auf dem Zahlenstrahl einordnen.", "Ganze Zahlen erweitern das Zählen um Null und negative Werte.", "Die Menge ℤ enthält … −2, −1, 0, 1, 2 …, aber keine Brüche wie 1/2.", "Ein Kontostand von −7 Euro ist eine ganze Zahl.", listOf(question("Welche Zahl ist ganz, aber nicht natürlich?", "−7", "2/3", "√2", explanation = "−7 ist eine negative ganze Zahl. Brüche und irrationale Zahlen sind nicht ganz."))),
            Lesson("math_q", "Rationale Zahlen", "ℚ · Brüche und Verhältnisse", "ℚ", "Rationale Zahlen erkennen.", "Rationale Zahlen beschreiben auch Anteile und Quotienten.", "Eine rationale Zahl lässt sich als Bruch a/b mit ganzen Zahlen und b ≠ 0 schreiben.", "0,75 = 3/4 ist rational.", listOf(question("Welche Zahl ist rational?", "3/5", "π", "√2", explanation = "3/5 ist bereits als Verhältnis zweier ganzer Zahlen geschrieben."))),
            Lesson("math_r", "Reelle Zahlen", "ℝ · Die Zahlengerade", "ℝ", "Rationale und irrationale Zahlen unterscheiden.", "Auf der Zahlengeraden finden auch Zahlen Platz, die keine Brüche sind.", "Die reellen Zahlen umfassen rationale und irrationale Zahlen.", "√2 ist irrational, liegt aber auf der reellen Zahlengeraden.", listOf(question("Welche Menge umfasst rationale und irrationale Zahlen?", "ℝ", "ℕ", "ℤ", explanation = "Die reellen Zahlen bestehen aus rationalen und irrationalen Zahlen."))),
            Lesson("math_c", "Komplexe Zahlen", "ℂ · Reeller und imaginärer Anteil", "ℂ", "Die imaginäre Einheit i einordnen.", "Komplexe Zahlen erweitern die reellen Zahlen.", "Eine komplexe Zahl hat die Form a + bi; die imaginäre Einheit erfüllt i² = −1.", "3 + 2i hat den Realteil 3 und den Imaginärteil 2.", listOf(question("Wie ist i² definiert?", "−1", "0", "1", explanation = "Die imaginäre Einheit i ist gerade so definiert, dass ihr Quadrat −1 ergibt.")))
        )
    ),
    LearningWorld(
        id = "chem", name = "Chemie", emoji = "⚗", color = Color(0xFFD9F4E9),
        description = "Atome, Stoffe und ihre Reaktionen",
        lessons = listOf(
            Lesson(
                "chem_atom", "Aufbau eines Atoms", "Kern und Elektronenhülle", "⚛",
                "Du kannst Protonen, Neutronen und Elektronen unterscheiden und die Neutralität eines Atoms erklären.",
                "Alle Stoffe bestehen aus Atomen. Ein Atom ist winzig, hat aber einen inneren Aufbau aus Kern und Elektronenhülle.",
                "Im Atomkern befinden sich positiv geladene Protonen und ungeladene Neutronen. Negativ geladene Elektronen bilden die Hülle. Bei einem neutralen Atom ist die Zahl der Elektronen gleich der Zahl der Protonen. Fast die gesamte Masse steckt im Kern.",
                "Ein neutrales Kohlenstoff-12-Atom besitzt 6 Protonen, 6 Neutronen und 6 Elektronen. Die Ordnungszahl 6 verrät die Protonenzahl.",
                listOf(
                    question("Wo befinden sich Protonen in einem Atom?", "Im Atomkern", "In der Elektronenhülle", "Zwischen zwei Atomen", explanation = "Protonen und Neutronen bilden gemeinsam den Atomkern."),
                    question("Welche Ladung hat ein Neutron?", "Keine elektrische Ladung", "Positiv", "Negativ", explanation = "Neutronen sind elektrisch neutral. Protonen sind positiv und Elektronen negativ geladen."),
                    question("Wie viele Elektronen hat ein neutrales Atom mit 8 Protonen?", "8", "16", "4", explanation = "Ein neutrales Atom hat gleich viele positive Protonen wie negative Elektronen."),
                    question("Was gibt die Ordnungszahl eines Elements an?", "Die Zahl der Protonen im Kern", "Die Zahl der Neutronen", "Die Zahl aller Teilchen im Atom", explanation = "Die Ordnungszahl ist die Protonenzahl und legt damit die Identität des Elements fest."),
                    question("Zwei Atome haben gleich viele Protonen, aber unterschiedlich viele Neutronen. Was sind sie?", "Isotope desselben Elements", "Verschiedene Elemente", "Ionen mit gleicher Ladung", explanation = "Isotope gehören zum selben Element und unterscheiden sich in der Neutronenzahl.")
                )
            ),
            Lesson("chem_h", "Elementsymbole", "H · Zeichen eines Elements", "H", "Symbole lesen und Elementnamen zuordnen.", "Jedes Element wird mit einem international eindeutigen Symbol abgekürzt.", "Das erste Symbolzeichen ist großgeschrieben; ein mögliches zweites Zeichen ist klein.", "Na steht für Natrium und Fe für Eisen.", listOf(question("Welches Element hat das Symbol H?", "Wasserstoff", "Helium", "Quecksilber", explanation = "H ist das Symbol für Wasserstoff (lateinisch Hydrogenium)."))),
            Lesson("chem_o", "Ordnungszahl", "Z · Zahl der Protonen", "Z", "Die Ordnungszahl im Periodensystem verstehen.", "Die Reihenfolge der Elemente ist nicht zufällig.", "Die Ordnungszahl entspricht der Protonenzahl im Atomkern.", "Sauerstoff hat Ordnungszahl 8 und damit acht Protonen.", listOf(question("Was gibt die Ordnungszahl an?", "Anzahl der Protonen", "Anzahl der Neutronen", "Atommasse in Gramm", explanation = "Die Protonenzahl bestimmt, welches Element vorliegt."))),
            Lesson("chem_period", "Perioden und Gruppen", "Das Periodensystem lesen", "↔", "Perioden und Gruppen unterscheiden.", "Das Periodensystem ordnet Elemente in Zeilen und Spalten.", "Elemente einer Gruppe haben ähnliche Außenelektronen und oft ähnliche chemische Eigenschaften; Perioden sind Zeilen.", "Natrium und Kalium stehen in Gruppe 1 und reagieren beide stark mit Wasser.", listOf(question("Was verbindet Elemente einer Gruppe häufig?", "Ähnliche chemische Eigenschaften", "Gleiche Protonenzahl", "Gleiche Atommasse", explanation = "Ähnliche Valenzelektronen führen oft zu ähnlichen chemischen Eigenschaften."))),
            Lesson("chem_h2o", "Formeln lesen", "H₂O · Indizes verstehen", "H₂O", "Chemische Formeln aus Atomsymbolen lesen.", "Formeln zeigen, welche Atome in einem Teilchen vorkommen.", "Ein tiefgestellter Index gibt die Anzahl des Elementsymbols direkt davor an.", "H₂O enthält zwei Wasserstoffatome und ein Sauerstoffatom.", listOf(question("Was bedeutet die 2 in H₂O?", "Zwei Wasserstoffatome", "Zwei Sauerstoffatome", "Zwei Wassermoleküle", explanation = "Der Index gilt für das unmittelbar vorangehende Symbol H."))),
            Lesson("chem_na", "Natrium", "Na · Ein Element kennenlernen", "Na", "Das Symbol Natrium zuordnen.", "Viele Symbole leiten sich von älteren oder lateinischen Namen ab.", "Natrium ist ein reaktives Alkalimetall mit dem Symbol Na.", "Kochsalz enthält Natrium und Chlor als Ionen Na⁺ und Cl⁻.", listOf(question("Wie lautet das Symbol von Natrium?", "Na", "N", "Nt", explanation = "Na leitet sich vom lateinischen Namen Natrium ab.")))
        )
    ),
    LearningWorld(
        id = "phys", name = "Physik", emoji = "ϟ", color = Color(0xFFFFE8C7),
        description = "Bewegung, Energie und Naturgesetze",
        lessons = listOf(
            Lesson(
                "phys_motion", "Bewegung und Geschwindigkeit", "Strecke pro Zeit", "v",
                "Du kannst mittlere Geschwindigkeit berechnen und Bewegungen mit passenden Einheiten beschreiben.",
                "Wenn sich der Ort eines Körpers mit der Zeit ändert, bewegt er sich. Geschwindigkeit verknüpft zurückgelegte Strecke und benötigte Zeit.",
                "Die mittlere Geschwindigkeit berechnet sich mit v = s/t. Im SI-System wird sie in Metern pro Sekunde (m/s) angegeben. Das Ergebnis beschreibt den Durchschnitt; die momentane Geschwindigkeit kann sich unterwegs ändern.",
                "Ein Rad fährt 150 m in 30 s. Dann ist v = 150 m / 30 s = 5 m/s. Das entspricht 18 km/h.",
                listOf(
                    question("Welche Formel berechnet die mittlere Geschwindigkeit?", "v = s/t", "v = s · t", "v = t/s", explanation = "Geschwindigkeit ist zurückgelegte Strecke geteilt durch die dafür benötigte Zeit."),
                    question("Ein Läufer legt 100 m in 20 s zurück. Wie groß ist seine mittlere Geschwindigkeit?", "5 m/s", "0,2 m/s", "2 000 m/s", explanation = "100 m geteilt durch 20 s ergibt 5 m/s."),
                    question("Was bedeutet eine Geschwindigkeit von 4 m/s?", "Der Ort ändert sich im Mittel um 4 m je Sekunde.", "Der Körper legt immer exakt 4 m zurück.", "Die Beschleunigung beträgt 4 m/s.", explanation = "m/s bedeutet Meter pro Sekunde. Es beschreibt die Strecke je Zeiteinheit, nicht zwingend eine unveränderte Bewegung."),
                    question("Ein Fahrzeug fährt 72 km/h. Welche Geschwindigkeit ist das ungefähr in m/s?", "20 m/s", "72 m/s", "259,2 m/s", explanation = "Zur Umrechnung von km/h in m/s durch 3,6 teilen: 72 / 3,6 = 20."),
                    question("Ein Körper bewegt sich gleichförmig. Was gilt für seine Geschwindigkeit?", "Sie bleibt konstant.", "Sie nimmt jede Sekunde zu.", "Sie ist immer null.", explanation = "Gleichförmige Bewegung bedeutet konstante Geschwindigkeit; in gleichen Zeitabschnitten werden gleiche Strecken zurückgelegt.")
                )
            ),
            Lesson("phys_si", "SI-Basiseinheiten", "m · kg · s · A · K · mol · cd", "SI", "Länge, Masse und Zeit mit SI-Einheiten angeben.", "Ein gemeinsames Einheitensystem macht Messwerte vergleichbar.", "Zu den SI-Basiseinheiten zählen Meter, Kilogramm und Sekunde.", "Die Länge eines Tisches kann als 1,2 m angegeben werden.", listOf(question("Welche Einheit gehört zur Länge?", "Meter (m)", "Kilogramm (kg)", "Sekunde (s)", explanation = "Der Meter ist die SI-Basiseinheit der Länge."))),
            Lesson("phys_f", "Kraft", "F · Newton", "F", "Kräfte und ihre Einheit verstehen.", "Kräfte können Bewegungen ändern oder Körper verformen.", "Die Einheit der Kraft ist Newton (N); 1 N = 1 kg·m/s².", "Eine Kraft kann einen ruhenden Ball in Bewegung setzen.", listOf(question("Wie heißt die SI-Einheit der Kraft?", "Newton", "Joule", "Watt", explanation = "Kraft wird in Newton gemessen."))),
            Lesson("phys_i", "Stromstärke", "I · Ampere", "I", "Die elektrische Stromstärke einordnen.", "Elektrischer Strom beschreibt die Bewegung elektrischer Ladung.", "Die Stromstärke I wird in Ampere (A) gemessen.", "Ein Strom von 0,5 A transportiert pro Sekunde 0,5 Coulomb Ladung.", listOf(question("In welcher Einheit misst man Stromstärke?", "Ampere (A)", "Volt (V)", "Ohm (Ω)", explanation = "Ampere ist die SI-Einheit der elektrischen Stromstärke."))),
            Lesson("phys_lambda", "Wellenlänge", "λ · Abstand gleicher Phase", "λ", "Die Wellenlänge als räumlichen Abstand verstehen.", "Wellen wiederholen ihre Form in Raum und Zeit.", "Die Wellenlänge λ ist der Abstand zwischen benachbarten Punkten gleicher Phase, etwa zwei Wellenbergen.", "Bei gleicher Ausbreitungsgeschwindigkeit hat eine höhere Frequenz eine kürzere Wellenlänge.", listOf(question("Was bezeichnet λ bei einer Welle häufig?", "Die Wellenlänge", "Die elektrische Ladung", "Die Kraft", explanation = "Lambda (λ) ist das gebräuchliche Formelzeichen für die Wellenlänge."))),
            Lesson("phys_energy", "Energie", "J · Fähigkeit, Arbeit zu verrichten", "E", "Energieerhaltung und Energieformen beschreiben.", "Energie tritt in unterschiedlichen Formen auf.", "Energie kann übertragen und umgewandelt werden; in einem abgeschlossenen System bleibt die Gesamtenergie erhalten.", "Beim Fallen wird Lageenergie in Bewegungsenergie umgewandelt.", listOf(question("Was passiert mit der Energie beim Fallen eines Körpers idealisiert?", "Lageenergie wird in Bewegungsenergie umgewandelt.", "Energie verschwindet vollständig.", "Bewegungsenergie wird zu Masse.", explanation = "Die Energieform ändert sich; die Gesamtenergie bleibt erhalten.")))
        )
    )
)
