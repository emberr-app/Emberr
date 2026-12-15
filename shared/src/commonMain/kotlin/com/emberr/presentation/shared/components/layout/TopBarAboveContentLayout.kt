package com.emberr.presentation.shared.components.layout

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.SubcomposeLayout
import androidx.compose.ui.unit.Dp

private enum class TopBarAboveContentSlot { TopBar, Content }

@Composable
fun TopBarAboveContentLayout(
    topBar: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.(topBarHeight: Dp) -> Unit
) {
    SubcomposeLayout(modifier = modifier.fillMaxSize()) { constraints ->
        val looseConstraints = constraints.copy(minWidth = 0, minHeight = 0)
        val topBarPlaceables = subcompose(TopBarAboveContentSlot.TopBar, topBar).map { it.measure(looseConstraints) }
        val topBarHeight = (topBarPlaceables.maxOfOrNull { it.height } ?: 0).toDp()
        val contentPlaceables = subcompose(TopBarAboveContentSlot.Content) {
            Box(modifier = Modifier.fillMaxSize()) { content(topBarHeight) }
        }.map { it.measure(constraints) }

        layout(constraints.maxWidth, constraints.maxHeight) {
            contentPlaceables.forEach { it.place(0, 0) }
            topBarPlaceables.forEach { it.place(0, 0) }
        }
    }
}
