# How PageWright should feel

PageWright replaces Adobe Acrobat Reader (and Xodo) for people who mostly open a PDF, read it, find a word in it
and send it on. People who switch should feel at home on day one: the buttons sit where their thumbs expect them
and every action works the way they already know.

This page is written **clean-room**. In December 2026 we looked at fifteen screenshots of Acrobat Reader on an
Android phone (dark mode) and describe here what they show: behaviour, layout and where the buttons are. A few
points that the screenshots don't cover, such as the reader itself, come from using these apps as a normal user. No
code, artwork, icons or text was copied from them, and nothing here may be. PageWright writes its own code, uses
its own icon and colours, and words things in its own voice. The screenshots themselves are not kept in this repository.

## What Acrobat's screens look like

- **Home.** The top bar shows the app's mark at the left. Search, notifications and the account picture sit at the
  right. Below it are a "welcome" heading, a row of promotional cards and a row of round tool shortcuts. Then come
  three tabs, **Recent**, **Starred** and **On device**, with a small underline under the chosen one and a ⋯ at the
  far right of the tab row.
- **A recent file** is one row: a small picture of the first page at the left, the file name in larger type, and
  under it a line with a little phone icon, the type, when it was opened and the size, separated by dots (for
  example: PDF · just now · 576.3 KB). Every row has its own ⋯ at the right.
- **The round + button** sits at the bottom right of Home and Files.
- **A bottom bar** with five tabs: Home, Create, a sharing workspace, Files and Tools. The chosen tab is tinted.
- **Files** lists where documents can come from: this device, shared with me, photos, the company's own cloud, a
  scanning app, other cloud drives, PDFs from email, and a last row to browse for more files.
- **Tools** is a grid of cards with an icon, a bold name and one line on what it does. Tabs across the top group
  them into Read, Create, Edit, Convert and AI. Crown badges mark the paid ones.

## What people already know (keep it)

| Habit | Seen in | PageWright | Since |
|---|---|---|---|
| The app opens on Home with the recently opened files, newest first | Acrobat, Xodo | Opens straight to Recent files, last opened at the top. | 0.0.2 |
| **Recent** and **Starred** tabs above the file list, underline on the chosen tab | Acrobat | Same two tabs, same underline. | 0.0.3 |
| A first-page picture at the left of each file | Acrobat | Each row shows its first page. A plain PDF mark stands in until the picture is ready, or when the file is locked. | 0.0.3 |
| Under the name: type · when · size, with a dot between them | Acrobat | "PDF · Just now · 576.3 KB". Sizes have one decimal. Times read "Just now", "5 min ago", "Today", "Yesterday", then a date. | 0.0.3 |
| A ⋯ on every file row | Acrobat | ⋯ opens Share, Add to starred / Remove from starred, File info and Remove from recent files. Long-press opens the same menu. | 0.0.3 (0.0.2 had remove only) |
| Star a file to keep it in the Starred tab | Acrobat | Same. Starring never touches the file itself. | 0.0.3 |
| Search sits in the top bar of Home | Acrobat | The search icon filters recent files by name as you type. | 0.0.3 |
| A round + button at the bottom right opens a file | Acrobat | Round + at the bottom right opens Android's file picker, filtered to PDFs. | 0.0.2 |
| How far you got in a file is shown in the list | Xodo | A thin progress line and "Page 3 of 12" under each file. | 0.0.2 |
| PDFs in Files, email and chat apps offer the app under "Open with" | Acrobat, Xodo | PageWright is offered for every PDF and opens it straight in the reader. | 0.0.2 |
| Tapping a file opens it in the reader, on the page where you left it | Acrobat, Xodo | Same. Reading to the bottom of the last page counts as finishing it. | 0.0.2, end of file in 0.0.4 |
| Back from a PDF opened from another app returns to that app | Acrobat, Xodo | The phone's Back returns to the email, chat or Files app it came from. The ← in the top bar goes to Recent files. | 0.0.4 |
| Pages scroll top to bottom in one strip; pinch and double-tap to zoom | Acrobat, Xodo | Same. | 0.0.2 |
| A page number and a draggable scroll handle at the side | Acrobat, Xodo | Shown while you scroll; drag it to jump through long files. | 0.0.2 |
| Go to a page by number | Acrobat, Xodo | ⋯ › Go to page asks for a page number and jumps there. | 0.0.3 |
| Long-press text to select it, then copy it | Acrobat, Xodo | Same, with Android's own copy menu. | 0.0.2 |
| Reader top bar: back on the left, file name, then search and ⋯ on the right | Acrobat, Xodo | Same order. ⋯ lists Go to page, Share, Add to starred and File info. | 0.0.2, more in 0.0.3 |
| Search steps through every match with up and down arrows | Acrobat, Xodo | Same, with a count of matches. | 0.0.2 |
| The bars step out of the way while you read | Acrobat, Xodo | The top bar hides when the reader goes full screen and comes back with its controls. | 0.0.2 |
| Password-protected files ask for the password first | Acrobat, Xodo | Asks for the password where the phone's PDF system supports it. Otherwise it says clearly why the file can't be opened. | 0.0.2 |

## For later versions

- **Bottom bar.** Acrobat has five tabs. PageWright will get a bottom bar when it has more than one place to go:
  Home, Files and Tools. Until then a bar with one tab would only take up room.
- **Files.** Acrobat lists file sources. PageWright can't read the phone's storage by itself (it has no storage
  permission), so it will keep using Android's own picker. If a Files tab comes, it will have rows that open the
  picker in the right place, such as Downloads or Documents.
- **On device tab.** Acrobat lists every PDF on the phone. That needs storage permission, which PageWright won't
  ask for, so the + button and Android's picker do this job.
- **Tools.** When PageWright gets tools, they will be a grid of cards like Acrobat's: icon, bold name, one line on
  what it does, grouped by tabs (Read, Create, Edit, Convert). The first ones planned match Acrobat's first two
  cards:
  - **Fill & sign:** fill in a form and add a signature you draw once.
  - **Add comment:** highlight text, draw, and add sticky notes or text comments.

  Every tool will be free, so no crown badges.
- **Tab-row ⋯.** Acrobat puts a ⋯ at the end of the Recent/Starred tabs. PageWright will add one when there is
  something to put in it, such as sorting.

## What people put up with (leave it out)

The screenshots show all of these. PageWright removes them on purpose:

- A full-screen **paywall** on first launch, with a free-versus-paid table, a yearly-plan banner and a free-trial button.
- **Surveys** before you can start, such as asking what you use the app for.
- **Sign-in** and an account picture in the top bar. PageWright has no account.
- **Notifications** bell and promotional cards on Home. Home is your files.
- **Cloud upsell:** the company's own cloud storage, banners about limited free access, and shared AI workspaces with
  curated content from strangers. Files stay where they are.
- **Paywalled tools** with crown badges: create PDF, organise pages, edit, export, compress, combine. When
  PageWright gets a tool, it is free.
- A **Subscribe** button in the top bar.
- **AI assistants**, summaries, quizzes, flashcards, podcasts and "chat with your files".
- Flyer and resume **templates** and other features that aren't about reading PDFs.
- **Ads** of any kind.
- Asking to read **all files** on the phone. PageWright only sees the files you give it, through the file picker or
  "Open with". It has no permissions at all, not even internet access.

## Versions

- **0.0.2:** open PDFs from the file picker or "Open with"; Recent files with last page and progress; scroll, zoom,
  select and copy text, search; share and file info; password prompt where the phone supports it.
- **0.0.3:** Acrobat-style Home: Recent and Starred tabs, first-page pictures, "PDF · when · size" lines, a ⋯ on every
  file, search over recent files. Reader ⋯ gains Go to page and Add to starred.
- **0.0.4:** fixes from daily use: the last page counts once you reach it, Back returns to the app a file came
  from, nothing hides under the navigation buttons or camera cut-out, times stay current, quicker first-page
  pictures, and clearer TalkBack labels.
- **Later:** bottom bar with Files and Tools, Fill & sign, Add comment (highlight, draw, notes), night mode, merge,
  split, reorder, rotate and delete pages, photos to PDF, print.
