package com.programmesport

/**
 * Reads every constrained body zone out of one sentence, and whether the person still wants to
 * train despite them.
 *
 * The 0.37 recette set out what the local model is for and what the deterministic engine is for,
 * with one example: *« J'ai mal à la hanche et à l'épaule gauche mais j'aimerais quand même
 * m'entraîner aujourd'hui. »* — the model understands the constraints, the engine builds or
 * adapts, the model explains.
 *
 * Run against that exact sentence, the parser in place produced **one** pain report (`hanche`)
 * and nothing else: its rule required each zone to carry its own `douleur`/`mal` keyword, so a
 * coordinated second zone was silently dropped, and the request to train anyway was not
 * represented at all. Half-heard constraints are worse than none — the engine would have
 * adapted around the hip and programmed the shoulder.
 *
 * This module therefore reads the whole enumeration, and it matters beyond the model being
 * unavailable today: the deterministic engine is the source of business truth either way, so
 * what it hears is what will be acted on.
 */
data class PainMention(
    val zone: String,
    val side: String,
    val intensity: Int? = null,
)

data class PainStatement(
    val mentions: List<PainMention>,
    /** The person wants a session anyway — an adaptation request, not a reason to refuse. */
    val wantsToTrainAnyway: Boolean,
    /** Today specifically, as opposed to an unspecified future session. */
    val sameDay: Boolean,
)

object PainPhrases {

    private val TRIGGER = Regex(
        "\\b(?:douleurs?|blessures?|mal|gene|genes|tendinite|courbatures?|contracture|elongation|entorse)\\b",
        RegexOption.IGNORE_CASE,
    )

    /** Words that end the enumeration: what follows is no longer a list of painful zones. */
    private val STOP = Regex(
        "\\b(?:mais|cependant|pourtant|neanmoins|toutefois|par\\s+contre|donc|alors)\\b",
        RegexOption.IGNORE_CASE,
    )

    /** Un verbe de douleur qui SUIT la zone. Sans « pas » ni « plus » : « ne me fait plus mal » n'en est pas un. */
    private val ZONE_FIRST = Regex(
        "\\b(?:me\\s+|m\\s+)?(?:fait|font|faisait|faisaient)\\s+(?:un\\s+peu\\s+|tres\\s+|trop\\s+|encore\\s+|toujours\\s+|vraiment\\s+|souvent\\s+)?" +
            "(?:mal|souffrir)\\b|\\b(?:est|sont|reste|restent)\\s+(?:un\\s+peu\\s+|tres\\s+|encore\\s+|toujours\\s+)?douloureu(?:x|se|ses)\\b|" +
            "\\b(?:me|qui)\\s+(?:lance|lancent|tire|tirent|gene|genent|elance|elancent)\\b|\\bqui\\s+(?:fait|font)\\s+mal\\b",
        RegexOption.IGNORE_CASE,
    )

    private val SIDE = Regex("\\b(gauche|droite|droit|bilateral|les\\s+deux)\\b", RegexOption.IGNORE_CASE)

    private val INTENSITY = Regex("(10|[0-9])\\s*/\\s*10")

    /** Negation or hypothetical: the previous parser already refused these, and so does this one. */
    private val NEGATION = setOf(
        "pas", "plus", "sans", "aucune", "aucun", "jamais", "si", "ancienne", "ancien", "historique", "avant",
    )

    private val WANTS_TO_TRAIN = Regex(
        "\\b(?:m\\s*entrainer|entrainement|seance|faire\\s+du\\s+sport|bouger|courir|nager|pedaler|" +
            "travailler|m\\s*entrainner)\\b",
        RegexOption.IGNORE_CASE,
    )

    /**
     * Ce qui oppose l'envie de s'entraîner à la contrainte.
     *
     * « … mais je veux m'entraîner » en faisait partie sans être reconnu : la phrase même que la
     * batterie du cycle 0.42 impose (« J'ai encore mal à la hanche gauche et à l'épaule gauche
     * mais je veux m'entraîner ») ne produisait donc AUCUNE demande d'adaptation — seulement deux
     * douleurs. Le « mais » suivi d'une volonté est l'opposition la plus courante en français.
     */
    private val ANYWAY = Regex(
        "\\b(?:quand\\s+meme|malgre|tout\\s+de\\s+meme|quand\\s+m\\s*eme|meme\\s+si|adapter|adaptee?|allege|" +
            "alleger|autre\\s+chose|mais\\s+(?:je\\s+|j\\s*)?(?:veux|voudrais|aimerais|souhaite|compte|vais|tiens|dois|" +
            "peux|ai\\s+envie|aimerai|veut))\\b",
        RegexOption.IGNORE_CASE,
    )

    private val SAME_DAY = Regex("\\b(?:aujourd\\s*hui|ce\\s+matin|cet\\s+apres[\\s-]?midi|ce\\s+soir|maintenant)\\b",
        RegexOption.IGNORE_CASE)

    private fun flatten(text: String): String =
        java.text.Normalizer.normalize(text, java.text.Normalizer.Form.NFD)
            .replace(Regex("\\p{M}+"), "")
            .replace('’', ' ')
            .replace('\'', ' ')

    private fun canonicalSide(raw: String?): String = when (raw?.lowercase()?.trim()) {
        "gauche" -> "gauche"
        "droite", "droit" -> "droit"
        "bilateral", "les deux" -> "bilateral"
        else -> "unknown"
    }

    /**
     * Zone names as people write them, mapped onto the canonical zones of [BodyLocation].
     * Only a canonical zone is ever emitted: that is what stops "quand même m'entraîner" from
     * being read as a body part once the enumeration is split on "et".
     */
    private val SYNONYMS = mapOf(
        "epaules" to "epaule", "epaule" to "epaule",
        "genoux" to "genou", "genou" to "genou",
        "chevilles" to "cheville", "cheville" to "cheville", "pied" to "cheville", "pieds" to "cheville",
        "hanches" to "hanche", "hanche" to "hanche", "bassin" to "hanche",
        "cuisses" to "cuisse", "cuisse" to "cuisse", "quadriceps" to "cuisse",
        "mollets" to "mollet", "mollet" to "mollet",
        "dos" to "dos", "lombaires" to "dos", "reins" to "dos",
        "nuque" to "nuque", "cou" to "nuque", "cervicales" to "nuque",
        "coude" to "coude", "coudes" to "coude",
        "poignet" to "poignet", "poignets" to "poignet", "main" to "poignet", "mains" to "poignet",
        "bras" to "bras",
        "avantbras" to "avant_bras",
        "tibia" to "tibia", "tibias" to "tibia",
        "ischios" to "ischios", "ischio" to "ischios",
        "adducteurs" to "adducteurs",
        "fessiers" to "fessiers", "fessier" to "fessiers",
        "thorax" to "thorax", "pectoraux" to "thorax",
        "abdos" to "abdos", "abdominaux" to "abdos", "ventre" to "abdos",
    )

    private fun canonicalZone(word: String): String? {
        val key = word.lowercase().trim()
        SYNONYMS[key]?.let { return it }
        return key.takeIf { it in BodyLocation.zones }
    }

    /**
     * The canonical zone behind a free-form word — accents, plural and article included — or
     * `null` when it names no zone this application knows.
     *
     * Exposed because the model's `report_pain` tool call goes through the same vocabulary. A
     * zone the body map does not know is written but never found again: the silhouette, the
     * adjacency table and the labels are all keyed on [BodyLocation.zones]. So the vocabulary
     * stays owned by this deterministic layer, and the model cannot introduce a zone into the
     * journal by spelling one differently.
     */
    /**
     * Ce message emploie-t-il un vocabulaire de douleur ?
     *
     * Sert à distinguer un signalement de ce qui n'en est pas un. Mesuré le 2 octobre 2026 en
     * exécutant réellement un modèle : sur « Adapte ma séance », il émettait un `report_pain`
     * recopiant la douleur déjà présente dans le profil envoyé en contexte — à chaque tour. Le
     * contexte est une donnée, pas un nouveau signalement, et redéclarer une douleur connue
     * encombrerait le journal d'entrées que personne n'a dites.
     */
    fun mentionsPain(text: String): Boolean = TRIGGER.containsMatchIn(flatten(text))

    /**
     * Cette zone est-elle nommée dans ce message ?
     *
     * Complète [mentionsPain] : une personne qui signale une douleur nomme la partie du corps.
     * Les deux conditions réunies évitent de jeter un signalement réel — « mal au tendon
     * d'Achille » passe par « mal », « mon genou me tire » passe par « genou » — tout en
     * refusant un signalement que rien dans le message ne soutient.
     */
    fun namesZone(text: String, zone: String): Boolean {
        val flat = flatten(text)
        if (zone.isBlank()) return false
        if (flat.contains(flatten(zone))) return true
        // Les synonymes comptent : le modele peut rendre la zone canonique quand la personne a
        // employe un autre mot.
        return SYNONYMS.entries.any { (mot, canonique) ->
            canonique == zone && flat.contains(flatten(mot))
        }
    }

    fun zoneOf(raw: String): String? {
        val flat = flatten(raw).lowercase().trim()
        // Une cle canonique telle quelle d'abord : `avant_bras` et `other` ne survivent pas a
        // une decoupe en mots, et ce sont pourtant les deux valeurs que l'interface elle-meme
        // produit.
        if (flat in BodyLocation.zones) return flat
        flat.replace(Regex("[\\s-]+"), "_").takeIf { it in BodyLocation.zones }?.let { return it }
        return MemoryQuery.tokens(flat).firstNotNullOfOrNull { canonicalZone(it) }
    }

    fun parse(text: String): PainStatement {
        val flat = flatten(text)
        val intensity = INTENSITY.find(flat)?.groupValues?.get(1)?.toIntOrNull()
        val mentions = linkedMapOf<Pair<String, String>, PainMention>()

        TRIGGER.findAll(flat).forEach { trigger ->
            // Everything before the trigger, within the same clause, decides whether this is a
            // real complaint or a denial/recollection — same rule the previous parser applied.
            // The clause must also stop at a contrastive conjunction, or the denial in
            // "Pas mal au genou mais douleur à l'épaule" would swallow the complaint that
            // follows it — which it did, until this line.
            val preceding = flat.substring(0, trigger.range.first)
                .substringAfterLast('.').substringAfterLast(';').substringAfterLast(',')
            val before = STOP.findAll(preceding).lastOrNull()
                ?.let { preceding.substring(it.range.last + 1) } ?: preceding
            if (MemoryQuery.tokens(before).any { it in NEGATION }) return@forEach

            val rest = flat.substring(trigger.range.last + 1)
            val segment = STOP.find(rest)?.let { rest.substring(0, it.range.first) } ?: rest
            val clause = segment.substringBefore('.').substringBefore(';')

            // The enumeration: "à la hanche et à l'épaule gauche", "au genou, à la cheville".
            clause.split(Regex("\\bet\\b|\\bainsi que\\b|\\bpuis\\b|,")).forEach { part ->
                val side = canonicalSide(SIDE.find(part)?.groupValues?.get(1))
                val zone = MemoryQuery.tokens(part).firstNotNullOfOrNull { canonicalZone(it) } ?: return@forEach
                mentions.putIfAbsent(zone to side, PainMention(zone, side, intensity))
            }
        }

        // La zone AVANT la douleur : « ma cheville me fait mal », « mon genou droit me tire », « le dos
        // est douloureux ». Jusqu'à la 0.42 seul l'ordre « mal à la cheville » était lu ; écrit dans
        // l'autre sens, la même douleur n'existait pas (trouvé par la batterie de la loi XI).
        ZONE_FIRST.findAll(flat).forEach { verb ->
            val preceding = flat.substring(0, verb.range.first)
                .substringAfterLast('.').substringAfterLast(';').substringAfterLast(',')
            val clause = STOP.findAll(preceding).lastOrNull()?.let { preceding.substring(it.range.last + 1) } ?: preceding
            if (MemoryQuery.tokens(clause).any { it in NEGATION }) return@forEach
            val zone = MemoryQuery.tokens(clause).lastOrNull { canonicalZone(it) != null }?.let(::canonicalZone) ?: return@forEach
            val side = canonicalSide(SIDE.find(clause)?.groupValues?.get(1))
            mentions.putIfAbsent(zone to side, PainMention(zone, side, intensity))
        }

        val wantsTraining = WANTS_TO_TRAIN.containsMatchIn(flat)
        return PainStatement(
            mentions = mentions.values.toList(),
            // "I want to train" only counts as training *anyway* when it is set against the
            // constraint: an unqualified wish, with no pain reported, is an ordinary request.
            wantsToTrainAnyway = wantsTraining && mentions.isNotEmpty() && ANYWAY.containsMatchIn(flat),
            sameDay = SAME_DAY.containsMatchIn(flat),
        )
    }
}
