package com.programmesport.safety

import com.programmesport.RunMode
import com.programmesport.TravelMode
import com.programmesport.safety.SegmentVerdict.ATYPICAL_OR_DIFFICULT
import com.programmesport.safety.SegmentVerdict.INCOMPATIBLE
import com.programmesport.safety.SegmentVerdict.INSUFFICIENT_DATA
import com.programmesport.safety.SegmentVerdict.RESTRICTED

/**
 * Règles explicables, une par donnée. Seuils documentés (contrat §3) ; ce sont des choix prudents,
 * pas des mesures : à revoir avec la recette terrain. Une règle ne lit QUE les tags fournis ; une
 * clé absente ne vaut jamais « tout va bien ».
 */
object SegmentRules {
    private val WALK = TravelMode.WALK
    private val RUN = TravelMode.RUN
    private val BIKE = TravelMode.BIKE

    fun evaluate(tags: Map<String, String>, source: EvidenceSource, mode: SafetyMode): List<Reason> {
        val r = mutableListOf<Reason>()
        fun add(code: String, text: String, impact: SegmentVerdict?, positive: Boolean = false) { r += Reason(code, text, source, impact, positive) }
        val travel = mode.travel

        // ── Accès et restrictions : la source seule fait foi ; le mode précis prime sur l'accès général (OSM).
        val ignAccess = listOfNotNull(tags["acces_pieton"], tags["nature_de_la_restriction"]).joinToString(" ")
        if (Regex("interdit|impossible|restreint|prive|ayants_droit").containsMatchIn(ignAccess) && travel != BIKE) {
            add("ign_access", "Accès piéton indiqué « ${ignAccess.replace('_', ' ').trim()} » par l'IGN", RESTRICTED)
        }
        val modeKey = when (travel) { BIKE -> "bicycle"; else -> "foot" }
        val modeTag = tags[modeKey] ?: tags["node:$modeKey"]
        val access = tags["access"] ?: tags["node:access"]
        when {
            modeTag in setOf("no", "private") -> add("osm_${modeKey}_no", "Interdit ${if (travel == BIKE) "aux vélos" else "aux piétons"} ($modeKey=$modeTag)", RESTRICTED)
            travel == BIKE && modeTag in setOf("dismount", "use_sidepath") -> add("osm_bicycle_$modeTag", if (modeTag == "dismount") "Vélo à la main (bicycle=dismount)" else "Piste parallèle obligatoire (bicycle=use_sidepath)", INCOMPATIBLE)
            modeTag in setOf("yes", "designated", "official", "permissive") -> Unit
            access in setOf("no", "private") -> add("osm_access_no", "Accès interdit ou privé (access=$access)", RESTRICTED)
            access in setOf("destination", "customers", "delivery", "agricultural", "forestry") -> add("osm_access_limited", "Accès limité (access=$access)", INSUFFICIENT_DATA)
        }

        // ── Nature de la voie (IGN).
        tags["nature"]?.let { n ->
            when (n) {
                "type_autoroutier", "quasi_autoroute", "bretelle" -> add("ign_motorway", "Voie de type autoroutier (IGN)", INCOMPATIBLE)
                "bac_ou_liaison_maritime" -> add("ign_ferry", "Bac ou liaison maritime (IGN)", INCOMPATIBLE)
                "escalier" -> if (travel == BIKE) add("ign_steps", "Escalier (IGN)", INCOMPATIBLE) else add("ign_steps", "Escalier (IGN)", null, positive = true)
                "sentier" -> when (travel) {
                    BIKE -> add("ign_trail_bike", "Sentier (IGN) : praticabilité à vélo non renseignée", INSUFFICIENT_DATA)
                    else -> {
                        add("ign_trail", "Sentier (IGN)", if (travel == RUN && mode.run == RunMode.ROAD) ATYPICAL_OR_DIFFICULT else null, positive = travel != RUN || mode.run != RunMode.ROAD)
                        add("ign_trail_grade", "Difficulté technique du sentier non renseignée par l'IGN", null)
                    }
                }
                "chemin", "route_empierree" -> if (travel == BIKE && mode.run == RunMode.ROAD) add("ign_unpaved_road_bike", "${label(n)} (IGN) : non revêtu pour un vélo de route", ATYPICAL_OR_DIFFICULT)
                    else add("ign_track", "${label(n)} (IGN)", if (travel == RUN && mode.run == RunMode.ROAD) ATYPICAL_OR_DIFFICULT else null, positive = true)
                "route_a_1_chaussee", "route_a_2_chaussees", "rond_point" -> {
                    add("ign_road", "${label(n)} (IGN)", null, positive = true)
                    if (travel != BIKE) add("ign_road_traffic", "Trafic et trottoir non renseignés", null)
                }
                "piste_cyclable" -> if (travel == BIKE) add("ign_cycleway", "Piste cyclable (IGN)", null, positive = true)
                    else add("ign_cycleway_foot", "Piste cyclable (IGN) : usage piéton non précisé", INSUFFICIENT_DATA)
                else -> add("ign_unknown_nature", "Nature « ${n.replace('_', ' ')} » non interprétée", INSUFFICIENT_DATA)
            }
        }

        // ── Type de voie (OSM).
        tags["highway"]?.let { h ->
            when (h) {
                "motorway", "motorway_link", "trunk", "trunk_link" -> add("osm_motorway", "Voie rapide (highway=$h)", INCOMPATIBLE)
                "via_ferrata" -> add("osm_via_ferrata", "Via ferrata : équipement et technique requis", INCOMPATIBLE)
                "steps" -> if (travel == BIKE) add("osm_steps", "Escalier (highway=steps)", INCOMPATIBLE) else add("osm_steps", "Escalier (highway=steps)", null, positive = true)
                "primary", "primary_link", "secondary", "secondary_link" -> when (travel) {
                    BIKE -> {
                        val lane = tags.keys.any { it.startsWith("cycleway") && tags[it] !in setOf("no", "none") }
                        add("osm_main_road", "Route principale (highway=$h)${if (lane) " avec aménagement cyclable" else ""}", null, positive = true)
                        val traffic = tags["estimated_traffic_class"]?.toIntOrNull()
                        if (!lane && traffic != null && traffic >= 5) add("osm_traffic", "Trafic estimé élevé (classe $traffic/7, estimation BRouter) sans aménagement cyclable", ATYPICAL_OR_DIFFICULT)
                    }
                    else -> when (tags["sidewalk"] ?: tags["sidewalk:both"]) {
                        "both", "left", "right", "yes", "separate" -> add("osm_main_road_sidewalk", "Route principale avec trottoir", null, positive = true)
                        "no", "none" -> add("osm_main_road_no_sidewalk", "Route principale sans trottoir (sidewalk=no)", ATYPICAL_OR_DIFFICULT)
                        else -> add("osm_main_road_unknown", "Route principale : trottoir non renseigné", INSUFFICIENT_DATA)
                    }
                }
                "tertiary", "tertiary_link", "unclassified", "residential", "living_street", "service", "road" ->
                    add("osm_road", "Route ou rue (highway=$h)", null, positive = true)
                "pedestrian", "footway" -> if (travel == BIKE && tags["bicycle"] !in setOf("yes", "designated", "permissive", "official"))
                    add("osm_footway_bike", "Voie piétonne : vélo non autorisé explicitement (highway=$h)", INSUFFICIENT_DATA)
                    else add("osm_footway", "Voie piétonne (highway=$h)", null, positive = true)
                "cycleway" -> if (travel == BIKE) add("osm_cycleway", "Piste cyclable (highway=cycleway)", null, positive = true)
                    else if (tags["foot"] in setOf("yes", "designated", "permissive")) add("osm_cycleway_foot", "Piste cyclable ouverte aux piétons", null, positive = true)
                    else add("osm_cycleway_foot_unknown", "Piste cyclable : usage piéton non précisé", INSUFFICIENT_DATA)
                "path", "track", "bridleway" -> {
                    if (travel == BIKE && h == "path" && tags["bicycle"] !in setOf("yes", "designated", "permissive", "official"))
                        add("osm_path_bike", "Sentier : vélo non autorisé explicitement (highway=path)", INSUFFICIENT_DATA)
                    else if (travel == RUN && mode.run == RunMode.ROAD) add("osm_path_road_run", "Chemin ou sentier pour une course sur route (highway=$h)", ATYPICAL_OR_DIFFICULT)
                    else if (travel == BIKE && mode.run == RunMode.ROAD && h != "track") add("osm_path_road_bike", "Sentier pour un vélo de route (highway=$h)", ATYPICAL_OR_DIFFICULT)
                    else add("osm_path", "Chemin ou sentier (highway=$h)", null, positive = true)
                    val tt = tags["tracktype"]
                    if (travel == BIKE && tt in setOf("grade3", "grade4", "grade5")) add("osm_tracktype", "Chemin peu stabilisé ($tt)", ATYPICAL_OR_DIFFICULT)
                }
                else -> add("osm_unknown_highway", "Type de voie « $h » non interprété", INSUFFICIENT_DATA)
            }
        }

        // ── Difficulté randonnée / alpinisme (OSM sac_scale), visibilité, VTT.
        tags["sac_scale"]?.let { s ->
            when (s) {
                "hiking" -> add("sac_t1", "Randonnée facile (T1)", null)
                "mountain_hiking" -> add("sac_t2", "Randonnée de montagne (T2)", if (travel == BIKE || (travel == RUN && mode.run != RunMode.TRAIL)) ATYPICAL_OR_DIFFICULT else null)
                "demanding_mountain_hiking" -> add("sac_t3", "Randonnée de montagne exigeante (T3)", if (travel == BIKE) INCOMPATIBLE else ATYPICAL_OR_DIFFICULT)
                "alpine_hiking" -> add("sac_t4", "Randonnée alpine (T4) : passages avec les mains", if (travel == WALK) ATYPICAL_OR_DIFFICULT else INCOMPATIBLE)
                "demanding_alpine_hiking", "difficult_alpine_hiking" -> add("sac_t56", "Itinéraire alpin (${if (s.startsWith("demanding")) "T5" else "T6"}) : relève de l'alpinisme", INCOMPATIBLE)
                else -> add("sac_unknown", "Échelle de randonnée « $s » non interprétée", INSUFFICIENT_DATA)
            }
        }
        tags["trail_visibility"]?.let { v ->
            if (v in setOf("bad", "horrible", "no")) add("trail_visibility", "Tracé peu visible sur le terrain (trail_visibility=$v)", ATYPICAL_OR_DIFFICULT)
        }
        if (travel == BIKE) tags["mtb:scale"]?.toIntOrNull()?.let { s ->
            when {
                s >= 3 -> add("mtb_hard", "Difficulté VTT $s/6", INCOMPATIBLE)
                s == 2 -> add("mtb_medium", "Difficulté VTT 2/6", ATYPICAL_OR_DIFFICULT)
            }
        }

        // ── Revêtement, état, gué, barrière.
        val surface = tags["surface"]
        if (surface in setOf("sand", "mud")) add("surface_soft", "Sol meuble ($surface)", ATYPICAL_OR_DIFFICULT)
        if (travel == BIKE && mode.run == RunMode.ROAD && surface in setOf("gravel", "dirt", "ground", "grass", "earth", "unpaved", "pebblestone", "compacted", "fine_gravel"))
            add("surface_unpaved_road_bike", "Non revêtu pour un vélo de route ($surface)", ATYPICAL_OR_DIFFICULT)
        when (tags["smoothness"]) {
            "impassable" -> add("smoothness_impassable", "État de surface : impraticable", INCOMPATIBLE)
            "very_bad", "horrible", "very_horrible" -> add("smoothness_bad", "État de surface très dégradé (${tags["smoothness"]})", ATYPICAL_OR_DIFFICULT)
            "bad" -> if (travel == BIKE) add("smoothness_bad_bike", "État de surface dégradé (bad)", if (mode.run == RunMode.ROAD) ATYPICAL_OR_DIFFICULT else null)
        }
        if ((tags["ford"] ?: tags["node:ford"]) in setOf("yes", "stepping_stones")) add("ford", "Gué : impraticable en crue", ATYPICAL_OR_DIFFICULT)
        (tags["node:barrier"] ?: tags["barrier"])?.let { b ->
            when (b) {
                "stile", "turnstile", "kissing_gate" -> add("barrier_$b", "Passage étroit ($b)", if (travel == BIKE) ATYPICAL_OR_DIFFICULT else null)
                "gate", "lift_gate", "swing_gate", "bollard", "cycle_barrier" -> add("barrier_gate", "Barrière ou portail ($b) : ouverture non garantie", null)
                "fence", "wall", "chain", "block" -> add("barrier_closed", "Obstacle signalé sur le passage (barrier=$b)", INSUFFICIENT_DATA)
            }
        }
        if (tags["position_par_rapport_au_sol"]?.let { it.toIntOrNull() ?: 0 } ?.let { it != 0 } == true) add("ign_level", "Ouvrage (pont ou tunnel, IGN)", null)
        return r
    }

    /**
     * Pente : seuils par mode (en %, sur des fenêtres d'au moins 100 m d'altitudes lissées). Le relief
     * vient d'un modèle numérique (BRouter/SRTM, profil IGN échantillonné) : une pente seule rend au
     * plus « atypique ou difficile », jamais « incompatible » — elle est à confirmer sur le terrain.
     */
    fun slope(stats: SlopeStats, mode: SafetyMode): List<Reason> {
        val g = stats.maxGradePct
        val hard = hardGradePct(mode)
        val text = "Pente maximale ≈ %.0f %% sur au moins 100 m (modèle de relief, à confirmer)".format(java.util.Locale.ROOT, g)
        return if (g >= hard) listOf(Reason("slope_steep", "$text : très raide ${mode.forFr}", EvidenceSource.ELEVATION, ATYPICAL_OR_DIFFICULT))
        else listOf(Reason("slope_ok", text, EvidenceSource.ELEVATION, null))
    }

    /** Pente « très raide » pour ce mode (%, fenêtre d'au moins 100 m). */
    fun hardGradePct(mode: SafetyMode): Double = when (mode.travel) {
        TravelMode.WALK -> 35.0
        TravelMode.RUN -> 25.0
        TravelMode.BIKE -> if (mode.run == RunMode.ROAD) 12.0 else 15.0
    }

    private fun label(n: String) = when (n) {
        "chemin" -> "Chemin"
        "route_empierree" -> "Route empierrée"
        "route_a_1_chaussee" -> "Route à 1 chaussée"
        "route_a_2_chaussees" -> "Route à 2 chaussées"
        "rond_point" -> "Rond-point"
        else -> n.replace('_', ' ').replaceFirstChar { it.uppercase() }
    }
}
