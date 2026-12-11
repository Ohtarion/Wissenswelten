package de.wissenswelten.app.ui.main

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import de.wissenswelten.app.data.content.ContentRepository
import de.wissenswelten.app.domain.content.ContentCatalog
import de.wissenswelten.app.domain.content.ContentIssue
import de.wissenswelten.app.domain.content.LearningProgress
import de.wissenswelten.app.domain.content.LearningWorld
import de.wissenswelten.app.domain.content.Lesson
import de.wissenswelten.app.domain.progress.ProgressRepository
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

enum class AppTab(val label: String) {
    HOME("Start"),
    WORLDS("Lernwelten"),
    ELEMENTS("Elemente"),
    PROGRESS("Fortschritt")
}

data class MainUiState(
    val isLoading: Boolean = true,
    val contentVersion: String = "",
    val worlds: List<LearningWorld> = emptyList(),
    val issues: List<ContentIssue> = emptyList(),
    val progress: LearningProgress = LearningProgress(),
    val selectedTab: AppTab = AppTab.HOME,
    val selectedWorldId: String? = null,
    val selectedLessonId: String? = null,
    val lessonSessionId: Long = 0L,
    val showElements: Boolean = false
) {
    val selectedWorld: LearningWorld?
        get() = selectedWorldId?.let { id -> worlds.firstOrNull { it.id == id } }

    val selectedLesson: Lesson?
        get() = selectedLessonId?.let { id ->
            worlds.asSequence().flatMap { it.lessons.asSequence() }.firstOrNull { it.id == id }
        }

    val hasBackTarget: Boolean
        get() = selectedLesson != null || showElements || selectedWorld != null
}

class MainViewModel(
    private val contentRepository: ContentRepository,
    private val progressRepository: ProgressRepository,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO
) : ViewModel() {

    private val _uiState = MutableStateFlow(
        MainUiState(progress = progressRepository.load())
    )
    val uiState: StateFlow<MainUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            progressRepository.progress.collect { progress ->
                _uiState.update { it.copy(progress = progress) }
            }
        }
        loadCatalog()
    }

    private fun loadCatalog() {
        viewModelScope.launch {
            val catalog: ContentCatalog = withContext(ioDispatcher) {
                contentRepository.loadCatalog()
            }
            val availableWorlds = catalog.worlds.filter { it.lessons.isNotEmpty() }
            _uiState.update { state ->
                state.copy(
                    isLoading = false,
                    contentVersion = catalog.contentVersion,
                    worlds = availableWorlds,
                    issues = catalog.issues
                )
            }
        }
    }

    fun selectTab(tab: AppTab) {
        _uiState.update { state ->
            state.copy(
                selectedTab = tab,
                selectedWorldId = null,
                showElements = tab == AppTab.ELEMENTS
            )
        }
    }

    fun selectWorld(world: LearningWorld?) {
        _uiState.update { it.copy(selectedWorldId = world?.id) }
    }

    fun openWorldFromHome(world: LearningWorld) {
        _uiState.update {
            it.copy(
                selectedTab = AppTab.WORLDS,
                selectedWorldId = world.id
            )
        }
    }

    fun openLesson(lesson: Lesson) {
        _uiState.update { state ->
            state.copy(
                selectedLessonId = lesson.id,
                lessonSessionId = state.lessonSessionId + 1L
            )
        }
    }

    fun closeLesson() {
        _uiState.update { it.copy(selectedLessonId = null) }
    }

    fun openElements() {
        _uiState.update {
            it.copy(
                selectedTab = AppTab.ELEMENTS,
                showElements = true
            )
        }
    }

    fun closeElements() {
        _uiState.update {
            it.copy(
                showElements = false,
                selectedTab = AppTab.HOME
            )
        }
    }

    fun handleBack() {
        val state = _uiState.value
        when {
            state.selectedLesson != null -> closeLesson()
            state.showElements -> closeElements()
            state.selectedWorld != null -> selectWorld(null)
        }
    }

    class Factory(
        private val contentRepository: ContentRepository,
        private val progressRepository: ProgressRepository
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            require(modelClass.isAssignableFrom(MainViewModel::class.java))
            return MainViewModel(contentRepository, progressRepository) as T
        }
    }
}
