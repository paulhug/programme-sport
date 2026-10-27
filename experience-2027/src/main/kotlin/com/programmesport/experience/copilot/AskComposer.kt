package com.programmesport.experience.copilot

import com.programmesport.Activity
import com.programmesport.ActivityFacts
import com.programmesport.ActivityState
import com.programmesport.Goal
import com.programmesport.GoalStatus
import com.programmesport.LoadKind
import com.programmesport.Observation
import com.programmesport.Origin
import com.programmesport.Pack
import com.programmesport.Pain
import com.programmesport.ReviewState
import com.programmesport.RunningRoute
import com.programmesport.Session
import com.programmesport.SetResult
import com.programmesport.TestResult
import com.programmesport.anatomy.ExerciseAnatomyCatalog
import com.programmesport.anatomy.MuscleRole
import com.programmesport.anatomy.StructureId
import com.programmesport.experience.journal.SportNames
import com.programmesport.experience.timeline.LifeTimeline
import com.programmesport.experience.timeline.Nature
import com.programmesport.experience.timeline.TimelineEvent
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale

/** Ce que l'application sait, tel quel : l'instantané du journal et des catalogues, rien de calculé ailleurs. */
data class SelfWorld(
    val activities: List<Activity> = emptyList(),
    val sessions: List<Session> = emptyList(),
    val goals: List<Goal> = emptyList(),
    val tests: List<TestResult> = emptyList(),
    val pains: List<Pain> = emptyList(),
    val observations: List<Observation> = emptyList(),
    val routes: List<RunningRoute> = emptyList(),
    val pack: Pack? = null,
    val anatomy: ExerciseAnatomyCatalog? = null,
    /** Accès Santé du Copilote accordé par la personne (réglage existant). Sans lui, aucune mesure n'est lue. */
    val healthAllowed: Boolean = false,
    /** Intentions du planning réel (prévu, proposé), telles que le Fil du temps les lit. */
    val future: List<TimelineEvent> = emptyList(),
    val now: Long,
    val zone: ZoneId,
    /** Plans réels des séances proposées (identifiant → plan), pour dire ce qu'une séance à venir sollicitera. */
    val plans: Map<String, com.programmesport.Plan> = emptyMap(),
    val knowledge:com.programmesport.experience.self.SelfKnowledgePresentation?=null,
) {
    val facts: List<Activity> get() = activities.filter(ActivityFacts::isObserved)
    fun day(at: Long): LocalDate = Instant.ofEpochMilli(at).atZone(zone).toLocalDate()
    val today: LocalDate get() = day(now)
    fun exerciseFr(id: String): String = pack?.exercises?.firstOrNull { it.id == id }?.fr ?: id.replace('_', ' ').replaceFirstChar { it.uppercase() }
    fun testFr(protocol: String): String = pack?.tests?.firstOrNull { it.id == protocol }?.name ?: protocol
    fun activePains(): List<Pain> = pains.filter { it.status == "active" && (it.until == null || it.until!! > now) }
}

/**
 * P1 — « Tout objet peut se questionner ». Pour l'objet touché, le compositeur dit ce que l'application sait (avec ses
 * sources), ce qu'elle ne sait pas, et au plus trois intentions situées : une question, une explication, une action
 * préparée. Les questions changent avec la situation de l'objet (objectif en retard ou proche, muscle le plus sollicité,
 * séance achevée, itinéraire exigeant) mais la forme reste la même partout.
 *
 * Pur : aucune lecture, aucune écriture, aucun modèle. Chaque chiffre vient de l'instantané.
 */
object AskComposer {
    private val FR = Locale.FRENCH
    private val DAY = DateTimeFormatter.ofPattern("d MMMM yyyy", FR)
    private val SHORT = DateTimeFormatter.ofPattern("d MMM", FR)
    const val NO_MODEL_FR = "Réponse du moteur, sans modèle de langage."

    fun scene(node: SelfNode, w: SelfWorld): AskScene = when (node) {
        is SelfNode.Goal -> goal(node, w)
        is SelfNode.Session -> session(node, w)
        is SelfNode.Exercise -> exercise(node, w)
        is SelfNode.Muscle -> muscle(node, w)
        is SelfNode.SetRecord -> set(node, w)
        is SelfNode.Activity -> activity(node, w)
        is SelfNode.Route -> route(node, w)
        is SelfNode.Test -> test(node, w)
        is SelfNode.HealthMetric -> health(node, w)
        is SelfNode.Period -> period(node, w)
    }.let { scene ->
        if(scene.intents.isEmpty()) scene else scene.copy(context=when(node) {
            is SelfNode.Exercise, is SelfNode.Muscle, is SelfNode.Session, is SelfNode.SetRecord, is SelfNode.Test, is SelfNode.Route ->
                CopilotContext(node.key.substringBefore(':'),node.key.substringAfter(':'))
            else -> scene.context
        })
    }

    // ── Objectif ────────────────────────────────────────────────────────────────────────────────────────────────
    private fun goal(n: SelfNode.Goal, w: SelfWorld): AskScene {
        val g = w.goals.firstOrNull { it.id == n.id } ?: return missing(n, "Objectif", "Cet objectif n'existe plus dans le journal.")
        val days = g.deadline?.let { ChronoUnit.DAYS.between(w.today, w.day(it)) }
        val active = g.status == GoalStatus.ACTIVE || g.status == GoalStatus.MAINTAIN
        val situation = when {
            !active -> "Objectif ${statusFr(g.status)}"
            days == null -> "Sans échéance"
            days < 0 -> "Échéance dépassée de ${-days} jour" + plural(-days)
            days == 0L -> "Échéance aujourd'hui"
            days <= 28 -> "Échéance dans $days jour" + plural(days)
            else -> "Échéance le ${DAY.format(w.day(g.deadline!!))}"
        }
        val tests = w.tests.filter { it.protocol == g.metric }.sortedBy { it.at }
        val pains = w.activePains()
        val known = buildList {
            add(Known("Cible : ${target(g)}", "Objectif saisi", n))
            g.deadline?.let { add(Known("Échéance : ${DAY.format(w.day(it))}", "Objectif saisi", n)) }
            g.baseline?.let { add(Known("Point de départ : ${num(it)} ${g.unit}", "Objectif saisi", n)) }
            tests.lastOrNull()?.let { add(Known("Dernier test : ${num(it.value)} le ${DAY.format(w.day(it.at))}", "Test enregistré", SelfNode.Test(it.id))) }
            pains.forEach { add(Known("Douleur active déclarée : ${it.zone}" + (it.intensity?.let { i -> " ($i/10)" } ?: ""), "Déclaré", null)) }
        }
        val unknown = buildList {
            if (tests.isEmpty()) add("Aucun test du journal ne mesure cet objectif : l'écart à la cible n'est pas connu.")
            if (g.deadline == null) add("Sans échéance, aucun rythme n'est attendu.")
        }
        val progress: LiveCard = when {
            tests.size >= 2 -> LiveCard.Trend("Tes tests pour cet objectif", g.unit, tests.map { TrendPoint(w.day(it.at), it.value, num(it.value), SelfNode.Test(it.id)) },
                "Tests enregistrés · ${tests.size}", tests.map { SelfNode.Test(it.id) }, g.target?.let { "Cible : ${num(it)} ${g.unit}" }, g.lowerIsBetter == true)
            tests.size == 1 -> LiveCard.Figures("Où tu en es", listOfNotNull(Figure(num(tests[0].value), g.unit + " au dernier test"),
                g.target?.let { Figure(num(it), g.unit + " visés") }, days?.takeIf { it >= 0 }?.let { Figure("$it", "jours restants") }),
                "Test du ${DAY.format(w.day(tests[0].at))}", listOf(SelfNode.Test(tests[0].id)), "Un seul test : aucune tendance n'est tracée.")
            else -> LiveCard.Unknown("Où tu en es", "Aucun test enregistré ne mesure cet objectif.", listOf("un test du protocole de l'objectif"),
                AskAction.OpenTests, "Passer un test")
        }
        val question = when {
            days != null && days < 0 && active -> AskIntent("goal-late", AskKind.QUESTION, "Pourquoi suis-je en retard ?", progress,
                "Mon objectif « ${g.name} » a dépassé son échéance. Qu'est-ce que les faits disent de l'écart ?")
            days != null && days in 0..28 -> AskIntent("goal-close", AskKind.QUESTION, "Suis-je prêt pour l'échéance ?", progress,
                "Mon objectif « ${g.name} » arrive dans $days jours. Où en suis-je d'après mes tests ?")
            else -> AskIntent("goal-where", AskKind.QUESTION, "Où en suis-je ?", progress, "Où en suis-je sur mon objectif « ${g.name} » ?")
        }
        val explain = if (pains.isNotEmpty()) AskIntent("goal-pain", AskKind.EXPLAIN, "Ma douleur est-elle compatible ?",
            LiveCard.Figures("Ce que le Coach restreint", pains.map { p -> Figure(p.zone, (p.rules.joinToString(", ") { ruleFr(it) }.ifEmpty { "aucune règle déclarée" })) },
                "Douleurs déclarées · ${pains.size}", emptyList(),
                "L'application ne juge pas une compatibilité médicale : elle applique les restrictions que tu as déclarées."),
            "J'ai une douleur active (${pains.joinToString { it.zone }}). Comment mon objectif « ${g.name} » en tient-il compte ?")
        else AskIntent("goal-plan", AskKind.EXPLAIN, "Comment le planning le sert-il ?", servingCard(g, w),
            "Comment mes prochaines séances servent-elles l'objectif « ${g.name} » ?")
        val action = when {
            days != null && days < 0 && active -> AskIntent("goal-decide", AskKind.ACTION, "Décider : prolonger, terminer ou mettre en pause",
                LiveCard.Prepared("Décision à prendre", listOf("Prolonger l'échéance", "Marquer comme atteint ou abandonné", "Mettre en pause"),
                    "Ouvrir l'objectif", AskAction.Open(n)), "Aide-moi à décider quoi faire de l'objectif « ${g.name} ».")
            else -> AskIntent("goal-adjust", AskKind.ACTION, "Ajuster l'objectif", LiveCard.Prepared("Ajustement", listOf("Changer la cible ou l'échéance", "Mettre en pause"),
                "Ouvrir l'objectif", AskAction.Open(n)), "Je voudrais ajuster l'objectif « ${g.name} ».")
        }
        return AskScene(n, g.name, "Objectif", situation, known, unknown, listOf(question, explain, action),
            tests.takeLast(2).map { Neighbour("Test du ${SHORT.format(w.day(it.at))}", SelfNode.Test(it.id)) },
            CopilotContext("goal", g.id))
    }

    private fun servingCard(g: Goal, w: SelfWorld): LiveCard {
        val serving = w.future.filter { it.nature == Nature.PROPOSED || it.nature == Nature.PLANNED }.take(4)
        return if (serving.isEmpty()) LiveCard.Unknown("Ce qui le sert", "Aucune séance n'est prévue ni proposée sur l'horizon du planning.",
            remedy = AskAction.OpenPlanning, remedyFr = "Ouvrir le planning")
        else LiveCard.Figures("Les prochaines séances", serving.map { Figure(SHORT.format(it.day), it.titleFr + " · " + it.nature.labelFr.lowercase()) },
            "Planning · ${serving.size} à venir", noteFr = "Le planning ne dit pas toujours quel objectif chaque séance sert.")
    }

    // ── Séance achevée ──────────────────────────────────────────────────────────────────────────────────────────
    private fun session(n: SelfNode.Session, w: SelfWorld): AskScene {
        val s = w.sessions.firstOrNull { it.id == n.id } ?: return missing(n, "Séance", "Cette séance n'existe plus dans le journal.")
        val day = w.day(s.started)
        val planned = s.plan.steps.sumOf { it.sets }
        val previous = w.sessions.filter { it.id != s.id && it.finished != null && it.plan.name == s.plan.name && it.started < s.started }.maxByOrNull { it.started }
        val known = listOfNotNull(
            Known("${DAY.format(day)} · ${s.actual.size} série${plural(s.actual.size)} sur $planned prévue${plural(planned)}", "Journal de séance", n),
            s.finished?.let { Known("Durée : ${LifeTimeline.durationFr((it - s.started) / 1000)}", "Horodatage de la séance", n) },
            previous?.let { Known("Même séance le ${DAY.format(w.day(it.started))}", "Journal de séance", SelfNode.Session(it.id)) },
        )
        val compare: LiveCard = if (previous == null) LiveCard.Unknown("Comparer avec la dernière fois", "C'est la première fois que cette séance est enregistrée.")
        else {
            val a = s.actual.size; val b = previous.actual.size; val top = maxOf(a, b, 1).toFloat()
            LiveCard.Comparison("Séries réalisées", listOf(Bar("Le ${SHORT.format(w.day(previous.started))}", "$b", b / top, false, SelfNode.Session(previous.id)),
                Bar("Cette fois", "$a", a / top, true, n)), "Journal de séance · 2 séances", listOf(n, SelfNode.Session(previous.id)),
                volumeNote(s, previous))
        }
        val body = bodyCard("Ce que la séance a sollicité", listOf(s), w)
        val scene = AskScene(n, s.plan.name, "Séance", if (s.finished != null) "Achevée le ${DAY.format(day)}" else "En cours",
            known, if (w.anatomy == null) listOf("Sans fiche anatomique, la sollicitation musculaire n'est pas estimée.") else emptyList(),
            listOf(
                AskIntent("session-compare", AskKind.QUESTION, "Comparer avec la dernière fois", compare, "Compare ma séance « ${s.plan.name} » avec la précédente."),
                AskIntent("session-body", AskKind.EXPLAIN, "Ce qu'elle a fait travailler", body, "Explique-moi ce que la séance « ${s.plan.name} » a fait travailler."),
                AskIntent("session-redo", AskKind.ACTION, "Refaire cette séance", LiveCard.Prepared("Refaire « ${s.plan.name} »",
                    listOf("${s.plan.steps.size} étapes, $planned séries"), "Voir l'aperçu", AskAction.PreviewPlan(s.plan.id)), "Puis-je refaire la séance « ${s.plan.name} » bientôt ?"),
            ),
            s.actual.map { it.exercise }.distinct().take(4).map { Neighbour(w.exerciseFr(it), SelfNode.Exercise(it)) } +
                listOfNotNull(previous?.let { Neighbour("La précédente", SelfNode.Session(it.id)) }),
            CopilotContext("activity", s.id))
        return scene
    }

    private fun volumeNote(a: Session, b: Session): String? {
        fun vol(s: Session) = s.actual.sumOf { (it.load.kg ?: 0.0) * (it.reps ?: 0) }
        val va = vol(a); val vb = vol(b)
        return if (va > 0 && vb > 0) "Tonnage déclaré : ${num(vb)} kg puis ${num(va)} kg (charge × répétitions, poids du corps exclu)." else null
    }

    // ── Exercice ────────────────────────────────────────────────────────────────────────────────────────────────
    private fun exercise(n: SelfNode.Exercise, w: SelfWorld): AskScene {
        val name = w.exerciseFr(n.id)
        val history = w.sessions.flatMap { s -> s.actual.filter { it.exercise == n.id }.map { s to it } }
        val bySession = history.groupBy { it.first.id }.values.map { rows -> rows.first().first to rows.map { it.second } }.sortedBy { it.first.started }
        val best = bySession.mapNotNull { (s, sets) -> sets.maxByOrNull { it.load.kg ?: 0.0 }?.let { s to it } }
        val loaded = best.filter { it.second.load.kg != null && it.second.load.kg!! > 0 }
        val known = buildList {
            if (history.isNotEmpty()) add(Known("${history.size} série${plural(history.size)} sur ${bySession.size} séance${plural(bySession.size)}", "Journal de séance", n))
            bySession.lastOrNull()?.let { (s, sets) -> add(Known("Dernière fois le ${DAY.format(w.day(s.started))} : ${setFr(sets.last())}", "Journal de séance", SelfNode.Session(s.id))) }
            w.pack?.exercises?.firstOrNull { it.id == n.id }?.let { e -> add(Known("Famille : ${e.type}", "Catalogue d'exercices", n)) }
        }
        val progress: LiveCard = when {
            loaded.size >= 2 -> LiveCard.Trend("Ta meilleure charge par séance", "kg", loaded.map { (s, r) -> TrendPoint(w.day(s.started), r.load.kg!!, setFr(r), SelfNode.Session(s.id)) },
                "Journal de séance · ${loaded.size} séances", loaded.map { SelfNode.Session(it.first.id) })
            bySession.isNotEmpty() -> LiveCard.Figures("Ce que le journal contient", listOf(Figure("${bySession.size}", "séance" + plural(bySession.size)),
                Figure("${history.size}", "série" + plural(history.size))), "Journal de séance",
                noteFr = if (loaded.size < 2) "Moins de deux séances chargées : aucune courbe n'est tracée." else null)
            else -> LiveCard.Unknown("Ta progression", "Aucune série de cet exercice n'est enregistrée.", listOf("une séance qui le contient"))
        }
        val anatomy = w.anatomy?.get(n.id)
        val muscles: LiveCard = if (anatomy == null) LiveCard.Unknown("Les muscles travaillés", "Cet exercice n'a pas de fiche anatomique : aucun muscle n'est attribué.")
        else LiveCard.Body("Les muscles travaillés", anatomy.muscles.entries.sortedBy { it.value }.map { (id, role) ->
            BodyRow("${muscleFr(id, w)} · ${role.labelFr.lowercase()}", roleWeight(role), SelfNode.Muscle(id.value)) },
            "Fiche anatomique de l'exercice", anatomy.muscles.keys.map { SelfNode.Muscle(it.value) }, "Rôles du catalogue, pas une mesure.")
        return AskScene(n, name, "Exercice", bySession.lastOrNull()?.let { "Dernière fois le ${DAY.format(w.day(it.first.started))}" } ?: "Jamais réalisé",
            known, if (history.isEmpty()) listOf("Aucune série enregistrée : ta charge de travail sur cet exercice est inconnue.") else emptyList(),
            listOf(
                AskIntent("exercise-progress", AskKind.QUESTION, if (loaded.size >= 2) "Est-ce que je progresse ?" else "Qu'ai-je déjà fait ?", progress,
                    "Comment évolue mon travail sur l'exercice « $name » ?"),
                AskIntent("exercise-muscles", AskKind.EXPLAIN, "Quels muscles travaille-t-il ?", muscles, "Explique-moi ce que travaille l'exercice « $name »."),
                AskIntent("exercise-open", AskKind.ACTION, "Voir la technique", LiveCard.Prepared("La fiche de « $name »", listOf("Étapes, consignes et erreurs fréquentes"),
                    "Ouvrir la fiche", AskAction.Open(n)), "Quels sont les points clés de technique pour « $name » ?"),
            ),
            anatomy?.muscles?.entries?.sortedBy { it.value }?.take(3)?.map { Neighbour(muscleFr(it.key, w), SelfNode.Muscle(it.key.value)) }.orEmpty(),
            null)
    }

    // ── Muscle ──────────────────────────────────────────────────────────────────────────────────────────────────
    private fun muscle(n: SelfNode.Muscle, w: SelfWorld, days: Int = 7): AskScene {
        val id = StructureId(n.id)
        val name = muscleFr(id, w)
        val catalog = w.anatomy
        val from = w.now - days * 86_400_000L
        val sets = w.sessions.flatMap { s -> s.actual.filter { it.at in from..w.now } }
        val contributions = if (catalog == null) emptyMap() else sets.mapNotNull { r -> catalog[r.exercise]?.muscles?.get(id)?.let { r.exercise to roleWeight(it) } }
            .groupBy({ it.first }, { it.second }).mapValues { it.value.sum() }
        val total = contributions.values.sum()
        val rank = if (catalog == null) null else {
            val all = HashMap<StructureId, Double>()
            sets.forEach { r -> catalog[r.exercise]?.muscles?.forEach { (m, role) -> all[m] = (all[m] ?: 0.0) + roleWeight(role) } }
            all.entries.sortedByDescending { it.value }.indexOfFirst { it.key == id }.takeIf { it >= 0 }?.plus(1)
        }
        val pains = w.activePains().filter { p -> name.lowercase().contains(p.zone.lowercase()) || p.zone.lowercase().contains(name.lowercase()) }
        val situation = when {
            total == 0.0 -> "Au repos ces $days derniers jours"
            rank == 1 -> "Le plus sollicité ces $days derniers jours"
            else -> "Sollicité ces $days derniers jours"
        }
        val known = buildList {
            if (total > 0) add(Known("${num(total)} série${if (total > 1) "s" else ""} pondérée${if (total > 1) "s" else ""} en $days jours", "Séries du journal × rôle anatomique", n))
            pains.forEach { add(Known("Douleur active déclarée : ${it.zone}", "Déclaré")) }
        }
        val why: LiveCard = when {
            catalog == null -> LiveCard.Unknown("Pourquoi il est allumé", "Le catalogue anatomique n'est pas chargé.")
            contributions.isEmpty() -> LiveCard.Unknown("Pourquoi il est allumé", "Aucune série de ces $days derniers jours ne le sollicite.")
            contributions.size == 1 -> LiveCard.Figures("Ce qui l'a sollicité", contributions.map { (e, v) -> Figure(num(v), w.exerciseFr(e)) }, "Séries du journal · $days jours",
                contributions.keys.map { SelfNode.Exercise(it) }, "Principal 1, secondaire ½, stabilisateur ¼ par série.")
            else -> {
                val top = contributions.values.max().toFloat()
                LiveCard.Comparison("Ce qui l'a sollicité", contributions.entries.sortedByDescending { it.value }.map { (e, v) ->
                    Bar(w.exerciseFr(e), num(v), (v / top).toFloat(), false, SelfNode.Exercise(e)) },
                    "Séries du journal · $days jours", contributions.keys.map { SelfNode.Exercise(it) }, "Principal 1, secondaire ½, stabilisateur ¼ par série.")
            }
        }
        val involving = catalog?.exercisesInvolving(id, setOf(MuscleRole.PRIMARY))?.take(6).orEmpty()
        val exercisesCard: LiveCard = if (involving.isEmpty()) LiveCard.Unknown("Les exercices qui le travaillent", "Aucun exercice du catalogue ne l'a comme muscle principal.")
        else LiveCard.Figures("Les exercices qui le travaillent", involving.map { Figure(w.exerciseFr(it.first), "muscle principal") }, "Fiches anatomiques du catalogue",
            involving.map { SelfNode.Exercise(it.first) })
        return AskScene(n, name, "Muscle", situation, known,
            listOf("C'est une estimation de sollicitation d'après tes séries, pas une mesure de fatigue ni de récupération."),
            listOf(
                AskIntent("muscle-why", AskKind.QUESTION, if (total > 0) "Pourquoi est-il allumé ?" else "Pourquoi est-il éteint ?", why,
                    "Pourquoi mon muscle « $name » est-il ${if (total > 0) "sollicité" else "au repos"} cette semaine ?"),
                AskIntent("muscle-exercises", AskKind.EXPLAIN, "Quels exercices le travaillent ?", exercisesCard, "Quels exercices travaillent le « $name » ?"),
                AskIntent("muscle-pain", AskKind.ACTION, "J'ai mal ici", LiveCard.Prepared("Noter une douleur", listOf("Zone : $name", "Le Coach adaptera tes séances"),
                    "Ouvrir la déclaration", AskAction.NotePain(name), noteFr = "Rien n'est enregistré avant ta validation. Une douleur forte ou inhabituelle relève d'un professionnel de santé."),
                    "J'ai une douleur au « $name ». Que dois-je surveiller ?"),
            ),
            contributions.keys.take(4).map { Neighbour(w.exerciseFr(it), SelfNode.Exercise(it)) }, null)
    }

    // ── Série enregistrée ───────────────────────────────────────────────────────────────────────────────────────
    private fun set(n: SelfNode.SetRecord, w: SelfWorld): AskScene {
        val s = w.sessions.firstOrNull { it.id == n.sessionId }
        val r = s?.actual?.firstOrNull { it.id == n.setId } ?: return missing(n, "Série", "Cette série n'existe plus dans le journal.")
        val name = w.exerciseFr(r.exercise)
        val others = w.sessions.flatMap { o -> o.actual.filter { it.exercise == r.exercise && it.id != r.id && it.at < r.at }.map { o to it } }
        val bestBefore = others.filter { it.second.load.kg != null }.maxByOrNull { it.second.load.kg!! * 100 + (it.second.reps ?: 0) }
        val record: LiveCard = when {
            r.load.kg == null -> LiveCard.Unknown("Est-ce un record ?", "Série au poids du corps : aucune charge à comparer.",
                listOf("une charge déclarée"))
            bestBefore == null -> LiveCard.Unknown("Est-ce un record ?", "Aucune série chargée antérieure sur cet exercice : rien à comparer.")
            else -> {
                val a = r.load.kg!!; val b = bestBefore.second.load.kg!!; val top = maxOf(a, b).toFloat()
                LiveCard.Comparison(if (a > b) "Plus lourd que tout ce qui précède" else "Ta meilleure charge reste antérieure",
                    listOf(Bar("Meilleure avant (${SHORT.format(w.day(bestBefore.second.at))})", setFr(bestBefore.second), (b / top).toFloat(), false, SelfNode.Session(bestBefore.first.id)),
                        Bar("Cette série", setFr(r), (a / top).toFloat(), true, n)),
                    "Journal de séance · ${others.size + 1} séries", noteFr = "Comparaison de charge déclarée ; les répétitions ne sont pas converties en maximum estimé.")
            }
        }
        val loadCard = LiveCard.Figures("Comment cette charge est comptée", listOf(Figure(loadKindFr(r.load.kind), "type de charge")) +
            listOfNotNull(r.load.kg?.let { Figure(num(it), "kg déclarés") }, r.rir?.let { Figure("$it", "répétitions en réserve") }), "Série enregistrée",
            listOf(n), "La charge est celle que tu as déclarée ; l'application ne la mesure pas.")
        return AskScene(n, "$name · série ${r.ordinal}", "Série", setFr(r),
            listOf(Known("${setFr(r)} le ${DAY.format(w.day(r.at))}", "Journal de séance", SelfNode.Session(s.id))), emptyList(),
            listOf(
                AskIntent("set-record", AskKind.QUESTION, "Est-ce mon record ?", record, "Ma série de « $name » (${setFr(r)}) est-elle un record ?"),
                AskIntent("set-load", AskKind.EXPLAIN, "Comment est-elle comptée ?", loadCard, "Comment la charge de ma série de « $name » est-elle comptée ?"),
                AskIntent("set-fix", AskKind.ACTION, "Corriger cette série", LiveCard.Prepared("Corriger la série", listOf("Charge, répétitions ou temps"),
                    "Ouvrir le bilan", AskAction.Open(SelfNode.Session(s.id))), "Je crois que ma série de « $name » est mal saisie."),
            ),
            listOf(Neighbour(name, SelfNode.Exercise(r.exercise)), Neighbour(s.plan.name, SelfNode.Session(s.id))), CopilotContext("activity", s.id))
    }

    // ── Activité, sortie ────────────────────────────────────────────────────────────────────────────────────────
    private fun activity(n: SelfNode.Activity, w: SelfWorld): AskScene {
        val a = w.activities.firstOrNull { it.id == n.id } ?: return missing(n, "Activité", "Cette activité n'existe plus dans le journal.")
        val sport = SportNames.fr(a.sport)
        val secs = (a.activeDuration ?: a.duration)?.takeIf { it > 0 }
        val src = a.sources.firstOrNull()
        val similar = w.facts.filter { it.id != a.id && it.sport == a.sport && it.at < a.at }.sortedByDescending { it.at }.take(4)
        val known = buildList {
            add(Known("${sport} le ${DAY.format(w.day(a.at))}", sourceFr(a), n))
            secs?.let { add(Known("Durée : ${LifeTimeline.durationFr(it)}", sourceFr(a), n)) }
            a.distanceM?.takeIf { it > 0 }?.let { add(Known("Distance : ${LifeTimeline.distanceFr(it)}", sourceFr(a), n)) }
        }
        val unknown = buildList {
            if (secs == null) add("La durée n'est pas renseignée : elle n'est jamais comptée comme zéro.")
            if (a.reviewState == ReviewState.TO_REVIEW) add("Import non vérifié : ses valeurs peuvent changer après ta vérification.")
            if (a.state == ActivityState.PARTIAL) add("Activité partielle.")
        }
        val compareRows = (listOf(a) + similar).filter { metricOf(it) != null }
        val compare: LiveCard = if (compareRows.size < 2 || metricOf(a) == null) LiveCard.Unknown("Comparer à tes sorties similaires",
            if (similar.isEmpty()) "Aucune autre activité « $sport » n'est enregistrée avant celle-ci." else "Durée ou distance manquante : la comparaison n'est pas possible.")
        else {
            val top = compareRows.maxOf { metricOf(it)!!.first }.toFloat()
            LiveCard.Comparison(if (a.distanceM != null) "Distance" else "Durée", compareRows.map { x ->
                Bar(if (x.id == a.id) "Celle-ci" else SHORT.format(w.day(x.at)), metricOf(x)!!.second, (metricOf(x)!!.first / top).toFloat(), x.id == a.id,
                    SelfNode.Activity(x.id)) }, "Journal · ${compareRows.size} activités « $sport »", compareRows.map { SelfNode.Activity(it.id) })
        }
        val provenance = LiveCard.Figures("D'où vient cette donnée", listOfNotNull(
            src?.let { Figure(originFr(it.origin), it.name.ifBlank { "source non nommée" }) },
            Figure(if (a.reviewState == ReviewState.VERIFIED) "Vérifiée" else "À vérifier", "état"),
            a.fieldSources.takeIf { it.isNotEmpty() }?.let { Figure("${it.size}", "champ" + plural(it.size) + " d'une autre source") }),
            sourceFr(a), listOf(n))
        val action = if (a.reviewState == ReviewState.TO_REVIEW) AskIntent("activity-review", AskKind.ACTION, "Vérifier l'import",
            LiveCard.Prepared("Vérifier « $sport »", listOf("Confirmer ou corriger durée, distance et sport"), "Ouvrir la fiche", AskAction.Open(n)),
            "Que dois-je vérifier dans l'import de ma sortie « $sport » ?")
        else AskIntent("activity-period", AskKind.ACTION, "La voir dans le Fil", LiveCard.Prepared("Situer dans le Fil du temps",
            listOf("La semaine du ${SHORT.format(w.day(a.at))}"), "Ouvrir le Fil", AskAction.OpenTimeline(w.day(a.at))), "Que s'est-il passé autour de ma sortie du ${SHORT.format(w.day(a.at))} ?")
        return AskScene(n, sport, "Activité", DAY.format(w.day(a.at)), known, unknown,
            listOf(AskIntent("activity-compare", AskKind.QUESTION, "Comparer à mes sorties similaires", compare, "Compare ma sortie « $sport » du ${SHORT.format(w.day(a.at))} aux précédentes."),
                AskIntent("activity-source", AskKind.EXPLAIN, "D'où vient cette donnée ?", provenance, "D'où viennent les valeurs de ma sortie « $sport » ?"), action),
            similar.take(2).map { Neighbour("${SportNames.fr(it.sport)} du ${SHORT.format(w.day(it.at))}", SelfNode.Activity(it.id)) },
            CopilotContext("activity", a.id))
    }

    private fun metricOf(a: Activity): Pair<Double, String>? =
        a.distanceM?.takeIf { it > 0 }?.let { it to LifeTimeline.distanceFr(it) } ?: (a.activeDuration ?: a.duration)?.takeIf { it > 0 }?.let { it.toDouble() to LifeTimeline.durationFr(it) }

    // ── Itinéraire ──────────────────────────────────────────────────────────────────────────────────────────────
    private fun route(n: SelfNode.Route, w: SelfWorld): AskScene {
        val r = w.routes.firstOrNull { it.id == n.id } ?: return missing(n, "Itinéraire", "Cet itinéraire n'existe plus.")
        val elevations = r.elevationProfile.mapNotNull { it.elevation }
        val gainPerKm = r.ascentM?.let { it / (r.distanceM / 1000).coerceAtLeast(.1) }
        val situation = when {
            gainPerKm == null -> "Relief non renseigné"
            gainPerKm >= 40 -> "Itinéraire exigeant · ${num(gainPerKm)} m D+ par km"
            gainPerKm >= 15 -> "Vallonné · ${num(gainPerKm)} m D+ par km"
            else -> "Plutôt plat"
        }
        val profile: LiveCard = if (elevations.size < 2) LiveCard.Unknown("Le relief", "Aucun profil d'altitude n'est enregistré pour cet itinéraire.",
            listOf("un relief échantillonné"))
        else LiveCard.Profile("Le relief", r.distanceM, r.ascentM, elevations, "${r.source} · relief échantillonné", listOf(n),
            "Le relief est échantillonné ; il n'est pas interpolé entre tronçons.")
        val known = listOfNotNull(Known("${LifeTimeline.distanceFr(r.distanceM)}" + (r.ascentM?.let { " · ${num(it)} m D+" } ?: ""), r.source, n),
            r.durationEstimateSeconds?.let { Known("Durée estimée : ${LifeTimeline.durationFr(it.toLong())}", "Estimation de l'itinéraire", n) })
        val difficulty: LiveCard = if (gainPerKm == null) LiveCard.Unknown("Est-ce difficile ?", "Sans dénivelé connu, l'exigence n'est pas estimée.")
        else LiveCard.Figures("Ce qui le rend exigeant", listOfNotNull(Figure(LifeTimeline.distanceFr(r.distanceM).removeSuffix(" km"), "km"),
            r.ascentM?.let { Figure(num(it), "m D+") }, Figure(num(gainPerKm), "m D+ par km"), r.trailShare?.let { Figure("${(it * 100).toInt()} %", "de sentier") }),
            r.source, listOf(n), "Repères de terrain, pas une mesure de ta forme.")
        return AskScene(n, r.name, "Itinéraire", situation, known,
            listOf("L'effort réel dépendra de ta forme du jour et de la météo, que l'itinéraire ne connaît pas."),
            listOf(AskIntent("route-hard", AskKind.QUESTION, "Est-ce difficile pour moi ?", difficulty, "L'itinéraire « ${r.name} » est-il adapté à mon niveau ?"),
                AskIntent("route-profile", AskKind.EXPLAIN, "Où sont les montées ?", profile, "Décris-moi le relief de « ${r.name} »."),
                AskIntent("route-open", AskKind.ACTION, "Préparer la sortie", LiveCard.Prepared("Partir sur « ${r.name} »", listOf("Ouvrir l'itinéraire et sa préparation"),
                    "Ouvrir l'itinéraire", AskAction.Open(n)), "Que dois-je préparer pour « ${r.name} » ?")),
            emptyList(), null)
    }

    // ── Test ────────────────────────────────────────────────────────────────────────────────────────────────────
    private fun test(n: SelfNode.Test, w: SelfWorld): AskScene {
        val t = w.tests.firstOrNull { it.id == n.id } ?: return missing(n, "Test", "Ce test n'existe plus dans le journal.")
        val name = w.testFr(t.protocol)
        val same = w.tests.filter { it.protocol == t.protocol }.sortedBy { it.at }
        val unit = w.pack?.tests?.firstOrNull { it.id == t.protocol }?.unit ?: ""
        val trend: LiveCard = if (same.size >= 2) LiveCard.Trend("Tes résultats sur ce test", unit, same.map { TrendPoint(w.day(it.at), it.value, num(it.value), SelfNode.Test(it.id)) },
            "Tests enregistrés · ${same.size}", same.map { SelfNode.Test(it.id) })
        else LiveCard.Unknown("Ton évolution", "Un seul résultat pour ce test : aucune évolution n'est tracée.", listOf("un deuxième passage"), AskAction.OpenTests, "Repasser le test")
        val protocol = w.pack?.tests?.firstOrNull { it.id == t.protocol }
        val explain: LiveCard = if (protocol == null) LiveCard.Unknown("Le protocole", "Ce protocole n'est pas dans le catalogue chargé.")
        else LiveCard.Figures("Le protocole", listOf(Figure(protocol.metric, "mesure"), Figure(protocol.unit, "unité")), "Catalogue des tests", listOf(n), protocol.instruction)
        val goals = w.goals.filter { it.metric == t.protocol }
        return AskScene(n, name, "Test", "${num(t.value)} $unit le ${DAY.format(w.day(t.at))}".trim(),
            listOfNotNull(Known("${num(t.value)} $unit".trim(), "Test enregistré", n),
                Known(if (t.respected) "Protocole respecté" else "Protocole non respecté", "Déclaré au test", n)),
            if (!t.respected) listOf("Protocole non respecté : ce résultat se compare mal aux autres.") else emptyList(),
            listOf(AskIntent("test-trend", AskKind.QUESTION, "Est-ce que je progresse ?", trend, "Comment évoluent mes résultats au test « $name » ?"),
                AskIntent("test-protocol", AskKind.EXPLAIN, "Que mesure ce test ?", explain, "Que mesure exactement le test « $name » ?"),
                AskIntent("test-redo", AskKind.ACTION, "Le repasser", LiveCard.Prepared("Repasser « $name »", listOf("Même protocole, échauffement compris"), "Ouvrir les tests", AskAction.OpenTests),
                    "Quand devrais-je repasser le test « $name » ?")),
            goals.map { Neighbour(it.name, SelfNode.Goal(it.id)) }, null)
    }

    // ── Mesure de santé ─────────────────────────────────────────────────────────────────────────────────────────
    private fun health(n: SelfNode.HealthMetric, w: SelfWorld): AskScene {
        if (!w.healthAllowed) {
            val refused = LiveCard.Unknown("Accès Santé du Copilote désactivé", "Aucune mesure n'a été lue pour répondre.",
                listOf("ton accord dans les réglages de l'Assistant"), AskAction.OpenHealthSettings, "Ouvrir les réglages")
            return AskScene(n, n.labelFr, "Mesure de santé", "Lecture non autorisée", emptyList(),
                listOf("Sans ton accord, l'application ne lit aucune valeur de santé pour le Copilote."),
                listOf(AskIntent("health-refused", AskKind.QUESTION, "Comment évolue cette mesure ?", refused, "Comment évolue ma mesure « ${n.labelFr} » ?")),
                emptyList(), null)
        }
        val obs = w.observations.filter { it.metric == n.metric && it.at >= w.now - 30L * 86_400_000L }.sortedBy { it.at }
        val trend: LiveCard = if (obs.size >= 2) LiveCard.Trend("30 derniers jours", obs.last().unit, obs.map { TrendPoint(w.day(it.at), it.value, num(it.value)) },
            "${obs.last().source.name} · ${obs.size} mesures")
        else LiveCard.Unknown("30 derniers jours", if (obs.isEmpty()) "Aucune mesure ces 30 derniers jours." else "Une seule mesure : aucune évolution n'est tracée.")
        return AskScene(n, n.labelFr, "Mesure de santé", obs.lastOrNull()?.let { "Dernière : ${num(it.value)} ${it.unit}" } ?: "Aucune mesure récente",
            obs.lastOrNull()?.let { listOf(Known("${num(it.value)} ${it.unit} le ${DAY.format(w.day(it.at))}", it.source.name)) }.orEmpty(),
            listOf("Une mesure n'est pas un diagnostic."),
            listOf(AskIntent("health-trend", AskKind.QUESTION, "Comment évolue-t-elle ?", trend, "Comment évolue ma mesure « ${n.labelFr} » ?")),
            emptyList(), null)
    }

    // ── Période ─────────────────────────────────────────────────────────────────────────────────────────────────
    private fun period(n: SelfNode.Period, w: SelfWorld): AskScene {
        val len = ChronoUnit.DAYS.between(n.from, n.until).coerceAtLeast(1)
        fun inP(from: LocalDate, until: LocalDate) = w.facts.filter { val d = w.day(it.at); !d.isBefore(from) && d.isBefore(until) }
        val now = inP(n.from, n.until); val before = inP(n.from.minusDays(len), n.from)
        val label = if (len == 1L) DAY.format(n.from) else "du ${SHORT.format(n.from)} au ${SHORT.format(n.until.minusDays(1))}"
        fun known(l: List<Activity>) = l.mapNotNull { (it.activeDuration ?: it.duration)?.takeIf { s -> s > 0 } }.sum()
        val summary: LiveCard = if (now.isEmpty()) LiveCard.Unknown("Résumé", "Aucune activité enregistrée sur cette période.")
        else LiveCard.Figures("Résumé", listOfNotNull(Figure("${now.size}", "activité" + plural(now.size)),
            known(now).takeIf { it > 0 }?.let { Figure(LifeTimeline.durationFr(it), "connues") },
            now.count { (it.activeDuration ?: it.duration) == null }.takeIf { it > 0 }?.let { Figure("$it", "sans durée") },
            Figure("${now.map { it.sport }.distinct().size}", "sport" + plural(now.map { it.sport }.distinct().size))), "Journal · ${now.size} activités",
            now.map { SelfNode.Activity(it.id) })
        val compare: LiveCard = if (now.isEmpty() && before.isEmpty()) LiveCard.Unknown("Avec la période précédente", "Ni cette période ni la précédente ne contiennent d'activité.")
        else {
            val a = known(now).toDouble(); val b = known(before).toDouble()
            if (a == 0.0 && b == 0.0) LiveCard.Unknown("Avec la période précédente", "Aucune durée connue sur ces deux périodes.")
            else { val top = maxOf(a, b).toFloat()
                LiveCard.Comparison("Durée connue", listOf(Bar("Période précédente", LifeTimeline.durationFr(b.toLong()), (b / top).toFloat(), false),
                    Bar("Cette période", LifeTimeline.durationFr(a.toLong()), (a / top).toFloat(), true)), "Journal · ${now.size + before.size} activités",
                    refs = (now + before).map { SelfNode.Activity(it.id) }, noteFr = "Seules les durées connues sont additionnées.") }
        }
        return AskScene(n, label.replaceFirstChar { it.uppercase() }, "Période", if (now.isEmpty()) "Sans activité" else "${now.size} activité${plural(now.size)}",
            emptyList(), emptyList(),
            listOf(AskIntent("period-summary", AskKind.QUESTION, "Que s'est-il passé ?", summary, "Résume ma période $label."),
                AskIntent("period-compare", AskKind.EXPLAIN, "Par rapport à la période d'avant ?", compare, "Compare ma période $label avec la précédente."),
                AskIntent("period-plan", AskKind.ACTION, "Planifier la suite", LiveCard.Prepared("Planifier", listOf("Ajouter ou déplacer des séances"), "Ouvrir le planning", AskAction.OpenPlanning),
                    "Comment organiser les semaines qui viennent ?")),
            now.take(3).map { Neighbour("${SportNames.fr(it.sport)} du ${SHORT.format(w.day(it.at))}", SelfNode.Activity(it.id)) },
            CopilotContext("period", null, n.from.atStartOfDay(w.zone).toInstant().toEpochMilli(), n.until.atStartOfDay(w.zone).toInstant().toEpochMilli() - 1))
    }

    // ── Communs ─────────────────────────────────────────────────────────────────────────────────────────────────
    private fun missing(n: SelfNode, nature: String, why: String) = AskScene(n, nature, nature, null, emptyList(), listOf(why), emptyList(), emptyList(), null)

    fun bodyCard(title: String, sessions: List<Session>, w: SelfWorld): LiveCard {
        val catalog = w.anatomy ?: return LiveCard.Unknown(title, "Le catalogue anatomique n'est pas chargé.")
        val score = HashMap<StructureId, Double>()
        var mapped = 0; var all = 0
        sessions.flatMap { it.actual }.forEach { r -> all++; catalog[r.exercise]?.let { a -> mapped++; a.muscles.forEach { (m, role) -> score[m] = (score[m] ?: 0.0) + roleWeight(role) } } }
        if (score.isEmpty()) return LiveCard.Unknown(title, if (all == 0) "Aucune série enregistrée." else "Aucun exercice de la séance n'a de fiche anatomique.")
        return LiveCard.Body(title, score.entries.sortedByDescending { it.value }.take(8).map { (id, v) -> BodyRow(muscleFr(id, w), v, SelfNode.Muscle(id.value)) },
            "Séries du journal × fiches anatomiques · $mapped/$all séries", score.keys.map { SelfNode.Muscle(it.value) },
            "Estimation de sollicitation : principal 1, secondaire ½, stabilisateur ¼ par série.")
    }

    /** Les restrictions déclarées, dans les mots du formulaire de douleur. */
    fun ruleFr(id: String) = when (id) {
        "zone" -> "éviter les exercices de cette zone"; "no_run" -> "sans course"; "no_impact" -> "sans impacts"
        "no_heavy" -> "sans effort lourd"; "no_overhead" -> "sans bras au-dessus de la tête"; else -> id.replace('_', ' ')
    }
    private fun roleWeight(r: MuscleRole) = when (r) { MuscleRole.PRIMARY -> 1.0; MuscleRole.SECONDARY -> .5; MuscleRole.STABILIZER -> .25 }
    private fun muscleFr(id: StructureId, w: SelfWorld) = w.anatomy?.taxonomy?.find(id)?.let { it.commonFr ?: it.labelFr } ?: id.value
    private fun target(g: Goal) = g.target?.let { "${num(it)} ${g.unit}" } ?: g.metric
    private fun statusFr(s: GoalStatus) = when (s) {
        GoalStatus.ACTIVE -> "actif"; GoalStatus.MAINTAIN -> "en maintien"; GoalStatus.PAUSED -> "en pause"; GoalStatus.COMPLETE -> "atteint"
        GoalStatus.ABANDONED -> "abandonné"; GoalStatus.ARCHIVED -> "archivé"
    }
    private fun plural(n: Long) = if (n > 1) "s" else ""
    private fun plural(n: Int) = if (n > 1) "s" else ""
    fun num(v: Double): String = if (v == Math.rint(v)) v.toLong().toString() else "%.1f".format(FR, v)
    fun setFr(r: SetResult): String = listOfNotNull(
        r.reps?.let { "$it rép." }, r.seconds?.let { "$it s" }, r.distanceM?.let { "${num(it)} m" },
        r.load.kg?.takeIf { r.load.kind != LoadKind.BODYWEIGHT }?.let { "${num(it)} kg" } ?: if (r.load.kind == LoadKind.BODYWEIGHT) "poids du corps" else null,
    ).joinToString(" · ").ifEmpty { "série enregistrée" }
    private fun loadKindFr(k: LoadKind) = when (k) {
        LoadKind.BODYWEIGHT -> "Poids du corps"; LoadKind.BAR_TOTAL -> "Barre, total"; LoadKind.PAIR -> "Paire"; LoadKind.OBJECT -> "Objet"
        LoadKind.MACHINE -> "Machine"; LoadKind.ADDED_UNKNOWN_TARE -> "Ajout, tare inconnue"; LoadKind.BODYWEIGHT_PLUS -> "Poids du corps lesté"
        else -> k.name.lowercase()
    }
    fun originFr(o: Origin) = when (o) {
        Origin.MEASURED -> "Mesuré"; Origin.MANUAL -> "Saisi"; Origin.ASSISTANT -> "Saisi avec l'Assistant"; Origin.IMPORTED -> "Importé"
        Origin.ESTIMATED -> "Estimé"; Origin.CALCULATED -> "Calculé"; else -> "Enregistré"
    }
    private fun sourceFr(a: Activity) = a.sources.firstOrNull()?.let { s -> originFr(s.origin) + if (s.name.isBlank()) "" else " · ${s.name}" } ?: "Source non dite"
}
