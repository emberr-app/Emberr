// Where one set of data keeps its files on desktop, and how its secrets are named.
package com.emberr.core.desktop.dataside

import com.emberr.domain.dataside.DataSide
import java.io.File

private const val CLOUD_ACCOUNT_FOLDER_NAME = "cloud"
private const val CLOUD_ACCOUNT_SECRET_PREFIX = "cloud_"

/** The folders, files and secret names of one side; the side on this device keeps them right in the Emberr folder. */
class DesktopSideStorage(val side: DataSide, emberrDirectory: File) {

    val directory: File = when (side) {
        DataSide.ON_THIS_DEVICE -> emberrDirectory
        DataSide.CLOUD_ACCOUNT -> File(emberrDirectory, CLOUD_ACCOUNT_FOLDER_NAME)
    }

    val databaseFile = File(directory, "emberr_database.db")

    val aiIndexFile = File(directory, "emberr_ai_index.db")

    val mediaDirectory = File(directory, "media")

    val databaseBackupsDirectory = File(directory, "database-backups")

    val secretNamePrefix: String = when (side) {
        DataSide.ON_THIS_DEVICE -> ""
        DataSide.CLOUD_ACCOUNT -> CLOUD_ACCOUNT_SECRET_PREFIX
    }
}
