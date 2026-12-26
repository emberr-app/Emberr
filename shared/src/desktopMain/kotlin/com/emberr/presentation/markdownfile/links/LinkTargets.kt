// Finds the lines such as "[1]: https://emberr.app" that give the addresses of links written as "[my site][1]".
package com.emberr.presentation.markdownfile.links

import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.remember
import com.emberr.presentation.markdownfile.preview.MarkdownLines
import com.emberr.presentation.markdownfile.preview.linkDefinitionLine
import com.emberr.presentation.markdownfile.sections.FileSection
import com.emberr.presentation.markdownfile.sections.MarkdownFileState

private const val DEFINITION_HINT = "]:"
private val spacesBetweenWords = Regex("""\s+""")

/** The addresses a file gives to its links, by name, and the names of its footnotes. */
data class LinkTargets(
    private val addressByName: Map<String, String> = emptyMap(),
    private val footnoteNames: Set<String> = emptySet()
) {

    /** Returns the address with a name, or null when the file has none; capital letters don't matter. */
    fun addressFor(name: String): String? = addressByName[comparableNameOf(name)]

    /** Whether the file has a footnote with a name. */
    fun hasFootnote(name: String): Boolean = comparableNameOf(name) in footnoteNames
}

/** One "[name]: address" line; textBeforeAddress is everything up to the address, which can have "<" and ">" around it. */
data class LinkDefinition(val textBeforeAddress: String, val name: String, val writtenAddress: String) {
    val address: String get() = writtenAddress.removeSurrounding("<", ">")
}

/** Reads a line that gives a link its address, or returns null for any other line. */
fun linkDefinitionIn(lineText: String): LinkDefinition? {
    if (DEFINITION_HINT !in lineText) return null
    val match = linkDefinitionLine.matchEntire(lineText) ?: return null
    val (textBeforeAddress, name, writtenAddress) = match.destructured
    return LinkDefinition(textBeforeAddress, name, writtenAddress)
}

/** Collects the link addresses and footnotes; code counts too when the sections can start or end in the middle of it. */
fun linkTargetsIn(sections: List<FileSection>, includesCode: Boolean = false): LinkTargets {
    val lines = sections
        .filter { section -> DEFINITION_HINT in section.text }
        .flatMap { section -> unquotedLinesIn(section, includesCode) }
    return LinkTargets(addressByNameIn(lines), footnoteNamesIn(lines))
}

/** Returns the lines of a section without their ">" marks, and without the lines of code unless they are asked for. */
private fun unquotedLinesIn(section: FileSection, includesCode: Boolean): List<String> {
    val lines = MarkdownLines(section.text)
    val lineIndexes = if (includesCode) lines.all.indices.toList() else lines.indexesOutsideCode(isStartOfFile = section.start == 0)
    return lineIndexes.map { lineIndex -> lines.unquotedTextOf(lineIndex) }
}

/** Collects the link addresses; when a name is used twice, the first one counts. */
private fun addressByNameIn(lines: List<String>): Map<String, String> {
    val addressByName = mutableMapOf<String, String>()
    for (line in lines) {
        val definition = linkDefinitionIn(line) ?: continue
        addressByName.putIfAbsent(comparableNameOf(definition.name), definition.address)
    }
    return addressByName
}

/** Collects the names of the footnotes that have a note. */
private fun footnoteNamesIn(lines: List<String>): Set<String> =
    lines.mapNotNull { line -> footnoteNameIn(line) }.map { name -> comparableNameOf(name) }.toSet()

/** Keeps the file's link addresses and footnotes up to date; what reads them is only redrawn when one of them changes. */
@Composable
fun rememberLinkTargets(state: MarkdownFileState): State<LinkTargets> =
    remember(state) { derivedStateOf { linkTargetsIn(state.sections.all, includesCode = !state.showsPreview) } }

/** Writes a name so that capital letters and extra spaces make no difference. */
internal fun comparableNameOf(name: String): String = name.trim().replace(spacesBetweenWords, " ").lowercase()
