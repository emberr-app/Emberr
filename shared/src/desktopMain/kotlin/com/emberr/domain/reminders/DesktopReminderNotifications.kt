// Shows reminder notifications on Linux, macOS and Windows, and handles clicks on the Linux ones.
package com.emberr.domain.reminders

import com.emberr.core.coroutines.stopAndWait
import com.emberr.core.desktop.DesktopAppStorage
import emberr.shared.generated.resources.Res
import emberr.shared.generated.resources.notifications_done
import emberr.shared.generated.resources.notifications_open
import emberr.shared.generated.resources.notifications_snooze
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.job
import kotlinx.coroutines.joinAll
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.getString
import java.io.File
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.util.Base64
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

private const val HELP_PROBE_TIMEOUT_SECONDS = 2L
private const val NOTIFICATION_ICON_RESOURCE = "app_icon.png"
private const val OPEN_ACTION = "open"
private const val DONE_ACTION = "done"
private const val SNOOZE_ACTION = "snooze"
private const val WINDOWS_TITLE_VARIABLE = "EMBERR_NOTIFICATION_TITLE"
private const val WINDOWS_MESSAGE_VARIABLE = "EMBERR_NOTIFICATION_MESSAGE"
private const val WINDOWS_ICON_VARIABLE = "EMBERR_NOTIFICATION_ICON"

private val windowsNotificationScript = """
    [Windows.UI.Notifications.ToastNotificationManager, Windows.UI.Notifications, ContentType = WindowsRuntime] | Out-Null
    [Windows.UI.Notifications.ToastNotification, Windows.UI.Notifications, ContentType = WindowsRuntime] | Out-Null

    ${'$'}template = [Windows.UI.Notifications.ToastNotificationManager]::GetTemplateContent([Windows.UI.Notifications.ToastTemplateType]::ToastImageAndText02)
    ${'$'}imageNodes = ${'$'}template.GetElementsByTagName('image')
    ${'$'}imageNodes.Item(0).Attributes.GetNamedItem('src').NodeValue = [string]${'$'}env:$WINDOWS_ICON_VARIABLE
    ${'$'}textNodes = ${'$'}template.GetElementsByTagName('text')
    ${'$'}textNodes.Item(0).AppendChild(${'$'}template.CreateTextNode([string]${'$'}env:$WINDOWS_TITLE_VARIABLE)) | Out-Null
    ${'$'}textNodes.Item(1).AppendChild(${'$'}template.CreateTextNode([string]${'$'}env:$WINDOWS_MESSAGE_VARIABLE)) | Out-Null

    ${'$'}notifier = [Windows.UI.Notifications.ToastNotificationManager]::CreateToastNotifier('Emberr')
    ${'$'}notifier.Show([Windows.UI.Notifications.ToastNotification]::new(${'$'}template))
""".trimIndent()

/** The macOS command that shows a notification, with the words passed as arguments so they never run as script. */
internal fun macNotificationCommand(title: String, message: String): List<String> = listOf(
    "osascript",
    "-e", "on run argv",
    "-e", "display notification (item 2 of argv) with title (item 1 of argv)",
    "-e", "end run",
    "--",
    title,
    message
)

/** The PowerShell process that shows a Windows notification, with the words passed as environment variables. */
internal fun windowsNotificationProcess(title: String, message: String, iconUri: String): ProcessBuilder =
    ProcessBuilder("powershell", "-NoProfile", "-EncodedCommand", powerShellEncodedCommand(windowsNotificationScript)).apply {
        environment()[WINDOWS_TITLE_VARIABLE] = title
        environment()[WINDOWS_MESSAGE_VARIABLE] = message
        environment()[WINDOWS_ICON_VARIABLE] = iconUri
    }

/** The script in the encoding PowerShell expects for -EncodedCommand. */
internal fun powerShellEncodedCommand(script: String): String =
    Base64.getEncoder().encodeToString(script.toByteArray(Charsets.UTF_16LE))

/** Shows reminders through the system's own notifications; the button actions are lazy because they need the scheduler that uses this class. */
class DesktopReminderNotifications(
    lazyReminderButtonActions: Lazy<ReminderButtonActions>
) {

    private val reminderButtonActions by lazyReminderButtonActions
    private val buttonScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    @Volatile
    private var isStoppedForGood = false

    private val operatingSystemName = System.getProperty("os.name").lowercase()

    private val clickWatchers = Executors.newCachedThreadPool { runnable ->
        Thread(runnable, "emberr-reminder-click").apply { isDaemon = true }
    }

    private val linuxNotificationsSupportActions: Boolean by lazy {
        runCatching {
            val helpProcess = ProcessBuilder("notify-send", "--help").redirectErrorStream(true).start()
            val helpText = helpProcess.inputStream.bufferedReader().use { it.readText() }
            helpProcess.waitFor(HELP_PROBE_TIMEOUT_SECONDS, TimeUnit.SECONDS)
            helpText.contains("--action")
        }.getOrDefault(false)
    }

    private val notificationIconFile: File? by lazy {
        runCatching {
            val iconFile = File(DesktopAppStorage.emberrDirectory, "notification_icon.png")
            iconFile.parentFile.mkdirs()
            val iconStream = DesktopReminderNotifications::class.java.classLoader
                .getResourceAsStream(NOTIFICATION_ICON_RESOURCE) ?: return@runCatching null
            iconStream.use { Files.copy(it, iconFile.toPath(), StandardCopyOption.REPLACE_EXISTING) }
            iconFile
        }.getOrNull()
    }

    /** Shows the notification the way this operating system does it; only Linux ones have buttons. */
    suspend fun show(notification: ReminderNotification) {
        try {
            when {
                operatingSystemName.contains("win") -> {
                    val iconUri = notificationIconFile?.toPath()?.toUri()?.toString().orEmpty()
                    windowsNotificationProcess(notification.title, notification.text, iconUri).start()
                }
                operatingSystemName.contains("mac") -> {
                    ProcessBuilder(macNotificationCommand(notification.title, notification.text)).start()
                }
                else -> showLinuxNotification(notification)
            }
        } catch (cause: Exception) {
            println("Notification failed: ${cause.message}")
        }
    }

    /** Shows a Linux notification and waits in the background for a click on it or its buttons. */
    private suspend fun showLinuxNotification(notification: ReminderNotification) {
        val baseCommand = listOf("notify-send", "-a", "Emberr", "-u", "normal")
        val iconOption = notificationIconFile?.let { listOf("-i", it.absolutePath) }.orEmpty()
        val words = listOf(notification.title, notification.text)

        if (!linuxNotificationsSupportActions) {
            ProcessBuilder(baseCommand + iconOption + words).start()
            return
        }

        val clickOptions = openOptions() + buttonOptions(notification.item)
        val notificationProcess = ProcessBuilder(baseCommand + clickOptions + iconOption + words).start()
        clickWatchers.submit { handleLinuxClick(notificationProcess, notification) }
    }

    /** Waits until the notification is clicked or closed, then does what was chosen. */
    private fun handleLinuxClick(notificationProcess: Process, notification: ReminderNotification) {
        val chosenAction = runCatching {
            notificationProcess.inputStream.bufferedReader().use { it.readLine() }
        }.getOrNull()
        if (chosenAction.isNullOrBlank() || isStoppedForGood) return

        when (chosenAction) {
            DONE_ACTION -> runButtonAction { markTaskDone(notification) }
            SNOOZE_ACTION -> runButtonAction { snooze(notification) }
            else -> ReminderClickBus.requestOpen(notification.reminderId)
        }
    }

    /** The notify-send options that open the item, from a click on the notification or its Open button. */
    private suspend fun openOptions(): List<String> {
        val openLabel = getString(Res.string.notifications_open)
        return listOf("-A", "default=$openLabel", "-A", "$OPEN_ACTION=$openLabel")
    }

    /** The notify-send options for Snooze, with Done in front of it for a to-do. */
    private suspend fun buttonOptions(item: RemindedItem?): List<String> {
        if (item == null) return emptyList()
        val snoozeOption = listOf("-A", "$SNOOZE_ACTION=${getString(Res.string.notifications_snooze)}")
        if (!item.isTask) return snoozeOption
        return listOf("-A", "$DONE_ACTION=${getString(Res.string.notifications_done)}") + snoozeOption
    }

    /** Ignores clicks from here on and waits for button work that is running, because its data is being closed. */
    suspend fun stopForGood() {
        isStoppedForGood = true
        clickWatchers.shutdown()
        buttonScope.coroutineContext.job.children.toList().joinAll()
        buttonScope.stopAndWait()
    }

    /** Runs a button's work in the background. */
    private fun runButtonAction(action: suspend ReminderButtonActions.() -> Unit) {
        // Ticks off or snoozes the item; a failure leaves it unfinished in the app.
        buttonScope.launch {
            try {
                reminderButtonActions.action()
            } catch (cause: Exception) {
                println("Reminder button failed: ${cause.message}")
            }
        }
    }
}
