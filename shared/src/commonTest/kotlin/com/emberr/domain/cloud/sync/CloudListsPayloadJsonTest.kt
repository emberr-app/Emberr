// Checks the JSON keys of the Cloud list items and when a list counts as changed.
package com.emberr.domain.cloud.sync

import com.emberr.data.local.room.entity.BirthdayReminderSettingsEntity
import com.emberr.data.local.room.entity.InboxItemStateEntity
import com.emberr.data.local.room.entity.NewItemDefaultEntity
import com.emberr.data.local.room.entity.PluginSettingEntity
import com.emberr.data.local.room.entity.TaskOccurrenceChangeEntity
import kotlinx.serialization.json.Json
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** Tests for how CloudListsPayload is written and compared. */
class CloudListsPayloadJsonTest {

    private val payloadJson = Json { ignoreUnknownKeys = true; encodeDefaults = true }

    /** Changes to one day of a repeating to-do travel under the taskOccurrenceChanges key. */
    @Test
    fun taskOccurrenceChangesAreSentUnderTheTaskOccurrenceChangesKey() {
        val payload = CloudListsPayload(
            taskOccurrenceChanges = listOf(TaskOccurrenceChangeEntity(blockId = "b", occurrenceDate = "2026-11-09", updatedAt = 9))
        )

        assertTrue("\"taskOccurrenceChanges\"" in payloadJson.encodeToString(payload))
    }

    /** Inbox marks and birthday reminder settings each travel under their own key. */
    @Test
    fun inboxStatesAndBirthdayReminderSettingsAreSentUnderTheirOwnKeys() {
        val payload = CloudListsPayload(
            inboxItemStates = listOf(InboxItemStateEntity("task|b|2026-12-10", isRead = true, isArchived = false, itemDate = "2026-12-10", updatedAt = 9)),
            birthdayReminderSettings = listOf(BirthdayReminderSettingsEntity(isEnabled = true, minuteOfDay = 540, updatedAt = 9))
        )

        val sentJson = payloadJson.encodeToString(payload)

        assertTrue("\"inboxItemStates\"" in sentJson)
        assertTrue("\"birthdayReminderSettings\"" in sentJson)
    }

    /** Marking an inbox item read makes the list differ from the Cloud copy. */
    @Test
    fun readingAnInboxItemMakesTheListDifferentFromTheCloudCopy() {
        val unread = InboxItemStateEntity("task|b|2026-12-10", isRead = false, isArchived = false, itemDate = "2026-12-10", updatedAt = 9)

        assertFalse(
            CloudListsPayload(inboxItemStates = listOf(unread.copy(isRead = true, updatedAt = 10)))
                .hasSameEntriesAs(CloudListsPayload(inboxItemStates = listOf(unread)))
        )
    }

    /** A plugin switch travels under its own key, and flipping it makes the list differ from the Cloud copy. */
    @Test
    fun pluginSettingsAreSentUnderTheirOwnKeyAndTurningOneOnChangesTheList() {
        val turnedOff = PluginSettingEntity(pluginId = "in_progress_todos", isEnabled = false, updatedAt = 9)
        val turnedOn = turnedOff.copy(isEnabled = true, updatedAt = 10)

        assertTrue("\"pluginSettings\"" in payloadJson.encodeToString(CloudListsPayload(pluginSettings = listOf(turnedOn))))
        assertFalse(CloudListsPayload(pluginSettings = listOf(turnedOn)).hasSameEntriesAs(CloudListsPayload(pluginSettings = listOf(turnedOff))))
    }

    /** Defaults for new items travel under their own key, and changing them makes the list differ from the Cloud copy. */
    @Test
    fun newItemDefaultsAreSentUnderTheirOwnKeyAndChangingOneChangesTheList() {
        val whenItStarts = NewItemDefaultEntity(settingId = "timed_reminders", value = "0", updatedAt = 9)
        val tenMinutesBefore = whenItStarts.copy(value = "10", updatedAt = 10)
        val changedPayload = CloudListsPayload(newItemDefaults = listOf(tenMinutesBefore))

        assertTrue("\"newItemDefaults\"" in payloadJson.encodeToString(changedPayload))
        assertFalse(changedPayload.hasSameEntriesAs(CloudListsPayload(newItemDefaults = listOf(whenItStarts))))
    }
}
