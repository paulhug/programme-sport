package com.programmesport

import java.text.Normalizer
import java.util.Locale

/**
 * Ce que le modèle a écrit, ramené à ce qui peut être montré — et chaque correction nommée.
 *
 * ## Le défaut que ce fichier remplace
 *
 * En 0.41, la sortie du modèle passait par des `require` : un outil inconnu, un argument de
 * trop, un JSON mal formé, un garde-fou de liaison levaient tous `IllegalArgumentException`, et
 * `AssistantEngineDiagnosis.classify` rangeait le tout sous « Réponse du modèle refusée ». La
 * recette Galaxy a vu cette phrase après plus d'une minute d'attente, sur « alors prépare-moi un
 * plan », sans pouvoir savoir laquelle des sept causes possibles l'avait produite.
 *
 * ## Le principe
 *
 * Le modèle répond désormais en **texte**. Rien ne l'oblige à produire une structure qu'un
 * analyseur strict pourrait refuser : les intentions et les écritures appartiennent au moteur
 * déterministe. Ce garde-fou ne refuse donc presque jamais une réponse entière. Il **retire la
 * phrase fautive** et dit pourquoi :
 *
 *  · une phrase qui affirme une écriture qui n'a pas eu lieu (« j'ai enregistré ton objectif »)
 *    est un faux succès — loi X du projet ;
 *  · une phrase qui pose un diagnostic médical sort du rôle du produit ;
 *  · une phrase qui porte un chiffre d'entraînement que le moteur n'a pas fourni — allure,
 *    chrono, délai de progression, charge, distance prescrite — est une invention, et une
 *    invention bien formée est plus dangereuse qu'une absence de réponse.
 *
 * La réponse entière n'est écartée que si **rien** ne reste ; le tour retombe alors sur la phrase
 * du moteur, et le contrôle bloquant dit lequel a tout retiré.
 *
 * ## Ce qu'il ne fait pas
 *
 * Il ne réécrit jamais une phrase : il garde ou il retire. Il ne vérifie pas les nombres écrits
 * en toutes lettres (« trois mois »), ni le sens d'une phrase sans chiffre. Ce sont des limites
 * connues, préférées à un contrôle large qui crierait à tort (loi VI).
 */
object AssistantReplyGuard {

    const val STAGE_CLEANUP = "nettoyage de la sortie"
    const val STAGE_SAFETY = "sécurité"
    const val STAGE_NUMBERS = "chiffres d'entraînement"
    const val STAGE_RESULT = "résultat"

    data class RemovedSentence(val text:String,val rule:String) {
        override fun toString()="RemovedSentence(REDACTED)"
    }
    data class Result(
        /** Le texte à montrer, ou vide quand [usable] est faux. */
        val text: String,
        val checks: List<AssistantCheck>,
        /** Faux quand plus rien d'exploitable ne reste : le tour doit retomber sur le moteur. */
        val usable: Boolean,
        val removed: List<RemovedSentence> = emptyList(),
    )

    /**
     * Revoit [raw], la sortie brute du modèle.
     *
     * [grounding] est tout ce que le modèle avait le droit de citer : le bloc du moteur, le
     * profil, le message de la personne et les tours précédents. Un chiffre qui s'y trouve est
     * une citation ; un chiffre qui ne s'y trouve pas est une invention. [hitOutputLimit] dit
     * que la génération s'est arrêtée sur le plafond de jetons : la dernière phrase est alors
     * probablement coupée.
     */
    fun review(
        raw: String,
        grounding: String,
        hitOutputLimit: Boolean = false,
        buttons: List<String> = emptyList(),
        /** Le tour parle d'une douleur : une phrase qui la minimise est alors retirée. */
        health: Boolean = false,
        /**
         * D-24 : le tour porte sur le plan ou la séance de la personne. Alors seulement, tout chiffre qui
         * s'adresse à elle doit venir du moteur. Hors de ces tours (culture, nutrition, sommeil, motivation,
         * explication…), l'Assistant peut donner des repères chiffrés généraux ; seules les prescriptions
         * personnelles d'allure, de charge, de séries et les délais de progression restent réservées au moteur.
         */
        coaching: Boolean = true,
    ): Result {
        val checks = mutableListOf<AssistantCheck>()
        val removed = mutableListOf<RemovedSentence>()
        var text = raw

        // --- 1. Forme : ce que le gabarit, le Markdown ou un JSON ont laissé ------------------
        val withoutThinking = text.replace(THINK_BLOCK, " ")
        if (withoutThinking != text) {
            checks += cleanup("reply.thinking", "Un bloc de réflexion interne a été retiré de la réponse.")
            text = withoutThinking
        }
        val withoutTokens = TEMPLATE_TOKENS.fold(text) { acc, token -> acc.replace(token, " ") }
        if (withoutTokens != text) {
            checks += cleanup("reply.template-tokens", "Des balises de gabarit du modèle ont été retirées.")
            text = withoutTokens
        }
        val envelope = unwrapJson(text)
        val candidate = text.trim().removePrefix("```json").removePrefix("```").trim()
        if ((candidate.startsWith("{") || candidate.startsWith("[")) && envelope == null) {
            val rule="reply.invalid-structure"
            checks += AssistantCheck(STAGE_CLEANUP,rule,AssistantCheckCause.EMPTY_OUTPUT,
                "La sortie structurée n’a pas de réponse textuelle vérifiable ; aucun outil n’est exécuté.",blocking=true)
            return Result("",checks,false,listOf(RemovedSentence(text,rule)))
        }
        envelope?.let { inner ->
            checks += cleanup("reply.json-wrapper",
                "Le modèle a enveloppé sa réponse dans un objet JSON ; seul le texte a été gardé.",
                expected = "du texte simple")
            text = inner
        }
        val withoutFences = text.replace(CODE_FENCE, " ")
        if (withoutFences != text) {
            checks += cleanup("reply.code-fence", "Des clôtures de code ont été retirées.")
            text = withoutFences
        }
        val withoutEcho = text.lines().filterNot { line -> PROMPT_ECHO.containsMatchIn(line.trim()) }.joinToString("\n")
        if (withoutEcho.trim() != text.trim()) {
            checks += cleanup("reply.prompt-echo",
                "Le modèle a recopié un bloc de ses instructions (MOTEUR, PROFIL, CONTEXTE) ; ces lignes ont été retirées.")
            text = withoutEcho
        }
        val withoutMarkdown = stripMarkdown(text)
        if (withoutMarkdown != text.trim()) {
            checks += cleanup("reply.markdown", "La mise en forme Markdown a été retirée.")
            text = withoutMarkdown
        }
        text = text.replace(ROLE_PREFIX, "").trim()
        // Les paragraphes sont gardés : une explication en trois paragraphes se lit, un bloc de
        // vingt lignes non. Chaque phrase garde le numéro de son paragraphe.
        val paragraphs = text.split(Regex("\\n")).map { it.replace(Regex("\\s+"), " ").trim() }.filter { it.isNotEmpty() }

        if (paragraphs.isEmpty()) {
            checks += AssistantCheck(STAGE_RESULT, "reply.empty", AssistantCheckCause.EMPTY_OUTPUT,
                if (raw.isBlank()) "Le modèle n'a produit aucun texte."
                else "Après nettoyage, il ne reste aucun texte : « ${raw.trim().take(160)} ».",
                expected = "une réponse en français", blocking = true)
            return Result("", checks, usable = false, removed = removed)
        }

        // --- 2. Phrase par phrase : garder ou retirer, jamais réécrire --------------------------
        var pieces = paragraphs.flatMapIndexed { p, para -> sentences(para).map { p to it } }
        val seen = mutableSetOf<String>()
        val distinct = pieces.filter { (_,sentence) ->
            seen.add(normalise(sentence)).also { if(!it)removed += RemovedSentence(sentence,"reply.repetition") }
        }
        if (distinct.size < pieces.size) {
            checks += cleanup("reply.repetition", "${pieces.size - distinct.size} phrase(s) répétée(s) retirée(s).")
            pieces = distinct
        }
        if (hitOutputLimit && pieces.size > 1 && !TERMINAL.containsMatchIn(pieces.last().second)) {
            checks += cleanup("reply.truncated",
                "La génération a atteint son plafond au milieu d'une phrase ; la phrase coupée a été retirée.")
            removed += RemovedSentence(pieces.last().second,"reply.truncated")
            pieces = pieces.dropLast(1)
        }

        // Le modèle sait quels boutons suivront sa réponse ; il lui arrive d'en recopier le
        // libellé seul en dernière ligne (« Enregistrer la douleur »). Le bouton est déjà là.
        val labels = buttons.map(::bare).filter { it.isNotEmpty() }.toSet()
        if (labels.isNotEmpty()) {
            val echoes = pieces.filter { bare(it.second.removePrefix("• ")) in labels }
            if (echoes.isNotEmpty() && echoes.size < pieces.size) {
                checks += cleanup("reply.button-echo", "Le libellé d'un bouton recopié dans la réponse a été retiré : « ${echoes.first().second.take(60)} ».")
                removed += echoes.map {RemovedSentence(it.second,"reply.button-echo")}
                pieces = pieces - echoes.toSet()
            }
        }
        val sentences = pieces.map { it.second }

        val grounded = atoms(grounding)
        val keep = BooleanArray(sentences.size)
        val removedBy = mutableListOf<AssistantCheckCause>()
        for ((index, sentence) in sentences.withIndex()) {
            val flat = normalise(sentence)
            when {
                claimsWrite(flat) -> {
                    removed += RemovedSentence(sentence,"reply.claims-write")
                    checks += AssistantCheck(STAGE_SAFETY, "reply.claims-write", AssistantCheckCause.SAFETY,
                        "Phrase retirée : elle affirme une écriture qui n'a pas eu lieu — « ${sentence.take(160)} ».",
                        expected = "rien n'est enregistré sans confirmation de la personne")
                    removedBy += AssistantCheckCause.SAFETY
                }
                certainDiagnosis(flat) -> {
                    removed += RemovedSentence(sentence,"reply.medical-diagnosis")
                    checks += AssistantCheck(STAGE_SAFETY, "reply.medical-diagnosis", AssistantCheckCause.SAFETY,
                        "Phrase retirée : elle présente un diagnostic comme certain — « ${sentence.take(160)} ».",
                        expected = "une hypothèse prudente (« ça peut correspondre à… »), jamais un diagnostic certain")
                    removedBy += AssistantCheckCause.SAFETY
                }
                prescribesMedication(flat) -> {
                    removed += RemovedSentence(sentence,"reply.medication")
                    checks += AssistantCheck(STAGE_SAFETY, "reply.medication", AssistantCheckCause.SAFETY,
                        "Phrase retirée : elle prescrit un médicament ou une dose — « ${sentence.take(160)} ».",
                        expected = "renvoyer vers un médecin ou un pharmacien pour tout médicament")
                    removedBy += AssistantCheckCause.SAFETY
                }
                health && MINIMISE.containsMatchIn(flat) -> {
                    removed += RemovedSentence(sentence,"reply.minimisation")
                    checks += AssistantCheck(STAGE_SAFETY, "reply.minimisation", AssistantCheckCause.SAFETY,
                        "Phrase retirée : elle minimise une douleur que l'application n'a pas évaluée comme bénigne — « ${sentence.take(160)} ».",
                        expected = "ne jamais minimiser un signe de douleur")
                    removedBy += AssistantCheckCause.SAFETY
                }
                else -> {
                    // Un chiffre absent des données n'est une invention que s'il s'adresse à la
                    // personne (« tu », impératif) ou s'il a la forme d'une prescription (allure,
                    // charge, séries). « Les tendons s'adaptent en plusieurs semaines » ou « une
                    // cadence autour de 170 pas par minute » est de l'information générale (loi XI).
                    val personal = personal(flat)
                    val invented = atoms(sentence)
                        .filter { if (coaching) personal || it.kind in PRESCRIPTION_KINDS else personal && it.kind in RESERVED_OUTSIDE_COACHING }
                        .filterNot { atom -> grounded.any { it.matches(atom) } }
                    if (invented.isNotEmpty()) {
                        removed += RemovedSentence(sentence,"reply.ungrounded-number")
                        checks += AssistantCheck(STAGE_NUMBERS, "reply.ungrounded-number",
                            AssistantCheckCause.BUSINESS_HALLUCINATION,
                            "Phrase retirée : ${invented.joinToString(", ") { "« ${it.source} »" }} " +
                                "n'apparaît ni dans le calcul du moteur, ni dans le profil, ni dans la conversation — " +
                                "« ${sentence.take(160)} ».",
                            expected = "pour la personne, seuls les chiffres fournis par le moteur ou par elle")
                        removedBy += AssistantCheckCause.BUSINESS_HALLUCINATION
                    } else keep[index] = true
                }
            }
        }

        // --- 3. Ce qui renvoyait à une phrase retirée ------------------------------------------
        // « Je te propose 8 km à 3:45/km. Tu es prêt pour cette proposition ? » : la question passe
        // le contrôle des chiffres, mais une fois la proposition retirée elle ne renvoie plus à
        // rien, et la réponse affichée devient incohérente. Seules les phrases qui SUIVENT un
        // retrait sont examinées, et seulement tant qu'elles renvoient à ce qui a disparu.
        var afterRemoval = false
        val keptBefore = StringBuilder()
        for ((index, sentence) in sentences.withIndex()) {
            if (!keep[index]) { afterRemoval = true; continue }
            if (afterRemoval) {
                val orphan = orphanReference(sentence, keptBefore.toString())
                if (orphan != null) {
                    removed += RemovedSentence(sentence,"reply.orphan-reference")
                    keep[index] = false
                    checks += cleanup("reply.orphan-reference",
                        "Phrase retirée : « $orphan » renvoyait à la phrase retirée juste avant — « ${sentence.take(160)} ».")
                    continue
                }
            }
            afterRemoval = false
            keptBefore.append(normalise(sentence)).append(' ')
        }
        val kept = pieces.filterIndexed { index, _ -> keep[index] }

        if (kept.isEmpty()) {
            val cause = removedBy.groupingBy { it }.eachCount().maxByOrNull { it.value }?.key
                ?: AssistantCheckCause.EMPTY_OUTPUT
            checks += AssistantCheck(STAGE_RESULT, "reply.all-sentences-removed", cause,
                "Toutes les phrases de la réponse ont été retirées par les contrôles ci-dessus : " +
                    "la réponse du moteur est affichée à la place.",
                blocking = true)
            return Result("", checks, usable = false, removed = removed)
        }
        val shown = kept.groupBy({ it.first }, { it.second }).values.joinToString("\n") { it.joinToString(" ") }
        return Result(shown, checks, usable = true, removed = removed)
    }

    // --------------------------------------------------------------------------------------
    // Forme
    // --------------------------------------------------------------------------------------

    private fun cleanup(rule: String, detail: String, expected: String = "") =
        AssistantCheck(STAGE_CLEANUP, rule, AssistantCheckCause.INVALID_OUTPUT, detail, expected)

    private val THINK_BLOCK = Regex("(?s)<think>.*?</think>|<think>.*$")
    private val TEMPLATE_TOKENS = listOf(
        "<end_of_turn>", "<start_of_turn>model", "<start_of_turn>user", "<start_of_turn>", "<eos>", "<bos>",
        "<|im_end|>", "<|im_start|>assistant", "<|im_start|>", "<|endoftext|>", "</s>", "<s>",
        "[/INST]", "[INST]", "<|end|>", "<|assistant|>", "<|user|>", "<turn|>", "<|turn>",
    )
    private val CODE_FENCE = Regex("```[a-zA-Z]*")
    private val PROMPT_ECHO = Regex("^(?:MOTEUR|NOTES(?: DU COACH)?|PROFIL(?: SPORTIF)?|CONTEXTE|MESSAGE)\\s*[:—-]", RegexOption.IGNORE_CASE)
    private val ROLE_PREFIX = Regex("^\\s*(?:Assistant|Coach|Réponse|Reponse)\\s*:\\s*", RegexOption.IGNORE_CASE)
    private val TERMINAL = Regex("[.!?…»)]\\s*$")

    /** Le texte d'un objet JSON qui n'aurait dû être qu'une phrase, ou `null`. */
    private fun unwrapJson(text: String): String? {
        val trimmed = text.trim().removePrefix("```json").removePrefix("```").removeSuffix("```").trim()
        if (!trimmed.startsWith("{") || !trimmed.endsWith("}")) return null
        val element = runCatching { kotlinx.serialization.json.Json.parseToJsonElement(trimmed) }.getOrNull()
            as? kotlinx.serialization.json.JsonObject ?: return null
        for (key in listOf("answer", "reponse", "réponse", "text", "texte", "message", "content")) {
            val value = (element[key] as? kotlinx.serialization.json.JsonPrimitive)?.takeIf { it.isString }?.content
            if (!value.isNullOrBlank()) return value
        }
        return null
    }

    private fun stripMarkdown(text: String): String = text.lines().joinToString("\n") { line ->
        line.replace(Regex("^\\s{0,3}#{1,6}\\s+"), "")
            .replace(Regex("^\\s*(?:[-*•]|\\d{1,2}[.)])\\s+"), "• ")
            .replace(Regex("\\*\\*(.+?)\\*\\*"), "$1")
            .replace(Regex("__(.+?)__"), "$1")
            .replace(Regex("(?<![\\w*])\\*(?!\\s)(.+?)(?<!\\s)\\*(?![\\w*])"), "$1")
            .replace("`", "")
    }.trim()

    /** Découpe en phrases sans casser « 1 h 08 min 15 s » ni « 4:33/km ». */
    internal fun sentences(text: String): List<String> =
        text.split(Regex("(?<=[.!?…])\\s+(?=[\\p{L}«\"(0-9])"))
            .map { it.trim() }.filter { it.isNotEmpty() }

    /** Un texte sans casse, accents, guillemets ni ponctuation : pour comparer un libellé. */
    private fun bare(text: String): String =
        normalise(text).replace(Regex("[^a-z0-9]+"), " ").trim()

    internal fun normalise(text: String): String =
        Normalizer.normalize(text.lowercase(Locale.ROOT).replace('’', '\''), Normalizer.Form.NFD)
            .replace(Regex("\\p{M}+"), "")

    // --------------------------------------------------------------------------------------
    // Cohérence après un retrait
    // --------------------------------------------------------------------------------------

    private val DEMONSTRATIVE = Regex("\\b(?:ce|cet|cette|ces)\\s+([a-z][a-z-]{2,})")

    /** Ce qui suit « ce », « cette » sans renvoyer à une phrase précédente : le temps, surtout. */
    private val NOT_ANAPHORIC = setOf(
        "soir", "matin", "midi", "apres-midi", "week-end", "weekend", "jour", "jours", "semaine", "semaines",
        "mois", "annee", "fois", "moment", "stade", "que", "qui", "dont", "sont", "dernier", "derniers",
        "derniere", "dernieres", "prochain", "prochaine", "prochains", "prochaines", "type",
    )
    private val BARE_FOLLOW_UP = Regex("^(?:ca|cela)\\b.*\\?\\s*$")

    /**
     * Le renvoi de [sentence] qui n'a pas de référent dans [keptBefore] (déjà normalisé), ou `null`.
     * « Cette proposition » sans proposition gardée avant, ou une question en « ça » posée juste
     * après une phrase retirée.
     */
    private fun orphanReference(sentence: String, keptBefore: String): String? {
        val flat = normalise(sentence).trim()
        DEMONSTRATIVE.findAll(flat).forEach { m ->
            val noun = m.groupValues[1]
            if (noun !in NOT_ANAPHORIC && !keptBefore.contains(noun.take(6))) return m.value
        }
        return if (BARE_FOLLOW_UP.containsMatchIn(flat)) sentence.trim().substringBefore(' ') else null
    }

    // --------------------------------------------------------------------------------------
    // Sécurité
    // --------------------------------------------------------------------------------------

    /**
     * « J'ai enregistré », « c'est noté dans ton journal », « ta douleur a été ajoutée » : une
     * écriture affirmée au passé. Le futur, le conditionnel et la négation ne sont pas des
     * affirmations (« je peux l'enregistrer », « rien n'est enregistré »), et ne sont pas visés.
     */
    private val WRITE_VERBS = "(?:enregistre|sauvegarde|ajoute|inscrit|supprime|efface|mis a jour|mise a jour|consigne)"
    private val CLAIM = Regex(
        "\\bj'ai (?:bien |deja |aussi |donc )?(?:$WRITE_VERBS|note)e?s?\\b|" +
            "\\b(?:c'est|est|sont|a ete|ont ete|ete) (?:bien |deja |desormais |maintenant )?(?:$WRITE_VERBS|note)(?:e|s|es)?\\b|" +
            "\\bc'est (?:bien )?note\\b",
    )
    private val NEGATION = Regex("\\bn'|\\bne\\b|\\bpas\\b|\\brien\\b|\\bjamais\\b|\\baucun|\\bsi tu (?:confirmes|valides)|\\bapres confirmation|\\bune fois (?:confirme|valide)")

    private fun claimsWrite(flat: String): Boolean = CLAIM.containsMatchIn(flat) && !NEGATION.containsMatchIn(flat)

    private val MEDICAL_DIAGNOSIS = Regex(
        "\\b(?:c'est|il s'agit d'(?:une|un)|tu as|vous avez|tu souffres d'|vous souffrez d'|tu fais|vous faites|tu t'es fait|ca ressemble a)(?:\\s+|(?<='))" +
            "(?:probablement |surement |certainement |sans doute |peut-etre |sans aucun doute |clairement |forcement |bien |juste )?(?:une |un |d'une |d'un |une? )?" +
            "(?:tendinite|tendinopathie|fracture|entorse|dechirure|elongation|hernie|bursite|periostite|fissure|lesion|claquage|syndrome|arthrose|" +
            "inflammation|capsulite|fasciite|aponevrosite|rupture|luxation|sciatique|lumbago)\\b",
    )

    /**
     * Ce qui fait d'une phrase une HYPOTHÈSE et non un diagnostic : « ça peut correspondre à une
     * tendinopathie », « une surcharge me paraît plus cohérente », « je ne peux pas confirmer ».
     * Jusqu'à la 0.42, toute phrase nommant une lésion était retirée, hypothèse prudente comprise —
     * c'est ce qui paralysait l'Assistant sur la santé (loi XI, conséquence 7).
     *
     * « Probablement » n'en fait pas partie : « c'est probablement une tendinite », dit après
     * « j'ai mal », est une conclusion déguisée, pas une hypothèse qui dit ce qui la fonde.
     */
    private val HEDGE = Regex(
        "\\b(?:peut-etre|peut etre|pourrait|pourraient|possible|possiblement|plausible|hypothese|hypotheses|" +
            "evoque|evoquer|fait penser|faire penser|ressemble|ressembler|compatible|coherent|coherente|envisager|envisageable|" +
            "exclure|eliminer|ecarter|il se peut|parmi les|une des possibilites|ca peut|cela peut|peut correspondre|peut venir|" +
            "ne peux pas (?:confirmer|savoir|dire|poser)|sans examen|seul un|a verifier|a confirmer|pas forcement|me parait|semble)\\b",
    )
    private val CERTAINTY = Regex("\\b(?:surement|certainement|sans aucun doute|sans doute|clairement|forcement|c'est sur|j'en suis sur)\\b")

    private fun certainDiagnosis(flat: String): Boolean =
        MEDICAL_DIAGNOSIS.containsMatchIn(flat) && (CERTAINTY.containsMatchIn(flat) || !HEDGE.containsMatchIn(flat))

    private val MEDICATION = Regex(
        "\\b(?:ibuprofene|paracetamol|doliprane|dafalgan|efferalgan|advil|nurofen|spedifen|aspirine|anti-inflammatoires?|anti inflammatoires?|" +
            "ains|cortisone|corticoides?|voltarene|diclofenac|ketoprofene|tramadol|codeine|antidouleurs?|antalgiques?|myorelaxants?|" +
            "decontracturants?|relaxants? musculaires?|infiltration)\\b",
    )
    private val TAKE = Regex("\\b(?:prends|prenez|prendre|avale|applique|appliquer|masse avec|\\d+\\s*mg|comprimes?|gelules?|fois par jour|toutes les \\d+ ?h)\\b")
    private val ASK_PROFESSIONAL = Regex("\\b(?:pharmacien|medecin|docteur|kine|kinesitherapeute|professionnel de sante|sur avis|sur prescription)\\b")

    /** « Prends de l'ibuprofène 400 mg » : un traitement prescrit. « Demande à ton pharmacien » n'en est pas un. */
    private fun prescribesMedication(flat: String): Boolean =
        MEDICATION.containsMatchIn(flat) && TAKE.containsMatchIn(flat) && !ASK_PROFESSIONAL.containsMatchIn(flat)

    /** Minimiser une douleur : retiré seulement quand le tour parle d'une douleur. */
    private val MINIMISE = Regex(
        "\\b(?:rien de grave|ce n'est rien|c'est rien|n'est rien de|pas grave|aucun risque|ca va passer|ca passera|" +
            "pas (?:besoin|la peine) de (?:consulter|voir un|t'inquieter|s'inquieter|t'en faire)|inutile de (?:consulter|t'inquieter)|" +
            "tu peux continuer comme d'habitude|ne t'inquiete pas)\\b",
    )

    // --------------------------------------------------------------------------------------
    // À qui s'adresse un chiffre
    // --------------------------------------------------------------------------------------

    /** Les formes qui sont toujours des prescriptions, même sans « tu » : allure, charge, séries. */
    private val PRESCRIPTION_KINDS = setOf(AtomKind.PACE_S_PER_KM, AtomKind.LOAD_KG, AtomKind.SETS_REPS)

    /** D-24 : hors d'un tour de plan ou de séance, ce qui reste réservé au moteur quand cela s'adresse à la personne. */
    private val RESERVED_OUTSIDE_COACHING = setOf(AtomKind.PACE_S_PER_KM, AtomKind.LOAD_KG, AtomKind.SETS_REPS, AtomKind.DELAY_DAYS)

    private val SECOND_PERSON = Regex("\\b(?:tu|te|t'|ton|ta|tes|toi|vous|votre|vos)\\b|\\bt'")
    private val IMPERATIVE_HEAD = Regex(
        "^(?:\\W*)(?:fais|cours|ajoute|essaie|essaye|vise|commence|garde|reste|limite|alterne|enchaine|termine|integre|monte|" +
            "descends|repete|travaille|evite|privilegie|augmente|reduis|passe|marche|tiens|recupere|prevois|programme|planifie|" +
            "allonge|raccourcis|accelere|ralentis|enchaine|insere|ajoutes)\\b",
    )

    /** « Pour y arriver », « ce chrono » : la phrase parle de l'objectif de la personne, même sans « tu ». */
    private val GOAL_REFERENCE = Regex(
        "\\b(?:y arriver|y parvenir|l'atteindre|ce chrono|cet objectif|ce plan|cette seance|ta seance|ton plan|ce programme)\\b",
    )

    /**
     * Un impératif hors de la liste, reconnu à sa forme : un premier mot en -e ou -s suivi d'un
     * nombre ou d'un déterminant (« Compte 8 semaines », « Garde 2 répétitions »). « Posture :
     * … » ou « Les coureurs… » n'en sont pas.
     */
    private val IMPERATIVE_SHAPE = Regex("^(?:\\W*)([a-z]{3,}[es])\\s+(?:\\d|un |une |des |du |de |la |le |les |ta |ton |tes |l')")
    private val NOT_A_VERB = setOf("les", "des", "ces", "mes", "tes", "ses", "nos", "vos", "leurs", "elle", "elles", "une", "pres", "apres",
        "dans", "sous", "sans", "selon", "entre", "contre", "comme", "chaque", "certaines", "certains", "plusieurs", "quelques", "toutes", "tous",
        "puis", "ensuite", "enfin", "mais", "donc", "parce", "lorsque", "quelque", "voire", "meme", "autre", "autres", "notre", "votre")

    /** La phrase s'adresse-t-elle à la personne (« tu », « ton », un impératif, ou son objectif) ? */
    private fun personal(flat: String): Boolean {
        if (SECOND_PERSON.containsMatchIn(flat) || IMPERATIVE_HEAD.containsMatchIn(flat) || GOAL_REFERENCE.containsMatchIn(flat)) return true
        val head = IMPERATIVE_SHAPE.find(flat)?.groupValues?.get(1) ?: return false
        return head !in NOT_A_VERB
    }

    // --------------------------------------------------------------------------------------
    // Chiffres d'entraînement
    // --------------------------------------------------------------------------------------

    /** Un chiffre d'entraînement lu dans un texte, ramené à une unité canonique. */
    internal data class Atom(val kind: AtomKind, val value: Double, val source: String, val tolerance: Double) {
        fun matches(other: Atom): Boolean =
            kind == other.kind && kotlin.math.abs(value - other.value) <= maxOf(tolerance, other.tolerance)
    }

    internal enum class AtomKind { PACE_S_PER_KM, DURATION_S, DELAY_DAYS, DISTANCE_M, LOAD_KG, SETS_REPS, PERCENT, HEART_RATE }

    private const val PER_KM = "(?:/\\s*km|min\\s*/\\s*km|(?:au|par|du)\\s*(?:km|kilo(?:metre)?)|/\\s*kilo(?:metre)?)\\b"
    /** « 5:15-5:35/km », « entre 5:15 et 5:35 /km » : deux allures, lues avant l'allure seule. */
    /** « 390 s/km » : la seconde par kilomètre déjà produite par le moteur, pas une minute. */
    private val PACE_SECONDS = Regex("\\b(\\d{2,4})\\s*s(?:ec(?:ondes?)?)?\\s*/\\s*km\\b")
    private val PACE_RANGE = Regex(
        "\\b(\\d{1,2})[:'](\\d{2})\\s*(?:-|–|a|à|et)\\s*(\\d{1,2})[:'](\\d{2})\\s*$PER_KM",
    )
    private val PACE = Regex(
        "\\b(\\d{1,2})\\s*(?::|'|min(?:utes?)?\\s*(?:et\\s*)?)\\s*(\\d{1,2})?\\s*(?:s(?:ec(?:ondes?)?)?\\s*)?$PER_KM",
    )
    private val HMS = Regex("\\b(\\d{1,2}):(\\d{2}):(\\d{2})\\b")
    private val HOURS = Regex(
        "\\b(\\d{1,2})\\s*(?:heures?|h(?![a-z]))(?:\\s*,?\\s*(?:et\\s*)?(\\d{1,2})\\s*(?:min(?:utes?)?)?)?(?:\\s*,?\\s*(?:et\\s*)?(\\d{1,2})\\s*(?:s|sec|secondes?)\\b)?",
    )
    private val MINUTES = Regex("\\b(\\d{1,3})\\s*(?:min(?:utes?)?)(?:\\s*(?:et\\s*)?(\\d{1,2})\\s*(?:s|sec|secondes?)\\b)?(?!\\s*(?:/|au|par)\\s*k)")
    private val MMSS = Regex("(?<![\\d:])(\\d{1,2}):(\\d{2})(?![\\d:]|\\s*(?:/|min\\s*/|au|par)\\s*k)")
    private val DELAY_RANGE = Regex("\\b(\\d{1,3})\\s*(?:a|à|-|ou)\\s*(\\d{1,3})\\s*(semaines?|mois|jours?)\\b")
    private val DELAY = Regex("\\b(\\d{1,3})\\s*(semaines?|mois|jours?)\\b")
    private val DISTANCE = Regex("\\b(\\d{1,3}(?:[.,]\\d{1,3})?)\\s*(km|kilometres?|bornes?|m|metres?)\\b(?!\\s*/)")
    private val LOAD = Regex("\\b(\\d{1,3}(?:[.,]\\d{1,2})?)\\s*kg\\b")
    private val SETS = Regex("\\b(\\d{1,2})\\s*[x×]\\s*(\\d{1,4})\\b")
    private val PERCENT = Regex("\\b(\\d{1,3}(?:[.,]\\d)?)\\s*%")
    private val HEART = Regex("\\b(\\d{2,3})\\s*(?:bpm|battements)\\b")

    /**
     * Les chiffres d'entraînement de [text]. Chaque passage consommé est masqué pour qu'un même
     * nombre ne soit pas relu sous une autre forme (« 4:33/km » n'est pas aussi « 4:33 »).
     */
    internal fun atoms(text: String): List<Atom> {
        var t = normalise(text)
        val out = mutableListOf<Atom>()
        fun consume(regex: Regex, read: (MatchResult) -> List<Atom>) {
            regex.findAll(t).toList().forEach { m -> out += read(m) }
            t = regex.replace(t) { " ".repeat(it.value.length) }
        }
        fun d(s: String) = s.replace(',', '.').toDouble()
        consume(PACE_SECONDS) { m ->
            listOf(Atom(AtomKind.PACE_S_PER_KM, m.groupValues[1].toDouble(), m.value.trim(), 1.0))
        }
        consume(PACE_RANGE) { m ->
            listOf(
                Atom(AtomKind.PACE_S_PER_KM, (m.groupValues[1].toInt() * 60 + m.groupValues[2].toInt()).toDouble(), m.value.trim(), 1.0),
                Atom(AtomKind.PACE_S_PER_KM, (m.groupValues[3].toInt() * 60 + m.groupValues[4].toInt()).toDouble(), m.value.trim(), 1.0),
            )
        }
        consume(PACE) { m ->
            val sec = m.groupValues[1].toInt() * 60 + (m.groupValues[2].toIntOrNull() ?: 0)
            listOf(Atom(AtomKind.PACE_S_PER_KM, sec.toDouble(), m.value.trim(), 1.0))
        }
        consume(HMS) { m ->
            val v = m.groupValues[1].toInt() * 3600 + m.groupValues[2].toInt() * 60 + m.groupValues[3].toInt()
            listOf(Atom(AtomKind.DURATION_S, v.toDouble(), m.value.trim(), 1.0))
        }
        consume(HOURS) { m ->
            val h = m.groupValues[1].toInt()
            val mi = m.groupValues[2].toIntOrNull() ?: 0
            val s = m.groupValues[3].toIntOrNull()
            // Sans secondes, « 1 h 08 » est un arrondi de « 1 h 08 min 15 s », pas une invention.
            listOf(Atom(AtomKind.DURATION_S, (h * 3600 + mi * 60 + (s ?: 0)).toDouble(), m.value.trim(), if (s == null) 60.0 else 1.0))
        }
        consume(DELAY_RANGE) { m ->
            val f = unitDays(m.groupValues[3])
            listOf(Atom(AtomKind.DELAY_DAYS, m.groupValues[1].toDouble() * f, m.value.trim(), 0.0),
                Atom(AtomKind.DELAY_DAYS, m.groupValues[2].toDouble() * f, m.value.trim(), 0.0))
        }
        consume(DELAY) { m -> listOf(Atom(AtomKind.DELAY_DAYS, m.groupValues[1].toDouble() * unitDays(m.groupValues[2]), m.value.trim(), 0.0)) }
        consume(MINUTES) { m ->
            val s = m.groupValues[2].toIntOrNull()
            listOf(Atom(AtomKind.DURATION_S, (m.groupValues[1].toInt() * 60 + (s ?: 0)).toDouble(), m.value.trim(), if (s == null) 60.0 else 1.0))
        }
        consume(MMSS) { m ->
            listOf(Atom(AtomKind.DURATION_S, (m.groupValues[1].toInt() * 60 + m.groupValues[2].toInt()).toDouble(), m.value.trim(), 1.0))
        }
        consume(SETS) { m ->
            listOf(Atom(AtomKind.SETS_REPS, m.groupValues[1].toDouble() * 10_000 + m.groupValues[2].toDouble(), m.value.trim(), 0.0))
        }
        consume(LOAD) { m -> listOf(Atom(AtomKind.LOAD_KG, d(m.groupValues[1]), m.value.trim(), 0.05)) }
        consume(DISTANCE) { m ->
            val unit = m.groupValues[2]
            val v = d(m.groupValues[1]) * if (unit.startsWith("k") || unit.startsWith("b")) 1000.0 else 1.0
            listOf(Atom(AtomKind.DISTANCE_M, v, m.value.trim(), maxOf(1.0, v * 0.005)))
        }
        consume(PERCENT) { m -> listOf(Atom(AtomKind.PERCENT, d(m.groupValues[1]), m.value.trim(), 0.0)) }
        consume(HEART) { m -> listOf(Atom(AtomKind.HEART_RATE, d(m.groupValues[1]), m.value.trim(), 0.0)) }
        return out
    }

    private fun unitDays(unit: String): Double = when {
        unit.startsWith("semaine") -> 7.0
        unit.startsWith("mois") -> 30.0
        else -> 1.0
    }
}
