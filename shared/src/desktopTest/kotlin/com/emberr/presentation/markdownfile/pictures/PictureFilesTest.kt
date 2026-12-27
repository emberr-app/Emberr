// Checks which files the pictures of a text file may come from.
package com.emberr.presentation.markdownfile.pictures

import com.emberr.presentation.markdownfile.files.markdownAddressOf
import com.emberr.presentation.markdownfile.links.LinkTargets
import com.emberr.presentation.markdownfile.links.linkTargetsIn
import com.emberr.presentation.markdownfile.links.localFileFor
import com.emberr.presentation.markdownfile.preview.SourceRange
import com.emberr.presentation.markdownfile.sections.fileSectionsOf
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** Tests how picture addresses turn into files. */
class PictureFilesTest {

    private val folder = File("notes")
    private val noTargets = LinkTargets()

    /** Addresses are read the way Markdown apps write them. */
    @Test
    fun picturesAreFoundBesideTheFile() {
        val lines = listOf(
            "![](my%20photo.png)",
            "![a](<my photo.png> \"title\")",
            "![[my photo.png|300]]",
            "[![a](my%20photo.png)](https://emberr.app)"
        )
        for (line in lines) {
            val address = pictureLineIn(line, noTargets)?.address.orEmpty()
            assertEquals(File(folder, "my photo.png"), localFileFor(address, folder))
        }
        assertNull(pictureLineIn("words ![](photo.png)", noTargets))
    }

    /** A picture can get its address from another line; when its words are the name, they can't be edited as a caption. */
    @Test
    fun addressesOnOtherLinesAreUsed() {
        val linkTargets = linkTargetsIn(fileSectionsOf("[Cat]: <my cat.png>\n[site]: https://a.b", isMarkdown = true).all)
        assertEquals(PictureLine("my cat.png", caption = SourceRange(2, 5)), pictureLineIn("![pet][cat]", linkTargets))
        assertEquals(PictureLine("my cat.png", caption = SourceRange(3, 6)), pictureLineIn("[![pet][cat]][site]", linkTargets))
        assertEquals(PictureLine("my cat.png", caption = null), pictureLineIn("![cat]", linkTargets))
        assertNull(pictureLineIn("![pet][dog]", linkTargets))
        assertNull(pictureLineIn("[![pet][cat]][dog]", linkTargets))
    }

    /** The address written for an added picture leads back to the same file, whatever its name. */
    @Test
    fun writtenAddressesLeadBackToTheFile() {
        for (name in listOf("my photo (1).png", "100% #1 [a].png", "a:b?.png", "bilder/größe.png")) {
            val address = pictureLineIn("![](${markdownAddressOf(name)})", noTargets)?.address.orEmpty()
            assertEquals(File(folder, name), localFileFor(address, folder))
        }
    }

    /** Opening a file must not contact another computer, which on Windows would also send it the user's login. */
    @Test
    fun otherComputersAreNeverContacted() {
        val addresses = listOf(
            "https://a.b/c.png",
            "//host/c.png",
            "\\\\host\\c.png",
            "%5C%5Chost%5Cc.png",
            "file://host/c.png",
            "file:////host/c.png"
        )
        for (address in addresses) assertNull(localFileFor(address, folder), address)
    }
}
