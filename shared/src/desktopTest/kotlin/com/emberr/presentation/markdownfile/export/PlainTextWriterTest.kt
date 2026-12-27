// Checks that a Markdown file exported as plain text loses its marks but none of its words.
package com.emberr.presentation.markdownfile.export

import kotlin.test.Test
import kotlin.test.assertEquals

/** Tests the plain text of Markdown. */
class PlainTextWriterTest {

    /** Every kind of line keeps its words, and code and list marks stay as written. */
    @Test
    fun marksGoAndWordsStay() {
        val markdown = """
            # My **plan**
            Title
            ===
            - [x] *done* with [site](https://a.b) and https://a.b/c
              1. See [here][1] or [notes](notes.md)[^1]
            [mail](mailto:a@b.c), [plan](files/plan.pdf), [data](data.xyz), [a list](<my list.md>), [[Plan]], [up](#title)

            | A | **B** |
            |---|---|
            | x \| y | `z` |
            > [!tip]
            > ## Quoted
            > ```
            > > **a**
            > ```
            > | C | **D** |
            > |---|---|
            <aside>
            inside
            </aside>
            ```kotlin
            val a = "**b**"
            ```
            ---
            [1]: https://a.b/d
            [^1]: A _note_
        """.trimIndent()
        val plainText = """
            My plan
            Title
            - [x] done with site (https://a.b) and https://a.b/c
              1. See here (https://a.b/d) or notes[1]
            mail (a@b.c), plan (files/plan.pdf), data (data.xyz), a list (my list.md), Plan, up

            A | B
            x | y | z
            Tip
            Quoted
            > **a**
            C | D
            inside
            val a = "**b**"
            ---
            [1]: https://a.b/d
            [1]: A note
        """.trimIndent()
        assertEquals(plainText, plainTextOfMarkdown(markdown))
    }
}
