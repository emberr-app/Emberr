// How a screen asks the app to open the other set of data.
package com.emberr.domain.dataside

/** Moves the running app between the data on this device and the account's data. */
interface DataSideSwitcher {

    /** The side the app shows. */
    val openSide: DataSide

    /** Asks for the other side; the app saves everything first and stays where it is when it can't. */
    fun requestSwitchToOtherSide()
}
