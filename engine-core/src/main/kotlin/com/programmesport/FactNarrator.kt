package com.programmesport

/**
 * IA-5 (DIRECTION-IA §9 et §10) — l'IA en ligne rédige UNE phrase d'ouverture à partir de faits déjà composés par
 * le moteur (brief du matin, bilan de séance). Le moteur choisit les faits et les chiffres ; le modèle ne fait que
 * les dire mieux. Toute phrase qui cite un nombre absent des faits, s'allonge ou prescrit est écartée : le texte du
 * moteur reste alors affiché. Aucun réseau ici.
 */
object FactNarrator {
    const val MAX_CHARS = 240
    const val OUTPUT_TOKENS = 120
    /** Plafond quotidien de tous les récits réunis (le plafond mensuel en euros reste celui de chaque fournisseur). */
    const val DAILY_CALLS = 30

    /** [dailyCalls] : appels par jour pour cette scène ; le total reste plafonné par [DAILY_CALLS]. */
    enum class Scene(val brief: String, val demanding: Boolean = false, val health: Boolean = false, val maxChars: Int = MAX_CHARS, val dailyCalls: Int = 4) {
        MORNING("la phrase d'ouverture du brief du matin, affichée en tête de l'écran Jour"),
        SESSION_REVIEW("la phrase qui résume une séance qui vient de se terminer, affichée en tête du bilan", dailyCalls = 6),
        /** Santé : Claude d'abord (D-28) et seulement avec le consentement Santé en ligne (vérifié par l'application). */
        HEALTH("la phrase de lecture en tête du brief Santé (sommeil, cœur, mouvement), qui relie les lignes entre elles sans rien diagnostiquer",
            demanding = true, health = true),
        /** Fil et revue de semaine : un court récit (deux ou trois phrases) de la semaine écoulée. */
        WEEK("le court récit de la semaine écoulée, en deux ou trois phrases, affiché en tête de la revue de semaine", demanding = true, maxChars = 400, dailyCalls = 3),
        /** Chapitres : le récit d'un mois ou d'une année, sur les chiffres et moments du chapitre. */
        /** Le Fil : le récit d'un jour, d'une semaine ou d'un mois passé, sur les faits affichés. */
        PERIOD("le récit d'une période passée du Fil (un jour, une semaine ou un mois), en une ou deux phrases, affiché au-dessus de ses faits", dailyCalls = 8),
        /** V1.1 : le résumé d'un programme personnalisé, en tête de la page d'une ambition. */
        PROGRAM("le résumé d'un programme d'entraînement personnalisé, en deux ou trois phrases : les objectifs, le point de départ et ce que les séances de la semaine vont travailler, sur un ton de coach", maxChars = 420, dailyCalls = 0), // téléphone seulement : aucun appel en ligne pour ce texte
        CHAPTER("le récit d'un chapitre (un mois ou une année) d'un journal d'entraînement, en deux ou trois phrases, affiché sous son titre", maxChars = 400, dailyCalls = 5),
    }

    /** Content classification also applies outside the dedicated HEALTH scene. */
    fun request(scene:Scene,facts:List<String>,lead:String,goals:List<Goal> = emptyList()) =
        NarrationRequestPrivacy.request(scene,facts,lead,goals)

    fun system(scene: Scene): String =
        "Tu écris ${scene.brief} d'une application d'entraînement. ${if (scene.maxChars > MAX_CHARS) "Deux ou trois phrases" else "Une ou deux phrases"}, ${scene.maxChars} caractères au plus, " +
            "en français, au tutoiement, chaleureuses et sobres. Tu ne dis que ce que disent les faits fournis : aucun autre chiffre, " +
            "aucune date ni durée inventée, aucun conseil médical, aucune consigne d'entraînement nouvelle. " +
            "Pas de liste, pas d'emoji, pas de guillemets, pas de question. Réponds seulement par la phrase."

    fun message(facts: List<String>, engineLead: String): String =
        "Faits (du moteur, à ne pas contredire) :\n" + facts.take(12).joinToString("\n") { "- ${it.take(300)}" } +
            "\n\nPhrase actuelle du moteur : $engineLead\n\nÉcris la nouvelle phrase."

    /** Une clé stable : même faits, même phrase ; on ne repaie pas un appel pour un brief inchangé. */
    fun key(scene: Scene, facts: List<String>, engineLead: String): String =
        scene.name + ":" + (facts + engineLead).joinToString("\u0001").hashCode().toUInt().toString(16)

    private val NUMBER = Regex("""\d+(?:[.,]\d+)?""")
    private val MEDICAL = Regex("""(?i)(maladie|syndrome|pathologi|surentra[iî]n|carence|infection|apn[ée]e du sommeil|arythmi|insomnie|d[ée]pression|anormal|inqui[ée]t)""")
    private val PRESCRIPTIVE = Regex("""(?i)\b(tu dois|il faut que tu|consulte|médecin|medecin|diagnostic|prends? \d)""")

    /** La phrase acceptée, nettoyée ; null si elle doit être écartée. */
    fun accept(raw: String, facts: List<String>, engineLead: String, scene: Scene = Scene.MORNING): String? {
        val text = raw.trim().trim('"', '«', '»', '“', '”', ' ').replace(Regex("""\s+"""), " ")
        if (text.isEmpty() || text.length > scene.maxChars) return null
        if (raw.trim().contains('\n') || text.contains('?') || text.startsWith("-") || text.startsWith("*")) return null
        if (PRESCRIPTIVE.containsMatchIn(text)) return null
        if (scene.health && MEDICAL.containsMatchIn(text)) return null
        val known = (facts + engineLead).flatMap { f -> NUMBER.findAll(f).map { norm(it.value) }.toList() }.toSet()
        if (NUMBER.findAll(text).any { norm(it.value) !in known }) return null
        return text
    }

    private fun norm(n: String) = n.replace(',', '.').trimStart('0').ifEmpty { "0" }
}
