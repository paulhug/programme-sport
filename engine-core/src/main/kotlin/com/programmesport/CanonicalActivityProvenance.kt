package com.programmesport

/** Current canonical transport evidence. Neither display names nor a manual correction grant access. */
object CanonicalActivityProvenance {
    enum class Classification { PUBLIC_SPORT, HEALTH, UNRESOLVED }
    class Reading internal constructor(val classification:Classification,val proofs:List<SourceRef>,
        private val canonical:Activity,private val exactHead:Boolean,private val manualMarkers:Set<String>,
        private val fileMarkers:Set<String>) {
        val shareableWithoutHealth:Boolean get()=classification==Classification.PUBLIC_SPORT
        internal val sourceBound:Boolean get()=exactHead
        /** Compatibility projection only. The canonical object and its evidence remain unchanged. */
        fun modelCopy(healthAllowed:Boolean):Activity? {
            if(!exactHead)return null
            if(healthAllowed)return canonical
            if(!shareableWithoutHealth)return null
            fun typed(source:Source)=if(source.dataDomain==null && source.origin==Origin.IMPORTED && source.recordId in fileMarkers)
                source.copy(dataDomain=SourceDataDomain.USER_FILE) else source
            return canonical.copy(rawObservationIds=canonical.rawObservationIds-manualMarkers,
                sources=canonical.sources.map(::typed),fieldSources=canonical.fieldSources.mapValues {typed(it.value)})
        }
        override fun toString()="CanonicalActivityProvenance.Reading(REDACTED)"
    }
    /** One immutable current-head index per read, never an ID-only cache across journal revisions. */
    class Context internal constructor(entries:List<Entry>) {
        private val heads=entries.toList().associateBy {it.kind to it.entity}
        private val unambiguous=entries.map {it.kind to it.entity}.distinct().size==entries.size &&
            entries.map {it.id}.distinct().size==entries.size
        private val raw=hashMapOf<String,Pair<Entry,RawActivityObservation>?>()
        private fun valid(entry:Entry)=!entry.deleted && Journal.validate(listOf(entry.copy(supersedes=null))).isEmpty()
        private fun observation(id:String):Pair<Entry,RawActivityObservation>? = raw.getOrPut(id) {
            val e=heads["raw_activity" to id] ?: return@getOrPut null
            if(!valid(e))return@getOrPut null
            val value=runCatching {Codec.json.decodeFromString<RawActivityObservation>(e.payload)}.getOrNull() ?: return@getOrPut null
            if(value.id!=id || value.id!=e.entity || value.receivedAt!=e.at)return@getOrPut null
            e to value
        }
        @Synchronized fun read(activity:Activity):Reading {
            val proofs=mutableListOf<SourceRef>()
            fun result(kind:Classification,exact:Boolean,manual:Set<String> = emptySet(),files:Set<String> = emptySet())=
                Reading(kind,proofs.toList(),activity,exact,manual,files)
            val head=heads["activity" to activity.id]
            val exact=unambiguous && head!=null && valid(head) &&
                runCatching {Codec.json.decodeFromString<Activity>(head.payload)==activity}.getOrDefault(false)
            if(!exact)return result(Classification.UNRESOLVED,false)
            proofs+=SourceRef("activity",activity.id,head!!.id,activity.at)
            val provenance=activity.sources+activity.fieldSources.values
            if(head.source==HealthImport.SOURCE || provenance.any {it.dataDomain==SourceDataDomain.HEALTH})return result(Classification.HEALTH,true)
            if(activity.sources.isEmpty())return result(Classification.UNRESOLVED,true)
            val manual=mutableSetOf<String>();val files=mutableSetOf<String>()
            // Legacy TCX fields can reference the exact validated transport even without raw IDs.
            val linked=activity.rawObservationIds+provenance.mapNotNull {it.recordId}.filter {id ->
                heads["raw_activity" to id]?.source=="tcx" }
            for(id in linked) {
                val pair=observation(id) ?: return result(Classification.UNRESOLVED,true)
                val (entry,value)=pair
                proofs+=SourceRef("raw_activity",id,entry.id,value.receivedAt)
                val sources=value.activity.sources+value.activity.fieldSources.values
                if(sources.any {it.dataDomain==SourceDataDomain.HEALTH} || entry.source==HealthImport.SOURCE)
                    return result(Classification.HEALTH,true)
                val manualProof=entry.source=="manual" && entry.sourceId==id && value.activity.id==activity.id &&
                    value.activity.rawObservationIds.isEmpty() && value.activity.sources.isNotEmpty() &&
                    sources.all {it.origin==Origin.MANUAL && it.dataDomain==null}
                val fileProof=entry.source=="tcx" && entry.sourceId==id && id.startsWith("tcx:") &&
                    value.activity.rawObservationIds.isEmpty() && value.activity.sources.isNotEmpty() &&
                    sources.all {it.dataDomain!=SourceDataDomain.HEALTH && (it.origin==Origin.MANUAL ||
                        it.origin==Origin.IMPORTED && it.recordId==id)} &&
                    provenance.any {it.recordId==id}
                when {manualProof->manual+=id;fileProof->files+=id;else->return result(Classification.UNRESOLVED,true)}
            }
            val publicSources=provenance.all {source -> source.dataDomain==SourceDataDomain.USER_FILE ||
                source.origin==Origin.MANUAL && source.dataDomain==null || source.origin==Origin.IMPORTED && source.recordId in files}
            return result(if(publicSources) Classification.PUBLIC_SPORT else Classification.UNRESOLVED,true,manual,files)
        }
        /** Internal source admission remains available even when an authorization projection
         * withheld the activity itself. No raw payload is added to that projection. */
        internal fun readCanonical(id:String):Reading? = heads["activity" to id]?.takeUnless {it.deleted}?.let {
            runCatching {Codec.json.decodeFromString<Activity>(it.payload)}.getOrNull()
        }?.let(::read)
        /** A repeated model boundary accepts only its own exact public projection, never a
         * caller's ID-only or partially sanitized object. Domain planning keeps the originals. */
        fun modelActivities(activities:List<Activity>,healthAllowed:Boolean):List<Activity> = activities.mapNotNull { activity ->
            val reading=read(activity)
            if(reading.sourceBound) reading.modelCopy(healthAllowed) else {
                val current=heads["activity" to activity.id]?.takeUnless {it.deleted}?.let {
                    runCatching {Codec.json.decodeFromString<Activity>(it.payload)}.getOrNull()
                }
                val proof=current?.let(::read)
                if(proof?.modelCopy(false)==activity) proof.modelCopy(healthAllowed) else null
            }
        }
        override fun toString()="CanonicalActivityProvenance.Context(REDACTED)"
    }
    fun fromCurrent(entries:List<Entry>):Context=Context(entries)
}
