package com.programmesport.experience.training

import com.programmesport.Block
import com.programmesport.Input
import com.programmesport.Load
import com.programmesport.LoadKind
import com.programmesport.Plan
import com.programmesport.Session
import com.programmesport.SessionReducer
import com.programmesport.SetResult
import com.programmesport.Settings
import com.programmesport.Stage
import com.programmesport.Step
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * CV-TESTS-3 : le bilan d'une prise de repères dit, d'après le vrai verrou du test (`BenchmarkPlanning.reference` et
 * `WorkReference.issues`, moteur réel), si le repère ouvre le test de tractions et jusqu'à quand — ou pourquoi il ne
 * l'ouvre pas. Données synthétiques : la séance a la forme de `FirstAssessment.build` (Work), jouée sans le moteur Work.
 */
class MarkerLineTest {
    private val pack = TrainingDemo.pack
    private val zone = TrainingDemo.zone
    private val start = java.time.LocalDateTime.of(2026, 10, 8, 18, 0).atZone(zone).toInstant().toEpochMilli() // jeudi 8 octobre 2026, 18:00 à Paris
    private val minute = 60_000L
    private val day = 86_400_000L

    private val main = Step("first-markers-pullup-pullup", "pullup", Block.MAIN, 2, reps = 2, rest = 120, load = Load(LoadKind.BODYWEIGHT),
        rir = 3, instruction = "Traction.", purpose = "Première prise de repères sous-maximale.")
    private val plan = Plan("first-markers-pullup", "Tractions · première prise de repères", "strength", listOf(
        Step("first-markers-pullup-walk", "walk", Block.WARMUP, 1, seconds = 180, rest = 0, instruction = "Marcher.", purpose = "Échauffement."),
        main,
        Step("first-markers-pullup-breathe", "breathing", Block.COOLDOWN, 1, seconds = 120, rest = 0, instruction = "Respirer.", purpose = "Calme."),
    ))

    private fun set(n: Int, rest: Int? = 100, technique: Boolean? = true, rir: Int? = 3, reps: Int? = 2, context: String = "normal") =
        SetResult("r$n", main.id, "pullup", Block.MAIN, n, start + (5 + 3 * n) * minute, Load(LoadKind.BODYWEIGHT), reps = reps, rir = rir,
            realRest = rest, techniqueOk = technique, context = context)

    private fun session(sets: List<SetResult>, id: String = "s1", p: Plan = plan) = Session(id, p, start, null, Stage.COMPLETE, actual = sets,
        done = setOf(main.id), finished = start + 20 * minute)

    private fun input(s: Session) = Input(listOf(SessionReducer.activity(s, zone.id)), emptyList(), emptyList(),
        pack.equipment.map { it.copy(confirmed = true) }, Settings())

    private fun line(s: Session, now: Long = s.finished!!) = MarkerVerdicts.of(pack, input(s), s)?.let { MarkerVerdicts.line(it, now, zone) }

    @Test fun aRetainedMarkerOpensThePullupTestUntilADateWithoutAnyIdentifier() {
        val s = session(listOf(set(1), set(2)))
        val l = line(s)!!
        assertTrue(l.retained)
        assertEquals("Repère retenu : vous pouvez préparer le test de tractions jusqu'au 15 octobre.", l.textFr)
        assertEquals("Préparer le test de tractions", l.actionFr)
        assertEquals("pullup_max", l.protocolId)
        assertFalse(l.textFr.contains("pullup"))
        // Dans le bilan, la ligne vient avec la séance ; une autre séance n'en a pas.
        val report = TrainingReports.of(s, TrainingDemo.exercises, DurationView.Elapsed(20 * minute), zone,
            MarkerVerdicts.of(pack, input(s), s), now = s.finished!!)
        assertEquals(l, report.marker)
        assertNull(MarkerVerdicts.of(pack, input(s), s.copy(plan = s.plan.copy(id = "demo-upper"))))
        assertNull(TrainingReports.of(s, TrainingDemo.exercises, DurationView.Elapsed(20 * minute), zone).marker)
        // Séance encore ouverte : pas de verdict.
        assertNull(MarkerVerdicts.of(pack, input(s), s.copy(finished = null)))
    }

    @Test fun aLongerRestIsTheReasonGivenAndTheMarkerIsToBeRedone() {
        val l = line(session(listOf(set(1), set(2, rest = 180))))!!
        assertFalse(l.retained)
        assertEquals("Repère non retenu : repos plus long que prévu. Refaites la prise de repères pour préparer le test.", l.textFr)
        assertEquals("Refaire la prise de repères", l.actionFr)
    }

    @Test fun twoReasonsAtMostInTheEngineOrder() {
        val l = line(session(listOf(set(1, technique = null), set(2, rest = 180, rir = 1))))!!
        assertEquals("Repère non retenu : technique non confirmée sur chaque série et repos plus long que prévu. " +
            "Refaites la prise de repères pour préparer le test.", l.textFr)
    }

    @Test fun aRetainedMarkerReadLaterSaysItHasExpired() {
        val s = session(listOf(set(1), set(2)))
        val l = line(s, now = start + 8 * day)!!
        assertFalse(l.retained)
        assertEquals("Repère retenu le 8 octobre, valable 7 jours : refaites une prise de repères pour préparer le test.", l.textFr)
    }

    @Test fun noSetAndALightContextAreSaidInWords() {
        val none = line(session(emptyList()).copy(done = emptySet(), stage = Stage.ABORTED))!!
        assertEquals("Repère non retenu : aucune série au poids du corps notée. Refaites la prise de repères pour préparer le test.", none.textFr)
        val light = line(session(listOf(set(1, context = "light"), set(2, context = "light"))))!!
        assertTrue(light.textFr, light.textFr.startsWith("Repère non retenu : séance notée allégée, avec douleur ou maladie"))
    }

    @Test fun everyWorkReferenceReasonHasShortWordsAndAnUnknownOneKeepsTheEngineWords() {
        // Les phrases exactes de `WorkReference.issues` (engine-core/…/WorkReference.kt).
        listOf(
            "Contexte allégé, douleur ou maladie : résultat conservé sans valider ce repère.",
            "Matériel, charge ou prescription différents de la cible comparée.",
            "Toutes les séries de travail prévues ne sont pas renseignées.",
            "Technique maîtrisée à confirmer sur chaque série.",
            "Repos réel supérieur au repos prescrit : conditions différentes.",
            "Dose de travail incomplète par rapport à la cible.",
            "RIR réel manquant sur au moins une série.",
            "Marge insuffisante : au moins 3 répétitions en réserve attendues.",
            "Effort réel inconnu ou supérieur à celui de la référence.",
            "Prescription de référence absente ou ambiguë.",
            "Prescription de référence absente.",
        ).forEach { assertNotNull(it, MarkerVerdicts.issueFr(it)) }
        assertEquals("moins de 3 répétitions gardées en réserve", MarkerVerdicts.issueFr("Marge insuffisante : au moins 3 répétitions en réserve attendues."))
        val unknown = MarkerVerdicts.line(MarkerVerdict2027("pullup_max", null, listOf("Nouvelle règle du moteur.")), start, zone)
        assertEquals("Repère non retenu. Le moteur indique : « Nouvelle règle du moteur ». Refaites la prise de repères pour préparer le test.", unknown.textFr)
        assertEquals("1er novembre", MarkerVerdicts.dayFr(java.time.LocalDate.of(2026, 11, 1)))
    }
}
