package com.programmesport.programme

import com.programmesport.Exercise

/** Evidence stays on its named axis and retains its role and unit. No journal or model state. */
internal class ProgramSheetAiAttribution(phrase:String,private val catalog:List<Exercise>) {
    companion object {
        fun exercise(name:String,catalog:List<Exercise>):Exercise? {
            // The rules own generic bodyweight identities; a short alias cannot choose a catalogue variant.
            if(Regex("^(?:pompes?|tractions?|dips)$").matches(CatalogMatch.fold(name).trim())) {
                val id=ProgramSheet.parse(name,java.time.LocalDate.of(2000,1,1),catalog).goals.mapNotNull {it.exercise}.distinct().singleOrNull()
                return catalog.singleOrNull {it.id==id}
            }
            return CatalogMatch.find(name,catalog)
        }
    }
    enum class Role { START, PEAK, TARGET }
    private data class Anchor(val from:Int,val until:Int,val exercise:String?=null,val kind:ProgramSheet.Kind?=null)
    private data class Word(val stem:String,val from:Int,val until:Int)
    private val text=CatalogMatch.fold(com.programmesport.ExplicitNumericCorrections.read(phrase).effectiveText).replace('\u00a0',' ').replace('\u202f',' ')
    private val anchors:List<Anchor>
    init {
        val words=Regex("[a-z0-9]+").findAll(text).mapNotNull {m->CatalogMatch.stems(m.value).singleOrNull()?.let {Word(it,m.range.first,m.range.last+1)}}.toList()
        val candidates=mutableListOf<Anchor>()
        fun name(name:String,exercise:String) {
            val key=CatalogMatch.stems(name);if(key.isEmpty())return
            for(i in 0..words.size-key.size)if(key.indices.all {words[i+it].stem==key[it]}) {
                val from=words[i].from;val until=words[i+key.lastIndex].until
                if(exercise(text.substring(from,until),catalog)?.id==exercise)candidates+=Anchor(from,until,exercise)
            }
        }
        catalog.forEach {e->(listOf(e.fr,CatalogMatch.shortName(e),e.id.replace('_',' '))+e.aliases).distinct().forEach {name(it,e.id)}}
        mapOf("tractions" to "pullup","pompes" to "pushup","développé couché" to "bench","soulevé de terre" to "deadlift").forEach { (label,id)->name(label,id) }
        // Include the catalogue's own one-word synonyms (e.g. « planche »), never a model alias.
        words.forEach {w->exercise(text.substring(w.from,w.until),catalog)?.let {e->candidates+=Anchor(w.from,w.until,e.id)}}
        fun semantic(pattern:String,kind:ProgramSheet.Kind) {Regex(pattern).findAll(text).forEach {candidates+=Anchor(it.range.first,it.range.last+1,kind=kind)}}
        semantic("\\b(?:cardio|endurance|souffle)\\b",ProgramSheet.Kind.CARDIO)
        semantic("\\b(?:grip|prehension|poigne)\\b",ProgramSheet.Kind.GRIP)
        semantic("\\b(?:poids|gras|graisse|composition corporelle|masse grasse)\\b",ProgramSheet.Kind.BODY_WEIGHT)
        semantic("\\ballure\\b",ProgramSheet.Kind.PACE)
        // Specific catalogue names own their complete span; generic aliases cannot reassign a variant.
        val longest=mutableListOf<Anchor>()
        candidates.distinct().sortedWith(compareByDescending<Anchor> {it.until-it.from}.thenBy {it.from}).forEach {a->
            if(longest.none {a.from<it.until&&a.until>it.from})longest+=a
        }
        anchors=longest.sortedBy {it.from}
    }
    private fun same(a:Anchor,b:Anchor)=a.exercise==b.exercise&&a.kind==b.kind
    private val delimiter=Regex(";|\\n|\\.(?!\\d)|,|\\+|&|\\bet\\b|\\bpuis\\b|\\bainsi que\\b")
    private fun boundary(left:Anchor,right:Anchor,next:Boolean=false):Int {
        val between=text.substring(left.until,right.from)
        delimiter.findAll(between).lastOrNull()?.let {return left.until+it.range.last+1}
        if(!next)Regex("\\b\\d+(?:[.,]\\d+)?\\s*(?:kg|reps?|repetitions?|s|min)?\\s*$").find(between)?.let {return left.until+it.range.first}
        return right.from
    }
    private fun spans(kind:ProgramSheet.Kind,exercise:String?):List<String> {
        val groups=mutableListOf<Pair<Int,Int>>()
        anchors.forEachIndexed {i,a->
            val matching=if(exercise!=null)a.exercise==exercise else a.kind==kind
            if(matching) {
                var first=i;var last=i
                while(first>0&&same(anchors[first-1],a))first--
                while(last<anchors.lastIndex&&same(anchors[last+1],a))last++
                val from=if(first==0)0 else boundary(anchors[first-1],anchors[first],next=true)
                val until=if(last==anchors.lastIndex)text.length else boundary(anchors[last],anchors[last+1])
                groups+=from to until
            }
        }
        return groups.distinct().map {text.substring(it.first,it.second)}
    }
    private val localSheets=mutableMapOf<String,ProgramSheet.Sheet>()
    private fun supports(span:String,kind:ProgramSheet.Kind,exercise:String?):Boolean =
        localSheets.getOrPut(span) {ProgramSheet.parse(span,java.time.LocalDate.of(2000,1,1),catalog)}.goals.any {
            it.kind==kind && (exercise==null || it.exercise==exercise)
        }
    private fun unambiguous(kind:ProgramSheet.Kind,exercise:String?):Boolean {
        val matching=anchors.filter {if(exercise!=null)it.exercise==exercise else it.kind==kind}
        return matching.zipWithNext().none {(left,right)->Regex(";|\\n").containsMatchIn(text.substring(left.until,right.from))}
    }
    fun windowSeconds(kind:ProgramSheet.Kind,exercise:String?):Int? = spans(kind,exercise).flatMap {span->
        localSheets.getOrPut(span) {ProgramSheet.parse(span,java.time.LocalDate.of(2000,1,1),catalog)}.goals
            .filter {it.kind==kind&&(exercise==null||it.exercise==exercise)}.mapNotNull {it.windowSeconds}
    }.distinct().singleOrNull()
    fun mentioned(kind:ProgramSheet.Kind,exercise:String?)=unambiguous(kind,exercise)&&spans(kind,exercise).any {supports(it,kind,exercise)}
    fun permits(kind:ProgramSheet.Kind,exercise:String?,role:Role,value:Double):Boolean {
        if(!unambiguous(kind,exercise) || !value.isFinite() || value<0 || kind in setOf(ProgramSheet.Kind.CARDIO,ProgramSheet.Kind.GRIP))return false
        return spans(kind,exercise).any {span->supports(span,kind,exercise)&&values(span,kind).any {it.first==role&&kotlin.math.abs(it.second-value)<0.000001}}
    }
    private fun values(span:String,kind:ProgramSheet.Kind):List<Pair<Role,Double>> {
        val out=mutableListOf<Pair<Role,Double>>()
        val number=Regex("(?<!\\d)(?<!\\d[.,:])\\d+(?:[.,]\\d+)?(?::\\d{2})?(?!\\d|[.,:]\\d)")
        val tokens=number.findAll(span).toList()
        val range=Regex("\\bde\\s+(\\d+(?:[.,]\\d+)?)\\s*(?:kg|kilos?|repetitions?|reps?)?\\s+(?:a|vers|jusqu'a)\\s+(\\d+(?:[.,]\\d+)?)").findAll(span).toList()
        for(m in tokens) {
            val before=span.substring(0,m.range.first)
            val after=span.substring(m.range.last+1)
            if(before.trimEnd().lastOrNull() in setOf('-','−') || Regex("\\b(?:non|pas|plutot que)\\s*$").containsMatchIn(before))continue
            // Dates, percentages, performance windows and repetition prescriptions are not another measure.
            if(Regex("^\\s*[/.-]\\s*\\d").containsMatchIn(after) || Regex("\\d\\s*[/.-]\\s*$").containsMatchIn(before))continue
            val unit=Regex("^\\s*(kg|kilogrammes?|kilos?|g|grammes?|km|kilometres?|m|metres?|min(?:utes?)?|s|sec(?:ondes?)?|h|heures?|repetitions?|reps?|%)\\b").find(after)?.groupValues?.get(1)
            val raw=m.value.replace(',','.').toDoubleOrNull()
            val amount=when(kind) {
                ProgramSheet.Kind.BODY_WEIGHT -> if(Regex("\\bpoids\\b").containsMatchIn(span)) when(unit){null,"kg","kilogramme","kilogrammes","kilo","kilos"->raw;"g","gramme","grammes"->raw?.div(1000);else->null}else null
                ProgramSheet.Kind.LIFT -> when(unit){null,"kg","kilogramme","kilogrammes","kilo","kilos"->raw;"g","gramme","grammes"->raw?.div(1000);else->null}
                ProgramSheet.Kind.REPS -> if(unit==null||unit.startsWith("rep"))raw else null
                ProgramSheet.Kind.TIME -> when {unit?.startsWith("min")==true->raw?.times(60);unit?.startsWith("h")==true->raw?.times(3600);unit=="s"||unit?.startsWith("sec")==true->raw;else->null}
                ProgramSheet.Kind.DISTANCE -> when(unit){"km","kilometre","kilometres"->raw?.times(1000);"m","metre","metres"->raw;else->null}
                ProgramSheet.Kind.PACE -> if(':' in m.value&&Regex("^\\s*/\\s*km\\b").containsMatchIn(after))m.value.split(':').let {it[0].toDouble()*60+it[1].toDouble()}else null
                else->null
            }?:continue
            if(Regex("\\ben\\s*$").containsMatchIn(before)&&kind==ProgramSheet.Kind.REPS)continue
            val currentRange=range.singleOrNull {m.range.first in it.range}
            val role=if(currentRange!=null) {
                if(m.range.first==currentRange.groups[1]!!.range.first)Role.START else Role.TARGET
            } else {
                val marks=Regex("\\b(?:actuellement|actuel|depart|bloque a|j'en suis a|je suis a|je fais|je tiens|record|pointe|maximum|pic|objectif|cible|viser|vise|atteindre|plutot)\\b").findAll(before).toList()
                val mark=marks.lastOrNull()
                val prior=tokens.lastOrNull {it.range.last<m.range.first}
                if(mark!=null&&(prior==null||mark.range.last>prior.range.last))when(mark.value) {
                    "record","pointe","maximum","pic"->Role.PEAK
                    "objectif","cible","viser","vise","atteindre","plutot"->Role.TARGET
                    else->Role.START
                }else Role.TARGET
            }
            out+=role to amount
        }
        return out
    }
}
