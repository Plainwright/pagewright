# Changelog

Everything added, changed or removed in PageWright, newest first.
Versions follow major.minor.patch. 1.0.0 will be the first public release, as part of Plainwright 1.0.

## [0.0.5] - 2026-12-11

Widgets and sharing.

### Added
- **Share to PageWright.** PageWright is offered in Android's share menu for PDFs. Share one and it opens; share
  several and they all go into Recent files, with the first one open. The phone's Back returns to the app you
  shared from.
- **Save a copy**, in the reader's ⋯ and each file's ⋯: Android's Save screen lets you pick a folder and a name, and
  PageWright copies the PDF there. Handy for files from email or chat, which those apps may take back later.
- **Recent PDFs widget** for the home screen: your recent files, newest first, with "Page 3 of 12" or type and size,
  and a star on starred files. Tap a file to open it where you left off, or the round + to open another PDF. It
  follows light and dark mode, can be resized, and updates itself when Recent files changes.
- **Long-press shortcuts** on PageWright's icon: Open a PDF, and the last three files you opened.

### Changed
- docs/FEEL.md reworked after a second, closer pass over the Acrobat screenshots: screen by screen, with new
  sections on sharing and on the home screen, and more of what PageWright leaves out.
- Only content:// files are accepted from other apps, so nothing can hand PageWright one of its own private files to
  share on.

### Permissions
- None. The widget and shortcuts use plain Android views and need no extra library, so no permissions come with
  them.

## [0.0.4] - 2026-12-11

Fixes from using 0.0.3 every day. No new features.

### Fixed
- Reading to the end of a file now counts: once the bottom of the last page is on screen, Recent files says
  "Page 12 of 12" and the progress line is full. Before, it often stopped at the page before the last.
- Back on the phone returns to the app a PDF came from (email, chat, Files) when it was opened with "Open with".
  The ← in the top bar still goes to Recent files.
- Reading full screen, the end of the last page and the page handle at the side no longer hide behind the
  navigation buttons. Turned sideways, pages, the top bar and Recent files keep clear of the camera cut-out.
- "Just now" and "12 min ago" stay true: Recent files updates them every minute and when you come back to the app.
- First-page pictures show at once when you scroll back up Recent files, and pictures drawn before no longer wait
  while another file is drawn. A file that can't be drawn, or takes more than 15 seconds, keeps its PDF mark and
  isn't tried again until PageWright restarts.
- Searching Recent files: the keyboard's search key now puts the keyboard away, and coming back from a file you
  found no longer brings the keyboard up again.
- The page you were on is saved even when you leave a file straight away, and flicking through a long file saves
  the page once you stop instead of for every page that flies past.
- A file removed from Recent files gives back PageWright's access to it, even if you open another file before the
  Undo message goes.

### Changed
- The reader no longer uses the part of Google's PDF library that is meant for the library's own use, so a library
  update is less likely to break it. Go to page waits until the pages are on screen.

### Accessibility
- TalkBack says "Double tap to open" on each file and reads its progress once, as "Page 3 of 12".
- The PageWright title, empty-list titles and "Can't open this file" are headings, so TalkBack can jump to them.

### Permissions
- None.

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
