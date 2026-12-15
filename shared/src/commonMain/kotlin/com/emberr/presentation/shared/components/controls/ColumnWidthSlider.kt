package com.emberr.presentation.shared.components.controls

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt
import com.emberr.presentation.shared.components.text.shrinkToFitOneLine

private const val ColumnWidthSliderStep = 10

@Composable
fun ColumnWidthSlider(
    label: String,
    width: Int,
    widthRange: IntRange,
    onWidthDragged: (Int) -> Unit,
    onWidthChosen: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val latestWidth by rememberUpdatedState(width)
    Column(modifier = modifier.fillMaxWidth().padding(vertical = 6.dp)) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            autoSize = shrinkToFitOneLine(MaterialTheme.typography.bodyLarge)
        )
        EmberrSlider(
            value = width.toFloat(),
            onValueChange = { newWidth ->
                val snappedWidth = (newWidth / ColumnWidthSliderStep).roundToInt() * ColumnWidthSliderStep
                if (snappedWidth != latestWidth) onWidthDragged(snappedWidth)
            },
            onValueChangeFinished = { onWidthChosen(latestWidth) },
            valueRange = widthRange.first.toFloat()..widthRange.last.toFloat(),
            steps = (widthRange.last - widthRange.first) / ColumnWidthSliderStep - 1,
            modifier = Modifier.padding(top = 4.dp)
        )
    }
}
