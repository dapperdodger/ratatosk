# Ratatosk Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development or superpowers:executing-plans to implement this plan task by task. Steps use checkbox (`- [ ]`) syntax for tracking.

Status: **approved by Tim on 2026-12-29**, built in one session with an independent review per milestone

**Goal:** Build a light, free Android guide reader for the AYN Thor's bottom screen, in four stages that each end in an installable, tested APK.

**Architecture:** One Android app module in Kotlin with Jetpack Compose. Text guides, PDFs and maps are drawn natively. HTML guides are cleaned on import and shown in a web view with scripts and network access off. Content is stored as files, with a small Room database for the library, positions, chapters, bookmarks and map marks.

**Tech stack:** Kotlin, Jetpack Compose, Room, DataStore, jsoup, PdfRenderer (built into Android), PdfBox-Android, Telephoto, GitHub Actions.

**Spec:** [REQUIREMENTS.md](REQUIREMENTS.md). IDs such as R4 and Q6 refer to it.

## Global constraints

- Android 13 (`minSdk 33`) or later. Designed for the Thor; no layouts for other devices.
- GPL-3.0-or-later. Everything inside the APK must suit both GPLv3 and a closed-source APK, so: Apache-2.0, MIT or BSD for libraries, and SIL OFL for the font. Test-only tools may use other open-source licenses.
- No code, names or art from Pixel Guide, WutDo or FAQ Yeah.
- No accounts, telemetry, ads, AI, background services, box art, game detection or in-app update checks.
- No permission before stage 3. From stage 3, `INTERNET` only.
- The network is used only by the built-in browser and by a save the person tapped.
- One tap saves one page. Never follow guide links, never work around a bot check or block.
- Tests never contact real sites. Fixtures are written by hand and contain no real guide text.
- APK under 10 MB. Touch targets at least 48 dp. Dark theme by default.
- All text shown to people lives in `res/values/strings.xml`. Errors say what happened and what to do next.
- Commit locally after each task. Pushing, changing GitHub settings and publishing need Tim's go-ahead.

## Review focus

Inputs the requirements don't mention but people will hit. Each has a test in the task shown.

1. **The same file is imported twice:** open the existing guide and say so; don't add a copy. (Task 1.3)
2. **A text file with no line breaks:** it still opens and scrolls quickly. (Task 1.4)
3. **Font size or wrap changes mid-guide:** the same passage stays on screen. (Tasks 1.4, 1.5)
4. **Storage fills up, or the app is killed, during an import or save:** no half-saved guide appears. (Task 1.3)
5. **The app is killed while someone is drawing on a map:** every finished mark is still there. (Task 4.4)

---

## 1. Needed from Tim

| When | What | Suggestion |
|---|---|---|
| Decided | Package ID. It can't change after the first install without losing the library | `io.github.dapperdodger.ratatosk` |
| Decided | Repo is public from the start | |
| Task 0.3 | Create the signing key and keep a backup outside GitHub. If it is lost, updates can't install over old versions | Commands are in the task |
| Task 0.4 | About an hour with the Thor for spikes S1, S2 and S4 | |
| Before task 3.1 | Open the GameFAQs, Neoseeker and Zelda Dungeon terms in a browser and paste them in | |
| Before release | Donation and projects addresses | |

## 2. Architecture

### Files

Everything is under `app/src/main/java/app/ratatosk/`. The code namespace is `app.ratatosk`; the package ID is set separately, in one line of `app/build.gradle.kts`.

| Path | Responsibility |
|---|---|
| `MainActivity.kt`, `ui/Nav.kt`, `ui/Theme.kt` | App entry, screens, colors and type |
| `data/Db.kt`, `data/Entities.kt`, `data/Daos.kt` | Room database |
| `data/Library.kt` | The only way to add, rename, move or delete guides and maps |
| `data/FileStore.kt` | Staging folder, atomic moves, clean-up |
| `data/Settings.kt` | Font size, theme, wrap, last opened item |
| `importing/Importer.kt`, `importing/NameGuess.kt`, `importing/FileKind.kt` | File import |
| `reader/Place.kt`, `reader/ReaderScreen.kt` | Shared reader frame, position saving |
| `reader/txt/TxtDocument.kt`, `reader/txt/TxtView.kt` | Text guides |
| `reader/html/HtmlCleaner.kt`, `reader/html/HtmlView.kt` | HTML guides |
| `reader/pdf/PdfPages.kt`, `reader/pdf/PdfView.kt`, `reader/pdf/PdfText.kt` | PDFs |
| `navigate/Search.kt`, `navigate/ChapterDetector.kt`, `navigate/Chapters.kt` | Search and contents |
| `navigate/PadScroll.kt` | Controller scrolling |
| `web/FindScreen.kt`, `web/BrowserScreen.kt`, `web/PageSaver.kt` | Finding and saving guides |
| `web/source/Source.kt`, `GameFaqs.kt`, `Neoseeker.kt`, `ZeldaDungeon.kt`, `VgMaps.kt` | One file per site |
| `maps/MapScreen.kt`, `maps/MapImage.kt`, `maps/Marks.kt` | Map viewer and drawing |
| `about/AboutScreen.kt` | Links, license, credits |

Unit tests mirror these paths in `app/src/test/`, emulator tests in `app/src/androidTest/`. Fixtures are in `app/src/test/resources/`.

### How each format works

| Format | Shown with | Position | Search | Contents |
|---|---|---|---|---|
| TXT | Compose lazy list, one item per line | Line and offset | Over the lines | `ChapterDetector` |
| HTML | Web view, no scripts, no network | Part and share of its height | Over extracted text, then the web view's own find to highlight | Headings, given IDs on import |
| PDF | `PdfRenderer` pages in a lazy list | Page and offset | Over text extracted by PdfBox-Android; jumps to the page | The PDF's outline |
| Map | Telephoto, loading only visible tiles | Center and zoom | None | None |

**Why not Google's Jetpack PDF library:** on 2026-12-29 it was still `1.0.0-beta01`, needed a certain system update level on Android 13, and documented no way to read a PDF's outline (N3). `PdfRenderer` is part of every Android 13 device.

**HTML safety (R6):** the page is cleaned with a jsoup allowlist on import, so scripts, forms, frames and remote addresses never reach storage. The web view also has JavaScript off and `blockNetworkLoads` on, serves files only from that guide's folder, and sends a strict content security policy. Any one of these would be enough; the others are there in case one fails.

**The browser is separate:** it needs JavaScript for the sites to work, but has no bridge into the app. When Save is tapped, the app reads the open page's HTML once and hands it to that site's parser. Parsers are plain Kotlin, so they can be tested without a device.

### Data model

```kotlin
enum class Kind { TXT, HTML, PDF }
enum class TextState { PENDING, READY, NONE }        // NONE = a scan with no text
enum class MarkKind { STROKE, CIRCLE, NOTE }

/** A spot in a guide. TXT: unit = line. PDF: unit = page. HTML: unit = 0. offset is 0f..1f within the unit. */
data class Place(val part: Int = 0, val unit: Int = 0, val offset: Float = 0f)

@Entity class Game(id: Long, name: String)                                     // unique, ignoring case
@Entity class Guide(id: Long, gameId: Long, title: String, kind: Kind, textState: TextState,
    sourceId: String?, sourceKey: String?, sourceUrl: String?, author: String?,
    addedAt: Long, @Embedded place: Place)                                     // unique (sourceId, sourceKey)
@Entity class GuidePart(id: Long, guideId: Long, position: Int, title: String?,
    pageKey: String?, file: String, sha256: String)                            // unique (guideId, pageKey)
@Entity class Chapter(id: Long, guideId: Long, title: String, level: Int, anchor: String?, @Embedded place: Place)
@Entity class Bookmark(id: Long, guideId: Long, name: String, createdAt: Long, @Embedded place: Place)
@Entity class GameMap(id: Long, gameId: Long, title: String, file: String, shown: String,
    width: Int, height: Int, sha256: String, sourceUrl: String?, author: String?,
    centerX: Float, centerY: Float, zoom: Float)                               // zoom 0 = fit to screen
@Entity class Mark(id: Long, mapId: Long, kind: MarkKind, points: String, text: String?, color: Int, createdAt: Long)
```

- Deleting a game, guide or map deletes its rows by cascade, then its folder.
- `Mark.points` is a JSON list of `x,y` pairs in image pixels, so marks don't move when zooming.
- Files live in `filesDir/guides/<id>/` and `filesDir/maps/<id>/`. Imports are built in `filesDir/staging/`, moved into place, and only then added to the database. Leftovers are cleared at launch.
- Room schemas are exported and committed. Every schema change from task 1.1 onward needs a migration and a migration test (Q11).
- Android's cloud backup is off (`allowBackup=false`, with transfer rules that exclude cloud backup), because it would copy guides to Google.

### Libraries

Versions are the latest stable on 2026-12-29. Pin them in `gradle/libs.versions.toml`.

| Library | Version | License | Used for |
|---|---|---|---|
| Android Gradle Plugin | 9.5.3 | Apache-2.0 | Build |
| Kotlin / KSP | 2.5.0 / 2.3.16 | Apache-2.0 | Language, Room code generation |
| Compose BOM | 2026.12.00 | Apache-2.0 | Interface |
| Activity Compose | 1.13.1 | Apache-2.0 | App entry, file picker |
| Lifecycle ViewModel Compose | 2.11.1 | Apache-2.0 | Screen state |
| Room | 2.8.5 | Apache-2.0 | Database |
| DataStore Preferences | 1.3.0 | Apache-2.0 | Settings |
| AndroidX WebKit | 1.18.0 | Apache-2.0 | Serving HTML guides from storage |
| jsoup | 1.24.1 | MIT | Cleaning HTML, site parsers |
| PdfBox-Android | 2.0.27.0 | Apache-2.0 | PDF text and outline |
| Telephoto sub-sampling | 0.19.0 | Apache-2.0 | Large maps |
| JUnit 4, Robolectric 4.18.1, AndroidX Test | | EPL-1.0, MIT, Apache-2.0 | Tests only, not in the APK |

Task 0.1 confirms that this set builds together, and that each license matches its published notice. If versions clash, step back to the newest set that works and record it here.

## 3. Working rules

**Each task** follows the same steps: write the listed tests, run them and see them fail, implement, run them and see them pass, commit. The checkboxes below name only what is specific to the task.

| Check | Command |
|---|---|
| Unit tests | `./gradlew testDebugUnitTest` |
| Lint | `./gradlew lintDebug` |
| Emulator tests | `./gradlew connectedDebugAndroidTest` (API 33 emulator) |
| Release build | `./gradlew assembleRelease` |

**Test layers**

- **Unit** (most tests): parsing, cleaning, search, chapters, naming, parsers. Robolectric covers Room and file handling.
- **Emulator:** launching, importing, reopening at the same place, web view safety, drawing.
- **Thor, by hand:** the bottom screen, controller, focus, speed, and real sites. Results go in `docs/thor/<stage>.md`.

---

## Milestone 0: Pipeline and spikes

### Task 0.1: Empty app that builds

**Files:** `settings.gradle.kts`, `build.gradle.kts`, `gradle/libs.versions.toml`, `gradlew` and wrapper, `app/build.gradle.kts`, `AndroidManifest.xml`, `MainActivity.kt`, `ui/Theme.kt`, `LICENSE`, `README.md`, `.gitignore`

**Produces:** an app named Ratatosk that shows an empty dark screen, and the build commands in section 3.

- [x] Test `LaunchTest.launches`: `MainActivity` reaches `RESUMED`.
- [x] Test `ManifestTest.asksForNoPermissions`: the installed package requests nothing except AndroidX's own `DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION`.
- [x] Set `minSdk 33`, `targetSdk 36`, `compileSdk 37.1` (needed by Compose 2026.12.00), `versionCode` from `GITHUB_RUN_NUMBER` (default 1), R8 shrinking on for release, `allowBackup=false`.
- [x] Release signing reads `RATATOSK_KEYSTORE`, `RATATOSK_KEYSTORE_PASSWORD` and `RATATOSK_KEY_PASSWORD` from the environment. If they are missing, the release build is unsigned; it never falls back to the debug key.
- [x] `.gitignore` covers `*.jks`, `*.keystore`, `*.p12`, `local.properties` and build folders.
- [x] Add jsoup, PdfBox-Android and Telephoto, call each once from a debug screen, run `assembleRelease` and record the APK size here. Leave out PdfBox's Bouncy Castle dependencies; password-protected PDFs are refused (task 1.6). **If the APK is over 8 MB, stop and tell Tim**, since that leaves little room under Q6. *Result, 2026-12-29: 1.2 MB empty, 3.6 MB with all three. R8 needs `-dontwarn org.bouncycastle.**` and `-dontwarn com.gemalto.jp2.**` once PdfBox-Android is added.*

### Task 0.2: Checks on every push and pull request

**Files:** `.github/workflows/build.yml`

- [x] Job `check`: JDK 17, then `assembleDebug lintDebug testDebugUnitTest`.
- [x] Job `emulator`: API 33, x86_64, KVM on, then `connectedDebugAndroidTest`.
- [x] Default workflow permission is `contents: read`. Third-party actions are pinned to a commit.
- [x] Prove the gate: on a branch, add a failing test, push, and confirm the run is red. Remove it and confirm it turns green.

### Task 0.3: Signed test builds

**Files:** `.github/workflows/build.yml`, `docs/RELEASING.md`

- [x] Tim creates the key and types the password when asked. It is never written into chat or a file in the repo. The command is in `docs/RELEASING.md`.

- [x] Tim stores the keystore (base64) and passwords as GitHub Actions secrets, using the steps in `docs/RELEASING.md`, and backs up the file somewhere other than GitHub.
- [x] Job `publish`: needs `check` and `emulator`, runs only on pushes to `main`, has `contents: write`. It builds the release APK, verifies its signature with `apksigner`, and fails if the APK is over 10 MB.
- [x] Before publishing, install the release APK on an emulator, launch it, and fail if the process isn't running after 10 seconds. This catches faults that only R8 shrinking causes.
- [x] From the second build on, install the previous published APK first and then the new one over it. Fail if the install is refused.
- [x] Publish as a GitHub pre-release tagged `build-<run number>`, titled "Test build".
- [ ] **Thor:** install build 1, then build 2 over it.

### Task 0.4: Spikes on the Thor

Throwaway code on `spike/*` branches, never merged. Findings go in `docs/thor/spikes.md`.

- [x] **S1, bottom screen.** Try in this order, and stop at the first that survives sleep, starting a game and reopening the app: (a) AYN's own setting for which screen an app opens on; (b) `ActivityOptions.setLaunchDisplayId`. Record display IDs, sizes and the density of each screen.
- [x] **S2, controller and focus.** With AYN's focus lock on and off, and with the window normal and set to `FLAG_NOT_FOCUSABLE`: log which buttons reach the app, whether touching the app pauses or takes the controller from the game, and whether the keyboard can still open for search.
- [x] **S4, large maps.** Show generated 10,000 × 10,000 PNG and JPEG files with Telephoto while a demanding game runs. Record memory use and whether the game survives. Also confirm that Telephoto can open a local file, restore zoom and center, and convert between image and screen coordinates. If any is missing, try ZoomImage and check its license.
- [x] Update G1, N6 and Q5 in the requirements if the results change them, and get Tim's agreement before milestone 1.

S3 (sites in a web view) runs at the start of milestone 3.

---

## Milestone 1: Reader

### Task 1.1: Database and library

**Files:** `data/Entities.kt`, `data/Daos.kt`, `data/Db.kt`, `data/FileStore.kt`, `data/Library.kt`

**Produces:**

```kotlin
class NewPart(val title: String?, val pageKey: String?, val staged: File, val sha256: String)
class NewGuide(val game: String, val title: String, val kind: Kind, val parts: List<NewPart>, val chapters: List<Chapter>,
    val sourceId: String? = null, val sourceKey: String? = null, val sourceUrl: String? = null, val author: String? = null)

class Library(db: Db, files: FileStore) {
    fun games(): Flow<List<GameWithItems>>                   // games A to Z, guides by title
    suspend fun add(guide: NewGuide): Long
    suspend fun findByHash(sha256: String): Guide?
    suspend fun rename(guideId: Long, game: String, title: String)
    suspend fun delete(guideId: Long)
    suspend fun savePlace(guideId: Long, place: Place)
}
class FileStore(root: File) {
    fun stage(): File                                        // a new empty folder in staging/
    fun commit(staged: File, target: String)                 // atomic move
    fun cleanUp(knownFolders: Set<String>)                   // clears staging and folders no row points to
}
```

- [x] Tests: `addingToExistingGameIgnoresCase` ("zelda" joins "Zelda"); `deletingLastGuideRemovesGame`; `deleteRemovesFolder`; `failedMoveLeavesNoRow`; `cleanUpRemovesOrphansOnly`; `placesAreKeptPerGuide`.
- [x] Export schema version 1 and commit it.

### Task 1.2: Library, start screen and settings

**Files:** `ui/Nav.kt`, `ui/LibraryScreen.kt`, `ui/StartScreen.kt`, `data/Settings.kt`, `about/AboutScreen.kt`

**Produces:** `Settings` with `fontSp: Int` (default 13, so 80 columns fit the Thor's bottom screen, range 8 to 32), `dark: Boolean` (default true), `wrap: Boolean` (default false), `lastOpened: String?` (`guide:<id>`, and from stage 4 `map:<id>`).

- [x] Launch opens the last guide. With none, or if it was deleted, open the start screen if the library is empty, otherwise the library.
- [x] The start screen has one button, **Import a file**. **Find a guide** joins it in stage 3.
- [x] Long-pressing a guide offers Rename and Delete. Delete asks "Delete *title*? Your bookmarks in it will be deleted too."
- [x] The About screen shows the version, license and credits. The two links stay hidden while their addresses are empty.
- [x] Emulator tests: `emptyLibraryShowsStart`; `deleteAsksFirst`; `everyButtonIsAtLeast48dp`.

### Task 1.3: Import

**Files:** `importing/FileKind.kt`, `importing/NameGuess.kt`, `importing/Importer.kt`, `ui/ImportDialog.kt`

**Produces:**

```kotlin
fun fileKind(name: String, head: ByteArray): Kind?           // content first, extension second
fun guessNames(fileName: String): Pair<String, String>       // game, guide title
sealed interface ImportResult {
    class Ready(val guide: NewGuide) : ImportResult          // shown in the dialog, then Library.add
    class AlreadyHere(val guideId: Long) : ImportResult
    class Failed(val message: Int) : ImportResult            // a string resource
}
class Importer { suspend fun read(uri: Uri): ImportResult }
```

- [x] `fileKind` tests: `%PDF-` is PDF whatever the extension; `<!doctype html` or `<html` is HTML; readable text is TXT; a PNG renamed `.txt` is null.
- [x] `guessNames` tests: `"Chrono Trigger - Walkthrough.txt"` gives ("Chrono Trigger", "Walkthrough"); `"chrono_trigger_faq.txt"` gives ("chrono trigger", "faq"); `"guide.pdf"` gives ("", "guide"), and the dialog then requires a game name.
- [x] `Importer` tests: empty, unsupported and unreadable files each give their own message and leave the library unchanged; the same bytes twice give `AlreadyHere`; an `IOException` halfway leaves staging empty and adds no row.
- [x] The dialog offers existing games as suggestions while typing.
- [x] Emulator test: `importsEachKindUnderItsGame`, using a test content provider.

### Task 1.4: Text guides

**Files:** `reader/Place.kt`, `reader/ReaderScreen.kt`, `reader/txt/TxtDocument.kt`, `reader/txt/TxtView.kt`

**Produces:**

```kotlin
class TxtDocument(val lines: List<String>) {
    val widest: Int
    companion object { fun decode(bytes: ByteArray): TxtDocument }
}
@Composable fun TxtView(doc: TxtDocument, state: TxtState, fontSp: Int, wrap: Boolean)
```

- [x] `decode` tries a byte order mark, then strict UTF-8, then Windows-1252. Tabs become spaces to the next multiple of 8. Tests cover each encoding, CRLF, lone CR, and tabs.
- [x] Test `splitsVeryLongLines`: 2 MB with no line breaks becomes lines of at most 1,000 characters, split at spaces where possible, and no text is lost.
- [x] Fixed-width font bundled with the app, chosen so box-drawing characters line up (SIL Open Font License; add it to the credits). With wrap off, the whole guide scrolls sideways together.
- [x] `ReaderScreen` saves the place 500 ms after scrolling stops and when the app is paused.
- [x] Emulator tests: `reopensTheLastGuideAtTheSamePlace`; `twoGuidesKeepTheirOwnPlace`; `fontChangeKeepsTopLine`; `wrapChangeKeepsTopLine`.

### Task 1.5: HTML guides

**Files:** `reader/html/HtmlCleaner.kt`, `reader/html/HtmlView.kt`

**Produces:**

```kotlin
class CleanHtml(val body: String, val text: String, val headings: List<Heading>)
class Heading(val id: String, val title: String, val level: Int)
object HtmlCleaner { fun clean(html: String, images: Map<String, String> = emptyMap()): CleanHtml }  // address to local file name
```

- [ ] The allowlist keeps headings, paragraphs, lists, tables, `pre`, emphasis, line breaks and images. Images not in `images` become their alt text. Links become plain text, except links within the page.
- [ ] Headings h1 to h4 get the IDs `r-1`, `r-2` and so on.
- [ ] Unit tests: `removesScriptsFormsAndFrames`; `removesEventAttributesAndStyles`; `removesRemoteAddresses`; `keepsTablesAndPre`; `numbersHeadings`.
- [ ] Web view settings: JavaScript off, `blockNetworkLoads` on, file and content access off. Pages come from `WebViewAssetLoader`, limited to this guide's folder, with the policy `default-src 'none'; img-src 'self'; style-src 'self'`. All navigation is refused. If `blockNetworkLoads` turns out to stop the loader too, leave it off and answer every other request with 403 in `shouldInterceptRequest`.
- [ ] Font size uses `textZoom`. The place is the share of the content's height, restored once layout has settled.
- [ ] Emulator tests: `scriptDoesNotRunAndNothingIsRequested`, which loads a hostile page **without** the cleaner and points at a local test server that must receive nothing; `reopensAtSamePlace`; `fontChangeKeepsPlace` (within 3% of the height).

### Task 1.6: PDF guides

**Files:** `reader/pdf/PdfPages.kt`, `reader/pdf/PdfView.kt`

**Produces:** `class PdfPages(file: File) : Closeable { val count: Int; fun size(page: Int): Size; suspend fun render(page: Int, widthPx: Int): Bitmap }`

- [ ] `PdfRenderer` opens one page at a time, so `render` runs under a mutex on a background thread. Keep at most 3 rendered pages, and no side over 4,096 pixels.
- [ ] Pinch to zoom, re-rendering sharply when the gesture ends.
- [ ] Password-protected and damaged files are refused on import, each with its own message.
- [ ] Emulator tests: `rendersFixturePdf`; `reopensAtSamePage`; `refusesProtectedPdf`; `refusesDamagedPdf`. Test PDFs are generated, not downloaded.

### Task 1.7: Bottom screen, speed and stage 1 build

**Files:** `ui/Screens.kt` (only if S1 needs it), `docs/thor/stage1.md`

- [ ] S1 found that AYN's setting is enough. Add no code; put the steps in the README.
- [ ] Emulator test `opensTwoMegabyteGuide`: the first line is visible within 5 seconds. This is generous because emulators are slow; it only catches serious slowdowns.
- [ ] **Thor:** the manual checklist, then Q1 to Q3 with a release build. If Q1 is missed, add a baseline profile and measure again.

---

## Milestone 2: Navigation

### Task 2.1: Search

**Files:** `navigate/Search.kt`, `navigate/SearchBar.kt`

**Produces:**

```kotlin
class Hit(val place: Place, val nthInPart: Int, val snippet: String)
suspend fun search(parts: Sequence<List<String>>, query: String): List<Hit>  // each part as its units
```

- [ ] Matching ignores case, treats the query as plain text, and needs at least 2 characters. Typing cancels the previous search.
- [ ] Unit tests: `findsAllMatchesInOrder`; `ignoresCase`; `treatsSymbolsAsText` for `"[x]*"`; `noMatches`; `searchesAcrossParts`; `twoMegabytesUnderHalfASecond`.
- [ ] The bar shows "3 of 41" with previous and next. TXT highlights in the list. HTML opens the right part, then uses `findAllAsync` and steps to `nthInPart`. PDF jumps to the page.
- [ ] Emulator tests: next and previous visit every match in order, in TXT and HTML.

### Task 2.2: PDF text and outline

**Files:** `reader/pdf/PdfText.kt`

**Produces:** `object PdfText { suspend fun extract(pdf: File, out: File): Extracted }` and `class Extracted(val state: TextState, val outline: List<Chapter>)`

- [ ] Runs in the app after import, not in a service, using temporary files rather than memory. One text file per page. If interrupted, it starts again the next time the guide is opened.
- [ ] A PDF with fewer than 20 letters in total is `NONE`, and search says "This PDF is made of pictures, so it can't be searched." While `PENDING`, search says that it is still being prepared.
- [ ] Tests: `readsTextPerPage`; `readsNestedOutline`; `scanIsNone`; `resumesAfterInterruption`.

### Task 2.3: Chapters

**Files:** `navigate/ChapterDetector.kt`, `navigate/Chapters.kt`, `navigate/ContentsSheet.kt`

**Produces:** `object ChapterDetector { fun detect(lines: List<String>): List<Chapter> }`

Try these in order, and use the first that passes the reliability check:

1. **Search codes.** A short code in brackets, such as `[WLK1]` or `(ABC2)`, that appears in a contents list and again later. The last appearance is the chapter; the title comes from the contents list.
2. **Numbered headings.** A line starting with `1.`, `1.2`, `IV.` or `Chapter 3`, at most 70 characters long, that either touches a rule line or also appears in a contents list.
3. **Ruled headings.** A line of at most 70 characters with a rule line below it. A rule line is at least 4 of `- = * _ ~ #` and nothing else but spaces.

**Reliable** means at least 3 chapters, a median of at least 5 lines between them, and no more than one per 15 lines overall. If none passes, return an empty list.

- [ ] Hand-written fixtures in `txt/`: `codes.txt`, `numbered.txt`, `roman.txt`, `ruled.txt`, `no_chapters.txt`, `tables_only.txt` (stat tables with rules, must give none). One test each, checking titles and line numbers.
- [ ] HTML uses `CleanHtml.headings`; PDF uses the outline. Guides with several parts list each part, with its headings below.
- [ ] With no chapters, the sheet says "No chapters found in this guide. Try search, or add bookmarks."
- [ ] Guides imported during stage 1 get their chapters the first time they are opened.

### Task 2.4: Bookmarks

**Files:** `navigate/Bookmarks.kt`, additions to `ContentsSheet.kt`

- [ ] One tap adds a bookmark here, named after the current chapter or the line at the top of the screen. The name can be changed afterwards.
- [ ] Bookmarks share the contents sheet, so there is one place to jump from.
- [ ] Emulator test: `bookmarkSurvivesRestartAndOpensInPlace`, for TXT, HTML and PDF.

### Task 2.5: Controller scrolling and stage 2 build

**Files:** `navigate/PadScroll.kt`, `docs/thor/stage2.md`

- [ ] Limit this to what S2 found possible. When the app has focus: stick and D-pad up/down scroll, L1 and R1 go to the previous and next chapter, and B goes back.
- [ ] Keep the window normal. S2 found that touching it doesn't take the game's controls, and that a non-focusable window can't open the keyboard. On the Thor, check that the keyboard opens for search, and whether any controller input arrives with focus lock off. If none does, drop controller scrolling.
- [ ] Unit test `stickDeadZone`: values under 0.2 do nothing. Emulator test `dpadScrolls`.
- [ ] **Thor:** the manual checklist, both ways round with AYN's focus lock.

---

## Milestone 3: Saving from the web

### Task 3.1: Site check (S3)

- [ ] Tim supplies the terms for GameFAQs, Neoseeker and Zelda Dungeon. Update section 7 of the requirements. **If any wording rules out saving one page per tap, stop and let Tim decide.**
- [ ] On the Thor, a throwaway build opens each site in a web view. Record whether it loads, whether a check appears and can be completed by hand, the site's search address, how guide pages are addressed, and how pages of one guide are numbered.
- [ ] Record whether guide images can be fetched by a plain request that identifies itself as Ratatosk. If a site refuses, its images become placeholders. The app will not pose as another browser.
- [ ] Any site that blocks the web view is dropped. Tell Tim which.

### Task 3.2: Sources and parsers

**Files:** `web/source/Source.kt`, `GameFaqs.kt`, `Neoseeker.kt`, `ZeldaDungeon.kt`, fixtures in `sites/<source>/`

**Produces:**

```kotlin
interface Source {
    val id: String
    val name: String
    fun searchUrl(game: String): String
    fun isGuidePage(url: String): Boolean                    // address only, so it costs nothing
    fun parse(url: String, html: String): ParsedPage?        // null = not recognized
}
class ParsedPage(val guideKey: String, val pageKey: String, val position: Int?, val game: String, val guideTitle: String,
    val pageTitle: String?, val author: String?, val kind: Kind, val content: String, val images: List<String>)
object Sources { val all: List<Source>; fun forUrl(url: String): Source? }
```

- [ ] One commit per source. Address patterns and selectors come from the notes in task 3.1.
- [ ] Each source has fixtures for a single-page guide, the first and a middle page of a longer guide, a game's list of guides, a bot check page, and a page with its main container renamed. The first three check every `ParsedPage` field; the last three return null.
- [ ] Test `oneBrokenSourceDoesNotAffectOthers`: a source that throws is reported as unreadable, and the others still parse.
- [ ] Test `removedSourceKeepsSavedGuides`: a guide whose `sourceId` no longer exists still opens.
- [ ] `position` is the page's place in the guide where the site shows it. Otherwise it is null, and the page goes last.

### Task 3.3: Find a guide

**Files:** `web/FindScreen.kt`

- [ ] One text box and one button per source, plus **Web search**, which opens DuckDuckGo with the name, "guide" and a `site:` filter for the supported sites. Check on the Thor that the filter works.
- [ ] Opening it from a game in the library fills in the name.
- [ ] Tests: `buildsSearchAddresses` for each source, including names with `&`, `é` and quotes; `emptyNameDisablesButtons`.

### Task 3.4: Browser

**Files:** `web/BrowserScreen.kt`, `AndroidManifest.xml`

- [ ] Add the `INTERNET` permission and update `ManifestTest`.
- [ ] JavaScript on; no bridge into the app; file and content access off; only `http` and `https` addresses. Back, forward, reload, address shown, Save.
- [ ] Save is enabled only when `Sources.forUrl(url)?.isGuidePage(url)` is true. Otherwise it is grayed out, and tapping it says "Open a guide page to save it."
- [ ] Emulator tests, against a local test server: `saveFollowsPageType`; `refusesOtherAddressTypes`.

### Task 3.5: Save a page

**Files:** `web/PageSaver.kt`

**Produces:**

```kotlin
sealed interface SaveResult {
    class NewGuideSaved(val guideId: Long) : SaveResult
    class PageAdded(val guideId: Long, val pages: Int) : SaveResult
    class PageUpdated(val guideId: Long) : SaveResult
    class NotSaved(val message: Int) : SaveResult
}
class PageSaver { suspend fun save(url: String, html: String): SaveResult }
```

- [ ] Reads the open page's HTML once, parses it, cleans HTML with `HtmlCleaner`, and fetches only the images listed in that page. Limits: 200 images, 8 MB each, 50 MB in total. A missing image never fails the save.
- [ ] A page with the same `guideKey` joins the saved guide, sorted by `position`. The same `pageKey` replaces the old copy. The reading position stays on the same page when others are added before it.
- [ ] Save shows progress and ignores further taps until it finishes.
- [ ] Afterwards: "Saved. This guide has 3 pages so far." No link to the next page is opened or fetched.
- [ ] The guide's details show its author and a link to the source page.
- [ ] Tests: `threePagesBecomeOneGuideInOrder`, saved in the order 2, 1, 3; `savingTwiceDoesNotDuplicate`; `placeSurvivesEarlierPageAdded`; `requestsOnlyThisPagesImages`, against a test server that records every request; `unrecognizedPageSavesNothing`; `killedMidSaveLeavesNothing`.

### Task 3.6: Stage 3 build

- [ ] **Thor:** the manual checklist, plus finding, saving and reading a guide offline from each remaining source. Results go in `docs/thor/stage3.md`.
- [ ] Measure Q6 again.

---

## Milestone 4: Maps

### Task 4.1: Map storage and import

**Files:** `data/Entities.kt`, `data/Db.kt` (new version with migration), `importing/Importer.kt`, `maps/MapImage.kt`

- [ ] Add `GameMap` and `Mark` in a new schema version. Test `migrationKeepsLibraryAndBookmarks`.
- [ ] Accept PNG, JPEG, WebP and GIF, recognized by content. `file` is always the untouched original; `shown` is what the viewer opens. They differ only for GIFs, whose first frame is stored as PNG because Android can't load GIFs in tiles.
- [ ] Tests: `importsEachImageType`; `gifUsesFirstFrame`; `sameImageTwiceOpensExisting`; `damagedImageIsRefused`.

### Task 4.2: Map viewer

**Files:** `maps/MapScreen.kt`

- [ ] Telephoto with tiled loading, or the replacement chosen in S4. Pan, pinch, double-tap to zoom, and a Fit button.
- [ ] Center and zoom are saved like a reading position. Maps appear under their game in the library and can be the last opened item.
- [ ] Emulator tests: `opensTenThousandSquareImage`, generated during the test, which fails on an out-of-memory error; `reopensAtSameView`.

### Task 4.3: VGMaps

**Files:** `web/source/VgMaps.kt`, `web/FindScreen.kt`, `res/xml/network_security_config.xml`

- [ ] Save is enabled when the open address is an image on VGMaps. One tap fetches that image once.
- [ ] Unencrypted `http` is allowed for `vgmaps.com` only, and only if task 3.1 shows that it is needed.
- [ ] The map's details link to its source page and show the map maker, where the page gives one.
- [ ] Tests: address recognition; `requestsOneImageOnly`; `rejectsFilesOver100MB`.

### Task 4.4: Drawing and notes

**Files:** `maps/Marks.kt`, additions to `MapScreen.kt`

**Produces:** `suspend fun add(mark: Mark): Long`, `suspend fun delete(markId: Long)`, `fun marks(mapId: Long): Flow<List<Mark>>`

- [ ] Tools: Move (default), Draw, Circle, Note and Undo. Two fingers always pan and zoom, whichever tool is active. Four colors.
- [ ] Every mark is saved as soon as the finger lifts. Undo removes the newest mark made since the map was opened.
- [ ] In Move, tapping a mark selects it and offers Delete, plus Edit for notes. The tap target is at least 48 dp, whatever the zoom.
- [ ] Unit tests: `pointsRoundTrip`; `hitTestAtDifferentZooms`.
- [ ] Emulator tests: `marksSurviveKill` and stay at the same image coordinates; `originalFileIsUnchanged`, comparing SHA-256 before and after.

### Task 4.5: Stage 4 build and first public release

- [ ] **Thor:** the manual checklist, Q5 with a game running, and a map saved from VGMaps and opened offline. Results go in `docs/thor/stage4.md`.
- [ ] Fill in the donation and projects addresses. Review the credits against the final dependency list.
- [ ] README: what the app does, install steps, Obtainium, putting it on the bottom screen, that saving from sites is for personal use, and how a site owner can object.
- [ ] Run a full code review and a search of the git history for secrets.
- [ ] With Tim's go-ahead: publish version 1.0 as a full release.

---

## 4. Risks

| Risk | Effect | Response |
|---|---|---|
| A site blocks the web view | That source can't be saved | S3 finds out before any parser is written. Drop it; file import still works |
| A site changes its layout | Saving from it breaks | Separate parsers and a clear message. Saved guides are unaffected |
| A site or author objects | A source must go | Remove it in an update (W10). README gives a contact |
| AYN keeps focus on the top screen | No controller scrolling during a game | Touch does everything (N7) |
| PdfBox-Android is large and rarely updated | Bigger APK, bugs that stay unfixed | Measured in task 0.1. It only reads text and outlines, so removing it would cost PDF search and contents, not reading |
| Very large maps use too much memory | The game gets closed | S4 tests this before maps are built |
| Chapter detection guesses wrong | A misleading contents list | The reliability check prefers no list to a bad one |
| The signing key is lost | Nobody can update without losing their library | Backup made in task 0.3 |
| The repo is public while the app is unfinished | People may install test builds, and site parsers are visible early | Label test builds clearly, and say in the README that the app is in development |

## 5. Requirements covered

| Requirements | Tasks |
|---|---|
| G1 | 0.4, 1.7 |
| G2, G3, G4, G6 | 1.2, 4.2, 4.5 |
| G5 | 1.3, 1.6, 2.2, 3.4, 3.5 |
| R1 to R3, R10 | 1.1 to 1.3 |
| R4, R5, R7 | 1.4 |
| R6 | 1.5 |
| R8, R9 | 1.2, 1.4 to 1.6 |
| N1, N2 | 2.1, 2.2 |
| N3, N4 | 2.2, 2.3 |
| N5 | 2.4 |
| N6, N7 | 0.4, 2.5 |
| W1, W2 | 3.3 |
| W3, W9 | 3.1, 3.4 |
| W4 to W7 | 3.5 |
| W8, W10 | 3.2 |
| W11 | No such feature is built |
| M1 to M7 | 4.1 to 4.4 |
| Q1 to Q4 | 1.7, 2.1 |
| Q5 | 0.4, 4.2, 4.5 |
| Q6 | 0.1, 0.3, 3.6 |
| Q7, Q8 | 0.1, 3.4, 3.5 |
| Q9, Q10 | 1.2, 2.4, manual checklist |
| Q11 | 0.3, 1.1, 4.1 |
| Q12, Q13 | 0.1, 4.5 |
