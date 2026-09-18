package com.programmesport

import org.junit.Assert.*
import org.junit.Test

class ContentEvidenceTest {
    @Test fun embeddedPackEvidenceMatchesTheBytesActuallyParsed() {
        val evidence=ContentPack.evidence()
        val pack=ContentPack.load()
        assertTrue(evidence.valid)
        assertEquals(evidence.expectedSha256,evidence.actualSha256)
        assertEquals(pack.id,evidence.id)
        assertEquals(pack.version,evidence.version)
    }
}
