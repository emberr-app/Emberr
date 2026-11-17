package com.emberr.data.local.prefs

import java.nio.file.Files
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals

class DesktopPreferenceStoreTest {

    private val storageDirectory = Files.createTempDirectory("emberr-preference-store").toFile()

    @AfterTest
    fun deleteStorageDirectory() {
        storageDirectory.deleteRecursively()
    }

    @Test
    fun settingsSavedInSortedOrderLoadBackUnchanged() {
        val savedValues = mapOf(
            "zeta_last" to "plain",
            "app_language_tag" to "pt-PT",
            "ai_note" to "Olá = 你好 : # ! \\ first line\nsecond line",
            "table_layout_note-1" to "{\"widths\":[120,80]}",
            "app_lock_enabled" to "true"
        )
        DesktopPreferenceStore(storageDirectory).apply {
            savedValues.forEach { (key, value) -> put(key, value) }
        }

        val reloaded = DesktopPreferenceStore(storageDirectory)

        assertEquals(savedValues, reloaded.keys().associateWith { key -> reloaded.get(key, "") })
    }
}
