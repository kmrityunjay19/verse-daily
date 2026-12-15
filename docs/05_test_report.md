# Deliverable 7 — Test report

Applies to the **final build** after the UI redesign (English + Indian regional languages; 15 translations, 13 languages; content DB version 2). The UI was rebuilt as a modern Material 3 / Jetpack Compose interface (new palette, gradient daily-verse hero card, floating pill bottom navigation, bottom-sheet pickers, swipe-to-delete, custom reminder dialog, dark theme). All core features and data logic are unchanged.

Environment: macOS host; JDK 17 (Temurin 17.0.21.1+2), Gradle 8.9, Android SDK platform 35 + build-tools 35.0.0; emulator AVD `viceradio` (Android 15 / API 35, google_apis, arm64-v8a, 1080×2400 420 dpi, headless). App under test: `com.versedaily.app` 1.0.0 (versionCode 1), debug build, installed with `adb install -r` over existing app data (settings, reminder and saved verses persisted from earlier tests).

## 1. Build and static checks

| Check | Command | Result |
|---|---|---|
| Content DB (unchanged by redesign) | `python3 tools/build_content_db.py --cache /tmp/content_cache` | 3 English + 12 Indian translations; 466,311 verses; `PRAGMA integrity_check` = ok; DB ~148 MB |
| Debug build + unit tests (final redesign build) | `/tmp/tools/gradle-8.9/bin/gradle --no-daemon assembleDebug testDebugUnitTest` | **BUILD SUCCESSFUL**; APK `app/build/outputs/apk/debug/app-debug.apk` (92,659,748 bytes ≈ 92.7 MB); copied to `dist/verse-daily-1.0.0-debug.apk` |
| Unit tests | `app/build/test-results/testDebugUnitTest/*.xml` | `tests="8" skipped="0" failures="0" errors="0"` |
| APK badging (`aapt2 dump badging dist/verse-daily-1.0.0-debug.apk`) | — | package `com.versedaily.app`, versionCode 1, versionName 1.0.0, minSdk 24, targetSdk 35, compileSdk 35; permissions: `POST_NOTIFICATIONS`, `RECEIVE_BOOT_COMPLETED`, `SCHEDULE_EXACT_ALARM`, generated `com.versedaily.app.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION` |
| Internet permission | `aapt2 dump badging` | `android.permission.INTERNET` **absent** |
| Content DB | `PRAGMA integrity_check` and count queries | ok; 15 translations / 13 languages; 466,311 verses; 366 daily rows; 66 books; 990 book-name rows |
| Translation list in DB | SQL query on `translations` | English: `kjv`, `asv`, `web`; Indian: `hinirv`, `tamirv`, `telirv`, `kanirv`, `malirv`, `marirv`, `gujirv`, `panirv`, `oryirv`, `benirv`, `asmirv`, `urducv`; languages: en, hi, ta, te, kn, ml, mr, gu, pa, or, bn, as, ur |
| Missing-vs-KJV counts | SQL join on `verses` | asv 16, web 7, hinirv 0, tamirv 0, telirv 100, kanirv 73, malirv 2, marirv 17, gujirv 0, panirv 0, oryirv 0, benirv 8, asmirv 14, urducv 4 |
| Localized book names | SQL query on `book_names` | e.g. Genesis = उत्पत्ति (Hindi), ஆதியாகமம் (Tamil), ఆదికాండం (Telugu), پیدائش کی کِتاب (Urdu), ഉല്പത്തി (Malayalam); 66 names per translation |

Unit tests (all pass — logic unchanged, re-run on the final build):
`preferredTranslationIsUsedWhenAvailable`, `missingPreferredTranslationUsesLanguageDefault`, `unsupportedLanguageFallsBackToEnglishKjv`, `supportedLanguageUsesItsDefaultTranslation`, `missingVerseFallsBackToSecondaryText`, `presentVerseIsNotMarkedAsFallback`, `missingInBothTranslationsReturnsNullText`, `dailyVerseDayOfYearStaysInRange`.

## 2. Device/emulator functional checks — redesigned UI (final build)

Each item was exercised on the emulator via `adb` and visually confirmed from screenshots copied to `docs/screenshots/`. App process stayed alive; logcat had no `FATAL EXCEPTION`.

Screenshot index (`docs/screenshots/`):
`01_home_en.png` (Home, light, KJV, saved heart, new app logo), `02_reader_kjv.png` (Reader), `03_search_love_kjv.png` (Search results), `04_saved_verses.png` (Saved, KJV + Tamil cards), `05_settings.png` (Settings top), `06_home_dark.png`, `07_reader_dark.png`, `08_verse_sheet_dark.png`, `09_verse_sheet_light.png`, `10_language_picker.png`, `11_translation_picker.png`, `12_book_chapter_picker.png`, `13_chapter_grid.png`, `14_reader_telugu_fallback.png`, `15_reminder_time_dialog_dark.png`, `16_licenses_dark.png`, `17_saved_tamil_light.png`, `18_home_hindi_light.png`, `19_about_developer.png`, `20_launcher_icon.png` (app drawer with the new adaptive launcher icon).

| # | Feature / test | Steps | Observed result |
|---|---|---|---|
| 1 | Update install / launch / persistence | `adb install -r`, force-stop, `am start -W` | Status ok, TotalTime 1111–1315 ms; persisted state restored (KJV, reminder on 08:00, saved verses, System theme); no crashes |
| 2 | Home (English KJV) | Open Home in light theme | New header "Verse Daily" + date + app logo tile; indigo/violet gradient hero card with "VERSE OF THE DAY", KJV pill, serif verse, "Philippians 4:7" in amber, heart/copy/share round buttons and white "Read" pill; "Open Bible" and "Search" quick cards; reminder card "Every day at 08:00" + "Change time · 08:00"; footer "15 translations · 13 languages · fully offline" |
| 3 | Save from Home | Tap heart on hero card | Heart fills amber and animates; Saved count increases; verse appears in Saved tab |
| 4 | Floating pill bottom navigation | Tap Home / Bible / Search / Saved / Settings | Bar is a floating rounded surface with shadow; selected tab gets an indigo pill and filled icon; screen changes with fade transition |
| 5 | Reader (KJV) | Open Bible tab | Header book name + "Chapter 3 of 28 · King James Version"; translation pill ("KJV"); "Books & chapters" pill; round amber prev/next buttons; verse rows as rounded cards with circular verse-number badges, serif text and favorite icon |
| 6 | Highlight on open | Tap search hit / saved verse | Reader scrolls to the verse and shows it with an indigo-tinted highlight card |
| 7 | Book & chapter picker | "Books & chapters" → New Testament tab → Matthew → chapter 3 | Modal bottom sheet with segmented OT/NT tabs, book cards with number badges and chevrons, 5-column rounded chapter grid; chapter 3 loads (Matthew 3 in Telugu verified) |
| 8 | Verse action sheet | Tap a verse row | Bottom sheet with reference pill, Close icon, verse preview card and three tiles: Save, Copy (indigo), Share (teal). Light (KJV Phil 4:7) and dark (Matt 3:7) variants checked |
| 9 | Copy and Share | Tap Copy / Share in sheet | Copy shows new pill snackbar "Verse copied"; Share opens Android share sheet with text "… — Matthew 3:6 (KJV)" and "Shared from Verse Daily" |
| 10 | Search | Search tab → type "love" → Search | "200 result(s) in KJV for \"love\""; result cards with reference TagPill on the left, chevron at right edge, highlighted match in snippet; first hit Genesis 22:2 |
| 11 | Saved + swipe to delete | Saved tab with KJV and Tamil cards; swipe first card left | Card removed, count changes "2 saved verses" → "1 saved verse", empty/remaining card rendered correctly; Tamil card shows reference, TAMIRV pill, indigo-to-teal accent bar, "Tap to read in the Bible" row and trash button |
| 12 | Navigation bug found and fixed | Open saved verse → Reader → tap Settings → tap Saved | Before fix the Reader stayed on top of Saved restored state; after fix verse jumps use `popUpTo(HOME){saveState=false}` so the Bible tab opens cleanly. Re-tested Saved → Reader → Settings → Saved: Saved tab is shown with its cards |
| 13 | Language picker (bottom sheet) | Settings → "Change language or translation" | Modal bottom sheet "Choose language / English and Indian regional languages"; cards show native script name + "Language · N translations" + chevron; English (3), हिन्दी (1), தமிழ் (1), తెలుగు (1), ಕನ್ನಡ (1), മലയാളം (1), मराठी (1) and scrolling list for the rest; no non-Indian/non-English languages |
| 14 | Translation picker (bottom sheet) | Choose తెలుగు | Second step "Choose translation / తెలుగు · Telugu" shows "Telugu Indian Revised Version (2019)" with radio/check; selecting it updates Settings and Home/Reader; English meta now shown as "English · KJV" (no duplicate "English (English)") |
| 15 | Telugu Home + fallback UI | Select Telugu IRV; open Bible tab → Matthew 3 | Telugu Home with TELIRV pill; Reader shows Telugu text and amber info banner "1 verse(s) are not in Telugu Indian Revised Version (2019); KJV is shown for them."; verse 2 shows KJV English text with teal "KJV fallback" pill; other verses in Telugu |
| 16 | Settings | Settings tab | Header "Settings / Make Verse Daily yours"; "Bible translation" card with icon badge, name, language meta, licence, amber "Change language or translation" button and offline lock note; "Appearance" card with segmented System / Light / Dark selector, "Reading text size" + "18 sp" pill, rounded slider with ticks and serif preview box; "Daily reminder" card with switch, time OutlinedButton and permission hint; "About" card with app logo, version, offline note and "Translations and licenses" button |
| 17 | Dark theme | Settings → Dark; checked Home, Reader, Settings, verse sheet, reminder time dialog, licenses sheet | Full dark palette (#0D0E15 background, indigo accents) applies to all checked screens; status/nav bar icons switch to light; reset to System restored light theme |
| 18 | Reminder time dialog | Settings → 08:00 time button → TimePicker → Set | Custom rounded dialog (dark theme checked) with hour "08" selected, minute "00" unselected, Cancel and Set actions; Set closed dialog; `dumpsys alarm` shows `RTC_WAKEUP … com.versedaily.app.action.DAILY_VERSE` exact alarm `origWhen=2026-12-18 08:00:00.000 window=0 exactAllowReason=permission` |
| 19 | Translations and licenses | Settings (scrolled) → "Translations and licenses" | Modal bottom sheet with rounded cards for each translation (language, licence, attribution); Close/back dismisses; dark theme screenshot taken |
| 20 | Snackbar styling | Copy / reminder changes | Rounded inverse-surface Snackbar shown above floating nav bar |
| 21 | About → developer details | Settings scrolled to About; tap GitHub row | About card shows "Developed by Mrityunjay Kumar" with MK badge (shown once), one clickable GitHub row (github.com/kmrityunjay19), and the clickable note "Found an issue or have a suggestion? Reach out by email at kmrityunjay56@gmail.com." The LinkedIn row, separate Email row and tools/import hint were removed. Tapping GitHub opened Chrome via ACTION_VIEW; Back returned to the app; no crash. Home tab remains in the bottom bar as before |
| 22 | App logo and launcher icon | Installed new build; viewed Home, About and the Pixel Launcher app drawer | Supplied navy tile with gold cross, open book and arc is the launcher icon (adaptive icon, circular mask in the app drawer) and appears in the Home header and About header at 46–48 dp. Legacy mipmap PNGs, the adaptive foreground/background and the old vector `ic_launcher` was removed; `aapt2 dump badging` shows `@mipmap/ic_launcher` |

## 3. Earlier functional verification (pre-redesign build, logic unchanged)

The following was verified before the redesign on the same data/logic; after the redesign only spot checks were repeated (see §2). Paths that changed visually were re-checked: language/translation pickers, Telugu fallback, copy/share, alarms, dark theme, time picker, licenses.

| Feature | Earlier verified result | Re-checked after redesign? |
|---|---|---|
| Hindi UI (Home/Reader, localized book names, daily verse 17 Dec HINIRV) | Pass | Hindi Home screenshot after redesign; full Hindi reader flow not repeated |
| Tamil UI + Tamil saved verse | Pass | Saved Tamil card and 18_home_hindi screenshot captured; Tamil reader flow not repeated |
| Search KJV "love" 200 results | Pass | Yes (screenshot 03) |
| Offline cold start (Wi-Fi + data off) | 889 ms, no network permission | Static check repeated (no INTERNET); cold start timing not repeated |
| Notification permission + exact alarm | Pass, alarm scheduled | Exact alarm scheduling re-verified via dumpsys after Set in redesigned dialog |
| Real notification delivery at 08:00 (Hindi) | Delivered at 08:00:10 GMT, next alarm rescheduled | **Not re-run after redesign** (notification/receiver code unchanged) |
| Boot reschedule | Not tested (time-change path exercised) | Not tested |
| Earlier dark mode / copy / share / time picker on pre-redesign build | Passed | All re-verified on redesigned UI |

## 4. Functional spec coverage (final catalogue)

| Spec item | Status |
|---|---|
| English + Indian regional languages only | Pass: DB has 3 English translations + 12 Indian languages; picker shows no other languages |
| Offline verse access | Pass (bundled DB, no INTERNET permission; earlier cold-start test 889 ms) |
| Multilingual content model | Pass (15 translations, 13 languages, per-translation localized book names) |
| Language and translation selection | Pass (two-step bottom sheet from Settings/Reader; persisted; Hindi, Telugu, Tamil, English KJV exercised in UI) |
| Fallback behavior | Pass (unit tests + redesigned Telugu Matthew 3 banner and "KJV fallback" pill) |
| Daily verse + daily verse in selected language | Pass (Hindi, Tamil, Telugu, English Home variants exercised across builds) |
| Notifications | Pass on earlier build (permission flow, exact alarm, delivered at 08:00 in Hindi, rescheduled); exact-alarm scheduling re-verified after redesign, delivery itself not re-run |
| Favorites / Search / licenses | Pass (save, swipe-delete, delete icon, KJV search, licenses sheet) |
| Copy / share / dark theme / time picker | Pass on redesigned UI |
| Reader "Read" from Home, prev/next, book picker, chapter grid | Pass on redesigned UI (picker + grid + verse sheet + highlight tested; prev/next buttons present, not individually tapped in final pass) |
| Feature parity with original core flow | Pass: Home daily verse, reminder, Open Bible/Search, Reader, Search, Saved, Settings |

## 5. Not verified / limits

- **Only 4 languages opened in the UI:** English, Hindi, Tamil (saved/home/earlier flows), Telugu (redesigned flow). Kannada, Malayalam, Marathi, Gujarati, Punjabi, Odia, Bengali, Assamese and Urdu were verified at the database level only.
- **Urdu (RTL, Perso-Arabic script):** stored and queried correctly at DB level, but UI rendering/alignment was not visually checked.
- **Release build:** only debug APK built and debug-signed; no release keystore/signing or R8/minification verification.
- **Real devices:** not tested on physical hardware; OEM battery/auto-start managers may affect alarms/boot rescheduling.
- **Android versions below API 35:** only the API 35 emulator ran; older permission/AlarmManager paths handled in code but not exercised.
- **Boot receiver:** rescheduling on `BOOT_COMPLETED` was not tested by rebooting.
- **Notification delivery after redesign:** actual 08:00 notification was delivered on the earlier build; after redesign the alarm was confirmed scheduled for 2026-12-18 08:00 via dumpsys, but delivery was not waited for again.
- **Search with Indian-script queries:** not typed in the UI (ADB input text cannot enter Unicode reliably); SQLite `LIKE` is ASCII-case-insensitive only.
- **Font-size slider drag:** in code and visible in Settings preview; slider drag change was not re-screenshotted after redesign.
- **Launcher icon on old Android versions:** the adaptive icon was checked in the API 35 Pixel Launcher (circle mask); the legacy mipmap PNGs for API 24–25 were not opened on an older launcher.
- **Screenshots:** the 20 files in `docs/screenshots/` are from the final build (some dark-mode captures taken earlier in the same test session; `01_home_en.png`, `19_about_developer.png` and `20_launcher_icon.png` show the new app logo); intermediate captures are in `/tmp`.

## 6. Known issues / limitations

- UI labels remain English only (Bible text and book names are in the selected language); long translation names are truncated in the Reader subtitle (e.g. "Chapter 3 of 28 · Telugu Indian Revised Version (…").
- Some Indian translations (notably Telugu) combine verses, so the KJV fallback shows the merged KJV verse text with a "KJV fallback" label for the missing verse number (e.g. Telugu Matthew 3:2 duplicates the end of verse 1).
- Telugu IRV displays the source text with cross-reference notes in parentheses (e.g. "(ఇబ్రా. 1:10…)") because the eBible VPL text includes them.
- Share is plain text (no image card).
- Single daily reminder time; favorites deduplicate by verse reference across translations.
- CC BY-SA 4.0 Indian translations require attribution and share-alike; the app shows attribution in Settings → Translations and licenses. If you redistribute modified texts, keep the same licence and attribution.
