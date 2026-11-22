package com.programmesport.visual

/*
 * Lot C (pédagogie visuelle) — comment se lisent les images d'une planche. Une série de répétitions a un départ, un geste
 * et un retour ; une position tenue s'installe, se tient et se relâche ; un porté se saisit, se marche et se pose ; un
 * effort continu (course, rameur, corde) enchaîne des positions sans pause. Donner « Départ · Geste · Retour » à une
 * planche ou à un porté inventerait des répétitions qui n'existent pas.
 */
enum class MovementRhythm { REPETITION, HOLD, CARRY, CYCLE }

object MovementRhythm2027 {
    /** Positions tenues dont la dose est une durée (catalogue : « Suivre la durée… »), hors type `hold`. */
    val HOLDS = setOf("front_plank", "side_plank", "hollow_hold", "hollow_tuck", "l_sit", "arch_hold", "hip_stretch",
        "hamstring_stretch", "adductor_straddle_stretch", "couch_stretch")
    /** Efforts continus dosés en durée ou distance, hors types `cardio`, `run`, `walk`. */
    val CYCLES = setOf("battle_rope", "arm_circle")

    fun of(exerciseId: String, type: String?): MovementRhythm = when {
        type == "hold" || exerciseId in HOLDS -> MovementRhythm.HOLD
        type == "carry" -> MovementRhythm.CARRY
        type in setOf("cardio", "run", "walk") || exerciseId in CYCLES -> MovementRhythm.CYCLE
        else -> MovementRhythm.REPETITION
    }

    /** Le libellé de chaque image, numéroté. Au-delà des noms connus du rythme : « n · Étape ». */
    fun labelsFr(rhythm: MovementRhythm, count: Int): List<String> {
        val names = when (rhythm) {
            MovementRhythm.REPETITION -> if (count == 3) listOf("Départ", "Geste", "Retour") else emptyList()
            MovementRhythm.HOLD -> listOf("Installer", "Tenir", "Relâcher")
            MovementRhythm.CARRY -> listOf("Saisir", "Marcher", "Poser")
            MovementRhythm.CYCLE -> emptyList()
        }
        val generic = if (rhythm == MovementRhythm.CYCLE) "Position" else "Étape"
        return (0 until count).map { i -> "${i + 1} · ${names.takeIf { count <= it.size }?.getOrNull(i) ?: generic}" }
    }

    /** Une phrase sous les étapes quand le rythme n'est pas une répétition ; null sinon. */
    fun noteFr(rhythm: MovementRhythm): String? = when (rhythm) {
        MovementRhythm.REPETITION -> null
        MovementRhythm.HOLD -> "Une position tenue : les images montrent l'installation, la tenue et la sortie, pas des répétitions."
        MovementRhythm.CARRY -> "Un porté : on saisit, on marche, on pose. La dose est une durée ou une distance."
        MovementRhythm.CYCLE -> "Un effort continu : ces positions se succèdent sans pause ; elles ne comptent pas des répétitions."
    }

    /** Les consignes vérifiées de l'image montrée à l'étape [step] : ce que la planche a été contrôlée à respecter. */
    fun keyPointsFr(spec: AuthoredSpec, step: Int): List<String> {
        val frame = spec.sequence?.getOrNull(step) ?: step
        return spec.checks.filter { it.frames == null || frame in it.frames }.map { it.cueFr }.distinct()
    }
}
