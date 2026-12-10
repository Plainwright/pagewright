# Changelog

Everything added, changed or removed in PageWright, newest first.
Versions follow major.minor.patch. 1.0.0 will be the first public release, as part of Plainwright 1.0.

## [0.0.3] - 2026-12-10

### Added
- Recent and Starred tabs on the first screen, with an underline under the chosen one. Star a file from its ⋯ menu
  or from the reader. Starred files never fall off the list.
- A small picture of each file's first page in the list. It is drawn by the PDF library's locked-down helper process
  and kept in the cache.
- A ⋯ on every file in the list: Share, Add to starred / Remove from starred, File info, Remove from recent files.
  Long-press opens the same menu.
- Search in the top bar of the first screen: filters recent files by name as you type.
- Reader ⋯: Go to page (type a page number), and Add to starred.

### Changed
- Each file's line now reads type · when · size, for example "PDF · Just now · 576.3 KB". Sizes always have one
  decimal, and files opened in the last hour say "Just now" or "12 min ago".
- docs/FEEL.md rewritten from fifteen screenshots of Adobe Acrobat Reader on Android: what PageWright keeps, what it
  leaves out (paywall, surveys, sign-in, cloud upsell, paid tools, AI, ads), and the layout planned for Fill & sign and
  Add comment.
- The recent files database moves to version 2 (adds stars); existing lists are kept.

### Permissions
- None.

## [0.0.2] - 2026-12-10

### Added
- Open PDFs: the round + button at the bottom right opens Android's file picker, showing PDFs.
- "Open with": PageWright is offered for PDFs in Files, email, chat and other apps, and opens them straight in the reader.
- Reader, built on Google's Jetpack PDF viewer: scroll through pages, pinch and double-tap to zoom, drag the page
  handle at the side, select and copy text, search with a count of matches and up and down arrows.
- Reader top bar: back, the file name, search, and ⋯ with Share (Android's share menu) and File info (name, size, pages).
- Files reopen on the page where you left them.
- Recent files: last opened first, with size, page count, the day it was opened and how far you got.
  Long-press a file, or tap its ⋯, to remove it from the list (with Undo). The file itself is never deleted.
- Files that were moved, deleted or can no longer be read get a clear message and an offer to remove them from the list.
- Password-protected PDFs ask for the password where the phone's PDF system supports it, and say clearly why not otherwise.
- docs/FEEL.md: how PageWright should feel to people coming from Adobe Acrobat Reader and Xodo, written clean-room.

### Changed
- The empty first screen now explains how to open the first PDF.

### Permissions
- None. Files come through the system file picker or "Open with", which give PageWright that one file and nothing else.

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
