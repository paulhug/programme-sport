package com.programmesport.adaptive

import com.programmesport.AssistantContextSelection
import com.programmesport.AssistantHealthMetricContext
import com.programmesport.Codec
import kotlinx.serialization.encodeToString
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** Relais Work C01 : un état temporaire Assistant corrompu ou incompatible est abandonné, sans plantage. */
class AssistantContextRestoreTest {
    @Test fun aValidSavedContextIsRestoredExactly() {
        val selection = AssistantContextSelection("health_metric", healthMetric = AssistantHealthMetricContext("heart_rate",
            """["health_connect","synthetic.producer",null,null,null]""", "bpm", 0, 3_600_000))
        assertEquals(selection, decodeAssistantContext(Codec.json.encodeToString(selection)))
    }

    @Test fun corruptedOrIncompatibleSavedContextsAreDroppedInsteadOfCrashing() {
        assertNull(decodeAssistantContext(null))
        assertNull(decodeAssistantContext("{"))
        assertNull(decodeAssistantContext("""{"kind":"inconnu"}"""))
        // Une métrique que cette version ne connaît plus : la validation du modèle refuse, l'écran abandonne.
        assertNull(decodeAssistantContext("""{"kind":"health_metric","healthMetric":{"metric":"metrique_retiree","sourceKey":"[\"x\",null,null,null,null]","unit":"bpm","from":0,"until":1}}"""))
    }
}
