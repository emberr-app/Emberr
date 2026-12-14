package com.emberr.data.local.room.entity

import kotlinx.serialization.json.Json
import kotlin.test.Test
import kotlin.test.assertEquals

class TaskOccurrenceChangeJsonTest {

    @Test
    fun aChangeSentByAnOlderVersionWithoutIsDeletedReadsAsALiveChange() {
        val sentByVersion132 = """{"blockId":"standup","occurrenceDate":"2026-11-09","isChecked":true,"completedAt":7,"updatedAt":9}"""

        val change = Json { ignoreUnknownKeys = true }.decodeFromString<TaskOccurrenceChangeEntity>(sentByVersion132)

        assertEquals(
            TaskOccurrenceChangeEntity(blockId = "standup", occurrenceDate = "2026-11-09", isChecked = true, completedAt = 7, updatedAt = 9, isDeleted = false),
            change
        )
    }
}
