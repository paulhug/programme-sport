package com.programmesport

import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset
import org.junit.Assert.*
import org.junit.Test

class PainFollowupTest {
    private val now = 100000L
    private val pack = ContentPack.load()
    private val pain =
        Pain(
            "p",
            "genou",
            "gauche",
            4,
            1000,
            "effort",
            setOf("zone"),
            bodyView = "front",
            perceivedKind = "unknown",
            reviewAt = 2000,
        )
    private val engine = Engine(pack, Clock.fixed(Instant.ofEpochMilli(now), ZoneOffset.UTC))

    private fun input(p: Pain) =
        Input(emptyList(), emptyList(), listOf(p), pack.equipment, Settings())

    @Test
    fun reviewDateAndPerceivedKindNeverLiftRestrictionsOrChangeTheirMeaning() {
        val step =
            pack.templates
                .flatMap { it.steps }
                .first { it.exercise == "squat" && it.block == Block.MAIN }
        val errors = engine.stepSafetyErrors(step, input(pain), true)
        assertTrue(
            errors.toString(),
            errors.any {
                it.contains("Douleur") ||
                    it.contains("douleur") ||
                    it.contains("Restriction") ||
                    it.contains("restriction")
            },
        )
        assertEquals(
            errors,
            engine.stepSafetyErrors(
                step,
                input(pain.copy(reviewAt = now + 900000, perceivedKind = "muscle")),
                true,
            ),
        )
        assertEquals(errors, engine.stepSafetyErrors(step, input(pain.copy(reviewAt = null)), true))
        assertEquals(
            listOf("Effort interrompu : signal d’alerte actif."),
            engine.stepSafetyErrors(step, input(pain.copy(redFlag = true)), true),
        )
    }

    @Test
    fun legacyFieldsRemainUnknownAndNewOptionalFieldsAreBounded() {
        val legacy =
            Codec.json.decodeFromString<Pain>(
                """{"id":"old","zone":"ancienne-zone","side":"côté-libre","intensity":2,"at":1,"context":"test","rules":["zone"],"until":60000}"""
            )
        assertNull(legacy.bodyView)
        assertNull(legacy.reviewAt)
        assertEquals(60000L, legacy.until)
        assertTrue(BodyLocation.valid(legacy))
        assertFalse(BodyLocation.valid(pain.copy(bodyView = "invalid")))
        assertFalse(BodyLocation.valid(pain.copy(perceivedKind = "diagnosed")))
        assertFalse(BodyLocation.valid(pain.copy(trigger = "x".repeat(501))))
        assertFalse(BodyLocation.valid(pain.copy(medicalAdvice = "x".repeat(2001))))
    }
}
