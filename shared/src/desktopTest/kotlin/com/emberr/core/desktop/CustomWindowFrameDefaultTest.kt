package com.emberr.core.desktop

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class CustomWindowFrameDefaultTest {

    @Test
    fun customFrameIsOnForGnomeOnWaylandAndForEveryX11Session() {
        listOf("GNOME", "ubuntu:GNOME", "pop:GNOME").forEach { desktopNames ->
            assertTrue(
                CustomWindowFrameDefault.isOnByDefault(
                    isWaylandSession = true,
                    currentDesktopNames = desktopNames,
                    isNvidiaDriverLoaded = false
                ),
                desktopNames
            )
        }
        assertTrue(
            CustomWindowFrameDefault.isOnByDefault(
                isWaylandSession = false,
                currentDesktopNames = "KDE",
                isNvidiaDriverLoaded = true
            )
        )
    }

    @Test
    fun customFrameIsOffForOtherWaylandDesktopsBudgieAndNvidia() {
        listOf("KDE", "COSMIC", "Budgie:GNOME", "").forEach { desktopNames ->
            assertFalse(
                CustomWindowFrameDefault.isOnByDefault(
                    isWaylandSession = true,
                    currentDesktopNames = desktopNames,
                    isNvidiaDriverLoaded = false
                ),
                desktopNames
            )
        }
        assertFalse(
            CustomWindowFrameDefault.isOnByDefault(
                isWaylandSession = true,
                currentDesktopNames = "GNOME",
                isNvidiaDriverLoaded = true
            )
        )
    }
}
