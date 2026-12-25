// Turns a text file's bytes into editable text and back, keeping its encoding and line endings.
package com.emberr.domain.textfile

import java.nio.ByteBuffer
import java.nio.charset.CharacterCodingException
import java.nio.charset.Charset

private const val DEFAULT_LINE_ENDING = "\n"
private const val NULL_CHARACTER = '\u0000'
private val lineEndingPattern = Regex("\r\n|\n|\r")
private val windowsWesternEuropean: Charset = Charset.forName("windows-1252")
private val encodingsWithMark = listOf(
    TextFileEncoding(Charsets.UTF_8, byteArrayOf(0xEF.toByte(), 0xBB.toByte(), 0xBF.toByte())),
    TextFileEncoding(Charsets.UTF_16LE, byteArrayOf(0xFF.toByte(), 0xFE.toByte())),
    TextFileEncoding(Charsets.UTF_16BE, byteArrayOf(0xFE.toByte(), 0xFF.toByte()))
)
private val encodingsWithoutMark = listOf(
    TextFileEncoding(Charsets.UTF_8, byteArrayOf()),
    TextFileEncoding(windowsWesternEuropean, byteArrayOf())
)

/** How a file stores its characters; byteOrderMark is the few bytes some files start with to say so. */
class TextFileEncoding(val charset: Charset, val byteOrderMark: ByteArray)

/** A file's text with "\n" between lines; lineEndings holds what the file really has after each line. */
class TextFileContent(val text: String, val encoding: TextFileEncoding, val lineEndings: List<String>) {

    /** Returns this file with new text, where lines that stay the same keep their line endings. */
    fun withText(newText: String): TextFileContent {
        val oldLines = text.split('\n')
        val newLines = newText.split('\n')
        val shorterLineCount = minOf(oldLines.size, newLines.size)
        var sameAtStart = 0
        while (sameAtStart < shorterLineCount && oldLines[sameAtStart] == newLines[sameAtStart]) sameAtStart++
        var sameAtEnd = 0
        while (sameAtEnd < shorterLineCount - sameAtStart &&
            oldLines[oldLines.lastIndex - sameAtEnd] == newLines[newLines.lastIndex - sameAtEnd]
        ) sameAtEnd++

        val usualLineEnding = mostCommonLineEnding()
        val newLineEndings = List(newLines.size - 1) { lineIndex ->
            val oldLineIndex = when {
                lineIndex < sameAtStart -> lineIndex
                lineIndex >= newLines.size - sameAtEnd -> lineIndex + oldLines.size - newLines.size
                else -> null
            }
            if (oldLineIndex == null) usualLineEnding else lineEndings.getOrElse(oldLineIndex) { usualLineEnding }
        }
        return TextFileContent(newText, encodingFor(newText), newLineEndings)
    }

    /** Returns the bytes to write to the file. */
    fun toBytes(): ByteArray {
        val textForFile = StringBuilder()
        text.split('\n').forEachIndexed { lineIndex, line ->
            textForFile.append(line)
            if (lineIndex < lineEndings.size) textForFile.append(lineEndings[lineIndex])
        }
        return encoding.byteOrderMark + textForFile.toString().toByteArray(encoding.charset)
    }

    /** Keeps the file's encoding, or picks UTF-8 when the new text has characters the old one can't store. */
    private fun encodingFor(newText: String): TextFileEncoding =
        if (encoding.charset.newEncoder().canEncode(newText)) encoding else encodingsWithoutMark.first()

    /** Finds the line ending that new lines should get. */
    private fun mostCommonLineEnding(): String =
        lineEndings.groupingBy { it }.eachCount().maxByOrNull { (_, count) -> count }?.key ?: DEFAULT_LINE_ENDING
}

/** Reads the bytes as text, or returns null when they aren't text. */
fun textFileContentOf(bytes: ByteArray): TextFileContent? {
    val encodingFromMark = encodingsWithMark.firstOrNull { encoding -> bytes.startsWith(encoding.byteOrderMark) }
    val possibleEncodings = if (encodingFromMark != null) listOf(encodingFromMark) else encodingsWithoutMark
    for (encoding in possibleEncodings) {
        val fileText = decodedOrNull(bytes, encoding) ?: continue
        if (NULL_CHARACTER in fileText) return null
        return TextFileContent(
            text = fileText.replace(lineEndingPattern, "\n"),
            encoding = encoding,
            lineEndings = lineEndingPattern.findAll(fileText).map { match -> match.value }.toList()
        )
    }
    return null
}

/** Decodes the bytes after the mark, or returns null when some of them don't fit the encoding. */
private fun decodedOrNull(bytes: ByteArray, encoding: TextFileEncoding): String? {
    val markLength = encoding.byteOrderMark.size
    val textBytes = ByteBuffer.wrap(bytes, markLength, bytes.size - markLength)
    return try {
        encoding.charset.newDecoder().decode(textBytes).toString()
    } catch (_: CharacterCodingException) {
        null
    }
}

/** Whether the bytes begin with the given ones. */
private fun ByteArray.startsWith(beginning: ByteArray): Boolean =
    size >= beginning.size && beginning.indices.all { index -> this[index] == beginning[index] }
