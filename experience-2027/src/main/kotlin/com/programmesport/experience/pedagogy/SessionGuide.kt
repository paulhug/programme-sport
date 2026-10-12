package com.programmesport.experience.pedagogy

import com.programmesport.Block
import com.programmesport.Exercise
import com.programmesport.GlossaryTerm
import com.programmesport.HumanDuration
import com.programmesport.Plan
import com.programmesport.Step
import com.programmesport.experience.training.LiveSessions
import com.programmesport.experience.training.Prescriptions

/**
 * Comprendre une séance avant (ou pendant) de la faire : ce qu'elle développe, comment s'échauffer, enchaîner,
 * récupérer, régler l'effort et revenir au calme. Tout vient de la séance prescrite (blocs, doses, repos, marges,
 * tempos, allures) et du catalogue (qualités travaillées) ; l'Experience écrit les phrases et ne change aucune
 * décision du moteur (contrat PEDAGOGY-2027 §9).
 */
data class GuideSection(val key: String, val titleFr: String, val lines: List<String>)

data class SessionGuideScene(val sections: List<GuideSection>, val terms: List<GlossaryTerm>)

object SessionGuides {
    private val WORK = setOf(Block.MAIN, Block.CORE)
    private val CALM = setOf(Block.COOLDOWN, Block.MOBILITY)

    /** [qualities] : identifiant → nom du catalogue (`Pack.qualities`). */
    fun of(plan: Plan, exercises: Map<String, Exercise>, qualities: Map<String, String>, glossary: List<GlossaryTerm>): SessionGuideScene {
        fun name(s: Step) = exercises[s.exercise]?.fr ?: s.exercise
        fun line(s: Step) = "${name(s)} · ${Prescriptions.of(s, exercises[s.exercise]).doseFr}"
        val work = plan.steps.filter { it.block in WORK }
        val sections = listOfNotNull(
            develops(work, exercises, qualities),
            warmup(plan, ::line, ::name),
            sequence(plan),
            recovery(work),
            effort(plan, exercises),
            cooldown(plan, ::line),
        )
        val texts = sections.flatMap { it.lines } + plan.steps.map { LiveSessions.blockFr(it.block) }
        return SessionGuideScene(sections, GlossaryLinks.find(texts, glossary))
    }

    private fun develops(work: List<Step>, exercises: Map<String, Exercise>, qualities: Map<String, String>): GuideSection? {
        val weights = HashMap<String, Double>()
        work.forEach { s -> exercises[s.exercise]?.transfers?.forEach { (q, w) -> weights[q] = (weights[q] ?: 0.0) + w * s.sets.coerceAtLeast(1) } }
        val ranked = weights.filterKeys { it in qualities }.entries.filter { it.value > 0 }.sortedByDescending { it.value }
        if (ranked.isEmpty()) return null
        val top = ranked.first().value
        val main = ranked.filter { it.value >= top * .6 }.map { qualities.getValue(it.key) }
        val also = ranked.filter { it.value < top * .6 }.take(2).map { qualities.getValue(it.key) }
        return GuideSection("develops", "Ce que la séance développe", listOfNotNull(
            "Surtout : ${main.joinToString(", ")}.",
            also.takeIf { it.isNotEmpty() }?.let { "Aussi : ${it.joinToString(", ")}." },
            "D'après les qualités que le catalogue attribue aux exercices prévus, pas une mesure de vos progrès.",
        ))
    }

    private fun warmup(plan: Plan, line: (Step) -> String, name: (Step) -> String): GuideSection {
        val steps = plan.steps.filter { it.block == Block.WARMUP }
        val specific = plan.steps.mapNotNull { s -> s.prepares?.let { id -> plan.steps.find { it.id == id }?.let { s to it } } }
        val lines = if (steps.isEmpty()) listOf("Cette séance ne contient pas d'échauffement séparé.") else
            listOf("Dans l'ordre : ${steps.joinToString(" ; ") { line(it) }}.",
                "Du général au spécifique : on réveille le corps (marche, mobilité), puis on prépare le geste du jour, sans chercher la fatigue.")
        return GuideSection("warmup", "S'échauffer", lines + specific.map { (s, t) -> "« ${name(s)} » sert d'échauffement spécifique avant « ${name(t)} »." })
    }

    private fun sequence(plan: Plan): GuideSection {
        val blocks = plan.steps.fold(ArrayList<Pair<Block, Int>>()) { acc, s ->
            if (acc.isEmpty() || acc.last().first != s.block) acc.add(s.block to 1) else acc[acc.lastIndex] = s.block to acc.last().second + 1
            acc
        }
        return GuideSection("sequence", "Enchaîner", listOf(
            blocks.joinToString(" → ") { (b, n) -> "${LiveSessions.blockFr(b)} (${n} étape${if (n > 1) "s" else ""})" },
            "Les séries d'un même exercice se suivent, avec le repos prescrit entre elles ; vient ensuite l'exercice suivant.",
        ))
    }

    private fun recovery(work: List<Step>): GuideSection? {
        val rests = work.filter { it.sets > 1 && it.rest > 0 }.map { it.rest }
        if (rests.isEmpty()) return null
        fun d(s: Int) = HumanDuration.seconds(s.toLong(), HumanDuration.Precision.SPORT_REST)
        val lo = rests.min(); val hi = rests.max()
        val kind = when {
            hi >= 120 -> "Des repos longs : la qualité de chaque série compte plus que le rythme ; reprenez quand le temps est écoulé."
            hi < 45 -> "Des repos courts : l'enchaînement fait partie du travail."
            else -> "Des repos modérés : de quoi reprendre son souffle sans refroidir."
        }
        return GuideSection("recovery", "Récupérer entre les séries", listOf(
            if (lo == hi) "Repos prescrit : ${d(lo)} entre les séries." else "Repos prescrits : de ${d(lo)} à ${d(hi)} entre les séries.",
            kind,
            "Le repos se compte de la fin d'une série au début de la suivante. S'il vous faut plus de temps, prenez-le : une série propre passe avant le chrono.",
        ))
    }

    private fun effort(plan: Plan, exercises: Map<String, Exercise>): GuideSection {
        val lines = ArrayList<String>()
        if (plan.calibration) lines += "Prise de repères : les quantités sont volontairement sous-maximales ; gardez de la marge."
        plan.steps.mapNotNull { it.rir }.distinct().sorted().forEach { r ->
            lines += if (r == 0) "RIR 0 : aller jusqu'à ne plus pouvoir faire une répétition propre, jamais au prix de la technique."
            else "RIR $r : arrêter la série quand il resterait $r répétition${if (r > 1) "s" else ""} propre${if (r > 1) "s" else ""}."
        }
        if (plan.steps.any { it.rir != null }) lines += "À chaque série, vous pouvez noter la marge réellement gardée (facultatif) ; elle est enregistrée avec la série."
        plan.steps.mapNotNull { s -> Prescriptions.of(s, exercises[s.exercise]).tempo }.distinctBy { it.raw }.forEach { lines += "Tempo ${it.shortFr} : ${it.textFr}" }
        plan.steps.filter { exercises[it.exercise]?.type == "run" }.forEach { s ->
            val p = Prescriptions.of(s, exercises[s.exercise])
            lines += p.paceFr?.let { "${exercises[s.exercise]?.fr ?: s.exercise} (${LiveSessions.blockFr(s.block).lowercase()}) : allure $it. Restez dans la plage ; si la conversation devient difficile, ralentissez : la plage est une cible, pas une obligation au prix d'un effort inhabituel." }
                ?: p.issues.joinToString(" ") { it.messageFr }
        }
        if (lines.isEmpty()) lines += "Gardez une exécution propre : une série s'arrête quand la technique se dégrade."
        return GuideSection("effort", "Régler l'effort", lines.distinct())
    }

    private fun cooldown(plan: Plan, line: (Step) -> String): GuideSection {
        val steps = plan.steps.filter { it.block in CALM }
        return GuideSection("cooldown", "Revenir au calme", if (steps.isEmpty()) listOf("Cette séance ne prévoit pas de retour au calme.") else listOf(
            "Dans l'ordre : ${steps.joinToString(" ; ") { line(it) }}.",
            "Laissez l'effort redescendre et la respiration retrouver son rythme ; en mobilité ou en étirement, une tension douce, jamais une douleur.",
        ))
    }
}
