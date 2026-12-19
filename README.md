# Nile Share / نيل شير

Android file-sharing app: share any file, photos, contacts (vCard), apps (Play link or APK file) and text through the system share sheet. Kotlin, Jetpack Compose, Material 3, minSdk 23, targetSdk 36, compileSdk 36.

## What it does not do
- No storage, contacts, photos or media permissions. It uses the system pickers (SAF, Android Photo Picker, Contact Picker).
- No APK extraction of installed apps. The "APK" button copies the APK of an app already on the device, when Android allows reading it.
- No install of received packages (no REQUEST_INSTALL_PACKAGES), so no Permissions Declaration Form is needed for Play.

## Ads
`app/build.gradle.kts` reads `admobAppId` and `admobBannerId` Gradle properties and falls back to Google's official test IDs, so the app builds and runs without an AdMob account. Supply real IDs with `-PadmobAppId=... -PadmobBannerId=...` or the `ADMOB_APP_ID` / `ADMOB_BANNER_ID` repository secrets.

## Build
```
./gradlew assembleDebug
./gradlew bundleRelease assembleRelease
```
Release signing comes from `KEYSTORE_PATH`, `KEYSTORE_PASSWORD`, `KEY_ALIAS`, `KEY_PASSWORD`. Without them the release build is unsigned.

## CI
`.github/workflows/build.yml` builds the signed AAB and APK on every push and uploads them as the `nile-share-release` artifact. Secrets: `KEYSTORE_BASE64`, `KEYSTORE_PASSWORD`, `KEY_ALIAS`, `KEY_PASSWORD`, optional `ADMOB_APP_ID`, `ADMOB_BANNER_ID`.
