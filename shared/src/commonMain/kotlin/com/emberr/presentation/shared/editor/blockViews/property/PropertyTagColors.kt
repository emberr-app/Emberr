// Tag colors for properties: how they are remembered and the color circles for choosing one.
package com.emberr.presentation.shared.editor.blockViews.property

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import com.emberr.domain.repository.PropertyRepository
import com.emberr.presentation.shared.components.colorpicker.EmberrColorSwatch
import com.emberr.presentation.shared.components.colorpicker.EmberrCustomColorSwatchSavedOnPick
import com.emberr.presentation.shared.components.colorpicker.EmberrColorSwatchFlowRow
import com.emberr.presentation.shared.components.colorpicker.label
import com.emberr.presentation.shared.components.colorpicker.savedCustomColorHexOrNull
import com.emberr.ui.theme.HighlightColor
import com.emberr.ui.theme.LocalAppIsDark
import emberr.shared.generated.resources.Res
import emberr.shared.generated.resources.property_color
import emberr.shared.generated.resources.property_tag_color_automatic
import emberr.shared.generated.resources.property_tag_color_automatic_letter
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.koinInject

class PropertyTagColorStore(repository: PropertyRepository, appScope: CoroutineScope) {
    val colorNamesByTag: StateFlow<Map<String, String>> = repository.getAllPropertyTags()
        .map { tags ->
            tags.mapNotNull { tag -> tag.colorName?.let { colorName -> propertyTagColorKey(tag.propertyKey, tag.name) to colorName } }.toMap()
        }
        .stateIn(appScope, SharingStarted.Eagerly, emptyMap())
}

fun propertyTagColorKey(tagPoolKey: String, tagName: String): String = "$tagPoolKey:${tagName.lowercase()}"

@Composable
fun rememberPropertyTagColorName(tagPoolKey: String?, tagName: String): String? {
    if (tagPoolKey == null) return null
    val colorStore = koinInject<PropertyTagColorStore>()
    val colorNamesByTag by colorStore.colorNamesByTag.collectAsState()
    return colorNamesByTag[propertyTagColorKey(tagPoolKey, tagName)]
}

@Composable
fun rememberPropertyTagColor(tagPoolKey: String?, tagName: String): Color =
    propertyTagColor(tagName, LocalAppIsDark.current, rememberPropertyTagColorName(tagPoolKey, tagName))

/** The color circles for a tag: automatic, the suggested colors and a custom color saved on every pick. */
@Composable
fun PropertyTagColorChoices(
    tagName: String,
    selectedColorName: String?,
    onColorChosen: (String?) -> Unit,
    modifier: Modifier = Modifier
) {
    val isDarkTheme = LocalAppIsDark.current
    val shownSuggestedColors = HighlightColor.suggestedColorsShownWith(selectedColorName)
    val automaticColorCircleCount = 1
    val customColorCircleCount = 1
    val circleCount = automaticColorCircleCount + shownSuggestedColors.size + customColorCircleCount
    EmberrColorSwatchFlowRow(circleCount = circleCount, modifier = modifier) {
        EmberrColorSwatch(
            color = propertyTagColor(tagName, isDarkTheme),
            label = stringResource(Res.string.property_tag_color_automatic),
            isSelected = selectedColorName == null,
            onClick = { onColorChosen(null) },
            centerLetter = stringResource(Res.string.property_tag_color_automatic_letter)
        )
        shownSuggestedColors.forEach { highlightColor ->
            EmberrColorSwatch(
                color = highlightColor.backgroundFor(isDarkTheme),
                label = highlightColor.label(),
                isSelected = selectedColorName == highlightColor.storageName,
                onClick = { onColorChosen(highlightColor.storageName) }
            )
        }
        EmberrCustomColorSwatchSavedOnPick(
            pickerTitle = stringResource(Res.string.property_color),
            savedCustomColorHex = savedCustomColorHexOrNull(selectedColorName),
            pickerStartColor = propertyTagColor(tagName, isDarkTheme, selectedColorName),
            onColorPicked = onColorChosen
        )
    }
}
