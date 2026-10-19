package com.programmesport.experience.engines

import com.programmesport.Block
import com.programmesport.DoseReference
import com.programmesport.Load
import com.programmesport.LoadKind
import com.programmesport.Plan
import com.programmesport.PrescriptionAdjustment
import com.programmesport.Step
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Contrat candidat des moteurs SPORT (ENGINES-FOR-EXPERIENCE-2027) : trois décisions SYNTHÉTIQUES (aucune
 * donnée personnelle) que l'Experience doit savoir dire, et ce que le moteur actuel permet déjà de remplir.
 */
class DecisionExplainerTest {
    private val zone = ZoneId.of("Europe/Paris")
    private val names = mapOf("bench" to "développé couché", "back_squat" to "squat arrière", "pullup" to "traction", "pushup" to "pompe")
    private fun name(id: String) = names[id] ?: id
    private fun fixture(n: String) = SessionDecision.parse(requireNotNull(javaClass.getResourceAsStream("/engines/$n.json")).readBytes().toString(Charsets.UTF_8))

    @Test fun aNormalProgressionSaysTheDoseWhatChangedWhyAndWhatToNoteAfter() {
        val d = fixture("progression")
        val s = DecisionExplainer.of(d, ::name, zone, currentDigest = "journal-2026-10-11-a")
        val bench = s.lines.single { it.stepId == "s1" }
        assertEquals("4 × 8 à 62,5 kg · 2 à 3 en réserve", bench.doseFr)
        assertEquals("+2,5 kg depuis le 4 octobre.", bench.changeFr)
        assertEquals("Progression prévue : la référence a été réussie.", bench.whyFr)
        assertEquals("D'après 3 séries notées.", bench.evidenceFr)
        assertEquals(listOf("Arrêter s'il reste moins de 1 répétition en réserve.", "Arrêter si une douleur apparaît."), bench.stopFr)
        assertEquals("Comme la référence depuis le 7 octobre.", s.lines.single { it.stepId == "s2" }.changeFr)
        // Première fois : pas de référence inventée.
        s.lines.single { it.stepId == "s3" }.let { assertEquals("Première fois : pas de référence.", it.changeFr); assertEquals("3 × 5 au poids du corps · 2 à 3 en réserve", it.doseFr) }
        assertEquals(listOf("Développé couché : accumulation, semaine 2 sur 4.",
            "Squat arrière : accumulation, semaine 2 sur 4, stagne depuis le 20 septembre (3 séances)."), s.progressionFr)
        assertEquals("Confiance élevée.", s.confidenceFr)
        assertEquals("S'il reste moins de 1 répétition en réserve (développé couché) : la charge baissera.", s.wouldChangeFr.first())
        assertEquals(listOf("Les répétitions en réserve à chaque série (développé couché) — nécessaire pour la suite.", "Une douleur éventuelle, et où."), s.afterSessionFr)
        assertNull(s.staleFr); assertTrue(s.unknownFr.isEmpty())
        // Des données plus récentes que la décision : l'écran le dit.
        assertEquals("Décidée avant vos dernières données : elle sera recalculée.", DecisionExplainer.of(d, ::name, zone, "journal-2026-10-12").staleFr)
        // Le contrat fait l'aller-retour JSON sans perte.
        assertEquals(d, SessionDecision.parse(SessionDecision.write(d)))
    }

    @Test fun aReturnAfterAGapAndAPainProtectionAreSaidWithoutInventingAnything() {
        val r = DecisionExplainer.of(fixture("return-after-gap"), ::name, zone)
        assertEquals("Reprise après 18 jours sans cet exercice : étape 2 sur 3, 80 % de la dose d'avant.", r.lines.single().whyFr)
        assertEquals("8 → 6 répétitions, 4 → 3 séries depuis le 23 septembre.", r.lines.single().changeFr)
        assertEquals("Confiance moyenne : limitée par une interruption récente.", r.confidenceFr)
        val p = DecisionExplainer.of(fixture("pain-protection"), ::name, zone)
        assertEquals("Remplace « développé couché ».", p.lines.first().whyFr)
        assertEquals("D'après 1 douleur déclarée.", p.lines.first().evidenceFr)
        // Le moteur n'a pas dit pourquoi pour le squat, ni sur quelles données : dit tel quel, jamais deviné.
        // L'acteur est le Coach (CV-COMMUN-3) ; le moteur et sa version vont au diagnostic.
        assertEquals("Raison non fournie par le Coach.", p.lines[1].whyFr)
        assertEquals(listOf("Le Coach ne dit pas sur quelles données il a décidé.", "1 exercice sans raison fournie."), p.unknownFr)
        assertTrue(p.headlineFr, p.headlineFr.startsWith("Séance décidée par le Coach le "))
        val all = listOf(p.headlineFr, p.confidenceFr) + p.lines.flatMap { listOf(it.whyFr, it.changeFr) } + p.unknownFr + p.progressionFr + p.wouldChangeFr
        assertTrue(all.toString(), all.none { "moteur" in it.lowercase() })
        assertNotNull(p.diagnosticFr)
        assertTrue(p.confidenceFr.startsWith("Confiance faible : limitée par une douleur déclarée"))
    }

    @Test fun theCurrentEngineAlreadyFillsPartOfTheContractAndTheRestStaysUnknown() {
        val baseline = DoseReference(4, 8, load = Load(LoadKind.BAR_TOTAL, 60.0, "bar20", 20.0), rest = 150)
        val plan = Plan("upper-a", "Haut du corps", "strength", listOf(
            Step("s1", "bench", Block.MAIN, 3, 8, load = Load(LoadKind.BAR_TOTAL, 60.0, "bar20", 20.0), rest = 150,
                instruction = "Démonstration", purpose = "Démonstration", adjustment = PrescriptionAdjustment("return", "Reprise · étape 2/3, cible 80 %…", listOf("a0"), baseline, "a0", 2, 18, 80)),
            Step("s2", "back_squat", Block.MAIN, 3, 6, load = Load(LoadKind.BAR_TOTAL, 80.0, "bar20", 20.0), rest = 180,
                instruction = "Démonstration", purpose = "Démonstration")))
        val d = LegacyDecisions.of(plan, decidedAt = 1_791_700_000_000L)
        assertEquals(DecisionCause.RETURN_AFTER_GAP, d.doses[0].cause)
        assertEquals(80, d.doses[0].percent); assertEquals(2, d.doses[0].step); assertEquals(18, d.doses[0].gapDays)
        assertEquals(listOf(EvidenceRef(EvidenceKind.UNSPECIFIED, "a0")), d.doses[0].evidence)
        // Une étape sans ajustement : le moteur actuel ne dit pas pourquoi.
        assertEquals(DecisionCause.UNKNOWN, d.doses[1].cause)
        val s = DecisionExplainer.of(d, ::name, zone)
        assertEquals("Reprise après 18 jours sans cet exercice : étape 2 sur 3, 80 % de la dose d'avant.", s.lines[0].whyFr)
        assertEquals("D'après 1 fait du journal.", s.lines[0].evidenceFr)
        assertEquals("Confiance non fournie par le Coach.", s.confidenceFr)
        assertTrue(s.afterSessionFr.isEmpty())
        // L'aperçu de séance dit chaque dose ajustée dans les mots de l'Experience ; sans date connue, aucune n'est inventée.
        val preview = com.programmesport.experience.training.PlanPreviews.of(plan, emptyMap(), zone)
        val back = preview.blocks.flatMap { it.steps }.single { it.id == "s1" }
        assertEquals("Reprise après 18 jours sans cet exercice : étape 2 sur 3, 80 % de la dose d'avant.", back.whyFr)
        assertEquals("4 → 3 séries par rapport à la dernière référence.", back.changeFr)
        assertEquals("Reprise · étape 2/3, cible 80 %…", back.adjustmentFr)
        // Une étape sans ajustement ne dit rien (pas « raison non fournie » sur chaque exercice).
        preview.blocks.flatMap { it.steps }.single { it.id == "s2" }.let { assertNull(it.whyFr); assertNull(it.changeFr) }
        // Avec la date de la référence (fournie par l'hôte depuis le journal) : dite.
        val dated = com.programmesport.experience.training.PlanPreviews.of(plan, emptyMap(), zone) { if (it == "a0") 1_790_150_400_000L else null }
        assertEquals("4 → 3 séries depuis le 23 septembre.", dated.blocks.flatMap { it.steps }.single { it.id == "s1" }.changeFr)
    }
}
