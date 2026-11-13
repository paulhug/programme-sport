package com.programmesport.chemin.c7

import com.programmesport.*
import com.programmesport.chemin.c6.AmbitionDeclarationDrafts
import java.security.MessageDigest
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.*

/**
 * Le Chemin — C7 « Apprendre : la boucle » (plan directeur §4.8).
 *
 * Lecture différentielle entre deux états canoniques du journal : chaque changement réel porte sa
 * cause (identifiants exacts), sa nature, sa date et ses références vérifiables. La détection
 * réutilise `SelfModel.revise` (preuves C3, re-calculs, tendances retirées) et les règles de
 * comparabilité existantes ; elle n'invente aucune progression : une mesure isolée reste un
 * changement isolé, une correction retire ce qu'elle rend injustifié.
 */

/** Nature d'un changement détecté entre deux états canoniques du journal. */
enum class RevisionChangeKind {
    /** Séance réellement réalisée (complète ou partielle) apparue dans le journal. */
    SESSION_COMPLETED,
    /** Résultat de test nouveau, comparable (protocole et conditions respectées). */
    TEST_RESULT_APPEARED,
    /** Résultat de test non comparable reçu : visible, jamais une preuve de progression. */
    TEST_RESULT_UNCOMPARABLE,
    /** Observation ponctuelle nouvelle (mesure déclarée isolée). */
    OBSERVATION_APPEARED,
    /** Résultat ou observation corrigé (même tentative, valeur ou conditions changées). */
    RESULT_CORRECTED,
    /** Résultat ou observation retiré/supprimé : ses conclusions deviennent injustifiées. */
    RESULT_WITHDRAWN,
    /** Douleur active ou restriction nouvelle. */
    PAIN_ACTIVE,
    /** Résolution explicitement déclarée : reprise à examiner, jamais automatique. */
    PAIN_RESOLVED,
    /** Engagement récurrent ou ponctuel ajouté, modifié ou retiré. */
    ENGAGEMENT_CHANGED,
    /** Disponibilité hebdomadaire déclarée modifiée. */
    AVAILABILITY_CHANGED,
    /** Ambition ajoutée, retirée ou modifiée. */
    AMBITION_CHANGED,
    /** Runtime adapter and named test admitted by the current registry, never a documentary claim. */
    METHOD_QUALIFIED,
    /** Informations devenues inconnues : retrait d'une source ou d'un consentement de lecture. */
    SOURCE_BECAME_UNKNOWN,
}

/** Un changement daté, causé et référencé ; jamais un résumé sans preuve. */
data class RevisionChange(
    val id: String,
    val kind: RevisionChangeKind,
    /** Ce que le changement est, en une phrase factuelle. */
    val natureFr: String,
    /** Identifiants exacts qui causent le changement (tentative, activité, douleur, engagement…). */
    val cause: String,
    val at: Long,
    val references: List<SourceRef>,
) {
    override fun toString() = "RevisionChange(REDACTED)"
}

/** État différentiel complet : changements structuraux + révision C3 entre les deux états. */
data class RevisionFacts(
    val at: Long,
    val beforeFingerprint: String,
    val afterFingerprint: String,
    val changes: List<RevisionChange>,
    /** Révision C3 calculée par `SelfModel.revise` : preuves valides, re-calculs, tendances retirées. */
    val revision: SelfRevision,
    val beforeReport: SelfReport,
    val afterReport: SelfReport,
) {
    val writes: Boolean get() = false
    override fun toString() = "RevisionFacts(REDACTED)"
}

/** Empreinte canonique du journal : tout fait, correction, suppression, douleur, engagement,
 *  disponibilité ou consentement change l'empreinte. Une proposition bâtie sur une empreinte
 *  passée ne peut pas être adoptée après un nouveau changement. */
object JournalFingerprint {
    private fun ordered(value: JsonElement): JsonElement = when (value) {
        is JsonObject -> JsonObject(value.toSortedMap().mapValues { ordered(it.value) })
        is JsonArray -> JsonArray(value.map(::ordered))
        else -> value
    }
    private fun goal(value: JsonElement): JsonElement = if (value is JsonObject) JsonObject(value.filterKeys { it != "heldPath" }) else value
    fun sameGoalFacts(left: Goal, right: Goal): Boolean =
        ordered(goal(Codec.json.encodeToJsonElement(Goal.serializer(), left))) == ordered(goal(Codec.json.encodeToJsonElement(Goal.serializer(), right)))
    fun of(journal: SelfJournal): String {
        val digest = MessageDigest.getInstance("SHA-256")
        fun feed(text: String) {
            val bytes = text.toByteArray(Charsets.UTF_8)
            val n = bytes.size
            digest.update(byteArrayOf((n ushr 24).toByte(), (n ushr 16).toByte(), (n ushr 8).toByte(), n.toByte()))
            digest.update(bytes)
        }
        fun json(value: JsonElement) = feed(ordered(value).toString())
        feed("c7-facts-v2")
        // Unselected declaration metadata is not a sporting fact. Keep its raw Entry in facts and
        // AmbitionAdoption.revision: readers authenticate selected sources and P4 checks every head.
        // Goal.ambitionConfiguration remains hashed below, including an explicit selection/change.
        val selectedIds = selectedConfigurationSources(journal).map { it.reference.id }.toSet()
        // A display receipt is presentation metadata, not a sporting fact. Its canonical head
        // remains in AmbitionAdoption.revision and the full P4 revision checks.
        journal.entries.filterNot { it.kind in setOf("assistant_turn", "conversation_meta", "editorial_shown") ||
            it.kind == AmbitionDeclarationDrafts.SOURCE_KIND && it.entity !in selectedIds }.sortedWith(compareBy({ it.kind }, { it.entity }, { it.id })).forEach { entry ->
            if (entry.kind == "goal") {
                // A held-path/decision write changes canonical heads, NOT the sporting fact. P4 still checks all heads.
                feed("goal:${entry.entity}:${entry.deleted}")
                val payload = runCatching { Codec.json.parseToJsonElement(entry.payload) }.getOrNull()
                if (payload == null) feed(entry.payload) else json(goal(payload))
            } else json(Codec.json.encodeToJsonElement(Entry.serializer(), entry))
        }
        journal.tests.sortedBy { it.id }.forEach { json(Codec.json.encodeToJsonElement(TestResult.serializer(), it)) }
        journal.observations.sortedBy { it.id }.forEach { json(Codec.json.encodeToJsonElement(Observation.serializer(), it)) }
        journal.input.activities.sortedBy { it.id }.forEach { json(Codec.json.encodeToJsonElement(Activity.serializer(), it)) }
        journal.input.pain.sortedBy { it.id }.forEach { json(Codec.json.encodeToJsonElement(Pain.serializer(), it.copy(rules = it.rules.sorted().toSet()))) }
        journal.input.goals.sortedBy { it.id }.forEach { json(goal(Codec.json.encodeToJsonElement(Goal.serializer(), it))) }
        journal.input.equipment.sortedBy { it.id }.forEach { json(Codec.json.encodeToJsonElement(Equipment.serializer(), it)) }
        journal.input.decisions.sortedBy { it.id }.forEach { json(Codec.json.encodeToJsonElement(Decision.serializer(), it)) }
        journal.input.sessions.sortedBy { it.id }.forEach { json(Codec.json.encodeToJsonElement(Session.serializer(), it)) }
        journal.engagements.sortedBy { it.id }.forEach { json(Codec.json.encodeToJsonElement(SportEngagement.serializer(), it)) }
        json(Codec.json.encodeToJsonElement(Settings.serializer(), journal.input.settings))
        feed("controls:${journal.input.declined}:${journal.input.live}")
        feed("health:${journal.health.granted}:${journal.health.fromInclusive}:${journal.health.untilExclusive}")
        feed(journal.admittedGuides?.sorted()?.joinToString("\u001F") ?: "<guides-unspecified>")
        return digest.digest().joinToString("") { "%02x".format(it) }
    }
}

private data class SelectedConfigurationSource(val goalId: String, val requirementId: String,
    val reference: AmbitionDeclarationReference)

private fun selectedConfigurationSources(journal: SelfJournal): List<SelectedConfigurationSource> =
    journal.input.goals.flatMap { goal -> goal.ambitionConfiguration?.choices.orEmpty().mapNotNull { choice ->
        choice.declarationRef?.takeIf { it.kind == "AMBITION_CONFIGURATION" }?.let {
            SelectedConfigurationSource(goal.id, choice.requirementId, it)
        }
    } }.distinct()

/** Détecteur de changements : jamais de seuil physiologique, seulement des faits datés. */
object RevisionFactsReader {

    fun read(pack: Pack, before: SelfJournal, after: SelfJournal,
             beforeAmbitions: List<com.programmesport.chemin.AmbitionSpec>,
             afterAmbitions: List<com.programmesport.chemin.AmbitionSpec>, now: Long): RevisionFacts {
        val changes = ArrayList<RevisionChange>()
        fun constraint(changeId: String, kind: RevisionChangeKind, nature: String,
            sourceKind: String, entity: String) {
            val head = after.entries.singleOrNull { it.kind == sourceKind && it.entity == entity }
            changes += RevisionChange(changeId, kind,
                nature + if (head == null) " Sans événement canonique de référence : changement non persistable." else "",
                entity, head?.recorded ?: now,
                head?.let { listOf(SourceRef(sourceKind, entity, it.id, it.recorded)) }.orEmpty())
        }
        fun sessions() {
            val beforeIds = before.input.activities.filter { it.at <= now && ActivityFacts.isObserved(it) }.map { it.id }.toSet()
            after.input.activities.sortedBy { it.at }.filter { it.at <= now && ActivityFacts.isObserved(it) && it.id !in beforeIds }.forEach { a ->
                val partial = a.state == ActivityState.PARTIAL
                val head = after.entries.singleOrNull { it.kind == "activity" && it.entity == a.id }
                changes += RevisionChange("session:${a.id}", RevisionChangeKind.SESSION_COMPLETED,
                    if (partial) "Séance partiellement réalisée enregistrée (${a.sport})."
                    else "Séance réalisée enregistrée (${a.sport}).",
                    a.id, head?.recorded ?: a.at, listOf(SourceRef("activity", a.id, head?.id, a.at)))
            }
        }
        fun planning() {
            fun intents(journal: SelfJournal): Map<String, Activity> {
                val heads = journal.entries.filter { it.kind == "activity" }
                val activities = if (heads.isEmpty()) journal.input.activities else heads.filterNot { it.deleted }
                    .map { Codec.json.decodeFromString(Activity.serializer(), it.payload) }
                return activities.filter(ActivityFacts::isIntent).associateBy { it.id }
            }
            val left = intents(before)
            val right = intents(after)
            ((left.keys - right.keys) + (right.keys - left.keys) +
                left.keys.intersect(right.keys).filter { left[it] != right[it] }).sorted().forEach { id ->
                constraint("planning:$id", RevisionChangeKind.ENGAGEMENT_CHANGED,
                    "Séance prévue ajoutée, modifiée ou retirée : l’occupation du planning est à relire, sans performance déduite.",
                    "activity", id)
            }
        }
        fun testResults() {
            // A protocol version identifies a protocol, never an immutable journal event.
            // Match the entire result against its unique canonical head; a neighbour at the same
            // protocol (or a newer recording) is not a witness for this result.
            fun exactHead(journal: SelfJournal, result: TestResult): Entry? = journal.entries
                .singleOrNull { it.kind == "test" && it.entity == result.id }
                ?.takeUnless { it.deleted }
                ?.takeIf { runCatching { Codec.json.decodeFromString<TestResult>(it.payload) }.getOrNull() == result }
            fun source(journal: SelfJournal, result: TestResult): SourceRef {
                val head = exactHead(journal, result)
                return SourceRef("test", result.id, head?.id, head?.recorded ?: result.at)
            }
            val beforeAttempts = before.tests.groupBy { it.attempt ?: it.id }
            val afterAttempts = after.tests.groupBy { it.attempt ?: it.id }
            (afterAttempts.keys - beforeAttempts.keys).forEach { attempt ->
                val t = afterAttempts[attempt]!!.maxBy { it.at }
                val protocol = pack.tests.singleOrNull { it.id == t.protocol && it.version == t.version }
                val comparable = t.at <= now && protocol != null && BenchmarkReducer.validResult(t) &&
                    t.context == "standardized" && t.respected && t.warmupDone && t.deviations.isEmpty() &&
                    t.conditions != null && (protocol.guided?.mode?.isRun != true || RunningGoals.eligible(protocol, t, now))
                val reference = source(after, t)
                changes += RevisionChange("test:$attempt",
                    if (comparable) RevisionChangeKind.TEST_RESULT_APPEARED else RevisionChangeKind.TEST_RESULT_UNCOMPARABLE,
                    if (comparable) "Résultat comparable nouveau au protocole ${t.protocol} (version ${t.version})."
                    else "Résultat reçu au protocole ${t.protocol} sans conditions comparables : visible, jamais une preuve de progression.",
                    attempt, reference.at ?: t.at, listOf(reference))
            }
            beforeAttempts.keys.intersect(afterAttempts.keys).forEach { attempt ->
                val left = beforeAttempts[attempt]!!.maxBy { it.at }
                val right = afterAttempts[attempt]!!.maxBy { it.at }
                if (left != right) {
                    val reference = source(after, right)
                    changes += RevisionChange("corrected:$attempt", RevisionChangeKind.RESULT_CORRECTED,
                        "Résultat corrigé au protocole ${right.protocol} : la conclusion antérieure n'est plus affirmée.",
                        attempt, reference.at ?: right.at, listOf(reference))
                }
            }
            (beforeAttempts.keys - afterAttempts.keys).forEach { attempt ->
                val t = beforeAttempts[attempt]!!.maxBy { it.at }
                val oldHead = exactHead(before, t)
                val removed = after.entries.singleOrNull { it.kind == "test" && it.entity == t.id }
                    ?.takeIf { it.deleted && oldHead != null && it.supersedes == oldHead.id }
                val reference = removed?.let { SourceRef("test", t.id, it.id, it.recorded) } ?: source(before, t)
                changes += RevisionChange("withdrawn:$attempt", RevisionChangeKind.RESULT_WITHDRAWN,
                    "Résultat retiré au protocole ${t.protocol} : ses conclusions deviennent injustifiées.",
                    attempt, reference.at ?: now, listOf(reference))
            }
        }
        fun observations() {
            val beforeIds = before.observations.associateBy { it.id }
            val afterIds = after.observations.associateBy { it.id }
            (afterIds.keys - beforeIds.keys).forEach { id ->
                val o = afterIds[id]!!
                changes += RevisionChange("obs:$id", RevisionChangeKind.OBSERVATION_APPEARED,
                    "Mesure déclarée nouvelle (${o.metric} ${o.value} ${o.unit}) : isolée, elle ne démontre aucune progression.",
                    id, o.at, listOf(SourceRef("observation", id, null, o.at)))
            }
            beforeIds.keys.intersect(afterIds.keys).forEach { id ->
                if (beforeIds[id] != afterIds[id]) changes += RevisionChange("obs-corrected:$id", RevisionChangeKind.RESULT_CORRECTED,
                    "Mesure déclarée corrigée (${afterIds[id]!!.metric}).", id, afterIds[id]!!.at, listOf(SourceRef("observation", id, null, afterIds[id]!!.at)))
            }
            (beforeIds.keys - afterIds.keys).forEach { id ->
                val o = beforeIds[id]!!
                val wasHealth = o.source.dataDomain == SourceDataDomain.HEALTH
                changes += RevisionChange("obs-withdrawn:$id",
                    if (wasHealth) RevisionChangeKind.SOURCE_BECAME_UNKNOWN else RevisionChangeKind.RESULT_WITHDRAWN,
                    if (wasHealth) "Mesure de santé retirée : l'information redevient inconnue."
                    else "Mesure déclarée supprimée : sa conclusion devient injustifiée.",
                    id, now, listOf(SourceRef("observation", id, null, o.at)))
            }
        }
        fun pain() {
            val beforePain = before.input.pain.associateBy { it.id }
            val afterPain = after.input.pain.associateBy { it.id }
            afterPain.toSortedMap().forEach { (id, pain) ->
                val old = beforePain[id]
                if (RestrictionGate.isOpen(pain, now) && old != pain) {
                    val head = after.entries.filter { it.kind == "pain" && it.entity == id }.maxByOrNull { it.recorded }
                    changes += RevisionChange("pain:$id", RevisionChangeKind.PAIN_ACTIVE,
                        if (old == null) "Douleur active déclarée (${pain.zone})." else "Douleur active amendée (${pain.zone}) : restrictions et sécurité à relire.",
                        id, head?.recorded ?: pain.at, listOf(SourceRef("pain", id, head?.id, pain.at)))
                } else if (old != pain && old?.status != "resolved" && pain.status == "resolved" && pain.at <= now) {
                    val head = after.entries.filter { it.kind == "pain" && it.entity == id }.maxByOrNull { it.recorded }
                    changes += RevisionChange("pain-resolved:$id", RevisionChangeKind.PAIN_RESOLVED,
                        "Résolution déclarée de la douleur ${pain.zone} : reprise à examiner, jamais automatique.",
                        id, head?.recorded ?: pain.at, listOf(SourceRef("pain", id, head?.id, pain.at)))
                }
            }
            (beforePain.keys - afterPain.keys).sorted().forEach { id ->
                val old = beforePain.getValue(id)
                if (old.status == "resolved" || old.at > now) return@forEach
                changes += RevisionChange("pain-withdrawn:$id", RevisionChangeKind.SOURCE_BECAME_UNKNOWN,
                    "Déclaration de douleur retirée : ce retrait ne prouve pas une guérison.", id, now,
                    listOf(SourceRef("pain", id, null, old.at)))
            }
        }
        fun engagements() {
            val beforeIds = before.engagements.associateBy { it.id }
            val afterIds = after.engagements.associateBy { it.id }
            ((beforeIds.keys - afterIds.keys) + (afterIds.keys - beforeIds.keys) +
                beforeIds.keys.intersect(afterIds.keys).filter { beforeIds[it] != afterIds[it] })
                .sorted().forEach { id ->
                    val e = afterIds[id] ?: beforeIds[id]!!
                    constraint("engagement:$id", RevisionChangeKind.ENGAGEMENT_CHANGED,
                        "Engagement « ${e.label} » ajouté, modifié ou retiré : la contrainte de planification change.",
                        "sport_engagement", id)
                }
        }
        fun availability() {
            val from = before.input.settings.weeklyMinutes ?: emptyMap()
            val to = after.input.settings.weeklyMinutes ?: emptyMap()
            if (from != to || before.input.settings.windows != after.input.settings.windows ||
                before.input.settings.timeZoneId != after.input.settings.timeZoneId || before.input.settings.coachMaxMinutes != after.input.settings.coachMaxMinutes ||
                before.input.settings.availability != after.input.settings.availability)
                constraint("availability", RevisionChangeKind.AVAILABILITY_CHANGED,
                    "Les budgets quotidiens déclarés ont changé ; les jours non déclarés restent inconnus.",
                    "settings", "preferences")
            val oldEquipment = before.input.equipment.associateBy { it.id }
            val newEquipment = after.input.equipment.associateBy { it.id }
            ((oldEquipment.keys - newEquipment.keys) + (newEquipment.keys - oldEquipment.keys) +
                oldEquipment.keys.intersect(newEquipment.keys).filter { oldEquipment[it] != newEquipment[it] })
                .sorted().forEach { id ->
                    constraint("equipment:$id", RevisionChangeKind.AVAILABILITY_CHANGED,
                        "Matériel déclaré ajouté, modifié ou retiré : les contraintes du chemin sont à relire.",
                        "equipment", id)
                }
        }

        fun ambitions() {
            val leftGoals = before.input.goals.associateBy { it.id }
            val rightGoals = after.input.goals.associateBy { it.id }
            val changedGoals = ((leftGoals.keys - rightGoals.keys) + (rightGoals.keys - leftGoals.keys) +
                leftGoals.keys.intersect(rightGoals.keys).filter {
                    !JournalFingerprint.sameGoalFacts(leftGoals.getValue(it), rightGoals.getValue(it))
                }).sorted()
            changedGoals.forEach { id ->
                val head = after.entries.filter { it.kind == "goal" && it.entity == id }.maxByOrNull { it.recorded }
                val goal = rightGoals[id] ?: leftGoals.getValue(id)
                val parent = goal.programId?.let { programId -> after.entries.singleOrNull { it.kind=="goal_program" && it.entity==programId } }
                val parentBefore = goal.programId?.let { programId -> before.entries.singleOrNull { it.kind=="goal_program" && it.entity==programId } }
                val inheritedChange = parent != parentBefore && (goal.inheritProgramDeadline || goal.inheritProgramPriority)
                val sources = listOf(SourceRef("goal", id, head?.id, head?.recorded ?: goal.modified)) +
                    if(inheritedChange && parent!=null) listOf(SourceRef("goal_program",parent.entity,parent.id,parent.recorded)) else emptyList()
                changes += RevisionChange("ambition:$id", RevisionChangeKind.AMBITION_CHANGED,
                    "Ambition canonique ajoutée, retirée ou modifiée (conditions, cible, statut, formulation, échéance, priorité ou héritage)." +
                        if (head == null) " Sans événement canonique de référence : changement non persistable." else "",
                    id, if(inheritedChange) parent?.recorded ?: goal.modified else head?.recorded ?: goal.modified,
                    sources)
            }
            if (beforeAmbitions != afterAmbitions && changedGoals.isEmpty()) {
                changes += RevisionChange("ambitions", RevisionChangeKind.AMBITION_CHANGED,
                    "Compréhension de l’ambition modifiée sans événement Goal canonique de référence : changement non persistable.",
                    "unreferenced-understanding", now, emptyList())
            }
        }

        fun healthGrant() {
            if (before.health.granted && (!after.health.granted ||
                    before.health.fromInclusive != after.health.fromInclusive || before.health.untilExclusive != after.health.untilExclusive) ||
                before.admittedGuides != null && after.admittedGuides != null && !after.admittedGuides.containsAll(before.admittedGuides))
                changes += RevisionChange("health-revoked", RevisionChangeKind.SOURCE_BECAME_UNKNOWN,
                    "Accès de lecture Santé retiré : les informations qu'il alimentait redeviennent inconnues.",
                    "health", now, emptyList())
        }
        fun selectedDeclarations() {
            selectedConfigurationSources(after).forEach { selected ->
                val ref = selected.reference
                val old = before.entries.filter { it.kind == AmbitionDeclarationDrafts.SOURCE_KIND && it.entity == ref.id }
                val current = after.entries.filter { it.entity == ref.id && it.kind in setOf(AmbitionDeclarationDrafts.SOURCE_KIND, "goal") }
                // Legacy Goal-backed declarations retain their existing path. Never replace one kind by another.
                if (old.isEmpty() && current.none { it.kind == AmbitionDeclarationDrafts.SOURCE_KIND }) return@forEach
                val head = current.singleOrNull()?.takeIf { it.kind == AmbitionDeclarationDrafts.SOURCE_KIND }
                val config = head?.takeUnless { it.deleted }?.let {
                    runCatching { Codec.json.decodeFromString<AmbitionConfiguration>(it.payload) }.getOrNull()
                }
                val previous = old.singleOrNull { it.id == ref.revision }
                val exact = ref.validShape() && head != null && !head.deleted && head.id == ref.revision &&
                    config != null && config.version == ref.version &&
                    config.choices.singleOrNull()?.requirementId == ref.sourceRequirementId &&
                    runCatching { AmbitionDeclarationDrafts.validate(config, pack) }.isSuccess &&
                    (previous == null || previous.id != head.id || previous == head)
                if (!exact) {
                    val witnesses = current.filter { it.kind == AmbitionDeclarationDrafts.SOURCE_KIND }
                        .ifEmpty { old.filter { it.id == ref.revision } }
                    changes += RevisionChange("selected-declaration:${selected.goalId}:${selected.requirementId}:${ref.id}:${ref.revision}",
                        RevisionChangeKind.SOURCE_BECAME_UNKNOWN,
                        "Le profil choisi pour cette ambition a changé ou n'est plus disponible. Relis ce choix.",
                        ref.id, witnesses.maxOfOrNull { it.recorded } ?: now,
                        witnesses.map { SourceRef(it.kind, it.entity, it.id, it.recorded) })
                }
            }
        }
        sessions(); planning(); testResults(); observations(); pain(); engagements(); availability(); ambitions(); healthGrant(); selectedDeclarations()
        val revision = SelfModel.revise(pack, before, after, now)
        // Empreintes C7 : la même échelle que celle qui identifie un chemin composé (JournalFingerprint) ;
        // les empreintes internes de la révision C3 restent disponibles dans `revision`.
        return RevisionFacts(now, JournalFingerprint.of(before), JournalFingerprint.of(after),
            changes.sortedWith(compareBy({ it.at }, { it.id })), revision,
            SelfModel.read(pack, before, now), SelfModel.read(pack, after, now))
    }
}
