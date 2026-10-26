package com.programmesport

import java.math.BigDecimal
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/** Compact engine input, never provider text, source identifiers, raw samples, JSON or GPS. */
data class AssistantHealthMetricEvidence(val observations:Long,val daysObserved:Int,
    val minimum:BigDecimal,val minimumAt:Instant,val maximum:BigDecimal,val maximumAt:Instant,
    val mean:BigDecimal,val latest:BigDecimal,val latestAt:Instant,
    val lowerQuartile:BigDecimal?=null,val upperQuartile:BigDecimal?=null,
    val dailyQuartiles:Boolean=false) {
    init {
        require(observations in 1..20_000_000 && daysObserved in 1..3662)
        // The reader rounds derived means to six decimals; source extrema keep their exact precision.
        val rounding=BigDecimal("0.000001")
        require(minimum<=maximum && mean>=minimum-rounding && mean<=maximum+rounding && latest>=minimum && latest<=maximum)
        require((lowerQuartile==null)==(upperQuartile==null))
        if(lowerQuartile!=null)require(lowerQuartile>=minimum-rounding && upperQuartile!!<=maximum+rounding && lowerQuartile<=upperQuartile)
    }
    override fun toString()="AssistantHealthMetricEvidence(REDACTED)"
}

/** Descriptive observations only: no synthetic physiological score, cause, total or clinical threshold. */
object AssistantHealthMetricAnalysis {
    // Asking for an explanation is the normal Health entry point, not a request for a long report.
    fun detailRequested(text:String):Boolean = Regex("\\b(detaille|detailler|detaillez|en detail|le detail|les details|plus de details|developpe|developpez|precisement|en entier|tout)\\b")
        .containsMatchIn(AssistantSignals.flatten(text))

    const val VERSION="assistant-selected-metric-1"
    fun answer(context:AssistantHealthMetricContext,zone:ZoneId,evidence:AssistantHealthMetricEvidence?,
        limited:Boolean=false):AssistantHealthAnswer {
        if(limited)return AssistantHealthAnalysis.unavailable("La lecture de la métrique choisie est limitée ou non vérifiable. Réduisez la période dans Santé ; aucun bilan partiel n’est présenté.")
        fun date(at:Instant)=at.atZone(zone).format(DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm:ss.SSSSSSSSS",Locale.FRENCH))
        val from=Instant.ofEpochMilli(context.from);val until=Instant.ofEpochMilli(context.until)
        val identity="${context.label} · ${context.sourceLabel} · unité ${context.unit}."
        val period="Fenêtre source : ${date(from)} → ${date(until)} (fin exclue), fuseau ${zone.id}."
        val method="Calcul local — $VERSION ; source, appareil et unité choisis séparément ; dates de mesure, jamais dates d’import."
        if(evidence==null)return AssistantHealthAnswer("$identity\n$period\nAucune observation exploitable reçue dans cette fenêtre après corrections. Une mesure absente n’est pas un zéro ; vérifiez la période et les sources dans Santé.",listOf(identity,period,method,"Observations — absentes ; aucune valeur supposée."))
        require(listOf(evidence.minimumAt,evidence.maximumAt,evidence.latestAt).all { it>=from && it<until }) { "ASSISTANT_METRIC_SOURCE_TIME" }
        require(evidence.daysObserved<=java.time.temporal.ChronoUnit.DAYS.between(from.atZone(zone).toLocalDate(),until.minusNanos(1).atZone(zone).toLocalDate())+1) {
            "ASSISTANT_METRIC_OBSERVED_DAYS"
        }
        fun value(number:BigDecimal)=number.stripTrailingZeros().toPlainString().replace('.',',')+" ${context.unit}"
        val rows=buildList {
            if(context.metric=="sleep_window")add("Fenêtre calculée exactement entre le début et la fin de la session reçue : les réveils et intervalles sont inclus. Ce calcul ne mesure pas la durée réelle de sommeil et reste distinct d’une durée de sommeil fournie.")
            add("${evidence.observations} observations exploitables sur ${evidence.daysObserved} jours observés.")
            add("Dernière mesure reçue : ${value(evidence.latest)}, le ${date(evidence.latestAt)}.")
            add("Minimum observé : ${value(evidence.minimum)}, le ${date(evidence.minimumAt)}.")
            add("Maximum observé : ${value(evidence.maximum)}, le ${date(evidence.maximumAt)}.")
            add("Moyenne des observations : ${value(evidence.mean)} (pondérée par le nombre de mesures, arrondie à six décimales).")
            if(evidence.lowerQuartile!=null)add("Plage observée Q1–Q3${if(evidence.dailyQuartiles) " des moyennes journalières" else " des mesures"} : ${value(evidence.lowerQuartile)} → ${value(evidence.upperQuartile!!)} ; ce n’est pas une cible clinique.")
        }
        val limits="Ces mesures décrivent l’archive reçue, sans preuve d’exhaustivité. Repos, sommeil et activité ne sont pas déduits d’une valeur seule ; aucune cause médicale ni adaptation de programme n’est décidée."
        val requestedDays = java.time.temporal.ChronoUnit.DAYS.between(from.atZone(zone).toLocalDate(), until.minusNanos(1).atZone(zone).toLocalDate()) + 1
        val coverage = "${evidence.daysObserved} jours observés sur $requestedDays ; les jours sans observation ne sont pas des zéros."
        val brief = listOf(identity,
            "Du ${from.atZone(zone).toLocalDate()} au ${until.minusNanos(1).atZone(zone).toLocalDate()} (${zone.id}).",
            "${evidence.observations} observations. $coverage",
            "Dernière mesure : ${value(evidence.latest)}, le ${date(evidence.latestAt)}.",
            "Valeurs observées : ${value(evidence.minimum)} à ${value(evidence.maximum)}. Aucune tendance ni cause ne peut être déduite de ces seuls extrêmes.",
            "Archive reçue après corrections, exhaustivité non attestée. Dates et calculs : Voir pourquoi.")
            .let { if(context.metric == "sleep_window") it + rows.first() else it }.joinToString("\n")
        return AssistantHealthAnswer((listOf(identity,period)+rows+limits).joinToString("\n"),listOf(identity,period,method)+rows+coverage+limits, briefText=brief)
    }
}
