package com.programmesport

import java.text.Normalizer
import java.util.Locale
import java.util.UUID

data class GoalDraft(val original: String, val goal: Goal?, val issue: String?)

/** Restricted offline grammar. Unrecognized words/dates never silently activate an objective. */
object GoalDrafts {
    private fun normalize(s: String) = Normalizer.normalize(s, Normalizer.Form.NFD)
        .replace(Regex("\\p{M}+"), "").lowercase(Locale.ROOT).trim()

    fun parse(pack: Pack, text: String, now: Long): List<GoalDraft> {
        if(text.length > 4000) return listOf(GoalDraft(text.take(100),null,"Phrase trop longue : 4 000 caractères maximum."))
        val parts = text.split(Regex("[;\\n]+|\\s+et\\s+", RegexOption.IGNORE_CASE)).map {it.trim()}.filter {it.isNotEmpty()}
        if(parts.size > 10) return listOf(GoalDraft("",null,"Dix objectifs maximum par proposition."))
        return parts.mapIndexed { index, original ->
            try {
                var body = normalize(original).removePrefix("je veux ").removePrefix("faire ").trim()
                val due = Regex("\\s+avant(?: le)? (\\d{2}/\\d{2}/\\d{4})$").find(body)
                val deadline = due?.let { GoalDates.parse(it.groupValues[1]) }
                if(due!=null) body=body.removeRange(due.range).trim()
                require(!body.contains("avant")) {"Indiquez une échéance complète JJ/MM/AAAA, ou retirez-la."}
                val id=UUID.nameUUIDFromBytes("$now:$index:$original".toByteArray()).toString()
                fun make(name:String,quality:String,metric:String,target:Double?,unit:String,spec:ExerciseGoalSpec?=null,lower:Boolean?=null)=
                    Goal(id,name,quality,metric,target,unit,1.0,deadline,GoalStatus.ACTIVE,now,now,exerciseTarget=spec,lowerIsBetter=lower)
                val run=Regex("(\\d+(?:[.,]\\d+)?)\\s*km(?: en (?:moins de )?([0-9:]+)(?:\\s*(min|minutes|s|secondes))?)?").matchEntire(body)
                val inverse=Regex("([0-9:]+)\\s*(min|minutes) au (\\d+(?:[.,]\\d+)?)\\s*km").matchEntire(body)
                val force=Regex("(\\d+) (tractions|pompes|dips)(?: strictes?)?(?: avec \\+(\\d+(?:[.,]\\d+)?)\\s*kg)?(?: en (\\d+)\\s*(min|minutes|s|secondes))?").matchEntire(body)
                val goal = when {
                    run!=null || inverse!=null -> {
                        val distance=(run?.groupValues?.get(1) ?: inverse!!.groupValues[3]).replace(',','.').toDouble()*1000
                        val p=RunningGoals.protocols(pack).find { it.guided?.mode==BenchmarkMode.RUN_TIME && it.guided?.distanceM==distance } ?: RunningGoals.customProtocol(pack,distance)
                        val value=run?.groupValues?.get(2) ?: inverse!!.groupValues[1]
                        val unit=run?.groupValues?.get(3) ?: inverse!!.groupValues[2]
                        val target=if(value.isBlank()) null else if(unit in setOf("min","minutes") && !value.contains(':')) value.toDouble()*60 else if(unit.isBlank() && ':' !in value) throw IllegalArgumentException("Indiquez les minutes, les secondes, ou un temps mm:ss.") else RunningGoals.target(p,value)
                        require(RunningGoals.validTarget(p,target)) {"Temps cible hors limites."}
                        make("Course · ${number(distance/1000)} km","run",p.metric,target,"s",lower=true)
                    }
                    force!=null -> {
                        val ex=when(force.groupValues[2]) {"tractions"->"pullup";"pompes"->"pushup";else->"dips"}
                        require(pack.exercises.any {it.id==ex}) {"Exercice à choisir dans le formulaire."}
                        val kg=force.groupValues[3].takeIf {it.isNotBlank()}?.replace(',','.')?.toDouble()
                        require(kg==null || kg>0) {"Le lest doit être positif."}
                        val window=force.groupValues[4].takeIf {it.isNotBlank()}?.toLong()?.let { Math.multiplyExact(it, if(force.groupValues[5] in setOf("min","minutes")) 60L else 1L) }
                        require(window==null || window in 1..86400) {"Fenêtre chronométrée hors limites."}
                        val spec=ExerciseGoalSpec(ex,GoalMeasure.REPS,if(kg==null) Load(LoadKind.BODYWEIGHT) else Load(LoadKind.BODYWEIGHT_PLUS,kg),windowSeconds=window?.toInt())
                        val target=force.groupValues[1].toDouble()
                        require(target in 1.0..10000.0 && spec.valid() && spec.acceptsTarget(target)) {"Cible invalide."}
                        make(original.substringBefore(" avant"),if(ex=="pullup") "pull" else "push","exercise_${ex}_reps",target,"répétitions",spec,false)
                    }
                    else -> {
                        val label=body.removePrefix("ameliorer ").removePrefix("mon ").removePrefix("ma ").removePrefix("l'").trim()
                        val quality=mapOf("grip" to "grip","endurance" to "aerobic","mobilite" to "mobility","tronc" to "core")[label]
                        requireNotNull(quality) {"Formulation non reconnue. Utilisez le formulaire pour conserver toutes vos précisions."}
                        make("Améliorer ${pack.qualities.first {it.id==quality}.name}",quality,"general_$quality",null,"qualité")
                    }
                }
                GoalDraft(original,goal,null)
            } catch(e:Exception) { GoalDraft(original,null,e.message ?: "Objectif à préciser dans le formulaire.") }
        }
    }
}
