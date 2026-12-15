package com.emberr.presentation.home.note

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.emberr.presentation.shared.components.visuals.emberrBorder
import emberr.shared.generated.resources.Res

private val PrebuiltCoverShape = RoundedCornerShape(8.dp)

internal val prebuiltCoverPaths = listOf(
    "files/covers/solid_clay.png",
    "files/covers/solid_sand.png",
    "files/covers/solid_sage.png",
    "files/covers/solid_mist.png",
    "files/covers/solid_plum.png",
    "files/covers/solid_charcoal.png",
    "files/covers/solid_ochre.png",
    "files/covers/solid_rose.png",
    "files/covers/gradient_ember.png",
    "files/covers/gradient_dusk.png",
    "files/covers/gradient_sea.png",
    "files/covers/gradient_meadow.png",
    "files/covers/gradient_blush.png",
    "files/covers/gradient_midnight.png",
    "files/covers/gradient_peach.png",
    "files/covers/gradient_forest.png"
)

@Composable
internal fun PrebuiltCoverGrid(
    coversPerRow: Int,
    onCoverPicked: (resourcePath: String) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = modifier.fillMaxWidth()) {
        prebuiltCoverPaths.chunked(coversPerRow).forEach { rowPaths ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                rowPaths.forEach { resourcePath ->
                    AsyncImage(
                        model = remember(resourcePath) { Res.getUri(resourcePath) },
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .weight(1f)
                            .aspectRatio(2f)
                            .clip(PrebuiltCoverShape)
                            .emberrBorder(PrebuiltCoverShape)
                            .clickable { onCoverPicked(resourcePath) }
                    )
                }
            }
        }
    }
}
