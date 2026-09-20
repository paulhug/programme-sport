package com.programmesport

import kotlinx.serialization.Serializable

/**
 * What each data source can actually do today, and — when it cannot — exactly what is missing.
 *
 * The 0.37 recette asked for an audit separating what is real, partial, mocked or merely
 * prepared, and for the precise blocker to be documented wherever a step genuinely needs an
 * account, an OAuth flow, a secret or a backend. That is this file's whole job: a connector that
 * is not available says *why*, in words that name the action and who can take it, instead of
 * "non configuré".
 *
 * It replaces `Connectors.status` (connectors module, removed with this cycle), a flat
 * availability flag that could not express the difference that matters in practice: a connector
 * waiting on the user (grant a permission) and one waiting on a third party (a partner
 * programme) are not the same situation, and telling them apart is what stops a blocked
 * integration from looking like an unfinished one. It also lived in a second list, read by the
 * Profil screen while the Centre de synchronisation read its own — so the same integration was
 * described twice, differently.
 */
enum class ConnectorReadiness(val label: String) {
    /** Implemented and usable now. */
    AVAILABLE("disponible"),

    /** Implemented, but waiting on something only the user can do on this device. */
    NEEDS_USER_ACTION("action de votre part requise"),

    /** Implemented up to the transport; waiting on credentials or a backend. */
    NEEDS_CREDENTIALS("identifiants ou backend requis"),

    /** Waiting on a third party: a partner programme, an SDK, an approval. */
    NEEDS_THIRD_PARTY("accord d'un tiers requis"),

    /** Architecture prepared, implementation not started. */
    PLANNED("prévu, non implémenté"),
}

@Serializable
data class ConnectorDescriptor(
    val id: String,
    val title: String,
    val readinessName: String,
    /** What it does when it works. */
    val capability: String,
    /** Empty when available; otherwise the exact missing step, and who can take it. */
    val blocker: String = "",
    /** True when the connector participates in the shared [SyncQueue]. */
    val usesSyncCore: Boolean = false,
) {
    val readiness: ConnectorReadiness
        get() = ConnectorReadiness.entries.firstOrNull { it.name == readinessName } ?: ConnectorReadiness.PLANNED

    val available: Boolean get() = readiness == ConnectorReadiness.AVAILABLE
}

object ConnectorRegistry {

    val all: List<ConnectorDescriptor> = listOf(
        ConnectorDescriptor(
            id = "manual",
            title = "Saisie manuelle",
            readinessName = ConnectorReadiness.AVAILABLE.name,
            capability = "Mesures, activités et signalements saisis sur l'appareil. Origine et date conservées.",
        ),
        ConnectorDescriptor(
            id = "files",
            title = "Fichiers d'activité (GPX, FIT, TCX)",
            readinessName = ConnectorReadiness.AVAILABLE.name,
            capability = "Import d'un fichier exporté par une montre ou une autre application, avec aperçu avant enregistrement.",
        ),
        ConnectorDescriptor(
            id = "health_connect",
            title = "Health Connect",
            readinessName = ConnectorReadiness.NEEDS_USER_ACTION.name,
            capability = "Import des pas, du sommeil, de la fréquence cardiaque et des séances, par catégories que vous choisissez.",
            blocker = "Accorder les autorisations Health Connect sur cet appareil. Rien n'est lu avant cela, " +
                "et chaque catégorie reste révocable.",
            usesSyncCore = true,
        ),
        ConnectorDescriptor(
            id = "samsung",
            title = "Samsung Health (accès direct)",
            readinessName = ConnectorReadiness.NEEDS_THIRD_PARTY.name,
            capability = "Lecture directe des données Samsung Health, sans passer par Health Connect.",
            blocker = "Samsung réserve son SDK à un programme partenaire : l'accès doit être accordé par Samsung, " +
                "il ne dépend ni de l'application ni de vous. Health Connect couvre aujourd'hui la majeure partie " +
                "de ces données.",
        ),
        ConnectorDescriptor(
            id = "strava",
            title = "Strava",
            readinessName = ConnectorReadiness.NEEDS_CREDENTIALS.name,
            capability = "Import des activités publiées sur Strava.",
            blocker = "Demande une application enregistrée chez Strava (identifiant et secret client) et un point " +
                "de redirection OAuth. Le secret ne peut pas être embarqué dans l'application : il suppose un " +
                "service de votre côté. Aucune de ces valeurs ne peut être créée sans vous.",
        ),
        ConnectorDescriptor(
            id = "cloud",
            title = "Synchronisation multi-appareils",
            readinessName = ConnectorReadiness.NEEDS_CREDENTIALS.name,
            capability = "Reprendre votre journal sur un second appareil, chiffré de bout en bout.",
            blocker = "Demande un service de stockage et une clé de chiffrement que vous seul détenez. " +
                "La file de synchronisation, l'idempotence et la gestion de conflits sont en place et " +
                "réutilisables telles quelles ; seul le transport manque.",
        ),
        ConnectorDescriptor(
            id = "remote_pack",
            title = "Mises à jour du contenu",
            readinessName = ConnectorReadiness.NEEDS_CREDENTIALS.name,
            capability = "Recevoir des exercices et protocoles mis à jour sans réinstaller l'application.",
            blocker = "Demande un canal de publication signé et une clé d'éditeur. Le pack embarqué reste " +
                "la seule source tant que cette signature n'existe pas.",
        ),
    )

    fun byId(id: String): ConnectorDescriptor? = all.firstOrNull { it.id == id }

    /** Sources a person can use right now, or unlock themselves. */
    fun usable(): List<ConnectorDescriptor> =
        all.filter { it.readiness in setOf(ConnectorReadiness.AVAILABLE, ConnectorReadiness.NEEDS_USER_ACTION) }

    /** Sources blocked on something outside this device — never presented as merely unfinished. */
    fun blockedExternally(): List<ConnectorDescriptor> =
        all.filter {
            it.readiness in setOf(
                ConnectorReadiness.NEEDS_CREDENTIALS,
                ConnectorReadiness.NEEDS_THIRD_PARTY,
                ConnectorReadiness.PLANNED,
            )
        }
}
