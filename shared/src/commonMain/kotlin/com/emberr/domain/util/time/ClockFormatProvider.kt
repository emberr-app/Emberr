// Tells code outside the screens whether times are written with the 24-hour clock.
package com.emberr.domain.util.time

/** Reads the person's time setting, falling back to the system's clock format. */
fun interface ClockFormatProvider {
    /** True when times show as 14:00 and not 2:00 PM. */
    fun usesTwentyFourHourClock(): Boolean
}
