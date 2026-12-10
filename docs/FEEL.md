# How PageWright should feel

PageWright replaces Adobe Acrobat Reader and Xodo for people who mostly open a PDF, read it, find a word in it and
send it on. People who switch should feel at home on day one: the buttons sit where their thumbs expect them and
every action works the way they already know.

This page is written **clean-room**. It describes what those apps do, from using them as a normal user on a phone
(December 2026). No code, artwork, icons or text was copied from them, and nothing here may be. PageWright writes
its own code, uses its own icon and colours, and words things in its own voice.

## What people already know (keep it)

| Habit | Seen in | PageWright |
|---|---|---|
| The app opens on a list of recently opened files, newest first | both | Opens straight to **Recent files**, last opened at the top. |
| Each recent file shows its name, when it was opened and how big it is | both | Name, then size, page count and the day it was last opened. |
| How far you got in a file is shown in the list | Xodo | A thin progress line and "Page 3 of 12" under each file. |
| A round button at the bottom right opens a file from the phone | both | Round **+** at the bottom right opens Android's file picker, filtered to PDFs. |
| PDFs in Files, email and chat apps offer the app under "Open with" | both | PageWright is offered for every PDF and opens it straight in the reader. |
| Long-press (or ⋯ on) a recent file to remove it from the list | both | Long-press or ⋯ gives **Remove from recent files**, with Undo. The file itself is never deleted. |
| A file reopens on the page where you left it | both | The last page is remembered per file. |
| Pages scroll top to bottom in one long strip | both | One continuous vertical strip. |
| Pinch to zoom, double-tap to zoom in | both | Same. |
| A page number and a draggable scroll handle at the side | both | Shown while you scroll; drag it to jump through long files. |
| Long-press text to select it, then copy it | both | Same, with Android's own copy menu. |
| The bars step out of the way while you read | both | The top bar hides when the reader goes full screen and comes back with its controls. |
| Reader top bar: back on the left, file name, then search and ⋯ on the right | both | Same order. |
| Search finds every match and steps through them with up and down arrows | both | Same, with a count of matches. |
| ⋯ has **Share** and file details (name, size, pages) | both | ⋯ lists **Share** (Android's share menu) and **File info**. |
| Password-protected files ask for the password before showing anything | both | Asks for the password where the phone's PDF system supports it; otherwise says clearly why it can't open the file. |

## What people put up with (leave it out)

These are the parts of those apps that PageWright removes on purpose:

- Sign-up and sign-in prompts, on first launch or later. PageWright has no account.
- Cloud storage upsell: "save to our cloud", storage meters, syncing between devices. Files stay where they are.
- Tools behind a paywall: export, combine, compress, edit text, OCR. When PageWright gets a tool, it is free.
- Trial banners, upgrade buttons, "Pro" badges and pop-up offers.
- Ads of any kind.
- AI assistants and "chat with this PDF" buttons.
- Asking to read all files on the phone. PageWright only sees the files you give it, through the system file picker
  or "Open with". It has no permissions at all, not even internet access.

## Versions

- **0.0.2:** open PDFs from the file picker or "Open with"; Recent files with last page and progress; scroll, zoom,
  select and copy text, search; share and file info; password prompt where the phone supports it.
- **Later:** night mode, highlight, underline, notes and drawing, fill in forms, sign, merge, split, reorder, rotate
  and delete pages, turn photos into a PDF, print.
