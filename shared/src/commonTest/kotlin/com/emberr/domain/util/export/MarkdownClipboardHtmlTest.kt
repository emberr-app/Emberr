package com.emberr.domain.util.export

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class MarkdownClipboardHtmlTest {

    @Test
    fun yellowHighlightsBecomeMarkTagsButCodeAndEscapedEqualsStayAsTheyAre() {
        val html = assertNotNull(
            MarkdownClipboardHtml.htmlOf("Call **now**, it is ==urgent==\n\n2 \\=\\= 3 stays plain\n\n```\nif (a == b) return\n```")
        )

        assertTrue("<strong>now</strong>" in html, html)
        assertTrue("<mark style=\"background: rgba(255, 241, 118, 0.2)\">urgent</mark>" in html, html)
        assertTrue("a == b" in html, html)
        assertFalse("<mark style=\"background: rgba(255, 241, 118, 0.2)\"> 3" in html, html)
    }

    @Test
    fun extraBlankLinesBecomeEmptyParagraphsOutsideCodeOnly() {
        val html = assertNotNull(MarkdownClipboardHtml.htmlOf("Top\n\n\nBottom\n\n```\na\n\n\nb\n```"))

        assertEquals(1, Regex("<p>\u00A0</p>").findAll(html).count(), html)
    }
}
