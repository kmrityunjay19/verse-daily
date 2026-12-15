# Verse Daily — original Android Bible app (offline, multilingual)

An original Kotlin/Jetpack Compose Android app built after reverse-engineering the supplied Bible APK
(`kjv.bible.kingjamesbible` 4.10.0). It reproduces the observed **core** functionality — daily verse,
offline Bible reader, search, favorites, sharing, daily reminder — and bundles **15 translations in
13 languages: English plus 12 Indian regional languages** (Hindi, Tamil, Telugu, Kannada, Malayalam,
Marathi, Gujarati, Punjabi, Odia, Bengali, Assamese, Urdu) with explicit language/translation
selection and fallback.

Package: `com.versedaily.app` · version 1.0.0 (1) · minSdk 24 · targetSdk 35 · no INTERNET permission.

## UI (redesigned)

Modern Material 3 / Jetpack Compose interface with the same core features: indigo/violet palette with amber and teal accents, gradient daily-verse hero card with animated heart/copy/share and "Read" pill, floating pill bottom navigation (Home, Bible, Search, Saved, Settings), card-based Reader with verse-number badges and highlight, two-step bottom-sheet language/translation picker, bottom-sheet OT/NT book and chapter picker, verse action sheet (Save/Copy/Share), swipe-to-delete saved verse cards, custom reminder time dialog, Scrollable Settings with segmented System/Light/Dark theme selector and live font preview, and full light/dark themes. The app logo is a navy tile with a gold cross, open book and arc; it is used for the adaptive launcher icon and in the Home and About headers. See `docs/screenshots/` for the redesigned screens.

## Deliverables

| # | Deliverable | Location |
|---|---|---|
| 1 | APK analysis report | [docs/01_apk_analysis.md](docs/01_apk_analysis.md) |
| 2 | Screen and feature inventory | [docs/02_screen_feature_inventory.md](docs/02_screen_feature_inventory.md) |
| 3 | Architecture and data model | [docs/03_architecture_data_model.md](docs/03_architecture_data_model.md) |
| 4 | Implementation plan | [docs/04_implementation_plan.md](docs/04_implementation_plan.md) |
| 5 | Working Android project | this folder (`app/`, `tools/`, Gradle files) |
| 6 | Buildable APK | [Releases](https://github.com/kmrityunjay19/verse-daily/releases/latest) (`verse-daily-1.0.0-debug.apk`; also built at `dist/verse-daily-1.0.0-debug.apk`) |
| 7 | Test report (+ emulator screenshots in `docs/screenshots/`) | [docs/05_test_report.md](docs/05_test_report.md) |

## Build

```bash
export JAVA_HOME=/path/to/jdk-17
export ANDROID_HOME=/path/to/android-sdk      # local.properties currently: sdk.dir=/tmp/tools/sdk
./gradlew assembleDebug testDebugUnitTest
```

Requires JDK 17 and Android SDK platform 35. The first `./gradlew` run downloads Gradle 8.9.

## Download and install

The ready APK and the content database are attached to the [latest release](https://github.com/kmrityunjay19/verse-daily/releases/latest) (they are not stored in git because of GitHub's 100 MB file limit).

```bash
# Download the APK from the Releases page, then:
adb install -r verse-daily-1.0.0-debug.apk
adb shell am start -n com.versedaily.app/.MainActivity
```

To build from source, place the released `bible.db` at `app/src/main/assets/databases/bible.db` or run `python3 tools/build_content_db.py` first.

## Privacy policy

Public privacy policy page (for Google Play Console): https://kmrityunjay19.github.io/verse-daily/privacy/

Source: `docs/privacy/index.html`. The app is offline and collects no personal data.

## Google Play listing kit

Ready-to-paste store text, declarations and asset specs: [store/play-store-listing.md](store/play-store-listing.md)

Play-ready graphics in `store/assets/`: app icon (512×512), feature graphic (1024×500), and three phone screenshots (1080×1920).

## Content and import

- Bundled read-only SQLite: `app/src/main/assets/databases/bible.db` (~148 MB; 15 translations, 13 languages, 466,311 verses, 366 daily rows).
- Rebuild from public sources: `python3 tools/build_content_db.py` (catalogue in `tools/build_content_db.py`)
- Add a translation: `python3 tools/import_translation.py --help` (see `docs/03_architecture_data_model.md` §6), bump `BibleContentStore.CONTENT_VERSION` (now 2), rebuild.
- In-app license/attribution list: Settings → Translations and licenses.

Developer: **Mrityunjay Kumar** — [GitHub](https://github.com/kmrityunjay19). For any issue or suggestion, reach out by email at [kmrityunjay56@gmail.com](mailto:kmrityunjay56@gmail.com).

License: English KJV, ASV and WEB are public domain. The Indian translations (Indian Revised Version in 11 languages and the Urdu Open Contemporary Version) are CC BY-SA 4.0 from eBible.org; attribution is shown in-app. No other language groups are bundled. No code, artwork, fonts, content or endpoints from the original APK are reused.
