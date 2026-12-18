// The device's current day as a flow, so screens notice when midnight passes.
package com.emberr.domain.util.time

import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flow
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.todayIn
import kotlin.time.Clock
import kotlin.time.Duration.Companion.minutes

private val timeBetweenDayChecks = 1.minutes

/** Emits today's date right away, then again whenever a once-a-minute check finds the day has changed. */
fun currentDayFlow(): Flow<LocalDate> = flow {
    while (true) {
        emit(Clock.System.todayIn(TimeZone.currentSystemDefault()))
        delay(timeBetweenDayChecks)
    }
}.distinctUntilChanged()
