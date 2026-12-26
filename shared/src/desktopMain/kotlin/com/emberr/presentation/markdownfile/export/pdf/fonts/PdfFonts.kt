// Picks the font for each character of a PDF: one of the app's own, or one of the computer's for letters those don't have.
package com.emberr.presentation.markdownfile.export.pdf.fonts

import emberr.shared.generated.resources.Res
import emberr.shared.generated.resources.inter_bold
import emberr.shared.generated.resources.inter_regular
import emberr.shared.generated.resources.jetbrainsmono_bold
import emberr.shared.generated.resources.jetbrainsmono_regular
import org.apache.pdfbox.pdmodel.PDDocument
import org.jetbrains.compose.resources.ExperimentalResourceApi
import org.jetbrains.compose.resources.FontResource
import org.jetbrains.compose.resources.getFontResourceBytes
import org.jetbrains.compose.resources.getSystemResourceEnvironment
import org.jetbrains.skia.Data
import org.jetbrains.skia.FontMgr
import org.jetbrains.skia.FontStyle
import org.jetbrains.skia.Typeface
import java.util.Locale

private val invisibleCharacterTypes = setOf(Character.CONTROL, Character.FORMAT, Character.LINE_SEPARATOR, Character.PARAGRAPH_SEPARATOR)

/** The files of the app's fonts. */
private class FontFiles(val regular: ByteArray, val bold: ByteArray, val code: ByteArray, val boldCode: ByteArray)

/** All fonts of one PDF. */
internal class PdfFonts private constructor(private val document: PDDocument, files: FontFiles) {

    /** The things that decide which font a character needs. */
    private data class CharacterLook(val character: String, val isBold: Boolean, val isCode: Boolean)

    val outlines = OutlineFonts(document)
    private val regular = EmbeddedFont(document, files.regular)
    private val bold = EmbeddedFont(document, files.bold)
    private val code = EmbeddedFont(document, files.code)
    private val boldCode = EmbeddedFont(document, files.boldCode)
    private val fontByLook = mutableMapOf<CharacterLook, PdfFont>()
    private val systemFontByTypefaceId = mutableMapOf<Int, SystemFont>()

    /** Shows an empty box for characters that no font on the computer has. */
    private val lastResort: Typeface? = FontMgr.default.makeFromData(Data.makeFromBytes(files.regular))

    /** Returns the font for one character, which can be made of several parts, as in "é" or a family emoji. */
    fun fontFor(character: String, isBold: Boolean, isCode: Boolean): PdfFont {
        val look = CharacterLook(character, isBold, isCode)
        return fontByLook.getOrPut(look) { findFont(look) }
    }

    /** Finishes the fonts once all text is written. */
    fun finish() = outlines.finish()

    /** Looks for the character in the app's fonts first; code falls back to the normal font. */
    private fun findFont(look: CharacterLook): PdfFont {
        val character = look.character
        if (character.codePoints().allMatch { codePoint -> Character.getType(codePoint).toByte() in invisibleCharacterTypes }) {
            return InvisibleFont
        }
        val textFont = if (look.isBold) bold else regular
        val codeFont = if (look.isBold) boldCode else code
        return when {
            look.isCode && codeFont.canWrite(character) -> codeFont
            textFont.canWrite(character) -> textFont
            else -> systemFontFor(character, look.isBold)
        }
    }

    /** Finds a font on the computer; the app's language decides how letters that Chinese and Japanese share look. */
    private fun systemFontFor(character: String, isBold: Boolean): PdfFont {
        val fontStyle = if (isBold) FontStyle.BOLD else FontStyle.NORMAL
        val languages = arrayOf(Locale.getDefault().toLanguageTag())
        val foundTypeface = FontMgr.default.matchFamilyStyleCharacter(null, fontStyle, languages, character.codePointAt(0))
        val typeface = if (foundTypeface == null) lastResort else foundTypeface
        if (typeface == null) return InvisibleFont
        return systemFontByTypefaceId.getOrPut(typeface.uniqueId) { SystemFont(document, typeface, outlines) }
    }

    companion object {
        /** Reads the app's fonts for a new PDF. */
        suspend fun load(document: PDDocument): PdfFonts {
            val files = FontFiles(
                regular = bytesOf(Res.font.inter_regular),
                bold = bytesOf(Res.font.inter_bold),
                code = bytesOf(Res.font.jetbrainsmono_regular),
                boldCode = bytesOf(Res.font.jetbrainsmono_bold)
            )
            return PdfFonts(document, files)
        }

        /** Reads one font file. */
        @OptIn(ExperimentalResourceApi::class)
        private suspend fun bytesOf(font: FontResource): ByteArray = getFontResourceBytes(getSystemResourceEnvironment(), font)
    }
}
