package com.versedaily.app.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "settings")

class SettingsRepository(private val context: Context) {

    private object Keys {
        val language = stringPreferencesKey("language_code")
        val translation = stringPreferencesKey("translation_code")
        val theme = stringPreferencesKey("theme_mode")
        val fontSize = floatPreferencesKey("font_size")
        val reminderEnabled = booleanPreferencesKey("reminder_enabled")
        val reminderMinute = intPreferencesKey("reminder_minute")
        val lastBook = intPreferencesKey("last_book")
        val lastChapter = intPreferencesKey("last_chapter")
    }

    val settings: Flow<UserSettings> = context.dataStore.data.map { p ->
        UserSettings(
            languageCode = p[Keys.language] ?: "en",
            translationCode = p[Keys.translation] ?: "kjv",
            themeMode = runCatching { ThemeMode.valueOf(p[Keys.theme] ?: "") }.getOrDefault(ThemeMode.SYSTEM),
            fontSize = p[Keys.fontSize] ?: 18f,
            reminderEnabled = p[Keys.reminderEnabled] ?: false,
            reminderMinute = p[Keys.reminderMinute] ?: (8 * 60),
            lastBookId = p[Keys.lastBook] ?: 1,
            lastChapter = p[Keys.lastChapter] ?: 1,
            hasSavedTranslation = p[Keys.translation] != null,
        )
    }

    suspend fun current(): UserSettings = settings.first()

    suspend fun setTranslation(languageCode: String, translationCode: String) {
        context.dataStore.edit { p ->
            p[Keys.language] = languageCode
            p[Keys.translation] = translationCode
        }
    }

    suspend fun setTheme(mode: ThemeMode) {
        context.dataStore.edit { it[Keys.theme] = mode.name }
    }

    suspend fun setFontSize(size: Float) {
        context.dataStore.edit { it[Keys.fontSize] = size.coerceIn(12f, 32f) }
    }

    suspend fun setReminder(enabled: Boolean, minute: Int) {
        context.dataStore.edit { p ->
            p[Keys.reminderEnabled] = enabled
            p[Keys.reminderMinute] = minute.coerceIn(0, 23 * 60 + 59)
        }
    }

    suspend fun setLastPosition(bookId: Int, chapter: Int) {
        context.dataStore.edit { p ->
            p[Keys.lastBook] = bookId
            p[Keys.lastChapter] = chapter
        }
    }
}
