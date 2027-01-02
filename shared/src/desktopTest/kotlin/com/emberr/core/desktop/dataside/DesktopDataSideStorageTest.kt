// Checks that the two sets of data stay apart on disk and that data saved by earlier versions is still found.
package com.emberr.core.desktop.dataside

import com.emberr.data.local.prefs.DesktopPreferenceStore
import com.emberr.data.local.prefs.SyncConstants
import com.emberr.data.local.prefs.DesktopSettingsManager
import com.emberr.domain.ai.external.ExternalAiProvider
import com.emberr.domain.ai.external.aiKeySecretName
import com.emberr.domain.credentials.credentialKeySecretName
import com.emberr.domain.dataside.DataSide
import java.io.File
import java.nio.file.Files
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals

/** Works in a folder of its own that stands in for the Emberr folder. */
class DesktopDataSideStorageTest {

    private val emberrDirectory: File = Files.createTempDirectory("emberr-data-side").toFile()
    private val deviceServices = DesktopDeviceServices(emberrDirectory)

    /** Removes the folder of the test. */
    @AfterTest
    fun deleteFolder() {
        emberrDirectory.deleteRecursively()
    }

    /** People who update keep their files where they are. */
    @Test
    fun theDataOnThisDeviceKeepsItsPaths() {
        val storage = deviceServices.storageOf(DataSide.ON_THIS_DEVICE)

        assertEquals(File(emberrDirectory, "emberr_database.db"), storage.databaseFile)
        assertEquals(File(emberrDirectory, "emberr_ai_index.db"), storage.aiIndexFile)
        assertEquals(File(emberrDirectory, "media"), storage.mediaDirectory)
        assertEquals(File(emberrDirectory, "database-backups"), storage.databaseBackupsDirectory)
    }

    /** Everything of the account lies in one folder. */
    @Test
    fun theAccountsDataLiesInItsOwnFolder() {
        val storage = deviceServices.storageOf(DataSide.CLOUD_ACCOUNT)
        val accountFolder = File(emberrDirectory, "cloud")

        assertEquals(File(accountFolder, "emberr_database.db"), storage.databaseFile)
        assertEquals(File(accountFolder, "emberr_ai_index.db"), storage.aiIndexFile)
        assertEquals(File(accountFolder, "media"), storage.mediaDirectory)
        assertEquals(File(accountFolder, "database-backups"), storage.databaseBackupsDirectory)
    }

    /** Keys saved by earlier versions are found under the same names, and the account's keys never replace them. */
    @Test
    fun savedKeysOfThisDeviceKeepTheirNames() {
        val localPrefix = deviceServices.storageOf(DataSide.ON_THIS_DEVICE).secretNamePrefix
        val accountPrefix = deviceServices.storageOf(DataSide.CLOUD_ACCOUNT).secretNamePrefix
        val provider = ExternalAiProvider.entries.first()

        assertEquals(provider.name, aiKeySecretName(localPrefix, provider))
        assertEquals("credential_key_abc", credentialKeySecretName(localPrefix, "abc"))
        assertEquals("cloud_${provider.name}", aiKeySecretName(accountPrefix, provider))
        assertEquals("cloud_credential_key_abc", credentialKeySecretName(accountPrefix, "abc"))
    }

    /** The open space belongs to one side, while the theme is the same on both. */
    @Test
    fun settingsGoToTheSideTheyBelongTo() {
        val localSettings = settingsOf(DataSide.ON_THIS_DEVICE)
        val accountSettings = settingsOf(DataSide.CLOUD_ACCOUNT)

        localSettings.saveActiveSpaceId("local-space")
        accountSettings.saveActiveSpaceId("account-space")
        accountSettings.saveThemePreference("DARK")

        val savedLocally = DesktopPreferenceStore(emberrDirectory)
        val savedForAccount = DesktopPreferenceStore(File(emberrDirectory, "cloud"))
        assertEquals("local-space", savedLocally.getOrNull(SyncConstants.KEY_ACTIVE_SPACE_ID))
        assertEquals("account-space", savedForAccount.getOrNull(SyncConstants.KEY_ACTIVE_SPACE_ID))
        assertEquals("DARK", savedLocally.getOrNull(SyncConstants.KEY_THEME_PREFERENCE))
    }

    /** Builds the settings the way the app does for this side. */
    private fun settingsOf(side: DataSide) =
        DesktopSettingsManager(deviceServices.secretStore, deviceServices.sharedPreferences, deviceServices.preferencesOf(side))
}
