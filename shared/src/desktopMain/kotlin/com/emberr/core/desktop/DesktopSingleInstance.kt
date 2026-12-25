// Keeps a single copy of the app running and passes later starts on to it.
package com.emberr.core.desktop

import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.receiveAsFlow
import java.io.File
import java.io.RandomAccessFile
import java.net.StandardProtocolFamily
import java.net.UnixDomainSocketAddress
import java.nio.ByteBuffer
import java.nio.channels.Channels
import java.nio.channels.FileLock
import java.nio.channels.ServerSocketChannel
import java.nio.channels.SocketChannel
import java.nio.file.Path

/** Decides which process is the running app and carries messages to it. */
object DesktopSingleInstance {

    private const val LOCK_FILE_NAME = "instance.lock"
    private const val HANDOFF_SOCKET_FILE_NAME = "instance.socket"
    private const val PATH_SEPARATOR = "\u0000"
    private const val LONGEST_MESSAGE_BYTES = 1024 * 1024
    private const val MOST_HANDOFF_ATTEMPTS = 20
    private const val MILLIS_BETWEEN_HANDOFF_ATTEMPTS = 100L

    private val showWindowRequestFlow = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
    val showWindowRequests: SharedFlow<Unit> = showWindowRequestFlow.asSharedFlow()

    private val fileOpenRequestChannel = Channel<List<Path>>(Channel.UNLIMITED)
    val fileOpenRequests: Flow<List<Path>> = fileOpenRequestChannel.receiveAsFlow()

    private var ownershipLock: FileLock? = null
    private var handoffListener: ServerSocketChannel? = null

    private val instanceFolder: File by lazy {
        val runtimeFolderPath = System.getenv("XDG_RUNTIME_DIR")
        val folder = if (!runtimeFolderPath.isNullOrBlank() && File(runtimeFolderPath).isDirectory) {
            File(runtimeFolderPath, if (DesktopAppStorage.isDebugBuild) "emberr_debug" else "emberr")
        } else {
            DesktopAppStorage.emberrDirectory
        }
        folder.mkdirs()
        folder
    }

    private val handoffSocketFile: File
        get() = File(instanceFolder, HANDOFF_SOCKET_FILE_NAME)

    /** Returns true when this process should run the app, or false after passing the files on to the one that runs. */
    fun claimOwnershipOrWakeRunningApp(filesToOpen: List<Path>): Boolean {
        val lockAttempt = tryLockInstanceFile()
        if (lockAttempt.isFailure) return true

        val claimedLock = lockAttempt.getOrNull()
        if (claimedLock == null) {
            wakeRunningApp(filesToOpen)
            StartupNotificationCompleter.markLaunchAsFinished()
            return false
        }

        ownershipLock = claimedLock
        startListeningForWakeRequests()
        return true
    }

    /** Locks the file only one process can hold; the result holds null when another one has it. */
    private fun tryLockInstanceFile(): Result<FileLock?> = runCatching {
        val lockFileChannel = RandomAccessFile(File(instanceFolder, LOCK_FILE_NAME), "rw").channel
        val lock = lockFileChannel.tryLock()
        if (lock == null) lockFileChannel.close()
        lock
    }

    /** Tells the running app what to do; with files it tries for a moment, because that app may still be starting. */
    private fun wakeRunningApp(filesToOpen: List<Path>) {
        val attempts = if (filesToOpen.isEmpty()) 1 else MOST_HANDOFF_ATTEMPTS
        repeat(attempts) { attempt ->
            if (attempt > 0) Thread.sleep(MILLIS_BETWEEN_HANDOFF_ATTEMPTS)
            if (sendToRunningApp(filesToOpen)) return
        }
    }

    /** Sends the paths of the files, or nothing to only show the window, and returns whether the app was reached. */
    private fun sendToRunningApp(filesToOpen: List<Path>): Boolean = runCatching {
        SocketChannel.open(StandardProtocolFamily.UNIX).use { channel ->
            channel.connect(UnixDomainSocketAddress.of(handoffSocketFile.toPath()))
            val message = ByteBuffer.wrap(filesToOpen.joinToString(PATH_SEPARATOR).toByteArray())
            while (message.hasRemaining()) channel.write(message)
        }
    }.isSuccess

    /** Opens the socket that later starts of the app connect to. */
    private fun startListeningForWakeRequests() {
        runCatching {
            handoffSocketFile.delete()
            val listener = ServerSocketChannel.open(StandardProtocolFamily.UNIX)
            listener.bind(UnixDomainSocketAddress.of(handoffSocketFile.toPath()))
            handoffListener = listener

            Thread({ acceptWakeRequestsUntilClosed(listener) }, "emberr-single-instance").apply {
                isDaemon = true
                start()
            }

            Runtime.getRuntime().addShutdownHook(Thread { releaseOwnership() })
        }
    }

    /** Handles one request after another from copies of the app that were started later. */
    private fun acceptWakeRequestsUntilClosed(listener: ServerSocketChannel) {
        while (listener.isOpen) {
            val incomingRequest = runCatching { listener.accept() }.getOrNull() ?: break
            val filesToOpen = runCatching { incomingRequest.use { channel -> readFiles(channel) } }.getOrDefault(emptyList())
            if (filesToOpen.isEmpty()) {
                showWindowRequestFlow.tryEmit(Unit)
            } else {
                fileOpenRequestChannel.trySend(filesToOpen)
            }
        }
    }

    /** Reads the paths sent by a copy of the app that was started later. */
    private fun readFiles(channel: SocketChannel): List<Path> {
        val message = Channels.newInputStream(channel).readNBytes(LONGEST_MESSAGE_BYTES).decodeToString()
        return message.split(PATH_SEPARATOR).filter { path -> path.isNotEmpty() }.map { path -> Path.of(path) }
    }

    /** Lets the next start of the app become the running one. */
    fun releaseOwnership() {
        runCatching { handoffListener?.close() }
        runCatching { handoffSocketFile.delete() }
        runCatching { ownershipLock?.release() }
        runCatching { ownershipLock?.channel()?.close() }
        handoffListener = null
        ownershipLock = null
    }
}
