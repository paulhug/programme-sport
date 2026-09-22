package com.programmesport

import kotlinx.serialization.Serializable

/**
 * Le catalogue des modèles locaux, et ce que l'application peut honnêtement affirmer de chacun.
 *
 * ## Pourquoi ce fichier existe
 *
 * Pendant plus d'une dizaine de bêtas, « l'IA locale de Programme Sport » et « Gemma 4 E4B »
 * ont été la même chose. Le modèle était choisi par `candidates.first()`, son extension de
 * fichier était écrite en dur, son hôte de téléchargement aussi, et son exécution passait par
 * un moteur qui ne connaissait que LiteRT-LM. Changer de modèle n'était donc pas un réglage :
 * c'était une réécriture.
 *
 * Le produit n'a pourtant besoin d'aucun modèle en particulier. Il a besoin d'un modèle qui
 * comprenne le français, suive une conversation, exploite un contexte sportif compact et
 * appelle le moteur déterministe — lequel reste la source de vérité pour tout calcul. Le plus
 * petit modèle qui fait cela correctement est le bon, et cela ne se décide pas sur une fiche
 * produit.
 *
 * Ce fichier rend donc le modèle **interchangeable** : une entrée de catalogue est une donnée,
 * et rien dans la conversation, le moteur sportif, la persistance, les actions ou l'interface
 * ne dépend de laquelle est choisie.
 *
 * ## Ce que ce fichier refuse de faire
 *
 * Inventer une provenance. Une empreinte SHA-256 vérifiée est ce qui empêche un fichier de
 * 3,6 Go d'être remplacé en chemin avant d'être projeté en mémoire par un moteur natif.
 * L'environnement de développement ne peut joindre ni `huggingface.co` ni `dl.google.com` :
 * aucune empreinte ne peut y être calculée. Publier une empreinte non vérifiée en la
 * présentant comme vérifiée est donc exclu — mais refuser pour autant tout second modèle a
 * bloqué le benchmark pendant trois cycles.
 *
 * [ModelTrust] tranche : chaque entrée déclare **quelle confiance l'application peut affirmer**,
 * et l'interface dit laquelle. Une empreinte constatée à l'installation et confirmée par la
 * personne n'est pas une empreinte vérifiée par nous — et elle n'est pas présentée comme telle.
 */
@Serializable
enum class LocalRuntimeKind(
    val label: String,
    /** Faux pour un moteur fourni par le système : il n'y a alors aucun fichier à installer. */
    val requiresModelFile: Boolean,
    /** Vrai si cette version de l'application embarque réellement ce moteur. */
    val compiledIn: Boolean,
) {
    /** `com.google.ai.edge.litertlm:litertlm-android`, déjà une dépendance du projet. */
    LITERT_LM("LiteRT-LM, fichier .litertlm, processus isolé", true, true),

    /**
     * AICore / ML Kit GenAI : le modèle appartient au système, l'application n'installe rien et
     * ne gère aucune mémoire de poids. Le meilleur rapport pour ce produit **si** l'appareil le
     * propose — et la raison pour laquelle ce moteur figure au catalogue avant d'être
     * implémenté.
     *
     * Non compilé dans cette version, et la raison est mécanique, pas une préférence : le
     * projet applique `--dependency-verification=strict` avec 564 composants épinglés par
     * empreinte, et `dl.google.com` est hors de la politique d'égress de l'environnement de
     * développement. Les empreintes de `com.google.mlkit:genai-*` ne peuvent donc pas y être
     * calculées, et un `verification-metadata.xml` incomplet fait échouer le build avant toute
     * compilation. Ce qu'il faut pour le lever est écrit dans `docs/MODELES-LOCAUX.md`.
     */
    ANDROID_AICORE("AICore / ML Kit GenAI, modèle fourni par le système", false, false),
}

/** Ce que l'application peut affirmer de la provenance d'un modèle. Jamais plus que cela. */
@Serializable
enum class ModelTrust(val label: String) {
    /**
     * Empreinte SHA-256 épinglée dans le code et vérifiée à l'installation. L'application peut
     * affirmer que le fichier installé est exactement celui qu'elle attendait.
     */
    PINNED("empreinte vérifiée"),

    /**
     * Empreinte inconnue avant l'installation, calculée sur le fichier reçu, puis **montrée à
     * la personne pour qu'elle la compare** à celle publiée par le dépôt. Une fois confirmée,
     * elle est épinglée localement et vérifiée à chaque démarrage.
     *
     * L'application n'affirme donc pas avoir vérifié la provenance : elle affirme avoir
     * constaté une empreinte, et que vous l'avez confirmée. La nuance est la différence entre
     * une provenance et une provenance fabriquée.
     */
    OBSERVED_AT_INSTALL("empreinte constatée à l'installation, à confirmer"),

    /** Étudié, pas installable en l'état. [LocalModelCard.blocker] dit pourquoi, et par qui. */
    NOT_INSTALLABLE("non installable en l'état"),
}

/**
 * Une entrée du catalogue. Une donnée, uniquement : ajouter un modèle ne touche aucun autre
 * fichier que celui-ci et — s'il emploie un moteur nouveau — l'implémentation de ce moteur.
 */
@Serializable
data class LocalModelCard(
    val id: String,
    val title: String,
    val runtime: LocalRuntimeKind,
    val trust: ModelTrust,
    /** Taille annoncée par le dépôt. Indicative tant que [sha256] est nul. */
    val approximateBytes: Long,
    /** Épinglée si et seulement si [trust] vaut [ModelTrust.PINNED]. */
    val sha256: String? = null,
    val repository: String = "",
    val revision: String = "",
    val filename: String = "",
    /** Hôte autorisé pour le téléchargement. Vide quand il n'y a rien à télécharger. */
    val host: String = "",
    val licence: String,
    val androidIntegration: String,
    /** Ce qui manque, et qui peut le lever. Vide quand rien ne manque. */
    val blocker: String = "",
    /** Pourquoi cette entrée est au catalogue, en une phrase de produit. */
    val rationale: String,
    /** Profil mémoire raisonnable pour un premier essai ; la mesure décide ensuite. */
    val suggestedBudgetId: String = InferenceBudgets.BALANCED.id,
) {
    init {
        require(id.matches(Regex("[a-z0-9-]{2,40}")))
        require(approximateBytes >= 0)
        require((trust == ModelTrust.PINNED) == (sha256 != null)) {
            "Une empreinte epinglee et la confiance PINNED vont ensemble, ou aucune des deux."
        }
        require(sha256 == null || sha256.matches(Regex("[0-9a-f]{64}")))
        require(trust == ModelTrust.NOT_INSTALLABLE || !runtime.requiresModelFile || host.isNotBlank())
    }

    /** Installable **par l'application** : téléchargeable ou importable, moteur compilé. */
    val installable: Boolean
        get() = trust != ModelTrust.NOT_INSTALLABLE && runtime.compiledIn

    /** Le fichier sous lequel un modèle installé est rangé. Jamais deviné depuis un titre. */
    fun storageName(observedSha256: String?): String? {
        if (!runtime.requiresModelFile) return null
        val digest = sha256 ?: observedSha256 ?: return null
        return "$digest.${filename.substringAfterLast('.', "bin")}"
    }

    /** L'URL de téléchargement, ou null quand il n'y a rien à télécharger. */
    fun downloadUrl(): String? =
        if (host.isBlank() || repository.isBlank() || filename.isBlank()) null
        else "https://$host/$repository/resolve/$revision/$filename"
}

/**
 * Le catalogue lui-même.
 *
 * Les entrées viennent d'une recherche menée pendant le cycle, pas d'un souvenir ; ce qui a été
 * trouvé, où, et ce qui reste invérifiable depuis cet environnement est consigné dans
 * `docs/MODELES-LOCAUX.md`. **Aucune de ces lignes n'est une mesure** : la mesure est le rôle
 * du banc ([LocalModelBenchmark]) sur l'appareil réel.
 */
object LocalModels {

    /**
     * Gemma 4 E4B. Le modèle historique du projet, et désormais un candidat parmi d'autres.
     *
     * Il reste par défaut pour une raison et une seule : c'est le seul dont l'empreinte soit
     * épinglée et vérifiée, donc le seul que l'application puisse installer sans rien demander
     * à personne. Ce n'est pas un jugement sur sa pertinence — la recette 0.37 a montré qu'il
     * génère correctement sur Galaxy, les autopsies mémoire des cycles antérieurs montrent
     * qu'il meurt aussi, et c'est précisément ce qu'un comparatif doit trancher.
     */
    val GEMMA_E4B = LocalModelCard(
        id = "gemma4-e4b",
        title = "Gemma 4 E4B",
        runtime = LocalRuntimeKind.LITERT_LM,
        trust = ModelTrust.PINNED,
        approximateBytes = 3_659_530_240L,
        sha256 = "0b2a8980ce155fd97673d8e820b4d29d9c7d99b8fa6806f425d969b145bd52e0",
        repository = "litert-community/gemma-4-E4B-it-litert-lm",
        revision = "2eee7ac325f20eb8c9ac1d0e972f7c84663062da",
        filename = "gemma-4-E4B-it.litertlm",
        host = "huggingface.co",
        licence = "Gemma Terms of Use — redistribution des poids encadrée",
        androidIntegration = "LiteRT-LM 0.16.0, backend CPU, processus isolé",
        rationale = "Candidat historique et référence de comparaison. Plus une contrainte " +
            "produit : l'Assistant ne dépend d'aucun modèle en particulier.",
    )

    /**
     * Gemma 4 E2B. Le candidat plus petit, dans le moteur déjà embarqué.
     *
     * Même famille, même format, même dépendance : l'essayer ne coûte aucune ligne de moteur,
     * seulement cette entrée. C'est ce qui en fait le premier comparatif honnête possible —
     * une variable change, la taille, et rien d'autre.
     *
     * Son empreinte n'est pas épinglée, et ce n'est pas un oubli : `huggingface.co` est hors de
     * la politique d'égress de l'environnement de développement, donc aucune empreinte n'y est
     * calculable. Plutôt que de bloquer un troisième cycle sur ce point, l'entrée est en
     * [ModelTrust.OBSERVED_AT_INSTALL] : l'application télécharge depuis le dépôt et la
     * révision épinglés, calcule l'empreinte du fichier reçu, l'affiche, et **n'installe rien
     * tant que vous ne l'avez pas confirmée** en la comparant à celle publiée par le dépôt.
     * Une fois confirmée, elle est épinglée localement et revérifiée à chaque démarrage.
     *
     * La taille annoncée est indicative — voir `docs/MODELES-LOCAUX.md` pour ce qui a été
     * trouvé et ce qui ne l'a pas été.
     */
    val GEMMA_E2B = LocalModelCard(
        id = "gemma4-e2b",
        title = "Gemma 4 E2B (plus léger)",
        runtime = LocalRuntimeKind.LITERT_LM,
        trust = ModelTrust.OBSERVED_AT_INSTALL,
        approximateBytes = 2_010_000_000L,
        repository = "litert-community/gemma-4-E2B-it-litert-lm",
        revision = "main",
        filename = "gemma-4-E2B-it-gpu.litertlm",
        host = "huggingface.co",
        licence = "Gemma Terms of Use — redistribution des poids encadrée",
        androidIntegration = "LiteRT-LM 0.16.0, même moteur que E4B — aucune dépendance nouvelle",
        blocker = "Empreinte non épinglée : à confirmer à l'installation en la comparant à " +
            "celle publiée par le dépôt.",
        rationale = "Le premier comparatif honnête : même moteur, même format, même famille. " +
            "Une seule variable change — la taille.",
        suggestedBudgetId = InferenceBudgets.BALANCED.id,
    )

    /**
     * AICore / Gemini Nano par ML Kit GenAI. Étudié, pas installable, et la raison est écrite.
     *
     * C'est pourtant le candidat le plus proche de ce que le produit demande : « le plus petit
     * modèle suffisant » est, à la limite, **celui qu'on n'installe pas du tout**. Le système
     * détient les poids, aucun fichier de trois gigaoctets n'entre dans l'application, et la
     * mort du processus d'inférence pour pression mémoire — le symptôme qui a occupé plusieurs
     * cycles — cesse d'être notre problème.
     *
     * Ce qui manque est nommé dans [LocalRuntimeKind.ANDROID_AICORE] : une dépendance dont les
     * empreintes ne sont pas calculables depuis l'environnement de développement, alors que le
     * projet vérifie strictement toutes les siennes.
     */
    val AICORE = LocalModelCard(
        id = "android-aicore",
        title = "Modèle du système (AICore)",
        runtime = LocalRuntimeKind.ANDROID_AICORE,
        trust = ModelTrust.NOT_INSTALLABLE,
        approximateBytes = 0L,
        licence = "Fourni par le système — rien n'est redistribué par l'application",
        androidIntegration = "ML Kit GenAI sur AICore ; disponibilité décidée par l'appareil",
        blocker = "Dépendance non ajoutable depuis l'environnement de développement : " +
            "`dl.google.com` est hors politique d'égress et le projet vérifie l'empreinte de " +
            "chacune de ses 564 dépendances. Voir docs/MODELES-LOCAUX.md.",
        rationale = "Le plus petit modèle suffisant est, à la limite, celui qu'on n'installe " +
            "pas : zéro octet, zéro gestion mémoire, aucune mort de processus à contenir.",
    )

    val all: List<LocalModelCard> = listOf(GEMMA_E4B, GEMMA_E2B, AICORE)

    /** Celui utilisé quand aucun choix n'a été fait. Le seul à empreinte épinglée. */
    val default: LocalModelCard = GEMMA_E4B

    fun byId(id: String?): LocalModelCard = all.firstOrNull { it.id == id } ?: default

    /** Ceux que l'application peut réellement installer. Les autres sont des candidats. */
    fun installable(): List<LocalModelCard> = all.filter { it.installable }

    /** Ceux qui attendent un élément extérieur, avec le blocage nommé. */
    fun blocked(): List<LocalModelCard> = all.filterNot { it.installable }

    /** Le pont vers le comparatif : les critères qu'aucune exécution ne peut mesurer. */
    fun profile(card: LocalModelCard): LocalModelProfile = LocalModelProfile(
        id = card.id,
        title = card.title,
        storageBytes = card.approximateBytes,
        licence = card.licence,
        androidIntegration = card.androidIntegration,
        provenance = when (card.trust) {
            ModelTrust.PINNED ->
                "Installé depuis ${card.repository}, empreinte SHA-256 épinglée et vérifiée à l'installation."
            ModelTrust.OBSERVED_AT_INSTALL ->
                "Téléchargé depuis ${card.repository} (révision ${card.revision}) ; empreinte " +
                    "constatée à l'installation et confirmée par vous. L'application ne prétend " +
                    "pas l'avoir vérifiée elle-même."
            ModelTrust.NOT_INSTALLABLE -> card.blocker
        },
        verified = card.trust == ModelTrust.PINNED,
    )

    val profiles: List<LocalModelProfile> get() = all.map(::profile)
}
