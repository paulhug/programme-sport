package com.programmesport.experience.programs

import com.programmesport.BenchmarkConditions
import com.programmesport.ShuttleBenchmark
import com.programmesport.TestResult
import com.programmesport.experience.training.TrainingDemo
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Batteries de tests (Sport 54) : six états, jamais confondus ; une épreuve non faite reste « pas faite » ; chaque épreuve
 * se compare à sa cible et à la fois précédente du même test ; les phrases du moteur deviennent des causes et des mots
 * courts (phrases exactes de `codex/sport52-54-journal-20261018`) ; le formulaire dit les règles avant d'écrire.
 * Données synthétiques sur le vrai catalogue.
 */
class BatteryScenesTest {
    private val protocols = TrainingDemo.pack.tests
    private val zone = TrainingDemo.zone
    private val start = java.time.LocalDateTime.of(2026, 10, 8, 18, 0).atZone(zone).toInstant().toEpochMilli() // jeudi 8 octobre 2026, 18:00 à Paris
    private val minute = 60_000L
    private val day = 86_400_000L
    private val p = protocols.associateBy { it.id }

    private val items = listOf(
        BatteryItem2027("i1", "leger_20m", 1, restMinutesBefore = 10),
        BatteryItem2027("i2", "pullup_max", 2, restMinutesBefore = 15, target = BatteryTarget2027("pullup_max", 8.0)),
        BatteryItem2027("i3", "plank_120", 3, restMinutesBefore = 5, target = BatteryTarget2027("plank_120", 120.0)),
    )
    private val legerTotal = ShuttleBenchmark.result(6, 9).total
    private val battery = Battery2027("b1", "Sélection automne", items, Battery2027.Status.PLANNED, start - day,
        personalTargets = mapOf("leger_20m" to BatteryTarget2027("leger_20m", legerTotal + 10.0)))

    private fun result(id: String, protocol: String, value: Double, at: Long, conditions: String? = null) =
        TestResult(id, protocol, value, at, true, true, attempt = id, conditions = conditions?.let { BenchmarkConditions(it, warmupDose = 2) })

    private val leger = result("ll", "leger_20m", legerTotal.toDouble(), start + 20 * minute, "Gymnase, sol sec")
    private val pullup = result("pu", "pullup_max", 6.0, start + 50 * minute, "Barre fixe, prise pronation")
    private val plank = result("pl", "plank_120", 135.0, start + 70 * minute)

    private fun stage(id: String, blockers: List<String> = emptyList()) = items.first { it.id == id }.let {
        BatteryStage2027(it.id, p.getValue(it.protocolId), "briefing du moteur", listOf("préparation du moteur"), blockers, it.restMinutesBefore)
    }
    private fun review(id: String, r: TestResult? = null, delta: Double? = null, deleted: Boolean = false, corrections: List<String> = emptyList(),
        previous: TestResult? = null) = BatteryReview2027(id, items.first { it.id == id }.protocolId, r, r == null, delta, "résumé du moteur",
        r?.at, deleted, corrections, previous)

    private fun input(status: Battery2027.Status, reviews: List<BatteryReview2027>, now: Long, stages: List<BatteryStage2027> = items.map { stage(it.id) },
        b: Battery2027 = battery, live: Boolean = false, resumedAt: Long? = null) =
        BatteryInput2027(BatteryReport2027(b.copy(status = status), stages, reviews, listOf("évolution du moteur"), "bilan du moteur"),
            protocols, 390, live, now, zone, resumedAt)

    private val marker = "Un repère facile complet de moins de 7 jours est nécessaire sur ce mouvement exact, avec technique et marge connues. " +
        "Commencez par une prise de repères ou une séance facile."

    @Test fun toDoShowsTheFirstTrialWithItsPreparationAndNoBilan() {
        val s = Batteries.scene(input(Battery2027.Status.PLANNED, items.map { review(it.id) }, start,
            items.map { stage(it.id, if (it.id == "i2") listOf(marker) else emptyList()) }))
        assertEquals(BatteryState.TO_DO, s.state)
        assertEquals("À faire · 3 épreuves", s.stateFr)
        assertEquals("Batterie de tests", s.overlineFr)
        val next = s.next!!
        assertEquals("Épreuve 1 sur 3", next.positionFr)
        assertEquals("Luc Léger · navettes de 20 m", next.nameFr)
        assertNull("aucun repos avant la première épreuve", next.restFr)
        assertEquals(p.getValue("leger_20m").warmup.trim(), next.preparationFr.first())
        assertTrue(next.preparationFr.contains("L'échauffement couru suit votre allure facile (6:30 /km) : le test guidé donne les allures exactes."))
        assertTrue(next.preparationFr.contains("Effort maximal : ne le commencez qu'après cette préparation."))
        assertEquals("Préparer l'épreuve", next.startFr)
        assertTrue(next.canStart)
        assertEquals("Le test guidé commence par cette préparation : elle ne se saute pas.", next.startNoteFr)
        assertEquals(listOf("Prochaine", "Bloquée pour l'instant", "À faire"), s.trials.map { it.stateFr })
        assertEquals(listOf(null, "Repos avant : 15 min", "Repos avant : 5 min"), s.trials.map { it.restFr })
        assertEquals("Il faut d'abord un repère facile de moins de 7 jours : deux séries faciles, sans aller à l'échec.", s.trials[1].noteFr)
        assertTrue(s.reviews.isEmpty())
        assertNull(s.noScoreFr)
        assertNull(s.primary)
        assertEquals(listOf("Arrêter cette batterie"), s.secondary.map { it.labelFr })
        assertTrue(s.secondary.single().confirm != null)
    }

    @Test fun inProgressCountsTheRealRestAndOffersTheFirstMarkersInsteadOfAMaximalTest() {
        val s = Batteries.scene(input(Battery2027.Status.IN_PROGRESS, listOf(review("i1", leger, delta = -10.0), review("i2"), review("i3")),
            leger.at + 6 * minute, items.map { stage(it.id, if (it.id == "i2") listOf(marker) else emptyList()) }))
        assertEquals("En cours · épreuve 2 sur 3", s.stateFr)
        val next = s.next!!
        assertEquals("Tractions strictes MAX", next.nameFr)
        assertEquals("Repos avant : 15 min", next.restFr)
        assertEquals("Repos jusqu'à 18:35", next.restStatusFr)
        assertTrue(next.preparationFr.contains("Au poids du corps, sans charge ajoutée."))
        assertFalse(next.canStart)
        val block = next.blockers.single()
        assertEquals(BatteryBlock.EASY_MARKER, block.kind)
        assertEquals("Faire ma première prise de repères", block.actionFr)
        assertEquals(BatteryIntent.FirstMarkers("pullup_max"), block.action)
        // Bilan : la faite avec sa cible, les autres pas faites (ni échec ni zéro), pas de note globale.
        val l = s.reviews.first()
        assertEquals("palier 6, navette 9 ($legerTotal navettes)", l.valueFr)
        assertEquals("Faite le 8 octobre à 18:20", l.whenFr)
        assertEquals("Conditions notées : « Gymnase, sol sec »", l.conditionsFr)
        assertEquals("Cible : ${ProgramsHub.value(p.getValue("leger_20m"), legerTotal + 10.0)} · il manque 10 navettes", l.targetFr)
        assertEquals(false, l.targetMet)
        assertEquals("Premier résultat de ce test.", l.previousFr)
        assertEquals("leger_20m", l.progressProtocolId)
        assertEquals(listOf("Pas faite : ni échec, ni zéro.", "Pas faite : ni échec, ni zéro."), s.reviews.drop(1).map { it.missingFr })
        assertEquals("Chaque épreuve a son propre bilan : pas de note globale.", s.noScoreFr)
        assertEquals(listOf("Interrompre la batterie", "Arrêter cette batterie"), s.secondary.map { it.labelFr })
        // Repos fini, ou le lendemain.
        val later = Batteries.scene(input(Battery2027.Status.IN_PROGRESS, listOf(review("i1", leger), review("i2"), review("i3")), leger.at + 20 * minute))
        assertEquals("Repos prévu terminé", later.next!!.restStatusFr)
        val tomorrow = items.map { if (it.id == "i2") it.copy(restMinutesBefore = 1440) else it }
        val t = Batteries.scene(input(Battery2027.Status.IN_PROGRESS, listOf(review("i1", leger), review("i2"), review("i3")), leger.at + 20 * minute,
            b = battery.copy(items = tomorrow)))
        assertEquals("Repos avant : 1 jour", t.next!!.restFr)
        assertEquals("Possible à partir du ven. 9 oct. à 18:20", t.next!!.restStatusFr)
    }

    @Test fun interruptedThenResumedSayWhatIsKept() {
        val reviews = listOf(review("i1", leger), review("i2"), review("i3"))
        val i = Batteries.scene(input(Battery2027.Status.PARTIAL, reviews, start + day))
        assertEquals(BatteryState.INTERRUPTED, i.state)
        assertEquals("Interrompue · 1 épreuve sur 3 faite", i.stateFr)
        assertEquals("Les épreuves non faites restent à faire : ni échec, ni zéro.", i.noticeFr)
        assertNull("interrompue : on reprend d'abord", i.next)
        assertEquals(BatteryIntent.Resume("b1"), i.primary!!.intent)
        assertEquals("Reprendre la batterie", i.primary!!.labelFr)
        assertEquals(listOf("Faite · palier 6, navette 9 ($legerTotal navettes)", "À faire", "À faire"), i.trials.map { it.stateFr })
        val r = Batteries.scene(input(Battery2027.Status.IN_PROGRESS, reviews, start + day, resumedAt = start + day))
        assertEquals(BatteryState.RESUMED, r.state)
        assertEquals("Reprise · épreuve 2 sur 3", r.stateFr)
        assertEquals("Reprise le 9 octobre : l'épreuve faite avant est gardée.", r.noticeFr)
        assertEquals("Prochaine", r.trials[1].stateFr)
    }

    @Test fun doneComparesEachTrialToItsTargetAndToThePreviousTimeOfTheSameTest() {
        val before = result("pu-old", "pullup_max", 5.0, start - 27 * day)
        val s = Batteries.scene(input(Battery2027.Status.COMPLETED, listOf(review("i1", leger, -10.0),
            review("i2", pullup, -2.0, corrections = listOf("Compté deux fois la dernière"), previous = before), review("i3", plank, 15.0)),
            start + 2 * day))
        assertEquals(BatteryState.DONE, s.state)
        assertEquals("Faite le 8 octobre · 3 épreuves", s.stateFr)
        assertNull(s.next)
        val pu = s.reviews[1]
        assertEquals("6 répétitions", pu.valueFr)
        assertEquals("Cible : 8 répétitions · il manque 2 répétitions", pu.targetFr)
        assertEquals("La fois précédente (11 septembre) : 5 répétitions · 1 répétition de plus", pu.previousFr)
        assertEquals("Corrigé après coup : « Compté deux fois la dernière »", pu.correctedFr)
        val pl = s.reviews[2]
        assertEquals("2 min 15 s", pl.valueFr)
        assertEquals("Cible : 2 min · dépassée de 15 s", pl.targetFr)
        assertEquals(true, pl.targetMet)
        assertTrue(s.secondary.isEmpty())
        assertNull(s.primary)
    }

    @Test fun aRunTimeIsAimedFromBelow() {
        val run = BatteryItem2027("r", "run_5k", 1, target = BatteryTarget2027("run_5k", 1500.0))
        val now = result("r5", "run_5k", 1530.0, start)
        val old = result("r5-old", "run_5k", 1570.0, start - 40 * day)
        val b = Battery2027("b5", "Course", listOf(run), Battery2027.Status.COMPLETED, start - day)
        val s = Batteries.scene(BatteryInput2027(BatteryReport2027(b, emptyList(),
            listOf(BatteryReview2027("r", "run_5k", now, false, -30.0, previous = old, attemptedAt = now.at))), protocols, null, false, start, zone))
        assertEquals("Cible : 25 min · 30 s de plus", s.reviews.single().targetFr)
        assertEquals("La fois précédente (29 août) : 26 min 10 s · 40 s plus rapide", s.reviews.single().previousFr)
    }

    @Test fun aDeletedResultMakesTheTrialToRedoAndAStoppedBatteryCannotResume() {
        val deleted = Batteries.scene(input(Battery2027.Status.PARTIAL, listOf(review("i1", leger), review("i2", deleted = true), review("i3", plank)), start + day))
        assertEquals("Un résultat a été supprimé : l'épreuve 2 est à refaire.", deleted.noticeFr)
        assertEquals("Résultat supprimé : à refaire", deleted.trials[1].stateFr)
        assertEquals(TrialState.RESULT_DELETED, deleted.trials[1].state)
        assertEquals("Résultat supprimé : épreuve à refaire.", deleted.reviews[1].missingFr)
        assertEquals("Interrompue · 2 épreuves sur 3 faites", deleted.stateFr)
        val stopped = Batteries.scene(input(Battery2027.Status.ABANDONED, listOf(review("i1", leger), review("i2"), review("i3")), start + day))
        assertEquals("Arrêtée · 1 épreuve sur 3 faite", stopped.stateFr)
        assertEquals("Une batterie arrêtée ne se reprend pas. Ses résultats restent dans Progrès.", stopped.noticeFr)
        assertEquals(listOf("Pas faite", "Pas faite"), stopped.trials.drop(1).map { it.stateFr })
        assertTrue(stopped.secondary.isEmpty() && stopped.primary == null && stopped.next == null)
    }

    @Test fun aTrialMissingFromTheCatalogIsSaidAndCanBeRemoved() {
        val odd = BatteryItem2027("x", "protocole_retire", 2)
        val b = battery.copy(items = listOf(items[0], odd, items[1].copy(order = 3)))
        val s = Batteries.scene(input(Battery2027.Status.IN_PROGRESS, listOf(review("i1", leger), BatteryReview2027("x", "protocole_retire", null, true, null),
            review("i2")), start + 40 * minute, stages = listOf(stage("i1"), stage("i2")), b = b))
        val row = s.trials[1]
        assertEquals("Épreuve 2", row.nameFr)
        assertEquals("N'existe plus dans le catalogue", row.stateFr)
        assertEquals(BatteryIntent.RemoveTrial("b1", "x"), row.action!!.intent)
        assertEquals("Tractions strictes MAX", s.next!!.nameFr)
        assertEquals("Épreuve 3 sur 3", s.next!!.positionFr)
    }

    @Test fun everyKnownEngineBlockerBecomesACauseWithShortWordsAndNeverAnException() {
        val pull = p.getValue("pullup_max")
        val cooper = p.getValue("cooper_720")
        fun read(t: String, protocol: com.programmesport.TestProtocol = pull) = BatteryBlocks.read(t, protocol, zone)
        // Phrases exactes : BenchmarkEngine.kt (`BenchmarkPlanning.errors`), Engine.kt (`stepSafetyErrors`), AssessmentBatteryEngine.kt.
        val cases = mapOf(
            "Terminez la séance ou le test en cours." to BatteryBlock.LIVE,
            "La discipline est indisponible dans vos réglages." to BatteryBlock.SPORT_PAUSED,
            "Une course continue facile de moins de 28 jours, avec durée, distance et RPE connus, est nécessaire : au moins 2500 mètres pour ce profil." to BatteryBlock.RUN_REFERENCE,
            "Renseignez une allure facile actuelle dans vos préférences de course." to BatteryBlock.EASY_PACE,
            marker to BatteryBlock.EASY_MARKER,
            "Douleur active : test maximal reporté (épaule droite)." to BatteryBlock.PAIN,
            "Restriction active : épaule" to BatteryBlock.RESTRICTION,
            "Effort interrompu : signal d’alerte actif." to BatteryBlock.RED_FLAG,
            "Matériel à confirmer dans Exercices → Matériel." to BatteryBlock.EQUIPMENT,
            "Le prochain test de cette famille sera réexaminé à partir du 2026-10-25. Aucune séance à rattraper." to BatteryBlock.SPACING,
            "Un test récent sollicite les mêmes qualités : préserver la récupération." to BatteryBlock.RECOVERY,
            "Espacement ou fatigue : Force de traction" to BatteryBlock.FATIGUE,
            "Échéance proche : préserver la fraîcheur" to BatteryBlock.DEADLINE,
            "Effort maximal (Cooper · 12 minutes) après Luc Léger · navettes de 20 m : prévoyez au moins 4 h de récupération après l'effort maximal précédent ou séparez les épreuves sur plusieurs jours — la récupération déclarée est une consigne, elle ne prouve pas le repos effectué ; aucun forçage." to BatteryBlock.MAX_CHAIN,
            "Ce protocole n’a pas encore de guidage dédié." to BatteryBlock.NOT_GUIDED,
            "Fiche technique absente" to BatteryBlock.NOT_GUIDED,
            "Épreuve Tractions strictes MAX : vérification impossible — java.lang.IllegalStateException: boom" to BatteryBlock.CHECK_FAILED,
        )
        cases.forEach { (text, kind) -> assertEquals(text, kind, read(text).kind) }
        assertEquals("Il faut d'abord une course facile de moins de 4 semaines, d'au moins 2,5 km, avec sa durée, sa distance et votre effort notés.",
            read(cases.keys.elementAt(2), cooper).textFr)
        assertEquals("Douleur déclarée (épaule droite) : cette épreuve attend qu'elle soit levée.", read("Douleur active : test maximal reporté (épaule droite).").textFr)
        assertEquals("Un test de la même famille a été fait récemment : celui-ci est possible à partir du 25 octobre. Rien à rattraper.",
            read("Le prochain test de cette famille sera réexaminé à partir du 2026-10-25. Aucune séance à rattraper.").textFr)
        assertEquals("Deux efforts maximaux : prévoyez au moins 4 h de repos après « Luc Léger · navettes de 20 m », ou faites cette épreuve un autre jour.",
            read(cases.keys.elementAt(13), cooper).textFr)
        val failed = read("Épreuve Tractions strictes MAX : vérification impossible — java.lang.IllegalStateException: boom").textFr
        assertFalse(failed.contains("java") || failed.contains("Exception"))
        // Un test sans prise de repères guidée : la séance facile en tient lieu, sans bouton.
        val dips = read(marker, p.getValue("dips_max"))
        assertNull(dips.action)
        assertTrue(dips.textFr.endsWith("en tient lieu."))
        // Inconnu : les mots du moteur, cités.
        assertEquals("Le moteur indique : « Nouvelle règle »", read("Nouvelle règle.").textFr)
        // Une séance ouverte bloque d'abord, avec « Reprendre la séance ».
        val live = Batteries.scene(input(Battery2027.Status.PLANNED, items.map { review(it.id) }, start, live = true))
        assertEquals(BatteryBlock.LIVE, live.next!!.blockers.first().kind)
        assertEquals(BatteryIntent.Open(BatteryPlace.CURRENT_SESSION), live.next!!.blockers.first().action)
        assertFalse(live.next!!.canStart)
    }

    @Test fun theFormSaysTheRulesBeforeWritingAndBuildsTheBatteryInOrder() {
        val empty = BatteryForm.check(BatteryDraft(), protocols)
        assertEquals("Donnez un nom à la batterie.", empty.nameErrorFr)
        assertEquals("Choisissez au moins une épreuve.", empty.trialsErrorFr)
        var d = BatteryDraft("Rentrée")
        d = BatteryForm.toggle(d, "leger_20m")
        d = BatteryForm.toggle(d, "cooper_720")
        d = BatteryForm.edit(d, 1) { it.copy(restMinutes = 30, targetText = "2800") }
        val tooClose = BatteryForm.check(d, protocols)
        assertEquals("Après un effort maximal, prévoyez au moins 4 h de repos : choisissez « 4 h » ou « Le lendemain ».", tooClose.restErrorsFr[1])
        d = BatteryForm.edit(d, 1) { it.copy(restMinutes = 1440) }
        d = BatteryForm.toggle(d, "run_5k")
        d = BatteryForm.edit(d, 2) { it.copy(restMinutes = 1440, targetText = "vingt") }
        assertEquals("Indiquez un temps comme 25:00, ou laissez vide.", BatteryForm.check(d, protocols).targetErrorsFr[2])
        d = BatteryForm.edit(d, 2) { it.copy(targetText = "25:00") }
        d = BatteryForm.move(d, 2, -1)
        assertEquals(listOf("leger_20m", "run_5k", "cooper_720"), d.trials.map { it.protocolId })
        assertTrue(BatteryForm.check(d, protocols).ok)
        val built = BatteryForm.build(d, protocols, "b9", { "item-$it" }, start)
        assertEquals(listOf(1, 2, 3), built.items.map { it.order })
        assertEquals(0, built.items.first().restMinutesBefore)
        assertEquals(1500.0, built.items[1].target!!.value, 0.0)
        assertEquals(2800.0, built.items[2].target!!.value, 0.0)
        assertEquals(Battery2027.Status.PLANNED, built.status)
        assertEquals(listOf("Aucun", "5 min", "10 min", "15 min", "30 min", "4 h", "Le lendemain"), BatteryForm.REST_CHOICES.map(BatteryForm::restChoiceFr))
        assertEquals(listOf("Course et terrain", "Force et gainage"), BatteryForm.picks(protocols).map { it.titleFr })
        assertEquals("navettes au total", BatteryForm.targetUnitFr(p.getValue("leger_20m")))
        assertNull(BatteryForm.parseTarget(p.getValue("pullup_max"), "6,5"))
        assertEquals(45.0, BatteryForm.parseTarget(p.getValue("hang_max"), "45")!!, 0.0)
    }

    @Test fun programmesListsActiveBatteriesFirstAndTodayHasOneLineAtMost() {
        val todo = input(Battery2027.Status.PLANNED, items.map { review(it.id) }, start)
        val running = input(Battery2027.Status.IN_PROGRESS, listOf(review("i1", leger), review("i2"), review("i3")), start + 40 * minute,
            b = battery.copy(id = "b2", name = "Hiver", createdAt = start))
        val done = input(Battery2027.Status.COMPLETED, listOf(review("i1", leger), review("i2", pullup), review("i3", plank)), start + day,
            b = battery.copy(id = "b3", name = "Été"))
        val section = Batteries.section(listOf(done, todo, running))
        assertEquals("Batteries de tests", section.titleFr)
        assertEquals("Composer une batterie", section.composeFr)
        assertEquals(listOf("b2", "b1", "b3"), section.cards.map { it.batteryId })
        assertEquals("Prochaine : Tractions strictes MAX", section.cards[0].detailFr)
        assertEquals("Première : Luc Léger · navettes de 20 m", section.cards[1].detailFr)
        assertNull(section.cards[2].detailFr)
        assertEquals("Batterie en cours : épreuve 2 sur 3, Tractions strictes MAX", Batteries.todayLineFr(listOf(todo, running)))
        assertNull(Batteries.todayLineFr(listOf(todo, done)))
    }

    @Test fun thePrototypeRecordsADemoResultAndDeclaresTheBatteryDoneAfterTheLastTrial() {
        val base = input(Battery2027.Status.IN_PROGRESS, listOf(review("i1", leger), review("i2", pullup), review("i3")), start + 60 * minute)
        val after = BatteryPrototype.reduce(base, BatteryIntent.Prepare("b1", "i3", "plank_120"), plank)
        assertEquals(Battery2027.Status.COMPLETED, after.report.battery.status)
        assertEquals(15.0, after.report.reviews[2].targetDelta!!, 0.0)
        assertEquals("Batterie faite. Épreuve 3 notée : 2 min 15 s" to false, BatteryPrototype.receipt(base, after, BatteryIntent.Prepare("b1", "i3", "plank_120")))
        val paused = BatteryPrototype.reduce(base, BatteryIntent.Interrupt("b1"))
        assertEquals(Battery2027.Status.PARTIAL, paused.report.battery.status)
        assertEquals("Batterie interrompue" to true, BatteryPrototype.receipt(base, paused, BatteryIntent.Interrupt("b1")))
        val resumed = BatteryPrototype.reduce(paused, BatteryIntent.Resume("b1"))
        assertEquals(BatteryState.RESUMED, Batteries.state(resumed))
    }

    @Test fun noScreenWordIsAnIdentifierOrAnEngineSentence() {
        val scenes = listOf(
            Batteries.scene(input(Battery2027.Status.PLANNED, items.map { review(it.id) }, start, items.map { stage(it.id, listOf(marker)) })),
            Batteries.scene(input(Battery2027.Status.COMPLETED, listOf(review("i1", leger, -10.0), review("i2", pullup, -2.0), review("i3", plank, 15.0)), start + day)),
        )
        val words = scenes.flatMap { s ->
            listOfNotNull(s.titleFr, s.stateFr, s.noticeFr, s.noScoreFr) + s.trials.flatMap { listOfNotNull(it.nameFr, it.stateFr, it.restFr, it.noteFr) } +
                s.reviews.flatMap { listOfNotNull(it.valueFr, it.whenFr, it.targetFr, it.previousFr, it.missingFr) } +
                listOfNotNull(s.next?.nameFr, s.next?.restFr) + s.next?.preparationFr.orEmpty() + s.next?.blockers.orEmpty().map { it.textFr }
        }
        words.forEach { w ->
            listOf("_", "null", "moteur", "briefing", "résumé", "évolution", "2026-", "épreuve(s)", "JUSTIFI", "POIDS DU CORPS").forEach { bad ->
                assertFalse("« $w » contient « $bad »", w.contains(bad))
            }
        }
    }
}
