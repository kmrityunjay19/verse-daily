# Deliverable 2 — Screen and feature inventory

This inventory describes the **original APK** (`kjv.bible.kingjamesbible` 4.10.0) observed from its manifest, layouts, strings and decompiled sources, then states what our app (**Verse Daily**, `com.versedaily.app`) implements or omits.

Evidence paths refer to `/tmp/apkwork/decoded/AndroidManifest.xml`, `/tmp/apkwork/decoded/res/layout|values|xml/`, `/tmp/apkwork/jadx_out/sources/com/seal/...`.

---

## 1. Original screens (from manifest activities + layouts)

| Screen / Activity | Purpose and observed behavior | In our app? |
|---|---|---|
| `SplashActivity` | Launch/init, ads warm-up, route to MainActivity | Not needed (no ads/init) |
| `MainActivity` + bottom nav | Hosts Home / Bible / Plan-or-Drama / Me tabs | Yes: Home / Bible / Search / Saved / Settings |
| `MainDailyFragment` + `MainDailyCardFragment` | Home: Verse of the Day card (image bg, verse text, share/like), Daily Bread, quotes, entry cards | Home tab with Verse of the Day card, copy/share/save/Read |
| `BibleReadFragment` (`ReadFragment`) | Reader: chapter text, verse selection, highlight, bookmark, note, audio, night mode, font size | Yes: Reader tab (book/chapter picker, translation switch, verse tap actions, font size, dark mode) |
| `ReadSearchActivity` | Search inside the Bible | Yes: Search tab (full-text in active translation, 200-hit cap, highlighted terms) |
| `SearchBibleActivity` + `SearchHistoryActivity` | Advanced search, recent searches | Search tab (no history list) |
| `FavoriteActivity` | Favorites with tabs (verses/quotes/plans) | Saved tab (verses only) |
| `NoteActivity`, `MarkerListActivity` | Notes and highlights list | Omitted (out of scope: notes/highlight colors) |
| `DailyVerseAlarmActivity` | Multiple daily reminder times, sounds | Yes, single daily reminder time (switch + time picker) |
| `VerseShareActivity`, `PrayerShareActivity`, `ShowLargeImageActivity` | Share verse/prayer as image card | Native Android share sheet with formatted text; no image card |
| `DetailActivity`, `VodListActivity`, `DodListActivity` | Verse-of-the-day list and Daily Bread list | Omitted |
| `QuotesActivity`, `QuotesRecordActivity`, `MoodFlowActivity`, `MoodHistoryActivity` | Quote library, mood journal | Omitted |
| `SettingActivity` (+ `activity_setting_new.xml`) | Alarms/sound, help, widget, share app, privacy prefs, policy/terms, licenses, about, account, subscription | Settings tab: translation/language, theme, font size, reminder, about, licenses, offline note, import instructions |
| `PlanNewActivity`, `TopicPlanListActivity`, `BookPlanDetailActivity`, `PlanProgressActivity`, `PlanResultActivity`, `JoinPlanActivity`, `BookProgressActivity`, `ReadBookResultActivity` | Reading plans, progress, check-in | Omitted |
| `PrayerActivity`, `PrayerShareActivity`, `TimeShareActivity`, `PrayerRecordingsActivity` | Prayer text + audio recording | Omitted |
| `PodcastListActivity`, `PodcastDetailActivity`, `PodcastDownloadActivity`, `HasDownloadPodcastActivity` | Podcast streaming/download | Omitted |
| `QuizPuzzleChallengeActivity`, `QuizFreeLevelActivity`, `QuizPuzzleRecordActivity` | Quiz and jigsaw puzzle | Omitted |
| `FaithAchievementActivity` | Streak / "Amen" achievements | Omitted |
| `LoginActivity`, `DeleteAccountActivity`, `PurchaseActivity` | Account, subscription | Omitted |
| `PrivacyActivity`, `BaseWebViewActivity` | Legal pages, web content | Omitted (no network) |
| `OverDrawActivity`, `OverDrawGuideActivity`, `ConnectionWithGodActivity`, `PushGuideActivity`, `PushPermissionActivity` | Ad override, onboarding/push permission guides | Omitted |
| Widget providers (`DailyVerseAppWidgetReceiver`, `NewDailyVerseAppWidgetProvider`, `StreakAppWidgetProvider`) | Home-screen widgets | Omitted |
| Ad SDK activities (many) | Ad display | Omitted (no ads) |

## 2. Original user flows (observed)

1. **Launch → Home:** Splash → MainActivity → daily verse card. Pull/tap card → detail or Reader at that verse. Share/like actions.
2. **Daily verse reminder:** Settings → Daily Verse Alarm → pick times/sounds → alarms scheduled daily; notification opens `DailyVerseAlarmActivity`/home.
3. **Read Bible:** Bible tab → current chapter (last position) → book/chapter picker → reader; tap verse → highlight/bookmark/note/share; A-/A+, night mode; audio player.
4. **Search:** Search tab → query → results list → tap opens reader at verse; search history.
5. **Favorites:** Save verse/quote/plan → `FavoriteActivity` tabs → open or delete; synced to account.
6. **Settings/account:** Login (Google/Facebook), sync, subscription/remove ads, notification preferences, legal pages.
7. **Engagement modules:** Plans (join/check-in/progress), Prayer (text + recording), Podcast, Quiz/Jigsaw, Drama/coins, Quests/streaks.
8. **Offline:** Bundled translations readable with no network; ads and media fail gracefully; sync resumes later.

## 3. Features: observed behavior → our implementation

| Feature | Original behavior | Verse Daily (ours) |
|---|---|---|
| Daily verse | Curated JSON by date (`MMDD`), localized variants, image, inspiration/prayer | 194 curated refs mapped to day-of-year 1..366 in SQLite `daily_verses`; shown in active translation with KJV fallback if missing |
| Daily verse navigation | Open reader/detail | "Read" button opens reader at verse and highlights it |
| Reminder | Multiple alarms, custom sounds, push | One daily local alarm (AlarmManager), notification channel `daily_verse`, reschedules next day, restored on boot/time change |
| Reader | Per-book text files + Alkitab engine; audio, highlights, notes | Chapter view from SQLite; verse tap → sheet with Save/Copy/Share; previous/next chapter; reader remembers last book/chapter |
| Book/chapter picker | Grid picker | Bottom sheet with OT/NT filter, book list, 5-column chapter grid |
| Translation | Locale-based configs, 6 bundled | Explicit picker grouped by language: 15 translations in 13 languages (English + 12 Indian regional languages); per-verse KJV fallback banner + "KJV fallback" label; skipped/missing saved translation → language default → KJV |
| Search | Full-text with `.bt` index + history + testament filter | SQLite `LIKE` search in active translation, terms highlighted, up to 200 hits, tap → reader |
| Favorites | Verses/quotes/plans, synced | Room `user.db` favorites (verse text snapshot, translation tag, unique ref); Home heart + reader sheet + Saved tab (open in reader, delete) |
| Copy/Share | In-app share card image + text | Clipboard copy (snackbar "Verse copied") + Android `ACTION_SEND` share sheet with `"text" — ref (CODE) / Shared from Verse Daily` |
| Reading settings | Night mode, font family/size, themes | System/Light/Dark theme, font size 14–28 sp with preview |
| Multilingual | Locale config per translation | `translations` table with `language_code`, native/English name; `book_names` per translation; fallback chain |
| Offline | Verse text offline; rest online | 100% offline: bundled ~148 MB SQLite copied to app storage; no INTERNET permission |
| Ads/accounts/plans/podcasts/quiz/prayer/etc. | Present | Omitted by design |

## 4. Original data models (observed)

- **Verse engine (Alkitab-style):** text files per book, ARI = `book*1_000_000 + chapter*1_000 + verse`; `MVersionInternal` (bundled) and `MVersion` (downloaded) hold version metadata; `Marker` SQLite table for bookmarks/highlights/notes (`ari`, `kind`, `userId`).
- **Room user DB:** `Favourite(type, subType, title, locateId, deleted, sync flags)`, `BookMark`, `QuoteLikeData`, `QuoteRecordData`, `WeekData`, `AmenInfo` — everything sync-flagged for the account API.
- **Remote sync API** (`ai/a.java`): plan, bread, favorite, textmark, checkin, duration, openDate, bibleProgress, conf, oauth login, delete account.
- **Daily verse assets:** date-keyed JSON records with media URLs.

## 5. Limitations of the original (and opportunities)

1. Ad-heavy UI and third-party SDKs; large APK (~95 MB) and many permissions.
2. No in-app translation picker observed — translation tied to locale (assumption).
3. Requires network/account for sync, daily bread media, podcasts, plans.
4. Verse text stored as line files with binary indexes; adding a translation requires rebuilding index files (vendor tooling not public).
5. No stated per-verse fallback indication when compared against another translation.
6. Many content modules (VOD/DOD/quotes/quiz) are proprietary and server-driven.

**Our improvements:** single-file content DB built by an open script; explicit language/translation picker; deterministic fallback chain; per-verse fallback transparency; zero network permissions; modern Compose/Material 3 UI (indigo/amber/teal palette, gradient daily-verse hero card, floating pill bottom navigation with animated selection, bottom-sheet language/translation/book pickers with OT/NT tabs and chapter grid, verse action sheet with Save/Copy/Share tiles, swipe-to-delete saved cards, custom reminder dialog, dark theme with system bar styling); import tool for new translations; no ads/tracking/accounts.

## 6. Reusable ideas vs proprietary material

**Reusable design ideas (reimplemented originally):**
- Home with daily verse card + save/copy/share/Read actions
- Bottom-tab navigation with a dedicated Reader, Search, Saved and Settings
- Book/chapter bottom sheet picker with testament filter and chapter grid
- Local daily reminder with selectable time
- Bundled offline translations with per-language localized book names (only English + Indian regional languages kept in our app)
- Reading theme and font-size controls

**Proprietary — not copied or reused:**
- Brand name "KJV Bible", package id, icons, splash art, LaTeX? no — all drawable art, fonts, Lottie files, audio, notification sounds, quiz/jigsaw content, devotional/quote prose, API endpoints, account, ad SDK setup, backend.
- Translation *files* shipped in the original APK; our texts were downloaded afresh from public-domain/openly licensed sources (`getBible` for English KJV/ASV/WEB; `eBible.org` for the Indian translations) — see `docs/03_architecture_data_model.md`.
