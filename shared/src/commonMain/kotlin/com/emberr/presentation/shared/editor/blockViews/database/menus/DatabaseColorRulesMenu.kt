// The color rules option in the database Settings menu: rules that color rows or cells whose values match a filter.
package com.emberr.presentation.shared.editor.blockViews.database.menus

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import com.emberr.domain.model.DatabaseBlock
import com.emberr.domain.model.DatabaseColorRule
import com.emberr.domain.model.DatabaseColorRuleTarget
import com.emberr.domain.model.DatabaseColumnTarget
import com.emberr.domain.model.DatabaseFilter
import com.emberr.domain.model.DatabaseFilterCondition
import com.emberr.domain.model.PropertyValueType
import com.emberr.domain.model.valueTypeOf
import com.emberr.presentation.shared.components.people.displayName
import com.emberr.presentation.shared.components.people.rememberPeopleToPick
import com.emberr.presentation.shared.editor.blockViews.property.formatPropertyDate
import com.emberr.presentation.shared.editor.blockViews.database.DatabaseBackgroundColorSection
import com.emberr.presentation.shared.editor.blockViews.database.DatabaseBlockEditor
import com.emberr.presentation.shared.editor.blockViews.database.DatabaseFilterEditor
import com.emberr.presentation.shared.editor.blockViews.database.DatabaseMenuLayer
import com.emberr.presentation.shared.editor.blockViews.database.DatabaseMenuMessage
import com.emberr.presentation.shared.editor.blockViews.database.DatabaseMenuOption
import com.emberr.presentation.shared.editor.blockViews.database.DatabaseMenuSectionDivider
import com.emberr.presentation.shared.editor.blockViews.database.DatabaseMenuSectionLabel
import com.emberr.presentation.shared.editor.blockViews.database.DatabaseOptionIcon
import com.emberr.presentation.shared.editor.blockViews.database.DatabaseTextColorSection
import com.emberr.presentation.shared.editor.blockViews.database.databaseBackgroundColorFor
import com.emberr.presentation.shared.editor.blockViews.database.databaseTextColorFor
import com.emberr.presentation.shared.editor.blockViews.database.displayLabelOf
import com.emberr.presentation.shared.editor.blockViews.database.displayName
import com.emberr.presentation.shared.editor.blockViews.database.iconOf
import emberr.shared.generated.resources.Res
import emberr.shared.generated.resources.palette
import emberr.shared.generated.resources.plus
import emberr.shared.generated.resources.database_add_rule
import emberr.shared.generated.resources.database_color
import emberr.shared.generated.resources.database_color_rule
import emberr.shared.generated.resources.database_color_rule_summary
import emberr.shared.generated.resources.database_color_rule_summary_without_value
import emberr.shared.generated.resources.database_color_rules
import emberr.shared.generated.resources.database_color_rules_explanation
import emberr.shared.generated.resources.database_delete_rule
import emberr.shared.generated.resources.database_quoted_value
import emberr.shared.generated.resources.database_when
import emberr.shared.generated.resources.database_when_this_property_matches
import org.jetbrains.compose.resources.stringResource

private val RuleSwatchSize = 12.dp

/** Shows the Color rules row with the number of rules, and opens the list of rules with a way to add one. */
@Composable
internal fun DatabaseColorRulesOption(block: DatabaseBlock, editor: DatabaseBlockEditor) {
    DatabaseMenuLayer(
        title = stringResource(Res.string.database_color_rules),
        anchor = { openLayer ->
            DatabaseMenuOption(
                label = stringResource(Res.string.database_color_rules),
                icon = { DatabaseOptionIcon(Res.drawable.palette) },
                trailing = if (block.colorRules.isEmpty()) null else {
                    {
                        Text(
                            text = block.colorRules.size.toString(),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.outline,
                            maxLines = 1
                        )
                    }
                },
                onClick = openLayer
            )
        }
    ) { _ ->
        if (block.colorRules.isEmpty()) {
            DatabaseMenuMessage(
                text = stringResource(Res.string.database_color_rules_explanation),
                color = MaterialTheme.colorScheme.outline
            )
        }
        block.colorRules.forEach { rule ->
            key(rule.id) {
                DatabaseColorRuleOption(block = block, rule = rule, editor = editor)
            }
        }
        DatabaseMenuLayer(
            title = stringResource(Res.string.database_add_rule),
            anchor = { openLayer ->
                DatabaseMenuOption(label = stringResource(Res.string.database_add_rule), icon = { DatabaseOptionIcon(Res.drawable.plus) }, onClick = openLayer)
            }
        ) { closeLayerAnd ->
            DatabaseMenuSectionLabel(text = stringResource(Res.string.database_when_this_property_matches))
            (listOf<DatabaseColumnTarget>(DatabaseColumnTarget.NotesTitle) + block.columns).forEach { column ->
                DatabaseMenuOption(
                    label = block.displayLabelOf(column),
                    icon = { DatabaseOptionIcon(block.iconOf(column)) },
                    onClick = { closeLayerAnd { editor.addColorRule(block.id, column) } }
                )
            }
        }
    }
}

/** Shows one color rule as its summary and swatch, and opens its condition, target and color pickers. */
@Composable
private fun DatabaseColorRuleOption(block: DatabaseBlock, rule: DatabaseColorRule, editor: DatabaseBlockEditor) {
    /** Saves [change] applied to this rule. */
    fun changeRule(change: (DatabaseColorRule) -> DatabaseColorRule) = editor.changeColorRule(block.id, rule.id, change)
    val people = rememberPeopleToPick().orEmpty()

    DatabaseMenuLayer(
        title = stringResource(Res.string.database_color_rule),
        anchor = { openLayer ->
            DatabaseMenuOption(
                label = block.summaryOf(rule.condition) { personNoteId -> people.firstOrNull { it.id == personNoteId }?.displayName() },
                icon = { DatabaseColorRuleSwatch(rule) },
                onClick = openLayer
            )
        }
    ) { closeLayerAnd ->
        DatabaseMenuSectionLabel(text = stringResource(Res.string.database_when))
        DatabaseFilterEditor(
            block = block,
            filter = rule.condition,
            editor = editor,
            onChange = { change -> changeRule { it.copy(condition = change(it.condition)) } },
            onRemove = { closeLayerAnd { editor.removeColorRule(block.id, rule.id) } },
            removeLabel = stringResource(Res.string.database_delete_rule)
        )

        DatabaseMenuSectionDivider()
        DatabaseMenuSectionLabel(text = stringResource(Res.string.database_color))
        DatabaseColorRuleTarget.entries.forEach { target ->
            DatabaseMenuOption(
                label = target.displayName(),
                isSelected = target == rule.target,
                onClick = { changeRule { it.copy(target = target) } }
            )
        }

        DatabaseMenuSectionDivider()
        DatabaseTextColorSection(selectedColorName = rule.textColorName) { colorName -> changeRule { it.copy(textColorName = colorName) } }

        DatabaseMenuSectionDivider()
        DatabaseBackgroundColorSection(selectedColorName = rule.backgroundColorName) { colorName -> changeRule { it.copy(backgroundColorName = colorName) } }
    }
}

/** Shows a small dot in the rule's background color, else its text color, else grey. */
@Composable
private fun DatabaseColorRuleSwatch(rule: DatabaseColorRule) {
    val backgroundColor = databaseBackgroundColorFor(rule.backgroundColorName)
    val textColor = databaseTextColorFor(rule.textColorName)
    val color = when {
        backgroundColor != null -> backgroundColor
        textColor != null -> textColor
        else -> MaterialTheme.colorScheme.outline
    }
    Box(
        modifier = Modifier
            .size(RuleSwatchSize)
            .clip(CircleShape)
            .background(color)
    )
}

/** Returns a rule's condition as one line, such as "Status is Done". */
@Composable
private fun DatabaseBlock.summaryOf(condition: DatabaseFilter, personNameOf: (personNoteId: String) -> String?): String {
    val valueText = filterValueText(condition, valueTypeOf(condition.target) ?: PropertyValueType.TEXT, personNameOf)
    val columnLabel = displayLabelOf(condition.target)
    val conditionLabel = condition.condition.displayName()
    return if (valueText == null) {
        stringResource(Res.string.database_color_rule_summary_without_value, columnLabel, conditionLabel)
    } else {
        stringResource(Res.string.database_color_rule_summary, columnLabel, conditionLabel, valueText)
    }
}

/** Returns the value a condition compares with as text, or null when it needs none or none is picked yet. */
@Composable
private fun filterValueText(filter: DatabaseFilter, valueType: PropertyValueType, personNameOf: (personNoteId: String) -> String?): String? {
    if (!filter.condition.needsValue) return null
    if (valueType.holdsDate && filter.condition == DatabaseFilterCondition.IS_WITHIN) {
        val dateRange = filter.dateRange ?: return null
        return dateRange.displayName().lowercase()
    }
    if (valueType.holdsDate) {
        val relativeDate = filter.relativeDate
        val date = filter.date
        return when {
            relativeDate != null -> relativeDate.displayName().lowercase()
            date != null -> formatPropertyDate(date)
            else -> null
        }
    }
    if (valueType.holdsTags) return filter.tagName
    if (valueType.holdsPeople) {
        val personNoteId = filter.personNoteId ?: return null
        return personNameOf(personNoteId)
    }
    val typedText = filter.text.trim()
    if (typedText.isEmpty()) return null
    return stringResource(Res.string.database_quoted_value, typedText)
}
