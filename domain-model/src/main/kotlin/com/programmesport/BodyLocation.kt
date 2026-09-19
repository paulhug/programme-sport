package com.programmesport

/** User-declared locations. Detailed locations conservatively match existing exercise zones. */
object BodyLocation {
    val zones =
        linkedMapOf(
            "epaule" to "Épaule",
            "coude" to "Coude",
            "poignet" to "Poignet / main",
            "dos" to "Dos",
            "hanche" to "Hanche",
            "genou" to "Genou",
            "cheville" to "Cheville / pied",
            "cuisse" to "Cuisse / quadriceps",
            "adducteurs" to "Intérieur de cuisse / adducteurs",
            "ischios" to "Arrière de cuisse / ischio-jambiers",
            "fessiers" to "Fessiers",
            "mollet" to "Mollet",
            "tibia" to "Avant de jambe / tibia",
            "thorax" to "Thorax / pectoraux",
            "abdos" to "Abdomen",
            "nuque" to "Nuque / cou",
            "bras" to "Bras",
            "avant_bras" to "Avant-bras",
            "other" to "Autre zone",
        )
    val sides =
        linkedMapOf(
            "gauche" to "Gauche",
            "droit" to "Droit",
            "bilateral" to "Les deux",
            "central" to "Central",
        )
    val views = linkedMapOf("front" to "Avant", "back" to "Arrière")
    private val broadZones = mapOf(
        "cuisse" to setOf("hanche", "genou"),
        "adducteurs" to setOf("hanche"),
        "ischios" to setOf("hanche", "genou"),
        "fessiers" to setOf("hanche"),
        "mollet" to setOf("genou", "cheville"),
        "tibia" to setOf("cheville"),
        "thorax" to setOf("epaule"),
        "abdos" to setOf("dos", "hanche"),
        "nuque" to setOf("dos", "epaule"),
        "bras" to setOf("epaule", "coude"),
        "avant_bras" to setOf("coude", "poignet"),
    )
    val detailedZones: Set<String> get() = broadZones.keys
    fun preferredView(zone: String) = if (zone in setOf("dos", "ischios", "fessiers", "mollet", "nuque")) "back" else "front"
    fun affects(zone: String, exerciseZones: Set<String>): Boolean =
        // Preserve legacy labels, but never silently ignore an explicit restriction that
        // cannot be mapped to the current catalogue. The user can clarify or resolve it.
        zone !in zones || zone == "other" || zone in exerciseZones || broadZones[zone].orEmpty().any { it in exerciseZones }
    fun restrictionScope(zone: String): String? = if (zone !in zones || zone == "other")
        "Localisation non précisée : la restriction de zone suspend les propositions d’exercice. Précisez la localisation pour déterminer les mouvements concernés."
    else broadZones[zone]?.let { parents ->
        "Les exercices sont classés par zones larges : cette restriction couvre aussi " +
            parents.joinToString(" et ") { zones.getValue(it).lowercase() } +
            ". Le côté est conservé, mais aucun exercice de l’autre côté n’est déclaré compatible automatiquement."
    }
    val kinds =
        linkedMapOf(
            "muscle" to "Musculaire",
            "joint" to "Articulaire",
            "tendon" to "Tendon / ligament",
            "nerve" to "Nerveux",
            "unknown" to "Je ne sais pas",
        )

    data class Spot(
        val zone: String,
        val side: String,
        val view: String,
        val x: Float,
        val y: Float,
    ) {
        val id
            get() = "$view-$zone-$side"

        val label
            get() = "${zones.getValue(zone)} · ${sides.getValue(side)} · ${views.getValue(view)}"
    }

    fun spots(view: String): List<Spot> {
        require(view in views)
        val result = mutableListOf<Spot>()
        for ((zone, position) in
            listOf(
                "epaule" to (.70f to .23f),
                "coude" to (.77f to .38f),
                "poignet" to (.81f to .53f),
                "hanche" to (.62f to .55f),
                "genou" to (.62f to .76f),
                "cheville" to (.62f to .94f),
            )) {
            for (side in listOf("gauche", "droit")) {
                val screenRight = (side == "gauche") == (view == "front")
                result +=
                    Spot(
                        zone,
                        side,
                        view,
                        if (screenRight) position.first else 1f - position.first,
                        position.second,
                    )
            }
        }
        if (view == "back") result += Spot("dos", "central", view, .5f, .37f)
        val details = listOf("bras" to (.79f to .31f), "avant_bras" to (.80f to .46f)) +
            if (view == "front") listOf(
                "thorax" to (.60f to .27f), "adducteurs" to (.60f to .59f),
                "cuisse" to (.63f to .69f), "tibia" to (.62f to .86f),
            ) else listOf(
                "fessiers" to (.60f to .55f), "ischios" to (.63f to .69f),
                "mollet" to (.62f to .86f),
            )
        details.forEach { (zone, position) ->
            for (side in listOf("gauche", "droit")) {
                val screenRight = (side == "gauche") == (view == "front")
                result += Spot(zone, side, view, if (screenRight) position.first else 1f - position.first, position.second)
            }
        }
        result += if (view == "front") Spot("abdos", "central", view, .5f, .43f)
            else Spot("nuque", "central", view, .5f, .17f)
        return result
    }

    fun label(p: Pain): String =
        "${zones[p.zone] ?: p.zone} · ${sides[p.side] ?: p.side}" +
            (p.bodyView?.let { " · ${views[it] ?: it}" } ?: "")

    fun valid(p: Pain): Boolean =
        p.id.isNotBlank() &&
            (p.intensity == null || p.intensity in 0..10) &&
            (p.bodyView == null || p.bodyView in views) &&
            (p.perceivedKind == null || p.perceivedKind in kinds) &&
            (p.reviewAt == null || p.reviewAt >= 0) &&
            (p.trigger == null || p.trigger.length <= 500) &&
            (p.medicalAdvice == null || p.medicalAdvice.length <= 2000)
}
