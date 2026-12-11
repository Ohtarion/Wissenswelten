package de.wissenswelten.app.ui.lesson

import de.wissenswelten.app.domain.content.Difficulty
import de.wissenswelten.app.domain.content.LearningObjective
import de.wissenswelten.app.domain.content.LearningProgress
import de.wissenswelten.app.domain.content.Lesson
import de.wissenswelten.app.domain.content.LessonSection
import de.wissenswelten.app.domain.content.QuizAnswer
import de.wissenswelten.app.domain.content.QuizQuestion
import de.wissenswelten.app.domain.content.SectionType
import de.wissenswelten.app.domain.progress.AnswerRewardResult
import de.wissenswelten.app.domain.progress.ProgressRepository
import de.wissenswelten.app.domain.progress.QuizAnswerSelection
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class LessonViewModelTest {
    private val testDispatcher = StandardTestDispatcher()

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun selectingAndSubmittingAnswersPreservesQuizAnswerIdsAndRecordsRewards() =
        runTest(testDispatcher) {
            val repository = RecordingProgressRepository()
            val lesson = testLesson()
            val viewModel = LessonViewModel(
                lesson = lesson,
                contentVersion = "1.2.0",
                progressRepository = repository
            )
            advanceUntilIdle()

            viewModel.selectAnswer("q1_right")
            assertEquals("q1_right", viewModel.uiState.value.selectedAnswerId)
            viewModel.submitOrAdvance()
            advanceUntilIdle()

            assertTrue(viewModel.uiState.value.checked)
            assertEquals(1, viewModel.uiState.value.correctCount)
            assertEquals(5L, repository.progress.value.xp)

            viewModel.submitOrAdvance()
            assertFalse(viewModel.uiState.value.checked)
            assertEquals(1, viewModel.uiState.value.questionIndex)
            assertNull(viewModel.uiState.value.selectedAnswerId)

            viewModel.selectAnswer("q2_wrong")
            viewModel.submitOrAdvance()
            advanceUntilIdle()
            assertEquals(1, viewModel.uiState.value.correctCount)
            assertEquals(5L, repository.progress.value.xp)

            viewModel.submitOrAdvance()
            advanceUntilIdle()
            assertTrue(viewModel.uiState.value.finished)
            assertEquals(25L, repository.progress.value.xp)
            assertEquals(
                listOf(
                    QuizAnswerSelection("vectors_intro", "q_first", "q1_right", "1.2.0", true),
                    QuizAnswerSelection("vectors_intro", "q_second", "q2_wrong", "1.2.0", false)
                ),
                repository.recordedSelections
            )
            assertEquals(repository.recordedSelections, viewModel.uiState.value.submittedAnswers)
        }

    private fun testLesson() = Lesson(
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

    private class RecordingProgressRepository : ProgressRepository {
        private val state = MutableStateFlow(LearningProgress())
        override val progress: StateFlow<LearningProgress> = state.asStateFlow()
        val recordedSelections = mutableListOf<QuizAnswerSelection>()

        override fun load(): LearningProgress = state.value

        override suspend fun recordAttemptAnswer(
            selection: QuizAnswerSelection,
            attemptId: String
        ): AnswerRewardResult {
            recordedSelections += selection
            val amount = if (selection.isCorrect) 5L else 0L
            state.value = state.value.copy(xp = state.value.xp + amount)
            return AnswerRewardResult(amount, false, false)
        }

        override fun finishLesson(
            lesson: Lesson,
            correctAnswers: Int,
            update: (LearningProgress) -> Unit
        ) {
            val current = state.value
            val next = current.copy(
                xp = current.xp + if (lesson.id in current.bonusAwardedLessonIds) 0L else 20L,
                completedLessonIds = current.completedLessonIds + lesson.id,
                bestQuizScores = current.bestQuizScores + (
                    lesson.id to maxOf(current.bestQuizScores[lesson.id] ?: 0, correctAnswers)
                ),
                bonusAwardedLessonIds = current.bonusAwardedLessonIds + lesson.id
            )
            state.value = next
            update(next)
        }

        override suspend fun finishAttempt(
            lesson: Lesson,
            correctAnswers: Int,
            attemptId: String,
            isPerfect: Boolean,
            moduleLessonIds: Map<String, Set<String>>
        ): Long {
            val before = state.value.xp
            finishLesson(lesson, correctAnswers)
            return state.value.xp - before
        }
    }
}
