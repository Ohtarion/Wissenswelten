package de.wissenswelten.app.di

import android.content.Context
import de.wissenswelten.app.data.content.AssetContentRepository
import de.wissenswelten.app.data.content.ContentRepository
import de.wissenswelten.app.data.progress.SharedPreferencesProgressRepository
import de.wissenswelten.app.domain.progress.ProgressRepository

class AppContainer(context: Context) {
    private val appContext = context.applicationContext

    val contentRepository: ContentRepository by lazy {
        AssetContentRepository(appContext.assets)
    }

    val progressRepository: ProgressRepository by lazy {
        SharedPreferencesProgressRepository(appContext)
    }
}
