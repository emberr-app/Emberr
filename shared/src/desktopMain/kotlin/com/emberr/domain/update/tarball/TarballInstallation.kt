// Updates the Linux install that came from the .tar.gz download.
package com.emberr.domain.update.tarball

import com.emberr.domain.update.AppUpdateDownload
import com.emberr.domain.update.AppUpdateException
import com.emberr.domain.update.AppUpdateManifest
import com.emberr.domain.update.StagedUpdateInstallation
import com.emberr.domain.update.requireMatchingSha256
import java.io.File
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import emberr.shared.generated.resources.Res
import emberr.shared.generated.resources.message_update_could_not_unpack
import emberr.shared.generated.resources.message_update_no_installer

/** Unpacks a downloaded update beside the app and runs its install script once the app has quit. */
class TarballInstallation(installDirectory: File) : StagedUpdateInstallation() {

    private val dataDirectory = installDirectory.absoluteFile.parentFile
    private val partialStagingDirectory = File(dataDirectory, "${installDirectory.name}-update.partial")
    override val stagingDirectory = File(dataDirectory, "${installDirectory.name}-update")
    override val installerLogFile = File(dataDirectory, "${installDirectory.name}-update.log")
    override val downloadFile = File(dataDirectory, "${installDirectory.name}-update.tar.gz")

    /** Picks the .tar.gz download of a release. */
    override fun downloadFor(release: AppUpdateManifest): AppUpdateDownload? = release.tarball

    /** Tells whether the folder that holds the app can be written to. */
    override fun canInstall(): Boolean = dataDirectory.canWrite()

    /** Checks the download and unpacks it, so it is ready for the next quit. */
    override fun install(release: AppUpdateManifest, download: AppUpdateDownload) {
        requireMatchingSha256(downloadFile, download.sha256)
        try {
            partialStagingDirectory.deleteRecursively()
            partialStagingDirectory.mkdirs()
            unpackTarball(downloadFile, partialStagingDirectory)

            if (!File(partialStagingDirectory, INSTALL_SCRIPT_NAME).isFile) {
                throw AppUpdateException(Res.string.message_update_no_installer)
            }
            writeStagedVersion(partialStagingDirectory, release.version)

            stagingDirectory.deleteRecursively()
            Files.move(partialStagingDirectory.toPath(), stagingDirectory.toPath(), StandardCopyOption.ATOMIC_MOVE)
        } finally {
            partialStagingDirectory.deleteRecursively()
        }
    }

    /** Builds the command that waits for the app to quit, installs the update and cleans up. */
    override fun installerCommand(appProcessId: Long, launchAfterInstall: Boolean): List<String> = listOf(
        "/bin/sh",
        "-c",
        INSTALL_THEN_CLEAN_UP_COMMAND,
        "emberr-update",
        File(stagingDirectory, INSTALL_SCRIPT_NAME).absolutePath,
        appProcessId.toString(),
        if (launchAfterInstall) "--launch-after" else "",
        stagingDirectory.absolutePath
    )

    /** Unpacks the download without its outer folder. */
    private fun unpackTarball(tarballFile: File, destinationDirectory: File) {
        val process = ProcessBuilder(
            "tar",
            "-xzf",
            tarballFile.absolutePath,
            "-C",
            destinationDirectory.absolutePath,
            "--strip-components=1"
        )
            .redirectErrorStream(true)
            .start()
        val tarOutput = process.inputStream.bufferedReader().readText()
        if (process.waitFor() != 0) {
            System.err.println(tarOutput)
            throw AppUpdateException(Res.string.message_update_could_not_unpack)
        }
    }

    /** Finds the install the app is running from. */
    companion object {
        private const val INSTALL_SCRIPT_NAME = "install.sh"
        private const val INSTALL_THEN_CLEAN_UP_COMMAND = "sh \"$1\" --wait-for-pid \"$2\" $3; rm -rf \"$4\""

        /** Returns null when the app was started some other way. */
        fun forRunningAppOrNull(): TarballInstallation? =
            tarballInstallDirectoryFor(javaHome = System.getProperty("java.home"), dataHome = linuxDataHome())
                ?.let(::TarballInstallation)
    }
}

/** Returns the install folder when the running Java is inside it. */
fun tarballInstallDirectoryFor(javaHome: String?, dataHome: File): File? {
    if (javaHome == null) return null
    val installDirectory = File(dataHome, TARBALL_INSTALL_FOLDER_NAME)
    val isRunningFromInstallDirectory = File(javaHome).canonicalPath
        .startsWith(installDirectory.canonicalPath + File.separator)
    return installDirectory.takeIf { isRunningFromInstallDirectory }
}

/** The folder where Linux apps keep the current user's data. */
internal fun linuxDataHome(): File =
    System.getenv("XDG_DATA_HOME")?.takeIf { it.isNotBlank() }?.let(::File)
        ?: File(System.getProperty("user.home"), ".local/share")

private const val TARBALL_INSTALL_FOLDER_NAME = "emberr"
