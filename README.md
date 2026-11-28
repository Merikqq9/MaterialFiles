# Material Files

A modern Android file manager built with Kotlin, Jetpack Compose, and Material 3.

## Current implementation

- Automatic light/dark appearance following the Android system setting.
- Material You dynamic colors on Android 12+ with fallback palettes on older versions.
- Choose a folder through Android's Storage Access Framework (SAF).
- Browse folders and files in a directory, with folders sorted first.
- Open files using compatible apps installed on the device.
- Create directories inside the selected folder.
- Initial Android CI workflow for debug APK assembly and unit tests.

## Planned work

- Back navigation, breadcrumbs, persistent last-opened location, and refresh handling.
- Multi-select, search, sorting options, rename, copy, move, and delete.
- Archive browsing, extraction, and creation (ZIP first; additional formats after library evaluation).
- Password-protected archives where supported by the selected library.
- Progress reporting, cancellation, conflict handling, and automated tests.

## Build

Open the project in Android Studio (Gradle 8.9+, JDK 17, Android SDK 35) and run the `app` configuration, or run:

```bash
gradle assembleDebug
gradle testDebugUnitTest
```

The GitHub Actions workflow runs the same build and test tasks and uploads the debug APK as an artifact.

## Storage and privacy

The app requests access only to folders explicitly selected by the user through Android's system picker. It does not request broad storage access or root privileges.

## License and attribution

This repository's initial implementation is original code and is not affiliated with ZArchiver or the upstream Material Files project by Hai Zhang. The upstream project is GPL-3.0-or-later; if code from it is incorporated later, its license and attribution requirements must be preserved. Archive-format support will depend on the chosen libraries and their licenses.

## Status

Early development build. The current folder browser is a foundation, not a feature-complete ZArchiver replacement. Build and device compatibility must be confirmed by CI and real-device testing before release.
