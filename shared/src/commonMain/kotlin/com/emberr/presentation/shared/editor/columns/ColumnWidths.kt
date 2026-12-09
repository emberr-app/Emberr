package com.emberr.presentation.shared.editor.columns

private const val SMALLEST_COLUMN_WEIGHT = 0.1f

fun weightsOfWidthShares(widthShares: List<Float?>): List<Float> {
    val shares = sharesCountingNullAsEqual(widthShares)
    val totalShare = shares.sum()
    val sharesAreUsable = totalShare.isFinite() && totalShare > 0f && shares.all { it > 0f }
    return if (sharesAreUsable) shares.map { it / totalShare } else List(widthShares.size) { 1f / widthShares.size }
}

private fun sharesCountingNullAsEqual(widthShares: List<Float?>): List<Float> =
    widthShares.map { it ?: (1f / widthShares.size) }

class WidthSharesWithNewColumn(val existingColumnShares: List<Float?>, val newColumnShare: Float?)

fun widthSharesWithNewColumn(existingColumnShares: List<Float?>): WidthSharesWithNewColumn {
    if (existingColumnShares.all { it == null }) return WidthSharesWithNewColumn(existingColumnShares, newColumnShare = null)
    val newColumnShare = 1f / (existingColumnShares.size + 1)
    val shrunkShares = weightsOfWidthShares(existingColumnShares).map { it * (1f - newColumnShare) }
    return WidthSharesWithNewColumn(shrunkShares, newColumnShare)
}

class ResizedColumnPair(val leftShare: Float, val rightShare: Float)

fun widthSharesAfterResize(widthShares: List<Float?>, leftColumnIndex: Int, leftWeightWanted: Float): ResizedColumnPair {
    val rightColumnIndex = leftColumnIndex + 1
    val weights = weightsOfWidthShares(widthShares)
    val pairWeight = weights[leftColumnIndex] + weights[rightColumnIndex]
    val smallestWeight = minOf(SMALLEST_COLUMN_WEIGHT, pairWeight / 2)
    val leftWeight = leftWeightWanted.coerceIn(smallestWeight, pairWeight - smallestWeight)
    val shares = sharesCountingNullAsEqual(widthShares)
    val pairShare = shares[leftColumnIndex] + shares[rightColumnIndex]
    return ResizedColumnPair(
        leftShare = pairShare * leftWeight / pairWeight,
        rightShare = pairShare * (pairWeight - leftWeight) / pairWeight
    )
}
