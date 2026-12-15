# Deliverable 1 — APK analysis report

Source APK inspected (actual file, not a description):

`/Users/mrityunjaykumar/Documents/BIBLE/kjv.bible.kingjamesbible_4.10.0-492_minAPI24(arm64-v8a,armeabi-v7a,x86,x86_64)(nodpi)_apkmirror.com.apk`
(~94.7 MB)

Inspection artifacts were extracted to `/tmp/apkwork` (temporary, not part of the project):

| Path | Content |
|---|---|
| `/tmp/apkwork/raw/` | `unzip` of the APK (raw manifest, `assets/`, `res/`, `lib/`, `kotlin-tooling-metadata.json`) |
| `/tmp/apkwork/decoded/` | `apktool d -s` output (`AndroidManifest.xml`, decoded `res/xml`, layouts, strings, colors) |
| `/tmp/apkwork/jadx_out/` | `jadx` decompiled Java/Kotlin sources |

Tools used: `apktool 2.11.1`, `jadx 1.5.1`, `aapt2` (build-tools 35.0.0), `unzip`.
Paths below are relative to those folders unless noted.

---

## 1. Identity and SDK versions

| Item | Value | Evidence |
|---|---|---|
| Package name | `kjv.bible.kingjamesbible` | `decoded/AndroidManifest.xml` (`package=...`), `aapt2 dump badging` |
| Application label | KJV Bible (launcher label resolved from `@string/app_name`) | `decoded/res/values/strings.xml` |
| versionName | `4.10.0` | manifest `android:versionName` |
| versionCode | `492` | manifest `android:versionCode` |
| minSdk | `24` (Android 7.0) | manifest `uses-sdk` |
| targetSdk / compileSdk | `36` / `36` | manifest; `aapt2 dump badging` |
| Native ABIs | `arm64-v8a`, `armeabi-v7a`, `x86`, `x86_64` | file name and `raw/lib/` |
| Signing | release signature, not debug | `raw/META-INF/*.RSA` |

## 2. Framework, language, architecture, dependencies

- **Language:** Kotlin (primary app code) + Java. Evidence: `raw/kotlin-tooling-metadata.json` (`kotlin.version 2.1.0`), decompiled `com/seal/**` Kotlin sources in `jadx_out/sources`.
- **Build:** Gradle 8.13, Android Gradle Plugin 8.13.2, Kotlin 2.1.0 (`raw/META-INF/.../app-metadata.properties`, `raw/kotlin-tooling-metadata.json`).
- **UI:** Classic Android Views + XML layouts, ViewPager/Fragments, Material-style custom views, Lottie animations (`assets/` JSON + `bible_candle.json` in `res/raw`), ConstraintLayout, RecyclerView. No Jetpack Compose.
- **Architecture:** Multi-module style packaged into one APK. Core logic under `com.seal.*` (presentation, fragments, repository, network, storage) with the Bible text engine derived from the open-source **Alkitab / Yuku** codebase (`com.seal.yuku.alkitab.**`, `com.seal.bibleread.model.*`). ViewModel/LiveData-style MVVM in parts; large singleton/manager objects elsewhere (e.g. `yh.b` API manager, `qf.q` daily-verse manager).
- **Heavy third-party SDK stack:**
  - Ads: Google Mobile Ads / AdMob, AppLovin MAX, Meta Audience Network, Unity Ads, Vungle, Mintegral, InMobi, ByteDance/Pangle, Moloco, PubMatic, Chartboost, Bigo, Fyber, BidMachine, MobileFuse, Amazon APS, Meevii Ads SDK (`com.meevii.adsdk`).
  - Analytics/attribution: Firebase Analytics/Crashlytics, Google Analytics, AppsFlyer, Adjust, `com.learnings.*` analytics.
  - Support/engagement: Helpshift, own push (`com.meevii.push`, GCM sender `411193075419`).
  - Network/JSON/image: Retrofit + OkHttp + Gson, RxJava/RxAndroid (`pk/*` RxDownload), Glide/Fresco-class image loaders, Lottie.
- **Evidence:** `jadx_out/sources/com/seal/**`, `jadx_out/sources/com/meevii/**`, `jadx_out/sources/yh/b.java`, `decoded/AndroidManifest.xml`, `raw/libs/` native SDK `.so` files.

## 3. Manifest: permissions, components, navigation entry points

### 3.1 Permissions (42 declared)
Key entries (`decoded/AndroidManifest.xml`):
- Network/data: `INTERNET`, `ACCESS_NETWORK_STATE`
- Notifications/alarms: `POST_NOTIFICATIONS`, `SCHEDULE_EXACT_ALARM`, `RECEIVE_BOOT_COMPLETED`, badge permissions (Huawei/Samsung/OPPO/Xiaomi/Amazon)
- Storage/media: `READ_EXTERNAL_STORAGE`, `WRITE_EXTERNAL_STORAGE`, `READ_MEDIA_AUDIO`
- Mic: `RECORD_AUDIO` (prayer recording)
- Overlay: `SYSTEM_ALERT_WINDOW`
- Billing: `com.android.vending.BILLING` (subscription / remove ads)
- Advertising ID: `com.google.android.gms.permission.AD_ID` (+ many SDK provider permissions)
- Network security: `usesCleartextTraffic="false"` with exceptions in `decoded/res/xml/network_security_config.xml`.

### 3.2 Components (manifest)
- **Application class:** `com.seal.base.App`
- **Theme:** `@style/KJV.White`
- **Launcher:** `SplashActivity` then `MainActivity` (singleTask-style flow). `MainActivity` hosts a bottom tab bar: **Home / Bible / (Plan or Drama) / Me**. Evidence: `jadx_out/sources/com/seal/activity/SplashActivity.java`, `MainActivity`, `ff/j.java`.
- **Counts:** 187 activities, 23 services, 27 receivers, 23 providers.
- **Important activities:** `MainActivity`, `BibleReadFragment`/`ReadFragment`, `ReadSearchActivity`, `SearchBibleActivity`, `SearchHistoryActivity`, `FavoriteActivity`, `NoteActivity`, `MarkerListActivity`, `DailyVerseAlarmActivity`, `DetailActivity`, `VodListActivity`, `DodListActivity`, `QuotesActivity`, `QuotesRecordActivity`, `MoodFlowActivity`, `PlanNewActivity`, `TopicPlanListActivity`, `BookPlanDetailActivity`, `PlanProgressActivity`, `PrayerActivity`, `PrayerShareActivity`, `PrayerRecordingsActivity`, `PodcastListActivity`, `PodcastDetailActivity`, `QuizPuzzleChallengeActivity`, `QuizFreeLevelActivity`, `FaithAchievementActivity`, `SettingActivity`, `PurchaseActivity`, `LoginActivity`, `DeleteAccountActivity`, `PrivacyActivity`, `VerseShareActivity`, `OverDrawActivity`, `OverDrawGuideActivity`.
- **Services:** `VodNotificationService`, `PlanNotificationService`-style push receivers, `PlayerNotificationService` (media playback, foreground type mediaPlayback), `PodcastPlayerService`, `DownloadService`, widget update service.
- **Receivers:** `DailyVerseAppWidgetReceiver`, `NewDailyVerseAppWidgetProvider`, `StreakAppWidgetProvider`, `VodNotificationReceiver`, `PlanNotificationReceiver`, `QuizNotificationReceiver`, boot/time receivers, and many SDK receivers.
- **Providers:** `FileProvider`, Firebase provider, Facebook provider, ad SDK providers.
- **Deep links:** scheme `kjv.bible.kingjamesbible://`; autoVerify app link `https://www.oziontech.com`; third-party intent filter `yuku.alkitab.action.VIEW` (Alkitab compatibility).

### 3.3 Navigation map (observed)
- Splash → MainActivity with bottom navigation (Home / Bible / middle tab that switches between Plan or Drama depending on config / Me).
- Home tab → `MainDailyFragment` with cards: Verse of the Day (`MainDailyCardFragment`), Daily Bread (DOD/VOD), quotes, plans, podcast/quiz entries.
- Bible tab → `BibleReadFragment` (chapter reader, book/chapter picker, translation switch by locale, audio, night mode, highlight, bookmark, notes, font settings) + `ReadSearchActivity` / `SearchBibleActivity`.
- Me tab → `SettingActivity`, `FavoriteActivity`, `NoteActivity`, `PrayerActivity`, `PurchaseActivity`, `LoginActivity`, `FaithAchievementActivity`, etc.

## 4. Screens, layouts, assets, fonts, colors, interactions

- **Layouts:** XML layouts under `decoded/res/layout/` (e.g. `activity_main.xml`, `activity_setting_new.xml`, reader layouts, widget layouts). Layout resource names are readable even where code is obfuscated; obfuscated classes (`ff.j`, `xg.*`, `yg.*`, `wt.q`) wrap many fragments.
- **Colors:** `decoded/res/values/colors.xml` defines the app palette (`meevii_color_*`: e.g. blue 400 `#ff3498fa`, blue 500 `#ff017ef9`, white/black/gray opacity tokens). Light theme `KJV.White`.
- **Fonts:** `raw/assets/fonts/` contains ACaslonPro, CarterOne, EBGaramond, GenBkBasI, GentiumBasic, NunitoSans, OpenSans, Roboto-Medium, SourceSansPro-Italic, SanFranciscoDisplay (TTF/OTF). Used through custom `TextView` subclasses.
- **Interactions:** swipe/tap reader selection → highlight colors, bookmark, note, share; long-press verse actions; audio play with speed/timer/voice; search with history and testament filter; daily-verse push opens `DailyVerseAlarmActivity`; home-screen widgets; prayer recording; quiz drag puzzle.
- **Lottie/raw:** `res/raw/bible_candle.json` and `*_phase_*.json` for animated "Amen" flow; notification sounds `res/raw/local_noti_*_sound.mp3`.

## 5. Local databases, verse storage, content sources

### 5.1 Bundled verse assets (raw, human-readable text)
- `raw/assets/internal/kjv_k01.txt` … `kjv_k66.txt` — **KJV**, 31,102 lines.
- `raw/assets/es/rv1909_k*.txt` — Reina Valera 1909 (Spanish).
- `raw/assets/fr/fr_k*.txt` — French (Louis Segond 1910 per `decoded/res/xml/fr.xml`).
- `raw/assets/in/in_k*.txt` — Alkitab Terjemahan Lama (Indonesian).
- `raw/assets/jfa/jfa_k*.txt` — Portuguese João Ferreira de Almeida.
- `raw/assets/ko/kor_k*.txt` — Korean.
- Translation configs: `decoded/res/xml/{app,es,fr,in,jfa,ko}.xml` with `<config><internal locale=... longName=... prefix=... preset_name=... shortName=.../></config>`.
- **Text format:** one verse per line; `@@`/`@^` chapter/paragraph markers; `@9 ... @7` italic supplied-word markers. Binary indexes next to the texts: `*_index_bt.bt`, `*_revindex_bt.bt` (search index), `res/raw/daily_verses_bt.bt` (1,825 bytes, daily verse reference list). Exact binary layout of `.bt` files is an **assumption/not fully reverse-engineered** (only file names and sizes verified).

### 5.2 Other bundled content
- `raw/assets/home/vod_*.json` (verse-of-the-day content per date in multiple locales), `raw/assets/home/qutoes.json`, `dod_2018/2019/2020.json` (daily bread), `podcast/morning.json`, `evening.json`, `data/*quiz*.json`, `jigsaw_verse_*.json`, `topic_des.json`, `read/bookAudioInfo.json`, `kjv_audio/en-KJV-0-1.mp3` (and es/pt), `web/templet.json`, `config/{abtest_config,ad_config,ad_config_msp}.json`.
- **Daily verse data shape** (assumption from code reading): arrays of objects keyed by `"date":"MMDD"` containing verse text, reference, inspiration/prayer text, image URL and locale variants.

### 5.3 Local databases
- **Alkitab-derived marker store** (`com.seal.yuku.alkitab.base.storage.a`): SQLite table `Marker` for bookmarks/highlights/notes (`ari`, `kind`, `userId`). Reference encoding ARI = `book*1_000_000 + chapter*1_000 + verse` (`com/seal/bibleread/model/a`).
- **Room "user" database** (`com/seal/bean/db/model`): entities `BookMark`, `Favourite` (type/subType/title/locateId/deleted/sync flags), `QuoteLikeData`, `QuoteRecordData`, `WeekData`, `AmenInfo` and DAOs (`BookMarkDao`, `FavouriteDao`, `QuoteLikeDataDao`, `QuoteRecordDataDao`, `WeekDataDao`, `AmenInfoDao`).
- Verse text itself is **not** stored in SQLite; it is parsed from `assets/` text files with `.bt` indexes (Alkitab engine, `com.seal.bibleread.model.*`: `MVersionInternal`, `MVersion`, `Book`, `InternalBook`, `SearchEngine`, `Highlights`).

### 5.4 Network endpoints (evidence in `jadx_out/sources`)
- Retrofit client `yh/h.java` (`KJVApiClient`):
  - staging `https://kjv-api-stage.idailybread.com/`
  - production `https://api.kjv.app/`
  - timeouts 15 s, `HttpLoggingInterceptor` at BODY level.
- API interface `ai/a.java`:
  `/kjv/v2/sync/plan` (GET/POST), `/kjv/v2/bread` (GET by date/type), `/kjv/v2/bread/share`, `/kjv/v2/bread/like`, `/kjv/v2/sync/textmark`, `/kjv/v2/sync/favorite`, `/kjv/v2/sync/checkin`, `/kjv/v2/sync/duration`, `/kjv/v2/sync/openDate`, `/kjv/v2/sync/bibleProgress`, `/kjv/v2/sync/conf`, `/kjv/v2/oauth/login` (POST), `DELETE /kjv/v2/user/me`. (Endpoint purposes inferred from names — **assumption** where request/response bodies were not fully traced.)
- Media/CDN: `https://kjv-cdn.idailybread.com/bibleverse_new/verse_header/{image,video,audio}/...`, `https://img.idailybread.com/bibleverse/today_verse_image/jigsaw_week_%d_%s.jpg`, `https://kjv.idailybread.com/`.
- Web/legal: `https://oziontech.com/{pp,tos,open-source-license}.html`; support mailto `cs@idailybread.org`.
- Firebase project `kjvbible-new` (realtime DB URL, storage bucket `kjvbible-new.appspot.com`), Google Analytics `UA-71204581-4`, GCM sender `411193075419`, AdMob app id `ca-app-pub-5237497083044024~6328634811`, Facebook app id `1793389714296850`.
- Drama module uses its own client to `api.kjv.app` (`com/seal/drama/network/DramaNetworkClient.java`).

## 6. Daily verse selection, notifications, favorites, sharing, search, settings, offline behavior

- **Daily verse selection:** `qf/q.java` (`VodEnManager`) reads `assets/home/vod_en_*.json`, selects record by `"date":"MMDD"`, with a parity/variant index matching `[0-5]_[0-9]{4}` and fallback. Locale variants: `qf/r.java` (es), `qf/x.java` (pt), `qf/s.java` (in/fr/ko). `qf/k.java` loads `dod_2018/2019/2020.json`; `ck/b.java` loads quotes. Home shows it through `com.seal.newhome.fragment.MainDailyFragment` / `MainDailyCardFragment`. Widget reads `res/raw/daily_verses_bt.bt` (`com.seal.deskwidget.a`).
- **Notifications/alarms:** local alarms with `AlarmManager.setExactAndAllowWhileIdle` (or `setAndAllowWhileIdle`) in `com.seal.notification.ongoing.a`; daily repeating widget alarm `setRepeating(1, ..., 86400000)` in `DailyVerseAppWidgetReceiver`; VOD/plan/quiz push receivers; local notification sounds; `DailyVerseAlarmActivity` supports multiple daily times (morning/midday/afternoon/evening/bedtime per strings).
- **Favorites:** `FavoriteActivity` with tabs for verses, quotes, plans; stored in Room `Favourite` entity and synced via `/kjv/v2/sync/favorite`.
- **Sharing:** `VerseShareActivity` / `PrayerShareActivity` for image/text share; quote share endpoint `/kjv/v2/bread/share`.
- **Search:** `SearchBibleActivity` / `ReadSearchActivity` with recent searches (`SearchHistoryActivity`), testament filter, powered by the Alkitab search engine / `.bt` indexes; cloud sync of text marks and progress.
- **Settings:** `activity_setting_new.xml` / `SettingActivity`: reminder times and sound, help center, home-screen widget, share app, privacy preferences, privacy policy, terms, open-source licenses, about, delete account, sign out, login (Google/Facebook), subscription/remove ads.
- **Offline behavior:** Bible text and six translations are bundled and readable offline; daily verse JSON is bundled. Account sync, daily-bread media, podcasts and audio downloads require network. Ads require network.

## 7. Proprietary vs reusable elements

- **Proprietary / do not reuse:** brand "KJV Bible", package id, all UI artwork, fonts shipped in the APK (many commercial licenses), Lottie animations, VOD/DOD/quote prose, images, audio, quiz questions, jigsaw artwork, ad SDK configurations, API endpoints, account backend. The 6 bundled translations are mostly public-domain or open texts but the *bundled files and fonts* are the original vendor's assets.
- **Reusable *ideas* (clean-room reimplemented in our app):** daily-verse home card, bottom navigation, reader with verse numbers/selection actions, book/chapter picker, offline bundled content, local daily reminder, favorites, search, dark mode, reader font size, share/copy, multi-locale content model, optional translation switch.
- **Reusable open-source lineage:** Alkitab engine concept (ARI verse encoding, marker table, per-book text files) is GPL open source; we did not copy its code, only adopted the general idea of an integer verse reference and a separate user SQLite DB.

## 8. Assumptions and limits of this analysis

1. Obfuscated classes not fully reverse-engineered: `ff.j`, `xg.*`, `yg.*`, `wt.q`, and parts of the ad SDK wrappers. Their roles are inferred from layout names, strings and manifest references.
2. `.bt` binary index format (daily verses, search index) was not fully decoded; only sizes/names and usage sites were verified.
3. API request/response bodies in `ai/a.java` were traced only at interface level; endpoint semantics are inferred from method and path names.
4. Translation selection in the original appears **locale-based** (translation chosen from `res/xml/<locale>.xml` configs by device/app locale); no explicit in-app translation picker was found in the strings/layouts examined. Exact behavior is marked as an assumption.
5. Some screen flows (quiz, drama, plan, prayer, podcasts) were inventoried from manifest/layout/strings evidence; deep behavioral tracing was out of scope because these features are not being reproduced.

## 9. Differences from our app (summary)

| Aspect | Original | Verse Daily (ours) |
|---|---|---|
| Package | `kjv.bible.kingjamesbible` | `com.versedaily.app` |
| SDK | min 24, target 36 | min 24, target 35 |
| UI | Views + XML | Jetpack Compose + Material 3 |
| Content storage | 66 text files per translation + `.bt` | Single prebuilt read-only SQLite (`bible.db`) |
| Translations | 6, locale-selected | 15 in 13 languages (English + 12 Indian regional languages), explicit picker + fallback |
| Network | REST sync + ads + media CDN | None; no INTERNET permission |
| Ads/accounts | Ad networks, login, subscription | None |
