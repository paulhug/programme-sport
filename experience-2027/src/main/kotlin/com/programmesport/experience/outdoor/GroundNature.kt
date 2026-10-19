package com.programmesport.experience.outdoor

/**
 * Nature des voies d'un tracé, dite à l'utilisateur (revue Experience de l'intégration G51, PR #99). Le moteur
 * (`RouteNetworkRank.shares`) mesure les longueurs par nature ; ses phrases servent au diagnostic, pas à l'écran (elles
 * contenaient des consignes internes : « Ne pas présenter ce tracé comme… », « importance 6 », « seuil 80 % »). Ici :
 * au plus trois lignes courtes, des longueurs, une prudence, jamais une promesse de sentier.
 *
 * Entrée : les mêmes champs que `RouteNetworkRank.Shares` (mètres). Adaptateur Codex : champ à champ.
 */
data class GroundShares(
    val distanceM: Double,
    val sentierM: Double = 0.0,
    val cheminM: Double = 0.0,
    /** Voie piétonne qui ne distingue pas sentier et chemin. */
    val unspecifiedFootM: Double = 0.0,
    val carriageM: Double = 0.0,
    val gravelM: Double = 0.0,
    val stepsM: Double = 0.0,
    val otherM: Double = 0.0,
    val unknownM: Double = 0.0,
    val restrictedM: Double = 0.0,
)

object GroundNature {
    const val CAUTION_FR = "Difficulté non vérifiée."

    /** Les lignes à montrer sous le tracé, dans l'ordre : nature dominante, autres natures, inconnu et accès, prudence. */
    fun linesFr(s: GroundShares): List<String> {
        val parts = listOf(
            "sentier" to s.sentierM, "chemin" to s.cheminM, "voie piétonne" to s.unspecifiedFootM, "route" to s.carriageM,
            "piste empierrée" to s.gravelM, "escaliers" to s.stepsM, "autre voie" to s.otherM,
        ).filter { it.second >= 1.0 }.sortedByDescending { it.second }
        val known = parts.sumOf { it.second }
        val lines = mutableListOf<String>()
        val top = parts.firstOrNull()
        when {
            top == null -> lines += "Nature des voies non renseignée."
            // Une nature ne « domine » que si elle fait au moins la moitié de ce qui est renseigné.
            top.second >= 0.5 * known -> lines += "Surtout ${top.first} : ${OutdoorScenes.km(top.second)} sur ${OutdoorScenes.km(known)} renseignés."
            else -> lines += "Voies mêlées sur ${OutdoorScenes.km(known)} renseignés."
        }
        val others = parts.drop(if (top != null && top.second >= 0.5 * known) 1 else 0).filter { it.second >= 0.1 * known }.take(3)
        if (others.isNotEmpty()) lines += (if (lines.first().startsWith("Surtout")) "Aussi : " else "") +
            others.joinToString(" · ") { "${it.first} ${OutdoorScenes.km(it.second)}" }.replaceFirstChar { if (lines.first().startsWith("Surtout")) it else it.uppercaseChar() }
        val unknown = s.unknownM.takeIf { it >= 0.2 * s.distanceM && it >= 50.0 }
        val restricted = s.restrictedM.takeIf { it >= 1.0 }
        listOfNotNull(unknown?.let { "nature non renseignée sur ${OutdoorScenes.km(it)}" }, restricted?.let { "accès restreint indiqué sur ${OutdoorScenes.km(it)}" })
            .takeIf { it.isNotEmpty() }?.let { lines += it.joinToString(" ; ").replaceFirstChar { c -> c.uppercaseChar() } + "." }
        lines += CAUTION_FR
        return lines
    }
}
