// Lists the pages What's New shows on desktop.
package com.emberr.presentation.whatsnew

import com.emberr.domain.util.system.isLinuxDesktop
import emberr.shared.generated.resources.Res
import emberr.shared.generated.resources.settings_plugin_smart_math
import emberr.shared.generated.resources.settings_plugin_tabs
import emberr.shared.generated.resources.whatsnew_files_description
import emberr.shared.generated.resources.whatsnew_files_heading
import emberr.shared.generated.resources.whatsnew_reminders_description
import emberr.shared.generated.resources.whatsnew_reminders_description_without_buttons
import emberr.shared.generated.resources.whatsnew_reminders_heading
import emberr.shared.generated.resources.whatsnew_smart_math_description_desktop
import emberr.shared.generated.resources.whatsnew_tabs_description
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

/** The desktop pages in order; Done and Snooze are only shown on Linux, because other systems' notifications don't have them. */
internal val DesktopWhatsNewPages: List<WhatsNewPage> = listOf(
    WhatsNewPage.Intro(WhatsNewBackdrop.SKY),
    WhatsNewPage.Feature(
        backdrop = WhatsNewBackdrop.SAND,
        heading = Res.string.settings_plugin_tabs,
        description = { stringResource(Res.string.whatsnew_tabs_description) },
        preview = { TabsPreview() }
    ),
    readingListPage(WhatsNewBackdrop.ROSE),
    WhatsNewPage.Feature(
        backdrop = WhatsNewBackdrop.SKY,
        heading = Res.string.whatsnew_reminders_heading,
        description = { stringResource(remindersDescription()) },
        preview = { MoreRemindersPreview(notificationHasButtons = isLinuxDesktop) }
    ),
    WhatsNewPage.Feature(
        backdrop = WhatsNewBackdrop.SAGE,
        heading = Res.string.settings_plugin_smart_math,
        description = { stringResource(Res.string.whatsnew_smart_math_description_desktop) },
        preview = { SmartMathPreview() }
    ),
    WhatsNewPage.Feature(
        backdrop = WhatsNewBackdrop.BROWN,
        heading = Res.string.whatsnew_files_heading,
        description = { stringResource(Res.string.whatsnew_files_description) },
        preview = { MarkdownFilePreview() }
    ),
    WhatsNewPage.SmallerChanges(WhatsNewBackdrop.SAND)
)

/** Picks the reminders text that is true for this system's notifications. */
private fun remindersDescription(): StringResource =
    if (isLinuxDesktop) Res.string.whatsnew_reminders_description else Res.string.whatsnew_reminders_description_without_buttons
