// Draws the callout icons and checkboxes of a PDF as shapes that stay sharp at any size.
package com.emberr.presentation.markdownfile.export.pdf.pictures

import com.emberr.domain.model.CalloutType
import com.emberr.presentation.markdownfile.export.pdf.fonts.OUTLINE_UNITS
import com.emberr.presentation.markdownfile.export.pdf.fonts.Outline
import com.emberr.presentation.markdownfile.export.pdf.fonts.OutlineFonts
import com.emberr.presentation.markdownfile.export.pdf.fonts.OutlineScale
import com.emberr.presentation.markdownfile.export.pdf.fonts.StoredOutline
import com.emberr.presentation.markdownfile.export.pdf.fonts.outlineCommandsFor
import com.emberr.presentation.shared.editor.blockViews.callout.icon
import org.jetbrains.compose.resources.ExperimentalResourceApi
import org.jetbrains.compose.resources.getDrawableResourceBytes
import org.jetbrains.compose.resources.getSystemResourceEnvironment
import org.jetbrains.skia.Paint
import org.jetbrains.skia.PaintMode
import org.jetbrains.skia.PaintStrokeCap
import org.jetbrains.skia.PaintStrokeJoin
import org.jetbrains.skia.Path
import org.jetbrains.skia.PathFillMode
import org.jetbrains.skia.PathUtils
import org.w3c.dom.Element
import javax.xml.parsers.DocumentBuilderFactory

private const val ICON_GRID_SIZE = 24f

/** What is copied when an icon is selected. */
private const val TEXT_OF_ICONS = " "
private const val CHECKBOX_LINE_WIDTH = 1.5f
private const val CHECK_LINE_WIDTH = 2f
private const val CHECKBOX_FRAME =
    "M6.5 3.5H17.5A3 3 0 0 1 20.5 6.5V17.5A3 3 0 0 1 17.5 20.5H6.5A3 3 0 0 1 3.5 17.5V6.5A3 3 0 0 1 6.5 3.5Z"
private const val CHECK_MARK = "M7.5 12.5L10.5 15.5L16.5 9"

/** An icon made of one or more shapes that are drawn over each other. */
internal class PdfIcon(val parts: List<StoredOutline>)

/** The icons of one PDF. */
internal class PdfIcons private constructor(
    val emptyCheckbox: PdfIcon,
    val checkedCheckbox: PdfIcon,
    private val iconByCallout: Map<CalloutType, PdfIcon>
) {
    /** Returns the icon of a kind of callout. */
    fun iconOf(calloutType: CalloutType): PdfIcon = iconByCallout.getValue(calloutType)

    companion object {
        /** Reads the app's callout icons and stores the shapes of all icons. */
        suspend fun load(outlines: OutlineFonts): PdfIcons {
            val frame = strokedPath(CHECKBOX_FRAME, CHECKBOX_LINE_WIDTH)
            val check = strokedPath(CHECK_MARK, CHECK_LINE_WIDTH)
            return PdfIcons(
                emptyCheckbox = storedIcon(listOf(frame), outlines),
                checkedCheckbox = storedIcon(listOf(frame, check), outlines),
                iconByCallout = CalloutType.entries.associateWith { type -> storedIcon(iconPathsOf(type), outlines) }
            )
        }

        /** Stores the shapes of an icon. */
        private fun storedIcon(paths: List<Path>, outlines: OutlineFonts): PdfIcon {
            val scale = OutlineScale(scale = OUTLINE_UNITS / ICON_GRID_SIZE, baseline = ICON_GRID_SIZE)
            val shapes = paths.map { path -> Outline(outlineCommandsFor(path, OUTLINE_UNITS, scale), OUTLINE_UNITS, TEXT_OF_ICONS) }
            return PdfIcon(shapes.map { shape -> outlines.store(shape) })
        }
    }
}

/** Reads the shapes of a callout's icon file. */
@OptIn(ExperimentalResourceApi::class)
private suspend fun iconPathsOf(calloutType: CalloutType): List<Path> {
    val iconBytes = getDrawableResourceBytes(getSystemResourceEnvironment(), calloutType.icon())
    val iconFile = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(iconBytes.inputStream())
    val shapes = iconFile.getElementsByTagName("path")
    return List(shapes.length) { index -> pathOf(shapes.item(index) as Element) }
}

/** Reads one shape, which is either filled or drawn as a line. */
private fun pathOf(shape: Element): Path {
    val pathData = shape.getAttribute("android:pathData")
    val lineWidth = shape.getAttribute("android:strokeWidth").toFloatOrNull()
    if (lineWidth != null) return strokedPath(pathData, lineWidth)
    val path = Path.makeFromSVGString(pathData)
    if (shape.getAttribute("android:fillType") == "evenOdd") path.fillMode = PathFillMode.EVEN_ODD
    return path
}

/** Returns the area that a line with round ends covers. */
private fun strokedPath(pathData: String, lineWidth: Float): Path {
    val paint = Paint()
    paint.mode = PaintMode.STROKE
    paint.strokeWidth = lineWidth
    paint.strokeCap = PaintStrokeCap.ROUND
    paint.strokeJoin = PaintStrokeJoin.ROUND
    return PathUtils.fillPathWithPaint(Path.makeFromSVGString(pathData), paint)
}
