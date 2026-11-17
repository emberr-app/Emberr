package com.emberr.domain.code

import kotlin.test.Test
import kotlin.test.assertEquals

class CodeLanguageDetectionTest {

    @Test
    fun clearSnippetsAreRecognised() {
        val python = "def greet(name):\n    if name:\n        print(f\"Hello {name}\")\n    return None"
        val kotlin = "fun main() {\n    val name = \"Emberr\"\n    println(\"Hi \$name\")\n}"
        val json = "{\n  \"name\": \"Emberr\",\n  \"tags\": [\"notes\", \"calendar\"]\n}"
        val sql = "SELECT name, email FROM users WHERE active = 1 ORDER BY name;"

        assertEquals("python", detectedCodeLanguage(python))
        assertEquals("kotlin", detectedCodeLanguage(kotlin))
        assertEquals("json", detectedCodeLanguage(json))
        assertEquals("sql", detectedCodeLanguage(sql))
    }

    @Test
    fun onlyAPasteIntoAnEmptyPlainTextBlockChangesTheLanguage() {
        val pastedPython = "def greet(name):\n    print(name)\n    return None"

        assertEquals("python", languageAfterCodeEdit("", pastedPython, PLAIN_TEXT_CODE_LANGUAGE))
        assertEquals("rust", languageAfterCodeEdit("", pastedPython, "rust"))
        assertEquals(PLAIN_TEXT_CODE_LANGUAGE, languageAfterCodeEdit("", "d", PLAIN_TEXT_CODE_LANGUAGE))
        assertEquals(PLAIN_TEXT_CODE_LANGUAGE, languageAfterCodeEdit("", "just some words I pasted here", PLAIN_TEXT_CODE_LANGUAGE))
    }
}
