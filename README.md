# Material Files

Modern Android file manager written in Kotlin with Jetpack Compose and Material 3.

## Included in this build

- System-following light/dark theme and Material You dynamic colors on Android 12+.
- SAF folder access with persistent permission and remembered location.
- Folder navigation, file opening, sorting folders first, and current-folder search.
- Multi-selection (long press), select all, copy, cut, paste, rename, and delete.
- ZIP archive creation and extraction.
- Optional AES-256 encrypted ZIP creation and password-protected ZIP extraction through Zip4j.
- Android CI workflow builds a debug APK and runs unit tests.

## Build

Open in Android Studio with JDK 17 and Android SDK 35. The project includes the Gradle 8.9 wrapper:

```bash
./gradlew assembleDebug
./gradlew testDebugUnitTest
```

The debug APK is produced at `app/build/outputs/apk/debug/app-debug.apk` and uploaded by GitHub Actions when the workflow succeeds.

## Storage model

The app uses Android's Storage Access Framework. The user chooses a folder tree, and the app operates only within that granted tree. Root access and unrestricted access to Android-private directories are not included.

## Archive limitations

ZIP creation/extraction and optional AES-256 encryption are implemented. RAR and 7z are not implemented in this build. Archive operations stage data in the app cache, so very large archives require sufficient free cache space. The first release is not yet a full ZArchiver replacement.

## License

This repository's app code is original and is not affiliated with ZArchiver or the upstream Material Files project.
