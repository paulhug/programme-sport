package com.programmesport.adaptive

import org.junit.Assert.assertTrue
import org.junit.Test

class CloudStatusFrTest {
    @Test fun saturationAndOutagesAreSaidPlainlyAndKeepTheCostNotice() {
        for (code in listOf(429, 500, 503, 400, 418)) {
            val text = cloudStatusFr("Mistral", code)
            assertTrue(text, text.startsWith("Mistral"))
            assertTrue(text, text.contains("oût incertain"))
        }
        assertTrue(cloudStatusFr("Claude", 429).contains("saturé"))
        assertTrue(cloudStatusFr("Claude", 503).contains("panne"))
    }
}
