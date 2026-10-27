package com.programmesport

/**
 * Chaîne d'une intention sportive jusqu'au choix d'Atlas.
 *
 * Projection par [AtlasChoice.project], recherche déléguée au service déjà en place,
 * lecture par [AtlasChoice.assess]. Aucune sonde n'est ouverte ici. Une réponse dont
 * l'identifiant n'est plus celui de la demande en cours ne remplace pas la publication.
 *
 * Pas d'écran, pas de seconde carte, pas d'écriture de journal.
 */
object AtlasRun {
    enum class Phase { SEARCHING, PUBLISHED, REFUSED, INCOMPLETE, CANCELLED, SUPERSEDED }

    data class Reply(
        val routes: List<RunningRoute> = emptyList(),
        val probesOpened: Int = 0,
        val providerAvailable: Boolean = true,
        val cancelled: Boolean = false,
        val interrupted: Boolean = false,
        val undecodable: Boolean = false,
        /** Vrai tant que d'autres géométries peuvent encore arriver. Ce n'est pas un résultat final. */
        val partial: Boolean = false,
        val stop: RouteVariantSearch.Stop? = null,
        val discarded: List<String> = emptyList(),
        val noticeFr: String? = null,
    ) {
        companion object {
            fun failed(error: Throwable, routes: List<RunningRoute> = emptyList()): Reply {
                val down = error is java.io.IOException
                return Reply(
                    routes = routes,
                    providerAvailable = !down,
                    interrupted = true,
                    undecodable = !down,
                    stop = RouteVariantSearch.Stop.INTERRUPTED,
                    noticeFr = error.message?.take(220),
                )
            }
        }
    }

    /**
     * Lecture pour le Copilote. Chaque phrase reprend un champ déjà calculé.
     * Aucun chiffre n'est estimé ici en plus du rapport.
     */
    data class Copilot(
        val routeIds: List<String>,
        val asked: List<AtlasChoice.Code>,
        val satisfied: List<Pair<String, List<AtlasChoice.Code>>>,
        val missed: List<Pair<String, List<AtlasChoice.Code>>>,
        val unknown: List<Pair<String, List<AtlasChoice.Code>>>,
        val refusals: List<String>,
        val causes: List<String>,
        val differences: List<String>,
        val estimates: List<String>,
        val history: List<String>,
        val provenance: List<String>,
        val chosenId: String?,
        val decision: AtlasChoice.Decision,
        val finished: Boolean,
        val climbsFr: String,
        val refusedFr: String,
        val historyFr: String,
    )

    data class Publication(
        val id: Long,
        val phase: Phase,
        val intention: AtlasChoice.Intention,
        val projection: AtlasChoice.Projection,
        val report: AtlasChoice.Report?,
        val experience: AtlasChoice.Experience?,
        val copilot: Copilot?,
        val routes: List<RunningRoute>,
        /** Identifiant retenu seulement quand la recherche est terminée et qu'un seul choix existe. */
        val selectedId: String?,
        val finished: Boolean,
        val stop: RouteVariantSearch.Stop?,
        val stopFr: String?,
        val probesOpened: Int,
        val geometryOrigin: AtlasChoice.GeometryOrigin,
        val elevationPhrase: String?,
        val noticeFr: String?,
        val superseded: Boolean,
        val writesJournal: Boolean,
        val geometryInvented: Boolean,
        /** Octets retenus par le tas après la lecture. Ce n'est pas un profil d'allocations, ni un S21+. */
        val retainedBytes: Long?,
        val hostNoteFr: String,
    ) {
        init {
            require(!writesJournal)
            require(!geometryInvented)
            require(selectedId == null || finished)
        }
    }

    data class Receipt(val accepted: Boolean, val publication: Publication, val reasonFr: String?)

    class Desk(val memory: AtlasChoice.Memory = AtlasChoice.Memory()) {
        private val lock = Any()
        private var sequence = 0L
        private var live: Live? = null
        private var current: Publication? = null

        fun current(): Publication? = synchronized(lock) { current }

        fun open(
            intention: AtlasChoice.Intention,
            geometryOrigin: AtlasChoice.GeometryOrigin,
            elevationSource: String?,
        ): Publication = synchronized(lock) {
            live?.let { if (!it.closed) it.closed = true }
            val id = ++sequence
            val projection = AtlasChoice.project(intention)
            val row = Live(id, intention, geometryOrigin, elevationSource?.trim()?.takeIf { it.isNotEmpty() }, emptyList(), closed = false)
            if (!projection.searchable || projection.request == null) {
                row.closed = true
                val report = AtlasChoice.assess(intention, emptyList(), AtlasChoice.SearchFacts(), memory)
                val publication = assemble(
                    row, projection, report, Reply(stop = RouteVariantSearch.Stop.NO_PLAN), finishedOverride = true,
                )
                live = row
                current = publication
                return publication
            }
            val publication = Publication(
                id = id,
                phase = Phase.SEARCHING,
                intention = intention,
                projection = projection,
                report = null,
                experience = null,
                copilot = null,
                routes = emptyList(),
                selectedId = null,
                finished = false,
                stop = null,
                stopFr = null,
                probesOpened = 0,
                geometryOrigin = geometryOrigin,
                elevationPhrase = row.elevation,
                noticeFr = "Recherche en cours. Aucun itinéraire n'est encore choisi.",
                superseded = false,
                writesJournal = false,
                geometryInvented = false,
                retainedBytes = null,
                hostNoteFr = HOST_NOTE,
            )
            live = row
            current = publication
            publication
        }

        fun receive(id: Long, reply: Reply): Receipt = synchronized(lock) {
            val row = live
            val existing = current
            if (row == null || existing == null) {
                error("Aucune demande ouverte.")
            }
            if (row.id != id || row.closed) {
                return Receipt(false, existing, "Réponse de la demande $id écartée : une demande plus récente, ou déjà close, est en cours (${row.id}).")
            }
            row.routes = reply.routes
            if (!reply.partial) row.closed = true
            val facts = factsOf(reply)
            val report = AtlasChoice.assess(row.intention, offersOf(reply.routes, row.geometryOrigin, row.elevation), facts, memory)
            val publication = assemble(row, report.projection, report, reply, finishedOverride = null)
            current = publication
            Receipt(true, publication, null)
        }

        /** Annule la demande encore ouverte. Une réponse ultérieure du même identifiant est écartée. */
        fun cancel(id: Long): Publication? = synchronized(lock) {
            val row = live ?: return current
            if (row.id != id || row.closed) return current
            row.closed = true
            val reply = Reply(
                routes = row.routes,
                cancelled = true,
                stop = RouteVariantSearch.Stop.CANCELLED,
                noticeFr = "Recherche arrêtée.",
            )
            val report = AtlasChoice.assess(row.intention, offersOf(row.routes, row.geometryOrigin, row.elevation), factsOf(reply), memory)
            val publication = assemble(row, report.projection, report, reply, finishedOverride = null)
            current = publication
            publication
        }

        /** La demande n'est plus celle qu'Atlas publie. Une réponse tardive reste écartée. */
        fun abandon(id: Long): Publication? = synchronized(lock) {
            val row = live ?: return current
            if (row.id != id) return current
            row.closed = true
            val previous = current ?: return null
            if (previous.superseded) return previous
            val publication = previous.copy(
                phase = Phase.SUPERSEDED,
                finished = false,
                selectedId = null,
                superseded = true,
                noticeFr = "Cette recherche a été remplacée.",
            )
            current = publication
            publication
        }

        /**
         * Une seule recherche. Non appelée si la projection ne peut pas former de requête.
         * L'implémentation est [RouteService] ou une fixture. Elle ne doit pas ouvrir de sonde supplémentaire.
         */
        fun pursue(
            intention: AtlasChoice.Intention,
            geometryOrigin: AtlasChoice.GeometryOrigin,
            elevationSource: String?,
            search: (RouteRequest) -> Reply,
        ): Publication {
            val opened = open(intention, geometryOrigin, elevationSource)
            val request = opened.projection.request
            if (!opened.projection.searchable || request == null) return opened
            val reply = try {
                search(request)
            } catch (error: Exception) {
                Reply.failed(error, current()?.routes.orEmpty())
            }
            return receive(opened.id, reply).publication
        }
    }

    /** Phrase de relief déjà écrite par un fournisseur, ou la mention fournie telle quelle. Un fichier n'établit rien. */
    fun reliefPhrase(route: RunningRoute, supplied: String?): String? {
        val clean = supplied?.trim()?.takeIf { it.isNotEmpty() }
        if (clean != null && AtlasProvenance.establishes(clean)) return clean
        if (route.notes.any { it == IgnRelief.PROFILE_NOTE_FR }) return IgnRelief.SOURCE_FR
        return clean
    }

    fun offersOf(
        routes: List<RunningRoute>,
        geometryOrigin: AtlasChoice.GeometryOrigin,
        elevationSource: String?,
    ): List<AtlasChoice.Offer> {
        val seen = HashSet<String>()
        return routes.mapIndexed { index, route ->
            var id = route.id
            if (!seen.add(id)) id = "$id#$index"
            AtlasChoice.Offer(
                id = id,
                label = route.name.ifBlank { id },
                route = if (id == route.id) route else route.copy(id = id),
                elevationSource = reliefPhrase(route, elevationSource),
                geometryOrigin = geometryOrigin,
            )
        }
    }

    private data class Live(
        val id: Long,
        val intention: AtlasChoice.Intention,
        val geometryOrigin: AtlasChoice.GeometryOrigin,
        val elevation: String?,
        var routes: List<RunningRoute>,
        var closed: Boolean,
    )

    private fun factsOf(reply: Reply) = AtlasChoice.SearchFacts(
        providerAvailable = reply.providerAvailable,
        cancelled = reply.cancelled || reply.stop == RouteVariantSearch.Stop.CANCELLED,
        interrupted = reply.interrupted || reply.stop == RouteVariantSearch.Stop.INTERRUPTED ||
            reply.stop == RouteVariantSearch.Stop.BUDGET ||
            reply.stop == RouteVariantSearch.Stop.UNSUPPORTED_CONSTRAINT,
        variantStop = reply.stop,
        discarded = reply.discarded,
    )

    private fun aborted(reply: Reply) = reply.cancelled || reply.interrupted || reply.undecodable ||
        reply.stop == RouteVariantSearch.Stop.CANCELLED ||
        reply.stop == RouteVariantSearch.Stop.INTERRUPTED ||
        reply.stop == RouteVariantSearch.Stop.BUDGET ||
        reply.stop == RouteVariantSearch.Stop.UNSUPPORTED_CONSTRAINT

    private fun assemble(
        row: Live,
        projection: AtlasChoice.Projection,
        report: AtlasChoice.Report,
        reply: Reply,
        finishedOverride: Boolean?,
    ): Publication {
        val finished = finishedOverride ?: (!reply.partial && !aborted(reply) && report.decision != AtlasChoice.Decision.INCOMPLETE)
        val phase = when {
            reply.partial -> Phase.SEARCHING
            reply.cancelled || reply.stop == RouteVariantSearch.Stop.CANCELLED -> Phase.CANCELLED
            !finished || report.decision == AtlasChoice.Decision.INCOMPLETE -> Phase.INCOMPLETE
            report.decision == AtlasChoice.Decision.REFUSED -> Phase.REFUSED
            else -> Phase.PUBLISHED
        }
        val experience = AtlasChoice.experience(report)
        val selected = if (finished && report.decision == AtlasChoice.Decision.CHOSEN) report.chosenId else null
        val runtime = Runtime.getRuntime()
        return Publication(
            id = row.id,
            phase = phase,
            intention = row.intention,
            projection = projection,
            report = report,
            experience = experience,
            copilot = copilot(report, experience, finished),
            routes = reply.routes,
            selectedId = selected,
            finished = finished,
            stop = reply.stop,
            stopFr = stopText(reply),
            probesOpened = reply.probesOpened,
            geometryOrigin = row.geometryOrigin,
            elevationPhrase = row.elevation,
            noticeFr = reply.noticeFr,
            superseded = false,
            writesJournal = false,
            geometryInvented = false,
            retainedBytes = runtime.totalMemory() - runtime.freeMemory(),
            hostNoteFr = HOST_NOTE,
        )
    }

    private fun stopText(reply: Reply): String? {
        val stop = reply.stop ?: return reply.noticeFr
        val name = when (stop) {
            RouteVariantSearch.Stop.COMPLETE -> "Recherche terminée."
            RouteVariantSearch.Stop.CANCELLED -> "Recherche annulée."
            RouteVariantSearch.Stop.BUDGET -> "Budget de recherche atteint."
            RouteVariantSearch.Stop.INTERRUPTED -> "Recherche interrompue."
            RouteVariantSearch.Stop.UNSUPPORTED_CONSTRAINT -> "Contrainte non prise en charge."
            RouteVariantSearch.Stop.NO_PLAN -> "Aucune demande fournisseur."
        }
        return listOfNotNull(name, reply.noticeFr).joinToString(" ")
    }

    private fun copilot(report: AtlasChoice.Report, experience: AtlasChoice.Experience, finished: Boolean): Copilot {
        val asked = report.options.flatMap { it.criteria.filter { criterion -> criterion.asked }.map { it.code } }.distinct()
        val history = report.options.map { option ->
            val h = option.history
            "${option.id} : ${h.accepted} retenue(s) sur ${h.examined}, dates ${h.dates.ifEmpty { listOf("sans date") }.joinToString(", ")}, capacité stable ${h.stableCapacity}. ${h.limits.joinToString(" ")}"
        }
        val preface = if (finished) "" else "La recherche n'est pas terminée. Ce qui suit décrit seulement les géométries déjà reçues. "
        return Copilot(
            routeIds = report.retainedIds,
            asked = asked,
            satisfied = experience.satisfied,
            missed = experience.unsatisfied,
            unknown = experience.unknown,
            refusals = experience.refusals,
            causes = report.refusals.map { "${it.code.name} : ${it.textFr}" },
            differences = experience.tradeoffs,
            estimates = experience.estimates,
            history = history,
            provenance = experience.provenance,
            chosenId = if (finished) report.chosenId else null,
            decision = report.decision,
            finished = finished,
            climbsFr = preface + climbs(report, finished),
            refusedFr = preface + refused(report),
            historyFr = preface + historySentence(report),
        )
    }

    private fun climbs(report: AtlasChoice.Report, finished: Boolean): String {
        val fitting = report.options.filter { option ->
            option.criteria.any { it.code == AtlasChoice.Code.CLIMBS && it.status == AtlasChoice.Status.MET } ||
                option.criteria.any { it.code == AtlasChoice.Code.ASCENT && it.status == AtlasChoice.Status.MET }
        }
        val compared = report.tradeoffs.filter { it.dimensionFr == "Dénivelé" }.joinToString(" ") { it.textFr }
        return when (report.decision) {
            AtlasChoice.Decision.CHOSEN -> {
                val id = report.chosenId
                if (!finished) "Aucun vainqueur n'est publié tant que la recherche n'est pas close."
                else "« $id » est le seul itinéraire reçu qui répond aux critères exprimables, dont la montée lorsqu'elle était demandée. $compared"
            }
            AtlasChoice.Decision.SEVERAL ->
                "Plusieurs itinéraires reçus répondent. Aucun score ne désigne un vainqueur. $compared"
            AtlasChoice.Decision.REFUSED, AtlasChoice.Decision.INCOMPLETE ->
                "Aucune boucle reçue n'est retenue comme réponse à la recherche de montées. ${report.refusals.firstOrNull()?.textFr.orEmpty()} $compared"
            else ->
                "Pas de vainqueur sur la montée. Décision ${report.decision.name}. $compared"
        }
    }

    private fun refused(report: AtlasChoice.Report): String {
        if (report.refusals.isEmpty() && report.decision != AtlasChoice.Decision.REFUSED) {
            return "Pas de refus enregistré. Décision ${report.decision.name}."
        }
        val lines = report.options.joinToString(" ") { option ->
            val miss = option.criteria.filter { it.gates && it.status != AtlasChoice.Status.MET }
            if (miss.isEmpty()) "« ${option.id} » n'a pas de critère manquant."
            else "« ${option.id} » : " + miss.joinToString("; ") { "${it.code.name} ${it.status.name} — ${it.textFr}" }
        }
        val causes = report.refusals.joinToString(" ") { "${it.code.name} — ${it.textFr}" }
        return "$causes $lines"
    }

    private fun historySentence(report: AtlasChoice.Report): String {
        if (report.options.size < 2 && report.historicalRecordingIds.isEmpty()) {
            return "Moins de deux parcours, ou aucune sortie fournie. Rien n'est comparé à des sorties absentes."
        }
        val body = report.options.joinToString(" ") { option ->
            val uses = option.history.uses.joinToString(", ") { use ->
                "${use.recordingId} acceptée=${use.accepted} écart dénivelé=${use.ascentDeltaM?.toInt() ?: "inconnu"} m"
            }
            "« ${option.id} » : ${option.history.accepted}/${option.history.examined}, stable=${option.history.stableCapacity}. $uses"
        }
        return "$body Une seule sortie ne donne pas de capacité stable. Pas de VO2max, pas de puissance, pas d'heure d'arrivée."
    }

    private const val HOST_NOTE = "Temps et tas mesurés sur l'hôte d'exécution. Ce n'est pas une mesure sur S21+."
}
