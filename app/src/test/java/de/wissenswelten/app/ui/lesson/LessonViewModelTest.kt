package de.wissenswelten.app.ui.lesson

import de.wissenswelten.app.domain.content.Difficulty
import de.wissenswelten.app.domain.content.LearningObjective
import de.wissenswelten.app.domain.content.LearningProgress
import de.wissenswelten.app.domain.content.Lesson
import de.wissenswelten.app.domain.content.LessonSection
import de.wissenswelten.app.domain.content.QuizAnswer
import de.wissenswelten.app.domain.content.QuizQuestion
import de.wissenswelten.app.domain.content.SectionType
import de.wissenswelten.app.domain.progress.ProgressRepository
import de.wissenswelten.app.domain.progress.QuizAnswerSelection
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LessonViewModelTest {

    @Test
    fun selectingAndSubmittingAnswersPreservesQuizAnswerIdsAndAwardsLegacyXp() {
        val repository = RecordingProgressRepository()
        val lesson = Lesson(
            id = "vectors_intro",
            worldId = "math",
            moduleId = "linear_algebra",
            title = "Vektoren",
            subtitle = "Grundlagen",
            symbol = "v",
            difficulty = Difficulty.BEGINNER,
            estimatedMinutes = 8,
            order = 1,
            learningObjectives = listOf(LearningObjective("obj1", "Understand vectors")),
            introduction = "Intro",
            sections = listOf(LessonSection(SectionType.CONCEPT, "Concept", "Content")),
            summary = listOf("Summary"),
            questions = listOf(
                QuizQuestion(
                    id = "q_first",
                    prompt = "Question 1",
                    // Shuffled order: correct answer is at index 2 with explicit id.
                    answers = listOf(
                        QuizAnswer("q1_wrong_a", "Wrong A", false),
                        QuizAnswer("q1_wrong_b", "Wrong B", false),
                        QuizAnswer("q1_right", "Right", true),
                        QuizAnswer("q1_wrong_c", "Wrong C", false)
                    ),
                    explanation = "Because"
                ),
                QuizQuestion(
                    id = "q_second",
                    prompt = "Question 2",
                    answers = listOf(
                        QuizAnswer("q2_wrong", "Wrong", false),
                        QuizAnswer("q2_right", "Right", true),
                        QuizAnswer("q2_wrong_2", "Wrong 2", false),
                        QuizAnswer("q2_wrong_3", "Wrong 3", false)
                    ),
                    explanation = "Because 2"
                )
            ),
            xpPerCorrect = 5,
            completionBonus = 20,
            sources = emptyList()
        )

        val viewModel = LessonViewModel(
            lesson = lesson,
            contentVersion = "1.2.0",
            progressRepository = repository
        )

        // Question 1: select correct answer by its QuizAnswer.id
        viewModel.selectAnswer("q1_right")
        assertEquals("q1_right", viewModel.uiState.value.selectedAnswerId)
        viewModel.submitOrAdvance()

        assertTrue(viewModel.uiState.value.checked)
        assertEquals(1, viewModel.uiState.value.correctCount)
        assertEquals(5, repository.progress.value.xp)

        // Advance to Question 2
        viewModel.submitOrAdvance()
        assertFalse(viewModel.uiState.value.checked)
        assertEquals(1, viewModel.uiState.value.questionIndex)
        assertNull(viewModel.uiState.value.selectedAnswerId)

        // Question 2: select wrong answer by its QuizAnswer.id
        viewModel.selectAnswer("q2_wrong")
        viewModel.submitOrAdvance()
        assertEquals(1, viewModel.uiState.value.correctCount)
        assertEquals(5, repository.progress.value.xp)

        // Finish lesson
        viewModel.submitOrAdvance()
        assertTrue(viewModel.uiState.value.finished)
        assertEquals(25, repository.progress.value.xp)
        assertEquals(
            listOf(
                QuizAnswerSelection("vectors_intro", "q_first", "q1_right", "1.2.0", true),
                QuizAnswerSelection("vectors_intro", "q_second", "q2_wrong", "1.2.0", false)
            ),
            repository.recordedSelections
        )
        assertEquals(
            repository.recordedSelections,
            viewModel.uiState.value.submittedAnswers
        )
    }

    private class RecordingProgressRepository : ProgressRepository {
        private val _progress = MutableStateFlow(LearningProgress())
        override val progress: StateFlow<LearningProgress> = _progress.asStateFlow()

        val recordedSelections = mutableListOf<QuizAnswerSelection>()

        override fun load(): LearningProgress = _progress.value

        override fun recordAnswer(selection: QuizAnswerSelection, xpPerCorrect: Int): LearningProgress {
            recordedSelections += selection
            if (selection.isCorrect) {
                addAnswerXp(xpPerCorrect)
            }
            return _progress.value
        }

        override fun addAnswerXp(amount: Int, update: (LearningProgress) -> Unit) {
            val next = _progress.value.let { it.copy(xp = it.xp + amount) }
            _progress.value = next
            update(next)
        }

        override fun finishLesson(lesson: Lesson, correctAnswers: Int, update: (LearningProgress) -> Unit) {
            val current = _progress.value
            val alreadyAwarded = lesson.id in current.bonusAwardedLessonIds
            val next = current.copy(
                xp = current.xp + if (alreadyAwarded) 0 else lesson.completionBonus,
                completedLessonIds = current.completedLessonIds + lesson.id,
                bestQuizScores = current.bestQuizScores + (
                    lesson.id to maxOf(current.bestQuizScores[lesson.id] ?: 0, correctAnswers)
                ),
                bonusAwardedLessonIds = current.bonusAwardedLessonIds + lesson.id
            )
            _progress.value = next
            update(next)
        }
    }
}
