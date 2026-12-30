# Thor checklist: stage 2

Use a published test build, installed over the previous one, so your guides and places should still be there. Use at least one real text guide, one HTML guide and one PDF.

## 1. Search

1. Tap the magnifying glass and type a word. Does the keyboard open on the bottom screen, and can you still see a match above it?
2. Go through the matches with the arrows. Does each kind of guide jump to the right place? A PDF goes from page to page and doesn't mark the word.
3. With a game running on top, does the game keep its controls while you type?

## 2. Contents and bookmarks

1. Open the contents of a few real text guides. Are the chapters right, or does it say there are none? Note any guide with a wrong list.
2. Do the contents of the HTML guide and the PDF jump to the right place?
3. Add a bookmark, rename it, close Ratatosk from recent apps, and open the bookmark. Is it the right place?

## 3. Speed

1. Does the last guide still open within a second?
2. Import a big PDF. Is scrolling still smooth in the first minute, while its text is being prepared?

## Results

Test build 21, on 2026-12-30:

| Check | Result |
|---|---|
| Update | Guides and places were still there |
| Search | The keyboard opens, and the game keeps its controls. While typing, the guide jumped far away. Backspace moved the cursor, but the deleted letters stayed on screen until something new was typed |
| Contents | The chapters that it finds are right, but some guides show none, such as the Hackdex guidebook. Top and bottom were missing |
| Bookmarks | Work |
| Controller (since removed) | Nothing reaches the app, with focus lock on or off |
| Speed | Smooth |

Changed after this: typing only counts matches, and the guide moves when the search key or an arrow is tapped. Backspace also deletes a letter after a tapped suggestion. The letters that stay on screen could not be reproduced on an Android 13 emulator, with one or two screens. The search box now uses a newer kind of text field, to be checked on the Thor. Chapters are found from a plain contents list. Contents has Top and Bottom. Controller scrolling was removed.

## Test build 23

- Deleted letters disappear at once in the search box, which uses the newer text field. They still stayed on screen in the rename box, which used the older one. So the older kind is the cause, and nothing uses it any more.
- A search without matches leaves the guide where it was, and Top and Bottom work.
- The guide without chapters was the NetHack Guidebook. Its headings are only numbered, without a contents list or lines of dashes. Numbered headings on their own are now found when each number follows from the one before.
