// The questions asked while gathering the files that uploaded notes link to, and the answer to them.
package com.emberr.domain.importer.linked

/** Something only the person can decide about the linked files. */
sealed interface LinkedFilesQuestion {
    /** Asks whether to import the linked notes that were found. */
    data class ImportLinkedNotes(val noteCount: Int) : LinkedFilesQuestion

    /** Asks for the folder that holds the linked attachments and notes. */
    data class ChooseFolder(val attachmentCount: Int, val noteCount: Int) : LinkedFilesQuestion
}

/** What the person chose: the folder when one was asked for, and whether linked notes come along. */
class LinkedFilesAnswer(val folderLocation: String?, val importsLinkedNotes: Boolean)
