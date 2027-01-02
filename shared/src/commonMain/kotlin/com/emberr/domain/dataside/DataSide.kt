// The two separate sets of data: the one on this device and the one of the Emberr Cloud account.
package com.emberr.domain.dataside

/** A set of data with its own notes, media and settings; savedName is how the settings remember it. */
enum class DataSide(val savedName: String) {
    ON_THIS_DEVICE("on_this_device"),
    CLOUD_ACCOUNT("cloud_account")
}

/** The side with this saved name, or the one on this device when the name is missing or unknown. */
fun dataSideNamed(savedName: String?): DataSide =
    DataSide.entries.firstOrNull { side -> side.savedName == savedName } ?: DataSide.ON_THIS_DEVICE

/** The side that is not this one. */
val DataSide.otherSide: DataSide
    get() = when (this) {
        DataSide.ON_THIS_DEVICE -> DataSide.CLOUD_ACCOUNT
        DataSide.CLOUD_ACCOUNT -> DataSide.ON_THIS_DEVICE
    }
