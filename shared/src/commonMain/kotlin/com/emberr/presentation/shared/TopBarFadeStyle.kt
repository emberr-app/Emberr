// The backgrounds the user can choose for the headers.
package com.emberr.presentation.shared

import com.emberr.domain.util.system.isWindowsDesktop

/** What is drawn behind a header while content scrolls under it. */
enum class TopBarFadeStyle {
    BLUR,
    COLOR,
    NONE,
    FALLBACK;

    /** True for a blur on Windows, which can't fade out towards the bottom. */
    val isAlwaysFlatOnThisPlatform: Boolean
        get() = this == BLUR && isWindowsDesktop
}
