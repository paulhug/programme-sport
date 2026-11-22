package com.programmesport.adaptive

import com.programmesport.healtharchive.HealthDataStore
import com.programmesport.ScreenFailures
import java.math.BigDecimal
import java.math.RoundingMode
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * Connecteur Santé « mesures » de l'Assistant : sommeil, poids, pas, lus par [HealthFacts] (contrat de GLM) sur le
 * téléphone. Seul le texte des faits part au modèle, et seulement avec l'accès Santé de l'Assistant ET le consentement
 * Santé en ligne, réévalués à chaque lecture ([permitted]). Règles tenues : chaque source reste une série, aucun jour
 * sans mesure n'est rempli, la fenêtre coucher-réveil n'est jamais présentée comme la durée dormie.
 */
internal class HealthFactsTool(
    private val open: suspend () -> HealthDataStore,
    private val permitted: suspend () -> Boolean,
    private val zone: ZoneId = ZoneId.systemDefault(),
    private val today: (() -> LocalDate)? = null,
    private val currentZone: () -> ZoneId = { zone },
    private val accessRevision: (() -> Any)? = null,
    private val sportPort: (HealthDataStore) -> HealthSportFacts.Port = HealthSportFacts::archive,
) : com.programmesport.ExternalTool {
    override fun requiresHealthAccess(arguments: kotlinx.serialization.json.JsonObject) = true
    override val spec = com.programmesport.ToolSpec("lire_sante_mesures",
        "Mesures de santé enregistrées sur le téléphone : sommeil (nuits, durée fournie par la source, fenêtre coucher-réveil, score), " +
            "poids, pas, distance, calories actives, fréquence cardiaque et autres familles sport déjà importées. " +
            "catalogue décrit les 31 familles Health Connect autorisées et leur présence dans la fenêtre ; aucune permission ni import déclenché. " +
            "Totaux journaliers reçus seulement, séries de fréquence cardiaque séparées par source, aucun diagnostic. Période : aujourd'hui, 7, 30 ou 90 jours, ou des dates.",
        kotlinx.serialization.json.buildJsonObject {
            fun prop(d: String, enum: List<String>? = null) = kotlinx.serialization.json.buildJsonObject {
                put("type", kotlinx.serialization.json.JsonPrimitive("string")); put("description", kotlinx.serialization.json.JsonPrimitive(d))
                enum?.let { e -> put("enum", kotlinx.serialization.json.buildJsonArray { e.forEach { add(kotlinx.serialization.json.JsonPrimitive(it)) } }) }
            }
            put("type", kotlinx.serialization.json.JsonPrimitive("object"))
            put("properties", kotlinx.serialization.json.buildJsonObject {
                put("mesure", prop("La mesure ou la famille exacte", listOf("sommeil", "poids", "pas", "distance", "calories_actives", "frequence_cardiaque", "catalogue") + HealthSportFacts.catalog.map { it.type }))
                put("periode", prop("La période", listOf("aujourd_hui", "7_jours", "30_jours", "90_jours", "dates")))
                put("du", prop("Début AAAA-MM-JJ, si période = dates"))
                put("au", prop("Fin AAAA-MM-JJ, si période = dates"))
            })
            put("required", kotlinx.serialization.json.buildJsonArray { add(kotlinx.serialization.json.JsonPrimitive("mesure")) })
        })

    override suspend fun run(arguments: kotlinx.serialization.json.JsonObject): com.programmesport.ToolOutput {
        fun s(k: String) = (arguments[k] as? kotlinx.serialization.json.JsonPrimitive)?.content?.trim()?.takeIf { it.isNotEmpty() }
        fun denied()=com.programmesport.ToolOutput("Accès Santé de l'Assistant ou consentement Santé en ligne désactivé : aucune mesure transmise.")
        val authorization=accessRevision?.invoke()
        if (!permitted()) return denied()
        val activeZone=currentZone()
        val now = today?.invoke() ?: LocalDate.now(activeZone)
        val window = when (s("periode") ?: "7_jours") {
            "aujourd_hui" -> HealthFacts.Window.today(now)
            "30_jours" -> HealthFacts.Window.lastDays(30, now)
            "90_jours" -> HealthFacts.Window.lastDays(90, now)
            "dates" -> {
                val from = s("du")?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
                // Only an omitted end date means today. An explicit malformed end must not
                // silently widen the requested reading to a different period.
                val to = if ("au" !in arguments) now else
                    s("au")?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
                if (from == null || to == null || from.isAfter(to) || to.isAfter(now)) return com.programmesport.ToolOutput("Dates attendues au format AAAA-MM-JJ, début avant fin, pas dans le futur.")
                HealthFacts.Window.between(from, to)
            }
            "7_jours" -> HealthFacts.Window.lastDays(7, now)
            else -> return com.programmesport.ToolOutput("Période attendue : aujourd'hui, 7, 30 ou 90 jours, ou des dates explicites.")
        }
        val selected = s("mesure")
        val type = when (selected) {
            "distance" -> "DistanceRecord"
            "calories_actives" -> "ActiveCaloriesBurnedRecord"
            "frequence_cardiaque" -> "HeartRateRecord"
            else -> selected?.takeIf { code -> HealthSportFacts.catalog.any { it.type == code } }
        }
        if (selected !in setOf("sommeil", "poids", "pas", "catalogue") && type == null)
            return com.programmesport.ToolOutput("Cette mesure ne fait pas partie du périmètre sport autorisé. Aucune archive ouverte ; utilise catalogue pour les familles disponibles à la lecture.")
        var sourcesCurrent:()->Boolean={true}
        val text = runCatching {
            val data = open()
            val revision=data.changes.value
            val presentation=data.presentationEpoch.value
            sourcesCurrent={data.changes.value==revision && data.presentationEpoch.value==presentation}
            if(!permitted() || accessRevision?.invoke() !== authorization)return denied()
            when (s("mesure")) {
                "sommeil" -> HealthFactsText.sleep(HealthFacts.sleepNights(data, window, activeZone), activeZone)
                "poids" -> HealthFactsText.weight(HealthFacts.weight(data, window, activeZone), activeZone)
                "pas" -> HealthFactsText.steps(HealthFacts.steps(data, window, activeZone))
                "catalogue" -> HealthSportFactsText.catalog(HealthFacts.sportCatalog(data, window, activeZone, sportPort(data)))
                else -> HealthSportFactsText.facts(HealthFacts.sport(data, requireNotNull(type), window, activeZone, sportPort(data)))
            }
        }.getOrElse { if (it is kotlin.coroutines.cancellation.CancellationException || ScreenFailures.fatal(it)) throw it; "Archive Santé illisible pour le moment : aucune mesure n'est inventée." }
        if(!permitted() || accessRevision?.invoke() !== authorization)return denied()
        if(!sourcesCurrent() || currentZone()!=activeZone)return com.programmesport.ToolOutput("Les sources, tes corrections ou le fuseau ont changé pendant la lecture. Réessaie pour relire les faits à jour ; aucun chiffre transmis.")
        return com.programmesport.ToolOutput(text)
    }
}

/** Le texte des faits, tel que l'Assistant le reçoit. Aucune valeur inventée ; les limites de la lecture sont dites. */
internal object HealthFactsText {
    private val DAY = DateTimeFormatter.ofPattern("EEE d MMM", Locale.FRENCH)
    private fun hm(seconds: BigDecimal): String { val m = seconds.setScale(0, RoundingMode.HALF_UP).toLong() / 60; return "${m / 60} h ${"%02d".format(m % 60)}" }
    private fun num(v: BigDecimal) = v.setScale(1, RoundingMode.HALF_UP).stripTrailingZeros().toPlainString().replace('.', ',')
    private fun <T> refused(r: HealthFacts.Read<T>) = "Lecture refusée ${r.window.labelFr} : ${r.refusalFr} ${r.suggestionFr.orEmpty()}".trim()

    fun sleep(r: HealthFacts.Read<List<HealthFacts.SleepNight>>, zone: ZoneId): String {
        val nights = r.data ?: return refused(r)
        if (nights.isEmpty()) return "Sommeil ${r.window.labelFr} : aucune nuit enregistrée (cela ne veut pas dire aucune nuit dormie). ${r.limitsFr}"
        val provided = nights.mapNotNull { it.providedSeconds }
        return buildString {
            appendLine("Sommeil ${r.window.labelFr} : ${nights.size} nuit(s) enregistrée(s).")
            nights.take(14).forEach { n ->
                append("- Nuit du ${DAY.format(n.wakeAt.atZone(zone).toLocalDate())}")
                n.providedSeconds?.let { append(" : durée de sommeil fournie ${hm(it)}${n.providedSourceFr?.let { s -> " ($s)" } ?: ""}") }
                    ?: append(" : durée de sommeil non fournie par la source")
                n.windowSeconds?.let { append(" ; fenêtre coucher-réveil ${hm(it)} (ce n'est pas le temps dormi)") }
                n.providedScore?.let { append(" ; score ${num(it)}${n.providedScoreSourceFr?.let { s -> " ($s)" } ?: ""}") }
                if (n.sourcesFr.size > 1) append(" ; vue par ${n.sourcesFr.size} sources, non fusionnées")
                appendLine(".")
            }
            if (nights.size > 14) appendLine("(${nights.size - 14} nuit(s) plus ancienne(s) non détaillée(s).)")
            if (provided.size >= 2) appendLine("Moyenne des durées fournies : ${hm(provided.fold(BigDecimal.ZERO, BigDecimal::add).divide(BigDecimal(provided.size), 0, RoundingMode.HALF_UP))} " +
                "sur ${provided.size} nuit(s) où la source la fournit.")
            append(r.limitsFr)
        }
    }

    fun weight(r: HealthFacts.Read<HealthFacts.WeightFacts>, zone: ZoneId): String {
        val w = r.data ?: return refused(r)
        if (w.measures.isEmpty()) return "Poids ${r.window.labelFr} : aucune mesure enregistrée. ${r.limitsFr}"
        return buildString {
            appendLine("Poids ${r.window.labelFr} : ${w.measures.size} mesure(s) sur ${w.daysWithMeasure.size} jour(s).")
            w.latest?.let { appendLine("Dernière mesure : ${num(it.value)} ${it.unit} le ${DAY.format(it.at.atZone(zone).toLocalDate())} (${it.sourceFr})" +
                if (it.providerRevised == true) ", valeur révisée par la source." else ".") }
            w.change?.let { appendLine("Évolution sur la période, même source : ${if (it.signum() > 0) "+" else ""}${num(it)} ${w.changeUnit}.") }
            w.excludedSeries.filter { it.excludedCount > 0 }.forEach { appendLine("${it.excludedCount} mesure(s) écartée(s) par toi, non comptée(s).") }
            append(r.limitsFr)
        }
    }

    fun steps(r: HealthFacts.Read<List<HealthFacts.StepsSeries>>): String {
        val series = r.data ?: return refused(r)
        if (series.isEmpty()) return "Pas ${r.window.labelFr} : aucune mesure enregistrée. ${r.limitsFr}"
        return buildString {
            appendLine("Pas ${r.window.labelFr}, une série par source (jamais additionnées entre elles) :")
            series.forEach { s ->
                appendLine("Source ${s.sourceFr} :")
                s.days.sortedByDescending { it.day }.take(14).forEach { d ->
                    append("- ${DAY.format(d.day)} : ")
                    append(d.receivedTotal?.let { "${it.setScale(0, RoundingMode.HALF_UP).toPlainString()} pas reçus" } ?: "total non calculable (${d.issues.joinToString().ifBlank { "intervalles incertains" }})")
                    d.dailyReadAt?.let {append(" ; lecture fournisseur $it")}
                    if (!d.covered) append(", journée incomplète")
                    appendLine(".")
                }
                if(s.days.size>14)appendLine("${s.days.size-14} jour(s) reçu(s) plus ancien(s) non détaillé(s).")
            }
            append(r.limitsFr)
        }
    }
}
