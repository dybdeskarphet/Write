# Roadmap

Audit of 2026-12-27. Findings are ordered by risk. One item at a time; tick a box only when its test passes.

## Loop per item

1. Write a test that fails (where it can be tested on Linux).
2. Fix with the smallest change; no new dependencies.
3. Build, run the new test and the suite that covers the area. Note what can't be verified here.
4. Full `WriteTest` at the end of each phase.

Marks: `?` = plausible, not fully traced · `[ugui]` = lives in the `ugui` submodule, which points to upstream
(needs your own fork before it can be pushed) · `[device]` = needs the tablet to verify.

Baseline (commit 741521a): build OK, all `WriteTest` suites pass with 0 failures.

## Phase 1: security and data loss

- [x] 1. A link in a document can run shell commands (`scribbleapp.cpp` `openURL`)
- [x] 2. Copy/cut of pages not yet viewed gives blank pages (`scribbledoc.cpp` ID_COPYSEL)
- [x] 3. Edits made after undoing a ruling/color change are never saved (`PageChangedItem::discard`)
- [x] 4. Deleting from trash follows symlinks and deletes the target's files (`ulib` `removeDir`)
- [x] 5. "Undo delete" overwrites a newer file of the same name (`documentlist.cpp`)
- [x] 6. Esc/Back on "Save conflict" discards your edits; on "Damaged document" it means "Open anyway"
      - both dialogs have a test
- [x] 7. A config file that fails to parse is overwritten with defaults
      - a copy is kept as `write.xml.bad` and a notice stays on screen until closed
- [x] 8. Config file and settings export are not written atomically
- [x] 9. Cancelled Save As after a lazy load error lets the next save overwrite the original
- [x] 10. Damaged page in multi-file `.html`: its file gets overwritten; insert/delete undo removes the wrong page
      - a copy of the damaged page file is kept as `..._pageNNN.svg.bad`
- [x] 11. A `.gz` document is saved uncompressed and then can't be opened
- [x] 12. Free eraser drops images and other content inside links
- [x] 13. Linux: unsaved work is lost on SIGTERM/SIGHUP or a stray X error
      - done in `syncscribble/linuxsafety.cpp`, no `ugui` change; checked on the real binary under Xvfb
      - the non-fatal X error handler itself has no test (nothing provokes a stray error here)

## Phase 2: crashes and hostile files

- [x] 14. Double-tap or pinch below the last page dereferences a null page
- [x] 15. "Clear Doc. Config." leaves views pointing to freed memory
- [x] 16. A self-referencing external `<use>` or `<image>` overflows the stack (`usvg`)
- [x] 17. `.svgz` block index and page list are not validated (out-of-bounds reads, even when listing a folder)
- [x] 18. Malformed hyperref groups, chisel paths and undecodable images cause memory errors (`element.cpp`)
- [ ] 19. Sanitizer errors in the current test run: misaligned access in `miniz` and division by zero in
      `stb_truetype.h:3199` (both third party, probably leave)
      - the `ugui` one (division by zero in layout) is fixed

## Phase 3: whiteboard sync

- [x] 20. Server messages without a uuid are taken as our own echo (offline edits never shared)
- [x] 21. User name is not XML-escaped: `O'Brien`'s edits are dropped by everyone
- [x] 22. Stray bytes before a gzip header loop every client forever, also later joiners
- [x] 23. Incoming XML not validated (`<addpage/>` crashes every joiner; short `transform` over-reads)
- [x] 24. Undo after a remote page add/delete removes the wrong page; zero-page documents possible
      - both also crashed (use-after-free)
- [x] 25. Remote stroke delete leaves dangling pointers in local undo items
- [x] 26. A client can stay "connecting" forever and share nothing
- [x] 27. Reconnect replays on top of unsent edits, so clients diverge
- [x] 28. A whiteboard title can write outside the current folder (`../`)
- [x] 29. Server has no limits on request size, history or idle connections
      - request size was already capped; added connection, per-board history and join-timeout limits
- [x] 30. Read-only (`rxonly`) boards are enforced only by the client
      - only as strong as user identity: without an authenticating proxy, anyone can claim the creator's name
- [x] 31. Old relay: half-written data survives reconnect
- [x] 32. Server: a failed send reorders live data against history
- [x] 33. Restarted session can upload the document twice

## Phase 4: other bugs

- [x] 34. Folders can't be deleted or moved across filesystems (trash is in `/tmp`)
- [x] 35. "Reset Preferences" keeps old values and makes new pages 0x0
- [x] 36. Turning autosave off needs a restart
      - only autosave was checked; other settings that need a restart are not covered
- [x] 37. Import Settings loses bookmark color and tool modes
      - tool modes have no own test
- [x] 38. "Config Edit" changes are undone by OK
- [x] 39. Built-in color schemes are frozen at first save (new ones never appear)
      - schemes saved by earlier builds are treated as your own and stay as they are
- [x] 40. Color schemes recolor the highlighter; new ruled documents ignore the rule color
- [x] 41. Exported settings carry platform defaults (e.g. Android toolbar onto Linux)
- [x] 42. Folder names containing a dot are truncated on rename and paste
- [x] 43. Picking an image or export folder changes the document folder
- [x] 44. Cancelling Save As for a read-only file counts as a failed open
- [x] 45. Create Link: clicking empty space in the bookmark picker erases a typed URL
- [x] 46. Free eraser hits the wrong pixels on a cropped image
- [x] 47. Scaled strokes keep stale eraser points (`penPoints`)
- [x] 48. Cancelling a crop on a rotated image leaves it half selected
- [x] 49. Stroke eraser ignores stroke width and filled interiors
      - curves are approximated by their control points
- [x] 50. Small wheel/touchpad deltas are truncated
- [x] 51. Wide flat-tip pen leaves miter corners unpainted

## Phase 5: performance

- [x] 52. `WriteTest --perf` renders nothing; fix it first, add erase, lasso, zoom and many-page cases
      - use a `DEBUG=0` build; `--gl` times the GPU renderer
Measured 2026-12-27 with `WriteTest --perf` (`DEBUG=0`, 1521 strokes on screen, AMD GPU / software), per
input event. Open items below were measured but not changed.

- [x] 53. Every pan or zoom step re-draws all visible strokes
      - GL only: a copy of the view is moved (or stretched) during a pan or pinch gesture and its fling;
        pan 23.9 -> 4.4 ms, pinch zoom 29.7 -> 6.9 ms; software renderer, wheel scrolling, and zoom buttons
        unchanged
- [x] 54. Dragging a large selection is slow
      - highlight hidden while dragging: 143 / 86 -> 36 / 26 ms
- [ ] 55. Stroke eraser rescans the whole page every few pixels
      - 2 ms even with 20,000 strokes: not worth changing
- [ ] 56. Free eraser clones strokes it doesn't touch
      - 1 ms: not worth changing
- [ ] 57. Delete/cut/undo of many strokes is O(n*k)
      - 20,000 strokes: delete 7 ms, undo 22 ms: not worth changing
- [ ] 58. Free erase over an image keeps a full pixel copy even when nothing changed
      - part done with item 12: untouched images are no longer marked changed; undo memory not measured
- [ ] 59. An edit on page 1 re-serializes and recompresses every later page on save
      - 80 ms for 200 pages of 100 simple strokes; changing it risks the file format
- [x] 60. Shrunken photos are re-scaled and re-encoded on every save
      - cropped images too; the first save after opening still encodes once
- [x] 61. Fling and autoscroll run at about 30 fps
      - timer is now 16 ms; whether frames keep up depends on item 53
- [ ] 62. Long strokes cost O(n^2)
      - under 1 ms per point at 4,000 points: not worth changing
- [ ] 63. Lasso is slow with many strokes
      - 10 ms per point, of which hit testing is under 1 ms; the rest is drawing (see 53)
- [ ] 64. `maxMemoryMB` does nothing: loaded pages are never unloaded
      - upstream disabled unloading on purpose (comment in `document.cpp`); left alone
- [x] 65. Whiteboard join copies up to 1 MB per message
      - fixed with item 22; join time not measured
- [ ] 66. Bookmarks panel redoes its work on every repaint `?`
      - 1 ms per redraw when scrolled to the end of 200 pages (20,000 strokes): not worth changing; the
        document list only rebuilds on user actions

## Phase 6: Linux desktop and Android

- [x] 67. Pen up waits for the next motion event; quick dots can be lost `[ugui]` `[device]`
      - tested w/ synthetic events; not tried w/ a tablet (also 72, 74)
- [x] 68. Focus-in starts two clipboard transfers `[ugui]`
- [x] 69. Text fields paste stale text `[ugui]`
- [x] 70. UI scale ignores `Xft.dpi` `[ugui]`
      - followed only if set to something other than 96
- [x] 71. No smooth touchpad scrolling or pinch zoom `[ugui]` `[device]`
      - tested w/ synthetic events; not tried w/ a touchpad
- [x] 72. A tablet plugged in later may have no pressure `[ugui]` `[device]`
- [x] 73. Keypad Enter does nothing; long IME text is cut `[ugui]`
- [x] 74. Missing tablet axes read as 0; no tilt `[ugui]` `[device]`
- [x] 75. Android: canceled palm touches are kept, stylus input is batched `[ugui]` `[device]`
      - builds; not tried on a device
- [x] 76. Android: links to local non-Write files do nothing `[device]`
      - builds; not tried on a device
- [x] 77. Android: transparent pixels of inserted images are darkened `[device]`
      - builds, conversion tested on desktop; not tried on a device
- [x] 78. HTTPS silently unavailable in the NixOS build; no installable Nix package
      - `nix build`; HTTPS tested against a local server (request sent; untrusted certificate rejected)
- [x] 79. `setup.sh`/`INSTALL` still install SDL2 and break on paths with spaces

## Phase 7: build and CI

- [x] 80. Nightly is published even when tests fail
      - workflow linted, not yet run on GitHub
- [ ] 81. CI runs an unpinned Gradle wrapper with signing secrets in the environment
      - not done: downloading the files to pin was not permitted. Plan: `gww` fetches `gradlew` and the jar
        from a fixed tag and checks SHA-256; add `distributionSha256Sum` to `gradle-wrapper.properties`
- [x] 82. APK size and LTO (measure before changing) `[device]`
      - C++ runtime linked statically: 6.77 -> 6.37 MB; builds, not tried on a device
      - LTO not used: 81 KB bigger than static linking alone
      - dropping `x86_64` (emulators, some Chromebooks) would save another 1.4 MB: not done
      - Gradle doesn't notice changes to the included `Makefile`; use `./gww clean assembleRelease` after one

## Found while working

- [x] 83. `Write --automation` hangs on exit while its command pipe is open (developer mode only)
- [x] 84. Sync tests 9 and 17 (`WriteTest --sync local`) fail, as they did before this round of fixes
      - test bugs, not app bugs: random bookmark ids are now ignored in sync runs; `test17_ref.html` was stale

## Settings files (2026-12-27)

- [x] 85. Colors come from your settings files, not the code: no built-in color schemes; the old ones are
      importable files in `scribbleres/settings/`
      - files may list only a few settings, with colors as `#RRGGBB` or `#AARRGGBB`
      - `write.xml` files written by earlier builds still list the old schemes; delete the `<scheme>` lines to
        drop them
- [x] 86. Saved Settings (menu): imported files are kept under a name you choose, applied with one tap and
      deletable
      - applying light paper to a dark document keeps its ink colors, so light ink becomes hard to see
- [x] 87. Toolbar hid most buttons (broken by the first layout fix in the `ugui` fork)

Still to check on the tablet: importing, applying and deleting saved settings.

## Later

- More paper styles

## Done earlier (2026-12-25)

Atomic document saves, failed page writes reported, safe cross-storage move, damaged pages flagged, cancelled
"save a copy" unbinds, `.svgz` over 1021 pages, 16 KB page alignment, corrupt image paste, Android storage
prompt, SD card, photo orientation, "Open with", Recents/clipboard.

Still to check on the tablet: storage-permission save, photo rotation, "Open with", Recents, large clipboard.

## Notes

- `ulib/`, `usvg/` and `scribbletest/` point to your own forks, where fixes go on the `write-fixes` branch.
  Push those branches before `master`, or a clone can't fetch the submodules.
- **The earlier `usvg` fix must be kept**: without it, multi-file documents load as damaged.
