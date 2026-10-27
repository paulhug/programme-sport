package com.programmesport

/** Phrase de source du corridor IGN. Elle n'est pas réécrite quand une cellule vient d'un autre fournisseur. */
object IgnRelief {
    const val SOURCE_FR =
        "IGN RGE ALTI, service altimétrique Géoplateforme, ressource ign_rge_alti_wld, Licence Ouverte. Échantillons du corridor, pas une interpolation."

    /**
     * Écrite par [RouteService.withElevation] seulement après une réponse IGN exploitable.
     * Une note qui contient « relief IGN » sans être cette phrase ne prouve rien.
     */
    const val PROFILE_NOTE_FR =
        "Dénivelé estimé à partir du relief IGN ; les petites variations peuvent être lissées."
}
