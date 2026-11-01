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

    enum class Scene(val brief: String) {
        MORNING("la phrase d'ouverture du brief du matin, affichée en tête de l'écran Jour"),
        SESSION_REVIEW("la phrase qui résume une séance qui vient de se terminer, affichée en tête du bilan"),
    }

    fun system(scene: Scene): String =
        "Tu écris ${scene.brief} d'une application d'entraînement. Une ou deux phrases, ${MAX_CHARS} caractères au plus, " +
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
    private val PRESCRIPTIVE = Regex("""(?i)\b(tu dois|il faut que tu|consulte|médecin|medecin|diagnostic|prends? \d)""")

    /** La phrase acceptée, nettoyée ; null si elle doit être écartée. */
    fun accept(raw: String, facts: List<String>, engineLead: String): String? {
        val text = raw.trim().trim('"', '«', '»', '“', '”', ' ').replace(Regex("""\s+"""), " ")
        if (text.isEmpty() || text.length > MAX_CHARS) return null
        if (raw.trim().contains('\n') || text.contains('?') || text.startsWith("-") || text.startsWith("*")) return null
        if (PRESCRIPTIVE.containsMatchIn(text)) return null
        val known = (facts + engineLead).flatMap { f -> NUMBER.findAll(f).map { norm(it.value) }.toList() }.toSet()
        if (NUMBER.findAll(text).any { norm(it.value) !in known }) return null
        return text
    }

    private fun norm(n: String) = n.replace(',', '.').trimStart('0').ifEmpty { "0" }
}
