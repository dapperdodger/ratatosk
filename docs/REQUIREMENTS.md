# Ratatosk requirements

Status: **approved by Tim on 2026-12-29**. G1 and N6 were updated the same day after the [Thor tests](thor/spikes.md).

Items marked **[P]** were Claude's proposals, accepted when Tim approved this document. Everything else comes from [BRIEF.md](BRIEF.md) or a decision Tim made.

## 1. Purpose

Ratatosk is an Android app that keeps a game guide open on the AYN Thor's bottom screen while you play on the top screen. In Norse myth, Ratatosk is the squirrel that carries messages up and down the world tree.

It exists because Pixel Guide moved to paid tiers with license checks, for an app built around other people's guides. Ratatosk is free forever and works on the device.

### Key goals

Every feature is judged against these. If a feature conflicts with them, the feature gives way.

1. **Simplicity**
2. **User friendliness**
3. **Performance**

### Promises to users

- No subscription, paid tier, ads or locked features.
- No DRM or license checks.
- No accounts, server, cloud sync, telemetry or AI.
- Saved content works offline.

## 2. Decisions

| Topic | Decision |
|---|---|
| Name | Ratatosk |
| Platform | Native Android, Kotlin, written from scratch |
| License | Open source, GPL. Version 3 or later **[P]** |
| Devices | Designed and tested for the Thor. Other Android 13+ devices are allowed, without promises |
| Price | Free, with a donation link and a link to Tim's other projects |
| First public release | Contains all four stages |
| Finding guides | Type a game name, then hand off to a site's own search |
| Site permission | Release without asking first, and deal with objections if they come |
| Web saving | One page per tap |
| Downloads and updates | APK on GitHub Releases; updates by hand or through Obtainium **[P]** |

## 3. User stories

**Reader**
- As a player, I open Ratatosk and see my last guide exactly where I left it.
- As a player, I add a guide file I already have and find it under its game.
- As a player, I make the text bigger so I can read it at a glance.

**Navigation**
- As a player, I search a guide for a boss or an item and jump to it.
- As a player, I jump to a chapter, even in an old plain-text guide.
- As a player, I bookmark a table I keep going back to.
- As a player, I scroll the guide without disturbing my game.

**Saving from the web**
- As a player, I type a game's name and choose where to look for a guide.
- As a player, I save the page I'm reading so I can use it offline.
- As a player, I save a multi-page guide page by page and read it as one guide.

**Maps**
- As a player, I zoom into a large map without the app slowing down.
- As a player, I circle a chest and write a note, and both are there next time.

## 4. Functional requirements

### General

| ID | Requirement |
|---|---|
| G1 | On a dual-screen device, the app can open and stay on the bottom screen. People choose the bottom screen once in AYN's own setting for the app icon, and the README explains how. |
| G2 | Opening the app returns to the last guide at the last position. With no guide yet, it shows one screen: find a guide, or import a file. |
| G3 | No sign-in, setup wizard or tutorial. |
| G4 | An About screen has the donation link, the link to Tim's other projects, the license and library credits. Links open in the browser. Donating unlocks nothing, and the app never prompts for it. |
| G5 | Error messages say what happened and what to do next. |
| G6 | Deleting a guide or map asks for confirmation. |

### Stage 1: Reader

| ID | Requirement |
|---|---|
| R1 | The library lists games, and each game lists its guides. |
| R2 | Import TXT, HTML and PDF files, and web pages saved by Chrome (MHTML), using Android's file picker. |
| R3 | On import, the app suggests a game and guide name from the file name. Both can be changed then or later. |
| R4 | TXT guides keep their exact layout in a fixed-width font, so ASCII maps and tables line up. Common text encodings are detected. |
| R5 | In TXT guides, wide lines can either scroll sideways or wrap. **[P]** |
| R6 | Imported HTML never runs scripts or loads anything from the internet. |
| R7 | Each guide remembers its own position, including after the app is killed or the device restarts. |
| R8 | Font size is adjustable for TXT and HTML. PDFs zoom instead. |
| R9 | Dark theme is the default, with a light option. **[P]** |
| R10 | Import copies the file into the app, so the original can be moved or deleted. |

### Stage 2: Navigation

| ID | Requirement |
|---|---|
| N1 | Search inside a TXT or HTML guide, ignoring case, with a match count and next/previous. |
| N2 | PDF search works when the PDF contains real text. For scanned PDFs, the app says that it can't be searched. |
| N3 | Table of contents from HTML headings and from a PDF's own outline. |
| N4 | Best-effort chapter detection for TXT guides. If nothing reliable is found, the app says so and doesn't show a poor list. |
| N5 | Add, name, open and delete bookmarks in any guide. |
| N6 | Scroll with the controller when Ratatosk has controller focus. This is a bonus, not something to rely on: while a game is running, its buttons and sticks stay with the game. |
| N7 | Touch scrolling and tapping always work and do not depend on N6. |

### Stage 3: Saving from the web

| ID | Requirement |
|---|---|
| W1 | "Find a guide" takes a game name and offers GameFAQs, Neoseeker, Zelda Dungeon, and a web search limited to the supported sites. VGMaps joins in stage 4. |
| W2 | Choosing a site opens that site's own search, or its game list if it has no search, in the built-in browser. The app does not collect or combine results. |
| W3 | A Save button saves the guide page currently open. It is only enabled on pages the app can recognize as a guide. |
| W4 | One tap saves one page. The app never follows links or fetches further guide pages by itself. |
| W5 | When a page belongs to a guide that is already saved, Save adds it to that guide in reading order, without duplicates. |
| W6 | Images shown in the guide are saved with the page. |
| W7 | A saved guide shows its source address and, where the page gives one, its author. |
| W8 | Each source has its own separate parser. If one breaks, only that source is affected, and the app says the page couldn't be read. |
| W9 | The app does not bypass logins, bot checks or blocks. If a site shows a check, the person completes it or leaves. |
| W10 | A source can be removed in an update without affecting guides already saved. |
| W11 | The app has no feature for sharing or uploading saved guides. |

### Stage 4: Maps

| ID | Requirement |
|---|---|
| M1 | Import PNG, JPEG, GIF and WebP images as maps, stored under a game. Animated GIFs show the first frame. **[P]** |
| M2 | Browse VGMaps in the built-in browser and save the map that is open, one per tap. |
| M3 | Pan and pinch to zoom, including on very large images. |
| M4 | Draw freehand, add circles, and attach text notes. |
| M5 | Drawings and notes are saved with the map and never change the original image. |
| M6 | Undo while drawing, and delete any single mark. **[P]** |
| M7 | A map reopens at the same position and zoom. **[P]** |

## 5. Non-functional requirements

Numbers are starting targets **[P]**, to be adjusted after measuring a release build on a real Thor.

| ID | Requirement |
|---|---|
| Q1 | From a cold start, the last guide is readable within 1 second. |
| Q2 | A 2 MB text guide opens within 1 second. |
| Q3 | Scrolling is smooth, with no visible stutter. |
| Q4 | Search results in a 2 MB text guide appear within half a second. |
| Q5 | Opening a 10,000 × 10,000 pixel map does not crash the app or force a running game to close. |
| Q6 | The APK is under 10 MB. |
| Q7 | No background services, and no network use except in the built-in browser or while saving a page from it. |
| Q8 | The only Android permission is internet access, added in stage 3. |
| Q9 | Common actions while playing (scroll, search, contents, bookmark, resume) take one or two taps. |
| Q10 | Touch targets are at least 48 dp. |
| Q11 | An update installs over the old version and keeps the library, bookmarks and drawings. |
| Q12 | Every dependency is compatible with both GPLv3 and distribution in a closed-source APK. |
| Q13 | No code, names or art from Pixel Guide, WutDo or FAQ Yeah. |

## 6. Acceptance criteria

Each stage ends in an installable APK that has passed GitHub Actions. **Auto** means tested in Actions; **Thor** means checked by hand.

### Pipeline (before any feature)

- **Auto:** every push and pull request runs the build, Android Lint, unit tests and emulator smoke tests.
- **Auto:** a failing check stops the APK from being published.
- **Auto:** every published APK is signed with the same key, which is held in GitHub Actions secrets and never committed.
- **Thor:** a second build installs over the first and keeps its data.

### Stage 1

- **Auto:** the app launches. Importing a TXT, HTML and PDF guide puts each under the right game.
- **Auto:** scroll to a point, kill the app, reopen it: the same guide shows the same place.
- **Auto:** two guides each keep their own position.
- **Auto:** HTML containing a script and a remote image runs nothing and makes no request.
- **Auto:** an empty, damaged or unsupported file shows a clear message and leaves the library unchanged.
- **Thor:** the app opens and stays on the bottom screen while a game runs on top.
- **Thor:** Q1 to Q3 are measured and recorded.

### Stage 2

- **Auto:** search finds every match in a test guide, and next/previous visit them in order.
- **Auto:** chapter detection finds the expected chapters in a set of hand-written guides in different styles, and reports none for a guide without chapters.
- **Auto:** bookmarks survive a restart and open at the right place.
- **Auto:** a scanned PDF shows the "can't be searched" message.
- **Thor:** touch scrolling does not take the controller away from the game, or the limit is documented.
- **Thor:** controller scrolling behaves as spike S2 found.

### Stage 3

- **Auto:** each parser turns its hand-written fixtures into the expected title, author, text and images.
- **Auto:** a page the parser doesn't recognize saves nothing and shows a message.
- **Auto:** saving three pages of one guide produces one guide in order, and saving a page twice does not duplicate it.
- **Auto:** one tap on Save makes no request for any other guide page.
- **Thor:** for each source, find a game, save a guide, switch on airplane mode and read it.

Tests never contact the real sites or contain copies of real guides.

### Stage 4

- **Auto:** drawings, circles and notes survive a restart at the right place on the map.
- **Auto:** the original image file is unchanged after drawing on it.
- **Auto:** a generated 10,000 × 10,000 pixel image opens without running out of memory.
- **Thor:** pan and zoom a very large map while a game runs on top.
- **Thor:** save a map from VGMaps and open it offline.

### Manual checklist for every stage

- [ ] Opens and stays on the bottom screen
- [ ] Touch works without pausing or disturbing the game
- [ ] The game keeps the controller when it should
- [ ] Guide position is kept after sleep, after switching games and after a restart
- [ ] Every web source still loads and saves (stage 3 onward)

## 7. Site terms

Checked on 2026-12-29. GameFAQs, Neoseeker and Zelda Dungeon refused automated page requests, so those rows rely on search summaries of their pages, not a full reading. This is not legal advice.

| Site | What was found | Conflict with this design |
|---|---|---|
| GameFAQs (Fandom) | Fandom's terms restrict robots or "other device" used to extract content, and one version limits use to personal, non-commercial purposes. Which version covers GameFAQs is unconfirmed. | Possible, even with one page per tap |
| Neoseeker | Personal, non-commercial copying is allowed. Automated access needs written permission. | Lower with one page per tap, but not ruled out |
| Zelda Dungeon | Wiki text is under the GNU Free Documentation License. No terms were found for the walkthroughs. | Unknown |
| VGMaps | No terms page found. Its how-to page asks people to contact the map maker for anything beyond personal use. | None found for personal use |

Guide authors also hold rights in their work, and many guides forbid reposting. W7 and W11 exist for that reason.

**Decision:** Tim chose to release without asking the sites for permission. W4, W9 and W10 limit the risk, but do not amount to permission. Before stage 3 is designed, Tim opens each site's terms in a browser so this table can be confirmed.

## 8. Spikes on a real Thor

| ID | Question | Affects |
|---|---|---|
| S1 | How does the app get to the bottom screen and stay there? | G1 |
| S2 | With AYN's focus lock on and off, what controller input reaches the app, and does touching it take focus from the game? | N6, N7 |
| S3 | Does each source load in an Android WebView, and can its pages be saved? | Stage 3 |
| S4 | How much memory do very large maps use while a game is running? | M3, Q5 |

If S3 shows that a site blocks WebView, that source is dropped or becomes file import only. The app will not work around the block.

## 9. Out of scope

- Achievements, PDF manual downloads, CBZ and XLSX files, translation, AI chat
- Detecting the running game, reading the screen, and box art
- Combined search results inside the app
- Automatic saving of multi-page guides, bulk downloads, and any shared guide cache
- Accounts, cloud sync, telemetry, ads and in-app update checks
- Sharing or publishing saved guides
- Layouts designed for phones, tablets or other handhelds
- Library backup and export **[P]**

## 10. Still open

1. **Donation address and projects address:** needed before the public release.

Settled since approval: the package ID is `io.github.dapperdodger.ratatosk`, and the GitHub repo is public from the start.
