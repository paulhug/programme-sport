package com.programmesport.visual.guide

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/**
 * Guide pédagogique d'un exercice : de quoi l'exécuter seul, sans coach. Données (JSON, une ressource
 * par exercice) et non code : le même schéma sert aux cinq références et au catalogue entier.
 *
 * Trois principes :
 * - **Chaque consigne est ancrée** sur un repère du corps ou du matériel ([Anchor]) : le visuel la
 *   montre à l'endroit dont elle parle, et le toucher de ce repère la retrouve.
 * - **Ce qui est mesurable est vérifié** ([RigCheck]) : « avant-bras verticaux en bas », « barre
 *   au-dessus du milieu du pied »… sont contrôlés sur la posture dessinée. Une illustration qui
 *   contredirait sa propre consigne fait échouer les tests.
 * - **Complétude imposée** ([GuideTopic]) : chaque sujet de la liste est traité, ou déclaré sans objet
 *   avec une raison. C'est le standard minimal de toute nouvelle fiche.
 *
 * Synthèse de repères d'entraînement usuels, **non relue par un professionnel** : la provenance le dit,
 * l'interface aussi. La prescription de la séance (charge, tempo, repos, RIR) prime toujours sur les
 * repères génériques d'un guide.
 */
@Serializable
data class ExerciseGuide2027(
    val schema: Int,
    /** Identifiant du catalogue de Work (`content/base-fr.json`). */
    val exerciseId: String,
    val nameFr: String,
    val summaryFr: String,
    val levelFr: String,
    val equipmentFr: List<String>,
    val provenance: GuideProvenance,
    /** Installation, dans l'ordre où on la fait. */
    val setup: List<Cue>,
    /** Consignes d'exécution, par région du corps. */
    val cues: List<Cue>,
    /** Étapes du mouvement, dans l'ordre d'exécution (pas forcément l'ordre des phases du rig). */
    val phases: List<GuidePhase>,
    val tempo: TempoGuide,
    val errors: List<CommonError>,
    val sensations: Sensations,
    /** Rôle de chaque muscle dans CE mouvement (les rôles principal/secondaire/stabilisateur viennent du moteur anatomique). */
    val muscleRolesFr: Map<String, String>,
    val joints: List<JointAttention>,
    val safety: SafetyGuide,
    val variants: List<Variant>,
    /** Sujets sans objet pour cet exercice, avec la raison (jamais un oubli silencieux). */
    val notApplicable: Map<GuideTopic, String> = emptyMap(),
) {
    fun cue(id: String): Cue? = (setup + cues).firstOrNull { it.id == id }

    /** Phase du rig de la vue « Installation » : celle de l'étape d'installation, sinon du départ, sinon 0. */
    val setupRigAt: Float get() = phases.firstOrNull { it.stage == Stage.SETUP }?.rigAt
        ?: phases.firstOrNull { it.stage == Stage.START }?.rigAt ?: 0f

    /** Phase la plus exigeante montrée par défaut en exécution : le bas du mouvement, ou le départ au sol. */
    val showcaseRigAt: Float get() = phases.firstOrNull { it.stage == Stage.BOTTOM }?.rigAt
        ?: phases.firstOrNull { it.stage == Stage.TOP_PAUSE }?.rigAt ?: phases.firstOrNull { it.stage == Stage.START }?.rigAt ?: 1f
    fun error(id: String): CommonError? = errors.firstOrNull { it.id == id }

    /** Toutes les consignes (installation puis exécution) qui parlent d'un repère. */
    fun cuesAt(anchor: Anchor): List<Cue> = (setup + cues).filter { it.anchor == anchor }

    /** Consignes actives à une étape du mouvement (installation incluse au départ). */
    fun cuesFor(stage: Stage): List<Cue> = (setup.takeIf { stage == Stage.SETUP } ?: emptyList()) + cues.filter { stage in it.stages || Stage.ALL in it.stages }

    /** Sujets traités : ceux portés par une consigne, plus les blocs structurés. */
    fun coveredTopics(): Set<GuideTopic> = buildSet {
        (setup + cues).forEach { add(it.topic) }
        phases.forEach { p ->
            add(GuideTopic.PHASES)
            when (p.stage) {
                Stage.ECCENTRIC -> add(GuideTopic.ECCENTRIC)
                Stage.CONCENTRIC -> add(GuideTopic.CONCENTRIC)
                Stage.BOTTOM, Stage.TOP_PAUSE -> add(GuideTopic.PAUSE)
                Stage.LOCKOUT -> add(GuideTopic.LOCKOUT)
                else -> {}
            }
            if (p.breathing != null) add(GuideTopic.BREATHING)
        }
        if (tempo.eccentricS != null || tempo.noteFr.isNotBlank()) { add(GuideTopic.TEMPO); add(GuideTopic.RHYTHM) }
        if (errors.isNotEmpty()) add(GuideTopic.COMMON_ERRORS)
        if (errors.isNotEmpty() && errors.all { it.fixFr.isNotBlank() }) add(GuideTopic.CORRECTIONS)
        if (errors.any { it.severity == Severity.STOP }) add(GuideTopic.STOP_SIGNAL)
        if (sensations.expectedFr.isNotEmpty()) { add(GuideTopic.EXPECTED_SENSATIONS); add(GuideTopic.WHAT_SHOULD_WORK) }
        if (sensations.mustNotHurtFr.isNotEmpty()) add(GuideTopic.MUST_NOT_HURT)
        if (muscleRolesFr.isNotEmpty()) add(GuideTopic.MUSCLES)
        if (joints.isNotEmpty()) add(GuideTopic.CRITICAL_JOINTS)
        if (safety.setupFr.isNotEmpty() || safety.failureFr.isNotEmpty()) add(GuideTopic.SAFETY)
        if (safety.aloneFr.isNotEmpty()) add(GuideTopic.TRAINING_ALONE)
        if (variants.any { it.kind == VariantKind.EASIER }) add(GuideTopic.EASIER_VARIANT)
        if (variants.any { it.kind in setOf(VariantKind.MACHINE, VariantKind.DUMBBELLS, VariantKind.BAND, VariantKind.BODYWEIGHT) }) add(GuideTopic.EQUIPMENT_VARIANTS)
        addAll(notApplicable.keys)
    }

    fun missingTopics(): Set<GuideTopic> = GuideTopic.entries.toSet() - coveredTopics()

    companion object {
        const val SCHEMA = 1
        private val json = Json { ignoreUnknownKeys = false; isLenient = false }

        fun parse(text: String): ExerciseGuide2027 = json.decodeFromString(serializer(), text).also {
            require(it.schema == SCHEMA) { "Schéma de guide ${it.schema} inattendu (attendu $SCHEMA)" }
        }
    }
}

/** Les sujets qu'un pratiquant seul doit trouver dans une fiche (mandat du propriétaire, §5). */
@Serializable
enum class GuideTopic(val labelFr: String) {
    PLACEMENT("Placement initial"), GRIP("Prise"), FEET("Pieds"), HANDS("Mains"), WRISTS("Poignets"), ELBOWS("Coudes"),
    SHOULDERS("Épaules"), SCAPULAE("Omoplates"), BACK("Dos"), PELVIS("Bassin"), GAZE("Regard"), BREATHING("Respiration"),
    BRACING("Gainage"), TRAJECTORY("Trajectoire"), AMPLITUDE("Amplitude"), RHYTHM("Rythme"), TEMPO("Tempo"),
    PHASES("Étapes du mouvement"), ECCENTRIC("Phase descendante"), CONCENTRIC("Phase montante"), PAUSE("Pause éventuelle"),
    LOCKOUT("Verrouillage"), COMMON_ERRORS("Erreurs fréquentes"), CORRECTIONS("Corrections"),
    EXPECTED_SENSATIONS("Sensations attendues"), MUSCLES("Muscles et rôles"), CRITICAL_JOINTS("Articulations critiques"),
    SAFETY("Sécurité"), TRAINING_ALONE("Risques quand on s'entraîne seul"), EASIER_VARIANT("Variante plus simple"),
    EQUIPMENT_VARIANTS("Variantes machine, haltères, élastique"), STOP_SIGNAL("Erreur qui impose l'arrêt ou une charge plus légère"),
    WHAT_SHOULD_WORK("Ce qui doit travailler"), MUST_NOT_HURT("Ce qui ne doit pas faire mal"),
}

@Serializable
data class GuideProvenance(val kind: ProvenanceKind, val noteFr: String, val reviewedBy: String? = null)

@Serializable
enum class ProvenanceKind { SYNTHESIS_UNREVIEWED, REVIEWED_BY_PROFESSIONAL }

/** Étape du mouvement à laquelle une consigne s'applique. */
@Serializable
enum class Stage(val labelFr: String) {
    SETUP("Installation"), START("Départ"), ECCENTRIC("Descente"), BOTTOM("Bas du mouvement"), CONCENTRIC("Montée"),
    LOCKOUT("Verrouillage"), TOP_PAUSE("Pause en haut"), RACK("Fin de série"), ALL("Toute la répétition"),
}

/** Repères du corps et du matériel, placés par le rig de profil (ou par une vignette de détail). */
@Serializable
enum class Anchor(val labelFr: String) {
    HEAD("tête"), EYES("regard"), CHIN("menton"), NECK("nuque"), SHOULDER("épaule"), SCAPULA("omoplates"), UPPER_BACK("haut du dos"),
    CHEST("poitrine"), CHEST_CONTACT("point de contact"), LOWER_BACK("bas du dos"), ABDOMEN("ventre"), PELVIS("bassin"),
    GLUTES("fessiers"), KNEE("genou"), SHIN("tibia"), ANKLE("cheville"), FOOT("milieu du pied"), HEEL("talon"), TOES("orteils"),
    ELBOW("coude"), FOREARM("avant-bras"), WRIST("poignet"), HAND("main"), BAR("barre"), HOOKS("crochets"), SAFETY("sécurités"), BENCH("banc"),
    FLOOR("sol"),
}

/** Consigne : courte (superposée au visuel), détaillée (fiche), et pourquoi (ce qu'elle protège ou permet). */
@Serializable
data class Cue(
    val id: String,
    val topic: GuideTopic,
    val stages: List<Stage>,
    val shortFr: String,
    val detailFr: String,
    val whyFr: String,
    val anchor: Anchor? = null,
    /** Vignette de détail qui montre cette consigne mieux que le profil (vue de dessus, de face, gros plan). */
    val inset: InsetKind? = null,
    val check: RigCheck? = null,
)

/**
 * Contrôle mesurable sur la posture dessinée par le rig de profil, à une phase donnée (0 = départ du
 * rig, 1 = position finale). Distances en millimètres (personne de 1,80 m), angles en degrés.
 */
@Serializable
data class RigCheck(val kind: CheckKind, val at: Float, val a: Anchor, val b: Anchor? = null, val c: Anchor? = null, val min: Float, val max: Float)

@Serializable
enum class CheckKind {
    /** Écart horizontal a.x − b.x (mm, positif vers les pieds au banc, vers l'avant debout). */
    HORIZONTAL_OFFSET,
    /** Écart vertical b.y − a.y (mm, positif quand a est AU-DESSUS de b). */
    HEIGHT_ABOVE,
    /** Angle du segment a→b par rapport à la verticale (degrés, 0 = vertical). */
    SEGMENT_FROM_VERTICAL,
    /** Plus grand écart de b à la droite a–c (mm) : alignement de trois repères. */
    COLLINEAR,
}

/** Étape du guide, liée à une phase du rig pour l'illustrer et à la respiration. */
@Serializable
data class GuidePhase(
    val id: String,
    val stage: Stage,
    /** Phase du rig à montrer (0..1), ou null pour une étape sans posture propre (installation). */
    val rigAt: Float? = null,
    val labelFr: String,
    val cueFr: String,
    val breathing: Breathing? = null,
    val durationHintFr: String? = null,
)

@Serializable
enum class Breathing(val labelFr: String) { INHALE("Inspirer"), HOLD("Garder l'air, gainé"), EXHALE("Souffler"), FREE("Respiration libre") }

/**
 * Repères de tempo, en secondes. **Jamais une prescription** : quand la séance prescrit un tempo, c'est
 * lui qui s'affiche (`TempoSpec` du moteur) ; ces valeurs servent à l'animation et à l'apprentissage.
 */
@Serializable
data class TempoGuide(
    val eccentricS: List<Float>? = null,
    val bottomPauseS: List<Float>? = null,
    val concentricFr: String,
    val topPauseS: List<Float>? = null,
    val noteFr: String,
)

@Serializable
enum class Severity(val labelFr: String) {
    /** Corriger à la répétition suivante. */
    CORRECT("À corriger"),
    /** Signe que la charge dépasse la technique : alléger. */
    REDUCE_LOAD("Alléger la charge"),
    /** Arrêter la série (douleur, perte de contrôle, danger). */
    STOP("Arrêter"),
}

@Serializable
data class CommonError(
    val id: String,
    val titleFr: String,
    val region: Anchor,
    val stages: List<Stage>,
    /** Ce qu'on voit ou ressent. */
    val seeFr: String,
    /** Pourquoi c'est un problème. */
    val riskFr: String,
    /** La correction, formulée comme une consigne. */
    val fixFr: String,
    val severity: Severity,
    /** Posture fautive dessinable de profil (fantôme superposé), sinon vignette, sinon texte seul. */
    val fault: FaultKind? = null,
    val inset: InsetKind? = null,
    /**
     * Où, dans l'étape en mouvement, l'erreur se voit le mieux (fraction 0–1 de l'étape) ; 6/10 par défaut. Les hanches
     * qui montent seules se voient au décollage, pas près du verrouillage.
     */
    val moment: Float? = null,
)

/** Fautes que le rig sait dessiner de profil, en fantôme contre la posture juste. */
@Serializable
enum class FaultKind {
    HIPS_OFF_BENCH, HEAD_LIFTED, BAR_TOO_HIGH, BAR_TOO_LOW, FEET_UNSTABLE,
    ROUNDED_BACK, HIPS_SHOOT_UP, BAR_AWAY_FROM_LEGS, LOCKOUT_HYPEREXTENSION,
    KIPPING, HALF_REP_PULL, HEAD_FORWARD_CHIN,
    SAGGING_HIPS, PIKED_HIPS, HEAD_DROPPED,
    HEELS_UP, TORSO_COLLAPSE,
}

/** Vignettes de détail : ce que la vue de profil ne peut pas montrer (vue de dessus, de face, de dos, gros plan). */
@Serializable
enum class InsetKind(val titleFr: String) {
    BENCH_WRIST("Poignet et barre"), BENCH_ELBOWS_TOP("Coudes, vus de dessus"), BENCH_GRIP_WIDTH("Largeur de prise, de face"),
    BENCH_SCAPULAE("Omoplates sur le banc"), BENCH_SAFETIES("Rack et sécurités"),
    DEADLIFT_STANCE("Pieds et prise, de face"), DEADLIFT_BAR_OVER_FOOT("Barre et pied, de dessus"),
    PULLUP_GRIP("Prise, de face"), PULLUP_SCAPULAE("Épaules engagées, de dos"),
    PUSHUP_HANDS("Mains et coudes, de dessus"),
    SQUAT_STANCE("Pieds, de dessus"), SQUAT_KNEES("Genoux dans l'axe, de face"),
}

@Serializable
data class Sensations(val expectedFr: List<String>, val mustNotHurtFr: List<String>)

@Serializable
data class JointAttention(val code: String, val labelFr: String, val attentionFr: String, val anchor: Anchor)

@Serializable
data class SafetyGuide(
    /** Matériel et réglages avant la première répétition. */
    val setupFr: List<String>,
    /** Risques propres à l'entraînement sans partenaire, et parades. */
    val aloneFr: List<String>,
    /** Que faire si une répétition échoue. */
    val failureFr: List<String>,
)

@Serializable
enum class VariantKind(val labelFr: String) {
    EASIER("Plus simple"), MACHINE("Machine"), DUMBBELLS("Haltères"), BAND("Élastique"), BODYWEIGHT("Poids du corps"),
    ALTERNATIVE("Autre accent"), HARDER("Plus difficile"),
}

@Serializable
data class Variant(
    val kind: VariantKind,
    val nameFr: String,
    val whyFr: String,
    /** Identifiant du catalogue de Work quand la variante y existe ; null = hors catalogue (dit tel quel). */
    val catalogId: String? = null,
)
