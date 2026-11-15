package com.emberr.domain.sync

import kotlin.test.Test
import kotlin.test.assertEquals

class LanSyncBuildSeparationTest {

    @Test
    fun releaseBuildKeepsTheOriginalPortAndServiceType() {
        assertEquals(8080, defaultSyncPortFor(isDebugBuild = false))
        assertEquals("_emberrsync._tcp.", discoveryServiceTypeFor(isDebugBuild = false))
    }
}
