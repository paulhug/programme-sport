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

    /**
     * « Comment y arriver », « comment m'entraîner pour ça » : demander la méthode POUR UN BUT
     * DÉSIGNÉ, c'est demander le plan.
     *
     * Jusqu'à la 0.42, « comment progresser » et « comment m'améliorer » suffisaient : une
     * question de fond (« comment améliorer ma foulée ? ») devenait une demande de plan vers
     * l'objectif enregistré. La loi XI l'interdit — une question reçoit d'abord une explication.
     * Ne restent ici que les tournures qui renvoient à un objectif (« y », « l' », « ça », « cet
     * objectif », un chrono chiffré).
     */
    private val HOW_TO = Regex(
        "\\bcomment (?:je (?:peux |dois |pourrais )?)?(?:m y prendre|y arriver|y parvenir|l atteindre|" +
            "m en rapprocher|m en approcher|m y preparer|" +
            "(?:m entrainer|me preparer|progresser|faire) pour (?:ca|cela|cet objectif|ce chrono|ce temps|y arriver|l atteindre|le|la|mon objectif|ma course)|" +
            "atteindre (?:cet|mon|l|ce) (?:objectif|chrono|temps))\\b",
    )
    private val WHAT_FOR_GOAL = Regex("\\b(?:que (?:dois je|faut il) faire|qu est ce qu il faut (?:faire )?) pour\\b")
    private val GOAL_OBJECT = Regex("\\d|\\b(?:objectif|chrono|record|ca|cela|y arriver|sous les)\\b")

    /** « Prépare-moi quelque chose pour atteindre ce chrono » : préparer POUR un but. */
    private val PREPARE_FOR = Regex("\\b(?:prepare|prepares|preparer|concocte|concoctes|construis|construire|organise)\\b.*\\bpour\\b")

    /** Ouvrir un écran n'est pas demander un plan : « ouvre mon programme » est une navigation. */
    private val OPEN_VERB = Regex("\\b(?:ouvre|ouvrir|ouvres|affiche|afficher|va sur|aller sur|accede|acceder)\\b")

    fun asksForPlan(text: String): Boolean {
        val flat = flatten(text)
        if (has(flat, OPEN_VERB)) return false
        if (has(flat, HOW_TO) || has(flat, PREPARE_FOR)) return true
        if (has(flat, WHAT_FOR_GOAL) && has(flat, GOAL_OBJECT)) return true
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

    /** « a changé », « ont été modifiés » : un constat au passé, pas une demande d'adaptation. */
    private val PAST_AUXILIARY = Regex("\\b(?:a|as|ont|avait|avaient|est|sont|etait|ete|j ai|on a)\\s+(?:\\w+\\s+)?$")

    fun asksToAdapt(text: String): Boolean {
        val flat = flatten(text)
        fun negated(match:MatchResult):Boolean {
            val before=flat.substring(0,match.range.first)
            val after=flat.substring(match.range.last+1)
            return Regex("\\b(?:sans(?: pour autant)?|pas|jamais)\\s+$").containsMatchIn(before) ||
                Regex("\\b(?:ne|n)\\s+$").containsMatchIn(before) && Regex("^\\s+(?:pas|plus|jamais)\\b").containsMatchIn(after)
        }
        if (LIGHTER.findAll(flat).any { !negated(it) }) return true
        // Banc à sec du cycle 0.43 : « mon sommeil, il a changé ces derniers mois ? » devenait
        // « adapte ma séance ». Seul un verbe qui n'est pas un participe d'un temps composé compte.
        return ADAPT_VERB.findAll(flat).any { m -> !negated(m) && (m.value.endsWith("r") || !PAST_AUXILIARY.containsMatchIn(flat.substring(0, m.range.first))) }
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

    // ------------------------------------------------------------------------------------------
    // Converser sans agir (loi XI) : expliquer, analyser, justifier
    // ------------------------------------------------------------------------------------------

    /**
     * Une question de fond : comprendre, apprendre, comparer. « Comment améliorer ma foulée ? »,
     * « À quoi sert le gainage ? », « Quelle différence entre seuil et VMA ? ». Elle appelle une
     * explication, pas une écriture ni un plan.
     */
    private val EXPLAIN = Regex(
        "^(?:comment|pourquoi|c est quoi|qu est ce que|qu est ce qu|qu est ce qui|quel est|quelle est|quels sont|quelles sont|" +
            "quelle difference|a quoi (?:ca )?sert|ca sert a quoi|est ce que|est ce qu|explique|expliques|" +
            "est ce |tu peux m expliquer|peux tu m expliquer|tu pourrais m expliquer|je comprends pas|je ne comprends pas|" +
            "y a t il|faut il|vaut il mieux|il vaut mieux|quels? (?:exercices?|conseils?|moyens?)|" +
            "que penses tu|qu en penses tu|tu en penses quoi|parle moi|dis moi)\\b|" +
            "\\b(?:comment (?:ameliorer|travailler|corriger|developper|renforcer|gagner|eviter|savoir|fonctionne|marche)|" +
            "a quoi sert|ca sert a quoi|c est quoi|quelle difference|pourquoi (?:est ce|on|les|la|le|faut))\\b",
    )

    fun asksExplanation(text: String): Boolean = has(flatten(text), EXPLAIN)

    /**
     * La personne demande ce que SES données disent : « Et moi, tu en penses quoi ? »,
     * « Qu'est-ce que tu vois dans mes données ? », « Pourquoi mes séances sont moins bonnes
     * depuis deux semaines ? ». Le moteur doit alors chercher, comparer, et dire ce qui manque.
     */
    private val PERSONAL = Regex(
        "\\b(?:et moi|pour moi|dans mon cas|chez moi|mes donnees|mon historique|mes seances|mes sorties|mes courses|" +
            "mes stats|mes statistiques|mes chiffres|mes mesures|mes resultats|mes perfs|mes performances|mes charges|" +
            "mon niveau|ma progression|ou j en suis|je progresse|je stagne|je regresse|mon etat|ma forme|" +
            "ma foulee|ma cadence|ma technique|mon sommeil|ma recuperation|mon volume|mon allure|mes allures|mon rythme|" +
            "mon entrainement|mes entrainements|ma charge|mes charges|mon poids|ma vfc|ma fc|mes temps|mes chronos|ma forme)\\b",
    )
    /**
     * Un verbe qui demande de REGARDER les données. « Comment » et « pourquoi » n'en sont pas :
     * « comment améliorer ma foulée ? » est une question de fond, pas une demande d'analyse.
     */
    private val ANALYSE_VERB = Regex(
        "\\b(?:penses|pense|vois|remarques|constates|analyse|analyser|analyses|regarde|regardes|compare|comparer|" +
            "trouves|dirais|interpretes|evolue|evolution|tendance|depuis|moins bonnes?|moins bien|baisse|stagne|" +
            "progresse|regresse|en dis tu|t en dis|t en penses|d apres)\\b",
    )
    private val BARE_ME = Regex("^(?:et |mais )?(?:moi|pour moi|dans mon cas|chez moi)\\s*[?!.]*$")

    /**
     * Un ressenti de forme qui appelle un regard sur les données : « je me sens lourd », « j'ai
     * l'impression de stagner », « mes jambes sont lourdes depuis trois jours ».
     */
    private val FORM_FEELING = Regex(
        "\\b(?:je me sens|je suis|je me trouve|j ai les jambes|mes jambes sont|jambes)\\s+(?:\\w+\\s+)?(?:lourd|lourde|lourdes|vide|vides|a plat|sans energie|moins bien|moins en forme)\\b|" +
            "\\b(?:je stagne|impression de stagner|je regresse|impression de regresser|plus de jus|je n avance plus|je ne progresse plus)\\b",
    )

    fun asksPersonalAnalysis(text: String): Boolean {
        val flat = flatten(text)
        if (has(flat, BARE_ME) || has(flat, FORM_FEELING)) return true
        return has(flat, PERSONAL) && has(flat, ANALYSE_VERB)
    }

    /**
     * « As-tu accès à mes données ? », « quelles données vois-tu ? ». Ce n'est ni une demande
     * d'analyse ni une demande de programme : répondre sur les capacités réelles, brièvement.
     */
    private val DATA_ACCESS = Regex(
        "\\b(?:tu vois|est ce que tu vois|peux tu voir|vois tu)\\b.{0,60}" +
            "\\b(?:donnees|samsung|health|historique|journal|archives?)\\b|" +
            "\\b(?:as tu|tu as|est ce que tu as|est ce que tu peux|peux tu|tu peux|quelles? donnees|a quelles? donnees)\\b" +
            ".{0,60}\\b(?:acces|acceder|voir|vois|lire|lis|consulter|utiliser)\\b.{0,60}" +
            "\\b(?:donnees|samsung|health|historique|journal|archives?)\\b|" +
            "\\b(?:donnees|samsung health|health connect|historique|journal|archives?)\\b.{0,60}" +
            "\\b(?:acces|accessibles?|voir|vois|lire|lis|consulter)\\b",
    )

    fun asksDataAccess(text: String): Boolean = has(flatten(text), DATA_ACCESS)

    /** « Pourquoi tu me dis ça ? », « Sur quoi tu te bases ? » : justifier la réponse précédente. */
    private val WHY_YOU = Regex(
        "\\b(?:pourquoi (?:tu|me) (?:me )?(?:dis|conseilles|proposes|recommandes|penses|crois|parles|demandes|insistes)|" +
            "pourquoi tu (?:m as|m avais|as|avais) (?:dit|conseille|propose|recommande|parle)|" +
            "pourquoi (?:ca|cela|ce conseil|cette seance|cette proposition)|sur quoi tu te bases|tu te bases sur quoi|" +
            "d ou tu sors ca|d ou ca vient|qu est ce qui te fait dire|explique (?:moi )?ton raisonnement|" +
            "c est base sur quoi|tu dis ca pourquoi|justifie)\\b",
    )

    fun asksWhy(text: String): Boolean = has(flatten(text), WHY_YOU)

    /**
     * Une exclusion explicite du tour : « peu importe la distance », « je m'en fiche du 10 km »,
     * « en général », « pas pour mon objectif ». Elle DOMINE un objectif enregistré (loi XI,
     * hiérarchie de pertinence) : l'objectif reste connu, il n'est pas le sujet.
     */
    private val EXCLUDES_GOAL = Regex(
        "\\b(?:peu importe (?:la distance|l objectif|le chrono|la course|la discipline)|" +
            "(?:je m en fiche|je m en fous|on s en fiche|oublie|laisse de cote|mets de cote|laisse tomber|pas pour) " +
            "(?:du |de |le |la |l |mon |ma |ton |cet |ce |les )?(?:\\d+\\s*km|objectif|chrono|course|plan|programme|10 ?km|semi|marathon)|" +
            "independamment (?:de|du|des)|quelle que soit la distance|quelle que soit la course|" +
            "en general|de maniere generale|d une maniere generale|globalement|en dehors de (?:mon |l )?objectif|" +
            "rien a voir avec (?:mon |l |le |la )?(?:objectif|course|\\d+\\s*km|plan))\\b",
    )

    fun excludesGoal(text: String): Boolean = has(flatten(text), EXCLUDES_GOAL)

    /** Le message ramène-t-il explicitement un objectif de course (distance chiffrée, chrono, objectif) ? */
    private val GOAL_TALK = Regex("\\b(?:\\d+\\s*(?:km|k)|objectif|chrono|semi|marathon|plan|programme|course de)\\b")

    fun mentionsGoal(text: String): Boolean = has(flatten(text), GOAL_TALK) && !excludesGoal(text)

    /**
     * Une reprise annoncée : « je retourne à la salle aujourd'hui », « je reprends après trois
     * mois d'arrêt », « je m'y remets ». Elle change l'interprétation de l'historique : ni départ
     * de zéro, ni reprise au dernier palier.
     */
    private val RETURN = Regex(
        "\\b(?:je (?:retourne|retournerai|reviens|retourne) (?:a la salle|a la muscu|a l entrainement|courir|au sport|m entrainer)|" +
            "je (?:reprends|reprend|vais reprendre|recommence|vais recommencer|m y remets|me remets|redemarre)|" +
            "reprise (?:apres|de la|du sport|de l entrainement|de la muscu|de la course)|" +
            "apres (?:une |un |\\d+ |plusieurs |quelques )?(?:longue )?(?:pause|arret|coupure|interruption|blessure|mois sans|semaines sans)|" +
            "ca fait (?:longtemps|des mois|\\d+ mois|plusieurs mois|des semaines) (?:que je n ai pas|sans)|" +
            "premiere seance depuis|retour a la salle|retour en salle)\\b",
    )

    fun announcesReturn(text: String): Boolean = has(flatten(text), RETURN)

    /**
     * L'effort ressenti d'une série qu'on vient de faire, sur l'échelle RPE (1 à 10) : « RPE 5 »,
     * « très facile », « RIR 2 » (→ RPE 8 par la relation du moteur, [EffortScale]). `null` si le
     * message n'en dit rien. Lu seulement quand un recalibrage est en cours.
     */
    fun reportedEffort(text: String): Double? {
        val flat = flatten(text)
        Regex("\\brpe\\s*(?:de |a |=|:)?\\s*(\\d{1,2}(?:[.,]5)?)\\b").find(flat)?.let { m ->
            return m.groupValues[1].replace(',', '.').toDouble().takeIf { it in 1.0..10.0 }
        }
        Regex("\\brir\\s*(?:de |a |=|:)?\\s*(\\d)\\b").find(flat)?.let { m ->
            return EffortScale.rpeFromRir(m.groupValues[1].toInt())
        }
        Regex("\\b(?:il me restait|il m en restait|il m en reste|j en avais encore|j en ai encore|encore) (\\d)(?: (?:rep|reps|repetitions?|en reserve|sous le pied))?\\b").find(flat)?.let { m ->
            return EffortScale.rpeFromRir(m.groupValues[1].toInt())
        }
        return when {
            has(flat, Regex("\\b(?:a bloc|au max|maximum|impossible de faire une de plus|echec|pas pu finir|rate)\\b")) -> 10.0
            has(flat, Regex("\\b(?:tres dur|tres dure|tres difficile|super dur|tres lourd|tres lourde|limite)\\b")) -> 9.0
            has(flat, Regex("\\b(?:tres facile|super facile|trop facile|tres leger|tres legere|rien du tout|facile facile)\\b")) -> 4.0
            has(flat, Regex("\\b(?:dur|dure|difficile|lourd|lourde|costaud)\\b")) -> 8.0
            has(flat, Regex("\\b(?:moyen|moyenne|correct|correcte|ca va|ca allait|ca passait|gerable|ok)\\b")) -> 7.0
            has(flat, Regex("\\b(?:facile|leger|legere|tranquille|easy)\\b")) -> 5.0
            else -> null
        }
    }

    /** Une douleur ou une technique dégradée annoncée PENDANT la série : le recalibrage s'arrête. */
    fun reportsSetProblem(text: String): Boolean = has(flatten(text),
        Regex("\\b(?:mal|douleur|douloureux|douloureuse|pince|tire|gene|craque|technique (?:degradee|moyenne|pas propre)|" +
            "pas propre|j ai triche|dos rond|tordu)\\b"))

    /**
     * Le message parle-t-il de sport, de corps ou d'entraînement ? « Quelle est la capitale de
     * l'Irlande ? » n'en parle pas : elle reçoit une réponse simple, sans consigne sportive ni
     * rappel d'objectif.
     */
    private val SPORT = Regex(
        "\\b(?:course|courir|cours|coureurs?|running|footing|foulee|cadence|allure|chrono|km|marathon|semi|trail|piste|" +
            "fractionne|seuil|vma|endurance|vitesse|sprint|muscu|musculation|force|charges?|kg|series?|repetitions?|rpe|rir|" +
            "squat|developpe|traction|pompes?|gainage|abdos?|mobilite|souplesse|etirements?|echauffement|recuperation|recup|" +
            "sommeil|fatigue|surentrainement|entrainement|entrainer|seance|seances|exercices?|sport|sportif|velo|natation|nager|" +
            "muscles?|musculaire|tendons?|articulations?|coeur|cote|cotes|genou|cheville|hanche|epaule|dos|mollets?|ischios|quadriceps|fessiers|" +
            "blessure|douleur|cardio|frequence cardiaque|vfc|hrv|vo2|lactate|aerobie|anaerobie|proteines?|nutrition|hydratation|" +
            "poids|posture|technique|progresser|progression|performance|perfs?|record|objectif|plan|programme)\\b",
    )

    fun aboutSport(text: String): Boolean = has(flatten(text), SPORT)

    /**
     * « Intègre-le dans mon programme », « ajoute ça à mes séances » : modifier durablement le
     * programme avec ce dont on vient de parler. Une écriture — à ne jamais simuler en prose.
     */
    private val INTEGRATE = Regex(
        "\\b(?:integre|integres|integrer|ajoute|ajoutes|ajouter|inclus|inclure|incorpore|incorporer|mets|mettre|rajoute|rajouter)\\b" +
            ".{0,40}\\b(?:programme|plan|planning|seances|entrainements|routine|semaine)\\b",
    )

    fun asksToIntegrate(text: String): Boolean = has(flatten(text), INTEGRATE)

    /**
     * Une question sur le PASSÉ de la personne : « est-ce que j'ai déjà eu mal au genou ? »,
     * « combien de km j'ai couru en juin ? », « mon sommeil a-t-il changé ces derniers mois ? ».
     * Elle appelle une recherche dans le journal, jamais une écriture : avant le cycle 0.43, la
     * première était lue comme une NOUVELLE douleur à enregistrer.
     */
    private val QUESTION = Regex("\\?\\s*$|^(?:est ce que|est ce qu|combien|quand|quel|quelle|quels|quelles|ai je|avais je|ou en|comment a)\\b")
    private val PAST = Regex(
        "\\b(?:deja|jamais eu|j ai eu|ai je eu|j avais|avais je|est ce que j ai|l an dernier|l annee derniere|le mois dernier|" +
            "la semaine derniere|ces derniers mois|ces dernieres semaines|depuis le debut|il y a \\d+ (?:mois|semaines|ans)|" +
            "en (?:janvier|fevrier|mars|avril|mai|juin|juillet|aout|septembre|octobre|novembre|decembre)|la derniere fois|" +
            "quand (?:est ce que )?j ai|mon meilleur|mon record|ma meilleure|" +
            "a change|ont change|a evolue|ont evolue|a baisse|a augmente|j ai couru|j ai fait|j ai souleve)\\b",
    )

    fun asksHistory(text: String): Boolean {
        val flat = flatten(text)
        return has(flat, QUESTION) && has(flat, PAST)
    }

    /** « Compare mon volume de cet été avec le printemps » : une comparaison demandée. */
    fun asksToCompare(text: String): Boolean = has(flatten(text), Regex("\\b(?:compare|comparer|compares|comparaison|par rapport a|versus|vs|difference entre)\\b"))
}

