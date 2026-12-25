// Checks that saving a text file changes only what was edited.
package com.emberr.domain.textfile

import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertNull

/** Tests line endings and encodings, byte for byte. */
class TextFileContentTest {

    /** Lines around an edit keep their own line endings, and a new line gets the usual one. */
    @Test
    fun onlyEditedLinesGetTheUsualLineEnding() {
        val content = requireNotNull(textFileContentOf("one\r\ntwo\nthree\r\nfour\r\n".encodeToByteArray()))

        val edited = content.withText("one\ntwo\nnew\nthree\nfour\n")

        assertContentEquals("one\r\ntwo\nnew\r\nthree\r\nfour\r\n".encodeToByteArray(), edited.toBytes())
    }

    /** Every supported encoding is written back byte for byte. */
    @Test
    fun encodingsSurviveReadingAndWriting() {
        val text = "Café\r\nlast"
        val files = listOf(
            text.toByteArray(Charsets.UTF_8),
            byteArrayOf(0xEF.toByte(), 0xBB.toByte(), 0xBF.toByte()) + text.toByteArray(Charsets.UTF_8),
            byteArrayOf(0xFF.toByte(), 0xFE.toByte()) + text.toByteArray(Charsets.UTF_16LE),
            byteArrayOf(0xFE.toByte(), 0xFF.toByte()) + text.toByteArray(Charsets.UTF_16BE),
            text.toByteArray(charset("windows-1252"))
        )

        for (bytes in files) {
            val content = requireNotNull(textFileContentOf(bytes))
            assertContentEquals(bytes, content.withText(content.text).toBytes())
        }
    }

    /** Characters the old encoding can't hold turn the file into UTF-8 instead of question marks. */
    @Test
    fun charactersOutsideTheOldEncodingAreKept() {
        val content = requireNotNull(textFileContentOf("Café".toByteArray(charset("windows-1252"))))

        assertContentEquals("Café 日本".toByteArray(Charsets.UTF_8), content.withText("Café 日本").toBytes())
    }

    /** A picture or program is refused, because saving it as text would break it. */
    @Test
    fun filesThatAreNotTextAreRefused() {
        assertNull(textFileContentOf(byteArrayOf(0x50, 0x4B, 0x00, 0x04)))
    }
}
