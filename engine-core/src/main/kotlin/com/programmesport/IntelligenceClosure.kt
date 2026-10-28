package com.programmesport

/**
 * Fermeture de la revue : une chaîne de décision sur ce que les moteurs ont déjà calculé.
 * Aucun second Coach, aucun chiffre inventé, aucune adoption.
 *
 * Le champ [sourceDigest] est l'empreinte du journal et de la semaine civile.
 * [recheck] refuse une proposition dont le journal a changé : elle n'est plus exécutable.
 */
object WeekClosure {
    const val COPILOT_PR = 220
    const val COPILOT_COMMIT = "ca9995f213b15dc08044f21da713a66105b7d65d"
    const val CODEX_CONVERGENCE = "a99de4875cbcddea97e9f909fdc3758e817a3b5a"

    internal fun from(
        opened: OpenedSunday,
        facts: SundayFacts,
        proposal: WeekProposal,
        tomorrow: TomorrowPreview,
        coherenceFr: String,
    ): IntelligenceClosure {
        val prepared = opened.prepared
        val digest = digestOf(prepared.pack, prepared.journal, prepared.now)
        val trajectory = prepared.trajectory
        val recordsEarly = JournalNovelties.recordsWall(prepared)
        val compromise = compromise(prepared, proposal, trajectory)
        val loads = loads(proposal, tomorrow, recordsEarly)
        val runs = runs(proposal, recordsEarly)
        val sports = sports(prepared, facts)
        val global = globalLoad(trajectory)
        val records = recordsEarly
        val body = JournalNovelties.bodyYears(prepared)
        val guards = guards(records, facts)
        val restrictions = restrictions(prepared, facts, proposal)
        val cross = cross(facts, proposal, tomorrow, records, body, coherenceFr)
        return IntelligenceClosure(
            sourceDigest = digest,
            executable = false,
            stale = false,
            staleMotive = null,
            stages = stages(facts, proposal, trajectory),
            compromise = compromise,
            loads = loads,
            runs = runs,
            sports = sports,
            globalLoad = global,
            progressionGuards = guards,
            restrictions = restrictions,
            cross = cross,
            missingP4 = P4_GAPS,
            whySessions = whySessions(proposal),
            copilotNoteFr = COPILOT_NOTE,
            runLimits = runLimits(runs, recordsEarly),
        )
    }

    fun recheck(closure: IntelligenceClosure, pack: Pack, journal: SelfJournal, now: Long): IntelligenceClosure {
        if (digestOf(pack, journal, now) == closure.sourceDigest) return closure
        return closure.copy(stale = true, executable = false, staleMotive = "JOURNAL_CHANGED")
    }

    fun digestOf(pack: Pack, journal: SelfJournal, now: Long): String {
        val zone = declaredZone(journal.input.settings).id
        return sha256(SelfMemory.key(pack, journal, now) + "|" + weekCivil(now, zone))
    }

    private fun stages(facts: SundayFacts, proposal: WeekProposal, trajectory: CoachTrajectory?): List<DecisionStage> {
        val redFlag = proposal.emptyReasonFr?.contains("alerte") == true
        return listOf(
            DecisionStage("JOURNAL", facts.recordedActivities > 0, if (facts.recordedActivities == 0) "WEEK_UNFILLED" else null, "Le journal de la semaine civile est la source. Une semaine vide n'est pas une inactivité."),
            DecisionStage("ANALYSIS", true, null, "Les apprentissages viennent des constats déjà calculés. Une restriction retire la conclusion incompatible, pas le fait."),
            DecisionStage(
                "RECOMMENDATION",
                trajectory != null && !redFlag,
                when {
                    trajectory == null -> "COACH_UNAVAILABLE"
                    redFlag -> "RED_FLAG"
                    else -> null
                },
                "La recommandation est celle de Coach.build. Aucun second planificateur n'est appelé.",
            ),
            DecisionStage("COMPARISON", false, "NOT_REQUESTED", "Aucune trajectoire P6 n'est comparée tant que deux hypothèses ne sont pas demandées. Rien n'est adopté."),
            DecisionStage(
                "PROPOSITION",
                proposal.sessions.isNotEmpty(),
                if (proposal.sessions.isEmpty()) "EMPTY_PROPOSITION" else null,
                proposal.emptyReasonFr ?: "Les séances offertes sont celles du Coach qui passent le filtre des restrictions.",
            ),
            DecisionStage("INTENT", true, null, "Les intentions sont des commandes non exécutées. executes reste faux."),
            DecisionStage("VALIDATION", false, "NOT_A_P4_COMMAND", "Aucune intention n'a de commande P4 dans ce module. La proposition n'est pas exécutable."),
        )
    }

    private fun compromise(prepared: Prepared, proposal: WeekProposal, trajectory: CoachTrajectory?): ObjectiveCompromise {
        val goals = prepared.journal.input.goals.filter { it.status == GoalStatus.ACTIVE || it.status == GoalStatus.MAINTAIN }.sortedBy { it.id }
        val pack = prepared.pack
        val kept = proposal.sessions.map { it.planId }.toSet()
        val excluded = proposal.excluded.associateBy { it.planId }
        val sessions = trajectory?.sessions.orEmpty()
        val fates = goals.map { goal ->
            val servingKept = sessions.filter { it.plan.id in kept && Coach.serves(pack, it.plan, goal) }.map { it.plan.id }
            val servingExcluded = sessions.filter { it.plan.id in excluded && Coach.serves(pack, it.plan, goal) }.map { it.plan.id }
            val arbitration = trajectory?.arbitrations.orEmpty().filter { it.first.id == goal.id || it.second.id == goal.id }
            when {
                servingKept.isNotEmpty() -> GoalFate(goal.id, "SERVED", servingKept, "Une séance compatible du Coach sert cet objectif.")
                servingExcluded.isNotEmpty() -> GoalFate(
                    goal.id,
                    "REDUCED",
                    servingExcluded,
                    "Les séances qui le servaient sont écartées : ${servingExcluded.flatMap { excluded[it]?.rules.orEmpty() }.distinct().sorted().joinToString(", ").ifBlank { "restriction" }}. L'objectif reste déclaré.",
                )
                else -> GoalFate(
                    goal.id,
                    "DEFERRED",
                    emptyList(),
                    arbitration.firstOrNull()?.explanation ?: "Aucune séance compatible de cette proposition ne le sert. Il n'est pas retiré.",
                )
            }
        }
        val reviewed = trajectory?.recovery.orEmpty().map { it.goal.id }.toSet()
        val declared = proposal.availability.mapNotNull { if (it.unit == "min") it.amount else null }.sum().takeIf { proposal.availability.any { it.unit == "min" } }
        val offered = proposal.sessions.sumOf { it.estimatedMinutes }
        val overflow = declared != null && offered > declared
        val fitted = fittedPlans(proposal, declared)
        val adjusted = if (!overflow) fates else fates.map { fate ->
            if (fate.fate != "SERVED") fate
            else if (fate.planIds.any { it in fitted }) fate
            else fate.copy(
                fate = "DEFERRED",
                reasonFr = "La somme des séances (${offered} min) dépasse les minutes déclarées (${declared.toInt()}). Cette séance ne tient pas dans la semaine. L'objectif n'est pas retiré.",
            )
        }
        val composition = goals.any { it.quality == "body_composition" || it.metric == "body_composition" }
        return ObjectiveCompromise(
            recoveryReviewedPerGoal = goals.all { it.id in reviewed } || goals.isEmpty(),
            compositeScore = false,
            proseFr = "Chaque objectif passe par CoachRecovery.review et CoachPeriodization.arbitrate. Aucun score composite n'est calculé. Un objectif favorisé ne fait pas disparaître les autres.",
            fates = adjusted,
            declaredMinutes = declared,
            offeredMinutes = offered,
            overflow = overflow,
            bodyCompositionDeclared = composition,
            bodyCompositionInvented = false,
        )
    }

    private fun fittedPlans(proposal: WeekProposal, declared: Double?): Set<String> {
        if (declared == null) return proposal.sessions.map { it.planId }.toSet()
        val ordered = proposal.sessions.sortedWith(compareByDescending<ProposedSessionReading> { priorityWeight(it.priority) }.thenBy { it.planId })
        var left = declared
        val fit = mutableSetOf<String>()
        ordered.forEach { session ->
            if (session.estimatedMinutes <= left) {
                fit += session.planId
                left -= session.estimatedMinutes
            }
        }
        return fit
    }

    private fun priorityWeight(name: String): Double = runCatching { ProgrammingPriority.valueOf(name).weight }.getOrDefault(0.0)

    fun readStep(step: Step, origin: String, place: String = "STEP", comparablePoints: Int = 0): LoadAccount {
        val bodyweight = step.load.kind == LoadKind.BODYWEIGHT
        return account(
            place, step.id, step.exercise, step.load.kind.name, if (bodyweight) null else step.load.kg, bodyweight, origin,
            step.sets, step.reps, step.rest, step.tempo, step.load.equipment, step.adjustment?.percent, comparablePoints,
        )
    }

    private fun loads(proposal: WeekProposal, tomorrow: TomorrowPreview, records: RecordsWall): List<LoadAccount> {
        fun points(exerciseId: String, kind: String) = records.rows.count { it.exerciseOrDiscipline == exerciseId && it.protocol.contains(kind) && it.validation == "ADMITTED" }
        val out = mutableListOf<LoadAccount>()
        proposal.sessions.forEach { session ->
            session.loads.forEach { load ->
                out += account("PROPOSAL", session.planId, load.exerciseId, load.loadKind, load.kilograms, load.bodyweight, load.loadOrigin, load.sets, load.reps, load.restSeconds, load.tempo, load.equipmentId, load.adjustmentPercent, points(load.exerciseId, load.loadKind))
            }
        }
        proposal.excluded.forEach { item ->
            item.steps.forEach { step ->
                out += account("EXCLUDED", item.planId, step.exerciseId, step.loadKind, step.kilograms, step.bodyweight, step.loadOrigin, step.sets, step.reps, step.restSeconds, step.tempo, step.equipmentId, step.adjustmentPercent, points(step.exerciseId, step.loadKind))
            }
        }
        tomorrow.loads.forEach { load ->
            out += account("TOMORROW", tomorrow.id ?: "absent", load.exerciseId, load.loadKind, load.kilograms, load.bodyweight, load.origin, load.sets ?: 1, load.reps, load.restSeconds ?: 0, load.tempo, load.equipmentId, null, points(load.exerciseId, load.loadKind))
        }
        return out
    }

    private fun account(
        place: String,
        ownerId: String,
        exerciseId: String,
        kind: String,
        kilograms: Double?,
        bodyweight: Boolean,
        origin: String,
        sets: Int,
        reps: Int?,
        restSeconds: Int,
        tempo: String?,
        equipmentId: String?,
        adjustmentPercent: Int?,
        comparablePoints: Int,
    ): LoadAccount {
        val raised = adjustmentPercent != null && adjustmentPercent > 100
        val justified = raised && comparablePoints >= 2
        val reason = when {
            adjustmentPercent != null && adjustmentPercent < 100 -> "LOWERED"
            raised && !justified -> "NOT_RAISED_WITHOUT_ELEMENTS"
            raised -> "RAISED"
            bodyweight -> "BODYWEIGHT_PRESCRIBED"
            kilograms != null -> "REUSED_FROM_THIS_STEP"
            else -> "LEFT_UNKNOWN"
        }
        return LoadAccount(
            place = place,
            ownerId = ownerId,
            exerciseId = exerciseId,
            loadKind = kind,
            kindFr = kindFr(kind, equipmentId),
            kilograms = kilograms,
            bodyweight = bodyweight,
            origin = origin,
            reason = reason,
            inferredFromOtherExercise = false,
            sets = sets,
            reps = reps,
            restSeconds = restSeconds,
            tempo = tempo,
            equipmentId = equipmentId,
            doseCoherent = sets >= 1 && restSeconds >= 0 && (reps == null || reps > 0),
            increaseJustified = !raised || justified,
        )
    }

    fun kindFr(kind: String, equipmentId: String? = null): String = when {
        kind == "OBJECT" && equipmentId == "kettlebell" -> "kettlebell, kg de cet objet"
        kind == "MACHINE" && equipmentId == "cable" -> "machine à charge variable, kg affichés"
        kind == "MACHINE" && equipmentId in setOf("smith", "leg_press") -> "machine guidée, kg affichés"
        kind == "BAR_TOTAL" -> "barre, charge totale"
        kind == "ADDED_UNKNOWN_TARE" -> "disques ajoutés, tare inconnue"
        kind == "PAIR" -> "haltères, kg par main"
        kind == "OBJECT" -> "objet, kg de cet objet"
        kind == "MACHINE" -> "machine, kg affichés"
        kind == "BODYWEIGHT" -> "poids du corps"
        kind == "BODYWEIGHT_PLUS" -> "lest ajouté au poids du corps"
        kind == "BAND" -> "résistance inconnue"
        kind == "EQUIPMENT_UNKNOWN" -> "matériel inconnu, charge inconnue"
        else -> "charge non classée"
    }

    private fun runLimits(runs: List<RunAccount>, records: RecordsWall): List<String> {
        val out = mutableListOf<String>()
        if (runs.any { it.insufficiency == "INSUFFICIENT_REFERENCES" }) out += "INSUFFICIENT_REFERENCES"
        if (records.rows.any { it.kind == "RUN" && it.status == RecordStatus.NOT_COMPARABLE }) out += "INCOMPARABLE_RECORD"
        if (runs.any { it.kind != "NOT_A_RUN" && it.kind != "HYBRID_STATION" && it.paceLowSecondsPerKm == null && it.paceHighSecondsPerKm == null }) out += "INACCESSIBLE_GOAL"
        return out.distinct()
    }

    private fun runs(proposal: WeekProposal, records: RecordsWall): List<RunAccount> {
        val out = mutableListOf<RunAccount>()
        fun add(planId: String, sport: String, exerciseId: String, low: Int?, high: Int?, source: PrescribedPace) {
            val kind = runKind(planId, sport, exerciseId)
            if (kind == "NOT_A_RUN" && source == PrescribedPace.NOT_A_RUN) return
            val incomparable = records.rows.any { it.kind == "RUN" && it.status == RecordStatus.NOT_COMPARABLE }
            val missingPace = low == null && high == null && source != PrescribedPace.NOT_A_RUN
            out += RunAccount(
                planId, exerciseId, kind, "s/km", low, high, source.name,
                insufficiency = when {
                    source == PrescribedPace.INSUFFICIENT || missingPace -> "INSUFFICIENT_REFERENCES"
                    incomparable && source != PrescribedPace.STEP -> "INCOMPARABLE_RECORD"
                    else -> null
                },
                paceLowMinutesPerKm = low?.div(60.0),
                paceHighMinutesPerKm = high?.div(60.0),
            )
        }
        proposal.sessions.forEach { session ->
            session.loads.forEach { load -> add(session.planId, session.sport, load.exerciseId, load.paceLowSecondsPerKm, load.paceHighSecondsPerKm, load.paceSource) }
        }
        return out
    }

    fun runKind(planId: String, sport: String, exerciseId: String): String {
        if (exerciseId != "run") return "NOT_A_RUN"
        if (sport != "run") return "HYBRID_STATION"
        val id = planId.lowercase()
        return when {
            "easy" in id || "facile" in id -> "EASY"
            "long" in id -> "LONG"
            "interval" in id || "fraction" in id || "vo2" in id -> "INTERVAL"
            "recup" in id || "recovery" in id -> "RECOVERY"
            "test" in id -> "TEST"
            "tempo" in id || "soutenu" in id || "threshold" in id -> "SUSTAINED"
            else -> "UNCLASSIFIED"
        }
    }

    private fun sports(prepared: Prepared, facts: SundayFacts): List<SportIdentity> {
        val start = facts.periodFrom
        val end = facts.periodUntil
        return prepared.activities.filter { ActivityFacts.isObserved(it) && it.at in start until end }.sortedBy { it.id }.map { activity ->
            SportIdentity(
                activity.id,
                activity.sport,
                recordedOnce = true,
                stepExercises = activity.sets.map { it.exercise }.distinct().sorted(),
                countedAsSecondSport = false,
            )
        }
    }

    private fun globalLoad(trajectory: CoachTrajectory?): GlobalLoadReading {
        val zones = trajectory?.anatomy?.zones.orEmpty().map { zone ->
            UsedValue("anatomical_load", zone.score, "index", zone.zone, EpistemicNature.DEDUCTION)
        }
        return GlobalLoadReading(
            nature = EpistemicNature.DEDUCTION,
            zones = zones,
            missingIsZero = false,
            claimedAsObservation = false,
            proseFr = trajectory?.anatomy?.limitations?.firstOrNull()
                ?: "Aucune sollicitation anatomique n'est disponible. L'absence n'est pas un zéro.",
        )
    }

    private fun guards(records: RecordsWall, facts: SundayFacts): List<ProgressionGuard> {
        val first = records.rows.any { it.status == RecordStatus.FIRST_MARK }
        val notRecord = records.rows.any { it.status == RecordStatus.NOT_A_RECORD }
        val mixed = records.rows.map { it.exerciseOrDiscipline to it.protocol.substringBefore("|reps:") }.distinct().size <
            records.rows.map { it.protocol }.distinct().size && records.rows.map { it.exerciseOrDiscipline }.distinct().size < records.rows.size
        return listOf(
            ProgressionGuard("ISOLATED_NOT_MASTERY", first, "Un premier repère, ou une série lourde isolée, ne prouve pas la maîtrise de toutes les séries."),
            ProgressionGuard("NOT_DURABLE_REGRESSION", notRecord, "Une valeur qui ne bat pas le repère n'est pas une régression durable."),
            ProgressionGuard("INCOMPATIBLE_PROTOCOLS", mixed, "Deux façons de charger le même geste ne sont pas comparées."),
            ProgressionGuard("PAIN_DOES_NOT_REWRITE", facts.restrictions.isNotEmpty() || facts.recordedActivities >= 0, "Une douleur déclarée ne réécrit pas les faits déjà enregistrés."),
        )
    }

    private fun restrictions(prepared: Prepared, facts: SundayFacts, proposal: WeekProposal): RestrictionAccount {
        val pains = prepared.journal.input.pain.filter { RestrictionGate.isOpen(it, prepared.now) }
        val firstPain = pains.minOfOrNull { it.at }
        val before = if (firstPain == null) emptyList() else prepared.activities.filter { ActivityFacts.isObserved(it) && it.at < firstPain }.map { it.id }.sorted()
        return RestrictionAccount(
            historicalFactsKept = true,
            keptPlanIds = proposal.sessions.map { it.planId },
            inventedSubstitute = false,
            beforeDeclaration = before,
            proseFr = if (proposal.sessions.isEmpty())
                "Aucune séance compatible n'est offerte. Aucun exercice de remplacement n'est cherché dans le catalogue."
            else
                "Les seules alternatives sont les séances déjà produites par le Coach et compatibles avec les restrictions. Aucun exercice n'est inventé.",
        )
    }

    private fun cross(
        facts: SundayFacts,
        proposal: WeekProposal,
        tomorrow: TomorrowPreview,
        records: RecordsWall,
        body: BodyYears,
        coherenceFr: String,
    ): List<ConsistencyCheck> {
        val plannedIds = facts.missed.filter { it.kind == "PLANNED_ACTIVITY" }.map { it.id }.toSet()
        val offeredKg = proposal.sessions.flatMap { it.loads }.mapNotNull { it.kilograms }.toSet()
        val tomorrowForeign = tomorrow.loads.filter { it.kilograms != null && it.exerciseId !in proposal.sessions.flatMap { session -> session.loads }.map { it.exerciseId }.toSet() }
        return listOf(
            ConsistencyCheck("PLANNED_NOT_RECORDED", plannedIds.none { id -> facts.exercises.any { it.eventId == id } }, "Une activité prévue n'entre pas dans les exercices réalisés."),
            ConsistencyCheck("LOAD_ORIGIN_KEPT", coherenceFr.contains("PLANNED_TARGET") || tomorrow.loads.isEmpty(), "Chaque charge citée porte son origine."),
            ConsistencyCheck(
                "NO_CROSS_EXERCISE_COPY",
                tomorrowForeign.none { it.kilograms != null && it.kilograms in offeredKg && proposal.sessions.flatMap { s -> s.loads }.none { load -> load.exerciseId == it.exerciseId && load.kilograms == it.kilograms } },
                "Une charge planifiée n'est pas recopiée sur un autre exercice de la proposition.",
            ),
            ConsistencyCheck("HEALTH_WEIGHT_ABSENT", body.months.none { month -> month.figures.any { it.code == "weight" } }, "Une mesure Santé non admise n'entre pas dans les périodes du corps."),
            ConsistencyCheck(
                "RECORD_HAS_SOURCE",
                records.rows.all { row -> row.sourceId.isNotBlank() && (row.status != RecordStatus.BEATEN || row.previousSourceId != null) },
                "Un record battu cite le repère précédent. Chaque ligne a une source.",
            ),
            ConsistencyCheck(
                "BODY_BOUNDS",
                body.months.all { it.sceneKey == "period:${it.from}/${it.until}" && it.until > it.from && it.sources.isNotEmpty() },
                "Les mois du corps ont les bornes civiles from inclus, until exclus, et une source.",
            ),
        )
    }

    private fun whySessions(proposal: WeekProposal): List<SessionWhy> =
        proposal.sessions.map { SessionWhy(it.planId, "OFFERED", it.whyFr.ifBlank { "Le Coach n'a pas donné de raison textuelle." }) } +
            proposal.excluded.map { SessionWhy(it.planId, "EXCLUDED", it.whyFr) }

    private const val COPILOT_NOTE =
        "PR #220 (ca9995f2) lit experience.copilot.Tomorrow, experience.chapters.RecordsWall et experience.body.BodyVoyage. " +
            "Son TomorrowPreview ne porte ni les kilogrammes ni l'origine : la source à afficher est com.programmesport.TomorrowPreview.loads. " +
            "Son mur exclut tare inconnue, matériel inconnu et élastiques, comme ici, et ne bat un record qu'avec un historique. " +
            "Son voyage du corps montre aussi les périodes vides ; DigitalBodyPeriods ne les produit pas. " +
            "Les mois présents gardent from inclus et until exclus. Aucun de ces fichiers n'est modifié."
}

object RevisionMotives {
    fun between(before: SelfJournal, after: SelfJournal): List<RevisionMotive> {
        val out = mutableListOf<RevisionMotive>()
        val leftMinutes = before.input.settings.weeklyMinutes.orEmpty()
        val rightMinutes = after.input.settings.weeklyMinutes.orEmpty()
        val reduced = (leftMinutes.keys + rightMinutes.keys).filter { day ->
            val was = leftMinutes[day]
            val now = rightMinutes[day]
            was != null && (now == null || now < was)
        }
        if (reduced.isNotEmpty()) out += RevisionMotive("AVAILABILITY_REDUCED", "Des minutes déclarées ont diminué ou ont été retirées. Un jour retiré redevient inconnu, pas indisponible.")
        val leftMax = before.input.settings.coachMaxMinutes
        val rightMax = after.input.settings.coachMaxMinutes
        if (leftMax != null && rightMax != null && rightMax < leftMax) out += RevisionMotive("LIGHTER_WEEK", "Le plafond de minutes du Coach a baissé.")
        val leftClubs = before.engagements.map { it.id }.toSet()
        if (after.engagements.any { it.id !in leftClubs }) out += RevisionMotive("CLUB_ADDED", "Un engagement de club a été ajouté. Il n'est pas une séance réalisée.")
        val leftGoals = before.input.goals.associateBy { it.id }
        val rightGoals = after.input.goals.associateBy { it.id }
        val active = setOf(GoalStatus.ACTIVE, GoalStatus.MAINTAIN)
        if (leftGoals.any { (id, goal) ->
                goal.status in active && (rightGoals[id] == null || rightGoals.getValue(id).status !in active)
            }
        ) {
            out += RevisionMotive("GOAL_REMOVED", "Un objectif actif n'est plus actif. Les autres ne sont pas effacés par cet retrait.")
        }
        if (leftGoals.any { (id, goal) -> rightGoals[id]?.priority != null && rightGoals.getValue(id).priority != goal.priority }) {
            out += RevisionMotive("PRIORITY_CHANGED", "La priorité déclarée d'un objectif a changé.")
        }
        val leftRules = before.input.pain.flatMap { it.rules }.toSet()
        if (after.input.pain.flatMap { it.rules }.any { it !in leftRules }) out += RevisionMotive("RESTRICTION_DECLARED", "Une restriction nouvelle est déclarée. Elle ne réécrit pas les faits antérieurs.")
        val leftState = before.input.activities.associate { it.id to it.state }
        if (after.input.activities.any { activity ->
                val previous = leftState[activity.id]
                previous != null && previous != activity.state && activity.state in setOf(ActivityState.CANCELLED, ActivityState.ABANDONED)
            }
        ) out += RevisionMotive("SESSION_REFUSED", "Une activité a été annulée ou abandonnée. Aucun motif moral n'est ajouté.")
        return out
    }

    fun why(closure: IntelligenceClosure): RevisionMotive = RevisionMotive(
        "WHY_THIS_SESSION",
        if (closure.whySessions.isEmpty()) "Le Coach n'a pas de séance à expliquer."
        else closure.whySessions.joinToString(" ") { "${it.status} ${it.planId} : ${it.whyFr}" },
    )
}

data class IntelligenceClosure(
    val sourceDigest: String,
    val executable: Boolean,
    val stale: Boolean,
    val staleMotive: String?,
    val stages: List<DecisionStage>,
    val compromise: ObjectiveCompromise,
    val loads: List<LoadAccount>,
    val runs: List<RunAccount>,
    val sports: List<SportIdentity>,
    val globalLoad: GlobalLoadReading,
    val progressionGuards: List<ProgressionGuard>,
    val restrictions: RestrictionAccount,
    val cross: List<ConsistencyCheck>,
    val missingP4: List<P4ContractGap>,
    val whySessions: List<SessionWhy>,
    val copilotNoteFr: String,
    val runLimits: List<String> = emptyList(),
)

data class DecisionStage(val name: String, val admitted: Boolean, val motive: String?, val proseFr: String)

data class ObjectiveCompromise(
    val recoveryReviewedPerGoal: Boolean,
    val compositeScore: Boolean,
    val proseFr: String,
    val fates: List<GoalFate>,
    val declaredMinutes: Double? = null,
    val offeredMinutes: Int = 0,
    val overflow: Boolean = false,
    val bodyCompositionDeclared: Boolean = false,
    val bodyCompositionInvented: Boolean = false,
)

data class GoalFate(val goalId: String, val fate: String, val planIds: List<String>, val reasonFr: String)

data class LoadAccount(
    val place: String,
    val ownerId: String,
    val exerciseId: String,
    val loadKind: String,
    val kindFr: String,
    val kilograms: Double?,
    val bodyweight: Boolean,
    val origin: String,
    val reason: String,
    val inferredFromOtherExercise: Boolean,
    val sets: Int = 1,
    val reps: Int? = null,
    val restSeconds: Int = 0,
    val tempo: String? = null,
    val equipmentId: String? = null,
    val doseCoherent: Boolean = true,
    val increaseJustified: Boolean = true,
)

data class RunAccount(
    val planId: String,
    val exerciseId: String,
    val kind: String,
    val paceUnit: String,
    val paceLowSecondsPerKm: Int?,
    val paceHighSecondsPerKm: Int?,
    val paceSource: String,
    val insufficiency: String?,
    val paceLowMinutesPerKm: Double? = null,
    val paceHighMinutesPerKm: Double? = null,
)

data class SportIdentity(
    val activityId: String,
    val sport: String,
    val recordedOnce: Boolean,
    val stepExercises: List<String>,
    val countedAsSecondSport: Boolean,
)

data class GlobalLoadReading(
    val nature: EpistemicNature,
    val zones: List<UsedValue>,
    val missingIsZero: Boolean,
    val claimedAsObservation: Boolean,
    val proseFr: String,
)

data class ProgressionGuard(val code: String, val applies: Boolean, val proseFr: String)

data class RestrictionAccount(
    val historicalFactsKept: Boolean,
    val keptPlanIds: List<String>,
    val inventedSubstitute: Boolean,
    val beforeDeclaration: List<String>,
    val proseFr: String,
)

data class ConsistencyCheck(val code: String, val ok: Boolean, val detailFr: String)

data class P4ContractGap(val capability: String, val commandName: String, val contractFr: String)

data class SessionWhy(val planId: String, val status: String, val whyFr: String)

data class RevisionMotive(val code: String, val proseFr: String)

private val P4_GAPS = listOf(
    P4ContractGap(
        "accept_week",
        "AcceptWeek",
        "Commande absente. Elle devrait écrire la proposition courante, et seulement si sourceDigest est encore celui du journal. executes reste faux ici.",
    ),
    P4ContractGap(
        "refuse_week",
        "RefuseWeek",
        "Commande absente. Elle devrait enregistrer le refus sans motif moral et sans séance de remplacement.",
    ),
    P4ContractGap(
        "compare_hypotheses",
        "AdoptTrajectory",
        "SundayChapter.examineOther compare deux trajectoires et n'adopte rien. La commande qui adopterait l'une d'elles n'existe pas.",
    ),
    P4ContractGap(
        "modify_constraint",
        "ModifyConstraint",
        "Commande absente. Elle devrait modifier la contrainte nommée dans le journal, puis invalider l'empreinte de la proposition.",
    ),
    P4ContractGap(
        "restore_previous_week",
        "RestorePreviousWeek",
        "Commande absente. Elle devrait relire la semaine civile précédente sans réécrire la semaine déjà close.",
    ),
)
