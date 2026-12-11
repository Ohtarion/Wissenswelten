package de.wissenswelten.app.domain.progress

import de.wissenswelten.app.domain.content.LearningProgress
import de.wissenswelten.app.domain.content.Lesson
import kotlinx.coroutines.flow.StateFlow

data class QuizAnswerSelection(
    val lessonId: String,
    val questionId: String,
    val selectedAnswerId: String,
    val contentVersion: String,
    val isCorrect: Boolean
)

interface ProgressRepository {
    val progress: StateFlow<LearningProgress>

    fun load(): LearningProgress

    fun recordAnswer(selection: QuizAnswerSelection, xpPerCorrect: Int): LearningProgress

    fun addAnswerXp(amount: Int, update: (LearningProgress) -> Unit = {})

    fun finishLesson(lesson: Lesson, correctAnswers: Int, update: (LearningProgress) -> Unit = {})
}
