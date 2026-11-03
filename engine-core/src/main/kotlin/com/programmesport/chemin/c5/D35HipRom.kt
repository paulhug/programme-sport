package com.programmesport.chemin.c5

import com.programmesport.*
import java.time.Clock
import java.time.Instant
import java.time.ZoneId
import java.time.ZoneOffset

/** Bounded specialization of SessionOnDemand, authorized by Claude D35 §4.1. No angle or success forecast. */
object D35HipRom {
    const val VERSION = "d35-c5-v1"
    data class Request(val axis: String, val side: String?, val surface: String)
    data class Report(val plan: Plan?, val blockers: List<String>, val sources: List<SourceRef>,
        val measurementsFr: List<String>, val notes: List<String>,
        val measurementProtocolIds: Set<String> = emptySet())
    fun protocol(axis: String): String? = when (axis) {
        "flexion" -> "split_longitudinal_gap"
        "abduction" -> "split_straddle_gap"
        else -> null
    }
    fun conditionsDescription(axis: String, side: String?, surface: String): String = D35ManualProtocols.descriptionFr(
        ManualProtocolConditions(requireNotNull(protocol(axis)), axis = axis, side = side, surface = surface))

    fun build(pack: Pack, journal: SelfJournal, now: Long, request: Request): Report {
        val blocks = mutableListOf<String>()
        val notes = listOf("D35 : trois séries de 30 à 60 s, au plus 180 s par position et par jour ; 3 à 6 séances par semaine.",
            "Jeunes adultes actifs ; aucun effet préventif sur les blessures annoncé. Abduction : consensus, pas essai contrôlé.",
            "Centimètres bassin-sol seulement ; aucun angle ni délai de réussite déduit.")
        fun blocked(reason: String, measures: List<String> = emptyList(), protocols: Set<String> = emptySet()) =
            Report(null, listOf(reason), emptyList(), measures, notes, protocols)
        val protocolId = protocol(request.axis) ?: return blocked("Déclare l’axe de hanche.")
        if (request.surface.isBlank() || request.surface.length > 200 ||
            request.axis == "flexion" && request.side !in setOf("left", "right") || request.axis == "abduction" && request.side != null)
            return blocked("Déclare le sol et le côté de la jambe avant pour la flexion ; l’abduction est bilatérale.")
        val p = pack.tests.singleOrNull { it.id == protocolId && it.version == VERSION && it.metric == protocolId && it.unit == "cm" && it.guided == null }
            ?: return blocked("Le protocole manuel de cet axe et sa version D35 sont absents du pack.")
        val poses = if (request.axis == "flexion") listOf("hamstring_stretch", "couch_stretch") else listOf("adductor_straddle_stretch")
        if (poses.any { id -> pack.exercises.none { it.id == id && it.version == VERSION } })
            return blocked("Les positions qualifiées de cet axe sont absentes du catalogue.")
        val input = journal.input
        if (input.live || input.sessions.any { it.finished == null }) blocks += "Termine ou interromps la séance en cours."
        if (input.declined) blocks += "Repos choisi ; aucune séance à rattraper."
        if (input.settings.availability["mobility"]?.let { it != "active" } == true) blocks += "La mobilité est en pause."
        val pains = input.pain.filter { RestrictionGate.isOpen(it, now) }
        if (RestrictionGate.redFlag(input.pain, now) || pains.any { RestrictionGate.unmapped(it.rules).isNotEmpty() }) blocks += "Un signal de sécurité interdit cette proposition."
        if (pains.any { BodyLocation.affects(it.zone, setOf("hanche", "genou")) }) blocks += "Douleur active de hanche, aine, ischio-jambiers ou genou : étirement suspendu."
        if (blocks.isNotEmpty()) return Report(null, blocks.distinct(), emptyList(), emptyList(), notes)
        val zone = input.settings.timeZoneId?.let { runCatching { ZoneId.of(it) }.getOrNull() }
            ?: return blocked("Déclare ton fuseau pour vérifier les plafonds par jour et par semaine.")
        val sides = if (request.axis == "flexion") listOf("left", "right") else listOf<String?>(null)
        val related = journal.tests.filter { it.protocol == p.id }
        if (related.groupBy { it.id }.values.any { it.distinct().size > 1 }) return blocked("Des révisions contradictoires d’un même test doivent être corrigées.")
        val eligible = related.filter { t -> t.at in 0..now && D35ManualProtocols.qualified(pack, t) != null }
        val bySide = sides.associateWith { side -> eligible.filter {
            it.conditions?.manual == ManualProtocolConditions(p.id, axis = request.axis, side = side, surface = request.surface)
        }.distinctBy { it.id }.sortedWith(compareBy<TestResult> { it.at }.thenBy { it.id }) }
        if (bySide.values.any { it.isEmpty() }) return blocked(
            if (request.axis == "flexion") "La routine bilatérale exige un premier test comparable de chaque jambe avant ; aucun côté n’est déduit de l’autre." else "Le premier test comparable de cet axe est requis.",
            sides.map { "Mesurer ${p.id} v${p.version} : ${conditionsDescription(request.axis, it, request.surface)}. Cinq minutes d'échauffement, trois essais, meilleure distance conservée." },
            setOf(p.id))
        if (bySide.values.any { rows -> rows.groupBy { it.at }.values.any { same -> same.map { it.value }.distinct().size > 1 } })
            return blocked("Deux mesures comparables de même date se contredisent ; corrige le journal.")
        val doses = bySide.values.map { rows ->
            var anchor = rows.first(); var seconds = 30
            rows.drop(1).forEach { test ->
                if (java.time.temporal.ChronoUnit.DAYS.between(Instant.ofEpochMilli(anchor.at).atZone(zone).toLocalDate(),
                        Instant.ofEpochMilli(test.at).atZone(zone).toLocalDate()) >= 28 && test.value < anchor.value) {
                    seconds = (seconds + 15).coerceAtMost(60); anchor = test
                }
            }
            seconds
        }
        val seconds = doses.minOrNull()!! // Bilateral routine never progresses from one improved side alone.
        val exposure = exposureBlockers(journal, now, now, poses, seconds)
        if (exposure.isNotEmpty()) return Report(null, exposure, emptyList(), emptyList(), notes)
        val base = pack.templates.singleOrNull { it.id == "mobility" } ?: return blocked("Échauffement et retour au calme du moteur de mobilité absents.")
        val id = "d35-hip-${request.axis}"
        val main = poses.map { pose ->
            val exercise = pack.exercises.single { it.id == pose }
            Step("$id-$pose", pose, Block.MAIN, 3, seconds = seconds, rest = 0, perSide = exercise.unilateral,
                instruction = exercise.technique.execution + " $seconds s par série${if (exercise.unilateral) " et par côté" else ""}. Repos libre, aucune durée imposée. Arrête si la douleur dépasse 3 sur 10 ou devient vive ou articulaire.",
                purpose = "Méthode hanche D35, axe ${request.axis}, sol ${request.surface}. Statique, sans mouvement balistique.")
        }
        val plan = Plan(id, "Mobilité de hanche · ${request.axis}", "mobility",
            base.steps.filter { it.block == Block.WARMUP }.map { it.copy(id = "$id-${it.id}") } + main +
                base.steps.filter { it.block == Block.COOLDOWN }.map { it.copy(id = "$id-${it.id}") },
            notes + "Reteste cet axe toutes les quatre semaines ; progression commune au plus faible des côtés comparables.", pack = pack.version)
        val engine = Engine(pack, Clock.fixed(Instant.ofEpochMilli(now), ZoneOffset.UTC))
        val errors = Validator(pack).errors(plan, input.equipment) + plan.steps.flatMap { engine.stepSafetyErrors(it, input, false) }
        if (errors.isNotEmpty()) return Report(null, errors.distinct(), emptyList(), emptyList(), notes)
        return Report(plan, emptyList(), bySide.values.flatten().map { SourceRef("test", it.id, null, it.at) }.distinct(),
            listOf("Retester ${p.id} v${p.version} toutes les quatre semaines, mêmes côtés et même sol."), notes)
    }
    /** Rechecks actual and already PLANNED exposure on the explicitly selected date, not a simulated future journal. */
    fun placementBlockers(plan: Plan, journal: SelfJournal, now: Long, startAt: Long): List<String> {
        val poses = when (plan.id) {
            "d35-hip-flexion" -> listOf("hamstring_stretch", "couch_stretch")
            "d35-hip-abduction" -> listOf("adductor_straddle_stretch")
            else -> return listOf("La prescription ne correspond pas à une méthode hanche D35.")
        }
        val main = plan.steps.filter { it.block == Block.MAIN }
        val seconds = main.mapNotNull { it.seconds }.distinct().singleOrNull()
        if (seconds == null || seconds !in setOf(30, 45, 60) || main.map { it.exercise }.toSet() != poses.toSet() ||
            main.size != poses.size || main.any { it.sets != 3 })
            return listOf("La prescription dépasse les bornes exactes de la méthode hanche D35.")
        if (startAt < now) return listOf("Choisir une date future avant de vérifier les plafonds D35.")
        return exposureBlockers(journal, now, startAt, poses, seconds)
    }

    private fun exposureBlockers(journal: SelfJournal, now: Long, scheduledAt: Long, poses: List<String>, seconds: Int): List<String> {
        val input = journal.input
        val zone = input.settings.timeZoneId?.let { runCatching { ZoneId.of(it) }.getOrNull() }
            ?: return listOf("Déclare ton fuseau pour vérifier les plafonds par jour et par semaine.")
        val parsed = runCatching { journal.entries.filter { it.kind == "activity" && !it.deleted }
            .map { Codec.json.decodeFromString<Activity>(it.payload) } }.getOrNull()
            ?: return listOf("Une activité canonique est illisible ; les plafonds ne sont pas évaluables.")
        if ((input.activities + parsed).groupBy { it.id }.values.any { it.distinct().size > 1 })
            return listOf("Des révisions contradictoires d’une activité empêchent la vérification des plafonds.")
        val activities = (input.activities + parsed).distinctBy { it.id }
        val day = Instant.ofEpochMilli(scheduledAt).atZone(zone).toLocalDate()
        val week = day.minusDays((day.dayOfWeek.value - 1).toLong())
        var sessions = 0
        val totals = poses.associateWith { 0L }.toMutableMap()
        for (a in activities) {
            val at = Instant.ofEpochMilli(a.at).atZone(zone).toLocalDate()
            val observed = ActivityFacts.isObserved(a)
            val planned = ActivityFacts.isIntent(a)
            val actual = a.sets.filter { it.exercise in poses && it.at in 0..now }
            val relevant = if (observed) a.at <= now && actual.isNotEmpty() else planned && a.targets.any { it.exercise in poses }
            if (!relevant) continue
            if (if (observed) actual.any { set -> Instant.ofEpochMilli(set.at).atZone(zone).toLocalDate().let { it >= week && it < week.plusDays(7) } }
                else at >= week && at < week.plusDays(7)) sessions++
            if (observed) for (set in actual.filter { Instant.ofEpochMilli(it.at).atZone(zone).toLocalDate() == day }) {
                val duration = set.seconds ?: return listOf("Durée réalisée inconnue : le plafond journalier de cette position ne peut pas être vérifié.")
                if (duration < 0) return listOf("Durée réalisée invalide ; corrige le journal avant de vérifier les plafonds.")
                totals[set.exercise] = totals.getValue(set.exercise) + duration
            } else if (at == day) for (step in a.targets.filter { it.exercise in poses }) {
                val duration = step.seconds ?: return listOf("Durée prévue inconnue : le plafond journalier ne peut pas être vérifié.")
                if (duration <= 0 || step.sets <= 0) return listOf("Dose prévue invalide ; corrige l’activité avant de vérifier les plafonds.")
                totals[step.exercise] = totals.getValue(step.exercise) + duration.toLong() * step.sets
            }
        }
        if (sessions >= 6) return listOf("Six séances de cet axe sont déjà réalisées ou prévues cette semaine ; aucune séance supplémentaire.")
        if (totals.any { it.value + 3L * seconds > 180 }) return listOf("La position dépasserait 180 s aujourd’hui ; aucune dose n’est réduite ou ajoutée en silence.")
        return emptyList()
    }

}
