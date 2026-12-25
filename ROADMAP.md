# Bug-fix roadmap

One item at a time. An item is done only when every step of the loop passes.

## Loop per item

1. Write a test for the bug (where it can be tested on Linux).
2. Fix it with the smallest change; no new dependencies, no needless slowdown.
3. Note what can't be verified here.

## At the end, once for items 6 onwards

- Full `WriteTest`, including the GL redraw run.
- Linux release and APK builds.
- Tick the boxes only after this passes.

## Data loss

- [x] 1. Atomic saves: write a temp file, fsync, rename over the original
      - extra cost on ext4/NVMe: ~3 ms (1 MB doc), ~16 ms (10 MB), ~71 ms (50 MB)
      - not verified: Android device; Windows still writes in place; multi-file docs are atomic per file only
- [x] 2. A failed page-file write must be reported
      - page files are now written atomically too; saving many pages at once costs one fsync per page
      - not verified: Android device
- [x] 3. Cross-storage move must not delete the source after a failed copy (`ulib`)
      - failed copies are now reported too; the edit lives in the `ulib` submodule
      - not verified: SD card on a device
- [x] 4. Damaged pages must be flagged, not accepted as good
      - also fixed: `usvg` never stored the parse result for files (edit lives in that submodule)
      - saving such a doc now refuses and offers a copy; if Android kills the app first, new strokes are lost
- [x] 5. Cancelled "save a copy" must not leave the damaged original bound
      - same for foreign files; "Open anyway" still saves to the original, as chosen
- [x] 6. `.svgz` page index overflow at 1021 pages

## Quick wins

- [x] 7. 16 KB page alignment for the Android libraries (checked in the APK)
- [x] 8. Pasting a corrupt image must not add a blank object

## Android (builds only: needs a device to verify)

Ticked means written and compiling, not tried.

- [x] 9. Storage-access prompt must not exit while saving
- [x] 10. SD card in the Drives menu (official #31); likely read-only on Android 10 and older
- [x] 11. Respect photo orientation (Android 7+)
- [x] 12. "Open with" for cloud and mail files (opens a copy in `Android/data/.../Imported`)
- [x] 13. Old intent replayed from Recents; oversized clipboard copy now shows a message

## Notes

- Fixes are committed on the `bugfixes` branch, one per commit.
- `ulib/`, `usvg/` and `scribbletest/` are submodules of repos you don't own: their `write-fixes` branches need
  to be pushed to your own forks before this branch can be cloned or built elsewhere.
- **The `usvg` fix must be kept with item 4**: without it, multi-file documents load as damaged.
