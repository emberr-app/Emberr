// Fonts made of drawn shapes, for letters of the computer's fonts and for icons; their text can still be selected.
package com.emberr.presentation.markdownfile.export.pdf.fonts

import org.apache.pdfbox.cos.COSArray
import org.apache.pdfbox.cos.COSDictionary
import org.apache.pdfbox.cos.COSFloat
import org.apache.pdfbox.cos.COSInteger
import org.apache.pdfbox.cos.COSName
import org.apache.pdfbox.pdmodel.PDDocument
import org.apache.pdfbox.pdmodel.font.PDType3Font

/** How many shape units a letter of size 1 is high. */
internal const val OUTLINE_UNITS = 1000f

private const val MOST_SHAPES_IN_FONT = 256
private const val MOST_MAPPINGS_IN_BLOCK = 100

/** A shape's drawing instructions, its width and the text it stands for, which PDF readers need for every shape. */
internal data class Outline(val commands: String, val width: Float, val text: String)

/** A shape that is stored in a font, where its code stands for it. */
internal class StoredOutline(val font: OutlineFont, val code: String)

/** All drawn shapes of one PDF; a new font is started when one is full. */
internal class OutlineFonts(private val document: PDDocument) {

    private val fonts = mutableListOf<OutlineFont>()
    private val storedOutlines = mutableMapOf<Outline, StoredOutline>()

    /** Stores a shape once and returns where it is. */
    fun store(outline: Outline): StoredOutline = storedOutlines.getOrPut(outline) {
        if (fonts.isEmpty() || fonts.last().isFull) fonts += OutlineFont(document)
        val font = fonts.last()
        StoredOutline(font, code = font.add(outline))
    }

    /** Writes down the widths and texts of all shapes. */
    fun finish() {
        for (font in fonts) font.finish()
    }
}

/** One font of drawn shapes, which holds as many as fit in a single byte. */
internal class OutlineFont(private val document: PDDocument) : PDType3Font(emptyFontDictionary()) {

    private val outlines = mutableListOf<Outline>()
    private val shapes = COSDictionary()

    val isFull: Boolean get() = outlines.size == MOST_SHAPES_IN_FONT

    /** Adds a shape and returns the character that stands for it. */
    fun add(outline: Outline): String {
        val code = outlines.size
        val stream = document.document.createCOSStream()
        stream.createOutputStream(COSName.FLATE_DECODE).use { output -> output.write(outline.commands.encodeToByteArray()) }
        shapes.setItem(shapeNameOf(code), stream)
        outlines += outline
        return code.toChar().toString()
    }

    /** Fills in what can only be known once every shape is added. */
    fun finish() {
        val widths = COSArray()
        val names = COSArray()
        names.add(COSInteger.get(0))
        for ((code, outline) in outlines.withIndex()) {
            widths.add(COSFloat(outline.width))
            names.add(shapeNameOf(code))
        }
        val encoding = COSDictionary()
        encoding.setItem(COSName.TYPE, COSName.ENCODING)
        encoding.setItem(COSName.DIFFERENCES, names)
        dict.setItem(COSName.CHAR_PROCS, shapes)
        dict.setItem(COSName.ENCODING, encoding)
        dict.setInt(COSName.FIRST_CHAR, 0)
        dict.setInt(COSName.LAST_CHAR, outlines.lastIndex)
        dict.setItem(COSName.WIDTHS, widths)
        writeTexts()
    }

    /** Turns the character that stands for a shape into the byte written in the PDF. */
    override fun encode(unicode: Int): ByteArray = byteArrayOf(unicode.toByte())

    /** Stores the text behind each shape, which is what gets copied and searched. */
    private fun writeTexts() {
        val mappings = outlines.mapIndexed { code, outline -> "<%02X> <%s>".format(code, hexOf(outline.text)) }
        val blocks = mappings.chunked(MOST_MAPPINGS_IN_BLOCK).joinToString("\n") { block ->
            "${block.size} beginbfchar\n${block.joinToString("\n")}\nendbfchar"
        }
        val stream = document.document.createCOSStream()
        stream.createOutputStream(COSName.FLATE_DECODE).use { output -> output.write(textMapOf(blocks).encodeToByteArray()) }
        dict.setItem(COSName.TO_UNICODE, stream)
    }

    /** Returns the name a shape has inside the font. */
    private fun shapeNameOf(code: Int): COSName = COSName.getPDFName("shape$code")
}

/** Creates the start of a font whose shapes are measured in thousandths of the text size. */
private fun emptyFontDictionary(): COSDictionary {
    val dictionary = COSDictionary()
    dictionary.setItem(COSName.TYPE, COSName.FONT)
    dictionary.setItem(COSName.SUBTYPE, COSName.TYPE3)
    dictionary.setItem(COSName.FONT_BBOX, arrayOfNumbers(0f, 0f, 0f, 0f))
    dictionary.setItem(COSName.FONT_MATRIX, arrayOfNumbers(1 / OUTLINE_UNITS, 0f, 0f, 1 / OUTLINE_UNITS, 0f, 0f))
    dictionary.setItem(COSName.RESOURCES, COSDictionary())
    return dictionary
}

/** Puts numbers in a PDF list. */
private fun arrayOfNumbers(vararg numbers: Float): COSArray {
    val array = COSArray()
    for (number in numbers) array.add(COSFloat(number))
    return array
}

/** Writes text as the hex numbers of its UTF-16 characters. */
private fun hexOf(text: String): String = text.map { character -> "%04X".format(character.code) }.joinToString("")

/** Wraps the mappings in the fixed frame that PDF readers expect. */
private fun textMapOf(blocks: String): String = """
/CIDInit /ProcSet findresource begin
12 dict begin
begincmap
/CIDSystemInfo << /Registry (Adobe) /Ordering (UCS) /Supplement 0 >> def
/CMapName /Adobe-Identity-UCS def
/CMapType 2 def
1 begincodespacerange
<00> <FF>
endcodespacerange
$blocks
endcmap
CMapName currentdict /CMap defineresource pop
end
end
""".trimStart()
