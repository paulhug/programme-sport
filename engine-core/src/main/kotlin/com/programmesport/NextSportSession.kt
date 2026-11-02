package com.programmesport

/**
 * #300 — lot A : « Ma séance suivante, réellement adaptée ».
 *
 * Le moteur sportif propose, à partir du RÉALISÉ canonique et d'une durée DEMANDÉE, la
 * prochaine séance : son contenu réel, sa durée RÉELLE et l'écart honnête quand la durée
 * demandée n'est pas atteignable. Aucune séance n'est écrite, aucune horloge n'est lue :
 * l'instant est fourni par l'appelant.
 *
 * ## Trois durées, jamais confondues
 * - **DEMANDE** : les minutes demandées par la personne ([Proposal.requestedMinutes]) ;
 * - **ESTIMATION** : la durée AFFICHÉE du contenu réel — échauffement, exercices, séries,
 *   repos, transitions et retour au calme ([Durations.estimatedMinutes], calculée par
 *   [PlanDurationPresentation]) ;
 * - **OBSERVÉE** : la durée d'effort MESURÉE de la dernière séance, quand elle est prouvée
 *   ([Durations.observedMinutes]) ; `null` quand elle ne l'est pas — jamais un chiffre deviné.
 *
 * L'estimation brute du moteur ([Coach.estimateMinutes]) reste DISPONIBLE et distincte
 * ([Durations.engineMinutes]) : c'est le référentiel des décisions du moteur (budget
 * insuffisant, composition). Elle n'est jamais présentée comme la durée affichée.
 *
 * ## Ce que le moteur ne fait pas
 * - Il n'ajoute AUCUN exercice pour remplir un quota : la composition de
 *   [SessionOnDemand] ne sert le budget que par des mouvements RÉELS du catalogue, et les
 *   séries restent plafonnées par l'exposition démontrée.
 * - Il n'invente AUCUNE charge : une charge inconnue reste inconnue et dite comme telle.
 * - Il n'invente AUCUNE allure : une course sans référence chiffrée reste sans allure
 *   calculée, et la voie réelle (test ou déclaration) est dite.
 * - Il ne contourne AUCUNE garde : douleur active et matériel indisponible ne sont traitées
 *   que par les gardes existantes de [SessionOnDemand].
 */
object NextSportSession {

    /** Les durées que la personne peut demander. */
    val STANDARD_MINUTES = listOf(30, 45, 60)

    /** Une part de durée RÉELLE, par bloc de la séance. */
    data class BlockShare(val block: Block, val seconds: Int, val minutes: Int)

    /**
     * Les trois durées, lues sans ambiguïté.
     *
     * @param requestedMinutes la DEMANDE de la personne.
     * @param estimatedMinutes la durée AFFICHÉE du contenu réel (travail + séries + repos + installation).
     * @param engineMinutes l'estimation de COMPOSITION du moteur ([Coach.estimateMinutes]) : le
     *   référentiel des décisions (budget insuffisant, composition). Elle ne compte ni
     *   l'installation des exercices ni les transitions : ce n'est pas la durée vécue.
     * @param observedMinutes la durée d'effort MESURÉE de la dernière séance ; `null` si elle n'est pas prouvée.
     */
    data class Durations(
        val requestedMinutes: Int,
        val estimatedMinutes: Int,
        val engineMinutes: Int,
        val observedMinutes: Int?,
    ) {
        /** L'écart durée RÉELLE − demande : négatif quand la séance est plus courte que demandé. */
        val gapMinutes: Int get() = estimatedMinutes - requestedMinutes

        /** L'estimation de composition est-elle différente de la durée affichée ? */
        val engineDiffers: Boolean get() = engineMinutes != estimatedMinutes

        /** La durée observée est-elle prouvée ? */
        val observedKnown: Boolean get() = observedMinutes != null
    }

    /**
     * La suite proposée pour une durée demandée.
     *
     * @param plan le plan RÉEL proposé par [SessionOnDemand] ; `null` quand la demande est refusée.
     * @param durations les trois durées ; `null` quand aucune séance n'a pu être construite.
     * @param blocks la partition RÉELLE de la durée affichée, par bloc.
     * @param blockers les refus, mot pour mot, dans l'ordre du moteur.
     * @param notices les avis du moteur (dont l'écart expliqué), mot pour mot.
     * @param reasons les raisons de la proposition, mot pour mot.
     * @param gapFr l'écart EXPLIQUÉ par le moteur (demande, estimation, cause précise et ce qu'il
     *   faut mesurer) ; `null` quand la durée demandée est tenue.
     * @param refusalReasons les causes TYPÉES des refus ; l'Experience s'y branche, jamais à une phrase.
     * @param noticeReasons les causes TYPÉES des avis.
     */
    data class Proposal(
        val requestedMinutes: Int,
        val kind: SessionKind,
        val plan: Plan?,
        val durations: Durations?,
        val blocks: List<BlockShare>,
        val blockers: List<String>,
        val notices: List<String>,
        val reasons: List<String>,
        /**
         * L'écart entre la DEMANDE et la durée RÉELLE du contenu, dit dans les deux sens.
         *
         * Le moteur compose contre sa propre estimation ([Durations.engineMinutes], sans
         * installation ni transitions) ; la personne, elle, vit la durée AFFICHÉE
         * ([Durations.estimatedMinutes], contenu réel compris). L'écart est donc expliqué à
         * partir de la durée affichée — jamais de l'estimation de composition — et la cause
         * du moteur est reprise telle quelle quand elle s'applique.
         *
         * `null` quand la durée demandée est tenue exactement.
         */
        val gapFr: String?,
        /** La durée RÉELLE − la demande ; `null` sans proposition. */
        val gapMinutes: Int?,
        val refusalReasons: List<SportReasons.Reason>,
        val noticeReasons: List<SportReasons.Reason>,
    ) {
        /** La séance existe et n'est pas refusée. */
        val accepted: Boolean get() = plan != null && blockers.isEmpty()

        /** La durée AFFICHÉE (contenu réel) ; `null` quand rien n'a pu être construit. */
        val displayMinutes: Int? get() = durations?.estimatedMinutes
    }

    /**
     * La suite proposée pour une durée demandée.
     *
     * @param pack le catalogue réel.
     * @param input les faits connus : activités réalisées, objectifs, douleurs, matériel, réglages.
     * @param now l'instant de la proposition (fourni : aucune horloge n'est lue ici).
     * @param requestedMinutes la durée demandée (10..180).
     * @param kind la discipline demandée.
     * @param tests les tests standardisés connus (une référence de course en a besoin).
     * @param observedMinutes la durée OBSERVÉE de la dernière séance ; `null` quand elle n'est pas prouvée.
     * @param sessionEquipment le matériel de la séance courante ; vide = inventaire confirmé permanent.
     */
    fun propose(
        pack: Pack,
        input: Input,
        now: Long,
        requestedMinutes: Int,
        kind: SessionKind = SessionKind.STRENGTH,
        tests: List<TestResult> = emptyList(),
        observedMinutes: Int? = null,
        sessionEquipment: Set<String> = emptySet(),
        focus: SessionFocus? = null,
    ): Proposal {
        val request = SessionOnDemandRequest(
            kind = kind,
            minutes = requestedMinutes,
            bodyweightOnly = false,
            gymSetup = false,
            focus = focus,
            sessionEquipment = sessionEquipment,
            excludedSports = emptySet(),
            at = now,
        )
        val explained = SessionOnDemand.proposeExplained(pack, input, now, request, tests)
        val proposal = explained.proposal
        val plan = proposal.plan?.plan
        val gap = explained.notices.firstOrNull { it.code == SportReasons.Code.CALIBRATION_DURATION_SHORT }
        val durations = plan?.let {
            Durations(
                requestedMinutes = requestedMinutes,
                estimatedMinutes = PlanDurationPresentation.minutes(it),
                engineMinutes = Coach.estimateMinutes(it),
                observedMinutes = observedMinutes,
            )
        }
        return Proposal(
            requestedMinutes = requestedMinutes,
            kind = kind,
            plan = plan,
            durations = durations,
            blocks = plan?.let(::blocksOf).orEmpty(),
            blockers = proposal.blockers,
            notices = proposal.notices,
            reasons = proposal.plan?.reasons.orEmpty(),
            gapFr = durations?.let { gap(it, gap) },
            gapMinutes = durations?.gapMinutes,
            refusalReasons = explained.refusals,
            noticeReasons = explained.notices,
        )
    }

    /**
     * L'écart entre la DEMANDE et la durée RÉELLE du contenu.
     *
     * - **Séance plus courte** : la cause du moteur s'applique telle quelle (pas d'exposition
     *   démontrée, volume plafonné, matériel manquant…) ; seule la durée citée est celle que la
     *   personne va vivre, pas l'estimation de composition.
     * - **Séance plus longue** : la cause du moteur ne s'applique plus (elle expliquait un
     *   raccourcissement) ; l'écart vient du contenu réel — échauffement, installation des
     *   exercices, transitions et retour au calme — et il est dit tel quel. Aucune série n'est
     *   gonflée pour le combler.
     */
    private fun gap(durations: Durations, calibration: SportReasons.Reason?): String? {
        val real = durations.estimatedMinutes
        val asked = durations.requestedMinutes
        if (real == asked) return null
        if (real > asked) {
            return "$asked min demandées · $real min de séance réelle : l'échauffement, l'installation des " +
                "exercices, les transitions et le retour au calme sont compris dans cette durée ; la séance dépasse " +
                "de ${real - asked} min la demande. Aucune série n'est gonflée pour la remplir."
        }
        val cause = calibration?.legacyText?.let { text ->
            // La phrase du moteur est « <demande> min demandées · <estimation> min proposées : <cause>. <mesure> ».
            // Le préfixe est construit par le moteur : on le retire pour ne garder que la cause et la mesure.
            val prefix = "$asked min demandées · ${durations.engineMinutes} min proposées : "
            text.removePrefix(prefix).ifBlank { null }
        }
        val head = "$asked min demandées · $real min de séance réelle"
        return if (cause == null) "$head : les prescriptions sûres du catalogue et tes restrictions actuelles " +
            "plafonnent la séance à cette durée. Le reliquat n'est pas comblé artificiellement."
        else "$head : $cause"
    }

    /**
     * La partition RÉELLE de la durée affichée, par bloc : chaque bloc avec le temps qu'il occupe
     * vraiment (travail + séries + repos + installation). Les blocs sans étape ne sont pas listés.
     */
    fun blocksOf(plan: Plan): List<BlockShare> =
        plan.steps.groupBy { it.block }
            .map { (block, steps) -> block to steps.sumOf { PlanDurationPresentation.stepSeconds(it) } }
            .filter { it.second > 0 }
            .map { (block, seconds) -> BlockShare(block, seconds, (seconds + 30) / 60) }
            .sortedBy { order(it.block) }

    /** L'ordre des blocs dans la séance : échauffement, travail, retour au calme. */
    private fun order(block: Block): Int = when (block) {
        Block.WARMUP -> 0
        Block.MAIN -> 1
        Block.CORE -> 2
        Block.MOBILITY -> 3
        Block.COOLDOWN -> 4
    }

    /**
     * La durée d'effort OBSERVÉE d'une séance close, en minutes ; `null` quand elle n'est pas
     * prouvée (journal ancien sans origine d'horloge). Jamais déduite d'une estimation.
     *
     * Les pauses sont retirées : la durée d'effort n'est pas la durée de présence.
     */
    fun observedMinutes(session: Session): Int? {
        if (session.finished == null) return null
        val timing = session.timing ?: return null
        if (!SessionTime.valid(timing)) return null
        if (timing.issue != null) return null
        val active = timing.byStageMillis.values.sum() - (timing.byStageMillis[Stage.PAUSED] ?: 0L)
        if (active <= 0L) return null
        return ((active + 59_999L) / 60_000L).toInt()
    }

    /**
     * Une dose, lue telle qu'elle a été RÉALISÉE ou telle qu'elle est PROPOSÉE.
     * Un fait absent reste absent : `rir` et `rpe` restent `null` tant qu'ils ne sont pas
     * déclarés — jamais une valeur devinée.
     */
    data class Dose(
        val sets: Int,
        val reps: Int? = null,
        val seconds: Int? = null,
        val distanceM: Double? = null,
        val load: Load = Load(LoadKind.BODYWEIGHT),
        /** La réserve en réserve (RIR) connue ; `null` quand elle n'a pas été déclarée. */
        val rir: Int? = null,
        /** L'effort ressenti (RPE) connu ; `null` quand il n'a pas été déclaré. */
        val rpe: Double? = null,
    )

    /**
     * Ce que la suite change par rapport à ce qui a été RÉELLEMENT fait.
     *
     * @param before la dose réellement réalisée lors de la dernière séance.
     * @param after la dose proposée par la suite.
     * @param engineReasonFr les mots du moteur pour cette étape ([PrescriptionAdjustment.reason]) ;
     *   `null` quand le moteur n'a écrit aucun ajustement — la suite le dit alors par les faits.
     */
    data class Change(
        val exerciseId: String,
        val before: Dose,
        val after: Dose,
        val engineReasonFr: String?,
    )

    /**
     * Ce que la suite change, comparaison lue dans les faits canoniques de la dernière séance.
     *
     * Seules les étapes dont la dose RÉELLEMENT réalisée diffère de la dose proposée sont
     * listées : une étape jamais faite n'est pas « changée » par cette séance, et une étape
     * faite à l'identique ne l'est pas non plus. Une liste vide signifie qu'aucune dose de
     * la suite ne découle de la dernière séance — ce qui est dit tel quel, jamais comblé.
     */
    fun changes(last: Session, next: Plan): List<Change> {
        val realized = last.actual.groupBy { it.exercise }
        return next.steps
            .filter { it.block == Block.MAIN }
            .mapNotNull { step ->
                val done = realized[step.exercise] ?: return@mapNotNull null
                val before = doseOf(done)
                val after = Dose(
                    sets = step.sets, reps = step.reps, seconds = step.seconds, distanceM = step.distanceM,
                    load = step.load, rir = step.rir,
                )
                if (sameDose(before, after)) return@mapNotNull null
                Change(step.exercise, before, after, step.adjustment?.reason)
            }
            .distinctBy { it.exerciseId }
    }

    /** La dose réellement réalisée d'un exercice : le plus petit nombre de répétitions tenu. */
    private fun doseOf(results: List<SetResult>): Dose {
        val reps = results.mapNotNull { it.reps }.minOrNull()
        val seconds = results.mapNotNull { it.seconds }.minOrNull()
        val distance = results.mapNotNull { it.distanceM }.minOrNull()
        val load = results.firstOrNull { it.load.kg != null }?.load
            ?: results.firstOrNull()?.load
            ?: Load(LoadKind.BODYWEIGHT)
        return Dose(
            sets = results.size,
            reps = reps,
            seconds = seconds,
            distanceM = distance,
            load = load,
            rir = results.mapNotNull { it.rir }.minOrNull(),
            rpe = results.mapNotNull { it.rpe }.maxOrNull(),
        )
    }

    /** Deux doses sont identiques quand les séries et la quantité demandée coïncident. */
    private fun sameDose(a: Dose, b: Dose): Boolean =
        a.sets == b.sets && a.reps == b.reps && a.seconds == b.seconds && a.distanceM == b.distanceM

    /**
     * La discipline demandée pour la suite, lue dans la séance qui vient d'être faite.
     * Une séance de course propose une course ; une séance de force propose de la force.
     */
    fun kindOf(session: Session?): SessionKind = when (session?.plan?.sport) {
        "run" -> SessionKind.RUN
        "mobility" -> SessionKind.MOBILITY
        "walk" -> SessionKind.WALK
        "bike" -> SessionKind.BIKE
        "swim" -> SessionKind.SWIM
        "hyrox" -> SessionKind.HYROX
        else -> SessionKind.STRENGTH
    }
}
