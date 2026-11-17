package com.emberr.domain.code

import kotlin.test.Test
import kotlin.test.assertEquals

class CodeTokensTest {

    private fun kindsOf(code: String, language: String): List<Pair<String, CodeTokenKind>> =
        codeTokensFor(code, language).map { token -> code.substring(token.start, token.end) to token.kind }

    @Test
    fun slashesInsideAStringDoNotStartAComment() {
        val code = "val url = \"https://emberr.app\" // home"

        assertEquals(
            listOf(
                "val" to CodeTokenKind.KEYWORD,
                "\"https://emberr.app\"" to CodeTokenKind.STRING,
                "// home" to CodeTokenKind.COMMENT
            ),
            kindsOf(code, "kotlin")
        )
    }

    @Test
    fun aBackslashAtTheEndOfARawStringDoesNotHideItsClosingQuote() {
        val code = "path := `C:\\`\nreturn path"

        assertEquals(
            listOf(
                "`C:\\`" to CodeTokenKind.STRING,
                "return" to CodeTokenKind.KEYWORD
            ),
            kindsOf(code, "go")
        )
    }

    @Test
    fun anUnclosedStringStopsAtTheEndOfItsLine() {
        val code = "print(\"oops\nreturn 1"

        assertEquals(
            listOf(
                "print" to CodeTokenKind.FUNCTION,
                "\"oops" to CodeTokenKind.STRING,
                "return" to CodeTokenKind.KEYWORD,
                "1" to CodeTokenKind.NUMBER
            ),
            kindsOf(code, "python")
        )
    }
}
