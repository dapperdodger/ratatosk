# Project brief: game guide reader for the AYN Thor

## Your task
Produce two documents. **Do not write app code yet.**

1. `docs/REQUIREMENTS.md`: user stories, functional and non-functional requirements, testable acceptance criteria per stage, and an out-of-scope list.
2. `docs/IMPLEMENTATION_PLAN.md`: architecture, data model, library choices with licenses, milestones broken into small tasks, test strategy and risks.

First ask me the open questions below, plus any others that change the design. Then draft the requirements, wait for my approval, and only then write the implementation plan.

## Goal
My own Android app for keeping a game guide open on the AYN Thor's bottom screen while I play on the top screen. It covers the parts of Pixel Guide I care about. The guide reader matters most, and getting guides from the same sources is important. I want to distribute it as an APK.

## Decided
- Native Android, Kotlin. Written from scratch.
- Do not copy code, names or art from Pixel Guide or WutDo (WutDo is AGPL-3.0).
- No server, AI, accounts, cloud sync or telemetry.
- Saved content works offline.
- Every dependency must be compatible with distributing a closed-source APK.

## Stages (all four are in scope)
Each stage must end in an installable APK.

**1. Reader**
- Library organized by game
- Import TXT, HTML and PDF files
- Resume where I left off, per guide
- Adjustable font size, dark theme

**2. Navigation**
- Text search (TXT and HTML; say what is feasible for PDF)
- Table of contents, including best-effort chapter detection for plain-text guides
- Bookmarks
- Controller scrolling

**3. Saving from the web**
- Sources: GameFAQs, Neoseeker, Zelda Dungeon
- Built-in browser with a "save this guide" button, including multi-page guides
- One parser per source, isolated so a site change breaks only that source

**4. Maps**
- Import images, and get maps from VGMaps (the source Pixel Guide uses)
- Pan and zoom large images
- Draw, circle items and add notes, saved with the map

Not in scope: achievements, PDF manual downloads, CBZ/XLSX, translation, AI chat.

## Testing and delivery (via GitHub)
No APK goes on my Thor until it passes basic tests in GitHub Actions.

On every push and pull request:
- Build, Android Lint and unit tests (file import, saved position, search, chapter detection, each site parser)
- A few instrumented smoke tests on an Android emulator: app launches, import a guide, open it, close and reopen at the same place. Add tests for each new stage.
- Parser tests use small hand-written HTML fixtures that mimic each site's structure, never live requests or copies of real guides.

Only if all of those pass:
- Build an APK and publish it where I can download it on the Thor (GitHub pre-release or workflow artifact).
- Sign every build with the same key, kept in GitHub Actions secrets and never committed, so a new build installs over the old one without wiping my library.

The emulator will not prove how the app behaves on the Thor. Give me a short manual checklist per stage: bottom screen, touch, controller and focus, and saving from each source.

Set up this pipeline as the first milestone in the implementation plan, before any features.

## Site rules (check before designing stage 3 or 4)
- GameFAQs terms prohibit unauthorized scraping and automated data gathering.
- Neoseeker terms prohibit automated access without written permission.
- Zelda Dungeon and VGMaps terms have not been checked.

Read the current terms for all four and report what they say. Design saving to be user-initiated, one guide at a time, from a page the user has open. No bulk crawling, shared guide cache or bypassing of bot checks. Following a guide's own pages still counts as automation, so flag where that conflicts with a site's terms and let me decide. None of this design makes it permitted by itself.

## Spikes to run early (verify on a real Thor)
- Running on the bottom screen: how the app gets there and stays there.
- **Controller vs. focus:** AYN has a setting that locks focus to the top screen so the game keeps the buttons. That may mean this app gets no controller input. Find out what controller scrolling can actually do.
- Whether each source loads and can be saved inside an Android WebView.
- Memory use with very large map images.

## Open questions for me
- App name and package ID
- Minimum Android version, and whether it must work on non-Thor devices
- Where to distribute the APK, and how users get updates
- Free, donations or paid
- Open or closed source
- Whether I will ask the sites for permission before a public release
