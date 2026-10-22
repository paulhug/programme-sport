package com.programmesport

import java.time.Instant
import java.time.ZoneOffset
import java.util.Locale
import kotlinx.serialization.decodeFromString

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
    private const val MIN_MAXIMAL_REST_MINUTES = 240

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
        /** Mêmes refus que [blockers], avec code et faits. L'ordre des phrases est celui de [blockers]. */
        val causes: List<BatteryCause> = emptyList(),
        val preparationFacts: TrialPreparation? = null,
    )

    /** Bilan d'une épreuve dans le bilan final. */
    data class ItemReview(
        val item: BatteryItem,
        val protocolId: String,
        /** Résultat déclaré/mesuré — null si l'épreuve n'a pas été effectuée ou si la mesure a été supprimée. */
        val result: TestResult?,
        /** Manquante = ni échec ni zéro : dite comme telle. Vrai pour non réalisée et supprimée. */
        val missing: Boolean,
        /** Écart à la cible personnelle : positif = au-dessus, négatif = en-dessous, null = pas de cible, manquant, ou non comparable. */
        val targetDelta: Double?,
        /** Texte lisible, affichable tel quel. */
        val summary: String,
        val standing: TrialStanding = TrialStanding.NOT_PERFORMED,
        val direction: ComparisonDirection = ComparisonDirection.UNKNOWN,
        val unit: String = "",
        val previous: PreviousReading = PreviousReading(PreviousStanding.ABSENT),
        val comparablePrevious: PreviousReading = PreviousReading(PreviousStanding.ABSENT),
        val corrections: List<String> = emptyList(),
        val load: TrialLoad? = null,
        val pace: TrialPace? = null,
        val recordedBodyMassKg: Double? = null,
        val recordedBodyMassEstimated: Boolean? = null,
        val recordedPace: RecordedCoursePace? = null,
        val removed: RemovedTestFact? = null,
        val causes: List<BatteryCause> = emptyList(),
    ) {
        fun explanation(batteryId: String) = TrialExplanation(
            batteryId, item.id, protocolId, standing, result, unit, direction, targetDelta,
            previous, comparablePrevious, corrections, causes, removed,
        )
    }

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
        /** Refus de protocole inconnu. Ils ne sont plus calculés puis écartés. */
        val refusals: List<BatteryCause> = emptyList(),
    ) {
        fun explanations(): List<TrialExplanation> = reviews.map { it.explanation(battery.id) }
    }

    /**
     * Construit la procédure exploitable de la batterie. Pur : rien n'est écrit.
     * [results] : résultats déjà enregistrés (reprise d'une batterie en cours).
     * [runs] : tentatives guidées du journal. Sans elles, un [TestResult] enregistré
     * est projeté vers le contrôle existant, horodaté par [BatteryResult.attemptedAt]
     * puis par [TestResult.at].
     * [missingLinks] : liens dont la mesure canonique n'est plus dans le journal.
     */
    fun build(
        pack: Pack,
        input: Input,
        tests: List<TestResult>,
        battery: AssessmentBattery,
        results: List<BatteryResult> = emptyList(),
        now: Long,
        runs: List<BenchmarkRun> = emptyList(),
        missingLinks: List<BatteryResultLink> = emptyList(),
        zoneId: String? = null,
        removedTests: List<RemovedTestFact> = emptyList(),
    ): Report {
        val zone = BatteryTime.zoneOrNull(zoneId)
        val witnessed = witnessedAttempts(pack, tests, results, runs)
        val refusals = mutableListOf<BatteryCause>()
        val stages = battery.items.sortedBy { it.order }.mapNotNull { item ->
            val protocol = pack.tests.firstOrNull { it.id == item.protocolId }
            if (protocol == null) {
                refusals += BatteryCause(
                    BatteryCauseCode.UNKNOWN_PROTOCOL,
                    "Épreuve ${item.id} : le protocole « ${item.protocolId} » n'existe pas dans le pack — aucune épreuve inventée ; retirez-la de la batterie.",
                    BatteryCauseFacts(itemId = item.id, protocolId = item.protocolId, timeZoneId = zone),
                )
                return@mapNotNull null
            }
            val sequenceCauses = BatterySequence.check(battery, item.id, results, runs, now).blockers
                .map { BatteryCause(BatteryCauseCode.UNKNOWN, it) }
            val causes = (causesFor(pack, input, witnessed, battery, item, protocol, results, now) + sequenceCauses)
                .map { scope(it, item.id, protocol.id, zone) }
            Stage(
                item = item,
                protocol = protocol,
                briefing = briefingOf(protocol, item),
                preparation = preparationOf(protocol, input),
                blockers = causes.map { it.engineText },
                restMinutesBefore = item.restMinutesBefore,
                causes = causes,
                preparationFacts = preparationFacts(protocol, input),
            )
        }

        val reviews = battery.items.sortedBy { it.order }.map { item ->
            val protocol = pack.tests.firstOrNull { it.id == item.protocolId }
            val done = results.firstOrNull { it.itemId == item.id && it.batteryId == battery.id }
            val missingLink = missingLinks.firstOrNull { it.batteryId == battery.id && it.itemId == item.id }
            val removed = missingLink?.let { link -> removedTests.firstOrNull { it.id == link.testId } }
            val target = item.target ?: battery.personalTargets[item.protocolId]
            val direction = directionOf(protocol, target)
            val unit = protocol?.unit ?: ""
            val prep = protocol?.let { preparationFacts(it, input) }
            val stageCauses = stages.firstOrNull { it.item.id == item.id }?.causes
                ?: refusals.filter { it.facts.itemId == item.id }
            val history = previousReadings(protocol, done?.result, tests, now, direction)
            when {
                done == null && missingLink != null -> review(
                    item, null, TrialStanding.DELETED, true, null, direction, unit, history,
                    emptyList(), prep, null, removed,
                    "${protocol?.name ?: item.protocolId} : résultat supprimé — la mesure n'est plus dans le journal, ni échec ni zéro.",
                    stageCauses,
                )
                done == null -> review(
                    item, null, TrialStanding.NOT_PERFORMED, true, null, direction, unit, history,
                    emptyList(), prep, null, null,
                    "${protocol?.name ?: item.protocolId} : non effectuée — manquante, ni échec ni résultat nul.",
                    stageCauses,
                )
                !comparable(done.result) -> review(
                    item, done.result, TrialStanding.INVALIDATED, false, null, direction, unit, history,
                    correctionsFor(done.result, runs), prep, recorded(done.result), removed,
                    invalidatedSummary(protocol?.name ?: item.protocolId, done.result, unit),
                    stageCauses,
                )
                else -> {
                    val value = done.result.value
                    val lower = direction == ComparisonDirection.LOWER_IS_BETTER
                    val delta = if (target != null && direction != ComparisonDirection.UNKNOWN)
                        if (lower) target.value - value else value - target.value
                    else null
                    review(
                        item, done.result, TrialStanding.RECORDED, false, delta, direction, unit, history,
                        correctionsFor(done.result, runs), prep, recorded(done.result), null,
                        buildSummary(protocol?.name ?: item.protocolId, value, unit, target, delta),
                        stageCauses,
                    )
                }
            }
        }

        val evolutions = battery.items.mapNotNull { item ->
            val done = results.firstOrNull { it.itemId == item.id && it.batteryId == battery.id } ?: return@mapNotNull null
            if (!comparable(done.result)) return@mapNotNull null
            val protocol = pack.tests.firstOrNull { it.id == item.protocolId } ?: return@mapNotNull null
            val direction = directionOf(protocol, item.target ?: battery.personalTargets[item.protocolId])
            if (direction == ComparisonDirection.UNKNOWN) return@mapNotNull null
            val previous = previousReadings(protocol, done.result, tests, now, direction).second
            val prior = previous.result ?: return@mapNotNull null
            if (previous.standing != PreviousStanding.COMPARABLE) return@mapNotNull null
            val lower = direction == ComparisonDirection.LOWER_IS_BETTER
            val improved = if (lower) done.result.value < prior.value else done.result.value > prior.value
            "${protocol.name} : ${valueLabel(done.result.value)} contre ${valueLabel(prior.value)} le ${dateLabel(prior.at)} — " +
                (if (improved) "progression réellement démontrée." else "pas de progression démontrée sur ce protocole.")
        }

        val attempted = reviews.count { !it.missing }
        val missing = reviews.count { it.missing }
        val overall = buildString {
            append("Batterie « ${battery.name} » : $attempted épreuve(s) effectuée(s)")
            if (missing > 0) append(", $missing manquante(s) — la batterie reste partielle, aucune épreuve transformée en échec")
            append(". Bilan par épreuve uniquement : aucun score global, aucune moyenne entre protocoles non comparables.")
        }

        return Report(battery, stages, reviews, evolutions, overall, refusals.uniqueTexts())
    }

    /** Lecture du journal déjà résolu. Le fuseau des faits vient des réglages s'il est déclaré. */
    fun explain(
        pack: Pack,
        snapshot: SportJournalSnapshot,
        batteryId: String,
        now: Long,
        zoneId: String? = snapshot.input.settings.timeZoneId,
        removedTests: List<RemovedTestFact> = emptyList(),
    ): Report? {
        val battery = snapshot.batteries.singleOrNull { it.id == batteryId } ?: return null
        return build(
            pack, snapshot.input, snapshot.tests, battery, snapshot.resultsFor(batteryId), now,
            runs = snapshot.benchmarks,
            missingLinks = snapshot.missingResultLinks.filter { it.batteryId == batteryId },
            zoneId = zoneId,
            removedTests = removedTests,
        )
    }

    /**
     * Même lecture qu'après restauration : la dernière révision de chaque identité,
     * y compris une tombe, puis le moteur. Les révisions antérieures d'une mesure
     * supprimée renseignent [RemovedTestFact] sans redevenir un score.
     */
    fun explainJournal(pack: Pack, backup: Backup, batteryId: String, now: Long, zoneId: String? = null): Report? {
        val heads = headsOf(backup.entries)
        val snapshot = SportJournalSnapshot.fromCurrent(pack, heads)
        val battery = snapshot.batteries.singleOrNull { it.id == batteryId } ?: return null
        val removed = removedFacts(backup.entries, battery, snapshot.missingResultLinks)
        return explain(pack, snapshot, batteryId, now, zoneId, removed)
    }

    fun headsOf(entries: List<Entry>): List<Entry> =
        entries.groupBy { it.kind to it.entity }
            .values
            .map { group -> group.maxWith(compareBy<Entry> { it.recorded }.thenBy { it.id }) }

    fun directionOf(protocol: TestProtocol?, target: BatteryTarget? = null): ComparisonDirection {
        val explicit = target?.lowerIsBetter
        if (explicit != null)
            return if (explicit) ComparisonDirection.LOWER_IS_BETTER else ComparisonDirection.HIGHER_IS_BETTER
        val mode = protocol?.guided?.mode
        if (mode != null) return when (mode) {
            BenchmarkMode.RUN_TIME -> ComparisonDirection.LOWER_IS_BETTER
            else -> ComparisonDirection.HIGHER_IS_BETTER
        }
        if (protocol == null) return ComparisonDirection.UNKNOWN
        return when {
            protocol.metric.endsWith("seconds") || protocol.metric.endsWith("_time") -> ComparisonDirection.LOWER_IS_BETTER
            protocol.metric.isNotBlank() -> ComparisonDirection.HIGHER_IS_BETTER
            else -> ComparisonDirection.UNKNOWN
        }
    }

    // — briefings et préparations (réutilisent le pack, rien d'inventé) —

    private fun briefingOf(protocol: TestProtocol, item: BatteryItem): String =
        "${protocol.name} (${protocol.unit}) — ${protocol.instruction} Récupération prévue avant cette épreuve : ${item.restMinutesBefore} min."

    private fun preparationOf(protocol: TestProtocol, input: Input): List<String> {
        val steps = mutableListOf<String>()
        steps += "Conditions à vérifier : ${protocol.warmup}"
        when (protocol.guided?.mode) {
            BenchmarkMode.SHUTTLE, BenchmarkMode.RUN_DISTANCE, BenchmarkMode.RUN_TIME -> {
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

    private fun preparationFacts(protocol: TestProtocol, input: Input): TrialPreparation {
        val mode = protocol.guided?.mode
        val bodyweight = mode in setOf(BenchmarkMode.HOLD, BenchmarkMode.MAX_REPS, BenchmarkMode.FIXED_REPS)
        val load = when {
            bodyweight -> TrialLoad(LoadKind.BODYWEIGHT, addedKg = null, known = true)
            mode != null -> TrialLoad(kind = null, addedKg = null, known = true)
            else -> TrialLoad(kind = null, addedKg = null, known = false)
        }
        val easy = input.settings.easyPace
        val pace = if (mode?.isRun == true && easy != null)
            TrialPace(easy + 45, easy + 65, PaceSource.DECLARED_EASY_PACE, easy)
        else TrialPace(null, null, PaceSource.NONE, if (mode?.isRun == true) easy else null)
        return TrialPreparation(mode, load, pace, protocol.unit)
    }

    // — bloqueurs (réutilise les règles existantes) —

    private fun causesFor(
        pack: Pack,
        input: Input,
        witnessed: List<BenchmarkRun>,
        battery: AssessmentBattery,
        item: BatteryItem,
        protocol: TestProtocol,
        results: List<BatteryResult>,
        now: Long,
    ): List<BatteryCause> {
        val causes = mutableListOf<BatteryCause>()
        val own = results.firstOrNull { it.itemId == item.id && it.batteryId == battery.id }?.result?.id
        try {
            causes += BenchmarkPlanning(pack, now).causes(protocol, input, witnessed, own)
        } catch (e: Exception) {
            causes += BatteryCause(
                BatteryCauseCode.VERIFICATION_FAILED,
                "Épreuve ${protocol.name} : vérification impossible — $e",
                BatteryCauseFacts(exceptionType = e::class.simpleName),
            )
        }
        maximalCause(pack, battery, item, protocol, results, now)?.let { causes += it }
        return causes.uniqueTexts()
    }

    private fun maximalCause(
        pack: Pack,
        battery: AssessmentBattery,
        item: BatteryItem,
        protocol: TestProtocol,
        results: List<BatteryResult>,
        now: Long,
    ): BatteryCause? {
        if (!maximal(protocol)) return null
        val earlier = battery.items
            .filter { it.order < item.order }
            .mapNotNull { other ->
                val otherProtocol = pack.tests.firstOrNull { it.id == other.protocolId } ?: return@mapNotNull null
                if (!maximal(otherProtocol)) return@mapNotNull null
                val attempt = results.firstOrNull { it.itemId == other.id && it.batteryId == battery.id }
                val at = attempt?.attemptedAt ?: attempt?.result?.at
                Triple(other, otherProtocol, at)
            }
        if (earlier.isEmpty()) return null
        val last = earlier.maxBy { it.first.order }
        val elapsed = last.third?.let { now - it }?.takeIf { it >= 0 }
        val enough = elapsed != null && elapsed >= MIN_MAXIMAL_REST_MINUTES * 60_000L
        val blocked = !enough && (elapsed != null || item.restMinutesBefore < MIN_MAXIMAL_REST_MINUTES)
        if (!blocked) return null
        val names = earlier.map { it.second.name }
        return BatteryCause(
            BatteryCauseCode.MAXIMALS_TOO_CLOSE,
            "Effort maximal (${protocol.name}) après ${names.joinToString()} : prévoyez au moins 4 h de récupération après l'effort maximal précédent ou séparez les épreuves sur plusieurs jours — la récupération déclarée est une consigne, elle ne prouve pas le repos effectué ; aucun forçage.",
            BatteryCauseFacts(
                protocolId = protocol.id,
                previousItemId = last.first.id,
                previousProtocolId = last.second.id,
                previousProtocolIds = earlier.map { it.second.id },
                previousAttemptAt = last.third,
                minimumRestMinutes = MIN_MAXIMAL_REST_MINUTES,
                declaredRestMinutes = item.restMinutesBefore,
                elapsedMs = elapsed,
            ),
        )
    }

    private fun maximal(protocol: TestProtocol) =
        protocol.guided?.mode in setOf(BenchmarkMode.MAX_REPS, BenchmarkMode.SHUTTLE, BenchmarkMode.RUN_DISTANCE, BenchmarkMode.RUN_TIME)

    private fun witnessedAttempts(
        pack: Pack,
        tests: List<TestResult>,
        results: List<BatteryResult>,
        runs: List<BenchmarkRun>,
    ): List<BenchmarkRun> {
        val real = runs.filter { it.effortClock != null && it.result != null }
        val covered = real.flatMap { listOfNotNull(it.id, it.result?.id, it.result?.attempt) }.toSet()
        val linkedAt = results.mapNotNull { result -> result.attemptedAt?.let { result.result.id to it } }.toMap()
        val projected = (tests + results.map { it.result }).distinctBy { it.id }.mapNotNull { test ->
            if (test.id in covered || (test.attempt != null && test.attempt in covered)) return@mapNotNull null
            if (!test.value.isFinite()) return@mapNotNull null
            val protocol = pack.tests.firstOrNull { it.id == test.protocol } ?: return@mapNotNull null
            if (protocol.guided == null) return@mapNotNull null
            val at = linkedAt[test.id] ?: test.at
            if (at < 0) return@mapNotNull null
            BenchmarkRun(
                id = test.id,
                protocol = protocol,
                conditions = test.conditions ?: BenchmarkConditions("tentative enregistrée", warmupDose = 1),
                created = at,
                warmup = emptyList(),
                reference = test.id,
                warmupClock = BenchmarkClock(at, 0, "battery-attempt"),
                effortClock = BenchmarkClock(at, 0, "battery-attempt"),
                result = test,
            )
        }
        return real + projected
    }

    private fun previousReadings(
        protocol: TestProtocol?,
        current: TestResult?,
        tests: List<TestResult>,
        now: Long,
        direction: ComparisonDirection,
    ): Pair<PreviousReading, PreviousReading> {
        if (protocol == null) return PreviousReading(PreviousStanding.ABSENT) to PreviousReading(PreviousStanding.ABSENT)
        val cutoff = current?.at ?: now
        val prior = tests.filter { it.protocol == protocol.id && it.at <= cutoff && it.id != current?.id }
            .sortedWith(compareBy<TestResult> { it.at }.thenBy { it.id })
        val latest = prior.lastOrNull()
        val comparable = prior.lastOrNull { comparable(it) }
        return reading(latest, current, protocol, direction) to reading(comparable, current, protocol, direction)
    }

    private fun reading(
        candidate: TestResult?,
        current: TestResult?,
        protocol: TestProtocol,
        direction: ComparisonDirection,
    ): PreviousReading {
        if (candidate == null) return PreviousReading(PreviousStanding.ABSENT, direction = direction)
        if (!comparable(candidate))
            return PreviousReading(PreviousStanding.INVALIDATED, candidate, direction = direction, standardized = standardized(candidate))
        val delta = if (current != null && current.value.isFinite() && candidate.value.isFinite() && direction != ComparisonDirection.UNKNOWN)
            current.value - candidate.value
        else null
        val version = current?.version ?: protocol.version
        return PreviousReading(
            PreviousStanding.COMPARABLE, candidate, candidate.version == version, direction, delta, standardized(candidate),
        )
    }

    private fun comparable(result: TestResult) = result.value.isFinite() && BenchmarkReducer.validResult(result)

    private fun standardized(result: TestResult) =
        result.context == "standardized" && result.respected && result.warmupDone && result.deviations.isEmpty()

    private fun correctionsFor(result: TestResult, runs: List<BenchmarkRun>): List<String> =
        runs.filter { it.id == result.id || it.id == result.attempt || it.result?.id == result.id }
            .flatMap { it.corrections }
            .distinct()

    private fun recorded(result: TestResult): Recorded? {
        val weight = result.conditions?.bodyWeight
        val course = result.conditions?.course
        if (weight == null && course == null) return null
        return Recorded(weight?.kg, weight?.estimated, course?.let { RecordedCoursePace(it.targetPace, it.easyPace) })
    }

    private data class Recorded(val bodyMassKg: Double?, val bodyMassEstimated: Boolean?, val pace: RecordedCoursePace?)

    private fun removedFacts(
        entries: List<Entry>,
        battery: AssessmentBattery,
        missing: List<BatteryResultLink>,
    ): List<RemovedTestFact> = missing.filter { it.batteryId == battery.id }.map { link ->
        val item = battery.items.singleOrNull { it.id == link.itemId }
        val prior = entries.filter { it.kind == "test" && it.entity == link.testId && !it.deleted }
            .maxWithOrNull(compareBy<Entry> { it.recorded }.thenBy { it.id })
        val decoded = prior?.let { runCatching { Codec.json.decodeFromString<TestResult>(it.payload) }.getOrNull() }
        RemovedTestFact(
            id = link.testId,
            protocolId = decoded?.protocol ?: item?.protocolId ?: "",
            at = decoded?.at,
            value = decoded?.value?.takeIf { it.isFinite() },
            usable = false,
        )
    }

    private fun scope(cause: BatteryCause, itemId: String, protocolId: String, zone: String?) =
        cause.copy(facts = cause.facts.copy(itemId = itemId, protocolId = cause.facts.protocolId ?: protocolId, timeZoneId = zone))

    private fun review(
        item: BatteryItem,
        result: TestResult?,
        standing: TrialStanding,
        missing: Boolean,
        targetDelta: Double?,
        direction: ComparisonDirection,
        unit: String,
        history: Pair<PreviousReading, PreviousReading>,
        corrections: List<String>,
        preparation: TrialPreparation?,
        recorded: Recorded?,
        removed: RemovedTestFact?,
        summary: String,
        causes: List<BatteryCause>,
    ) = ItemReview(
        item, item.protocolId, result, missing, targetDelta, summary, standing, direction, unit,
        history.first, history.second, corrections, preparation?.load, preparation?.pace,
        recorded?.bodyMassKg, recorded?.bodyMassEstimated, recorded?.pace, removed, causes,
    )

    private fun valueLabel(v: Double): String =
        if (v.isFinite() && v == v.toLong().toDouble()) "${v.toLong()}" else String.format(Locale.ROOT, "%.1f", v)

    private fun dateLabel(at: Long): String =
        Instant.ofEpochMilli(at).atZone(ZoneOffset.UTC).toLocalDate().toString()

    private fun buildSummary(name: String, value: Double, unit: String, target: BatteryTarget?, delta: Double?): String {
        val sb = StringBuilder("$name : ${valueLabel(value)} $unit")
        if (target != null && delta != null) {
            sb.append(
                if (delta >= 0) " — cible personnelle atteinte (marge ${String.format(Locale.ROOT, "%.1f", delta)} $unit)."
                else " — cible personnelle non atteinte (manque ${String.format(Locale.ROOT, "%.1f", -delta)} $unit)."
            )
        } else sb.append(".")
        return sb.toString()
    }

    private fun invalidatedSummary(name: String, result: TestResult, unit: String): String =
        if (result.value.isFinite())
            "$name : ${valueLabel(result.value)} $unit enregistrés, résultat non comparable — ni échec ni zéro."
        else "$name : résultat présent mais non chiffrable — ni échec ni zéro."
}
