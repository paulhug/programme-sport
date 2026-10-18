package com.programmesport.adaptive

import com.programmesport.*
import java.time.ZoneId
import org.junit.Assert.*
import org.junit.Test

class OutdoorPresentationTest {
    @Test fun measuredDistancesAndMissingValuesHaveHumanUnits() {
        assertEquals("distance inconnue",OutdoorPresentation.distance(null))
        assertEquals("840 m",OutdoorPresentation.distance(840.0))
        assertEquals("8,4 km",OutdoorPresentation.distance(8400.0))
    }
    @Test fun datesAndSourcesHideInternalIdentifiersWithoutInventingADevice() {
        assertFalse(OutdoorPresentation.date(1_800_000_000_000,ZoneId.of("Europe/Paris")).contains("T"))
        assertEquals("Samsung Santé via Health Connect",OutdoorPresentation.source(Source(Origin.MEASURED,"Samsung Health Connect","secret",0,SourceDataDomain.HEALTH)))
        assertEquals("Samsung Santé via Health Connect",OutdoorPresentation.source(Source(Origin.IMPORTED,"Health Connect · com.sec.android.app.shealth","legacy-health",0)))
        assertEquals("Samsung Santé",OutdoorPresentation.source(Source(Origin.MEASURED,"Samsung Health SDK","direct",0,SourceDataDomain.HEALTH)))
        assertEquals("Mesure enregistrée",OutdoorPresentation.source(Source(Origin.MEASURED,"unknown_internal_name","secret",0)))
        assertEquals("Saisie manuelle",OutdoorPresentation.source(Source(Origin.MANUAL,"Arbitrage utilisateur",at=0)))
    }
}
