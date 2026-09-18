package com.programmesport

/** Display/input only. Never changes a stored tempo unless the user edits a field. */
object TempoInput {
    fun parts(value: String?): List<String>? {
        if (value.isNullOrBlank()) return listOf("", "", "")
        val split = value.split(Regex("[/;\\-]")).map { it.trim() }
        return split.takeIf { it.size in 3..4 }
    }

    fun valid(value: String?): Boolean {
        if (value.isNullOrBlank()) return true
        val parts =
            parts(value)
                ?: return value.any { it.isLetter() } && value.none { it == '/' || it == ';' }
        val numbers = parts.mapIndexed { i, part ->
            if (i == 2 && part.equals("X", true)) 1.0 else part.replace(',', '.').toDoubleOrNull()
        }
        return numbers.all { it != null && it.isFinite() && it in 0.0..600.0 } &&
            numbers.filterNotNull().sum() > 0
    }

    fun example(exercise: String): String =
        when (exercise) {
            "lat_pulldown",
            "pullup",
            "chinup",
            "assisted_pullup" ->
                "Exemple 2 / 1 / 2 : laisser les bras se tendre en 2 s, marquer 1 s, puis tirer en 2 s."
            "low_row",
            "seated_cable_row",
            "db_row" ->
                "Exemple 2 / 1 / 2 : éloigner la charge en 2 s, marquer 1 s, puis tirer en 2 s."
            "squat",
            "goblet_squat",
            "sit_stand",
            "leg_press" ->
                "Exemple 2 / 1 / 2 : fléchir les jambes en 2 s, marquer 1 s, puis pousser en 2 s."
            "bench",
            "db_bench",
            "chest_press",
            "wall_pushup",
            "incline_pushup",
            "knee_pushup",
            "pushup" ->
                "Exemple 2 / 1 / 2 : plier les bras sous contrôle en 2 s, marquer 1 s, puis pousser en 2 s."
            "bridge" ->
                "Exemple 2 / 1 / 2 : abaisser le bassin en 2 s, marquer 1 s, puis le soulever en 2 s."
            else ->
                "Exemple 2 / 1 / 2 : retour contrôlé en 2 s, pause de 1 s, puis effort en 2 s. La fiche du mouvement précise les positions."
        }
}
