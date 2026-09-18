package com.programmesport

/** Explicit feature gates: no fake success and no unsolicited network work. */
data class ConnectorStatus(
    val id: String,
    val title: String,
    val available: Boolean,
    val message: String,
)

object Connectors {
    val status =
        listOf(
            ConnectorStatus(
                "manual",
                "Saisie manuelle",
                true,
                "Disponible hors ligne. Origine et date conservées.",
            ),
            ConnectorStatus(
                "health_connect",
                "Health Connect",
                true,
                "Import manuel sur appareil compatible, avec autorisations choisies et aperçu avant enregistrement.",
            ),
            ConnectorStatus(
                "samsung",
                "Samsung Health direct",
                false,
                "Connexion partenaire non configurée.",
            ),
            ConnectorStatus(
                "strava",
                "Strava",
                false,
                "Backend OAuth et identifiants non configurés.",
            ),
            ConnectorStatus(
                "remote_pack",
                "Mises à jour du contenu",
                false,
                "Pack embarqué uniquement ; publication distante signée non configurée.",
            ),
        )
}
