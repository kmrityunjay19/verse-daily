package com.versedaily.app.data

/** A bundled Bible translation (one language can have several translations). */
data class TranslationInfo(
    val id: Int,
    val code: String,
    val languageCode: String,
    val languageName: String,
    val nativeLanguageName: String,
    val name: String,
    val shortName: String,
    val license: String,
    val licenseUrl: String?,
    val source: String,
    val attribution: String?,
    val isDefault: Boolean,
)

data class BookInfo(
    val bookId: Int,
    val name: String,
    val shortName: String,
    val testament: String,
)

data class Verse(
    val bookId: Int,
    val chapter: Int,
    val verse: Int,
    val text: String,
)

data class VerseRef(
    val bookId: Int,
    val chapter: Int,
    val verse: Int,
)

/** One row shown in the reader. [usedFallback] is true when the active translation lacks this verse. */
data class VerseRow(
    val verse: Int,
    val text: String,
    val usedFallback: Boolean = false,
)

data class SearchHit(
    val bookId: Int,
    val bookName: String,
    val chapter: Int,
    val verse: Int,
    val text: String,
)

data class DailyVerseUi(
    val ref: VerseRef,
    val reference: String,
    val text: String,
    val usedFallback: Boolean,
    val translationShort: String,
    val fallbackTranslationShort: String?,
)

enum class ThemeMode { SYSTEM, LIGHT, DARK }

data class UserSettings(
    val languageCode: String = "en",
    val translationCode: String = "kjv",
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val fontSize: Float = 18f,
    val reminderEnabled: Boolean = false,
    val reminderMinute: Int = 8 * 60,
    val lastBookId: Int = 1,
    val lastChapter: Int = 1,
    val hasSavedTranslation: Boolean = false,
) {
    fun favoriteKey(bookId: Int, chapter: Int, verse: Int): String = "$bookId:$chapter:$verse"
}
