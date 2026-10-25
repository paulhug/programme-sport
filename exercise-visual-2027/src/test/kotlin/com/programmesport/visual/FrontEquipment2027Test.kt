package com.programmesport.visual

import com.programmesport.anatomy.AnatomyPalette2027
import com.programmesport.anatomy.AnatomySvg2027
import com.programmesport.anatomy.AnatomyTheme
import com.programmesport.anatomy.AnatomyV2
import com.programmesport.anatomy.DrawOp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import kotlin.math.abs

/**
 * Scénarios de validation du moteur sur les treize exercices encore sans figure fidèle (25 octobre 2026) :
 * matériel de face, assise multi-appuis, rotations, vue de dessus, vues par étape. Chaque scénario se construit sans
 * écart bloquant, se dessine en thème clair et en thème sombre, et sa preuve géométrique est vérifiée ; chaque
 * contre-exemple (appui faux, matériel impossible) est refusé.
 *
 * Ce ne sont PAS des postures : Grokbot écrit, relit et admet les figures. Les SVG sont écrits dans
 * `build/front-equipment/` pour la relecture.
 */
class FrontEquipment2027Test {
    private val a = AnatomyV2.default
    private val visual = ExerciseVisual2027(a.taxonomy, a.exercises)
    private fun parse(json: String) = AuthoredPose2027.parse(json.trimIndent())
    private fun out(name: String) = File(File("build/front-equipment").apply { mkdirs() }, name)

    /** Construit, vérifie l'absence d'écart bloquant, dessine chaque étape et la vignette en clair et en sombre. */
    private fun ok(json: String, tag: String = ""): AuthoredFigure {
        val figure = AuthoredPose2027.build(parse(json))
        assertTrue("${figure.spec.id}$tag : ${figure.blocking}", figure.blocking.isEmpty())
        val steps = figure.spec.sequence?.size ?: figure.spec.frames.size
        val backgrounds = mutableSetOf<Long>()
        for (theme in AnatomyTheme.entries) {
            val painter = FigurePainter(a.taxonomy, AnatomyPalette2027.of(theme))
            for (i in 0 until steps) {
                val s = AuthoredPose2027.scene(visual, painter, figure, figure.spec.id, theme, i, thumbnail = false)
                assertTrue(s.ops.count { it is DrawOp.FillPath } > 40)
                backgrounds += s.background.value.toLong()
                out("${figure.spec.id}$tag-${theme.name.lowercase()}-$i.svg").writeText(AnatomySvg2027.ops(listOf(s.ops), listOf(0f to 0f), s.viewBox, s.background, 640, 480, figure.spec.id))
            }
            val th = AuthoredPose2027.scene(visual, painter, figure, figure.spec.id, theme, 1.coerceAtMost(steps - 1), thumbnail = true)
            out("${figure.spec.id}$tag-${theme.name.lowercase()}-thumb.svg").writeText(AnatomySvg2027.ops(listOf(th.ops), listOf(0f to 0f), th.viewBox, th.background, 320, 320, figure.spec.id))
        }
        assertEquals("fond clair et fond sombre", 2, backgrounds.size)
        // Aucun os ne s'allonge, quelle que soit la vue.
        figure.front.forEach { p -> Near.entries.forEach { s ->
            assertTrue(FrontRig2027.distance(p.hip.getValue(s), p.knee.getValue(s)) <= Bones.THIGH + 0.5f)
            assertTrue(FrontRig2027.distance(p.knee.getValue(s), p.ankle.getValue(s)) <= Bones.SHANK + 0.5f)
            assertTrue(FrontRig2027.distance(p.shoulder.getValue(s), p.elbow.getValue(s)) <= Bones.UPPER_ARM + 0.5f)
            assertTrue(FrontRig2027.distance(p.elbow.getValue(s), p.wrist.getValue(s)) <= Bones.FOREARM + 0.5f)
        } }
        return figure
    }

    private var counter = 0

    /** Le contre-exemple est refusé ; s'il a pu être posé, il est dessiné quand même (`contre-…`) pour la relecture. */
    private fun refused(json: String, code: String): List<PoseIssue> {
        val figure = AuthoredPose2027.build(parse(json))
        assertTrue("$code attendu : ${figure.issues}", figure.blocking.any { it.code == code })
        if (figure.front.isNotEmpty()) for (theme in AnatomyTheme.entries) {
            val painter = FigurePainter(a.taxonomy, AnatomyPalette2027.of(theme))
            val step = (figure.spec.frames.size - 1).coerceAtLeast(0)
            val sc = AuthoredPose2027.scene(visual, painter, figure, figure.spec.id, theme, step, thumbnail = false)
            out("contre-${code.lowercase()}-${figure.spec.id}-${counter}-${theme.name.lowercase()}.svg").writeText(AnatomySvg2027.ops(listOf(sc.ops), listOf(0f to 0f), sc.viewBox, sc.background, 640, 480, figure.spec.id))
        }
        counter++
        return figure.blocking
    }

    private fun floorY(b: Body3, part: String) = FrontRig2027.outline(FrontRig2027.project(b, FigureView.FRONT), part).maxOf { it.y }
    private fun drawn(figure: AuthoredFigure, step: Int, view: FigureView = FrontRig2027.frameView(figure.spec, step)): String {
        val painter = FigurePainter(a.taxonomy, AnatomyPalette2027.of(AnatomyTheme.LIGHT))
        val s = AuthoredPose2027.scene(visual, painter, figure, figure.spec.id, AnatomyTheme.LIGHT, step, thumbnail = false)
        return s.contentDescriptionFr
    }

    // ------------------------------------------------------------------------------------------
    // C. Assise multi-appuis : hip90
    // ------------------------------------------------------------------------------------------

    private val hip90 = """
        {"id":"hip90","view":"front","setting":"mat","frames":[
          {"trunk":-28,"yaw":25,"near":{"hip":100,"knee":110,"hipAbduction":12,"shoulder":-35,"shoulderAbduction":18},
           "contacts":["seat","near_foot","far_foot","near_hand","far_hand"],"flatHands":true,
           "free":["trunk:-12..12","near.hip:-20..20","near.knee:-25..25","near.shoulder:-30..30"]},
          {"trunk":-28,"yaw":25,"near":{"hip":100,"knee":110,"hipAbduction":12,"hipRotation":-35,"hipHorizontal":30,"shoulder":-35,"shoulderAbduction":18},
           "far":{"hip":100,"knee":110,"hipAbduction":12,"hipRotation":35,"hipHorizontal":-25,"shoulder":-35,"shoulderAbduction":18},
           "contacts":["seat","near_foot","far_foot","near_hand","far_hand"],"flatHands":true,
           "free":["trunk:-20..20","near.hip:-30..30","far.hip:-30..30","near.knee:-30..30","far.knee:-30..30"]}],
         "sequence":[0,1,0]}
    """

    @Test fun hip90SitsOnTheFloorOnSeatFeetAndHandsWithoutSinking() {
        val f = ok(hip90)
        f.bodies.forEach { b ->
            // Bassin au sol (assis), genoux au-dessus du bassin, pieds et mains au sol.
            assertEquals(AuthoredPose2027.FLOOR_Y, floorY(b, "seat"), AuthoredPose2027.CONTACT_TOLERANCE + 1f)
            listOf("near_foot", "far_foot", "near_hand", "far_hand").forEach { assertEquals(it, AuthoredPose2027.FLOOR_Y, floorY(b, it), AuthoredPose2027.CONTACT_TOLERANCE + 1f) }
            Near.entries.forEach { s -> assertTrue("genou au-dessus du bassin", b.knee.getValue(s).y < b.pelvis.y - 40f) }
        }
        // Les deux genoux basculent du même côté : leur milieu se déplace vers la gauche du sujet.
        fun mid(b: Body3) = (b.knee.getValue(Near.NEAR).x + b.knee.getValue(Near.FAR).x) / 2 - b.pelvis.x
        assertTrue("bascule des genoux : ${mid(f.bodies[0])} → ${mid(f.bodies[1])}", mid(f.bodies[1]) - mid(f.bodies[0]) > 60f)
        // Le geste est reconnu comme un vrai changement de posture (rotation et abduction horizontale seules).
        assertTrue(AuthoredPose2027.change(f.solved[0], f.solved[1]) >= 25f)
    }

    @Test fun counterExample_seatedWithoutSolvingSinksOrFloats() {
        // L'essai refusé de Grokbot : appuis bassin et pieds avec une hanche peu fléchie — une partie flotte ou s'enfonce.
        val issues = AuthoredPose2027.build(parse("""
            {"id":"hip90","view":"front","frames":[{"near":{"hip":55,"knee":100,"hipAbduction":42},"contacts":["seat","near_foot","far_foot"]}]}""")).blocking
        assertTrue(issues.toString(), issues.any { it.code == "CONTACT_GAP" || it.code == "PENETRATION" })
    }

    // ------------------------------------------------------------------------------------------
    // A. Matériel de face : haltères, banc, dossier
    // ------------------------------------------------------------------------------------------

    private val arnold = """
        {"id":"arnold_press","view":"front","held":[{"kind":"dumbbell","at":"hands","grip":"neutral"}],
         "supports":[{"kind":"bench","height":200},{"kind":"backrest","angle":88}],
         "frames":[
          {"near":{"hip":90,"knee":85,"shoulder":80,"elbow":105,"forearmTwist":-90},"contacts":["seat@bench","near_foot","far_foot"],"free":["near.hip:-20..10","near.knee:-20..20"]},
          {"near":{"hip":90,"knee":85,"shoulderAbduction":90,"shoulderRotation":90,"elbow":90,"forearmTwist":90},"contacts":["seat@bench","near_foot","far_foot"],"free":["near.hip:-20..10","near.knee:-20..20"]},
          {"near":{"hip":90,"knee":85,"shoulderAbduction":165,"elbow":15,"forearmTwist":90},"contacts":["seat@bench","near_foot","far_foot"],"free":["near.hip:-20..10","near.knee:-20..20"]}]}
    """

    @Test fun arnoldPressHoldsDumbbellsThatTurnWithTheForearmOnASeatAndBackrest() {
        val f = ok(arnold)
        assertTrue(drawn(f, 0).contains("haltères") && drawn(f, 0).contains("banc") && drawn(f, 0).contains("dossier"))
        // Le manche tourne : en travers au départ et en haut (supination, pronation), vers l'avant au milieu (neutre).
        val start = FrontKit2027.handleAxis(f.bodies[0], Near.NEAR, "neutral"); val middle = FrontKit2027.handleAxis(f.bodies[1], Near.NEAR, "neutral")
        assertTrue("départ : manche en travers ($start)", abs(start.x) > 0.8f)
        assertTrue("milieu : manche dirigé vers l'avant ($middle)", abs(middle.z) > 0.6f)
        // Assis sur le banc : le bassin à hauteur du banc, les pieds au sol.
        f.bodies.forEach { b -> assertEquals(AuthoredPose2027.FLOOR_Y - 200f, floorY(b, "seat"), AuthoredPose2027.CONTACT_TOLERANCE + 1f) }
    }

    @Test fun counterExample_dumbbellInAFlatHandAndBackThroughTheBackrest() {
        refused("""{"id":"x","view":"front","held":[{"kind":"dumbbell","at":"hands"}],"frames":[{"flatHands":true}]}""", "GRIP")
        refused("""{"id":"x","view":"front","supports":[{"kind":"bench","height":200},{"kind":"backrest","angle":88}],
            "frames":[{"near":{"hip":90,"knee":85},"contacts":["seat@bench","near_foot","far_foot"],"free":["near.knee:-20..20"]},
                      {"trunk":-35,"near":{"hip":125,"knee":85},"contacts":["seat@bench","near_foot","far_foot"],"free":["near.knee:-20..20"]}]}""", "PENETRATION")
        // Banc trop haut pour des pieds au sol : un appui flotte.
        refused("""{"id":"x","view":"front","supports":[{"kind":"bench","height":420}],"frames":[{"near":{"hip":90,"knee":90},"contacts":["seat@bench","near_foot","far_foot"]}]}""", "CONTACT_GAP")
    }

    // ------------------------------------------------------------------------------------------
    // A. Câbles et poulies
    // ------------------------------------------------------------------------------------------

    private val cableFly = """
        {"id":"cable_fly","view":"front","held":[{"kind":"handle","at":"hands"}],
         "supports":[{"kind":"pulley","id":"left","height":1060,"offset":430,"depth":-60,"to":"near_hand"},
                     {"kind":"pulley","id":"right","height":1060,"offset":-430,"depth":-60,"to":"far_hand"}],
         "frames":[
          {"trunk":12,"near":{"hip":12,"knee":12,"shoulderAbduction":95,"shoulderHorizontal":-15,"elbow":15},"far":{"hip":12,"knee":12,"shoulderAbduction":95,"shoulderHorizontal":-15,"elbow":15},"contacts":["near_foot","far_foot"]},
          {"trunk":12,"near":{"hip":12,"knee":12,"shoulderAbduction":70,"shoulderHorizontal":-80,"elbow":15},"far":{"hip":12,"knee":12,"shoulderAbduction":70,"shoulderHorizontal":-80,"elbow":15},"contacts":["near_foot","far_foot"]}]}
    """

    private val cableLateral = """
        {"id":"cable_lateral","view":"front","held":[{"kind":"handle","at":"near_hand"}],
         "supports":[{"kind":"pulley","height":80,"offset":-260,"depth":60,"to":"near_hand"}],
         "frames":[
          {"near":{"shoulderAbduction":-10,"shoulder":28,"elbow":8},"far":{"shoulderAbduction":10},"contacts":["near_foot","far_foot"]},
          {"near":{"shoulderAbduction":88,"shoulder":12,"elbow":8},"far":{"shoulderAbduction":10},"contacts":["near_foot","far_foot"]}]}
    """

    private val pallof = """
        {"id":"pallof","view":"front","held":[{"kind":"handle","at":"hands"}],
         "supports":[{"kind":"pulley","height":620,"offset":520,"depth":40,"to":"hands"}],
         "frames":[
          {"yaw":-30,"near":{"hip":10,"knee":15,"shoulder":35,"shoulderHorizontal":-20,"elbow":110},"contacts":["near_foot","far_foot"]},
          {"yaw":-30,"near":{"hip":10,"knee":15,"shoulder":88,"shoulderHorizontal":-25,"elbow":5},"contacts":["near_foot","far_foot"]}]}
    """

    @Test fun cablesRunFromTheirFixedPulleyToTheGripOfEveryFrame() {
        for (json in listOf(cableFly, cableLateral, pallof)) {
            val f = ok(json)
            val pulleys = FrontKit2027.fixed(f.spec, f.bodies).filter { it.spec.kind == "pulley" }
            assertTrue(pulleys.isNotEmpty())
            pulleys.forEach { p -> assertEquals("poulie fixe au-dessus du sol", AuthoredPose2027.FLOOR_Y - p.spec.height!!, p.point!!.y, 0.5f) }
            assertTrue(drawn(f, 1).contains("poulie"))
        }
        // Pallof : les mains vont droit devant le sternum, la poulie tire sur le côté (le corps tourné de trois quarts).
        val p = AuthoredPose2027.build(parse(pallof))
        val chest = p.bodies[1].neckBase
        assertTrue((p.bodies[1].grip(Near.NEAR) - chest).length > 250f)
    }

    @Test fun counterExample_aCableThroughTheTrunk() {
        // Poulie derrière le sujet, câble vers les mains devant lui : il traverserait le tronc.
        refused("""{"id":"x","view":"front","held":[{"kind":"handle","at":"hands"}],
            "supports":[{"kind":"pulley","height":620,"offset":0,"depth":-400,"to":"hands"}],
            "frames":[{"near":{"shoulder":80,"elbow":20}}]}""", "CABLE")
    }

    // ------------------------------------------------------------------------------------------
    // A. Machines : pec deck, pec deck inversé, abducteurs, adducteurs
    // ------------------------------------------------------------------------------------------

    private fun seated(id: String, view: String, levers: String, frames: List<String>, pad: String = "back") = """
        {"id":"$id","view":"$view","supports":[{"kind":"seat","height":230},{"kind":"backrest","angle":86,"side":"$pad"}$levers],
         "frames":[${frames.joinToString(",") { """{"near":$it,"contacts":["seat@seat","near_foot","far_foot"],"free":["near.knee:-25..25"]}""" }}]}
    """

    private val pecDeck = seated("pec_deck", "front",
        """,{"kind":"lever","id":"l","at":"near_forearm","t":0.45,"side":"inside","pivot":"near_shoulder"},{"kind":"lever","id":"r","at":"far_forearm","t":0.45,"side":"inside","pivot":"far_shoulder"}""",
        listOf("""{"hip":82,"knee":80,"shoulderAbduction":90,"shoulderRotation":90,"elbow":90,"shoulderHorizontal":10}""",
            """{"hip":82,"knee":80,"shoulderAbduction":90,"shoulderRotation":90,"elbow":90,"shoulderHorizontal":-70}"""))

    private val reversePecDeck = seated("reverse_pec_deck", "back",
        """,{"kind":"lever","id":"l","at":"near_forearm","t":0.95,"side":"front","pivot":"near_shoulder"},{"kind":"lever","id":"r","at":"far_forearm","t":0.95,"side":"front","pivot":"far_shoulder"}""",
        listOf("""{"hip":82,"knee":80,"shoulderAbduction":88,"elbow":5,"shoulderHorizontal":-80}""",
            """{"hip":82,"knee":80,"shoulderAbduction":88,"elbow":5,"shoulderHorizontal":10}"""), pad = "chest")

    private val hipAbduction = seated("hip_abduction", "front",
        """,{"kind":"lever","id":"l","at":"near_thigh","t":0.88,"side":"outside","pivot":"near_hip"},{"kind":"lever","id":"r","at":"far_thigh","t":0.88,"side":"outside","pivot":"far_hip"}""",
        listOf("""{"hip":82,"knee":85,"shoulder":20,"elbow":40}""", """{"hip":82,"knee":85,"hipHorizontal":35,"shoulder":20,"elbow":40}"""))

    private val hipAdduction = seated("hip_adduction", "front",
        """,{"kind":"lever","id":"l","at":"near_thigh","t":0.88,"side":"inside","pivot":"near_hip"},{"kind":"lever","id":"r","at":"far_thigh","t":0.88,"side":"inside","pivot":"far_hip"}""",
        listOf("""{"hip":82,"knee":85,"hipHorizontal":38,"shoulder":20,"elbow":40}""", """{"hip":82,"knee":85,"hipHorizontal":2,"shoulder":20,"elbow":40}"""))

    @Test fun machineLeversTurnAboutAFixedAxisWithThePadOnTheLimb() {
        for (json in listOf(pecDeck, reversePecDeck, hipAbduction, hipAdduction)) {
            val f = ok(json)
            assertTrue(drawn(f, 0).contains("levier de machine") && drawn(f, 0).contains("assise"))
            // L'axe ne bouge pas : il est fixé par la première image.
            val levers = FrontKit2027.fixed(f.spec, f.bodies).filter { it.spec.kind == "lever" }
            assertEquals(2, levers.size)
            // Le geste est reconnu (abduction horizontale seule entre les deux images).
            assertTrue(f.spec.id, AuthoredPose2027.change(f.solved[0], f.solved[1]) >= 30f)
        }
        // Abducteurs : les genoux s'écartent ; adducteurs : ils se rapprochent.
        fun spread(f: AuthoredFigure, i: Int) = abs(f.bodies[i].knee.getValue(Near.NEAR).x - f.bodies[i].knee.getValue(Near.FAR).x)
        AuthoredPose2027.build(parse(hipAbduction)).let { assertTrue(spread(it, 1) > spread(it, 0) + 150f) }
        AuthoredPose2027.build(parse(hipAdduction)).let { assertTrue(spread(it, 1) < spread(it, 0) - 150f) }
    }

    @Test fun counterExample_aLimbThatLeavesTheArcOfTheMachine() {
        // Coussin sur l'avant-bras alors que le coude se tend : le rayon du levier changerait, la machine est impossible.
        refused(seated("pec_deck", "front",
            """,{"kind":"lever","at":"near_forearm","t":0.9,"side":"inside","pivot":"near_shoulder"}""",
            listOf("""{"hip":82,"knee":80,"shoulderAbduction":90,"shoulderRotation":90,"elbow":90}""",
                """{"hip":82,"knee":80,"shoulderAbduction":90,"shoulderRotation":90,"elbow":15,"shoulderHorizontal":-60}""")), "MACHINE")
    }

    // ------------------------------------------------------------------------------------------
    // B. Vue de dessus et vues par étape
    // ------------------------------------------------------------------------------------------

    private val dbFly = """
        {"id":"db_fly","view":"top","held":[{"kind":"dumbbell","at":"hands","grip":"neutral"}],"supports":[{"kind":"bench"}],
         "frames":[
          {"trunk":-90,"near":{"hip":-15,"knee":90,"shoulderAbduction":90,"shoulderHorizontal":-88,"elbow":12},"contacts":["back@bench","near_foot","far_foot"],"free":["near.hip:-25..25","near.knee:-25..25"]},
          {"trunk":-90,"near":{"hip":-15,"knee":90,"shoulderAbduction":90,"shoulderHorizontal":-5,"elbow":18},"contacts":["back@bench","near_foot","far_foot"],"free":["near.hip:-25..25","near.knee:-25..25"]}]}
    """

    /**
     * Livre ouvert : couché sur le flanc gauche (vu du plafond), hanches et genoux à 90°, la cuisse du dessous un peu
     * rapprochée pour que le genou repose au sol ; le thorax tourne et le bras du dessus passe de l'autre côté.
     */
    private val thoracic = """
        {"id":"thoracic","view":"top","setting":"mat","frames":[
          {"trunk":-90,"trunkSide":90,"near":{"hip":90,"knee":90,"hipHorizontal":-10,"shoulder":90},"far":{"hip":90,"knee":90,"shoulder":90},
           "contacts":["near_knee","near_forearm"],"free":["trunkSide:-20..20","near.hipHorizontal:-25..25","near.shoulderHorizontal:-30..30"]},
          {"trunk":-90,"trunkSide":90,"trunkTwist":-40,"near":{"hip":90,"knee":90,"hipHorizontal":-10,"shoulder":90},"far":{"hip":90,"knee":90,"shoulder":90,"shoulderHorizontal":110},
           "contacts":["near_knee","near_forearm"],"free":["trunkSide:-20..20","near.hipHorizontal:-25..25","near.shoulderHorizontal:-20..60"]}]}
    """

    @Test fun topViewShowsFliesAndTheOpenBookFromTheCeiling() {
        val fly = ok(dbFly)
        assertTrue(drawn(fly, 0).contains("vue de dessus"))
        // Couché sur le banc : le dos à hauteur du banc ; vu de dessus, la tête en haut de l'image et les bras qui s'ouvrent.
        // (vue de dessus : appuis posés en 3D, épaisseur du tronc comprise)
        fly.bodies.forEach { b -> assertEquals(AuthoredPose2027.FLOOR_Y - FrontKit2027.BENCH_TOP, FrontRig2027.lowest(b, "back"), AuthoredPose2027.CONTACT_TOLERANCE + 1f) }
        val top = fly.front[1]
        assertTrue(top.headPivot.y < top.pelvis.y - 200f)
        assertTrue(abs(top.wrist.getValue(Near.NEAR).x - top.wrist.getValue(Near.FAR).x) > abs(fly.front[0].wrist.getValue(Near.NEAR).x - fly.front[0].wrist.getValue(Near.FAR).x) + 400f)
        val book = ok(thoracic)
        // Livre ouvert : le bras du dessus passe d'un côté du corps à l'autre, vu du plafond.
        val p0 = book.front[0]; val p1 = book.front[1]
        val before = p0.wrist.getValue(Near.FAR).x - p0.pelvis.x; val after = p1.wrist.getValue(Near.FAR).x - p1.pelvis.x
        assertTrue("main du dessus : $before → $after", before * after < 0f && abs(after - before) > 300f)
    }

    private val turkishGetup = """
        {"id":"turkish_getup","view":"front","held":[{"kind":"dumbbell","at":"near_hand","grip":"pronated"}],"setting":"mat",
         "frames":[
          {"view":"top","trunk":-90,"near":{"hip":10,"knee":10,"shoulder":90,"elbow":0},"far":{"hip":0,"knee":0,"shoulderAbduction":40},"contacts":["back"]},
          {"trunk":-55,"yaw":20,"near":{"hip":75,"knee":100,"shoulder":150,"elbow":0},"far":{"hip":20,"knee":0,"shoulderAbduction":40,"shoulder":-20,"elbow":60},
           "contacts":["seat","near_foot","far_foot","far_forearm"],"free":["trunk:-15..15","far.hip:-20..20","far.shoulder:-30..30","far.elbow:-30..30"]},
          {"trunk":5,"yaw":20,"near":{"hip":85,"knee":95,"ankle":0,"shoulderAbduction":165,"elbow":0},"far":{"hip":-15,"knee":95,"ankle":-60},
           "contacts":["near_foot","far_knee"],"free":["trunk:-15..15","near.knee:-20..20","far.hip:-20..20"]},
          {"near":{"shoulderAbduction":170,"elbow":0},"contacts":["near_foot","far_foot"]}],
         "sequence":[0,1,2,3]}
    """

    @Test fun aSequenceChangesViewPerStepWithoutStretchingOrBlendingLimbs() {
        val f = ok(turkishGetup)
        assertEquals(FigureView.TOP, FrontRig2027.frameView(f.spec, 0))
        assertEquals(FigureView.FRONT, FrontRig2027.frameView(f.spec, 1))
        assertTrue(drawn(f, 0).contains("vue de dessus") && drawn(f, 3).contains("vue de face"))
        // Le fantôme de l'étape 1 (départ couché) est reprojeté de face : même corps 3D, jamais l'image de dessus collée.
        val ghostInFront = FrontRig2027.project(f.bodies[0], FigureView.FRONT)
        assertNotEquals(f.front[0].headPivot, ghostInFront.headPivot)
        // Debout à la fin, bras tendu au-dessus de la tête : la main au-dessus de la tête.
        assertTrue(f.bodies[3].grip(Near.NEAR).y < f.bodies[3].headPivot.y - 150f)
    }

    private val woodchop = """
        {"id":"woodchop","view":"front","held":[{"kind":"handle","at":"hands"}],
         "supports":[{"kind":"pulley","height":1080,"offset":470,"depth":-40,"to":"hands"}],
         "frames":[
          {"trunkTwist":35,"trunkSide":-6,"near":{"hip":10,"knee":15,"shoulder":135,"shoulderHorizontal":35,"elbow":10},"far":{"hip":10,"knee":15,"shoulder":135,"shoulderHorizontal":-35,"elbow":10},"contacts":["near_foot","far_foot"]},
          {"trunk":20,"trunkTwist":-38,"trunkSide":8,"free":["far.knee:-12..12"],"near":{"hip":30,"knee":35,"hipRotation":-15,"shoulder":40,"shoulderHorizontal":-45,"elbow":10},"far":{"hip":30,"knee":35,"hipRotation":20,"shoulder":40,"shoulderHorizontal":40,"elbow":10},"contacts":["near_foot","far_foot"]}]}
    """

    @Test fun woodchopRotatesTheChestOverThePelvisAlongTheCable() {
        val f = ok(woodchop)
        // Le thorax tourne sur le bassin (épaules d'un côté puis de l'autre) et les mains passent du haut gauche au bas droit.
        fun shoulders(b: Body3) = b.shoulder.getValue(Near.NEAR).z - b.shoulder.getValue(Near.FAR).z
        assertTrue(shoulders(f.bodies[0]) * shoulders(f.bodies[1]) < 0f)
        val g0 = (f.bodies[0].grip(Near.NEAR) + f.bodies[0].grip(Near.FAR)) * 0.5f; val g1 = (f.bodies[1].grip(Near.NEAR) + f.bodies[1].grip(Near.FAR)) * 0.5f
        assertTrue("diagonale : $g0 → $g1", g1.y - g0.y > 300f && g0.x - g1.x > 150f)
        assertTrue(AuthoredPose2027.change(f.solved[0], f.solved[1]) >= 60f)
    }

    @Test fun profileSpecsCannotMixInFrameViews() {
        refused("""{"id":"x","frames":[{"view":"top"}]}""", "DECLARATION")
        refused("""{"id":"x","view":"front","frames":[{"view":"profile"}]}""", "DECLARATION")
    }
}
