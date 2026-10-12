package com.programmesport

import java.time.ZoneId
import kotlin.math.pow
import kotlin.math.roundToInt

/**
 * « Tu penses que je peux viser un semi en 1 h 30 ? » — ce que les chronos réels de la personne
 * en disent, calculé par le moteur.
 *
 * ## La règle, et sa limite
 *
 * L'équivalence entre distances utilise la formule classique de Riegel, T₂ = T₁ × (D₂ / D₁)^1,06.
 * C'est une **estimation indicative** : elle suppose une préparation spécifique à la distance
 * visée, et elle devient optimiste quand la distance s'allonge sans le volume d'entraînement qui
 * va avec. Le moteur la donne avec le repère dont elle part, sa date, l'écart à l'objectif, et ce
 * qui la rend incertaine — jamais comme une promesse (loi XI : toute estimation tient compte de la
 * fraîcheur, du contexte et de la confiance).
 */
object RaceFeasibility {

    const val RIEGEL_EXPONENT = 1.06
    private val ASKS = Regex(
        "\\b(?:je peux|je pourrais|je pourrai|suis je capable|je suis capable|capable|realiste|possible|atteignable|jouable|" +
            "faisable|tu penses|tu crois|est ce que je|j ai mes chances|a ma portee|dans mes cordes)\\b",
    )

    /** La phrase demande-t-elle si un chrono est à la portée de la personne ? */
    fun asks(text: String): RunningGoalRequest? {
        val request = RunningGoalPhrases.parse(text) ?: return null
        if (request.targetSeconds == null) return null
        return request.takeIf { ASKS.containsMatchIn(AssistantSignals.flatten(text)) }
    }

    fun equivalent(seconds: Double, fromM: Double, toM: Double): Double = seconds * (toM / fromM).pow(RIEGEL_EXPONENT)

    fun facts(request: RunningGoalRequest, world: AssistantWorld): List<String> {
        val target = request.targetSeconds ?: return emptyList()
        val km = request.distanceM / 1000
        val facts = mutableListOf<String>()
        facts += "Calcul — ${number(Math.round(km * 10) / 10.0)} km en ${RunningGoals.durationLabel(target)} demandent une allure moyenne de " +
            "${RunningGoals.paceLabel(target / km)}."
        val references = world.tests
            .filter { (it.protocol.startsWith("run_") || it.protocol.startsWith("custom-distance-")) && it.value > 0 && (it.distanceM ?: distanceOf(it, world)) != null }
            .groupBy { it.protocol }.mapNotNull { (_, r) -> r.maxByOrNull { it.at } }
            .sortedByDescending { it.at }.take(2)
        if (references.isEmpty()) {
            facts += "Non disponible — aucun chrono mesuré dans le journal : impossible d'estimer la faisabilité. Un test chronométré " +
                "(5 ou 10 km) donnerait un repère."
            return facts
        }
        references.forEach { t ->
            val from = t.distanceM ?: distanceOf(t, world)!!
            val estimate = equivalent(t.value, from, request.distanceM)
            val age = CapabilityStates.days(t.at, world.now, world.zone)
            val name = world.pack.tests.firstOrNull { it.id == t.protocol }?.name ?: t.protocol
            val gap = ((estimate - target) / estimate * 100).roundToInt()
            // Au banc, l'allure de l'équivalent était attribuée au chrono lui-même : chacun a la sienne.
            facts += "Calcul — d'après ton chrono « $name » en ${RunningGoals.durationLabel(t.value)} (${RunningGoals.paceLabel(t.value / (from / 1000))}, " +
                "${CapabilityStates.ago(age)}), l'équivalent " +
                "indicatif (formule de Riegel) sur ${number(Math.round(km * 10) / 10.0)} km est d'environ ${RunningGoals.durationLabel(estimate.roundToInt().toDouble())} " +
                "(${RunningGoals.paceLabel(estimate / km)})."
            facts += "Interprétation — " + when {
                gap <= 0 -> "l'objectif est à la portée de ce repère, ou plus lent que lui."
                gap <= 5 -> "l'objectif est $gap % plus rapide que cet équivalent : accessible avec une préparation ciblée."
                gap <= 10 -> "l'objectif est $gap % plus rapide que cet équivalent : ambitieux, plutôt sur plusieurs mois."
                else -> "l'objectif est $gap % plus rapide que cet équivalent : très ambitieux au vu de ce repère."
            }
            if (age > 120) facts += "Incertitude — ce repère date de $age jours : il dit ce qui a été réalisé, pas forcément ce qui est possible aujourd'hui."
        }
        if (request.distanceM >= 15_000 && references.all { (it.distanceM ?: 0.0) < 15_000 }) {
            val volume = CapabilityStates.build(world.sources, world.now, world.zone).firstOrNull { it.domain == CapabilityDomain.ENDURANCE }
            facts += "Incertitude — sur ${number(Math.round(km * 10) / 10.0)} km, l'équivalence suppose une endurance spécifique" +
                (volume?.let { " ; volume actuel : ${it.latest}" }.orEmpty()) + " : elle est souvent optimiste sans sorties longues régulières."
        }
        facts += "Consigne — donne l'allure demandée, l'équivalent calculé depuis son chrono et l'écart en pour cent, puis ton avis : " +
            "ni promesse, ni découragement ; dis sur quoi tu t'appuies et ce qui reste incertain."
        return facts
    }

    /** La distance d'un chrono : celle du protocole guidé, ou celle d'une distance libre (« custom-distance-15000 »). */
    private fun distanceOf(t: TestResult, world: AssistantWorld): Double? =
        world.pack.tests.firstOrNull { it.id == t.protocol }?.guided?.distanceM
            ?: t.protocol.removePrefix("custom-distance-").takeIf { t.protocol.startsWith("custom-distance-") }?.toDoubleOrNull()
}
