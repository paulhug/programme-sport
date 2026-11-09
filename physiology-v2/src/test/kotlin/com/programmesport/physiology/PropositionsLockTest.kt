package com.programmesport.physiology

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Verrou de PROPOSITIONS.md : les dix propositions types, mot pour mot, avec
 * l'option exacte et les phrases maîtresses.
 */
class PropositionsLockTest {
    private val demo = PropositionsDemo

    private fun evaluate(morning: PropositionsDemo.Morning = PropositionsDemo.Morning(), climbWeeks: Int = 0) =
        PhysiologyTwin.evaluate(demo.history(morning, climbWeeks), PhysiologyMoment(demo.day))

    @Test
    fun freshMorningKeepsTheSession() {
        val p = SessionProposition.propose(evaluate(), demo.planned(), demo.week(), null)
        assertEquals(PropositionOption.KEEP, p.option)
        assertEquals("Garde ta séance telle quelle : tes signaux du matin sont dans ta zone habituelle.", p.reasons.single())
        assertNull(p.careNotice)
    }

    @Test
    fun shortNightAndHighPulseShortenByAThird() {
        val p = SessionProposition.propose(evaluate(PropositionsDemo.Morning(nightSeconds = 5L * 3600 + 10 * 60, rhr = 60.0)), demo.planned(), demo.week(), null)
        assertEquals(PropositionOption.SHORTEN, p.option)
        assertEquals("Garde ta séance, mais raccourcis-la d'un tiers.", p.reasons.first())
        assertTrue(p.reasons.any { it == "Ta nuit : 5 h 10, sous ta zone habituelle (7 h 15 à 7 h 45)." })
        assertTrue(p.reasons.any { it.startsWith("Ton cœur au repos : 60 bpm, au-dessus de ta zone habituelle") })
    }

    @Test
    fun threeUnusualDaysPostponeWithCareNotice() {
        val p = SessionProposition.propose(evaluate(PropositionsDemo.Morning(nightSeconds = 5L * 3600 + 40 * 60, rhr = 60.0, streakNights = 3)), demo.planned(), demo.week(), null)
        assertEquals(PropositionOption.POSTPONE, p.option)
        assertEquals("Décale ta séance d'un jour, le temps que ça retombe.", p.reasons.first())
        assertEquals("Tes mesures sont inhabituelles depuis trois jours. Si tu ne te sens pas bien, parles-en à un professionnel de santé.", p.careNotice)
    }

    @Test
    fun steepLoadSoftens() {
        val p = SessionProposition.propose(evaluate(climbWeeks = 1), demo.planned(), demo.week(), null)
        assertEquals(PropositionOption.SOFTEN, p.option)
        assertTrue(p.reasons.single().startsWith("Baisse un peu l'intensité de ta séance : ta charge récente est nettement au-dessus"))
    }

    @Test
    fun pulledDownMorningWithAGentleSessionSwaps() {
        val p = SessionProposition.propose(evaluate(PropositionsDemo.Morning(nightSeconds = 6L * 3600 + 30 * 60)), demo.planned(), demo.week(gentleDay = demo.day.plusDays(4)), null)
        assertEquals(PropositionOption.SWAP, p.option)
        assertEquals("Échange ta séance d'aujourd'hui avec la séance plus douce de mercredi.", p.reasons.first())
        assertTrue(p.reasons.any { it.startsWith("Ta nuit : 6 h 30, sous ta zone habituelle") })
    }

    @Test
    fun emptyJournalSaysItDoesNotKnow() {
        val p = SessionProposition.propose(PhysiologyTwin.evaluate(PhysiologyInputs(), PhysiologyMoment(demo.day)), demo.planned(), listOf(demo.planned()), null)
        assertEquals(PropositionOption.NONE, p.option)
        assertEquals("Je ne sais pas assez aujourd'hui pour te proposer quoi que ce soit (aucune séance réalisée dans le journal ; pas de fréquence au repos ce matin).", p.reasons.single())
    }

    @Test
    fun weekKeyForbidsPostponingAndSaysIt() {
        val p = SessionProposition.propose(evaluate(PropositionsDemo.Morning(nightSeconds = 5L * 3600 + 40 * 60, rhr = 60.0, streakNights = 3)), demo.planned(), demo.week(), demo.goal)
        assertEquals(PropositionOption.SHORTEN, p.option)
        assertEquals("Garde ta séance, mais raccourcis-la d'un tiers.", p.reasons.first())
        assertEquals("Semaine clé avant « semi de printemps » le mardi 17 novembre : je ne propose ni d'échanger ni de décaler.", p.reasons[3])
        assertEquals("Tes mesures sont inhabituelles depuis trois jours. Si tu ne te sens pas bien, parles-en à un professionnel de santé.", p.careNotice)
    }

    @Test
    fun freshMorningInWeekKeyKeepsAndSaysIt() {
        val p = SessionProposition.propose(evaluate(), demo.planned(), demo.week(), demo.goal)
        assertEquals(PropositionOption.KEEP, p.option)
        assertEquals("Semaine clé avant « semi de printemps » le mardi 17 novembre : je ne propose ni d'échanger ni de décaler.", p.reasons.last())
    }

    @Test
    fun netOverloadWithCalmMorningSoftens() {
        val p = SessionProposition.propose(evaluate(climbWeeks = 2), demo.planned(), demo.week(), null)
        assertEquals(PropositionOption.SOFTEN, p.option)
    }

    @Test
    fun careNoticeAloneDoesNotChangeAKeep() {
        val p = SessionProposition.propose(evaluate(PropositionsDemo.Morning(nightSeconds = 8L * 3600, rhr = 60.0, streakNights = 3)), demo.planned(), demo.week(), null)
        assertEquals(PropositionOption.KEEP, p.option)
        // Revue Claude : on ne dit pas « dans ta zone habituelle » quand trois jours sont hors zone.
        assertEquals("Garde ta séance telle quelle : dans l'ensemble, tes signaux du matin ne demandent pas de la changer.", p.reasons.single())
        assertEquals("Tes mesures sont inhabituelles depuis trois jours. Si tu ne te sens pas bien, parles-en à un professionnel de santé.", p.careNotice)
    }

    @Test
    fun noForbiddenWordsAnywhere() {
        val forbidden = listOf("tu dois", "risque", "blessure", "surentraînement", "diagnostic", "meilleur choix")
        val mornings = listOf(
            PropositionsDemo.Morning(),
            PropositionsDemo.Morning(nightSeconds = 5L * 3600 + 10 * 60, rhr = 60.0),
            PropositionsDemo.Morning(nightSeconds = 5L * 3600 + 40 * 60, rhr = 60.0, streakNights = 3),
        )
        for (m in mornings) {
            for (climb in listOf(0, 1, 2)) {
                val p = SessionProposition.propose(evaluate(m, climb), demo.planned(), demo.week(), demo.goal)
                val everything = p.reasons + listOfNotNull(p.careNotice)
                for (text in everything) {
                    for (word in forbidden) {
                        assertTrue("« $word » interdit dans : $text", !text.lowercase().contains(word))
                    }
                }
            }
        }
    }
}
