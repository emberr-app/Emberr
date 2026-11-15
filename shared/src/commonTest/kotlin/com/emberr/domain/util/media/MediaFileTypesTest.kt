package com.emberr.domain.util.media

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull

class MediaFileTypesTest {

    @Test
    fun svgIsSavedAsADocumentBecauseTheAppCannotDrawIt() {
        assertFalse(isImageExtension("svg"))
        assertEquals("image/svg+xml", mimeTypeForExtension("svg"))
    }

    @Test
    fun aWebImageTypeGivesTheFileExtensionToSaveWith() {
        assertEquals("jpg", imageExtensionForMimeType("image/jpeg"))
        assertEquals("png", imageExtensionForMimeType("image/png"))
        assertNull(imageExtensionForMimeType("image/svg+xml"))
        assertNull(imageExtensionForMimeType("text/html"))
    }
}
