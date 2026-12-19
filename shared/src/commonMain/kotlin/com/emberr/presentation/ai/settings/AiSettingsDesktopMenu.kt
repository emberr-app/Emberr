// The AI settings menu on desktop: model choice, knowledge source and a fine-tuning page.
package com.emberr.presentation.ai.settings

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.emberr.domain.ai.AiGenerationMode
import com.emberr.domain.ai.KnowledgeMode
import com.emberr.presentation.ai.RagViewModel
import com.emberr.presentation.shared.components.menus.EmberrDesktopMenuDivider
import com.emberr.presentation.shared.components.menus.EmberrDesktopMenuOption
import com.emberr.presentation.shared.components.menus.EmberrDesktopMenuSectionHeading
import com.emberr.presentation.shared.components.menus.EmberrMenuIcon
import emberr.shared.generated.resources.Res
import emberr.shared.generated.resources.chevron_left
import emberr.shared.generated.resources.ai_back_to_options
import emberr.shared.generated.resources.ai_external_ai
import emberr.shared.generated.resources.ai_external_ai_with_provider
import emberr.shared.generated.resources.ai_fine_tuning
import emberr.shared.generated.resources.ai_knowledge_source
import emberr.shared.generated.resources.ai_local_ai
import emberr.shared.generated.resources.ai_local_ai_unavailable
import emberr.shared.generated.resources.ai_response_length
import org.jetbrains.compose.resources.stringResource

private enum class AiSettingsMenuLevel { MAIN, FINE_TUNING }

private val AiSettingsMenuWidth = 260.dp

/** Shows the AI settings rows inside a desktop menu, switching between the main page and the fine-tuning page. */
@Composable
internal fun AiSettingsMenuContent(
    viewModel: RagViewModel,
    onLocalAiClick: () -> Unit,
    onExternalAiClick: () -> Unit,
    onDismiss: () -> Unit
) {
    val aiGenerationMode by viewModel.aiGenerationMode.collectAsState()
    val selectedExternalAiProvider by viewModel.selectedExternalAiProvider.collectAsState()
    val knowledgeMode by viewModel.knowledgeMode.collectAsState()
    val selectedMaxOutputTokens by viewModel.maxOutputTokens.collectAsState()
    var currentMenu by remember { mutableStateOf(AiSettingsMenuLevel.MAIN) }

    Column(modifier = Modifier.width(AiSettingsMenuWidth)) {
        when (currentMenu) {
            AiSettingsMenuLevel.MAIN -> {
                EmberrDesktopMenuOption(
                    label = if (viewModel.localAiUnsupportedReason == null)
                        stringResource(Res.string.ai_local_ai)
                    else
                        stringResource(Res.string.ai_local_ai_unavailable),
                    onClick = onLocalAiClick
                )
                EmberrDesktopMenuOption(
                    label = if (aiGenerationMode == AiGenerationMode.EXTERNAL)
                        stringResource(Res.string.ai_external_ai_with_provider, selectedExternalAiProvider.label())
                    else
                        stringResource(Res.string.ai_external_ai),
                    onClick = onExternalAiClick
                )
                EmberrDesktopMenuOption(
                    label = stringResource(Res.string.ai_fine_tuning),
                    onClick = { currentMenu = AiSettingsMenuLevel.FINE_TUNING }
                )
            }

            AiSettingsMenuLevel.FINE_TUNING -> {
                EmberrDesktopMenuOption(
                    icon = { EmberrMenuIcon(Res.drawable.chevron_left) },
                    label = stringResource(Res.string.ai_back_to_options),
                    onClick = { currentMenu = AiSettingsMenuLevel.MAIN }
                )
                EmberrDesktopMenuDivider()
                EmberrDesktopMenuSectionHeading(stringResource(Res.string.ai_knowledge_source))
                EmberrDesktopMenuOption(
                    label = KnowledgeMode.DEFAULT.label(),
                    isSelected = knowledgeMode == KnowledgeMode.DEFAULT,
                    onClick = { onDismiss(); viewModel.selectKnowledgeMode(KnowledgeMode.DEFAULT) }
                )
                EmberrDesktopMenuOption(
                    label = KnowledgeMode.NOTES_ONLY.label(),
                    isSelected = knowledgeMode == KnowledgeMode.NOTES_ONLY,
                    onClick = { onDismiss(); viewModel.selectKnowledgeMode(KnowledgeMode.NOTES_ONLY) }
                )
                EmberrDesktopMenuOption(
                    label = KnowledgeMode.WORLD_ONLY.label(),
                    isSelected = knowledgeMode == KnowledgeMode.WORLD_ONLY,
                    onClick = { onDismiss(); viewModel.selectKnowledgeMode(KnowledgeMode.WORLD_ONLY) }
                )
                EmberrDesktopMenuDivider()
                EmberrDesktopMenuSectionHeading(stringResource(Res.string.ai_response_length))
                responseLengthOptions.forEach { option ->
                    EmberrDesktopMenuOption(
                        label = stringResource(option.label),
                        isSelected = selectedMaxOutputTokens == option.tokens,
                        onClick = { onDismiss(); viewModel.selectMaxOutputTokens(option.tokens) }
                    )
                }
            }
        }
    }
}
