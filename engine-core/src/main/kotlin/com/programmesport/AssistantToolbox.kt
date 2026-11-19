package com.programmesport

import kotlinx.serialization.json.*

/**
 * D-25 (lot IA-2) — les « connecteurs » de l'application, offerts à l'IA en ligne comme outils.
 *
 * L'IA de Programme Sport n'est pas branchée sur une messagerie ou un agenda : elle l'est sur le journal, la Santé,
 * les objectifs et programmes, le moteur sportif, la carte et Le Chemin. Chaque outil passe par le code de confiance :
 *  · lecture et calcul : [CapabilityCatalog] (contrats, consentements, provenance), le moteur, les données filtrées ;
 *  · écriture : JAMAIS exécutée par l'IA. Un outil « preparer_… » rend une carte à valider par la personne (P4) ;
 *  · appelant [CapabilityCaller.COPILOT] : les protections contre une action que la personne n'a pas demandée restent actives.
 * Les résultats des outils deviennent des faits citables (garde-fou de réponse) et leurs cartes s'affichent sous la réponse.
 */
data class ToolSpec(val name: String, val description: String, val parameters: JsonObject)

/** Un outil fourni par l'application (réseau, archive Santé…) : le moteur n'en connaît que le contrat. */
interface ExternalTool {
    val spec: ToolSpec
    /** Declare automatic private inputs before the trusted handler opens or computes them. */
    fun requiresHealthAccess(arguments: JsonObject): Boolean = false
    suspend fun run(arguments: JsonObject): ToolOutput
}

data class ToolOutput(val text: String, val actions: List<AssistantAction> = emptyList(), val navigation: AssistantNavigation? = null,
    /** Itinéraires à montrer en cartes dans le fil ; jamais transmis au modèle. */
    val routes: List<RouteProposal> = emptyList())

class AssistantToolbox(
    private val context: CapabilityContext,
    private val external: List<ExternalTool> = emptyList(),
) {
    private val world by lazy {AssistantModelPrivacy.modelWorld(context.world)}
    private val collectedActions = mutableListOf<AssistantAction>()
    private val collectedRoutes = mutableListOf<RouteProposal>()
    /** Les itinéraires calculés par les outils pendant ce tour, dans l'ordre (dédoublonnés par id). */
    val routes: List<RouteProposal> get() = collectedRoutes.distinctBy { it.id }
    private val transcript = mutableListOf<String>()
    private val canonicalNarration = mutableListOf<String>()
    private var healthReadPublished = false
    /** Health findings stay verbatim, like AssistantHealthAnswer; other real tool results remain visible. */
    val healthNarration: String? get() = canonicalNarration.takeIf {healthReadPublished}?.joinToString("\n\n")
    var navigation: AssistantNavigation? = null
        private set

    /** Les cartes proposées par les outils, à afficher sous la réponse (dédoublonnées). */
    val actions: List<AssistantAction> get() = collectedActions.distinctBy { it.kind to it.target }
    /** Ce que les outils ont rendu, pour « Voir pourquoi » et pour le garde-fou (faits citables). */
    val results: List<String> get() = transcript.toList()

    val specs: List<ToolSpec> by lazy { ENGINE_SPECS + external.map { it.spec } }

    suspend fun execute(name: String, argumentsJson: String): String = execute(name, argumentsJson) {}

    /** The transport supplies its current turn/access check; engine-core has no coroutine runtime. */
    suspend fun execute(name: String, argumentsJson: String, ensureCurrent: () -> Unit): String {
        ensureCurrent()
        val args = runCatching { Json.parseToJsonElement(argumentsJson.ifBlank { "{}" }).jsonObject }.getOrElse { JsonObject(emptyMap()) }
        val healthRead = external.firstOrNull {it.spec.name == name}?.requiresHealthAccess(args) == true
        val computed = runCatching { run(name, args) }.getOrElse {
            if (it is kotlin.coroutines.cancellation.CancellationException || ScreenFailures.fatal(it)) throw it
            // Exceptions can contain credentials, personal values or private paths. They are
            // not model grounding and must never become a tool result sent to a provider.
            ToolOutput("L'outil $name n'a pas pu terminer. Aucun résultat n'est disponible.")
        }
        val bounded = if(healthRead && computed.text.length + (if(computed.text.trimStart().startsWith("Santé —")) 0 else "Santé — ".length)>MAX_RESULT_CHARACTERS)
            ToolOutput("Santé — cette lecture est trop volumineuse pour être transmise intégralement. Aucun extrait ni chiffre partiel n’est publié ; choisis une période plus courte ou une famille précise dans Santé.") else computed
        val output = if (!world.settings.assistantHealthAccess && AssistantModelPrivacy.containsHealthFacts(bounded.text))
            ToolOutput("Ce résultat utilise des faits de santé privés. Il reste dans l'application ; aucun détail n'est transmis au modèle.")
            else bounded
        ensureCurrent()
        val body = output.text.take(MAX_RESULT_CHARACTERS)
        val text = if(healthRead && !body.trimStart().startsWith("Santé —")) "Santé — $body" else body
        // Des outils indépendants d'un même round peuvent finir en même temps : la publication reste atomique.
        synchronized(this) {
            collectedActions += output.actions
            collectedRoutes += output.routes
            output.navigation?.let { navigation = it }
            canonicalNarration += text
            if(healthRead) healthReadPublished = true
            transcript += "Outil $name — $text"
        }
        return text
    }

    /**
     * Les appels d'un même round qui peuvent tourner ensemble : des outils différents, sans deux outils qui pilotent le
     * planificateur d'Explorer ni deux lectures Santé. Sinon l'ordre reste séquentiel.
     */
    fun parallelizable(names: List<String>): Boolean = names.size > 1 && names.distinct().size == names.size &&
        names.count { it in PLANNER_TOOLS } <= 1 && names.none { n -> external.firstOrNull { it.spec.name == n } == null } &&
        names.none { it.startsWith("lire_sante") }

    private fun str(a: JsonObject, k: String) = (a[k] as? JsonPrimitive)?.contentOrNull?.trim()?.takeIf { it.isNotEmpty() }

    private suspend fun run(name: String, a: JsonObject): ToolOutput {
        val positive = AssistantRequestModes.instructions(context.userText)
        if (!world.settings.assistantHealthAccess && external.firstOrNull { it.spec.name == name }?.requiresHealthAccess(a) == true)
            return ToolOutput("L'accès Santé du modèle est désactivé. Ce calcul privé reste disponible dans l'application.")
        if (!AssistantModelPrivacy.toolAllowed(name, context.world))
            return ToolOutput("Cette préparation utilise des contraintes de santé privées. Demande-la dans l'application : le calcul local les respecte sans les transmettre au modèle.")
        // La garde vise les propositions d'écriture du moteur ; un connecteur de l'application (preparer_trek, preparer_sortie)
        // ne fait que calculer et lire : une question (« tu peux me préparer un trek ? ») doit l'atteindre.
        if (name.startsWith("preparer_") && positive == null && external.none { it.spec.name == name })
            return ToolOutput("Cette demande est une question, une négation ou une condition non évaluée. Les lectures restent disponibles ; aucune modification n’est préparée.")
        fun capability(request: CapabilityRequest): ToolOutput {
            val r = CapabilityCatalog.execute(request, context.copy(world=world,
                userText = if (name.startsWith("preparer_")) positive ?: context.userText else context.userText))
            val body = if (r.succeeded) r.message + (r.provenance?.let { "\n(Source : ${it.engine})" } ?: "") else "Refusé : ${r.message}"
            return ToolOutput(body, r.actions, (r.value as? CapabilityValue.Destination)?.navigation)
        }
        return when (name) {
            "lire_objectifs" -> ToolOutput(capability(CapabilityRequest.Goals).text + "\nIdentifiants : " +
                world.goals.joinToString("; ") { "${it.name} = ${it.id} (${it.status.name.lowercase()}${it.deadline?.let { d -> ", échéance ${day(d)}" } ?: ""})" }.ifEmpty { "aucun" })
            "lire_programmes" -> ToolOutput(capability(CapabilityRequest.Programs).text + "\nIdentifiants : " +
                world.programs.joinToString("; ") { "${it.title} = ${it.id}" }.ifEmpty { "aucun" })
            "lire_semaine" -> capability(CapabilityRequest.WeekReview)
            "chercher_journal" -> capability(CapabilityRequest.History(str(a, "question") ?: return ToolOutput("Précise ce qu'il faut chercher.")))
            "calculer_allure" -> {
                val q = str(a, "question") ?: return ToolOutput("Donne deux grandeurs : distance, durée ou allure.")
                // L'IA écrit souvent la seule grandeur (« 10 km en 40 min ») : on pose la question que le moteur comprend.
                capability(CapabilityRequest.Calculate(if (PaceQuestions.resolve(q) != null) q else "Quelle allure pour $q ?"))
            }
            "ouvrir_ecran" -> capability(CapabilityRequest.Navigate(str(a, "destination") ?: return ToolOutput("Destination manquante."), str(a, "id")))
            "lister_activites" -> ToolOutput(activities(str(a, "jours")?.toIntOrNull()?.coerceIn(1, 3660) ?: 30))
            "lire_parcours" -> ToolOutput(world.routes.take(20).joinToString("\n") { r ->
                "${r.name} = ${r.id} · ${"%.1f".format(java.util.Locale.FRANCE, r.distanceM / 1000)} km" +
                    (r.ascentM?.let { " · D+ ${it.toInt()} m" } ?: "") + (r.trailShare?.let { " · sentier ${(it * 100).toInt()} %" } ?: "") + " · ${r.mode.name.lowercase()}"
            }.ifEmpty { "Aucun parcours enregistré." })
            "preparer_seance" -> {
                val ask = str(a, "demande") ?: return ToolOutput("Décris la séance voulue (discipline, durée, matériel).")
                val plan = AssistantOnDemand.plan(if (Regex("(?i)\\b(séance|seance|fais|prépare|prepare)\\b").containsMatchIn(ask)) ask else "Prépare-moi une séance : $ask",
                    world, context.previous) ?: return ToolOutput("Je n'ai pas pu préparer de séance avec cette demande ; précise la discipline et la durée.")
                ToolOutput((plan.facts + plan.fallback).joinToString("\n") + "\nRien n'est enregistré : la personne ouvre la carte pour préparer la séance.", plan.actions)
            }
            "preparer_pause_objectif" -> capability(CapabilityRequest.PauseGoal(str(a, "id") ?: return ToolOutput("Identifiant d'objectif manquant (voir lire_objectifs).")))
            "preparer_objectif_atteint" -> capability(CapabilityRequest.CompleteGoal(str(a, "id") ?: return ToolOutput("Identifiant d'objectif manquant.")))
            "preparer_report_echeance" -> {
                val date = str(a, "date")?.let { runCatching { java.time.LocalDate.parse(it) }.getOrNull() } ?: return ToolOutput("Date attendue au format AAAA-MM-JJ.")
                capability(CapabilityRequest.ExtendGoalDeadline(str(a, "id") ?: return ToolOutput("Identifiant d'objectif manquant."),
                    date.atTime(12, 0).atZone(world.zone).toInstant().toEpochMilli()))
            }
            "preparer_annulation_activite" -> capability(CapabilityRequest.CancelPlannedActivity(str(a, "id") ?: return ToolOutput("Identifiant d'activité manquant.")))
            "preparer_semaine" -> capability(CapabilityRequest.AdoptWeek)
            "comprendre_ambition" -> ToolOutput(ambition(str(a, "phrase") ?: return ToolOutput("Donne la phrase de l'ambition.")))
            "lire_fiche_terrain" -> {
                val subject = str(a, "sujet") ?: return ToolOutput("Donne le sujet (eau, feu, orientation, orage, froid, chaleur, bivouac, tiques, ampoules, urgence).")
                val found = FieldGuides.search(subject)
                if (found.isEmpty()) ToolOutput("Aucune fiche terrain sur « ${subject.take(60)} ». Fiches disponibles : " + FieldGuides.all.joinToString(", ") { it.titleFr } + ".")
                else ToolOutput(FieldGuides.textFr(found.first()) + if (found.size > 1) "\nAutres fiches proches : " + found.drop(1).joinToString(", ") { it.titleFr } + "." else "")
            }
            else -> external.firstOrNull { it.spec.name == name }?.run(a) ?: ToolOutput("Outil inconnu : $name.")
        }
    }

    private fun day(ms: Long) = java.time.Instant.ofEpochMilli(ms).atZone(world.zone).toLocalDate().toString()

    /** Les activités réalisées : séance par séance, jamais un cumul présenté comme une séance (retour des bêtas, §3.6). */
    private fun activities(days: Int): String {
        val from = world.now - days * 86_400_000L
        val rows = world.activities.filter { it.at >= from && ActivityFacts.isObserved(it) }.sortedByDescending { it.at }
        if (rows.isEmpty()) return "Aucune activité réalisée enregistrée sur les $days derniers jours."
        val lines = rows.take(40).map { act ->
            listOfNotNull(day(act.at), act.sport, act.distanceM?.let { "%.1f km".format(java.util.Locale.FRANCE, it / 1000) },
                act.duration?.let { "${it / 60} min" }, "id ${act.id}").joinToString(" · ")
        }
        val total = rows.sumOf { it.distanceM ?: 0.0 } / 1000
        return "Activités réalisées (une ligne = une séance), ${rows.size} sur $days jours" + (if (rows.size > 40) ", 40 plus récentes affichées" else "") + " :\n" +
            lines.joinToString("\n") + "\nCumul de distance sur la période (ce n'est pas une séance) : ${"%.1f".format(java.util.Locale.FRANCE, total)} km."
    }

    private fun ambition(phrase: String): String {
        val s = com.programmesport.chemin.AmbitionUnderstanding.understand(phrase)
        val q = s.qualification
        if (!q.proceeds) return "Garde du Chemin : ${q.disposition.name} (${q.category}) — ${q.reasonFr}"
        return buildString {
            appendLine("Analyse expérimentale, non qualifiée : aucune autorisation de sécurité, de prescription ou d’action.")
            appendLine("Ambition analysée (Le Chemin, C2) : issue ${s.outcome}, archétypes ${s.archetypes.ifEmpty { listOf("non reconnu") }.joinToString()}, disciplines ${s.disciplines.joinToString()}.")
            appendLine("Capacités à développer : ${s.capacities.joinToString()}.")
            s.target?.let { appendLine("Cible dite : ${it.raw}.") }; s.horizon?.let { appendLine("Échéance dite : ${it.text}.") }
            if (q.disposition == com.programmesport.chemin.Qualification.Disposition.ACCOMPANIED) appendLine("Plafond « Accompagné » : ${q.reasonFr}")
            append("À préciser : ${s.ambiguitiesFr.joinToString(" ")}")
        }
    }

    companion object {
        const val MAX_RESULT_CHARACTERS = 4000
        const val MAX_ROUNDS = 4
        /** Les outils qui pilotent l'état partagé du planificateur d'Explorer : jamais deux à la fois. */
        val PLANNER_TOOLS = setOf("calculer_itineraire", "preparer_sortie", "commenter_sortie")

        private fun obj(vararg props: Pair<String, JsonObject>, required: List<String> = emptyList()) = buildJsonObject {
            put("type", "object")
            put("properties", buildJsonObject { props.forEach { (k, v) -> put(k, v) } })
            put("required", buildJsonArray { required.forEach { add(it) } })
        }
        private fun string(description: String, enum: List<String>? = null) = buildJsonObject {
            put("type", "string"); put("description", description)
            enum?.let { e -> put("enum", buildJsonArray { e.forEach { add(it) } }) }
        }
        private val DESTINATIONS = listOf("coach","progress","body","profile","programs","goal-projects","tests","routes","goal","program","exercise","session","activity","route","test","timeline","planning","pain-form","assistant-settings")

        val ENGINE_SPECS = listOf(
            ToolSpec("lire_objectifs", "Liste les objectifs de la personne avec leur état, leur échéance et leur identifiant.", obj()),
            ToolSpec("lire_programmes", "Liste les programmes de la personne avec leur identifiant.", obj()),
            ToolSpec("lire_semaine", "Bilan de la semaine en cours : faits, inconnus, propositions du moteur.", obj()),
            ToolSpec("lister_activites", "Liste les activités réellement réalisées, une ligne par séance (date, sport, distance, durée), sur une période.",
                obj("jours" to string("Nombre de jours en arrière, par défaut 30."))),
            ToolSpec("chercher_journal", "Cherche dans le journal : douleurs, course, musculation, mesures, tests, séances, sur une période passée. Lecture seule.",
                obj("question" to string("Ce qu'il faut chercher, en français."), required = listOf("question"))),
            ToolSpec("calculer_allure", "Calcul exact du moteur entre distance, durée et allure (ex. « 10 km en 45 min »).",
                obj("question" to string("Deux grandeurs parmi distance, durée, allure."), required = listOf("question"))),
            ToolSpec("lire_parcours", "Liste les parcours enregistrés sur la carte (Outdoor) : nom, distance, dénivelé, part de sentier, identifiant.", obj()),
            ToolSpec("preparer_seance", "Prépare une séance à la demande avec le moteur sportif (discipline, durée, matériel). Rend une carte que la personne ouvre ; rien n'est enregistré.",
                obj("demande" to string("La séance voulue, en mots, par ex. « renforcement 45 min sans matériel »."), required = listOf("demande"))),
            ToolSpec("ouvrir_ecran", "Ouvre un écran de l'application ou un élément précis (objectif, activité, parcours…).",
                obj("destination" to string("L'écran.", DESTINATIONS), "id" to string("Identifiant de l'élément si la destination en demande un."), required = listOf("destination"))),
            ToolSpec("preparer_pause_objectif", "Prépare la mise en pause d'un objectif, à valider par la personne. Seulement si elle le demande.",
                obj("id" to string("Identifiant de l'objectif."), required = listOf("id"))),
            ToolSpec("preparer_objectif_atteint", "Prépare le passage d'un objectif à « atteint », à valider. Seulement si elle le demande.",
                obj("id" to string("Identifiant de l'objectif."), required = listOf("id"))),
            ToolSpec("preparer_report_echeance", "Prépare le report de l'échéance d'un objectif, à valider. Seulement si elle le demande.",
                obj("id" to string("Identifiant de l'objectif."), "date" to string("Nouvelle échéance AAAA-MM-JJ."), required = listOf("id", "date"))),
            ToolSpec("preparer_annulation_activite", "Prépare l'annulation d'une activité prévue, à valider. Seulement si elle le demande.",
                obj("id" to string("Identifiant de l'activité prévue."), required = listOf("id"))),
            ToolSpec("preparer_semaine", "Prépare la semaine proposée par le moteur, à valider. Seulement si elle le demande explicitement.", obj()),
            ToolSpec("lire_fiche_terrain", "Fiches terrain vérifiées de l'application (eau buvable, feu, orientation, orage, froid, chaleur, bivouac, tiques, ampoules, alerter les secours). " +
                "Sur ces sujets de sécurité, lis la fiche et appuie-toi dessus plutôt que sur ta mémoire ; dis que la fiche est dans Fiches terrain, consultable hors ligne.",
                obj("sujet" to string("Le sujet ou la question, en français."), required = listOf("sujet"))),
            ToolSpec("comprendre_ambition", "Analyse expérimentale du Chemin, non qualifiée pour autoriser une prescription ou une action. Ne constitue jamais un avis de sécurité.",
                obj("phrase" to string("L'ambition telle que dite."), required = listOf("phrase"))),
        )
    }
}
