package com.programmesport.adaptive

/** Presentation only. Admitted pose bytes and their provenance remain unchanged. */
internal fun sketchInstructions(id: String?, source: String): String {
    val instruction = when(id) {
        "lateral_raise" -> "Tenez un haltère dans chaque main ; le dessin ne les montre pas. Debout, coudes légèrement fléchis, levez les bras sur les côtés jusqu’à hauteur des épaules, puis redescendez lentement."
        "reverse_fly" -> "Tenez un haltère dans chaque main ; le dessin ne les montre pas. Inclinez le buste, gardez le dos droit et écartez les bras, puis revenez sous les épaules. La vue de dos raccourcit visuellement l’inclinaison : ne prenez pas le dessin pour une mesure de cet angle."
        "wall_slide" -> "Placez-vous contre un mur : il n’est pas dessiné. Partez avec les bras en W, faites-les glisser vers le haut, puis revenez en W sans forcer l’amplitude."
        "side_plank" -> "Placez le coude sous l’épaule. Depuis l’appui sur le genou, relevez le bassin et alignez le corps en appui sur l’avant-bras et le pied, puis reposez les genoux. Travaillez aussi l’autre côté ; un seul est illustré."
        "cossack" -> "Écartez largement les pieds. Déplacez le bassin vers un pied en fléchissant son genou, l’autre jambe allongée, puis revenez au centre. Répétez de l’autre côté ; il n’est pas illustré séparément."
        "lateral_lunge" -> "Debout, faites un pas sur le côté et reculez la hanche au-dessus du pied, l’autre jambe allongée. Revenez pieds rapprochés. Répétez de l’autre côté ; il n’est pas illustré séparément."
        "arm_circle" -> "Gardez les pieds stables et les coudes souples. Décrivez un cercle avec les bras. Les dessins montrent seulement trois repères — bas, côté, haut — et non le trajet continu ; le sens inverse n’est pas illustré."
        "cat_cow" -> "À quatre pattes, mains sous les épaules et genoux sous les hanches, arrondissez doucement le dos puis ouvrez le thorax en creusant le dos sans casser la nuque. Revenez au dos arrondi."
        "cable_crunch" -> "À genoux face à la poulie haute, gardez la corde près des tempes. Enroulez le dos pour rapprocher le thorax du bassin sans tirer sur le cou, puis revenez lentement. La poulie et la corde sont représentées de profil."
        else -> return source
    }
    return "$instruction Ces repères visuels ne sont pas validés par un professionnel."
}
