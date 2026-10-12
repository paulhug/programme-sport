package com.programmesport

import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset

/**
 * Travail de préhension (qualité `grip`) pour un objectif actif dont la qualité est couverte,
 * **fondé uniquement sur un test standardisé daté** (`hang_max` : suspension maximale, HOLD).
 * Modèle calqué sur [RunningPrograms] : le test standardisé débloque le travail spécifique,
 * son absence est dite, jamais comblée.
 *
 * Règles de vérité (mandat Mistral SPORT §3, contrats PROGRAMS/TRAINING-2027) :
 * - la dose vient **du dernier test standardisé éligible de moins de 28 jours** : séries de
 *   suspension sous-maximales (charge « poids du corps », l'exercice `dead_hang` n'accepte
 *   aucune charge externe), calibrées en pourcentage du temps mesuré, plafonnées ;
 * - **sans test récent : refus avec raison** (« repère à renouveler »), pas de série inventée ;
 * - l'ancien record ne devient jamais une dose (cf. [Recalibration]) ; seule la mesure du jour
 *   compte, et elle est datée dans les raisons ;
 * - restrictions actives (poignet/coude/épaule ou `no_heavy`), red flag, séance en cours,
 *   discipline en pause → blocages explicites ; la barre (matériel `pullbar`) doit être confirmée ;
 * - reprise après interruption : volume plafonné par [CoachRecovery] (70/80/90 %) puis
 *   confirmé par le réalisé ; « aucune séance à rattraper » toujours dit ;
 * - les séries restent **sous-maximales** (marge en réserve) : ce n'est pas un test, et le
 *   résultat d'une séance de travail n'est jamais converti en score de test.
 *
 * Pur : aucune horloge interne (l'instant est reçu), aucun réseau, aucun journal écrit.
 */
object GripPrograms {
    private const val DAY = 86_400_000L

    /** Fenêtre de validité du test de préhension (jours) — comme le spécifique de course (28 j). */
    const val TEST_WINDOW_DAYS = 28

    /** Part du temps de suspension mesuré utilisée pour une série de travail (sous-maximale). */
    const val WORK_PERCENT = 50

    data class Report(
        val goal: Goal?,
        val plan: Plan?,
        val blockers: List<String>,
        val notes: List<String>,
    )

    /**
     * Construit la séance de préhension pour l'objectif actif de qualité `grip` (ou
     * l'objectif d'exercice `dead_hang`). Le test `hang_max` standardisé récent débloque la
     * dose ; sans lui, la séance est refusée avec la raison.
     */
    fun build(pack: Pack, input: Input, tests: List<TestResult>, now: Long, goalId: String? = null): Report {
        val gripTransfers = pack.exercises.filter { (it.transfers["grip"] ?: 0.0) > 0 }.map { it.id }.toSet()
        val goal = when {
            goalId != null -> input.goals.firstOrNull { it.id == goalId && Coach.active(it) }
            else -> input.goals
                .filter { g ->
                    Coach.active(g) && (
                        g.quality == "grip" ||
                            (g.exerciseTarget?.exercise == "dead_hang") ||
                            (g.quality != null && gripTransfers.isNotEmpty() && g.exerciseTarget == null && g.quality == "grip")
                        )
                }
                .sortedWith(compareBy<Goal> { it.priority }.thenBy { it.deadline ?: Long.MAX_VALUE }.thenBy { it.id })
                .firstOrNull()
        }
        val blockers = mutableListOf<String>()
        if (goal == null) {
            blockers += "D\u00e9finissez un objectif actif de pr\u00e9hension (qualit\u00e9 grip ou suspension)."
            return Report(null, null, blockers, emptyList())
        }
        val exercise = pack.exercises.firstOrNull { it.id == "dead_hang" }
        if (exercise == null) {
            blockers += "Aucune fiche d\u2019exercice de suspension dans ce catalogue."
            return Report(goal, null, blockers, emptyList())
        }
        if (input.settings.availability["strength"]?.let { it != "active" } == true)
            blockers += "La musculation est en pause ou indisponible dans vos pr\u00e9f\u00e9rences."
        if (input.live) blockers += "Terminez ou interrompez explicitement la s\u00e9ance en cours avant d\u2019en pr\u00e9parer une autre."
        val activePain = input.pain.filter { it.status != "resolved" && (it.until == null || it.until!! > now) }
        if (activePain.any { it.redFlag }) blockers += "Un signal d\u2019alerte actif interdit toute proposition d\u2019effort."
        if (activePain.any { p ->
                "zone" in p.rules && (BodyLocation.affects(p.zone, exercise.zones)) || "no_heavy" in p.rules
            }
        ) blockers += "Une restriction active concerne le poignet, le coude ou l\u2019\u00e9paule : la suspension n\u2019est pas proposable."
        if (input.equipment.none { it.id == "pullbar" && it.confirmed })
            blockers += "Confirmez une barre de traction dans Exercices \u2192 Mat\u00e9riel : la suspension en exige une."
        if (blockers.isNotEmpty()) return Report(goal, null, blockers.distinct(), emptyList())

        // Dernier test standardisé éligible du protocole hang_max.
        val protocol = pack.tests.firstOrNull { it.id == "hang_max" }
        if (protocol == null) {
            blockers += "Ce catalogue ne d\u00e9finit pas le test de suspension standardis\u00e9."
            return Report(goal, null, blockers, emptyList())
        }
        val reference = tests
            .filter { r ->
                r.protocol == protocol.id && r.version == protocol.version && r.at in 0..now &&
                    BenchmarkReducer.validResult(r) && r.context == "standardized" && r.warmupDone && r.respected &&
                    r.deviations.isEmpty() &&
                    // Alignement sur le validateur canonique (défaut démontré 12/10/2026) :
                    // BenchmarkReducer.validResult accepte attempt=null (test standardisé
                    // sans tentative individuelle) — GripPrograms l'exigeait == r.id et
                    // ignorait donc un test valide. attempt renseigné doit rester == id.
                    (r.attempt == null || r.attempt == r.id) &&
                    r.seconds?.let { it > 0 && it.isFinite() } == true && r.value == r.seconds
            }
            .distinctBy { it.id }
            .maxWithOrNull(compareBy<TestResult> { it.at }.thenBy { it.id })
        val fresh = reference?.let { now - it.at in 0 until TEST_WINDOW_DAYS * DAY }
        if (reference == null || fresh != true) {
            blockers += if (reference == null)
                "Le travail de pr\u00e9hension attend un r\u00e9sultat standardis\u00e9 du test de suspension (hang_max)."
            else
                "Le dernier test de suspension date de plus de $TEST_WINDOW_DAYS jours : un rep\u00e8re r\u00e9cent est n\u00e9cessaire pour prescrire une dose."
            blockers += "Passer le test reste possible ; aucune dose n\u2019est extrapol\u00e9e d\u2019un ancien r\u00e9sultat."
            return Report(goal, null, blockers.distinct(), emptyList())
        }

        val recovery = CoachRecovery.review(pack, input, goal, now)
        val returnPercent = recovery.volumePercent ?: 100

        val id = "custom-grip-${goal.id}"
        val hangSeconds = ((reference.seconds!! * WORK_PERCENT / 100).toInt()).coerceIn(10, 120)
        val sets = when {
            recovery.blocksHardWork -> 2
            else -> 3
        }
        val rest = 90
        val main = Step(
            id = "$id-hang",
            exercise = "dead_hang",
            block = Block.MAIN,
            sets = sets,
            seconds = hangSeconds,
            load = Load(LoadKind.BODYWEIGHT),
            rest = rest,
            instruction = "Se suspendre sans traction active, coudes tendus ; arr\u00eater la s\u00e9rie au temps indiqu\u00e9, jamais au maximum. Une marge doit rester \u00e0 chaque s\u00e9rie.",
            purpose = "S\u00e9ries de suspension sous-maximales fond\u00e9es sur le test standardis\u00e9 du ${dayLabel(reference.at)} ; c\u2019est un travail, pas un test.",
            hard = false,
        )
        val notes = mutableListOf<String>()
        notes += "Dose calcul\u00e9e uniquement depuis le test standardis\u00e9 dat\u00e9 du ${dayLabel(reference.at)} (${"%.0f".format(reference.seconds)} s mesur\u00e9es) : $sets \u00d7 $hangSeconds s, soit ${WORK_PERCENT} % du temps mes\u00e9r\u00e9, s\u00e9ries sous-maximales."
        notes += "La cible de l\u2019objectif ne sert pas \u00e0 inventer une dose actuelle."
        notes += when {
            recovery.blocksHardWork && recovery.volumePercent == null ->
                "${recovery.stage} : s\u00e9ance r\u00e9duite, aucune s\u00e9ance \u00e0 rattraper ; " + recovery.explanation
            recovery.blocksHardWork ->
                "${recovery.stage} : volume plafonn\u00e9 \u00e0 $returnPercent % ($sets s\u00e9ries au lieu de 3) ; aucune s\u00e9ance \u00e0 rattraper."
            else -> "Volume sans r\u00e9duction : aucune interruption d\u00e9tect\u00e9e sur l\u2019objectif ; aucune s\u00e9ance \u00e0 rattraper."
        }
        notes += "Suspension au poids du corps, sans charge ajout\u00e9e ; une s\u00e9rie de travail n\u2019est jamais convertie en score de test."

        val steps = warmup(id) + listOf(main) + cooldown(id)
        val plan = Plan(
            id = id,
            name = "Pr\u00e9hension \u00b7 ${goal.name}",
            sport = "strength",
            steps = steps,
            reasons = notes.distinct(),
            engine = Versions.ENGINE,
            parameters = pack.policy.version,
            pack = pack.version,
        )
        val engine = Engine(pack, Clock.fixed(Instant.ofEpochMilli(now), ZoneOffset.UTC))
        val errors = buildList {
            plan.steps.forEach { s -> addAll(engine.stepSafetyErrors(s, input, false)) }
            addAll(Validator(pack).errors(plan, input.equipment))
        }
        return if (errors.isEmpty()) Report(goal, plan, emptyList(), notes.distinct())
        else Report(goal, null, errors.map { "S\u00e9ance de pr\u00e9hension invalide : $it" }, notes.distinct())
    }

    private fun warmup(id: String) = listOf(
        Step("$id-walk", "walk", Block.WARMUP, 1, seconds = 180, rest = 0,
            instruction = "Marcher tranquillement, sans charge ajout\u00e9e.", purpose = "\u00c9chauffement g\u00e9n\u00e9ral."),
        Step("$id-shoulder", "wall_slide", Block.WARMUP, 1, reps = 8, rest = 15,
            instruction = "Mobiliser les \u00e9paules au mur, lentement, sans forcer.", purpose = "Pr\u00e9parer les \u00e9paules \u00e0 la suspension."),
        Step("$id-wrist", "wrist_rocks", Block.WARMUP, 1, reps = 10, rest = 15,
            instruction = "Mobiliser chaque poignet en rotation douce du poids du corps, sans douleur.", purpose = "Pr\u00e9parer les poignets."),
        Step("$id-scap", "scap_pull", Block.WARMUP, 2, reps = 5, rest = 45,
            instruction = "De la suspension bras tendus, r\u00e9tracter doucement les omoplates puis rel\u00e2cher, sans tirer avec les bras.",
            purpose = "Activer la ceinture scapulaire sous une l\u00e9g\u00e8re charge."),
    )

    private fun cooldown(id: String) = listOf(
        Step("$id-forearm", "wrist_rocks", Block.MOBILITY, 1, reps = 10, rest = 0,
            instruction = "Mobilit\u00e9 douce des poignets, sans \u00e9tirement forc\u00e9.", purpose = "D\u00e9tendre les avant-bras."),
        Step("$id-breathe", "breathing", Block.COOLDOWN, 1, seconds = 120, rest = 0,
            instruction = "Laisser la respiration ralentir naturellement.", purpose = "Terminer calmement la s\u00e9ance."),
    )

    private fun dayLabel(at: Long) = Instant.ofEpochMilli(at).atZone(ZoneOffset.UTC).toLocalDate().toString()
}
