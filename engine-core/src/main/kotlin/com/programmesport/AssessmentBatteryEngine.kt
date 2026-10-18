package com.programmesport

/**
 * SPORT 54 — PARCOURS D'ÉVALUATION MULTI-ÉPREUVES ET BATTERIES DE SÉLECTION.
 *
 * Un moteur de batterie, pas une liste de tests : il orchestre la procédure
 * complète — présentation, préparation par épreuve, démarrage, enregistrement,
 * récupération, bilan — en RÉUTILISANT les protocoles et validations du pack
 * ([BenchmarkEngine] pour le guidage/erreurs, [BenchmarkReducer] pour la
 * validité, [RunTrainingZones] pour les allures justifiées des courses
 * préparatoires). Aucune seconde vérité : les résultats sont des
 * [TestResult] standardisés comme tous les autres.
 *
 * Règles de vérité :
 * - seuls les protocoles RÉELS du pack existent ici — jamais un protocole
 *   inventé, jamais des règles officielles fabriquées ; les barèmes
 *   institutionnels restent distincts des cibles personnelles ;
 * - une batterie interrompue reste PARTIELLE : les épreuves non effectuées ne
 *   deviennent NI échecs NI résultats nuls — elles sont manquantes, dites ;
 * - deux efforts MAXIMAUX incompatibles le même jour : le moteur bloque
 *   l'enchaînement et propose une séparation datée (aucun forçage) ;
 * - courses préparatoires : allure chiffrée JUSTIFIÉE (l'allure facile déclarée,
 *   ou la zone issue d'une référence VMA valide — jamais une allure personnelle
 *   fabriquée pour un effort maximal sans référence) ;
 * - musculation : charge avec convention ou « poids du corps » explicite ;
 * - aucun score global fictif, aucune moyenne de performances non
 *   comparables : le bilan est PAR ÉPREUVE, avec écarts aux cibles et
 *   évolutions réellement démontrées par l'historique.
 */
object AssessmentBatteryEngine {

    private const val DAY = 86_400_000L

    /** Étape de procédure pour UNE épreuve de la batterie. */
    data class Stage(
        val item: BatteryItem,
        val protocol: TestProtocol,
        /** Présentation de l'épreuve et conditions à vérifier. */
        val briefing: String,
        /** Échauffement/préparation propre à l'épreuve (affichable). */
        val preparation: List<String>,
        /** Erreurs empêchant le démarrage (douleurs, références manquantes, conflits) — vides si démarrable. */
        val blockers: List<String>,
        /** Récupération prévue avant cette épreuve. */
        val restMinutesBefore: Int,
    )

    /** Bilan d'une épreuve dans le bilan final. */
    data class ItemReview(
        val item: BatteryItem,
        val protocolId: String,
        /** Résultat déclaré/mesuré — null si l'épreuve n'a pas été effectuée. */
        val result: TestResult?,
        /** Manquante = ni échec ni zéro : dite comme telle. */
        val missing: Boolean,
        /** Écart à la cible personnelle : positif = au-dessus, négatif = en-dessous, null = pas de cible ou manquant. */
        val targetDelta: Double?,
        /** Texte lisible, affichable tel quel. */
        val summary: String,
    )

    data class Report(
        val battery: AssessmentBattery,
        /** Procédure complète, dans l'ordre de la batterie. */
        val stages: List<Stage>,
        /** Bilan par épreuve. */
        val reviews: List<ItemReview>,
        /** Évolutions réellement démontrées par l'historique (jamais extrapolées). */
        val evolutions: List<String>,
        /** Écart global explicatif — jamais un score fictif. */
        val overall: String,
    )

    /**
     * Construit la procédure exploitable de la batterie. Pur : rien n'est écrit.
     * [results] : résultats déjà enregistrés (reprise d'une batterie en cours).
     */
    fun build(
        pack: Pack,
        input: Input,
        tests: List<TestResult>,
        battery: AssessmentBattery,
        results: List<BatteryResult> = emptyList(),
        now: Long,
    ): Report {
        val blockers = mutableListOf<String>()
        // Protocoles réels uniquement : un id inconnu du pack est refusé.
        val stages = battery.items.sortedBy { it.order }.mapNotNull { item ->
            val protocol = pack.tests.firstOrNull { it.id == item.protocolId }
            if (protocol == null) {
                blockers += "Épreuve ${item.id} : le protocole « ${item.protocolId} » n'existe pas dans le pack — aucune épreuve inventée ; retirez-la de la batterie."
                return@mapNotNull null
            }
            Stage(
                item = item,
                protocol = protocol,
                briefing = briefingOf(protocol, item),
                preparation = preparationOf(pack, protocol, input, now),
                blockers = blockersFor(pack, input, tests, battery, item, protocol, now),
                restMinutesBefore = item.restMinutesBefore,
            )
        }

        // Bilan par épreuve — les manquantes restent manquantes.
        val reviews = battery.items.sortedBy { it.order }.map { item ->
            val done = results.firstOrNull { it.itemId == item.id && it.batteryId == battery.id }
            val target = item.target ?: battery.personalTargets[item.protocolId]
            val protocol = pack.tests.firstOrNull { it.id == item.protocolId }
            if (done == null) {
                ItemReview(
                    item, item.protocolId, null,
                    missing = true, targetDelta = null,
                    summary = "${protocol?.name ?: item.protocolId} : non effectuée — manquante, ni échec ni résultat nul.",
                )
            } else {
                val value = done.result.value
                val lowerIsBetter = target?.lowerIsBetter ?: protocol?.let { lowerIsBetterOf(it) } ?: false
                val delta = target?.let { if (lowerIsBetter) it.value - value else value - it.value }
                ItemReview(
                    item, item.protocolId, done.result,
                    missing = false, targetDelta = delta,
                    summary = buildSummary(protocol?.name ?: item.protocolId, value, protocol?.unit ?: "", target, lowerIsBetter, delta),
                )
            }
        }

        // Évolutions réelles : comparaison à l'historique du MÊME protocole
        // (jamais entre protocoles non comparables).
        val evolutions = battery.items.mapNotNull { item ->
            val done = results.firstOrNull { it.itemId == item.id && it.batteryId == battery.id } ?: return@mapNotNull null
            val protocol = pack.tests.firstOrNull { it.id == item.protocolId } ?: return@mapNotNull null
            val previous = tests.filter {
                it.protocol == protocol.id && it.at <= done.result.at && it.id != done.result.id &&
                    BenchmarkReducer.validResult(it)
            }.maxByOrNull { it.at } ?: return@mapNotNull null
            val lower = lowerIsBetterOf(protocol)
            val improved = if (lower) done.result.value < previous.value else done.result.value > previous.value
            "${protocol.name} : ${valueLabel(done.result.value)} contre ${valueLabel(previous.value)} le ${dateLabel(previous.at)} — " +
                (if (improved) "progression réellement démontrée." else "pas de progression démontrée sur ce protocole.")
        }

        val attempted = reviews.count { !it.missing }
        val missing = reviews.count { it.missing }
        val overall = buildString {
            append("Batterie « ${battery.name} » : $attempted épreuve(s) effectuée(s)")
            if (missing > 0) append(", $missing manquante(s) — la batterie reste partielle, aucune épreuve transformée en échec")
            append(". Bilan par épreuve uniquement : aucun score global, aucune moyenne entre protocoles non comparables.")
        }

        return Report(battery, stages, reviews, evolutions, overall)
    }

    // — briefings et préparations (réutilisent le pack, rien d'inventé) —

    private fun briefingOf(protocol: TestProtocol, item: BatteryItem): String =
        "${protocol.name} (${protocol.unit}) — ${protocol.instruction} Récupération prévue avant cette épreuve : ${item.restMinutesBefore} min."

    private fun preparationOf(pack: Pack, protocol: TestProtocol, input: Input, now: Long): List<String> {
        val steps = mutableListOf<String>()
        steps += "Conditions à vérifier : ${protocol.warmup}"
        when (protocol.guided?.mode) {
            BenchmarkMode.SHUTTLE, BenchmarkMode.RUN_DISTANCE, BenchmarkMode.RUN_TIME -> {
                // Course préparatoire : allure chiffrée JUSTIFIÉE — l'allure facile
                // déclarée ; jamais une allure personnelle fabriquée.
                val easy = input.settings.easyPace
                steps += if (easy != null)
                    "Échauffement couru à l'allure facile déclarée : ${RunTrainingZones.kmh(easy + 45)} à ${RunTrainingZones.kmh(easy + 65)} km/h (${easy + 45} à ${easy + 65} s/km) — allure JUSTIFIÉE par vos réglages, aucune vitesse inventée."
                else
                    "Échauffement couru à un rythme de conversation (aucune allure déclarée : aucune allure chiffrée fabriquée — renseignez votre allure facile pour une valeur chiffrée)."
            }
            BenchmarkMode.HOLD, BenchmarkMode.MAX_REPS, BenchmarkMode.FIXED_REPS -> {
                steps += "Préparation générale : marche et mobilité des zones sollicitées ; ces épreuves se font au POIDS DU CORPS — aucune charge additionnelle présumée."
            }
            else -> steps += "Préparation générale : marche et mobilité, sans charge ajoutée."
        }
        return steps
    }

    // — bloqueurs (réutilise les règles existantes) —

    private fun blockersFor(
        pack: Pack,
        input: Input,
        tests: List<TestResult>,
        battery: AssessmentBattery,
        item: BatteryItem,
        protocol: TestProtocol,
        now: Long,
    ): List<String> {
        val errors = mutableListOf<String>()
        // Douleurs et sécurité : réutilise BenchmarkPlanning.errors (mêmes règles
        // que pour un protocole seul — aucune dérogation).
        try {
            errors += BenchmarkPlanning(pack, now).errors(protocol, input, emptyList())
        } catch (e: Exception) {
            errors += "Épreuve ${protocol.name} : vérification impossible — $e"
        }
        // Efforts maximaux (complément Sport 54) : l'enchaînement ne concerne que
        // les épreuves maximales ANTÉRIEURES (order < item.order) — la première
        // épreuve d'une batterie n'est jamais bloquée par des épreuves futures.
        // Le champ de récupération est une CONSIGNE de procédure, pas une preuve
        // de repos effectué : l'intervalle déclaré reste exigé avant le démarrage.
        val isMax = protocol.guided?.mode in setOf(BenchmarkMode.MAX_REPS, BenchmarkMode.SHUTTLE, BenchmarkMode.RUN_DISTANCE, BenchmarkMode.RUN_TIME)
        if (isMax) {
            val earlierMax = battery.items
                .filter { it.order < item.order }
                .mapNotNull { other -> pack.tests.firstOrNull { it.id == other.protocolId } }
                .filter { p -> p.guided?.mode in setOf(BenchmarkMode.MAX_REPS, BenchmarkMode.SHUTTLE, BenchmarkMode.RUN_DISTANCE, BenchmarkMode.RUN_TIME) }
            if (earlierMax.isNotEmpty() && item.restMinutesBefore < 240)
                errors += "Effort maximal (${protocol.name}) après ${earlierMax.joinToString { it.name }} : prévoyez au moins 4 h de récupération après l'effort maximal précédent ou séparez les épreuves sur plusieurs jours — la récupération déclarée est une consigne, elle ne prouve pas le repos effectué ; aucun forçage."
        }
        return errors.distinct()
    }

    // — aides —

    private fun lowerIsBetterOf(protocol: TestProtocol): Boolean =
        protocol.metric.endsWith("seconds") || protocol.metric.endsWith("_time")

    private fun valueLabel(v: Double): String =
        if (v == v.toLong().toDouble()) "${v.toLong()}" else "%.1f".format(v)

    private fun dateLabel(at: Long): String =
        java.time.Instant.ofEpochMilli(at).atZone(java.time.ZoneOffset.UTC).toLocalDate().toString()

    private fun buildSummary(name: String, value: Double, unit: String, target: BatteryTarget?, lower: Boolean, delta: Double?): String {
        val sb = StringBuilder("$name : ${valueLabel(value)} $unit")
        if (target != null && delta != null) {
            sb.append(
                if (delta >= 0) " — cible personnelle atteinte (marge ${"%.1f".format(delta)} $unit)."
                else " — cible personnelle non atteinte (manque ${"%.1f".format(-delta)} $unit)."
            )
        } else sb.append(".")
        return sb.toString()
    }
}
