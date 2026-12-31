# How sync merges data

Emberr does not use a CRDT. When two devices have different versions of the same thing, the app picks or combines them with simple rules. It works the same for LAN, self-host and Emberr Cloud.

## Rule 1: the newer one wins

Every row has an `updatedAt` time. If both devices have the same row, the one with the bigger `updatedAt` is kept. A row that exists on only one device is kept as it is.

Deleted blocks are not removed. They are marked `isDeleted` so the other device learns about the delete. A newer edit still beats an older delete.

## Rule 2: notes are merged block by block

A note is a list of blocks. Each block is compared with the block that has the same id on the other device.

- Block on one device only: keep it.
- Database block: merge setting by setting, so a column rename on one device and a width change on another both survive.
- Text block, or a Text property, that both devices changed: merge the text (see below).
- Table block that both devices changed: merge it row by row and column by column (see "Tables").
- Any other block: the newer block wins.
- Order: each block keeps its own place (its spot in the note and its indent) and the time it was last moved. For each block, the newer move wins, so two devices moving different blocks keep both moves. If both moved it at the same moment, the newer note wins.
- Columns: a row of columns is saved as ordinary blocks, a row marker and one column marker per column, each with its own place, moved time and indent, so they merge like any other block. If a merge leaves the shape broken (for example a block between two markers), the note is shown repaired when it opens and saved repaired on the next edit (`withValidColumnShape`).

A canvas is not a block inside the note. It is a note of its own, and each box, arrow and drawn stroke is merged on its own: the newer version of each item wins, so two people moving different boxes both keep their moves.

## Rule 3: merge text when both devices edited it

If the newer block simply won, the other device's edit would be lost. So for text blocks we merge the text with three versions:

- **base**: the block when both devices last had the same copy
- **mine**: the local block
- **theirs**: the other device's block

The app finds what changed from base to mine and from base to theirs, then applies both.

Example. Base: `Buy milk and eggs`.
- Phone: `Buy oat milk and eggs`
- Laptop: `Buy milk and eggs please`
- Result: `Buy oat milk and eggs please`

How it works:
- Text is split into words, spaces and punctuation, so two edits never mix letters inside one word.
- Edits in different places are both kept.
- Both devices added text at the same spot: keep both, older one first.
- One device deleted text and the other typed inside it: keep the delete and the new typing.
- Both changed the same word differently: the newer one wins that word only.
- Too many words in conflict: skip the merge and let the newer block win.
- Bold and links follow the text. The other fields (block type, checked) come from the newer block. The indent is part of the block's place, so it follows the Order rule.
- The merged block gets `updatedAt` of the newest side plus 1, so it beats both originals on every device.

The code is in `BlockTextMerge.kt`.

## Tables

Every table row and column has a hidden id, so the app knows a row is the same row even after it moves. Tables saved before ids existed use their position as the id (`row-0`, `column-0`) until someone adds, deletes or moves a row or column.

With a base, the merge goes row by row and column by column:

- Different cells edited: both edits are kept.
- The same cell edited on both devices: the text is merged word by word, like a paragraph.
- A row or column added on one device: kept.
- A row or column deleted on one device and edited on the other: kept. If nobody edited it, it is deleted.
- Rows or columns moved: if only one device moved them, that order wins. If both did, the newer device's order wins.
- Cell, row and column colors: a color changed on one device only is kept. If both changed the same one, the newer wins.
- Bold and links inside a cell move with the cell text.
- Column widths are not synced between devices. Each device keeps its own, by column id.

The merge is skipped (the newer table wins whole) when there is no base, when only one device changed the table, or when the ids cannot be trusted. That happens when a table without ids changed its number of rows or columns, which is how a table from before this feature looks if it was reshaped on one device.

The code is in `TableBlockMerge.kt`. Ids are in `TableShape.kt`.

## Databases

A database is three layers, and each one merges on its own:

- **The database block** holds the settings: columns, widths, formulas, color rules, cell colors and views. Each setting has its own time. Two devices changing different settings keep both. If both change the same setting, the newer wins.
- **Each row is a note of its own.** Rows sync like any other note, so two devices editing different rows never conflict, and two new rows are both kept. A row's title, folder and icon have their own times.
- **Each cell is a property block in its row's note.** Two cells in the same row are both kept. A Text cell edited on both devices is merged word by word. Other cell types (date, tags, number, checkbox, single choice) take the newer value.

A view is saved in six parts: appearance, hidden columns, grouping, row order, filters and sorts. Each part has its own time. One device adding a filter and another reordering rows in the same view keeps both. If both change the same part, the newer wins that part only. A view saved before part times existed still lets the newer copy win whole.

A column removed on one device comes back if a cell in it that holds a value was edited on the other device after the removal. This is checked when the database is shown, and the column returns with its default settings (its width, formula and filters stay removed).

A row moved to the trash on one device and edited on the other: the edit is always kept. The row is in the trash or not depending on which device saved the note last.

## Calendar events and to-do days

A calendar event is not a block. It is a row in `calendar_events`, and each changed day of a repeating event is a row in `calendar_event_changes`. The sync unit is an event together with its day changes.

- The event row and each day change, keyed `(eventId, occurrenceDate)`, merge on their own. The newer `updatedAt` wins, so two devices editing different days of one event keep both edits.
- Tie rule: when both copies have the same `updatedAt`, the copy whose JSON text sorts higher wins. Every device compares the same text, so all of them keep the same copy. The reminder list is left out of that text and compared last, and a copy without a list loses: older app versions drop the list when they send an event back.
- A delete is a row with `isDeleted`. It wins only when it is newer. A day change that is newer than the event's delete does not bring the event back.
- Incoming rows are saved through `CalendarEventRepository.applyIncomingEventsWhileSyncLockHeld`. It keeps their times, so nothing is sent back, and it sets the event's reminders right away.
- Every engine and backup restore use the same rules (`CalendarEventSyncMerge.kt`).

How each sync sends events:

| Sync | Events | Version |
|---|---|---|
| LAN | One `EVENT` envelope per event row and one `EVENT_CHANGE` envelope per day change | LAN schema 6 |
| Self-host | One encrypted file per event with its day changes, `calendar_events/event_<id>.enc`, manifest entry type `EVENT` | manifest 5 |
| Cloud | One inline `EVENT` item per event with its day changes, in the account stream | `EVENT_PAYLOAD_VERSION` 1 |

Calendar-file events made from old to-dos keep their old times, so they can be older than the last sync. LAN therefore also sends every event whose id matches a block deleted since the last sync, and every calendar-file event that starts on a daily note deleted since then, whatever its own `updatedAt`. Self-host decides whether an event file changed by its `contentFingerprint` (SHA-256 of the payload JSON) in the manifest entry, not by its newest time, for the same reason.

Changes to one day of a repeating to-do are rows in `task_occurrence_changes`, keyed `(blockId, occurrenceDate)`. Each row merges on its own and the newer one wins. When the other copy is the same except for a missing reminder list, the local list is kept. These rows carry `isDeleted`, so a removed day change reaches other devices. LAN and self-host keep their old wire names: LAN `EVENT_EXCEPTION` (it is also saved in `unapplied_sync_changes`) and self-host `event_exceptions.json`. The cloud lists field is `taskOccurrenceChanges`. Cloud `LISTS_PAYLOAD_VERSION` is 2 because of the new field.

## Inbox marks and birthday reminder settings

Only the read and archived marks sync, not the inbox items. Each mark is one row, keyed by its item, and the newest change wins. Don't change these keys, or saved marks stop matching their items:

- Timed to-do or event: `task|<blockId>|<occurrenceDate>` or `event|<eventId>|<occurrenceDate>`
- All-day to-do or event: the same, plus `|<shownDate>` for each day it's shown
- Birthday: `birthday|<personNoteId>|<date>`

Marks older than 60 days are dropped, and ignored when they arrive. The birthday reminder switch and time are one row that merges the same way.

LAN sends one envelope per changed row. Self-host uses `inbox_item_states.json` and `birthday_reminder_settings.json`. Cloud puts both in the account lists item. Restoring a backup doesn't bring either back.

## Plugin switches

Each plugin in Settings > Plugins is one row in `plugin_settings`, keyed by the plugin's saved id (`in_progress_todos`). The newest change wins, a tie goes to the remote copy. Rows with an id this version doesn't know are kept and sent on, so a newer device's plugins survive. Turning a plugin off only hides it; the data it saved in notes stays. A plugin with no row uses its default: Smart Math and Tabs are on, the others are off.

LAN sends one `PLUGIN_SETTING` envelope per changed row. Self-host uses `plugin_settings.json`. Cloud puts the rows in the account lists item as `pluginSettings`. Restoring a backup doesn't bring them back.

## Defaults for new items

The reminders and duration new events and to-dos start with are rows in `new_item_defaults`: `timed_reminders`, `all_day_reminders` and `duration`. Each row merges on its own: the newest change wins, a tie goes to the remote copy. They are only read when an item is made, first gets a date, or switches between timed and all day, so a synced change never touches items that already exist.

LAN sends one `NEW_ITEM_DEFAULT` envelope per changed row. Self-host uses `new_item_defaults.json`. Cloud puts the rows in the account lists item as `newItemDefaults`. Restoring a backup doesn't bring them back.

## Credential keys

The keys that unlock credentials cards merge by key id and are only ever added. No sync deletes or replaces a key on a device, and what gets sent is decided by key ids, never by a key's time.

LAN sends one `CREDENTIAL_KEY` envelope per key. Self-host uses `credential_keys.json`. Cloud uses one inline `CREDENTIAL_KEYS` item in the account stream (`CREDENTIAL_KEYS_PAYLOAD_VERSION` 1), synced before any note. Cloud always sends its own list plus the keys it lacks, so a device that cannot read its keys never shortens the list. Backups carry the keys, and restoring one adds them.

## When the merge runs

| Situation | What happens |
|---|---|
| Texts are the same | Newer block wins |
| No base saved | Newer block wins |
| Only one device changed the block | Newer block wins |
| Both devices changed the block | Text merge |

A block with no base loses the other device's edit if both devices edited it. This is rare, see "Where bases come from".

## Where bases come from

Bases are in the Room table `block_merge_bases`, one row per text block, Text property or table. A base is the last copy both sides had. It is saved:

- after a merge, right away: the other side's copy of each block, even when the merged result is different. The other side has that copy, and this device has just merged it in.
- after a push that worked: every block we sent.

An older version never replaces a newer base. The code is in `BlockMergeBases.kt`.

If the base were too old, both sides would look like they added the same text, and the merge would keep it twice ("Buy milk and egs and eggs").

**LAN** has one more step. The desktop answers a fetch but can't know whether the phone received it. So each note is sent with the sender's bases (`mergeBasesJson` in `SyncEnvelope`), and the receiver uses the newer of the sent base and its own, for each block. An older app version doesn't send the field, so the receiver then uses only its own bases. Two kinds of bases are not sent, because the other device may never have had that copy:

- all of them on the first sync after pairing
- bases not newer than the note's last self-hosted sync

**Self-host** saves no base from the old per-space daily files. They are not the server's current copy of the daily note.

A base is deleted when its block is deleted. Notes that already existed when the app moved to database v9 got bases from `SeedBlockMergeBasesSpec`, except notes with unsent edits.

## Differences between the three syncs

**Self-host and Cloud** use `selfhost/merge/NoteMergeHelper.kt`.
- Before uploading, the app downloads the server copy, merges, then uploads. This stops one device overwriting the other.
- If the server refuses the upload, the app tries again up to 2 more times.
- Self-host only: after a text merge the note's `updatedAt` is raised by 1. Otherwise the other device would think nothing changed and never download the merged text.

**LAN** uses `sync/NoteMergeHelper.kt`. The desktop is the server and the phone is the client. The phone sends its changes and the desktop merges them, then the phone fetches the desktop's changes and merges them. A note gets its first base on its first LAN sync after the update.

## Known limitations

- If you keep typing in a paragraph while a merge changes it, your typing can overwrite the merge. The editor waits for a typing pause before it reloads from sync, but this case is not fixed.
- Properties other than Text (phone, email, link, number, formula, dates, tags, people) are not merged. The newer one wins.
- Text inside one canvas box is not merged by word. The newer version of that box wins.
- Two devices moving the same block before syncing keep only the newer move.
- Two devices changing the same part of a database view (for example both reordering rows) keep only the newer change.
- When two devices both reorder the same table before syncing, only the newer device's order is kept. Nothing is deleted.
- Older app versions cannot sync tables with ids. The sync versions were raised (LAN 4, self-host manifest 3, note payload 2), so they ask for an update.
- Older app versions can't sync block places. The sync versions were raised again (LAN 5, self-host manifest 4, note payload 3), so they ask for an update.
- Older app versions can't sync calendar events. The sync versions were raised again (LAN 6, self-host manifest 5, cloud lists payload 2), so they ask for an update.
- A device that deleted an old calendar-file to-do before updating can see it come back as an event from a device that converted it first. The converted event is a new row, so the block delete does not cover it.

## Tests

`./gradlew :shared:desktopTest --tests "*BlockTextMerge*" --tests "*BlockMergeBases*" --tests "*TableBlockMerge*" --tests "*TableShape*" --tests "*CalendarEventSyncMerge*" --tests "*SyncListMerge*" --tests "*InboxItemStateStore*" --tests "*InboxReminders*"`
