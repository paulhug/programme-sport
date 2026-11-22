package com.programmesport.adaptive

import com.programmesport.osmdata.OsmRegionCatalog
import com.programmesport.regional.DemModulePlan
import org.junit.Assert.*
import org.junit.Test

class DemModulesPlanTest {
    @Test fun everyCatalogRegionGetsAPlanWithinTheModuleLimits() {
        OsmRegionCatalog.ALL.forEach { region ->
            val plan = demPlanFor(region)
            assertNotNull("aucun plan de relief pour ${region.id}", plan)
            plan!!
            assertTrue("trop de tuiles pour ${region.id}", plan.tileCount <= DemModulePlan.MAX_TILES)
            assertTrue("trop volumineux pour ${region.id}", plan.estimatedBytes <= DemModulePlan.MAX_MODULE_BYTES)
            assertTrue("zoom ${plan.maxZoom} trop grossier pour ${region.id}", plan.maxZoom >= 8)
        }
    }

    @Test fun smallRegionsKeepZoomTwelveAndWideOnesFallBackToTheFinestFittingLevel() {
        // Valeurs vérifiées par un calcul slippy indépendant sur les boîtes de RegionBounds.
        assertEquals(12, demPlanFor(OsmRegionCatalog.byId("europe/france/corse")!!)!!.maxZoom)
        assertEquals(536, demPlanFor(OsmRegionCatalog.byId("europe/france/corse")!!)!!.tileCount)
        assertEquals(12, demPlanFor(OsmRegionCatalog.byId("europe/france/mayotte")!!)!!.maxZoom)
        assertEquals(11, demPlanFor(OsmRegionCatalog.byId("europe/germany")!!)!!.maxZoom)
        assertEquals(11, demPlanFor(OsmRegionCatalog.byId("europe/italy")!!)!!.maxZoom)
        assertEquals(10, demPlanFor(OsmRegionCatalog.byId("europe/norway")!!)!!.maxZoom)
        assertEquals(10, demPlanFor(OsmRegionCatalog.byId("europe/sweden")!!)!!.maxZoom)
    }
}
