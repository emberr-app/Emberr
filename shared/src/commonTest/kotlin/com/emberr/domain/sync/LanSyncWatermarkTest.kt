package com.emberr.domain.sync

import kotlinx.serialization.json.Json
import kotlin.test.Test
import kotlin.test.assertNull
import kotlin.test.assertTrue

class LanSyncWatermarkTest {

    private val json = Json { ignoreUnknownKeys = true; coerceInputValues = true }

    @Test
    fun aDesktopSaveStampedJustBeforeTheSnapshotButWrittenAfterItIsStillFetched() {
        val desktopSnapshotAt = 1_000_000L
        val desktopSaveStampedAt = desktopSnapshotAt - 1_000L

        assertTrue(desktopSaveStampedAt > sinceWithSafetyOverlap(desktopSnapshotAt))
    }

    @Test
    fun anOlderDesktopThatDoesNotSendItsClockTimeIsStillUnderstood() {
        val payload = json.decodeFromString<SyncPayload>("""{"changes":[]}""")

        assertNull(payload.serverSnapshotAt)
    }

    @Test
    fun aDifferentDesktopStartsOverFromScratch() {
        assertTrue(mustStartOverWithDesktop("desktop-a", "desktop-b", thisSyncStartedFromScratch = false))
    }

    @Test
    fun anOlderDesktopThatDoesNotSendItsIdIsStillUnderstood() {
        val payload = json.decodeFromString<SyncPayload>("""{"changes":[]}""")

        assertNull(payload.desktopId)
    }
}
