package com.programmesport

import com.programmesport.healtharchive.*
import java.math.BigDecimal
import java.math.RoundingMode
import java.text.Normalizer
import java.time.*
import java.util.Locale

enum class AssistantHealthNeed { RUN_DISTANCE, RECENT_BIKE, RESTING_TREND, COMPARE_5K, SESSION_DIFFICULTY, METRIC }
data class AssistantHealthScope(val need:AssistantHealthNeed,val from:Instant,val until:Instant,
    val zone:ZoneId,val explicitPeriod:Boolean=false,val reference:String?=null,val latestSession:Boolean=false,
    val metric:AssistantHealthMetricContext?=null) {
    init {
        require(from<until && Duration.between(from,until)<=Duration.ofDays(3661))
        require((need==AssistantHealthNeed.METRIC)==(metric!=null))
        if(metric!=null)require(explicitPeriod && from==Instant.ofEpochMilli(metric.from) && until==Instant.ofEpochMilli(metric.until))
    }
    override fun toString()="AssistantHealthScope(REDACTED)"
}
data class AssistantHealthAnswer(val text:String,val facts:List<String>,val choices:List<Pair<String,String>> = emptyList(), val briefText:String? = null) {
    init { require((briefText?.length ?: 0)<=8000 && text.length<=8000 && facts.size<=80 && facts.sumOf { it.length }<=16000 && choices.size<=5) }
    override fun toString()="AssistantHealthAnswer(REDACTED)"
}
/** Typed capability boundary: no SQL, arbitrary fields, raw JSON, GPS or provider notes. */
fun interface AssistantHealthPort { suspend fun read(scope:AssistantHealthScope):AssistantHealthAnswer }

object AssistantHealthRequests {
    private val months=listOf("janvier","fevrier","mars","avril","mai","juin","juillet","aout","septembre","octobre","novembre","decembre")
    fun parse(text:String,now:Instant,zone:ZoneId):AssistantHealthScope? {
        require(text.length<=4000)
        val n=Normalizer.normalize(text.lowercase(Locale.ROOT),Normalizer.Form.NFD).replace(Regex("\\p{M}+"),"")
        // Pain/safety questions stay with the existing triage pipeline.
        if(safetyQuestion(text))return null
        val need=when {
            Regex("(compare|comparaison)").containsMatchIn(n) && Regex("5\\s*(km|kilometre)").containsMatchIn(n)->AssistantHealthNeed.COMPARE_5K
            // V1.1 lot 4 : « mon rythme cardiaque », « mon pouls », « ma FC » suffisent, sans le mot « repos ».
            (Regex("\\bfc\\b|frequence cardiaque|rythme cardiaque|\\bpouls\\b|battements").containsMatchIn(n) || "cardio" in n && "repos" in n) &&
                Regex("(evol|tendance|montre|quel|comment|moyen|habituel|combien|niveau)").containsMatchIn(n)->AssistantHealthNeed.RESTING_TREND
            Regex("(pourquoi|explique)").containsMatchIn(n) && Regex("(diffic|dur[ei]|fatig)").containsMatchIn(n) && Regex("(seance|sortie|course|effort)").containsMatchIn(n)->AssistantHealthNeed.SESSION_DIFFICULTY
            Regex("(velo|cyclisme|vtt)").containsMatchIn(n) && Regex("(dernier|recent|montre|liste)").containsMatchIn(n)->AssistantHealthNeed.RECENT_BIKE
            Regex("(couru|course|courir)").containsMatchIn(n) && Regex("(combien|distance|bilan|total)").containsMatchIn(n)->AssistantHealthNeed.RUN_DISTANCE
            else->return null
        }
        val today=now.atZone(zone).toLocalDate()
        val named=months.indexOfFirst { Regex("\\b$it\\b").containsMatchIn(n) }.takeIf { it>=0 }?.plus(1)
        val year=Regex("\\b(20[0-9]{2})\\b").find(n)?.value?.toInt()
        val month=when {
            named!=null->YearMonth.of(year ?: (today.year-if(named>today.monthValue)1 else 0),named)
            "mois dernier" in n || "dernier mois" in n->YearMonth.from(today).minusMonths(1)
            "ce mois" in n || need==AssistantHealthNeed.RUN_DISTANCE->YearMonth.from(today)
            else->null
        }
        val reference=Regex("reference\\s+([0-9a-f]{64})\\b").find(n)?.groupValues?.get(1)
        val date=if(reference!=null)Regex("\\b20[0-9]{2}-[0-9]{2}-[0-9]{2}\\b").find(n)?.value?.let { runCatching { LocalDate.parse(it) }.getOrNull() } else null
        val from=when { date!=null->date.minusDays(1);month!=null->month.atDay(1);else->today.minusDays(89) }
        val until=when { date!=null->date.plusDays(2);month!=null->month.plusMonths(1).atDay(1);else->today.plusDays(1) }
        return AssistantHealthScope(need,from.atStartOfDay(zone).toInstant(),until.atStartOfDay(zone).toInstant(),zone,
            month!=null || date!=null,reference,"derniere" in n || "dernier" in n)
    }
    fun safetyQuestion(text:String):Boolean {
        val n=Normalizer.normalize(text.lowercase(Locale.ROOT),Normalizer.Form.NFD).replace(Regex("\\p{M}+"),"")
        // Share the existing clinical routing instead of letting an attached metric
        // intercept a real pain declaration such as "J’ai mal à l’épaule".
        return Regex("\\b(douleur|malaise|poitrine|evanoui|blessure)\\b").containsMatchIn(n) ||
            PainPhrases.parse(text).mentions.isNotEmpty() || PainTriage.cardiacAlarm(text)
    }
}

/** Deterministic summaries. All model-visible prose below is generated from bounded typed values. */
object AssistantHealthAnalysis {
    const val VERSION="assistant-health-local-1"
    val running=setOf(HealthEpisodeKind.RUN,HealthEpisodeKind.TRAIL)
    val sports=running+setOf(HealthEpisodeKind.BIKE,HealthEpisodeKind.WALK,HealthEpisodeKind.TRAINING,HealthEpisodeKind.SPORT)
    fun reliable(e:HealthEpisode)=e.sourceTimeIssues.isEmpty() && e.identityCandidates.isEmpty() && !e.activityCorrectionConflict
    fun value(e:HealthEpisode,metric:String):BigDecimal?=e.canonicalMetrics.singleOrNull { it.metric==metric && !it.conflicting }
        ?.canonical?.takeIf(EventMetricResolver::eligible)?.evidence?.let { evidence->
            evidence.normalizedValue?.let { value->
                if(metric=="speed" && evidence.normalizedUnit=="km/h")value.divide(BigDecimal("3.6"),6,RoundingMode.HALF_UP) else value
            }
        }
    fun fiveKm(e:HealthEpisode)=e.kind in running && reliable(e) && value(e,"distance")?.subtract(BigDecimal(5000))?.abs()?.let { it<=BigDecimal(100) }==true
    private fun n(v:BigDecimal)=v.stripTrailingZeros().toPlainString().replace('.',',')
    private fun km(m:BigDecimal)=n(m.divide(BigDecimal(1000)))+" km"
    private fun date(e:HealthEpisode,z:ZoneId)=e.start.atZone(z).toLocalDateTime().toString().replace('T',' ')
    private fun provider(e:HealthEpisode)=e.seeds.map { if(it.raw.key.provider=="samsung_direct")"Samsung direct" else if(it.raw.key.provider=="health_connect")"Health Connect" else "source locale" }.distinct().joinToString(" + ")
    private fun ref(e:HealthEpisode,z:ZoneId)="Référence ${e.id} · ${date(e,z)} · ${provider(e)} · révisions ${e.sourceRevisions.take(4).joinToString(",")}"
    fun unavailable(reason:String)=AssistantHealthAnswer(
        "Je peux consulter et comparer les données santé locales. $reason Aucun chiffre n’est supposé.",listOf("État de lecture — $reason","Règle — $VERSION ; aucune donnée brute transmise au modèle."))
    fun answer(scope:AssistantHealthScope,episodes:List<HealthEpisode>,limited:Boolean=false):AssistantHealthAnswer {
        require(episodes.size<=4000)
        if(limited)return unavailable("La fenêtre dépasse la capacité de cette analyse ; demande un mois précis ou consulte l'archive par fenêtres.")
        val distinct=episodes.distinctBy { it.id }.filter { scope.need==AssistantHealthNeed.RESTING_TREND || it.start>=scope.from && it.start<scope.until }.sortedByDescending { it.start }
        val facts=mutableListOf("Calcul local — $VERSION ; dates de mesure, jamais dates d’import ou de mise à jour.",
            "Période — ${scope.from.atZone(scope.zone).toLocalDate()} au ${scope.until.atZone(scope.zone).toLocalDate()} exclu ; fuseau ${scope.zone.id}.")
        fun result(text:String,used:List<HealthEpisode>,extra:List<String> = emptyList(),choices:List<Pair<String,String>> = emptyList()):AssistantHealthAnswer {
            val refs=used.take(32).map { ref(it,scope.zone) }
            return AssistantHealthAnswer(text,(facts+extra+refs+if(used.size>32)listOf("Références affichées — 32 sur ${used.size}, toutes conservées dans l’archive.") else emptyList()).take(80),choices)
        }
        fun empty(what:String)=result("Je peux $what. Aucune donnée importée exploitable ne correspond à cette recherche. Cela ne signifie pas absence d'activité : vérifie la période et les sources dans Santé.",emptyList())
        return when(scope.need) {
            AssistantHealthNeed.METRIC -> unavailable("La métrique choisie doit être relue par son adaptateur local dédié.")
            AssistantHealthNeed.RUN_DISTANCE->{
                val runs=distinct.filter { it.kind in running && it.start>=scope.from && it.start<scope.until }
                if(runs.isEmpty())return empty("additionner tes distances de course")
                val accepted=runs.filter(::reliable)
                val measured=accepted.mapNotNull { e->value(e,"distance")?.let { e to it } }
                if(measured.isEmpty())return result("${runs.size} activité(s) de course reçue(s), mais aucune distance fiable pour calculer le total. Les dates, rapprochements ou distances doivent être vérifiés dans les sources.",runs)
                val sum=measured.map { it.second }.fold(BigDecimal.ZERO,BigDecimal::add)
                val missing=runs.size-measured.size
                val period="${scope.from.atZone(scope.zone).toLocalDate()} → ${scope.until.atZone(scope.zone).toLocalDate()} exclu"
                result("${if(missing>0)"Distance connue (total incomplet)" else "Distance de course enregistrée"} : ${km(sum)} sur $period, pour ${measured.size} activité(s)."+
                    if(missing>0)" $missing activité(s) exclue(s) du total : distance absente/concurrente, date contradictoire ou identité ambiguë." else " Course et trail inclus ; les copies rapprochées comptent une seule fois.",
                    runs,listOf("Résultat déterministe — ${km(sum)} ; ${measured.size} distances retenues ; $missing activité(s) sans total fiable.",
                        "Méthode — date de début de mesure dans la période ; distance entière de l’activité, sans proratisation. Pas de preuve d’exhaustivité des imports."))
            }
            AssistantHealthNeed.RECENT_BIKE->{
                val bikes=distinct.filter { it.kind==HealthEpisodeKind.BIKE }.take(5)
                if(bikes.isEmpty())return empty("retrouver tes dernières sorties vélo")
                val rows=bikes.map { e->"${date(e,scope.zone)} · ${value(e,"distance")?.let(::km) ?: "distance non disponible"} · ${provider(e)}${if(!reliable(e))" · source à vérifier" else ""}" }
                result("Dernières activités vélo reçues :\n"+rows.joinToString("\n"),bikes,rows,
                    bikes.map { e->"Examiner le ${e.start.atZone(scope.zone).toLocalDate()}" to difficultyQuestion(e,scope.zone) })
            }
            AssistantHealthNeed.COMPARE_5K->{
                val selected=distinct.filter(::fiveKm).take(2)
                if(selected.size<2)return result("Je peux comparer tes deux derniers 5 km. ${selected.size} sortie(s) reçue(s) répond(ent) au critère explicite de 4,9 à 5,1 km avec dates et distance fiables ; il en faut deux. Aucun chrono manquant n'est inventé.",selected)
                val latest=selected[0];val previous=selected[1]
                val delta=Duration.between(latest.start,latest.end).seconds-Duration.between(previous.start,previous.end).seconds
                val rows=selected.map { e->"${date(e,scope.zone)} : ${km(value(e,"distance")!!)}, ${Duration.between(e.start,e.end).seconds} s écoulées (pauses comprises)${value(e,"heart_rate")?.let { "; FC moyenne source ${n(it)} bpm" }.orEmpty()}." }
                result(rows.joinToString("\n")+"\nÉcart du temps écoulé de la plus récente : ${if(delta>=0)"+" else ""}$delta s. Distances mesurées conservées ; aucun chrono recalé artificiellement sur 5 km. Terrain, pauses et conditions peuvent différer.",selected,
                    rows+listOf("Critère 5 km — distance source 4 900 à 5 100 m ; comparaison des temps écoulés, pas de record certifié."))
            }
            AssistantHealthNeed.RESTING_TREND->resting(scope,distinct,facts)
            AssistantHealthNeed.SESSION_DIFFICULTY->{
                val activities=distinct.filter { it.kind in sports }
                if(activities.isEmpty())return empty("examiner les indices disponibles d’une séance plus difficile")
                val chosen=scope.reference?.let { id->activities.firstOrNull { it.id==id || it.seeds.any { s->HealthEpisodes.stableId(s.raw.key)==id } } }
                    ?: if(scope.latestSession)activities.first() else null
                if(chosen==null)return result("Quelle séance veux-tu examiner ? Choisis une activité ci-dessous. Je comparerai les observations disponibles sans transformer une corrélation en cause.",activities.take(5),choices=activities.take(5).map { e->date(e,scope.zone) to difficultyQuestion(e,scope.zone) })
                if(!reliable(chosen))return result("Les dates ou l'identité de cette séance sont contradictoires. Vérifie sa source avant une interprétation de difficulté ; aucune date ni cause n'est devinée.",listOf(chosen))
                val earlier=activities.firstOrNull { it.start<chosen.start && it.kind==chosen.kind && reliable(it) }
                val metrics=listOf("distance" to "Distance","heart_rate" to "FC moyenne source","speed" to "Vitesse moyenne source","elevation" to "Dénivelé positif")
                val rows=metrics.mapNotNull { (metric,label)->value(chosen,metric)?.let { v->
                    val unit=when(metric) { "distance","elevation"->"m";"heart_rate"->"bpm";else->"m/s" }
                    "$label : ${n(v)} $unit"+(earlier?.let { value(it,metric) }?.let { old->" ; séance précédente comparable par type : ${n(old)} $unit" } ?: " ; référence absente")+"."
                } }
                val used=listOfNotNull(chosen,earlier)
                result("Séance du ${date(chosen,scope.zone)}.\n"+rows.joinToString("\n")+
                    "\nCes écarts décrivent les mesures, ils n’établissent pas pourquoi l’effort a semblé plus difficile. Terrain, météo, pauses, ressenti et récupération non renseignés restent inconnus. Une FC plus élevée seule ne prouve aucune cause.",used,rows+listOf("Causalité — non établie ; comparaison descriptive, sans diagnostic ni modification du programme."))
            }
        }
    }
    fun difficultyQuestion(e:HealthEpisode,z:ZoneId)="Explique la difficulté de la séance du ${e.start.atZone(z).toLocalDate()} référence ${e.id}"
    private fun resting(scope:AssistantHealthScope,episodes:List<HealthEpisode>,facts:List<String>):AssistantHealthAnswer {
        val points=episodes.flatMap { it.attachments }.map { it.point }.distinctBy { it.id }
            .filter { it.metric=="resting_heart_rate" && !it.excludedByUser && it.start>=scope.from && it.start<scope.until && it.evidence.normalizedValue?.signum()==1 && it.evidence.normalizedUnit=="bpm" }
        if(points.isEmpty())return AssistantHealthAnswer("Je peux suivre l'évolution de ta FC au repos. Aucune mesure explicitement identifiée au repos n'a été reçue dans cette période ; une FC basse ou une absence de mouvement n'est pas utilisée comme substitut.",facts)
        if(points.size>10000)return unavailable("Trop de mesures au repos dans cette fenêtre ; demande un mois précis.")
        fun median(values:List<BigDecimal>):BigDecimal {
            val s=values.sorted();return if(s.size%2==1)s[s.size/2] else (s[s.size/2-1]+s[s.size/2]).divide(BigDecimal(2),3,RoundingMode.HALF_UP)
        }
        val groups=points.groupBy { MeasurementComparability.key(it.key,it.evidence.provenance,it.evidence.mapperVersion,it.evidence.rule) }
        if(groups.size>8)return unavailable("Plus de huit méthodes de mesure concurrentes ; ouvre les sources de la période pour les distinguer.")
        val split=scope.from.plus(Duration.between(scope.from,scope.until).dividedBy(2))
        val rows=groups.entries.mapIndexed { index,(_,group)->
            val daily=group.groupBy { it.start.atZone(scope.zone).toLocalDate() }.map { (date,p)->date to median(p.map { it.evidence.normalizedValue!! }) }
            val before=daily.filter { it.first.atStartOfDay(scope.zone).toInstant()<split }.map { it.second }
            val after=daily.filter { it.first.atStartOfDay(scope.zone).toInstant()>=split }.map { it.second }
            val channel=if(group.first().key.provider=="health_connect")"Health Connect" else "source locale"
            if(before.size<3 || after.size<3)"Source/méthode ${index+1} ($channel) : ${daily.size} jours reçus, médiane ${n(median(daily.map { it.second }))} bpm ; moins de trois jours dans chaque moitié, tendance non calculée."
            else "Source/méthode ${index+1} ($channel) : médiane quotidienne ${n(median(before))} → ${n(median(after))} bpm, écart ${n(median(after)-median(before))} bpm ; ${before.size} et ${after.size} jours dans les deux moitiés."
        }
        val refs=points.map { "Révision ${it.revision} · chemin ${it.path} · mesure ${it.start}" }.distinct().take(32)
        return AssistantHealthAnswer(rows.joinToString("\n")+"\nCalcul descriptif, sources/appareils/méthodes séparés ; aucune conclusion médicale.",facts+rows+refs+listOf("Méthode — médiane par jour puis médiane par moitié de période ; repos déclaré par la source uniquement."))
    }
}

/** Health calculations remain verbatim engine output. A model can add a short method explanation,
 * not rewrite values/dates or assert a cause. This is narrower than general Assistant prose. */
object AssistantHealthExplanation {
    // A blacklist cannot catch reassignments or numbers written in words. The optional model
    // chooses relevant verified explanation paragraphs; personal findings stay engine-owned.
    val paragraphs=listOf(
        "Les dates utilisées sont celles des mesures, indépendamment du moment de leur import.",
        "Une archive incomplète ne permet pas de conclure à une absence d’activité.",
        "Les sources et les limites du calcul restent consultables dans « Voir pourquoi ».",
        "Une différence observée décrit les données disponibles ; elle ne démontre pas une cause.")
    fun allowed(text:String):Boolean {
        val parts=text.trim().split(Regex("\\n+"))
        return parts.size in 1..2 && parts.distinct().size==parts.size && parts.all { it.trim() in paragraphs }
    }
}
