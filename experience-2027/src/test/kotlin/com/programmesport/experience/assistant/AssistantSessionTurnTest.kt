package com.programmesport.experience.assistant

import com.programmesport.experience.training.CarriedLoad2027
import com.programmesport.experience.training.OnDemandAction2027
import com.programmesport.experience.training.OnDemandKind2027
import com.programmesport.experience.training.OnDemandPhrases
import com.programmesport.experience.training.OnDemandReport2027
import com.programmesport.experience.training.OnDemandRequest2027
import com.programmesport.experience.training.OnDemandRunKind2027
import com.programmesport.experience.training.RefusalContext2027
import com.programmesport.experience.training.VolumeBasis2027
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId

/**
 * CV-SEANCE-11 (convergence du 18 octobre 2026) : une séance demandée à l'Assistant. Une action par cas, le tutoiement
 * de bout en bout, aucun « moteur » hors de la citation d'ENGINES §2.5, et la séance vivante après « Commencer ».
 */
class AssistantSessionTurnTest {
    private val zone = ZoneId.of("Europe/Paris")
    private val now = LocalDate.of(2026, 10, 18).atTime(9, 0).atZone(zone).toInstant().toEpochMilli()
    private val oct12 = LocalDate.of(2026, 10, 12).atTime(18, 0).atZone(zone).toInstant().toEpochMilli()
    private val oct3 = LocalDate.of(2026, 10, 3).atTime(18, 0).atZone(zone).toInstant().toEpochMilli()
    private val vousWord = Regex("\\b([Vv]ous|[Vv]otre|[Vv]os)\\b")

    private fun scene(turn: AssistantSessionTurn2027, diagnostics: Boolean = false) = AssistantSessionTurns.scene(turn, zone, now, diagnostics)

    private fun assertTu(s: AssistantSessionScene2027) {
        (listOf(s.messageFr) + s.linesFr + s.actions.map { it.labelFr }).forEach { line ->
            assertFalse("tutoiement : $line", vousWord.containsMatchIn(line))
            assertFalse("pas de moteur : $line", "moteur" in line.lowercase())
        }
    }

    @Test fun aProposalSaysItsTitleItsDurationAndThatNothingIsSavedThenLeadsToTheSession() {
        val tempo = OnDemandReport2027(OnDemandRequest2027(OnDemandKind2027.RUN, 40, OnDemandRunKind2027.TEMPO), estimatedMinutes = 38,
            budgetMinutes = 40, paceTestAt = oct3, notices = listOf("Zones issues du test Luc Léger du 3 oct. : allures calculées."))
        val s = scene(AssistantSessionTurn2027.Offered(tempo))
        assertEquals("Je te propose « Course · tempo » : 38 min. Rien n'est enregistré tant que tu n'as pas touché « Commencer ».", s.messageFr)
        assertEquals("À savoir", s.titleFr)
        assertEquals(listOf("Allures tirées de ton test Luc Léger du 3 oct.", "Plus courte que tes 40 min : la séance s'arrête à ce que ton historique justifie."), s.linesFr)
        assertTrue("la phrase du moteur est rendue par une ligne, pas citée", s.engineFr.isEmpty())
        // Une seule action : voir la séance (l'aperçu de la feuille), rien n'est écrit avant « Commencer ».
        assertEquals(listOf(AssistantSessionButton2027(AssistantSessionAction2027.SEE_SESSION, "Voir la séance")), s.actions)
        assertTu(s)
        assertEquals("Je te propose « Course · tempo » : 38 min. Rien n'est enregistré tant que tu n'as pas touché « Commencer ».\n\n" +
            "À savoir\nAllures tirées de ton test Luc Léger du 3 oct.\nPlus courte que tes 40 min : la séance s'arrête à ce que ton historique justifie.", s.answerFr)
    }

    @Test fun anUnknownEnginePhraseIsQuotedOnceInSmallAndNeverInTheLines() {
        val walk = OnDemandReport2027(OnDemandRequest2027(OnDemandKind2027.RUCK, 50), estimatedMinutes = 50, budgetMinutes = 50,
            volume = VolumeBasis2027("ruck", 40 * 60L, 32 * 60L, oct12), carried = CarriedLoad2027(8.0),
            notices = listOf("Une phrase nouvelle du moteur.", "Une phrase nouvelle du moteur."))
        val s = scene(AssistantSessionTurn2027.Offered(walk), diagnostics = true)
        assertEquals("Je te propose « Marche chargée · endurance » : 50 min. Rien n'est enregistré tant que tu n'as pas touché « Commencer ».", s.messageFr)
        assertEquals(listOf("40 min : un quart de plus que ta dernière marche chargée (32 min, le 12 oct.).",
            "Sac : 8 kg, comme ta dernière marche chargée. Note le poids réel à la fin."), s.linesFr)
        assertEquals(listOf("Le moteur indique : « Une phrase nouvelle du moteur. »"), s.engineFr)
        assertEquals(listOf("Une phrase nouvelle du moteur."), s.diagnosticFr)
        assertTu(s)
        assertTrue(s.answerFr.endsWith("Le moteur indique : « Une phrase nouvelle du moteur. »"))
        assertFalse("le diagnostic n'entre jamais dans le fil", s.answerFr.contains("\nUne phrase nouvelle"))
        assertFalse(scene(AssistantSessionTurn2027.Offered(walk)).answerFr.isEmpty())
        assertTrue("sans diagnostics", scene(AssistantSessionTurn2027.Offered(walk)).diagnosticFr.isEmpty())
    }

    @Test fun aQuestionLeadsToTheListPrefilledWithWhatWasAlreadySaid() {
        val kind = scene(AssistantSessionTurn2027.Ask(AssistantSessionQuestion2027.KIND, minutes = 30))
        assertEquals("Quelle discipline veux-tu travailler aujourd'hui ? Je garde tes 30 min.", kind.messageFr)
        assertEquals(listOf(AssistantSessionButton2027(AssistantSessionAction2027.CHOOSE_FROM_LIST, "Choisir dans la liste")), kind.actions)
        assertNull(kind.titleFr); assertTrue(kind.linesFr.isEmpty())
        assertEquals("Quelle discipline veux-tu travailler aujourd'hui ?", scene(AssistantSessionTurn2027.Ask(AssistantSessionQuestion2027.KIND)).messageFr)
        val minutes = scene(AssistantSessionTurn2027.Ask(AssistantSessionQuestion2027.MINUTES, OnDemandRequest2027(OnDemandKind2027.RUN, runKind = OnDemandRunKind2027.TEMPO)))
        assertEquals("Combien de temps as-tu pour « Course · tempo » ?", minutes.messageFr)
        assertEquals(AssistantSessionAction2027.CHOOSE_FROM_LIST, minutes.actions.single().action)
        assertEquals("Combien de temps as-tu aujourd'hui ?", scene(AssistantSessionTurn2027.Ask(AssistantSessionQuestion2027.MINUTES)).messageFr)
        listOf(kind, minutes).forEach(::assertTu)
        assertEquals(kind.messageFr, kind.answerFr)
    }

    @Test fun aRefusalLeadsToTheActionOfCvSeance3OrToNone() {
        fun refused(vararg texts: String, context: RefusalContext2027 = RefusalContext2027()) =
            scene(AssistantSessionTurn2027.Refused(texts.map { OnDemandPhrases.refusal(it) }, context))
        val climb = refused("Escalade : le catalogue ne définit aucune fiche technique d'escalade permettant une prescription structurée sûre (aucune compétence d'escalade supposée).")
        assertEquals("Pas de séance guidée pour l'instant", climb.titleFr)
        assertEquals(listOf("L'application n'a pas encore de séances guidées d'escalade. Tu peux noter ta séance après l'avoir faite."), climb.linesFr)
        assertEquals(listOf("Noter une séance d'escalade"), climb.actions.map { it.labelFr })
        assertEquals(AssistantSessionAction2027.REFUSAL, climb.actions.single().action)
        assertEquals(OnDemandAction2027.LOG_CLIMB, climb.actions.single().refusal?.action)
        assertTu(climb)
        assertEquals("Pas de séance guidée pour l'instant\nL'application n'a pas encore de séances guidées d'escalade. Tu peux noter ta séance après l'avoir faite.", climb.answerFr)

        val short = refused("Budget de 20 minutes insuffisant : la séance complète la plus réduite possible (échauffement, travail, retour au calme) demande 28 minutes dans ce contexte.")
        assertEquals(listOf("Cette séance demande au moins 28 min."), short.linesFr)
        assertEquals(OnDemandAction2027.SEE_WITH_MINUTES, short.actions.single().refusal?.action)
        assertEquals(28, short.actions.single().refusal?.minutes)
        assertEquals("Voir la séance en 28 min", short.actions.single().labelFr)

        val open = refused("Terminez ou interrompez explicitement la séance en cours avant d'en préparer une autre.")
        assertEquals(listOf("Une séance est déjà en cours. Termine-la ou arrête-la avant d'en commencer une autre."), open.linesFr)
        assertEquals(listOf("Reprendre la séance"), open.actions.map { it.labelFr })

        // Un signal d'alerte : aucune action ; une cause inconnue : la phrase d'ENGINES §2.5 et la citation, sans bouton.
        val red = refused("Signal d'alerte actif : aucune proposition d'effort.")
        assertTrue(red.actions.isEmpty())
        val unknown = refused("Station indisponible : rameur absent.")
        assertEquals(listOf("Aucune séance compatible pour l'instant : rien n'est inventé, rien n'est à rattraper."), unknown.linesFr)
        assertEquals(listOf("Le moteur indique : « Station indisponible : rameur absent. »"), unknown.engineFr)
        assertTrue(unknown.actions.isEmpty())
        listOf(short, open, red, unknown).forEach(::assertTu)
    }

    @Test fun afterStartTheLiveSessionOpensAndBackReturnsToTheConversationIntact() {
        assertEquals(AssistantSessionFlow2027.AfterStart.OPEN_LIVE_SESSION, AssistantSessionFlow2027.AFTER_START)
        assertEquals(AssistantSessionFlow2027.BackTo.SAME_CONVERSATION_SAME_POSITION, AssistantSessionFlow2027.BACK)
        assertTrue("le brouillon survit à l'aller-retour", AssistantSessionFlow2027.KEEPS_DRAFT)
    }
}
