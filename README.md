# Zemme — Native Android app

Zemme is an offline-first Persian (RTL) commitment tracker built with Kotlin and Jetpack Compose. The UI is based on the ten supplied screen references in `design-references/`.

## Implemented screens and features

- Home dashboard with the empty and populated states.
- Active commitments list, search and type filters.
- New commitment creation for: نماز قضا، روزه قضا، خمس، زکات، نذر، کفاره، حق الناس. Prayer commitments and activity entries preserve separate counts for صبح، ظهر، عصر، مغرب، عشا.
- Commitment detail and activity entry.
- Manual financial amount entry in **تومان**, payment records, and remaining-balance calculation.
- Commitment archive/history view; archived and completed rows now open their detail screens.
- Daily planning with today/tomorrow selection and completion toggles.
- Interactive Jalali month calendar in the journey screen, with activity details by selected day.
- Profile preferences saved locally.
- JSON backup export and restore through Android's system file picker, with a restore confirmation.
- Local Room database; no account, network permission, or backend.
- Material 3 styling with warm cream background, deep green accents, rounded cards, and RTL layout.

## Reference screenshots

All ten original supplied PNG screens are retained in `design-references/` with portable English filenames.

## Architecture

- Kotlin 2.5.0 + Jetpack Compose (2026.12 stable BOM) + Material 3
- Android Gradle Plugin 9.6.0 / Gradle 9.9.3
- Navigation Compose
- MVVM with `ViewModel` and `StateFlow`
- Hilt dependency injection
- Room database for commitments, activity/payment records, and plans
- Coroutines

## Build APK with GitHub Actions (no PC required)

The repository includes `.github/workflows/android.yml`. GitHub Actions will:

1. Set up JDK 17 and Android SDK Platform 37 / Build Tools 37.0.0.
2. Install Gradle 9.9.3.
3. Run `testDebugUnitTest` and `assembleDebug`.
4. Upload `app-debug.apk` as the workflow artifact named `zemme-debug-apk`.
5. Attach the APK to a GitHub Release when you push a version tag such as `v1.0.1`.

### Publish from a phone

1. Create a repository on [GitHub](https://github.com/new).
2. Upload the contents of this project folder to the repository (not the outer ZIP file). Keep the `.github/workflows/android.yml` path intact.
3. Open the repository's **Actions** tab and allow GitHub Actions if prompted.
4. Open the newest **Android APK** run. When it finishes successfully, scroll to **Artifacts** and download `zemme-debug-apk`.
5. Extract the artifact ZIP; it contains `app-debug.apk`, which can be installed on an Android phone. Android may ask you to allow installation from the browser or file manager.

You can also run the workflow manually from **Actions → Android APK → Run workflow**.

### Release APK

Create and push a tag named `v1.0.1` (or another `v*` tag) to trigger a build and attach the APK to a GitHub Release. The attached APK is a debug-signed APK suitable for testing, not a Play Store production release.

The project includes a lightweight `gradlew` launcher that downloads Gradle 9.9.3 when network access is available. This preparation environment has no network access to Gradle distribution hosts and no Android SDK, so an APK could not be generated or verified here. The GitHub Actions workflow is included but has not yet been run; the first successful Actions run is the build verification.

## Known first-pass limitations

- Persian numerals are formatted through the device's Persian locale; the app currently relies on the system Persian font fallback rather than bundling a proprietary font.
- The journey uses Android ICU's PersianCalendar for the Jalali month view. Planner date selection currently supports today and tomorrow rather than an arbitrary date picker.
- Profile preferences are persisted locally. Reminder and notification switches currently store preferences; scheduled notification delivery is not yet implemented.
- Backup export/restore covers commitments, activities/payments and plans. Settings are device preferences and are not included in the backup.
- The history screen separates completed and archived commitments, but there is no separate soft-delete state.
- The supplied screens are portrait references. Responsive scrolling is implemented, but screenshot-by-screenshot device validation remains necessary.

## Currency and financial data

All money values are stored as integer Toman amounts. Each payment is stored as its own activity row. The displayed remaining balance is `max(total amount - sum(payments), 0)`. No religious rulings, automatic zakat/khums calculations, or currency conversion are performed.
