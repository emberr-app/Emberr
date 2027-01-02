// Moves the running desktop app between the data on this device and the account's data.
package com.emberr.presentation.desktop.dataside

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.emberr.core.desktop.dataside.DesktopDataSession
import com.emberr.core.desktop.dataside.DesktopDeviceServices
import com.emberr.core.desktop.dataside.resultWithin
import com.emberr.di.desktopModule
import com.emberr.di.sharedModule
import com.emberr.domain.dataside.DataSide
import com.emberr.domain.dataside.DataSideSwitcher
import com.emberr.domain.dataside.otherSide
import com.emberr.domain.util.system.StartupLog
import com.emberr.domain.util.system.isDebugBuild
import com.emberr.domain.util.system.showNativeToast
import com.emberr.presentation.markdownfile.page.OpenTextFiles
import com.emberr.presentation.shared.StickyNoteWindowBus
import com.emberr.presentation.shared.editor.ActiveEditorRegistry
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.koin.core.context.startKoin
import org.koin.core.context.stopKoin
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds
import kotlin.time.TimeSource

private val LONGEST_WAIT_FOR_SIGN_IN_CHECK = 10.seconds
private val LONGEST_WAIT_FOR_SAVING = 15.seconds
private val LONGEST_WAIT_FOR_CLOSING_SCREENS = 5.seconds
private val LONGEST_WAIT_FOR_STOPPING_BACKGROUND_WORK = 15.seconds
private val LONGEST_WAIT_FOR_STARTED_WORK = 20.seconds
private val LONGEST_WAIT_FOR_CLOSING_DATABASES = 10.seconds
private val LONGEST_WAIT_FOR_OPENING_DATABASE = 30.seconds
private val LONGEST_WAIT_FOR_AI_CLEANUP = 10.seconds

private const val ACCOUNT_DATA_NOT_OPENED = "The account's data could not be opened."

/** What the windows show: the open data, the same data while it is saved for a move, or a loading screen. */
enum class DataSideStage { OPEN, SAVING, LOADING }

/** Opens one side at the start and moves between the sides; restartApp is the way out when a side can't be closed. */
class DesktopDataSideSwitcher(
    private val deviceServices: DesktopDeviceServices,
    private val openTextFiles: OpenTextFiles,
    private val applicationScope: CoroutineScope,
    private val appDataFolderStartsEmpty: Boolean,
    private val restartApp: () -> Unit
) : DataSideSwitcher {

    private val openScreenCount = MutableStateFlow(0)

    var stage by mutableStateOf(DataSideStage.OPEN)
        private set

    private var openedSession by mutableStateOf<DesktopDataSession?>(null)

    val session: DesktopDataSession get() = checkNotNull(openedSession) { "openAtStart has to run first." }

    override val openSide: DataSide get() = session.storage.side

    /** Opens the side that was open last; has to run once before anything else uses this class. */
    fun openAtStart() {
        openedSession = openFirstSession()
    }

    /** Saves everything and opens the other side, unless a move is already running. */
    override fun requestSwitchToOtherSide() {
        if (stage != DataSideStage.OPEN) return
        stage = DataSideStage.SAVING
        // Moves in the app's own scope, because the screen that asked closes on the way.
        applicationScope.launch { switchTo(openSide.otherSide) }
    }

    /** Counts a window's content that shows the open side. */
    fun screenOpened() = openScreenCount.update { count -> count + 1 }

    /** Counts that content as gone. */
    fun screenClosed() = openScreenCount.update { count -> count - 1 }

    /** Runs the whole move; before the loading screen it can still be called off, after that a failure restarts the app. */
    private suspend fun switchTo(targetSide: DataSide) {
        val startedAt = TimeSource.Monotonic.markNow()
        val reasonToStay = reasonSwitchIsNotAllowed(targetSide)
        if (reasonToStay != null) {
            stayOnOpenSide(reasonToStay)
            return
        }
        if (!isEverythingSaved()) {
            stayOnOpenSide("Something could not be saved, so nothing was switched.")
            return
        }

        stage = DataSideStage.LOADING
        if (!closeOpenSide()) {
            restartApp()
            return
        }

        forgetLeftoversOfClosedSide()
        val nextSession = openSideAfterSwitch(targetSide)
        if (nextSession == null) {
            restartApp()
            return
        }
        openedSession = nextSession
        stage = DataSideStage.OPEN
        logDebug("Moved to ${openSide.savedName} in ${startedAt.elapsedNow().inWholeMilliseconds} ms")
    }

    /** Returns what forbids the move right now, or null. */
    private fun reasonSwitchIsNotAllowed(targetSide: DataSide): String? {
        if (targetSide == DataSide.CLOUD_ACCOUNT && !session.isSignedInToCloud) {
            return "Sign in to Emberr Cloud first."
        }
        if (session.isDoingLongWork) {
            return "Wait until the import, export or recording is done."
        }
        return null
    }

    /** Calls the move off and says why. */
    private fun stayOnOpenSide(reason: String) {
        stage = DataSideStage.OPEN
        showNativeToast(reason, staysLonger = true)
    }

    /** Saves all open work and says whether all of it was stored in time. */
    private suspend fun isEverythingSaved(): Boolean {
        val isSaved = resultWithin(LONGEST_WAIT_FOR_SAVING, Dispatchers.Main) {
            val areNotesSaved = ActiveEditorRegistry.saveAllUnsavedWork()
            val areTextFilesSaved = openTextFiles.saveAll()
            areNotesSaved && areTextFilesSaved
        }
        return isSaved == true
    }

    /** Removes the screens, stops all work and closes the databases; false when a step fails or takes too long. */
    private suspend fun closeOpenSide(): Boolean {
        val closingSession = session
        StickyNoteWindowBus.openNoteIds.clear()

        val areScreensClosed = finishesInTime("Closing the screens", LONGEST_WAIT_FOR_CLOSING_SCREENS) {
            openScreenCount.first { count -> count == 0 }
        }
        if (!areScreensClosed) return false

        val isBackgroundWorkStopped = finishesInTime("Stopping the background work", LONGEST_WAIT_FOR_STOPPING_BACKGROUND_WORK) {
            closingSession.backgroundWork.stopForGood()
        }
        if (!isBackgroundWorkStopped) return false

        val isStartedWorkFinished = finishesInTime("Finishing started work", LONGEST_WAIT_FOR_STARTED_WORK) {
            closingSession.finishStartedWork()
        }
        if (!isStartedWorkFinished) return false

        return finishesInTime("Closing the databases", LONGEST_WAIT_FOR_CLOSING_DATABASES) {
            closingSession.closeDatabases()
        }
    }

    /** Runs one step of closing and says whether it finished without an error before the limit. */
    private suspend fun finishesInTime(stepName: String, limit: Duration, step: suspend () -> Unit): Boolean {
        val startedAt = TimeSource.Monotonic.markNow()
        val isFinished = resultWithin(limit, Dispatchers.IO) { step() } != null
        logDebug("$stepName took ${startedAt.elapsedNow().inWholeMilliseconds} ms, finished: $isFinished")
        return isFinished
    }

    /** Opens the side and remembers it, or goes back to this device when the account's data can't be opened; null when nothing opens. */
    private suspend fun openSideAfterSwitch(targetSide: DataSide): DesktopDataSession? {
        stopKoin()
        var nextSession = sessionOrNull(targetSide)
        if (nextSession == null && targetSide == DataSide.CLOUD_ACCOUNT) {
            nextSession = sessionOrNull(DataSide.ON_THIS_DEVICE)
            showNativeToast(ACCOUNT_DATA_NOT_OPENED, staysLonger = true)
        }
        if (nextSession == null) return null

        deviceServices.savedSide = nextSession.storage.side
        cleanAiDataInTime(nextSession)
        return nextSession
    }

    /** Starts this side and opens its database, or leaves nothing running and returns null when that fails. */
    private suspend fun sessionOrNull(side: DataSide): DesktopDataSession? {
        try {
            val startedSession = startSession(side, isFirstSession = false)
            if (canOpenDatabase(startedSession)) return startedSession
        } catch (cause: CancellationException) {
            throw cause
        } catch (cause: Exception) {
            cause.printStackTrace()
        }
        stopKoin()
        return null
    }

    /** Opens the saved side at the start of the app; the data on this device opens without any check. */
    private fun openFirstSession(): DesktopDataSession {
        if (deviceServices.savedSide == DataSide.CLOUD_ACCOUNT) {
            val accountSession = openAccountAtStart()
            if (accountSession != null) return accountSession
        }
        val localSession = startSession(DataSide.ON_THIS_DEVICE, isFirstSession = true)
        runBlocking { cleanAiDataInTime(localSession) }
        return localSession
    }

    /** Opens the account's data at the start, or returns null when nobody is signed in or the data can't be opened. */
    private fun openAccountAtStart(): DesktopDataSession? = runBlocking {
        val isSignedIn = resultWithin(LONGEST_WAIT_FOR_SIGN_IN_CHECK, Dispatchers.IO) { deviceServices.isSignedInToCloud() }
        if (isSignedIn == false) {
            deviceServices.savedSide = DataSide.ON_THIS_DEVICE
            return@runBlocking null
        }
        if (isSignedIn == null) {
            showNativeToast(ACCOUNT_DATA_NOT_OPENED, staysLonger = true)
            return@runBlocking null
        }

        val accountSession = startSession(DataSide.CLOUD_ACCOUNT, isFirstSession = true)
        if (!canOpenDatabase(accountSession)) {
            stopKoin()
            showNativeToast(ACCOUNT_DATA_NOT_OPENED, staysLonger = true)
            return@runBlocking null
        }
        cleanAiDataInTime(accountSession)
        accountSession
    }

    /** Starts Koin with the classes of this side. */
    private fun startSession(side: DataSide, isFirstSession: Boolean): DesktopDataSession {
        val sideStorage = deviceServices.storageOf(side)
        val koin = startKoin { modules(sharedModule(), desktopModule(sideStorage, deviceServices, this@DesktopDataSideSwitcher)) }.koin
        return DesktopDataSession(
            storage = sideStorage,
            koin = koin,
            deviceServices = deviceServices,
            appDataFolderStartsEmpty = isFirstSession && appDataFolderStartsEmpty
        )
    }

    /** Whether the database of this side opens in time. */
    private suspend fun canOpenDatabase(session: DesktopDataSession): Boolean =
        resultWithin(LONGEST_WAIT_FOR_OPENING_DATABASE, Dispatchers.IO) { session.openDatabase() } != null

    /** Deletes AI data that had to wait for this side to open; a cleanup that fails stays due. */
    private suspend fun cleanAiDataInTime(session: DesktopDataSession) {
        resultWithin(LONGEST_WAIT_FOR_AI_CLEANUP, Dispatchers.IO) { session.cleanAiDataWhenDue() }
    }

    /** Writes a line without any note content into the start log of debug builds. */
    private fun logDebug(message: String) {
        if (isDebugBuild) StartupLog.step("Data side: $message")
    }
}
