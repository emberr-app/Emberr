package com.emberr.presentation.shared.editor.links

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class WebLinkDetectionTest {

    private fun detectedUrlsIn(text: String) = findWebLinks(text).map { it.url }

    @Test
    fun aPastedLinkWithASchemeIsDetected() {
        assertEquals(
            listOf("https://emberr.app/docs?page=2"),
            detectedUrlsIn("read https://emberr.app/docs?page=2 later")
        )
    }

    @Test
    fun linksWithoutASchemeAreDetected() {
        assertEquals(listOf("www.google.com"), detectedUrlsIn("open www.google.com now"))
        assertEquals(listOf("notion.so/page"), detectedUrlsIn("open notion.so/page now"))
        assertEquals(listOf("google.co.in"), detectedUrlsIn("open google.co.in now"))
    }

    @Test
    fun sentencePunctuationIsNotPartOfTheLink() {
        assertEquals(listOf("https://emberr.app"), detectedUrlsIn("done at https://emberr.app."))
        assertEquals(listOf("https://emberr.app"), detectedUrlsIn("see (https://emberr.app), thanks"))
    }

    @Test
    fun everydayTextIsNotMistakenForALink() {
        assertTrue(detectedUrlsIn("fix the bug.Comment below").isEmpty())
        assertTrue(detectedUrlsIn("that release was great.Company wide").isEmpty())
        assertTrue(detectedUrlsIn("open note.md and check v1.2").isEmpty())
        assertTrue(detectedUrlsIn("meeting at 3.30 pm").isEmpty())
        assertTrue(detectedUrlsIn("we were done.so we left").isEmpty())
        assertTrue(detectedUrlsIn("thanks for the help.It works now").isEmpty())
    }

    @Test
    fun datesAreNotMistakenForPhoneNumbers() {
        assertTrue(findPhones("due 2026.11.27 at noon").isEmpty())
        assertTrue(findPhones("born 27-11-2026 here").isEmpty())
        assertEquals(listOf("+1 555 123 4567"), findPhones("call +1 555 123 4567 today").map { it.phone })
    }

    @Test
    fun emailAddressesAreNotTreatedAsLinks() {
        assertTrue(detectedUrlsIn("write to ben@northeastern.edu today").isEmpty())
    }
}
