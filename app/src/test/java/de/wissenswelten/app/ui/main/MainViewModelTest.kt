package de.wissenswelten.app.ui.main

import de.wissenswelten.app.data.content.ContentRepository
import de.wissenswelten.app.domain.content.ContentCatalog
import de.wissenswelten.app.domain.content.Difficulty
import de.wissenswelten.app.domain.content.LearningModule
import de.wissenswelten.app.domain.content.LearningObjective
import de.wissenswelten.app.domain.content.LearningProgress
import de.wissenswelten.app.domain.content.LearningWorld
import de.wissenswelten.app.domain.content.Lesson
import de.wissenswelten.app.domain.content.LessonSection
import de.wissenswelten.app.domain.content.QuizAnswer
import de.wissenswelten.app.domain.content.QuizQuestion
import de.wissenswelten.app.domain.content.SectionType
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
class MainViewModelTest {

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
    fun loadsCatalogAndHandlesNavigationBackStackConsistently() = runTest(testDispatcher) {
        val sampleLesson = Lesson(
            id = "math_n",
            worldId = "math",
            moduleId = "numbers",
            title = "Natürliche Zahlen",
            subtitle = "Zählen",
            symbol = "ℕ",
            difficulty = Difficulty.BEGINNER,
            estimatedMinutes = 6,
            order = 1,
            learningObjectives = listOf(LearningObjective("o1", "Understand N")),
            introduction = "Intro",
            sections = listOf(LessonSection(SectionType.CONCEPT, "Concept", "Text")),
            summary = listOf("Sum"),
            questions = listOf(
                QuizQuestion(
                    id = "q1",
                    prompt = "Prompt",
                    answers = listOf(
                        QuizAnswer("a1", "1", true),
                        QuizAnswer("a2", "2", false),
                        QuizAnswer("a3", "3", false),
                        QuizAnswer("a4", "4", false)
                    ),
                    explanation = "Exp"
                )
            ),
            xpPerCorrect = 5,
            completionBonus = 20,
            sources = emptyList()
        )
        val world = LearningWorld(
            id = "math",
            name = "Mathematik",
            emoji = "∑",
            colorHex = "#E9DFFF",
            description = "Math",
            order = 1,
            modules = listOf(
                LearningModule("numbers", "math", "Zahlen", "Desc", 1, Difficulty.BEGINNER, listOf(sampleLesson))
            )
        )
        val contentRepo = object : ContentRepository {
            override fun loadCatalog(): ContentCatalog = ContentCatalog(
                schemaVersion = 1,
                contentVersion = "1.2.0",
                worlds = listOf(world)
            )
        }
        val progressRepo = object : ProgressRepository {
            private val state = MutableStateFlow(LearningProgress(xp = 15))
            override val progress: StateFlow<LearningProgress> = state.asStateFlow()
            override fun load(): LearningProgress = state.value
            override fun recordAnswer(selection: QuizAnswerSelection, xpPerCorrect: Int) = state.value
            override fun addAnswerXp(amount: Int, update: (LearningProgress) -> Unit) {}
            override fun finishLesson(lesson: Lesson, correctAnswers: Int, update: (LearningProgress) -> Unit) {}
        }

        val viewModel = MainViewModel(contentRepo, progressRepo, testDispatcher)
        advanceUntilIdle()

        assertFalse(viewModel.uiState.value.isLoading)
        assertEquals("1.2.0", viewModel.uiState.value.contentVersion)
        assertEquals(15, viewModel.uiState.value.progress.xp)

        viewModel.openWorldFromHome(world)
        assertEquals(AppTab.WORLDS, viewModel.uiState.value.selectedTab)
        assertEquals("math", viewModel.uiState.value.selectedWorld?.id)

        viewModel.openLesson(sampleLesson)
        assertEquals("math_n", viewModel.uiState.value.selectedLesson?.id)
        assertTrue(viewModel.uiState.value.hasBackTarget)

        viewModel.handleBack()
        assertNull(viewModel.uiState.value.selectedLesson)
        assertEquals("math", viewModel.uiState.value.selectedWorld?.id)

        viewModel.handleBack()
        assertNull(viewModel.uiState.value.selectedWorld)

        viewModel.selectTab(AppTab.ELEMENTS)
        assertTrue(viewModel.uiState.value.showElements)

        viewModel.handleBack()
        assertFalse(viewModel.uiState.value.showElements)
        assertEquals(AppTab.HOME, viewModel.uiState.value.selectedTab)
    }
}
