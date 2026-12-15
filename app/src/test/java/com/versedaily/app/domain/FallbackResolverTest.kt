package com.versedaily.app.domain

import com.versedaily.app.data.TranslationInfo
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FallbackResolverTest {

    private fun translation(
        id: Int,
        code: String,
        language: String,
        isDefault: Boolean = false,
    ) = TranslationInfo(
        id = id,
        code = code,
        languageCode = language,
        languageName = language,
        nativeLanguageName = language,
        name = "Translation $code",
        shortName = code.uppercase(),
        license = "Public Domain",
        licenseUrl = null,
        source = "test",
        attribution = null,
        isDefault = isDefault,
    )

    private val all = listOf(
        translation(1, "kjv", "en", isDefault = true),
        translation(2, "asv", "en"),
        translation(3, "rv1909", "es", isDefault = true),
        translation(4, "cuv", "zh-Hans", isDefault = true),
    )

    @Test
    fun preferredTranslationIsUsedWhenAvailable() {
        val result = FallbackResolver.resolveTranslation(all, "es", "rv1909")
        assertEquals("rv1909", result.translation.code)
        assertEquals(FallbackLevel.PREFERRED, result.level)
        assertNull(result.note)
    }

    @Test
    fun missingPreferredTranslationUsesLanguageDefault() {
        val result = FallbackResolver.resolveTranslation(all, "en", "does-not-exist")
        assertEquals("kjv", result.translation.code)
        assertEquals(FallbackLevel.LANGUAGE_DEFAULT, result.level)
        assertNotNull(result.note)
    }

    @Test
    fun unsupportedLanguageFallsBackToEnglishKjv() {
        val result = FallbackResolver.resolveTranslation(all, "hi", "hindi-unknown")
        assertEquals("kjv", result.translation.code)
        assertEquals(FallbackLevel.ENGLISH_FALLBACK, result.level)
        assertNotNull(result.note)
    }

    @Test
    fun supportedLanguageUsesItsDefaultTranslation() {
        val result = FallbackResolver.resolveTranslation(all, "zh-Hans", "")
        assertEquals("cuv", result.translation.code)
        assertEquals(FallbackLevel.LANGUAGE_DEFAULT, result.level)
    }

    @Test
    fun missingVerseFallsBackToSecondaryText() {
        val result = FallbackResolver.chooseVerse(primaryText = null, fallbackText = "In the beginning", fallbackTranslationName = "KJV")
        assertTrue(result.usedFallback)
        assertEquals("In the beginning", result.text)
        assertEquals("KJV", result.fallbackTranslationName)
    }

    @Test
    fun presentVerseIsNotMarkedAsFallback() {
        val result = FallbackResolver.chooseVerse("En el principio", "In the beginning", "KJV")
        assertFalse(result.usedFallback)
        assertEquals("En el principio", result.text)
        assertNull(result.fallbackTranslationName)
    }

    @Test
    fun missingInBothTranslationsReturnsNullText() {
        val result = FallbackResolver.chooseVerse(null, null, "KJV")
        assertFalse(result.usedFallback)
        assertNull(result.text)
    }

    @Test
    fun dailyVerseDayOfYearStaysInRange() {
        assertEquals(1, DailyVerseSchedule.normalize(1))
        assertEquals(366, DailyVerseSchedule.normalize(366))
        assertEquals(1, DailyVerseSchedule.normalize(367))
        assertEquals(366, DailyVerseSchedule.normalize(0))
        assertEquals("08:05", DailyVerseSchedule.formatReminderTime(8 * 60 + 5))
    }
}
