# How PageWright should feel

PageWright replaces Adobe Acrobat Reader (and Xodo) for people who mostly open a PDF, read it, find a word in it
and send it on. People who switch should feel at home on day one: the buttons sit where their thumbs expect them
and every action works the way they already know.

This page is written **clean-room**. It describes how Acrobat Reader behaves on Android, where its buttons sit and
how its screens are laid out, as anyone who uses it sees it. No code, artwork, icons or text was copied from these
apps, and nothing here may be. Acrobat's own wording is described, not quoted. PageWright writes its own code, uses
its own icon and colours, and words things in its own voice.

## What Acrobat's screens look like

### First launch
- A full-screen **plan picker** comes before anything else: the app's mark over a banner picture, a two-column table
  that ticks what the free and the paid plan include, a yearly and a monthly price as radio buttons (the yearly one
  marked as a saving, with a trial), a big trial button, a "not now" button under it, and small print about billing.
- Straight after, a **survey sheet** slides up over Home and asks what you use the app for, with a picture, a
  question, and No / Yes buttons.

### Home
- **Top bar:** the app's mark at the left; search, a notifications bell and the account picture at the right.
- A large **welcome heading**, then a row of **promotional cards** that scrolls sideways, each with an ✕ to close it.
- A **"what do you want to do" row:** square tiles that scroll sideways, each tinted in its own colour, with the
  tool's name under it on one or two lines. Paid tools carry a small crown badge at the tile's top-right corner.
- **Tabs:** Recent, Starred and On device. The chosen one is in brighter text with a short underline as wide as
  the word, not the whole tab. A ⋮ sits at the far right of the tab row.
- **A file row:** a small picture of the first page at the left; the name in large, regular-weight type; under it a
  phone icon and "type · when · size" separated by dots (for example PDF · just now · 576.3 KB); a ⋮ at the
  right. A thin divider runs under the row, inset to the text margins.
- **The round + button** at the bottom right, just above a thin line that separates it from the bottom bar.
- **Bottom bar:** five tabs with an icon over a label: Home, Create, a sharing workspace, Files and Tools. The chosen
  tab's icon and label are tinted.

### Create
- A banner saying it is powered by the company's design app.
- A collapsible **quick-actions grid**, four across: make a PDF, a résumé, flashcards, a flyer, greetings for a chat
  app, edit a picture, remove a background, export.
- **Templates:** filter chips (all, flyer, résumé, social post, card) over a two-column wall of flyer designs, and a
  floating search field with a microphone at the bottom.

### The sharing workspace
- A switcher in the top bar between two kinds of workspace (one for students).
- A coloured banner: free access is limited, subscribe for more.
- A bold two-line pitch about bringing documents together and sharing them, and a line about AI.
- Two cards side by side: "add files" with a + (PDFs, pictures, documents, links), and a file card showing its first
  page with a **tick box** in its corner, so several files can be picked at once.
- A filled button to create a workspace and an outlined one to see examples. The examples open a **bottom sheet**
  with a drag handle, filter chips and big picture cards ("N files" in a pill), many built around well-known people.

### Files
- A plain list of sources, each with an icon and a name: this device, shared with me, photos, the company's cloud,
  the company's scanning app, then Google Drive, OneDrive, Dropbox and PDFs from email. Sources already connected
  end in ›, the others in +. A last row browses for more files. The round + button is here too.

### Tools
- A **Subscribe** button with a crown in the top bar.
- Tabs across the top: All, Read, Create, Edit, Convert, AI tools, AI study tools.
- A two-column grid of **cards**: an icon on a tinted square at the top-left, a bold name, and one to four lines on
  what it does. Crown badges mark the paid ones.
- In All: fill & sign, comment (highlight, draw, notes), a reflowing reading mode, read aloud, create PDF, résumé,
  flyer, a new scan (opens the scanning app, marked with an arrow), an AI assistant, combine files, AI summary,
  workspaces, flashcards, quiz, mind map, video summary, study guide, organise pages, crop, edit PDF, edit picture,
  compress (pitched as making files easier to share), export to other formats, and set a password.

## What people already know (keep it)

| Habit | Seen in | PageWright | Since |
|---|---|---|---|
| The app opens on Home with the recently opened files, newest first | Acrobat, Xodo | Opens straight to Recent files, last opened at the top. | 0.0.2 |
| **Recent** and **Starred** tabs above the file list, underline on the chosen tab | Acrobat | Same two tabs, same underline. | 0.0.3 |
| A first-page picture at the left of each file | Acrobat | Each row shows its first page. A plain PDF mark stands in until the picture is ready, or when the file is locked. | 0.0.3 |
| Under the name: type · when · size, with a dot between them | Acrobat | "PDF · Just now · 576.3 KB". Sizes have one decimal. Times read "Just now", "5 min ago", "Today", "Yesterday", then a date, and stay current. | 0.0.3 |
| A ⋯ on every file row | Acrobat | ⋯ opens Share, Save a copy, Add to starred / Remove from starred, File info and Remove from recent files. Long-press opens the same menu. | 0.0.3, Save a copy in 0.0.5 |
| Star a file to keep it in the Starred tab | Acrobat | Same. Starring never touches the file itself. | 0.0.3 |
| Search sits in the top bar of Home | Acrobat | The search icon filters recent files by name as you type. | 0.0.3 |
| A round + button at the bottom right opens a file | Acrobat | Round + at the bottom right opens Android's file picker, filtered to PDFs. | 0.0.2 |
| How far you got in a file is shown in the list | Xodo | A thin progress line and "Page 3 of 12" under each file. | 0.0.2 |
| PDFs in Files, email and chat apps offer the app under "Open with" | Acrobat, Xodo | PageWright is offered for every PDF and opens it straight in the reader. | 0.0.2 |
| The app is offered in Android's share menu for PDFs | Acrobat, Xodo | Share one PDF or several to PageWright: the first opens, the others wait in Recent files. | 0.0.5 |
| Back from a PDF opened from another app returns to that app | Acrobat, Xodo | The phone's Back returns to the email, chat or Files app it came from, also after Share. The ← in the top bar goes to Recent files. | 0.0.4 |
| Keep your own copy of a PDF someone sent you | Acrobat, Xodo | ⋯ › Save a copy opens Android's Save screen: pick a folder and a name, and PageWright copies the file there. | 0.0.5 |
| Tapping a file opens it in the reader, on the page where you left it | Acrobat, Xodo | Same. Reading to the bottom of the last page counts as finishing it. | 0.0.2, end of file in 0.0.4 |
| Pages scroll top to bottom in one strip; pinch and double-tap to zoom | Acrobat, Xodo | Same. | 0.0.2 |
| A page number and a draggable scroll handle at the side | Acrobat, Xodo | Shown while you scroll; drag it to jump through long files. | 0.0.2 |
| Go to a page by number | Acrobat, Xodo | ⋯ › Go to page asks for a page number and jumps there. | 0.0.3 |
| Long-press text to select it, then copy it | Acrobat, Xodo | Same, with Android's own copy menu. | 0.0.2 |
| Reader top bar: back on the left, file name, then search and ⋯ on the right | Acrobat, Xodo | Same order. ⋯ lists Go to page, Share, Save a copy, Add to starred and File info. | 0.0.2, more in 0.0.3 and 0.0.5 |
| Search steps through every match with up and down arrows | Acrobat, Xodo | Same, with a count of matches. | 0.0.2 |
| The bars step out of the way while you read | Acrobat, Xodo | The top bar hides when the reader goes full screen and comes back with its controls. | 0.0.2 |
| Password-protected files ask for the password first | Acrobat, Xodo | Asks for the password where the phone's PDF system supports it. Otherwise it says clearly why the file can't be opened. | 0.0.2 |
| A pen button at the bottom right of an open PDF starts filling in and signing | Acrobat | A round red pen at the bottom right opens Fill & sign. It steps away with the top bar while you read full screen. ⋯ › Fill & sign does the same. | 0.0.6 |
| A form's fields are tinted, so you can see what to fill in | Acrobat, Xodo | Fields show in pale blue. Tap one to fill it in. | 0.0.6 |
| Typing into a form goes field by field, with arrows to the previous and next field | Acrobat | A box above the keyboard shows the field's name, with up and down arrows and Done. The page scrolls so the field stays in view. | 0.0.6 |
| Tick boxes, round buttons and drop-downs work with a tap | Acrobat, Xodo | Same. Lists and drop-downs open their choices, and Clear empties them. | 0.0.6 |
| Fill & sign tools sit in a bar at the bottom: text, marks and signature | Acrobat | Text, Tick and Signature, each an icon over its name. Pick one, then tap the page where it should go. | 0.0.6 |
| Draw your signature once and reuse it | Acrobat, Xodo | Drawn on a full-screen pad, kept on the phone, and offered every time. The signature sheet has Add to page, Draw a new one and Delete. | 0.0.6 |
| Save the filled-in form into the file, or as a copy | Acrobat, Xodo | Save goes into the file when the app it came from allows changes; otherwise, or if you prefer, Save a copy. | 0.0.6 |
| Organise pages shows every page as a small picture in a grid | Acrobat, Xodo | ⋯ › Organise pages: a grid of pages, numbered in order, as many across as fit. | 0.2.0 |
| Touch and hold a page, then drag it, to move it | Acrobat, Xodo | Same; the page lifts under your finger and the others make room. | 0.2.0 |
| Pick pages, then rotate, delete or extract them from a bar at the bottom | Acrobat, Xodo | Tap pages to pick them (a red tick and frame); the bar offers Rotate, Delete, Extract and Select all. | 0.2.0 |
| Combine files into one PDF | Acrobat, Xodo | Merge opens Android's file picker and adds that PDF's pages at the end. ⋯ › Merge with another PDF in the reader starts there. | 0.2.0 |
| Tools ask for a protected file's password | Acrobat, Xodo | Fill & sign, Organise pages and Merge ask for it, and protect what they save the same way. | 0.2.1 |

## Sharing

Acrobat's sharing runs through the company's cloud: a workspace you add files to and
share, a "shared with me" source in Files, and a paid tool that shrinks files so they are easier to share. People
coming from Acrobat mostly use the plain parts: send a PDF to someone, and get a PDF from someone.

PageWright does both with Android's own share menu and no cloud:

- **Sending:** ⋯ › Share on a file, or in the reader, hands the PDF to the app you pick (email, chat, Drive,
  Nearby Share). Only that app gets the file. (0.0.2)
- **Receiving:** pick PageWright in another app's share menu, for one PDF or several. Several shared at once all
  land in Recent files and the first one opens. (0.0.5)
- **Keeping:** a PDF from email or chat may only be readable while that app lets PageWright see it. ⋯ › Save a copy
  puts your own copy in Downloads, Documents or any folder Android's Save screen offers. (0.0.5)

## Fill & sign

Acrobat lists Fill & sign as the first card in Tools, and it opens from the pen while reading too. It tints a form's
fields, lets you type into them one after another, and puts typed text, marks and a saved signature anywhere on a
page. People switching mostly need exactly that: fill in a form someone sent, sign it, and send it back.

PageWright's Fill & sign, from the round red pen in the reader or ⋯ › Fill & sign (0.0.6):

- **Top bar:** ✕ on the left (it asks before dropping changes), "Fill & sign" with the file's name under it, and Save
  on the right.
- **Pages** scroll top to bottom, as wide as the screen. A form's fields show in pale blue, with what is in them.
- **Bottom bar:** Text, Tick and Signature, each an icon over its name. A picked tool is tinted, and a line above the
  bar says where to tap ("Tap where the text should go") with Cancel.
- **Typing into a field:** a box above the keyboard with the field's name, up and down arrows to the previous and next
  text field, and Done. Fields with a length limit count the letters.
- **Something placed:** tap it to pick it. It gets a red frame and can be dragged; the bottom bar becomes Edit (text
  only), Smaller, Bigger, Delete and Done. A signature also has a round handle on its corner to resize it.
- **Signature:** the first time, a full-screen pad with a line to sign above, Clear and Save. After that, a sheet shows
  the saved signature with Add to page, Draw a new one and Delete. Tapping a form's signature field puts the signature
  straight into it.
- **Save:** when the file can be changed where it is, a choice between Save (into the file) and Save a copy; otherwise
  Save a copy, with a line saying why. The copy is named "(filled)" or "(signed)", opens in the reader and joins
  Recent files.

Left out on purpose: sending a form for other people to sign through a company's service, and keeping signatures in
an online account. PageWright's signature stays on the phone. Left out for now: crosses, dots and lines, initials,
dates, and zooming in while filling in.

## Organise pages

Acrobat keeps organising pages and combining files behind its subscription, each as a card in Tools with a crown on
it. Organising shows a grid of page pictures: pick pages to turn, delete or pull out, and drag them into a new order.
Combining joins whole files into one. People switching mostly need exactly that: put a scan in the right order, turn
the page that came out sideways, drop the blank one, send only the pages that matter, or join two PDFs into one.
PageWright does both in one screen.

PageWright's Organise pages, from ⋯ › Organise pages in the reader, free (0.2.0):

- **Top bar:** ✕ on the left (it asks before dropping changes), "Organise pages" with the file's name under it, then
  Undo and Save on the right.
- **Pages** in a grid, as many across as fit, each with its number under it. Pages from a merged file also show that
  file's name.
- **Tap** a page to pick it: it gets a red frame and tick. **Touch and hold**, then drag, to move a page.
- **Bottom bar:** with nothing picked, a line saying how it works, then Merge and Select all. With pages picked,
  "3 pages picked" with Clear, then Rotate, Delete, Extract and Select all, each an icon over its name.
- **Merge** opens Android's file picker and adds the PDF's pages at the end. ⋯ › Merge with another PDF in the reader
  opens Organise pages straight on the picker.
- **Extract** saves the picked pages as a new PDF named after them ("Report (pages 2-4).pdf").
- **Save** makes a new PDF ("Report (edited).pdf", or "(merged)") with Android's Save screen; it opens in the reader.
  The file you opened is never changed, so a mistake can't cost you the original.

Left out for now: adding blank pages, copying a page, crop, and a Tools card that opens the file picker first.

## On the home screen: widget and shortcuts

Acrobat's Home puts **one-tap actions** first: the row of
tool tiles and the Create grid. PageWright brings the same idea to the phone's home screen, its own way:

- **Recent PDFs widget:** PageWright's name, a round red + that opens Android's file picker (like the + button in
  the app), and the recent files, newest first, each with a page mark, its name and "Page 3 of 12" or its type and
  size. Starred files carry a small star. Tap a file to open it where you left off. It follows the phone's light and
  dark mode, can be made bigger or smaller, and refreshes itself whenever Recent files changes. It shows no times,
  so nothing on it goes stale. (0.0.5)
- **Long-press the icon:** "Open a PDF" is always first, followed by the last three files. Each can be dragged out to
  the home screen as its own shortcut. (0.0.5)

## For later versions

- **Bottom bar.** Acrobat has five tabs. PageWright will get a bottom bar when it has more than one place to go:
  Home, Files and Tools. Until then a bar with one tab would only take up room.
- **Files.** Acrobat lists file sources. PageWright can't read the phone's storage by itself (it has no storage
  permission), so it will keep using Android's own picker. If a Files tab comes, it will have rows that open the
  picker in the right place, such as Downloads or Documents.
- **On device tab.** Acrobat lists every PDF on the phone. That needs storage permission, which PageWright won't
  ask for, so the + button and Android's picker do this job.
- **Tools.** When PageWright gets tools, they will be a grid of cards like Acrobat's: icon on a tinted square, bold
  name, one line on what it does, grouped by tabs (Read, Create, Edit, Convert). The first ones planned match
  Acrobat's first two cards:
  - **Fill & sign:** fill in a form and add a signature you draw once. Already in the reader since 0.0.6; the card
    will open the file picker first.
  - **Add comment:** highlight text, draw, and add sticky notes or text comments.

  Every tool will be free, so no crown badges. Compress, to make a file small enough to send, is a good later fit
  for sharing.
- **Choosing several files.** Acrobat's workspace ticks files to pick them. PageWright could let you tick files in
  Recent files to share or remove them together.
- **Tab-row ⋯.** Acrobat puts a ⋮ at the end of the Recent/Starred tabs. PageWright will add one when there is
  something to put in it, such as sorting.

## What people put up with (leave it out)

Acrobat has all of these. PageWright removes them on purpose:

- A full-screen **plan picker** on first launch, with a free-versus-paid table, prices, a saving banner and a
  free-trial button.
- **Surveys** before you can start, such as asking what you use the app for.
- **Sign-in** and an account picture in the top bar. PageWright has no account.
- **Notifications** bell and promotional cards on Home. Home is your files.
- **Cloud upsell:** the company's own cloud storage, banners about limited free access, and shared AI workspaces with
  curated content built around celebrities and brands. Files stay where they are.
- **Paywalled tools** with crown badges: create PDF, organise pages, edit, export, compress, combine, crop, set a
  password. When PageWright gets a tool, it is free.
- A **Subscribe** button in the top bar.
- **AI assistants**, summaries, quizzes, flashcards, mind maps, podcasts, video recaps and "chat with your files".
- Flyer, résumé, greeting and social-post **templates**, background removal, a "powered by" banner and other
  features that aren't about reading PDFs.
- **Ads** of any kind.
- Asking to read **all files** on the phone. PageWright only sees the files you give it, through the file picker,
  "Open with" or Share. It has no permissions at all, not even internet access.

## Versions

- **0.0.2:** open PDFs from the file picker or "Open with"; Recent files with last page and progress; scroll, zoom,
  select and copy text, search; share and file info; password prompt where the phone supports it.
- **0.0.3:** Acrobat-style Home: Recent and Starred tabs, first-page pictures, "PDF · when · size" lines, a ⋯ on every
  file, search over recent files. Reader ⋯ gains Go to page and Add to starred.
- **0.0.4:** fixes from daily use: the last page counts once you reach it, Back returns to the app a file came
  from, nothing hides under the navigation buttons or camera cut-out, times stay current, quicker first-page
  pictures, and clearer TalkBack labels.
- **0.0.5:** widgets and sharing: the Recent PDFs widget, long-press shortcuts, PageWright in Android's share menu,
  and Save a copy.
- **0.0.6:** Fill & sign: fill in form fields, type text and put ticks anywhere on a page, sign with a signature drawn
  once and kept on the phone, and save into the file or as a copy without ever damaging the original.
- **0.1.0:** the first test release, with the same features as 0.0.6: the release APK is signed with Plainwright's
  own key and comes with a SHA-256 checksum, and the store listing is in `fastlane/`. No change to permissions.
- **0.2.0:** Organise pages: merge PDFs, extract pages as a new PDF, and reorder, rotate and delete pages, always
  saved as a new PDF. No change to permissions.
- **0.2.1:** Fill & sign, Organise pages and Merge ask for a protected PDF's password, and what they save is protected
  the same way. No change to permissions.
- **0.3.0:** highlight, draw and notes, next to Text, Tick and Signature, with Undo. The button is called Edit & sign now. No
  change to permissions.
- **0.4.0:** Photos to PDF at the top of Home; Make it smaller, Night mode and Print in ⋮. No change to permissions.
- **0.5.0:** Underline and Strike out next to Highlight; Contents and bookmarks, Add or remove a password and Pages as pictures in
  ⋮; and Make it smaller and Print ask for a protected PDF's password. No change to permissions.
- **Later:** bottom bar with Files and Tools.
