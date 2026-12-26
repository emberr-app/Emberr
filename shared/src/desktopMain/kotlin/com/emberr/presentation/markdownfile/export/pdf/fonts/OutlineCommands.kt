// Turns a Skia shape into PDF drawing instructions.
package com.emberr.presentation.markdownfile.export.pdf.fonts

import org.jetbrains.skia.Path
import org.jetbrains.skia.PathFillMode
import org.jetbrains.skia.PathSegment
import org.jetbrains.skia.PathVerb
import org.jetbrains.skia.Point
import java.util.Locale

private const val FOUR_THIRDS = 4f / 3f

/** Turns points of a shape, whose y grows downwards, into the units of a drawn font, whose y grows upwards from the baseline. */
internal class OutlineScale(private val scale: Float, private val baseline: Float) {

    /** Writes a point as "x y". */
    fun textOf(point: Point): String = String.format(Locale.ROOT, "%.1f %.1f", point.x * scale, (baseline - point.y) * scale)
}

/** Returns the instructions that fill a shape in the text's color; the width is in font units. */
internal fun outlineCommandsFor(path: Path, width: Float, scale: OutlineScale): String {
    val commands = StringBuilder()
    commands.append(widthAndBoundsOf(path, width, scale)).append('\n')
    for (segment in path) {
        if (segment != null) commands.append(commandFor(segment, scale)).append('\n')
    }
    commands.append(if (path.fillMode == PathFillMode.EVEN_ODD) "f*" else "f")
    return commands.toString()
}

/** Gives the shape's width and the box it fits in, which every drawn letter starts with. */
private fun widthAndBoundsOf(path: Path, width: Float, scale: OutlineScale): String {
    val bounds = path.bounds
    val bottomLeft = scale.textOf(Point(bounds.left, bounds.bottom))
    val topRight = scale.textOf(Point(bounds.right, bounds.top))
    return String.format(Locale.ROOT, "%.1f 0 ", width) + "$bottomLeft $topRight d1"
}

/** Returns the instruction for one line or curve; its points are always there for its kind. */
private fun commandFor(segment: PathSegment, scale: OutlineScale): String = when (segment.verb) {
    PathVerb.MOVE -> "${scale.textOf(segment.p0!!)} m"
    PathVerb.LINE -> "${scale.textOf(segment.p1!!)} l"
    PathVerb.QUAD -> curveThrough(segment, controlWeight = 1f, scale)
    PathVerb.CONIC -> curveThrough(segment, segment.conicWeight, scale)
    PathVerb.CUBIC -> "${scale.textOf(segment.p1!!)} ${scale.textOf(segment.p2!!)} ${scale.textOf(segment.p3!!)} c"
    PathVerb.CLOSE -> "h"
    PathVerb.DONE -> ""
}

/** Writes a curve with one control point as one with two, because PDF only has those; the weight tells how much the point pulls. */
private fun curveThrough(segment: PathSegment, controlWeight: Float, scale: OutlineScale): String {
    val control = segment.p1!!
    val end = segment.p2!!
    val partOfWay = FOUR_THIRDS * controlWeight / (1 + controlWeight)
    val firstControl = pointBetween(segment.p0!!, control, partOfWay)
    val secondControl = pointBetween(end, control, partOfWay)
    return "${scale.textOf(firstControl)} ${scale.textOf(secondControl)} ${scale.textOf(end)} c"
}

/** Returns the point that is a part of the way to another point. */
private fun pointBetween(start: Point, end: Point, partOfWay: Float): Point =
    Point(start.x + (end.x - start.x) * partOfWay, start.y + (end.y - start.y) * partOfWay)
