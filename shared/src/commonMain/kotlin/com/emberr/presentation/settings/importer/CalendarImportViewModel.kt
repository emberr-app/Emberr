package com.emberr.presentation.settings.importer

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.emberr.domain.importer.ics.CalendarDownloadFailedException
import com.emberr.domain.importer.ics.CalendarFileReader
import com.emberr.domain.importer.ics.CalendarFileTooLargeException
import com.emberr.domain.importer.ics.CalendarImportResult
import com.emberr.domain.importer.ics.CalendarLinkDownloader
import com.emberr.domain.importer.ics.CalendarLinkNotUsableException
import com.emberr.domain.importer.ics.IcsCalendarImporter
import com.emberr.domain.importer.ics.IcsEvent
import com.emberr.domain.importer.ics.IcsEventMapper
import com.emberr.domain.importer.ics.IcsReader
import com.emberr.domain.importer.ics.PickedCalendarFile
import com.emberr.domain.importer.ics.PickedCalendarFiles
import com.emberr.domain.importer.ics.calendarCategoryNameFor
import emberr.shared.generated.resources.Res
import emberr.shared.generated.resources.import_calendar_repeat_note
import io.ktor.client.plugins.HttpRequestTimeoutException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.io.IOException
import org.jetbrains.compose.resources.getString

private const val CALENDAR_FILE_START = "BEGIN:VCALENDAR"
private const val SMALLEST_FREE_BUSY_CALENDAR = 2

enum class CalendarReadProblem { NOT_A_CALENDAR, NO_EVENTS, TOO_LARGE, UNREADABLE, NOT_A_LINK, NO_CONNECTION, DOWNLOAD_FAILED }

sealed interface PickedCalendarState {
    data object NothingPicked : PickedCalendarState
    data object Reading : PickedCalendarState
    data class CouldNotRead(val problem: CalendarReadProblem) : PickedCalendarState
    data class Ready(val pickedName: String, val calendars: List<PreviewedCalendar>) : PickedCalendarState
}

data class PreviewedCalendar(val categoryName: String, val eventCount: Int, val titleOfEveryEvent: String?)

sealed interface CalendarImportProgress {
    data object NotStarted : CalendarImportProgress
    data object Importing : CalendarImportProgress
    data class Finished(val result: CalendarImportResult) : CalendarImportProgress
    data object Failed : CalendarImportProgress
}

class CalendarImportViewModel(
    private val calendarFileReader: CalendarFileReader,
    private val calendarLinkDownloader: CalendarLinkDownloader,
    private val calendarImporter: IcsCalendarImporter,
    private val appScope: CoroutineScope
) : ViewModel() {

    private val _pickedCalendarState = MutableStateFlow<PickedCalendarState>(PickedCalendarState.NothingPicked)
    val pickedCalendarState: StateFlow<PickedCalendarState> = _pickedCalendarState.asStateFlow()

    private val _importProgress = MutableStateFlow<CalendarImportProgress>(CalendarImportProgress.NotStarted)
    val importProgress: StateFlow<CalendarImportProgress> = _importProgress.asStateFlow()

    private var pickedCalendars: List<PickedCalendarFile> = emptyList()
    private var lastImportedCalendarFiles: List<PickedCalendarFile> = emptyList()
    private var readingJob: Job? = null

    fun readCalendarFile(location: String) {
        readCalendar(problemWhenUnreadable = CalendarReadProblem.UNREADABLE) { calendarFileReader.readCalendarFiles(location) }
    }

    fun readCalendarLink(link: String) {
        readCalendar(problemWhenUnreadable = CalendarReadProblem.DOWNLOAD_FAILED) {
            val downloadedCalendar = calendarLinkDownloader.download(link)
            PickedCalendarFiles(downloadedCalendar.name, listOf(downloadedCalendar))
        }
    }

    private fun readCalendar(problemWhenUnreadable: CalendarReadProblem, read: suspend () -> PickedCalendarFiles) {
        readingJob?.cancel()
        pickedCalendars = emptyList()
        _pickedCalendarState.value = PickedCalendarState.Reading
        readingJob = viewModelScope.launch {
            _pickedCalendarState.value = try {
                pickedStateOf(read())
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (_: CalendarFileTooLargeException) {
                PickedCalendarState.CouldNotRead(CalendarReadProblem.TOO_LARGE)
            } catch (_: CalendarLinkNotUsableException) {
                PickedCalendarState.CouldNotRead(CalendarReadProblem.NOT_A_LINK)
            } catch (_: CalendarDownloadFailedException) {
                PickedCalendarState.CouldNotRead(CalendarReadProblem.DOWNLOAD_FAILED)
            } catch (_: HttpRequestTimeoutException) {
                PickedCalendarState.CouldNotRead(CalendarReadProblem.NO_CONNECTION)
            } catch (_: IOException) {
                PickedCalendarState.CouldNotRead(
                    if (problemWhenUnreadable == CalendarReadProblem.DOWNLOAD_FAILED) CalendarReadProblem.NO_CONNECTION else problemWhenUnreadable
                )
            } catch (_: Exception) {
                PickedCalendarState.CouldNotRead(problemWhenUnreadable)
            }
        }
    }

    private suspend fun pickedStateOf(files: PickedCalendarFiles): PickedCalendarState {
        val calendarFiles = files.calendars.filter { file -> file.text.contains(CALENDAR_FILE_START, ignoreCase = true) }
        if (calendarFiles.isEmpty()) return PickedCalendarState.CouldNotRead(CalendarReadProblem.NOT_A_CALENDAR)

        val previews = withContext(Dispatchers.Default) {
            calendarFiles.map { file ->
                val calendar = IcsReader.read(file.text)
                val importableEvents = IcsEventMapper.importableEventsOf(calendar)
                file to PreviewedCalendar(
                    categoryName = calendarCategoryNameFor(calendar.name, file.name),
                    eventCount = importableEvents.size,
                    titleOfEveryEvent = titleShownForEveryEventIn(importableEvents)
                )
            }.filter { (_, preview) -> preview.eventCount > 0 }
        }
        if (previews.isEmpty()) return PickedCalendarState.CouldNotRead(CalendarReadProblem.NO_EVENTS)
        pickedCalendars = previews.map { (file, _) -> file }
        return PickedCalendarState.Ready(pickedName = files.pickedName, calendars = previews.map { (_, preview) -> preview })
    }

    private fun titleShownForEveryEventIn(events: List<IcsEvent>): String? {
        if (events.size < SMALLEST_FREE_BUSY_CALENDAR) return null
        if (events.any { event -> event.description != null || event.location != null }) return null
        return events.map { event -> event.summary.orEmpty().trim() }.distinct().singleOrNull()?.takeIf { it.isNotEmpty() }
    }

    fun startImport(checkedCalendarIndexes: Set<Int>) {
        importCalendars(pickedCalendars.filterIndexed { index, _ -> index in checkedCalendarIndexes }, bringsBackDeletedEvents = false)
    }

    fun bringBackDeletedEvents() {
        importCalendars(lastImportedCalendarFiles, bringsBackDeletedEvents = true)
    }

    private fun importCalendars(calendarFiles: List<PickedCalendarFile>, bringsBackDeletedEvents: Boolean) {
        if (calendarFiles.isEmpty()) return
        lastImportedCalendarFiles = calendarFiles
        _importProgress.value = CalendarImportProgress.Importing
        appScope.launch {
            _importProgress.value = try {
                val repeatNote = getString(Res.string.import_calendar_repeat_note)
                val results = calendarFiles.map { file ->
                    calendarImporter.importCalendar(file.text, file.name, repeatNote, bringsBackDeletedEvents)
                }
                CalendarImportProgress.Finished(
                    CalendarImportResult(
                        addedCount = results.sumOf { it.addedCount },
                        updatedCount = results.sumOf { it.updatedCount },
                        keptDeletedCount = results.sumOf { it.keptDeletedCount }
                    )
                )
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (error: Exception) {
                error.printStackTrace()
                CalendarImportProgress.Failed
            }
        }
    }

    fun closeCalendarImport() {
        readingJob?.cancel()
        pickedCalendars = emptyList()
        _pickedCalendarState.value = PickedCalendarState.NothingPicked
        if (_importProgress.value != CalendarImportProgress.Importing) {
            lastImportedCalendarFiles = emptyList()
            _importProgress.value = CalendarImportProgress.NotStarted
        }
    }
}
