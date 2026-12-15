package com.emberr.presentation.whatsnew

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.emberr.domain.util.language.AppLanguage
import com.emberr.domain.util.system.isDesktopPlatform
import com.emberr.domain.util.time.FirstDayOfWeekPreference
import com.emberr.domain.util.time.TimeFormatPreference
import com.emberr.presentation.EXPANDED_BOTTOM_BAR_PILL_HEIGHT
import com.emberr.presentation.settings.components.SettingsActionRow
import com.emberr.presentation.settings.components.SettingsChoiceRow
import com.emberr.presentation.settings.components.SettingsDivider
import com.emberr.presentation.settings.components.SettingsGroup
import com.emberr.presentation.settings.components.label
import com.emberr.presentation.settings.home.SettingsSearchNoResults
import com.emberr.presentation.settings.home.SettingsSearchResult
import com.emberr.presentation.settings.home.SettingsSection
import com.emberr.presentation.settings.home.SettingsSectionCards
import com.emberr.presentation.settings.home.SettingsSidebarRow
import com.emberr.presentation.settings.home.SettingsSidebarSections
import com.emberr.presentation.settings.home.settingsSearchResults
import com.emberr.presentation.shared.TopBarFadeStyle
import com.emberr.presentation.shared.components.layout.EmberrSidebarSearchBar
import com.emberr.presentation.shared.components.buttons.TopBarIconButton
import com.emberr.presentation.shared.components.visuals.customEmberrShadow
import com.emberr.presentation.shared.components.visuals.emberrBorder
import com.emberr.presentation.shared.components.visuals.orHighContrastLine
import com.emberr.ui.theme.ColorThemePreference
import com.emberr.ui.theme.ThemePreference
import com.emberr.ui.theme.FontStylePreference
import emberr.shared.generated.resources.Res
import emberr.shared.generated.resources.chevron_left
import emberr.shared.generated.resources.common_back
import emberr.shared.generated.resources.search
import emberr.shared.generated.resources.settings_first_day_of_week
import emberr.shared.generated.resources.settings_font_size
import emberr.shared.generated.resources.settings_font_size_default
import emberr.shared.generated.resources.settings_font_style
import emberr.shared.generated.resources.settings_language
import emberr.shared.generated.resources.settings_search_placeholder
import emberr.shared.generated.resources.settings_theme
import emberr.shared.generated.resources.settings_theme_mode
import emberr.shared.generated.resources.settings_time_format
import emberr.shared.generated.resources.settings_title
import emberr.shared.generated.resources.settings_top_bar_fade
import kotlinx.coroutines.delay
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import kotlin.time.Duration.Companion.milliseconds

private val DesktopSettingsSidebarWidth = 300.dp
private val DesktopSettingsTopPadding = 36.dp
private const val SETTINGS_PAGE_FADE_MILLIS = 220
private const val SEARCH_PILL_RESIZE_MILLIS = 350

@Composable
internal fun SettingsUpdatePreview() {
    val searchedSettingTitle = stringResource(Res.string.settings_theme)
    val firstShownSection = if (isDesktopPlatform) SettingsSection.GENERAL else null
    var typedQuery by remember { mutableStateOf("") }
    var isSearchOpen by remember { mutableStateOf(false) }
    var isSearchPillPressed by remember { mutableStateOf(false) }
    var isResultPressed by remember { mutableStateOf(false) }
    var shownSection by remember { mutableStateOf(firstShownSection) }

    LaunchedEffect(searchedSettingTitle) {
        while (true) {
            isSearchPillPressed = false
            typedQuery = ""
            isSearchOpen = false
            isResultPressed = false
            shownSection = firstShownSection
            delay(1400.milliseconds)
            if (!isDesktopPlatform) {
                isSearchPillPressed = true
                delay(200.milliseconds)
                isSearchPillPressed = false
                isSearchOpen = true
                delay(600.milliseconds)
            }
            for (typedLength in 1..searchedSettingTitle.length) {
                typedQuery = searchedSettingTitle.take(typedLength)
                delay(150.milliseconds)
            }
            delay(900.milliseconds)
            isResultPressed = true
            delay(260.milliseconds)
            isResultPressed = false
            shownSection = SettingsSection.APPEARANCE
            delay(SETTINGS_PAGE_FADE_MILLIS.milliseconds)
            typedQuery = ""
            isSearchOpen = false
            delay((2800 - SETTINGS_PAGE_FADE_MILLIS).milliseconds)
        }
    }

    UpdatePreviewFrame {
        if (isDesktopPlatform) {
            DesktopSettingsPreview(
                typedQuery = typedQuery,
                searchedSettingTitle = searchedSettingTitle,
                isResultPressed = isResultPressed,
                shownSection = shownSection
            )
        } else {
            PhoneSettingsPreview(
                typedQuery = typedQuery,
                searchedSettingTitle = searchedSettingTitle,
                isSearchOpen = isSearchOpen,
                isSearchPillPressed = isSearchPillPressed,
                isResultPressed = isResultPressed,
                shownSection = shownSection
            )
        }
    }
}

@Composable
private fun DesktopSettingsPreview(
    typedQuery: String,
    searchedSettingTitle: String,
    isResultPressed: Boolean,
    shownSection: SettingsSection?
) {
    Row(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .width(DesktopSettingsSidebarWidth)
                .fillMaxHeight()
                .verticalScroll(rememberScrollState(), enabled = false)
                .padding(start = 40.dp, end = 20.dp, top = DesktopSettingsTopPadding)
        ) {
            EmberrSidebarSearchBar(
                query = typedQuery,
                onQueryChange = {},
                placeholder = stringResource(Res.string.settings_search_placeholder),
                modifier = Modifier.emberrBorder(CircleShape)
            )
            Spacer(modifier = Modifier.height(24.dp))
            if (typedQuery.isEmpty()) {
                SettingsSidebarSections(selectedSection = shownSection, onSectionClick = {})
            } else {
                SidebarSearchResultRows(
                    results = settingsSearchResults(typedQuery),
                    pressedTitle = searchedSettingTitle.takeIf { isResultPressed }
                )
            }
        }

        VerticalDivider(
            color = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f).orHighContrastLine(),
            modifier = Modifier
                .fillMaxHeight()
                .padding(top = DesktopSettingsTopPadding, bottom = DesktopSettingsTopPadding)
        )

        Crossfade(
            targetState = shownSection,
            animationSpec = tween(SETTINGS_PAGE_FADE_MILLIS),
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
                .padding(start = 56.dp, end = 64.dp, top = DesktopSettingsTopPadding),
            label = "desktop_settings_page"
        ) { section ->
            if (section != null) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = stringResource(section.titleResource),
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onBackground,
                        modifier = Modifier.padding(start = 6.dp, bottom = 20.dp)
                    )
                    SettingsSectionPreviewRows(section = section, topPadding = 0.dp)
                }
            }
        }
    }
}

@Composable
private fun SidebarSearchResultRows(results: List<SettingsSearchResult>, pressedTitle: String?) {
    if (results.isEmpty()) {
        SettingsSearchNoResults(modifier = Modifier.fillMaxWidth().padding(top = 24.dp))
        return
    }
    Column(modifier = Modifier.fillMaxWidth()) {
        results.forEach { result ->
            SettingsSidebarRow(
                icon = painterResource(result.icon),
                title = result.title,
                isSelected = result.title == pressedTitle,
                onClick = {}
            )
        }
    }
}

@Composable
private fun PhoneSettingsPreview(
    typedQuery: String,
    searchedSettingTitle: String,
    isSearchOpen: Boolean,
    isSearchPillPressed: Boolean,
    isResultPressed: Boolean,
    shownSection: SettingsSection?
) {
    Box(modifier = Modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize()) {
            PhoneSettingsHeader(
                title = shownSection?.let { section -> stringResource(section.titleResource) }
                    ?: stringResource(Res.string.settings_title)
            )
            Crossfade(
                targetState = PhoneSettingsContent(shownSection, shownSection == null && typedQuery.isNotEmpty()),
                animationSpec = tween(SETTINGS_PAGE_FADE_MILLIS),
                label = "phone_settings_content"
            ) { content ->
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState(), enabled = false)
                ) {
                    when {
                        content.section != null -> SettingsSectionPreviewRows(section = content.section)
                        content.showsSearchResults -> PhoneSearchResultRows(
                            results = settingsSearchResults(typedQuery),
                            pressedTitle = searchedSettingTitle.takeIf { isResultPressed }
                        )
                        else -> SettingsSectionCards(onSectionClick = {})
                    }
                }
            }
        }

        AnimatedVisibility(
            visible = shownSection == null,
            enter = fadeIn(tween(SETTINGS_PAGE_FADE_MILLIS)),
            exit = fadeOut(tween(SETTINGS_PAGE_FADE_MILLIS)),
            modifier = Modifier.align(Alignment.BottomCenter)
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                PhoneSearchPill(query = typedQuery, isOpen = isSearchOpen, isPressed = isSearchPillPressed)
                Spacer(modifier = Modifier.height(12.dp))
                AnimatedVisibility(
                    visible = isSearchOpen,
                    enter = expandVertically(tween(260)),
                    exit = shrinkVertically(tween(220))
                ) {
                    UpdatePreviewKeyboard()
                }
            }
        }
    }
}

private data class PhoneSettingsContent(val section: SettingsSection?, val showsSearchResults: Boolean)

@Composable
private fun PhoneSettingsHeader(title: String) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = UpdatePreviewNoteTopPadding, start = 16.dp, end = 16.dp, bottom = 8.dp)
    ) {
        Box(modifier = Modifier.align(Alignment.CenterStart)) {
            TopBarIconButton(
                icon = painterResource(Res.drawable.chevron_left),
                contentDescription = stringResource(Res.string.common_back),
                bgColor = MaterialTheme.colorScheme.background,
                tint = MaterialTheme.colorScheme.primary,
                onClick = {}
            )
        }
        Text(
            text = title,
            style = MaterialTheme.typography.bodyLarge,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .align(Alignment.Center)
                .padding(horizontal = 56.dp)
        )
    }
}

@Composable
private fun PhoneSearchResultRows(results: List<SettingsSearchResult>, pressedTitle: String?) {
    if (results.isEmpty()) {
        SettingsSearchNoResults(modifier = Modifier.fillMaxWidth().padding(top = 48.dp))
        return
    }
    SettingsGroup(title = null) {
        results.forEachIndexed { index, result ->
            if (index > 0) SettingsDivider()
            PressableSettingsRow(isPressed = result.title == pressedTitle) {
                SettingsActionRow(
                    icon = painterResource(result.icon),
                    title = result.title,
                    trailingLabel = result.trailingLabel,
                    onClick = {}
                )
            }
        }
    }
}

@Composable
private fun PressableSettingsRow(isPressed: Boolean, row: @Composable () -> Unit) {
    val pressedShade by animateColorAsState(
        targetValue = if (isPressed) MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f) else Color.Transparent,
        animationSpec = tween(150),
        label = "settings_row_pressed"
    )
    Box(modifier = Modifier.background(pressedShade)) {
        row()
    }
}

@Composable
private fun PhoneSearchPill(query: String, isOpen: Boolean, isPressed: Boolean) {
    val pressedShade by animateColorAsState(
        targetValue = if (isPressed) MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f) else Color.Transparent,
        animationSpec = tween(150),
        label = "search_pill_pressed"
    )

    Row(
        modifier = Modifier
            .padding(horizontal = 16.dp)
            .emberrBorder(CircleShape)
            .customEmberrShadow(CircleShape)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.surface)
            .background(pressedShade)
            .animateContentSize(tween(SEARCH_PILL_RESIZE_MILLIS, easing = FastOutSlowInEasing))
            .then(if (isOpen) Modifier.fillMaxWidth() else Modifier)
            .height(EXPANDED_BOTTOM_BAR_PILL_HEIGHT)
            .padding(horizontal = 20.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            painter = painterResource(Res.drawable.search),
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.6f),
            modifier = Modifier.size(18.dp)
        )
        Spacer(modifier = Modifier.width(10.dp))
        if (query.isEmpty()) {
            Text(
                text = stringResource(Res.string.settings_search_placeholder),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.45f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        } else {
            Text(
                text = query,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1
            )
        }
        if (isOpen) UpdatePreviewCaret(height = 18.dp)
    }
}

@Composable
private fun SettingsSectionPreviewRows(section: SettingsSection, topPadding: Dp = 22.dp) {
    SettingsGroup(title = null, topPadding = topPadding) {
        if (section == SettingsSection.APPEARANCE) {
            SettingsChoiceRow(
                title = stringResource(Res.string.settings_theme_mode),
                value = ThemePreference.SYSTEM.label(),
                choices = emptyList()
            )
            SettingsDivider()
            SettingsActionRow(
                title = stringResource(Res.string.settings_theme),
                trailingLabel = ColorThemePreference.EMBERR.label(),
                onClick = {}
            )
            SettingsDivider()
            SettingsChoiceRow(
                title = stringResource(Res.string.settings_top_bar_fade),
                value = TopBarFadeStyle.BLUR.label(isProgressive = false),
                choices = emptyList()
            )
            SettingsDivider()
            SettingsChoiceRow(
                title = stringResource(Res.string.settings_font_size),
                value = stringResource(Res.string.settings_font_size_default),
                choices = emptyList()
            )
            SettingsDivider()
            SettingsChoiceRow(
                title = stringResource(Res.string.settings_font_style),
                value = FontStylePreference.POPPINS.label(),
                choices = emptyList()
            )
        } else {
            SettingsActionRow(
                title = stringResource(Res.string.settings_language),
                trailingLabel = AppLanguage.SYSTEM.label(),
                onClick = {}
            )
            SettingsDivider()
            SettingsChoiceRow(
                title = stringResource(Res.string.settings_time_format),
                value = TimeFormatPreference.SYSTEM.label(),
                choices = emptyList()
            )
            SettingsDivider()
            SettingsChoiceRow(
                title = stringResource(Res.string.settings_first_day_of_week),
                value = FirstDayOfWeekPreference.SYSTEM.label(),
                choices = emptyList()
            )
        }
    }
}
