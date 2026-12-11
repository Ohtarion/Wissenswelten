package de.wissenswelten.app.ui.lesson

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import de.wissenswelten.app.domain.content.Lesson
import de.wissenswelten.app.domain.content.QuizAnswer
import de.wissenswelten.app.domain.content.QuizQuestion
import de.wissenswelten.app.domain.progress.ProgressRepository
import de.wissenswelten.app.domain.progress.QuizAnswerSelection
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

data class LessonUiState(
    val lesson: Lesson,
    val contentVersion: String,
    val questionIndex: Int = 0,
    val selectedAnswerId: String? = null,
    val checked: Boolean = false,
    val correctCount: Int = 0,
    val finished: Boolean = false,
    val submittedAnswers: List<QuizAnswerSelection> = emptyList()
) {
    val currentQuestion: QuizQuestion
        get() = lesson.questions[questionIndex]

    val selectedAnswer: QuizAnswer?
        get() = selectedAnswerId?.let { id -> currentQuestion.answers.firstOrNull { it.id == id } }

    val isCurrentSelectionCorrect: Boolean
        get() = selectedAnswer?.isCorrect == true
}

class LessonViewModel(
    private val lesson: Lesson,
    private val contentVersion: String,
    private val progressRepository: ProgressRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(
        LessonUiState(
            lesson = lesson,
            contentVersion = contentVersion
        )
    )
    val uiState: StateFlow<LessonUiState> = _uiState.asStateFlow()

    fun selectAnswer(answerId: String) {
        _uiState.update { state ->
            if (state.checked) state else state.copy(selectedAnswerId = answerId)
        }
    }

    fun submitOrAdvance() {
        val state = _uiState.value
        if (!state.checked) {
            val selected = state.selectedAnswer ?: return
            val selection = QuizAnswerSelection(
                lessonId = state.lesson.id,
                questionId = state.currentQuestion.id,
                selectedAnswerId = selected.id,
                contentVersion = state.contentVersion,
                isCorrect = selected.isCorrect
            )
            progressRepository.recordAnswer(selection, state.lesson.xpPerCorrect)
            _uiState.update {
                it.copy(
                    checked = true,
                    correctCount = it.correctCount + if (selected.isCorrect) 1 else 0,
                    submittedAnswers = it.submittedAnswers + selection
                )
            }
        } else {
            if (state.questionIndex == state.lesson.questions.lastIndex) {
                progressRepository.finishLesson(state.lesson, state.correctCount)
                _uiState.update { it.copy(finished = true) }
            } else {
                _uiState.update {
                    it.copy(
                        questionIndex = it.questionIndex + 1,
                        selectedAnswerId = null,
                        checked = false
                    )
                }
            }
        }
    }

    fun restartLesson() {
        _uiState.value = LessonUiState(
            lesson = lesson,
            contentVersion = contentVersion
        )
    }

    class Factory(
        private val lesson: Lesson,
        private val contentVersion: String,
        private val progressRepository: ProgressRepository
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            require(modelClass.isAssignableFrom(LessonViewModel::class.java))
            return LessonViewModel(lesson, contentVersion, progressRepository) as T
        }
    }
}
