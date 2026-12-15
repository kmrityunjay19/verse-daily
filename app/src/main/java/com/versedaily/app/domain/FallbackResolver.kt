package com.versedaily.app.domain

import com.versedaily.app.data.TranslationInfo

enum class FallbackLevel { PREFERRED, LANGUAGE_DEFAULT, ENGLISH_FALLBACK }

data class ResolvedTranslation(
    val translation: TranslationInfo,
    val level: FallbackLevel,
    val note: String?,
)

data class VerseTextResolution(
    val text: String?,
    val usedFallback: Boolean,
    val fallbackTranslationName: String?,
)

/**
 * Translation and verse resolution rules.
 *
 * 1. Use the preferred translation when it exists.
 * 2. Else use the default translation for the preferred language.
 * 3. Else use the first translation for the preferred language.
 * 4. Else fall back to English / KJV.
 *
 * At verse level: when the active translation has no text for a verse, the KJV
 * text is shown and marked as a fallback.
 */
object FallbackResolver {

    fun resolveTranslation(
        all: List<TranslationInfo>,
        preferredLanguage: String,
        preferredCode: String,
        fallbackLanguage: String = "en",
        fallbackCode: String = "kjv",
    ): ResolvedTranslation {
        all.firstOrNull { it.code == preferredCode }?.let {
            return ResolvedTranslation(it, FallbackLevel.PREFERRED, null)
        }

        val inLanguage = all.filter { it.languageCode == preferredLanguage }
        val languagePick = inLanguage.firstOrNull { it.isDefault } ?: inLanguage.firstOrNull()
        if (languagePick != null) {
            val note = "Saved translation was not found. Showing ${languagePick.name} (${languagePick.languageName})."
            return ResolvedTranslation(languagePick, FallbackLevel.LANGUAGE_DEFAULT, note)
        }

        val english = all.filter { it.languageCode == fallbackLanguage }
        val fallback = english.firstOrNull { it.code == fallbackCode }
            ?: english.firstOrNull { it.isDefault }
            ?: english.firstOrNull()
            ?: all.first()
        val note = "No translation is available for language '$preferredLanguage'. Showing ${fallback.name}."
        return ResolvedTranslation(fallback, FallbackLevel.ENGLISH_FALLBACK, note)
    }

    fun chooseVerse(
        primaryText: String?,
        fallbackText: String?,
        fallbackTranslationName: String?,
    ): VerseTextResolution = when {
        !primaryText.isNullOrBlank() -> VerseTextResolution(primaryText, false, null)
        !fallbackText.isNullOrBlank() -> VerseTextResolution(fallbackText, true, fallbackTranslationName)
        else -> VerseTextResolution(null, false, null)
    }
}
