// The app's text fields: the filled field (compact inside desktop menus), the plain field and the floating search bar.
package com.emberr.presentation.shared.components.controls

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextFieldColors
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import dev.chrisbanes.haze.HazeState
import emberr.shared.generated.resources.Res
import emberr.shared.generated.resources.components_clear_search
import emberr.shared.generated.resources.search
import emberr.shared.generated.resources.x
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import com.emberr.presentation.shared.components.menus.LocalIsInsideDesktopMenu
import com.emberr.presentation.shared.components.input.IconTooltip
import com.emberr.presentation.shared.components.visuals.EmberrBlur
import com.emberr.presentation.shared.components.visuals.customEmberrShadow
import com.emberr.presentation.shared.components.visuals.emberrBlur
import com.emberr.presentation.shared.components.visuals.emberrBorder
import com.emberr.presentation.shared.components.visuals.orHighContrastLine

private val FieldShape = RoundedCornerShape(12.dp)
private val CompactFieldBorderWidth = 1.dp
private val CompactFieldHorizontalPadding = 12.dp
private val CompactFieldVerticalPadding = 6.dp
private val CompactFieldTrailingGap = 8.dp

/** Height of a compact text field, the same as the highlight of a desktop menu row. */
val CompactTextFieldHeight = 36.dp

/** Shows the app's text field: filled and rounded, compact inside desktop menus, or plain text when hasBackground is false; the cursor starts after any text it opens with. */
@Composable
fun EmberrTextField(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    placeholder: String = "",
    singleLine: Boolean = true,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    visualTransformation: VisualTransformation = VisualTransformation.None,
    trailingIcon: @Composable (() -> Unit)? = null,
    textStyle: TextStyle = MaterialTheme.typography.bodyLarge,
    hasBackground: Boolean = true,
    onSubmit: (() -> Unit)? = null
) {
    var typedValue by remember { mutableStateOf(textWithCursorAtEnd(value)) }
    val fieldValue = typedValue.copy(text = value)
    val onFieldValueChange = { newValue: TextFieldValue ->
        typedValue = newValue
        if (newValue.text != value) onValueChange(newValue.text)
    }

    if (!hasBackground) {
        PlainEmberrTextField(
            value = fieldValue,
            onValueChange = onFieldValueChange,
            modifier = modifier,
            placeholder = placeholder,
            singleLine = singleLine,
            keyboardOptions = keyboardOptions,
            visualTransformation = visualTransformation,
            trailingIcon = trailingIcon,
            textStyle = textStyle,
            onSubmit = onSubmit
        )
        return
    }

    if (LocalIsInsideDesktopMenu.current) {
        PlainEmberrTextField(
            value = fieldValue,
            onValueChange = onFieldValueChange,
            modifier = modifier,
            placeholder = placeholder,
            singleLine = singleLine,
            keyboardOptions = keyboardOptions,
            visualTransformation = visualTransformation,
            trailingIcon = compactTrailingIcon(trailingIcon),
            textStyle = textStyle,
            onSubmit = onSubmit,
            decorationModifier = Modifier.compactFieldBox()
        )
        return
    }

    OutlinedTextField(
        value = fieldValue,
        onValueChange = onFieldValueChange,
        placeholder = { EmberrTextFieldPlaceholder(placeholder, textStyle) },
        singleLine = singleLine,
        keyboardOptions = keyboardOptions,
        keyboardActions = KeyboardActions(onDone = { onSubmit?.invoke() }),
        visualTransformation = visualTransformation,
        trailingIcon = trailingIcon,
        textStyle = textStyle.copy(
            color = MaterialTheme.colorScheme.onSurface
        ),
        shape = FieldShape,
        colors = emberrTextFieldColors(),
        modifier = modifier.submitOnEnter(onSubmit, singleLine)
    )
}

/** Wraps the text a field opens with, with the cursor after its last letter. */
private fun textWithCursorAtEnd(text: String): TextFieldValue = TextFieldValue(text = text, selection = TextRange(text.length))

/** Puts a small gap before a compact field's trailing icon, since the compact field has no icon slot of its own. */
private fun compactTrailingIcon(trailingIcon: @Composable (() -> Unit)?): @Composable (() -> Unit)? {
    if (trailingIcon == null) return null
    return {
        Spacer(modifier = Modifier.width(CompactFieldTrailingGap))
        trailingIcon()
    }
}

/** Gives a compact field, or anything that should look like one, its filled rounded box as tall as a menu row, with a line in the high-contrast theme. */
@Composable
internal fun Modifier.compactFieldBox(): Modifier =
    heightIn(min = CompactTextFieldHeight)
        .border(width = CompactFieldBorderWidth, color = Color.Transparent.orHighContrastLine(), shape = FieldShape)
        .background(color = emberrControlContainerColor(), shape = FieldShape)
        .padding(horizontal = CompactFieldHorizontalPadding, vertical = CompactFieldVerticalPadding)

/** Shows a text field with no frame of its own; decorationModifier can add one around the text and trailing icon. */
@Composable
private fun PlainEmberrTextField(
    value: TextFieldValue,
    onValueChange: (TextFieldValue) -> Unit,
    modifier: Modifier,
    placeholder: String,
    singleLine: Boolean,
    keyboardOptions: KeyboardOptions,
    visualTransformation: VisualTransformation,
    trailingIcon: @Composable (() -> Unit)?,
    textStyle: TextStyle,
    onSubmit: (() -> Unit)?,
    decorationModifier: Modifier = Modifier
) {
    BasicTextField(
        value = value,
        onValueChange = onValueChange,
        singleLine = singleLine,
        keyboardOptions = keyboardOptions,
        keyboardActions = KeyboardActions(onDone = { onSubmit?.invoke() }),
        visualTransformation = visualTransformation,
        textStyle = textStyle.copy(
            color = MaterialTheme.colorScheme.onSurface
        ),
        cursorBrush = SolidColor(MaterialTheme.colorScheme.secondary),
        modifier = modifier.submitOnEnter(onSubmit, singleLine),
        decorationBox = { innerTextField ->
            Row(modifier = decorationModifier, verticalAlignment = Alignment.CenterVertically) {
                Box(modifier = Modifier.weight(1f)) {
                    if (value.text.isEmpty()) EmberrTextFieldPlaceholder(placeholder, textStyle)
                    innerTextField()
                }
                trailingIcon?.invoke()
            }
        }
    )
}

/** Runs onSubmit when Enter is pressed in a single-line field. */
private fun Modifier.submitOnEnter(onSubmit: (() -> Unit)?, singleLine: Boolean): Modifier =
    onPreviewKeyEvent { event ->
        val isEnter = event.key == Key.Enter || event.key == Key.NumPadEnter
        if (onSubmit != null && singleLine && isEnter && event.type == KeyEventType.KeyDown) {
            onSubmit()
            true
        } else {
            false
        }
    }

/** Shows the filled text field for a TextFieldValue, which also carries the cursor position. */
@Composable
fun EmberrTextField(
    value: TextFieldValue,
    onValueChange: (TextFieldValue) -> Unit,
    modifier: Modifier = Modifier,
    placeholder: String = "",
    singleLine: Boolean = true,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        placeholder = { EmberrTextFieldPlaceholder(placeholder) },
        singleLine = singleLine,
        keyboardOptions = keyboardOptions,
        textStyle = MaterialTheme.typography.bodyLarge.copy(
            color = MaterialTheme.colorScheme.onSurface
        ),
        shape = FieldShape,
        colors = emberrTextFieldColors(),
        modifier = modifier
    )
}

/** Shows the round floating search bar with a search icon, blur and a clear button. */
@Composable
fun EmberrSearchTextField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    hazeState: HazeState?,
    modifier: Modifier = Modifier,
    textFieldModifier: Modifier = Modifier,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    onSubmit: (() -> Unit)? = null,
    leadingIcon: Painter? = null,
    actions: @Composable RowScope.() -> Unit = {}
) {
    Box(
        modifier = modifier
            .height(50.dp)
            .emberrBorder(CircleShape)
            .customEmberrShadow(CircleShape)
            .clip(CircleShape)
            .emberrBlur(hazeState, EmberrBlur.Regular)
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(start = 16.dp, end = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                painter = leadingIcon ?: painterResource(Res.drawable.search),
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.6f),
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(12.dp))
            BasicTextField(
                value = value,
                onValueChange = onValueChange,
                singleLine = true,
                keyboardOptions = keyboardOptions,
                keyboardActions = KeyboardActions(onDone = { onSubmit?.invoke() }),
                textStyle = MaterialTheme.typography.bodyLarge.copy(
                    color = MaterialTheme.colorScheme.primary
                ),
                cursorBrush = SolidColor(MaterialTheme.colorScheme.secondary),
                modifier = Modifier.weight(1f).then(textFieldModifier).submitOnEnter(onSubmit, singleLine = true),
                decorationBox = { innerTextField ->
                    Box(contentAlignment = Alignment.CenterStart) {
                        if (value.isEmpty()) {
                            Text(
                                text = placeholder,
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.45f)
                            )
                        }
                        innerTextField()
                    }
                }
            )
            actions()
            if (value.isNotEmpty()) {
                EmberrSearchTextFieldAction(
                    icon = painterResource(Res.drawable.x),
                    contentDescription = stringResource(Res.string.components_clear_search),
                    onClick = { onValueChange("") }
                )
            }
        }
    }
}

/** Shows a round icon button without a ripple, for use inside a text field. */
@Composable
fun EmberrTextFieldIconButton(onClick: () -> Unit, content: @Composable () -> Unit) {
    Box(
        modifier = Modifier
            .size(40.dp)
            .clip(CircleShape)
            .clickable(interactionSource = null, indication = null, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        content()
    }
}

/** Shows a small round icon button with a tooltip inside the search bar. */
@Composable
fun EmberrSearchTextFieldAction(
    icon: Painter,
    contentDescription: String,
    onClick: () -> Unit
) {
    IconTooltip(text = contentDescription) {
        Box(
            modifier = Modifier
                .size(32.dp)
                .clip(CircleShape)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onClick
                ),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                painter = icon,
                contentDescription = contentDescription,
                tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.7f),
                modifier = Modifier.size(17.dp)
            )
        }
    }
}

/** Shows the faded hint text of an empty field. */
@Composable
private fun EmberrTextFieldPlaceholder(placeholder: String, textStyle: TextStyle = MaterialTheme.typography.bodyLarge) {
    Text(
        text = placeholder,
        style = textStyle,
        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.65f)
    )
}

/** Colors of the filled field: control fill, no outline except in the high-contrast theme. */
@Composable
private fun emberrTextFieldColors(): TextFieldColors {
    val containerColor = emberrControlContainerColor()
    return OutlinedTextFieldDefaults.colors(
        unfocusedBorderColor = Color.Transparent.orHighContrastLine(),
        focusedBorderColor = Color.Transparent.orHighContrastLine(),
        unfocusedContainerColor = containerColor,
        focusedContainerColor = containerColor,
        cursorColor = MaterialTheme.colorScheme.secondary
    )
}
