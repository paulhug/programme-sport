package com.programmesport

/**
 * FACADE CONSOLIDÉ DU DOMAINE SPORT (préparation à l'intégration Android).
 *
 * Un point d'entrée unique pour l'écran principal du produit : en UN appel,
 * l'application obtient la trajectoire du Coach existant ([Coach.build] —
 * jamais un second Coach, il est délégué tel quel) AUGMENTÉE des capacités
 * 46-54 : séance à la demande (conversation ou requête directe), planning
 * adaptatif (engagements club), batteries d'évaluation, et les blocages des
 * familles (grip, hyrox, course) déjà portés par la trajectoire.
 *
 * Chaque sous-module garde son API pure ; ce facade ne fait qu'ASSEMBLER les
 * appels avec les conventions déjà publiées (contrats SPORT46-54), pour que
 * Codex intègre avec un MINIMUM de réécriture :
 * - une seule méthode `overview(...)` pour l'écran d'accueil sport ;
 * - les requêtes à la demande restent disponibles séparément (elles ont des
 *   paramètres que l'UI peut exposer) ;
 * - aucune donnée n'est inventée, aucune écriture n'est faite : les résultats
 *   sont les rapports purs des moteurs sous-jacents.
 */
object SportDirector {

    /** Vue d'ensemble du domaine sport pour un instant donné. */
    data class SportOverview(
        /** Trajectoire du Coach existant : sessions, candidats, qualités, exclusions, notices. */
        val trajectory: CoachTrajectory,
        /** Planning adaptatif (occurrences d'engagements, propositions complémentaires, écarts expliqués). */
        val planning: SportPlanner.Plan?,
        /** Séance à la demande par défaut (proposition du jour, calculée comme la conversation le ferait). */
        val onDemand: SessionOnDemandProposal?,
        /** Raisons du facade : ce qui a été assemblé, ce qui a été écarté, et pourquoi. */
        val notes: List<String>,
    )

    /**
     * Vue d'ensemble consolidée. Les paramètres optionnels suivent les
     * conventions des contrats 46-54 ; `null`/vide = la capacité n'est pas
     * demandée et n'est pas calculée (aucun coût inutile).
     *
     * @param engagements engagements club (Sport 53) ; vide = pas de planning.
     * @param onDemandRequest requête de séance à la demande (Sport 46-49B) ;
     *        null = aucune séance à la demande dans cette vue.
     * @param battery batterie d'évaluation (Sport 54) ; null = pas de batterie.
     * @param batteryResults résultats déjà enregistrés pour la batterie.
     */
    fun overview(
        pack: Pack,
        input: Input,
        tests: List<TestResult>,
        now: Long,
        withoutEquipment: Boolean = false,
        declaredRides: List<BikeReferences.DeclaredRide> = emptyList(),
        engagements: List<SportEngagement> = emptyList(),
        onDemandRequest: SessionOnDemandRequest? = null,
        battery: AssessmentBattery? = null,
        batteryResults: List<BatteryResult> = emptyList(),
        horizonDays: Int = 7,
        /**
         * P2, facultatif. Non null = budget explicite (laboratoire, contre-épreuve), prioritaire
         * sur les réglages. null = lire [Settings.weeklyMinutes] : carte déclarée et valide,
         * sinon null (appel historique). Le jour civil reste celui de [Settings.timeZoneId].
         */
        weeklyAvailability: StructuredAvailability.WeeklyAvailability? = null,
        plannedActivities: List<Activity> = emptyList(),
    ): SportOverview {
        val notes = mutableListOf<String>()
        val declared = weeklyAvailability ?: WeeklyBudgets.availability(input.settings)

        // 1. Trajectoire du Coach existant — déléguée telle quelle, aucune
        //    seconde vérité, aucune refonte.
        val trajectory = Coach.build(pack, input, tests, now, withoutEquipment, declaredRides)

        // 2. Planning adaptatif : seulement si des engagements existent (sinon
        //    aucune occurrence à calculer — la trajectoire suffit).
        val planning = if (engagements.isNotEmpty() || plannedActivities.any { it.state==ActivityState.PLANNED }) {
            try {
                SportPlanner.plan(pack, input, engagements, now, horizonDays, declared, plannedActivities=plannedActivities)
            } catch (e: IllegalArgumentException) {
                notes += "Planning non calculé : ${e.message}"
                null
            }
        } else {
            null
        }
        if (engagements.isEmpty() && plannedActivities.none { it.state==ActivityState.PLANNED }) notes += "Aucun engagement déclaré : le planning adaptatif n'est pas calculé (la trajectoire du Coach couvre les propositions)."

        // 3. Séance à la demande : la requête explicite de l'UI, calculée par le
        //    moteur unique déjà publié (aucune recomposition).
        val onDemand = onDemandRequest?.let { request ->
            SessionOnDemand.propose(pack, input, now, request, tests)
        }

        // 4. Batterie : le rapport complet (procédure + bilan) est calculé
        //    séparément par AssessmentBatteryEngine.build — inclus dans les
        //    notes pour l'écran d'accueil si une batterie est en cours.
        if (battery != null) {
            val batteryReport = AssessmentBatteryEngine.build(pack, input, tests, battery, batteryResults, now)
            notes += batteryReport.overall
            batteryReport.stages.forEach { stage ->
                stage.blockers.forEach { notes += "Épreuve ${stage.protocol.name} : $it" }
            }
        }

        return SportOverview(trajectory, planning, onDemand, notes.distinct())
    }

    /**
     * Raccourci conversation : un tour de conversation à la demande
     * (Sport 45-49B), délégué tel quel — pour que l'UI n'ait qu'UN import.
     */
    fun conversationTurn(
        pack: Pack,
        input: Input,
        now: Long,
        state: OnDemandConversationState,
        text: String,
        settingsBudget: Int? = input.settings.coachMaxMinutes,
        tests: List<TestResult> = emptyList(),
    ): Pair<OnDemandConversationState, OnDemandConversationTurn> =
        SessionOnDemandConversation.turn(pack, input, now, state, text, settingsBudget, tests)
}
