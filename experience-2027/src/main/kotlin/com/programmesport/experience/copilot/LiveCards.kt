package com.programmesport.experience.copilot

import java.time.LocalDate

/**
 * P1/P2 — le Graphe de soi et le langage des cartes vivantes.
 *
 * Chaque objet visible de l'application est un [SelfNode] : il s'ouvre (toucher) et se questionne (appui long, ou action
 * TalkBack « Demander »). Les réponses de l'application sont des [LiveCard] calculées par les moteurs : jamais un chiffre
 * du modèle de langage. Une carte sans donnée suffisante devient [LiveCard.Unknown] : elle dit ce qui manque, sans faux
 * graphique ni fausse autorisation.
 */
sealed interface SelfNode {
    val key: String

    data class Goal(val id: String) : SelfNode { override val key get() = "goal:$id" }
    /** Une séance guidée achevée (même identifiant que son activité du journal). */
    data class Session(val id: String) : SelfNode { override val key get() = "session:$id" }
    data class Exercise(val id: String) : SelfNode { override val key get() = "exercise:$id" }
    /** Un muscle de la taxonomie anatomique (identifiant de structure). */
    data class Muscle(val id: String) : SelfNode { override val key get() = "muscle:$id" }
    data class SetRecord(val sessionId: String, val setId: String) : SelfNode { override val key get() = "set:$sessionId/$setId" }
    /** Une activité libre ou importée (sortie, course, nage…). */
    data class Activity(val id: String) : SelfNode { override val key get() = "activity:$id" }
    data class Route(val id: String) : SelfNode { override val key get() = "route:$id" }
    data class Test(val id: String) : SelfNode { override val key get() = "test:$id" }
    data class HealthMetric(val metric: String, val labelFr: String) : SelfNode { override val key get() = "health:$metric|$labelFr" }
    /** Une période du Fil du temps, [until] exclu. */
    data class Period(val from: LocalDate, val until: LocalDate) : SelfNode { override val key get() = "period:$from/$until" }

    companion object {
        /** Relit une clé sauvegardée (retour Android, recréation) ; une clé illisible est abandonnée, jamais devinée. */
        fun parse(key: String?): SelfNode? {
            if (key == null) return null
            val kind = key.substringBefore(':'); val rest = key.substringAfter(':', "")
            if (rest.isEmpty()) return null
            return runCatching {
                when (kind) {
                    "goal" -> Goal(rest); "session" -> Session(rest); "exercise" -> Exercise(rest); "muscle" -> Muscle(rest)
                    "set" -> SetRecord(rest.substringBefore('/'), rest.substringAfter('/').also { require(it.isNotEmpty() && '/' in rest) })
                    "activity" -> Activity(rest); "route" -> Route(rest); "test" -> Test(rest)
                    "health" -> HealthMetric(rest.substringBefore('|'), rest.substringAfter('|', rest))
                    "period" -> Period(LocalDate.parse(rest.substringBefore('/')), LocalDate.parse(rest.substringAfter('/')))
                    else -> null
                }
            }.getOrNull()
        }
    }
}

/** Ce que la feuille propose : comprendre (question), expliquer, ou préparer une action. */
enum class AskKind(val labelFr: String) { QUESTION("Comprendre"), EXPLAIN("Expliquer"), ACTION("Préparer") }

/** Où mène une carte ou une action. L'hôte la traduit en navigation ; aucune n'écrit dans le journal. */
sealed interface AskAction {
    data class Open(val node: SelfNode) : AskAction
    data object OpenPlanning : AskAction
    data class NotePain(val zoneFr: String?) : AskAction
    data class OpenTimeline(val day: LocalDate) : AskAction
    data object OpenHealthSettings : AskAction
    data object OpenTests : AskAction
    data class PreviewPlan(val planId: String) : AskAction
}

data class Figure(val valueFr: String, val labelFr: String)
data class Bar(val labelFr: String, val valueFr: String, val fraction: Float, val current: Boolean, val ref: SelfNode? = null)
data class TrendPoint(val day: LocalDate, val value: Double, val valueFr: String, val ref: SelfNode? = null)
data class BodyRow(val nameFr: String, val weightedSets: Double, val ref: SelfNode? = null)

sealed interface LiveCard {
    val titleFr: String
    /** Provenance dite telle quelle ; null seulement pour une carte qui ne montre aucun fait. */
    val sourceFr: String?
    val refs: List<SelfNode>

    data class Figures(override val titleFr: String, val items: List<Figure>, override val sourceFr: String,
        override val refs: List<SelfNode> = emptyList(), val noteFr: String? = null) : LiveCard

    data class Comparison(override val titleFr: String, val rows: List<Bar>, override val sourceFr: String,
        override val refs: List<SelfNode> = emptyList(), val noteFr: String? = null) : LiveCard {
        init { require(rows.size >= 2) { "Une comparaison demande au moins deux lignes." } }
    }

    /** Une évolution : au moins deux points réels, sinon c'est une [Figures] ou une [Unknown]. */
    data class Trend(override val titleFr: String, val unitFr: String, val points: List<TrendPoint>, override val sourceFr: String,
        override val refs: List<SelfNode> = emptyList(), val noteFr: String? = null, val lowerIsBetter: Boolean = false) : LiveCard {
        init { require(points.size >= 2) { "Une évolution demande au moins deux points." } }
    }

    data class Body(override val titleFr: String, val rows: List<BodyRow>, override val sourceFr: String,
        override val refs: List<SelfNode> = emptyList(), val noteFr: String) : LiveCard

    /** Relief d'un itinéraire, échantillons réels seulement. */
    data class Profile(override val titleFr: String, val distanceM: Double, val ascentM: Double?, val elevations: List<Double>,
        override val sourceFr: String, override val refs: List<SelfNode> = emptyList(), val noteFr: String? = null) : LiveCard

    /** Une action préparée : rien n'est écrit, l'hôte ouvre l'écran où elle se valide. */
    data class Prepared(override val titleFr: String, val changesFr: List<String>, val confirmFr: String, val action: AskAction,
        override val sourceFr: String? = null, override val refs: List<SelfNode> = emptyList(),
        val noteFr: String = "Rien n'est écrit avant ta validation.") : LiveCard

    /** Ce que l'application ne sait pas, dit honnêtement, avec le moyen de le savoir s'il existe. */
    data class Unknown(override val titleFr: String, val reasonFr: String, val missingFr: List<String> = emptyList(),
        val remedy: AskAction? = null, val remedyFr: String? = null) : LiveCard {
        override val sourceFr: String? get() = null
        override val refs: List<SelfNode> get() = emptyList()
    }
}

/** Un fait connu de l'application, avec sa source et l'objet qui le porte. */
data class Known(val textFr: String, val sourceFr: String, val ref: SelfNode? = null)

data class AskIntent(
    val id: String,
    val kind: AskKind,
    val labelFr: String,
    /** La réponse du moteur, affichée sans attendre le modèle. */
    val card: LiveCard,
    /** La question confiée au Copilote s'il faut aller plus loin (il commente, il ne calcule pas). */
    val copilotFr: String,
)

data class Neighbour(val labelFr: String, val node: SelfNode)

/** Contexte transmis au Copilote : l'objet joint, tel que le moteur de l'Assistant le connaît aujourd'hui. */
data class CopilotContext(val kind: String, val id: String? = null, val from: Long? = null, val until: Long? = null)

data class AskScene(
    val node: SelfNode,
    val titleFr: String,
    /** La famille de l'objet (« Objectif », « Muscle »…). */
    val natureFr: String,
    /** La situation qui oriente les questions (« Échéance dans 9 jours », « Le plus sollicité cette semaine »). */
    val situationFr: String?,
    val known: List<Known>,
    val unknown: List<String>,
    val intents: List<AskIntent>,
    val neighbours: List<Neighbour>,
    val context: CopilotContext?,
) {
    /** La phrase qui précède toute question libre : l'objet est nommé, jamais deviné. */
    val promptPrefixFr: String get() = "À propos de « $titleFr » ($natureFr) : "
}
