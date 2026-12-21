// Lets a block view mark the row that the desktop gutter's + and drag handle line up with.
package com.emberr.presentation.shared.editor.move

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned

/** Keeps where a block view's marked first row sits inside its block, so the gutter buttons can centre on it. */
@Stable
class BlockGutterLine {
    private var blockCoordinates: LayoutCoordinates? = null
    private val lineCoordinatesByRowKey = LinkedHashMap<Any, LayoutCoordinates>()

    /** The newest marked row's bounds inside the block, or null when the block view marks no row. */
    var boundsInBlock by mutableStateOf<Rect?>(null)
        private set

    /** Remembers the block's own layout, which the marked row is measured against. */
    fun rememberBlock(coordinates: LayoutCoordinates) {
        blockCoordinates = coordinates
        measureLine()
    }

    /** Remembers a marked row's layout and measures where the newest marked row sits in the block. */
    fun rememberLine(rowKey: Any, coordinates: LayoutCoordinates) {
        lineCoordinatesByRowKey[rowKey] = coordinates
        measureLine()
    }

    /** Drops a marked row once the block view no longer shows it, falling back to any row still marked. */
    fun forgetLine(rowKey: Any) {
        lineCoordinatesByRowKey.remove(rowKey)
        measureLine()
    }

    /** Works out the newest marked row's bounds in block coordinates when both layouts are on screen. */
    private fun measureLine() {
        val line = lineCoordinatesByRowKey.values.lastOrNull()
        if (line == null) {
            boundsInBlock = null
            return
        }
        val block = blockCoordinates ?: return
        if (!block.isAttached || !line.isAttached) return
        boundsInBlock = block.localBoundingBoxOf(line, clipBounds = false)
    }
}

/** The gutter line of the block being drawn, or null outside the desktop editor. */
val LocalBlockGutterLine = compositionLocalOf<BlockGutterLine?> { null }

/** Marks this row as the first line that the desktop gutter's + and drag handle centre on. */
@Composable
fun Modifier.marksBlockGutterLine(): Modifier {
    val gutterLine = LocalBlockGutterLine.current
    val thisRowKey = remember { Any() }
    // Forgets this row when it leaves the block, so the buttons move to another marked row or the block's top.
    DisposableEffect(gutterLine) {
        onDispose { gutterLine?.forgetLine(thisRowKey) }
    }
    if (gutterLine == null) return this
    return onGloballyPositioned { coordinates -> gutterLine.rememberLine(thisRowKey, coordinates) }
}

/** Stops rows inside from moving the block's gutter buttons, for cards nested inside another block. */
@Composable
fun WithoutBlockGutterLine(content: @Composable () -> Unit) {
    CompositionLocalProvider(LocalBlockGutterLine provides null, content = content)
}
