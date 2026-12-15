package com.versedaily.app.data

import com.versedaily.app.domain.DailyVerseSchedule
import com.versedaily.app.domain.FallbackResolver
import com.versedaily.app.domain.ResolvedTranslation
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import java.time.LocalDate

/**
 * Single source of truth for Bible text, daily verses, search and favorites.
 * All bundled content is local; nothing here touches the network.
 */
class BibleRepository(
    private val content: BibleContentStore,
    private val favoriteDao: FavoriteDao,
    val settingsRepository: SettingsRepository,
) {
    private val translationsCache: List<TranslationInfo> by lazy { content.translations() }

    fun translations(): List<TranslationInfo> = translationsCache

    fun resolve(settings: UserSettings): ResolvedTranslation =
        FallbackResolver.resolveTranslation(translationsCache, settings.languageCode, settings.translationCode)

    fun fallbackTranslation(): TranslationInfo =
        translationsCache.firstOrNull { it.code == BibleContentStore.FALLBACK_TRANSLATION_CODE }
            ?: translationsCache.first()

    fun translationById(id: Int): TranslationInfo? = translationsCache.firstOrNull { it.id == id }

    suspend fun books(translationId: Int): List<BookInfo> =
        withContext(Dispatchers.IO) { content.books(translationId) }

    suspend fun chapterCount(translationId: Int, bookId: Int): Int =
        withContext(Dispatchers.IO) { content.maxChapter(translationId, bookId).coerceAtLeast(1) }

    suspend fun chapterCounts(translationId: Int): Map<Int, Int> =
        withContext(Dispatchers.IO) { content.chapterCounts(translationId) }

    /** Loads a chapter. Verses absent in [translation] are filled from the fallback translation. */
    suspend fun readChapter(translation: TranslationInfo, bookId: Int, chapter: Int): List<VerseRow> =
        withContext(Dispatchers.IO) {
            val primary = content.chapter(translation.id, bookId, chapter)
            val primaryMap = primary.associateBy { it.verse }
            val fallbackMap: Map<Int, Verse> =
                if (translation.id == fallbackTranslation().id) emptyMap()
                else content.chapter(fallbackTranslation().id, bookId, chapter).associateBy { it.verse }

            val verseNumbers = (primaryMap.keys + fallbackMap.keys).toSortedSet()
            verseNumbers.map { v ->
                val own = primaryMap[v]
                if (own != null) {
                    VerseRow(v, own.text, usedFallback = false)
                } else {
                    val fb = fallbackMap[v]!!
                    VerseRow(v, fb.text, usedFallback = true)
                }
            }
        }

    suspend fun search(translation: TranslationInfo, query: String, limit: Int = 200): List<SearchHit> =
        withContext(Dispatchers.IO) {
            val names = content.bookNames(translation.id)
            content.search(translation.id, query, limit).map {
                SearchHit(it.bookId, names[it.bookId] ?: "Book ${it.bookId}", it.chapter, it.verse, it.text)
            }
        }

    suspend fun dailyVerse(date: LocalDate, translation: TranslationInfo): DailyVerseUi =
        withContext(Dispatchers.IO) {
            val day = DailyVerseSchedule.dayOfYear(date)
            val ref = content.dailyRef(day)
            val own = content.chapter(translation.id, ref.bookId, ref.chapter)
                .firstOrNull { it.verse == ref.verse }
            val kjv = fallbackTranslation()
            val bookName = content.bookName(translation.id, ref.bookId)
            val reference = "$bookName ${ref.chapter}:${ref.verse}"

            if (own != null) {
                DailyVerseUi(ref, reference, own.text, false, translation.shortName, null)
            } else {
                val fb = content.chapter(kjv.id, ref.bookId, ref.chapter)
                    .firstOrNull { it.verse == ref.verse }
                val resolved = FallbackResolver.chooseVerse(null, fb?.text, kjv.shortName)
                DailyVerseUi(
                    ref = ref,
                    reference = reference,
                    text = resolved.text.orEmpty(),
                    usedFallback = resolved.usedFallback,
                    translationShort = translation.shortName,
                    fallbackTranslationShort = resolved.fallbackTranslationName,
                )
            }
        }

    suspend fun bookName(translationId: Int, bookId: Int): String =
        withContext(Dispatchers.IO) { content.bookName(translationId, bookId) }

    val favorites: Flow<List<FavoriteEntity>> = favoriteDao.observeAll()

    suspend fun toggleFavorite(
        translation: TranslationInfo,
        bookId: Int,
        chapter: Int,
        verse: Int,
        reference: String,
        text: String,
        currentlyFavorite: Boolean,
    ) {
        if (currentlyFavorite) {
            favoriteDao.deleteByReference(bookId, chapter, verse)
        } else {
            favoriteDao.insert(
                FavoriteEntity(
                    translationId = translation.id,
                    translationShort = translation.shortName,
                    languageCode = translation.languageCode,
                    bookId = bookId,
                    chapter = chapter,
                    verse = verse,
                    reference = reference,
                    text = text,
                    createdAt = System.currentTimeMillis(),
                ),
            )
        }
    }

    suspend fun deleteFavorite(favorite: FavoriteEntity) = favoriteDao.delete(favorite)
}
