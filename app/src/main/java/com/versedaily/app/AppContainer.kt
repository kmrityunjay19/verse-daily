package com.versedaily.app

import android.content.Context
import com.versedaily.app.data.AppDatabase
import com.versedaily.app.data.BibleContentStore
import com.versedaily.app.data.BibleRepository
import com.versedaily.app.data.SettingsRepository
import com.versedaily.app.notify.DailyVerseScheduler

/** Manual dependency container (small app, no DI framework needed). */
class AppContainer(context: Context) {
    private val appContext = context.applicationContext

    val contentStore: BibleContentStore = BibleContentStore(appContext)
    private val database: AppDatabase = AppDatabase.build(appContext)
    val settingsRepository: SettingsRepository = SettingsRepository(appContext)
    val repository: BibleRepository =
        BibleRepository(contentStore, database.favoriteDao(), settingsRepository)
    val scheduler: DailyVerseScheduler = DailyVerseScheduler(appContext)
}
