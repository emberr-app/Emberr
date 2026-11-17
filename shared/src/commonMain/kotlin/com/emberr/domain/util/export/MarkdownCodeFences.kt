package com.emberr.domain.util.export

private val codeFenceOpening = Regex("^[ \t]*(`{3,}|~{3,})")

internal class CodeFenceTracker {
    private var openFence: String? = null

    val isInsideCodeBlock: Boolean get() = openFence != null

    fun readLine(line: String) {
        val fence = openFence
        if (fence == null) {
            openFence = codeFenceOpening.find(line)?.groupValues?.get(1)
        } else if (closesFence(line, fence)) {
            openFence = null
        }
    }

    private fun closesFence(line: String, fence: String): Boolean {
        val trimmed = line.trim()
        return trimmed.length >= fence.length && trimmed.all { it == fence.first() }
    }
}

internal fun codeFenceFor(code: String): String = "`".repeat(longestBacktickRun(code).coerceAtLeast(2) + 1)

private fun longestBacktickRun(text: String): Int {
    var longestRun = 0
    var currentRun = 0
    for (character in text) {
        if (character == '`') {
            currentRun++
            if (currentRun > longestRun) longestRun = currentRun
        } else {
            currentRun = 0
        }
    }
    return longestRun
}
