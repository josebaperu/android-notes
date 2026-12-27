# Notes for Android

Phone version of the desktop Notes notebook. Folders, tags, search, list and gallery, a yellow compose button, rich text, pin, read-only, and Recently Deleted.

The screen mockup is [`mockup/screens.png`](mockup/screens.png). The same page is [`mockup/index.html`](mockup/index.html).

## Screens

1. **Folders** — All Notes, your folders, Recently Deleted, and tags taken from `#words` in the body.
2. **Note list** — pinned notes, then date groups. The open note is yellow. The pencil starts a new note.
3. **Editor** — title is the first line. Aa opens formatting: title, heading, lists, checklist, table, highlight.
4. **Gallery** — the same notes as cards.
5. **Recently Deleted** — restore a note, or Erase All. Trash is purged after 30 days.

The ⋮ menu on Folders switches theme: System, Light, or Dark. The list menu sorts by date edited, date created, or title.

## Build

Android SDK 37, JDK 17.

```bash
export ANDROID_HOME="$HOME/Android/Sdk"
./gradlew test assembleDebug
```

The debug APK is `app/build/outputs/apk/debug/app-debug.apk`.

Notes are stored in the app’s files directory as `notes-data/notes.json` and `notes-data/settings.json`, the same JSON shape as the desktop app.
# android-notes
