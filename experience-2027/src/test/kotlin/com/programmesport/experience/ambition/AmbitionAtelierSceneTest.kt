package com.programmesport.experience.ambition

import com.programmesport.*
import com.programmesport.chemin.*
import com.programmesport.chemin.c4.*
import org.junit.Assert.*
import org.junit.Test

class AmbitionAtelierSceneTest {
    private val pack = ContentPack.load()
    private val now = 1_800_000_000_000L
    private val spec = AmbitionUnderstanding.understand("Je veux tenir un dead hang de 60 secondes en pronation.")
    private fun project(measured: Boolean = false): PathProject {
        val p = pack.tests.single { it.id == "hang_max" }
        val tests = if (!measured) emptyList() else listOf(TestResult("synthetic-hang", p.id, 40.0,
            now - 86_400_000L, true, true, context = "standardized", version = p.version,
            attempt = "synthetic-hang", conditions = BenchmarkConditions("pronation", warmupDose = 1), seconds = 40.0))
        val input = Input(activities = emptyList(), goals = emptyList(), pain = emptyList(), equipment = pack.equipment.map { it.copy(confirmed = true) },
            settings = Settings(timeZoneId = "UTC", weeklyMinutes = (1..7).associateWith { 180 }))
        return CheminProjector.project(spec, PathFacts(pack, SelfJournal(input, tests = tests), now, "synthetic-r1", true),
            mapOf("a0/muscle.grip_endurance" to CapacitySelection("muscle.grip_endurance", scopeId = PathMethods.HANG_SCOPE,
                metric = p.metric, conditions = mapOf("protocol" to p.id, "protocol_version" to p.version,
                    "load" to "bodyweight", "grip" to "pronation"))))
    }

    @Test fun oneSheetHasFourNamedStagesAndRequiresUnderstandingConfirmation() {
        val scene = AmbitionScenes.atelier(spec, project(true), AtelierStep.PATH)
        assertEquals(listOf("Compris", "Exigé", "Connu", "Chemin"), scene.steps.map { it.labelFr })
        assertEquals(AtelierStep.UNDERSTOOD, scene.currentStep)
        assertTrue(scene.understanding.canConfirm)
        assertFalse(scene.understanding.confirmed)
        assertNull(scene.path.seal)
        assertTrue(scene.path.sessions.isEmpty())
        assertFalse(scene.path.canRequestAdoption)
        assertEquals(spec.phrase, scene.phrase)
        assertFalse(scene.writes)
    }

    @Test fun carriedMassIsExactTypedInformationAndNeverInferredFromExplanatoryNotes() {
        val original = project(true)
        val base = original.sessions.first()
        // Presentation fixture only: this does not admit another physical method or change a dose.
        val typed = base.copy(carriedKg = 2.375, reasonsFr = listOf("Sac : 99 kg dans une ancienne note"))
        val scene = AmbitionScenes.atelier(spec, original.copy(sessions = listOf(typed)), AtelierStep.PATH, true)
        val rendered = scene.path.sessions.single()
        assertEquals("Sac : 2,375 kg", rendered.carriedFr)
        assertEquals(typed, rendered.candidate)
        assertEquals(base.plan, rendered.candidate.plan)
        assertEquals(base.envelope, rendered.candidate.envelope)
        val unknown = AmbitionScenes.atelier(spec, original.copy(sessions = listOf(typed.copy(carriedKg = null))),
            AtelierStep.PATH, true).path.sessions.single()
        assertNull(unknown.carriedFr)
    }

    @Test fun measuredFortySecondsRetainsNatureDateSourceWithoutCallingItReadiness() {
        val project = project(true)
        val scene = AmbitionScenes.atelier(spec, project, AtelierStep.KNOWN, true)
        val measured = scene.state.rows.single { it.nature == CapacityNature.MEASUREMENT }
        assertEquals("40 secondes", measured.valueFr)
        assertEquals(now - 86_400_000L, measured.observedAt)
        assertEquals("synthetic-hang", measured.sources.single().id)
        assertEquals("Mesuré", measured.natureFr)
        assertEquals("Écart à la cible non évalué", measured.gapFr)
        assertEquals(AtelierStep.KNOWN, scene.currentStep)
        assertEquals(project.seal.name, scene.path.seal!!.name)
        assertTrue(scene.path.coverage.any { it.seal == CoverageSeal.OUT_OF_SCOPE })
        assertTrue(scene.path.sessions.isNotEmpty())
        val traceGuarantee = "Candidat sans écriture ni adoption. Aucune réussite future n'alimente le journal."
        assertTrue(project.limitsFr.contains(traceGuarantee))
        assertFalse(scene.path.limitsFr.contains(traceGuarantee))
        assertEquals(project.sessions.map { it.plan }, scene.path.sessions.map { it.candidate.plan })
        assertEquals(project.sessions.map { it.sources.map { r -> r.id } }, scene.path.sessions.map { it.sources.map { r -> r.id } })
        assertTrue(scene.path.sessions.all { it.timingFr.contains("horaire à confirmer") || it.timingFr.contains("sans date") })
    }

    @Test fun estimationAndDeclarationKeepTheirNatureInsteadOfBecomingMeasured() {
        val project = project(true)
        val observed = project.capacities.states.first { it.value != null }
        for ((nature, label) in listOf(CapacityNature.ESTIMATION to "Estimé", CapacityNature.DECLARATION to "Déclaré")) {
            val report = project.capacities.copy(states = project.capacities.states.map {
                if (it == observed) it.copy(nature = nature) else it
            })
            val scene = AmbitionScenes.atelier(spec, project.copy(capacities = report), AtelierStep.KNOWN, true)
            val row = scene.state.rows.single { it.valueFr != null }
            assertEquals(nature, row.nature)
            assertEquals(label, row.natureFr)
            assertEquals(observed.sources.map { it.id }, row.sources.map { it.id })
            assertEquals("Écart à la cible non évalué", row.gapFr)
            assertEquals("Repère noté. Il ne dit pas ton niveau.", row.messageFr)
            for (freshness in CapacityFreshness.entries) {
                val timed = report.copy(states = report.states.map { if (it.value != null) it.copy(freshness = freshness) else it })
                val timedRow = AmbitionScenes.atelier(spec, project.copy(capacities = timed), AtelierStep.KNOWN, true).state.rows.single { it.valueFr != null }
                assertFalse(timedRow.freshnessFr.contains("Mesure"))
                if (freshness == CapacityFreshness.POLICY_UNDECIDED) assertEquals("Validité non établie.", timedRow.freshnessFr)
            }
        }
    }

    @Test fun emptyJournalKeepsUnknownAndDoesNotInventDiscoverySessionsOrChapters() {
        val project = project()
        val scene = AmbitionScenes.atelier(spec, project, AtelierStep.PATH, true)
        assertTrue(scene.state.rows.all { it.nature == CapacityNature.UNKNOWN && it.valueFr == null && it.sources.isEmpty() })
        assertEquals("Je ne connais pas encore ces capacités. Les mesures utiles restent à réaliser.", scene.state.emptyFr)
        assertEquals(project.chapters.size, scene.path.chapters.size)
        assertTrue(scene.path.sessions.isEmpty())
        assertTrue(scene.path.canRequestAdoption)
        assertEquals("Tu peux enregistrer cette ambition avec ses limites et ses inconnues.", scene.path.waitingFr)
        assertFalse(scene.writes)
        assertFalse(scene.path.limitsFr.any { it.contains("Cette lecture n'enregistre rien") })
        assertTrue(scene.state.questions.size <= 3)
        assertTrue(scene.state.questions.all { CapacityAnswer.I_DO_NOT_KNOW in it.answers })
    }

    @Test fun changingPhraseCannotReuseAPreviousComputedPath() {
        val other = AmbitionUnderstanding.understand("Je veux réussir le grand écart.")
        val scene = AmbitionScenes.atelier(other, project(true), AtelierStep.PATH, true)
        assertNull(scene.path.seal)
        assertTrue(scene.path.sessions.isEmpty())
        assertTrue(scene.state.rows.all { it.nature == CapacityNature.UNKNOWN })
        assertTrue(scene.path.waitingFr!!.contains("pas encore prêt"))
        assertTrue(scene.demands.rows.any { it.facets["axis"] != null })
    }

    @Test fun guardedRefusalHasAnExplicitReasonAndNeverAnAdoption() {
        val dangerous = AmbitionUnderstanding.understand("Je veux faire de l'apnée seul dans l'eau.")
        val scene = AmbitionScenes.atelier(dangerous, currentStep = AtelierStep.PATH, understandingConfirmed = true)
        assertNotNull(scene.refusal)
        assertEquals(dangerous.qualification.reasonFr, scene.refusal!!.reasonFr)
        assertEquals(CoverageSeal.REFUSED, scene.path.seal)
        assertFalse(scene.understanding.canConfirm)
        assertFalse(scene.path.canRequestAdoption)
        assertTrue(scene.path.sessions.isEmpty())
    }

    @Test fun fiveAmbitionsPreserveUnderstandingAndNeverInventEventFactsOrC5Methods() {
        val phrases = listOf("Marathon de Paris en 3 h 15 l'an prochain", "Réussir le grand écart",
            "Terminer la Diagonale des Fous dans deux ans", "Tenir une minute en apnée", "Me mettre au kitesurf cet été")
        phrases.forEach { phrase ->
            val understood = AmbitionUnderstanding.understand(phrase)
            val facts = PathFacts(pack, SelfJournal(Input(emptyList(), emptyList(), emptyList(), emptyList(),
                Settings(timeZoneId = "UTC"))), now, "synthetic-empty-r1", true)
            val project = CheminProjector.project(understood, facts)
            val scene = AmbitionScenes.atelier(understood, project, AtelierStep.PATH, understandingConfirmed = true)
            assertEquals(understood.qualification.proceeds, scene.path.canRequestAdoption)
            assertEquals(phrase, scene.phrase)
            assertEquals(understood.horizon?.text ?: "Sans échéance déclarée", scene.understanding.horizonFr)
            assertEquals(understood.target?.raw, scene.understanding.targetFr)
            assertEquals(understood.ambiguitiesFr, scene.understanding.toClarifyFr)
            assertEquals(project.chapters.size, scene.path.chapters.size)
            assertTrue(scene.path.sessions.isEmpty())
            assertTrue("Le sceau décrit ce que le chemin sait préparer, pas ton niveau actuel." in scene.path.limitsFr)
        }
    }

    @Test fun emptyPhraseCannotBeConfirmedAndDoesNotShowAnotherProjectsSeal() {
        val scene = AmbitionScenes.atelier(spec.copy(phrase = ""), project(true), AtelierStep.PATH, true)
        assertFalse(scene.understanding.canConfirm)
        assertEquals(AtelierStep.UNDERSTOOD, scene.currentStep)
        assertNull(scene.path.seal)
    }
    @Test fun publicQuestionsExcludeDeferredDiagnosticsBeforeApplyingTheThreeQuestionLimit() {
        val project = project()
        val selection = CapacitySelection("muscle.grip_endurance", metric = "hang_max")
        fun question(id: String, status: CapacityQuestionStatus) = CapacityQuestion(id, selection,
            listOf("MISSING_CONDITION:grip"),
            if (status == CapacityQuestionStatus.USEFUL) "Dans quelles conditions as-tu fait cette mesure (prise) ?" else "DEFERRED CANONICAL_CORRECTION MISSING_CONDITION:grip",
            "Condition de comparaison", listOf("synthetic-proof"), "Comparer la mesure", CapacityQuestionRule.CLARIFY_COMPARISON,
            1, "Condition utile", status, listOf(CapacityAnswer.ANSWERED, CapacityAnswer.I_DO_NOT_KNOW))
        val deferred = (1..3).map { question("deferred-$it", CapacityQuestionStatus.DEFERRED) }
        val useful = question("useful", CapacityQuestionStatus.USEFUL)
        val report = project.capacities.copy(questions = deferred + useful, deferredQuestions = deferred)
        val scene = AmbitionScenes.atelier(spec, project.copy(capacities = report), AtelierStep.KNOWN, true)
        assertEquals(listOf(useful.id), scene.state.questions.map { it.id })
        assertEquals(useful.promptFr, scene.state.questions.single().promptFr)
        assertTrue(scene.state.rows.all { it.messageFr == "Pas assez de mesures comparables pour le dire." })
        val visible = scene.state.questions.joinToString { it.promptFr + it.whyFr + it.consequenceFr }
        assertFalse(visible.contains("DEFERRED")); assertFalse(visible.contains("CANONICAL_")); assertFalse(visible.contains("MISSING_"))
        assertEquals(deferred, report.deferredQuestions)
        assertEquals(project.sessions, scene.path.sessions.map { it.candidate })
        assertFalse(scene.writes)
    }


    @Test fun undecidedValidityNeverClaimsThatAnUnknownOrUnruledAgeIsTooOld() {
        val project = project(true)
        val measured = project.capacities.states.first { it.value != null }
        for (dateKnown in listOf(true, false)) {
            val changed = measured.copy(freshness = CapacityFreshness.POLICY_UNDECIDED,
                observedAt = measured.observedAt.takeIf { dateKnown },
                sources = measured.sources.map { it.copy(at = it.at.takeIf { dateKnown }) })
            val report = project.capacities.copy(states = project.capacities.states.map { if (it == measured) changed else it })
            val row = AmbitionScenes.atelier(spec, project.copy(capacities = report), AtelierStep.KNOWN, true)
                .state.rows.single { it.valueFr != null }
            assertEquals("Validité non établie.", row.freshnessFr)
            assertFalse(row.freshnessFr.contains("ancienne", ignoreCase = true))
            assertEquals(changed.sources.map { it.id }, row.sources.map { it.id })
            assertEquals(changed.observedAt, row.observedAt)
        }
    }

    @Test fun testNamesComeFromTheLoadedCatalogueAndUnknownCapacityCodesStayInTheTrace() {
        val project = project()
        val names = project.capacities.measurements.associate { it.protocolId to "SYNTHETIC test lisible" }
        val scene = AmbitionScenes.atelier(spec, project, AtelierStep.KNOWN, true, protocolNames = names)
        assertTrue(scene.state.measurementsFr.isNotEmpty())
        assertTrue(scene.state.measurementsFr.all { it.contains("SYNTHETIC test lisible") && !it.contains("Aucune séance") })
        val unknown = AmbitionScenes.atelier(spec.copy(capacities = listOf("SYNTHETIC.internal.capacity")))
        assertEquals("SYNTHETIC.internal.capacity", unknown.demands.rows.single().capacityId)
        assertEquals("Capacité à préciser", unknown.demands.rows.single().labelFr)
        assertFalse(unknown.state.rows.single().labelFr.contains("SYNTHETIC"))
    }
}
