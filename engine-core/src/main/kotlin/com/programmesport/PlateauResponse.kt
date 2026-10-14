package com.programmesport

/**
 * Réponse au plateau de force (famille 3, P2) — DEUX décisions distinctes, jamais confondues :
 *
 * 1. Le DÉCHARGEMENT (deload) : une baisse VOLONTAIRE et TEMPORAIRE de la charge de travail,
 *    décidée par le moteur sur des FAITS comparables répétés — jamais sur une humeur ni une
 *    séance isolée. Il est proposé, pas imposé : le sportif garde la main (aucune semaine
 *    forcée, aucune dette créée).
 *
 * 2. La SUBSTITUTION D'EXERCICE : remplacer un exercice dont une zone anatomique est douloureuse
 *    par un exercice DIRECT pour la même qualité, SANS zone douloureuse overlappante, en
 *    respectant le matériel confirmé. La substitution est un fait de prescription dit
 *    explicitement (« remplacé au nom de la douleur sur X »), jamais un échange silencieux.
 *
 * Loi du domaine : une douleur active ne devient JAMAIS un déchargement déguisé, et un plateau
 * ne devient JAMAIS une substitution. Chaque décision porte sa cause, ses nombres et ses
 * preuves datées.
 */
object PlateauResponse {

    data class Deload(
        /** Charge proposée = pourcentage de la charge cible actuelle (toujours < 100). */
        val percent: Int,
        /** Nombre d'expositions comparables sans progrès qui justifient la baisse. */
        val flatExposures: Int,
        /** Identifiants des activités témoins (comparables, sans progrès). */
        val evidence: List<String>,
        /** Cause dite, vérifiable, sans affirmation médicale. */
        val reason: String,
    )

    data class Substitution(
        val fromExercise: String,
        val toExercise: String,
        /** Zones douloureuses qui causent le remplacement (preuve datée côté douleur). */
        val painZones: Set<String>,
        /** La charge conservée est-elle comparable (même type de charge) ou à reconstruire. */
        val loadComparable: Boolean,
        val reason: String,
    )

    private const val DAY = 86400000L

    /**
     * Déchargement sur plateau : uniquement des FAITS COMPARABLES — même exercice, même
     * prescription (séries/répétitions/repos/RIR), technique confirmée, contexte normal,
     * et surtout SANS DOULEUR ACTIVE causale (une douleur est une restriction, pas un
     * plateau ; elle relève de la substitution ou du refus, jamais du déchargement).
     *
     * Règles prudentes explicites (heuristiques du domaine, dites comme telles) :
     * - au moins 4 expositions comparables sans progrès (une réussite = cible tenue avec
     *   la marge prévue) sur les 6 dernières ;
     * - plateau installé depuis au moins 14 jours (la date = premier fait du plateau,
     *   sémantique Work O) ;
     * - baisse de 10 % de la charge (palier du déchargement), répétitions et repos conservés ;
     * - PROPOSÉ, jamais appliqué : le sportif reprend la progression sur la base des
     *   nouvelles expositions après le déchargement.
     */
    fun deload(
        pack: Pack,
        step: Step,
        history: List<Activity>,
        pain: List<Pain>,
        now: Long,
    ): Deload? {
        val exercise = pack.exercises.firstOrNull { it.id == step.exercise } ?: return null
        val activePain = pain.filter {
            it.status != "resolved" && (it.until == null || it.until!! > now)
        }
        // Une douleur active sur les zones de l'exercice n'est PAS un plateau : refus de
        // décharger « au nom » d'une douleur (restriction ≠ déchargement).
        val causalPain = activePain.filter { p ->
            ("zone" in p.rules && BodyLocation.affects(p.zone, exercise.zones)) || p.redFlag
        }
        if (causalPain.isNotEmpty()) return null

        val all = ExerciseProgress.exposures(history, step.exercise, now)
        if (all.size < 4) return null
        val comparable = all.filter { e ->
            e.usual && e.techniqueKnown && e.target?.let { t ->
                t.exercise == step.exercise && t.block == step.block &&
                    t.sets == step.sets && t.reps == step.reps && t.rir == step.rir
            } == true
        }
        if (comparable.size < 4) return null
        val last6 = comparable.takeLast(6)
        // Réussite d'une exposition : toutes les séries atteignent la cible avec la marge prévue.
        fun succeeded(e: ExerciseExposure): Boolean {
            val reps = step.reps ?: return false
            val rir = step.rir ?: return false
            return e.sets.all { it.reps != null && it.reps!! >= reps && it.rir != null && it.rir!! >= maxOf(2, rir) }
        }
        val flat = last6.filterNot(::succeeded)
        if (flat.size < 4) return null
        // Date du plateau : première exposition sans progrès dans la fenêtre.
        val plateauStart = flat.first().at
        if (now - plateauStart < 14L * DAY) return null
        val percent = 90
        return Deload(
            percent = percent,
            flatExposures = flat.size,
            evidence = flat.map { it.activity },
            reason = "Plateau de force : $percent % de la charge pendant une séance, répétitions et repos conservés, " +
                "puis reprise de la progression sur les nouvelles expositions. Proposition, pas obligation ; " +
                "aucune cause médicale déduite.",
        )
    }

    /**
     * Substitution d'exercice par douleur : l'exercice cible possède une zone douloureuse
     * active ; le remplaçant est DIRECT pour la même qualité (ex. « push »), SANS aucune
     * zone douloureuse overlappante, et compatible avec le matériel CONFIRMÉ du sportif.
     *
     * Jamais de substitution sur red flag (le sportif doit arrêter/consulter, pas remplacer
     * un exercice) ; jamais d'invention de charge (la comparabilité de charge est dite,
     * pas supposée) ; pas de double rang (la substitution ne décharge pas la zone, elle
     * évite seulement la zone douloureuse).
     */
    fun substitution(
        pack: Pack,
        step: Step,
        pain: List<Pain>,
        equipment: List<Equipment>,
        now: Long,
    ): Substitution? {
        val exercise = pack.exercises.firstOrNull { it.id == step.exercise } ?: return null
        val activePain = pain.filter {
            it.status != "resolved" && (it.until == null || it.until!! > now)
        }
        if (activePain.any { it.redFlag }) return null
        val painfulZones = activePain.map { it.zone }.toSet()
        val causal = activePain.filter { p ->
            "zone" in p.rules && BodyLocation.affects(p.zone, exercise.zones)
        }
        if (causal.isEmpty()) return null
        val directQualities = exercise.direct
        if (directQualities.isEmpty()) return null
        val confirmedIds = equipment.filter { it.confirmed }.map { it.id }.toSet()
        val candidates = pack.exercises
            .filter { candidate ->
                candidate.id != exercise.id &&
                    candidate.direct.any { it in directQualities } &&
                    candidate.zones.none { z -> painfulZones.any { p -> BodyLocation.affects(p, setOf(z)) } } &&
                    (candidate.equipment.isEmpty() || candidate.equipment.all { it in confirmedIds })
            }
            .sortedBy { it.id }
        val replacement = candidates.firstOrNull() ?: return null
        val loadComparable = step.load.kind == LoadKind.BODYWEIGHT &&
            replacement.equipment.isEmpty()
        return Substitution(
            fromExercise = exercise.id,
            toExercise = replacement.id,
            painZones = causal.map { it.zone }.toSet(),
            loadComparable = loadComparable,
            reason = "Remplacé au nom de la douleur active sur ${causal.map { it.zone }.sorted().joinToString(", ")} : " +
                "« ${exercise.fr} » laisse place à « ${replacement.fr} », direct pour la même qualité, " +
                "sans zone douloureuse sollicitée. " +
                (if (loadComparable) "Charge comparable à reconstruire prudemment : aucune performance transférée."
                 else "Charge à re-construire à partir des nouvelles expositions : aucune performance transférée.") +
                " Aucune cause médicale déduite.",
        )
    }
}
