package com.programmesport

/**
 * Fiches locales sur les notions centrales de l'entraînement : la réponse sans IA à « c'est quoi la VMA ? »
 * (recette S21+, D1). Des repères généraux, sans chiffre personnel ni conseil santé ; le reste demande le modèle.
 */
object SportGlossary {
    data class Entry(val key: String, val titleFr: String, val textFr: String, val patterns: List<Regex>)

    private fun r(vararg p: String) = p.map { Regex("\\b$it\\b") }

    val entries = listOf(
        Entry("vma", "VMA (vitesse maximale aérobie)",
            "La VMA est la vitesse de course à partir de laquelle ta consommation d'oxygène atteint son maximum. On peut la tenir " +
                "environ 4 à 7 minutes. Elle s'estime par un test terrain (demi-Cooper de 6 minutes, VAMEVAL, test de Léger) et sert " +
                "à régler les allures : le fractionné court se court autour de 95 à 105 % de VMA, le seuil vers 80 à 90 %, " +
                "l'endurance fondamentale vers 60 à 70 %. Elle progresse surtout avec du fractionné régulier sur une base d'endurance.",
            r("vma", "vitesse maximale aerobie")),
        Entry("vo2max", "VO2max",
            "La VO2max est le volume maximal d'oxygène que ton corps peut utiliser par minute, en millilitres par kilo et par minute. " +
                "C'est la cylindrée du moteur aérobie ; la VMA est la vitesse de course qui l'atteint. Les montres l'estiment à partir " +
                "de la fréquence cardiaque et de l'allure : une estimation, pas une mesure de laboratoire.",
            r("vo2 ?max", "v ?o2 ?max")),
        Entry("seuil", "Seuil",
            "Le seuil est l'intensité au-delà de laquelle la fatigue s'accumule nettement plus vite. En pratique, c'est une allure " +
                "« confortablement difficile » qu'on tient environ une heure en compétition, souvent vers 80 à 90 % de la VMA. " +
                "Les séances au seuil (blocs de 8 à 20 minutes) améliorent la capacité à tenir longtemps une allure soutenue.",
            r("seuil", "seuil lactique", "seuil anaerobie")),
        Entry("ef", "Endurance fondamentale",
            "L'endurance fondamentale est une allure facile, où tu peux parler en phrases complètes, vers 60 à 70 % de la VMA. " +
                "Elle forme la plus grande partie d'un entraînement bien construit : elle développe le moteur aérobie et prépare le " +
                "corps aux séances intenses, avec peu de fatigue.",
            r("endurance fondamentale", "ef")),
        Entry("fractionne", "Fractionné",
            "Le fractionné alterne des efforts rapides et des récupérations, par exemple 10 × 400 m avec 1 min 30 de récupération. " +
                "Il permet de passer plus de temps à haute intensité qu'en continu. Une ou deux séances par semaine suffisent, " +
                "le reste en endurance fondamentale.",
            r("fractionne", "interval training", "intervalles?")),
        Entry("rpe", "RPE (effort perçu)",
            "Le RPE est ton effort ressenti, noté de 1 (très facile) à 10 (maximal). Il complète la fréquence cardiaque et l'allure : " +
                "une séance facile se situe vers 3 ou 4, un seuil vers 7, un fractionné court vers 8 ou 9.",
            r("rpe", "effort percu")),
        Entry("fcmax", "Fréquence cardiaque maximale",
            "La FC max est le rythme cardiaque le plus élevé que tu atteins à l'effort maximal. Les formules d'âge (220 − âge) se " +
                "trompent souvent de 10 battements ou plus ; une valeur relevée en fin d'effort très intense est plus fiable. " +
                "Elle sert à situer les zones d'intensité.",
            r("fc ?max", "frequence cardiaque maximale")),
    )

    /** La fiche qui répond à une question de fond, si une notion connue est nommée. */
    fun lookup(text: String): Entry? {
        val clean = AssistantSignals.flatten(text)
        return entries.firstOrNull { e -> e.patterns.any { it.containsMatchIn(clean) } }
    }
}
