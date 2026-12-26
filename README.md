![PageWright: a free, open-source Android app with no ads, no paywalls and no account. In development.](assets/banner.png)

# PageWright

A free, open-source PDF reader and editor for Android, part of [Plainwright](https://plainwright.app): everyday apps with no ads, no paywalls and no account.

> **Status: in development, version 0.5.0, a test release.** Signed APKs are on the [Releases](https://github.com/Plainwright/pagewright/releases) page. Opening, reading and searching PDFs, Recent and Starred files, Go to page, sharing PDFs in and out, Save a copy, the Recent PDFs home-screen widget, Edit & sign (highlight, underline, strike out, draw, add notes, fill in forms, type on any page, sign with a signature you draw once) and Organise pages (merge PDFs, extract pages, and reorder, rotate and delete pages) work, also on PDFs protected with a password. So do turning photos into a PDF, making a PDF smaller, night mode, printing, contents and bookmarks, adding or removing a password, and saving pages as pictures. The features below are the plan for Plainwright 1.0 and may change before release.
> To hear when it's out, join the list at [plainwright.app](https://plainwright.app/#join).

PageWright opens any PDF and lets you read it, mark it up, fill it in and sign it. It also merges, splits and reorders pages. Everything you add is saved inside the PDF, so other PDF apps see it too.

It's an alternative to apps like Adobe Acrobat Reader, Xodo.

## How it should feel

PageWright should feel familiar to anyone coming from Adobe Acrobat Reader or Xodo: the buttons are where your thumb expects them.
[docs/FEEL.md](docs/FEEL.md) lists what we keep, what we leave out on purpose, and how that page was written without copying anyone.

## Planned features

- Scroll, zoom, search and select text
- Share PDFs to and from other apps, and save your own copy
- A home-screen widget with your recent PDFs
- Night mode for reading in the dark
- Highlight, underline, strike out, add notes and draw
- Fill in forms
- Sign with a signature you draw once
- Merge, split, reorder, rotate and delete pages
- Turn photos into a PDF
- Make a PDF smaller, and print
- Open password-protected files, and add or remove a password
- The table of contents, and your own bookmarks
- Save pages as pictures

## Permissions (planned for 1.0)

Nothing. Files come through the system file picker, "Open with" or Share, and so do PDFs to merge.
Your signature is kept in PageWright's private folder on the phone, is never part of a cloud backup, and can be deleted from Fill & sign.

## Requirements

Android 11 or newer. The other Plainwright apps run on Android 9 and newer.

## Build it yourself

You need JDK 17 and the Android SDK (Android Studio includes both).
The shared Plainwright code lives in the `common/` folder as a git submodule, so clone with `--recursive`:

```
git clone --recursive https://github.com/Plainwright/pagewright.git
cd pagewright
./gradlew assembleDebug
```

On Windows use `gradlew.bat assembleDebug`. The app is written to `app/build/outputs/apk/debug/`.
If you cloned without `--recursive`, run `git submodule update --init` first.

`./gradlew assembleRelease` builds the smaller release version. Without a signing key it makes an unsigned APK in
`app/build/outputs/apk/release/`, which is how F-Droid builds it too. Signed releases use the project's own key, which
is never in this repo: Gradle reads where it is and its passwords from four Gradle properties or environment
variables, `PW_KEYSTORE_PATH` (the full path to the keystore file), `PW_KEYSTORE_PASS`, `PW_KEY_ALIAS` and `PW_KEY_PASS`.

Every push and pull request is also built, tested and linted on GitHub Actions; the debug APK is attached to each run.
Pushing a version tag such as `v0.1.0` drafts a GitHub release with the signed APK and its SHA-256 checksum.

## What changed

See [CHANGELOG.md](CHANGELOG.md). Each version lists what was added, changed and removed.

## Guide

How to use it, step by step: [plainwright.app/guide#pagewright](https://plainwright.app/guide#pagewright)

## Licence

PageWright is free software under the [GNU General Public License v3.0](LICENSE).

Fill & sign and Organise pages write PDFs with [PdfBox-Android](https://github.com/TomRoush/PdfBox-Android), a port of Apache PDFBox, under the [Apache License 2.0](https://www.apache.org/licenses/LICENSE-2.0).

## Contact

hello@plainwright.app
