package com.programmesport.experience.copilot

import com.programmesport.ActivityState
import com.programmesport.GoalStatus
import com.programmesport.ReviewState
import com.programmesport.experience.journal.SportNames
import com.programmesport.experience.timeline.LifeTimeline
import com.programmesport.experience.timeline.Nature
import com.programmesport.experience.timeline.TimelineRef
import java.time.Instant
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale

/**
 * P2 — le brief du matin. Ce que l'application juge digne d'attention à l'ouverture de Jour, rangé par nature :
 * un fait arrivé, une échéance qui approche, une séance prévue, une possibilité compatible, une décision qui attend.
 * Quand rien de neuf ne mérite d'interrompre, le brief le dit en une ligne ([BriefScene.quiet]).
 *
 * Le moteur compose les faits et les chiffres. Un modèle de langage, s'il est là, peut seulement reformuler la phrase
 * d'ouverture ([BriefScene.leadFr]) ; il ne choisit ni les éléments ni les nombres. Sans modèle, le brief est complet.
 */
enum class BriefNature(val labelFr: String) {
    DECISION("Décision en attente"),
    HAPPENED("Arrivé"),
    PLANNED("Prévu"),
    APPROACHING("Approche"),
    POSSIBLE("Possible"),
}

data class BriefItem(
    val id: String,
    val nature: BriefNature,
    val titleFr: String,
    val detailFr: String,
    /** Le « Pourquoi » : les faits qui fondent l'élément, chacun avec sa source. */
    val why: List<Known>,
    /** L'objet qui se questionne et s'ouvre. */
    val node: SelfNode?,
    /** L'action directe, s'il y en a une (aucune n'écrit). */
    val action: AskAction?,
    val actionFr: String?,
)

data class BriefScene(
    val items: List<BriefItem>,
    /** Éléments écartés pour rester bref (dits, jamais cachés). */
    val moreCount: Int,
    val quiet: Boolean,
    val leadFr: String,
    /** Le dernier fait connu, pour ancrer même un brief calme. */
    val lastFactFr: String?,
    val composedByFr: String = AskComposer.NO_MODEL_FR,
)

object MorningBrief {
    const val MAX = 3
    private val FR = Locale.FRENCH
    private val DAY = DateTimeFormatter.ofPattern("EEEE d MMMM", FR)
    private val HM = DateTimeFormatter.ofPattern("HH:mm")

    fun compose(w: SelfWorld): BriefScene {
        val today = w.today
        val all = mutableListOf<BriefItem>()
        val facts = w.facts.sortedByDescending { it.at }

        // Décisions : ce qui attend un geste de la personne.
        w.activities.filter { it.reviewState == ReviewState.TO_REVIEW && it.state != ActivityState.CANCELLED }.let { review ->
            if (review.isNotEmpty()) {
                val first = review.maxBy { it.at }
                all += BriefItem("decision-review", BriefNature.DECISION,
                    if (review.size == 1) "Un import attend ta vérification" else "${review.size} imports attendent ta vérification",
                    "${SportNames.fr(first.sport)} du ${DAY.format(w.day(first.at))}" + if (review.size > 1) " et ${review.size - 1} autre${if (review.size > 2) "s" else ""}" else "",
                    review.take(3).map { Known("${SportNames.fr(it.sport)} · ${DAY.format(w.day(it.at))} · import à vérifier", it.sources.firstOrNull()?.name ?: "Import", SelfNode.Activity(it.id)) },
                    SelfNode.Activity(first.id), AskAction.Open(SelfNode.Activity(first.id)), "Vérifier")
            }
        }
        w.goals.filter { (it.status == GoalStatus.ACTIVE) && it.deadline != null && w.day(it.deadline!!).isBefore(today) }.forEach { g ->
            val late = ChronoUnit.DAYS.between(w.day(g.deadline!!), today)
            all += BriefItem("decision-goal-${g.id}", BriefNature.DECISION, "« ${g.name} » a dépassé son échéance",
                "Depuis $late jour${if (late > 1) "s" else ""} : prolonger, terminer ou mettre en pause ?",
                listOf(Known("Échéance : ${DAY.format(w.day(g.deadline!!))}", "Objectif saisi", SelfNode.Goal(g.id))),
                SelfNode.Goal(g.id), AskAction.Open(SelfNode.Goal(g.id)), "Décider")
        }
        val pains = w.activePains()
        if (pains.isNotEmpty()) {
            val conflicting = w.future.filter { it.day == today && (it.nature == Nature.PLANNED || it.nature == Nature.PROPOSED) }
            pains.filter { it.reviewAt != null && it.reviewAt!! <= w.now }.forEach { p ->
                all += BriefItem("decision-pain-${p.id}", BriefNature.DECISION, "Ta douleur (${p.zone}) devait être revue",
                    "Toujours active ? Le Coach continue d'en tenir compte tant qu'elle l'est.",
                    listOf(Known("Déclarée le ${DAY.format(w.day(p.at))}" + (p.intensity?.let { " · $it/10" } ?: ""), "Déclaré"),
                        Known("Revue prévue le ${DAY.format(w.day(p.reviewAt!!))}", "Déclaré")) +
                        conflicting.map { Known("Aujourd'hui : ${it.titleFr} (${it.nature.labelFr.lowercase()})", it.sourceFr) },
                    null, AskAction.NotePain(p.zone), "Mettre à jour")
            }
        }

        // Faits arrivés depuis hier matin.
        val since = today.minusDays(1)
        facts.filter { !w.day(it.at).isBefore(since) }.take(2).forEach { a ->
            val secs = (a.activeDuration ?: a.duration)?.takeIf { it > 0 }
            val d = w.day(a.at)
            all += BriefItem("happened-${a.id}", BriefNature.HAPPENED,
                (if (d == today) "Aujourd'hui" else "Hier") + " : ${SportNames.fr(a.sport)}",
                listOfNotNull(secs?.let(LifeTimeline::durationFr) ?: LifeTimeline.UNKNOWN_DURATION_FR, a.distanceM?.takeIf { it > 0 }?.let(LifeTimeline::distanceFr),
                    a.sets.size.takeIf { it > 0 }?.let { "$it séries" }).joinToString(" · "),
                listOf(Known("${SportNames.fr(a.sport)} · ${DAY.format(d)} à ${HM.format(java.time.Instant.ofEpochMilli(a.at).atZone(w.zone))}",
                    a.sources.firstOrNull()?.let { AskComposer.originFr(it.origin) + " · " + it.name } ?: "Journal", SelfNode.Activity(a.id))),
                nodeOf(a.id, w), AskAction.Open(nodeOf(a.id, w)), "Voir")
        }
        // Une longue absence est aussi un fait, dit sans reproche.
        val last = facts.firstOrNull()
        if (last != null) {
            val gap = ChronoUnit.DAYS.between(w.day(last.at), today)
            if (gap >= 10) all += BriefItem("happened-gap", BriefNature.HAPPENED, "Dernière activité il y a $gap jours",
                "${SportNames.fr(last.sport)}, le ${DAY.format(w.day(last.at))}",
                listOf(Known("Aucune activité observée depuis le ${DAY.format(w.day(last.at))}", "Journal", SelfNode.Activity(last.id))),
                SelfNode.Period(w.day(last.at), today.plusDays(1)), AskAction.OpenTimeline(w.day(last.at)), "Voir dans le Fil")
        }

        // Le prévu et le possible, aujourd'hui.
        w.future.filter { it.day == today && it.nature == Nature.PLANNED }.take(2).forEach { e ->
            all += BriefItem("planned-${e.id}", BriefNature.PLANNED, com.programmesport.SessionTitlePresentation.title(e.titleFr), sessionTimeFr(e, w), listOf(Known("${e.titleFr} · ${e.detailFr}", e.sourceFr)),
                null, AskAction.OpenPlanning, "Planning")
        }
        w.future.filter { it.day == today && it.nature == Nature.PROPOSED }.take(1).forEach { e ->
            val ref = e.ref as? TimelineRef.ProposalRef
            val restricted = pains.isNotEmpty()
            all += BriefItem("possible-${e.id}", BriefNature.POSSIBLE, com.programmesport.SessionTitlePresentation.title(e.titleFr), sessionTimeFr(e, w),
                listOf(Known(e.sourceFr.removePrefix("Coach · "), "Coach"), Known(e.detailFr, "Planning")) +
                    pains.map { Known("Douleur active (${it.zone}) prise en compte par le Coach", "Déclaré") },
                null, ref?.planId?.let { AskAction.PreviewPlan(it) } ?: AskAction.OpenPlanning, if (restricted) "Voir les adaptations" else "Voir la séance")
        }

        // Ce qui approche : échéances sous 21 jours.
        w.goals.filter { it.status == GoalStatus.ACTIVE && it.deadline != null }.mapNotNull { g ->
            val d = ChronoUnit.DAYS.between(today, w.day(g.deadline!!)); if (d in 0..21) g to d else null
        }.sortedBy { it.second }.take(2).forEach { (g, d) ->
            val tests = w.tests.filter { it.protocol == g.metric }
            all += BriefItem("approaching-${g.id}", BriefNature.APPROACHING, "« ${g.name} »",
                if (d == 0L) "Échéance aujourd'hui" else "Échéance dans $d jour${if (d > 1) "s" else ""}",
                listOf(Known("Échéance : ${DAY.format(w.day(g.deadline!!))}", "Objectif saisi", SelfNode.Goal(g.id))) +
                    (tests.maxByOrNull { it.at }?.let { listOf(Known("Dernier test : ${AskComposer.num(it.value)} le ${DAY.format(w.day(it.at))}", "Test enregistré", SelfNode.Test(it.id))) }
                        ?: listOf(Known("Aucun test enregistré pour cet objectif", "Journal"))),
                SelfNode.Goal(g.id), AskAction.Open(SelfNode.Goal(g.id)), "Ouvrir")
        }

        // L'absence prolongée passe après tout ce qui est daté : elle informe, elle n'interrompt pas.
        val ranked = all.sortedWith(compareBy({ it.nature.ordinal }, { it.id == "happened-gap" }))
        val items = ranked.take(MAX)
        val quiet = items.isEmpty()
        val lastFact = last?.let { "Dernier fait : ${SportNames.fr(it.sport)}, ${DAY.format(w.day(it.at))}" }
        val lead = when {
            items.isEmpty() && last == null -> "Ton journal est vide : rien ne mérite encore de t'interrompre. La première séance enregistrée nourrira ce brief."
            items.isEmpty() -> "Rien de nouveau ne mérite de t'interrompre ce matin."
            items.first().nature == BriefNature.DECISION -> "Une décision t'attend."
            items.any { it.nature == BriefNature.PLANNED } -> "Ta journée a un rendez-vous."
            items.any { it.nature == BriefNature.POSSIBLE } -> "Une séance est possible aujourd'hui."
            else -> "Voici ce qui a bougé."
        }
        return BriefScene(items, ranked.size - items.size, quiet, lead, lastFact)
    }

    private fun sessionTimeFr(event: com.programmesport.experience.timeline.TimelineEvent, world: SelfWorld): String {
        val start = Instant.ofEpochMilli(event.at).atZone(world.zone)
        fun clock(at: java.time.ZonedDateTime) = "${at.hour} h" + if (at.minute == 0) "" else " ${at.minute.toString().padStart(2, '0')}"
        val planId = (event.ref as? TimelineRef.ProposalRef)?.planId
        val seconds = event.seconds?.takeIf { it > 0 } ?: planId?.let { world.plans[it] }?.takeIf { it.steps.isNotEmpty() }?.let { com.programmesport.PlanDurationPresentation.seconds(it).toLong() }?.takeIf { it > 0 }
        return if (seconds == null) clock(start) else "${clock(start)} – ${clock(start.plusSeconds(seconds))} · ${com.programmesport.HumanDuration.seconds(seconds)}"
    }

    /** Une séance guidée achevée se questionne comme séance ; une activité libre comme activité. */
    fun nodeOf(id: String, w: SelfWorld): SelfNode = if (w.sessions.any { it.id == id && it.finished != null }) SelfNode.Session(id) else SelfNode.Activity(id)
}

/**
 * L'orbe incarne l'intelligence : son aspect dit ce qui est réellement prêt, son toucher fait la chose la plus utile.
 * L'intention est calculée sans modèle ; une génération locale ne change que l'aspect ([OrbMood.GENERATING]), jamais le geste.
 */
enum class OrbMood(val descriptionFr: String) {
    LIVE("Séance en cours"),
    DECISION("Une décision t'attend"),
    RECOMMENDATION("Une séance est prête"),
    PREPARING("Le moteur prépare sa proposition"),
    GENERATING("L'Assistant rédige"),
    /** Le planning a un avenir mais rien aujourd'hui : un vrai jour de repos (sarcelle), sans pression. */
    REST("Jour de repos"),
    QUIET("Rien n'attend"),
}

sealed interface OrbTap {
    /** Reprendre la séance en cours : immédiat, quel que soit l'état du moteur ou du modèle. */
    data object Resume : OrbTap
    /** Lancer ou prévisualiser la séance du jour (comportement historique de l'orbe). */
    data object StartToday : OrbTap
    data class Open(val action: AskAction) : OrbTap
}

data class OrbIntent(val mood: OrbMood, val tap: OrbTap, val labelFr: String, val detailFr: String?)

object OrbIntents {
    /**
     * [liveLabel] non nul : une séance est en cours, rien ne passe devant. [brief] null : le moteur calcule encore
     * (PREPARING) — le toucher reste celui de toujours, la préparation ne bloque rien.
     */
    /**
     * L'orbe-humeur (DIRECTION-CLAUDE §8.2) : en plus du brief, le planning réel de [world]. Une séance prévue
     * aujourd'hui compte comme une séance proposée (braise) ; un jour sans rien au planning qui connaît pourtant la suite
     * est un repos (sarcelle) ; la veille au soir, le toucher montre la séance de demain. Aucun score : seulement ces faits.
     */
    fun of(liveLabel: String?, brief: BriefScene?, generating: Boolean, world: SelfWorld?): OrbIntent {
        val base = of(liveLabel, brief, false)
        val refined = if (world == null || base.mood !in setOf(OrbMood.QUIET, OrbMood.RECOMMENDATION)) base else {
            val planned = brief?.items?.firstOrNull { it.nature == BriefNature.PLANNED }
            val tomorrow = Tomorrow.preview(world)
            when {
                base.mood == OrbMood.RECOMMENDATION -> base
                planned != null -> OrbIntent(OrbMood.RECOMMENDATION, OrbTap.Open(planned.action ?: AskAction.OpenPlanning), "Voir la séance prévue", planned.titleFr)
                Tomorrow.restDay(world) -> OrbIntent(OrbMood.REST, tomorrow?.let { OrbTap.Open(it.action) } ?: OrbTap.Open(AskAction.OpenPlanning),
                    if (tomorrow != null) "Voir la séance de demain" else "Voir le planning",
                    tomorrow?.let { "Demain ${it.whenFr} : ${it.titleFr}" } ?: "Rien de prévu aujourd'hui")
                tomorrow != null -> OrbIntent(base.mood, OrbTap.Open(tomorrow.action), "Voir la séance de demain", "Demain ${tomorrow.whenFr} : ${tomorrow.titleFr}")
                else -> base
            }
        }
        return if (generating) refined.copy(mood = OrbMood.GENERATING) else refined
    }

    fun of(liveLabel: String?, brief: BriefScene?, generating: Boolean): OrbIntent {
        if (liveLabel != null) return OrbIntent(OrbMood.LIVE, OrbTap.Resume, "Reprendre la séance", liveLabel)
        val base = when {
            brief == null -> OrbIntent(OrbMood.PREPARING, OrbTap.StartToday, "Lancer la séance du jour", OrbMood.PREPARING.descriptionFr)
            else -> {
                val decision = brief.items.firstOrNull { it.nature == BriefNature.DECISION && it.action != null }
                val possible = brief.items.firstOrNull { it.nature == BriefNature.POSSIBLE }
                when {
                    decision != null -> OrbIntent(OrbMood.DECISION, OrbTap.Open(decision.action!!), decision.actionFr ?: "Ouvrir", decision.titleFr)
                    possible != null -> OrbIntent(OrbMood.RECOMMENDATION, possible.action?.let { OrbTap.Open(it) } ?: OrbTap.StartToday,
                        "Voir la séance proposée", possible.titleFr)
                    else -> OrbIntent(OrbMood.QUIET, OrbTap.StartToday, "Lancer la séance du jour", null)
                }
            }
        }
        return if (generating) base.copy(mood = OrbMood.GENERATING) else base
    }
}
