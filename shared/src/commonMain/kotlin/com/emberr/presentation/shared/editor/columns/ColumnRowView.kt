package com.emberr.presentation.shared.editor.columns

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

private val GapBetweenColumns = 8.dp

@Composable
fun ColumnRowView(
    item: ColumnRowItem,
    modifier: Modifier = Modifier,
    shownBlockView: @Composable (ShownBlock) -> Unit
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(GapBetweenColumns)
    ) {
        item.columns.forEach { column ->
            key(column.id) {
                Column(modifier = Modifier.weight(column.weight)) {
                    column.shownBlocks.forEach { shownBlock ->
                        key(shownBlock.block.id) { shownBlockView(shownBlock) }
                    }
                }
            }
        }
    }
}
