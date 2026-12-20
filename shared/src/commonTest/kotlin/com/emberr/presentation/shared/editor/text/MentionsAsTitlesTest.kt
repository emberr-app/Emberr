// Checks that saved mention markup in snippets reads as "@Title", including a mention cut off by the snippet's length limit.
package com.emberr.presentation.shared.editor.text

import androidx.compose.ui.text.SpanStyle
import kotlin.test.Test
import kotlin.test.assertEquals

/** Tests for turning mention markup into "@Title" text. */
class MentionsAsTitlesTest {

    /** A full mention shows the note's current title, and falls back to the saved title when the note is unknown. */
    @Test
    fun fullMentionsShowTheCurrentTitleOrTheSavedOne() {
        val snippet = "See [Old name](emberr://note/a1) and [Gone](emberr://note/b2) today"
        val currentTitles = mapOf("a1" to "New name")

        val shown = mentionsShownAsTitles(snippet, SpanStyle()) { noteId -> currentTitles[noteId] }

        assertEquals("See @New name and @Gone today", shown.text)
    }

    /** A mention cut off at the end keeps its saved title, while a cut-off web link stays as it was written. */
    @Test
    fun mentionCutOffAtTheEndShowsItsSavedTitle() {
        assertEquals("Ask @Plans", mentionsShownAsSavedTitles("Ask [Plans](emberr://no"))
        assertEquals("Read [Site](https://exa", mentionsShownAsSavedTitles("Read [Site](https://exa"))
    }
}
