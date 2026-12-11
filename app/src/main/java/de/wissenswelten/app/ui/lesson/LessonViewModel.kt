package de.wissenswelten.app.ui.lesson

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import de.wissenswelten.app.domain.content.Lesson
import de.wissenswelten.app.domain.content.QuizAnswer
import de.wissenswelten.app.domain.content.QuizQuestion
import de.wissenswelten.app.domain.progress.ProgressRepository
import de.wissenswelten.app.domain.progress.QuizAnswerSelection
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

data class LessonUiState(
    val lesson: Lesson,
    val contentVersion: String,
    val questionIndex: Int = 0,
    val selectedAnswerId: String? = null,
    val checked: Boolean = false,
    val correctCount: Int = 0,
    val finished: Boolean = false,
    val submittedAnswers: List<QuizAnswerSelection> = emptyList(),
    val attemptId: String? = null,
    val isLoadingAttempt: Boolean = true,
    val isProcessing: Boolean = false,
    val hadIncorrectAnswer: Boolean = false,
    val lastAnswerXpAwarded: Long = 0L,
    val xpAwardedThisAttempt: Long = 0L,
    val errorMessage: String? = null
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
    private val progressRepository: ProgressRepository,
    private val moduleLessonIds: Map<String, Set<String>> = emptyMap()
) : ViewModel() {

    private val _uiState = MutableStateFlow(
        LessonUiState(
            lesson = lesson,
            contentVersion = contentVersion
        )
    )
    val uiState: StateFlow<LessonUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            try {
                val attemptId = progressRepository.currentAttemptId(lesson.id, contentVersion)
                val attemptProgress = progressRepository.attemptProgress(lesson.id, attemptId)
                val correctCount = attemptProgress.correctQuestionIds.size
                val nextQuestionIndex = lesson.questions.indexOfFirst {
                    it.id !in attemptProgress.correctQuestionIds
                }.let { index -> if (index < 0) lesson.questions.lastIndex else index }
                _uiState.update {
                    it.copy(
                        attemptId = attemptId,
                        isLoadingAttempt = false,
                        questionIndex = nextQuestionIndex,
                        correctCount = correctCount,
                        checked = correctCount == lesson.questions.size && !attemptProgress.isCompleted,
                        finished = attemptProgress.isCompleted,
                        hadIncorrectAnswer = attemptProgress.incorrectQuestionIds.isNotEmpty(),
                        xpAwardedThisAttempt = attemptProgress.xpAwarded
                    )
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                _uiState.update {
                    it.copy(
                        isLoadingAttempt = false,
                        errorMessage = error.message ?: "Quizversuch konnte nicht geladen werden."
                    )
                }
            }
        }
    }

    fun selectAnswer(answerId: String) {
        _uiState.update { state ->
            if (state.checked || state.isProcessing || state.isLoadingAttempt) {
                state
            } else {
                state.copy(selectedAnswerId = answerId, errorMessage = null)
            }
        }
    }

    fun submitOrAdvance() {
        val state = _uiState.value
        if (state.isProcessing || state.isLoadingAttempt) return
        if (!state.checked) {
            val selected = state.selectedAnswer ?: return
            val attemptId = state.attemptId ?: return
            val selection = QuizAnswerSelection(
                lessonId = state.lesson.id,
                questionId = state.currentQuestion.id,
                selectedAnswerId = selected.id,
                contentVersion = state.contentVersion,
                isCorrect = selected.isCorrect
            )
            _uiState.update { it.copy(isProcessing = true, errorMessage = null) }
            viewModelScope.launch {
                try {
                    val reward = progressRepository.recordAttemptAnswer(selection, attemptId)
                    _uiState.update {
                        it.copy(
                            checked = true,
                            isProcessing = false,
                            correctCount = it.correctCount + if (selected.isCorrect) 1 else 0,
                            hadIncorrectAnswer = it.hadIncorrectAnswer || !selected.isCorrect,
                            submittedAnswers = it.submittedAnswers + selection,
                            lastAnswerXpAwarded = reward.xpAwarded,
                            xpAwardedThisAttempt = it.xpAwardedThisAttempt + reward.xpAwarded
                        )
                    }
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (error: Exception) {
                    _uiState.update {
                        it.copy(
                            isProcessing = false,
                            errorMessage = error.message ?: "Antwort konnte nicht gespeichert werden."
                        )
                    }
                }
            }
        } else {
            if (state.questionIndex == state.lesson.questions.lastIndex) {
                val attemptId = state.attemptId ?: return
                _uiState.update { it.copy(isProcessing = true, errorMessage = null) }
                viewModelScope.launch {
                    try {
                        val earnedAtFinish = progressRepository.finishAttempt(
                            lesson = state.lesson,
                            correctAnswers = state.correctCount,
                            attemptId = attemptId,
                            isPerfect = state.correctCount == state.lesson.questions.size &&
                                !state.hadIncorrectAnswer,
                            moduleLessonIds = moduleLessonIds
                        )
                        _uiState.update {
                            it.copy(
                                finished = true,
                                isProcessing = false,
                                xpAwardedThisAttempt = it.xpAwardedThisAttempt + earnedAtFinish
                            )
                        }
                    } catch (cancelled: CancellationException) {
                        throw cancelled
                    } catch (error: Exception) {
                        _uiState.update {
                            it.copy(
                                isProcessing = false,
                                errorMessage = error.message ?: "Lektionsabschluss konnte nicht gespeichert werden."
                            )
                        }
                    }
                }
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
        _uiState.update { it.copy(isProcessing = true, errorMessage = null) }
        viewModelScope.launch {
            try {
                val attemptId = progressRepository.restartAttempt(lesson.id, contentVersion)
                _uiState.value = LessonUiState(
                    lesson = lesson,
                    contentVersion = contentVersion,
                    attemptId = attemptId,
                    isLoadingAttempt = false
                )
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                _uiState.update {
                    it.copy(
                        isProcessing = false,
                        errorMessage = error.message ?: "Neuer Quizversuch konnte nicht gestartet werden."
                    )
                }
            }
        }
    }

    class Factory(
        private val lesson: Lesson,
        private val contentVersion: String,
        private val progressRepository: ProgressRepository,
        private val moduleLessonIds: Map<String, Set<String>> = emptyMap()
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            require(modelClass.isAssignableFrom(LessonViewModel::class.java))
            return LessonViewModel(lesson, contentVersion, progressRepository, moduleLessonIds) as T
        }
    }
}
