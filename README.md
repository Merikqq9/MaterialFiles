# Material Files

A modern Android file manager focused on a polished Material 3 interface and dependable file/archive operations.

## Product goals

- Follow the device's system light/dark theme automatically.
- Use Android dynamic colors (Material You) where available, with accessible fallback palettes.
- Provide file browsing, multi-selection, search, sorting, copy/move/rename/delete, and storage-provider access.
- Support archive browsing, extraction, and creation for formats supported by the selected archive libraries.
- Handle archive passwords/encryption only where the format and library support them.
- Keep long-running operations cancellable, observable, and safe against path traversal and partial writes.

## Engineering principles

- Kotlin, AndroidX, and Material 3.
- Separate UI, domain operations, and storage/archive implementations.
- Use Storage Access Framework for user-granted document/tree access; do not promise unrestricted access to Android-private directories.
- Add automated unit tests for path handling, archive operations, and file-operation planning.
- Add CI builds and run checks before claiming a release is verified.

## Status

Project bootstrap. Features are not considered complete until implemented and tested on supported Android versions/devices.

## Important

This project is not affiliated with ZArchiver. Archive-format support depends on library capabilities and licensing. See dependency notices and `LICENSE` before redistribution.
