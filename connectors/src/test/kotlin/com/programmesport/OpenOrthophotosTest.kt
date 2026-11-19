package com.programmesport

import java.net.URI
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class OpenOrthophotosTest {
    @Test fun everySourceAcceptsOnlyItsOwnTiles() {
        for (o in OpenOrthophotos.ALL) {
            val url = o.template.replace("{z}", "15").replace("{x}", "16000").replace("{y}", "11000")
            assertTrue(url, OpenOrthophotos.tile(URI(url)))
            MapNetworkPolicy.url(url, MapChannel.TILE)
            assertFalse(OpenOrthophotos.tile(URI("$url?x=1")))
            assertFalse(OpenOrthophotos.tile(URI(url.replace(o.host, "evil.example"))))
        }
    }

    @Test fun rangesAndPathsAreBounded() {
        assertFalse(OpenOrthophotos.tile(URI("https://wmts.geo.admin.ch/1.0.0/ch.swisstopo.swissimage/default/current/3857/2/9/1.jpeg")))
        assertFalse(OpenOrthophotos.tile(URI("https://wmts.geo.admin.ch/1.0.0/autre/default/current/3857/15/1/1.jpeg")))
        assertFalse(OpenOrthophotos.tile(URI("http://service.pdok.nl/hwh/luchtfotorgb/wmts/v1_0/Actueel_orthoHR/EPSG:3857/15/1/1.jpeg")))
    }

    @Test fun creditsFollowThePosition() {
        assertEquals(listOf("swisstopo SWISSIMAGE"), OpenOrthophotos.creditsAround(46.95, 7.45))
        assertTrue(OpenOrthophotos.creditsAround(40.71, -74.0).contains("USGS National Map"))
        assertTrue(OpenOrthophotos.creditsAround(-33.87, 151.2).isEmpty())
    }
}
