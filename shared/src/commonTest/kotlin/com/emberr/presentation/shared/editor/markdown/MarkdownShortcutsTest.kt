package com.emberr.presentation.shared.editor.markdown

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class MarkdownShortcutsTest {

    @Test
    fun boldOnlyAppliesOnTheLastClosingStarAndNeverTurnsItalicHalfWay() {
        assertNull(markdownShortcutAfterTyping("say **hi", "say **hi*", cursor = 9))
        assertEquals(
            MarkdownShortcut.InlineFormat("bold", formattedStart = 4, formattedEnd = 6, convertedText = "say hi"),
            markdownShortcutAfterTyping("say **hi*", "say **hi**", cursor = 10)
        )
    }
}
