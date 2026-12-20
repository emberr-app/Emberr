// Names a duplicated note "Title (n)" with the first number no other note in its folder uses.
package com.emberr.domain.duplicate

private val copyNumberAtEnd = Regex("""^(.*) \((\d+)\)$""")

/** Returns the copy's title, or the empty title unchanged so an untitled copy still shows as Untitled. */
fun duplicateNoteTitle(sourceTitle: String, titlesInSameFolder: Set<String>): String {
    if (sourceTitle.isEmpty()) return sourceTitle
    val baseTitle = titleWithoutCopyNumber(sourceTitle, titlesInSameFolder)
    var copyNumber = 1
    while ("$baseTitle ($copyNumber)" in titlesInSameFolder) copyNumber++
    return "$baseTitle ($copyNumber)"
}

/** Drops a "(n)" at the end only when the title before it is also in the folder, so "Trip (2024)" keeps its year. */
private fun titleWithoutCopyNumber(title: String, titlesInSameFolder: Set<String>): String {
    val match = copyNumberAtEnd.matchEntire(title) ?: return title
    val titleBeforeNumber = match.groupValues[1]
    return if (titleBeforeNumber in titlesInSameFolder) titleBeforeNumber else title
}
