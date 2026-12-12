package com.emberr.presentation.shared.editor.blockViews.callout

import androidx.compose.foundation.border
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.dp

internal const val InsideCalloutOutlineAlpha = 0.2f

val LocalIsInsideCallout = compositionLocalOf { false }

@Composable
fun Modifier.outlinedInsideCallout(shape: Shape): Modifier =
    if (LocalIsInsideCallout.current) {
        border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = InsideCalloutOutlineAlpha), shape)
    } else {
        this
    }
