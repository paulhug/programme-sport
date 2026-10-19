package com.programmesport.adaptive

import com.programmesport.*
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/** Display only: never supplies a missing measurement or modifies provenance. */
internal object OutdoorPresentation {
    fun distance(m:Double?)=m?.let {if(it>=1000) "%.1f km".format(Locale.FRANCE,it/1000) else "%.0f m".format(Locale.FRANCE,it)} ?: "distance inconnue"
    fun date(at:Long,zone:ZoneId=ZoneId.systemDefault())=DateTimeFormatter.ofPattern("EEE d MMM, HH:mm",Locale.FRANCE).format(Instant.ofEpochMilli(at).atZone(zone))
    fun recordedDate(meta:com.programmesport.outing.OutingMetadata,display:ZoneId=ZoneId.systemDefault()):String {
        val captured=meta.departureZone?.let(ZoneId::of)
        val context=when {captured==null -> "heure affichée sur cet appareil · fuseau au départ inconnu";captured!=display -> ActivityCivilTime.zoneWords(captured);else -> ""}
        return date(meta.consentedAt,captured ?: display)+context.takeIf {it.isNotEmpty()}?.let {" · $it"}.orEmpty()
    }
    fun sport(id:String)=mapOf("run" to "Course","trail" to "Trail","walk" to "Marche","hike" to "Randonnée","bike" to "Vélo","mtb" to "VTT","ruck" to "Marche chargée","swim" to "Natation")[id] ?: "Activité sportive"
    fun source(source:Source):String=when {
        source.recordId?.startsWith("outdoor:")==true || source.name==OutdoorJournal.SOURCE -> "Trace GPS"
        source.origin==Origin.MANUAL -> "Saisie manuelle"
        source.name.contains("Health Connect",true) && (source.name.contains("samsung",true) || source.name.contains("com.sec.android.app.shealth",true)) -> "Samsung Santé via Health Connect"
        source.name.startsWith("Health Connect",true) -> "Health Connect"
        source.dataDomain==SourceDataDomain.HEALTH && source.name.contains("samsung",true) -> "Samsung Santé"
        source.dataDomain==SourceDataDomain.HEALTH -> "Données Santé"
        source.origin==Origin.IMPORTED -> "Fichier importé"
        source.origin==Origin.MEASURED -> "Mesure enregistrée"
        source.origin==Origin.CALCULATED -> "Valeur calculée"
        source.origin==Origin.ESTIMATED -> "Estimation"
        else -> "Déclaration"
    }
    const val REVIEW="Consultable dans le journal ; ne sert ni de repère de progression ni de référence pour le Coach."
}
