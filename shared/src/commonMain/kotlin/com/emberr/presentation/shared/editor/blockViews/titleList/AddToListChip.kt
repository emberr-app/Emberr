// The chip that adds a previewed movie or book to a list.
package com.emberr.presentation.shared.editor.blockViews.titleList

import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import emberr.shared.generated.resources.Res
import emberr.shared.generated.resources.check
import emberr.shared.generated.resources.plus
import org.jetbrains.compose.resources.painterResource
import com.emberr.presentation.shared.editor.blockViews.movie.MovieChip
import com.emberr.presentation.shared.editor.blockViews.movie.movieChipHeight

/** Shows a chip that adds a title to a list, with a check mark once it is there. */
@Composable
internal fun AddToListChip(label: String, isInList: Boolean, onAdd: (() -> Unit)?, modifier: Modifier = Modifier) {
    val colors = detailsColors()
    MovieChip(
        label = label,
        onClick = onAdd,
        modifier = modifier.height(movieChipHeight()),
        background = colors.chipBackground,
        contentColor = colors.text
    ) {
        Icon(
            painter = painterResource(if (isInList) Res.drawable.check else Res.drawable.plus),
            contentDescription = null,
            tint = colors.text,
            modifier = Modifier.size(12.dp)
        )
    }
}
