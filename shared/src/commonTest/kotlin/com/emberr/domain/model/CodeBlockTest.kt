package com.emberr.domain.model

import kotlinx.serialization.json.Json
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs

class CodeBlockTest {

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    @Test
    fun aCodeBlockSavedBeforeLineOptionsExistedWrapsLinesAndHidesLineNumbers() {
        val savedByOlderVersion = """{"type":"code","id":"code-1","code":"val x = 1","language":"kotlin","updatedAt":100}"""

        val codeBlock = assertIs<CodeBlock>(json.decodeFromString(NoteBlockSerializer, savedByOlderVersion))

        assertEquals(true, codeBlock.wrapsLines)
        assertEquals(false, codeBlock.showsLineNumbers)
        assertEquals("kotlin", codeBlock.language)
    }

    @Test
    fun eachLineOptionIsSavedAndReadBackOnItsOwn() {
        val noWrap = CodeBlock(id = "code-1", code = "a", wrapsLines = false)
        val withLineNumbers = CodeBlock(id = "code-2", code = "b", showsLineNumbers = true)

        val readBackNoWrap = json.decodeFromString(NoteBlockSerializer, json.encodeToString(NoteBlockSerializer, noWrap)) as CodeBlock
        val readBackWithLineNumbers = json.decodeFromString(NoteBlockSerializer, json.encodeToString(NoteBlockSerializer, withLineNumbers)) as CodeBlock

        assertEquals(false, readBackNoWrap.wrapsLines)
        assertEquals(false, readBackNoWrap.showsLineNumbers)
        assertEquals(true, readBackWithLineNumbers.wrapsLines)
        assertEquals(true, readBackWithLineNumbers.showsLineNumbers)
    }
}
