// Describes the pages of What's New and lists the ones phones show.
package com.emberr.presentation.whatsnew

import androidx.compose.runtime.Composable
import emberr.shared.generated.resources.Res
import emberr.shared.generated.resources.editor_block_reading_list
import emberr.shared.generated.resources.settings_plugin_smart_math
import emberr.shared.generated.resources.whatsnew_reading_list_description
import emberr.shared.generated.resources.whatsnew_reminders_description
import emberr.shared.generated.resources.whatsnew_reminders_heading
import emberr.shared.generated.resources.whatsnew_smart_math_description_mobile
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

/** One full page of What's New, over its own backdrop. */
internal sealed interface WhatsNewPage {
    val backdrop: WhatsNewBackdrop

    /** The first page, with the logo and the version. */
    class Intro(override val backdrop: WhatsNewBackdrop) : WhatsNewPage

    /** A page about one feature, with a moving preview of it. */
    class Feature(
        override val backdrop: WhatsNewBackdrop,
        val heading: StringResource,
        val description: @Composable () -> String,
        val preview: @Composable () -> Unit
    ) : WhatsNewPage

    /** The last page, with the smaller changes. */
    class SmallerChanges(override val backdrop: WhatsNewBackdrop) : WhatsNewPage
}

/** The pages phones and tablets show. */
internal val MobileWhatsNewPages: List<WhatsNewPage> = listOf(
    WhatsNewPage.Intro(WhatsNewBackdrop.SKY),
    readingListPage(WhatsNewBackdrop.SAND),
    WhatsNewPage.Feature(
        backdrop = WhatsNewBackdrop.ROSE,
        heading = Res.string.whatsnew_reminders_heading,
        description = { stringResource(Res.string.whatsnew_reminders_description) },
        preview = { MoreRemindersPreview(notificationHasButtons = true) }
    ),
    WhatsNewPage.Feature(
        backdrop = WhatsNewBackdrop.SAGE,
        heading = Res.string.settings_plugin_smart_math,
        description = { stringResource(Res.string.whatsnew_smart_math_description_mobile) },
        preview = { SmartMathPreview() }
    ),
    WhatsNewPage.SmallerChanges(WhatsNewBackdrop.BROWN)
)

/** The reading list page, which phones and desktop share. */
internal fun readingListPage(backdrop: WhatsNewBackdrop): WhatsNewPage = WhatsNewPage.Feature(
    backdrop = backdrop,
    heading = Res.string.editor_block_reading_list,
    description = { stringResource(Res.string.whatsnew_reading_list_description, readingListSlashCommand()) },
    preview = { ReadingListPreview() }
)

/** What is typed in a note to add a reading list, such as "/reading list". */
@Composable
internal fun readingListSlashCommand(): String = "/" + stringResource(Res.string.editor_block_reading_list).lowercase()
