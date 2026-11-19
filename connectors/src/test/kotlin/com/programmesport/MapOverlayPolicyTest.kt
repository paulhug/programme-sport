package com.programmesport

import java.net.URI
import org.junit.Test
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue

class MapOverlayPolicyTest {
    @Test fun acceptsOverlayTiles() {
        assertTrue(MapNetworkPolicy.overlayTile(URI("https://a.tile-cyclosm.openstreetmap.fr/cyclosm-lite/12/2100/1480.png")))
        assertTrue(MapNetworkPolicy.overlayTile(URI("https://tile.waymarkedtrails.org/hiking/12/2100/1480.png")))
        assertTrue(MapNetworkPolicy.overlayTile(URI("https://tile.waymarkedtrails.org/mtb/12/2100/1480.png")))
        assertTrue(MapNetworkPolicy.overlayTile(URI("https://tile.waymarkedtrails.org/slopes/12/2100/1480.png")))
        assertTrue(MapNetworkPolicy.overlayTile(URI("https://tile.waymarkedtrails.org/cycling/12/2100/1480.png")))
    }
    @Test fun refusesWrongHostQueryOrRange() {
        assertFalse(MapNetworkPolicy.overlayTile(URI("https://evil.example/hiking/12/2100/1480.png")))
        assertFalse(MapNetworkPolicy.overlayTile(URI("https://tile.waymarkedtrails.org/cyclosm-lite/12/2100/1480.png")))
        assertFalse(MapNetworkPolicy.overlayTile(URI("https://tile.waymarkedtrails.org/hiking/12/2100/1480.png?u=1")))
        assertFalse(MapNetworkPolicy.overlayTile(URI("https://tile.waymarkedtrails.org/hiking/2/9/1.png")))
        assertFalse(MapNetworkPolicy.overlayTile(URI("https://tile.waymarkedtrails.org/hiking/19/1/1.png")))
    }
}
