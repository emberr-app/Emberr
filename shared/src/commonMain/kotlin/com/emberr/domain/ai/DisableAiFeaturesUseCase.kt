// Turns the AI features off and deletes everything they saved.
package com.emberr.domain.ai

import com.emberr.data.local.prefs.SettingsManager
import com.emberr.data.local.prefs.SyncConstants
import com.emberr.domain.ai.external.AiSettingsRepository
import com.emberr.domain.ai.external.ExternalAiProvider
import com.emberr.domain.ai.external.SecureAiKeyStorage
import com.emberr.domain.ai.models.ModelDownloadScheduler
import com.emberr.domain.ai.models.ModelFileNames
import com.emberr.domain.ai.models.cleanupPendingModelDeletions
import com.emberr.domain.ai.models.clearCachedExpectedModelSize
import com.emberr.domain.ai.models.purgeModelFileCompletely
import com.emberr.database.EmberrDatabase
import com.emberr.domain.dataside.OtherSideAiCleanup
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** What was deleted when AI was turned off, and what could not be. */
data class AiPurgeReport(
    val bytesFreed: Long,
    val undeletablePaths: List<String>,
    val survivingPaths: List<String>
) {
    val isFullySuccessful: Boolean get() = undeletablePaths.isEmpty() && survivingPaths.isEmpty()
}

/** Deletes models, keys and the AI index; otherSideAiCleanup is null where there is only one set of data. */
class DisableAiFeaturesUseCase(
    lazyDatabase: Lazy<EmberrDatabase>,
    private val settingsManager: SettingsManager,
    private val aiSettingsRepository: AiSettingsRepository,
    private val secureAiKeyStorage: SecureAiKeyStorage,
    private val localAiEngine: LocalAiEngine,
    private val modelDownloadScheduler: ModelDownloadScheduler,
    private val otherSideAiCleanup: OtherSideAiCleanup?
) {

    private val database by lazyDatabase

    /** Turns AI off, cleans the open data right away and has the closed data cleaned when it opens. */
    suspend fun execute(): AiPurgeReport {
        settingsManager.saveAiFeaturesDisabled(true)
        otherSideAiCleanup?.rememberAiWasTurnedOff()

        runCatching { modelDownloadScheduler.cancelEmbeddingModelDownload() }
        runCatching { modelDownloadScheduler.cancelGeneratorModelDownload() }

        runCatching { localAiEngine.shutdown() }

        ExternalAiProvider.entries.forEach { provider ->
            runCatching { aiSettingsRepository.deleteProviderConfig(provider) }
        }
        runCatching { secureAiKeyStorage.clearAll() }

        return withContext(Dispatchers.IO) {
            val installedFileNames = runCatching { aiSettingsRepository.getInstalledLocalModels().map { it.fileName } }
                .getOrDefault(emptyList())

            var bytesFreed = 0L
            val undeletablePaths = mutableListOf<String>()
            val survivingPaths = mutableListOf<String>()

            (installedFileNames + ModelFileNames.GENERATOR + ModelFileNames.EMBEDDER)
                .distinct()
                .forEach { fileName ->
                    val outcome = runCatching { purgeModelFileCompletely(fileName) }.getOrNull()
                    if (outcome != null) {
                        bytesFreed += outcome.bytesFreed
                        undeletablePaths += outcome.undeletablePaths
                        survivingPaths += outcome.survivingPaths
                    } else {
                        undeletablePaths += fileName
                    }
                    runCatching { clearCachedExpectedModelSize(fileName) }
                }

            runCatching { cleanupPendingModelDeletions() }

            settingsManager.saveInstalledLocalModelsJson(SyncConstants.DEFAULT_INSTALLED_LOCAL_MODELS_JSON)
            settingsManager.saveSelectedLocalModelFileName("")
            settingsManager.saveAiGenerationMode(SyncConstants.DEFAULT_AI_GENERATION_MODE)

            database.vectorStoreQueries.deleteAllBlocks()

            AiPurgeReport(bytesFreed, undeletablePaths, survivingPaths)
        }
    }

    /** Deletes the keys, provider settings and AI index of data that was closed when AI was turned off. */
    suspend fun cleanDataOfOpenedSide(turnedOffAtMillis: Long) {
        ExternalAiProvider.entries
            .filter { provider -> aiSettingsRepository.getProviderConfig(provider) != null }
            .forEach { provider -> aiSettingsRepository.applyRemoteProviderConfigDeletion(provider, turnedOffAtMillis) }
        withContext(Dispatchers.IO) {
            secureAiKeyStorage.clearAll()
            settingsManager.saveAiGenerationMode(SyncConstants.DEFAULT_AI_GENERATION_MODE)
            database.vectorStoreQueries.deleteAllBlocks()
        }
    }

    /** Turns AI on again; data that was still waiting to be cleaned stays. */
    fun enableAiFeatures() {
        settingsManager.saveAiFeaturesDisabled(false)
        otherSideAiCleanup?.forget()
    }
}
