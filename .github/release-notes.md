A build of Stylus Labs' Write from this fork.

## New

- **Saved Settings** (menu): import `write.xml` files, give each a name, switch between them with one tap.
  Example color sets are in `write-settings-files.zip`.
- Settings files can list just a few settings, with colors as `#RRGGBB`.
- Linux: smooth touchpad scrolling, pinch zoom and tablet input fixes.

## Fixed

- Ways of losing unsaved work or overwriting files.
- Crashes on damaged or unusual documents.
- Whiteboard sync losing edits; the server now has limits and enforces read-only boards.
- Eraser, crop, selection and pen problems, and settings which didn't apply.

## Faster

- Panning, pinch zoom and dragging large selections.

## Install

- **Android:** the `.apk`. It is signed with a different key than official Write, so uninstall that first
  (export your documents if they are stored in Write's private folder).
- **Linux (x86_64):** unpack and run `Write/Write`; `Write/setup.sh` creates a desktop entry.

Keep backups of your documents. There are no Windows, macOS or iOS builds.
