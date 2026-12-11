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
import de.wissenswelten.app.domain.progress.DailyGoalProgress
import de.wissenswelten.app.domain.progress.LevelCalculator
import de.wissenswelten.app.domain.progress.LevelProgress
import de.wissenswelten.app.domain.progress.LevelUpEvent
import de.wissenswelten.app.domain.progress.XpEvent
import kotlinx.coroutines.CancellationException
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
    val initializationError: String? = null,
    val progress: LearningProgress = LearningProgress(),
    val selectedTab: AppTab = AppTab.HOME,
    val selectedWorldId: String? = null,
    val selectedLessonId: String? = null,
    val lessonSessionId: Long = 0L,
    val showElements: Boolean = false,
    val dailyGoalProgress: DailyGoalProgress = DailyGoalProgress(),
    val xpHistory: List<XpEvent> = emptyList(),
    val pendingLevelUps: List<LevelUpEvent> = emptyList(),
    val acknowledgingLevelUpId: String? = null,
    val levelUpError: String? = null
) {
    val levelProgress: LevelProgress
        get() = LevelCalculator.progressForLifetimeXp(progress.xp)

    val moduleLessonIds: Map<String, Set<String>>
        get() = worlds.flatMap { it.modules }.associate { module ->
            module.id to module.lessons.mapTo(linkedSetOf()) { it.id }
        }

    val selectedWorld: LearningWorld?
        get() = selectedWorldId?.let { id -> worlds.firstOrNull { it.id == id } }

    val selectedLesson: Lesson?
        get() = selectedLessonId?.let { id ->
            worlds.asSequence().flatMap { it.lessons.asSequence() }.firstOrNull { it.id == id }
        }

    val hasBackTarget: Boolean
        get() = selectedLesson != null || showElements || selectedWorld != null

    val activeLevelUp: LevelUpEvent?
        get() = pendingLevelUps.firstOrNull()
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
        viewModelScope.launch {
            progressRepository.observeDailyGoalProgress().collect { dailyGoal ->
                _uiState.update { it.copy(dailyGoalProgress = dailyGoal) }
            }
        }
        viewModelScope.launch {
            progressRepository.observeXpHistory().collect { history ->
                _uiState.update { it.copy(xpHistory = history) }
            }
        }
        viewModelScope.launch {
            progressRepository.observePendingLevelUps().collect { levelUps ->
                _uiState.update { it.copy(pendingLevelUps = levelUps) }
            }
        }
        loadCatalog()
    }

    private fun loadCatalog() {
        viewModelScope.launch {
            try {
                val catalog: ContentCatalog = withContext(ioDispatcher) {
                    contentRepository.loadCatalog()
                }
                withContext(ioDispatcher) {
                    progressRepository.initialize(catalog)
                }
                val availableWorlds = catalog.worlds.filter { it.lessons.isNotEmpty() }
                _uiState.update { state ->
                    state.copy(
                        isLoading = false,
                        contentVersion = catalog.contentVersion,
                        worlds = availableWorlds,
                        issues = catalog.issues,
                        initializationError = null
                    )
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                _uiState.update { state ->
                    state.copy(
                        isLoading = false,
                        initializationError = error.message ?: error.javaClass.simpleName,
                        issues = state.issues + ContentIssue(
                            source = "gamification",
                            message = error.message ?: "Lokaler Lernfortschritt konnte nicht initialisiert werden."
                        )
                    )
                }
            }
        }
    }

    fun refreshGamificationData() {
        if (_uiState.value.isLoading) return
        viewModelScope.launch {
            try {
                withContext(ioDispatcher) { progressRepository.refreshGamificationData() }
                _uiState.update { it.copy(initializationError = null) }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                _uiState.update {
                    it.copy(initializationError = error.message ?: "Gamification-Daten konnten nicht aktualisiert werden.")
                }
            }
        }
    }

    fun acknowledgeLevelUp(eventId: String) {
        if (_uiState.value.acknowledgingLevelUpId != null) return
        _uiState.update { it.copy(acknowledgingLevelUpId = eventId, levelUpError = null) }
        viewModelScope.launch {
            try {
                withContext(ioDispatcher) { progressRepository.acknowledgeLevelUp(eventId) }
                _uiState.update { it.copy(acknowledgingLevelUpId = null, levelUpError = null) }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                _uiState.update {
                    it.copy(
                        acknowledgingLevelUpId = null,
                        levelUpError = error.message ?: "Levelaufstieg konnte nicht bestätigt werden."
                    )
                }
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
