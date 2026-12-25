// Works out which imported note or attachment each link in an imported file points to.
package com.emberr.domain.importer

private val noteFileExtensions = ImportPaths.markdownNoteExtensions.map { extension -> ".$extension" }

/** Finds the targets of links among the imported files. */
class ImportedLinkTargets(
    private val noteIdsByPath: Map<String, String>,
    attachmentPaths: Collection<String>
) {

    private val notePaths = PathLookup(noteIdsByPath.keys)
    private val attachmentLookup = PathLookup(attachmentPaths)

    /** Returns a resolver that reads links as written in the given note. */
    fun resolverFor(notePath: String): ImportLinkResolver {
        val noteFolder = ImportPaths.folderOf(notePath)
        return object : ImportLinkResolver {
            /** Returns the id of the note the link points to, with or without the file ending. */
            override fun noteIdFor(linkTarget: String): String? =
                notePaths.find(noteFolder, linkTarget, extensionsToTry = noteFileExtensions)?.let(noteIdsByPath::get)

            /** Returns the path of the attachment the link points to. */
            override fun attachmentPathFor(linkTarget: String): String? =
                attachmentLookup.find(noteFolder, linkTarget, extensionsToTry = emptyList())
        }
    }
}

/** Finds which of the given notes a link points to. */
internal class NotePathFinder(notePaths: Collection<String>) {

    private val notePathLookup = PathLookup(notePaths)

    /** Returns the path of the linked note, or null when there is none. */
    fun notePathLinkedFrom(fromNotePath: String, linkTarget: String): String? =
        notePathLookup.find(ImportPaths.folderOf(fromNotePath), linkTarget, extensionsToTry = noteFileExtensions)
}

/** Finds which of the given attachments a link points to. */
internal class AttachmentPathFinder(attachmentPaths: Collection<String>) {

    private val attachmentPathLookup = PathLookup(attachmentPaths)

    /** Returns the path of the linked attachment, or null when there is none. */
    fun attachmentPathLinkedFrom(fromNotePath: String, linkTarget: String): String? =
        attachmentPathLookup.find(ImportPaths.folderOf(fromNotePath), linkTarget, extensionsToTry = emptyList())
}

/** Looks up files by path or by name alone, ignoring upper and lower case. */
private class PathLookup(paths: Collection<String>) {

    private val pathsByLowercasePath = paths.groupBy { it.lowercase() }
    private val pathsByLowercaseName = paths.groupBy { fileNameOf(it).lowercase() }
    private val pathsByLowercaseNameWithoutExtension = paths.groupBy { fileNameOf(it).substringBeforeLast('.').lowercase() }

    /** Tries the link from the note's folder, then from the top, then by file name, preferring the note's own folder and short paths. */
    fun find(fromFolder: String, linkTarget: String, extensionsToTry: List<String>): String? {
        val target = linkTarget.trim()
        if (target.isEmpty()) return null

        val joinedPaths = listOfNotNull(joinPaths(fromFolder, target), joinPaths("", target)).distinct()
        for (joinedPath in joinedPaths) {
            val candidates = listOf(joinedPath) + extensionsToTry.map { extension -> joinedPath + extension }
            candidates.firstNotNullOfOrNull { candidate -> pathsByLowercasePath[candidate.lowercase()]?.firstOrNull() }
                ?.let { return it }
        }

        val targetName = fileNameOf(target).lowercase()
        val sameNamePaths = pathsByLowercaseName[targetName]
            ?: pathsByLowercaseNameWithoutExtension[targetName]
                ?.filter { path -> extensionsToTry.any { extension -> path.endsWith(extension, ignoreCase = true) } }
                ?.takeIf { it.isNotEmpty() }
            ?: return null
        return sameNamePaths.minWithOrNull(
            compareBy<String>({ ImportPaths.folderOf(it) != fromFolder }, { it.length }, { it })
        )
    }
}

/** Returns the last part of the path. */
private fun fileNameOf(path: String): String = path.substringAfterLast('/')

/** Follows the target from the folder, or returns null when it leads above the top. */
private fun joinPaths(folder: String, target: String): String? {
    val segments = mutableListOf<String>()
    if (!target.startsWith('/')) segments += folder.split('/').filter { it.isNotEmpty() }
    for (segment in target.split('/')) {
        when (segment) {
            "", "." -> Unit
            ".." -> if (segments.isEmpty()) return null else segments.removeAt(segments.lastIndex)
            else -> segments += segment
        }
    }
    return segments.joinToString("/").takeIf { it.isNotEmpty() }
}
