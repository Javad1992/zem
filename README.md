# Zemme — Native Android app

Zemme is an offline-first Persian (RTL) commitment tracker built with Kotlin and Jetpack Compose. The UI is based on the ten supplied screen references in `design-references/`.

## Implemented screens and features

- Home dashboard with the empty and populated states.
- Active commitments list, search and type filters.
- New commitment creation for: نماز قضا، روزه قضا، خمس، زکات، نذر، کفاره، حق الناس. Prayer commitments and activity entries preserve separate counts for صبح، ظهر، عصر، مغرب، عشا.
- Commitment detail and activity entry.
- Manual financial amount entry in **تومان**, payment records, and remaining-balance calculation.
- Commitment archive/history view; completed financial and quantity-based commitments leave the active lists and appear in history.
- Daily planning with a seven-day Jalali date selector, per-day schedules, completion toggles, and time validation.
- Interactive Jalali/Gregorian month calendar in the journey screen, with activity details grouped by prayer, fasting and other obligations.
- Persian/English digit display preference, persisted locally.
- Optional daily local reminder notifications using WorkManager (requires enabling both reminder and notification switches; Android 13+ asks for notification permission).
- Profile preferences saved locally, including a persistent light/dark appearance mode.
- JSON backup export and restore through Android's system file picker, with a restore confirmation; backups include reminder, notification, calendar, digit-format, and appearance preferences.
- Local Room database; no account, network permission, or backend.
- Material 3 styling with warm cream/deep-green light appearance and a dark appearance, rounded cards, and RTL layout.

## Reference screenshots

All ten original supplied PNG screens are retained in `design-references/` with portable English filenames.

## Architecture

- Kotlin 2.2.21 + Jetpack Compose BOM 2025.10.00 + Material 3
- Android Gradle Plugin 8.13.2 / Gradle 8.14.3
- JDK 17; compile/target SDK 36; minimum SDK 26 (Android 8.0)
- Navigation Compose
- MVVM with `ViewModel` and `StateFlow`
- Hilt dependency injection
- Room database for commitments, activity/payment records, and plans
- Coroutines

## Build APK with GitHub Actions (no PC required)

The repository includes `.github/workflows/build.yml`. GitHub Actions will:

1. Set up JDK 17 and Android SDK Platform 36 / Build Tools 36.0.0.
2. Install Gradle 8.14.3.
3. Run `testDebugUnitTest` and `assembleDebug`.
4. Upload `app-debug.apk` as the workflow artifact named `zemme-debug-apk`.
5. The CI debug APK uses a stable, test-only debug signing key so future CI builds can update it without changing signatures. This key is not suitable for Play Store or production releases.


### Publish from a phone

1. Create a repository on [GitHub](https://github.com/new).
2. Open the repository's **Actions** tab.
3. Open the newest **Build Zemme APK** run. When it finishes successfully, download the `zemme-debug-apk` artifact.
4. Extract the artifact ZIP; it contains `app-debug.apk`, which can be installed on an Android phone.

You can also run the workflow manually from **Actions → Build Zemme APK → Run workflow**.

## Current limitations

- The calendar preference switches the Journey calendar; the planner's stored date keys and date selector remain Jalali.
- The supplied screens are portrait references. Responsive scrolling is implemented, but final screenshot comparison on a physical device remains outstanding.
- The dark appearance is an explicit light/dark choice; it does not yet follow the Android system theme automatically.

## Currency and financial data

All money values are stored as integer Toman amounts. Each payment is stored as its own activity row. The displayed remaining balance is `max(total amount - sum(payments), 0)`. No religious rulings, automatic zakat/khums calculations, or currency conversion are performed.
