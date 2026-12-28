// The versions of the LAN sync format this app sends and still accepts from other devices.
package com.emberr.domain.sync

const val LAN_SYNC_SCHEMA_VERSION = 7

const val OLDEST_SUPPORTED_LAN_SYNC_SCHEMA_VERSION = 7

/** Whether this app can sync with a device that uses the given format version. */
fun isSupportedLanSyncSchemaVersion(peerSchemaVersion: Int): Boolean =
    peerSchemaVersion in OLDEST_SUPPORTED_LAN_SYNC_SCHEMA_VERSION..LAN_SYNC_SCHEMA_VERSION

/** Stops a LAN sync because the two devices use formats that don't work together. */
class LanSyncSchemaMismatchException(message: String) : Exception(message)
