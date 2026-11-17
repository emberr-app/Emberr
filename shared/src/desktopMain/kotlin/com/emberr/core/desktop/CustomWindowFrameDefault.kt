package com.emberr.core.desktop

import java.io.File

object CustomWindowFrameDefault {

    fun isOnForThisDesktop(): Boolean = isOnByDefault(
        isWaylandSession = isWaylandSession(),
        currentDesktopNames = System.getenv("XDG_CURRENT_DESKTOP").orEmpty(),
        isNvidiaDriverLoaded = File("/proc/driver/nvidia").exists()
    )

    fun isOnByDefault(
        isWaylandSession: Boolean,
        currentDesktopNames: String,
        isNvidiaDriverLoaded: Boolean
    ): Boolean {
        if (!isWaylandSession) return true
        if (isNvidiaDriverLoaded) return false
        val desktopNames = currentDesktopNames.split(':').map { it.trim().lowercase() }
        return "gnome" in desktopNames && "budgie" !in desktopNames
    }

    private fun isWaylandSession(): Boolean =
        !System.getenv("WAYLAND_DISPLAY").isNullOrBlank() ||
            System.getenv("XDG_SESSION_TYPE").equals("wayland", ignoreCase = true)
}
