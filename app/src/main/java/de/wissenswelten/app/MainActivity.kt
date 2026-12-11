package de.wissenswelten.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.lifecycle.viewmodel.compose.viewModel
import de.wissenswelten.app.di.AppContainer
import de.wissenswelten.app.ui.main.MainViewModel
import de.wissenswelten.app.ui.navigation.WissensweltenNavigation
import de.wissenswelten.app.ui.theme.WissensweltenTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val appContainer = AppContainer(this)
        setContent {
            WissensweltenTheme {
                val mainViewModel: MainViewModel = viewModel(
                    factory = MainViewModel.Factory(
                        contentRepository = appContainer.contentRepository,
                        progressRepository = appContainer.progressRepository
                    )
                )
                WissensweltenNavigation(
                    mainViewModel = mainViewModel,
                    progressRepository = appContainer.progressRepository
                )
            }
        }
    }
}
