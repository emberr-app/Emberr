// Types text letter by letter in the What's New previews.
package com.emberr.presentation.whatsnew.shared

import kotlin.time.Duration.Companion.milliseconds

private val PauseBetweenLetters = 70.milliseconds

/** Hands over the text one letter longer each time, at a calm typing speed. */
internal suspend fun typeUpdatePreviewText(text: String, onTyped: (textSoFar: String) -> Unit) {
    for (length in 1..text.length) {
        onTyped(text.take(length))
        pauseUpdatePreview(PauseBetweenLetters)
    }
}
