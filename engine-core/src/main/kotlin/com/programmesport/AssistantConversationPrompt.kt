package com.programmesport

/**
 * Ce qui part réellement au modèle, dans une conversation PERSISTANTE.
 *
 * ## Le défaut que cette forme corrige
 *
 * En 0.41, chaque message ouvrait une conversation neuve du moteur d'inférence : les instructions
 * (1 600 à 5 000 caractères), le profil, quatre tours précédents et le message étaient préremplis
 * à CHAQUE tour. Sur le processeur d'un téléphone, ce préremplissage coûte l'essentiel du temps
 * — c'est la plus grande part de la minute mesurée sur Galaxy avec Ministral 3B.
 *
 * Désormais :
 *
 *  · la **préface** — instructions stables et profil sportif — est préremplie UNE fois, à
 *    l'ouverture de l'Assistant, pendant que la personne écrit ;
 *  · chaque **tour** n'envoie que le message et, quand le moteur a calculé quelque chose, un
 *    bloc « MOTEUR » de quelques lignes ;
 *  · l'**historique** n'est rejoué que lorsque la conversation du moteur doit être reconstruite
 *    (processus relancé, profil modifié, fenêtre pleine) — et il l'est alors pour que « alors »
 *    garde son référent après une fermeture de l'application.
 */
object AssistantConversationPrompt {

    /** Ce que le profil peut occuper dans la préface. Au-delà, AthleteContext retire ce qui sert le moins. */
    const val PROFILE_CHARACTERS = 1600

    /** Tours rejoués quand la conversation du moteur est reconstruite. */
    const val REPLAYED_TURNS = 4

    /** La question qui fait entrer toutes les familles du profil dans la préface. */
    private const val BROAD_QUESTION =
        "séance aujourd'hui objectifs course allure force charge douleur récupération sommeil mesures poids"

    /**
     * [instructions] vient de `ContentPack.assistantChatInstructions()` : le moteur ne dépend pas
     * du module de contenu, l'appelant les lui passe.
     */
    fun preface(instructions: String, sources: AthleteSources, now: Long, zone: java.time.ZoneId): String {
        val profile = runCatching { AthleteContext.compose(BROAD_QUESTION, sources, PROFILE_CHARACTERS, now, zone) }
            .getOrDefault("")
        return if (profile.isBlank()) "$instructions\n\nPROFIL SPORTIF : aucune donnée enregistrée pour l'instant."
        else "$instructions\n\n$profile"
    }

    /** Le message d'un tour : la phrase de la personne, puis le calcul du moteur s'il y en a un. */
    fun turn(text: String, plan: AssistantTurnPlan): String =
        if (plan.facts.isEmpty()) text.trim()
        else text.trim() + "\n\nMOTEUR :\n" + plan.facts.joinToString("\n") { "- $it" }

    /** Les échanges rejoués à la reconstruction, du plus ancien au plus récent. */
    fun replay(previous: List<AssistantTurn>): List<Pair<String, String>> =
        previous.takeLast(REPLAYED_TURNS)
            .filter { it.answer.isNotBlank() }
            .map { turn ->
                val facts = turn.engineFacts
                val user = if (facts.isEmpty()) turn.userText else turn.userText + "\n\nMOTEUR :\n" + facts.joinToString("\n") { "- $it" }
                user to turn.answer
            }

    /**
     * Tout ce que le modèle avait le droit de citer pour CE tour : le profil, les messages de la
     * personne et les calculs du moteur de la conversation, y compris celui du tour en cours.
     * C'est la référence du contrôle des chiffres ([AssistantReplyGuard]).
     */
    fun grounding(preface: String, previous: List<AssistantTurn>, text: String, plan: AssistantTurnPlan): String =
        buildString {
            appendLine(preface)
            previous.takeLast(12).forEach { turn ->
                appendLine(turn.userText)
                turn.engineFacts.forEach(::appendLine)
            }
            appendLine(text)
            plan.facts.forEach(::appendLine)
        }

    /** Empreinte stable de la préface : une préface changée exige une nouvelle conversation du moteur. */
    fun key(conversation: String, preface: String): String {
        val digest = java.security.MessageDigest.getInstance("SHA-256").digest(preface.toByteArray(Charsets.UTF_8))
        return conversation + ":" + digest.take(8).joinToString("") { "%02x".format(it) }
    }
}
