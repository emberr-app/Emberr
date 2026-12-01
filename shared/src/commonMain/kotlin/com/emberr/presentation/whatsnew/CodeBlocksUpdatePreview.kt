package com.emberr.presentation.whatsnew

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.emberr.domain.code.PLAIN_TEXT_CODE_LANGUAGE
import com.emberr.domain.code.detectedCodeLanguage
import com.emberr.domain.model.CodeBlock
import com.emberr.domain.util.system.isDesktopPlatform
import com.emberr.presentation.shared.components.EmberrBottomSheetOption
import com.emberr.presentation.shared.components.EmberrButtonPrimary
import com.emberr.presentation.shared.components.EmberrDesktopMenuOption
import com.emberr.presentation.shared.components.EmberrSwitch
import com.emberr.presentation.shared.components.customEmberrShadow
import com.emberr.presentation.shared.components.emberrBorder
import com.emberr.presentation.shared.components.emberrBorderWidth
import com.emberr.presentation.shared.components.emberrSoftBorderColor
import com.emberr.presentation.shared.editor.blockViews.code.CodeBlockHeader
import com.emberr.presentation.shared.editor.blockViews.code.codeBlockLinesModifier
import com.emberr.presentation.shared.editor.blockViews.code.rememberCodeHighlighting
import com.emberr.presentation.shared.editor.text.blockContentModifier
import com.emberr.presentation.shared.editor.text.blockTextStyle
import com.emberr.presentation.shared.editor.text.blockVerticalPadding
import com.emberr.ui.theme.LocalAppIsDark
import emberr.shared.generated.resources.Res
import emberr.shared.generated.resources.common_close
import emberr.shared.generated.resources.editor_code_line_numbers
import emberr.shared.generated.resources.editor_code_options
import emberr.shared.generated.resources.editor_code_placeholder
import emberr.shared.generated.resources.editor_code_wrap_lines
import emberr.shared.generated.resources.whatsnew_preview_code_title
import kotlinx.coroutines.delay
import kotlin.time.Duration.Companion.milliseconds
import org.jetbrains.compose.resources.stringResource

private const val SAMPLE_CODE = "fun main() {\n    val days = 3\n    repeat(days) { day ->\n        println(\"Day \$day\")\n    }\n}"
private const val FALLBACK_SAMPLE_LANGUAGE = "kotlin"
private const val PREVIEW_CODE_BLOCK_ID = "whatsnew_preview_code_block"
private val DesktopOptionsMenuShape = RoundedCornerShape(18.dp)
private val DesktopOptionsMenuWidth = 220.dp
private val DesktopOptionsMenuTopOffset = 28.dp
private val OptionsMenuGrowsFromTopEnd = TransformOrigin(pivotFractionX = 1f, pivotFractionY = 0f)
private val MobileSheetShape = RoundedCornerShape(topStart = 26.dp, topEnd = 26.dp)
private val MobileSheetScrimColor = Color.Black.copy(alpha = 0.2f)
private const val PLACEHOLDER_ALPHA = 0.35f

@Composable
internal fun CodeBlocksUpdatePreview() {
    val guessedLanguage = remember { detectedCodeLanguage(SAMPLE_CODE) ?: FALLBACK_SAMPLE_LANGUAGE }
    var code by remember { mutableStateOf("") }
    var language by remember { mutableStateOf(PLAIN_TEXT_CODE_LANGUAGE) }
    var showsLineNumbers by remember { mutableStateOf(false) }
    var isOptionsMenuShown by remember { mutableStateOf(false) }
    var arePasteKeysShown by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        while (true) {
            code = ""
            language = PLAIN_TEXT_CODE_LANGUAGE
            showsLineNumbers = false
            isOptionsMenuShown = false
            delay(1200.milliseconds)
            arePasteKeysShown = isDesktopPlatform
            delay(250.milliseconds)
            code = SAMPLE_CODE
            delay(250.milliseconds)
            arePasteKeysShown = false
            delay(450.milliseconds)
            language = guessedLanguage
            delay(1800.milliseconds)
            isOptionsMenuShown = true
            delay(900.milliseconds)
            showsLineNumbers = true
            delay(1100.milliseconds)
            isOptionsMenuShown = false
            delay(2600.milliseconds)
        }
    }

    val codeBlock = CodeBlock(
        id = PREVIEW_CODE_BLOCK_ID,
        code = code,
        language = language,
        showsLineNumbers = showsLineNumbers
    )

    UpdatePreviewFrame {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(top = UpdatePreviewNoteTopPadding)
        ) {
            UpdatePreviewNoteTopButtons(modifier = Modifier.padding(horizontal = 16.dp))
            Spacer(modifier = Modifier.height(18.dp))
            Text(
                text = stringResource(Res.string.whatsnew_preview_code_title),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.padding(horizontal = 24.dp)
            )
            Spacer(modifier = Modifier.height(8.dp))
            PreviewCodeBlock(block = codeBlock, isDesktopOptionsMenuShown = isDesktopPlatform && isOptionsMenuShown)
        }
        if (isDesktopPlatform) {
            UpdatePreviewKeyCaps(
                keys = listOf("Ctrl", "V"),
                isShown = arePasteKeysShown,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 12.dp, end = 14.dp)
            )
        } else {
            MobileCodeOptionsSheetCopy(isShown = isOptionsMenuShown, block = codeBlock)
        }
    }
}

@Composable
private fun PreviewCodeBlock(block: CodeBlock, isDesktopOptionsMenuShown: Boolean) {
    val codeStyle = blockTextStyle(block, LocalAppIsDark.current)
    val codeHighlighting = rememberCodeHighlighting(block.language)
    val coloredCode = remember(block.code, codeHighlighting) { codeHighlighting.filter(AnnotatedString(block.code)).text }
    var codeLayout by remember { mutableStateOf<TextLayoutResult?>(null) }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = blockVerticalPadding(block))
    ) {
        Box(modifier = blockContentModifier(block)) {
            Column {
                CodeBlockHeader(block = block, onUpdateOptions = { _, _, _ -> })
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .then(codeBlockLinesModifier(block, codeLayout, codeStyle))
                ) {
                    if (block.code.isEmpty()) {
                        Text(
                            text = stringResource(Res.string.editor_code_placeholder),
                            style = codeStyle.copy(color = MaterialTheme.colorScheme.onSurface.copy(alpha = PLACEHOLDER_ALPHA))
                        )
                    } else {
                        Text(
                            text = coloredCode,
                            style = codeStyle,
                            onTextLayout = { layout -> codeLayout = layout }
                        )
                    }
                }
            }
            DesktopCodeOptionsMenuCopy(
                isShown = isDesktopOptionsMenuShown,
                block = block,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = DesktopOptionsMenuTopOffset)
            )
        }
    }
}

@Composable
private fun DesktopCodeOptionsMenuCopy(isShown: Boolean, block: CodeBlock, modifier: Modifier = Modifier) {
    AnimatedVisibility(
        visible = isShown,
        enter = fadeIn(tween(120)) + scaleIn(tween(120), initialScale = 0.96f, transformOrigin = OptionsMenuGrowsFromTopEnd),
        exit = fadeOut(tween(120)) + scaleOut(tween(120), targetScale = 0.96f, transformOrigin = OptionsMenuGrowsFromTopEnd),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier
                .width(DesktopOptionsMenuWidth)
                .customEmberrShadow(DesktopOptionsMenuShape)
                .clip(DesktopOptionsMenuShape)
                .background(MaterialTheme.colorScheme.surface)
                .border(emberrBorderWidth, emberrSoftBorderColor, DesktopOptionsMenuShape)
                .padding(horizontal = 6.dp, vertical = 8.dp)
        ) {
            EmberrDesktopMenuOption(
                label = stringResource(Res.string.editor_code_line_numbers),
                onClick = {},
                trailing = { EmberrSwitch(isOn = block.showsLineNumbers) }
            )
            EmberrDesktopMenuOption(
                label = stringResource(Res.string.editor_code_wrap_lines),
                onClick = {},
                trailing = { EmberrSwitch(isOn = block.wrapsLines) }
            )
        }
    }
}

@Composable
private fun BoxScope.MobileCodeOptionsSheetCopy(isShown: Boolean, block: CodeBlock) {
    val sheetColor = if (LocalAppIsDark.current) MaterialTheme.colorScheme.surface else MaterialTheme.colorScheme.background

    AnimatedVisibility(
        visible = isShown,
        enter = fadeIn(tween(220)),
        exit = fadeOut(tween(220)),
        modifier = Modifier.matchParentSize()
    ) {
        Box(modifier = Modifier.fillMaxSize().background(MobileSheetScrimColor))
    }
    AnimatedVisibility(
        visible = isShown,
        enter = slideInVertically(tween(280)) { fullHeight -> fullHeight },
        exit = slideOutVertically(tween(240)) { fullHeight -> fullHeight },
        modifier = Modifier.align(Alignment.BottomCenter)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .customEmberrShadow(MobileSheetShape)
                .clip(MobileSheetShape)
                .background(sheetColor)
                .emberrBorder(MobileSheetShape)
                .padding(bottom = 16.dp)
        ) {
            Text(
                text = stringResource(Res.string.editor_code_options),
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 28.dp, bottom = 20.dp)
            )
            EmberrBottomSheetOption(
                label = stringResource(Res.string.editor_code_line_numbers),
                onClick = {},
                trailing = { EmberrSwitch(isOn = block.showsLineNumbers) }
            )
            EmberrBottomSheetOption(
                label = stringResource(Res.string.editor_code_wrap_lines),
                onClick = {},
                trailing = { EmberrSwitch(isOn = block.wrapsLines) }
            )
            EmberrButtonPrimary(
                text = stringResource(Res.string.common_close),
                onClick = {},
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 20.dp, end = 20.dp, top = 12.dp)
            )
        }
    }
}
