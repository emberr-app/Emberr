// Keeps the keys of outside AI services in the password store on desktop.
package com.emberr.domain.ai.external

import com.emberr.core.security.secrets.DesktopSecretStore
import com.emberr.core.security.secrets.SecretNamespace
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json

/** Stores the key and settings of each AI service; the prefix keeps the keys of the two sets of data apart. */
actual class SecureAiKeyStorage(
    private val secretStore: DesktopSecretStore,
    private val secretNamePrefix: String
) {

    private val json = Json { ignoreUnknownKeys = true }

    /** Reads a service's key and settings, or null when there are none. */
    actual fun getConfig(provider: ExternalAiProvider): ExternalAiProviderConfig? {
        val raw = secretStore.readSecret(SecretNamespace.AiProviders, aiKeySecretName(secretNamePrefix, provider)) ?: return null
        return try {
            json.decodeFromString(ExternalAiProviderConfig.serializer(), raw)
        } catch (cause: SerializationException) {
            null
        }
    }

    /** Saves a service's key and settings. */
    actual fun saveConfig(provider: ExternalAiProvider, config: ExternalAiProviderConfig) {
        secretStore.writeSecret(
            SecretNamespace.AiProviders,
            aiKeySecretName(secretNamePrefix, provider),
            json.encodeToString(ExternalAiProviderConfig.serializer(), config)
        )
    }

    /** Removes a service's key and settings. */
    actual fun clearConfig(provider: ExternalAiProvider) {
        secretStore.removeSecret(SecretNamespace.AiProviders, aiKeySecretName(secretNamePrefix, provider))
    }

    /** Removes the key of every service. */
    actual fun clearAll() {
        ExternalAiProvider.entries.forEach { provider -> clearConfig(provider) }
    }
}

/** The name a service's key has in the password store. */
internal fun aiKeySecretName(secretNamePrefix: String, provider: ExternalAiProvider): String = secretNamePrefix + provider.name
