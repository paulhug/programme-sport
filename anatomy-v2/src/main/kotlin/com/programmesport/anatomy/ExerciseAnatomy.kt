package com.programmesport.anatomy

/**
 * Lien exercice → muscles → articulations, pour chaque identifiant du catalogue de Work.
 *
 * C'est une description anatomique (qui travaille, qui stabilise, quelles articulations bougent
 * sous charge), **pas** une règle de restriction : les restrictions de Work restent calculées sur
 * `Exercise.zones` par `BodyLocation.affects`. Quand ce mapping nomme une articulation absente des
 * zones du catalogue, l'écart est rapporté (docs/contracts/ANATOMY-CATALOGUE-DISCREPANCIES.md) au
 * lieu d'être aligné en silence.
 */
enum class MuscleRole(val labelFr: String) {
    PRIMARY("Muscle principal"),
    SECONDARY("Muscle secondaire"),
    STABILIZER("Stabilisateur"),
}

enum class MovementPattern(val labelFr: String) {
    SQUAT("Squat"),
    HINGE("Charnière de hanche"),
    LUNGE("Fente"),
    STEP_UP("Montée"),
    HIP_EXTENSION("Extension de hanche"),
    HIP_ABDUCTION("Abduction de hanche"),
    HIP_ADDUCTION("Adduction de hanche"),
    KNEE_FLEXION("Flexion du genou"),
    KNEE_EXTENSION("Extension du genou"),
    CALF_RAISE("Extension de cheville"),
    HORIZONTAL_PUSH("Poussée horizontale"),
    VERTICAL_PUSH("Poussée verticale"),
    HORIZONTAL_PULL("Tirage horizontal"),
    VERTICAL_PULL("Tirage vertical"),
    ELBOW_FLEXION("Flexion du coude"),
    ELBOW_EXTENSION("Extension du coude"),
    SHOULDER_ISOLATION("Isolation de l'épaule"),
    CHEST_ISOLATION("Isolation des pectoraux"),
    GRIP("Préhension et avant-bras"),
    CARRY("Portage"),
    CORE_ANTI_EXTENSION("Gainage anti-extension"),
    CORE_ANTI_ROTATION("Gainage anti-rotation"),
    CORE_ANTI_LATERAL_FLEXION("Gainage anti-inclinaison"),
    CORE_FLEXION("Flexion du tronc"),
    CORE_EXTENSION("Extension du tronc"),
    ROTATION("Rotation du tronc"),
    OLYMPIC_LIFT("Haltérophilie"),
    THROW("Lancer"),
    JUMP("Saut"),
    GYMNASTICS("Gymnastique"),
    FULL_BODY("Corps entier"),
    LOCOMOTION("Marche et course"),
    CYCLICAL_CARDIO("Cardio cyclique"),
    MOBILITY("Mobilité"),
    BREATHING("Respiration"),
}

data class ExerciseAnatomy(
    val exerciseId: String,
    val pattern: MovementPattern,
    val muscles: Map<StructureId, MuscleRole>,
    /** Articulations mobilisées ou chargées par le mouvement. */
    val joints: Set<StructureId>,
) {
    fun withRole(role: MuscleRole): List<StructureId> = muscles.filterValues { it == role }.keys.toList()
}

object ExerciseAnatomyCatalogV2 {
    private val M = mapOf(
        "pecC" to "pectoralis_major_clavicular", "pecS" to "pectoralis_major_sternal", "pec" to "pectoralis_major",
        "dA" to "deltoid_anterior", "dL" to "deltoid_lateral", "dP" to "deltoid_posterior",
        "tri" to "triceps_brachii", "bi" to "biceps_brachii", "brach" to "brachialis", "brr" to "brachioradialis",
        "ff" to "forearm_flexors", "fe" to "forearm_extensors", "hand" to "hand_intrinsics",
        "lat" to "latissimus_dorsi", "tm" to "teres_major", "tU" to "trapezius_upper", "tM" to "trapezius_middle",
        "tL" to "trapezius_lower", "rh" to "rhomboids", "rc" to "rotator_cuff", "inf" to "infraspinatus",
        "ser" to "serratus_anterior", "lev" to "levator_scapulae",
        "es" to "erector_spinae", "mf" to "multifidus", "ql" to "quadratus_lumborum",
        "ra" to "rectus_abdominis", "eo" to "external_oblique", "io" to "internal_oblique",
        "ta" to "transversus_abdominis", "dia" to "diaphragm",
        "gmax" to "gluteus_maximus", "gmed" to "gluteus_medius", "gmin" to "gluteus_minimus",
        "rot" to "deep_hip_rotators", "ip" to "iliopsoas", "tfl" to "tensor_fasciae_latae", "sar" to "sartorius",
        "add" to "adductors", "quad" to "quadriceps", "rf" to "rectus_femoris", "vl" to "vastus_lateralis",
        "vm" to "vastus_medialis", "ham" to "hamstrings", "bf" to "biceps_femoris", "mh" to "medial_hamstrings",
        "gas" to "gastrocnemius", "sol" to "soleus", "tib" to "tibialis_anterior", "fib" to "fibularis",
        "tp" to "tibialis_posterior", "foot" to "foot_intrinsics",
    )
    private val J = mapOf(
        "sh" to "shoulder", "st" to "scapulothoracic", "ac" to "acromioclavicular", "el" to "elbow", "wr" to "wrist",
        "ha" to "hand", "ts" to "thoracic_spine", "ls" to "lumbar_spine", "si" to "sacroiliac", "hip" to "hip",
        "kn" to "knee", "pf" to "patellofemoral", "an" to "ankle", "ft" to "foot",
    )

    private fun ids(spec: String, table: Map<String, String>, factory: (String) -> StructureId) =
        spec.split(' ').filter { it.isNotBlank() }.map { factory(requireNotNull(table[it]) { "Abréviation inconnue : $it" }) }

    private fun e(id: String, pattern: MovementPattern, p: String, s: String = "", st: String = "", j: String) = ExerciseAnatomy(
        id, pattern,
        linkedMapOf<StructureId, MuscleRole>().apply {
            ids(st, M, StructureId::muscle).forEach { put(it, MuscleRole.STABILIZER) }
            ids(s, M, StructureId::muscle).forEach { put(it, MuscleRole.SECONDARY) }
            ids(p, M, StructureId::muscle).forEach { put(it, MuscleRole.PRIMARY) }
        },
        ids(j, J, StructureId::joint).toSet(),
    )

    private val P = MovementPattern.entries.associateBy { it.name }
    private fun pt(name: String) = P.getValue(name)

    val entries: List<ExerciseAnatomy> = listOf(
        e("walk", pt("LOCOMOTION"), "gas sol gmed", "gmax quad ham ip tib", "ra eo es", j = "hip kn an ft"),
        e("run", pt("LOCOMOTION"), "gas sol quad gmax ham", "ip gmed tib add", "ra eo es ta", j = "hip kn an ft"),
        e("wall_pushup", pt("HORIZONTAL_PUSH"), "pecS dA tri", "pecC ser", "ra ta", j = "sh st el wr"),
        e("pushup", pt("HORIZONTAL_PUSH"), "pecS pecC tri dA", "ser", "ra ta eo gmax", j = "sh st el wr"),
        e("squat", pt("SQUAT"), "quad gmax", "add ham sol", "es ra ta", j = "hip kn an"),
        e("bridge", pt("HIP_EXTENSION"), "gmax ham", "es add", "ra ta", j = "hip ls"),
        e("dead_bug", pt("CORE_ANTI_EXTENSION"), "ra ta", "eo io ip", "dia", j = "ls hip"),
        e("side_plank", pt("CORE_ANTI_LATERAL_FLEXION"), "eo io ql", "gmed ta", "dA ser rc", j = "ls hip sh st"),
        e("ankle", pt("MOBILITY"), "sol gas", "tib", j = "an ft"),
        e("hip90", pt("MOBILITY"), "rot gmed", "add ip gmin", j = "hip"),
        e("thoracic", pt("MOBILITY"), "eo io", "pecS es rh", j = "ts st sh"),
        e("wall_slide", pt("MOBILITY"), "ser tL", "tM rc dA", j = "sh st ts"),
        e("hip_stretch", pt("MOBILITY"), "ip rf", "tfl", j = "hip kn"),
        e("breathing", pt("BREATHING"), "dia", "ta", j = ""),
        e("pullup", pt("VERTICAL_PULL"), "lat tm bi", "brach brr rh tL tM dP", "ff ra", j = "sh st el wr"),
        e("scap_pull", pt("VERTICAL_PULL"), "tL lat", "rh tM", "ff", j = "sh st wr"),
        e("bench", pt("HORIZONTAL_PUSH"), "pecS pecC tri dA", "ser", "rc bi", j = "sh st el wr"),
        e("low_row", pt("HORIZONTAL_PULL"), "lat rh tM", "dP bi brach tm", "es ff", j = "sh st el wr ls"),
        e("farmer", pt("CARRY"), "ff tU", "tM eo ql gmed", "ra ta es hand", j = "sh wr ha ls hip"),
        e("calf", pt("CALF_RAISE"), "gas sol", "fib tp", "foot", j = "an ft"),
        e("pallof", pt("CORE_ANTI_ROTATION"), "eo io", "ta ra", "pecS dA rc gmed", j = "ls sh"),
        e("incline_pushup", pt("HORIZONTAL_PUSH"), "pecS pecC tri dA", "ser", "ra ta", j = "sh st el wr"),
        e("knee_pushup", pt("HORIZONTAL_PUSH"), "pecS pecC tri dA", "ser", "ra ta", j = "sh st el wr"),
        e("scap_pushup", pt("HORIZONTAL_PUSH"), "ser", "pecS", "ra ta tri", j = "st wr"),
        e("sit_stand", pt("SQUAT"), "quad gmax", "ham add", "ra es", j = "hip kn an"),
        e("reverse_lunge", pt("LUNGE"), "quad gmax", "add ham gmed", "sol ra eo", j = "hip kn an"),
        e("split_squat", pt("LUNGE"), "quad gmax", "add ham gmed", "sol ra eo", j = "hip kn an"),
        e("lateral_lunge", pt("LUNGE"), "quad gmax add", "gmed ham", "sol", j = "hip kn an"),
        e("step_up", pt("STEP_UP"), "quad gmax", "gmed ham", "sol gas", j = "hip kn an"),
        e("hip_hinge", pt("HINGE"), "ham gmax", "es", "ra ta", j = "hip ls"),
        e("bird_dog", pt("CORE_ANTI_ROTATION"), "es gmax", "mf dP tL", "ra ta eo gmed", j = "ls hip sh"),
        e("front_plank", pt("CORE_ANTI_EXTENSION"), "ra ta", "eo io", "ser dA gmax rf", j = "ls sh st hip"),
        e("shoulder_tap", pt("CORE_ANTI_ROTATION"), "eo io ta", "ra ser", "dA tri rc gmed", j = "ls sh st wr"),
        e("hollow_tuck", pt("CORE_ANTI_EXTENSION"), "ra ta", "eo ip", j = "ls hip"),
        e("single_bridge", pt("HIP_EXTENSION"), "gmax ham", "gmed es", "ra eo", j = "hip ls"),
        e("cat_cow", pt("MOBILITY"), "es ra", "mf", j = "ls ts"),
        e("wrist_rocks", pt("MOBILITY"), "ff fe", j = "wr ha"),
        e("leg_swing", pt("MOBILITY"), "ip ham", "gmax add gmed", j = "hip"),
        e("arm_circle", pt("MOBILITY"), "dL dA dP rc", "tU ser", j = "sh st"),
        e("knee_march", pt("LOCOMOTION"), "ip rf", "gas sol gmed", "ra ta", j = "hip kn an"),
        e("double_calf", pt("CALF_RAISE"), "gas sol", "fib", j = "an ft"),
        e("goblet_squat", pt("SQUAT"), "quad gmax", "add ham", "es ra ta tU ff bi", j = "hip kn an ls"),
        e("db_rdl", pt("HINGE"), "ham gmax", "es add", "ff tU lat", j = "hip ls wr"),
        e("deadlift", pt("HINGE"), "gmax ham quad es", "add lat tU", "ff ra ta", j = "hip kn ls wr"),
        e("db_bench", pt("HORIZONTAL_PUSH"), "pecS pecC tri dA", "ser", "rc bi", j = "sh st el wr"),
        e("db_row", pt("HORIZONTAL_PULL"), "lat rh tM", "tm dP bi brach", "es eo ff", j = "sh st el ls wr"),
        e("lat_pulldown", pt("VERTICAL_PULL"), "lat tm", "bi brach rh tL dP", "ff", j = "sh st el wr"),
        e("leg_press", pt("SQUAT"), "quad gmax", "add ham", "sol", j = "hip kn an ls"),
        e("leg_curl", pt("KNEE_FLEXION"), "ham", "gas", j = "kn hip"),
        e("leg_extension", pt("KNEE_EXTENSION"), "quad", j = "kn pf"),
        e("chest_press", pt("HORIZONTAL_PUSH"), "pecS pecC tri dA", "ser", j = "sh el wr"),
        e("db_press", pt("VERTICAL_PUSH"), "dA dL tri", "tU ser pecC", "ra es rc", j = "sh st el wr ls"),
        e("lateral_raise", pt("SHOULDER_ISOLATION"), "dL", "tU dA ser", "rc", j = "sh st"),
        e("biceps_curl", pt("ELBOW_FLEXION"), "bi brach", "brr", "ff dA", j = "el wr"),
        e("triceps_pushdown", pt("ELBOW_EXTENSION"), "tri", "", "lat ff ra", j = "el sh wr"),
        e("face_pull", pt("HORIZONTAL_PULL"), "dP rc tM rh", "tL bi", j = "sh st el"),
        e("bike_easy", pt("CYCLICAL_CARDIO"), "quad gmax", "ham gas sol ip", j = "hip kn an"),
        e("rower", pt("CYCLICAL_CARDIO"), "quad gmax lat", "ham es rh bi dP", "ra ff", j = "hip kn an ls sh el"),
        e("burpee_step", pt("FULL_BODY"), "quad gmax pecS", "tri dA ra", "ta es", j = "hip kn ls sh el wr"),
        e("burpee", pt("FULL_BODY"), "quad gmax pecS tri", "gas sol dA ra", "ta es", j = "hip kn an ls sh el wr"),
        e("kb_swing", pt("HINGE"), "gmax ham", "es add dA", "ra ta ff lat", j = "hip ls sh wr"),
        e("suitcase", pt("CARRY"), "eo io ql", "ff tU gmed", "ta es", j = "ls hip sh wr ha"),
        e("wall_ball", pt("THROW"), "quad gmax dA dL tri", "ham add pecC tU", "ra es", j = "hip kn an sh el wr"),
        e("sled_push", pt("CARRY"), "quad gmax gas", "ham sol pecS tri dA", "ra ta es", j = "hip kn an ls sh el"),
        e("sled_pull", pt("HORIZONTAL_PULL"), "lat rh bi", "dP brach ff gmax ham", "es ra", j = "sh st el wr ls hip"),
        e("battle_rope", pt("FULL_BODY"), "dA dL", "tri bi ff tU", "ra eo es gmax", j = "sh el wr ls hip"),
        e("back_squat", pt("SQUAT"), "quad gmax", "add ham es", "ra ta sol tU", j = "hip kn an ls sh"),
        e("front_squat", pt("SQUAT"), "quad gmax", "add es", "ra ta tU dA", j = "hip kn an ls sh wr"),
        e("overhead_squat", pt("SQUAT"), "quad gmax", "add es dL tL", "ra ta tri rc ser", j = "hip kn an ls sh st el wr"),
        e("db_front_squat", pt("SQUAT"), "quad gmax", "add es", "ra ta tU dA", j = "hip kn an ls sh"),
        e("sumo_squat", pt("SQUAT"), "quad gmax add", "ham es", "tU ff ra", j = "hip kn an ls"),
        e("zercher_squat", pt("SQUAT"), "quad gmax", "add es bi", "ra ta brach", j = "hip kn an ls el"),
        e("box_squat", pt("SQUAT"), "quad gmax", "add ham es", "ra ta", j = "hip kn an ls sh"),
        e("bar_rdl", pt("HINGE"), "ham gmax", "es add", "ff tU lat", j = "hip kn ls wr"),
        e("sumo_deadlift", pt("HINGE"), "gmax quad add ham", "es tU", "ff lat ra", j = "hip kn ls wr"),
        e("trap_deadlift", pt("HINGE"), "quad gmax ham", "es tU", "ff ra", j = "hip kn ls wr"),
        e("kb_deadlift", pt("HINGE"), "gmax ham quad", "es", "ff", j = "hip kn ls wr"),
        e("single_rdl", pt("HINGE"), "ham gmax", "gmed es", "add ff sol", j = "hip kn ls wr"),
        e("good_morning", pt("HINGE"), "ham gmax es", "add", "ra ta tU", j = "hip kn ls sh"),
        e("walking_lunge", pt("LUNGE"), "quad gmax", "add ham gmed", "sol ra es", j = "hip kn an ls"),
        e("db_lunge", pt("LUNGE"), "quad gmax", "add ham gmed", "sol ff tU", j = "hip kn an ls wr"),
        e("front_rack_lunge", pt("LUNGE"), "quad gmax", "add ham gmed", "sol dA tU ra", j = "hip kn an ls sh wr"),
        e("overhead_lunge", pt("LUNGE"), "quad gmax", "add ham gmed", "sol dL tri rc ser", j = "hip kn an ls sh st el wr"),
        e("bulgarian_split", pt("LUNGE"), "quad gmax", "add ham gmed", "sol ff", j = "hip kn an ls"),
        e("db_step_up", pt("STEP_UP"), "quad gmax", "gmed ham", "sol ff", j = "hip kn an ls"),
        e("cossack", pt("LUNGE"), "quad gmax add", "ham gmed", "sol", j = "hip kn an"),
        e("pistol", pt("SQUAT"), "quad gmax", "add gmed ham", "sol tib ra ip", j = "hip kn an"),
        e("hip_thrust", pt("HIP_EXTENSION"), "gmax", "ham quad add", "es ra", j = "hip kn ls"),
        e("incline_db_bench", pt("HORIZONTAL_PUSH"), "pecC dA tri", "pecS ser", "rc bi", j = "sh st el wr"),
        e("incline_bar_bench", pt("HORIZONTAL_PUSH"), "pecC dA tri", "pecS ser", "rc bi", j = "sh st el wr"),
        e("close_bench", pt("HORIZONTAL_PUSH"), "tri pecS", "dA pecC", "rc", j = "sh el wr"),
        e("floor_press", pt("HORIZONTAL_PUSH"), "pecS tri", "dA pecC", j = "sh el wr"),
        e("db_fly", pt("CHEST_ISOLATION"), "pecS pecC", "dA bi", "rc", j = "sh el"),
        e("pullover", pt("VERTICAL_PULL"), "lat pecS", "tm tri ser", "ra", j = "sh el ls"),
        e("strict_press", pt("VERTICAL_PUSH"), "dA dL tri", "tU ser pecC", "ra ta es gmax rc", j = "sh st el wr ls"),
        e("arnold_press", pt("VERTICAL_PUSH"), "dA dL tri", "tU ser", "rc", j = "sh st el wr"),
        e("landmine_press", pt("VERTICAL_PUSH"), "dA pecC tri", "ser", "eo ra", j = "sh st el wr ls"),
        e("front_raise", pt("SHOULDER_ISOLATION"), "dA", "pecC ser", "tU", j = "sh"),
        e("reverse_fly", pt("SHOULDER_ISOLATION"), "dP", "rh tM inf", "es", j = "sh st"),
        e("bar_row", pt("HORIZONTAL_PULL"), "lat rh tM", "dP bi brach tm", "es ham ff", j = "sh st el wr ls hip"),
        e("chest_row", pt("HORIZONTAL_PULL"), "lat rh tM", "dP bi brach", "ff", j = "sh st el wr"),
        e("tbar_row", pt("HORIZONTAL_PULL"), "lat rh tM", "dP bi brach", "es ff", j = "sh st el wr ls"),
        e("shrug", pt("SHOULDER_ISOLATION"), "tU", "lev", "ff", j = "st wr"),
        e("chinup", pt("VERTICAL_PULL"), "lat bi", "brach tm rh tL", "ra ff", j = "sh st el wr"),
        e("neutral_pullup", pt("VERTICAL_PULL"), "lat bi brr", "brach tm rh", "ff", j = "sh st el wr"),
        e("inverted_row", pt("HORIZONTAL_PULL"), "lat rh tM", "bi dP", "ra gmax es ff", j = "sh st el wr"),
        e("ring_row", pt("HORIZONTAL_PULL"), "lat rh tM", "bi dP", "ra gmax es ff", j = "sh st el wr"),
        e("ring_pushup", pt("HORIZONTAL_PUSH"), "pecS tri dA", "pecC ser", "ra ta rc bi", j = "sh st el wr"),
        e("dips", pt("VERTICAL_PUSH"), "pecS tri", "dA", "rc ra", j = "sh el wr"),
        e("ring_dip", pt("VERTICAL_PUSH"), "pecS tri", "dA", "rc ser ra bi", j = "sh st el wr"),
        e("pike_pushup", pt("VERTICAL_PUSH"), "dA tri", "pecC dL ser", "ra", j = "sh st el wr"),
        e("diamond_pushup", pt("HORIZONTAL_PUSH"), "tri pecS", "dA", "ra ta", j = "sh el wr"),
        e("hack_squat", pt("SQUAT"), "quad", "gmax add", j = "hip kn an"),
        e("smith_squat", pt("SQUAT"), "quad gmax", "add ham", j = "hip kn an ls"),
        e("lying_leg_curl", pt("KNEE_FLEXION"), "ham", "gas", j = "kn hip"),
        e("calf_seated", pt("CALF_RAISE"), "sol", "gas", j = "an kn"),
        e("hip_abduction", pt("HIP_ABDUCTION"), "gmed gmin", "tfl gmax", j = "hip"),
        e("hip_adduction", pt("HIP_ADDUCTION"), "add", j = "hip"),
        e("pec_deck", pt("CHEST_ISOLATION"), "pecS pecC", "dA", j = "sh el"),
        e("reverse_pec_deck", pt("SHOULDER_ISOLATION"), "dP", "rh tM", j = "sh st"),
        e("shoulder_machine", pt("VERTICAL_PUSH"), "dA dL tri", "tU", j = "sh el"),
        e("cable_fly", pt("CHEST_ISOLATION"), "pecS pecC", "dA", "bi", j = "sh el"),
        e("straight_pulldown", pt("VERTICAL_PULL"), "lat", "tm tri", "ra", j = "sh"),
        e("cable_lateral", pt("SHOULDER_ISOLATION"), "dL", "tU", "rc", j = "sh"),
        e("cable_kickback", pt("HIP_EXTENSION"), "gmax", "ham", "es gmed", j = "hip ls"),
        e("cable_crunch", pt("CORE_FLEXION"), "ra", "eo io", j = "ls hip"),
        e("woodchop", pt("ROTATION"), "eo io", "dA ra", "gmed ta", j = "ls hip sh"),
        e("hammer_curl", pt("ELBOW_FLEXION"), "brr brach", "bi", "ff", j = "el wr"),
        e("bar_curl", pt("ELBOW_FLEXION"), "bi brach", "brr", "ff dA", j = "el wr"),
        e("ez_curl", pt("ELBOW_FLEXION"), "bi brach", "brr", "ff dA", j = "el wr"),
        e("preacher_curl", pt("ELBOW_FLEXION"), "brach bi", "brr", j = "el wr"),
        e("incline_curl", pt("ELBOW_FLEXION"), "bi", "brach brr", "dA", j = "el wr sh"),
        e("reverse_curl", pt("ELBOW_FLEXION"), "brr brach", "bi fe", j = "el wr"),
        e("cable_curl", pt("ELBOW_FLEXION"), "bi brach", "brr", j = "el wr"),
        e("overhead_triceps", pt("ELBOW_EXTENSION"), "tri", "", "rc ra", j = "el sh wr"),
        e("skullcrusher", pt("ELBOW_EXTENSION"), "tri", "", "lat", j = "el sh wr"),
        e("triceps_kickback", pt("ELBOW_EXTENSION"), "tri", "dP", "es", j = "el sh"),
        e("wrist_curl", pt("GRIP"), "ff", j = "wr"),
        e("wrist_extension", pt("GRIP"), "fe", j = "wr"),
        e("push_press", pt("VERTICAL_PUSH"), "dA dL tri quad", "gmax tU ser", "ra es", j = "sh st el wr hip kn an ls"),
        e("push_jerk", pt("OLYMPIC_LIFT"), "dA dL tri quad gmax", "tU ser gas", "ra es", j = "sh st el wr hip kn an ls"),
        e("split_jerk", pt("OLYMPIC_LIFT"), "dA dL tri quad gmax", "tU ser gas add", "ra es", j = "sh st el wr hip kn an ls"),
        e("power_clean", pt("OLYMPIC_LIFT"), "gmax ham quad tU", "es gas dA bi", "ra ff", j = "hip kn an ls sh el wr"),
        e("hang_power_clean", pt("OLYMPIC_LIFT"), "gmax ham quad tU", "es gas dA bi", "ra ff", j = "hip kn an ls sh el wr"),
        e("squat_clean", pt("OLYMPIC_LIFT"), "quad gmax ham tU", "es add gas", "ra ff", j = "hip kn an ls sh el wr"),
        e("clean_jerk", pt("OLYMPIC_LIFT"), "quad gmax ham tU dA tri", "es dL gas add", "ra ff", j = "hip kn an ls sh st el wr"),
        e("power_snatch", pt("OLYMPIC_LIFT"), "gmax ham quad tU dL", "es tL tri gas", "rc ra", j = "hip kn an ls sh st el wr"),
        e("hang_snatch", pt("OLYMPIC_LIFT"), "gmax ham quad tU dL", "es tL tri gas", "rc ra", j = "hip kn an ls sh st el wr"),
        e("squat_snatch", pt("OLYMPIC_LIFT"), "quad gmax ham tU dL", "es tL tri add", "rc ra ser", j = "hip kn an ls sh st el wr"),
        e("snatch_balance", pt("OLYMPIC_LIFT"), "quad gmax dL tri", "tU tL", "rc ser ra", j = "hip kn an ls sh st el wr"),
        e("sumo_high_pull", pt("OLYMPIC_LIFT"), "gmax quad tU dL", "ham add es bi", "ra ff", j = "hip kn an ls sh el wr"),
        e("medball_clean", pt("OLYMPIC_LIFT"), "gmax quad ham", "tU bi es", "ra", j = "hip kn an ls sh el wr"),
        e("db_clean", pt("OLYMPIC_LIFT"), "gmax ham quad tU", "es gas bi", "ra ff", j = "hip kn an ls sh el wr"),
        e("db_snatch", pt("OLYMPIC_LIFT"), "gmax ham quad dL tU", "tri es", "rc eo", j = "hip kn an ls sh st el wr"),
        e("thruster", pt("FULL_BODY"), "quad gmax dA dL tri", "tU ser add", "ra es", j = "hip kn an ls sh st el wr"),
        e("db_thruster", pt("FULL_BODY"), "quad gmax dA dL tri", "tU ser add", "ra es", j = "hip kn an ls sh st el wr"),
        e("hollow_hold", pt("CORE_ANTI_EXTENSION"), "ra ta", "ip eo rf", "ser", j = "ls hip"),
        e("arch_hold", pt("CORE_EXTENSION"), "es gmax", "ham dP tM tL", "mf", j = "ls hip sh"),
        e("hollow_rock", pt("CORE_ANTI_EXTENSION"), "ra ta", "ip eo rf", "ser", j = "ls hip"),
        e("situp", pt("CORE_FLEXION"), "ra ip", "eo io rf", j = "ls hip"),
        e("crunch", pt("CORE_FLEXION"), "ra", "eo io", j = "ls"),
        e("reverse_crunch", pt("CORE_FLEXION"), "ra", "ip eo", j = "ls hip"),
        e("vup", pt("CORE_FLEXION"), "ra ip", "rf eo", j = "ls hip"),
        e("hanging_knee", pt("CORE_FLEXION"), "ip ra", "eo rf", "ff lat tm", j = "hip ls sh wr ha"),
        e("knees_elbows", pt("CORE_FLEXION"), "ra ip", "eo lat", "ff tm", j = "hip ls sh el wr ha"),
        e("toes_bar", pt("CORE_FLEXION"), "ra ip rf", "eo lat", "ff tm", j = "hip ls sh el wr ha"),
        e("kip_swing", pt("GYMNASTICS"), "lat ra", "pecS es gmax", "ff dA", j = "sh st wr ha ls hip"),
        e("kipping_pullup", pt("GYMNASTICS"), "lat bi", "ra tm", "ff", j = "sh st el wr ls hip"),
        e("chest_bar", pt("VERTICAL_PULL"), "lat bi tm", "rh tL brach", "ff ra", j = "sh st el wr"),
        e("bar_muscleup", pt("GYMNASTICS"), "lat tri pecS", "bi dA tm", "ff ra", j = "sh st el wr"),
        e("ring_muscleup", pt("GYMNASTICS"), "lat tri pecS", "bi dA tm", "ff ra rc", j = "sh st el wr"),
        e("l_sit", pt("CORE_FLEXION"), "ra ip rf", "tri tL ser", "ff", j = "hip sh st el wr"),
        e("handstand", pt("GYMNASTICS"), "dA dL tri", "ser tU tL", "ra ff hand", j = "sh st el wr ha"),
        e("hspu", pt("VERTICAL_PUSH"), "dA dL tri", "tU ser pecC", "ra", j = "sh st el wr ha"),
        e("wall_walk", pt("GYMNASTICS"), "dA tri ser", "ra pecC", "ff", j = "sh st el wr ha ls"),
        e("rope_climb", pt("VERTICAL_PULL"), "lat bi ff", "brach brr tm", "ra ip", j = "sh el wr ha"),
        e("mountain_climber", pt("CORE_ANTI_EXTENSION"), "ip ra", "dA pecS rf", "ta eo tri", j = "hip kn sh wr ls"),
        e("bear_crawl", pt("FULL_BODY"), "dA ra quad", "pecS tri ip ser", "ta", j = "sh wr hip kn"),
        e("box_jump", pt("JUMP"), "quad gmax gas", "ham sol", "ra", j = "hip kn an"),
        e("broad_jump", pt("JUMP"), "gmax quad ham gas", "sol dA", j = "hip kn an"),
        e("single_under", pt("JUMP"), "gas sol", "quad", "dA ff", j = "an kn wr ft"),
        e("double_under", pt("JUMP"), "gas sol", "quad", "dA ff", j = "an kn wr ft"),
        e("kb_american", pt("HINGE"), "gmax ham dA", "es tU dL", "ra rc", j = "hip ls sh wr"),
        e("kb_clean", pt("OLYMPIC_LIFT"), "gmax ham", "bi tU es", "ff", j = "hip ls sh el wr"),
        e("kb_snatch", pt("OLYMPIC_LIFT"), "gmax ham dL", "tU es", "rc ff", j = "hip ls sh el wr"),
        e("slam_ball", pt("THROW"), "lat ra", "tri pecS gmax", "es", j = "sh ls hip el wr"),
        e("skierg", pt("CYCLICAL_CARDIO"), "lat tri ra", "tm pecS gmax", j = "sh el ls hip"),
        e("airbike", pt("CYCLICAL_CARDIO"), "quad gmax", "ham pecS lat bi tri", j = "hip kn an sh el"),
        e("turkish_getup", pt("FULL_BODY"), "dA rc eo gmax", "tri ser quad", "ra ta", j = "sh st el wr hip kn ls"),
        e("db_hang_clean", pt("OLYMPIC_LIFT"), "gmax ham quad tU", "bi es", "ff", j = "hip kn ls sh el wr"),
        e("db_push_press", pt("VERTICAL_PUSH"), "dA dL tri quad", "gmax tU", "ra", j = "sh st el wr hip kn ls"),
        e("db_push_jerk", pt("OLYMPIC_LIFT"), "dA dL tri quad", "gmax tU", "ra", j = "sh st el wr hip kn ls"),
        e("ghd_situp", pt("CORE_FLEXION"), "ra ip rf", "eo", j = "ls hip kn"),
        e("ghd_hip_extension", pt("HIP_EXTENSION"), "gmax ham es", j = "hip ls kn"),
        e("back_extension", pt("HIP_EXTENSION"), "es gmax ham", j = "hip ls"),
        e("butterfly_pullup", pt("GYMNASTICS"), "lat bi", "tm ra", "ff", j = "sh st el wr"),
        e("kipping_toes_bar", pt("GYMNASTICS"), "ra ip lat", "eo rf", "ff", j = "hip ls sh wr ha"),
        e("burpee_box", pt("FULL_BODY"), "quad gmax pecS tri", "gas dA ra", "ta", j = "hip kn an sh el wr ls"),
        e("burpee_bar", pt("FULL_BODY"), "quad gmax pecS tri", "gas dA ra", "ta", j = "hip kn an sh el wr ls"),
        e("handstand_walk", pt("GYMNASTICS"), "dA tri ser", "tU ra", "ff hand", j = "sh st el wr ha"),
        e("dead_hang", pt("GRIP"), "ff", "lat tm", "rc hand", j = "sh el wr ha"),
        e("swim_freestyle", pt("CYCLICAL_CARDIO"), "pec lat", "dA dL dP bi tri rf bf", "ser rh tU inf ra ff fe", j = "sh st el wr ts ls hip kn"),
        // Repères qualitatifs de garde et de gestes sans contact ; aucun coefficient de fatigue ou transfert.
        e("combat_shadow", pt("FULL_BODY"), "dA tri", "pec ser quad gas sol", "ra eo ta rc gmed", j = "sh st el wr ts ls hip kn an"),
        // D35: cibles nommées des étirements ; couch et descente reprennent les schémas existants.
        e("hamstring_stretch", pt("MOBILITY"), "ham", j = "hip kn"),
        e("adductor_straddle_stretch", pt("MOBILITY"), "add", j = "hip"),
        e("couch_stretch", pt("MOBILITY"), "ip rf", "tfl", j = "hip kn"),
        e("downhill_walk", pt("LOCOMOTION"), "gas sol gmed", "gmax quad ham ip tib", "ra eo es", j = "hip kn an ft"),
    )
}

/** Requêtes exercice ↔ structure sur un mapping validé contre la taxonomie. */
class ExerciseAnatomyCatalog(val taxonomy: AnatomyTaxonomy, entries: List<ExerciseAnatomy>) {
    private val byExercise: Map<String, ExerciseAnatomy> = entries.associateBy { it.exerciseId }

    init {
        require(byExercise.size == entries.size) { "Exercice en double dans le mapping anatomique" }
        entries.forEach { ea ->
            (ea.muscles.keys + ea.joints).forEach { id -> require(taxonomy.contains(id)) { "${ea.exerciseId} : structure inconnue $id" } }
            require(ea.muscles.keys.all { it.kind == StructureKind.MUSCLE }) { "${ea.exerciseId} : seul un muscle a un rôle" }
            require(ea.joints.all { it.kind == StructureKind.JOINT }) { "${ea.exerciseId} : articulation attendue" }
            require(ea.muscles.containsValue(MuscleRole.PRIMARY)) { "${ea.exerciseId} : aucun muscle principal" }
        }
    }

    val exerciseIds: Set<String> get() = byExercise.keys

    operator fun get(exerciseId: String): ExerciseAnatomy? = byExercise[exerciseId]

    /**
     * Exercices où une structure intervient, avec le rôle le plus fort. Un groupe musculaire
     * couvre ses parties et inversement (« quadriceps » trouve « vaste latéral » et réciproquement).
     */
    fun exercisesInvolving(structure: StructureId, roles: Set<MuscleRole> = MuscleRole.entries.toSet()): List<Pair<String, MuscleRole>> {
        val related = related(structure)
        return byExercise.values.mapNotNull { ea ->
            ea.muscles.filter { (id, role) -> id in related && role in roles }.values.minOrNull()?.let { ea.exerciseId to it }
        }.sortedWith(compareBy({ it.second }, { it.first }))
    }

    /** Exercices qui mobilisent une articulation, ou une région via ses articulations et muscles. */
    fun exercisesLoading(structure: StructureId): List<String> {
        val s = taxonomy[structure]
        val targets: Set<StructureId> = if (s.kind == StructureKind.REGION) taxonomy.structuresIn(structure).map { it.id }.toSet() + structure
        else related(structure)
        return byExercise.values.filter { ea -> ea.joints.any { it in targets } || ea.muscles.keys.any { it in targets } }
            .map { it.exerciseId }.sorted()
    }

    /** Une structure, son groupe, ses parties. */
    fun related(structure: StructureId): Set<StructureId> =
        buildSet {
            add(structure)
            addAll(taxonomy.groupChain(structure))
            taxonomy.parts(structure).forEach { add(it.id) }
        }

    /** Zones legacy que ce mapping associe aux articulations de l'exercice. */
    fun legacyJointZones(exerciseId: String): Set<String> =
        byExercise[exerciseId]?.joints?.map { taxonomy[it].legacyZone }?.toSet().orEmpty()
}
