package com.programmesport.editorial

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * Une entrée de la bibliothèque éditoriale : citation réelle, réplique d'œuvre, verset, proverbe,
 * phrase originale ou dialogue fictif. La provenance est **toujours** explicite : on ne présente
 * jamais une phrase inventée comme une vraie citation, ni une attribution douteuse comme certaine.
 *
 * Format de stockage : JSONL (une entrée par ligne, clés courtes), en fichiers découpés par thème ;
 * prévu pour 10 000+ entrées sans tout désérialiser au démarrage (voir [EditorialCorpus]).
 */
@Serializable
data class EditorialEntry(
    /** Identifiant stable (historique et favoris s'y réfèrent : ne jamais le réattribuer). */
    val id: String,
    /** Texte affiché, en français. */
    @SerialName("t") val textFr: String,
    /** Texte original quand il n'est pas en français. */
    @SerialName("o") val original: String? = null,
    /** Langue de l'original (`fr`, `en`, `la`, `grc`, `he`, `ja`…). */
    @SerialName("l") val lang: String = "fr",
    @SerialName("k") val kind: EntryKind,
    @SerialName("r") val reliability: Reliability,
    /** Personne qui l'a dite ou écrite (auteur réel, acteur d'un discours) ; null pour un proverbe. */
    @SerialName("a") val author: String? = null,
    /** Personnage qui la prononce dans une œuvre de fiction. */
    @SerialName("c") val character: String? = null,
    @SerialName("w") val work: Work? = null,
    /** Univers de rattachement (Batman, Star Wars, Bible, stoïcisme…) : recherche et anti-répétition. */
    @SerialName("u") val universe: String? = null,
    @SerialName("cat") val categories: List<Category>,
    @SerialName("tone") val tones: List<Tone>,
    @SerialName("tag") val tags: List<String> = emptyList(),
    /** Qui a traduit le texte affiché (traduction du domaine public, ou traduction Programme Sport). */
    @SerialName("tr") val translation: String? = null,
    /** Référence précise : livre et chapitre, verset, épisode, scène, discours. */
    @SerialName("src") val source: String? = null,
    /** Contexte court : situation de la scène (œuvre protégée) ou du texte (domaine public). */
    @SerialName("ctx") val contextFr: String? = null,
    /** Œuvre ou univers dont une phrase originale ou un dialogue fictif s'inspire. */
    @SerialName("insp") val inspiredBy: String? = null,
    @SerialName("use") val usage: Usage,
    /** Peut servir de titre de semaine (court, se lit seul). */
    @SerialName("wk") val weekTitle: Boolean = false,
    /** Peut servir de phrase du jour ; `false` pour un titre de semaine qui n'est pas une phrase (« Semaine des fondations »). */
    @SerialName("d") val daily: Boolean = true,
    /** Langage cru ou contenu choquant d'origine (South Park…) : filtrable, jamais inventé. */
    @SerialName("crude") val crude: Boolean = false,
    /** Année du propos ou du texte (approximative ; négative avant notre ère). À défaut, celle de l'œuvre. */
    @SerialName("y") val year: Int? = null,
    /** Aire d'origine du texte ou de l'œuvre (code pays ISO 3166-1 alpha-2) : rapport de diversité, jamais affichée seule. */
    @SerialName("geo") val geo: String? = null,
) {
    /** Année retenue pour situer l'entrée dans le temps : la sienne, sinon celle de l'œuvre. */
    val era: Int? get() = year ?: work?.year

    /** Attribution lisible : « Personnage — Œuvre (année) », « Auteur, Source », « Dialogue fictif — inspiration X ». */
    val attributionFr: String
        get() = when (kind) {
            EntryKind.ORIGINAL -> "Programme Sport" + (inspiredBy?.let { " — inspiration $it" } ?: "")
            EntryKind.FICTIONAL_DIALOGUE -> "Dialogue fictif — inspiration ${inspiredBy ?: "œuvre non précisée"}"
            EntryKind.PROVERB -> listOfNotNull("Proverbe", universe).joinToString(" ")
            EntryKind.SCRIPTURE -> listOfNotNull(source, translation?.let { "trad. $it" }).joinToString(", ")
            EntryKind.FICTION_QUOTE -> listOfNotNull(character, work?.labelFr).joinToString(" — ")
            EntryKind.REAL_QUOTE -> listOfNotNull(author, work?.labelFr ?: source?.let { withoutAuthor(it) }).joinToString(", ")
        }.let { if (reliability == Reliability.UNCERTAIN) "$it (attribution incertaine)" else it }

    /** « Sénèque, Lettres à Lucilius » sous l'auteur Sénèque se lit « Lettres à Lucilius » (pas « Sénèque, Sénèque, … »). */
    private fun withoutAuthor(source: String): String {
        val a = author ?: return source
        return listOf(a, a.substringAfterLast(' ')).firstNotNullOfOrNull { name -> source.removePrefix("$name, ").takeIf { it != source } } ?: source
    }
}

@Serializable
data class Work(
    val title: String,
    val year: Int? = null,
    val medium: Medium,
    /** Créateurs (réalisateur, auteur, studio) : seulement s'ils aident à identifier l'œuvre. */
    val by: String? = null,
) {
    val labelFr get() = title + (year?.let { " ($it)" } ?: "")
}

@Serializable
enum class Medium(val labelFr: String) {
    FILM("Film"), SERIES("Série"), GAME("Jeu vidéo"), COMIC("Bande dessinée"), ANIMATION("Animation"), BOOK("Livre"),
    SPEECH("Discours"), INTERVIEW("Entretien"), SCRIPTURE("Texte sacré"), SONG("Chanson"), LETTER("Lettre"), PLAY("Théâtre"),
}

/** Nature de l'entrée : la seule chose qui ne doit jamais être ambiguë. */
@Serializable
enum class EntryKind(val labelFr: String) {
    /** Propos réel d'une personne réelle. */
    REAL_QUOTE("Citation"),
    /** Réplique prononcée dans une œuvre de fiction. */
    FICTION_QUOTE("Réplique"),
    SCRIPTURE("Texte sacré"),
    PROVERB("Proverbe"),
    /** Phrase écrite par Programme Sport. */
    ORIGINAL("Phrase originale"),
    /** Dialogue inventé « à la manière de » : jamais présenté comme une réplique réelle. */
    FICTIONAL_DIALOGUE("Dialogue fictif"),
}

/** Degré de certitude de l'attribution, affiché tel quel dans la fiche. */
@Serializable
enum class Reliability(val labelFr: String) {
    /** Source primaire précise indiquée (ouvrage et chapitre, verset, épisode, discours daté). */
    SOURCED("Source précise"),
    /** Attribution courante et constante, source primaire non vérifiée par Programme Sport. */
    ATTRIBUTED("Attribution courante"),
    /** Attribution douteuse, apocryphe ou déformée : affichée comme telle. */
    UNCERTAIN("Attribution incertaine"),
    /** Texte écrit par Programme Sport : aucune source à chercher. */
    ORIGINAL("Texte original"),
}

/** Régime d'usage : ce qu'on a le droit de stocker et d'afficher. */
@Serializable
enum class Usage(val labelFr: String) {
    /** Œuvre protégée : extrait court, attribué ; jamais de longs dialogues. */
    SHORT_EXCERPT("Extrait court d'une œuvre protégée"),
    PUBLIC_DOMAIN("Domaine public"),
    /** Texte de Programme Sport. */
    OWN("Texte Programme Sport"),
}

@Serializable
enum class Category(val labelFr: String) {
    CINEMA("Cinéma"), SERIES("Séries"), VIDEO_GAMES("Jeux vidéo"), COMICS("Comics"), ANIMATION("Animation"), POP_CULTURE("Pop culture"),
    PHILOSOPHY("Philosophie"), SPIRITUALITY("Spiritualité"), SCRIPTURE("Textes religieux"), HISTORY("Histoire"), POLITICS("Figures politiques"),
    LITERATURE("Littérature"), SCIENCE("Sciences et exploration"), SPORT("Sport"), BODYBUILDING("Bodybuilding"), COMBAT("Combat"),
    MOTIVATION("Discours motivationnels"), MILITARY("Militaire"), PROVERBS("Proverbes"), HUMOR("Humour"), ABSURD("Absurde"),
    MELANCHOLY("Mélancolie"), NOIR("Noir"), DOUBLE_MEANING("Double sens"), ORIGINAL("Phrases originales"), FICTIONAL_DIALOGUE("Dialogues fictifs"),
    MUSIC("Musique"),
}

@Serializable
enum class Tone(val labelFr: String) {
    MOTIVATING("Motivant"), WARRIOR("Guerrier"), PHILOSOPHICAL("Philosophique"), CONTEMPLATIVE("Contemplatif"), DARK("Sombre"),
    ABSURD("Absurde"), FUNNY("Drôle"), MELANCHOLIC("Mélancolique"), STRANGE("Étrange"), IRONIC("Ironique"), DOUBLE_MEANING("Double sens"),
    OFFBEAT("Décalé"), CULTURAL("Culturel"), TENDER("Tendre"),
}

/** Une phrase affichée : l'historique les garde toutes, favori ou non. */
@Serializable
data class ShownEntry(
    val entryId: String,
    /** Jour d'affichage (ISO `2026-10-08`) : la sélection est stable sur la journée. */
    val day: String,
    val slot: Slot,
    /** Semaine ISO (`2026-W41`), pour retrouver « la phrase de la semaine où… ». */
    val isoWeek: String,
    /** Programme en cours ce jour-là, si l'utilisateur en suivait un (contexte, jamais une raison affichée). */
    val programId: String? = null,
)

@Serializable
enum class Slot { DAILY, WEEK_TITLE }

@Serializable
data class Favorite(val entryId: String, val addedAt: String)
