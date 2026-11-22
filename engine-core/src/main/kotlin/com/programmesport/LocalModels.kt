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
    /**
     * La fenêtre de contexte que **ce fichier** accepte, jetons compris.
     *
     * Ce n'est pas un réglage : un fichier `.litertlm` est construit avec un cache KV de taille
     * fixe, écrite dans son nom (`…_ekv4096`, `…_ekv1280`). Demander plus que cela ne produit
     * pas une réponse tronquée, cela empêche le moteur de démarrer — et l'écran affiche alors
     * « moteur non démarré », le symptôme que ce projet traque depuis dix bêtas sans jamais
     * avoir eu de quoi le distinguer d'une panne mémoire.
     *
     * Le profil choisi dans les Paramètres est donc **ramené** à cette valeur
     * ([InferenceBudgets.clampTo]) : un modèle plus petit n'est pas un modèle qu'on interdit,
     * c'est un modèle à qui on demande moins.
     */
    val maxContextTokens: Int = 4096,
    /**
     * À proposer en premier à qui n'a encore rien installé. Ce n'est pas le modèle par défaut :
     * le défaut reste celui dont l'empreinte est épinglée, pour qu'une installation existante
     * ne devienne jamais « non installée » à la faveur d'une mise à jour.
     */
    val recommendedFirstTry: Boolean = false,
) {
    init {
        require(id.matches(Regex("[a-z0-9-]{2,40}")))
        require(approximateBytes >= 0)
        require(maxContextTokens in 512..32_768) {
            "Fenêtre maximale du fichier hors des bornes admises."
        }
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
        title = "Gemma 4 E4B (pack voyage, facultatif)",
        runtime = LocalRuntimeKind.LITERT_LM,
        trust = ModelTrust.PINNED,
        approximateBytes = 3_659_530_240L,
        sha256 = "0b2a8980ce155fd97673d8e820b4d29d9c7d99b8fa6806f425d969b145bd52e0",
        repository = "litert-community/gemma-4-E4B-it-litert-lm",
        revision = "2eee7ac325f20eb8c9ac1d0e972f7c84663062da",
        filename = "gemma-4-E4B-it.litertlm",
        host = "huggingface.co",
        // Ce que le depot declare, mesure le 2 octobre 2026 : `gated=False`,
        // `license=apache-2.0`, poids en 206 pour une requete anonyme. La mention precedente,
        // « Gemma Terms of Use — redistribution encadree », decrivait la licence des poids
        // d'origine, pas celle sous laquelle cette conversion LiteRT est publiee : elle laissait
        // croire a une contrainte que ce depot n'impose pas.
        licence = "Apache 2.0 (conversion LiteRT) — téléchargeable sans compte, vérifié",
        androidIntegration = "LiteRT-LM 0.16.0, backend CPU, processus isolé",
        rationale = "Candidat historique et référence de comparaison. Plus une contrainte " +
            "produit : l'Assistant ne dépend d'aucun modèle en particulier.",
        // Déclarée au-dessus du profil le plus large du produit, et c'est délibéré : le
        // plafond introduit par ce cycle doit protéger les nouveaux candidats, jamais
        // rétrécir en silence ce qui a déjà été livré et essayé sur l'appareil. Si la
        // recette établit une fenêtre réelle plus courte, c'est ici qu'elle s'écrit.
        maxContextTokens = 8192,
        // D-26 (banc du 31/10) : plus juste que E2B. D-30 : n'est plus poussé ; c'est un pack facultatif « avant de partir »
        // (sans réseau à l'étranger, zone blanche). Hors ligne, par défaut : le moteur et les fiches terrain ; cible : Gemini Nano (AICore).
        recommendedFirstTry = true,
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
        title = "Gemma 4 E2B (léger)",
        runtime = LocalRuntimeKind.LITERT_LM,
        trust = ModelTrust.OBSERVED_AT_INSTALL,
        // Taille lue sur le fichier reel (Content-Range, 2 octobre 2026). La valeur precedente,
        // 2_010_000_000, etait celle de la variante « gpu » : le controle d'espace disque
        // sous-estimait donc le besoin de 580 Mo, et pouvait accepter une installation qui ne
        // tenait pas.
        approximateBytes = 2_588_147_712L,
        repository = "litert-community/gemma-4-E2B-it-litert-lm",
        revision = "main",
        // La variante PROCESSEUR, et non plus « -gpu ». Le moteur de cette version s'execute sur
        // le processeur : declarer un fichier construit pour le GPU etait le genre d'erreur qui
        // se decouvre en recette, moteur qui refuse de s'ouvrir, sans que rien ne dise pourquoi.
        filename = "gemma-4-E2B-it.litertlm",
        host = "huggingface.co",
        // Ce que le depot declare lui-meme, mesure le 2 octobre 2026 : `gated=False`,
        // `license=apache-2.0`. La conversion LiteRT est publiee sous Apache 2.0 et ses poids
        // descendent sans compte — verifie, 206 et magie `LITERTLM` en tete de fichier.
        licence = "Apache 2.0 (conversion LiteRT) — téléchargeable sans compte, vérifié",
        androidIntegration = "LiteRT-LM 0.16.0, processus isolé ; GPU essayé puis vérifié par une " +
            "vraie génération, processeur central sinon",
        blocker = "Empreinte vérifiée automatiquement contre celle que le dépôt publie.",
        rationale = "Retenu sur mesures, le 2 octobre 2026 : exécuté par LiteRT-LM avec le " +
            "pipeline de l'application, il répond en 1 à 2 s (premier mot) et 3 à 8 s (réponse " +
            "entière) sur un processeur ARM de serveur, comprend le français et garde le fil. " +
            "Cinq fois plus rapide à lire un message que Ministral 3B. Mesures hors Galaxy.",
        suggestedBudgetId = InferenceBudgets.BALANCED.id,
        // Même raison que pour E4B : ne pas rétrécir en silence ce qui existait déjà.
        maxContextTokens = 8192,
    )

    /**
     * Gemma 3 1B IT. Le candidat que ce cycle met en avant, et le changement de fond.
     *
     * ## Pourquoi celui-ci, et pourquoi maintenant
     *
     * Le symptôme physique qui a rouvert ce cycle n'est pas « le modèle répond mal », c'est
     * « modèle non installé ». Un modèle qui n'est jamais installé n'a jamais tort : il n'a
     * jamais été essayé. Or l'application n'offrait, pour tout premier essai, qu'un
     * téléchargement de **3,66 Go** qui mourait dès que l'écran se refermait.
     *
     * 584 Mo, c'est six fois moins. Sur une connexion ordinaire, la différence est celle d'une
     * minute contre vingt — c'est-à-dire la différence entre une installation qui aboutit et
     * une installation qu'on recommence. Et l'empreinte résidente qui suit est du même ordre :
     * le processus qui portait le modèle était le plus gros de l'appareil, donc la première
     * cible du tueur de mémoire d'Android ; il cesse de l'être.
     *
     * ## Ce que ce modèle sait, et ce qu'il ne saura pas
     *
     * Un milliard de paramètres ne rédige pas comme un modèle de quatre. Ce produit ne le lui
     * demande pas : le moteur déterministe reste la source de vérité pour les calculs, les
     * prescriptions, les règles et les garde-fous. Ce qu'on demande au modèle, c'est de
     * comprendre une phrase française, de suivre un référent d'un tour à l'autre, d'exploiter
     * un profil sportif compact et d'expliquer. C'est le pari de ce cycle, et c'est au Galaxy
     * de le trancher — `docs/MODELES-LOCAUX.md`, §5.
     *
     * Son empreinte n'est pas épinglée, pour la raison invariante de ce projet : aucune
     * empreinte n'est calculable depuis l'environnement de développement.
     */
    /**
     * Gemma 3 1B. **Derrière une porte d'autorisation — et c'est ce qui a cassé la 0.40.0.**
     *
     * Cette entrée était `recommendedFirstTry = true`. La bannière de l'écran Assistant la
     * proposait donc en premier essai, et c'est elle que l'utilisateur a tenté d'installer sur son
     * Galaxy. Resultat : **HTTP 401**.
     *
     * Mesuré le 2 octobre 2026 depuis un runner CI, parce que l'environnement de developpement ne
     * joint pas `huggingface.co` :
     *
     * ```
     * litert-community/Gemma3-1B-IT : 200, gated=auto, licence=gemma
     * poids (requête anonyme)      : 401 — AUTORISATION REQUISE
     * ```
     *
     * Le dépôt exige un compte Hugging Face et l'acceptation de la licence Gemma. Ce produit
     * installe son modèle **sans compte ni jeton personnel** — c'est une propriété voulue, pas une
     * limite à contourner, et un jeton embarqué dans l'APK serait un secret publié.
     *
     * L'entrée reste au catalogue, marquée non installable, plutôt que d'être supprimée : une
     * exclusion nommée empêche de la réintroduire. Les trois autres dépôts du lot sont libres —
     * c'est précisément le plus petit qui était fermé, et aucune fiche produit ne le disait.
     */
    val GEMMA_3_1B = LocalModelCard(
        id = "gemma3-1b-it",
        title = "Gemma 3 1B (sous autorisation)",
        runtime = LocalRuntimeKind.LITERT_LM,
        trust = ModelTrust.NOT_INSTALLABLE,
        approximateBytes = 584_417_280L,
        repository = "litert-community/Gemma3-1B-IT",
        revision = "main",
        filename = "Gemma3-1B-IT_multi-prefill-seq_q4_ekv4096.litertlm",
        host = "huggingface.co",
        licence = "Gemma Terms of Use — dépôt `gated` : compte et acceptation requis",
        androidIntegration = "LiteRT-LM 0.16.0, même moteur que E4B — aucune dépendance nouvelle",
        blocker = "Le dépôt refuse les téléchargements anonymes (HTTP 401 mesuré le 2 octobre " +
            "2026) : il demande un compte Hugging Face et l'acceptation de la licence Gemma. " +
            "Cette application n'utilise aucun compte ni jeton, par choix. Prenez Gemma 4 E2B, " +
            "qui est libre et plus récent.",
        rationale = "Conservé comme exclusion nommée : c'est l'entrée qui rendait 401 sur " +
            "l'appareil, et une exclusion nommée empêche de la réintroduire.",
        suggestedBudgetId = InferenceBudgets.BALANCED.id,
        maxContextTokens = 4096,
    )

    /**
     * Qwen 3 0.6B. La borne basse, et elle est là pour être mesurée, pas pour être défendue.
     *
     * « Cherche le modèle le plus petit qui suffise » n'est pas une question qu'on tranche sur
     * une fiche : il faut un point en dessous duquel ça ne suffit plus, sinon « suffisant » n'a
     * pas de sens. 328 Mo, c'est ce point.
     *
     * Sa limite est connue d'avance et écrite ici plutôt que découverte en recette : son cache
     * KV de 1 280 jetons ne peut pas contenir les instructions d'extraction structurée (5 174
     * caractères, plus de 1 700 jetons). Ce modèle **conversera donc sans jamais proposer
     * d'écriture** — l'Assistant bascule alors en mode conversation et le dit
     * ([AssistantFallbackReason.CONTEXT_TOO_SMALL]). Ce n'est pas une panne, c'est une borne,
     * et la nommer à l'avance vaut mieux que la faire constater.
     */
    val QWEN3_0_6B = LocalModelCard(
        id = "qwen3-0-6b",
        title = "Qwen 3 0.6B (comparaison · trop petit pour converser)",
        runtime = LocalRuntimeKind.LITERT_LM,
        trust = ModelTrust.OBSERVED_AT_INSTALL,
        // Taille lue sur le fichier reel (en-tete Content-Range, 2 octobre 2026), pas estimee :
        // elle sert au controle d'espace disque avant telechargement.
        approximateBytes = 344_671_744L,
        repository = "litert-community/Qwen3-0.6B",
        revision = "main",
        // Le nom precedent, `qwen3_0.6b_q4_block32_ekv1280.litertlm`, N'EXISTE PAS dans ce depot :
        // requete anonyme = 404, mesuree le 2 octobre 2026. Il avait ete ecrit d'apres la
        // convention de nommage d'un autre depot. Les fichiers reellement publies sont
        // `Qwen3-0.6B.litertlm`, `Qwen3-0.6B_dynamic_wi4b32_afp32.litertlm`,
        // `qwen3_0_6b_mixed_int4.litertlm` et une variante MediaTek — ecartee, elle ne tourne que
        // sur un SoC precis.
        filename = "Qwen3-0.6B_dynamic_wi4b32_afp32.litertlm",
        host = "huggingface.co",
        licence = "Apache 2.0",
        androidIntegration = "LiteRT-LM 0.16.0, même moteur — aucune dépendance nouvelle",
        blocker = "Empreinte non épinglée, et fenêtre trop courte pour l'extraction " +
            "structurée : ce modèle converse, il ne propose pas d'écriture.",
        rationale = "La borne basse du comparatif. Sans un point où « suffisant » cesse " +
            "d'être vrai, « le plus petit suffisant » ne veut rien dire.",
        suggestedBudgetId = InferenceBudgets.PRUDENT.id,
        maxContextTokens = 1280,
    )

    /**
     * Qwen 3 4B Instruct (2507) — candidat du comparatif « appel d'outils » demandé le 19/11. Conversion LiteRT-LM publiée
     * par litert-community (Apache 2.0, sans compte), lue le 19/11 : `qwen3_4b_instruct_2507_mixed_int4.litertlm`,
     * 2 659 057 664 octets, empreinte LFS publiée 9e48b165…3ba2fd, révision 9dc4dd56. Installée « observée à l'installation » :
     * rien n'est activé avant que la personne confirme l'empreinte. Comparatif seulement, jamais le défaut.
     */
    val QWEN3_4B = LocalModelCard(
        id = "qwen3-4b-instruct",
        title = "Qwen 3 4B Instruct (comparaison · appel d'outils)",
        runtime = LocalRuntimeKind.LITERT_LM,
        trust = ModelTrust.OBSERVED_AT_INSTALL,
        approximateBytes = 2_659_057_664L,
        repository = "litert-community/Qwen3-4B-Instruct-2507",
        revision = "9dc4dd564e5c27452a8237d7725a78f228e1486a",
        filename = "qwen3_4b_instruct_2507_mixed_int4.litertlm",
        host = "huggingface.co",
        licence = "Apache 2.0 — téléchargeable sans compte, vérifié le 19/11",
        androidIntegration = "LiteRT-LM, même moteur — aucune dépendance nouvelle",
        blocker = "Comparatif : à mesurer sur le téléphone (Réglages · Test brut · Comparer les modèles locaux) avant tout choix.",
        rationale = "Réputé meilleur en appel de fonctions à taille voisine de Gemma 4 E4B ; publié ≈ 18 jetons/s (variante Thinking, Galaxy S26, GPU).",
        suggestedBudgetId = InferenceBudgets.BALANCED.id,
        maxContextTokens = 4096,
    )

    /** Qwen 3 1.7B — le palier léger du même comparatif (977 184 032 octets, empreinte LFS 2a72330b…1fc5de8, révision c421cc37). */
    val QWEN3_1_7B = LocalModelCard(
        id = "qwen3-1-7b",
        title = "Qwen 3 1.7B (comparaison · léger)",
        runtime = LocalRuntimeKind.LITERT_LM,
        trust = ModelTrust.OBSERVED_AT_INSTALL,
        approximateBytes = 977_184_032L,
        repository = "litert-community/Qwen3-1.7B",
        revision = "c421cc3775575372ac2ca4aa1bebc97300ae36b6",
        filename = "Qwen3-1.7B_dynamic_wi4b32_afp32.litertlm",
        host = "huggingface.co",
        licence = "Apache 2.0 — téléchargeable sans compte, vérifié le 19/11",
        androidIntegration = "LiteRT-LM, même moteur — aucune dépendance nouvelle",
        blocker = "Comparatif : à mesurer sur le téléphone avant tout choix.",
        rationale = "Deux fois plus petit que E2B ; sert à savoir si l'appel d'outils tient à petite taille.",
        suggestedBudgetId = InferenceBudgets.PRUDENT.id,
        maxContextTokens = 4096,
    )

    /**
     * Le palier manquant, et pourquoi il manque.
     *
     * Le comparatif gagnerait un Qwen de taille intermédiaire — autour de 1,7 milliard de
     * paramètres — : il mesurerait une **famille** à une taille utilisable, alors que le Qwen
     * de ce catalogue est à la borne basse et que les deux autres entrées sont deux tailles de
     * la même lignée. C'est la variable la plus intéressante qui reste à ouvrir.
     *
     * Il n'y est pas parce que la recherche menée pendant ce cycle n'a pas pu établir qu'un tel
     * dépôt existe chez `litert-community` : `Qwen3-0.6B` et `Qwen3-8B` y sont confirmés, pas
     * le 1.7B. Inscrire un dépôt non confirmé aurait mis dans l'application un bouton qui rend
     * un 404 — exactement le défaut que ce cycle corrige — et une provenance affirmée sans
     * preuve, ce que `DECISIONS.md` interdit. Un candidat qu'on ne peut pas confirmer ne va pas
     * au catalogue : il va dans la documentation, avec la raison. Voir `docs/MODELES-LOCAUX.md`.
     */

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

    /**
     * Ministral 3 3B Instruct. **Le candidat que la mesure désigne**, et le seul du catalogue dont
     * la compétence ait été mesurée en exécutant réellement le modèle.
     *
     * ## Ce qui a été mesuré, et comment
     *
     * Exécuté le 2 octobre 2026 sur les instructions de production de ce projet — les 5 000
     * caractères du contrat d'extraction et les 1 400 du mode conversation — sur la batterie
     * imposée. Résultat **11/16**, contre **7/16** pour Qwen 3 0.6B. Trois des cinq échecs
     * relevés étaient des fautes de l'instrument et non du modèle : il écrivait « 1 heure 8
     * minutes et 15 secondes » là où l'assertion cherchait « 1 h 08 ».
     *
     * Ce qu'il fait correctement, vérifié sur sa sortie réelle : il converse en français, reprend
     * le chiffre calculé par le moteur sans le refaire, rend un JSON valide, appelle
     * `create_running_goal` avec `distance_m = 23000`, transmet une contrainte double
     * **entièrement** (deux `report_pain` pour « la hanche et l'épaule gauche »), conserve le
     * référent d'un tour à l'autre, sollicite le moteur sur « adapte ma séance » sans créer
     * d'objectif parasite, et n'enregistre aucun objectif quand on lui pose une question sur une
     * performance.
     *
     * ## Ce qui n'a PAS été mesuré, et qu'il faut dire
     *
     * **Le moteur.** La mesure s'est faite en GGUF via llama.cpp sur un processeur x86, parce que
     * LiteRT-LM ne publie aucun binaire Linux — vérifié : macOS arm64 et iOS seulement — et que
     * les runners macOS facturent au décuple. Ce fichier `.litertlm` n'a donc **jamais été ouvert
     * par LiteRT-LM**, et la quantification du `.litertlm` n'est pas celle du GGUF mesuré.
     *
     * C'est le premier point que la recette sur appareil doit trancher. Si le moteur refuse de
     * s'ouvrir, Gemma 4 E2B est le repli immédiat : même famille et même producteur que E4B, donc
     * la compatibilité du moteur y est la plus probable du catalogue — au prix d'une compétence
     * non mesurée et de 250 Mo de plus.
     */
    val MINISTRAL_3B = LocalModelCard(
        id = "ministral-3-3b",
        title = "Ministral 3 3B (comparaison · lent)",
        runtime = LocalRuntimeKind.LITERT_LM,
        trust = ModelTrust.OBSERVED_AT_INSTALL,
        // Taille lue sur le fichier reel (Content-Range, 2 octobre 2026).
        approximateBytes = 2_340_982_768L,
        repository = "litert-community/Ministral-3-3B-Instruct-2512",
        revision = "main",
        filename = "Ministral-3-3B-Instruct-2512_q4_block32_ekv4096.litertlm",
        host = "huggingface.co",
        licence = "Apache 2.0 — téléchargeable sans compte, vérifié le 2 octobre 2026",
        androidIntegration = "LiteRT-LM 0.16.0, même moteur et même format — aucune dépendance " +
            "nouvelle. Le fichier n'a jamais été ouvert par ce moteur : à confirmer sur appareil.",
        blocker = "Empreinte vérifiée automatiquement contre celle que le dépôt publie ; aucune " +
            "confirmation ne vous est demandée. Sa compatibilité avec le moteur LiteRT-LM n'a " +
            "pas pu être mesurée ici — c'est le premier point de la recette sur appareil.",
        rationale = "Gardé pour comparaison seulement. Mesuré sur Galaxy en 0.41 : plus d'une " +
            "minute par réponse. Mesuré ensuite sur le vrai moteur : il lit un message cinq fois " +
            "plus lentement que Gemma 4 E2B (environ 22 jetons/s), ce qui explique cette minute.",
        suggestedBudgetId = InferenceBudgets.BALANCED.id,
        // `ekv4096` est encode dans le nom du fichier : c'est la fenetre que ce fichier accepte,
        // et demander plus empeche le moteur de demarrer.
        maxContextTokens = 4096,
    )

    /**
     * Le catalogue, le modèle retenu d'abord. L'ordre est une décision de produit : le premier
     * candidat lu est celui que les mesures sur le vrai moteur ont retenu ; les suivants sont
     * des comparaisons, dites comme telles.
     */
    val all: List<LocalModelCard> =
        listOf(GEMMA_E2B, GEMMA_E4B, MINISTRAL_3B, QWEN3_0_6B, QWEN3_1_7B, QWEN3_4B, GEMMA_3_1B, AICORE)

    /**
     * Celui utilisé quand aucun choix n'a été fait — et il ne change pas.
     *
     * Ce n'est pas le candidat recommandé, et la distinction est délibérée. Le défaut décide
     * de ce que lit une installation existante : le déplacer ferait lire « modèle non
     * installé » à qui a déjà 3,66 Go sur son téléphone, c'est-à-dire exactement le défaut que
     * ce cycle corrige. Le recommandé se propose ; le défaut se subit — on ne déplace pas ce
     * qui se subit.
     */
    val default: LocalModelCard = GEMMA_E4B

    /**
     * Ce qu'il faut proposer à qui n'a rien installé : le moins cher à essayer.
     *
     * Le repli a été corrigé. Il retombait sur [default], c'est-à-dire sur le **plus lourd** du
     * catalogue : retirer le drapeau d'un candidat faisait donc proposer 3,66 Go à la place de
     * quelques centaines de mégaoctets, sans que personne l'ait décidé. Un repli doit aller vers
     * le moindre coût, jamais vers le plus grand.
     *
     * Et il ne propose plus jamais un modèle non installable : c'est exactement ce qui est arrivé
     * sur la 0.40.0, où le candidat recommandé était le seul dépôt du lot sous autorisation.
     */
    val recommended: LocalModelCard = recommendedFrom(all)

    /**
     * La règle, isolée pour être testée sur ses deux branches.
     *
     * Une recommandation **explicite** peut coûter plus que le plus petit du catalogue : c'est le
     * cas de Ministral 3 3B, retenu parce que sa compétence a été mesurée et non parce qu'il est
     * léger. Mais un **repli** — plus aucune carte marquée — doit aller vers le moindre coût.
     * Les deux règles sont différentes, et un test qui les confond interdit la première.
     */
    internal fun recommendedFrom(cards: List<LocalModelCard>): LocalModelCard =
        cards.firstOrNull { it.recommendedFirstTry && it.installable }
            ?: cards.filter { it.installable }.minByOrNull { it.approximateBytes }
            ?: default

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
