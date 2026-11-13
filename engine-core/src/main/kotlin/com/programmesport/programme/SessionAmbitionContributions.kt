package com.programmesport.programme

import com.programmesport.*
import com.programmesport.chemin.c4.PathFacts
import com.programmesport.chemin.c6.AmbitionAdoption
import com.programmesport.chemin.c6.AmbitionProtocols
import java.time.ZoneId

/** Factual source comparison only. No goal completion, physiological gain or new prescription. */
object SessionAmbitionContributions {
    enum class ChangeKind { ADDED, CORRECTED, WITHDRAWN, RESTORED }
    enum class Window { NOT_REQUESTED, NOT_DOCUMENTED, WITHIN_RECORDED_WINDOW, OUTSIDE_RECORDED_WINDOW }
    data class Witness(val source: SourceRef, val parent: SourceRef? = null)
    data class Work(val result: SetResult, val witness: Witness, val window: Window, val loadFr: String)
    data class ActivityWork(val source: SourceRef, val sport: String, val elapsedSeconds: Long?, val activeSeconds: Long?, val distanceM: Double?)
    data class ReferenceChange(val kind: ChangeKind, val before: ProgramProgress.Point?, val after: ProgramProgress.Point?,
        val witnesses: List<Witness>)
    data class Row(val goal: ProgramSheet.Goal, val declaredStart: Double?, val work: List<Work>,
        val beforeReference: ProgramProgress.Point?, val afterReference: ProgramProgress.Point?,
        val changes: List<ReferenceChange>, val comparableReferenceDelta: Double?, val contextChanged: Boolean,
        val partial: Boolean, val factsFr: List<String>, val activityWork: ActivityWork? = null, val referenceWitnesses: List<Witness> = emptyList())
    data class Ambition(val id: String, val before: CanonicalProgramContext.View?, val after: CanonicalProgramContext.View?,
        val sources: List<SourceRef>, val rows: List<Row>, val healthSensitive: Boolean) {
        override fun toString()="SessionAmbitionContributions.Ambition(REDACTED)"
    }
    data class Reading(val activityId: String, val beforeActivity: Activity?, val afterActivity: Activity?,
        val activitySources: List<SourceRef>, val ambitions: List<Ambition>, val beforeRevision: String,
        val afterRevision: String, val healthAuthorized: Boolean, val activityHealthSensitive: Boolean,
        val provenanceSources:List<SourceRef> = emptyList()) {
        val writes: Boolean get()=false
        override fun toString()="SessionAmbitionContributions.Reading(REDACTED)"
        /** The existing privacy policy withholds a whole body-containing ambition, not just its last line. */
        fun modelFacts(healthAllowed: Boolean): List<String> {
            if(activityHealthSensitive && !(healthAllowed && healthAuthorized)) return emptyList()
            return ambitions.filter { !it.healthSensitive || healthAllowed && healthAuthorized }.flatMap { ambition ->
                ambition.rows.flatMap { row -> row.factsFr.map { fact ->
                    (if(ambition.healthSensitive || activityHealthSensitive) AssistantModelPrivacy.BODY_GOAL_MARKER+" " else "")+fact
                } }
            }
        }
    }

    /** Current metadata is fixed on both sides; only the real predecessor activity head changes.
     * This is a source-revision comparison, never a reconstruction of an imagined global past. */
    fun fromRevision(pack: Pack, heads: List<Entry>, previous: Entry?, activityId: String,
        now: Long, zone: ZoneId, healthAllowed: Boolean? = null): Reading {
        val current=requireNotNull(heads.singleOrNull {it.kind=="activity" && it.entity==activityId})
        require(current.supersedes==previous?.id) { "La révision précédente de la séance manque : aucun avant n’est supposé." }
        require(previous==null || previous.kind=="activity" && previous.entity==activityId)
        require(Journal.validate(listOfNotNull(previous?.copy(supersedes=null),current)).isEmpty()) {
            "Les révisions de la séance ne forment pas une source valide."
        }
        val old=heads.filterNot {it.kind=="activity" && it.entity==activityId}+listOfNotNull(previous)
        fun facts(entries:List<Entry>)=if(healthAllowed==null) AmbitionAdoption.facts(pack,entries,now)
            else PathFacts.authorized(pack,entries,now,healthAllowed)
        return readInternal(facts(old),facts(heads),activityId,zone,
            CanonicalActivityProvenance.fromCurrent(old),CanonicalActivityProvenance.fromCurrent(heads))
    }

    fun read(before: PathFacts, after: PathFacts, activityId: String, zone: ZoneId): Reading =
        readInternal(before,after,activityId,zone,CanonicalActivityProvenance.fromCurrent(before.journal.entries),
            CanonicalActivityProvenance.fromCurrent(after.journal.entries))

    /** Original transport proof is captured before the authorization projection; it never
     * republishes withheld raw payloads or changes the journal delivered to a model. */
    private fun readInternal(before: PathFacts, after: PathFacts, activityId: String, zone: ZoneId,
        beforeProof:CanonicalActivityProvenance.Context,afterProof:CanonicalActivityProvenance.Context): Reading {
        require(before.at<=after.at)
        require(AmbitionProtocols.packFingerprint(before.pack)==AmbitionProtocols.packFingerprint(after.pack)) {
            "Le catalogue a changé : relis les deux états avant de comparer les repères."
        }
        // Both states are examined at the same clock. Time passing is not attributed to the session.
        val left=before.copy(at=after.at)
        val b=SportJournalSnapshot.fromCurrent(left.pack,left.journal.entries)
        val a=SportJournalSnapshot.fromCurrent(after.pack,after.journal.entries)
        fun activity(snapshot:SportJournalSnapshot):Activity? = snapshot.entries.singleOrNull {
            it.kind=="activity" && it.entity==activityId && !it.deleted
        }?.let { Codec.json.decodeFromString<Activity>(it.payload) }
        val old=activity(b);val current=activity(a)
        val sourceHeads=(b.entries+a.entries).filter {it.kind=="activity" && it.entity==activityId}.distinct()
        require(sourceHeads.isNotEmpty()) { "Aucune source canonique pour cette séance ; aucun bilan de contribution n’est inventé." }
        // A stored realization dated after this reading is a source, not work already observed.
        val observed=current?.takeIf {it.at<=after.at && ActivityFacts.isTrainingInput(it)}
        val restored=b.entries.any {it.kind=="activity" && it.entity==activityId && it.deleted}
        fun goalIds(snapshot:SportJournalSnapshot)=snapshot.entries.filter {it.kind=="goal" && !it.deleted}
            .map {Codec.json.decodeFromString<Goal>(it.payload)}.filter(AmbitionAdoption::isAmbition).map {it.id}
        fun context(id:String,facts:PathFacts):CanonicalProgramContext.Reading? = if(facts.journal.entries.any {
            it.kind=="goal" && it.entity==id && !it.deleted }) CanonicalProgramContext.read(id,facts,zone) else null
        fun source(snapshot:SportJournalSnapshot,kind:String,id:String,at:Long?):SourceRef =
            SourceRef(kind,id,snapshot.entries.singleOrNull {it.kind==kind && it.entity==id}?.id,at)
        fun witness(snapshot:SportJournalSnapshot,point:ProgramProgress.Point):Witness {
            val kind=point.sourceKind ?: "unknown"
            return Witness(source(snapshot,kind,point.sourceId,point.at),point.sourceParentId?.let {
                source(snapshot,"activity",it,snapshot.input.activities.single {a ->a.id==it}.at)
            })
        }
        fun related(point:ProgramProgress.Point)=point.sourceKind=="set" && point.sourceParentId==activityId ||
            point.sourceKind=="activity" && point.sourceId==activityId
        fun pointKey(point:ProgramProgress.Point)=Triple(point.sourceKind,point.sourceParentId,point.sourceId)
        val ambitions=(goalIds(b)+goalIds(a)).distinct().map { id ->
            val bc=context(id,left);val ac=context(id,after)
            val oldReads=bc?.let {ProgramProgress.read(it.view.sheet,b.input,left.journal.tests,after.at,left.journal.observations,zone)}.orEmpty()
            val newReads=ac?.let {ProgramProgress.read(it.view.sheet,a.input,after.journal.tests,after.at,after.journal.observations,zone)}.orEmpty()
            val goals=ac?.view?.sheet?.goals ?: bc!!.view.sheet.goals
            val rows=goals.map { goal ->
                fun same(g:ProgramSheet.Goal)=g.kind==goal.kind && g.exercise==goal.exercise
                val br=oldReads.singleOrNull {same(it.goal)}
                val ar=newReads.singleOrNull {same(it.goal)}
                val previous=br?.points.orEmpty().filter(::related).associateBy(::pointKey)
                val next=ar?.points.orEmpty().filter(::related).associateBy(::pointKey)
                val changes=(previous.keys+next.keys).distinct().mapNotNull { key ->
                    val p=previous[key];val n=next[key]
                    if(p==n) null else ReferenceChange(when {p==null && restored->ChangeKind.RESTORED;p==null->ChangeKind.ADDED;n==null->ChangeKind.WITHDRAWN;else->ChangeKind.CORRECTED},
                        p,n,listOfNotNull(p?.let {witness(b,it)},n?.let {witness(a,it)}).distinct())
                }
                val work=observed?.sets.orEmpty().filter {it.exercise==goal.exercise && it.block in setOf(Block.MAIN,Block.CORE) &&
                    it.at in observed!!.at..after.at && ResultValidation.valid(it)}.map { set ->
                    val window=goal.windowSeconds?.let { requested ->
                        when {set.seconds==null || set.reps==null->Window.NOT_DOCUMENTED
                            set.seconds!!<=requested->Window.WITHIN_RECORDED_WINDOW
                            else->Window.OUTSIDE_RECORDED_WINDOW}
                    } ?: Window.NOT_REQUESTED
                    Work(set,Witness(SourceRef("set",set.id,null,set.at),source(a,"activity",activityId,observed!!.at)),window,set.load.label()+when(set.load.kind) {
                        LoadKind.PAIR -> " (kg par main, sans conversion en total)"
                        LoadKind.BAR_TOTAL -> " (kg au total, barre comprise)"
                        LoadKind.MACHINE -> " (kg affichés sur la machine)"
                        else -> ""
                    })
                }
                val changedContext=bc==null || ac==null || br?.goal!=ar?.goal ||
                    bc.view.resolved.deadline!=ac.view.resolved.deadline || bc.view.resolved.priority!=ac.view.resolved.priority
                val added=changes.singleOrNull()?.takeIf {it.kind==ChangeKind.ADDED}?.after
                val comparableBefore=added?.let { p ->br?.points?.lastOrNull {it.comparisonKey==p.comparisonKey && it.estimated==p.estimated} }
                val delta=if(!changedContext && comparableBefore!=null && added!=null && current?.state==ActivityState.COMPLETED && old?.let(ActivityFacts::isObserved)!=true && !current.corrected &&
                    ProgramProgress.comparisonAdmission(added)==ProgramProgress.ComparisonAdmission.ADMITTED &&
                    ProgramProgress.comparisonAdmission(comparableBefore)==ProgramProgress.ComparisonAdmission.ADMITTED)
                    added.value-comparableBefore.value else null
                val partial=current?.state==ActivityState.PARTIAL
                val activityWork=observed?.takeIf {goal.kind==ProgramSheet.Kind.CARDIO}?.let {
                    ActivityWork(source(a,"activity",it.id,it.at),it.sport,it.duration,it.activeDuration,it.distanceM)
                }
                val facts=buildList {
                    add(ProgramSheet.lineFr(goal))
                    if(changedContext) add("Le contexte canonique du programme a changé ; aucune différence n’est présentée comme un gain de capacité.")
                    if(partial && (work.isNotEmpty() || activityWork!=null)) add("Réalisation partielle : séries observées conservées pour la charge et la sûreté, sans repère validé ni réussite créditée.")
                    work.forEach { item ->
                        val result=item.result
                        add("Série ${result.ordinal} enregistrée : " + listOfNotNull(result.reps?.let {"$it répétitions"+if(result.perSide) " par côté" else ""},
                            result.seconds?.let {"$it s"+if(result.perSide) " par côté" else ""},result.distanceM?.let {"$it m"}).joinToString(" · ")+" · ${item.loadFr}.")
                        if(item.window==Window.OUTSIDE_RECORDED_WINDOW) add("Le temps enregistré dépasse la fenêtre de ${goal.windowSeconds} s : ce résultat ne confirme pas cette condition.")
                        if(item.window==Window.WITHIN_RECORDED_WINDOW) add("Durée enregistrée dans la fenêtre demandée de ${goal.windowSeconds} s ; ce constat n’attribue aucun maximum ni test standardisé.")
                        if(item.window==Window.NOT_DOCUMENTED) add("Le compte ou la durée manque : aucune conformité à la fenêtre n’est déduite.")
                    }
                    if(changes.any {it.kind==ChangeKind.CORRECTED}) add("Un repère de cette source a été corrigé ; ce changement de données n’est pas un progrès sportif démontré.")
                    if(changes.any {it.kind==ChangeKind.RESTORED}) add("Un repère a été restauré après une révision du journal ; ce n’est pas une nouvelle performance.")
                    if(changes.any {it.kind==ChangeKind.WITHDRAWN}) add("Un repère de cette source a été retiré ; aucune baisse de capacité n’est déduite.")
                    changes.filter {it.kind==ChangeKind.ADDED}.forEach { change ->
                        val point=requireNotNull(change.after)
                        add("Repère admis par le moteur : ${point.readingFr}" + if(point.estimated) " — estimation, pas une charge maximale mesurée." else ".")
                    }
                    if(delta!=null) add("Écart entre deux repères de même convention : $delta ${ar!!.unitFr}. Aucune causalité ni date d’atteinte n’en est déduite.")
                    if(work.isEmpty() && goal.kind==ProgramSheet.Kind.GRIP) add("Aucune suspension enregistrée dans cette séance ; les tractions ne mesurent pas le grip.")
                    if(goal.kind==ProgramSheet.Kind.BODY_WEIGHT) add("Aucune mesure corporelle n’est attribuée à cette séance ; les séries ne mesurent ni le gras ni sa variation.")
                    if(goal.kind==ProgramSheet.Kind.CARDIO) {
                        activityWork?.let { volume ->
                            val label="Activité"
                            add("$label enregistrée : " + listOfNotNull(volume.elapsedSeconds?.let {"durée écoulée $it s"},
                                volume.activeSeconds?.let {"durée active $it s"},volume.distanceM?.let {"distance $it m"}).joinToString(" · ")+". Volume observé, pas mesure de capacité.")
                        }
                        add("Cette séance ne mesure pas une capacité cardio ; aucun score, allure de capacité ou progrès cardio n’est inventé.")
                    }
                    if(work.isNotEmpty() && changes.isEmpty() && !partial) add("Ces faits restent consultables ; ils ne créent pas de nouveau repère comparable dans les conditions de cet objectif.")
                    if(work.isEmpty() && changes.isEmpty() && goal.kind !in setOf(ProgramSheet.Kind.GRIP,ProgramSheet.Kind.BODY_WEIGHT,ProgramSheet.Kind.CARDIO))
                        add("Aucun fait de cette séance n’est admis pour cette cible.")
                    add("Le niveau déclaré reste un départ déclaré, sans date de mesure. Aucune cible n’est marquée atteinte par ce bilan.")
                }
                val unspecifiedComposition=goal.kind==ProgramSheet.Kind.BODY_WEIGHT && goal.unit!="kg"
                val beforePoint=if(unspecifiedComposition) null else comparableBefore ?: br?.points?.lastOrNull()
                val afterPoint=if(unspecifiedComposition) null else ar?.points?.lastOrNull()
                Row(goal,goal.start,work,beforePoint,afterPoint,changes,delta,changedContext,partial,facts,activityWork,
                    listOfNotNull(beforePoint?.let {witness(b,it)},afterPoint?.let {witness(a,it)}).distinct())
            }
            val parentIds=listOfNotNull(bc?.view?.sourceGoal?.programId,ac?.view?.sourceGoal?.programId).toSet()
            val refs=(b.entries+a.entries).filter {it.kind=="goal" && it.entity==id || it.kind=="goal_program" && it.entity in parentIds}
                .distinct().map {SourceRef(it.kind,it.entity,it.id,it.at)}
            val privateGoal=listOfNotNull(bc?.view?.sourceGoal,ac?.view?.sourceGoal).any(AssistantModelPrivacy::goalContainsHealth)
            Ambition(id,bc?.view,ac?.view,refs,rows,privateGoal)
        }
        val beforeProvenance=beforeProof.readCanonical(activityId)
        val afterProvenance=afterProof.readCanonical(activityId)
        val provenance=listOfNotNull(beforeProvenance,afterProvenance)
        return Reading(activityId,old,current,sourceHeads.map {SourceRef("activity",activityId,it.id,it.at)},ambitions,
            left.canonicalRevision,after.canonicalRevision,left.assistantHealthAuthorized==true && after.assistantHealthAuthorized==true,
            provenance.any {!it.shareableWithoutHealth},provenance.flatMap {it.proofs}.distinct())
    }
}
