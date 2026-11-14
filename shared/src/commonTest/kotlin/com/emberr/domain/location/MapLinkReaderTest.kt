package com.emberr.domain.location

import com.emberr.domain.model.PlaceCoordinates
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class MapLinkReaderTest {

    @Test
    fun readsPlaceNamesAndCoordinatesFromGoogleAppleOpenStreetMapAndGeoLinks() {
        assertEquals(
            MapLink.Place("Café Nero", PlaceCoordinates(51.5155, -0.1419)),
            MapLinkReader.read("https://www.google.com/maps/place/Caf%C3%A9+Nero/@51.5150,-0.1400,17z/data=!3m1!4b1!4m6!3m5!1s0x0:0x0!8m2!3d51.5155!4d-0.1419")
        )
        assertEquals(
            MapLink.Place("Cafe Nero", PlaceCoordinates(51.5155, -0.1419)),
            MapLinkReader.read("https://maps.apple.com/?q=Cafe+Nero&ll=51.5155,-0.1419")
        )
        assertEquals(
            MapLink.Place(null, PlaceCoordinates(52.517, 13.3889)),
            MapLinkReader.read("https://www.openstreetmap.org/?mlat=52.517&mlon=13.3889#map=17/52.51700/13.38890")
        )
        assertEquals(
            MapLink.Place("Office", PlaceCoordinates(48.8584, 2.2945)),
            MapLinkReader.read("geo:0,0?q=48.8584,2.2945(Office)")
        )
        assertEquals(
            MapLink.ShortLink("https://maps.app.goo.gl/AbC123xyz"),
            MapLinkReader.read("https://maps.app.goo.gl/AbC123xyz")
        )
    }

    @Test
    fun leavesPlainTextAndOtherLinksAlone() {
        assertNull(MapLinkReader.read("Cafe Nero, High Street"))
        assertNull(MapLinkReader.read("https://example.com/maps/place/Somewhere"))
        assertNull(MapLinkReader.read("https://www.openstreetmap.org/node/123"))
    }
}
