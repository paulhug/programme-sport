package com.programmesport.programme

import com.programmesport.*
import com.programmesport.chemin.AmbitionUnderstanding
import com.programmesport.chemin.c4.*
import com.programmesport.chemin.c6.*
import java.math.BigDecimal
import java.time.Instant
import java.time.ZoneId
import kotlinx.serialization.encodeToString

/** Ephemeral P4 review. No new wire format, automatic adoption or inferred relative target. */
object CompositeTargetRevision {
    data class Selection(val goal: ProgramSheet.Goal, val targetIndex: Int = 0)
    data class Review internal constructor(
        val sourceGoal: Goal, val sourceHead: Entry, val sourceRevision: String,
        val sourceFingerprint: String, val packFingerprint: String, val selection: Selection, val target: Double,
        val preparedAt: Long, val zoneId: String, val revisedPhrase: String,
        val configuration: AmbitionConfiguration?, val before: ProgramSheet.Sheet,
        val after: ProgramSheet.Sheet, val project: PathProject,
        val factsFr: List<String>, val canonicalCalendar: Boolean = false,
    ) { override fun toString() = "CompositeTargetRevision.Review(REDACTED)" }

    /** Only existing explicit absolute targets are editable. Unknown measures need their own form. */
    fun prepare(pack: Pack, heads: List<Entry>, goalId: String, selection: Selection,
        target: Double, now: Long, zone: ZoneId): Review = prepareInternal(pack,heads,goalId,selection,target,now,zone,false)

    /** Existing canonical ambitions use effective Goal/parent metadata, including a cleared deadline. */
    fun prepareCanonical(pack: Pack, heads: List<Entry>, goalId: String, selection: Selection,
        target: Double, now: Long, zone: ZoneId): Review = prepareInternal(pack,heads,goalId,selection,target,now,zone,true)

    private fun prepareInternal(pack: Pack, heads: List<Entry>, goalId: String, selection: Selection,
        target: Double, now: Long, zone: ZoneId, canonicalCalendar: Boolean): Review {
        require(target.isFinite() && target > 0) { "Indique une cible absolue positive, dans l’unité existante." }
        val facts = AmbitionAdoption.facts(pack, heads, now)
        val source = heads.singleOrNull { it.kind == "goal" && it.entity == goalId && !it.deleted }
            ?: throw IllegalArgumentException("Relis la tête canonique de cette ambition.")
        val goal = Codec.json.decodeFromString<Goal>(source.payload)
        require(AmbitionAdoption.isAmbition(goal) && Coach.active(goal)) { "Choisis une ambition composite active." }
        val context = if(canonicalCalendar) CanonicalProgramContext.read(goalId,facts,zone) else null
        if(context==null) require(facts.journal.input.goals.singleOrNull { it.id == goalId } == goal)
        else require(context.view.trainingEnabled) { "Relis l’état de l’ambition et de son programme avant cette révision." }
        val effective = context?.view?.effectiveGoal ?: goal
        val today = Instant.ofEpochMilli(now).atZone(zone).toLocalDate()
        fun sheet(phrase:String) = if(canonicalCalendar) ProgramSheet.read(effective.copy(name=phrase),today,pack.exercises,zone)
            else ProgramSheet.parse(phrase,today,pack.exercises)
        val before = sheet(goal.name)
        require(before.goals.size > 1 && before.goals.count { it == selection.goal } == 1) {
            "Cette cible ne correspond plus exactement au programme relu."
        }
        val selected = selection.goal
        require(selection.targetIndex in selected.targets.indices && target != selected.targets[selection.targetIndex]) {
            "Sélectionne un palier existant et une cible différente."
        }
        if (selected.kind == ProgramSheet.Kind.REPS) require(target % 1.0 == 0.0) { "Le nombre de répétitions doit être entier." }
        if (selected.exercise != null) require(pack.exercises.any { it.id == selected.exercise })
        if (selected.kind == ProgramSheet.Kind.BODY_WEIGHT) {
            require(selected.unit == "kg" && selected.start != null) { "Choisis d’abord la mesure corporelle et son départ déclaré." }
            // Existing body validation, not a new medical range or an inferred current weight.
            GoalTargetChange.validate(pack, Goal("composite-weight", "Poids", null, "weight", target, "kg",
                goal.priority, before.deadline?.atStartOfDay(zone)?.toInstant()?.toEpochMilli(), goal.status,
                goal.created, now, baseline=selected.start, baselineAt=goal.baselineAt), target, now, zone)
        }
        val retainedSelections = AmbitionProtocols.selections(goal, facts)
        val targets = selected.targets.toMutableList().also { it[selection.targetIndex] = target }
        fun same(a: ProgramSheet.Goal, b: ProgramSheet.Goal) =
            a.copy(realism=ProgramSheet.Realism.UNKNOWN, realismFr=null, milestoneFr=null) ==
                b.copy(realism=ProgramSheet.Realism.UNKNOWN, realismFr=null, milestoneFr=null)
        fun admits(sheet: ProgramSheet.Sheet): Boolean = sheet.deadline == before.deadline && sheet.weeks == before.weeks &&
            sheet.goals.size == before.goals.size && sheet.goals.zip(before.goals).all { (a,b) ->
                if (b == selected) same(a, b.copy(targets=targets)) else a == b
            }
        // Anchored numeric-token edits only. Reparse proves the token is this target, not a
        // baseline, record, date, time window, another exercise or a similarly written number.
        val numeric = Regex("(?<![\\p{L}\\d.,:])\\d+(?:[.,]\\d+)?(?![\\d.,:])")
        val candidates = numeric.findAll(goal.name).map { match ->
            goal.name.replaceRange(match.range, BigDecimal.valueOf(target).stripTrailingZeros().toPlainString())
        }.distinct().filter { admits(sheet(it)) }.toList()
        require(candidates.size == 1) { "Cette cible ne peut pas être modifiée sans ambiguïté ; relis son unité ou son écriture dans le programme." }
        val phrase = candidates.single()
        require(phrase.length <= 4000)
        val config = goal.ambitionConfiguration?.let { AmbitionProtocols.configure(phrase, pack, it.choices) }
        val revised = goal.copy(name=phrase, ambitionConfiguration=config, modified=now)
        val understanding = if(canonicalCalendar) CanonicalProgramContext.understand(effective.copy(name=phrase),zone)
            else AmbitionUnderstanding.understand(phrase)
        require(understanding.qualification.proceeds) { "Cette nouvelle cible demande une clarification ou un accompagnement avant adoption." }
        val newSelections = AmbitionProtocols.selections(phrase, facts, config, setOf(goal.id))
        // Default selections may encode the changed target, but explicit declared choices remain exact.
        require(config?.choices == goal.ambitionConfiguration?.choices)
        require(newSelections.keys == retainedSelections.keys) { "La révision change les capacités ; relis tout le programme." }
        val built = CheminProjector.project(understanding, facts, newSelections)
        val project = context?.let { CanonicalProgramContext.decorate(built,it.view) } ?: built
        require(project.seal != PathSeal.REFUSED)
        val after = sheet(phrase)
        return Review(goal, source, facts.canonicalRevision, fingerprint(heads), AmbitionProtocols.packFingerprint(pack), selection,
            target, now, zone.id, revised.name, config, before, after, project,
            listOf("Avant : ${ProgramSheet.lineFr(selected)}", "Après : ${ProgramSheet.lineFr(after.goals[before.goals.indexOf(selected)])}",
                "Les autres cibles, départs, pointes, fenêtres et conditions déclarées sont conservés.",
                "Aucune réalisation, activité prévue ou mesure n’est modifiée ; le nouveau chemin attend confirmation."),canonicalCalendar)
    }

    internal fun sourceFingerprint(heads: List<Entry>) = fingerprint(heads)

    private fun fingerprint(heads: List<Entry>) = AssistantGateway.digest(Codec.json.encodeToString(
        heads.filterNot { it.kind in AmbitionAdoption.REVISION_EXCLUDED_KINDS }
            .sortedWith(compareBy<Entry> { it.kind }.thenBy { it.entity }.thenBy { it.id }))
        .toByteArray(Charsets.UTF_8))

    /** Recompute from exact current sources before P4 adoption. No replay against an ID-only cache. */
    fun replay(review: Review, pack: Pack, heads: List<Entry>, now: Long, zone: ZoneId): Review {
        require(now >= review.preparedAt && now - review.preparedAt <= AmbitionAdoption.REVIEW_MILLIS) { "La revue a expiré ; relis la proposition." }
        require(zone.id == review.zoneId && AmbitionProtocols.packFingerprint(pack) == review.packFingerprint &&
            AmbitionAdoption.revision(heads) == review.sourceRevision && fingerprint(heads) == review.sourceFingerprint &&
            heads.singleOrNull { it.kind == "goal" && it.entity == review.sourceGoal.id && !it.deleted } == review.sourceHead) {
            "Le journal, le catalogue ou le fuseau a changé ; relis la proposition."
        }
        val rebuilt = prepareInternal(pack, heads, review.sourceGoal.id, review.selection, review.target, review.preparedAt, zone,review.canonicalCalendar)
        require(rebuilt == review) { "La proposition ne correspond plus à ses sources exactes." }
        return rebuilt
    }
}
