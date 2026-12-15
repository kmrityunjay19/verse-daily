# Google Play Store listing — Verse Daily

Copy these into the matching fields in Google Play Console. All text is within Play's character limits.

## Main store listing

**App name (max 30 characters):**

```
Verse Daily: Offline Bible
```
26 characters.

**Short description (max 80 characters):**

```
Offline Bible with daily verses, 15 translations and 13 languages.
```
66 characters.

**Full description (max 4000 characters):**

```
Verse Daily is a simple, beautiful and fully offline Bible app. Start each day with a verse of the day, read the Bible in English or your language, search for verses, save favourites, and set a daily reminder. No ads, no account, no tracking and no Internet needed.

READ THE BIBLE OFFLINE
• Complete Bible with 66 books (Old and New Testament) and an easy book and chapter picker
• 15 Bible translations in 13 languages
• English: King James Version (KJV), American Standard Version (ASV), World English Bible (WEB)
• Indian regional languages (Indian Revised Version 2019): Hindi, Tamil, Telugu, Kannada, Malayalam, Marathi, Gujarati, Punjabi, Odia, Bengali, Assamese
• Urdu: Open Contemporary Version (OUCV)
• Clean reading layout with adjustable text size and light, dark or system theme
• If a verse is not available in an Indian translation, the English KJV verse is shown with a clear fallback label

VERSE OF THE DAY
• A new daily verse each day
• Save it, copy it, share it, or open it in the Bible reader

SEARCH AND SAVED VERSES
• Search verses across the active translation
• Save your favourite verses and open them in the reader anytime
• Swipe to delete saved verses

DAILY REMINDER
• Turn on a daily reminder at the time you choose
• The reminder works offline with a local notification
• Your reminder is restored after your phone restarts

PRIVATE BY DESIGN
• Works 100% offline — the app has no Internet permission
• No ads, no account, no sign-in, no analytics, no tracking, no crash reporting
• Your saved verses and settings stay only on your device
• No personal data is collected or shared

TRANSLATION LICENSES
• KJV, ASV and WEB are public domain
• Indian Revised Version translations and Urdu Open Contemporary Version are CC BY-SA 4.0 from eBible.org
• Attribution and licenses are listed inside the app under Settings → Translations and licenses

Verse Daily is made by Mrityunjay Kumar. For questions, issues or suggestions, email kmrityunjay56@gmail.com.

Privacy policy: https://kmrityunjay19.github.io/verse-daily/privacy/
```

## Store listing assets

All files are in `store/assets/` and meet Google Play's format rules.

| Asset | File | Size | Format | Notes |
|---|---|---|---|---|
| App icon | `store/assets/app-icon-512.png` | 512 × 512 | PNG, 32-bit (RGBA), 128 KB | Upload under "App icon" |
| Feature graphic | `store/assets/feature-graphic.png` | 1024 × 500 | PNG, 24-bit RGB (no alpha), 187 KB | Upload under "Feature graphic" |
| Phone screenshot 1 | `store/assets/screenshots/01_verse_of_the_day.png` | 1080 × 1920 | PNG, 24-bit RGB (no alpha) | "Verse of the Day" — Home screen |
| Phone screenshot 2 | `store/assets/screenshots/02_translations_languages.png` | 1080 × 1920 | PNG, 24-bit RGB (no alpha) | "15 translations. 13 languages." — Hindi Home screen |
| Phone screenshot 3 | `store/assets/screenshots/03_offline_bible_reader.png` | 1080 × 1920 | PNG, 24-bit RGB (no alpha) | "100% offline. No ads. No tracking." — KJV Reader |

Recommended screenshot order in Play Console: 1, 2, 3.

Raw unedited app screenshots (1080 × 2400, for reference or extra uploads) are in `docs/screenshots/`:
`01_home_en.png`, `02_reader_kjv.png`, `14_reader_telugu_fallback.png`.

## Store settings

| Field | Value |
|---|---|
| App or game | App |
| Free or paid | Free |
| Category | Books & Reference |
| Tags (if asked) | Bible, Books, Reference, Daily devotional |
| Contact email | kmrityunjay56@gmail.com |
| Website (optional) | https://github.com/kmrityunjay19/verse-daily |
| Privacy policy URL | https://kmrityunjay19.github.io/verse-daily/privacy/ |
| Developer name | Mrityunjay Kumar |

## App content declarations

| Section | Suggested answer |
|---|---|
| Ads | No, this app does not contain ads |
| App access | All functionality is available without login or special access |
| In-app purchases | No |
| Content rating | Complete the questionnaire (no violence, no sexual content, no profanity, no drugs, no gambling, no user interaction or user-generated content, no ads). Expected rating: Everyone / 3+ |
| Target audience | 13+ (not designed specifically for children under 13) |
| Data safety | No data collected, no data shared. Data stays on the device only. Users can delete local data by clearing app data or uninstalling the app |
| Government app | No |
| Financial features | No |
| Health features | No |
| News app | No |
| Data deletion | No account exists. Local data is deleted when the user clears app data or uninstalls the app |
| Advertising ID | Not used |
| App category / content | No user-generated content, no social or communication features |

## Release notes (max 500 characters)

```
First release of Verse Daily 1.0.0: offline Bible reader, verse of the day, 15 translations in 13 languages, search, saved verses and daily reminder.
```

## Before you publish

- Play Console requires a **signed release Android App Bundle (`.aab`)** for new apps, not a debug APK. `dist/verse-daily-1.0.0-debug.apk` and the GitHub release asset are debug-signed test builds only.
- Create an upload keystore, configure release signing, and build `bundleRelease` with your release keystore before uploading.
- Make sure the privacy policy URL stays public: https://kmrityunjay19.github.io/verse-daily/privacy/
- The Data safety form must match the privacy policy: no data collected and no data shared.
