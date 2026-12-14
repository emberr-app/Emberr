package com.emberr.domain.cloud.sync

import com.emberr.data.local.room.entity.TaskOccurrenceChangeEntity
import kotlinx.serialization.json.Json
import kotlin.test.Test
import kotlin.test.assertTrue

class CloudListsPayloadJsonTest {

    private val payloadJson = Json { ignoreUnknownKeys = true; encodeDefaults = true }

    @Test
    fun taskOccurrenceChangesAreSentUnderTheTaskOccurrenceChangesKey() {
        val payload = CloudListsPayload(
            taskOccurrenceChanges = listOf(TaskOccurrenceChangeEntity(blockId = "b", occurrenceDate = "2026-11-09", updatedAt = 9))
        )

        assertTrue("\"taskOccurrenceChanges\"" in payloadJson.encodeToString(payload))
    }
}
