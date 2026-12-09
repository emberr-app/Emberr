package com.emberr.domain.blockposition

private const val POSITION_CHARACTERS = "0123456789ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz"
private const val CHARACTER_COUNT = POSITION_CHARACTERS.length
private const val LOWEST_CHARACTER = '0'
private const val HIGHEST_CHARACTER = 'z'

fun positionBetween(before: String?, after: String?): String {
    if (before != null && after != null) {
        require(before < after) { "Position \"$before\" must sort before \"$after\"" }
    }
    if (before != null && after == null) return positionAfter(before)
    return middlePosition(before.orEmpty(), after)
}

fun isUsablePosition(position: String): Boolean =
    position.isNotEmpty() && position.last() != LOWEST_CHARACTER && position.all { it in POSITION_CHARACTERS }

fun evenlySpreadPositions(count: Int): List<String> {
    val wantedSpaceSize = (count + 1L) * CHARACTER_COUNT
    var positionLength = 1
    var spaceSize = CHARACTER_COUNT.toLong()
    while (spaceSize < wantedSpaceSize) {
        positionLength++
        spaceSize *= CHARACTER_COUNT
    }
    val step = spaceSize / (count + 1)
    return List(count) { index -> positionFromNumber(step * (index + 1), positionLength) }
}

fun positionsForBlocksInOrder(blockIdsInOrder: List<String>): Map<String, String> =
    blockIdsInOrder.zip(evenlySpreadPositions(blockIdsInOrder.size)).toMap()

private fun middlePosition(lower: String, upper: String?): String {
    if (upper != null) {
        val sharedLength = sharedStartLength(lower, upper)
        if (sharedLength > 0) {
            val sharedStart = upper.take(sharedLength)
            return sharedStart + middlePosition(lower.drop(sharedLength), upper.drop(sharedLength))
        }
    }
    val lowerIndex = lower.firstOrNull()?.let { POSITION_CHARACTERS.indexOf(it) } ?: 0
    val upperIndex = upper?.let { POSITION_CHARACTERS.indexOf(it.first()) } ?: CHARACTER_COUNT
    if (upperIndex - lowerIndex > 1) {
        return POSITION_CHARACTERS[(lowerIndex + upperIndex) / 2].toString()
    }
    if (upper != null && upper.length > 1) {
        return upper.take(1)
    }
    return POSITION_CHARACTERS[lowerIndex] + middlePosition(lower.drop(1), null)
}

private fun positionAfter(before: String): String {
    val firstIndexBelowHighest = before.indexOfFirst { it != HIGHEST_CHARACTER }
    if (firstIndexBelowHighest == -1) return before + POSITION_CHARACTERS[CHARACTER_COUNT / 2]
    val nextCharacter = POSITION_CHARACTERS[POSITION_CHARACTERS.indexOf(before[firstIndexBelowHighest]) + 1]
    return before.take(firstIndexBelowHighest) + nextCharacter
}

private fun sharedStartLength(lower: String, upper: String): Int {
    var length = 0
    while (length < upper.length && lower.getOrElse(length) { LOWEST_CHARACTER } == upper[length]) {
        length++
    }
    return length
}

private fun positionFromNumber(number: Long, length: Int): String {
    val characters = CharArray(length)
    var remaining = number
    for (index in length - 1 downTo 0) {
        characters[index] = POSITION_CHARACTERS[(remaining % CHARACTER_COUNT).toInt()]
        remaining /= CHARACTER_COUNT
    }
    return characters.concatToString().trimEnd(LOWEST_CHARACTER)
}
