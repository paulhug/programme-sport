package com.programmesport.anatomy

import com.programmesport.anatomy.BodyArea.HEAD_NECK
import com.programmesport.anatomy.BodyArea.LOWER_LIMB
import com.programmesport.anatomy.BodyArea.TRUNK
import com.programmesport.anatomy.BodyArea.UPPER_LIMB
import com.programmesport.anatomy.BodyView.ANTERIOR
import com.programmesport.anatomy.BodyView.POSTERIOR
import com.programmesport.anatomy.Laterality.MIDLINE
import com.programmesport.anatomy.Laterality.PAIRED

/**
 * La taxonomie V2 publiée. Écrite en code plutôt qu'en JSON pour que chaque référence soit
 * vérifiée à la compilation par la construction et, au chargement, par [AnatomyTaxonomy.validate].
 *
 * Règles d'écriture :
 * - un identifiant publié ne change jamais ; une correction passe par `replaces` ;
 * - les synonymes désignent un ENDROIT du corps, jamais une affection (« essuie-glace »,
 *   « tendinite », « sciatique » au sens de la douleur ne sont pas des synonymes) ;
 * - `legacyZone` est la zone de `BodyLocation` qui garde les restrictions d'exercice exactes.
 */
object AnatomyCatalogV2 {
    private val A = setOf(ANTERIOR)
    private val P = setOf(POSTERIOR)
    private val AP = setOf(ANTERIOR, POSTERIOR)

    private class Builder {
        val items = mutableListOf<AnatomyStructure>()

        fun broad(key: String, label: String, lat: Laterality, area: BodyArea, legacy: String, vararg syn: String, common: String? = null) {
            items += AnatomyStructure(StructureId.region(key), label, common, lat, area, StructureId.region(key), RegionLevel.BROAD, legacyZone = legacy, synonymsFr = syn.toList())
        }

        fun fine(key: String, parent: String, label: String, lat: Laterality, area: BodyArea, legacy: String, vararg syn: String, common: String? = null) {
            items += AnatomyStructure(StructureId.region(key), label, common, lat, area, StructureId.region(parent), RegionLevel.FINE, legacyZone = legacy, synonymsFr = syn.toList())
        }

        fun muscle(
            key: String, label: String, region: String, views: Set<BodyView>, legacy: String, vararg syn: String,
            lat: Laterality = PAIRED, area: BodyArea, group: String? = null, deep: Boolean = false, common: String? = null,
        ) {
            items += AnatomyStructure(
                StructureId.muscle(key), label, common, lat, area, StructureId.region(region),
                group = group?.let(StructureId::muscle), views = if (deep) emptySet() else views,
                depth = if (deep) Depth.DEEP else Depth.SUPERFICIAL, legacyZone = legacy, synonymsFr = syn.toList(),
            )
        }

        fun joint(key: String, label: String, region: String, legacy: String, vararg syn: String, lat: Laterality = PAIRED, area: BodyArea, deep: Boolean = false, common: String? = null) {
            items += AnatomyStructure(
                StructureId.joint(key), label, common, lat, area, StructureId.region(region),
                depth = if (deep) Depth.DEEP else Depth.SUPERFICIAL, legacyZone = legacy, synonymsFr = syn.toList(),
            )
        }

        fun tissue(
            key: String, label: String, kind: TissueKind, region: String, views: Set<BodyView>, legacy: String, vararg syn: String,
            lat: Laterality = PAIRED, area: BodyArea, deep: Boolean = false, common: String? = null,
        ) {
            items += AnatomyStructure(
                StructureId.tissue(key), label, common, lat, area, StructureId.region(region),
                views = if (deep) emptySet() else views, depth = if (deep) Depth.DEEP else Depth.SUPERFICIAL,
                tissueKind = kind, legacyZone = legacy, synonymsFr = syn.toList(),
            )
        }
    }

    val structures: List<AnatomyStructure> = Builder().apply {
        // ── Régions larges, puis fines ────────────────────────────────────────────────────────
        broad("head", "Tête", MIDLINE, HEAD_NECK, "other", "tête", "crâne")
        broad("neck", "Cou", MIDLINE, HEAD_NECK, "nuque", "cou")
        fine("neck_front", "neck", "Avant du cou", MIDLINE, HEAD_NECK, "nuque", "gorge", "avant du cou")
        fine("neck_back", "neck", "Nuque", MIDLINE, HEAD_NECK, "nuque", "nuque", "arrière du cou")
        fine("neck_side", "neck", "Côté du cou", PAIRED, HEAD_NECK, "nuque", "côté du cou")

        broad("shoulder", "Épaule", PAIRED, UPPER_LIMB, "epaule", "épaule")
        fine("shoulder_front", "shoulder", "Avant de l'épaule", PAIRED, UPPER_LIMB, "epaule", "avant de l'épaule")
        fine("shoulder_side", "shoulder", "Côté de l'épaule", PAIRED, UPPER_LIMB, "epaule", "moignon de l'épaule")
        fine("shoulder_back", "shoulder", "Arrière de l'épaule", PAIRED, UPPER_LIMB, "epaule", "arrière de l'épaule")

        broad("chest", "Poitrine", PAIRED, TRUNK, "thorax", "poitrine", "thorax", "poitrail")
        fine("side_chest", "chest", "Côté du thorax", PAIRED, TRUNK, "thorax", "côtes", "côté des côtes", "sous l'aisselle")

        broad("abdomen", "Abdomen", MIDLINE, TRUNK, "abdos", "ventre", "abdomen")
        fine("flank", "abdomen", "Flanc", PAIRED, TRUNK, "abdos", "flanc", "taille")

        broad("upper_back", "Haut du dos", MIDLINE, TRUNK, "dos", "haut du dos", "dos")
        fine("between_scapulae", "upper_back", "Entre les omoplates", MIDLINE, TRUNK, "dos", "entre les omoplates", "milieu du dos")
        fine("scapula", "upper_back", "Omoplate", PAIRED, TRUNK, "dos", "omoplate", "scapula")

        broad("lower_back", "Bas du dos", MIDLINE, TRUNK, "dos", "bas du dos", "dos", "lombaires", "reins", "région lombaire")
        fine("lower_back_side", "lower_back", "Côté du bas du dos", PAIRED, TRUNK, "dos", "côté des lombaires")

        broad("upper_arm", "Bras", PAIRED, UPPER_LIMB, "bras", "bras", "haut du bras")
        fine("upper_arm_front", "upper_arm", "Avant du bras", PAIRED, UPPER_LIMB, "bras", "avant du bras")
        fine("upper_arm_back", "upper_arm", "Arrière du bras", PAIRED, UPPER_LIMB, "bras", "arrière du bras")

        broad("elbow", "Coude", PAIRED, UPPER_LIMB, "coude", "coude", "pli du coude")
        fine("elbow_outer", "elbow", "Côté externe du coude", PAIRED, UPPER_LIMB, "coude", "coude externe", "extérieur du coude")
        fine("elbow_inner", "elbow", "Côté interne du coude", PAIRED, UPPER_LIMB, "coude", "coude interne", "intérieur du coude")
        fine("elbow_back", "elbow", "Pointe du coude", PAIRED, UPPER_LIMB, "coude", "pointe du coude")

        broad("forearm", "Avant-bras", PAIRED, UPPER_LIMB, "avant_bras", "avant-bras", "avant bras")
        fine("forearm_front", "forearm", "Face palmaire de l'avant-bras", PAIRED, UPPER_LIMB, "avant_bras", "intérieur de l'avant-bras")
        fine("forearm_back", "forearm", "Dos de l'avant-bras", PAIRED, UPPER_LIMB, "avant_bras", "dessus de l'avant-bras")

        broad("wrist_hand", "Poignet et main", PAIRED, UPPER_LIMB, "poignet")
        fine("wrist", "wrist_hand", "Poignet", PAIRED, UPPER_LIMB, "poignet", "poignet")
        fine("hand", "wrist_hand", "Main", PAIRED, UPPER_LIMB, "poignet", "main", "paume", "doigts", "pouce")

        broad("hip", "Hanche", PAIRED, LOWER_LIMB, "hanche", "hanche")
        fine("groin", "hip", "Pli de l'aine", PAIRED, LOWER_LIMB, "hanche", "aine", "pli de l'aine")
        fine("hip_side", "hip", "Côté de la hanche", PAIRED, LOWER_LIMB, "hanche", "côté de la hanche", "trochanter")

        broad("glute", "Fesse", PAIRED, LOWER_LIMB, "fessiers", "fesse", "fessier", "fesses")

        broad("thigh", "Cuisse", PAIRED, LOWER_LIMB, "cuisse", "cuisse")
        fine("thigh_front", "thigh", "Avant de la cuisse", PAIRED, LOWER_LIMB, "cuisse", "avant de la cuisse", "devant de la cuisse")
        fine("thigh_back", "thigh", "Arrière de la cuisse", PAIRED, LOWER_LIMB, "ischios", "arrière de la cuisse", "derrière de la cuisse")
        fine("thigh_inner", "thigh", "Intérieur de la cuisse", PAIRED, LOWER_LIMB, "adducteurs", "intérieur de la cuisse")
        fine("thigh_outer", "thigh", "Extérieur de la cuisse", PAIRED, LOWER_LIMB, "cuisse", "extérieur de la cuisse", "côté de la cuisse")

        broad("knee", "Genou", PAIRED, LOWER_LIMB, "genou", "genou")
        fine("knee_front", "knee", "Avant du genou", PAIRED, LOWER_LIMB, "genou", "avant du genou", "devant du genou")
        fine("knee_back", "knee", "Arrière du genou", PAIRED, LOWER_LIMB, "genou", "arrière du genou", "creux du genou", "creux poplité")

        broad("lower_leg", "Jambe", PAIRED, LOWER_LIMB, "mollet", "jambe", "bas de la jambe")
        fine("shin", "lower_leg", "Avant de la jambe", PAIRED, LOWER_LIMB, "tibia", "avant de la jambe", "devant de la jambe")
        fine("calf", "lower_leg", "Mollet", PAIRED, LOWER_LIMB, "mollet", "mollet", "mollets")

        broad("ankle_foot", "Cheville et pied", PAIRED, LOWER_LIMB, "cheville")
        fine("ankle", "ankle_foot", "Cheville", PAIRED, LOWER_LIMB, "cheville", "cheville", "malléole")
        fine("heel", "ankle_foot", "Talon", PAIRED, LOWER_LIMB, "cheville", "talon", "arrière du talon")
        fine("foot", "ankle_foot", "Pied", PAIRED, LOWER_LIMB, "cheville", "pied", "dessus du pied", "orteils")
        fine("sole", "ankle_foot", "Plante du pied", PAIRED, LOWER_LIMB, "cheville", "plante du pied", "voûte plantaire", "dessous du pied")

        // ── Muscles ───────────────────────────────────────────────────────────────────────────
        muscle("sternocleidomastoid", "Sterno-cléido-mastoïdien", "neck_front", A, "nuque", "sterno-cléido-mastoïdien", "sterno", area = HEAD_NECK, common = "Muscle du côté du cou")
        muscle("neck_extensors", "Extenseurs de la nuque", "neck_back", P, "nuque", "splénius", "muscles de la nuque", area = HEAD_NECK)
        muscle("levator_scapulae", "Élévateur de la scapula", "neck_back", P, "nuque", "élévateur de la scapula", "angulaire de l'omoplate", area = HEAD_NECK, deep = true)
        muscle("scalenes", "Scalènes", "neck_front", A, "nuque", "scalènes", area = HEAD_NECK, deep = true)

        muscle("trapezius", "Trapèze", "upper_back", AP, "dos", "trapèze", "trapèzes", area = TRUNK)
        muscle("trapezius_upper", "Trapèze supérieur", "neck_back", AP, "nuque", "haut du trapèze", "haut des trapèzes", area = TRUNK, group = "trapezius")
        muscle("trapezius_middle", "Trapèze moyen", "between_scapulae", P, "dos", "trapèze moyen", area = TRUNK, group = "trapezius")
        muscle("trapezius_lower", "Trapèze inférieur", "upper_back", P, "dos", "trapèze inférieur", area = TRUNK, group = "trapezius")
        muscle("rhomboids", "Rhomboïdes", "between_scapulae", P, "dos", "rhomboïdes", area = TRUNK, deep = true)
        muscle("latissimus_dorsi", "Grand dorsal", "upper_back", P, "dos", "grand dorsal", "dorsaux", area = TRUNK)
        muscle("teres_major", "Grand rond", "scapula", P, "epaule", "grand rond", area = TRUNK)
        muscle("rotator_cuff", "Coiffe des rotateurs", "shoulder", P, "epaule", "coiffe des rotateurs", "coiffe", area = UPPER_LIMB)
        muscle("supraspinatus", "Supra-épineux", "shoulder", P, "epaule", "supra-épineux", "sus-épineux", area = UPPER_LIMB, group = "rotator_cuff", deep = true)
        muscle("infraspinatus", "Infra-épineux", "scapula", P, "epaule", "infra-épineux", "sous-épineux", area = UPPER_LIMB, group = "rotator_cuff")
        muscle("teres_minor", "Petit rond", "scapula", P, "epaule", "petit rond", area = UPPER_LIMB, group = "rotator_cuff", deep = true)
        muscle("subscapularis", "Subscapulaire", "shoulder_front", A, "epaule", "subscapulaire", "sous-scapulaire", area = UPPER_LIMB, group = "rotator_cuff", deep = true)

        muscle("deltoid", "Deltoïde", "shoulder", AP, "epaule", "deltoïde", "deltoïdes", area = UPPER_LIMB)
        muscle("deltoid_anterior", "Deltoïde antérieur", "shoulder_front", A, "epaule", "deltoïde antérieur", "avant du deltoïde", area = UPPER_LIMB, group = "deltoid")
        muscle("deltoid_lateral", "Deltoïde latéral", "shoulder_side", AP, "epaule", "deltoïde latéral", "deltoïde moyen", area = UPPER_LIMB, group = "deltoid")
        muscle("deltoid_posterior", "Deltoïde postérieur", "shoulder_back", P, "epaule", "deltoïde postérieur", "arrière du deltoïde", area = UPPER_LIMB, group = "deltoid")

        muscle("pectoralis_major", "Grand pectoral", "chest", A, "thorax", "grand pectoral", "pectoraux", "pecs", area = TRUNK)
        muscle("pectoralis_major_clavicular", "Faisceau claviculaire du grand pectoral", "chest", A, "thorax", "haut des pectoraux", "pectoraux supérieurs", area = TRUNK, group = "pectoralis_major", common = "Haut des pectoraux")
        muscle("pectoralis_major_sternal", "Faisceau sterno-costal du grand pectoral", "chest", A, "thorax", "milieu des pectoraux", area = TRUNK, group = "pectoralis_major", common = "Pectoraux")
        muscle("pectoralis_minor", "Petit pectoral", "chest", A, "thorax", "petit pectoral", area = TRUNK, deep = true)
        muscle("serratus_anterior", "Dentelé antérieur", "side_chest", A, "thorax", "dentelé antérieur", "dentelé", area = TRUNK)

        muscle("rectus_abdominis", "Grand droit de l'abdomen", "abdomen", A, "abdos", "grand droit", "abdominaux", "abdos", "tablettes", lat = MIDLINE, area = TRUNK)
        muscle("external_oblique", "Oblique externe", "flank", AP, "abdos", "oblique externe", "obliques", area = TRUNK)
        muscle("internal_oblique", "Oblique interne", "flank", A, "abdos", "oblique interne", area = TRUNK, deep = true)
        muscle("transversus_abdominis", "Transverse de l'abdomen", "abdomen", A, "abdos", "transverse", lat = MIDLINE, area = TRUNK, deep = true)
        muscle("diaphragm", "Diaphragme", "abdomen", A, "abdos", "diaphragme", lat = MIDLINE, area = TRUNK, deep = true)
        muscle("erector_spinae", "Érecteurs du rachis", "lower_back", P, "dos", "érecteurs du rachis", "muscles spinaux", "spinaux", area = TRUNK)
        muscle("multifidus", "Multifides", "lower_back", P, "dos", "multifides", area = TRUNK, deep = true)
        muscle("quadratus_lumborum", "Carré des lombes", "lower_back_side", P, "dos", "carré des lombes", area = TRUNK, deep = true)

        muscle("biceps_brachii", "Biceps brachial", "upper_arm_front", A, "bras", "biceps", area = UPPER_LIMB)
        muscle("brachialis", "Brachial", "upper_arm_front", A, "bras", "muscle brachial", area = UPPER_LIMB)
        muscle("triceps_brachii", "Triceps brachial", "upper_arm_back", AP, "bras", "triceps", area = UPPER_LIMB)
        muscle("brachioradialis", "Brachio-radial", "forearm_front", A, "avant_bras", "brachio-radial", "long supinateur", area = UPPER_LIMB)
        muscle("forearm_flexors", "Fléchisseurs du poignet et des doigts", "forearm_front", A, "avant_bras", "fléchisseurs de l'avant-bras", "fléchisseurs du poignet", area = UPPER_LIMB)
        muscle("forearm_extensors", "Extenseurs du poignet et des doigts", "forearm_back", P, "avant_bras", "extenseurs de l'avant-bras", "extenseurs du poignet", area = UPPER_LIMB)
        muscle("hand_intrinsics", "Muscles de la main", "hand", A, "poignet", "muscles de la main", area = UPPER_LIMB, deep = true)

        muscle("gluteus_maximus", "Grand fessier", "glute", P, "fessiers", "grand fessier", area = LOWER_LIMB)
        muscle("gluteus_medius", "Moyen fessier", "hip_side", P, "fessiers", "moyen fessier", area = LOWER_LIMB, common = "Fessier sur le côté de la hanche")
        muscle("gluteus_minimus", "Petit fessier", "hip_side", P, "fessiers", "petit fessier", area = LOWER_LIMB, deep = true)
        muscle("deep_hip_rotators", "Pelvi-trochantériens", "glute", P, "fessiers", "piriforme", "pyramidal", "rotateurs de hanche", area = LOWER_LIMB, deep = true, common = "Rotateurs profonds de la hanche, dont le piriforme")
        muscle("iliopsoas", "Ilio-psoas", "groin", A, "hanche", "psoas", "iliopsoas", "fléchisseurs de hanche", area = LOWER_LIMB, common = "Fléchisseur de la hanche")
        muscle("tensor_fasciae_latae", "Tenseur du fascia lata", "hip_side", A, "hanche", "tenseur du fascia lata", "tfl", area = LOWER_LIMB)
        muscle("sartorius", "Sartorius", "thigh_front", A, "cuisse", "sartorius", "couturier", area = LOWER_LIMB)
        muscle("adductors", "Adducteurs", "thigh_inner", AP, "adducteurs", "adducteurs", "adducteur", area = LOWER_LIMB)
        muscle("quadriceps", "Quadriceps", "thigh_front", AP, "cuisse", "quadriceps", "quadri", "quads", area = LOWER_LIMB)
        muscle("rectus_femoris", "Droit fémoral", "thigh_front", A, "cuisse", "droit fémoral", "droit antérieur", area = LOWER_LIMB, group = "quadriceps")
        muscle("vastus_lateralis", "Vaste latéral", "thigh_outer", AP, "cuisse", "vaste latéral", "vaste externe", area = LOWER_LIMB, group = "quadriceps")
        muscle("vastus_medialis", "Vaste médial", "thigh_front", A, "cuisse", "vaste médial", "vaste interne", area = LOWER_LIMB, group = "quadriceps")
        muscle("vastus_intermedius", "Vaste intermédiaire", "thigh_front", A, "cuisse", "vaste intermédiaire", area = LOWER_LIMB, group = "quadriceps", deep = true)
        muscle("hamstrings", "Ischio-jambiers", "thigh_back", P, "ischios", "ischio-jambiers", "ischios", "ischio", area = LOWER_LIMB)
        muscle("biceps_femoris", "Biceps fémoral", "thigh_back", P, "ischios", "biceps fémoral", area = LOWER_LIMB, group = "hamstrings")
        muscle("medial_hamstrings", "Semi-tendineux et semi-membraneux", "thigh_back", P, "ischios", "semi-tendineux", "semi-membraneux", area = LOWER_LIMB, group = "hamstrings")
        muscle("gastrocnemius", "Gastrocnémien", "calf", AP, "mollet", "gastrocnémiens", "jumeaux", area = LOWER_LIMB)
        muscle("gastrocnemius_medial", "Gastrocnémien médial", "calf", AP, "mollet", "jumeau interne", area = LOWER_LIMB, group = "gastrocnemius")
        muscle("gastrocnemius_lateral", "Gastrocnémien latéral", "calf", P, "mollet", "jumeau externe", area = LOWER_LIMB, group = "gastrocnemius")
        muscle("soleus", "Soléaire", "calf", AP, "mollet", "soléaire", area = LOWER_LIMB)
        muscle("tibialis_anterior", "Tibial antérieur", "shin", A, "tibia", "tibial antérieur", "jambier antérieur", area = LOWER_LIMB)
        muscle("fibularis", "Fibulaires", "shin", AP, "tibia", "fibulaires", "péroniers", area = LOWER_LIMB, common = "Muscles du côté externe de la jambe")
        muscle("tibialis_posterior", "Tibial postérieur", "calf", P, "mollet", "tibial postérieur", "jambier postérieur", area = LOWER_LIMB, deep = true)
        muscle("foot_intrinsics", "Muscles du pied", "sole", A, "cheville", "muscles du pied", area = LOWER_LIMB, deep = true)

        // ── Articulations (liste ; surlignées via leur région) ─────────────────────────────────
        joint("cervical_spine", "Rachis cervical", "neck_back", "nuque", "cervicales", "vertèbres cervicales", lat = MIDLINE, area = HEAD_NECK)
        joint("thoracic_spine", "Rachis thoracique", "between_scapulae", "dos", "vertèbres dorsales", "rachis dorsal", lat = MIDLINE, area = TRUNK)
        joint("lumbar_spine", "Rachis lombaire", "lower_back", "dos", "vertèbres lombaires", lat = MIDLINE, area = TRUNK)
        joint("sacroiliac", "Articulation sacro-iliaque", "lower_back_side", "dos", "sacro-iliaque", area = TRUNK)
        joint("shoulder", "Articulation de l'épaule", "shoulder", "epaule", "articulation gléno-humérale", area = UPPER_LIMB, common = "Articulation gléno-humérale")
        joint("acromioclavicular", "Articulation acromio-claviculaire", "shoulder", "epaule", "acromio-claviculaire", area = UPPER_LIMB)
        joint("scapulothoracic", "Glissement de l'omoplate", "scapula", "epaule", "scapulo-thoracique", area = TRUNK)
        joint("elbow", "Articulation du coude", "elbow", "coude", area = UPPER_LIMB)
        joint("wrist", "Articulation du poignet", "wrist", "poignet", area = UPPER_LIMB)
        joint("hand", "Articulations de la main et des doigts", "hand", "poignet", "articulations des doigts", area = UPPER_LIMB)
        joint("hip", "Articulation de la hanche", "hip", "hanche", "articulation coxo-fémorale", area = LOWER_LIMB, common = "Articulation coxo-fémorale")
        joint("knee", "Articulation du genou", "knee", "genou", "articulation fémoro-tibiale", area = LOWER_LIMB)
        joint("patellofemoral", "Articulation fémoro-patellaire", "knee_front", "genou", "rotule", "fémoro-patellaire", area = LOWER_LIMB)
        joint("ankle", "Articulation de la cheville", "ankle", "cheville", "articulation talo-crurale", area = LOWER_LIMB)
        joint("subtalar", "Articulation sous-talienne", "ankle", "cheville", "sous-talienne", area = LOWER_LIMB, deep = true)
        joint("foot", "Articulations du pied et des orteils", "foot", "cheville", "articulations des orteils", area = LOWER_LIMB)

        // ── Tendons, fascias, os, nerfs ───────────────────────────────────────────────────────
        tissue("achilles_tendon", "Tendon d'Achille", TissueKind.TENDON, "heel", P, "cheville", "tendon d'achille", "achille", area = LOWER_LIMB)
        tissue("patellar_tendon", "Tendon rotulien", TissueKind.TENDON, "knee_front", A, "genou", "tendon rotulien", "tendon patellaire", area = LOWER_LIMB)
        tissue("it_band", "Bandelette ilio-tibiale", TissueKind.FASCIA, "thigh_outer", A, "cuisse", "bandelette ilio-tibiale", "bandelette", area = LOWER_LIMB)
        tissue("plantar_fascia", "Aponévrose plantaire", TissueKind.FASCIA, "sole", A, "cheville", "aponévrose plantaire", "fascia plantaire", area = LOWER_LIMB, deep = true)
        tissue("tibia_border", "Bord interne du tibia", TissueKind.BONE, "shin", A, "tibia", "tibia", "os du tibia", area = LOWER_LIMB)
        tissue("lateral_epicondyle", "Épicondyle latéral", TissueKind.TENDON, "elbow_outer", A, "coude", "épicondyle", "épicondyle latéral", area = UPPER_LIMB, deep = true)
        tissue("medial_epicondyle", "Épicondyle médial", TissueKind.TENDON, "elbow_inner", A, "coude", "épitrochlée", "épicondyle médial", area = UPPER_LIMB, deep = true)
        tissue("proximal_hamstring_tendon", "Tendons proximaux des ischio-jambiers", TissueKind.TENDON, "glute", P, "ischios", "ischion", "attache haute des ischios", area = LOWER_LIMB, deep = true)
        tissue("biceps_long_head_tendon", "Tendon du long biceps", TissueKind.TENDON, "shoulder_front", A, "epaule", "tendon du long biceps", area = UPPER_LIMB, deep = true)
        tissue("sciatic_nerve", "Nerf sciatique", TissueKind.NERVE, "thigh_back", P, "ischios", "nerf sciatique", area = LOWER_LIMB, deep = true)
    }.items.toList()
}
