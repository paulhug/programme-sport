package com.programmesport

/**
 * Les clés du journal dites en français, pour ce qui part au modèle.
 *
 * Un petit modèle lit « sleep : 7,1 h » et « run_10k : 2480 » comme du bruit : il ne sait pas que
 * 2480 est un chrono en secondes, et il répond en anglais à une clé anglaise. Le profil et les
 * faits du moteur passent donc par ces libellés.
 */
internal object ContextLabels {

    fun sport(sport: String): String = when (sport) {
        "run" -> "course"; "bike" -> "vélo"; "swim" -> "natation"; "walk" -> "marche"
        "strength" -> "renforcement"; "mobility" -> "mobilité"; else -> sport
    }

    fun metric(metric: String): String = METRICS[metric] ?: metric.replace('_', ' ')

    /**
     * Une valeur avec son unité ; une durée en secondes devient « 41 min 20 s », un nombre de
     * répétitions garde son mot.
     */
    fun amount(value: Double, unit: String): String = when (unit.lowercase()) {
        "s", "sec", "seconde", "secondes" ->
            if (value.isFinite() && value > 0) RunningGoals.durationLabel(value) else "${number(value)} s"
        "" -> number(value)
        else -> "${number(value)} $unit"
    }

    private val METRICS = mapOf(
        "weight" to "poids",
        "sleep" to "sommeil",
        "rhr" to "fréquence cardiaque au repos",
        "resting_heart_rate" to "fréquence cardiaque au repos",
        "hrv" to "variabilité cardiaque (VFC)",
        "steps" to "pas",
        "spo2" to "saturation en oxygène",
        "fat" to "masse grasse estimée",
        "muscle" to "masse musculaire estimée",
        "water" to "eau corporelle estimée",
        "fat_pct" to "taux de masse grasse estimé",
        "muscle_pct" to "taux de masse musculaire estimé",
        "water_pct" to "taux d'eau corporelle estimé",
        "waist" to "tour de taille",
        "run_5k_seconds" to "chrono sur 5 km",
        "pullup_reps" to "tractions strictes",
        "pushup_reps" to "pompes",
        "plank_seconds" to "gainage",
    )
}
