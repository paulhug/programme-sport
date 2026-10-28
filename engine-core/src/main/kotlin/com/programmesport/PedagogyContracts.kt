package com.programmesport

/**
 * Contrats de réception des guides, pour Codex. Aucune illustration n'est copiée.
 *
 * Source lue, non réimportée : PR #217, branche `grokbot/lcl47-guides-integrables-20261027`,
 * commit `98d6530d8eabad2ed638a73a1f6509d42195bf4e`. Les identifiants, phases, fautes
 * dessinables et phrases de sécurité viennent des guides JSON et du catalogue FaultStudy
 * de ce commit. Le burpee et les exercices encore faux géométriquement restent réservés.
 */
object PedagogyContracts {
    const val SOURCE_COMMIT = "98d6530d8eabad2ed638a73a1f6509d42195bf4e"
    const val SOURCE_BRANCH = "grokbot/lcl47-guides-integrables-20261027"
    const val SOURCE_PR = 217

    fun reception(): PedagogyReception = PedagogyReception(
        sourceCommit = SOURCE_COMMIT,
        sourceBranch = SOURCE_BRANCH,
        sourcePr = SOURCE_PR,
        readOnly = true,
        reimported = false,
        contracts = CONTRACTS,
        deferred = DEFERRED,
    )

    fun forExercise(exerciseId: String): PedagogyContract? = CONTRACTS.find { it.exerciseId == exerciseId }

    /**
     * Offre de guide pour une étape. Une restriction active retire l'offre.
     * Un contrat réservé reste non disponible même sans restriction.
     */
    fun offer(exerciseId: String, incompatibleRules: List<String> = emptyList(), admittedGuides: Set<String>? = null): GuideOffer {
        val contract = forExercise(exerciseId)
        val rules = incompatibleRules.distinct().sorted()
        if (rules.isNotEmpty()) {
            return GuideOffer(
                exerciseId,
                contract?.status,
                guideAvailable = false,
                incompatibleRules = rules,
                whyFr = "Guide non proposé : incompatible avec ${rules.joinToString(", ")}. Aucune substitution n'est inventée.",
            )
        }
        if(contract?.status==PedagogyStatus.RESERVED) return GuideOffer(exerciseId,contract.status,false,emptyList(),contract.availabilityFr)
        if (admittedGuides != null) {
            val admitted = exerciseId in admittedGuides
            return GuideOffer(exerciseId, if(admitted) PedagogyStatus.REGISTERED_PRIOR else contract?.status,
                admitted, emptyList(), if(admitted) "Guide admis dans la bibliothèque courante." else "Guide non admis dans la bibliothèque courante.")
        }
        if (contract == null) {
            return GuideOffer(
                exerciseId,
                null,
                guideAvailable = false,
                incompatibleRules = emptyList(),
                whyFr = "Aucun contrat de guide pour cet exercice. Aucun guide n'est supposé disponible.",
            )
        }
        return GuideOffer(exerciseId, contract.status, contract.guideAvailable, emptyList(), contract.availabilityFr)
    }

    /** Lie chaque contrat à l'exercice canonique du pack. Un identifiant absent reste dit. */
    fun bind(pack: Pack): List<BoundPedagogyContract> {
        val known = pack.exercises.map { it.id }.toSet()
        return CONTRACTS.map { contract ->
            BoundPedagogyContract(contract, inPack = contract.exerciseId in known)
        }
    }

    private val CONTRACTS: List<PedagogyContract> = listOf(
        prior("bench", "Développé couché à la barre.", PedagogyLoad.KILOGRAMS_BAR, listOf(
            phase("ph-setup", "Installation"), phase("ph-start", "Départ"), phase("ph-descent", "Descente"),
            phase("ph-bottom", "Contact"), phase("ph-press", "Poussée"), phase("ph-lockout", "Verrouillage"), phase("ph-rack", "Fin de série"),
        ), listOf(
            fault("HIPS_OFF_BENCH", "err-hips"), fault("ELBOWS_FLARED", null), fault("BAR_TOO_HIGH", "err-bar-high"),
            fault("BAR_TOO_LOW", "err-bar-low"), fault("FEET_UNSTABLE", "err-feet"), fault("HEAD_LIFTED", "err-head"),
        ), listOf("Sécurités réglées un ou deux crans sous la poitrine en position, testées avec la barre à vide.", "Avec sécurités : redescendez la barre sous contrôle jusqu'à la poitrine, relâchez la cambrure pour qu'elle se pose sur les sécurités, puis glissez vers la tête pour sortir."), geometric = false),
        prior("pullup", "Traction à la barre, prise pronation.", PedagogyLoad.BODYWEIGHT, listOf(
            phase("ph-setup", "Installation"), phase("ph-hang", "Suspension"), phase("ph-pull", "Tirage"),
            phase("ph-top", "Menton au-dessus"), phase("ph-lower", "Descente"), phase("ph-rack", "Fin de série"),
        ), listOf(
            fault("KIPPING", "err-kipping"), fault("HALF_REP_PULL", "err-half"), fault("HEAD_FORWARD_CHIN", "err-chin"), fault("GRIP_TOO_WIDE", null),
        ), listOf("Barre fixée pour supporter le poids du corps en mouvement, sans jeu.", "Si vous ne pouvez plus monter : redescendez lentement jusqu'aux bras tendus, puis reprenez appui sur la marche."), geometric = false),
        prior("back_squat", "Squat arrière à la barre.", PedagogyLoad.KILOGRAMS_BAR, listOf(
            phase("ph-setup", "Installation"), phase("ph-start", "Debout"), phase("ph-down", "Descente"),
            phase("ph-bottom", "Bas"), phase("ph-up", "Montée"), phase("ph-lock", "Debout"), phase("ph-rack", "Fin de série"),
        ), listOf(
            fault("HEELS_UP", "err-heels"), fault("TORSO_COLLAPSE", "err-collapse"), fault("KNEES_IN", null),
        ), listOf("Sécurités réglées quelques centimètres sous la barre au bas du squat, testées à vide.", "Avec sécurités : descendez sous contrôle jusqu'à poser la barre sur les sécurités, puis sortez de dessous."), geometric = false),
        prior("pushup", "Pompes au sol, poids du corps.", PedagogyLoad.BODYWEIGHT, listOf(
            phase("ph-setup", "Installation"), phase("ph-top", "Planche"), phase("ph-down", "Descente"),
            phase("ph-bottom", "Bas"), phase("ph-up", "Poussée"), phase("ph-lock", "Bras tendus"), phase("ph-end", "Fin de série"),
        ), listOf(
            fault("SAGGING_HIPS", "err-sag"), fault("PIKED_HIPS", "err-pike"), fault("HEAD_DROPPED", "err-head"), fault("ELBOWS_FLARED", null),
        ), listOf("Sol non glissant ; tapis pour les genoux en version sur les genoux.", "Si vous ne pouvez plus remonter : posez la poitrine au sol, puis les genoux, et relevez-vous."), geometric = false),
        prior("deadlift", "Soulevé de terre à la barre.", PedagogyLoad.KILOGRAMS_BAR, listOf(
            phase("ph-setup", "Installation"), phase("ph-start", "Départ au sol"), phase("ph-pull", "Montée"),
            phase("ph-lockout", "Verrouillage"), phase("ph-lower", "Retour au sol"), phase("ph-rack", "Fin de série"),
        ), listOf(
            fault("HIPS_SHOOT_UP", "err-hips-up"), fault("BAR_AWAY_FROM_LEGS", "err-bar-away"), fault("LOCKOUT_HYPEREXTENSION", "err-lockout"),
        ), listOf("Barre à environ 22 cm du sol : disques de 45 cm ou cales.", "Si la barre ne décolle pas dos plat : reposez-la, la série est terminée."), geometric = false),
        prior("bar_row", "Rowing barre buste penché.", PedagogyLoad.KILOGRAMS_BAR, listOf(
            phase("ph-setup", "Installation"), phase("ph-start", "Bras allongés"), phase("ph-up", "Tirage"),
            phase("ph-top", "Haut"), phase("ph-down", "Descente"), phase("ph-lock", "Bras tendus"), phase("ph-end", "Fin"),
        ), listOf(fault("ROUNDED_BACK", "err-round")), listOf("Matériel stable, charge confirmée.", "Reposer la charge ou le corps en sécurité, puis s'arrêter."), geometric = false),
        prior("bar_rdl", "Soulevé de terre roumain à la barre.", PedagogyLoad.KILOGRAMS_BAR, listOf(
            phase("ph-setup", "Installation"), phase("ph-start", "Départ"), phase("ph-down", "Descente"),
            phase("ph-bottom", "Bas"), phase("ph-up", "Montée"), phase("ph-lock", "Verrouillage"), phase("ph-end", "Fin de série"),
        ), listOf(fault("ROUNDED_BACK", "err-round"), fault("BAR_AWAY_FROM_LEGS", "err-bar")), listOf("Charge confirmée ; colliers.", "Plier davantage les genoux et poser la barre."), geometric = false),
        proposed("farmer", "L-CL-47", "Porter une charge dans chaque main, kg par main quand la séance le prescrit.", PedagogyLoad.KILOGRAMS_PER_HAND, listOf(
            phase("ph-setup", "Installation"), phase("ph-start", "Appui gauche"), phase("ph-step", "Pas droit"),
            phase("ph-mid", "Appui du pas"), phase("ph-back", "Progression"), phase("ph-lock", "Appui gauche (cycle)"), phase("ph-end", "Fin"),
        ), listOf(variant("farmer", "DUMBBELLS", "Haltères (kg/main)"), variant("front_plank", "BODYWEIGHT", "Planche")),
            listOf(fault("TORSO_COLLAPSE", "err-lean")),
            listOf("Charges symétriques (même kg/main).", "Poser dès que la prise lâche ou que le buste penche.")),
        proposed("db_step_up", "L-CL-47", "Monter sur une box basse en poussant dans le pied d'appui. Charge en kg par main selon la prescription.", PedagogyLoad.KILOGRAMS_PER_HAND, listOf(
            phase("ph-setup", "Installation"), phase("ph-start", "Appui"), phase("ph-up", "Poussée"),
            phase("ph-top", "Debout sur la marche"), phase("ph-down", "Descente contrôlée"), phase("ph-lock", "Retour"), phase("ph-end", "Fin"),
        ), listOf(variant("db_step_up", "DUMBBELLS", "Haltères (kg/main)"), variant("step_up", "EASIER", "Step-up sans charge")),
            listOf(fault("TORSO_COLLAPSE", "err-lean")),
            listOf("Box stable et basse.", "Pied entier sur la marche.")),
        proposed("bear_crawl", "L-CL-47", "Locomotion quadrupédique, genoux décollés. Poids du corps.", PedagogyLoad.BODYWEIGHT, listOf(
            phase("ph-setup", "Installation"), phase("ph-start", "Quatre points"), phase("ph-step", "Pas croisé"),
            phase("ph-next", "Cycle suivant"), phase("ph-end", "Fin"),
        ), listOf(variant("bear_crawl", "BODYWEIGHT", "Bear crawl poids du corps")),
            listOf(fault("SAGGING_HIPS", "err-sag"), fault("PIKED_HIPS", "err-pike")),
            listOf("Échauffer les poignets.", "Arrêter si douleur de poignet.")),
        proposed("hanging_knee", "L-CL-47", "Suspendu à la barre, genoux devant soi, sans traction déguisée. Poids du corps.", PedagogyLoad.BODYWEIGHT, listOf(
            phase("ph-setup", "Installation"), phase("ph-start", "Suspension"), phase("ph-up", "Montée"),
            phase("ph-top", "Haut"), phase("ph-down", "Descente"), phase("ph-lock", "Retour"), phase("ph-end", "Sortie"),
        ), listOf(variant("hanging_knee", "BODYWEIGHT", "Relevé de genoux"), variant("dead_hang", "ALTERNATIVE", "Dead hang")),
            listOf(fault("KIPPING", "err-kip"), fault("HALF_REP_PULL", "err-half")),
            listOf("Barre solide.", "Pieds sur la marche avant de lâcher.")),
        reserved("burpee", "Enchaînement poids du corps : debout, planche, pompe, pieds ramenés, saut.", PedagogyLoad.BODYWEIGHT, listOf(
            phase("ph-setup", "Installation"), phase("ph-start", "Debout"), phase("ph-hands", "Mains au sol"),
            phase("ph-plank", "Planche"), phase("ph-push", "Pompe basse"), phase("ph-in", "Pieds ramenés"), phase("ph-jump", "Saut"), phase("ph-end", "Fin"),
        ), listOf(fault("PIKED_HIPS", "err-pike"), fault("SAGGING_HIPS", "err-sag")),
            listOf("Sol non glissant.", "S'arrêter si douleur d'épaule ou de poignet."),
            "Transitions autour de 0,25 et 0,72 : cheville, plant et morphologie des mains et des pieds encore approximatifs. Réservé jusqu'à correction démontrée."),
        reserved("bulgarian_split", "Fente, pied arrière sur un banc. Charge en kg par main si la séance le prescrit.", PedagogyLoad.KILOGRAMS_PER_HAND, listOf(
            phase("ph-setup", "Installation"), phase("ph-start", "Debout"), phase("ph-down", "Descente"),
            phase("ph-bottom", "Bas"), phase("ph-up", "Poussée"), phase("ph-lock", "Haut"), phase("ph-end", "Fin"),
        ), listOf(fault("TORSO_COLLAPSE", "err-torso"), fault("HEELS_UP", "err-heel")),
            listOf("Banc stable.", "Reposer le pied arrière au sol si l'équilibre part."),
            "Faute HEELS_UP : contact résiduel hors borne. Réservé jusqu'à correction démontrée."),
        reserved("box_jump", "Saut bilatéral sur une box. Ce n'est pas un step-up. Poids du corps.", PedagogyLoad.BODYWEIGHT, listOf(
            phase("ph-setup", "Installation"), phase("ph-start", "Départ"), phase("ph-flex", "Flexion"),
            phase("ph-takeoff", "Impulsion"), phase("ph-flight", "Vol"), phase("ph-land", "Réception"),
            phase("ph-stand", "Stabilisation"), phase("ph-end", "Descente"),
        ), listOf(fault("TORSO_COLLAPSE", "err-collapse"), fault("HEELS_UP", "err-heels")),
            listOf("Box stable.", "Redescendre en step-down."),
            "Faute TORSO_COLLAPSE au départ : contact hors borne. Réservé jusqu'à correction démontrée."),
    )

    private val DEFERRED = listOf(
        DeferredGuide("leg_press", "L-CL-37", "Machine. Pas de motion du registre admis dans le lot L-CL-47."),
        DeferredGuide("lat_pulldown", "L-CL-37", "Machine. Pas de motion du registre admis dans le lot L-CL-47."),
        DeferredGuide("sled_push", "L-CL-45", "Candidat. Pas admis dans le lot L-CL-47."),
        DeferredGuide("sled_pull", "L-CL-45", "Candidat. Pas admis dans le lot L-CL-47."),
        DeferredGuide("dead_hang", "historique", "Réserve de suspension. Pas admis dans le lot L-CL-47."),
        DeferredGuide("reverse_lunge", "L-CL-37", "JSON déjà complet, pas de correction structurelle dans L-CL-47."),
        DeferredGuide("strict_press", "L-CL-37", "JSON déjà complet, pas de correction structurelle dans L-CL-47."),
        DeferredGuide("hip_thrust", "L-CL-37", "JSON déjà complet, pas de correction structurelle dans L-CL-47."),
        DeferredGuide("front_plank", "L-CL-37", "JSON déjà complet, pas de correction structurelle dans L-CL-47."),
        DeferredGuide("dips", "L-CL-37", "JSON déjà complet, pas de correction structurelle dans L-CL-47."),
        DeferredGuide("goblet_squat", "L-CL-37", "JSON déjà complet, pas de correction structurelle dans L-CL-47."),
    )

    private fun prior(id: String, summary: String, load: PedagogyLoad, phases: List<PedagogyPhase>, faults: List<PedagogyFault>, safety: List<String>, geometric: Boolean) =
        PedagogyContract(id, "L-CL-40", PedagogyStatus.REGISTERED_PRIOR, summary, load, phases, emptyList(), faults, safety, geometric, null, SOURCE_COMMIT, SOURCE_PR)

    private fun proposed(id: String, lot: String, summary: String, load: PedagogyLoad, phases: List<PedagogyPhase>, variants: List<PedagogyVariant>, faults: List<PedagogyFault>, safety: List<String>) =
        PedagogyContract(id, lot, PedagogyStatus.ADMISSION_PROPOSED, summary, load, phases, variants, faults, safety, geometricDefect = false, reserveReasonFr = null, SOURCE_COMMIT, SOURCE_PR)

    private fun reserved(id: String, summary: String, load: PedagogyLoad, phases: List<PedagogyPhase>, faults: List<PedagogyFault>, safety: List<String>, reason: String) =
        PedagogyContract(id, "L-CL-47", PedagogyStatus.RESERVED, summary, load, phases, emptyList(), faults, safety, geometricDefect = true, reserveReasonFr = reason, SOURCE_COMMIT, SOURCE_PR)

    private fun phase(id: String, label: String) = PedagogyPhase(id, label)
    private fun fault(name: String, guideErrorId: String?) = PedagogyFault(name, guideErrorId)
    private fun variant(catalogId: String?, kind: String, name: String) = PedagogyVariant(catalogId, kind, name)
}

enum class PedagogyStatus { ADMISSION_PROPOSED, RESERVED, REGISTERED_PRIOR }

enum class PedagogyLoad { KILOGRAMS_BAR, KILOGRAMS_PER_HAND, BODYWEIGHT }

data class PedagogyPhase(val id: String, val labelFr: String)

data class PedagogyVariant(val catalogId: String?, val kind: String, val nameFr: String)

data class PedagogyFault(val name: String, val guideErrorId: String?)

data class PedagogyContract(
    val exerciseId: String,
    val lot: String,
    val status: PedagogyStatus,
    val summaryFr: String,
    val load: PedagogyLoad,
    val phases: List<PedagogyPhase>,
    val variants: List<PedagogyVariant>,
    val drawableFaults: List<PedagogyFault>,
    val safetyFr: List<String>,
    val geometricDefect: Boolean,
    val reserveReasonFr: String?,
    val sourceCommit: String,
    val sourcePr: Int,
) {
    /** Un statut réservé n'est pas un guide receivable. Une dose Hyrox peut exister à côté. */
    val guideAvailable: Boolean get() = status == PedagogyStatus.REGISTERED_PRIOR

    val availabilityFr: String
        get() = when (status) {
            PedagogyStatus.RESERVED ->
                "Guide non disponible : statut réservé. Une dose peut exister sans guide."
            PedagogyStatus.ADMISSION_PROPOSED ->
                "Guide proposé à l'admission. La réception en production n'est pas faite."
            PedagogyStatus.REGISTERED_PRIOR ->
                "Guide du registre antérieur, cité depuis la source lue."
        }
}

data class GuideOffer(
    val exerciseId: String,
    val status: PedagogyStatus?,
    val guideAvailable: Boolean,
    val incompatibleRules: List<String>,
    val whyFr: String,
)

data class DeferredGuide(val exerciseId: String, val lot: String, val reasonFr: String)

data class PedagogyReception(
    val sourceCommit: String,
    val sourceBranch: String,
    val sourcePr: Int,
    val readOnly: Boolean,
    val reimported: Boolean,
    val contracts: List<PedagogyContract>,
    val deferred: List<DeferredGuide>,
)

data class BoundPedagogyContract(val contract: PedagogyContract, val inPack: Boolean)
