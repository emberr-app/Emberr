package com.emberr.presentation.share

import kotlin.test.Test
import kotlin.test.assertEquals

class BrowserHighlightShareTest {

    @Test
    fun chromeHighlightShareKeepsOnlyTheTextWithoutQuotes() {
        val shared = "\"Notes stay on your device.\"\nhttps://emberr.app/about#:~:text=Notes%20stay"

        assertEquals("Notes stay on your device.", removeBrowserHighlightLink(shared))
    }

    @Test
    fun textWithANormalLinkStaysUnchanged() {
        val shared = "\"Worth reading\" https://emberr.app/about"

        assertEquals(shared, removeBrowserHighlightLink(shared))
    }
}
