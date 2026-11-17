package com.emberr.domain.icons

import kotlin.test.Test
import kotlin.test.assertEquals

class NoteIconValueTest {

    @Test
    fun savedIconsReadBackAsTheSameKind() {
        assertEquals(NoteIconValue.Emoji("🌿"), NoteIconValue.fromSaved("🌿"))
        assertEquals(NoteIconValue.PackIcon("Leaf", PackIconWeight.FILLED), NoteIconValue.fromSaved("reicon:filled:Leaf"))
        assertEquals(NoteIconValue.ImageIcon("media_1.png"), NoteIconValue.fromSaved("image:media_1.png"))
        assertEquals("reicon:outline:Leaf", NoteIconValue.PackIcon("Leaf", PackIconWeight.OUTLINE).savedText)
    }

    @Test
    fun textThatOnlyLooksLikeAPrefixStaysAnEmojiIcon() {
        assertEquals(NoteIconValue.Emoji("reicon:bold:Leaf"), NoteIconValue.fromSaved("reicon:bold:Leaf"))
        assertEquals(NoteIconValue.Emoji("image:"), NoteIconValue.fromSaved("image:"))
    }
}
