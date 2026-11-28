# Material Files

Android file manager written in Kotlin with Jetpack Compose and Material 3.

## Current implementation

- System-following light/dark theme and Android 12+ dynamic colors.
- Shared-storage access using Android's all-files access special permission (Android 11+).
- Folder navigation, sorting folders first, and current-folder search.
- Multi-selection, select all, copy, cut, paste, rename, delete, and create folders.
- ZIP creation and extraction through Zip4j, including optional AES-256 ZIP encryption.
- File-type icons for images, video, audio, APK, PDF, archives, folders, and generic files.
- APK handoff to Android's package installer. Android may require the user to allow installs from this app and always controls final installation.
- GitHub Actions builds a debug APK and runs unit tests.

## Build

Open in Android Studio with JDK 17 and Android SDK 35:

```bash
./gradlew assembleDebug
./gradlew testDebugUnitTest
```

## Storage and Android restrictions

On Android 11+, the user must explicitly enable "Allow access to manage all files" in system settings. This permission cannot be silently granted. Android still restricts some app-private directories, including parts of Android/data and Android/obb. No root access is used.

## Known limitations

This project is still under active development and is **not yet feature-complete with ZArchiver**. Archive support currently covers ZIP only; RAR, 7z, TAR and other formats are not yet integrated. Archive browsing, per-entry extraction, background progress/cancellation, media thumbnails, XAPK/APKS installation, and comprehensive archive editing are not yet complete. APK installation is delegated to Android's system installer.

## License

This repository's app code is original and is not affiliated with ZArchiver or the upstream Material Files project.
