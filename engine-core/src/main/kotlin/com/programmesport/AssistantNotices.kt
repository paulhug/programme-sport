package com.programmesport

import java.time.ZoneId
import kotlin.math.roundToInt

/**
 * Une chose que l'Assistant a remarquée sans qu'on la lui demande.
 *
 * [key] identifie l'observation d'un tour à l'autre : elle n'est pas répétée tant qu'elle n'a pas
 * changé. [topics] dit à quelles questions elle se rapporte ; [importance] 3 la fait remonter
 * dès qu'une décision d'entraînement est en jeu.
 */
data class AssistantNotice(
    val key: String,
    val text: String,
    val topics: Set<ContextTopic>,
    val importance: Int,
)

/**
 * La proactivité utile, et seulement elle (loi XI : « pertinente, nouvelle, répétitive,
 * anormale ou importante pour la décision actuelle — pas simplement parce qu'elle existe »).
 *
 * ## Ce qui est détecté
 *
 *  · une douleur signalée trois fois ou plus en quatre semaines, et le cas échéant après des
 *    séances intenses ;
 *  · un effort ressenti qui monte à charge stable sur un même exercice ;
 *  · une reprise après une interruption, ou une interruption en cours ;
 *  · un volume de course qui bondit d'une semaine à l'autre ;
 *  · un sommeil qui baisse, une fréquence cardiaque au repos qui monte ;
 *  · un repère de vitesse trop ancien pour valoir allure actuelle.
 *
 * ## Ce qui empêche d'être agaçant
 *
 * [select] ne garde que ce qui se rapporte à la question posée (ou ce qui est important quand une
 * séance est en jeu), écarte ce qui a déjà été dit dans les derniers tours de la conversation, et
 * n'en garde que deux.
 */
object AssistantNotices {

    private const val DAY = 86_400_000L
    const val MAX_PER_TURN = 2

    fun detect(pack: Pack, sources: AthleteSources, now: Long, zone: ZoneId): List<AssistantNotice> {
        val out = mutableListOf<AssistantNotice>()
        val done = sources.activities.filter { it.state == ActivityState.COMPLETED && it.at <= now }

        // --- Douleurs qui reviennent --------------------------------------------------------
        sources.pain.filter { now - it.at <= PainTriage.REPEAT_WINDOW_DAYS * DAY && it.at <= now }
            .groupBy { AssistantIntake.canonicalPainZone(it.zone) }
            .filter { it.value.size >= PainTriage.REPEAT_COUNT }
            .forEach { (z, reports) ->
                val label = (BodyLocation.zones[z] ?: z).lowercase()
                val span = ((now - reports.minOf { it.at }) / DAY).toInt()
                val afterHard = reports.count { p -> done.any { a -> a.at in (p.at - 2 * DAY)..p.at && (a.rpe ?: 0.0) >= 7.0 } }
                val pattern = if (afterHard * 3 >= reports.size * 2) ", surtout dans les 48 h qui suivent une séance intense" else ""
                out += AssistantNotice("pain-repeat:$z:${reports.size}",
                    "la douleur ${PainTriage.at(z)} a été signalée ${reports.size} fois en $span jours$pattern",
                    setOf(ContextTopic.PAIN, ContextTopic.PLANNING, ContextTopic.ENDURANCE, ContextTopic.STRENGTH), 3)
            }

        // --- Effort qui monte à charge stable ----------------------------------------------
        done.flatMap { a -> a.sets.filter { it.block != Block.WARMUP && it.load.kg != null && it.reps != null }.map { a to it } }
            .groupBy { it.second.exercise }
            .forEach { (exercise, rows) ->
                val sessions = rows.groupBy { it.first.id }.values
                    .map { list -> list.first().first.at to list.map { it.second } }
                    .sortedBy { it.first }.takeLast(3)
                if (sessions.size < 3 || now - sessions.last().first > 21 * DAY) return@forEach
                val loads = sessions.map { (_, sets) -> sets.maxOf { it.load.kg!! } }
                val efforts = sessions.map { (_, sets) -> sets.mapNotNull { EffortScale.effort(it.rpe, it.rir) }.maxOrNull() }
                if (efforts.any { it == null }) return@forEach
                val stable = loads.max() - loads.min() <= 0.03 * loads.max()
                val rise = efforts.last()!! - efforts.first()!!
                if (stable && rise >= 1.5) {
                    val name = pack.exercises.firstOrNull { it.id == exercise }?.fr ?: exercise
                    out += AssistantNotice("rpe-rise:$exercise:${sessions.last().first}",
                        "en ${name.lowercase()}, l'effort ressenti est passé de ${number(efforts.first()!!)} à ${number(efforts.last()!!)}/10 " +
                            "sur les trois dernières séances à charge stable (${number(loads.last())} kg)",
                        setOf(ContextTopic.STRENGTH, ContextTopic.RECOVERY, ContextTopic.PLANNING), 2)
                }
            }

        // --- Interruption et reprise -------------------------------------------------------
        val sorted = done.sortedBy { it.at }
        val last = sorted.lastOrNull()
        if (last != null) {
            val gap = CapabilityStates.days(last.at, now, zone)
            if (gap >= CapabilityStates.INTERRUPTION_DAYS) {
                out += AssistantNotice("gap:${last.id}",
                    "aucune séance depuis $gap jours : la reprise doit recalibrer plutôt que reprendre l'ancienne progression",
                    setOf(ContextTopic.PLANNING, ContextTopic.STRENGTH, ContextTopic.ENDURANCE, ContextTopic.GOALS), 3)
            } else {
                val returnGap = sorted.zipWithNext().lastOrNull { (a, b) -> (b.at - a.at) / DAY >= CapabilityStates.INTERRUPTION_DAYS }
                if (returnGap != null) {
                    val since = sorted.count { it.at >= returnGap.second.at }
                    val weeks = ((returnGap.second.at - returnGap.first.at) / DAY / 7).toInt()
                    if (since <= 4) out += AssistantNotice("return:${returnGap.second.id}:$since",
                        "reprise en cours après $weeks semaines d'arrêt : $since séance(s) depuis, les anciens repères sont historiques",
                        setOf(ContextTopic.PLANNING, ContextTopic.STRENGTH, ContextTopic.ENDURANCE), 3)
                }
            }
        }

        // --- Volume de course qui bondit ---------------------------------------------------
        val runs = done.filter { it.sport == "run" }
        val week = runs.filter { now - it.at < 7 * DAY }.sumOf { it.distanceM ?: 0.0 } / 1000
        val previous = runs.filter { now - it.at in (7 * DAY)..(35 * DAY - 1) }.sumOf { it.distanceM ?: 0.0 } / 1000 / 4
        if (previous >= 10 && week > previous * 1.5) {
            out += AssistantNotice("volume:${(week / 5).roundToInt()}",
                "${number(week)} km de course ces sept derniers jours contre ${number(previous)} km par semaine en moyenne avant (+${((week / previous - 1) * 100).roundToInt()} %)",
                setOf(ContextTopic.ENDURANCE, ContextTopic.PAIN, ContextTopic.RECOVERY, ContextTopic.PLANNING), 2)
        }

        // --- Sommeil et fréquence cardiaque au repos ---------------------------------------
        fun average(metric: Set<String>, from: Long, to: Long) = sources.observations
            .filter { it.metric in metric && now - it.at in from until to }.map { it.value }.takeIf { it.size >= 3 }?.average()
        val sleepNow = average(setOf("sleep"), 0, 7 * DAY)
        val sleepBefore = average(setOf("sleep"), 7 * DAY, 35 * DAY)
        if (sleepNow != null && sleepBefore != null && sleepBefore - sleepNow >= 0.7)
            out += AssistantNotice("sleep:${(sleepNow * 2).roundToInt()}",
                "sommeil moyen de ${number(sleepNow)} h sur sept jours contre ${number(sleepBefore)} h avant",
                setOf(ContextTopic.RECOVERY, ContextTopic.PLANNING), 2)
        val rhr = setOf("rhr", "resting_heart_rate")
        val rhrNow = sources.observations.filter { it.metric in rhr && now - it.at < 3 * DAY }.map { it.value }.takeIf { it.isNotEmpty() }?.average()
        val rhrBefore = average(rhr, 3 * DAY, 31 * DAY)
        if (rhrNow != null && rhrBefore != null && rhrNow - rhrBefore >= 5)
            out += AssistantNotice("rhr:${rhrNow.roundToInt()}",
                "fréquence cardiaque au repos de ${rhrNow.roundToInt()} bpm ces trois derniers jours contre ${rhrBefore.roundToInt()} bpm d'habitude",
                setOf(ContextTopic.RECOVERY, ContextTopic.PLANNING), 2)

        // --- Repère de vitesse ancien ------------------------------------------------------
        sources.tests.filter { it.protocol.startsWith("run_") }.maxByOrNull { it.at }?.let { t ->
            val age = CapabilityStates.days(t.at, now, zone)
            if (age > 120) {
                val name = sources.protocols.firstOrNull { it.id == t.protocol }?.name ?: t.protocol
                out += AssistantNotice("stale-test:${t.id}",
                    "le dernier repère chronométré ($name) date de $age jours : trop ancien pour en tirer une allure actuelle",
                    setOf(ContextTopic.ENDURANCE, ContextTopic.GOALS), 2)
            }
        }
        return out
    }

    /**
     * Ce qui mérite d'être dit à CE tour : en rapport avec [topics], pas déjà dit dans les derniers
     * tours de [previous], au plus [MAX_PER_TURN]. [decision] vaut vrai quand une séance ou un plan
     * est en jeu : une observation importante remonte alors même si la question ne la nomme pas.
     */
    fun select(notices: List<AssistantNotice>, topics: Set<ContextTopic>, previous: List<AssistantTurn>, decision: Boolean): List<AssistantNotice> {
        val said = previous.takeLast(6).flatMap { it.engineFacts }.joinToString("\n")
        return notices
            .filter { n -> n.topics.any { it in topics } || (decision && n.importance >= 3) }
            .filterNot { n -> said.contains(n.text) }
            .sortedByDescending { it.importance }
            .take(MAX_PER_TURN)
    }

    /** La ligne que reçoit le modèle : une remarque à faire si elle sert la réponse. */
    fun fact(notice: AssistantNotice): String = "À remarquer si c'est utile à ta réponse — ${notice.text}."
}
