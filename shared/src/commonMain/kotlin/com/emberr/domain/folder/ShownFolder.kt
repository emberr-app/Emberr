// The rule for which folder a note or subfolder is shown in: its saved folder, or the top level when that folder is deleted or missing.
package com.emberr.domain.folder

import com.emberr.data.local.room.entity.FolderEntity
import com.emberr.data.local.room.entity.NoteMetadataEntity

/** Collects the ids of the folders that aren't deleted, grouped by the space they are in. */
fun liveFolderIdsBySpace(folders: List<FolderEntity>): Map<String, Set<String>> =
    folders
        .filter { folder -> !folder.isDeleted }
        .groupBy { folder -> folder.spaceId }
        .mapValues { (_, foldersInSpace) -> foldersInSpace.map { folder -> folder.folderId }.toSet() }

/** Returns the saved folder's id while that folder is live, or null, the top level, when it is deleted or missing. */
fun shownFolderId(savedFolderId: String?, liveFolderIds: Set<String>): String? =
    if (savedFolderId in liveFolderIds) savedFolderId else null

/** Returns the folder this note is shown in, looking only at live folders of the note's own space; null is the top level. */
fun NoteMetadataEntity.shownFolderId(liveFolderIdsPerSpace: Map<String, Set<String>>): String? =
    shownFolderId(folderId, liveFolderIdsPerSpace[spaceId].orEmpty())

/** Returns the folder this subfolder is shown in, looking only at live folders of its own space; null is the top level. */
fun FolderEntity.shownParentFolderId(liveFolderIdsPerSpace: Map<String, Set<String>>): String? =
    shownFolderId(parentFolderId, liveFolderIdsPerSpace[spaceId].orEmpty())
