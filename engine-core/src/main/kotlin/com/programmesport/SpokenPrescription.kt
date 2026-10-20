package com.programmesport

/** Speech uses the same numeric dose and load convention as the accepted Step; no derived performance. */
object SpokenPrescription {
    private fun decimal(value: Double) = number(value).replace('.', ',')
    fun duration(seconds: Int): String {
        val minutes = seconds / 60
        val rest = seconds % 60
        return listOfNotNull(
            minutes.takeIf { it > 0 }?.let { "$it ${if(it==1) "minute" else "minutes"}" },
            rest.takeIf { it > 0 || minutes == 0 }?.let { "$it ${if(it==1) "seconde" else "secondes"}" },
        ).joinToString(" et ")
    }
    fun load(load: Load): String = when (load.kind) {
        LoadKind.BODYWEIGHT -> "au poids du corps"
        LoadKind.PAIR -> "${load.kg?.let(::decimal) ?: "Charge inconnue"} kilogrammes par main"
        LoadKind.BAR_TOTAL -> "${load.kg?.let(::decimal) ?: "Charge inconnue"} kilogrammes au total, barre comprise"
        LoadKind.MACHINE -> "${load.kg?.let(::decimal) ?: "Charge inconnue"} kilogrammes affichés sur la machine"
        LoadKind.OBJECT -> "${load.kg?.let(::decimal) ?: "Charge inconnue"} kilogrammes pour l’objet"
        LoadKind.BODYWEIGHT_PLUS -> "poids du corps plus ${load.kg?.let(::decimal) ?: "une charge inconnue"} kilogrammes"
        LoadKind.ADDED_UNKNOWN_TARE -> "${load.kg?.let(::decimal) ?: "Charge inconnue"} kilogrammes ajoutés, poids du support inconnu"
        LoadKind.BAND -> "avec l’élastique ${load.band ?: "à préciser"}"
        LoadKind.EQUIPMENT_UNKNOWN -> "charge inconnue, à préciser après réalisation"
    }
    fun short(step: Step): String = buildString {
        val doses = listOfNotNull(
            step.reps?.let { "$it répétitions" },
            step.seconds?.let(::duration),
            step.distanceM?.let { "${decimal(it)} mètres" },
        )
        append(doses.joinToString(", "))
        if (step.perSide) append(" de chaque côté")
        append(", ").append(load(step.load)).append(".")
        step.paceLow?.let { low ->
            append(" Allure : ").append(duration(low))
            step.paceHigh?.takeIf { it != low }?.let { append(" à ").append(duration(it)) }
            append(" par kilomètre.")
        }
        append(" Repos prévu : ").append(duration(step.rest)).append(".")
    }
    fun detailed(step: Step): String = buildString {
        append(short(step))
        step.tempo?.takeIf { it.isNotBlank() }?.let { append(" Tempo : ").append(it.replace("/", " puis ")).append(".") }
        step.rir?.let { append(" Gardez ").append(it).append(" répétitions en réserve.") }
        append(" ").append(step.instruction)
    }
}
