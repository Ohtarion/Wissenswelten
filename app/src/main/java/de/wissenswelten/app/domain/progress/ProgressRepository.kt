package de.wissenswelten.app.domain.progress

import de.wissenswelten.app.domain.content.LearningProgress
import de.wissenswelten.app.domain.content.ContentCatalog
import de.wissenswelten.app.domain.content.Lesson
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flowOf
import java.util.UUID

data class QuizAnswerSelection(
    val lessonId: String,
    val questionId: String,
    val selectedAnswerId: String,
    val contentVersion: String,
    val isCorrect: Boolean
)

interface ProgressRepository {
    val progress: StateFlow<LearningProgress>

    fun observeDailyGoalProgress(): Flow<DailyGoalProgress> = flowOf(DailyGoalProgress())

    fun observeXpHistory(): Flow<List<XpEvent>> = flowOf(emptyList())

    fun observePendingLevelUps(): Flow<List<LevelUpEvent>> = flowOf(emptyList())

    fun load(): LearningProgress

    suspend fun refreshGamificationData() = Unit

    suspend fun acknowledgeLevelUp(eventId: String) = Unit

    fun recordAnswer(selection: QuizAnswerSelection, xpPerCorrect: Int): LearningProgress = load()

    fun addAnswerXp(amount: Int, update: (LearningProgress) -> Unit = {}) {
        update(load())
    }

    fun finishLesson(lesson: Lesson, correctAnswers: Int, update: (LearningProgress) -> Unit = {}) {
        update(load())
    }

    suspend fun initialize(catalog: ContentCatalog): LearningProgress = load()

    suspend fun currentAttemptId(lessonId: String, contentVersion: String): String =
        UUID.randomUUID().toString()

    suspend fun restartAttempt(lessonId: String, contentVersion: String): String =
        UUID.randomUUID().toString()

    suspend fun attemptProgress(lessonId: String, attemptId: String): AttemptProgress =
        AttemptProgress()

    suspend fun recordAttemptAnswer(
        selection: QuizAnswerSelection,
        attemptId: String
    ): AnswerRewardResult {
        val before = load().xp
        recordAnswer(selection, 0)
        return AnswerRewardResult((load().xp - before).coerceAtLeast(0L), false, false)
    }

    suspend fun finishAttempt(
        lesson: Lesson,
        correctAnswers: Int,
        attemptId: String,
        isPerfect: Boolean,
        moduleLessonIds: Map<String, Set<String>>
    ): Long {
        val before = load().xp
        finishLesson(lesson, correctAnswers)
        return (load().xp - before).coerceAtLeast(0L)
    }
}
