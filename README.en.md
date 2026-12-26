> **Language:** English · [Русский](README.md)

<p align="center">
  <img src="images/poznote-mobile-logo.png" alt="PozNote Mobile" width="400">
</p>

# PozNote Mobile

**Unofficial app.** This is an independent native Android client for [Poznote](https://poznote.com).
It is not the official Poznote app and is not affiliated with or endorsed by the Poznote author. It connects to your own Poznote server and is not a server itself.

> [Poznote](https://github.com/timothepoznanski/Poznote) is made by [Timothé Poznanski](https://github.com/timothepoznanski) and distributed under the [MIT licence](https://github.com/timothepoznanski/Poznote/blob/main/LICENCE).

## Local mode

In addition to integrating your own server, the app offers a fully local mode that does not require a Poznote server. On the start screen, tap **"Work locally"**.
Notes, folders, workspaces, tags, search, favourites, archive, trash, task lists and reminders are stored in SQLite on the device.

Local mode follows the **Poznote 7** model: every text note is Markdown, so there are no rich-text notes and no manual conversion. Ordinary notes created by earlier versions of the app are converted to Markdown automatically on the first launch after the update; old full backups and HTML imports are handled the same way.

Public links, server backups, Git and shared workspaces need a Poznote server, so they are hidden in local mode. The full local backup is created and restored by the app itself.

## Screenshots

<p align="center">
  <img src="images/screenshots-en.png" width="900" alt="PozNote Mobile: notes list with pinned and recent sections, Markdown note, tasks, overview, tag search and archive search">
</p>

## What works

- **Connection by server address + API key** — enter `http://192.168.1.10:8040`, your username and an app password from *Settings → Server tools → App passwords*. An account password also works (the app resolves the profile id and sends `X-User-ID` automatically). If the account has 2FA enabled, the app shows a code field only after the server asks for it and then creates an app password automatically, so it does not ask again on every request.
- **Accounts** — the profile button in the side rail opens the list of accounts: local mode and saved server accounts, including accounts on different servers. Switch with one tap, add a new one with “Add account”. Signing out stays in Settings. Each account remembers its last workspace and returns to it when you switch back.
- **Poznote 6.x and 7.x (including 7.4)** — one APK works with both server branches and detects what the server supports. On 7.x shared workspaces, mentions and direct shares open natively; on 6.x they open in the web UI. The note format adapts too: 6.x keeps ordinary notes as HTML, 7.x as Markdown.
- **Languages** — the 12 languages shipped by upstream Poznote: English, Français, Deutsch, Deutsch (Schweiz), Español, Português, Català, Nederlands, 日本語, 한국어, 简体中文 and Русский. On first launch the language comes from the phone; after connecting, the app automatically adopts the language stored in the server profile. Settings lets you pick a language manually or switch back to “Same as server”.
- **Original visual language** — Inter, the `#007db8` accent, the original Poznote themes “Light”, “Dark”, “Black”, “Lavender”, “Sepia” and “Terminal”, plus “Same as phone” with separate day and night themes (Sepia by day and Black by night by default). Menus, dialogs and the formatting bar follow the selected theme, alongside the left icon rail, tree of folders, note rows and a full-screen note pane.
- **Workspaces, folders and notes** — switch workspace; create, rename, tag, colour and delete workspaces; full folder management: rename, subfolders, move inside and across workspaces, move all notes to another folder, duplicate, icon, colour, public link, ZIP export, offline mode, pin, favourite, archive, empty, delete and manual order. On Poznote 7.x a workspace can be shared with server users by picking them and a read-only or editing role. The list has pinned and favourite sections, sorting by updated/created/name/type and a manual order.
- **Note appearance** — icon and colour, title colour and size (optionally applied to every note), and content width from 50% to 100%. Each setting is stored through its own Poznote API method.
- **Note types**
  - **Rich text** (HTML) — WYSIWYG contenteditable editor with a formatting bar. Only available on a Poznote 6.x server; 7.x and local mode have no such notes.
  - **Markdown** — the default format on Poznote 7.x and in local mode. CodeMirror 6 source editor, rendered preview, KaTeX maths and Mermaid diagrams. GitHub/Obsidian callouts (`> [!Note]`, `Tip`, `Important`, `Warning`, `Caution`) use the same styling as Poznote. A code block shows its language in a header, and the language menu uses the original language icons. Line numbers and long-line wrapping follow the account settings, like in the Poznote web UI. Column widths saved by Poznote 7.1 (`<!-- col-widths -->`) are respected in the preview; code blocks without a language take bold, italic and highlight formatting, and addresses inside bold or italic text become links. Lettered and roman-numeral lists are created from the formatting bar, list continuations break inside the item as in Poznote 7.4, and the markers of every list line up in one column. Poznote 7.3 block references are supported end to end: `^id` at the end of a paragraph or list item and `^id` on a line of its own become anchors, `![[Note#^id]]` shows just that block, and the “Block reference” formatting-bar button marks the block under the caret and copies a ready-to-paste reference. Embedded notes on a server open with their header and content inside the current note instead of a single card; in local mode they stay cards. Long-pressing a table opens an “Edit table / Open table in.. / Download table / Delete table” menu; the table is saved and opened as a PNG image. The formatting bar has a table button that opens the interactive new-table editor right away. Tables and Mermaid diagrams are drawn while editing too, as in the preview, and long-pressing them opens the same menu. The editor has a bar of branded icons for inserting rows and columns, alignment, deletion and Σ formulas. Long-pressing a Mermaid diagram opens a full-screen zoomable view and a source editor. Holding an image, attachment, media embed, embedded note or task list opens an action menu (open, download, share, replace, delete). Tapping an image opens it full screen; close it with the Android back button or the floating back button in the top-left corner. Embedded notes are shown inside the current note and open in the app; task lists are shown as cards.
  - **Excalidraw** — diagrams embedded in notes open in a full Excalidraw editor; saving updates the diagram JSON and regenerates the PNG preview (on the server in server mode, on the device in local mode). Long-pressing a diagram in a note opens a menu with “Edit diagram / Open diagram in.. / Download diagram / Delete diagram / Cancel”; the PNG used for downloading and external viewing keeps the original fonts and text layout. The editor accepts images, pans correctly and uses the app language for its menus; its hints describe touch gestures instead of PC keys, its ground follows the current colour theme, and closing it returns the note to the same scroll position.
  - **Task lists** — native checklist with progress, priorities, due dates, subtasks, per-task reminders, task text editing, completion, adding and deleting through the per-task API on a server or in the local database.
- **Note actions** — favourite, edit/preview, pin, move to folder, duplicate, lock/unlock, archive, copy as Markdown, export as HTML/Markdown/JSON, “Keep offline”, share via Android, delete to trash. Long-pressing a note in the list opens an icon context menu with shortcuts: open, rename, share, favourite, speed dial, offline, duplicate, create shortcut, move, copy (Ctrl+C), cut (Ctrl+X), archive and delete; the three-dot button opens the same menu, and swiping down closes it.
- **Send to another account** — a note with its attachments can be copied to another saved account (local or on another server) from the note menu, or sent to an account on the same server. A copy is always created: the original stays in place, so API-key or account-password permissions are never exceeded.
- **Revisions** — list the note's snapshots (server or local), preview a version, save a manual snapshot, restore or delete a version, and compare a version with the current note using a line-by-line diff. The badge “as now” marks versions whose content equals the current note.
- **Backlinks and graph** — see every note that links to the current one, with the text around each link, and open it from the list. The graph button in Notes draws the workspace as a force-directed map: nodes are notes, lines are links, colours follow the note icon colour or type; tap a node to see its folder/tags and open it.
- **Speed dial** — notes tagged `speed-dial` appear as tiles in the “Quick” rail page; add or remove a note through its menu.
- **Shared work** — the “Shared” rail page with a workspace selector: links created for public access in that workspace (search, sorting, folder tree and link management; tapping a row opens “Open / Copy link / Share / Disable / Delete”), `@username` mentions with quoted text and a single “Read” button that removes the mention, and the notes, folders and workspaces shared with you. The sections are called “Notes” and “Spaces”; notes and folders sent from another account also appear here. On Poznote 7.x mentions, shared workspaces and direct shares open inside the app; on 6.x they open in the web UI.
- **Icon and colour** — pick one of 21 Lucide-style icons, an icon colour and a note tint from the original palette; by default note and folder icons use the theme's grey, and the 15 palette colours switch to their light variants in dark themes. The choice is shown in the note header, tree and dashboard, and the note tint appears as a coloured bar in lists.
- **Public share links** — create a public link for a note with a page theme (light/dark/black), read-only or editable access (task lists: read-only, check-only or full), an optional password of at least 8 characters (as in Poznote 7.2; an existing shorter password keeps working), and search-engine indexing. Copy, open or share the link, enable/disable it without deleting the token, change access mode or password, or revoke it.
- **Tags and attachments** — edit tags, search tags and browse the tag list; long-press a tag to rename it, give it a colour, or remove it from every note in the workspace. Upload, download (a button on every attachment, saved to Downloads), delete and move attachments to another note, preview images inside rich text and Markdown. draw.io diagrams (`.drawio`, `.dio`) open in the full Poznote viewer in the browser, the same one the web app uses.
- **Tasks page** — every task from task lists plus checkboxes inside text notes, completed/total progress, and the filters All / Open / Done / Important / Overdue / Dated / priority. All is the first tab; Open lists have at least one unchecked item, Done lists have every item checked. Open the source note from any card.
- **Kanban** — open any folder as a board: its direct subfolders are columns, notes are cards. Add a column, add a note to a column, move cards through the menu or by long-press drag-and-drop, mark cards completed, and sort columns by update time, title or completion.
- **Diary** — detects diary folders (`is_diary`), creates a diary and dated entries (`Diary/YYYY/MM`), opens today's entry or picks a date, lists entries by date. Uses the account's `diary_date_format` and `diary_default_note_type` settings.
- **Reminders** — set a note reminder with date and time, recurrence (hourly, daily, weekly, monthly, yearly), optional email, store it on the server or in the local database, schedule a local Android notification, and restore alarms after a reboot. List fired and upcoming reminders; “Read” hides an entry and “Clear all” deletes fired ones after confirmation. Workspaces shared with you also appear here. The rail bell counts unread reminders and new shared spaces.
- **Dashboard, archive and trash** — note/folder/favourite/task counters and recent note cards; a dedicated archive screen with search that restores notes to a working workspace; search in trash, restore notes, delete one permanently, empty the trash.
- **Offline cache and outbox** — workspaces, note lists, folders, tags, note bodies, tasks, reminders, shared spaces, archive, trash, revision history, attachments (metadata and the files themselves) and diary settings are cached. *Settings → Data* can enable automatic synchronization of all data to the cache: the app downloads every workspace, note, folder, tag, template, attachment, task list, trash item, reminder, mention, shared item, diary setting and revision, and refreshes the cache on every launch. Disabling synchronization does not delete what is already cached. Switching workspaces and opening sections works without a connection and shows the last saved data. Bodies of opened notes live in the Android app cache: they can be cleared from Android → App info → Clear cache, while unsent drafts are kept. A save that cannot reach the server becomes a draft in a local outbox together with its base version. The outbox is sent on launch, when connectivity returns while the app is open, or from *Settings → Data → Open draft queue*. Non-overlapping edits merge automatically: content is merged line by line and the title, tags and folder are resolved independently. If both sides changed the same lines, a conflict dialog shows both versions and offers mine, server, automatic merge or “append mine”; “Show differences” highlights the changed lines. New notes can also be created with no connection: the note appears in the list with a cloud icon and opens for editing, and once the network returns the client creates it on the server and replaces the local entry with the server one. Viewed images, attachments and Excalidraw diagram previews are cached and open offline. Task lists cannot be created offline in server mode - their tasks live on the server; local mode works with them fully offline. When the connection drops, the app switches to offline mode immediately; actions that need the server (folders, task lists) report why at once instead of waiting for a timeout. The template list and its contents are cached automatically while online (and refreshed from “From template”), so saved templates can still create notes offline. While the app is open, changes made in the web UI or on another device are pulled automatically: notes and favourites every 5 seconds, the full workspace every 30 seconds, and immediately when the app returns to the foreground. Creation and modification dates are shown in the phone's time zone, like in the Poznote web UI.
- **Android share target** — share a link or text from another app and the client creates a Markdown note tagged `shared`.
- **Local security** — the note cache, templates, revision history and the draft outbox are encrypted with XChaCha20-Poly1305 (Google Tink). The 32-byte data key is generated on the device, wrapped by an Android Keystore AES-GCM key and never stored in plaintext. Existing plaintext cache and draft files are re-encrypted on first launch; if the Keystore key is invalidated, the app reports it and continues with a fresh key. Encryption can be disabled in *Settings → Security*. The local SQLite note database stays inside the Android app sandbox, and the API key is encrypted with an Android Keystore AES-GCM key.
- **App lock** — optional PIN (4–8 digits, PBKDF2-HMAC-SHA256 with a random salt) and, when the device supports it, biometrics. The app locks on launch and after a configurable timeout in the background (immediately, 30 seconds, 1 minute or 5 minutes). Mode, timeout and PIN are configured in *Settings → Security*.
- **App updates** — on every launch the app checks the latest PozNote Mobile release on GitHub. The version is parsed from the release title (for example, `Release v1.0`), with the tag as a fallback. When a newer version exists, it shows the current and new version, a scrollable changelog and a download button with a progress bar. The release body supports Markdown: headings, lists, indentation, code blocks, quotes and links. Before downloading it checks the unknown-apps install permission and opens the system settings if it is not granted; after download it opens the Android installer. After installing an update, the installed and older APKs are removed from the cache, while newer ones are kept. The same release is not shown again for 24 hours. Automatic checks can be disabled in *Settings → App updates*, where a manual check is also available.
- **Server tools** — backups (create, upload, download, restore, delete), ZIP export of all notes and attachments, Git sync (status, configuration, test, push/pull), profile and password changes, app passwords (create, list and revoke; when signed in with an app password, re-enter the account password and, if 2FA is enabled, the current code — the code field appears only after the server asks for it), and a Poznote update check. The section does not open without server access; an explanation is shown instead. Long backup and export operations show a progress window, and password fields have a show/hide button.
- **Server version** — the account settings show the Poznote server version. On every launch the app compares it with the latest release of the original Poznote on GitHub; if a newer version exists, “(Update available)” is shown next to it. Offline, the last known version is shown. The server cannot be updated from the phone — the app only reports that a newer version exists.
- **Android notifications** — Android 13+ asks for the notification permission the first time a reminder is set; in server mode the reminder is also stored on the server.

## Not implemented yet

- Custom CSS themes and a fully custom note colour palette (the app ships six fixed themes and 15 colours).
- Workspace ordering and dashboard card customisation.
- A separate completed-card section on Kanban. On Poznote 7.x the completion flag is stored on the server and synced between devices; on 6.x the REST API does not expose `kanban_completed` in note listings, so the app keeps it locally.
- Diary journal/board views beyond the dated-entry list and calendar picker.
- Keyboard shortcuts and slash commands.
- Push notifications and background sync while the app is closed.
- Offline editing of tasks, Kanban, folders and workspaces in server mode (local mode works fully offline).
- Outgoing sharing management for individual notes and folders (workspaces can be shared with users in the app), admin user management, 2FA setup and connected apps.
- The only non-REST call is saving an embedded Excalidraw diagram: no official REST method exists, so the client uses the same internal endpoint as the Poznote web UI.

## Requirements

- Android 8.0 (API 26) or newer.
- For server mode: a reachable Poznote server with REST API v1 and an app password (`pzn_…`) or the account password.
- Local mode needs neither a server nor internet to work; update checks are skipped without a connection.

Plain `http://` is allowed for local servers.
A self-signed HTTPS certificate may not be accepted.

## Quick start

1. Install `app\build\outputs\apk\debug\PozNote-Mobile-v1.1.4-byMr712.apk`.
2. On the start screen choose **Connect server** or **Work locally**.
3. For a server, enter its address, for example `http://192.168.1.10:8040`.
4. Enter your username and an app password (or the account password).
5. Tap connect.

In local mode steps 3–5 are skipped.

## Build

```powershell
$env:JAVA_HOME = "C:\Program Files\Java\jdk-17"
.\gradlew.bat :app:assembleDebug
```

The APK is written to `app\build\outputs\apk\debug\PozNote-Mobile-v1.1.4-byMr712.apk`.

The application id is `com.poznote.mobile`. Debug builds use the standard Android debug keystore (`%USERPROFILE%\.android\debug.keystore`).

### Tests and CI

```powershell
# JVM unit tests: PIN hashing, lock policy, XChaCha20 round-trip, update version parsing, merge, HTML to Markdown conversion
.\gradlew.bat :app:testDebugUnitTest

# Instrumented tests on a running emulator: local storage, search, encryption at rest
.\gradlew.bat :app:connectedDebugAndroidTest
```

GitHub Actions (`.github/workflows/android.yml`) runs JVM tests, instrumented tests on an API 34 emulator, and builds the APK. Releases are published manually.

The project uses:

- Kotlin 2.3.20 / Jetpack Compose (Material 3)
- AGP 9.0.1 / Gradle 9.1.0, `compileSdk 36`, `minSdk 26`
- OkHttp + Gson
- Android Keystore (AES-GCM) for the API key
- WebView + CodeMirror 6 for Markdown source editing
- The original Poznote Markdown parser, Mermaid and KaTeX assets for preview

### Emulator

The project was developed against the Android 16 (API 36) emulator:

```powershell
android emulator create medium_phone
android emulator start medium_phone
```

`medium_phone` is a 1080×2400 phone profile. The same commands work with the Android CLI installed by recent SDK command-line tools; Android Studio's Device Manager is equivalent.

## Project layout

```
app/src/main/
  kotlin/com/poznote/mobile/
    AppViewModel.kt          application state, API orchestration, drafts
    data/                    models, OkHttp client, session store, file cache
    ui/                      login, main shell, notes, note editor, tasks,
                             tags, trash, settings, theme
    ui/editor/               WebView bridges for Markdown and rich text
  assets/editor/             CodeMirror bundle, Markdown parser, Mermaid,
                             KaTeX, editor HTML/CSS
  assets/excalidraw/         Excalidraw IIFE bundle, fonts and locales
  res/font/                  Inter (Light / Regular / SemiBold)
  res/drawable/              Poznote logo, app icon and code-language icons
```

## API notes

- Authentication: HTTP Basic with `username:app_password`; the profile id from `GET /api/v1/users/me` is sent as `X-User-ID` for data endpoints. The profile `language` selects the interface language; Settings can override it manually.
- Notes are saved with `PATCH /api/v1/notes/{id}` using `if_version` from `GET /notes/{id}`. If the note changed elsewhere, the client retries once without a version token so the edit is not lost.
- Task list notes are edited through `POST/PATCH/DELETE /notes/{id}/tasks/...`, not by rewriting the note JSON.
- Public sharing uses `GET/POST/PATCH/DELETE /notes/{id}/share`; settings changes use PATCH so the token stays the same.
- Backlinks and the graph come from `GET /notes/{id}/backlinks?context=1` and `GET /graph?workspace=…`; the speed dial is the note list filtered by `tags=speed-dial`.
- Workspaces (`POST/PATCH/DELETE /workspaces`; since Poznote 7.0.2 `DELETE` erases the workspace and everything in it), folders (`PATCH/DELETE /folders/{id}`, `/move`, `/duplicate`, `/color`, `/icon`, `/pinned`, `/favorite`, `/archive`, `/empty`, `/offline`, `/share`, `/reorder`, `/tree-state`) and tags (`PATCH/DELETE /tags/{tag}`, colours in the `tag_colors` setting).
- Appearance: `PUT /notes/{id}/icon`, `/color`, `/title-style`, `/content-width`, `/notes/title-style` (size for every note) and `/notes/{id}/offline`.
- Templates (`GET /notes/templates`), Markdown ↔ HTML conversion (`POST /notes/{id}/convert`; 6.x only — 7.x removed it and converts HTML to Markdown automatically), manual ordering (`POST /notes/reorder`, `POST /folders/reorder`) and opening tracking (`POST /notes/{id}/opened`).
- Backups (`GET/POST/DELETE /backups`, `/restore`, `/upload`) and export (`api_export_note.php`, `api_export_folder.php`, `api_export_entries.php`, `api_export_structured.php`, `api_export_attachments.php`).
- Git sync (`GET /git-sync/status`, `POST /test`, `/push`, `/pull`, `PUT /config`), profile (`PATCH /users/me`, `POST /users/me/password`, `GET /users/me/app-passwords`, `POST/DELETE /users/me/app-passwords/{id}`) and updates (`GET /system/updates`).
- Reminders: `POST/DELETE /notes/{id}/reminder` and `/task-reminder` with `recurrence` and `email_enabled`; Kanban: `POST /notes/{id}/kanban-completed` (on 7.x `kanban_completed` is also returned in note listings); offline state: `GET /offline/list`.
- Mentions use `GET /mentions` and `POST/DELETE /mentions/{ownerId}/{noteId}/handled`; `GET /shared/with-me` lists items and workspaces from other accounts. On 7.x a shared workspace is opened with the owner's `X-User-ID` and `X-Poznote-Shared-Workspace`, and direct shares by `token`; on 6.x these sections open in the web UI.
- Attachments are fetched with the same Basic credentials through a `WebViewClient` interceptor, so images in notes work without exposing the password to the page.
- The only non-REST call is saving an embedded Excalidraw diagram: no official REST method exists, so the client uses the same internal endpoint as the Poznote web UI.

The full upstream API reference is available in [API-REST.md](https://github.com/timothepoznanski/poznote/blob/main/docs/API-REST.md).

## Licence

MIT. The original copyright notice is kept in [`LICENCE`](LICENCE), followed by the client author line:

```
Copyright (c) 2025-2026 Timothé Poznanski
Copyright (c) 2026 Mr712
```

Bundled assets retain their upstream licences:

- Poznote CSS, logo and Inter font — MIT, Timothé Poznanski
- CodeMirror 6 — MIT
- Mermaid — MIT
- Excalidraw — MIT (bundle and the Assistant / Cascadia / Virgil fonts from the original Poznote project)
- KaTeX — MIT
- Lucide icons — ISC (via the Material icon mapping in the app)
