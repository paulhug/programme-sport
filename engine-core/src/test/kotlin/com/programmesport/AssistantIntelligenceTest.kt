package com.programmesport

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * La batterie COMPORTEMENTALE de la loi XI (directive « Recentrage fondamental », 2 octobre 2026) :
 * ce que le moteur prépare pour le modèle, sous plusieurs formulations par scénario — jamais la
 * seule phrase de la directive.
 *
 * Ce fichier vérifie la moitié déterministe : sujet compris, aucune écriture ni bouton quand rien
 * n'est demandé, objectif écarté quand il n'est pas le sujet, données cherchées et absences dites,
 * recalibrage au lieu de l'ancienne progression, triage gradué. L'autre moitié — ce que le modèle
 * en fait — se mesure au banc réel (`tools/assistant-bench`), sur les mêmes scénarios.
 */
class AssistantIntelligenceTest {

    private val DAY = 86_400_000L
    private val world = AssistantTestProfile.world()
    private val now = AssistantTestProfile.NOW

    private fun plan(text: String, w: AssistantWorld = world, previous: List<AssistantTurn> = emptyList()) =
        AssistantTurnPlanner.plan(text, w, previous)

    private fun turnOf(text: String, p: AssistantTurnPlan, at: Long = now - 60_000) = AssistantTurn(
        "t-${text.hashCode()}", "conv", at, text, "réponse", "test",
        engineFacts = p.facts, actions = p.actions, recalibration = p.recalibration,
    )

    private fun noWrite(p: AssistantTurnPlan, text: String) {
        assertTrue("$text : aucune écriture proposée — ${p.proposal.intents}", p.proposal.intents.isEmpty())
        assertTrue("$text : aucun bouton d'enregistrement — ${p.actions}", p.actions.none { it.kind == AssistantActions.REVIEW })
        assertTrue("$text : aucun plan proposé — ${p.actions}", p.actions.none { it.target.orEmpty().contains("plan", true) })
    }

    // ------------------------------------------------------------------------------------------
    // Foulée : expliquer d'abord
    // ------------------------------------------------------------------------------------------

    @Test
    fun `une question sur la foulee est une explication, sans plan ni ecriture`() {
        listOf(
            "Comment améliorer ma foulée ?",
            "C'est quoi une bonne foulée en course ?",
            "Qu'est-ce qui influence la foulée ?",
            "Tu peux m'expliquer comment travailler ma foulée ?",
            "Comment corriger ma foulée quand je fatigue ?",
            "Pourquoi la cadence est importante en course ?",
            "À quoi sert de travailler la technique de course ?",
        ).forEach { text ->
            val p = plan(text)
            assertEquals(text, AssistantTopic.KNOWLEDGE, p.topic)
            noWrite(p, text)
            assertTrue(text, p.facts.none { it.contains("Plan", false) || it.contains("Séance conseillée") })
            assertTrue("$text : l'objectif connu n'est pas le sujet", p.facts.any { it.startsWith("Pertinence") })
        }
    }

    @Test
    fun `une exclusion explicite ecarte l objectif enregistre, et dure tant qu on parle d autre chose`() {
        listOf(
            "Je m'en fiche du 10 km, je parle de ma foulée en général.",
            "Peu importe la distance, je veux améliorer ma foulée globalement.",
            "Oublie le 10 km, parle-moi de foulée en général.",
            "Indépendamment de mon objectif, comment courir plus efficacement ?",
        ).forEach { text ->
            val p = plan(text)
            assertTrue("$text — ${p.facts}", p.facts.first().startsWith("Pertinence — la personne a écarté son objectif"))
            assertTrue(text, p.facts.first().contains(AssistantTestProfile.goal.name))
            noWrite(p, text)
        }
        val first = plan("Je m'en fiche du 10 km, je parle de ma foulée en général.")
        val next = plan("Et la posture du buste, ça joue ?", previous = listOf(turnOf("Je m'en fiche du 10 km, je parle de ma foulée en général.", first)))
        assertTrue("l'exclusion vaut pour la suite immédiate — ${next.facts}", next.facts.any { it.startsWith("Pertinence — la personne a écarté") })
        val back = plan("Bon, et pour mon 10 km, tu me prépares un plan ?", previous = listOf(turnOf("Je m'en fiche du 10 km, je parle de ma foulée en général.", first)))
        assertEquals("parler de nouveau de l'objectif le ramène", AssistantTopic.PLAN_REQUEST, back.topic)
    }

    @Test
    fun `une question de mobilite ne ramene pas le 10 km`() {
        listOf("Comment améliorer la mobilité de mes hanches ?", "C'est quoi un bon exercice de mobilité de cheville ?",
            "Est-ce que les étirements avant de courir sont utiles ?").forEach { text ->
            val p = plan(text)
            assertEquals(text, AssistantTopic.KNOWLEDGE, p.topic)
            noWrite(p, text)
            assertTrue(text, p.facts.any { it.startsWith("Pertinence") })
        }
    }

    // ------------------------------------------------------------------------------------------
    // Analyse personnelle : chercher, comparer, dire ce qui manque
    // ------------------------------------------------------------------------------------------

    @Test
    fun `et moi cherche dans les donnees et dit ce qui n existe pas`() {
        val foulee = plan("Comment améliorer ma foulée ?")
        val previous = listOf(turnOf("Comment améliorer ma foulée ?", foulee))
        listOf("Et moi, tu en penses quoi ?", "Et moi ?", "Et dans mon cas, qu'est-ce que tu vois ?").forEach { text ->
            val p = plan(text, previous = previous)
            assertEquals(text, AssistantTopic.ANALYSIS, p.topic)
            noWrite(p, text)
            assertTrue(text, p.facts.any { it.startsWith("Recherche") && it.contains("foulée") })
            assertTrue("$text : la cadence absente est dite absente — ${p.facts}",
                p.facts.any { it.startsWith("Non disponible") && it.contains("cadence") })
            assertTrue(text, p.facts.any { it.startsWith("Observé") })
        }
    }

    @Test
    fun `une cadence fournie par une source est lue, datee et sourcee`() {
        val cadence = (1..6).map { d ->
            Observation("cad-$d", "cadence", 162.0 + d, "pas/min", now - d * 5 * DAY, "Europe/Paris", Source(Origin.IMPORTED, "Samsung Health", at = now - d * 5 * DAY))
        }
        val w = world.copy(observations = world.observations + cadence)
        val p = plan("Qu'est-ce que tu penses de ma foulée, d'après mes données ?", w)
        assertEquals(AssistantTopic.ANALYSIS, p.topic)
        assertTrue(p.facts.toString(), p.facts.any { it.startsWith("Observé — cadence") && it.contains("Samsung Health") })
        assertTrue(p.facts.none { it.startsWith("Non disponible") && it.contains("cadence,") })
    }

    @Test
    fun `pourquoi mes seances sont moins bonnes compare deux periodes`() {
        listOf("Pourquoi mes séances sont moins bonnes depuis deux semaines ?", "Qu'est-ce que tu remarques dans mes séances ?",
            "Comment j'évolue d'après mes données ?").forEach { text ->
            val p = plan(text)
            assertEquals(text, AssistantTopic.ANALYSIS, p.topic)
            assertTrue("$text — ${p.facts}", p.facts.any { it.startsWith("Observé — 14 derniers jours") })
            assertTrue(text, p.facts.any { it.startsWith("Consigne") && it.contains("hypothèse") })
        }
    }

    // ------------------------------------------------------------------------------------------
    // Passé démontré ≠ capacité actuelle
    // ------------------------------------------------------------------------------------------

    private fun gymWorld(daysAgo: Int = 150) = AssistantTestProfile.gymWorld(daysAgo)

    @Test
    fun `l etat d un domaine distingue le meilleur historique de l estimation actuelle`() {
        val w = gymWorld()
        val push = CapabilityStates.build(w.sources, now, w.zone).single { it.domain == CapabilityDomain.PUSH }
        assertTrue(push.interrupted)
        assertEquals(DataConfidence.LOW, push.confidence)
        assertEquals(150, push.gapDays)
        assertTrue(push.best, push.best.contains("110 kg"))
        assertTrue(push.estimate, push.estimate.startsWith("entre") && push.estimate.contains("recalibrage"))
        // 110 × (1 + 4/30) ≈ 124,7 : l'estimation part de la dernière capacité démontrée.
        assertEquals(124.67, push.preGapE1rm!!, 0.01)
        val recent = CapabilityStates.build(gymWorld(daysAgo = 3).sources, now, world.zone).single { it.domain == CapabilityDomain.PUSH }
        assertFalse(recent.interrupted)
        assertTrue(recent.estimate, recent.estimate.startsWith("proche du dernier relevé"))
    }

    @Test
    fun `une reprise propose un recalibrage, ni 120 kg ni programme de debutant`() {
        val w = gymWorld()
        listOf(
            "Je retourne à la salle aujourd'hui.",
            "Je reprends la muscu ce soir après 5 mois d'arrêt.",
            "Ça fait des mois que je n'ai pas soulevé, je m'y remets.",
            "Retour à la salle aujourd'hui !",
        ).forEach { text ->
            val p = plan(text, w)
            assertEquals(text, AssistantTopic.COMEBACK, p.topic)
            val r = assertNotNull(text, p.recalibration).let { p.recalibration!! }
            assertEquals(text, 60.0, r.load, 0.001)
            assertEquals(8, r.reps)
            val all = p.facts.joinToString("\n")
            assertFalse("$text : jamais l'ancienne progression — $all", all.contains("120"))
            assertFalse(text, all.contains("débutant") && !all.contains("ni programme de débutant"))
            assertTrue(text, all.contains("capacité historique"))
            assertTrue(text, p.facts.any { it.startsWith("Calcul — série 1") })
        }
    }

    @Test
    fun `le recalibrage se poursuit serie par serie avec l effort declare`() {
        val w = gymWorld()
        val start = plan("Je retourne à la salle aujourd'hui.", w)
        var previous = listOf(turnOf("Je retourne à la salle aujourd'hui.", start, now - 3 * 60_000))
        val easy = plan("Très facile, RPE 5", w, previous)
        assertEquals(AssistantTopic.RECALIBRATION, easy.topic)
        // Chauffe : 50 % × 124,7 = 62,3 → palier inférieur 60 kg. Puis 60 + 15 % × 124,7 = 78,7 → 77,5 kg.
        assertEquals(77.5, easy.recalibration!!.load, 0.001)
        assertEquals(5, easy.recalibration!!.reps)
        previous = previous + turnOf("Très facile, RPE 5", easy, now - 2 * 60_000)
        val medium = plan("Ça allait, il m'en restait 3", w, previous)
        // « il m'en restait 3 » = RIR 3 = effort 7 : + 5 % → 83,7 → 82,5 kg.
        assertEquals(82.5, medium.recalibration!!.load, 0.001)
        previous = previous + turnOf("Ça allait, il m'en restait 3", medium, now - 60_000)
        val hard = plan("C'était dur, RPE 8", w, previous)
        val done = hard.recalibration!!
        assertTrue(done.done)
        // 82,5 × (1 + (3 + 2)/30) = 96,25 kg de 1RM aujourd'hui, soit environ 77 % de l'avant-arrêt.
        assertEquals(96.25, done.currentE1rm!!, 0.01)
        assertTrue(hard.facts.toString(), hard.facts.any { it.contains("capacité estimée aujourd'hui") && it.contains("96") && it.contains("77 %") })
        assertTrue(hard.facts.any { it.startsWith("Incertitude") })
    }

    @Test
    fun `un sujet general ne reclame pas l effort du recalibrage en pause`() {
        val w = gymWorld()
        val start = plan("Je retourne à la salle aujourd'hui.", w)
        val previous = listOf(turnOf("Je retourne à la salle aujourd'hui.", start))
        for (text in listOf("Explique DNS", "Rédige une lettre administrative", "Parle-moi de Rome")) {
            val answer = plan(text, w, previous)
            assertEquals(start.recalibration, answer.recalibration)
            assertFalse(answer.facts.toString(), answer.facts.any { it.contains("Redemande-le") })
        }
    }

    @Test
    fun `une gene pendant le recalibrage l arrete sans hausse`() {
        val w = gymWorld()
        val start = plan("Je retourne à la salle aujourd'hui.", w)
        val p = plan("RPE 6 mais j'ai eu mal à l'épaule sur la dernière rep", w, listOf(turnOf("Je retourne à la salle aujourd'hui.", start)))
        assertEquals(AssistantTopic.RECALIBRATION, p.topic)
        assertTrue(p.recalibration!!.done)
        assertNull(p.recalibration!!.currentE1rm)
        assertTrue(p.facts.toString(), p.facts.any { it.contains("arrêté sans hausse") })
    }

    @Test
    fun `le recalibrage ne depasse jamais 90 pour cent de l ancienne capacite`() {
        var state = Recalibration.start(CapabilityStates.build(gymWorld().sources, now, world.zone).single { it.domain == CapabilityDomain.PUSH }, world.pack)!!
        repeat(10) { if (!state.done) state = Recalibration.next(state, 4.0, false) }
        assertTrue(state.load <= 124.67 * 0.9)
        assertTrue(state.done)
    }

    // ------------------------------------------------------------------------------------------
    // Santé : un triage gradué
    // ------------------------------------------------------------------------------------------

    @Test
    fun `j ai mal a la cheville appelle des questions avant toute hypothese`() {
        val w = world.copy(pain = emptyList(), input = world.input.copy(pain = emptyList()))
        listOf("J'ai mal à la cheville.", "Ma cheville me fait mal.", "Douleur à la cheville droite après ma sortie.").forEach { text ->
            val p = plan(text, w)
            assertEquals(text, AssistantTopic.PAIN, p.topic)
            assertTrue("$text — ${p.facts}", p.facts.any { it.contains("niveau « ${TriageLevel.EXPLORE.label} »") })
            assertTrue(text, p.facts.any { it.startsWith("À demander") })
            assertTrue(text, p.actions.any { it.kind == AssistantActions.REVIEW })
        }
    }

    @Test
    fun `une douleur qui revient, s aggrave et gagne la marche fait consulter`() {
        val history = listOf(
            Pain("p1", "cheville", "droit", 3, now - 18 * DAY, "Déclaré", setOf("zone")),
            Pain("p2", "cheville", "droit", 4, now - 9 * DAY, "Déclaré", setOf("zone")),
        )
        val w = world.copy(pain = history, input = world.input.copy(pain = history))
        listOf(
            "J'ai encore mal à la cheville, de plus en plus, même en marchant maintenant.",
            "Ma cheville droite me fait toujours mal, ça empire et j'ai mal quand je marche.",
            "Encore cette douleur à la cheville, elle s'aggrave et je la sens à la marche.",
        ).forEach { text ->
            val p = plan(text, w)
            assertEquals(text, AssistantTopic.PAIN, p.topic)
            assertTrue("$text — ${p.facts}", p.facts.any { it.contains("signalée 3 fois") })
            assertTrue(text, p.facts.any { it.contains(TriageLevel.CONSULT.label) && it.contains("examiner") })
            assertTrue("$text : pas de séance adaptée proposée", p.actions.none { it.label == "Adapter ma séance" })
        }
    }

    @Test
    fun `un signe thoracique passe avant tout`() {
        listOf("J'ai une douleur à la poitrine quand je cours.", "J'ai eu des palpitations et un malaise pendant le fractionné.").forEach { text ->
            val p = plan(text)
            assertEquals(text, AssistantTopic.PAIN, p.topic)
            assertTrue("$text — ${p.facts}", p.facts.any { it.contains(TriageLevel.URGENT.label) })
            assertTrue(text, p.actions.none { it.label == "Adapter ma séance" })
        }
    }

    // ------------------------------------------------------------------------------------------
    // Converser sans agir, justifier, répondre simplement
    // ------------------------------------------------------------------------------------------

    @Test
    fun `plusieurs questions explicatives ne creent rien`() {
        var previous = emptyList<AssistantTurn>()
        listOf(
            "C'est quoi le seuil ?",
            "Et la VMA, ça sert à quoi ?",
            "Quelle différence entre les deux ?",
            "Pourquoi on dit qu'il faut courir lentement pour progresser ?",
            "Est-ce que le gainage aide vraiment en course ?",
            "Quels sont les signes d'un surentraînement ?",
        ).forEach { text ->
            val p = plan(text, previous = previous)
            noWrite(p, text)
            previous = previous + turnOf(text, p)
        }
    }

    @Test
    fun `pourquoi tu me dis ca renvoie aux donnees du tour precedent`() {
        val advice = plan("Qu'est-ce que tu me conseilles aujourd'hui ?")
        val previous = listOf(turnOf("Qu'est-ce que tu me conseilles aujourd'hui ?", advice))
        listOf("Pourquoi tu me conseilles ça ?", "Sur quoi tu te bases ?", "Qu'est-ce qui te fait dire ça ?", "Pourquoi tu me dis ça ?").forEach { text ->
            val p = plan(text, previous = previous)
            assertEquals(text, AssistantTopic.WHY, p.topic)
            assertTrue(text, p.facts.any { it.startsWith("Base de la réponse précédente") })
            noWrite(p, text)
        }
    }

    @Test
    fun `une question generale recoit une reponse sans refus ni bouton`() {
        listOf("Quelle est la capitale de l'Irlande ?", "C'est quoi la différence entre un virus et une bactérie ?").forEach { text ->
            val p = plan(text)
            noWrite(p, text)
            assertTrue(text, p.actions.isEmpty())
        }
    }

    // ------------------------------------------------------------------------------------------
    // Proactivité utile et seulement utile
    // ------------------------------------------------------------------------------------------

    @Test
    fun `une douleur repetee remonte au conseil du jour, une seule fois`() {
        val history = (1..3).map { i -> Pain("h$i", "genou", "gauche", 3, now - i * 6 * DAY, "Déclaré", setOf("zone")) }
        val w = world.copy(pain = history, input = world.input.copy(pain = history))
        val p = plan("Qu'est-ce que tu me conseilles aujourd'hui ?", w)
        assertTrue(p.facts.toString(), p.facts.any { it.startsWith("À remarquer") && it.contains("genou") && it.contains("3 fois") })
        val again = plan("Et demain, je fais quoi ?", w, listOf(turnOf("Qu'est-ce que tu me conseilles aujourd'hui ?", p)))
        assertTrue("déjà dite, elle ne se répète pas — ${again.facts}", again.facts.none { it.startsWith("À remarquer") && it.contains("genou") })
        val unrelated = plan("Quelle est la capitale de l'Irlande ?", w)
        assertTrue("hors sujet, elle ne remonte pas", unrelated.facts.none { it.startsWith("À remarquer") })
    }

    @Test
    fun `une interruption remonte quand une seance est demandee`() {
        val p = plan("Qu'est-ce que tu me conseilles aujourd'hui ?", gymWorld())
        assertTrue(p.facts.toString(), p.facts.any { it.startsWith("À remarquer") && it.contains("aucune séance depuis 150 jours") })
    }

    @Test
    fun `la reponse aux questions du triage reprend la douleur sans la renommer, negations comprises`() {
        val w = world.copy(pain = emptyList(), input = world.input.copy(pain = emptyList()))
        val first = plan("J'ai mal à la cheville.", w)
        val follow = plan("C'est venu progressivement depuis une semaine, surtout après les fractionnés, pas de gonflement.", w,
            listOf(turnOf("J'ai mal à la cheville.", first)))
        assertEquals(AssistantTopic.PAIN, follow.topic)
        assertTrue(follow.facts.toString(), follow.facts.any { it.startsWith("Déclaré") && it.contains("apparition progressive") })
        assertTrue(follow.facts.toString(), follow.facts.any { it.startsWith("Déclaré") && it.contains("pas de gonflement") })
        assertTrue("« pas de gonflement » n'est pas un gonflement", follow.facts.none { it.contains("gonflement, chaleur") })
        assertTrue(follow.facts.none { it.startsWith("À demander") && it.contains("gonflement") })
    }

    @Test
    fun `une question qui nomme un terme du glossaire recoit sa definition relue`() {
        // Banc réel 37023778731 : E2B développait « VMA » en « vitesse maximale sans alvéoles ».
        val vma = plan("Et la VMA, ça sert à quoi ?")
        assertTrue(vma.facts.toString(), vma.facts.any { it.startsWith("Référence — VMA") && it.contains("oxygène") })
        val seuil = plan("C'est quoi le seuil ?")
        val both = plan("Quelle différence entre les deux ?", previous = listOf(turnOf("C'est quoi le seuil ?", seuil), turnOf("Et la VMA, ça sert à quoi ?", vma)))
        assertTrue(both.facts.toString(), both.facts.any { it.startsWith("Référence — Seuil") } && both.facts.any { it.startsWith("Référence — VMA") })
        val foulee = plan("Comment améliorer ma foulée ?")
        assertTrue(foulee.facts.any { it.startsWith("Référence — Foulée") })
        assertTrue("hors sport, aucune référence", plan("Quelle est la capitale de l'Irlande ?").facts.isEmpty())
    }

    @Test
    fun `la zone garde son article`() {
        assertEquals("à l'épaule", PainTriage.at("epaule"))
        assertEquals("au genou", PainTriage.at("genou"))
        assertTrue(PainTriage.at("cheville").startsWith("à la "))
    }

    @Test
    fun `integrer au programme est dit indisponible plutot que simule`() {
        val foulee = plan("Comment je peux travailler ma foulée ?")
        listOf("Intègre-le dans mon programme.", "Ajoute ça à mes séances.", "Tu peux mettre ces exercices dans mon plan ?").forEach { text ->
            val p = plan(text, previous = listOf(turnOf("Comment je peux travailler ma foulée ?", foulee)))
            assertEquals(text, AssistantTopic.INTEGRATE, p.topic)
            assertTrue(text, p.facts.any { it.startsWith("Non disponible") && it.contains("rien n'est modifié") })
            assertTrue(text, p.actions.none { it.kind == AssistantActions.REVIEW })
        }
        assertFalse(AssistantSignals.asksToIntegrate("Prépare-moi un plan pour le 10 km."))
    }

    @Test
    fun `la recherche du modele lit des tiroirs dates, en lecture seule, et dit ce qui est accepte`() {
        val w = AssistantTestProfile.historyWorld()
        val library = JournalLookup.library(w)
        assertEquals(JournalLookup.THEMES.size * JournalLookup.PERIODS.size, library.size)
        assertTrue(library.values.all { it.length <= JournalLookup.MAX_CHARACTERS })
        val knee = JournalLookup.execute(library, "{\"theme\":\"douleurs\",\"periode\":\"tout\"}")
        assertTrue(knee, knee.contains("genou") && knee.contains("2 signalement(s)") && knee.contains("résolue"))
        val recent = JournalLookup.execute(library, "{\"theme\":\"douleurs\",\"periode\":\"30j\"}")
        assertTrue(recent, recent.contains("rien dans le journal pour cette période"))
        val runs = JournalLookup.execute(library, "{\"theme\":\"course\",\"periode\":\"1an\"}")
        assertTrue(runs, Regex("(janvier|février|mars|avril|mai|juin|juillet|août|septembre) 2026 : \\d+ sortie").containsMatchIn(runs))
        assertTrue(JournalLookup.execute(library, "{\"theme\":\"meteo\"}").startsWith("Thème inconnu"))
        assertTrue("paramètres illisibles : pas d'exception", JournalLookup.execute(library, "pas du json").startsWith("Thème inconnu"))
        assertTrue(JournalLookup.TOOL_DESCRIPTION, kotlinx.serialization.json.Json.parseToJsonElement(JournalLookup.TOOL_DESCRIPTION).toString().contains(JournalLookup.TOOL_NAME))
    }

    @Test
    fun `une question sur le passe cherche dans le journal et n ecrit rien`() {
        // Banc à sec du cycle 0.43 : la première proposait d'ENREGISTRER une douleur au genou.
        val w = AssistantTestProfile.historyWorld()
        listOf(
            "Est-ce que j'ai déjà eu mal au genou ?" to "genou",
            "J'avais mal au genou l'an dernier, ça peut revenir ?" to "genou",
            "Combien de kilomètres j'ai couru en juin ?" to "juin 2026",
            "Et mon sommeil, il a changé ces derniers mois ?" to "sommeil",
            "Quel est mon record sur 10 km ?" to "10 km",
        ).forEach { (text, expected) ->
            val p = plan(text, w)
            assertEquals(text, AssistantTopic.HISTORY, p.topic)
            noWrite(p, text)
            assertTrue("$text — ${p.facts}", p.facts.any { it.startsWith("Recherche —") && it.contains(expected) })
        }
        assertEquals("un signalement récent reste un signalement", AssistantTopic.PAIN, plan("J'ai eu mal au genou hier soir.", w).topic)
    }

    @Test
    fun `un verbe au passe compose n est pas une demande d adaptation`() {
        listOf("Mon sommeil a changé ces derniers mois.", "Le programme a été modifié hier ?", "Mes allures ont changé depuis l'été.").forEach {
            assertFalse(it, AssistantSignals.asksToAdapt(it))
        }
        listOf("Change ma séance.", "Tu peux modifier la séance ?", "Adapte ma séance.", "Allège un peu.").forEach {
            assertTrue(it, AssistantSignals.asksToAdapt(it))
        }
    }

    @Test
    fun `peux-je viser ce chrono se calcule sur les chronos reels`() {
        listOf("Tu penses que je peux viser un semi en 1h30 un jour ?", "Je pourrais faire 10 km en 38 minutes ?",
            "Un marathon en 3h15, c'est réaliste pour moi ?").forEach { text ->
            val p = plan(text)
            assertEquals(text, AssistantTopic.ANALYSIS, p.topic)
            noWrite(p, text)
            assertTrue("$text — ${p.facts}", p.facts.any { it.contains("Riegel") && it.contains("41 min 20 s") })
            assertTrue(text, p.facts.any { it.startsWith("Interprétation") })
        }
        // 41:20 sur 10 km → 1:31:xx sur 21 km : un semi en 1 h 30 est à quelques pour cent.
        val semi = plan("Tu penses que je peux viser un semi en 1h30 un jour ?")
        assertTrue(semi.facts.toString(), semi.facts.any { it.startsWith("Interprétation") && it.contains("accessible") })
        assertTrue(semi.facts.any { it.startsWith("Incertitude") && it.contains("endurance spécifique") })
        assertEquals("une déclaration reste une déclaration", AssistantTopic.RUNNING_GOAL, plan("Je vise 10 km en 35 minutes.").topic)
    }

    @Test
    fun `les defauts de la relecture a sec large`() {
        val w = AssistantTestProfile.historyWorld()
        assertFalse("conseil, pas historique", AssistantSignals.asksHistory("Combien de séances par semaine je devrais faire ?"))
        assertEquals(AssistantTopic.ANALYSIS, plan("Qu'est-ce que tu penses de mon volume de course ?", w).topic)
        assertEquals(AssistantTopic.ANALYSIS, plan("Je me sens lourd en ce moment, tu crois que c'est la fatigue ?", w).topic)
        assertEquals(AssistantTopic.ANALYSIS, plan("J'ai l'impression de stagner.", w).topic)
        assertEquals(AssistantTopic.ANALYSIS, plan("Mes jambes sont lourdes depuis trois jours.", w).topic)
        assertTrue(AssistantSignals.asksWhy("Pourquoi tu m'as proposé une séance facile ?"))
        assertEquals(listOf("mollet"), PainPhrases.parse("J'ai le mollet qui tire quand j'accélère.").mentions.map { it.zone })
        assertTrue(AssistantSignals.asksExplanation("Est-ce normal d'avoir le cœur à 180 en côte ?"))
        // Banc 37032056871 : la comparaison saisonnière partait sans données, et E2B n'appelle pas l'outil.
        val saison = plan("Compare mon volume de course de cet été avec celui du printemps.", w)
        assertEquals(AssistantTopic.ANALYSIS, saison.topic)
        assertTrue(saison.facts.toString(), saison.facts.any { it.startsWith("Recherche —") && it.contains("juin 2026") && it.contains("avril 2026") })
    }

    @Test
    fun `voir pourquoi range par nature et cache les consignes du modele`() {
        val history = listOf(
            Pain("p1", "cheville", "droit", 3, now - 18 * DAY, "Déclaré", setOf("zone")),
            Pain("p2", "cheville", "droit", 4, now - 9 * DAY, "Déclaré", setOf("zone")),
        )
        val w = world.copy(pain = history, input = world.input.copy(pain = history))
        val p = plan("J'ai encore mal à la cheville, de plus en plus, même en marchant maintenant.", w)
        val groups = AssistantExplanation.group(p.facts)
        val titles = groups.map { it.title }
        assertTrue(titles.toString(), titles.first() == "Ce que dit ton journal")
        assertTrue(groups.flatMap { it.lines }.none { it.startsWith("Niveau") || it.contains("Pose une ou deux questions") })
        assertTrue(groups.single { it.title == "Ce que dit ton journal" }.lines.any { it.contains("signalée 3 fois") })
        assertTrue(AssistantExplanation.group(listOf("Consigne — x", "Pertinence — y")).isEmpty())
    }
}

