package com.programmesport.outing

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test

/** Garde-fou : le module de suivi ne redéclare pas un type du produit (OutdoorKind sérialisable d'engine-core). */
class SingleDeclarationTest {
    @Test fun outdoorKindIsTheSerializableProductType() {
        assertNotNull(OutdoorKind::class.java.getDeclaredField("Companion"))
        assertEquals(listOf("RUN", "WALK", "HIKE", "TRAIL", "BIKE", "MTB", "LONG_DISTANCE"), OutdoorKind.entries.map { it.name })
    }
}
