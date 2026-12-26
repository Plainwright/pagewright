# Changelog

Everything added, changed or removed in PageWright, newest first.
Versions follow major.minor.patch. 1.0.0 will be the first public release, as part of Plainwright 1.0.

## [0.5.0] - 2026-12-26

Underline, bookmarks, passwords, and pages as pictures.

### Added
- **Underline** and **Strike out**, next to Highlight in Edit & sign: draw a finger over the words, as with the highlighter, in black,
  red, blue or green. They are saved into the PDF, so other apps show them too.
- **Contents and bookmarks**, in the ⋮ menu: the PDF's own table of contents, with the chapter you are in marked, and pages you
  bookmark yourself, which you can name. Bookmarks stay on this phone; the file isn't changed.
- **Add or remove a password**, in the ⋮ menu: makes a copy only a password opens, protected with AES-256, or, once you have typed
  the password, a copy without one. Your own file stays as it is, and PageWright never keeps a password.
- **Pages as pictures**, in the ⋮ menu: saves this page or all of them as JPG in Pictures, in a PageWright folder. It needs no
  permission.
- **Check for a new version**, in About Plainwright: opens this app's page on plainwright.app in your browser, where the newest
  version and its download are. PageWright itself still never goes online.
- **Downloads for the other apps**, in the same place: each Plainwright app you can already get has a Download button.

### Changed
- **A smaller download**: about 4.7 MB instead of 6.8 MB. The code in the APK is compressed now; nothing was taken out.
- Make it smaller and Print ask for a protected PDF's password now, instead of turning the file away. A smaller copy keeps the
  same protection.

### Development
- The database moves to version 3, which adds bookmarks. Recent files are kept as they are.

### Permissions
- None, as in 0.4.0. Still no internet access.

## [0.4.0] - 2026-12-23

Photos to PDF, smaller PDFs, night mode, and printing.

### Added
- **Photos to PDF**, at the top of the home screen: pick photos and get one PDF, a page each, on A4 or US Letter paper or in the
  shape of the photo. Move or turn the pages afterwards with Organise pages.
- **Make it smaller**, in a PDF's ⋮: saves a copy with smaller pictures, for email or a site with a size limit, and says how big it
  was and is. The text stays sharp, and your file stays as it is.
- **Night mode**, in ⋮: light words on a dark page, with colours keeping their hue. It only changes how pages look on the screen.
- **Print**, in ⋮, through Android's own print screen.

### Good to know
- Make it smaller helps most with scans and brochures. A PDF that is mostly text is already small, and PageWright says so.
- PDFs that need a password to open can't be made smaller or printed yet.

### Development
- 6 new unit tests.

### Permissions
- None, as in 0.3.0. Still no internet access. Photos come through Android's own photo picker, which hands over only the ones
  you pick.

## [0.3.0] - 2026-12-23

Mark up a PDF: highlight, draw and add notes.

### Added
- **Highlight**, **Draw** and **Note** in the bar at the bottom, next to Text, Tick and Signature. The button that opens it
  is now called Edit & sign.
- Highlight: draw a finger over the words and whole words are marked, line by line, in yellow, green, pink or blue. The
  words stay readable, and can still be searched and copied. On a scan without text it marks a straight band.
- Draw: write or draw with a finger, in black, red, blue or green. While you highlight or draw, two fingers scroll.
- Note: tap a page and type; your words show on a yellow note. Drag it to move it.
- Undo, at the top, takes back the last thing you added or deleted, one step at a time. Tap a mark to delete it.
- A copy with only highlights, lines and notes is named "(marked)".

### Good to know
- Marks become part of the page when you save, so every PDF app shows them, on every Android version. They can't be taken
  off again after that, so save a copy if you want to keep the page clean.

### Development
- 6 new unit tests, with pages turned each way and cropped.

### Permissions
- None, as in 0.2.1. Still no internet access.

## [0.2.1] - 2026-12-22

Password-protected PDFs can be filled in, signed and organised.

### Added
- Fill & sign and Organise pages ask for the password of a protected PDF instead of turning it away. Merge does too.
  A wrong password says so and asks again.
- What you save is protected too, with the password you opened it with and the same rules about printing and copying. A
  new PDF made from several files gets the protection of the first protected one in it.
- A PDF that can be read but doesn't allow changes asks for its password for changes. Without that password
  PageWright leaves it alone, as before.

### Safety
- The protected file itself is never changed: Fill & sign saves into a copy.
- Passwords are kept in memory only while the file is open, and never saved or logged.
- While you work, PageWright's private copy has its protection off. It is deleted when you close the file, or the next
  time PageWright opens if Android stopped it in between.

### Not yet
- PDFs protected with a certificate instead of a password.
- The reader asks for the password by itself, so a protected PDF you go on to fill in asks twice.

### Development
- 10 new unit tests for protected files, with 40, 128 and 256 bit protection.

### Permissions
- None, as in 0.2.0. Still no internet access.

## [0.2.0] - 2026-12-22

Organise pages: merge PDFs, extract pages, and reorder, rotate and delete pages.

### Added
- **Organise pages**, from ⋯ › Organise pages in the reader. Every page shows as a small picture in a grid, numbered
  in order. Tap pages to pick them; the bar at the bottom then offers Rotate (a quarter turn clockwise each tap),
  Delete, Extract and Select all. Touch and hold a page, then drag it, to move it. Undo steps back through every
  change. TalkBack reads each page with its number and offers Move earlier and Move later.
- **Merge.** Merge at the bottom of Organise pages, or ⋯ › Merge with another PDF in the reader, opens Android's file
  picker. The pages of the PDF you pick are added after the last page, with its name under each of them, and can be
  moved, turned and deleted like the others. Merge as many PDFs as you like, one after another.
- **Extract** (split) saves the picked pages, in the order shown, as a new PDF anywhere Android's Save screen offers,
  named after the pages ("Report (pages 2-4, 7).pdf"). It also joins Recent files.
- **Save** makes a new PDF ("Report (edited).pdf", or "(merged)") with Android's Save screen. It opens in the reader
  and joins Recent files.

### Safety
- Organise pages never changes the file you opened: everything it saves is a new PDF. It works on PageWright's own
  copy of the file, and the new PDF is made and read back to check its pages before it is saved, then compared byte for
  byte once it is.
- The new PDF is built from copies of the pages you keep, so nothing of a deleted page stays hidden in it: not its
  text, pictures or form fields, nor links and bookmarks pointing at it.
- Form fields on the pages you keep can still be filled in. Fields with the same name in two merged PDFs are kept
  apart (the second gets " (2)" after its name), so filling in one doesn't fill in the other.
- Bookmarks to the pages you keep stay, each merged file's after the last. Links between pages still lead to the
  same page wherever it moved.
- PDFs locked with a password or protected against changes, damaged files and files that aren't PDFs get a clear
  message instead of opening; picking one to merge says so and changes nothing. A PDF with a digital signature says
  that the new PDF can't keep that signature valid.

### Fixed
- A filled-in copy saved with Save a copy opened with empty fields in PageWright on Android 14 and older, because the
  PDF viewer there draws no form fields. Copies now carry the answers as part of the page, so every PDF app shows
  them. The fields in a copy can no longer be changed; the file you filled in keeps its fields.
- After saving into the file itself on Android 14 and older, PageWright now says that other PDF apps show the
  answers and that a saved copy shows them in PageWright too, instead of seeming to have lost them.
- Scrolling back up to page 1 no longer stutters. The top bar used to resize the whole PDF on every frame while it
  came back; now it slides in and the PDF moves with it. Reported by a tester.

### Not yet
- Organise pages can't open PDFs locked with a password or protected against changes.
- Adding blank pages, copying a page, and moving pages between files without merging them first.
- Article threads, and the page labels and tags some PDFs carry for screen readers, are left out of the new PDF.

### Permissions
- None, as in 0.1.0. PDFs to merge come through Android's file picker, which gives PageWright that one file only.
  Still no internet access.
## [0.1.0] - 2026-12-16

The first test release, with the same features as 0.0.6. The APK on the Releases page is signed and has a SHA-256
checksum next to it.

### Added
- Release APKs are signed with Plainwright's own key, and each one comes with a SHA-256 checksum, so you can check
  that the file you downloaded is the one built from this source.
- The store listing (name, descriptions and what's new) in `fastlane/metadata/android/en-US/`, where F-Droid reads it.

### Changed
- Release APKs no longer carry the list of libraries the build tools add by default, which was encrypted so that
  only Google could read it.

### Permissions
- None, as in 0.0.6. Still no internet access.

## [0.0.6] - 2026-12-16

Fill & sign.

### Added
- **Fill & sign**, from the round red pen at the bottom right of the reader, or ⋯ › Fill & sign. The pages show with
  a bar of tools at the bottom: Text, Tick and Signature.
- **Forms with fields.** Fields show in pale blue. Tap a text field to type into it: a box above the keyboard shows the
  field's name, with arrows to the previous and next field. Tick boxes tick, round buttons pick, and lists and
  drop-downs show their choices (drop-downs that allow it also take your own words). What you type gets its own look
  in the PDF, so other PDF apps show it too.
- **Forms without fields.** Text puts typed text anywhere on a page, and Tick puts a tick. Tap something you placed to
  pick it: drag it to move it, make it smaller or bigger, edit it or delete it.
- **Your signature.** Draw it once with your finger on a full-screen pad. After that, Signature offers it every time:
  tap the page to place it, or tap a form's signature field to put it straight in. Drag its corner to resize it. The
  signature sheet also has Draw a new one and Delete.
- **Save.** Into the file itself, when the app it came from lets PageWright change it, or as a filled-in copy
  ("Lease (filled).pdf", or "(signed)" when you only signed) anywhere Android's Save screen offers. The copy opens in
  the reader and joins Recent files. Leaving with changes not saved asks first.

### Safety
- A failed save never damages the original. PageWright works on its own copy of the file, makes the filled-in PDF and
  reads it back before touching the file, then writes it and compares the file byte for byte. If that comparison
  fails, the original goes back in and is compared again. If even that fails, PageWright keeps a copy of the original
  and offers to save it somewhere else.
- If another app changed the file while you were filling it in, PageWright doesn't save over it and offers a copy.
- Letters the form's own font can't show, such as Greek or Cyrillic, are written with a font that comes with
  PageWright. Letters no font in PageWright has, such as Chinese, Japanese or Arabic, are named before saving, and
  nothing is saved until they are changed.
- A PDF with a digital signature gets a warning before saving: changing it shows that signature as no longer valid.

### Changed
- Files picked with + keep PageWright's right to change them, where the app holding them allows it, so Fill & sign
  can save into them. Files opened before 0.0.6 get it the next time they are picked with +.
- New library: [PdfBox-Android](https://github.com/TomRoush/PdfBox-Android) 2.0.27.0 (Apache License 2.0) writes
  the PDF, because Android's own PDF code can only draw pages. It adds about 2.4 MB to the release APK (6.5 MB instead
  of 4.1 MB): 1.6 MB of font tables and character maps, and 0.7 MB of code. The debug APK grows by 5.0 MB.
  BouncyCastle, which it brings along for PDFs locked with certificates, is left out.
- The automatic build on GitHub Actions now runs lint too.

### Not yet
- PDFs locked with a password or protected against changes, and forms made for other apps only (dynamic XFA forms)
  can't be filled in yet. Text and signatures can still go on the second kind.
- A drawn signature is your signature on the page, not a digital (certificate) signature.
- Zoom inside Fill & sign.

### Permissions
- None. The signature is kept in PageWright's private folder on the phone, is never part of a cloud backup, and Delete
  removes it. PageWright still has no internet access.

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
- docs/FEEL.md reworked after a second, closer look at Acrobat: screen by screen, with new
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
- docs/FEEL.md rewritten from a close look at Adobe Acrobat Reader on Android: what PageWright keeps, what it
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
