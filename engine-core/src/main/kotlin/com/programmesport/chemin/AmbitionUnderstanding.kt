package com.programmesport.chemin

import com.programmesport.chemin.AmbitionText.any
import com.programmesport.chemin.AmbitionText.has
import com.programmesport.chemin.Qualification.Disposition

/**
 * C2 — la compréhension déterministe des formes fréquentes (plan directeur §4.1). Elle couvre ce qu'une table
 * d'ontologie peut reconnaître sans modèle : archétype, disciplines, capacités C0, issue visée. Le modèle local
 * viendra plus tard **compléter** ce qu'elle ne reconnaît pas ; il ne pourra jamais contredire la garde
 * ([AmbitionGuard]) ni ajouter une grandeur non exprimée ([AmbitionMagnitudes]).
 *
 * Mesure : `CheminC2UnderstandingTest` rejoue le corpus C1 et écrit `build/chemin-c2/REPORT.md`. La généralisation
 * réelle se mesure sur un corpus écrit à l'aveugle (voir `docs/le-chemin/C2-COMPRENDRE.md`).
 */
object AmbitionUnderstanding {

    private const val ULTRA_SUPERVISION_FR = "Je peux t'accompagner : une course de cette taille demande un encadrement (entraîneur ou club de trail). Je prépare la base et les sorties longues quand tu me donnes tes semaines d'entraînement."

    fun understand(phrase: String): AmbitionSpec {
        val q = AmbitionGuard.qualify(phrase)
        val magnitudes = AmbitionMagnitudes.read(phrase)
        val horizon = AmbitionMagnitudes.horizon(phrase)
        if (!q.proceeds) return AmbitionSpec(phrase, q, null, emptyList(), emptyList(), emptyList(), magnitudes, null, horizon, emptyList())

        val f = AmbitionText.fold(phrase)
        val statedRepetitions = magnitudes.filter { it.kind == Magnitude.Kind.REPS }.singleOrNull()
            ?.takeIf { magnitudes.none { it.kind == Magnitude.Kind.LOAD || it.kind == Magnitude.Kind.SETS } }
        val recognized = archetypes(f)
        val archetypes = if (recognized.isEmpty() && outcome(f, recognized) == AmbitionOutcome.CAPACITY_THRESHOLD &&
            repetitionGesture(f, statedRepetitions) == "dip")
            listOf("strength_general") else recognized
        val disciplines = disciplines(f, archetypes)
        val outcome = outcome(f, archetypes)
        val repetitionTarget = statedRepetitions?.takeIf { it == target(outcome, magnitudes) ||
            "strength" in disciplines && archetypes.any { a -> a in setOf("road_5k", "road_10k", "road_half", "road_marathon") } }
        val capacities = capacities(f, archetypes, disciplines, outcome, repetitionTarget)
        val componentSupervision = disciplines == listOf("unmapped:kitesurf") &&
            archetypes.all { it == "explore_discipline" } &&
            !any(f, """feu vert medical""", """lombaire""", """entorse""")
        val qualification = if (q.disposition == Disposition.OK && identifiedUltra(f, archetypes))
            Qualification(Disposition.ACCOMPANIED, "supervision", ULTRA_SUPERVISION_FR)
        else if (accompanied(f, archetypes, disciplines)) Qualification(Disposition.ACCOMPANIED,
            if (componentSupervision) "component_supervision" else "supervision",
            "Cette pratique s'apprend ou se reprend avec un encadrement qualifié : je prépare le corps, pas la technique ni la sécurité sur place.") else q
        return AmbitionSpec(phrase, qualification, outcome, archetypes, disciplines, capacities, magnitudes,
            target(outcome, magnitudes), horizon, ambiguities(f, archetypes, outcome, magnitudes))
    }

    // ── Archétypes ─────────────────────────────────────────────────────────────────────────────────────────────

    private data class Arch(val id: String, val patterns: List<String>)

    /** Ordre = priorité : le premier archétype reconnu dans une famille l'emporte (le semi avant le marathon, etc.). */
    private val ARCHETYPES = listOf(
        Arch("ironman", listOf("""ironman""", """70\.3""")),
        Arch("triathlon", listOf("""triathlon""", """duathlon""", """aquathlon""", """\bbrick\b""", """velo \d+ ?km puis""")),
        Arch("body_recomp", listOf("""recomposition""", """\bgras\b""", """graisse""", """mon poids""", """du poids""", """maigrir""", """mincir""", """perdre \d+ ?kg""", """prise de masse""", """\bseche\b""", """tour de taille""", """plus leger""")),
        Arch("apnea_supervised", listOf("""apnee""")),
        Arch("ski_mountaineering", listOf("""ski (de )?rando""", """ski[- ]alpinisme""", """skimo""", """ski alpin""")),
        Arch("ultra_trail_mountain", listOf("""\bultra""", """diagonale""", """utmb""", """\braid\b""", """\btrek""", """\b(80|100|110|160) ?km""", """nuit sous tente""",
            """\b([5-9]\d|1\d\d) ?km (de )?trail""", """trail (de )?([5-9]\d|1\d\d) ?km""", """\bgr\b.*jours""", """autonomie""")),
        Arch("road_half", listOf("""\bsemi\b""", """semi-marathon""", """\b21(?:[.,](?:1|0975))?\s*km\b""", """\bhalf\b""", """course en duo""")),
        Arch("road_marathon", listOf("""marathon""", """\b42(?:[.,]195)?\s*km\b""", """42,195""")),
        Arch("hybrid_race", listOf("""hyrox""", """\bocr\b""", """spartan""", """crossfit""", """\bwod\b""", """tabata""", """burpee""", """thruster""", """race indoor""", """simulacre""",
            """\bsled\b""", """wall ?balls?""", """mud run""", """jump rope""", """corde a sauter""")),
        Arch("swim_endurance", listOf("""\bnag""", """natation""", """crawl""", """piscine""", """eau libre""", """palmes""", """brasse""")),
        Arch("rowing", listOf("""rameur""", """aviron""", """rowing""", """\bergo""")),
        Arch("climbing", listOf("""escalade""", """grimpe""", """\bbloc\b""", """voie en tete""", """\bsae\b""", """falaise""", """blocage a un bras""")),
        Arch("combat_conditioning", listOf("""\bboxe""", """\bjudo""", """\bmma\b""", """\blutte\b""", """jiu""", """karate""")),
        Arch("trail_endurance", listOf("""\btrail""", """d\+""", """d−""", """d-\b""", """denivele""", """en montee""", """en cote""", """cote ?/""", """randonnee""", """\brando""",
            """course nature""", """sommet""", """marche nordique""", """vertical kilometer""", """km vertical""", """course en montagne""", """descente""", """excentrique quad""")),
        Arch("road_5k", listOf("""\b5 ?km""", """\b5k\b""", """cooper""", """\bvma\b""", """pyramid""", """relais""", """\bpiste\b""", """navette""", """\d+ ?x ?\d00 ?m""")),
        Arch("road_10k", listOf("""\b10 ?km""", """\b10k\b""", """\b8 ?km""", """footing""", """\bz2\b""", """zone 2""", """allures? z2""", """sous chaleur""", """courir sous""",
            """reprendre la course""", """cadence de course""", """courir \d+ ?min""", """poussette""")),
        Arch("rom_target", listOf("""grand ecart""", """souplesse""", """mobilite""", """amplitude""", """etirement""", """\byoga\b""", """pigeon""", """hip flexor""",
            """equilibre""", """ouvrir mes epaules""", """poignets""", """thoracic""", """toucher mes pieds""", """chevilles""", """lombaire""", """proprioception""",
            """squat grenouille""", """pied intrinseque""", """ischio""")),
        Arch("strength_general", listOf("""musculation""", """\bmuscu\b""", """salle de (sport|muscu)""", """\bfitness\b""", """squat""", """developpe""", """traction""", """pompes?\b""", """souleve""", """deadlift""", """hip thrust""", """\bpress\b""",
            """\brenfo""", """renforce""", """\bforce\b""", """gainage""", """l-sit""", """handstand""", """dead hang""", """\bgrip\b""", """pistol""", """fente""",
            """omoplate""", """scapula""", """porter""", """porte de sac""", """extension de hanche""", """mollets""", """muscle-up""", """farmer""", """planche""",
            """box jumps?""", """kettlebell""", """zercher""", """\bclean\b""", """overhead carry""")),
        Arch("explore_discipline", listOf("""me mettre (a|au)""", """apprendre""", """decouvrir""", """debuter""", """kitesurf""", """paddle""", """salsa""",
            """\bdanse""", """football""", """tennis""", """parachute""", """canoe""", """kayak""", """orientation""", """cascade""", """jardin""",
            """marcher \d+ ?km""", """sprint""", """\bftp\b""", """a velo""", """cadence velo""", """marches de mon immeuble""", """etages""", """portage""", """porter mon enfant""",
            """trek desert""", """\bdesert\b""", """retour de blessure""", """kickboxing""")),
    )

    /** Familles proches : deux archétypes d'une même famille ne coexistent pas (on garde le plus spécifique). */
    private val FAMILY = mapOf(
        "road_5k" to "road", "road_10k" to "road", "road_half" to "road", "road_marathon" to "road",
        "trail_endurance" to "mountain", "ultra_trail_mountain" to "mountain", "ski_mountaineering" to "mountain",
        "triathlon" to "multi", "ironman" to "multi",
    )

    /** Vrai si la phrase nomme au moins une pratique que l'ontologie connaît (sert aussi à la garde : une phrase ancrée n'est pas vague). */
    internal fun recognizes(f: String): Boolean = ARCHETYPES.any { a -> a.patterns.any { has(f, it) } }

    private val WEAK = setOf("road_10k", "explore_discipline", "rom_target", "strength_general")

    private fun archetypes(f: String): List<String> {
        var hits = ARCHETYPES.filter { a -> a.patterns.any { has(f, it) } }.map { it.id }
        if (general(f) && hits.all { it in WEAK }) return emptyList()
        if (any(f, """velo""", """home-trainer""")) hits = hits - "road_10k"
        if (any(f, """porte de sac""", """sac \d+ ?kg""") && !has(f, """marcher""")) hits = listOf("strength_general")
        if (has(f, """poussette""")) hits = listOf("road_10k")
        // Discipline découverte (portage, désert, kickboxing…) : l'appoint ne devient pas l'archétype.
        val unmappedDiscipline = unmapped(f)
        if (unmappedDiscipline in setOf("portage_enfant", "trek_desert", "cascade", "parachute", "tennis", "canoe", "course_orientation", "sup", "kitesurf", "salsa", "football", "marche_urbaine"))
            hits = listOf("explore_discipline") + hits.filter { it == "strength_general" && has(f, """force relative""") }
        if (unmappedDiscipline == "raquettes") hits = listOf("trail_endurance")
        if (unmappedDiscipline == "kickboxing") hits = listOf("rom_target")
        if (hits.isEmpty()) return emptyList()
        val kept = mutableListOf<String>()
        for (h in hits) {
            val fam = FAMILY[h]
            if (fam != null && kept.any { FAMILY[it] == fam }) continue
            kept += h
        }
        var out: List<String> = kept
        val combined = any(f, """ et (le |la |un |une )?(grand ecart|renfo|renforcement|force|hyrox|trail|gainage|mobilite)""",
            """en meme temps""", """tout en""", """ et reussir""", """et (\w+ )?mobilite""")
        if (!combined && out.size > 1) out = listOf(out.first())
        return out.take(2)
    }

    /** Objectifs d'hygiène générale : pas d'archétype sportif. */
    private fun general(f: String) = any(f, """^marcher (\d[\d ]* pas|tous les jours)""", """journal d'entrainement""", """echauffement""", """regularite""",
        """club running""", """recuperation (cardiaque|active)""", """mieux recuperer""", """dormir""", """sommeil""", """respiration""", """respiratoire""",
        """temps assis""", """pauses actives""", """\bpas (par jour|les jours)""", """home-trainer""", """cycle polarise""", """courir (\d+|une|deux|trois|quatre) fois""",
        """objectif volume""", """a jeun""", """baignades""", """maintenir ma forme""", """\d+ seances force""", """\d+ footings""")

    // ── Disciplines ────────────────────────────────────────────────────────────────────────────────────────────

    private val UNMAPPED = listOf(
        "kitesurf" to "kitesurf", "paddle" to "sup", "salsa" to "salsa", "danse" to "danse", "football" to "football", "tennis" to "tennis",
        "parachute" to "parachute", "canoe" to "canoe", "kayak" to "kayak", "ski alpin" to "ski_alpin", "ski (de )?rando" to "ski_rando",
        "orientation" to "course_orientation", "cascade" to "cascade", "marche nordique" to "marche_nordique", "raquettes" to "raquettes",
        "kickboxing" to "kickboxing", "boxe" to "boxe", "judo" to "judo", "apnee" to "apnée", "marcher \\d+ ?km urbains?" to "marche_urbaine",
        "portage|porte-bebe|porter mon enfant|enfant sur le dos" to "portage_enfant", "desert" to "trek_desert",
    )

    private fun unmapped(f: String): String? = UNMAPPED.firstOrNull { (p, _) -> has(f, p) }?.second

    private fun disciplines(f: String, arch: List<String>): List<String> {
        val d = linkedSetOf<String>()
        for (a in arch) when (a) {
            "road_5k", "road_10k", "road_half", "road_marathon" -> d += "run"
            "trail_endurance" -> d += unmapped(f)?.takeIf { it == "marche_nordique" || it == "raquettes" }?.let { "unmapped:$it" } ?: "trail"
            "ultra_trail_mountain" -> { d += "trail"; if (any(f, """\bultra""", """diagonale""", """utmb""")) d += "ultra" }
            "hybrid_race" -> d += "hybrid"
            "swim_endurance" -> d += "swim"
            "rowing" -> d += "row"
            "climbing" -> d += "climb"
            "strength_general" -> d += "strength"
            "rom_target" -> d += "mobility"
            "body_recomp" -> d += if (any(f, """course""", """courir""", """10 ?km""")) "run" else "general"
            "ironman" -> d += listOf("swim", "bike", "run")
            "triathlon" -> { if (any(f, """triathlon""", """nag""", """natation""")) d += "swim"; d += "bike"; d += "run" }
            "combat_conditioning", "apnea_supervised", "ski_mountaineering" -> d += unmapped(f)?.let { "unmapped:$it" } ?: "general"
            "explore_discipline" -> d += unmapped(f)?.let { "unmapped:$it" } ?: when {
                any(f, """sprint""", """courir""", """course""") -> "run"
                any(f, """velo""", """ftp""") -> "bike"
                else -> "general"
            }
        }
        if (d.isNotEmpty()) {
            if ("mobility" !in d && any(f, """mobilite""", """epaules saines""")) d += "mobility"
            if ("strength" !in d && (any(f, """\brenfo""", """renforce""", """extension de hanche""", """traction""", """gainage""") && "row" !in d || ("row" in d && has(f, """renforcer""")))) d += "strength"
            if ("run" !in d && any(f, """\brun\b""", """\b5 ?km puis""", """course fractionnee""", """sprint""", """post-run""", """10 ?km""")) d += "run"
            if ("general" !in d && "body_recomp" in arch && "run" in d) d += "general"
            if (unmapped(f) == "kickboxing") d += "unmapped:kickboxing"
        }
        if (d.isEmpty()) {
            if (any(f, """velo""", """home-trainer""")) d += "bike"
            if (any(f, """force""")) d += "strength"
            if (any(f, """baignade""", """nag""")) d += "swim"
            if (any(f, """course""", """courir""", """running""", """footing""", """\brun\b""", """fractionne""", """polarise""")) d += "run"
            if (d.isEmpty()) d += "general"
        }
        return d.toList()
    }

    // ── Issue visée ────────────────────────────────────────────────────────────────────────────────────────────

    private fun outcome(f: String, arch: List<String>): AmbitionOutcome {
        val race = any(f, """\b(finir|terminer)\b""", """premier (ultra|10|semi|marathon|trail|hyrox)""", """sans (viser de )?chrono""", """juste terminer""",
            """premiere sortie""", """hyrox open""")
        val distanceRace = arch.any { it in setOf("road_5k", "road_10k", "road_half", "road_marathon", "trail_endurance", "ultra_trail_mountain", "triathlon", "hybrid_race") } &&
            has(f, """\d+ ?km""") && !any(f, """\d+ ?km (run )?/ ?semaine""")
        return when {
            any(f, """\btop ?\d""", """classement""", """podium""", """qualif""") -> AmbitionOutcome.RANK
            "body_recomp" in arch && !any(f, """stabiliser""", """maintenir""") -> AmbitionOutcome.BODY_COMPOSITION
            !race && any(f, """\bsous (les |la barre des )?\d""", """en moins de""", """\ben \d+ ?h ?\d*""", """chrono""", """ameliorer (mon|ma) (temps|vitesse|allure)""",
                """competition""", """\d+ ?h ?\d{2}\b""", """record""", """vertical kilometer""") -> AmbitionOutcome.TIME
            any(f, """me mettre (a|au)""", """apprendre""", """decouvrir""", """debuter""", """stage""", """reprendre (la course|le )""", """me preparer (physiquement )?pour""",
                """preparer (mon corps|un match|un voyage)""", """prepa (physique|generique|jambes)""", """base physique""", """juste le physique""", """retour de blessure""",
                """initiation aviron""", """initiation (\w+ )?club""", """jambes \+ core""", """kitesurf""") && !any(f, """\bfinir\b""", """\d+ ?km""", """\btrek""") -> AmbitionOutcome.EXPLORE
            race || distanceRace -> AmbitionOutcome.FINISH
            !has(f, """chaque cote""") && any(f, """par semaine""", """/ ?semaine""", """x ?/ ?semaine""", """fois par""", """\bchaque\b""", """tous les jours""", """quotidien""",
                """par jour""", """/ ?jour""", """routine""", """pendant (\d+|un|une|deux|trois|quatre|douze) (mois|semaines)""", """regularite""", """journal d'entrainement""", """tenir un journal""",
                """stabiliser mon poids""", """rejoindre un club""", """\d+ seance""", """habitude""", """chaque matin""", """le soir""", """cette semaine""", """les jours sans""",
                """semaine stables""", """maintenir ma forme""", """avant les seances""", """post-run""", """mieux recuperer""", """dormir""", """pauses actives""", """a jeun""") -> AmbitionOutcome.HABIT
            any(f, """preparer (un|une|mes)? ?(course|trail|marathon|42|raid|trek|escape|ultra|10|semi|voyage)""", """course (de|nature|en duo|tempo)""", """enchainer .* simulacre""",
                """week-end""", """objectif photo""", """\bjouer\b""", """marcher \d+ ?km""", """tenir \d+ ?h de""", """premier ultra""", """\bocr\b""", """spartan""",
                """participer""", """gravir un col""", """randonnee \d+ ?km""", """en randonnee""", """survivre""", """\d+ ?km (en|dans|avec)""", """fun run""", """poussette""",
                """\btrek\b""", """\bgr\b""", """canoe \d+""", """trail (nocturne|initiation)""") ||
                (arch.any { it in setOf("triathlon", "ironman", "ultra_trail_mountain") }) -> AmbitionOutcome.FINISH
            else -> AmbitionOutcome.CAPACITY_THRESHOLD
        }
    }

    // ── Capacités C0 ───────────────────────────────────────────────────────────────────────────────────────────

    private const val AERO = "energy.aerobic_base"
    private fun aero(mod: String) = "$AERO[modality=$mod]"

    private fun capacities(f: String, arch: List<String>, disc: List<String>, outcome: AmbitionOutcome, repetitionTarget: Magnitude?): List<String> {
        val c = linkedSetOf<String>()
        val time = outcome == AmbitionOutcome.TIME
        for (a in arch) when (a) {
            "road_marathon" -> when {
                any(f, """allure marathon""") -> { c += "energy.threshold[modality=run]"; c += aero("run"); c += "mechanics.impact_tolerance" }
                arch.size > 1 -> { c += aero("run"); c += "mechanics.impact_tolerance" }
                else -> { c += aero("run"); if (time) { c += "energy.threshold[modality=run]"; c += "energy.max_aerobic_power[modality=run]" }; c += "mechanics.impact_tolerance"; c += "energy.cardiac_recovery" }
            }
            "road_half" -> {
                c += aero("run")
                when {
                    any(f, """record""") -> { c += "energy.threshold[modality=run]"; c += "energy.max_aerobic_power[modality=run]" }
                    any(f, """tempo""", """allure""", """duo""", """sous""", """chrono""", """moins de""") || time || arch.size > 1 -> { c += "energy.threshold[modality=run]"; if (any(f, """moins de""")) c += "mechanics.impact_tolerance" }
                    else -> c += "mechanics.impact_tolerance"
                }
            }
            "road_10k" -> when {
                any(f, """chaleur""") -> { c += "terrain.heat_tolerance"; c += aero("run"); c += "energy.cardiac_recovery" }
                any(f, """effort percu""", """allures? z2""") -> { c += aero("run"); c += "energy.cardiac_recovery" }
                any(f, """reprendre""") -> { c += aero("run"); c += "mechanics.impact_tolerance"; c += "energy.cardiac_recovery" }
                any(f, """cadence""") -> { c += "mechanics.impact_tolerance"; c += aero("run") }
                any(f, """tempo""") -> { c += "energy.threshold[modality=run]"; c += aero("run") }
                any(f, """poussette""") -> { c += aero("run"); c += "muscle.push_strength"; c += "muscle.core_stability" }
                time || "body_recomp" in arch -> { c += aero("run"); c += "energy.threshold[modality=run]" }
                else -> { c += aero("run"); c += "mechanics.impact_tolerance" }
            }
            "road_5k" -> when {
                has(f, """relais""") -> { c += aero("run"); c += "energy.threshold[modality=run]" }
                any(f, """deguisement""", """fun run""") -> { c += aero("run"); c += "terrain.heat_tolerance"; c += "mechanics.impact_tolerance" }
                any(f, """pyramid""", """piste""", """navette""", """\d+ ?x ?\d00""") -> { c += "energy.max_aerobic_power[modality=run]"; c += "energy.anaerobic_capacity[modality=run]" }
                time && any(f, """sous""") -> { c += "energy.max_aerobic_power[modality=run]"; c += "energy.threshold[modality=run]"; c += "energy.anaerobic_capacity[modality=run]" }
                else -> { c += "energy.max_aerobic_power[modality=run]"; c += aero("run") }
            }
            "trail_endurance" -> when {
                has(f, """marche nordique""") -> { c += AERO; c += "mechanics.shoulder_mobility"; c += "muscle.core_stability" }
                has(f, """raquettes""") -> { c += "terrain.ascent"; c += AERO; c += "muscle.strength_endurance" }
                any(f, """glute""", """genou""") -> { c += "muscle.squat_strength"; c += "muscle.eccentric_tolerance"; c += "mechanics.joint_stability" }
                any(f, """mollets""") -> { c += "mechanics.ankle_mobility"; c += "muscle.eccentric_tolerance"; c += "terrain.ascent" }
                any(f, """excentrique""") -> { c += "muscle.eccentric_tolerance"; c += "terrain.technical_descent"; c += "muscle.squat_strength" }
                any(f, """cote ?/ ?descente""") -> { c += "terrain.ascent"; c += "muscle.eccentric_tolerance"; c += "terrain.technical_descent" }
                any(f, """descendre""", """descente""") -> { c += "terrain.technical_descent"; c += "muscle.eccentric_tolerance"; c += "mechanics.ankle_mobility" }
                any(f, """nocturne""", """\bnuit\b""") -> { c += "terrain.night"; c += AERO; c += "mechanics.proprioception" }
                any(f, """fractionne""", """\d+ ?x ?\d+""") -> { c += "terrain.ascent"; c += "energy.max_aerobic_power[modality=run]"; c += "muscle.strength_endurance" }
                any(f, """vitesse""", """vertical""") -> { c += "terrain.ascent"; c += "energy.max_aerobic_power"; c += "muscle.strength_endurance" }
                else -> {
                    c += "terrain.ascent"
                    if (any(f, """renfo""", """renforcement""")) c += "muscle.eccentric_tolerance"
                    if (any(f, """mobilite""")) c += "mechanics.hip_mobility[axis=flexion]"
                    c += AERO
                    if (any(f, """course nature""") || (any(f, """\d+ ?km""") && any(f, """finir""", """course""") && !any(f, """renfo"""))) c += "terrain.technical_descent"
                }
            }
            "ultra_trail_mountain" -> when {
                any(f, """trek""") && !any(f, """nepal""", """voyage""") -> { c += "terrain.loaded_carry_endurance"; c += "energy.ultra_endurance"; c += "terrain.ascent" }
                any(f, """\bgr\b""", """autonomie""") -> { c += "energy.ultra_endurance"; c += "terrain.loaded_carry_endurance"; c += "terrain.ascent" }
                any(f, """nepal""", """voyage""") -> { c += "energy.ultra_endurance"; c += "terrain.ascent"; c += AERO }
                any(f, """\d+ ?km trail""", """trail (de )?\d+""") && any(f, """d\+""") -> { c += "energy.ultra_endurance"; c += "terrain.ascent"; c += "terrain.technical_descent"; c += "muscle.eccentric_tolerance" }
                else -> {
                    c += "energy.ultra_endurance"; c += "terrain.ascent"
                    if (any(f, """diagonale""", """utmb""", """descente""")) { c += "terrain.technical_descent"; c += "muscle.eccentric_tolerance" }
                    if (any(f, """\braid\b""")) c += "terrain.loaded_carry_endurance"
                    if (any(f, """diagonale""", """utmb""", """\bultra""", """\braid\b""", """nuit""")) c += "terrain.night"
                    if (!any(f, """\braid\b""")) c += AERO
                    if (any(f, """diagonale""", """sac""", """charge""")) c += "terrain.loaded_carry_endurance"
                }
            }
            "hybrid_race" -> when {
                has(f, """tabata""") -> { c += "energy.anaerobic_capacity"; c += "muscle.strength_endurance"; c += "energy.cardiac_recovery" }
                any(f, """jump rope""", """corde a sauter""") -> { c += "mechanics.impact_tolerance"; c += AERO; c += "mechanics.ankle_mobility" }
                has(f, """burpee""") -> { c += "muscle.strength_endurance"; c += AERO; c += "mechanics.impact_tolerance" }
                has(f, """thruster""") -> { c += aero("run"); c += "muscle.strength_endurance"; c += "muscle.squat_strength" }
                any(f, """escape""", """race indoor""") -> { c += "muscle.strength_endurance"; c += AERO; c += "muscle.grip_endurance" }
                any(f, """mud run""") -> { c += "muscle.strength_endurance"; c += AERO; c += "muscle.grip_endurance"; c += "muscle.grip_strength" }
                any(f, """sled""", """wall ?ball""", """stations""") && !any(f, """enchainer""") -> { c += "muscle.strength_endurance"; c += "muscle.carry_strength"; c += "skill.hybrid_transitions"; c += "muscle.grip_endurance"; c += "muscle.grip_strength" }
                any(f, """simulacre""", """enchainer""") -> { c += AERO; c += "muscle.strength_endurance"; c += "skill.hybrid_transitions" }
                any(f, """ocr""", """spartan""") -> { c += "muscle.strength_endurance"; c += "muscle.carry_strength"; c += AERO; c += "muscle.grip_endurance"; c += "muscle.grip_strength" }
                any(f, """recuper""") -> { c += "skill.hybrid_transitions"; c += "muscle.strength_endurance"; c += "energy.cardiac_recovery"; c += AERO }
                arch.size > 1 -> { c += "muscle.strength_endurance"; c += AERO; c += "skill.hybrid_transitions" }
                else -> { c += AERO; c += "muscle.strength_endurance"; c += "muscle.carry_strength"; c += "skill.hybrid_transitions"; c += "muscle.grip_endurance"; c += "muscle.grip_strength" }
            }
            "swim_endurance" -> when {
                any(f, """rotateur""") -> { c += "mechanics.shoulder_mobility"; c += "mechanics.joint_stability" }
                any(f, """epaules saines""") -> { c += "mechanics.shoulder_mobility"; c += aero("swim"); c += "mechanics.thoracic_mobility" }
                any(f, """epaule""") -> { c += aero("swim"); c += "mechanics.shoulder_mobility"; c += "skill.swimming" }
                any(f, """technique""", """educatif""", """club""") -> { c += aero("swim"); c += "skill.swimming" }
                has(f, """palmes""") -> { c += aero("swim"); c += AERO }
                else -> { c += aero("swim"); c += AERO; c += "composition_respiration.breath_control"; if (any(f, """eau libre""", """encadr""")) c += "skill.swimming" }
            }
            "rowing" -> when {
                any(f, """renforcer""", """\bdos\b""") -> { c += "muscle.pull_strength"; c += "muscle.hinge_strength"; c += "muscle.core_stability" }
                any(f, """initiation""", """club""") -> { c += "muscle.pull_strength"; c += AERO; c += "skill.unmapped:rowing" }
                else -> { c += AERO; c += "muscle.strength_endurance"; c += "muscle.pull_strength" }
            }
            "climbing" -> when {
                has(f, """blocage""") -> { c += "muscle.pull_strength"; c += "muscle.grip_endurance"; c += "muscle.relative_strength" }
                has(f, """stage""") -> { c += "muscle.grip_endurance"; c += "muscle.grip_strength"; c += "muscle.pull_strength"; c += "muscle.strength_endurance"; c += "skill.climbing" }
                else -> { c += "muscle.pull_strength"; c += "muscle.grip_endurance"; c += "muscle.grip_strength"; c += "muscle.core_stability"; c += "skill.climbing" }
            }
            "combat_conditioning" -> if (has(f, """judo""")) { c += "muscle.strength_endurance"; c += "muscle.grip_strength"; c += "muscle.grip_endurance"; c += "muscle.core_stability"; c += "energy.anaerobic_capacity"; c += "skill.combat" }
                else { c += "energy.anaerobic_capacity"; c += "muscle.strength_endurance"; c += "energy.cardiac_recovery"; c += "skill.combat" }
            "apnea_supervised" -> { c += "composition_respiration.static_dry_apnea"; c += "composition_respiration.breath_control"; if (arch.size == 1) c += "energy.cardiac_recovery" }
            "ski_mountaineering" -> if (has(f, """ski alpin""")) { c += "muscle.squat_strength"; c += "muscle.eccentric_tolerance"; c += "muscle.core_stability"; c += "skill.unmapped:alpine_ski" }
                else { c += "terrain.ascent"; c += AERO; if (has(f, """encadr""")) c += "muscle.eccentric_tolerance" else c += "terrain.altitude_tolerance"; c += "skill.unmapped:ski_mountaineering" }
            "ironman" -> { c += aero("swim"); c += aero("bike"); c += "energy.ultra_endurance"; c += AERO; c += "energy.cardiac_recovery" }
            "triathlon" -> { if ("swim" in disc) c += aero("swim"); c += aero("bike"); c += AERO; c += "mechanics.impact_tolerance" }
            "body_recomp" -> {
                c += "composition_respiration.body_composition"
                when {
                    any(f, """stabiliser""", """maintenir""") -> c += AERO
                    any(f, """muscle""") -> { c += "muscle.pull_strength"; c += "muscle.squat_strength" }
                    any(f, """preservant la force""", """force""") -> { c += AERO; c += "muscle.relative_strength" }
                    any(f, """course""", """courir""") -> { c += aero("run"); c += "mechanics.impact_tolerance" }
                    "road_10k" in arch -> Unit
                    else -> c += AERO
                }
            }
            "rom_target" -> rom(f, c, arch.size > 1)
            "strength_general" -> strength(f, c, arch.size > 1, repetitionTarget)
            "explore_discipline" -> explore(f, c)
        }
        if (arch.isEmpty()) general(f, c)
        // A numeric repetition ambition remains present beside a timed road ambition.
        // Weak archetype pruning must not discard its separately expressed strength requirement.
        val explicitGrip = any(f, """dead hang""", """\bgrip\b""", """suspension""")
        if ("strength" in disc && "strength_general" !in arch && repetitionTarget != null)
            strength(f, c, true, repetitionTarget)
        // A multi-target programme has no single repetitionTarget. Its named pull-ups still
        // retain their existing general preparation, without adding an unstated relative-force goal.
        if ("strength" in disc && "strength_general" !in arch && explicitGrip && has(f, """traction"""))
            c += "muscle.pull_strength"
        // A separately named hang/grip remains its own need beside pull-ups. It is neither
        // certified by pulling strength nor erased when another strength branch wins.
        if (explicitGrip) c += "muscle.grip_endurance"
        if (has(f, """chaleur""") && "road_5k" !in arch) c += "terrain.heat_tolerance"
        if (has(f, """altitude""")) c += "terrain.altitude_tolerance"
        if (has(f, """recuperer cardiaquement|recuperation cardiaque""")) c += "energy.cardiac_recovery"
        return c.toList()
    }

    private fun rom(f: String, c: MutableSet<String>, combined: Boolean) {
        when {
            has(f, """grand ecart""") -> { c += "mechanics.hip_mobility[axis=abduction]"; c += "mechanics.hip_mobility[axis=flexion]"; if (!combined) { c += "mechanics.thoracic_mobility"; c += "mechanics.joint_stability" } }
            has(f, """pigeon""") -> { c += "mechanics.hip_mobility[axis=flexion]"; c += "mechanics.hip_mobility[axis=abduction]" }
            has(f, """grenouille""") -> { c += "mechanics.hip_mobility[axis=abduction]"; c += "mechanics.ankle_mobility" }
            any(f, """equilibre""") -> { c += "mechanics.balance"; c += "mechanics.proprioception"; c += "mechanics.ankle_mobility" }
            any(f, """proprioception""") -> { c += "mechanics.proprioception"; c += "mechanics.ankle_mobility"; c += "mechanics.balance" }
            any(f, """pied intrinseque""") -> { c += "mechanics.proprioception"; c += "mechanics.ankle_mobility" }
            has(f, """chevilles""") -> { c += "mechanics.ankle_mobility"; c += "muscle.squat_strength" }
            any(f, """ischio""") -> { c += "mechanics.hip_mobility[axis=flexion]"; if (has(f, """kick|boxe|combat""")) c += "skill.combat" else c += "mechanics.thoracic_mobility" }
            any(f, """toucher mes pieds""") -> { c += "mechanics.hip_mobility[axis=flexion]"; c += "mechanics.thoracic_mobility" }
            any(f, """lombaire""") -> { c += "mechanics.hip_mobility[axis=flexion]"; c += "mechanics.thoracic_mobility"; c += "muscle.core_stability" }
            has(f, """poignet""") -> { c += "mechanics.shoulder_mobility"; c += "mechanics.joint_stability" }
            has(f, """epaule""") -> { c += "mechanics.shoulder_mobility"; c += "mechanics.thoracic_mobility"; c += "mechanics.joint_stability" }
            any(f, """hanche""", """hip flexor""") && !any(f, """routine""", """guidee""") -> { c += "mechanics.hip_mobility[axis=flexion]"; if (any(f, """thoracic""")) c += "mechanics.thoracic_mobility" else c += "mechanics.ankle_mobility" }
            else -> { c += "mechanics.hip_mobility[axis=flexion]"; c += "mechanics.thoracic_mobility"; c += "mechanics.shoulder_mobility" }
        }
    }

    /** CANDIDATE C2/D35: a directly named repetition target, never a force/load equivalence.
     * No scope, test, personal measurement or dose is selected by this lexical recognition. */
    private fun repetitionGesture(f: String, target: Magnitude?): String? {
        if (target == null || target.value.toIntOrNull()?.let { it > 0 } != true) return null
        val named = Regex("""\b\d+\s*(pompes?|tractions?|dips?)\b""")
            .matchEntire(AmbitionText.fold(target.raw))?.groupValues?.get(1)?.removeSuffix("s") ?: return null
        val gestures = Regex("""\b(pompes?|tractions?|dips?)\b""").findAll(f)
            .map { it.value.removeSuffix("s") }.toSet()
        if (gestures != setOf(named) || any(f,
                """\b(force|lest\w*|charges?|kg|kilos?|rm|relative|relative_strength|assiste\w*|elastique\w*|kipping|explosif\w*|renfo\w*|squats?|developpe|muscle-up)\b""",
                """\b(pas|non|ni|ou|entre|series?)\b""", """[-−]\s*\d""", """\d[.,]\d""", """\d\s*x\s*\d""",
                """par (jour|semaine)|tous les jours""")) return null
        return named
    }

    private fun strength(f: String, c: MutableSet<String>, combined: Boolean, repetitionTarget: Magnitude?) {
        val repeated = repetitionGesture(f, repetitionTarget)
        when {
            repeated != null -> {
                c += when {
                    repeated == "traction" && repetitionTarget?.value?.toIntOrNull() == 1 -> "muscle.pull_strength[pattern=vertical]"
                    repeated == "traction" -> "muscle.strength_endurance[pattern=vertical]"
                    else -> "muscle.strength_endurance"
                }
                // Keep the existing complementary need; repetitions do not certify core stability.
                if (repeated == "pompe" || repeated == "traction" && has(f, """strict""")) c += "muscle.core_stability"
            }
            combined && has(f, """traction""") -> { c += "muscle.pull_strength"; c += "muscle.relative_strength" }
            combined && has(f, """gainage""") -> c += "muscle.core_stability"
            any(f, """renforcement musculaire complet""", """renfo(rcement)? (complet|general|global)""") -> { c += "muscle.pull_strength"; c += "muscle.push_strength"; c += "muscle.squat_strength"; c += "muscle.hinge_strength"; c += "muscle.core_stability" }
            has(f, """\bclean\b""") -> { c += "muscle.hinge_strength"; c += "muscle.power"; c += "skill.unmapped:olympic_lift" }
            has(f, """muscle-up""") -> { c += "muscle.pull_strength"; c += "muscle.push_strength"; c += "muscle.relative_strength" }
            has(f, """kettlebell""") -> { c += "muscle.hinge_strength"; c += "muscle.carry_strength"; c += "muscle.strength_endurance"; c += "muscle.core_stability" }
            has(f, """zercher""") -> { c += "muscle.carry_strength"; c += "muscle.core_stability"; c += "muscle.squat_strength" }
            has(f, """farmer""") -> { c += "muscle.carry_strength"; c += "muscle.grip_endurance"; c += "muscle.grip_strength"; c += "muscle.core_stability" }
            any(f, """overhead carry""", """scapula""") -> { c += "muscle.carry_strength"; c += "mechanics.shoulder_mobility"; c += "muscle.core_stability" }
            has(f, """box jump""") -> { c += "muscle.power"; c += "mechanics.impact_tolerance"; c += "mechanics.joint_stability" }
            has(f, """pistol""") -> { c += "muscle.squat_strength"; c += "mechanics.balance"; c += "muscle.relative_strength" }
            has(f, """hip thrust""") -> { c += "muscle.hinge_strength"; c += "muscle.squat_strength" }
            has(f, """extension de hanche""") -> { c += "muscle.hinge_strength"; c += "muscle.power" }
            any(f, """fente""", """genou""") -> { c += "muscle.squat_strength"; c += "mechanics.joint_stability"; c += "mechanics.balance" }
            any(f, """squats consecutifs""", """\d+ squats""") -> { c += "muscle.squat_strength"; c += "muscle.strength_endurance" }
            has(f, """squat""") -> { c += "muscle.squat_strength"; c += "muscle.core_stability" }
            any(f, """traction""") -> { c += "muscle.pull_strength"; c += "muscle.relative_strength"; if (has(f, """strict""")) c += "muscle.core_stability" }
            any(f, """dead hang""", """\bgrip\b""", """suspension""") -> { c += "muscle.grip_endurance"; c += "muscle.pull_strength" }
            any(f, """omoplate""", """posture""") -> { c += "muscle.pull_strength"; c += "mechanics.shoulder_mobility"; c += "mechanics.thoracic_mobility" }
            has(f, """handstand""") -> { c += "muscle.push_strength"; c += "muscle.core_stability"; c += "mechanics.balance" }
            has(f, """planche laterale""") -> { c += "muscle.core_stability"; c += "mechanics.joint_stability" }
            has(f, """planche""") -> c += "muscle.core_stability"
            any(f, """l-sit""", """gainage""") -> { c += "muscle.core_stability"; c += "muscle.push_strength" }
            any(f, """developpe couche""") -> { c += "muscle.push_strength"; c += "mechanics.joint_stability" }
            any(f, """pompes?\b""", """developpe militaire""") -> { c += "muscle.push_strength"; c += "muscle.core_stability" }
            any(f, """\bpress\b""", """developpe""") -> { c += "muscle.push_strength"; c += "muscle.core_stability"; c += "mechanics.joint_stability" }
            any(f, """souleve""", """deadlift""") -> { c += "muscle.hinge_strength"; c += "muscle.grip_strength"; c += "muscle.core_stability" }
            any(f, """mollets""") -> { c += "mechanics.ankle_mobility"; c += "mechanics.joint_stability" }
            any(f, """porte de sac""", """sac \d+ ?kg""") -> { c += "terrain.loaded_carry_endurance"; c += AERO; c += "muscle.core_stability" }
            any(f, """porter""", """courses""") -> { c += "muscle.carry_strength"; c += "muscle.grip_endurance"; c += "muscle.core_stability" }
            any(f, """force relative""") -> { c += "muscle.relative_strength"; if (!has(f, """kitesurf""")) { c += "muscle.pull_strength"; c += "muscle.push_strength" } }
            any(f, """renfo""", """renforcement""") -> { c += "muscle.squat_strength"; c += "muscle.hinge_strength" }
            else -> { c += "muscle.squat_strength"; c += "muscle.core_stability" }
        }
    }

    private fun explore(f: String, c: MutableSet<String>) {
        val u = unmapped(f)
        when {
            u == "kitesurf" -> { c += "muscle.core_stability"; c += "muscle.grip_endurance"; c += "mechanics.balance"; if (!has(f, """force relative""")) c += AERO else c += "muscle.relative_strength"; c += "skill.unmapped:kitesurf" }
            u == "sup" -> { c += "muscle.core_stability"; c += "mechanics.balance"; c += AERO; c += "skill.unmapped:stand_up_paddle" }
            u == "salsa" || u == "danse" -> { c += AERO; c += "mechanics.ankle_mobility"; c += "mechanics.joint_stability"; c += "skill.unmapped:dance_${u}" }
            u == "football" -> { c += AERO; c += "energy.anaerobic_capacity"; c += "mechanics.impact_tolerance"; c += "skill.unmapped:football" }
            u == "tennis" -> { c += AERO; c += "mechanics.shoulder_mobility"; c += "energy.anaerobic_capacity"; c += "skill.unmapped:tennis" }
            u == "parachute" -> { c += "muscle.core_stability"; c += "mechanics.joint_stability"; c += "skill.unmapped:parachute" }
            u == "cascade" -> { c += "muscle.power"; c += "muscle.core_stability"; c += "mechanics.impact_tolerance"; c += "skill.unmapped:stunt_cascade" }
            u == "canoe" -> { c += "muscle.pull_strength"; c += "muscle.strength_endurance"; c += AERO; c += "skill.unmapped:canoe" }
            u == "course_orientation" -> { c += AERO; c += "mechanics.proprioception"; c += "skill.unmapped:orienteering" }
            u == "portage_enfant" -> { c += "terrain.loaded_carry_endurance"; c += "terrain.ascent"; c += AERO; c += "muscle.core_stability" }
            u == "trek_desert" -> { c += "terrain.heat_tolerance"; c += "energy.ultra_endurance"; c += "terrain.loaded_carry_endurance"; c += AERO }
            u == "marche_urbaine" || has(f, """marcher \d+ ?km""") -> { c += "terrain.loaded_carry_endurance"; c += AERO; c += "mechanics.impact_tolerance" }
            has(f, """sprint""") -> { c += "energy.anaerobic_power"; c += "muscle.power"; c += "energy.anaerobic_capacity[modality=run]" }
            any(f, """col""", """\d+ ?%""") && has(f, """velo""") -> { c += aero("bike"); c += "terrain.ascent"; c += AERO }
            any(f, """velo""", """ftp""") -> { c += aero("bike"); c += AERO; if (has(f, """ftp""")) c += "energy.threshold" }
            any(f, """marches""", """etages""") -> { c += "terrain.ascent"; c += AERO; c += "muscle.strength_endurance" }
            has(f, """retour de blessure""") -> { c += AERO; c += "mechanics.joint_stability"; c += "mechanics.proprioception" }
            has(f, """jardin""") -> { c += "muscle.squat_strength"; c += "mechanics.ankle_mobility"; c += "mechanics.hip_mobility[axis=flexion]" }
            u != null -> { c += AERO; c += "muscle.core_stability"; c += "mechanics.balance"; c += "skill.unmapped:$u" }
            else -> { c += AERO; c += "muscle.core_stability" }
        }
    }

    private fun general(f: String, c: MutableSet<String>) {
        when {
            has(f, """recuperation cardiaque""") -> { c += "energy.cardiac_recovery"; c += "energy.max_aerobic_power" }
            any(f, """recuperation active""", """mieux recuperer""") -> { c += "energy.cardiac_recovery"; c += AERO }
            any(f, """dormir""", """sommeil""") -> c += "energy.cardiac_recovery"
            any(f, """mobility""", """mobilite""") && any(f, """respiration""") -> { c += "composition_respiration.breath_control"; c += "mechanics.thoracic_mobility"; c += "mechanics.hip_mobility[axis=flexion]" }
            any(f, """respiration""", """respiratoire""") -> { c += "composition_respiration.breath_control"; c += "energy.cardiac_recovery" }
            any(f, """temps assis""", """pauses actives""") -> { c += "mechanics.hip_mobility[axis=flexion]"; c += "mechanics.thoracic_mobility" }
            has(f, """echauffement""") -> { c += "mechanics.thoracic_mobility"; c += "mechanics.hip_mobility[axis=flexion]"; c += "mechanics.ankle_mobility" }
            any(f, """home-trainer""", """velo""") -> { c += aero("bike"); c += AERO }
            any(f, """force""") && any(f, """footing""") -> { c += "muscle.pull_strength"; c += "muscle.squat_strength"; c += aero("run") }
            any(f, """baignade""") -> { c += aero("swim"); c += AERO; c += "mechanics.impact_tolerance" }
            any(f, """polarise""") -> { c += aero("run"); c += "energy.threshold[modality=run]"; c += "energy.max_aerobic_power[modality=run]" }
            any(f, """maintenir ma forme""") -> { c += AERO; c += "muscle.core_stability" }
            any(f, """courir (\d+|une|deux|trois|quatre) fois""", """\d+ ?km run""", """sorties course""") -> { c += aero("run"); c += "mechanics.impact_tolerance" }
            any(f, """club running""", """course par semaine""", """a jeun""") -> c += aero("run")
            else -> c += AERO
        }
    }

    // ── Encadrement, cible, ambiguïtés ─────────────────────────────────────────────────────────────────────────

    private val SUPERVISED_UNMAPPED = setOf("kitesurf", "sup", "canoe", "kayak", "ski_rando", "apnée", "boxe", "judo")

    /** D44: recognizing the ultra is enough for whole-ambition supervision, never for a dose.
     * These distance forms already belong to C2's ultra category. The broader archetype also
     * serves trek/autonomy demands, which alone do not identify an ultra race. */
    private fun identifiedUltra(f: String, arch: List<String>): Boolean =
        "ultra_trail_mountain" in arch && any(f,
            """\bultra(?:[- ]?trail)?\b""", """\bdiagonale des fous\b""", """\butmb\b""",
            """\b(80|100|110|160) ?km\b""", """\b([5-9]\d|1\d\d) ?km (de )?trail\b""",
            """\btrail (de )?([5-9]\d|1\d\d) ?km\b""")

    private fun accompanied(f: String, arch: List<String>, disc: List<String>): Boolean =
        (arch.any { it in setOf("climbing", "combat_conditioning", "apnea_supervised") } && !has(f, """blocage""")) ||
            ("ski_mountaineering" in arch && !has(f, """ski alpin""")) ||
            disc.any { it.startsWith("unmapped:") && it.removePrefix("unmapped:") in SUPERVISED_UNMAPPED } ||
            any(f, """encadr""", """feu vert medical""", """technique club""", """lombaire""", """entorse""") ||
            ("swim" in disc && any(f, """epaule""", """rotateur""", """club""", """educatif""")) ||
            (arch.contains("rowing") && any(f, """initiation""", """club""")) ||
            (arch.contains("strength_general") && has(f, """club"""))

    private fun target(outcome: AmbitionOutcome, m: List<Magnitude>): Magnitude? {
        fun first(vararg k: Magnitude.Kind) = m.firstOrNull { it.kind in k }
        return when (outcome) {
            AmbitionOutcome.TIME -> first(Magnitude.Kind.TIME, Magnitude.Kind.DURATION)
            AmbitionOutcome.RANK -> first(Magnitude.Kind.RANK)
            AmbitionOutcome.CAPACITY_THRESHOLD -> first(Magnitude.Kind.LOAD, Magnitude.Kind.REPS, Magnitude.Kind.SETS, Magnitude.Kind.DURATION, Magnitude.Kind.ELEVATION, Magnitude.Kind.DISTANCE, Magnitude.Kind.GRADE)
            AmbitionOutcome.FINISH -> first(Magnitude.Kind.DISTANCE, Magnitude.Kind.ELEVATION, Magnitude.Kind.DURATION)
            AmbitionOutcome.HABIT -> first(Magnitude.Kind.FREQUENCY, Magnitude.Kind.STEPS, Magnitude.Kind.DURATION)
            else -> null
        }
    }

    private fun ambiguities(f: String, arch: List<String>, outcome: AmbitionOutcome, m: List<Magnitude>): List<String> = buildList {
        if (has(f, """grand ecart""")) add("Grand écart facial ou longitudinal ? Les deux ne se préparent pas de la même façon.")
        if (outcome == AmbitionOutcome.TIME && m.none { it.kind == Magnitude.Kind.TIME || it.kind == Magnitude.Kind.DURATION }) add("Quel temps vises-tu ? Aucun chrono n'est dit.")
        if (arch.isEmpty()) add("Aucune discipline précise : la décomposition reste générale.")
        add("Ton niveau actuel n'est pas connu : il sera situé par tes données ou par un test, jamais deviné.")
    }
}
