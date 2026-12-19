// The database formula column: the formula editor with its insertable pieces, and how a formula's result shows in a cell.
package com.emberr.presentation.shared.editor.blockViews.database

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.emberr.domain.database.FormulaFunction
import com.emberr.domain.database.FormulaValue
import com.emberr.domain.database.formulaOf
import com.emberr.domain.database.formulaProblem
import com.emberr.domain.database.formulaTextLiteral
import com.emberr.domain.model.DatabaseBlock
import com.emberr.domain.model.DatabaseColumnTarget
import com.emberr.domain.model.DatabaseNumberFormat
import com.emberr.domain.model.TextAlignment
import com.emberr.domain.model.labelOf
import com.emberr.domain.util.system.isDesktopPlatform
import com.emberr.presentation.shared.components.controls.EmberrCheckbox
import com.emberr.presentation.shared.components.controls.EmberrTextField
import com.emberr.presentation.shared.editor.blockViews.property.formatPropertyDate
import com.emberr.presentation.shared.editor.blockViews.property.toTextAlign
import emberr.shared.generated.resources.Res
import emberr.shared.generated.resources.sigma
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.painterResource
import emberr.shared.generated.resources.common_cancel
import emberr.shared.generated.resources.common_save
import emberr.shared.generated.resources.database_edit_formula
import emberr.shared.generated.resources.database_formula_functions
import emberr.shared.generated.resources.database_formula_hint
import emberr.shared.generated.resources.database_formula_operations
import emberr.shared.generated.resources.database_formula_placeholder
import emberr.shared.generated.resources.database_formula_properties
import org.jetbrains.compose.resources.stringResource
import com.emberr.domain.database.FormulaMessage
import org.jetbrains.compose.resources.pluralStringResource

private val DesktopFormulaMenuWidth = 360.dp
private val FormulaPieceMinWidth = 36.dp
private val FormulaPieceMaxWidth = 220.dp
private val FormulaPieceGap = 6.dp

internal data class FormulaPiece(val label: String, val text: String, val cursorOffset: Int = text.length)

private val formulaOperationPieces = listOf(
    FormulaPiece("+", " + "),
    FormulaPiece("−", " - "),
    FormulaPiece("×", " * "),
    FormulaPiece("÷", " / "),
    FormulaPiece("(", "("),
    FormulaPiece(")", ")"),
    FormulaPiece(",", ", "),
    FormulaPiece("=", " == "),
    FormulaPiece("≠", " != "),
    FormulaPiece(">", " > "),
    FormulaPiece("<", " < "),
    FormulaPiece("≥", " >= "),
    FormulaPiece("≤", " <= "),
    FormulaPiece("\"text\"", "\"\"", cursorOffset = 1)
)

internal fun formulaPropertyPiece(propertyName: String): FormulaPiece =
    FormulaPiece(label = propertyName, text = "prop(${formulaTextLiteral(propertyName)})")

internal fun FormulaFunction.piece(): FormulaPiece {
    val text = when (this) {
        FormulaFunction.IF -> "if(, , )"
        FormulaFunction.DATE_ADD -> "dateAdd(, 1, \"days\")"
        FormulaFunction.DATE_BETWEEN -> "dateBetween(, now(), \"days\")"
        FormulaFunction.FORMAT_DATE -> "formatDate(, \"MMM D, YYYY\")"
        FormulaFunction.IFS -> "ifs(, , )"
        else -> "$formulaName()"
    }
    val cursorOffset = if (argumentCounts.last == 0) text.length else formulaName.length + 1
    return FormulaPiece(label = formulaName, text = text, cursorOffset = cursorOffset)
}

internal fun TextFieldValue.withFormulaPieceInserted(piece: FormulaPiece): TextFieldValue {
    val insertStart = selection.min
    val updatedText = text.replaceRange(insertStart, selection.max, piece.text)
    return TextFieldValue(updatedText, TextRange(insertStart + piece.cursorOffset))
}

@Composable
internal fun FormulaValue.textToShow(): String = when (this) {
    is FormulaValue.DateValue -> formatPropertyDate(date)
    is FormulaValue.Error -> problem.text()
    else -> displayText
}

@Composable
private fun FormulaMessage.text(): String {
    val shownArguments = arguments.map { argument -> if (argument is FormulaMessage) argument.text() else argument }.toTypedArray()
    return when (this) {
        is FormulaMessage.Phrase -> stringResource(resource, *shownArguments)
        is FormulaMessage.Counted -> pluralStringResource(resource, count, *shownArguments)
    }
}

/** The Edit formula row that opens the formula editor; on desktop the formula saves when the editor closes. */
@Composable
internal fun DatabaseEditFormulaOption(
    block: DatabaseBlock,
    column: DatabaseColumnTarget,
    editor: DatabaseBlockEditor,
    closeMenuAnd: (() -> Unit) -> Unit
) {
    DatabaseMenuLayer(
        title = stringResource(Res.string.database_edit_formula),
        desktopWidth = DesktopFormulaMenuWidth,
        showsCloseButton = false,
        anchor = { openLayer ->
            DatabaseMenuOption(
                label = stringResource(Res.string.database_edit_formula),
                icon = { DatabaseOptionIcon(Res.drawable.sigma) },
                onClick = openLayer
            )
        }
    ) { closeLayerAnd ->
        DatabaseFormulaPage(
            block = block,
            column = column,
            savedFormula = block.formulaOf(column),
            onCancel = { closeLayerAnd { } },
            onSave = { formula ->
                if (isDesktopPlatform) {
                    editor.setFormula(block.id, column, formula)
                } else {
                    closeLayerAnd { closeMenuAnd { editor.setFormula(block.id, column, formula) } }
                }
            },
            showsCancelAndSave = !isDesktopPlatform
        )
    }
}

/** The formula field with its problem or hint and the pieces to insert; without Cancel and Save it saves a changed formula when it closes. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DatabaseFormulaPage(
    block: DatabaseBlock,
    column: DatabaseColumnTarget,
    savedFormula: String,
    onCancel: () -> Unit,
    onSave: (String) -> Unit,
    showsCancelAndSave: Boolean = true
) {
    var formula by remember(savedFormula) { mutableStateOf(TextFieldValue(savedFormula, TextRange(savedFormula.length))) }
    val latestSavedFormula by rememberUpdatedState(savedFormula)
    val latestOnSave by rememberUpdatedState(onSave)

    // Saves a changed formula when an editor without a Save button closes.
    DisposableEffect(Unit) {
        onDispose {
            if (!showsCancelAndSave && formula.text != latestSavedFormula) latestOnSave(formula.text)
        }
    }
    val problem = remember(formula.text, block) { block.formulaProblem(formula.text) }
    val propertyColumns = remember(block, column) {
        (listOf(DatabaseColumnTarget.NotesTitle) + block.columns).filter { it != column && block.labelOf(it).isNotBlank() }
    }

    fun insert(piece: FormulaPiece) {
        formula = formula.withFormulaPieceInserted(piece)
    }

    DatabaseMenuContent {
        EmberrTextField(
            value = formula,
            onValueChange = { formula = it },
            placeholder = stringResource(Res.string.database_formula_placeholder),
            singleLine = false,
            keyboardOptions = KeyboardOptions(autoCorrectEnabled = false),
            modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp)
        )
        Text(
            text = problem?.text() ?: stringResource(Res.string.database_formula_hint),
            style = MaterialTheme.typography.labelSmall,
            color = if (problem == null) MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f) else MaterialTheme.colorScheme.error,
            modifier = Modifier.padding(start = 4.dp, top = 2.dp)
        )

        FormulaPiecesSectionLabel(text = stringResource(Res.string.database_formula_properties))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(FormulaPieceGap), verticalArrangement = Arrangement.spacedBy(FormulaPieceGap)) {
            propertyColumns.forEach { propertyColumn ->
                val propertyName = block.labelOf(propertyColumn)
                FormulaPieceButton(
                    label = propertyName,
                    icon = block.iconOf(propertyColumn),
                    onClick = { insert(formulaPropertyPiece(propertyName)) }
                )
            }
        }

        FormulaPiecesSectionLabel(text = stringResource(Res.string.database_formula_operations))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(FormulaPieceGap), verticalArrangement = Arrangement.spacedBy(FormulaPieceGap)) {
            formulaOperationPieces.forEach { piece ->
                FormulaPieceButton(label = piece.label, onClick = { insert(piece) })
            }
        }

        FormulaPiecesSectionLabel(text = stringResource(Res.string.database_formula_functions))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(FormulaPieceGap), verticalArrangement = Arrangement.spacedBy(FormulaPieceGap)) {
            FormulaFunction.entries.forEach { function ->
                val piece = function.piece()
                FormulaPieceButton(label = piece.label, onClick = { insert(piece) })
            }
        }
    }
    if (showsCancelAndSave) {
        DatabaseMenuButtons(
            cancelText = stringResource(Res.string.common_cancel),
            onCancel = onCancel,
            confirmText = stringResource(Res.string.common_save),
            onConfirm = { onSave(formula.text) }
        )
    }
}

@Composable
private fun FormulaPiecesSectionLabel(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
        modifier = Modifier.padding(start = 4.dp, top = 14.dp, bottom = 6.dp)
    )
}

@Composable
private fun FormulaPieceButton(label: String, onClick: () -> Unit, icon: DrawableResource? = null) {
    Row(
        modifier = Modifier
            .widthIn(min = FormulaPieceMinWidth, max = FormulaPieceMaxWidth)
            .clip(RoundedCornerShape(8.dp))
            .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.06f))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = if (isDesktopPlatform) 5.dp else 8.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (icon != null) {
            Icon(
                painter = painterResource(icon),
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
                modifier = Modifier.size(14.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
internal fun DatabaseFormulaValue(
    result: FormulaValue,
    textColor: Color?,
    alignment: TextAlignment?,
    modifier: Modifier = Modifier,
    numberFormat: DatabaseNumberFormat? = null,
    wrapsText: Boolean = true
) {
    val paddedModifier = modifier.padding(horizontal = DatabaseCellHorizontalPadding, vertical = DatabaseCellVerticalPadding)
    if (result is FormulaValue.NumberValue && numberFormat != null) {
        DatabaseNumberValue(number = result.number, format = numberFormat, textColor = textColor, alignment = alignment, modifier = paddedModifier)
        return
    }
    if (result is FormulaValue.BooleanValue) {
        Box(modifier = paddedModifier, contentAlignment = alignment.toCenteredBoxAlignment()) {
            EmberrCheckbox(checked = result.isTrue, onCheckedChange = null)
        }
        return
    }

    val isError = result is FormulaValue.Error
    Text(
        text = result.textToShow(),
        style = if (isError) MaterialTheme.typography.labelSmall else MaterialTheme.typography.bodyLarge,
        color = if (isError) MaterialTheme.colorScheme.error else textColor ?: MaterialTheme.colorScheme.onBackground,
        textAlign = alignment.toTextAlign(),
        maxLines = if (wrapsText) Int.MAX_VALUE else 1,
        overflow = TextOverflow.Ellipsis,
        modifier = paddedModifier
    )
}

private fun TextAlignment?.toCenteredBoxAlignment(): Alignment = when (this) {
    TextAlignment.CENTER -> Alignment.Center
    TextAlignment.RIGHT -> Alignment.CenterEnd
    else -> Alignment.CenterStart
}
