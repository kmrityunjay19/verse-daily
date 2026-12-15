package com.versedaily.app.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.versedaily.app.AppContainer
import com.versedaily.app.data.BookInfo
import com.versedaily.app.data.DailyVerseUi
import com.versedaily.app.data.FavoriteEntity
import com.versedaily.app.data.SearchHit
import com.versedaily.app.data.ThemeMode
import com.versedaily.app.data.TranslationInfo
import com.versedaily.app.data.UserSettings
import com.versedaily.app.data.VerseRow
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.util.Locale

data class UiState(
    val loading: Boolean = true,
    val translations: List<TranslationInfo> = emptyList(),
    val activeTranslation: TranslationInfo? = null,
    val translationNote: String? = null,
    val settings: UserSettings = UserSettings(),
    val books: List<BookInfo> = emptyList(),
    val chapterCounts: Map<Int, Int> = emptyMap(),
    val bookId: Int = 1,
    val chapter: Int = 1,
    val onChapterCount: Int = 1,
    val verses: List<VerseRow> = emptyList(),
    val highlightVerse: Int? = null,
    val favorites: List<FavoriteEntity> = emptyList(),
    val favoriteKeys: Set<String> = emptySet(),
    val daily: DailyVerseUi? = null,
    val searchQuery: String = "",
    val searchResults: List<SearchHit>? = null,
    val searching: Boolean = false,
    val searchDoneQuery: String = "",
) {
    val currentBookName: String get() = books.firstOrNull { it.bookId == bookId }?.name ?: "Book $bookId"
    fun isFavorite(bookId: Int, chapter: Int, verse: Int): Boolean = "$bookId:$chapter:$verse" in favoriteKeys
}

/** Shared MVVM view model for all screens; all state is driven from the repository layer. */
class AppViewModel(private val container: AppContainer) : ViewModel() {
    private val repo = container.repository
    private val prefs = container.settingsRepository

    private val _state = MutableStateFlow(UiState())
    val state: StateFlow<UiState> = _state.asStateFlow()

    private var currentBookId = 1
    private var currentChapter = 1
    private var positionInitialized = false
    private var lastTranslationCode: String? = null
    private val booksCache = mutableMapOf<Int, List<BookInfo>>()
    private val chapterCountsCache = mutableMapOf<Int, Map<Int, Int>>()

    init {
        viewModelScope.launch {
            prefs.settings.collect { settings ->
                if (!positionInitialized) {
                    currentBookId = settings.lastBookId.coerceIn(1, 66)
                    currentChapter = settings.lastChapter.coerceAtLeast(1)
                    positionInitialized = true
                }
                if (!settings.hasSavedTranslation) {
                    val all = withContext(Dispatchers.IO) { repo.translations() }
                    val pick = defaultTranslationFor(all, Locale.getDefault().language)
                    prefs.setTranslation(pick.languageCode, pick.code)
                    return@collect
                }
                applySettings(settings)
            }
        }
        viewModelScope.launch {
            repo.favorites.collect { favorites ->
                _state.update {
                    it.copy(
                        favorites = favorites,
                        favoriteKeys = favorites.map { f -> "${f.bookId}:${f.chapter}:${f.verse}" }.toSet(),
                    )
                }
            }
        }
    }

    private fun defaultTranslationFor(all: List<TranslationInfo>, deviceLanguage: String): TranslationInfo {
        val normalized = when (deviceLanguage) {
            "zh" -> "zh-Hans"
            "in" -> "id"
            "iw" -> "he"
            else -> deviceLanguage
        }
        val inLanguage = all.filter { it.languageCode == normalized }
        return inLanguage.firstOrNull { it.isDefault }
            ?: inLanguage.firstOrNull()
            ?: all.firstOrNull { it.code == "kjv" }
            ?: all.first()
    }

    private suspend fun booksFor(translationId: Int): List<BookInfo> =
        booksCache[translationId] ?: repo.books(translationId).also { booksCache[translationId] = it }

    private suspend fun chapterCountsFor(translationId: Int): Map<Int, Int> =
        chapterCountsCache[translationId] ?: repo.chapterCounts(translationId).also {
            chapterCountsCache[translationId] = it
        }

    private suspend fun applySettings(settings: UserSettings) {
        val all = withContext(Dispatchers.IO) { repo.translations() }
        val resolved = repo.resolve(settings)
        val translation = resolved.translation
        val books = booksFor(translation.id)
        val counts = chapterCountsFor(translation.id)
        val maxChapter = counts[currentBookId] ?: 1
        currentChapter = currentChapter.coerceIn(1, maxChapter.coerceAtLeast(1))
        val rows = repo.readChapter(translation, currentBookId, currentChapter)
        val daily = repo.dailyVerse(LocalDate.now(), translation)
        val translationChanged = lastTranslationCode != null && lastTranslationCode != translation.code
        lastTranslationCode = translation.code

        _state.update { st ->
            st.copy(
                loading = false,
                translations = all,
                activeTranslation = translation,
                translationNote = resolved.note,
                settings = settings,
                books = books,
                chapterCounts = counts,
                bookId = currentBookId,
                chapter = currentChapter,
                onChapterCount = maxChapter,
                verses = rows,
                daily = daily,
                searchResults = if (translationChanged) null else st.searchResults,
                searching = if (translationChanged) false else st.searching,
                searchDoneQuery = if (translationChanged) "" else st.searchDoneQuery,
            )
        }
    }

    private suspend fun reloadReader(settings: UserSettings) {
        val translation = _state.value.activeTranslation ?: repo.resolve(settings).translation
        val books = booksFor(translation.id)
        val counts = chapterCountsFor(translation.id)
        val maxChapter = counts[currentBookId] ?: 1
        currentChapter = currentChapter.coerceIn(1, maxChapter.coerceAtLeast(1))
        val rows = repo.readChapter(translation, currentBookId, currentChapter)
        _state.update {
            it.copy(
                books = books,
                chapterCounts = counts,
                bookId = currentBookId,
                chapter = currentChapter,
                onChapterCount = maxChapter,
                verses = rows,
            )
        }
    }

    fun openChapter(bookId: Int, chapter: Int) {
        currentBookId = bookId.coerceIn(1, 66)
        currentChapter = chapter.coerceAtLeast(1)
        _state.update { it.copy(highlightVerse = null) }
        viewModelScope.launch {
            reloadReader(_state.value.settings)
            prefs.setLastPosition(currentBookId, currentChapter)
        }
    }

    fun openVerse(bookId: Int, chapter: Int, verse: Int) {
        currentBookId = bookId.coerceIn(1, 66)
        currentChapter = chapter.coerceAtLeast(1)
        _state.update { it.copy(highlightVerse = verse) }
        viewModelScope.launch {
            reloadReader(_state.value.settings)
            prefs.setLastPosition(currentBookId, currentChapter)
        }
    }

    fun nextChapter() {
        val s = _state.value
        if (s.chapter < s.onChapterCount) openChapter(s.bookId, s.chapter + 1)
    }

    fun prevChapter() {
        val s = _state.value
        if (s.chapter > 1) openChapter(s.bookId, s.chapter - 1)
    }

    fun selectTranslation(code: String) {
        val translation = _state.value.translations.firstOrNull { it.code == code } ?: return
        viewModelScope.launch {
            _state.update {
                it.copy(searchResults = null, searching = false, searchDoneQuery = "")
            }
            prefs.setTranslation(translation.languageCode, translation.code)
        }
    }

    fun setTheme(mode: ThemeMode) {
        viewModelScope.launch { prefs.setTheme(mode) }
    }

    fun setFontSize(size: Float) {
        viewModelScope.launch { prefs.setFontSize(size) }
    }

    fun setReminder(enabled: Boolean, minute: Int) {
        viewModelScope.launch {
            prefs.setReminder(enabled, minute)
            if (enabled) container.scheduler.schedule(minute) else container.scheduler.cancel()
        }
    }

    fun updateQuery(query: String) {
        _state.update { it.copy(searchQuery = query) }
    }

    fun submitSearch() {
        val s = _state.value
        val query = s.searchQuery.trim()
        val translation = s.activeTranslation ?: return
        if (query.length < 2) {
            _state.update { it.copy(searchResults = emptyList(), searchDoneQuery = query, searching = false) }
            return
        }
        viewModelScope.launch {
            _state.update { it.copy(searching = true) }
            val hits = repo.search(translation, query)
            _state.update { it.copy(searching = false, searchResults = hits, searchDoneQuery = query) }
        }
    }

    fun clearSearch() {
        _state.update { it.copy(searchQuery = "", searchResults = null, searchDoneQuery = "", searching = false) }
    }

    fun toggleFavoriteFor(bookId: Int, chapter: Int, verse: Int, text: String) {
        val s = _state.value
        val translation = s.activeTranslation ?: return
        val isFavorite = s.isFavorite(bookId, chapter, verse)
        val bookName = s.books.firstOrNull { it.bookId == bookId }?.name ?: "Book $bookId"
        val reference = "$bookName $chapter:$verse"
        viewModelScope.launch {
            repo.toggleFavorite(translation, bookId, chapter, verse, reference, text, isFavorite)
        }
    }

    fun deleteFavorite(favorite: FavoriteEntity) {
        viewModelScope.launch { repo.deleteFavorite(favorite) }
    }
}
