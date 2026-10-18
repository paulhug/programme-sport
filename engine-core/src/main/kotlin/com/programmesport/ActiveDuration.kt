package com.programmesport

/**
 * SPORT 50 — DURÉE ACTIVE, PAUSES ET PROGRESSION MULTISPORT RÉELLE.
 *
 * Problème (contrat Work OUTDOOR-JOURNAL-WORK-20261018) : la durée totale entre
 * départ et arrêt peut inclure des pauses ; les intervalles GPS de déplacement ne
 * prouvent pas une durée d'effort continue. Pour éviter les résultats fictifs,
 * certaines sorties avec pause restaient exclues des références automatiques.
 *
 * Ce module distingue EXPLICITEMENT, par sortie :
 * - le temps ÉCOULÉ départ→arrêt ([Activity.duration], inchangé) ;
 * - la durée d'EFFORT effectivement mesurée ([Activity.activeDuration], pauses
 *   exclues, fournie par la source — GPS de déplacement ou temps réel) ;
 * - les PAUSES VOLONTAIRES déclarées ([EffortContinuity.PAUSES_DECLARED]) ;
 * - les PÉRIODES SANS DONNÉES ([EffortContinuity.DATA_GAPS]) — aucun effort
 *   continu ne peut y être conclu ;
 * - l'EFFORT CONTINU DÉMONTRÉ, seulement quand la conclusion est justifiée ;
 * - l'ADMISSIBILITÉ de la sortie comme référence sportive, par discipline.
 *
 * Règles par discipline (honnêtes, jamais une invention) :
 * - RUN (course) : une référence de course continue exige un effort continu.
 *   - CONTINUOUS + durée active mesurée → admissible sur la durée ACTIVE ;
 *   - PAUSES_DECLARED + durée active mesurée → la sortie reste une référence de
 *     VOLUME D'EFFORT (durée active), mais PAS une course continue démontrée —
 *     l'allure se calcule sur la durée active, la continuité est dite non prouvée ;
 *   - PAUSES_DECLARED sans durée active → INADMISSIBLE en référence d'allure ou
 *     de continuité (le temps écoulé gonflé par les pauses ne prouve rien) ;
 *   - DATA_GAPS → inadmissible : aucune conclusion d'effort continu possible ;
 *   - PAR_DEFAULT (non documenté, historique) : durée écoulée = admissible comme
 *     avant — rétrocompatibilité exacte des comportements 46-49B.
 * - WALK / RUCK : la marche tolère les pauses par nature (randonnée) : la durée
 *   active mesurée prime ; sans elle, la durée écoulée reste admissible pour le
 *   VOLUME (une marche avec pauses reste une sortie réelle), mais la continuité
 *   n'est pas prétendue ; DATA_GAPS → inadmissible.
 * - BIKE : le vélo supporte les arrêts (feux, repos) : mêmes règles que WALK —
 *   durée active prime, durée écoulée admissible en volume, continuité non
 *   prétendue sans attestation ; DATA_GAPS → inadmissible.
 * - SWIM : la natation en piscine se pratique par intervalles naturels : la
 *   durée active mesurée est la référence ; sans elle, la durée écoulée reste
 *   admissible en volume prudent ; DATA_GAPS → inadmissible.
 * - Autres sports documentés : durée active si mesurée, sinon durée écoulée en
 *   volume, continuité jamais prétendue sans attestation.
 *
 * Aucune vitesse, puissance, distance, charge ou performance n'est inventée :
 * une donnée manquante reste manquante, dite comme telle.
 */
object ActiveDuration {

    /** Décision d'admissibilité d'une sortie comme référence. */
    enum class Admissibility {
        /** Référence complète : durée active mesurée, effort continu attesté. */
        ADMITTED_CONTINUOUS,
        /** Référence de volume d'effort : durée active mesurée, continuité non prouvée (dite). */
        ADMITTED_EFFORT_VOLUME,
        /** Référence de volume au temps écoulé (rétrocompatible, continuité non prétendue). */
        ADMITTED_ELAPSED_VOLUME,
        /** Inadmissible : la sortie ne prouve ni allure ni effort continu — exclusion dite. */
        REJECTED,
        ;
    }

    data class Verdict(
        val activityId: String,
        val sport: String,
        /** Temps écoulé départ→arrêt (secondes), tel quel. */
        val elapsedSeconds: Long?,
        /** Durée d'effort mesurée (secondes), pauses exclues — null si non documentée. */
        val activeSeconds: Long?,
        /** Continuité documentée par la source. */
        val continuity: EffortContinuity,
        val admissibility: Admissibility,
        /** Durée ADMISSIBLE pour une référence (volume ou allure) — null si rejet. */
        val admissibleSeconds: Long?,
        /** L'effort continu est-il DÉMONTRÉ (conclusion justifiée uniquement) ? */
        val continuousEffortDemonstrated: Boolean,
        /** Explication honnête de la décision, affichable telle quelle. */
        val reason: String,
    )

    /**
     * Règles par discipline : les sports d'ENDURANCE CONTINUE exigent un effort
     * continu pour une référence d'allure ; les sports à pauses naturelles
     * (marche, vélo, natation) admettent le volume sans prétendre la continuité.
     */
    private val continuousEffortSports = setOf("run")

    /**
     * Évalue une sortie. Pur : aucune écriture, aucune invention — les valeurs
     * manquantes restent manquantes et la raison est dite.
     */
    fun verdict(activity: Activity): Verdict {
        val elapsed = activity.duration?.takeIf { it > 0 }
        val active = activity.activeDuration?.takeIf { it > 0 }
        val continuity = activity.effortContinuity
        val sport = activity.sport
        val continuousSport = sport in continuousEffortSports

        // Incohérence manifeste : la durée active ne peut pas excéder le temps écoulé
        // (tolérance 5 % pour les arrondis de mesure). Une donnée incohérente est
        // rejetée, jamais corrigée silencieusement.
        if (activity.activeDuration?.let { it <= 0 } == true ||
            (elapsed != null && active != null && active > elapsed * 1.05)) {
            return Verdict(
                activity.id, sport, elapsed, active, continuity, Admissibility.REJECTED, null, false,
                "Durée active mesurée ($active s) supérieure au temps écoulé ($elapsed s) : donnée incohérente, la sortie est exclue des références automatiques — à corriger à la source.",
            )
        }

        return when (continuity) {
            EffortContinuity.DATA_GAPS -> Verdict(
                activity.id, sport, elapsed, active, continuity, Admissibility.REJECTED, null, false,
                "Périodes sans données sur cette sortie : aucun effort continu ne peut être conclu. La sortie reste visible dans le journal, exclue des références automatiques.",
            )
            EffortContinuity.CONTINUOUS -> {
                if (active != null) Verdict(
                    activity.id, sport, elapsed, active, continuity,
                    Admissibility.ADMITTED_CONTINUOUS, active, true,
                    "Effort continu attesté par la source avec durée d'effort mesurée ($active s) : référence admissible sur la durée ACTIVE, pauses exclues.",
                )
                else Verdict(
                    activity.id, sport, elapsed, null, continuity,
                    if (elapsed != null) Admissibility.ADMITTED_ELAPSED_VOLUME else Admissibility.REJECTED,
                    elapsed, false,
                    if (elapsed != null)
                        "Effort continu attesté sans durée active mesurée : le temps écoulé ($elapsed s) reste admissible en volume (comportement historique) ; la continuité est attestée par la source."
                    else "Aucune durée documentée : la sortie ne peut pas servir de référence.",
                )
            }
            EffortContinuity.PAUSES_DECLARED -> when {
                active != null -> Verdict(
                    activity.id, sport, elapsed, active, continuity,
                    Admissibility.ADMITTED_EFFORT_VOLUME,
                    active, false,
                    if (continuousSport)
                        "Pauses déclarées avec durée d'effort mesurée ($active s) : le volume d'effort est admissible et l'allure se calcule sur la durée ACTIVE — mais la course N'EST PAS une course continue démontrée."
                    else
                        "Pauses déclarées avec durée d'effort mesurée ($active s) : le volume d'effort est admissible sur la durée ACTIVE ; les pauses sont normales pour $sport, la continuité n'est pas requise ni prétendue.",
                )
                else -> if (continuousSport) Verdict(
                    activity.id, sport, elapsed, null, continuity, Admissibility.REJECTED, null, false,
                    "Pauses déclarées SANS durée d'effort mesurée : le temps écoulé (${elapsed ?: "inconnu"} s) ne prouve ni allure ni effort continu pour la course. La sortie est exclue des références automatiques ; l'enregistrement de la durée d'effort la rendrait admissible.",
                )
                else Verdict(
                    activity.id, sport, elapsed, null, continuity,
                    if (elapsed != null) Admissibility.ADMITTED_ELAPSED_VOLUME else Admissibility.REJECTED,
                    elapsed, false,
                    if (elapsed != null)
                        "Pauses déclarées sans durée d'effort mesurée : le temps écoulé ($elapsed s) reste admissible en VOLUME pour $sport (les pauses y sont naturelles) ; la continuité n'est pas prétendue."
                    else "Aucune durée documentée : la sortie ne peut pas servir de référence.",
                )
            }
            EffortContinuity.PAR_DEFAULT -> Verdict(
                activity.id, sport, elapsed, active, continuity,
                if (elapsed != null || active != null) Admissibility.ADMITTED_ELAPSED_VOLUME else Admissibility.REJECTED,
                active ?: elapsed, false,
                if (elapsed != null || active != null)
                    "Continuité non documentée (comportement historique) : la durée " +
                        (active?.let { "active mesurée ($it s)" } ?: "écoulée (${elapsed}s)") +
                        " est admissible en volume, rétrocompatible avec les références existantes ; la continuité d'effort n'est pas prétendue."
                else "Aucune durée documentée : la sortie ne peut pas servir de référence.",
            )
        }
    }

    /**
     * Durée de référence ADMISSIBLE pour une discipline : la durée active si
     * mesurée, sinon la décision honnête du verdict. Null = inadmissible.
     */
    fun admissibleSeconds(activity: Activity): Long? =
        if (!ActivityFacts.isTrainingInput(activity) || activity.reviewState != ReviewState.VERIFIED || activity.conflicts.isNotEmpty()) null
        else verdict(activity).admissibleSeconds

    /**
     * Une sortie avec pauses PEUT-ELLE compter comme référence de course
     * CONTINUE démontrée ? Seulement avec continuité attestée et durée active
     * mesurée — jamais par défaut, jamais depuis le temps écoulé.
     */
    fun demonstratesContinuousRun(activity: Activity): Boolean =
        activity.sport in continuousEffortSports && ActivityFacts.isCompleted(activity) &&
            admissibleSeconds(activity) != null && verdict(activity).continuousEffortDemonstrated
}
