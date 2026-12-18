// Slides a board card to its new place in its column, so cards make room smoothly when one is dropped, removed or added.
package com.emberr.presentation.shared.editor.blockViews.database.board

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector2D
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.offset
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.round
import com.emberr.presentation.shared.editor.blockViews.database.DropSettleMillis
import kotlinx.coroutines.launch

/** Slides this card from its last laid-out place to its current place in the column, instead of jumping there. */
@Composable
internal fun Modifier.slidesToNewPlace(): Modifier {
    val coroutineScope = rememberCoroutineScope()
    var placeInColumn by remember { mutableStateOf(IntOffset.Zero) }
    var slide by remember { mutableStateOf<Animatable<IntOffset, AnimationVector2D>?>(null) }
    return this
        .onPlaced { coordinates -> placeInColumn = coordinates.positionInParent().round() }
        .offset {
            if (slide == null) slide = Animatable(placeInColumn, IntOffset.VectorConverter)
            val currentSlide = slide ?: return@offset IntOffset.Zero
            if (currentSlide.targetValue != placeInColumn) {
                // Slides toward the new place; a newer place stops this slide and starts another from where the card is.
                coroutineScope.launch { currentSlide.animateTo(placeInColumn, tween(DropSettleMillis)) }
            }
            currentSlide.value - placeInColumn
        }
}
