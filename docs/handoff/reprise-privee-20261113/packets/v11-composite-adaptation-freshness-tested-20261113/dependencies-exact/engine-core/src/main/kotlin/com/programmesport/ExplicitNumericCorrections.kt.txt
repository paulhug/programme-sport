package com.programmesport

/** Explicit local retractions only. The caller's original phrase is never changed or persisted. */
object ExplicitNumericCorrections {
    internal data class Segment(val output: IntRange, val source: IntRange, val direct: Boolean)
    class Reading internal constructor(val rejectedRanges: List<IntRange>, val effectiveText: String,
        private val original: String, private val segments: List<Segment>) {
        fun rejects(range: IntRange): Boolean = rejectedRanges.any { it.first<=range.last && range.first<=it.last }
        /** Even an inherited unit in the effective reading cites the actual new source token. */
        fun originalRaw(range: IntRange): String {
            val part=segments.firstOrNull {range.first>=it.output.first && range.last<=it.output.last}
            if(part!=null) return if(part.direct) original.substring(part.source.first+range.first-part.output.first,
                part.source.first+range.last-part.output.first+1) else original.substring(part.source)
            val touched=segments.filter {it.output.first<=range.last && range.first<=it.output.last}
            val moved=touched.firstOrNull {!it.direct}
            return moved?.let {original.substring(it.source)} ?: effectiveText.substring(range)
        }
        override fun toString()="ExplicitNumericCorrections.Reading(REDACTED)"
    }
    private const val WS="[\\s  ]"
    private const val NUMBER="\\d+(?:[.,]\\d+)?(?::\\d{2}){0,2}(?:$WS*[-–]$WS*\\d+(?:[.,]\\d+)?)?"
    private const val UNIT="/\\s*km|kg|kil(?:o|ogramme)s?|km|metres?|m|heures?|h|minutes?|min|mn|secondes?|secs?|s|repetitions?|répétitions?|reps?|tractions?|pompes?|dips?|burpees?|thrusters?|squats?|%"
    private val token=Regex("($NUMBER)(?:$WS*($UNIT)(?![\\p{L}]))?",RegexOption.IGNORE_CASE)
    private val negative=Regex("\\b(?:pas|non|ni)$WS+($NUMBER)",RegexOption.IGNORE_CASE)
    private val correction=Regex("(?:,$WS*)?\\b(?:non$WS+plut[oô]t|plut[oô]t|pardon|rectification|je$WS+corrige)$WS*[:,]?$WS*(?=\\d)",RegexOption.IGNORE_CASE)
    private val boundary=Regex("[;\\n]|\\.(?!\\d)|\\bet\\b",RegexOption.IGNORE_CASE)
    private val negativeEnd=Regex("[);\\n]|,(?!\\d)|\\b(?:et|mais|plut[oô]t|actuellement|aujourd'hui|record|pointe|objectif|cible)\\b",RegexOption.IGNORE_CASE)
    private data class Token(val range:IntRange,val number:IntRange,val unit:String?)
    private data class Edit(val range:IntRange,val text:String,val source:IntRange)
    private fun unitKind(value:String?):String? {
        val raw=value?.lowercase() ?: return null
        val u=if(raw=="s") raw else raw.removeSuffix("s")
        return when {
            u=="kg" || u.startsWith("kilo") -> "load"
            u in setOf("m","metre","km") -> "distance"
            u in setOf("h","heure","min","mn","minute","s","sec","seconde") -> "duration"
            u.startsWith("/") -> "pace"
            u in setOf("rep","repetition","répétition") -> "count"
            else -> u
        }
    }
    fun read(phrase:String):Reading {
        val tokens=token.findAll(phrase).map {Token(it.range,it.groups[1]!!.range,it.groups[2]?.value)}.toList()
        if(tokens.isEmpty()) return Reading(emptyList(),phrase,phrase,listOf(Segment(phrase.indices,phrase.indices,true)))
        val depth=IntArray(phrase.length+1)
        for(i in phrase.indices) depth[i+1]=(depth[i]+when(phrase[i]) {'(','['->1;')',']'->-1;else->0}).coerceAtLeast(0)
        val rejected=linkedSetOf<Int>();val rectified=hashSetOf<Int>();val moved=hashSetOf<Int>()
        val anchors=hashMapOf<Int,Int>();val replacement=linkedMapOf<Int,Int>();val markers=mutableListOf<IntRange>()
        for(match in negative.findAll(phrase)) {
            val first=tokens.indexOfFirst {it.number.first==match.groups[1]!!.range.first}
            if(first<0) continue
            val end=negativeEnd.find(phrase,tokens[first].range.last+1)?.range?.first ?: phrase.length
            tokens.indices.filter {tokens[it].number.first>=tokens[first].number.first && tokens[it].number.first<end}.forEach(rejected::add)
        }
        for(marker in correction.findAll(phrase)) {
            val next=tokens.indexOfFirst {it.number.first==marker.range.last+1}
            if(next<0 || next in rejected) continue
            val from=boundary.findAll(phrase.take(marker.range.first)).lastOrNull()?.range?.last?.plus(1) ?: 0
            val previous=tokens.indices.lastOrNull {it !in rejected && tokens[it].range.last<marker.range.first &&
                tokens[it].number.first>=from && depth[tokens[it].number.first]==depth[tokens[next].number.first]} ?: continue
            val oldKind=unitKind(tokens[previous].unit);val newKind=unitKind(tokens[next].unit)
            // Missing unit can inherit the local quantity only at a boundary. A following
            // unknown word (e.g. "fois") may describe another dimension, never old kilometres/minutes.
            if(oldKind!=null && tokens[next].unit==null) {
                val following=Regex("^$WS*([\\p{L}]+)").find(phrase.substring(tokens[next].number.last+1))?.groupValues?.get(1)
                if(following!=null && !negativeEnd.matches(following)) continue
            }
            if(oldKind!=null && newKind!=null && oldKind!=newKind) continue
            val anchor=anchors[previous] ?: previous
            anchors[next]=anchor;replacement[anchor]=next
            rejected+=previous;rectified+=previous;moved+=next;markers+=marker.range
        }
        val edits=mutableListOf<Edit>()
        replacement.forEach { (old,new) ->
            val current=tokens[new];val ancestor=tokens[old]
            val inherited=current.unit==null
            val suffix=if(inherited) ancestor.unit?.let {" $it"}.orEmpty() else ""
            val text=if(inherited) phrase.substring(current.number)+suffix else phrase.substring(current.range)
            edits+=Edit(ancestor.range,text,current.range)
        }
        rejected.filter {it !in replacement.keys && it !in moved}.forEach {index ->
            val r=if(index in rectified)tokens[index].range else tokens[index].number
            edits+=Edit(r,"",r)
        }
        moved.filter {it !in replacement.keys}.forEach {edits+=Edit(tokens[it].range,"",tokens[it].range)}
        markers.forEach {edits+=Edit(it,"",it)}
        val out=StringBuilder();val segments=mutableListOf<Segment>();var cursor=0
        fun append(text:String,source:IntRange,direct:Boolean) {if(text.isEmpty())return;val start=out.length;out.append(text);segments+=Segment(start until out.length,source,direct)}
        for(edit in edits.distinctBy {it.range}.sortedBy {it.range.first}) {
            if(edit.range.first<cursor) continue
            if(cursor<edit.range.first)append(phrase.substring(cursor,edit.range.first),cursor until edit.range.first,true)
            append(edit.text,edit.source,false);cursor=edit.range.last+1
        }
        if(cursor<phrase.length)append(phrase.substring(cursor),cursor until phrase.length,true)
        return Reading(rejected.map {tokens[it].range}.sortedBy {it.first},out.toString(),phrase,segments)
    }
}
