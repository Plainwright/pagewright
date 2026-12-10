# Changelog

Everything added, changed or removed in PageWright, newest first.
Versions follow major.minor.patch. 1.0.0 will be the first public release, as part of Plainwright 1.0.

## [0.0.1] - 2026-12-10

### Added
- App setup: Kotlin and Jetpack Compose, for Android 11 (API 30) and newer.
- Application ID `app.plainwright.page`.
- Recent files screen with an empty state. Opening, marking up and signing PDFs come in the next versions.
- About Plainwright screen, from plainwright-common.
- PageWright app icon, including the themed icon on Android 13 and newer.
- Backup rules: your signatures and recent files can move straight to a new phone but are never copied to a cloud account.
- Automatic build and tests on GitHub Actions for every push and pull request.

### Requirements
- PageWright needs Android 11 or newer. The other Plainwright apps run on Android 9 and newer.

### Permissions
- None in this version, and none later: PDFs come through the system file picker. PageWright never asks for internet access.
