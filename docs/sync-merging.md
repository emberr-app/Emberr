# How sync merges data

Emberr does not use a CRDT. When two devices have different versions of the same thing, the app picks or combines them with simple rules. It works the same for LAN, self-host and Emberr Cloud.

## Rule 1: the newer one wins

Every row has an `updatedAt` time. If both devices have the same row, the one with the bigger `updatedAt` is kept. A row that exists on only one device is kept as it is.

Deleted blocks are not removed. They are marked `isDeleted` so the other device learns about the delete. A newer edit still beats an older delete.

## Rule 2: notes are merged block by block

A note is a list of blocks. Each block is compared with the block that has the same id on the other device.

- Block on one device only: keep it.
- Database block: merge setting by setting, so a column rename on one device and a width change on another both survive.
- Text block that both devices changed: merge the text (see below).
- Any other block: the newer block wins.
- Order: the newer note decides it.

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
- Bold and links follow the text. The other fields (block type, checked, indent) come from the newer block.
- The merged block gets `updatedAt` of the newest side plus 1, so it beats both originals on every device.

The code is in `BlockTextMerge.kt`.

## When the merge runs

| Situation | What happens |
|---|---|
| Texts are the same | Newer block wins |
| No base saved | Newer block wins |
| Only one device changed the block | Newer block wins |
| Both devices changed the block | Text merge |

A block with no base loses the other device's edit if both devices edited it. This is rare, see "Where bases come from".

## Where bases come from

Bases are in the Room table `block_merge_bases`, one row per text block. A base is saved only when we know both devices have the same block:

- after a pull, for blocks where the result equals the other device's copy
- after a push that worked, for every block we sent

A base is deleted when its block is deleted. Notes that already existed when the app moved to database v9 got bases from `SeedBlockMergeBasesSpec`, except notes with unsent edits.

## Differences between the three syncs

**Self-host and Cloud** use `selfhost/merge/NoteMergeHelper.kt`.
- Before uploading, the app downloads the server copy, merges, then uploads. This stops one device overwriting the other.
- If the server refuses the upload, the app tries again up to 2 more times.
- Self-host only: after a text merge the note's `updatedAt` is raised by 1. Otherwise the other device would think nothing changed and never download the merged text.

**LAN** uses `sync/NoteMergeHelper.kt`. The desktop is the server and the phone is the client. The phone sends its changes and the desktop merges them, then the phone fetches the desktop's changes and merges them. A note gets its first base on its first LAN sync after the update.

## Known problems

- If you keep typing in a paragraph while a merge changes it, your typing can overwrite the merge. The editor waits for a typing pause before it reloads from sync, but this case is not fixed.
- Table cells, canvas content and block order are not merged by text. The newer one wins.
- Older app versions only do "newer wins".

## Tests

`./gradlew :shared:desktopTest --tests "*BlockTextMerge*"`
