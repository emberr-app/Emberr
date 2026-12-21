// The pill in the AI chat that shows and changes which model answers: a local model or an external provider.
package com.emberr.presentation.ai.chat

import com.emberr.presentation.shared.components.menus.EmberrMobileMenu
import com.emberr.presentation.shared.components.menus.EmberrMobileMenuOption
import com.emberr.presentation.shared.components.menus.mobileMenuArea
import com.emberr.presentation.shared.components.menus.mobileMenuTrigger
import com.emberr.presentation.shared.components.menus.opensMobileMenuOnHold
import com.emberr.presentation.shared.components.menus.rememberMobileMenuAnchor
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.emberr.domain.ai.AiGenerationMode
import com.emberr.domain.ai.external.ExternalAiProvider
import com.emberr.domain.ai.external.ExternalAiProviderConfig
import com.emberr.domain.util.system.isDesktopPlatform
import com.emberr.presentation.ai.RagViewModel
import com.emberr.presentation.ai.settings.label
import com.emberr.presentation.shared.components.menus.EmberrDesktopMenu
import com.emberr.presentation.shared.components.menus.EmberrDesktopMenuOption
import com.emberr.presentation.shared.components.visuals.EmberrShadowElevation
import emberr.shared.generated.resources.Res
import emberr.shared.generated.resources.chevron_down
import org.jetbrains.compose.resources.painterResource
import emberr.shared.generated.resources.ai_choose_ai_model
import emberr.shared.generated.resources.ai_model_local
import emberr.shared.generated.resources.ai_model_unavailable
import org.jetbrains.compose.resources.stringResource

private val PillStartPadding = 14.dp
private val PillEndPadding = 7.dp
private val PillChevronGap = 10.dp
private val PillChevronDrop = 2.dp
private val PillChevronSize = 16.dp

/** Shows the model that answers and opens a menu to switch to another installed local model or external provider. */
@Composable
internal fun ModelPickerPill(viewModel: RagViewModel) {
    val aiGenerationMode by viewModel.aiGenerationMode.collectAsState()
    val selectedExternalAiProvider by viewModel.selectedExternalAiProvider.collectAsState()
    val installedLocalModels by viewModel.installedLocalModels.collectAsState()
    val selectedLocalModelFileName by viewModel.selectedLocalModelFileName.collectAsState()
    var showPicker by remember { mutableStateOf(false) }
    val pickerMenuAnchor = rememberMobileMenuAnchor()

    val selectableLocalModels = if (viewModel.localAiUnsupportedReason == null) {
        installedLocalModels
    } else {
        emptyList()
    }

    var selectedExternalModelName by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(selectedExternalAiProvider, aiGenerationMode) {
        selectedExternalModelName = viewModel.getExternalAiConfig(selectedExternalAiProvider)?.model
    }

    val label = if (aiGenerationMode == AiGenerationMode.LOCAL) {
        selectableLocalModels.find { it.fileName == selectedLocalModelFileName }?.displayName
            ?: stringResource(if (viewModel.localAiUnsupportedReason == null) Res.string.ai_model_local else Res.string.ai_model_unavailable)
    } else {
        selectedExternalModelName?.takeIf { it.isNotBlank() } ?: selectedExternalAiProvider.label()
    }

    val externalConfigs = remember { mutableStateMapOf<ExternalAiProvider, ExternalAiProviderConfig?>() }
    var configsLoaded by remember { mutableStateOf(false) }

    LaunchedEffect(showPicker) {
        if (!showPicker) return@LaunchedEffect
        viewModel.refreshInstalledLocalModels()
        ExternalAiProvider.entries.forEach { provider ->
            externalConfigs[provider] = viewModel.getExternalAiConfig(provider)
        }
        configsLoaded = true
    }

    Box(
        modifier = if (isDesktopPlatform) {
            Modifier
        } else {
            Modifier
                .mobileMenuArea(pickerMenuAnchor)
                .mobileMenuTrigger(pickerMenuAnchor)
                .opensMobileMenuOnHold(pickerMenuAnchor) { showPicker = true }
        }
    ) {
        Surface(
            shape = RoundedCornerShape(50),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 0.dp,
            shadowElevation = EmberrShadowElevation.None,
            modifier = Modifier
                .clip(RoundedCornerShape(50))
                .clickable { showPicker = true }
        ) {
            Row(
                modifier = Modifier.padding(start = PillStartPadding, end = PillEndPadding, top = 6.dp, bottom = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(PillChevronGap)
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.widthIn(max = 110.dp)
                )
                Icon(
                    painterResource(Res.drawable.chevron_down),
                    contentDescription = stringResource(Res.string.ai_choose_ai_model),
                    tint = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.offset(y = PillChevronDrop).size(PillChevronSize)
                )
            }
        }

        if (isDesktopPlatform) {
            EmberrDesktopMenu(
                expanded = showPicker,
                onDismissRequest = { showPicker = false }
            ) {
                Column(modifier = Modifier.width(240.dp)) {
                    selectableLocalModels.forEach { model ->
                        EmberrDesktopMenuOption(
                            label = model.displayName,
                            isSelected = aiGenerationMode == AiGenerationMode.LOCAL &&
                                    selectedLocalModelFileName == model.fileName,
                            onClick = { showPicker = false; viewModel.selectLocalModel(model.fileName) }
                        )
                    }
                    if (configsLoaded) {
                        ExternalAiProvider.entries.forEach { provider ->
                            val config = externalConfigs[provider]
                            val isConfigured = !config?.apiKey.isNullOrBlank()
                            if (isConfigured) {
                                EmberrDesktopMenuOption(
                                    label = config.model.takeIf { it.isNotBlank() } ?: provider.label(),
                                    isSelected = aiGenerationMode == AiGenerationMode.EXTERNAL &&
                                            selectedExternalAiProvider == provider,
                                    onClick = { showPicker = false; viewModel.selectExternalProvider(provider) }
                                )
                            }
                        }
                    }
                }
            }
        } else {
            EmberrMobileMenu(anchor = pickerMenuAnchor, expanded = showPicker, onDismissRequest = { showPicker = false }) {
                selectableLocalModels.forEach { model ->
                    EmberrMobileMenuOption(
                        label = model.displayName,
                        isSelected = aiGenerationMode == AiGenerationMode.LOCAL &&
                                selectedLocalModelFileName == model.fileName,
                        onClick = { showPicker = false; viewModel.selectLocalModel(model.fileName) }
                    )
                }
                if (configsLoaded) {
                    ExternalAiProvider.entries.forEach { provider ->
                        val config = externalConfigs[provider]
                        val isConfigured = !config?.apiKey.isNullOrBlank()
                        if (isConfigured) {
                            EmberrMobileMenuOption(
                                label = config.model.takeIf { it.isNotBlank() } ?: provider.label(),
                                isSelected = aiGenerationMode == AiGenerationMode.EXTERNAL &&
                                        selectedExternalAiProvider == provider,
                                onClick = { showPicker = false; viewModel.selectExternalProvider(provider) }
                            )
                        }
                    }
                }
            }
        }
    }
}
