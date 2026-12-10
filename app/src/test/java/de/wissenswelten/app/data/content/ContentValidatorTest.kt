package de.wissenswelten.app.data.content

import de.wissenswelten.app.domain.content.ContentCatalog
import de.wissenswelten.app.domain.content.Difficulty
import de.wissenswelten.app.domain.content.LearningModule
import de.wissenswelten.app.domain.content.LearningObjective
import de.wissenswelten.app.domain.content.LearningWorld
import de.wissenswelten.app.domain.content.Lesson
import de.wissenswelten.app.domain.content.LessonSection
import de.wissenswelten.app.domain.content.QuizAnswer
import de.wissenswelten.app.domain.content.QuizQuestion
import de.wissenswelten.app.domain.content.SectionType
import org.junit.Assert.assertTrue
import org.junit.Test

class ContentValidatorTest {
    @Test
    fun validCatalogHasNoIssues() {
        val issues = ContentValidator.validate(catalog(listOf(lesson("lesson_a", "functions"))))

        assertTrue(issues.joinToString { it.message }, issues.isEmpty())
    }

    @Test
    fun rejectsUnknownPrerequisite() {
        val invalidLesson = lesson("lesson_a", "functions").copy(
            prerequisiteLessonIds = listOf("missing_lesson")
        )

        val issues = ContentValidator.validate(catalog(listOf(invalidLesson)))

        assertTrue(issues.any { it.message.contains("Unbekannte Voraussetzung") })
    }

    @Test
    fun rejectsCyclicPrerequisites() {
        val first = lesson("lesson_a", "functions").copy(prerequisiteLessonIds = listOf("lesson_b"))
        val second = lesson("lesson_b", "equations").copy(
            prerequisiteLessonIds = listOf("lesson_a"),
            prerequisiteReason = "Die zweite Lektion baut auf dem ersten Begriff auf."
        )

        val issues = ContentValidator.validate(catalog(listOf(first, second)))

        assertTrue(issues.any { it.message.contains("Zyklus") })
    }

    @Test
    fun acceptsAcyclicPrerequisiteChain() {
        val first = lesson("lesson_a", "functions")
        val second = lesson("lesson_b", "equations").copy(
            prerequisiteLessonIds = listOf("lesson_a"),
            prerequisiteReason = "Die zweite Lektion baut auf dem ersten Begriff auf."
        )

        val issues = ContentValidator.validate(catalog(listOf(first, second)))

        assertTrue(issues.joinToString { it.message }, issues.isEmpty())
    }

    @Test
    fun rejectsQuestionWithoutExactlyOneCorrectAnswer() {
        val invalidLesson = lesson("lesson_a", "functions").copy(
            questions = listOf(question("lesson_a_q1", correctAnswers = 0))
        )

        val issues = ContentValidator.validate(catalog(listOf(invalidLesson)))

        assertTrue(issues.any { it.message.contains("Genau eine Antwort") })
    }

    @Test
    fun rejectsDuplicateLessonIdsAcrossModules() {
        val lessons = listOf(
            lesson("same_id", "functions"),
            lesson("same_id", "equations")
        )

        val issues = ContentValidator.validate(catalog(lessons))

        assertTrue(issues.any { it.message.contains("Lektions-ID 'same_id' ist nicht eindeutig") })
    }

    @Test
    fun rejectsNonHttpsSource() {
        val invalidLesson = lesson("lesson_a", "functions").copy(
            sources = listOf(
                de.wissenswelten.app.domain.content.LessonSource(
                    title = "Reference",
                    institution = "Example",
                    url = "http://example.org"
                )
            )
        )

        val issues = ContentValidator.validate(catalog(listOf(invalidLesson)))

        assertTrue(issues.any { it.message.contains("HTTPS") })
    }

    private fun catalog(lessons: List<Lesson>): ContentCatalog {
        val modules = lessons.groupBy(Lesson::moduleId).entries.mapIndexed { index, entry ->
            val moduleId = entry.key
            val moduleLessons = entry.value
            LearningModule(
                id = moduleId,
                worldId = "math",
                title = "Module $moduleId",
                description = "Test module",
                order = index + 1,
                difficulty = Difficulty.BEGINNER,
                lessons = moduleLessons
            )
        }
        val world = LearningWorld(
            id = "math",
            name = "Mathematics",
            emoji = "∑",
            colorHex = "#7856D8",
            description = "Test world",
            order = 1,
            modules = modules
        )
        return ContentCatalog(schemaVersion = 1, contentVersion = "test", worlds = listOf(world))
    }

    private fun lesson(id: String, moduleId: String): Lesson = Lesson(
        id = id,
        worldId = "math",
        moduleId = moduleId,
        title = "Test lesson",
        subtitle = "Test subtitle",
        symbol = "x",
        difficulty = Difficulty.BEGINNER,
        estimatedMinutes = 5,
        order = 1,
        learningObjectives = listOf(LearningObjective("${id}_objective", "Understand the concept")),
        introduction = "A short introduction.",
        sections = listOf(LessonSection(SectionType.CONCEPT, "Concept", "A structured explanation.")),
        summary = listOf("A useful summary."),
        questions = listOf(question("${id}_q1")),
        xpPerCorrect = 5,
        completionBonus = 20,
        sources = emptyList()
    )

    private fun question(id: String, correctAnswers: Int = 1): QuizQuestion = QuizQuestion(
        id = id,
        prompt = "Which answer is correct?",
        answers = listOf(
            QuizAnswer("a1", "Answer one", correctAnswers > 0),
            QuizAnswer("a2", "Answer two", correctAnswers > 1),
            QuizAnswer("a3", "Answer three", false),
            QuizAnswer("a4", "Answer four", false)
        ),
        explanation = "An explanation."
    )
}
