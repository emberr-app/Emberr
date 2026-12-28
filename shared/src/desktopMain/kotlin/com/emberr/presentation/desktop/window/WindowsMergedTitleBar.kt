// Merges the Windows title bar into the app's top row, where Windows keeps drawing its own buttons.
package com.emberr.presentation.desktop.window

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.WindowScope
import com.emberr.domain.util.system.isWindowsDesktop
import com.emberr.presentation.shared.components.layout.LocalWindowButtonsHeight
import com.emberr.ui.theme.LocalAppIsDark
import com.jetbrains.JBR
import com.jetbrains.WindowDecorations
import java.awt.Frame
import java.awt.event.MouseAdapter
import java.awt.event.MouseEvent

/** The width of the three Windows buttons together, before the display scale. */
private const val WindowsButtonsWidth = 141f
private const val ButtonsWidthProperty = "controls.width"
private const val DarkButtonsProperty = "controls.dark"

/** Lets the content take over the Windows title bar with WindowButtonsOverTopRow; changes nothing on other systems or without the JetBrains Java runtime. */
@Composable
internal fun WindowScope.WindowsMergedTitleBar(hasTopRowAtStart: Boolean, content: @Composable () -> Unit) {
    val frame = window as? Frame
    val decorations = remember { findWindowsDecorations() }
    if (frame == null || decorations == null) {
        content()
        return
    }

    var isTopRowTheTitleBar by remember { mutableStateOf(hasTopRowAtStart) }
    // Has no key, because JetBrains objects may not be equal to themselves.
    val titleBar = remember { decorations.createCustomTitleBar() }
    val displayScale = frame.graphicsConfiguration.defaultTransform.scaleX.toFloat()
    val interfaceScale = LocalDensity.current.density / displayScale
    val titleBarHeight = WindowTopRowHeight.value * interfaceScale
    KeepTitleBarInStep(
        frame = frame,
        decorations = decorations,
        titleBar = titleBar,
        isTopRowTheTitleBar = isTopRowTheTitleBar,
        titleBarHeight = titleBarHeight,
        isDarkTheme = LocalAppIsDark.current
    )

    val mouseListener = remember { FreeSpaceMouseListener(titleBar) }
    ListenToWindowMouse(frame, mouseListener)

    val topRowWindowButtons = remember(mouseListener, interfaceScale) {
        TopRowWindowButtons(
            leadingWidth = 0.dp,
            trailingWidth = (WindowsButtonsWidth / interfaceScale).dp,
            removeTitleBar = { isTopRowTheTitleBar = true },
            freeSpaceGestures = Modifier.marksFreeSpace(mouseListener)
        )
    }
    CompositionLocalProvider(
        LocalTopRowWindowButtons provides topRowWindowButtons,
        LocalWindowButtonsHeight provides if (isTopRowTheTitleBar) WindowTopRowHeight else 0.dp,
        content = content
    )
}

/** Gives the window's title bar the height and the colors of the top row, once that row takes its place. */
@Composable
private fun KeepTitleBarInStep(
    frame: Frame,
    decorations: WindowDecorations,
    titleBar: WindowDecorations.CustomTitleBar,
    isTopRowTheTitleBar: Boolean,
    titleBarHeight: Float,
    isDarkTheme: Boolean
) {
    // Gives the title bar's place to the top row, and keeps the buttons as high and as dark or light as the row.
    LaunchedEffect(isTopRowTheTitleBar, titleBarHeight, isDarkTheme) {
        if (!isTopRowTheTitleBar) return@LaunchedEffect
        titleBar.height = titleBarHeight
        titleBar.putProperty(ButtonsWidthProperty, WindowsButtonsWidth)
        titleBar.putProperty(DarkButtonsProperty, isDarkTheme)
        decorations.setCustomTitleBar(frame, titleBar)
    }
}

/** Sends the window's mouse events to the listener while the window is on screen. */
@Composable
private fun ListenToWindowMouse(frame: Frame, mouseListener: FreeSpaceMouseListener) {
    // Listens to the window's own mouse events, because Compose leaves out moves that stay in the same place.
    DisposableEffect(frame, mouseListener) {
        frame.addMouseListener(mouseListener)
        frame.addMouseMotionListener(mouseListener)
        onDispose {
            frame.removeMouseListener(mouseListener)
            frame.removeMouseMotionListener(mouseListener)
        }
    }
}

/** The JetBrains Java runtime's title bar support, or null when it is missing or the system isn't Windows. */
private fun findWindowsDecorations(): WindowDecorations? {
    if (!isWindowsDesktop) return null
    return JBR.getWindowDecorations()
}

/** Answers Windows on every mouse event whether the mouse is over free space, where it may move or maximize the window. */
private class FreeSpaceMouseListener(private val titleBar: WindowDecorations.CustomTitleBar) : MouseAdapter() {
    var isMouseOverFreeSpace = false

    override fun mousePressed(event: MouseEvent) = answerWindows()
    override fun mouseReleased(event: MouseEvent) = answerWindows()
    override fun mouseClicked(event: MouseEvent) = answerWindows()
    override fun mouseEntered(event: MouseEvent) = answerWindows()
    override fun mouseDragged(event: MouseEvent) = answerWindows()
    override fun mouseMoved(event: MouseEvent) = answerWindows()

    /** Gives the mouse to Windows over free space, and to the app anywhere else. */
    private fun answerWindows() = titleBar.forceHitTest(!isMouseOverFreeSpace)
}

/** Remembers whether the mouse is over this element, and not over something on top of it such as a tab. */
private fun Modifier.marksFreeSpace(mouseListener: FreeSpaceMouseListener): Modifier =
    pointerInput(mouseListener) {
        awaitPointerEventScope {
            while (true) {
                val event = awaitPointerEvent()
                mouseListener.isMouseOverFreeSpace = event.type != PointerEventType.Exit
            }
        }
    }
