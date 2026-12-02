package com.emberr.domain.util.system

expect val isDesktopPlatform: Boolean
expect val isWindowsDesktop: Boolean
expect val isLinuxDesktop: Boolean
expect val isDebugBuild: Boolean
expect val appVersionName: String?
expect fun showFeedback(message: String)
expect fun triggerHapticFeedback()
expect fun triggerTickHapticFeedback()
expect fun restartApplication()
expect suspend fun eraseAllAppData(keepCloudAccount: Boolean = false): Boolean
