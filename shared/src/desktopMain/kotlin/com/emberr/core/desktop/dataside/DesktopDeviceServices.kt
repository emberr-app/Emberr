// The desktop parts that both sets of data share, created once for the whole run of the app.
package com.emberr.core.desktop.dataside

import com.emberr.core.security.secrets.DesktopSecretStore
import com.emberr.core.security.secrets.PlaintextSecretBackend
import com.emberr.core.security.secrets.SecretBackendProbe
import com.emberr.core.security.secrets.SecretBackendSelector
import com.emberr.data.local.prefs.DesktopPreferenceStore
import com.emberr.data.local.prefs.DesktopSettingsManager
import com.emberr.domain.cloud.account.DesktopCloudAccountStorage
import com.emberr.domain.dataside.DataSide
import com.emberr.domain.dataside.dataSideNamed
import com.emberr.domain.update.AppUpdateController
import com.emberr.domain.update.AppUpdateDownloader
import com.emberr.domain.update.detectUpdatableInstallation
import com.emberr.domain.util.system.appVersionName
import java.io.File

private const val OPEN_SIDE_KEY = "open_data_side"

/** Holds the settings files, the password store and the updater, because a second copy of them could overwrite the first. */
class DesktopDeviceServices(val emberrDirectory: File) {

    val sharedPreferences: DesktopPreferenceStore by lazy { DesktopPreferenceStore(emberrDirectory) }

    private val accountPreferences: DesktopPreferenceStore by lazy {
        DesktopPreferenceStore(storageOf(DataSide.CLOUD_ACCOUNT).directory)
    }

    val secretStore: DesktopSecretStore by lazy {
        val plaintextBackend = PlaintextSecretBackend(emberrDirectory)
        DesktopSecretStore(
            backendSelector = SecretBackendSelector(probe = SecretBackendProbe(), plaintextBackend = plaintextBackend),
            plaintextBackend = plaintextBackend
        )
    }

    val appUpdateController: AppUpdateController by lazy {
        AppUpdateController(
            settingsManager = DesktopSettingsManager(secretStore, sharedPreferences, sharedPreferences),
            updateDownloader = AppUpdateDownloader(),
            installation = detectUpdatableInstallation(),
            installedVersion = appVersionName
        )
    }

    /** The side the app opens when it starts. */
    var savedSide: DataSide
        get() = dataSideNamed(sharedPreferences.getOrNull(OPEN_SIDE_KEY))
        set(side) = sharedPreferences.put(OPEN_SIDE_KEY, side.savedName)

    /** Where this side keeps its files. */
    fun storageOf(side: DataSide): DesktopSideStorage = DesktopSideStorage(side, emberrDirectory)

    /** The settings that belong to one side; the side on this device keeps them in the shared file, where they always were. */
    fun preferencesOf(side: DataSide): DesktopPreferenceStore = when (side) {
        DataSide.ON_THIS_DEVICE -> sharedPreferences
        DataSide.CLOUD_ACCOUNT -> accountPreferences
    }

    /** Reads the password store to see whether someone is signed in to Emberr Cloud. */
    suspend fun isSignedInToCloud(): Boolean {
        val accountStorage = DesktopCloudAccountStorage(secretStore)
        return accountStorage.getSessionToken() != null && accountStorage.getEmail() != null
    }
}
