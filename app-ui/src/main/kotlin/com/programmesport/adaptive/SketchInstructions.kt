package com.programmesport.adaptive

/** Presentation only. Admitted pose bytes and their provenance remain unchanged. */
internal fun sketchInstructions(id: String?, source: String): String {
    if (id == "downhill_walk") return "Choisis une descente régulière, non technique, connue et de pente au plus 10 %. " +
        "Descends en marchant facilement, par petits pas contrôlés ; garde la possibilité de t'arrêter."
    val instruction = when(id) {
        "lateral_raise" -> "Tiens un haltère dans chaque main ; le dessin ne les montre pas. Debout, coudes légèrement fléchis, lève les bras sur les côtés jusqu’à hauteur des épaules, puis redescends lentement."
        "reverse_fly" -> "Tiens un haltère dans chaque main ; le dessin ne les montre pas. Incline le buste, garde le dos droit et écarte les bras, puis reviens sous les épaules. La vue de dos raccourcit visuellement l’inclinaison : ne prends pas le dessin pour une mesure de cet angle."
        "wall_slide" -> "Place-toi contre un mur : il n’est pas dessiné. Pars avec les bras en W, fais-les glisser vers le haut, puis reviens en W sans forcer l’amplitude."
        "side_plank" -> "Place le coude sous l’épaule. Depuis l’appui sur le genou, relève le bassin et aligne le corps en appui sur l’avant-bras et le pied, puis repose les genoux. Travaille aussi l’autre côté ; un seul est illustré."
        "cossack" -> "Écarte largement les pieds. Déplace le bassin vers un pied en fléchissant son genou, l’autre jambe allongée, puis reviens au centre. Répète de l’autre côté ; il n’est pas illustré séparément."
        "lateral_lunge" -> "Debout, fais un pas sur le côté et recule la hanche au-dessus du pied, l’autre jambe allongée. Reviens pieds rapprochés. Répète de l’autre côté ; il n’est pas illustré séparément."
        "arm_circle" -> "Garde les pieds stables et les coudes souples. Décris un cercle avec les bras. Les dessins montrent seulement trois repères — bas, côté, haut — et non le trajet continu ; le sens inverse n’est pas illustré."
        "cat_cow" -> "À quatre pattes, mains sous les épaules et genoux sous les hanches, arrondis doucement le dos puis ouvre le thorax en creusant le dos sans casser la nuque. Reviens au dos arrondi."
        "cable_crunch" -> "À genoux face à la poulie haute, garde la corde près des tempes. Enroule le dos pour rapprocher le thorax du bassin sans tirer sur le cou, puis reviens lentement. La poulie et la corde sont représentées de profil."
        else -> return source
    }
    return "$instruction Ces repères visuels ne sont pas validés par un professionnel."
}
