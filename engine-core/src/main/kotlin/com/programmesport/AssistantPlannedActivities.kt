package com.programmesport

import java.time.*
import java.time.format.TextStyle
import java.time.temporal.TemporalAdjusters
import java.util.Locale

/** Read-only occurrence binding. A destination date never selects a different source occurrence. */
object AssistantPlannedActivities {
    private fun flat(text:String)=java.text.Normalizer.normalize(text.lowercase(Locale.ROOT),java.text.Normalizer.Form.NFD)
        .replace(Regex("\\p{M}+"),"").replace(Regex("[’']")," ")
    private val months=listOf("janvier","fevrier","mars","avril","mai","juin","juillet","aout","septembre","octobre","novembre","decembre")
    private val dateToken=Regex("\\b\\d{4}-\\d{2}-\\d{2}\\b|\\b\\d{1,2}/\\d{1,2}/\\d{4}\\b|\\b\\d{1,2}(?:er)?\\s+(?:${months.joinToString("|")})\\s+\\d{4}\\b")
    private val relative=Regex("\\b(?:apres demain|demain|aujourd hui|lundi|mardi|mercredi|jeudi|vendredi|samedi|dimanche)\\b")
    data class Day(val value:LocalDate?,val declared:Boolean)
    fun day(text:String,now:Long,zone:ZoneId):Day {
        val clean=flat(text);val today=Instant.ofEpochMilli(now).atZone(zone).toLocalDate()
        val tokens=dateToken.findAll(clean).toList()
        if(tokens.size>1)return Day(null,true)
        val remaining=dateToken.replace(clean," ")
        val relatives=relative.findAll(remaining).toList()
        if(tokens.isNotEmpty()) {
            val token=tokens.single().value
            val date=runCatching {
                when {
                    '/' in token -> token.split('/').let {LocalDate.of(it[2].toInt(),it[1].toInt(),it[0].toInt())}
                    '-' in token -> LocalDate.parse(token)
                    else -> token.split(Regex("\\s+")).let {LocalDate.of(it[2].toInt(),months.indexOf(it[1])+1,it[0].removeSuffix("er").toInt())}
                }
            }.getOrNull()
            // A weekday accompanying a full date must agree; relative destinations cannot be mixed.
            val agrees=date!=null && relatives.all { r -> DayOfWeek.entries.any {
                flat(it.getDisplayName(TextStyle.FULL,Locale.FRENCH))==r.value && it==date.dayOfWeek
            } }
            return Day(date.takeIf {agrees},true)
        }
        if(relatives.size>1)return Day(null,true)
        val token=relatives.singleOrNull()?.value
        val value=when(token) {
            "aujourd hui"->today;"demain"->today.plusDays(1);"apres demain"->today.plusDays(2)
            else->DayOfWeek.entries.singleOrNull {flat(it.getDisplayName(TextStyle.FULL,Locale.FRENCH))==token}
                ?.let {today.with(TemporalAdjusters.next(it))}
        }
        val incomplete=Regex("\\b\\d{1,2}(?:er)?\\s+(?:${months.joinToString("|")})\\b|\\b\\d{1,2}/\\d{1,2}\\b").containsMatchIn(clean)
        return Day(value,token!=null||incomplete||tokens.isNotEmpty())
    }
    data class MoveText(val source:String,val destination:String)
    fun moveText(text:String):MoveText {
        // Flattening preserves character positions for ordinary French diacritics/apostrophes.
        val canonical=java.text.Normalizer.normalize(text,java.text.Normalizer.Form.NFC)
        val clean=flat(canonical)
        val boundary=Regex("\\b(?:a|au|pour|vers)\\s+(?=(?:apres demain|demain|aujourd hui|lundi|mardi|mercredi|jeudi|vendredi|samedi|dimanche|\\d{4}-|\\d{1,2}/|\\d{1,2}(?:er)?\\s+(?:${months.joinToString("|")}))\\b)").find(clean)
        val index=boundary?.range?.first ?: relative.find(clean)?.range?.first
        return if(index==null) MoveText(text,text) else MoveText(canonical.take(index),canonical.substring(index))
    }
    fun select(text:String,world:AssistantWorld,selection:AssistantContextSelection?=null,requestedId:String?=null):Activity? {
        val attached=selection?.takeIf {it.kind=="activity"}?.id
        if(attached!=null && world.activities.none {it.id==attached})return null
        val words=text.split(Regex("[^\\p{L}\\p{N}_-]+"))
        val ids=world.activities.filter {it.id in words}.map {it.id}.toSet()
        if(ids.size>1 || attached!=null && ids.isNotEmpty() && ids!=setOf(attached))return null
        var candidates=world.activities.filter {it.state==ActivityState.PLANNED && it.sets.isEmpty()}
        if(attached!=null || ids.isNotEmpty()) candidates=candidates.filter {it.id==(attached?:ids.single())}
        val clean=" ${flat(text)} "
        val namedSports=world.activities.map {it.sport}.distinct().filter {sport ->
            listOf(sport,ContextLabels.sport(sport)).any {label->Regex("\\b${Regex.escape(flat(label))}\\b").containsMatchIn(clean)}
        }
        if(namedSports.isNotEmpty())candidates=candidates.filter {it.sport in namedSports}
        val courses=world.engagements.filter {it.label.length>=3 && clean.contains(" ${flat(it.label)} ")}
        if(courses.isNotEmpty())candidates=candidates.filter {a->courses.any {it.id==a.course?.engagementId}}
        else if(Regex("\\bcours\\b").containsMatchIn(clean) && attached==null && ids.isEmpty())return null
        val date=day(text,world.now,world.zone)
        if(date.declared) {
            val wanted=date.value?:return null
            candidates=candidates.filter {Instant.ofEpochMilli(it.at).atZone(world.zone).toLocalDate()==wanted}
        }
        if(selection?.kind=="period") {
            val from=selection.from?:return null;val until=selection.until?:return null
            candidates=candidates.filter {it.at>=from && it.at<=until}
        }
        if(attached==null && ids.isEmpty() && namedSports.isEmpty() && courses.isEmpty() && !date.declared) {
            val residue=clean.replace(Regex("\\b(?:annule|annuler|deplace|deplacer|decale|decaler|reporte|reporter|la|le|l|une|un|ma|mon|cette|cet|ce|seance|activite|entrainement|prevue|prevu|planifiee|planifie|je|veux|voudrais|souhaite|peux|pourrais|tu|s|il|te|plait)\\b")," ")
                .replace(Regex("[^a-z0-9]+"),"")
            if(residue.isNotEmpty())return null
        }
        if(selection?.kind in setOf("goal","program","session") && attached==null && ids.isEmpty() && namedSports.isEmpty() && courses.isEmpty() && !date.declared)return null
        return candidates.singleOrNull()?.takeIf {requestedId==null||it.id==requestedId}
    }
}
