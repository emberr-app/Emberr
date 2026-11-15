package com.emberr.domain.location

import com.emberr.domain.model.PlaceCoordinates
import kotlin.test.Test
import kotlin.test.assertEquals

class MapAddressesTest {

    @Test
    fun buildsAMapsAppLinkOnAndroidAndAnOpenStreetMapLinkEverywhere() {
        val cafe = PlaceCoordinates(51.5155, -0.1419)

        assertEquals(
            listOf(
                "geo:51.5155,-0.1419?q=51.5155,-0.1419(Caf%C3%A9%20Nero%2C%20High%20St)",
                "https://www.openstreetmap.org/?mlat=51.5155&mlon=-0.1419#map=17/51.5155/-0.1419"
            ),
            MapAddresses.addressesToTry("Café Nero, High St", cafe, isDesktop = false)
        )
        assertEquals(
            listOf("https://www.openstreetmap.org/search?query=Office%20%26%20Lab"),
            MapAddresses.addressesToTry("Office & Lab", coordinates = null, isDesktop = true)
        )
        assertEquals(
            listOf("https://maps.app.goo.gl/AbC123xyz"),
            MapAddresses.addressesToTry("https://maps.app.goo.gl/AbC123xyz", coordinates = null, isDesktop = false)
        )
    }

    @Test
    fun writesCoordinatesNearZeroAsPlainDecimals() {
        val greenwich = PlaceCoordinates(51.4779, -0.0005)

        assertEquals(
            "https://www.openstreetmap.org/?mlat=51.4779&mlon=-0.0005#map=17/51.4779/-0.0005",
            MapAddresses.addressesToTry("Greenwich", greenwich, isDesktop = true).single()
        )
    }
}
