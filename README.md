# Zohary Share — Share Anything. Anywhere.

Android file-sharing app: share any file, photos, contacts (vCard), apps (Play link or APK file) and text through the system share sheet. Kotlin, Jetpack Compose, Material 3, minSdk 23, targetSdk 36, compileSdk 36.

## What it does not do
- No storage, contacts, photos or media permissions. It uses the system pickers (SAF, Android Photo Picker, Contact Picker).
- No APK extraction of installed apps. The "APK" button copies the APK of an app already on the device, when Android allows reading it.
- No install of received packages (no REQUEST_INSTALL_PACKAGES), so no Permissions Declaration Form is needed for Play.

## Stages
- **Stage 1 (1.1.0)** visual shell: dark navy/neon home, real device card (Build/Telephony/Battery/Connectivity), big send button, send screen with file categories, my files, one-time welcome, receive-from-share-sheet.
- **Stage 2 (1.2.0)** offline transfer: Wi-Fi Direct discovery and connect (`core/WifiDirect.kt`), TCP link with offer/accept (`core/Link.kt`), progress, speed, ETA, pause/resume/cancel (`core/TransferSession.kt`).
- **Stage 3 (1.3.0)** local chat on the same link: delivery ACK, persisted history per device, reconnect.

## Permissions and why
`ACCESS_WIFI_STATE` and `CHANGE_WIFI_STATE` for Wi-Fi Direct; `ACCESS_FINE_LOCATION` (maxSdk 32) and `NEARBY_WIFI_DEVICES` (`neverForLocation`, API 33+) because Android requires one of them to discover nearby devices. The app explains this before asking. No storage, contacts, photos or media permission is requested at any point.

## Encrypted sharing
"Encrypt files before sharing" seals each selected file into a `.nshare` container before it leaves the app: AES-256-GCM with a key derived by PBKDF2-HMAC-SHA256 (150,000 iterations, per-file salt and IV). The key is shown once and must be sent through a different channel, so the receiving app or server never sees both halves. `core/CryptoBox.kt` holds the format; the "Decrypt a file" screen reverses it.

This is what makes the payload end-to-end encrypted. Everything else is transport: the system share sheet hands the file to whichever app you pick, and that app's own encryption (for example TLS) protects it from there. Nile Share has no server and uploads nothing.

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
