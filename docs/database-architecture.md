# Database Architecture

How Emberr stores data on the device.

## Two databases

| File | Engine | Holds |
|---|---|---|
| `emberr_database.db` | Room | Notes, blocks, folders, tags, calendar, chats, spaces |
| `emberr_ai_index.db` | SQLDelight | Text chunks and embeddings for AI search |

Desktop keeps both in `~/.emberr/`. Android keeps them in its private app directory. Both are created in `AndroidModule.kt` and `DesktopModule.kt`.

The AI index is separate because it can be deleted and rebuilt from the main database, so re-indexing can never damage a note.

## Spaces

A space keeps content apart, like "Work" and "Personal". One user can have many.

There is still only one database. A space is just a `spaceId` column on each table:

```
notes_metadata
  noteId   title      spaceId
  abc      Meeting    work-uuid
  def      Grocery    personal-uuid
```

One file is simpler to open, back up and sync than one database per space.

**The `spaces` table:** `spaceId` (UUID primary key, the only safe way to refer to a space), `displayName` (renameable, so never an id), `sortOrder`, `updatedAt` (picks the winner when devices disagree), `isDeleted` (so a deletion reaches other devices).

The first space is always id `00000000-0000-0000-0000-000000000001`, named `Default`. Fixing the id means two devices set up offline agree on it instead of each making their own "Default".

**The `account` id:** some things belong to the whole app, not to one space:

- daily notes (one per date)
- pinned daily blocks (`global_pinned`)
- calendar categories (one shared set)

Their rows use the special id `account` in the `spaceId` column (`ACCOUNT_SPACE_ID` in `SpaceEntity.kt`). There is no `account` row in `spaces`, so it never shows in the space list and can't be deleted. Deleting a space never touches it.

Calendar events also belong to the whole app, but their table has no `spaceId` column at all. Dated checkboxes in regular notes still belong to their note's space.

Older installs kept daily notes and categories per space. On every launch, `NoteRepository.moveDailyNotesAndCategoriesToAccount` moves them into `account`:

- Daily notes with the same date become one note. The oldest note's blocks come first, then the others'.
- Categories with the same name become one. The extra ones are soft-deleted, and every checkbox, calendar row and to-do day change that used them now points to the one that stays.

Once everything is in `account`, this step does nothing.

**Sub-notes follow their parent:** a sub-note (`isSubNote = 1`) is a note that lives inside another note: the note behind an embedded canvas, a database and its rows, or a linked sub-page from Tasks. It is saved in the same space as the note it was made from, so one made inside a daily note lives in `account`.

Older sub-notes may still sit in a regular space. The launch step above, and the merge after every sync, move a sub-note into `account` when only `account` notes point to it (through a canvas, database or linked-note block, even nested ones). A database moves together with all its rows.

A moved note gets a new `updatedAt`, so sync carries the move to other devices. Both sync engines apply a newer `spaceId` that comes from the other device.

**The tasks Inbox:** new tasks from the Tasks screen go into one Inbox note in `account` with the fixed id `account-tasks-inbox` (`ACCOUNT_TASKS_INBOX_NOTE_ID` in `SpaceEntity.kt`). Because the id is fixed, two devices that each create it end up with one note whose blocks merge. Older per-space "Inbox" notes keep their tasks, and the Tasks screen shows them in the same Inbox group. Images, documents, bookmarks and shared items still use the per-space Inbox.

**Active space:** stored in preferences as `active_space_id`, touched only by `ActiveSpaceStore`. Never synced, because switching to Work on your laptop should not switch your phone.

**How the wall holds:** DAO queries take a `spaceId` argument, so the filter cannot be forgotten. The code will not compile without it.

```kotlin
@Query("SELECT * FROM notes_metadata WHERE spaceId = :spaceId AND isDaily = 0 …")
fun getAllNotes(spaceId: String): Flow<List<NoteMetadataEntity>>
```

Repositories pass the active space in, so screens never handle space ids. Daily notes and categories use `account` instead. Calendar reads go through `CalendarItemsSource`, which reads events, to-dos from every space and birthdays, then hides the categories, spaces and to-dos the user turned off in calendar settings. Queries that read every space on purpose end in `AcrossSpaces`, used by sync and backup.

## Tables

### Notes

`notes_metadata` is one row per note: title, icon, folder, favourite, cover, timestamps. No content, so lists and search stay fast. Four flags say what a note is:

- `isDaily` + `dateString` — a journal entry for one day
- `isSubNote` — a note inside another note
- `isTemplate` — a blueprint, hidden from normal lists
- `trashedAt` — in the trash, still recoverable

The `filePath` column is left over from an older design and is unused. Every write sets it to `""`.

`note_blocks` holds the content, one row per block:

```kotlin
data class NoteBlockEntity(
    val blockId: String,
    val noteId: String,
    val position: String,
    val movedAt: Long,
    val blockDataJson: String,
    val updatedAt: Long,
    val isDeleted: Boolean
)
```

- `blockDataJson` is the whole block as JSON, so a new block type needs no schema change. SQL cannot look inside it, so content search is a `LIKE` on the text.
- `position` is the block's place, as short text that sorts like dictionary words. Blocks are sorted by `position`, then `blockId`. `movedAt` is when the place last changed, 0 if never.
- `isDeleted` keeps the row instead of removing it. That makes undo work and stops sync from adding the block back.
- `noteId` has `ON DELETE CASCADE`, so deleting a note deletes its blocks.
- There is no `spaceId`. A block belongs to its note's space. Queries starting from blocks must join back to `notes_metadata` to filter by space, or Personal search finds Work notes.

### Organising

`folders` (a tree via `parentFolderId`) and `global_tags` — per space. `calendar_categories` — one shared set, stored under `account`.

`database_templates` holds saved table layouts, columns and views only, never rows. Not per space, because a layout is a tool, not content.

### Calendar

The calendar shows two kinds of item. An event lives only in the calendar. A to-do is a checkbox block in a note or daily page. `docs/calendar-events-and-tasks-design.md` has the full design.

`calendar_events` is the original of every event, one row per event: title, start, duration, all-day span, repeat, category, place, link, notes and people. There is no done state and no `spaceId`. `isDeleted` and `updatedAt` let a delete reach other devices. Only `CalendarEventRepository` writes it.

`calendar_event_changes` stores changes to one day of a repeating event, keyed `(eventId, occurrenceDate)`: cancelled, moved, or a field changed for that day. It also has `isDeleted` and `updatedAt`. Only `CalendarEventRepository` writes it.

`calendar_tasks` is a copy, not the original. Every checkbox in a daily page, and every checkbox with a date in a regular note, is flattened here so the calendar can search by date without opening every note. Only the note save path (`syncCalendarTasks`) writes it, and it is rebuilt on every save. `noteId` is the real note id, also for daily pages, and the day is in `targetDate`. The calendar shows only rows with a time. Undated daily checkboxes stay here for the Daily screen and the Tasks screen. `isInProgress` copies `CheckboxBlock.countsAsInProgress`, so it is only set while the to-do is marked in progress and not repeating. Checking a to-do clears its mark: every check-off goes through `CheckboxBlock.withChecked`, which also clears `completedAt` when it unchecks. Marking a done to-do in progress unchecks it through `CheckboxBlock.withInProgress`, the same way. Settings > Plugins > Reset clears every mark in place through `NoteRepository.clearInProgressMarks`, stamping each changed note so sync carries the reset.

`task_occurrence_changes` stores changes to one day of a repeating to-do, keyed `(blockId, occurrenceDate)`. A repeating to-do is a single block with a rule, expanded when read, so future days have no rows. Ticking, moving or cancelling one day is saved here. Rows are soft-deleted with `isDeleted`, so sync can see the delete. Only `CalendarTaskRepository` writes it, plus incoming sync and backup restore.

### Other tables

- `image_blocks`, `document_blocks`, `bookmark_blocks` — copies of media blocks so galleries and bookmark lists load fast. Same idea as `calendar_tasks`.
- `media_references` — maps `(noteId, fileName)` so the app knows which files are still used.
- `chat_sessions` — AI conversations, messages as JSON, per space.
- `self_host_deleted_notes` — remembers a permanent deletion. Without it another device cannot tell "deleted" from "never existed here".
- `self_host_deleted_api_configs` — the same for provider settings.
- `block_merge_bases` — the last copy of each text block that this device and the other sync side both had. Sync compares both sides against it to merge text edited on two devices. `noteId` has `ON DELETE CASCADE`.
- `inbox_item_states` — read and archived marks for inbox items. The items themselves aren't stored; each device builds them from the calendar and birthdays. A row is dropped 60 days after its item's day.
- `birthday_reminder_settings` — one row with the birthday reminder switch and time, so they sync.
- `plugin_settings` — one row per plugin turned on or off in Settings > Plugins, keyed by the plugin's saved id, so the switches sync.
- `new_item_defaults` — what new events and to-dos start with, so it syncs: one row each for the reminders of timed items (`timed_reminders`), the reminders of all-day items (`all_day_reminders`) and the length in minutes (`duration`).

## Media files

Files sit in a media folder (`~/.emberr/media` on desktop) and the database stores only the path.

The folder is flat, not split per space, so an image used in two spaces is stored once. `media_references` is the only link from a file to a note.

Unused media is cleaned up at launch only, never on delete, because undo can bring a block back and it still needs its image.

## AI index

One table, `block_metadata`: `block_id`, `note_id`, `space_id`, `chunk_text`, `embedding`.

`space_id` is repeated here on purpose. AI search compares a question against every vector, so the index filters by space itself instead of loading everything and asking the main database. Reads go through `getBlocksInSpaces` with the active space plus `account`, so a question in Personal can use daily notes but cannot be answered from a Work note.

## Encryption at rest

This differs by platform.

On Android both databases are encrypted with SQLCipher. The key is a random 32-byte passphrase in `emberr_db_key.bin`, itself encrypted by a master key held in the Android Keystore. It is generated once on first launch. If it cannot be decrypted the app refuses to start rather than making a new one, because a new key would leave every existing note unreadable.

On desktop neither database is encrypted. Room uses the bundled SQLite driver and the AI index uses a plain JDBC driver, both with no key. Anything with access to `~/.emberr/` can read your notes.

Separately, sync traffic and backup files are always encrypted with AES-GCM on both platforms.

## Migrations

The app has users, so every schema change needs a version bump and a migration, kept forever. The version is `APP_DATABASE_VERSION` in `AppDatabase.kt`, now 12. The schema of each version is exported to `shared/schemas/`.

- 1 to 9: `AutoMigration`s, some with a spec class in `DatabaseMigrations.kt`.
- 9 to 10: `GiveBlocksPositionsMigration` gives every block a sortable `position`.
- 10 to 11: `SeparateCalendarEventsFromTasksMigration` adds `calendar_events` and `calendar_event_changes`, renames `calendar_event_exceptions` to `task_occurrence_changes` and adds its `isDeleted` column, adds the `priority` and `isInProgress` columns to `calendar_tasks`, and rewrites its daily rows from the date to the real note id. Daily rows that match no daily note are removed. It also creates `inbox_item_states`, `birthday_reminder_settings` and `plugin_settings`.
- 11 to 12: automatic. Adds `reminderMinutesBefore` to `calendar_tasks` and `calendar_events`, and `overrideReminderMinutesBefore` to `task_occurrence_changes` and `calendar_event_changes`. The text is a list of minutes like `0,10,1440`. Null means one reminder at the start (or, for a changed day, the same as the other days), and an empty text means none. It also creates `new_item_defaults`, whose reminder rows use the same text.

Manual migrations are added in `DatabaseBuilder.android.kt` and `DatabaseBuilder.desktop.kt`. `AppDatabaseMigrationTest` checks each upgrade.

## Rules to follow

- Use `@Upsert` on `notes_metadata`, never `OnConflictStrategy.REPLACE`. REPLACE deletes the row first, the cascade fires, and all the note's blocks are lost.
- Always set `NoteBlock.updatedAt`. It defaults to `0L`, which looks very old, so sync always picks the other device's copy.
- Look up daily notes by `(spaceId, dateString)`, never by id. Two devices can each create a row for the same day before syncing.
- Never write to `calendar_tasks`, `image_blocks`, `document_blocks` or `bookmark_blocks`. They are rebuilt from blocks, so edits are lost on the next save.
- Write `calendar_events` and `calendar_event_changes` only through `CalendarEventRepository`. It also schedules event reminders and asks for a sync.
- Treat a query without `spaceId` as a leak. If it truly needs every space, name it `AcrossSpaces`.
