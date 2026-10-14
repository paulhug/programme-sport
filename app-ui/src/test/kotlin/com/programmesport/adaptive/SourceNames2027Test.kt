package com.programmesport.adaptive

import org.junit.Assert.assertEquals
import org.junit.Test

/** Bêta 0.46 (photo Progrès › Corps) : identifiants de paquets Android affichés comme sources. */
class SourceNames2027Test {
    @Test fun knownPackagesShowTheirAppNameUnknownOnesStayAsTheyAre() {
        assertEquals("Health Connect · Samsung Health", sourceAppFr("Health Connect · com.sec.android.app.shealth"))
        assertEquals("Health Connect · Withings", sourceAppFr("Health Connect · com.withings.wiscale2"))
        assertEquals("Health Connect · com.example.unknown", sourceAppFr("Health Connect · com.example.unknown"))
        assertEquals("Saisie manuelle", sourceAppFr("Saisie manuelle"))
    }
}
