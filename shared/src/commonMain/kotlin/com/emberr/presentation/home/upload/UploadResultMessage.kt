// The short message shown after uploading files from the new note menu.
package com.emberr.presentation.home.upload

import com.emberr.domain.importer.ImportResult
import emberr.shared.generated.resources.Res
import emberr.shared.generated.resources.import_markdown_failed_files
import emberr.shared.generated.resources.import_markdown_imported_notes
import emberr.shared.generated.resources.message_import_stopped_early
import org.jetbrains.compose.resources.getPluralString
import org.jetbrains.compose.resources.getString

/** Returns the number of added notes and the files that failed on separate lines, or null when at most one note was added and nothing failed. */
suspend fun uploadResultMessage(result: ImportResult, skippedNames: List<String>): String? {
    val failedNames = buildList {
        addAll(skippedNames)
        addAll(result.failedNames)
        if (result.stoppedEarly) add(getString(Res.string.message_import_stopped_early))
    }
    val lines = buildList {
        if (result.importedNoteCount > 1) {
            add(getPluralString(Res.plurals.import_markdown_imported_notes, result.importedNoteCount, result.importedNoteCount))
        }
        if (failedNames.isNotEmpty()) {
            add(getString(Res.string.import_markdown_failed_files, failedNames.size, failedNames.joinToString(", ")))
        }
    }
    if (lines.isEmpty()) return null
    return lines.joinToString("\n")
}
