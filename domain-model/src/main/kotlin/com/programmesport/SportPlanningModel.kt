package com.programmesport

import kotlinx.serialization.Serializable

/**
 * SPORT 54 — BATTERIE D'ÉVALUATION MULTI-ÉPREUVES.
 *
 * Une batterie regroupe plusieurs épreuves standardisées DU PACK (protocoles
 * existants uniquement — Luc Léger, Cooper, courses chrono, tractions, pompes,
 * dips, suspension, gainage : jamais un protocole inventé ni des règles
 * officielles fabriquées). Chaque épreuve conserve son protocole, sa date, ses
 * conditions et sa provenance. Une batterie interrompue reste PARTIELLE :
 * les épreuves non effectuées ne deviennent NI échecs NI résultats nuls.
 */
@Serializable
data class AssessmentBattery(
    val id: String,
    val name: String,
    /** Épreuves dans l'ordre choisi par l'utilisateur. */
    val items: List<BatteryItem>,
    /** État de vie : une batterie interrompue reste PARTIAL, jamais transformée. */
    val status: Status = Status.PLANNED,
    val createdAt: Long,
    /** Cibles personnelles distinctes de tout barème institutionnel. */
    val personalTargets: Map<String, BatteryTarget> = emptyMap(),
) {
    @Serializable
    enum class Status { PLANNED, IN_PROGRESS, COMPLETED, PARTIAL, ABANDONED }
}

/** Une épreuve de la batterie : protocole réel du pack, ordre, récupération. */
@Serializable
data class BatteryItem(
    val id: String,
    /** Protocole du pack (TestProtocol.id) — aucun protocole inventé. */
    val protocolId: String,
    /** Position dans la batterie (1 = première). */
    val order: Int,
    /** Récupération prévue AVANT cette épreuve, en minutes. */
    val restMinutesBefore: Int = 0,
    /** Cible personnelle facultative pour cette épreuve. */
    val target: BatteryTarget? = null,
)

/** Cible personnelle : une valeur, son unité, la direction (plus/moins est mieux). */
@Serializable
data class BatteryTarget(
    val protocolId: String,
    /** Valeur visée, dans l'unité du protocole. */
    val value: Double,
    /** null = l'orientation du protocole s'applique ; sinon choix explicite. */
    val lowerIsBetter: Boolean? = null,
)

/** Résultat d'UNE épreuve de batterie : protocole, date, conditions, provenance. */
@Serializable
data class BatteryResult(
    val batteryId: String,
    val itemId: String,
    val protocolId: String,
    /** Résultat standardisé validé (BenchmarkReducer) — jamais inventé. */
    val result: TestResult,
    /** Null si l'épreuve n'a pas été effectuée (batterie partielle). */
    val attemptedAt: Long? = null,
)

/**
 * SPORT 53 — ENGAGEMENT SPORTIF RÉCURRENT OU PONCTUEL (planning vivant).
 *
 * Un engagement est une CONTRAINTE DE PLANIFICATION, jamais une activité
 * réalisée : un cours simplement prévu ne crée ni résultat, ni charge mesurée,
 * ni séance terminée. Il vit dans un fuseau horaire explicite (l'heure est
 * locale au lieu déclaré ; les récurrences sont évaluées dans ce fuseau).
 */
@Serializable
data class SportEngagement(
    val id: String,
    /** Libellé libre, ex. « Judo », « Natation club », « Muscu ». */
    val label: String,
    /** Discipline concernée (id du pack : run, swim, strength... ou libre pour un club). */
    val sport: String,
    /** RÉCURRENT (jour de semaine) ou PONCTUEL (date précise). */
    val recurrence: Recurrence,
    /**
     * Pour une récurrence HEBDOMADAIRE : jour de semaine ISO (1=lundi..7=dimanche)
     * dans le fuseau [zoneId]. Pour un engagement ponctuel : jour exact de
     * l'événement (epoch ms à minuit local). Une récurrence n'impose PAS une
     * semaine de sept jours : seuls les jours déclarés portent l'engagement.
     */
    val dayIso: Int? = null,
    /** Pour un engagement PONCTUEL : date exacte (epoch ms à minuit local du fuseau). */
    val dayAt: Long? = null,
    /** Heure locale de début dans [zoneId], minutes depuis minuit (ex. 18*60+30). */
    val startMinute: Int,
    /** Durée prévue en minutes. */
    val minutes: Int,
    /** Fuseau horaire IANA du lieu de l'engagement (ex. Europe/Paris). */
    val zoneId: String,
    /** Début de validité (epoch ms) ; null = immédiat. */
    val fromAt: Long? = null,
    /** Fin de validité (epoch ms) ; null = sans fin. */
    val untilAt: Long? = null,
    /** Statut de vie de l'engagement. */
    val status: Status = Status.ACTIVE,
    /** Exceptions datées : annulations, reports, suppressions pour UN jour précis. */
    val exceptions: List<EngagementException> = emptyList(),
) {
    @Serializable
    enum class Recurrence { RECURRENT, ONE_OFF }

    @Serializable
    enum class Status { ACTIVE, SUSPENDED, ENDED }

    init {
        require(startMinute in 0..(24 * 60 - 1)) { "Heure de début invalide." }
        require(minutes > 0) { "Durée d'engagement invalide." }
    }
}

/** Exception datée d'un engagement : ce jour-là précisément, il est annulé ou déplacé. */
@Serializable
data class EngagementException(
    val id: String,
    /** Jour concerné (epoch ms à minuit local du fuseau de l'engagement). */
    val day: Long,
    val kind: Kind,
    /** Déplacement : nouvelle heure locale de début (minutes depuis minuit), null sinon. */
    val movedStartMinute: Int? = null,
    /** Déplacement : nouveau jour (epoch ms minuit local), null sinon. */
    val movedDay: Long? = null,
) {
    @Serializable
    enum class Kind { CANCELLED, MOVED }
}
