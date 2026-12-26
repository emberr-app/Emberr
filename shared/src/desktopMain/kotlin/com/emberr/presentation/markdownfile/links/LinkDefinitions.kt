// Finds the lines such as "[1]: https://emberr.app" that give the addresses of links written as "[my site][1]".
package com.emberr.presentation.markdownfile.links

import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.remember
import com.emberr.presentation.markdownfile.preview.MarkdownLines
import com.emberr.presentation.markdownfile.preview.linkDefinitionLine
import com.emberr.presentation.markdownfile.preview.quotePrefix
import com.emberr.presentation.markdownfile.sections.FileSection
import com.emberr.presentation.markdownfile.sections.MarkdownFileState

private const val DEFINITION_HINT = "]:"
private val spacesBetweenWords = Regex("""\s+""")

/** The addresses a file gives to its links, by name. */
data class LinkDefinitions(private val addressByName: Map<String, String> = emptyMap()) {

    /** Returns the address with a name, or null when the file has none; capital letters don't matter. */
    fun addressFor(name: String): String? = addressByName[comparableNameOf(name)]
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

/** Collects the link addresses outside of code; when a name is used twice, the first one counts. */
fun linkDefinitionsIn(sections: List<FileSection>): LinkDefinitions {
    val addressByName = mutableMapOf<String, String>()
    for (section in sections) {
        if (DEFINITION_HINT !in section.text) continue
        val lines = MarkdownLines(section.text)
        for (lineIndex in lines.indexesOutsideCode(isStartOfFile = section.start == 0)) {
            val lineText = lines.textOf(lines.all[lineIndex]).replace(quotePrefix, "")
            val definition = linkDefinitionIn(lineText) ?: continue
            addressByName.putIfAbsent(comparableNameOf(definition.name), definition.address)
        }
    }
    return LinkDefinitions(addressByName)
}

/** Keeps the file's link addresses up to date; what reads them is only redrawn when one of them changes. */
@Composable
fun rememberLinkDefinitions(state: MarkdownFileState): State<LinkDefinitions> =
    remember(state) { derivedStateOf { linkDefinitionsIn(state.sections.all) } }

/** Writes a name so that capital letters and extra spaces make no difference. */
private fun comparableNameOf(name: String): String = name.trim().replace(spacesBetweenWords, " ").lowercase()
