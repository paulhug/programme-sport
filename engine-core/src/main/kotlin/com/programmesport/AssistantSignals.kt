package com.programmesport

import java.text.Normalizer
import java.util.Locale

/**
 * Ce qu'une demande réclame du moteur, lu par classes de mots et jamais par phrase de recette.
 *
 * ## Pourquoi des classes et pas des phrases
 *
 * La directive du cycle 0.42 l'interdit explicitement : « pas de moteur déterministe rempli de
 * cas particuliers — if texte == phrase de recette ». Chaque détecteur ci-dessous combine deux
 * familles de mots (un verbe de demande ET un objet, un marqueur de moment ET un mot de conseil),
 * de sorte qu'une formulation jamais vue mais construite des mêmes éléments est reconnue, et
 * qu'une phrase qui n'en a qu'un ne l'est pas. Les tests passent des dizaines de formulations
 * par scénario, écrites pour varier le vocabulaire et l'ordre, pas pour recopier la recette.
 *
 * ## Ce que ces détecteurs ne décident pas
 *
 * Ils ne décident d'aucune écriture : ils disent au planificateur de tour quel calcul demander
 * au moteur. Une mauvaise lecture coûte une réponse moins utile, jamais une donnée enregistrée
 * — les écritures passent toujours par la revue de la personne.
 */
object AssistantSignals {

    /** Minuscules, sans accents, apostrophes et ponctuation ramenées à des espaces. */
    fun flatten(text: String): String =
        Normalizer.normalize(text.lowercase(Locale.ROOT), Normalizer.Form.NFD)
            .replace(Regex("\\p{M}+"), "")
            .replace(Regex("[’'`´-]"), " ")
            .replace(Regex("[^a-z0-9:/%,.?!]+"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()

    private fun words(flat: String): List<String> = flat.split(Regex("[^a-z0-9]+")).filter { it.isNotEmpty() }

    private fun has(flat: String, regex: Regex) = regex.containsMatchIn(flat)

    // ------------------------------------------------------------------------------------------
    // Plan
    // ------------------------------------------------------------------------------------------

    private val PLAN_NOUN = Regex(
        "\\b(?:plan|plans|programme|programmes|planning|preparation|prepa|feuille de route|cycle d entrainement|" +
            "plan d entrainement|semaines? d entrainement|entrainements? pour)\\b",
    )
    private val REQUEST_VERB = Regex(
        "\\b(?:prepare|prepares|preparer|prepar|fais|faire|fait|construis|construire|propose|proposes|proposer|donne|donnes|" +
            "donner|cree|crees|creer|etablis|etablir|elabore|elaborer|monte|monter|ecris|ecrire|organise|organiser|" +
            "planifie|planifier|concocte|concocter|envoie|file|sors|sortir|besoin|veux|voudrais|aimerais|souhaite|" +
            "peux|pourrais|pourrait|faut|il me faut|quel|quelle|lance|lancer|genere|generer|redige|rediger|" +
            "montre|montrer|on part|on fait|on y va)\\b",
    )

    /** « Comment m'y prendre », « comment progresser » : demander la méthode, c'est demander le plan. */
    private val HOW_TO = Regex(
        "\\bcomment (?:je (?:peux |dois |pourrais )?)?(?:m y prendre|y arriver|y parvenir|l atteindre|me preparer|" +
            "m en rapprocher|m en approcher|m y preparer|" +
            "m entrainer|progresser|faire pour|m ameliorer|atteindre|reussir|tenir)\\b|" +
            "\\bque (?:dois je|faut il) faire pour\\b|\\bqu est ce qu il faut (?:faire )?pour\\b",
    )

    /** « Prépare-moi quelque chose pour atteindre ce chrono » : préparer POUR un but. */
    private val PREPARE_FOR = Regex("\\b(?:prepare|prepares|preparer|concocte|concoctes|construis|construire|organise)\\b.*\\bpour\\b")

    /** Ouvrir un écran n'est pas demander un plan : « ouvre mon programme » est une navigation. */
    private val OPEN_VERB = Regex("\\b(?:ouvre|ouvrir|ouvres|affiche|afficher|va sur|aller sur|accede|acceder)\\b")

    fun asksForPlan(text: String): Boolean {
        val flat = flatten(text)
        if (has(flat, OPEN_VERB)) return false
        if (has(flat, HOW_TO) || has(flat, PREPARE_FOR)) return true
        return has(flat, PLAN_NOUN) && (has(flat, REQUEST_VERB) || flat.trimEnd().endsWith("?") || words(flat).size <= 4)
    }

    // ------------------------------------------------------------------------------------------
    // Séance du jour
    // ------------------------------------------------------------------------------------------

    private val NOW = Regex(
        "\\b(?:aujourd hui|aujourdhui|auj|ce soir|ce matin|cet apres midi|ce midi|maintenant|tout a l heure|" +
            "today|la tout de suite|ce jour|demain|apres demain)\\b",
    )
    private val ADVICE = Regex(
        "\\b(?:conseille|conseilles|conseiller|conseil|conseils|recommande|recommandes|recommander|propose|proposes|" +
            "suggere|suggeres|fais|faire|prevu|prevue|programme|seance|seances|entrainement|entrainer|" +
            "entraine|sortie|bouger|quoi|travailler|courir|muscu)\\b",
    )
    private val WHAT_TO_DO = Regex(
        "\\b(?:je fais quoi|on fait quoi|qu est ce que je fais|qu est ce qu on fait|que dois je faire|" +
            "que je fasse|tu me conseilles quoi|qu est ce que tu me conseilles|que me conseilles tu|" +
            "que me proposes tu|qu est ce que tu me proposes|tu me proposes quoi|" +
            "quelle seance|quel entrainement|ma seance du jour|seance du jour|prochaine seance|" +
            "c est quoi (?:ma|la) seance|j ai quoi (?:au programme|a faire))\\b",
    )

    fun asksForToday(text: String): Boolean {
        val flat = flatten(text)
        if (has(flat, WHAT_TO_DO)) return true
        return has(flat, NOW) && has(flat, ADVICE)
    }

    /**
     * Le jour dont parle la question de séance : 0 pour aujourd'hui (et par défaut), 1 pour
     * « demain », 2 pour « après-demain ». « Et pour demain, je fais quoi ? » ne demande pas la
     * séance du jour.
     */
    fun dayOffset(text: String): Int {
        val flat = flatten(text)
        return when {
            has(flat, Regex("\\bapres demain\\b")) -> 2
            has(flat, Regex("\\bdemain\\b")) -> 1
            else -> 0
        }
    }

    // ------------------------------------------------------------------------------------------
    // Adaptation
    // ------------------------------------------------------------------------------------------

    private val ADAPT_VERB = Regex(
        "\\b(?:adapte|adaptes|adapter|adaptee|ajuste|ajustes|ajuster|modifie|modifies|modifier|allege|alleges|" +
            "alleger|change|changes|changer|remplace|remplaces|remplacer|raccourcis|raccourcir|simplifie|" +
            "simplifier|reduis|reduire|transforme|transformer|revois|revoir|amenage|amenager|module|moduler|" +
            "adoucis|adoucir)\\b",
    )
    private val LIGHTER = Regex(
        "\\b(?:plus (?:leger|legere|doux|douce|court|courte|cool|facile|calme|tranquille)|moins (?:dur|dure|intense|long|longue)|" +
            "version (?:light|legere|courte|allegee)|en douceur|y aller mollo|lever le pied|" +
            "trop (?:dur|dure|intense|long|longue|difficile|charge|chargee))\\b",
    )

    fun asksToAdapt(text: String): Boolean {
        val flat = flatten(text)
        return has(flat, ADAPT_VERB) || has(flat, LIGHTER)
    }

    // ------------------------------------------------------------------------------------------
    // Contraintes déclarées
    // ------------------------------------------------------------------------------------------

    private val FATIGUE = Regex(
        "\\b(?:fatigue|fatiguee|fatigues|creve|crevee|epuise|epuisee|lessive|lessivee|naze|vide|videe|a plat|cuit|cuite|" +
            "rince|rincee|ko|h s|hs|pas dormi|mal dormi|peu dormi|courbatures?|courbature|courbaturee?|sans energie|" +
            "pas en forme|pas la forme|pas top|a bout|claque|claquee|explose|exploses)\\b",
    )

    fun declaresFatigue(text: String): Boolean = has(flatten(text), FATIGUE)

    private val MINUTES = Regex("\\b(\\d{1,3})\\s*(?:min|mn|minutes?)\\b")
    private val LIMITED = Regex(
        "\\b(?:j ai|seulement|que|pas plus de|maximum|max|maxi|dispose de|juste|a peine|moins de)\\b",
    )

    /**
     * Le temps dont la personne dit disposer, en minutes, ou `null`.
     *
     * Seule une durée chiffrée dans une tournure de limite compte : « j'ai 30 minutes »,
     * « pas plus de 45 min ». « 40 minutes de footing » sans tournure de limite n'est pas une
     * contrainte, c'est un contenu. « Une demi-heure » et « une heure » sont lus en toutes lettres.
     */
    fun availableMinutes(text: String): Int? {
        val flat = flatten(text)
        if (!has(flat, LIMITED)) return null
        MINUTES.find(flat)?.let { return it.groupValues[1].toInt().takeIf { m -> m in 5..240 } }
        if (Regex("\\bdemi heure\\b").containsMatchIn(flat)) return 30
        if (Regex("\\b(?:une|1) heure\\b").containsMatchIn(flat)) return 60
        return null
    }

    // ------------------------------------------------------------------------------------------
    // Réponse à une proposition
    // ------------------------------------------------------------------------------------------

    private val YES = setOf(
        "oui", "ouais", "ouaip", "ok", "okay", "okey", "dac", "daccord", "go", "parfait", "super", "top", "yes", "yep",
        "carrement", "volontiers", "banco", "valide", "confirme", "certainement", "absolument", "exactement", "bien",
        "evidemment", "allez", "vas", "y", "d", "accord", "ca", "marche", "c", "est", "parti", "allons", "je", "s", "il",
        "te", "plait", "stp", "svp", "merci", "fais", "le", "la", "moi", "sur", "avec", "plaisir", "bonne", "idee",
    )
    private val YES_HEAD = Regex(
        "^(?:oui|ouais|ouaip|ok|okay|okey|d accord|dac|vas y|go|parfait|super|top|yes|yep|carrement|volontiers|banco|" +
            "valide|je confirme|confirme|ca marche|c est parti|allons y|allez|bonne idee|avec plaisir|bien sur|" +
            "fais le|fais la|evidemment|absolument|exactement)\\b",
    )
    private val NO_HEAD = Regex(
        "^(?:non|nan|pas maintenant|plus tard|laisse tomber|laisse|annule|non merci|pas besoin|stop|pas pour l instant|" +
            "pas aujourd hui|surtout pas|oublie)\\b",
    )

    /** Un accord bref : la personne accepte ce qui vient de lui être proposé, sans autre demande. */
    fun confirms(text: String): Boolean {
        val flat = flatten(text).trimEnd('.', '!', '?', ' ')
        val w = words(flat)
        if (w.isEmpty() || w.size > 8 || !has(flat, YES_HEAD)) return false
        return w.all { it in YES }
    }

    private val NO = setOf(
        "non", "nan", "merci", "pas", "maintenant", "plus", "tard", "laisse", "tomber", "annule", "besoin", "stop",
        "pour", "l", "instant", "aujourd", "hui", "surtout", "oublie", "ca", "c", "est", "bon", "ok", "ce", "n",
        "la", "le", "peine", "vraiment", "encore",
    )

    /** Un refus bref de la proposition précédente. « Non, je voulais dire 10 km » n'en est pas un. */
    fun declines(text: String): Boolean {
        val flat = flatten(text).trimEnd('.', '!', '?', ' ')
        val w = words(flat)
        return w.isNotEmpty() && w.size <= 8 && has(flat, NO_HEAD) && w.all { it in NO }
    }

    // ------------------------------------------------------------------------------------------
    // Conversation
    // ------------------------------------------------------------------------------------------

    private val THANKS = Regex("^(?:merci|merci beaucoup|merci bien|super merci|top merci|c est gentil|parfait merci|genial merci)\\b")

    fun thanks(text: String): Boolean {
        val flat = flatten(text)
        return words(flat).size <= 8 && has(flat, THANKS)
    }
}
