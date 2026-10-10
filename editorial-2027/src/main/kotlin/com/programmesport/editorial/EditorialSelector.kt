package com.programmesport.editorial

import java.time.LocalDate
import java.time.temporal.IsoFields
import kotlin.random.Random

/**
 * Contexte du jour, facultatif. Il **infléchit légèrement** les probabilités (une journée de séance
 * lourde rend un peu plus probable un registre guerrier) mais ne gouverne jamais le choix, et la
 * raison d'un choix n'est jamais affichée.
 */
data class DayContext(
    val effort: Effort = Effort.UNKNOWN,
    val programId: String? = null,
    /** Exclut les entrées au langage cru (préférence de l'utilisateur). */
    val allowCrude: Boolean = true,
) {
    enum class Effort { UNKNOWN, REST, RECOVERY, NORMAL, HARD }
}

/**
 * Règles d'alternance. Valeurs par défaut choisies pour qu'une sélection paraisse presque aléatoire
 * sans répétition visible ; chaque règle est relâchée, dans l'ordre inverse de son importance,
 * seulement si plus aucune entrée ne la respecte (petit corpus, filtres).
 */
data class SelectionRules(
    /** Une même entrée ne revient pas avant ce délai (ou avant d'avoir épuisé le corpus). */
    val repeatAfterDays: Int = 365,
    val sameAuthorWithinDays: Int = 10,
    val sameWorkWithinDays: Int = 7,
    val sameUniverseWithinDays: Int = 4,
    /** Pas trois jours de suite du même ton dominant. */
    val sameToneRun: Int = 2,
    /** Pas deux jours de suite du même registre (catégorie principale). */
    val sameCategoryWithinDays: Int = 1,
    /** Au plus N phrases « motivation » sur 14 jours, M « militaire » sur 7 jours. */
    val maxMotivationPer14Days: Int = 3,
    val maxMilitaryPer7Days: Int = 1,
    /** Poids appliqué au registre favorisé par le contexte (1 = aucun effet). */
    val contextBoost: Float = 1.35f,
)

/**
 * Phrase du jour : déterministe pour un jour et un historique donnés (rouvrir l'application montre la
 * même phrase), variée d'un jour à l'autre. Le tirage est pondéré mais jamais expliqué.
 */
class DailySelector(private val corpus: EditorialCorpus, private val rules: SelectionRules = SelectionRules(), private val salt: Long = 0L) {
    private val registerSize: Map<Category?, Int> by lazy { corpus.daily.groupingBy { it.categories.firstOrNull() }.eachCount() }

    fun pick(day: LocalDate, history: List<ShownEntry>, context: DayContext = DayContext()): EditorialEntry {
        // Déjà choisie aujourd'hui : la même (stabilité dans la journée), sauf si elle est désormais filtrée.
        history.firstOrNull { it.slot == Slot.DAILY && it.day == day.toString() }
            ?.let { shown -> corpus[shown.entryId]?.takeIf { context.allowCrude || !it.crude }?.let { return it } }
        val past = history.filter { it.slot == Slot.DAILY && it.day < day.toString() }.sortedByDescending { it.day }
        val pool = corpus.daily.filter { context.allowCrude || !it.crude }
        require(pool.isNotEmpty()) { "Corpus vide" }
        val candidates = constrained(pool, past, day)
        return weighted(candidates, context, Random(seed(day)))
    }

    /** Enregistre l'affichage (à appeler quand la phrase est réellement montrée). */
    fun show(day: LocalDate, store: EditorialStore, context: DayContext = DayContext()): EditorialEntry {
        val e = pick(day, store.history(), context)
        store.record(ShownEntry(e.id, day.toString(), Slot.DAILY, isoWeek(day), context.programId))
        return e
    }

    private fun constrained(pool: List<EditorialEntry>, past: List<ShownEntry>, day: LocalDate): List<EditorialEntry> {
        fun within(days: Int) = past.filter { LocalDate.parse(it.day) > day.minusDays(days.toLong() + 1) }.mapNotNull { corpus[it.entryId] }
        val recentIds = past.filter { LocalDate.parse(it.day) > day.minusDays(rules.repeatAfterDays.toLong() + 1) }.map { it.entryId }.toSet()
        val authors = within(rules.sameAuthorWithinDays).mapNotNull { it.author ?: it.character }.toSet()
        val works = within(rules.sameWorkWithinDays).mapNotNull { it.work?.title }.toSet()
        val universes = within(rules.sameUniverseWithinDays).mapNotNull { it.universe }.toSet()
        val registers = within(rules.sameCategoryWithinDays).mapNotNull { it.categories.firstOrNull() }.toSet()
        val lastTones = past.take(rules.sameToneRun).mapNotNull { corpus[it.entryId]?.tones?.firstOrNull() }
        val bannedTone = lastTones.takeIf { it.size == rules.sameToneRun && it.distinct().size == 1 }?.first()
        val motivation = within(14).count { Category.MOTIVATION in it.categories }
        val military = within(7).count { Category.MILITARY in it.categories }

        // Du plus souple au plus strict : on retire les règles par la fin si rien ne passe.
        val filters: List<(EditorialEntry) -> Boolean> = listOf(
            { e -> e.id !in recentIds },
            { e -> (e.author ?: e.character) !in authors },
            { e -> e.work?.title !in works },
            { e -> !(motivation >= rules.maxMotivationPer14Days && Category.MOTIVATION in e.categories) },
            { e -> !(military >= rules.maxMilitaryPer7Days && Category.MILITARY in e.categories) },
            { e -> e.universe == null || e.universe !in universes },
            { e -> bannedTone == null || e.tones.firstOrNull() != bannedTone },
            { e -> e.categories.firstOrNull() !in registers },
        )
        for (n in filters.size downTo 1) {
            val ok = pool.filter { e -> filters.take(n).all { it(e) } }
            if (ok.isNotEmpty()) return ok
        }
        // Corpus épuisé sur l'année : la moins récemment vue.
        val lastSeen = past.associate { it.entryId to it.day }
        return listOf(pool.minBy { lastSeen[it.id] ?: "" })
    }

    private fun weighted(candidates: List<EditorialEntry>, context: DayContext, random: Random): EditorialEntry {
        val favoured: Set<Tone> = when (context.effort) {
            DayContext.Effort.HARD -> setOf(Tone.WARRIOR, Tone.MOTIVATING, Tone.DARK)
            DayContext.Effort.RECOVERY, DayContext.Effort.REST -> setOf(Tone.CONTEMPLATIVE, Tone.MELANCHOLIC, Tone.PHILOSOPHICAL, Tone.TENDER)
            else -> emptySet()
        }
        // Un registre très fourni ne domine pas les tirages en proportion de sa taille (poids en 1/√n) : une
        // famille facile à sourcer ne fait pas la personnalité de la bibliothèque.
        val weights = candidates.map { e ->
            (if (e.tones.any { it in favoured }) rules.contextBoost else 1f) / kotlin.math.sqrt((registerSize[e.categories.firstOrNull()] ?: 1).toFloat())
        }
        var r = random.nextFloat() * weights.sum()
        candidates.forEachIndexed { i, e -> r -= weights[i]; if (r <= 0f) return e }
        return candidates.last()
    }

    private fun seed(day: LocalDate) = day.toEpochDay() * 1_000_003L + salt

    companion object {
        fun isoWeek(day: LocalDate) = "%d-W%02d".format(day.get(IsoFields.WEEK_BASED_YEAR), day.get(IsoFields.WEEK_OF_WEEK_BASED_YEAR))
    }
}

/**
 * Titre de semaine : stable du lundi au dimanche, jamais deux fois en un an, jamais deux semaines de
 * suite du même univers ni du même ton dominant. Aucun lien affiché avec le programme.
 */
class WeekTitleSelector(private val corpus: EditorialCorpus, private val salt: Long = 0L) {
    fun pick(day: LocalDate, history: List<ShownEntry>): EditorialEntry {
        val week = DailySelector.isoWeek(day)
        history.firstOrNull { it.slot == Slot.WEEK_TITLE && it.isoWeek == week }?.let { s -> corpus[s.entryId]?.let { return it } }
        val past = history.filter { it.slot == Slot.WEEK_TITLE && it.isoWeek < week }.sortedByDescending { it.isoWeek }
        val pool = corpus.weekTitles
        require(pool.isNotEmpty()) { "Aucun titre de semaine" }
        val used = past.take(52).map { it.entryId }.toSet()
        val last = past.firstOrNull()?.let { corpus[it.entryId] }
        val candidates = listOf<(EditorialEntry) -> Boolean>(
            { it.id !in used },
            { last == null || it.universe == null || it.universe != last.universe },
            { last == null || it.tones.firstOrNull() != last.tones.firstOrNull() },
        ).let { f -> (f.size downTo 1).asSequence().map { n -> pool.filter { e -> f.take(n).all { it(e) } } }.firstOrNull { it.isNotEmpty() } ?: pool }
        val monday = day.minusDays((day.dayOfWeek.value - 1).toLong())
        return candidates[Random(monday.toEpochDay() * 7_919L + salt).nextInt(candidates.size)]
    }

    fun show(day: LocalDate, store: EditorialStore, programId: String? = null): EditorialEntry {
        val e = pick(day, store.history())
        val week = DailySelector.isoWeek(day)
        if (store.history().none { it.slot == Slot.WEEK_TITLE && it.isoWeek == week }) store.record(ShownEntry(e.id, day.toString(), Slot.WEEK_TITLE, week, programId))
        return e
    }
}
