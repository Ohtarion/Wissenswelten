package de.wissenswelten.app.ui.navigation

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.QueryStats
import androidx.compose.material.icons.filled.Science
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import de.wissenswelten.app.PeriodicTableScreen
import de.wissenswelten.app.domain.progress.ProgressRepository
import de.wissenswelten.app.ui.components.ContentLoadingScreen
import de.wissenswelten.app.ui.components.ContentUnavailableScreen
import de.wissenswelten.app.ui.components.TopHeader
import de.wissenswelten.app.ui.home.HomeScreen
import de.wissenswelten.app.ui.lesson.LessonScreen
import de.wissenswelten.app.ui.lesson.LessonViewModel
import de.wissenswelten.app.ui.main.AppTab
import de.wissenswelten.app.ui.main.MainViewModel
import de.wissenswelten.app.ui.progress.ProgressScreen
import de.wissenswelten.app.ui.theme.WissensweltenColors
import de.wissenswelten.app.ui.worlds.WorldsScreen

@Composable
fun WissensweltenNavigation(
    mainViewModel: MainViewModel,
    progressRepository: ProgressRepository
) {
    val state by mainViewModel.uiState.collectAsStateWithLifecycle()

    if (state.isLoading) {
        ContentLoadingScreen()
        return
    }
    if (state.worlds.isEmpty()) {
        ContentUnavailableScreen(state.issues)
        return
    }

    BackHandler(enabled = state.hasBackTarget) {
        mainViewModel.handleBack()
    }

    val selectedLesson = state.selectedLesson
    if (selectedLesson != null) {
        val lessonViewModel: LessonViewModel = viewModel(
            key = "${selectedLesson.id}_${state.lessonSessionId}",
            factory = LessonViewModel.Factory(
                lesson = selectedLesson,
                contentVersion = state.contentVersion,
                progressRepository = progressRepository
            )
        )
        val lessonState by lessonViewModel.uiState.collectAsStateWithLifecycle()
        LessonScreen(
            uiState = lessonState,
            alreadyDone = selectedLesson.id in state.progress.completedLessonIds,
            bestScore = state.progress.bestQuizScores[selectedLesson.id] ?: 0,
            onSelectAnswer = lessonViewModel::selectAnswer,
            onSubmitOrAdvance = lessonViewModel::submitOrAdvance,
            onRestart = lessonViewModel::restartLesson,
            onBack = mainViewModel::closeLesson
        )
        return
    }

    if (state.showElements) {
        PeriodicTableScreen(onBack = mainViewModel::closeElements)
        return
    }

    Scaffold(
        containerColor = WissensweltenColors.Cream,
        bottomBar = {
            NavigationBar(containerColor = Color.White, tonalElevation = 8.dp) {
                AppTab.entries.forEach { tab ->
                    NavigationBarItem(
                        selected = state.selectedTab == tab,
                        onClick = { mainViewModel.selectTab(tab) },
                        icon = {
                            Icon(
                                when (tab) {
                                    AppTab.HOME -> Icons.Default.Home
                                    AppTab.WORLDS -> Icons.AutoMirrored.Filled.MenuBook
                                    AppTab.ELEMENTS -> Icons.Default.Science
                                    AppTab.PROGRESS -> Icons.Default.QueryStats
                                },
                                contentDescription = null
                            )
                        },
                        label = { Text(tab.label) },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = WissensweltenColors.Purple,
                            indicatorColor = WissensweltenColors.PurpleContainer
                        )
                    )
                }
            }
        }
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            TopHeader(
                xp = state.progress.xp,
                title = state.selectedWorld?.name ?: "Wissenswelten"
            )
            when (state.selectedTab) {
                AppTab.HOME -> HomeScreen(
                    progress = state.progress,
                    worlds = state.worlds,
                    onContinue = mainViewModel::openLesson,
                    onWorld = mainViewModel::openWorldFromHome,
                    onElements = mainViewModel::openElements
                )
                AppTab.WORLDS -> WorldsScreen(
                    progress = state.progress,
                    worlds = state.worlds,
                    selectedWorld = state.selectedWorld,
                    onSelectWorld = mainViewModel::selectWorld,
                    onSelectLesson = mainViewModel::openLesson,
                    onElements = mainViewModel::openElements
                )
                AppTab.ELEMENTS -> HomeScreen(
                    progress = state.progress,
                    worlds = state.worlds,
                    onContinue = {},
                    onWorld = {},
                    onElements = mainViewModel::openElements
                )
                AppTab.PROGRESS -> ProgressScreen(
                    progress = state.progress,
                    worlds = state.worlds
                )
            }
        }
    }
}
