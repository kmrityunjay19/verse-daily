package com.versedaily.app.data

import android.content.Context
import android.database.Cursor
import android.database.sqlite.SQLiteDatabase
import java.io.File

/**
 * Read-only access to the bundled content database (assets/databases/bible.db).
 * The asset is copied once into app-private storage. No network access is used.
 */
class BibleContentStore(private val context: Context) {

    private val db: SQLiteDatabase by lazy { openAndCopy() }

    private fun openAndCopy(): SQLiteDatabase {
        val prefs = context.getSharedPreferences("content_meta", Context.MODE_PRIVATE)
        val dir = File(context.filesDir, "content").apply { mkdirs() }
        val target = File(dir, "bible.db")
        val installed = prefs.getInt(KEY_CONTENT_VERSION, 0)
        if (!target.exists() || installed != CONTENT_VERSION) {
            val tmp = File(dir, "bible.db.tmp")
            context.assets.open("databases/bible.db").use { input ->
                tmp.outputStream().use { output -> input.copyTo(output) }
            }
            if (!tmp.renameTo(target)) {
                tmp.copyTo(target, overwrite = true)
                tmp.delete()
            }
            prefs.edit().putInt(KEY_CONTENT_VERSION, CONTENT_VERSION).apply()
        }
        return SQLiteDatabase.openDatabase(target.absolutePath, null, SQLiteDatabase.OPEN_READONLY)
    }

    fun translations(): List<TranslationInfo> =
        db.rawQuery(
            "SELECT id, code, language_code, language_name, native_language_name, name, short_name, " +
                "license, license_url, source, attribution, is_default FROM translations ORDER BY id",
            null,
        ).use { c ->
            buildList {
                while (c.moveToNext()) add(c.toTranslation())
            }
        }

    fun books(translationId: Int): List<BookInfo> =
        db.rawQuery(
            "SELECT b.book_id, COALESCE(n.name, b.name) AS localized_name, b.short_name, b.testament " +
                "FROM books b LEFT JOIN book_names n ON n.book_id = b.book_id AND n.translation_id = ? " +
                "ORDER BY b.ord",
            arrayOf(translationId.toString()),
        ).use { c ->
            buildList {
                while (c.moveToNext()) {
                    add(BookInfo(c.getInt(0), c.getString(1), c.getString(2), c.getString(3)))
                }
            }
        }

    fun bookNames(translationId: Int): Map<Int, String> =
        db.rawQuery(
            "SELECT b.book_id, COALESCE(n.name, b.name) FROM books b " +
                "LEFT JOIN book_names n ON n.book_id = b.book_id AND n.translation_id = ?",
            arrayOf(translationId.toString()),
        ).use { c ->
            buildMap {
                while (c.moveToNext()) put(c.getInt(0), c.getString(1))
            }
        }

    fun bookName(translationId: Int, bookId: Int): String =
        db.rawQuery(
            "SELECT COALESCE(n.name, b.name) FROM books b LEFT JOIN book_names n " +
                "ON n.book_id = b.book_id AND n.translation_id = ? WHERE b.book_id = ?",
            arrayOf(translationId.toString(), bookId.toString()),
        ).use { c -> if (c.moveToFirst()) c.getString(0) else "Book $bookId" }

    fun chapter(translationId: Int, bookId: Int, chapter: Int): List<Verse> =
        db.rawQuery(
            "SELECT book_id, chapter, verse, text FROM verses " +
                "WHERE translation_id = ? AND book_id = ? AND chapter = ? ORDER BY verse",
            arrayOf(translationId.toString(), bookId.toString(), chapter.toString()),
        ).use { c ->
            buildList {
                while (c.moveToNext()) add(Verse(c.getInt(0), c.getInt(1), c.getInt(2), c.getString(3)))
            }
        }

    fun maxChapter(translationId: Int, bookId: Int): Int =
        db.rawQuery(
            "SELECT MAX(chapter) FROM verses WHERE translation_id = ? AND book_id = ?",
            arrayOf(translationId.toString(), bookId.toString()),
        ).use { c -> if (c.moveToFirst() && !c.isNull(0)) c.getInt(0) else 1 }

    fun chapterCounts(translationId: Int): Map<Int, Int> =
        db.rawQuery(
            "SELECT book_id, MAX(chapter) FROM verses WHERE translation_id = ? GROUP BY book_id",
            arrayOf(translationId.toString()),
        ).use { c ->
            buildMap {
                while (c.moveToNext()) put(c.getInt(0), c.getInt(1))
            }
        }

    fun dailyRef(dayOfYear: Int): VerseRef {
        val day = dayOfYear.coerceIn(1, 366)
        db.rawQuery(
            "SELECT book_id, chapter, verse FROM daily_verses WHERE day_of_year = ?",
            arrayOf(day.toString()),
        ).use { c ->
            return if (c.moveToFirst()) VerseRef(c.getInt(0), c.getInt(1), c.getInt(2))
            else VerseRef(43, 3, 16)
        }
    }

    fun search(translationId: Int, query: String, limit: Int = 200): List<Verse> {
        val escaped = query.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_")
        val pattern = "%$escaped%"
        return db.rawQuery(
            "SELECT book_id, chapter, verse, text FROM verses " +
                "WHERE translation_id = ? AND text LIKE ? ESCAPE '\\' " +
                "ORDER BY book_id, chapter, verse LIMIT ?",
            arrayOf(translationId.toString(), pattern, limit.toString()),
        ).use { c ->
            buildList {
                while (c.moveToNext()) add(Verse(c.getInt(0), c.getInt(1), c.getInt(2), c.getString(3)))
            }
        }
    }

    private fun Cursor.toTranslation() = TranslationInfo(
        id = getInt(0),
        code = getString(1),
        languageCode = getString(2),
        languageName = getString(3),
        nativeLanguageName = getString(4),
        name = getString(5),
        shortName = getString(6),
        license = getString(7),
        licenseUrl = getString(8),
        source = getString(9),
        attribution = getString(10),
        isDefault = getInt(11) != 0,
    )

    companion object {
        /** Bump this when assets/databases/bible.db is rebuilt with schema/data changes. */
        const val CONTENT_VERSION = 2
        private const val KEY_CONTENT_VERSION = "content_version"
        const val FALLBACK_TRANSLATION_CODE = "kjv"
    }
}
