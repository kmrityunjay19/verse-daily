# Deliverable 3 — Architecture and data model

## 1. Recommended architecture (and what we built)

Analysis of the original showed: offline-first Bible text bundled in assets, local user store, local alarms, and network only for optional extras. For our app:

- **Platform:** Kotlin 2.0.21, AGP 8.7.3, Gradle 8.9, Kotlin DSL, KSP 2.0.21-1.0.28.
- **UI:** Jetpack Compose (BOM 2024.12.01) + Material 3 + `material-icons-extended`, single Activity (`MainActivity`) with Compose Navigation (`navigation-compose` 2.8.5) bottom bar: Home, Bible, Search, Saved, Settings.
- **State:** one `AppViewModel` (`StateFlow<UiState>`) driven by repository flows (MVVM, UDF-style).
- **DI:** manual `AppContainer` created in `VerseDailyApp` (no DI framework for a small app).
- **Data layer:**
  - `BibleContentStore` — opens the bundled read-only SQLite `assets/databases/bible.db`. On first launch (or when `CONTENT_VERSION` changes) it is copied to `filesDir/content/bible.db` and opened with `SQLiteDatabase.OPEN_READONLY`.
  - `Favorites.kt` — Room database `user.db` with a single `favorites` table (favorites only; Room runtime + KSP compiler).
  - `SettingsRepository` — DataStore Preferences (`settings.preferences_pb`): language code, translation code, theme, font size, reminder enabled/time, last book/chapter.
  - `BibleRepository` — single source of truth for translations, books, chapters, search, daily verse, favorites; all IO on `Dispatchers.IO`.
- **Domain:** `FallbackResolver` (pure translation/verse fallback rules), `DailyVerseSchedule` (day-of-year and time formatting).
- **Notifications:** `DailyVerseScheduler` (AlarmManager), `DailyVerseReceiver` (worker receiver: shows notification, reschedules), `BootReceiver` (boot/time/timezone), `NotificationHelper` (channel + notification builder).
- **Dependencies:** Compose, Navigation, Lifecycle, Activity Compose, DataStore Preferences 1.1.1, Room 2.6.1 (runtime/ktx/KSP compiler), coroutines 1.9.0, core library desugaring (`java.time`), JUnit 4.13.2 for unit tests. **No networking library; no INTERNET permission.**

### Project layout

```
settings.gradle.kts / build.gradle.kts / gradle.properties / local.properties / gradlew
app/build.gradle.kts
app/src/main/AndroidManifest.xml
app/src/main/assets/databases/bible.db                 (prebuilt content DB, ~148 MB)
app/src/main/java/com/versedaily/app/
  VerseDailyApp.kt, MainActivity.kt, AppContainer.kt
  data/    Models.kt, BibleContentStore.kt, Favorites.kt, SettingsRepository.kt, BibleRepository.kt
  domain/  FallbackResolver.kt, DailyVerseSchedule.kt
  notify/  NotificationHelper.kt, DailyVerseScheduler.kt, DailyVerseReceiver.kt, BootReceiver.kt
  ui/      AppViewModel.kt, Theme.kt, Components.kt, VerseDailyRoot.kt,
           HomeScreen.kt, ReaderScreen.kt, SearchScreen.kt, SavedScreen.kt, SettingsScreen.kt
app/src/main/res/{values/*,drawable/ic_notification.xml,drawable-nodpi/ic_app_logo.png,drawable-nodpi/ic_launcher_foreground.png,mipmap-*/ic_launcher*.png,mipmap-anydpi-v26/ic_launcher*.xml}
app/src/test/java/com/versedaily/app/domain/FallbackResolverTest.kt
tools/build_content_db.py, tools/daily_verses.json, tools/import_translation.py
docs/, dist/
```

## 2. Content data model (`bible.db`)

Designed for multiple languages/translations from the start. The catalogue covers **English and Indian regional languages only**.

```sql
CREATE TABLE translations(
  id INTEGER PRIMARY KEY,
  code TEXT NOT NULL UNIQUE,             -- e.g. 'kjv', 'hinirv', 'tamirv'
  language_code TEXT NOT NULL,           -- en, hi, ta, te, kn, ml, mr, gu, pa, or, bn, as, ur
  language_name TEXT NOT NULL,           -- English name of the language
  native_language_name TEXT NOT NULL,    -- e.g. हिन्दी, தமிழ், اردو
  name TEXT NOT NULL, short_name TEXT NOT NULL,
  license TEXT NOT NULL, license_url TEXT,
  source TEXT NOT NULL, attribution TEXT,
  is_default INTEGER NOT NULL DEFAULT 0  -- default translation for its language
);

CREATE TABLE books(                       -- canonical 66-book Protestant canon, ids 1..66
  book_id INTEGER PRIMARY KEY, name TEXT, short_name TEXT,
  testament TEXT,                         -- 'OT' or 'NT'
  ord INTEGER
);

CREATE TABLE book_names(                  -- localized book names per translation
  translation_id INTEGER NOT NULL, book_id INTEGER NOT NULL, name TEXT NOT NULL,
  PRIMARY KEY(translation_id, book_id)
);

CREATE TABLE verses(
  translation_id INTEGER NOT NULL, book_id INTEGER NOT NULL,
  chapter INTEGER NOT NULL, verse INTEGER NOT NULL, text TEXT NOT NULL,
  PRIMARY KEY(translation_id, book_id, chapter, verse)
) WITHOUT ROWID;
CREATE INDEX idx_verses_ref ON verses(book_id, chapter, verse);

CREATE TABLE daily_verses(
  day_of_year INTEGER PRIMARY KEY,        -- 1..366
  book_id INTEGER NOT NULL, chapter INTEGER NOT NULL, verse INTEGER NOT NULL
);

CREATE TABLE meta(key TEXT PRIMARY KEY, value TEXT NOT NULL);
```

Verified contents of the shipped DB (`PRAGMA integrity_check` = ok):

- 66 books, 990 `book_names` rows (66 × 15), 366 `daily_verses` rows, **466,311 verse rows**.
- `meta`: `schema_version=1`, `daily_reference_count=194`, `translation_count=15`, `language_count=13`, `verse_total=466311`, `built_at`.

| id | code | language | translation | license | source | verses |
|---|---|---|---|---|---|---|
| 1 | `kjv` (default en) | English | King James Version | Public domain (US/most countries; Crown patent UK) | getBible v2 `kjv` | 31,102 |
| 2 | `asv` | English | American Standard Version (1901) | Public Domain | getBible v2 `asv` | 31,086 |
| 3 | `web` | English | World English Bible | Public Domain (name is a trademark) | getBible v2 `web` | 31,095 |
| 4 | `hinirv` (default hi) | हिन्दी | Hindi Indian Revised Version (2019) | **CC BY-SA 4.0** | eBible.org `hin2017` | 31,104 |
| 5 | `tamirv` (default ta) | தமிழ் | Tamil Indian Revised Version (2019) | **CC BY-SA 4.0** | eBible.org `tam2017` | 31,103 |
| 6 | `telirv` (default te) | తెలుగు | Telugu Indian Revised Version (2019) | **CC BY-SA 4.0** | eBible.org `tel2017` | 31,004 |
| 7 | `kanirv` (default kn) | ಕನ್ನಡ | Kannada Indian Revised Version (2019) | **CC BY-SA 4.0** | eBible.org `kanirv` | 31,031 |
| 8 | `malirv` (default ml) | മലയാളം | Malayalam Indian Revised Version (2019) | **CC BY-SA 4.0** | eBible.org `mal` | 31,102 |
| 9 | `marirv` (default mr) | मराठी | Marathi Indian Revised Version (2019) | **CC BY-SA 4.0** | eBible.org `mar` | 31,087 |
| 10 | `gujirv` (default gu) | ગુજરાતી | Gujarati Indian Revised Version (2019) | **CC BY-SA 4.0** | eBible.org `guj2017` | 31,104 |
| 11 | `panirv` (default pa) | ਪੰਜਾਬੀ | Punjabi Indian Revised Version (2019) | **CC BY-SA 4.0** | eBible.org `pan` | 31,104 |
| 12 | `oryirv` (default or) | ଓଡ଼ିଆ | Odia Indian Revised Version (2019) | **CC BY-SA 4.0** | eBible.org `ory` | 31,104 |
| 13 | `benirv` (default bn) | বাংলা | Bengali Indian Revised Version (2019) | **CC BY-SA 4.0** | eBible.org `benirv` | 31,096 |
| 14 | `asmirv` (default as) | অসমীয়া | Assamese Indian Revised Version (2019) | **CC BY-SA 4.0** | eBible.org `asmfb` | 31,090 |
| 15 | `urducv` (default ur) | اردو | Urdu Open Contemporary Version | **CC BY-SA 4.0** | eBible.org `urdoucv` | 31,099 |

Totals: **15 translations, 13 languages** (English + 12 Indian languages), 466,311 verses.

### Licenses and attribution
- **English KJV, ASV, WEB:** public domain (see licence text stored per row).
- **Indian translations (IRV in 11 languages + OUCV in Urdu):** Creative Commons Attribution-ShareAlike 4.0 International (CC BY-SA 4.0), obtained from eBible.org:
  - Indian Revised Version (IRV) © Bridge Connectivity Solutions (Malayalam: Bridge Communication Systems), years as recorded per translation (`docs/03` table / `translations.attribution`), CC BY-SA 4.0, via eBible.org.
  - Urdu Open Contemporary Version (OUCV) © 1999, 2005, 2022, 2024 Biblica, Inc., CC BY-SA 4.0, via eBible.org.
- Attribution, licence name and source URL are stored in `translations` and displayed in-app under **Settings → Translations and licenses**.
- Changes made during build: text was converted from eBible.org's plain-text VPL files into SQLite rows, whitespace was normalized, empty lines were skipped, and book names came from the USFX `BookNames.xml`. These adapted files remain under CC BY-SA 4.0; the attribution above and the app's licence dialog identify the source and adaptation.
- Public-domain texts (`getBible` JSON) were likewise normalized into the same schema.

### Daily verses
`tools/daily_verses.json` holds 194 curated single-verse references, all validated against KJV by the build script. Day-of-year `d` (1..366) maps to `refs[(d-1) % 194]`. Leap day (366) is included.

### Fallback rules (`FallbackResolver`)
Translation resolution:
1. Saved/preferred translation code exists → use it (`PREFERRED`).
2. Else default translation for preferred language → else first translation for that language (`LANGUAGE_DEFAULT`, note shown).
3. Else English KJV → else first English → else first translation (`ENGLISH_FALLBACK`, note shown).

Verse resolution:
- Reader loads chapter in the active translation plus the same chapter in KJV and merges: any verse number missing in the active translation is shown with KJV text, marked `usedFallback`, with a chapter banner ("n verse(s) are not in …; KJV is shown for them.") and a per-verse "KJV fallback" label.
- Daily verse: if missing in the active translation, KJV text is shown with a fallback note.
- Verses missing versus KJV per translation: ASV 16, WEB 7, Telugu 100, Kannada 73, Marathi 17, Assamese 14, Bengali 8, Urdu 4, Malayalam 2, others 0 (some Indian translations combine two KJV verses into one, so the KJV fallback shows the merged verse text as well).
- Book names are localized per translation from `BookNames.xml` (e.g. Genesis is "उत्पत्ति" in Hindi, "ஆதியாகமம்" in Tamil, "ఆదికాండం" in Telugu, "پیدائش کی کِتاب" in Urdu).

## 3. User data model (Room, `user.db`)

```
FavoriteEntity(id PK auto, translationId, translationShort, languageCode,
               bookId, chapter, verse, reference, text, createdAt)
unique index (bookId, chapter, verse)
```
Favorites are keyed by verse reference (one entry per verse); the text snapshot is stored in the translation active at save time. Saved list is ordered newest first; tapping opens the reader at that chapter/verse with the verse highlighted using the currently active translation. Deleting removes the row.

## 4. Settings and metadata
- DataStore `settings`: `language_code`, `translation_code`, `theme_mode` (SYSTEM/LIGHT/DARK), `font_size` (12–32, default 18), `reminder_enabled`, `reminder_minute` (default 480 = 08:00), `last_book`, `last_chapter`.
- SharedPreferences `reminder_meta`: `next_trigger_ms` (diagnostic).
- SharedPreferences `content_meta`: `content_version` to refresh the copied asset DB (currently `CONTENT_VERSION = 2` in `BibleContentStore.kt`).
- First run: if no saved translation, pick the default for `Locale.getDefault().language` (e.g. `hi`→HINIRV, `ta`→TAMIRV, `te`→TELIRV, `ml`→MALIRV, `kn`→KANIRV, `mr`→MARIRV, `gu`→GUJIRV, `pa`→PANIRV, `or`→ORYIRV, `bn`→BENIRV, `as`→ASMIRV, `ur`→OUCV), else KJV.

## 5. Notifications design
- Channel `daily_verse` ("Daily verse reminder", importance DEFAULT), created in `VerseDailyApp.onCreate`.
- `DailyVerseScheduler.schedule(minuteOfDay)` computes next occurrence of HH:mm (today or tomorrow), uses `setExactAndAllowWhileIdle` when `canScheduleExactAlarms()` (or API < 31), else `setAndAllowWhileIdle`, single daily one-shot; `PendingIntent` to `DailyVerseReceiver` (not exported).
- `DailyVerseReceiver`: `goAsync()`, resolves translation, loads today's daily verse, posts notification (title "Verse of the Day", BigText with verse, reference, translation code and fallback tag), then reschedules the next day while reminder is enabled.
- `BootReceiver` (exported, BOOT_COMPLETED / TIME_SET / TIMEZONE_CHANGED) reschedules if enabled.
- Manifest permissions: `POST_NOTIFICATIONS`, `RECEIVE_BOOT_COMPLETED`, `SCHEDULE_EXACT_ALARM`. On Android 13+ the app requests notification permission when the reminder is enabled (and Settings has an "Allow notifications" shortcut if denied).
- Tapping the notification opens `MainActivity` (Home) via `EXTRA_OPEN_HOME`; `MainActivity.onNewIntent` handles it.

## 6. Import procedure for additional translations

Two paths:

**A. JSON translation (getBible v2 or scrollmapper) — `tools/import_translation.py`.** It accepts:
- **getBible v2 JSON** (`https://api.getbible.net/v2/<code>.json`) — detected by `"books"` list;
- **scrollmapper JSON** (`formats/json/<CODE>.json`) — detected by top-level `"translation"`/`"books"`.

It requires exactly 66 books, inserts `translations`, `book_names`, `verses`, and reports the verse count and how many KJV verses are missing (those get automatic KJV fallback).

```bash
curl -L -o /tmp/new-translation.json https://api.getbible.net/v2/<code>.json

python3 tools/import_translation.py \
  --input /tmp/new-translation.json \
  --db app/src/main/assets/databases/bible.db \
  --id 16 --code <code> --lang <bcp47> --language "<English language name>" \
  --native-language "<native name>" --name "<Full translation name>" --short <SHORT> \
  --license "<license>" --license-url "<url>" --source "<source URL/name>" \
  --attribution "<author/publisher>" [--default] [--force]
```

**B. eBible.org VPL + USFX translation** (the format used for all Indian translations here): add one entry to `TRANSLATIONS` in `tools/build_content_db.py` with `fmt="ebible"`, `vpl_url`, `usfx_url`, language metadata and licence/attribution, then run:

```bash
python3 tools/build_content_db.py            # downloads into tools/.cache and rebuilds bible.db
```

It parses the `*_vpl.txt` file (one verse per line) and localized book names from USFX `BookNames.xml`.

After either path:
1. Bump `CONTENT_VERSION` in `app/src/main/java/com/versedaily/app/data/BibleContentStore.kt` (currently `2`) so installed devices replace their copied `bible.db`.
2. Existing language codes need no app code change; the picker reads the database. A new device-language default mapping goes in `AppViewModel.defaultTranslationFor`.
3. Rebuild: `./gradlew assembleDebug`.

`tools/build_content_db.py` rebuilds the whole catalogue from sources (`--cache DIR` to change the cache folder; `--out PATH` to change the output). It validates daily refs, runs `VACUUM` and `PRAGMA integrity_check`. `tools/daily_verses.json` holds the daily reference list.

License policy: only add public-domain, Creative Commons, or similarly open texts. Record licence and attribution; CC BY-SA texts keep their attribution and share-alike terms (shown in Settings → Translations and licenses). Do not import copyrighted translations without permission.

## 7. Build instructions

Environment used: Temurin JDK 17 (`/tmp/tools/jdk-17.0.21.1+2/Contents/Home`), Android SDK at `/tmp/tools/sdk` (platforms;android-35, build-tools;35.0.0, platform-tools), Gradle 8.9 (or the bundled wrapper `./gradlew`, which downloads Gradle 8.9).

```bash
cd /Users/mrityunjaykumar/Bible
export JAVA_HOME=/path/to/jdk-17
export ANDROID_HOME=/path/to/android-sdk
# local.properties: sdk.dir=/path/to/android-sdk  (already present: /tmp/tools/sdk)
./gradlew assembleDebug testDebugUnitTest
# APK: app/build/outputs/apk/debug/app-debug.apk
# Prebuilt copy: dist/verse-daily-1.0.0-debug.apk
```

Notes:
- Debug APK is debug-signed by the Android debug key. Release build needs your own signing config. Do not use the debug APK for production.
- The content DB is ~148 MB (15 translations); the debug APK is ~92.7 MB compressed.
- Minimum toolchain: JDK 17; compileSdk/targetSdk 35; minSdk 24.
- If `local.properties` points to a missing SDK, replace `sdk.dir` with your SDK path.
- Python 3 is needed only for `tools/*.py`.

### Run on an emulator / device

```bash
adb install -r dist/verse-daily-1.0.0-debug.apk
adb shell am start -n com.versedaily.app/.MainActivity
```
Emulator used in testing: AVD `viceradio`, Android 15 (API 35) google_apis arm64-v8a, 1080×2400 420 dpi, launched headless (`-no-window -no-audio -gpu swiftshader_indirect`).

## 8. Design decisions and scope

- **Content scope:** English and Indian regional languages only, per request. Removed from the earlier build: Spanish, French, Portuguese, German, Chinese, Korean, Tagalog, Vietnamese, Russian. English remains because KJV is the daily-verse base and fallback translation.
- **Omitted deliberately:** audio playback/download, podcasts, daily bread, devotionals, quotes/mood, reading plans, quizzes/jigsaw, prayer recording, login/account/sync, ads, widgets, notes/highlight colors, streaks ("Amen"), cloud content.
- **Trade-offs:** SQLite `LIKE` search is simple and offline but ASCII-case-insensitive only for Latin letters (works for exact-script Indian queries) and capped at 200 hits; single daily reminder time; favorites keyed by verse reference; UI labels remain English while Bible text and book names are in the selected language. Urdu text is Perso-Arabic (RTL) and relies on Compose's bidi rendering inside a left-aligned text column (not visually verified).

## 9. Verification summary
See `docs/05_test_report.md`. In short: `assembleDebug testDebugUnitTest` succeeds (8/8 unit tests, APK ~92.7 MB), the APK installs on the API 35 emulator, and the redesigned UI was exercised: Home (light/dark), Reader, Search, Saved (swipe-to-delete), Settings, bottom-sheet language/translation pickers (English + 12 Indian languages), Telugu KJV fallback banner/labels, verse action sheet (Save/Copy/Share), book/chapter picker and grid, custom reminder time dialog, licences bottom sheet, and exact reminder scheduling. Before the redesign the same data/logic also passed Hindi/Tamil flows, real 08:00 notification delivery in Hindi with next-day reschedule, and airplane-mode cold start; see the test report for what was and was not re-run after the redesign.
