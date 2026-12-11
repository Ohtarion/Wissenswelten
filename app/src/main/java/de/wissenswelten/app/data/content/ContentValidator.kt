package de.wissenswelten.app.data.content

import de.wissenswelten.app.domain.content.ContentCatalog
import de.wissenswelten.app.domain.content.ContentIssue
import de.wissenswelten.app.domain.content.Lesson
import de.wissenswelten.app.domain.content.LearningWorld

object ContentValidator {
    fun validate(catalog: ContentCatalog): List<ContentIssue> {
        val issues = mutableListOf<ContentIssue>()
        fun issue(source: String, message: String) {
            issues += ContentIssue(source, message)
        }
        if (catalog.schemaVersion != 1) issue("manifest.json", "Nicht unterstützte Schema-Version ${catalog.schemaVersion}.")
        if (catalog.worlds.isEmpty()) issue("manifest.json", "Es ist keine gültige Lernwelt verfügbar.")
        duplicate(catalog.worlds.map { it.id }, "manifest.json", "Lernwelt-ID", ::issue)
        duplicate(
            catalog.worlds.flatMap { world -> world.modules.map { it.id } },
            "catalog",
            "Modul-ID",
            ::issue
        )

        val allLessons = catalog.worlds.flatMap(LearningWorld::lessons)
        val lessonsById = allLessons.associateBy(Lesson::id)
        val lessonIds = allLessons.map(Lesson::id).toSet()
        duplicate(
            allLessons.flatMap { lesson ->
                lesson.questions.map { question -> "${lesson.id}:${question.id}" }
            },
            "catalog",
            "Lektions-/Fragen-Schlüssel",
            ::issue
        )

        catalog.worlds.forEach { world ->
            val worldSource = "world:${world.id}"
            if (world.name.isBlank() || world.description.isBlank()) issue(worldSource, "Name und Beschreibung sind Pflichtfelder.")
            if (!world.colorHex.matches(Regex("#[0-9A-Fa-f]{6}"))) issue(worldSource, "Farbe muss ein Hexwert im Format #RRGGBB sein.")
            if (world.modules.isEmpty()) issue(worldSource, "Die Lernwelt enthält keine gültigen Module.")
            duplicate(world.modules.map { it.id }, worldSource, "Modul-ID", ::issue)
            duplicate(world.modules.map { it.order }, worldSource, "Modul-Reihenfolge", ::issue)

            world.modules.forEach { module ->
                val moduleSource = "module:${world.id}/${module.id}"
                if (module.worldId != world.id) issue(moduleSource, "worldId verweist auf eine andere Lernwelt.")
                if (module.title.isBlank() || module.description.isBlank()) issue(moduleSource, "Modultitel und Beschreibung sind Pflichtfelder.")
                if (module.lessons.isEmpty()) issue(moduleSource, "Das Modul enthält keine gültigen Lektionen.")
                duplicate(module.lessons.map { it.id }, moduleSource, "Lektions-ID", ::issue)
                duplicate(module.lessons.map { it.order }, moduleSource, "Lektions-Reihenfolge", ::issue)

                module.lessons.forEach { lesson ->
                    val lessonSource = "lesson:${lesson.id}"
                    if (lesson.worldId != world.id || lesson.moduleId != module.id) {
                        issue(lessonSource, "Lernwelt- oder Modulreferenz stimmt nicht.")
                    }
                    if (lesson.title.isBlank() || lesson.introduction.isBlank()) issue(lessonSource, "Titel und Einführung sind Pflichtfelder.")
                    if (lesson.estimatedMinutes <= 0) issue(lessonSource, "estimatedMinutes muss positiv sein.")
                    if (lesson.learningObjectives.isEmpty()) issue(lessonSource, "Mindestens ein Lernziel ist erforderlich.")
                    if (lesson.sections.isEmpty()) issue(lessonSource, "Mindestens ein strukturierter Abschnitt ist erforderlich.")
                    if (lesson.summary.isEmpty()) issue(lessonSource, "Mindestens ein Zusammenfassungspunkt ist erforderlich.")
                    if (lesson.questions.isEmpty()) issue(lessonSource, "Mindestens eine Quizfrage ist erforderlich.")
                    if (lesson.xpPerCorrect <= 0 || lesson.completionBonus < 0) issue(lessonSource, "XP-Werte sind ungültig.")
                    duplicate(lesson.questions.map { it.id }, lessonSource, "Fragen-ID", ::issue)
                    duplicate(lesson.prerequisiteLessonIds, lessonSource, "Voraussetzungs-ID", ::issue)
                    if (lesson.prerequisiteLessonIds.isNotEmpty() && lesson.prerequisiteReason.isBlank()) {
                        issue(lessonSource, "Pflichtvoraussetzungen benötigen eine didaktische Begründung.")
                    }
                    lesson.prerequisiteLessonIds.forEach { prerequisiteId ->
                        if (prerequisiteId == lesson.id) {
                            issue(lessonSource, "Eine Lektion darf sich nicht selbst voraussetzen.")
                        } else if (prerequisiteId !in lessonIds) {
                            issue(lessonSource, "Unbekannte Voraussetzung '$prerequisiteId'.")
                        }
                    }

                    lesson.questions.forEach { question ->
                        val questionSource = "question:${question.id}"
                        if (question.prompt.isBlank() || question.explanation.isBlank()) issue(questionSource, "Aufgabenstellung und Lösungserklärung sind Pflichtfelder.")
                        if (question.answers.size < 4) issue(questionSource, "Quizfragen benötigen mindestens vier Antwortmöglichkeiten.")
                        if (question.answers.count { it.isCorrect } != 1) issue(questionSource, "Genau eine Antwort muss korrekt sein.")
                        if (question.answers.count { !it.isCorrect } < 2) issue(questionSource, "Mindestens zwei falsche Antwortmöglichkeiten sind erforderlich.")
                        if (question.answers.any { it.text.isBlank() }) issue(questionSource, "Antworttexte dürfen nicht leer sein.")
                        duplicate(question.answers.map { it.id }, questionSource, "Antwort-ID", ::issue)
                    }
                    lesson.sources.forEach { source ->
                        if (!source.url.startsWith("https://")) issue(lessonSource, "Quellen-URLs müssen HTTPS verwenden: ${source.title}")
                    }
                }
            }
        }

        // Prerequisites form a directed acyclic graph so the learning path cannot deadlock.
        val visitState = mutableMapOf<String, Int>()
        val cycleMembers = mutableSetOf<String>()
        fun visit(lessonId: String, path: MutableList<String>) {
            when (visitState[lessonId]) {
                1 -> {
                    val cycleStart = path.indexOf(lessonId).coerceAtLeast(0)
                    cycleMembers += path.drop(cycleStart)
                    return
                }
                2 -> return
            }
            visitState[lessonId] = 1
            path += lessonId
            lessonsById[lessonId]?.prerequisiteLessonIds
                ?.filter(lessonsById::containsKey)
                ?.forEach { visit(it, path) }
            path.removeAt(path.lastIndex)
            visitState[lessonId] = 2
        }
        lessonIds.forEach { visit(it, mutableListOf()) }
        cycleMembers.forEach { id ->
            issue("lesson:$id", "Pflichtvoraussetzungen enthalten einen Zyklus.")
        }

        duplicate(allLessons.map(Lesson::id), "catalog", "Lektions-ID", ::issue)
        return issues
    }

    private fun duplicate(
        values: List<Any>,
        source: String,
        label: String,
        report: (String, String) -> Unit
    ) {
        values.groupingBy { it }.eachCount().filterValues { it > 1 }.keys.forEach {
            report(source, "$label '$it' ist nicht eindeutig.")
        }
    }
}
