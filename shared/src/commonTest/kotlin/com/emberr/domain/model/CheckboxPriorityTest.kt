// Checks that a to-do's priority survives saving and loading.
package com.emberr.domain.model

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlin.test.Test
import kotlin.test.assertEquals

/** Saving and loading a to-do's priority in its block JSON. */
class CheckboxPriorityTest {

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    /** A saved priority loads back as the same level. */
    @Test
    fun aSavedPriorityIsReadBack() {
        val saved = json.encodeToString(NoteBlockSerializer, CheckboxBlock(id = "task-1", text = "Renew passport", priorityName = TaskPriority.HIGH.name))

        val loaded = json.decodeFromString(NoteBlockSerializer, saved) as CheckboxBlock

        assertEquals(TaskPriority.HIGH, loaded.priority)
    }

    /** An unknown level from a newer app loads as none and is saved back as it was. */
    @Test
    fun aPriorityFromANewerVersionLoadsAsNoneAndIsSavedBackUnchanged() {
        val fromANewerVersion = """{"type":"checkbox","id":"task-1","text":"Renew passport","priorityName":"URGENT","updatedAt":100}"""

        val loaded = json.decodeFromString(NoteBlockSerializer, fromANewerVersion) as CheckboxBlock
        val editedAndSaved = json.encodeToString(NoteBlockSerializer, loaded.copy(text = "Renew passport soon", updatedAt = 200L))

        assertEquals(TaskPriority.NONE, loaded.priority)
        assertEquals("URGENT", json.parseToJsonElement(editedAndSaved).jsonObject.getValue("priorityName").jsonPrimitive.content)
    }
}
