# Deliverable 4 — Implementation plan

## Phase 1 — APK analysis ✅
- Inspect the supplied APK with authorized static tools only (apktool, jadx, aapt2, unzip).
- Record package/version/SDK, stack, manifest components and permissions, assets/content formats, storage, network endpoints, daily verse logic and notifications with evidence paths.
- Output: `docs/01_apk_analysis.md`.

## Phase 2 — Functional specification ✅
- Inventory every screen/activity and flow; table of features vs observed behavior; data models; limitations/opportunities; reusable ideas vs proprietary assets/code.
- Output: `docs/02_screen_feature_inventory.md`.

## Phase 3 — Build our version ✅
1. **Architecture:** Compose + Material 3, single Activity, MVVM with `StateFlow`, manual DI container, read-only bundled SQLite content store, Room for favorites, DataStore for settings, AlarmManager + BroadcastReceiver notifications. No network permission.
2. **Content pipeline:**
   - `tools/build_content_db.py` downloads public-domain/openly licensed texts for English and Indian regional languages only: getBible v2 JSON (KJV, ASV, WEB), eBible.org VPL + USFX `BookNames.xml` (Indian Revised Version in Hindi, Tamil, Telugu, Kannada, Malayalam, Marathi, Gujarati, Punjabi, Odia, Bengali, Assamese; Urdu Open Contemporary Version). It writes `app/src/main/assets/databases/bible.db` (15 translations, 13 languages, 466,311 verses, 366 daily rows, ~148 MB) with per-translation localized book names.
   - `tools/daily_verses.json` supplies 194 curated daily references mapped over day-of-year 1..366.
   - `tools/import_translation.py` imports additional translations later.
3. **App implementation:**
   - data: `Models.kt`, `BibleContentStore.kt`, `Favorites.kt`, `SettingsRepository.kt`, `BibleRepository.kt`
   - domain: `FallbackResolver.kt`, `DailyVerseSchedule.kt` (+ unit tests)
   - notify: `NotificationHelper.kt`, `DailyVerseScheduler.kt`, `DailyVerseReceiver.kt`, `BootReceiver.kt`
   - ui: `AppViewModel.kt`, `Theme.kt`, `Components.kt`, `VerseDailyRoot.kt`, `HomeScreen.kt`, `ReaderScreen.kt`, `SearchScreen.kt`, `SavedScreen.kt`, `SettingsScreen.kt`
   - app shell: `VerseDailyApp.kt`, `MainActivity.kt`, `AppContainer.kt`; own package `com.versedaily.app`; own adaptive-style vector icons/theme.
4. **Deliberate scope:** reproduce core observed features (daily verse card, offline reader, book/chapter picker, translation/language picker with fallback, search, favorites, copy/share, reminder notification, theme/font settings, licenses view). Omit ads/accounts/plans/podcasts/quiz/prayer/devotionals/audio/widgets.
5. **Toolchain setup (done during session; ephemeral `/tmp`):** JDK 17, Android cmdline-tools + SDK 35, Gradle 8.9, emulator + API 35 google_apis arm64-v8a system image. `local.properties` points to `/tmp/tools/sdk`; regenerate as needed on another machine.

Milestones:
- M1 content DB built and validated (15 translations / 13 languages, daily rows, integrity check).
- M2 Android project compiles: Gradle `assembleDebug`.
- M3 unit tests pass: `FallbackResolverTest` (8 tests).
- M4 APK installed and launched on API 35 emulator.
- M5 feature verification on emulator (see Phase 4).

## Phase 4 — Verification ✅
- Build with Gradle (`assembleDebug testDebugUnitTest`); confirm badging via `aapt2 dump badging`; copy APK to `dist/`.
- Unit tests cover fallback chain (preferred, language default, English fallback, language default pick, verse fallback present/missing, day-of-year range).
- Emulator checks with screenshots + logcat + `dumpsys` evidence:
  - Fresh install; Home renders with today's date, daily verse and footer "15 translations · 13 languages · fully offline"; language picker lists English (3) and the 12 Indian languages with no other languages.
  - Hindi selection: Home shows Hindi daily verse (HINIRV) with Hindi reference; Reader shows "उत्पत्ति" (Genesis) and Hindi text.
  - Telugu: Reader shows "ఆదికాండం" and Telugu text; book picker shows Telugu book names; Matthew 3 shows the KJV fallback banner and "KJV fallback" label on verse 2 (missing in TELIRV).
  - Tamil: Home shows Tamil daily verse (TAMIRV); Reader shows "மத்தேயு" chapter 3 in Tamil; daily verse saved and listed in Saved.
  - English KJV search for "love" returns 200 results with highlighted terms.
  - Translations and licenses bottom sheet lists all 15 translations with licence, attribution and source; About states 15 translations in 13 languages.
  - Reminder (Hindi active): toggle requests POST_NOTIFICATIONS on Android 13+; with exact-alarm app-op allowed, `dumpsys alarm` shows `window=0 exactAllowReason=permission` for 17 Dec 08:00; after setting the clock to 17 Dec 07:59:15 GMT, notification "Verse of the Day" with Hindi Philippians 4:7 (HINIRV) delivered at 08:00 on channel `daily_verse`; next alarm rescheduled for 18 Dec 08:00.
  - Offline: no INTERNET permission in manifest/package; Wi-Fi and data off, force-stop, cold start in 889 ms; Home renders Hindi verse for 17 Dec 2026 with reminder on.
- Document everything honestly in `docs/05_test_report.md`, including not-verified items (e.g., release-signed build, real devices, notification on API < 26/33, OEM exact-alarm dialogs, 9 of the 12 Indian translations not opened in the UI, Urdu RTL rendering).
