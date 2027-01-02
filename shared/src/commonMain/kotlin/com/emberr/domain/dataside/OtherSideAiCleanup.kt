// Lets "turn AI off" reach the set of data that is closed.
package com.emberr.domain.dataside

/** Remembers that the closed side still holds AI keys and an AI index to delete; it is cleaned when it opens. */
interface OtherSideAiCleanup {

    /** AI was turned off, so the other side has to be cleaned the next time it opens. */
    fun rememberAiWasTurnedOff()

    /** AI is on again, so the other side keeps its AI data. */
    fun forget()
}
