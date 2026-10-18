package com.programmesport

import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset

/**
 * PREMIÈRE ÉVALUATION SANS HISTORIQUE — réponse au constat Galaxy :
 *
 * « Tractions strictes MAX » est bloqué faute de référence récente ; la largeur de
 * prise demande des centimètres alors que la personne sait seulement que ses mains
 * sont plus écartées que ses épaules.
 *
 * Ce module sépare TROIS niveaux, chacun avec ses conditions propres :
 *
 * 1. [FirstMarkers.build] — PREMIÈRE PRISE DE REPÈRES sous-maximale : toujours
 *    proposable sans aucun historique, sans test récent, sans référence. Une série
 *    ordinaire à marge large (RIR élevé) N'EST PAS un test maximal. La charge y est
 *    INCONNUE tant que rien n'a été réalisé : elle est dite inconnue, avec saisie
 *    possible de la charge réellement utilisée — jamais remplacée par 0 kg ni par
 *    une estimation présentée comme mesurée.
 * 2. [StrictTestGate.review] — TEST STRICT STANDARDISÉ : le protocole du pack
 *    (pullup_max) reste la référence de comparabilité ; ses conditions sont celles
 *    du pack, inchangées.
 * 3. Le test MAXIMAL reste gouverné par [BenchmarkEngine] : aucune dérogation ici.
 *    L'absence de test de moins de 7 jours ne crée AUCUNE impasse circulaire — la
 *    prise de repères reste proposée et explique la prochaine étape.
 *
 * La prise accepte des CATÉGORIES SIMPLES : rapprochée, largeur d'épaules, plus
 * large ; les centimètres restent FACULTATIFS (dits comme complément, jamais requis).
 * La technique réellement déclarée est conservée ; aucune répétition n'est inventée.
 *
 * Pur : aucune horloge interne, aucun journal écrit, aucune persistance.
 */
object FirstAssessment {

    private const val DAY = 86_400_000L

    /** Catégories de prise simples — ce que la personne sait réellement dire. */
    enum class GripCategory(val label: String) {
        NARROW("prise rapprochée"),
        SHOULDER("largeur d'épaules"),
        WIDER("plus large que les épaules"),
        ;
    }

    /**
     * Largeur de prise typée : une catégorie SUFFIT ; les centimètres sont un
     * complément facultatif. Rien n'est exigé, rien n'est converti en devinette.
     */
    data class GripWidth(
        val category: GripCategory,
        val cm: Double? = null,
    ) {
        fun described(): String =
            if (cm != null) "${category.label} (${number(cm)} cm déclarés)" else category.label
    }

    /** Technique réellement déclarée — jamais supposée. */
    data class DeclaredTechnique(
        val strict: Boolean,
        val kipping: Boolean = false,
        val note: String? = null,
    ) {
        fun described(): String = buildList {
            add(if (strict) "stricte" else if (kipping) "avec élan" else "non stricte déclarée")
            if (kipping) add("balancement employé")
            note?.let { add(it) }
        }.joinToString(", ")
    }

    data class Report(
        val plan: Plan?,
        val blockers: List<String>,
        val notes: List<String>,
    ) {
        fun nextStep(): String? = notes.firstOrNull { it.startsWith("Prochaine étape") }
    }

    /**
     * Première prise de repères sur tractions, SANS aucun historique exigé :
     * échauffement scapulaire, séries sous-maximales à RIR large, arrêt au premier
     * changement technique. Ce n'est PAS un test maximal : aucune répétition n'y est
     * convertie en score, et le plan le dit explicitement.
     *
     * [grip] : la prise réellement déclarée (catégorie simple suffit).
     * [technique] : la technique réellement déclarée.
     */
    fun build(
        pack: Pack,
        input: Input,
        now: Long,
        grip: GripWidth,
        technique: DeclaredTechnique,
        goalId: String? = null,
    ): Report {
        val blockers = mutableListOf<String>()
        val exercise = pack.exercises.firstOrNull { it.id == "pullup" }
        if (exercise == null) {
            blockers += "Aucune fiche de tractions dans ce catalogue."
            return Report(null, blockers, emptyList())
        }
        if (input.equipment.none { it.id == "pullbar" && it.confirmed })
            blockers += "Confirmez une barre de traction dans le matériel : la prise de repères en exige une."
        if (input.live) blockers += "Terminez ou interrompez la séance en cours avant une prise de repères."
        val activePain = input.pain.filter { it.status != "resolved" && (it.until == null || it.until!! > now) }
        if (activePain.any { it.redFlag })
            blockers += "Signal d'alerte actif : aucune prise de repères n'est proposée. Consultez un professionnel de santé."
        if (activePain.any { p -> "zone" in p.rules && BodyLocation.affects(p.zone, exercise.zones) })
            blockers += "Une douleur active couvre les épaules, coudes ou poignets : la prise de repères est reportée, pas contournée."
        if (input.settings.availability["strength"]?.let { it != "active" } == true)
            blockers += "La musculation est en pause dans vos préférences."
        if (blockers.isNotEmpty()) return Report(null, blockers.distinct(), emptyList())

        val id = "first-markers-pullup"
        val gripText = "Prise : ${grip.described()}."
        val techniqueText = "Technique prévue : ${technique.described()}."
        val hardNote = "Ce n'est pas un test maximal : arrêtez chaque série dès que la technique change, " +
            "aucun échec n'est recherché, et le résultat ne sera jamais converti en score de test."
        val loadUnknown = "Charge : poids du corps — aucune charge additionnelle présumée. " +
            "Si vous ajoutez un lest, saisissez la charge réellement utilisée ; elle reste inconnue tant que rien n'est réalisé."

        val warmup = listOf(
            Step("$id-walk", "walk", Block.WARMUP, 1, seconds = 180, rest = 0,
                instruction = "Marcher tranquillement pour élever la température, sans charge.",
                purpose = "Échauffement général prudent."),
            Step("$id-shoulder", "wall_slide", Block.WARMUP, 1, reps = 8, rest = 15,
                instruction = "Mobiliser les épaules au mur, lentement, sans forcer.",
                purpose = "Préparer les épaules à la suspension."),
            Step("$id-scap", "scap_pull", Block.WARMUP, 2, reps = 5, rest = 45,
                instruction = "Depuis la suspension bras tendus, rétracter doucement les omoplates puis relâcher, sans tirer. $gripText",
                purpose = "Activer la ceinture scapulaire à charge minimale."),
        )
        // Séries de repérage : dose prudente du catalogue, marge large, RIR explicite.
        // Aucune tentative de MAX : la personne construit une référence MAIN réelle
        // qui, une fois validée, débloque les étapes difficiles selon les lois du Lab.
        val main = Step(
            "$id-pullup", "pullup", Block.MAIN, 2, reps = 2, rest = 120,
            load = Load(LoadKind.BODYWEIGHT),
            rir = 3,
            instruction = "Traction $gripText $techniqueText Départ bras tendus, épaules contrôlées ; monter le menton au-dessus de la barre puis redescendre sous contrôle. Pour une répétition stricte : sans élan ni balancement. Ne validez pas une répétition incomplète. $hardNote $loadUnknown",
            purpose = "Première prise de repères sous-maximale : construire une référence réelle, pas mesurer un maximum.",
        )
        val cooldown = listOf(
            Step("$id-hang", "dead_hang", Block.MOBILITY, 1, seconds = 20, rest = 0,
                instruction = "Suspension courte bras tendus, sans recherche de temps maximal.",
                purpose = "Détendre les épaules après le repérage."),
            Step("$id-breathe", "breathing", Block.COOLDOWN, 1, seconds = 120, rest = 0,
                instruction = "Laisser la respiration ralentir naturellement.",
                purpose = "Terminer calmement."),
        )
        val plan = Plan(
            id = id,
            name = "Tractions · première prise de repères",
            sport = "strength",
            steps = warmup + listOf(main) + cooldown,
            reasons = listOf(
                "Première évaluation prudente : aucune donnée initiale inventée, aucune performance supposée.",
                gripText,
                techniqueText,
                hardNote,
                loadUnknown,
                "Prochaine étape : le bilan indique si ce repère est retenu. La préparation du test reste soumise à ses conditions de sécurité.",
            ).distinct(),
        )

        val engine = Engine(pack, Clock.fixed(Instant.ofEpochMilli(now), ZoneOffset.UTC))
        val errors = buildList {
            plan.steps.forEach { s -> addAll(engine.stepSafetyErrors(s, input, calibration = true)) }
            addAll(Validator(pack).errors(plan, input.equipment))
        }
        val notes = listOf(
            "Prise de repères proposée sans historique : la force actuelle est INCONNUE et le reste — aucune valeur n'est inventée.",
            "La largeur de prise est ${grip.described()} : la catégorie suffit, les centimètres sont facultatifs.",
            "Technique conservée telle que déclarée : ${technique.described()} — la comparabilité future exige de garder la même prise et la même technique.",
            "L'absence de test récent n'est pas une impasse : cette prise de repères est la première marche ; le test standardisé viendra ensuite, le maximal seulement quand ses conditions de sécurité seront réunies.",
        )
        return if (errors.isEmpty()) Report(plan, emptyList(), notes)
        else Report(null, errors.map { "Prise de repères invalide : $it" }, notes)
    }

    /**
     * Test strict standardisé (niveau 2) : le protocole du pack reste la référence.
     * Sans référence sous-maximale récente (exposition MAIN de moins de 7 jours sur
     * le mouvement), le test n'est PAS proposé — mais la réponse explique la marche
     * suivante au lieu de boucler : c'est la prise de repères (niveau 1) qui ouvre.
     * Aucune condition du pack n'est affaiblie pour faire passer une recette.
     */
    object StrictTestGate {
        private const val REFERENCE_WINDOW_DAYS = 7

        data class Gate(
            val allowed: Boolean,
            val blockers: List<String>,
            val nextStep: String,
        )

        fun review(
            pack: Pack,
            input: Input,
            now: Long,
            protocolId: String = "pullup_max",
        ): Gate {
            val protocol = pack.tests.firstOrNull { it.id == protocolId }
                ?: return Gate(false, listOf("Protocole standardisé absent du catalogue."), "Vérifiez le catalogue.")
            val hasRecentSubmaxReference = input.activities.any { a ->
                a.at <= now && now - a.at < REFERENCE_WINDOW_DAYS * DAY &&
                    a.sets.any { r ->
                        r.exercise == protocol.guided?.exercise && r.block == Block.MAIN &&
                            r.at <= now && r.context !in setOf("pain", "light", "illness") && r.techniqueOk != false
                    }
            }
            return if (hasRecentSubmaxReference)
                Gate(true, emptyList(), "Test standardisé ${protocol.name} : conditions de référence réunies.")
            else Gate(
                false,
                emptyList(),
                "Aucun repère sous-maximal de moins de $REFERENCE_WINDOW_DAYS jours sur ce mouvement : commencez par la première prise de repères — " +
                    "elle est toujours proposable sans historique et construit la référence exigée. Le test n'est pas contourné, il est précédé.",
            )
        }
    }
}
